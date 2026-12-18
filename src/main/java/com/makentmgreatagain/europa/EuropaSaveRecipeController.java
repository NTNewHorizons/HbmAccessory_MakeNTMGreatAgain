package com.makentmgreatagain.europa;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.hbm.inventory.FluidStack;
import com.hbm.inventory.OreDictManager;
import com.hbm.inventory.OreDictManager.DictFrame;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.RecipesCommon.OreDictStack;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.recipes.ChemicalPlantRecipes;
import com.hbm.inventory.recipes.FractionRecipes;
import com.hbm.inventory.recipes.MixerRecipes;
import com.hbm.inventory.recipes.PrecAssRecipes;
import com.hbm.inventory.recipes.PressRecipes;
import com.hbm.inventory.recipes.RefineryRecipes;
import com.hbm.inventory.recipes.ShredderRecipes;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import com.hbm.inventory.recipes.loader.GenericRecipes;
import com.hbm.inventory.recipes.loader.GenericRecipes.ChanceOutput;
import com.hbm.inventory.recipes.loader.GenericRecipes.ChanceOutputMulti;
import com.hbm.items.ItemEnums.EnumCokeType;
import com.hbm.items.ItemEnums.EnumTarType;
import com.hbm.items.ModItems;
import com.hbm.items.machine.ItemFluidIcon;
import com.hbm.items.machine.ItemStamp.StampType;
import com.hbm.util.Tuple.Pair;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.init.ModFluids;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraftforge.oredict.OreDictionary;

/**
 * 「欧罗巴失联」存档绑定配方管理器（单人存档与多人服务器通用）：
 * <ul>
 *   <li>仅当当前存档在创建界面选用了 {@code europa_lost} 世界类型时才挂载本批无石油/无煤炭专属配方；</li>
 *   <li>切回普通存档、断开服务器或停服时立即完整卸载并恢复原配方表，保证普通存档零污染；</li>
 *   <li>包含：木炭粉碎出 5 小撮煤粉、煤焦/石油焦粉碎出煤粉、压石墨出钻石、生橡胶硫化、Eeloo大气冷捕集氟石粉、氢氟酸+石灰石/钙粉制氟石粉、木馏油/沼气前期制聚合物。</li>
 * </ul>
 */
public final class EuropaSaveRecipeController {

	private static final ItemStack SENTINEL_ABSENT = new ItemStack(Items.coal, 0, 0);

	private static volatile boolean active = false;
	private static boolean installed = false;

	/** 记录挂载粉碎机配方前的原始值，卸载时精准还原。 */
	private static final Map<ComparableStack, ItemStack> SHREDDER_BACKUP = new HashMap<ComparableStack, ItemStack>();
	/** 记录挂载的化工厂配方 ID，卸载时精准移除。 */
	private static final Set<String> ADDED_CHEM_IDS = new HashSet<String>();
	/** 记录挂载的精密装配机配方 ID，卸载时精准移除。 */
	private static final Set<String> ADDED_PRECASS_IDS = new HashSet<String>();
	/** 记录挂载的炼油厂配方输入流体，卸载时精准移除。 */
	private static final Set<FluidType> ADDED_REFINERY_KEYS = new HashSet<FluidType>();
	/** 记录挂载的分馏塔配方输入流体，卸载时精准移除。 */
	private static final Set<FluidType> ADDED_FRACTION_KEYS = new HashSet<FluidType>();
	/** 记录挂载的搅拌机配方原始数组（null 表示原本无条目），卸载时精准还原。 */
	private static final Map<FluidType, MixerRecipes.MixerRecipe[]> MIXER_BACKUP = new HashMap<FluidType, MixerRecipes.MixerRecipe[]>();
	/** 欧罗巴模式下暂存并隐藏的原版工作台配方（如原版空气进气机），切回普通存档时原样恢复。 */
	private static final List<IRecipe> HIDDEN_VANILLA_RECIPES = new ArrayList<IRecipe>();

	public static final String CHEM_BIORUBBER_VULCANIZE     = "mnga.europa.chem.biorubber_vulcanize";
	public static final String CHEM_ACID_SILT_WASH          = "mnga.europa.chem.acid_silt_wash";
	public static final String CHEM_EELOO_AIR_CAPTURE       = "mnga.europa.chem.eeloo_air_capture";
	public static final String CHEM_EELOO_AIR_SI_S          = "mnga.europa.chem.eeloo_air_silicon_sulfur";
	public static final String CHEM_SIF4_SULFURIC           = "mnga.europa.chem.sif4_sulfuric";
	public static final String CHEM_HF_LIMESTONE            = "mnga.europa.chem.hf_limestone_fluorite";
	public static final String CHEM_HF_CALCIUM              = "mnga.europa.chem.hf_calcium_fluorite";
	public static final String CHEM_POLYMER_WOODOIL         = "mnga.europa.chem.polymer_woodoil";
	public static final String CHEM_POLYMER_BIOGAS          = "mnga.europa.chem.polymer_biogas";
	// 氟油开局线（MNGA-氟油开局-v0.6）
	public static final String CHEM_FLUORO_CRUDE_SEAWATER   = "mnga.europa.chem.fluoro_crude_seawater";
	public static final String CHEM_FLUORO_CRUDE_HSO3F      = "mnga.europa.chem.fluoro_crude_hso3f";
	public static final String CHEM_FLUOROCARBON_EXTRACTANT = "mnga.europa.chem.fluorocarbon_extractant";
	public static final String CHEM_DESH_FLUORO_EXTRACT     = "mnga.europa.chem.desh_fluoro_extract";
	public static final String CHEM_NAPHTHENE_POLYMER       = "mnga.europa.chem.naphthene_polymer";
	public static final String CHEM_HEAVY_OIL_EXTRACT       = "mnga.europa.chem.heavy_oil_extract";
	// 橡胶期批量蒸汽融冰/融雪（基础化工厂 & 搅拌机双机同步，12× 液化机速度）
	public static final String CHEM_BULK_MELT_ICE           = "mnga.europa.chem.bulk_melt_ice";
	public static final String CHEM_BULK_MELT_PACKED_ICE    = "mnga.europa.chem.bulk_melt_packed_ice";
	public static final String CHEM_BULK_MELT_SNOW          = "mnga.europa.chem.bulk_melt_snow";
	// 欧罗巴蓝图册生态研发线（化工厂前期 alt 蓝图册 + 精密装配机深渊毒鳗替代河豚）
	public static final String CHEM_RESEARCH_ALT_BLUEPRINT  = "mnga.europa.chem.research_alt_blueprint";
	public static final String PRECASS_BLUEPRINTS_EEL       = "mnga.europa.precass.blueprints_eel";
	public static final String PRECASS_BEIGEPRINTS_EEL      = "mnga.europa.precass.beigeprints_eel";

