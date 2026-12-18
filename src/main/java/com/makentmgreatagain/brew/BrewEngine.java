package com.makentmgreatagain.brew;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import com.hbm.hazard.HazardEntry;
import com.hbm.hazard.HazardSystem;
import com.hbm.hazard.type.HazardTypeAsbestos;
import com.hbm.hazard.type.HazardTypeBase;
import com.hbm.hazard.type.HazardTypeBlinding;
import com.hbm.hazard.type.HazardTypeCoal;
import com.hbm.hazard.type.HazardTypeDigamma;
import com.hbm.hazard.type.HazardTypeExplosive;
import com.hbm.hazard.type.HazardTypeHot;
import com.hbm.hazard.type.HazardTypeHydroactive;
import com.hbm.hazard.type.HazardTypeRadiation;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.makentmgreatagain.brew.BrewData.BrewEffect;
import com.makentmgreatagain.brew.BrewRegistry.FluidProfile;
import com.makentmgreatagain.brew.BrewRegistry.IngredientProfile;
import com.makentmgreatagain.items.ItemArmorHelicopter;
import com.makentmgreatagain.items.ItemHelicopterDrop;
import com.makentmgreatagain.items.ItemIndustrialBottle;
import com.makentmgreatagain.items.ItemToolAbilityHelicopter;
import com.makentmgreatagain.recipes.NukeGeneratorData;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;

/**
 * 工业酿造机核心配方、风味、辐射催陈与品酒评分计算引擎（纯逻辑无副作用，支持实时预览与最终结算）。
 */
public final class BrewEngine {

	private BrewEngine() {}

	/** 原料自带 HBM 危害词条（放射性/迪伽马/自燃/致盲/石棉/煤尘/遇水反应/易爆）酿造后的优先保留概率。 */
	public static final float HAZARD_PRESERVE_CHANCE = 0.75F;

	/** 各酿造路线的最佳控温区间（°C）：{最低最佳, 最高最佳, 焦糊阈值}。 */
	public static double[] getRouteTempWindow(int routeId) {
		switch(routeId) {
		case BrewData.ROUTE_DISTILL: return new double[] { 95.0D, 125.0D, 145.0D };
		case BrewData.ROUTE_PHARMA:  return new double[] { 80.0D, 105.0D, 130.0D };
		case BrewData.ROUTE_NUCLEAR: return new double[] { 110.0D, 150.0D, 172.0D };
		default:                     return new double[] { 65.0D, 85.0D, 115.0D };
		}
	}

	/** 基础酿造耗时（ticks，再次放慢一倍），受 4 挡陈酿旋钮影响：0=即酿(16~22s), 1=轻陈, 2=标准, 3=深度(52~72s)。 */
	public static int getBrewDurationTicks(int routeId, int agingTier) {
		int base;
		switch(routeId) {
		case BrewData.ROUTE_DISTILL: base = 360; break;
		case BrewData.ROUTE_PHARMA:  base = 400; break;
		case BrewData.ROUTE_NUCLEAR: base = 440; break;
		default:                     base = 320; break;
		}
		switch(agingTier) {
		case 1: return (int) (base * 1.55D);
		case 2: return (int) (base * 2.35D);
		case 3: return (int) (base * 3.30D);
		default: return base;
		}
	}

	/**
	 * 供敞口酒桶使用的基底流体危害映射器：将流体自带的辐射、超高温、致盲、遇水、爆炸、掉落危险与核装药写入目标酒液。
	 */
	public static boolean applyImmediateFluidHazards(FluidType baseFluid, BrewData target) {
		if(baseFluid == null || baseFluid == Fluids.NONE || target == null) return false;
		boolean anyHazard = false;
		float[] haz = new float[8];
		collectFluidHazards(baseFluid, haz);
		if(haz[0] > 0.0F) { target.hazRadiation = Math.min(10000.0F, target.hazRadiation + haz[0]); target.residualRad += Math.min(150.0F, haz[0]); target.cherenkovGlow = true; anyHazard = true; }
		if(haz[1] > 0.0F) { target.hazDigamma = Math.min(100.0F, target.hazDigamma + haz[1]); anyHazard = true; }
		if(haz[2] > 0.0F) { target.hazHot = Math.min(50.0F, target.hazHot + haz[2]); target.igniteBurp = true; anyHazard = true; }
		if(haz[3] > 0.0F) { target.hazBlinding = Math.min(50.0F, target.hazBlinding + haz[3]); anyHazard = true; }
		if(haz[4] > 0.0F) { target.hazAsbestos = Math.min(50.0F, target.hazAsbestos + haz[4]); anyHazard = true; }
		if(haz[5] > 0.0F) { target.hazCoal = Math.min(50.0F, target.hazCoal + haz[5]); anyHazard = true; }
		if(haz[6] > 0.0F) { target.hazHydro = Math.min(50.0F, target.hazHydro + haz[6]); anyHazard = true; }
		if(haz[7] > 0.0F) { target.hazExplosive = Math.min(50.0F, target.hazExplosive + haz[7]); anyHazard = true; }

		int[] drops = collectIngredientDropStacks(baseFluid, Collections.<ItemStack>emptyList());
		for(int i = 0; i < BrewData.DROP_FLAG_COUNT; i++) {
			if(drops[i] > 0) {
				target.setDropStack(i, Math.min(BrewData.MAX_DROP_STACK, target.getDropLevel(i) + drops[i]));
				anyHazard = true;
			}
		}

		int[] nuke = collectNukeComponents(baseFluid, Collections.<ItemStack>emptyList());
		if(nuke[0] > 0) {
			target.nukeCoreYield = Math.min(BrewData.MAX_NUKE_YIELD, target.nukeCoreYield + nuke[0]);
			anyHazard = true;
		}
		if(nuke[1] > 0) {
			target.nukeIgniter = true;
			anyHazard = true;
		}
		if(nuke[2] > target.nukeType) {
			target.nukeType = nuke[2];
		}
		if(baseFluid.temperature > 60 || baseFluid.hasTrait(com.hbm.inventory.fluid.trait.FT_Combustible.class)) {
			target.igniteBurp = true;
		}
		return anyHazard;
	}

	/**
	 * 供敞口酒桶使用的“投入即生效”危险/爆炸/辐射/核装药/衰变扫描器：
	 * 仅将危险类、爆炸类、掉落物危险、核燃料/引信与衰变属性立即写入目标酒液，
	 * 正面加成属性留给酒桶按阶段慢慢释放。
	 */
	public static boolean applyImmediateSolidHazards(ItemStack stack, BrewData target) {
		if(stack == null || stack.getItem() == null || target == null) return false;
		List<ItemStack> single = Collections.singletonList(stack);
		boolean anyHazard = false;

		boolean[] inherited = new boolean[8];
		float[] haz = collectIngredientHazards(single, inherited);
		if(haz[0] > 0.0F) { target.hazRadiation = Math.min(10000.0F, target.hazRadiation + haz[0]); target.residualRad += Math.min(150.0F, haz[0]); target.cherenkovGlow = true; anyHazard = true; }
		if(haz[1] > 0.0F) { target.hazDigamma = Math.min(100.0F, target.hazDigamma + haz[1]); anyHazard = true; }
		if(haz[2] > 0.0F) { target.hazHot = Math.min(50.0F, target.hazHot + haz[2]); target.igniteBurp = true; anyHazard = true; }
		if(haz[3] > 0.0F) { target.hazBlinding = Math.min(50.0F, target.hazBlinding + haz[3]); anyHazard = true; }
		if(haz[4] > 0.0F) { target.hazAsbestos = Math.min(50.0F, target.hazAsbestos + haz[4]); anyHazard = true; }
		if(haz[5] > 0.0F) { target.hazCoal = Math.min(50.0F, target.hazCoal + haz[5]); anyHazard = true; }
		if(haz[6] > 0.0F) { target.hazHydro = Math.min(50.0F, target.hazHydro + haz[6]); anyHazard = true; }
		if(haz[7] > 0.0F) { target.hazExplosive = Math.min(50.0F, target.hazExplosive + haz[7]); anyHazard = true; }

		int[] drops = collectIngredientDropStacks(Fluids.NONE, single);
		for(int i = 0; i < BrewData.DROP_FLAG_COUNT; i++) {
			if(drops[i] > 0) {
				target.setDropStack(i, Math.min(BrewData.MAX_DROP_STACK, target.getDropLevel(i) + drops[i]));
				anyHazard = true;
			}
		}

		int[] nuke = collectNukeComponents(Fluids.NONE, single);
		if(nuke[0] > 0) {
			target.nukeCoreYield = Math.min(BrewData.MAX_NUKE_YIELD, target.nukeCoreYield + nuke[0]);
			anyHazard = true;
		}
		if(nuke[1] > 0) {
			target.nukeIgniter = true;
			anyHazard = true;
		}
		if(nuke[2] > target.nukeType) {
			target.nukeType = nuke[2];
		}

		int[] decay = collectIngredientDecayInfo(single);
		if(decay[0] > 0) {
			target.decayMaxTicks = target.decayMaxTicks > 0 ? Math.min(target.decayMaxTicks, decay[0]) : decay[0];
			if(decay[1] > 0) target.decayNuclear = true;
			anyHazard = true;
		}
		return anyHazard;
	}

	/** 确定性预览入口（供 GUI 实时属性水滴格与 NEI 展示使用，无随机闪烁）。 */
	public static BrewData evaluate(FluidType baseFluid, ItemStack[] ingredients, ItemStack catalyst,
			int routeId, double avgTempC, double maxTempC, int agingTier,
			String customName, String brewerName, int batchNumber, long worldDay) {
		return evaluate(baseFluid, ingredients, catalyst, routeId, avgTempC, maxTempC, agingTier,
				customName, brewerName, batchNumber, worldDay, null);
	}

	/**
	 * 根据基底流体、最多 3 个配料槽、陈酿/器皿槽、路线、温控表现、陈酿挡位生成完整成品酒数据。
	 * 当传入非空 {@code rand}（实际成瓶结算）时，会叠加真实的批次发酵随机波动（风味、度数、年份与品酒评分）。
	 */
	public static BrewData evaluate(FluidType baseFluid, ItemStack[] ingredients, ItemStack catalyst,
			int routeId, double avgTempC, double maxTempC, int agingTier,
			String customName, String brewerName, int batchNumber, long worldDay, Random rand) {
		return evaluate(baseFluid, ingredients, catalyst, routeId, avgTempC, maxTempC, agingTier,
				customName, brewerName, batchNumber, worldDay, rand, false);
	}

