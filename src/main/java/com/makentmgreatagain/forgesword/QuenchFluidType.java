package com.makentmgreatagain.forgesword;

import java.util.Locale;

import com.hbm.inventory.FluidContainerRegistry;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.trait.FT_Corrosive;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidContainerRegistry.FluidContainerData;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidBlock;
import net.minecraftforge.fluids.IFluidContainerItem;

/**
 * 可选流体淬火类型与淬裂报废算法。
 * <p>自然风冷（NONE）零报废风险、高耐久；流体淬火可赋予强力伤害/特效，但受入液温度、流体剧烈度与合金韧性制约。</p>
 */
public enum QuenchFluidType {

	NONE("none", 0xFFFFFF, 0.00F, 1.25F, 1.00F, 0.00F, 0.00F, ForgeMaterialRegistry.DamageAffinity.PHYSICAL),
	OIL("oil", 0xB88A44, 0.14F, 1.32F, 1.07F, 0.03F, 0.10F, ForgeMaterialRegistry.DamageAffinity.PHYSICAL),
	WATER("water", 0x62C8FF, 0.24F, 0.94F, 1.15F, 0.10F, 0.00F, ForgeMaterialRegistry.DamageAffinity.PHYSICAL),
	HEAVY_WATER("heavy_water", 0x55B8E8, 0.28F, 1.00F, 1.16F, 0.12F, 0.02F, ForgeMaterialRegistry.DamageAffinity.RADIATION),
	ACID("acid", 0x9EE84A, 0.34F, 0.88F, 1.12F, 0.18F, -0.05F, ForgeMaterialRegistry.DamageAffinity.ACID),
	LIQUID_METAL("liquid_metal", 0xD8D8E6, 0.38F, 1.14F, 1.18F, 0.16F, 0.04F, ForgeMaterialRegistry.DamageAffinity.ACID),
	CRYO("cryo", 0x8DF5FF, 0.44F, 0.78F, 1.24F, 0.15F, -0.08F, ForgeMaterialRegistry.DamageAffinity.ARC),
	BALEFIRE("balefire", 0x66FF44, 0.54F, 0.85F, 1.28F, 0.16F, -0.14F, ForgeMaterialRegistry.DamageAffinity.FIRE),
	DIGAMMA("digamma", 0xFF3344, 0.68F, 0.74F, 1.32F, 0.28F, -0.22F, ForgeMaterialRegistry.DamageAffinity.TRUE_DMG);

	public static final QuenchFluidType[] VALUES = values();

	public final String id;
	public final int glowRgb;
	/** 流体淬火剧烈度（0 = 无风险，越高越容易淬裂） */
	public final float severity;
	/** 耐久倍率 */
	public final float durabilityMult;
	/** 伤害倍率 */
	public final float damageMult;
	/** 额外破甲率 */
	public final float pierceBonus;
	/** 稳定度修正 */
	public final float stabilityDelta;
	/** 淬火赋予的伤害倾向 */
	public final ForgeMaterialRegistry.DamageAffinity affinity;

	QuenchFluidType(String id, int glowRgb, float severity, float durabilityMult,
			float damageMult, float pierceBonus, float stabilityDelta,
			ForgeMaterialRegistry.DamageAffinity affinity) {
		this.id = id;
		this.glowRgb = glowRgb;
		this.severity = severity;
		this.durabilityMult = durabilityMult;
		this.damageMult = damageMult;
		this.pierceBonus = pierceBonus;
		this.stabilityDelta = stabilityDelta;
		this.affinity = affinity;
	}

	public static QuenchFluidType byId(String id) {
		if(id == null || id.isEmpty()) return NONE;
		for(int i = 0; i < VALUES.length; i++) {
			if(VALUES[i].id.equals(id)) return VALUES[i];
		}
		return NONE;
	}

	public String getNameKey() {
		return "mnga.forgesword.quench." + this.id;
	}

	public String getDescKey() {
		return "mnga.forgesword.quench." + this.id + ".desc";
	}