	private EuropaSaveRecipeController() {}

	public static boolean isActive() {
		return active;
	}

	/** 启用或关闭欧罗巴存档专属配方（幂等安全，可由服务端世界加载、停服、客户端同步包与断连事件调用）。 */
	public static synchronized void setActive(boolean enable) {
		active = enable;
		if(enable) {
			if(!installed) {
				installAll();
			}
		} else {
			if(installed) {
				uninstallAll();
			}
		}
	}

	/** HBM 配方热重载 ({@code /ntmreload}) 后回调：若正处于欧罗巴存档，立即补挂专属配方。 */
	public static synchronized void onRecipesReloaded(String recipeClassName) {
		if(!active) {
			installed = false;
			SHREDDER_BACKUP.clear();
			ADDED_CHEM_IDS.clear();
			ADDED_PRECASS_IDS.clear();
			ADDED_REFINERY_KEYS.clear();
			ADDED_FRACTION_KEYS.clear();
			MIXER_BACKUP.clear();
			return;
		}
		if("ShredderRecipes".equals(recipeClassName)) {
			SHREDDER_BACKUP.clear();
			installShredderRecipes();
			installed = true;
		} else if("ChemicalPlantRecipes".equals(recipeClassName)) {
			ADDED_CHEM_IDS.clear();
			installChemRecipes();
			installed = true;
		} else if("PrecAssRecipes".equals(recipeClassName)) {
			ADDED_PRECASS_IDS.clear();
			installPrecAssRecipes();
			installed = true;
		} else if("RefineryRecipes".equals(recipeClassName)) {
			ADDED_REFINERY_KEYS.clear();
			installRefineryRecipes();
			installed = true;
		} else if("FractionRecipes".equals(recipeClassName)) {
			ADDED_FRACTION_KEYS.clear();
			installFractionRecipes();
			installed = true;
		} else if("MixerRecipes".equals(recipeClassName)) {
			MIXER_BACKUP.clear();
			installMixerRecipes();
			installed = true;
		}
	}

	private static void installAll() {
		installShredderRecipes();
		installChemRecipes();
		installPrecAssRecipes();
		installRefineryRecipes();
		installFractionRecipes();
		installMixerRecipes();
		hideVanillaIntakeRecipes();
		try { com.makentmgreatagain.recipes.LargeChemicalFactoryRecipes.invalidate(); } catch(Throwable ignored) {}
		installed = true;
		MakeNTMGreatAgain.LOG.info("[EuropaLost] Activated save-bound Europa exclusive recipes.");
	}

	private static void uninstallAll() {
		uninstallShredderRecipes();
		uninstallChemRecipes();
		uninstallPrecAssRecipes();
		uninstallRefineryRecipes();
		uninstallFractionRecipes();
		uninstallMixerRecipes();
		restoreVanillaIntakeRecipes();
		try { com.makentmgreatagain.recipes.LargeChemicalFactoryRecipes.invalidate(); } catch(Throwable ignored) {}
		installed = false;
		MakeNTMGreatAgain.LOG.info("[EuropaLost] Deactivated save-bound Europa exclusive recipes.");
	}

	// =========================================================================
	// 1. 粉碎机：木炭 → 5 小撮煤粉；煤焦 / 石油焦 → 煤粉（移除褐煤焦炭配方）
	// =========================================================================

	private static void installShredderRecipes() {
		if(ModItems.powder_coal_tiny != null) {
			ItemStack tinyCoal5 = new ItemStack(ModItems.powder_coal_tiny, 5);
			putShredderOverride(new ComparableStack(Items.coal, 1, 1), tinyCoal5); // 原版木炭
			for(String oreName : new String[] { "charcoal", "itemCharcoal", "coalCharcoal" }) {
				List<ItemStack> matches = OreDictionary.getOres(oreName);
				if(matches == null) continue;
				for(ItemStack s : matches) {
					if(s != null && s.getItem() != null) {
						putShredderOverride(new ComparableStack(s).makeSingular(), tinyCoal5);
					}
				}
			}
		}

		if(ModItems.powder_coal != null && ModItems.coke != null) {
			ItemStack coalDust = new ItemStack(ModItems.powder_coal, 1);
			putShredderOverride(new ComparableStack(ModItems.coke, 1, EnumCokeType.COAL.ordinal()), coalDust);
			putShredderOverride(new ComparableStack(ModItems.coke, 1, EnumCokeType.PETROLEUM.ordinal()), coalDust);
		}
		ShredderRecipes.neiShredderRecipes = null;
	}

