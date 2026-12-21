package com.makentmgreatagain.client;

import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.render.loader.HFRWavefrontObject;
import com.makentmgreatagain.MakeNTMGreatAgain;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.IModelCustom;

/**
 * 附属包自己的 3D 模型与贴图资源。
 */
@SideOnly(Side.CLIENT)
public class AddonModels {

	private AddonModels() { }

	/** 重生版巨尻-9000 储罐的模型贴图 */
	public static final ResourceLocation bat9000_tex = new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/fluid/bat9000_reborn.png");

	private static IModelCustom bat9000 = null;

	/** 首次调用时读取 obj 并建 VBO，之后复用 */
	public static IModelCustom bat9000Model() {
		if(bat9000 == null) {
			bat9000 = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/bat9000_reborn.obj"));
		}
		return bat9000;
	}

	/** 环境地下泵：机体沿用电动水泵的模型 */
	private static IModelCustom pump = null;

	public static IModelCustom pumpModel() {
		if(pump == null) {
			pump = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/pump.obj"));
		}
		return pump;
	}
	
	public static final ResourceLocation pump_default_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/fluid/environment_pump.png");

	/** 所有介质共用同一张贴图，形参保留是为了以后真要分图时不用改调用方。 */
	public static ResourceLocation pumpTexture(FluidType type) {
		return pump_default_tex;
	}

	/** 重生版换热器：5×3×1 机体，顶部 3×3 热面 */
	public static final ResourceLocation heatex_tex = new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/fluid/heatex_5x3.png");

	private static IModelCustom heatex = null;

	public static IModelCustom heatexModel() {
		if(heatex == null) {
			heatex = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/heatex_5x3.obj"));
		}
		return heatex;
	}

	/** 小型电解机：2×2×3 机体，底部两侧共四个流体 / 电力插座 */
	public static final ResourceLocation electrolyzer_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/processing/electrolyzer_2x3.png");

	private static IModelCustom electrolyzer = null;

	public static IModelCustom electrolyzerModel() {
		if(electrolyzer == null) {
			electrolyzer = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/electrolyzer_2x3.obj"));
		}
		return electrolyzer;
	}

	/** 电弧加热器：3×3 基座 + 正前方 1 格接线箱，2 格高；顶盖、接线箱、机体都用原版电加热器贴图，UV 与原版一一对应 */
	public static final ResourceLocation arc_heater_top_tex =
			new ResourceLocation("hbm", "textures/models/machines/electric_heater.png");

	/** 机体窗口里的立式铜管取自原版大型电弧炉，使用原版电弧炉贴图 */
	public static final ResourceLocation arc_heater_coil_tex =
			new ResourceLocation("hbm", "textures/models/machines/arc_furnace.png");

	private static IModelCustom arcHeaterBody = null;
	private static IModelCustom arcHeaterTop = null;
	private static IModelCustom arcHeaterCoil = null;

	public static IModelCustom arcHeaterBodyModel() {
		if(arcHeaterBody == null) {
			arcHeaterBody = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/archeater_body.obj"));
		}
		return arcHeaterBody;
	}

	public static IModelCustom arcHeaterTopModel() {
		if(arcHeaterTop == null) {
			arcHeaterTop = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/archeater_top.obj"));
		}
		return arcHeaterTop;
	}

	public static IModelCustom arcHeaterCoilModel() {
		if(arcHeaterCoil == null) {
			arcHeaterCoil = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/archeater_coil.obj"));
		}
		return arcHeaterCoil;
	}

	/** 大型离心机：沿用旧版回旋加速器的模型和贴图（Body + B1~B4 五个分组） */
	public static final ResourceLocation centrifuge_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/large_centrifuge/large_centrifuge.png");
	public static final ResourceLocation centrifuge_ashes =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/large_centrifuge/large_centrifuge_ashes.png");
	public static final ResourceLocation centrifuge_book =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/large_centrifuge/large_centrifuge_book.png");
	public static final ResourceLocation centrifuge_gavel =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/large_centrifuge/large_centrifuge_gavel.png");
	public static final ResourceLocation centrifuge_coin =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/large_centrifuge/large_centrifuge_coin.png");

	private static IModelCustom centrifuge = null;

	public static IModelCustom centrifugeModel() {
		if(centrifuge == null) {
			centrifuge = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/large_centrifuge.obj"));
		}
		return centrifuge;
	}

	/** 海面立管钻机：7×7 平台 + 16 格高桁架井架 */
	public static final ResourceLocation riser_rig_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/riser/riser_rig.png");

	private static IModelCustom riserRig = null;

	public static IModelCustom riserRigModel() {
		if(riserRig == null) {
			riserRig = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/riser_rig.obj"));
		}
		return riserRig;
	}

