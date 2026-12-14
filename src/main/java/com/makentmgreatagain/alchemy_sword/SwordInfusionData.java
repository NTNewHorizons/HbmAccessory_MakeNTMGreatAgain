package com.makentmgreatagain.alchemy_sword;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

/**
 * 淬炼魔剑的最新一套特调属性组（{@code mngaSwordInfusion} 子标签）。
 *
 * <p>每次在工业酿造机重新淬炼时仅整体覆盖本对象对应的子标签，
 * 绝不触碰剑身的阶段（{@code mngaAlcStage}）与阶段经验（{@code mngaAlcXp}）。</p>
 */
public class SwordInfusionData {

	public static final String NBT_INFUSION_ROOT = "mngaSwordInfusion";

	/** 7 种核心伤害模式（由 5+ 阶段淬炼时的基底流体决定）。 */
	public enum DamageMode {
		NORMAL(0, "normal", EnumChatFormatting.WHITE),
		ACID(1, "acid", EnumChatFormatting.GREEN),
		RADIATION(2, "radiation", EnumChatFormatting.YELLOW),
		THERMAL(3, "thermal", EnumChatFormatting.GOLD),
		ELECTRIC(4, "electric", EnumChatFormatting.AQUA),
		ABSOLUTE_TRUE(5, "absolute_true", EnumChatFormatting.DARK_RED),
		DIRECT_HP(6, "direct_hp", EnumChatFormatting.LIGHT_PURPLE);

		public final int id;
		public final String key;
		public final EnumChatFormatting color;

		DamageMode(int id, String key, EnumChatFormatting color) {
			this.id = id;
			this.key = key;
			this.color = color;
		}

		public String getLocalizedName() {
			return StatCollector.translateToLocal("mnga.alchemy_sword.mode." + key);
		}

		public static DamageMode byId(int id) {
			DamageMode[] vals = values();
			if(id >= 0 && id < vals.length) return vals[id];
			return NORMAL;
		}
	}

	/* ===================== 无害化纯战斗词条位掩码 ===================== */
	/** 向心拉怪位移（源自反物质/奇点/黑洞/漩涡，绝不生成实体或毁地形） */
	public static final int TRAIT_GRAVITY_PULL    = 1 << 0;
	/** 无破坏冲击波（源自高爆/反物质/死人开关/巧克力牛奶，纯 AOE 伤害与击退，零方块破坏） */
	public static final int TRAIT_SHOCKWAVE       = 1 << 1;
	/** 禁疗百分比流血（源自白砷/毒素/恶魔核心/DRX） */
	public static final int TRAIT_ANTI_HEAL_BLEED = 1 << 2;
	/** 电弧麻痹（源自 EMP/电离子/雷电原料，短时定身并强化链式电弧） */
	public static final int TRAIT_ARC_PARALYZE    = 1 << 3;
	/** 混沌伤害倍率波动（源自故障物品，0.65x ~ 1.85x 挥砍浮动） */
	public static final int TRAIT_CHAOS_MULT      = 1 << 4;
	/** 挑飞坠落真伤（源自耐摔合金/异星晶，挑飞敌人并在落地时追加坠落真伤） */
	public static final int TRAIT_LAUNCH_FALL     = 1 << 5;
	/** 可控双刃剑自伤（源自死人开关/迪伽马/恶魔核心，增伤并扣除自身可控少量血量，最低保留 2 HP） */
	public static final int TRAIT_DOUBLE_EDGE     = 1 << 6;
	/** 极寒碎甲（源自低温流体/冰窖催陈，迟缓敌人并对迟缓目标触发碎冰增伤） */
	public static final int TRAIT_CRYO_SHATTER    = 1 << 7;
	/** 生命虹吸（源自草本/鲜果/补益原料，按命中伤害回复生命） */
	public static final int TRAIT_LIFESTEAL       = 1 << 8;
	/** 护体圣佑（源自粉金苹果/铅盾催陈，命中赋予短时抗性与吸收护盾） */
	public static final int TRAIT_AEGIS_WARD      = 1 << 9;
	/** 蓝闪辐射脉冲（源自恶魔核心/放射源催陈，纯实体小范围辐射脉冲，绝不污染区块） */
	public static final int TRAIT_RAD_BURST       = 1 << 10;

	public static final int TRAIT_COUNT = 11;

	public boolean fullInfusion = false; // false = 阶段5+纯流体淬炼, true = 阶段10+全配料特调
	public DamageMode damageMode = DamageMode.NORMAL;
	public String fluidName = "WATER";
	public int routeId = 0;
	public int tempTier = 0;
	public int agingTier = 0;
	public int accentColor = 0x70D8FF;

	public float damageMultiplier = 1.0F;
	public float bonusFlatDamage = 0.0F;
	public float armorShred = 0.0F;      // 0.0 .. 0.65 (酸蚀破甲/减甲比例)
	public float radPerHit = 0.0F;       // 命中叠加实体辐射量
	public float thermalSeconds = 0.0F;  // 点燃时长 (秒)
	public float directHpFlat = 0.0F;    // DIRECT_HP 固定扣血
	public float directHpPct = 0.0F;     // DIRECT_HP 最大生命百分比 (0.0 .. 0.10)
	public float chainRange = 0.0F;      // 电弧跳跃半径
	public int chainTargets = 0;         // 电弧跳跃目标数
	public float lifestealRatio = 0.0F;  // 生命虹吸比例 (0.0 .. 0.22)
	public float selfDamagePct = 0.0F;   // 可控双刃剑自伤比例 (0.0 .. 0.06)
	public int traitMask = 0;