	private static void putShredderOverride(ComparableStack key, ItemStack output) {
		if(!SHREDDER_BACKUP.containsKey(key)) {
			ItemStack prev = ShredderRecipes.shredderRecipes.get(key);
			SHREDDER_BACKUP.put(key, prev != null ? prev.copy() : SENTINEL_ABSENT);
		}
		ShredderRecipes.shredderRecipes.put(key, output.copy());
	}

	private static void uninstallShredderRecipes() {
		if(SHREDDER_BACKUP.isEmpty()) return;
		for(Map.Entry<ComparableStack, ItemStack> e : SHREDDER_BACKUP.entrySet()) {
			if(e.getValue() == SENTINEL_ABSENT) {
				ShredderRecipes.shredderRecipes.remove(e.getKey());
			} else {
				ShredderRecipes.shredderRecipes.put(e.getKey(), e.getValue());
			}
		}
		SHREDDER_BACKUP.clear();
		ShredderRecipes.neiShredderRecipes = null;
	}

	// =========================================================================
	// 2. 化工厂：生橡胶硫化 / Eeloo大气捕氟 / HF制氟石粉 / 木馏油&沼气制聚合物
	// =========================================================================

	private static void installChemRecipes() {
		ChemicalPlantRecipes inst = ChemicalPlantRecipes.INSTANCE;
		if(inst == null) return;

		FluidType eelooAir = (ModFluids.EELOO_AIR != null && ModFluids.EELOO_AIR.type != null)
				? ModFluids.EELOO_AIR.type : Fluids.NONE;
		FluidType sif4 = (ModFluids.SILICON_TETRAFLUORIDE != null && ModFluids.SILICON_TETRAFLUORIDE.type != null)
				? ModFluids.SILICON_TETRAFLUORIDE.type : Fluids.NONE;
		FluidType hf = (ModFluids.HYDROFLUORIC_ACID != null && ModFluids.HYDROFLUORIC_ACID.type != null)
				? ModFluids.HYDROFLUORIC_ACID.type : Fluids.NONE;

		// 3a. 乳胶硫化：2 乳胶锭 + 1 硫粉 + 500 mB 蒸汽 → 2 橡胶锭 + 5 mB 低压蒸汽（闭环水循环）
		if(ModItems.ingot_biorubber != null && ModItems.ingot_rubber != null) {
			registerChem(inst, CHEM_BIORUBBER_VULCANIZE, new GenericRecipe(CHEM_BIORUBBER_VULCANIZE)
					.setupNamed(80, 150)
					.setIcon(ModItems.ingot_rubber)
					.inputItems(
							new ComparableStack(ModItems.ingot_biorubber, 2),
							new OreDictStack(OreDictManager.S.dust(), 1))
					.inputFluids(new FluidStack(Fluids.STEAM, 500))
					.outputItems(new ItemStack(ModItems.ingot_rubber, 2))
					.outputFluids(new FluidStack(Fluids.SPENTSTEAM, 5)));
		}

		// 3a2. 酸蚀淤泥碱洗：1 酸蚀淤泥 + 500 mB 碱液 → 1000 mB 水 + 2 沙子
		if(com.makentmgreatagain.init.ModBlocks.acid_silt != null) {
			registerChem(inst, CHEM_ACID_SILT_WASH, new GenericRecipe(CHEM_ACID_SILT_WASH)
					.setupNamed(80, 150)
					.setIcon(net.minecraft.init.Blocks.sand)
					.inputItems(new ComparableStack(com.makentmgreatagain.init.ModBlocks.acid_silt, 1))
					.inputFluids(new FluidStack(Fluids.LYE, 500))
					.outputItems(new ItemStack(net.minecraft.init.Blocks.sand, 2))
					.outputFluids(new FluidStack(Fluids.WATER, 1_000)));
		}

		// 3b. Eeloo大气冷捕集：1000 mB Eeloo大气 + 500 mB 水 + 2 石灰石粉 → 1 氟石粉 + 1 钙粉 + 500 mB 二氧化碳
		if(eelooAir != Fluids.NONE && ModItems.fluorite != null && ModItems.powder_limestone != null && ModItems.powder_calcium != null) {
			registerChem(inst, CHEM_EELOO_AIR_CAPTURE, new GenericRecipe(CHEM_EELOO_AIR_CAPTURE)
					.setupNamed(100, 150)
					.setIcon(ModItems.fluorite)
					.inputItems(new ComparableStack(ModItems.powder_limestone, 2))
					.inputFluids(
							new FluidStack(eelooAir, 1_000),
							new FluidStack(Fluids.WATER, 500))
					.outputItems(
							new ItemStack(ModItems.fluorite, 1),
							new ItemStack(ModItems.powder_calcium, 1))
					.outputFluids(new FluidStack(Fluids.CARBONDIOXIDE, 500)));
		}

		// 3b1. Eeloo大气碳热还原硅硫（消耗还原剂仅产硅粒）：4000 mB Eeloo大气 + 1 煤粉 → 6 硅粒 + 1 硫粉
		if(eelooAir != Fluids.NONE && ModItems.nugget_silicon != null && ModItems.sulfur != null) {
			registerChem(inst, CHEM_EELOO_AIR_SI_S, new GenericRecipe(CHEM_EELOO_AIR_SI_S)
					.setupNamed(160, 300)
					.setIcon(ModItems.nugget_silicon)
					.inputItems(new OreDictStack(OreDictManager.COAL.dust(), 1))
					.inputFluids(new FluidStack(eelooAir, 4_000))
					.outputItems(
							new ItemStack(ModItems.nugget_silicon, 6),
							new ItemStack(ModItems.sulfur, 1)));
		}

		// 3b2. 四氟化硅加氢酸解：1000 mB 四氟化硅 + 1000 mB 硫酸 + 500 mB 液氢 → 1 硅晶 + 1500 mB 氢氟酸
		if(sif4 != Fluids.NONE && hf != Fluids.NONE && ModItems.ingot_silicon != null) {
			registerChem(inst, CHEM_SIF4_SULFURIC, new GenericRecipe(CHEM_SIF4_SULFURIC)
					.setupNamed(120, 250)
					.setIcon(ModItems.ingot_silicon)
					.inputFluids(
							new FluidStack(sif4, 1_000),
							new FluidStack(Fluids.SULFURIC_ACID, 1_000),
							new FluidStack(Fluids.HYDROGEN, 500))
					.outputItems(new ItemStack(ModItems.ingot_silicon, 1))
					.outputFluids(new FluidStack(hf, 1_500)));
		}

		// 3c. 氢氟酸 + 石灰石粉 → 氟石粉：2 石灰石粉 + 1000 mB 氢氟酸 → 2 氟石粉 + 500 mB 水 + 500 mB 二氧化碳
		if(hf != Fluids.NONE && ModItems.fluorite != null && ModItems.powder_limestone != null) {
			registerChem(inst, CHEM_HF_LIMESTONE, new GenericRecipe(CHEM_HF_LIMESTONE)
					.setupNamed(80, 150)
					.setIcon(ModItems.fluorite)
					.inputItems(new ComparableStack(ModItems.powder_limestone, 2))
					.inputFluids(new FluidStack(hf, 1_000))
					.outputItems(new ItemStack(ModItems.fluorite, 2))
					.outputFluids(
							new FluidStack(Fluids.WATER, 500),
							new FluidStack(Fluids.CARBONDIOXIDE, 500)));
		}

		// 3d. 氢氟酸 + 钙粉 → 氟石粉：2 钙粉 + 1000 mB 氢氟酸 → 2 氟石粉 + 500 mB 氢气
		if(hf != Fluids.NONE && ModItems.fluorite != null && ModItems.powder_calcium != null) {
			registerChem(inst, CHEM_HF_CALCIUM, new GenericRecipe(CHEM_HF_CALCIUM)
					.setupNamed(80, 150)
					.setIcon(ModItems.fluorite)
					.inputItems(new ComparableStack(ModItems.powder_calcium, 2))
					.inputFluids(new FluidStack(hf, 1_000))
					.outputItems(new ItemStack(ModItems.fluorite, 2))
					.outputFluids(new FluidStack(Fluids.HYDROGEN, 500)));
		}

		// 3e. 无石油前期聚合物 (木馏油线)：2 煤粉 + 1 氟石粉 + 1000 mB 木馏油 → 2 聚合物锭
		if(ModItems.ingot_polymer != null) {
			registerChem(inst, CHEM_POLYMER_WOODOIL, new GenericRecipe(CHEM_POLYMER_WOODOIL)
					.setupNamed(100, 150)
					.setIcon(ModItems.ingot_polymer)
					.inputItems(
							new OreDictStack(OreDictManager.COAL.dust(), 2),
							new OreDictStack(OreDictManager.F.dust(), 1))
					.inputFluids(new FluidStack(Fluids.WOODOIL, 1_000))
					.outputItems(new ItemStack(ModItems.ingot_polymer, 2)));

			// 3f. 无石油前期聚合物 (沼气线)：2 煤粉 + 1 氟石粉 + 1000 mB 沼气 → 2 聚合物锭
			registerChem(inst, CHEM_POLYMER_BIOGAS, new GenericRecipe(CHEM_POLYMER_BIOGAS)
					.setupNamed(100, 150)
					.setIcon(ModItems.ingot_polymer)
					.inputItems(
							new OreDictStack(OreDictManager.COAL.dust(), 2),
							new OreDictStack(OreDictManager.F.dust(), 1))
					.inputFluids(new FluidStack(Fluids.BIOGAS, 1_000))
					.outputItems(new ItemStack(ModItems.ingot_polymer, 2)));
		}

		// ---- 3g. 氟油开局线（MNGA-氟油开局-v0.6）----
		FluidType fluoroCrude = (ModFluids.FLUORO_CRUDE != null && ModFluids.FLUORO_CRUDE.type != null)
				? ModFluids.FLUORO_CRUDE.type : Fluids.NONE;
		FluidType acidSea = (ModFluids.ACID_NUCLEAR_SEAWATER != null && ModFluids.ACID_NUCLEAR_SEAWATER.type != null)
				? ModFluids.ACID_NUCLEAR_SEAWATER.type : Fluids.NONE;
		FluidType hso3f = (ModFluids.FLUOROSULFURIC_ACID != null && ModFluids.FLUOROSULFURIC_ACID.type != null)
				? ModFluids.FLUOROSULFURIC_ACID.type : Fluids.NONE;
		FluidType fNaphtha = (ModFluids.FLUORO_NAPHTHA != null && ModFluids.FLUORO_NAPHTHA.type != null)
				? ModFluids.FLUORO_NAPHTHA.type : Fluids.NONE;
		FluidType lightHc = (ModFluids.LIGHT_HC_FRACTION != null && ModFluids.LIGHT_HC_FRACTION.type != null)
				? ModFluids.LIGHT_HC_FRACTION.type : Fluids.NONE;
		FluidType naphthene = (ModFluids.NAPHTHENE_FRACTION != null && ModFluids.NAPHTHENE_FRACTION.type != null)
				? ModFluids.NAPHTHENE_FRACTION.type : Fluids.NONE;
		FluidType heavyOil = (ModFluids.RESINOUS_HEAVY_OIL != null && ModFluids.RESINOUS_HEAVY_OIL.type != null)
				? ModFluids.RESINOUS_HEAVY_OIL.type : Fluids.NONE;
		FluidType extractant = (ModFluids.FLUOROCARBON_EXTRACTANT != null && ModFluids.FLUOROCARBON_EXTRACTANT.type != null)
				? ModFluids.FLUOROCARBON_EXTRACTANT.type : Fluids.NONE;

		// 1-070 前期低温氟化缩合制氟质原油（基础化工厂 5s/次，零 Desh 起步；搅拌机亦同步提供同配比）：
		//   档 1（酸海直缩合）：1 酸蚀淤泥 + 500 mB 木馏油 + 500 mB 酸腐核海水 → 500 mB 氟质原油
		//   档 2（氟磺酸提效）：1 酸蚀淤泥 + 500 mB 木馏油 + 300 mB 氟磺酸     → 700 mB 氟质原油
		if(fluoroCrude != Fluids.NONE && com.makentmgreatagain.init.ModBlocks.acid_silt != null) {
			if(acidSea != Fluids.NONE) {
				registerChem(inst, CHEM_FLUORO_CRUDE_SEAWATER, new GenericRecipe(CHEM_FLUORO_CRUDE_SEAWATER)
						.setupNamed(100, 150)
						.setIcon(ItemFluidIcon.make(fluoroCrude, 500))
						.inputItems(new ComparableStack(com.makentmgreatagain.init.ModBlocks.acid_silt, 1))
						.inputFluids(
								new FluidStack(Fluids.WOODOIL, 500),
								new FluidStack(acidSea, 500))
						.outputFluids(new FluidStack(fluoroCrude, 500)));
			}
			if(hso3f != Fluids.NONE) {
				registerChem(inst, CHEM_FLUORO_CRUDE_HSO3F, new GenericRecipe(CHEM_FLUORO_CRUDE_HSO3F)
						.setupNamed(100, 200)
						.setIcon(ItemFluidIcon.make(fluoroCrude, 700))
						.inputItems(new ComparableStack(com.makentmgreatagain.init.ModBlocks.acid_silt, 1))
						.inputFluids(
								new FluidStack(Fluids.WOODOIL, 500),
								new FluidStack(hso3f, 300))
						.outputFluids(new FluidStack(fluoroCrude, 700)));
			}
		}

		// 1-07C 制氟烃萃取剂：含氟石脑油 200 + 轻烃馏分 150 → 氟烃萃取剂 300
		if(fNaphtha != Fluids.NONE && lightHc != Fluids.NONE && extractant != Fluids.NONE) {
			registerChem(inst, CHEM_FLUOROCARBON_EXTRACTANT, new GenericRecipe(CHEM_FLUOROCARBON_EXTRACTANT)
					.setupNamed(60, 150)
					.setIcon(ItemFluidIcon.make(extractant, 300))
					.inputFluids(
							new FluidStack(fNaphtha, 200),
							new FluidStack(lightHc, 150))
					.outputFluids(new FluidStack(extractant, 300)));
		}

		// 1-07D Desh萃取与成锭：氟烃萃取剂 300 + 汞 200 + Desh混合粉 ×1 → Desh锭 ×1 + 轻烃馏分 100
		if(extractant != Fluids.NONE && lightHc != Fluids.NONE
				&& ModItems.powder_desh_mix != null && ModItems.ingot_desh != null) {
			registerChem(inst, CHEM_DESH_FLUORO_EXTRACT, new GenericRecipe(CHEM_DESH_FLUORO_EXTRACT)
					.setupNamed(100, 250)
					.setIcon(ModItems.ingot_desh)
					.inputItems(new ComparableStack(ModItems.powder_desh_mix, 1))
					.inputFluids(
							new FluidStack(extractant, 300),
							new FluidStack(Fluids.MERCURY, 200))
					.outputItems(new ItemStack(ModItems.ingot_desh, 1))
					.outputFluids(new FluidStack(lightHc, 100)));
		}

		// 1-25 环烷制聚合物：环烷馏分 1600 + 煤粉 ×2 → 聚合物锭 ×3
		if(naphthene != Fluids.NONE && ModItems.ingot_polymer != null) {
			registerChem(inst, CHEM_NAPHTHENE_POLYMER, new GenericRecipe(CHEM_NAPHTHENE_POLYMER)
					.setupNamed(100, 200)
					.setIcon(ModItems.ingot_polymer)
					.inputItems(new OreDictStack(OreDictManager.COAL.dust(), 2))
					.inputFluids(new FluidStack(naphthene, 1_600))
					.outputItems(new ItemStack(ModItems.ingot_polymer, 3)));
		}

		// 2-08 轻烃抽提重油：胶质重油 500 + 轻烃馏分 250 → 环烷馏分 300 + 轻烃馏分 200（净耗轻烃 50）
		if(heavyOil != Fluids.NONE && lightHc != Fluids.NONE && naphthene != Fluids.NONE) {
			registerChem(inst, CHEM_HEAVY_OIL_EXTRACT, new GenericRecipe(CHEM_HEAVY_OIL_EXTRACT)
					.setupNamed(80, 200)
					.setIcon(ItemFluidIcon.make(naphthene, 300))
					.inputFluids(
							new FluidStack(heavyOil, 500),
							new FluidStack(lightHc, 250))
					.outputFluids(
							new FluidStack(naphthene, 300),
							new FluidStack(lightHc, 200)));
		}

		// ---- 3h. 橡胶期批量蒸汽热熔融冰/融雪（40 ticks = 2s，4000 mB/s，较液化机提速 12 倍）----
		registerChem(inst, CHEM_BULK_MELT_ICE, new GenericRecipe(CHEM_BULK_MELT_ICE)
				.setupNamed(40, 200)
				.setIcon(ItemFluidIcon.make(Fluids.WATER, 8_000))
				.inputItems(new ComparableStack(Blocks.ice, 8))
				.inputFluids(new FluidStack(Fluids.STEAM, 200))
				.outputFluids(new FluidStack(Fluids.WATER, 8_000)));

		registerChem(inst, CHEM_BULK_MELT_PACKED_ICE, new GenericRecipe(CHEM_BULK_MELT_PACKED_ICE)
				.setupNamed(40, 200)
				.setIcon(ItemFluidIcon.make(Fluids.WATER, 8_000))
				.inputItems(new ComparableStack(Blocks.packed_ice, 8))
				.inputFluids(new FluidStack(Fluids.STEAM, 200))
				.outputFluids(new FluidStack(Fluids.WATER, 8_000)));

		registerChem(inst, CHEM_BULK_MELT_SNOW, new GenericRecipe(CHEM_BULK_MELT_SNOW)
				.setupNamed(40, 200)
				.setIcon(ItemFluidIcon.make(Fluids.WATER, 4_000))
				.inputItems(new ComparableStack(Blocks.snow, 8))
				.inputFluids(new FluidStack(Fluids.STEAM, 200))
				.outputFluids(new FluidStack(Fluids.WATER, 4_000)));

		// ---- 3i. 前期蓝图研发（alt 蓝图册：16 纸 + 8 蓝色染料 + 250 mB 经验汁 → 10% alt 蓝图册 / 90% 退还 16 纸）----
		if(ModItems.blueprint_folder != null && Fluids.XPJUICE != null && Fluids.XPJUICE != Fluids.NONE) {
			registerChem(inst, CHEM_RESEARCH_ALT_BLUEPRINT, new GenericRecipe(CHEM_RESEARCH_ALT_BLUEPRINT)
					.setupNamed(200, 300L)
					.setIcon(ModItems.blueprint_folder, 0)
					.inputItems(
							new ComparableStack(Items.paper, 16),
							new OreDictStack(OreDictManager.KEY_BLUE, 8))
					.inputFluids(new FluidStack(Fluids.XPJUICE, 250))
					.outputItems(new ChanceOutputMulti(
							new ChanceOutput(new ItemStack(ModItems.blueprint_folder, 1, 0), 10),
							new ChanceOutput(new ItemStack(Items.paper, 16, 0), 90))));
		}
	}

