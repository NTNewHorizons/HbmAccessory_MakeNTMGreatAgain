package com.makentmgreatagain.alchemy_sword;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;

/**
 * 淬炼魔剑（Alchemy Sword）阶段经验晋升管理（Stage 1 ~ Stage 20）。
 *
 * <p>所有淬炼门控与基础伤害严格绑定在剑身 {@code ItemStack} NBT 的 {@code mngaAlcStage} 与 {@code mngaAlcXp} 上，
 * 与玩家自身的 {@code experienceLevel} 完全无关，且重新淬炼仅覆盖特调属性组，永久保留阶段与经验。</p>
 */
public final class AlchemySwordGrowth {

	public static final int MIN_STAGE = 1;
	public static final int MAX_STAGE = 20;

	/** 剑阶段 5+ 解锁纯基底流体淬炼 */
	public static final int STAGE_FLUID_UNLOCK = 5;
	/** 剑阶段 10+ 解锁全配料 + 催陈槽 + 三联旋钮特调淬炼 */
	public static final int STAGE_FULL_UNLOCK = 10;

	public static final String NBT_STAGE = "mngaAlcStage";
	public static final String NBT_XP    = "mngaAlcXp";

	private AlchemySwordGrowth() { }

	public static NBTTagCompound ensureTag(ItemStack stack) {
		if(stack == null) return new NBTTagCompound();
		if(!stack.hasTagCompound()) {
			stack.setTagCompound(new NBTTagCompound());
		}
		NBTTagCompound tag = stack.getTagCompound();
		if(!tag.hasKey(NBT_STAGE)) {
			tag.setInteger(NBT_STAGE, MIN_STAGE);
		}
		if(!tag.hasKey(NBT_XP)) {
			tag.setInteger(NBT_XP, 0);
		}
		return tag;
	}

	public static int getStage(ItemStack stack) {
		if(stack == null || !stack.hasTagCompound()) return MIN_STAGE;
		int st = stack.getTagCompound().getInteger(NBT_STAGE);
		if(st < MIN_STAGE) return MIN_STAGE;
		if(st > MAX_STAGE) return MAX_STAGE;
		return st;
	}

	public static void setStage(ItemStack stack, int stage) {
		if(stack == null) return;
		int clamped = Math.max(MIN_STAGE, Math.min(MAX_STAGE, stage));
		NBTTagCompound tag = ensureTag(stack);
		tag.setInteger(NBT_STAGE, clamped);
		if(clamped >= MAX_STAGE) {
			tag.setInteger(NBT_XP, 0);
		}
	}

	public static int getXp(ItemStack stack) {
		if(stack == null || !stack.hasTagCompound()) return 0;
		return Math.max(0, stack.getTagCompound().getInteger(NBT_XP));
	}

	public static boolean isMaxStage(ItemStack stack) {
		return getStage(stack) >= MAX_STAGE;
	}

	/** 当前阶段晋升至下一阶段所需的经验值（满阶返回 0）。 */
	public static int getXpRequiredForNextStage(int stage) {
		if(stage < MIN_STAGE) stage = MIN_STAGE;
		if(stage >= MAX_STAGE) return 0;
		int k = stage - 1;
		return 40 + k * 35 + k * k * 6;
	}

	/** 各阶段对应的基础近战攻击力（未计入酿造淬炼倍率与附伤）。 */
	public static float getBaseDamageForStage(int stage) {
		int s = Math.max(MIN_STAGE, Math.min(MAX_STAGE, stage));
		float base = 6.0F + (s - 1) * 3.5F;
		if(s >= 10) {
			base += (s - 9) * 2.5F;
		}
		return base;
	}