	public final List<String> ingredientNames = new ArrayList<String>(3);

	public boolean hasTrait(int flag) {
		return (this.traitMask & flag) != 0;
	}

	public void addTrait(int flag) {
		this.traitMask |= flag;
	}

	public static boolean hasInfusion(ItemStack stack) {
		return stack != null && stack.hasTagCompound() && stack.getTagCompound().hasKey(NBT_INFUSION_ROOT);
	}

	public static SwordInfusionData readFromStack(ItemStack stack) {
		if(!hasInfusion(stack)) return null;
		return readFromNBT(stack.getTagCompound().getCompoundTag(NBT_INFUSION_ROOT));
	}

	/** 仅覆盖剑身上的特调属性子标签，绝对保留 mngaAlcStage 与 mngaAlcXp。 */
	public void writeToStack(ItemStack stack) {
		if(stack == null) return;
		NBTTagCompound root = AlchemySwordGrowth.ensureTag(stack);
		root.setTag(NBT_INFUSION_ROOT, writeToNBT());
	}

	public NBTTagCompound writeToNBT() {
		NBTTagCompound tag = new NBTTagCompound();
		tag.setBoolean("full", this.fullInfusion);
		tag.setByte("mode", (byte) this.damageMode.id);
		tag.setString("fluid", this.fluidName != null ? this.fluidName : "WATER");
		tag.setByte("route", (byte) this.routeId);
		tag.setByte("temp", (byte) this.tempTier);
		tag.setByte("aging", (byte) this.agingTier);
		tag.setInteger("color", this.accentColor);
		tag.setFloat("dmgMul", this.damageMultiplier);
		tag.setFloat("flatDmg", this.bonusFlatDamage);
		tag.setFloat("shred", this.armorShred);
		tag.setFloat("rad", this.radPerHit);
		tag.setFloat("fire", this.thermalSeconds);
		tag.setFloat("dhpFlat", this.directHpFlat);
		tag.setFloat("dhpPct", this.directHpPct);
		tag.setFloat("chainR", this.chainRange);
		tag.setByte("chainN", (byte) this.chainTargets);
		tag.setFloat("leech", this.lifestealRatio);
		tag.setFloat("selfDmg", this.selfDamagePct);
		tag.setInteger("traits", this.traitMask);

		NBTTagList ingList = new NBTTagList();
		for(int i = 0; i < this.ingredientNames.size() && i < 3; i++) {
			String s = this.ingredientNames.get(i);
			if(s != null && s.length() > 0) {
				ingList.appendTag(new NBTTagString(s));
			}
		}
		tag.setTag("ings", ingList);
		return tag;
	}

	public static SwordInfusionData readFromNBT(NBTTagCompound tag) {
		if(tag == null) return null;
		SwordInfusionData d = new SwordInfusionData();
		d.fullInfusion = tag.getBoolean("full");
		d.damageMode = DamageMode.byId(tag.getByte("mode") & 0xFF);
		d.fluidName = tag.hasKey("fluid") ? tag.getString("fluid") : "WATER";
		d.routeId = tag.getByte("route") & 0xFF;
		d.tempTier = tag.getByte("temp") & 0xFF;
		d.agingTier = tag.getByte("aging") & 0xFF;
		d.accentColor = tag.hasKey("color") ? tag.getInteger("color") : 0x70D8FF;
		d.damageMultiplier = tag.hasKey("dmgMul") ? tag.getFloat("dmgMul") : 1.0F;
		d.bonusFlatDamage = tag.getFloat("flatDmg");
		d.armorShred = tag.getFloat("shred");
		d.radPerHit = tag.getFloat("rad");
		d.thermalSeconds = tag.getFloat("fire");
		d.directHpFlat = tag.getFloat("dhpFlat");
		d.directHpPct = tag.getFloat("dhpPct");
		d.chainRange = tag.getFloat("chainR");
		d.chainTargets = tag.getByte("chainN") & 0xFF;
		d.lifestealRatio = tag.getFloat("leech");
		d.selfDamagePct = tag.getFloat("selfDmg");
		d.traitMask = tag.getInteger("traits");

		if(tag.hasKey("ings", 9)) {
			NBTTagList list = tag.getTagList("ings", 8);
			for(int i = 0; i < list.tagCount() && i < 3; i++) {
				String s = list.getStringTagAt(i);
				if(s != null && s.length() > 0) {
					d.ingredientNames.add(s);
				}
			}
		}
		return d;
	}

	public static String getTraitKey(int bitIndex) {
		switch(bitIndex) {
		case 0:  return "gravity_pull";
		case 1:  return "shockwave";
		case 2:  return "anti_heal_bleed";
		case 3:  return "arc_paralyze";
		case 4:  return "chaos_mult";
		case 5:  return "launch_fall";
		case 6:  return "double_edge";
		case 7:  return "cryo_shatter";
		case 8:  return "lifesteal";
		case 9:  return "aegis_ward";
		case 10: return "rad_burst";
		default: return "unknown";
		}
	}

	public static String getLocalizedTraitName(int bitIndex) {
		return StatCollector.translateToLocal("mnga.alchemy_sword.trait." + getTraitKey(bitIndex));
	}
}