	public static BrewData evaluate(FluidType baseFluid, ItemStack[] ingredients, ItemStack catalyst,
			int routeId, double avgTempC, double maxTempC, int agingTier,
			String customName, String brewerName, int batchNumber, long worldDay, Random rand, boolean hasOtherFluids) {

		BrewRegistry.init();
		FluidProfile fp = BrewRegistry.resolveFluid(baseFluid != null ? baseFluid : Fluids.WATER);

		List<IngredientProfile> ingList = new ArrayList<IngredientProfile>(3);
		List<ItemStack> ingStacks = new ArrayList<ItemStack>(3);
		List<Float> ingWeights = new ArrayList<Float>(3);
		Map<String, Integer> seenCounts = new HashMap<String, Integer>(4);
		int duplicateCount = 0;
		int blendedBottleCount = 0;
		int maxChildDepth = -1;

		if(ingredients != null) {
			for(int i = 0; i < ingredients.length; i++) {
				ItemStack st = ingredients[i];
				IngredientProfile ip = BrewRegistry.resolveIngredient(st);
				if(ip != null) {
					boolean isFilledBottle = ItemIndustrialBottle.isFilled(st);
					String sig = isFilledBottle
							? ("BOTTLE#" + i)
							: (net.minecraft.item.Item.getIdFromItem(st.getItem()) + ":" + st.getItemDamage());
					Integer prev = seenCounts.get(sig);
					int occ = prev == null ? 1 : (prev.intValue() + 1);
					seenCounts.put(sig, Integer.valueOf(occ));
					float w = occ == 1 ? 1.0F : (occ == 2 ? 0.50F : 0.25F);
					if(occ > 1) duplicateCount++;
					if(isFilledBottle) {
						blendedBottleCount++;
						BrewData child = BrewData.fromStack(st);
						int cd = child != null ? child.blendDepth : 0;
						if(cd > maxChildDepth) maxChildDepth = cd;
					}
					ingList.add(ip);
					ingStacks.add(st);
					ingWeights.add(Float.valueOf(w));
				}
			}
		}
		int distinctCount = seenCounts.size();

		// 扫描所有酿入原料携带的 HBM 原生危害词条、特殊掉落/叠加层数、核燃料核心+起爆装置以及不稳定衰变倒计时
		boolean[] inheritedHazards = new boolean[8];
		float[] ingHazards = collectIngredientHazards(ingStacks, inheritedHazards);
		collectFluidHazards(baseFluid, ingHazards);
		int[] ingDropStacks = collectIngredientDropStacks(baseFluid, ingStacks);
		int ingDropMask = buildMaskFromStacks(ingDropStacks);
		int[] ingDecayInfo = collectIngredientDecayInfo(ingStacks); // [0]=minTicks, [1]=isNuclear(0/1)
		int ingDecayTicks = ingDecayInfo[0];
		int[] ingNukeInfo = collectNukeComponents(baseFluid, ingStacks); // [0]=coreYield, [1]=hasIgniter(0/1), [2]=nukeType
		boolean hasIngredientHazard = ((ingDropMask & BrewData.DROP_HAZARD_MASK) != 0)
				|| (ingDropMask & (BrewData.DROP_FLAG_CHOC_MILK | BrewData.DROP_FLAG_DRX_CIG)) != 0
				|| ingDecayTicks > 0 || ingNukeInfo[0] > 0;
		for(int i = 0; i < ingHazards.length; i++) {
			if(ingHazards[i] > 0.0F) { hasIngredientHazard = true; break; }
		}

		BrewData out = new BrewData();
		out.customName = customName != null ? customName.trim() : "";
		out.brewerName = (brewerName != null && brewerName.length() > 0) ? brewerName : "工业自动线";
		out.batchNumber = Math.max(1, batchNumber);
		out.brewDay = Math.max(1L, worldDay);
		out.routeId = Math.max(0, Math.min(3, routeId));
		out.blendDepth = blendedBottleCount > 0 ? (maxChildDepth + 1) : 0;

		// ---- 1. 颜色混合、四维风味、酒精度、基础和谐度（同原料重复投入边际递减，鼓励多元搭配）----
		double rSum = ((fp.color >> 16) & 0xFF) * 1.6D;
		double gSum = ((fp.color >> 8) & 0xFF) * 1.6D;
		double bSum = (fp.color & 0xFF) * 1.6D;
		double cWeight = 1.6D;

		float abv = fp.baseAbv;
		// 严格控制静态工艺基准分，避免多原料叠加后静态分直接破百导致 S+ 满地跑
		float harmony = 28.0F + fp.harmonyBase * 0.55F;
		if(fp.fermentedSource) harmony += 2.5F;

		int sweet = fp.sweet;
		int sour = fp.sour;
		int bitter = fp.bitter;
		int spicy = fp.spicy;
		float rad = fp.radAdd;
		float cleanse = fp.cleanseRad;
		int xp = fp.xpBonus;
		boolean cherenkov = fp.cherenkov;
		boolean igniteBurp = false;

		int grainCount = 0, fruitCount = 0, herbCount = 0, woodCount = 0, nucCount = 0, toxicCount = 0, oddCount = 0;
		int normalDistinctCount = 0;
		Set<String> tags = new LinkedHashSet<String>();
		if(fp.tag != null && fp.tag.length() > 0) tags.add(fp.tag);

		Map<Integer, BrewEffect> effectMap = new LinkedHashMap<Integer, BrewEffect>();
		if(fp.potionId >= 0) {
			mergeEffect(effectMap, fp.potionId, fp.potionDur, fp.potionAmp);
		}
		List<BrewEffect> fluidExtras = BrewRegistry.extractFluidExtraEffects(baseFluid != null ? baseFluid : Fluids.WATER);
		for(int i = 0; i < fluidExtras.size(); i++) {
			BrewEffect fe = fluidExtras.get(i);
			mergeEffect(effectMap, fe.potionId, fe.durationTicks, fe.amplifier);
		}
		if(baseFluid != null && (baseFluid.temperature > 60
				|| baseFluid.hasTrait(com.hbm.inventory.fluid.trait.FT_Combustible.class))) {
			igniteBurp = true;
		}
		// 基底流体赋予的特有非药水机制
		if(baseFluid == Fluids.ENDERJUICE) {
			out.specialTrait = BrewData.TRAIT_PHASE_BLINK;
		} else if(baseFluid == Fluids.LAVA || baseFluid == Fluids.BALEFIRE || baseFluid == Fluids.NITAN
				|| (baseFluid != null && baseFluid.temperature >= 300)) {
			out.specialTrait = BrewData.TRAIT_THERMAL_SHOCK;
		}
		if(baseFluid == Fluids.SALIENT || baseFluid == Fluids.MUG || baseFluid == Fluids.MUG_HOT) {
			out.antiDizzy = true;
		}
		if(baseFluid != null && baseFluid.temperature <= -50) {
			out.extinguishFire = true;
			if(baseFluid.temperature <= -150 && out.specialTrait == BrewData.TRAIT_NONE) {
				out.specialTrait = BrewData.TRAIT_CRYO_NOVA;
			}
		}

		for(int i = 0; i < ingList.size(); i++) {
			IngredientProfile ip = ingList.get(i);
			ItemStack st = ingStacks.get(i);
			float w = ingWeights.get(i).floatValue();

			rSum += ((ip.color >> 16) & 0xFF) * w;
			gSum += ((ip.color >> 8) & 0xFF) * w;
			bSum += (ip.color & 0xFF) * w;
			cWeight += w;

			abv += ip.abvDelta * w;
			if(w >= 0.99F) {
				harmony += ip.harmonyDelta * 0.52F;
			} else if(w <= 0.30F) {
				harmony -= 3.0F;
			}
			// 汇总每一种原料的特有非药水属性（确保如超级消辐宁+铅苹果全部属性叠加不丢失）
			BrewRegistry.applyItemSpecialAttributes(st, out);
			sweet += Math.round(ip.sweet * w);
			sour += Math.round(ip.sour * w);
			bitter += Math.round(ip.bitter * w);
			spicy += Math.round(ip.spicy * w);
			// 残留辐射与清辐不做同原料重复槽衰减，且若原料本身具备更高 HBM 原生活度，则按真实活度补充进残留辐射
			float effectiveRadAdd = ip.radAdd;
			if(!ItemIndustrialBottle.isFilled(st)) {
				float nativeRad = HazardSystem.getHazardLevelFromStack(st, com.hbm.hazard.HazardRegistry.RADIATION);
				if(nativeRad > 0.0F) {
					effectiveRadAdd = Math.max(effectiveRadAdd, Math.min(300.0F, nativeRad * 0.75F));
				}
			}
			rad += effectiveRadAdd;
			cleanse += ip.cleanseRad * w;
			xp += Math.round(ip.xpBonus * w);
			if(ip.cherenkov) cherenkov = true;
			if(ip.igniteBurp) igniteBurp = true;
			if(ip.tag != null && ip.tag.length() > 0) tags.add(ip.tag);

			if(ip.potionId >= 0) {
				int scaledDur = Math.max(200, Math.round(ip.potionDur * (w >= 0.99F ? 1.0F : 0.45F)));
				mergeEffect(effectMap, ip.potionId, scaledDur, ip.potionAmp);
			}
			// 若投入的是已酿好的成品酒瓶：从该瓶已有药效中选取严格超过一半（N/2 + 1）继续叠加！
			if(ItemIndustrialBottle.isFilled(st)) {
				BrewData child = BrewData.fromStack(st);
				if(child != null && !child.effects.isEmpty()) {
					int n = child.effects.size();
					int keep = Math.min(n, (n / 2) + 1);
					List<BrewEffect> pool = new ArrayList<BrewEffect>(child.effects);
					if(rand != null && pool.size() > 1) {
						Collections.shuffle(pool, rand);
					}
					for(int k = 0; k < keep; k++) {
						BrewEffect ce = pool.get(k);
						mergeEffect(effectMap, ce.potionId, ce.durationTicks, ce.amplifier);
					}
				}
				// 暗窖自然陈化获得的隐藏地窖特质与陈年异变严格禁止通过勾兑/复酿继承，只能自然陈化获得
			} else if(w >= 0.99F) {
				// 仅对首次投入的独特原料抽取其额外联动药效（含原版药水全效果与方块/机器拆解效果）
				List<BrewEffect> extras = BrewRegistry.extractExtraEffects(st);
				for(int k = 0; k < extras.size(); k++) {
					BrewEffect ex = extras.get(k);
					mergeEffect(effectMap, ex.potionId, ex.durationTicks, ex.amplifier);
				}
			}

			if(w >= 0.99F) {
				if(ip.category != BrewRegistry.CAT_INDUSTRIAL) {
					normalDistinctCount++;
				}
				switch(ip.category) {
				case BrewRegistry.CAT_GRAIN:      grainCount++; break;
				case BrewRegistry.CAT_FRUIT:      fruitCount++; break;
				case BrewRegistry.CAT_HERB:       herbCount++; break;
				case BrewRegistry.CAT_WOOD:       woodCount++; break;
				case BrewRegistry.CAT_NUCLEAR:    nucCount++; break;
				case BrewRegistry.CAT_TOXIC:      toxicCount++; break;
				case BrewRegistry.CAT_INDUSTRIAL: oddCount++; break;
				default: break;
				}
			}
		}

		// ---- 2. 路线工艺变换（4 条路线各具特色！）----
		float effectDurMult = 1.0F;
		int effectAmpBonus = 0;
		switch(out.routeId) {
		case BrewData.ROUTE_CRAFT:
			abv = abv * 0.55F + 3.0F;
			if(grainCount + fruitCount >= 2) harmony += 7.0F;
			if(nucCount > 0) harmony -= nucCount * 4.0F;
			if(oddCount > 0) harmony -= oddCount * 2.5F;
			effectDurMult = 1.20F;
			out.restoreFood = Math.max(out.restoreFood, 3 + grainCount + fruitCount);
			break;
		case BrewData.ROUTE_DISTILL:
			abv = abv * 1.48F + 16.0F;
			spicy += 16;
			if(grainCount > 0 || fp.fermentedSource) harmony += 8.0F;
			if(woodCount > 0) harmony += 5.0F;
			effectDurMult = 0.85F;
			effectAmpBonus = 1;
			break;
		case BrewData.ROUTE_PHARMA:
			abv = abv * 0.72F + 5.0F;
			bitter += 10;
			if(herbCount >= 1) {
				harmony += 8.0F + herbCount * 2.5F;
				out.antiDizzy = true;
			}
			if(fp.fermentedSource) harmony += 4.0F;
			if(oddCount > 0) harmony -= oddCount * 2.5F;
			out.instantHeal = Math.max(out.instantHeal, 2.5F + herbCount * 1.5F);
			effectDurMult = 1.75F;
			effectAmpBonus = (herbCount >= 2 ? 1 : 0);
			break;
		case BrewData.ROUTE_NUCLEAR:
			abv = abv * 1.15F + 10.0F;
			spicy += 12;
			xp += 18 + nucCount * 14;
			if(nucCount > 0 || fp.cherenkov) {
				// 核子特调路线将硬核核料转为高分协同加成！
				harmony += 10.0F + nucCount * 5.0F;
				cherenkov = true;
			} else if(toxicCount > 0) {
				harmony += 4.0F;
			} else {
				harmony -= 3.0F; // 普通原料走核子线略显平淡
			}
			if(oddCount > 0) {
				// 核子路线对奇葩工业杂料更具废土炼金宽容度
				harmony += oddCount * 2.5F;
			}
			effectDurMult = 1.35F;
			effectAmpBonus = 1;
			break;
		default:
			break;
		}

		// 多元原料搭配奖励：仅对正经可酿原料生效（塞一堆废铁零件不再白嫖搭配分）
		if(normalDistinctCount >= 2) harmony += 4.5F;
		if(normalDistinctCount >= 3) harmony += 4.0F;
		if(duplicateCount >= 2) tags.add("风味单一");
		if(ingList.isEmpty()) harmony -= 12.0F;

		// ---- 3. 温控精度评分（最佳温区满分，偏冷欠熟，过热焦糊）----
		double[] win = getRouteTempWindow(out.routeId);
		float tempScore;
		boolean scorched = maxTempC >= win[2];
		if(avgTempC >= win[0] && avgTempC <= win[1]) {
			tempScore = 13.0F;
		} else if(avgTempC < win[0]) {
			double diff = win[0] - avgTempC;
			tempScore = (float) Math.max(-12.0D, 13.0D - diff * 0.45D);
			if(diff > 18.0D) tags.add("欠熟微生");
		} else {
			double diff = avgTempC - win[1];
			tempScore = (float) Math.max(-18.0D, 13.0D - diff * 0.55D);
		}
		if(scorched) {
			tempScore -= 10.0F;
			bitter += 24;
			tags.add("焦糊杂味");
		}

		// ---- 4. 陈酿器皿与独特酿造法（木桶 / 石桶&黑曜石瓮 / 铜釜 / 铅盾桶 / 冰窖冷萃 / 伽马速陈）----
		float catalystRad = BrewRegistry.getCatalystRadiation(catalyst);
		int vesselType = BrewRegistry.getVesselType(catalyst);
		boolean hasNaturalWood = (vesselType == BrewRegistry.VESSEL_WOOD) || woodCount > 0;
		float agingFactor = agingTier <= 0 ? 0.35F : (agingTier == 1 ? 0.75F : (agingTier == 2 ? 1.25F : 2.10F));
		float agingBonus = 0.0F;

		if(catalystRad > 0.05F && agingTier > 0) {
			float dose = catalystRad * agingFactor;
			if(dose <= 90.0F) {
				out.agingMode = BrewData.AGING_GAMMA;
				// 黄金辐照剂量（1 ~ 90）：催出 12 ~ 100 年珍藏，大幅提分并赋予电离回甘
				double norm = Math.min(1.0D, Math.log1p(dose) / Math.log1p(90.0D));
				out.agingYears = Math.max(10, (int) Math.round(10.0D + 90.0D * norm));
				agingBonus = (float) (8.0D + 11.0D * norm);
				float gammaRad = Math.max(0.25F, dose * 0.08F);
				rad += gammaRad;
				ingHazards[0] += gammaRad * 0.5F;
				cherenkov = true;
				effectDurMult *= (1.0F + 0.55F * (float) norm);
				tags.add("电离回甘");
				// 向切伦科夫冰蓝微调液色
				rSum += 45.0D; gSum += 205.0D; bSum += 255.0D; cWeight += 0.9D;
			} else {
				// 辐照过载变异！年份直冲半衰期刻度，狂暴高阶增益 + 显著辐射风险
				out.agingMode = BrewData.AGING_OVERDOSE;
				out.agingYears = Math.min(999, 120 + (int) Math.min(879.0F, dose * 0.6F));
				agingBonus = (out.routeId == BrewData.ROUTE_NUCLEAR) ? 14.0F : -6.0F;
				float overRad = Math.min(300.0F, 12.0F + dose * 0.25F);
				rad += overRad;
				ingHazards[0] += overRad * 0.6F;
				cherenkov = true;
				effectDurMult *= 1.8F;
				effectAmpBonus += 1;
				tags.add("半衰期变异");
				mergeEffect(effectMap, Potion.damageBoost.id, 1800, 2);
				mergeEffect(effectMap, Potion.moveSpeed.id, 1800, 1);
				rSum += 35.0D; gSum += 255.0D; bSum += 235.0D; cWeight += 1.4D;
			}
		} else if(vesselType == BrewRegistry.VESSEL_STONE || vesselType == BrewRegistry.VESSEL_OBSIDIAN) {
			// 石桶 / 陶瓮 / 黑曜石玄武地窖：大幅柔化杂味与辛辣，显著延长草药/药酒增益时间
			boolean obsidian = (vesselType == BrewRegistry.VESSEL_OBSIDIAN);
			out.agingMode = BrewData.AGING_STONE;
			int baseY = agingTier == 0 ? 2 : (agingTier == 1 ? 5 : (agingTier == 2 ? 12 : 20));
			out.agingYears = baseY + (obsidian ? 5 : 2);
			float baseBonus = agingTier == 0 ? 4.0F : (agingTier == 1 ? 8.0F : (agingTier == 2 ? 13.0F : 17.0F));
			agingBonus = baseBonus + (obsidian ? 3.5F : 1.5F)
					+ (out.routeId == BrewData.ROUTE_PHARMA || out.routeId == BrewData.ROUTE_CRAFT ? 3.0F : 0.0F);
			spicy = Math.max(0, spicy - 10);
			bitter = Math.max(0, bitter - 6);
			effectDurMult *= (1.22F + 0.12F * agingTier);
			tags.add(obsidian ? "玄武地窖" : "石桶窖香");
		} else if(vesselType == BrewRegistry.VESSEL_COPPER) {
			// 铜釜脱硫精陈：消除苦涩异味与杂酸，高温精馏/麦芽酒大幅提分
			out.agingMode = BrewData.AGING_COPPER;
			out.agingYears = agingTier == 0 ? 1 : (agingTier == 1 ? 3 : (agingTier == 2 ? 7 : 12));
			float baseBonus = agingTier == 0 ? 3.5F : (agingTier == 1 ? 7.5F : (agingTier == 2 ? 12.0F : 16.0F));
			agingBonus = baseBonus + (out.routeId == BrewData.ROUTE_DISTILL ? 5.0F : 1.5F);
			bitter = Math.max(0, bitter - 14);
			sour = Math.max(0, sour - 6);
			abv += 3.0F;
			effectDurMult *= (1.08F + 0.08F * agingTier);
			tags.add("铜釜脱硫");
		} else if(vesselType == BrewRegistry.VESSEL_LEAD) {
			// 铅盾 / 工业金属桶屏蔽净酿：大幅吸收成品残留辐射，并转化为清辐/抗辐效能！
			out.agingMode = BrewData.AGING_LEAD;
			out.agingYears = agingTier == 0 ? 1 : (agingTier == 1 ? 4 : (agingTier == 2 ? 9 : 15));
			float baseBonus = agingTier == 0 ? 3.0F : (agingTier == 1 ? 7.0F : (agingTier == 2 ? 11.0F : 15.0F));
			agingBonus = baseBonus + (rad > 0.5F ? 5.0F : 2.0F);
			float absorbed = rad * 0.65F;
			rad = Math.max(0.0F, rad - absorbed);
			cleanse += 15.0F + absorbed * 1.5F;
			mergeEffect(effectMap, Potion.resistance.id, 1800 + agingTier * 400, 0);
			tags.add("铅盾净酿");
		} else if(vesselType == BrewRegistry.VESSEL_CRYO) {
			// 冰窖 / 液氧桶冷萃：极致冰爽压辣，提甜解腻，附带抗火/迅捷感
			out.agingMode = BrewData.AGING_CRYO;
			out.agingYears = agingTier == 0 ? 1 : (agingTier == 1 ? 2 : (agingTier == 2 ? 5 : 9));
			float baseBonus = agingTier == 0 ? 3.5F : (agingTier == 1 ? 7.5F : (agingTier == 2 ? 11.5F : 15.0F));
			agingBonus = baseBonus + (spicy >= 20 ? 4.0F : 1.5F);
			spicy = Math.max(0, spicy - 16);
			sweet += 8;
			sour += 4;
			mergeEffect(effectMap, Potion.fireResistance.id, 1600 + agingTier * 400, 0);
			rSum += 165.0D; gSum += 225.0D; bSum += 255.0D; cWeight += 0.6D;
			tags.add("冰窖冷萃");
		} else if(hasNaturalWood) {
			out.agingMode = BrewData.AGING_NATURAL;
			int baseY = agingTier == 0 ? 1 : (agingTier == 1 ? 3 : (agingTier == 2 ? 8 : 15));
			out.agingYears = baseY + 3;
			float baseBonus = agingTier == 0 ? 2.0F : (agingTier == 1 ? 6.0F : (agingTier == 2 ? 10.0F : 14.0F));
			agingBonus = baseBonus + 4.0F;
			spicy = Math.max(0, spicy - 6);
			tags.add("橡木醇香");
			effectDurMult *= (1.0F + 0.12F * agingTier);
		} else if(agingTier > 0) {
			// 未放木桶/器皿时属于「静置熟化」，不再误显示为「木桶陈酿」
			out.agingMode = BrewData.AGING_RESTED;
			out.agingYears = agingTier == 1 ? 1 : (agingTier == 2 ? 3 : 6);
			agingBonus = agingTier == 1 ? 3.5F : (agingTier == 2 ? 6.5F : 9.5F);
			tags.add("静置醇熟");
			effectDurMult *= (1.0F + 0.06F * agingTier);
		} else {
			out.agingMode = BrewData.AGING_NONE;
			out.agingYears = 0;
			agingBonus = 0.0F;
		}

		// 器皿衍生的特有非药水属性与专属主动机制（6 种器皿各自鲜明区分）
		if(out.agingMode == BrewData.AGING_LEAD) {
			out.antiDizzy = true;
			if(out.specialTrait == BrewData.TRAIT_NONE) out.specialTrait = BrewData.TRAIT_IRON_STOMACH;
		} else if(out.agingMode == BrewData.AGING_CRYO) {
			out.extinguishFire = true;
			if(out.specialTrait == BrewData.TRAIT_NONE) out.specialTrait = BrewData.TRAIT_CRYO_NOVA;
		} else if(out.agingMode == BrewData.AGING_COPPER) {
			if(out.specialTrait == BrewData.TRAIT_NONE) out.specialTrait = BrewData.TRAIT_MAGNET_SIPHON;
		} else if(out.agingMode == BrewData.AGING_GAMMA || out.agingMode == BrewData.AGING_OVERDOSE) {
			if(out.specialTrait == BrewData.TRAIT_NONE) out.specialTrait = BrewData.TRAIT_RAD_PULSE;
		} else if(out.agingMode == BrewData.AGING_STONE) {
			if(out.specialTrait == BrewData.TRAIT_NONE) {
				out.specialTrait = (toxicCount > 0 || bitter >= 35) ? BrewData.TRAIT_PHANTOM_STEP
						: (herbCount > 0 ? BrewData.TRAIT_BOTANICAL_AURA : BrewData.TRAIT_NONE);
			}
		}

		// 深陈不再机械封顶：温和压缩静态陈酿加分上限
		agingBonus *= 0.68F;

		// ---- 5. 实际成瓶批次随机发酵波动 + 奇遇/事故事件（工业垃圾 / 无心插柳 / 醉翁之意）& 最终评分 ----
		float batchLuck = 0.0F;
		float extraScoreSwing = 0.0F;
		boolean darkConcoction = false;
		boolean abyssalMiracle = false;
		boolean industrialTrash = false;
		boolean happyAccident = false;
		boolean beyondBottle = false;
		List<BrewEffect> cursedDebuffs = new ArrayList<BrewEffect>(3);

		// 即使在无随机源的静态预览下，2 代及以上复酿也应显露变质浑浊倾向
		if(out.blendDepth >= 2 && rand == null) {
			darkConcoction = true;
			extraScoreSwing -= (out.blendDepth >= 3 ? 32.0F : 18.0F);
			bitter += out.blendDepth >= 3 ? 32 : 20;
			sour += out.blendDepth >= 3 ? 24 : 16;
			spicy += out.blendDepth >= 3 ? 22 : 14;
			tags.add(out.blendDepth >= 3 ? "重度变质" : "劣质勾兑");
			cursedDebuffs.add(new BrewEffect(Potion.confusion.id, 20 * (12 + out.blendDepth * 5), 0));
			if(out.blendDepth >= 3) {
				cursedDebuffs.add(new BrewEffect(Potion.hunger.id, 20 * 25, 1));
			}
		}

		if(rand != null) {
			batchLuck = rand.nextFloat() - rand.nextFloat();

			if(out.blendDepth >= 3) {
				// 3 代及以上反复混酿：90% 概率重度变质为工业废酒/残渣，10% 奇迹澄清
				float abyssRoll = rand.nextFloat();
				if(abyssRoll < 0.90F) {
					darkConcoction = true;
					extraScoreSwing -= (28.0F + rand.nextFloat() * 18.0F);
					bitter += 30 + rand.nextInt(18);
					sour += 24 + rand.nextInt(16);
					spicy += 22 + rand.nextInt(18);
					tags.add("重度变质");
					tags.add(rand.nextBoolean() ? "成分不明" : "饮用自负");
					addRandomDarkDebuffs(cursedDebuffs, 2, true, rand);
				} else {
					abyssalMiracle = true;
					extraScoreSwing += (18.0F + rand.nextFloat() * 12.0F);
					effectDurMult *= 1.25F;
					tags.add("奇迹澄清");
					tags.add("釜底回甘");
				}
			} else if(out.blendDepth == 2) {
				// 2 代复酿：84% 概率演变为劣质勾兑工业杂酒（浑浊发黑、带 1~2 条副作用 + 叠加多 Buff）
				float darkRoll = rand.nextFloat();
				if(darkRoll < 0.84F) {
					darkConcoction = true;
					extraScoreSwing -= (16.0F + rand.nextFloat() * 16.0F);
					bitter += 20 + rand.nextInt(14);
					sour += 16 + rand.nextInt(12);
					spicy += 12 + rand.nextInt(14);
					tags.add("劣质勾兑");
					tags.add(rand.nextBoolean() ? "胃部警报" : "浑浊沉淀");
					addRandomDarkDebuffs(cursedDebuffs, rand.nextFloat() < 0.55F ? 2 : 1, false, rand);
				} else {
					extraScoreSwing += (8.0F + rand.nextFloat() * 8.0F);
					effectDurMult *= 1.15F;
					tags.add("意外澄清");
				}
			} else if(blendedBottleCount >= 2) {
				// 1 代多瓶同酿：36% 串味翻车带黑暗料理前兆，40% 略显驳杂，24% 灵魂调和
				float roll = rand.nextFloat();
				if(roll < 0.36F) {
					darkConcoction = true;
					extraScoreSwing -= (14.0F + rand.nextFloat() * 14.0F);
					bitter += 16 + rand.nextInt(12);
					sour += 12 + rand.nextInt(12);
					tags.add(rand.nextBoolean() ? "五味杂陈" : "风味打架");
					addRandomDarkDebuffs(cursedDebuffs, 1, false, rand);
				} else if(roll < 0.76F) {
					extraScoreSwing -= (3.0F + rand.nextFloat() * 7.0F);
					tags.add("层次驳杂");
				} else {
					extraScoreSwing += (6.0F + rand.nextFloat() * 8.0F);
					effectDurMult *= 1.15F;
					tags.add("灵魂调和");
				}
			} else {
				// 常规单轮酿造：动态计算「发酵翻车成工业垃圾」「无心插柳」「醉翁之意不在酒」概率
				// 正经控温酿造更稳定；过热焦糊、硬塞工业零件或剧毒基液大幅提高翻车风险，同时也小幅抬高“无心插柳”的欧皇逆袭率！
				float trashChance = 0.055F;
				if(scorched) trashChance += 0.22F;
				if(oddCount > 0) {
					trashChance += (out.routeId == BrewData.ROUTE_NUCLEAR ? 0.055F : 0.11F) * oddCount;
				}
				if(fp.toxic || toxicCount > 0) trashChance += 0.08F;
				trashChance = Math.min(0.55F, trashChance);

				float happyChance = Math.min(0.15F, 0.065F + oddCount * 0.025F + ((fp.toxic || toxicCount > 0) ? 0.015F : 0.0F));
				// 「醉翁之意不在酒」（低度治愈醒神清露）仅在非剧毒、非核料、非异物、无危险词条的干净配方上触发，
				// 避免把高浓缩铀燃料棒/迪伽马/遇水爆炸等危险品莫名抹成零危害「草木生机醒神清露」！
				boolean allowBeyond = !fp.toxic && toxicCount == 0 && nucCount == 0 && rad <= 2.0F && oddCount == 0 && !hasIngredientHazard;
				float beyondChance = allowBeyond ? 0.06F : 0.0F;

				float fateRoll = rand.nextFloat();
				if(fateRoll < trashChance && !BrewLegendary.isBigSmokeCombo(baseFluid, ingredients)
						&& !BrewLegendary.isYuzusoftCombo(baseFluid, ingredients)
						&& !BrewLegendary.isRapidDecayCombo(baseFluid, ingredients)
						&& (hasOtherFluids || scorched || !BrewLegendary.isAnhydrousEthanolCombo(baseFluid, ingredients))) {
					// 突发发酵/糊锅/异物污染事故：沦为工业垃圾！
					industrialTrash = true;
					darkConcoction = true;
					bitter += 28 + rand.nextInt(16);
					sour += 22 + rand.nextInt(14);
					rad += 1.5F + rand.nextFloat() * 4.5F;
					out.instantHeal = 0.0F;
					out.cureDebuffs = false;
					out.restoreFood = 0;
					out.specialTrait = BrewData.TRAIT_NONE;
					addRandomDarkDebuffs(cursedDebuffs, 2, false, rand);
				} else if(fateRoll < trashChance + happyChance) {
					// 「无心插柳柳成荫」：平凡或奇葩配方意外绽放成绝佳珍酿！
					happyAccident = true;
					extraScoreSwing += (24.0F + rand.nextFloat() * 12.0F);
					effectDurMult *= 1.30F;
					effectAmpBonus += 1;
					if(!fp.toxic && fp.radAdd <= 2.0F && nucCount == 0 && rad <= 3.0F) {
						rad = 0.0F;
						cleanse += 15.0F;
					} else {
						rad *= 0.65F;
					}
				} else if(beyondChance > 0.0F && fateRoll < trashChance + happyChance + beyondChance) {
					// 6% 概率「醉翁之意不在酒」：酒劲退散，蜕变为高经验、强净化、纯功能性的醒神清露！
					beyondBottle = true;
					abv = Math.min(12.0F, Math.max(0.5F, abv * 0.30F));
					extraScoreSwing += (10.0F + rand.nextFloat() * 9.0F);
					xp += 95 + rand.nextInt(90);
					out.antiDizzy = true;
					out.cureDebuffs = true;
					out.instantHeal = Math.max(out.instantHeal, 5.0F);
					out.restoreFood = Math.max(out.restoreFood, 6);
					rad = 0.0F;
				} else {
					// 其余常规批次的宽幅发酵起伏
					float eventRoll = rand.nextFloat();
					if(eventRoll < 0.24F) {
						extraScoreSwing -= (6.0F + rand.nextFloat() * 8.0F);
						tags.add(rand.nextBoolean() ? "发酵失衡" : "微酸走味");
						sour += 10;
					} else if(eventRoll > 0.93F) {
						extraScoreSwing += (7.0F + rand.nextFloat() * 4.5F);
						effectDurMult *= 1.15F;
						tags.add("神来之笔");
					} else if(eventRoll > 0.75F) {
						extraScoreSwing += (2.5F + rand.nextFloat() * 3.5F);
					}
				}
			}

			// 即使在多瓶混酿中也保留小概率「无心插柳」或「醉翁之意」反转
			if(!industrialTrash && !happyAccident && !beyondBottle && !abyssalMiracle && out.blendDepth >= 1 && out.blendDepth <= 2) {
				float blendFate = rand.nextFloat();
				boolean allowBlendBeyond = !fp.toxic && toxicCount == 0 && nucCount == 0 && rad <= 2.0F && oddCount == 0 && !hasIngredientHazard;
				if(blendFate < 0.05F) {
					happyAccident = true;
					darkConcoction = false;
					cursedDebuffs.clear();
					extraScoreSwing = 26.0F + rand.nextFloat() * 10.0F;
					effectDurMult *= 1.30F;
				} else if(allowBlendBeyond && blendFate < 0.09F) {
					beyondBottle = true;
					darkConcoction = false;
					cursedDebuffs.clear();
					abv = Math.min(10.0F, Math.max(0.5F, abv * 0.25F));
					xp += 110 + rand.nextInt(80);
					out.antiDizzy = true;
					out.cureDebuffs = true;
					out.restoreFood = Math.max(out.restoreFood, 6);
				}
			}

			// 仅在非翻车批次按路线赋予独特的不固定惊喜效果（四路线效果池互不雷同）
			if(!industrialTrash && !beyondBottle && rand.nextFloat() < 0.34F) {
				int[] routePool;
				switch(out.routeId) {
				case BrewData.ROUTE_DISTILL:
					routePool = new int[] { Potion.damageBoost.id, Potion.fireResistance.id, Potion.resistance.id };
					break;
				case BrewData.ROUTE_PHARMA:
					routePool = new int[] { Potion.regeneration.id, Potion.field_76434_w.id, Potion.invisibility.id };
					break;
				case BrewData.ROUTE_NUCLEAR:
					routePool = new int[] { Potion.digSpeed.id, Potion.nightVision.id, Potion.moveSpeed.id };
					break;
				default:
					routePool = new int[] { Potion.jump.id, Potion.waterBreathing.id, Potion.field_76444_x.id };
					break;
				}
				int picked = routePool[rand.nextInt(routePool.length)];
				mergeEffect(effectMap, picked, 20 * (90 + rand.nextInt(120)), rand.nextFloat() < 0.35F ? 1 : 0);
			}

			// 醉翁之意不在酒：强制偏向探索/辅助/实用功能效果，而非醉酒蛮力
			if(beyondBottle) {
				effectMap.remove(Integer.valueOf(Potion.damageBoost.id));
				effectMap.remove(Integer.valueOf(Potion.confusion.id));
				int[] utilPool = new int[] {
						Potion.nightVision.id, Potion.waterBreathing.id, Potion.digSpeed.id,
						Potion.moveSpeed.id, Potion.jump.id
				};
				int i1 = rand.nextInt(utilPool.length);
				int i2 = (i1 + 1 + rand.nextInt(utilPool.length - 1)) % utilPool.length;
				mergeEffect(effectMap, utilPool[i1], 20 * 240, 1);
				mergeEffect(effectMap, utilPool[i2], 20 * 240, 1);
			}

			// 工业垃圾翻车：清空绝大多数正面增益，但保留强酸/剧毒/毒剂等真实的负面伤害词条
			if(industrialTrash) {
				BrewEffect weakResidue = null;
				List<BrewEffect> keptBad = new ArrayList<BrewEffect>();
				for(BrewEffect e : effectMap.values()) {
					Potion p = (e.potionId >= 0 && e.potionId < Potion.potionTypes.length) ? Potion.potionTypes[e.potionId] : null;
					if(p != null && com.hbm.potion.HbmPotion.getIsBadEffect(p)) {
						keptBad.add(e);
					} else if(p != null && weakResidue == null) {
						weakResidue = new BrewEffect(e.potionId, Math.max(120, e.durationTicks / 4), 0);
					}
				}
				effectMap.clear();
				for(int b = 0; b < keptBad.size(); b++) {
					BrewEffect be = keptBad.get(b);
					effectMap.put(Integer.valueOf(be.potionId), be);
				}
				if(weakResidue != null && rand.nextFloat() < 0.45F) {
					effectMap.put(Integer.valueOf(weakResidue.potionId), weakResidue);
				}
			}

			// 趣味随机微变（约 22% 概率触发意外风味小插曲，翻车批次除外）
			if(!industrialTrash) {
				float twist = rand.nextFloat();
				if(twist < 0.06F) {
					abv += 5.5F;
					spicy += 12;
					tags.add("烈焰回冲");
					mergeEffect(effectMap, Potion.fireResistance.id, 20 * 150, 0);
				} else if(twist < 0.12F) {
					xp += 18 + rand.nextInt(28);
					tags.add("神秘余韵");
				} else if(twist < 0.17F) {
					sweet += 12;
					tags.add("意外起泡");
					mergeEffect(effectMap, Potion.jump.id, 20 * 140, 0);
				} else if(twist < 0.22F) {
					bitter += 14;
					extraScoreSwing -= 4.5F;
					tags.add("浑浊沉淀");
				}
			}

			abv += batchLuck * 3.2F;
			sweet += rand.nextInt(15) - 7;
			sour += rand.nextInt(15) - 7;
			bitter += rand.nextInt(15) - 7;
			spicy += rand.nextInt(15) - 7;
			if(out.agingYears >= 3) {
				int deltaY = Math.round(out.agingYears * (batchLuck * 0.22F));
				out.agingYears = Math.max(1, out.agingYears + deltaY);
			}
		}

		out.sweet = clampInt(sweet, 0, 100);
		out.sour = clampInt(sour, 0, 100);
		out.bitter = clampInt(bitter, 0, 100);
		out.spicy = clampInt(spicy, 0, 100);
		out.abv = Math.max(0.0F, Math.min(98.0F, Math.round(abv * 10.0F) / 10.0F));

		float balanceBonus = 0.0F;
		int maxAxis = Math.max(Math.max(out.sweet, out.sour), Math.max(out.bitter, out.spicy));
		int minAxis = Math.min(Math.min(out.sweet, out.sour), Math.min(out.bitter, out.spicy));
		if(maxAxis >= 15 && maxAxis <= 70 && (maxAxis - minAxis) <= 50) {
			balanceBonus = 5.0F;
		} else if(maxAxis > 85) {
			balanceBonus = -4.0F;
		}
		if(out.abv >= 65.0F) tags.add("烈性呛喉");
		else if(out.abv <= 12.0F && out.sweet >= 30) tags.add("微醺甘醇");

		// 若多瓶混合超过 2 瓶且本身风格过多，基础和谐略微扣一点稳定度（风味越杂越难掌控）
		float blendComplexityPenalty = (blendedBottleCount >= 2 ? (blendedBottleCount * 2.5F) : 0.0F)
				+ (out.blendDepth >= 2 && !abyssalMiracle ? out.blendDepth * 4.0F : 0.0F);

		// 静态工艺基础分软封顶（最高 87.5）：保证任何常规/深陈配方都不会静态保底 S+，真正冲 S+ 需要天时发酵发挥！
		float staticScore = harmony + tempScore + agingBonus + balanceBonus - blendComplexityPenalty;
		if(staticScore > 76.0F) {
			staticScore = 76.0F + (staticScore - 76.0F) * 0.35F;
		}
		staticScore = Math.min(87.5F, staticScore);

		// ---- 5B. 三阶梯原料品质与精馏对口加成（直酿不锁配方，但均分低 15~22 且保留 10% 匠心偶得概率）----
		FluidType resolvedFluid = baseFluid != null ? baseFluid : Fluids.WATER;
		int fluidTier = BrewRegistry.getFluidBrewTier(resolvedFluid);
		boolean hasLees = hasItemInStacks(ingStacks, com.makentmgreatagain.init.ModItems.distill_lees);
		boolean hasAroma = hasItemInStacks(ingStacks, com.makentmgreatagain.init.ModItems.aroma_concentrate);
		boolean distilledMatched = (fluidTier == 2) && BrewRegistry.isDistilledFluidMatched(
				resolvedFluid, out.routeId, grainCount, fruitCount, herbCount, nucCount);

		boolean craftBreakthrough = false;
		if(fluidTier < 2 && rand != null && !industrialTrash && !darkConcoction && !happyAccident && !abyssalMiracle) {
			float luckyChance = hasAroma ? 0.14F : (hasLees ? 0.11F : 0.10F);
			if(rand.nextFloat() < luckyChance) {
				craftBreakthrough = true;
				tags.add("匠心偶得");
			}
		}

		float tierScoreDelta = 0.0F;
		float tierDurMult = 1.0F;
		int tierAmpPenalty = 0;
		float legendFloor = 72.0F;

		if(fluidTier == 0) {
			if(!craftBreakthrough && !happyAccident && !abyssalMiracle) {
				tierScoreDelta -= (rand != null ? (15.0F + rand.nextFloat() * 7.0F) : 18.5F);
				tierDurMult = 0.75F;
				tierAmpPenalty = 1;
				legendFloor = 52.0F;
			}
		} else if(fluidTier == 1) {
			if(!craftBreakthrough && !happyAccident && !abyssalMiracle) {
				tierScoreDelta -= (rand != null ? (6.0F + rand.nextFloat() * 4.0F) : 8.0F);
				tierDurMult = 0.90F;
				legendFloor = 64.0F;
			}
		} else {
			// 阶梯 3：精馏基液，零降档并按是否对口赋予额外加成
			if(distilledMatched) {
				tierScoreDelta += (rand != null ? (8.0F + rand.nextFloat() * 7.0F) : 11.0F);
				tierDurMult = 1.15F;
				effectAmpBonus += 1;
				legendFloor = 78.0F;
				tags.add("精馏提纯");
			} else {
				tierScoreDelta += 4.0F;
				tierDurMult = 1.05F;
				legendFloor = 74.0F;
			}
		}

		// 精馏副产固体加成（温和增幅，拉长整体培育流程，避免一次给满）
		if(hasLees && (grainCount > 0 || fruitCount > 0 || out.routeId == BrewData.ROUTE_DISTILL || out.routeId == BrewData.ROUTE_CRAFT)) {
			tierScoreDelta += 1.5F;
			legendFloor = Math.min(80.0F, legendFloor + 1.0F);
		}
		if(hasAroma) {
			tierScoreDelta += 3.5F;
			tierDurMult *= 1.05F;
			legendFloor = Math.min(82.0F, legendFloor + 2.5F);
		}
		effectDurMult *= tierDurMult;

		float rawScore = staticScore + batchLuck * 11.5F + extraScoreSwing + tierScoreDelta;
		if(industrialTrash) {
			rawScore = 12.0F + (rand != null ? rand.nextFloat() * 21.5F : 10.0F);
		} else if(happyAccident) {
			rawScore = Math.max(rawScore, 86.0F + (rand != null ? rand.nextFloat() * 12.5F : 6.0F));
		} else if(abyssalMiracle) {
			rawScore = Math.max(rawScore, 91.0F);
		}
		out.score = Math.max(1.0F, Math.min(100.0F, Math.round(rawScore * 10.0F) / 10.0F));

		// 鲜明的个性主动机制分配（让不同路线/风味/奇遇的酒喝起来截然不同！）
		if(industrialTrash) {
			out.specialTrait = BrewData.TRAIT_NONE;
		} else if(beyondBottle) {
			int[] utilTraits = new int[] {
					BrewData.TRAIT_MAGNET_SIPHON, BrewData.TRAIT_PHASE_BLINK,
					BrewData.TRAIT_BOTANICAL_AURA, BrewData.TRAIT_LUCKY_SURGE
			};
			out.specialTrait = utilTraits[rand != null ? rand.nextInt(utilTraits.length) : 0];
		} else if(happyAccident && out.specialTrait == BrewData.TRAIT_NONE) {
			int[] luckyTraits = new int[] {
					BrewData.TRAIT_LUCKY_SURGE, BrewData.TRAIT_BOTANICAL_AURA,
					BrewData.TRAIT_MAGNET_SIPHON, BrewData.TRAIT_PHASE_BLINK, BrewData.TRAIT_CRYO_NOVA
			};
			out.specialTrait = luckyTraits[rand != null ? rand.nextInt(luckyTraits.length) : 0];
		} else if(out.specialTrait == BrewData.TRAIT_NONE && !darkConcoction) {
			// 按路线与酒体个性定向觉醒对应机制，避免所有酒千篇一律
			if(out.routeId == BrewData.ROUTE_DISTILL && out.abv >= 62.0F) {
				out.specialTrait = (out.spicy >= 45) ? BrewData.TRAIT_THERMAL_SHOCK : BrewData.TRAIT_BERSERK_RUSH;
			} else if(out.routeId == BrewData.ROUTE_NUCLEAR && (cherenkov || nucCount >= 1)) {
				out.specialTrait = (rand != null && rand.nextBoolean()) ? BrewData.TRAIT_PHASE_BLINK : BrewData.TRAIT_RAD_PULSE;
			} else if(out.routeId == BrewData.ROUTE_PHARMA && herbCount >= 1) {
				out.specialTrait = (out.bitter >= 35 || toxicCount > 0) ? BrewData.TRAIT_PHANTOM_STEP : BrewData.TRAIT_BOTANICAL_AURA;
			} else if(out.routeId == BrewData.ROUTE_CRAFT && out.score >= 70.0F && (grainCount + fruitCount >= 2)) {
				out.specialTrait = (out.sweet >= 45) ? BrewData.TRAIT_BOTANICAL_AURA : BrewData.TRAIT_MAGNET_SIPHON;
			} else if(rand != null && out.score >= 68.0F && rand.nextFloat() < 0.24F) {
				out.specialTrait = BrewData.TRAIT_LUCKY_SURGE;
			}
		}

		// 液色随奇遇与翻车鲜明分化
		if(industrialTrash) {
			rSum = 96.0D; gSum = 92.0D; bSum = 54.0D; cWeight = 1.0D;
			cherenkov = false;
		} else if(darkConcoction) {
			double sludgeW = out.blendDepth >= 3 ? 4.2D : (out.blendDepth == 2 ? 2.6D : 1.4D);
			boolean purpleSludge = (out.blendDepth % 2 == 0);
			rSum += (purpleSludge ? 62.0D : 58.0D) * sludgeW;
			gSum += (purpleSludge ? 34.0D : 74.0D) * sludgeW;
			bSum += (purpleSludge ? 72.0D : 28.0D) * sludgeW;
			cWeight += sludgeW;
		} else if(happyAccident) {
			rSum += 245.0D * 1.8D;
			gSum += 210.0D * 1.8D;
			bSum += 75.0D * 1.8D;
			cWeight += 1.8D;
		} else if(beyondBottle) {
			rSum += 90.0D * 2.0D;
			gSum += 235.0D * 2.0D;
			bSum += 205.0D * 2.0D;
			cWeight += 2.0D;
		} else if(abyssalMiracle) {
			rSum += 165.0D * 2.5D;
			gSum += 55.0D * 2.5D;
			bSum += 255.0D * 2.5D;
			cWeight += 2.5D;
			cherenkov = true;
		}

		// 按「单一主导风味轴 + 路线定位」差异化赋予招牌效果（强酸/毒剂/工业废液基底不享受甜酸苦辣正面福利）
		if(!industrialTrash && !beyondBottle && !fp.toxic) {
			int domAxis = 0; // 0=sweet, 1=sour, 2=bitter, 3=spicy
			int domVal = out.sweet;
			if(out.sour > domVal)   { domAxis = 1; domVal = out.sour; }
			if(out.bitter > domVal) { domAxis = 2; domVal = out.bitter; }
			if(out.spicy > domVal)  { domAxis = 3; domVal = out.spicy; }

			if(domVal >= 36) {
				switch(domAxis) {
				case 0: // 甜润主导：饱食续航 + 伤害吸收
					out.restoreFood = Math.max(out.restoreFood, 3 + out.sweet / 18);
					mergeEffect(effectMap, Potion.field_76444_x.id, 20 * (120 + out.sweet), out.sweet >= 70 ? 2 : (out.sweet >= 52 ? 1 : 0));
					break;
				case 1: // 酸爽主导：迅捷 + 急迫（灵动采掘）
					mergeEffect(effectMap, Potion.moveSpeed.id, 20 * (110 + out.sour * 2), out.sour >= 58 ? 1 : 0);
					mergeEffect(effectMap, Potion.digSpeed.id, 20 * (110 + out.sour * 2), out.sour >= 62 ? 1 : 0);
					break;
				case 2: // 苦醇主导：抗性提升 + 清醒护肝（沉稳防御）
					out.antiDizzy = true;
					mergeEffect(effectMap, Potion.resistance.id, 20 * (120 + out.bitter * 2), out.bitter >= 62 ? 1 : 0);
					break;
				case 3: // 辛辣主导：抗火 + 烈焰酒气（高辣附力量）
					igniteBurp = true;
					mergeEffect(effectMap, Potion.fireResistance.id, 20 * (140 + out.spicy * 2), 0);
					if(out.spicy >= 54 || out.abv >= 55.0F) {
						mergeEffect(effectMap, Potion.damageBoost.id, 20 * (100 + out.spicy), out.abv >= 72.0F ? 2 : 1);
					}
					break;
				default:
					break;
				}
			}

			// 路线独有招牌增益（进一步拉开 4 条路线的手感差异）
			if(out.routeId == BrewData.ROUTE_PHARMA && (herbCount >= 1 || out.agingMode == BrewData.AGING_STONE)) {
				mergeEffect(effectMap, Potion.field_76434_w.id, 20 * (160 + agingTier * 45), herbCount >= 2 ? 1 : 0);
			} else if(out.routeId == BrewData.ROUTE_DISTILL && out.abv >= 50.0F) {
				mergeEffect(effectMap, Potion.damageBoost.id, 20 * (95 + (int) out.abv), out.abv >= 75.0F ? 2 : 1);
			} else if(out.routeId == BrewData.ROUTE_NUCLEAR && (nucCount >= 1 || cherenkov)) {
				mergeEffect(effectMap, Potion.nightVision.id, 20 * (180 + agingTier * 40), 0);
				if(distinctCount >= 2) {
					mergeEffect(effectMap, Potion.digSpeed.id, 20 * (140 + agingTier * 30), out.score >= 88.0F ? 1 : 0);
				}
			} else if(out.routeId == BrewData.ROUTE_CRAFT && distinctCount >= 2) {
				mergeEffect(effectMap, Potion.jump.id, 20 * (140 + agingTier * 30), out.score >= 82.0F ? 1 : 0);
			}
		}

		int rr = clampInt((int) Math.round(rSum / cWeight), 0, 255);
		int gg = clampInt((int) Math.round(gSum / cWeight), 0, 255);
		int bb = clampInt((int) Math.round(bSum / cWeight), 0, 255);
		out.color = (rr << 16) | (gg << 8) | bb;
		out.cherenkovGlow = cherenkov;
		out.igniteBurp = igniteBurp;
		out.sealColor = BrewData.computeSealColor(out.score, out.cherenkovGlow);
		out.residualRad = Math.max(0.0F, Math.round(rad * 10.0F) / 10.0F);
		out.cleanseRad = Math.max(0.0F, Math.round(cleanse * 10.0F) / 10.0F);
		out.xpBonus = Math.max(0, xp);

		// 评级与 Buff 强度挂钩，但严禁一味叠等级与数值膨胀：
		// 每条正面效果按实用上限封顶（如速度/跳跃不超失控档），并带独立随机升/降阶与时长权衡（爆发 vs 续航）！
		int maxPositiveEffects;
		int maxPositiveAmp;
		float gradeDurScale;
		float tierUpChance;
		boolean isSPlus = out.score >= 95.0F;
		if(isSPlus) {
			maxPositiveEffects = blendedBottleCount >= 2 ? 7 : 6;
			maxPositiveAmp = 3;
			gradeDurScale = 1.45F;
			tierUpChance = 0.42F;
		} else if(out.score >= 88.0F) {
			maxPositiveEffects = blendedBottleCount >= 2 ? 6 : 5;
			maxPositiveAmp = 2;
			gradeDurScale = 1.25F;
			tierUpChance = 0.34F;
		} else if(out.score >= 78.0F) {
			maxPositiveEffects = 4;
			maxPositiveAmp = 2;
			gradeDurScale = 1.05F;
			tierUpChance = 0.25F;
		} else if(out.score >= 65.0F) {
			maxPositiveEffects = 3;
			maxPositiveAmp = 1;
			gradeDurScale = 0.88F;
			tierUpChance = 0.18F;
		} else if(out.score >= 45.0F) {
			maxPositiveEffects = 2;
			maxPositiveAmp = 1;
			gradeDurScale = 0.68F;
			tierUpChance = 0.10F;
		} else {
			maxPositiveEffects = 1;
			maxPositiveAmp = 0;
			gradeDurScale = 0.45F;
			tierUpChance = 0.0F;
		}
		// 工艺/奇遇加成不再无脑 +1 锁死全部药效等级，而是转化为随机跃阶的概率提升
		tierUpChance = Math.min(0.60F, tierUpChance + effectAmpBonus * 0.12F);

		List<BrewEffect> candidateList = new ArrayList<BrewEffect>(effectMap.values());
		if(rand != null && candidateList.size() > 2) {
			// 保留首条核心效果在第一位，其余次要效果洗牌，避免同配方每次永远出死板顺序
			BrewEffect anchor = candidateList.remove(0);
			Collections.shuffle(candidateList, rand);
			candidateList.add(0, anchor);
		}

		int posCount = 0;
		for(int idx = 0; idx < candidateList.size(); idx++) {
			BrewEffect e = candidateList.get(idx);
			Potion p = (e.potionId >= 0 && e.potionId < Potion.potionTypes.length) ? Potion.potionTypes[e.potionId] : null;
			boolean bad = p != null && com.hbm.potion.HbmPotion.getIsBadEffect(p);
			if(!bad) {
				if(posCount >= maxPositiveEffects) continue;
				posCount++;
			}

			int pid = e.potionId;
			// 非首条核心正面效果有约 18% 概率在同系中随机演化（如速度偶发偏成跳跃/急迫），增加每瓶的风味随机性
			if(!bad && rand != null && idx > 0 && !industrialTrash && rand.nextFloat() < 0.18F) {
				int mutated = mutateSiblingPotion(pid, rand);
				if(mutated >= 0 && !containsPotionId(out.effects, mutated)) {
					pid = mutated;
				}
			}

			boolean singleLvl = BrewData.isSingleLevelPotion(pid);
			int practicalMax = getPracticalMaxAmp(pid, isSPlus);
			int cap = Math.max(0, Math.min(maxPositiveAmp, practicalMax) - tierAmpPenalty);
			float durJitter = 1.0F;
			int amp;
			if(bad) {
				amp = singleLvl ? 0 : Math.min(2, e.amplifier);
			} else if(singleLvl) {
				amp = 0;
				if(rand != null) durJitter = 0.78F + rand.nextFloat() * 0.48F;
			} else {
				int baseAmp = Math.min(cap, Math.max(0, e.amplifier - tierAmpPenalty));
				if(rand != null) {
					float roll = rand.nextFloat();
					if(roll < tierUpChance && baseAmp < cap) {
						// 爆发型：偶然跃升 1 级，但时长略收紧（高阶短爆发）
						amp = baseAmp + 1;
						durJitter = 0.74F + rand.nextFloat() * 0.24F;
					} else if(roll > 0.78F && baseAmp > 0) {
						// 续航型：压低 1 级，换取更绵长的持续时间
						amp = baseAmp - 1;
						durJitter = 1.18F + rand.nextFloat() * 0.26F;
					} else {
						amp = baseAmp;
						durJitter = 0.78F + rand.nextFloat() * 0.46F;
					}
				} else {
					amp = baseAmp;
				}
			}
			float singleBonus = (!bad && singleLvl && e.amplifier > 0) ? (1.0F + Math.min(0.35F, e.amplifier * 0.12F)) : 1.0F;
			boolean instant = p != null && p.isInstant();
			int dur = instant ? 20
					: (bad ? e.durationTicks
							: Math.min(20 * 720, (int) Math.round(e.durationTicks * effectDurMult * gradeDurScale * singleBonus * durJitter)));
			out.effects.add(new BrewEffect(pid, instant ? 20 : Math.max(60, dur), amp));
		}
		if(out.score < 45.0F && cursedDebuffs.isEmpty()) {
			out.effects.add(new BrewEffect(Potion.confusion.id, 300, 0));
		} else if(oddCount > 0 && !happyAccident && !beyondBottle && !abyssalMiracle && !industrialTrash
				&& out.score < 60.0F && cursedDebuffs.isEmpty()) {
			// 硬塞工业杂料且未靠高工艺/奇遇压住杂味时，自然附带轻度肠胃抗议
			tags.add("异物挂喉");
			int mildDebuff = (oddCount >= 2 || (rand != null && rand.nextBoolean())) ? Potion.confusion.id : Potion.hunger.id;
			out.effects.add(new BrewEffect(mildDebuff, 20 * (10 + oddCount * 3), 0));
		}
		// 黑暗料理的诅咒副作用强制附在效果列表末尾（与叠加的强力正面 Buff 并存，高风险高趣味！）
		for(int i = 0; i < cursedDebuffs.size(); i++) {
			BrewEffect cd = cursedDebuffs.get(i);
			boolean exists = false;
			for(int j = 0; j < out.effects.size(); j++) {
				if(out.effects.get(j).potionId == cd.potionId) { exists = true; break; }
			}
			if(!exists) out.effects.add(cd);
		}

		// 优先置顶奇遇/翻车标签，最多保留 4 个精炼风味词条
		if(industrialTrash) {
			out.flavorTags.add("发酵翻车");
			out.flavorTags.add("工业垃圾");
		} else if(happyAccident) {
			out.flavorTags.add("无心插柳");
			out.flavorTags.add("意外珍酿");
		} else if(beyondBottle) {
			out.flavorTags.add("醉翁之意");
			out.flavorTags.add("不在酒中");
		}
		for(String t : tags) {
			if(out.flavorTags.size() >= 4) break;
			if(!out.flavorTags.contains(t)) out.flavorTags.add(t);
		}

		// 记录本瓶真实酿入的成分履历（按住 Shift 展示；若复酿了成品酒，则完整继承其历史成分）
		Set<String> historySet = new LinkedHashSet<String>();
		FluidType usedFluid = baseFluid != null ? baseFluid : Fluids.WATER;
		if(usedFluid != null && usedFluid != Fluids.NONE) {
			String fName = cleanDisplayName(BrewRegistry.getSafeFluidName(usedFluid));
			if(fName != null && fName.length() > 0) historySet.add(fName);
		}
		for(int i = 0; i < ingStacks.size(); i++) {
			ItemStack st = ingStacks.get(i);
			if(ItemIndustrialBottle.isFilled(st)) {
				BrewData child = BrewData.fromStack(st);
				if(child != null) {
					if(child.customName != null && child.customName.trim().length() > 0) {
						historySet.add("「" + cleanDisplayName(child.customName) + "」");
					} else if(child.autoName != null && child.autoName.trim().length() > 0) {
						if(cpw.mods.fml.common.FMLCommonHandler.instance().getEffectiveSide().isClient()) {
							String bn = cleanDisplayName(child.getDisplayName());
							if(bn != null && bn.length() > 0) historySet.add("「" + bn + "」");
						} else {
							historySet.add("「@auto:" + child.autoName.trim() + "」");
						}
					}
					for(int k = 0; k < child.brewedItems.size(); k++) {
						historySet.add(child.brewedItems.get(k));
					}
					continue;
				}
			}
			String iname = cleanDisplayName(BrewRegistry.getSafeItemName(st));
			if(iname != null && iname.length() > 0) historySet.add(iname);
		}
		if(catalyst != null && BrewRegistry.getVesselType(catalyst) != BrewRegistry.VESSEL_NONE) {
			String cname = cleanDisplayName(BrewRegistry.getSafeItemName(catalyst));
			if(cname != null && cname.length() > 0) historySet.add(cname);
		}
		int hc = 0;
		for(String h : historySet) {
			if(hc >= 16) break;
			out.brewedItems.add(h);
			hc++;
		}

		out.autoName = buildAutoName(usedFluid, fp, ingList, ingStacks, out, darkConcoction, abyssalMiracle, industrialTrash, happyAccident, beyondBottle, rand);
		// 突发工业垃圾事故会破坏传奇配方（再好的配方也可能翻车！），其余批次正常触发风味协同与传奇判定
		if(!industrialTrash) {
			BrewLegendary.applySynergiesAndLegends(usedFluid, ingredients, catalyst, out, rand, scorched,
					tierDurMult, tierAmpPenalty, legendFloor, hasOtherFluids);
		}
		// 隐藏彩蛋：水 + (2R)-N-甲基-1-苯基丙-2-胺 酿造时，有 45% 概率直接出「冰冰冰」
		if(usedFluid == Fluids.WATER && hasMethPill(ingStacks) && rand != null && rand.nextFloat() < 0.45F) {
			applyBingBingBingEasterEgg(out, rand);
		}
		// 最终按绝对大小净额抵消「清除辐射」与「残留辐射」，二者绝不并存
		out.normalizeRadiation();

		// 1) HBM 原生危害词条：复酿子瓶已继承项与炸药/爆破项 100% 保留并累加，其余首次原料按 75% 保留；
		// 2) 所有特殊掉落/湮灭/奇点/清除爆炸/迪伽马/耐摔合金、不稳定衰变倒计时、核燃料核心与起爆装置：100% 强制保留，且复酿或重复投入相同原料时叠加影响等级！
		if("9号套餐".equals(out.autoName)) {
			// 热原油仅作炸鸡油锅，成品为冰镇可乐，不附带热油灼烧
			ingHazards[2] = 0.0F;
			out.hazHot = 0.0F;
			out.igniteBurp = false;
		} else if("铀子厨特调".equals(out.autoName)) {
			// 锁定饮用增加精确 0.721 rad 辐射，避免铀坯料原生背包辐射叠加上去
			ingHazards[0] = 0.0F;
			out.hazRadiation = 0.0F;
			out.residualRad = 0.721F;
		} else if("快速衰变".equals(out.autoName)) {
			// 锁定饮用增加精确 200 rad 辐射，避免靶丸/重核废液的背包辐射与高温灼烧叠加上去
			ingHazards[0] = 0.0F;
			ingHazards[2] = 0.0F;
			out.hazRadiation = 0.0F;
			out.hazHot = 0.0F;
			out.igniteBurp = false;
			out.cleanseRad = 0.0F;
			out.residualRad = 200.0F;
		}
		applyPreservedHazards(out, ingHazards, inheritedHazards, rand);
		for(int bit = 0; bit < BrewData.DROP_FLAG_COUNT; bit++) {
			if(ingDropStacks[bit] > 0) {
				out.setDropStack(bit, ingDropStacks[bit]);
			}
		}
		if(ingDecayTicks > 0) {
			out.decayMaxTicks = ingDecayTicks;
			out.decayNuclear = ingDecayInfo[1] > 0;
		}
		if(ingNukeInfo[0] > 0) {
			out.nukeCoreYield = Math.min(BrewData.MAX_NUKE_YIELD, ingNukeInfo[0]);
		}
		if(ingNukeInfo[1] > 0) {
			out.nukeIgniter = true;
		}
		if(ingNukeInfo[2] != BrewData.NUKE_TYPE_STANDARD) {
			out.nukeType = ingNukeInfo[2];
		}
		return out;
	}

