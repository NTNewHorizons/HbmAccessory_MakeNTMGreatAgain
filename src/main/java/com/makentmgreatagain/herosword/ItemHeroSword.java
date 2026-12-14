package com.makentmgreatagain.herosword;

import java.util.List;
import java.util.Locale;

import com.hbm.extprop.HbmLivingProps;
import com.hbm.handler.ability.IWeaponAbility;
import com.hbm.items.tool.ItemSwordAbility;
import com.hbm.lib.ModDamageSource;
import com.hbm.util.i18n.I18nUtil;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/**
 * 英雄剑系列（16 阶工业锻造武器，一阶一工艺战斗机制）。
 */
public class ItemHeroSword extends ItemSwordAbility {

	public static final int SKILL_NONE    = 0;
	public static final int SKILL_DASH    = 1;
	public static final int SKILL_WAVE    = 2;
	public static final int SKILL_SANCTUM = 3;

	public static final String NBT_SKILL_READY_TICK = "mngaHeroSkillReady";
	public static final String NBT_SKILL_ANIM_UNTIL = "mngaHeroSkillAnimUntil";
	public static final String NBT_SKILL_ANIM_KIND  = "mngaHeroSkillAnimKind";

	/** 防止连锁/冲击波/追斩二次重入 hitEntity */
	private static final ThreadLocal<Boolean> IN_STAGE_HIT = new ThreadLocal<Boolean>();

	public final int stage;
	public int skillType = SKILL_NONE;
	public int baseCooldownTicks = 0;

	// 客户端视觉流光参数
	public float glowR = 0.7F;
	public float glowG = 0.85F;
	public float glowB = 1.0F;
	public float secR  = 0.7F;
	public float secG  = 0.85F;
	public float secB  = 1.0F;
	public boolean hasSecondaryColor = false;
	public float glowIntensity = 0.0F;
	public float handScale = 1.30F;

	public ItemHeroSword(int stage, float damage, double movement, ToolMaterial material) {
		super(damage, movement, material);
		this.stage = stage;
		this.setMaxDamage(0);
		this.setMaxStackSize(1);
	}

	public ItemHeroSword setVisual(float r, float g, float b, float glowIntensity, float handScale) {
		this.glowR = r;
		this.glowG = g;
		this.glowB = b;
		this.secR = r;
		this.secG = g;
		this.secB = b;
		this.glowIntensity = glowIntensity;
		this.handScale = handScale;
		return this;
	}

	public ItemHeroSword setSecondaryColor(float r, float g, float b) {
		this.secR = r;
		this.secG = g;
		this.secB = b;
		this.hasSecondaryColor = true;
		return this;
	}

	public ItemHeroSword setActiveSkill(int skillType, int cooldownTicks) {
		this.skillType = skillType;
		this.baseCooldownTicks = cooldownTicks;
		return this;
	}

	@Override
	public ItemHeroSword addAbility(IWeaponAbility weaponAbility, int level) {
		super.addAbility(weaponAbility, level);
		return this;
	}

	@Override
	public ItemHeroSword setRarity(EnumRarity rarity) {
		super.setRarity(rarity);
		return this;
	}

	public float getBaseDamage() {
		return this.damage;
	}

	@Override
	public boolean isDamageable() {
		return false;
	}