	// =========================================================================
	// 2b. 精密装配机：深渊毒鳗替代河豚研发 alt / discover 蓝图册
	// =========================================================================

	private static void installPrecAssRecipes() {
		PrecAssRecipes inst = PrecAssRecipes.INSTANCE;
		if(inst == null || ModItems.blueprint_folder == null) return;
		Item eel = com.makentmgreatagain.init.ModItems.europa_whole_nitrosyl_eel;
		if(eel == null) return;

		int min = 1_200;
		registerPrecAss(inst, PRECASS_BLUEPRINTS_EEL, new GenericRecipe(PRECASS_BLUEPRINTS_EEL)
				.setupNamed(5 * min, 20_000L)
				.setIcon(ModItems.blueprint_folder, 0)
				.inputItems(
						new ComparableStack(Items.paper, 16),
						new OreDictStack(OreDictManager.KEY_BLUE, 16),
						new ComparableStack(eel, 4))
				.outputItems(new ChanceOutputMulti(
						new ChanceOutput(new ItemStack(ModItems.blueprint_folder, 1, 0), 10),
						new ChanceOutput(new ItemStack(Items.paper, 16, 0), 90))));

		registerPrecAss(inst, PRECASS_BEIGEPRINTS_EEL, new GenericRecipe(PRECASS_BEIGEPRINTS_EEL)
				.setupNamed(5 * min, 50_000L)
				.setIcon(ModItems.blueprint_folder, 1)
				.inputItems(
						new ComparableStack(Items.paper, 24),
						new OreDictStack(OreDictManager.CINNABAR.gem(), 24),
						new ComparableStack(eel, 8))
				.outputItems(new ChanceOutputMulti(
						new ChanceOutput(new ItemStack(ModItems.blueprint_folder, 1, 1), 5),
						new ChanceOutput(new ItemStack(Items.paper, 24, 0), 95))));
	}