	private static boolean hasItemInStacks(List<ItemStack> stacks, Item target) {
		if(stacks == null || target == null) return false;
		for(int i = 0; i < stacks.size(); i++) {
			ItemStack st = stacks.get(i);
			if(st != null && st.getItem() == target) return true;
		}
		return false;
	}

	private static boolean hasMethPill(List<ItemStack> ingStacks) {
		if(ingStacks == null || com.makentmgreatagain.init.ModItems.meth_pill == null) return false;
		for(int i = 0; i < ingStacks.size(); i++) {
			ItemStack st = ingStacks.get(i);
			if(st != null && st.getItem() == com.makentmgreatagain.init.ModItems.meth_pill) return true;
		}
		return false;
	}

	/** 隐藏彩蛋「冰冰冰」：水 + (2R)-N-甲基-1-苯基丙-2-胺 概率直接产出。 */
	private static void applyBingBingBingEasterEgg(BrewData out, Random rand) {
		out.autoName = "冰冰冰";
		out.color = 0x42E8FF;
		out.cherenkovGlow = true;
		out.igniteBurp = false;
		out.abv = 9.9F;
		out.score = Math.round((96.0F + rand.nextFloat() * 3.1F) * 10.0F) / 10.0F;
		out.sealColor = 0x55F0FF;
		out.sweet = 12;
		out.sour = 18;
		out.bitter = 28;
		out.spicy = 6;
		out.residualRad = 0.0F;
		out.cleanseRad = Math.max(out.cleanseRad, 200.0F);
		out.extinguishFire = true;
		out.antiDizzy = true;
		out.cureDebuffs = true;
		out.specialTrait = BrewData.TRAIT_CRYO_NOVA;
		out.flavorTags.clear();
		out.flavorTags.add("99.1%纯度");
		out.flavorTags.add("透心凉");
		out.flavorTags.add("上头极速");
		out.effects.clear();
		if(com.hbm.potion.HbmPotion.radx != null) {
			out.effects.add(new BrewEffect(com.hbm.potion.HbmPotion.radx.id, 20 * 180, 0));
		}
		out.effects.add(new BrewEffect(Potion.digSpeed.id, 20 * 180, 1));
		out.effects.add(new BrewEffect(Potion.moveSpeed.id, 20 * 180, 1));
		out.effects.add(new BrewEffect(Potion.nightVision.id, 20 * 180, 0));
		out.effects.add(new BrewEffect(Potion.weakness.id, 20 * 120, 0));
	}

