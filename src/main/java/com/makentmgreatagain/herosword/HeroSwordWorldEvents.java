package com.makentmgreatagain.herosword;

import java.util.List;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

/**
 * 英雄剑世界与战斗事件中枢：
 * <ul>
 *   <li>10 阶真实核爆 0~10 格淬炼</li>
 *   <li>9~16 阶潜行右键 0.5s 瞬时弹反与阶段防伤被动（9 阶抗爆酸、10/16 阶防火、15/16 阶防摔稳态、16 阶 30% 抗性）</li>
 *   <li>阶段近战机制（2 阶灼烧增伤、3/4 阶三连顺劈与跳劈暴击、7 阶三连淬火必暴穿甲、8 阶破重甲、13~16 阶三连鸣锋双斩）</li>
 * </ul>
 */
public class HeroSwordWorldEvents {

	public static final double NUKE_QUENCH_RADIUS = 10.0D;

	/** 防止技能伤/穿甲真伤重入 LivingHurtEvent 造成二次倍率叠加 */
	private static final ThreadLocal<Integer> SUPPRESS_DEPTH = new ThreadLocal<Integer>();

	public static void enterSuppressedDamage() {
		Integer cur = SUPPRESS_DEPTH.get();
		SUPPRESS_DEPTH.set(Integer.valueOf(cur == null ? 1 : cur.intValue() + 1));
	}

	public static void exitSuppressedDamage() {
		Integer cur = SUPPRESS_DEPTH.get();
		if(cur == null || cur.intValue() <= 1) SUPPRESS_DEPTH.remove();
		else SUPPRESS_DEPTH.set(Integer.valueOf(cur.intValue() - 1));
	}

	private static boolean isSuppressed() {
		Integer cur = SUPPRESS_DEPTH.get();
		return cur != null && cur.intValue() > 0;
	}

	public static void onNuclearDetonation(World world, double x, double y, double z) {
		if(world == null || world.isRemote) return;
		if(HeroSwordItems.hero_sword_09_crystallized == null || HeroSwordItems.hero_sword_10_nuke_quenched == null) return;

		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				x - NUKE_QUENCH_RADIUS, y - NUKE_QUENCH_RADIUS, z - NUKE_QUENCH_RADIUS,
				x + NUKE_QUENCH_RADIUS, y + NUKE_QUENCH_RADIUS, z + NUKE_QUENCH_RADIUS);

		@SuppressWarnings("unchecked")
		List<EntityItem> items = world.getEntitiesWithinAABB(EntityItem.class, box);
		double rSq = NUKE_QUENCH_RADIUS * NUKE_QUENCH_RADIUS;

