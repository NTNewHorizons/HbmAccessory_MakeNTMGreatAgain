package com.makentmgreatagain.forgesword;

/**
 * 16 种定制锻刀部件造型定义（Meta 0..15）。
 * <p>模具与灰度部件贴图统一位于 {@code assets/makentmgreatagain/textures/items/sword/}。</p>
 */
public enum SwordPartType {

	// ---- 托手 (Pommel, 0..2, Pass 0) ----
	POMMEL_PLAIN(0, SlotCategory.POMMEL, "pommel_plain", 0.00F, 0.00F, 0.00F, 0.08F, 0.12F),
	POMMEL_TAIL(1, SlotCategory.POMMEL, "pommel_tail", 0.03F, 0.10F, 0.05F, 0.00F, 0.02F),
	POMMEL_CURVED_TAIL(2, SlotCategory.POMMEL, "pommel_curved_tail", 0.06F, 0.04F, 0.03F, 0.04F, 0.04F),

	// ---- 把手 (Grip, 3..6, Pass 1) ----
	GRIP_STANDARD(3, SlotCategory.GRIP, "grip_standard", 0.00F, 0.00F, 0.00F, 0.10F, 0.10F),
	GRIP_LONG(4, SlotCategory.GRIP, "grip_long", 0.14F, -0.08F, 0.06F, 0.08F, 0.04F),
	GRIP_KATANA(5, SlotCategory.GRIP, "grip_katana", 0.02F, 0.18F, 0.05F, -0.04F, 0.05F),
	GRIP_CURVED(6, SlotCategory.GRIP, "grip_curved", 0.06F, 0.10F, 0.04F, 0.00F, 0.04F),

	// ---- 护手 (Guard, 7..10, Pass 3, 可选) ----
	GUARD_STRAIGHT(7, SlotCategory.GUARD, "guard_straight", 0.02F, 0.00F, 0.00F, 0.12F, 0.12F),
	GUARD_UP(8, SlotCategory.GUARD, "guard_up", 0.05F, 0.02F, 0.12F, 0.04F, 0.04F),
	GUARD_S_CURVE(9, SlotCategory.GUARD, "guard_s_curve", 0.02F, 0.12F, 0.04F, 0.02F, 0.08F),
	GUARD_WING_UP(10, SlotCategory.GUARD, "guard_wing_up", 0.12F, -0.04F, 0.05F, 0.08F, 0.16F),

	// ---- 剑刃 (Blade, 11..15, Pass 2) ----
	BLADE_VANILLA(11, SlotCategory.BLADE, "blade_vanilla", 1.00F, 1.00F, 0.05F, 1.10F, 1.00F),
	BLADE_LONG_WC(12, SlotCategory.BLADE, "blade_long_wc", 1.24F, 0.88F, 0.20F, 1.25F, 1.05F),
	BLADE_CURVED(13, SlotCategory.BLADE, "blade_curved", 1.08F, 1.12F, 0.08F, 1.00F, 1.00F),
	BLADE_KRIS(14, SlotCategory.BLADE, "blade_kris", 1.05F, 1.06F, 0.12F, 0.94F, 0.96F),
	BLADE_KATANA(15, SlotCategory.BLADE, "blade_katana", 1.02F, 1.24F, 0.18F, 0.88F, 0.95F);

	public enum SlotCategory {
		POMMEL("pommel"),
		GRIP("grip"),
		GUARD("guard"),
		BLADE("blade");

		public final String key;

		SlotCategory(String key) {
			this.key = key;
		}
	}

	public static final SwordPartType[] VALUES = values();

	public final int meta;
	public final SlotCategory category;
	public final String id;
	/** 剑刃为乘数（~1.0），其余部件为加权增幅（例如 +0.14 = +14%） */
	public final float damageMod;
	/** 剑刃为乘数，其余部件为攻速增幅 */
	public final float speedMod;
	/** 额外破甲率（0..1） */
	public final float pierceBonus;
	/** 剑刃为耐久乘数，其余部件为耐久增幅 */
	public final float durabilityMod;
	/** 剑刃为稳定度乘数，其余部件为稳定度增幅 */
	public final float stabilityMod;

	SwordPartType(int meta, SlotCategory category, String id,
			float damageMod, float speedMod, float pierceBonus,
			float durabilityMod, float stabilityMod) {
		this.meta = meta;
		this.category = category;
		this.id = id;
		this.damageMod = damageMod;
		this.speedMod = speedMod;
		this.pierceBonus = pierceBonus;
		this.durabilityMod = durabilityMod;
		this.stabilityMod = stabilityMod;
	}

	public static SwordPartType byMeta(int meta) {
		if(meta < 0 || meta >= VALUES.length) return BLADE_VANILLA;
		return VALUES[meta];
	}

	public static SwordPartType byId(String id) {
		if(id == null) return null;
		for(int i = 0; i < VALUES.length; i++) {
			if(VALUES[i].id.equals(id)) return VALUES[i];
		}
		return null;
	}

	public String getMoldIconName() {
		return "makentmgreatagain:sword/mold_" + this.id;
	}

	public String getPartIconName() {
		return "makentmgreatagain:sword/part_" + this.id;
	}

	/** 独立部件物品图标（32×32 居中放大版，专供 ItemSwordPart 在物品栏/NEI 显示） */
	public String getCenteredPartIconName() {
		return "makentmgreatagain:sword/item_part_" + this.id;
	}

	public String getTraitLangKey() {
		return "mnga.forgesword.part_trait." + this.id;
	}

	public int getRecommendedForgeHits() {
		switch(this) {
		case BLADE_LONG_WC: return 12;
		case BLADE_KATANA:  return 8;
		case BLADE_CURVED:  return 9;
		case BLADE_KRIS:    return 10;
		default:            return 10;
		}
	}
}
