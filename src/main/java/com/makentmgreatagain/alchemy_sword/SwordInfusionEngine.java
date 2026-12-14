package com.makentmgreatagain.alchemy_sword;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import com.hbm.hazard.HazardRegistry;
import com.hbm.hazard.HazardSystem;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.trait.FT_Combustible;
import com.hbm.inventory.fluid.trait.FT_Corrosive;
import com.hbm.inventory.fluid.trait.FT_Flammable;
import com.hbm.inventory.fluid.trait.FT_Poison;
import com.hbm.inventory.fluid.trait.FT_Toxin;
import com.hbm.inventory.fluid.trait.FT_VentRadiation;
import com.hbm.inventory.fluid.trait.FluidTraitSimple;
import com.makentmgreatagain.alchemy_sword.SwordInfusionData.DamageMode;
import com.makentmgreatagain.brew.BrewData;
import com.makentmgreatagain.brew.BrewRegistry;
import com.makentmgreatagain.brew.BrewRegistry.FluidProfile;
import com.makentmgreatagain.brew.BrewRegistry.IngredientProfile;
import com.makentmgreatagain.init.ModFluids;
import com.makentmgreatagain.items.ItemIndustrialBottle;

import api.hbm.energymk2.IBatteryItem;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;

/**
 * 淬炼魔剑（Alchemy Sword）工业酿造淬炼属性引擎。
 *
 * <p>核心规则：</p>
 * <ul>
 *   <li>剑阶段 {@code 5..9}：仅扫描基底流体决定核心 {@link DamageMode} 与基础属性倾向；</li>
 *   <li>剑阶段 {@code 10..20}：叠加 1~3 格配料、催陈槽与三联旋钮，输出完整特调倍率与纯战斗词条；</li>
 *   <li><b>安全红线</b>：所有危险原料与酿酒危害标记（反物质、奇点、黑洞、迪伽马、EMP、恶魔核心、
 *       白砷、故障物品、耐摔合金、死人开关等）一律无害化转为纯战斗词条，绝不破坏方块、不生成漩涡/黑洞/类星体、
 *       不触发爆炸、不污染区块。</li>
 * </ul>
 */
public final class SwordInfusionEngine {

	private static final Object MISS = new Object();
	private static final Map<String, Object> HBM_ITEM_CACHE = new HashMap<String, Object>();

	private SwordInfusionEngine() { }

	public static SwordInfusionData evaluate(int swordStage, FluidType baseFluid,
			ItemStack[] ingredients, ItemStack catalyst,
			int routeId, int tempTier, int agingTier) {
		BrewRegistry.init();

		SwordInfusionData out = new SwordInfusionData();
		boolean full = swordStage >= AlchemySwordGrowth.STAGE_FULL_UNLOCK;
		out.fullInfusion = full;
		out.routeId = clampInt(routeId, 0, 3);
		out.tempTier = clampInt(tempTier, 0, 3);
		out.agingTier = clampInt(agingTier, 0, 3);

		FluidType fluid = (baseFluid != null && baseFluid != Fluids.NONE) ? baseFluid : Fluids.WATER;
		out.fluidName = fluid.getName() != null ? fluid.getName() : "WATER";
		out.accentColor = fluid.getColor() != 0 ? (fluid.getColor() & 0xFFFFFF) : 0x70D8FF;

		// 1. 基底流体判定核心 DamageMode 与基础属性倾向（阶段 5+ 生效）
		applyBaseFluid(fluid, out);

		// 2. 剑阶段 10+ 解锁：三联旋钮 + 催陈槽 + 1~3 格自由配料
		if(full) {
			applyTripleDials(out);
			applyCatalyst(catalyst, out);
			if(ingredients != null) {
				for(int i = 0; i < ingredients.length && i < 3; i++) {
					ItemStack ing = ingredients[i];
					if(ing != null && ing.getItem() != null && ing.stackSize > 0) {
						applyIngredient(ing, out);
					}
				}
			}
		} else {
			// 阶段 5..9 仅允许基底流体淬炼，保持基础形态（仅保留流体自身赋予的低温/引力/剧毒特性）
			out.ingredientNames.clear();
		}

		// 3. 统一数值收敛与平衡封顶
		clampData(out);
		return out;
	}

	/* ===================== 1. 基底流体扫描（阶段 5+） ===================== */