	/**
	 * 综合计算淬裂报废概率（0.0..0.90）：
	 * 入液温度越高、流体越剧烈，风险越大；剑刃韧性与稳定度可大幅压低淬裂概率。
	 */
	public float computeCrackChance(float entryTempC, float maxTempC, float bladeToughness, float stability) {
		if(this == NONE || this.severity <= 0.0F) return 0.0F;
		float maxT = Math.max(400.0F, maxTempC);
		float heatRatio = Math.max(0.25F, Math.min(1.10F, entryTempC / maxT));
		// 热冲击项：温度贴近上限时热应力显著上升
		float thermalShock = this.severity * (0.55F + 0.70F * heatRatio);
		// 韧性与稳定度保护：高韧性/高稳定合金能稳稳扛住激烈淬火
		float protection = Math.max(0.0F, (bladeToughness - 0.70F) * 0.22F + (stability - 0.70F) * 0.16F);
		float raw = thermalShock - protection;
		// 油淬在高韧性下可做到近乎零风险；迪伽马最低仍保留 6% 淬裂风险
		float minFloor = (this == DIGAMMA) ? 0.06F : (this == BALEFIRE ? 0.03F : 0.0F);
		if(raw < minFloor) raw = minFloor;
		if(raw > 0.88F) raw = 0.88F;
		return raw;
	}

	/** 解析世界流体方块为淬火类型（不识别则返回 null）。 */
	public static QuenchFluidType fromWorldBlock(Block block) {
		if(block == null || block == Blocks.air) return null;
		if(block == Blocks.water || block == Blocks.flowing_water) return WATER;
		if(block == com.makentmgreatagain.init.ModBlocks.acid_nuclear_seawater) return ACID;

		if(block instanceof IFluidBlock) {
			net.minecraftforge.fluids.Fluid fl = ((IFluidBlock) block).getFluid();
			if(fl != null && fl.getName() != null) {
				QuenchFluidType byName = fromFluidName(fl.getName());
				if(byName != null) return byName;
			}
		}

		String unloc = block.getUnlocalizedName();
		if(unloc != null) {
			QuenchFluidType byName = fromFluidName(unloc);
			if(byName != null) return byName;
		}
		if(block.getMaterial() == Material.water) return WATER;
		return null;
	}

	/** 解析物品栏流体容器（原版桶、HBM 储罐/桶/罐/胶囊、Forge 流体容器）为淬火类型。 */
	public static QuenchFluidType fromFluidContainer(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return null;
		if(stack.getItem() == Items.water_bucket) return WATER;

		// 1. HBM FluidContainerRegistry（兼容所有 HBM 储罐/桶/罐/胶囊及航天版容器）
		try {
			FluidType hbmFt = FluidContainerRegistry.getFluidType(stack);
			if(hbmFt != null && hbmFt != Fluids.NONE) {
				QuenchFluidType q = fromHbmFluid(hbmFt);
				if(q != null) return q;
			}
		} catch(Throwable ignored) {}

		// 2. Forge IFluidContainerItem / FluidContainerRegistry
		if(stack.getItem() instanceof IFluidContainerItem) {
			FluidStack fs = ((IFluidContainerItem) stack.getItem()).getFluid(stack);
			if(fs != null && fs.getFluid() != null && fs.amount >= 250) {
				QuenchFluidType q = fromFluidName(fs.getFluid().getName());
				if(q != null) return q;
			}
		}
		FluidStack ffs = net.minecraftforge.fluids.FluidContainerRegistry.getFluidForFilledItem(stack);
		if(ffs != null && ffs.getFluid() != null) {
			return fromFluidName(ffs.getFluid().getName());
		}

		// 3. 欧罗巴强酸玻璃瓶/酸海桶兜底
		String unloc = stack.getUnlocalizedName();
		if(unloc != null) {
			String low = unloc.toLowerCase(Locale.ROOT);
			if(low.contains("acid_carboy") || low.contains("pitcher_acid")) return ACID;
		}
		return null;
	}