		for(EntityItem ent : items) {
			if(ent == null || ent.isDead) continue;
			double dx = ent.posX - x;
			double dy = ent.posY - y;
			double dz = ent.posZ - z;
			if(dx * dx + dy * dy + dz * dz > rSq) continue;

			ItemStack stack = ent.getEntityItem();
			if(stack == null || stack.getItem() != HeroSwordItems.hero_sword_09_crystallized) continue;

			ItemStack quenched = new ItemStack(HeroSwordItems.hero_sword_10_nuke_quenched, stack.stackSize);
			if(stack.hasTagCompound()) {
				quenched.setTagCompound((NBTTagCompound) stack.getTagCompound().copy());
			}

			ent.setEntityItemStack(quenched);
			ent.lifespan = 72000;
			ent.motionY = Math.max(ent.motionY, 0.45D);
			ent.velocityChanged = true;

			world.playSoundEffect(ent.posX, ent.posY, ent.posZ, "random.anvil_land", 1.2F, 0.75F);
			world.playSoundEffect(ent.posX, ent.posY, ent.posZ, "random.fizz", 1.4F, 0.65F);
		}
	}

	@SubscribeEvent
	public void onLivingFall(LivingFallEvent event) {
		if(event == null || !(event.entityLiving instanceof EntityPlayer)) return;
		EntityPlayer player = (EntityPlayer) event.entityLiving;
		ItemStack held = player.getHeldItem();
		if(held != null && held.getItem() instanceof ItemHeroSword) {
			int st = ((ItemHeroSword) held.getItem()).stage;
			if(st == 15 || st == 16) {
				event.setCanceled(true);
			}
		}
	}

	@SubscribeEvent
	public void onLivingHurt(LivingHurtEvent event) {
		if(event.entityLiving == null || event.entityLiving.worldObj.isRemote) return;
		if(isSuppressed()) return;
		if(event.source == null || event.ammount <= 0.0F) return;

		// ---- A. 玩家持剑受击：9~16 阶弹反 + 各阶防御被动 ----
		if(event.entityLiving instanceof EntityPlayer) {
			EntityPlayer defender = (EntityPlayer) event.entityLiving;
			ItemStack held = defender.getHeldItem();
			if(held != null && held.getItem() instanceof ItemHeroSword) {
				ItemHeroSword sword = (ItemHeroSword) held.getItem();

				// 1. 9~16 阶瞬时弹反（0.5s 窗口）
				if(sword.stage >= 9
						&& HeroSwordGrowth.isParryActive(held, defender.worldObj)
						&& !event.source.isDamageAbsolute()
						&& event.source != DamageSource.outOfWorld
						&& event.source != DamageSource.starve) {
					event.setCanceled(true);
					executePerfectParry(defender, held, sword, event.source);
					return;
				}

				// 2. 10 阶核淬 / 16 阶英雄钢剑：免疫火焰与熔岩灼伤
				if((sword.stage == 10 || sword.stage == 16) && event.source.isFireDamage()) {
					defender.extinguish();
					event.setCanceled(true);
					return;
				}

				// 3. 15 阶凝核 / 16 阶英雄钢剑：免疫摔落
				if((sword.stage == 15 || sword.stage == 16) && event.source == DamageSource.fall) {
					event.setCanceled(true);
					return;
				}

				// 4. 9 阶晶化（15%）/ 16 阶英雄钢剑（30%）：减免爆炸/酸蚀/辐射伤害
				if(HeroSwordGrowth.isHazardDamage(event.source)) {
					if(sword.stage == 16) {
						event.ammount *= 0.70F;
					} else if(sword.stage == 9) {
						event.ammount *= 0.85F;
					}
				}
			}
		}

		// ---- B. 玩家持剑近战攻击：分阶工艺机制 ----
		Entity attacker = event.source.getEntity();
		if(attacker instanceof EntityPlayer && "player".equals(event.source.getDamageType())) {
			EntityPlayer player = (EntityPlayer) attacker;
			ItemStack held = player.getHeldItem();
			if(held != null && held.getItem() instanceof ItemHeroSword) {
				ItemHeroSword sword = (ItemHeroSword) held.getItem();
				EntityLivingBase victim = event.entityLiving;
				World world = player.worldObj;

				switch(sword.stage) {
				case 2:
					// 破碎：灼烧目标 +20%
					if(victim.isBurning()) {
						event.ammount *= 1.20F;
					}
					break;
				case 3:
				case 4:
					// 锻接 / 锻平：三连顺劈 1.45x（4 阶扩容且跳劈暴击额外 +25%）
					if(sword.stage == 4 && player.fallDistance > 0.0F && !player.onGround && !player.isInWater()) {
						event.ammount *= 1.25F;
					}
					if(HeroSwordGrowth.stepThreeHitCombo(held, world)) {
						event.ammount *= 1.45F;
						double cleaveR = (sword.stage == 4) ? 3.6D : 2.6D;
						ItemHeroSword.triggerShockwave(world, victim, player, cleaveR, event.ammount * 0.70F, false, false);
						world.playSoundAtEntity(victim, "random.anvil_land", 0.45F, 1.85F);
					}
					break;
				case 7:
					// 淬火：三连必暴 1.6x + 35% 穿甲真伤
					if(HeroSwordGrowth.stepThreeHitCombo(held, world)) {
						event.ammount *= 1.60F;
						ItemHeroSword.dealBypassDamage(victim, player, event.ammount * 0.35F, false);
						world.playSoundAtEntity(victim, "random.anvil_land", 0.55F, 1.95F);
					}
					break;
				case 8:
					// 钨钴：对重甲/强敌（护甲 >= 6 或最大生命 >= 50）+35%
					if(victim.getTotalArmorValue() >= 6 || victim.getMaxHealth() >= 50.0F) {
						event.ammount *= 1.35F;
					}
					break;
				default:
					// 13~16 阶：三连点亮鸣锋，下记剑波/圣斩化作双斩
					if(sword.stage >= 13 && HeroSwordGrowth.stepThreeHitCombo(held, world)) {
						HeroSwordGrowth.triggerHeroAwakenedState(held, world);
						world.playSoundAtEntity(player, "random.orb", 0.55F, 1.75F);
					}
					break;
				}
			}
		}
	}

	private void executePerfectParry(EntityPlayer defender, ItemStack held, ItemHeroSword sword, DamageSource source) {
		World world = defender.worldObj;
		NBTTagCompound tag = held.getTagCompound();
		if(tag != null) {
			tag.setLong(HeroSwordGrowth.NBT_PARRY_UNTIL, 0L);

			// 立刻返还 50% 剩余主技能冷却
			long now = world.getTotalWorldTime();
			long ready = tag.getLong(ItemHeroSword.NBT_SKILL_READY_TICK);
			if(ready > now) {
				long remain = ready - now;
				tag.setLong(ItemHeroSword.NBT_SKILL_READY_TICK, now + (remain / 2L));
			}
		}

		// 13~16 阶弹反直接点亮鸣锋双斩；16 阶额外回血 2 HP
		if(sword.stage >= 13) {
			HeroSwordGrowth.triggerHeroAwakenedState(held, world);
		}
		if(sword.stage == 16) {
			defender.heal(2.0F);
		}

		defender.swingItem();
		world.playSoundAtEntity(defender, "random.anvil_land", 0.85F, 1.90F);
		world.playSoundAtEntity(defender, "random.orb", 0.90F, 1.50F);

		// 震退近战攻击者并反击 75% 剑伤
		Entity attacker = source.getEntity();
		if(attacker instanceof EntityLivingBase && attacker != defender && attacker.isEntityAlive()) {
			EntityLivingBase living = (EntityLivingBase) attacker;
			double dx = living.posX - defender.posX;
			double dz = living.posZ - defender.posZ;
			double dist = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
			living.motionX += (dx / dist) * 0.85D;
			living.motionY = Math.max(living.motionY, 0.30D);
			living.motionZ += (dz / dist) * 0.85D;
			living.velocityChanged = true;

			float counterDmg = sword.computeSkillDamage(0.75F);
			ItemHeroSword.dealSourceDamage(living, DamageSource.causePlayerDamage(defender), counterDmg);
		}
	}
}