	/** 将基底流体自身的辐射、超高温、遇水反应、易燃易爆与致盲毒气特性同步映射进 HBM 危害数组。 */
	private static void collectFluidHazards(FluidType baseFluid, float[] totals) {
		if(baseFluid == null || baseFluid == Fluids.NONE || totals == null || totals.length < 8) return;
		String fName = baseFluid.getName() != null ? baseFluid.getName().toUpperCase(java.util.Locale.ROOT) : "";
		if(baseFluid.hasTrait(com.hbm.inventory.fluid.trait.FT_VentRadiation.class)) {
			com.hbm.inventory.fluid.trait.FT_VentRadiation vr = baseFluid.getTrait(com.hbm.inventory.fluid.trait.FT_VentRadiation.class);
			if(vr != null && vr.getRadPerMB() > 0.0F) {
				totals[0] += Math.max(1.0F, Math.min(250.0F, vr.getRadPerMB() * 100.0F));
			}
		} else if("BALEFIRE".equals(fName)) {
			totals[0] += 15.0F;
		} else if("PLASMA_BF".equals(fName)) {
			totals[0] += 40.0F;
		} else if("RADIOSOLVENT".equals(fName)) {
			totals[0] += 8.0F;
		}

		// 温度高于 60°C 的 HBM 流体喝下或溅到均会点着目标（超高温熔融流体进一步提升灼烧威力）
		if(baseFluid.temperature > 60) {
			float hotLvl = baseFluid.temperature >= 1500 ? 12.0F
					: (baseFluid.temperature >= 1000 ? 8.0F
					: (baseFluid.temperature >= 600 ? 5.0F
					: (baseFluid.temperature >= 300 ? 3.0F : 2.0F)));
			totals[2] = Math.min(150.0F, totals[2] + hotLvl);
		}
		// 军用毒气致盲（光气/芥子气/氯气）
		if("PHOSGENE".equals(fName) || "MUSTARDGAS".equals(fName) || "CHLORINE".equals(fName)) {
			totals[3] = Math.min(240.0F, totals[3] + 10.0F);
		}
		// 遇水反应流体（液钠/四氯化钛/NOWATER 反应液）
		if("SODIUM".equals(fName) || "SODIUM_HOT".equals(fName) || "TITANIUM_TETRACHLORIDE".equals(fName)
				|| (baseFluid.symbol == com.hbm.render.util.EnumSymbol.NOWATER && !"LAVA".equals(fName))) {
			totals[6] = Math.min(150.0F, totals[6] + 4.5F);
		}
		// 高爆/高活性氧化剂流体（硝化甘油/氢氧混合气/硝基甲烷/四氧化二氮），可与固态炸药叠加
		if("NITROGLYCERIN".equals(fName) || "OXYHYDROGEN".equals(fName)
				|| (com.makentmgreatagain.init.ModFluids.NITROMETHANE != null && baseFluid == com.makentmgreatagain.init.ModFluids.NITROMETHANE.type)
				|| (com.makentmgreatagain.init.ModFluids.N2O4 != null && baseFluid == com.makentmgreatagain.init.ModFluids.N2O4.type)
				|| (baseFluid.reactivity >= 3 && baseFluid.flammability >= 3)) {
			float expAdd = "NITROGLYCERIN".equals(fName) ? 10.0F : 6.0F;
			totals[7] = Math.min(200.0F, totals[7] + expAdd);
		}
	}