	/** 用原版耐久条样式显示右键技能冷却（就绪自动隐藏，不消耗真实耐久） */
	@Override
	@SideOnly(Side.CLIENT)
	public boolean showDurabilityBar(ItemStack stack) {
		if(this.skillType == SKILL_NONE) return false;
		Minecraft mc = Minecraft.getMinecraft();
		if(mc == null || mc.theWorld == null) return false;
		return getCooldownFraction(stack, mc.theWorld) > 0.001F;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public double getDurabilityForDisplay(ItemStack stack) {
		if(this.skillType == SKILL_NONE) return 0.0D;
		Minecraft mc = Minecraft.getMinecraft();
		if(mc == null || mc.theWorld == null) return 0.0D;
		return (double) getCooldownFraction(stack, mc.theWorld);
	}

	public float getCooldownFraction(ItemStack stack, World world) {
		if(this.skillType == SKILL_NONE || world == null || stack == null || !stack.hasTagCompound()) return 0.0F;
		long ready = stack.getTagCompound().getLong(NBT_SKILL_READY_TICK);
		long remain = ready - world.getTotalWorldTime();
		if(remain <= 0L) return 0.0F;
		int cd = Math.max(1, this.baseCooldownTicks);
		float f = (float) remain / (float) cd;
		return f > 1.0F ? 1.0F : f;
	}

	public float computeSkillDamage(float skillMult) {
		return this.damage * skillMult;
	}

	/* ===================== 持有被动（10 阶核淬 / 16 阶英雄钢剑灭火防摔）===================== */

	@Override
	public void onUpdate(ItemStack stack, World world, Entity entity, int slot, boolean held) {
		if(world.isRemote || !held || !(entity instanceof EntityPlayer)) return;
		if((this.stage == 10 || this.stage == 16) && entity.isBurning()) {
			entity.extinguish();
		}
	}

	/* ===================== 挥剑音效反馈 ===================== */

	@Override
	public boolean onEntitySwing(EntityLivingBase entityLiving, ItemStack stack) {
		if(entityLiving != null && entityLiving.worldObj != null && !entityLiving.worldObj.isRemote
				&& !entityLiving.isSwingInProgress && this.stage >= 3) {
			if(this.stage >= 13) {
				entityLiving.worldObj.playSoundAtEntity(entityLiving, "random.bow", 0.28F, 0.92F + entityLiving.getRNG().nextFloat() * 0.14F);
				if(this.stage == 16) {
					entityLiving.worldObj.playSoundAtEntity(entityLiving, "random.orb", 0.12F, 1.75F + entityLiving.getRNG().nextFloat() * 0.20F);
				}
			} else if(this.stage >= 8) {
				entityLiving.worldObj.playSoundAtEntity(entityLiving, "random.bow", 0.24F, 1.15F + entityLiving.getRNG().nextFloat() * 0.14F);
			} else {
				entityLiving.worldObj.playSoundAtEntity(entityLiving, "random.bow", 0.18F, 1.42F + entityLiving.getRNG().nextFloat() * 0.16F);
			}
		}
		return super.onEntitySwing(entityLiving, stack);
	}

	/* ===================== 近战与剑波命中：16 阶一阶一工艺机制 ===================== */

	@Override
	public boolean hitEntity(ItemStack stack, EntityLivingBase victim, EntityLivingBase attacker) {
		if(victim == null || attacker == null || attacker.worldObj == null || attacker.worldObj.isRemote) {
			return true;
		}
		if(!(attacker instanceof EntityPlayer) || !canOperate(stack)) {
			return true;
		}
		if(Boolean.TRUE.equals(IN_STAGE_HIT.get())) {
			return true;
		}

		IN_STAGE_HIT.set(Boolean.TRUE);
		try {
			super.hitEntity(stack, victim, attacker);
			if(stack.getItemDamage() != 0) stack.setItemDamage(0);
			applyStageHitEffect(stack, victim, (EntityPlayer) attacker);
		} finally {
			IN_STAGE_HIT.remove();
		}
		return true;
	}

	private void applyStageHitEffect(ItemStack stack, EntityLivingBase victim, EntityPlayer player) {
		World world = player.worldObj;
		switch(this.stage) {
		case 1:
			// 断裂：2 点穿甲割伤
			dealBypassDamage(victim, player, 2.0F, false);
			break;
		case 2:
			// 破碎：点燃 3s（灼烧 +20% 增伤在 onLivingHurt 结算）
			victim.setFire(3);
			break;
		case 6:
			// 氢氟酸刻蚀：20% 酸蚀穿甲 + 虚弱 4s + 护甲磨损
			dealSourceDamage(victim, ModDamageSource.acid, Math.max(3.0F, this.damage * 0.20F));
			victim.addPotionEffect(new PotionEffect(Potion.weakness.id, 80, 0));
			for(int s = 1; s <= 4; s++) {
				ItemStack eq = victim.getEquipmentInSlot(s);
				if(eq != null && eq.isItemStackDamageable()) eq.damageItem(2, victim);
			}
			break;
		case 9:
			// Sa 酸晶化：25% 穿甲真伤
			dealBypassDamage(victim, player, this.damage * 0.25F, false);
			break;
		case 10:
			// 核淬：无破坏热能冲击波 + 吸血
			triggerShockwave(world, victim, player, 3.5D, this.damage * 0.30F, true, false);
			player.heal(2.0F);
			break;
		case 11:
			// 镀铂反物质：向心聚怪 + 30% 绝对穿甲真伤 + 吸收护盾
			pullEnemiesToward(world, victim, player, 5.5D, 0.42D);
			dealBypassDamage(victim, player, this.damage * 0.30F, true);
			player.addPotionEffect(new PotionEffect(Potion.field_76444_x.id, 80, 0));
			break;
		case 12:
			// 增殖：纯实体辐射（零区块污染）+ 命中减 CD 0.4s
			HbmLivingProps.incrementRadiation(victim, 25.0F);
			HeroSwordGrowth.reduceSkillCooldown(stack, world, 8);
			break;
		case 13:
			// 异晶：45% 异晶追斩真伤
			dealBypassDamage(victim, player, this.damage * 0.45F, false);
			world.playSoundAtEntity(victim, "mob.endermen.portal", 0.35F, 1.75F);
			break;
		case 14:
			// 对撞：3 目标电弧连锁 + 无破坏冲击波
			triggerChainArc(world, victim, player, 6.0D, 3, this.damage * 0.40F);
			triggerShockwave(world, victim, player, 3.8D, this.damage * 0.25F, true, false);
			break;
		case 15:
			// 凝核：重力牵引 + 3% 最大生命直伤（上限 45）
			pullEnemiesToward(world, victim, player, 6.0D, 0.48D);
			applyDirectHpCut(victim, player, Math.min(45.0F, Math.max(4.0F, victim.getMaxHealth() * 0.03F)));
			break;
		case 16:
			// 英雄钢剑（集大成）：35% 绝对真伤 + 4% 最大生命直伤（上限 60）+ 聚怪 + 3 目标电弧 + 吸血圣盾
			dealBypassDamage(victim, player, this.damage * 0.35F, true);
			applyDirectHpCut(victim, player, Math.min(60.0F, Math.max(6.0F, victim.getMaxHealth() * 0.04F)));
			pullEnemiesToward(world, victim, player, 6.5D, 0.50D);
			triggerChainArc(world, victim, player, 6.5D, 3, this.damage * 0.38F);
			player.heal(3.5F);
			player.addPotionEffect(new PotionEffect(Potion.field_76444_x.id, 100, 1));
			break;
		default:
			break;
		}
	}

	/* ===================== 右键主动技 & 9 阶+ 潜行瞬时弹反 ===================== */

	@Override
	public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
		long now = world.getTotalWorldTime();
		if(!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
		NBTTagCompound tag = stack.getTagCompound();

		// 9~16 阶：潜行 + 右键开启 0.5 秒瞬时弹反
		if(this.stage >= 9 && player.isSneaking()) {
			if(HeroSwordGrowth.tryStartParry(stack, world)) {
				if(!world.isRemote) {
					world.playSoundAtEntity(player, "random.click", 0.55F, 1.55F);
				}
				return stack;
			}
		}

		if(this.skillType == SKILL_NONE) {
			return super.onItemRightClick(stack, world, player);
		}

		long readyTick = tag.getLong(NBT_SKILL_READY_TICK);
		if(now < readyTick) {
			return stack;
		}

		tag.setLong(NBT_SKILL_READY_TICK, now + this.baseCooldownTicks);
		tag.setLong(NBT_SKILL_ANIM_UNTIL, now + 12L);
		tag.setInteger(NBT_SKILL_ANIM_KIND, this.skillType);
		player.swingItem();

		if(!world.isRemote) {
			if(this.skillType == SKILL_DASH) {
				executeDashSlash(stack, world, player);
			} else if(this.skillType == SKILL_WAVE) {
				executeSlashWave(stack, world, player, false);
			} else if(this.skillType == SKILL_SANCTUM) {
				executeSlashWave(stack, world, player, true);
			}
		} else {
			spawnClientSkillParticles(world, player, this.skillType);
		}
		return stack;
	}

	private void executeDashSlash(ItemStack stack, World world, EntityPlayer player) {
		Vec3 look = player.getLookVec();
		double hLen = Math.sqrt(look.xCoord * look.xCoord + look.zCoord * look.zCoord);
		double dx = hLen > 1.0E-4D ? look.xCoord / hLen : 0.0D;
		double dz = hLen > 1.0E-4D ? look.zCoord / hLen : 0.0D;

		player.motionX = dx * 1.48D;
		player.motionY = Math.max(player.motionY, 0.24D);
		player.motionZ = dz * 1.48D;
		player.fallDistance = 0.0F;
		player.velocityChanged = true;

		world.playSoundAtEntity(player, "mob.irongolem.throw", 0.85F, 1.35F);

		double radius = (this.stage >= 8) ? 3.6D : 2.8D;
		double cx = player.posX + dx * 2.5D;
		double cy = player.posY + 1.0D;
		double cz = player.posZ + dz * 2.5D;
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(cx - radius, cy - 1.5D, cz - radius, cx + radius, cy + 1.8D, cz + radius);
		@SuppressWarnings("unchecked")
		List<EntityLivingBase> targets = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
		float dmg = computeSkillDamage(1.35F);
		boolean hitAny = false;
		EntityLivingBase primary = null;

		for(EntityLivingBase target : targets) {
			if(target == null || target == player || !target.isEntityAlive()) continue;
			if(target == player.ridingEntity || target.riddenByEntity == player) continue;
			boolean hit;
			HeroSwordWorldEvents.enterSuppressedDamage();
			try {
				target.hurtResistantTime = 0;
				hit = target.attackEntityFrom(DamageSource.causePlayerDamage(player), dmg);
			} finally {
				HeroSwordWorldEvents.exitSuppressedDamage();
			}
			if(hit) {
				hitAny = true;
				if(primary == null) primary = target;
				this.hitEntity(stack, target, player);
				target.motionX += dx * 0.55D;
				target.motionY += 0.25D;
				target.motionZ += dz * 0.55D;
				target.velocityChanged = true;
			}
		}

		// 5 阶合金：突进命中获抗性 I (3s)
		if(hitAny && this.stage >= 5 && this.stage <= 7) {
			player.addPotionEffect(new PotionEffect(Potion.resistance.id, 60, 0));
		}
		// 8 阶钨钴：突进落地引爆无破坏电弧震荡波 + 麻痹迟缓
		if(this.stage == 8 && primary != null) {
			triggerShockwave(world, primary, player, 4.2D, this.damage * 0.55F, false, true);
		}
	}

	private void executeSlashWave(ItemStack stack, World world, EntityPlayer player, boolean sanctum) {
		boolean twinSlash = (this.stage >= 13) && HeroSwordGrowth.consumeHeroAwakenedState(stack, world);

		float range = sanctum ? 24.0F : 16.0F;
		float halfWidth = sanctum ? 2.4F : 1.6F;
		float dmgMult = sanctum ? 1.50F : 1.25F;
		float waveDmg = computeSkillDamage(dmgMult);

		if(twinSlash) {
			float twinDmg = waveDmg * 0.80F;
			EntityHeroSlashWave w1 = new EntityHeroSlashWave(world, player, stack, this.stage,
					twinDmg, range * 1.10F, halfWidth * 1.08F, sanctum, -36.0F);
			EntityHeroSlashWave w2 = new EntityHeroSlashWave(world, player, stack, this.stage,
					twinDmg, range * 1.10F, halfWidth * 1.08F, sanctum, 36.0F);
			world.spawnEntityInWorld(w1);
			world.spawnEntityInWorld(w2);
			world.playSoundAtEntity(player, "mob.wither.shoot", 0.85F, 1.85F);
			world.playSoundAtEntity(player, "random.orb", 1.0F, 1.55F);
		} else {
			EntityHeroSlashWave wave = new EntityHeroSlashWave(world, player, stack, this.stage,
					waveDmg, range, halfWidth, sanctum, sanctum ? -24.0F : -32.0F);
			world.spawnEntityInWorld(wave);
			if(sanctum) {
				world.playSoundAtEntity(player, "mob.wither.shoot", 0.75F, 1.65F);
				world.playSoundAtEntity(player, "random.orb", 0.85F, 1.35F);
			} else {
				world.playSoundAtEntity(player, "mob.ghast.fireball", 0.55F, 1.85F);
			}
		}
	}

	@SideOnly(Side.CLIENT)
	private void spawnClientSkillParticles(World world, EntityPlayer player, int kind) {
		Vec3 look = player.getLookVec();
		int count = (kind == SKILL_SANCTUM) ? 24 : 14;
		for(int i = 0; i < count; i++) {
			double spread = (kind == SKILL_SANCTUM) ? 1.6D : 0.9D;
			double px = player.posX + look.xCoord * (1.0D + i * 0.12D) + (world.rand.nextDouble() - 0.5D) * spread;
			double py = player.posY + 1.1D + (world.rand.nextDouble() - 0.5D) * 0.7D;
			double pz = player.posZ + look.zCoord * (1.0D + i * 0.12D) + (world.rand.nextDouble() - 0.5D) * spread;
			String p = (kind == SKILL_DASH && this.stage == 10) ? "flame"
					: (kind == SKILL_SANCTUM ? "magicCrit" : "crit");
			world.spawnParticle(p, px, py, pz, look.xCoord * 0.35D, 0.04D, look.zCoord * 0.35D);
		}
	}

	/* ===================== 通用安全战斗辅助（零方块破坏、零区块污染）===================== */

	static void dealBypassDamage(EntityLivingBase target, EntityPlayer attacker, float amount, boolean absolute) {
		if(target == null || !target.isEntityAlive() || amount <= 0.0F) return;
		DamageSource src = DamageSource.causePlayerDamage(attacker).setDamageBypassesArmor();
		if(absolute) src.setDamageIsAbsolute();
		dealSourceDamage(target, src, amount);
	}

	static void dealSourceDamage(EntityLivingBase target, DamageSource src, float amount) {
		if(target == null || !target.isEntityAlive() || amount <= 0.0F) return;
		HeroSwordWorldEvents.enterSuppressedDamage();
		try {
			int prev = target.hurtResistantTime;
			target.hurtResistantTime = 0;
			target.attackEntityFrom(src, amount);
			if(target.hurtResistantTime < prev) target.hurtResistantTime = prev;
		} finally {
			HeroSwordWorldEvents.exitSuppressedDamage();
		}
	}

	static void applyDirectHpCut(EntityLivingBase target, EntityPlayer attacker, float cut) {
		if(target == null || !target.isEntityAlive() || cut <= 0.0F) return;
		float hp = target.getHealth();
		if(hp <= cut) {
			target.setHealth(0.01F);
			dealBypassDamage(target, attacker, 100.0F, true);
		} else {
			target.setHealth(hp - cut);
		}
	}

	@SuppressWarnings("unchecked")
	static void pullEnemiesToward(World world, EntityLivingBase center, EntityPlayer attacker, double radius, double force) {
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				center.posX - radius, center.posY - 2.5D, center.posZ - radius,
				center.posX + radius, center.posY + 2.5D, center.posZ + radius);
		List<EntityLivingBase> list = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
		for(EntityLivingBase ent : list) {
			if(ent == null || ent == attacker || ent == center || !ent.isEntityAlive()) continue;
			if(ent == attacker.ridingEntity || ent.riddenByEntity == attacker) continue;
			double dx = center.posX - ent.posX;
			double dy = (center.posY + 0.25D) - ent.posY;
			double dz = center.posZ - ent.posZ;
			double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
			if(dist > 0.6D && dist <= radius) {
				ent.motionX += (dx / dist) * force;
				ent.motionY += Math.min(0.24D, (dy / dist) * force + 0.06D);
				ent.motionZ += (dz / dist) * force;
				ent.velocityChanged = true;
			}
		}
	}

