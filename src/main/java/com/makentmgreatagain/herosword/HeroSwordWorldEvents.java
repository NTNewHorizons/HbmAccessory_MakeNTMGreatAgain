package com.makentmgreatagain.herosword;

import java.util.List;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

/**
 * 英雄剑世界与战斗事件中枢：
 * <ul>
 *   <li>10 阶真实核爆 0~10 格淬炼</li>
 *   <li>玩家历练击杀、四大战绩铭刻与开锋磨合结算</li>
 *   <li>四段战斗手感：1~4 阶四连破势重击、5~16 阶剑势叠层、9~16 阶瞬时弹反、13~16 阶英雄鸣锋</li>
 *   <li>玩家死亡/跨维保留欧罗巴共鸣与成长档案</li>
 * </ul>
 */
public class HeroSwordWorldEvents {

	public static final double NUKE_QUENCH_RADIUS = 10.0D;

	/** 防止技能伤/穿甲真伤/欧罗巴附加伤重入 LivingHurtEvent 造成二次倍率叠加 */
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
	public void onLivingDeath(LivingDeathEvent event) {
		if(event.entityLiving == null || event.entityLiving.worldObj.isRemote) return;
		if(event.source == null) return;
		Entity src = event.source.getEntity();
		if(!(src instanceof EntityPlayer)) return;

		EntityPlayer player = (EntityPlayer) src;
		ItemStack held = player.getHeldItem();
		if(held == null || !(held.getItem() instanceof ItemHeroSword)) return;

		HeroSwordGrowth.recordKill(player, held, event.entityLiving);
	}

	@SubscribeEvent
	public void onLivingHurt(LivingHurtEvent event) {
		if(event.entityLiving == null || event.entityLiving.worldObj.isRemote) return;
		if(isSuppressed()) return;
		if(event.source == null || event.ammount <= 0.0F) return;

		// ---- A. 玩家持剑受击：9~16 阶瞬时弹反 + 余烬行者铭刻 ----
		if(event.entityLiving instanceof EntityPlayer) {
			EntityPlayer defender = (EntityPlayer) event.entityLiving;
			ItemStack held = defender.getHeldItem();
			if(held != null && held.getItem() instanceof ItemHeroSword) {
				ItemHeroSword sword = (ItemHeroSword) held.getItem();

				// 1. 瞬时弹反窗口（0.35s 内免伤震退、反击、返还 50% 主技能冷却、攒满剑势）
				if(sword.stage >= 9
						&& HeroSwordGrowth.isParryActive(held, defender.worldObj)
						&& !event.source.isDamageAbsolute()
						&& event.source != DamageSource.outOfWorld
						&& event.source != DamageSource.starve) {
					event.setCanceled(true);
					executePerfectParry(defender, held, sword, event.source);
					return;
				}

				// 2. 余烬行者：承受烈焰/爆炸/辐射/酸蚀推进进度，解锁后减伤 20%
				if(HeroSwordGrowth.onHazardHit(defender, held, event.source)) {
					event.ammount *= 0.80F;
				}
			}
		}

		// ---- B. 玩家持剑攻击：历练倍率 + 开锋磨合 + 连击/剑势 + 战绩铭刻 ----
		Entity attacker = event.source.getEntity();
		if(attacker instanceof EntityPlayer && "player".equals(event.source.getDamageType())) {
			EntityPlayer player = (EntityPlayer) attacker;
			ItemStack held = player.getHeldItem();
			if(held != null && held.getItem() instanceof ItemHeroSword) {
				ItemHeroSword sword = (ItemHeroSword) held.getItem();
				EntityLivingBase victim = event.entityLiving;
				NBTTagCompound g = HeroSwordGrowth.getOrCreatePlayerGrowth(player);

				float mult = HeroSwordGrowth.getLevelDamageMultiplier(g)
						* HeroSwordGrowth.getBreakInDamageMultiplier(g, sword.stage);

				// 战绩铭刻·斩亡者：对亡灵 +25%
				if(HeroSwordGrowth.hasMark(g, HeroSwordGrowth.MARK_UNDEAD)
						&& victim.getCreatureAttribute() == EnumCreatureAttribute.UNDEAD) {
					mult *= 1.25F;
				}

				// 战斗手感进化
				if(sword.stage <= 4) {
					// 1~4 阶：每 4 连击触发破势重击
					if(HeroSwordGrowth.stepEarlyCombo(held, player.worldObj)) {
						mult *= 1.45F;
						player.worldObj.playSoundAtEntity(victim, "random.anvil_land", 0.45F, 1.85F);
					}
				} else {
					// 5~16 阶：命中叠剑势（0~5 层，每层 +4%）
					int mom = HeroSwordGrowth.addMomentum(held, player.worldObj, sword.stage, 1);
					mult *= (1.0F + mom * 0.04F);
					if(sword.stage >= 13 && mom == 5) {
						player.worldObj.playSoundAtEntity(player, "random.orb", 0.50F, 1.75F);
					}
				}

				event.ammount *= mult;

				// 战绩铭刻·破重甲：附加 15% 穿甲真伤
				if(HeroSwordGrowth.hasMark(g, HeroSwordGrowth.MARK_ARMOR) && victim.isEntityAlive()) {
					float pierce = event.ammount * 0.15F;
					enterSuppressedDamage();
					try {
						victim.hurtResistantTime = 0;
						victim.attackEntityFrom(DamageSource.magic, pierce);
					} finally {
						exitSuppressedDamage();
					}
				}
			}
		}
	}