	private static void applyBaseFluid(FluidType ft, SwordInfusionData out) {
		String name = ft.getName() != null ? ft.getName().toUpperCase(Locale.ROOT) : "";

		// A. 绝对真伤（ModDamageSource.digamma 无视护甲）：迪伽马、星核流、反Sa326、反物质
		boolean isDigamma = name.contains("DIGAMMA");
		boolean isAmat = ft == Fluids.AMAT || ft.hasTrait(FluidTraitSimple.FT_Amat.class)
				|| name.contains("AMAT") || name.contains("ANTIMATTER");
		boolean isStellarOrAschrab = ft == Fluids.STELLAR_FLUX || ft == Fluids.ASCHRAB
				|| name.contains("STELLAR") || name.contains("ASCHRAB");
		if(isDigamma || isAmat || isStellarOrAschrab) {
			out.damageMode = DamageMode.ABSOLUTE_TRUE;
			out.damageMultiplier = isDigamma ? 1.32F : 1.24F;
			out.bonusFlatDamage = isDigamma ? 5.0F : 3.5F;
			if(isDigamma) {
				out.accentColor = 0xCC1E1E;
				out.addTrait(SwordInfusionData.TRAIT_DOUBLE_EDGE);
				out.selfDamagePct += 0.025F;
			} else if(isAmat) {
				out.accentColor = 0xE6399B;
				out.addTrait(SwordInfusionData.TRAIT_GRAVITY_PULL);
			} else {
				out.accentColor = 0xFF6A2B;
			}
			return;
		}

		// B. 直接扣血（固定真伤 + 目标最大生命百分比直接扣减）：铯蓝奇点液、野火、鲜血、经验汁、异星甘露、直伤毒素
		boolean hasDirectToxin = false;
		if(ft.hasTrait(FT_Toxin.class)) {
			FT_Toxin tox = ft.getTrait(FT_Toxin.class);
			if(tox != null && tox.entries != null) {
				for(FT_Toxin.ToxinEntry entry : tox.entries) {
					if(entry instanceof FT_Toxin.ToxinDirectDamage) {
						hasDirectToxin = true;
						break;
					}
				}
			}
		}
		boolean isDirectFluid = ft == Fluids.SCHRABIDIC || ft == Fluids.BALEFIRE || ft == Fluids.BLOOD
				|| ft == Fluids.XPJUICE || hasDirectToxin
				|| name.contains("EUPHEMIUM") || name.contains("BALEFIRE") || name.contains("XEN_NECTAR")
				|| name.contains("DRX");
		if(isDirectFluid) {
			out.damageMode = DamageMode.DIRECT_HP;
			out.damageMultiplier = 1.16F;
			if(ft == Fluids.SCHRABIDIC || name.contains("EUPHEMIUM") || name.contains("DRX")) {
				out.directHpFlat = 6.0F;
				out.directHpPct = 0.045F;
				out.radPerHit = 12.0F;
			} else if(ft == Fluids.BALEFIRE || name.contains("BALEFIRE")) {
				out.directHpFlat = 5.5F;
				out.directHpPct = 0.040F;
				out.thermalSeconds = 5.0F;
				out.radPerHit = 14.0F;
			} else if(ft == Fluids.BLOOD) {
				out.directHpFlat = 4.0F;
				out.directHpPct = 0.032F;
				out.addTrait(SwordInfusionData.TRAIT_LIFESTEAL);
				out.lifestealRatio += 0.08F;
			} else if(ft == Fluids.XPJUICE) {
				out.directHpFlat = 4.5F;
				out.directHpPct = 0.035F;
				out.bonusFlatDamage = 2.0F;
			} else {
				out.directHpFlat = 4.5F;
				out.directHpPct = 0.035F;
			}
			return;
		}

		// C. 电弧连锁（ELECTRIC）：离子凝胶、等离子体、水银、含电/弧名称流体
		boolean isElectric = ft == Fluids.IONGEL || ft.hasTrait(FluidTraitSimple.FT_Plasma.class)
				|| ft == Fluids.MERCURY
				|| name.contains("PLASMA") || name.contains("ION") || name.contains("TESLA");
		if(isElectric) {
			out.damageMode = DamageMode.ELECTRIC;
			out.damageMultiplier = 1.18F;
			out.bonusFlatDamage = 3.0F;
			boolean isPlasma = ft.hasTrait(FluidTraitSimple.FT_Plasma.class) || name.contains("PLASMA");
			out.chainRange = isPlasma ? 6.5F : 5.0F;
			out.chainTargets = isPlasma ? 4 : 3;
			if("PLASMA_BF".equals(name)) {
				out.radPerHit = 16.0F;
			}
			return;
		}

		// D. 酸蚀破甲（ACID）：任意带 FT_Corrosive 特性的流体（硫酸、硝酸、氢氟酸、过氧化氢、欧罗巴酸海等）
		if(ft.hasTrait(FT_Corrosive.class)) {
			FT_Corrosive corr = ft.getTrait(FT_Corrosive.class);
			int rating = corr != null ? Math.max(10, Math.min(100, corr.getRating())) : 40;
			out.damageMode = DamageMode.ACID;
			out.armorShred = Math.min(0.50F, 0.16F + rating * 0.0032F);
			out.damageMultiplier = 1.12F + rating * 0.0014F;
			out.bonusFlatDamage = 2.0F + rating * 0.03F;
			return;
		}

		// E. 辐射穿透（RADIATION）：任意带 FT_VentRadiation 或重水/核废/放射溶剂
		if(ft.hasTrait(FT_VentRadiation.class)
				|| ft == Fluids.HEAVYWATER || ft == Fluids.HEAVYWATER_HOT
				|| ft == Fluids.WASTEGAS || ft == Fluids.REDMUD
				|| name.contains("RADIOSOLVENT") || name.contains("CORIUM") || name.contains("URAN")) {
			FT_VentRadiation vr = ft.getTrait(FT_VentRadiation.class);
			float radRate = (vr != null && vr.getRadPerMB() > 0.0F) ? vr.getRadPerMB() : 0.15F;
			out.damageMode = DamageMode.RADIATION;
			out.radPerHit = Math.max(10.0F, Math.min(48.0F, 12.0F + radRate * 40.0F));
			out.damageMultiplier = 1.14F;
			out.bonusFlatDamage = 2.5F;
			return;
		}

		// F. 爆燃直伤（THERMAL）：高温流体 / FT_Combustible / FT_Flammable / 烈酒基液
		boolean isCombustible = ft.hasTrait(FT_Combustible.class);
		boolean isFlammable = ft.hasTrait(FT_Flammable.class);
		boolean isHot = ft.temperature >= 220;
		boolean isAlcoholBase = ft == Fluids.ETHANOL
				|| (ModFluids.METHANOL != null && ft == ModFluids.METHANOL.type)
				|| (ModFluids.FUSEL_OIL != null && ft == ModFluids.FUSEL_OIL.type);
		if(isHot || isCombustible || isFlammable || isAlcoholBase) {
			out.damageMode = DamageMode.THERMAL;
			float heatBonus = isHot ? Math.min(6.0F, ft.temperature / 260.0F) : 2.5F;
			out.thermalSeconds = isHot ? Math.min(9.0F, 4.0F + ft.temperature / 350.0F) : 4.5F;
			out.bonusFlatDamage = 2.5F + heatBonus * 0.65F;
			out.damageMultiplier = isCombustible ? 1.18F : 1.13F;
			return;
		}

		// G. 正常物理（NORMAL）+ 低温/毒素/酿酒基底特色映射
		out.damageMode = DamageMode.NORMAL;
		boolean isCryo = ft.temperature <= -50 || ft == Fluids.CRYOGEL || ft == Fluids.OXYGEN
				|| ft == Fluids.PERFLUOROMETHYL_COLD || ft == Fluids.COOLANT
				|| name.contains("CRYO") || name.contains("COLD");
		if(isCryo) {
			out.damageMultiplier = 1.15F;
			out.bonusFlatDamage = 3.0F;
			out.addTrait(SwordInfusionData.TRAIT_CRYO_SHATTER);
			return;
		}

		if(ft.hasTrait(FT_Poison.class) || ft.hasTrait(FT_Toxin.class)) {
			out.damageMultiplier = 1.13F;
			out.bonusFlatDamage = 2.0F;
			out.addTrait(SwordInfusionData.TRAIT_ANTI_HEAL_BLEED);
			return;
		}

		// Brew 发酵/饮料流体档案映射
		if(BrewRegistry.hasExplicitFluid(ft)) {
			FluidProfile fp = BrewRegistry.resolveFluid(ft);
			if(fp.cherenkov) {
				out.damageMode = DamageMode.RADIATION;
				out.radPerHit = Math.max(12.0F, fp.radAdd * 6.0F);
				out.damageMultiplier = 1.14F;
				out.bonusFlatDamage = 2.0F;
			} else {
				out.damageMultiplier = 1.08F + Math.min(0.10F, Math.max(0.0F, fp.baseAbv) * 0.002F);
				out.bonusFlatDamage = 1.5F + Math.max(0.0F, fp.harmonyBase) * 0.10F;
				if(fp.fermentedSource) {
					out.addTrait(SwordInfusionData.TRAIT_LIFESTEAL);
					out.lifestealRatio += 0.05F;
				}
			}
			return;
		}

		// 普通工业流体通用兜底
		out.damageMultiplier = 1.08F;
		out.bonusFlatDamage = 1.5F;
	}

