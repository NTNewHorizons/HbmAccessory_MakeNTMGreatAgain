package com.makentmgreatagain.init;

import com.hbm.blocks.ModSoundTypes;
import com.hbm.items.block.ItemBlockBase;
import com.hbm.items.block.ItemBlockBlastInfo;
import com.hbm.lib.RefStrings;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.block.BlockSaltContainGravel;
import com.makentmgreatagain.block.BlockSaltContainRedSand;
import com.makentmgreatagain.block.BlockSaltContainSand;
import com.makentmgreatagain.blocks.BlockAdvancedAlloy;
import com.makentmgreatagain.blocks.BlockFluidCooler;
import com.makentmgreatagain.blocks.BlockMachineDrain;
import com.makentmgreatagain.blocks.BlockAlloyShredder;
import com.makentmgreatagain.blocks.BlockCoreFissure;
import com.makentmgreatagain.blocks.BlockCoreLavaExtractor;
import com.makentmgreatagain.blocks.BlockExhaustTreatmentUnit;
import com.makentmgreatagain.blocks.BlockHeatRecoverySteamGenerator;
import com.makentmgreatagain.blocks.BlockHotGasDuct;
import com.makentmgreatagain.blocks.BlockIndustrialGasTurbine;
import com.makentmgreatagain.blocks.BlockLargeThermalPowerStation;
import com.makentmgreatagain.blocks.BlockStellarator;
import com.makentmgreatagain.blocks.BlockLargeCentrifuge;
import com.makentmgreatagain.blocks.BlockThrex;
import com.makentmgreatagain.blocks.BlockThrexShieldBrick;
import com.makentmgreatagain.blocks.BlockThrexShieldGlass;
import com.makentmgreatagain.blocks.BlockThrexSlab;
import com.makentmgreatagain.blocks.BlockThrexStairs;
import com.makentmgreatagain.blocks.BlockWirelessStation;
import com.makentmgreatagain.blocks.BlockXenCrystal;
import com.makentmgreatagain.blocks.BlockArcHeater;
import com.makentmgreatagain.blocks.BlockBat9000Reborn;
import com.makentmgreatagain.blocks.BlockLargeCatalyticChemicalFactory;
import com.makentmgreatagain.blocks.BlockDeepSeaNodule;
import com.makentmgreatagain.blocks.BlockElectrolyzerReborn;
import com.makentmgreatagain.blocks.BlockElectricBlastFurnace;
import com.makentmgreatagain.blocks.BlockElectricBoiler;
import com.makentmgreatagain.blocks.BlockEmptyDeepSeaNodule;
import com.makentmgreatagain.blocks.BlockEnvironmentPump;
import com.makentmgreatagain.blocks.BlockHeatexReborn;
import com.makentmgreatagain.blocks.BlockHybridCatalyticFractionTower;
import com.makentmgreatagain.blocks.BlockIronMassStorage;
import com.makentmgreatagain.blocks.BlockNuclearExplosionGenerator;
import com.makentmgreatagain.blocks.BlockOreLeadZinc;
import com.makentmgreatagain.blocks.BlockOreRefractoryGold;
import com.makentmgreatagain.blocks.BlockOreScheelite;
import com.makentmgreatagain.blocks.BlockPipeAnchorAdvanced;
import com.makentmgreatagain.blocks.BlockPlasmaHeater;
import com.makentmgreatagain.blocks.BlockRiserPipe;
import com.makentmgreatagain.blocks.BlockRiserRig;
import com.makentmgreatagain.blocks.BlockStorageMetal;
import com.makentmgreatagain.blocks.BlockAddonBattery;
import com.makentmgreatagain.blocks.BlockAddonCapacitor;
import com.makentmgreatagain.blocks.BatteryCellSpec;
import com.makentmgreatagain.blocks.BlockEelooPorous;
import com.makentmgreatagain.blocks.BlockFlammableSnow;
import com.makentmgreatagain.blocks.BlockGasHydrateDeposit;
import com.makentmgreatagain.tileentity.TileEntityAlloyShredder;
import com.makentmgreatagain.tileentity.TileEntityFluidCooler;
import com.makentmgreatagain.tileentity.TileEntityMachineDrain;
import com.makentmgreatagain.tileentity.TileEntityArcHeater;
import com.makentmgreatagain.tileentity.TileEntityWirelessStation;
import com.makentmgreatagain.tileentity.TileEntityCoreLavaExtractor;
import com.makentmgreatagain.tileentity.TileEntityExhaustTreatmentUnit;
import com.makentmgreatagain.tileentity.TileEntityHeatRecoverySteamGenerator;
import com.makentmgreatagain.tileentity.TileEntityHotGasDuct;
import com.makentmgreatagain.tileentity.TileEntityIndustrialGasTurbine;
import com.makentmgreatagain.tileentity.TileEntityLargeThermalPowerStation;
import com.makentmgreatagain.tileentity.TileEntityLargeThermalPowerStationPort;
import com.makentmgreatagain.tileentity.TileEntityStellarator;
import com.makentmgreatagain.tileentity.TileEntityPlasmaHeater;
import com.makentmgreatagain.tileentity.TileEntityLargeCentrifuge;
import com.makentmgreatagain.tileentity.TileEntityBat9000Reborn;
import com.makentmgreatagain.tileentity.TileEntityLargeCatalyticChemicalFactory;
import com.makentmgreatagain.tileentity.TileEntityLargeCatalyticChemicalFactoryPort;
import com.makentmgreatagain.tileentity.TileEntityElectricBlastFurnace;
import com.makentmgreatagain.tileentity.TileEntityElectricBlastFurnacePort;
import com.makentmgreatagain.tileentity.TileEntityElectricBoiler;
import com.makentmgreatagain.tileentity.TileEntityDeepSeaNodule;
import com.makentmgreatagain.tileentity.TileEntityElectrolyzerReborn;
import com.makentmgreatagain.tileentity.TileEntityEnvironmentPump;
import com.makentmgreatagain.tileentity.TileEntityHeatexReborn;
import com.makentmgreatagain.tileentity.TileEntityHybridCatalyticFractionTower;
import com.makentmgreatagain.tileentity.TileEntityIronMassStorage;
import com.makentmgreatagain.tileentity.TileEntityNuclearExplosionGenerator;
import com.makentmgreatagain.tileentity.TileEntityNuclearExplosionGeneratorPort;
import com.makentmgreatagain.tileentity.TileEntityPipeAnchorAdvanced;
import com.makentmgreatagain.tileentity.TileEntityRiserRig;
import com.makentmgreatagain.tileentity.TileEntityRiserPipe;

import java.util.HashMap;
import java.util.Map;

import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.item.ItemStack;

/**
 * 方块注册表（含多方块机器）。
 *
 * <h3>新增一个方块（照抄这段）</h3>
 * <pre>
 * // 1) 字段区
 * public static Block block_xxx;
 *
 * // 2) init() 里
 * block_xxx = new BlockXxx()
 *     .setBlockName("xxx")
 *     .setBlockTextureName("makentmgreatagain:xxx")
 *     .setHardness(5.0F)
 *     .setResistance(10.0F)
 *     .setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
 * block_xxx.setHarvestLevel("pickaxe", 2);   // 返回 void，不能链式
 * GameRegistry.registerBlock(block_xxx, "xxx");
 *
 * // 3) 有 TileEntity 就再注册一行
 * GameRegistry.registerTileEntity(TileEntityXxx.class, "makentmgreatagain.xxx");
 *
 * // 4) lang 用 tile.xxx.name（1.7.10 方块前缀是 tile.）+ 贴图 textures/blocks/xxx.png
 * </pre>
 *
 * <p>机器方块两种注册方式：默认 ItemBlock（普通）；{@code ItemBlockBase}
 * （掉落物要保留 NBT / 提示要显示存量时用，如储罐）。</p>
 *
 * <p>矿石只注册自己的独占矿辞，导出的 {@code oreLead} / {@code oreGold} / {@code oreTungsten}
 * 一律不注册 —— 一旦注册，别的模组和 HBM 离心机就会按普通矿消耗它，附属那条湿法线被直接跳过。</p>
 */
public class ModBlocks {

