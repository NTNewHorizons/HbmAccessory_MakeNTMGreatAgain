package com.makentmgreatagain.recipes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.hbm.inventory.FluidStack;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.ItemEnums.EnumCokeType;
import com.hbm.items.ItemEnums.EnumTarType;
import com.hbm.items.ModItems;
import com.makentmgreatagain.blocks.distill.DistillTowerStats;
import com.makentmgreatagain.compat.HBMVersionCompat;
import com.makentmgreatagain.init.HBMCompat;
import com.makentmgreatagain.init.ModFluids;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

/**
 * 模块化精馏塔化工流程 (CD 模式) 配方表。
 *
 * <p>定位在橡胶与催化裂化之后的中期化工，随塔高、铜网填料、铅炭滤芯与真空泵的扩建一路服务至后期；
 * 与「大化工」(高温反应合成) 和「混合催化塔」(后期铂/CMB 加氢转化) 形成上下游互补，专注多路物理精馏、
 * 原位铜脱硫、常压/真空双切以及铅炭除杂精馏。</p>
 */
public final class DistillTowerRecipes {

	public static final class ChemicalRecipe {
		public final String id;
		public final String titleKey;
		public final FluidStack inputFluid;
		/** 可选固体助剂输入 (可为 null) */
		public final ItemStack inputSolid;
		public final boolean vacuumRequired;
		public final float minStages;
		public final float minCopper;
		public final float minLead;
		public final int priority;
		public final FluidStack[] outputFluids;
		public final ItemStack[] outputSolids;
		/** 基础周期 (ticks，reboilerPower = 1.0 时) */
		public final int baseDuration;
		/** 基础耗电 (HE/t) */
		public final long powerPerTick;
		/** 目标工况温度 (°C，驱动塔温圆表显示) */
		public final float targetTempC;

		public ChemicalRecipe(String id, String titleKey,
				FluidStack inputFluid, ItemStack inputSolid,
				boolean vacuumRequired, float minStages, float minCopper, float minLead,
				int priority, int baseDuration, long powerPerTick, float targetTempC,
				FluidStack[] outputFluids, ItemStack[] outputSolids) {
			this.id = id;
			this.titleKey = titleKey;
			this.inputFluid = inputFluid;
			this.inputSolid = inputSolid;
			this.vacuumRequired = vacuumRequired;
			this.minStages = minStages;
			this.minCopper = minCopper;
			this.minLead = minLead;
			this.priority = priority;
			this.baseDuration = Math.max(10, baseDuration);
			this.powerPerTick = Math.max(0L, powerPerTick);
			this.targetTempC = targetTempC;
			this.outputFluids = cleanFluids(outputFluids);
			this.outputSolids = cleanSolids(outputSolids);
		}

		public boolean matchesSolid(ItemStack slotStack) {
			if(inputSolid == null) return true;
			if(slotStack == null || slotStack.getItem() == null) return false;
			if(slotStack.getItem() != inputSolid.getItem()) return false;
			if(slotStack.getItemDamage() != inputSolid.getItemDamage()) return false;
			return slotStack.stackSize >= inputSolid.stackSize;
		}

		public boolean meetsStructure(DistillTowerStats s) {
			if(s == null) return false;
			return s.effectiveStages + 1e-4F >= minStages
					&& s.copperEfficiency + 1e-4F >= minCopper
					&& s.radScrubPower + 1e-4F >= minLead;
		}
	}

	private static final List<ChemicalRecipe> RECIPES = new ArrayList<ChemicalRecipe>();
	private static final List<ChemicalRecipe> WD_RECIPES = new ArrayList<ChemicalRecipe>();
	private static boolean initialized = false;

	private DistillTowerRecipes() {}

	public static List<ChemicalRecipe> getAll() {
		ensureInit();
		return Collections.unmodifiableList(RECIPES);
	}

	public static List<ChemicalRecipe> getAllBrew() {
		ensureInit();
		return Collections.unmodifiableList(WD_RECIPES);
	}

	public static void invalidate() {
		initialized = false;
	}

