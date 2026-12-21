package com.makentmgreatagain.tileentity;

import com.hbm.blocks.BlockDummyable;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.inventory.fluid.trait.FT_Combustible;
import com.hbm.items.machine.ItemMachineUpgrade;
import com.hbm.lib.Library;
import com.hbm.tileentity.TileEntityMachineBase;
import com.hbm.tileentity.TilePort;
import com.hbm.tileentity.TilePort.PortDef;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.api.IExhaustGasSink;
import com.makentmgreatagain.api.IExhaustGasSource;
import com.makentmgreatagain.blocks.BlockIndustrialGasTurbine;
import com.makentmgreatagain.init.ModFluids;

import api.hbm.energymk2.IBatteryItem;
import api.hbm.energymk2.IEnergyConnectorMK2;
import api.hbm.energymk2.IEnergyProviderMK2;
import api.hbm.energymk2.IEnergyReceiverMK2;
import api.hbm.energymk2.PowerNetMK2;
import api.hbm.fluidmk2.IFluidStandardTransceiverMK2;
import com.hbm.tileentity.machine.storage.TileEntityBatteryBase;
import com.hbm.tileentity.machine.storage.TileEntityBatteryREDD;
import com.hbm.tileentity.machine.storage.TileEntityMachineBattery;
import com.hbm.uninos.NodeNet;
import java.math.BigInteger;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 工业燃气轮机核心格（GUI 对应 {@code gui/industial_gas_turbine.png}）。
 *
 * <h3>罐与槽</h3>
 * <ul>
 *   <li>罐0 润滑/甲醇（64000）：只收润滑油或甲醇，识别码槽0限定这两种；</li>
 *   <li>罐1 燃料（64000）：识别码槽1可切任意流体，但只有可燃(FT_Combustible)流体才能启动；
 *       桶入槽2 / 桶出槽3；</li>
 *   <li>槽4 电池（充电）；槽5/6 升级（仅效率/加力燃烧）。</li>
 * </ul>
 *
 * <h3>发电公式（每 tick）</h3>
 * <pre>
 * 供油 mB/t = 50 × 加力倍率 × 实际阀位（0 至 1），并受可用燃料量约束。
 * 每 mB 燃值 = FT_Combustible.getCombustionEnergy() / 1000（整除）。
 * 发电 HE/t = 供油量 × 每 mB 燃值 × 等级系数 × 润滑倍率 × (1+效率升级) × 启动出力系数。
 * 润滑油倍率 1.0，甲醇 1.10；加力倍率 1.00 / 1.33 / 1.50 / 1.75。
 * 全机排气按实际燃烧结算。AUTO 读取独立双向接口蓄电单元的剩余比例。
 * </pre>
 */