	public static Block block_advanced_alloy;
	/** 四材质的金属储存块（9 锭 = 1 块），耐摔合金块带四臂旋翼纹；锆钛块具高防爆与耐酸屏蔽 */
	public static Block block_helicopter, block_erbium, block_platinum, block_zircaloy_ti;
	/** 锆钛耐蚀防爆气密建筑套件：防爆装甲板 / 耐酸金属格栅 / 防爆观察窗 / 耐酸气密活板门 */
	public static Block zircaloy_armor_block, zircaloy_grate, zircaloy_window, zircaloy_trapdoor, barrel_zircaloy_ti;
	/** 模块化奇数截面蒸汽涡轮（3×3 ~ 15×15，无 GUI） */
	public static Block mturbine_casing, mturbine_blade, mturbine_port, mturbine_stator, mturbine_window;
	/** 铒玻璃与铒玻璃板（连接式淡粉色玻璃，参考 Threx 屏蔽玻璃） */
	public static Block glass_erbium, glass_erbium_pane;
	/** 亚历山大变色玻璃、变色玻璃板与光敏相变砖（多向色 CT / 仅可爆炸拆除） */
	public static Block alexandrite_glass, alexandrite_glass_pane, alexandrite_phase_brick;
	/** Threx 块：抗爆 450000、硬度 100（黑曜石两倍）、钻石镐等级；物品态在背包内给缓慢 III */
	public static Block block_threx;
	/** Threx 建材：高产量屏蔽砖、连接式屏蔽玻璃及衍生建材 */
	public static Block threx_shield_brick, threx_shield_glass;
	public static Block threx_slab, threx_double_slab, threx_stairs;
	public static Block threx_tile, threx_deco, threx_casing, threx_vessel;
	public static Block block_alloy_shredder;
	/** 大型储罐（重生版） */
	public static Block block_bat9000_reborn;
	/** 环境地下泵 */
	public static Block environment_pump;
	/** 无线充电站（一格、可旋转、背面接电） */
	public static Block wireless_station;
	/** 稳定X晶体簇（一格、六向附着、整簇立体渲染） */
	public static Block xen_crystal_cluster;
	/** 集成式换热加热器 */
	public static Block heatex_reborn;
	/** 流体冷却机（3×3×7 多方块，6 个电力/流体通用接口；目前只有外壳、储罐与接口，内部逻辑待实现） */
	public static Block machine_fluid_cooler;
	/** 混合催化分馏塔（5×5×6，8 个流体口） */
	public static Block machine_hybrid_catalytic_fraction_tower;
	/** 大型催化化工厂（8×4×8，36 个「流体 + 物品 + 电力」通用接口） */
	public static Block machine_large_catalytic_chemical_factory;
	/** 电力高炉（5×5×7，10 个「库存 + 电力 + 流体」通用接口） */
	public static Block machine_electric_blast_furnace;
	public static Block machine_nuclear_explosion_generator;
	/** 小型钢排液管（单方块，容量 1000 mB，四侧可接流体，顶底不可接） */
	public static Block machine_drain;
	/** 小型钨排液管（单方块，容量 2000 mB，钨色加深贴图） */
	public static Block machine_drain_tungsten;
	/** 可调节钢排液管（可控流量 1~50 mB/t） */
	public static Block machine_drain_adjustable_steel;
	/** 可调节钨排液管（可控流量 1~100 mB/t） */
	public static Block machine_drain_adjustable_tungsten;
	/** 电锅炉（单方块，off/on 双态，移植自原版 1.0.27） */
	public static Block machine_electric_boiler_off, machine_electric_boiler_on;
	/** 小型电解机 */
	public static Block electrolyzer_reborn;
	/** 电弧加热器 */
	public static Block arc_heater;
	/** 大型离心机（5×5×3，沿用旧版回旋加速器模型） */
	public static Block large_centrifuge;
	public static Block core_lava_extractor;
	/** 工业燃气轮机（4×13×4 外观多方块，左右各 4 个通用接口：电力输出 + 流体收发） */
	public static Block industrial_gas_turbine;
	public static Block heat_recovery_steam_generator;
	public static Block hot_gas_duct;
	/** 尾气处理装置（11×12×12 无 GUI 多方块，对接余热管道/余热锅炉） */
	public static Block exhaust_treatment_unit;
	/** 大型火力发电站（6×4×5 外观多方块，暂无交互） */
	public static Block large_thermal_power_station;
	/** 仿星器（31×29×9 外观多方块，上下各 5 个接口，暂无功能逻辑） */
	public static Block stellarator;
	public static Block plasma_heater;
	/** 超临界磁流体膨胀发电机（11×5×5 无 GUI 多方块） */
	public static Block supercritical_mhd_generator;
	/** 工业种植站（7×7×5 多方块） */
	public static Block industrial_cultivation_station;
	/** 流体传送器（单方块跨维流体传送） */
	public static Block xen_fluid_transceiver;
	/** 物品传送器（单方块跨维物品传送） */
	public static Block xen_item_transceiver;
	public static Block core_fissure;
	/** 高级管锚（25m） */
	public static Block pipe_anchor_advanced;
	/** 海面立管钻机（3×3×8 多方块，6 个通用接口） */
	public static Block riser_rig;
	public static Block riser_pipe;
	/** 地下开采钻（完整复刻 HBM 原版石油磕头机结构与动画） */
	public static Block underground_drill;
	/** 工业酸洗洗矿机（7×3×4 重工业酸洗选矿多方块，支持实时矿块与流体着色） */
	public static Block machine_acid_ore_washer;
	/** 铁质大规模存储单元（1000） */
	public static Block iron_mass_storage;
	/** 铅锌矿 */
	public static Block ore_leadzinc;
	/** 含砷金矿 */
	public static Block ore_refractory_gold;
	/** 白钨矿 */
	public static Block ore_scheelite;
	/** 铅锌矿（Duna 变体，只在火星 duna_rock 中生成） */
	public static Block ore_leadzinc_duna;
	/** 含砷金矿（Duna 变体） */
	public static Block ore_refractory_gold_duna;
	/** 白钨矿（Duna 变体） */
	public static Block ore_scheelite_duna;
	/** 铅锌矿（Eeloo 变体，嵌入 Eeloo岩石） */
	public static Block ore_leadzinc_eeloo;
	/** 含砷金矿（Eeloo 变体） */
	public static Block ore_refractory_gold_eeloo;
	/** 白钨矿（Eeloo 变体） */
	public static Block ore_scheelite_eeloo;
	/** 欧罗巴失联：以 Eeloo岩石 为底的 HBM 常规矿石、金属矿簇与亚历山大石矿 */
	public static Block eeloo_hbm_ore;
	public static Block eeloo_hbm_cluster;
	public static Block eeloo_ore_alexandrite;
	/** 蓝石棉矿（仅欧罗巴生成：石棉粉 + 青金石粉） */
	public static Block ore_blue_asbestos;
	/** 烧绿石（仅欧罗巴生成：萤石粉 + 纯钽铁矿） */
	public static Block ore_pyrochlore;
	/** 火山凝晶矿（不在地下生成，由欧罗巴火山口中心岩浆持续凝固形成，走类白钨矿多段湿法链产石棉/萤石/钽铌） */
	public static Block ore_volcanic_sinter;
	/** 星辉凝核矿（不在地下生成，仅在欧罗巴火山大喷发时从深部地幔抛射砸落至火山外壁，提纯产出星辉晶体） */
	public static Block ore_starmetal_nucleus;
	/** 火山岩浆喉口（火山口中心熔岩湖底通道，驱动岩浆持续涌出并凝固为火山凝晶矿） */
	public static Block volcano_magma_vent;
	/** 硅酸盐钟乳柱（欧罗巴酸蚀巨拱石林拱底倒挂矿物柱，可提取石英/锂/硼/硼砂/氟石） */
	public static Block silicate_stalactite;
	/** 石灰石笋（欧罗巴大面积石灰石地表正立钟乳石柱，外观完全一致：挖开后为钙粉+萤石矿笋或觉醒氟晶石魔） */
	public static Block limestone_stalagmite;
	/** 钙化骨苇（欧罗巴酸海岸与石灰岩滩原生管状植物，酸雨加速生长，接通木质浆料/木框架化工线） */
	public static Block calcified_bone_reed;
	/** 硅刺黑蕨（欧罗巴火山玄武岩带锋利硅化矿物植物，天然划伤拒马） */
	public static Block silica_thorn_fern;
	/** 捕酸孢芽幼苗方块（成熟后孵化为家养认主态蚀雾捕酸笼） */
	public static Block pitcher_spore_block;
	/** 金坷垃催生的巨型 HBM 植物方块族（茎干 + 叶簇/花冠，涵盖大麻/芥子柳/毛地黄/烟草/颠茄） */
	public static Block giant_plant_stem;
	public static Block giant_plant_canopy;
	/** 深海结核混合物 */
	public static Block deep_sea_nodule;
	/** 空深海结核混合物（采空后留下） */
	public static Block empty_deep_sea_nodule;
	/** 可燃冰矿层（主世界深海/寒冷群系及深层地层生成，由地下开采钻通入蒸汽开采） */
	public static Block ore_gas_hydrate;
	/** 枯竭可燃冰矿层（采空后留下，可连通邻接矿体继续抽取） */
	public static Block ore_gas_hydrate_empty;
	/** Eeloo 可燃冰矿层（欧罗巴/Eeloo 地下岩层变体） */
	public static Block ore_gas_hydrate_eeloo;
	/** 枯竭 Eeloo 可燃冰矿层 */
	public static Block ore_gas_hydrate_eeloo_empty;
	/** Eeloo 多孔岩（欧罗巴地下卤硝岩 / 石墨页岩等原位注液采空后的残留岩体） */
	public static Block eeloo_porous_rock;
	/** 可燃雪块（4× 可燃雪球合成，可作燃料、机加工制天然气，放地上遇热源融化释放 1000 mB 天然气） */
	public static Block flammable_snow_block;
	/** 含盐方块 */
	public static Block Block_Salt_Contain_Sand;
	public static Block Block_Salt_Contain_Red_Sand;
	public static Block Block_Salt_Contain_Gravel;

	/**
	 * 弃用单方块元件（电池 / 电容 / 电容总线），从 HBM 复制而来。
	 *
	 * <p>用 spec.name → Block 的映射持有：多方块成型时要按「结构里是哪块元件」
	 * 反查 {@link BatteryCellSpec} 拿容量与速率，所以保留一个可查的索引，
	 * 而不是散落成十几个 public static 字段。</p>
	 *
	 * <p>这些方块<b>没有 TE、不存电、无 GUI</b>，纯粹是携带数值的「铭牌」，
	 * 详见各自方块类的注释。</p>
	 */
	public static final Map<String, Block> batteryCells = new HashMap<String, Block>();

	/** 大型电池组：摆放外壳 / 端口 / 中心控制器 / 成型壳 */
	public static Block battery_array_casing;
	public static Block battery_array_port;
	public static Block battery_array_controller;
	public static Block battery_array_shell;

	/** 模块化精馏塔（PWR 式任意封闭造型多方块：酿酒精馏与化工分馏双用途） */
	public static Block distill_controller;
	public static Block distill_casing;
	public static Block distill_glass;
	public static Block distill_port;
	public static Block distill_reboiler;
	public static Block distill_tray;
	public static Block distill_packing_copper;
	public static Block distill_packing_lead;
	public static Block distill_condenser;
	public static Block distill_vacuum;
	public static Block distill_shell;
	public static Block distill_shell_glass;
	public static Block distill_shell_core;

	/** 原子投送探头（6方向贴面云台） */
	public static Block atomic_probe;
	public static Block fluid_probe;
	/** 投送中继节点（6方向贴面，自动组网接力激光） */
	public static Block delivery_relay;
	public static Block delivery_relay_adv;
	/** 高级自动工作台（真物品样板反查配方 + 3×3 严格对位输入 + 1M HE + 速度升级） */
	public static Block machine_advanced_autocrafter;
	/** 高压电铁丝网（中间网片，自由堆叠） */
	public static Block electric_fence;
	/** 高压电网供电柱（端点宽柱，底部接 HBM 电缆） */
	public static Block electric_fence_post;
	/** 快子诱导核跃迁系统（7×5×7 多方块机器） */
	public static Block machine_tachyon_transition_system;
	/** 工业发酵器（5×3×4 多方块机器，6 个齐平地面接口） */
	public static Block machine_industrial_fermenter;
	/** 工业酿造机（旧版催化重整模型与结构，支持多路线自由特调、伽马辐照速陈与自定义酒标） */
	public static Block machine_industrial_brewer;
	/** 桌面 3D 展示酒瓶方块（由工业酒瓶 Shift+右键顶面放置） */
	public static Block display_bottle;
	/** 敞口酿酒大桶/大缸（木/砖/铅/冰/地狱岩 5 种材质，统一容量 8000 mB = 8 瓶） */
	public static Block brew_vat_wood;
	public static Block brew_vat_brick;
	public static Block brew_vat_lead;
	public static Block brew_vat_ice;
	public static Block brew_vat_netherrack;
	/** 一次性核加热自热火锅（落地自热 3 秒，可吃 4 口，吃完留微辐射空铝盒） */
	public static Block nuclear_hotpot;
	/** 6 种原版木板藏酒柜（单格放 2 瓶，左右上下四面无缝拼接，不自然陈酿） */
	public static Block wine_cabinet_oak, wine_cabinet_spruce, wine_cabinet_birch,
			wine_cabinet_jungle, wine_cabinet_acacia, wine_cabinet_dark_oak;
	/** 「欧罗巴失联」强酸核海水世界流体方块、深海热液喷口、专属海底沉积岩层、Eeloo岩石家族与正压空气洗涤机 */
	public static Block acid_nuclear_seawater;
	public static Block hydrothermal_vent;
	public static Block acid_silt;
	public static Block corroded_seabed_rock;
	/** 卤硝岩（仅欧罗巴生成：3D 层状蒸发盐沉积岩，产硝石/红石/氯化钾溶液/工业肥料/红磷） */
	public static Block haloniter_rock;
	public static Block eeloo_rock;
	public static Block eeloo_cobblestone;
	public static Block eeloo_stone_bricks;
	public static Block eeloo_chiseled_stone_bricks;
	public static Block eeloo_rock_slab, eeloo_rock_double_slab;
	public static Block eeloo_cobblestone_slab, eeloo_cobblestone_double_slab;
	public static Block eeloo_stone_bricks_slab, eeloo_stone_bricks_double_slab;
	public static Block eeloo_rock_stairs, eeloo_cobblestone_stairs, eeloo_stone_bricks_stairs;
	public static Block eeloo_cobblestone_wall;
	public static Block positive_air_scrubber;
	public static Block air_curtain_emitter;
	public static Block air_curtain_field;
	public static Block machine_selective_intake;
	public static Block machine_adjustable_vent;
	public static Block acid_glowstick;
	public static Block orbital_drop_beacon;
	public static Block acid_rain_collector;
	public static Block rain_catchment_mesh;

	public static void init() {
		block_advanced_alloy = new BlockAdvancedAlloy()
			.setBlockName("advanced_block_alloy")
			.setBlockTextureName("makentmgreatagain:advanced_block_alloy")
			.setHardness(5.0F)
			.setResistance(10.0F)
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		// setHarvestLevel 返回 void，不能链式，必须单独一行
		block_advanced_alloy.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(block_advanced_alloy, "advanced_block_alloy");

		// 三材质金属储存块（掉落物一律是普通 ItemBlock）
		block_helicopter = registerStorageBlock("block_helicopter");
		block_erbium = registerStorageBlock("block_erbium");
		block_platinum = registerStorageBlock("block_platinum");

		// 锆钛耐蚀合金块：基础防爆耐酸辐射屏蔽金属块（兼容 9 锭合成与大模具浇铸）
		block_zircaloy_ti = new com.makentmgreatagain.blocks.BlockZircaloyBlock()
			.setBlockName("block_zircaloy_ti")
			.setBlockTextureName(MakeNTMGreatAgain.MODID + ":block_zircaloy_ti")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		block_zircaloy_ti.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(block_zircaloy_ti, ItemBlockBlastInfo.class, "block_zircaloy_ti");

		// 锆钛耐酸防爆气密建筑套件
		zircaloy_armor_block = new com.makentmgreatagain.blocks.BlockZircaloyArmorBlock();
		GameRegistry.registerBlock(zircaloy_armor_block, ItemBlockBlastInfo.class, "zircaloy_armor_block");

		zircaloy_grate = new com.makentmgreatagain.blocks.BlockZircaloyGrate();
		GameRegistry.registerBlock(zircaloy_grate, ItemBlockBlastInfo.class, "zircaloy_grate");

		zircaloy_window = new com.makentmgreatagain.blocks.BlockZircaloyWindow();
		GameRegistry.registerBlock(zircaloy_window, ItemBlockBlastInfo.class, "zircaloy_window");

		zircaloy_trapdoor = new com.makentmgreatagain.blocks.BlockZircaloyTrapdoor();
		GameRegistry.registerBlock(zircaloy_trapdoor, ItemBlockBlastInfo.class, "zircaloy_trapdoor");

		// 锆钛合金流体桶（24,000 mB，耐高温与强腐蚀，不可装反物质，免疫欧罗巴酸雨/风暴风蚀）
		barrel_zircaloy_ti = new com.makentmgreatagain.blocks.BlockZircaloyBarrel();
		GameRegistry.registerBlock(barrel_zircaloy_ti, com.hbm.items.block.ItemBlockBase.class, "barrel_zircaloy_ti");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityZircaloyBarrel.class, "makentmgreatagain.barrel_zircaloy_ti");

