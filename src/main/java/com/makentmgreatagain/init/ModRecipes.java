package com.makentmgreatagain.init;
// 原版配方类
import com.hbm.inventory.recipes.CentrifugeRecipes;
import com.hbm.inventory.recipes.CompressorRecipes;
import com.hbm.inventory.recipes.ElectrolyserFluidRecipes;
import com.hbm.inventory.recipes.FusionRecipe;
import com.hbm.inventory.recipes.FusionRecipes;
import com.hbm.items.machine.ItemBatteryPack;
import com.hbm.items.machine.ItemFluidIcon;
import com.hbm.util.Tuple.Pair;
import com.hbm.inventory.recipes.SolidificationRecipes;

import net.minecraft.enchantment.Enchantment;
import static com.hbm.inventory.OreDictManager.AL;
import static com.hbm.inventory.OreDictManager.ANY_RESISTANTALLOY;
import static com.hbm.inventory.OreDictManager.CU;
import static com.hbm.inventory.OreDictManager.DESH;
import static com.hbm.inventory.OreDictManager.DURA;
import static com.hbm.inventory.OreDictManager.FERRO;
import static com.hbm.inventory.OreDictManager.RUBBER;
import static com.hbm.inventory.OreDictManager.STEEL;
import static com.hbm.inventory.OreDictManager.TCALLOY;
import static com.hbm.inventory.OreDictManager.CDALLOY;
import static com.hbm.inventory.OreDictManager.KNO;
import static com.hbm.inventory.OreDictManager.W;
import static com.hbm.inventory.OreDictManager.ANY_COKE;
import static com.hbm.inventory.OreDictManager.ANY_PLASTIC;
import static com.hbm.inventory.OreDictManager.IRON;
import static com.hbm.inventory.OreDictManager.GOLD;
import static com.hbm.inventory.OreDictManager.NB;
import static com.hbm.inventory.OreDictManager.TA;
import static com.hbm.inventory.OreDictManager.LI;
import static com.hbm.inventory.OreDictManager.NA;
import static com.hbm.inventory.OreDictManager.SA326;
import static com.hbm.inventory.OreDictManager.SBD;
import static com.hbm.inventory.OreDictManager.REDSTONE;
import static com.hbm.inventory.OreDictManager.KEY_SAND;
import static com.hbm.inventory.OreDictManager.S;
import static com.hbm.inventory.OreDictManager.CO;
import static com.hbm.inventory.OreDictManager.ANY_PLASTIC;
import static com.hbm.inventory.OreDictManager.ANY_HARDPLASTIC;
import static com.hbm.inventory.OreDictManager.ANY_BISMOIDBRONZE;
import static com.hbm.inventory.OreDictManager.BSCCO;
import static com.hbm.inventory.OreDictManager.MAGTUNG;
import static com.hbm.inventory.OreDictManager.CMB;
import static com.hbm.inventory.OreDictManager.TH232;
import static com.hbm.inventory.OreDictManager.TI;
import static com.hbm.inventory.OreDictManager.NETHERQUARTZ;

import com.hbm.inventory.recipes.ChemicalPlantRecipes;
import com.hbm.inventory.recipes.OutgasserRecipes;
import com.hbm.inventory.recipes.ParticleAcceleratorRecipes;
import com.hbm.inventory.recipes.ParticleAcceleratorRecipes.ParticleAcceleratorRecipe;
import com.hbm.inventory.recipes.CombinationRecipes;
import com.hbm.inventory.recipes.CrystallizerRecipes;
import com.hbm.inventory.recipes.MixerRecipes;
import com.hbm.inventory.recipes.PressRecipes;
import com.hbm.inventory.recipes.PUREXRecipe;
import com.hbm.inventory.recipes.PUREXRecipes;
import com.hbm.inventory.recipes.PyroOvenRecipes;
import com.hbm.inventory.recipes.RotaryFurnaceRecipes;
import com.hbm.util.CompatRecipeRegistry;
import com.hbm.inventory.recipes.FractionRecipes;
import com.hbm.inventory.recipes.ElectrolyserMetalRecipes;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.FluidStack;
import com.hbm.inventory.recipes.ArcFurnaceRecipes;
import com.hbm.inventory.recipes.AssemblyMachineRecipes;
import com.hbm.inventory.recipes.PrecAssRecipes;
import com.hbm.inventory.recipes.BlastFurnaceRecipesNT;
import com.hbm.inventory.recipes.GenericRecipeNoPower;
import com.hbm.inventory.recipes.CrackingRecipes;
import com.hbm.inventory.recipes.HydrotreatingRecipes;
import com.hbm.inventory.recipes.ReformingRecipes;
import com.hbm.inventory.recipes.VacuumRefineryRecipes;
import com.hbm.inventory.recipes.ShredderRecipes;
import com.hbm.util.Tuple.Triplet;
import com.hbm.config.GeneralConfig;
import com.hbm.inventory.recipes.AnnihilatorRecipes;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import com.hbm.inventory.recipes.loader.GenericRecipes;
import com.hbm.inventory.recipes.loader.GenericRecipes.ChanceOutput;
import com.hbm.inventory.recipes.loader.GenericRecipes.IOutput;
import com.hbm.items.machine.ItemBlueprints;
import com.hbm.items.ItemEnums.EnumChunkType;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import static com.hbm.inventory.material.Mats.MAT_IRON;
import static com.hbm.inventory.material.MaterialShapes.INGOT;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.RecipesCommon.OreDictStack;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.blocks.BatteryCellSpec;
import com.makentmgreatagain.recipes.RecipeRegistrar;
import com.makentmgreatagain.recipes.HeatChemicalRecipe;
import com.makentmgreatagain.recipes.LargeCentrifugeRecipes;
import com.makentmgreatagain.recipes.CentrifugeRecipe;
import com.makentmgreatagain.recipes.LargeChemicalFactoryRecipes;
import com.makentmgreatagain.recipes.BioOilChainSpec;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.init.Blocks;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;
import com.hbm.items.ItemEnums.EnumExpensiveType;
import com.hbm.items.ItemGenericPart.EnumPartType;
import com.hbm.items.machine.ItemCircuit.EnumCircuitType;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * 本模组配方总表：原版工作台 / 熔炉 + 全部 HBM 机器配方。
 *
 * 原版三种写法：addShapelessRecipe(输出, 输入...) / addShapedRecipe(输出, "图案", 键值对...) / addSmelting(输入, 输出, 经验)。
 * HBM 机器一律「hasGenericRecipe 判重 -> register -> 一行产物注释」，照抄 addHeavyOilChemicalRecipes() 即可。
 *
 * 新增一条配方的完整流程：
 *   ① 写 addXxx()；② injectAllFallback() 加一行 step("xxx", ModRecipes::addXxx)；
 *   ③ MakeNTMGreatAgain.additionalListeners 对应表的分支挂同一个方法；
 *   ④ zh_CN.lang / en_US.lang 补中文名与英文名（拼音搜索依赖中文名）；
 *   ⑤ 产物若带机器 / 装配机，别忘了 NEI 是靠配方表自动生成的，不需要额外注册。
 *
 * ★ 配方名必须带 {@code makentmgreatagain.} 前缀（唯一历史例外是 crucible.heliumalloy）。
 *   recipes/RecipeLedger 就是靠这个前缀认领「哪些配方是我的」：玩家启用过
 *   config/hbmRecipes 的 json 之后，附属配方会被那份快照冻在旧版本上，
 *   每次启动由账本比对内容指纹后自动升级；玩家自己改过的表则整表保持原样、不动。
 *   改配方名前先读那个类的注释，不要随手换前缀。
 */
public class ModRecipes {

    public static void init() {
		// 空模板
		addBlankTemplateRecipe();
		// 高级合金锭
		addAdvancedAlloyRecipe();
		// Threx 建材（屏蔽砖 / 屏蔽玻璃）
		addThrexBuildingRecipes();
		// 高级合金装备、高强度碳化钨装备
		addAlloyRebornGearRecipes();
		// '中华牌'香烟
		addCigaretteDrxRecipe();
		// 环境地下泵
		addEnvironmentPumpAssemblyRecipe();
		// 睡眠
		addSeaRiseRigRecipe();
		// 集成式换热加热器
		addHeatexRebornAssemblyRecipe();
		// 小型电解机
		addElectrolyzerRebornAssemblyRecipe();
		// 电弧加热器
		addArcHeaterAssemblyRecipe();
		// 铁质大规模存储单元（1000）
		addIronMassStorageRecipe();
		// 白色染料
		addGypsumDyeRecipe();
		// 空酒瓶（木塞 + 3 玻璃 → 4 空酒瓶）
		if(ModItems.industrial_bottle != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModItems.industrial_bottle, 4, com.makentmgreatagain.items.ItemIndustrialBottle.META_EMPTY),
					" W ",
					"G G",
					" G ",
					'W', "plankWood",
					'G', "blockGlass"));
		}
		// 5 种材质敞口酿酒大桶（木/砖/铅/冰/地狱岩，容量 8000 mB = 8 瓶）
		if(ModBlocks.brew_vat_wood != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModBlocks.brew_vat_wood, 1),
					"W W",
					"W W",
					"WIW",
					'W', "plankWood",
					'I', "ingotIron"));
		}
		if(ModBlocks.brew_vat_brick != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModBlocks.brew_vat_brick, 1),
					"B B",
					"B B",
					"BBB",
					'B', net.minecraft.init.Blocks.brick_block));
		}
		if(ModBlocks.brew_vat_lead != null && ModBlocks.brew_vat_wood != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModBlocks.brew_vat_lead, 1),
					"L L",
					"LWL",
					"LLL",
					'L', "ingotLead",
					'W', ModBlocks.brew_vat_wood));
		}
		if(ModBlocks.brew_vat_ice != null && ModBlocks.brew_vat_wood != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModBlocks.brew_vat_ice, 1),
					"I I",
					"IWI",
					"III",
					'I', net.minecraft.init.Blocks.ice,
					'W', ModBlocks.brew_vat_wood));
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModBlocks.brew_vat_ice, 1),
					"I I",
					"IWI",
					"III",
					'I', net.minecraft.init.Blocks.packed_ice,
					'W', ModBlocks.brew_vat_wood));
		}
		if(ModBlocks.brew_vat_netherrack != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModBlocks.brew_vat_netherrack, 1),
					"N N",
					"N N",
					"NNN",
					'N', net.minecraft.init.Blocks.netherrack));
		}
		// 橡胶工业通用部件：橡胶壳 / 橡胶罐（供全局保留的集雨器使用；橡胶马达随多用途大气采集机归入欧罗巴/航天层）
		if(ModItems.shell_rubber != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModItems.shell_rubber, 2),
					" R ",
					"R R",
					" R ",
					'R', "ingotRubber"));
		}
		if(ModItems.tank_rubber != null && ModItems.shell_rubber != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModItems.tank_rubber, 2),
					"RSR",
					"R R",
					"RSR",
					'R', "ingotRubber",
					'S', ModItems.shell_rubber));
		}
		// 集雨器 & 集雨器网板（全模式全局保留）
		if(ModBlocks.acid_rain_collector != null && ModItems.shell_rubber != null && ModItems.tank_rubber != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModBlocks.acid_rain_collector, 1),
					"GGG",
					"STS",
					"RPR",
					'G', Blocks.iron_bars,
					'S', ModItems.shell_rubber,
					'T', ModItems.tank_rubber,
					'R', "ingotRubber",
					'P', "plateSteel"));
		}
		if(ModBlocks.rain_catchment_mesh != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModBlocks.rain_catchment_mesh, 6),
					"GGG",
					"RRR",
					'G', Blocks.iron_bars,
					'R', "ingotRubber"));
		}
		// 耐酸覆层/腐蚀护甲修复的 RecipeSorter 元数据提前注册（实际配方本体由 EuropaSaveRecipeController 按航天版/欧罗巴存档挂载）
		if(ModItems.acid_proof_coating != null) {
			if(ModItems.acid_fish_membrane != null) {
				net.minecraftforge.oredict.RecipeSorter.register(
						"makentmgreatagain:repair_acid_coating",
						com.makentmgreatagain.europa.RecipeRepairAcidCoating.class,
						net.minecraftforge.oredict.RecipeSorter.Category.SHAPELESS,
						"after:minecraft:shapeless");
			}
			net.minecraftforge.oredict.RecipeSorter.register(
					"makentmgreatagain:repair_corroded_armor",
					com.makentmgreatagain.europa.RecipeRepairCorrodedArmor.class,
					net.minecraftforge.oredict.RecipeSorter.Category.SHAPELESS,
					"after:minecraft:shapeless");
		}
		// 耐酸脚蹼（常规橡胶版全模式全局保留；富硫软皮替代版归入欧罗巴/航天层）
		if(ModItems.acid_flippers != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModItems.acid_flippers, 1),
					"P P",
					"R R",
					"R R",
					'P', "plateIron",
					'R', "ingotRubber"));
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModItems.acid_flippers, 1),
					"P P",
					"R R",
					"R R",
					'P', "plateSteel",
					'R', "ingotRubber"));
		}
		// 工业矿灯（常规红石版全模式全局保留；酸海冷光棒替代版归入欧罗巴/航天层）
		if(ModItems.miner_headlamp != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModItems.miner_headlamp, 1),
					"PPP",
					"WGW",
					" R ",
					'P', "plateAluminum",
					'W', "wireFineCopper",
					'G', "paneGlass",
					'R', "dustRedstone"));
			GameRegistry.addRecipe(new ShapedOreRecipe(
					new ItemStack(ModItems.miner_headlamp, 1),
					"PPP",
					"WGW",
					" R ",
					'P', "plateSteel",
					'W', "wireFineCopper",
					'G', "paneGlass",
					'R', "dustRedstone"));
		}
		// 其余欧罗巴专属设备（正压洗涤机/风幕/大气采集机/调节通风口/铅陶罐/覆层/冷光棒/气垫船等）及 Eeloo/生物/矿石工作台与烧炼配方
		// 均已统一移交 EuropaSaveRecipeController（航天版全局开放，非航天版仅欧罗巴失联存档启用）
		// 高级合金锭
		GameRegistry.addSmelting(ModItems.scrap_blades_alloy_reborn,
				new ItemStack(ModItems.ingot_advanced_alloy, 1), 1.0F);
		// 铁锭
		GameRegistry.addSmelting(ModItems.powder_oxidate_iron,
				new ItemStack(Items.iron_ingot, 1), 1.0F);
		// 铒粉 → 铒锭
		GameRegistry.addSmelting(ModItems.powder_erbium,
				new ItemStack(ModItems.ingot_erbium, 1), 1.0F);
		// 铂粉 → 铂锭
		GameRegistry.addSmelting(ModItems.powder_platinum,
				new ItemStack(ModItems.ingot_platinum, 1), 1.0F);
		// 耐摔合金粉 → 耐摔合金锭
		GameRegistry.addSmelting(ModItems.powder_helicopter,
				new ItemStack(ModItems.ingot_helicopter, 1), 1.0F);
		// 锆钛合金粉 → 锆钛合金锭
		if(ModItems.powder_zircaloy_ti != null && ModItems.ingot_zircaloy_ti != null) {
			GameRegistry.addSmelting(ModItems.powder_zircaloy_ti,
					new ItemStack(ModItems.ingot_zircaloy_ti, 1), 1.0F);
		}
		// 氧化锶
		addStrontiumSmeltingRecipe();
		// 电力悬浮作业背包
		addHoverJetpackRecipe();
		// 电叉
		addElectricForkRecipe();
		// 动力装甲电池组 Mk4
		addArmorBatteryMk4Recipe();
		// 动力装甲电池组 Mk5
		addArmorBatteryMk5Recipe();
		// 复合材料储罐
		addCompositeTankRecipe();
		// 自动灭火器
		addAutoExtinguisherRecipe();
		// Threx 锭（四系复合锭）
		// Threx 锭的工作台配方已停用：改由大型催化化工厂独占合成
		// （750,000 Tu / 1200 tick / 200k HE/t，见 LargeChemicalFactoryRecipes#buildThrexRecipe）。
		// 方法体保留在下方，需要恢复工作台捷径时把这一行注释放开即可。
		// addThrexIngotRecipe();
		// 大型催化化工厂的高温裂解配方
		addHeatedCrackingRecipe();
		// 从混合催化分馏塔移植的两条高温配方
		addLargeChemicalFactoryTowerRecipes();
		// 大型催化化工厂装配
		addLargeCatalyticChemicalFactoryRecipe();
		// 次临界核爆炸发生器装配
		addNuclearExplosionGeneratorRecipe();
		// 高级管锚
		addAdvancePointRecipe();
		// 弃用单方块电池/电容升级链
		addBatteryCellUpgradeRecipes();
		// 电池组结构件：外壳 / 端口 / 控制器
		addBatteryArrayStructureRecipes();
		// 地核线（附属两表：催化化工厂 + 大型离心机）
		addCoreLineAddonRecipes();
		// 气凝胶线（大型催化化工厂：气凝胶锭 / 氦气凝锭）
		addAerogelRecipes();
		// 流体冷却机
		addFluidCoolerRecipe();
		// 排液管
		addMachineDrainRecipe();
		// 大型离心机
		addLargeCentrifugeAssemblyRecipe();
		// 工业发酵器 / 工业酿造机 / 模块化精馏塔
		addIndustrialFermenterAssemblyRecipe();
		addIndustrialBrewerAssemblyRecipe();
		addDistillTowerAssemblyRecipes();
		// 余热管道 / 余热锅炉
		addHotGasDuctAssemblyRecipe();
		addHeatRecoverySteamGeneratorAssemblyRecipe();
		addExhaustTreatmentUnitAssemblyRecipe();
		// 电锅炉（移植原版工作台配方）
		addElectricBoilerRecipe();

		// 深海精矿与浆体处理产线（设计 3 · 分馏塔深档）
		// 尾氯化气、灰尘、铁粉、盐酸、重砂精矿、四氯化钛、纯钽铁矿粉、铌粉、粗铂液、金粉、氯铂酸钾、钍精矿、混合稀土氢氧化物、盐水、小撮钕粉、小撮镧粉、铒粉、钴料液、铜废料、氢氧化钴、二氧化硫、二氧化碳
		addDeepSeaChemicalRecipes();
		// 水、氢气、重砂精矿、阳极泥
		addDeepSeaFluidElectrolyserRecipes();
		// 碱熔砂、蒸汽、稀土熟料、铂粉、氯气
		addDeepSeaPyroRecipes();
		// 重砂混粉、稀土混粉、多金属混粉
		addDeepSeaShredderRecipes();
		// 锆粉、铌粉、铂族精矿、铀粉、小撮钕粉、小撮镧粉、铒富集粉、灰尘、钴粉、铜粉
		addDeepSeaCentrifugeRecipes();
		// 钍晶体、钴晶体
		addDeepSeaCrystallizerRecipes();
		// 钍精矿、混合稀土氢氧化物
		addDeepSeaPUREXRecipes();
		// 四氯化钛、尾氯重馏分
		addDeepSeaFractionRecipe();
		// 液化石油气分馏出丙烷与石油气
		addPropaneFractionRecipe();
		// 可燃冰混合物分馏分离（天然气 + 水）
		addGasHydrateFractionRecipe();
		// 欧罗巴酸雨两步分馏已移交 EuropaSaveRecipeController（航天版全局开放，非航天版仅欧罗巴存档启用）
		// 铂熔体、金粉
		addDeepSeaMetalElectrolyserRecipe();
		// PEEK 特种工程塑料线：氢氟酸、氟苯、PEEK 锭与粉末
		addPeekChemicalRecipes();
		addPeekShredderRecipes();

		// 流体传送器 / 物品传送器（工作台有序合成）
		addXenTransceiverRecipes();
		addAtomicDeliveryCraftingRecipes();
		// 岩层探测仪（对标石油探测仪工作台有序合成）
		addStrataDetectorRecipe();
		// 可燃雪球 / 可燃雪块工作台互转与搅拌机配方
		addFlammableSnowCraftingRecipes();
		addFlammableSnowMixerRecipe();

		// 附属 12 种 RTG 靶丸无序合成（对标原版 MineralRecipes）+ 12 种枯竭靶丸工作台直接拆解
		addAddonRTGPelletCraftingRecipes();
		// 高级自动工作台工作台有序合成
		addAdvancedAutocrafterRecipe();
		// 铂马达工作台有序合成（参考铋马达）
		addPlatinumMotorRecipe();
		// 核材料风味特色食物与核自热火锅配方
		addNuclearFoodRecipes();
		// 6 种原版木板藏酒柜工作台合成
		addWineCabinetRecipes();
		// 金坷垃催熟炸弹（催熟炸弹 + 金坷垃）+ 巨型 HBM 植物茎干燃料热值
		addJinkelaCraftingRecipe();
		com.makentmgreatagain.recipes.GiantFloraRecipes.registerFuelHandler();

		// 大型离心机：灰尘、铁粉、铀粉、水、重砂精矿、铂族精矿、氯气、盐酸、四氯化钛、钛粉、锆粉、铍粉、小撮钕粉、小撮镧粉、铈粉、钍粉、铀粉、金粉、铋粉、铋粒、硫粉、粗铂液、镉粉、铜粉、硫酸锌溶液、铂粉、硫酸、氢氧化钴、石膏、盐水、白砷、硫酸钠
		LargeCentrifugeRecipes.registerRecipes();
		addDepletedRTGPelletCentrifugeRecipes();
		addCinnabarCrystalCentrifugeRecipe();

        MakeNTMGreatAgain.LOG.info("ModRecipes: vanilla recipes registered.");
    }

	/**
	 * Threx 屏蔽砖与屏蔽玻璃。
	 *
	 * <p>屏蔽砖以一锭 Threx 和八块加固 CMB 砖为芯材，压制成 32 块；
	 * 屏蔽玻璃以一锭 Threx 和八块硼玻璃为边框料，制成 16 块观察窗。</p>
	 */
	public static void addThrexBuildingRecipes() {
		// Threx 屏蔽砖：8 × 加固高密度贫铀混凝土 + 1 × Threx 锭 → 32 块
		GameRegistry.addShapedRecipe(
			new ItemStack(ModBlocks.threx_shield_brick, 32),
			"CCC",
			"CTC",
			"CCC",
			'C', new ItemStack(com.hbm.blocks.ModBlocks.reinforced_ducrete),
			'T', new ItemStack(ModItems.ingot_threx));

		GameRegistry.addShapedRecipe(
			new ItemStack(ModBlocks.threx_shield_glass, 16),
			"GGG",
			"GTG",
			"GGG",
			'G', new ItemStack(com.hbm.blocks.ModBlocks.glass_boron),
			'T', new ItemStack(ModItems.ingot_threx));

		// 铒玻璃板：6 铒玻璃 → 16 铒玻璃板（铒玻璃本体必须由装配机制作）
		GameRegistry.addShapedRecipe(
			new ItemStack(ModBlocks.glass_erbium_pane, 16),
			"GGG",
			"GGG",
			'G', new ItemStack(ModBlocks.glass_erbium));

		// 亚历山大变色玻璃：1 亚历山大变石 + 8 铅玻璃 → 8 亚历山大变色玻璃
		if(com.hbm.items.ModItems.gem_alexandrite != null && com.hbm.blocks.ModBlocks.glass_lead != null) {
			GameRegistry.addShapedRecipe(
				new ItemStack(ModBlocks.alexandrite_glass, 8),
				"GGG",
				"GAG",
				"GGG",
				'G', new ItemStack(com.hbm.blocks.ModBlocks.glass_lead),
				'A', new ItemStack(com.hbm.items.ModItems.gem_alexandrite));
		}

		// 亚历山大变色玻璃板：6 亚历山大变色玻璃 → 16 亚历山大变色玻璃板
		GameRegistry.addShapedRecipe(
			new ItemStack(ModBlocks.alexandrite_glass_pane, 16),
			"GGG",
			"GGG",
			'G', new ItemStack(ModBlocks.alexandrite_glass));

		// Threx 台阶（3 砖 → 6 台阶；2 台阶合回 1 砖）
		GameRegistry.addShapedRecipe(
			new ItemStack(ModBlocks.threx_slab, 6),
			"BBB",
			'B', new ItemStack(ModBlocks.threx_shield_brick));
		GameRegistry.addShapedRecipe(
			new ItemStack(ModBlocks.threx_shield_brick, 1),
			"S",
			"S",
			'S', new ItemStack(ModBlocks.threx_slab));

		// Threx 楼梯（正反两种摆法，6 砖 → 4 楼梯）
		GameRegistry.addShapedRecipe(
			new ItemStack(ModBlocks.threx_stairs, 4),
			"B  ",
			"BB ",
			"BBB",
			'B', new ItemStack(ModBlocks.threx_shield_brick));
		GameRegistry.addShapedRecipe(
			new ItemStack(ModBlocks.threx_stairs, 4),
			"  B",
			" BB",
			"BBB",
			'B', new ItemStack(ModBlocks.threx_shield_brick));

		// Threx 瓷砖（2×2 屏蔽砖 → 4 瓷砖）
		GameRegistry.addShapedRecipe(
			new ItemStack(ModBlocks.threx_tile, 4),
			"BB",
			"BB",
			'B', new ItemStack(ModBlocks.threx_shield_brick));

		// Threx 装饰块（2×2 瓷砖 → 4 装饰块）
		GameRegistry.addShapedRecipe(
			new ItemStack(ModBlocks.threx_deco, 4),
			"TT",
			"TT",
			'T', new ItemStack(ModBlocks.threx_tile));
	}

	/** 铒玻璃（必须装配机制作，按名判重）：4 铒板 + 8 铅玻璃 → 8 铒玻璃 */
	public static void addErbiumGlassAssemblyRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.erbiumGlass")) return;
		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.erbiumGlass")
			.setup(100, 2_000)
			.outputItems(new ItemStack(ModBlocks.glass_erbium, 8))
			.inputItems(
				new ComparableStack(ModItems.plate_erbium, 4),
				new ComparableStack(com.hbm.blocks.ModBlocks.glass_lead, 8)));
	}

	/** Threx 容器壁与 Threx 外壳（装配机配方，按名判重） */
	public static void addThrexStructuralAssemblyRecipes() {
		if(!hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.threxVessel")) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.threxVessel")
				.setup(200, 5_000)
				.outputItems(new ItemStack(ModBlocks.threx_vessel, 1))
				.inputItems(
					new ComparableStack(ModItems.ingot_threx, 3),
					new OreDictStack(MAGTUNG.ingot(), 4),
					new ComparableStack(ModItems.ingot_helium, 4)));
		}

		if(!hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.threxCasing")) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.threxCasing")
				.setup(200, 5_000)
				.outputItems(new ItemStack(ModBlocks.threx_casing, 1))
				.inputItems(
					new ComparableStack(ModItems.ingot_threx, 2),
					new OreDictStack(W.plateWelded(), 4),
					new ComparableStack(ModItems.ingot_peek, 4)));
		}
	}

	/**
	 * 铁质大规模存储单元（1000）。
	 */
	public static void addIronMassStorageRecipe() {
		GameRegistry.addShapedRecipe(
			new ItemStack(ModBlocks.iron_mass_storage, 1),
			" B ",
			"IAI",
			" I ",
			'B', new ItemStack(com.hbm.items.ModItems.plate_iron, 1),
			'I', new ItemStack(Items.iron_ingot, 1),
			'A', new ItemStack(com.hbm.blocks.ModBlocks.crate_iron, 1)
		);
	}

	/**
	 * Threx 锭：3 能量粉 + 2 Desh 锭 + 2 高强度碳化钨锭 + 2 星辉锭 → 3 个。
	 *
	 * <p>正好占满 3×3：顶行三撮能量粉是「焊剂」，下两行 D/S/T 三列交替，
	 * 摆位本身就是四相复合的意思，所以用有序配方而不是无序。</p>
	 *
	 * <p>四种原料里只有 Desh 有矿辞（{@code WorkersAlloy}），星辉与附属碳化钨锭
	 * 都没有登记矿辞，为了四条腿一致，这里统一写 {@code ItemStack}，
	 * 不混用 {@code DESH.ingot()}。</p>
	 *
	 * <p>产物按需求<b>不带说明文字</b>，只在语言文件里给了名字，
	 * 15 m 抗常规核爆 / 隔绝辐射 / 抗腐蚀这三条目前纯属设定，没有挂载任何判定。</p>
	 */
	public static void addThrexIngotRecipe() {
		// 注意：当前未从 init() 调用。Threx 锭已改为大型催化化工厂独占配方，
		// 这里是保留下来的工作台版本，仅用于需要恢复捷径时快速启用。
		GameRegistry.addRecipe(new ShapedOreRecipe(
			new ItemStack(ModItems.ingot_threx, 3),
			"PPP",
			"DST",
			"DST",
			'P', new ItemStack(com.hbm.items.ModItems.powder_power, 1),
			'D', new ItemStack(com.hbm.items.ModItems.ingot_desh, 1),
			'S', new ItemStack(ModItems.powder_cobalt_tungsten_ingot, 1),
			'T', new ItemStack(com.hbm.items.ModItems.ingot_starmetal, 1)));
	}

	/**
	 * 电锅炉（移植原版 1.0.27 工作台配方）：
	 * S=Desh 锭、P=铜电路板(PCB)、T=钢流体罐、F=电炉。
	 * 原版 board_copper 在当前本体对应 circuit 的 PCB 元数据。
	 */
	public static void addElectricBoilerRecipe() {
		GameRegistry.addRecipe(new ShapedOreRecipe(
			new ItemStack(ModBlocks.machine_electric_boiler_off, 1),
			"SPS", "TFT", "SPS",
			'S', DESH.ingot(),
			'P', new ItemStack(com.hbm.items.ModItems.circuit, 1, EnumCircuitType.PCB.ordinal()),
			'T', new ItemStack(com.hbm.items.ModItems.tank_steel, 1),
			'F', new ItemStack(com.hbm.blocks.ModBlocks.machine_electric_furnace_off, 1)));
	}

	/** 高级管锚 */
	public static void addAdvancePointRecipe() {

		GameRegistry.addShapedRecipe(new ItemStack(ModBlocks.pipe_anchor_advanced, 2),
			" S ",
			"SCS",
			" S ",
			'S', com.hbm.blocks.ModBlocks.pipe_anchor,                  // 电棍
			'C', com.hbm.items.ModItems.tank_steel);              // 聚合物锭
	}

	/**
	 * 弃用单方块电池 / 电容的合成。
	 */
	public static void addBatteryCellUpgradeRecipes() {

		ItemStack redstone = new ItemStack(Items.redstone);
		ItemStack copperCoil = new ItemStack(com.hbm.items.ModItems.coil_copper);
		ItemStack capacitorCircuit = new ItemStack(com.hbm.items.ModItems.circuit, 1, EnumCircuitType.CAPACITOR.ordinal());

		// ---- 基础级：工作台有序合成 ----
		// 普通蓄电池：钢板外壳 + 铜线圈 + 红石
		GameRegistry.addRecipe(new ShapedOreRecipe(
			new ItemStack(ModBlocks.batteryCells.get(BatteryCellSpec.BATTERY.name)),
			"PCP", "PRP", "PCP",
			'P', STEEL.plate(), 'C', copperCoil, 'R', redstone));
		// 金电容：金板 + 电容电路 + 红石
		GameRegistry.addRecipe(new ShapedOreRecipe(
			new ItemStack(ModBlocks.batteryCells.get(BatteryCellSpec.GOLD_CAPACITOR.name)),
			"GCG", "CRC", "GCG",
			'G', GOLD.plate(), 'C', capacitorCircuit, 'R', redstone));

		// ---- 高级：装配机 ----
		// 不在这里注册：HBM 的装配机表会在 init 之后从 JSON 重建，
		// init 阶段注册的条目会被冲掉（这就是「其他电池没有配方」的原因）。
		// 统一走 injectAllFallback() 的 step("batteryCellAssembly", ...) 兜底通路。
	}

	/**
	 * 高级电池 / 电容的装配机配方（造价在原版基础上略微提高）。
	 * public：装配机重载监听也要调（/ntmreload 后不消失）。
	 */
	public static void addBatteryCellAssemblyRecipes() {

		// 锂电池：原版 锂粉12+钴粉8+聚合物4 → 提到 16+8+8，另需普通电池
		registerCellAssembly("batteryLithium", BatteryCellSpec.LITHIUM_BATTERY, 200, 2_000,
			new OreDictStack(LI.dust(), 16),
			new OreDictStack(CO.dust(), 8),
			new OreDictStack(ANY_PLASTIC.ingot(), 8),
			new ComparableStack(ModBlocks.batteryCells.get(BatteryCellSpec.BATTERY.name), 1));

		// 钠离子：原版 钠粉24+铁粉24+硬塑料12 → 提到 30+30+16，另需锂电池 + 金线圈
		registerCellAssembly("batterySodium", BatteryCellSpec.SODIUM_BATTERY, 300, 20_000,
			new OreDictStack(NA.dust(), 24),
			new OreDictStack(IRON.dust(), 24),
			new OreDictStack(ANY_HARDPLASTIC.ingot(), 16),
			new ComparableStack(com.hbm.items.ModItems.coil_gold, 8),
			new ComparableStack(ModBlocks.batteryCells.get(BatteryCellSpec.LITHIUM_BATTERY.name), 1));

		// Sa326：原版 Sa326粉24+铋青铜铸板8 → 提到 30+8，另需钠离子 + 钨线圈
		registerCellAssembly("batterySchrabidium", BatteryCellSpec.SCHRABIDIUM_BATTERY, 400, 50_000,
			new OreDictStack(SA326.dust(), 24),
			new OreDictStack(ANY_BISMOIDBRONZE.plateCast(), 8),
			new ComparableStack(com.hbm.items.ModItems.coil_tungsten, 8),
			new ComparableStack(ModBlocks.batteryCells.get(BatteryCellSpec.SODIUM_BATTERY.name), 1));

		// 量子：原版 超导线24+带电粒子32+CFT锭16 → 提到 30+36+20，另需 Sa326
		registerCellAssembly("batteryQuantum", BatteryCellSpec.QUANTUM_BATTERY, 600, 200_000,
			new OreDictStack(BSCCO.wireDense(), 24),
			new ComparableStack(com.hbm.items.ModItems.pellet_charged, 36),
			new ComparableStack(com.hbm.items.ModItems.ingot_cft, 16),
			new ComparableStack(ModBlocks.batteryCells.get(BatteryCellSpec.SCHRABIDIUM_BATTERY.name), 1));

		// 铌电容：原版 聚合物12+铌密线24 → 提到 16+30，另需金电容
		registerCellAssembly("capacitorNiobium", BatteryCellSpec.NIOBIUM_CAPACITOR, 200, 2_000,
			new OreDictStack(ANY_PLASTIC.ingot(), 16),
			new OreDictStack(NB.wireDense(), 24),
			new ComparableStack(ModBlocks.batteryCells.get(BatteryCellSpec.GOLD_CAPACITOR.name), 1));

		// 钽电容：原版 硬塑料16+钽锭24 → 提到 20+30，另需铌电容
		registerCellAssembly("capacitorTantalium", BatteryCellSpec.TANTALIUM_CAPACITOR, 300, 20_000,
			new OreDictStack(ANY_HARDPLASTIC.ingot(), 16),
			new OreDictStack(TA.ingot(), 24),
			new ComparableStack(ModBlocks.batteryCells.get(BatteryCellSpec.NIOBIUM_CAPACITOR.name), 1));

		// Sa酸铁电容：原版无配方，按钽档再上一级定价，另需钽电容
		registerCellAssembly("capacitorSchrabidate", BatteryCellSpec.SCHRABIDATE_CAPACITOR, 400, 50_000,
			new OreDictStack(SBD.ingot(), 24),
			new OreDictStack(ANY_BISMOIDBRONZE.plateCast(), 16),
			new ComparableStack(ModBlocks.batteryCells.get(BatteryCellSpec.TANTALIUM_CAPACITOR.name), 1));
	}

	/** 注册一条元件装配机配方（统一命名前缀，避免与原版冲突）。 */
	private static void registerCellAssembly(String key, BatteryCellSpec spec,
			int ticks, int power, com.hbm.inventory.RecipesCommon.AStack... inputs) {

		String name = "makentmgreatagain.cell." + key;
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, name)) return;

		GenericRecipe recipe = new GenericRecipe(name)
			.setup(ticks, power)
			.outputItems(new ItemStack(ModBlocks.batteryCells.get(spec.name)))
			.inputItems(inputs);

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, recipe);
	}

	/**
	 * 电池组结构件：外壳 / 端口 / 控制器，全部有序合成。
	 */
	public static void addBatteryArrayStructureRecipes() {

		ItemStack capacitorCircuit = new ItemStack(com.hbm.items.ModItems.circuit, 1, EnumCircuitType.CAPACITOR.ordinal());
		ItemStack analogCircuit = new ItemStack(com.hbm.items.ModItems.circuit, 1, EnumCircuitType.ANALOG.ordinal());
		ItemStack copperCoil = new ItemStack(com.hbm.items.ModItems.coil_copper);

		// 外壳：铝板围一圈 + 钢板做芯（一次出 4 个，铺满一个面够用）
		GameRegistry.addRecipe(new ShapedOreRecipe(
			new ItemStack(ModBlocks.battery_array_casing, 4),
			"PPP", "PIP", "PPP",
			'P', AL.plate(), 'I', STEEL.plate()));

		// 端口：外壳 + 钨线导电 + 铜线圈 + 电容电路稳压（一次出 2 个）
		GameRegistry.addRecipe(new ShapedOreRecipe(
			new ItemStack(ModBlocks.battery_array_port, 2),
			"WCW", "CSC", "WCW",
			'W', new ItemStack(com.hbm.items.ModItems.wire_fine, 1, Mats.MAT_TUNGSTEN.id), 'C', copperCoil,
			'S', ModBlocks.battery_array_casing));

		// 控制器：外壳 + 两个模拟电路板 + 电容电路 + 红石
		GameRegistry.addRecipe(new ShapedOreRecipe(
			new ItemStack(ModBlocks.battery_array_controller, 1),
			"ARA", "SCS", "ARA",
			'A', analogCircuit, 'R', new ItemStack(Items.redstone),
			'S', ModBlocks.battery_array_casing, 'C', capacitorCircuit));
	}
	
	// ==================== 地核开采产线 ====================
	//
	// 单台开采机满负荷：原浆 12,000 mB/min + 熔体 6,000 mB/min（合计 15 mB/t）。
	// 下面所有配方的批量都按这个流量配平。
	//
	// 注册通路分两种，别搞混：
	//   · 附属两表（大型催化化工厂 / 大型离心机）不读 JSON，init 阶段注册即可；
	//     化工厂若表已构建过，需要 invalidate() + get() 重建。
	//   · 原版四表（固化 / 流体电解 / 金属电解 / 混合）会被 HBM 从 JSON 重建，
	//     必须走 postInit 的 injectAllFallback()，否则注册完就被冲掉。

	/**
	 * 地核线 · 附属表部分：熔开 + 2PU 离心 + 铁系/铂系催化 + 锇酸。
	 *
	 * <p>全部用 {@link LargeChemicalFactoryRecipes#hasExclusive} 判重，可重复调用。</p>
	 */
	public static void addCoreLineAddonRecipes() {

		FluidType slurry = addonFluid(ModFluids.CORE_SLURRY);
		FluidType melt = addonFluid(ModFluids.CORE_MELT);
		FluidType ferro = addonFluid(ModFluids.FERRO_MELT);
		FluidType pgm = addonFluid(ModFluids.PGM_MELT);
		FluidType slag = addonFluid(ModFluids.HEAVY_SLAG);
		FluidType so2 = addonFluid(ModFluids.SULFUR_DIOXIDE);

		// 附属流体没注册成功就整条跳过，避免写出 type=NONE 的死配方
		if(slurry == Fluids.NONE || melt == Fluids.NONE || ferro == Fluids.NONE
				|| pgm == Fluids.NONE || slag == Fluids.NONE) {
			MakeNTMGreatAgain.LOG.warn("地核线流体未就绪，跳过附属配方注册");
			return;
		}

		// ---- 阶段 0：原浆熔开（100t/批）：原浆1000 → 熔体1000 + SO₂200 ----
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.core.smelt")) {
			LargeChemicalFactoryRecipes.registerExclusive(
				new HeatChemicalRecipe("makentmgreatagain.core.smelt", 500_000)
					.setup(100, 20_000)
					.inputFluids(new FluidStack(slurry, 1_000))
					.outputFluids(new FluidStack(melt, 1_000), new FluidStack(so2, 200)));
		}

		// ---- A1 铁系磁化（200t/批）：铁系500 + 三硫化Sa200 → 磁化钨粉1 + 高钴精矿2 + 铁晶体2 ----
		// 受 B1 的 Sa 产量限制，实际只跑 18 批/min（需 Sa 4,320 但只产 3,600）
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.core.ferroMag")) {
			LargeChemicalFactoryRecipes.registerExclusive(
				new HeatChemicalRecipe("makentmgreatagain.core.ferroMag", 400_000, 3)
					.setup(200, 40_000)
					.inputFluids(new FluidStack(ferro, 500), new FluidStack(Fluids.SAS3, 200))
					.outputItems(
						new ItemStack(com.hbm.items.ModItems.powder_magnetized_tungsten, 1),
						new ItemStack(ModItems.cobalt_polymetallic_concentrate, 2),
						new ItemStack(com.hbm.items.ModItems.crystal_iron, 2)));
		}

		// ---- B1 铂系酸化（200t/批）：铂系300 + Sa酸500 → 三硫化Sa200 + Sa酸铁锭1 + 铂残渣2 ----
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.core.pgmAcid")) {
			HeatChemicalRecipe acid = new HeatChemicalRecipe("makentmgreatagain.core.pgmAcid", 400_000, 3);
			acid.setup(200, 60_000);
			acid.inputFluids(new FluidStack(pgm, 300), new FluidStack(Fluids.SCHRABIDIC, 500));
			acid.outputFluids(new FluidStack(Fluids.SAS3, 200));
			acid.outputItems(
				new ItemStack(com.hbm.items.ModItems.ingot_schrabidate, 1),
				new ItemStack(ModItems.core_platinum_residue, 2));
			LargeChemicalFactoryRecipes.registerExclusive(acid);
		}

		// ---- B2 铂系氯化（200t/批，替代B1）：铂系300 + 氯气500 → 氯铂酸钾4 + 铂残渣3 + 盐酸300 ----
		FluidType hcl = HBMCompat.hcl();
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.core.pgmChlor")) {
			HeatChemicalRecipe chlor = new HeatChemicalRecipe("makentmgreatagain.core.pgmChlor", 250_000, 2);
			chlor.setup(200, 40_000);
			chlor.inputFluids(new FluidStack(pgm, 300), new FluidStack(Fluids.CHLORINE, 500));
			chlor.outputItems(
				new ItemStack(ModItems.potassium_chloroplatinate, 4),
				new ItemStack(ModItems.core_platinum_residue, 3));
			if(hcl != Fluids.NONE) chlor.outputFluids(new FluidStack(hcl, 300));
			LargeChemicalFactoryRecipes.registerExclusive(chlor);
		}

		// ---- C 锇酸解锁（200t/批，唯一消耗星流浆）：铂残渣4 + 星流浆100 → 锇酸250 ----
		// 热量拉满到化工厂上限 1,000,000 TU（MAX_HEAT），这是整条线最苛刻的一步
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.core.osmic")) {
			LargeChemicalFactoryRecipes.registerExclusive(
				new HeatChemicalRecipe("makentmgreatagain.core.osmic", 1_000_000, 3)
					.setup(200, 100_000)
					.inputItems(new ComparableStack(ModItems.core_platinum_residue, 4))
					.inputFluids(new FluidStack(Fluids.STELLAR_FLUX, 100))
					.outputFluids(new FluidStack(Fluids.DEATH, 250)));
		}

		addCoreCentrifugeRecipes(melt, ferro, pgm, slag);
	}

	/**
	 * 气凝胶线（大型催化化工厂独占配方）：
	 * <ul>
	 *   <li>铂催化剂：硅晶圆 + 800mB 氯气 + 2000mB 乙醇(1PU) → 气凝胶锭 + 1000mB 盐酸，600t，600k HE/t</li>
	 *   <li>CMB 催化剂：气凝胶锭 + 8000mB 氦-3 → 氦气凝锭，300t，250k HE/t</li>
	 * </ul>
	 */
	public static void addAerogelRecipes() {
		FluidType hcl = HBMCompat.hcl();
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.aerogel.synth")) {
			HeatChemicalRecipe aerogel = new HeatChemicalRecipe("makentmgreatagain.aerogel.synth", 0, 2);
			aerogel.setup(600, 600_000L);
			aerogel.inputItems(new ComparableStack(com.hbm.items.ModItems.billet_silicon, 1));
			aerogel.inputFluids(
				new FluidStack(Fluids.CHLORINE, 800),
				new FluidStack(Fluids.ETHANOL, 2_000, 1));
			aerogel.outputItems(new ItemStack(ModItems.ingot_aerogel, 1));
			if(hcl != Fluids.NONE) aerogel.outputFluids(new FluidStack(hcl, 1_000));
			LargeChemicalFactoryRecipes.registerExclusive(aerogel);
		}

		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.aerogel.helium")) {
			HeatChemicalRecipe heAerogel = new HeatChemicalRecipe("makentmgreatagain.aerogel.helium", 0, 3);
			heAerogel.setup(300, 250_000L);
			heAerogel.inputItems(new ComparableStack(ModItems.ingot_aerogel, 1));
			heAerogel.inputFluids(new FluidStack(Fluids.HELIUM3, 8_000));
			heAerogel.outputItems(new ItemStack(ModItems.ingot_helium, 1));
			LargeChemicalFactoryRecipes.registerExclusive(heAerogel);
		}
	}

	/**
	 * 地核线的离心机配方。
	 *
	 * <p>主分离要求进料罐 <b>2PU</b>（{@code .pressure(2)}）；渣浆与残渣回收两条不限压。</p>
	 */
	private static void addCoreCentrifugeRecipes(FluidType melt, FluidType ferro, FluidType pgm, FluidType slag) {

		// 主分离：熔体1000 → 铁系600 + 铂系300 + 渣浆100 + 钍精矿1
		if(!hasCentrifugeFluid(melt, 2)) {
			LargeCentrifugeRecipes.RECIPES.add(new CentrifugeRecipe()
				.fluid(new FluidStack(melt, 1_000)).pressure(2)
				.outFluids(new FluidStack(ferro, 600), new FluidStack(pgm, 300), new FluidStack(slag, 100))
				.outItems(new ItemStack(ModItems.thorium_concentrate, 1))
				.power(50_000L).duration(200));
		}

		// D 渣浆：渣浆500 → 铋粉2 + 铅粉2 + 石膏1
		if(!hasCentrifugeFluid(slag, 0)) {
			LargeCentrifugeRecipes.RECIPES.add(new CentrifugeRecipe()
				.fluid(new FluidStack(slag, 500))
				.outItems(
					new ItemStack(com.hbm.items.ModItems.powder_bismuth, 2),
					new ItemStack(com.hbm.items.ModItems.powder_lead, 2),
					new ItemStack(ModItems.gypsum, 1))
				.power(20_000L).duration(100));
		}

		// 残渣回收（替代C，放弃锇酸）：铂残渣4 → 炉渣锭2 + 铅粉1
		if(!hasCentrifugeItem(ModItems.core_platinum_residue)) {
			LargeCentrifugeRecipes.RECIPES.add(new CentrifugeRecipe()
				.items(new ComparableStack(ModItems.core_platinum_residue, 4))
				.outItems(
					new ItemStack(com.hbm.items.ModItems.ingot_raw, 2, Mats.MAT_SLAG.id),
					new ItemStack(com.hbm.items.ModItems.powder_lead, 1))
				.power(20_000L).duration(100));
		}
	}

	/** 离心机是否已有「吃这种流体且压力要求相同」的配方（判重，防 /ntmreload 重复注册）。 */
	private static boolean hasCentrifugeFluid(FluidType type, int pressure) {
		for(CentrifugeRecipe rec : LargeCentrifugeRecipes.RECIPES) {
			if(rec.inputFluid != null && rec.inputFluid.type == type
					&& rec.inputFluid.pressure == pressure) return true;
		}
		return false;
	}

	/** 离心机是否已有吃这个物品的配方。 */
	private static boolean hasCentrifugeItem(Item item) {
		for(CentrifugeRecipe rec : LargeCentrifugeRecipes.RECIPES) {
			if(rec.matchesItem(new ItemStack(item))) return true;
		}
		return false;
	}

	/**
	 * 地核线 · 原版四表部分（必须走 postInit 兜底，否则被 JSON 重建冲掉）。
	 */
	public static void addCoreLineVanillaRecipes() {

		FluidType slurry = addonFluid(ModFluids.CORE_SLURRY);
		FluidType ferro = addonFluid(ModFluids.FERRO_MELT);
		FluidType so2 = addonFluid(ModFluids.SULFUR_DIOXIDE);
		FluidType cobalt = addonFluid(ModFluids.COBALT_LIQUOR);
		FluidType hcl = HBMCompat.hcl();

		// ---- A2 固化：铁系1000 → 铁晶体2（耗时耗电由机器固定，配方不可指定）----
		if(ferro != Fluids.NONE && !SolidificationRecipes.recipes.containsKey(ferro)) {
			SolidificationRecipes.recipes.put(ferro,
				new Pair<Integer, ItemStack>(1_000, new ItemStack(com.hbm.items.ModItems.crystal_iron, 2)));
		}

		// ---- A3 金属电解：铁晶体1 → 熔融铁12锭当量 + 熔融钛2 + 小撮锂粉3 ----
		// 原版是 6 锭铁 + 2 锭钛，这里翻倍以体现「A3 产铁远多于 A1」。
		// INGOT.q(1) = 72 单位，q(12) 即 12 锭当量。
		ElectrolyserMetalRecipes.recipes.put(new ComparableStack(com.hbm.items.ModItems.crystal_iron),
			new ElectrolyserMetalRecipes.ElectrolysisMetalRecipe(
				new MaterialStack(Mats.MAT_IRON, INGOT.q(12)),
				new MaterialStack(Mats.MAT_TITANIUM, INGOT.q(2)),
				new ItemStack(com.hbm.items.ModItems.powder_lithium_tiny, 3)));

		if(slurry == Fluids.NONE) return;

		// ---- 原浆替代一：流体电解（100t/批）：原浆1000 → SO₂200 + 盐酸200 + 铁粉4 + 阳极泥2 ----
		if(!ElectrolyserFluidRecipes.recipes.containsKey(slurry)) {
			ElectrolyserFluidRecipes.recipes.put(slurry,
				new ElectrolyserFluidRecipes.ElectrolysisRecipe(1_000,
					new FluidStack(so2, 200),
					new FluidStack(hcl == Fluids.NONE ? Fluids.WATER : hcl, 200),
					100,
					new ItemStack(com.hbm.items.ModItems.powder_iron, 4),
					new ItemStack(ModItems.anode_mud, 2)));
		}

		// ---- 原浆替代二：混合浸出（100t/批）：原浆1000 + 盐酸500 → 钴料液600 ----
		// 混合机只能输出流体（表键即产物 FluidType），所以没有「铁粉」副产。
		if(cobalt != Fluids.NONE && hcl != Fluids.NONE) {
			AddonMixerRecipe mix = new AddonMixerRecipe(600, 100);
			mix.input1 = new FluidStack(slurry, 1_000);
			mix.input2 = new FluidStack(hcl, 500);
			MixerRecipes.register(cobalt, mix);
		}
	}

	/** 电力高炉（装配机，双模式） */
	public static void addElectricBlastFurnaceRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.electricBlastFurnace")) return;

		GenericRecipe recipe = new GenericRecipe("makentmgreatagain.electricBlastFurnace")
			.setup(1200, 50_000)
			.outputItems(new ItemStack(ModBlocks.machine_electric_blast_furnace))
			.inputItems(
				new ComparableStack(ModItems.powder_cobalt_tungsten_ingot, 32),
				new OreDictStack(W.plateCast(), 16),
				new ComparableStack(com.hbm.blocks.ModBlocks.machine_transformer, 4),
				new ComparableStack(com.hbm.items.ModItems.coil_gold_torus, 16),
				new ComparableStack(com.hbm.items.ModItems.circuit, 16, EnumCircuitType.BASIC),
				new OreDictStack(CU.plate(), 64),
				new ComparableStack(com.hbm.items.ModItems.coil_tungsten, 64));

		if(GeneralConfig.enableExpensiveMode) {
			recipe.inputItems( // 昂贵模式 //
				new ComparableStack(ModItems.powder_cobalt_tungsten_ingot, 32),
				new OreDictStack(W.plateCast(), 16),
				new ComparableStack(com.hbm.blocks.ModBlocks.machine_transformer, 8),
				new ComparableStack(com.hbm.items.ModItems.coil_gold_torus, 16),
				new OreDictStack(CU.plate(), 64),
				new ComparableStack(com.hbm.items.ModItems.coil_tungsten, 64),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 4, EnumExpensiveType.CIRCUIT),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 4, EnumExpensiveType.HEAVY_FRAME));
		}

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, recipe);
	}

	/**
	 * 地核熔岩开采机（装配机，双模式）。
	 *
	 * <p>正常：铸造CMB板4 + 致密BSCCO线64 + 焊接钨板16 + CMB激光晶体4
	 * + 高级控制单元2 + 采矿激光1 + 铋马达8。</p>
	 *
	 * <p>昂贵：CMB板翻到16、焊接板换成锝钢/镉钢等位组、控制单元4，另加青铜结构件3。</p>
	 */
	public static void addCoreLavaExtractorRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.coreLavaExtractor")) return;

		GenericRecipe recipe = new GenericRecipe("makentmgreatagain.coreLavaExtractor")
			.setup(1200, 50_000)
			// 528 模式：需先烧 1024 铂锭拿到蓝图才能装配（见 addCoreLava528Annihilator）
			.setPools528(GenericRecipes.POOL_PREFIX_528 + "corelava")
			.outputItems(new ItemStack(ModBlocks.core_lava_extractor))
			.inputItems(
				new OreDictStack(CMB.plateCast(), 4),
				new OreDictStack(BSCCO.wireDense(), 64),
				new OreDictStack(W.plateWelded(), 16),
				// 激光晶体 setMaxStackSize(1)，配方里最多只能要 1 个，写多了注册会抛异常
				new ComparableStack(com.hbm.items.ModItems.laser_crystal_cmb, 1),
				new ComparableStack(com.hbm.items.ModItems.circuit, 2, EnumCircuitType.CONTROLLER_ADVANCED),
				new ComparableStack(com.hbm.blocks.ModBlocks.machine_mining_laser, 1),
				new ComparableStack(com.hbm.items.ModItems.motor_bismuth, 8));

		if(GeneralConfig.enableExpensiveMode) {
			recipe.inputItems( // 昂贵模式 //
				new OreDictStack(CMB.plateCast(), 16),
				new OreDictStack(BSCCO.wireDense(), 64),
				// 锝钢与镉钢等位替代，原版就是这个焊接板矿辞组
				new OreDictStack(ANY_RESISTANTALLOY.plateWelded(), 16),
				new ComparableStack(com.hbm.items.ModItems.laser_crystal_cmb, 1),
				new ComparableStack(com.hbm.items.ModItems.circuit, 4, EnumCircuitType.CONTROLLER_ADVANCED),
				new ComparableStack(com.hbm.blocks.ModBlocks.machine_mining_laser, 1),
				new ComparableStack(com.hbm.items.ModItems.motor_bismuth, 8),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 3, EnumExpensiveType.BRONZE_TUBES));
		}

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, recipe);

		MakeNTMGreatAgain.LOG.info("Added assembly recipe: core lava extractor");
	}

	/**
	 * 528 模式：地核开采机蓝图里程碑。
	 *
	 * <p>湮灭炉累计烧掉 1024 个铂锭 → 发 {@code 528corelava} 蓝图，
	 * 与 {@link #addCoreLavaExtractorRecipe()} 的 {@code setPools528} 对应。
	 * 非 528 不注册（装配配方也无门槛）。挂在 AnnihilatorRecipes 的
	 * onRecipeLoad 监听里，保证 /ntmreload 重建默认表后仍在。</p>
	 */
	public static void addCoreLava528Annihilator() {
		if(!GeneralConfig.enable528) return;
		if(AnnihilatorRecipes.recipes.containsKey(ModItems.ingot_platinum)) return;
		String pool = GenericRecipes.POOL_PREFIX_528 + "corelava";
		AnnihilatorRecipes.recipes.put(ModItems.ingot_platinum,
			new AnnihilatorRecipes.AnnihilatorRecipe(
				new Pair<java.math.BigInteger, ItemStack>(new java.math.BigInteger("1024"), ItemBlueprints.make(pool))));
		MakeNTMGreatAgain.LOG.info("Added 528 annihilator milestone: 1024x platinum ingot -> core lava extractor blueprint");
	}

	/** 仿星器（装配机，528 模式下需先烧 1024 个反Sa326单元获取蓝图） */
	public static void addStellaratorRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.stellarator")) return;

		GenericRecipe recipe = new GenericRecipe("makentmgreatagain.stellarator")
			.setup(1200, 100_000)
			.setPools528(GenericRecipes.POOL_PREFIX_528 + "stellarator")
			.outputItems(new ItemStack(ModBlocks.stellarator))
			.inputItems(
				new ComparableStack(ModBlocks.threx_casing, 64),
				new ComparableStack(com.hbm.blocks.ModBlocks.fusion_component, 64),
				new OreDictStack(com.hbm.inventory.OreDictManager.MAGTUNG.wireDense(), 64),
				new ComparableStack(com.hbm.items.ModItems.circuit, 1, EnumCircuitType.CONTROLLER_QUANTUM.ordinal()),
				new ComparableStack(ModCoatings.get("threx"), 1),
				new ComparableStack(ModBlocks.threx_vessel, 64),
				new ComparableStack(com.hbm.blocks.ModBlocks.cm_flux, 32))
			.inputItemsEx(
				new ComparableStack(ModBlocks.threx_casing, 64),
				new ComparableStack(com.hbm.blocks.ModBlocks.fusion_component, 64),
				new OreDictStack(com.hbm.inventory.OreDictManager.MAGTUNG.wireDense(), 64),
				new ComparableStack(com.hbm.items.ModItems.circuit, 16, EnumCircuitType.CONTROLLER_QUANTUM.ordinal()),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 16, EnumExpensiveType.BRONZE_TUBES.ordinal()),
				new ComparableStack(ModCoatings.get("threx"), 1),
				new ComparableStack(ModBlocks.threx_vessel, 64),
				new ComparableStack(com.hbm.blocks.ModBlocks.cm_flux, 32));

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, recipe);
	}

	/** 等离子加热器（装配机，528 模式下与仿星器共用同一张蓝图） */
	public static void addPlasmaHeaterRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.plasmaHeater")) return;

		GenericRecipe recipe = new GenericRecipe("makentmgreatagain.plasmaHeater")
			.setup(800, 50_000)
			.setPools528(GenericRecipes.POOL_PREFIX_528 + "stellarator")
			.outputItems(new ItemStack(ModBlocks.plasma_heater))
			.inputItems(
				new ComparableStack(ModBlocks.threx_casing, 16),
				new ComparableStack(com.hbm.items.ModItems.pa_coil, 1, com.hbm.items.machine.ItemPACoil.EnumCoilType.BSCCO.ordinal()),
				new ComparableStack(com.hbm.items.ModItems.magnetron, 64),
				new ComparableStack(com.hbm.items.ModItems.coil_tungsten, 64))
			.inputItemsEx(
				new ComparableStack(ModBlocks.threx_casing, 16),
				new ComparableStack(com.hbm.items.ModItems.pa_coil, 1, com.hbm.items.machine.ItemPACoil.EnumCoilType.BSCCO.ordinal()),
				new ComparableStack(com.hbm.items.ModItems.magnetron, 64),
				new ComparableStack(com.hbm.items.ModItems.coil_tungsten, 64),
				new ComparableStack(com.hbm.blocks.ModBlocks.machine_microwave, 64),
				new ComparableStack(com.hbm.blocks.ModBlocks.pa_rfc, 16));

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, recipe);
	}

	/**
	 * 528 模式：仿星器 & 等离子加热器共用蓝图里程碑。
	 *
	 * <p>湮灭炉累计烧掉 1024 个反Sa326单元 → 发放 {@code 528stellarator} 蓝图。</p>
	 */
	public static void addStellarator528Annihilator() {
		if(!GeneralConfig.enable528) return;
		if(AnnihilatorRecipes.recipes.containsKey(com.hbm.items.ModItems.cell_anti_schrabidium)) return;
		String pool = GenericRecipes.POOL_PREFIX_528 + "stellarator";
		AnnihilatorRecipes.recipes.put(com.hbm.items.ModItems.cell_anti_schrabidium,
			new AnnihilatorRecipes.AnnihilatorRecipe(
				new Pair<java.math.BigInteger, ItemStack>(new java.math.BigInteger("1024"), ItemBlueprints.make(pool))));
		MakeNTMGreatAgain.LOG.info("Added 528 annihilator milestone: 1024x anti-schrabidium cell -> stellarator blueprint");
	}

	/**
	 * 粉碎的魔法（酸化机 / 矿物酸化器）。
	 *
	 * <p>末影果汁 1000mB + 青金石粉 1 → 粉碎的魔法 1。
	 * 走 {@link CrystallizerRecipes}，与末影珍珠那条同一台机器。</p>
	 */
	public static void addMagicPowderRecipe() {
		CrystallizerRecipes.CrystallizerRecipe recipe =
			new CrystallizerRecipes.CrystallizerRecipe(new ItemStack(com.hbm.items.ModItems.powder_magic, 1), 600);

		CrystallizerRecipes.registerRecipe(new ComparableStack(com.hbm.items.ModItems.powder_lapis), recipe,
			new FluidStack(Fluids.ENDERJUICE, 1_000));

		MakeNTMGreatAgain.LOG.info("Added crystallizer recipe: ender juice + lapis powder -> magic powder");
	}

	/** 稳定X晶体 + 经验汁 → 人造X晶体（矿物酸化器）。registerRecipe 按(输入,酸类型)put，天然幂等 */
	public static void addXenCrystalAcidRecipe() {
		CrystallizerRecipes.CrystallizerRecipe recipe =
			new CrystallizerRecipes.CrystallizerRecipe(new ItemStack(com.hbm.items.ModItems.crystal_xen, 1), 600);
		CrystallizerRecipes.registerRecipe(new ComparableStack(ModItems.crystal_xen), recipe,
			new FluidStack(Fluids.XPJUICE, 1_000));
	}

	/**
	 * 稳定X晶体 + 可见光 → 概率分离（SILEX）。
	 * 权重 10/4/1/10（总25）：不稳态40% / 亚稳态16% / 乱码4% / 灰尘40%。
	 * 失败项出「灰尘」而不是回料稳定晶体 —— 否则分离机可以自循环，一份晶体反复喂进去直到出好东西。
	 * SILEX 表为 private 且无公开 register，反射 put；乱码晶体的 NEI 隐藏由
	 * {@code compat/nei/SILEXHiddenHandler} 负责，机器分离不受影响。
	 */
	@SuppressWarnings("unchecked")
	public static void addXenCrystalSILEXRecipe() {
		try {
			java.lang.reflect.Field f = com.hbm.inventory.recipes.SILEXRecipes.class.getDeclaredField("recipes");
			f.setAccessible(true);
			java.util.HashMap<Object, com.hbm.inventory.recipes.SILEXRecipes.SILEXRecipe> map =
				(java.util.HashMap<Object, com.hbm.inventory.recipes.SILEXRecipes.SILEXRecipe>) f.get(null);
			ComparableStack key = new ComparableStack(ModItems.crystal_xen);
			if(map.containsKey(key)) return;
			map.put(key, new com.hbm.inventory.recipes.SILEXRecipes.SILEXRecipe(900, 100,
					com.hbm.items.machine.ItemFELCrystal.EnumWavelengths.GAMMA)
				.addOut(new ItemStack(ModItems.crystal_xen_unstable), 10)
				.addOut(new ItemStack(ModItems.crystal_xen_metastable), 4)
				.addOut(new ItemStack(ModItems.crystal_xen_glitch), 1)
				.addOut(new ItemStack(com.hbm.items.ModItems.dust, 1), 10));
		} catch(Exception e) {
			MakeNTMGreatAgain.LOG.warn("[配方] SILEX 稳定X晶体配方反射失败", e);
		}
	}

	/** 电叉 */
	public static void addElectricForkRecipe() {
		
		ItemStack boltHighSpeed = new ItemStack(com.hbm.items.ModItems.bolt, 1, Mats.MAT_DURA.id);
		ItemStack wireCopper = new ItemStack(com.hbm.items.ModItems.wire_fine, 1, Mats.MAT_MINGRADE.id);
		ItemStack capacitor = new ItemStack(com.hbm.items.ModItems.circuit, 1, EnumCircuitType.CAPACITOR.ordinal());

		GameRegistry.addShapedRecipe(new ItemStack(ModItems.electric_fork, 1),
				"XAX",
				"BCB",
				"DSD",
				'X', boltHighSpeed,                                    // 高速钢螺栓
				'A', wireCopper,                                        // 紫铜线
				'B', com.hbm.items.ModItems.coil_gold,                  // 金线圈
				'C', com.hbm.items.ModItems.elec_sword,                  // 电棍
				'D', capacitor,                                          // 电容器
				'S', com.hbm.items.ModItems.ingot_polymer);              // 聚合物锭
	}

	/** 动力装甲电池组 Mk4 */
	public static void addArmorBatteryMk4Recipe() {
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.armor_battery_mk4, 1),
			"XAX",
			"XBX",
			"XCX",
			'X', com.hbm.items.ModItems.plate_saturnite,
			'A', com.hbm.items.ModItems.armor_battery_mk2,
			'B', new ItemStack(com.hbm.items.ModItems.battery_pack, 1, com.hbm.items.machine.ItemBatteryPack.EnumBatteryPack.BATTERY_SODIUM.ordinal()),
			'C', com.hbm.items.ModItems.fusion_core);
	}
	
	/** 动力装甲电池组 Mk5 */
	public static void addArmorBatteryMk5Recipe() {
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.armor_battery_mk5, 1),
			"XAX",
			"XBX",
			"XAX",
			'X', com.hbm.items.ModItems.plate_combine_steel,
			'A', ModItems.armor_battery_mk4,
			'B', new ItemStack(com.hbm.items.ModItems.battery_pack, 1, ItemBatteryPack.EnumBatteryPack.CAPACITOR_SPARK.ordinal()));
	}
	/** 复合材料储罐（ingotPolymer / ingotBakelite 两条图案） */
	public static void addCompositeTankRecipe() {

		ItemStack tungstenCrate = new ItemStack(com.hbm.blocks.ModBlocks.crate_tungsten, 1);
		ItemStack reacher = new ItemStack(com.hbm.items.ModItems.reacher, 1);
		ItemStack fiberglass = new ItemStack(com.hbm.items.ModItems.ingot_fiberglass, 1);

		String[] plastics = new String[] { "ingotPolymer", "ingotBakelite" };

		for(String plastic : plastics) {
			GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModItems.composite_tank, 1),
					"%+%",
					"-@-",
					"%-%",
					'%', plastic,
					'+', reacher,
					'-', fiberglass,
					'@', tungstenCrate));
		}
	}

	/** 自动灭火器 */
	public static void addAutoExtinguisherRecipe() {

		ItemStack steelTank = new ItemStack(com.hbm.items.ModItems.tank_steel, 1);
		ItemStack aluPlate = new ItemStack(com.hbm.items.ModItems.plate_aluminium, 1);
		ItemStack barrel = new ItemStack(com.hbm.items.ModItems.fluid_barrel_empty, 1);
		ItemStack thruster = new ItemStack(com.hbm.items.ModItems.thruster_small, 1);

		for(String plastic : new String[] { "ingotPolymer", "ingotBakelite" }) {
			GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModItems.auto_extinguisher, 1),
					"%+%",
					"-@-",
					"%!%",
					'%', plastic,
					'+', steelTank,
					'-', aluPlate,
					'@', barrel,
					'!', thruster));
		}
	}

	/** 电力悬浮作业背包 */
	public static void addHoverJetpackRecipe() {
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.hover_jetpack, 1),
				"+-+",
				"%#%",
				"%~%",
				'+', com.hbm.items.ModItems.motor_desh,
				'-', new ItemStack(com.hbm.items.ModItems.circuit, 1, EnumCircuitType.ADVANCED.ordinal()),
				'%', com.hbm.items.ModItems.turbine_titanium,
				'#', com.hbm.items.ModItems.jetpack_vector,
				'~', com.hbm.items.ModItems.upgrade_speed_2);
	}
	/** 空模板 */
	public static void addBlankTemplateRecipe() {
		GameRegistry.addRecipe(new ShapelessOreRecipe(
				new ItemStack(ModItems.blank_template, 1),
				new ItemStack(com.hbm.items.ModItems.circuit, 1, EnumCircuitType.ANALOG.ordinal()),
				new ItemStack(Items.paper),
				"dye"));
	}

	/** 高级合金锭 */
	public static void addAdvancedAlloyRecipe() {
		if(hasGenericRecipe(BlastFurnaceRecipesNT.INSTANCE, "makentmgreatagain.advancedAlloy")) return;

		RecipeRegistrar.add(BlastFurnaceRecipesNT.INSTANCE, (GenericRecipeNoPower) new GenericRecipeNoPower("makentmgreatagain.advancedAlloy")
			.setDuration(400)
			.inputItems(
				new ComparableStack(com.hbm.items.ModItems.ingot_red_copper),
				new ComparableStack(com.hbm.items.ModItems.ingot_steel))
			.outputItems(new ItemStack(ModItems.ingot_advanced_alloy, 2)));

		MakeNTMGreatAgain.LOG.info("Added blast furnace recipe: red copper + steel -> 2x advanced alloy");
	}

	/** 石墨粉 */
	public static void addGraphiteShredderRecipe() {
		ComparableStack in = new ComparableStack(new ItemStack(com.hbm.items.ModItems.ingot_graphite)).makeSingular();
		if(ShredderRecipes.shredderRecipes.containsKey(in)) return;
		ShredderRecipes.shredderRecipes.put(in, new ItemStack(ModItems.powder_graphite));
		ShredderRecipes.neiShredderRecipes = null;   // 让 NEI 下次查询时重建映射

		MakeNTMGreatAgain.LOG.info("Added shredder recipe: graphite ingot -> graphite powder");
	}
	
	/** 盐粉 */
	public static void addSaltSandShredderRecipe() {
		ComparableStack in = new ComparableStack(ModBlocks.Block_Salt_Contain_Sand).makeSingular();
		if(ShredderRecipes.shredderRecipes.containsKey(in)) return;
		ShredderRecipes.shredderRecipes.put(in, new ItemStack(ModItems.powder_salt,2));
		ShredderRecipes.neiShredderRecipes = null;
	}
	/** 盐粉 */
	public static void addSaltRedSandShredderRecipe() {
		ComparableStack in = new ComparableStack(ModBlocks.Block_Salt_Contain_Red_Sand).makeSingular();
		if(ShredderRecipes.shredderRecipes.containsKey(in)) return;
		ShredderRecipes.shredderRecipes.put(in, new ItemStack(ModItems.powder_salt,1));
		ShredderRecipes.neiShredderRecipes = null;
	}
	/** 盐粉 */
	public static void addSaltGravelShredderRecipe() {
		ComparableStack in = new ComparableStack(ModBlocks.Block_Salt_Contain_Gravel).makeSingular();
		if(ShredderRecipes.shredderRecipes.containsKey(in)) return;
		ShredderRecipes.shredderRecipes.put(in, new ItemStack(ModItems.powder_salt,2));
		ShredderRecipes.neiShredderRecipes = null;
	}

	/** 碳化钨锭 */
	public static void addTungstenCarbideArcRecipe() {
		ArcFurnaceRecipes.register(
			new ComparableStack(ModItems.powder_carbon_tungsten_mixture),
			new ArcFurnaceRecipes.ArcFurnaceRecipe().solid(new ItemStack(com.hbm.items.ModItems.ingot_tungsten_carbide)));

		MakeNTMGreatAgain.LOG.info("Added arc furnace recipe: tungsten carbide powder -> tungsten carbide ingot");
	}
	
	/** 高强度碳化钨锭 */
	public static void addTungstencobaltArcRecipe() {
		ArcFurnaceRecipes.register(
			new ComparableStack(ModItems.powder_cobalt_tungsten_mixture),
			new ArcFurnaceRecipes.ArcFurnaceRecipe().solid(new ItemStack(ModItems.powder_cobalt_tungsten_ingot)));

		MakeNTMGreatAgain.LOG.info("Added arc furnace recipe: tungsten carbide powder -> tungsten carbide ingot");
	}

	/** 高纯硅晶甲片 → 4× 硅晶锭（电弧炉精炼） */
	public static void addSilicaCarapaceArcRecipe() {
		if(ModItems.silica_carapace_plate == null || com.hbm.items.ModItems.ingot_silicon == null) return;
		ArcFurnaceRecipes.register(
			new ComparableStack(ModItems.silica_carapace_plate),
			new ArcFurnaceRecipes.ArcFurnaceRecipe().solid(new ItemStack(com.hbm.items.ModItems.ingot_silicon, 4)));
	}

	/** 熔鳞铁鱼 → 2× 电弧脆壳铁鱼排（电弧炉超高温剥鳞闪烤） */
	public static void addEuropaFishArcRecipes() {
		if(ModItems.europa_whole_vent_chimera == null || ModItems.arc_seared_ironfish == null) return;
		ArcFurnaceRecipes.register(
			new ComparableStack(ModItems.europa_whole_vent_chimera),
			new ArcFurnaceRecipes.ArcFurnaceRecipe().solid(new ItemStack(ModItems.arc_seared_ironfish, 2)));
	}

	/** 酸雾鳐鱼 → 1× 压榨硫鳐鱼脯（冲压机平模一锤榨囊） */
	public static void addEuropaFishPressRecipes() {
		if(ModItems.europa_whole_sulfur_ray == null || ModItems.pressed_sulfur_ray_jerky == null) return;
		PressRecipes.makeRecipe(com.hbm.items.machine.ItemStamp.StampType.FLAT,
			new ComparableStack(ModItems.europa_whole_sulfur_ray),
			new ItemStack(ModItems.pressed_sulfur_ray_jerky, 1));
	}
	
	
	/** 雪球 */
	public static void addWaterToSnowballRecipe() {
		// 已有配方就不覆盖：表键是流体对象，put 会顶掉宿主那条（对照海水盐粉的写法）
		if(SolidificationRecipes.getOutput(Fluids.WATER) != null) return;

		SolidificationRecipes.recipes.put(Fluids.WATER,
			new Pair<Integer, ItemStack>(125, new ItemStack(Items.snowball , 1)));
	}
	/** 盐粉 */
	public static void addSreaWaterToSaltRecipe() {
		FluidType seaWater = ModFluids.SEA_WATER.type;
		if (seaWater == null || seaWater == Fluids.NONE) return;
		if (SolidificationRecipes.getOutput(seaWater) != null) return;

		SolidificationRecipes.recipes.put(seaWater,
			new Pair<Integer, ItemStack>(750, new ItemStack(ModItems.powder_salt , 1)));

		MakeNTMGreatAgain.LOG.info("Added solidifier recipe: sea water -> salt powder");
	}
	/** 高强度碳化钨粉 */
	public static void addCobaltCarbideRecipe() {
		if(LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.cobaltCarbide")) return;
		LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.cobaltCarbide", 500_000)
			.setup(900, 50_000)
			.inputItems(
				new ComparableStack(ModItems.powder_carbon_tungsten_mixture),
				new ComparableStack(com.hbm.items.ModItems.powder_cobalt))
			.inputFluids(new FluidStack(Fluids.ETHANOL, 2000, 1))
			.outputItems(new ItemStack(ModItems.powder_cobalt_tungsten_mixture, 2)));

		MakeNTMGreatAgain.LOG.info("Added chemical plant recipe: pressurized ethanol + WC powder + cobalt powder -> 2x high-strength WC powder");
	}
	
	/** 大型催化化工厂 **/
	public static void addLargeCatalyticChemicalFactoryRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.largeCatalyticChemicalFactory")) return;

		GenericRecipe recipe = new GenericRecipe("makentmgreatagain.largeCatalyticChemicalFactory")
			.setup(1200, 5_000)
			.outputItems(new ItemStack(ModBlocks.machine_large_catalytic_chemical_factory))
			.inputItems(
				new OreDictStack(FERRO.plateCast(), 24),
				new ComparableStack(com.hbm.items.ModItems.coil_tungsten, 32),
				new ComparableStack(com.hbm.blocks.ModBlocks.steel_scaffold, 32),
				new ComparableStack(com.hbm.blocks.ModBlocks.steel_grate, 32),
				new ComparableStack(com.hbm.items.ModItems.motor_desh, 8),
				new OreDictStack(CU.plateWelded(), 16));

		if(GeneralConfig.enableExpensiveMode) {
			recipe.inputItems( // 昂贵模式 //
				new OreDictStack(FERRO.plateCast(), 24),
				new ComparableStack(com.hbm.items.ModItems.coil_tungsten, 32),
				new ComparableStack(com.hbm.blocks.ModBlocks.steel_scaffold, 32),
				new ComparableStack(com.hbm.blocks.ModBlocks.steel_grate, 32),
				new ComparableStack(com.hbm.items.ModItems.motor_desh, 8),
				new OreDictStack(CU.plateWelded(), 64),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 4, EnumExpensiveType.HEAVY_FRAME),
				new OreDictStack(TCALLOY.plateWelded(), 32));
		}

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, recipe);

		MakeNTMGreatAgain.LOG.info("Added assembly recipe: large catalytic chemical factory");
	}

	/**
	 * 次临界核爆炸发生器。
	 *
	 * <p>装配机配方：焊接钢板 64 + Threx锭 32 + 石墨块 32 + 铜管 64 + 铸造锝钢板 32
	 * + 高级控制单元 4 + Desh马达 16 → 1 台。</p>
	 *
	 * <p>七种原料用 7 个输入槽，装配机的 {@code inputItemLimit() == 12} 装得下。
	 * 三种板材与铜管走矿辞（{@code WELDEDPLATESteel} / {@code CASTPLATEAnyResistantAlloy} / {@code PIPECopper}，
	 * 由 {@code OreDictManager} 按 {@code MaterialShapes} 前缀 + {@code DictFrame} 的 mats 名拼成），
	 * 方便整合包用等价材料替换；Threx 锭与石墨块没有矿辞，按 {@code ItemStack} 精确匹配。</p>
	 *
	 * <p>「铸造锝钢板」用 {@code ANY_RESISTANTALLOY} 而不是 {@code TCALLOY}：HBM 把锝钢与镉钢
	 * 归在同一个 {@code DictGroup} 里（名字叫 AnyResistantAlloy），且 {@code OreDictManager}
	 * 对 CASTPLATE 做过 {@code addPrefix} 重注册，所以这条矿辞同时收
	 * {@code CASTPLATETcAlloy} 与 {@code CASTPLATECdAlloy}，两种都能喂进去。</p>
	 */
	public static void addNuclearExplosionGeneratorRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.nuclearExplosionGenerator")) return;

		GenericRecipe recipe = new GenericRecipe("makentmgreatagain.nuclearExplosionGenerator")
			.setup(2400, 50_000)
			.outputItems(new ItemStack(ModBlocks.machine_nuclear_explosion_generator))
			.inputItems(
				new OreDictStack(STEEL.plateWelded(), 64),
				new ComparableStack(ModBlocks.threx_vessel, 32),
				new ComparableStack(com.hbm.blocks.ModBlocks.block_graphite, 32),
				new OreDictStack(CU.pipe(), 64),
				new OreDictStack(ANY_RESISTANTALLOY.plateCast(), 32),
				new ComparableStack(com.hbm.items.ModItems.circuit, 4, EnumCircuitType.CONTROLLER_ADVANCED),
				new ComparableStack(com.hbm.items.ModItems.motor_desh, 16));

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, recipe);

		MakeNTMGreatAgain.LOG.info("Added assembly recipe: subcritical nuclear explosion generator");
	}

	/** 流体冷却机 **/
	public static void addFluidCoolerRecipe() {
		// 产物曾误写成大型催化化工厂，配置里留下的那条会让下面的判重一直命中，先摘掉
		dropWrongOutput(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.addFluidCoolerRecipe",
				Item.getItemFromBlock(ModBlocks.machine_fluid_cooler));
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.addFluidCoolerRecipe")) return;

		GenericRecipe recipe = new GenericRecipe("makentmgreatagain.addFluidCoolerRecipe")
			.setup(600, 10_000)
			.outputItems(new ItemStack(ModBlocks.machine_fluid_cooler))
			.inputItems(
				new ComparableStack(com.hbm.items.ModItems.coil_copper_torus, 32),
				new ComparableStack(com.hbm.items.ModItems.plate_gold, 16),
				new ComparableStack(com.hbm.items.ModItems.motor, 8),
				new OreDictStack(CU.plateWelded(), 16));

		if(GeneralConfig.enableExpensiveMode) {
			recipe.inputItems( // 昂贵模式 //
				new ComparableStack(com.hbm.items.ModItems.coil_copper_torus, 64),
				new ComparableStack(com.hbm.items.ModItems.plate_gold, 64),
				new ComparableStack(com.hbm.items.ModItems.motor, 16),
				new OreDictStack(CU.plateWelded(), 64),
				new ComparableStack(com.hbm.items.ModItems.ingot_cft, 4));
		}

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, recipe);
	}

	/** 小型排液管：工作台有序合成 S=铸造板、X=钢罐（钢制 S=铸造钢，钨制 S=铸造钨） **/
	public static void addMachineDrainRecipe() {
		GameRegistry.addRecipe(new ShapedOreRecipe(
			new ItemStack(ModBlocks.machine_drain),
			"S",
			"X",
			"S",
			'S', STEEL.plateCast(),
			'X', new ItemStack(com.hbm.items.ModItems.tank_steel, 1)));

		GameRegistry.addRecipe(new ShapedOreRecipe(
			new ItemStack(ModBlocks.machine_drain_tungsten),
			"S",
			"X",
			"S",
			'S', W.plateCast(),
			'X', new ItemStack(com.hbm.items.ModItems.tank_steel, 1)));

		// 可调节钢/钨排液管：对应排液管 + 红石（升级加装限流阀）
		GameRegistry.addShapelessRecipe(
			new ItemStack(ModBlocks.machine_drain_adjustable_steel),
			new ItemStack(ModBlocks.machine_drain),
			new ItemStack(net.minecraft.init.Items.redstone));

		GameRegistry.addShapelessRecipe(
			new ItemStack(ModBlocks.machine_drain_adjustable_tungsten),
			new ItemStack(ModBlocks.machine_drain_tungsten),
			new ItemStack(net.minecraft.init.Items.redstone));
	}

	/** 锝钢/镉钢铸造板共用的矿辞：两种材料互为等位替代 */
	private static final String PLATE_TC_OR_CD = "plateCastTechnetiumOrCadmium";
	private static boolean tcOrCdPlateRegistered;

	/** 大型离心机 */
	public static void addLargeCentrifugeAssemblyRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.largeCentrifuge")) return;

		// 锝钢板与镉钢板等位替代，合成一个矿辞供配方匹配
		if(!tcOrCdPlateRegistered) {
			OreDictionary.registerOre(PLATE_TC_OR_CD, new ItemStack(com.hbm.items.ModItems.plate_cast, 1, Mats.MAT_TCALLOY.id));
			OreDictionary.registerOre(PLATE_TC_OR_CD, new ItemStack(com.hbm.items.ModItems.plate_cast, 1, Mats.MAT_CDALLOY.id));
			tcOrCdPlateRegistered = true;
		}

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.largeCentrifuge")
			.setup(1200, 20_000)
			.outputItems(new ItemStack(ModBlocks.large_centrifuge))
			.inputItems( // 普通模式
				new ComparableStack(com.hbm.items.ModItems.centrifuge_element, 32),
				new OreDictStack(PLATE_TC_OR_CD, 16),
				new ComparableStack(com.hbm.items.ModItems.battery_pack, 1, ItemBatteryPack.EnumBatteryPack.BATTERY_SODIUM),
				new ComparableStack(com.hbm.items.ModItems.plate_saturnite, 16),
				new OreDictStack(CU.plateWelded(), 8))
			.inputItemsEx( // 昂贵模式：覆盖上面的普通配方
				new ComparableStack(com.hbm.items.ModItems.centrifuge_element, 32),
				new OreDictStack(PLATE_TC_OR_CD, 32),
				new ComparableStack(com.hbm.items.ModItems.battery_pack, 1, ItemBatteryPack.EnumBatteryPack.BATTERY_SODIUM),
				new ComparableStack(com.hbm.items.ModItems.plate_saturnite, 32),
				new OreDictStack(CU.plateWelded(), 16),
				new ComparableStack(com.hbm.items.ModItems.ingot_cft, 4),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 12, EnumExpensiveType.LEAD_PLATING)));

		MakeNTMGreatAgain.LOG.info("Added assembly recipe: large centrifuge");
	}

	/** 高温裂解重油：大型催化化工厂专用，需要 60000 Tu 才会开始加工 **/
	public static void addHeatedCrackingRecipe() {
		if(LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.hotcracking")) return;

		LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.hotcracking", 60_000)
			.setup(600, 50_000)
			.inputFluids(new FluidStack(Fluids.HEAVYOIL, 8_000))
			.outputFluids(new FluidStack(Fluids.BITUMEN, 4_000), new FluidStack(Fluids.SMEAR, 2_000)));

		MakeNTMGreatAgain.LOG.info("Added heated chemical plant recipe: heavy oil cracking at 60000 TU");
	}

	/** 从混合催化分馏塔移植过来的两条高温配方，只保留在大型催化化工厂里 */
	public static void addLargeChemicalFactoryTowerRecipes() {

		// M4 野火淬灭：野火遇水淬成弱化版 NITAN，同时放出超热蒸汽，需要 CMB 催化剂
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.large.balefireQuench")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.large.balefireQuench", 600_000, 3)
				.setup(200, 20_000).setNamed()
				.inputFluids(new FluidStack(Fluids.BALEFIRE, 1_000), new FluidStack(Fluids.WATER, 1_000))
				.outputFluids(new FluidStack(Fluids.NITAN, 500), new FluidStack(Fluids.SUPERHOTSTEAM, 400),
							  new FluidStack(Fluids.HYDROGEN, 300)));
		}

		// M5 毒泥浆热处理：把酸和重金属从洗矿废液里分出来，需要 CMB 催化剂
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.large.watzTreatment")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.large.watzTreatment", 450_000, 3)
				.setup(300, 20_000).setNamed()
				.inputFluids(new FluidStack(Fluids.WATZ, 1_000), new FluidStack(Fluids.STEAM, 1_000))
				.outputItems(new ItemStack(com.hbm.items.ModItems.nuclear_waste, 1))
				.outputFluids(new FluidStack(Fluids.SULFURIC_ACID, 300), new FluidStack(Fluids.VITRIOL, 300),
							  new FluidStack(Fluids.MERCURY, 200), new FluidStack(Fluids.REDMUD, 200)));
		}
	}

	/** 野火 **/
	public static void addBaltFireRecipe() {
		if(LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.BaltFire")) return;
		LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.BaltFire", 600_000)
			.setup(400, 70_000)
			.inputItems(new ComparableStack(com.hbm.items.ModItems.egg_balefire_shard))
			.inputFluids(new FluidStack(ModFluids.TBP_KERO.type, 6000))
			.outputItems(new ItemStack(com.hbm.items.ModItems.powder_balefire, 2))
			.outputFluids(new FluidStack(Fluids.BALEFIRE, 10000)));
		
	}
	/**
	 * 工业合成乙醇两条路线（参照现实工艺，化工厂+搅拌机双注册）：
	 * 简单·乙烯直接水合：600 不饱和烃+1400 水→2000 乙醇（体积守恒）；
	 * 难·合成气两步法：① 500 甲醇+500 合成气→1000 乙酸，② 1000 乙酸+500 氢→1500 乙醇。
	 *   上游甲醇复用 petro.methanol（合成气+氢），整链煤→合成气→甲醇→乙酸→乙醇。
	 */
	public static void addSyntheticEthanolRecipes() {
		FluidType methanol = addonFluid(ModFluids.METHANOL);
		FluidType acetic = addonFluid(ModFluids.ACETIC_ACID);

		if(methanol == Fluids.NONE || acetic == Fluids.NONE) return;

		// 难①：甲醇羰基化制乙酸（合成气提供 CO）
		if(!hasChemRecipe("makentmgreatagain.ethanol.carbonylation")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.ethanol.carbonylation")
				.setNamed()
				.setIcon(com.hbm.items.machine.ItemFluidIcon.make(acetic, 1000))
				.setup(200, 2_000)
				.inputFluids(new FluidStack(methanol, 500), new FluidStack(Fluids.SYNGAS, 500))
				.outputFluids(new FluidStack(acetic, 1_000)));
		}

		// 难②：乙酸加氢制乙醇（1000 乙酸 + 1000 氢 → 1000 乙醇 + 1000 水）
		if(!hasChemRecipe("makentmgreatagain.ethanol.acetic_hydrogenation")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.ethanol.acetic_hydrogenation")
				.setNamed()
				.setIcon(com.hbm.items.machine.ItemFluidIcon.make(Fluids.ETHANOL, 1000))
				.setup(200, 2_000)
				.inputFluids(new FluidStack(acetic, 1_000), new FluidStack(Fluids.HYDROGEN, 1_000))
				.outputFluids(new FluidStack(Fluids.ETHANOL, 1_000), new FluidStack(Fluids.WATER, 1_000)));
		}
	}

	/** 合成乙醇两条配方的搅拌机版本，与化工厂同配比；追加时保留原有条目（register 是整组覆盖） */
	public static void addSyntheticEthanolMixerRecipes() {
		FluidType methanol = addonFluid(ModFluids.METHANOL);
		FluidType acetic = addonFluid(ModFluids.ACETIC_ACID);

		if(methanol == Fluids.NONE || acetic == Fluids.NONE) return;

		// 甲醇羰基化：500 甲醇 + 500 合成气 → 1000 乙酸
		AddonMixerRecipe carbonylation = new AddonMixerRecipe(1_000, 200);
		carbonylation.input1 = new FluidStack(methanol, 500);
		carbonylation.input2 = new FluidStack(Fluids.SYNGAS, 500);
		appendMixerRecipe(acetic, carbonylation);

		// 乙酸加氢：1000 乙酸 + 1000 氢 → 1000 乙醇
		AddonMixerRecipe hydrogenation = new AddonMixerRecipe(1_000, 200);
		hydrogenation.input1 = new FluidStack(acetic, 1_000);
		hydrogenation.input2 = new FluidStack(Fluids.HYDROGEN, 1_000);
		appendMixerRecipe(Fluids.ETHANOL, hydrogenation);
	}

	/** 将化工厂的单流体产物路线同步添加到搅拌机，按原配比并合并同产物配方表。 */
	public static void addChemicalPlantMixerRecipes() {
		FluidType acetic = addonFluid(ModFluids.ACETIC_ACID);
		FluidType po = addonFluid(ModFluids.PROPYLENE_OXIDE);
		FluidType methanol = addonFluid(ModFluids.METHANOL);
		FluidType ammonia = addonFluid(ModFluids.AMMONIA);
		FluidType sodiumSulphite = addonFluid(ModFluids.SODIUM_SULPHITE);
		FluidType goldThiosulfate = addonFluid(ModFluids.GOLD_THIOSULFATE);
		FluidType hf = addonFluid(ModFluids.HYDROFLUORIC_ACID);

		if(acetic != Fluids.NONE) {
			AddonMixerRecipe r = new AddonMixerRecipe(2_000, 240);
			r.input1 = new FluidStack(Fluids.ETHANOL, 2_000);
			r.input2 = new FluidStack(Fluids.WATER, 2_000);
			appendMixerRecipe(acetic, r);
		}
		if(po != Fluids.NONE && methanol != Fluids.NONE) {
			AddonMixerRecipe r = new AddonMixerRecipe(2_000, 150);
			r.input1 = new FluidStack(po, 500);
			r.input2 = new FluidStack(methanol, 1_500);
			appendMixerRecipe(Fluids.SOLVENT, r);
		}
		if(ammonia != Fluids.NONE) {
			AddonMixerRecipe r = new AddonMixerRecipe(1_000, 100);
			r.input1 = new FluidStack(ammonia, 1_000);
			r.input2 = new FluidStack(Fluids.WATER, 500);
			appendMixerRecipe(Fluids.NITRIC_ACID, r);
		}

		if(hf != Fluids.NONE) {
			AddonMixerRecipe uf6 = new AddonMixerRecipe(2_000, 100);
			uf6.input1 = new FluidStack(hf, 1_500);
			uf6.solidInput = new ComparableStack(com.hbm.items.ModItems.powder_yellowcake, 1);
			appendMixerRecipe(Fluids.UF6, uf6);

			AddonMixerRecipe puf6 = new AddonMixerRecipe(1_500, 160);
			puf6.input1 = new FluidStack(hf, 1_500);
			puf6.solidInput = new OreDictStack(com.hbm.inventory.OreDictManager.PU.dust(), 1);
			appendMixerRecipe(Fluids.PUF6, puf6);
		}

		if(po != Fluids.NONE) {
			AddonMixerRecipe coolant = new AddonMixerRecipe(4_000, 100);
			coolant.input1 = new FluidStack(po, 500);
			coolant.input2 = new FluidStack(Fluids.WATER, 1_500);
			coolant.solidInput = new OreDictStack(KNO.dust(), 1);
			appendMixerRecipe(Fluids.COOLANT, coolant);
		}
	}

	/** 搅拌机追加配方：register 会整组覆盖，先判重再合并原数组，重载监听重复调用不叠加 */
	private static void appendMixerRecipe(FluidType out, MixerRecipes.MixerRecipe add) {
		MixerRecipes.MixerRecipe[] existing = MixerRecipes.getOutput(out);
		if(existing != null) {
			for(MixerRecipes.MixerRecipe r : existing) {
				if(r.output == add.output && sameMixerInput(r.input1, add.input1) && sameMixerInput(r.input2, add.input2)
						&& sameMixerSolid(r.solidInput, add.solidInput)) return;
			}
			MixerRecipes.MixerRecipe[] merged = new MixerRecipes.MixerRecipe[existing.length + 1];
			System.arraycopy(existing, 0, merged, 0, existing.length);
			merged[existing.length] = add;
			MixerRecipes.register(out, merged);
		} else {
			MixerRecipes.register(out, add);
		}
	}

	private static boolean sameMixerInput(FluidStack a, FluidStack b) {
		if(a == null || b == null) return a == b;
		return a.type == b.type && a.fill == b.fill;
	}

	private static boolean sameMixerSolid(AStack a, AStack b) {
		if(a == null || b == null) return a == b;
		if(a.stacksize != b.stacksize) return false;
		if(a instanceof ComparableStack && b instanceof ComparableStack) {
			ComparableStack left = (ComparableStack)a;
			ComparableStack right = (ComparableStack)b;
			return left.item == right.item && left.meta == right.meta;
		}
		if(a instanceof OreDictStack && b instanceof OreDictStack)
			return ((OreDictStack)a).name.equals(((OreDictStack)b).name);
		return false;
	}

	/** 正电子：氢胶囊×2 低动量对撞（简单配方），产物正电子胶囊 */
	public static void addPositronAcceleratorRecipe() {
		for(com.hbm.inventory.recipes.ParticleAcceleratorRecipes.ParticleAcceleratorRecipe r
				: com.hbm.inventory.recipes.ParticleAcceleratorRecipes.recipes) {
			if(r.output1 != null && r.output1.getItem() == ModItems.particle_positron) return;
		}
		com.hbm.inventory.recipes.ParticleAcceleratorRecipes.recipes.add(
			new com.hbm.inventory.recipes.ParticleAcceleratorRecipes.ParticleAcceleratorRecipe(
				new ComparableStack(com.hbm.items.ModItems.particle_hydrogen),
				new ComparableStack(com.hbm.items.ModItems.particle_hydrogen),
				100,
				new ItemStack(ModItems.particle_positron),
				null));
	}

	/** 乙酸 **/
	public static void addAceticAcidRecipe() {
		RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.AceticAcid")
			.setup(240, 1_000)
			.inputFluids(new FluidStack(Fluids.ETHANOL, 2000),new FluidStack(Fluids.WATER, 2000))
			.outputFluids(new FluidStack(ModFluids.ACETIC_ACID.type, 2000)));

	}
	/** 有机溶剂 **/
	public static void addEthylAcetateRecipe() {
		RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.EthylAcetateR")
			.setup(240, 1_000)
			.inputFluids(new FluidStack(Fluids.ETHANOL, 4000),new FluidStack(ModFluids.ACETIC_ACID.type, 1500),new FluidStack(Fluids.ACID, 1500))
			.outputFluids(new FluidStack(Fluids.SOLVENT, 6000)));

	}

	/** 环氧丙烷、水、盐酸、高性能溶剂、有机溶剂、冷却液、聚合物锭、硬质塑料锭 */
	public static void addPropyleneOxideRecipes() {

		FluidType po = ModFluids.PROPYLENE_OXIDE.type;
		if(po == null || po == Fluids.NONE) return;

		FluidType acetic = ModFluids.ACETIC_ACID.type;
		FluidType methanol = ModFluids.METHANOL.type;
		FluidType glycerol = ModFluids.GLYCEROL.type;
		FluidType propane = addonFluid(ModFluids.PROPANE);
		FluidType hcl = HBMCompat.hcl();

		// 环氧丙烷上游（丙烷环氧化）：丙烷 + 过氧化氢 → 环氧丙烷 + 水
		if(propane != Fluids.NONE && !hasChemRecipe("makentmgreatagain.po.propane_oxidation")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.po.propane_oxidation")
				.setNamed()
				.setIcon(com.hbm.items.machine.ItemFluidIcon.make(po, 1_500))
				.setup(160, 800)
				.inputFluids(new FluidStack(propane, 1_000), new FluidStack(Fluids.PEROXIDE, 1_000))
				.outputFluids(new FluidStack(po, 1_500), new FluidStack(Fluids.WATER, 1_000)));
		}

		// 环氧丙烷、水、盐酸
		if(!hasChemRecipe("makentmgreatagain.po.chlorohydrin")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.po.chlorohydrin")
				.setup(300, 2_000)
				.inputFluids(new FluidStack(Fluids.PETROLEUM, 2_000), new FluidStack(Fluids.CHLORINE, 500),
							 new FluidStack(Fluids.WATER, 3_000))
				.outputFluids(hcl == Fluids.NONE
					? new FluidStack[] { new FluidStack(po, 4_000), new FluidStack(Fluids.WATER, 1_000) }
					: new FluidStack[] { new FluidStack(po, 4_000), new FluidStack(Fluids.WATER, 1_000), new FluidStack(hcl, 500) }));
		}

		// 环氧丙烷、水
		if(!hasChemRecipe("makentmgreatagain.po.hppo")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.po.hppo")
				.setup(240, 1_500)
				.inputFluids(new FluidStack(Fluids.UNSATURATEDS, 2_000), new FluidStack(Fluids.PEROXIDE, 2_000),
							 new FluidStack(Fluids.WATER, 1_000))
				.outputFluids(new FluidStack(po, 2_000), new FluidStack(Fluids.WATER, 1_000)));
		}

		// 高性能溶剂、水
		if(acetic != Fluids.NONE && methanol != Fluids.NONE && !hasChemRecipe("makentmgreatagain.po.glycolEtherEster")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.po.glycolEtherEster")
				.setup(200, 1_200)
				.inputFluids(new FluidStack(po, 1_000), new FluidStack(methanol, 1_000), new FluidStack(acetic, 500))
				.outputFluids(new FluidStack(Fluids.RADIOSOLVENT, 2_000), new FluidStack(Fluids.WATER, 500)));
		}

		// 有机溶剂
		if(methanol != Fluids.NONE && !hasChemRecipe("makentmgreatagain.po.glycolEther")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.po.glycolEther")
				.setup(150, 1_000)
				.inputFluids(new FluidStack(po, 500), new FluidStack(methanol, 1_500))
				.outputFluids(new FluidStack(Fluids.SOLVENT, 2_000)));
		}

		// 冷却液
		if(!hasChemRecipe("makentmgreatagain.po.coolant")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.po.coolant")
				.setup(100, 600)
				.inputItems(new OreDictStack(KNO.dust()))
				.inputFluids(new FluidStack(po, 500), new FluidStack(Fluids.WATER, 1_500))
				.outputFluids(new FluidStack(Fluids.COOLANT, 4_000)));
		}

		// 聚合物锭
		if(glycerol != Fluids.NONE && !hasChemRecipe("makentmgreatagain.po.polyurethane")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.po.polyurethane")
				.setup(120, 800)
				.inputFluids(new FluidStack(po, 800), new FluidStack(glycerol, 200), new FluidStack(Fluids.PHOSGENE, 400))
				.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_polymer, 12)));
		}

		// 硬质塑料锭
		if(!hasChemRecipe("makentmgreatagain.po.polycarbonate")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.po.polycarbonate")
				.setup(100, 1_000)
				.inputFluids(new FluidStack(po, 500), new FluidStack(Fluids.CARBONDIOXIDE, 500),
							 new FluidStack(Fluids.XYLENE, 500))
				.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_pc, 1)));
		}
	}


	/** 矿典 dustSalt；没有就返回 null，调用方跳过整条支线。 */
	private static AStack findSalt() {
		if(OreDictionary.getOres("dustSalt").isEmpty()) {
			MakeNTMGreatAgain.LOG.warn("矿典里没有 dustSalt，跳过需要盐粉的配方");
			return null;
		}
		return new OreDictStack("dustSalt");
	}

	/** 盐水 */
	public static void addSaltWaterRecipe() {
		AStack salt = findSalt();
		if(salt == null) return;

		RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.saltWater")
			.setup(60, 500)
			.inputItems(salt)
			.inputFluids(new FluidStack(Fluids.WATER, 1000))
			.outputFluids(new FluidStack(ModFluids.SALT_WATER.type, 1000)));

		MakeNTMGreatAgain.LOG.info("Added chemical plant recipe: water + dustSalt -> salt water");
	}

	/** 盐酸 */
	public static void addHCLChemicalPlantRecipe() {
		FluidType hcl = HBMCompat.hcl();
		if(hcl == Fluids.NONE) return;
		if(hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.hcl")) return;
		// 宿主已有盐酸配方时不重复注册
		if(hostProducesFluid(ChemicalPlantRecipes.INSTANCE, hcl)) {
			MakeNTMGreatAgain.LOG.info("宿主已有盐酸配方，附属不再注册");
			return;
		}

		RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.hcl")
			.setup(250, 100)
			.inputFluids(new FluidStack(Fluids.HYDROGEN, 300), new FluidStack(Fluids.CHLORINE, 1_000))
			.outputFluids(new FluidStack(hcl, 400)));
	}
	
	/** 盐粉 */
	public static void addSaltFromSandRecipe() {
		ComparableStack key = new ComparableStack(ModBlocks.Block_Salt_Contain_Sand);
		if(CentrifugeRecipes.recipes.containsKey(key)) return;
		CentrifugeRecipes.recipes.put(
			key,
			new ItemStack[] {
				new ItemStack(ModItems.powder_salt, 4) });
	}

	/** 盐粉、氧化铁粉 */
	public static void addSaltFromRedSandRecipe() {
		ComparableStack key = new ComparableStack(ModBlocks.Block_Salt_Contain_Red_Sand);
		if(CentrifugeRecipes.recipes.containsKey(key)) return;
		CentrifugeRecipes.recipes.put(
			key,
			new ItemStack[] {
				new ItemStack(ModItems.powder_salt, 2) ,
				new ItemStack(ModItems.powder_oxidate_iron, 1)
			});
	}

	/** 氧化铁粉 */
	public static void addIronFromRedSandRecipe() {
		if(CentrifugeRecipes.recipes.containsKey(new ComparableStack(Blocks.sand, 1, 1))) return;

		CentrifugeRecipes.recipes.put(
			new ComparableStack(Blocks.sand, 1, 1),     // 1 个红沙,
			new ItemStack[] {
				new ItemStack(ModItems.powder_oxidate_iron, 1)
			});
	}

	/** 盐粉 */
	public static void addSaltFromGravelRecipe() {
		ComparableStack key = new ComparableStack(ModBlocks.Block_Salt_Contain_Gravel);
		if(CentrifugeRecipes.recipes.containsKey(key)) return;
		CentrifugeRecipes.recipes.put(
			key,
			new ItemStack[] {
				new ItemStack(ModItems.powder_salt, 4) });
	}
	
	// 已有 HCL 电解配方就不覆盖：表键是流体对象，put 会顶掉宿主那条
	public static void addHCLElectrolyserRecipe() {
		FluidType hcl = HBMCompat.hcl();
		if (hcl == Fluids.NONE) {
			MakeNTMGreatAgain.LOG.warn("盐酸(HCL)尚未就绪，电解槽 HCL 配方本次跳过");
			return;
		}
		if (ElectrolyserFluidRecipes.getRecipe(hcl) != null) {
			MakeNTMGreatAgain.LOG.info("此 HBM 版本已有盐酸电解配方，附属不再覆盖");
			return;
		}

		ElectrolyserFluidRecipes.recipes.put(hcl,
			new ElectrolyserFluidRecipes.ElectrolysisRecipe(1000,
				new FluidStack(Fluids.CHLORINE, 500),
				new FluidStack(Fluids.HYDROGEN, 500)));
	}
	/** 氯气、液氢 */
	public static void addSaltWaterElectrolyserRecipe() {
		FluidType brine = ModFluids.SALT_WATER.type;
		if (brine == null || brine == Fluids.NONE) return;
		if (ElectrolyserFluidRecipes.getRecipe(brine) != null) return;

		ElectrolyserFluidRecipes.recipes.put(brine,
			new ElectrolyserFluidRecipes.ElectrolysisRecipe(1000,
				new FluidStack(Fluids.CHLORINE, 250),
				new FluidStack(Fluids.HYDROGEN, 450)));
	}
	/** 盐水 */
	public static void addSaltWaterMixerRecipe() {
		AStack salt = findSalt();
		if(salt == null) return;
		// 搅拌机表键是产物流体，register 是整数组 put：已有同产物配方（含其它模组的）不覆盖
		if(ModFluids.SALT_WATER.type == null || MixerRecipes.getOutput(ModFluids.SALT_WATER.type) != null) return;

		AddonMixerRecipe recipe = new AddonMixerRecipe(1000, 100);
		recipe.input1 = new FluidStack(Fluids.WATER, 1000);
		recipe.solidInput = salt;

		MixerRecipes.register(ModFluids.SALT_WATER.type, recipe);
		MakeNTMGreatAgain.LOG.info("Added mixer recipe: water + dustSalt -> salt water");
	}

	/** 盐酸 */
	public static void addHCLMixerRecipe() {
		FluidType hcl = HBMCompat.hcl();
		if(hcl == Fluids.NONE) return;
		if(MixerRecipes.getOutput(hcl) != null) return;

		AddonMixerRecipe recipe = new AddonMixerRecipe(400, 50);
		recipe.input1 = new FluidStack(Fluids.HYDROGEN, 300);
		recipe.input2 = new FluidStack(Fluids.CHLORINE, 1000);

		MixerRecipes.register(hcl, recipe);
	}

	/** 子类只为了拿到 protected 构造器。 */
	private static class AddonMixerRecipe extends MixerRecipes.MixerRecipe {
		AddonMixerRecipe(int output, int duration) { super(output, duration); }
	}

	/** 碳化钨粉 */
	public static void addTungstenCarbideRecipe() {
		if(LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.tungstenCarbide")) return;
		LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.tungstenCarbide", 400_000)
			.setup(1200, 100_00)
			.inputItems(
				new ComparableStack(ModItems.powder_graphite),
				new ComparableStack(com.hbm.items.ModItems.powder_tungsten))
			.inputFluids(new FluidStack(Fluids.OXYHYDROGEN, 2000))
			.outputItems(new ItemStack(ModItems.powder_carbon_tungsten_mixture, 2)));

		MakeNTMGreatAgain.LOG.info("Added chemical plant recipe: ethanol + graphite + tungsten powder -> 2x tungsten carbide powder");
	}
	/** 高级粉碎机 */
	public static void addShredderAssemblyRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.alloyShredder")) return;
		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.alloyShredder")
			.setup(900, 5_000)
			.outputItems(new ItemStack(com.makentmgreatagain.init.ModBlocks.block_alloy_shredder))
			.inputItems(
				new OreDictStack(ANY_RESISTANTALLOY.ingot(), 8),
				new OreDictStack(DESH.ingot(), 4),
				new OreDictStack(STEEL.plateCast(), 4),
				new OreDictStack(W.bolt(), 16),
				new ComparableStack(com.hbm.items.ModItems.motor_desh, 4)));

		MakeNTMGreatAgain.LOG.info("Added assembly recipe: 8x resistant alloy ingot + 4x desh ingot + 4x cast steel plate + 16x tungsten bolt -> alloy shredder");
	}

	/** 工业种植站：土壤基座、铸钢/铝框架与聚合物舱体；昂贵版增加铆接钢板。 */
	public static void addIndustrialCultivationStationAssemblyRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.industrialCultivationStation")) return;
		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.industrialCultivationStation")
			.setup(1200, 20_000)
			.outputItems(new ItemStack(ModBlocks.industrial_cultivation_station))
			.inputItems(
				new ComparableStack(Blocks.dirt, 24),
				new OreDictStack(STEEL.plateCast(), 16),
				new OreDictStack(AL.plate(), 32),
				new OreDictStack(ANY_PLASTIC.ingot(), 16))
			.inputItemsEx(
				new ComparableStack(Blocks.dirt, 24),
				new OreDictStack(STEEL.plateCast(), 32),
				new OreDictStack(AL.plate(), 64),
				new OreDictStack(ANY_PLASTIC.ingot(), 32),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 4, EnumExpensiveType.STEEL_PLATING)));
	}

	/** 工业燃气轮机：照工业内燃机(ass.combustiongen)的料单大幅加码（×4），另加 4 个钛汽轮转子 */
	public static void addGasTurbineAssemblyRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.gasTurbine")) return;
		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.gasTurbine")
			.setup(1200, 20_000)
			.outputItems(new ItemStack(ModBlocks.industrial_gas_turbine))
			.inputItems(
				new OreDictStack(STEEL.plate(), 64),
				new OreDictStack(CU.ingot(), 48),
				new OreDictStack(GOLD.wireDense(), 32),
				new ComparableStack(com.hbm.items.ModItems.canister_empty, 16),
				new ComparableStack(com.hbm.items.ModItems.circuit, 4, EnumCircuitType.BASIC),
				new ComparableStack(com.hbm.items.ModItems.turbine_titanium, 4),
				new ComparableStack(com.hbm.items.ModItems.ingot_rubber, 16))
			.inputItemsEx( // 昂贵模式：照内燃机替换思路（重型框架+大型电路板、金线翻倍），钛转子保留
				new OreDictStack(STEEL.plate(), 64),
				new OreDictStack(CU.ingot(), 48),
				new OreDictStack(GOLD.wireDense(), 64),
				new ComparableStack(com.hbm.items.ModItems.canister_empty, 16),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 8, EnumExpensiveType.HEAVY_FRAME),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 4, EnumExpensiveType.CIRCUIT),
				new ComparableStack(com.hbm.items.ModItems.turbine_titanium, 4),
				new ComparableStack(com.hbm.items.ModItems.ingot_rubber, 32)));

		MakeNTMGreatAgain.LOG.info("Added assembly recipe: industrial gas turbine (combustion engine x4 materials + 4x titanium turbine rotor)");
	}

	/** 超临界磁流体膨胀发电机：threx块+铸造铋/砷青铜板+量子处理单元+致密BSCCO线圈+致密磁化钨线；昂贵加塑料板/青铜结构件 */
	public static void addSupercriticalMHDAssemblyRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.supercriticalMHD")) return;
		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.supercriticalMHD")
			.setup(1200, 20_000)
			.outputItems(new ItemStack(ModBlocks.supercritical_mhd_generator))
			.inputItems(
				new ComparableStack(ModBlocks.threx_casing, 16),
				new OreDictStack(ANY_BISMOIDBRONZE.plateCast(), 32),
				new ComparableStack(com.hbm.items.ModItems.circuit, 4, EnumCircuitType.QUANTUM),
				new OreDictStack(BSCCO.wireDense(), 64),
				new OreDictStack(MAGTUNG.wireDense(), 64))
			.inputItemsEx( // 昂贵模式：threx/量子翻倍，另加塑料板+青铜结构件
				new ComparableStack(ModBlocks.threx_casing, 32),
				new OreDictStack(ANY_BISMOIDBRONZE.plateCast(), 32),
				new ComparableStack(com.hbm.items.ModItems.circuit, 16, EnumCircuitType.QUANTUM),
				new OreDictStack(BSCCO.wireDense(), 64),
				new OreDictStack(MAGTUNG.wireDense(), 64),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 32, EnumExpensiveType.PLASTIC),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 16, EnumExpensiveType.BRONZE_TUBES)));
	}

	/** 大型火力发电站：正常 16铸造钢板+8焊接钢板+16聚合物(或电木)+32耐火砖；昂贵翻倍另加4铆接固定钢板 */
	public static void addThermalStationAssemblyRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.thermalStation")) return;
		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.thermalStation")
			.setup(1200, 20_000)
			.outputItems(new ItemStack(ModBlocks.large_thermal_power_station))
			.inputItems(
				new OreDictStack(STEEL.plateCast(), 32),
				new OreDictStack(STEEL.plateWelded(), 16),
				new OreDictStack(ANY_PLASTIC.ingot(), 16),
				new ComparableStack(com.hbm.items.ModItems.ingot_firebrick, 32))
			.inputItemsEx( // 昂贵模式：板材/聚合物/耐火砖翻倍，另加 4 铆接固定钢板
				new OreDictStack(STEEL.plateCast(), 48),
				new OreDictStack(STEEL.plateWelded(), 32),
				new OreDictStack(ANY_PLASTIC.ingot(), 32),
				new ComparableStack(com.hbm.items.ModItems.ingot_firebrick, 64),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 4, EnumExpensiveType.STEEL_PLATING)));

		MakeNTMGreatAgain.LOG.info("Added assembly recipe: large thermal power station (normal / expensive)");
	}

	/** 工业发酵器（装配机，双模式）：正常 16电木/聚合物锭+8铸造钢板+16铜板+4马达+8加热线圈；昂贵 16电木/聚合物锭+8焊接钢板+32铜板+8马达+8加热线圈+3铆接固定钢板 */
	public static void addIndustrialFermenterAssemblyRecipe() {
		if(ModBlocks.machine_industrial_fermenter == null) return;
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.industrialFermenter")) return;
		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.industrialFermenter")
			.setup(300, 1_500)
			.outputItems(new ItemStack(ModBlocks.machine_industrial_fermenter))
			.inputItems(
				new OreDictStack(ANY_PLASTIC.ingot(), 16),
				new OreDictStack(STEEL.plateCast(), 8),
				new OreDictStack(CU.plate(), 16),
				new ComparableStack(com.hbm.items.ModItems.motor, 4),
				new ComparableStack(com.hbm.items.ModItems.coil_tungsten, 8))
			.inputItemsEx(
				new OreDictStack(ANY_PLASTIC.ingot(), 16),
				new OreDictStack(STEEL.plateWelded(), 8),
				new OreDictStack(CU.plate(), 32),
				new ComparableStack(com.hbm.items.ModItems.motor, 8),
				new ComparableStack(com.hbm.items.ModItems.coil_tungsten, 8),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 3, EnumExpensiveType.STEEL_PLATING)));

		MakeNTMGreatAgain.LOG.info("Added assembly recipe: industrial fermenter (normal / expensive)");
	}

	/** 工业酿造机（装配机，双模式）：正常 16铸造钢板+16加热线圈+16钢螺栓+8铝壳；昂贵 32铸造钢板+16加热线圈+16钢螺栓+16铝壳+3铆接固定钢板 */
	public static void addIndustrialBrewerAssemblyRecipe() {
		if(ModBlocks.machine_industrial_brewer == null) return;
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.industrialBrewer")) return;
		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.industrialBrewer")
			.setup(300, 1_500)
			.outputItems(new ItemStack(ModBlocks.machine_industrial_brewer))
			.inputItems(
				new OreDictStack(STEEL.plateCast(), 16),
				new ComparableStack(com.hbm.items.ModItems.coil_tungsten, 16),
				new OreDictStack(STEEL.bolt(), 16),
				new OreDictStack(AL.shell(), 8))
			.inputItemsEx(
				new OreDictStack(STEEL.plateCast(), 32),
				new ComparableStack(com.hbm.items.ModItems.coil_tungsten, 16),
				new OreDictStack(STEEL.bolt(), 16),
				new OreDictStack(AL.shell(), 16),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 3, EnumExpensiveType.STEEL_PLATING)));

		MakeNTMGreatAgain.LOG.info("Added assembly recipe: industrial brewer (normal / expensive)");
	}

	/**
	 * 模块化精馏塔全套 10 种结构块装配机配方（定位在橡胶 + 催化裂化之后的中期化工）。
	 * 钢板、铜板、铅板、橡胶与基础电路为主，外壳/观察窗/塔盘成批产出便于搭建高塔。
	 */
	public static void addDistillTowerAssemblyRecipes() {
		if(ModBlocks.distill_controller == null) return;

		// 1. 精馏塔控制器 x1
		if(!hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.distill.controller")) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.distill.controller")
				.setup(300, 1_500)
				.outputItems(new ItemStack(ModBlocks.distill_controller, 1))
				.inputItems(
					new OreDictStack(STEEL.plateCast(), 8),
					new OreDictStack(RUBBER.ingot(), 4),
					new ComparableStack(com.hbm.items.ModItems.circuit, 2, EnumCircuitType.BASIC),
					new ComparableStack(com.hbm.items.ModItems.motor, 2),
					new OreDictStack(CU.plate(), 6)));
		}

		// 2. 精馏塔外壳 x4
		if(ModBlocks.distill_casing != null && !hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.distill.casing")) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.distill.casing")
				.setup(120, 800)
				.outputItems(new ItemStack(ModBlocks.distill_casing, 4))
				.inputItems(
					new OreDictStack(STEEL.plate(), 6),
					new OreDictStack(RUBBER.ingot(), 2),
					new OreDictStack(STEEL.bolt(), 4)));
		}

		// 3. 精馏塔观察窗 x4
		if(ModBlocks.distill_glass != null && !hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.distill.glass")) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.distill.glass")
				.setup(120, 800)
				.outputItems(new ItemStack(ModBlocks.distill_glass, 4))
				.inputItems(
					new OreDictStack(STEEL.plate(), 4),
					new OreDictStack(RUBBER.ingot(), 2),
					new ComparableStack(com.hbm.blocks.ModBlocks.glass_lead, 4)));
		}

		// 4. 精馏塔接口 x2
		if(ModBlocks.distill_port != null && !hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.distill.port")) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.distill.port")
				.setup(160, 1_000)
				.outputItems(new ItemStack(ModBlocks.distill_port, 2))
				.inputItems(
					new OreDictStack(STEEL.plateCast(), 4),
					new OreDictStack(RUBBER.ingot(), 2),
					new OreDictStack(CU.plate(), 4),
					new OreDictStack(AL.shell(), 2)));
		}

		// 5. 再沸器模块 x1
		if(ModBlocks.distill_reboiler != null && !hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.distill.reboiler")) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.distill.reboiler")
				.setup(200, 1_200)
				.outputItems(new ItemStack(ModBlocks.distill_reboiler, 1))
				.inputItems(
					new OreDictStack(STEEL.plateCast(), 4),
					new OreDictStack(CU.plate(), 6),
					new ComparableStack(com.hbm.items.ModItems.coil_tungsten, 4),
					new OreDictStack(RUBBER.ingot(), 2)));
		}

		// 6. 泡罩塔盘模块 x4
		if(ModBlocks.distill_tray != null && !hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.distill.tray")) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.distill.tray")
				.setup(140, 900)
				.outputItems(new ItemStack(ModBlocks.distill_tray, 4))
				.inputItems(
					new OreDictStack(STEEL.plate(), 6),
					new OreDictStack(AL.plate(), 4),
					new OreDictStack(RUBBER.ingot(), 2),
					new OreDictStack(STEEL.bolt(), 4)));
		}

		// 7. 铜网脱硫层 x2
		if(ModBlocks.distill_packing_copper != null && !hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.distill.packing_copper")) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.distill.packing_copper")
				.setup(160, 1_000)
				.outputItems(new ItemStack(ModBlocks.distill_packing_copper, 2))
				.inputItems(
					new OreDictStack(CU.plate(), 8),
					new OreDictStack(STEEL.plate(), 2),
					new OreDictStack(RUBBER.ingot(), 1),
					new OreDictStack(ANY_HARDPLASTIC.ingot(), 4)));
		}

		// 8. 铅炭净化层 x2
		if(ModBlocks.distill_packing_lead != null && !hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.distill.packing_lead")) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.distill.packing_lead")
				.setup(160, 1_000)
				.outputItems(new ItemStack(ModBlocks.distill_packing_lead, 2))
				.inputItems(
					new OreDictStack(com.hbm.inventory.OreDictManager.PB.plate(), 6),
					new ComparableStack(Items.coal, 8, 1),
					new OreDictStack(STEEL.plate(), 2),
					new OreDictStack(RUBBER.ingot(), 1),
					new OreDictStack(com.hbm.inventory.OreDictManager.MAGTUNG.wireFine(), 16)));
		}

		// 9. 顶部冷凝器模块 x1
		if(ModBlocks.distill_condenser != null && !hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.distill.condenser")) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.distill.condenser")
				.setup(200, 1_200)
				.outputItems(new ItemStack(ModBlocks.distill_condenser, 1))
				.inputItems(
					new OreDictStack(STEEL.plateCast(), 4),
					new OreDictStack(CU.plate(), 6),
					new OreDictStack(AL.plate(), 6),
					new OreDictStack(RUBBER.ingot(), 2)));
		}

		// 10. 真空抽气泵 x1
		if(ModBlocks.distill_vacuum != null && !hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.distill.vacuum")) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.distill.vacuum")
				.setup(220, 1_400)
				.outputItems(new ItemStack(ModBlocks.distill_vacuum, 1))
				.inputItems(
					new OreDictStack(STEEL.plateCast(), 4),
					new ComparableStack(com.hbm.items.ModItems.motor_bismuth, 2),
					new OreDictStack(RUBBER.ingot(), 4),
					new ComparableStack(com.hbm.items.ModItems.circuit, 1, EnumCircuitType.BASIC)));
		}

		MakeNTMGreatAgain.LOG.info("Added assembly recipes: modular distillation column (10 blocks)");
	}

	/**
	 * 余热管道（5×5×5 全连接管道方块）装配机配方，双模式。
	 *
	 * <p>普通模式：32 钢板 + 32 铜板 + 16 钢螺栓；
	 * 昂贵模式：32 钢板 + 32 铜板 + 32 钢螺栓 + 3 铆接固定钢板。</p>
	 */
	public static void addHotGasDuctAssemblyRecipe() {
		if(ModBlocks.hot_gas_duct == null) return;
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.hotGasDuct")) return;

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.hotGasDuct")
			.setup(300, 1_000)
			.outputItems(new ItemStack(ModBlocks.hot_gas_duct))
			.inputItems( // 普通模式
				new OreDictStack(STEEL.plate(), 32),
				new OreDictStack(CU.plate(), 32),
				new OreDictStack(STEEL.bolt(), 16))
			.inputItemsEx( // 昂贵模式：覆盖上面的普通配方
				new OreDictStack(STEEL.plate(), 32),
				new OreDictStack(CU.plate(), 32),
				new OreDictStack(STEEL.bolt(), 32),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 3, EnumExpensiveType.STEEL_PLATING)));

		MakeNTMGreatAgain.LOG.info("Added assembly recipe: hot gas duct (normal / expensive)");
	}

	/**
	 * 余热锅炉（7×11×20 无 GUI 多方块）装配机配方，双模式。
	 *
	 * <p>普通模式：32 铜板 + 16 铜壳 + 16 钢螺栓 + 16 钢格栅 + 32 焊接钢板；
	 * 昂贵模式：32 铜板 + 16 铜壳 + 32 钢螺栓 + 16 钢格栅 + 32 焊接钢板 + 4 重型框架。</p>
	 */
	public static void addHeatRecoverySteamGeneratorAssemblyRecipe() {
		if(ModBlocks.heat_recovery_steam_generator == null) return;
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.heatRecoverySteamGenerator")) return;

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.heatRecoverySteamGenerator")
			.setup(600, 5_000)
			.outputItems(new ItemStack(ModBlocks.heat_recovery_steam_generator))
			.inputItems( // 普通模式
				new OreDictStack(CU.plate(), 32),
				new OreDictStack(CU.shell(), 16),
				new OreDictStack(STEEL.bolt(), 16),
				new ComparableStack(com.hbm.blocks.ModBlocks.steel_grate, 16),
				new OreDictStack(STEEL.plateWelded(), 32))
			.inputItemsEx( // 昂贵模式：覆盖上面的普通配方
				new OreDictStack(CU.plate(), 32),
				new OreDictStack(CU.shell(), 16),
				new OreDictStack(STEEL.bolt(), 32),
				new ComparableStack(com.hbm.blocks.ModBlocks.steel_grate, 16),
				new OreDictStack(STEEL.plateWelded(), 32),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 4, EnumExpensiveType.HEAVY_FRAME)));

		MakeNTMGreatAgain.LOG.info("Added assembly recipe: heat recovery steam generator (normal / expensive)");
	}

	/** 尾气处理装置（11×12×12 无 GUI 多方块）装配机配方，双模式。 */
	public static void addExhaustTreatmentUnitAssemblyRecipe() {
		if(ModBlocks.exhaust_treatment_unit == null) return;
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.exhaustTreatmentUnit")) return;

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.exhaustTreatmentUnit")
			.setup(600, 5_000)
			.outputItems(new ItemStack(ModBlocks.exhaust_treatment_unit))
			.inputItems(
				new OreDictStack(com.hbm.inventory.OreDictManager.PB.plate(), 24),
				new OreDictStack(STEEL.shell(), 16),
				new OreDictStack(STEEL.bolt(), 16),
				new ComparableStack(com.hbm.blocks.ModBlocks.steel_grate, 12),
				new OreDictStack(STEEL.plateWelded(), 24))
			.inputItemsEx(
				new OreDictStack(com.hbm.inventory.OreDictManager.PB.plate(), 24),
				new OreDictStack(STEEL.shell(), 16),
				new OreDictStack(STEEL.bolt(), 32),
				new ComparableStack(com.hbm.blocks.ModBlocks.steel_grate, 12),
				new OreDictStack(STEEL.plateWelded(), 24),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 4, EnumExpensiveType.HEAVY_FRAME)));

		MakeNTMGreatAgain.LOG.info("Added assembly recipe: exhaust treatment unit (normal / expensive)");
	}

	/** 化学工厂：石油/煤/褐煤焦炭 + 2000mb氢气 + 2000mb水 → 4000mb合成气（仅限这三种焦炭） */
	public static void addCokeSyngasRecipes() {
		addCokeSyngas("makentmgreatagain.syngas.petcoke", new ComparableStack(com.hbm.items.ModItems.coke, 1, com.hbm.items.ItemEnums.EnumCokeType.PETROLEUM));
		addCokeSyngas("makentmgreatagain.syngas.coalcoke", new ComparableStack(com.hbm.items.ModItems.coke, 1, com.hbm.items.ItemEnums.EnumCokeType.COAL));
		addCokeSyngas("makentmgreatagain.syngas.lignitecoke", new ComparableStack(com.hbm.items.ModItems.coke, 1, com.hbm.items.ItemEnums.EnumCokeType.LIGNITE));
	}

	private static void addCokeSyngas(String name, ComparableStack coke) {
		if(hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, name)) return;
		RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe(name)
			.setup(200, 1_000)
			.inputItems(coke)
			.inputFluids(new FluidStack(Fluids.HYDROGEN, 2_000), new FluidStack(Fluids.WATER, 2_000))
			.outputFluids(new FluidStack(Fluids.SYNGAS, 4_000)));
	}

	/** 海面立管钻机 */
	public static void addSeaRiseRigRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.riserrig")) return;
		GenericRecipe recipe = new GenericRecipe("makentmgreatagain.riserrig")
			.setup(1200, 20_000)
			.outputItems(new ItemStack(ModBlocks.riser_rig))
			.inputItems(
				new OreDictStack(ANY_RESISTANTALLOY.plateWelded(), 16),
				new ComparableStack(com.hbm.items.ModItems.motor_bismuth, 2),
				new ComparableStack(com.hbm.blocks.ModBlocks.steel_poles, 32),
				new ComparableStack(com.hbm.blocks.ModBlocks.concrete_rebar, 64),
				new ComparableStack(com.hbm.items.ModItems.drill_titanium, 4));

		if(GeneralConfig.enableExpensiveMode) {
			recipe.inputItems( // 昂贵模式 //
				new OreDictStack(ANY_RESISTANTALLOY.plateWelded(), 32),
				new ComparableStack(com.hbm.items.ModItems.motor_bismuth, 2),
				new ComparableStack(com.hbm.blocks.ModBlocks.steel_poles, 64),
				new ComparableStack(com.hbm.blocks.ModBlocks.concrete_rebar, 64),
				new ComparableStack(com.hbm.items.ModItems.drill_titanium, 4),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 4, EnumExpensiveType.HEAVY_FRAME),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 4, EnumExpensiveType.STEEL_PLATING));
			
		}
		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, recipe);

		MakeNTMGreatAgain.LOG.info("Added assembly recipe: riser rig");
	}
		
	/** 环境地下泵 */
	public static void addEnvironmentPumpAssemblyRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.environmentPump")) return;

		GenericRecipe recipe = new GenericRecipe("makentmgreatagain.environmentPump")
			.setup(1100, 10_000)
			.outputItems(new ItemStack(ModBlocks.environment_pump))
			.inputItems(
				new ComparableStack(com.hbm.items.ModItems.motor_bismuth, 2),
				new OreDictStack(ANY_RESISTANTALLOY.plateWelded(), 8),
				new ComparableStack(com.hbm.items.ModItems.flywheel_beryllium, 2),
				new ComparableStack(com.hbm.blocks.ModBlocks.steel_poles, 8),
				new ComparableStack(com.hbm.items.ModItems.plate_dura_steel, 16));

		if(GeneralConfig.enableExpensiveMode) {
			recipe.inputItems( // 昂贵模式 //
				new ComparableStack(com.hbm.items.ModItems.motor_bismuth, 2),
				new OreDictStack(ANY_RESISTANTALLOY.plateWelded(), 8),
				new ComparableStack(com.hbm.items.ModItems.flywheel_beryllium, 2),
				new ComparableStack(com.hbm.blocks.ModBlocks.steel_poles, 8),
				new ComparableStack(com.hbm.items.ModItems.plate_dura_steel, 16),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 4, EnumExpensiveType.HEAVY_FRAME));
		}

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, recipe);

		MakeNTMGreatAgain.LOG.info("Added assembly recipe: environment pump");
	}

	/** 大型储罐 */
	public static void addBat9000AssemblyRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.bat9000Reborn")) return;

		GenericRecipe recipe = new GenericRecipe("makentmgreatagain.bat9000Reborn")
			.setup(200, 100)
			.outputItems(new ItemStack(com.makentmgreatagain.init.ModBlocks.block_bat9000_reborn))
			.inputItems(
				new OreDictStack(ANY_RESISTANTALLOY.plateCast(), 4),
				new OreDictStack(STEEL.plate(), 16),
				new OreDictStack(STEEL.shell(), 4),
				new ComparableStack(com.hbm.blocks.ModBlocks.steel_scaffold, 16),
				new ComparableStack(com.hbm.blocks.ModBlocks.glass_quartz, 4));

		if(GeneralConfig.enableExpensiveMode) {
			recipe.inputItems( // 昂贵模式 / 
				new OreDictStack(ANY_RESISTANTALLOY.plateCast(), 4),
				new OreDictStack(STEEL.plate(), 16),
				new OreDictStack(STEEL.shell(), 4),
				new ComparableStack(com.hbm.blocks.ModBlocks.steel_scaffold, 16),
				new ComparableStack(com.hbm.blocks.ModBlocks.glass_quartz, 4),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 4, EnumExpensiveType.HEAVY_FRAME));
		}

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, recipe);
	}

	/** 集成式换热加热器 */
	public static void addHeatexRebornAssemblyRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.heatexReborn")) return;
		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.heatexReborn")
			.setup(600, 5_000)
			.outputItems(new ItemStack(ModBlocks.heatex_reborn))
			.inputItems(
				new OreDictStack(CU.plate(), 16),
				new OreDictStack(STEEL.plateCast(), 8),
				new OreDictStack(STEEL.shell(), 6),
				new OreDictStack(CU.plateCast(), 8),
				new ComparableStack(com.hbm.items.ModItems.motor_desh, 4),
				new OreDictStack(W.bolt(), 32)));

		MakeNTMGreatAgain.LOG.info("Added assembly recipe: heatex reborn");
	}

	/** 小型电解机 */
	public static void addElectrolyzerRebornAssemblyRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.electrolyzerReborn")) return;
		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.electrolyzerReborn")
			.setup(600, 5_000)
			.outputItems(new ItemStack(ModBlocks.electrolyzer_reborn))
			.inputItems( // 普通模式
				new OreDictStack(STEEL.plateCast(), 4),
				new OreDictStack(RUBBER.ingot(), 4),
				new ComparableStack(com.hbm.items.ModItems.coil_gold, 16),
				new ComparableStack(com.hbm.items.ModItems.circuit, 8, EnumCircuitType.ANALOG),
				new OreDictStack(AL.shell(), 4),
				new ComparableStack(com.hbm.items.ModItems.arc_electrode, 1, com.hbm.items.machine.ItemArcElectrode.EnumElectrodeType.GRAPHITE.ordinal()))
			.inputItemsEx( // 昂贵模式：覆盖上面的普通配方
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 8, EnumExpensiveType.STEEL_PLATING),
				new OreDictStack(RUBBER.ingot(), 16),
				new ComparableStack(com.hbm.items.ModItems.coil_gold, 16),
				new ComparableStack(com.hbm.items.ModItems.circuit, 8, EnumCircuitType.ANALOG),
				new OreDictStack(AL.shell(), 4),
				new ComparableStack(com.hbm.items.ModItems.arc_electrode, 1, com.hbm.items.machine.ItemArcElectrode.EnumElectrodeType.GRAPHITE.ordinal())));

		MakeNTMGreatAgain.LOG.info("Added assembly recipe: electrolyzer reborn");
	}

	/**
	 * 混合催化分馏塔。
	 *
	 * <p>普通模式：8 焊接锝钢合金板 + 32 焊接高速钢板 + 64 钨螺栓 + 64 钢壳 + 64 钢脚手架；
	 * 昂贵模式在此基础上再加 8 重型框架 + 3 防辐射镀层（铅镀层）。</p>
	 */
	public static void addHybridFractionTowerAssemblyRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.hybridFractionTower")) return;

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.hybridFractionTower")
			.setup(1200, 10_000)
			.outputItems(new ItemStack(ModBlocks.machine_hybrid_catalytic_fraction_tower))
			.inputItems( // 普通模式
				new OreDictStack(TCALLOY.plateWelded(), 8),
				new OreDictStack(STEEL.plateWelded(), 32),
				new OreDictStack(W.bolt(), 64),
				new OreDictStack(STEEL.shell(), 64),
				new ComparableStack(com.hbm.blocks.ModBlocks.steel_scaffold, 64))
			.inputItemsEx( // 昂贵模式：覆盖上面的普通配方
				new OreDictStack(TCALLOY.plateWelded(), 8),
				new OreDictStack(STEEL.plateWelded(), 32),
				new OreDictStack(W.bolt(), 64),
				new OreDictStack(STEEL.shell(), 64),
				new ComparableStack(com.hbm.blocks.ModBlocks.steel_scaffold, 64),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 8, EnumExpensiveType.HEAVY_FRAME),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 3, EnumExpensiveType.LEAD_PLATING)));

		MakeNTMGreatAgain.LOG.info("Added assembly recipe: hybrid catalytic fractionating tower");
	}

	/** 电弧加热器 */
	public static void addArcHeaterAssemblyRecipe() {
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.arcHeater")) return;
		
		ComparableStack electrode1 = new ComparableStack(com.hbm.items.ModItems.arc_electrode, 1, com.hbm.items.machine.ItemArcElectrode.EnumElectrodeType.SATURNITE.ordinal());
		ComparableStack electrode2 = new ComparableStack(com.hbm.items.ModItems.arc_electrode, 1, com.hbm.items.machine.ItemArcElectrode.EnumElectrodeType.SATURNITE.ordinal());
		ComparableStack electrode3 = new ComparableStack(com.hbm.items.ModItems.arc_electrode, 1, com.hbm.items.machine.ItemArcElectrode.EnumElectrodeType.SATURNITE.ordinal());
		ComparableStack electrode4 = new ComparableStack(com.hbm.items.ModItems.arc_electrode, 1, com.hbm.items.machine.ItemArcElectrode.EnumElectrodeType.SATURNITE.ordinal());

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.arcHeater")
			.setup(600, 5_000)
			.outputItems(new ItemStack(ModBlocks.arc_heater))
			.inputItems( // 普通模式
				new OreDictStack(W.plateWelded(), 8),
				new OreDictStack(CU.plateWelded(), 4),
				new ComparableStack(com.hbm.items.ModItems.circuit, 4, EnumCircuitType.ADVANCED),
				electrode1, electrode2, electrode3, electrode4,
				new OreDictStack(STEEL.plate(), 64))
			.inputItemsEx( // 昂贵模式：覆盖上面的普通配方
				new OreDictStack(W.plateWelded(), 8),
				new OreDictStack(CU.plateWelded(), 4),
				new ComparableStack(com.hbm.items.ModItems.circuit, 16, EnumCircuitType.ADVANCED),
				electrode1, electrode2, electrode3, electrode4,
				new OreDictStack(STEEL.plate(), 64),
				new ComparableStack(com.hbm.items.ModItems.item_expensive, 4, EnumExpensiveType.HEAVY_FRAME)));

		MakeNTMGreatAgain.LOG.info("Added assembly recipe: arc heater");
	}

	/** '中华牌'香烟 */
	private static void addCigaretteDrxRecipe() {
		GameRegistry.addShapelessRecipe(
			new ItemStack(ModItems.cigarette_drx, 8),                    // 输出：你的 DRX 香烟
			new ItemStack(com.hbm.items.ModItems.cigarette, 1),          // 输入1：HBM 的 FFI 牌香烟
			new ItemStack(com.hbm.items.ModItems.particle_digamma));  // 输入2：HBM 的迪伽马粒子胶囊
	}
	/** 史诗无限水罐、小型销毁罐、大型销毁罐、史诗销毁罐、高级合金块、高级合金锭、高级合金刀片、高强度碳化钨剑、高级合金剑、高级合金镐、高级合金锹、高级合金斧、高级合金锄、高级合金头盔、高级合金胸甲、高级合金护腿、高级合金靴子、高强度碳化钨镐、高强度碳化钨斧、高强度碳化钨锹、高强度碳化钨锄、高强度碳化钨头盔、高强度碳化钨胸甲、高强度碳化钨护腿、高强度碳化钨靴子 */
	private static void addAlloyRebornGearRecipes() {
		ItemStack alloy = new ItemStack(ModItems.ingot_advanced_alloy);
		ItemStack stick = new ItemStack(Items.stick);
		ItemStack steelblades = new ItemStack(com.hbm.items.ModItems.blades_steel);
		ItemStack alloyblades = new ItemStack(ModItems.blades_alloy_reborn);
		ItemStack alloyblock = new ItemStack(ModBlocks.block_advanced_alloy);
		ItemStack cobalttungsten = new ItemStack(ModItems.powder_cobalt_tungsten_ingot);

		// 史诗无限水罐
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.inf_water_mk3),
			"XBX", "B#B", "XBX",
			'X', new ItemStack(com.hbm.items.ModItems.inf_water_mk2), '#', com.hbm.blocks.ModBlocks.machine_fluidtank, 'B', new ItemStack(com.hbm.items.ModItems.ingot_ferrouranium));
		
		// 小型销毁罐
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.inf_destroy),
			"XXX", "B#B", "XXX",
			'X', new ItemStack(com.hbm.items.ModItems.plate_aluminium), '#', com.hbm.blocks.ModBlocks.machine_drain, 'B', new ItemStack(com.hbm.items.ModItems.motor));
		// 大型销毁罐
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.inf_destroy_mk2),
			"XBX", "B#B", "XBX",
			'X', new ItemStack(ModItems.inf_destroy), '#', com.hbm.blocks.ModBlocks.machine_drain, 'B', new ItemStack(com.hbm.items.ModItems.motor));
		// 史诗销毁罐
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.inf_destroy_mk3),
			"XBX", "B#B", "XBX",
			'X', new ItemStack(ModItems.inf_destroy_mk2), '#', com.hbm.blocks.ModBlocks.machine_drain, 'B', new ItemStack(com.hbm.items.ModItems.motor_desh));

		// 高级合金块
		GameRegistry.addShapedRecipe(new ItemStack(ModBlocks.block_advanced_alloy),
			"AAA", "AAA", "AAA",
			'A', alloy);

		// 高级合金锭
		GameRegistry.addShapelessRecipe(new ItemStack(ModItems.ingot_advanced_alloy, 9),
			new ItemStack(ModBlocks.block_advanced_alloy));

		// 高级合金刀片
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.blades_alloy_reborn),
			" X ", "X#X", " X ",
			'X', alloy, '#', steelblades);
		
		// 高级合金剑
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.alloy_sword_reborn),
				"X", "X", "#",
				'X', alloy, '#', stick);
		
		//耐摔镐
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.helicopter_pickaxe),
			"AXA", "V#V", " D ",
			'X', ModItems.plate_welded_helicopter, '#', com.hbm.items.ModItems.mese_pickaxe, 'V', com.hbm.items.ModItems.ingot_chainsteel, 'D' ,com.hbm.blocks.ModBlocks.block_dineutronium, 'A' ,com.hbm.items.ModItems.billet_yharonite);
		//耐摔斧
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.helicopter_axe),
			"AXA", "V# ", " D ",
			'X', ModItems.plate_welded_helicopter, '#', com.hbm.items.ModItems.mese_axe, 'V', com.hbm.items.ModItems.ingot_chainsteel, 'D' ,com.hbm.blocks.ModBlocks.block_dineutronium, 'A' ,com.hbm.items.ModItems.billet_yharonite);

		// 高强度碳化钨镐、斧、锹、锄、剑
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.cobalt_tungsten_pickaxe),
			"XXX", " # ", " # ",
			'X', cobalttungsten, '#', stick);
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.cobalt_tungsten_axe),
			"XX ", "X# ", " # ",
			'X', cobalttungsten, '#', stick);
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.cobalt_tungsten_shovel),
			" X ", " # ", " # ",
			'X', cobalttungsten, '#', stick);
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.cobalt_tungsten_hoe),
			"XX ", " # ", " # ",
			'X', cobalttungsten, '#', stick);
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.cobalt_tungsten_sword),
			" X ", " X ", " # ",
			'X', cobalttungsten, '#', stick);
		// 高级合金镐、锹、斧、锄
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.alloy_pickaxe_reborn),
				"XBX", " # ", " # ",
				'X', alloyblades, '#', stick, 'B', alloyblock);

		GameRegistry.addShapedRecipe(new ItemStack(ModItems.alloy_shovel_reborn),
				"X", "#", "#",
				'X', alloy, '#', stick);

		GameRegistry.addShapedRecipe(new ItemStack(ModItems.alloy_axe_reborn),
				"XB", "X#", " #",
				'X', alloy, '#', stick, 'B', alloyblock);

		GameRegistry.addShapedRecipe(new ItemStack(ModItems.alloy_hoe_reborn),
				"XB", " #", " #",
				'X', alloy, '#', stick, 'B', alloyblock);

		// 高级合金头盔、胸甲、护腿、靴子
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.alloy_helmet_reborn),
			"XXX", "X X",
			'X', alloy);

		GameRegistry.addShapedRecipe(new ItemStack(ModItems.alloy_plate_reborn),
			"X X", "XXX", "XXX",
			'X', alloy);

		GameRegistry.addShapedRecipe(new ItemStack(ModItems.alloy_legs_reborn),
			"XXX", "X X", "X X",
			'X', alloy);

		GameRegistry.addShapedRecipe(new ItemStack(ModItems.alloy_boots_reborn),
			"X X", "X X",
			'X', alloy);

		// 高强度碳化钨头盔、胸甲、护腿、靴子
		ItemStack tungsten_helmet = new ItemStack(ModItems.cobalt_tungsten_helmet);
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.cobalt_tungsten_helmet),
			"XXX", "X X",
			'X', new ItemStack(ModItems.powder_cobalt_tungsten_ingot));

		ItemStack tungsten_plate = new ItemStack(ModItems.cobalt_tungsten_plate);
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.cobalt_tungsten_plate),
			"X X", "XXX", "XXX",
			'X', new ItemStack(ModItems.powder_cobalt_tungsten_ingot));

		ItemStack tungsten_legs = new ItemStack(ModItems.cobalt_tungsten_legs);
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.cobalt_tungsten_legs),
			"XXX", "X X", "X X",
			'X', new ItemStack(ModItems.powder_cobalt_tungsten_ingot));

		ItemStack tungsten_boots = new ItemStack(ModItems.cobalt_tungsten_boots);
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.cobalt_tungsten_boots),
			"X X", "X X",
			'X', new ItemStack(ModItems.powder_cobalt_tungsten_ingot));

		// ---- 锆钛耐蚀合金工具五件、护甲四件与耐酸防爆气密建筑套件 ----
		ItemStack ztIngot = new ItemStack(ModItems.ingot_zircaloy_ti);
		ItemStack ztPlate = new ItemStack(ModItems.plate_zircaloy_ti);
		ItemStack ztBolt = new ItemStack(ModItems.bolt_zircaloy_ti);

		GameRegistry.addShapedRecipe(new ItemStack(ModItems.zircaloy_ti_pickaxe),
			"XXX", " # ", " # ",
			'X', ztIngot, '#', stick);
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.zircaloy_ti_axe),
			"XX ", "X# ", " # ",
			'X', ztIngot, '#', stick);
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.zircaloy_ti_shovel),
			" X ", " # ", " # ",
			'X', ztIngot, '#', stick);
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.zircaloy_ti_hoe),
			"XX ", " # ", " # ",
			'X', ztIngot, '#', stick);
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.zircaloy_ti_sword),
			" X ", " X ", " # ",
			'X', ztIngot, '#', stick);

		GameRegistry.addShapedRecipe(new ItemStack(ModItems.zircaloy_ti_helmet),
			"XXX", "X X",
			'X', ztIngot);
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.zircaloy_ti_plate),
			"X X", "XXX", "XXX",
			'X', ztIngot);
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.zircaloy_ti_legs),
			"XXX", "X X", "X X",
			'X', ztIngot);
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.zircaloy_ti_boots),
			"X X", "X X",
			'X', ztIngot);

		// 锆钛防爆装甲板 ×8：锆钛板 + 锆钛螺栓 + HBM 混凝土芯
		GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.zircaloy_armor_block, 8),
			"PBP", "BCB", "PBP",
			'P', ztPlate, 'B', ztBolt, 'C', com.hbm.blocks.ModBlocks.concrete_smooth));
		// 锆钛耐酸金属格栅 ×8：锆钛板 + 锆钛螺栓
		GameRegistry.addShapedRecipe(new ItemStack(ModBlocks.zircaloy_grate, 8),
			"PBP", "B B", "PBP",
			'P', ztPlate, 'B', ztBolt);
		// 锆钛防爆观察窗 ×8：锆钛板 + 任意玻璃（支持主世界与欧罗巴）
		GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.zircaloy_window, 8),
			"PGP", "GPG", "PGP",
			'P', ztPlate, 'G', "blockGlass"));
		// 锆钛耐酸气密活板门 ×2
		GameRegistry.addShapedRecipe(new ItemStack(ModBlocks.zircaloy_trapdoor, 2),
			"PPP", "PBP",
			'P', ztPlate, 'B', ztBolt);
		// 锆钛合金覆层：衔接 Desh 覆层(120m) 与 Gh336 覆层(600m)，+0.35 抗辐 + 300 分钟耐酸浸泡
		if(ModItems.cladding_zircaloy_ti != null && ModItems.plate_welded_zircaloy_ti != null) {
			GameRegistry.addShapedRecipe(new ItemStack(ModItems.cladding_zircaloy_ti, 1),
				"DPD", "PRP", "DPD",
				'R', com.hbm.items.ModItems.cladding_desh,
				'P', ModItems.plate_welded_zircaloy_ti,
				'D', com.hbm.items.ModItems.ducttape);
		}
		// 锆钛合金桶：4× 锆钛合金铸造板 + 2× 橡胶锭（HBM 无橡胶板，用 ingotRubber）
		if(ModBlocks.barrel_zircaloy_ti != null && ModItems.plate_cast_zircaloy_ti != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.barrel_zircaloy_ti, 1),
				"IPI", "I I", "IPI",
				'I', new ItemStack(ModItems.plate_cast_zircaloy_ti),
				'P', "ingotRubber"));
		}
		// 熔化锆钛电弧电极回炉熔炼：恢复 1× 锆钛合金锭（对齐 HBM 原版熔化电极回收）
		if(ModItems.zircaloy_ti_electrode_burnt != null) {
			GameRegistry.addSmelting(ModItems.zircaloy_ti_electrode_burnt, new ItemStack(ModItems.ingot_zircaloy_ti, 1), 3.0F);
		}

		// ---- 模块化奇数截面蒸汽涡轮（3×3 ~ 15×15，宽松批量造价方便搭建大机组）----
		if(ModBlocks.mturbine_casing != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.mturbine_casing, 16, 0),
				"SSS", "SRS", "SSS",
				'S', "plateSteel",
				'R', "ingotSteel"));
			GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.mturbine_casing, 16, 1),
				"SSS", "SRS", "SSS",
				'S', com.hbm.inventory.OreDictManager.DURA.plate(),
				'R', new ItemStack(com.hbm.blocks.ModBlocks.block_dura_steel)));
			if(ModItems.plate_zircaloy_ti != null && ModItems.ingot_zircaloy_ti != null) {
				GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.mturbine_casing, 16, 2),
					"SSS", "SRS", "SSS",
					'S', new ItemStack(ModItems.plate_zircaloy_ti),
					'R', new ItemStack(ModItems.ingot_zircaloy_ti)));
			}
		}
		if(ModBlocks.mturbine_window != null && ModBlocks.mturbine_casing != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.mturbine_window, 8),
				"CGC", "GSG", "CGC",
				'C', ModBlocks.mturbine_casing,
				'G', "blockGlass",
				'S', "plateSteel"));
		}
		if(ModBlocks.mturbine_port != null) {
			// 进汽口 ×4 / 排汽口 ×4 / 供电口 ×4
			GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.mturbine_port, 4, 0),
				"CSC", "SPS", "CSC",
				'C', ModBlocks.mturbine_casing,
				'S', STEEL.pipe(),
				'P', com.hbm.items.ModItems.plate_copper));
			GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.mturbine_port, 4, 1),
				"CSC", "SPS", "CSC",
				'C', ModBlocks.mturbine_casing,
				'S', STEEL.pipe(),
				'P', com.hbm.items.ModItems.plate_lead));
			GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.mturbine_port, 4, 2),
				"CSC", "SPS", "CSC",
				'C', ModBlocks.mturbine_casing,
				'S', com.hbm.items.ModItems.coil_copper,
				'P', "plateSteel"));
		}
		if(ModBlocks.mturbine_blade != null) {
			// 5 档涡轮叶片（每次出 8 块，方便 7×7 ~ 15×15 级数铺设）
			GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.mturbine_blade, 8, 0),
				"P P", "PSP", "P P", 'P', STEEL.plate(), 'S', STEEL.ingot()));
			GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.mturbine_blade, 8, 1),
				"P P", "PSP", "P P", 'P', com.hbm.inventory.OreDictManager.TI.plate(), 'S', STEEL.ingot()));
			GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.mturbine_blade, 8, 2),
				"P P", "PSP", "P P", 'P', com.hbm.inventory.OreDictManager.DURA.plate(), 'S', W.ingot()));
			GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.mturbine_blade, 8, 3),
				"P P", "PSP", "P P", 'P', new ItemStack(ModItems.plate_zircaloy_ti), 'S', new ItemStack(ModItems.ingot_zircaloy_ti)));
			GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.mturbine_blade, 8, 4),
				"P P", "PSP", "P P", 'P', CMB.plate(), 'S', MAGTUNG.ingot()));
		}
		if(ModBlocks.mturbine_stator != null) {
			// 3 档发电机定子：铜 / 金 / BSCCO 超导
			GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.mturbine_stator, 1, 0),
				"CCC", "SMS", "CCC",
				'C', com.hbm.items.ModItems.coil_copper,
				'S', ModBlocks.mturbine_casing,
				'M', com.hbm.items.ModItems.motor));
			GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.mturbine_stator, 1, 1),
				"CCC", "SMS", "CCC",
				'C', com.hbm.items.ModItems.coil_gold,
				'S', new ItemStack(ModBlocks.mturbine_stator, 1, 0),
				'M', com.hbm.items.ModItems.motor_desh));
			GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.mturbine_stator, 1, 2),
				"CCC", "SMS", "CCC",
				'C', BSCCO.wireDense(),
				'S', new ItemStack(ModBlocks.mturbine_stator, 1, 1),
				'M', com.hbm.items.ModItems.motor_bismuth));
		}

		// ---- 耐摔合金护甲四件 ----
		// B 焊接耐摔合金板 | X 核子可乐瓶盖方块(meta0=NUKA) | C 螺旋钻 | A 核子可乐
		// T/H/K/M 高强度碳化钨四件 | G 万金罗宾航天飞机
		ItemStack capNukaBlock = new ItemStack(com.hbm.blocks.ModBlocks.block_cap, 1, 0);

		GameRegistry.addShapedRecipe(new ItemStack(ModItems.helicopter_helmet),
			"CBC", "XTX",
			'C', com.hbm.items.ModItems.elec_shovel,
			'B', ModItems.plate_welded_helicopter,
			'X', capNukaBlock,
			'T', new ItemStack(ModItems.cobalt_tungsten_helmet));

		GameRegistry.addShapedRecipe(new ItemStack(ModItems.helicopter_plate),
			"C C", "XHX", "ABA",
			'C', com.hbm.items.ModItems.elec_shovel,
			'X', capNukaBlock,
			'H', new ItemStack(ModItems.cobalt_tungsten_plate),
			'A', com.hbm.items.ModItems.bottle_nuka,
			'B', ModItems.plate_welded_helicopter);

		GameRegistry.addShapedRecipe(new ItemStack(ModItems.helicopter_legs),
			"CBC", "XKX", "A A",
			'C', com.hbm.items.ModItems.elec_shovel,
			'B', ModItems.plate_welded_helicopter,
			'X', capNukaBlock,
			'K', new ItemStack(ModItems.cobalt_tungsten_legs),
			'A', com.hbm.items.ModItems.bottle_nuka);

		GameRegistry.addShapedRecipe(new ItemStack(ModItems.helicopter_boots),
			"   ", "B B", "GMG",
			'B', ModItems.plate_welded_helicopter,
			'G', com.hbm.items.ModItems.missile_shuttle,
			'M', new ItemStack(ModItems.cobalt_tungsten_boots));

		// 铂合金催化转换器：原版转换器做骨架，铂铸造板收率、铒板增益、铌锭固持
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.platinum_converter),
			"ABA", "CGC", "ABA",
			'A', com.hbm.items.ModItems.catalytic_converter,
			'B', ModItems.plate_cast_platinum,
			'C', ModItems.plate_erbium,
			'G', com.hbm.items.ModItems.ingot_niobium);

		// CMB 催化转换器：铂催化剂做骨架，CMB 钢锭、Sa 酸铁锭夹持，野火蛋碎片供辐射场
		// （成品带 380 RAD/s 放射性，注册在 HBM 危害系统里，背包内即辐照，见 ItemRadioactiveConverter）
		GameRegistry.addShapedRecipe(new ItemStack(ModItems.cmb_converter),
			"ABA", "CGC", "ABA",
			'A', ModItems.platinum_converter,
			'B', com.hbm.items.ModItems.ingot_combine_steel,
			'C', com.hbm.items.ModItems.ingot_schrabidate,
			'G', com.hbm.items.ModItems.egg_balefire_shard);

		MakeNTMGreatAgain.LOG.info("Added crafting recipes for 12 alloy reborn gear items.");
	}

	// =====================================================================================
	//  铅锌冶炼 · ISP 法提镉
	// =====================================================================================

	/** 铅锌精矿、硫粉、铅锌烧结块、二氧化硫、含镉浸出液、硫酸锌溶液、镉粉、硫酸、锌粉、白砷、亚硫酸钠溶液 */
	public static void addLeadZincChemicalRecipes() {
		FluidType so2 = addonFluid(ModFluids.SULFUR_DIOXIDE);
		FluidType cdLiq = addonFluid(ModFluids.CADMIUM_LIQUOR);
		FluidType znSol = addonFluid(ModFluids.ZINC_SULFATE);
		FluidType na2so3 = addonFluid(ModFluids.SODIUM_SULPHITE);
		FluidType nitrobenzene = addonFluid(ModFluids.NITROBENZENE);
		FluidType aniline = addonFluid(ModFluids.ANILINE);
		FluidType arsine = addonFluid(ModFluids.ARSINE);
		// 缺流体就整段跳过，不留半条链
		if(so2 == Fluids.NONE || cdLiq == Fluids.NONE || znSol == Fluids.NONE || na2so3 == Fluids.NONE) return;

		// 铅锌精矿、硫粉
		if(!hasChemRecipe("makentmgreatagain.leadzinc.float")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.leadzinc.float")
				.setupNamed(600, 2_500)
				.inputItems(new OreDictStack("oreLeadzinc", 1))
				.inputFluids(new FluidStack(Fluids.WATER, 1_000), new FluidStack(Fluids.SULFURIC_ACID, 200))
				.outputItems(new ItemStack(ModItems.leadzinc_concentrate, 1),
							 new ItemStack(com.hbm.items.ModItems.sulfur, 1)));
		}

		// 铅锌烧结块、锌粉、二氧化硫
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.leadzinc.roast")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.leadzinc.roast", 250_000)
				.setupNamed(600, 3_000)
				.inputItems(new ComparableStack(ModItems.leadzinc_concentrate, 2))
				.inputFluids(new FluidStack(Fluids.OXYGEN, 500))
				.outputItems(new ItemStack(ModItems.leadzinc_sinter, 2),
							 new ItemStack(ModItems.powder_zinc_isp, 2))
				.outputFluids(new FluidStack(so2, 600)));
		}

		// 锌粉、含镉浸出液、硫酸锌溶液
		if(!hasChemRecipe("makentmgreatagain.leadzinc.leach")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.leadzinc.leach")
				.setupNamed(500, 2_500)
				.inputItems(new ComparableStack(ModItems.bp_blue_powder, 2))
				.inputFluids(new FluidStack(Fluids.SULFURIC_ACID, 500), new FluidStack(nitrobenzene, 500))
				.outputItems(new ItemStack(ModItems.powder_zinc_isp, 5))
				.outputFluids(new FluidStack(cdLiq, 500), new FluidStack(znSol, 500)));
		}

		// 镉粉、硫酸
		if(!hasChemRecipe("makentmgreatagain.leadzinc.cadmiumCell")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.leadzinc.cadmiumCell")
				.setupNamed(600, 4_000)
				.inputFluids(new FluidStack(cdLiq, 500))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_cadmium, 1))
				.outputFluids(new FluidStack(Fluids.SULFURIC_ACID, 200)));
		}

		// 锌粉、硫酸
		if(!hasChemRecipe("makentmgreatagain.leadzinc.zincCell")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.leadzinc.zincCell")
				.setupNamed(600, 4_000)
				.inputFluids(new FluidStack(znSol, 500))
				.outputItems(new ItemStack(ModItems.powder_zinc_isp, 1))
				.outputFluids(new FluidStack(Fluids.SULFURIC_ACID, 200)));
		}

		// 硫酸
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.leadzinc.acidPlant")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.leadzinc.acidPlant", 150_000)
				.setupNamed(200, 1_200)
				.inputFluids(new FluidStack(so2, 1_000), new FluidStack(Fluids.OXYGEN, 500), new FluidStack(Fluids.WATER, 500))
				.outputFluids(new FluidStack(Fluids.SULFURIC_ACID, 1_600)));
		}

		// 镉粉、硫酸锌溶液
		if(!hasChemRecipe("makentmgreatagain.leadzinc.cementation")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.leadzinc.cementation")
				.setupNamed(400, 1_500)
				// 锌粉按矿辞 dustZinc 匹配：航天版 HBM 自带的 powder_zinc 与附属的 powder_zinc_isp 通用
				.inputItems(new OreDictStack(HBMCompat.ZINC_DUST_OD, 1))
				.inputFluids(new FluidStack(cdLiq, 500))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_cadmium, 2))
				.outputFluids(new FluidStack(znSol, 300)));
		}

		// 亚硫酸钠溶液
		if(!hasChemRecipe("makentmgreatagain.leadzinc.sulphite")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.leadzinc.sulphite")
				.setupNamed(600, 2_500)
				.inputFluids(new FluidStack(so2, 1_000), new FluidStack(Fluids.LYE, 400), new FluidStack(Fluids.WATER, 500))
				.outputFluids(new FluidStack(na2so3, 1_000)));
		}

		// 白砷、锌粉、含镉浸出液、硫酸锌溶液
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.leadzinc.dearsenify")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.leadzinc.dearsenify", 200_000)
				.setupNamed(800, 4_000)
				.inputItems(new ComparableStack(ModItems.bp_blue_powder, 2))
				.inputFluids(new FluidStack(Fluids.SULFURIC_ACID, 500), new FluidStack(na2so3, 500), new FluidStack(aniline, 250))
				.outputItems(new ItemStack(ModItems.arsenic_trioxide, 3),
							 new ItemStack(ModItems.powder_zinc_isp, 4))
				.outputFluids(new FluidStack(cdLiq, 500), new FluidStack(znSol, 400)));
		}

		// 砷化氢、硫酸锌溶液
		if(arsine != Fluids.NONE && !hasChemRecipe("makentmgreatagain.leadzinc.arsine")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.leadzinc.arsine")
				.setupNamed(600, 3_000)
				.inputItems(new ComparableStack(ModItems.arsenic_trioxide, 2), new OreDictStack("dustZinc", 12))
				.inputFluids(new FluidStack(Fluids.SULFURIC_ACID, 4_000))
				.outputFluids(new FluidStack(arsine, 4_000), new FluidStack(znSol, 2_400)));
		}

		MakeNTMGreatAgain.LOG.info("Added lead-zinc (ISP) chemical plant recipes: float/roast/leach/Cd cell/Zn cell/acid/cementation/sulphite/dearsenify/arsine");
	}

	/** 二氧化硫、硫酸、锌粉 */
	public static void addSulfurDioxideUpstreamRecipes() {
		FluidType so2 = addonFluid(ModFluids.SULFUR_DIOXIDE);
		FluidType znSol = addonFluid(ModFluids.ZINC_SULFATE);
		if(so2 == Fluids.NONE || znSol == Fluids.NONE) return;

		// 二氧化硫：组合炉与热解炉的硫磺→SO2 分别由 addSulfurCombinationRecipe / addSulfurPyroRecipe
		// 统一通过矿辞 dustSulfur 通道注册，这里不再重复注册物品键条目，避免 NEI 出现重复配方。

		// 硫酸、锌粉
		if(!ElectrolyserFluidRecipes.recipes.containsKey(znSol)) {
			ElectrolyserFluidRecipes.recipes.put(znSol, new ElectrolyserFluidRecipes.ElectrolysisRecipe(
				750,
				new FluidStack(Fluids.SULFURIC_ACID, 300),
				new FluidStack(Fluids.NONE, 0),
				200,
				new ItemStack(ModItems.powder_zinc_isp, 2)));
		}

		MakeNTMGreatAgain.LOG.info("Added SO2 upstream (combination oven / pyro oven) and zinc sulphate electrolysis");
	}

	/**
	 * 硫磺石（stone_resource:0）双路线化工深加工：
	 * 1) 氧化焙烧：4×硫磺石 + 2000mB 氧气 → 4000mB 二氧化硫 + 1×铁粉；
	 * 2) 接触法制酸：2000mB 二氧化硫 + 1000mB 氧气 + 2000mB 水 → 2000mB 硫酸；
	 * 3) 弗拉施法蒸汽热熔：4×硫磺石 + 2000mB 蒸汽 → 12×硫粉 + 2×石英沙 + 1000mB 二氧化硫。
	 */
	public static void addBrimstoneChemicalRecipes() {
		FluidType so2 = addonFluid(ModFluids.SULFUR_DIOXIDE);
		if(so2 == Fluids.NONE) return;

		int sulfurMeta = com.hbm.blocks.BlockEnums.EnumStoneType.SULFUR.ordinal();

		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.brimstoneRoast")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.brimstoneRoast")
				.setup(100, 500)
				.inputItems(new ComparableStack(com.hbm.blocks.ModBlocks.stone_resource, 4, sulfurMeta))
				.inputFluids(new FluidStack(Fluids.OXYGEN, 2_000))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_iron, 1))
				.outputFluids(new FluidStack(so2, 4_000)));
		}

		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.contactSulfuricAcid")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.contactSulfuricAcid")
				.setup(80, 800)
				.inputFluids(
					new FluidStack(so2, 2_000),
					new FluidStack(Fluids.OXYGEN, 1_000),
					new FluidStack(Fluids.WATER, 2_000))
				.outputFluids(new FluidStack(Fluids.SULFURIC_ACID, 2_000)));
		}

		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.brimstoneFrasch")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.brimstoneFrasch")
				.setup(100, 600)
				.inputItems(new ComparableStack(com.hbm.blocks.ModBlocks.stone_resource, 4, sulfurMeta))
				.inputFluids(new FluidStack(Fluids.STEAM, 2_000))
				.outputItems(
					new ItemStack(com.hbm.items.ModItems.sulfur, 12),
					new ItemStack(com.hbm.items.ModItems.powder_quartz, 2))
				.outputFluids(new FluidStack(so2, 1_000)));
		}
	}

	/** 铅锭、蓝粉、铁粉、白砷 */
	public static void addLeadZincBlastRecipe() {

		// 铅锭、蓝粉
		if(!hasGenericRecipe(BlastFurnaceRecipesNT.INSTANCE, "makentmgreatagain.leadzinc.shaft")) {
			RecipeRegistrar.add(BlastFurnaceRecipesNT.INSTANCE, (GenericRecipeNoPower) new GenericRecipeNoPower("makentmgreatagain.leadzinc.shaft")
				.setNamed()
				.setDuration(1_200)
				.inputItems(new ComparableStack(ModItems.leadzinc_sinter, 2), new OreDictStack(ANY_COKE.gem()))
				.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_lead, 3),
							 new ItemStack(ModItems.bp_blue_powder, 2)));
		}

		// 砷粒只能由砷化氢热分解产出（高炉碳热还原已移除）

		// 铁粉、白砷
		if(ModItems.arsenical_residue != null
				&& !hasGenericRecipe(BlastFurnaceRecipesNT.INSTANCE, "makentmgreatagain.gold.residueRoast")) {
			RecipeRegistrar.add(BlastFurnaceRecipesNT.INSTANCE, (GenericRecipeNoPower) new GenericRecipeNoPower("makentmgreatagain.gold.residueRoast")
				.setNamed()
				.setDuration(900)
				.inputItems(new ComparableStack(ModItems.arsenical_residue, 2), new OreDictStack(ANY_COKE.gem()))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_iron, 3),
							 new ItemStack(ModItems.arsenic_trioxide, 1)));
		}

		MakeNTMGreatAgain.LOG.info("Added blast furnace recipes: lead-zinc sinter -> lead + blue powder; arsenic trioxide + coke -> arsenic nuggets; arsenical residue -> iron + arsenic trioxide");
	}

	/** 硫酸钠、盐酸 */
	public static void addChlorAlkaliDechlorRecipe() {
		FluidType na2so3 = addonFluid(ModFluids.SODIUM_SULPHITE);
		FluidType hcl = HBMCompat.hcl();
		if(na2so3 == Fluids.NONE || hcl == Fluids.NONE) return;
		if(ModItems.powder_sodium_sulfate == null) return;

		if(!hasChemRecipe("makentmgreatagain.chloralkali.dechlor")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chloralkali.dechlor")
				.setupNamed(600, 3_000)
				.inputFluids(new FluidStack(na2so3, 500),
							 new FluidStack(Fluids.CHLORINE, 500),
							 new FluidStack(Fluids.WATER, 500))
				.outputItems(new ItemStack(ModItems.powder_sodium_sulfate, 1))
				.outputFluids(new FluidStack(hcl, 400)));
		}

		MakeNTMGreatAgain.LOG.info("Added chlor-alkali recipe: sodium sulphite + chlorine -> hydrochloric acid + sodium sulphate");
	}

	// =====================================================================================
	//  无氰浸金：硫代硫酸盐法

	/** 硫代硫酸钠溶液、砷浸出渣、硫粉、金硫代硫酸溶液、金粉、铋粒、硫酸、盐酸 */
	public static void addThiosulfateGoldRecipes() {
		FluidType thio = addonFluid(ModFluids.SODIUM_THIOSULFATE);
		FluidType auThio = addonFluid(ModFluids.GOLD_THIOSULFATE);
		FluidType na2so3 = addonFluid(ModFluids.SODIUM_SULPHITE);
		FluidType hcl = HBMCompat.hcl();

		if(thio == Fluids.NONE || auThio == Fluids.NONE) return;
		if(ModItems.arsenical_residue == null || ModBlocks.ore_refractory_gold == null) return;

		// 硫代硫酸钠溶液
		if(na2so3 != Fluids.NONE && !hasChemRecipe("makentmgreatagain.gold.thiosulfate")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.gold.thiosulfate")
				.setupNamed(600, 3_000)
				.inputItems(new OreDictStack(S.dust(), 1))
				.inputFluids(new FluidStack(na2so3, 500))
				.outputFluids(new FluidStack(thio, 550)));
		}

		// 砷浸出渣、硫粉、金硫代硫酸溶液
		// 输入走矿辞 oreRefractoryGold：主世界与 Duna 两块矿注册在同一个矿辞里
		// （ModBlocks.java:348 / :379），一条配方就能吃两种矿，NEI 里也只出现一页，
		// 不会再出现「同一套材料产物、只有矿块图标不同」的重复配方。
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.gold.leach")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.gold.leach", 120_000)
				.setupNamed(700, 3_000)
				.inputItems(new OreDictStack("oreRefractoryGold", 1), new OreDictStack(CU.dust(), 1))
				.inputFluids(new FluidStack(thio, 1_000), new FluidStack(Fluids.OXYGEN, 500))
				.outputItems(new ItemStack(ModItems.arsenical_residue, 1),
							 new ItemStack(com.hbm.items.ModItems.sulfur, 2))
				.outputFluids(new FluidStack(auThio, 1_000)));
		}

		// 金粉、铋粒、硫代硫酸钠溶液
		if(!hasChemRecipe("makentmgreatagain.gold.cementation")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.gold.cementation")
				.setupNamed(600, 2_500)
				.inputItems(new OreDictStack(HBMCompat.ZINC_DUST_OD, 1))   // 锌粉同上，吃 dustZinc
				// inputFluids 是赋值语义，多流体必须放进同一次调用
				.inputFluids(new FluidStack(auThio, 500), new FluidStack(Fluids.GAS_COKER, 2_000))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_gold, 4),
							 new ItemStack(com.hbm.items.ModItems.nugget_bismuth, 1))
				.outputFluids(new FluidStack(thio, 350)));
		}

		// 硫酸、盐酸
		if(hcl != Fluids.NONE && !hasChemRecipe("makentmgreatagain.chloralkali.thiosulfateDechlor")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chloralkali.thiosulfateDechlor")
				.setupNamed(700, 3_500)
				.inputFluids(new FluidStack(thio, 500), new FluidStack(Fluids.CHLORINE, 1_000), new FluidStack(Fluids.WATER, 500))
				.outputFluids(new FluidStack(Fluids.SULFURIC_ACID, 400), new FluidStack(hcl, 400)));
		}

		MakeNTMGreatAgain.LOG.info("Added thiosulphate gold recipes: synth/leach/cementation/thiosulphate-dechlor");
	}

	/** 金粒 */
	public static void addRefractoryGoldSmelting() {
		if(ModBlocks.ore_refractory_gold == null) return;
		GameRegistry.addSmelting(ModBlocks.ore_refractory_gold, new ItemStack(Items.gold_nugget, 1), 0.1F);
		if(ModBlocks.ore_refractory_gold_duna != null) {
			GameRegistry.addSmelting(ModBlocks.ore_refractory_gold_duna, new ItemStack(Items.gold_nugget, 1), 0.1F);
		}
		// ore_refractory_gold_eeloo 烧炼配方已移交 EuropaSaveRecipeController（航天版全局开放，非航天版仅欧罗巴存档启用）
	}


	// ==================== 硫与锌的出口 ====================

	/** 二氧化硫 */
	public static void addSulfurCombinationRecipe() {
		FluidType so2 = addonFluid(ModFluids.SULFUR_DIOXIDE);
		if(so2 == Fluids.NONE) return;

		// 表键是 AStack（物品键 / 矿辞键都可能是），不能拿 S.dust() 这个 String 当键去查；
		// 用「有没有键能匹配硫磺物品」判重，同时兜住宿主自带的同类配方。
		// recipes 是 raw Map，迭代按 Object 走
		ItemStack sulfur = new ItemStack(com.hbm.items.ModItems.sulfur);
		for(Object keyObj : CombinationRecipes.recipes.keySet()) {
			if(keyObj instanceof AStack && ((AStack) keyObj).matchesRecipe(sulfur, true)) return;
		}

		CompatRecipeRegistry.registerCombination(
			new OreDictStack(S.dust(), 1),
			null,
			new FluidStack(so2, 1_400));

		MakeNTMGreatAgain.LOG.info("Added combination furnace recipe: 1 sulfur dust -> 1400 SO2");
	}

	/** 复式炼焦炉（前期水银兜底）：1 红石 → 10 mB 水银；1 红石块 → 90 mB 水银 */
	public static void addRedstoneCombinationMercuryRecipes() {
		ItemStack redstone = new ItemStack(Items.redstone);
		ItemStack redstoneBlock = new ItemStack(Blocks.redstone_block);
		boolean hasDust = false;
		boolean hasBlock = false;
		for(Object keyObj : CombinationRecipes.recipes.keySet()) {
			if(keyObj instanceof AStack) {
				AStack a = (AStack) keyObj;
				if(a.matchesRecipe(redstone, true)) hasDust = true;
				if(a.matchesRecipe(redstoneBlock, true)) hasBlock = true;
			} else if(keyObj instanceof String) {
				String s = (String) keyObj;
				if("dustRedstone".equals(s)) hasDust = true;
				if("blockRedstone".equals(s)) hasBlock = true;
			}
		}
		if(!hasDust) {
			CompatRecipeRegistry.registerCombination(
				new ComparableStack(Items.redstone),
				null,
				new FluidStack(Fluids.MERCURY, 10));
		}
		if(!hasBlock) {
			CompatRecipeRegistry.registerCombination(
				new ComparableStack(Blocks.redstone_block),
				null,
				new FluidStack(Fluids.MERCURY, 90));
		}
	}

	/** 粒子加速器：超光速粒子胶囊 + 暗物质胶囊 → 快子胶囊（动量 60,000） */
	public static void addTachyonCapsuleParticleAcceleratorRecipe() {
		if(ModItems.tachyon_capsule == null) return;
		for(ParticleAcceleratorRecipe r : ParticleAcceleratorRecipes.recipes) {
			if(r != null && r.output1 != null && r.output1.getItem() == ModItems.tachyon_capsule) {
				return;
			}
		}
		ParticleAcceleratorRecipes.recipes.add(new ParticleAcceleratorRecipe(
			new ComparableStack(com.hbm.items.ModItems.particle_tachyon),
			new ComparableStack(com.hbm.items.ModItems.particle_dark),
			60000,
			new ItemStack(ModItems.tachyon_capsule),
			null
		));
		MakeNTMGreatAgain.LOG.info("Added Particle Accelerator recipe: particle_tachyon + particle_dark (60000) -> tachyon_capsule");
	}

	/** 二氧化硫 */
	public static void addSulfurPyroRecipe() {
		FluidType so2 = addonFluid(ModFluids.SULFUR_DIOXIDE);
		if(so2 == Fluids.NONE) return;

		// 热解炉配方表是 List 不是 Map，只能遍历查重
		for(PyroOvenRecipes.PyroOvenRecipe rec : PyroOvenRecipes.recipes) {
			if(rec.inputItem instanceof OreDictStack && S.dust().equals(((OreDictStack) rec.inputItem).name)) return;
		}

		CompatRecipeRegistry.registerPyro(
			new FluidStack(Fluids.OXYGEN, 500),
			new OreDictStack(S.dust(), 2),
			new FluidStack(so2, 3_000),
			null,
			200);

		MakeNTMGreatAgain.LOG.info("Added pyro oven recipe: 2 sulfur dust + 500 O2 -> 3000 SO2");
	}

	/** 砷化氢、砷粒 */
	public static void addArsineCrackingRecipe() {
		FluidType arsine = addonFluid(ModFluids.ARSINE);
		if(arsine == Fluids.NONE) return;

		// 热解炉配方表是 List 不是 Map，只能遍历查重
		for(PyroOvenRecipes.PyroOvenRecipe rec : PyroOvenRecipes.recipes) {
			if(rec.inputFluid != null && rec.inputFluid.type == arsine) return;
		}

		// 砷粒、液氢
		CompatRecipeRegistry.registerPyro(
			new FluidStack(arsine, 1_000),
			null,
			new FluidStack(Fluids.HYDROGEN, 1_500),
			new ItemStack(com.hbm.items.ModItems.nugget_arsenic, 1),
			300);

		MakeNTMGreatAgain.LOG.info("Added pyro oven recipe: 1000 arsine -> 1 arsenic nugget + 1500 hydrogen");
	}

	/** 硫酸、锌粉 */
	public static void addZincElectrolyserRecipe() {
		FluidType znSol = addonFluid(ModFluids.ZINC_SULFATE);
		if(znSol == Fluids.NONE) return;
		if(ElectrolyserFluidRecipes.getRecipe(znSol) != null) return;

		ElectrolyserFluidRecipes.recipes.put(znSol,
			new ElectrolyserFluidRecipes.ElectrolysisRecipe(750,
				new FluidStack(Fluids.SULFURIC_ACID, 300),
				new FluidStack(Fluids.NONE, 0),
				200,
				new ItemStack(ModItems.powder_zinc_isp, 2)));

		MakeNTMGreatAgain.LOG.info("Added electrolyser recipe: 750 zinc sulphate -> 300 acid + 2 zinc dust");
	}

	// ==================== 海水处理 ====================

	/** 取附属流体；没注册成功返回 NONE，调用方据此跳过整条支线。 */
	private static FluidType addonFluid(ModFluids.FluidDef def) {
		if(def == null || def.type == null) return Fluids.NONE;
		return def.type;
	}
	/** 是否已经注册过这条化工厂配方。 */
	private static boolean hasChemRecipe(String name) {
		return hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, name);
	}
	/** 热解炉配方表是 List 不是 Map，按输入物品查重。 */
	private static boolean hasPyroRecipe(Item item) {
		for(PyroOvenRecipes.PyroOvenRecipe rec : PyroOvenRecipes.recipes) {
			if(rec.inputItem instanceof ComparableStack && ((ComparableStack) rec.inputItem).item == item) return true;
		}
		return false;
	}

	/** 浓缩海水、水、碱液、盐水 */
	public static void addSeawaterConcentrationRecipes() {
		FluidType sea = addonFluid(ModFluids.SEA_WATER);
		FluidType conc = addonFluid(ModFluids.SALT_SEA_WATER);
		FluidType brine = addonFluid(ModFluids.SALT_WATER);
		if(sea == Fluids.NONE || conc == Fluids.NONE || brine == Fluids.NONE) return;

		// 浓缩海水、水
		if(!hasChemRecipe("makentmgreatagain.sea.concentrate")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.sea.concentrate")
				.setup(600, 2_000)
				.inputFluids(new FluidStack(sea, 2_000))
				.outputFluids(new FluidStack(conc, 1_000), new FluidStack(Fluids.WATER, 900)));
		}

		// 碱液、盐水
		if(!hasChemRecipe("makentmgreatagain.sea.mercurycell")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.sea.mercurycell")
				.setup(600, 3_000)
				.inputFluids(new FluidStack(conc, 1_000), new FluidStack(Fluids.MERCURY, 100))
				.outputFluids(new FluidStack(Fluids.LYE, 800), new FluidStack(brine, 200)));
		}

		MakeNTMGreatAgain.LOG.info("Added seawater recipes: concentrate + mercury cell");
	}

	/** 氯气、碱液 */
	public static void addSaltSeaWaterElectrolyserRecipe() {
		FluidType conc = addonFluid(ModFluids.SALT_SEA_WATER);
		if(conc == Fluids.NONE) return;
		if(ElectrolyserFluidRecipes.getRecipe(conc) != null) return;

		// 氯气、碱液
		ElectrolyserFluidRecipes.recipes.put(conc,
			new ElectrolyserFluidRecipes.ElectrolysisRecipe(1000,
				new FluidStack(Fluids.CHLORINE, 1_000),
				new FluidStack(Fluids.LYE, 400)));

		MakeNTMGreatAgain.LOG.info("Added electrolyser recipe: salt sea water -> chlorine + lye");
	}

	/** 氯化钾溶液、氯化钙溶液、硝石粉、盐酸、溴粉、盐水 */
	public static void addSeawaterSaltRecipes() {
		FluidType conc = addonFluid(ModFluids.SALT_SEA_WATER);
		FluidType brine = addonFluid(ModFluids.SALT_WATER);
		FluidType hcl = HBMCompat.hcl();
		if(conc == Fluids.NONE || brine == Fluids.NONE) return;

		// 氯化钾溶液、氯化钙溶液
		if(!hasChemRecipe("makentmgreatagain.sea.saltSplit")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.sea.saltSplit")
				.setup(500, 4_000)
				.inputFluids(new FluidStack(conc, 1_000), new FluidStack(Fluids.SULFURIC_ACID, 300))
				.outputFluids(new FluidStack(Fluids.POTASSIUM_CHLORIDE, 350), new FluidStack(Fluids.CALCIUM_CHLORIDE, 300)));
		}

		// 硝石粉、盐酸
		if(hcl != Fluids.NONE && !hasChemRecipe("makentmgreatagain.sea.niter")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.sea.niter")
				.setup(400, 3_000)
				.inputFluids(new FluidStack(Fluids.POTASSIUM_CHLORIDE, 300), new FluidStack(Fluids.NITRIC_ACID, 200))
				.outputItems(new ItemStack(com.hbm.items.ModItems.niter, 2))
				.outputFluids(new FluidStack(hcl, 250)));
		}

		// 溴粉、盐水
		if(!hasChemRecipe("makentmgreatagain.sea.bromine")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.sea.bromine")
				.setup(500, 5_000)
				.inputFluids(new FluidStack(conc, 1_000), new FluidStack(Fluids.CHLORINE, 300), new FluidStack(Fluids.SULFURIC_ACID, 200))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_bromine, 2))
				.outputFluids(new FluidStack(brine, 700)));
		}

		MakeNTMGreatAgain.LOG.info("Added seawater recipes: salt split + niter + bromine");
	}

	/** 石膏、盐酸、液态混凝土、水、钙溶液 */
	public static void addSeawaterGypsumRecipes() {
		FluidType sea = addonFluid(ModFluids.SEA_WATER);
		FluidType brine = addonFluid(ModFluids.SALT_WATER);
		FluidType hcl = HBMCompat.hcl();
		if(sea == Fluids.NONE || hcl == Fluids.NONE) return;

		// 石膏、盐酸
		if(!hasChemRecipe("makentmgreatagain.sea.gypsum")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.sea.gypsum")
				.setup(500, 4_000)
				.inputFluids(new FluidStack(sea, 1_000), new FluidStack(Fluids.SULFURIC_ACID, 200))
				.outputItems(new ItemStack(ModItems.gypsum, 2))
				.outputFluids(new FluidStack(hcl, 400)));
		}

		// 液态混凝土
		if(!hasChemRecipe("makentmgreatagain.sea.concrete")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.sea.concrete")
				.setup(150, 100)
				.inputItems(new ComparableStack(com.hbm.items.ModItems.powder_cement, 4),
							new ComparableStack(ModItems.gypsum, 1),
							new OreDictStack(KEY_SAND, 8))
				.inputFluids(new FluidStack(Fluids.WATER, 2_000))
				.outputFluids(new FluidStack(Fluids.CONCRETE, 20_000)));
		}

		// 水、钙溶液
		if(brine != Fluids.NONE && !hasChemRecipe("makentmgreatagain.sea.neutralize")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.sea.neutralize")
				.setup(300, 2_000)
				.inputItems(new ComparableStack(com.hbm.items.ModItems.powder_limestone, 1))
				.inputFluids(new FluidStack(brine, 1_000))
				.outputFluids(new FluidStack(Fluids.WATER, 800), new FluidStack(Fluids.CALCIUM_SOLUTION, 100)));
		}

		MakeNTMGreatAgain.LOG.info("Added seawater recipes: gypsum + concrete + neutralise");
	}

	/** 硫粉、钙粉 */
	public static void addGypsumBlastRecipe() {
		if(hasGenericRecipe(BlastFurnaceRecipesNT.INSTANCE, "makentmgreatagain.sea.gypsumToSulfur")) return;

		// 硫粉、钙粉
		RecipeRegistrar.add(BlastFurnaceRecipesNT.INSTANCE, (GenericRecipeNoPower) new GenericRecipeNoPower("makentmgreatagain.sea.gypsumToSulfur")
			.setDuration(400)
			.inputItems(new ComparableStack(ModItems.gypsum, 2), new OreDictStack(ANY_COKE.gem()))
			.outputItems(new ItemStack(com.hbm.items.ModItems.sulfur, 2),
						 new ItemStack(com.hbm.items.ModItems.powder_calcium, 1)));

		MakeNTMGreatAgain.LOG.info("Added blast furnace recipe: gypsum + coke -> sulfur + calcium powder");
	}
	

	/** 白色染料 */
	public static void addGypsumDyeRecipe() {
		// 白色染料
		GameRegistry.addShapelessRecipe(new ItemStack(Items.dye, 2, 15), ModItems.gypsum, ModItems.gypsum);

		MakeNTMGreatAgain.LOG.info("Added crafting recipe: gypsum x2 -> white dye x2");
	}

	/** 骨粉 */
	public static void addGypsumBoneMealRecipe() {
		if(!hasChemRecipe("makentmgreatagain.gypsum.bonemeal")) {
			// 骨粉
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.gypsum.bonemeal")
				.setup(300, 2_000)
				.inputItems(new ComparableStack(ModItems.gypsum, 1), new ComparableStack(Items.dye, 1, 15))
				.inputFluids(new FluidStack(Fluids.WATER, 500))
				.outputItems(new ItemStack(Items.dye, 5, 15)));
		}

		MakeNTMGreatAgain.LOG.info("Added chemical plant recipe: gypsum + bone meal -> bone meal x5");
	}

	/** 砖块 */
	public static void addGypsumBrickBlastRecipe() {
		if(hasGenericRecipe(BlastFurnaceRecipesNT.INSTANCE, "makentmgreatagain.gypsum.brick")) return;

		// 砖块
		RecipeRegistrar.add(BlastFurnaceRecipesNT.INSTANCE, (GenericRecipeNoPower) new GenericRecipeNoPower("makentmgreatagain.gypsum.brick")
			.setDuration(400)
			.inputItems(new ComparableStack(Items.clay_ball, 2), new ComparableStack(ModItems.gypsum, 1))
			.outputItems(new ItemStack(Items.brick, 3)));

		MakeNTMGreatAgain.LOG.info("Added blast furnace recipe: clay + gypsum -> brick x3");
	}

	/** 含矿液、盐水、锂粉、铀粉、硼粉 */
	public static void addSeawaterAdsorptionRecipes() {
		FluidType conc = addonFluid(ModFluids.SALT_SEA_WATER);
		FluidType liquor = addonFluid(ModFluids.ORE_LIQUOR);
		FluidType brine = addonFluid(ModFluids.SALT_WATER);
		if(conc == Fluids.NONE || liquor == Fluids.NONE || brine == Fluids.NONE) return;

		// 含矿液、盐水
		if(!hasChemRecipe("makentmgreatagain.sea.adsorb")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.sea.adsorb")
				.setup(800, 8_000)
				.inputItems(new ComparableStack(com.hbm.items.ModItems.ball_resin, 1))
				.inputFluids(new FluidStack(conc, 4_000))
				.outputFluids(new FluidStack(liquor, 500), new FluidStack(brine, 3_400)));
		}

		// 锂粉、盐水
		if(!hasChemRecipe("makentmgreatagain.sea.lithium")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.sea.lithium")
				.setup(600, 6_000)
				.inputFluids(new FluidStack(liquor, 500), new FluidStack(Fluids.LYE, 400))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_lithium, 2))
				.outputFluids(new FluidStack(brine, 200)));
		}

		// 铀粉
		if(!hasChemRecipe("makentmgreatagain.sea.uranium")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.sea.uranium")
				.setup(1_200, 10_000)
				.inputFluids(new FluidStack(liquor, 1_000), new FluidStack(Fluids.NITRIC_ACID, 500), new FluidStack(Fluids.KEROSENE, 500))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_uranium, 3)));
		}

		// 硼粉、盐水
		if(!hasChemRecipe("makentmgreatagain.sea.boron")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.sea.boron")
				.setup(900, 8_000)
				.inputFluids(new FluidStack(liquor, 1_000), new FluidStack(Fluids.SULFURIC_ACID, 300))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_boron, 1))
				.outputFluids(new FluidStack(brine, 600)));
		}

		MakeNTMGreatAgain.LOG.info("Added seawater recipes: adsorb + lithium + uranium + boron");
	}

	/** 铀粉、硝酸 */
	public static void addSeawaterPUREXRecipe() {
		FluidType liquor = addonFluid(ModFluids.ORE_LIQUOR);
		if(liquor == Fluids.NONE) return;
		if(hasGenericRecipe(PUREXRecipes.INSTANCE, "makentmgreatagain.sea.purex")) return;

		// 铀粉、硝酸
		RecipeRegistrar.add(PUREXRecipes.INSTANCE, (PUREXRecipe) new PUREXRecipe("makentmgreatagain.sea.purex")
			.setup(1_200, 10_000)
			.inputFluids(new FluidStack(liquor, 1_000),
						 new FluidStack(Fluids.NITRIC_ACID, 500),
						 new FluidStack(Fluids.KEROSENE, 500))
			.outputItems(new ItemStack(com.hbm.items.ModItems.powder_uranium, 6))
			.outputFluids(new FluidStack(Fluids.NITRIC_ACID, 200)));

		MakeNTMGreatAgain.LOG.info("Added PUREX recipe: ore liquor -> uranium powder x6 + nitric acid recycle");
	}

	// ==================== 锶线 ====================
	public static void addStrontiumChemicalRecipe() {
		FluidType brine = addonFluid(ModFluids.SALT_WATER);
		if(brine == Fluids.NONE) return;
		if(hasChemRecipe("makentmgreatagain.sea.strontium")) return;

		RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.sea.strontium")
			.setup(600, 5_000)
			.inputFluids(new FluidStack(brine, 6_000), new FluidStack(Fluids.SULFURIC_ACID, 400))
			.outputItems(new ItemStack(ModItems.celestite, 1),
						 new ItemStack(ModItems.gypsum, 2)));

		MakeNTMGreatAgain.LOG.info("Added chemical plant recipe: brine + sulfuric acid -> celestite + gypsum");
	}


	/** 氧化锶 */
	public static void addStrontiumSmeltingRecipe() {
		GameRegistry.addSmelting(ModItems.celestite, new ItemStack(ModItems.strontium_oxide, 1), 0.35F);

		MakeNTMGreatAgain.LOG.info("Added furnace recipe: celestite -> strontium oxide");
	}

	/** 锶粉、炉渣锭 */
	public static void addStrontiumBlastRecipe() {
		if(hasGenericRecipe(BlastFurnaceRecipesNT.INSTANCE, "makentmgreatagain.sea.strontiumReduce")) return;

		RecipeRegistrar.add(BlastFurnaceRecipesNT.INSTANCE, (GenericRecipeNoPower) new GenericRecipeNoPower("makentmgreatagain.sea.strontiumReduce")
			.setDuration(400)
			.inputItems(new ComparableStack(ModItems.strontium_oxide, 3),
						new ComparableStack(com.hbm.items.ModItems.powder_aluminium, 2))
			.outputItems(new ItemStack(com.hbm.items.ModItems.powder_strontium, 3),
						 new ItemStack(com.hbm.items.ModItems.ingot_raw, 1, Mats.MAT_SLAG.id)));

		MakeNTMGreatAgain.LOG.info("Added blast furnace recipe: strontium oxide + aluminium -> strontium powder + slag");
	}

	/** 小撮钕粉 */
	public static void addRareEarthNeodymiumRecipe() {
		if(hasChemRecipe("makentmgreatagain.sea.rareEarthNd")) return;

		RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.sea.rareEarthNd")
			.setup(600, 6_000)
			.inputItems(new ComparableStack(com.hbm.items.ModItems.chunk_ore, 6, EnumChunkType.RARE))
			.inputFluids(new FluidStack(Fluids.SULFURIC_ACID, 500))
			.outputItems(new ItemStack(com.hbm.items.ModItems.powder_neodymium_tiny, 3)));

		MakeNTMGreatAgain.LOG.info("Added chemical plant recipe: rare earth chunks + sulfuric acid -> neodymium x1 ingot");
	}

	/** 氦-4、二氧化碳 */
	public static void addGasHeliumRecipe() {
		if(hasChemRecipe("makentmgreatagain.gas.helium")) return;

		RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.gas.helium")
			.setupNamed(400, 5_000)
			.setIcon(com.hbm.items.ModItems.gas_full, Fluids.HELIUM4.getID())
			.inputFluids(new FluidStack(Fluids.GAS, 20_000), new FluidStack(Fluids.IONGEL, 500))
			.outputFluids(new FluidStack(Fluids.HELIUM4, 100), new FluidStack(Fluids.CARBONDIOXIDE, 1_000)));

		MakeNTMGreatAgain.LOG.info("Added chemical plant recipe: natural gas -> helium-4 + carbon dioxide");
	}

	/** 丙烷与高能混合燃气：液化石油气分馏 / 石油气加氢裂解制丙烷 + 化工厂/大化工混合制高能混合燃气 */
	public static void addHighEnergyGasRecipes() {
		FluidType propane = addonFluid(ModFluids.PROPANE);
		FluidType heGas = addonFluid(ModFluids.HIGH_ENERGY_GAS);

		if(propane != Fluids.NONE && !hasChemRecipe("makentmgreatagain.gas.propane")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.gas.propane")
				.setNamed()
				.setIcon(com.hbm.items.machine.ItemFluidIcon.make(propane, 800))
				.setup(80, 300)
				.inputFluids(new FluidStack(Fluids.PETROLEUM, 1_000), new FluidStack(Fluids.HYDROGEN, 500))
				.outputFluids(new FluidStack(propane, 800), new FluidStack(Fluids.GAS, 200)));
		}

		FluidType methanol = addonFluid(ModFluids.METHANOL);
		if(propane != Fluids.NONE && methanol != Fluids.NONE && !hasChemRecipe("makentmgreatagain.gas.propane_methanol")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.gas.propane_methanol")
				.setNamed()
				.setIcon(com.hbm.items.machine.ItemFluidIcon.make(propane, 500))
				.setup(100, 400)
				.inputFluids(new FluidStack(methanol, 1_500), new FluidStack(Fluids.HYDROGEN, 1_500))
				.outputFluids(new FluidStack(propane, 500), new FluidStack(Fluids.WATER, 1_500)));
		}

		FluidType hcl = HBMCompat.hcl();
		if(propane != Fluids.NONE && !hasChemRecipe("makentmgreatagain.gas.propane_chlorination")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.gas.propane_chlorination")
				.setNamed()
				.setIcon(com.hbm.items.machine.ItemFluidIcon.make(Fluids.RADIOSOLVENT, 1_000))
				.setup(120, 600)
				.inputFluids(new FluidStack(propane, 1_000), new FluidStack(Fluids.CHLORINE, 1_500))
				.outputFluids(hcl == Fluids.NONE
					? new FluidStack[] { new FluidStack(Fluids.RADIOSOLVENT, 1_000) }
					: new FluidStack[] { new FluidStack(Fluids.RADIOSOLVENT, 1_000), new FluidStack(hcl, 1_000) }));
		}

		if(propane != Fluids.NONE && !LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.large.propane_aromatization")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.large.propane_aromatization", 280_000, 2)
				.setNamed()
				.setIcon(com.hbm.items.machine.ItemFluidIcon.make(Fluids.AROMATICS, 600))
				.setup(120, 1_200)
				.inputFluids(new FluidStack(propane, 2_000))
				.outputFluids(new FluidStack(Fluids.AROMATICS, 600), new FluidStack(Fluids.XYLENE, 300), new FluidStack(Fluids.HYDROGEN, 800)));
		}

		if(heGas == Fluids.NONE || propane == Fluids.NONE) return;

		if(!hasChemRecipe("makentmgreatagain.gas.high_energy")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.gas.high_energy")
				.setNamed()
				.setIcon(com.hbm.items.machine.ItemFluidIcon.make(heGas, 1_500))
				.setup(60, 200)
				.inputFluids(new FluidStack(Fluids.GAS, 1_000), new FluidStack(Fluids.STEAM, 500), new FluidStack(propane, 500))
				.outputFluids(new FluidStack(heGas, 1_500), new FluidStack(Fluids.WATER, 200)));
		}

		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.large.high_energy_gas")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.large.high_energy_gas", 120_000, 1)
				.setNamed()
				.setIcon(com.hbm.items.machine.ItemFluidIcon.make(heGas, 3_200))
				.setup(80, 1_500)
				.inputFluids(new FluidStack(Fluids.GAS, 2_000), new FluidStack(Fluids.STEAM, 1_000),
						new FluidStack(Fluids.HYDROGEN, 500), new FluidStack(propane, 500))
				.outputFluids(new FluidStack(heGas, 3_200), new FluidStack(Fluids.WATER, 400)));
		}
	}

	/** 液化石油气分馏制丙烷：LPG 100 mB → 丙烷 60 mB + 石油气 40 mB */
	public static void addPropaneFractionRecipe() {
		FluidType propane = addonFluid(ModFluids.PROPANE);
		if(propane == Fluids.NONE) return;
		if(FractionRecipes.fractions.containsKey(Fluids.LPG)) return;

		FractionRecipes.fractions.put(Fluids.LPG,
			new Pair<FluidStack, FluidStack>(new FluidStack(propane, 60), new FluidStack(Fluids.PETROLEUM, 40)));
	}

	/** 液化高能混合燃气：对标原版 PETROLEUM -> LPG 的二段压缩液化 */
	public static void addHighEnergyGasCompressorRecipes() {
		FluidType heGas = addonFluid(ModFluids.HIGH_ENERGY_GAS);
		FluidType lheGas = addonFluid(ModFluids.LIQUEFIED_HIGH_ENERGY_GAS);
		if(heGas == Fluids.NONE || lheGas == Fluids.NONE) return;

		Pair<FluidType, Integer> stage0 = new Pair<FluidType, Integer>(heGas, 0);
		Pair<FluidType, Integer> stage1 = new Pair<FluidType, Integer>(heGas, 1);
		if(!CompressorRecipes.recipes.containsKey(stage0)) {
			CompressorRecipes.recipes.put(stage0,
				new CompressorRecipes.CompressorRecipe(2_000, new FluidStack(heGas, 2_000, 1), 20));
		}
		if(!CompressorRecipes.recipes.containsKey(stage1)) {
			CompressorRecipes.recipes.put(stage1,
				new CompressorRecipes.CompressorRecipe(2_000, new FluidStack(lheGas, 1_000, 0), 20));
		}
	}

	/** 甘油、生物燃料、硝基苯、水、硝基甲烷、二氧化碳、二硝基苯、高辛烷航空汽油、硝酸甘油、硝化煤油萃取剂、四氧化二氮、甲醇、氨、硝酸 */
	public static void addPetrochemRecipes() {
		FluidType glycerol = addonFluid(ModFluids.GLYCEROL);
		FluidType nitrobenzene = addonFluid(ModFluids.NITROBENZENE);
		FluidType dinitrobenzene = addonFluid(ModFluids.DINITROBENZENE);
		FluidType nitromethane = addonFluid(ModFluids.NITROMETHANE);
		FluidType tbpkero = addonFluid(ModFluids.TBP_KERO);
		FluidType avgas = addonFluid(ModFluids.AVGAS_RU);
		FluidType n2o4 = addonFluid(ModFluids.N2O4);
		FluidType methanol = addonFluid(ModFluids.METHANOL);
		FluidType ammonia = addonFluid(ModFluids.AMMONIA);
		if(glycerol == Fluids.NONE || nitrobenzene == Fluids.NONE || dinitrobenzene == Fluids.NONE
			|| nitromethane == Fluids.NONE || tbpkero == Fluids.NONE || avgas == Fluids.NONE || n2o4 == Fluids.NONE) {
			MakeNTMGreatAgain.LOG.warn("[配方] 石油三期流体未注册，跳过整组石油配方");
			return;
		}
		int pu = GeneralConfig.enable528PressurizedRecipes ? 1 : 0;

		// 甘油、生物燃料
		if(!hasChemRecipe("makentmgreatagain.petro.glycerol")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.petro.glycerol")
				.setup(250, 400)
				.inputFluids(new FluidStack(Fluids.SUNFLOWEROIL, 1_000), new FluidStack(Fluids.ETHANOL, 300), new FluidStack(Fluids.LYE, 200))
				.outputFluids(new FluidStack(glycerol, 500), new FluidStack(Fluids.BIOFUEL, 800)));
		}

		// 甘油、生物燃料
		if(!hasChemRecipe("makentmgreatagain.petro.glycerol.fish")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.petro.glycerol.fish")
				.setup(250, 400)
				.inputFluids(new FluidStack(Fluids.FISHOIL, 1_000), new FluidStack(Fluids.ETHANOL, 300), new FluidStack(Fluids.LYE, 200))
				.outputFluids(new FluidStack(glycerol, 400), new FluidStack(Fluids.BIOFUEL, 700)));
		}

		// 硝基苯、水
		if(!hasChemRecipe("makentmgreatagain.petro.nitrobenzene.coal")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.petro.nitrobenzene.coal")
				.setup(300, 800)
				.inputFluids(new FluidStack(Fluids.COALOIL, 500), new FluidStack(Fluids.NITRIC_ACID, 300), new FluidStack(Fluids.SULFURIC_ACID, 1_200))
				.outputFluids(new FluidStack(nitrobenzene, 1_600), new FluidStack(Fluids.WATER, 400)));
		}

		// 硝基甲烷、水、二氧化碳
		if(!hasChemRecipe("makentmgreatagain.petro.nitromethane")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.petro.nitromethane")
				.setup(400, 1_000)
				.inputFluids(new FluidStack(Fluids.GAS, 500, pu), new FluidStack(Fluids.NITRIC_ACID, 300), new FluidStack(Fluids.WATER, 1_200))
				.outputFluids(new FluidStack(nitromethane, 1_500), new FluidStack(Fluids.CARBONDIOXIDE, 500)));
		}

		// 硝基苯、水
		if(!hasChemRecipe("makentmgreatagain.petro.nitrobenzene.aromatic")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.petro.nitrobenzene.aromatic")
				.setup(280, 800)
				.inputFluids(new FluidStack(Fluids.AROMATICS, 500), new FluidStack(Fluids.NITRIC_ACID, 250), new FluidStack(Fluids.SULFURIC_ACID, 750))
				.outputFluids(new FluidStack(nitrobenzene, 1_500), new FluidStack(Fluids.WATER, 500)));
		}

		// 二硝基苯、水
		if(!hasChemRecipe("makentmgreatagain.petro.dinitrobenzene")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.petro.dinitrobenzene")
				.setup(450, 1_000)
				.inputFluids(new FluidStack(nitrobenzene, 350), new FluidStack(Fluids.NITRIC_ACID, 850), new FluidStack(Fluids.SULFURIC_ACID, 1_300))
				.outputFluids(new FluidStack(dinitrobenzene, 2_000), new FluidStack(Fluids.WATER, 500)));
		}

		// 高辛烷航空汽油
		if(!hasChemRecipe("makentmgreatagain.petro.avgas.blend")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.petro.avgas.blend")
				.setup(150, 600)
				.inputFluids(new FluidStack(Fluids.GASOLINE, 1_200), new FluidStack(Fluids.AROMATICS, 200), new FluidStack(Fluids.XYLENE, 100))
				.outputFluids(new FluidStack(avgas, 1_500)));
		}

		// 硝酸甘油、水
		if(!hasChemRecipe("makentmgreatagain.petro.nitroglycerin")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.petro.nitroglycerin")
				.setup(200, 700)
				.inputFluids(new FluidStack(glycerol, 800), new FluidStack(Fluids.NITRIC_ACID, 1_000), new FluidStack(Fluids.SULFURIC_ACID, 400))
				.outputFluids(new FluidStack(Fluids.NITROGLYCERIN, 1_000), new FluidStack(Fluids.WATER, 400)));
		}

		// 硝化煤油萃取剂、水
		if(!hasChemRecipe("makentmgreatagain.petro.tbpkero")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.petro.tbpkero")
				.setup(300, 800)
				.inputFluids(new FluidStack(Fluids.KEROSENE, 500), new FluidStack(Fluids.NITRIC_ACID, 300), new FluidStack(Fluids.SULFURIC_ACID, 500))
				.outputFluids(new FluidStack(tbpkero, 1_000), new FluidStack(Fluids.WATER, 300)));
		}

		// 四氧化二氮、水
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.petro.n2o4")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.petro.n2o4", 300_000)
				.setup(350, 1_000)
				.inputFluids(new FluidStack(Fluids.NITRIC_ACID, 1_000, pu), new FluidStack(Fluids.OXYGEN, 2_000))
				.outputFluids(new FluidStack(n2o4, 2_500), new FluidStack(Fluids.WATER, 500)));
		}

		// 高辛烷航空汽油
		if(!hasChemRecipe("makentmgreatagain.petro.avgas.reform")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.petro.avgas.reform")
				.setup(180, 800)
				.inputFluids(new FluidStack(Fluids.GASOLINE, 1_500), new FluidStack(Fluids.REFORMATE, 300), new FluidStack(Fluids.AROMATICS, 200))
				.outputFluids(new FluidStack(avgas, 2_000)));
		}

		// 甲醇
		if(methanol != Fluids.NONE && !hasChemRecipe("makentmgreatagain.petro.methanol")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.petro.methanol")
				.setup(300, 800)
				.inputFluids(new FluidStack(Fluids.SYNGAS, 1_000), new FluidStack(Fluids.HYDROGEN, 2_000))
				.outputFluids(new FluidStack(methanol, 3_000)));
		}

		// 航天版可能复用同一氨流体，但其配方 ID/工艺不同，不代表附属产线已存在。
		if(ammonia != Fluids.NONE && !hasChemRecipe("makentmgreatagain.petro.ammonia")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.petro.ammonia")
				.setup(250, 900)
				.inputFluids(new FluidStack(Fluids.AIR, 1_500), new FluidStack(Fluids.HYDROGEN, 600))
				.outputFluids(new FluidStack(ammonia, 800), new FluidStack(Fluids.WATER, 200)));
		}
		// 下游独立判重；允许宿主氨配方与附属硝酸配方并存。
		if(ammonia != Fluids.NONE && !hasChemRecipe("makentmgreatagain.petro.nitricfromammonia")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.petro.nitricfromammonia")
				.setup(100, 100)
				.inputFluids(new FluidStack(ammonia, 1_000), new FluidStack(Fluids.WATER, 500))
				.outputFluids(new FluidStack(Fluids.NITRIC_ACID, 1_000)));
		}

		// 528 加压：天然气 / 硝酸必须先过压缩机
		if(pu == 1) {
			CompressorRecipes.recipes.put(new Pair(Fluids.GAS, 0),
				new CompressorRecipes.CompressorRecipe(1_000, new FluidStack(Fluids.GAS, 1_000, 1), 20));
			CompressorRecipes.recipes.put(new Pair(Fluids.NITRIC_ACID, 0),
				new CompressorRecipes.CompressorRecipe(1_000, new FluidStack(Fluids.NITRIC_ACID, 1_000, 1), 20));
		}

		MakeNTMGreatAgain.LOG.info("Added 11 chemical plant recipes: oil phase 1-3 petrochemicals");
	}

	/** 苯胺、水 */
	public static void addAnilineHydrotreatingRecipe() {
		FluidType nb = addonFluid(ModFluids.NITROBENZENE);
		FluidType an = addonFluid(ModFluids.ANILINE);
		if(nb == Fluids.NONE || an == Fluids.NONE) return;
		if(HydrotreatingRecipes.recipes.containsKey(nb)) return;

		HydrotreatingRecipes.recipes.put(nb, new Triplet<FluidStack, FluidStack, FluidStack>(
			new FluidStack(Fluids.HYDROGEN, 15, 1),
			new FluidStack(an, 95),
			new FluidStack(Fluids.WATER, 5)));

		MakeNTMGreatAgain.LOG.info("Added hydrotreating recipe: nitrobenzene + hydrogen -> aniline");
	}

	/** 减压重油、重整油、减压轻油、重整气、芳香烃、高硫天然气、液氢 */
	public static void addBTXUpstreamRecipes() {

		// 减压重油、重整油、减压轻油、重整气
		if(!VacuumRefineryRecipes.recipes.containsKey(Fluids.CRACKOIL_DS)) {
			VacuumRefineryRecipes.recipes.put(Fluids.CRACKOIL_DS, new VacuumRefineryRecipes.VacuumRefineryRecipe(
				new FluidStack(Fluids.HEAVYOIL_VACUUM, 30),
				new FluidStack(Fluids.REFORMATE, 35),
				new FluidStack(Fluids.LIGHTOIL_VACUUM, 25),
				new FluidStack(Fluids.REFORMGAS, 10)));
		}

		// 芳香烃、高硫天然气
		if(!HydrotreatingRecipes.recipes.containsKey(Fluids.COALGAS)) {
			HydrotreatingRecipes.recipes.put(Fluids.COALGAS, new Triplet<FluidStack, FluidStack, FluidStack>(
				new FluidStack(Fluids.HYDROGEN, 10, 1),
				new FluidStack(Fluids.AROMATICS, 20),
				new FluidStack(Fluids.SOURGAS, 10)));
		}

		// 重整油、芳香烃、液氢
		if(!ReformingRecipes.recipes.containsKey(Fluids.NAPHTHA_DS)) {
			ReformingRecipes.recipes.put(Fluids.NAPHTHA_DS, new Triplet<FluidStack, FluidStack, FluidStack>(
				new FluidStack(Fluids.REFORMATE, 50),
				new FluidStack(Fluids.AROMATICS, 20),
				new FluidStack(Fluids.HYDROGEN, 10)));
		}

		MakeNTMGreatAgain.LOG.info("[BTX] 真空炼油厂 / 加氢 / 重整 上游注入完成，真空表当前 " + VacuumRefineryRecipes.recipes.size()
			+ " 条，含脱硫裂化油：" + VacuumRefineryRecipes.recipes.containsKey(Fluids.CRACKOIL_DS));
	}

	/** 柴油、高硫天然气 */
	public static void addHeavyOilHydrocrackingRecipe() {

		if(!HydrotreatingRecipes.recipes.containsKey(Fluids.HEAVYOIL)) {
			HydrotreatingRecipes.recipes.put(Fluids.HEAVYOIL, new Triplet<FluidStack, FluidStack, FluidStack>(
				new FluidStack(Fluids.HYDROGEN, 12, 1),
				new FluidStack(Fluids.DIESEL, 55),
				new FluidStack(Fluids.SOURGAS, 20)));
			MakeNTMGreatAgain.LOG.info("[重油] 加氢表注入重油加氢裂化，当前 " + HydrotreatingRecipes.recipes.size() + " 条");
		}
	}

	/** 裂化油、石油气、芳香烃 */
	public static void addHeavyOilCrackingRecipes() {

		if(!CrackingRecipes.cracking.containsKey(Fluids.HEAVYOIL)) {
			CrackingRecipes.cracking.put(Fluids.HEAVYOIL, new Pair<FluidStack, FluidStack>(
				new FluidStack(Fluids.CRACKOIL, 70), new FluidStack(Fluids.PETROLEUM, 30)));
		}

		if(!CrackingRecipes.cracking.containsKey(Fluids.HEAVYOIL_VACUUM)) {
			CrackingRecipes.cracking.put(Fluids.HEAVYOIL_VACUUM, new Pair<FluidStack, FluidStack>(
				new FluidStack(Fluids.CRACKOIL, 55), new FluidStack(Fluids.AROMATICS, 30)));
		}

		MakeNTMGreatAgain.LOG.info("[重油] 裂化表注入重油 / 减压重油，当前 " + CrackingRecipes.cracking.size()
			+ " 条，含重油：" + CrackingRecipes.cracking.containsKey(Fluids.HEAVYOIL)
			+ "，含减压重油：" + CrackingRecipes.cracking.containsKey(Fluids.HEAVYOIL_VACUUM));
	}

	/** 润滑油、沥青、高纯炭黑、水 */
	public static void addHeavyOilChemicalRecipes() {

		// 润滑油、沥青
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.heavy.deasphalt")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.heavy.deasphalt", 120_000)
				.setup(300, 2_000)
				.inputFluids(new FluidStack(Fluids.HEAVYOIL_VACUUM, 1_000), new FluidStack(Fluids.LPG, 500))
				.outputFluids(new FluidStack(Fluids.LUBRICANT, 500), new FluidStack(Fluids.BITUMEN, 300)));
		}

		// 高纯炭黑、水
		if(ModItems.carbon_black_pure != null && !LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.heavy.carbonblack")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.heavy.carbonblack", 150_000)
				.setup(400, 4_500)
				.inputFluids(new FluidStack(Fluids.HEAVYOIL, 1_000), new FluidStack(Fluids.OXYGEN, 1_000),
							 new FluidStack(Fluids.CRYOGEL, 40))
				.outputItems(new ItemStack(ModItems.carbon_black_pure, 4))
				.outputFluids(new FluidStack(Fluids.WATER, 600)));
		}
	}

	/** 重油下游汇总入口 */
	public static void addHeavyOilDownstreamRecipes() {
		addHeavyOilHydrocrackingRecipe();
		addHeavyOilCrackingRecipes();
		addHeavyOilChemicalRecipes();
	}

	/** 聚合物锭、电木锭、高辛烷航空汽油、高级固态燃料、二硝基苯、水、铀粉、硝酸、生物燃料、甘油、苯胺、有机溶剂 */
	public static void addPetrochemDownstreamRecipes() {
		FluidType glycerol = addonFluid(ModFluids.GLYCEROL);
		FluidType nitrobenzene = addonFluid(ModFluids.NITROBENZENE);
		FluidType dinitrobenzene = addonFluid(ModFluids.DINITROBENZENE);
		FluidType nitromethane = addonFluid(ModFluids.NITROMETHANE);
		FluidType aniline = addonFluid(ModFluids.ANILINE);
		FluidType tbpkero = addonFluid(ModFluids.TBP_KERO);
		FluidType avgas = addonFluid(ModFluids.AVGAS_RU);
		FluidType n2o4 = addonFluid(ModFluids.N2O4);
		FluidType methanol = addonFluid(ModFluids.METHANOL);

		// 聚合物锭
		if(aniline != Fluids.NONE && glycerol != Fluids.NONE && !hasChemRecipe("makentmgreatagain.down.polyurethane")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.down.polyurethane")
				.setup(100, 600)
				.inputFluids(new FluidStack(aniline, 400), new FluidStack(Fluids.PHOSGENE, 400),
							 new FluidStack(glycerol, 200))
				.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_polymer, 8)));
		}

		// 电木锭
		if(methanol != Fluids.NONE && !hasChemRecipe("makentmgreatagain.down.bakelite")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.down.bakelite")
				.setup(150, 800)
				.inputFluids(new FluidStack(methanol, 600), new FluidStack(Fluids.AROMATICS, 600))
				.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_bakelite, 8)));
		}

		// 高辛烷航空汽油
		if(methanol != Fluids.NONE && avgas != Fluids.NONE && !hasChemRecipe("makentmgreatagain.down.avgas.mtbe")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.down.avgas.mtbe")
				.setup(150, 500)
				.inputFluids(new FluidStack(methanol, 1_000), new FluidStack(Fluids.UNSATURATEDS, 500),
							 new FluidStack(Fluids.GASOLINE, 500))
				.outputFluids(new FluidStack(avgas, 2_000)));
		}

		// 高级固态燃料
		if(nitromethane != Fluids.NONE && !hasChemRecipe("makentmgreatagain.down.advfuel")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.down.advfuel")
				.setup(120, 400)
				.inputItems(new ComparableStack(com.hbm.items.ModItems.solid_fuel, 2))
				.inputFluids(new FluidStack(nitromethane, 400), new FluidStack(Fluids.NITRIC_ACID, 100))
				.outputItems(new ItemStack(com.makentmgreatagain.init.ModItems.solid_fuel_adv, 4)));
		}

		// 二硝基苯、水
		if(n2o4 != Fluids.NONE && nitrobenzene != Fluids.NONE && dinitrobenzene != Fluids.NONE
			&& !hasChemRecipe("makentmgreatagain.down.dinitro.n2o4")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.down.dinitro.n2o4")
				.setup(400, 900)
				.inputFluids(new FluidStack(nitrobenzene, 500), new FluidStack(n2o4, 500),
							 new FluidStack(Fluids.WATER, 1_500))
				.outputFluids(new FluidStack(dinitrobenzene, 2_500)));
		}

		// 铀粉、硝酸
		FluidType liquor = addonFluid(ModFluids.ORE_LIQUOR);
		if(tbpkero != Fluids.NONE && liquor != Fluids.NONE
			&& !hasGenericRecipe(PUREXRecipes.INSTANCE, "makentmgreatagain.down.tbp.purex")) {
			RecipeRegistrar.add(PUREXRecipes.INSTANCE, (PUREXRecipe) new PUREXRecipe("makentmgreatagain.down.tbp.purex")
				.setup(1_200, 12_000)
				.inputFluids(new FluidStack(liquor, 1_000), new FluidStack(Fluids.NITRIC_ACID, 500),
							 new FluidStack(tbpkero, 300))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_uranium, 9))
				.outputFluids(new FluidStack(Fluids.NITRIC_ACID, 300)));
		}

		// 生物燃料、甘油
		if(methanol != Fluids.NONE && glycerol != Fluids.NONE
			&& !hasChemRecipe("makentmgreatagain.down.biodiesel")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.down.biodiesel")
				.setup(80, 400)
				.inputFluids(new FluidStack(methanol, 300), new FluidStack(Fluids.SUNFLOWEROIL, 1_000),
							 new FluidStack(Fluids.LYE, 100))
				.outputFluids(new FluidStack(Fluids.BIOFUEL, 1_000), new FluidStack(glycerol, 250)));
		}

		// 苯胺、水
		FluidType hcl = HBMCompat.hcl();
		if(nitrobenzene != Fluids.NONE && aniline != Fluids.NONE && hcl != Fluids.NONE
			&& !hasChemRecipe("makentmgreatagain.down.aniline.bechamp")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.down.aniline.bechamp")
				.setup(120, 5_000)
				.inputItems(new OreDictStack("dustIron", 1))
				.inputFluids(new FluidStack(nitrobenzene, 1_000), new FluidStack(hcl, 200), new FluidStack(Fluids.SULFURIC_ACID, 1_300))
				.outputFluids(new FluidStack(aniline, 2_000), new FluidStack(Fluids.WATER, 500)));
		}

		// 有机溶剂
		if(tbpkero != Fluids.NONE && !hasChemRecipe("makentmgreatagain.down.solvent")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.down.solvent")
				.setup(40, 300)
				.inputFluids(new FluidStack(tbpkero, 200), new FluidStack(Fluids.KEROSENE, 400), new FluidStack(Fluids.WATER, 400))
				.outputFluids(new FluidStack(Fluids.SOLVENT, 1_000)));
		}

		MakeNTMGreatAgain.LOG.info("Added 9 petrochemical downstream recipes (PU/bakelite/MTBE/advfuel/N2O4/TBP-PUREX/biodiesel/bechamp/solvent)");
	}

	/** 氦-3
	public static void addFusionHelium3Recipe() {
		if(hasGenericRecipe(FusionRecipes.INSTANCE, "makentmgreatagain.fus.dd3")) return;

		RecipeRegistrar.add(FusionRecipes.INSTANCE, (FusionRecipe) new FusionRecipe("makentmgreatagain.fus.dd3")
			.setInputEnergy(500_000).setOutputEnergy(1_000_000).setOutputFlux(0)
			.setRGB(0.2F, 0.2F, 1F) // 氦等离子体的蓝
			.setNamed().setIcon(com.hbm.items.ModItems.gas_full, Fluids.HELIUM3.getID())
			.setPower(25_000).setDuration(100)
			.inputFluids(new FluidStack(Fluids.DEUTERIUM, 40))
			.outputFluids(new FluidStack(Fluids.HELIUM3, 1_000)));

		MakeNTMGreatAgain.LOG.info("Added fusion recipe: deuterium plasma -> helium-3 (aneutronic branch)");
	}
	**/

	/** 铋粒 */
	public static void addBismuthRecoveryRecipes() {
		// 铋粒
		String[] technetiumRecipes = {
			"purex.zirnoxmeu", "purex.zirnoxmox", "purex.zirnoxmep",
			"purex.zirnoxheu233", "purex.zirnoxheu235", "purex.zirnoxzfbmox"
		};
		for(String name : technetiumRecipes) appendBismuth(name, 3);

		// 铋粒
		appendBismuth("purex.zirnoxnu", 1);

		MakeNTMGreatAgain.LOG.info("Added bismuth byproduct to ZIRNOX PUREX recipes (3 per technetium recipe, 1 for natural uranium)");
	}

	/** 给指定 PUREX 配方追加铋粒输出；配方不存在或已追加过则什么也不做。 */
	private static void appendBismuth(String recipeName, int amount) {
		GenericRecipe recipe = PUREXRecipes.INSTANCE.recipeNameMap.get(recipeName);
		if(recipe == null) return;

		IOutput[] current = recipe.outputItem;
		if(current != null) {
			for(IOutput out : current) {
				if(out instanceof ChanceOutput) {
					ItemStack stack = ((ChanceOutput) out).stack;
					if(stack != null && stack.getItem() == com.hbm.items.ModItems.nugget_bismuth) return;
				}
			}
		}

		int base = current == null ? 0 : current.length;
		// outputItemLimit() == 6，最多加到 6 格
		IOutput[] extended = new IOutput[base + 1];
		if(current != null) System.arraycopy(current, 0, extended, 0, base);
		extended[base] = new ChanceOutput(new ItemStack(com.hbm.items.ModItems.nugget_bismuth, amount));
		recipe.outputItem = extended;
	}

	// ==================== 木浆路线 ====================

	/** 木框架、钢脚手架 */
	public static void addWoodFrameRecipe() {
		if(hasChemRecipe("makentmgreatagain.wood.frame")) return;

		RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.wood.frame")
			.setup(200, 3_000)
			.inputItems(new ComparableStack(Items.stick, 16),
						new ComparableStack(com.hbm.blocks.ModBlocks.steel_scaffold, 4))
			.inputFluids(new FluidStack(Fluids.WATER, 4_000))
			.outputItems(new ItemStack(ModItems.wood_frame, 1),
						 new ItemStack(com.hbm.blocks.ModBlocks.steel_scaffold, 4)));

		MakeNTMGreatAgain.LOG.info("Added chemical plant recipe: wood frame (scaffold returned)");
	}

	/** 木质浆料 */
	public static void addWoodMashMixerRecipe() {
		FluidType mash = addonFluid(ModFluids.WOOD_MASH);
		if(mash == Fluids.NONE) return;
		if(MixerRecipes.getOutput(mash) != null) return;

		AddonMixerRecipe recipe = new AddonMixerRecipe(1_000, 100);
		recipe.input1 = new FluidStack(Fluids.WOODOIL, 2_000);
		recipe.input2 = new FluidStack(Fluids.WATER, 1_000);

		MixerRecipes.register(mash, recipe);
		MakeNTMGreatAgain.LOG.info("Added mixer recipe: wood oil + water -> wood mash");
	}

	/** 木质浆料 */
	public static void addWoodMashChemicalRecipe() {
		FluidType mash = addonFluid(ModFluids.WOOD_MASH);
		if(mash == Fluids.NONE) return;
		if(hasChemRecipe("makentmgreatagain.wood.mash")) return;

		RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.wood.mash")
			.setup(200, 2_500)
			.inputFluids(new FluidStack(Fluids.WOODOIL, 2_000),
						 new FluidStack(Fluids.WATER, 1_000),
						 new FluidStack(Fluids.LYE, 100))
			.outputFluids(new FluidStack(mash, 1_500)));

		MakeNTMGreatAgain.LOG.info("Added chemical plant recipe: wood oil + water + lye -> wood mash");
	}

	/** 白桦浆、金合欢浆、云杉浆、橡木浆、丛林浆、深色橡木浆 */
	public static void addWoodPulpRecipes() {
		// 云杉走亚硫酸盐法：亚硫酸钠 + SO2 > 单 SO2 > 硫酸兜底
		FluidType sulfite = addonFluid(ModFluids.SULFUR_DIOXIDE);
		FluidType sulphiteSalt = addonFluid(ModFluids.SODIUM_SULPHITE);

		FluidStack[] spruceExtras;
		int spruceOutput = 1_500;
		if(sulphiteSalt != Fluids.NONE && sulfite != Fluids.NONE) {
			spruceExtras = new FluidStack[] {
				new FluidStack(sulphiteSalt, 600),
				new FluidStack(sulfite, 200)
			};
			spruceOutput = 1_600;
		} else if(sulfite != Fluids.NONE) {
			spruceExtras = new FluidStack[] {
				new FluidStack(sulfite, 300),
				new FluidStack(Fluids.WATER, 500)
			};
		} else {
			spruceExtras = new FluidStack[] {
				new FluidStack(Fluids.SULFURIC_ACID, 300),
				new FluidStack(Fluids.WATER, 500)
			};
		}

		addWoodPulp("makentmgreatagain.pulp.birch",    ModFluids.BIRCH_PULP,    1_800, 800, null,
			new FluidStack(Fluids.WATER, 800));
		addWoodPulp("makentmgreatagain.pulp.acacia",   ModFluids.ACACIA_PULP,   1_600, 500, null,
			new FluidStack(Fluids.LYE, 200), new FluidStack(Fluids.PEROXIDE, 150));
		addWoodPulp("makentmgreatagain.pulp.spruce",   ModFluids.SPRUCE_PULP,   spruceOutput, 500, null,
			spruceExtras);
		addWoodPulp("makentmgreatagain.pulp.oak",      ModFluids.OAK_PULP,      1_500, 450, null,
			new FluidStack(Fluids.LYE, 250), new FluidStack(Fluids.WATER, 300));
		addWoodPulp("makentmgreatagain.pulp.jungle",   ModFluids.JUNGLE_PULP,   1_450, 600,
			new OreDictStack(S.dust(), 1),
			new FluidStack(Fluids.LYE, 300));

		// 丛林浆：硫酸钠路线
		if(ModItems.powder_sodium_sulfate != null) {
			addWoodPulp("makentmgreatagain.pulp.jungle.sulfate", ModFluids.JUNGLE_PULP, 1_450, 620,
				new ComparableStack(ModItems.powder_sodium_sulfate, 1),
				new FluidStack(Fluids.LYE, 350));
		}

		addWoodPulp("makentmgreatagain.pulp.dark_oak", ModFluids.DARK_OAK_PULP, 1_300, 700, null,
			new FluidStack(Fluids.LYE, 350), new FluidStack(Fluids.STEAM, 500));
	}

	/** 单条制浆配方：木质浆料 1000 + 助剂 → 该种木浆。item 可为 null（纯流体工艺）。 */
	private static void addWoodPulp(String name, ModFluids.FluidDef pulpDef, int output,
			int duration, AStack item, FluidStack... extras) {
		FluidType mash = addonFluid(ModFluids.WOOD_MASH);
		FluidType pulp = addonFluid(pulpDef);
		if(mash == Fluids.NONE || pulp == Fluids.NONE) return;
		if(hasChemRecipe(name)) return;

		FluidStack[] in = new FluidStack[extras.length + 1];
		in[0] = new FluidStack(mash, 1_000);
		System.arraycopy(extras, 0, in, 1, extras.length);

		// 只有 jungle.sulfate 有中文名，其余不加 setNamed()
		GenericRecipe recipe = new GenericRecipe(name);
		if(name.equals("makentmgreatagain.pulp.jungle.sulfate")) recipe.setNamed();
		recipe.setup(duration, 3_000)
			.inputFluids(in)
			.outputFluids(new FluidStack(pulp, output));
		if(item != null) recipe.inputItems(item);

		RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, recipe);
	}

	/** 橡木原木、云杉原木、白桦原木、丛林木、金合欢原木、深色橡木原木 */
	public static void addWoodPulpCrystallizerRecipes() {
		if(ModItems.wood_frame == null) return;

		// 原版原木：log 前 4 种，log2 放金合欢 / 深色橡木
		crystallize(ModFluids.OAK_PULP,      Blocks.log,  0);   // 橡木
		crystallize(ModFluids.SPRUCE_PULP,   Blocks.log,  1);   // 云杉
		crystallize(ModFluids.BIRCH_PULP,    Blocks.log,  2);   // 白桦
		crystallize(ModFluids.JUNGLE_PULP,   Blocks.log,  3);   // 丛林
		crystallize(ModFluids.ACACIA_PULP,   Blocks.log2, 0);   // 金合欢
		crystallize(ModFluids.DARK_OAK_PULP, Blocks.log2, 1);   // 深色橡木

		MakeNTMGreatAgain.LOG.info("Added crystallizer recipes: wood frame + pulp -> 4 logs");
	}

	/** 单条结晶：registerRecipe 的键是 (固体, 流体类型)，同键覆盖，重复调用幂等。 */
	private static void crystallize(ModFluids.FluidDef def, net.minecraft.block.Block log, int logMeta) {
		FluidType pulp = addonFluid(def);
		if(pulp == Fluids.NONE) return;

		CrystallizerRecipes.CrystallizerRecipe recipe =
			new CrystallizerRecipes.CrystallizerRecipe(new ItemStack(log, 4, logMeta), 600);

		CrystallizerRecipes.registerRecipe(new ComparableStack(ModItems.wood_frame), recipe,
			new FluidStack(pulp, 4_000));
	}

	/** 删除钍232→钍燃料棒的除气机配方（锭/粒/坯料三种形态，用户要求）。
	 *  挂 OutgasserRecipes 重载监听 + postInit 兜底，/ntmreload 重建后仍会再删一次。 */
	public static void removeThoriumFuelOutgasserRecipes() {
		OutgasserRecipes.recipes.remove(new OreDictStack(TH232.ingot()));
		OutgasserRecipes.recipes.remove(new OreDictStack(TH232.nugget()));
		OutgasserRecipes.recipes.remove(new OreDictStack(TH232.billet()));
	}

	/** 木浆制油三段链（数值定稿见 BioOilChainSpec）：
	 *  ① 化学工厂：木浆2000+蒸汽1500+氢500 → 生物原油2000+水1000（六种木浆各一条）
	 *  ② 大化工：生物原油1000+氢1500 → 粗合成油1500+CO₂500（TU20万，无需催化剂）
	 *  ③ 大化工：粗合成油1000+乙醇1000+氢1000+氧1000 → 原油2500+水1000（TU35万，无需催化剂） */
	public static void addBioOilChainRecipes() {
		FluidType bio = addonFluid(ModFluids.BIO_CRUDE);
		FluidType synth = addonFluid(ModFluids.RAW_SYNTH_OIL);
		if(bio == Fluids.NONE || synth == Fluids.NONE) return;

		// ① 浆料解聚：六种木浆各一条
		bioDepoly("makentmgreatagain.biooil.depoly.birch",    ModFluids.BIRCH_PULP,    bio);
		bioDepoly("makentmgreatagain.biooil.depoly.oak",      ModFluids.OAK_PULP,      bio);
		bioDepoly("makentmgreatagain.biooil.depoly.spruce",   ModFluids.SPRUCE_PULP,   bio);
		bioDepoly("makentmgreatagain.biooil.depoly.jungle",   ModFluids.JUNGLE_PULP,   bio);
		bioDepoly("makentmgreatagain.biooil.depoly.acacia",   ModFluids.ACACIA_PULP,   bio);
		bioDepoly("makentmgreatagain.biooil.depoly.dark_oak", ModFluids.DARK_OAK_PULP, bio);

		// 木油直制生物原油（大化工独占，跳过制浆，无需催化剂）
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.biooil.wood")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.biooil.wood",
					BioOilChainSpec.WOOD_HEAT, BioOilChainSpec.WOOD_CATALYST)
				.setup(BioOilChainSpec.WOOD_DURATION, BioOilChainSpec.WOOD_POWER)
				.inputFluids(new FluidStack(Fluids.WOODOIL, BioOilChainSpec.WOOD_IN[0]),
							 new FluidStack(Fluids.HYDROGEN, BioOilChainSpec.WOOD_IN[1]),
							 new FluidStack(Fluids.STEAM, BioOilChainSpec.WOOD_IN[2]))
				.outputFluids(new FluidStack(bio, BioOilChainSpec.WOOD_OUT[0]),
							  new FluidStack(Fluids.WATER, BioOilChainSpec.WOOD_OUT[1]),
							  new FluidStack(Fluids.CARBONDIOXIDE, BioOilChainSpec.WOOD_OUT[2])));
		}

		// ② 加氢脱氧（大化工独占，无需催化剂）
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.biooil.hydro")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.biooil.hydro",
					BioOilChainSpec.HYDRO_HEAT, BioOilChainSpec.HYDRO_CATALYST)
				.setup(BioOilChainSpec.HYDRO_DURATION, BioOilChainSpec.HYDRO_POWER)
				.inputFluids(new FluidStack(bio, BioOilChainSpec.HYDRO_IN[0]),
							 new FluidStack(Fluids.HYDROGEN, BioOilChainSpec.HYDRO_IN[1]))
				.outputFluids(new FluidStack(synth, BioOilChainSpec.HYDRO_OUT[0]),
							  new FluidStack(Fluids.CARBONDIOXIDE, BioOilChainSpec.HYDRO_OUT[1])));
		}

		// ③ 异构重整（大化工独占，无需催化剂）
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.biooil.reform")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.biooil.reform",
					BioOilChainSpec.REFORM_HEAT, BioOilChainSpec.REFORM_CATALYST)
				.setup(BioOilChainSpec.REFORM_DURATION, BioOilChainSpec.REFORM_POWER)
				.inputFluids(new FluidStack(synth, BioOilChainSpec.REFORM_IN[0]),
							 new FluidStack(Fluids.ETHANOL, BioOilChainSpec.REFORM_IN[1]),
							 new FluidStack(Fluids.HYDROGEN, BioOilChainSpec.REFORM_IN[2]),
							 new FluidStack(Fluids.OXYGEN, BioOilChainSpec.REFORM_IN[3]))
				.outputFluids(new FluidStack(Fluids.OIL, BioOilChainSpec.REFORM_OUT[0]),
							  new FluidStack(Fluids.WATER, BioOilChainSpec.REFORM_OUT[1])));
		}

		MakeNTMGreatAgain.LOG.info("Added bio-oil chain: 6x pulp depolymerization + hydrodeoxygenation + reforming -> crude oil");
	}

	/** 单条浆料解聚配方。 */
	private static void bioDepoly(String name, ModFluids.FluidDef pulpDef, FluidType bio) {
		FluidType pulp = addonFluid(pulpDef);
		if(pulp == Fluids.NONE || hasChemRecipe(name)) return;

		RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe(name)
			.setup(BioOilChainSpec.DEPOLY_DURATION, BioOilChainSpec.DEPOLY_POWER)
			.inputFluids(new FluidStack(pulp, BioOilChainSpec.DEPOLY_IN[0]),
						 new FluidStack(Fluids.STEAM, BioOilChainSpec.DEPOLY_IN[1]),
						 new FluidStack(Fluids.HYDROGEN, BioOilChainSpec.DEPOLY_IN[2]))
			.outputFluids(new FluidStack(bio, BioOilChainSpec.DEPOLY_OUT[0]),
						  new FluidStack(Fluids.WATER, BioOilChainSpec.DEPOLY_OUT[1])));
	}

	// =====================================================================================
	//  后期支线 · 自由资源深加工（设计方案见根目录《后期支线-设计方案.md》）

	/** 生胶、水、橡胶锭 */
	public static void addRubberBranchRecipes() {
		if(ModItems.raw_rubber == null) return;

		// 生胶、水
		if(!hasChemRecipe("makentmgreatagain.branch.rubber.coagulate")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.branch.rubber.coagulate")
				.setup(400, 3_000)
				.inputFluids(new FluidStack(Fluids.COLLOID, 2_000), new FluidStack(Fluids.SULFURIC_ACID, 200))
				.outputItems(new ItemStack(ModItems.raw_rubber, 2))
				.outputFluids(new FluidStack(Fluids.WATER, 1_000)));
		}

		// 橡胶锭
		if(!hasChemRecipe("makentmgreatagain.branch.rubber.vulcanize")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.branch.rubber.vulcanize")
				.setup(200, 1_500)
				.inputItems(new ComparableStack(ModItems.raw_rubber, 2),
							new OreDictStack(S.dust(), 1))
				.inputFluids(new FluidStack(Fluids.STEAM, 1_000), new FluidStack(Fluids.UNSATURATEDS, 150))
				.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_rubber, 3)));
		}

		MakeNTMGreatAgain.LOG.info("Added branch recipes: colloid -> raw rubber -> rubber");
	}

	/** 石灰石粉、石膏、水 */
	public static void addCalciumBranchRecipes() {
		// 石灰石粉
		if(!hasChemRecipe("makentmgreatagain.branch.calcium.carbonate")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.branch.calcium.carbonate")
				.setup(300, 2_500)
				.inputFluids(new FluidStack(Fluids.CALCIUM_SOLUTION, 1_000), new FluidStack(Fluids.CARBONDIOXIDE, 500))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_limestone, 3)));
		}

		// 石膏、水
		if(!hasChemRecipe("makentmgreatagain.branch.calcium.gypsum")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.branch.calcium.gypsum")
				.setup(300, 3_000)
				.inputFluids(new FluidStack(Fluids.CALCIUM_SOLUTION, 1_000), new FluidStack(Fluids.SULFURIC_ACID, 400))
				.outputItems(new ItemStack(ModItems.gypsum, 2))
				.outputFluids(new FluidStack(Fluids.WATER, 500)));
		}

		MakeNTMGreatAgain.LOG.info("Added branch recipes: calcium solution -> limestone / gypsum");
	}

	/**
	 * 石灰石下游搅拌机路线（全局）：
	 * 1. 盐酸酸解制氯化钙溶液：1 石灰石粉 + 500 盐酸 + 500 水 -> 500 氯化钙溶液
	 * 2. 湿法制钙溶液：2 石灰石粉 + 1000 水 -> 500 钙溶液
	 */
	public static void addLimestoneMixerRecipes() {
		if(com.hbm.items.ModItems.powder_limestone == null) return;

		FluidType hcl = HBMCompat.hcl();
		if(hcl != null && hcl != Fluids.NONE) {
			AddonMixerRecipe cacl2 = new AddonMixerRecipe(500, 60);
			cacl2.input1 = new FluidStack(hcl, 500);
			cacl2.input2 = new FluidStack(Fluids.WATER, 500);
			cacl2.solidInput = new ComparableStack(com.hbm.items.ModItems.powder_limestone, 1);
			appendMixerRecipe(Fluids.CALCIUM_CHLORIDE, cacl2);
		}

		AddonMixerRecipe caSol = new AddonMixerRecipe(500, 80);
		caSol.input1 = new FluidStack(Fluids.WATER, 1_000);
		caSol.solidInput = new ComparableStack(com.hbm.items.ModItems.powder_limestone, 2);
		appendMixerRecipe(Fluids.CALCIUM_SOLUTION, caSol);
	}

	/**
	 * 石灰石下游化工厂 & 大型催化化工厂高温路线（全局）：
	 * 1. 硫酸酸解：2 石灰石粉 + 500 硫酸 -> 2 石膏 + 1000 二氧化碳（普通化工厂 & 大化工）
	 * 2. 电石乙炔法：2 石灰石粉 + 2 焦炭 + 1000 水 -> 500 不饱和烃 + 500 钙溶液 + 500 二氧化碳（仅大型催化化工厂，150 kTU）
	 */
	public static void addLimestoneChemicalRecipes() {
		if(com.hbm.items.ModItems.powder_limestone == null) return;

		if(ModItems.gypsum != null && !hasChemRecipe("makentmgreatagain.limestone.gypsum")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.limestone.gypsum")
				.setupNamed(200, 1_500L)
				.setIcon(ModItems.gypsum)
				.inputItems(new ComparableStack(com.hbm.items.ModItems.powder_limestone, 2))
				.inputFluids(new FluidStack(Fluids.SULFURIC_ACID, 500))
				.outputItems(new ItemStack(ModItems.gypsum, 2))
				.outputFluids(new FluidStack(Fluids.CARBONDIOXIDE, 1_000)));
		}

		String acetyleneId = "makentmgreatagain.limestone.acetylene";
		if(!LargeChemicalFactoryRecipes.hasExclusive(acetyleneId)) {
			HeatChemicalRecipe acetylene = new HeatChemicalRecipe(acetyleneId, 150_000);
			acetylene.setupNamed(240, 15_000L)
				.inputItems(
					new ComparableStack(com.hbm.items.ModItems.powder_limestone, 2),
					new OreDictStack(ANY_COKE.gem(), 2))
				.inputFluids(new FluidStack(Fluids.WATER, 1_000))
				.outputFluids(
					new FluidStack(Fluids.UNSATURATEDS, 500),
					new FluidStack(Fluids.CALCIUM_SOLUTION, 500),
					new FluidStack(Fluids.CARBONDIOXIDE, 500));
			LargeChemicalFactoryRecipes.registerExclusive(acetylene);
			LargeChemicalFactoryRecipes.invalidate();
		}
	}

	/** 末影珍珠 & 末地石 */
	public static void addEnderBranchRecipe() {
		CrystallizerRecipes.CrystallizerRecipe recipe =
			new CrystallizerRecipes.CrystallizerRecipe(new ItemStack(Items.ender_pearl, 1), 600);

		CrystallizerRecipes.registerRecipe(new ComparableStack(Blocks.end_stone), recipe,
			new FluidStack(Fluids.ENDERJUICE, 6_000));

		CrystallizerRecipes.CrystallizerRecipe endStoneRecipe =
			new CrystallizerRecipes.CrystallizerRecipe(new ItemStack(Blocks.end_stone, 1), 200);

		CrystallizerRecipes.registerRecipe(new ComparableStack(Blocks.cobblestone), endStoneRecipe,
			new FluidStack(Fluids.ENDERJUICE, 500));

		MakeNTMGreatAgain.LOG.info("Added branch recipe: ender juice + end stone -> ender pearl; ender juice + cobblestone -> end stone");
	}

	/** 高纯炭黑、水、富勒烯溶液、石墨电极、碳粉盒、橡胶锭、石墨锭 */
	public static void addPolarBranchRecipes() {
		if(ModItems.carbon_black_pure == null) return;

		// 高纯炭黑、水
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.carbon.black")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.carbon.black", 150_000)
				.setup(400, 4_000)
				.inputFluids(new FluidStack(Fluids.GAS, 2_000), new FluidStack(Fluids.OXYGEN, 1_000),
							new FluidStack(Fluids.CRYOGEL, 100))
				.outputItems(new ItemStack(ModItems.carbon_black_pure, 4))
				.outputFluids(new FluidStack(Fluids.WATER, 1_000)));
		}

		// 富勒烯溶液
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.carbon.fullerene")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.carbon.fullerene", 300_000)
				.setup(400, 1_000)
				.inputItems(new ComparableStack(ModItems.carbon_black_pure, 1))
				.inputFluids(new FluidStack(Fluids.RADIOSOLVENT, 500), new FluidStack(Fluids.CRYOGEL, 250))
				.outputFluids(new FluidStack(Fluids.FULLERENE, 750)));
		}

		// 石墨电极
		if(!hasChemRecipe("makentmgreatagain.carbon.electrode")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.carbon.electrode")
				.setup(600, 200)
				.inputItems(new ComparableStack(ModItems.carbon_black_pure, 2))
				.inputFluids(new FluidStack(Fluids.HEATINGOIL, 1_000))
				.outputItems(new ItemStack(com.hbm.items.ModItems.arc_electrode, 1)));
		}

		// 碳粉盒
		if(!hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.carbon.part")) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.carbon.part")
				.setup(40, 100)
				.inputItems(new ComparableStack(ModItems.carbon_black_pure, 1))
				.outputItems(new ItemStack(com.hbm.items.ModItems.part_carbon, 24)));
		}

		// 橡胶锭
		if(!hasChemRecipe("makentmgreatagain.carbon.rubber")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.carbon.rubber")
				.setup(60, 150)
				.inputItems(new ComparableStack(ModItems.raw_rubber, 2),
							new OreDictStack(S.dust(), 1),
							new ComparableStack(ModItems.carbon_black_pure, 1))
				.inputFluids(new FluidStack(Fluids.STEAM, 600), new FluidStack(Fluids.UNSATURATEDS, 300))
				.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_rubber, 6)));
		}

		// 石墨锭
		PressRecipes.makeRecipe(com.hbm.items.machine.ItemStamp.StampType.FLAT,
				new ComparableStack(ModItems.carbon_black_pure, 1),
				new ItemStack(com.hbm.items.ModItems.ingot_graphite, 2));

		MakeNTMGreatAgain.LOG.info("Added polar branch recipes: gas hydrate -> carbon black -> fullerene / electrode / part / rubber");
	}

	/** 合成气、氢气、二氧化碳、石墨粉、铁锭、不饱和烃 */
	public static void addCokerGasDownstreamRecipes() {

		// 合成气
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.cokergas.reform")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.cokergas.reform", 250_000)
				.setup(200, 1_200)
				.inputFluids(new FluidStack(Fluids.GAS_COKER, 2_000), new FluidStack(Fluids.STEAM, 1_000))
				.outputFluids(new FluidStack(Fluids.SYNGAS, 1_600)));
		}

		// 氢气、二氧化碳
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.cokergas.h2")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.cokergas.h2", 150_000)
				.setup(150, 800)
				.inputFluids(new FluidStack(Fluids.GAS_COKER, 1_000), new FluidStack(Fluids.STEAM, 500))
				.outputFluids(new FluidStack(Fluids.HYDROGEN, 800), new FluidStack(Fluids.CARBONDIOXIDE, 500)));
		}

		// 石墨粉
		boolean hasCarbonBlack = false;
		for(PyroOvenRecipes.PyroOvenRecipe recipe : PyroOvenRecipes.recipes) {
			if(recipe.outputItem != null && recipe.outputItem.getItem() == ModItems.powder_graphite) {
				hasCarbonBlack = true;
				break;
			}
		}
		if(!hasCarbonBlack) {
			PyroOvenRecipes.PyroOvenRecipe recipe = new PyroOvenRecipes.PyroOvenRecipe(100);
			com.makentmgreatagain.compat.HBMVersionCompat.pyroIn(recipe, new FluidStack(Fluids.GAS_COKER, 5_000));
			recipe.out(new FluidStack(Fluids.HYDROGEN, 2_000))
				.out(new ItemStack(ModItems.powder_graphite, 2));
			PyroOvenRecipes.recipes.add(recipe);
		}

		// 铁锭
		boolean hasDri = false;
		for(RotaryFurnaceRecipes.RotaryFurnaceRecipe recipe : RotaryFurnaceRecipes.recipes) {
			if(recipe.fluid != null && recipe.fluid.type == Fluids.GAS_COKER
					&& recipe.output != null && recipe.output.material == MAT_IRON) {
				hasDri = true;
				break;
			}
		}
		if(!hasDri) {
			RotaryFurnaceRecipes.recipes.add(new RotaryFurnaceRecipes.RotaryFurnaceRecipe(
					new Mats.MaterialStack(MAT_IRON, INGOT.q(3)), 200, 200,
					new FluidStack(Fluids.GAS_COKER, 300),
					new OreDictStack(IRON.fragment(), 9)));
		}

		// 不饱和烃
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.cokergas.olefin")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.cokergas.olefin", 250_000)
				.setup(200, 1_500)
				.inputFluids(new FluidStack(Fluids.GAS_COKER, 3_000))
				.outputFluids(new FluidStack(Fluids.UNSATURATEDS, 300)));
		}

		MakeNTMGreatAgain.LOG.info("Added coker gas downstream: reform / shift-H2 / carbon black / DRI / olefin");
	}

	private static final String ROTARY_STEEL_CARBON = "makentmgreatagainRotarySteelCarbon";
	private static final java.util.Set<String> rotarySteelCarbonKeys = new java.util.HashSet<String>();

	/** 把煤炭、木炭与各类焦炭统一登记进私有矿辞，供回转炉批量炼钢配方匹配。 */
	private static void registerRotarySteelCarbonStacks() {
		String[] tags = new String[] {
				"gemCoal", "gemCharcoal", "coal", "charcoal",
				"fuelCoke", "coke", "coalCoke", ANY_COKE.gem()
		};
		for(String tag : tags) {
			for(ItemStack stack : OreDictionary.getOres(tag)) {
				registerRotarySteelCarbonStack(stack);
			}
		}
		registerRotarySteelCarbonStack(new ItemStack(Items.coal, 1, 0));
		registerRotarySteelCarbonStack(new ItemStack(Items.coal, 1, 1));
	}

	private static void registerRotarySteelCarbonStack(ItemStack stack) {
		if(stack == null) return;
		String key = stack.getItem().getUnlocalizedName() + "@" + stack.getItemDamage();
		if(rotarySteelCarbonKeys.add(key)) {
			ItemStack entry = stack.copy();
			entry.stackSize = 1;
			OreDictionary.registerOre(ROTARY_STEEL_CARBON, entry);
		}
	}

	/** 回转炉批量转炉炼钢：8 铁锭 + 2 任意碳 + 1 助熔剂 + 液氧 1000 mB → 8 钢锭，180t / 40 steam。 */
	public static void addRotarySteelRecipe() {
		// init 与 postInit 各补登记一次，确保后加载模组的煤炭/焦炭矿辞也能被匹配（私有集合判重）。
		registerRotarySteelCarbonStacks();

		for(RotaryFurnaceRecipes.RotaryFurnaceRecipe recipe : RotaryFurnaceRecipes.recipes) {
			if(recipe.fluid == null || recipe.fluid.type != Fluids.OXYGEN) continue;
			if(recipe.output == null || recipe.output.material != Mats.MAT_STEEL) continue;
			if(recipe.output.amount != INGOT.q(8) || recipe.duration != 180 || recipe.steam != 40) continue;
			if(recipe.ingredients == null || recipe.ingredients.length != 3) continue;

			boolean hasIron = false;
			boolean hasCarbon = false;
			boolean hasFlux = false;
			for(AStack ingredient : recipe.ingredients) {
				if(ingredient instanceof OreDictStack) {
					OreDictStack ore = (OreDictStack) ingredient;
					if(ore.name.equals(IRON.ingot()) && ore.stacksize == 8) hasIron = true;
					if(ore.name.equals(ROTARY_STEEL_CARBON) && ore.stacksize == 2) hasCarbon = true;
				} else if(ingredient instanceof ComparableStack) {
					ComparableStack comp = (ComparableStack) ingredient;
					if(comp.item == com.hbm.items.ModItems.powder_flux && comp.stacksize == 1) hasFlux = true;
				}
			}
			if(hasIron && hasCarbon && hasFlux) return;
		}

		RotaryFurnaceRecipes.recipes.add(new RotaryFurnaceRecipes.RotaryFurnaceRecipe(
				new MaterialStack(Mats.MAT_STEEL, INGOT.q(8)), 180, 40,
				new FluidStack(Fluids.OXYGEN, 1_000),
				new OreDictStack(IRON.ingot(), 8),
				new OreDictStack(ROTARY_STEEL_CARBON, 2),
				new ComparableStack(com.hbm.items.ModItems.powder_flux, 1)));

		MakeNTMGreatAgain.LOG.info("Added rotary furnace bulk steel recipe: 8 iron ingot + 2 carbon + 1 flux + 1000 mB oxygen -> 8 steel ingot");
	}

	/**
	 * 回转炉扩展配方：
	 * 中后期合金直浇，严格对齐坩埚/高炉守恒配比，省去坩埚熔炼与电力消耗。
	 */
	public static void addRotaryExpansionRecipes() {
		int added = 0;

		// 中后期合金直浇（紫铜 / 高速钢 / 铀铁 / 锝钢 / 镉钢 / 铋青铜 / 砷青铜使用液氧；磁化钨用氢气；CMB 用重整气）
		added += addRotaryIfMissing(new MaterialStack(Mats.MAT_MINGRADE, INGOT.q(8)), 140, 60,
				new FluidStack(Fluids.OXYGEN, 200),
				new OreDictStack(CU.ingot(), 4), new OreDictStack(REDSTONE.dust(), 4), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		added += addRotaryIfMissing(new MaterialStack(Mats.MAT_BBRONZE, INGOT.q(9)), 180, 80,
				new FluidStack(Fluids.OXYGEN, 150),
				new OreDictStack(CU.ingot(), 8), new OreDictStack(com.hbm.inventory.OreDictManager.BI.ingot(), 1), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		added += addRotaryIfMissing(new MaterialStack(Mats.MAT_ABRONZE, INGOT.q(9)), 180, 80,
				new FluidStack(Fluids.OXYGEN, 150),
				new OreDictStack(CU.ingot(), 8), new OreDictStack(com.hbm.inventory.OreDictManager.AS.ingot(), 1), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		added += addRotaryIfMissing(new MaterialStack(Mats.MAT_DURA, INGOT.q(9)), 240, 160,
				new FluidStack(Fluids.OXYGEN, 250),
				new OreDictStack(STEEL.ingot(), 5), new OreDictStack(W.ingot(), 3), new OreDictStack(CO.ingot(), 1));
		added += addRotaryIfMissing(new MaterialStack(Mats.MAT_FERRO, INGOT.q(3)), 220, 180,
				new FluidStack(Fluids.OXYGEN, 200),
				new OreDictStack(STEEL.ingot(), 2), new OreDictStack(com.hbm.inventory.OreDictManager.U238.ingot(), 1), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		added += addRotaryIfMissing(new MaterialStack(Mats.MAT_TCALLOY, INGOT.q(9)), 240, 200,
				new FluidStack(Fluids.OXYGEN, 200),
				new OreDictStack(STEEL.ingot(), 8), new OreDictStack(com.hbm.inventory.OreDictManager.TC99.ingot(), 1));
		added += addRotaryIfMissing(new MaterialStack(Mats.MAT_CDALLOY, INGOT.q(9)), 220, 160,
				new FluidStack(Fluids.OXYGEN, 200),
				new OreDictStack(STEEL.ingot(), 8), new OreDictStack(com.hbm.inventory.OreDictManager.CD.ingot(), 1));
		added += addRotaryIfMissing(new MaterialStack(Mats.MAT_MAGTUNG, INGOT.q(9)), 300, 300,
				new FluidStack(Fluids.HYDROGEN, 500),
				new OreDictStack(W.ingot(), 9), new OreDictStack(SA326.ingot(), 1), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		added += addRotaryIfMissing(new MaterialStack(Mats.MAT_CMB, INGOT.q(9)), 320, 360,
				new FluidStack(Fluids.REFORMGAS, 400),
				new OreDictStack(MAGTUNG.ingot(), 6), new OreDictStack(com.hbm.inventory.OreDictManager.MUD.ingot(), 3), new OreDictStack(com.hbm.inventory.OreDictManager.BORAX.dust(), 1));

		if(added > 0) {
			MakeNTMGreatAgain.LOG.info("Added " + added + " rotary furnace alloy casting recipes");
		}

		// ---- 3. 原矿直炼提产（3x~4x，直出熔融金属，铁矿出铁）----
		int oreAdded = 0;
		oreAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_IRON, INGOT.q(4)), 200, 80,
				new FluidStack(Fluids.OXYGEN, 200),
				new OreDictStack(IRON.ore()), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		oreAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_COPPER, INGOT.q(4)), 180, 60,
				new FluidStack(Fluids.OXYGEN, 200),
				new OreDictStack(CU.ore()), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		oreAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_GOLD, INGOT.q(4)), 200, 80,
				new FluidStack(Fluids.OXYGEN, 200),
				new OreDictStack(GOLD.ore()), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		oreAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_LEAD, INGOT.q(4)), 180, 60,
				new FluidStack(Fluids.OXYGEN, 200),
				new OreDictStack(com.hbm.inventory.OreDictManager.PB.ore()), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		oreAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_ALUMINIUM, INGOT.q(4)), 200, 80,
				new FluidStack(Fluids.OXYGEN, 200),
				new OreDictStack(AL.ore()), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		oreAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_TITANIUM, INGOT.q(3)), 240, 120,
				new FluidStack(Fluids.OXYGEN, 250),
				new OreDictStack(com.hbm.inventory.OreDictManager.TI.ore()), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		oreAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_TUNGSTEN, INGOT.q(3)), 260, 140,
				new FluidStack(Fluids.OXYGEN, 250),
				new OreDictStack(W.ore()), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		oreAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_COBALT, INGOT.q(3)), 240, 120,
				new FluidStack(Fluids.OXYGEN, 250),
				new OreDictStack(CO.ore()), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		oreAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_URANIUM, INGOT.q(3)), 240, 120,
				new FluidStack(Fluids.OXYGEN, 250),
				new OreDictStack(com.hbm.inventory.OreDictManager.U.ore()), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		for(String thOre : TH232.all(com.hbm.inventory.material.MaterialShapes.ONLY_ORE)) {
			oreAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_THORIUM, INGOT.q(3)), 240, 120,
					new FluidStack(Fluids.OXYGEN, 250),
					new OreDictStack(thOre), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		}
		oreAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_BERYLLIUM, INGOT.q(3)), 220, 100,
				new FluidStack(Fluids.OXYGEN, 250),
				new OreDictStack(com.hbm.inventory.OreDictManager.BE.ore()), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));

		// 航天版锌矿动态兼容（原版 HBM 无 MAT_ZINC 时自动跳过）
		com.hbm.inventory.material.NTMMaterial matZinc = HBMCompat.hbmMat("MAT_ZINC");
		if(matZinc != null && !OreDictionary.getOres("oreZinc").isEmpty()) {
			oreAdded += addRotaryIfMissing(new MaterialStack(matZinc, INGOT.q(4)), 180, 60,
					new FluidStack(Fluids.OXYGEN, 200),
					new OreDictStack("oreZinc"), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		}

		// ---- 4. 金属晶体热精炼（5x，铝晶 3x，无伴生副产换取免电直浇；不含 Sa326 晶）----
		int crysAdded = 0;
		crysAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_IRON, INGOT.q(5)), 160, 100,
				new FluidStack(Fluids.OXYGEN, 250),
				new ComparableStack(com.hbm.items.ModItems.crystal_iron), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		crysAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_GOLD, INGOT.q(5)), 160, 100,
				new FluidStack(Fluids.OXYGEN, 250),
				new ComparableStack(com.hbm.items.ModItems.crystal_gold), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		crysAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_COPPER, INGOT.q(5)), 160, 100,
				new FluidStack(Fluids.OXYGEN, 250),
				new ComparableStack(com.hbm.items.ModItems.crystal_copper), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		crysAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_LEAD, INGOT.q(5)), 160, 100,
				new FluidStack(Fluids.OXYGEN, 250),
				new ComparableStack(com.hbm.items.ModItems.crystal_lead), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		crysAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_ALUMINIUM, INGOT.q(3)), 160, 100,
				new FluidStack(Fluids.OXYGEN, 250),
				new ComparableStack(com.hbm.items.ModItems.crystal_aluminium), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		crysAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_TITANIUM, INGOT.q(5)), 200, 140,
				new FluidStack(Fluids.OXYGEN, 300),
				new ComparableStack(com.hbm.items.ModItems.crystal_titanium), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		crysAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_TUNGSTEN, INGOT.q(5)), 220, 160,
				new FluidStack(Fluids.OXYGEN, 300),
				new ComparableStack(com.hbm.items.ModItems.crystal_tungsten), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		crysAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_COBALT, INGOT.q(5)), 200, 140,
				new FluidStack(Fluids.OXYGEN, 300),
				new ComparableStack(com.hbm.items.ModItems.crystal_cobalt), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		crysAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_URANIUM, INGOT.q(5)), 220, 160,
				new FluidStack(Fluids.OXYGEN, 300),
				new ComparableStack(com.hbm.items.ModItems.crystal_uranium), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		crysAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_THORIUM, INGOT.q(5)), 220, 160,
				new FluidStack(Fluids.OXYGEN, 300),
				new ComparableStack(com.hbm.items.ModItems.crystal_thorium), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		crysAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_BERYLLIUM, INGOT.q(5)), 180, 120,
				new FluidStack(Fluids.OXYGEN, 250),
				new ComparableStack(com.hbm.items.ModItems.crystal_beryllium), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
		crysAdded += addRotaryIfMissing(new MaterialStack(Mats.MAT_LITHIUM, INGOT.q(5)), 180, 120,
				new FluidStack(Fluids.OXYGEN, 250),
				new ComparableStack(com.hbm.items.ModItems.crystal_lithium), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));

		if(matZinc != null) {
			ItemStack zincCrystal = HBMCompat.hbmItem("crystal_zinc");
			if(zincCrystal != null) {
				crysAdded += addRotaryIfMissing(new MaterialStack(matZinc, INGOT.q(5)), 160, 100,
						new FluidStack(Fluids.OXYGEN, 250),
						new ComparableStack(zincCrystal), new ComparableStack(com.hbm.items.ModItems.powder_flux, 1));
			}
		}

		if(oreAdded > 0 || crysAdded > 0) {
			MakeNTMGreatAgain.LOG.info("Added rotary furnace ore processing recipes: ores=" + oreAdded + ", crystals=" + crysAdded);
		}
	}

	private static int addRotaryIfMissing(MaterialStack output, int duration, int steam, FluidStack fluid, AStack... ingredients) {
		for(RotaryFurnaceRecipes.RotaryFurnaceRecipe existing : RotaryFurnaceRecipes.recipes) {
			if(existing.output == null || existing.output.material != output.material || existing.output.amount != output.amount) continue;
			FluidType f1 = existing.fluid != null ? existing.fluid.type : null;
			FluidType f2 = fluid != null ? fluid.type : null;
			if(f1 != f2) continue;
			if(existing.ingredients == null || existing.ingredients.length != ingredients.length) continue;
			boolean allMatch = true;
			for(int i = 0; i < ingredients.length; i++) {
				if(!sameRotaryAStack(existing.ingredients[i], ingredients[i])) {
					allMatch = false;
					break;
				}
			}
			if(allMatch) return 0;
		}
		RotaryFurnaceRecipes.recipes.add(new RotaryFurnaceRecipes.RotaryFurnaceRecipe(output, duration, steam, fluid, ingredients));
		return 1;
	}

	private static boolean sameRotaryAStack(AStack a, AStack b) {
		if(a == b) return true;
		if(a == null || b == null || a.stacksize != b.stacksize) return false;
		if(a instanceof OreDictStack && b instanceof OreDictStack) {
			return ((OreDictStack) a).name.equals(((OreDictStack) b).name);
		}
		if(a instanceof ComparableStack && b instanceof ComparableStack) {
			ComparableStack ca = (ComparableStack) a;
			ComparableStack cb = (ComparableStack) b;
			return ca.item == cb.item && ca.meta == cb.meta;
		}
		return false;
	}

	// =====================================================================================
	//  深海精矿与浆体处理产线（设计 3 · 分馏塔深档）
	// =====================================================================================

	/** 尾氯化气、灰尘、铁粉、盐酸、重砂精矿、四氯化钛、纯钽铁矿粉、铌粉、粗铂液、金粉、氯铂酸钾、稀土母液、钍精矿、混合稀土氢氧化物、盐水、小撮钕粉、小撮镧粉、铒粉、钴料液、铜废料、氢氧化钴、二氧化硫、二氧化碳 */
	public static void addDeepSeaChemicalRecipes() {
		FluidType tailings = addonFluid(ModFluids.TAILINGS_SLURRY);
		FluidType heavy = addonFluid(ModFluids.HEAVY_SAND_SLURRY);
		FluidType chloride = addonFluid(ModFluids.TAILINGS_CHLORIDE);
		FluidType fraction = addonFluid(ModFluids.TAILINGS_HEAVY_FRACTION);
		FluidType crudePt = addonFluid(ModFluids.CRUDE_PLATINUM);
		FluidType coLiquor = addonFluid(ModFluids.COBALT_LIQUOR);
		FluidType so2 = addonFluid(ModFluids.SULFUR_DIOXIDE);
		FluidType brine = addonFluid(ModFluids.SALT_WATER);
		FluidType hcl = HBMCompat.hcl();
		// 四氯化钛：新版 HBM 原生有，旧版由 HBMCompat.ensureTitaniumTetrachloride 补注册；
		// 一律经兼容层取用，未就绪时跳过含它的配方（与盐酸同一套兜底思路）
		FluidType ticl4 = com.makentmgreatagain.compat.HBMVersionCompat.titaniumTetrachloride();

		// 尾氯化气、灰尘
		if(tailings != Fluids.NONE && chloride != Fluids.NONE && !hasChemRecipe("makentmgreatagain.deepsea.a2")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.deepsea.a2")
				.setNamed()
				.setIcon(com.hbm.items.machine.ItemFluidIcon.make(chloride, 1_200))
				.setup(300, 5_000)
				.inputItems(new ComparableStack(com.hbm.items.ModItems.powder_coal, 1))
				.inputFluids(new FluidStack(tailings, 1_500), new FluidStack(Fluids.CHLORINE, 500))
				.outputItems(new ItemStack(com.hbm.items.ModItems.dust, 2))
				.outputFluids(new FluidStack(chloride, 1_200)));
		}

		// 四氯化钛、尾氯重馏分
		if(chloride != Fluids.NONE && fraction != Fluids.NONE && ticl4 != Fluids.NONE && !LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.deepsea.a3b")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.deepsea.a3b", 250_000)
				.setup(300, 5_000)
				.inputFluids(new FluidStack(chloride, 1_000), new FluidStack(Fluids.RADIOSOLVENT, 600))
				.outputFluids(new FluidStack(ticl4, 800), new FluidStack(fraction, 200)));
		}

		// 铁粉、盐酸
		if(fraction != Fluids.NONE && hcl != Fluids.NONE && !hasChemRecipe("makentmgreatagain.deepsea.a5")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.deepsea.a5")
				.setup(300, 5_000)
				.inputFluids(new FluidStack(fraction, 1_200), new FluidStack(Fluids.HYDROGEN, 750))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_iron, 1))
				.outputFluids(new FluidStack(hcl, 1_500)));
		}

		// 铁粉、盐酸、二氧化硫
		if(fraction != Fluids.NONE && hcl != Fluids.NONE && so2 != Fluids.NONE && !hasChemRecipe("makentmgreatagain.deepsea.a5b")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.deepsea.a5b")
				.setup(300, 5_000)
				.inputFluids(new FluidStack(fraction, 800), new FluidStack(Fluids.SOLVENT, 800))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_iron, 2))
				.outputFluids(new FluidStack(hcl, 900), new FluidStack(so2, 150)));
		}

		// 重砂精矿、四氯化钛、灰尘
		if(heavy != Fluids.NONE && ticl4 != Fluids.NONE && !hasChemRecipe("makentmgreatagain.deepsea.b1")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.deepsea.b1")
				.setup(300, 5_000)
				.inputItems(new ComparableStack(com.hbm.items.ModItems.powder_coal, 1))
				.inputFluids(new FluidStack(heavy, 1_000), new FluidStack(Fluids.CHLORINE, 400))
				.outputItems(new ItemStack(ModItems.heavy_sand_concentrate, 1), new ItemStack(com.hbm.items.ModItems.dust, 1))
				.outputFluids(new FluidStack(ticl4, 500)));
		}

		// 重砂精矿、氢气、灰尘
		if(heavy != Fluids.NONE && !hasChemRecipe("makentmgreatagain.deepsea.b1b")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.deepsea.b1b")
				.setup(300, 5_000)
				.inputItems(new ComparableStack(com.hbm.items.ModItems.powder_coal, 1))
				.inputFluids(new FluidStack(heavy, 1_000), new FluidStack(Fluids.SOLVENT, 800))
				.outputItems(new ItemStack(ModItems.heavy_sand_concentrate, 2), new ItemStack(com.hbm.items.ModItems.dust, 1))
				.outputFluids(new FluidStack(Fluids.HYDROGEN, 150)));
		}

		// 纯钽铁矿粉、铌粉、灰尘、水
		if(!hasChemRecipe("makentmgreatagain.deepsea.c4")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.deepsea.c4")
				.setup(60, 500)
				.inputItems(new ComparableStack(ModItems.heavy_sand_mix, 2), new ComparableStack(com.hbm.items.ModItems.powder_coal, 1))
				.inputFluids(new FluidStack(Fluids.PEROXIDE, 250), new FluidStack(Fluids.HYDROGEN, 500))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_coltan, 1),
							 new ItemStack(com.hbm.items.ModItems.powder_niobium, 1),
							 new ItemStack(com.hbm.items.ModItems.dust, 1))
				.outputFluids(new FluidStack(Fluids.WATER, 500)));
		}

		// 纯钽铁矿粉、铌粉、二氧化硫
		if(so2 != Fluids.NONE && !hasChemRecipe("makentmgreatagain.deepsea.c4b")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.deepsea.c4b")
				.setup(300, 500)
				.inputItems(new ComparableStack(ModItems.heavy_sand_mix, 2))
				.inputFluids(new FluidStack(Fluids.RADIOSOLVENT, 800), new FluidStack(Fluids.SULFURIC_ACID, 300))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_coltan, 2),
							 new ItemStack(com.hbm.items.ModItems.powder_niobium, 2))
				.outputFluids(new FluidStack(so2, 200)));
		}

		// 粗铂液、金粉
		if(crudePt != Fluids.NONE && hcl != Fluids.NONE && !hasChemRecipe("makentmgreatagain.deepsea.c6")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.deepsea.c6")
				.setup(240, 3_000)
				.inputItems(new ComparableStack(ModItems.pgm_concentrate, 1))
				.inputFluids(new FluidStack(hcl, 400), new FluidStack(Fluids.NITRIC_ACID, 400))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_gold, 1))
				.outputFluids(new FluidStack(crudePt, 500)));
		}

		// 粗铂液、金粉、二氧化碳
		if(crudePt != Fluids.NONE && hcl != Fluids.NONE && !hasChemRecipe("makentmgreatagain.deepsea.c6c")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.deepsea.c6c")
				.setup(240, 3_000)
				.inputItems(new ComparableStack(ModItems.pgm_concentrate, 1))
				.inputFluids(new FluidStack(Fluids.SOLVENT, 800), new FluidStack(hcl, 400))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_gold, 2))
				.outputFluids(new FluidStack(crudePt, 700), new FluidStack(Fluids.CARBONDIOXIDE, 150)));
		}

		// 氯铂酸钾、盐酸
		if(crudePt != Fluids.NONE && hcl != Fluids.NONE && !hasChemRecipe("makentmgreatagain.deepsea.c7")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.deepsea.c7")
				.setup(240, 3_000)
				.inputFluids(new FluidStack(crudePt, 500), new FluidStack(Fluids.POTASSIUM_CHLORIDE, 300))
				.outputItems(new ItemStack(ModItems.potassium_chloroplatinate, 1))
				.outputFluids(new FluidStack(hcl, 350)));
		}

		// D5/D7/D8/D9、C6b 已移到 PUREX（钚铀还原提取设备），见 addDeepSeaPUREXRecipes()

		// 钴料液、灰尘
		if(coLiquor != Fluids.NONE && !hasChemRecipe("makentmgreatagain.deepsea.e3")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.deepsea.e3")
				.setNamed()
				.setIcon(com.hbm.items.machine.ItemFluidIcon.make(coLiquor, 800))
				.setup(300, 5_000)
				.inputItems(new ComparableStack(ModItems.polymetallic_mix, 2))
				.inputFluids(new FluidStack(Fluids.SULFURIC_ACID, 600))
				.outputItems(new ItemStack(com.hbm.items.ModItems.dust, 2))
				.outputFluids(new FluidStack(coLiquor, 800)));
		}

		// 钴料液、铜废料、氢气
		if(coLiquor != Fluids.NONE && !hasChemRecipe("makentmgreatagain.deepsea.e3b")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.deepsea.e3b")
				.setNamed()
				.setIcon(com.hbm.items.machine.ItemFluidIcon.make(coLiquor, 1_200))
				.setup(300, 5_000)
				.inputItems(new ComparableStack(ModItems.cobalt_polymetallic_concentrate, 1))
				.inputFluids(new FluidStack(Fluids.SOLVENT, 800), new FluidStack(Fluids.SULFURIC_ACID, 600))
				.outputItems(new ItemStack(com.hbm.items.ModItems.scraps, 1, Mats.MAT_COPPER.id))
				.outputFluids(new FluidStack(coLiquor, 1_200), new FluidStack(Fluids.HYDROGEN, 150)));
		}

		// 氢氧化钴、盐水
		if(coLiquor != Fluids.NONE && brine != Fluids.NONE && !hasChemRecipe("makentmgreatagain.deepsea.e4")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.deepsea.e4")
				.setup(300, 5_000)
				.inputFluids(new FluidStack(coLiquor, 800), new FluidStack(Fluids.LYE, 400))
				.outputItems(new ItemStack(ModItems.cobalt_hydroxide, 1))
				.outputFluids(new FluidStack(brine, 500)));
		}

		MakeNTMGreatAgain.LOG.info("Added deep-sea chemical plant recipes: A2/A5/B1/C4/C6/C7/D5/D7/D8/D9/E3/E4 + optional branches");
	}

	/** 水、氢气、重砂精矿、阳极泥 */
	public static void addDeepSeaFluidElectrolyserRecipes() {
		FluidType tailings = addonFluid(ModFluids.TAILINGS_SLURRY);
		FluidType heavy = addonFluid(ModFluids.HEAVY_SAND_SLURRY);

		// 水、氢气、阳极泥
		if(tailings != Fluids.NONE && ElectrolyserFluidRecipes.getRecipe(tailings) == null) {
			ElectrolyserFluidRecipes.recipes.put(tailings,
				new ElectrolyserFluidRecipes.ElectrolysisRecipe(3_000,
					new FluidStack(Fluids.WATER, 2_400),
					new FluidStack(Fluids.HYDROGEN, 100),
					450,
					new ItemStack(ModItems.anode_mud, 1)));
		}

		// 水、重砂精矿、阳极泥
		if(heavy != Fluids.NONE && ElectrolyserFluidRecipes.getRecipe(heavy) == null) {
			ElectrolyserFluidRecipes.recipes.put(heavy,
				new ElectrolyserFluidRecipes.ElectrolysisRecipe(1_000,
					new FluidStack(Fluids.WATER, 700),
					new FluidStack(Fluids.NONE, 0),
					300,
					new ItemStack(ModItems.heavy_sand_concentrate, 1),
					new ItemStack(ModItems.anode_mud, 1)));
		}

		MakeNTMGreatAgain.LOG.info("Added deep-sea fluid electrolyser recipes: tailings slurry / heavy sand slurry");
	}

	/** 碱熔砂、蒸汽、稀土熟料、铂粉、氯气 */
	public static void addDeepSeaPyroRecipes() {
		// 碱熔砂、蒸汽（in() 走兼容层：旧版 HBM 的 in() 返回 void，不能链式）
		if(!hasPyroRecipe(ModItems.heavy_sand_concentrate)) {
			PyroOvenRecipes.PyroOvenRecipe recipe = new PyroOvenRecipes.PyroOvenRecipe(200);
			com.makentmgreatagain.compat.HBMVersionCompat.pyroIn(recipe, new FluidStack(Fluids.LYE, 300));
			com.makentmgreatagain.compat.HBMVersionCompat.pyroIn(recipe, new ComparableStack(ModItems.heavy_sand_concentrate));
			recipe.out(new FluidStack(Fluids.STEAM, 200))
				.out(new ItemStack(ModItems.alkali_fused_sand, 1));
			PyroOvenRecipes.recipes.add(recipe);
		}

		// 稀土熟料、蒸汽
		if(!hasPyroRecipe(ModItems.rare_earth_concentrate)) {
			PyroOvenRecipes.PyroOvenRecipe recipe = new PyroOvenRecipes.PyroOvenRecipe(200);
			com.makentmgreatagain.compat.HBMVersionCompat.pyroIn(recipe, new FluidStack(Fluids.SULFURIC_ACID, 400));
			com.makentmgreatagain.compat.HBMVersionCompat.pyroIn(recipe, new ComparableStack(ModItems.rare_earth_concentrate));
			recipe.out(new FluidStack(Fluids.STEAM, 300))
				.out(new ItemStack(ModItems.rare_earth_calcine, 1));
			PyroOvenRecipes.recipes.add(recipe);
		}

		// 铂粉、氯气
		if(!hasPyroRecipe(ModItems.potassium_chloroplatinate)) {
			PyroOvenRecipes.PyroOvenRecipe recipe = new PyroOvenRecipes.PyroOvenRecipe(200);
			com.makentmgreatagain.compat.HBMVersionCompat.pyroIn(recipe, new FluidStack(Fluids.HYDROGEN, 300));
			com.makentmgreatagain.compat.HBMVersionCompat.pyroIn(recipe, new ComparableStack(ModItems.potassium_chloroplatinate));
			recipe.out(new FluidStack(Fluids.CHLORINE, 200))
				.out(new ItemStack(ModItems.powder_platinum, 1));
			PyroOvenRecipes.recipes.add(recipe);
		}

		MakeNTMGreatAgain.LOG.info("Added deep-sea pyro oven recipes: alkali fusion / sulfuric roast / platinum reduction");
	}

	/** 重砂混粉、稀土混粉、多金属混粉 */
	public static void addDeepSeaShredderRecipes() {
		// 重砂混粉
		ShredderRecipes.setRecipe(new ComparableStack(ModItems.alkali_fused_sand), new ItemStack(ModItems.heavy_sand_mix, 2));
		ShredderRecipes.setRecipe(new ComparableStack(ModItems.heavy_sand_concentrate), new ItemStack(ModItems.heavy_sand_mix, 1));

		// 稀土混粉
		ShredderRecipes.setRecipe(new ComparableStack(ModItems.rare_earth_calcine), new ItemStack(ModItems.rare_earth_mix, 2));
		ShredderRecipes.setRecipe(new ComparableStack(ModItems.rare_earth_concentrate), new ItemStack(ModItems.rare_earth_mix, 1));

		// 多金属混粉
		ShredderRecipes.setRecipe(new ComparableStack(ModItems.cobalt_polymetallic_concentrate), new ItemStack(ModItems.polymetallic_mix, 2));

		ShredderRecipes.neiShredderRecipes = null;

		MakeNTMGreatAgain.LOG.info("Added deep-sea shredder recipes: fused sand / calcine / cobalt concentrate");
	}

	/** 锆粉、铌粉、铂族精矿、铀粉、小撮钕粉、小撮镧粉、铒富集粉、灰尘、钴粉、铜粉 */
	public static void addDeepSeaCentrifugeRecipes() {
		// 锆粉、钽粉、铂族精矿、铀粉
		ComparableStack heavyKey = new ComparableStack(ModItems.heavy_sand_mix);
		if(!CentrifugeRecipes.recipes.containsKey(heavyKey)) {
			CentrifugeRecipes.recipes.put(heavyKey, new ItemStack[] {
				new ItemStack(com.hbm.items.ModItems.powder_zirconium, 1),
				new ItemStack(com.hbm.items.ModItems.powder_tantalium, 1),
				new ItemStack(ModItems.pgm_concentrate, 1),
				new ItemStack(com.hbm.items.ModItems.powder_uranium, 1) });
		}

		// 小撮钕粉、小撮镧粉、铒富集粉、灰尘
		ComparableStack reKey = new ComparableStack(ModItems.rare_earth_mix);
		if(!CentrifugeRecipes.recipes.containsKey(reKey)) {
			CentrifugeRecipes.recipes.put(reKey, new ItemStack[] {
				new ItemStack(com.hbm.items.ModItems.powder_neodymium_tiny, 2),
				new ItemStack(com.hbm.items.ModItems.powder_lanthanium_tiny, 1),
				new ItemStack(ModItems.erbium_enriched_powder, 1),
				new ItemStack(com.hbm.items.ModItems.dust, 1) });
		}

		// 钴粉、铜粉、灰尘
		ComparableStack polyKey = new ComparableStack(ModItems.polymetallic_mix, 2);
		if(!CentrifugeRecipes.recipes.containsKey(polyKey)) {
			CentrifugeRecipes.recipes.put(polyKey, new ItemStack[] {
				new ItemStack(com.hbm.items.ModItems.powder_cobalt, 2),
				new ItemStack(com.hbm.items.ModItems.powder_copper, 1),
				new ItemStack(com.hbm.items.ModItems.dust, 2) });
		}

		MakeNTMGreatAgain.LOG.info("Added deep-sea centrifuge recipes: heavy sand / rare earth / polymetallic mix");
	}

	/** 钍晶体、钴晶体 */
	public static void addDeepSeaCrystallizerRecipes() {
		// 钍晶体
		CompatRecipeRegistry.registerCrystallizer(new ComparableStack(ModItems.thorium_concentrate),
			new ItemStack(com.hbm.items.ModItems.crystal_thorium, 1), 300, 0F,
			new FluidStack(Fluids.SULFURIC_ACID, 500));

		// 钴晶体
		CompatRecipeRegistry.registerCrystallizer(new ComparableStack(ModItems.cobalt_hydroxide),
			new ItemStack(com.hbm.items.ModItems.crystal_cobalt, 1), 300, 0F,
			new FluidStack(Fluids.SULFURIC_ACID, 500));

		MakeNTMGreatAgain.LOG.info("Added deep-sea crystallizer recipes: thorium / cobalt crystal");
	}

	/** 钍精矿、混合稀土氢氧化物、盐水、小撮钕粉、小撮镧粉、铒富集粉、灰尘、铒粉、粗铂液、金粉、氢氧化钴 */
	public static void addDeepSeaPUREXRecipes() {
		FluidType tbpkero = addonFluid(ModFluids.TBP_KERO);
		FluidType coLiquor = addonFluid(ModFluids.COBALT_LIQUOR);
		FluidType crudePt = addonFluid(ModFluids.CRUDE_PLATINUM);
		FluidType brine = addonFluid(ModFluids.SALT_WATER);
		FluidType hcl = HBMCompat.hcl();
		if(tbpkero == Fluids.NONE) return;

		// 钍精矿、灰尘（稀土母液已删除，不再产出）
		if(!hasGenericRecipe(PUREXRecipes.INSTANCE, "makentmgreatagain.deepsea.d5")) {
			RecipeRegistrar.add(PUREXRecipes.INSTANCE, (PUREXRecipe) new PUREXRecipe("makentmgreatagain.deepsea.d5")
				.setup(300, 6_000)
				.inputItems(new ComparableStack(ModItems.rare_earth_mix, 4))
				.inputFluids(new FluidStack(Fluids.SULFURIC_ACID, 1_000))
				.outputItems(new ItemStack(ModItems.thorium_concentrate, 1),
							 new ItemStack(com.hbm.items.ModItems.dust, 2)));
		}

		// 钍精矿（TBP-煤油萃取，稀土母液已删除，不再产出）
		if(!hasGenericRecipe(PUREXRecipes.INSTANCE, "makentmgreatagain.deepsea.d5b")) {
			RecipeRegistrar.add(PUREXRecipes.INSTANCE, (PUREXRecipe) new PUREXRecipe("makentmgreatagain.deepsea.d5b")
				.setup(300, 3_000)
				.inputItems(new ComparableStack(ModItems.rare_earth_mix, 4))
				.inputFluids(new FluidStack(Fluids.SULFURIC_ACID, 1_000),
							 new FluidStack(tbpkero, 1_000))
				.outputItems(new ItemStack(ModItems.thorium_concentrate, 2)));
		}

		// 混合稀土氢氧化物、盐水（稀土改直接沉淀：稀土混粉+碱液，不再经母液；1:1 沉淀，不再对半折）
		if(brine != Fluids.NONE && !hasGenericRecipe(PUREXRecipes.INSTANCE, "makentmgreatagain.deepsea.d7")) {
			RecipeRegistrar.add(PUREXRecipes.INSTANCE, (PUREXRecipe) new PUREXRecipe("makentmgreatagain.deepsea.d7")
				.setup(200, 6_000)
				.inputItems(new ComparableStack(ModItems.rare_earth_mix, 4))
				.inputFluids(new FluidStack(Fluids.LYE, 500))
				.outputItems(new ItemStack(ModItems.mixed_re_hydroxide, 4))
				.outputFluids(new FluidStack(brine, 800)));
		}

		// 小撮钕粉、小撮镧粉、铒富集粉、灰尘（稀土分离：一次把氢氧化物拆成钕/镧/铒三路）
		if(hcl != Fluids.NONE && !hasGenericRecipe(PUREXRecipes.INSTANCE, "makentmgreatagain.deepsea.d8")) {
			RecipeRegistrar.add(PUREXRecipes.INSTANCE, (PUREXRecipe) new PUREXRecipe("makentmgreatagain.deepsea.d8")
				.setup(300, 6_000)
				.inputItems(new ComparableStack(ModItems.mixed_re_hydroxide, 2))
				.inputFluids(new FluidStack(hcl, 250))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_neodymium_tiny, 6),
							 new ItemStack(com.hbm.items.ModItems.powder_lanthanium_tiny, 4),
							 new ItemStack(ModItems.erbium_enriched_powder, 2),
							 new ItemStack(com.hbm.items.ModItems.dust, 1)));
		}

		// 铒粉、小撮钕粉、灰尘
		if(!hasGenericRecipe(PUREXRecipes.INSTANCE, "makentmgreatagain.deepsea.d9")) {
			RecipeRegistrar.add(PUREXRecipes.INSTANCE, (PUREXRecipe) new PUREXRecipe("makentmgreatagain.deepsea.d9")
				.setup(300, 6_000)
				.inputItems(new ComparableStack(ModItems.erbium_enriched_powder, 2))
				.inputFluids(new FluidStack(Fluids.RADIOSOLVENT, 2400))
				.outputItems(new ItemStack(ModItems.powder_erbium, 1),
							 new ItemStack(com.hbm.items.ModItems.powder_neodymium_tiny, 1),
							 new ItemStack(com.hbm.items.ModItems.dust, 1)));
		}

		// 粗铂液、金粉
		if(crudePt != Fluids.NONE && hcl != Fluids.NONE
				&& !hasGenericRecipe(PUREXRecipes.INSTANCE, "makentmgreatagain.deepsea.c6b")) {
			RecipeRegistrar.add(PUREXRecipes.INSTANCE, (PUREXRecipe) new PUREXRecipe("makentmgreatagain.deepsea.c6b")
				.setup(240, 3_000)
				.inputItems(new ComparableStack(ModItems.anode_mud, 4))
				.inputFluids(new FluidStack(hcl, 400), new FluidStack(Fluids.NITRIC_ACID, 400))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_gold, 1))
				.outputFluids(new FluidStack(crudePt, 500)));
		}

		// 氢氧化钴、盐水
		if(coLiquor != Fluids.NONE && brine != Fluids.NONE
				&& !hasGenericRecipe(PUREXRecipes.INSTANCE, "makentmgreatagain.deepsea.e4b")) {
			RecipeRegistrar.add(PUREXRecipes.INSTANCE, (PUREXRecipe) new PUREXRecipe("makentmgreatagain.deepsea.e4b")
				.setup(300, 5_000)
				.inputFluids(new FluidStack(coLiquor, 1_200), new FluidStack(Fluids.LYE, 400))
				.outputItems(new ItemStack(ModItems.cobalt_hydroxide, 2))
				.outputFluids(new FluidStack(brine, 600)));
		}

		MakeNTMGreatAgain.LOG.info("Added deep-sea PUREX recipes: D5/D5b/D7/D8/D9/C6b/E4b");
	}

	/** 四氯化钛、尾氯重馏分 */
	public static void addDeepSeaFractionRecipe() {
		FluidType chloride = addonFluid(ModFluids.TAILINGS_CHLORIDE);
		FluidType fraction = addonFluid(ModFluids.TAILINGS_HEAVY_FRACTION);
		FluidType ticl4 = com.makentmgreatagain.compat.HBMVersionCompat.titaniumTetrachloride();
		if(chloride == Fluids.NONE || fraction == Fluids.NONE || ticl4 == Fluids.NONE) return;
		if(FractionRecipes.fractions.containsKey(chloride)) return;

		FractionRecipes.fractions.put(chloride,
			new Pair(new FluidStack(ticl4, 55), new FluidStack(fraction, 45)));

		MakeNTMGreatAgain.LOG.info("Added fraction tower recipe: tailings chloride -> 55 TiCl4 + 45 heavy fraction");
	}

	/** 铂熔体、金粉、锆熔体、阳极泥、钴熔体、铜熔体 */
	public static void addDeepSeaMetalElectrolyserRecipe() {
		if(MNGAMetals.MAT_PLATINUM == null) return;

		ComparableStack in = new ComparableStack(ModItems.anode_mud);
		if(!ElectrolyserMetalRecipes.recipes.containsKey(in)) {
			ElectrolyserMetalRecipes.recipes.put(in,
				new ElectrolyserMetalRecipes.ElectrolysisMetalRecipe(
					new MaterialStack(MNGAMetals.MAT_PLATINUM, INGOT.q(1)),
					null,
					300,
					new ItemStack(com.hbm.items.ModItems.powder_gold, 1)));
		}

		// 锆熔体、阳极泥
		ComparableStack zr = new ComparableStack(ModItems.heavy_sand_mix);
		if(!ElectrolyserMetalRecipes.recipes.containsKey(zr)) {
			ElectrolyserMetalRecipes.recipes.put(zr,
				new ElectrolyserMetalRecipes.ElectrolysisMetalRecipe(
					new MaterialStack(Mats.MAT_ZIRCONIUM, INGOT.q(3)),
					null,
					300,
					new ItemStack(ModItems.anode_mud, 1)));
		}

		// 钴熔体、铜熔体、阳极泥
		ComparableStack co = new ComparableStack(ModItems.polymetallic_mix);
		if(!ElectrolyserMetalRecipes.recipes.containsKey(co)) {
			ElectrolyserMetalRecipes.recipes.put(co,
				new ElectrolyserMetalRecipes.ElectrolysisMetalRecipe(
					new MaterialStack(Mats.MAT_COBALT, INGOT.q(2)),
					new MaterialStack(Mats.MAT_COPPER, INGOT.q(1)),
					300,
					new ItemStack(ModItems.anode_mud, 1)));
		}

		MakeNTMGreatAgain.LOG.info("Added metal electrolyser recipes: anode mud / heavy sand mix / polymetallic mix");
	}

	// ==================== postInit 兜底注入 ====================

	/**
	 * 兜底注入：HBM 的 onRecipeLoad 只在「配置文件不存在」那条分支触发，
	 * config/hbmRecipes/ 一旦有玩家版 json，监听器就不跑，注入的配方会静默消失，
	 * 所以 postInit 再把所有 addXxx 跑一遍。
	 *
	 * 每个方法必须幂等：getRecipe / containsKey 判重，register 重名会抛异常。
	 * 新增配方时在这里加一行 step("名字", ModRecipes::addXxx) 即可。
	 */
	public static void injectAllFallback() {
		// 逐条兜底：单条失败不影响后续
		// 三材质的砧 / 锻压机 / 电弧焊机 / 粉碎机 / 螺栓 / 储存块
		// ===== [坩埚/铸造] 下面这段里「没有」坩埚熔炼配方与铸造浇模配方 =====
		// 坩埚熔炼（物品 → 熔体）与铸造浇模（熔体 → 物品）全是 HBM 现场查矿物词典得出的，
		// 不存配方表，所以这里只挂「非铸造类」配方。铸造侧要改，去 init/MNGAMetals.java：
		//   registerOreDict()【矿辞】 → registerMaterials()【材质】 → refreshCastingTable()【铸造表】
		// 例外有两个，它们确实是配方表，所以挂在这里（见 MNGAMetals §④）：
		//   metalSolidify / metalLiquefy —— 固化机与液化机的「氦-3 ↔ 氦气凝锭」；
		//   heliumAlloy —— 坩埚「合金」配方（按熔体量匹配，不是按物品）。
		// =====================================================================
		step("metalSmithing",        MNGAMetals::addSmithingRecipes);
		step("metalPress",           MNGAMetals::addPressRecipes);
		step("metalArcWelder",       MNGAMetals::addArcWelderRecipes);
		step("metalShredder",        MNGAMetals::addShredderRecipes);
		step("metalBolts",           MNGAMetals::addBoltRecipes);
		step("metalBlocks",          MNGAMetals::addBlockRecipes);
		step("metalSolidifyCleanup", MNGAMetals::removeLegacyHeliumSolidificationRecipe);
		step("metalLiquefy",         MNGAMetals::addLiquefactionRecipe);
		step("heliumAlloy",          MNGAMetals::addHeliumAlloyRecipe);
		step("advancedAlloy",        ModRecipes::addAdvancedAlloyRecipe);
		step("tungstenCarbideArc",   ModRecipes::addTungstenCarbideArcRecipe);
		step("cobaltTungstenArc",    ModRecipes::addTungstencobaltArcRecipe);
		step("hclElectrolyser",      ModRecipes::addHCLElectrolyserRecipe);
		step("saltWaterElectrolyser",ModRecipes::addSaltWaterElectrolyserRecipe);
		step("tungstenCarbide",      ModRecipes::addTungstenCarbideRecipe);
		step("cobaltCarbide",        ModRecipes::addCobaltCarbideRecipe);
		step("saltWater",            ModRecipes::addSaltWaterRecipe);
		step("hclChemicalPlant",     ModRecipes::addHCLChemicalPlantRecipe);
		step("saltWaterMixer",       ModRecipes::addSaltWaterMixerRecipe);
		step("hclMixer",             ModRecipes::addHCLMixerRecipe);
		step("graphiteShredder",     ModRecipes::addGraphiteShredderRecipe);
		step("saltSandShredder",     ModRecipes::addSaltSandShredderRecipe);
		step("saltRedSandShredder",  ModRecipes::addSaltRedSandShredderRecipe);
		step("saltGravelShredder",   ModRecipes::addSaltGravelShredderRecipe);
		step("saltFromSand",         ModRecipes::addSaltFromSandRecipe);
		step("saltFromRedSand",      ModRecipes::addSaltFromRedSandRecipe);
		step("saltFromGravel",       ModRecipes::addSaltFromGravelRecipe);
		step("ironFromRedSand",      ModRecipes::addIronFromRedSandRecipe);
		step("shredderAssembly",     ModRecipes::addShredderAssemblyRecipe);
		step("bat9000Assembly",      ModRecipes::addBat9000AssemblyRecipe);
		step("heatexAssembly",       ModRecipes::addHeatexRebornAssemblyRecipe);
		step("electrolyzerAssembly", ModRecipes::addElectrolyzerRebornAssemblyRecipe);
		step("hybridFractionTowerAssembly", ModRecipes::addHybridFractionTowerAssemblyRecipe);
		step("arcHeaterAssembly",   ModRecipes::addArcHeaterAssemblyRecipe);
		step("environmentPumpAssembly", ModRecipes::addEnvironmentPumpAssemblyRecipe);
		step("seaRiseRigAssembly",  ModRecipes::addSeaRiseRigRecipe);
		step("largeCatChemFactoryAssembly", ModRecipes::addLargeCatalyticChemicalFactoryRecipe);
		step("nuclearExplosionGeneratorAssembly", ModRecipes::addNuclearExplosionGeneratorRecipe);
		step("addFluidCoolerRecipe", ModRecipes::addFluidCoolerRecipe);
		step("largeCentrifugeAssembly", ModRecipes::addLargeCentrifugeAssemblyRecipe);
		step("industrialFermenterAssembly", ModRecipes::addIndustrialFermenterAssemblyRecipe);
		step("industrialBrewerAssembly", ModRecipes::addIndustrialBrewerAssemblyRecipe);
		step("distillTowerAssembly", ModRecipes::addDistillTowerAssemblyRecipes);
		step("hotGasDuctAssembly", ModRecipes::addHotGasDuctAssemblyRecipe);
		step("heatRecoverySteamGeneratorAssembly", ModRecipes::addHeatRecoverySteamGeneratorAssemblyRecipe);
		step("exhaustTreatmentUnitAssembly", ModRecipes::addExhaustTreatmentUnitAssemblyRecipe);
		// 核装药核心（gadget_core 同型球）：装配机配方，同样必须在 postInit 兜底注册
		step("nukeCores", ModNukeCores::addRecipes);
		// 钍232→钍燃料棒除气机配方删除（用户要求），兜底通路同样执行
		step("removeThoriumFuelOutgasser", ModRecipes::removeThoriumFuelOutgasserRecipes);
		// ===== 监听器已有、兜底缺失的补齐（玩家已有 JSON 时监听不触发，全靠这里）=====
		step("bioOilChain",          ModRecipes::addBioOilChainRecipes);
		step("redstoneCombMercury",  ModRecipes::addRedstoneCombinationMercuryRecipes);
		step("tachyonCapsulePA",     ModRecipes::addTachyonCapsuleParticleAcceleratorRecipe);
		step("cokeSyngas",           ModRecipes::addCokeSyngasRecipes);
		step("scheeliteChemical",    com.makentmgreatagain.recipes.ScheeliteRecipes::addChemicalPlantRecipes);
		step("scheeliteShredder",    com.makentmgreatagain.recipes.ScheeliteRecipes::addShredderRecipes);
		step("gasTurbineAssembly",   ModRecipes::addGasTurbineAssemblyRecipe);
		step("thermalStationAssembly", ModRecipes::addThermalStationAssemblyRecipe);
		step("industrialCultivationStationAssembly", ModRecipes::addIndustrialCultivationStationAssemblyRecipe);
		step("supercriticalMHDAssembly", ModRecipes::addSupercriticalMHDAssemblyRecipe);
		step("waterToSnowball",      ModRecipes::addWaterToSnowballRecipe);
		step("sreaWaterToSalt",      ModRecipes::addSreaWaterToSaltRecipe);
		step("coreLava528Annihilator", ModRecipes::addCoreLava528Annihilator);
		step("stellarator528Annihilator", ModRecipes::addStellarator528Annihilator);
		// 氢-氢聚变（等离子加热器 + 仿星器）：HBM 的聚变表同样会按 json 重建，走兜底
		step("hydrogenFusion", com.makentmgreatagain.recipes.HydrogenFusion::addRecipe);
		// 五级机器覆层：装配机配方，同样必须在 postInit 兜底注册
		step("coatings", ModCoatings::addRecipes);
		// 核心的危险数据要在 HBM 的 HazardRegistry/OreDictManager 跑完之后才能求和，
		// 放在这里而不是 ModItems.init()：那边可能早于 HBM 的 preInit。
		step("nukeCoreHazards", ModNukeCores::applyHazards);
		// 电池/电容元件的装配机配方（必须在 postInit 兜底注册，init 阶段会被 HBM 重建冲掉）
		step("batteryCellAssembly", ModRecipes::addBatteryCellAssemblyRecipes);
		// 地核线的原版四表（固化/流体电解/金属电解/混合），必须在 postInit 注册
		step("coreLineVanilla", ModRecipes::addCoreLineVanillaRecipes);
		// 地核开采机本体（装配机）与粉碎的魔法（酸化机），同属原版表，走兜底
		step("coreLavaExtractorAssembly", ModRecipes::addCoreLavaExtractorRecipe);
		step("stellaratorAssembly",       ModRecipes::addStellaratorRecipe);
		step("plasmaHeaterAssembly",      ModRecipes::addPlasmaHeaterRecipe);
		step("threxStructuralAssembly",   ModRecipes::addThrexStructuralAssemblyRecipes);
		step("erbiumGlassAssembly",       ModRecipes::addErbiumGlassAssemblyRecipe);
		step("brimstoneChemical",         ModRecipes::addBrimstoneChemicalRecipes);
		step("erbiumPolarizedLens",       ModRecipes::addErbiumPolarizedLensRecipe);
		step("erbiumTargetChemical",      ModRecipes::addErbiumTargetChemicalRecipes);
		step("erbiumTargetOutgasser",     ModRecipes::addErbiumTargetOutgasserRecipes);
		step("erbiumTargetAccelerator",   ModRecipes::addErbiumTargetAcceleratorRecipes);
		step("erbiumTargetExposure",      ModRecipes::addErbiumTargetExposureRecipes);
		step("electricBlastFurnaceAssembly", ModRecipes::addElectricBlastFurnaceRecipe);
		step("parallelUpgradeAssembly",   ModRecipes::addParallelUpgradeAssemblyRecipes);
		step("parallelUpgradePrecAss",    ModRecipes::addParallelUpgradePrecAssRecipes);
		step("quantumPulseAssembly", ModRecipes::addQuantumPulseAssemblyRecipe);
		step("quantumPulsePrecAss", ModRecipes::addQuantumPulsePrecAssRecipe);
		step("magicPowder", ModRecipes::addMagicPowderRecipe);
		step("xenCrystalAcid", ModRecipes::addXenCrystalAcidRecipe);
		step("xenCrystalSILEX", ModRecipes::addXenCrystalSILEXRecipe);
		// 乙酸 / 有机溶剂 / 环氧丙烷 / 野火（监听器 MakeNTMGreatAgain 里同名分支的兜底对）
		step("baltFire",            ModRecipes::addBaltFireRecipe);
		step("aceticAcid",          ModRecipes::addAceticAcidRecipe);
		step("syntheticEthanol",    ModRecipes::addSyntheticEthanolRecipes);
		step("syntheticEthanolMixer", ModRecipes::addSyntheticEthanolMixerRecipes);
		step("chemicalPlantMixer", ModRecipes::addChemicalPlantMixerRecipes);
		step("positronAccelerator", ModRecipes::addPositronAcceleratorRecipe);
		step("ethylAcetate",        ModRecipes::addEthylAcetateRecipe);
		step("propyleneOxide",      ModRecipes::addPropyleneOxideRecipes);
		// SO2 组合 / 锌电解（监听器分支的兜底对）
		step("sulfurCombination",   ModRecipes::addSulfurCombinationRecipe);
		step("zincElectrolyser",    ModRecipes::addZincElectrolyserRecipe);
		step("hotBrineRefinery",     HBMCompat::addHotBrineRefineryRecipe);
		// 海水处理路线
		step("seawaterConcentration", ModRecipes::addSeawaterConcentrationRecipes);
		step("saltSeaWaterElectrolyser", ModRecipes::addSaltSeaWaterElectrolyserRecipe);
		step("seawaterSalt",         ModRecipes::addSeawaterSaltRecipes);
		step("seawaterGypsum",       ModRecipes::addSeawaterGypsumRecipes);
		step("gypsumBlast",          ModRecipes::addGypsumBlastRecipe);
		step("seawaterAdsorption",   ModRecipes::addSeawaterAdsorptionRecipes);
		step("seawaterPUREX",        ModRecipes::addSeawaterPUREXRecipe);
		// 锶线 / 稀土钕 / 铋副产
		step("strontiumChemical",    ModRecipes::addStrontiumChemicalRecipe);
		step("strontiumBlast",       ModRecipes::addStrontiumBlastRecipe);
		step("rareEarthNeodymium",   ModRecipes::addRareEarthNeodymiumRecipe);
		step("bismuthRecovery",      ModRecipes::addBismuthRecoveryRecipes);
		// 石膏 · 原版联动
		step("gypsumBoneMeal",       ModRecipes::addGypsumBoneMealRecipe);
		step("gypsumBrickBlast",     ModRecipes::addGypsumBrickBlastRecipe);
		// 木浆路线：木油 → 木质浆料 → 六种木浆 → 结晶还原原木
		step("woodFrame",            ModRecipes::addWoodFrameRecipe);
		step("woodMashMixer",        ModRecipes::addWoodMashMixerRecipe);
		step("woodMashChemical",     ModRecipes::addWoodMashChemicalRecipe);
		step("woodPulp",             ModRecipes::addWoodPulpRecipes);
		step("woodPulpCrystallizer", ModRecipes::addWoodPulpCrystallizerRecipes);
		// 后期支线：胶体→橡胶 / 钙溶液→建材 / 末影果汁→末影珍珠
		step("branchRubber",         ModRecipes::addRubberBranchRecipes);
		step("branchCalcium",        ModRecipes::addCalciumBranchRecipes);
		step("limestoneMixer",       ModRecipes::addLimestoneMixerRecipes);
		step("limestoneChemical",    ModRecipes::addLimestoneChemicalRecipes);
		step("branchEnder",          ModRecipes::addEnderBranchRecipe);
		step("polarCarbonBlack",     ModRecipes::addPolarBranchRecipes);
		step("gasHelium",            ModRecipes::addGasHeliumRecipe);
		step("propaneFraction",      ModRecipes::addPropaneFractionRecipe);
		step("highEnergyGas",        ModRecipes::addHighEnergyGasRecipes);
		step("highEnergyGasComp",    ModRecipes::addHighEnergyGasCompressorRecipes);
		step("petrochem",            ModRecipes::addPetrochemRecipes);
		step("anilineHydro",         ModRecipes::addAnilineHydrotreatingRecipe);
		step("btxUpstream",          ModRecipes::addBTXUpstreamRecipes);
		step("heavyOilDownstream",   ModRecipes::addHeavyOilDownstreamRecipes);
		step("petrochemDownstream",  ModRecipes::addPetrochemDownstreamRecipes);
		// 铅锌线（ISP 法提镉）
		step("leadzincChemical",     ModRecipes::addLeadZincChemicalRecipes);
		step("leadzincBlast",        ModRecipes::addLeadZincBlastRecipe);
		// SO2 上游（复式炼焦炉 / 热解炉烧硫磺）+ 硫酸锌液进电解机
		step("leadzincAux",          ModRecipes::addSulfurDioxideUpstreamRecipes);
		// 砷化氢热分解 -> 砷粒
		step("arsineCracking",       ModRecipes::addArsineCrackingRecipe);
		// 热解炉：硫磺烧 SO2、白钨矿三件套（钨酸焙烧 / WO3 还原 / 砷渣焙烧）
		step("sulfurPyro",           ModRecipes::addSulfurPyroRecipe);
		step("scheelitePyro",        com.makentmgreatagain.recipes.ScheeliteRecipes::addPyroOvenRecipes);
		// 氯碱线：亚硫酸钠脱氯 → 盐酸 + 硫酸钠
		step("chloralkaliDechlor",   ModRecipes::addChlorAlkaliDechlorRecipe);
		// 无氰浸金：硫代硫酸盐合成/浸出/置换/强效脱氯，外加含砷金矿的熔炉
		step("thiosulfateGold",      ModRecipes::addThiosulfateGoldRecipes);
		step("refractoryGoldSmelt",  ModRecipes::addRefractoryGoldSmelting);
		//step("fusionHelium3",        ModRecipes::addFusionHelium3Recipe);
		// 焦化气下游
		step("cokerGasDownstream",   ModRecipes::addCokerGasDownstreamRecipes);
		// 回转炉批量炼钢：任意碳 + 液氧顶吹
		step("rotarySteel",          ModRecipes::addRotarySteelRecipe);
		// 回转炉扩展：主流金属气基还原增产 + 中后期合金直浇
		step("rotaryExpansion",      ModRecipes::addRotaryExpansionRecipes);
		// 深海精矿与浆体处理产线（设计 3 · 分馏塔深档）
		step("deepSeaChemical",      ModRecipes::addDeepSeaChemicalRecipes);
		step("deepSeaFluidElectrolyser", ModRecipes::addDeepSeaFluidElectrolyserRecipes);
		step("deepSeaPyro",          ModRecipes::addDeepSeaPyroRecipes);
		step("deepSeaShredder",      ModRecipes::addDeepSeaShredderRecipes);
		step("deepSeaCentrifuge",    ModRecipes::addDeepSeaCentrifugeRecipes);
		step("deepSeaCrystallizer",  ModRecipes::addDeepSeaCrystallizerRecipes);
		step("deepSeaPUREX",         ModRecipes::addDeepSeaPUREXRecipes);
		step("deepSeaFraction",      ModRecipes::addDeepSeaFractionRecipe);
		step("deepSeaMetalElectrolyser", ModRecipes::addDeepSeaMetalElectrolyserRecipe);
		// PEEK 特种工程塑料线
		step("peekChemical",         ModRecipes::addPeekChemicalRecipes);
		step("peekShredder",         ModRecipes::addPeekShredderRecipes);
		// 铂细线替代：金/铅细线 → 铂细线、产出翻倍（原配方保留）+ 电弧焊机马达
		// 详情见 init/ModPlatinumRecipes。这里走「派生」而不是抄数值，所以 HBM 改配方它自动跟随。
		step("platinumSwap",         ModPlatinumRecipes::inject);
		// 石油耦合孔雀石 / 赤铁矿双阶高产精炼线
		step("petroOrePyro",         ModRecipes::addPetroOrePyroRecipes);
		step("petroOreChemical",     ModRecipes::addPetroOreChemicalRecipes);
		step("petroOreCentrifuge",   ModRecipes::addPetroOreCentrifugeRecipes);
		// 超重核废混液 → 六氟化Tc-388 → Tc-388 粉/锭/靶丸 终局核化工链
		step("tc388Chemical",        ModRecipes::addTc388ChemicalRecipes);
		step("tc388Pyro",            ModRecipes::addTc388PyroRecipe);
		step("tc388Crystallizer",    ModRecipes::addTc388CrystallizerRecipe);
		step("tc388Arc",             ModRecipes::addTc388ArcRecipe);
		step("tc388Accelerator",     ModRecipes::addTc388ParticleAcceleratorRecipes);
		step("depletedRTGCentrifuge", ModRecipes::addDepletedRTGPelletCentrifugeRecipes);
		step("cinnabarCrystalCentrifuge", ModRecipes::addCinnabarCrystalCentrifugeRecipe);
		// 全局化学制糖（纤维素酸水解 / 甲醇甲醛缩合）与合成皮革（对齐航天版 chem.synleather）
		step("syntheticSugarAndLeather",   ModRecipes::addSyntheticSugarAndLeatherRecipes);
		step("lapisOutgasser",             ModRecipes::addLapisOutgasserRecipes);
		step("redPhosphorusChemical",      ModRecipes::addRedPhosphorusChemicalRecipes);
		step("redPhosphorusMixer",        ModRecipes::addRedPhosphorusMixerRecipes);
		step("jinkelaChemical",            ModRecipes::addJinkelaChemicalRecipe);
		step("fertilizerBombAssembly",     ModRecipes::addFertilizerBombAssemblyRecipe);
		step("giantFloraShredder",         com.makentmgreatagain.recipes.GiantFloraRecipes::addShredderRecipes);
		step("giantFloraLiquefaction",     com.makentmgreatagain.recipes.GiantFloraRecipes::addLiquefactionRecipes);
		step("giantFloraCrystallizer",     com.makentmgreatagain.recipes.GiantFloraRecipes::addCrystallizerRecipes);
		step("giantFloraChemical",         com.makentmgreatagain.recipes.GiantFloraRecipes::addChemicalPlantRecipes);
		step("alexandriteChemical",        ModRecipes::addAlexandriteChemicalRecipes);
		step("xenCrystalBreeder",          ModRecipes::addXenCrystalBreederRecipe);
		step("xenCrystalOutgasser",        ModRecipes::addXenCrystalOutgasserRecipe);
		step("xenCrystalChemical",         ModRecipes::addXenCrystalChemicalRecipe);
		step("zircaloyTiRotary",           ModRecipes::addZircaloyTiRotaryRecipes);
		step("zircaloyTiAssembly",         ModRecipes::addZircaloyTiAssemblyRecipes);
		step("addonBatteryChemical",       ModRecipes::addAddonBatteryChemRecipes);
		step("gasHydrateFraction",         ModRecipes::addGasHydrateFractionRecipe);
		step("gasHydrateChemical",         ModRecipes::addGasHydrateChemicalRecipe);
		step("flammableSnowMixer",         ModRecipes::addFlammableSnowMixerRecipe);
		step("flammableSnowChemical",      ModRecipes::addFlammableSnowChemicalRecipe);
		step("flammableSnowPyro",          ModRecipes::addFlammableSnowPyroRecipe);
		step("addonBatteryAssembly",       ModRecipes::addAddonBatteryAssemblyRecipes);
		step("basaltShredder",             ModRecipes::addBasaltShredderRecipe);
		step("basaltBauxiteCrystallizer",  ModRecipes::addBasaltBauxiteCrystallizerRecipes);
		step("acidOreWasherAssembly",      ModRecipes::addAcidOreWasherAssemblyRecipe);
		step("undergroundDrillAssembly",   ModRecipes::addUndergroundDrillAssemblyRecipe);

		MakeNTMGreatAgain.LOG.info("postInit 兜底注入完成（若 config/hbmRecipes 存在玩家版配置，本次注入即为生效来源）");
	}

	/** 单条兜底注入：已注册就当作成功，抛异常只记 warn，不影响后续条目。 */
	private static void step(String name, Runnable action) {
		try {
			action.run();
		} catch (Throwable ex) {
			// 带堆栈：只有 toString 时，撞名以外的错误（NPE、字段缺失）没法定位
			MakeNTMGreatAgain.LOG.warn("兜底注入跳过 " + name + "：" + ex, ex);
		}
	}

	/** recipeNameMap 是 public：按内部名判重（含 json 读回的）。 */
	private static boolean hasGenericRecipe(com.hbm.inventory.recipes.loader.GenericRecipes<?> holder, String name) {
		return holder.recipeNameMap.containsKey(name);
	}

	/**
	 * 同名条目已存在但产物不是预期物品时，先摘掉再重注册。
	 * HBM 的 register 同时写 recipeNameMap 与 recipeOrderedList，两处都得删，
	 * 只删 map 会让条目留在列表里继续被 NEI / 机器读到。
	 */
	private static void dropWrongOutput(com.hbm.inventory.recipes.loader.GenericRecipes<?> holder, String name, Item expected) {
		Object old = holder.recipeNameMap.get(name);
		if(!(old instanceof GenericRecipe)) return;

		com.hbm.inventory.recipes.loader.GenericRecipes.IOutput[] out = ((GenericRecipe) old).outputItem;
		if(out != null && out.length > 0 && out[0] != null) {
			ItemStack first = out[0].getSingle();
			if(first != null && first.getItem() == expected) return;
		}

		holder.recipeNameMap.remove(name);
		holder.recipeOrderedList.remove(old);
	}

	/** 宿主配方表里是否已有产出该流体的配方（装了航天版时避免两套数值）。 */
	private static boolean hostProducesFluid(com.hbm.inventory.recipes.loader.GenericRecipes<?> holder, FluidType fluid) {
		if(fluid == null || fluid == Fluids.NONE) return false;

		java.util.Set<Object> own = new java.util.HashSet<Object>();
		for(java.util.Map.Entry<String, ?> e : holder.recipeNameMap.entrySet()) {
			if(e.getKey() != null && e.getKey().startsWith("makentmgreatagain.")) own.add(e.getValue());
		}

		for(Object o : holder.recipeOrderedList) {
			if(!(o instanceof GenericRecipe)) continue;
			if(own.contains(o)) continue;
			FluidStack[] out = ((GenericRecipe) o).outputFluid;
			if(out == null) continue;
			for(FluidStack fs : out) {
				if(fs != null && fs.type == fluid) return true;
			}
		}
		return false;
	}

	/**
	 * PEEK（聚醚醚酮）产线：
	 * <ul>
	 *   <li>化工厂：氟石粉 ×2 + 硫酸 1500 → 氢氟酸 1500 + 石膏 ×2</li>
	 *   <li>化工厂：苯胺 250 + 氢氟酸 500 + 硝酸 750 → 氟苯 1500</li>
	 *   <li>大型催化化工厂（独家）：氟苯 1000 + 光气 1000 + 苯胺 250 + 硝化煤油萃取剂 250
	 *       + 钠 ×1 + 铝粉 ×1 → PEEK 锭 ×2 + 硝化煤油萃取剂 250</li>
	 * </ul>
	 */
	public static void addPeekChemicalRecipes() {
		FluidType hf = ModFluids.HYDROFLUORIC_ACID.type;
		FluidType fb = ModFluids.FLUOROBENZENE.type;
		FluidType aniline = ModFluids.ANILINE.type;
		FluidType tbpKero = ModFluids.TBP_KERO.type;
		FluidType wasteAcid = ModFluids.WASTE_ACID.type;
		FluidType reformSolvent = addonFluid(ModFluids.REFORM_SOLVENT);
		if(hf == null || hf == Fluids.NONE || fb == null || fb == Fluids.NONE
				|| aniline == null || aniline == Fluids.NONE || tbpKero == null || tbpKero == Fluids.NONE) {
			return;
		}

		// ---- 上游 1：萤石粉 + 硫酸 → 氢氟酸 + 石膏 ----
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.hydrofluoric_acid")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.hydrofluoric_acid")
				.setup(100, 200)
				.inputItems(new ComparableStack(net.minecraft.init.Items.glowstone_dust, 2))
				.inputFluids(new FluidStack(Fluids.SULFURIC_ACID, 1_500))
				.outputFluids(new FluidStack(hf, 1_500))
				.outputItems(new ItemStack(ModItems.gypsum, 2)));
		}

		// ---- 上游 2A：萤石粉 + 废酸 → 氢氟酸 + 石膏 ----
		if(wasteAcid != null && wasteAcid != Fluids.NONE
				&& !hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.hf_waste_acid")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.hf_waste_acid")
				.setup(120, 300)
				.inputItems(new ComparableStack(net.minecraft.init.Items.glowstone_dust, 3))
				.inputFluids(new FluidStack(wasteAcid, 2_000))
				.outputFluids(new FluidStack(hf, 1_500))
				.outputItems(new ItemStack(ModItems.gypsum, 2)));
		}

		// ---- 上游 2C：氟石粉 + 硫酸 → 氢氟酸（高产） + 石膏 ----
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.hf_fluorite")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.hf_fluorite")
				.setup(100, 200)
				.inputItems(new ComparableStack(com.hbm.items.ModItems.fluorite, 1))
				.inputFluids(new FluidStack(Fluids.SULFURIC_ACID, 1_500))
				.outputFluids(new FluidStack(hf, 2_500))
				.outputItems(new ItemStack(ModItems.gypsum, 2)));
		}

		// ---- 上游 2B：冰晶石块 + 硫酸 → 氢氟酸 + 铝粉 ----
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.hf_cryolite")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.hf_cryolite")
				.setup(100, 300)
				.inputItems(new ComparableStack(com.hbm.inventory.OreDictManager.DictFrame.fromOne(
					com.hbm.items.ModItems.chunk_ore, com.hbm.items.ItemEnums.EnumChunkType.CRYOLITE)))
				.inputFluids(new FluidStack(Fluids.SULFURIC_ACID, 1_500))
				.outputFluids(new FluidStack(hf, 2_000))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_aluminium, 1)));
		}

		// ---- 中游：苯胺 + 氢氟酸 + 硝酸 → 氟苯 ----
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.fluorobenzene")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.fluorobenzene")
				.setup(120, 500)
				.inputFluids(
					new FluidStack(aniline, 250),
					new FluidStack(hf, 500),
					new FluidStack(Fluids.NITRIC_ACID, 750))
				.outputFluids(new FluidStack(fb, 1_500)));
		}

		// ---- 工序 1（支线 A · 氟酮合成，化工厂 1固3液 -> 3固2液）----
		if(wasteAcid != null && wasteAcid != Fluids.NONE
				&& ModItems.dfbp_crystal != null
				&& !hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.peek_dfbp")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.peek_dfbp")
				.setup(160, 1_200)
				.inputItems(new ComparableStack(com.hbm.items.ModItems.powder_aluminium, 1))
				.inputFluids(
					new FluidStack(fb, 1_000),
					new FluidStack(Fluids.PHOSGENE, 1_000),
					new FluidStack(Fluids.SOLVENT, 500))
				.outputItems(
					new ItemStack(ModItems.dfbp_crystal, 2),
					new ItemStack(com.hbm.items.ModItems.ingot_polymer, 2),
					new ItemStack(com.hbm.items.ModItems.fluorite, 1))
				.outputFluids(
					new FluidStack(Fluids.CHLORINE, 500),
					new FluidStack(wasteAcid, 500)));
		}

		// ---- 工序 2（支线 B · 二酚热解，热解炉 1固1液 -> 1固1液；煤焦炭 / 石油焦炭均可）----
		if(ModItems.hydroquinone_crystal != null) {
			com.hbm.items.ItemEnums.EnumCokeType[] allowedCokes = new com.hbm.items.ItemEnums.EnumCokeType[] {
				com.hbm.items.ItemEnums.EnumCokeType.COAL,
				com.hbm.items.ItemEnums.EnumCokeType.PETROLEUM
			};
			for(com.hbm.items.ItemEnums.EnumCokeType cokeType : allowedCokes) {
				boolean hasHqPyro = false;
				for(PyroOvenRecipes.PyroOvenRecipe rec : PyroOvenRecipes.recipes) {
					if(rec.inputFluid != null && rec.inputFluid.type == Fluids.XYLENE
							&& rec.inputItem instanceof ComparableStack) {
						ComparableStack cs = (ComparableStack) rec.inputItem;
						if(cs.item == com.hbm.items.ModItems.coke && cs.meta == cokeType.ordinal()) {
							hasHqPyro = true;
							break;
						}
					}
				}
				if(!hasHqPyro) {
					CompatRecipeRegistry.registerPyro(
						new FluidStack(Fluids.XYLENE, 1_000),
						new ComparableStack(com.hbm.items.ModItems.coke, 2, cokeType),
						new FluidStack(Fluids.AROMATICS, 600),
						new ItemStack(ModItems.hydroquinone_crystal, 2),
						240);
				}
			}
		}

		// ---- 工序 3（主反应 · 高温亲核缩聚，大型催化化工厂独家 3固2液 -> 3固2液）----
		if(ModItems.dfbp_crystal != null
				&& ModItems.hydroquinone_crystal != null
				&& ModItems.peek_raw_cake != null
				&& !LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.large.peek")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.large.peek", 400_000)
				.setup(240, 20_000)
				.inputItems(
					new ComparableStack(ModItems.dfbp_crystal, 2),
					new ComparableStack(ModItems.hydroquinone_crystal, 2),
					new ComparableStack(com.hbm.items.ModItems.powder_sodium, 2))
				.inputFluids(
					new FluidStack(tbpKero, 1_000),
					new FluidStack(Fluids.REFORMGAS, 1_500))
				.outputItems(
					new ItemStack(ModItems.peek_raw_cake, 3),
					new ItemStack(ModItems.raw_rubber, 2),
					new ItemStack(com.hbm.items.ModItems.ingot_bakelite, 2))
				.outputFluids(
					new FluidStack(tbpKero, 700),
					new FluidStack(Fluids.HYDROGEN, 600)));
		}

		// ---- 工序 4A（主力洗脱精制 + 氟闭环，PUREX 1固2液 -> 3固1液）----
		if(ModItems.peek_raw_cake != null
				&& !hasGenericRecipe(PUREXRecipes.INSTANCE, "makentmgreatagain.purex.peek_solvent")) {
			RecipeRegistrar.add(PUREXRecipes.INSTANCE, (PUREXRecipe) new PUREXRecipe("makentmgreatagain.purex.peek_solvent")
				.setup(200, 6_000)
				.inputItems(new ComparableStack(ModItems.peek_raw_cake, 3))
				.inputFluids(
					new FluidStack(Fluids.SOLVENT, 1_000),
					new FluidStack(Fluids.SULFURIC_ACID, 600))
				.outputItems(
					new ItemStack(ModItems.powder_peek, 2),
					new ItemStack(com.hbm.items.ModItems.ingot_rubber, 2),
					new ItemStack(ModItems.gypsum, 3))
				.outputFluids(new FluidStack(hf, 900)));
		}

		// ---- 工序 4B（高配精制洗脱 + 高氟回收，PUREX 1固2液 -> 3固1液）----
		if(reformSolvent != Fluids.NONE
				&& ModItems.peek_raw_cake != null
				&& !hasGenericRecipe(PUREXRecipes.INSTANCE, "makentmgreatagain.purex.peek_reform_solvent")) {
			RecipeRegistrar.add(PUREXRecipes.INSTANCE, (PUREXRecipe) new PUREXRecipe("makentmgreatagain.purex.peek_reform_solvent")
				.setup(200, 8_000)
				.inputItems(new ComparableStack(ModItems.peek_raw_cake, 3))
				.inputFluids(
					new FluidStack(reformSolvent, 1_000),
					new FluidStack(Fluids.SULFURIC_ACID, 600))
				.outputItems(
					new ItemStack(ModItems.powder_peek, 4),
					new ItemStack(com.hbm.items.ModItems.ingot_polymer, 3),
					new ItemStack(com.hbm.items.ModItems.ingot_rubber, 2))
				.outputFluids(new FluidStack(hf, 1_100)));
		}

		// ---- 工序 4C（无溶剂干法备选，离心机单件消耗，自动同步至大型离心机）----
		if(ModItems.peek_raw_cake != null) {
			ComparableStack cakeKey = new ComparableStack(ModItems.peek_raw_cake);
			if(!CentrifugeRecipes.recipes.containsKey(cakeKey)) {
				CentrifugeRecipes.recipes.put(cakeKey, new ItemStack[] {
					new ItemStack(ModItems.powder_peek, 1),
					new ItemStack(com.hbm.items.ModItems.ingot_polymer, 1),
					new ItemStack(ModItems.raw_rubber, 1),
					new ItemStack(com.hbm.items.ModItems.fluorite, 1)
				});
			}
		}

		// ---- HF 下游 1：黄饼 + 氢氟酸 → UF6（核燃料氟化增产） ----
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.hf_uf6")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.hf_uf6")
				.setup(100, 500)
				.inputItems(new ComparableStack(com.hbm.items.ModItems.powder_yellowcake, 1))
				.inputFluids(new FluidStack(hf, 1_500))
				.outputFluids(new FluidStack(Fluids.UF6, 2_000)));
		}

		// ---- HF 下游 1B：钚粉 + 氢氟酸 → PUF6（核燃料氟化增产） ----
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.hf_puf6")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.hf_puf6")
				.setup(160, 500)
				.inputItems(new OreDictStack(com.hbm.inventory.OreDictManager.PU.dust(), 1))
				.inputFluids(new FluidStack(hf, 1_500))
				.outputFluids(new FluidStack(Fluids.PUF6, 1_500)));
		}

		// ---- HF 下游（大型催化化工厂独家）：重砂混粉 + 氢氟酸 + 硝化煤油萃取剂 → 纯钽铁矿粉×3 + 铌粉×3 + 萃取剂回收 ----
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.large.hf_coltan_niobium")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.large.hf_coltan_niobium", 200_000, 1)
				.setup(180, 1_000)
				.inputItems(new ComparableStack(ModItems.heavy_sand_mix, 2))
				.inputFluids(new FluidStack(hf, 800), new FluidStack(tbpKero, 250))
				.outputItems(
					new ItemStack(com.hbm.items.ModItems.powder_coltan, 3),
					new ItemStack(com.hbm.items.ModItems.powder_niobium, 3))
				.outputFluids(new FluidStack(tbpKero, 250)));
		}

		// ---- HF 下游（大型催化化工厂独家）：铍精矿 + 氢氟酸 → 铍锭×2 ----
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.large.hf_beryllium")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.large.hf_beryllium", 250_000, 1)
				.setup(100, 400)
				.inputItems(new ComparableStack(ModItems.beryllium_concentrate, 1))
				.inputFluids(new FluidStack(hf, 1_000))
				.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_beryllium, 2)));
		}

		// ---- HF 下游（大型催化化工厂独家）：锆精矿 + 氢氟酸 → 锆锭×2 ----
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.large.hf_zirconium")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.large.hf_zirconium", 300_000, 1)
				.setup(100, 400)
				.inputItems(new ComparableStack(ModItems.zirconium_concentrate, 1))
				.inputFluids(new FluidStack(hf, 1_000))
				.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_zirconium, 2)));
		}

		// ---- HF 下游（大型催化化工厂独家）：稀土熟料 + 氢氟酸 → 钕粉×1 ----
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.large.hf_neodymium")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.large.hf_neodymium", 400_000, 2)
				.setup(160, 800)
				.inputItems(new ComparableStack(ModItems.rare_earth_calcine, 1))
				.inputFluids(new FluidStack(hf, 1_000))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_neodymium, 1)));
		}

		// ---- HF 下游（大型催化化工厂独家）：石英粉 + 氢氟酸 + 硝酸 → 高纯硅锭×2 ----
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.large.hf_silicon")) {
			LargeChemicalFactoryRecipes.registerExclusive(new HeatChemicalRecipe("makentmgreatagain.large.hf_silicon", 150_000)
				.setup(120, 400)
				.inputItems(new ComparableStack(com.hbm.items.ModItems.powder_quartz, 2))
				.inputFluids(new FluidStack(hf, 500), new FluidStack(Fluids.NITRIC_ACID, 500))
				.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_silicon, 2)));
		}

		// ---- 上游新增：方钠石 + 硫酸 → 氢氟酸 + 钠粉 + 铝粉 ----
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.hf_sodalite")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.hf_sodalite")
				.setup(120, 300)
				.inputItems(new ComparableStack(com.hbm.items.ModItems.gem_sodalite, 2))
				.inputFluids(new FluidStack(Fluids.SULFURIC_ACID, 1_500))
				.outputFluids(new FluidStack(hf, 1_500))
				.outputItems(
					new ItemStack(com.hbm.items.ModItems.powder_sodium, 1),
					new ItemStack(com.hbm.items.ModItems.powder_aluminium, 1)));
		}

		// ---- 上游新增：铝土矿残渣（红泥） + 硫酸 → 氢氟酸 + 铁粉×2 + 钛粉 ----
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.hf_redmud")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.hf_redmud")
				.setup(140, 400)
				.inputFluids(
					new FluidStack(Fluids.REDMUD, 1_000),
					new FluidStack(Fluids.SULFURIC_ACID, 1_000))
				.outputFluids(new FluidStack(hf, 1_000))
				.outputItems(
					new ItemStack(com.hbm.items.ModItems.powder_iron, 2),
					new ItemStack(com.hbm.items.ModItems.powder_titanium, 1)));
		}

		// ---- 下游新增：四氯化钛 + 氢氟酸 + 氢气 → 钛锭×6 + 氯气回收 ----
		if(com.makentmgreatagain.compat.HBMVersionCompat.hasTitaniumTetrachloride()
				&& !hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.hf_titanium")) {
			FluidType ticl4 = com.makentmgreatagain.compat.HBMVersionCompat.titaniumTetrachloride();
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.hf_titanium")
				.setup(100, 600)
				.inputFluids(
					new FluidStack(ticl4, 1_000),
					new FluidStack(hf, 1_000),
					new FluidStack(Fluids.HYDROGEN, 500))
				.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_titanium, 6))
				.outputFluids(new FluidStack(Fluids.CHLORINE, 250)));
		}

		// ---- 下游新增（兼作 ALUMINA 氟石并行替代）：铝酸钠 + 氢氟酸 → 氧化铝 + 钠粉 ----
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.hf_alumina")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.hf_alumina")
				.setup(80, 300)
				.inputFluids(
					new FluidStack(Fluids.SODIUM_ALUMINATE, 300),
					new FluidStack(hf, 500))
				.outputFluids(new FluidStack(Fluids.ALUMINA, 500))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_sodium, 1)));
		}

		// ---- 并行替代：煤粉 + 石油 + 氢氟酸 → 聚合物锭×6 ----
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.hf_polymer")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.hf_polymer")
				.setup(100, 150)
				.inputItems(new OreDictStack(com.hbm.inventory.OreDictManager.COAL.dust(), 2))
				.inputFluids(
					new FluidStack(Fluids.PETROLEUM, 1_000, com.hbm.config.GeneralConfig.enable528PressurizedRecipes ? 1 : 0),
					new FluidStack(hf, 500))
				.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_polymer, 6)));
		}

		// ---- 并行替代：钽铁矿粉 + 氢氟酸 + 天然气 + 氧气 → 混酸(PAIN) ----
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.hf_coltanpain")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.hf_coltanpain")
				.setup(100, 150)
				.inputItems(new ComparableStack(com.hbm.items.ModItems.powder_coltan))
				.inputFluids(
					new FluidStack(hf, 500),
					new FluidStack(Fluids.GAS, 500),
					new FluidStack(Fluids.OXYGEN, 500))
				.outputFluids(new FluidStack(Fluids.PAIN, 1_500)));
		}

		// ---- 并行替代：古生矿粉 + 铋粒×4 + 氢氟酸 + 过氧化氢 → 死酸(DEATH) ----
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.hf_osmiridiumdeath")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.hf_osmiridiumdeath")
				.setup(200, 1_000)
				.inputItems(
					new ComparableStack(com.hbm.items.ModItems.powder_paleogenite),
					new ComparableStack(com.hbm.items.ModItems.nugget_bismuth, 4))
				.inputFluids(
					new FluidStack(hf, 2_000),
					new FluidStack(Fluids.PEROXIDE, 1_000, 5))
				.outputFluids(new FluidStack(Fluids.DEATH, 1_500, 0)));
		}

		// ---- 并行替代：石油 + 不饱和烃 + 氢氟酸 → 四氟甲烷 ----
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.hf_perfluoromethyl")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.hf_perfluoromethyl")
				.setup(20, 150)
				.inputFluids(
					new FluidStack(Fluids.PETROLEUM, 1_000),
					new FluidStack(Fluids.UNSATURATEDS, 500),
					new FluidStack(hf, 500))
				.outputFluids(new FluidStack(Fluids.PERFLUOROMETHYL, 1_500)));
		}

		// ---- 并行替代：氯化方解石溶液 + 硫酸 + 氢氟酸 → 氯化方解石混合液 ----
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.hf_chlorocalcite_mix")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.hf_chlorocalcite_mix")
				.setup(60, 100)
				.inputFluids(
					new FluidStack(Fluids.CHLOROCALCITE_SOLUTION, 500),
					new FluidStack(Fluids.SULFURIC_ACID, 500),
					new FluidStack(hf, 250))
				.outputFluids(new FluidStack(Fluids.CHLOROCALCITE_MIX, 1_250)));
		}
	}

	/** 粉碎机：PEEK 锭 → PEEK 粉；工序 5 烧结成型：PEEK 粉 → PEEK 锭（压机平模 / 电弧炉）；Eeloo 稀土矿石 → 戴斯混合粉 */
	public static void addPeekShredderRecipes() {
		ShredderRecipes.setRecipe(new ComparableStack(ModItems.ingot_peek), new ItemStack(ModItems.powder_peek, 1));
		// 工序 5：粉末烧结成型（不走普通熔炉）
		if(ModItems.powder_peek != null && ModItems.ingot_peek != null) {
			PressRecipes.makeRecipe(com.hbm.items.machine.ItemStamp.StampType.FLAT,
				new ComparableStack(ModItems.powder_peek),
				new ItemStack(ModItems.ingot_peek, 1));
			ArcFurnaceRecipes.register(
				new ComparableStack(ModItems.powder_peek),
				new ArcFurnaceRecipes.ArcFurnaceRecipe().solid(new ItemStack(ModItems.ingot_peek, 1)));
		}
		// eeloo_hbm_ore(META_RARE) 粉碎配方已移交 EuropaSaveRecipeController（航天版全局开放，非航天版仅欧罗巴存档启用）
		ShredderRecipes.neiShredderRecipes = null;
	}

	private static final String PLATE_WELDED_TC_OR_CD = "plateWeldedTechnetiumOrCadmium";
	private static boolean tcOrCdWeldedPlateRegistered;

	/** 流体传送器 / 物品传送器（工作台有序合成，四角焊接锝-钢板/焊接镉钢板通用） */
	public static void addXenTransceiverRecipes() {
		if(!tcOrCdWeldedPlateRegistered) {
			OreDictionary.registerOre(PLATE_WELDED_TC_OR_CD, new ItemStack(com.hbm.items.ModItems.plate_welded, 1, Mats.MAT_TCALLOY.id));
			OreDictionary.registerOre(PLATE_WELDED_TC_OR_CD, new ItemStack(com.hbm.items.ModItems.plate_welded, 1, Mats.MAT_CDALLOY.id));
			tcOrCdWeldedPlateRegistered = true;
		}

		// 流体传送器：中间不稳定X晶体，四周锝-钢合金桶，四角焊接锝-钢板（或焊接镉钢板）
		GameRegistry.addRecipe(new ShapedOreRecipe(
			new ItemStack(ModBlocks.xen_fluid_transceiver, 1),
			"PBP",
			"BXB",
			"PBP",
			'P', PLATE_WELDED_TC_OR_CD,
			'B', com.hbm.blocks.ModBlocks.barrel_tcalloy,
			'X', ModItems.crystal_xen_unstable));

		// 物品传送器：中间不稳定X晶体，四周DESH板条箱，四角焊接锝-钢板（或焊接镉钢板）
		GameRegistry.addRecipe(new ShapedOreRecipe(
			new ItemStack(ModBlocks.xen_item_transceiver, 1),
			"PCP",
			"CXC",
			"PCP",
			'P', PLATE_WELDED_TC_OR_CD,
			'C', com.hbm.blocks.ModBlocks.crate_desh,
			'X', ModItems.crystal_xen_unstable));
	}

	/** 铒偏光镜片：仅限大型催化化工厂（35,000 TU），2×偏光玻璃片 + 2×铒板 + 500 mB 氢氟酸 → 2×铒偏光镜片 */
	public static void addErbiumPolarizedLensRecipe() {
		if(LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.erbiumPolarizedLens")) return;
		FluidType hf = addonFluid(ModFluids.HYDROFLUORIC_ACID);
		if(hf == Fluids.NONE) return;

		LargeChemicalFactoryRecipes.registerExclusive(
			new HeatChemicalRecipe("makentmgreatagain.erbiumPolarizedLens", 35_000)
				.setup(200, 10_000)
				.inputItems(
					new ComparableStack(com.hbm.items.ModItems.part_generic, 2, EnumPartType.GLASS_POLARIZED.ordinal()),
					new ComparableStack(ModItems.plate_erbium, 2))
				.inputFluids(new FluidStack(hf, 500))
				.outputItems(new ItemStack(ModItems.erbium_polarized_lens, 2)));
	}

	/**
	 * 铒中子靶双阶化工产线：
	 * 一阶：制靶（化工厂）→ 活化（仿星器/核爆发生器/照射室/粒子加速器）→ 氢氟酸浸出（化工厂）→ 离心分离（大型离心机）
	 * 二阶：Sa酸化制靶（大型催化化工厂 80k TU）→ 超活化（四通路）→ 氟化氧化浸出（大型催化化工厂 250k TU + 铂催化）
	 *       → 萃取结晶（化工厂）→ 高温氢还原（大型催化化工厂 400k TU）→ 12×Sa326粉 + 4×Sa327粒
	 */
	public static void addErbiumTargetChemicalRecipes() {
		if(ModItems.erbium_deuteride_target == null || ModItems.schrabidium_erbium_crystal == null) return;
		FluidType hf = addonFluid(ModFluids.HYDROFLUORIC_ACID);
		FluidType wasteAcid = addonFluid(ModFluids.WASTE_ACID);
		FluidType leach = addonFluid(ModFluids.ACTIVATED_ERBIUM_LEACH);
		FluidType liquor = addonFluid(ModFluids.SCHRABIDIUM_ERBIUM_LIQUOR);

		// 一阶① 制靶（化工厂）：2×铒板 + 1×铸造钨板 + 4,000 mB 氘 → 2×氘化铒中子靶
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.erbium.t1_target")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.erbium.t1_target")
				.setup(200, 4_000)
				.inputItems(
					new ComparableStack(ModItems.plate_erbium, 2),
					new OreDictStack(W.plateCast(), 1))
				.inputFluids(new FluidStack(Fluids.DEUTERIUM, 4_000))
				.outputItems(new ItemStack(ModItems.erbium_deuteride_target, 2)));
		}

		// 一阶③ 氢氟酸浸出（化工厂）：2×活化铒靶 + 2,000 mB 氢氟酸 → 2,000 mB 活化铒浸出液 + 1×钨粉
		if(hf != Fluids.NONE && leach != Fluids.NONE
				&& !hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.erbium.t1_leach")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.erbium.t1_leach")
				.setup(200, 5_000)
				.inputItems(new ComparableStack(ModItems.activated_erbium_target, 2))
				.inputFluids(new FluidStack(hf, 2_000))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_tungsten, 1))
				.outputFluids(new FluidStack(leach, 2_000)));
		}

		// 二阶① 制靶（仅限大型催化化工厂，80,000 TU）：2×铒粉 + 1×焊接锝钢板/焊接镉钢板 + 4,000 mB Sa酸 → 2×Sa酸化铒靶
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.erbium.t2_target")) {
			LargeChemicalFactoryRecipes.registerExclusive(
				new HeatChemicalRecipe("makentmgreatagain.erbium.t2_target", 80_000)
					.setup(240, 12_000)
					.inputItems(
						new ComparableStack(ModItems.powder_erbium, 2),
						new OreDictStack(ANY_RESISTANTALLOY.plateWelded(), 1))
					.inputFluids(new FluidStack(Fluids.SCHRABIDIC, 4_000))
					.outputItems(new ItemStack(ModItems.erbium_schrabidate_target, 2)));
		}

		// 二阶③ 高温氟化氧化浸出（仅限大型催化化工厂，250,000 TU + 铂合金催化转换器）：
		// 2×超活化Sa酸化铒 + 2,000 mB 氢氟酸 + 1,000 mB 过氧化氢 → 2,000 mB 富Sa铒母液 + 1×铒粉
		if(hf != Fluids.NONE && liquor != Fluids.NONE
				&& !LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.erbium.t2_leach")) {
			LargeChemicalFactoryRecipes.registerExclusive(
				new HeatChemicalRecipe("makentmgreatagain.erbium.t2_leach", 250_000, 2)
					.setup(240, 25_000)
					.inputItems(new ComparableStack(ModItems.super_activated_erbium_schrabidate, 2))
					.inputFluids(
						new FluidStack(hf, 2_000),
						new FluidStack(Fluids.PEROXIDE, 1_000))
					.outputItems(new ItemStack(ModItems.powder_erbium, 1))
					.outputFluids(new FluidStack(liquor, 2_000)));
		}

		// 二阶④ 萃取结晶（化工厂）：2,000 mB 富Sa铒母液 + 500 mB 高性能溶剂 → 4×富Sa铒晶块 + 500 mB 废酸
		if(liquor != Fluids.NONE && wasteAcid != Fluids.NONE
				&& !hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.erbium.t2_crystal")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.erbium.t2_crystal")
				.setup(200, 8_000)
				.inputFluids(
					new FluidStack(liquor, 2_000),
					new FluidStack(Fluids.RADIOSOLVENT, 500))
				.outputItems(new ItemStack(ModItems.schrabidium_erbium_crystal, 4))
				.outputFluids(new FluidStack(wasteAcid, 500)));
		}

		// 二阶⑤ 高温液氢还原提纯（仅限大型催化化工厂，400,000 TU）：
		// 2×富Sa铒晶块 + 4,000 mB 液氢 → 12×Sa326粉 + 4×Sa327粒
		if(!LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.erbium.t2_reduce")) {
			LargeChemicalFactoryRecipes.registerExclusive(
				new HeatChemicalRecipe("makentmgreatagain.erbium.t2_reduce", 400_000)
					.setup(300, 30_000)
					.inputItems(new ComparableStack(ModItems.schrabidium_erbium_crystal, 2))
					.inputFluids(new FluidStack(Fluids.HYDROGEN, 4_000))
					.outputItems(
						new ItemStack(com.hbm.items.ModItems.powder_schrabidium, 12),
						new ItemStack(com.hbm.items.ModItems.nugget_solinium, 4)));
		}

		// 二阶支线：富Sa铒母液磁化钨合成（仅限大型催化化工厂，350,000 TU + 铂合金催化转换器）：
		// 1,000 mB 富Sa铒母液 + 500 mB 离子凝胶 + 4×钨粉 → 4×磁化钨锭 + 2×Sa酸铁粉
		if(liquor != Fluids.NONE
				&& !LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.erbium.t2_magtungsten")) {
			LargeChemicalFactoryRecipes.registerExclusive(
				new HeatChemicalRecipe("makentmgreatagain.erbium.t2_magtungsten", 350_000, 2)
					.setup(260, 28_000)
					.inputItems(new ComparableStack(com.hbm.items.ModItems.powder_tungsten, 4))
					.inputFluids(
						new FluidStack(liquor, 1_000),
						new FluidStack(Fluids.IONGEL, 500))
					.outputItems(
						new ItemStack(com.hbm.items.ModItems.ingot_magnetized_tungsten, 4),
						new ItemStack(com.hbm.items.ModItems.powder_schrabidate, 2)));
		}

		// 三阶（星辉-富勒烯线）① 制靶（仅限大型催化化工厂，120,000 TU）：
		// 2×铒板 + 1×焊接CMB钢板 + 2,000 mB 富勒烯溶液 + 1,000 mB 离子凝胶 → 2×富勒烯铒中子靶
		if(ModItems.erbium_fullerene_target != null
				&& !LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.erbium.t3_target")) {
			LargeChemicalFactoryRecipes.registerExclusive(
				new HeatChemicalRecipe("makentmgreatagain.erbium.t3_target", 120_000)
					.setup(240, 15_000)
					.inputItems(
						new ComparableStack(ModItems.plate_erbium, 2),
						new OreDictStack(CMB.plateWelded(), 1))
					.inputFluids(
						new FluidStack(Fluids.FULLERENE, 2_000),
						new FluidStack(Fluids.IONGEL, 1_000))
					.outputItems(new ItemStack(ModItems.erbium_fullerene_target, 2)));
		}

		// 三阶（星辉-富勒烯线）③ 高温氟化萃取（仅限大型催化化工厂，300,000 TU + 铂合金催化转换器）：
		// 2×超活化富勒烯铒靶 + 2,000 mB 氢氟酸 + 1,000 mB 高性能溶剂 → 2,000 mB 星辉富勒烯萃液 + 1×铒粉 + 2×晶化富勒烯
		FluidType fullereneExtract = addonFluid(ModFluids.ERBIUM_FULLERENE_EXTRACT);
		if(ModItems.activated_erbium_fullerene_target != null && hf != Fluids.NONE && fullereneExtract != Fluids.NONE
				&& !LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.erbium.t3_extract")) {
			LargeChemicalFactoryRecipes.registerExclusive(
				new HeatChemicalRecipe("makentmgreatagain.erbium.t3_extract", 300_000, 2)
					.setup(240, 25_000)
					.inputItems(new ComparableStack(ModItems.activated_erbium_fullerene_target, 2))
					.inputFluids(
						new FluidStack(hf, 2_000),
						new FluidStack(Fluids.RADIOSOLVENT, 1_000))
					.outputItems(
						new ItemStack(ModItems.powder_erbium, 1),
						new ItemStack(com.hbm.items.ModItems.ingot_cft, 2))
					.outputFluids(new FluidStack(fullereneExtract, 2_000)));
		}
	}

	/** 铒中子靶 RBMK 辐照通道 / 聚变增殖毯（Outgasser）活化配方：吃中子通量，不需要粒子胶囊，无需仿星器与核爆发生器 */
	public static void addErbiumTargetOutgasserRecipes() {
		if(ModItems.erbium_deuteride_target != null && ModItems.activated_erbium_target != null) {
			ComparableStack t1 = new ComparableStack(ModItems.erbium_deuteride_target);
			if(!OutgasserRecipes.recipes.containsKey(t1)) {
				OutgasserRecipes.recipes.put(t1, new OutgasserRecipes.OutgasserRecipe(
					new ItemStack(ModItems.activated_erbium_target),
					new FluidStack(Fluids.HELIUM3, 1_000)));
			}
		}
		if(ModItems.erbium_schrabidate_target != null && ModItems.super_activated_erbium_schrabidate != null) {
			ComparableStack t2 = new ComparableStack(ModItems.erbium_schrabidate_target);
			if(!OutgasserRecipes.recipes.containsKey(t2)) {
				OutgasserRecipes.recipes.put(t2, new OutgasserRecipes.OutgasserRecipe(
					new ItemStack(ModItems.super_activated_erbium_schrabidate),
					new FluidStack(Fluids.SAS3, 1_000)));
			}
		}
		if(ModItems.erbium_fullerene_target != null && ModItems.activated_erbium_fullerene_target != null) {
			ComparableStack t3 = new ComparableStack(ModItems.erbium_fullerene_target);
			if(!OutgasserRecipes.recipes.containsKey(t3)) {
				OutgasserRecipes.recipes.put(t3, new OutgasserRecipes.OutgasserRecipe(
					new ItemStack(ModItems.activated_erbium_fullerene_target),
					null));
			}
		}
	}

	/** 铒中子靶粒子加速器活化配方：纯电力驱动，无需反应堆/仿星器/核爆发生器 */
	public static void addErbiumTargetAcceleratorRecipes() {
		if(ModItems.erbium_deuteride_target != null && ModItems.activated_erbium_target != null) {
			boolean exists = false;
			for(com.hbm.inventory.recipes.ParticleAcceleratorRecipes.ParticleAcceleratorRecipe r
					: com.hbm.inventory.recipes.ParticleAcceleratorRecipes.recipes) {
				if(r.output1 != null && r.output1.getItem() == ModItems.activated_erbium_target) {
					exists = true;
					break;
				}
			}
			if(!exists) {
				com.hbm.inventory.recipes.ParticleAcceleratorRecipes.recipes.add(
					new com.hbm.inventory.recipes.ParticleAcceleratorRecipes.ParticleAcceleratorRecipe(
						new ComparableStack(ModItems.erbium_deuteride_target),
						new ComparableStack(com.hbm.items.ModItems.particle_hydrogen),
						200,
						new ItemStack(ModItems.activated_erbium_target),
						new ItemStack(com.hbm.items.ModItems.particle_empty)));
			}
		}
		if(ModItems.erbium_schrabidate_target != null && ModItems.super_activated_erbium_schrabidate != null) {
			boolean exists = false;
			for(com.hbm.inventory.recipes.ParticleAcceleratorRecipes.ParticleAcceleratorRecipe r
					: com.hbm.inventory.recipes.ParticleAcceleratorRecipes.recipes) {
				if(r.output1 != null && r.output1.getItem() == ModItems.super_activated_erbium_schrabidate) {
					exists = true;
					break;
				}
			}
			if(!exists) {
				com.hbm.inventory.recipes.ParticleAcceleratorRecipes.recipes.add(
					new com.hbm.inventory.recipes.ParticleAcceleratorRecipes.ParticleAcceleratorRecipe(
						new ComparableStack(ModItems.erbium_schrabidate_target),
						new ComparableStack(com.hbm.items.ModItems.particle_lead),
						500,
						new ItemStack(ModItems.super_activated_erbium_schrabidate),
						new ItemStack(com.hbm.items.ModItems.particle_empty)));
			}
		}
		if(ModItems.erbium_fullerene_target != null && ModItems.activated_erbium_fullerene_target != null) {
			boolean exists = false;
			for(com.hbm.inventory.recipes.ParticleAcceleratorRecipes.ParticleAcceleratorRecipe r
					: com.hbm.inventory.recipes.ParticleAcceleratorRecipes.recipes) {
				if(r.output1 != null && r.output1.getItem() == ModItems.activated_erbium_fullerene_target) {
					exists = true;
					break;
				}
			}
			if(!exists) {
				com.hbm.inventory.recipes.ParticleAcceleratorRecipes.recipes.add(
					new com.hbm.inventory.recipes.ParticleAcceleratorRecipes.ParticleAcceleratorRecipe(
						new ComparableStack(ModItems.erbium_fullerene_target),
						new ComparableStack(com.hbm.items.ModItems.particle_copper),
						400,
						new ItemStack(ModItems.activated_erbium_fullerene_target),
						new ItemStack(com.hbm.items.ModItems.particle_empty)));
			}
		}
	}

	/** 铒中子靶辐照舱（ExposureChamber）活化配方：1 颗粒子胶囊批量转化 8 个靶 */
	public static void addErbiumTargetExposureRecipes() {
		if(ModItems.erbium_deuteride_target != null && ModItems.activated_erbium_target != null) {
			boolean exists = false;
			for(com.hbm.inventory.recipes.ExposureChamberRecipes.ExposureChamberRecipe r
					: com.hbm.inventory.recipes.ExposureChamberRecipes.recipes) {
				if(r.output != null && r.output.getItem() == ModItems.activated_erbium_target) {
					exists = true;
					break;
				}
			}
			if(!exists) {
				com.hbm.inventory.recipes.ExposureChamberRecipes.recipes.add(
					new com.hbm.inventory.recipes.ExposureChamberRecipes.ExposureChamberRecipe(
						new ComparableStack(com.hbm.items.ModItems.particle_hydrogen),
						new ComparableStack(ModItems.erbium_deuteride_target),
						new ItemStack(ModItems.activated_erbium_target)));
			}
		}
		if(ModItems.erbium_schrabidate_target != null && ModItems.super_activated_erbium_schrabidate != null) {
			boolean exists = false;
			for(com.hbm.inventory.recipes.ExposureChamberRecipes.ExposureChamberRecipe r
					: com.hbm.inventory.recipes.ExposureChamberRecipes.recipes) {
				if(r.output != null && r.output.getItem() == ModItems.super_activated_erbium_schrabidate) {
					exists = true;
					break;
				}
			}
			if(!exists) {
				com.hbm.inventory.recipes.ExposureChamberRecipes.recipes.add(
					new com.hbm.inventory.recipes.ExposureChamberRecipes.ExposureChamberRecipe(
						new ComparableStack(com.hbm.items.ModItems.particle_lead),
						new ComparableStack(ModItems.erbium_schrabidate_target),
						new ItemStack(ModItems.super_activated_erbium_schrabidate)));
			}
		}
		if(ModItems.erbium_fullerene_target != null && ModItems.activated_erbium_fullerene_target != null) {
			boolean exists = false;
			for(com.hbm.inventory.recipes.ExposureChamberRecipes.ExposureChamberRecipe r
					: com.hbm.inventory.recipes.ExposureChamberRecipes.recipes) {
				if(r.output != null && r.output.getItem() == ModItems.activated_erbium_fullerene_target) {
					exists = true;
					break;
				}
			}
			if(!exists) {
				com.hbm.inventory.recipes.ExposureChamberRecipes.recipes.add(
					new com.hbm.inventory.recipes.ExposureChamberRecipes.ExposureChamberRecipe(
						new ComparableStack(com.hbm.items.ModItems.particle_copper),
						new ComparableStack(ModItems.erbium_fullerene_target),
						new ItemStack(ModItems.activated_erbium_fullerene_target)));
			}
		}
	}

	/** 投送探头、中继节点和绑定器的工作台配方。 */
	private static void addAtomicDeliveryCraftingRecipes() {
		ItemStack lens = new ItemStack(com.hbm.items.ModItems.part_generic, 1, EnumPartType.GLASS_POLARIZED.ordinal());
		GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.atomic_probe, 32),
			"XBX", "HVH", "XBX",
			'X', W.plateCast(), 'V', ModItems.crystal_xen_unstable,
			'H', com.hbm.items.ModItems.motor_desh, 'B', lens));
		GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.fluid_probe, 32),
			"XBX", "PVP", "XBX",
			'X', W.plateCast(), 'V', ModItems.crystal_xen_unstable,
			'P', com.hbm.blocks.ModBlocks.fluid_duct_neo, 'B', lens));
		GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.delivery_relay, 8),
			"XBX", "BVB", "XBX",
			'X', W.plateCast(), 'V', ModItems.crystal_xen_unstable, 'B', lens));
		GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.delivery_relay_adv, 8),
			"XBX", "BVB", "XBX",
			'X', W.plateCast(), 'V', ModItems.crystal_xen_unstable, 'B', ModItems.erbium_polarized_lens));
		GameRegistry.addRecipe(new ShapelessOreRecipe(new ItemStack(ModItems.atomic_linker),
			new ItemStack(com.hbm.items.ModItems.circuit, 1, EnumCircuitType.BASIC.ordinal()),
			com.hbm.items.ModItems.screwdriver_desh));
	}

	/** 岩层探测仪工作台有序合成（对标原版石油探测仪：2× 金细线 + 2× 钛锭 + 1× 模拟电路板 + 3× 钢板）。 */
	private static void addStrataDetectorRecipe() {
		if(ModItems.strata_detector == null) return;
		GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModItems.strata_detector, 1),
			"W T", "WCT", "PPP",
			'W', GOLD.wireFine(),
			'T', TI.ingot(),
			'C', new ItemStack(com.hbm.items.ModItems.circuit, 1, EnumCircuitType.ANALOG.ordinal()),
			'P', STEEL.plate()));
	}

	/* =====================================================================================
	 *  石油耦合 · 孔雀石 / 赤铁矿双阶高产精炼线
	 *
	 *  一阶（0 新增物品/流体，3 机串联：热解炉 → 化工厂 → 原生离心机，单矿 8x 粉）：
	 *    · 孔雀石原石 + 石油气 2000 → 2× 孔雀石矿块 + CO2 250；2× 孔雀石矿块 + 石脑油 2000 + 芳香烃 1500 → 2× 铜晶体（离心 8× 铜粉）
	 *    · 赤铁矿石 + 石油气 2000 → 2× 氧化铁粉 + CO2 250；2× 氧化铁粉 + 石脑油 2000 + 芳香烃 1500 → 2× 铁晶体（离心 8× 铁粉）
	 *
	 *  二阶（重整油 + BTX + 氨 → 精制萃矿剂，3 机串联，单矿 18x 粉 + 高阶副产）：
	 *    · 孔雀石原石/矿块 + 精制萃矿剂 2500 + 重整油 1500 → 富铜萃液 1500 + CO2 500 → 热解 4× 精炼铜团 → 化工厂 18× 铜粉 + 阳极泥/氢氧化钴
	 *    · 赤铁矿石 + 精制萃矿剂 2500 + 重整油 1500 → 富铁萃液 1500 → 热解 3× 精炼铁团 + CO2 500 → 离心机 18× 铁粉 + 钛粉
	 * ===================================================================================== */

	private static boolean hasPyroRecipeForFluid(FluidType type) {
		if(type == null || type == Fluids.NONE) return true;
		for(PyroOvenRecipes.PyroOvenRecipe rec : PyroOvenRecipes.recipes) {
			if(rec.inputFluid != null && rec.inputFluid.type == type) return true;
		}
		return false;
	}

	private static boolean hasPyroRecipeForStack(ItemStack target) {
		if(target == null) return true;
		for(PyroOvenRecipes.PyroOvenRecipe rec : PyroOvenRecipes.recipes) {
			if(rec.inputItem != null && rec.inputItem.matchesRecipe(target, true)) return true;
		}
		return false;
	}

	/** 石油耦合双阶精炼线 · 热解炉配方（一阶石油气焙烧 + 二阶萃液浓缩） */
	public static void addPetroOrePyroRecipes() {
		ItemStack malachiteOre = new ItemStack(com.hbm.blocks.ModBlocks.stone_resource, 1,
				com.hbm.blocks.BlockEnums.EnumStoneType.MALACHITE.ordinal());
		ItemStack malachiteChunk = new ItemStack(com.hbm.items.ModItems.chunk_ore, 6, EnumChunkType.MALACHITE.ordinal());
		ItemStack hematiteOre = new ItemStack(com.hbm.blocks.ModBlocks.stone_resource, 1,
				com.hbm.blocks.BlockEnums.EnumStoneType.HEMATITE.ordinal());

		// 一阶孔雀石 ①：孔雀石原石 + 石油气 2000 mB → 6× 孔雀石矿块（显著高于手挖 2~4 个） + CO2 250 mB
		if(!hasPyroRecipeForStack(malachiteOre)) {
			PyroOvenRecipes.PyroOvenRecipe r = new PyroOvenRecipes.PyroOvenRecipe(100);
			com.makentmgreatagain.compat.HBMVersionCompat.pyroIn(r, new FluidStack(Fluids.PETROLEUM, 2_000));
			com.makentmgreatagain.compat.HBMVersionCompat.pyroIn(r, new ComparableStack(malachiteOre));
			r.out(malachiteChunk).out(new FluidStack(Fluids.CARBONDIOXIDE, 250));
			PyroOvenRecipes.recipes.add(r);
		}

		// 一阶赤铁矿 ①：赤铁矿石 + 石油气 2000 mB → 2× 氧化铁粉 + CO2 250 mB
		if(!hasPyroRecipeForStack(hematiteOre)) {
			PyroOvenRecipes.PyroOvenRecipe r = new PyroOvenRecipes.PyroOvenRecipe(100);
			com.makentmgreatagain.compat.HBMVersionCompat.pyroIn(r, new FluidStack(Fluids.PETROLEUM, 2_000));
			com.makentmgreatagain.compat.HBMVersionCompat.pyroIn(r, new ComparableStack(hematiteOre));
			r.out(new ItemStack(ModItems.powder_oxidate_iron, 2)).out(new FluidStack(Fluids.CARBONDIOXIDE, 250));
			PyroOvenRecipes.recipes.add(r);
		}

		// 二阶孔雀石 ②：富铜萃液 1500 mB → 4× 精炼铜团
		FluidType cuLiquor = addonFluid(ModFluids.COPPER_EXTRACT_LIQUOR);
		if(cuLiquor != Fluids.NONE && !hasPyroRecipeForFluid(cuLiquor)) {
			PyroOvenRecipes.PyroOvenRecipe r = new PyroOvenRecipes.PyroOvenRecipe(120);
			com.makentmgreatagain.compat.HBMVersionCompat.pyroIn(r, new FluidStack(cuLiquor, 1_500));
			r.out(new ItemStack(ModItems.refined_copper_clump, 4));
			PyroOvenRecipes.recipes.add(r);
		}

		// 二阶赤铁矿 ②：富铁萃液 1500 mB → 3× 精炼铁团 + CO2 500 mB
		FluidType feLiquor = addonFluid(ModFluids.IRON_EXTRACT_LIQUOR);
		if(feLiquor != Fluids.NONE && !hasPyroRecipeForFluid(feLiquor)) {
			PyroOvenRecipes.PyroOvenRecipe r = new PyroOvenRecipes.PyroOvenRecipe(120);
			com.makentmgreatagain.compat.HBMVersionCompat.pyroIn(r, new FluidStack(feLiquor, 1_500));
			r.out(new ItemStack(ModItems.refined_iron_clump, 3)).out(new FluidStack(Fluids.CARBONDIOXIDE, 500));
			PyroOvenRecipes.recipes.add(r);
		}
	}

	/** 石油耦合双阶精炼线 · 化工厂配方（一阶石脑油/芳香烃结晶 + 二阶溶剂合成/萃取/铜精炼） */
	public static void addPetroOreChemicalRecipes() {
		ItemStack malachiteOre = new ItemStack(com.hbm.blocks.ModBlocks.stone_resource, 1,
				com.hbm.blocks.BlockEnums.EnumStoneType.MALACHITE.ordinal());
		ItemStack malachiteChunk3 = new ItemStack(com.hbm.items.ModItems.chunk_ore, 3, EnumChunkType.MALACHITE.ordinal());
		ItemStack malachiteChunk2 = new ItemStack(com.hbm.items.ModItems.chunk_ore, 2, EnumChunkType.MALACHITE.ordinal());
		ItemStack hematiteOre = new ItemStack(com.hbm.blocks.ModBlocks.stone_resource, 1,
				com.hbm.blocks.BlockEnums.EnumStoneType.HEMATITE.ordinal());

		// 一阶孔雀石 ②：2× 孔雀石矿块 + 石脑油 2000 + 芳香烃 1500 → 2× 铜晶体（离心 8× 铜粉）
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.t1_malachite_leach")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.t1_malachite_leach")
				.setup(120, 1_000)
				.inputItems(new ComparableStack(malachiteChunk2))
				.inputFluids(
					new FluidStack(Fluids.NAPHTHA, 2_000),
					new FluidStack(Fluids.AROMATICS, 1_500))
				.outputItems(new ItemStack(com.hbm.items.ModItems.crystal_copper, 2)));
		}

		// 一阶赤铁矿 ②：2× 氧化铁粉 + 石脑油 2000 + 芳香烃 1500 → 2× 铁晶体（离心 8× 铁粉）
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.t1_hematite_reduce")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.t1_hematite_reduce")
				.setup(120, 1_000)
				.inputItems(new ComparableStack(ModItems.powder_oxidate_iron, 2))
				.inputFluids(
					new FluidStack(Fluids.NAPHTHA, 2_000),
					new FluidStack(Fluids.AROMATICS, 1_500))
				.outputItems(new ItemStack(com.hbm.items.ModItems.crystal_iron, 2)));
		}

		FluidType nh3 = addonFluid(ModFluids.AMMONIA);
		FluidType solvent = addonFluid(ModFluids.REFORM_SOLVENT);
		FluidType cuLiquor = addonFluid(ModFluids.COPPER_EXTRACT_LIQUOR);
		FluidType feLiquor = addonFluid(ModFluids.IRON_EXTRACT_LIQUOR);
		if(nh3 == Fluids.NONE || solvent == Fluids.NONE || cuLiquor == Fluids.NONE || feLiquor == Fluids.NONE) return;

		// 二阶前置：重整油 1000 + 轻质芳烃(BTX) 500 + 氨 500 → 精制萃矿剂 2000 mB
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.reform_solvent")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.reform_solvent")
				.setup(100, 1_500)
				.inputFluids(
					new FluidStack(Fluids.REFORMATE, 1_000),
					new FluidStack(Fluids.XYLENE, 500),
					new FluidStack(nh3, 500))
				.outputFluids(new FluidStack(solvent, 2_000)));
		}

		// 二阶孔雀石 ①（原石）：1× 孔雀石原石 + 精制萃矿剂 3500 + 重整油 2000 → 富铜萃液 3000 + CO2 750（精准采集原矿双倍萃液）
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.t2_malachite_ore")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.t2_malachite_ore")
				.setup(160, 2_500)
				.inputItems(new ComparableStack(malachiteOre))
				.inputFluids(
					new FluidStack(solvent, 3_500),
					new FluidStack(Fluids.REFORMATE, 2_000))
				.outputFluids(
					new FluidStack(cuLiquor, 3_000),
					new FluidStack(Fluids.CARBONDIOXIDE, 750)));
		}

		// 二阶孔雀石 ①b（矿块）：3× 孔雀石矿块 + 精制萃矿剂 2500 + 重整油 1500 → 富铜萃液 1500 + CO2 500
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.t2_malachite_chunk")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.t2_malachite_chunk")
				.setup(140, 2_000)
				.inputItems(new ComparableStack(malachiteChunk3))
				.inputFluids(
					new FluidStack(solvent, 2_500),
					new FluidStack(Fluids.REFORMATE, 1_500))
				.outputFluids(
					new FluidStack(cuLiquor, 1_500),
					new FluidStack(Fluids.CARBONDIOXIDE, 500)));
		}

		// 二阶孔雀石 ③a（纯铜）：4× 精炼铜团 + 水 1000 → 18× 铜粉（不产副产物，防堵槽）
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.t2_copper_refine_pure")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.t2_copper_refine_pure")
				.setup(100, 2_000)
				.inputItems(new ComparableStack(ModItems.refined_copper_clump, 4))
				.inputFluids(new FluidStack(Fluids.WATER, 1_000))
				.outputItems(new ItemStack(com.hbm.items.ModItems.powder_copper, 18)));
		}

		// 二阶孔雀石 ③b（含副产批量精炼）：8× 精炼铜团 + 水 2000 → 36× 铜粉 + 2× 阳极泥 + 1× 氢氧化钴（纯固定产出，无概率随机）
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.t2_copper_refine")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.t2_copper_refine")
				.setup(160, 2_500)
				.inputItems(new ComparableStack(ModItems.refined_copper_clump, 8))
				.inputFluids(new FluidStack(Fluids.WATER, 2_000))
				.outputItems(
					new ItemStack(com.hbm.items.ModItems.powder_copper, 36),
					new ItemStack(ModItems.anode_mud, 2),
					new ItemStack(ModItems.cobalt_hydroxide, 1)));
		}

		// 二阶赤铁矿 ①：1× 赤铁矿石 + 精制萃矿剂 2500 + 重整油 1500 → 富铁萃液 1500
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.t2_hematite_ore")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.t2_hematite_ore")
				.setup(140, 2_000)
				.inputItems(new ComparableStack(hematiteOre))
				.inputFluids(
					new FluidStack(solvent, 2_500),
					new FluidStack(Fluids.REFORMATE, 1_500))
				.outputFluids(new FluidStack(feLiquor, 1_500)));
		}
	}

	/** 石油耦合双阶精炼线 · 离心机配方（二阶精炼铁团 → 6× 铁粉 + 钛粉，3 团合 18× 铁粉） */
	public static void addPetroOreCentrifugeRecipes() {
		ComparableStack ironClumpKey = new ComparableStack(ModItems.refined_iron_clump, 1);
		if(!CentrifugeRecipes.recipes.containsKey(ironClumpKey)) {
			CentrifugeRecipes.recipes.put(ironClumpKey, new ItemStack[] {
				new ItemStack(com.hbm.items.ModItems.powder_iron, 4),
				new ItemStack(com.hbm.items.ModItems.powder_iron, 2),
				new ItemStack(com.hbm.items.ModItems.powder_titanium, 1),
				new ItemStack(com.hbm.items.ModItems.powder_lithium_tiny, 1)
			});
		}
		if(!hasCentrifugeItem(ModItems.refined_iron_clump)) {
			LargeCentrifugeRecipes.RECIPES.add(new CentrifugeRecipe()
				.items(new ComparableStack(ModItems.refined_iron_clump, 3))
				.outItems(
					new ItemStack(com.hbm.items.ModItems.powder_iron, 18),
					new ItemStack(com.hbm.items.ModItems.powder_titanium, 3),
					new ItemStack(com.hbm.items.ModItems.powder_lithium_tiny, 3))
				.power(15_000L).duration(100));
		}
	}

	public static void addQuantumPulseAssemblyRecipe() {
		if(GeneralConfig.enable528 || ModItems.quantum_pulse_component == null) return;
		String name = "makentmgreatagain.ass.quantum_pulse_component";
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, name)) return;
		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, quantumPulseRecipe(name)
			.outputItems(new ItemStack(ModItems.quantum_pulse_component)));
	}

	public static void addQuantumPulsePrecAssRecipe() {
		if(!GeneralConfig.enable528 || ModItems.quantum_pulse_component == null) return;
		String name = "makentmgreatagain.precass.quantum_pulse_component";
		if(hasGenericRecipe(PrecAssRecipes.INSTANCE, name)) return;
		int reclaim = GeneralConfig.enableExpensiveMode ? 50 : 75;
		PrecAssRecipes.INSTANCE.registerPair(quantumPulseRecipe(name),
			new ItemStack(ModItems.quantum_pulse_component), 50, reclaim);
	}

	private static GenericRecipe quantumPulseRecipe(String name) {
		return new GenericRecipe(name).setup(400, 20_000L)
			.inputItems(
				new ComparableStack(com.hbm.items.ModItems.circuit, 1, EnumCircuitType.CHIP_QUANTUM),
				new ComparableStack(com.hbm.items.ModItems.circuit, 1, EnumCircuitType.CONTROLLER_ADVANCED),
				new ComparableStack(com.hbm.items.ModItems.circuit, 8, EnumCircuitType.CAPACITOR_BOARD),
				new ComparableStack(ModItems.wire_platinum, 16),
				new ComparableStack(ModItems.ingot_peek, 2));
	}

	/**
	 * 1~3 级并行升级（正常模式：装配机，耗时与耗电均为同级超速传动的 1.5 倍）。
	 */
	public static void addParallelUpgradeAssemblyRecipes() {
		if(com.hbm.config.GeneralConfig.enable528) return;
		if(ModItems.upgrade_parallel_1 == null || ModItems.upgrade_parallel_2 == null || ModItems.upgrade_parallel_3 == null) return;

		if(!hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.ass.parallel1")) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.ass.parallel1")
				.setup(300, 150)
				.outputItems(new ItemStack(ModItems.upgrade_parallel_1, 1))
				.inputItems(
					new ComparableStack(com.hbm.items.ModItems.upgrade_speed_3, 1),
					new ComparableStack(com.hbm.items.ModItems.upgrade_effect_3, 1),
					new ComparableStack(ModItems.ingot_peek, 16),
					new ComparableStack(ModItems.wire_platinum, 32),
					new ComparableStack(com.hbm.items.ModItems.circuit, 4, com.hbm.items.machine.ItemCircuit.EnumCircuitType.BISMOID)));
		}

		if(!hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.ass.parallel2")) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.ass.parallel2")
				.setup(900, 150)
				.outputItems(new ItemStack(ModItems.upgrade_parallel_2, 1))
				.inputItems(
					new ComparableStack(ModItems.upgrade_parallel_1, 1),
					new ComparableStack(com.hbm.items.ModItems.upgrade_speed_3, 1),
					new ComparableStack(com.hbm.items.ModItems.upgrade_effect_3, 1),
					new ComparableStack(ModItems.ingot_peek, 16),
					new ComparableStack(com.hbm.items.ModItems.ingot_combine_steel, 16),
					new ComparableStack(com.hbm.items.ModItems.circuit, 16, com.hbm.items.machine.ItemCircuit.EnumCircuitType.CAPACITOR_BOARD)));
		}

		if(!hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.ass.parallel3")) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.ass.parallel3")
				.setup(1_800, 150)
				.outputItems(new ItemStack(ModItems.upgrade_parallel_3, 1))
				.inputItems(
					new ComparableStack(ModItems.upgrade_parallel_2, 1),
					new ComparableStack(com.hbm.items.ModItems.upgrade_speed_3, 1),
					new ComparableStack(com.hbm.items.ModItems.upgrade_effect_3, 1),
					new ComparableStack(com.hbm.items.ModItems.ingot_bscco, 8),
					new ComparableStack(ModItems.ingot_erbium, 16),
					new ComparableStack(ModItems.ingot_helium, 16)));
		}
	}

	/**
	 * 1~3 级并行升级（528 模式：精密装配机，耗时与耗电为同级超速传动的 1.5 倍；
	 * 损坏概率 1~3 级分别为 25% / 50% / 75%，废品回收走 registerPair，回收率与超速传动一致）。
	 */
	public static void addParallelUpgradePrecAssRecipes() {
		if(!com.hbm.config.GeneralConfig.enable528) return;
		if(ModItems.upgrade_parallel_1 == null || ModItems.upgrade_parallel_2 == null || ModItems.upgrade_parallel_3 == null) return;

		com.hbm.inventory.recipes.PrecAssRecipes table = com.hbm.inventory.recipes.PrecAssRecipes.INSTANCE;
		int reclaim = com.hbm.config.GeneralConfig.enableExpensiveMode ? 50 : 75;

		if(!table.recipeNameMap.containsKey("makentmgreatagain.precass.parallel1")) {
			table.registerPair(new GenericRecipe("makentmgreatagain.precass.parallel1")
				.setup(300, 1_500)
				.inputItems(
					new ComparableStack(com.hbm.items.ModItems.upgrade_speed_3, 1),
					new ComparableStack(com.hbm.items.ModItems.upgrade_effect_3, 1),
					new ComparableStack(ModItems.ingot_peek, 16),
					new ComparableStack(ModItems.wire_platinum, 32),
					new ComparableStack(com.hbm.items.ModItems.circuit, 4, com.hbm.items.machine.ItemCircuit.EnumCircuitType.BISMOID)),
				new ItemStack(ModItems.upgrade_parallel_1), 75, reclaim);
		}

		if(!table.recipeNameMap.containsKey("makentmgreatagain.precass.parallel2")) {
			table.registerPair(new GenericRecipe("makentmgreatagain.precass.parallel2")
				.setup(900, 7_500)
				.inputItems(
					new ComparableStack(ModItems.upgrade_parallel_1, 1),
					new ComparableStack(com.hbm.items.ModItems.upgrade_speed_3, 1),
					new ComparableStack(com.hbm.items.ModItems.upgrade_effect_3, 1),
					new ComparableStack(ModItems.ingot_peek, 16),
					new ComparableStack(com.hbm.items.ModItems.ingot_combine_steel, 16),
					new ComparableStack(com.hbm.items.ModItems.circuit, 16, com.hbm.items.machine.ItemCircuit.EnumCircuitType.CAPACITOR_BOARD)),
				new ItemStack(ModItems.upgrade_parallel_2), 50, reclaim);
		}

		if(!table.recipeNameMap.containsKey("makentmgreatagain.precass.parallel3")) {
			table.registerPair(new GenericRecipe("makentmgreatagain.precass.parallel3")
				.setup(1_800, 150_000)
				.inputItems(
					new ComparableStack(ModItems.upgrade_parallel_2, 1),
					new ComparableStack(com.hbm.items.ModItems.upgrade_speed_3, 1),
					new ComparableStack(com.hbm.items.ModItems.upgrade_effect_3, 1),
					new ComparableStack(com.hbm.items.ModItems.ingot_bscco, 8),
					new ComparableStack(ModItems.ingot_erbium, 16),
					new ComparableStack(ModItems.ingot_helium, 16)),
				new ItemStack(ModItems.upgrade_parallel_3), 25, reclaim);
		}
	}

	// =====================================================================================
	//  超重核废混液 → 六氟化Tc-388 → Tc-388 粉/锭/靶丸 多用途终局核化工产线
	// =====================================================================================

	/** 化工厂：超重核废混液萃取 / 终局裂解 / 六氟化Tc-388 & Tc-388 粉多用途合成 */
	public static void addTc388ChemicalRecipes() {
		FluidType waste = addonFluid(ModFluids.TRANSURANIC_WASTE_MIX);
		FluidType tcf6  = addonFluid(ModFluids.TC388_HEXAFLUORIDE);
		FluidType hf    = addonFluid(ModFluids.HYDROFLUORIC_ACID);
		if(waste == Fluids.NONE || tcf6 == Fluids.NONE) return;
		FluidType acid = (hf != Fluids.NONE) ? hf : Fluids.PEROXIDE;

		// 路 1：超重核废混液 + 氢氟酸 → 六氟化Tc-388 + 钋-210 粉 + 铋粒
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.tc388_extract")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.tc388_extract")
				.setup(200, 50_000)
				.inputFluids(new FluidStack(waste, 4_000), new FluidStack(acid, 2_000))
				.outputFluids(new FluidStack(tcf6, 1_000))
				.outputItems(
					new ItemStack(com.hbm.items.ModItems.powder_polonium, 1),
					new ItemStack(com.hbm.items.ModItems.nugget_bismuth, 2)));
		}

		// 路 2：超重核废混液 + 过氧化氢 → 狱火碎片 + 砹粉 + 少量六氟化Tx-388（不含 DNT）
		if(!hasGenericRecipe(ChemicalPlantRecipes.INSTANCE, "makentmgreatagain.chem.tc388_crack")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.tc388_crack")
				.setup(300, 100_000)
				.inputFluids(new FluidStack(waste, 8_000), new FluidStack(Fluids.PEROXIDE, 2_000))
				.outputFluids(new FluidStack(tcf6, 500))
				.outputItems(
					new ItemStack(com.hbm.items.ModItems.egg_balefire_shard, 1),
					new ItemStack(com.hbm.items.ModItems.powder_astatine, 2)));
		}
	}

	/** 热解炉：六氟化Tc-388 + 锂粉高温还原 → Tc-388 粉 ×2 */
	public static void addTc388PyroRecipe() {
		FluidType tcf6 = addonFluid(ModFluids.TC388_HEXAFLUORIDE);
		if(tcf6 == Fluids.NONE || ModItems.powder_tc388 == null) return;
		for(PyroOvenRecipes.PyroOvenRecipe rec : PyroOvenRecipes.recipes) {
			if(rec.outputItem != null && rec.outputItem.getItem() == ModItems.powder_tc388) return;
		}
		CompatRecipeRegistry.registerPyro(
			new FluidStack(tcf6, 2_000),
			new ComparableStack(com.hbm.items.ModItems.powder_lithium, 4),
			null,
			new ItemStack(ModItems.powder_tc388, 2),
			240);
	}

	/** 结晶器：铋粒晶种 + 六氟化Tc-388 → Tc-388 粉 */
	public static void addTc388CrystallizerRecipe() {
		FluidType tcf6 = addonFluid(ModFluids.TC388_HEXAFLUORIDE);
		if(tcf6 == Fluids.NONE || ModItems.powder_tc388 == null) return;
		CrystallizerRecipes.CrystallizerRecipe recipe =
			new CrystallizerRecipes.CrystallizerRecipe(new ItemStack(ModItems.powder_tc388, 1), 200);
		CrystallizerRecipes.registerRecipe(
			new ComparableStack(com.hbm.items.ModItems.nugget_bismuth),
			recipe,
			new FluidStack(tcf6, 1_000));
	}

	/** 电弧炉：Tc-388 粉 → Tc-388 锭 */
	public static void addTc388ArcRecipe() {
		if(ModItems.powder_tc388 == null || ModItems.ingot_tc388 == null) return;
		ArcFurnaceRecipes.register(
			new ComparableStack(ModItems.powder_tc388),
			new ArcFurnaceRecipes.ArcFurnaceRecipe().solid(new ItemStack(ModItems.ingot_tc388)));
	}

	/** 粒子加速器：Tc-388 粉增产快子胶囊（1→4）与暗物质胶囊（1→2） */
	public static void addTc388ParticleAcceleratorRecipes() {
		if(ModItems.powder_tc388 == null || ModItems.tachyon_capsule == null) return;
		boolean hasTachyonBoost = false;
		boolean hasDarkBoost = false;
		for(ParticleAcceleratorRecipe r : ParticleAcceleratorRecipes.recipes) {
			if(r == null || r.input1 == null) continue;
			if(r.input1.matchesRecipe(new ItemStack(ModItems.powder_tc388), true)) {
				if(r.output1 != null && r.output1.getItem() == ModItems.tachyon_capsule) hasTachyonBoost = true;
				if(r.output1 != null && r.output1.getItem() == com.hbm.items.ModItems.particle_dark) hasDarkBoost = true;
			}
		}
		if(!hasTachyonBoost) {
			ParticleAcceleratorRecipes.recipes.add(new ParticleAcceleratorRecipe(
				new ComparableStack(ModItems.powder_tc388),
				new ComparableStack(com.hbm.items.ModItems.particle_tachyon),
				45000,
				new ItemStack(ModItems.tachyon_capsule, 4),
				null
			));
		}
		if(!hasDarkBoost) {
			ParticleAcceleratorRecipes.recipes.add(new ParticleAcceleratorRecipe(
				new ComparableStack(ModItems.powder_tc388),
				new ComparableStack(com.hbm.items.ModItems.particle_empty),
				75000,
				new ItemStack(com.hbm.items.ModItems.particle_dark, 2),
				null
			));
		}
	}

	/**
	 * 工作台无序合成：全部 12 种附属 RTG 靶丸（对标原版 MineralRecipes，亲民造价）
	 * 以及 12 种附属枯竭靶丸的无序拆解（退回铁板外壳 + 产出主核素；送进离心机/大型离心机可提取更丰富的副产）。
	 */
	public static void addAddonRTGPelletCraftingRecipes() {
		// ---- 8 种 RTG 靶丸工作台无序合成（均只需 1 块铁板 + 1~2 个对应核素原料） ----
		addShapelessRTG(ModItems.pellet_tc388, ModItems.ingot_tc388, ModItems.ingot_tc388);
		addShapelessRTG(ModItems.pellet_rtg_u233, com.hbm.items.ModItems.ingot_u233, com.hbm.items.ModItems.ingot_u233);
		addShapelessRTG(ModItems.pellet_rtg_u235, com.hbm.items.ModItems.ingot_u235, com.hbm.items.ModItems.ingot_u235);
		addShapelessRTG(ModItems.pellet_rtg_pu239, com.hbm.items.ModItems.ingot_pu239, com.hbm.items.ModItems.ingot_pu239);
		addShapelessRTG(ModItems.pellet_rtg_pu241, com.hbm.items.ModItems.ingot_pu241, com.hbm.items.ModItems.ingot_pu241);
		addShapelessRTG(ModItems.pellet_rtg_am242, com.hbm.items.ModItems.ingot_am242, com.hbm.items.ModItems.ingot_am242);
		addShapelessRTG(ModItems.pellet_rtg_sa327, com.hbm.items.ModItems.ingot_solinium);
		addShapelessRTG(ModItems.pellet_rtg_balefire, com.hbm.items.ModItems.egg_balefire_shard, com.hbm.items.ModItems.egg_balefire_shard);

		// ---- 8 种枯竭靶丸工作台无序拆解（退回铁板外壳，NEI 立即可查） ----
		if(ModItems.pellet_rtg_depleted_addon == null) return;
		Item dep = ModItems.pellet_rtg_depleted_addon;
		GameRegistry.addShapelessRecipe(new ItemStack(com.hbm.items.ModItems.ingot_actinium, 1),
			new Object[] { new ItemStack(dep, 1, com.makentmgreatagain.items.ItemAddonRTGPelletDepleted.META_TC388) });
		GameRegistry.addShapelessRecipe(new ItemStack(com.hbm.items.ModItems.powder_actinium, 1),
			new Object[] { new ItemStack(dep, 1, com.makentmgreatagain.items.ItemAddonRTGPelletDepleted.META_U233) });
		GameRegistry.addShapelessRecipe(new ItemStack(com.hbm.items.ModItems.powder_actinium, 2),
			new Object[] { new ItemStack(dep, 1, com.makentmgreatagain.items.ItemAddonRTGPelletDepleted.META_U235) });
		GameRegistry.addShapelessRecipe(new ItemStack(com.hbm.items.ModItems.nugget_u235, 3),
			new Object[] { new ItemStack(dep, 1, com.makentmgreatagain.items.ItemAddonRTGPelletDepleted.META_PU239) });
		GameRegistry.addShapelessRecipe(new ItemStack(com.hbm.items.ModItems.nugget_am241, 3),
			new Object[] { new ItemStack(dep, 1, com.makentmgreatagain.items.ItemAddonRTGPelletDepleted.META_PU241) });
		GameRegistry.addShapelessRecipe(new ItemStack(com.hbm.items.ModItems.nugget_pu238, 4),
			new Object[] { new ItemStack(dep, 1, com.makentmgreatagain.items.ItemAddonRTGPelletDepleted.META_AM242) });
		GameRegistry.addShapelessRecipe(new ItemStack(com.hbm.items.ModItems.powder_astatine, 2),
			new Object[] { new ItemStack(dep, 1, com.makentmgreatagain.items.ItemAddonRTGPelletDepleted.META_SA327) });
		GameRegistry.addShapelessRecipe(new ItemStack(com.hbm.items.ModItems.powder_astatine, 3),
			new Object[] { new ItemStack(dep, 1, com.makentmgreatagain.items.ItemAddonRTGPelletDepleted.META_BALEFIRE) });
	}

	private static void addShapelessRTG(Item outPellet, Object... mainInputs) {
		if(outPellet == null) return;
		Object[] ingredients = new Object[mainInputs.length + 1];
		System.arraycopy(mainInputs, 0, ingredients, 0, mainInputs.length);
		ingredients[mainInputs.length] = IRON.plate();
		GameRegistry.addRecipe(new ShapelessOreRecipe(new ItemStack(outPellet, 1), ingredients));
	}

	/**
	 * 高级自动工作台工作台有序合成：
	 * ABA / CGC / ABA（A=铸造钨板，B=集成电路板，C=Desh马达，G=自动工作台）。
	 */
	public static void addAdvancedAutocrafterRecipe() {
		if(ModBlocks.machine_advanced_autocrafter == null) return;
		GameRegistry.addRecipe(new ShapedOreRecipe(
			new ItemStack(ModBlocks.machine_advanced_autocrafter, 1),
			"ABA",
			"CGC",
			"ABA",
			'A', new ItemStack(com.hbm.items.ModItems.plate_cast, 1, Mats.MAT_TUNGSTEN.id),
			'B', new ItemStack(com.hbm.items.ModItems.circuit, 1, EnumCircuitType.BASIC.ordinal()),
			'C', com.hbm.items.ModItems.motor_desh,
			'G', com.hbm.blocks.ModBlocks.machine_autocrafter
		));
	}

	/**
	 * 铂马达工作台有序合成（参考原版铋马达 BCB / SDS / BCB）：
	 * B = 铂粒 (nuggetPlatinum)，C = 致密磁化钨线 (MAGTUNG.wireDense())，
	 * S = 铸造土星板 (BIGMT.plateCast())，D = BSCCO锭 (BSCCO.ingot())。
	 */
	public static void addPlatinumMotorRecipe() {
		if(ModItems.motor_platinum == null) return;
		GameRegistry.addRecipe(new ShapedOreRecipe(
			new ItemStack(ModItems.motor_platinum, 1),
			"BCB",
			"SDS",
			"BCB",
			'B', "nuggetMngaPlatinum",
			'C', MAGTUNG.wireDense(),
			'S', com.hbm.inventory.OreDictManager.BIGMT.plateCast(),
			'D', BSCCO.ingot()
		));
	}

	/**
	 * 核材料风味特色食物与一次性核加热自热火锅配方：
	 * 野火华夫饼 / 野火汉堡 / 凝聚态中子素压缩饼干 / 恶魔核心马卡龙 / 核加热自热火锅。
	 */
	public static void addNuclearFoodRecipes() {
		if(ModItems.balefire_waffle != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
				new ItemStack(ModItems.balefire_waffle, 1),
				"WEW",
				"MPM",
				"WEW",
				'W', Items.wheat,
				'E', Items.egg,
				'M', Items.milk_bucket,
				'P', com.hbm.items.ModItems.egg_balefire
			));
			GameRegistry.addShapelessRecipe(new ItemStack(ModItems.balefire_waffle, 1),
				com.hbm.items.ModItems.bomb_waffle, com.hbm.items.ModItems.egg_balefire_shard);
		}
		if(ModItems.balefire_burger != null) {
			GameRegistry.addShapelessRecipe(new ItemStack(ModItems.balefire_burger, 1),
				Items.bread, Items.cooked_beef, com.hbm.items.ModItems.cheese, com.hbm.items.ModItems.balefire_scrambled);
			GameRegistry.addShapelessRecipe(new ItemStack(ModItems.balefire_burger, 1),
				Items.bread, Items.cooked_beef, com.hbm.items.ModItems.cheese, com.hbm.items.ModItems.egg_balefire_shard);
		}
		if(ModItems.neutronium_hardtack != null && ModItems.ingot_condensed_neutronium != null) {
			GameRegistry.addShapelessRecipe(new ItemStack(ModItems.neutronium_hardtack, 2),
				ModItems.ingot_condensed_neutronium, Items.bread, Items.bread, Items.sugar);
		}
		if(ModItems.demon_core_macaron != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
				new ItemStack(ModItems.demon_core_macaron, 2),
				" C ",
				"SPS",
				" C ",
				'C', Items.cookie,
				'S', Items.sugar,
				'P', com.hbm.inventory.OreDictManager.PU239.nugget()
			));
			GameRegistry.addShapelessRecipe(new ItemStack(ModItems.demon_core_macaron, 4),
				Items.cookie, Items.cookie, Items.sugar, com.hbm.items.ModItems.demon_core_open);
		}
		if(ModBlocks.nuclear_hotpot != null) {
			GameRegistry.addRecipe(new ShapedOreRecipe(
				new ItemStack(ModBlocks.nuclear_hotpot, 1),
				"MPV",
				"ABA",
				" U ",
				'M', Items.beef,
				'P', Items.potato,
				'V', Items.carrot,
				'A', com.hbm.inventory.OreDictManager.AL.plate(),
				'B', Items.bowl,
				'U', com.hbm.inventory.OreDictManager.U235.nugget()
			));
			GameRegistry.addRecipe(new ShapedOreRecipe(
				new ItemStack(ModBlocks.nuclear_hotpot, 1),
				"MPV",
				"ABA",
				" U ",
				'M', Items.porkchop,
				'P', Items.potato,
				'V', Items.carrot,
				'A', com.hbm.inventory.OreDictManager.AL.plate(),
				'B', Items.bowl,
				'U', com.hbm.inventory.OreDictManager.U235.nugget()
			));
		}
	}

	/** 6 种原版木板藏酒柜工作台合成（PPP / S S / PPP -> 2 个）。 */
	public static void addWineCabinetRecipes() {
		net.minecraft.block.Block[] cabs = new net.minecraft.block.Block[] {
			ModBlocks.wine_cabinet_oak,
			ModBlocks.wine_cabinet_spruce,
			ModBlocks.wine_cabinet_birch,
			ModBlocks.wine_cabinet_jungle,
			ModBlocks.wine_cabinet_acacia,
			ModBlocks.wine_cabinet_dark_oak
		};
		for(int i = 0; i < cabs.length; i++) {
			if(cabs[i] == null) continue;
			GameRegistry.addShapedRecipe(
				new ItemStack(cabs[i], 2),
				"PPP",
				"S S",
				"PPP",
				'P', new ItemStack(Blocks.planks, 1, i),
				'S', Items.stick
			);
		}
	}

	/** 离心机 + 大型离心机：12 种附属枯竭 RTG 靶丸深度拆解提取（可提取 锕-227、铯、砹、铋、钋、双中子素等高价值产物） */
	public static void addDepletedRTGPelletCentrifugeRecipes() {
		if(ModItems.pellet_rtg_depleted_addon == null) return;
		Item dep = ModItems.pellet_rtg_depleted_addon;

		// 0: 枯竭 Tx-388 → 锕-227锭 + 砹粉×2 + 铯粉×2 + 钋-210粉×2（不含 DNT）
		putDepletedCentrifuge(dep, com.makentmgreatagain.items.ItemAddonRTGPelletDepleted.META_TC388, new ItemStack[] {
			new ItemStack(com.hbm.items.ModItems.ingot_actinium, 1),
			new ItemStack(com.hbm.items.ModItems.powder_astatine, 2),
			new ItemStack(com.hbm.items.ModItems.powder_caesium, 2),
			new ItemStack(com.hbm.items.ModItems.powder_polonium, 2)
		});
		// 1: 枯竭 铀-233 → 锕-227粉 + 铋粒×3 + 铁板 + 钍-232粒×12
		putDepletedCentrifuge(dep, com.makentmgreatagain.items.ItemAddonRTGPelletDepleted.META_U233, new ItemStack[] {
			new ItemStack(com.hbm.items.ModItems.powder_actinium, 1),
			new ItemStack(com.hbm.items.ModItems.nugget_bismuth, 3),
			new ItemStack(com.hbm.items.ModItems.plate_iron, 1),
			new ItemStack(com.hbm.items.ModItems.nugget_th232, 12)
		});
		// 4: 枯竭 铀-235（锕系母核）→ 锕-227粉×2 + 铯-137粉 + 铁板 + 小撮锕粉
		putDepletedCentrifuge(dep, com.makentmgreatagain.items.ItemAddonRTGPelletDepleted.META_U235, new ItemStack[] {
			new ItemStack(com.hbm.items.ModItems.powder_actinium, 2),
			new ItemStack(com.hbm.items.ModItems.powder_cs137, 1),
			new ItemStack(com.hbm.items.ModItems.plate_iron, 1),
			new ItemStack(com.hbm.items.ModItems.powder_actinium_tiny, 2)
		});
		// 5: 枯竭 钚-239 → 铀-235粒×3 + 锕-227粉 + 铁板 + 铋粒×2
		putDepletedCentrifuge(dep, com.makentmgreatagain.items.ItemAddonRTGPelletDepleted.META_PU239, new ItemStack[] {
			new ItemStack(com.hbm.items.ModItems.nugget_u235, 3),
			new ItemStack(com.hbm.items.ModItems.powder_actinium, 1),
			new ItemStack(com.hbm.items.ModItems.plate_iron, 1),
			new ItemStack(com.hbm.items.ModItems.nugget_bismuth, 2)
		});
		// 6: 枯竭 钚-241 → 镅-241粒×3 + 镎粒×3 + 铯粉 + 铁板
		putDepletedCentrifuge(dep, com.makentmgreatagain.items.ItemAddonRTGPelletDepleted.META_PU241, new ItemStack[] {
			new ItemStack(com.hbm.items.ModItems.nugget_am241, 3),
			new ItemStack(com.hbm.items.ModItems.nugget_neptunium, 3),
			new ItemStack(com.hbm.items.ModItems.powder_caesium, 1),
			new ItemStack(com.hbm.items.ModItems.plate_iron, 1)
		});
		// 7: 枯竭 镅-242 → 钚-238粒×4 + 铯-137粉 + 锕-227粉 + 铁板
		putDepletedCentrifuge(dep, com.makentmgreatagain.items.ItemAddonRTGPelletDepleted.META_AM242, new ItemStack[] {
			new ItemStack(com.hbm.items.ModItems.nugget_pu238, 4),
			new ItemStack(com.hbm.items.ModItems.powder_cs137, 1),
			new ItemStack(com.hbm.items.ModItems.powder_actinium, 1),
			new ItemStack(com.hbm.items.ModItems.plate_iron, 1)
		});
		// 6: 枯竭 Sa-327 → 砹粉×2 + 锕-227锭 + Sa-327粒×8 + 铁板
		putDepletedCentrifuge(dep, com.makentmgreatagain.items.ItemAddonRTGPelletDepleted.META_SA327, new ItemStack[] {
			new ItemStack(com.hbm.items.ModItems.powder_astatine, 2),
			new ItemStack(com.hbm.items.ModItems.ingot_actinium, 1),
			new ItemStack(com.hbm.items.ModItems.nugget_solinium, 8),
			new ItemStack(com.hbm.items.ModItems.plate_iron, 1)
		});
		// 7: 枯竭 野火 → 砹粉×3 + 钋-210粉×2 + 锕-227锭 + 野火蛋碎片×3
		putDepletedCentrifuge(dep, com.makentmgreatagain.items.ItemAddonRTGPelletDepleted.META_BALEFIRE, new ItemStack[] {
			new ItemStack(com.hbm.items.ModItems.powder_astatine, 3),
			new ItemStack(com.hbm.items.ModItems.powder_polonium, 2),
			new ItemStack(com.hbm.items.ModItems.ingot_actinium, 1),
			new ItemStack(com.hbm.items.ModItems.egg_balefire_shard, 3)
		});
	}

	private static void putDepletedCentrifuge(Item dep, int meta, ItemStack[] outputs) {
		ComparableStack key = new ComparableStack(dep, 1, meta);
		if(!CentrifugeRecipes.recipes.containsKey(key)) {
			CentrifugeRecipes.recipes.put(key, outputs);
		}
	}

	/** 离心机 + 大型离心机：1 朱砂晶体 → 6 红石 + 4 朱砂 + 2 一滴水银（全存档全局生效） */
	public static void addCinnabarCrystalCentrifugeRecipe() {
		if(com.hbm.items.ModItems.crystal_cinnebar == null) return;
		ComparableStack key = new ComparableStack(com.hbm.items.ModItems.crystal_cinnebar);
		if(!CentrifugeRecipes.recipes.containsKey(key)) {
			CentrifugeRecipes.recipes.put(key, new ItemStack[] {
				new ItemStack(Items.redstone, 3),
				new ItemStack(Items.redstone, 3),
				new ItemStack(com.hbm.items.ModItems.cinnebar, 4),
				new ItemStack(com.hbm.items.ModItems.ingot_mercury, 2)
			});
		}
	}

	/** 欧罗巴核海水与无水馏分电解：酸腐核海水 → 液氮 + 氯气 + 硫；硫酰氯 → 二氧化硫 + 氯气；氟磺酸 → 氢氟酸 + 硫酸。 */
	public static void addEuropaSeawaterElectrolyserRecipes() {
		FluidType acidSea = addonFluid(ModFluids.ACID_NUCLEAR_SEAWATER);
		FluidType nitrogen = addonFluid(ModFluids.NITROGEN);
		if(acidSea != Fluids.NONE && nitrogen != Fluids.NONE && !ElectrolyserFluidRecipes.recipes.containsKey(acidSea)) {
			ElectrolyserFluidRecipes.recipes.put(acidSea, new ElectrolyserFluidRecipes.ElectrolysisRecipe(
					1_000,
					new FluidStack(nitrogen, 100),
					new FluidStack(Fluids.CHLORINE, 250),
					60,
					new ItemStack(com.hbm.items.ModItems.sulfur, 1)));
		}

		FluidType so2cl2 = addonFluid(ModFluids.SULFURYL_CHLORIDE);
		FluidType so2 = addonFluid(ModFluids.SULFUR_DIOXIDE);
		if(so2cl2 != Fluids.NONE && so2 != Fluids.NONE && !ElectrolyserFluidRecipes.recipes.containsKey(so2cl2)) {
			ElectrolyserFluidRecipes.recipes.put(so2cl2, new ElectrolyserFluidRecipes.ElectrolysisRecipe(
					1_000,
					new FluidStack(so2, 500),
					new FluidStack(Fluids.CHLORINE, 500),
					40));
		}

		FluidType hso3f = addonFluid(ModFluids.FLUOROSULFURIC_ACID);
		FluidType hf = addonFluid(ModFluids.HYDROFLUORIC_ACID);
		if(hso3f != Fluids.NONE && hf != Fluids.NONE && !ElectrolyserFluidRecipes.recipes.containsKey(hso3f)) {
			ElectrolyserFluidRecipes.recipes.put(hso3f, new ElectrolyserFluidRecipes.ElectrolysisRecipe(
					1_000,
					new FluidStack(hf, 500),
					new FluidStack(Fluids.SULFURIC_ACID, 500),
					40));
		}
	}

	/**
	 * 欧罗巴酸雨两步分馏塔（100 mB 基准，酸雨分相后分别得到硫酸/汞、氢氟酸/盐酸）：
	 * <ul>
	 *   <li>第一步：100 mB 欧罗巴酸雨 → 35 mB 含汞硫混酸 + 45 mB 氟氯混酸</li>
	 *   <li>第二步A：100 mB 含汞硫混酸 → 78 mB 硫酸 + 22 mB 汞</li>
	 *   <li>第二步B：100 mB 氟氯混酸 → 55 mB 氢氟酸 + 45 mB 盐酸</li>
	 * </ul>
	 */
	public static void addEuropaAcidRainFractionRecipes() {
		FluidType acidRain = addonFluid(ModFluids.ACID_RAIN);
		FluidType heavy = addonFluid(ModFluids.ACID_RAIN_HEAVY);
		FluidType halide = addonFluid(ModFluids.ACID_RAIN_HALIDE);
		FluidType hf = addonFluid(ModFluids.HYDROFLUORIC_ACID);
		FluidType hcl = HBMCompat.hcl();
		if(acidRain == Fluids.NONE || heavy == Fluids.NONE || halide == Fluids.NONE) return;

		if(!FractionRecipes.fractions.containsKey(acidRain)) {
			FractionRecipes.fractions.put(acidRain,
				new Pair<FluidStack, FluidStack>(new FluidStack(heavy, 35), new FluidStack(halide, 45)));
		}
		if(!FractionRecipes.fractions.containsKey(heavy)) {
			FractionRecipes.fractions.put(heavy,
				new Pair<FluidStack, FluidStack>(new FluidStack(Fluids.SULFURIC_ACID, 78), new FluidStack(Fluids.MERCURY, 22)));
		}
		if(hf != Fluids.NONE && hcl != null && hcl != Fluids.NONE && !FractionRecipes.fractions.containsKey(halide)) {
			FractionRecipes.fractions.put(halide,
				new Pair<FluidStack, FluidStack>(new FluidStack(hf, 55), new FluidStack(hcl, 45)));
		}
	}

	/**
	 * 欧罗巴酸雨两步电解机（1000 mB 基准，更高流体产率 + 固体副产增产，与分馏塔共享中间流体可自由混搭）：
	 * <ul>
	 *   <li>第一步：1000 mB 欧罗巴酸雨 → 450 mB 含汞硫混酸 + 550 mB 氟氯混酸 + 1 硫磺 + 1 萤石</li>
	 *   <li>第二步A：1000 mB 含汞硫混酸 → 880 mB 硫酸 + 270 mB 汞 + 2 硫磺 + 1 一滴水银</li>
	 *   <li>第二步B：1000 mB 氟氯混酸 → 640 mB 氢氟酸 + 510 mB 盐酸 + 1 萤石 + 1 硅晶</li>
	 * </ul>
	 */
	public static void addEuropaAcidRainElectrolyserRecipes() {
		FluidType acidRain = addonFluid(ModFluids.ACID_RAIN);
		FluidType heavy = addonFluid(ModFluids.ACID_RAIN_HEAVY);
		FluidType halide = addonFluid(ModFluids.ACID_RAIN_HALIDE);
		FluidType hf = addonFluid(ModFluids.HYDROFLUORIC_ACID);
		FluidType hcl = HBMCompat.hcl();
		if(acidRain == Fluids.NONE || heavy == Fluids.NONE || halide == Fluids.NONE) return;

		if(!ElectrolyserFluidRecipes.recipes.containsKey(acidRain)) {
			ElectrolyserFluidRecipes.recipes.put(acidRain, new ElectrolyserFluidRecipes.ElectrolysisRecipe(
					1_000,
					new FluidStack(heavy, 450),
					new FluidStack(halide, 550),
					40,
					new ItemStack(com.hbm.items.ModItems.sulfur, 1),
					new ItemStack(com.hbm.items.ModItems.fluorite, 1)));
		}
		if(!ElectrolyserFluidRecipes.recipes.containsKey(heavy)) {
			ElectrolyserFluidRecipes.recipes.put(heavy, new ElectrolyserFluidRecipes.ElectrolysisRecipe(
					1_000,
					new FluidStack(Fluids.SULFURIC_ACID, 880),
					new FluidStack(Fluids.MERCURY, 270),
					40,
					new ItemStack(com.hbm.items.ModItems.sulfur, 2),
					new ItemStack(com.hbm.items.ModItems.ingot_mercury, 1)));
		}
		if(hf != Fluids.NONE && hcl != null && hcl != Fluids.NONE && !ElectrolyserFluidRecipes.recipes.containsKey(halide)) {
			ElectrolyserFluidRecipes.recipes.put(halide, new ElectrolyserFluidRecipes.ElectrolysisRecipe(
					1_000,
					new FluidStack(hf, 640),
					new FluidStack(hcl, 510),
					40,
					new ItemStack(com.hbm.items.ModItems.fluorite, 1),
					new ItemStack(com.hbm.items.ModItems.nugget_silicon, 1)));
		}
	}

	/** 欧罗巴核海水及馏分化工厂：液氮制氨（对齐航天版 chem.ammonia）；氟磺酸拆解制氢氟酸+硫酸；六氯乙硅烷氢还原制 6 硅晶 + 1000 mB 氯气。 */
	public static void addEuropaSeawaterChemRecipes() {
		FluidType nitrogen = addonFluid(ModFluids.NITROGEN);
		FluidType ammonia = addonFluid(ModFluids.AMMONIA);
		if(nitrogen != Fluids.NONE && ammonia != Fluids.NONE
				&& !hasChemRecipe("chem.ammonia")
				&& !hasChemRecipe("makentmgreatagain.europa.ammonia_nitrogen")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.europa.ammonia_nitrogen")
					.setup(50, 100)
					.inputFluids(
							new FluidStack(nitrogen, 600),
							new FluidStack(Fluids.WATER, 1_000))
					.outputFluids(new FluidStack(ammonia, 800)));
		}

		FluidType hso3f = addonFluid(ModFluids.FLUOROSULFURIC_ACID);
		FluidType hf = addonFluid(ModFluids.HYDROFLUORIC_ACID);
		if(hso3f != Fluids.NONE && hf != Fluids.NONE && !hasChemRecipe("makentmgreatagain.europa.fluorosulfuric_split")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.europa.fluorosulfuric_split")
					.setupNamed(80, 200)
					.setIcon(com.hbm.items.ModItems.fluid_icon, hf.getID())
					.inputFluids(new FluidStack(hso3f, 1_000))
					.outputFluids(
							new FluidStack(hf, 500),
							new FluidStack(Fluids.SULFURIC_ACID, 500)));
		}

		FluidType si2cl6 = addonFluid(ModFluids.HEXACHLORODISILANE);
		if(si2cl6 != Fluids.NONE && com.hbm.items.ModItems.ingot_silicon != null
				&& !hasChemRecipe("makentmgreatagain.europa.hexachlorodisilane_silicon")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.europa.hexachlorodisilane_silicon")
					.setupNamed(100, 250)
					.setIcon(com.hbm.items.ModItems.ingot_silicon)
					.inputFluids(
							new FluidStack(si2cl6, 1_000),
							new FluidStack(Fluids.HYDROGEN, 1_000))
					.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_silicon, 6))
					.outputFluids(new FluidStack(Fluids.CHLORINE, 1_000)));
		}
	}

	/**
	 * 全局化学制糖与合成皮革（化工厂；大型催化化工厂自动同步收录）。
	 * <ul>
	 *   <li>纤维素酸水解制糖：4 × 木屑 + 250 mB 水 + 100 mB 硫酸 → 2 × 糖</li>
	 *   <li>甲醛缩合制糖（Formose）：1 × 石灰石粉 + 500 mB 甲醇 + 250 mB 氧气 + 100 mB 碱液 → 3 × 糖 + 200 mB 水</li>
	 *   <li>合成皮革：完全对齐航天版 {@code chem.synleather}；若底层已注册 {@code chem.synleather} 则跳过，避免航天版出现双份配方。</li>
	 * </ul>
	 */
	public static void addSyntheticSugarAndLeatherRecipes() {
		if(com.hbm.items.ModItems.powder_sawdust != null && !hasChemRecipe("makentmgreatagain.chem.sugar_cellulose")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.sugar_cellulose")
					.setupNamed(100, 400L)
					.setIcon(Items.sugar)
					.inputItems(new ComparableStack(com.hbm.items.ModItems.powder_sawdust, 4))
					.inputFluids(
							new FluidStack(Fluids.WATER, 250),
							new FluidStack(Fluids.SULFURIC_ACID, 100))
					.outputItems(new ItemStack(Items.sugar, 2)));
		}

		FluidType methanol = addonFluid(ModFluids.METHANOL);
		if(methanol != Fluids.NONE && com.hbm.items.ModItems.powder_limestone != null
				&& !hasChemRecipe("makentmgreatagain.chem.sugar_formose")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.sugar_formose")
					.setupNamed(150, 800L)
					.setIcon(Items.sugar)
					.inputItems(new ComparableStack(com.hbm.items.ModItems.powder_limestone, 1))
					.inputFluids(
							new FluidStack(methanol, 500),
							new FluidStack(Fluids.OXYGEN, 250),
							new FluidStack(Fluids.LYE, 100))
					.outputItems(new ItemStack(Items.sugar, 3))
					.outputFluids(new FluidStack(Fluids.WATER, 200)));
		}

		// 仅在底层尚未提供 chem.synleather 时注册（航天版原生已有同名配方，跳过防重）
		if(!hasChemRecipe("chem.synleather")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("chem.synleather")
					.setupNamed(200, 500L)
					.inputFluids(new FluidStack(Fluids.PEROXIDE, 250, GeneralConfig.enable528PressurizedRecipes ? 1 : 0))
					.inputItems(new OreDictStack(ANY_PLASTIC.ingot()), new ComparableStack(Items.string, 4))
					.outputItems(new ItemStack(Items.leather)));
		}
	}

	/** 欧罗巴独占矿物粉碎机（全局注册）：蓝石棉矿 → 2 蓝石棉矿粉；烧绿石 → 2 烧绿石粉。 */
	public static void addEuropaExclusiveShredderRecipes() {
		boolean added = false;
		if(ModBlocks.ore_blue_asbestos != null && ModItems.powder_blue_asbestos != null) {
			ShredderRecipes.setRecipe(ModBlocks.ore_blue_asbestos, new ItemStack(ModItems.powder_blue_asbestos, 2));
			added = true;
		}
		if(ModBlocks.ore_pyrochlore != null && ModItems.powder_pyrochlore != null) {
			ShredderRecipes.setRecipe(ModBlocks.ore_pyrochlore, new ItemStack(ModItems.powder_pyrochlore, 2));
			added = true;
		}
		if(added) {
			ShredderRecipes.neiShredderRecipes = null;
		}
	}

	/**
	 * 欧罗巴独占矿物离心机（全局注册，大型离心机自动同步收录）：
	 * <ul>
	 *   <li>1 × 蓝石棉矿粉 → 1 × 石棉粉 + 1 × 青金石粉 + 1 × 方钠石</li>
	 *   <li>1 × 烧绿石粉 → 4 × 萤石粉 + 1 × 纯钽铁矿 + 1 × 钙粉</li>
	 * </ul>
	 */
	public static void addEuropaExclusiveCentrifugeRecipes() {
		if(ModItems.powder_blue_asbestos != null && com.hbm.items.ModItems.powder_asbestos != null
				&& com.hbm.items.ModItems.powder_lapis != null && com.hbm.items.ModItems.gem_sodalite != null) {
			ComparableStack blueKey = new ComparableStack(ModItems.powder_blue_asbestos);
			if(!CentrifugeRecipes.recipes.containsKey(blueKey)) {
				CentrifugeRecipes.recipes.put(blueKey, new ItemStack[] {
						new ItemStack(com.hbm.items.ModItems.powder_asbestos, 1),
						new ItemStack(com.hbm.items.ModItems.powder_lapis, 1),
						new ItemStack(com.hbm.items.ModItems.gem_sodalite, 1)
				});
			}
		}

		if(ModItems.powder_pyrochlore != null && com.hbm.items.ModItems.powder_coltan != null
				&& com.hbm.items.ModItems.powder_calcium != null) {
			ComparableStack pyroKey = new ComparableStack(ModItems.powder_pyrochlore);
			if(!CentrifugeRecipes.recipes.containsKey(pyroKey)) {
				CentrifugeRecipes.recipes.put(pyroKey, new ItemStack[] {
						new ItemStack(Items.glowstone_dust, 4),
						new ItemStack(com.hbm.items.ModItems.powder_coltan, 1),
						new ItemStack(com.hbm.items.ModItems.powder_calcium, 1)
				});
			}
		}
	}

	/**
	 * 欧罗巴独占矿物化工厂湿法高产路线（全局注册，大型催化化工厂自动同步收录）：
	 * <ul>
	 *   <li>蓝石棉矿粉碱洗：2 × 蓝石棉矿粉 + 250 mB 碱液 → 4 × 石棉粉 + 4 × 青金石粉</li>
	 *   <li>烧绿石粉硫酸浸出：2 × 烧绿石粉 + 500 mB 硫酸 → 4 × 萤石粉 + 2 × 纯钽铁矿 + 1 × 铌粉</li>
	 *   <li>烧绿石粉氢氟酸精炼：2 × 烧绿石粉 + 250 mB 氢氟酸 → 6 × 萤石粉 + 3 × 纯钽铁矿 + 1 × 铌粉</li>
	 * </ul>
	 */
	public static void addEuropaExclusiveChemicalRecipes() {
		if(ModItems.powder_blue_asbestos != null && com.hbm.items.ModItems.powder_asbestos != null
				&& com.hbm.items.ModItems.powder_lapis != null
				&& !hasChemRecipe("makentmgreatagain.chem.blue_asbestos_wash")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.blue_asbestos_wash")
					.setupNamed(100, 300L)
					.setIcon(com.hbm.items.ModItems.powder_lapis)
					.inputItems(new ComparableStack(ModItems.powder_blue_asbestos, 2))
					.inputFluids(new FluidStack(Fluids.LYE, 250))
					.outputItems(
							new ItemStack(com.hbm.items.ModItems.powder_asbestos, 4),
							new ItemStack(com.hbm.items.ModItems.powder_lapis, 4)));
		}

		if(ModItems.powder_pyrochlore != null && com.hbm.items.ModItems.powder_coltan != null
				&& com.hbm.items.ModItems.powder_niobium != null) {
			if(!hasChemRecipe("makentmgreatagain.chem.pyrochlore_sulfuric")) {
				RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.pyrochlore_sulfuric")
						.setupNamed(120, 400L)
						.setIcon(com.hbm.items.ModItems.powder_coltan)
						.inputItems(new ComparableStack(ModItems.powder_pyrochlore, 2))
						.inputFluids(new FluidStack(Fluids.SULFURIC_ACID, 500))
						.outputItems(
								new ItemStack(Items.glowstone_dust, 4),
								new ItemStack(com.hbm.items.ModItems.powder_coltan, 2),
								new ItemStack(com.hbm.items.ModItems.powder_niobium, 1)));
			}

			FluidType hf = addonFluid(ModFluids.HYDROFLUORIC_ACID);
			if(hf != Fluids.NONE && !hasChemRecipe("makentmgreatagain.chem.pyrochlore_hf")) {
				RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.pyrochlore_hf")
						.setupNamed(120, 600L)
						.setIcon(com.hbm.items.ModItems.powder_coltan)
						.inputItems(new ComparableStack(ModItems.powder_pyrochlore, 2))
						.inputFluids(new FluidStack(hf, 250))
						.outputItems(
								new ItemStack(Items.glowstone_dust, 6),
								new ItemStack(com.hbm.items.ModItems.powder_coltan, 3),
								new ItemStack(com.hbm.items.ModItems.powder_niobium, 1)));
			}
		}
	}

	/** 欧罗巴 7 种原生生物掉落物下游加工链（粉碎 / 离心 / 化工厂，定位为生态补充而非替代采矿）。 */
	public static void addEuropaWildlifeProcessingRecipes() {
		addEuropaWildlifeShredderRecipes();
		addEuropaWildlifeCentrifugeRecipes();
		addEuropaWildlifeChemicalRecipes();
	}

	/** 欧罗巴原生生物与原生植物粉碎机配方（供 EuropaContentRecipeRegistry 按表动态挂载）。 */
	public static void addEuropaWildlifeShredderRecipes() {
		boolean shredderChanged = false;
		// 1) 粉碎机
		if(ShredderRecipes.shredderRecipes != null) {
		if(ModItems.sulfur_mist_sac != null && com.hbm.items.ModItems.sulfur != null) {
			ShredderRecipes.setRecipe(ModItems.sulfur_mist_sac, new ItemStack(com.hbm.items.ModItems.sulfur, 1));
			shredderChanged = true;
		}
		if(ModItems.abyssal_eel_fang != null && com.hbm.items.ModItems.powder_quartz != null) {
			ShredderRecipes.setRecipe(ModItems.abyssal_eel_fang, new ItemStack(com.hbm.items.ModItems.powder_quartz, 1));
			shredderChanged = true;
		}
		if(ModItems.magma_iron_scale != null && com.hbm.items.ModItems.powder_iron != null) {
			ShredderRecipes.setRecipe(ModItems.magma_iron_scale, new ItemStack(com.hbm.items.ModItems.powder_iron, 1));
			shredderChanged = true;
		}
		if(ModItems.corro_crow_beak != null) {
			ShredderRecipes.setRecipe(ModItems.corro_crow_beak, new ItemStack(Items.dye, 1, 15));
			shredderChanged = true;
		}
		if(ModItems.centipede_chitin_plate != null && com.hbm.items.ModItems.powder_calcium != null) {
			ShredderRecipes.setRecipe(ModItems.centipede_chitin_plate, new ItemStack(com.hbm.items.ModItems.powder_calcium, 1));
			shredderChanged = true;
		}
		if(ModItems.phosphor_bone_cluster != null) {
			ShredderRecipes.setRecipe(ModItems.phosphor_bone_cluster, new ItemStack(Items.dye, 6, 15));
			shredderChanged = true;
		}
		if(ModItems.fluor_calcium_crust != null && com.hbm.items.ModItems.powder_calcium != null) {
			ShredderRecipes.setRecipe(ModItems.fluor_calcium_crust, new ItemStack(com.hbm.items.ModItems.powder_calcium, 5));
			shredderChanged = true;
		}
		if(ModItems.silica_carapace_plate != null && com.hbm.items.ModItems.ingot_silicon != null) {
			ShredderRecipes.setRecipe(ModItems.silica_carapace_plate, new ItemStack(com.hbm.items.ModItems.ingot_silicon, 2));
			shredderChanged = true;
		}
		if(ModItems.europa_whole_vent_chimera != null && com.hbm.items.ModItems.powder_iron != null) {
			ShredderRecipes.setRecipe(ModItems.europa_whole_vent_chimera, new ItemStack(com.hbm.items.ModItems.powder_iron, 3));
			shredderChanged = true;
		}
		// 欧罗巴原生植物粉碎
		if(ModItems.calcified_bone_reed != null && com.hbm.items.ModItems.powder_limestone != null) {
			ShredderRecipes.setRecipe(ModItems.calcified_bone_reed, new ItemStack(com.hbm.items.ModItems.powder_limestone, 1));
			shredderChanged = true;
		}
		if(ModBlocks.silica_thorn_fern != null && com.hbm.items.ModItems.powder_quartz != null) {
			ShredderRecipes.setRecipe(ModBlocks.silica_thorn_fern, new ItemStack(com.hbm.items.ModItems.powder_quartz, 2));
			shredderChanged = true;
		}
		if(ModItems.pitcher_acid_gland != null) {
			ShredderRecipes.setRecipe(ModItems.pitcher_acid_gland, new ItemStack(Items.dye, 3, 15));
			shredderChanged = true;
		}
		if(shredderChanged) {
			ShredderRecipes.neiShredderRecipes = null;
		}
		}
	}

	/** 欧罗巴原生生物与原生植物离心机配方（供 EuropaContentRecipeRegistry 按表动态挂载）。 */
	public static void addEuropaWildlifeCentrifugeRecipes() {
		// 2) 离心机（大型离心机自动同步；克制产出，仅作微量副产补充）
		if(CentrifugeRecipes.recipes != null) {
		if(ModItems.acid_fish_membrane != null && com.hbm.items.ModItems.fluorite != null) {
			ComparableStack k = new ComparableStack(ModItems.acid_fish_membrane);
			if(!CentrifugeRecipes.recipes.containsKey(k)) {
				CentrifugeRecipes.recipes.put(k, new ItemStack[] {
						new ItemStack(com.hbm.items.ModItems.fluorite, 1)
				});
			}
		}
		if(ModItems.sulfur_mist_sac != null && com.hbm.items.ModItems.sulfur != null) {
			ComparableStack k = new ComparableStack(ModItems.sulfur_mist_sac);
			if(!CentrifugeRecipes.recipes.containsKey(k)) {
				CentrifugeRecipes.recipes.put(k, new ItemStack[] {
						new ItemStack(com.hbm.items.ModItems.sulfur, 1),
						new ItemStack(Items.slime_ball, 1)
				});
			}
		}
		if(ModItems.abyssal_eel_fang != null && com.hbm.items.ModItems.powder_quartz != null
				&& com.hbm.items.ModItems.nugget_silicon != null) {
			ComparableStack k = new ComparableStack(ModItems.abyssal_eel_fang);
			if(!CentrifugeRecipes.recipes.containsKey(k)) {
				CentrifugeRecipes.recipes.put(k, new ItemStack[] {
						new ItemStack(com.hbm.items.ModItems.powder_quartz, 1),
						new ItemStack(com.hbm.items.ModItems.nugget_silicon, 2)
				});
			}
		}
		if(ModItems.magma_iron_scale != null && com.hbm.items.ModItems.powder_iron != null
				&& com.hbm.items.ModItems.sulfur != null) {
			ComparableStack k = new ComparableStack(ModItems.magma_iron_scale);
			if(!CentrifugeRecipes.recipes.containsKey(k)) {
				CentrifugeRecipes.recipes.put(k, new ItemStack[] {
						new ItemStack(com.hbm.items.ModItems.powder_iron, 1),
						new ItemStack(com.hbm.items.ModItems.sulfur, 1)
				});
			}
		}
		if(ModItems.corro_crow_beak != null && com.hbm.items.ModItems.fluorite != null) {
			ComparableStack k = new ComparableStack(ModItems.corro_crow_beak);
			if(!CentrifugeRecipes.recipes.containsKey(k)) {
				CentrifugeRecipes.recipes.put(k, new ItemStack[] {
						new ItemStack(Items.dye, 1, 15),
						new ItemStack(com.hbm.items.ModItems.fluorite, 1)
				});
			}
		}
		if(ModItems.centipede_chitin_plate != null && com.hbm.items.ModItems.powder_calcium != null) {
			ComparableStack k = new ComparableStack(ModItems.centipede_chitin_plate);
			if(!CentrifugeRecipes.recipes.containsKey(k)) {
				CentrifugeRecipes.recipes.put(k, new ItemStack[] {
						new ItemStack(com.hbm.items.ModItems.powder_calcium, 1),
						new ItemStack(Items.dye, 1, 15)
				});
			}
		}
		if(ModItems.centipede_venom_gland != null && com.hbm.items.ModItems.sulfur != null
				&& com.hbm.items.ModItems.niter != null) {
			ComparableStack k = new ComparableStack(ModItems.centipede_venom_gland);
			if(!CentrifugeRecipes.recipes.containsKey(k)) {
				CentrifugeRecipes.recipes.put(k, new ItemStack[] {
						new ItemStack(com.hbm.items.ModItems.sulfur, 1),
						new ItemStack(com.hbm.items.ModItems.niter, 1)
				});
			}
		}
		if(ModItems.phosphor_bone_cluster != null && com.hbm.items.ModItems.powder_limestone != null) {
			ComparableStack k = new ComparableStack(ModItems.phosphor_bone_cluster);
			if(!CentrifugeRecipes.recipes.containsKey(k)) {
				CentrifugeRecipes.recipes.put(k, new ItemStack[] {
						new ItemStack(Items.dye, 8, 15),
						new ItemStack(com.hbm.items.ModItems.powder_limestone, 1)
				});
			}
		}
		if(ModItems.fluor_calcium_crust != null && com.hbm.items.ModItems.fluorite != null
				&& com.hbm.items.ModItems.powder_calcium != null && com.hbm.items.ModItems.powder_limestone != null) {
			ComparableStack k = new ComparableStack(ModItems.fluor_calcium_crust);
			if(!CentrifugeRecipes.recipes.containsKey(k)) {
				CentrifugeRecipes.recipes.put(k, new ItemStack[] {
						new ItemStack(com.hbm.items.ModItems.fluorite, 5),
						new ItemStack(com.hbm.items.ModItems.powder_calcium, 5),
						new ItemStack(com.hbm.items.ModItems.powder_limestone, 2)
				});
			}
		}
		// 四鱼四机：深渊毒鳗 → 离心机高速甩毒脱骨；熔鳞铁鱼 → 离心机粗碎取铁硫
		if(ModItems.europa_whole_nitrosyl_eel != null && ModItems.detoxed_eel_cutlet != null
				&& ModItems.abyssal_eel_fang != null && ModItems.nitrosyl_venom_sac != null) {
			ComparableStack k = new ComparableStack(ModItems.europa_whole_nitrosyl_eel);
			if(!CentrifugeRecipes.recipes.containsKey(k)) {
				CentrifugeRecipes.recipes.put(k, new ItemStack[] {
						new ItemStack(ModItems.detoxed_eel_cutlet, 2),
						new ItemStack(ModItems.abyssal_eel_fang, 1),
						new ItemStack(ModItems.nitrosyl_venom_sac, 1)
				});
			}
		}
		if(ModItems.europa_whole_vent_chimera != null && com.hbm.items.ModItems.powder_iron != null
				&& com.hbm.items.ModItems.sulfur != null) {
			ComparableStack k = new ComparableStack(ModItems.europa_whole_vent_chimera);
			if(!CentrifugeRecipes.recipes.containsKey(k)) {
				CentrifugeRecipes.recipes.put(k, new ItemStack[] {
						new ItemStack(com.hbm.items.ModItems.powder_iron, 3),
						new ItemStack(com.hbm.items.ModItems.sulfur, 2)
				});
			}
		}
		// 欧罗巴原生植物离心分离：硅刺黑蕨 -> 石英粉 + 硅粒 + 铁粉；捕酸囊腺 -> 硫粉 + 工业化肥 + 黏液球
		if(ModBlocks.silica_thorn_fern != null && com.hbm.items.ModItems.powder_quartz != null
				&& com.hbm.items.ModItems.nugget_silicon != null && com.hbm.items.ModItems.powder_iron != null) {
			ComparableStack k = new ComparableStack(ModBlocks.silica_thorn_fern);
			if(!CentrifugeRecipes.recipes.containsKey(k)) {
				CentrifugeRecipes.recipes.put(k, new ItemStack[] {
						new ItemStack(com.hbm.items.ModItems.powder_quartz, 2),
						new ItemStack(com.hbm.items.ModItems.nugget_silicon, 2),
						new ItemStack(com.hbm.items.ModItems.powder_iron, 1)
				});
			}
		}
		if(ModItems.pitcher_acid_gland != null && com.hbm.items.ModItems.sulfur != null
				&& com.hbm.items.ModItems.powder_fertilizer != null) {
			ComparableStack k = new ComparableStack(ModItems.pitcher_acid_gland);
			if(!CentrifugeRecipes.recipes.containsKey(k)) {
				CentrifugeRecipes.recipes.put(k, new ItemStack[] {
						new ItemStack(com.hbm.items.ModItems.sulfur, 2),
						new ItemStack(com.hbm.items.ModItems.powder_fertilizer, 2),
						new ItemStack(Items.slime_ball, 1)
				});
			}
		}

		}
	}

	/** 欧罗巴原生生物与原生植物化工厂配方（供 EuropaContentRecipeRegistry 按表动态挂载）。 */
	public static void addEuropaWildlifeChemicalRecipes() {
		// 3) 化工厂（富硫软皮碱洗制皮革；浓硝毒囊水解制硝酸+氨；酸蜈毒腺水解制硫酸+过氧化氢）
		if(ChemicalPlantRecipes.INSTANCE == null) return;
		if(ModItems.sulfur_ray_hide != null && com.hbm.items.ModItems.sulfur != null
				&& !hasChemRecipe("makentmgreatagain.chem.sulfur_ray_hide_tan")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.sulfur_ray_hide_tan")
					.setupNamed(100, 200L)
					.setIcon(Items.leather)
					.inputItems(new ComparableStack(ModItems.sulfur_ray_hide, 2))
					.inputFluids(new FluidStack(Fluids.LYE, 250))
					.outputItems(
							new ItemStack(Items.leather, 2),
							new ItemStack(com.hbm.items.ModItems.sulfur, 1)));
		}
		FluidType ammonia = addonFluid(ModFluids.AMMONIA);
		if(ModItems.nitrosyl_venom_sac != null && ammonia != Fluids.NONE
				&& !hasChemRecipe("makentmgreatagain.chem.nitrosyl_venom_split")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.nitrosyl_venom_split")
					.setupNamed(100, 250L)
					.setIcon(com.hbm.items.ModItems.fluid_icon, Fluids.NITRIC_ACID.getID())
					.inputItems(new ComparableStack(ModItems.nitrosyl_venom_sac, 2))
					.inputFluids(new FluidStack(Fluids.WATER, 500))
					.outputFluids(
							new FluidStack(Fluids.NITRIC_ACID, 250),
							new FluidStack(ammonia, 100)));
		}
		if(ModItems.centipede_venom_gland != null
				&& !hasChemRecipe("makentmgreatagain.chem.centipede_venom_acid")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.centipede_venom_acid")
					.setupNamed(100, 250L)
					.setIcon(com.hbm.items.ModItems.fluid_icon, Fluids.SULFURIC_ACID.getID())
					.inputItems(new ComparableStack(ModItems.centipede_venom_gland, 2))
					.inputFluids(new FluidStack(Fluids.WATER, 500))
					.outputFluids(
							new FluidStack(Fluids.SULFURIC_ACID, 250),
							new FluidStack(Fluids.PEROXIDE, 150)));
		}
		if(ModItems.silica_carapace_plate != null && com.hbm.items.ModItems.ingot_silicon != null
				&& !hasChemRecipe("makentmgreatagain.chem.silica_plate_refine")) {
			FluidType hf = addonFluid(ModFluids.HYDROFLUORIC_ACID);
			FluidStack etchAcid = (hf != Fluids.NONE)
					? new FluidStack(hf, 250)
					: new FluidStack(Fluids.SULFURIC_ACID, 500);
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.silica_plate_refine")
					.setupNamed(60, 200L)
					.setIcon(com.hbm.items.ModItems.ingot_silicon)
					.inputItems(new ComparableStack(ModItems.silica_carapace_plate, 1))
					.inputFluids(etchAcid)
					.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_silicon, 4)));
		}
		// 四鱼四机：酸海灯鱼碱液洗鱼脱酸；酸雾鳐鱼碱液鞣制榨鱼油
		if(ModItems.europa_whole_fluorofin != null && ModItems.deacid_fluorofin_fillet != null
				&& ModItems.acid_fish_membrane != null && com.hbm.items.ModItems.fluorite != null
				&& !hasChemRecipe("makentmgreatagain.chem.fluorofin_lye_wash")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.fluorofin_lye_wash")
					.setupNamed(50, 120L)
					.setIcon(ModItems.deacid_fluorofin_fillet)
					.inputItems(new ComparableStack(ModItems.europa_whole_fluorofin, 1))
					.inputFluids(new FluidStack(Fluids.LYE, 150))
					.outputItems(
							new ItemStack(ModItems.deacid_fluorofin_fillet, 2),
							new ItemStack(ModItems.acid_fish_membrane, 2),
							new ItemStack(com.hbm.items.ModItems.fluorite, 1)));
		}
		if(ModItems.europa_whole_sulfur_ray != null && ModItems.sulfur_ray_hide != null
				&& com.hbm.items.ModItems.sulfur != null && Fluids.FISHOIL != null
				&& !hasChemRecipe("makentmgreatagain.chem.sulfur_ray_oil_press")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.sulfur_ray_oil_press")
					.setupNamed(80, 180L)
					.setIcon(com.hbm.items.ModItems.fluid_icon, Fluids.FISHOIL.getID())
					.inputItems(new ComparableStack(ModItems.europa_whole_sulfur_ray, 2))
					.inputFluids(new FluidStack(Fluids.LYE, 250))
					.outputItems(
							new ItemStack(ModItems.sulfur_ray_hide, 2),
							new ItemStack(com.hbm.items.ModItems.sulfur, 2))
					.outputFluids(new FluidStack(Fluids.FISHOIL, 250)));
		}
		// 钙化骨苇接通木浆化工线：8 骨苇 + 水 + 碱液 -> 1000 mB 木质浆料 + 2 石灰石粉
		FluidType woodMash = addonFluid(ModFluids.WOOD_MASH);
		if(ModItems.calcified_bone_reed != null && woodMash != Fluids.NONE
				&& com.hbm.items.ModItems.powder_limestone != null
				&& !hasChemRecipe("makentmgreatagain.chem.reed_wood_mash")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.reed_wood_mash")
					.setupNamed(160, 1_200L)
					.setIcon(com.hbm.items.ModItems.fluid_icon, woodMash.getID())
					.inputItems(new ComparableStack(ModItems.calcified_bone_reed, 8))
					.inputFluids(
							new FluidStack(Fluids.WATER, 1_000),
							new FluidStack(Fluids.LYE, 150))
					.outputItems(new ItemStack(com.hbm.items.ModItems.powder_limestone, 2))
					.outputFluids(new FluidStack(woodMash, 1_000)));
		}
		// 钙化骨苇编制木框架：8 骨苇 + 4 钢脚手架 + 2000 mB 水 -> 1 木框架 + 4 钢脚手架（归还）
		if(ModItems.calcified_bone_reed != null && ModItems.wood_frame != null
				&& com.hbm.blocks.ModBlocks.steel_scaffold != null
				&& !hasChemRecipe("makentmgreatagain.chem.reed_wood_frame")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.reed_wood_frame")
					.setupNamed(160, 1_500L)
					.setIcon(ModItems.wood_frame)
					.inputItems(
							new ComparableStack(ModItems.calcified_bone_reed, 8),
							new ComparableStack(com.hbm.blocks.ModBlocks.steel_scaffold, 4))
					.inputFluids(new FluidStack(Fluids.WATER, 2_000))
					.outputItems(
							new ItemStack(ModItems.wood_frame, 1),
							new ItemStack(com.hbm.blocks.ModBlocks.steel_scaffold, 4)));
		}
		// 捕酸囊腺湿法提酸：2 捕酸囊腺 + 500 mB 水 -> 500 mB 硫酸 + 250 mB 过氧化氢 + 2 工业化肥
		if(ModItems.pitcher_acid_gland != null && com.hbm.items.ModItems.powder_fertilizer != null
				&& !hasChemRecipe("makentmgreatagain.chem.pitcher_gland_acid")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.pitcher_gland_acid")
					.setupNamed(100, 250L)
					.setIcon(com.hbm.items.ModItems.fluid_icon, Fluids.SULFURIC_ACID.getID())
					.inputItems(new ComparableStack(ModItems.pitcher_acid_gland, 2))
					.inputFluids(new FluidStack(Fluids.WATER, 500))
					.outputItems(new ItemStack(com.hbm.items.ModItems.powder_fertilizer, 2))
					.outputFluids(
							new FluidStack(Fluids.SULFURIC_ACID, 500),
							new FluidStack(Fluids.PEROXIDE, 250)));
		}
	}

	/** 欧罗巴四种电叉整鱼化工厂萃取经验汁：1 整鱼 + 1000 mB 氢氟酸 → 100 mB 经验汁 */
	public static void addEuropaFishXPJuiceChemicalRecipes() {
		if(ChemicalPlantRecipes.INSTANCE == null || Fluids.XPJUICE == null) return;
		FluidType hf = addonFluid(ModFluids.HYDROFLUORIC_ACID);
		if(hf == Fluids.NONE) return;

		Item[] fishItems = new Item[] {
				ModItems.europa_whole_fluorofin,
				ModItems.europa_whole_sulfur_ray,
				ModItems.europa_whole_nitrosyl_eel,
				ModItems.europa_whole_vent_chimera
		};
		String[] recipeNames = new String[] {
				"makentmgreatagain.chem.xpjuice.fluorofin",
				"makentmgreatagain.chem.xpjuice.sulfur_ray",
				"makentmgreatagain.chem.xpjuice.nitrosyl_eel",
				"makentmgreatagain.chem.xpjuice.vent_chimera"
		};
		for(int i = 0; i < fishItems.length; i++) {
			Item fish = fishItems[i];
			String name = recipeNames[i];
			if(fish == null || hasChemRecipe(name)) continue;
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe(name)
					.setup(80, 200L)
					.setIcon(ItemFluidIcon.make(Fluids.XPJUICE, 100))
					.inputItems(new ComparableStack(fish, 1))
					.inputFluids(new FluidStack(hf, 1_000))
					.outputFluids(new FluidStack(Fluids.XPJUICE, 100)));
		}
	}

	/** 欧罗巴四种电叉整鱼搅拌机萃取经验汁：1 整鱼 + 1000 mB 氢氟酸 → 100 mB 经验汁（追加合并，不覆盖已有配方） */
	public static void addEuropaFishXPJuiceMixerRecipes() {
		if(Fluids.XPJUICE == null) return;
		FluidType hf = addonFluid(ModFluids.HYDROFLUORIC_ACID);
		if(hf == Fluids.NONE) return;

		Item[] fishItems = new Item[] {
				ModItems.europa_whole_fluorofin,
				ModItems.europa_whole_sulfur_ray,
				ModItems.europa_whole_nitrosyl_eel,
				ModItems.europa_whole_vent_chimera
		};
		for(Item fish : fishItems) {
			if(fish == null) continue;
			AddonMixerRecipe recipe = new AddonMixerRecipe(100, 80);
			recipe.input1 = new FluidStack(hf, 1_000);
			recipe.solidInput = new ComparableStack(fish, 1);
			appendMixerRecipe(Fluids.XPJUICE, recipe);
		}
	}

	/** 青金石矿辞中子通量增殖经验汁（RBMK 辐照通道 / 聚变增殖舱共用 OutgasserRecipes，containsKey 判重） */
	public static void addLapisOutgasserRecipes() {
		if(Fluids.XPJUICE == null || OutgasserRecipes.recipes == null) return;

		OreDictStack dustLapis = new OreDictStack("dustLapis");
		if(!OutgasserRecipes.recipes.containsKey(dustLapis)) {
			OutgasserRecipes.recipes.put(dustLapis, new OutgasserRecipes.OutgasserRecipe(
					null, new FluidStack(Fluids.XPJUICE, 500)));
		}
		OreDictStack gemLapis = new OreDictStack("gemLapis");
		if(!OutgasserRecipes.recipes.containsKey(gemLapis)) {
			OutgasserRecipes.recipes.put(gemLapis, new OutgasserRecipes.OutgasserRecipe(
					null, new FluidStack(Fluids.XPJUICE, 500)));
		}
		OreDictStack blockLapis = new OreDictStack("blockLapis");
		if(!OutgasserRecipes.recipes.containsKey(blockLapis)) {
			OutgasserRecipes.recipes.put(blockLapis, new OutgasserRecipes.OutgasserRecipe(
					null, new FluidStack(Fluids.XPJUICE, 4_500)));
		}
	}

	/** 核蚀海床岩提锶线 第1步：粉碎机（1 × 核蚀海床岩 → 2 × 核蚀海床岩粉） */
	public static void addSeabedHydrometShredderRecipe() {
		if(ModBlocks.corroded_seabed_rock == null || ModItems.corroded_seabed_powder == null
				|| ShredderRecipes.shredderRecipes == null) return;
		ComparableStack key = new ComparableStack(ModBlocks.corroded_seabed_rock);
		if(!ShredderRecipes.shredderRecipes.containsKey(key)) {
			ShredderRecipes.setRecipe(ModBlocks.corroded_seabed_rock, new ItemStack(ModItems.corroded_seabed_powder, 2));
			ShredderRecipes.neiShredderRecipes = null;
		}
	}

	/** 核蚀海床岩提锶与伴生核素/稀土线 第2~3步：氢氟酸浸出 + 碱液/硝酸/高阶双萃取剂三条分选支线 */
	public static void addSeabedHydrometChemicalRecipes() {
		FluidType hf = addonFluid(ModFluids.HYDROFLUORIC_ACID);
		FluidType leach = addonFluid(ModFluids.SEABED_LEACH_LIQUOR);
		FluidType fluoroExt = addonFluid(ModFluids.FLUOROCARBON_EXTRACTANT);
		FluidType tbpKero = addonFluid(ModFluids.TBP_KERO);
		if(hf == Fluids.NONE || leach == Fluids.NONE) return;
		if(ModItems.corroded_seabed_powder == null || ModItems.gypsum == null || ModItems.celestite == null) return;

		if(ChemicalPlantRecipes.INSTANCE != null) {
			// 第2步：氢氟酸浸出（4 核蚀海床岩粉 + 1000 mB 氢氟酸 → 1000 mB 核蚀浸出母液 + 2 石膏）
			if(!hasChemRecipe("makentmgreatagain.chem.seabed_hf_leach")) {
				RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.seabed_hf_leach")
						.setupNamed(120, 400L)
						.setIcon(ItemFluidIcon.make(leach, 1_000))
						.inputItems(new ComparableStack(ModItems.corroded_seabed_powder, 4))
						.inputFluids(new FluidStack(hf, 1_000))
						.outputItems(new ItemStack(ModItems.gypsum, 2))
						.outputFluids(new FluidStack(leach, 1_000)));
			}

			// 第3步 支线 A：碱液提锶/锂/硼主线（1000 mB 母液 + 400 mB 碱液 → 2 天青石 + 1 锂粉 + 1 硼粉）
			if(com.hbm.items.ModItems.powder_lithium != null && com.hbm.items.ModItems.powder_boron != null
					&& !hasChemRecipe("makentmgreatagain.chem.seabed_lye_branch")) {
				RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.seabed_lye_branch")
						.setupNamed(120, 450L)
						.setIcon(ModItems.celestite)
						.inputFluids(new FluidStack(leach, 1_000), new FluidStack(Fluids.LYE, 400))
						.outputItems(
								new ItemStack(ModItems.celestite, 2),
								new ItemStack(com.hbm.items.ModItems.powder_lithium, 1),
								new ItemStack(com.hbm.items.ModItems.powder_boron, 1)));
			}

			// 第3步 支线 B：硝酸提铀/钕/锶支线（1000 mB 母液 + 500 mB 硝酸 → 2 铀粉 + 2 小撮钕粉 + 1 天青石）
			if(com.hbm.items.ModItems.powder_uranium != null && com.hbm.items.ModItems.powder_neodymium_tiny != null
					&& !hasChemRecipe("makentmgreatagain.chem.seabed_nitric_branch")) {
				RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.seabed_nitric_branch")
						.setupNamed(140, 500L)
						.setIcon(com.hbm.items.ModItems.powder_uranium)
						.inputFluids(new FluidStack(leach, 1_000), new FluidStack(Fluids.NITRIC_ACID, 500))
						.outputItems(
								new ItemStack(com.hbm.items.ModItems.powder_uranium, 2),
								new ItemStack(com.hbm.items.ModItems.powder_neodymium_tiny, 2),
								new ItemStack(ModItems.celestite, 1)));
			}
		}

		// 第3步 支线 C：大型催化化工厂专属高阶双萃取剂提铀/钕/锶支线（3 流体输入 → 4 固体输出）
		if(fluoroExt != Fluids.NONE && tbpKero != Fluids.NONE
				&& com.hbm.items.ModItems.nugget_u238 != null
				&& com.hbm.items.ModItems.nugget_u235 != null
				&& com.hbm.items.ModItems.powder_neodymium_tiny != null
				&& !LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.large.seabed_double_extract")) {
			LargeChemicalFactoryRecipes.registerExclusive(
					new HeatChemicalRecipe("makentmgreatagain.large.seabed_double_extract", 250_000, 1)
							.setupNamed(180, 1_200L)
							.setIcon(com.hbm.items.ModItems.nugget_u235)
							.inputFluids(
									new FluidStack(leach, 1_000),
									new FluidStack(fluoroExt, 500),
									new FluidStack(tbpKero, 500))
							.outputItems(
									new ItemStack(com.hbm.items.ModItems.nugget_u238, 9),
									new ItemStack(com.hbm.items.ModItems.nugget_u235, 3),
									new ItemStack(com.hbm.items.ModItems.powder_neodymium_tiny, 6),
									new ItemStack(ModItems.celestite, 2)));
			LargeChemicalFactoryRecipes.invalidate();
		}
	}

	/**
	 * 人工压缩空气（化工厂 / 大型催化化工厂同步收录）：
	 * 400 mB 液氮 + 100 mB 液氧 → 5,000 mB 压缩空气（低温液化气汽化膨胀配气，40 tick / 200 HE/t）。
	 */
	public static void addSyntheticAirChemicalRecipe() {
		FluidType nitrogen = addonFluid(ModFluids.NITROGEN);
		if(nitrogen == Fluids.NONE || Fluids.OXYGEN == null || Fluids.AIR == null) return;
		if(ChemicalPlantRecipes.INSTANCE == null) return;
		if(!hasChemRecipe("makentmgreatagain.chem.synthetic_air")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.synthetic_air")
					.setupNamed(40, 200L)
					.setIcon(ItemFluidIcon.make(Fluids.AIR, 5_000))
					.inputFluids(
							new FluidStack(nitrogen, 400),
							new FluidStack(Fluids.OXYGEN, 100))
					.outputFluids(new FluidStack(Fluids.AIR, 5_000)));
			LargeChemicalFactoryRecipes.invalidate();
		}
	}

	/**
	 * 人工压缩空气（工业搅拌机）：
	 * 400 mB 液氮 + 100 mB 液氧 → 5,000 mB 压缩空气（40 tick，追加判重，不覆盖已有配方）。
	 */
	public static void addSyntheticAirMixerRecipe() {
		FluidType nitrogen = addonFluid(ModFluids.NITROGEN);
		if(nitrogen == Fluids.NONE || Fluids.OXYGEN == null || Fluids.AIR == null) return;
		AddonMixerRecipe recipe = new AddonMixerRecipe(5_000, 40);
		recipe.input1 = new FluidStack(nitrogen, 400);
		recipe.input2 = new FluidStack(Fluids.OXYGEN, 100);
		appendMixerRecipe(Fluids.AIR, recipe);
	}

	/** 卤硝岩粉碎机（全局注册）：1 × 卤硝岩 → 3 × 硝石粉 */
	public static void addHaloniterShredderRecipe() {
		if(ModBlocks.haloniter_rock == null || com.hbm.items.ModItems.niter == null
				|| ShredderRecipes.shredderRecipes == null) return;
		ComparableStack key = new ComparableStack(ModBlocks.haloniter_rock);
		if(!ShredderRecipes.shredderRecipes.containsKey(key)) {
			ShredderRecipes.setRecipe(ModBlocks.haloniter_rock, new ItemStack(com.hbm.items.ModItems.niter, 3));
			ShredderRecipes.neiShredderRecipes = null;
		}
	}

	/**
	 * 卤硝岩化工厂湿法线（全局注册，大型催化化工厂自动同步收录）：
	 * <ul>
	 *   <li>水洗线：2 × 卤硝岩 + 1000 mB 水 → 6 × 硝石粉 + 4 × 红石粉 + 2 × 工业肥料 + 500 mB 氯化钾溶液</li>
	 *   <li>氢氟酸增产线：2 × 卤硝岩 + 500 mB 氢氟酸 → 2 × 硝石晶体 + 2 × 红石晶体 + 4 × 红磷粉 + 500 mB 氯化钾溶液</li>
	 * </ul>
	 */
	public static void addHaloniterChemicalRecipes() {
		if(ModBlocks.haloniter_rock == null || ChemicalPlantRecipes.INSTANCE == null) return;
		boolean added = false;

		if(com.hbm.items.ModItems.niter != null
				&& com.hbm.items.ModItems.powder_fertilizer != null
				&& Fluids.WATER != null && Fluids.POTASSIUM_CHLORIDE != null
				&& !hasChemRecipe("makentmgreatagain.chem.haloniter_water")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.haloniter_water")
					.setupNamed(100, 300L)
					.setIcon(com.hbm.items.ModItems.niter)
					.inputItems(new ComparableStack(ModBlocks.haloniter_rock, 2))
					.inputFluids(new FluidStack(Fluids.WATER, 1_000))
					.outputItems(
							new ItemStack(com.hbm.items.ModItems.niter, 6),
							new ItemStack(Items.redstone, 4),
							new ItemStack(com.hbm.items.ModItems.powder_fertilizer, 2))
					.outputFluids(new FluidStack(Fluids.POTASSIUM_CHLORIDE, 500)));
			added = true;
		}

		FluidType hf = addonFluid(ModFluids.HYDROFLUORIC_ACID);
		if(hf != Fluids.NONE
				&& com.hbm.items.ModItems.crystal_niter != null
				&& com.hbm.items.ModItems.crystal_redstone != null
				&& com.hbm.items.ModItems.powder_fire != null
				&& Fluids.POTASSIUM_CHLORIDE != null
				&& !hasChemRecipe("makentmgreatagain.chem.haloniter_hf")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.haloniter_hf")
					.setupNamed(120, 500L)
					.setIcon(com.hbm.items.ModItems.crystal_niter)
					.inputItems(new ComparableStack(ModBlocks.haloniter_rock, 2))
					.inputFluids(new FluidStack(hf, 500))
					.outputItems(
							new ItemStack(com.hbm.items.ModItems.crystal_niter, 2),
							new ItemStack(com.hbm.items.ModItems.crystal_redstone, 2),
							new ItemStack(com.hbm.items.ModItems.powder_fire, 4))
					.outputFluids(new FluidStack(Fluids.POTASSIUM_CHLORIDE, 500)));
			added = true;
		}

		if(added) {
			LargeChemicalFactoryRecipes.invalidate();
		}
	}

	/**
	 * 红磷 + 水 + 液氧 → 磷酸（搅拌机，与化工厂热法同配比）。
	 */
	public static void addRedPhosphorusMixerRecipes() {
		FluidType h3po4 = addonFluid(ModFluids.PHOSPHORIC_ACID);
		if(h3po4 == Fluids.NONE || Fluids.WATER == null || Fluids.OXYGEN == null) return;

		// 4 红磷粉 + 1000 水 + 1000 液氧 → 2000 磷酸
		AddonMixerRecipe recipe = new AddonMixerRecipe(2_000, 100);
		recipe.input1 = new FluidStack(Fluids.WATER, 1_000);
		recipe.input2 = new FluidStack(Fluids.OXYGEN, 1_000);
		recipe.solidInput = new OreDictStack(com.hbm.inventory.OreDictManager.P_RED.dust(), 4);
		appendMixerRecipe(h3po4, recipe);
	}

	/**
	 * 红磷下游化工体系（化工厂全局注册，大型催化化工厂自动同步收录）：
	 * <ul>
	 *   <li>热法制磷酸：4 × 红磷粉 + 1000 mB 水 + 1000 mB 液氧 → 2000 mB 磷酸（化工厂 / 搅拌机）</li>
	 *   <li>硝酸湿法制磷酸：4 × 红磷粉 + 2000 mB 硝酸 + 1000 mB 水 → 2500 mB 磷酸 + 500 mB 四氧化二氮</li>
	 *   <li>磷酸酯化高产 TBP（煤油版）：500 mB 磷酸 + 1000 mB 煤油 + 1000 mB 乙醇 → 2000 mB 硝化煤油萃取剂 + 500 mB 水</li>
	 *   <li>磷酸酯化高产 TBP（轻烃无油版）：500 mB 磷酸 + 1000 mB 轻烃馏分 + 1000 mB 乙醇 → 2000 mB 硝化煤油萃取剂 + 500 mB 水</li>
	 *   <li>NPK 复合肥（硝石版）：4 × 硝石粉 + 500 mB 磷酸 + 500 mB 氯化钾溶液 → 16 × 工业肥料</li>
	 *   <li>NPK 复合肥（纯流体氨版）：500 mB 氨 + 500 mB 磷酸 + 500 mB 氯化钾溶液 → 16 × 工业肥料</li>
	 *   <li>乙醇磷酸脱水：1000 mB 乙醇 + 500 mB 磷酸 → 500 mB 不饱和烃 + 1000 mB 水</li>
	 *   <li>红磷气封热转白磷（液氮 / 蒸汽双版）：4 × 红磷粉 + 200 mB 液氮 (80t) 或 500 mB 蒸汽 (120t) → 2 × 白磷锭</li>
	 * </ul>
	 */
	public static void addRedPhosphorusChemicalRecipes() {
		if(ChemicalPlantRecipes.INSTANCE == null) return;
		FluidType h3po4 = addonFluid(ModFluids.PHOSPHORIC_ACID);
		FluidType n2o4 = addonFluid(ModFluids.N2O4);
		FluidType tbpKero = addonFluid(ModFluids.TBP_KERO);
		FluidType lightHc = addonFluid(ModFluids.LIGHT_HC_FRACTION);
		FluidType ammonia = addonFluid(ModFluids.AMMONIA);
		FluidType nitrogen = addonFluid(ModFluids.NITROGEN);
		boolean added = false;

		if(h3po4 != Fluids.NONE) {
			// 1a. 热法制磷酸（氧 + 水）
			if(Fluids.WATER != null && Fluids.OXYGEN != null
					&& !hasChemRecipe("makentmgreatagain.chem.phosphoric_thermal")) {
				RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.phosphoric_thermal")
						.setupNamed(100, 350L)
						.setIcon(ItemFluidIcon.make(h3po4, 2_000))
						.inputItems(new OreDictStack(com.hbm.inventory.OreDictManager.P_RED.dust(), 4))
						.inputFluids(
								new FluidStack(Fluids.WATER, 1_000),
								new FluidStack(Fluids.OXYGEN, 1_000))
						.outputFluids(new FluidStack(h3po4, 2_000)));
				added = true;
			}

			// 1b. 进阶硝酸湿法制磷酸（高产 + 副产 N2O4，流体总进 3000 mB = 总出 3000 mB）
			if(Fluids.NITRIC_ACID != null && Fluids.WATER != null && n2o4 != Fluids.NONE
					&& !hasChemRecipe("makentmgreatagain.chem.phosphoric_nitric")) {
				RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.phosphoric_nitric")
						.setupNamed(120, 500L)
						.setIcon(ItemFluidIcon.make(h3po4, 2_500))
						.inputItems(new OreDictStack(com.hbm.inventory.OreDictManager.P_RED.dust(), 4))
						.inputFluids(
								new FluidStack(Fluids.NITRIC_ACID, 2_000),
								new FluidStack(Fluids.WATER, 1_000))
						.outputFluids(
								new FluidStack(h3po4, 2_500),
								new FluidStack(n2o4, 500)));
				added = true;
			}

			// 2a. 磷酸酯化高产 TBP（煤油版，流体总进 2500 mB = 总出 2500 mB）
			if(tbpKero != Fluids.NONE && Fluids.KEROSENE != null && Fluids.ETHANOL != null && Fluids.WATER != null
					&& !hasChemRecipe("makentmgreatagain.chem.tbp_phosphoric_kero")) {
				RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.tbp_phosphoric_kero")
						.setupNamed(150, 600L)
						.setIcon(ItemFluidIcon.make(tbpKero, 2_000))
						.inputFluids(
								new FluidStack(h3po4, 500),
								new FluidStack(Fluids.KEROSENE, 1_000),
								new FluidStack(Fluids.ETHANOL, 1_000))
						.outputFluids(
								new FluidStack(tbpKero, 2_000),
								new FluidStack(Fluids.WATER, 500)));
				added = true;
			}

			// 注：2b（轻烃馏分版 TBP）与 4a（液氮版白磷）消耗欧罗巴/航天流体，已移交 EuropaSaveRecipeController 管控

			// 3a. NPK 复合肥（硝石 + 磷酸 + 氯化钾溶液）
			if(com.hbm.items.ModItems.powder_fertilizer != null && Fluids.POTASSIUM_CHLORIDE != null
					&& !hasChemRecipe("makentmgreatagain.chem.npk_niter")) {
				RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.npk_niter")
						.setupNamed(80, 250L)
						.setIcon(com.hbm.items.ModItems.powder_fertilizer)
						.inputItems(new OreDictStack(KNO.dust(), 4))
						.inputFluids(
								new FluidStack(h3po4, 500),
								new FluidStack(Fluids.POTASSIUM_CHLORIDE, 500))
						.outputItems(new ItemStack(com.hbm.items.ModItems.powder_fertilizer, 16)));
				added = true;
			}

			// 3b. NPK 复合肥（纯流体氨 + 磷酸 + 氯化钾溶液）
			if(com.hbm.items.ModItems.powder_fertilizer != null && ammonia != Fluids.NONE && Fluids.POTASSIUM_CHLORIDE != null
					&& !hasChemRecipe("makentmgreatagain.chem.npk_ammonia")) {
				RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.npk_ammonia")
						.setupNamed(80, 250L)
						.setIcon(com.hbm.items.ModItems.powder_fertilizer)
						.inputFluids(
								new FluidStack(ammonia, 500),
								new FluidStack(h3po4, 500),
								new FluidStack(Fluids.POTASSIUM_CHLORIDE, 500))
						.outputItems(new ItemStack(com.hbm.items.ModItems.powder_fertilizer, 16)));
				added = true;
			}

			// 3c. 乙醇磷酸脱水制不饱和烃（1000 乙醇 + 500 磷酸 → 500 不饱和烃 + 1000 水）
			if(Fluids.ETHANOL != null && Fluids.UNSATURATEDS != null && Fluids.WATER != null
					&& !hasChemRecipe("makentmgreatagain.chem.ethanol_dehydration_phosphoric")) {
				RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.ethanol_dehydration_phosphoric")
						.setupNamed(100, 350L)
						.setIcon(ItemFluidIcon.make(Fluids.UNSATURATEDS, 500))
						.inputFluids(
								new FluidStack(Fluids.ETHANOL, 1_000),
								new FluidStack(h3po4, 500))
						.outputFluids(
								new FluidStack(Fluids.UNSATURATEDS, 500),
								new FluidStack(Fluids.WATER, 1_000)));
				added = true;
			}
		}

		// 4b. 红磷气封热转白磷（蒸汽通用版；液氮快速版已移交 EuropaSaveRecipeController）
		if(com.hbm.items.ModItems.ingot_phosphorus != null && Fluids.STEAM != null
				&& !hasChemRecipe("makentmgreatagain.chem.white_phosphorus_steam")) {
			RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.white_phosphorus_steam")
					.setupNamed(120, 400L)
					.setIcon(com.hbm.items.ModItems.ingot_phosphorus)
					.inputItems(new OreDictStack(com.hbm.inventory.OreDictManager.P_RED.dust(), 4))
					.inputFluids(new FluidStack(Fluids.STEAM, 500))
					.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_phosphorus, 2)));
			added = true;
		}

		if(added) {
			LargeChemicalFactoryRecipes.invalidate();
		}
	}

	/**
	 * 金坷垃（袋装化肥）化工厂配方（同步进大型催化化工厂）：
	 * 1000 mB 磷酸 + 1000 mB 氨 + 8 × 硝石粉 + 1 × 金粉 → 4 × 金坷垃。
	 */
	public static void addJinkelaChemicalRecipe() {
		if(ChemicalPlantRecipes.INSTANCE == null || ModItems.jinkela == null) return;
		FluidType h3po4 = addonFluid(ModFluids.PHOSPHORIC_ACID);
		FluidType ammonia = addonFluid(ModFluids.AMMONIA);
		if(h3po4 == Fluids.NONE || ammonia == Fluids.NONE) return;
		if(com.hbm.items.ModItems.powder_gold == null) return;
		if(hasChemRecipe("makentmgreatagain.chem.jinkela")) return;

		RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.jinkela")
				.setupNamed(120, 400L)
				.setIcon(ModItems.jinkela)
				.inputItems(
						new OreDictStack(KNO.dust(), 8),
						new ComparableStack(com.hbm.items.ModItems.powder_gold, 1))
				.inputFluids(
						new FluidStack(h3po4, 1_000),
						new FluidStack(ammonia, 1_000))
				.outputItems(new ItemStack(ModItems.jinkela, 4)));
		LargeChemicalFactoryRecipes.invalidate();
	}

	/**
	 * 催熟炸弹装配机配方：
	 * 1000 mB 磷酸 + 1000 mB 氨 + 8 × 硝石粉 + 4 × 生物质 → 2 × 催熟炸弹。
	 */
	public static void addFertilizerBombAssemblyRecipe() {
		if(ModItems.fertilizer_bomb == null) return;
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.assembly.fertilizerBomb")) return;
		FluidType h3po4 = addonFluid(ModFluids.PHOSPHORIC_ACID);
		FluidType ammonia = addonFluid(ModFluids.AMMONIA);
		if(h3po4 == Fluids.NONE || ammonia == Fluids.NONE) return;
		if(com.hbm.items.ModItems.biomass == null) return;

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.assembly.fertilizerBomb")
				.setup(200, 1_000)
				.setIcon(ModItems.fertilizer_bomb)
				.outputItems(new ItemStack(ModItems.fertilizer_bomb, 2))
				.inputItems(
						new OreDictStack(KNO.dust(), 8),
						new ComparableStack(com.hbm.items.ModItems.biomass, 4))
				.inputFluids(
						new FluidStack(h3po4, 1_000),
						new FluidStack(ammonia, 1_000)));
		MakeNTMGreatAgain.LOG.info("Added assembly recipe: fertilizer bomb");
	}

	/** 金坷垃催熟炸弹工作台无序合成：催熟炸弹 + 金坷垃。 */
	public static void addJinkelaCraftingRecipe() {
		if(ModItems.fertilizer_bomb == null || ModItems.jinkela == null || ModItems.jinkela_bomb == null) return;
		GameRegistry.addShapelessRecipe(
				new ItemStack(ModItems.jinkela_bomb, 1),
				new ItemStack(ModItems.fertilizer_bomb, 1),
				new ItemStack(ModItems.jinkela, 1));
	}

	/**
	 * 亚历山大光敏相变砖化工厂配方（同步进大型催化化工厂）：
	 * 1× 亚历山大变石 + 4× 石棉混凝土 + 4× 红石粉 + 1000 mB 氢氟酸 → 16× 光敏相变砖 + 1000 mB 液氢。
	 */
	public static void addAlexandriteChemicalRecipes() {
		if(ChemicalPlantRecipes.INSTANCE == null) return;
		if(ModBlocks.alexandrite_phase_brick == null
				|| com.hbm.items.ModItems.gem_alexandrite == null
				|| com.hbm.blocks.ModBlocks.concrete_asbestos == null) {
			return;
		}
		FluidType hf = addonFluid(ModFluids.HYDROFLUORIC_ACID);
		if(hf == Fluids.NONE || Fluids.HYDROGEN == null) return;
		if(hasChemRecipe("makentmgreatagain.chem.alexandrite_phase_brick")) return;

		RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.alexandrite_phase_brick")
				.setupNamed(120, 450L)
				.setIcon(Item.getItemFromBlock(ModBlocks.alexandrite_phase_brick))
				.inputItems(
						new ComparableStack(com.hbm.items.ModItems.gem_alexandrite, 1),
						new ComparableStack(com.hbm.blocks.ModBlocks.concrete_asbestos, 4),
						new ComparableStack(Items.redstone, 4))
				.inputFluids(new FluidStack(hf, 1_000))
				.outputItems(new ItemStack(ModBlocks.alexandrite_phase_brick, 16))
				.outputFluids(new FluidStack(Fluids.HYDROGEN, 1_000)));
		LargeChemicalFactoryRecipes.invalidate();
	}

	/** 稳定X晶体 → 不稳态X晶体（增殖反应堆，中子通量 200，containsKey 判重） */
	public static void addXenCrystalBreederRecipe() {
		if(ModItems.crystal_xen == null || ModItems.crystal_xen_unstable == null
				|| com.hbm.inventory.recipes.BreederRecipes.recipes == null) return;
		ComparableStack key = new ComparableStack(ModItems.crystal_xen);
		if(!com.hbm.inventory.recipes.BreederRecipes.recipes.containsKey(key)) {
			com.hbm.inventory.recipes.BreederRecipes.recipes.put(key,
					new com.hbm.inventory.recipes.BreederRecipes.BreederRecipe(
							new ItemStack(ModItems.crystal_xen_unstable, 1), 200));
		}
	}

	/** 稳定X晶体 → 不稳态X晶体（RBMK 辐照通道 / 聚变反应堆增殖舱共用 OutgasserRecipes，containsKey 判重） */
	public static void addXenCrystalOutgasserRecipe() {
		if(ModItems.crystal_xen == null || ModItems.crystal_xen_unstable == null
				|| OutgasserRecipes.recipes == null) return;
		ComparableStack key = new ComparableStack(ModItems.crystal_xen);
		if(!OutgasserRecipes.recipes.containsKey(key)) {
			OutgasserRecipes.recipes.put(key,
					new OutgasserRecipes.OutgasserRecipe(
							new ItemStack(ModItems.crystal_xen_unstable, 1), null));
		}
	}

	/**
	 * 稳定X晶体化工厂概率制取不稳态X晶体（同步进大型催化化工厂）：
	 * 1× 稳定X晶体 + 1000 mB 高性能溶剂 → 1× 不稳态X晶体（35% 概率）。
	 */
	public static void addXenCrystalChemicalRecipe() {
		if(ChemicalPlantRecipes.INSTANCE == null) return;
		if(ModItems.crystal_xen == null || ModItems.crystal_xen_unstable == null) return;
		if(Fluids.RADIOSOLVENT == null) return;
		if(hasChemRecipe("makentmgreatagain.chem.xen_crystal_unstable")) return;

		RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE,
				new GenericRecipe("makentmgreatagain.chem.xen_crystal_unstable")
						.setupNamed(120, 1_000L)
						.setIcon(ModItems.crystal_xen_unstable)
						.inputItems(new ComparableStack(ModItems.crystal_xen, 1))
						.inputFluids(new FluidStack(Fluids.RADIOSOLVENT, 1_000))
						.outputItems(new ChanceOutput(new ItemStack(ModItems.crystal_xen_unstable, 1), 0.35F)));
		LargeChemicalFactoryRecipes.invalidate();
	}

	/**
	 * 锆钛耐蚀合金（Zircaloy-Ti）回转炉专属冶炼配方（严禁坩埚合炼）：
	 * <ul>
	 *   <li>顶吹氧高产版（排在前面优先匹配）：2× 锆 + 2× 钛 + 1× 铍 + 250 mB 氧气 → 6 锭熔体（140t / 150 steam）；</li>
	 *   <li>基础无流体版：2× 锆 + 2× 钛 + 1× 铍 → 4 锭熔体（200t / 200 steam）。</li>
	 * </ul>
	 */
	public static void addZircaloyTiRotaryRecipes() {
		if(MNGAMetals.MAT_ZIRCALOY_TI == null || RotaryFurnaceRecipes.recipes == null) return;

		boolean hasOxygen = false;
		boolean hasPlain = false;
		for(RotaryFurnaceRecipes.RotaryFurnaceRecipe r : RotaryFurnaceRecipes.recipes) {
			if(r == null || r.output == null || r.output.material != MNGAMetals.MAT_ZIRCALOY_TI) continue;
			if(r.fluid != null && r.fluid.type == Fluids.OXYGEN) hasOxygen = true;
			if(r.fluid == null) hasPlain = true;
		}

		// 吹氧高产版必须排在无流体基础版之前，避免 fluid == null 截胡
		if(!hasOxygen && Fluids.OXYGEN != null) {
			RotaryFurnaceRecipes.recipes.add(new RotaryFurnaceRecipes.RotaryFurnaceRecipe(
					new MaterialStack(MNGAMetals.MAT_ZIRCALOY_TI, INGOT.q(6)), 140, 150,
					new FluidStack(Fluids.OXYGEN, 250),
					new OreDictStack(com.hbm.inventory.OreDictManager.ZR.ingot(), 2),
					new OreDictStack(com.hbm.inventory.OreDictManager.TI.ingot(), 2),
					new OreDictStack(com.hbm.inventory.OreDictManager.BE.ingot(), 1)));
		}
		if(!hasPlain) {
			RotaryFurnaceRecipes.recipes.add(new RotaryFurnaceRecipes.RotaryFurnaceRecipe(
					new MaterialStack(MNGAMetals.MAT_ZIRCALOY_TI, INGOT.q(4)), 200, 200,
					new OreDictStack(com.hbm.inventory.OreDictManager.ZR.ingot(), 2),
					new OreDictStack(com.hbm.inventory.OreDictManager.TI.ingot(), 2),
					new OreDictStack(com.hbm.inventory.OreDictManager.BE.ingot(), 1)));
		}
	}

	/**
	 * 锆钛耐蚀合金装配机配方（电弧电极 + 高性价比热工/耐高温耗材路线）：
	 * <ul>
	 *   <li>锆钛耐蚀电弧电极（1000 耐久）：2× 锆钛铸板 + 2× 锆钛管 + 4× 石墨粉；</li>
	 *   <li>压水堆热交换器高产版 ×6：2× 锆钛管 + 2× 铜铸板 + 1× 电动马达；</li>
	 *   <li>耐火砖批量产线 ×24：1× 锆钛板 + 8× 黏土球 + 4× 石棉粉 + 4× 任意焦炭/煤炭粉。</li>
	 * </ul>
	 */
	public static void addZircaloyTiAssemblyRecipes() {
		if(AssemblyMachineRecipes.INSTANCE == null) return;

		if(ModItems.zircaloy_ti_electrode != null && ModItems.plate_cast_zircaloy_ti != null
				&& ModItems.pipe_zircaloy_ti != null && ModItems.powder_graphite != null
				&& !hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.assembly.zircaloyElectrode")) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE,
					new GenericRecipe("makentmgreatagain.assembly.zircaloyElectrode")
							.setup(200, 1_500L)
							.setIcon(ModItems.zircaloy_ti_electrode)
							.outputItems(new ItemStack(ModItems.zircaloy_ti_electrode, 1))
							.inputItems(
									new ComparableStack(ModItems.plate_cast_zircaloy_ti, 2),
									new ComparableStack(ModItems.pipe_zircaloy_ti, 2),
									new ComparableStack(ModItems.powder_graphite, 4)));
		}

		if(ModItems.pipe_zircaloy_ti != null && com.hbm.blocks.ModBlocks.pwr_heatex != null
				&& !hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.assembly.zircaloyPwrHeatex")) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE,
					new GenericRecipe("makentmgreatagain.assembly.zircaloyPwrHeatex")
							.setupNamed(180, 600L)
							.setIcon(Item.getItemFromBlock(com.hbm.blocks.ModBlocks.pwr_heatex))
							.outputItems(new ItemStack(com.hbm.blocks.ModBlocks.pwr_heatex, 6))
							.inputItems(
									new ComparableStack(ModItems.pipe_zircaloy_ti, 2),
									new OreDictStack(CU.plateCast(), 2),
									new ComparableStack(com.hbm.items.ModItems.motor, 1)));
		}

		if(ModItems.plate_zircaloy_ti != null && com.hbm.items.ModItems.ingot_firebrick != null
				&& com.hbm.items.ModItems.powder_asbestos != null
				&& !hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.assembly.zircaloyFirebrick")) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE,
					new GenericRecipe("makentmgreatagain.assembly.zircaloyFirebrick")
							.setupNamed(120, 400L)
							.setIcon(com.hbm.items.ModItems.ingot_firebrick)
							.outputItems(new ItemStack(com.hbm.items.ModItems.ingot_firebrick, 24))
							.inputItems(
									new ComparableStack(ModItems.plate_zircaloy_ti, 1),
									new ComparableStack(Items.clay_ball, 8),
									new ComparableStack(com.hbm.items.ModItems.powder_asbestos, 4),
									new OreDictStack(ANY_COKE.dust(), 4)));
		}
	}

	/**
	 * 磷酸铁锂电池（LiFePO4）化工厂配方：
	 * 24× 锂粉 + 12× 铁粉 + 24× 聚合物 + 8000 mB 磷酸 → 1× 磷酸铁锂电池（25 kHE/t 放电 / 450 MHE）。
	 */
	public static void addAddonBatteryChemRecipes() {
		if(ChemicalPlantRecipes.INSTANCE == null) return;
		if(ModItems.addon_battery_pack == null) return;
		FluidType h3po4 = addonFluid(ModFluids.PHOSPHORIC_ACID);
		if(h3po4 == null) return;
		if(hasChemRecipe("makentmgreatagain.chem.battery_lfp")) return;

		RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE,
				new GenericRecipe("makentmgreatagain.chem.battery_lfp")
						.setup(100, 5_000L)
						.inputItems(
								new OreDictStack(LI.dust(), 24),
								new OreDictStack(IRON.dust(), 12),
								new OreDictStack(ANY_PLASTIC.ingot(), 24))
						.inputFluids(new FluidStack(h3po4, 8_000))
						.outputItems(new ItemStack(ModItems.addon_battery_pack, 1,
								com.makentmgreatagain.items.ItemAddonBatteryPack.EnumAddonBatteryPack.BATTERY_LFP.ordinal())));
		LargeChemicalFactoryRecipes.invalidate();
	}

	/**
	 * 锆钛电容器装配机配方：
	 * 12× 聚合物 + 6× 橡胶 + 16× 致密锆钛线 + 16× 致密铌线 → 1× 锆钛电容器（250 kHE/t 充放 / 150 MHE）。
	 */
	public static void addAddonBatteryAssemblyRecipes() {
		if(AssemblyMachineRecipes.INSTANCE == null) return;
		if(ModItems.addon_battery_pack == null) return;
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, "makentmgreatagain.ass.capacitor_zircaloy_ti")) return;

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE,
				new GenericRecipe("makentmgreatagain.ass.capacitor_zircaloy_ti")
						.setup(100, 5_000L)
						.outputItems(new ItemStack(ModItems.addon_battery_pack, 1,
								com.makentmgreatagain.items.ItemAddonBatteryPack.EnumAddonBatteryPack.CAPACITOR_ZIRCALOY_TI.ordinal()))
						.inputItems(
								new OreDictStack(ANY_PLASTIC.ingot(), 12),
								new OreDictStack(RUBBER.ingot(), 6),
								new OreDictStack("wireDenseZircaloyTi", 16),
								new OreDictStack(NB.wireDense(), 16)));
	}

	/**
	 * 火山玄武岩及装饰变体粉碎：1× 玄武岩 / 平滑玄武岩 / 抛光玄武岩 / 玄武岩砖（含瓷砖变体） → 4× 玄武岩粉
	 * （供酸化结晶器高产铝土矿，对齐原版石灰石粉碎倍率；各变体在工作台/熔炉间均为 1:1 互转，无刷料）。
	 */
	public static void addBasaltShredderRecipe() {
		if(ModItems.powder_basalt == null || ShredderRecipes.shredderRecipes == null) return;
		net.minecraft.block.Block[] variants = new net.minecraft.block.Block[] {
			com.hbm.blocks.ModBlocks.basalt,
			com.hbm.blocks.ModBlocks.basalt_smooth,
			com.hbm.blocks.ModBlocks.basalt_polished,
			com.hbm.blocks.ModBlocks.basalt_brick,
			com.hbm.blocks.ModBlocks.basalt_tiles
		};
		boolean changed = false;
		for(net.minecraft.block.Block b : variants) {
			if(b == null) continue;
			ComparableStack key = new ComparableStack(b).makeSingular();
			ItemStack existing = ShredderRecipes.shredderRecipes.get(key);
			if(existing == null || existing.getItem() != ModItems.powder_basalt || existing.stackSize != 4) {
				ShredderRecipes.shredderRecipes.put(key, new ItemStack(ModItems.powder_basalt, 4));
				changed = true;
			}
		}
		if(changed) {
			ShredderRecipes.neiShredderRecipes = null;
		}
	}

	/**
	 * 火山玄武岩酸蚀风化制铝土矿（酸化结晶器 {@link CrystallizerRecipes}，不占用化工厂）：
	 * <ul>
	 *   <li>基础粉碎酸淋线（固体键为 {@code powder_basalt}，统一 {@code setReq(2)}，合 1 玄武岩 → 4 铝土矿）：
	 *       <ul>
	 *         <li>常规硫酸：2× 玄武岩粉 + 500 mB 硫酸 → 2× 铝土矿（100t，+10% 产能升级）；</li>
	 *         <li>欧罗巴酸海：2× 玄武岩粉 + 500 mB 酸腐核海水 → 2× 铝土矿（60t，+10% 产能升级）。</li>
	 *       </ul>
	 *   </li>
	 *   <li>高阶精制萃矿剂直浸线（固体键为 {@code ModBlocks.basalt}，{@code setReq(1)}，与玄武岩粉键完全分离）：
	 *       1× 玄武岩 + 2000 mB 精制萃矿剂 → 8× 铝土矿（120t，+10% 产能升级）。</li>
	 * </ul>
	 * <p>下游直接接入 HBM 原版「工业搅拌机 → 分馏塔 → 铝酸钠/红泥 → 回转炉/流体电解机」整套拜耳法产线。</p>
	 */
	public static void addBasaltBauxiteCrystallizerRecipes() {
		if(com.hbm.blocks.ModBlocks.basalt == null || com.hbm.blocks.ModBlocks.stone_resource == null) return;
		int bauxiteMeta = com.hbm.blocks.BlockEnums.EnumStoneType.BAUXITE.ordinal();

		// 1) 玄武岩粉 + 硫酸 / 酸腐核海水（统一 setReq(2)）
		if(ModItems.powder_basalt != null) {
			ComparableStack powderKey = new ComparableStack(ModItems.powder_basalt);
			if(Fluids.SULFURIC_ACID != null) {
				CrystallizerRecipes.CrystallizerRecipe sulfuricRecipe =
						new CrystallizerRecipes.CrystallizerRecipe(
								new ItemStack(com.hbm.blocks.ModBlocks.stone_resource, 2, bauxiteMeta), 100)
								.setReq(2)
								.prod(0.1F);
				CrystallizerRecipes.registerRecipe(powderKey, sulfuricRecipe, new FluidStack(Fluids.SULFURIC_ACID, 500));
			}
			// 欧罗巴酸腐核海水支线（2× 玄武岩粉 + 500 mB 酸腐核海水 → 2× 铝土矿）已移交 EuropaSaveRecipeController 管控
		}

		// 2) 整块玄武岩 + 精制萃矿剂（setReq(1)）：1× 玄武岩 + 2000 mB 精制萃矿剂 → 8× 铝土矿
		FluidType reformSolvent = addonFluid(ModFluids.REFORM_SOLVENT);
		if(reformSolvent != Fluids.NONE) {
			CrystallizerRecipes.CrystallizerRecipe solventRecipe =
					new CrystallizerRecipes.CrystallizerRecipe(
							new ItemStack(com.hbm.blocks.ModBlocks.stone_resource, 8, bauxiteMeta), 120)
							.setReq(1)
							.prod(0.1F);
			CrystallizerRecipes.registerRecipe(new ComparableStack(com.hbm.blocks.ModBlocks.basalt),
					solventRecipe, new FluidStack(reformSolvent, 2_000));
		}
	}

	/**
	 * 工业酸洗洗矿机（A.O.W.）装配机配方（双模式）：
	 * <ul>
	 *   <li>普通模式：8× 钛板 + 4× 锆钛合金铸造板 + 4× 橡胶 + 3× Desh马达 + 2× 集成电路板；</li>
	 *   <li>昂贵模式：8× 钛板 + 4× 锆钛合金铸造板 + 4× 橡胶 + 6× Desh马达 + 1× 大型电路板 + 3× 铆接固定钢板。</li>
	 * </ul>
	 */
	public static void addAcidOreWasherAssemblyRecipe() {
		if(AssemblyMachineRecipes.INSTANCE == null || ModBlocks.machine_acid_ore_washer == null
				|| ModItems.plate_cast_zircaloy_ti == null) return;
		String key = "makentmgreatagain.ass.acid_ore_washer";
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, key)) return;
		GenericRecipe recipe = new GenericRecipe(key)
				.setup(240, 500L)
				.outputItems(new ItemStack(ModBlocks.machine_acid_ore_washer, 1))
				.inputItems(
						new OreDictStack(TI.plate(), 8),
						new ComparableStack(ModItems.plate_cast_zircaloy_ti, 4),
						new OreDictStack(RUBBER.ingot(), 4),
						new ComparableStack(com.hbm.items.ModItems.motor_desh, 3),
						new ComparableStack(com.hbm.items.ModItems.circuit, 2, EnumCircuitType.BASIC));

		if(GeneralConfig.enableExpensiveMode) {
			recipe.inputItems(
					new OreDictStack(TI.plate(), 8),
					new ComparableStack(ModItems.plate_cast_zircaloy_ti, 4),
					new OreDictStack(RUBBER.ingot(), 4),
					new ComparableStack(com.hbm.items.ModItems.motor_desh, 6),
					new ComparableStack(com.hbm.items.ModItems.item_expensive, 1, EnumExpensiveType.CIRCUIT),
					new ComparableStack(com.hbm.items.ModItems.item_expensive, 3, EnumExpensiveType.STEEL_PLATING));
		}

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, recipe);
	}

	/**
	 * 地下开采钻装配机配方（双模式）：
	 * <ul>
	 *   <li>普通模式：1× Desh马达 + 1× 铍制飞轮 + 8× 锆钛合金焊接板 + 8× 高速钢管 + 16× 铸造钨板；</li>
	 *   <li>昂贵模式：2× Desh马达 + 1× 铍制飞轮 + 8× 锆钛合金焊接板 + 8× 高速钢管 + 16× 铸造钨板 + 3× 铆接固定钢板。</li>
	 * </ul>
	 */
	public static void addUndergroundDrillAssemblyRecipe() {
		if(AssemblyMachineRecipes.INSTANCE == null || ModBlocks.underground_drill == null
				|| ModItems.plate_welded_zircaloy_ti == null) return;
		String key = "makentmgreatagain.ass.underground_drill";
		if(hasGenericRecipe(AssemblyMachineRecipes.INSTANCE, key)) return;
		GenericRecipe recipe = new GenericRecipe(key)
				.setup(400, 100L)
				.outputItems(new ItemStack(ModBlocks.underground_drill, 1))
				.inputItems(
						new ComparableStack(com.hbm.items.ModItems.motor_desh, 1),
						new ComparableStack(com.hbm.items.ModItems.flywheel_beryllium, 1),
						new ComparableStack(ModItems.plate_welded_zircaloy_ti, 8),
						new OreDictStack(DURA.pipe(), 8),
						new OreDictStack(W.plateCast(), 16));

		if(GeneralConfig.enableExpensiveMode) {
			recipe.inputItems(
					new ComparableStack(com.hbm.items.ModItems.motor_desh, 2),
					new ComparableStack(com.hbm.items.ModItems.flywheel_beryllium, 1),
					new ComparableStack(ModItems.plate_welded_zircaloy_ti, 8),
					new OreDictStack(DURA.pipe(), 8),
					new OreDictStack(W.plateCast(), 16),
					new ComparableStack(com.hbm.items.ModItems.item_expensive, 3, EnumExpensiveType.STEEL_PLATING));
		}

		RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE, recipe);
	}

	/**
	 * Eeloo 硫化精矿 & 铜铁冰铜渣 高炉直炼配方（兼容原版高炉与电力高炉，0 化工厂）：
	 * <ul>
	 *   <li>2× Eeloo硫化精矿 + 2× 沙子 → 3× 铜锭 + 3× 铁锭（600t）；</li>
	 *   <li>2× Eeloo硫化精矿 + 1× 助熔剂 → 5× 铜锭 + 5× 铁锭（600t）；</li>
	 *   <li>2× 铜铁冰铜渣 + 1× 助熔剂 → 5× 铜锭 + 5× 铁锭（500t）。</li>
	 * </ul>
	 */
	public static void addEelooSulfideBlastRecipes() {
		if(BlastFurnaceRecipesNT.INSTANCE == null) return;
		if(ModItems.eeloo_sulfide_concentrate != null) {
			if(!hasGenericRecipe(BlastFurnaceRecipesNT.INSTANCE, "makentmgreatagain.blast.eeloo_sulfide_sand")) {
				RecipeRegistrar.add(BlastFurnaceRecipesNT.INSTANCE,
						(GenericRecipeNoPower) new GenericRecipeNoPower("makentmgreatagain.blast.eeloo_sulfide_sand")
								.setNamed()
								.setDuration(600)
								.inputItems(
										new ComparableStack(ModItems.eeloo_sulfide_concentrate, 2),
										new OreDictStack(KEY_SAND, 2))
								.outputItems(
										new ItemStack(com.hbm.items.ModItems.ingot_copper, 3),
										new ItemStack(Items.iron_ingot, 3)));
			}
			if(!hasGenericRecipe(BlastFurnaceRecipesNT.INSTANCE, "makentmgreatagain.blast.eeloo_sulfide_flux")) {
				RecipeRegistrar.add(BlastFurnaceRecipesNT.INSTANCE,
						(GenericRecipeNoPower) new GenericRecipeNoPower("makentmgreatagain.blast.eeloo_sulfide_flux")
								.setNamed()
								.setDuration(600)
								.inputItems(
										new ComparableStack(ModItems.eeloo_sulfide_concentrate, 2),
										new ComparableStack(com.hbm.items.ModItems.powder_flux, 1))
								.outputItems(
										new ItemStack(com.hbm.items.ModItems.ingot_copper, 5),
										new ItemStack(Items.iron_ingot, 5)));
			}
		}
		if(ModItems.copper_iron_matte != null
				&& !hasGenericRecipe(BlastFurnaceRecipesNT.INSTANCE, "makentmgreatagain.blast.copper_iron_matte")) {
			RecipeRegistrar.add(BlastFurnaceRecipesNT.INSTANCE,
					(GenericRecipeNoPower) new GenericRecipeNoPower("makentmgreatagain.blast.copper_iron_matte")
							.setNamed()
							.setDuration(500)
							.inputItems(
									new ComparableStack(ModItems.copper_iron_matte, 2),
									new ComparableStack(com.hbm.items.ModItems.powder_flux, 1))
							.outputItems(
									new ItemStack(com.hbm.items.ModItems.ingot_copper, 5),
									new ItemStack(Items.iron_ingot, 5)));
		}
	}

	private static boolean hasPyroRecipeForItemAndFluid(Item item, FluidType fluid) {
		if(item == null || PyroOvenRecipes.recipes == null) return true;
		for(PyroOvenRecipes.PyroOvenRecipe rec : PyroOvenRecipes.recipes) {
			if(rec.inputItem instanceof ComparableStack && ((ComparableStack) rec.inputItem).item == item) {
				FluidType f = (rec.inputFluid != null) ? rec.inputFluid.type : null;
				if(f == fluid) return true;
			}
		}
		return false;
	}

	/**
	 * Eeloo 硫化精矿热解炉氧化焙烧提产（副产二氧化硫，0 化工厂）：
	 * <ul>
	 *   <li>氧气焙烧：2× Eeloo硫化精矿 + 500 mB 氧气 → 4× 铜铁冰铜渣 + 500 mB 二氧化硫（160t）；</li>
	 *   <li>精制萃矿剂提产：2× Eeloo硫化精矿 + 1000 mB 精制萃矿剂 → 6× 铜铁冰铜渣 + 500 mB 二氧化硫（180t）。</li>
	 * </ul>
	 */
	public static void addEelooSulfidePyroRecipes() {
		if(ModItems.eeloo_sulfide_concentrate == null || ModItems.copper_iron_matte == null) return;
		FluidType so2 = addonFluid(ModFluids.SULFUR_DIOXIDE);

		if(Fluids.OXYGEN != null && !hasPyroRecipeForItemAndFluid(ModItems.eeloo_sulfide_concentrate, Fluids.OXYGEN)) {
			PyroOvenRecipes.PyroOvenRecipe r = new PyroOvenRecipes.PyroOvenRecipe(160);
			com.makentmgreatagain.compat.HBMVersionCompat.pyroIn(r, new ComparableStack(ModItems.eeloo_sulfide_concentrate, 2));
			com.makentmgreatagain.compat.HBMVersionCompat.pyroIn(r, new FluidStack(Fluids.OXYGEN, 500));
			r.out(new ItemStack(ModItems.copper_iron_matte, 4));
			if(so2 != Fluids.NONE) r.out(new FluidStack(so2, 500));
			PyroOvenRecipes.recipes.add(r);
		}

		FluidType reformSolvent = addonFluid(ModFluids.REFORM_SOLVENT);
		if(reformSolvent != Fluids.NONE && !hasPyroRecipeForItemAndFluid(ModItems.eeloo_sulfide_concentrate, reformSolvent)) {
			PyroOvenRecipes.PyroOvenRecipe r = new PyroOvenRecipes.PyroOvenRecipe(180);
			com.makentmgreatagain.compat.HBMVersionCompat.pyroIn(r, new ComparableStack(ModItems.eeloo_sulfide_concentrate, 2));
			com.makentmgreatagain.compat.HBMVersionCompat.pyroIn(r, new FluidStack(reformSolvent, 1_000));
			r.out(new ItemStack(ModItems.copper_iron_matte, 6));
			if(so2 != Fluids.NONE) r.out(new FluidStack(so2, 500));
			PyroOvenRecipes.recipes.add(r);
		}
	}

	/**
	 * 铜铁冰铜渣离心双收（工业离心机 + 大型离心机同步收录）：
	 * 1× 铜铁冰铜渣 → 3× 铜粉 + 3× 铁粉 + 1× 硫粉（大型离心机 4× 批量加速）。
	 */
	public static void addEelooSulfideCentrifugeRecipes() {
		if(ModItems.copper_iron_matte == null) return;
		ComparableStack key = new ComparableStack(ModItems.copper_iron_matte, 1);
		if(!CentrifugeRecipes.recipes.containsKey(key)) {
			CentrifugeRecipes.recipes.put(key, new ItemStack[] {
				new ItemStack(com.hbm.items.ModItems.powder_copper, 3),
				new ItemStack(com.hbm.items.ModItems.powder_iron, 3),
				new ItemStack(com.hbm.items.ModItems.sulfur, 1)
			});
		}
		if(!hasCentrifugeItem(ModItems.copper_iron_matte)) {
			LargeCentrifugeRecipes.RECIPES.add(new CentrifugeRecipe()
				.items(new ComparableStack(ModItems.copper_iron_matte, 4))
				.outItems(
					new ItemStack(com.hbm.items.ModItems.powder_copper, 12),
					new ItemStack(com.hbm.items.ModItems.powder_iron, 12),
					new ItemStack(com.hbm.items.ModItems.sulfur, 4))
				.power(12_000L).duration(100));
		}
	}

	/**
	 * 铜铁冰铜渣回转炉专精吹炼（按需求自由定向吹出大锅熔融铜或熔融铁）：
	 * <ul>
	 *   <li>石英吹炼主产铜：2× 铜铁冰铜渣 + 2× 石英粉 + 500 mB 氧气 → 16 锭熔融铜（180t / 120 steam）；</li>
	 *   <li>碳热还原主产铁：2× 铜铁冰铜渣 + 2× 任意焦炭粉 + 2× 助熔剂 → 16 锭熔融铁（180t / 120 steam）。</li>
	 * </ul>
	 */
	public static void addEelooSulfideRotaryRecipes() {
		if(ModItems.copper_iron_matte == null || RotaryFurnaceRecipes.recipes == null) return;
		if(Fluids.OXYGEN != null) {
			addRotaryIfMissing(
					new MaterialStack(Mats.MAT_COPPER, INGOT.q(16)), 180, 120,
					new FluidStack(Fluids.OXYGEN, 500),
					new ComparableStack(ModItems.copper_iron_matte, 2),
					new OreDictStack(NETHERQUARTZ.dust(), 2));
		}
		addRotaryIfMissing(
				new MaterialStack(Mats.MAT_IRON, INGOT.q(16)), 180, 120,
				null,
				new ComparableStack(ModItems.copper_iron_matte, 2),
				new OreDictStack(ANY_COKE.dust(), 2),
				new ComparableStack(com.hbm.items.ModItems.powder_flux, 2));
	}

	/**
	 * 可燃冰混合物分馏塔气液分离（100 mB 基准，NEI ×10 显示）：
	 * 100 mB 可燃冰混合物 → 200 mB 天然气 + 35 mB 水（水合物降压膨化释放大量气体）。
	 */
	public static void addGasHydrateFractionRecipe() {
		FluidType mix = addonFluid(ModFluids.METHANE_HYDRATE_MIX);
		if(mix == Fluids.NONE || Fluids.GAS == null || Fluids.WATER == null) return;
		if(FractionRecipes.fractions == null || FractionRecipes.fractions.containsKey(mix)) return;
		FractionRecipes.fractions.put(mix, new Pair<FluidStack, FluidStack>(
				new FluidStack(Fluids.GAS, 200),
				new FluidStack(Fluids.WATER, 35)));
	}

	/**
	 * 可燃冰混合物化工厂加热脱水分馏（大化工同步收录）：
	 * 1000 mB 可燃冰混合物 + 200 mB 蒸汽 → 2400 mB 天然气 + 400 mB 石油气 + 300 mB 水。
	 */
	public static void addGasHydrateChemicalRecipe() {
		FluidType mix = addonFluid(ModFluids.METHANE_HYDRATE_MIX);
		if(mix == Fluids.NONE || ChemicalPlantRecipes.INSTANCE == null) return;
		if(Fluids.GAS == null || Fluids.PETROLEUM == null || Fluids.WATER == null || Fluids.STEAM == null) return;
		if(hasChemRecipe("makentmgreatagain.chem.gas_hydrate_separate")) return;
		RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.gas_hydrate_separate")
				.setupNamed(80, 200L)
				.setIcon(ItemFluidIcon.make(Fluids.GAS, 2_400))
				.inputFluids(
						new FluidStack(mix, 1_000),
						new FluidStack(Fluids.STEAM, 200))
				.outputFluids(
						new FluidStack(Fluids.GAS, 2_400),
						new FluidStack(Fluids.PETROLEUM, 400),
						new FluidStack(Fluids.WATER, 300)));
	}

	/** 可燃雪球 ↔ 可燃雪块 工作台合成（4× 可燃雪球 = 1× 可燃雪块；1× 可燃雪块可拆回 4× 可燃雪球）。 */
	private static void addFlammableSnowCraftingRecipes() {
		if(ModItems.flammable_snowball == null || ModBlocks.flammable_snow_block == null) return;
		GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ModBlocks.flammable_snow_block, 1),
				"SS", "SS",
				'S', ModItems.flammable_snowball));
		GameRegistry.addRecipe(new ShapelessOreRecipe(new ItemStack(ModItems.flammable_snowball, 4),
				new ItemStack(ModBlocks.flammable_snow_block, 1)));
	}

	/** 搅拌机：1× 可燃雪块 + 200 mB 蒸汽 → 1000 mB 天然气。 */
	public static void addFlammableSnowMixerRecipe() {
		if(ModBlocks.flammable_snow_block == null || Fluids.STEAM == null || Fluids.GAS == null) return;
		AddonMixerRecipe recipe = new AddonMixerRecipe(1_000, 60);
		recipe.input1 = new FluidStack(Fluids.STEAM, 200);
		recipe.solidInput = new ComparableStack(ModBlocks.flammable_snow_block, 1);
		appendMixerRecipe(Fluids.GAS, recipe);
	}

	/** 化工厂 / 大型化工厂：1× 可燃雪块 + 200 mB 蒸汽 → 1000 mB 天然气。 */
	public static void addFlammableSnowChemicalRecipe() {
		if(ModBlocks.flammable_snow_block == null || ChemicalPlantRecipes.INSTANCE == null) return;
		if(Fluids.STEAM == null || Fluids.GAS == null) return;
		if(hasChemRecipe("makentmgreatagain.chem.flammable_snow_gas")) return;
		RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE, new GenericRecipe("makentmgreatagain.chem.flammable_snow_gas")
				.setupNamed(60, 100L)
				.setIcon(ItemFluidIcon.make(Fluids.GAS, 1_000))
				.inputItems(new ComparableStack(ModBlocks.flammable_snow_block, 1))
				.inputFluids(new FluidStack(Fluids.STEAM, 200))
				.outputFluids(new FluidStack(Fluids.GAS, 1_000)));
	}

	/** 热解炉：1× 可燃雪块 → 1000 mB 天然气。 */
	public static void addFlammableSnowPyroRecipe() {
		if(ModBlocks.flammable_snow_block == null || Fluids.GAS == null || PyroOvenRecipes.recipes == null) return;
		Item snowItem = Item.getItemFromBlock(ModBlocks.flammable_snow_block);
		if(snowItem == null || hasPyroRecipeForItemAndFluid(snowItem, null)) return;
		PyroOvenRecipes.PyroOvenRecipe r = new PyroOvenRecipes.PyroOvenRecipe(80);
		com.makentmgreatagain.compat.HBMVersionCompat.pyroIn(r, new ComparableStack(ModBlocks.flammable_snow_block, 1));
		r.out(new FluidStack(Fluids.GAS, 1_000));
		PyroOvenRecipes.recipes.add(r);
	}
}