	/** 获取流体容器消耗后返还的空容器（可能为 null）。 */
	public static ItemStack getEmptyContainerAfterQuench(ItemStack stack) {
		if(stack == null) return null;
		if(stack.getItem() == Items.water_bucket) return new ItemStack(Items.bucket, 1);
		try {
			ItemStack empty = FluidContainerRegistry.getEmptyContainer(stack);
			if(empty != null) return empty.copy();
		} catch(Throwable ignored) {}
		if(stack.getItem().hasContainerItem(stack)) {
			return stack.getItem().getContainerItem(stack);
		}
		for(FluidContainerData data : net.minecraftforge.fluids.FluidContainerRegistry.getRegisteredFluidContainerData()) {
			if(data != null && data.filledContainer != null && data.filledContainer.isItemEqual(stack)) {
				return data.emptyContainer != null ? data.emptyContainer.copy() : null;
			}
		}
		return null;
	}

	/** 提取容器内流体的实际颜色（优先 HBM FluidType#getColor），失败时回退到 QuenchFluidType 默认光色。 */
	public static int getContainerFluidColor(ItemStack stack, QuenchFluidType fallback) {
		int fb = (fallback != null) ? fallback.glowRgb : 0xFFFFFF;
		if(stack == null || stack.getItem() == null) return fb;
		try {
			FluidType hbmFt = FluidContainerRegistry.getFluidType(stack);
			if(hbmFt != null && hbmFt != Fluids.NONE) {
				int c = hbmFt.getColor() & 0xFFFFFF;
				if(c != 0) return c;
			}
		} catch(Throwable ignored) {}
		if(stack.getItem() instanceof IFluidContainerItem) {
			FluidStack fs = ((IFluidContainerItem) stack.getItem()).getFluid(stack);
			if(fs != null && fs.getFluid() != null) {
				int c = fs.getFluid().getColor(fs) & 0xFFFFFF;
				if(c != 0 && c != 0xFFFFFF) return c;
			}
		}
		FluidStack ffs = net.minecraftforge.fluids.FluidContainerRegistry.getFluidForFilledItem(stack);
		if(ffs != null && ffs.getFluid() != null) {
			int c = ffs.getFluid().getColor(ffs) & 0xFFFFFF;
			if(c != 0 && c != 0xFFFFFF) return c;
		}
		return fb;
	}

	public static QuenchFluidType fromHbmFluid(FluidType ft) {
		if(ft == null || ft == Fluids.NONE) return null;
		QuenchFluidType byName = fromFluidName(ft.getName());
		if(byName != null) return byName;
		if(ft.hasTrait(FT_Corrosive.class)) return ACID;
		return null;
	}

	public static QuenchFluidType fromFluidName(String rawName) {
		if(rawName == null || rawName.isEmpty()) return null;
		String s = rawName.toUpperCase(Locale.ROOT);
		if(s.contains("DIGAMMA") || s.contains("DRX")) return DIGAMMA;
		if(s.contains("BALEFIRE")) return BALEFIRE;
		if(s.contains("HEAVYWATER") || s.contains("HEAVY_WATER") || s.contains("D2O")) return HEAVY_WATER;
		if(s.contains("MERCURY") || s.contains("MOLTEN") || s.contains("LIQUID_METAL")) return LIQUID_METAL;
		if(s.contains("CRYOGEL") || s.contains("NITROGEN") || s.contains("PERFLUOR") || s.contains("COOLANT")
				|| s.contains("HELIUM3") || s.contains("HELIUM4") || s.contains("OXYGEN_LIQ")) {
			if(!s.contains("HOT")) return CRYO;
		}
		if(s.contains("ACID") || s.contains("PEROXIDE") || s.contains("SCHRABIDIC")
				|| s.contains("SAS3") || s.contains("DEATH") || s.contains("WATZ")
				|| s.contains("VITRIOL") || s.contains("HCL") || s.contains("HF")) {
			return ACID;
		}
		if(s.contains("OIL") || s.contains("LUBRICANT") || s.contains("SMEAR")
				|| s.contains("BITUMEN") || s.contains("DIESEL") || s.contains("KEROSENE")
				|| s.contains("NAPHTHA") || s.contains("PETROIL")) {
			return OIL;
		}
		if(s.contains("WATER") || s.contains("BRINE")) {
			return WATER;
		}
		return null;
	}
}