		// 模块化奇数截面蒸汽涡轮（3×3 ~ 15×15，仅支持 4 种蒸汽，无 GUI）
		mturbine_casing = new com.makentmgreatagain.turbine.BlockTurbineCasing();
		GameRegistry.registerBlock(mturbine_casing, com.makentmgreatagain.turbine.BlockTurbineCasing.ItemBlockCasing.class, "mturbine_casing");
		mturbine_blade = new com.makentmgreatagain.turbine.BlockTurbineBlade();
		GameRegistry.registerBlock(mturbine_blade, com.makentmgreatagain.turbine.BlockTurbineBlade.ItemBlockBlade.class, "mturbine_blade");
		mturbine_port = new com.makentmgreatagain.turbine.BlockTurbinePort();
		GameRegistry.registerBlock(mturbine_port, com.makentmgreatagain.turbine.BlockTurbinePort.ItemBlockPort.class, "mturbine_port");
		mturbine_stator = new com.makentmgreatagain.turbine.BlockTurbineStator();
		GameRegistry.registerBlock(mturbine_stator, com.makentmgreatagain.turbine.BlockTurbineStator.ItemBlockStator.class, "mturbine_stator");
		mturbine_window = new com.makentmgreatagain.turbine.BlockTurbineWindow();
		GameRegistry.registerBlock(mturbine_window, com.hbm.items.block.ItemBlockBase.class, "mturbine_window");
		GameRegistry.registerTileEntity(com.makentmgreatagain.turbine.TileEntityModularTurbineCore.class, "makentmgreatagain.mturbine_core");
		GameRegistry.registerTileEntity(com.makentmgreatagain.turbine.TileEntityModularTurbinePort.class, "makentmgreatagain.mturbine_port");

		// 铒玻璃与铒玻璃板：复用 HBM CT 连接渲染（参考 Threx 屏蔽玻璃），半透明淡粉色质感
		glass_erbium = new com.makentmgreatagain.blocks.BlockErbiumGlass()
			.setBlockName("glass_erbium")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		GameRegistry.registerBlock(glass_erbium, ItemBlockBlastInfo.class, "glass_erbium");

		glass_erbium_pane = new com.makentmgreatagain.blocks.BlockErbiumGlassPane()
			.setBlockName("glass_erbium_pane")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		GameRegistry.registerBlock(glass_erbium_pane, ItemBlockBlastInfo.class, "glass_erbium_pane");

		// 亚历山大变色玻璃、变色玻璃板与光敏相变砖：仅可爆炸完整回收
		alexandrite_glass = new com.makentmgreatagain.blocks.BlockAlexandriteGlass();
		GameRegistry.registerBlock(alexandrite_glass, ItemBlockBase.class, "alexandrite_glass");

		alexandrite_glass_pane = new com.makentmgreatagain.blocks.BlockAlexandriteGlassPane();
		GameRegistry.registerBlock(alexandrite_glass_pane, ItemBlockBase.class, "alexandrite_glass_pane");

		alexandrite_phase_brick = new com.makentmgreatagain.blocks.BlockAlexandritePhaseBrick();
		GameRegistry.registerBlock(alexandrite_phase_brick, ItemBlockBase.class, "alexandrite_phase_brick");
		GameRegistry.registerTileEntity(
				com.makentmgreatagain.blocks.BlockAlexandritePhaseBrick.TileEntityPhaseBrick.class,
				"makentmgreatagain.alexandrite_phase_brick");

		// Threx 块：数值写在 BlockThrex 里（抗爆 450000 / 硬度 100），这里只补挖掘等级。
		// 黑曜石要钻石镐，两倍硬度同样定在 3 级，否则木镐能挖动、时间就不成立。
		block_threx = new BlockThrex()
			.setBlockName("block_threx")
			.setBlockTextureName(MakeNTMGreatAgain.MODID + ":block_threx")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		// setHarvestLevel 返回 void，不能链式
		block_threx.setHarvestLevel("pickaxe", 3);
		// 用专门 ItemBlock：在背包任意一格给缓慢 III（锭、粉是 II）。反射构造，必须单参 Block 构造
		GameRegistry.registerBlock(block_threx, com.makentmgreatagain.items.ItemBlockThrex.class, "block_threx");

		// Threx 屏蔽砖：以少量 Threx 芯材压制成高产量建材，辐射阻力低于实心块。
		threx_shield_brick = new BlockThrexShieldBrick()
			.setBlockName("threx_shield_brick")
			.setBlockTextureName(MakeNTMGreatAgain.MODID + ":threx_shield_brick")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		threx_shield_brick.setHarvestLevel("pickaxe", 3);
		GameRegistry.registerBlock(threx_shield_brick, ItemBlockBlastInfo.class, "threx_shield_brick");

		// Threx 屏蔽玻璃：复用 HBM 的 CT 连接渲染，玻璃声效与原版玻璃一致。
		threx_shield_glass = new BlockThrexShieldGlass()
			.setBlockName("threx_shield_glass")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		GameRegistry.registerBlock(threx_shield_glass, ItemBlockBlastInfo.class, "threx_shield_glass");

		// Threx 台阶（单层 + 双层需先初始化再注册 ItemBlockThrexSlab）
		threx_slab = new BlockThrexSlab(false)
			.setBlockName("threx_slab")
			.setBlockTextureName(MakeNTMGreatAgain.MODID + ":threx_shield_brick")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		threx_slab.setHarvestLevel("pickaxe", 3);
		threx_double_slab = new BlockThrexSlab(true)
			.setBlockName("threx_double_slab")
			.setBlockTextureName(MakeNTMGreatAgain.MODID + ":threx_shield_brick");
		threx_double_slab.setHarvestLevel("pickaxe", 3);
		GameRegistry.registerBlock(threx_slab, com.makentmgreatagain.items.ItemBlockThrexSlab.class, "threx_slab");
		GameRegistry.registerBlock(threx_double_slab, com.makentmgreatagain.items.ItemBlockThrexSlab.class, "threx_double_slab");

		// Threx 楼梯
		threx_stairs = new BlockThrexStairs(threx_shield_brick)
			.setBlockName("threx_stairs")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		threx_stairs.setHarvestLevel("pickaxe", 3);
		GameRegistry.registerBlock(threx_stairs, ItemBlockBlastInfo.class, "threx_stairs");

		// Threx 瓷砖
		threx_tile = new BlockThrexShieldBrick()
			.setBlockName("threx_tile")
			.setBlockTextureName(MakeNTMGreatAgain.MODID + ":threx_tile")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		threx_tile.setHarvestLevel("pickaxe", 3);
		GameRegistry.registerBlock(threx_tile, ItemBlockBlastInfo.class, "threx_tile");

		// Threx 装饰块
		threx_deco = new BlockThrexShieldBrick()
			.setBlockName("threx_deco")
			.setBlockTextureName(MakeNTMGreatAgain.MODID + ":threx_deco")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		threx_deco.setHarvestLevel("pickaxe", 3);
		GameRegistry.registerBlock(threx_deco, ItemBlockBlastInfo.class, "threx_deco");

		// Threx 外壳（仿 ICF 外壳）
		threx_casing = new BlockThrexShieldBrick()
			.setBlockName("threx_casing")
			.setBlockTextureName(MakeNTMGreatAgain.MODID + ":threx_casing")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		threx_casing.setHarvestLevel("pickaxe", 3);
		GameRegistry.registerBlock(threx_casing, ItemBlockBlastInfo.class, "threx_casing");

		// Threx 容器壁（仿 ICF 密封容器壁）
		threx_vessel = new BlockThrexShieldBrick()
			.setBlockName("threx_vessel")
			.setBlockTextureName(MakeNTMGreatAgain.MODID + ":threx_vessel")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		threx_vessel.setHarvestLevel("pickaxe", 3);
		GameRegistry.registerBlock(threx_vessel, ItemBlockBlastInfo.class, "threx_vessel");

		// 铅锌矿（ISP 法提镉的起点）
		ore_leadzinc = new BlockOreLeadZinc()
			.setBlockName("ore_leadzinc")
			.setBlockTextureName("makentmgreatagain:ore_leadzinc")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		ore_leadzinc.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(ore_leadzinc, "ore_leadzinc");
		// 独占矿辞：注册 oreLead 会被别的模组当普通铅矿吃掉，镉就出不来
		net.minecraftforge.oredict.OreDictionary.registerOre("oreLeadzinc", ore_leadzinc);

		// 含砷金矿（毒砂型难处理矿，硫代硫酸盐浸金的原料）
		ore_refractory_gold = new BlockOreRefractoryGold()
			.setBlockName("ore_refractory_gold")
			.setBlockTextureName("makentmgreatagain:ore_refractory_gold")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		ore_refractory_gold.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(ore_refractory_gold, "ore_refractory_gold");
		// 独占矿辞：注册 oreGold 的话 HBM 离心机按普通金矿给金粉，这条湿法线就没意义
		net.minecraftforge.oredict.OreDictionary.registerOre("oreRefractoryGold", ore_refractory_gold);

		// 白钨矿（湿法炼钨的起点）
		ore_scheelite = new BlockOreScheelite()
			.setBlockName("ore_scheelite")
			.setBlockTextureName("makentmgreatagain:ore_scheelite")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		ore_scheelite.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(ore_scheelite, "ore_scheelite");
		// 独占矿辞：注册 oreTungsten 的话结晶器直接出钨晶、离心机给 4 份钨粉，整条链被跳过
		net.minecraftforge.oredict.OreDictionary.registerOre("oreScheelite", ore_scheelite);

		// ---------------- Duna（火星）变体 ----------------
		// 三个变体复用主世界方块类，掉落、硬度、精准采集行为完全一致，
		// 差别只在贴图（原石背景换成 duna_rock 的铁锈红）与生成维度。
		// 矿辞注册成同一个名字，走 OreDictStack 的配方（如 ModRecipes 的 oreLeadzinc 那条）自动覆盖；
		// 走 ComparableStack / addSmelting 精确方块的配方在 ScheeliteRecipes、ModRecipes 里另补。
		ore_leadzinc_duna = new BlockOreLeadZinc()
			.setBlockName("ore_leadzinc_duna")
			.setBlockTextureName("makentmgreatagain:ore_leadzinc_duna")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		ore_leadzinc_duna.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(ore_leadzinc_duna, "ore_leadzinc_duna");
		net.minecraftforge.oredict.OreDictionary.registerOre("oreLeadzinc", ore_leadzinc_duna);

		ore_refractory_gold_duna = new BlockOreRefractoryGold()
			.setBlockName("ore_refractory_gold_duna")
			.setBlockTextureName("makentmgreatagain:ore_refractory_gold_duna")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		ore_refractory_gold_duna.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(ore_refractory_gold_duna, "ore_refractory_gold_duna");
		net.minecraftforge.oredict.OreDictionary.registerOre("oreRefractoryGold", ore_refractory_gold_duna);

		ore_scheelite_duna = new BlockOreScheelite()
			.setBlockName("ore_scheelite_duna")
			// 白钨矿原石背景本来就是浅米色，和 Duna 铁锈红差距小，暂用主世界贴图
			.setBlockTextureName("makentmgreatagain:ore_scheelite")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		ore_scheelite_duna.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(ore_scheelite_duna, "ore_scheelite_duna");
		net.minecraftforge.oredict.OreDictionary.registerOre("oreScheelite", ore_scheelite_duna);

		// ---------------- Eeloo（欧罗巴）变体 ----------------
		// 宿主岩背景换为 Eeloo岩石 (eeloo_rock.png)，与欧罗巴地形完全融合
		ore_leadzinc_eeloo = new BlockOreLeadZinc()
			.setBlockName("ore_leadzinc_eeloo")
			.setBlockTextureName("makentmgreatagain:ore_leadzinc_eeloo")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		ore_leadzinc_eeloo.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(ore_leadzinc_eeloo, "ore_leadzinc_eeloo");
		net.minecraftforge.oredict.OreDictionary.registerOre("oreLeadzinc", ore_leadzinc_eeloo);

		ore_refractory_gold_eeloo = new BlockOreRefractoryGold()
			.setBlockName("ore_refractory_gold_eeloo")
			.setBlockTextureName("makentmgreatagain:ore_refractory_gold_eeloo")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		ore_refractory_gold_eeloo.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(ore_refractory_gold_eeloo, "ore_refractory_gold_eeloo");
		net.minecraftforge.oredict.OreDictionary.registerOre("oreRefractoryGold", ore_refractory_gold_eeloo);

		ore_scheelite_eeloo = new BlockOreScheelite()
			.setBlockName("ore_scheelite_eeloo")
			.setBlockTextureName("makentmgreatagain:ore_scheelite_eeloo")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		ore_scheelite_eeloo.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(ore_scheelite_eeloo, "ore_scheelite_eeloo");
		net.minecraftforge.oredict.OreDictionary.registerOre("oreScheelite", ore_scheelite_eeloo);

		// 欧罗巴独占矿物：蓝石棉矿（石棉粉 + 青金石粉）与烧绿石（萤石粉 + 纯钽铁矿）
		ore_blue_asbestos = new BlockOreScheelite()
			.setBlockName("ore_blue_asbestos")
			.setBlockTextureName("makentmgreatagain:ore_blue_asbestos")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		ore_blue_asbestos.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(ore_blue_asbestos, "ore_blue_asbestos");
		net.minecraftforge.oredict.OreDictionary.registerOre("oreBlueAsbestos", ore_blue_asbestos);

