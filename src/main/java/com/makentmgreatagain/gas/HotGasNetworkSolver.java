package com.makentmgreatagain.gas;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

import com.hbm.blocks.BlockDummyable;
import com.makentmgreatagain.api.IExhaustGasSource;
import com.makentmgreatagain.blocks.BlockHotGasDuct;
import com.makentmgreatagain.config.GlobalConfig;
import com.makentmgreatagain.tileentity.TileEntityExhaustTreatmentUnit;
import com.makentmgreatagain.tileentity.TileEntityHeatRecoverySteamGenerator;
import com.makentmgreatagain.tileentity.TileEntityHotGasDuct;

import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 5×5 热气管网可压缩流与余热锅炉耦合求解器。
 *
 * <p>严格遵循《热气管网与燃气轮机的新机制》物理规范：</p>
 * <ul>
 *   <li>单节管道净宽 4.5 m、截面积 A = 20.25 m²、水力直径 Dh = 4.5 m、容积 V = 101.25 m³、节点间距 L = 5 m；</li>
 *   <li>每个节点保存气体质量 m (kg) 与内能 U (J)，按烟气理想气体常数 R = 287、cp = 1,100、cv = 813 J/(kg·K) 反算 T、p、ρ；</li>
 *   <li>每个游戏 tick（0.05 s）分 25 个内部子步（2 ms）半隐式求解端口动量方程、质量守恒与上游比焓输运；</li>
 *   <li>全局阻力倍率 κ 统一缩放摩阻 f = 0.020 与管件局部阻力（直管 0、弯头 0.30、三/四通 0.12、锅炉换热段 ζ_HX = 2.11、排气口 1.00）；</li>
 *   <li>燃机按实际出口表压执行 3.0 kPa 满供气 / 3.0~6.0 kPa 线性降流 / ≥6.0 kPa 截止供气；</li>
 *   <li>锅炉按「热端入口腔 → 换热段 (ζ_HX) → 冷端出口腔 → 冷端管道或直接大气排气 (ζ_out=1.00)」串联建模，并同步更新锅体暖机与 1:10 产汽。</li>
 * </ul>
 */
public final class HotGasNetworkSolver {

	/* ========================== 物理常数 ========================== */

	public static final double P_AMB = 101_325.0D;
	public static final double T_AMB_C = 20.0D;
	public static final double T_AMB_K = 273.15D + T_AMB_C;
	public static final double R_GAS = 287.0D;
	public static final double CP = 1100.0D;
	public static final double CV = CP - R_GAS;
	public static final double GAMMA = CP / CV;
	private static final double CRIT_PRESSURE_RATIO = Math.pow(2.0D / (GAMMA + 1.0D), GAMMA / (GAMMA - 1.0D));
	private static final double GAMMA_FLUX_FACTOR = 2.0D * GAMMA / (GAMMA - 1.0D);
	private static final double GAMMA_EXP_1 = 2.0D / GAMMA;
	private static final double GAMMA_EXP_2 = (GAMMA + 1.0D) / GAMMA;
	private static final double CRIT_FLUX_COEFF = Math.sqrt(GAMMA_FLUX_FACTOR
			* (Math.pow(CRIT_PRESSURE_RATIO, GAMMA_EXP_1) - Math.pow(CRIT_PRESSURE_RATIO, GAMMA_EXP_2)));

	public static final double CELL_LEN = 5.0D;
	public static final double CELL_DIAM = 4.5D;
	public static final double CELL_AREA = 20.25D;
	public static final double CELL_VOL = 101.25D;

	/** 密封直管段极低沿程摩阻（整体密封基本不削减气压），90° 弯头单次约削减 2% 压强 */
	public static final double DARCY_F = 0.002D;
	public static final double ZETA_STRAIGHT = 0.0D;
	public static final double ZETA_ELBOW = 0.052D;
	public static final double ZETA_JUNCTION = 0.03D;
	public static final double ZETA_OUTLET = 1.00D;

	public static final double AMBIENT_RHO = P_AMB / (R_GAS * T_AMB_K);
	public static final double AMBIENT_MASS = AMBIENT_RHO * CELL_VOL;
	public static final double AMBIENT_ENERGY = AMBIENT_MASS * CV * T_AMB_K;

	/** 锅炉物性常数（锅体最高温度 650 °C，160 °C 起汽、260 °C 满产汽） */
	public static final double HRSG_TARGET_OUTLET_C = 110.0D;
	public static final double HRSG_BODY_MAX_TEMP_C = 650.0D;
	public static final double HRSG_BODY_CAP_J_PER_K = 16_340_000.0D;
	public static final double HRSG_BODY_HEAT_TAU_S = 8.0D;
	public static final double HRSG_BODY_COOL_TAU_S = 90.0D;
	public static final double HRSG_STEAM_START_C = 160.0D;
	public static final double HRSG_STEAM_SPAN_K = 100.0D;
	public static final double HRSG_KH_TU_PER_J = 0.122394825D;
	public static final double HRSG_WATER_TU_PER_MB = 220.0D;
	public static final double HRSG_J_PER_MB_WATER = HRSG_WATER_TU_PER_MB / HRSG_KH_TU_PER_J;

	/** 5×5 钢制内衬管道壁面热惯性与轴向导热常数（运行绝热，停机无流时降温速度提升 2 倍至 3×） */
	public static final double DUCT_WALL_CAP_J_PER_K = 1_200_000.0D;
	public static final double DUCT_GW_UA_BASE = 25_000.0D;
	public static final double DUCT_GW_UA_FLOW = 420_000.0D;
	public static final double DUCT_WALL_CONDUCTION_W_PER_K = 24_000.0D;
	public static final double DUCT_IDLE_COOL_TAU_S = 16.0D;

	public static final double TICK_DT = 0.05D;
	public static final int SUBSTEPS = 25;
	public static final double SUB_DT = TICK_DT / SUBSTEPS;

	private static final int MAX_GRAPH_NODES = 512;
	private static final double MIN_TEMP_K = 200.0D;
	private static final double MAX_TEMP_K = 5000.0D;
	private static final double MIN_MASS_KG = 1.0D;

	private static final ForgeDirection[] ALL_DIRS = new ForgeDirection[] {
		ForgeDirection.NORTH, ForgeDirection.SOUTH, ForgeDirection.EAST,
		ForgeDirection.WEST, ForgeDirection.UP, ForgeDirection.DOWN
	};

	private HotGasNetworkSolver() {
	}

	/* ========================== 基础状态换算工具 ========================== */

	public static double tempK(double massKg, double energyJ) {
		double m = Math.max(MIN_MASS_KG, massKg);
		double t = energyJ / (m * CV);
		if(Double.isNaN(t) || Double.isInfinite(t)) return T_AMB_K;
		return Math.max(MIN_TEMP_K, Math.min(MAX_TEMP_K, t));
	}

	public static double tempC(double massKg, double energyJ) {
		return tempK(massKg, energyJ) - 273.15D;
	}

	public static double pressurePa(double massKg, double energyJ) {
		double m = Math.max(MIN_MASS_KG, massKg);
		double tK = tempK(m, energyJ);
		return m * R_GAS * tK / CELL_VOL;
	}

	public static double gaugePressureKPa(double massKg, double energyJ) {
		return (pressurePa(massKg, energyJ) - P_AMB) / 1000.0D;
	}

	public static double density(double massKg) {
		return Math.max(MIN_MASS_KG, massKg) / CELL_VOL;
	}

	/**
	 * 第 3 页可压缩流单位面积通量 Φ（kg/(m²·s)）：
	 * z = max(p_d/p_u, r_crit)，Φ = (p_u / sqrt(R T_u)) * sqrt((2γ/(γ-1)) * (z^(2/γ) - z^((γ+1)/γ)))。
	 */
	private static double unitMassFlux(double pUp, double pDown, double tUpK) {
		if(pUp <= 1.0D || tUpK <= 1.0D || pDown >= pUp) return 0.0D;
		double z = Math.max(pDown / pUp, CRIT_PRESSURE_RATIO);
		if(z >= 1.0D) return 0.0D;
		double diff = Math.pow(z, GAMMA_EXP_1) - Math.pow(z, GAMMA_EXP_2);
		if(diff <= 0.0D) return 0.0D;
		return (pUp / Math.sqrt(R_GAS * tUpK)) * Math.sqrt(GAMMA_FLUX_FACTOR * diff);
	}

	/**
	 * 第 3 页可压缩管段稳态质量流量 |F| = min(A Φ / sqrt(K), A Φ_*)；
	 * 当 |Δp| < δ = min(25 Pa, p_u/2) 时，取压差 δ 处的非阻塞项按 |Δp|/δ 线性平滑，仍受临界通量约束。
	 */
	public static double computeCompressibleFlowMag(double pUp, double pDown, double tUpK, double area, double kLoss) {
		double dp = pUp - pDown;
		if(dp <= 0.0D || pUp <= 1.0D || tUpK <= 1.0D || area <= 0.0D || kLoss <= 0.0D) return 0.0D;
		double delta = Math.min(25.0D, 0.5D * pUp);
		double invSqrtK = 1.0D / Math.sqrt(kLoss);
		double rawFlow;
		if(dp < delta) {
			double phiDelta = unitMassFlux(pUp, pUp - delta, tUpK);
			rawFlow = (area * phiDelta * invSqrtK) * (dp / delta);
		} else {
			double phi = unitMassFlux(pUp, pDown, tUpK);
			rawFlow = area * phi * invSqrtK;
		}
		double chokedFlow = area * (pUp / Math.sqrt(R_GAS * tUpK)) * CRIT_FLUX_COEFF;
		return Math.min(rawFlow, chokedFlow);
	}