	/** 钻机向下延伸的输送管道（1 格高管段，单独贴图） */
	public static final ResourceLocation riser_pipe_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/riser/riser_pipe.png");

	private static IModelCustom riserPipe = null;

	public static IModelCustom riserPipeModel() {
		if(riserPipe == null) {
			riserPipe = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/riser_pipe.obj"));
		}
		return riserPipe;
	}

	/** 混合催化分馏塔：4×9×32 双塔催化重整装置，按材质分组、42 张原像素贴图 */
	public static class HcftPart {
		public final String group;
		public final ResourceLocation texture;

		public HcftPart(String group, String texName) {
			this.group = group;
			this.texture = new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/hcft/" + texName);
		}
	}

	public static final HcftPart[] hcft_parts = {
			new HcftPart("acidizerLadder", "acidizerladder.png"),
			new HcftPart("bankAlloy", "bankalloy.png"),
			new HcftPart("bankLower", "banklower.png"),
			new HcftPart("bankPaint", "bankpaint.png"),
			new HcftPart("bankPlate", "bankplate.png"),
			new HcftPart("bankShoulder", "bankshoulder.png"),
			new HcftPart("bearingLid", "bearinglid.png"),
			new HcftPart("blindFlangeBlue7", "blindflangeblue7.png"),
			new HcftPart("blindFlangeBlue8", "blindflangeblue8.png"),
			new HcftPart("blindFlangeOrange6", "blindflangeorange6.png"),
			new HcftPart("blindFlangeOrange7", "blindflangeorange7.png"),
			new HcftPart("blindFlangeOrange8", "blindflangeorange8.png"),
			new HcftPart("drumEdge", "drumedge.png"),
			new HcftPart("drumSkin", "drumskin.png"),
			new HcftPart("footCasting", "footcasting.png"),
			new HcftPart("frameBrace", "framebrace.png"),
			new HcftPart("framePost", "framepost.png"),
			new HcftPart("frameRail", "framerail.png"),
			new HcftPart("gaugeDrum", "gaugedrum.png"),
			new HcftPart("gaugeRear", "gaugerear.png"),
			new HcftPart("gaugeReceiver", "gaugereceiver.png"),
			new HcftPart("grate", "grate.png"),
			new HcftPart("ladderMC", "laddermc.png"),
			new HcftPart("machineDeck", "machinedeck.png"),
			new HcftPart("machinePort", "machineport.png"),
			new HcftPart("machineUnderside", "machineunderside.png"),
			new HcftPart("machineWall", "machinewall.png"),
			new HcftPart("pipeLight", "pipelight.png"),
			new HcftPart("railPanel", "railpanel.png"),
			new HcftPart("reformerNative", "reformernative.png"),
			new HcftPart("seatPadSide", "seatpadside.png"),
			new HcftPart("seatPadTop", "seatpadtop.png"),
			new HcftPart("steel", "steel.png"),
			new HcftPart("steelDark", "steeldark.png"),
			new HcftPart("steelEdge", "steeledge.png"),
			new HcftPart("towerBlue5", "towerblue5.png"),
			new HcftPart("towerNozzleBlue", "towernozzleblue.png"),
			new HcftPart("towerNozzleOrange", "towernozzleorange.png"),
			new HcftPart("towerOrange5", "towerorange5.png"),
			new HcftPart("towerRimBlue", "towerrimblue.png"),
			new HcftPart("towerRimOrange", "towerrimorange.png"),
			new HcftPart("tubeCarbon", "tubecarbon.png")
	};
	private static IModelCustom hybridCatalyticFractionTower = null;

	public static IModelCustom hybridCatalyticFractionTowerModel() {
		if(hybridCatalyticFractionTower == null) {
			hybridCatalyticFractionTower = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/hybrid_catalytic_fraction_tower.obj"));
		}
		return hybridCatalyticFractionTower;
	}

	/** 次临界核爆发生器：15×15×19，单 OBJ 按材质分组，贴图全部压缩到严格 16px/格 */
	public static class NegPart {
		public final String group;
		public final ResourceLocation texture;
		public final float r, g, b;
		public final boolean translucent;

		public NegPart(String group, String texName, float r, float g, float b, boolean translucent) {
			this.group = group;
			this.texture = new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/neg/" + texName);
			this.r = r;
			this.g = g;
			this.b = b;
			this.translucent = translucent;
		}

		public NegPart(String group, String texName, float r, float g, float b) {
			this(group, texName, r, g, b, false);
		}
	}