	/**
	 * 向剑身灌入经验并自动结算连续晋升。
	 *
	 * @return 实际吸收的经验值（若已满阶返回 0）
	 */
	public static int addXp(ItemStack stack, int amount, EntityPlayer owner) {
		if(stack == null || amount <= 0) return 0;
		NBTTagCompound tag = ensureTag(stack);
		int stage = getStage(stack);
		if(stage >= MAX_STAGE) {
			tag.setInteger(NBT_XP, 0);
			return 0;
		}

		int startStage = stage;
		int xp = getXp(stack) + amount;
		while(stage < MAX_STAGE) {
			int req = getXpRequiredForNextStage(stage);
			if(req <= 0 || xp < req) break;
			xp -= req;
			stage++;
		}
		if(stage >= MAX_STAGE) {
			stage = MAX_STAGE;
			xp = 0;
		}

		tag.setInteger(NBT_STAGE, stage);
		tag.setInteger(NBT_XP, xp);

		if(owner != null && !owner.worldObj.isRemote && stage > startStage) {
			owner.worldObj.playSoundAtEntity(owner, "random.levelup", 0.75F, 1.05F + (stage * 0.02F));
			ChatComponentTranslation msg = new ChatComponentTranslation(
					"mnga.alchemy_sword.stage_up", Integer.valueOf(stage), Integer.valueOf(MAX_STAGE));
			msg.getChatStyle().setColor(EnumChatFormatting.GOLD);
			owner.addChatMessage(msg);

			if(startStage < STAGE_FLUID_UNLOCK && stage >= STAGE_FLUID_UNLOCK) {
				ChatComponentTranslation unlock5 = new ChatComponentTranslation("mnga.alchemy_sword.unlock_stage5");
				unlock5.getChatStyle().setColor(EnumChatFormatting.AQUA);
				owner.addChatMessage(unlock5);
			}
			if(startStage < STAGE_FULL_UNLOCK && stage >= STAGE_FULL_UNLOCK) {
				ChatComponentTranslation unlock10 = new ChatComponentTranslation("mnga.alchemy_sword.unlock_stage10");
				unlock10.getChatStyle().setColor(EnumChatFormatting.LIGHT_PURPLE);
				owner.addChatMessage(unlock10);
			}
		}
		return amount;
	}

	/* ===================== 玩家经验精确换算（潜行右键灌注） ===================== */

	/** 计算 1.7.10 原版升级到指定等级所需的单级经验。 */
	public static int getXpBarCapForLevel(int level) {
		if(level >= 30) return 62 + (level - 30) * 7;
		if(level >= 15) return 17 + (level - 15) * 3;
		return 17;
	}

	/** 计算玩家当前实际持有的总经验值（精确依据 experienceLevel + experience 进度条）。 */
	public static int getPlayerTotalXp(EntityPlayer player) {
		if(player == null) return 0;
		int total = 0;
		int lv = Math.max(0, player.experienceLevel);
		for(int i = 0; i < lv; i++) {
			total += getXpBarCapForLevel(i);
		}
		int bar = Math.round(player.experience * getXpBarCapForLevel(lv));
		if(bar > 0) total += bar;
		return Math.max(0, total);
	}

	/** 从玩家当前经验值中精准扣除最多 {@code want} 点经验，返回实际扣除量。 */
	public static int deductPlayerXp(EntityPlayer player, int want) {
		if(player == null || want <= 0) return 0;
		int have = getPlayerTotalXp(player);
		if(have <= 0) return 0;
		int take = Math.min(have, want);
		setPlayerTotalXp(player, have - take);
		return take;
	}

	private static void setPlayerTotalXp(EntityPlayer player, int totalXp) {
		int rem = Math.max(0, totalXp);
		int lv = 0;
		while(true) {
			int cap = getXpBarCapForLevel(lv);
			if(rem < cap) break;
			rem -= cap;
			lv++;
		}
		player.experienceLevel = lv;
		player.experienceTotal = Math.max(0, totalXp);
		int cap = Math.max(1, getXpBarCapForLevel(lv));
		player.experience = (float) rem / (float) cap;
	}
}