	private static void registerPrecAss(PrecAssRecipes inst, String id, GenericRecipe rec) {
		if(inst.recipeNameMap.containsKey(id)) return;
		inst.register(rec);
		ADDED_PRECASS_IDS.add(id);
	}

	private static void uninstallPrecAssRecipes() {
		if(ADDED_PRECASS_IDS.isEmpty()) return;
		PrecAssRecipes inst = PrecAssRecipes.INSTANCE;
		if(inst != null) {
			for(String id : ADDED_PRECASS_IDS) {
				GenericRecipe removed = inst.recipeNameMap.remove(id);
				GenericRecipes.nameToRecipeGlobal.remove(id);
				if(removed != null) {
					inst.recipeOrderedList.remove(removed);
				}
			}
		}
		ADDED_PRECASS_IDS.clear();
	}

	// =========================================================================
	// 4. 炼油厂：1-07B 热氟质原油 100 → 含氟石脑油 40 + 轻烃馏分 30 + 环烷馏分 20 + 胶质重油 10
	// =========================================================================

	@SuppressWarnings("unchecked")
	private static Map<FluidType, Object> getRefineryRecipeMap() {
		try {
			Field f = RefineryRecipes.class.getDeclaredField("recipes");
			f.setAccessible(true);
			return (Map<FluidType, Object>) f.get(null);
		} catch(Throwable ex) {
			MakeNTMGreatAgain.LOG.error("[EuropaLost] Failed to access RefineryRecipes.recipes", ex);
			return null;
		}
	}

