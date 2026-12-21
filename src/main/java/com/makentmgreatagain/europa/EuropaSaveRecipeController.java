package com.makentmgreatagain.europa;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.hbm.inventory.FluidStack;
import com.hbm.inventory.OreDictManager;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.RecipesCommon.OreDictStack;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.recipes.ChemicalPlantRecipes;
import com.hbm.inventory.recipes.MixerRecipes;
import com.hbm.inventory.recipes.ShredderRecipes;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import com.hbm.inventory.recipes.loader.GenericRecipes;
import com.hbm.inventory.recipes.loader.GenericRecipes.ChanceOutput;
import com.hbm.inventory.recipes.loader.GenericRecipes.ChanceOutputMulti;
import com.hbm.items.ItemEnums.EnumCokeType;
import com.hbm.items.ModItems;
import com.hbm.items.machine.ItemFluidIcon;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.init.ModFluids;
import com.makentmgreatagain.recipes.LargeCentrifugeRecipes;
import com.makentmgreatagain.recipes.LargeChemicalFactoryRecipes;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraftforge.oredict.OreDictionary;

/**
 * 欧罗巴两级动态配方控制器（单人存档与多人服务器通用）：
 * <ul>
 *   <li><b>Tier 2（欧罗巴内容层，见 {@link EuropaContentRecipeRegistry}）</b>：
 *       所有依赖欧罗巴专属原料的产线与欧罗巴专属设备（含多用途大气采集机、可调节通风口）。
 *       在<b>航天版</b>中全存档开放；在<b>原版 HBM（非航天版）</b>中仅进入 {@code europa_lost} 存档时开放，非欧罗巴存档彻底卸载并在 NEI 中隐藏。</li>
 *   <li><b>Tier 3（欧罗巴开局跳科技层，本类管理）</b>：
 *       乳胶硫化橡胶、木馏油/沼气前期聚合物、木炭/焦炭粉碎煤粉、批量蒸汽融冰/融雪、前期蓝图研发、氢氟酸→氟石粉，以及隐藏原版空气进气机/通风口。
 *       <b>无论原版还是航天版</b>，都严格仅在 {@code europa_lost} 存档内启用，普通存档（包括航天版主世界开局）绝不显示、绝不生效。</li>
 * </ul>
 */
public final class EuropaSaveRecipeController {

	private static final ItemStack SENTINEL_ABSENT = new ItemStack(Items.coal, 0, 0);

	/** 当前是否处于 {@code europa_lost} 存档（控制 Tier 3；{@link EuropaLostMode} 也依赖此状态）。 */
	private static volatile boolean active = false;
	/** 当前 Tier 2 欧罗巴内容层是否应当激活（航天版恒 true，原版跟随 {@link #active}）。 */
	private static volatile boolean contentActive = false;

	private static boolean initialized = false;
	private static boolean startInstalled = false;
	private static boolean contentInstalled = false;

	/** Tier 3 粉碎机原始值备份（卸载时精准还原）。 */
	private static final Map<ComparableStack, ItemStack> SHREDDER_BACKUP = new HashMap<ComparableStack, ItemStack>();
	/** Tier 3 化工厂配方 ID。 */
	private static final Set<String> ADDED_CHEM_IDS = new HashSet<String>();
	/** Tier 3 搅拌机配方引用（按实例精准增删，与 Tier 2 搅拌机配方完全互不干扰）。 */
	private static final Map<FluidType, List<MixerRecipes.MixerRecipe>> ADDED_MIXER =
			new HashMap<FluidType, List<MixerRecipes.MixerRecipe>>();
	/** Tier 3 暂存并隐藏的原版工作台配方（原版空气进气机 / 航天版原版通风口）。 */
	private static final List<IRecipe> HIDDEN_VANILLA_RECIPES = new ArrayList<IRecipe>();