import com.makentmgreatagain.util.AddonRedstoneHelper;
import api.hbm.redstoneoverradio.IRORInteractive;
import api.hbm.redstoneoverradio.IRORValueProvider;
public class TileEntityIndustrialGasTurbine extends TileEntityMachineBase
		implements IFluidStandardTransceiverMK2, api.hbm.fluidmk2.IFluidConnectorMK2, IEnergyReceiverMK2, IEnergyConnectorMK2,
		com.hbm.tileentity.IUpgradeInfoProvider, IExhaustGasSource, IRORValueProvider, IRORInteractive {

	/** 内部启动蓄电上限：500M HE（仅输入，专供预热消耗） */
	public static final long MAX_POWER = 500_000_000L;
	/** 预热耗电：4M HE/s = 200,000 HE/tick（25 秒总计消耗 100M HE） */
	public static final long PREHEAT_POWER_PER_TICK = 200_000L;
	private static final long RECEIVER_MAX_SPEED = 5_000_000L;
	public static final int CAPACITY = 64_000;
	/** 节流阀范围 0~100（基础满油门 25.0 mB/t，每 1% = 0.25 mB/t；AUTO 最低挡位 2% = 0.50 mB/t） */
	public static final int MAX_THROTTLE = 100;
	public static final int AUTO_MIN_THROTTLE = 2;
	public static final double BASE_MAX_FUEL_FLOW_MB = 25.0D;
	public static final double FUEL_POWER_MULT = 2.0D;
	/** 预热总量刻度：25 秒 (500 tick × 3) / 泄压 15 秒 (300 tick × 5) */
	public static final int MAX_PREHEAT = 1500;
	private static final int PREHEAT_STEP = 3;
	private static final int BLOWDOWN_STEP = 5;
	/** 冷启动所需完整预热蓄电门槛：100M HE */
	public static final long COLD_START_ENERGY_HE = (MAX_PREHEAT / PREHEAT_STEP) * PREHEAT_POWER_PER_TICK;
	/** 机体起动温度（°C）。20° 待机，250° 并网，350° 完成冷启动。 */
	public static final double MIN_TEMP = 20.0D;
	public static final double EFFECT_START_TEMP = 250.0D;
	public static final double PREHEAT_DONE_TEMP = 350.0D;
	/** 旧 GUI 表盘的参考刻度，保留外部调用兼容性。 */
	@Deprecated public static final double MAX_TEMP = 800.0D;
	/** 基础轴系额定转速（r/min） */
	public static final double MAX_RPM = 3000.0D;
	/** 旧 GUI 表盘的参考刻度。气源、显示数值、网络包与存档均不按该值截断。 */
	@Deprecated public static final double MAX_EXHAUST_FLOW = 9999.0D;
	/** 右上双曲线函数图与右下三联示波器的采样窗口长度与采样间隔 */
	public static final int GRAPH_HISTORY_LEN = 43;
	public static final int SCOPE_HISTORY_LEN = 26;
	private static final int GRAPH_SAMPLE_INTERVAL_TICKS = 8;
	private static final int SCOPE_SAMPLE_INTERVAL_TICKS = 4;
	/** 出风口最大推力作用距离（格）与高温灼烧距离（格） */
	public static final double MAX_EXHAUST_RANGE = 15.0D;
	public static final double EXHAUST_BURN_RANGE = 7.0D;
	private static final double EXHAUST_NOZZLE_OFFSET = 9.5D;
	/** 侧上方进气滤网局部坐标与吸力/效果作用范围（2 格内） */
	private static final double INTAKE_LOCAL_X = -2.31D;
	private static final double INTAKE_CENTER_Y = 4.12D;
	private static final double INTAKE_LOCAL_Z = -3.50D;
	public static final double INTAKE_RANGE = 2.0D;

	public static final int SLOT_ID_LUBE = 0;
	public static final int SLOT_ID_FUEL = 1;
	public static final int SLOT_BUCKET_IN = 2;
	public static final int SLOT_BUCKET_OUT = 3;
	public static final int SLOT_BATTERY = 4;
	public static final int SLOT_UPGRADE_1 = 5;
	public static final int SLOT_UPGRADE_2 = 6;
	public static final int SLOT_COUNT = 7;

	public long power;
	public boolean running;
	/** AUTO 仅按双向接口电池的剩余比例调节燃料流量。 */
	public boolean autoThrottle;
	/** 节流阀开度 0~100（对应 0~50 mB/t） */
	public int throttle;
	/** 预热进度 0~MAX_PREHEAT（0~25 秒，满 1500） */
	public int preheat;
	/** 是否正处于不可中断的泄压阶段（泄压归零前禁止重新启动） */
	public boolean depressurizing;
	/** 机体温度（°C），参与启动发电判定。热烟气出口温度见 getExhaustSupplyTempC。 */
	public double temperature = MIN_TEMP;
	/** 当前轴系转速（0.0 ~ 3000.0 r/min，启动先慢后快，稳定 2990~3000 微浮，泄压线性回零） */
	public double shaftRpm;
	/** 当前实际生效的燃料阀开度（0.0 ~ 100.0，带加减速惯性，避免点击/拖动瞬间跳变） */
	public double effectiveThrottle;
	private double throttleVel;
	/** 整个排气面的可供热烟气质量流量（kg/s）。 */
	public double exhaustFlow;
	/** 同步到客户端的当前气流强度（0~1：250°C 以上产生，泄压从峰值平滑降至 0） */
	public float exhaustIntensity;
	private float blowdownPeakIntensity;
	private int blowdownPeakPreheat;
	private double blowdownPeakTemp = MIN_TEMP;
	private double blowdownPeakRpm;
	private double blowdownPeakConsumption;
	private double blowdownPeakLube;
	private long blowdownPeakProduction;
	private double blowdownPeakThrottle;

	public FluidTank[] tanks = new FluidTank[] {
		new FluidTank(Fluids.LUBRICANT, CAPACITY),
		new FluidTank(Fluids.GAS, CAPACITY)
	};

	/** 上 tick 实际消耗/发电/目标流量功率/电网功率，供 GUI 仪表、曲线与示波器使用 */
	public double lastConsumption;
	public double lastLubeConsumption;
	public long lastProduction;
	public long lastTargetPower;
	public long lastDelivered;
	public long lastPreheatDraw;
	public long lastGridPower;

	/** 客户端本地滚动采样历史（零网络带宽膨胀） */
	public final long[] genHistory = new long[GRAPH_HISTORY_LEN];
	public final long[] targetHistory = new long[GRAPH_HISTORY_LEN];
	public final long[] gridHistory = new long[GRAPH_HISTORY_LEN];
	public final long[] netPowerHistory = new long[SCOPE_HISTORY_LEN];
	public final float[] fuelHistory = new float[SCOPE_HISTORY_LEN];
	public final float[] lubeHistory = new float[SCOPE_HISTORY_LEN];
	private int clientGraphSampleTick;
	private int clientScopeSampleTick;

	/** 独立发电外送代理：仅负责将发出的电力送入电网，绝不从内部 500M 启动蓄电槽放水 */
	private final GeneratorOutputProvider outputProvider = new GeneratorOutputProvider();
	private long outputBuffer;
	private long outputBufferOffered;
	/** 上一 tick 本机作为接收者从电网吸收的启动/预热充电量，用于从电网输出功率中完整剔除 */
	private long selfGridReceived;
	/** 逐 tick 跟踪相连电网（含跨多端口缓冲电池下游）中蓄电池电量变化，零每 tick 装箱分配 */
	private static final int MAX_GRID_SCAN_NETS = 16;
	private static final int MAX_GRID_SCAN_HOPS = 3;
	private static final long MAX_TRACKED_HE_T = 1_000_000_000L;
	private static final long GRID_SOC_SCALE = 1_000_000L;

	private static final class BatteryTrackState {
		long prevPower;
		int lastTick;
	}

	private final java.util.Map<Object, BatteryTrackState> prevBatteryStates = new java.util.IdentityHashMap<Object, BatteryTrackState>();
	private final java.util.Map<TileEntityBatteryREDD, BigInteger> prevReddPowers = new java.util.IdentityHashMap<TileEntityBatteryREDD, BigInteger>();
	private final java.util.List<PowerNetMK2> scanDirectNets = new java.util.ArrayList<PowerNetMK2>(4);
	private final java.util.List<PowerNetMK2> scanQueueNets = new java.util.ArrayList<PowerNetMK2>(MAX_GRID_SCAN_NETS);
	private final int[] scanQueueDepths = new int[MAX_GRID_SCAN_NETS];
	private final java.util.Set<PowerNetMK2> scanVisitedNets = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<PowerNetMK2, Boolean>());
	private final java.util.Set<Object> scanSeenReceivers = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Object, Boolean>());
	private final java.util.Set<Object> scanSeenBatteries = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Object, Boolean>());
	private int gridScanTick;

	/** 纯逻辑平滑的电网可充电电池最低余量百分比（0.0 ~ 100.0），不参与真实充放电抢夺。 */
	private double gridSocPercent;
	private boolean gridSocConnected;
	/** 上一 tick 探测到的外部非电池用电器未满足瞬时需求（HE/t）。 */
	private long lastUnmetDemand;
	/** 默认不停机待机模式（false）；Shift+点击 AUTO 切入满电停机模式（true）。 */
	private boolean autoStopWhenFull = false;
	public int fullChargeTicks;
	private int governorTicks;

	/** 满启动稳态下的自然微幅随机游走状态（非周期、轻柔克制） */
	private double jitterRpm;
	private double jitterRpmTarget;
	private double jitterFuel;
	private double jitterFuelTarget;
	private double jitterGen;
	private double jitterGenTarget;
	private double jitterTemp;
	private double jitterTempTarget;
	private int jitterCooldown;

	protected PortDef[] cachedPowerPorts;
	private TilePort[] fluidInputPorts;
	private FluidType[] configuredFluidTypes;

	private double fuelAcc;
	/** 润滑消耗累加器：单tick不足1mB的部分攒到下一tick（与fuelAcc同法，不存档，误差<1mB） */
	private double lubeAcc;

	public TileEntityIndustrialGasTurbine() {
		super(SLOT_COUNT);
	}

	@Override
	public String getName() {
		return "container.industrial_gas_turbine";
	}

	/* ========================== 端口（多方块，沿用原布局） ========================== */

	/** 流体输入和电力输出共用全部 12 个接口位置，但流体接收节点仍按接口独立注册。 */
	public PortDef[] getPorts() {
		return getPowerPorts();
	}

	private void updateFluidInputPorts() {
		boolean rebuild = fluidInputPorts == null || configuredFluidTypes == null;
		if(!rebuild) {
			for(int i = 0; i < tanks.length; i++) {
				if(!sameFluid(configuredFluidTypes[i], tanks[i].getTankType())) {
					rebuild = true;
					break;
				}
			}
		}
		if(rebuild) {
			if(fluidInputPorts != null) {
				for(TilePort port : fluidInputPorts) port.disableIfPresent(worldObj);
			}
			PortDef[] ports = getPorts();
			java.util.List<FluidType> types = new java.util.ArrayList<FluidType>();
			for(FluidTank tank : tanks) {
				FluidType type = tank.getTankType();
				if(type == null || sameFluid(type, Fluids.NONE)) continue;
				boolean found = false;
				for(FluidType existing : types) if(sameFluid(existing, type)) found = true;
				if(!found) types.add(type);
			}
			fluidInputPorts = new TilePort[types.size() * ports.length];
			for(int typeIndex = 0; typeIndex < types.size(); typeIndex++) {
				for(int portIndex = 0; portIndex < ports.length; portIndex++) {
					PortDef portDef = ports[portIndex];
					TilePort port = new TilePort().setupOwner(this)
							.setupPositions(portDef.portPositions)
							.setupConnections(portDef.portConnections);
					port.setupType(types.get(typeIndex).getNetworkProvider());
					fluidInputPorts[typeIndex * ports.length + portIndex] = port;
				}
			}
			configuredFluidTypes = new FluidType[tanks.length];
			for(int i = 0; i < tanks.length; i++) configuredFluidTypes[i] = tanks[i].getTankType();
		}

		for(TilePort port : fluidInputPorts) port.update(worldObj);
		for(TilePort port : fluidInputPorts) {
			if(!port.needsRebuild) port.checkSubscribe(worldObj);
		}
	}

	private void disableFluidInputPorts() {
		if(fluidInputPorts != null) {
			for(TilePort port : fluidInputPorts) port.disableIfPresent(worldObj);
			fluidInputPorts = null;
		}
	}

	private void detachPowerRoles() {
		if(this.powerPorts == null) return;
		for(TilePort port : this.powerPorts) {
			if(port == null) continue;
			NodeNet net = port.getNetwork();
			if(net instanceof PowerNetMK2) {
				PowerNetMK2 pnet = (PowerNetMK2) net;
				pnet.removeReceiver(this);
				pnet.removeProvider(outputProvider);
			}
		}
	}

	@Override
	public void onChunkUnload() {
		detachPowerRoles();
		disableFluidInputPorts();
		stopAudio();
		super.onChunkUnload();
	}

	@Override
	public void invalidate() {
		detachPowerRoles();
		disableFluidInputPorts();
		stopAudio();
		super.invalidate();
	}

	/** 电力输出走全部 12 个接口（8 侧 + 4 前后），任意接口接电缆都能输电 */
	public PortDef[] getPowerPorts() {
		if(cachedPowerPorts == null) {
			ForgeDirection dir = ForgeDirection.getOrientation(this.getBlockMetadata() - BlockDummyable.offset);
			BlockIndustrialGasTurbine block = (BlockIndustrialGasTurbine) this.getBlockType();
			int[][] side = block.getPortsAtCore(dir);
			int[][] extra = block.getPowerPortsAtCore(dir);
			cachedPowerPorts = new PortDef[side.length + extra.length];
			int n = 0;
			for(int[] p : side)
				cachedPowerPorts[n++] = PortDef.make(xCoord + p[0], yCoord + p[1], zCoord + p[2], ForgeDirection.getOrientation(p[3]));
			for(int[] p : extra)
				cachedPowerPorts[n++] = PortDef.make(xCoord + p[0], yCoord + p[1], zCoord + p[2], ForgeDirection.getOrientation(p[3]));
		}
		return cachedPowerPorts;
	}

	/* ========================== 升级 / 润滑 ========================== */

	private int upgradeTier(ItemMachineUpgrade.UpgradeType type) {
		int tier = 0;
		for(int s : new int[] {SLOT_UPGRADE_1, SLOT_UPGRADE_2}) {
			ItemStack st = slots[s];
			if(st != null && st.getItem() instanceof ItemMachineUpgrade) {
				ItemMachineUpgrade up = (ItemMachineUpgrade) st.getItem();
				if(up.type == type) tier = Math.max(tier, up.tier);
			}
		}
		return tier;
	}

	public double afterburnMult() {
		switch(upgradeTier(ItemMachineUpgrade.UpgradeType.AFTERBURN)) {
		case 1: return 1.33D;
		case 2: return 1.5D;
		case 3: return 1.75D;
		default: return 1D;
		}
	}

	public double efficiencyBonus() {
		switch(upgradeTier(ItemMachineUpgrade.UpgradeType.EFFECT)) {
		case 1: return 0.05D;
		case 2: return 0.10D;
		case 3: return 0.15D;
		default: return 0D;
		}
	}

	public boolean hasValidLube() {
		return tanks[0].getFill() > 0 && isLubeFluid(tanks[0].getTankType());
	}

	/** 润滑/甲醇燃烧效率倍率：润滑油 1.0（不变），甲醇 1.10（+10% 发电量），缺少则无法运行。 */
	public double lubeEfficiency() {
		if(tanks[0].getFill() <= 0) return 0.0D;
		if(sameFluid(tanks[0].getTankType(), ModFluids.METHANOL.type)) return 1.10D;
		if(sameFluid(tanks[0].getTankType(), Fluids.LUBRICANT)) return 1.0D;
		return 0.0D;
	}

	public boolean isFuelFlammable() {
		return tanks[1].getTankType() != null && tanks[1].getTankType().hasTrait(FT_Combustible.class);
	}

	public long combustionEnergyPerBucket() {
		FluidType t = tanks[1].getTankType();
		if(t != null && t.hasTrait(FT_Combustible.class))
			return t.getTrait(FT_Combustible.class).getCombustionEnergy();
		return 0L;
	}

	public long energyPerMb() {
		return combustionEnergyPerBucket() / 1000L;
	}

	private static final double REFERENCE_HE_PER_MB = 30_250.0D;

	/** 满油门泵量（mB/t，已下调至原 50%：基础 25 mB/t，满加力 III 为 43.75 mB/t）。 */
	private static double ratedFuelFlowMb(double afterburn) {
		return BASE_MAX_FUEL_FLOW_MB * afterburn;
	}

	/** 按 HBM 燃料等级(FT_Combustible.FuelGrade)的发电效率：低55/中85/高100/航空90/气体85 */
	public static double gradeEfficiency(FT_Combustible.FuelGrade grade) {
		switch(grade) {
		case LOW: return 0.55D;
		case MEDIUM: return 0.85D;
		case HIGH: return 1.0D;
		case AERO: return 0.90D;
		case GAS: return 0.85D;
		default: return 1.0D;
		}
	}

	public double fuelGradeEff() {
		FluidType t = tanks[1].getTankType();
		if(t != null && t.hasTrait(FT_Combustible.class))
			return gradeEfficiency(t.getTrait(FT_Combustible.class).getGrade());
		return 1.0D;
	}

	public void trySetRunning(boolean on) {
		if(on) {
			if(depressurizing) return;
			if(!running && preheat == 0 && power < COLD_START_ENERGY_HE) return;
			this.running = true;
			this.exhaustBlockedTrip = false;
			this.exhaustBlockedTicks = 0;
			if(this.autoThrottle && this.throttle <= 0) {
				this.throttle = 20;
			}
		} else {
			this.running = false;
			if(preheat > 0) this.depressurizing = true;
		}
		markDirty();
	}

	public void setThrottle(int t) {
		this.throttle = Math.max(0, Math.min(MAX_THROTTLE, t));
		markDirty();
	}

	public void setAutoThrottle(boolean auto) {
		this.autoThrottle = auto;
		this.fullChargeTicks = 0;
		this.governorTicks = 0;
		if(auto && running && !depressurizing && throttle <= 0) {
			this.throttle = 20;
		}
		markDirty();
	}

	/** 返回预热百分比（0.0 ~ 1.0）。 */
	public double getPreheatRatio() {
		return Math.max(0D, Math.min(1D, (double) preheat / (double) MAX_PREHEAT));
	}

	/** 启动加速曲线（先缓慢起步，中后段加速拉升）：p ∈ [0,1] -> p^1.65 */
	private static double startupEaseIn(double p) {
		double clamped = Math.max(0.0D, Math.min(1.0D, p));
		return Math.pow(clamped, 1.65D);
	}

	/** 泄压对数衰减曲线（先慢后快，15 秒归零）：ratio = ln(1 + k*r) / ln(1 + k) */
	private static final double BLOWDOWN_LOG_K = 12.0D;

	private static double blowdownLogCurve(double linearRatio) {
		double r = Math.max(0.0D, Math.min(1.0D, linearRatio));
		return Math.log1p(BLOWDOWN_LOG_K * r) / Math.log1p(BLOWDOWN_LOG_K);
	}

	/** 阀门开度梯形加减速跟踪：先缓慢起步，再加速线性逼近，满程 0→100% 约 16 秒（半程约 10.5 秒） */
	private void stepEffectiveThrottle(double target) {
		double err = target - effectiveThrottle;
		if(Math.abs(err) < 0.03D && Math.abs(throttleVel) < 0.03D) {
			effectiveThrottle = target;
			throttleVel = 0.0D;
			return;
		}
		final double accel = 0.0045D;
		final double maxRate = 0.45D;
		double brakeRate = Math.sqrt(2.0D * accel * Math.abs(err));
		double desiredVel = Math.signum(err) * Math.min(maxRate, brakeRate);
		double dv = desiredVel - throttleVel;
		if(dv > accel) dv = accel;
		else if(dv < -accel) dv = -accel;
		throttleVel += dv;
		effectiveThrottle = Math.max(0.0D, Math.min(MAX_THROTTLE, effectiveThrottle + throttleVel));
	}

	/** 计算当前设定流量与当前燃料/润滑/升级配置下应该达到的目标发电功率（HE/t，供右上角红线显示）。 */
	public long computeTargetThrottlePower() {
		if(depressurizing || throttle <= 0 || !isFuelFlammable() || !hasValidLube() || tanks[1].getFill() <= 0) return 0L;
		double ratedFlow = ratedFuelFlowMb(afterburnMult());
		double targetConsume = ratedFlow * throttle / MAX_THROTTLE;
		return (long) (targetConsume * FUEL_POWER_MULT * energyPerMb() * fuelGradeEff() * lubeEfficiency() * (1D + efficiencyBonus()));
	}

	/** 满启动稳定后的自然微幅随机漂移（非周期正弦，幅度轻柔不刻意） */
	private void stepMicroJitter() {
		if(jitterCooldown <= 0) {
			jitterCooldown = 10 + worldObj.rand.nextInt(16);
			jitterRpmTarget = (worldObj.rand.nextDouble() * 2.0D - 1.0D) * 3.5D;   // 约 2993~3000 轻柔微动
			jitterFuelTarget = (worldObj.rand.nextDouble() * 2.0D - 1.0D) * 0.0035D; // ±0.35%
			jitterGenTarget = (worldObj.rand.nextDouble() * 2.0D - 1.0D) * 0.0020D;  // ±0.20%
			jitterTempTarget = (worldObj.rand.nextDouble() * 2.0D - 1.0D) * 0.6D;    // ±0.6°C
		} else {
			jitterCooldown--;
		}
		jitterRpm += (jitterRpmTarget - jitterRpm) * 0.06D;
		jitterFuel += (jitterFuelTarget - jitterFuel) * 0.06D;
		jitterGen += (jitterGenTarget - jitterGen) * 0.06D;
		jitterTemp += (jitterTempTarget - jitterTemp) * 0.05D;
	}

	private static boolean isGridBattery(Object o) {
		return o instanceof TileEntityMachineBattery || o instanceof TileEntityBatteryBase;
	}

	/** 判断蓄电池是否处于「仅输入(mode_input)」模式：此类电池不回馈电网，对发电母线而言是纯下游负载。 */
	private static boolean isInputOnlyBattery(Object o) {
		if(o instanceof TileEntityMachineBattery) {
			return ((TileEntityMachineBattery) o).getRelevantMode(true) == TileEntityMachineBattery.mode_input;
		}
		if(o instanceof TileEntityBatteryBase) {
			return ((TileEntityBatteryBase) o).getRelevantMode(true) == TileEntityBatteryBase.mode_input;
		}
		if(o instanceof IEnergyReceiverMK2) {
			return !(o instanceof IEnergyProviderMK2) || ((IEnergyProviderMK2) o).getProviderSpeed() <= 0L;
		}
		return false;
	}

	/** 返回当前配置（含加力升级）下的满载目标轴系转速（r/min）。 */
	public double getMaxRpm() {
		return Math.min(9999.0D, MAX_RPM * afterburnMult());
	}

	/** 返回当前轴系转速（r/min）。 */
	public double getShaftRpm() {
		return shaftRpm;
	}

	/** 实际热烟气温度（°C），供数显与曲线直接读取。 */
	public double getExhaustTempC() { return supplyTempC; }

	/** 整机可供质量流量（kg/s），所有出口格共享。 */
	public double getExhaustMassFlowKgS() { return exhaustFlow; }

	/** 工程试车扭矩（kN·m），以航空汽油 66.96592 MHE/s 对应 255.6 MW 作标尺。 */
	public double getShaftTorqueKnM() {
		if(shaftRpm <= 0.0D) return 0.0D;
		double shaftMw = 255.6D * (lastProduction * 20.0D / 1_000_000.0D) / 66.96592D;
		return shaftMw * 1000.0D / (shaftRpm * 2.0D * Math.PI / 60.0D);
	}

	/** 返回当前满油门（100% 节流）在当前燃料/润滑/升级下的理论最大发电功率（HE/t）。 */
	public long getRatedMaxProduction() {
		if(!isFuelFlammable() || !hasValidLube()) return 0L;
		double maxConsume = ratedFuelFlowMb(afterburnMult());
		return (long) (maxConsume * FUEL_POWER_MULT * energyPerMb() * fuelGradeEff() * lubeEfficiency() * (1D + efficiencyBonus()));
	}

	/** 返回当前净输出电力（HE/t）：实际送入电网电力减去预热启动耗电。 */
	public long getNetPowerOutput() {
		return lastDelivered - lastPreheatDraw;
	}

	/** 实际发电与气流效率系数：温度 < 250°C 时为 0，250°C -> 350°C 线性爬升至 1.0。 */
	public double getPowerEfficiency() {
		if(temperature < EFFECT_START_TEMP) return 0D;
		if(preheat >= MAX_PREHEAT && temperature >= PREHEAT_DONE_TEMP) return 1D;
		double tRatio = (temperature - EFFECT_START_TEMP) / (PREHEAT_DONE_TEMP - EFFECT_START_TEMP);
		return Math.max(0D, Math.min(1D, tRatio));
	}

	public boolean hasPreheatPower() {
		return preheat >= MAX_PREHEAT || power >= PREHEAT_POWER_PER_TICK;
	}

	private boolean isActiveRunning() {
		boolean throttleActive = throttle > 0 || (autoThrottle && preheat >= MAX_PREHEAT);
		return !depressurizing && running && isFuelFlammable() && hasValidLube()
				&& throttleActive && tanks[1].getFill() > 0 && hasPreheatPower();
	}

	/* ========================== 升级信息（仅本机器 GUI 内悬停升级时显示） ==========================
	 * 原版 ItemMachineUpgrade.addInformation 会检查当前打开容器的槽0库存是否
	 * IUpgradeInfoProvider，是才调 provideInfo——所以这段说明只在本机器 GUI 里出现，
	 * 背包/NEI 的普通物品提示不带它。 */

	@Override
	public boolean canProvideInfo(ItemMachineUpgrade.UpgradeType type, int level, boolean extendedInfo) {
		return type == ItemMachineUpgrade.UpgradeType.EFFECT || type == ItemMachineUpgrade.UpgradeType.AFTERBURN;
	}

	@Override
	public void provideInfo(ItemMachineUpgrade.UpgradeType type, int level, java.util.List<String> info, boolean extendedInfo) {
		info.add(com.hbm.tileentity.IUpgradeInfoProvider.getStandardLabel(com.makentmgreatagain.init.ModBlocks.industrial_gas_turbine));

		int tier = Math.max(1, Math.min(3, level));
		int powerPct;
		if(type == ItemMachineUpgrade.UpgradeType.AFTERBURN) {
			powerPct = tier == 1 ? 33 : tier == 2 ? 50 : 75;
		} else {
			powerPct = tier == 1 ? 5 : tier == 2 ? 10 : 15;
		}
		info.add(net.minecraft.util.EnumChatFormatting.GREEN + com.hbm.util.i18n.I18nUtil.resolveKey("mnga.turbine.upgrade.power", "+" + powerPct + "%"));
		// 效率升级不增耗，不显示消耗行；加力才显示燃料消耗增幅
		if(type == ItemMachineUpgrade.UpgradeType.AFTERBURN) {
			info.add(net.minecraft.util.EnumChatFormatting.RED + com.hbm.util.i18n.I18nUtil.resolveKey("mnga.turbine.upgrade.cons", "+" + powerPct + "%"));
		}
	}

	@Override
	public java.util.HashMap<ItemMachineUpgrade.UpgradeType, Integer> getValidUpgrades() {
		java.util.HashMap<ItemMachineUpgrade.UpgradeType, Integer> map = new java.util.HashMap<ItemMachineUpgrade.UpgradeType, Integer>();
		map.put(ItemMachineUpgrade.UpgradeType.EFFECT, 3);
		map.put(ItemMachineUpgrade.UpgradeType.AFTERBURN, 3);
		return map;
	}

	/* ========================== 主循环 ========================== */

	/** 客户端三通道交叉淡入淡出声道，实现启动→运行→泄压无缝衔接且不回绕 */
	private static final long STARTUP_DURATION_MS = 25_000L;
	private static final long SHUTDOWN_DURATION_MS = 15_000L;
	private static final long CROSSFADE_MS = 1_500L;
	private static final int CROSSFADE_PREHEAT = 30 * PREHEAT_STEP;

	private com.hbm.sound.AudioWrapper audioStartup;
	private com.hbm.sound.AudioWrapper audioLoop;
	private com.hbm.sound.AudioWrapper audioShutdown;
	private float startupVol;
	private float loopVol;
	private float shutdownVol;
	private long startupStartMs;
	private long shutdownStartMs;
	private boolean startupPlayedThisCycle;
	private boolean shutdownPlayedThisCycle;

	/** 前端进气转子客户端旋转角度（按预热百分比线性调速） */
	public float rotorAngle;
	public float lastRotorAngle;

	private void pushClientHistorySamples() {
		clientGraphSampleTick++;
		if(clientGraphSampleTick >= GRAPH_SAMPLE_INTERVAL_TICKS) {
			clientGraphSampleTick = 0;

			System.arraycopy(genHistory, 1, genHistory, 0, GRAPH_HISTORY_LEN - 1);
			genHistory[GRAPH_HISTORY_LEN - 1] = lastProduction;

			System.arraycopy(targetHistory, 1, targetHistory, 0, GRAPH_HISTORY_LEN - 1);
			targetHistory[GRAPH_HISTORY_LEN - 1] = lastTargetPower;

			System.arraycopy(gridHistory, 1, gridHistory, 0, GRAPH_HISTORY_LEN - 1);
			gridHistory[GRAPH_HISTORY_LEN - 1] = lastGridPower;
		}

		clientScopeSampleTick++;
		if(clientScopeSampleTick >= SCOPE_SAMPLE_INTERVAL_TICKS) {
			clientScopeSampleTick = 0;

			System.arraycopy(netPowerHistory, 1, netPowerHistory, 0, SCOPE_HISTORY_LEN - 1);
			netPowerHistory[SCOPE_HISTORY_LEN - 1] = Math.max(0L, getNetPowerOutput());

			System.arraycopy(fuelHistory, 1, fuelHistory, 0, SCOPE_HISTORY_LEN - 1);
			fuelHistory[SCOPE_HISTORY_LEN - 1] = (float) lastConsumption;

			System.arraycopy(lubeHistory, 1, lubeHistory, 0, SCOPE_HISTORY_LEN - 1);
			lubeHistory[SCOPE_HISTORY_LEN - 1] = (float) lastLubeConsumption;
		}
	}

	private boolean hasExternalPowerSource(PowerNetMK2 net) {
		for(IEnergyProviderMK2 p : net.providerEntries) {
			if(p == null || p == outputProvider || NodeNet.isBadLink(p)) continue;
			if(Math.min(p.getPower(), p.getProviderSpeed()) > 0L) return true;
		}
		return false;
	}

	private long updatePowerPortsAndMeasureGrid(long prevSelfReceived) {
		this.setupPowerPorts(this.getPowerPorts());
		for(TilePort port : this.powerPorts) port.update(worldObj);

		scanDirectNets.clear();
		scanQueueNets.clear();
		scanVisitedNets.clear();
		scanSeenReceivers.clear();
		scanSeenBatteries.clear();

		for(TilePort port : this.powerPorts) {
			NodeNet net = port.getNetwork();
			if(net instanceof PowerNetMK2 && net.isValid()) {
				PowerNetMK2 pnet = (PowerNetMK2) net;
				if(scanVisitedNets.add(pnet)) {
					scanDirectNets.add(pnet);
					if(scanQueueNets.size() < MAX_GRID_SCAN_NETS) {
						scanQueueDepths[scanQueueNets.size()] = 0;
						scanQueueNets.add(pnet);
					}
				}
			}
		}

		boolean allowReceiveFromGrid = power < MAX_POWER && (!running || preheat < MAX_PREHEAT);
		for(int i = 0; i < scanDirectNets.size(); i++) {
			PowerNetMK2 net = scanDirectNets.get(i);
			net.addProvider(outputProvider);
			boolean canChargeHere = allowReceiveFromGrid && (lastProduction <= 0L || hasExternalPowerSource(net));
			if(canChargeHere) {
				net.addReceiver(this);
			} else {
				net.removeReceiver(this);
			}
		}

		// 纯内存有界 BFS：仅穿透处于缓冲(Buffer)模式的多端口蓄电池（零方块/区块查询，最多 3 跳、16 张子网）
		long netTransfer = 0L;
		long nonBatteryExtDemand = 0L;
		boolean anyActivePowerSource = false;
		boolean foundChargingBattery = false;
		double minSoc = 100.0D;

		for(int head = 0; head < scanQueueNets.size(); head++) {
			PowerNetMK2 net = scanQueueNets.get(head);
			int depth = scanQueueDepths[head];
			netTransfer = Math.min(MAX_TRACKED_HE_T, netTransfer + Math.max(0L, net.energyTracker));

			for(IEnergyReceiverMK2 rec : net.receiverEntries) {
				if(rec == null || rec == this || NodeNet.isBadLink(rec)) continue;
				if(isGridBattery(rec)) {
					scanSeenBatteries.add(rec);
					long recSpd = rec.getReceiverSpeed();
					if(recSpd > 0L) {
						// 仅统计实际可接收充电的有限容量蓄电池（自动忽略只放电的启动电池与无限容量 REDD）
						if(!(rec instanceof TileEntityBatteryREDD)) {
							long max = rec.getMaxPower();
							if(max > 0L) {
								long cur = Math.max(0L, Math.min(max, rec.getPower()));
								double soc = 100.0D * (double) cur / (double) max;
								if(!foundChargingBattery || soc < minSoc) {
									minSoc = soc;
								}
								foundChargingBattery = true;
							}
						}
						// 穿透多端口缓冲电池（含 HBM 蓄电池与附属电池矩阵）的其余端口，发现其下游直连用电器与仅输入电池子网
						if(depth < MAX_GRID_SCAN_HOPS) {
							TilePort[] subPorts = null;
							if(rec instanceof TileEntityMachineBattery && ((TileEntityMachineBattery) rec).getProviderSpeed() > 0L) {
								subPorts = ((TileEntityMachineBattery) rec).powerPorts;
							} else if(rec instanceof TileEntityBatteryArray && ((TileEntityBatteryArray) rec).getProviderSpeed() > 0L) {
								subPorts = ((TileEntityBatteryArray) rec).getIsolatedPowerPorts();
							}
							if(subPorts != null) {
								for(int p = 0; p < subPorts.length; p++) {
									TilePort bp = subPorts[p];
									if(bp == null) continue;
									NodeNet next = bp.getNetwork();
									if(next instanceof PowerNetMK2 && next.isValid()) {
										PowerNetMK2 nextNet = (PowerNetMK2) next;
										if(scanQueueNets.size() < MAX_GRID_SCAN_NETS && scanVisitedNets.add(nextNet)) {
											scanQueueDepths[scanQueueNets.size()] = depth + 1;
											scanQueueNets.add(nextNet);
										}
									}
								}
							}
						}
					}
					continue;
				}

				if(!scanSeenReceivers.add(rec)) continue;
				long max = rec.getMaxPower();
				if(max <= 0L) continue;
				long cur = Math.max(0L, Math.min(max, rec.getPower()));
				long gap = max - cur;
				if(gap <= 0L) continue;
				long spd = rec.getReceiverSpeed();
				if(spd <= 0L) continue;
				long need = Math.min(gap, spd);
				nonBatteryExtDemand = Math.min(MAX_TRACKED_HE_T, nonBatteryExtDemand + need);
			}

			for(IEnergyProviderMK2 prov : net.providerEntries) {
				if(prov == null || prov == outputProvider || NodeNet.isBadLink(prov)) continue;
				if(!anyActivePowerSource && Math.min(Math.max(0L, prov.getPower()), Math.max(0L, prov.getProviderSpeed())) > 0L) {
					anyActivePowerSource = true;
				}
				if(isGridBattery(prov)) {
					scanSeenBatteries.add(prov);
				}
			}
		}

		// 按可充电池最低余量（木桶原则）做纯逻辑一阶平滑，彻底避免大容量满电电池稀释与物理放电卡死
		if(foundChargingBattery) {
			if(!gridSocConnected) {
				gridSocPercent = minSoc;
				gridSocConnected = true;
			} else {
				gridSocPercent += (minSoc - gridSocPercent) * 0.25D;
				if(minSoc >= 99.99D && gridSocPercent > 99.95D) gridSocPercent = 100.0D;
				else if(minSoc <= 0.01D && gridSocPercent < 0.05D) gridSocPercent = 0.0D;
				gridSocPercent = Math.max(0.0D, Math.min(100.0D, gridSocPercent));
			}
		} else {
			gridSocConnected = false;
		}

		// 逐 tick 统计所有可见蓄电池的净充/净放电量，严格区分「缓冲/输出储能」与「仅输入(mode_input)下游负载」
		int tick = ++gridScanTick;
		long bufferNetCharge = 0L;
		long bufferNetDischarge = 0L;
		long inputOnlyBatteryCharge = 0L;
		for(Object bat : scanSeenBatteries) {
			boolean inputOnly = isInputOnlyBattery(bat);
			if(bat instanceof TileEntityBatteryREDD) {
				TileEntityBatteryREDD redd = (TileEntityBatteryREDD) bat;
				BigInteger cur = redd.power != null ? redd.power : BigInteger.ZERO;
				BigInteger prev = prevReddPowers.put(redd, cur);
				if(prev != null) {
					BigInteger diff = cur.subtract(prev);
					int cmp = diff.signum();
					if(cmp > 0) {
						long delta = diff.min(BigInteger.valueOf(MAX_TRACKED_HE_T)).longValue();
						if(inputOnly) {
							inputOnlyBatteryCharge = Math.min(MAX_TRACKED_HE_T, inputOnlyBatteryCharge + delta);
						} else {
							bufferNetCharge = Math.min(MAX_TRACKED_HE_T, bufferNetCharge + delta);
						}
					} else if(cmp < 0 && !inputOnly) {
						bufferNetDischarge = Math.min(MAX_TRACKED_HE_T, bufferNetDischarge + diff.negate().min(BigInteger.valueOf(MAX_TRACKED_HE_T)).longValue());
					}
				}
			} else if(bat instanceof api.hbm.energymk2.IEnergyHandlerMK2) {
				long cur = ((api.hbm.energymk2.IEnergyHandlerMK2) bat).getPower();
				BatteryTrackState state = prevBatteryStates.get(bat);
				if(state == null) {
					state = new BatteryTrackState();
					state.prevPower = cur;
					state.lastTick = tick;
					prevBatteryStates.put(bat, state);
				} else {
					long diff = cur - state.prevPower;
					state.prevPower = cur;
					state.lastTick = tick;
					if(diff > 0L) {
						if(inputOnly) {
							inputOnlyBatteryCharge = Math.min(MAX_TRACKED_HE_T, inputOnlyBatteryCharge + diff);
						} else {
							bufferNetCharge = Math.min(MAX_TRACKED_HE_T, bufferNetCharge + diff);
						}
					} else if(diff < 0L && !inputOnly) {
						bufferNetDischarge = Math.min(MAX_TRACKED_HE_T, bufferNetDischarge + (-diff));
					}
				}
			}
		}

		// 定期清理已断开的电池追踪记录，避免每 tick 扫描集合与内存驻留
		if((tick & 31) == 0) {
			if(!prevBatteryStates.isEmpty()) {
				java.util.Iterator<java.util.Map.Entry<Object, BatteryTrackState>> it = prevBatteryStates.entrySet().iterator();
				while(it.hasNext()) {
					if(it.next().getValue().lastTick != tick) it.remove();
				}
			}
			if(!prevReddPowers.isEmpty()) {
				prevReddPowers.keySet().retainAll(scanSeenBatteries);
			}
		}

		// 测算真实电网输出功率：
		// PowerNetMK2.energyTracker 已天然抵消双向缓冲电池(P∩R)的内部充放，仅计入流向普通用电器与仅输入电池(R\P)的外送功率，
		// 因此只需剔除本机启动自耗 selfDraw，不再错误扣除缓冲电池与仅输入电池的充电量！
		long selfDraw = Math.max(0L, prevSelfReceived);
		long delivered = Math.max(0L, lastDelivered);
		long gridOutputFromNets = Math.max(0L, netTransfer - selfDraw);
		long conservedLoad = Math.max(0L, delivered + bufferNetDischarge - bufferNetCharge - selfDraw);
		long externalBufferDischarge = Math.max(0L, bufferNetDischarge - selfDraw);
		long actualLoad = Math.max(
				Math.max(gridOutputFromNets, inputOnlyBatteryCharge),
				Math.max(conservedLoad, externalBufferDischarge));

		boolean gridEnergized = delivered > 0L || (running && !depressurizing) || anyActivePowerSource;
		long effectiveUnmet = gridEnergized ? nonBatteryExtDemand : 0L;
		this.lastUnmetDemand = effectiveUnmet;

		return Math.min(MAX_TRACKED_HE_T, Math.max(actualLoad, effectiveUnmet));
	}

	/** 电网可充电电池最低剩余百分比。缺少可充电有限容量储能时返回 -1，GUI 可显示“—”。 */
	public double getGridChargePercent() {
		return gridSocConnected ? gridSocPercent : -1.0D;
	}

	public boolean getAutoStopWhenFull() { return autoStopWhenFull; }

	public void setAutoStopWhenFull(boolean enabled) {
		autoStopWhenFull = enabled;
		fullChargeTicks = 0;
		markDirty();
	}

	private void updateAutoThrottle() {
		if(!autoThrottle || !running || depressurizing || !isFuelFlammable()
				|| !hasValidLube() || tanks[1].getFill() <= 0) {
			fullChargeTicks = 0;
			governorTicks = 0;
			return;
		}
		if(preheat < MAX_PREHEAT || temperature < PREHEAT_DONE_TEMP) {
			throttle = Math.max(throttle, 20);
			fullChargeTicks = 0;
			return;
		}

		governorTicks = (governorTicks + 1) % 6;
		if(throttle < AUTO_MIN_THROTTLE) throttle = AUTO_MIN_THROTTLE;

		long currentCap = Math.max(lastTargetPower, lastProduction);
		boolean outputSaturated = lastProduction > 0L
				&& lastDelivered >= (long) (lastProduction * 0.98D)
				&& Math.abs(effectiveThrottle - throttle) < 1.0D;
		boolean loadDeficit = lastGridPower > (long) (currentCap * 1.05D) + 1000L
				|| (outputSaturated && lastUnmetDemand > 1000L);
		boolean loadSurplus = lastUnmetDemand <= 1000L
				&& currentCap > (long) (lastGridPower * 1.05D) + 1000L;

		double soc = getGridChargePercent();
		if(soc < 0.0D) {
			// 未接有限容量可充电池时，按外部负载与未满足需求平滑跟随，不触发满电停机
			fullChargeTicks = 0;
			if(loadDeficit && governorTicks % 3 == 0) {
				throttle = Math.min(MAX_THROTTLE, throttle + 1);
			} else if(loadSurplus && governorTicks % 2 == 0) {
				throttle = Math.max(AUTO_MIN_THROTTLE, throttle - 1);
			}
			return;
		}

		// 任意可充电池低于 45%，或电池未满 (<85%) 且检测到外部用电缺口时主动升载；
		// 全部可充电池高于 65% 且出力富余时平滑回落至匹配负载或最低待机。
		boolean needRampUp = soc < 45.0D || (soc < 85.0D && loadDeficit);
		boolean needRampDown = !needRampUp
				&& ((soc > 65.0D && loadSurplus)
						|| (soc >= 98.0D && lastUnmetDemand <= 1000L && currentCap > lastGridPower + 1000L));

		if(needRampUp && governorTicks % 3 == 0) {
			throttle = Math.min(MAX_THROTTLE, throttle + 1);
		} else if(needRampDown && governorTicks % 2 == 0) {
			throttle = Math.max(AUTO_MIN_THROTTLE, throttle - 1);
		}

		if(autoStopWhenFull && soc >= 99.95D && throttle <= AUTO_MIN_THROTTLE && lastUnmetDemand <= 1000L) {
			if(++fullChargeTicks >= 300) {
				fullChargeTicks = 0;
				trySetRunning(false);
			}
		} else {
			fullChargeTicks = 0;
		}
	}

	@Override
	public void updateEntity() {

		if(worldObj.isRemote) {
			lastRotorAngle = rotorAngle;
			if(shaftRpm > 0.5D) {
				float speed = (float) ((shaftRpm / MAX_RPM) * 42.0D);
				rotorAngle += speed;
				if(rotorAngle >= 360F) {
					rotorAngle -= 360F;
					lastRotorAngle -= 360F;
				}
			}
			pushClientHistorySamples();
			updateAudio();
			updateClientExhaust();
			return;
		}

		// 结算上一 tick 实际送入电网的电量，并重置瞬时输出缓冲（绝不回充至内部 500M 启动槽）
		lastDelivered = Math.max(0L, outputBufferOffered - outputBuffer);
		outputBuffer = 0L;
		outputBufferOffered = 0L;

		// 取出上一 tick 本机自身从电网吸收的启动/预热充电量，用于从电网输出功率中完整剔除
		long prevSelfReceived = this.selfGridReceived;
		this.selfGridReceived = 0L;

		lastGridPower = updatePowerPortsAndMeasureGrid(prevSelfReceived);

		// 识别码：罐0 只认润滑油/甲醇；罐1 任意。
		// 不用 FluidTank.setType：它用引用比较判断「是否换了流体」且换型就清空罐子，
		// 宿主双实例下同一个甲醇每 tick 都会被判成「换了」而反复清空，永远灌不满。
		if(slots[SLOT_ID_LUBE] != null && slots[SLOT_ID_LUBE].getItem() instanceof com.hbm.items.machine.IItemFluidIdentifier) {
			FluidType f = ((com.hbm.items.machine.IItemFluidIdentifier) slots[SLOT_ID_LUBE].getItem())
					.getType(worldObj, xCoord, yCoord, zCoord, slots[SLOT_ID_LUBE]);
			if(isLubeFluid(f)) ensureTankType(tanks[0], f);
		}
		if(slots[SLOT_ID_FUEL] != null && slots[SLOT_ID_FUEL].getItem() instanceof com.hbm.items.machine.IItemFluidIdentifier) {
			FluidType f = ((com.hbm.items.machine.IItemFluidIdentifier) slots[SLOT_ID_FUEL].getItem())
					.getType(worldObj, xCoord, yCoord, zCoord, slots[SLOT_ID_FUEL]);
			ensureTankType(tanks[1], f);
		}

		this.updateFluidInputPorts();

		// 燃料桶入 / 满桶出
		tanks[1].loadTank(SLOT_BUCKET_IN, SLOT_BUCKET_OUT, slots);
		if(slots[SLOT_BUCKET_IN] == null || slots[SLOT_BUCKET_IN].getItem() != com.hbm.items.ModItems.fluid_barrel_infinite) {
			tanks[1].unloadTank(SLOT_BUCKET_IN, SLOT_BUCKET_OUT, slots);
		}

		// 电池槽仅向机器内部 500M 启动蓄电槽充电（只进不出）
		power = Library.chargeTEFromItems(slots, SLOT_BATTERY, power, MAX_POWER);

		// 电网功率供仪表读取。调速器只接收接口电池的剩余比例。
		updateAutoThrottle();

		lastConsumption = 0D;
		lastLubeConsumption = 0D;
		lastProduction = 0L;
		lastTargetPower = computeTargetThrottlePower();
		lastPreheatDraw = 0L;
		double burnedFuelMb = 0.0D;
		double ab = afterburnMult();
		double effectiveHePerMb = energyPerMb() * fuelGradeEff();
		double ratedFuelMb = ratedFuelFlowMb(ab);

		// 断燃料/预热断电/关开关/红石置高：若已有预热则进入不可中断的 15 秒泄压阶段，全部数值线性平滑衰减至 0
		if(isActiveRunning()
				&& !AddonRedstoneHelper.isPowered(worldObj, xCoord, yCoord, zCoord, getPorts())
				&& com.makentmgreatagain.hook.EuropaMachineEnvHook.consumeCombustionOxygen(this, true)) {

			boolean stabilized = preheat >= MAX_PREHEAT;
			double ratedRpm = getMaxRpm();
			if(!stabilized) {
				power = Math.max(0L, power - PREHEAT_POWER_PER_TICK);
				lastPreheatDraw = PREHEAT_POWER_PER_TICK;
				preheat = Math.min(MAX_PREHEAT, preheat + PREHEAT_STEP);
				double startCurve = startupEaseIn(getPreheatRatio());
				double preheatTargetTemp = MIN_TEMP + (PREHEAT_DONE_TEMP - MIN_TEMP) * startCurve;
				if(temperature < preheatTargetTemp) {
					temperature = preheatTargetTemp;
				}
				double targetRpm = ratedRpm * startCurve;
				shaftRpm += (targetRpm - shaftRpm) * 0.25D;
				if(preheat >= MAX_PREHEAT) {
					temperature = Math.max(temperature, PREHEAT_DONE_TEMP);
				}
			}

			// 满预热稳定运行后，使用非周期轻柔随机漂移（无加力约 2993~3000，加力按倍率提升上限）
			double fuelJitter = 1.0D;
			double genJitter = 1.0D;
			double tempJitter = 0.0D;
			if(stabilized) {
				stepMicroJitter();
				fuelJitter = 1.0D + jitterFuel;
				genJitter = 1.0D + jitterGen;
				tempJitter = jitterTemp;

				double targetStableRpm = Math.max(ratedRpm - 10.0D, Math.min(ratedRpm, ratedRpm - 3.5D + jitterRpm));
				shaftRpm += (targetStableRpm - shaftRpm) * 0.15D;
			}

			// 预热期间燃料开度随启动曲线先慢后快爬升，运行中随滑块梯形加减速平滑过渡（不瞬间跳变）
			double preheatFuelScale = stabilized ? 1.0D : (0.08D + 0.92D * startupEaseIn(getPreheatRatio()));
			double targetValve = throttle * preheatFuelScale;
			stepEffectiveThrottle(targetValve);

			double target = ratedFuelMb * (effectiveThrottle / MAX_THROTTLE) * fuelJitter;
			double consume = Math.min(target, tanks[1].getFill());
			burnedFuelMb = consume;

			fuelAcc += consume;
			int whole = (int) Math.floor(fuelAcc);
			fuelAcc -= whole;
			tanks[1].setFill(tanks[1].getFill() - whole);

			// 润滑按轴系工况结算。额定时每 100 mB 燃料消耗 1 mB 润滑液，零燃烧时为零。
			if(tanks[0].getFill() > 0 && consume > 0D) {
				double flowRatio = Math.max(0.0D, Math.min(1.0D, effectiveThrottle / (double) MAX_THROTTLE));
				double lubeRate;
				if(flowRatio >= 0.5D) {
					lubeRate = consume / 100.0D;
				} else {
					double fullBaseLube = (ratedFuelMb * fuelJitter) / 100.0D;
					double halfBaseLube = fullBaseLube * 0.5D;
					double maxLowLube = fullBaseLube * 2.5D;
					double lowFraction = (0.5D - flowRatio) / 0.5D;
					lubeRate = halfBaseLube + (maxLowLube - halfBaseLube) * lowFraction;
				}
				lastLubeConsumption = lubeRate;
				lubeAcc += lubeRate;
				int lube = (int) Math.floor(lubeAcc);
				if(lube > 0) {
					lubeAcc -= lube;
					tanks[0].setFill(Math.max(0, tanks[0].getFill() - lube));
				}
			}

			// 燃料本 tick 的有效输入（HE/t，耗油减半 ×2 保持总发电量不变）
			double fuelPower = consume * FUEL_POWER_MULT * energyPerMb() * fuelGradeEff();

			// 满预热后机体温度随燃料提供的功率平滑变化（0 流量待机时稳态保持 350°C 热待机）。
			if(preheat >= MAX_PREHEAT) {
				double powerNorm = fuelPower > 0D ? Math.pow(fuelPower / 3_500_000.0D, 0.28D) : 0D;
				double targetTemp = PREHEAT_DONE_TEMP + 440.0D * powerNorm + (fuelPower > 0D ? tempJitter : 0D);
				temperature += (targetTemp - temperature) * 0.025D;
				temperature = Math.max(PREHEAT_DONE_TEMP, temperature);
			}

			// 发电量：温度达到 250°C 后起效，250°C -> 350°C 线性爬升至满效率
			double curve = getPowerEfficiency();
			long prod = (long) (fuelPower * lubeEfficiency() * (1D + efficiencyBonus()) * curve * genJitter);
			outputBuffer = prod;
			outputBufferOffered = prod;

			lastConsumption = consume;
			lastProduction = prod;

			double targetIntensity = consume > 0D ? (curve * getExhaustPowerRatio()) : 0D;
			exhaustIntensity += (float) ((targetIntensity - exhaustIntensity) * 0.15D);
			if(consume <= 0D && exhaustIntensity < 0.004F) exhaustIntensity = 0F;

			// 记录当前运行态快照，供进入泄压时作为线性回落起点
			blowdownPeakIntensity = exhaustIntensity;
			blowdownPeakPreheat = preheat;
			blowdownPeakTemp = temperature;
			blowdownPeakRpm = shaftRpm;
			blowdownPeakConsumption = lastConsumption;
			blowdownPeakLube = lastLubeConsumption;
			blowdownPeakProduction = lastProduction;
			blowdownPeakThrottle = effectiveThrottle;
		} else if(preheat > 0) {
			depressurizing = true;
			running = false;
			throttleVel = 0.0D;
			preheat = Math.max(0, preheat - BLOWDOWN_STEP);
			if(preheat <= 0) {
				preheat = 0;
				depressurizing = false;
				temperature = MIN_TEMP;
				shaftRpm = 0D;
				effectiveThrottle = 0D;
				exhaustIntensity = 0F;
				blowdownPeakIntensity = 0F;
				blowdownPeakPreheat = 0;
				blowdownPeakTemp = MIN_TEMP;
				blowdownPeakRpm = 0D;
				blowdownPeakConsumption = 0D;
				blowdownPeakLube = 0D;
				blowdownPeakProduction = 0L;
				blowdownPeakThrottle = 0D;
			} else if(blowdownPeakPreheat > 0) {
				double linRatio = (double) preheat / (double) blowdownPeakPreheat;
				double ratio = blowdownLogCurve(linRatio);
				temperature = MIN_TEMP + (blowdownPeakTemp - MIN_TEMP) * ratio;
				shaftRpm = blowdownPeakRpm * ratio;
				effectiveThrottle = blowdownPeakThrottle * ratio;
				exhaustIntensity = blowdownPeakIntensity * (float) ratio;

				// 泄压阶段燃料、润滑油与转子惰走发电均按对数曲线（先慢后快）平滑回落至 0
				double decayFuel = blowdownPeakConsumption * ratio;
				if(decayFuel > 0D) {
					if(tanks[1].getFill() > 0) {
						double actualFuel = Math.min(decayFuel, tanks[1].getFill());
						burnedFuelMb = actualFuel;
						fuelAcc += actualFuel;
						int whole = (int) Math.floor(fuelAcc);
						fuelAcc -= whole;
						tanks[1].setFill(Math.max(0, tanks[1].getFill() - whole));
					}
					lastConsumption = burnedFuelMb;
				}

				double decayLube = blowdownPeakLube * ratio;
				if(decayLube > 0D) {
					if(tanks[0].getFill() > 0) {
						lubeAcc += decayLube;
						int lube = (int) Math.floor(lubeAcc);
						if(lube > 0) {
							lubeAcc -= lube;
							tanks[0].setFill(Math.max(0, tanks[0].getFill() - lube));
						}
					}
					lastLubeConsumption = decayLube;
				}

				long decayProd = (long) Math.round(blowdownPeakProduction * ratio);
				if(decayProd > 0L) {
					lastProduction = decayProd;
					outputBuffer = decayProd;
					outputBufferOffered = decayProd;
				}
			} else {
				temperature = MIN_TEMP;
				shaftRpm = 0D;
				effectiveThrottle = 0D;
				exhaustIntensity = 0F;
			}
		} else {
			depressurizing = false;
			throttleVel = 0.0D;
			if(temperature > MIN_TEMP) {
				temperature = Math.max(MIN_TEMP, temperature - 1.5D);
			} else {
				temperature = MIN_TEMP;
			}
			shaftRpm = 0D;
			effectiveThrottle = 0D;
			exhaustIntensity = 0F;
			blowdownPeakIntensity = 0F;
			blowdownPeakPreheat = 0;
			blowdownPeakTemp = MIN_TEMP;
			blowdownPeakRpm = 0D;
			blowdownPeakConsumption = 0D;
			blowdownPeakLube = 0D;
			blowdownPeakProduction = 0L;
			blowdownPeakThrottle = 0D;
		}

		double warmFrac = depressurizing ? blowdownLogCurve(getPreheatRatio()) : startupEaseIn(getPreheatRatio());
		updateExhaustSupply(burnedFuelMb, ratedFuelMb, effectiveHePerMb, warmFrac);

		// 出风口堵死检测与内部气体积压自动停机保护
		updateExhaustBlockageAndBuildup();

		// 出风口热气流推力/高温灼烧，以及进气口 2 格吸力
		updateExhaustFlow();
		updateIntakeFlow();

		// 周期同步到客户端（识别码/罐型/电量/开关/挡位/仪表读数），markDirty 只存档不发包
		byte cmp = getComparatorValue();
		if(cmp != this.lastComparator) {
			this.lastComparator = cmp;
			AddonRedstoneHelper.notifyPorts(worldObj, xCoord, yCoord, zCoord, getBlockType(), getPorts());
		}
		this.networkPackNT(64);
		if(worldObj.getTotalWorldTime() % 20 == 0) markDirty();
	}

	/** 返回当前机器出风口正对的世界方向（即模型 +Z 排气扩压口朝向）。 */
	public ForgeDirection getExhaustDirection() {
		ForgeDirection dir = ForgeDirection.getOrientation(this.getBlockMetadata() - BlockDummyable.offset);
		if(dir == ForgeDirection.NORTH || dir == ForgeDirection.SOUTH
				|| dir == ForgeDirection.WEST || dir == ForgeDirection.EAST) {
			return dir;
		}
		return ForgeDirection.UNKNOWN;
	}

	/** 出风口热气余热比率（0.0 ~ 1.0），供热气流与后续余热回收设备读取。 */
	public double getExhaustHeatRatio() {
		return Math.max(0D, Math.min(1D, (temperature - MIN_TEMP) / (MAX_TEMP - MIN_TEMP)));
	}

	private double getExhaustPowerRatio() {
		double potentialPower = lastConsumption * FUEL_POWER_MULT * energyPerMb() * fuelGradeEff() * lubeEfficiency() * (1D + efficiencyBonus());
		double throttleFactor = Math.max(0.20D, effectiveThrottle / (double) MAX_THROTTLE);
		double powerFactor = Math.min(1.0D, potentialPower / 10_000.0D);
		return Math.max(0.30D, Math.min(1.0D, throttleFactor * 0.65D + powerFactor * 0.35D));
	}

	/** 出风口热气流综合强度（0.0 ~ 1.0）：预热超过 50% 后起效，泄压期从峰值平滑降到 0。 */
	public double getExhaustStrength() {
		return Math.max(0D, Math.min(1D, exhaustIntensity));
	}

	/** 检查 (bx, by, bz) 处是否对接了 5×5 排气接收设备（如余热锅炉或 5×5 排气管道）；绝不强制加载未加载区块。 */
	private boolean isExhaustBlockedBySink(int bx, int by, int bz, ForgeDirection dir) {
		if(worldObj == null || by < 0 || by > 255 || !worldObj.blockExists(bx, by, bz)) return false;
		net.minecraft.tileentity.TileEntity te = worldObj.getTileEntity(bx, by, bz);
		if(te instanceof IExhaustGasSink && ((IExhaustGasSink) te).isExhaustGasInletAt(bx, by, bz, dir)) {
			return true;
		}
		net.minecraft.block.Block blk = worldObj.getBlock(bx, by, bz);
		if(blk instanceof BlockDummyable) {
			int[] core = ((BlockDummyable) blk).findCore(worldObj, bx, by, bz);
			if(core != null && worldObj.blockExists(core[0], core[1], core[2])) {
				net.minecraft.tileentity.TileEntity coreTe = worldObj.getTileEntity(core[0], core[1], core[2]);
				if(coreTe instanceof IExhaustGasSink && ((IExhaustGasSink) coreTe).isExhaustGasInletAt(bx, by, bz, dir)) {
					return true;
				}
			}
		}
		return false;
	}

	private double computeClearExhaustRange(ForgeDirection dir, double maxCandidate) {
		if(worldObj == null || dir == ForgeDirection.UNKNOWN) return 0.0D;
		int limit = (int) Math.ceil(maxCandidate);
		for(int i = 1; i <= limit; i++) {
			int bx = xCoord + dir.offsetX * (9 + i);
			int bz = zCoord + dir.offsetZ * (9 + i);
			if(!worldObj.blockExists(bx, yCoord + 2, bz)) {
				return i == 1 ? 0.0D : Math.max(0.5D, i - 0.5D);
			}
			if(isExhaustBlockedBySink(bx, yCoord + 2, bz, dir)) {
				return i == 1 ? 0.0D : Math.max(0.5D, i - 0.5D);
			}
			if(worldObj.getBlock(bx, yCoord + 2, bz).isOpaqueCube()) {
				return Math.max(0.5D, i - 0.5D);
			}
		}
		return maxCandidate;
	}

	/* ========================== 5×5 高温排气源接口 ========================== */

	@Override
	public boolean isExhaustGasOutletAt(int portX, int portY, int portZ, ForgeDirection outDir) {
		ForgeDirection dir = getExhaustDirection();
		if(dir == ForgeDirection.UNKNOWN || outDir != dir) return false;
		int cx = xCoord + dir.offsetX * 9;
		int cy = yCoord + 2;
		int cz = zCoord + dir.offsetZ * 9;
		int axial = (portX - cx) * dir.offsetX + (portZ - cz) * dir.offsetZ;
		if(axial != 0) return false;
		ForgeDirection side = dir.getRotation(ForgeDirection.UP);
		int lat = Math.abs((portX - cx) * side.offsetX + (portZ - cz) * side.offsetZ);
		return lat <= 2 && Math.abs(portY - cy) <= 2;
	}

	@Override
	public double getExhaustGasFlowAt(int portX, int portY, int portZ, ForgeDirection outDir) {
		return isExhaustGasOutletAt(portX, portY, portZ, outDir) ? exhaustFlow : 0.0D;
	}

	@Override
	public double getExhaustGasTemperatureAt(int portX, int portY, int portZ, ForgeDirection outDir) {
		return getExhaustSupplyTempC(portX, portY, portZ, outDir);
	}

	/** 旧标定常数，供已对接的外部代码兼容使用。 */
	public static final double REF_EXHAUST_RATED_POWER_HE_T = 3_500_500.0D;
	/** 高辛烷航空汽油、加力 III 的设计工况（最大供油下调 50% 至 43.75 mB/t，满档气源 610°C / 624 kg/s 保持不变）。 */
	private static final double REFERENCE_FUEL_POWER = (BASE_MAX_FUEL_FLOW_MB * 1.75D) * REFERENCE_HE_PER_MB;
	private static final double REFERENCE_HOT_FLOW_KG_S = 624.0D;
	private static final double REFERENCE_HOT_TEMP_C = 610.0D;
	private static final double LOW_INPUT_TEMP_C = 380.0D;
	private static final double HEAT_RECOVERY_TAIL_C = 110.0D;
	private double supplyTempC = MIN_TEMP;
	/** 气体积压达到截止背压后持续 3 秒（60 tick）自动保护停机 */
	public static final int EXHAUST_BLOCK_TRIP_TICKS = 60;
	/** 热气管网回写（或直排口受堵积压计算）的实时出口表压（kPa）与实际送出烟气质量流量（kg/s） */
	public double liveOutletBackpressureKPa;
	public double liveOutletMassFlowKgS;
	public int exhaustBlockedTicks;
	public boolean exhaustBlockedTrip;
	/** 直排口最近一次有效测得的开口比例（<0 表示尚未测得或正对接热气管网），防止口外区块卸载后将堵死出口误判为畅通 */
	private double lastValidDirectOpenFrac = com.makentmgreatagain.gas.HotGasNetworkSolver.OPEN_FRACTION_UNKNOWN;
	/** 排气口外相邻区块是否处于未加载的未知边界态 */
	public boolean exhaustBoundaryUnknown;
	private long lastNetworkReportTick = -1L;

	@Override
	public double getExhaustGasStrengthAt(int portX, int portY, int portZ, ForgeDirection outDir) {
		return isExhaustGasOutletAt(portX, portY, portZ, outDir) ? getExhaustStrength() : 0.0D;
	}

	/** 每 tick 按实际燃烧和暖机进度计算整个 5×5 排气面的一份气源。 */
	private void updateExhaustSupply(double burnedMb, double ratedFuelMb, double effectiveHePerMb, double warmFraction) {
		if(burnedMb <= 0.0D || ratedFuelMb <= 0.0D || effectiveHePerMb <= 0.0D || warmFraction <= 0.0D) {
			exhaustFlow = 0.0D;
			supplyTempC = MIN_TEMP;
			return;
		}
		// 超额喷注（包括稳态微扰）按真实投入扩展额定点。u 只描述部分负荷特性。
		double fullFeed = Math.max(ratedFuelMb, burnedMb);
		double inputRatio = fullFeed * effectiveHePerMb / REFERENCE_FUEL_POWER;
		double load = burnedMb / fullFeed;
		double fullTemp = LOW_INPUT_TEMP_C + (REFERENCE_HOT_TEMP_C - LOW_INPUT_TEMP_C) * Math.cbrt(inputRatio);
		double usableRise = fullTemp - HEAT_RECOVERY_TAIL_C;
		double refRise = REFERENCE_HOT_TEMP_C - HEAT_RECOVERY_TAIL_C;
		double fullFlow = REFERENCE_HOT_FLOW_KG_S * inputRatio * refRise / usableRise;
		double hotTemp = HEAT_RECOVERY_TAIL_C + usableRise * (0.54D + 0.46D * load);
		exhaustFlow = fullFlow * Math.pow(load, 1.25D) * warmFraction;
		supplyTempC = MIN_TEMP + (hotTemp - MIN_TEMP) * warmFraction;
	}

	@Override
	public double getExhaustSupplyMaxMassFlowKgS(int portX, int portY, int portZ, ForgeDirection outDir) {
		return getExhaustGasFlowAt(portX, portY, portZ, outDir);
	}

	@Override
	public double getExhaustSupplyTempC(int portX, int portY, int portZ, ForgeDirection outDir) {
		return isExhaustGasOutletAt(portX, portY, portZ, outDir) ? supplyTempC : MIN_TEMP;
	}

	@Override
	public void reportExhaustOutletState(double gaugePressurePa, double actualMassFlowKgS) {
		this.lastNetworkReportTick = worldObj != null ? worldObj.getTotalWorldTime() : -1L;
		this.liveOutletBackpressureKPa = Math.max(0.0D, gaugePressurePa / 1000.0D);
		this.liveOutletMassFlowKgS = Math.max(0.0D, actualMassFlowKgS);
	}

	/**
	 * 检测出风口是否被完全堵死（包括直排口前被实心方块封死，或所接热气管网/锅炉末端被封死导致背压顶到截止值）：
	 * 气体持续积压达到截止背压 3 秒后自动触发泄压停机，防止内部过压。
	 * <p>当排气口外区块未加载时记为未知边界（不强制加载邻块）：若有最近有效开口值则沿用之，
	 * 否则暂停本端结算并保留当前背压与计时，待区块重新加载后自动刷新遮挡。</p>
	 */
	private void updateExhaustBlockageAndBuildup() {
		double cutoffKPa = Math.max(1.0D, com.makentmgreatagain.config.GlobalConfig.hotGasTurbineCutoffBackpressureKPa);
		boolean linkedToNet = (worldObj != null && lastNetworkReportTick >= worldObj.getTotalWorldTime() - 2L);

		if(linkedToNet) {
			exhaustBoundaryUnknown = false;
			lastValidDirectOpenFrac = com.makentmgreatagain.gas.HotGasNetworkSolver.OPEN_FRACTION_UNKNOWN;
		} else {
			ForgeDirection dir = getExhaustDirection();
			double openFrac = com.makentmgreatagain.gas.HotGasNetworkSolver.OPEN_FRACTION_UNKNOWN;
			if(dir != ForgeDirection.UNKNOWN && worldObj != null) {
				int fx = xCoord + dir.offsetX * 10;
				int fy = yCoord + 2;
				int fz = zCoord + dir.offsetZ * 10;
				if(worldObj.blockExists(fx, fy, fz) && isExhaustBlockedBySink(fx, fy, fz, dir)) {
					exhaustBoundaryUnknown = false;
					openFrac = 1.0D;
				} else {
					double measured = com.makentmgreatagain.gas.HotGasNetworkSolver.measureFaceOpenFractionIfLoaded(worldObj, fx, fy, fz, dir);
					if(measured >= 0.0D) {
						exhaustBoundaryUnknown = false;
						lastValidDirectOpenFrac = measured;
						openFrac = measured;
					} else {
						exhaustBoundaryUnknown = true;
						if(lastValidDirectOpenFrac >= 0.0D) {
							openFrac = lastValidDirectOpenFrac;
						} else {
							// 口外区块未加载且无历史直排有效值（例如下游管道区块卸载）：暂停该端背压与跳机结算
							return;
						}
					}
				}
			} else {
				exhaustBoundaryUnknown = false;
				openFrac = 1.0D;
			}

			if((running && !depressurizing) || (preheat > 0 && !depressurizing)) {
				if(openFrac <= 0.01D) {
					// 出风口完全堵死：内部气体迅速积压升压至截止背压
					double rate = 0.09D + 0.14D * Math.max(0.15D, (double) exhaustIntensity);
					liveOutletBackpressureKPa = Math.min(cutoffKPa, liveOutletBackpressureKPa + rate);
					liveOutletMassFlowKgS = 0.0D;
				} else if(openFrac < 0.995D) {
					double targetPg = cutoffKPa * (1.0D - openFrac) * 0.55D * Math.max(0.25D, (double) exhaustIntensity);
					liveOutletBackpressureKPa += (targetPg - liveOutletBackpressureKPa) * 0.15D;
				} else {
					liveOutletBackpressureKPa = Math.max(0.0D, liveOutletBackpressureKPa - 0.30D);
				}
			} else {
				liveOutletBackpressureKPa = Math.max(0.0D, liveOutletBackpressureKPa - 0.15D);
			}
		}

		if(running && !depressurizing && liveOutletBackpressureKPa >= cutoffKPa * 0.95D) {
			exhaustBlockedTicks++;
			if(exhaustBlockedTicks >= EXHAUST_BLOCK_TRIP_TICKS) {
				running = false;
				if(preheat > 0) depressurizing = true;
				exhaustBlockedTrip = true;
				exhaustBlockedTicks = 0;
				markDirty();
			}
		} else {
			exhaustBlockedTicks = Math.max(0, exhaustBlockedTicks - 2);
		}
	}

	/** 计算距离出风口 dist 处的衰减系数 (1.0 -> 0.45)。 */
	public static double computeExhaustFalloff(double dist, double maxDist) {
		double t = Math.max(0.0D, Math.min(1.0D, Math.max(0.0D, dist) / Math.max(1.0D, maxDist)));
		return 1.0D - 0.55D * t;
	}

	/** 兼容旧调用的水平单 tick 推力参考值。 */
	public static double computeExhaustPush(double dist, double maxDist, double strength) {
		double falloff = 1.0D - 0.40D * Math.max(0D, dist) / Math.max(1.0D, maxDist);
		return (0.012D + 0.064D * strength) * falloff;
	}

	/**
	 * 统一排气气动推力模型（核心机制：排气量越大推动的力越大，而不是把人推得速度越快）：
	 * <ul>
	 *   <li>水平方向：推力加速度随排气质量流量单调增强（高排气下极难逆风顶进），
	 *       而顺风速度平滑收敛至受控终端风速（约 0.28~0.44 格/tick），不会无限加速甩飞；</li>
	 *   <li>竖直向上（如向上弯管/竖向排气口）：按 {@code upFlow / 420 * 0.08} 对抗重力 (0.08/t²)：
	 *       低流量仅缓降增跳，约 420 kg/s 平衡重力悬停，单机满载 (624 kg/s) 稳步向上托举，多机合流升力更强，
	 *       同时上升速度平滑封顶在 0.14~0.42 格/tick，并在有效托举时清零摔落距离。</li>
	 * </ul>
	 */
	public static void applyExhaustAirflowForce(Entity e, double ux, double uy, double uz, double effFlowKgS, double scale) {
		if(e == null || e.isDead || effFlowKgS <= 5.0D || scale <= 0.0D) return;

		double len = Math.sqrt(ux * ux + uy * uy + uz * uz);
		if(len <= 1.0E-5D) return;
		ux /= len;
		uy /= len;
		uz /= len;

		// 1. 水平分量：力随排气量持续增强，终端速度平滑封顶
		double hLen = Math.sqrt(ux * ux + uz * uz);
		if(hLen > 1.0E-4D) {
			double hux = ux / hLen;
			double huz = uz / hLen;
			double horizFlow = effFlowKgS * hLen;
			double hRatio = horizFlow / 624.0D;
			double accelH = (0.010D + 0.058D * Math.min(3.5D, Math.pow(hRatio, 0.85D))) * scale;
			double vCapH = (0.28D + 0.16D * (1.0D - Math.exp(-hRatio))) * (scale < 1.0D ? 0.65D : 1.0D);
			double vAlongH = e.motionX * hux + e.motionZ * huz;
			if(vAlongH < vCapH) {
				double addH = Math.min(accelH, vCapH - vAlongH);
				if(addH > 0.0D) {
					e.motionX += hux * addH;
					e.motionZ += huz * addH;
				}
			}
		}

		// 2. 竖直分量：向上气流按质量流量产生对抗重力(0.08/t²)的托举力，爬升速度平滑封顶
		if(uy > 1.0E-4D) {
			double upFlow = effFlowKgS * uy;
			double liftAccel = Math.min(0.28D, (upFlow / 420.0D) * 0.08D) * scale;
			double excess = Math.max(0.0D, liftAccel - 0.08D);
			double vCapUp = (excess > 0.0D)
					? (0.14D + 0.28D * (1.0D - Math.exp(-excess / 0.08D)))
					: 0.12D;
			if(e.motionY < vCapUp) {
				double addY = Math.min(liftAccel, vCapUp - e.motionY);
				if(addY > 0.0D) {
					e.motionY += addY;
				}
			}
			if(upFlow >= 220.0D && scale >= 0.5D) {
				e.fallDistance = 0.0F;
			}
		} else if(uy < -1.0E-4D) {
			double downFlow = effFlowKgS * (-uy);
			double dRatio = downFlow / 624.0D;
			double downAccel = (0.010D + 0.045D * Math.min(3.0D, Math.pow(dRatio, 0.85D))) * scale;
			double vCapDown = -0.35D;
			if(e.motionY > vCapDown) {
				double subY = Math.min(downAccel, e.motionY - vCapDown);
				if(subY > 0.0D) {
					e.motionY -= subY;
				}
			}
		}
	}

	private double computeExhaustReach(double strength) {
		double rawReach = MAX_EXHAUST_RANGE * Math.min(1.0D, 0.25D + 0.75D * strength);
		return computeClearExhaustRange(getExhaustDirection(), Math.min(MAX_EXHAUST_RANGE, rawReach));
	}

	private void updateExhaustFlow() {
		double strength = getExhaustStrength();
		if(strength <= 0.005D) return;

		ForgeDirection dir = getExhaustDirection();
		if(dir == ForgeDirection.UNKNOWN) return;
		ForgeDirection side = dir.getRotation(ForgeDirection.UP);

		boolean active = isActiveRunning();
		double heatRatio = getPreheatRatio();
		double maxDist = computeExhaustReach(strength);
		if(maxDist <= 0.05D) return;

		double nx = xCoord + 0.5D + dir.offsetX * EXHAUST_NOZZLE_OFFSET;
		double nz = zCoord + 0.5D + dir.offsetZ * EXHAUST_NOZZLE_OFFSET;

		// 5×5 全截面走廊（初始 2 格与后续全段均为 ±2.5 宽、0..5 高）
		double x1 = nx - dir.offsetX * 0.8D - side.offsetX * 2.5D;
		double x2 = nx + dir.offsetX * maxDist + side.offsetX * 2.5D;
		double z1 = nz - dir.offsetZ * 0.8D - side.offsetZ * 2.5D;
		double z2 = nz + dir.offsetZ * maxDist + side.offsetZ * 2.5D;

		AxisAlignedBB zone = AxisAlignedBB.getBoundingBox(
				Math.min(x1, x2), yCoord, Math.min(z1, z2),
				Math.max(x1, x2), yCoord + 5.0D, Math.max(z1, z2));

		@SuppressWarnings("unchecked")
		java.util.List<Entity> entities = worldObj.getEntitiesWithinAABB(Entity.class, zone);
		if(entities.isEmpty()) return;

		boolean canBurn = active && temperature >= PREHEAT_DONE_TEMP;
		double activeFlowKgS = exhaustFlow > 5.0D ? exhaustFlow : (strength * 200.0D);
		for(Entity e : entities) {
			if(e == null || e.isDead) continue;

			double dist = (e.posX - nx) * dir.offsetX + (e.posZ - nz) * dir.offsetZ;
			double lat = Math.abs((e.posX - nx) * side.offsetX + (e.posZ - nz) * side.offsetZ);
			if(dist < -0.8D || dist > maxDist || lat > 2.5D) continue;

			if(e instanceof EntityPlayer) {
				// 玩家推进由客户端 Proxy 本地平稳施加，避免服务端覆盖 W 键步行输入；此处仅判 7 格高温燃烧
				if(canBurn && dist <= EXHAUST_BURN_RANGE) {
					e.setFire(3);
				}
				continue;
			}

			double effFlow = activeFlowKgS * computeExhaustFalloff(dist, maxDist);
			applyExhaustAirflowForce(e, dir.offsetX, 0.0D, dir.offsetZ, effFlow, 1.0D);
			e.velocityChanged = true;
		}
	}

	private void updateIntakeFlow() {
		double strength = getExhaustStrength();
		if(strength <= 0.005D) return;

		ForgeDirection dir = getExhaustDirection();
		if(dir == ForgeDirection.UNKNOWN) return;

		int inOutX = -dir.offsetZ;
		int inOutZ = dir.offsetX;
		double ix = xCoord + 0.5D + dir.offsetZ * INTAKE_LOCAL_X + dir.offsetX * INTAKE_LOCAL_Z;
		double iy = yCoord + INTAKE_CENTER_Y;
		double iz = zCoord + 0.5D - dir.offsetX * INTAKE_LOCAL_X + dir.offsetZ * INTAKE_LOCAL_Z;

		double x1 = ix - Math.abs(dir.offsetX) * 1.25D - Math.min(0, inOutX) * INTAKE_RANGE;
		double x2 = ix + Math.abs(dir.offsetX) * 1.25D + Math.max(0, inOutX) * INTAKE_RANGE;
		double z1 = iz - Math.abs(dir.offsetZ) * 1.25D - Math.min(0, inOutZ) * INTAKE_RANGE;
		double z2 = iz + Math.abs(dir.offsetZ) * 1.25D + Math.max(0, inOutZ) * INTAKE_RANGE;

		AxisAlignedBB zone = AxisAlignedBB.getBoundingBox(
				Math.min(x1, x2), iy - 2.0D, Math.min(z1, z2),
				Math.max(x1, x2), iy + 1.2D, Math.max(z1, z2));

		@SuppressWarnings("unchecked")
		java.util.List<Entity> entities = worldObj.getEntitiesWithinAABB(Entity.class, zone);
		for(Entity e : entities) {
			if(e == null || e.isDead || e instanceof EntityPlayer) continue;
			double distOut = (e.posX - ix) * inOutX + (e.posZ - iz) * inOutZ;
			double lat = Math.abs((e.posX - ix) * dir.offsetX + (e.posZ - iz) * dir.offsetZ);
			if(distOut < 0.0D || distOut > INTAKE_RANGE || lat > 1.25D) continue;
			double suck = (0.010D + 0.030D * strength) * (1.0D - 0.50D * distOut / INTAKE_RANGE);
			e.motionX -= inOutX * suck;
			e.motionZ -= inOutZ * suck;
			e.velocityChanged = true;
		}
	}

	private int sampleFractionalCount(double rate) {
		int base = (int) Math.floor(rate);
		if(worldObj.rand.nextDouble() < (rate - base)) base++;
		return base;
	}

	private void updateClientExhaust() {
		double strength = getExhaustStrength();
		if(strength <= 0.005D) return;

		ForgeDirection dir = getExhaustDirection();
		if(dir == ForgeDirection.UNKNOWN) return;
		ForgeDirection side = dir.getRotation(ForgeDirection.UP);

		boolean active = isActiveRunning();
		double heatRatio = getPreheatRatio();
		double maxDist = computeExhaustReach(strength);
		double nx = xCoord + 0.5D + dir.offsetX * EXHAUST_NOZZLE_OFFSET;
		double ny = yCoord + 2.5D;
		double nz = zCoord + 0.5D + dir.offsetZ * EXHAUST_NOZZLE_OFFSET;

		// 1) 出风口 5×5 热气流（若紧贴对接了余热锅炉/5×5 排气管道，则热气流完全导入设备，不再外泄推人）
		if(maxDist > 0.05D) {
			double activeFlowKgS = exhaustFlow > 5.0D ? exhaustFlow : (strength * 200.0D);
			MakeNTMGreatAgain.proxy.applyGasTurbineExhaustToLocalPlayer(
					worldObj, nx, ny, nz, dir.offsetX, dir.offsetZ, side.offsetX, side.offsetZ,
					maxDist, activeFlowKgS, heatRatio, active);

			int count = sampleFractionalCount(3.2D * strength);
			for(int i = 0; i < count; i++) {
				double latOff = (worldObj.rand.nextDouble() * 2.0D - 1.0D) * 2.05D;
				double yOff = (worldObj.rand.nextDouble() * 2.0D - 1.0D) * 2.05D;

				double px = nx + side.offsetX * latOff + dir.offsetX * (worldObj.rand.nextDouble() * 0.45D - 0.15D);
				double py = ny + yOff;
				double pz = nz + side.offsetZ * latOff + dir.offsetZ * (worldObj.rand.nextDouble() * 0.45D - 0.15D);

				double speed = 0.16D + 1.08D * strength;
				double spreadLat = (latOff / 2.05D) * speed * 0.045D + (worldObj.rand.nextDouble() - 0.5D) * 0.030D;
				double spreadY = (yOff / 2.05D) * speed * 0.030D + (0.008D + 0.014D * (1.0D - strength));

				double mX = dir.offsetX * speed + side.offsetX * spreadLat;
				double mZ = dir.offsetZ * speed + side.offsetZ * spreadLat;
				double mY = spreadY + (worldObj.rand.nextDouble() - 0.4D) * 0.016D;

				float scale = 1.05F + (float) strength * 1.45F;
				float alpha = 0.05F + 0.16F * (float) strength;
				int maxAge = 10 + (int) Math.round(strength * 15.0D);
				boolean spark = active && temperature >= PREHEAT_DONE_TEMP && i == 0 && (worldObj.getTotalWorldTime() % 3 == 0);

				MakeNTMGreatAgain.proxy.spawnGasTurbineExhaust(
						worldObj, px, py, pz, mX, mY, mZ, scale, (float) heatRatio, alpha, maxAge, spark, false);
			}
		}

		// 2) 进气百叶口 2 格内吸入吸力与冷空气雾丝效果
		int inOutX = -dir.offsetZ;
		int inOutZ = dir.offsetX;
		double ix = xCoord + 0.5D + dir.offsetZ * INTAKE_LOCAL_X + dir.offsetX * INTAKE_LOCAL_Z;
		double iy = yCoord + INTAKE_CENTER_Y;
		double iz = zCoord + 0.5D - dir.offsetX * INTAKE_LOCAL_X + dir.offsetZ * INTAKE_LOCAL_Z;

		MakeNTMGreatAgain.proxy.applyGasTurbineIntakeToLocalPlayer(
				worldObj, ix, iy, iz, inOutX, inOutZ, dir.offsetX, dir.offsetZ, strength);

		int inCount = sampleFractionalCount(1.8D * strength);
		for(int i = 0; i < inCount; i++) {
			double distOut = 1.45D + worldObj.rand.nextDouble() * 0.55D;
			double tanOff = (worldObj.rand.nextDouble() * 2.0D - 1.0D) * 0.85D;
			double yOff = (worldObj.rand.nextDouble() * 2.0D - 1.0D) * 0.65D;

			double px = ix + inOutX * distOut + dir.offsetX * tanOff;
			double py = iy + yOff;
			double pz = iz + inOutZ * distOut + dir.offsetZ * tanOff;

			double inSpeed = 0.14D + 0.12D * strength;
			double mX = -inOutX * inSpeed - dir.offsetX * (tanOff * 0.03D);
			double mZ = -inOutZ * inSpeed - dir.offsetZ * (tanOff * 0.03D);
			double mY = -yOff * 0.03D;

			float inScale = 0.75F + 0.30F * (float) strength;
			float inAlpha = 0.05F + 0.09F * (float) strength;
			int inAge = Math.max(6, (int) Math.round(distOut / inSpeed));

			MakeNTMGreatAgain.proxy.spawnGasTurbineExhaust(
					worldObj, px, py, pz, mX, mY, mZ, inScale, 0F, inAlpha, inAge, false, true);
		}
	}

	private void stopAudio() {
		audioStartup = stopChannel(audioStartup);
		audioLoop = stopChannel(audioLoop);
		audioShutdown = stopChannel(audioShutdown);
		startupVol = 0F;
		loopVol = 0F;
		shutdownVol = 0F;
		startupPlayedThisCycle = false;
		shutdownPlayedThisCycle = false;
	}

	private static com.hbm.sound.AudioWrapper stopChannel(com.hbm.sound.AudioWrapper ch) {
		if(ch != null) ch.stopSound();
		return null;
	}

	private com.hbm.sound.AudioWrapper startChannel(String soundKey, float vol) {
		com.hbm.sound.AudioWrapper ch = com.hbm.main.MainRegistry.proxy.getLoopedSound(
				soundKey, xCoord, yCoord, zCoord, Math.max(0.01F, getVolume(vol)), 20F, 1.0F, 20);
		ch.startSound();
		return ch;
	}

	private float fadeDownStartup(float step) {
		if(audioStartup == null) { startupVol = 0F; return 0F; }
		startupVol = Math.max(0F, startupVol - step);
		if(startupVol <= 0.01F) {
			audioStartup = stopChannel(audioStartup);
			startupVol = 0F;
		} else {
			audioStartup.updateVolume(getVolume(startupVol));
			audioStartup.keepAlive();
		}
		return startupVol;
	}

	private float fadeDownLoop(float step) {
		if(audioLoop == null) { loopVol = 0F; return 0F; }
		loopVol = Math.max(0F, loopVol - step);
		if(loopVol <= 0.01F) {
			audioLoop = stopChannel(audioLoop);
			loopVol = 0F;
		} else {
			audioLoop.updateVolume(getVolume(loopVol));
			audioLoop.keepAlive();
		}
		return loopVol;
	}

	private float fadeDownShutdown(float step) {
		if(audioShutdown == null) { shutdownVol = 0F; return 0F; }
		shutdownVol = Math.max(0F, shutdownVol - step);
		if(shutdownVol <= 0.01F) {
			audioShutdown = stopChannel(audioShutdown);
			shutdownVol = 0F;
		} else {
			audioShutdown.updateVolume(getVolume(shutdownVol));
			audioShutdown.keepAlive();
		}
		return shutdownVol;
	}

	/**
	 * 客户端三段式无缝音频控制：
	 * <ul>
	 *   <li>预热阶段播放 {@code gas_turbine_startup.ogg}；在结束前 1.5 秒提前拉起 {@code gas_turbine_loop.ogg} 并做等功率交叉淡入淡出（cos/sin），避免源切换卡顿与音量断层；</li>
	 *   <li>同时按客户端实际耗时与 {@code preheat} 双重监控，在 25 秒到点前截停启动音，防止 TPS 波动导致循环从头回放；</li>
	 *   <li>泄压阶段平滑淡出启动/运行音并淡入 {@code gas_turbine_shutdown.ogg}，15 秒到点前自然收尾。</li>
	 * </ul>
	 */
	private void updateAudio() {

		long now = System.currentTimeMillis();
		float targetVol = Math.min(1.5F, 0.4F + (float) (effectiveThrottle / (double) MAX_THROTTLE) * 1.1F);

		if(depressurizing && preheat > 0) {
			startupPlayedThisCycle = false;
			fadeDownStartup(0.12F);
			fadeDownLoop(0.12F);

			if(!shutdownPlayedThisCycle) {
				shutdownPlayedThisCycle = true;
				shutdownStartMs = now;
				shutdownVol = 0.08F;
				audioShutdown = startChannel("makentmgreatagain:block.gasTurbineShutdown", shutdownVol);
			}

			if(audioShutdown != null) {
				if(now - shutdownStartMs >= SHUTDOWN_DURATION_MS - 300L) {
					fadeDownShutdown(0.25F);
				} else {
					shutdownVol = Math.min(targetVol, shutdownVol + 0.15F);
					audioShutdown.updateVolume(getVolume(shutdownVol));
					audioShutdown.keepAlive();
				}
			}
			return;
		}

		if(isActiveRunning()) {
			shutdownPlayedThisCycle = false;
			fadeDownShutdown(0.15F);

			if(preheat < MAX_PREHEAT) {
				float tickFade = preheat >= MAX_PREHEAT - CROSSFADE_PREHEAT
						? (float) (preheat - (MAX_PREHEAT - CROSSFADE_PREHEAT)) / (float) CROSSFADE_PREHEAT
						: 0F;
				float timeFade = 0F;
				if(audioStartup != null) {
					long elapsed = now - startupStartMs;
					if(elapsed >= STARTUP_DURATION_MS - CROSSFADE_MS) {
						timeFade = (float) (elapsed - (STARTUP_DURATION_MS - CROSSFADE_MS)) / (float) CROSSFADE_MS;
					}
				}
				float fadeT = Math.max(0F, Math.min(1F, Math.max(tickFade, timeFade)));

				if(!startupPlayedThisCycle && fadeT < 1F) {
					startupPlayedThisCycle = true;
					startupStartMs = now;
					startupVol = targetVol;
					audioStartup = startChannel("makentmgreatagain:block.gasTurbineStartup", startupVol);
				}

				if(audioStartup != null) {
					if(fadeT >= 0.99F) {
						audioStartup = stopChannel(audioStartup);
						startupVol = 0F;
					} else {
						startupVol = targetVol * (float) Math.cos(fadeT * Math.PI * 0.5D);
						audioStartup.updateVolume(getVolume(startupVol));
						audioStartup.keepAlive();
					}
				}

				if(fadeT > 0F) {
					float desiredLoop = targetVol * (float) Math.sin(fadeT * Math.PI * 0.5D);
					if(audioLoop == null) {
						loopVol = Math.max(0.02F, desiredLoop);
						audioLoop = startChannel("makentmgreatagain:block.gasTurbineLoop", loopVol);
					} else {
						loopVol = desiredLoop;
						audioLoop.updateVolume(getVolume(loopVol));
						audioLoop.keepAlive();
					}
				} else {
					fadeDownLoop(0.15F);
				}
			} else {
				fadeDownStartup(0.15F);
				if(audioLoop == null) {
					loopVol = targetVol;
					audioLoop = startChannel("makentmgreatagain:block.gasTurbineLoop", loopVol);
				} else {
					float diff = targetVol - loopVol;
					if(diff > 0.05F) diff = 0.05F;
					else if(diff < -0.05F) diff = -0.05F;
					loopVol += diff;
					audioLoop.updateVolume(getVolume(loopVol));
					audioLoop.keepAlive();
				}
			}
			return;
		}

		// 待机状态：清空周期标记并平滑收尾所有声道
		startupPlayedThisCycle = false;
		shutdownPlayedThisCycle = false;
		fadeDownStartup(0.15F);
		fadeDownLoop(0.15F);
		fadeDownShutdown(0.15F);
	}

	/* ========================== 客户端同步 ========================== */

	@Override
	public void serialize(io.netty.buffer.ByteBuf buf) {
		super.serialize(buf);
		buf.writeLong(power);
		buf.writeBoolean(running);
		buf.writeBoolean(autoThrottle);
		buf.writeInt(throttle);
		buf.writeDouble(effectiveThrottle);
		buf.writeInt(preheat);
		buf.writeBoolean(depressurizing);
		buf.writeDouble(temperature);
		buf.writeDouble(shaftRpm);
		buf.writeDouble(exhaustFlow);
		buf.writeFloat(exhaustIntensity);
		buf.writeDouble(lastConsumption);
		buf.writeDouble(lastLubeConsumption);
		buf.writeLong(lastProduction);
		buf.writeLong(lastTargetPower);
		buf.writeLong(lastDelivered);
		buf.writeLong(lastPreheatDraw);
		buf.writeLong(lastGridPower);
		for(FluidTank t : tanks) t.serialize(buf);
		buf.writeDouble(exhaustFlow);
		buf.writeDouble(supplyTempC);
		buf.writeLong(Math.round(Math.max(0.0D, Math.min(100.0D, gridSocPercent)) * (GRID_SOC_SCALE / 100.0D)));
		buf.writeBoolean(gridSocConnected);
		buf.writeBoolean(autoStopWhenFull);
		buf.writeShort(fullChargeTicks);
		buf.writeFloat((float) liveOutletBackpressureKPa);
		buf.writeFloat((float) liveOutletMassFlowKgS);
		buf.writeShort(exhaustBlockedTicks);
		buf.writeBoolean(exhaustBlockedTrip);
	}

	@Override
	public void deserialize(io.netty.buffer.ByteBuf buf) {
		super.deserialize(buf);
		power = buf.readLong();
		running = buf.readBoolean();
		autoThrottle = buf.readBoolean();
		throttle = Math.max(0, Math.min(MAX_THROTTLE, buf.readInt()));
		effectiveThrottle = Math.max(0D, Math.min(MAX_THROTTLE, buf.readDouble()));
		preheat = Math.max(0, Math.min(MAX_PREHEAT, buf.readInt()));
		depressurizing = buf.readBoolean();
		temperature = Math.max(MIN_TEMP, buf.readDouble());
		shaftRpm = Math.max(0D, Math.min(9999.0D, buf.readDouble()));
		exhaustFlow = Math.max(0D, buf.readDouble());
		exhaustIntensity = buf.readFloat();
		lastConsumption = buf.readDouble();
		lastLubeConsumption = buf.readDouble();
		lastProduction = buf.readLong();
		lastTargetPower = buf.readLong();
		lastDelivered = buf.readLong();
		lastPreheatDraw = buf.readLong();
		lastGridPower = buf.readLong();
		for(FluidTank t : tanks) t.deserialize(buf);
		if(buf.readableBytes() >= 16) {
			exhaustFlow = Math.max(0D, buf.readDouble());
			supplyTempC = Math.max(MIN_TEMP, buf.readDouble());
		} else {
			exhaustFlow = 0.0D;
			supplyTempC = MIN_TEMP;
		}
		if(buf.readableBytes() >= 10) {
			long scaledSoc = Math.max(0L, Math.min(GRID_SOC_SCALE, buf.readLong()));
			gridSocPercent = 100.0D * (double) scaledSoc / (double) GRID_SOC_SCALE;
			gridSocConnected = buf.readBoolean();
			autoStopWhenFull = buf.readBoolean();
		} else {
			gridSocConnected = false;
		}
		if(buf.readableBytes() >= 13) {
			fullChargeTicks = buf.readShort();
			liveOutletBackpressureKPa = buf.readFloat();
			liveOutletMassFlowKgS = buf.readFloat();
			exhaustBlockedTicks = buf.readShort();
			exhaustBlockedTrip = buf.readBoolean();
		}
	}

	/* ========================== 电力 / 流体接口 ========================== */

	@Override
	public long getPower() { return power; }

	@Override
	public void setPower(long p) { this.power = Math.max(0L, Math.min(p, MAX_POWER)); }

	@Override
	public long getMaxPower() { return MAX_POWER; }

	@Override
	public long getReceiverSpeed() {
		return (!running || preheat < MAX_PREHEAT) ? RECEIVER_MAX_SPEED : 0L;
	}

	@Override
	public long transferPower(long amount) {
		long before = this.power;
		long leftover = IEnergyReceiverMK2.super.transferPower(amount);
		long received = Math.max(0L, this.power - before);
		this.selfGridReceived += received;
		return leftover;
	}

	@Override
	public boolean canConnect(ForgeDirection dir) { return true; }

	/** 独立对外发电提供器：只外送当前 tick 发电缓冲，绝不动用内部 500M 启动蓄电槽。 */
	private class GeneratorOutputProvider implements IEnergyProviderMK2 {
		@Override
		public long getPower() { return outputBuffer; }

		@Override
		public void setPower(long p) { outputBuffer = Math.max(0L, p); }

		@Override
		public long getMaxPower() { return Math.max(outputBuffer, 100_000_000L); }

		@Override
		public long getProviderSpeed() { return outputBuffer; }

		@Override
		public boolean canConnect(ForgeDirection dir) { return true; }

		@Override
		public boolean isLoaded() { return TileEntityIndustrialGasTurbine.this.isLoaded(); }
	}

	/** Only join a fluid network while a matching tank has room for this fluid. */
	@Override
	public boolean canConnect(FluidType type, ForgeDirection dir) {
		return getDemand(type, tanks[0].getPressure()) > 0 || getDemand(type, tanks[1].getPressure()) > 0
				|| (isClaiming(type) && tanks[1].getFill() < tanks[1].getMaxFill());
	}

	@Override
	public FluidTank[] getAllTanks() { return tanks; }

	@Override
	public FluidTank[] getReceivingTanks() { return tanks; }

	@Override
	public FluidTank[] getSendingTanks() { return new FluidTank[0]; }

	/* 收液按识别符设置的罐型进行：
	 * 两罐显式指定为同一种流体时，会将需求和流量分配到两个罐；若只匹配一个罐，
	 * 只写入该罐，罐满后不改投另一个不同流体的罐。空燃料罐仍可认领未配置的普通燃料。
	 * 甲醇因此可同时进入润滑罐和燃料罐，并分别保留润滑效率加成与燃烧用途。
	 * 所有类型比较都用 sameFluid()，兼容宿主中同种流体存在多个 FluidType 实例。 */

	/**
	 * 同一种流体：优先引用相等；引用不同时按本地化名兜底。
	 * 只用于本机内部比较罐型与来液类型，不改变 FluidType 本身的注册关系。
	 */
	private static boolean sameFluid(FluidType a, FluidType b) {

		if(a == b) return true;
		if(a == null || b == null) return false;

		String ua = a.getUnlocalizedName();
		return ua != null && ua.equals(b.getUnlocalizedName());
	}

	public boolean isLubeFluid(FluidType type) {
		if(type == null) return false;
		return sameFluid(type, Fluids.LUBRICANT)
				|| (ModFluids.METHANOL != null && sameFluid(type, ModFluids.METHANOL.type));
	}

	public FluidType getIdentifierFluid(ItemStack stack) {
		if(stack == null || !(stack.getItem() instanceof com.hbm.items.machine.IItemFluidIdentifier)) return Fluids.NONE;
		FluidType f = ((com.hbm.items.machine.IItemFluidIdentifier) stack.getItem())
				.getType(worldObj, xCoord, yCoord, zCoord, stack);
		return f != null ? f : Fluids.NONE;
	}

	public boolean isLubeIdentifier(ItemStack stack) {
		if(stack == null || !(stack.getItem() instanceof com.hbm.items.machine.IItemFluidIdentifier)) return false;
		return isLubeFluid(getIdentifierFluid(stack));
	}

	public boolean isFuelIdentifier(ItemStack stack) {
		if(stack == null || !(stack.getItem() instanceof com.hbm.items.machine.IItemFluidIdentifier)) return false;
		FluidType f = getIdentifierFluid(stack);
		return f != null && !sameFluid(f, Fluids.NONE) && !sameFluid(f, Fluids.LUBRICANT);
	}

	/**
	 * 只在「不是同一种流体」时改罐型。
	 *
	 * <p>{@link FluidTank#setTankType} 用引用比较判断是否换了流体，换了就 {@code setFill(0)}。
	 * 宿主双实例下同一个甲醇每 tick 传进来都是「新实例」，直接调 setTankType 会把罐子反复清空，
	 * 表现为管道一直在送、罐子永远是 0。</p>
	 */
	private static void ensureTankType(FluidTank tank, FluidType type) {

		if(type == null || sameFluid(type, Fluids.NONE)) return;
		if(!sameFluid(tank.getTankType(), type)) tank.setTankType(type);
	}

	/** Empty fuel tanks may claim ordinary fuels; fluids with an explicit tank type keep their own routes. */
	private boolean isClaiming(FluidType type) {
		return type != null && !sameFluid(type, Fluids.NONE) && !isLubeFluid(type)
				&& !sameFluid(tanks[0].getTankType(), type) && !sameFluid(tanks[1].getTankType(), type)
				&& tanks[1].getFill() == 0 && tanks[1].getPressure() == 0;
	}

	@Override
	public long getDemand(FluidType type, int pressure) {

		if(type == null || sameFluid(type, Fluids.NONE)) return 0;
		long demand = 0;
		for(FluidTank tank : tanks) {
			if(sameFluid(tank.getTankType(), type) && tank.getPressure() == pressure) {
				demand += Math.max(0, tank.getMaxFill() - tank.getFill());
			}
		}
		if(demand > 0) return demand;
		if(isClaiming(type) && pressure >= 0 && pressure <= HIGHEST_VALID_PRESSURE) {
			return Math.max(0, tanks[1].getMaxFill() - tanks[1].getFill());
		}
		return 0;
	}

	@Override
	public long transferFluid(FluidType type, int pressure, long amount) {

		if(amount <= 0 || type == null || sameFluid(type, Fluids.NONE)) return amount;
		if(isClaiming(type) && pressure >= 0 && pressure <= HIGHEST_VALID_PRESSURE) {
			ensureTankType(tanks[1], type);
			tanks[1].withPressure(pressure);
		}

		for(FluidTank tank : tanks) {
			if(amount <= 0) break;
			if(!sameFluid(tank.getTankType(), type) || tank.getPressure() != pressure) continue;
			int add = (int) Math.min(amount, Math.max(0, tank.getMaxFill() - tank.getFill()));
			if(add > 0) {
				tank.setFill(tank.getFill() + add);
				amount -= add;
			}
		}
		return amount;
	}

	@Override
	public int[] getReceivingPressureRange(FluidType type) {

		if(type == null || sameFluid(type, Fluids.NONE)) return new int[] {0, 0};
		int lowest = HIGHEST_VALID_PRESSURE;
		int highest = 0;
		boolean found = false;
		for(FluidTank tank : tanks) {
			if(sameFluid(tank.getTankType(), type) && tank.getFill() < tank.getMaxFill()) {
				lowest = Math.min(lowest, tank.getPressure());
				highest = Math.max(highest, tank.getPressure());
				found = true;
			}
		}
		if(found) return new int[] {lowest, highest};
		if(isClaiming(type)) return new int[] {0, HIGHEST_VALID_PRESSURE};
		return new int[] {0, 0};
	}

	/* ========================== 物品 / 自动化 ========================== */

	@Override
	public int[] getAccessibleSlotsFromSide(int side) {
		return new int[] {SLOT_BUCKET_IN, SLOT_BUCKET_OUT, SLOT_BATTERY};
	}

	@Override
	public boolean isItemValidForSlot(int slot, ItemStack stack) {
		if(stack == null) return false;
		switch(slot) {
		case SLOT_ID_LUBE:
			return isLubeIdentifier(stack);
		case SLOT_ID_FUEL:
			return isFuelIdentifier(stack);
		case SLOT_BUCKET_IN:
			// 收「满」容器往里倒：getEmptyContainer(满)!=null 才是满容器；
			// 早先误用 getFullContainer(空→满) 导致任何流体桶都放不进
			return stack.getItem() == com.hbm.items.ModItems.fluid_barrel_infinite
				|| stack.getItem() instanceof api.hbm.fluidmk2.IFillableItem
				|| com.hbm.inventory.FluidContainerRegistry.getEmptyContainer(stack) != null;
		case SLOT_BUCKET_OUT:
			return false;
		case SLOT_BATTERY:
			return stack.getItem() instanceof IBatteryItem || stack.getItem() == com.hbm.items.ModItems.battery_creative;
		case SLOT_UPGRADE_1:
		case SLOT_UPGRADE_2:
			if(stack.getItem() instanceof ItemMachineUpgrade) {
				ItemMachineUpgrade.UpgradeType t = ((ItemMachineUpgrade) stack.getItem()).type;
				return t == ItemMachineUpgrade.UpgradeType.EFFECT || t == ItemMachineUpgrade.UpgradeType.AFTERBURN;
			}
			return false;
		default: return false;
		}
	}

	@Override
	public boolean canExtractItem(int slot, ItemStack stack, int side) { return true; }

	/* ========================== 存档 / 同步 ========================== */

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		nbt.setLong("power", power);
		nbt.setBoolean("running", running);
		nbt.setBoolean("autoThrottle", autoThrottle);
		nbt.setBoolean("autoStopWhenFull", autoStopWhenFull);
		nbt.setLong("gridMeterEnergy", Math.round(Math.max(0.0D, Math.min(100.0D, gridSocPercent)) * (GRID_SOC_SCALE / 100.0D)));
		nbt.setBoolean("gridMeterConnected", gridSocConnected);
		nbt.setInteger("throttle", throttle);
		nbt.setDouble("effectiveThrottle", effectiveThrottle);
		nbt.setBoolean("throttleV2", true);
		nbt.setInteger("preheat", preheat);
		nbt.setBoolean("depressurizing", depressurizing);
		nbt.setDouble("temperature", temperature);
		nbt.setDouble("shaftRpm", shaftRpm);
		nbt.setDouble("exhaustFlow", exhaustFlow);
		nbt.setFloat("exhaustIntensity", exhaustIntensity);
		nbt.setFloat("blowdownPeakIntensity", blowdownPeakIntensity);
		nbt.setInteger("blowdownPeakPreheat", blowdownPeakPreheat);
		nbt.setDouble("blowdownPeakTemp", blowdownPeakTemp);
		nbt.setDouble("blowdownPeakRpm", blowdownPeakRpm);
		nbt.setDouble("blowdownPeakConsumption", blowdownPeakConsumption);
		nbt.setDouble("blowdownPeakLube", blowdownPeakLube);
		nbt.setLong("blowdownPeakProduction", blowdownPeakProduction);
		nbt.setDouble("blowdownPeakThrottle", blowdownPeakThrottle);
		nbt.setDouble("supplyMassFlowKgS", exhaustFlow);
		nbt.setDouble("supplyTempC", supplyTempC);
		nbt.setDouble("liveOutletBackpressureKPa", liveOutletBackpressureKPa);
		nbt.setInteger("exhaustBlockedTicks", exhaustBlockedTicks);
		nbt.setBoolean("exhaustBlockedTrip", exhaustBlockedTrip);
		if(lastValidDirectOpenFrac >= 0.0D) {
			nbt.setDouble("lastValidDirectOpenFrac", lastValidDirectOpenFrac);
		}
		for(int i = 0; i < tanks.length; i++) tanks[i].writeToNBT(nbt, "tank" + i);
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		power = Math.max(0L, Math.min(MAX_POWER, nbt.getLong("power")));
		running = nbt.getBoolean("running");
		autoThrottle = nbt.getBoolean("autoThrottle");
		autoStopWhenFull = nbt.hasKey("autoStopWhenFull") && nbt.getBoolean("autoStopWhenFull");
		long savedSoc = Math.max(0L, Math.min(GRID_SOC_SCALE, nbt.getLong("gridMeterEnergy")));
		gridSocPercent = 100.0D * (double) savedSoc / (double) GRID_SOC_SCALE;
		gridSocConnected = worldObj != null && worldObj.isRemote && nbt.getBoolean("gridMeterConnected");
		int savedThrottle = nbt.getInteger("throttle");
		if(!nbt.getBoolean("throttleV2") && savedThrottle <= 10) {
			savedThrottle *= 10;
		}
		throttle = Math.max(0, Math.min(MAX_THROTTLE, savedThrottle));
		effectiveThrottle = nbt.hasKey("effectiveThrottle")
				? Math.max(0D, Math.min(MAX_THROTTLE, nbt.getDouble("effectiveThrottle")))
				: (running ? (double) throttle : 0D);
		preheat = Math.max(0, Math.min(MAX_PREHEAT, nbt.getInteger("preheat")));
		depressurizing = nbt.getBoolean("depressurizing") && preheat > 0;
		temperature = nbt.hasKey("temperature")
				? Math.max(MIN_TEMP, nbt.getDouble("temperature"))
				: MIN_TEMP + (PREHEAT_DONE_TEMP - MIN_TEMP) * startupEaseIn(getPreheatRatio());
		shaftRpm = nbt.hasKey("shaftRpm")
				? Math.max(0D, Math.min(9999.0D, nbt.getDouble("shaftRpm")))
				: getMaxRpm() * startupEaseIn(getPreheatRatio());
		exhaustIntensity = nbt.getFloat("exhaustIntensity");
		blowdownPeakIntensity = nbt.getFloat("blowdownPeakIntensity");
		blowdownPeakPreheat = nbt.getInteger("blowdownPeakPreheat");
		blowdownPeakTemp = nbt.hasKey("blowdownPeakTemp") ? nbt.getDouble("blowdownPeakTemp") : temperature;
		blowdownPeakRpm = nbt.hasKey("blowdownPeakRpm") ? nbt.getDouble("blowdownPeakRpm") : shaftRpm;
		blowdownPeakConsumption = nbt.getDouble("blowdownPeakConsumption");
		blowdownPeakLube = nbt.getDouble("blowdownPeakLube");
		blowdownPeakProduction = nbt.getLong("blowdownPeakProduction");
		blowdownPeakThrottle = nbt.getDouble("blowdownPeakThrottle");
		exhaustFlow = Math.max(0.0D, nbt.getDouble("supplyMassFlowKgS"));
		supplyTempC = nbt.hasKey("supplyTempC") ? Math.max(MIN_TEMP, nbt.getDouble("supplyTempC")) : MIN_TEMP;
		if(nbt.hasKey("liveOutletBackpressureKPa")) {
			double bp = nbt.getDouble("liveOutletBackpressureKPa");
			liveOutletBackpressureKPa = Double.isNaN(bp) ? 0.0D : Math.max(0.0D, bp);
		}
		exhaustBlockedTicks = Math.max(0, nbt.getInteger("exhaustBlockedTicks"));
		exhaustBlockedTrip = nbt.getBoolean("exhaustBlockedTrip");
		if(nbt.hasKey("lastValidDirectOpenFrac")) {
			double savedOpen = nbt.getDouble("lastValidDirectOpenFrac");
			lastValidDirectOpenFrac = (Double.isNaN(savedOpen) || savedOpen < 0.0D)
					? com.makentmgreatagain.gas.HotGasNetworkSolver.OPEN_FRACTION_UNKNOWN
					: Math.max(0.0D, Math.min(1.0D, savedOpen));
		} else {
			lastValidDirectOpenFrac = com.makentmgreatagain.gas.HotGasNetworkSolver.OPEN_FRACTION_UNKNOWN;
		}
		for(int i = 0; i < tanks.length; i++) tanks[i].readFromNBT(nbt, "tank" + i);
	}

	@Override
	public Packet getDescriptionPacket() {
		NBTTagCompound nbt = new NBTTagCompound();
		this.writeToNBT(nbt);
		return new S35PacketUpdateTileEntity(this.xCoord, this.yCoord, this.zCoord, 0, nbt);
	}

	@Override
	public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity packet) {
		this.readFromNBT(packet.func_148857_g());
	}

	private byte lastComparator = -1;

	public byte getComparatorValue() {
		return AddonRedstoneHelper.calcComparator(tanks[1].getFill(), tanks[1].getMaxFill());
	}

	@Override
	public String[] getFunctionInfo() {
		return new String[] {
				PREFIX_VALUE + "running",
				PREFIX_VALUE + "throttle",
				PREFIX_VALUE + "rpm",
				PREFIX_VALUE + "power",
				PREFIX_VALUE + "output",
				PREFIX_VALUE + "fuel",
				PREFIX_VALUE + "lube",
				PREFIX_VALUE + "temp",
				PREFIX_VALUE + "redstone",
				PREFIX_FUNCTION + "seton" + NAME_SEPARATOR + "0/1",
				PREFIX_FUNCTION + "toggle",
				PREFIX_FUNCTION + "setthrottle" + NAME_SEPARATOR + "0-100",
				PREFIX_FUNCTION + "setauto" + NAME_SEPARATOR + "0/1"
		};
	}

	@Override
	public String provideRORValue(String name) {
		if((PREFIX_VALUE + "running").equals(name))  return "" + (running ? 1 : 0);
		if((PREFIX_VALUE + "throttle").equals(name)) return "" + throttle;
		if((PREFIX_VALUE + "rpm").equals(name))      return "" + Math.round(shaftRpm);
		if((PREFIX_VALUE + "power").equals(name))    return "" + power;
		if((PREFIX_VALUE + "output").equals(name))   return "" + lastProduction;
		if((PREFIX_VALUE + "fuel").equals(name))     return "" + tanks[1].getFill();
		if((PREFIX_VALUE + "lube").equals(name))     return "" + tanks[0].getFill();
		if((PREFIX_VALUE + "temp").equals(name))     return "" + Math.round(temperature);
		if((PREFIX_VALUE + "redstone").equals(name)) return "" + (AddonRedstoneHelper.isPowered(worldObj, xCoord, yCoord, zCoord, getPorts()) ? 1 : 0);
		return null;
	}

	@Override
	public String runRORFunction(String name, String[] params) {
		Boolean target = AddonRedstoneHelper.parseToggleOrSet(name, params, this.running, PREFIX_FUNCTION);
		if(target != null) {
			trySetRunning(target.booleanValue());
			return null;
		}
		if((PREFIX_FUNCTION + "setthrottle").equals(name) && params.length > 0) {
			setThrottle(IRORInteractive.parseInt(params[0], 0, 100));
			return null;
		}
		if((PREFIX_FUNCTION + "setauto").equals(name) && params.length > 0) {
			this.autoThrottle = IRORInteractive.parseBool(params[0]);
			this.markDirty();
			return null;
		}
		return null;
	}

	@Override
	public AxisAlignedBB getRenderBoundingBox() {
		return AxisAlignedBB.getBoundingBox(xCoord - 10, yCoord - 1, zCoord - 10, xCoord + 11, yCoord + 6, zCoord + 11);
	}
}