	private static int buildMaskFromStacks(int[] stacks) {
		int m = BrewData.DROP_NONE;
		if(stacks == null) return m;
		for(int i = 0; i < stacks.length && i < BrewData.DROP_FLAG_COUNT; i++) {
			if(stacks[i] > 0) m |= (1 << i);
		}
		return m;
	}

	private static void addDropBit(int[] stacks, int bitIndex, int amount) {
		if(bitIndex < 0 || bitIndex >= stacks.length || amount <= 0) return;
		stacks[bitIndex] = Math.min(BrewData.MAX_DROP_STACK, stacks[bitIndex] + amount);
	}

	private static final Object HBM_ITEM_MISS = new Object();
	private static final Map<String, Object> HBM_FIELD_CACHE = new HashMap<String, Object>();

	/** 按字段名反射安全读取 com.hbm.items.ModItems（兼容本体 5860 与 NTM: Space 5853，绝不抛 NoSuchFieldError）。 */
	private static Item hbmItem(String fieldName) {
		if(fieldName == null) return null;
		if(HBM_FIELD_CACHE.containsKey(fieldName)) {
			Object v = HBM_FIELD_CACHE.get(fieldName);
			return v instanceof Item ? (Item) v : null;
		}
		Item resolved = null;
		try {
			Class<?> cls = Class.forName("com.hbm.items.ModItems");
			java.lang.reflect.Field f = cls.getField(fieldName);
			Object val = f.get(null);
			if(val instanceof Item) resolved = (Item) val;
		} catch(Throwable ignored) {}
		HBM_FIELD_CACHE.put(fieldName, resolved != null ? resolved : HBM_ITEM_MISS);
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

	/** 按类简名判断对象类或其父类，避免硬引用在不同 HBM 分支间改名/移除的类导致 NoClassDefFoundError。 */
	private static boolean isClassOrSuperNamed(Object obj, String simpleName) {
		if(obj == null || simpleName == null) return false;
		Class<?> c = obj.getClass();
		while(c != null && c != Object.class) {
			if(simpleName.equals(c.getSimpleName())) return true;
			c = c.getSuperclass();
		}
		return false;
	}

	/** 组合注册名与未本地化名（小写），同时兼容 NTM 本体与 NTM: Space 的物品命名。 */
	private static String getItemKey(ItemStack st) {
		if(st == null || st.getItem() == null) return "";
		StringBuilder sb = new StringBuilder();
		try {
			String reg = Item.itemRegistry.getNameForObject(st.getItem());
			if(reg != null) sb.append(reg).append('|');
		} catch(Throwable ignored) {}
		try {
			String u = st.getUnlocalizedName();
			if(u != null) sb.append(u);
		} catch(Throwable ignored) {}
		return sb.toString().toLowerCase(java.util.Locale.ROOT);
	}

	/**
	 * 扫描基底流体与原料槽中的全部特殊掉落/饮用触发物并累加层数（100% 继承，复酿或投入多份同类物品可叠加升级）。
	 * 全程采用反射字段 + 类简名 + 注册名/流体容器多重识别，同时兼容 HBM 本体与 NTM: Space，绝不触发类缺失崩溃。
	 */
	private static int[] collectIngredientDropStacks(FluidType baseFluid, List<ItemStack> ingStacks) {
		int[] stacks = new int[BrewData.DROP_FLAG_COUNT];
		if(baseFluid != null && baseFluid != Fluids.NONE) {
			String bfName = baseFluid.getName() != null ? baseFluid.getName().toUpperCase(java.util.Locale.ROOT) : "";
			if("ASCHRAB".equals(bfName)) {
				addDropBit(stacks, 2, 1);
			} else if("AMAT".equals(bfName) || "STELLAR_FLUX".equals(bfName)
					|| (com.hbm.inventory.fluid.trait.FluidTrait.traitNameMap.get("amat") != null
							&& baseFluid.hasTrait(com.hbm.inventory.fluid.trait.FluidTrait.traitNameMap.get("amat")))) {
				addDropBit(stacks, 0, 1);
			}
		}
		if(ingStacks == null || ingStacks.isEmpty()) return stacks;
		for(int i = 0; i < ingStacks.size(); i++) {
			ItemStack st = ingStacks.get(i);
			if(st == null || st.getItem() == null) continue;
			if(ItemIndustrialBottle.isFilled(st)) {
				BrewData child = BrewData.fromStack(st);
				if(child != null) {
					for(int b = 0; b < BrewData.DROP_FLAG_COUNT; b++) {
						int lv = child.getDropLevel(b);
						if(lv > 0) addDropBit(stacks, b, lv);
					}
				}
				continue;
			}

			Item item = st.getItem();
			String key = getItemKey(st);
			boolean matched = false;

			if(isHbmItem(item, "cell_anti_schrabidium", "particle_aschrab", "grenade_aschrab", "grenade_schrabidium")
					|| key.contains("anti_schrab") || key.contains("aschrab") || key.contains("grenade_schrab")) {
				addDropBit(stacks, 2, 1);
				matched = true;
			} else if(isHbmItem(item, "pellet_antimatter") || key.contains("pellet_antimatter")) {
				addDropBit(stacks, 1, 1);
				matched = true;
			} else if(isHbmItem(item, "cell_antimatter", "particle_amat")
					|| key.contains("cell_antimatter") || key.contains("particle_amat")) {
				addDropBit(stacks, 0, 1);
				matched = true;
			} else if(isClassOrSuperNamed(item, "ItemDigamma") || isHbmItem(item, "particle_digamma")
					|| key.contains("particle_digamma")) {
				addDropBit(stacks, 3, 1);
				matched = true;
			} else if(isClassOrSuperNamed(item, "ItemSingularity")) {
				switch(st.getItemDamage()) {
				case 0: addDropBit(stacks, 4, 1); break;
				case 1: addDropBit(stacks, 5, 1); break;
				case 2: addDropBit(stacks, 6, 1); break;
				case 3: addDropBit(stacks, 7, 1); break;
				default: addDropBit(stacks, 5, 1); break;
				}
				matched = true;
			} else if(isHbmItem(item, "singularity_counter_resonant") || key.contains("singularity_counter_resonant")) {
				addDropBit(stacks, 4, 1);
				matched = true;
			} else if(isHbmItem(item, "singularity_spark", "singularity_super_heated")
					|| key.contains("singularity_spark") || key.contains("singularity_super_heated")) {
				addDropBit(stacks, 7, 1);
				matched = true;
			} else if(isHbmItem(item, "black_hole", "missile_bhole", "grenade_black_hole")
					|| key.contains("black_hole") || key.contains("missile_bhole")) {
				addDropBit(stacks, 6, 1);
				matched = true;
			} else if(isHbmItem(item, "singularity") || key.contains("item.singularity")) {
				addDropBit(stacks, 5, 1);
				matched = true;
			} else if(isHbmItem(item, "crystal_xen") || key.contains("crystal_xen")) {
				// 排除本附属自己的亚稳态/稳态 X 晶体
				if(!key.contains("makentmgreatagain")) {
					addDropBit(stacks, 8, 1);
					matched = true;
				}
			} else if(isHbmItem(item, "demon_core_open") || key.contains("demon_core_open")) {
				addDropBit(stacks, 9, 1);
				matched = true;
			} else if(isHbmItem(item, "detonator_de", "detonator_deadman")
					|| key.contains("detonator_de") || key.contains("detonator_deadman")) {
				addDropBit(stacks, 10, 1);
				matched = true;
			} else if(isClassOrSuperNamed(item, "WeaponizedCell") || isClassOrSuperNamed(item, "GunB92")
					|| isHbmItem(item, "gun_b92", "gun_b92_cell")) {
				addDropBit(stacks, 12, 1);
				matched = true;
			} else if(isHbmItem(item, "missile_emp", "missile_emp_strong", "grenade_pulse", "grenade_emp", "grenade_plasma")
					|| key.contains("missile_emp") || key.contains("grenade_emp") || key.contains("grenade_pulse") || key.contains("grenade_plasma")) {
				addDropBit(stacks, 13, 1);
				matched = true;
			} else if(isHbmItem(item, "missile_generic", "missile_strong", "missile_cluster", "missile_cluster_strong",
					"missile_buster", "missile_buster_strong", "missile_burst", "missile_rain", "missile_drill",
					"warhead_generic_small", "warhead_generic_medium", "warhead_generic_large",
					"warhead_cluster_small", "warhead_cluster_medium", "warhead_cluster_large",
					"warhead_buster_small", "warhead_buster_medium", "warhead_buster_large",
					"custom_tnt", "grenade_generic", "grenade_strong", "grenade_frag", "grenade_cluster",
					"grenade_shrapnel", "grenade_if_he", "grenade_if_generic", "grenade_smart", "grenade_mirv")
					|| key.contains("warhead_generic") || key.contains("warhead_cluster") || key.contains("warhead_buster")) {
				addDropBit(stacks, 10, 1);
				matched = true;
			} else if(isHbmItem(item, "chocolate_milk") || key.contains("chocolate_milk")) {
				addDropBit(stacks, 14, 1);
				matched = true;
			} else if(isClassOrSuperNamed(item, "ItemGlitch") || isHbmItem(item, "glitch")) {
				addDropBit(stacks, 15, 1);
				matched = true;
			} else if(com.makentmgreatagain.init.ModItems.cigarette_drx != null
					&& item == com.makentmgreatagain.init.ModItems.cigarette_drx) {
				addDropBit(stacks, 16, 1);
				matched = true;
			} else if(com.makentmgreatagain.init.ModItems.arsenic_trioxide != null
					&& item == com.makentmgreatagain.init.ModItems.arsenic_trioxide) {
				addDropBit(stacks, 18, 1);
				matched = true;
			} else if(isHbmItem(item, "apple_euphemium") || key.contains("apple_euphemium")) {
				addDropBit(stacks, 17, 1);
				matched = true;
			} else if(isHbmItem(item, "grenade_filling", "grenade_universal")) {
				String gf = resolveGrenadeFillingName(st);
				if("SCHRAB".equals(gf)) {
					addDropBit(stacks, 2, 1);
					matched = true;
				} else if("EMP".equals(gf) || "PLASMA".equals(gf)) {
					addDropBit(stacks, 13, 1);
					matched = true;
				} else if("HE".equals(gf) || "DEMO".equals(gf) || "CLUSTER".equals(gf) || "CLUSTER_HEAVY".equals(gf)) {
					addDropBit(stacks, 10, 1);
					matched = true;
				}
			} else if(item instanceof ItemHelicopterDrop || item instanceof ItemArmorHelicopter
					|| item instanceof ItemToolAbilityHelicopter) {
				addDropBit(stacks, 11, 1);
				matched = true;
			}

			// 流体容器兜底（如流体储罐/罐子装有反Sa326或反物质）
			if(!matched) {
				FluidType cf = BrewRegistry.extractContainedHbmFluid(st);
				if(cf != null && cf != Fluids.NONE) {
					String cfName = cf.getName() != null ? cf.getName().toUpperCase(java.util.Locale.ROOT) : "";
					if("ASCHRAB".equals(cfName)) {
						addDropBit(stacks, 2, 1);
					} else if("AMAT".equals(cfName) || "STELLAR_FLUX".equals(cfName)) {
						addDropBit(stacks, 0, 1);
					}
				}
			}
		}
		return stacks;
	}

	/** 反射安全读取 HBM 5860 模块化手雷装药枚举名；在 NTM: Space 等无此类版本上安全返回 null。 */
	private static String resolveGrenadeFillingName(ItemStack st) {
		if(st == null || st.getItem() == null) return null;
		try {
			Item item = st.getItem();
			if(isClassOrSuperNamed(item, "ItemGrenadeUniversal")) {
				java.lang.reflect.Method m = item.getClass().getMethod("getFilling", ItemStack.class);
				Object res = m.invoke(null, st);
				if(res instanceof Enum<?>) return ((Enum<?>) res).name();
			} else if(isClassOrSuperNamed(item, "ItemGrenadeFilling")) {
				Class<?> enumCls = Class.forName("com.hbm.items.weapon.grenade.ItemGrenadeFilling$EnumGrenadeFilling");
				Object[] vals = enumCls.getEnumConstants();
				int meta = st.getItemDamage();
				if(vals != null && meta >= 0 && meta < vals.length && vals[meta] instanceof Enum<?>) {
					return ((Enum<?>) vals[meta]).name();
				}
			}
		} catch(Throwable ignored) {}
		return null;
	}

	/**
	 * 扫描核燃料核心、核弹弹头/导弹与起爆/点火装置（100% 保留，支持分阶段复酿组装与多核心当量叠加）：
	 * 返回 [0]=累计核爆当量（参考次临界核爆发生器 25..175，叠加上限 350），[1]=是否有起爆装置(0/1)，[2]=核爆类型(NUKE_TYPE_*)。
	 */
	private static int[] collectNukeComponents(FluidType baseFluid, List<ItemStack> ingStacks) {
		int[] info = new int[3];
		if(baseFluid == Fluids.BALEFIRE) {
			info[0] = Math.min(BrewData.MAX_NUKE_YIELD, info[0] + 45);
			info[2] = upgradeNukeType(info[2], BrewData.NUKE_TYPE_BALEFIRE);
		}
		if(ingStacks == null || ingStacks.isEmpty()) return info;
		for(int i = 0; i < ingStacks.size(); i++) {
			ItemStack st = ingStacks.get(i);
			if(st == null || st.getItem() == null) continue;
			if(ItemIndustrialBottle.isFilled(st)) {
				BrewData child = BrewData.fromStack(st);
				if(child != null) {
					if(child.nukeCoreYield > 0) {
						info[0] = Math.min(BrewData.MAX_NUKE_YIELD, info[0] + child.nukeCoreYield);
					}
					if(child.nukeIgniter) info[1] = 1;
					info[2] = upgradeNukeType(info[2], child.nukeType);
				}
				continue;
			}

			int yield = getNukeCoreYield(st);
			if(yield > 0) {
				info[0] = Math.min(BrewData.MAX_NUKE_YIELD, info[0] + yield);
				info[2] = upgradeNukeType(info[2], detectNukeType(st));
			}
			if(isNukeIgniterItem(st) || isSelfArmedNukeWeapon(st)) {
				info[1] = 1;
			}
		}
		return info;
	}

	private static int upgradeNukeType(int cur, int cand) {
		// 优先级：SOLINIUM > FLEIJA > BALEFIRE > STANDARD
		if(cand == BrewData.NUKE_TYPE_SOLINIUM || cur == BrewData.NUKE_TYPE_SOLINIUM) return BrewData.NUKE_TYPE_SOLINIUM;
		if(cand == BrewData.NUKE_TYPE_FLEIJA || cur == BrewData.NUKE_TYPE_FLEIJA) return BrewData.NUKE_TYPE_FLEIJA;
		if(cand == BrewData.NUKE_TYPE_BALEFIRE || cur == BrewData.NUKE_TYPE_BALEFIRE) return BrewData.NUKE_TYPE_BALEFIRE;
		return BrewData.NUKE_TYPE_STANDARD;
	}

	/** 按次临界核爆发生器同款公式计算核燃料核心/弹头/核导弹当量（反射安全，同时兼容本体与 NTM: Space）。 */
	private static int getNukeCoreYield(ItemStack st) {
		if(st == null || st.getItem() == null) return 0;
		// 1) 附属次临界核爆发生器核装药核心：与 TileEntityNuclearExplosionGenerator 同款公式 15 + power * 2（25..175）
		NukeGeneratorData.CoreStat stat = NukeGeneratorData.getCore(st);
		if(stat != null) {
			if(NukeGeneratorData.isNonExplosive(st)) return 0;
			return Math.max(25, Math.min(175, 15 + stat.power * 2));
		}
		// 2) HBM 原版核弹弹芯 / 自定义核弹部件 / 野火蛋 / 核弹头 / 核导弹 / 核手雷
		Item item = st.getItem();
		if(isHbmItem(item, "gadget_core")) return 60;
		if(isHbmItem(item, "boy_bullet", "boy_target")) return 50;
		if(isHbmItem(item, "man_core")) return 80;
		if(isHbmItem(item, "mike_core")) return 130;
		if(isHbmItem(item, "tsar_core")) return 175;
		if(isHbmItem(item, "fleija_core")) return 110;
		if(isHbmItem(item, "solinium_core")) return 130;
		if(isHbmItem(item, "egg_balefire")) return 115;
		if(isHbmItem(item, "egg_balefire_shard", "cell_balefire")) return 45;
		if(isHbmItem(item, "custom_nuke")) return 90;
		if(isHbmItem(item, "custom_hydro")) return 140;
		if(isHbmItem(item, "custom_dirty")) return 70;
		if(isHbmItem(item, "custom_amat")) return 120;
		if(isHbmItem(item, "custom_schrab")) return 85;
		if(isHbmItem(item, "demon_core_closed", "demon_core_open")) return 45;
		if(isHbmItem(item, "warhead_nuclear")) return 80;
		if(isHbmItem(item, "warhead_mirv")) return 110;
		if(isHbmItem(item, "missile_micro", "grenade_nuclear", "grenade_nuke", "grenade_zomg")) return 35;
		if(isHbmItem(item, "missile_nuclear")) return 100;
		if(isHbmItem(item, "missile_nuclear_cluster")) return 85;
		if(isHbmItem(item, "missile_doomsday", "missile_doomsday_rusted")) return 165;
		if(isHbmItem(item, "missile_schrabidium")) return 90;
		if(isHbmItem(item, "grenade_solinium")) return 60;
		if(isHbmItem(item, "grenade_filling", "grenade_universal")) {
			String gf = resolveGrenadeFillingName(st);
			if("NUCLEAR".equals(gf) || "NUCLEAR_DEMO".equals(gf)) return 35;
		}
		return 0;
	}

	private static int detectNukeType(ItemStack st) {
		if(st == null || st.getItem() == null) return BrewData.NUKE_TYPE_STANDARD;
		Item item = st.getItem();
		if(isHbmItem(item, "solinium_core", "solinium_propellant", "solinium_igniter", "grenade_solinium")) {
			return BrewData.NUKE_TYPE_SOLINIUM;
		}
		if(isHbmItem(item, "fleija_core", "custom_schrab", "missile_schrabidium")) {
			return BrewData.NUKE_TYPE_FLEIJA;
		}
		Item baleCore = com.makentmgreatagain.init.ModNukeCores.get("balefire");
		if((baleCore != null && item == baleCore)
				|| isHbmItem(item, "egg_balefire", "egg_balefire_shard", "cell_balefire", "custom_amat")) {
			return BrewData.NUKE_TYPE_BALEFIRE;
		}
		String key = getItemKey(st);
		if(key.contains("balefire")) {
			return BrewData.NUKE_TYPE_BALEFIRE;
		}
		return BrewData.NUKE_TYPE_STANDARD;
	}

	/** 成品核导弹/装配好的核手雷自带引信，放入即视为已装配起爆装置。 */
	private static boolean isSelfArmedNukeWeapon(ItemStack st) {
		if(st == null || st.getItem() == null) return false;
		Item item = st.getItem();
		if(isHbmItem(item, "missile_micro", "missile_nuclear", "missile_nuclear_cluster",
				"missile_doomsday", "missile_doomsday_rusted", "missile_schrabidium",
				"grenade_nuclear", "grenade_nuke", "grenade_solinium", "grenade_zomg")) {
			return true;
		}
		if(isHbmItem(item, "grenade_universal")) {
			String gf = resolveGrenadeFillingName(st);
			return "NUCLEAR".equals(gf) || "NUCLEAR_DEMO".equals(gf);
		}
		return false;
	}

	/** 判定是否为任意可点火/引爆核弹的装置（HBM 起爆器、爆轰透镜、各类雷管、手雷引信、导火索、打火石、火焰弹、熔毁装置等）。 */
	private static boolean isNukeIgniterItem(ItemStack st) {
		if(st == null || st.getItem() == null) return false;
		Item item = st.getItem();
		if(item == Items.flint_and_steel || item == Items.fire_charge
				|| isHbmItem(item, "boy_igniter", "man_igniter", "fleija_igniter", "solinium_igniter",
						"fleija_propellant", "solinium_propellant", "igniter",
						"early_explosive_lenses", "explosive_lenses",
						"detonator", "detonator_multi", "detonator_laser", "detonator_deadman", "detonator_de",
						"grenade_fuze", "safety_fuse", "matchstick", "meltdown_tool", "nuke_starter_kit")) {
			return true;
		}
		String key = getItemKey(st);
		return key.contains("igniter") || key.contains("detonator") || key.contains("fuze");
	}

	/** 扫描原料槽中的不稳定衰变物（HBM ItemUnstable 核衰变 / 附属亚稳态 X 晶体 / 复酿子瓶）。返回 [0]=最小倒计时, [1]=是否核衰变(0/1)。 */
	private static int[] collectIngredientDecayInfo(List<ItemStack> ingStacks) {
		int[] info = new int[2];
		if(ingStacks == null || ingStacks.isEmpty()) return info;
		int minTicks = 0;
		for(int i = 0; i < ingStacks.size(); i++) {
			ItemStack st = ingStacks.get(i);
			if(st == null || st.getItem() == null) continue;
			int cand = 0;
			if(ItemIndustrialBottle.isFilled(st)) {
				BrewData child = BrewData.fromStack(st);
				if(child != null && child.decayMaxTicks > 0) {
					cand = child.decayMaxTicks;
					if(child.decayNuclear) info[1] = 1;
				}
			} else {
				Item item = st.getItem();
				if(item == com.makentmgreatagain.init.ModItems.crystal_xen_unstable) {
					cand = 400; // 20 秒急饮/限时雷倒计时
				} else if(isClassOrSuperNamed(item, "ItemUnstable") && st.getItemDamage() == 0) {
					cand = 600; // 30 秒原版 ItemUnstable 核衰变倒计时
					info[1] = 1;
				}
			}
			if(cand > 0 && (minTicks == 0 || cand < minTicks)) {
				minTicks = cand;
			}
		}
		info[0] = minTicks;
		return info;
	}

	/** 每种正面药效的实用上限，避免速度 IV/V 撞墙或抗性 IV 近乎无敌等无脑堆数值。 */
	private static int getPracticalMaxAmp(int potionId, boolean sPlus) {
		if(BrewData.isSingleLevelPotion(potionId)) return 0;
		if(potionId == Potion.moveSpeed.id || potionId == Potion.jump.id) {
			return sPlus ? 2 : 1; // 常规上限 II，S+ 极少数可到 III
		}
		if(potionId == Potion.resistance.id || potionId == Potion.regeneration.id || potionId == Potion.digSpeed.id) {
			return 2; // 最高 III
		}
		if(potionId == Potion.damageBoost.id || potionId == Potion.field_76444_x.id || potionId == Potion.field_76434_w.id) {
			return sPlus ? 3 : 2; // 常规最高 III，S+ 偶然出 IV
		}
		return 2;
	}

	/** 同系药效的轻度随机演化，让相同配方每次也能酿出微妙的风味差异。 */
	private static int mutateSiblingPotion(int potionId, Random rand) {
		if(potionId == Potion.moveSpeed.id) {
			return rand.nextBoolean() ? Potion.jump.id : Potion.digSpeed.id;
		}
		if(potionId == Potion.jump.id) {
			return rand.nextBoolean() ? Potion.moveSpeed.id : Potion.nightVision.id;
		}
		if(potionId == Potion.digSpeed.id) {
			return rand.nextBoolean() ? Potion.moveSpeed.id : Potion.nightVision.id;
		}
		if(potionId == Potion.damageBoost.id) {
			return rand.nextBoolean() ? Potion.resistance.id : Potion.field_76444_x.id;
		}
		if(potionId == Potion.resistance.id) {
			return rand.nextBoolean() ? Potion.field_76444_x.id : Potion.fireResistance.id;
		}
		if(potionId == Potion.regeneration.id) {
			return rand.nextBoolean() ? Potion.field_76434_w.id : Potion.field_76444_x.id;
		}
		return -1;
	}

	private static boolean containsPotionId(List<BrewEffect> list, int pid) {
		for(int i = 0; i < list.size(); i++) {
			if(list.get(i).potionId == pid) return true;
		}
		return false;
	}

	/**
	 * 汇总原料槽物品在 HBM {@link HazardSystem} 中的全部原生危害词条，以及各类炸药/燃烧剂与复酿子瓶的累加当量。
	 * 全部 8 项均支持多槽与多次复酿累加（含合理上限），使炸药/遇水/高温/闪光/毒尘等效果能随复酿持续放大伤害与范围。
	 * 数组下标：0=RAD, 1=DIGAMMA, 2=HOT, 3=BLINDING, 4=ASBESTOS, 5=COAL, 6=HYDRO, 7=EXPLOSIVE。
	 */
	private static float[] collectIngredientHazards(List<ItemStack> ingStacks, boolean[] inheritedOut) {
		float[] totals = new float[8];
		if(ingStacks == null || ingStacks.isEmpty()) return totals;

		for(int i = 0; i < ingStacks.size(); i++) {
			ItemStack st = ingStacks.get(i);
			if(st == null || st.getItem() == null) continue;

			// 复酿成品酒瓶：直接 100% 继承并累加子瓶已有危害当量（不再走 HazardSystem 重复读取）
			if(ItemIndustrialBottle.isFilled(st)) {
				BrewData child = BrewData.fromStack(st);
				if(child != null) {
					if(child.hazRadiation > 0.0F) { totals[0] += child.hazRadiation; if(inheritedOut != null) inheritedOut[0] = true; }
					if(child.hazDigamma > 0.0F)   { totals[1] += child.hazDigamma;   if(inheritedOut != null) inheritedOut[1] = true; }
					if(child.hazHot > 0.0F)       { totals[2] = Math.min(150.0F, totals[2] + child.hazHot);       if(inheritedOut != null) inheritedOut[2] = true; }
					if(child.hazBlinding > 0.0F)  { totals[3] = Math.min(240.0F, totals[3] + child.hazBlinding);  if(inheritedOut != null) inheritedOut[3] = true; }
					if(child.hazAsbestos > 0.0F)  { totals[4] += child.hazAsbestos;  if(inheritedOut != null) inheritedOut[4] = true; }
					if(child.hazCoal > 0.0F)      { totals[5] += child.hazCoal;      if(inheritedOut != null) inheritedOut[5] = true; }
					if(child.hazHydro > 0.0F)     { totals[6] = Math.min(150.0F, totals[6] + child.hazHydro);     if(inheritedOut != null) inheritedOut[6] = true; }
					if(child.hazExplosive > 0.0F) { totals[7] = Math.min(200.0F, totals[7] + child.hazExplosive); if(inheritedOut != null) inheritedOut[7] = true; }
				}
				continue;
			}

			// ItemDigamma（如迪伽马粒子）不走 HazardSystem，在 onUpdate 每 tick 施加 1/60 DRX（即 333.3 mDRX/s）
			if(isClassOrSuperNamed(st.getItem(), "ItemDigamma") || isHbmItem(st.getItem(), "particle_digamma")) {
				totals[1] += (1.0F / 3.0F);
			}

			float itemHot = 0.0F;
			float itemExp = 0.0F;
			List<HazardEntry> entries = HazardSystem.getHazardsFromStack(st);
			if(entries != null && !entries.isEmpty()) {
				List<HazardTypeBase> seenTypes = new ArrayList<HazardTypeBase>(entries.size());
				for(int j = 0; j < entries.size(); j++) {
					HazardEntry entry = entries.get(j);
					if(entry == null) continue;
					HazardTypeBase type = entry.getType();
					if(type == null || seenTypes.contains(type)) continue;
					seenTypes.add(type);

					float lvl = HazardSystem.getHazardLevelFromStack(st, type);
					if(lvl <= 0.0F) continue;

					if(type instanceof HazardTypeRadiation) {
						totals[0] += lvl;
					} else if(type instanceof HazardTypeDigamma) {
						totals[1] += lvl;
					} else if(type instanceof HazardTypeHot) {
						itemHot = Math.max(itemHot, lvl);
					} else if(type instanceof HazardTypeBlinding) {
						totals[3] = Math.min(240.0F, totals[3] + lvl);
					} else if(type instanceof HazardTypeAsbestos) {
						totals[4] += lvl;
					} else if(type instanceof HazardTypeCoal) {
						totals[5] += lvl;
					} else if(type instanceof HazardTypeHydroactive) {
						totals[6] = Math.min(150.0F, totals[6] + lvl * 2.0F);
					} else if(type instanceof HazardTypeExplosive) {
						itemExp = Math.max(itemExp, lvl * 2.5F);
					}
				}
			}

			// 各类常规/军用炸药与燃烧剂（未挂 HazardTypeExplosive 的火药/TNT/C4/塞姆汀/炸药棒/铝热剂/白磷/手雷装药也纳入累加）
			float directExp = getDirectExplosivePower(st);
			float directHot = getDirectIncendiaryPower(st);
			if(directExp > itemExp) itemExp = directExp;
			if(directHot > itemHot) itemHot = directHot;
			if(itemHot > 0.0F) totals[2] = Math.min(150.0F, totals[2] + itemHot);
			if(itemExp > 0.0F) totals[7] = Math.min(200.0F, totals[7] + itemExp);
		}
		return totals;
	}

	/** 常见炸药/高爆装药/爆炸弹头的单件爆破当量（反射+名称兜底，同时兼容本体与 NTM: Space）。 */
	private static float getDirectExplosivePower(ItemStack st) {
		if(st == null || st.getItem() == null) return 0.0F;
		Item item = st.getItem();
		if(item == Items.gunpowder) return 2.5F;
		if(item == Items.fire_charge || isHbmItem(item, "powder_fire", "ballistite")) return 3.0F;
		if(isHbmItem(item, "cordite", "powder_thermite", "ingot_phosphorus", "crystal_phosphorus")) return 4.0F;
		if(isHbmItem(item, "ball_dynamite", "stick_dynamite", "stick_dynamite_fishing", "grenade_generic", "grenade_frag")) return 6.0F;
		if(item == Item.getItemFromBlock(net.minecraft.init.Blocks.tnt)
				|| isHbmItem(item, "ball_tnt", "stick_tnt", "grenade_strong", "grenade_if_generic")) return 8.0F;
		if(isHbmItem(item, "powder_semtex_mix", "ingot_semtex", "stick_semtex", "grenade_if_he", "grenade_cluster")) return 12.0F;
		if(isHbmItem(item, "early_explosive_lenses", "explosive_lenses")) return 15.0F;
		if(isHbmItem(item, "ingot_c4", "stick_c4", "pc4")) return 16.0F;
		if(isHbmItem(item, "custom_tnt")) return 24.0F;
		if(isHbmItem(item, "warhead_incendiary_small", "warhead_incendiary_medium", "warhead_incendiary_large",
				"missile_incendiary", "missile_incendiary_strong", "missile_inferno")) {
			return 8.0F;
		}
		if(isHbmItem(item, "grenade_filling", "grenade_universal")) {
			String gf = resolveGrenadeFillingName(st);
			if("POWDER".equals(gf) || "INC".equals(gf) || "WP".equals(gf)) return 5.0F;
			if("HE".equals(gf) || "DEMO".equals(gf)) return 10.0F;
			if("CLUSTER".equals(gf) || "CLUSTER_HEAVY".equals(gf)) return 14.0F;
		}
		String key = getItemKey(st);
		if(key.contains("semtex") || key.contains("_c4")) return 10.0F;
		if(key.contains("tnt") || key.contains("dynamite")) return 7.0F;
		if(key.contains("cordite") || key.contains("ballistite") || key.contains("explosive")) return 5.0F;
		return 0.0F;
	}

	/** 燃烧剂/白磷/铝热剂/燃烧弹头的单件燃烧热力当量（反射安全，支持复酿累加放大火场范围与灼烧伤害）。 */
	private static float getDirectIncendiaryPower(ItemStack st) {
		if(st == null || st.getItem() == null) return 0.0F;
		Item item = st.getItem();
		if(item == Items.fire_charge || isHbmItem(item, "powder_fire")) return 4.0F;
		if(isHbmItem(item, "powder_thermite", "ingot_phosphorus", "crystal_phosphorus", "grenade_fire", "grenade_if_fire")) return 8.0F;
		if(isHbmItem(item, "warhead_incendiary_small", "warhead_incendiary_medium", "warhead_incendiary_large",
				"missile_incendiary", "missile_incendiary_strong", "missile_inferno")) {
			return 12.0F;
		}
		if(isHbmItem(item, "grenade_filling", "grenade_universal")) {
			String gf = resolveGrenadeFillingName(st);
			if("INC".equals(gf) || "WP".equals(gf)) return 9.0F;
		}
		return 0.0F;
	}

	/** 全部 8 项 HBM 原生危害词条（含辐射、迪伽马、高温、致盲、石棉、煤尘、遇水、炸药）均 100% 保留并支持反复复酿累加。 */
	private static void applyPreservedHazards(BrewData out, float[] ingHazards, boolean[] inherited, Random rand) {
		if(out == null || ingHazards == null) return;
		if(ingHazards[0] > 0.0F) {
			out.hazRadiation = ingHazards[0];
			if(out.hazRadiation >= 5.0F) out.cherenkovGlow = true;
		}
		if(ingHazards[1] > 0.0F) {
			out.hazDigamma = ingHazards[1];
		}
		if(ingHazards[2] > 0.0F) {
			out.hazHot = ingHazards[2];
			out.igniteBurp = true;
		}
		if(ingHazards[3] > 0.0F) {
			out.hazBlinding = ingHazards[3];
		}
		if(ingHazards[4] > 0.0F) {
			out.hazAsbestos = ingHazards[4];
		}
		if(ingHazards[5] > 0.0F) {
			out.hazCoal = ingHazards[5];
		}
		if(ingHazards[6] > 0.0F) {
			out.hazHydro = ingHazards[6];
		}
		if(ingHazards[7] > 0.0F) {
			out.hazExplosive = ingHazards[7];
			if(out.abv >= 55.0F && out.flavorTags.size() < 4 && !out.flavorTags.contains("火药试度")) {
				out.flavorTags.add("火药试度");
			}
		}
	}

	/** 为多次混酿的黑暗料理抽取 1~2 条滑稽/刺激副作用。 */
	private static void addRandomDarkDebuffs(List<BrewEffect> out, int count, boolean abyssal, Random rand) {
		int[] pool = abyssal
				? new int[] { Potion.confusion.id, Potion.hunger.id, Potion.poison.id, Potion.blindness.id, Potion.moveSlowdown.id, Potion.weakness.id, Potion.wither.id }
				: new int[] { Potion.confusion.id, Potion.hunger.id, Potion.poison.id, Potion.blindness.id, Potion.moveSlowdown.id, Potion.weakness.id };
		List<Integer> list = new ArrayList<Integer>(pool.length);
		for(int i = 0; i < pool.length; i++) list.add(Integer.valueOf(pool[i]));
		Collections.shuffle(list, rand);
		for(int i = 0; i < count && i < list.size(); i++) {
			int pid = list.get(i).intValue();
			int dur;
			int amp = 0;
			if(pid == Potion.wither.id) {
				dur = 20 * (6 + rand.nextInt(5));
			} else if(pid == Potion.blindness.id) {
				dur = 20 * (7 + rand.nextInt(8));
			} else if(pid == Potion.poison.id) {
				dur = 20 * (10 + rand.nextInt(10));
				amp = abyssal ? 1 : 0;
			} else if(pid == Potion.hunger.id) {
				dur = 20 * (18 + rand.nextInt(18));
				amp = abyssal ? 1 : 0;
			} else {
				dur = 20 * (14 + rand.nextInt(16));
			}
			out.add(new BrewEffect(pid, dur, amp));
		}
	}

	private static String safeStackName(ItemStack st) {
		if(st == null || st.getItem() == null) return "";
		try {
			return st.getDisplayName();
		} catch(Throwable ignored) {
			return st.getUnlocalizedName();
		}
	}

	private static String cleanDisplayName(String s) {
		if(s == null) return "";
		return s.replaceAll("§.", "").trim();
	}

	private static void mergeEffect(Map<Integer, BrewEffect> map, int potionId, int dur, int amp) {
		if(potionId < 0) return;
		boolean singleLvl = BrewData.isSingleLevelPotion(potionId);
		int cleanAmp = singleLvl ? 0 : Math.min(2, Math.max(0, amp));
		BrewEffect prev = map.get(Integer.valueOf(potionId));
		if(prev == null) {
			map.put(Integer.valueOf(potionId), new BrewEffect(potionId, dur, cleanAmp));
		} else {
			// 同药效重复命中不再无脑叠等级，改为边际递减延长时长、等级取较大值
			int newDur = Math.min(20 * 600, Math.max(prev.durationTicks, dur) + Math.min(prev.durationTicks, dur) / 3);
			int newAmp = singleLvl ? 0 : Math.max(prev.amplifier, cleanAmp);
			map.put(Integer.valueOf(potionId), new BrewEffect(potionId, newDur, newAmp));
		}
	}

	private static String buildAutoName(FluidType usedFluid, FluidProfile fp, List<IngredientProfile> ings,
			List<ItemStack> ingStacks, BrewData out,
			boolean darkConcoction, boolean abyssalMiracle, boolean industrialTrash,
			boolean happyAccident, boolean beyondBottle, Random rand) {
		// 仅采纳非酒瓶的真实原料作为命名词根；若配料槽里放了旧酒瓶，绝不截取旧酒名
		List<IngredientProfile> componentIngs = new ArrayList<IngredientProfile>(ings.size());
		for(int i = 0; i < ings.size(); i++) {
			if(ingStacks != null && i < ingStacks.size() && ItemIndustrialBottle.isFilled(ingStacks.get(i))) {
				continue;
			}
			IngredientProfile ip = ings.get(i);
			if(ip != null && ip.namePart != null && ip.namePart.length() > 0) {
				componentIngs.add(ip);
			}
		}

		if(industrialTrash) {
			String[] trashNames = new String[] { "工业废渣液", "污染发酵废液", "焦釜工业垃圾", "发酵事故废液" };
			return trashNames[rand != null ? rand.nextInt(trashNames.length) : 0];
		}
		if(abyssalMiracle) {
			return "奇迹复馏陈酿";
		}
		if(beyondBottle) {
			String core = pickPrimaryComponentName(usedFluid, fp, componentIngs, out);
			return "|" + core + "|·|醒神清露";
		}
		if(darkConcoction && out.blendDepth >= 3) {
			String[] heavyNames = new String[] { "生化废液混合物", "高危发酵残渣", "失控釜底焦浆", "不明工业废酒" };
			return heavyNames[rand != null ? rand.nextInt(heavyNames.length) : 0];
		}
		if(darkConcoction && (out.blendDepth >= 2 || out.score < 58.0F)) {
			String[] darkNames = new String[] { "劣质勾兑原液", "变质工业杂酒", "混浊酒糟原浆", "废料复馏杂液" };
			return darkNames[rand != null ? rand.nextInt(darkNames.length) : 0];
		}
		if(out.score < 35.0F) {
			return "|" + fp.namePrefix + "|变质废液";
		}

		// 核心名：优先从真实原料成分中提取简洁双核（如「麦芽苹果」或「达洛夫 · HEU-235」），忽略旧酒瓶名
		String core1 = pickPrimaryComponentName(usedFluid, fp, componentIngs, out);
		int core1Len = BrewRegistry.estimateTokenVisualLength(core1);
		String core2 = null;
		boolean dotJoin = false;
		if(componentIngs.size() >= 2) {
			String cand = componentIngs.get(1).namePart;
			if(cand != null && !cand.equals(core1)) {
				boolean candAscii = isAsciiCode(cand) || BrewRegistry.isFuelRodToken(cand);
				int candLen = BrewRegistry.estimateTokenVisualLength(cand);
				if(core1Len <= 2 && candLen <= 2) {
					core2 = cand;
				} else if(core1Len <= 3 && candAscii && candLen <= 8) {
					core2 = cand;
					dotJoin = true;
				}
			}
		}
		String tailCore = (core2 != null) ? core2 : core1;

		StringBuilder sb = new StringBuilder();
		if(out.agingMode == BrewData.AGING_OVERDOSE) sb.append("|半衰期");
		else if(out.agingMode == BrewData.AGING_GAMMA && out.agingYears >= 50) sb.append("|伽马");
		else if(out.cherenkovGlow && core1Len <= 3 && !dotJoin) sb.append("|蓝光");

		sb.append('|').append(core1);
		if(core2 != null) {
			if(dotJoin) sb.append("|·");
			sb.append('|').append(core2);
		}

		// 后缀智能去重（中英双语）：避免「死神王水生命之水」「月光私酒烈酒」「Cherry Wine Vintage」等重复字眼
		String tailLow = tailCore.toLowerCase(java.util.Locale.ROOT);
		boolean endsWithWater = tailCore.endsWith("水") || tailCore.endsWith("液") || tailCore.endsWith("汁")
				|| tailLow.endsWith("water") || tailLow.endsWith("juice") || tailLow.endsWith("liquid") || tailLow.endsWith("solution");
		boolean endsWithAlcohol = tailCore.endsWith("酒") || tailCore.endsWith("酿") || tailCore.endsWith("伏特加")
				|| tailCore.endsWith("威士忌") || tailCore.endsWith("香槟")
				|| tailLow.endsWith("wine") || tailLow.endsWith("beer") || tailLow.endsWith("ale")
				|| tailLow.endsWith("vodka") || tailLow.endsWith("whiskey") || tailLow.endsWith("whisky")
				|| tailLow.endsWith("rum") || tailLow.endsWith("cider") || tailLow.endsWith("mead")
				|| tailLow.endsWith("sake") || tailLow.endsWith("brandy") || tailLow.endsWith("champagne")
				|| tailLow.endsWith("spirits") || tailLow.endsWith("liquor") || tailLow.endsWith("brew");
		switch(out.routeId) {
		case BrewData.ROUTE_DISTILL:
			if(endsWithAlcohol) sb.append("|原浆");
			else if(endsWithWater) sb.append("|烈酿");
			else if(out.hazExplosive > 0.0F && out.abv >= 55.0F) sb.append("|试度烈酒");
			else sb.append(out.abv >= 75.0F ? "|生命之水" : "|烈酒");
			break;
		case BrewData.ROUTE_PHARMA:
			sb.append(endsWithAlcohol ? "|药酿" : "|药酒");
			break;
		case BrewData.ROUTE_NUCLEAR:
			sb.append(out.specialTrait == BrewData.TRAIT_ARC_DISCHARGE ? "|电解酒" : "|核调");
			break;
		default:
			if(!endsWithAlcohol) {
				sb.append(out.abv >= 20.0F ? "|精酿" : "|佳酿");
			}
			break;
		}
		if(happyAccident) {
			sb.append("|·|意外珍酿");
		}
		return sb.toString();
	}

	/**
	 * 选取主成分名：优先取当前配料槽中的非酒瓶原料；若配料槽里全都是成品酒瓶，则仅从非水基底流体或历史实际成分（排除「旧酒名」）中选取。
	 */
	private static String pickPrimaryComponentName(FluidType usedFluid, FluidProfile fp,
			List<IngredientProfile> componentIngs, BrewData out) {
		if(componentIngs != null && !componentIngs.isEmpty()) {
			return componentIngs.get(0).namePart;
		}
		// 若全是复酿酒瓶且基底为特色流体（非普通清水），直接使用基底流体名
		if(usedFluid != null && usedFluid != Fluids.WATER && usedFluid != Fluids.NONE) {
			return fp.namePrefix;
		}
		// 若基底是普通清水且配料全是旧酒，则从继承的历史成分里跳过「旧酒名」与水，抽取真实原料成分
		if(out != null && out.brewedItems != null) {
			for(int i = 0; i < out.brewedItems.size(); i++) {
				String entry = out.brewedItems.get(i);
				if(entry == null || entry.length() == 0) continue;
				if(entry.startsWith("「") && entry.endsWith("」")) continue;
				if("水".equals(entry) || "Water".equalsIgnoreCase(entry) || "hbmfluid.water".equalsIgnoreCase(entry)) continue;
				if(entry.startsWith("[[bi:") && entry.endsWith("]]")) {
					return "[[bs:" + entry.substring(5, entry.length() - 2) + "~]]";
				}
				if(entry.startsWith("[[bs:") || entry.startsWith("[[bf:")) {
					return entry;
				}
				String candidate = BrewRegistry.smartShortName(entry, "");
				if(candidate.length() > 0) return candidate;
			}
		}
		return fp.namePrefix;
	}

	private static boolean isAsciiCode(String s) {
		if(s == null || s.length() < 2) return false;
		for(int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if(!((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '_')) {
				return false;
			}
		}
		return true;
	}

	private static int clampInt(int v, int min, int max) {
		return v < min ? min : (v > max ? max : v);
	}
}
