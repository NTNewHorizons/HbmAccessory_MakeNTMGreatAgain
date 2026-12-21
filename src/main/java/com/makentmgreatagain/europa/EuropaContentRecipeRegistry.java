package com.makentmgreatagain.europa;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.hbm.blocks.BlockEnums.EnumStoneType;
import com.hbm.inventory.FluidStack;
import com.hbm.inventory.OreDictManager;
import com.hbm.inventory.OreDictManager.DictFrame;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.RecipesCommon.OreDictStack;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.recipes.ArcFurnaceRecipes;
import com.hbm.inventory.recipes.BlastFurnaceRecipesNT;
import com.hbm.inventory.recipes.CentrifugeRecipes;
import com.hbm.inventory.recipes.ChemicalPlantRecipes;
import com.hbm.inventory.recipes.CrystallizerRecipes;
import com.hbm.inventory.recipes.ElectrolyserFluidRecipes;
import com.hbm.inventory.recipes.FractionRecipes;
import com.hbm.inventory.recipes.MixerRecipes;
import com.hbm.inventory.recipes.PrecAssRecipes;
import com.hbm.inventory.recipes.PressRecipes;
import com.hbm.inventory.recipes.PyroOvenRecipes;
import com.hbm.inventory.recipes.RefineryRecipes;
import com.hbm.inventory.recipes.RotaryFurnaceRecipes;
import com.hbm.inventory.recipes.ShredderRecipes;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import com.hbm.inventory.recipes.loader.GenericRecipes;
import com.hbm.inventory.recipes.loader.GenericRecipes.ChanceOutput;
import com.hbm.inventory.recipes.loader.GenericRecipes.ChanceOutputMulti;
import com.hbm.items.ItemEnums.EnumChunkType;
import com.hbm.items.ItemEnums.EnumTarType;
import com.hbm.items.machine.ItemCircuit.EnumCircuitType;
import com.hbm.items.machine.ItemFluidIcon;
import com.hbm.items.machine.ItemStamp.StampType;
import com.hbm.util.Tuple.Pair;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.init.ModFluids;
import com.makentmgreatagain.init.ModItems;
import com.makentmgreatagain.init.ModRecipes;
import com.makentmgreatagain.recipes.AcidOreWasherRecipes;
import com.makentmgreatagain.recipes.CentrifugeRecipe;
import com.makentmgreatagain.recipes.DistillTowerRecipes;
import com.makentmgreatagain.recipes.HybridFractionRecipes;
import com.makentmgreatagain.recipes.IndustrialFermenterRecipes;
import com.makentmgreatagain.recipes.LargeCentrifugeRecipes;
import com.makentmgreatagain.recipes.LargeChemicalFactoryRecipes;
import com.makentmgreatagain.recipes.RecipeRegistrar;
import com.makentmgreatagain.recipes.StoneBrickRecipeCompat;
import com.makentmgreatagain.recipes.VolcanicSinterRecipes;

import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

/**
 * 欧罗巴内容层（Tier 2）配方动态注册与卸载中心：
 * <ul>
 *   <li><b>航天版（NTM: Space Edition）</b>：全存档默认挂载（方便主世界开局玩家后期飞往欧罗巴后正常处理欧罗巴矿物/流体/生物并制造多用途大气采集机与可调节通风口）；</li>
 *   <li><b>非航天版（原版 HBM）</b>：仅在进入「欧罗巴失联」存档（{@code europa_lost}）时动态挂载，离开存档或切回普通存档时完整卸载并刷新 NEI，确保原版非欧罗巴存档零污染。</li>
 * </ul>
 * <p>本类不负责跳科技开局配方（生橡胶硫化、木馏油/沼气聚合物、木炭/焦炭煤粉、批量融冰/融雪、前期蓝图、HF→氟石粉），
 * 那些由 {@link EuropaSaveRecipeController} 独立控制在 Tier 3，仅 {@code europa_lost} 存档启用。</p>
 */
public final class EuropaContentRecipeRegistry {

	private static final String[] EUROPA_LCF_EXCLUSIVES = new String[] {
			"makentmgreatagain.large.seabed_double_extract",
			"makentmgreatagain.volcanic.superacid_dissolve",
			"makentmgreatagain.volcanic.starmetal_refine"
	};