	public static synchronized void ensureInit() {
		if(initialized) return;
		initialized = true;
		RECIPES.clear();
		WD_RECIPES.clear();

		// ==================== 一、石油一步精炼组（严格质量守恒，输出流体总和 <= 进料） ====================

		// 1. 重油常压多路精馏 (常压 + 塔板 >=6 + 铜网 >=2.0，700°C；总输出 1000 mB)
		add(new ChemicalRecipe("cd.heavyoil.std", "mnga.distill.recipe.heavyoil_std",
				f(Fluids.HEAVYOIL, 1000), null,
				false, 6.0F, 2.0F, 0.0F, 40, 80, 0L, 700.0F,
				fl(f(Fluids.LPG, 100), f(Fluids.DIESEL, 300), f(Fluids.LUBRICANT, 100),
						f(Fluids.HEATINGOIL, 400), f(Fluids.GAS_COKER, 100)),
				sl(new ItemStack(ModItems.sulfur, 1), coke(EnumCokeType.PETROLEUM, 1))));

		// 2. 减压重油真空脱硫精馏 (真空 + 塔板 >=10 + 铜网 >=6.0，500°C；总输出 1000 mB)
		add(new ChemicalRecipe("cd.heavyoil_vac.ds", "mnga.distill.recipe.heavyoil_vac_ds",
				f(Fluids.HEAVYOIL_VACUUM, 1000), null,
				true, 10.0F, 6.0F, 0.0F, 80, 90, 0L, 500.0F,
				fl(f(Fluids.NAPHTHA_DS, 400), f(Fluids.HEATINGOIL, 200), f(Fluids.AROMATICS, 200), f(Fluids.DIESEL, 200)),
				sl(new ItemStack(ModItems.sulfur, 2))));

		// 3. 重质燃油真空裂解精馏 (真空 + 塔板 >=3 + 铜网 >=2.0，800°C；总输出 1000 mB)
		add(new ChemicalRecipe("cd.heatingoil_vac.std", "mnga.distill.recipe.heatingoil_vac_std",
				f(Fluids.HEATINGOIL_VACUUM, 1000), null,
				true, 3.0F, 2.0F, 0.0F, 60, 80, 0L, 800.0F,
				fl(f(Fluids.HEAVYOIL_VACUUM, 400), f(Fluids.NAPHTHA_DS, 400), f(Fluids.AROMATICS, 200)),
				sl(coke(EnumCokeType.PETROLEUM, 3))));

		// 4. 润滑油真空回收精馏 (真空 + 塔板 >=3 + 铜网 >=6.0，1000°C；总输出 1000 mB)
		FluidType methanol = addonFluid(ModFluids.METHANOL);
		if(methanol != Fluids.NONE) {
			add(new ChemicalRecipe("cd.lubricant.vac", "mnga.distill.recipe.lubricant_vac",
					f(Fluids.LUBRICANT, 1000), null,
					true, 3.0F, 6.0F, 0.0F, 70, 90, 0L, 1000.0F,
					fl(f(Fluids.OIL, 800), f(methanol, 100), f(Fluids.SOLVENT, 100)),
					sl(tar(EnumTarType.PARAFFIN, 4))));
		}

		// 5. 沥青常压热裂解 (常压 + 塔板 >=6，600°C；总输出 700 mB + 16 沥青方块)
		add(new ChemicalRecipe("cd.bitumen.std", "mnga.distill.recipe.bitumen_std",
				f(Fluids.BITUMEN, 1000), null,
				false, 6.0F, 0.0F, 0.0F, 50, 80, 0L, 600.0F,
				fl(f(Fluids.HEATINGOIL_VACUUM, 600), f(Fluids.COALOIL, 100)),
				sl(new ItemStack(com.hbm.blocks.ModBlocks.asphalt, 16))));

		// 6. 焦化气常压铅炭精馏 (常压 + 塔板 >=6 + 铅炭 >=2.0，600°C；总输出 1000 mB)
		add(new ChemicalRecipe("cd.gas_coker.std", "mnga.distill.recipe.gas_coker_std",
				f(Fluids.GAS_COKER, 1000), null,
				false, 6.0F, 0.0F, 2.0F, 60, 75, 0L, 600.0F,
				fl(f(Fluids.GAS, 400), f(Fluids.HYDROGEN, 300), f(Fluids.PETROLEUM, 200), f(Fluids.UNSATURATEDS, 100)),
				sl()));

		// 3a. 裂化油常压精馏 (塔板 >=5，免油炉直切；总输出 1000 mB)
		add(new ChemicalRecipe("cd.crackoil.std", "mnga.distill.recipe.crackoil_std",
				f(Fluids.CRACKOIL, 1000), null,
				false, 5.0F, 0.0F, 0.0F, 40, 70, 0L, 460.0F,
				fl(f(Fluids.NAPHTHA_CRACK, 370), f(Fluids.LIGHTOIL_CRACK, 300), f(Fluids.AROMATICS, 180), f(Fluids.UNSATURATEDS, 150)),
				sl(tar(EnumTarType.CRACK, 1))));

		// 3b. 裂化油深塔铜脱硫 (塔板 >=9 + 铜网 >=5.0；总输出 1000 mB)
		add(new ChemicalRecipe("cd.crackoil.copper_ds", "mnga.distill.recipe.crackoil_copper_ds",
				f(Fluids.CRACKOIL, 1000), null,
				false, 9.0F, 5.0F, 0.0F, 80, 90, 0L, 680.0F,
				fl(f(Fluids.NAPHTHA_DS, 340), f(Fluids.LIGHTOIL_DS, 330), f(Fluids.AROMATICS, 180), f(Fluids.UNSATURATEDS, 150)),
				sl(tar(EnumTarType.PARAFFIN, 1), new ItemStack(ModItems.sulfur, 2))));

		// 4. 脱硫裂化油常压深切 (塔板 >=8，高端燃料与芳烃单体直出；总输出 1000 mB)
		add(new ChemicalRecipe("cd.crackoilds.deep", "mnga.distill.recipe.crackoilds_deep",
				f(Fluids.CRACKOIL_DS, 1000), null,
				false, 8.0F, 0.0F, 0.0F, 60, 80, 0L, 660.0F,
				fl(f(Fluids.DIESEL_REFORM, 310), f(Fluids.KEROSENE_REFORM, 160), f(Fluids.XYLENE, 210),
						f(Fluids.AROMATICS, 170), f(Fluids.UNSATURATEDS, 150)),
				sl(tar(EnumTarType.PARAFFIN, 1))));

		// ==================== 二、煤化 / 焦化 / 木油无氢多路精切组 ====================

		// 5a. 煤液化油深度精馏 (塔板 >=6；总输出 1000 mB，芳烃/不饱和占比略降)
		add(new ChemicalRecipe("cd.coaloil.std", "mnga.distill.recipe.coaloil_std",
				f(Fluids.COALOIL, 1000), null,
				false, 6.0F, 0.0F, 0.0F, 40, 80, 0L, 860.0F,
				fl(f(Fluids.COALGAS, 310), f(Fluids.NAPHTHA, 260), f(Fluids.DIESEL, 240), f(Fluids.AROMATICS, 130), f(Fluids.BITUMEN, 60)),
				sl(tar(EnumTarType.COAL, 1), new ItemStack(ModItems.sulfur, 1))));

		// 5b. 煤液化油铜网脱硫精馏 (塔板 >=6 + 铜网 >=4.0；总输出 1000 mB)
		add(new ChemicalRecipe("cd.coaloil.copper_ds", "mnga.distill.recipe.coaloil_copper_ds",
				f(Fluids.COALOIL, 1000), null,
				false, 6.0F, 4.0F, 0.0F, 80, 85, 0L, 920.0F,
				fl(f(Fluids.COALGAS, 310), f(Fluids.NAPHTHA_DS, 280), f(Fluids.DIESEL_REFORM, 260), f(Fluids.AROMATICS, 150)),
				sl(tar(EnumTarType.COAL, 1), new ItemStack(ModItems.sulfur, 2))));

		// 6. 煤焦杂酚油真空深切 (真空 + 塔板 >=8；总输出 1000 mB)
		add(new ChemicalRecipe("cd.creosote.vac", "mnga.distill.recipe.creosote_vac",
				f(Fluids.COALCREOSOTE, 1000), null,
				true, 8.0F, 0.0F, 0.0F, 60, 100, 0L, 580.0F,
				fl(f(Fluids.COALOIL, 400), f(Fluids.HEATINGOIL, 240), f(Fluids.AROMATICS, 220), f(Fluids.BITUMEN, 140)),
				sl(coke(EnumCokeType.COAL, 1))));

		// 7. 焦化油脱硫深切 (常压 + 塔板 >=6 + 铜网 >=3.0；总输出 1000 mB)
		add(new ChemicalRecipe("cd.coker.oil", "mnga.distill.recipe.oil_coker",
				f(Fluids.OIL_COKER, 1000), null,
				false, 6.0F, 3.0F, 0.0F, 60, 80, 0L, 780.0F,
				fl(f(Fluids.HEATINGOIL, 330), f(Fluids.DIESEL, 300), f(Fluids.NAPHTHA, 210), f(Fluids.AROMATICS, 160)),
				sl(coke(EnumCokeType.PETROLEUM, 1), new ItemStack(ModItems.sulfur, 1))));

		// 8. 木馏油真空精馏 (真空 + 塔板 >=5；总输出 1000 mB)
		FluidType acetic = addonFluid(ModFluids.ACETIC_ACID);
		if(methanol != Fluids.NONE && acetic != Fluids.NONE) {
			add(new ChemicalRecipe("cd.woodoil.vac", "mnga.distill.recipe.woodoil_vac",
					f(Fluids.WOODOIL, 1000), null,
					true, 5.0F, 0.0F, 0.0F, 50, 70, 0L, 220.0F,
					fl(f(methanol, 320), f(acetic, 270), f(Fluids.HEATINGOIL, 240), f(Fluids.AROMATICS, 170)),
					sl(new ItemStack(Items.coal, 1, 1))));
		}

		// 8b. 葵花籽油常压精馏 (常压 + 塔板 >=4 + 铅炭 >=1.0，250°C；总输出 1000 mB)
		if(acetic != Fluids.NONE) {
			add(new ChemicalRecipe("cd.sunfloweroil.std", "mnga.distill.recipe.sunfloweroil_std",
					f(Fluids.SUNFLOWEROIL, 1000), null,
					false, 4.0F, 0.0F, 1.0F, 40, 65, 0L, 250.0F,
					fl(f(Fluids.ETHANOL, 200), f(acetic, 300), f(Fluids.NAPHTHA, 300),
							f(Fluids.LUBRICANT, 100), f(Fluids.STEAM, 100)),
					sl(new ItemStack(ModItems.powder_fertilizer, 1))));
		}

		// 8c. 生物原油常压精馏 (常压 + 塔板 >=8 + 铜网 >=2.0，300°C；总输出 1000 mB)
		FluidType bioCrude = addonFluid(ModFluids.BIO_CRUDE);
		FluidType glycerol = addonFluid(ModFluids.GLYCEROL);
		if(bioCrude != Fluids.NONE && methanol != Fluids.NONE && glycerol != Fluids.NONE) {
			add(new ChemicalRecipe("cd.biocrude.std", "mnga.distill.recipe.biocrude_std",
					f(bioCrude, 1000), null,
					false, 8.0F, 2.0F, 0.0F, 60, 80, 0L, 300.0F,
					fl(f(Fluids.OIL, 500), f(methanol, 200), f(Fluids.ETHANOL, 200), f(glycerol, 100)),
					sl()));
		}

		// ==================== 三、铅炭滤芯专属：剧毒 / 腐蚀 / 核工精馏组 ====================

		// 9. 高硫酸性气催化脱硫 (常压 + 塔板 >=6 + 铜网 >=4.0 + 铅炭 >=2.0；总输出 1000 mB)
		add(new ChemicalRecipe("cd.sourgas.scrub", "mnga.distill.recipe.sourgas_scrub",
				f(Fluids.SOURGAS, 1000), null,
				false, 6.0F, 4.0F, 2.0F, 70, 80, 0L, 340.0F,
				fl(f(Fluids.PETROLEUM, 680), f(Fluids.SULFURIC_ACID, 220), f(Fluids.HYDROGEN, 100)),
				sl(new ItemStack(ModItems.sulfur, 3))));

		// 10. 毒泥浆铅炭洁净精馏 (常压 + 塔板 >=8 + 铅炭 >=6.0)
		add(new ChemicalRecipe("cd.watz.scrub", "mnga.distill.recipe.watz_scrub",
				f(Fluids.WATZ, 1000), null,
				false, 8.0F, 0.0F, 6.0F, 70, 120, 0L, 1250.0F,
				fl(f(Fluids.SULFURIC_ACID, 250), f(Fluids.VITRIOL, 220), f(Fluids.MERCURY, 120), f(Fluids.REDMUD, 150)),
				sl(new ItemStack(ModItems.ingot_mud, 1))));

		// 11. 深海尾氯化气高纯真空精馏 (真空 + 塔板 >=10 + 铅炭 >=4.0，无溶剂出 72% 四氯化钛)
		FluidType tailingsCl = addonFluid(ModFluids.TAILINGS_CHLORIDE);
		FluidType heavyFrac = addonFluid(ModFluids.TAILINGS_HEAVY_FRACTION);
		FluidType ticl4 = HBMVersionCompat.titaniumTetrachloride();
		FluidType hcl = HBMCompat.hcl();
		if(tailingsCl != Fluids.NONE && heavyFrac != Fluids.NONE && ticl4 != Fluids.NONE) {
			FluidStack third = hcl != Fluids.NONE ? f(hcl, 60) : f(Fluids.CHLORINE, 60);
			add(new ChemicalRecipe("cd.deepsea.chloride_vac", "mnga.distill.recipe.tailings_chloride",
					f(tailingsCl, 1000), null,
					true, 10.0F, 0.0F, 4.0F, 80, 110, 0L, 720.0F,
					fl(f(ticl4, 720), f(heavyFrac, 220), third),
					sl(new ItemStack(ModItems.powder_iron, 1))));
		}

		// 12. 白钨矿废酸真空再生浓缩 (真空 + 塔板 >=6 + 铅炭 >=3.0)
		FluidType wasteAcid = addonFluid(ModFluids.WASTE_ACID);
		if(wasteAcid != Fluids.NONE) {
			add(new ChemicalRecipe("cd.scheelite.waste_acid", "mnga.distill.recipe.waste_acid",
					f(wasteAcid, 1000), null,
					true, 6.0F, 0.0F, 3.0F, 60, 90, 0L, 280.0F,
					fl(f(Fluids.SULFURIC_ACID, 450), f(Fluids.WATER, 450)),
					sl(new ItemStack(ModItems.sulfur, 1))));
		}

		// 13. 高塔板真空重水富集 (真空 + 深塔 >=12 + 铅炭 >=2.0，摩天塔终极玩法)
		add(new ChemicalRecipe("cd.water.heavy_vac", "mnga.distill.recipe.heavy_water",
				f(Fluids.WATER, 4000), null,
				true, 12.0F, 0.0F, 2.0F, 60, 160, 0L, 110.0F,
				fl(f(Fluids.HEAVYWATER, 120), f(Fluids.SPENTSTEAM, 1600), f(Fluids.WATER, 2000)),
				sl()));

		// ==================== 四、附属闭环 + 固体助剂共沸精馏组 ====================

		// 14. 杂醇油精馏回收 (常压 + 塔板 >=5，填补酿酒副产化工空白)
		FluidType fusel = addonFluid(ModFluids.FUSEL_OIL);
		if(fusel != Fluids.NONE && methanol != Fluids.NONE) {
			add(new ChemicalRecipe("cd.fusel.rectify", "mnga.distill.recipe.fusel_oil",
					f(fusel, 1000), null,
					false, 5.0F, 0.0F, 0.0F, 50, 70, 0L, 240.0F,
					fl(f(Fluids.ETHANOL, 450), f(methanol, 250), f(Fluids.BIOFUEL, 200), f(Fluids.WATER, 100)),
					sl()));
		}

		// 15a. 海水多效真空闪蒸淡化 (真空 + 塔板 >=6)
		FluidType sea = addonFluid(ModFluids.SEA_WATER);
		FluidType concSea = addonFluid(ModFluids.SALT_SEA_WATER);
		FluidType saltWater = addonFluid(ModFluids.SALT_WATER);
		if(sea != Fluids.NONE && concSea != Fluids.NONE) {
			add(new ChemicalRecipe("cd.seawater.vac", "mnga.distill.recipe.seawater_vac",
					f(sea, 2000), null,
					true, 6.0F, 0.0F, 0.0F, 50, 90, 0L, 120.0F,
					fl(f(concSea, 1100), f(Fluids.WATER, 850)),
					sl(com.makentmgreatagain.init.ModItems.powder_salt != null
							? new ItemStack(com.makentmgreatagain.init.ModItems.powder_salt, 2) : null)));
		}

		// 15b. 浓缩海水深度真空分盐 (真空 + 塔板 >=8)
		if(concSea != Fluids.NONE && saltWater != Fluids.NONE) {
			add(new ChemicalRecipe("cd.conc_sea.vac", "mnga.distill.recipe.conc_sea_vac",
					f(concSea, 1000), null,
					true, 8.0F, 0.0F, 0.0F, 50, 90, 0L, 140.0F,
					fl(f(saltWater, 400), f(Fluids.WATER, 500)),
					sl(com.makentmgreatagain.init.ModItems.powder_salt != null
							? new ItemStack(com.makentmgreatagain.init.ModItems.powder_salt, 4) : null)));
		}

		// 16b. 乙醇 + 盐粉盐析共沸精馏 (常压 + 塔板 >=6，农场乙醇转生物燃料+不饱和烃；总输出 950 mB)
		if(com.makentmgreatagain.init.ModItems.powder_salt != null) {
			add(new ChemicalRecipe("cd.ethanol.salt_azeo", "mnga.distill.recipe.ethanol_azeo",
					f(Fluids.ETHANOL, 1000), new ItemStack(com.makentmgreatagain.init.ModItems.powder_salt, 1),
					false, 6.0F, 0.0F, 0.0F, 100, 75, 0L, 180.0F,
					fl(f(Fluids.BIOFUEL, 700), f(Fluids.UNSATURATEDS, 150), f(Fluids.WATER, 100)),
					sl()));
		}

		// 16c~16e. 欧罗巴专属精馏链（仅在航天版或欧罗巴失联存档启用，非航天版普通存档隐藏）
		if(com.makentmgreatagain.europa.EuropaSaveRecipeController.isContentActive()) {
			// 16c. Eeloo大气低温分馏 (真空 + 塔板 >=6，普通 HBM 与航天版均可经精馏塔分馏；总输出 1000 mB 严格守恒)
			FluidType eelooAir = addonFluid(ModFluids.EELOO_AIR);
			FluidType sif4 = addonFluid(ModFluids.SILICON_TETRAFLUORIDE);
			FluidType so2 = addonFluid(ModFluids.SULFUR_DIOXIDE);
			if(eelooAir != Fluids.NONE && sif4 != Fluids.NONE && so2 != Fluids.NONE) {
				add(new ChemicalRecipe("cd.eeloo_air.cryo", "mnga.distill.recipe.eeloo_air",
						f(eelooAir, 1000), null,
						true, 6.0F, 0.0F, 0.0F, 80, 60, 0L, 120.0F,
						fl(f(sif4, 450), f(Fluids.CHLORINE, 250), f(so2, 200), f(Fluids.OXYGEN, 100)),
						sl()));
			}

			// 16d. 酸腐核海水无水深冷精馏 (真空 + 塔板 >=6 + 铅网 >=2，1000 mB → 350 硫酰氯 + 300 氟磺酸 + 200 亚硝酰氯 + 150 六氯乙硅烷)
			FluidType acidSea = addonFluid(ModFluids.ACID_NUCLEAR_SEAWATER);
			FluidType so2cl2 = addonFluid(ModFluids.SULFURYL_CHLORIDE);
			FluidType hso3f = addonFluid(ModFluids.FLUOROSULFURIC_ACID);
			FluidType nocl = addonFluid(ModFluids.NITROSYL_CHLORIDE);
			FluidType si2cl6 = addonFluid(ModFluids.HEXACHLORODISILANE);
			if(acidSea != Fluids.NONE && so2cl2 != Fluids.NONE && hso3f != Fluids.NONE
					&& nocl != Fluids.NONE && si2cl6 != Fluids.NONE) {
				add(new ChemicalRecipe("cd.acid_seawater.frac", "mnga.distill.recipe.acid_seawater",
						f(acidSea, 1000), null,
						true, 6.0F, 0.0F, 2.0F, 100, 80, 0L, 180.0F,
						fl(f(so2cl2, 350), f(hso3f, 300), f(nocl, 200), f(si2cl6, 150)),
						sl()));
			}

			// 16e. 亚硝酰氯精馏 (常压 + 塔板 >=4 + 铅网 >=1，1000 mB → 450 硝酸 + 250 四氧化二氮 + 300 氯气)
			FluidType n2o4 = addonFluid(ModFluids.N2O4);
			if(nocl != Fluids.NONE && n2o4 != Fluids.NONE) {
				add(new ChemicalRecipe("cd.nitrosyl_chloride.frac", "mnga.distill.recipe.nitrosyl_chloride",
						f(nocl, 1000), null,
						false, 4.0F, 0.0F, 1.0F, 80, 60, 0L, 120.0F,
						fl(f(Fluids.NITRIC_ACID, 450), f(n2o4, 250), f(Fluids.CHLORINE, 300)),
						sl()));
			}
		}

		// ==================== 五、酿酒精馏组 (WD 模式，共 8 条：4 种发酵原醪 × 常压/真空保香) ====================
		initBrewDistillRecipes(methanol, fusel);
	}