	/* ===================== 2. 三联旋钮与催陈槽（阶段 10+） ===================== */

	private static void applyTripleDials(SwordInfusionData out) {
		// 旋钮 1：酿造路线
		switch(out.routeId) {
		case BrewData.ROUTE_DISTILL: // 高温精馏：偏高倍率爆发与灼烧
			out.damageMultiplier += 0.14F;
			out.bonusFlatDamage += 2.5F;
			out.thermalSeconds += 2.0F;
			break;
		case BrewData.ROUTE_PHARMA: // 药理萃取：偏破甲、直伤渗透与精准续航
			out.damageMultiplier += 0.08F;
			out.armorShred += 0.10F;
			if(out.damageMode == DamageMode.DIRECT_HP) {
				out.directHpPct += 0.012F;
			}
			break;
		case BrewData.ROUTE_NUCLEAR: // 核子特调：偏辐射、电弧扩容与极限直伤
			out.damageMultiplier += 0.12F;
			out.radPerHit += 10.0F;
			if(out.damageMode == DamageMode.ELECTRIC) {
				out.chainTargets += 1;
				out.chainRange += 1.0F;
			} else if(out.damageMode == DamageMode.DIRECT_HP) {
				out.directHpPct += 0.014F;
			}
			break;
		default: // ROUTE_CRAFT 低温精酿：稳健倍率 + 生命虹吸增益
			out.damageMultiplier += 0.07F;
			out.bonusFlatDamage += 1.5F;
			out.lifestealRatio += 0.04F;
			break;
		}

		// 旋钮 2：温控挡位（0=75°C, 1=92°C, 2=112°C, 3=135°C）
		switch(out.tempTier) {
		case 0:
			out.damageMultiplier += 0.03F;
			if(out.hasTrait(SwordInfusionData.TRAIT_CRYO_SHATTER)) {
				out.bonusFlatDamage += 3.0F;
			}
			break;
		case 1:
			out.damageMultiplier += 0.06F;
			break;
		case 2:
			out.damageMultiplier += 0.10F;
			out.thermalSeconds += 1.5F;
			break;
		default:
			out.damageMultiplier += 0.14F;
			out.bonusFlatDamage += 2.0F;
			out.thermalSeconds += 3.0F;
			break;
		}

		// 旋钮 3：陈酿/辐照深度（0..3）
		out.damageMultiplier += out.agingTier * 0.05F;
		out.bonusFlatDamage += out.agingTier * 1.0F;
	}