	/** 计算单节管道的局部阻力系数 ζ（直管 0、90° 弯头 0.30、三通及以上 0.12）。 */
	public static double nodeLocalZeta(int openMask) {
		int bits = Integer.bitCount(openMask);
		if(bits >= 3) return ZETA_JUNCTION;
		if(bits == 2) {
			if(openMask == (TileEntityHotGasDuct.BIT_N | TileEntityHotGasDuct.BIT_S)
					|| openMask == (TileEntityHotGasDuct.BIT_E | TileEntityHotGasDuct.BIT_W)
					|| openMask == (TileEntityHotGasDuct.BIT_U | TileEntityHotGasDuct.BIT_D)) {
				return ZETA_STRAIGHT;
			}
			return ZETA_ELBOW;
		}
		return ZETA_STRAIGHT;
	}

	public static int dirIndex(ForgeDirection dir) {
		switch(dir) {
		case NORTH: return 0;
		case SOUTH: return 1;
		case EAST:  return 2;
		case WEST:  return 3;
		case UP:    return 4;
		case DOWN:  return 5;
		default:    return -1;
		}
	}

	/** 未加载区块边界的未知遮挡/开口率哨兵值（严禁把未加载区块误判为畅通空气） */
	public static final double OPEN_FRACTION_UNKNOWN = -1.0D;

	/**
	 * 评估世界坐标 (bx, by, bz) 处方块对烟气通流的遮挡权重（0.0=空气/无碰撞，1.0=完整实心/玻璃，半砖等按碰撞体积占比）；
	 * 若目标坐标位于未加载区块，返回 {@link #OPEN_FRACTION_UNKNOWN} 且绝不触发区块加载。
	 */
	public static double measureBlockObstructionIfLoaded(World world, int bx, int by, int bz) {
		if(world == null) return OPEN_FRACTION_UNKNOWN;
		if(by < 0 || by > 255) return 0.0D;
		if(!world.blockExists(bx, by, bz)) return OPEN_FRACTION_UNKNOWN;
		Block blk = world.getBlock(bx, by, bz);
		if(blk == null || blk.isAir(world, bx, by, bz) || blk instanceof BlockHotGasDuct) return 0.0D;
		if(blk.isOpaqueCube()) return 1.0D;
		AxisAlignedBB bb = blk.getCollisionBoundingBoxFromPool(world, bx, by, bz);
		if(bb == null) return 0.0D;
		double vol = Math.max(0.0D, bb.maxX - bb.minX)
				* Math.max(0.0D, bb.maxY - bb.minY)
				* Math.max(0.0D, bb.maxZ - bb.minZ);
		if(vol <= 0.01D) return 0.0D;
		return Math.max(0.25D, Math.min(1.0D, vol));
	}

	/**
	 * 评估世界坐标 (bx, by, bz) 处方块对烟气通流的遮挡权重（兼容旧调用；未加载区块返回 0.0）。
	 */
	public static double measureBlockObstruction(World world, int bx, int by, int bz) {
		double obs = measureBlockObstructionIfLoaded(world, bx, by, bz);
		return obs < 0.0D ? 0.0D : obs;
	}

	/**
	 * 扫描垂直于 face、以 (cx, cy, cz) 为中心的 3×3 净开口截面，返回可通流比例 φ ∈ [0.0, 1.0]；
	 * 若 9 格中任意一格位于未加载区块，立即返回 {@link #OPEN_FRACTION_UNKNOWN}（不强制加载相邻区块）。
	 */
	public static double measureFaceOpenFractionIfLoaded(World world, int cx, int cy, int cz, ForgeDirection face) {
		if(world == null || face == null || face == ForgeDirection.UNKNOWN) return OPEN_FRACTION_UNKNOWN;
		int u1x, u1y, u1z, u2x, u2y, u2z;
		if(face.offsetY != 0) {
			u1x = 1; u1y = 0; u1z = 0;
			u2x = 0; u2y = 0; u2z = 1;
		} else {
			ForgeDirection side = face.getRotation(ForgeDirection.UP);
			u1x = side.offsetX; u1y = 0; u1z = side.offsetZ;
			u2x = 0; u2y = 1; u2z = 0;
		}
		double blocked = 0.0D;
		for(int a = -1; a <= 1; a++) {
			for(int b = -1; b <= 1; b++) {
				double obs = measureBlockObstructionIfLoaded(world,
						cx + u1x * a + u2x * b,
						cy + u1y * a + u2y * b,
						cz + u1z * a + u2z * b);
				if(obs < 0.0D) {
					return OPEN_FRACTION_UNKNOWN;
				}
				blocked += obs;
			}
		}
		return Math.max(0.0D, Math.min(1.0D, 1.0D - blocked / 9.0D));
	}

	/**
	 * 兼容旧签名：扫描垂直于 face、以 (cx, cy, cz) 为中心的 3×3 净开口截面。
	 * 若任意采样格未加载，返回 {@link #OPEN_FRACTION_UNKNOWN}，调用方应沿用最近有效值或暂停结算。
	 */
	public static double measureFaceOpenFraction(World world, int cx, int cy, int cz, ForgeDirection face) {
		return measureFaceOpenFractionIfLoaded(world, cx, cy, cz, face);
	}

	/* ========================== 内部图数据结构 ========================== */

	private static final class GasNode {
		double m;
		double u;
		double tK;
		double pPa;
		double rho;
		double dm;
		double du;
		double wallTempK;
		double dWallTempK;
		double stepPeakFlow;
		double throughputSum;
		double inFlowSum;
		double outFlowSum;

		// 回写宿主引用（四选一）
		TileEntityHotGasDuct duct;
		TileEntityHeatRecoverySteamGenerator hrsg;
		boolean hrsgIsOutlet;
		TileEntityExhaustTreatmentUnit scrubber;
		boolean scrubberIsOutlet;

		void initFrom(double massKg, double energyJ, double wallC) {
			this.m = (massKg > MIN_MASS_KG && !Double.isNaN(massKg)) ? massKg : AMBIENT_MASS;
			this.u = (energyJ > 1000.0D && !Double.isNaN(energyJ)) ? energyJ : AMBIENT_ENERGY;
			double wk = (Double.isNaN(wallC) ? T_AMB_C : wallC) + 273.15D;
			this.wallTempK = Math.max(MIN_TEMP_K, Math.min(MAX_TEMP_K, wk));
			refreshState();
		}

		void refreshState() {
			if(Double.isNaN(m) || Double.isInfinite(m) || m < MIN_MASS_KG) m = MIN_MASS_KG;
			tK = u / (m * CV);
			if(Double.isNaN(tK) || Double.isInfinite(tK)) tK = T_AMB_K;
			if(tK < MIN_TEMP_K) { tK = MIN_TEMP_K; u = m * CV * tK; }
			else if(tK > MAX_TEMP_K) { tK = MAX_TEMP_K; u = m * CV * tK; }
			rho = m / CELL_VOL;
			pPa = m * R_GAS * tK / CELL_VOL;
		}
	}

	private static final int EDGE_PIPE = 0;
	private static final int EDGE_HX = 1;
	private static final int EDGE_ATM = 2;
	private static final int EDGE_SCRUB = 3;

	private static final class GasEdge {
		final int type;
		final GasNode a;
		final GasNode b; // null 表示大气节点
		final double kLoss;
		final double length;
		final double openFrac;
		double flow;
		double flowAvgSum;

		// 回写索引
		TileEntityHotGasDuct ductA;
		int dirIdxA = -1;
		TileEntityHotGasDuct ductB;
		int dirIdxB = -1;
		TileEntityHeatRecoverySteamGenerator hrsgRef;
		TileEntityExhaustTreatmentUnit scrubRef;

		GasEdge(int type, GasNode a, GasNode b, double kLoss, double length, double initFlow, double openFrac) {
			this.type = type;
			this.a = a;
			this.b = b;
			this.kLoss = Math.max(1e-4D, kLoss);
			this.length = length;
			this.openFrac = Math.max(0.0D, Math.min(1.0D, openFrac));
			this.flow = Double.isNaN(initFlow) ? 0.0D : initFlow;
		}
	}

	private static final class SourceLink {
		final IExhaustGasSource source;
		final int portX, portY, portZ;
		final ForgeDirection outDir;
		final GasNode target;
		final double maxMassFlow;
		final double tempK;
		final double ratedBackpressurePa;
		final double cutoffBackpressurePa;
		final TileEntityHotGasDuct targetDuct;
		final int targetDuctDirIdx;
		final TileEntityHeatRecoverySteamGenerator targetHrsg;
		final TileEntityExhaustTreatmentUnit targetScrub;
		double flowAvgSum;
		double gaugePaSum;