	private static void initBrewDistillRecipes(FluidType methanol, FluidType fusel) {
		FluidType maltWort = addonFluid(ModFluids.MALT_WORT);
		FluidType fruitMust = addonFluid(ModFluids.FRUIT_MUST);
		FluidType nukaSyrup = addonFluid(ModFluids.NUKA_SYRUP);
		FluidType xenNectar = addonFluid(ModFluids.XEN_NECTAR);

		FluidType grainSpirit = addonFluid(ModFluids.GRAIN_SPIRIT);
		FluidType fruitBrandy = addonFluid(ModFluids.FRUIT_BRANDY);
		FluidType nukaDist = addonFluid(ModFluids.NUKA_DISTILLATE);
		FluidType xenEssence = addonFluid(ModFluids.XEN_ESSENCE);

		ItemStack lees = com.makentmgreatagain.init.ModItems.distill_lees != null
				? new ItemStack(com.makentmgreatagain.init.ModItems.distill_lees, 1) : null;
		ItemStack aroma = com.makentmgreatagain.init.ModItems.aroma_concentrate != null
				? new ItemStack(com.makentmgreatagain.init.ModItems.aroma_concentrate, 1) : null;

		// 1) 麦芽汁 → 谷物酒心（常压标准 / 真空+铜网保香）
		if(maltWort != Fluids.NONE && grainSpirit != Fluids.NONE) {
			addBrew(new ChemicalRecipe("wd.malt.atm", "mnga.distill.wd.malt_atm",
					f(maltWort, 1000), null,
					false, 3.0F, 0.0F, 0.0F, 20, 60, 0L, 95.0F,
					fl(f(grainSpirit, 600), f(fusel, 150), f(methanol, 150)),
					sl(lees)));
			addBrew(new ChemicalRecipe("wd.malt.vac", "mnga.distill.wd.malt_vac",
					f(maltWort, 1000), null,
					true, 5.0F, 2.0F, 0.0F, 60, 60, 0L, 82.0F,
					fl(f(grainSpirit, 850), f(fusel, 100), f(methanol, 50)),
					sl(aroma)));
		}

		// 2) 果酒原醪 → 果香原液（常压标准 / 真空+铜网保香）
		if(fruitMust != Fluids.NONE && fruitBrandy != Fluids.NONE) {
			addBrew(new ChemicalRecipe("wd.fruit.atm", "mnga.distill.wd.fruit_atm",
					f(fruitMust, 1000), null,
					false, 3.0F, 0.0F, 0.0F, 20, 60, 0L, 90.0F,
					fl(f(fruitBrandy, 600), f(fusel, 150), f(methanol, 150)),
					sl(lees)));
			addBrew(new ChemicalRecipe("wd.fruit.vac", "mnga.distill.wd.fruit_vac",
					f(fruitMust, 1000), null,
					true, 5.0F, 2.0F, 0.0F, 60, 60, 0L, 78.0F,
					fl(f(fruitBrandy, 850), f(fusel, 100), f(methanol, 50)),
					sl(aroma)));
		}

		// 3) 核子糖浆 → 核子精馏液（常压铅炭除杂 / 真空+铜网+铅炭高纯保香）
		if(nukaSyrup != Fluids.NONE && nukaDist != Fluids.NONE) {
			addBrew(new ChemicalRecipe("wd.nuka.atm", "mnga.distill.wd.nuka_atm",
					f(nukaSyrup, 1000), null,
					false, 4.0F, 0.0F, 1.0F, 20, 65, 0L, 100.0F,
					fl(f(nukaDist, 600), f(fusel, 150), f(Fluids.WATER, 150)),
					sl(lees)));
			addBrew(new ChemicalRecipe("wd.nuka.vac", "mnga.distill.wd.nuka_vac",
					f(nukaSyrup, 1000), null,
					true, 6.0F, 2.0F, 2.0F, 60, 65, 0L, 86.0F,
					fl(f(nukaDist, 850), f(fusel, 100)),
					sl(aroma)));
		}

		// 4) 异星发酵液 → 异星精华液（常压铅炭净辐 / 真空+铜网+铅炭满纯保香）
		if(xenNectar != Fluids.NONE && xenEssence != Fluids.NONE) {
			addBrew(new ChemicalRecipe("wd.xen.atm", "mnga.distill.wd.xen_atm",
					f(xenNectar, 1000), null,
					false, 4.0F, 0.0F, 2.0F, 20, 70, 0L, 108.0F,
					fl(f(xenEssence, 600), f(fusel, 150), f(Fluids.XPJUICE, 100)),
					sl(lees)));
			addBrew(new ChemicalRecipe("wd.xen.vac", "mnga.distill.wd.xen_vac",
					f(xenNectar, 1000), null,
					true, 6.0F, 3.0F, 3.0F, 60, 70, 0L, 92.0F,
					fl(f(xenEssence, 850), f(Fluids.XPJUICE, 150)),
					sl(aroma)));
		}
	}