	// ---- Tier 3：仅欧罗巴失联存档（跳科技开局配方） ----
	public static final String CHEM_BIORUBBER_VULCANIZE     = "mnga.europa.chem.biorubber_vulcanize";
	public static final String CHEM_HF_LIMESTONE            = "mnga.europa.chem.hf_limestone_fluorite";
	public static final String CHEM_HF_CALCIUM              = "mnga.europa.chem.hf_calcium_fluorite";
	public static final String CHEM_POLYMER_WOODOIL         = "mnga.europa.chem.polymer_woodoil";
	public static final String CHEM_POLYMER_BIOGAS          = "mnga.europa.chem.polymer_biogas";
	public static final String CHEM_BULK_MELT_ICE           = "mnga.europa.chem.bulk_melt_ice";
	public static final String CHEM_BULK_MELT_PACKED_ICE    = "mnga.europa.chem.bulk_melt_packed_ice";
	public static final String CHEM_BULK_MELT_SNOW          = "mnga.europa.chem.bulk_melt_snow";
	public static final String CHEM_RESEARCH_ALT_BLUEPRINT  = "mnga.europa.chem.research_alt_blueprint";

	// ---- Tier 2：欧罗巴专属原料产线（保留常量名兼容，注册/卸载交由 EuropaContentRecipeRegistry 管理） ----
	public static final String CHEM_ACID_SILT_WASH          = "mnga.europa.chem.acid_silt_wash";
	public static final String CHEM_EELOO_AIR_CAPTURE       = "mnga.europa.chem.eeloo_air_capture";
	public static final String CHEM_EELOO_AIR_SI_S          = "mnga.europa.chem.eeloo_air_silicon_sulfur";
	public static final String CHEM_SIF4_SULFURIC           = "mnga.europa.chem.sif4_sulfuric";
	public static final String CHEM_FLUORO_CRUDE_SEAWATER   = "mnga.europa.chem.fluoro_crude_seawater";
	public static final String CHEM_FLUORO_CRUDE_HSO3F      = "mnga.europa.chem.fluoro_crude_hso3f";
	public static final String CHEM_FLUOROCARBON_EXTRACTANT = "mnga.europa.chem.fluorocarbon_extractant";
	public static final String CHEM_DESH_FLUORO_EXTRACT     = "mnga.europa.chem.desh_fluoro_extract";
	public static final String CHEM_NAPHTHENE_POLYMER       = "mnga.europa.chem.naphthene_polymer";
	public static final String CHEM_HEAVY_OIL_EXTRACT       = "mnga.europa.chem.heavy_oil_extract";
	public static final String PRECASS_BLUEPRINTS_EEL       = "mnga.europa.precass.blueprints_eel";
	public static final String PRECASS_BEIGEPRINTS_EEL      = "mnga.europa.precass.beigeprints_eel";

	private EuropaSaveRecipeController() {}

	/** 当前是否处于「欧罗巴失联」存档（Tier 3 开局配方激活状态）。 */
	public static boolean isActive() {
		return active;
	}

	/** 当前是否应当展示/启用欧罗巴内容层配方（Tier 2：航天版恒 true，原版 HBM 仅欧罗巴失联存档为 true）。 */
	public static boolean isContentActive() {
		return contentActive || EuropaSpaceCompat.isSpaceModLoaded();
	}

