package com.makentmgreatagain.herosword;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

/**
 * 英雄剑轻量战斗状态辅助（三连节奏 / 瞬时弹反 / 高阶鸣锋 / 冷却缩减）。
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

	/** 潜行+右键弹反宽容窗口：0.5 秒 (10 ticks) */
	public static final long PARRY_WINDOW_TICKS = 10L;
	/** 弹反独立冷却：2.25 秒 (45 ticks) */
	public static final long PARRY_COOLDOWN_TICKS = 45L;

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

	/** 尝试开启 0.5 秒瞬时弹反窗口。 */
	public static boolean tryStartParry(ItemStack stack, World world) {
		if(stack == null || world == null) return false;
		NBTTagCompound tag = ensureTag(stack);
		long now = world.getTotalWorldTime();
		if(now < tag.getLong(NBT_PARRY_CD)) return false;
		tag.setLong(NBT_PARRY_UNTIL, now + PARRY_WINDOW_TICKS);
		tag.setLong(NBT_PARRY_CD, now + PARRY_COOLDOWN_TICKS);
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

	/** 缩短主技能剩余冷却（12 阶命中减 CD / 弹反减半 CD 复用）。 */
	public static void reduceSkillCooldown(ItemStack stack, World world, int reduceTicks) {
		if(stack == null || world == null || reduceTicks <= 0 || !stack.hasTagCompound()) return;
		NBTTagCompound tag = stack.getTagCompound();
		long now = world.getTotalWorldTime();
		long ready = tag.getLong(ItemHeroSword.NBT_SKILL_READY_TICK);
		if(ready > now) {
			tag.setLong(ItemHeroSword.NBT_SKILL_READY_TICK, Math.max(now, ready - reduceTicks));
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