	public static ChemicalRecipe findById(String id, boolean brewMode) {
		if(id == null || id.isEmpty()) return null;
		ensureInit();

		List<ChemicalRecipe> list = brewMode ? WD_RECIPES : RECIPES;
		for(int i = 0; i < list.size(); i++) {
			ChemicalRecipe r = list.get(i);
			if(id.equals(r.id)) return r;
		}
		return null;
	}

	public static ChemicalRecipe findBestMatch(FluidType inputType, ItemStack solidSlot,
			boolean vacuumActive, DistillTowerStats stats) {
		return findBestMatch(inputType, solidSlot, vacuumActive, stats, false);
	}

	public static ChemicalRecipe findBestMatch(FluidType inputType, ItemStack solidSlot,
			boolean vacuumActive, DistillTowerStats stats, boolean brewMode) {
		if(inputType == null || inputType == Fluids.NONE || stats == null) return null;
		ensureInit();

		List<ChemicalRecipe> list = brewMode ? WD_RECIPES : RECIPES;
		ChemicalRecipe best = null;
		for(int i = 0; i < list.size(); i++) {
			ChemicalRecipe r = list.get(i);
			if(r.inputFluid.type != inputType) continue;
			if(r.vacuumRequired != vacuumActive) continue;
			if(!r.matchesSolid(solidSlot)) continue;
			if(!r.meetsStructure(stats)) continue;
			if(best == null || r.priority > best.priority) {
				best = r;
			}
		}
		return best;
	}