	private static void installRefineryRecipes() {
		FluidType hotCrude = (ModFluids.HOT_FLUORO_CRUDE != null) ? ModFluids.HOT_FLUORO_CRUDE.type : null;
		FluidType fNaphtha = (ModFluids.FLUORO_NAPHTHA != null) ? ModFluids.FLUORO_NAPHTHA.type : null;
		FluidType lightHc = (ModFluids.LIGHT_HC_FRACTION != null) ? ModFluids.LIGHT_HC_FRACTION.type : null;
		FluidType naphthene = (ModFluids.NAPHTHENE_FRACTION != null) ? ModFluids.NAPHTHENE_FRACTION.type : null;
		FluidType heavyOil = (ModFluids.RESINOUS_HEAVY_OIL != null) ? ModFluids.RESINOUS_HEAVY_OIL.type : null;
		if(hotCrude == null || fNaphtha == null || lightHc == null || naphthene == null || heavyOil == null) return;

		Map<FluidType, Object> map = getRefineryRecipeMap();
		if(map == null || map.containsKey(hotCrude)) return;

		try {
			Class<?> entry = Class.forName("com.hbm.inventory.recipes.RefineryRecipes$RefineryRecipe");
			Constructor<?> ctor = entry.getConstructors()[0];
			// 固体槽必须非 null（HBM RefineryRecipeHandler NEI 比较固体时不判空），按原油炼厂惯例给原油焦油（每 20 桶 1 份）
			ItemStack solidByproduct = (ModItems.oil_tar != null)
					? DictFrame.fromOne(ModItems.oil_tar, EnumTarType.CRUDE)
					: new ItemStack(ModItems.sulfur, 1);
			Object rec = ctor.newInstance(
					new FluidStack(fNaphtha, 40),
					new FluidStack(lightHc, 30),
					new FluidStack(naphthene, 20),
					new FluidStack(heavyOil, 10),
					solidByproduct);
			map.put(hotCrude, rec);
			ADDED_REFINERY_KEYS.add(hotCrude);
		} catch(Throwable ex) {
			MakeNTMGreatAgain.LOG.error("[EuropaLost] Failed to register fluoro crude refinery recipe", ex);
		}
	}