	private static void applyCatalyst(ItemStack catalyst, SwordInfusionData out) {
		if(catalyst == null || catalyst.getItem() == null || catalyst.stackSize <= 0) return;

		int vessel = BrewRegistry.getVesselType(catalyst);
		float catRad = BrewRegistry.getCatalystRadiation(catalyst);

		if(vessel == BrewRegistry.VESSEL_GAMMA || catRad > 0.05F) {
			out.damageMultiplier += 0.10F;
			out.radPerHit += Math.min(28.0F, 12.0F + catRad * 8.0F);
			out.addTrait(SwordInfusionData.TRAIT_RAD_BURST);
			return;
		}
		switch(vessel) {
		case BrewRegistry.VESSEL_CRYO:
			out.damageMultiplier += 0.08F;
			out.addTrait(SwordInfusionData.TRAIT_CRYO_SHATTER);
			break;
		case BrewRegistry.VESSEL_LEAD:
			out.damageMultiplier += 0.06F;
			out.addTrait(SwordInfusionData.TRAIT_AEGIS_WARD);
			break;
		case BrewRegistry.VESSEL_OBSIDIAN:
			out.damageMultiplier += 0.12F;
			out.armorShred += 0.08F;
			break;
		case BrewRegistry.VESSEL_COPPER:
			out.damageMultiplier += 0.08F;
			out.chainRange += 2.0F;
			out.chainTargets += 1;
			break;
		case BrewRegistry.VESSEL_STONE:
		case BrewRegistry.VESSEL_WOOD:
			out.damageMultiplier += 0.06F;
			out.bonusFlatDamage += 2.0F;
			break;
		default:
			// 其他任意催化物给予温和增幅
			out.damageMultiplier += 0.04F;
			break;
		}
	}

	/* ===================== 3. 配料扫描与危险原料无害化转换（阶段 10+） ===================== */