	public static ChemicalRecipe findNearestHint(FluidType inputType, ItemStack solidSlot, boolean vacuumActive) {
		return findNearestHint(inputType, solidSlot, vacuumActive, false);
	}

	public static ChemicalRecipe findNearestHint(FluidType inputType, ItemStack solidSlot,
			boolean vacuumActive, boolean brewMode) {
		if(inputType == null || inputType == Fluids.NONE) return null;
		ensureInit();

		List<ChemicalRecipe> list = brewMode ? WD_RECIPES : RECIPES;
		ChemicalRecipe sameVac = null;
		ChemicalRecipe anyVac = null;
		for(int i = 0; i < list.size(); i++) {
			ChemicalRecipe r = list.get(i);
			if(r.inputFluid.type != inputType) continue;
			if(r.inputSolid != null && !r.matchesSolid(solidSlot)) continue;
			if(r.vacuumRequired == vacuumActive) {
				if(sameVac == null || r.minStages < sameVac.minStages) sameVac = r;
			} else if(anyVac == null || r.minStages < anyVac.minStages) {
				anyVac = r;
			}
		}
		return sameVac != null ? sameVac : anyVac;
	}

	/** 由再沸蒸发通量计算有效处理时长 (ticks)：再沸越强速度越快，上限 8 倍速。 */
	public static int computeDuration(ChemicalRecipe r, DistillTowerStats stats) {
		float reb = stats != null ? Math.max(0.5F, stats.reboilerPower) : 1.0F;
		float speed = Math.min(8.0F, 0.5F + 0.5F * reb);
		return Math.max(10, Math.round(r.baseDuration / speed));
	}

