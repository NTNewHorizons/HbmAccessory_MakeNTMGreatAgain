package com.makentmgreatagain.alchemy_sword;

import java.util.List;
import java.util.Locale;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.hbm.extprop.HbmLivingProps;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.lib.ModDamageSource;
import com.makentmgreatagain.alchemy_sword.SwordInfusionData.DamageMode;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

/**
 * 淬炼魔剑（Alchemy Sword）：纯近战武器，支持吸取经验晋升阶段（Stage 1~20）与工业酿造机自由淬炼。
 *
 * <p>严格遵守纯近战与安全红线：无远程攻击、无投射物、无方块破坏、无爆炸、无黑洞/漩涡实体生成、无区块污染。</p>
 */
public class ItemAlchemySword extends ItemSword {

	/** 潜行右键单次从玩家经验池中向剑身灌注的上限经验值 */
	private static final int INFUSE_XP_BATCH = 60;

	/** 重入防护：防止链式电弧/冲击波/直伤二次触发本剑 hitEntity 递归 */
	private static final ThreadLocal<Boolean> IN_ALCHEMY_HIT = new ThreadLocal<Boolean>();

	public ItemAlchemySword(ToolMaterial material) {
		super(material);
		this.setMaxStackSize(1);
		this.setMaxDamage(0);
		this.setFull3D();
	}

	@Override
	public boolean isDamageable() {
		return false;
	}

	@Override
	public boolean getIsRepairable(ItemStack toRepair, ItemStack repair) {
		return false;
	}

	@Override
	public EnumRarity getRarity(ItemStack stack) {
		int stage = AlchemySwordGrowth.getStage(stack);
		if(stage >= 15) return EnumRarity.epic;
		if(stage >= 10) return EnumRarity.rare;
		if(stage >= 5) return EnumRarity.uncommon;
		return EnumRarity.common;
	}

	/** 计算面板展示与基础近战伤害（阶段基础伤害 × 淬炼倍率 + 淬炼固定附伤）。 */
	public static float computeDisplayedMeleeDamage(ItemStack stack) {
		int stage = AlchemySwordGrowth.getStage(stack);
		float base = AlchemySwordGrowth.getBaseDamageForStage(stage);
		SwordInfusionData inf = SwordInfusionData.readFromStack(stack);
		if(inf == null) return base;
		return base * inf.damageMultiplier + inf.bonusFlatDamage;
	}

	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public Multimap getAttributeModifiers(ItemStack stack) {
		Multimap map = HashMultimap.create();
		double dmg = computeDisplayedMeleeDamage(stack);
		map.put(SharedMonsterAttributes.attackDamage.getAttributeUnlocalizedName(),
				new AttributeModifier(field_111210_e, "Weapon modifier", dmg, 0));
		return map;
	}

