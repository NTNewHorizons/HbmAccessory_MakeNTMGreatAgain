package com.makentmgreatagain.tileentity;

import api.hbm.redstoneoverradio.IRORValueProvider;
import com.makentmgreatagain.util.AddonRedstoneHelper;

import com.hbm.blocks.BlockDummyable;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.tileentity.TileEntityMachineBase;
import com.hbm.tileentity.TilePort;
import com.hbm.tileentity.TilePort.PortDef;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.api.IExhaustGasSink;
import com.makentmgreatagain.api.IExhaustGasSource;
import com.makentmgreatagain.blocks.BlockHeatRecoverySteamGenerator;
import com.makentmgreatagain.gas.HotGasNetworkSolver;

import api.hbm.fluidmk2.IFluidStandardTransceiverMK2;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 余热锅炉（HRSG，7×11×20 无 GUI 多方块）。
 *
 * <h3>气侧串联与换热机制（2026.12.05 规范）</h3>
 * <ul>
 *   <li>串联拓扑：{@code 热端入口腔 (z=-9) -> 换热段 (ζ_HX=2.11，以热端入口密度参考) -> 冷端出口腔 (z=+10) -> 冷端 5×5 管道或直接大气排气 (ζ_out=1.00)}；</li>
 *   <li>锅体温度 {@link #bodyTempC} 初始 20 °C，热容 C_b = 16.34 MJ/K，向 T* = clamp(T_in-25°C, 20°C, 300°C) 以 8 s 时间常数吸热升温，断热按 90 s 缓慢回落；</li>
 *   <li>160 °C 开始出汽，260 °C 满产汽能力；给水不足或蒸汽空间受限时，余热随尾气 {@link #tailTempC} 排向冷端；</li>
 *   <li>按 k_H = 0.122395 TU/J 换算：100 mB 水 → 1,000 mB 热蒸汽（1 : 10），满载 610 °C、624 kg/s 约产 95,468 mB/t 热蒸汽；</li>
 *   <li>底部两侧接口仅输入水，上方汽包两端接口仅输出热蒸汽，冷端 5×5 口既可直接排向大气（附轻微风推力），也可接 5×5 余热管道继续引排。</li>
 * </ul>
 */
public class TileEntityHeatRecoverySteamGenerator extends TileEntityMachineBase
		implements IFluidStandardTransceiverMK2, api.hbm.fluidmk2.IFluidConnectorMK2, IExhaustGasSink, IExhaustGasSource, IRORValueProvider {

	private int lastComparator = -1;

	/** 整数倍流体储罐容量（满载 ~9,547 mB/t 水 → ~95,468 mB/t 热蒸汽，提供约 6.7 s 稳态缓冲） */
	public static final int WATER_CAPACITY = 1_280_000;
	public static final int HOTSTEAM_CAPACITY = 12_800_000;
	/** 换热体积比：100 mB 水 -> 1,000 mB 热蒸汽（1 : 10） */
	public static final int STEAM_PER_WATER_MB = 10;

	/** tanks[0] = 给水输入罐；tanks[1] = 热蒸汽输出罐 */
	public FluidTank[] tanks = new FluidTank[] {
		new FluidTank(Fluids.WATER, WATER_CAPACITY),
		new FluidTank(Fluids.HOTSTEAM, HOTSTEAM_CAPACITY)
	};

	/** 热端入口腔 & 冷端出口腔气体状态（各按标准 101.25 m³ 腔室保存质量 kg 与内能 J） */
	public double inletMassKg = HotGasNetworkSolver.AMBIENT_MASS;
	public double inletEnergyJ = HotGasNetworkSolver.AMBIENT_ENERGY;
	public double outletMassKg = HotGasNetworkSolver.AMBIENT_MASS;
	public double outletEnergyJ = HotGasNetworkSolver.AMBIENT_ENERGY;

	/** 串联气路实时质量流量（kg/s） */
	public double inletFlowKgS;
	public double hxFlowKgS;
	public double hxFlowAvgKgS;
	public double coldExitFlowKgS;

	/** 同步到客户端的气体压力/温度与锅体状态 */
	public boolean exhaustConnected;
	public boolean coldDuctConnected;
	public float coldOutletOpenFraction = 1.0F;
	public boolean hasValidColdOutletOpen;
	public boolean coldOutletBoundaryUnknown;
	public double inletTempC = HotGasNetworkSolver.T_AMB_C;
	public double inletGaugeKPa;
	public double outletTempC = HotGasNetworkSolver.T_AMB_C;
	public double outletGaugeKPa;
	/** 锅体温度 T_b（°C，初始 20 °C，160 °C 起汽，260 °C 满产汽） */
	public double bodyTempC = HotGasNetworkSolver.T_AMB_C;
	/** 经换热段后的实时尾气温度 T_tail（°C） */
	public double tailTempC = HotGasNetworkSolver.T_AMB_C;

	/** 上一 tick 实际耗水 / 产热蒸汽（mB/t），供 HUD 实时展示 */
	public double lastWaterUsed;
	public double lastSteamProduced;

	private double waterAcc;

	/** 供 {@link HotGasNetworkSolver} 按 tick 去重 */
	public long lastGasSimTick = -1L;

	private TilePort[] waterInPorts;
	private TilePort[] steamOutPorts;

	public TileEntityHeatRecoverySteamGenerator() {
		super(0);
	}

	@Override
	public String getName() {
		return "container.heat_recovery_steam_generator";
	}

	/** 返回本机气流前进方向（朝南基准 SOUTH 为 +Z，热气从 -Z 入口流入、+Z 冷端流出）。 */
	public ForgeDirection getFlowDirection() {
		ForgeDirection dir = ForgeDirection.getOrientation(this.getBlockMetadata() - BlockDummyable.offset);
		if(dir == ForgeDirection.NORTH || dir == ForgeDirection.SOUTH
				|| dir == ForgeDirection.WEST || dir == ForgeDirection.EAST) {
			return dir;
		}
		return ForgeDirection.UNKNOWN;
	}

	/** 当前锅体产汽能力系数 b ∈ [0, 1]（160 °C 起汽，260 °C 满载）。 */
	public double getSteamWarmupFactor() {
		return Math.max(0.0D, Math.min(1.0D,
				(bodyTempC - HotGasNetworkSolver.HRSG_STEAM_START_C) / HotGasNetworkSolver.HRSG_STEAM_SPAN_K));
	}

	/** 由 {@link HotGasNetworkSolver} 在每 tick 子步结束后提交本 tick 耗水与产汽总量（mB/t）。 */
	public void commitTickSteam(double waterUsedMb, double steamMadeMb) {
		lastWaterUsed = Math.max(0.0D, waterUsedMb);
		lastSteamProduced = Math.max(0.0D, steamMadeMb);

		if(waterUsedMb <= 0.0D) {
			if(tanks[0].getFill() <= 0 || hxFlowAvgKgS <= 0.1D) {
				waterAcc = 0.0D;
			}
			return;
		}

		waterAcc += waterUsedMb;
		int whole = (int) Math.floor(waterAcc);
		if(whole > 0) {
			int steamSpace = Math.max(0, tanks[1].getMaxFill() - tanks[1].getFill());
			int maxBySteam = steamSpace / STEAM_PER_WATER_MB;
			int maxByWater = tanks[0].getFill();
			int actual = Math.min(whole, Math.min(maxByWater, maxBySteam));
			if(actual > 0) {
				waterAcc -= actual;
				tanks[0].setFill(tanks[0].getFill() - actual);
				tanks[1].setFill(tanks[1].getFill() + actual * STEAM_PER_WATER_MB);
			}
			if(waterAcc > 4.0D) waterAcc = 0.0D;
		}
	}

	/* ========================== 分离式流体端口（底口只进水 / 顶口只出热蒸汽） ========================== */

	private void updateSeparateFluidPorts() {
		if(waterInPorts == null || steamOutPorts == null) {
			if(!(this.getBlockType() instanceof BlockHeatRecoverySteamGenerator)) return;
			ForgeDirection dir = getFlowDirection();
			if(dir == ForgeDirection.UNKNOWN) return;
			BlockHeatRecoverySteamGenerator block = (BlockHeatRecoverySteamGenerator) this.getBlockType();

			int[][] wRel = block.getWaterPortsAtCore(dir);
			waterInPorts = new TilePort[wRel.length];
			for(int i = 0; i < wRel.length; i++) {
				PortDef def = PortDef.make(xCoord + wRel[i][0], yCoord + wRel[i][1], zCoord + wRel[i][2],
						ForgeDirection.getOrientation(wRel[i][3]));
				waterInPorts[i] = new TilePort()
						.setupOwner(this)
						.setupPort(def)
						.setupType(Fluids.WATER.getNetworkProvider());
			}

			int[][] sRel = block.getSteamPortsAtCore(dir);
			steamOutPorts = new TilePort[sRel.length];
			for(int i = 0; i < sRel.length; i++) {
				PortDef def = PortDef.make(xCoord + sRel[i][0], yCoord + sRel[i][1], zCoord + sRel[i][2],
						ForgeDirection.getOrientation(sRel[i][3]));
				steamOutPorts[i] = new TilePort()
						.setupOwner(this)
						.setupPort(def)
						.setupType(Fluids.HOTSTEAM.getNetworkProvider());
			}
		}

		for(TilePort port : waterInPorts) port.update(worldObj);
		for(TilePort port : waterInPorts) {
			if(!port.needsRebuild) port.checkSubscribe(worldObj);
		}

		for(TilePort port : steamOutPorts) port.update(worldObj);
		for(TilePort port : steamOutPorts) {
			if(!port.needsRebuild) port.checkProvide(worldObj);
		}
	}

	private void disableSeparateFluidPorts() {
		if(waterInPorts != null) {
			for(TilePort port : waterInPorts) port.disableIfPresent(worldObj);
			waterInPorts = null;
		}
		if(steamOutPorts != null) {
			for(TilePort port : steamOutPorts) port.disableIfPresent(worldObj);
			steamOutPorts = null;
		}
	}

	@Override
	public void onChunkUnload() {
		disableSeparateFluidPorts();
		super.onChunkUnload();
	}

	@Override
	public void invalidate() {
		disableSeparateFluidPorts();
		super.invalidate();
	}

	/* ========================== 5×5 热端入口 (IExhaustGasSink) & 冷端出口 (IExhaustGasSource) ========================== */

	@Override
	public boolean isExhaustGasInletAt(int portX, int portY, int portZ, ForgeDirection gasFlowDir) {
		ForgeDirection dir = getFlowDirection();
		if(dir == ForgeDirection.UNKNOWN || gasFlowDir != dir) return false;
		// 热气入口 5×5 截面中心在核心沿 -dir 偏移 9 格、高度 +2 处
		int cx = xCoord - dir.offsetX * 9;
		int cy = yCoord + 2;
		int cz = zCoord - dir.offsetZ * 9;
		int axial = (portX - cx) * dir.offsetX + (portZ - cz) * dir.offsetZ;
		if(axial != 0) return false;
		ForgeDirection side = dir.getRotation(ForgeDirection.UP);
		int lat = Math.abs((portX - cx) * side.offsetX + (portZ - cz) * side.offsetZ);
		return lat <= 2 && Math.abs(portY - cy) <= 2;
	}

	@Override
	public boolean isExhaustGasOutletAt(int portX, int portY, int portZ, ForgeDirection outDir) {
		ForgeDirection dir = getFlowDirection();
		if(dir == ForgeDirection.UNKNOWN || outDir != dir) return false;
		// 冷端出口 5×5 截面中心在核心沿 +dir 偏移 10 格、高度 +2 处
		int cx = xCoord + dir.offsetX * 10;
		int cy = yCoord + 2;
		int cz = zCoord + dir.offsetZ * 10;
		int axial = (portX - cx) * dir.offsetX + (portZ - cz) * dir.offsetZ;
		if(axial != 0) return false;
		ForgeDirection side = dir.getRotation(ForgeDirection.UP);
		int lat = Math.abs((portX - cx) * side.offsetX + (portZ - cz) * side.offsetZ);
		return lat <= 2 && Math.abs(portY - cy) <= 2;
	}

	@Override
	public double getExhaustGasFlowAt(int portX, int portY, int portZ, ForgeDirection outDir) {
		return isExhaustGasOutletAt(portX, portY, portZ, outDir) ? Math.max(0.0D, coldExitFlowKgS) : 0.0D;
	}

	@Override
	public double getExhaustGasTemperatureAt(int portX, int portY, int portZ, ForgeDirection outDir) {
		return isExhaustGasOutletAt(portX, portY, portZ, outDir) ? outletTempC : HotGasNetworkSolver.T_AMB_C;
	}

	@Override
	public double getExhaustGasStrengthAt(int portX, int portY, int portZ, ForgeDirection outDir) {
		if(!isExhaustGasOutletAt(portX, portY, portZ, outDir)) return 0.0D;
		return Math.max(0.0D, Math.min(1.0D, Math.max(0.0D, coldExitFlowKgS) / 624.0D));
	}

	/* ========================== 主循环 ========================== */

	@Override
	public void updateEntity() {
		if(worldObj.isRemote) {
			updateClientColdVent();
			return;
		}

		// 罐型与整数倍容量自愈（兼容旧存档自动升级至 1,280,000 / 12,800,000 mB）
		if(tanks[0].getTankType() != Fluids.WATER) tanks[0].setTankType(Fluids.WATER);
		if(tanks[1].getTankType() != Fluids.HOTSTEAM) tanks[1].setTankType(Fluids.HOTSTEAM);
		if(tanks[0].getMaxFill() != WATER_CAPACITY) tanks[0].changeTankSize(WATER_CAPACITY);
		if(tanks[1].getMaxFill() != HOTSTEAM_CAPACITY) tanks[1].changeTankSize(HOTSTEAM_CAPACITY);

		updateSeparateFluidPorts();
		HotGasNetworkSolver.stepNetworkIfNeeded(this);
		updateServerColdVentPush();

		if((worldObj.getTotalWorldTime() & 1L) == 0L) {
			this.networkPackNT(80);
		}
		int cmp = getComparatorValue();
		if(cmp != this.lastComparator) {
			this.lastComparator = cmp;
			AddonRedstoneHelper.notifyPorts(worldObj, xCoord, yCoord, zCoord, this.getBlockType(), null);
		}
		if(worldObj.getTotalWorldTime() % 20 == 0) markDirty();
	}

	/** 计算冷端 5×5 出口的微风推力可达距离（遇实体方块阻挡自动截断，最大 7 格）。 */
	private double computeColdVentReach(ForgeDirection dir, double intensity) {
		double rawReach = 7.0D * (0.40D + 0.60D * intensity);
		int maxStep = (int) Math.ceil(rawReach);
		int cy = yCoord + 2;
		for(int s = 1; s <= maxStep; s++) {
			int bx = xCoord + dir.offsetX * (10 + s);
			int bz = zCoord + dir.offsetZ * (10 + s);
			if(!worldObj.blockExists(bx, cy, bz)) break;
			if(worldObj.getBlock(bx, cy, bz).isOpaqueCube()) {
				return Math.max(0.0D, s - 1.0D);
			}
		}
		return rawReach;
	}

	/** 服务端：未接冷端管道时对冷端出口前方非玩家实体施加轻微风力推力（无伤害无燃烧）。 */
	private void updateServerColdVentPush() {
		if(coldDuctConnected || coldOutletOpenFraction <= 0.01F || coldExitFlowKgS <= 5.0D) return;
		ForgeDirection dir = getFlowDirection();
		if(dir == ForgeDirection.UNKNOWN) return;

		double intensity = Math.max(0.10D, Math.min(1.0D, coldExitFlowKgS / 624.0D));
		double maxDist = computeColdVentReach(dir, intensity);
		if(maxDist <= 0.1D) return;

		ForgeDirection side = dir.getRotation(ForgeDirection.UP);
		double ox = xCoord + 0.5D + dir.offsetX * 10.6D;
		double oz = zCoord + 0.5D + dir.offsetZ * 10.6D;

		double x1 = ox - dir.offsetX * 0.6D - side.offsetX * 2.4D;
		double x2 = ox + dir.offsetX * maxDist + side.offsetX * 2.4D;
		double z1 = oz - dir.offsetZ * 0.6D - side.offsetZ * 2.4D;
		double z2 = oz + dir.offsetZ * maxDist + side.offsetZ * 2.4D;
		AxisAlignedBB zone = AxisAlignedBB.getBoundingBox(
				Math.min(x1, x2), yCoord, Math.min(z1, z2),
				Math.max(x1, x2), yCoord + 5.0D, Math.max(z1, z2));

		@SuppressWarnings("unchecked")
		java.util.List<Entity> entities = worldObj.getEntitiesWithinAABB(Entity.class, zone);
		if(entities.isEmpty()) return;

		double ventFlowKgS = coldExitFlowKgS * 0.28D;
		for(Entity e : entities) {
			if(e == null || e.isDead || e instanceof EntityPlayer) continue;
			double dist = (e.posX - ox) * dir.offsetX + (e.posZ - oz) * dir.offsetZ;
			double lat = Math.abs((e.posX - ox) * side.offsetX + (e.posZ - oz) * side.offsetZ);
			if(dist < -0.6D || dist > maxDist || lat > 2.4D) continue;
			double effFlow = ventFlowKgS * TileEntityIndustrialGasTurbine.computeExhaustFalloff(dist, maxDist);
			TileEntityIndustrialGasTurbine.applyExhaustAirflowForce(e, dir.offsetX, 0.0D, dir.offsetZ, effFlow, 1.0D);
			e.velocityChanged = true;
		}
	}

	/** 未接冷端管道时在冷端 5×5 出口持续排出降温尾气/淡白热雾，并附带轻微推力（无伤害无燃烧）。 */
	private void updateClientColdVent() {
		if(coldDuctConnected || coldOutletOpenFraction <= 0.01F || coldExitFlowKgS <= 5.0D) return;
		ForgeDirection dir = getFlowDirection();
		if(dir == ForgeDirection.UNKNOWN) return;

		ForgeDirection side = dir.getRotation(ForgeDirection.UP);
		double intensity = Math.max(0.10D, Math.min(1.0D, coldExitFlowKgS / 624.0D));
		double ox = xCoord + 0.5D + dir.offsetX * 10.6D;
		double oy = yCoord + 2.5D;
		double oz = zCoord + 0.5D + dir.offsetZ * 10.6D;

		double maxDist = computeColdVentReach(dir, intensity);
		if(maxDist > 0.1D) {
			MakeNTMGreatAgain.proxy.applyGasTurbineExhaustToLocalPlayer(
					worldObj, ox, oy, oz, dir.offsetX, dir.offsetZ, side.offsetX, side.offsetZ,
					maxDist, coldExitFlowKgS * 0.28D, 0.0D, false);
		}

		double rate = 2.0D * intensity;
		int count = (int) Math.floor(rate);
		if(worldObj.rand.nextDouble() < (rate - count)) count++;
		if(count <= 0) return;

		boolean coolMist = outletTempC < 220.0D;
		float heatRatio = coolMist ? 0.0F : (float) Math.max(0.0D, Math.min(1.0D, (outletTempC - 110.0D) / 500.0D));

		for(int i = 0; i < count; i++) {
			double latOff = (worldObj.rand.nextDouble() * 2.0D - 1.0D) * 1.85D;
			double yOff = (worldObj.rand.nextDouble() * 2.0D - 1.0D) * 1.75D;
			double speed = 0.10D + 0.18D * intensity;

			MakeNTMGreatAgain.proxy.spawnGasTurbineExhaust(
					worldObj,
					ox + side.offsetX * latOff, oy + yOff, oz + side.offsetZ * latOff,
					dir.offsetX * speed, 0.025D + worldObj.rand.nextDouble() * 0.020D, dir.offsetZ * speed,
					1.05F + 0.75F * (float) intensity, heatRatio, 0.07F + 0.10F * (float) intensity,
					22 + (int) Math.round(intensity * 10.0D), false, coolMist);
		}
	}

	/* ========================== 流体收发接口 ========================== */

	@Override
	public FluidTank[] getAllTanks() {
		return tanks;
	}

	@Override
	public FluidTank[] getReceivingTanks() {
		return new FluidTank[] { tanks[0] };
	}

	@Override
	public FluidTank[] getSendingTanks() {
		return new FluidTank[] { tanks[1] };
	}

	@Override
	public boolean canConnect(FluidType type, ForgeDirection dir) {
		return type == Fluids.WATER || type == Fluids.HOTSTEAM;
	}

	/* ========================== 同步与存档 ========================== */

	@Override
	public void serialize(io.netty.buffer.ByteBuf buf) {
		super.serialize(buf);
		buf.writeBoolean(exhaustConnected);
		buf.writeBoolean(coldDuctConnected);
		buf.writeFloat(coldOutletOpenFraction);
		buf.writeDouble(inletFlowKgS);
		buf.writeDouble(hxFlowAvgKgS);
		buf.writeDouble(coldExitFlowKgS);
		buf.writeDouble(inletTempC);
		buf.writeDouble(inletGaugeKPa);
		buf.writeDouble(outletTempC);
		buf.writeDouble(outletGaugeKPa);
		buf.writeDouble(bodyTempC);
		buf.writeDouble(tailTempC);
		buf.writeDouble(lastWaterUsed);
		buf.writeDouble(lastSteamProduced);
		tanks[0].serialize(buf);
		tanks[1].serialize(buf);
	}

	@Override
	public void deserialize(io.netty.buffer.ByteBuf buf) {
		super.deserialize(buf);
		exhaustConnected = buf.readBoolean();
		coldDuctConnected = buf.readBoolean();
		coldOutletOpenFraction = buf.readFloat();
		inletFlowKgS = buf.readDouble();
		hxFlowAvgKgS = buf.readDouble();
		coldExitFlowKgS = buf.readDouble();
		inletTempC = buf.readDouble();
		inletGaugeKPa = buf.readDouble();
		outletTempC = buf.readDouble();
		outletGaugeKPa = buf.readDouble();
		bodyTempC = buf.readDouble();
		tailTempC = buf.readDouble();
		lastWaterUsed = buf.readDouble();
		lastSteamProduced = buf.readDouble();
		tanks[0].deserialize(buf);
		tanks[1].deserialize(buf);
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		nbt.setDouble("inletMassKg", inletMassKg);
		nbt.setDouble("inletEnergyJ", inletEnergyJ);
		nbt.setDouble("outletMassKg", outletMassKg);
		nbt.setDouble("outletEnergyJ", outletEnergyJ);
		nbt.setDouble("hxFlowKgS", hxFlowKgS);
		nbt.setDouble("coldExitFlowKgS", coldExitFlowKgS);
		nbt.setDouble("bodyTempC", bodyTempC);
		if(hasValidColdOutletOpen) {
			nbt.setFloat("coldOutletOpenFraction", coldOutletOpenFraction);
		}
		tanks[0].writeToNBT(nbt, "tank0");
		tanks[1].writeToNBT(nbt, "tank1");
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		double im = nbt.hasKey("inletMassKg") ? nbt.getDouble("inletMassKg") : HotGasNetworkSolver.AMBIENT_MASS;
		double iu = nbt.hasKey("inletEnergyJ") ? nbt.getDouble("inletEnergyJ") : HotGasNetworkSolver.AMBIENT_ENERGY;
		double om = nbt.hasKey("outletMassKg") ? nbt.getDouble("outletMassKg") : HotGasNetworkSolver.AMBIENT_MASS;
		double ou = nbt.hasKey("outletEnergyJ") ? nbt.getDouble("outletEnergyJ") : HotGasNetworkSolver.AMBIENT_ENERGY;
		inletMassKg = (im > 1.0D && !Double.isNaN(im)) ? im : HotGasNetworkSolver.AMBIENT_MASS;
		inletEnergyJ = (iu > 1000.0D && !Double.isNaN(iu)) ? iu : HotGasNetworkSolver.AMBIENT_ENERGY;
		outletMassKg = (om > 1.0D && !Double.isNaN(om)) ? om : HotGasNetworkSolver.AMBIENT_MASS;
		outletEnergyJ = (ou > 1000.0D && !Double.isNaN(ou)) ? ou : HotGasNetworkSolver.AMBIENT_ENERGY;
		hxFlowKgS = nbt.hasKey("hxFlowKgS") ? nbt.getDouble("hxFlowKgS") : 0.0D;
		coldExitFlowKgS = nbt.hasKey("coldExitFlowKgS") ? nbt.getDouble("coldExitFlowKgS") : 0.0D;
		if(nbt.hasKey("coldOutletOpenFraction")) {
			float co = nbt.getFloat("coldOutletOpenFraction");
			if(!Float.isNaN(co) && co >= 0.0F) {
				coldOutletOpenFraction = Math.max(0.0F, Math.min(1.0F, co));
				hasValidColdOutletOpen = true;
			}
		} else {
			hasValidColdOutletOpen = false;
		}
		double tb = nbt.hasKey("bodyTempC") ? nbt.getDouble("bodyTempC") : HotGasNetworkSolver.T_AMB_C;
		bodyTempC = (Double.isNaN(tb) || tb < HotGasNetworkSolver.T_AMB_C) ? HotGasNetworkSolver.T_AMB_C : Math.min(HotGasNetworkSolver.HRSG_BODY_MAX_TEMP_C, tb);
		inletTempC = HotGasNetworkSolver.tempC(inletMassKg, inletEnergyJ);
		inletGaugeKPa = HotGasNetworkSolver.gaugePressureKPa(inletMassKg, inletEnergyJ);
		outletTempC = HotGasNetworkSolver.tempC(outletMassKg, outletEnergyJ);
		outletGaugeKPa = HotGasNetworkSolver.gaugePressureKPa(outletMassKg, outletEnergyJ);
		tailTempC = outletTempC;
		tanks[0].readFromNBT(nbt, "tank0");
		tanks[1].readFromNBT(nbt, "tank1");
		if(tanks[0].getTankType() != Fluids.WATER) tanks[0].setTankType(Fluids.WATER);
		if(tanks[1].getTankType() != Fluids.HOTSTEAM) tanks[1].setTankType(Fluids.HOTSTEAM);
		if(tanks[0].getMaxFill() != WATER_CAPACITY) tanks[0].changeTankSize(WATER_CAPACITY);
		if(tanks[1].getMaxFill() != HOTSTEAM_CAPACITY) tanks[1].changeTankSize(HOTSTEAM_CAPACITY);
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

	@Override
	public AxisAlignedBB getRenderBoundingBox() {
		return AxisAlignedBB.getBoundingBox(xCoord - 11, yCoord - 1, zCoord - 11, xCoord + 12, yCoord + 12, zCoord + 12);
	}

	public int getComparatorValue() {
		return AddonRedstoneHelper.calcComparator(tanks[1].getFill(), tanks[1].getMaxFill());
	}

	@Override
	public String[] getFunctionInfo() {
		return new String[] {
			PREFIX_VALUE + "water",
			PREFIX_VALUE + "hotsteam",
			PREFIX_VALUE + "flow"
		};
	}

	@Override
	public String provideRORValue(String name) {
		if((PREFIX_VALUE + "water").equals(name)) return Integer.toString(tanks[0].getFill());
		if((PREFIX_VALUE + "hotsteam").equals(name)) return Integer.toString(tanks[1].getFill());
		if((PREFIX_VALUE + "flow").equals(name)) return Integer.toString((int) Math.round(this.coldExitFlowKgS));
		return null;
	}
}