	private static void applyIngredient(ItemStack stack, SwordInfusionData out) {
		String disp = safeDisplayName(stack);
		if(disp.length() > 0 && out.ingredientNames.size() < 3) {
			out.ingredientNames.add(disp);
		}

		// 3.1 成品酒瓶作为配料：仅读取其安全战斗特征，绝不触发任何酒类破坏/爆炸/实体生成逻辑
		if(ItemIndustrialBottle.isFilled(stack)) {
			BrewData bd = BrewData.fromStack(stack);
			if(bd != null) {
				applySanitizedBrewBottle(bd, out);
				return;
			}
		}

		Item item = stack.getItem();
		String key = getItemKey(stack);
		boolean matchedSpecial = false;

		// 3.2 反物质 / 奇点 / 黑洞 / 漩涡 -> 向心拉怪位移 + 无破坏冲击波（零实体生成、零地形破坏）
		if(key.contains("antimatter") || key.contains("anti_schrabidium")
				|| key.contains("singularity") || key.contains("black_hole")
				|| key.contains("quasar") || key.contains("vortex")
				|| isHbmItem(item, "cell_antimatter", "pellet_antimatter", "cell_anti_schrabidium",
						"singularity", "singularity_counter_resonant", "singularity_super_heated",
						"black_hole", "singularity_spark")) {
			out.addTrait(SwordInfusionData.TRAIT_GRAVITY_PULL);
			out.addTrait(SwordInfusionData.TRAIT_SHOCKWAVE);
			out.damageMultiplier += 0.16F;
			out.bonusFlatDamage += 4.0F;
			matchedSpecial = true;
		}

		// 3.3 迪伽马相关 -> 禁疗百分比流血 + 可控双刃剑自伤（绝不生成类星体）
		if(key.contains("digamma") || isHbmItem(item, "particle_digamma", "nugget_digamma", "ingot_digamma", "powder_digamma")) {
			out.addTrait(SwordInfusionData.TRAIT_ANTI_HEAL_BLEED);
			out.addTrait(SwordInfusionData.TRAIT_DOUBLE_EDGE);
			out.selfDamagePct += 0.030F;
			out.damageMultiplier += 0.20F;
			out.directHpFlat += 2.5F;
			out.directHpPct += 0.015F;
			matchedSpecial = true;
		}

		// 3.4 EMP / 充能粒子 / 电池 / 线圈 -> 电弧麻痹 + 连锁扩张（绝不放 EMP 穹顶）
		if(key.contains("emp") || key.contains("pellet_charged") || key.contains("tesla")
				|| key.contains("capacitor") || key.contains("coil_")
				|| isHbmItem(item, "pellet_charged", "grenade_emp", "missile_emp")
				|| isChargedBattery(stack)) {
			out.addTrait(SwordInfusionData.TRAIT_ARC_PARALYZE);
			out.chainRange = Math.max(out.chainRange + 2.0F, 5.0F);
			out.chainTargets = Math.max(out.chainTargets + 1, 2);
			out.damageMultiplier += 0.11F;
			matchedSpecial = true;
		}

		// 3.5 恶魔核心 / 核燃料棒 / 高放射物 -> 纯实体蓝闪辐射脉冲（绝不污染区块、不改写世界辐射）
		float radHazard = safeHazard(stack, HazardRegistry.RADIATION);
		if(key.contains("demon_core") || isHbmItem(item, "demon_core_open", "demon_core_closed")) {
			out.addTrait(SwordInfusionData.TRAIT_RAD_BURST);
			out.addTrait(SwordInfusionData.TRAIT_DOUBLE_EDGE);
			out.selfDamagePct += 0.025F;
			out.radPerHit += 32.0F;
			out.damageMultiplier += 0.16F;
			matchedSpecial = true;
		} else if(BrewRegistry.isNuclearFuelItem(item) || radHazard >= 1.0F) {
			out.addTrait(SwordInfusionData.TRAIT_RAD_BURST);
			out.radPerHit += Math.min(35.0F, 12.0F + radHazard * 2.5F);
			out.damageMultiplier += 0.11F;
			matchedSpecial = true;
		}

		// 3.6 白砷 / 剧毒物 / 蜘蛛眼 / 凋零 / 毒鳗 -> 禁疗百分比流血
		if(key.contains("white_arsenic") || key.contains("arsenic") || key.contains("nitrosyl_eel")
				|| key.contains("venom") || key.contains("poison") || key.contains("wither")
				|| item == Items.spider_eye || item == Items.fermented_spider_eye
				|| item == com.makentmgreatagain.init.ModItems.arsenic_trioxide) {
			out.addTrait(SwordInfusionData.TRAIT_ANTI_HEAL_BLEED);
			out.armorShred += 0.08F;
			out.damageMultiplier += 0.10F;
			matchedSpecial = true;
		}

		// 3.7 故障物品 / 祥瑞金属 / 悖论 -> 混沌伤害倍率波动（0.65x ~ 1.85x）
		if(key.contains("glitch") || key.contains("euphemium") || key.contains("paradox")
				|| isHbmItem(item, "glitch", "ingot_euphemium", "nugget_euphemium", "powder_euphemium")) {
			out.addTrait(SwordInfusionData.TRAIT_CHAOS_MULT);
			out.damageMultiplier += 0.14F;
			matchedSpecial = true;
		}

		// 3.8 耐摔合金 / 异星晶体 / 末影珍珠 -> 挑飞坠落真伤（绝不抬升破坏地形）
		if(key.contains("helicopter") || key.contains("crystal_xen")
				|| item == Items.ender_pearl || item == Items.feather
				|| isHbmItem(item, "ingot_combine_steel", "plate_combine_steel")) {
			out.addTrait(SwordInfusionData.TRAIT_LAUNCH_FALL);
			out.damageMultiplier += 0.10F;
			out.bonusFlatDamage += 2.0F;
			matchedSpecial = true;
		}

		// 3.9 死人开关 / 炸药 / 巧克力牛奶 / 野火 / 高爆物 -> 无破坏冲击波（死人开关附可控双刃剑）
		float expHazard = safeHazard(stack, HazardRegistry.EXPLOSIVE);
		if(key.contains("deadman") || isHbmItem(item, "detonator_deadman", "detonator_deadman_explosive")) {
			out.addTrait(SwordInfusionData.TRAIT_SHOCKWAVE);
			out.addTrait(SwordInfusionData.TRAIT_DOUBLE_EDGE);
			out.selfDamagePct += 0.030F;
			out.damageMultiplier += 0.16F;
			out.bonusFlatDamage += 3.5F;
			matchedSpecial = true;
		} else if(key.contains("chocolate_milk") || key.contains("balefire")
				|| key.contains("grenade") || key.contains("explosive")
				|| item == Items.gunpowder || item == Items.blaze_powder || expHazard > 0.0F) {
			out.addTrait(SwordInfusionData.TRAIT_SHOCKWAVE);
			out.damageMultiplier += 0.11F;
			out.bonusFlatDamage += 2.5F;
			out.thermalSeconds += 2.0F;
			matchedSpecial = true;
		}

		// 3.10 极寒材料 -> 极寒碎甲
		if(key.contains("snow") || key.contains("ice") || key.contains("cryo") || item == Items.snowball) {
			out.addTrait(SwordInfusionData.TRAIT_CRYO_SHATTER);
			out.damageMultiplier += 0.09F;
			matchedSpecial = true;
		}

		// 3.11 医疗 / 补益 / 防护 -> 生命虹吸 / 护体圣佑
		if(item == Items.golden_apple || isHbmItem(item, "apple_euphemium", "apple_lead", "med_bag", "radaway_flush")) {
			out.addTrait(SwordInfusionData.TRAIT_AEGIS_WARD);
			out.addTrait(SwordInfusionData.TRAIT_LIFESTEAL);
			out.lifestealRatio += 0.06F;
			out.damageMultiplier += 0.08F;
			matchedSpecial = true;
		} else if(item instanceof ItemFood || key.contains("syringe_") || key.contains("stimpak")
				|| key.contains("radaway") || key.contains("pill_herbal")) {
			out.addTrait(SwordInfusionData.TRAIT_LIFESTEAL);
			out.lifestealRatio += 0.055F;
			out.damageMultiplier += 0.06F;
			matchedSpecial = true;
		}

		// 3.12 通用兜底：利用 BrewRegistry 分类与 HBM 物品属性提供自由组合收益
		if(!matchedSpecial) {
			IngredientProfile prof = BrewRegistry.resolveIngredient(stack);
			if(item instanceof ItemSword) {
				out.damageMultiplier += 0.12F;
				out.bonusFlatDamage += 3.0F;
			} else if(prof.category == BrewRegistry.CAT_TOXIC) {
				out.addTrait(SwordInfusionData.TRAIT_ANTI_HEAL_BLEED);
				out.damageMultiplier += 0.08F;
			} else if(prof.category == BrewRegistry.CAT_NUCLEAR) {
				out.radPerHit += 10.0F;
				out.damageMultiplier += 0.10F;
			} else if(prof.category == BrewRegistry.CAT_HERB || prof.category == BrewRegistry.CAT_FRUIT) {
				out.addTrait(SwordInfusionData.TRAIT_LIFESTEAL);
				out.lifestealRatio += 0.045F;
				out.damageMultiplier += 0.06F;
			} else {
				out.damageMultiplier += 0.07F;
				out.bonusFlatDamage += 2.0F;
			}
			if(prof.igniteBurp || safeHazard(stack, HazardRegistry.HOT) > 0.0F) {
				out.thermalSeconds += 2.5F;
			}
		}
	}