	/**
	 * 在 {@code CommonProxy.postInit()} 末尾调用：根据当前是否为航天版初始化 Tier 2 内容层。
	 * <ul>
	 *   <li>航天版：立即挂载全部 Tier 2 欧罗巴原料/设备配方（Tier 3 保持关闭，避免主世界开局跳科技）；</li>
	 *   <li>原版 HBM：不挂载 Tier 2/Tier 3，并清理旧版 JSON 可能残留的欧罗巴配方条目。</li>
	 * </ul>
	 */
	public static synchronized void syncInitialState() {
		initialized = true;
		boolean wantContent = EuropaSpaceCompat.isSpaceModLoaded() || active;
		contentActive = wantContent;

		if(wantContent) {
			if(!contentInstalled) {
				EuropaContentRecipeRegistry.installAll();
				contentInstalled = true;
				MakeNTMGreatAgain.LOG.info("[EuropaRecipes] Initialized Tier 2 Europa content recipes (Space Edition active).");
			}
		} else {
			if(contentInstalled) {
				EuropaContentRecipeRegistry.uninstallAll();
				contentInstalled = false;
			} else {
				EuropaContentRecipeRegistry.purgeStaleGenericRecipes();
				EuropaContentRecipeRegistry.syncCustomAddonTables(false);
			}
			MakeNTMGreatAgain.LOG.info("[EuropaRecipes] Standard HBM detected: Europa content recipes gated until entering a europa_lost save.");
		}

		invalidateDerivedAndNEI();
	}

	/** 启用或关闭欧罗巴存档专属状态（幂等安全，可由服务端世界加载、停服、客户端同步包与断连事件调用）。 */
	public static synchronized void setActive(boolean enable) {
		active = enable;
		boolean wantContent = EuropaSpaceCompat.isSpaceModLoaded() || enable;
		contentActive = wantContent;

		boolean changed = false;

		// Tier 2：欧罗巴专属内容层
		if(wantContent && !contentInstalled) {
			EuropaContentRecipeRegistry.installAll();
			contentInstalled = true;
			changed = true;
			MakeNTMGreatAgain.LOG.info("[EuropaRecipes] Activated Tier 2 Europa content recipes.");
		} else if(!wantContent && contentInstalled) {
			EuropaContentRecipeRegistry.uninstallAll();
			contentInstalled = false;
			changed = true;
			MakeNTMGreatAgain.LOG.info("[EuropaRecipes] Deactivated Tier 2 Europa content recipes.");
		}

		// Tier 3：欧罗巴失联开局跳科技层（航天版普通存档也严格关闭）
		if(enable && !startInstalled) {
			installStartRecipes();
			startInstalled = true;
			changed = true;
			MakeNTMGreatAgain.LOG.info("[EuropaLost] Activated Tier 3 save-bound Europa start recipes.");
		} else if(!enable && startInstalled) {
			uninstallStartRecipes();
			startInstalled = false;
			changed = true;
			MakeNTMGreatAgain.LOG.info("[EuropaLost] Deactivated Tier 3 save-bound Europa start recipes.");
		}

		if(changed) {
			invalidateDerivedAndNEI();
		}
	}

	/** HBM 配方热重载 ({@code /ntmreload}) 后回调：按当前两级状态补挂对应表的动态配方并刷新 NEI。 */
	public static synchronized void onRecipesReloaded(String recipeClassName) {
		// 启动早期 HBM 建表阶段尚未完成 RecipeLedger 对账，留待 postInit 的 syncInitialState() 统一挂载
		if(!initialized) return;

		boolean wantContent = EuropaSpaceCompat.isSpaceModLoaded() || active;
		contentActive = wantContent;

		// 1) Tier 2 按表重建/清理
		EuropaContentRecipeRegistry.onRecipesReloaded(recipeClassName, wantContent);
		contentInstalled = wantContent;

		// 2) Tier 3 按表重建/清理
		if("ShredderRecipes".equals(recipeClassName)) {
			SHREDDER_BACKUP.clear();
			if(active) installStartShredderRecipes();
		} else if("ChemicalPlantRecipes".equals(recipeClassName)) {
			ADDED_CHEM_IDS.clear();
			if(active) installStartChemRecipes();
		} else if("MixerRecipes".equals(recipeClassName)) {
			ADDED_MIXER.clear();
			if(active) installStartMixerRecipes();
		}
		startInstalled = active;

		invalidateDerivedAndNEI();
	}