	public static final NegPart[] neg_parts = {
			new NegPart("barrelAtlas", "barrel_atlas.png", 1.000F, 1.000F, 1.000F),
			new NegPart("barrelEndAtlas", "barrel_end_atlas.png", 1.000F, 1.000F, 1.000F),
			new NegPart("baseAtlas", "base_atlas.png", 1.000F, 1.000F, 1.000F),
			new NegPart("brass", "tex16_copper.png", 0.595F, 0.460F, 0.299F),
			new NegPart("deepblack", "tex16_rubber.png", 0.095F, 0.108F, 0.118F),
			new NegPart("edge", "tex16_milled.png", 0.533F, 0.564F, 0.537F),
			new NegPart("fuelAtlas", "fuel_surface.png", 1.000F, 1.000F, 1.000F),
			new NegPart("guardWire", "tex16_guardwire.png", 1.000F, 1.000F, 1.000F),
			new NegPart("gun", "tex16_rubber.png", 0.170F, 0.216F, 0.227F),
			new NegPart("gunblue", "tex16_gunblue.png", 0.277F, 0.307F, 0.385F),
			new NegPart("icfLiner", "tex16_icfliner.png", 1.000F, 1.000F, 1.000F),
			new NegPart("icfRings", "tex16_icfrings.png", 1.000F, 1.000F, 1.000F),
			new NegPart("iron", "tex16_ironcast.png", 0.209F, 0.248F, 0.259F),
			new NegPart("oxide", "tex16_copper.png", 0.400F, 0.332F, 0.277F),
			new NegPart("reformerLight", "tex16_milled.png", 0.610F, 0.602F, 0.579F),
			new NegPart("reformerPort", "tex16_reformerport.png", 1.000F, 1.000F, 1.000F),
			new NegPart("reformerSeam", "tex16_cast.png", 0.449F, 0.441F, 0.422F),
			new NegPart("rib", "tex16_milled.png", 0.385F, 0.445F, 0.441F),
			new NegPart("rust", "tex16_copper.png", 0.575F, 0.366F, 0.245F),
			new NegPart("seal", "tex16_rubber.png", 0.135F, 0.209F, 0.216F),
			new NegPart("shadow", "tex16_rubber.png", 0.122F, 0.156F, 0.167F),
			new NegPart("shellAtlas", "shell_atlas.png", 1.000F, 1.000F, 1.000F),
			new NegPart("steel", "tex16_cast.png", 0.303F, 0.355F, 0.362F),
			new NegPart("svcElbow", "tex16_svcelbow.png", 1.000F, 1.000F, 1.000F),
			new NegPart("svcPipe", "tex16_svcpipe.png", 1.000F, 1.000F, 1.000F),
			new NegPart("vesselDialA", "tex16_vesseldiala.png", 1.000F, 1.000F, 1.000F),
			new NegPart("vesselDialB", "tex16_vesseldialb.png", 1.000F, 1.000F, 1.000F),
			new NegPart("vesselPaint", "tex16_vesselpaint.png", 1.000F, 1.000F, 1.000F),
			new NegPart("warningWindow", "tex16_window_warning.png", 1.000F, 1.000F, 1.000F),
			new NegPart("wireBlue", "tex16_rubber.png", 0.245F, 0.329F, 0.358F),
			new NegPart("wireClip", "tex16_milled.png", 0.471F, 0.475F, 0.441F),
			new NegPart("wireCoal", "tex16_rubber.png", 0.156F, 0.177F, 0.181F),
			new NegPart("wireTag", "tex16_paint.png", 0.696F, 0.602F, 0.377F),
			new NegPart("wireWarm", "tex16_rubber.png", 0.396F, 0.329F, 0.288F),
			new NegPart("glass", "tex16_glass.png", 1.000F, 1.000F, 1.000F, true)
	};
	private static IModelCustom negModel;

