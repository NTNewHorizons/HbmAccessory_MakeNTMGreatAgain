package com.makentmgreatagain.tileentity;

import com.hbm.blocks.BlockDummyable;
import com.hbm.tileentity.TileEntityMachineBase;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.api.IExhaustGasSink;
import com.makentmgreatagain.api.IExhaustGasSource;
import com.makentmgreatagain.blocks.BlockHotGasDuct;
import com.makentmgreatagain.gas.HotGasNetworkSolver;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 5×5×5 全连接热气管道核心格。
 *
 * <p>单节代表 5 m 长标准方管（净宽 4.5 m、截面 20.25 m²、容积 101.25 m³），
 * 独立保存节点气体质量 {@link #gasMassKg} 与内能 {@link #gasEnergyJ}，
 * 由 {@link HotGasNetworkSolver} 按每 tick 25 子步半隐式可压缩流求解压力波传播、
 * 压差驱动质量流量、多岔口按阻力分流及上游比焓输运。</p>
 */
public class TileEntityHotGasDuct extends TileEntityMachineBase implements IExhaustGasSource, IExhaustGasSink {

	public static final int BIT_N = 1 << 0;
	public static final int BIT_S = 1 << 1;
	public static final int BIT_E = 1 << 2;
	public static final int BIT_W = 1 << 3;
	public static final int BIT_U = 1 << 4;
	public static final int BIT_D = 1 << 5;

	private static final ForgeDirection[] ALL_DIRS = new ForgeDirection[] {
		ForgeDirection.NORTH, ForgeDirection.SOUTH, ForgeDirection.EAST,
		ForgeDirection.WEST, ForgeDirection.UP, ForgeDirection.DOWN
	};
	private static final int[] DIR_BITS = new int[] {
		BIT_N, BIT_S, BIT_E, BIT_W, BIT_U, BIT_D
	};

	/** 6 位连接掩码（N/S/E/W/U/D），驱动客户端多形态模型自动切换 */
	public int connMask;
	/** 放置时朝向（0=南北向，1=东西向），无连接时决定默认直管方向 */
	public byte defaultAxis;

	/** 节点气体状态（绝热保存质量 kg 与内能 J）与钢制内衬壁温（°C，决定管段热传导惯性） */
	public double gasMassKg = HotGasNetworkSolver.AMBIENT_MASS;
	public double gasEnergyJ = HotGasNetworkSolver.AMBIENT_ENERGY;
	public double wallTempC = HotGasNetworkSolver.T_AMB_C;
	/** 6 个端口的持久动量质量流率（kg/s，离开本节为正，顺序 N/S/E/W/U/D） */
	public final double[] portFlowKgS = new double[6];

	/** 同步到客户端供 HUD 与粒子渲染的节点实时物理量 */
	public double nodeFlowKgS;
	public double nodeTempC = HotGasNetworkSolver.T_AMB_C;
	public double nodeGaugeKPa;
	public double nodeDensity = HotGasNetworkSolver.AMBIENT_RHO;
	/** 管内 3×3×3 空间受玩家摆放方块影响后的有效通流截面比例 φ ∈ [0.0, 1.0] */
	public float openAreaFraction = 1.0F;
	/** 各方向自由末端最近一次有效测得的口外开口比例（<0 表示当前或上次对接了设备/管道，或尚未测得） */
	public final float[] lastValidMouthOpenFrac = new float[] { -1.0F, -1.0F, -1.0F, -1.0F, -1.0F, -1.0F };
	/** 各方向口外或相邻区块处于未加载的未知边界态 */
	public final boolean[] mouthBoundaryUnknown = new boolean[6];
	/** 管内截面扫描触及未加载区块（沿用最近有效 openAreaFraction） */
	public boolean interiorBoundaryUnknown;
	public float networkStrength;
	public int networkSourceCount;
	public int networkSinkCount;
	public int networkDuctCount = 1;

	/** 兼容旧存档与形态切换：同步绕壳生成树以及 90° 弯头内圈外弧壁占位格 */
	private boolean hollowShellVerified;
	private int syncedInnerWallMask = -1;

	/** 供 {@link HotGasNetworkSolver} 按 worldTotalTime 去重，确保每 tick 全网只求解一次 */
	public long lastGasSimTick = -1L;

	public TileEntityHotGasDuct() {
		super(0);
	}

	@Override
	public String getName() {
		return "container.hot_gas_duct";
	}

	public static int bitForDir(ForgeDirection dir) {
		switch(dir) {
		case NORTH: return BIT_N;
		case SOUTH: return BIT_S;
		case EAST:  return BIT_E;
		case WEST:  return BIT_W;
		case UP:    return BIT_U;
		case DOWN:  return BIT_D;
		default:    return 0;
		}
	}

	/** 解析 (bx, by, bz) 对应的核心 TileEntity（支持 BlockDummyable 占位格自动寻核）。 */
	private TileEntity resolveCoreTileAt(int bx, int by, int bz) {
		if(worldObj == null || !worldObj.blockExists(bx, by, bz)) return null;
		TileEntity te = worldObj.getTileEntity(bx, by, bz);
		if(te instanceof TileEntityHotGasDuct || te instanceof IExhaustGasSource || te instanceof IExhaustGasSink) {
			return te;
		}
		Block blk = worldObj.getBlock(bx, by, bz);
		if(blk instanceof BlockDummyable) {
			int[] core = ((BlockDummyable) blk).findCore(worldObj, bx, by, bz);
			if(core != null && worldObj.blockExists(core[0], core[1], core[2])) {
				return worldObj.getTileEntity(core[0], core[1], core[2]);
			}
		}
		return null;
	}

	/** 检测某方向是否对齐连接着另一节 5×5×5 热气管道。 */
	public TileEntityHotGasDuct findNeighborDuct(ForgeDirection dir) {
		int nx = xCoord + dir.offsetX * 5;
		int ny = yCoord + dir.offsetY * 5;
		int nz = zCoord + dir.offsetZ * 5;
		if(worldObj == null || !worldObj.blockExists(nx, ny, nz)) return null;
		TileEntity te = worldObj.getTileEntity(nx, ny, nz);
		if(te instanceof TileEntityHotGasDuct && !te.isInvalid()) {
			return (TileEntityHotGasDuct) te;
		}
		return null;
	}

	/** 重算本节 6 个面的连接掩码（相邻管道 / 外部排气源 / 外部排气接收端 / 锅炉热端与冷端）；未加载邻块保留原连接位不抖动。 */
	public int computeConnectionMask() {
		int mask = 0;
		for(int i = 0; i < ALL_DIRS.length; i++) {
			ForgeDirection dir = ALL_DIRS[i];
			int nx = xCoord + dir.offsetX * 5;
			int ny = yCoord + dir.offsetY * 5;
			int nz = zCoord + dir.offsetZ * 5;
			int adjX = xCoord + dir.offsetX * 3;
			int adjY = yCoord + 2 + dir.offsetY * 3;
			int adjZ = zCoord + dir.offsetZ * 3;
			boolean nbLoaded = (ny < 0 || ny > 255) || (worldObj != null && worldObj.blockExists(nx, ny, nz));
			boolean adjLoaded = (adjY < 0 || adjY > 255) || (worldObj != null && worldObj.blockExists(adjX, adjY, adjZ));
			if(!nbLoaded || !adjLoaded) {
				mask |= (this.connMask & DIR_BITS[i]);
				continue;
			}
			if(findNeighborDuct(dir) != null) {
				mask |= DIR_BITS[i];
				continue;
			}
			TileEntity adj = resolveCoreTileAt(adjX, adjY, adjZ);
			if(adj == null || adj == this || adj instanceof TileEntityHotGasDuct) continue;

			if(adj instanceof IExhaustGasSource
					&& ((IExhaustGasSource) adj).isExhaustGasOutletAt(adjX, adjY, adjZ, dir.getOpposite())) {
				mask |= DIR_BITS[i];
				continue;
			}
			if(adj instanceof IExhaustGasSink
					&& ((IExhaustGasSink) adj).isExhaustGasInletAt(adjX, adjY, adjZ, dir)) {
				mask |= DIR_BITS[i];
			}
		}
		return mask;
	}

	/**
	 * 返回本节管道当前实际形态的敞开面掩码（与渲染模型一致）。
	 * 无连接或单口末端保持直管两头敞开，2~6 口等于 {@link #connMask}。
	 */
	public int getEffectiveOpenMask() {
		if(connMask == 0) {
			return defaultAxis == 1 ? (BIT_E | BIT_W) : (BIT_N | BIT_S);
		}
		if(Integer.bitCount(connMask) == 1) {
			if((connMask & (BIT_U | BIT_D)) != 0) return BIT_U | BIT_D;
			if((connMask & (BIT_E | BIT_W)) != 0) return BIT_E | BIT_W;
			return BIT_N | BIT_S;
		}
		return connMask;
	}

	private int sampleFractionalCount(double rate) {
		int base = (int) Math.floor(rate);
		if(worldObj.rand.nextDouble() < (rate - base)) base++;
		return base;
	}

	/** 兼容旧存档中已放置的管道并同步 90° 弯头内圈外弧壁占位格（形态变化时自动增删，不覆盖玩家方块）。 */
	private void ensureHollowInterior() {
		if(worldObj == null || worldObj.isRemote) return;
		Block selfBlk = worldObj.getBlock(xCoord, yCoord, zCoord);
		if(!(selfBlk instanceof BlockHotGasDuct)) return;
		BlockHotGasDuct ductBlk = (BlockHotGasDuct) selfBlk;
		int effMask = getEffectiveOpenMask();

		if(!hollowShellVerified) {
			hollowShellVerified = true;
			// 检查是否仍为全实心旧结构（中心 (0,2,0) 仍是占位格）
			if(worldObj.getBlock(xCoord, yCoord + 2, zCoord) == ductBlk) {
				BlockHotGasDuct.fillHollowShell(worldObj, xCoord, yCoord, zCoord, ductBlk);
			}
			BlockHotGasDuct.syncElbowInnerWall(worldObj, xCoord, yCoord, zCoord, ductBlk, effMask);
			syncedInnerWallMask = effMask;
			return;
		}

		if(effMask != syncedInnerWallMask) {
			BlockHotGasDuct.syncElbowInnerWall(worldObj, xCoord, yCoord, zCoord, ductBlk, effMask);
			syncedInnerWallMask = effMask;
		}
	}

	/**
	 * 扫描本节 3×3×3 内部空间的玩家摆放方块，按所有激活通流轴向的 3×3 截面取最窄处的通流比例 φ ∈ [0, 1]；
	 * 若跨区块导致任意采样格未加载，保留最近一次有效 {@link #openAreaFraction} 且绝不强制加载邻块。
	 */
	public void refreshOpenAreaFraction() {
		if(worldObj == null) {
			openAreaFraction = 1.0F;
			interiorBoundaryUnknown = false;
			return;
		}
		int openMask = getEffectiveOpenMask();
		boolean checkZ = (openMask & (BIT_N | BIT_S)) != 0;
		boolean checkX = (openMask & (BIT_E | BIT_W)) != 0;
		boolean checkY = (openMask & (BIT_U | BIT_D)) != 0;
		if(!checkZ && !checkX && !checkY) checkZ = true;

		double minOpen = 1.0D;

		if(checkZ) {
			for(int rz = -1; rz <= 1; rz++) {
				double blocked = 0.0D;
				for(int rx = -1; rx <= 1; rx++) {
					for(int ry = 1; ry <= 3; ry++) {
						double obs = HotGasNetworkSolver.measureBlockObstructionIfLoaded(worldObj, xCoord + rx, yCoord + ry, zCoord + rz);
						if(obs < 0.0D) {
							interiorBoundaryUnknown = true;
							return;
						}
						blocked += obs;
					}
				}
				double open = Math.max(0.0D, 1.0D - blocked / 9.0D);
				if(open < minOpen) minOpen = open;
			}
		}

		if(checkX) {
			for(int rx = -1; rx <= 1; rx++) {
				double blocked = 0.0D;
				for(int rz = -1; rz <= 1; rz++) {
					for(int ry = 1; ry <= 3; ry++) {
						double obs = HotGasNetworkSolver.measureBlockObstructionIfLoaded(worldObj, xCoord + rx, yCoord + ry, zCoord + rz);
						if(obs < 0.0D) {
							interiorBoundaryUnknown = true;
							return;
						}
						blocked += obs;
					}
				}
				double open = Math.max(0.0D, 1.0D - blocked / 9.0D);
				if(open < minOpen) minOpen = open;
			}
		}

		if(checkY) {
			for(int ry = 1; ry <= 3; ry++) {
				double blocked = 0.0D;
				for(int rx = -1; rx <= 1; rx++) {
					for(int rz = -1; rz <= 1; rz++) {
						double obs = HotGasNetworkSolver.measureBlockObstructionIfLoaded(worldObj, xCoord + rx, yCoord + ry, zCoord + rz);
						if(obs < 0.0D) {
							interiorBoundaryUnknown = true;
							return;
						}
						blocked += obs;
					}
				}
				double open = Math.max(0.0D, 1.0D - blocked / 9.0D);
				if(open < minOpen) minOpen = open;
			}
		}

		interiorBoundaryUnknown = false;
		openAreaFraction = (float) Math.max(0.0D, Math.min(1.0D, minOpen));
	}

	/** 计算管道敞开自由出气口的气柱作用距离（随实际排气量向上延伸，并遇实心方块截断，最高 24 格）。 */
	private double computeFreeOutletReach(ForgeDirection outDir, double exitFlowKgS) {
		double ratio = Math.max(0.0D, exitFlowKgS / 624.0D);
		double reachScale = ratio <= 1.0D
				? (0.35D + 0.65D * ratio)
				: (1.0D + 1.15D * Math.pow(ratio - 1.0D, 0.72D));
		double rawReach = Math.min(24.0D, 6.5D * reachScale);
		int maxStep = (int) Math.ceil(rawReach);
		int cx = xCoord;
		int cy = yCoord + 2;
		int cz = zCoord;
		for(int s = 1; s <= maxStep; s++) {
			int bx = cx + outDir.offsetX * (2 + s);
			int by = cy + outDir.offsetY * (2 + s);
			int bz = cz + outDir.offsetZ * (2 + s);
			if(by < 0 || by > 255 || !worldObj.blockExists(bx, by, bz)) break;
			if(worldObj.getBlock(bx, by, bz).isOpaqueCube()) {
				return Math.max(0.0D, s - 0.5D);
			}
		}
		return rawReach;
	}

	/** 服务端：对管内（及高温敞开出口前）的生物/玩家按实际温度（>150°C）灼烧，并对实体施加按流量定标的气动推力/托举与缓降保护。 */
	private void updateServerInteriorEffects() {
		double fx = 0.5D * (portFlowKgS[2] - portFlowKgS[3]); // E - W
		double fy = 0.5D * (portFlowKgS[4] - portFlowKgS[5]); // U - D
		double fz = 0.5D * (portFlowKgS[1] - portFlowKgS[0]); // S - N
		// 90° 水平转向上弯头中底面封闭(portFlow[5]=0)，补足向上出口分流避免弯头内升力折半
		if(portFlowKgS[4] > 8.0D && fy < portFlowKgS[4] * 0.85D) {
			fy = portFlowKgS[4] * 0.85D;
		}
		double fMag = Math.sqrt(fx * fx + fy * fy + fz * fz);
		double effFlow = Math.max(fMag, nodeFlowKgS);
		boolean hotBurn = nodeTempC > 150.0D;
		boolean hasPush = fMag > 8.0D && effFlow > 8.0D;

		if(hotBurn || hasPush) {
			AxisAlignedBB bore = AxisAlignedBB.getBoundingBox(
					xCoord - 1.45D, yCoord + 0.45D, zCoord - 1.45D,
					xCoord + 2.45D, yCoord + 4.15D, zCoord + 2.45D);
			@SuppressWarnings("unchecked")
			java.util.List<Entity> inside = worldObj.getEntitiesWithinAABB(Entity.class, bore);
			if(!inside.isEmpty()) {
				double ux = hasPush ? (fx / fMag) : 0.0D;
				double uy = hasPush ? (fy / fMag) : 0.0D;
				double uz = hasPush ? (fz / fMag) : 0.0D;
				int fireSecs = nodeTempC >= 350.0D ? 4 : 2;

				for(Entity e : inside) {
					if(e == null || e.isDead) continue;
					if(hotBurn && e instanceof EntityLivingBase) {
						e.setFire(fireSecs);
					}
					if(hasPush) {
						if(e instanceof EntityPlayer) {
							if(uy > 0.2D && effFlow * uy >= 220.0D) {
								e.fallDistance = 0.0F;
							}
						} else {
							TileEntityIndustrialGasTurbine.applyExhaustAirflowForce(e, ux, uy, uz, effFlow, 1.0D);
							e.velocityChanged = true;
						}
					}
				}
			}
		}

		// 敞开自由出气口外侧气柱：高温灼烧、按流量托举/推动非玩家实体、并为上升气柱中的玩家清零摔落距离
		int openMask = getEffectiveOpenMask();
		int freeOutlets = openMask & (~connMask);
		if(freeOutlets == 0) return;

		for(int d = 0; d < ALL_DIRS.length; d++) {
			if((freeOutlets & DIR_BITS[d]) == 0) continue;
			double exitFlow = portFlowKgS[d];
			if(exitFlow <= 10.0D) continue;

			ForgeDirection outDir = ALL_DIRS[d];
			double reach = computeFreeOutletReach(outDir, exitFlow);
			if(reach <= 0.1D) continue;
			double ox = xCoord + 0.5D + outDir.offsetX * 2.5D;
			double oy = yCoord + 2.5D + outDir.offsetY * 2.5D;
			double oz = zCoord + 0.5D + outDir.offsetZ * 2.5D;

			double x1 = ox - (outDir.offsetX == 0 ? 1.9D : 0.2D);
			double x2 = ox + (outDir.offsetX == 0 ? 1.9D : outDir.offsetX * reach);
			double y1 = oy - (outDir.offsetY == 0 ? 1.9D : 0.2D);
			double y2 = oy + (outDir.offsetY == 0 ? 1.9D : outDir.offsetY * reach);
			double z1 = oz - (outDir.offsetZ == 0 ? 1.9D : 0.2D);
			double z2 = oz + (outDir.offsetZ == 0 ? 1.9D : outDir.offsetZ * reach);

			AxisAlignedBB plume = AxisAlignedBB.getBoundingBox(
					Math.min(x1, x2), Math.min(y1, y2), Math.min(z1, z2),
					Math.max(x1, x2), Math.max(y1, y2), Math.max(z1, z2));
			@SuppressWarnings("unchecked")
			java.util.List<Entity> list = worldObj.getEntitiesWithinAABB(Entity.class, plume);
			if(list.isEmpty()) continue;

			int fireSecs = nodeTempC >= 350.0D ? 4 : 2;
			for(Entity e : list) {
				if(e == null || e.isDead) continue;
				double dist = (e.posX - ox) * outDir.offsetX
						+ (e.posY - oy) * outDir.offsetY
						+ (e.posZ - oz) * outDir.offsetZ;
				if(hotBurn && e instanceof EntityLivingBase && dist <= 7.0D) {
					e.setFire(fireSecs);
				}
				double localFlow = exitFlow * TileEntityIndustrialGasTurbine.computeExhaustFalloff(dist, reach);
				if(e instanceof EntityPlayer) {
					if(outDir == ForgeDirection.UP && localFlow >= 220.0D) {
						e.fallDistance = 0.0F;
					}
				} else {
					TileEntityIndustrialGasTurbine.applyExhaustAirflowForce(
							e, outDir.offsetX, outDir.offsetY, outDir.offsetZ, localFlow, 1.0D);
					e.velocityChanged = true;
				}
			}
		}
	}

	/**
	 * 客户端：
	 * 1) 玩家可见范围内（48 格内）在 5×5 管道内部渲染顺流热气/冷雾粒子，并对身处管内的玩家施加向后推力；
	 * 2) 在敞开自由出气口外喷 5×5 尾气粒子并附带顺流推力。
	 */
	private void updateClientAirflowEffects() {
		double cx = xCoord + 0.5D;
		double cy = yCoord + 2.5D;
		double cz = zCoord + 0.5D;
		if(!MakeNTMGreatAgain.proxy.isLocalPlayerWithin(worldObj, cx, cy, cz, 48.0D)) return;

		boolean coolMist = nodeTempC < 150.0D;
		float heatRatio = coolMist ? 0.0F : (float) Math.max(0.0D, Math.min(1.0D, (nodeTempC - 110.0D) / 500.0D));
		boolean hotSpark = !coolMist && nodeTempC >= 350.0D;

		// 1) 管道内部流动粒子 + 管内玩家按实际质量流量顺流推力/托举
		double fx = 0.5D * (portFlowKgS[2] - portFlowKgS[3]); // E - W
		double fy = 0.5D * (portFlowKgS[4] - portFlowKgS[5]); // U - D
		double fz = 0.5D * (portFlowKgS[1] - portFlowKgS[0]); // S - N
		if(portFlowKgS[4] > 8.0D && fy < portFlowKgS[4] * 0.85D) {
			fy = portFlowKgS[4] * 0.85D;
		}
		double fMag = Math.sqrt(fx * fx + fy * fy + fz * fz);
		double effFlow = Math.max(fMag, nodeFlowKgS);

		if(fMag > 8.0D && effFlow > 8.0D) {
			double ux = fx / fMag;
			double uy = fy / fMag;
			double uz = fz / fMag;
			double strength = Math.max(0.0D, Math.min(1.0D, effFlow / 624.0D));

			// 对身处 3×3×3 管腔内的本地玩家施加按流量定标的气动力（排气量越大推力/升力越大，速度平滑封顶）
			MakeNTMGreatAgain.proxy.applyHotGasDuctPushToLocalPlayer(
					worldObj,
					xCoord - 1.45D, yCoord + 0.45D, zCoord - 1.45D,
					xCoord + 2.45D, yCoord + 4.15D, zCoord + 2.45D,
					ux, uy, uz, effFlow, cx, cy, cz, 0.0D);

			// 仅在玩家较近（36 格内）时在管内生成流动粒子，兼顾观感与帧率
			if(openAreaFraction > 0.02F && MakeNTMGreatAgain.proxy.isLocalPlayerWithin(worldObj, cx, cy, cz, 36.0D)) {
				int innerCount = sampleFractionalCount((coolMist ? 1.4D : 2.0D) * strength);
				double speed = (coolMist ? 0.16D : 0.24D) + (coolMist ? 0.28D : 0.52D) * strength;
				// 90° 弯头内腔粒子向内转角方向略微偏置，避免直接在弯弧外侧生成
				int openM = getEffectiveOpenMask();
				double elbowOffX = 0.0D, elbowOffY = 0.0D, elbowOffZ = 0.0D;
				boolean isElbow = false;
				if(Integer.bitCount(openM) == 2
						&& openM != (BIT_N | BIT_S) && openM != (BIT_E | BIT_W) && openM != (BIT_U | BIT_D)) {
					isElbow = true;
					for(int di = 0; di < ALL_DIRS.length; di++) {
						if((openM & DIR_BITS[di]) != 0) {
							elbowOffX += ALL_DIRS[di].offsetX * 0.45D;
							elbowOffY += ALL_DIRS[di].offsetY * 0.45D;
							elbowOffZ += ALL_DIRS[di].offsetZ * 0.45D;
						}
					}
				}
				double spread = isElbow ? 0.85D : 1.25D;
				for(int i = 0; i < innerCount; i++) {
					double px = cx + elbowOffX + (worldObj.rand.nextDouble() * 2.0D - 1.0D) * spread - ux * (isElbow ? 0.45D : 0.9D);
					double py = cy + elbowOffY + (worldObj.rand.nextDouble() * 2.0D - 1.0D) * (isElbow ? 0.85D : 1.20D) - uy * (isElbow ? 0.45D : 0.9D);
					double pz = cz + elbowOffZ + (worldObj.rand.nextDouble() * 2.0D - 1.0D) * spread - uz * (isElbow ? 0.45D : 0.9D);
					double jitterX = (worldObj.rand.nextDouble() - 0.5D) * 0.03D;
					double jitterY = (worldObj.rand.nextDouble() - 0.5D) * 0.03D;
					double jitterZ = (worldObj.rand.nextDouble() - 0.5D) * 0.03D;

					float scale = 0.85F + (float) strength * 0.95F;
					float alpha = (coolMist ? 0.06F : 0.05F) + (coolMist ? 0.09F : 0.13F) * (float) strength;
					int maxAge = isElbow
							? (5 + (int) Math.round((1.0D - strength * 0.3D) * 3.0D))
							: (7 + (int) Math.round((1.0D - strength * 0.4D) * 5.0D));
					boolean spark = hotSpark && i == 0 && (worldObj.getTotalWorldTime() % 5 == 0);

					MakeNTMGreatAgain.proxy.spawnGasTurbineExhaust(
							worldObj, px, py, pz,
							ux * speed + jitterX, uy * speed + jitterY, uz * speed + jitterZ,
							scale, heatRatio, alpha, maxAge, spark, coolMist);
				}
			}
		}

		// 2) 敞开自由出气口的外喷尾气粒子 + 口外玩家推力
		int openMask = getEffectiveOpenMask();
		int freeOutlets = openMask & (~connMask);
		if(freeOutlets == 0) return;

		for(int d = 0; d < ALL_DIRS.length; d++) {
			if((freeOutlets & DIR_BITS[d]) == 0) continue;
			double exitFlow = portFlowKgS[d];
			double strength = Math.max(0.0D, Math.min(1.0D, exitFlow / 624.0D));
			if(strength <= 0.008D) continue;

			ForgeDirection outDir = ALL_DIRS[d];
			double ox = cx + outDir.offsetX * 2.55D;
			double oy = cy + outDir.offsetY * 2.55D;
			double oz = cz + outDir.offsetZ * 2.55D;

			double reach = computeFreeOutletReach(outDir, exitFlow);
			if(reach > 0.1D) {
				double x1 = ox - (outDir.offsetX == 0 ? 1.9D : 0.2D);
				double x2 = ox + (outDir.offsetX == 0 ? 1.9D : outDir.offsetX * reach);
				double y1 = oy - (outDir.offsetY == 0 ? 1.9D : 0.2D);
				double y2 = oy + (outDir.offsetY == 0 ? 1.9D : outDir.offsetY * reach);
				double z1 = oz - (outDir.offsetZ == 0 ? 1.9D : 0.2D);
				double z2 = oz + (outDir.offsetZ == 0 ? 1.9D : outDir.offsetZ * reach);
				MakeNTMGreatAgain.proxy.applyHotGasDuctPushToLocalPlayer(
						worldObj,
						Math.min(x1, x2), Math.min(y1, y2), Math.min(z1, z2),
						Math.max(x1, x2), Math.max(y1, y2), Math.max(z1, z2),
						outDir.offsetX, outDir.offsetY, outDir.offsetZ, exitFlow,
						ox, oy, oz, reach);
			}

			int u1x, u1y, u1z, u2x, u2y, u2z;
			if(outDir.offsetY != 0) {
				u1x = 1; u1y = 0; u1z = 0;
				u2x = 0; u2y = 0; u2z = 1;
			} else {
				ForgeDirection side = outDir.getRotation(ForgeDirection.UP);
				u1x = side.offsetX; u1y = 0; u1z = side.offsetZ;
				u2x = 0; u2y = 1; u2z = 0;
			}

			int count = sampleFractionalCount((coolMist ? 2.2D : 3.0D) * strength);
			for(int i = 0; i < count; i++) {
				double a = (worldObj.rand.nextDouble() * 2.0D - 1.0D) * 1.95D;
				double b = (worldObj.rand.nextDouble() * 2.0D - 1.0D) * 1.95D;

				double px = ox + u1x * a + u2x * b + outDir.offsetX * (worldObj.rand.nextDouble() * 0.35D);
				double py = oy + u1y * a + u2y * b + outDir.offsetY * (worldObj.rand.nextDouble() * 0.35D);
				double pz = oz + u1z * a + u2z * b + outDir.offsetZ * (worldObj.rand.nextDouble() * 0.35D);

				double speed = coolMist ? (0.14D + 0.30D * strength) : (0.18D + 0.95D * strength);
				double spreadA = (a / 1.95D) * speed * 0.045D + (worldObj.rand.nextDouble() - 0.5D) * 0.030D;
				double spreadB = (b / 1.95D) * speed * 0.040D + (worldObj.rand.nextDouble() - 0.5D) * 0.025D;

				double mX = outDir.offsetX * speed + u1x * spreadA + u2x * spreadB;
				double mY = outDir.offsetY * speed + u1y * spreadA + u2y * spreadB + (outDir.offsetY == 0 ? (0.014D + 0.016D * (1.0D - strength)) : 0.0D);
				double mZ = outDir.offsetZ * speed + u1z * spreadA + u2z * spreadB;

				float scale = 1.05F + (float) strength * 1.35F;
				float alpha = (coolMist ? 0.07F : 0.06F) + (coolMist ? 0.11F : 0.16F) * (float) strength;
				int maxAge = (coolMist ? 18 : 12) + (int) Math.round(strength * 14.0D);
				boolean spark = hotSpark && i == 0 && (worldObj.getTotalWorldTime() % 3 == 0);

				MakeNTMGreatAgain.proxy.spawnGasTurbineExhaust(
						worldObj, px, py, pz, mX, mY, mZ, scale, heatRatio, alpha, maxAge, spark, coolMist);
			}
		}
	}

	/**
	 * 判断当前 tick 是否应调用 {@link #networkPackNT(int)}：
	 * <ul>
	 *   <li>连接变更立即同步；</li>
	 *   <li>每 20 tick（{@code worldTime % 20 == 0}）所有坐标的管道统一调用一次，确保与
	 *       {@code TileEntityLoadedBase.networkPackNT} 的 20-tick 去重心跳周期对齐（避免奇数坐标永远被去重丢弃）；</li>
	 *   <li>其余 tick 仍按 {@code x + z} 奇偶交错发送，分摊活跃期网络带宽。</li>
	 * </ul>
	 */
	public static boolean shouldSyncNetwork(boolean maskChanged, long worldTime, int x, int z) {
		return maskChanged || (worldTime % 20L) == 0L || ((worldTime + x + z) & 1L) == 0L;
	}

	@Override
	public void updateEntity() {
		if(worldObj.isRemote) {
			updateClientAirflowEffects();
			return;
		}

		int newMask = computeConnectionMask();
		boolean maskChanged = (newMask != connMask);
		connMask = newMask;
		ensureHollowInterior();

		HotGasNetworkSolver.stepNetworkIfNeeded(this);
		updateServerInteriorEffects();

		// 连接变更立即同步，每 20 tick 全量对齐心跳，其余 tick 按奇偶交错同步
		if(shouldSyncNetwork(maskChanged, worldObj.getTotalWorldTime(), xCoord, zCoord)) {
			this.networkPackNT(100);
		}
	}

	/* ========================== 5×5 排气源 / 接收端契约 ========================== */

	private boolean isPointOnFace(int portX, int portY, int portZ, ForgeDirection face) {
		if(face == null || face == ForgeDirection.UNKNOWN) return false;
		int cx = xCoord;
		int cy = yCoord + 2;
		int cz = zCoord;
		int dx = portX - cx;
		int dy = portY - cy;
		int dz = portZ - cz;
		if(face.offsetX != 0) {
			return dx == face.offsetX * 2 && Math.abs(dy) <= 2 && Math.abs(dz) <= 2;
		}
		if(face.offsetY != 0) {
			return dy == face.offsetY * 2 && Math.abs(dx) <= 2 && Math.abs(dz) <= 2;
		}
		if(face.offsetZ != 0) {
			return dz == face.offsetZ * 2 && Math.abs(dx) <= 2 && Math.abs(dy) <= 2;
		}
		return false;
	}

	@Override
	public boolean isExhaustGasOutletAt(int portX, int portY, int portZ, ForgeDirection outDir) {
		return isPointOnFace(portX, portY, portZ, outDir);
	}

	@Override
	public double getExhaustGasFlowAt(int portX, int portY, int portZ, ForgeDirection outDir) {
		if(!isExhaustGasOutletAt(portX, portY, portZ, outDir)) return 0.0D;
		int idx = HotGasNetworkSolver.dirIndex(outDir);
		if(idx >= 0 && portFlowKgS[idx] > 0.0D) return portFlowKgS[idx];
		return nodeFlowKgS;
	}

	@Override
	public double getExhaustGasTemperatureAt(int portX, int portY, int portZ, ForgeDirection outDir) {
		if(!isExhaustGasOutletAt(portX, portY, portZ, outDir)) return HotGasNetworkSolver.T_AMB_C;
		return nodeTempC;
	}

	@Override
	public double getExhaustGasStrengthAt(int portX, int portY, int portZ, ForgeDirection outDir) {
		if(!isExhaustGasOutletAt(portX, portY, portZ, outDir)) return 0.0D;
		return networkStrength;
	}

	@Override
	public boolean isExhaustGasInletAt(int portX, int portY, int portZ, ForgeDirection gasFlowDir) {
		return gasFlowDir != null && isPointOnFace(portX, portY, portZ, gasFlowDir.getOpposite());
	}

	/* ========================== 同步与存档 ========================== */

	@Override
	public void serialize(io.netty.buffer.ByteBuf buf) {
		super.serialize(buf);
		buf.writeByte(connMask);
		buf.writeByte(defaultAxis);
		buf.writeDouble(nodeFlowKgS);
		buf.writeDouble(nodeTempC);
		buf.writeDouble(wallTempC);
		buf.writeDouble(nodeGaugeKPa);
		buf.writeDouble(nodeDensity);
		buf.writeFloat(openAreaFraction);
		buf.writeFloat(networkStrength);
		buf.writeShort(networkSourceCount);
		buf.writeShort(networkSinkCount);
		buf.writeShort(networkDuctCount);
		for(int i = 0; i < 6; i++) {
			buf.writeFloat((float) portFlowKgS[i]);
		}
	}

	@Override
	public void deserialize(io.netty.buffer.ByteBuf buf) {
		super.deserialize(buf);
		connMask = buf.readByte() & 0x3F;
		defaultAxis = buf.readByte();
		nodeFlowKgS = buf.readDouble();
		nodeTempC = buf.readDouble();
		wallTempC = buf.readDouble();
		nodeGaugeKPa = buf.readDouble();
		nodeDensity = buf.readDouble();
		openAreaFraction = buf.readFloat();
		networkStrength = buf.readFloat();
		networkSourceCount = buf.readShort();
		networkSinkCount = buf.readShort();
		networkDuctCount = buf.readShort();
		for(int i = 0; i < 6; i++) {
			portFlowKgS[i] = buf.readFloat();
		}
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		nbt.setInteger("connMask", connMask);
		nbt.setByte("defaultAxis", defaultAxis);
		nbt.setDouble("gasMassKg", gasMassKg);
		nbt.setDouble("gasEnergyJ", gasEnergyJ);
		nbt.setDouble("wallTempC", wallTempC);
		nbt.setDouble("nodeFlowKgS", nodeFlowKgS);
		nbt.setFloat("openAreaFraction", openAreaFraction);
		nbt.setFloat("networkStrength", networkStrength);
		nbt.setInteger("networkSourceCount", networkSourceCount);
		nbt.setInteger("networkSinkCount", networkSinkCount);
		nbt.setInteger("networkDuctCount", networkDuctCount);
		for(int i = 0; i < 6; i++) {
			nbt.setDouble("portFlow_" + i, portFlowKgS[i]);
			if(lastValidMouthOpenFrac[i] >= 0.0F) {
				nbt.setFloat("mouthOpen_" + i, lastValidMouthOpenFrac[i]);
			}
		}
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		connMask = nbt.getInteger("connMask") & 0x3F;
		defaultAxis = nbt.getByte("defaultAxis");
		double m = nbt.hasKey("gasMassKg") ? nbt.getDouble("gasMassKg") : HotGasNetworkSolver.AMBIENT_MASS;
		double u = nbt.hasKey("gasEnergyJ") ? nbt.getDouble("gasEnergyJ") : HotGasNetworkSolver.AMBIENT_ENERGY;
		gasMassKg = (m > 1.0D && !Double.isNaN(m)) ? m : HotGasNetworkSolver.AMBIENT_MASS;
		gasEnergyJ = (u > 1000.0D && !Double.isNaN(u)) ? u : HotGasNetworkSolver.AMBIENT_ENERGY;
		double wt = nbt.hasKey("wallTempC") ? nbt.getDouble("wallTempC") : HotGasNetworkSolver.tempC(gasMassKg, gasEnergyJ);
		wallTempC = Double.isNaN(wt) ? HotGasNetworkSolver.T_AMB_C : Math.max(-50.0D, Math.min(2200.0D, wt));
		if(nbt.hasKey("nodeFlowKgS")) {
			double nf = nbt.getDouble("nodeFlowKgS");
			nodeFlowKgS = (Double.isNaN(nf) || Double.isInfinite(nf)) ? 0.0D : Math.max(0.0D, nf);
		} else {
			nodeFlowKgS = 0.0D;
		}
		if(nbt.hasKey("openAreaFraction")) {
			float savedArea = nbt.getFloat("openAreaFraction");
			openAreaFraction = Float.isNaN(savedArea) ? 1.0F : Math.max(0.0F, Math.min(1.0F, savedArea));
		} else {
			openAreaFraction = 1.0F;
		}
		if(nbt.hasKey("networkStrength")) {
			float ns = nbt.getFloat("networkStrength");
			networkStrength = Float.isNaN(ns) ? 0.0F : Math.max(0.0F, Math.min(1.0F, ns));
		} else {
			networkStrength = 0.0F;
		}
		networkSourceCount = nbt.hasKey("networkSourceCount") ? Math.max(0, nbt.getInteger("networkSourceCount")) : 0;
		networkSinkCount = nbt.hasKey("networkSinkCount") ? Math.max(0, nbt.getInteger("networkSinkCount")) : 0;
		networkDuctCount = nbt.hasKey("networkDuctCount") ? Math.max(1, nbt.getInteger("networkDuctCount")) : 1;
		for(int i = 0; i < 6; i++) {
			double f = nbt.hasKey("portFlow_" + i) ? nbt.getDouble("portFlow_" + i) : 0.0D;
			portFlowKgS[i] = Double.isNaN(f) ? 0.0D : f;
			if(nbt.hasKey("mouthOpen_" + i)) {
				float mo = nbt.getFloat("mouthOpen_" + i);
				lastValidMouthOpenFrac[i] = (Float.isNaN(mo) || mo < 0.0F) ? -1.0F : Math.max(0.0F, Math.min(1.0F, mo));
			} else {
				lastValidMouthOpenFrac[i] = -1.0F;
			}
		}
		nodeTempC = HotGasNetworkSolver.tempC(gasMassKg, gasEnergyJ);
		nodeGaugeKPa = HotGasNetworkSolver.gaugePressureKPa(gasMassKg, gasEnergyJ);
		nodeDensity = HotGasNetworkSolver.density(gasMassKg);
	}

	@Override
	public Packet getDescriptionPacket() {
		NBTTagCompound nbt = new NBTTagCompound();
		this.writeToNBT(nbt);
		// 初始描述包补齐与网络包完全一致的实时显示状态，避免稳态下后进服客户端拿到缺省值
		nbt.setDouble("syncNodeTempC", nodeTempC);
		nbt.setDouble("syncNodeGaugeKPa", nodeGaugeKPa);
		nbt.setDouble("syncNodeDensity", nodeDensity);
		return new S35PacketUpdateTileEntity(this.xCoord, this.yCoord, this.zCoord, 0, nbt);
	}

	@Override
	public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity packet) {
		NBTTagCompound nbt = packet.func_148857_g();
		this.readFromNBT(nbt);
		if(nbt.hasKey("syncNodeTempC")) {
			double tc = nbt.getDouble("syncNodeTempC");
			if(!Double.isNaN(tc) && !Double.isInfinite(tc)) nodeTempC = tc;
		}
		if(nbt.hasKey("syncNodeGaugeKPa")) {
			double gp = nbt.getDouble("syncNodeGaugeKPa");
			if(!Double.isNaN(gp) && !Double.isInfinite(gp)) nodeGaugeKPa = gp;
		}
		if(nbt.hasKey("syncNodeDensity")) {
			double dn = nbt.getDouble("syncNodeDensity");
			if(!Double.isNaN(dn) && !Double.isInfinite(dn)) nodeDensity = dn;
		}
	}

	@Override
	public AxisAlignedBB getRenderBoundingBox() {
		return AxisAlignedBB.getBoundingBox(xCoord - 3, yCoord - 1, zCoord - 3, xCoord + 4, yCoord + 6, zCoord + 4);
	}
}