	/**
	 * {@code SerializableRecipe.initialize()} 全表重建完成后（客户端同步包 / {@code /ntmreload}）
	 * 按当前 Tier 2 / Tier 3 开关重挂被清空的 HBM 机器表动态配方，不触碰工作台隐藏列表。
	 */
	public static synchronized void reapplyAfterFullInitialize() {
		if(!initialized) return;

		boolean wantContent = EuropaSpaceCompat.isSpaceModLoaded() || active;
		contentActive = wantContent;

		EuropaContentRecipeRegistry.reapplyAfterFullInitialize(wantContent);
		contentInstalled = wantContent;

		SHREDDER_BACKUP.clear();
		ADDED_CHEM_IDS.clear();
		ADDED_MIXER.clear();
		if(active) {
			installStartShredderRecipes();
			installStartChemRecipes();
			installStartMixerRecipes();
		}
		startInstalled = active;

		invalidateDerivedAndNEI();
	}

	private static void invalidateDerivedAndNEI() {
		try { LargeChemicalFactoryRecipes.invalidate(); } catch(Throwable ignored) {}
		try { LargeCentrifugeRecipes.invalidateVanillaCache(); } catch(Throwable ignored) {}
		try {
			if(MakeNTMGreatAgain.proxy != null) {
				MakeNTMGreatAgain.proxy.refreshNEIRecipes();
			}
		} catch(Throwable ignored) {}
	}

	private static void installStartRecipes() {
		installStartShredderRecipes();
		installStartChemRecipes();
		installStartMixerRecipes();
		hideVanillaIntakeRecipes();
	}

	private static void uninstallStartRecipes() {
		uninstallStartShredderRecipes();
		uninstallStartChemRecipes();
		uninstallStartMixerRecipes();
		restoreVanillaIntakeRecipes();
	}

	// =========================================================================
	// Tier 3.1 粉碎机：木炭 → 5 小撮煤粉；煤焦炭 / 石油焦炭 → 煤粉
	// =========================================================================