	/** 所有归属 Tier 2 / Tier 3 的 GenericRecipe 配方 ID（供配方账本与旧版升级清理识别，避免在非欧罗巴存档误回滚）。 */
	private static final Set<String> KNOWN_DYNAMIC_GENERIC_IDS = new HashSet<String>();
	static {
		// Tier 3 (EuropaSaveRecipeController)
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.CHEM_BIORUBBER_VULCANIZE);
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.CHEM_HF_LIMESTONE);
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.CHEM_HF_CALCIUM);
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.CHEM_POLYMER_WOODOIL);
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.CHEM_POLYMER_BIOGAS);
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.CHEM_BULK_MELT_ICE);
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.CHEM_BULK_MELT_PACKED_ICE);
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.CHEM_BULK_MELT_SNOW);
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.CHEM_RESEARCH_ALT_BLUEPRINT);
		// Tier 2: Fluoro-oil & Eeloo air/silt & PrecAss Eel
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.CHEM_ACID_SILT_WASH);
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.CHEM_EELOO_AIR_CAPTURE);
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.CHEM_EELOO_AIR_SI_S);
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.CHEM_SIF4_SULFURIC);
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.CHEM_FLUORO_CRUDE_SEAWATER);
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.CHEM_FLUORO_CRUDE_HSO3F);
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.CHEM_FLUOROCARBON_EXTRACTANT);
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.CHEM_DESH_FLUORO_EXTRACT);
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.CHEM_NAPHTHENE_POLYMER);
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.CHEM_HEAVY_OIL_EXTRACT);
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.PRECASS_BLUEPRINTS_EEL);
		KNOWN_DYNAMIC_GENERIC_IDS.add(EuropaSaveRecipeController.PRECASS_BEIGEPRINTS_EEL);
		// Tier 2: Seawater / Exclusive ores / Wildlife / Fish XP / Seabed / Haloniter / Volcanic / RedP / SyntheticAir / Eeloo Blast
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.europa.ammonia_nitrogen");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.europa.fluorosulfuric_split");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.europa.hexachlorodisilane_silicon");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.blue_asbestos_wash");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.pyrochlore_sulfuric");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.pyrochlore_hf");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.sulfur_ray_hide_tan");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.nitrosyl_venom_split");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.centipede_venom_acid");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.silica_plate_refine");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.fluorofin_lye_wash");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.sulfur_ray_oil_press");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.reed_wood_mash");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.reed_wood_frame");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.pitcher_gland_acid");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.xpjuice.fluorofin");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.xpjuice.sulfur_ray");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.xpjuice.nitrosyl_eel");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.xpjuice.vent_chimera");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.seabed_hf_leach");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.seabed_lye_branch");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.seabed_nitric_branch");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.haloniter_water_wash");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.haloniter_hf_boost");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.synthetic_air");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.tbp_phosphoric_lighthc");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.white_phosphorus_n2");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.volcanic.leach_water");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.volcanic.fiber_wash");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.volcanic.precip_hf");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.volcanic.precip_lye");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.volcanic.chlorination");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.volcanic.white_phosphorus");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.chem.silicate_stalactite");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.blast.eeloo_sulfide_sand");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.blast.eeloo_sulfide_flux");
		KNOWN_DYNAMIC_GENERIC_IDS.add("makentmgreatagain.blast.copper_iron_matte");
	}

	private static final List<IRecipe> ADDED_CRAFTING = new ArrayList<IRecipe>();
	private static final List<Object> ADDED_SMELTING_KEYS = new ArrayList<Object>();
	private static final Set<Object> ADDED_SHREDDER_KEYS = new HashSet<Object>();
	private static final Set<String> ADDED_CHEM_IDS = new HashSet<String>();
	private static final Set<String> ADDED_PRECASS_IDS = new HashSet<String>();
	private static final Set<String> ADDED_BLAST_IDS = new HashSet<String>();
	private static final Set<FluidType> ADDED_REFINERY_KEYS = new HashSet<FluidType>();
	private static final Set<FluidType> ADDED_FRACTION_KEYS = new HashSet<FluidType>();
	private static final Set<FluidType> ADDED_ELECTROLYSER_KEYS = new HashSet<FluidType>();
	private static final Map<FluidType, List<MixerRecipes.MixerRecipe>> ADDED_MIXER =
			new HashMap<FluidType, List<MixerRecipes.MixerRecipe>>();
	private static final Set<Object> ADDED_CENTRIFUGE_KEYS = new HashSet<Object>();
	private static final List<CentrifugeRecipe> ADDED_LARGE_CENTRIFUGE = new ArrayList<CentrifugeRecipe>();
	private static final Set<Pair<AStack, StampType>> ADDED_PRESS_KEYS = new HashSet<Pair<AStack, StampType>>();
	private static final List<Pair<AStack, ArcFurnaceRecipes.ArcFurnaceRecipe>> ADDED_ARC_ENTRIES =
			new ArrayList<Pair<AStack, ArcFurnaceRecipes.ArcFurnaceRecipe>>();
	private static final Set<ComparableStack> ADDED_ARC_OCCUPIED_SOLID = new HashSet<ComparableStack>();
	private static final Set<Pair<AStack, FluidType>> ADDED_CRYSTALLIZER_KEYS = new HashSet<Pair<AStack, FluidType>>();
	private static final List<PyroOvenRecipes.PyroOvenRecipe> ADDED_PYRO = new ArrayList<PyroOvenRecipes.PyroOvenRecipe>();
	private static final List<RotaryFurnaceRecipes.RotaryFurnaceRecipe> ADDED_ROTARY =
			new ArrayList<RotaryFurnaceRecipes.RotaryFurnaceRecipe>();

	private EuropaContentRecipeRegistry() {}

	/** 判断配方 ID 是否属于动态管控的欧罗巴配方（供 RecipeLedger 避免在升级清理时误回滚）。 */
	public static boolean isDynamicEuropaRecipeId(String id) {
		return id != null && KNOWN_DYNAMIC_GENERIC_IDS.contains(id);
	}

	/** 当非航天版普通环境启动时，若旧版 config/hbmRecipes JSON 残留了欧罗巴 GenericRecipe 条目，统一摘除。 */
	public static void purgeStaleGenericRecipes() {
		purgeGenericTable(ChemicalPlantRecipes.INSTANCE);
		purgeGenericTable(PrecAssRecipes.INSTANCE);
		purgeGenericTable(BlastFurnaceRecipesNT.INSTANCE);
		for(String excl : EUROPA_LCF_EXCLUSIVES) {
			LargeChemicalFactoryRecipes.unregisterExclusive(excl);
		}
		LargeChemicalFactoryRecipes.invalidate();
	}

	@SuppressWarnings("unchecked")
	private static void purgeGenericTable(GenericRecipes table) {
		if(table == null || table.recipeNameMap == null) return;
		for(String id : KNOWN_DYNAMIC_GENERIC_IDS) {
			GenericRecipe removed = (GenericRecipe) table.recipeNameMap.remove(id);
			if(removed != null) {
				GenericRecipes.nameToRecipeGlobal.remove(id);
				table.recipeOrderedList.remove(removed);
			}
		}
	}

	/** 同步 4 张附属自定义机器表（工业酸洗洗矿机、模块化精馏塔、混合催化分馏塔、工业发酵器）。 */
	public static void syncCustomAddonTables(boolean enabled) {
		try { AcidOreWasherRecipes.setEuropaRecipesEnabled(enabled); } catch(Throwable ignored) {}
		try { DistillTowerRecipes.invalidate(); } catch(Throwable ignored) {}
		try { HybridFractionRecipes.reload(); } catch(Throwable ignored) {}
		try { IndustrialFermenterRecipes.reload(); } catch(Throwable ignored) {}
	}

	/** 挂载全部 Tier 2 欧罗巴内容配方（21 张表）。 */
	public static void installAll() {
		installCraftingRecipes();
		installSmeltingRecipes();
		installShredderRecipes();
		installChemRecipes();
		installPrecAssRecipes();
		installBlastFurnaceRecipes();
		installRefineryRecipes();
		installFractionRecipes();
		installElectrolyserFluidRecipes();
		installMixerRecipes();
		installCentrifugeRecipes();
		installPressRecipes();
		installArcFurnaceRecipes();
		installCrystallizerRecipes();
		installPyroRecipes();
		installRotaryRecipes();
		syncCustomAddonTables(true);
		try { LargeChemicalFactoryRecipes.invalidate(); } catch(Throwable ignored) {}
		try { LargeCentrifugeRecipes.invalidateVanillaCache(); } catch(Throwable ignored) {}
	}

	/** 完整卸载全部 Tier 2 欧罗巴内容配方（21 张表）。 */
	public static void uninstallAll() {
		uninstallCraftingRecipes();
		uninstallSmeltingRecipes();
		uninstallShredderRecipes();
		uninstallChemRecipes();
		uninstallPrecAssRecipes();
		uninstallBlastFurnaceRecipes();
		uninstallRefineryRecipes();
		uninstallFractionRecipes();
		uninstallElectrolyserFluidRecipes();
		uninstallMixerRecipes();
		uninstallCentrifugeRecipes();
		uninstallPressRecipes();
		uninstallArcFurnaceRecipes();
		uninstallCrystallizerRecipes();
		uninstallPyroRecipes();
		uninstallRotaryRecipes();
		syncCustomAddonTables(false);
		try { LargeChemicalFactoryRecipes.invalidate(); } catch(Throwable ignored) {}
		try { LargeCentrifugeRecipes.invalidateVanillaCache(); } catch(Throwable ignored) {}
	}

	/** 响应 HBM 配方热重载（/ntmreload）：单表清除旧追踪并按当前开关决定是否补挂。 */
	public static void onRecipesReloaded(String recipeClassName, boolean wantContent) {
		if("ShredderRecipes".equals(recipeClassName)) {
			ADDED_SHREDDER_KEYS.clear();
			if(wantContent) installShredderRecipes();
		} else if("ChemicalPlantRecipes".equals(recipeClassName)) {
			ADDED_CHEM_IDS.clear();
			if(wantContent) {
				installChemRecipes();
			} else {
				for(String excl : EUROPA_LCF_EXCLUSIVES) {
					LargeChemicalFactoryRecipes.unregisterExclusive(excl);
				}
			}
			LargeChemicalFactoryRecipes.invalidate();
		} else if("PrecAssRecipes".equals(recipeClassName)) {
			ADDED_PRECASS_IDS.clear();
			if(wantContent) installPrecAssRecipes();
		} else if("BlastFurnaceRecipesNT".equals(recipeClassName)) {
			ADDED_BLAST_IDS.clear();
			if(wantContent) installBlastFurnaceRecipes();
		} else if("RefineryRecipes".equals(recipeClassName)) {
			ADDED_REFINERY_KEYS.clear();
			if(wantContent) installRefineryRecipes();
		} else if("FractionRecipes".equals(recipeClassName)) {
			ADDED_FRACTION_KEYS.clear();
			if(wantContent) installFractionRecipes();
		} else if("ElectrolyserFluidRecipes".equals(recipeClassName)) {
			ADDED_ELECTROLYSER_KEYS.clear();
			if(wantContent) installElectrolyserFluidRecipes();
		} else if("MixerRecipes".equals(recipeClassName)) {
			ADDED_MIXER.clear();
			if(wantContent) installMixerRecipes();
		} else if("CentrifugeRecipes".equals(recipeClassName)) {
			ADDED_CENTRIFUGE_KEYS.clear();
			// LargeCentrifugeRecipes.RECIPES 不会被 HBM 重载清空，卸载旧条目防重
			removeTrackedLargeCentrifuge();
			if(wantContent) installCentrifugeRecipes();
			LargeCentrifugeRecipes.invalidateVanillaCache();
		} else if("PressRecipes".equals(recipeClassName)) {
			ADDED_PRESS_KEYS.clear();
			if(wantContent) installPressRecipes();
		} else if("ArcFurnaceRecipes".equals(recipeClassName)) {
			ADDED_ARC_ENTRIES.clear();
			ADDED_ARC_OCCUPIED_SOLID.clear();
			if(wantContent) installArcFurnaceRecipes();
		} else if("CrystallizerRecipes".equals(recipeClassName)) {
			ADDED_CRYSTALLIZER_KEYS.clear();
			if(wantContent) installCrystallizerRecipes();
		} else if("PyroOvenRecipes".equals(recipeClassName)) {
			ADDED_PYRO.clear();
			if(wantContent) installPyroRecipes();
		} else if("RotaryFurnaceRecipes".equals(recipeClassName)) {
			ADDED_ROTARY.clear();
			if(wantContent) installRotaryRecipes();
		}
	}

	/**
	 * 在 {@code SerializableRecipe.initialize()} 全表重建完成后调用（如客户端收到服务端配方同步包或 {@code /ntmreload}）。
	 * 仅重置会被 HBM 清空的那 14 张机器表的追踪集合，不动工作台/熔炉表，避免重复注册。
	 */
	public static void reapplyAfterFullInitialize(boolean wantContent) {
		ADDED_SHREDDER_KEYS.clear();
		ADDED_CHEM_IDS.clear();
		ADDED_PRECASS_IDS.clear();
		ADDED_BLAST_IDS.clear();
		ADDED_REFINERY_KEYS.clear();
		ADDED_FRACTION_KEYS.clear();
		ADDED_ELECTROLYSER_KEYS.clear();
		ADDED_MIXER.clear();
		ADDED_CENTRIFUGE_KEYS.clear();
		removeTrackedLargeCentrifuge();
		ADDED_PRESS_KEYS.clear();
		ADDED_ARC_ENTRIES.clear();
		ADDED_ARC_OCCUPIED_SOLID.clear();
		ADDED_CRYSTALLIZER_KEYS.clear();
		ADDED_PYRO.clear();
		ADDED_ROTARY.clear();

		if(wantContent) {
			installShredderRecipes();
			installChemRecipes();
			installPrecAssRecipes();
			installBlastFurnaceRecipes();
			installRefineryRecipes();
			installFractionRecipes();
			installElectrolyserFluidRecipes();
			installMixerRecipes();
			installCentrifugeRecipes();
			installPressRecipes();
			installArcFurnaceRecipes();
			installCrystallizerRecipes();
			installPyroRecipes();
			installRotaryRecipes();
		} else {
			for(String excl : EUROPA_LCF_EXCLUSIVES) {
				LargeChemicalFactoryRecipes.unregisterExclusive(excl);
			}
		}

		syncCustomAddonTables(wantContent);
		try { LargeChemicalFactoryRecipes.invalidate(); } catch(Throwable ignored) {}
		try { LargeCentrifugeRecipes.invalidateVanillaCache(); } catch(Throwable ignored) {}
	}

	// =========================================================================
	// 1. 原版工作台（装备 / 机器 / 生物产物 / Eeloo 建材）
	// =========================================================================

	@SuppressWarnings("unchecked")
	private static void installCraftingRecipes() {
		if(!ADDED_CRAFTING.isEmpty()) return;
		List<IRecipe> list = CraftingManager.getInstance().getRecipeList();
		if(list == null) return;

		IdentityHashMap<IRecipe, Boolean> before = new IdentityHashMap<IRecipe, Boolean>(list.size() + 16);
		for(IRecipe r : list) {
			before.put(r, Boolean.TRUE);
		}

		// 耐酸铅陶罐
		if(ModItems.acid_carboy != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModItems.acid_carboy, 2, ItemAcidCarboy.META_EMPTY),
					" L ",
					"BGB",
					"BLB",
					'L', "ingotLead",
					'B', Items.brick,
					'G', "blockGlass"));
		}
		// 正压空气洗涤机
		if(ModBlocks.positive_air_scrubber != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModBlocks.positive_air_scrubber, 1),
					"SGS",
					"CMC",
					"LPL",
					'S', "ingotSteel",
					'G', Blocks.iron_bars,
					'C', com.hbm.items.ModItems.coil_copper,
					'M', com.hbm.items.ModItems.motor,
					'L', "ingotLead",
					'P', "plateSteel"));
		}
		// 正压风幕发生器
		if(ModBlocks.air_curtain_emitter != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModBlocks.air_curtain_emitter, 4),
					"PPP",
					"CMC",
					"GGG",
					'P', "plateSteel",
					'C', com.hbm.items.ModItems.coil_copper,
					'M', com.hbm.items.ModItems.motor,
					'G', Blocks.iron_bars));
		}
		// 橡胶马达（多用途大气采集机前置）
		if(ModItems.motor_rubber != null && ModItems.shell_rubber != null && com.hbm.items.ModItems.motor != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModItems.motor_rubber, 1),
					" S ",
					"RMR",
					" S ",
					'S', ModItems.shell_rubber,
					'R', "ingotRubber",
					'M', com.hbm.items.ModItems.motor));
		}
		// 多用途大气采集机（航天版全存档保留，非航天版仅欧罗巴存档开放）
		if(ModBlocks.machine_selective_intake != null
				&& com.hbm.blocks.ModBlocks.steel_grate != null
				&& ModItems.motor_rubber != null
				&& ModItems.tank_rubber != null
				&& com.hbm.items.ModItems.coil_copper != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModBlocks.machine_selective_intake, 1),
					"GGG",
					"CMC",
					"RTR",
					'G', com.hbm.blocks.ModBlocks.steel_grate,
					'C', com.hbm.items.ModItems.coil_copper,
					'M', ModItems.motor_rubber,
					'R', "ingotRubber",
					'T', ModItems.tank_rubber));
		}
		// 可调节通风口（航天版全存档保留，非航天版仅欧罗巴存档开放）
		if(ModBlocks.machine_adjustable_vent != null && ModItems.tank_rubber != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModBlocks.machine_adjustable_vent, 1),
					"IGI",
					"ICI",
					"IDI",
					'I', "ingotRubber",
					'G', Blocks.iron_bars,
					'C', ModItems.tank_rubber,
					'D', Blocks.dispenser));
		}
		// PLSS 个人生命支持系统（仅在未检测到航天版原生 oxy_plss 时注册）
		if(ModItems.europa_plss != null && !ItemEuropaPLSS.hasNativeSpacePlss()) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModItems.europa_plss, 1),
					"AA",
					"TC",
					"RR",
					'A', "plateAluminum",
					'T', com.hbm.items.ModItems.tank_steel,
					'C', new ItemStack(com.hbm.items.ModItems.circuit, 1, EnumCircuitType.BASIC.ordinal()),
					'R', "ingotRubber"));
		}
		// 耐酸防腐覆层（常规 + 生态替代 2 种 + 覆层/腐蚀护甲修复）
		if(ModItems.acid_proof_coating != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					ItemAcidProofMod.createFull(),
					"RLR",
					"LSL",
					"RLR",
					'R', "ingotRubber",
					'L', "ingotLead",
					'S', "plateSteel"));
			if(ModItems.sulfur_ray_hide != null) {
				GameRegistry.addRecipe(new ShapedOreRecipe(
						ItemAcidProofMod.createFull(),
						"HLH",
						"LSL",
						"RLR",
						'H', ModItems.sulfur_ray_hide,
						'R', "ingotRubber",
						'L', "ingotLead",
						'S', "plateSteel"));
			}
			if(ModItems.centipede_chitin_plate != null) {
				GameRegistry.addRecipe(new ShapedOreRecipe(
						ItemAcidProofMod.createFull(),
						"CLC",
						"LSL",
						"CLC",
						'C', ModItems.centipede_chitin_plate,
						'L', "ingotLead",
						'S', "plateSteel"));
			}
			if(ModItems.acid_fish_membrane != null) {
				GameRegistry.addRecipe(new RecipeRepairAcidCoating());
			}
			GameRegistry.addRecipe(new RecipeRepairCorrodedArmor());
		}
		// 酸海冷光棒（4 种）
		if(ModBlocks.acid_glowstick != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModBlocks.acid_glowstick, 12),
					"S", "G", "I",
					'S', "dustSulfur", 'G', "blockGlass", 'I', "ingotIron"));
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModBlocks.acid_glowstick, 12),
					"S", "G", "I",
					'S', "dustSulfur", 'G', "paneGlass", 'I', "ingotIron"));
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModBlocks.acid_glowstick, 12),
					"S", "G", "W",
					'S', "dustSulfur", 'G', "blockGlass", 'W', "stickWood"));
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModBlocks.acid_glowstick, 12),
					"S", "G", "W",
					'S', "dustSulfur", 'G', "paneGlass", 'W', "stickWood"));
		}
		// 耐酸脚蹼：富硫软皮生态替代版（常规橡胶版在 ModRecipes 全局保留）
		if(ModItems.acid_flippers != null && ModItems.sulfur_ray_hide != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModItems.acid_flippers, 1),
					"P P", "H H", "H H",
					'P', "plateIron", 'H', ModItems.sulfur_ray_hide));
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModItems.acid_flippers, 1),
					"P P", "H H", "H H",
					'P', "plateSteel", 'H', ModItems.sulfur_ray_hide));
		}
		// 工业矿灯：酸海冷光棒替代版（常规红石版在 ModRecipes 全局保留）
		if(ModItems.miner_headlamp != null && ModBlocks.acid_glowstick != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModItems.miner_headlamp, 1),
					"PPP", "WGW", " L ",
					'P', "plateAluminum", 'W', "wireFineCopper", 'G', "paneGlass", 'L', ModBlocks.acid_glowstick));
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModItems.miner_headlamp, 1),
					"PPP", "WGW", " L ",
					'P', "plateSteel", 'W', "wireFineCopper", 'G', "paneGlass", 'L', ModBlocks.acid_glowstick));
		}
		// 欧罗巴生物掉落物手搓转换 + 海鸥驯养道具
		if(ModItems.acid_feather != null) {
			GameRegistry.addShapelessRecipe(new ItemStack(Items.feather, 1), ModItems.acid_feather);
		}
		if(ModItems.acid_black_feather != null) {
			GameRegistry.addShapelessRecipe(new ItemStack(Items.feather, 1), ModItems.acid_black_feather);
		}
		if(ModItems.phosphor_bone_cluster != null) {
			GameRegistry.addShapelessRecipe(new ItemStack(Items.dye, 4, 15), ModItems.phosphor_bone_cluster);
		}
		if(ModItems.fluor_calcium_crust != null && com.hbm.items.ModItems.fluorite != null) {
			GameRegistry.addShapelessRecipe(new ItemStack(com.hbm.items.ModItems.fluorite, 3), ModItems.fluor_calcium_crust);
		}
		if(ModItems.gull_premium_feed != null) {
			GameRegistry.addRecipe(new ShapelessOreRecipe(
					new ItemStack(ModItems.gull_premium_feed, 1),
					"dustSulfur", "dustSaltpeter", Items.bowl));
			if(com.hbm.items.ModItems.sulfur != null && com.hbm.items.ModItems.niter != null) {
				GameRegistry.addShapelessRecipe(
						new ItemStack(ModItems.gull_premium_feed, 1),
						com.hbm.items.ModItems.sulfur, com.hbm.items.ModItems.niter, Items.bowl);
			}
		}
		if(ModItems.gull_whistle != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModItems.gull_whistle, 1),
					" II", "IS ",
					'I', "ingotIron", 'S', "dustSulfur"));
			if(com.hbm.items.ModItems.sulfur != null) {
				GameRegistry.addShapedRecipe(
						new ItemStack(ModItems.gull_whistle, 1),
						" II", "IS ",
						'I', Items.iron_ingot, 'S', com.hbm.items.ModItems.sulfur);
			}
		}
		// 耐酸气垫船
		if(ModItems.acid_hoverboat != null && com.hbm.items.ModItems.motor != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModItems.acid_hoverboat, 1),
					"M M", "TLT", "RRR",
					'M', com.hbm.items.ModItems.motor,
					'T', "plateTitanium",
					'L', "plateLead",
					'R', "ingotRubber"));
		}
		// 气象探测预警仪
		if(ModItems.storm_barometer != null && com.hbm.items.ModItems.circuit != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModItems.storm_barometer, 1),
					"W W", "SGS", "SCS",
					'W', "wireFineCopper",
					'S', "plateSteel",
					'G', "paneGlass",
					'C', new ItemStack(com.hbm.items.ModItems.circuit, 1, EnumCircuitType.BASIC.ordinal())));
		}
		// 随身大气检测仪
		if(ModItems.atmosphere_detector != null && com.hbm.items.ModItems.circuit != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModItems.atmosphere_detector, 1),
					" W ", "SGS", "RCR",
					'W', "wireFineCopper",
					'S', "plateSteel",
					'G', "paneGlass",
					'R', "dustRedstone",
					'C', new ItemStack(com.hbm.items.ModItems.circuit, 1, EnumCircuitType.BASIC.ordinal())));
		}
		// Eeloo 岩石衍生建筑方块（石砖由 Eeloo 圆石直接合成，已移除圆石烧岩石）
		if(ModBlocks.eeloo_rock != null && ModBlocks.eeloo_cobblestone != null) {
			GameRegistry.addShapedRecipe(new ItemStack(ModBlocks.eeloo_stone_bricks, 4),
					"SS", "SS", 'S', ModBlocks.eeloo_cobblestone);
			GameRegistry.addShapedRecipe(new ItemStack(ModBlocks.eeloo_chiseled_stone_bricks, 1),
					"S", "S", 'S', ModBlocks.eeloo_stone_bricks_slab);
			GameRegistry.addShapedRecipe(new ItemStack(ModBlocks.eeloo_rock_slab, 6),
					"SSS", 'S', ModBlocks.eeloo_rock);
			GameRegistry.addShapedRecipe(new ItemStack(ModBlocks.eeloo_cobblestone_slab, 6),
					"SSS", 'S', ModBlocks.eeloo_cobblestone);
			GameRegistry.addShapedRecipe(new ItemStack(ModBlocks.eeloo_stone_bricks_slab, 6),
					"SSS", 'S', ModBlocks.eeloo_stone_bricks);
			GameRegistry.addShapedRecipe(new ItemStack(ModBlocks.eeloo_rock_stairs, 4),
					"S  ", "SS ", "SSS", 'S', ModBlocks.eeloo_rock);
			GameRegistry.addShapedRecipe(new ItemStack(ModBlocks.eeloo_cobblestone_stairs, 4),
					"S  ", "SS ", "SSS", 'S', ModBlocks.eeloo_cobblestone);
			GameRegistry.addShapedRecipe(new ItemStack(ModBlocks.eeloo_stone_bricks_stairs, 4),
					"S  ", "SS ", "SSS", 'S', ModBlocks.eeloo_stone_bricks);
			GameRegistry.addShapedRecipe(new ItemStack(ModBlocks.eeloo_cobblestone_wall, 6),
					"SSS", "SSS", 'S', ModBlocks.eeloo_cobblestone);
		}

		for(IRecipe r : list) {
			if(!before.containsKey(r)) {
				ADDED_CRAFTING.add(r);
			}
		}
	}

	@SuppressWarnings("unchecked")
	private static void uninstallCraftingRecipes() {
		if(ADDED_CRAFTING.isEmpty()) return;
		List<IRecipe> list = CraftingManager.getInstance().getRecipeList();
		if(list != null) {
			IdentityHashMap<IRecipe, Boolean> toRemove = new IdentityHashMap<IRecipe, Boolean>(ADDED_CRAFTING.size());
			for(IRecipe r : ADDED_CRAFTING) {
				toRemove.put(r, Boolean.TRUE);
			}
			Iterator<IRecipe> it = list.iterator();
			while(it.hasNext()) {
				if(toRemove.containsKey(it.next())) {
					it.remove();
				}
			}
		}
		ADDED_CRAFTING.clear();
	}

	// =========================================================================
	// 2. 原版熔炉（欧罗巴鱼肉 / 甲片 / Eeloo 矿石 / 蓝石棉 / 烧绿石 / Eeloo 白钨矿）
	// =========================================================================

	@SuppressWarnings("unchecked")
	private static void installSmeltingRecipes() {
		if(!ADDED_SMELTING_KEYS.isEmpty()) return;
		Map<Object, Object> smelting = FurnaceRecipes.smelting().getSmeltingList();
		if(smelting == null) return;

		IdentityHashMap<Object, Boolean> before = new IdentityHashMap<Object, Boolean>(smelting.size() + 32);
		for(Object k : smelting.keySet()) {
			before.put(k, Boolean.TRUE);
		}

		if(ModItems.acid_fish_raw != null && ModItems.acid_fish_cooked != null) {
			GameRegistry.addSmelting(ModItems.acid_fish_raw, new ItemStack(ModItems.acid_fish_cooked, 1), 0.35F);
		}
		if(ModItems.silica_carapace_plate != null && com.hbm.items.ModItems.ingot_silicon != null) {
			GameRegistry.addSmelting(ModItems.silica_carapace_plate, new ItemStack(com.hbm.items.ModItems.ingot_silicon, 2), 0.7F);
		}
		if(ModItems.detoxed_eel_cutlet != null && ModItems.seared_abyssal_eel != null) {
			GameRegistry.addSmelting(ModItems.detoxed_eel_cutlet, new ItemStack(ModItems.seared_abyssal_eel, 1), 0.55F);
		}
		if(ModBlocks.eeloo_hbm_ore != null) {
			GameRegistry.addSmelting(new ItemStack(ModBlocks.eeloo_hbm_ore, 1, BlockEelooHbmOres.META_COPPER),
					new ItemStack(com.hbm.items.ModItems.ingot_copper), 2.5F);
			GameRegistry.addSmelting(new ItemStack(ModBlocks.eeloo_hbm_ore, 1, BlockEelooHbmOres.META_ALUMINIUM),
					DictFrame.fromOne(com.hbm.items.ModItems.chunk_ore, EnumChunkType.CRYOLITE, 1), 2.5F);
			GameRegistry.addSmelting(new ItemStack(ModBlocks.eeloo_hbm_ore, 1, BlockEelooHbmOres.META_LEAD),
					new ItemStack(com.hbm.items.ModItems.ingot_lead), 3.0F);
			GameRegistry.addSmelting(new ItemStack(ModBlocks.eeloo_hbm_ore, 1, BlockEelooHbmOres.META_TITANIUM),
					new ItemStack(com.hbm.items.ModItems.ingot_titanium), 3.0F);
			GameRegistry.addSmelting(new ItemStack(ModBlocks.eeloo_hbm_ore, 1, BlockEelooHbmOres.META_TUNGSTEN),
					new ItemStack(com.hbm.items.ModItems.ingot_tungsten), 6.0F);
			GameRegistry.addSmelting(new ItemStack(ModBlocks.eeloo_hbm_ore, 1, BlockEelooHbmOres.META_URANIUM),
					new ItemStack(com.hbm.items.ModItems.ingot_uranium), 6.0F);
			GameRegistry.addSmelting(new ItemStack(ModBlocks.eeloo_hbm_ore, 1, BlockEelooHbmOres.META_THORIUM),
					new ItemStack(com.hbm.items.ModItems.ingot_th232), 3.0F);
			GameRegistry.addSmelting(new ItemStack(ModBlocks.eeloo_hbm_ore, 1, BlockEelooHbmOres.META_BERYLLIUM),
					new ItemStack(com.hbm.items.ModItems.ingot_beryllium), 2.0F);
			GameRegistry.addSmelting(new ItemStack(ModBlocks.eeloo_hbm_ore, 1, BlockEelooHbmOres.META_COBALT),
					new ItemStack(com.hbm.items.ModItems.ingot_cobalt), 2.0F);
		}
		if(ModBlocks.ore_blue_asbestos != null && com.hbm.items.ModItems.powder_asbestos != null) {
			GameRegistry.addSmelting(ModBlocks.ore_blue_asbestos,
					new ItemStack(com.hbm.items.ModItems.powder_asbestos, 2), 0.7F);
		}
		if(ModBlocks.ore_pyrochlore != null) {
			GameRegistry.addSmelting(ModBlocks.ore_pyrochlore,
					new ItemStack(Items.glowstone_dust, 4), 1.0F);
		}
		if(ModBlocks.ore_scheelite_eeloo != null && com.hbm.items.ModItems.nothing != null) {
			GameRegistry.addSmelting(ModBlocks.ore_scheelite_eeloo,
					new ItemStack(com.hbm.items.ModItems.nothing, 1), 0.0F);
		}
		if(ModBlocks.ore_refractory_gold_eeloo != null) {
			GameRegistry.addSmelting(ModBlocks.ore_refractory_gold_eeloo,
					new ItemStack(Items.gold_nugget, 1), 0.1F);
		}

		for(Object k : smelting.keySet()) {
			if(!before.containsKey(k)) {
				ADDED_SMELTING_KEYS.add(k);
			}
		}
	}

	@SuppressWarnings("unchecked")
	private static void uninstallSmeltingRecipes() {
		if(ADDED_SMELTING_KEYS.isEmpty()) return;
		Map<Object, Object> smelting = FurnaceRecipes.smelting().getSmeltingList();
		if(smelting != null) {
			for(Object k : ADDED_SMELTING_KEYS) {
				smelting.remove(k);
			}
		}
		ADDED_SMELTING_KEYS.clear();
	}

	// =========================================================================
	// 3. 粉碎机（欧罗巴矿石 / 火山凝晶 / Eeloo 石料 / 原生生物与植物 / 核蚀海床岩 / 卤硝岩）
	// =========================================================================

	private static void installShredderRecipes() {
		if(ShredderRecipes.shredderRecipes == null) return;
		Set<Object> before = new HashSet<Object>(ShredderRecipes.shredderRecipes.keySet());

		if(ModBlocks.eeloo_hbm_ore != null && com.hbm.items.ModItems.powder_desh_mix != null) {
			ShredderRecipes.setRecipe(
					new ComparableStack(ModBlocks.eeloo_hbm_ore, 1, BlockEelooHbmOres.META_RARE),
					new ItemStack(com.hbm.items.ModItems.powder_desh_mix, 1));
		}
		if(ModBlocks.ore_scheelite_eeloo != null && ModItems.powder_scheelite != null) {
			ShredderRecipes.setRecipe(ModBlocks.ore_scheelite_eeloo, new ItemStack(ModItems.powder_scheelite, 2));
		}
		ModRecipes.addEuropaExclusiveShredderRecipes();
		VolcanicSinterRecipes.addShredderRecipes();
		StoneBrickRecipeCompat.patchShredderRecipes();
		ModRecipes.addEuropaWildlifeShredderRecipes();
		ModRecipes.addSeabedHydrometShredderRecipe();
		ModRecipes.addHaloniterShredderRecipe();

		for(Object k : ShredderRecipes.shredderRecipes.keySet()) {
			if(!before.contains(k)) {
				ADDED_SHREDDER_KEYS.add(k);
			}
		}
		ShredderRecipes.neiShredderRecipes = null;
	}

	private static void uninstallShredderRecipes() {
		if(ADDED_SHREDDER_KEYS.isEmpty()) return;
		if(ShredderRecipes.shredderRecipes != null) {
			for(Object k : ADDED_SHREDDER_KEYS) {
				ShredderRecipes.shredderRecipes.remove(k);
			}
		}
		ADDED_SHREDDER_KEYS.clear();
		ShredderRecipes.neiShredderRecipes = null;
	}

	// =========================================================================
	// 4. 化工厂 + 大型催化化工厂专属（氟油链 / Eeloo 大气 / 酸海 / 独占矿 / 生物 / 核蚀 / 卤硝 / 火山 / 液氮）
	// =========================================================================

	private static void installChemRecipes() {
		ChemicalPlantRecipes inst = ChemicalPlantRecipes.INSTANCE;
		if(inst == null) return;
		Set<String> before = new HashSet<String>(inst.recipeNameMap.keySet());

		installFluoroOilAndEelooAirChem(inst);
		installEuropaRedPhosphorusExtras(inst);
		ModRecipes.addEuropaSeawaterChemRecipes();
		ModRecipes.addEuropaExclusiveChemicalRecipes();
		ModRecipes.addEuropaWildlifeChemicalRecipes();
		ModRecipes.addEuropaFishXPJuiceChemicalRecipes();
		ModRecipes.addSeabedHydrometChemicalRecipes();
		ModRecipes.addHaloniterChemicalRecipes();
		ModRecipes.addSyntheticAirChemicalRecipe();
		VolcanicSinterRecipes.addChemicalPlantRecipes();

		for(String id : inst.recipeNameMap.keySet()) {
			if(!before.contains(id)) {
				ADDED_CHEM_IDS.add(id);
			}
		}
	}

	private static void installFluoroOilAndEelooAirChem(ChemicalPlantRecipes inst) {
		FluidType eelooAir = fluidOrNone(ModFluids.EELOO_AIR);
		FluidType sif4 = fluidOrNone(ModFluids.SILICON_TETRAFLUORIDE);
		FluidType hf = fluidOrNone(ModFluids.HYDROFLUORIC_ACID);
		FluidType fluoroCrude = fluidOrNone(ModFluids.FLUORO_CRUDE);
		FluidType acidSea = fluidOrNone(ModFluids.ACID_NUCLEAR_SEAWATER);
		FluidType hso3f = fluidOrNone(ModFluids.FLUOROSULFURIC_ACID);
		FluidType fNaphtha = fluidOrNone(ModFluids.FLUORO_NAPHTHA);
		FluidType lightHc = fluidOrNone(ModFluids.LIGHT_HC_FRACTION);
		FluidType naphthene = fluidOrNone(ModFluids.NAPHTHENE_FRACTION);
		FluidType heavyOil = fluidOrNone(ModFluids.RESINOUS_HEAVY_OIL);
		FluidType extractant = fluidOrNone(ModFluids.FLUOROCARBON_EXTRACTANT);

		if(ModBlocks.acid_silt != null && !inst.recipeNameMap.containsKey(EuropaSaveRecipeController.CHEM_ACID_SILT_WASH)) {
			inst.register(new GenericRecipe(EuropaSaveRecipeController.CHEM_ACID_SILT_WASH)
					.setupNamed(80, 150)
					.setIcon(Blocks.sand)
					.inputItems(new ComparableStack(ModBlocks.acid_silt, 1))
					.inputFluids(new FluidStack(Fluids.LYE, 500))
					.outputItems(new ItemStack(Blocks.sand, 2))
					.outputFluids(new FluidStack(Fluids.WATER, 1_000)));
		}
		if(eelooAir != Fluids.NONE && com.hbm.items.ModItems.fluorite != null
				&& com.hbm.items.ModItems.powder_limestone != null && com.hbm.items.ModItems.powder_calcium != null
				&& !inst.recipeNameMap.containsKey(EuropaSaveRecipeController.CHEM_EELOO_AIR_CAPTURE)) {
			inst.register(new GenericRecipe(EuropaSaveRecipeController.CHEM_EELOO_AIR_CAPTURE)
					.setupNamed(100, 150)
					.setIcon(com.hbm.items.ModItems.fluorite)
					.inputItems(new ComparableStack(com.hbm.items.ModItems.powder_limestone, 2))
					.inputFluids(
							new FluidStack(eelooAir, 1_000),
							new FluidStack(Fluids.WATER, 500))
					.outputItems(
							new ItemStack(com.hbm.items.ModItems.fluorite, 1),
							new ItemStack(com.hbm.items.ModItems.powder_calcium, 1))
					.outputFluids(new FluidStack(Fluids.CARBONDIOXIDE, 500)));
		}
		if(eelooAir != Fluids.NONE && com.hbm.items.ModItems.nugget_silicon != null
				&& com.hbm.items.ModItems.sulfur != null
				&& !inst.recipeNameMap.containsKey(EuropaSaveRecipeController.CHEM_EELOO_AIR_SI_S)) {
			inst.register(new GenericRecipe(EuropaSaveRecipeController.CHEM_EELOO_AIR_SI_S)
					.setupNamed(160, 300)
					.setIcon(com.hbm.items.ModItems.nugget_silicon)
					.inputItems(new OreDictStack(OreDictManager.COAL.dust(), 1))
					.inputFluids(new FluidStack(eelooAir, 4_000))
					.outputItems(
							new ItemStack(com.hbm.items.ModItems.nugget_silicon, 6),
							new ItemStack(com.hbm.items.ModItems.sulfur, 1)));
		}
		if(sif4 != Fluids.NONE && hf != Fluids.NONE && com.hbm.items.ModItems.ingot_silicon != null
				&& !inst.recipeNameMap.containsKey(EuropaSaveRecipeController.CHEM_SIF4_SULFURIC)) {
			inst.register(new GenericRecipe(EuropaSaveRecipeController.CHEM_SIF4_SULFURIC)
					.setupNamed(120, 250)
					.setIcon(com.hbm.items.ModItems.ingot_silicon)
					.inputFluids(
							new FluidStack(sif4, 1_000),
							new FluidStack(Fluids.SULFURIC_ACID, 1_000),
							new FluidStack(Fluids.HYDROGEN, 500))
					.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_silicon, 1))
					.outputFluids(new FluidStack(hf, 1_500)));
		}
		if(fluoroCrude != Fluids.NONE && ModBlocks.acid_silt != null) {
			if(acidSea != Fluids.NONE && !inst.recipeNameMap.containsKey(EuropaSaveRecipeController.CHEM_FLUORO_CRUDE_SEAWATER)) {
				inst.register(new GenericRecipe(EuropaSaveRecipeController.CHEM_FLUORO_CRUDE_SEAWATER)
						.setupNamed(100, 150)
						.setIcon(ItemFluidIcon.make(fluoroCrude, 500))
						.inputItems(new ComparableStack(ModBlocks.acid_silt, 1))
						.inputFluids(
								new FluidStack(Fluids.WOODOIL, 500),
								new FluidStack(acidSea, 500))
						.outputFluids(new FluidStack(fluoroCrude, 500)));
			}
			if(hso3f != Fluids.NONE && !inst.recipeNameMap.containsKey(EuropaSaveRecipeController.CHEM_FLUORO_CRUDE_HSO3F)) {
				inst.register(new GenericRecipe(EuropaSaveRecipeController.CHEM_FLUORO_CRUDE_HSO3F)
						.setupNamed(100, 200)
						.setIcon(ItemFluidIcon.make(fluoroCrude, 700))
						.inputItems(new ComparableStack(ModBlocks.acid_silt, 1))
						.inputFluids(
								new FluidStack(Fluids.WOODOIL, 500),
								new FluidStack(hso3f, 300))
						.outputFluids(new FluidStack(fluoroCrude, 700)));
			}
		}
		if(fNaphtha != Fluids.NONE && lightHc != Fluids.NONE && extractant != Fluids.NONE
				&& !inst.recipeNameMap.containsKey(EuropaSaveRecipeController.CHEM_FLUOROCARBON_EXTRACTANT)) {
			inst.register(new GenericRecipe(EuropaSaveRecipeController.CHEM_FLUOROCARBON_EXTRACTANT)
					.setupNamed(60, 150)
					.setIcon(ItemFluidIcon.make(extractant, 300))
					.inputFluids(
							new FluidStack(fNaphtha, 200),
							new FluidStack(lightHc, 150))
					.outputFluids(new FluidStack(extractant, 300)));
		}
		if(extractant != Fluids.NONE && lightHc != Fluids.NONE
				&& com.hbm.items.ModItems.powder_desh_mix != null && com.hbm.items.ModItems.ingot_desh != null
				&& !inst.recipeNameMap.containsKey(EuropaSaveRecipeController.CHEM_DESH_FLUORO_EXTRACT)) {
			inst.register(new GenericRecipe(EuropaSaveRecipeController.CHEM_DESH_FLUORO_EXTRACT)
					.setupNamed(100, 250)
					.setIcon(com.hbm.items.ModItems.ingot_desh)
					.inputItems(new ComparableStack(com.hbm.items.ModItems.powder_desh_mix, 1))
					.inputFluids(
							new FluidStack(extractant, 300),
							new FluidStack(Fluids.MERCURY, 200))
					.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_desh, 1))
					.outputFluids(new FluidStack(lightHc, 100)));
		}
		if(naphthene != Fluids.NONE && com.hbm.items.ModItems.ingot_polymer != null
				&& !inst.recipeNameMap.containsKey(EuropaSaveRecipeController.CHEM_NAPHTHENE_POLYMER)) {
			inst.register(new GenericRecipe(EuropaSaveRecipeController.CHEM_NAPHTHENE_POLYMER)
					.setupNamed(100, 200)
					.setIcon(com.hbm.items.ModItems.ingot_polymer)
					.inputItems(new OreDictStack(OreDictManager.COAL.dust(), 2))
					.inputFluids(new FluidStack(naphthene, 1_600))
					.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_polymer, 3)));
		}
		if(heavyOil != Fluids.NONE && lightHc != Fluids.NONE && naphthene != Fluids.NONE
				&& !inst.recipeNameMap.containsKey(EuropaSaveRecipeController.CHEM_HEAVY_OIL_EXTRACT)) {
			inst.register(new GenericRecipe(EuropaSaveRecipeController.CHEM_HEAVY_OIL_EXTRACT)
					.setupNamed(80, 200)
					.setIcon(ItemFluidIcon.make(naphthene, 300))
					.inputFluids(
							new FluidStack(heavyOil, 500),
							new FluidStack(lightHc, 250))
					.outputFluids(
							new FluidStack(naphthene, 300),
							new FluidStack(lightHc, 200)));
		}
	}

	private static void installEuropaRedPhosphorusExtras(ChemicalPlantRecipes inst) {
		FluidType h3po4 = fluidOrNone(ModFluids.PHOSPHORIC_ACID);
		FluidType tbpKero = fluidOrNone(ModFluids.TBP_KERO);
		FluidType lightHc = fluidOrNone(ModFluids.LIGHT_HC_FRACTION);
		FluidType nitrogen = fluidOrNone(ModFluids.NITROGEN);

		// 轻烃馏分无油版磷酸酯化高产 TBP
		if(h3po4 != Fluids.NONE && tbpKero != Fluids.NONE && lightHc != Fluids.NONE
				&& Fluids.ETHANOL != null && Fluids.WATER != null
				&& !inst.recipeNameMap.containsKey("makentmgreatagain.chem.tbp_phosphoric_lighthc")) {
			RecipeRegistrar.add(inst, new GenericRecipe("makentmgreatagain.chem.tbp_phosphoric_lighthc")
					.setupNamed(150, 600L)
					.setIcon(ItemFluidIcon.make(tbpKero, 2_000))
					.inputFluids(
							new FluidStack(h3po4, 500),
							new FluidStack(lightHc, 1_000),
							new FluidStack(Fluids.ETHANOL, 1_000))
					.outputFluids(
							new FluidStack(tbpKero, 2_000),
							new FluidStack(Fluids.WATER, 500)));
		}

		// 红磷液氮气封热转白磷
		if(com.hbm.items.ModItems.ingot_phosphorus != null && nitrogen != Fluids.NONE
				&& !inst.recipeNameMap.containsKey("makentmgreatagain.chem.white_phosphorus_n2")) {
			RecipeRegistrar.add(inst, new GenericRecipe("makentmgreatagain.chem.white_phosphorus_n2")
					.setupNamed(80, 400L)
					.setIcon(com.hbm.items.ModItems.ingot_phosphorus)
					.inputItems(new OreDictStack(OreDictManager.P_RED.dust(), 4))
					.inputFluids(new FluidStack(nitrogen, 200))
					.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_phosphorus, 2)));
		}
	}

	private static void uninstallChemRecipes() {
		ChemicalPlantRecipes inst = ChemicalPlantRecipes.INSTANCE;
		if(inst != null && !ADDED_CHEM_IDS.isEmpty()) {
			for(String id : ADDED_CHEM_IDS) {
				GenericRecipe removed = inst.recipeNameMap.remove(id);
				GenericRecipes.nameToRecipeGlobal.remove(id);
				if(removed != null) {
					inst.recipeOrderedList.remove(removed);
				}
			}
		}
		ADDED_CHEM_IDS.clear();
		for(String excl : EUROPA_LCF_EXCLUSIVES) {
			LargeChemicalFactoryRecipes.unregisterExclusive(excl);
		}
		LargeChemicalFactoryRecipes.invalidate();
	}

	// =========================================================================
	// 5. 精密装配机（深渊毒鳗蓝图册）
	// =========================================================================

	private static void installPrecAssRecipes() {
		PrecAssRecipes inst = PrecAssRecipes.INSTANCE;
		if(inst == null || com.hbm.items.ModItems.blueprint_folder == null) return;
		Item eel = ModItems.europa_whole_nitrosyl_eel;
		if(eel == null) return;

		int min = 1_200;
		if(!inst.recipeNameMap.containsKey(EuropaSaveRecipeController.PRECASS_BLUEPRINTS_EEL)) {
			inst.register(new GenericRecipe(EuropaSaveRecipeController.PRECASS_BLUEPRINTS_EEL)
					.setupNamed(5 * min, 20_000L)
					.setIcon(com.hbm.items.ModItems.blueprint_folder, 0)
					.inputItems(
							new ComparableStack(Items.paper, 16),
							new OreDictStack(OreDictManager.KEY_BLUE, 16),
							new ComparableStack(eel, 4))
					.outputItems(new ChanceOutputMulti(
							new ChanceOutput(new ItemStack(com.hbm.items.ModItems.blueprint_folder, 1, 0), 10),
							new ChanceOutput(new ItemStack(Items.paper, 16, 0), 90))));
			ADDED_PRECASS_IDS.add(EuropaSaveRecipeController.PRECASS_BLUEPRINTS_EEL);
		}
		if(!inst.recipeNameMap.containsKey(EuropaSaveRecipeController.PRECASS_BEIGEPRINTS_EEL)) {
			inst.register(new GenericRecipe(EuropaSaveRecipeController.PRECASS_BEIGEPRINTS_EEL)
					.setupNamed(5 * min, 50_000L)
					.setIcon(com.hbm.items.ModItems.blueprint_folder, 1)
					.inputItems(
							new ComparableStack(Items.paper, 24),
							new OreDictStack(OreDictManager.CINNABAR.gem(), 24),
							new ComparableStack(eel, 8))
					.outputItems(new ChanceOutputMulti(
							new ChanceOutput(new ItemStack(com.hbm.items.ModItems.blueprint_folder, 1, 1), 5),
							new ChanceOutput(new ItemStack(Items.paper, 24, 0), 95))));
			ADDED_PRECASS_IDS.add(EuropaSaveRecipeController.PRECASS_BEIGEPRINTS_EEL);
		}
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
	// 6. 高炉（Eeloo 硫化精矿 & 铜铁冰铜渣）
	// =========================================================================

	private static void installBlastFurnaceRecipes() {
		BlastFurnaceRecipesNT inst = BlastFurnaceRecipesNT.INSTANCE;
		if(inst == null) return;
		Set<String> before = new HashSet<String>(inst.recipeNameMap.keySet());
		ModRecipes.addEelooSulfideBlastRecipes();
		for(String id : inst.recipeNameMap.keySet()) {
			if(!before.contains(id)) {
				ADDED_BLAST_IDS.add(id);
			}
		}
	}

	private static void uninstallBlastFurnaceRecipes() {
		if(ADDED_BLAST_IDS.isEmpty()) return;
		BlastFurnaceRecipesNT inst = BlastFurnaceRecipesNT.INSTANCE;
		if(inst != null) {
			for(String id : ADDED_BLAST_IDS) {
				GenericRecipe removed = inst.recipeNameMap.remove(id);
				GenericRecipes.nameToRecipeGlobal.remove(id);
				if(removed != null) {
					inst.recipeOrderedList.remove(removed);
				}
			}
		}
		ADDED_BLAST_IDS.clear();
	}

	// =========================================================================
	// 7. 炼油厂（热氟质原油）
	// =========================================================================

	@SuppressWarnings("unchecked")
	private static Map<FluidType, Object> getRefineryRecipeMap() {
		try {
			Field f = RefineryRecipes.class.getDeclaredField("recipes");
			f.setAccessible(true);
			return (Map<FluidType, Object>) f.get(null);
		} catch(Throwable ex) {
			MakeNTMGreatAgain.LOG.error("[EuropaContent] Failed to access RefineryRecipes.recipes", ex);
			return null;
		}
	}

	private static void installRefineryRecipes() {
		FluidType hotCrude = fluidOrNone(ModFluids.HOT_FLUORO_CRUDE);
		FluidType fNaphtha = fluidOrNone(ModFluids.FLUORO_NAPHTHA);
		FluidType lightHc = fluidOrNone(ModFluids.LIGHT_HC_FRACTION);
		FluidType naphthene = fluidOrNone(ModFluids.NAPHTHENE_FRACTION);
		FluidType heavyOil = fluidOrNone(ModFluids.RESINOUS_HEAVY_OIL);
		if(hotCrude == Fluids.NONE || fNaphtha == Fluids.NONE || lightHc == Fluids.NONE
				|| naphthene == Fluids.NONE || heavyOil == Fluids.NONE) return;

		Map<FluidType, Object> map = getRefineryRecipeMap();
		if(map == null || map.containsKey(hotCrude)) return;

		try {
			Class<?> entry = Class.forName("com.hbm.inventory.recipes.RefineryRecipes$RefineryRecipe");
			Constructor<?> ctor = entry.getConstructors()[0];
			ItemStack solidByproduct = (com.hbm.items.ModItems.oil_tar != null)
					? DictFrame.fromOne(com.hbm.items.ModItems.oil_tar, EnumTarType.CRUDE)
					: new ItemStack(com.hbm.items.ModItems.sulfur, 1);
			Object rec = ctor.newInstance(
					new FluidStack(fNaphtha, 40),
					new FluidStack(lightHc, 30),
					new FluidStack(naphthene, 20),
					new FluidStack(heavyOil, 10),
					solidByproduct);
			map.put(hotCrude, rec);
			ADDED_REFINERY_KEYS.add(hotCrude);
		} catch(Throwable ex) {
			MakeNTMGreatAgain.LOG.error("[EuropaContent] Failed to register fluoro crude refinery recipe", ex);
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
	// 8. 分馏塔（含氟石脑油 + 欧罗巴酸雨两步分馏）
	// =========================================================================

	private static void installFractionRecipes() {
		if(FractionRecipes.fractions == null) return;
		Set<FluidType> before = new HashSet<FluidType>(FractionRecipes.fractions.keySet());

		FluidType fNaphtha = fluidOrNone(ModFluids.FLUORO_NAPHTHA);
		FluidType naphthene = fluidOrNone(ModFluids.NAPHTHENE_FRACTION);
		FluidType lightHc = fluidOrNone(ModFluids.LIGHT_HC_FRACTION);
		if(fNaphtha != Fluids.NONE && naphthene != Fluids.NONE && lightHc != Fluids.NONE
				&& !FractionRecipes.fractions.containsKey(fNaphtha)) {
			FractionRecipes.fractions.put(fNaphtha, new Pair<FluidStack, FluidStack>(
					new FluidStack(naphthene, 40),
					new FluidStack(lightHc, 60)));
		}
		ModRecipes.addEuropaAcidRainFractionRecipes();

		for(FluidType key : FractionRecipes.fractions.keySet()) {
			if(!before.contains(key)) {
				ADDED_FRACTION_KEYS.add(key);
			}
		}
	}

	private static void uninstallFractionRecipes() {
		if(ADDED_FRACTION_KEYS.isEmpty()) return;
		if(FractionRecipes.fractions != null) {
			for(FluidType key : ADDED_FRACTION_KEYS) {
				FractionRecipes.fractions.remove(key);
			}
		}
		ADDED_FRACTION_KEYS.clear();
	}

	// =========================================================================
	// 9. 流体电解机（核海水/硫酰氯/氟磺酸 + 欧罗巴酸雨两步电解）
	// =========================================================================

	private static void installElectrolyserFluidRecipes() {
		if(ElectrolyserFluidRecipes.recipes == null) return;
		Set<FluidType> before = new HashSet<FluidType>(ElectrolyserFluidRecipes.recipes.keySet());
		ModRecipes.addEuropaSeawaterElectrolyserRecipes();
		ModRecipes.addEuropaAcidRainElectrolyserRecipes();
		for(FluidType key : ElectrolyserFluidRecipes.recipes.keySet()) {
			if(!before.contains(key)) {
				ADDED_ELECTROLYSER_KEYS.add(key);
			}
		}
	}

	private static void uninstallElectrolyserFluidRecipes() {
		if(ADDED_ELECTROLYSER_KEYS.isEmpty()) return;
		if(ElectrolyserFluidRecipes.recipes != null) {
			for(FluidType key : ADDED_ELECTROLYSER_KEYS) {
				ElectrolyserFluidRecipes.recipes.remove(key);
			}
		}
		ADDED_ELECTROLYSER_KEYS.clear();
	}

	// =========================================================================
	// 10. 工业搅拌机（氟质原油 2 条 + 四鱼经验汁 4 条 + 液氮人工压缩空气 1 条）
	// =========================================================================

	private static final class EuropaContentMixerRecipe extends MixerRecipes.MixerRecipe {
		EuropaContentMixerRecipe(int output, int processTime, FluidStack input1, FluidStack input2, AStack solid) {
			super(output, processTime);
			if(input1 != null) this.setStack1(input1);
			if(input2 != null) this.setStack2(input2);
			if(solid != null) this.setSolid(solid);
		}
	}

	private static void installMixerRecipes() {
		if(MixerRecipes.recipes == null) return;
		Map<FluidType, IdentityHashMap<MixerRecipes.MixerRecipe, Boolean>> before =
				new HashMap<FluidType, IdentityHashMap<MixerRecipes.MixerRecipe, Boolean>>();
		for(Map.Entry<FluidType, MixerRecipes.MixerRecipe[]> e : MixerRecipes.recipes.entrySet()) {
			IdentityHashMap<MixerRecipes.MixerRecipe, Boolean> set = new IdentityHashMap<MixerRecipes.MixerRecipe, Boolean>();
			if(e.getValue() != null) {
				for(MixerRecipes.MixerRecipe r : e.getValue()) {
					set.put(r, Boolean.TRUE);
				}
			}
			before.put(e.getKey(), set);
		}

		// 氟质原油缩合（酸腐核海水 / 氟磺酸）
		FluidType fluoroCrude = fluidOrNone(ModFluids.FLUORO_CRUDE);
		FluidType acidSea = fluidOrNone(ModFluids.ACID_NUCLEAR_SEAWATER);
		FluidType hso3f = fluidOrNone(ModFluids.FLUOROSULFURIC_ACID);
		if(fluoroCrude != Fluids.NONE && ModBlocks.acid_silt != null) {
			List<MixerRecipes.MixerRecipe> toAdd = new ArrayList<MixerRecipes.MixerRecipe>();
			if(acidSea != Fluids.NONE) {
				toAdd.add(new EuropaContentMixerRecipe(500, 80,
						new FluidStack(Fluids.WOODOIL, 500),
						new FluidStack(acidSea, 500),
						new ComparableStack(ModBlocks.acid_silt, 1)));
			}
			if(hso3f != Fluids.NONE) {
				toAdd.add(new EuropaContentMixerRecipe(700, 80,
						new FluidStack(Fluids.WOODOIL, 500),
						new FluidStack(hso3f, 300),
						new ComparableStack(ModBlocks.acid_silt, 1)));
			}
			if(!toAdd.isEmpty()) {
				appendMixerList(fluoroCrude, toAdd);
			}
		}

		ModRecipes.addEuropaFishXPJuiceMixerRecipes();
		ModRecipes.addSyntheticAirMixerRecipe();

		for(Map.Entry<FluidType, MixerRecipes.MixerRecipe[]> e : MixerRecipes.recipes.entrySet()) {
			MixerRecipes.MixerRecipe[] arr = e.getValue();
			if(arr == null) continue;
			IdentityHashMap<MixerRecipes.MixerRecipe, Boolean> oldSet = before.get(e.getKey());
			for(MixerRecipes.MixerRecipe r : arr) {
				if(oldSet == null || !oldSet.containsKey(r)) {
					List<MixerRecipes.MixerRecipe> tracked = ADDED_MIXER.get(e.getKey());
					if(tracked == null) {
						tracked = new ArrayList<MixerRecipes.MixerRecipe>();
						ADDED_MIXER.put(e.getKey(), tracked);
					}
					tracked.add(r);
				}
			}
		}
	}

	private static void appendMixerList(FluidType output, List<MixerRecipes.MixerRecipe> toAdd) {
		MixerRecipes.MixerRecipe[] existing = MixerRecipes.recipes.get(output);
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
	// 11. 工业离心机 + 大型离心机（蓝石棉/烧绿石 / 原生生物与植物 / 铜铁冰铜渣 / 火山凝晶）
	// =========================================================================

	private static void installCentrifugeRecipes() {
		if(CentrifugeRecipes.recipes == null) return;
		Set<Object> before = new HashSet<Object>(CentrifugeRecipes.recipes.keySet());
		IdentityHashMap<CentrifugeRecipe, Boolean> beforeLarge = new IdentityHashMap<CentrifugeRecipe, Boolean>();
		for(CentrifugeRecipe r : LargeCentrifugeRecipes.RECIPES) {
			beforeLarge.put(r, Boolean.TRUE);
		}

		ModRecipes.addEuropaExclusiveCentrifugeRecipes();
		ModRecipes.addEuropaWildlifeCentrifugeRecipes();
		ModRecipes.addEelooSulfideCentrifugeRecipes();
		VolcanicSinterRecipes.addCentrifugeRecipes();

		for(Object k : CentrifugeRecipes.recipes.keySet()) {
			if(!before.contains(k)) {
				ADDED_CENTRIFUGE_KEYS.add(k);
			}
		}
		for(CentrifugeRecipe r : LargeCentrifugeRecipes.RECIPES) {
			if(!beforeLarge.containsKey(r)) {
				ADDED_LARGE_CENTRIFUGE.add(r);
			}
		}
		LargeCentrifugeRecipes.invalidateVanillaCache();
	}

	private static void uninstallCentrifugeRecipes() {
		if(!ADDED_CENTRIFUGE_KEYS.isEmpty() && CentrifugeRecipes.recipes != null) {
			for(Object k : ADDED_CENTRIFUGE_KEYS) {
				CentrifugeRecipes.recipes.remove(k);
			}
		}
		ADDED_CENTRIFUGE_KEYS.clear();
		removeTrackedLargeCentrifuge();
		LargeCentrifugeRecipes.invalidateVanillaCache();
	}

	private static void removeTrackedLargeCentrifuge() {
		if(ADDED_LARGE_CENTRIFUGE.isEmpty()) return;
		IdentityHashMap<CentrifugeRecipe, Boolean> toRemove = new IdentityHashMap<CentrifugeRecipe, Boolean>();
		for(CentrifugeRecipe r : ADDED_LARGE_CENTRIFUGE) {
			toRemove.put(r, Boolean.TRUE);
		}
		Iterator<CentrifugeRecipe> it = LargeCentrifugeRecipes.RECIPES.iterator();
		while(it.hasNext()) {
			if(toRemove.containsKey(it.next())) {
				it.remove();
			}
		}
		ADDED_LARGE_CENTRIFUGE.clear();
	}

	// =========================================================================
	// 12. 冲压机（酸雾鳐鱼 → 压榨硫鳐鱼脯）
	// =========================================================================

	private static void installPressRecipes() {
		if(PressRecipes.recipes == null) return;
		Set<Pair<AStack, StampType>> before = new HashSet<Pair<AStack, StampType>>(PressRecipes.recipes.keySet());
		ModRecipes.addEuropaFishPressRecipes();
		for(Pair<AStack, StampType> k : PressRecipes.recipes.keySet()) {
			if(!before.contains(k)) {
				ADDED_PRESS_KEYS.add(k);
			}
		}
	}

	private static void uninstallPressRecipes() {
		if(ADDED_PRESS_KEYS.isEmpty()) return;
		if(PressRecipes.recipes != null) {
			for(Pair<AStack, StampType> k : ADDED_PRESS_KEYS) {
				PressRecipes.recipes.remove(k);
			}
		}
		ADDED_PRESS_KEYS.clear();
	}

	// =========================================================================
	// 13. 电弧炉（硅晶甲片 / 熔鳞铁鱼）
	// =========================================================================

	private static void installArcFurnaceRecipes() {
		if(ArcFurnaceRecipes.recipeList == null) return;
		IdentityHashMap<Pair<AStack, ArcFurnaceRecipes.ArcFurnaceRecipe>, Boolean> beforeList =
				new IdentityHashMap<Pair<AStack, ArcFurnaceRecipes.ArcFurnaceRecipe>, Boolean>();
		for(Pair<AStack, ArcFurnaceRecipes.ArcFurnaceRecipe> p : ArcFurnaceRecipes.recipeList) {
			beforeList.put(p, Boolean.TRUE);
		}
		Set<ComparableStack> beforeOccupied = new HashSet<ComparableStack>(ArcFurnaceRecipes.occupiedSolid);

		ModRecipes.addSilicaCarapaceArcRecipe();
		ModRecipes.addEuropaFishArcRecipes();

		for(Pair<AStack, ArcFurnaceRecipes.ArcFurnaceRecipe> p : ArcFurnaceRecipes.recipeList) {
			if(!beforeList.containsKey(p)) {
				ADDED_ARC_ENTRIES.add(p);
			}
		}
		for(ComparableStack c : ArcFurnaceRecipes.occupiedSolid) {
			if(!beforeOccupied.contains(c)) {
				ADDED_ARC_OCCUPIED_SOLID.add(c);
			}
		}
		ArcFurnaceRecipes.fastCacheSolid.clear();
	}

	private static void uninstallArcFurnaceRecipes() {
		if(!ADDED_ARC_ENTRIES.isEmpty() && ArcFurnaceRecipes.recipeList != null) {
			IdentityHashMap<Pair<AStack, ArcFurnaceRecipes.ArcFurnaceRecipe>, Boolean> toRemove =
					new IdentityHashMap<Pair<AStack, ArcFurnaceRecipes.ArcFurnaceRecipe>, Boolean>();
			for(Pair<AStack, ArcFurnaceRecipes.ArcFurnaceRecipe> p : ADDED_ARC_ENTRIES) {
				toRemove.put(p, Boolean.TRUE);
			}
			Iterator<Pair<AStack, ArcFurnaceRecipes.ArcFurnaceRecipe>> it = ArcFurnaceRecipes.recipeList.iterator();
			while(it.hasNext()) {
				if(toRemove.containsKey(it.next())) {
					it.remove();
				}
			}
		}
		if(!ADDED_ARC_OCCUPIED_SOLID.isEmpty()) {
			ArcFurnaceRecipes.occupiedSolid.removeAll(ADDED_ARC_OCCUPIED_SOLID);
		}
		ADDED_ARC_ENTRIES.clear();
		ADDED_ARC_OCCUPIED_SOLID.clear();
		ArcFurnaceRecipes.fastCacheSolid.clear();
	}

	// =========================================================================
	// 14. 酸化机（玄武岩粉 + 酸腐核海水 → 铝土矿）
	// =========================================================================

	@SuppressWarnings("unchecked")
	private static Map<Pair<AStack, FluidType>, CrystallizerRecipes.CrystallizerRecipe> getCrystallizerRecipeMap() {
		try {
			Field f = CrystallizerRecipes.class.getDeclaredField("recipes");
			f.setAccessible(true);
			return (Map<Pair<AStack, FluidType>, CrystallizerRecipes.CrystallizerRecipe>) f.get(null);
		} catch(Throwable ex) {
			MakeNTMGreatAgain.LOG.error("[EuropaContent] Failed to access CrystallizerRecipes.recipes", ex);
			return null;
		}
	}

	private static void installCrystallizerRecipes() {
		if(ModItems.powder_basalt == null || com.hbm.blocks.ModBlocks.stone_resource == null) return;
		FluidType acidSea = fluidOrNone(ModFluids.ACID_NUCLEAR_SEAWATER);
		if(acidSea == Fluids.NONE) return;

		ComparableStack powderKey = new ComparableStack(ModItems.powder_basalt);
		Pair<AStack, FluidType> pairKey = new Pair<AStack, FluidType>(powderKey, acidSea);
		Map<Pair<AStack, FluidType>, CrystallizerRecipes.CrystallizerRecipe> map = getCrystallizerRecipeMap();
		if(map != null && map.containsKey(pairKey)) return;

		int bauxiteMeta = EnumStoneType.BAUXITE.ordinal();
		CrystallizerRecipes.CrystallizerRecipe acidSeaRecipe =
				new CrystallizerRecipes.CrystallizerRecipe(
						new ItemStack(com.hbm.blocks.ModBlocks.stone_resource, 2, bauxiteMeta), 60)
						.setReq(2)
						.prod(0.1F);
		CrystallizerRecipes.registerRecipe(powderKey, acidSeaRecipe, new FluidStack(acidSea, 500));
		ADDED_CRYSTALLIZER_KEYS.add(pairKey);
	}

	private static void uninstallCrystallizerRecipes() {
		if(ADDED_CRYSTALLIZER_KEYS.isEmpty()) return;
		Map<Pair<AStack, FluidType>, CrystallizerRecipes.CrystallizerRecipe> map = getCrystallizerRecipeMap();
		if(map != null) {
			for(Pair<AStack, FluidType> key : ADDED_CRYSTALLIZER_KEYS) {
				map.remove(key);
			}
		}
		ADDED_CRYSTALLIZER_KEYS.clear();
	}

	// =========================================================================
	// 15. 热解炉（Eeloo 硫化精矿 + 火山凝晶矿）
	// =========================================================================

	private static void installPyroRecipes() {
		if(PyroOvenRecipes.recipes == null) return;
		IdentityHashMap<PyroOvenRecipes.PyroOvenRecipe, Boolean> before =
				new IdentityHashMap<PyroOvenRecipes.PyroOvenRecipe, Boolean>();
		for(PyroOvenRecipes.PyroOvenRecipe r : PyroOvenRecipes.recipes) {
			before.put(r, Boolean.TRUE);
		}
		ModRecipes.addEelooSulfidePyroRecipes();
		VolcanicSinterRecipes.addPyroOvenRecipes();
		for(PyroOvenRecipes.PyroOvenRecipe r : PyroOvenRecipes.recipes) {
			if(!before.containsKey(r)) {
				ADDED_PYRO.add(r);
			}
		}
	}

	private static void uninstallPyroRecipes() {
		if(ADDED_PYRO.isEmpty()) return;
		if(PyroOvenRecipes.recipes != null) {
			IdentityHashMap<PyroOvenRecipes.PyroOvenRecipe, Boolean> toRemove =
					new IdentityHashMap<PyroOvenRecipes.PyroOvenRecipe, Boolean>();
			for(PyroOvenRecipes.PyroOvenRecipe r : ADDED_PYRO) {
				toRemove.put(r, Boolean.TRUE);
			}
			Iterator<PyroOvenRecipes.PyroOvenRecipe> it = PyroOvenRecipes.recipes.iterator();
			while(it.hasNext()) {
				if(toRemove.containsKey(it.next())) {
					it.remove();
				}
			}
		}
		ADDED_PYRO.clear();
	}

	// =========================================================================
	// 16. 回转炉（铜铁冰铜渣）
	// =========================================================================

	private static void installRotaryRecipes() {
		if(RotaryFurnaceRecipes.recipes == null) return;
		IdentityHashMap<RotaryFurnaceRecipes.RotaryFurnaceRecipe, Boolean> before =
				new IdentityHashMap<RotaryFurnaceRecipes.RotaryFurnaceRecipe, Boolean>();
		for(RotaryFurnaceRecipes.RotaryFurnaceRecipe r : RotaryFurnaceRecipes.recipes) {
			before.put(r, Boolean.TRUE);
		}
		ModRecipes.addEelooSulfideRotaryRecipes();
		for(RotaryFurnaceRecipes.RotaryFurnaceRecipe r : RotaryFurnaceRecipes.recipes) {
			if(!before.containsKey(r)) {
				ADDED_ROTARY.add(r);
			}
		}
	}

	private static void uninstallRotaryRecipes() {
		if(ADDED_ROTARY.isEmpty()) return;
		if(RotaryFurnaceRecipes.recipes != null) {
			IdentityHashMap<RotaryFurnaceRecipes.RotaryFurnaceRecipe, Boolean> toRemove =
					new IdentityHashMap<RotaryFurnaceRecipes.RotaryFurnaceRecipe, Boolean>();
			for(RotaryFurnaceRecipes.RotaryFurnaceRecipe r : ADDED_ROTARY) {
				toRemove.put(r, Boolean.TRUE);
			}
			Iterator<RotaryFurnaceRecipes.RotaryFurnaceRecipe> it = RotaryFurnaceRecipes.recipes.iterator();
			while(it.hasNext()) {
				if(toRemove.containsKey(it.next())) {
					it.remove();
				}
			}
		}
		ADDED_ROTARY.clear();
	}

	private static FluidType fluidOrNone(ModFluids.FluidDef entry) {
		return (entry != null && entry.type != null) ? entry.type : Fluids.NONE;
	}
}
