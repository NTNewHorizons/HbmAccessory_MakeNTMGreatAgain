package com.makentmgreatagain.forgesword;

/**
 * 定制锻刀原料危害 NBT 键定义。
 * <p>原料的 HBM 原生危害（放射性、迪伽马、高温、致盲、爆炸/遇水反应）不再以随身 Debuff 挂给持有者，
 * 而是全部安全记录在 NBT 中，并等同转化为成品武器的命中攻击属性（见 {@code ForgeSwordEventHandler}）。</p>
 */
public final class HazardTransformerForgeSword {

	public static final String NBT_HAZ_RAD         = "HazRad";
	public static final String NBT_HAZ_DIGAMMA     = "HazDigamma";
	public static final String NBT_HAZ_HOT         = "HazHot";
	public static final String NBT_HAZ_BLINDING    = "HazBlinding";
	/** 被安全吸收并转化为战斗破甲/真伤的地形破坏型危害当量（易燃易爆 + 遇水反应 + 剧毒粉尘） */
	public static final String NBT_HAZ_DESTRUCTIVE = "HazDestructive";

	private HazardTransformerForgeSword() {}
}