	/** 将成品酒瓶内的特征 100% 无害化映射为剑的纯战斗词条。 */
	private static void applySanitizedBrewBottle(BrewData bd, SwordInfusionData out) {
		out.damageMultiplier += Math.min(0.18F, 0.06F + Math.max(0.0F, bd.score) * 0.0012F);
		out.bonusFlatDamage += 2.0F;

		int dm = bd.dropMask;
		int pullBits = BrewData.DROP_FLAG_ANTIMATTER_CELL | BrewData.DROP_FLAG_ANTIMATTER_PELLET
				| BrewData.DROP_FLAG_ANTI_SCHRABIDIUM | BrewData.DROP_FLAG_SINGULARITY_VORTEX
				| BrewData.DROP_FLAG_SINGULARITY_BHOLE | BrewData.DROP_FLAG_SINGULARITY_SPARK
				| BrewData.DROP_FLAG_DIGAMMA;
		if((dm & pullBits) != 0) {
			out.addTrait(SwordInfusionData.TRAIT_GRAVITY_PULL);
			out.addTrait(SwordInfusionData.TRAIT_SHOCKWAVE);
		}
		if((dm & (BrewData.DROP_FLAG_SINGULARITY_PROTO | BrewData.DROP_FLAG_WEAPONIZED_CELL
				| BrewData.DROP_FLAG_DEADMAN | BrewData.DROP_FLAG_CHOC_MILK)) != 0) {
			out.addTrait(SwordInfusionData.TRAIT_SHOCKWAVE);
		}
		if((dm & (BrewData.DROP_FLAG_DEADMAN | BrewData.DROP_FLAG_DIGAMMA | BrewData.DROP_FLAG_DEMON_CORE)) != 0) {
			out.addTrait(SwordInfusionData.TRAIT_DOUBLE_EDGE);
			out.selfDamagePct += 0.025F;
		}
		if((dm & BrewData.DROP_FLAG_EMP) != 0) {
			out.addTrait(SwordInfusionData.TRAIT_ARC_PARALYZE);
			out.chainRange = Math.max(out.chainRange, 5.5F);
			out.chainTargets = Math.max(out.chainTargets, 3);
		}
		if((dm & BrewData.DROP_FLAG_DEMON_CORE) != 0) {
			out.addTrait(SwordInfusionData.TRAIT_RAD_BURST);
			out.radPerHit += 22.0F;
		}
		if((dm & (BrewData.DROP_FLAG_HELICOPTER | BrewData.DROP_FLAG_XEN_FLOAT)) != 0) {
			out.addTrait(SwordInfusionData.TRAIT_LAUNCH_FALL);
		}
		if((dm & BrewData.DROP_FLAG_GLITCH) != 0) {
			out.addTrait(SwordInfusionData.TRAIT_CHAOS_MULT);
		}
		if((dm & (BrewData.DROP_FLAG_ARSENIC | BrewData.DROP_FLAG_DRX_CIG)) != 0) {
			out.addTrait(SwordInfusionData.TRAIT_ANTI_HEAL_BLEED);
		}
		if((dm & BrewData.DROP_FLAG_EUPHEMIUM) != 0) {
			out.addTrait(SwordInfusionData.TRAIT_AEGIS_WARD);
		}

		switch(bd.specialTrait) {
		case BrewData.TRAIT_CRYO_NOVA:
			out.addTrait(SwordInfusionData.TRAIT_CRYO_SHATTER);
			break;
		case BrewData.TRAIT_ARC_DISCHARGE:
			out.addTrait(SwordInfusionData.TRAIT_ARC_PARALYZE);
			out.chainRange = Math.max(out.chainRange, 5.0F);
			out.chainTargets = Math.max(out.chainTargets, 2);
			break;
		case BrewData.TRAIT_RAD_PULSE:
			out.addTrait(SwordInfusionData.TRAIT_RAD_BURST);
			out.radPerHit += 15.0F;
			break;
		case BrewData.TRAIT_IRON_STOMACH:
			out.addTrait(SwordInfusionData.TRAIT_AEGIS_WARD);
			break;
		case BrewData.TRAIT_BOTANICAL_AURA:
			out.addTrait(SwordInfusionData.TRAIT_LIFESTEAL);
			out.lifestealRatio += 0.06F;
			break;
		case BrewData.TRAIT_BERSERK_RUSH:
			out.addTrait(SwordInfusionData.TRAIT_DOUBLE_EDGE);
			out.selfDamagePct += 0.025F;
			out.damageMultiplier += 0.12F;
			break;
		case BrewData.TRAIT_THERMAL_SHOCK:
			out.addTrait(SwordInfusionData.TRAIT_SHOCKWAVE);
			out.thermalSeconds += 3.0F;
			break;
		default:
			break;
		}
	}