		SourceLink(IExhaustGasSource source, int px, int py, int pz, ForgeDirection outDir,
				GasNode target, TileEntityHotGasDuct targetDuct, int targetDuctDirIdx,
				TileEntityHeatRecoverySteamGenerator targetHrsg, TileEntityExhaustTreatmentUnit targetScrub) {
			this.source = source;
			this.portX = px;
			this.portY = py;
			this.portZ = pz;
			this.outDir = outDir;
			this.target = target;
			this.maxMassFlow = Math.max(0.0D, source.getExhaustSupplyMaxMassFlowKgS(px, py, pz, outDir));
			this.tempK = Math.max(MIN_TEMP_K, source.getExhaustSupplyTempC(px, py, pz, outDir) + 273.15D);
			double pRated = Math.max(100.0D, source.getExhaustRatedBackpressurePa());
			double pCutoff = Math.max(pRated + 100.0D, source.getExhaustCutoffBackpressurePa());
			this.ratedBackpressurePa = pRated;
			this.cutoffBackpressurePa = pCutoff;
			this.targetDuct = targetDuct;
			this.targetDuctDirIdx = targetDuctDirIdx;
			this.targetHrsg = targetHrsg;
			this.targetScrub = targetScrub;
		}
	}

	private static final class ScrubSimState {
		final TileEntityExhaustTreatmentUnit te;
		final GasNode inletNode;
		final GasNode outletNode;
		final boolean activeScrub;
		boolean hasOutletDuct;

		ScrubSimState(TileEntityExhaustTreatmentUnit te, GasNode in, GasNode out) {
			this.te = te;
			this.inletNode = in;
			this.outletNode = out;
			this.activeScrub = te.canScrubActively();
		}
	}

	private static final class HrsgSimState {
		final TileEntityHeatRecoverySteamGenerator te;
		final GasNode inletNode;
		final GasNode outletNode;
		double bodyTempC;
		double waterBudgetMb;
		double steamSpaceBudgetMb;
		double waterUsedTickMb;
		double steamMadeTickMb;
		double qAvailSum;
		double qBodySum;
		double qSteamSum;
		double tailTempCSum;
		int tailTempSamples;
		boolean hasColdDuct;

		HrsgSimState(TileEntityHeatRecoverySteamGenerator te, GasNode in, GasNode out) {
			this.te = te;
			this.inletNode = in;
			this.outletNode = out;
			this.bodyTempC = Math.max(T_AMB_C, te.bodyTempC);
			this.waterBudgetMb = te.tanks[0].getFill();
			this.steamSpaceBudgetMb = Math.max(0, te.tanks[1].getMaxFill() - te.tanks[1].getFill());
		}
	}

	/* ========================== 拓扑发现与单 tick 求解入口 ========================== */

	private static TileEntity resolveCoreTile(World world, int bx, int by, int bz) {
		if(world == null || !world.blockExists(bx, by, bz)) return null;
		TileEntity te = world.getTileEntity(bx, by, bz);
		if(te instanceof TileEntityHotGasDuct || te instanceof TileEntityHeatRecoverySteamGenerator
				|| te instanceof TileEntityExhaustTreatmentUnit || te instanceof IExhaustGasSource) {
			return te;
		}
		Block blk = world.getBlock(bx, by, bz);
		if(blk instanceof BlockDummyable) {
			int[] core = ((BlockDummyable) blk).findCore(world, bx, by, bz);
			if(core != null && world.blockExists(core[0], core[1], core[2])) {
				return world.getTileEntity(core[0], core[1], core[2]);
			}
		}
		return null;
	}