	private static void uninstallRefineryRecipes() {
		if(ADDED_REFINERY_KEYS.isEmpty()) return;
		Map<FluidType, Object> map = getRefineryRecipeMap();
		if(map != null) {
			for(FluidType key : ADDED_REFINERY_KEYS) {
				map.remove(key);
			}
		}
		ADDED_REFINERY_KEYS.clear();
	}

	// =========================================================================
	// 5. 分馏塔：2-20 含氟石脑油 100 → 环烷馏分 40 + 轻烃馏分 60
	// =========================================================================

	private static void installFractionRecipes() {
		FluidType fNaphtha = (ModFluids.FLUORO_NAPHTHA != null) ? ModFluids.FLUORO_NAPHTHA.type : null;
		FluidType naphthene = (ModFluids.NAPHTHENE_FRACTION != null) ? ModFluids.NAPHTHENE_FRACTION.type : null;
		FluidType lightHc = (ModFluids.LIGHT_HC_FRACTION != null) ? ModFluids.LIGHT_HC_FRACTION.type : null;
		if(fNaphtha == null || naphthene == null || lightHc == null) return;
		if(FractionRecipes.fractions.containsKey(fNaphtha)) return;

		FractionRecipes.fractions.put(fNaphtha, new Pair<FluidStack, FluidStack>(
				new FluidStack(naphthene, 40),
				new FluidStack(lightHc, 60)));
		ADDED_FRACTION_KEYS.add(fNaphtha);
	}

	private static void uninstallFractionRecipes() {
		if(ADDED_FRACTION_KEYS.isEmpty()) return;
		for(FluidType key : ADDED_FRACTION_KEYS) {
			FractionRecipes.fractions.remove(key);
		}
		ADDED_FRACTION_KEYS.clear();
	}

	// =========================================================================
	// 6. 搅拌机：前期低温氟化缩合制氟质原油（与基础化工厂双机同步，无 Desh 起步）
	// =========================================================================

	private static final class EuropaMixerRecipe extends MixerRecipes.MixerRecipe {
		EuropaMixerRecipe(int output, int processTime, FluidStack input1, FluidStack input2, AStack solid) {
			super(output, processTime);
			if(input1 != null) this.setStack1(input1);
			if(input2 != null) this.setStack2(input2);
			if(solid != null) this.setSolid(solid);
		}
	}