	/* ===================== 数值封顶与工具方法 ===================== */

	private static void clampData(SwordInfusionData d) {
		d.damageMultiplier = clampFloat(d.damageMultiplier, 0.85F, 2.35F);
		d.bonusFlatDamage = clampFloat(d.bonusFlatDamage, 0.0F, 32.0F);
		d.armorShred = clampFloat(d.armorShred, 0.0F, 0.65F);
		d.radPerHit = clampFloat(d.radPerHit, 0.0F, 120.0F);
		d.thermalSeconds = clampFloat(d.thermalSeconds, 0.0F, 14.0F);
		d.directHpFlat = clampFloat(d.directHpFlat, 0.0F, 16.0F);
		d.directHpPct = clampFloat(d.directHpPct, 0.0F, 0.10F);
		d.chainRange = clampFloat(d.chainRange, 0.0F, 9.0F);
		d.chainTargets = clampInt(d.chainTargets, 0, 6);
		d.lifestealRatio = clampFloat(d.lifestealRatio, 0.0F, 0.22F);
		d.selfDamagePct = clampFloat(d.selfDamagePct, 0.0F, 0.06F);
	}

	private static int clampInt(int v, int lo, int hi) {
		return v < lo ? lo : (v > hi ? hi : v);
	}

	private static float clampFloat(float v, float lo, float hi) {
		return v < lo ? lo : (v > hi ? hi : v);
	}