	/** 由回流热平衡比计算流体产出倍率：>=1.0 全额收率，<1.0 产生冲塔损耗 (最低 55%)。 */
	public static float computeYieldFactor(DistillTowerStats stats) {
		if(stats == null) return 1.0F;
		if(stats.refluxBalance >= 0.99F) return 1.0F;
		return Math.max(0.55F, 0.55F + 0.45F * Math.max(0.0F, stats.refluxBalance));
	}

	/** 由速度倍率微调单 tick 耗电 (增速越高功率相应提升，但仍有规模节电红利)。 */
	public static long computePowerPerTick(ChemicalRecipe r, DistillTowerStats stats) {
		float reb = stats != null ? Math.max(0.5F, stats.reboilerPower) : 1.0F;
		float speed = Math.min(8.0F, 0.5F + 0.5F * reb);
		float powerMult = 1.0F + (speed - 1.0F) * 0.75F;
		return Math.max(100L, Math.round(r.powerPerTick * powerMult));
	}

	private static void add(ChemicalRecipe r) {
		if(r != null && r.inputFluid != null && r.inputFluid.type != null && r.inputFluid.type != Fluids.NONE
				&& r.outputFluids.length > 0) {
			RECIPES.add(r);
		}
	}

	private static void addBrew(ChemicalRecipe r) {
		if(r != null && r.inputFluid != null && r.inputFluid.type != null && r.inputFluid.type != Fluids.NONE
				&& r.outputFluids.length > 0) {
			WD_RECIPES.add(r);
		}
	}