		ore_pyrochlore = new BlockOreScheelite()
			.setBlockName("ore_pyrochlore")
			.setBlockTextureName("makentmgreatagain:ore_pyrochlore")
			.setLightLevel(0.25F)
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		ore_pyrochlore.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(ore_pyrochlore, "ore_pyrochlore");
		net.minecraftforge.oredict.OreDictionary.registerOre("orePyrochlore", ore_pyrochlore);

		// 火山凝晶矿（仅由火山中心岩浆持续凝固生成，不在地下生成；类白钨矿湿法闭环）
		ore_volcanic_sinter = new BlockOreScheelite()
			.setBlockName("ore_volcanic_sinter")
			.setBlockTextureName("makentmgreatagain:ore_volcanic_sinter")
			.setLightLevel(0.20F)
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		ore_volcanic_sinter.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(ore_volcanic_sinter, "ore_volcanic_sinter");
		net.minecraftforge.oredict.OreDictionary.registerOre("oreVolcanicSinter", ore_volcanic_sinter);

		// 星辉凝核矿（仅在欧罗巴火山大喷发时少量抛射至火山外壁，不在地下自然生成）
		ore_starmetal_nucleus = new BlockOreScheelite()
			.setBlockName("ore_starmetal_nucleus")
			.setBlockTextureName("makentmgreatagain:ore_starmetal_nucleus")
			.setHardness(6.0F)
			.setResistance(18.0F)
			.setLightLevel(0.45F)
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		ore_starmetal_nucleus.setHarvestLevel("pickaxe", 3);
		GameRegistry.registerBlock(ore_starmetal_nucleus, "ore_starmetal_nucleus");
		net.minecraftforge.oredict.OreDictionary.registerOre("oreStarmetalNucleus", ore_starmetal_nucleus);

		// 火山岩浆喉口 + TileEntityVolcanoHeart（驱动火山中心持续补涌岩浆并凝固出火山凝晶矿）
		volcano_magma_vent = new com.makentmgreatagain.europa.BlockVolcanoMagmaHeart();
		GameRegistry.registerBlock(volcano_magma_vent, "volcano_magma_vent");
		GameRegistry.registerTileEntity(com.makentmgreatagain.europa.TileEntityVolcanoHeart.class,
				"makentmgreatagain.volcano_magma_heart");

		// 硅酸盐钟乳柱（酸蚀巨拱石林拱底倒挂矿物柱，三段式 ISBRH 阶梯倒锥模型）
		silicate_stalactite = new com.makentmgreatagain.europa.BlockSilicateStalactite();
		GameRegistry.registerBlock(silicate_stalactite, "silicate_stalactite");

		// 石灰石笋（欧罗巴大面积石灰石地表正立钟乳石柱，含真矿物笋与氟晶石魔拟态）
		limestone_stalagmite = new com.makentmgreatagain.europa.BlockLimestoneStalagmite();
		GameRegistry.registerBlock(limestone_stalagmite, "limestone_stalagmite");

		// 欧罗巴原生植物：钙化骨苇（由 ItemCalcifiedBoneReed 种植）与硅刺黑蕨
		calcified_bone_reed = new com.makentmgreatagain.europa.BlockCalcifiedBoneReed();
		GameRegistry.registerBlock(calcified_bone_reed, null, "calcified_bone_reed");

		silica_thorn_fern = new com.makentmgreatagain.europa.BlockSilicaThornFern();
		GameRegistry.registerBlock(silica_thorn_fern, "silica_thorn_fern");

		pitcher_spore_block = new com.makentmgreatagain.europa.BlockPitcherSpore();
		GameRegistry.registerBlock(pitcher_spore_block, null, "pitcher_spore_block");
		GameRegistry.registerTileEntity(com.makentmgreatagain.europa.TileEntityPitcherSpore.class,
				"makentmgreatagain.pitcher_spore");

		// 金坷垃巨型 HBM 植物方块（茎干 + 叶簇/花冠，支持精准采集与对应 HBM 植物采收）
		giant_plant_stem = new com.makentmgreatagain.blocks.BlockGiantHbmFlora.BlockGiantPlantStem();
		GameRegistry.registerBlock(giant_plant_stem,
				com.makentmgreatagain.blocks.BlockGiantHbmFlora.ItemGiantPlantStem.class, "giant_plant_stem");
		giant_plant_canopy = new com.makentmgreatagain.blocks.BlockGiantHbmFlora.BlockGiantPlantCanopy();
		GameRegistry.registerBlock(giant_plant_canopy,
				com.makentmgreatagain.blocks.BlockGiantHbmFlora.ItemGiantPlantCanopy.class, "giant_plant_canopy");

		// 欧罗巴失联：HBM 矿石/矿簇 Eeloo岩石底色变体（原版 HBM 使用；航天版复用本体 BlockOre/BlockCluster:11）
		eeloo_hbm_ore = new com.makentmgreatagain.europa.BlockEelooHbmOres.BlockEelooHbmOre();
		GameRegistry.registerBlock(eeloo_hbm_ore,
				com.makentmgreatagain.europa.BlockEelooHbmOres.ItemEelooHbmOre.class, "eeloo_hbm_ore");
		net.minecraftforge.oredict.OreDictionary.registerOre("oreCopper",     new net.minecraft.item.ItemStack(eeloo_hbm_ore, 1, com.makentmgreatagain.europa.BlockEelooHbmOres.META_COPPER));
		net.minecraftforge.oredict.OreDictionary.registerOre("oreAluminum",   new net.minecraft.item.ItemStack(eeloo_hbm_ore, 1, com.makentmgreatagain.europa.BlockEelooHbmOres.META_ALUMINIUM));
		net.minecraftforge.oredict.OreDictionary.registerOre("oreAluminium",  new net.minecraft.item.ItemStack(eeloo_hbm_ore, 1, com.makentmgreatagain.europa.BlockEelooHbmOres.META_ALUMINIUM));
		net.minecraftforge.oredict.OreDictionary.registerOre("oreLead",       new net.minecraft.item.ItemStack(eeloo_hbm_ore, 1, com.makentmgreatagain.europa.BlockEelooHbmOres.META_LEAD));
		net.minecraftforge.oredict.OreDictionary.registerOre("oreSulfur",     new net.minecraft.item.ItemStack(eeloo_hbm_ore, 1, com.makentmgreatagain.europa.BlockEelooHbmOres.META_SULFUR));
		net.minecraftforge.oredict.OreDictionary.registerOre("oreTitanium",   new net.minecraft.item.ItemStack(eeloo_hbm_ore, 1, com.makentmgreatagain.europa.BlockEelooHbmOres.META_TITANIUM));
		net.minecraftforge.oredict.OreDictionary.registerOre("oreTungsten",   new net.minecraft.item.ItemStack(eeloo_hbm_ore, 1, com.makentmgreatagain.europa.BlockEelooHbmOres.META_TUNGSTEN));
		net.minecraftforge.oredict.OreDictionary.registerOre("oreUranium",    new net.minecraft.item.ItemStack(eeloo_hbm_ore, 1, com.makentmgreatagain.europa.BlockEelooHbmOres.META_URANIUM));
		net.minecraftforge.oredict.OreDictionary.registerOre("oreThorium",    new net.minecraft.item.ItemStack(eeloo_hbm_ore, 1, com.makentmgreatagain.europa.BlockEelooHbmOres.META_THORIUM));
		net.minecraftforge.oredict.OreDictionary.registerOre("oreThorium232", new net.minecraft.item.ItemStack(eeloo_hbm_ore, 1, com.makentmgreatagain.europa.BlockEelooHbmOres.META_THORIUM));
		net.minecraftforge.oredict.OreDictionary.registerOre("oreTh232",      new net.minecraft.item.ItemStack(eeloo_hbm_ore, 1, com.makentmgreatagain.europa.BlockEelooHbmOres.META_THORIUM));
		net.minecraftforge.oredict.OreDictionary.registerOre("oreBeryllium",  new net.minecraft.item.ItemStack(eeloo_hbm_ore, 1, com.makentmgreatagain.europa.BlockEelooHbmOres.META_BERYLLIUM));
		net.minecraftforge.oredict.OreDictionary.registerOre("oreRareEarth",  new net.minecraft.item.ItemStack(eeloo_hbm_ore, 1, com.makentmgreatagain.europa.BlockEelooHbmOres.META_RARE));
		net.minecraftforge.oredict.OreDictionary.registerOre("oreAsbestos",   new net.minecraft.item.ItemStack(eeloo_hbm_ore, 1, com.makentmgreatagain.europa.BlockEelooHbmOres.META_ASBESTOS));
		net.minecraftforge.oredict.OreDictionary.registerOre("oreCinnabar",   new net.minecraft.item.ItemStack(eeloo_hbm_ore, 1, com.makentmgreatagain.europa.BlockEelooHbmOres.META_CINNEBAR));
		net.minecraftforge.oredict.OreDictionary.registerOre("oreCobalt",     new net.minecraft.item.ItemStack(eeloo_hbm_ore, 1, com.makentmgreatagain.europa.BlockEelooHbmOres.META_COBALT));

		eeloo_hbm_cluster = new com.makentmgreatagain.europa.BlockEelooHbmOres.BlockEelooHbmCluster();
		GameRegistry.registerBlock(eeloo_hbm_cluster,
				com.makentmgreatagain.europa.BlockEelooHbmOres.ItemEelooHbmCluster.class, "eeloo_hbm_cluster");

		eeloo_ore_alexandrite = new com.makentmgreatagain.europa.BlockEelooHbmOres.BlockEelooAlexandrite();
		GameRegistry.registerBlock(eeloo_ore_alexandrite, ItemBlockBase.class, "eeloo_ore_alexandrite");

		// 深海结核混合物：只在深海海床表层生成，后续由海底采集机处理
		deep_sea_nodule = new BlockDeepSeaNodule()
			.setBlockName("deep_sea_nodule")
			.setBlockTextureName("makentmgreatagain:deep_sea_nodule")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		deep_sea_nodule.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(deep_sea_nodule, "deep_sea_nodule");
		GameRegistry.registerTileEntity(TileEntityDeepSeaNodule.class, "makentmgreatagain.deep_sea_nodule");
		// 采空后留下的空结核（机器会继续开采它周围的结核）
		empty_deep_sea_nodule = new BlockEmptyDeepSeaNodule()
			.setBlockName("empty_deep_sea_nodule")
			.setBlockTextureName("makentmgreatagain:empty_deep_sea_nodule")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		empty_deep_sea_nodule.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(empty_deep_sea_nodule, "empty_deep_sea_nodule");
		// 自定义矿辞，避免 HBM 机器把它当普通矿吃掉；后续采集机直接判方块
		net.minecraftforge.oredict.OreDictionary.registerOre("oreDeepSeaNodule", deep_sea_nodule);

		// 可燃冰矿层 & 枯竭矿层（主世界 + Eeloo 变体；由地下开采钻通入蒸汽热融抽采）
		ore_gas_hydrate = new BlockGasHydrateDeposit(false, false)
			.setBlockName("ore_gas_hydrate")
			.setBlockTextureName("makentmgreatagain:ore_gas_hydrate")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		GameRegistry.registerBlock(ore_gas_hydrate, "ore_gas_hydrate");

		ore_gas_hydrate_empty = new BlockGasHydrateDeposit(true, false)
			.setBlockName("ore_gas_hydrate_empty")
			.setBlockTextureName("makentmgreatagain:ore_gas_hydrate_empty")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		GameRegistry.registerBlock(ore_gas_hydrate_empty, "ore_gas_hydrate_empty");

		ore_gas_hydrate_eeloo = new BlockGasHydrateDeposit(false, true)
			.setBlockName("ore_gas_hydrate_eeloo")
			.setBlockTextureName("makentmgreatagain:ore_gas_hydrate_eeloo")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		GameRegistry.registerBlock(ore_gas_hydrate_eeloo, "ore_gas_hydrate_eeloo");

		ore_gas_hydrate_eeloo_empty = new BlockGasHydrateDeposit(true, true)
			.setBlockName("ore_gas_hydrate_eeloo_empty")
			.setBlockTextureName("makentmgreatagain:ore_gas_hydrate_eeloo_empty")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		GameRegistry.registerBlock(ore_gas_hydrate_eeloo_empty, "ore_gas_hydrate_eeloo_empty");

		eeloo_porous_rock = new BlockEelooPorous()
			.setBlockName("eeloo_porous_rock")
			.setBlockTextureName("makentmgreatagain:eeloo_porous_rock")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		GameRegistry.registerBlock(eeloo_porous_rock, "eeloo_porous_rock");

		flammable_snow_block = new BlockFlammableSnow()
			.setBlockName("flammable_snow_block")
			.setBlockTextureName("makentmgreatagain:flammable_snow_block")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		GameRegistry.registerBlock(flammable_snow_block, "flammable_snow_block");