	@SuppressWarnings("unchecked")
	static void triggerShockwave(World world, EntityLivingBase center, EntityPlayer attacker,
			double radius, float aoeDmg, boolean ignite, boolean paralyze) {
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				center.posX - radius, center.posY - 2.0D, center.posZ - radius,
				center.posX + radius, center.posY + 2.5D, center.posZ + radius);
		List<EntityLivingBase> list = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
		DamageSource src = paralyze ? ModDamageSource.electricity : DamageSource.causePlayerDamage(attacker);
		for(EntityLivingBase ent : list) {
			if(ent == null || ent == attacker || ent == center || !ent.isEntityAlive()) continue;
			if(ent == attacker.ridingEntity || ent.riddenByEntity == attacker) continue;
			double dx = ent.posX - center.posX;
			double dz = ent.posZ - center.posZ;
			double dist = Math.max(0.25D, Math.sqrt(dx * dx + dz * dz));
			if(dist <= radius) {
				dealSourceDamage(ent, src, aoeDmg);
				if(ignite) ent.setFire(4);
				if(paralyze) {
					ent.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 50, 3));
					ent.addPotionEffect(new PotionEffect(Potion.digSlowdown.id, 50, 2));
				}
				ent.motionX += (dx / dist) * 0.45D;
				ent.motionY += 0.18D;
				ent.motionZ += (dz / dist) * 0.45D;
				ent.velocityChanged = true;
			}
		}
		if(paralyze) {
			center.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 50, 3));
		}
	}

	@SuppressWarnings("unchecked")
	static void triggerChainArc(World world, EntityLivingBase primary, EntityPlayer attacker,
			double radius, int maxTargets, float arcDmg) {
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				primary.posX - radius, primary.posY - 2.5D, primary.posZ - radius,
				primary.posX + radius, primary.posY + 2.5D, primary.posZ + radius);
		List<EntityLivingBase> list = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
		int hitCount = 0;
		for(EntityLivingBase ent : list) {
			if(hitCount >= maxTargets) break;
			if(ent == null || ent == attacker || ent == primary || !ent.isEntityAlive()) continue;
			if(ent == attacker.ridingEntity || ent.riddenByEntity == attacker) continue;
			if(ent.getDistanceSqToEntity(primary) > radius * radius) continue;
			dealSourceDamage(ent, ModDamageSource.electricity, arcDmg);
			hitCount++;
		}
	}

	/* ===================== 9 阶+ 掉落物抗爆抗火抗酸海 ===================== */

	@Override
	public boolean hasCustomEntity(ItemStack stack) {
		return this.stage >= 9;
	}

	@Override
	public Entity createEntity(World world, Entity location, ItemStack itemstack) {
		if(this.stage < 9) return null;
		EntityItemHeroSword ent = new EntityItemHeroSword(world, location.posX, location.posY, location.posZ, itemstack);
		ent.motionX = location.motionX;
		ent.motionY = location.motionY;
		ent.motionZ = location.motionZ;
		ent.delayBeforeCanPickup = 25;
		return ent;
	}

	/* ===================== HBM 极简风提示 ===================== */

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings("unchecked")
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		super.addInformation(stack, player, list, ext);

		// 1. 简短斜体风味描述
		String descKey = this.getUnlocalizedName() + ".desc";
		String[] lines = I18nUtil.resolveKeyArray(descKey);
		if(lines != null) {
			for(String line : lines) {
				if(line != null && !line.equals(descKey)) {
					list.add(EnumChatFormatting.ITALIC + line);
				}
			}
		}

		// 2. 该阶专属工艺战斗机制（单行极简）
		String traitKey = String.format(Locale.ROOT, "mnga.herosword.trait.s%02d", Integer.valueOf(this.stage));
		String trait = I18nUtil.resolveKey(traitKey);
		if(trait != null && !trait.equals(traitKey)) {
			list.add(EnumChatFormatting.YELLOW + trait);
		}

		// 3. 右键主动技 & 9 阶+ 弹反
		if(this.skillType != SKILL_NONE) {
			String skillKey = this.skillType == SKILL_DASH ? "mnga.herosword.skill.dash"
					: (this.skillType == SKILL_WAVE ? "mnga.herosword.skill.wave" : "mnga.herosword.skill.sanctum");
			String cdStr = formatCooldownSec(this.baseCooldownTicks);
			list.add(EnumChatFormatting.AQUA + I18nUtil.resolveKey(skillKey, cdStr));
		}
		if(this.stage >= 9) {
			list.add(EnumChatFormatting.DARK_AQUA + I18nUtil.resolveKey("mnga.herosword.parry"));
		}

		// 4. 9 阶 / 15 阶特殊升阶提示
		if(this.stage == 9) {
			list.add(EnumChatFormatting.GOLD + I18nUtil.resolveKey("mnga.herosword.hint.nuke_quench"));
		} else if(this.stage == 15) {
			list.add(EnumChatFormatting.GOLD + I18nUtil.resolveKey("mnga.herosword.hint.dfc_crate"));
		}
	}

	private static String formatCooldownSec(int ticks) {
		if(ticks % 20 == 0) return Integer.toString(ticks / 20);
		return String.format(Locale.ROOT, "%.1f", Float.valueOf(ticks / 20.0F));
	}
}