	private static void installMixerRecipes() {
		// 6a. 前期低温氟化缩合制氟质原油
		FluidType fluoroCrude = (ModFluids.FLUORO_CRUDE != null) ? ModFluids.FLUORO_CRUDE.type : null;
		FluidType acidSea = (ModFluids.ACID_NUCLEAR_SEAWATER != null) ? ModFluids.ACID_NUCLEAR_SEAWATER.type : null;
		FluidType hso3f = (ModFluids.FLUOROSULFURIC_ACID != null) ? ModFluids.FLUOROSULFURIC_ACID.type : null;
		if(fluoroCrude != null && com.makentmgreatagain.init.ModBlocks.acid_silt != null) {
			List<MixerRecipes.MixerRecipe> list = new ArrayList<MixerRecipes.MixerRecipe>();
			if(acidSea != null) {
				list.add(new EuropaMixerRecipe(500, 80,
						new FluidStack(Fluids.WOODOIL, 500),
						new FluidStack(acidSea, 500),
						new ComparableStack(com.makentmgreatagain.init.ModBlocks.acid_silt, 1)));
			}
			if(hso3f != null) {
				list.add(new EuropaMixerRecipe(700, 80,
						new FluidStack(Fluids.WOODOIL, 500),
						new FluidStack(hso3f, 300),
						new ComparableStack(com.makentmgreatagain.init.ModBlocks.acid_silt, 1)));
			}
			if(!list.isEmpty()) {
				appendMixerRecipes(fluoroCrude, list);
			}
		}

		// 6b. 橡胶期批量蒸汽热熔融冰/融雪（搅拌机 2 秒出 8 桶 / 4 桶水，无需 Desh）
		List<MixerRecipes.MixerRecipe> waterList = new ArrayList<MixerRecipes.MixerRecipe>(3);
		waterList.add(new EuropaMixerRecipe(8_000, 40,
				new FluidStack(Fluids.STEAM, 200), null,
				new ComparableStack(Blocks.ice, 8)));
		waterList.add(new EuropaMixerRecipe(8_000, 40,
				new FluidStack(Fluids.STEAM, 200), null,
				new ComparableStack(Blocks.packed_ice, 8)));
		waterList.add(new EuropaMixerRecipe(4_000, 40,
				new FluidStack(Fluids.STEAM, 200), null,
				new ComparableStack(Blocks.snow, 8)));
		appendMixerRecipes(Fluids.WATER, waterList);
	}

	private static void appendMixerRecipes(FluidType output, List<MixerRecipes.MixerRecipe> toAdd) {
		if(output == null || toAdd == null || toAdd.isEmpty()) return;
		if(MIXER_BACKUP.containsKey(output)) return;
		MixerRecipes.MixerRecipe[] existing = MixerRecipes.recipes.get(output);
		MIXER_BACKUP.put(output, existing);
		int baseLen = (existing != null) ? existing.length : 0;
		MixerRecipes.MixerRecipe[] merged = new MixerRecipes.MixerRecipe[baseLen + toAdd.size()];
		if(baseLen > 0) {
			System.arraycopy(existing, 0, merged, 0, baseLen);
		}
		for(int i = 0; i < toAdd.size(); i++) {
			merged[baseLen + i] = toAdd.get(i);
		}
		MixerRecipes.recipes.put(output, merged);
	}

	private static void uninstallMixerRecipes() {
		if(MIXER_BACKUP.isEmpty()) return;
		for(Map.Entry<FluidType, MixerRecipes.MixerRecipe[]> e : MIXER_BACKUP.entrySet()) {
			if(e.getValue() == null) {
				MixerRecipes.recipes.remove(e.getKey());
			} else {
				MixerRecipes.recipes.put(e.getKey(), e.getValue());
			}
		}
		MIXER_BACKUP.clear();
	}

	private static void registerChem(ChemicalPlantRecipes inst, String id, GenericRecipe rec) {
		if(inst.recipeNameMap.containsKey(id)) return;
		inst.register(rec);
		ADDED_CHEM_IDS.add(id);
	}

	private static void uninstallChemRecipes() {
		if(ADDED_CHEM_IDS.isEmpty()) return;
		ChemicalPlantRecipes inst = ChemicalPlantRecipes.INSTANCE;
		if(inst != null) {
			for(String id : ADDED_CHEM_IDS) {
				GenericRecipe removed = inst.recipeNameMap.remove(id);
				GenericRecipes.nameToRecipeGlobal.remove(id);
				if(removed != null) {
					inst.recipeOrderedList.remove(removed);
				}
			}
		}
		ADDED_CHEM_IDS.clear();
	}

	@SuppressWarnings("unchecked")
	private static void hideVanillaIntakeRecipes() {
		Set<Item> hiddenItems = new HashSet<Item>();
		if(com.hbm.blocks.ModBlocks.machine_intake != null) {
			Item intakeItem = Item.getItemFromBlock(com.hbm.blocks.ModBlocks.machine_intake);
			if(intakeItem != null) hiddenItems.add(intakeItem);
		}
		// 航天版模式下同步禁用原版通风口 (ModBlocks.air_vent) 配方，统一改用附属「可调节通风口」
		try {
			Field fAirVent = com.hbm.blocks.ModBlocks.class.getField("air_vent");
			Object val = fAirVent.get(null);
			if(val instanceof net.minecraft.block.Block) {
				Item ventItem = Item.getItemFromBlock((net.minecraft.block.Block) val);
				if(ventItem != null) hiddenItems.add(ventItem);
			}
		} catch(Throwable ignored) {}

		if(hiddenItems.isEmpty()) return;
		List<IRecipe> list = CraftingManager.getInstance().getRecipeList();
		if(list == null) return;
		Iterator<IRecipe> it = list.iterator();
		while(it.hasNext()) {
			IRecipe rec = it.next();
			if(rec == null) continue;
			ItemStack out = rec.getRecipeOutput();
			if(out != null && hiddenItems.contains(out.getItem())) {
				HIDDEN_VANILLA_RECIPES.add(rec);
				it.remove();
			}
		}
	}

	@SuppressWarnings("unchecked")
	private static void restoreVanillaIntakeRecipes() {
		if(HIDDEN_VANILLA_RECIPES.isEmpty()) return;
		List<IRecipe> list = CraftingManager.getInstance().getRecipeList();
		if(list != null) {
			for(IRecipe rec : HIDDEN_VANILLA_RECIPES) {
				if(rec != null && !list.contains(rec)) {
					list.add(rec);
				}
			}
		}
		HIDDEN_VANILLA_RECIPES.clear();
	}
}
