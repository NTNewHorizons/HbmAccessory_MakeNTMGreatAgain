package com.makentmgreatagain.herosword;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

/**
 * 英雄剑轻量战斗状态辅助（三连节奏 / 9 阶+ 被动护身弹反 / 高阶鸣锋 / 多技能冷却缩减）。
 *
 * <p>纯瞬时战斗状态，无刷怪经验等级、无开锋惩罚、无玩家 NBT 绑定。</p>
 */
public final class HeroSwordGrowth {

	private HeroSwordGrowth() { }

	public static final String NBT_COMBO_COUNT  = "mngaHeroCombo";
	public static final String NBT_COMBO_EXPIRE = "mngaHeroComboExp";
	public static final String NBT_PARRY_UNTIL  = "mngaHeroParryUntil";
	public static final String NBT_PARRY_CD     = "mngaHeroParryCd";
	public static final String NBT_AWAKEN_UNTIL = "mngaHeroAwakenUntil";

	/** 弹反触发后的护身举剑视觉时长：0.5 秒 (10 ticks) */
	public static final long PARRY_VISUAL_TICKS = 10L;
	/** 9 阶+ 被动护身弹反内置冷却：5 秒 (100 ticks) */
	public static final long PASSIVE_PARRY_COOLDOWN_TICKS = 100L;

	private static final String[] ALL_SKILL_CD_KEYS = {
		ItemHeroSword.NBT_SKILL_READY_TICK,
		ItemHeroSword.NBT_CD_HOMING,
		ItemHeroSword.NBT_CD_IAI,
		ItemHeroSword.NBT_CD_SWORDRAIN
	};

	/** 推进 3 连击计数（4.5 秒内有效），第 3 下返回 true 并清零。 */
	public static boolean stepThreeHitCombo(ItemStack stack, World world) {
		if(stack == null || world == null) return false;
		NBTTagCompound tag = ensureTag(stack);
		long now = world.getTotalWorldTime();
		int count = (now <= tag.getLong(NBT_COMBO_EXPIRE)) ? tag.getInteger(NBT_COMBO_COUNT) : 0;
		count++;
		tag.setLong(NBT_COMBO_EXPIRE, now + 90L);
		if(count >= 3) {
			tag.setInteger(NBT_COMBO_COUNT, 0);
			return true;
		}
		tag.setInteger(NBT_COMBO_COUNT, count);
		return false;
	}

	/** 9 阶+ 被动护身弹反：内置 5 秒冷却就绪时自动触发，记录举剑视觉与下次冷却。 */
	public static boolean tryTriggerPassiveParry(ItemStack stack, World world) {
		if(stack == null || world == null) return false;
		NBTTagCompound tag = ensureTag(stack);
		long now = world.getTotalWorldTime();
		if(now < tag.getLong(NBT_PARRY_CD)) return false;
		tag.setLong(NBT_PARRY_UNTIL, now + PARRY_VISUAL_TICKS);
		tag.setLong(NBT_PARRY_CD, now + PASSIVE_PARRY_COOLDOWN_TICKS);
		return true;
	}

	public static boolean isParryActive(ItemStack stack, World world) {
		if(stack == null || world == null || !stack.hasTagCompound()) return false;
		return world.getTotalWorldTime() <= stack.getTagCompound().getLong(NBT_PARRY_UNTIL);
	}

	public static void triggerHeroAwakenedState(ItemStack stack, World world) {
		if(stack == null || world == null) return;
		ensureTag(stack).setLong(NBT_AWAKEN_UNTIL, world.getTotalWorldTime() + 120L);
	}

	public static boolean isHeroAwakenedState(ItemStack stack, World world) {
		if(stack == null || world == null || !stack.hasTagCompound()) return false;
		return world.getTotalWorldTime() <= stack.getTagCompound().getLong(NBT_AWAKEN_UNTIL);
	}

	public static boolean consumeHeroAwakenedState(ItemStack stack, World world) {
		if(!isHeroAwakenedState(stack, world)) return false;
		stack.getTagCompound().setLong(NBT_AWAKEN_UNTIL, 0L);
		return true;
	}

	/** 缩短所有处于冷却中的主动技能剩余冷却（12 阶命中减 CD）。 */
	public static void reduceSkillCooldown(ItemStack stack, World world, int reduceTicks) {
		if(stack == null || world == null || reduceTicks <= 0 || !stack.hasTagCompound()) return;
		NBTTagCompound tag = stack.getTagCompound();
		long now = world.getTotalWorldTime();
		for(int i = 0; i < ALL_SKILL_CD_KEYS.length; i++) {
			String k = ALL_SKILL_CD_KEYS[i];
			long ready = tag.getLong(k);
			if(ready > now) {
				tag.setLong(k, Math.max(now, ready - reduceTicks));
			}
		}
	}

	/** 被动弹反触发时，所有冷却中的主动技能剩余冷却立刻减半。 */
	public static void halveAllSkillCooldowns(ItemStack stack, World world) {
		if(stack == null || world == null || !stack.hasTagCompound()) return;
		NBTTagCompound tag = stack.getTagCompound();
		long now = world.getTotalWorldTime();
		for(int i = 0; i < ALL_SKILL_CD_KEYS.length; i++) {
			String k = ALL_SKILL_CD_KEYS[i];
			long ready = tag.getLong(k);
			if(ready > now) {
				long remain = ready - now;
				tag.setLong(k, now + (remain / 2L));
			}
		}
	}

	/** 判定是否为爆炸 / 烈焰 / 辐射 / 酸蚀 / 高能环境伤害。 */
	public static boolean isHazardDamage(DamageSource src) {
		if(src == null) return false;
		if(src.isFireDamage() || src.isExplosion()) return true;
		String t = src.getDamageType();
		if(t == null) return false;
		String low = t.toLowerCase();
		return low.contains("rad") || low.contains("nuke") || low.contains("nuclear")
				|| low.contains("acid") || low.contains("blast") || low.contains("burn")
				|| low.contains("laser") || low.contains("plasma");
	}

	private static NBTTagCompound ensureTag(ItemStack stack) {
		if(!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
		return stack.getTagCompound();
	}
}