		// 含盐沙子
		Block_Salt_Contain_Sand = ((Block) new BlockSaltContainSand())
				.setBlockName("Block_Salt_Contain_Sand")
				.setBlockTextureName("makentmgreatagain:salt_contain_sand")
				.setHardness(0.5F)
				.setResistance(1.0F)
				.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		Block_Salt_Contain_Sand.setHarvestLevel("shovel", 0);
			GameRegistry.registerBlock(Block_Salt_Contain_Sand, "Block_Salt_Contain_Sand");
		// 含盐红沙
		Block_Salt_Contain_Red_Sand = ((Block) new BlockSaltContainRedSand())
			.setBlockName("Block_Salt_Contain_Red_Sand")
			.setBlockTextureName("makentmgreatagain:salt_contain_red_sand")
			.setHardness(0.5F)
			.setResistance(1.0F)
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		Block_Salt_Contain_Red_Sand.setHarvestLevel("shovel", 0);
		GameRegistry.registerBlock(Block_Salt_Contain_Red_Sand, "Block_Salt_Contain_Red_Sand");
		// 含盐沙砾
		Block_Salt_Contain_Gravel = ((Block) new BlockSaltContainGravel())
			.setBlockName("Block_Salt_Contain_Gravel")
			.setBlockTextureName("makentmgreatagain:salt_contain_gravel")
			.setHardness(0.5F)
			.setResistance(1.0F)
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		Block_Salt_Contain_Gravel.setHarvestLevel("shovel", 0);
		GameRegistry.registerBlock(Block_Salt_Contain_Gravel, "Block_Salt_Contain_Gravel");

		// 高级粉碎机（2×2×2 多方块）
		block_alloy_shredder = ((Block) new BlockAlloyShredder())
			.setBlockName("alloy_shredder")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(10.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);

		GameRegistry.registerBlock(block_alloy_shredder, "alloy_shredder");
		GameRegistry.registerTileEntity(TileEntityAlloyShredder.class, "makentmgreatagain.alloy_shredder");

		// 大型储罐：5×5 占地、高 4，容量 2,048,000 mB
		block_bat9000_reborn = ((Block) new BlockBat9000Reborn())
			.setBlockName("bat9000_reborn")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(10.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);

		// 用 ItemBlockBase 注册：掉落物保留液体 NBT、提示显示存量（IPersistentInfoProvider）
		GameRegistry.registerBlock(block_bat9000_reborn, ItemBlockBase.class, "bat9000_reborn");
		GameRegistry.registerTileEntity(TileEntityBat9000Reborn.class, "makentmgreatagain.bat9000_reborn");

		// 环境地下泵（3×1×1 多方块，四面可接电与流体）
		environment_pump = ((Block) new BlockEnvironmentPump())
			.setBlockName("environment_pump")
			.setBlockTextureName("makentmgreatagain:environment_pump")
			.setHardness(5.0F)
			.setResistance(10.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);

		GameRegistry.registerBlock(environment_pump, "environment_pump");
		GameRegistry.registerTileEntity(TileEntityEnvironmentPump.class, "makentmgreatagain.environment_pump");

		// 无线充电站：一格机器，背面接电网，正面铜线圈 + 状态灯
		wireless_station = ((Block) new BlockWirelessStation())
			.setBlockName("wireless_station")
			.setBlockTextureName("makentmgreatagain:wstation_side")
			.setHardness(5.0F)
			.setResistance(10.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);

		GameRegistry.registerBlock(wireless_station, "wireless_station");
		GameRegistry.registerTileEntity(TileEntityWirelessStation.class, "makentmgreatagain.wireless_station");

		// 配方：铜包钢外壳 + 电路板，中心一颗亚历山大变石当谐振核（无线输电的钥匙，铜锭走矿辞兼容多模组）
		GameRegistry.addRecipe(new net.minecraftforge.oredict.ShapedOreRecipe(new ItemStack(wireless_station),
			"CPC",
			"PAP",
			"CBC",
			'P', com.hbm.items.ModItems.plate_steel,
			'C', "ingotCopper",
			'B', com.hbm.items.ModItems.circuit,
			'A', com.hbm.items.ModItems.gem_alexandrite));

		// 连接器：铜 + 电路板 + 红石 + 亚历山大变石，无序合成（铜锭走矿辞兼容多模组）
		GameRegistry.addRecipe(new net.minecraftforge.oredict.ShapelessOreRecipe(new ItemStack(ModItems.wireless_connector),
			"ingotCopper",
			com.hbm.items.ModItems.circuit,
			com.hbm.items.ModItems.gem_alexandrite,
			net.minecraft.init.Items.redstone));