	private void executePerfectParry(EntityPlayer defender, ItemStack held, ItemHeroSword sword, DamageSource source) {
		World world = defender.worldObj;
		NBTTagCompound tag = held.getTagCompound();
		if(tag != null) {
			// 消耗本次弹反窗口
			tag.setLong(HeroSwordGrowth.NBT_PARRY_UNTIL, 0L);

			// 立刻返还 50% 剩余主技能冷却
			long now = world.getTotalWorldTime();
			long ready = tag.getLong(ItemHeroSword.NBT_SKILL_READY_TICK);
			if(ready > now) {
				long remain = ready - now;
				tag.setLong(ItemHeroSword.NBT_SKILL_READY_TICK, now + (remain / 2L));
			}
		}

		// 弹反成功直接叠满 5 层剑势；13~16 阶立刻触发 6 秒英雄鸣锋
		HeroSwordGrowth.addMomentum(held, world, sword.stage, 5);
		if(sword.stage >= 13) {
			HeroSwordGrowth.triggerHeroAwakenedState(held, world);
		}

		defender.swingItem();
		world.playSoundAtEntity(defender, "random.anvil_land", 0.85F, 1.90F);
		world.playSoundAtEntity(defender, "random.orb", 0.90F, 1.50F);

		// 震退近战攻击者并反击 60% 剑伤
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

			float counterDmg = sword.computeScaledSkillDamage(held, defender, 0.60F);
			enterSuppressedDamage();
			try {
				living.hurtResistantTime = 0;
				living.attackEntityFrom(DamageSource.causePlayerDamage(defender), counterDmg);
			} finally {
				exitSuppressedDamage();
			}
		}
	}

	@SubscribeEvent
	public void onPlayerClone(PlayerEvent.Clone event) {
		if(event.original == null || event.entityPlayer == null) return;
		NBTTagCompound origPersist = event.original.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
		if(origPersist.hasKey(HeroSwordGrowth.PLAYER_TAG)) {
			NBTTagCompound copy = (NBTTagCompound) origPersist.getCompoundTag(HeroSwordGrowth.PLAYER_TAG).copy();
			HeroSwordGrowth.savePlayerGrowth(event.entityPlayer, copy);
		}
	}
}