	/**
	 * 潜行 + 右键（服务端）：从玩家当前经验值中抽取经验灌注给剑身以快速晋升阶段。
	 * 纯近战武器：非潜行右键走原版格挡，不发射任何投射物。
	 */
	@Override
	public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
		if(player != null && player.isSneaking()) {
			if(!world.isRemote) {
				if(AlchemySwordGrowth.isMaxStage(stack)) {
					ChatComponentTranslation msg = new ChatComponentTranslation("mnga.alchemy_sword.already_max");
					msg.getChatStyle().setColor(EnumChatFormatting.GOLD);
					player.addChatMessage(msg);
				} else {
					int stage = AlchemySwordGrowth.getStage(stack);
					int req = AlchemySwordGrowth.getXpRequiredForNextStage(stage);
					int need = Math.max(1, req - AlchemySwordGrowth.getXp(stack));
					int want = Math.min(need, INFUSE_XP_BATCH);
					int taken = AlchemySwordGrowth.deductPlayerXp(player, want);
					if(taken > 0) {
						AlchemySwordGrowth.addXp(stack, taken, player);
						world.playSoundAtEntity(player, "random.orb", 0.55F, 1.15F);
					} else {
						ChatComponentTranslation msg = new ChatComponentTranslation("mnga.alchemy_sword.no_player_xp");
						msg.getChatStyle().setColor(EnumChatFormatting.GRAY);
						player.addChatMessage(msg);
					}
				}
			}
			return stack;
		}
		return super.onItemRightClick(stack, world, player);
	}

	/* ===================== 纯近战淬炼伤害与安全词条结算 ===================== */

	@Override
	public boolean hitEntity(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker) {
		if(target == null || attacker == null || attacker.worldObj == null || attacker.worldObj.isRemote) {
			return true;
		}
		if(Boolean.TRUE.equals(IN_ALCHEMY_HIT.get())) {
			return true;
		}

		SwordInfusionData inf = SwordInfusionData.readFromStack(stack);
		if(inf == null) {
			return true;
		}

		IN_ALCHEMY_HIT.set(Boolean.TRUE);
		try {
			float meleePower = computeDisplayedMeleeDamage(stack);
			float chaosMul = 1.0F;
			if(inf.hasTrait(SwordInfusionData.TRAIT_CHAOS_MULT)) {
				chaosMul = 0.65F + attacker.worldObj.rand.nextFloat() * 1.20F; // 0.65x .. 1.85x
			}

			// 极寒碎甲对已被迟缓目标额外增伤
			if(inf.hasTrait(SwordInfusionData.TRAIT_CRYO_SHATTER) && target.isPotionActive(Potion.moveSlowdown)) {
				chaosMul *= 1.25F;
			}

			float scaledPower = meleePower * chaosMul;

			// 1. 核心伤害模式（DamageMode）结算
			applyDamageMode(target, attacker, inf, scaledPower);

			// 2. 附加辐射 / 燃烧（独立于主模式，来自配料或催陈）
			if(inf.radPerHit > 0.0F && inf.damageMode != DamageMode.RADIATION) {
				HbmLivingProps.incrementRadiation(target, inf.radPerHit);
			}
			if(inf.thermalSeconds > 0.0F) {
				target.setFire(Math.max(1, Math.round(inf.thermalSeconds)));
			}

			// 3. 无害化纯战斗词条结算
			applySafeCombatTraits(target, attacker, inf, scaledPower);
		} finally {
			IN_ALCHEMY_HIT.remove();
		}
		return true;
	}

	private static void applyDamageMode(EntityLivingBase target, EntityLivingBase attacker,
			SwordInfusionData inf, float scaledPower) {
		DamageMode mode = inf.damageMode != null ? inf.damageMode : DamageMode.NORMAL;

		switch(mode) {
		case ACID: {
			// 酸蚀破甲 + 削减护甲：额外穿透酸蚀伤害 + 削弱护甲/虚弱
			float acidBonus = Math.max(2.0F, scaledPower * (0.28F + inf.armorShred * 0.65F));
			damageBypassInvuln(target, ModDamageSource.acid, acidBonus);
			target.addPotionEffect(new PotionEffect(Potion.weakness.id, 100, 1));
			// 轻微腐蚀目标护甲耐久（仅对可耐久装备生效，安全可控）
			int armorWear = Math.max(1, Math.round(inf.armorShred * 5.0F));
			for(int slot = 1; slot <= 4; slot++) {
				ItemStack eq = target.getEquipmentInSlot(slot);
				if(eq != null && eq.isItemStackDamageable()) {
					eq.damageItem(armorWear, target);
				}
			}
			break;
		}
		case RADIATION: {
			// 辐射穿透 + 叠层实体辐射（绝不污染区块）
			float radAmt = Math.max(12.0F, inf.radPerHit);
			HbmLivingProps.incrementRadiation(target, radAmt);
			float radDmg = Math.max(2.0F, scaledPower * 0.35F);
			damageBypassInvuln(target, ModDamageSource.radiation, radDmg);
			break;
		}
		case THERMAL: {
			// 爆燃直伤：额外烈焰穿透 + 持续点燃
			float fireDmg = Math.max(3.0F, scaledPower * 0.38F);
			damageBypassInvuln(target, DamageSource.inFire, fireDmg);
			target.setFire(Math.max(4, Math.round(inf.thermalSeconds)));
			break;
		}
		case ELECTRIC: {
			// 电弧连锁：主目标追加电击伤害 + 跳跃至附近敌对/非己方生物
			float elecDmg = Math.max(2.5F, scaledPower * 0.32F);
			damageBypassInvuln(target, ModDamageSource.electricity, elecDmg);
			triggerChainLightning(target, attacker, inf, scaledPower * 0.55F, false);
			break;
		}
		case ABSOLUTE_TRUE: {
			// ModDamageSource.digamma 无视护甲绝对真伤
			float trueDmg = Math.max(4.0F, scaledPower * 0.50F);
			damageBypassInvuln(target, ModDamageSource.digamma, trueDmg);
			break;
		}
		case DIRECT_HP: {
			// 直接扣血：固定真伤 + 目标最大生命百分比直接扣减（对超高血量目标设单次百分比上限以防溢出）
			float pctCut = Math.min(40.0F, target.getMaxHealth() * Math.max(0.02F, inf.directHpPct));
			float totalCut = Math.max(2.0F, inf.directHpFlat + pctCut);
			applyDirectHealthCut(target, attacker, totalCut);
			break;
		}
		default:
			// NORMAL: 混沌波动为正向倍率时补差额物理伤害
			if(inf.hasTrait(SwordInfusionData.TRAIT_CHAOS_MULT) && scaledPower > 0.0F) {
				float extra = scaledPower * 0.15F;
				damageBypassInvuln(target, causeMeleeSource(attacker), extra);
			}
			break;
		}
	}

	@SuppressWarnings("unchecked")
	private static void applySafeCombatTraits(EntityLivingBase target, EntityLivingBase attacker,
			SwordInfusionData inf, float scaledPower) {
		World world = attacker.worldObj;

		// 1. 向心拉怪位移（替代反物质/奇点/黑洞，绝不破坏方块或生成漩涡实体）
		if(inf.hasTrait(SwordInfusionData.TRAIT_GRAVITY_PULL)) {
			double r = 6.5D;
			AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
					target.posX - r, target.posY - 3.0D, target.posZ - r,
					target.posX + r, target.posY + 3.0D, target.posZ + r);
			List<EntityLivingBase> nearby = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
			for(EntityLivingBase ent : nearby) {
				if(ent == null || ent == attacker || ent == target || ent.isDead) continue;
				double dx = target.posX - ent.posX;
				double dy = (target.posY + 0.3D) - ent.posY;
				double dz = target.posZ - ent.posZ;
				double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
				if(dist > 0.6D && dist <= r) {
					double pull = 0.45D;
					ent.motionX += (dx / dist) * pull;
					ent.motionY += Math.min(0.25D, (dy / dist) * pull + 0.08D);
					ent.motionZ += (dz / dist) * pull;
					ent.velocityChanged = true;
				}
			}
		}

		// 2. 无破坏冲击波（替代高爆/死人开关/反物质爆，纯 AOE 伤害与击退，绝不毁地形）
		if(inf.hasTrait(SwordInfusionData.TRAIT_SHOCKWAVE)) {
			double r = 4.5D;
			float aoeDmg = Math.max(3.0F, scaledPower * 0.35F);
			AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
					target.posX - r, target.posY - 2.0D, target.posZ - r,
					target.posX + r, target.posY + 2.5D, target.posZ + r);
			List<EntityLivingBase> nearby = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
			for(EntityLivingBase ent : nearby) {
				if(ent == null || ent == attacker || ent == target || ent.isDead) continue;
				double dx = ent.posX - target.posX;
				double dz = ent.posZ - target.posZ;
				double dist = Math.max(0.25D, Math.sqrt(dx * dx + dz * dz));
				if(dist <= r) {
					damageBypassInvuln(ent, causeMeleeSource(attacker), aoeDmg);
					ent.motionX += (dx / dist) * 0.55D;
					ent.motionY += 0.22D;
					ent.motionZ += (dz / dist) * 0.55D;
					ent.velocityChanged = true;
				}
			}
			world.playSoundAtEntity(target, "mob.irongolem.throw", 0.7F, 1.3F);
		}

		// 3. 禁疗百分比流血（替代白砷/迪伽马/剧毒，由 AlchemySwordEvents 驱动）
		if(inf.hasTrait(SwordInfusionData.TRAIT_ANTI_HEAL_BLEED)) {
			NBTTagCompound ed = target.getEntityData();
			ed.setInteger(AlchemySwordEvents.NBT_BLEED_TICKS, 100); // 5 秒禁疗 + 流血
			ed.setFloat(AlchemySwordEvents.NBT_BLEED_PCT, 0.025F);  // 每秒 2.5% 最大生命流血（带上限）
			ed.setInteger(AlchemySwordEvents.NBT_BLEED_ATTACKER, attacker.getEntityId());
		}

		// 4. 电弧麻痹（替代 EMP，短时定身并强化链式电弧）
		if(inf.hasTrait(SwordInfusionData.TRAIT_ARC_PARALYZE)) {
			target.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 45, 3));
			target.addPotionEffect(new PotionEffect(Potion.digSlowdown.id, 45, 2));
			if(inf.damageMode != DamageMode.ELECTRIC) {
				triggerChainLightning(target, attacker, inf, Math.max(2.5F, scaledPower * 0.35F), true);
			}
		}

		// 5. 挑飞坠落真伤（替代耐摔合金/异星浮空，纯实体挑飞 + 落地附加真伤）
		if(inf.hasTrait(SwordInfusionData.TRAIT_LAUNCH_FALL)) {
			target.motionY = Math.max(target.motionY, 0.78D);
			target.velocityChanged = true;
			NBTTagCompound ed = target.getEntityData();
			ed.setLong(AlchemySwordEvents.NBT_LAUNCH_UNTIL, world.getTotalWorldTime() + 100L);
			ed.setFloat(AlchemySwordEvents.NBT_LAUNCH_BONUS, Math.max(4.0F, scaledPower * 0.30F));
			ed.setInteger(AlchemySwordEvents.NBT_LAUNCH_ATTACKER, attacker.getEntityId());
		}

		// 6. 极寒碎甲
		if(inf.hasTrait(SwordInfusionData.TRAIT_CRYO_SHATTER)) {
			target.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 80, 2));
		}

		// 7. 生命虹吸
		if(inf.hasTrait(SwordInfusionData.TRAIT_LIFESTEAL) && inf.lifestealRatio > 0.0F) {
			float heal = Math.min(8.0F, scaledPower * inf.lifestealRatio);
			if(heal > 0.25F) {
				attacker.heal(heal);
			}
		}

		// 8. 护体圣佑
		if(inf.hasTrait(SwordInfusionData.TRAIT_AEGIS_WARD)) {
			attacker.addPotionEffect(new PotionEffect(Potion.resistance.id, 60, 0));
			attacker.addPotionEffect(new PotionEffect(Potion.field_76444_x.id, 80, 0)); // Absorption
		}

		// 9. 蓝闪辐射脉冲（纯实体小范围辐射脉冲，绝不向区块写入任何辐射污染）
		if(inf.hasTrait(SwordInfusionData.TRAIT_RAD_BURST)) {
			double r = 4.0D;
			float pulseRad = Math.max(15.0F, inf.radPerHit * 0.65F);
			AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
					target.posX - r, target.posY - 2.0D, target.posZ - r,
					target.posX + r, target.posY + 2.5D, target.posZ + r);
			List<EntityLivingBase> nearby = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
			for(EntityLivingBase ent : nearby) {
				if(ent == null || ent == attacker || ent.isDead) continue;
				HbmLivingProps.incrementRadiation(ent, pulseRad);
			}
		}

		// 10. 可控双刃剑自伤（增伤已体现在倍率上，扣血绝不致死，最低保留 2.0F HP）
		if(inf.hasTrait(SwordInfusionData.TRAIT_DOUBLE_EDGE) && inf.selfDamagePct > 0.0F) {
			boolean creative = (attacker instanceof EntityPlayer) && ((EntityPlayer) attacker).capabilities.isCreativeMode;
			if(!creative && attacker.getHealth() > 2.0F) {
				float selfCut = Math.max(0.5F, attacker.getMaxHealth() * inf.selfDamagePct);
				float nextHp = Math.max(2.0F, attacker.getHealth() - selfCut);
				attacker.setHealth(nextHp);
			}
		}
	}

	@SuppressWarnings("unchecked")
	private static void triggerChainLightning(EntityLivingBase primary, EntityLivingBase attacker,
			SwordInfusionData inf, float arcDmg, boolean paralyze) {
		int maxTargets = Math.max(1, inf.chainTargets);
		double r = Math.max(3.5D, inf.chainRange);
		World world = attacker.worldObj;
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				primary.posX - r, primary.posY - 2.5D, primary.posZ - r,
				primary.posX + r, primary.posY + 2.5D, primary.posZ + r);
		List<EntityLivingBase> nearby = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
		int hitCount = 0;
		for(EntityLivingBase ent : nearby) {
			if(hitCount >= maxTargets) break;
			if(ent == null || ent == attacker || ent == primary || ent.isDead) continue;
			if(ent.getDistanceSqToEntity(primary) > r * r) continue;
			damageBypassInvuln(ent, ModDamageSource.electricity, arcDmg);
			if(paralyze || inf.hasTrait(SwordInfusionData.TRAIT_ARC_PARALYZE)) {
				ent.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 40, 2));
			}
			hitCount++;
		}
	}

	private static void damageBypassInvuln(EntityLivingBase target, DamageSource src, float amount) {
		if(target == null || target.isDead || amount <= 0.0F) return;
		int prevInvuln = target.hurtResistantTime;
		target.hurtResistantTime = 0;
		target.attackEntityFrom(src, amount);
		if(target.hurtResistantTime < prevInvuln) {
			target.hurtResistantTime = prevInvuln;
		}
	}

	/** 直接扣血：绕过常规减伤直接削减生命，若致命则通过攻击者来源正常结算击杀与掉落。 */
	public static void applyDirectHealthCut(EntityLivingBase target, EntityLivingBase attacker, float cut) {
		if(target == null || target.isDead || cut <= 0.0F) return;
		float hp = target.getHealth();
		if(hp <= cut) {
			target.setHealth(0.01F);
			damageBypassInvuln(target, causeMeleeSource(attacker).setDamageBypassesArmor().setDamageIsAbsolute(), 100.0F);
		} else {
			target.setHealth(hp - cut);
		}
	}

	private static DamageSource causeMeleeSource(EntityLivingBase attacker) {
		if(attacker instanceof EntityPlayer) {
			return DamageSource.causePlayerDamage((EntityPlayer) attacker);
		}
		return DamageSource.causeMobDamage(attacker);
	}

	/* ===================== 物品 Tooltip 展示 ===================== */

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean adv) {
		int stage = AlchemySwordGrowth.getStage(stack);
		int xp = AlchemySwordGrowth.getXp(stack);
		int req = AlchemySwordGrowth.getXpRequiredForNextStage(stage);

		// 1. 阶段与经验进度
		list.add(EnumChatFormatting.GOLD + StatCollector.translateToLocalFormatted(
				"mnga.alchemy_sword.tip.stage", Integer.valueOf(stage), Integer.valueOf(AlchemySwordGrowth.MAX_STAGE)));
		if(stage >= AlchemySwordGrowth.MAX_STAGE) {
			list.add(EnumChatFormatting.GREEN + StatCollector.translateToLocal("mnga.alchemy_sword.tip.xp_max"));
		} else {
			list.add(EnumChatFormatting.AQUA + StatCollector.translateToLocalFormatted(
					"mnga.alchemy_sword.tip.xp", Integer.valueOf(xp), Integer.valueOf(req)));
		}

		// 2. 解锁状态提示
		if(stage < AlchemySwordGrowth.STAGE_FLUID_UNLOCK) {
			list.add(EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("mnga.alchemy_sword.tip.lock_under5"));
		} else if(stage < AlchemySwordGrowth.STAGE_FULL_UNLOCK) {
			list.add(EnumChatFormatting.YELLOW + StatCollector.translateToLocal("mnga.alchemy_sword.tip.lock_5to9"));
		} else {
			list.add(EnumChatFormatting.LIGHT_PURPLE + StatCollector.translateToLocal("mnga.alchemy_sword.tip.unlock_full"));
		}

		// 3. 当前特调淬炼属性组
		SwordInfusionData inf = SwordInfusionData.readFromStack(stack);
		if(inf == null) {
			list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("mnga.alchemy_sword.tip.uninfused"));
		} else {
			list.add(EnumChatFormatting.DARK_AQUA + StatCollector.translateToLocalFormatted(
					"mnga.alchemy_sword.tip.mode", inf.damageMode.color + inf.damageMode.getLocalizedName()));

			FluidType ft = Fluids.fromName(inf.fluidName);
			String fluidDisp = (ft != null && ft != Fluids.NONE) ? ft.getLocalizedName() : inf.fluidName;
			list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocalFormatted(
					"mnga.alchemy_sword.tip.fluid", fluidDisp));

			list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocalFormatted(
					"mnga.alchemy_sword.tip.mult",
					String.format(Locale.ROOT, "%.2f", Float.valueOf(inf.damageMultiplier)),
					String.format(Locale.ROOT, "%.1f", Float.valueOf(inf.bonusFlatDamage))));

			if(inf.armorShred > 0.005F) {
				list.add(EnumChatFormatting.GREEN + StatCollector.translateToLocalFormatted(
						"mnga.alchemy_sword.tip.shred", Integer.valueOf(Math.round(inf.armorShred * 100.0F))));
			}
			if(inf.radPerHit > 0.5F) {
				list.add(EnumChatFormatting.YELLOW + StatCollector.translateToLocalFormatted(
						"mnga.alchemy_sword.tip.rad", String.format(Locale.ROOT, "%.0f", Float.valueOf(inf.radPerHit))));
			}
			if(inf.thermalSeconds > 0.5F) {
				list.add(EnumChatFormatting.GOLD + StatCollector.translateToLocalFormatted(
						"mnga.alchemy_sword.tip.thermal", String.format(Locale.ROOT, "%.1f", Float.valueOf(inf.thermalSeconds))));
			}
			if(inf.damageMode == DamageMode.DIRECT_HP || inf.directHpPct > 0.001F) {
				list.add(EnumChatFormatting.LIGHT_PURPLE + StatCollector.translateToLocalFormatted(
						"mnga.alchemy_sword.tip.direct_hp",
						String.format(Locale.ROOT, "%.1f", Float.valueOf(inf.directHpFlat)),
						String.format(Locale.ROOT, "%.1f", Float.valueOf(inf.directHpPct * 100.0F))));
			}
			if(inf.chainTargets > 0 && inf.chainRange > 0.5F) {
				list.add(EnumChatFormatting.AQUA + StatCollector.translateToLocalFormatted(
						"mnga.alchemy_sword.tip.chain",
						Integer.valueOf(inf.chainTargets),
						String.format(Locale.ROOT, "%.1f", Float.valueOf(inf.chainRange))));
			}

			// 战斗词条列表
			if(inf.traitMask != 0) {
				StringBuilder sb = new StringBuilder();
				for(int bit = 0; bit < SwordInfusionData.TRAIT_COUNT; bit++) {
					if((inf.traitMask & (1 << bit)) != 0) {
						if(sb.length() > 0) sb.append(" / ");
						sb.append(SwordInfusionData.getLocalizedTraitName(bit));
					}
				}
				if(sb.length() > 0) {
					list.add(EnumChatFormatting.LIGHT_PURPLE + StatCollector.translateToLocalFormatted(
							"mnga.alchemy_sword.tip.traits", sb.toString()));
				}
			}
		}

		// 4. 操作提示
		list.add(EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("mnga.alchemy_sword.tip.hint_xp"));
	}
}