	private static FluidType addonFluid(ModFluids.FluidDef def) {
		return (def != null && def.type != null) ? def.type : Fluids.NONE;
	}

	private static FluidStack f(FluidType type, int fill) {
		return new FluidStack(type, fill);
	}

	private static FluidStack[] fl(FluidStack... arr) {
		return arr;
	}

	private static ItemStack[] sl(ItemStack... arr) {
		return arr;
	}

	private static ItemStack tar(EnumTarType type, int count) {
		return new ItemStack(ModItems.oil_tar, count, type.ordinal());
	}

	private static ItemStack coke(EnumCokeType type, int count) {
		return new ItemStack(ModItems.coke, count, type.ordinal());
	}

	private static FluidStack[] cleanFluids(FluidStack[] in) {
		List<FluidStack> list = new ArrayList<FluidStack>(5);
		if(in != null) {
			for(int i = 0; i < in.length && list.size() < 5; i++) {
				if(in[i] != null && in[i].type != null && in[i].type != Fluids.NONE && in[i].fill > 0) {
					list.add(in[i]);
				}
			}
		}
		return list.toArray(new FluidStack[list.size()]);
	}

	private static ItemStack[] cleanSolids(ItemStack[] in) {
		List<ItemStack> list = new ArrayList<ItemStack>(2);
		if(in != null) {
			for(int i = 0; i < in.length && list.size() < 2; i++) {
				if(in[i] != null && in[i].getItem() != null && in[i].stackSize > 0) {
					list.add(in[i]);
				}
			}
		}
		return list.toArray(new ItemStack[list.size()]);
	}
}