		// 稳定X晶体簇：一格六向晶簇，破坏掉 crystal_xen（不是掉自己）
		xen_crystal_cluster = new BlockXenCrystal();
		xen_crystal_cluster.setBlockName("xen_crystal_cluster");
		xen_crystal_cluster.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);

		GameRegistry.registerBlock(xen_crystal_cluster, BlockXenCrystal.ItemBlockXenCrystal.class, "xen_crystal_cluster");
		GameRegistry.registerTileEntity(BlockXenCrystal.TileEntityXenCrystal.class, "makentmgreatagain.xen_crystal");

		// 集成式换热加热器（5×3×1 多方块，顶部 3×3 热面）
		heatex_reborn = ((Block) new BlockHeatexReborn())
			.setBlockName("heatex_reborn")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(10.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		heatex_reborn.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(heatex_reborn, "heatex_reborn");
		GameRegistry.registerTileEntity(TileEntityHeatexReborn.class, "makentmgreatagain.heatex_reborn");

		// 流体冷却机（3×3×7 多方块，六个电力/流体通用接口）：外形与接口照抄本体紧凑型压缩机。
		// 骨架阶段：只有外壳、模型、储罐与接口，没有配方与 GUI。
		machine_fluid_cooler = ((Block) new BlockFluidCooler())
			.setBlockName("machine_fluid_cooler")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(10.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		machine_fluid_cooler.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(machine_fluid_cooler, "machine_fluid_cooler");
		GameRegistry.registerTileEntity(TileEntityFluidCooler.class, "makentmgreatagain.machine_fluid_cooler");

		// 小型钢排液管（单方块，容量 1000 mB，四侧可接流体，顶底不可接）
		machine_drain = ((Block) new BlockMachineDrain())
			.setBlockName("machine_drain_steel")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(10.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		machine_drain.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(machine_drain, "machine_drain_steel");

		// 小型钨排液管（容量 2000 mB，贴图为按钨色加深的排液管贴图）
		machine_drain_tungsten = ((Block) new BlockMachineDrain(2000))
			.setBlockName("machine_drain_tungsten")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(8.0F)
			.setResistance(20.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		machine_drain_tungsten.setHarvestLevel("pickaxe", 3);

		GameRegistry.registerBlock(machine_drain_tungsten, "machine_drain_tungsten");

		// 可调节钢排液管（容量 1000 mB，流量 1~50 mB/t）
		machine_drain_adjustable_steel = ((Block) new BlockMachineDrain(1000, 1, 50))
			.setBlockName("machine_drain_adjustable_steel")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(10.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		machine_drain_adjustable_steel.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(machine_drain_adjustable_steel, "machine_drain_adjustable_steel");

		// 可调节钨排液管（容量 2000 mB，流量 1~100 mB/t）
		machine_drain_adjustable_tungsten = ((Block) new BlockMachineDrain(2000, 1, 100))
			.setBlockName("machine_drain_adjustable_tungsten")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(8.0F)
			.setResistance(20.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		machine_drain_adjustable_tungsten.setHarvestLevel("pickaxe", 3);
		GameRegistry.registerBlock(machine_drain_adjustable_tungsten, "machine_drain_adjustable_tungsten");
		GameRegistry.registerTileEntity(TileEntityMachineDrain.class, "makentmgreatagain.machine_drain");

		// 混合催化分馏塔（5×5×6 多方块，每面 2 个流体口，共 8 个；可向上叠放）
		machine_hybrid_catalytic_fraction_tower = ((Block) new BlockHybridCatalyticFractionTower())
			.setBlockName("machine_hybrid_catalytic_fraction_tower")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(10.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		machine_hybrid_catalytic_fraction_tower.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(machine_hybrid_catalytic_fraction_tower, "machine_hybrid_catalytic_fraction_tower");
		GameRegistry.registerTileEntity(TileEntityHybridCatalyticFractionTower.class, "makentmgreatagain.machine_hybrid_catalytic_fraction_tower");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityHybridTowerPort.class, "makentmgreatagain.hybrid_tower_port");

		// 大型催化化工厂（8×4×8 多方块，顶面 12 个 + 前后各两排共 24 个通用接口，共 36 个）
		machine_large_catalytic_chemical_factory = ((Block) new BlockLargeCatalyticChemicalFactory())
			.setBlockName("machine_large_catalytic_chemical_factory")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(10.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		machine_large_catalytic_chemical_factory.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(machine_large_catalytic_chemical_factory, "machine_large_catalytic_chemical_factory");
		GameRegistry.registerTileEntity(TileEntityLargeCatalyticChemicalFactory.class, "makentmgreatagain.machine_large_catalytic_chemical_factory");
		GameRegistry.registerTileEntity(TileEntityLargeCatalyticChemicalFactoryPort.class, "makentmgreatagain.machine_large_catalytic_chemical_factory_port");

		// 电力高炉（5×5×7 多方块，底面外圈 8 个 + 背面烟道 1 个 + 顶部上料口 1 个通用接口）
		machine_electric_blast_furnace = ((Block) new BlockElectricBlastFurnace())
			.setBlockName("machine_electric_blast_furnace")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(10.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		machine_electric_blast_furnace.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(machine_electric_blast_furnace, "machine_electric_blast_furnace");
		GameRegistry.registerTileEntity(TileEntityElectricBlastFurnace.class, "makentmgreatagain.machine_electric_blast_furnace");
		GameRegistry.registerTileEntity(TileEntityElectricBlastFurnacePort.class, "makentmgreatagain.machine_electric_blast_furnace_port");

		// 可控核爆炸发生器（13×13×17 多方块，四个侧面各 5 个通用接口，共 20 个）
		machine_nuclear_explosion_generator = ((Block) new BlockNuclearExplosionGenerator())
			.setBlockName("machine_nuclear_explosion_generator")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(10.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		machine_nuclear_explosion_generator.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(machine_nuclear_explosion_generator, "machine_nuclear_explosion_generator");
		GameRegistry.registerTileEntity(TileEntityNuclearExplosionGenerator.class, "makentmgreatagain.machine_nuclear_explosion_generator");
		GameRegistry.registerTileEntity(TileEntityNuclearExplosionGeneratorPort.class, "makentmgreatagain.machine_nuclear_explosion_generator_port");

		// 电锅炉（单方块 off/on 双态，完整移植自原版 1.0.27：硬度5/抗爆10，on 态亮度1）
		machine_electric_boiler_off = ((Block) new BlockElectricBoiler(false))
			.setBlockName("machine_boiler_electric_off")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(10.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		machine_electric_boiler_off.setHarvestLevel("pickaxe", 2);

		machine_electric_boiler_on = ((Block) new BlockElectricBoiler(true))
			.setBlockName("machine_boiler_electric_on")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(10.0F)
			.setLightLevel(1.0F);
		machine_electric_boiler_on.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(machine_electric_boiler_off, "machine_electric_boiler_off");
		GameRegistry.registerBlock(machine_electric_boiler_on, "machine_electric_boiler_on");
		GameRegistry.registerTileEntity(TileEntityElectricBoiler.class, "makentmgreatagain.electric_boiler");

		// 小型电解机（2×2×3 多方块，底部四个插座）
		electrolyzer_reborn = ((Block) new BlockElectrolyzerReborn())
			.setBlockName("electrolyzer_reborn")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(10.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		electrolyzer_reborn.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(electrolyzer_reborn, "electrolyzer_reborn");
		GameRegistry.registerTileEntity(TileEntityElectrolyzerReborn.class, "makentmgreatagain.electrolyzer_reborn");

		// 电弧加热器（3×2×3 多方块，3.5 格高的立式机柜，背部中间层接线）
		arc_heater = ((Block) new BlockArcHeater())
			.setBlockName("arc_heater")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(10.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		arc_heater.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(arc_heater, "arc_heater");
		GameRegistry.registerTileEntity(TileEntityArcHeater.class, "makentmgreatagain.arc_heater");

		// 大型离心机（5×5×3 多方块，沿用旧版回旋加速器模型，无右键交互）
		large_centrifuge = ((Block) new BlockLargeCentrifuge())
			.setBlockName("large_centrifuge")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(20.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		large_centrifuge.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(large_centrifuge, "large_centrifuge");
		GameRegistry.registerTileEntity(TileEntityLargeCentrifuge.class, "makentmgreatagain.large_centrifuge");

		// 地核熔岩开采机（旧版 AMS发射极移植；5×5×6 多方块，顶层中心+相邻4格共 5 个物品/流体/电力三合一接口，无 GUI）
		core_lava_extractor = ((Block) new BlockCoreLavaExtractor())
			.setBlockName("core_lava_extractor")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(20.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		core_lava_extractor.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(core_lava_extractor, "core_lava_extractor");
		GameRegistry.registerTileEntity(TileEntityCoreLavaExtractor.class, "makentmgreatagain.core_lava_extractor");

		// 工业燃气轮机（4×13×4 外观多方块，左右各 4 个通用接口：电力输出 + 流体收发）
		industrial_gas_turbine = ((Block) new BlockIndustrialGasTurbine())
			.setBlockName("industrial_gas_turbine")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(20.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		industrial_gas_turbine.setHarvestLevel("pickaxe", 2);

		// 用 HBM ItemBlockBase 注册：它会把方块的 ITooltipProvider.addInformation
		// 转发到物品提示（默认 ItemBlock 不转发，导致燃料效率简介不显示）
		GameRegistry.registerBlock(industrial_gas_turbine, com.hbm.items.block.ItemBlockBase.class, "industrial_gas_turbine");
		GameRegistry.registerTileEntity(TileEntityIndustrialGasTurbine.class, "makentmgreatagain.industrial_gas_turbine");

		// 余热锅炉（HRSG）：7×11×20 无 GUI 多方块，底部两侧进水、上方两端出热蒸汽、前端 5×5 对接燃气轮机或 5×5 排气管道
		heat_recovery_steam_generator = ((Block) new BlockHeatRecoverySteamGenerator())
			.setBlockName("heat_recovery_steam_generator")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(20.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		heat_recovery_steam_generator.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(heat_recovery_steam_generator, com.hbm.items.block.ItemBlockBase.class, "heat_recovery_steam_generator");
		GameRegistry.registerTileEntity(TileEntityHeatRecoverySteamGenerator.class, "makentmgreatagain.heat_recovery_steam_generator");

		// 5×5×5 全连接余热管道（自动切换 11 种连接形态，支持右键吸附对齐）
		hot_gas_duct = ((Block) new BlockHotGasDuct())
			.setBlockName("hot_gas_duct")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(20.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		hot_gas_duct.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(hot_gas_duct, com.makentmgreatagain.items.ItemBlockHotGasDuct.class, "hot_gas_duct");
		GameRegistry.registerTileEntity(TileEntityHotGasDuct.class, "makentmgreatagain.hot_gas_duct");

		// 尾气处理装置（11×12×12 无 GUI 多方块，5×5 烟道对接余热锅炉/余热管道，东侧 4 处全通用流体接口）
		exhaust_treatment_unit = ((Block) new BlockExhaustTreatmentUnit())
			.setBlockName("exhaust_treatment_unit")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(20.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		exhaust_treatment_unit.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(exhaust_treatment_unit, com.hbm.items.block.ItemBlockBase.class, "exhaust_treatment_unit");
		GameRegistry.registerTileEntity(TileEntityExhaustTreatmentUnit.class, "makentmgreatagain.exhaust_treatment_unit");

		// 大型火力发电站（6×4×5 外观多方块，燃料热值发电+压缩空气/液氧助推+细烟灰产出）
		large_thermal_power_station = ((Block) new BlockLargeThermalPowerStation())
			.setBlockName("large_thermal_power_station")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(20.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		large_thermal_power_station.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(large_thermal_power_station, com.hbm.items.block.ItemBlockBase.class, "large_thermal_power_station");
		GameRegistry.registerTileEntity(TileEntityLargeThermalPowerStation.class, "makentmgreatagain.large_thermal_power_station");
		GameRegistry.registerTileEntity(TileEntityLargeThermalPowerStationPort.class, "makentmgreatagain.large_thermal_power_station_port");

		// 仿星器（31×29×9 外观多方块，底面/顶面各 5 个接口，本阶段只有外观与结构）
		stellarator = ((Block) new BlockStellarator())
			.setBlockName("stellarator")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(20.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		stellarator.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(stellarator, com.hbm.items.block.ItemBlockBase.class, "stellarator");
		GameRegistry.registerTileEntity(TileEntityStellarator.class, "makentmgreatagain.stellarator");
		// 接口格复用本体的 TileEntityProxyCombo，其映射已由 HBM 的 TileMappings 注册，无需重复登记

		// 等离子加热器：21×7×8 长条机器，把两侧输入罐的流体加热成等离子直写仿星器
		plasma_heater = ((Block) new BlockPlasmaHeater())
			.setBlockName("plasma_heater")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(20.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		plasma_heater.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(plasma_heater, com.hbm.items.block.ItemBlockBase.class, "plasma_heater");
		GameRegistry.registerTileEntity(TileEntityPlasmaHeater.class, "makentmgreatagain.plasma_heater");

		// 超临界磁流体膨胀发电机：11×5×5 无 GUI 多方块（1 mB 超临界蒸汽 -> 10M HE + 10 mB 水）
		supercritical_mhd_generator = ((Block) new com.makentmgreatagain.blocks.BlockSupercriticalMHDGenerator())
			.setBlockName("supercritical_mhd_generator")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(20.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		supercritical_mhd_generator.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(supercritical_mhd_generator, com.hbm.items.block.ItemBlockBase.class, "supercritical_mhd_generator");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntitySupercriticalMHDGenerator.class, "makentmgreatagain.supercritical_mhd_generator");

		// 工业种植站：7×7×5 多方块（模型与材质预览版）
		industrial_cultivation_station = ((Block) new com.makentmgreatagain.blocks.BlockIndustrialCultivationStation())
			.setBlockName("industrial_cultivation_station")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(25.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		industrial_cultivation_station.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(industrial_cultivation_station, com.hbm.items.block.ItemBlockBase.class, "industrial_cultivation_station");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityIndustrialCultivationStation.class, "makentmgreatagain.industrial_cultivation_station");

		// 流体传送器 / 物品传送器（单方块，无需供电）
		xen_fluid_transceiver = new com.makentmgreatagain.blocks.BlockXenTransceiver(true).setBlockName("xen_fluid_transceiver");
		GameRegistry.registerBlock(xen_fluid_transceiver, "xen_fluid_transceiver");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityXenFluidTransceiver.class, "makentmgreatagain.xen_fluid_transceiver");

		xen_item_transceiver = new com.makentmgreatagain.blocks.BlockXenTransceiver(false).setBlockName("xen_item_transceiver");
		GameRegistry.registerBlock(xen_item_transceiver, "xen_item_transceiver");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityXenItemTransceiver.class, "makentmgreatagain.xen_item_transceiver");

		// 地核熔岩裂隙（下界基岩层 3×3 生成，不可破坏无掉落，地核熔岩开采机的开采对象）
		core_fissure = ((Block) new BlockCoreFissure())
			.setBlockName("core_fissure")
			.setBlockTextureName("makentmgreatagain:core_fissure");

		GameRegistry.registerBlock(core_fissure, "core_fissure");

		// 海面立管钻机（3×3×8 多方块，±X 两面各 3 个电力/流体通用接口）
		riser_rig = ((Block) new BlockRiserRig())
			.setBlockName("riser_rig")
			.setBlockTextureName("minecraft:iron_block")
			.setHardness(5.0F)
			.setResistance(20.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		riser_rig.setHarvestLevel("pickaxe", 2);

		GameRegistry.registerBlock(riser_rig, "riser_rig");
		GameRegistry.registerTileEntity(TileEntityRiserRig.class, "makentmgreatagain.riser_rig");

		// 钻机泵送时在世界里逐格落下的输送管道（内部方块，不在创造模式物品栏里）
		riser_pipe = new BlockRiserPipe();
		GameRegistry.registerBlock(riser_pipe, "riser_pipe");
		GameRegistry.registerTileEntity(TileEntityRiserPipe.class, "makentmgreatagain.riser_pipe");

		// 地下开采钻（复刻原版磕头机模型、动画与 GUI）
		underground_drill = ((Block) new com.makentmgreatagain.blocks.BlockUndergroundDrill())
			.setBlockName("underground_drill")
			.setBlockTextureName(RefStrings.MODID + ":block_steel")
			.setHardness(5.0F)
			.setResistance(20.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		underground_drill.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(underground_drill, ItemBlockBase.class, "underground_drill");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityUndergroundDrill.class, "makentmgreatagain.underground_drill");

		// 工业酸洗洗矿机（7×3×4 重工业酸洗选矿多方块）
		machine_acid_ore_washer = ((Block) new com.makentmgreatagain.blocks.BlockAcidOreWasher())
			.setBlockName("machine_acid_ore_washer")
			.setBlockTextureName(RefStrings.MODID + ":block_steel")
			.setHardness(5.0F)
			.setResistance(20.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		machine_acid_ore_washer.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(machine_acid_ore_washer, ItemBlockBase.class, "machine_acid_ore_washer");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityAcidOreWasher.class, "makentmgreatagain.acid_ore_washer");

		// 铁质大规模存储单元：UI/功能照抄本体，容量 1000
		iron_mass_storage = new BlockIronMassStorage()
			.setBlockName("iron_mass_storage")
			.setStepSound(Block.soundTypeMetal)
			.setHardness(5.0F)
			.setResistance(10.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		// ItemBlockBase 会把方块实现的 ITooltipProvider 接到物品提示上
		GameRegistry.registerBlock(iron_mass_storage, ItemBlockBase.class, "iron_mass_storage");
		GameRegistry.registerTileEntity(TileEntityIronMassStorage.class, "makentmgreatagain.iron_mass_storage");

		// 高级管锚：属性照抄本体，只把最大连接距离从 10m 提到 25m
		pipe_anchor_advanced = new BlockPipeAnchorAdvanced()
			.setBlockName("pipe_anchor_advanced")
			.setStepSound(ModSoundTypes.pipe)
			.setHardness(5.0F)
			.setResistance(10.0F)
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES)
			// 粒子和原版管锚一样使用 HBM 的钢板贴图；外观差异交给连接处的 3D 法兰/铆钉
			.setBlockTextureName(RefStrings.MODID + ":block_steel");
		// 必须和本体一样用 ItemBlockBase 注册，否则方块实现的 ITooltipProvider 不会被物品提示调用
		GameRegistry.registerBlock(pipe_anchor_advanced, ItemBlockBase.class, "pipe_anchor_advanced");
		GameRegistry.registerTileEntity(TileEntityPipeAnchorAdvanced.class, "makentmgreatagain.pipe_anchor_advanced");

		// ---------------- 弃用单方块元件（电池 / 电容 / 电容总线）----------------
		// 从 HBM 复制而来：无 TE、不存电、无 GUI，纯粹携带数值，供大型多方块电池组
		// 成型时反查容量与放电速率。方块名统一加 mnga_ 前缀，避免和 HBM 原版撞名。
		// 注册名 = "mnga_" + spec.name；反查索引 batteryCells 用 spec.name 作键。
		registerBatteryCells();

		// 大型电池组（PWR 式成型）
		registerBatteryArray();

		// 模块化精馏塔（PWR 式任意封闭造型成型）
		registerDistillTower();

		// 物品投送探头
		atomic_probe = new com.makentmgreatagain.blocks.BlockAtomicProbe()
			.setBlockName("atomic_probe")
			.setBlockTextureName(RefStrings.MODID + ":block_steel")
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		atomic_probe.setHarvestLevel("pickaxe", 1);
		GameRegistry.registerBlock(atomic_probe, ItemBlockBase.class, "atomic_probe");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityAtomicProbe.class, "makentmgreatagain.atomic_probe");

		// 流体投送探头
		fluid_probe = new com.makentmgreatagain.blocks.BlockFluidProbe()
			.setBlockName("fluid_probe")
			.setBlockTextureName(RefStrings.MODID + ":block_steel")
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		fluid_probe.setHarvestLevel("pickaxe", 1);
		GameRegistry.registerBlock(fluid_probe, ItemBlockBase.class, "fluid_probe");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityFluidProbe.class, "makentmgreatagain.fluid_probe");

		// 高级自动工作台
		machine_advanced_autocrafter = new com.makentmgreatagain.blocks.BlockAdvancedAutocrafter()
			.setBlockName("machine_advanced_autocrafter")
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		machine_advanced_autocrafter.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(machine_advanced_autocrafter, ItemBlockBase.class, "machine_advanced_autocrafter");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityAdvancedAutocrafter.class, "makentmgreatagain.advanced_autocrafter");

		// 高压电铁丝网 & 端点供电柱
		electric_fence = new com.makentmgreatagain.blocks.BlockElectricFence()
			.setBlockName("electric_fence")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		electric_fence.setHarvestLevel("pickaxe", 1);
		GameRegistry.registerBlock(electric_fence, ItemBlockBase.class, "electric_fence");

		electric_fence_post = new com.makentmgreatagain.blocks.BlockElectricFencePost()
			.setBlockName("electric_fence_post")
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		electric_fence_post.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(electric_fence_post, ItemBlockBase.class, "electric_fence_post");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityElectricFencePost.class, "makentmgreatagain.electric_fence_post");

		// 快子诱导核跃迁系统（5×3×3 多方块机器，8 个齐平地面接口）
		machine_tachyon_transition_system = new com.makentmgreatagain.blocks.BlockTachyonTransitionSystem()
			.setBlockName("machine_tachyon_transition_system")
			.setBlockTextureName(RefStrings.MODID + ":block_steel")
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		machine_tachyon_transition_system.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(machine_tachyon_transition_system, ItemBlockBase.class, "machine_tachyon_transition_system");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityTachyonTransitionSystem.class, "makentmgreatagain.tachyon_transition_system");

		// 工业发酵器（5×3×4 多方块机器，6 个齐平地面接口）
		machine_industrial_fermenter = new com.makentmgreatagain.blocks.BlockIndustrialFermenter()
			.setBlockName("machine_industrial_fermenter")
			.setBlockTextureName(RefStrings.MODID + ":block_steel")
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		machine_industrial_fermenter.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(machine_industrial_fermenter, ItemBlockBase.class, "machine_industrial_fermenter");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityIndustrialFermenter.class, "makentmgreatagain.industrial_fermenter");

		// 工业酿造机（沿用旧版催化重整模型与三段多方块结构，支持自由酿造/辐照速陈与 GUI）
		machine_industrial_brewer = new com.makentmgreatagain.blocks.BlockIndustrialBrewer()
			.setBlockName("machine_industrial_brewer")
			.setBlockTextureName(RefStrings.MODID + ":block_steel")
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		machine_industrial_brewer.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(machine_industrial_brewer, ItemBlockBase.class, "machine_industrial_brewer");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityIndustrialBrewer.class, "makentmgreatagain.industrial_brewer");

		// 桌面 3D 展示酒瓶（纯放置态方块，不进创造栏；破坏粒子沿用原版玻璃贴图避免紫黑块）
		display_bottle = new com.makentmgreatagain.blocks.BlockDisplayBottle()
			.setBlockName("display_bottle")
			.setBlockTextureName("glass");
		GameRegistry.registerBlock(display_bottle, "display_bottle");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityDisplayBottle.class, "makentmgreatagain.display_bottle");

		// 5 种材质敞口酿酒大桶（木/砖/铅/冰/地狱岩，容量统一 8000 mB = 8 瓶，内置计时器不接受调时间）
		brew_vat_wood = new com.makentmgreatagain.blocks.BlockBrewVat(com.makentmgreatagain.blocks.BlockBrewVat.VatMaterial.WOOD)
			.setBlockName("brew_vat_wood");
		GameRegistry.registerBlock(brew_vat_wood, ItemBlockBase.class, "brew_vat_wood");

		brew_vat_brick = new com.makentmgreatagain.blocks.BlockBrewVat(com.makentmgreatagain.blocks.BlockBrewVat.VatMaterial.BRICK)
			.setBlockName("brew_vat_brick");
		GameRegistry.registerBlock(brew_vat_brick, ItemBlockBase.class, "brew_vat_brick");

		brew_vat_lead = new com.makentmgreatagain.blocks.BlockBrewVat(com.makentmgreatagain.blocks.BlockBrewVat.VatMaterial.LEAD)
			.setBlockName("brew_vat_lead");
		GameRegistry.registerBlock(brew_vat_lead, ItemBlockBase.class, "brew_vat_lead");

		brew_vat_ice = new com.makentmgreatagain.blocks.BlockBrewVat(com.makentmgreatagain.blocks.BlockBrewVat.VatMaterial.ICE)
			.setBlockName("brew_vat_ice");
		GameRegistry.registerBlock(brew_vat_ice, ItemBlockBase.class, "brew_vat_ice");

		brew_vat_netherrack = new com.makentmgreatagain.blocks.BlockBrewVat(com.makentmgreatagain.blocks.BlockBrewVat.VatMaterial.NETHERRACK)
			.setBlockName("brew_vat_netherrack");
		GameRegistry.registerBlock(brew_vat_netherrack, ItemBlockBase.class, "brew_vat_netherrack");

		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityBrewVat.class, "makentmgreatagain.brew_vat");

		// 一次性核加热自热火锅
		nuclear_hotpot = new com.makentmgreatagain.blocks.BlockNuclearHotpot()
			.setBlockName("nuclear_hotpot");
		GameRegistry.registerBlock(nuclear_hotpot, ItemBlockBase.class, "nuclear_hotpot");

		// 6 种原版木板藏酒柜（单格放 2 瓶，左右上下四面无缝连接，纯陈列不陈酿）
		wine_cabinet_oak = new com.makentmgreatagain.blocks.BlockWineCabinet(com.makentmgreatagain.blocks.BlockWineCabinet.WoodType.OAK)
			.setBlockName("wine_cabinet_oak");
		GameRegistry.registerBlock(wine_cabinet_oak, ItemBlockBase.class, "wine_cabinet_oak");

		wine_cabinet_spruce = new com.makentmgreatagain.blocks.BlockWineCabinet(com.makentmgreatagain.blocks.BlockWineCabinet.WoodType.SPRUCE)
			.setBlockName("wine_cabinet_spruce");
		GameRegistry.registerBlock(wine_cabinet_spruce, ItemBlockBase.class, "wine_cabinet_spruce");

		wine_cabinet_birch = new com.makentmgreatagain.blocks.BlockWineCabinet(com.makentmgreatagain.blocks.BlockWineCabinet.WoodType.BIRCH)
			.setBlockName("wine_cabinet_birch");
		GameRegistry.registerBlock(wine_cabinet_birch, ItemBlockBase.class, "wine_cabinet_birch");

		wine_cabinet_jungle = new com.makentmgreatagain.blocks.BlockWineCabinet(com.makentmgreatagain.blocks.BlockWineCabinet.WoodType.JUNGLE)
			.setBlockName("wine_cabinet_jungle");
		GameRegistry.registerBlock(wine_cabinet_jungle, ItemBlockBase.class, "wine_cabinet_jungle");

		wine_cabinet_acacia = new com.makentmgreatagain.blocks.BlockWineCabinet(com.makentmgreatagain.blocks.BlockWineCabinet.WoodType.ACACIA)
			.setBlockName("wine_cabinet_acacia");
		GameRegistry.registerBlock(wine_cabinet_acacia, ItemBlockBase.class, "wine_cabinet_acacia");

		wine_cabinet_dark_oak = new com.makentmgreatagain.blocks.BlockWineCabinet(com.makentmgreatagain.blocks.BlockWineCabinet.WoodType.DARK_OAK)
			.setBlockName("wine_cabinet_dark_oak");
		GameRegistry.registerBlock(wine_cabinet_dark_oak, ItemBlockBase.class, "wine_cabinet_dark_oak");

		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityWineCabinet.class, "makentmgreatagain.wine_cabinet");

		// 投送中继节点（普通 32 格 + 高级 128 格，共用 TileEntityDeliveryRelay）
		delivery_relay = new com.makentmgreatagain.blocks.BlockDeliveryRelay(false)
			.setBlockName("delivery_relay")
			.setBlockTextureName(RefStrings.MODID + ":block_steel")
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		delivery_relay.setHarvestLevel("pickaxe", 1);
		GameRegistry.registerBlock(delivery_relay, ItemBlockBase.class, "delivery_relay");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityDeliveryRelay.class, "makentmgreatagain.delivery_relay");

		delivery_relay_adv = new com.makentmgreatagain.blocks.BlockDeliveryRelay(true)
			.setBlockName("delivery_relay_adv")
			.setBlockTextureName(RefStrings.MODID + ":block_steel")
			.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		delivery_relay_adv.setHarvestLevel("pickaxe", 1);
		GameRegistry.registerBlock(delivery_relay_adv, ItemBlockBase.class, "delivery_relay_adv");

		// 「欧罗巴失联」第 1 期：先注册 Forge 流体与自定义世界类型，再注册酸腐核海水方块与热液喷口
		com.makentmgreatagain.europa.EuropaLostMode.preInit();
		acid_nuclear_seawater = new com.makentmgreatagain.europa.BlockAcidNuclearSeawater(
				com.makentmgreatagain.europa.EuropaLostMode.FLUID_ACID_NUCLEAR_SEAWATER);
		GameRegistry.registerBlock(acid_nuclear_seawater, "acid_nuclear_seawater");

		hydrothermal_vent = new com.makentmgreatagain.europa.BlockHydrothermalVent();
		GameRegistry.registerBlock(hydrothermal_vent, "hydrothermal_vent");
		GameRegistry.registerTileEntity(com.makentmgreatagain.europa.TileEntityHydrothermalVent.class,
				"makentmgreatagain.hydrothermal_vent");

		acid_silt = new com.makentmgreatagain.europa.BlockEuropaSeabed(
				"acid_silt", Material.ground, Block.soundTypeGravel,
				0.8F, 2.5F, "shovel", 0, null);
		GameRegistry.registerBlock(acid_silt, ItemBlockBase.class, "acid_silt");

		corroded_seabed_rock = new com.makentmgreatagain.europa.BlockEuropaSeabed(
				"corroded_seabed_rock", Material.rock, Block.soundTypeStone,
				1.8F, 8.0F, "pickaxe", 1, null);
		GameRegistry.registerBlock(corroded_seabed_rock, ItemBlockBase.class, "corroded_seabed_rock");

		haloniter_rock = new com.makentmgreatagain.europa.BlockEuropaSeabed(
				"haloniter_rock", Material.rock, Block.soundTypeStone,
				1.8F, 8.0F, "pickaxe", 1, null);
		GameRegistry.registerBlock(haloniter_rock, ItemBlockBase.class, "haloniter_rock");
		net.minecraftforge.oredict.OreDictionary.registerOre("oreHaloniter", haloniter_rock);

		eeloo_rock = new com.makentmgreatagain.europa.BlockEelooRock();
		GameRegistry.registerBlock(eeloo_rock, "eeloo_rock");
		net.minecraftforge.oredict.OreDictionary.registerOre("stone", eeloo_rock);

		eeloo_cobblestone = new com.makentmgreatagain.europa.BlockEelooDecor.BlockEelooStoneSolid(
				"eeloo_cobblestone", "eeloo_cobblestone", 2.0F);
		GameRegistry.registerBlock(eeloo_cobblestone, "eeloo_cobblestone");
		net.minecraftforge.oredict.OreDictionary.registerOre("cobblestone", eeloo_cobblestone);

		eeloo_stone_bricks = new com.makentmgreatagain.europa.BlockEelooDecor.BlockEelooStoneSolid(
				"eeloo_stone_bricks", "eeloo_stone_bricks", 1.5F);
		GameRegistry.registerBlock(eeloo_stone_bricks, "eeloo_stone_bricks");
		net.minecraftforge.oredict.OreDictionary.registerOre("stoneBricks", new net.minecraft.item.ItemStack(net.minecraft.init.Blocks.stonebrick, 1, 0));
		net.minecraftforge.oredict.OreDictionary.registerOre("stoneBricks", eeloo_stone_bricks);

		eeloo_chiseled_stone_bricks = new com.makentmgreatagain.europa.BlockEelooDecor.BlockEelooStoneSolid(
				"eeloo_chiseled_stone_bricks", "eeloo_chiseled_stone_bricks", 1.5F);
		GameRegistry.registerBlock(eeloo_chiseled_stone_bricks, "eeloo_chiseled_stone_bricks");

		eeloo_rock_slab = new com.makentmgreatagain.europa.BlockEelooDecor.BlockEelooSlab(
				false, 0, "eeloo_rock_slab", "eeloo_rock", 1.5F);
		eeloo_rock_double_slab = new com.makentmgreatagain.europa.BlockEelooDecor.BlockEelooSlab(
				true, 0, "eeloo_rock_double_slab", "eeloo_rock", 1.5F);
		GameRegistry.registerBlock(eeloo_rock_slab, com.makentmgreatagain.europa.BlockEelooDecor.ItemEelooRockSlab.class, "eeloo_rock_slab");
		GameRegistry.registerBlock(eeloo_rock_double_slab, com.makentmgreatagain.europa.BlockEelooDecor.ItemEelooRockSlab.class, "eeloo_rock_double_slab");

		eeloo_cobblestone_slab = new com.makentmgreatagain.europa.BlockEelooDecor.BlockEelooSlab(
				false, 1, "eeloo_cobblestone_slab", "eeloo_cobblestone", 2.0F);
		eeloo_cobblestone_double_slab = new com.makentmgreatagain.europa.BlockEelooDecor.BlockEelooSlab(
				true, 1, "eeloo_cobblestone_double_slab", "eeloo_cobblestone", 2.0F);
		GameRegistry.registerBlock(eeloo_cobblestone_slab, com.makentmgreatagain.europa.BlockEelooDecor.ItemEelooCobbleSlab.class, "eeloo_cobblestone_slab");
		GameRegistry.registerBlock(eeloo_cobblestone_double_slab, com.makentmgreatagain.europa.BlockEelooDecor.ItemEelooCobbleSlab.class, "eeloo_cobblestone_double_slab");

		eeloo_stone_bricks_slab = new com.makentmgreatagain.europa.BlockEelooDecor.BlockEelooSlab(
				false, 2, "eeloo_stone_bricks_slab", "eeloo_stone_bricks", 1.5F);
		eeloo_stone_bricks_double_slab = new com.makentmgreatagain.europa.BlockEelooDecor.BlockEelooSlab(
				true, 2, "eeloo_stone_bricks_double_slab", "eeloo_stone_bricks", 1.5F);
		GameRegistry.registerBlock(eeloo_stone_bricks_slab, com.makentmgreatagain.europa.BlockEelooDecor.ItemEelooBrickSlab.class, "eeloo_stone_bricks_slab");
		GameRegistry.registerBlock(eeloo_stone_bricks_double_slab, com.makentmgreatagain.europa.BlockEelooDecor.ItemEelooBrickSlab.class, "eeloo_stone_bricks_double_slab");

		eeloo_rock_stairs = new com.makentmgreatagain.europa.BlockEelooDecor.BlockEelooStairs(
				eeloo_rock, "eeloo_rock_stairs", 1.5F);
		GameRegistry.registerBlock(eeloo_rock_stairs, "eeloo_rock_stairs");

		eeloo_cobblestone_stairs = new com.makentmgreatagain.europa.BlockEelooDecor.BlockEelooStairs(
				eeloo_cobblestone, "eeloo_cobblestone_stairs", 2.0F);
		GameRegistry.registerBlock(eeloo_cobblestone_stairs, "eeloo_cobblestone_stairs");

		eeloo_stone_bricks_stairs = new com.makentmgreatagain.europa.BlockEelooDecor.BlockEelooStairs(
				eeloo_stone_bricks, "eeloo_stone_bricks_stairs", 1.5F);
		GameRegistry.registerBlock(eeloo_stone_bricks_stairs, "eeloo_stone_bricks_stairs");

		eeloo_cobblestone_wall = new com.makentmgreatagain.europa.BlockEelooDecor.BlockEelooWall(
				eeloo_cobblestone, "eeloo_cobblestone_wall");
		GameRegistry.registerBlock(eeloo_cobblestone_wall, "eeloo_cobblestone_wall");

		positive_air_scrubber = new com.makentmgreatagain.europa.BlockPositiveAirScrubber();
		GameRegistry.registerBlock(positive_air_scrubber, ItemBlockBase.class, "positive_air_scrubber");
		GameRegistry.registerTileEntity(
				com.makentmgreatagain.europa.TileEntityPositiveAirScrubber.class,
				"makentmgreatagain.positive_air_scrubber");

		air_curtain_emitter = new com.makentmgreatagain.europa.BlockAirCurtainEmitter();
		GameRegistry.registerBlock(air_curtain_emitter, ItemBlockBase.class, "air_curtain_emitter");
		GameRegistry.registerTileEntity(
				com.makentmgreatagain.europa.TileEntityAirCurtainEmitter.class,
				"makentmgreatagain.air_curtain_emitter");

		air_curtain_field = new com.makentmgreatagain.europa.BlockAirCurtainField();
		GameRegistry.registerBlock(air_curtain_field, "air_curtain_field");

		machine_selective_intake = new com.makentmgreatagain.blocks.BlockSelectiveIntake();
		machine_selective_intake.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(machine_selective_intake, ItemBlockBase.class, "machine_selective_intake");
		GameRegistry.registerTileEntity(
				com.makentmgreatagain.tileentity.TileEntitySelectiveIntake.class,
				"makentmgreatagain.machine_selective_intake");

		machine_adjustable_vent = new com.makentmgreatagain.blocks.BlockAdjustableVent();
		machine_adjustable_vent.setHarvestLevel("pickaxe", 1);
		GameRegistry.registerBlock(machine_adjustable_vent, ItemBlockBase.class, "machine_adjustable_vent");
		GameRegistry.registerTileEntity(
				com.makentmgreatagain.tileentity.TileEntityAdjustableVent.class,
				"makentmgreatagain.machine_adjustable_vent");

		acid_glowstick = new com.makentmgreatagain.europa.BlockAcidGlowstick();
		GameRegistry.registerBlock(acid_glowstick, ItemBlockBase.class, "acid_glowstick");

		orbital_drop_beacon = new com.makentmgreatagain.europa.BlockOrbitalDropBeacon();
		GameRegistry.registerBlock(orbital_drop_beacon, ItemBlockBase.class, "orbital_drop_beacon");

		acid_rain_collector = new com.makentmgreatagain.europa.BlockAcidRainCollector();
		GameRegistry.registerBlock(acid_rain_collector, ItemBlockBase.class, "acid_rain_collector");
		GameRegistry.registerTileEntity(
				com.makentmgreatagain.europa.TileEntityAcidRainCollector.class,
				"makentmgreatagain.acid_rain_collector");

		rain_catchment_mesh = new com.makentmgreatagain.europa.BlockRainCatchmentMesh();
		GameRegistry.registerBlock(rain_catchment_mesh, ItemBlockBase.class, "rain_catchment_mesh");

	}

	/** 大型电池组：外壳/端口/控制器/成型壳 + 两个 TE。 */
	private static void registerBatteryArray() {
		battery_array_casing = new com.makentmgreatagain.blocks.BlockBatteryArrayPart(false)
			.setBlockName("mnga_battery_array_casing");
		GameRegistry.registerBlock(battery_array_casing, com.hbm.items.block.ItemBlockBase.class, "mnga_battery_array_casing");

		battery_array_port = new com.makentmgreatagain.blocks.BlockBatteryArrayPart(true)
			.setBlockName("mnga_battery_array_port");
		GameRegistry.registerBlock(battery_array_port, com.hbm.items.block.ItemBlockBase.class, "mnga_battery_array_port");

		battery_array_controller = new com.makentmgreatagain.blocks.BlockBatteryArrayController()
			.setBlockName("mnga_battery_array_controller");
		GameRegistry.registerBlock(battery_array_controller, "mnga_battery_array_controller");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityBatteryArray.class, "makentmgreatagain.battery_array_controller");

		battery_array_shell = new com.makentmgreatagain.blocks.BlockBatteryArrayShell()
			.setBlockName("mnga_battery_array_shell");
		GameRegistry.registerBlock(battery_array_shell, "mnga_battery_array_shell");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityBatteryArrayShell.class, "makentmgreatagain.battery_array_shell");
	}

	/** 模块化精馏塔：控制器/外壳/观察窗/接口/6种内部核心块/3种成型占位壳 + 2 个 TE。 */
	private static void registerDistillTower() {
		distill_controller = new com.makentmgreatagain.blocks.distill.BlockDistillController()
			.setBlockName("mnga_distill_controller");
		GameRegistry.registerBlock(distill_controller, ItemBlockBase.class, "mnga_distill_controller");
		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityDistillTower.class, "makentmgreatagain.distill_controller");

		distill_casing = new com.makentmgreatagain.blocks.distill.BlockDistillPart(false)
			.setBlockName("mnga_distill_casing");
		GameRegistry.registerBlock(distill_casing, ItemBlockBase.class, "mnga_distill_casing");

		distill_glass = new com.makentmgreatagain.blocks.distill.BlockDistillGlass()
			.setBlockName("mnga_distill_glass");
		GameRegistry.registerBlock(distill_glass, ItemBlockBase.class, "mnga_distill_glass");

		distill_port = new com.makentmgreatagain.blocks.distill.BlockDistillPart(true)
			.setBlockName("mnga_distill_port");
		GameRegistry.registerBlock(distill_port, ItemBlockBase.class, "mnga_distill_port");

		distill_reboiler = new com.makentmgreatagain.blocks.distill.BlockDistillCore(
				com.makentmgreatagain.blocks.distill.DistillCoreType.REBOILER)
			.setBlockName("mnga_distill_reboiler");
		GameRegistry.registerBlock(distill_reboiler, ItemBlockBase.class, "mnga_distill_reboiler");

		distill_tray = new com.makentmgreatagain.blocks.distill.BlockDistillCore(
				com.makentmgreatagain.blocks.distill.DistillCoreType.TRAY)
			.setBlockName("mnga_distill_tray");
		GameRegistry.registerBlock(distill_tray, ItemBlockBase.class, "mnga_distill_tray");

		distill_packing_copper = new com.makentmgreatagain.blocks.distill.BlockDistillCore(
				com.makentmgreatagain.blocks.distill.DistillCoreType.COPPER_PACKING)
			.setBlockName("mnga_distill_packing_copper");
		GameRegistry.registerBlock(distill_packing_copper, ItemBlockBase.class, "mnga_distill_packing_copper");

		distill_packing_lead = new com.makentmgreatagain.blocks.distill.BlockDistillCore(
				com.makentmgreatagain.blocks.distill.DistillCoreType.LEAD_PACKING)
			.setBlockName("mnga_distill_packing_lead");
		GameRegistry.registerBlock(distill_packing_lead, ItemBlockBase.class, "mnga_distill_packing_lead");

		distill_condenser = new com.makentmgreatagain.blocks.distill.BlockDistillCore(
				com.makentmgreatagain.blocks.distill.DistillCoreType.CONDENSER)
			.setBlockName("mnga_distill_condenser");
		GameRegistry.registerBlock(distill_condenser, ItemBlockBase.class, "mnga_distill_condenser");

		distill_vacuum = new com.makentmgreatagain.blocks.distill.BlockDistillCore(
				com.makentmgreatagain.blocks.distill.DistillCoreType.VACUUM)
			.setBlockName("mnga_distill_vacuum");
		GameRegistry.registerBlock(distill_vacuum, ItemBlockBase.class, "mnga_distill_vacuum");

		distill_shell = new com.makentmgreatagain.blocks.distill.BlockDistillShell()
			.setBlockName("mnga_distill_shell");
		GameRegistry.registerBlock(distill_shell, "mnga_distill_shell");

		distill_shell_glass = new com.makentmgreatagain.blocks.distill.BlockDistillShellGlass()
			.setBlockName("mnga_distill_shell_glass");
		GameRegistry.registerBlock(distill_shell_glass, "mnga_distill_shell_glass");

		distill_shell_core = new com.makentmgreatagain.blocks.distill.BlockDistillShellCore()
			.setBlockName("mnga_distill_shell_core");
		GameRegistry.registerBlock(distill_shell_core, "mnga_distill_shell_core");

		GameRegistry.registerTileEntity(com.makentmgreatagain.tileentity.TileEntityDistillShell.class, "makentmgreatagain.distill_shell");
	}

	/**
	 * 注册所有弃用单方块元件（4 电池 + 4 电容）。
	 *
	 * <p>两种方块类：</p>
	 * <ul>
	 *   <li>{@link BlockAddonBattery} —— 电池，普通方块带三面贴图；</li>
	 *   <li>{@link BlockAddonCapacitor} —— 储能电容，OBJ 模型渲染，底座恒朝下。</li>
	 * </ul>
	 *
	 * <p>都登记进 {@link #batteryCells}（spec.name → Block），多方块成型时按结构里
	 * 出现的是哪种元件反查 {@link BatteryCellSpec} 拿数值。</p>
	 *
	 * <p><b>必须用 {@code ItemBlockBase} 注册</b>：默认 ItemBlock 不会调用方块的
	 * {@code addInformation}，那样提示里的容量/速率就一个字都不显示。
	 * {@code ItemBlockBase} 会把 {@code ITooltipProvider} 接到物品提示上
	 * （与本体 pipe_anchor_advanced / iron_mass_storage 同一做法）。</p>
	 */
	private static void registerBatteryCells() {

		// 电池：4 种
		for(BatteryCellSpec spec : BatteryCellSpec.batteries()) {
			Block block = new BlockAddonBattery(spec).setBlockName("mnga_" + spec.name);
			GameRegistry.registerBlock(block, ItemBlockBase.class, "mnga_" + spec.name);
			batteryCells.put(spec.name, block);
		}

		// 电容：4 种（总线已删除）
		for(BatteryCellSpec spec : BatteryCellSpec.capacitors()) {
			Block block = new BlockAddonCapacitor(spec).setBlockName("mnga_" + spec.name);
			GameRegistry.registerBlock(block, ItemBlockBase.class, "mnga_" + spec.name);
			batteryCells.put(spec.name, block);
		}
	}

	/**
	 * 注册一块金属储存块。方块名与贴图名统一为 {@code block_<材质>}，
	 * 贴图对应 {@code textures/blocks/block_<材质>.png}。
	 *
	 * <p>方块同样要登记矿物词典（{@code block<材质>}）才能进坩埚熔成 648 quanta 的液体，
	 * 登记位置见 {@link MNGAMetals#registerOreDict()}。</p>
	 *
	 * <p>掉落物一律用原版 {@code ItemBlock}：方块被破坏后走
	 * {@code Block.dropBlockAsItem} → 普通 {@code EntityItem}，不会换成耐摔合金系列
	 * 那种自旋升空的 {@code EntityItemHelicopter}。三块材质块（含
	 * {@code block_helicopter}）行为完全一致。</p>
	 */
	private static Block registerStorageBlock(String name) {
		Block block = new BlockStorageMetal()
			.setBlockName(name)
			// 必须用本模组的 modid；RefStrings.MODID 是 HBM 的 "hbm"，
			// 写成它会把贴图指到 hbm:block_xxx，找不到就是紫黑方块
			.setBlockTextureName(MakeNTMGreatAgain.MODID + ":" + name)
			.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		// setHarvestLevel 返回 void，不能链式
		block.setHarvestLevel("pickaxe", 2);
		GameRegistry.registerBlock(block, name);
		return block;
	}
}