	private static void installStartShredderRecipes() {
		if(ShredderRecipes.shredderRecipes == null) return;
		if(ModItems.powder_coal_tiny != null) {
			ItemStack tinyCoal5 = new ItemStack(ModItems.powder_coal_tiny, 5);
			putShredderOverride(new ComparableStack(Items.coal, 1, 1), tinyCoal5);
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

	private static void uninstallStartShredderRecipes() {
		if(SHREDDER_BACKUP.isEmpty()) return;
		if(ShredderRecipes.shredderRecipes != null) {
			for(Map.Entry<ComparableStack, ItemStack> e : SHREDDER_BACKUP.entrySet()) {
				if(e.getValue() == SENTINEL_ABSENT) {
					ShredderRecipes.shredderRecipes.remove(e.getKey());
				} else {
					ShredderRecipes.shredderRecipes.put(e.getKey(), e.getValue());
				}
			}
		}
		SHREDDER_BACKUP.clear();
		ShredderRecipes.neiShredderRecipes = null;
	}

	// =========================================================================
	// Tier 3.2 化工厂：乳胶硫化 / HF 制氟石粉 / 木馏油&沼气制聚合物 / 批量融冰融雪 / 前期蓝图研发
	// =========================================================================

	private static void installStartChemRecipes() {
		ChemicalPlantRecipes inst = ChemicalPlantRecipes.INSTANCE;
		if(inst == null) return;

		FluidType hf = (ModFluids.HYDROFLUORIC_ACID != null && ModFluids.HYDROFLUORIC_ACID.type != null)
				? ModFluids.HYDROFLUORIC_ACID.type : Fluids.NONE;

		// 1. 乳胶硫化：2 乳胶锭 + 1 硫粉 + 500 mB 蒸汽 → 2 橡胶锭 + 5 mB 低压蒸汽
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

		// 2. 氢氟酸 + 石灰石粉 / 钙粉 → 氟石粉（防止主世界与氟石→HF 构成刷料闭环，仅欧罗巴开局启用）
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
		if(hf != Fluids.NONE && ModItems.fluorite != null && ModItems.powder_calcium != null) {
			registerChem(inst, CHEM_HF_CALCIUM, new GenericRecipe(CHEM_HF_CALCIUM)
					.setupNamed(80, 150)
					.setIcon(ModItems.fluorite)
					.inputItems(new ComparableStack(ModItems.powder_calcium, 2))
					.inputFluids(new FluidStack(hf, 1_000))
					.outputItems(new ItemStack(ModItems.fluorite, 2))
					.outputFluids(new FluidStack(Fluids.HYDROGEN, 500)));
		}

		// 3. 无石油前期聚合物（木馏油 / 沼气线）
		if(ModItems.ingot_polymer != null) {
			registerChem(inst, CHEM_POLYMER_WOODOIL, new GenericRecipe(CHEM_POLYMER_WOODOIL)
					.setupNamed(100, 150)
					.setIcon(ModItems.ingot_polymer)
					.inputItems(
							new OreDictStack(OreDictManager.COAL.dust(), 2),
							new OreDictStack(OreDictManager.F.dust(), 1))
					.inputFluids(new FluidStack(Fluids.WOODOIL, 1_000))
					.outputItems(new ItemStack(ModItems.ingot_polymer, 2)));

			registerChem(inst, CHEM_POLYMER_BIOGAS, new GenericRecipe(CHEM_POLYMER_BIOGAS)
					.setupNamed(100, 150)
					.setIcon(ModItems.ingot_polymer)
					.inputItems(
							new OreDictStack(OreDictManager.COAL.dust(), 2),
							new OreDictStack(OreDictManager.F.dust(), 1))
					.inputFluids(new FluidStack(Fluids.BIOGAS, 1_000))
					.outputItems(new ItemStack(ModItems.ingot_polymer, 2)));
		}

		// 4. 橡胶期批量蒸汽热熔融冰/融雪
		registerChem(inst, CHEM_BULK_MELT_ICE, new GenericRecipe(CHEM_BULK_MELT_ICE)
				.setupNamed(40, 200)
				.setIcon(ItemFluidIcon.make(Fluids.WATER, 8_000))
				.inputItems(new ComparableStack(Blocks.ice, 8))
				.inputFluids(new FluidStack(Fluids.STEAM, 200))
				.outputFluids(new FluidStack(Fluids.WATER, 8_000)));

		registerChem(inst, CHEM_BULK_MELT_PACKED_ICE, new GenericRecipe(CHEM_BULK_MELT_PACKED_ICE)
				.setupNamed(40, 200)
				.setIcon(ItemFluidIcon.make(Fluids.WATER, 8_000))
				.inputItems(new ComparableStack(Blocks.packed_ice, 4))
				.inputFluids(new FluidStack(Fluids.STEAM, 200))
				.outputFluids(new FluidStack(Fluids.WATER, 8_000)));

		registerChem(inst, CHEM_BULK_MELT_SNOW, new GenericRecipe(CHEM_BULK_MELT_SNOW)
				.setupNamed(40, 200)
				.setIcon(ItemFluidIcon.make(Fluids.WATER, 4_000))
				.inputItems(new ComparableStack(Blocks.snow, 8))
				.inputFluids(new FluidStack(Fluids.STEAM, 200))
				.outputFluids(new FluidStack(Fluids.WATER, 4_000)));

		// 5. 前期蓝图研发（alt 蓝图册）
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

	private static void registerChem(ChemicalPlantRecipes inst, String id, GenericRecipe rec) {
		if(inst.recipeNameMap.containsKey(id)) return;
		inst.register(rec);
		ADDED_CHEM_IDS.add(id);
	}

	private static void uninstallStartChemRecipes() {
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

	// =========================================================================
	// Tier 3.3 工业搅拌机：橡胶期批量蒸汽热熔融冰 / 浮冰 / 雪块
	// =========================================================================

	private static final class EuropaStartMixerRecipe extends MixerRecipes.MixerRecipe {
		EuropaStartMixerRecipe(int output, int processTime, FluidStack input1, FluidStack input2, AStack solid) {
			super(output, processTime);
			if(input1 != null) this.setStack1(input1);
			if(input2 != null) this.setStack2(input2);
			if(solid != null) this.setSolid(solid);
		}
	}

	private static void installStartMixerRecipes() {
		if(MixerRecipes.recipes == null || !ADDED_MIXER.isEmpty()) return;
		List<MixerRecipes.MixerRecipe> waterList = new ArrayList<MixerRecipes.MixerRecipe>(3);
		waterList.add(new EuropaStartMixerRecipe(8_000, 40,
				new FluidStack(Fluids.STEAM, 200), null,
				new ComparableStack(Blocks.ice, 8)));
		waterList.add(new EuropaStartMixerRecipe(8_000, 40,
				new FluidStack(Fluids.STEAM, 200), null,
				new ComparableStack(Blocks.packed_ice, 4)));
		waterList.add(new EuropaStartMixerRecipe(4_000, 40,
				new FluidStack(Fluids.STEAM, 200), null,
				new ComparableStack(Blocks.snow, 8)));

		MixerRecipes.MixerRecipe[] existing = MixerRecipes.recipes.get(Fluids.WATER);
		int baseLen = (existing != null) ? existing.length : 0;
		MixerRecipes.MixerRecipe[] merged = new MixerRecipes.MixerRecipe[baseLen + waterList.size()];
		if(baseLen > 0) {
			System.arraycopy(existing, 0, merged, 0, baseLen);
		}
		for(int i = 0; i < waterList.size(); i++) {
			merged[baseLen + i] = waterList.get(i);
		}
		MixerRecipes.recipes.put(Fluids.WATER, merged);
		ADDED_MIXER.put(Fluids.WATER, waterList);
	}

	private static void uninstallStartMixerRecipes() {
		if(ADDED_MIXER.isEmpty()) return;
		if(MixerRecipes.recipes != null) {
			for(Map.Entry<FluidType, List<MixerRecipes.MixerRecipe>> e : ADDED_MIXER.entrySet()) {
				FluidType key = e.getKey();
				MixerRecipes.MixerRecipe[] current = MixerRecipes.recipes.get(key);
				if(current == null) continue;
				IdentityHashMap<MixerRecipes.MixerRecipe, Boolean> toRemove =
						new IdentityHashMap<MixerRecipes.MixerRecipe, Boolean>();
				for(MixerRecipes.MixerRecipe r : e.getValue()) {
					toRemove.put(r, Boolean.TRUE);
				}
				List<MixerRecipes.MixerRecipe> kept = new ArrayList<MixerRecipes.MixerRecipe>(current.length);
				for(MixerRecipes.MixerRecipe r : current) {
					if(!toRemove.containsKey(r)) {
						kept.add(r);
					}
				}
				if(kept.isEmpty()) {
					MixerRecipes.recipes.remove(key);
				} else {
					MixerRecipes.recipes.put(key, kept.toArray(new MixerRecipes.MixerRecipe[kept.size()]));
				}
			}
		}
		ADDED_MIXER.clear();
	}

	// =========================================================================
	// Tier 3.4 隐藏原版空气进气机 / 航天版原版通风口（仅欧罗巴失联存档内）
	// =========================================================================

	@SuppressWarnings("unchecked")
	private static void hideVanillaIntakeRecipes() {
		Set<Item> hiddenItems = new HashSet<Item>();
		if(com.hbm.blocks.ModBlocks.machine_intake != null) {
			Item intakeItem = Item.getItemFromBlock(com.hbm.blocks.ModBlocks.machine_intake);
			if(intakeItem != null) hiddenItems.add(intakeItem);
		}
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