	public static IModelCustom negModel() {
		if(negModel == null) {
			negModel = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID,
					"models/machines/nuclear_explosion_generator.obj"));
		}
		return negModel;
	}

	/** 地核熔岩开采机（旧版 NTM 1.0.27 开发中机器「AMS发射极」的模型），5×5×6，另有熔毁模型/贴图 */
	public static final ResourceLocation core_lava_extractor_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/core_lava_extractor/core_lava_extractor.png");
	public static final ResourceLocation core_lava_extractor_destroyed_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/core_lava_extractor/core_lava_extractor_destroyed.png");
	private static IModelCustom coreLavaExtractor = null;
	private static IModelCustom coreLavaExtractorDestroyed = null;

	public static IModelCustom coreLavaExtractorModel() {
		if(coreLavaExtractor == null) {
			coreLavaExtractor = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/core_lava_extractor.obj"));
		}
		return coreLavaExtractor;
	}

	public static IModelCustom coreLavaExtractorDestroyedModel() {
		if(coreLavaExtractorDestroyed == null) {
			coreLavaExtractorDestroyed = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/core_lava_extractor_destroyed.obj"));
		}
		return coreLavaExtractorDestroyed;
	}

	/** 流体冷却机：3×3×7 机体，几何取 1.0.27_X5778 紧凑型压缩机的 condenser.obj（带 Fan1/Fan2 两个风扇）。
	 * 贴图必须是 compressor_compact.png 的涂装（黑黄警示条纹），不是蒸汽冷凝器的 condenser.png（深绿散热片）。 */
	public static final ResourceLocation fluid_cooler_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/fluid/fluid_cooler.png");

	private static IModelCustom fluidCooler = null;

	public static IModelCustom fluidCoolerModel() {
		if(fluidCooler == null) {
			fluidCooler = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/fluid_cooler.obj"));
		}
		return fluidCooler;
	}

	/** 排液管：本体排液管砍掉伸出两格后的 1×1×1 底座，底部内凹 2px 的圆形排口，UV 与原版一致 */
	public static final ResourceLocation drain_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/drain/drain.png");

	/** 小型钨排液管：同一张图按钨色加深后的版本 */
	public static final ResourceLocation drain_tungsten_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/drain/drain_tungsten.png");

	/** 可调节钢排液管：顶面加装红铜调节阀 */
	public static final ResourceLocation drain_adjustable_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/drain/drain_adjustable.png");

	/** 可调节钨排液管：顶面加装红铜调节阀 */
	public static final ResourceLocation drain_adjustable_tungsten_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/drain/drain_adjustable_tungsten.png");

	private static IModelCustom drain = null;

	public static IModelCustom drainModel() {
		if(drain == null) {
			drain = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/drain.obj"));
		}
		return drain;
	}

	/** 大型催化化工厂：8×4×8 机体，1.0.27_X4980 遗留型号的几何（Main 机体 + Fan1/Fan2 两个顶置风扇）与原始贴图 */
	public static final ResourceLocation large_catalytic_chemical_factory_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/processing/large_catalytic_chemical_factory.png");

	private static IModelCustom largeCatalyticChemicalFactory = null;

	public static IModelCustom largeCatalyticChemicalFactoryModel() {
		if(largeCatalyticChemicalFactory == null) {
			largeCatalyticChemicalFactory = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/large_catalytic_chemical_factory.obj"));
		}
		return largeCatalyticChemicalFactory;
	}

	/** 弃用单方块电容的 OBJ 模型（已复制进附属，五个分组 Top/Side/Bottom/InnerTop/InnerSide）。
	 *  渲染器用 {@link com.hbm.render.util.ObjUtil#renderPartWithIcon} 逐分组贴图标，
	 *  需要 HFRWavefrontObject 本体而非 VBO，所以这里不调 asVBO()。 */
	private static HFRWavefrontObject capacitor = null;

	public static HFRWavefrontObject capacitorModel() {
		if(capacitor == null) {
			capacitor = new HFRWavefrontObject(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/blocks/capacitor.obj")).noSmooth();
		}
		return capacitor;
	}

	/** 工业燃气轮机：4×13×4，Blender 模型按连通岛重排 UV 到一张 512×512 图集。
	 * 图集全部取自本体 industrial_turbine.png 的像素与配色：铆接深灰装甲 / 绿色涂装 / 浅灰金属件 /
	 * 混凝土基座 / 黑白散热百叶 / 横向加强肋 / 深色内框，另附仪表、辐射、警示、黄色格栅四个备用贴花格。 */
	public static final ResourceLocation industrial_gas_turbine_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/power/industrial_gas_turbine.png");

	private static IModelCustom industrialGasTurbine = null;

	public static IModelCustom industrialGasTurbineModel() {
		if(industrialGasTurbine == null) {
			industrialGasTurbine = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/industrial_gas_turbine.obj"));
		}
		return industrialGasTurbine;
	}

	/** 余热锅炉（HRSG）：7 宽 × 11 高 × 20 长，hot_gas_boiler.obj 单张统一 UV 图集（512×288） */
	public static final ResourceLocation hrsg_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/power/hot_gas_boiler.png");

	private static IModelCustom heatRecoverySteamGenerator = null;

	public static IModelCustom heatRecoverySteamGeneratorModel() {
		if(heatRecoverySteamGenerator == null) {
			heatRecoverySteamGenerator = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/hot_gas_boiler.obj"));
		}
		return heatRecoverySteamGenerator;
	}

	/** 尾气处理装置（11×12×12 无 GUI 多方块，模型 exhaust_so2.obj + 贴图 exhaust_so2.png） */
	public static final ResourceLocation exhaust_treatment_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/exhaust_so2.png");

	private static IModelCustom exhaustTreatment = null;

	public static IModelCustom exhaustTreatmentModel() {
		if(exhaustTreatment == null) {
			exhaustTreatment = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/exhaust_so2.obj"));
		}
		return exhaustTreatment;
	}

	/** 5×5×5 全连接余热管道（models/machines/hot_gas_ducts/hot_gas_duct_*.obj，共用 hot_gas_ducts.png） */
	public static final ResourceLocation hot_gas_duct_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/power/hot_gas_ducts.png");

	private static final Map<String, IModelCustom> hotGasDuctModels = new HashMap<String, IModelCustom>();

	public static IModelCustom hotGasDuctModel(String variant) {
		IModelCustom model = hotGasDuctModels.get(variant);
		if(model == null) {
			model = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID,
					"models/machines/hot_gas_ducts/hot_gas_duct_" + variant + ".obj"));
			hotGasDuctModels.put(variant, model);
		}
		return model;
	}

	/** 大型火力发电站：6×4×5，3 格厂房 + 2 格烟囱，256×256 图集 */
	public static final ResourceLocation large_thermal_power_station_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/power/large_thermal_power_station.png");

	private static IModelCustom largeThermalPowerStation = null;

	public static IModelCustom largeThermalPowerStationModel() {
		if(largeThermalPowerStation == null) {
			largeThermalPowerStation = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/large_thermal_power_station.obj"));
		}
		return largeThermalPowerStation;
	}

	/** 仿星器：31×29×9，模型 X ±14.89、Z ±13.94、高 8.806，512×512 烘焙图集 */
	public static final ResourceLocation stellarator_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/power/stellarator.png");

	private static IModelCustom stellarator = null;

	public static IModelCustom stellaratorModel() {
		if(stellarator == null) {
			stellarator = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/stellarator.obj"));
		}
		return stellarator;
	}

	/** 电力高炉：5×5×7，炉基 → 炉缸 → 炉腹 → 炉身收分 → 炉喉 → 顶盖平台 + 上料钟 */
	public static final ResourceLocation electric_blast_furnace_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/processing/electric_blast_furnace.png");

	private static IModelCustom electricBlastFurnace = null;

	public static IModelCustom electricBlastFurnaceModel() {
		if(electricBlastFurnace == null) {
			electricBlastFurnace = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/electric_blast_furnace.obj"));
		}
		return electricBlastFurnace;
	}

	/** 等离子加热器：21×7×8 长条机器，模型原点在核心格底面中心、长轴在 +X、桶管朝 -X */
	public static final ResourceLocation plasma_heater_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/power/plasma_heater.png");

	private static IModelCustom plasmaHeater = null;

	public static IModelCustom plasmaHeaterModel() {
		if(plasmaHeater == null) {
			plasmaHeater = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/plasma_heater.obj"));
		}
		return plasmaHeater;
	}

	/** 超临界磁流体膨胀发电机：11×5×5 无 GUI 多方块 */
	public static final ResourceLocation supercritical_mhd_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/power/supercritical_mhd_generator.png");

	private static IModelCustom supercriticalMhd = null;

	public static IModelCustom supercriticalMhdModel() {
		if(supercriticalMhd == null) {
			supercriticalMhd = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/supercritical_mhd_generator.obj"));
		}
		return supercriticalMhd;
	}

	/** 工业种植站：7×7×5 多方块模型（16px/格 UV） */
	public static final ResourceLocation industrial_cultivation_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/processing/industrial_cultivation_station.png");

	private static IModelCustom industrialCultivation = null;

	public static IModelCustom industrialCultivationModel() {
		if(industrialCultivation == null) {
			industrialCultivation = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/industrial_cultivation_station.obj"));
		}
		return industrialCultivation;
	}

	/** 流体传送器 / 物品传送器：1×1×1 单方块，参考 EIO 空间传送器外框 + 中心悬浮棱面晶体（含超频贴图变体） */
	public static final ResourceLocation xen_fluid_transceiver_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/network/xen/xen_fluid_transceiver.png");
	public static final ResourceLocation xen_fluid_transceiver_overclock_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/network/xen/xen_fluid_transceiver_overclock.png");
	public static final ResourceLocation xen_item_transceiver_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/network/xen/xen_item_transceiver.png");
	public static final ResourceLocation xen_item_transceiver_overclock_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/network/xen/xen_item_transceiver_overclock.png");

	private static IModelCustom xenTransceiver = null;

	public static IModelCustom xenTransceiverModel() {
		if(xenTransceiver == null) {
			xenTransceiver = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/xen_transceiver.obj"));
		}
		return xenTransceiver;
	}

	/** 原子投送探头：简洁 HBM 风格三段式云台模型（Base / Yoke / Head） */
	public static final ResourceLocation atomic_probe_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/network/probe/atomic_probe.png");

	private static IModelCustom atomicProbe = null;

	public static IModelCustom atomicProbeModel() {
		if(atomicProbe == null) {
			atomicProbe = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/atomic_probe.obj"));
		}
		return atomicProbe;
	}

	/** 投送中继节点：1×1×1 16px/格 6面贴面光学中继节点（Body / Core / LED） */
	public static final ResourceLocation delivery_relay_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/network/probe/delivery_relay.png");
	/** 高级投送中继节点（128 格，铒偏光翡翠绿光学核心） */
	public static final ResourceLocation delivery_relay_adv_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/network/probe/delivery_relay_adv.png");

	private static IModelCustom deliveryRelay = null;

	public static IModelCustom deliveryRelayModel() {
		if(deliveryRelay == null) {
			deliveryRelay = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/delivery_relay.obj"));
		}
		return deliveryRelay;
	}

	/** 快子诱导核跃迁系统：5×3×3 HBM 风格多方块模型（Body / Viewport / Pellet）与 128×128 紧凑 UV 图集 */
	public static final ResourceLocation tachyon_transition_system_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/processing/tachyon_transition_system.png");

	private static IModelCustom tachyonTransitionSystem = null;

	public static IModelCustom tachyonTransitionSystemModel() {
		if(tachyonTransitionSystem == null) {
			tachyonTransitionSystem = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/tachyon_transition_system.obj"));
		}
		return tachyonTransitionSystem;
	}

	/** 工业发酵器：5×3×4 HBM 风格多方块模型（Body / Fluid / Glass）与 256×224 UV 图集 */
	public static final ResourceLocation industrial_fermenter_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/processing/industrial_fermenter.png");

	private static IModelCustom industrialFermenter = null;

	public static IModelCustom industrialFermenterModel() {
		if(industrialFermenter == null) {
			industrialFermenter = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/industrial_fermenter.obj"));
		}
		return industrialFermenter;
	}

	/** 工业酿造机：沿用旧版催化重整装置（1.0.27_X4775）的 OBJ 与 UV 贴图 */
	public static final ResourceLocation industrial_brewer_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/processing/industrial_brewer.png");

	private static IModelCustom industrialBrewer = null;

	public static IModelCustom industrialBrewerModel() {
		if(industrialBrewer == null) {
			industrialBrewer = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/industrial_brewer.obj"));
		}
		return industrialBrewer;
	}

	// ==================== 3D 展示酒瓶（7 种造型 VBO + 像素风贴图） ====================

	public static final ResourceLocation bottle_wine_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/bottles/wine_classic.png");
	public static final ResourceLocation bottle_whisky_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/bottles/whisky_square.png");
	public static final ResourceLocation bottle_baijiu_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/bottles/baijiu_porcelain.png");
	public static final ResourceLocation bottle_clay_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/bottles/clay_jar.png");
	public static final ResourceLocation bottle_beer_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/bottles/beer_crown.png");
	public static final ResourceLocation bottle_nuclear_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/bottles/nuclear_containment.png");
	public static final ResourceLocation bottle_blind_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/bottles/blind_wrap.png");
	public static final ResourceLocation bottle_wuliangye_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/bottles/wuliangye_lotus.png");
	public static final ResourceLocation bottle_fenjiu_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/bottles/fenjiu_vase.png");
	public static final ResourceLocation bottle_sake_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/bottles/sake_tokkuri.png");
	public static final ResourceLocation bottle_tequila_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/bottles/tequila_agave.png");
	public static final ResourceLocation bottle_absinthe_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/bottles/absinthe_apothecary.png");
	public static final ResourceLocation bottle_champagne_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/bottles/champagne_flute.png");
	public static final ResourceLocation bottle_big_smoke_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/bottles/big_smoke_mega.png");
	public static final ResourceLocation bottle_yuzusoft_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/bottles/yuzusoft_rect.png");
	public static final ResourceLocation bottle_reagent_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/bottles/reagent_bottle.png");
	public static final ResourceLocation bottle_beer_mug_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/bottles/zhapi_purple.png");
	public static final ResourceLocation bottle_rapid_decay_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/bottles/rapid_decay_capsule.png");

	private static IModelCustom bottleWine = null;
	private static IModelCustom bottleWhisky = null;
	private static IModelCustom bottleBaijiu = null;
	private static IModelCustom bottleClay = null;
	private static IModelCustom bottleBeer = null;
	private static IModelCustom bottleNuclear = null;
	private static IModelCustom bottleBlind = null;
	private static IModelCustom bottleWuliangye = null;
	private static IModelCustom bottleFenjiu = null;
	private static IModelCustom bottleSake = null;
	private static IModelCustom bottleTequila = null;
	private static IModelCustom bottleAbsinthe = null;
	private static IModelCustom bottleChampagne = null;
	private static IModelCustom bottleBigSmoke = null;
	private static IModelCustom bottleYuzusoft = null;
	private static IModelCustom bottleReagent = null;
	private static IModelCustom bottleBeerMug = null;
	private static IModelCustom bottleRapidDecay = null;

	public static IModelCustom bottleWineModel() {
		if(bottleWine == null) {
			bottleWine = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/bottles/wine_classic.obj"));
		}
		return bottleWine;
	}

	public static IModelCustom bottleWhiskyModel() {
		if(bottleWhisky == null) {
			bottleWhisky = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/bottles/whisky_square.obj"));
		}
		return bottleWhisky;
	}

	public static IModelCustom bottleBaijiuModel() {
		if(bottleBaijiu == null) {
			bottleBaijiu = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/bottles/baijiu_porcelain.obj"));
		}
		return bottleBaijiu;
	}

	public static IModelCustom bottleClayModel() {
		if(bottleClay == null) {
			bottleClay = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/bottles/clay_jar.obj"));
		}
		return bottleClay;
	}

	public static IModelCustom bottleBeerModel() {
		if(bottleBeer == null) {
			bottleBeer = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/bottles/beer_crown.obj"));
		}
		return bottleBeer;
	}

	public static IModelCustom bottleNuclearModel() {
		if(bottleNuclear == null) {
			bottleNuclear = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/bottles/nuclear_containment.obj"));
		}
		return bottleNuclear;
	}

	public static IModelCustom bottleBlindModel() {
		if(bottleBlind == null) {
			bottleBlind = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/bottles/blind_wrap.obj"));
		}
		return bottleBlind;
	}

	public static IModelCustom bottleWuliangyeModel() {
		if(bottleWuliangye == null) {
			bottleWuliangye = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/bottles/wuliangye_lotus.obj"));
		}
		return bottleWuliangye;
	}

	public static IModelCustom bottleFenjiuModel() {
		if(bottleFenjiu == null) {
			bottleFenjiu = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/bottles/fenjiu_vase.obj"));
		}
		return bottleFenjiu;
	}

	public static IModelCustom bottleSakeModel() {
		if(bottleSake == null) {
			bottleSake = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/bottles/sake_tokkuri.obj"));
		}
		return bottleSake;
	}

	public static IModelCustom bottleTequilaModel() {
		if(bottleTequila == null) {
			bottleTequila = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/bottles/tequila_agave.obj"));
		}
		return bottleTequila;
	}

	public static IModelCustom bottleAbsintheModel() {
		if(bottleAbsinthe == null) {
			bottleAbsinthe = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/bottles/absinthe_apothecary.obj"));
		}
		return bottleAbsinthe;
	}

	public static IModelCustom bottleChampagneModel() {
		if(bottleChampagne == null) {
			bottleChampagne = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/bottles/champagne_flute.obj"));
		}
		return bottleChampagne;
	}

	public static IModelCustom bottleBigSmokeModel() {
		if(bottleBigSmoke == null) {
			bottleBigSmoke = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/bottles/big_smoke_mega.obj"));
		}
		return bottleBigSmoke;
	}

	public static IModelCustom bottleYuzusoftModel() {
		if(bottleYuzusoft == null) {
			bottleYuzusoft = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/bottles/yuzusoft_rect.obj"));
		}
		return bottleYuzusoft;
	}

	public static IModelCustom bottleReagentModel() {
		if(bottleReagent == null) {
			bottleReagent = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/bottles/reagent_bottle.obj"));
		}
		return bottleReagent;
	}

	public static IModelCustom bottleBeerMugModel() {
		if(bottleBeerMug == null) {
			bottleBeerMug = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/bottles/zhapi_purple.obj"));
		}
		return bottleBeerMug;
	}

	public static IModelCustom bottleRapidDecayModel() {
		if(bottleRapidDecay == null) {
			bottleRapidDecay = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/bottles/rapid_decay_capsule.obj"));
		}
		return bottleRapidDecay;
	}

	/** 「欧罗巴失联」正压空气洗涤机（2×3×2，参考航天版大气排放器机箱 + 旋转风叶） */
	public static final ResourceLocation air_scrubber_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/air_scrubber.png");
	private static IModelCustom airScrubber = null;

	public static IModelCustom airScrubberModel() {
		if(airScrubber == null) {
			airScrubber = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/air_scrubber.obj"));
		}
		return airScrubber;
	}

	/** 「选择性大气采集机」（2×1×2，独立登记模型与耐酸青钢换色贴图） */
	public static final ResourceLocation selective_intake_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/selective_intake.png");
	private static IModelCustom selectiveIntake = null;

	public static IModelCustom selectiveIntakeModel() {
		if(selectiveIntake == null) {
			selectiveIntake = FastObjModel.load(new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/selective_intake.obj"));
		}
		return selectiveIntake;
	}

	/** 英雄剑系列 5 套递进 3D 核能骑士圣剑 VBO 模型（1~2 残剑 / 3~7 重铸 / 8~12 核炼展翼 / 13~15 星能 / 16 终极英雄钢剑） */
	private static final IModelCustom[] HERO_SWORD_MODELS = new IModelCustom[5];
	private static final ResourceLocation[] HERO_SWORD_3D_TEX = new ResourceLocation[16];
	private static final Map<String, ResourceLocation> HERO_BLANK_3D_TEX = new HashMap<String, ResourceLocation>();

	public static IModelCustom heroSwordModel(int tier) {
		int idx = Math.max(0, Math.min(4, tier - 1));
		if(HERO_SWORD_MODELS[idx] == null) {
			HERO_SWORD_MODELS[idx] = FastObjModel.load(new ResourceLocation(
					MakeNTMGreatAgain.MODID, "models/weapons/hero_sword_t" + (idx + 1) + ".obj"));
		}
		return HERO_SWORD_MODELS[idx];
	}

	public static ResourceLocation heroSwordStageTexture(int stage) {
		int idx = Math.max(0, Math.min(15, stage - 1));
		if(HERO_SWORD_3D_TEX[idx] == null) {
			String num = (idx + 1 < 10) ? ("0" + (idx + 1)) : Integer.toString(idx + 1);
			HERO_SWORD_3D_TEX[idx] = new ResourceLocation(
					MakeNTMGreatAgain.MODID, "textures/models/weapons/hero_sword_3d_" + num + ".png");
		}
		return HERO_SWORD_3D_TEX[idx];
	}

	public static ResourceLocation heroBlankTexture(String key) {
		ResourceLocation loc = HERO_BLANK_3D_TEX.get(key);
		if(loc == null) {
			loc = new ResourceLocation(
					MakeNTMGreatAgain.MODID, "textures/models/weapons/" + key + ".png");
			HERO_BLANK_3D_TEX.put(key, loc);
		}
		return loc;
	}

	/** 地下开采钻（完整复刻 HBM 原版磕头机模型与贴图） */
	public static final ResourceLocation underground_drill_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/underground_drill.png");
	private static IModelCustom undergroundDrill = null;

	public static IModelCustom undergroundDrillModel() {
		if(undergroundDrill == null) {
			undergroundDrill = FastObjModel.load(new ResourceLocation(
					MakeNTMGreatAgain.MODID, "models/machines/underground_drill.obj"));
		}
		return undergroundDrill;
	}

	/** 工业酸洗洗矿机（7×3×4 重工业酸洗选矿多方块） */
	public static final ResourceLocation acid_ore_washer_tex =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/models/machines/acid_ore_washer.png");
	private static IModelCustom acidOreWasher = null;

	public static IModelCustom acidOreWasherModel() {
		if(acidOreWasher == null) {
			acidOreWasher = FastObjModel.load(new ResourceLocation(
					MakeNTMGreatAgain.MODID, "models/machines/acid_ore_washer.obj"));
		}
		return acidOreWasher;
	}

	/** 后台线程异步预解析重型机器 OBJ 的 CPU 网格数据，消除首次打开机器创造栏时的卡顿。 */
	public static void preparseHeavyModelsCpu() {
		FastObjModel.preparseAsync(
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/bat9000_reborn.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/pump.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/heatex_5x3.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/electrolyzer_2x3.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/archeater_body.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/archeater_top.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/archeater_coil.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/large_centrifuge.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/riser_rig.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/riser_pipe.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/hybrid_catalytic_fraction_tower.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/nuclear_explosion_generator.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/core_lava_extractor.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/fluid_cooler.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/drain.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/large_catalytic_chemical_factory.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/industrial_gas_turbine.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/hot_gas_boiler.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/hot_gas_ducts/hot_gas_duct_straight.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/large_thermal_power_station.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/stellarator.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/electric_blast_furnace.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/plasma_heater.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/supercritical_mhd_generator.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/industrial_cultivation_station.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/xen_transceiver.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/atomic_probe.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/delivery_relay.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/tachyon_transition_system.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/industrial_fermenter.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/industrial_brewer.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/air_scrubber.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/selective_intake.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/underground_drill.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/machines/acid_ore_washer.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/weapons/hero_sword_t1.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/weapons/hero_sword_t2.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/weapons/hero_sword_t3.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/weapons/hero_sword_t4.obj"),
				new ResourceLocation(MakeNTMGreatAgain.MODID, "models/weapons/hero_sword_t5.obj")
		);
	}
}
