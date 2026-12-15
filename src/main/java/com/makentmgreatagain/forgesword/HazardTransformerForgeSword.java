package com.makentmgreatagain.forgesword;

import java.util.List;

import com.hbm.hazard.HazardEntry;
import com.hbm.hazard.HazardRegistry;
import com.hbm.hazard.HazardSystem;
import com.hbm.hazard.transformer.HazardTransformerBase;
import com.makentmgreatagain.hazard.CompositeTankHazardGuard;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

/**
 * 定制锻刀原生 HBM 危害词条注入器（参考 {@code HazardTransformerBrewBottle}）：
 * <ul>
 *   <li>将合金坯料、成型部件与定制剑继承自原料的<b>非地形破坏类 HBM 危害</b>
 *       （放射性、迪伽马辐射、高温/自燃、致盲）直接注入 {@link HazardSystem}，
 *       保留原版彩色词条与随身物理效果（并兼容复合材料储罐拦截）；</li>
 *   <li><b>严禁</b>保留易燃易爆（EXPLOSIVE）与遇水爆炸（HYDROACTIVE）等会炸毁地形的危害：
 *       这两类危害已在配比阶段按比例转化为高级战斗能力（百分比破甲、真实伤害与爆发增伤）。</li>
 * </ul>
 */
public class HazardTransformerForgeSword extends HazardTransformerBase {

	public static final String NBT_HAZ_RAD         = "HazRad";
	public static final String NBT_HAZ_DIGAMMA     = "HazDigamma";
	public static final String NBT_HAZ_HOT         = "HazHot";
	public static final String NBT_HAZ_BLINDING    = "HazBlinding";
	/** 被安全吸收并转化为战斗破甲/真伤的地形破坏型危害当量（易燃易爆 + 遇水反应 + 剧毒粉尘） */
	public static final String NBT_HAZ_DESTRUCTIVE = "HazDestructive";

	private static boolean installed = false;

	public static void install() {
		if(installed) return;
		for(int i = 0; i < HazardSystem.trafos.size(); i++) {
			if(HazardSystem.trafos.get(i) instanceof HazardTransformerForgeSword) {
				installed = true;
				return;
			}
		}
		HazardSystem.trafos.add(new HazardTransformerForgeSword());
		installed = true;
	}

	@Override
	public void transformPre(ItemStack stack, List<HazardEntry> entries) {}

	@Override
	public void transformPost(ItemStack stack, List<HazardEntry> entries) {
		if(stack == null || stack.getItem() == null || !stack.hasTagCompound()) return;

		float rad = 0.0F, digamma = 0.0F, hot = 0.0F, blinding = 0.0F;
		float carrierMult = 1.0F;

		if(stack.getItem() instanceof ItemAlloyBillet || stack.getItem() instanceof ItemSwordPart) {
			NBTTagCompound src = ItemAlloyBillet.getAlloyTag(stack);
			if(src == null) return;
			if(src.getBoolean("HazTracked")) {
				rad = src.getFloat(NBT_HAZ_RAD);
				digamma = src.getFloat(NBT_HAZ_DIGAMMA);
				hot = src.getFloat(NBT_HAZ_HOT);
				blinding = src.getFloat(NBT_HAZ_BLINDING);
			} else {
				ForgeMaterialRegistry.AlloyProfile p = ForgeMaterialRegistry.computeProfile(src);
				rad = p.hazRad;
				digamma = p.hazDigamma;
				hot = p.hazHot;
				blinding = p.hazBlinding;
			}
		} else if(stack.getItem() instanceof ItemCustomForgeSword) {
			NBTTagCompound src = ItemCustomForgeSword.getData(stack);
			if(src == null) return;
			if(src.hasKey("CarrierRadShield")) {
				carrierMult = Math.max(0.45F, 1.0F - src.getFloat("CarrierRadShield"));
			}
			if(src.getBoolean("HazTracked")) {
				rad = src.getFloat(NBT_HAZ_RAD);
				digamma = src.getFloat(NBT_HAZ_DIGAMMA);
				hot = src.getFloat(NBT_HAZ_HOT);
				blinding = src.getFloat(NBT_HAZ_BLINDING);
			} else {
				ItemCustomForgeSword.ComputedStats st = ItemCustomForgeSword.computeStats(stack);
				rad = st.hazRad;
				digamma = st.hazDigamma;
				hot = st.hazHot;
				blinding = st.hazBlinding;
			}
		} else {
			return;
		}

		rad *= carrierMult;
		if(rad > 0.005F) {
			entries.add(new HazardEntry(HazardRegistry.RADIATION, rad));
		}

		digamma *= carrierMult;
		if(digamma > 0.0005F) {
			entries.add(new HazardEntry(HazardRegistry.DIGAMMA, digamma));
		}

		if(hot > 0.1F) {
			entries.add(new HazardEntry(CompositeTankHazardGuard.GUARDED_HOT, hot));
		}

		if(blinding > 0.1F) {
			entries.add(new HazardEntry(CompositeTankHazardGuard.GUARDED_BLINDING, blinding));
		}
	}
}