	private static boolean isChargedBattery(ItemStack stack) {
		if(stack == null || !(stack.getItem() instanceof IBatteryItem)) return false;
		IBatteryItem bat = (IBatteryItem) stack.getItem();
		return bat.getCharge(stack) > 0L;
	}

	private static float safeHazard(ItemStack stack, com.hbm.hazard.type.HazardTypeBase type) {
		if(stack == null || type == null) return 0.0F;
		try {
			return HazardSystem.getHazardLevelFromStack(stack, type);
		} catch(Throwable ignored) {
			return 0.0F;
		}
	}

	private static String safeDisplayName(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return "";
		try {
			String s = stack.getDisplayName();
			if(s != null) return s;
		} catch(Throwable ignored) {}
		try {
			String u = stack.getUnlocalizedName();
			if(u != null) return u;
		} catch(Throwable ignored) {}
		return "";
	}

	private static String getItemKey(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return "";
		StringBuilder sb = new StringBuilder();
		try {
			String reg = Item.itemRegistry.getNameForObject(stack.getItem());
			if(reg != null) sb.append(reg).append('|');
		} catch(Throwable ignored) {}
		try {
			String u = stack.getUnlocalizedName();
			if(u != null) sb.append(u);
		} catch(Throwable ignored) {}
		return sb.toString().toLowerCase(Locale.ROOT);
	}

	private static Item hbmItem(String fieldName) {
		if(fieldName == null) return null;
		if(HBM_ITEM_CACHE.containsKey(fieldName)) {
			Object v = HBM_ITEM_CACHE.get(fieldName);
			return v instanceof Item ? (Item) v : null;
		}
		Item resolved = null;
		try {
			Class<?> cls = Class.forName("com.hbm.items.ModItems");
			Field f = cls.getField(fieldName);
			Object val = f.get(null);
			if(val instanceof Item) resolved = (Item) val;
		} catch(Throwable ignored) {}
		HBM_ITEM_CACHE.put(fieldName, resolved != null ? resolved : MISS);
		return resolved;
	}

	private static boolean isHbmItem(Item item, String... fieldNames) {
		if(item == null || fieldNames == null) return false;
		for(int i = 0; i < fieldNames.length; i++) {
			Item ref = hbmItem(fieldNames[i]);
			if(ref != null && item == ref) return true;
		}
		return false;
	}
}