	public static void stepNetworkIfNeeded(TileEntity seed) {
		if(seed == null || seed.getWorldObj() == null || seed.getWorldObj().isRemote) return;
		World world = seed.getWorldObj();
		long now = world.getTotalWorldTime();

		if(seed instanceof TileEntityHotGasDuct) {
			if(((TileEntityHotGasDuct) seed).lastGasSimTick == now) return;
		} else if(seed instanceof TileEntityHeatRecoverySteamGenerator) {
			if(((TileEntityHeatRecoverySteamGenerator) seed).lastGasSimTick == now) return;
		} else if(seed instanceof TileEntityExhaustTreatmentUnit) {
			if(((TileEntityExhaustTreatmentUnit) seed).lastGasSimTick == now) return;
		} else {
			return;
		}

		// 1. BFS 发现整个连通热气网络（全部管道 + 全部串并联余热锅炉 + 全部尾气处理装置）
		List<TileEntityHotGasDuct> ducts = new ArrayList<TileEntityHotGasDuct>();
		List<TileEntityHeatRecoverySteamGenerator> hrsgs = new ArrayList<TileEntityHeatRecoverySteamGenerator>();
		List<TileEntityExhaustTreatmentUnit> scrubbers = new ArrayList<TileEntityExhaustTreatmentUnit>();
		Set<TileEntity> visited = new HashSet<TileEntity>();
		Queue<TileEntity> queue = new ArrayDeque<TileEntity>();

		visited.add(seed);
		queue.add(seed);

		while(!queue.isEmpty() && visited.size() < MAX_GRAPH_NODES) {
			TileEntity cur = queue.poll();
			if(cur instanceof TileEntityHotGasDuct) {
				TileEntityHotGasDuct d = (TileEntityHotGasDuct) cur;
				ducts.add(d);
				d.connMask = d.computeConnectionMask();

				for(int i = 0; i < ALL_DIRS.length; i++) {
					ForgeDirection dir = ALL_DIRS[i];
					TileEntityHotGasDuct nbDuct = d.findNeighborDuct(dir);
					if(nbDuct != null) {
						if(visited.add(nbDuct)) queue.add(nbDuct);
						continue;
					}
					int adjX = d.xCoord + dir.offsetX * 3;
					int adjY = d.yCoord + 2 + dir.offsetY * 3;
					int adjZ = d.zCoord + dir.offsetZ * 3;
					TileEntity adj = resolveCoreTile(world, adjX, adjY, adjZ);
					if(adj instanceof TileEntityHeatRecoverySteamGenerator && !adj.isInvalid()) {
						TileEntityHeatRecoverySteamGenerator h = (TileEntityHeatRecoverySteamGenerator) adj;
						if(h.isExhaustGasInletAt(adjX, adjY, adjZ, dir)
								|| h.isExhaustGasOutletAt(adjX, adjY, adjZ, dir.getOpposite())) {
							if(visited.add(h)) queue.add(h);
						}
					} else if(adj instanceof TileEntityExhaustTreatmentUnit && !adj.isInvalid()) {
						TileEntityExhaustTreatmentUnit s = (TileEntityExhaustTreatmentUnit) adj;
						if(s.isExhaustGasInletAt(adjX, adjY, adjZ, dir)
								|| s.isExhaustGasOutletAt(adjX, adjY, adjZ, dir.getOpposite())) {
							if(visited.add(s)) queue.add(s);
						}
					}
				}
			} else if(cur instanceof TileEntityHeatRecoverySteamGenerator) {
				TileEntityHeatRecoverySteamGenerator h = (TileEntityHeatRecoverySteamGenerator) cur;
				hrsgs.add(h);
				ForgeDirection fdir = h.getFlowDirection();
				if(fdir != ForgeDirection.UNKNOWN) {
					// 热端外侧一格（z=-10）
					TileEntity hotAdj = resolveCoreTile(world, h.xCoord - fdir.offsetX * 10, h.yCoord + 2, h.zCoord - fdir.offsetZ * 10);
					if((hotAdj instanceof TileEntityHotGasDuct || hotAdj instanceof TileEntityHeatRecoverySteamGenerator
							|| hotAdj instanceof TileEntityExhaustTreatmentUnit) && !hotAdj.isInvalid()) {
						if(visited.add(hotAdj)) queue.add(hotAdj);
					}
					// 冷端外侧一格（z=+11）
					TileEntity coldAdj = resolveCoreTile(world, h.xCoord + fdir.offsetX * 11, h.yCoord + 2, h.zCoord + fdir.offsetZ * 11);
					if((coldAdj instanceof TileEntityHotGasDuct || coldAdj instanceof TileEntityHeatRecoverySteamGenerator
							|| coldAdj instanceof TileEntityExhaustTreatmentUnit) && !coldAdj.isInvalid()) {
						if(visited.add(coldAdj)) queue.add(coldAdj);
					}
				}
			} else if(cur instanceof TileEntityExhaustTreatmentUnit) {
				TileEntityExhaustTreatmentUnit s = (TileEntityExhaustTreatmentUnit) cur;
				scrubbers.add(s);
				ForgeDirection fdir = s.getFlowDirection();
				if(fdir != ForgeDirection.UNKNOWN) {
					// 入口外侧一格（z=-6）
					TileEntity inAdj = resolveCoreTile(world, s.xCoord - fdir.offsetX * 6, s.yCoord + 2, s.zCoord - fdir.offsetZ * 6);
					if((inAdj instanceof TileEntityHotGasDuct || inAdj instanceof TileEntityHeatRecoverySteamGenerator
							|| inAdj instanceof TileEntityExhaustTreatmentUnit) && !inAdj.isInvalid()) {
						if(visited.add(inAdj)) queue.add(inAdj);
					}
					// 净化排口外侧一格（z=+7）
					TileEntity outAdj = resolveCoreTile(world, s.xCoord + fdir.offsetX * 7, s.yCoord + 2, s.zCoord + fdir.offsetZ * 7);
					if((outAdj instanceof TileEntityHotGasDuct || outAdj instanceof TileEntityHeatRecoverySteamGenerator
							|| outAdj instanceof TileEntityExhaustTreatmentUnit) && !outAdj.isInvalid()) {
						if(visited.add(outAdj)) queue.add(outAdj);
					}
				}
			}
		}

		// 标记本 tick 已求解，防止网络内其它 TE 重复迭代
		for(TileEntityHotGasDuct d : ducts) d.lastGasSimTick = now;
		for(TileEntityHeatRecoverySteamGenerator h : hrsgs) h.lastGasSimTick = now;
		for(TileEntityExhaustTreatmentUnit s : scrubbers) s.lastGasSimTick = now;

		// 2. 构建计算节点
		double kappa = Math.max(0.25D, Math.min(4.00D, GlobalConfig.hotGasResistanceKappa));
		double zetaHx = Math.max(0.10D, GlobalConfig.hotGasHrsgZetaHx);

		List<GasNode> allNodes = new ArrayList<GasNode>(ducts.size() + (hrsgs.size() + scrubbers.size()) * 2);
		Map<TileEntityHotGasDuct, GasNode> ductNodes = new HashMap<TileEntityHotGasDuct, GasNode>(ducts.size() * 2);
		Map<TileEntityHeatRecoverySteamGenerator, HrsgSimState> hrsgStates =
				new HashMap<TileEntityHeatRecoverySteamGenerator, HrsgSimState>(hrsgs.size() * 2);
		Map<TileEntityExhaustTreatmentUnit, ScrubSimState> scrubStates =
				new HashMap<TileEntityExhaustTreatmentUnit, ScrubSimState>(scrubbers.size() * 2);

		for(TileEntityHotGasDuct d : ducts) {
			GasNode n = new GasNode();
			n.duct = d;
			n.initFrom(d.gasMassKg, d.gasEnergyJ, d.wallTempC);
			allNodes.add(n);
			ductNodes.put(d, n);
		}
		for(TileEntityHeatRecoverySteamGenerator h : hrsgs) {
			GasNode inNode = new GasNode();
			inNode.hrsg = h;
			inNode.hrsgIsOutlet = false;
			inNode.initFrom(h.inletMassKg, h.inletEnergyJ, T_AMB_C);
			allNodes.add(inNode);

			GasNode outNode = new GasNode();
			outNode.hrsg = h;
			outNode.hrsgIsOutlet = true;
			outNode.initFrom(h.outletMassKg, h.outletEnergyJ, T_AMB_C);
			allNodes.add(outNode);

			hrsgStates.put(h, new HrsgSimState(h, inNode, outNode));
		}
		for(TileEntityExhaustTreatmentUnit s : scrubbers) {
			GasNode inNode = new GasNode();
			inNode.scrubber = s;
			inNode.scrubberIsOutlet = false;
			inNode.initFrom(s.inletMassKg, s.inletEnergyJ, T_AMB_C);
			allNodes.add(inNode);

			GasNode outNode = new GasNode();
			outNode.scrubber = s;
			outNode.scrubberIsOutlet = true;
			outNode.initFrom(s.outletMassKg, s.outletEnergyJ, T_AMB_C);
			allNodes.add(outNode);

			scrubStates.put(s, new ScrubSimState(s, inNode, outNode));
		}

		// 3. 构建有向边与边界气源/大气排气边
		List<GasEdge> edges = new ArrayList<GasEdge>(allNodes.size() * 2);
		List<SourceLink> sources = new ArrayList<SourceLink>();
		Set<String> addedDuctPairs = new HashSet<String>();
		Set<TileEntityHeatRecoverySteamGenerator> hrsgHotConnected = new HashSet<TileEntityHeatRecoverySteamGenerator>();
		Set<TileEntityExhaustTreatmentUnit> scrubInConnected = new HashSet<TileEntityExhaustTreatmentUnit>();
		Set<IExhaustGasSource> uniqueExternalSources = new HashSet<IExhaustGasSource>();

		// 3a) 遍历所有管道的 6 个方向
		for(TileEntityHotGasDuct d : ducts) {
			d.refreshOpenAreaFraction();
		}
		for(TileEntityHotGasDuct d : ducts) {
			GasNode nA = ductNodes.get(d);
			int openMask = d.getEffectiveOpenMask();
			double zetaA = nodeLocalZeta(openMask);
			double openA = d.openAreaFraction;

			for(int di = 0; di < ALL_DIRS.length; di++) {
				ForgeDirection dir = ALL_DIRS[di];
				int bit = TileEntityHotGasDuct.bitForDir(dir);
				boolean faceOpen = (openMask & bit) != 0;
				if(!faceOpen) {
					d.portFlowKgS[di] = 0.0D;
					continue;
				}

				// 相邻管道
				TileEntityHotGasDuct nb = d.findNeighborDuct(dir);
				if(nb != null && ductNodes.containsKey(nb)) {
					d.mouthBoundaryUnknown[di] = false;
					d.lastValidMouthOpenFrac[di] = -1.0F;
					String key = (d.xCoord < nb.xCoord || (d.xCoord == nb.xCoord && (d.yCoord < nb.yCoord || (d.yCoord == nb.yCoord && d.zCoord < nb.zCoord))))
							? (d.xCoord + "," + d.yCoord + "," + d.zCoord + ":" + di)
							: (nb.xCoord + "," + nb.yCoord + "," + nb.zCoord + ":" + dirIndex(dir.getOpposite()));
					if(addedDuctPairs.add(key)) {
						GasNode nB = ductNodes.get(nb);
						int oppIdx = dirIndex(dir.getOpposite());
						double zetaB = nodeLocalZeta(nb.getEffectiveOpenMask());
						double k = kappa * (DARCY_F * (CELL_LEN / CELL_DIAM) + 0.5D * zetaA + 0.5D * zetaB);
						double initF = 0.5D * (d.portFlowKgS[di] - nb.portFlowKgS[oppIdx]);
						double edgeOpen = Math.min(openA, nb.openAreaFraction);
						GasEdge e = new GasEdge(EDGE_PIPE, nA, nB, k, CELL_LEN, initF, edgeOpen);
						e.ductA = d;
						e.dirIdxA = di;
						e.ductB = nb;
						e.dirIdxB = oppIdx;
						edges.add(e);
					}
					continue;
				}

				int adjX = d.xCoord + dir.offsetX * 3;
				int adjY = d.yCoord + 2 + dir.offsetY * 3;
				int adjZ = d.zCoord + dir.offsetZ * 3;
				TileEntity adj = resolveCoreTile(world, adjX, adjY, adjZ);

				// 对接余热锅炉（热端入口或冷端出口）
				if(adj instanceof TileEntityHeatRecoverySteamGenerator && hrsgStates.containsKey(adj)) {
					TileEntityHeatRecoverySteamGenerator h = (TileEntityHeatRecoverySteamGenerator) adj;
					HrsgSimState hs = hrsgStates.get(h);
					if(h.isExhaustGasInletAt(adjX, adjY, adjZ, dir)) {
						// 管道 -> 锅炉热端入口腔（含 1 节标准直管摩阻，保证 2 节 10m 管道精确贡献 0.051 kPa）
						d.mouthBoundaryUnknown[di] = false;
						d.lastValidMouthOpenFrac[di] = -1.0F;
						double k = kappa * (DARCY_F * (CELL_LEN / CELL_DIAM) + 0.5D * zetaA);
						GasEdge e = new GasEdge(EDGE_PIPE, nA, hs.inletNode, k, CELL_LEN, d.portFlowKgS[di], openA);
						e.ductA = d;
						e.dirIdxA = di;
						e.hrsgRef = h;
						edges.add(e);
						hrsgHotConnected.add(h);
						continue;
					}
					if(h.isExhaustGasOutletAt(adjX, adjY, adjZ, dir.getOpposite())) {
						// 锅炉冷端出口腔 -> 冷端管道
						d.mouthBoundaryUnknown[di] = false;
						d.lastValidMouthOpenFrac[di] = -1.0F;
						double k = kappa * (DARCY_F * (CELL_LEN / CELL_DIAM) + 0.5D * zetaA);
						GasEdge e = new GasEdge(EDGE_PIPE, hs.outletNode, nA, k, CELL_LEN, -d.portFlowKgS[di], openA);
						e.ductB = d;
						e.dirIdxB = di;
						e.hrsgRef = h;
						edges.add(e);
						hs.hasColdDuct = true;
						continue;
					}
				}

				// 对接尾气处理装置（进气口或净化排口）
				if(adj instanceof TileEntityExhaustTreatmentUnit && scrubStates.containsKey(adj)) {
					TileEntityExhaustTreatmentUnit s = (TileEntityExhaustTreatmentUnit) adj;
					ScrubSimState ss = scrubStates.get(s);
					if(s.isExhaustGasInletAt(adjX, adjY, adjZ, dir)) {
						d.mouthBoundaryUnknown[di] = false;
						d.lastValidMouthOpenFrac[di] = -1.0F;
						double k = kappa * (DARCY_F * (CELL_LEN / CELL_DIAM) + 0.5D * zetaA);
						GasEdge e = new GasEdge(EDGE_PIPE, nA, ss.inletNode, k, CELL_LEN, d.portFlowKgS[di], openA);
						e.ductA = d;
						e.dirIdxA = di;
						e.scrubRef = s;
						edges.add(e);
						scrubInConnected.add(s);
						continue;
					}
					if(s.isExhaustGasOutletAt(adjX, adjY, adjZ, dir.getOpposite())) {
						d.mouthBoundaryUnknown[di] = false;
						d.lastValidMouthOpenFrac[di] = -1.0F;
						double k = kappa * (DARCY_F * (CELL_LEN / CELL_DIAM) + 0.5D * zetaA);
						GasEdge e = new GasEdge(EDGE_PIPE, ss.outletNode, nA, k, CELL_LEN, -d.portFlowKgS[di], openA);
						e.ductB = d;
						e.dirIdxB = di;
						e.scrubRef = s;
						edges.add(e);
						ss.hasOutletDuct = true;
						continue;
					}
				}

				// 对接外部气源（如工业燃气轮机）
				if(adj instanceof IExhaustGasSource && !(adj instanceof TileEntityHotGasDuct)
						&& !(adj instanceof TileEntityHeatRecoverySteamGenerator)
						&& !(adj instanceof TileEntityExhaustTreatmentUnit)) {
					IExhaustGasSource src = (IExhaustGasSource) adj;
					if(src.isExhaustGasOutletAt(adjX, adjY, adjZ, dir.getOpposite())) {
						d.mouthBoundaryUnknown[di] = false;
						d.lastValidMouthOpenFrac[di] = -1.0F;
						sources.add(new SourceLink(src, adjX, adjY, adjZ, dir.getOpposite(), nA, d, di, null, null));
						uniqueExternalSources.add(src);
						continue;
					}
				}

				// 敞开自由末端 -> 大气排气口（口外或相邻管位处于未加载区块时记为未知边界：沿用最近有效值或暂停该端结算）
				int nbCoreX = d.xCoord + dir.offsetX * 5;
				int nbCoreY = d.yCoord + dir.offsetY * 5;
				int nbCoreZ = d.zCoord + dir.offsetZ * 5;
				boolean nbChunkLoaded = (nbCoreY < 0 || nbCoreY > 255) || world.blockExists(nbCoreX, nbCoreY, nbCoreZ);
				double measuredMouth = nbChunkLoaded
						? measureFaceOpenFractionIfLoaded(world, adjX, adjY, adjZ, dir)
						: OPEN_FRACTION_UNKNOWN;
				double mouthOpen;
				if(measuredMouth < 0.0D) {
					d.mouthBoundaryUnknown[di] = true;
					if(d.lastValidMouthOpenFrac[di] >= 0.0F) {
						mouthOpen = d.lastValidMouthOpenFrac[di];
					} else {
						// 原本连着下游设备或尚未测得自由排口，区块未加载时暂停该端大气排放结算
						d.portFlowKgS[di] = 0.0D;
						continue;
					}
				} else {
					d.mouthBoundaryUnknown[di] = false;
					d.lastValidMouthOpenFrac[di] = (float) measuredMouth;
					mouthOpen = measuredMouth;
				}
				double kAtm = kappa * (DARCY_F * (2.5D / CELL_DIAM) + 0.5D * zetaA + ZETA_OUTLET);
				GasEdge e = new GasEdge(EDGE_ATM, nA, null, kAtm, CELL_LEN, d.portFlowKgS[di], Math.min(openA, mouthOpen));
				e.ductA = d;
				e.dirIdxA = di;
				edges.add(e);
			}
		}

		// 3b) 遍历所有余热锅炉：串联 HX 边、直连外部气源/热端大气、冷端直排大气
		for(TileEntityHeatRecoverySteamGenerator h : hrsgs) {
			HrsgSimState hs = hrsgStates.get(h);
			ForgeDirection fdir = h.getFlowDirection();

			// 锅炉换热段边：热端入口腔 -> 冷端出口腔（ζ_HX 以热端入口密度为参考）
			double kHx = kappa * zetaHx;
			GasEdge hxEdge = new GasEdge(EDGE_HX, hs.inletNode, hs.outletNode, kHx, CELL_LEN, h.hxFlowKgS, 1.0D);
			hxEdge.hrsgRef = h;
			edges.add(hxEdge);

			// 若热端未连管道，检查是否直接贴着燃气轮机或敞开向大气
			if(!hrsgHotConnected.contains(h) && fdir != ForgeDirection.UNKNOWN) {
				int srcX = h.xCoord - fdir.offsetX * 10;
				int srcY = h.yCoord + 2;
				int srcZ = h.zCoord - fdir.offsetZ * 10;
				TileEntity adj = resolveCoreTile(world, srcX, srcY, srcZ);
				if(adj instanceof IExhaustGasSource && !(adj instanceof TileEntityHotGasDuct)
						&& !(adj instanceof TileEntityHeatRecoverySteamGenerator)
						&& !(adj instanceof TileEntityExhaustTreatmentUnit)
						&& ((IExhaustGasSource) adj).isExhaustGasOutletAt(srcX, srcY, srcZ, fdir)) {
					IExhaustGasSource src = (IExhaustGasSource) adj;
					sources.add(new SourceLink(src, srcX, srcY, srcZ, fdir, hs.inletNode, null, -1, h, null));
					uniqueExternalSources.add(src);
					hrsgHotConnected.add(h);
				} else if(adj instanceof TileEntityHeatRecoverySteamGenerator && hrsgStates.containsKey(adj)) {
					TileEntityHeatRecoverySteamGenerator prevH = (TileEntityHeatRecoverySteamGenerator) adj;
					if(prevH.isExhaustGasOutletAt(srcX, srcY, srcZ, fdir)) {
						HrsgSimState prevHs = hrsgStates.get(prevH);
						double kDirect = kappa * 0.05D;
						GasEdge e = new GasEdge(EDGE_PIPE, prevHs.outletNode, hs.inletNode, kDirect, CELL_LEN, h.inletFlowKgS, 1.0D);
						e.hrsgRef = h;
						edges.add(e);
						prevHs.hasColdDuct = true;
						hrsgHotConnected.add(h);
					}
				} else if(adj instanceof TileEntityExhaustTreatmentUnit && scrubStates.containsKey(adj)) {
					TileEntityExhaustTreatmentUnit prevS = (TileEntityExhaustTreatmentUnit) adj;
					if(prevS.isExhaustGasOutletAt(srcX, srcY, srcZ, fdir)) {
						ScrubSimState prevSs = scrubStates.get(prevS);
						double kDirect = kappa * 0.05D;
						GasEdge e = new GasEdge(EDGE_PIPE, prevSs.outletNode, hs.inletNode, kDirect, CELL_LEN, h.inletFlowKgS, 1.0D);
						e.hrsgRef = h;
						edges.add(e);
						prevSs.hasOutletDuct = true;
						hrsgHotConnected.add(h);
					}
				} else if(world.blockExists(srcX, srcY, srcZ)) {
					// 仅当热端外侧区块已加载且确认敞开在空气中时才与大气平衡；未加载区块视为未知边界暂停该端泄压
					double kOpen = kappa * ZETA_OUTLET;
					edges.add(new GasEdge(EDGE_ATM, hs.inletNode, null, kOpen, CELL_LEN, -h.inletFlowKgS, 1.0D));
				}
			}
		}

		// 3c) 遍历所有尾气处理装置：串联喷淋吸收段、直连上游气源/余热锅炉/前级处理装置、净化排口直排大气
		for(TileEntityExhaustTreatmentUnit s : scrubbers) {
			ScrubSimState ss = scrubStates.get(s);
			ForgeDirection fdir = s.getFlowDirection();

			double kScrub = kappa * TileEntityExhaustTreatmentUnit.SCRUBBER_ZETA;
			GasEdge scrubEdge = new GasEdge(EDGE_SCRUB, ss.inletNode, ss.outletNode, kScrub, CELL_LEN, s.scrubFlowKgS, 1.0D);
			scrubEdge.scrubRef = s;
			edges.add(scrubEdge);

			if(!scrubInConnected.contains(s) && fdir != ForgeDirection.UNKNOWN) {
				int srcX = s.xCoord - fdir.offsetX * 6;
				int srcY = s.yCoord + 2;
				int srcZ = s.zCoord - fdir.offsetZ * 6;
				TileEntity adj = resolveCoreTile(world, srcX, srcY, srcZ);
				if(adj instanceof IExhaustGasSource && !(adj instanceof TileEntityHotGasDuct)
						&& !(adj instanceof TileEntityHeatRecoverySteamGenerator)
						&& !(adj instanceof TileEntityExhaustTreatmentUnit)
						&& ((IExhaustGasSource) adj).isExhaustGasOutletAt(srcX, srcY, srcZ, fdir)) {
					IExhaustGasSource src = (IExhaustGasSource) adj;
					sources.add(new SourceLink(src, srcX, srcY, srcZ, fdir, ss.inletNode, null, -1, null, s));
					uniqueExternalSources.add(src);
					scrubInConnected.add(s);
				} else if(adj instanceof TileEntityHeatRecoverySteamGenerator && hrsgStates.containsKey(adj)) {
					TileEntityHeatRecoverySteamGenerator prevH = (TileEntityHeatRecoverySteamGenerator) adj;
					if(prevH.isExhaustGasOutletAt(srcX, srcY, srcZ, fdir)) {
						HrsgSimState prevHs = hrsgStates.get(prevH);
						double kDirect = kappa * 0.05D;
						GasEdge e = new GasEdge(EDGE_PIPE, prevHs.outletNode, ss.inletNode, kDirect, CELL_LEN, s.inletFlowKgS, 1.0D);
						e.hrsgRef = prevH;
						e.scrubRef = s;
						edges.add(e);
						prevHs.hasColdDuct = true;
						scrubInConnected.add(s);
					}
				} else if(adj instanceof TileEntityExhaustTreatmentUnit && scrubStates.containsKey(adj)) {
					TileEntityExhaustTreatmentUnit prevS = (TileEntityExhaustTreatmentUnit) adj;
					if(prevS.isExhaustGasOutletAt(srcX, srcY, srcZ, fdir)) {
						ScrubSimState prevSs = scrubStates.get(prevS);
						double kDirect = kappa * 0.05D;
						GasEdge e = new GasEdge(EDGE_PIPE, prevSs.outletNode, ss.inletNode, kDirect, CELL_LEN, s.inletFlowKgS, 1.0D);
						e.scrubRef = s;
						edges.add(e);
						prevSs.hasOutletDuct = true;
						scrubInConnected.add(s);
					}
				} else if(world.blockExists(srcX, srcY, srcZ)) {
					double kOpen = kappa * ZETA_OUTLET;
					edges.add(new GasEdge(EDGE_ATM, ss.inletNode, null, kOpen, CELL_LEN, -s.inletFlowKgS, 1.0D));
				}
			}

			if(!ss.hasOutletDuct) {
				double measuredOut = (fdir != ForgeDirection.UNKNOWN)
						? measureFaceOpenFractionIfLoaded(world, s.xCoord + fdir.offsetX * 7, s.yCoord + 2, s.zCoord + fdir.offsetZ * 7, fdir)
						: 1.0D;
				if(measuredOut < 0.0D) {
					s.outletBoundaryUnknown = true;
					if(s.hasValidOutletOpen) {
						double outOpen = s.outletOpenFraction;
						double kOutAtm = kappa * ZETA_OUTLET;
						GasEdge outAtm = new GasEdge(EDGE_ATM, ss.outletNode, null, kOutAtm, CELL_LEN, s.exitFlowKgS, outOpen);
						outAtm.scrubRef = s;
						edges.add(outAtm);
					} else {
						s.exitFlowKgS = 0.0D;
					}
				} else {
					s.outletBoundaryUnknown = false;
					s.hasValidOutletOpen = true;
					s.outletOpenFraction = (float) measuredOut;
					double kOutAtm = kappa * ZETA_OUTLET;
					GasEdge outAtm = new GasEdge(EDGE_ATM, ss.outletNode, null, kOutAtm, CELL_LEN, s.exitFlowKgS, measuredOut);
					outAtm.scrubRef = s;
					edges.add(outAtm);
				}
			} else {
				s.outletBoundaryUnknown = false;
				s.hasValidOutletOpen = false;
				s.outletOpenFraction = 1.0F;
			}
		}

		// 3d) 统一在直连判定结束后，为未接冷端管道/尾气处理装置的余热锅炉挂大气排气边
		for(TileEntityHeatRecoverySteamGenerator h : hrsgs) {
			HrsgSimState hs = hrsgStates.get(h);
			ForgeDirection fdir = h.getFlowDirection();
			if(!hs.hasColdDuct) {
				double measuredCold = (fdir != ForgeDirection.UNKNOWN)
						? measureFaceOpenFractionIfLoaded(world, h.xCoord + fdir.offsetX * 11, h.yCoord + 2, h.zCoord + fdir.offsetZ * 11, fdir)
						: 1.0D;
				if(measuredCold < 0.0D) {
					h.coldOutletBoundaryUnknown = true;
					if(h.hasValidColdOutletOpen) {
						double coldOpen = h.coldOutletOpenFraction;
						double kColdOut = kappa * ZETA_OUTLET;
						GasEdge coldAtm = new GasEdge(EDGE_ATM, hs.outletNode, null, kColdOut, CELL_LEN, h.coldExitFlowKgS, coldOpen);
						coldAtm.hrsgRef = h;
						edges.add(coldAtm);
					} else {
						h.coldExitFlowKgS = 0.0D;
					}
				} else {
					h.coldOutletBoundaryUnknown = false;
					h.hasValidColdOutletOpen = true;
					h.coldOutletOpenFraction = (float) measuredCold;
					double kColdOut = kappa * ZETA_OUTLET;
					GasEdge coldAtm = new GasEdge(EDGE_ATM, hs.outletNode, null, kColdOut, CELL_LEN, h.coldExitFlowKgS, measuredCold);
					coldAtm.hrsgRef = h;
					edges.add(coldAtm);
				}
			} else {
				h.coldOutletBoundaryUnknown = false;
				h.hasValidColdOutletOpen = false;
				h.coldOutletOpenFraction = 1.0F;
			}
		}

		// 4. 25 子步半隐式可压缩流 + 锅炉热交换积分
		double coolFactor = Math.exp(-SUB_DT / HRSG_BODY_COOL_TAU_S);
		double ductIdleCoolFrac = 1.0D - Math.exp(-SUB_DT / DUCT_IDLE_COOL_TAU_S);
		double totalMaxSourceFlow = 0.0D;
		for(int i = 0; i < sources.size(); i++) {
			totalMaxSourceFlow += sources.get(i).maxMassFlow;
		}
		boolean networkIdle = (totalMaxSourceFlow <= 0.05D);

		for(int step = 0; step < SUBSTEPS; step++) {
			for(int i = 0; i < allNodes.size(); i++) {
				GasNode n = allNodes.get(i);
				n.dm = 0.0D;
				n.du = 0.0D;
				n.dWallTempK = 0.0D;
				n.stepPeakFlow = 0.0D;
			}

			// 4a) 气源按实时背压注入质量与焓（≤3.0 kPa 满供气，3.0~6.0 kPa 线性降流，≥6.0 kPa 截止）
			for(int i = 0; i < sources.size(); i++) {
				SourceLink s = sources.get(i);
				double pg = s.target.pPa - P_AMB;
				s.gaugePaSum += pg;

				double fSrc = 0.0D;
				if(s.maxMassFlow > 0.0D && pg < s.cutoffBackpressurePa) {
					if(pg <= s.ratedBackpressurePa) {
						fSrc = s.maxMassFlow;
					} else {
						fSrc = s.maxMassFlow * (s.cutoffBackpressurePa - pg) / (s.cutoffBackpressurePa - s.ratedBackpressurePa);
					}
				}
				s.flowAvgSum += fSrc;
				if(fSrc > 0.0D) {
					double dm = fSrc * SUB_DT;
					s.target.dm += dm;
					s.target.du += dm * CP * s.tempK;
					s.target.inFlowSum += fSrc;
					if(fSrc > s.target.stepPeakFlow) s.target.stepPeakFlow = fSrc;
				}
			}

			// 4b) 各边半隐式动量积分与质量/焓输运
			for(int i = 0; i < edges.size(); i++) {
				GasEdge e = edges.get(i);
				if(e.openFrac <= 0.01D) {
					// 截面被完全堵死：零通流（上游气体将自然积压升压）
					e.flow = 0.0D;
					continue;
				}
				double pA = e.a.pPa;
				double pB = (e.b != null) ? e.b.pPa : P_AMB;
				double dp = pA - pB;

				// 确定上游绝压与上游绝对温度（锅炉冷端排气段自动按冷端温度计算）
				double pUp;
				double pDown;
				double tUpK;
				if(dp >= 0.0D) {
					pUp = pA;
					pDown = pB;
					tUpK = e.a.tK;
				} else {
					pUp = pB;
					pDown = pA;
					tUpK = (e.b != null) ? e.b.tK : T_AMB_K;
				}
				if(pUp < 100.0D) pUp = 100.0D;
				if(pDown < 10.0D) pDown = 10.0D;

				// 管内放置方块导致的缩口效应：有效截面积 A_eff = φ * A，锐边孔板局部阻力与通量按 φ 比例衰减
				double effArea = CELL_AREA * e.openFrac;
				double kEff = e.kLoss;
				if(e.openFrac < 0.999D) {
					double invRatio = (1.0D / e.openFrac) - 1.0D;
					kEff += kappa * 2.5D * invRatio * invRatio;
				}

				// 第 3 页可压缩通量稳态目标 + 半隐式惯性阻尼：稳态精确收敛至 |F| = min(A_eff Φ / sqrt(K_eff), A_eff Φ_*)
				double absDp = Math.abs(dp);
				double rEq;
				if(absDp > 1.0E-6D) {
					double fEq = computeCompressibleFlowMag(pUp, pDown, tUpK, effArea, kEff);
					rEq = (fEq > 1.0E-9D) ? (absDp / fEq) : 1.0E6D;
				} else {
					double delta = Math.min(25.0D, 0.5D * pUp);
					double fDelta = computeCompressibleFlowMag(pUp, pUp - delta, tUpK, effArea, kEff);
					rEq = (fDelta > 1.0E-9D) ? (delta / fDelta) : 1.0E6D;
				}
				// 微小压差与低流速区补充层流粘性阻尼，迅速耗散停机后的残余声波振荡（不影响正常运行压降）
				if(absDp < 25.0D && Math.abs(e.flow) < 15.0D) {
					rEq = Math.max(rEq, 0.45D);
				}
				double invInertia = (effArea / e.length) * SUB_DT;
				double fNew = (e.flow + invInertia * dp) / (1.0D + invInertia * rEq);
				if(networkIdle && absDp < 1.5D && Math.abs(fNew) < 0.08D) {
					fNew = 0.0D;
				}

				// 单子步防抽空保护（最多移出上游节点 25% 质量）
				if(fNew > 0.0D) {
					double maxOut = (0.25D * e.a.m) / SUB_DT;
					if(fNew > maxOut) fNew = maxOut;
				} else if(fNew < 0.0D && e.b != null) {
					double maxOut = (0.25D * e.b.m) / SUB_DT;
					if(-fNew > maxOut) fNew = -maxOut;
				}

				e.flow = fNew;
				e.flowAvgSum += fNew;
				double absF = Math.abs(fNew);
				if(absF > e.a.stepPeakFlow) e.a.stepPeakFlow = absF;
				if(e.b != null && absF > e.b.stepPeakFlow) e.b.stepPeakFlow = absF;

				// 相邻管道钢壁之间的轴向热传导（即便零气流，高温管段也会向相邻冷管段缓慢导热）
				if(e.type == EDGE_PIPE && e.a.duct != null && e.b != null && e.b.duct != null) {
					double qCond = DUCT_WALL_CONDUCTION_W_PER_K * (e.a.wallTempK - e.b.wallTempK) * SUB_DT;
					double dTw = qCond / DUCT_WALL_CAP_J_PER_K;
					e.a.dWallTempK -= dTw;
					e.b.dWallTempK += dTw;
				}

				double dm = fNew * SUB_DT;
				if(e.type == EDGE_HX && e.hrsgRef != null) {
					HrsgSimState hs = hrsgStates.get(e.hrsgRef);
					if(fNew > 1e-4D) {
						double tInK = e.a.tK;
						double tInC = tInK - 273.15D;
						double qAvail = fNew * CP * Math.max(0.0D, tInC - HRSG_TARGET_OUTLET_C);
						double tStar = Math.max(T_AMB_C, Math.min(HRSG_BODY_MAX_TEMP_C, tInC - 25.0D));
						double qBody = 0.0D;
						if(tStar > hs.bodyTempC && qAvail > 0.0D) {
							double qBodyWant = HRSG_BODY_CAP_J_PER_K * (tStar - hs.bodyTempC) / HRSG_BODY_HEAT_TAU_S;
							qBody = Math.min(qAvail, qBodyWant);
							hs.bodyTempC += (qBody * SUB_DT) / HRSG_BODY_CAP_J_PER_K;
						} else if(tInC <= HRSG_TARGET_OUTLET_C || tStar < hs.bodyTempC) {
							// 低温或无有效热源时按 90 s 时间常数缓慢冷却
							double targetCool = Math.max(T_AMB_C, tStar);
							if(hs.bodyTempC > targetCool) {
								hs.bodyTempC = targetCool + (hs.bodyTempC - targetCool) * coolFactor;
							}
						}

						double bFactor = Math.max(0.0D, Math.min(1.0D, (hs.bodyTempC - HRSG_STEAM_START_C) / HRSG_STEAM_SPAN_K));
						double qWaterLim = (hs.waterBudgetMb * HRSG_J_PER_MB_WATER) / SUB_DT;
						double qPortLim = ((hs.steamSpaceBudgetMb / 10.0D) * HRSG_J_PER_MB_WATER) / SUB_DT;
						double qSteam = Math.min(Math.min(bFactor * qAvail, Math.max(0.0D, qAvail - qBody)),
								Math.min(qWaterLim, qPortLim));
						if(qSteam < 0.0D) qSteam = 0.0D;

						double waterMbSub = (HRSG_KH_TU_PER_J * qSteam / HRSG_WATER_TU_PER_MB) * SUB_DT;
						double steamMbSub = waterMbSub * 10.0D;
						hs.waterBudgetMb = Math.max(0.0D, hs.waterBudgetMb - waterMbSub);
						hs.steamSpaceBudgetMb = Math.max(0.0D, hs.steamSpaceBudgetMb - steamMbSub);
						hs.waterUsedTickMb += waterMbSub;
						hs.steamMadeTickMb += steamMbSub;
						hs.qAvailSum += qAvail;
						hs.qBodySum += qBody;
						hs.qSteamSum += qSteam;

						double tTailC = tInC - (qBody + qSteam) / (fNew * CP);
						if(tTailC < T_AMB_C) tTailC = T_AMB_C;
						double tTailK = tTailC + 273.15D;
						hs.tailTempCSum += tTailC;
						hs.tailTempSamples++;

						e.a.dm -= dm;
						e.a.du -= dm * CP * tInK;
						e.a.outFlowSum += fNew;
						e.b.dm += dm;
						e.b.du += dm * CP * tTailK;
						e.b.inFlowSum += fNew;
					} else {
						// 断流或极微弱流动：锅体按 90 s 时间常数自然降温
						if(hs.bodyTempC > T_AMB_C) {
							hs.bodyTempC = T_AMB_C + (hs.bodyTempC - T_AMB_C) * coolFactor;
						}
						if(fNew < -1e-4D) {
							double absDm = -dm;
							double tRevK = e.b.tK;
							e.b.dm -= absDm;
							e.b.du -= absDm * CP * tRevK;
							e.b.outFlowSum += -fNew;
							e.a.dm += absDm;
							e.a.du += absDm * CP * tRevK;
							e.a.inFlowSum += -fNew;
						}
					}
					continue;
				}

				if(e.type == EDGE_SCRUB && e.scrubRef != null) {
					ScrubSimState ss = scrubStates.get(e.scrubRef);
					if(fNew >= 0.0D) {
						double tInK = e.a.tK;
						double tInC = tInK - 273.15D;
						double targetC = TileEntityExhaustTreatmentUnit.TARGET_OUTLET_TEMP_C;
						double tOutC = tInC;
						if(tInC > targetC) {
							tOutC = (ss != null && ss.activeScrub)
									? (targetC + (tInC - targetC) * 0.18D)
									: (targetC + (tInC - targetC) * 0.88D);
						}
						double tOutK = Math.max(T_AMB_K, tOutC + 273.15D);
						e.a.dm -= dm;
						e.a.du -= dm * CP * tInK;
						e.a.outFlowSum += fNew;
						e.b.dm += dm;
						e.b.du += dm * CP * tOutK;
						e.b.inFlowSum += fNew;
					} else {
						double absDm = -dm;
						double tRevK = e.b.tK;
						e.b.dm -= absDm;
						e.b.du -= absDm * CP * tRevK;
						e.b.outFlowSum += -fNew;
						e.a.dm += absDm;
						e.a.du += absDm * CP * tRevK;
						e.a.inFlowSum += -fNew;
					}
					continue;
				}

				// 普通管道边或大气排气边：按上游比焓 h = cp * T 守恒传递
				if(fNew >= 0.0D) {
					double hUp = CP * e.a.tK;
					e.a.dm -= dm;
					e.a.du -= dm * hUp;
					e.a.outFlowSum += fNew;
					if(e.b != null) {
						e.b.dm += dm;
						e.b.du += dm * hUp;
						e.b.inFlowSum += fNew;
					}
				} else {
					double absDm = -dm;
					double hUp = CP * ((e.b != null) ? e.b.tK : T_AMB_K);
					e.a.dm += absDm;
					e.a.du += absDm * hUp;
					e.a.inFlowSum += -fNew;
					if(e.b != null) {
						e.b.dm -= absDm;
						e.b.du -= absDm * hUp;
						e.b.outFlowSum += -fNew;
					}
				}
			}

			// 4c) 管道烟气-管壁对流换热与停机静置自然散热（运行期绝热零热损；停机无流时管道与锅炉气腔均平稳回落至环境态，无残余压力/温度振荡）
			for(int i = 0; i < allNodes.size(); i++) {
				GasNode n = allNodes.get(i);
				boolean idle = networkIdle && n.stepPeakFlow < 5.0D;
				if(n.duct != null) {
					double cg = Math.max(1.0D, n.m * CV);
					double flowNorm = Math.min(1.5D, n.stepPeakFlow / 624.0D);
					double ua = idle
							? (DUCT_GW_UA_BASE * 3.0D)
							: (DUCT_GW_UA_BASE + DUCT_GW_UA_FLOW * Math.pow(flowNorm, 0.8D));
					double rate = ua * (1.0D / cg + 1.0D / DUCT_WALL_CAP_J_PER_K);
					double qGw = (cg * DUCT_WALL_CAP_J_PER_K / (cg + DUCT_WALL_CAP_J_PER_K))
							* (n.tK - n.wallTempK) * (1.0D - Math.exp(-rate * SUB_DT));
					n.du -= qGw;
					n.dWallTempK += qGw / DUCT_WALL_CAP_J_PER_K;

					if(idle) {
						if(n.wallTempK > T_AMB_K) {
							n.dWallTempK -= (n.wallTempK - T_AMB_K) * ductIdleCoolFrac;
						}
						if(n.tK > T_AMB_K) {
							n.du -= cg * (n.tK - T_AMB_K) * ductIdleCoolFrac;
						}
						// 静置降温时同步平滑补齐大气密度，防止密闭冷却产生负压抽吸声波
						if(Math.abs(n.pPa - P_AMB) < 350.0D) {
							double targetM = P_AMB * CELL_VOL / (R_GAS * Math.max(T_AMB_K, n.tK));
							double dmEq = (targetM - n.m) * ductIdleCoolFrac * 2.0D;
							n.dm += dmEq;
							n.du += dmEq * CV * Math.max(T_AMB_K, n.tK);
						}
					}
				} else if((n.hrsg != null || n.scrubber != null) && idle) {
					double cg = Math.max(1.0D, n.m * CV);
					if(n.tK > T_AMB_K) {
						n.du -= cg * (n.tK - T_AMB_K) * ductIdleCoolFrac;
					}
					if(Math.abs(n.pPa - P_AMB) < 350.0D) {
						double targetM = P_AMB * CELL_VOL / (R_GAS * Math.max(T_AMB_K, n.tK));
						double dmEq = (targetM - n.m) * ductIdleCoolFrac * 2.0D;
						n.dm += dmEq;
						n.du += dmEq * CV * Math.max(T_AMB_K, n.tK);
					}
				}
			}

			// 4d) 提交本子步质量、内能与管壁温度更新，刷新理想气体压力/温度/密度
			for(int i = 0; i < allNodes.size(); i++) {
				GasNode n = allNodes.get(i);
				n.m += n.dm;
				n.u += n.du;
				if(n.duct != null) {
					n.wallTempK = Math.max(MIN_TEMP_K, Math.min(MAX_TEMP_K, n.wallTempK + n.dWallTempK));
				}
				n.refreshState();
			}
		}

		// 5. 回写端口流量、节点状态、气源背压与锅炉产汽结果
		int ductCount = ducts.size();
		int srcCount = uniqueExternalSources.size();
		int hrsgCount = hrsgs.size() + scrubbers.size();

		for(int i = 0; i < edges.size(); i++) {
			GasEdge e = edges.get(i);
			double endF = e.flow;
			double avgF = e.flowAvgSum / SUBSTEPS;
			if(e.ductA != null && e.dirIdxA >= 0) {
				e.ductA.portFlowKgS[e.dirIdxA] = endF;
			}
			if(e.ductB != null && e.dirIdxB >= 0) {
				e.ductB.portFlowKgS[e.dirIdxB] = -endF;
			}
			if(e.hrsgRef != null) {
				if(e.type == EDGE_HX) {
					e.hrsgRef.hxFlowKgS = endF;
					e.hrsgRef.hxFlowAvgKgS = avgF;
				} else if(e.a.hrsg == e.hrsgRef && e.a.hrsgIsOutlet) {
					e.hrsgRef.coldExitFlowKgS = endF;
				} else if(e.b != null && e.b.hrsg == e.hrsgRef && !e.b.hrsgIsOutlet) {
					e.hrsgRef.inletFlowKgS = avgF;
				}
			}
			if(e.scrubRef != null) {
				if(e.type == EDGE_SCRUB) {
					e.scrubRef.scrubFlowKgS = endF;
					e.scrubRef.scrubFlowAvgKgS = avgF;
				} else if(e.a.scrubber == e.scrubRef && e.a.scrubberIsOutlet) {
					e.scrubRef.exitFlowKgS = endF;
				} else if(e.b != null && e.b.scrubber == e.scrubRef && !e.b.scrubberIsOutlet) {
					e.scrubRef.inletFlowKgS = avgF;
				}
			}
		}

		for(int i = 0; i < sources.size(); i++) {
			SourceLink s = sources.get(i);
			double avgF = s.flowAvgSum / SUBSTEPS;
			double avgPg = s.gaugePaSum / SUBSTEPS;
			s.source.reportExhaustOutletState(avgPg, avgF);
			if(s.targetDuct != null && s.targetDuctDirIdx >= 0) {
				s.targetDuct.portFlowKgS[s.targetDuctDirIdx] = -avgF;
			}
			if(s.targetHrsg != null) {
				s.targetHrsg.inletFlowKgS = avgF;
			}
			if(s.targetScrub != null) {
				s.targetScrub.inletFlowKgS = avgF;
			}
		}

		for(TileEntityHotGasDuct d : ducts) {
			GasNode n = ductNodes.get(d);
			d.gasMassKg = n.m;
			d.gasEnergyJ = n.u;
			d.wallTempC = n.wallTempK - 273.15D;
			d.nodeTempC = n.tK - 273.15D;
			d.nodeGaugeKPa = (n.pPa - P_AMB) / 1000.0D;
			d.nodeDensity = n.rho;
			double avgIn = n.inFlowSum / SUBSTEPS;
			double avgOut = n.outFlowSum / SUBSTEPS;
			d.nodeFlowKgS = Math.max(avgIn, avgOut);
			// 静置收尾防抖：全网无供气且温度已逼近 20°C、压差极微弱时直接平稳锁零，消除微小数点跳动
			if(networkIdle && Math.abs(d.nodeGaugeKPa) < 0.004D && d.nodeFlowKgS < 0.15D) {
				d.nodeGaugeKPa = 0.0D;
				d.nodeFlowKgS = 0.0D;
				if(Math.abs(d.nodeTempC - T_AMB_C) < 0.15D) {
					d.nodeTempC = T_AMB_C;
					d.gasMassKg = AMBIENT_MASS;
					d.gasEnergyJ = AMBIENT_ENERGY;
					d.nodeDensity = AMBIENT_RHO;
				}
				if(Math.abs(d.wallTempC - T_AMB_C) < 0.15D) {
					d.wallTempC = T_AMB_C;
				}
			}
			d.networkDuctCount = ductCount;
			d.networkSourceCount = srcCount;
			d.networkSinkCount = hrsgCount;
			d.networkStrength = (float) Math.max(0.0D, Math.min(1.0D, d.nodeFlowKgS / 624.0D));
		}

		for(TileEntityHeatRecoverySteamGenerator h : hrsgs) {
			HrsgSimState hs = hrsgStates.get(h);
			h.inletMassKg = hs.inletNode.m;
			h.inletEnergyJ = hs.inletNode.u;
			h.outletMassKg = hs.outletNode.m;
			h.outletEnergyJ = hs.outletNode.u;

			h.exhaustConnected = hrsgHotConnected.contains(h);
			h.coldDuctConnected = hs.hasColdDuct;
			h.inletTempC = hs.inletNode.tK - 273.15D;
			h.inletGaugeKPa = (hs.inletNode.pPa - P_AMB) / 1000.0D;
			h.outletTempC = hs.outletNode.tK - 273.15D;
			h.outletGaugeKPa = (hs.outletNode.pPa - P_AMB) / 1000.0D;
			h.bodyTempC = hs.bodyTempC;
			// 仅在有效正向换热流量时使用换热尾温，低流/停机时平滑过渡至冷端腔室实际温度，彻底消除尾温在几十度与 100+°C 间来回跳变
			if(hs.tailTempSamples > 0 && h.hxFlowAvgKgS >= 5.0D) {
				h.tailTempC = hs.tailTempCSum / hs.tailTempSamples;
			} else if(hs.tailTempSamples > 0 && h.hxFlowAvgKgS > 1.0D) {
				double blend = (h.hxFlowAvgKgS - 1.0D) / 4.0D;
				double tCalc = hs.tailTempCSum / hs.tailTempSamples;
				h.tailTempC = h.outletTempC + (tCalc - h.outletTempC) * blend;
			} else {
				h.tailTempC = h.outletTempC;
			}
			if(networkIdle) {
				if(Math.abs(h.inletGaugeKPa) < 0.004D && Math.abs(h.inletFlowKgS) < 0.15D) {
					h.inletGaugeKPa = 0.0D;
					h.inletFlowKgS = 0.0D;
				}
				if(Math.abs(h.outletGaugeKPa) < 0.004D && Math.abs(h.coldExitFlowKgS) < 0.15D) {
					h.outletGaugeKPa = 0.0D;
					h.coldExitFlowKgS = 0.0D;
				}
			}

			h.commitTickSteam(hs.waterUsedTickMb, hs.steamMadeTickMb);
		}

		for(TileEntityExhaustTreatmentUnit s : scrubbers) {
			ScrubSimState ss = scrubStates.get(s);
			s.inletMassKg = ss.inletNode.m;
			s.inletEnergyJ = ss.inletNode.u;
			s.outletMassKg = ss.outletNode.m;
			s.outletEnergyJ = ss.outletNode.u;

			s.exhaustConnected = scrubInConnected.contains(s);
			s.outletDuctConnected = ss.hasOutletDuct;
			s.inletTempC = ss.inletNode.tK - 273.15D;
			s.inletGaugeKPa = (ss.inletNode.pPa - P_AMB) / 1000.0D;
			s.outletTempC = ss.outletNode.tK - 273.15D;
			s.outletGaugeKPa = (ss.outletNode.pPa - P_AMB) / 1000.0D;

			if(networkIdle) {
				if(Math.abs(s.inletGaugeKPa) < 0.004D && Math.abs(s.inletFlowKgS) < 0.15D) {
					s.inletGaugeKPa = 0.0D;
					s.inletFlowKgS = 0.0D;
				}
				if(Math.abs(s.outletGaugeKPa) < 0.004D && Math.abs(s.exitFlowKgS) < 0.15D) {
					s.outletGaugeKPa = 0.0D;
					s.exitFlowKgS = 0.0D;
				}
			}

			s.commitTickScrub(s.scrubFlowAvgKgS);
		}
	}
}
