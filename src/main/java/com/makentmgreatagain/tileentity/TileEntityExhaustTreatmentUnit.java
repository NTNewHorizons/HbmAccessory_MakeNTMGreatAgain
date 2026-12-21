package com.makentmgreatagain.tileentity;

import api.hbm.redstoneoverradio.IRORValueProvider;
import com.makentmgreatagain.util.AddonRedstoneHelper;

import com.hbm.blocks.BlockDummyable;
import com.hbm.handler.pollution.PollutionHandler;
import com.hbm.handler.pollution.PollutionHandler.PollutionType;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.tileentity.TileEntityMachineBase;
import com.hbm.tileentity.TilePort;
import com.hbm.tileentity.TilePort.PortDef;
import com.hbm.tileentity.network.TileEntityPipeBaseNT;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.api.IExhaustGasSink;
import com.makentmgreatagain.api.IExhaustGasSource;
import com.makentmgreatagain.blocks.BlockExhaustTreatmentUnit;
import com.makentmgreatagain.gas.HotGasNetworkSolver;
import com.makentmgreatagain.init.ModFluids;

import api.hbm.fluidmk2.IFluidConnectorMK2;
import api.hbm.fluidmk2.IFluidStandardTransceiverMK2;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 尾气处理装置核心格（11×12×12 无 GUI 多方块）。
 *
 * <h3>气侧串联与湿法脱硫机制</h3>
 * <ul>
 *   <li>5×5 进气口（核心沿 {@code -dir} 偏移 5 格，高 +2）直连余热锅炉冷端、5×5 余热管道或工业燃气轮机；</li>
 *   <li>5×5 净化排口（核心沿 {@code +dir} 偏移 6 格，高 +2）可续接 5×5 余热管道或直接排放降温洁净尾气；</li>
 *   <li>东侧 4 处流体法兰均为全通用输入/输出接口，支持三种洗涤路线（空罐时自动适配紧邻管道流体，也可用流体识别器随时切换）：
 *     <ol>
 *       <li>{@code 水 (WATER)} → {@code 二氧化硫 (SULFUR_DIOXIDE)}（1 : 1，满载 624 kg/s 约耗 100 mB/t → 产 100 mB/t）；</li>
 *       <li>{@code 碱液 (LYE)} → {@code 亚硫酸钠溶液 (SODIUM_SULPHITE)}（1 : 1.5，满载约耗 100 mB/t → 产 150 mB/t）；</li>
 *       <li>{@code 过氧化氢 (PEROXIDE)} → {@code 硫酸 (SULFURIC_ACID)}（1 : 1.2，满载约耗 100 mB/t → 产 120 mB/t）。</li>
 *     </ol>
 *   </li>
 *   <li>运行期间对高温尾气进行喷淋降温至约 55 °C，并持续清除周边区块的大气煤烟/毒气污染。</li>
 * </ul>
 */
public class TileEntityExhaustTreatmentUnit extends TileEntityMachineBase
		implements IFluidStandardTransceiverMK2, IFluidConnectorMK2, IExhaustGasSink, IExhaustGasSource, IRORValueProvider {

	private int lastComparator = -1;

	public static final int TANK_CAPACITY = 256_000;
	/** 满载 624 kg/s 烟气对应的最大洗涤液消耗速率（mB/t） */
	public static final double FULL_LOAD_FLOW_KGS = 624.0D;
	public static final double MAX_SCRUB_IN_PER_TICK = 100.0D;
	/** 湿法喷淋后的目标排气温度（°C） */
	public static final double TARGET_OUTLET_TEMP_C = 55.0D;
	/** 吸收塔内部填料/喷淋层局部阻力系数 */
	public static final double SCRUBBER_ZETA = 0.85D;

	/** tanks[0] = 输入洗涤液；tanks[1] = 输出吸收产物 */
	public FluidTank[] tanks = new FluidTank[] {
		new FluidTank(Fluids.WATER, TANK_CAPACITY),
		new FluidTank(resolveOutputForInput(Fluids.WATER), TANK_CAPACITY)
	};

	/** 入口腔 & 出口腔气体状态（各按标准 101.25 m³ 腔室保存质量 kg 与内能 J） */
	public double inletMassKg = HotGasNetworkSolver.AMBIENT_MASS;
	public double inletEnergyJ = HotGasNetworkSolver.AMBIENT_ENERGY;
	public double outletMassKg = HotGasNetworkSolver.AMBIENT_MASS;
	public double outletEnergyJ = HotGasNetworkSolver.AMBIENT_ENERGY;

	/** 气侧实时流量与压力/温度状态 */
	public double inletFlowKgS;
	public double scrubFlowKgS;
	public double scrubFlowAvgKgS;
	public double exitFlowKgS;

	public boolean exhaustConnected;
	public boolean outletDuctConnected;
	public float outletOpenFraction = 1.0F;
	public boolean hasValidOutletOpen;
	public boolean outletBoundaryUnknown;
	public double inletTempC = HotGasNetworkSolver.T_AMB_C;
	public double inletGaugeKPa;
	public double outletTempC = HotGasNetworkSolver.T_AMB_C;
	public double outletGaugeKPa;

	/** 实时洗涤液消耗、产物产出（mB/t）与当前有效洗涤效率 [0, 1] */
	public double lastInUsed;
	public double lastOutProduced;
	public double lastEfficiency;

	private double inFluidAcc;
	private double outFluidAcc;
	private int pipeAdaptTimer;

	/** 供 {@link HotGasNetworkSolver} 按 tick 去重 */
	public long lastGasSimTick = -1L;

	private TilePort[] fluidInPorts;
	private TilePort[] fluidOutPorts;
	private FluidType cachedInType;
	private FluidType cachedOutType;

	public TileEntityExhaustTreatmentUnit() {
		super(0);
	}

	@Override
	public String getName() {
		return "container.exhaust_treatment_unit";
	}

	/** 返回本机气流前进方向（朝南基准 SOUTH 为 +Z，尾气从 -Z 入口流入、+Z 净化排口流出）。 */
	public ForgeDirection getFlowDirection() {
		ForgeDirection dir = ForgeDirection.getOrientation(this.getBlockMetadata() - BlockDummyable.offset);
		if(dir == ForgeDirection.NORTH || dir == ForgeDirection.SOUTH
				|| dir == ForgeDirection.WEST || dir == ForgeDirection.EAST) {
			return dir;
		}
		return ForgeDirection.UNKNOWN;
	}

	public static boolean isValidScrubInput(FluidType type) {
		return type == Fluids.WATER || type == Fluids.LYE || type == Fluids.PEROXIDE;
	}

	public static FluidType resolveOutputForInput(FluidType inType) {
		if(inType == Fluids.LYE) {
			FluidType na2so3 = (ModFluids.SODIUM_SULPHITE != null) ? ModFluids.SODIUM_SULPHITE.type : null;
			return (na2so3 != null && na2so3 != Fluids.NONE) ? na2so3 : Fluids.SULFURIC_ACID;
		}
		if(inType == Fluids.PEROXIDE) {
			return Fluids.SULFURIC_ACID;
		}
		FluidType so2 = (ModFluids.SULFUR_DIOXIDE != null) ? ModFluids.SULFUR_DIOXIDE.type : null;
		return (so2 != null && so2 != Fluids.NONE) ? so2 : Fluids.SULFURIC_ACID;
	}

	public static double getOutputRatio(FluidType inType) {
		if(inType == Fluids.LYE) return 1.5D;
		if(inType == Fluids.PEROXIDE) return 1.2D;
		return 1.0D;
	}

	/** 切换洗涤介质（由流体识别器右键或空罐自动适配触发），自动同步输出罐流体类型并重建端口订阅。 */
	public boolean trySetScrubFluid(FluidType target) {
		if(!isValidScrubInput(target)) return false;
		FluidType outType = resolveOutputForInput(target);
		if(tanks[0].getTankType() != target) {
			tanks[0].setTankType(target);
			tanks[0].setFill(0);
		}
		if(tanks[1].getTankType() != outType) {
			tanks[1].setTankType(outType);
			tanks[1].setFill(0);
		}
		inFluidAcc = 0.0D;
		outFluidAcc = 0.0D;
		disableFluidPorts();
		markDirty();
		return true;
	}

	/** 当前是否具备有效湿法喷淋条件（有洗涤液且输出罐未满），供求解器判定降温强度。 */
	public boolean canScrubActively() {
		return isValidScrubInput(tanks[0].getTankType())
				&& tanks[0].getFill() > 0
				&& tanks[1].getFill() < tanks[1].getMaxFill();
	}

	/** 每 tick 求解器结束后结算本 tick 尾气脱硫吸收与污染清除。 */
	public void commitTickScrub(double avgFlowKgS) {
		if(avgFlowKgS <= 1.0D || !isValidScrubInput(tanks[0].getTankType())) {
			lastInUsed = 0.0D;
			lastOutProduced = 0.0D;
			lastEfficiency = 0.0D;
			return;
		}

		double loadFactor = Math.max(0.0D, Math.min(1.5D, avgFlowKgS / FULL_LOAD_FLOW_KGS));
		double wantIn = MAX_SCRUB_IN_PER_TICK * loadFactor;
		double ratio = getOutputRatio(tanks[0].getTankType());
		double availIn = tanks[0].getFill();
		double availOutSpace = Math.max(0, tanks[1].getMaxFill() - tanks[1].getFill());
		double maxInBySpace = availOutSpace / ratio;
		double actualInRate = Math.min(wantIn, Math.min(availIn, maxInBySpace));

		if(actualInRate <= 1e-4D) {
			lastInUsed = 0.0D;
			lastOutProduced = 0.0D;
			lastEfficiency = 0.0D;
			return;
		}

		lastEfficiency = Math.max(0.0D, Math.min(1.0D, actualInRate / Math.max(1e-4D, wantIn)));
		lastInUsed = actualInRate;
		lastOutProduced = actualInRate * ratio;

		inFluidAcc += actualInRate;
		outFluidAcc += actualInRate * ratio;

		int takeIn = (int) Math.floor(inFluidAcc);
		int giveOut = (int) Math.floor(outFluidAcc);
		if(takeIn > 0) {
			int realIn = Math.min(takeIn, tanks[0].getFill());
			inFluidAcc -= realIn;
			tanks[0].setFill(tanks[0].getFill() - realIn);
		}
		if(giveOut > 0) {
			int realOut = Math.min(giveOut, tanks[1].getMaxFill() - tanks[1].getFill());
			outFluidAcc -= realOut;
			tanks[1].setFill(tanks[1].getFill() + realOut);
		}
		if(inFluidAcc > 4.0D) inFluidAcc = 0.0D;
		if(outFluidAcc > 4.0D) outFluidAcc = 0.0D;

		// 每 20 tick 吸收清除当前区块的煤烟与毒气污染
		if(worldObj != null && !worldObj.isRemote && (worldObj.getTotalWorldTime() % 20L == 0L)) {
			float clean = (float) (0.35D * loadFactor * lastEfficiency);
			if(clean > 0.01F) {
				try {
					PollutionHandler.decrementPollution(worldObj, xCoord, yCoord, zCoord, PollutionType.SOOT, clean);
					PollutionHandler.decrementPollution(worldObj, xCoord, yCoord, zCoord, PollutionType.POISON, clean * 0.5F);
				} catch(Throwable ignored) {}
			}
		}
	}

	/* ========================== 4 处全通用流体端口（输入输出均可） ========================== */

	private void autoAdaptAdjacentPipeFluid() {
		if(worldObj == null || tanks[0].getFill() > 0 || tanks[1].getFill() > 0) return;
		if(!(this.getBlockType() instanceof BlockExhaustTreatmentUnit)) return;
		ForgeDirection dir = getFlowDirection();
		if(dir == ForgeDirection.UNKNOWN) return;

		int[][] ports = ((BlockExhaustTreatmentUnit) this.getBlockType()).getFluidPortsAtCore(dir);
		for(int i = 0; i < ports.length; i++) {
			ForgeDirection face = ForgeDirection.getOrientation(ports[i][3]);
			int nx = xCoord + ports[i][0] + face.offsetX;
			int ny = yCoord + ports[i][1] + face.offsetY;
			int nz = zCoord + ports[i][2] + face.offsetZ;
			if(!worldObj.blockExists(nx, ny, nz)) continue;
			TileEntity te = worldObj.getTileEntity(nx, ny, nz);
			if(te instanceof TileEntityPipeBaseNT) {
				FluidType pipeType = ((TileEntityPipeBaseNT) te).getType();
				if(isValidScrubInput(pipeType) && pipeType != tanks[0].getTankType()) {
					trySetScrubFluid(pipeType);
					return;
				}
			}
		}
	}

	private void updateUniversalFluidPorts() {
		FluidType inType = tanks[0].getTankType();
		FluidType outType = tanks[1].getTankType();
		if(inType != cachedInType || outType != cachedOutType) {
			disableFluidPorts();
		}

		if(fluidInPorts == null || fluidOutPorts == null) {
			if(!(this.getBlockType() instanceof BlockExhaustTreatmentUnit)) return;
			ForgeDirection dir = getFlowDirection();
			if(dir == ForgeDirection.UNKNOWN) return;

			int[][] rel = ((BlockExhaustTreatmentUnit) this.getBlockType()).getFluidPortsAtCore(dir);
			fluidInPorts = new TilePort[rel.length];
			fluidOutPorts = new TilePort[rel.length];
			for(int i = 0; i < rel.length; i++) {
				PortDef def = PortDef.make(xCoord + rel[i][0], yCoord + rel[i][1], zCoord + rel[i][2],
						ForgeDirection.getOrientation(rel[i][3]));
				fluidInPorts[i] = new TilePort()
						.setupOwner(this)
						.setupPort(def)
						.setupType(inType.getNetworkProvider());
				fluidOutPorts[i] = new TilePort()
						.setupOwner(this)
						.setupPort(def)
						.setupType(outType.getNetworkProvider());
			}
			cachedInType = inType;
			cachedOutType = outType;
		}

		for(TilePort port : fluidInPorts) port.update(worldObj);
		for(TilePort port : fluidInPorts) {
			if(!port.needsRebuild) port.checkSubscribe(worldObj);
		}
		for(TilePort port : fluidOutPorts) port.update(worldObj);
		for(TilePort port : fluidOutPorts) {
			if(!port.needsRebuild) port.checkProvide(worldObj);
		}
	}

	private void disableFluidPorts() {
		if(fluidInPorts != null) {
			for(TilePort port : fluidInPorts) port.disableIfPresent(worldObj);
			fluidInPorts = null;
		}
		if(fluidOutPorts != null) {
			for(TilePort port : fluidOutPorts) port.disableIfPresent(worldObj);
			fluidOutPorts = null;
		}
		cachedInType = null;
		cachedOutType = null;
	}

	@Override
	public void onChunkUnload() {
		disableFluidPorts();
		super.onChunkUnload();
	}

	@Override
	public void invalidate() {
		disableFluidPorts();
		super.invalidate();
	}

	/* ========================== 5×5 进气口 (IExhaustGasSink) & 5×5 净化排口 (IExhaustGasSource) ========================== */

	@Override
	public boolean isExhaustGasInletAt(int portX, int portY, int portZ, ForgeDirection gasFlowDir) {
		ForgeDirection dir = getFlowDirection();
		if(dir == ForgeDirection.UNKNOWN || gasFlowDir != dir) return false;
		// 5×5 入口截面中心位于核心沿 -dir 偏移 5 格、高度 +2 处
		int cx = xCoord - dir.offsetX * 5;
		int cy = yCoord + 2;
		int cz = zCoord - dir.offsetZ * 5;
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
		// 5×5 净化出口截面中心位于核心沿 +dir 偏移 6 格、高度 +2 处
		int cx = xCoord + dir.offsetX * 6;
		int cy = yCoord + 2;
		int cz = zCoord + dir.offsetZ * 6;
		int axial = (portX - cx) * dir.offsetX + (portZ - cz) * dir.offsetZ;
		if(axial != 0) return false;
		ForgeDirection side = dir.getRotation(ForgeDirection.UP);
		int lat = Math.abs((portX - cx) * side.offsetX + (portZ - cz) * side.offsetZ);
		return lat <= 2 && Math.abs(portY - cy) <= 2;
	}

	@Override
	public double getExhaustGasFlowAt(int portX, int portY, int portZ, ForgeDirection outDir) {
		return isExhaustGasOutletAt(portX, portY, portZ, outDir) ? Math.max(0.0D, exitFlowKgS) : 0.0D;
	}

	@Override
	public double getExhaustGasTemperatureAt(int portX, int portY, int portZ, ForgeDirection outDir) {
		return isExhaustGasOutletAt(portX, portY, portZ, outDir) ? outletTempC : HotGasNetworkSolver.T_AMB_C;
	}

	@Override
	public double getExhaustGasStrengthAt(int portX, int portY, int portZ, ForgeDirection outDir) {
		if(!isExhaustGasOutletAt(portX, portY, portZ, outDir)) return 0.0D;
		return Math.max(0.0D, Math.min(1.0D, Math.max(0.0D, exitFlowKgS) / FULL_LOAD_FLOW_KGS));
	}

	/* ========================== 主循环 ========================== */

	@Override
	public void updateEntity() {
		if(worldObj.isRemote) {
			updateClientCleanPlume();
			return;
		}

		// 自愈罐类型与容量
		if(!isValidScrubInput(tanks[0].getTankType())) {
			tanks[0].setTankType(Fluids.WATER);
		}
		FluidType expectedOut = resolveOutputForInput(tanks[0].getTankType());
		if(tanks[1].getTankType() != expectedOut) {
			tanks[1].setTankType(expectedOut);
		}
		if(tanks[0].getMaxFill() != TANK_CAPACITY) tanks[0].changeTankSize(TANK_CAPACITY);
		if(tanks[1].getMaxFill() != TANK_CAPACITY) tanks[1].changeTankSize(TANK_CAPACITY);

		if(tanks[0].getFill() == 0 && tanks[1].getFill() == 0) {
			if(pipeAdaptTimer <= 0) {
				pipeAdaptTimer = 10;
				autoAdaptAdjacentPipeFluid();
			} else {
				pipeAdaptTimer--;
			}
		}

		updateUniversalFluidPorts();
		HotGasNetworkSolver.stepNetworkIfNeeded(this);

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

	/** 净化出口敞开直排大气时，放出轻柔的淡白色低温水雾（无伤害无燃烧）。 */
	private void updateClientCleanPlume() {
		if(outletDuctConnected || outletOpenFraction <= 0.01F || exitFlowKgS <= 5.0D) return;
		ForgeDirection dir = getFlowDirection();
		if(dir == ForgeDirection.UNKNOWN) return;

		ForgeDirection side = dir.getRotation(ForgeDirection.UP);
		double intensity = Math.max(0.10D, Math.min(1.0D, exitFlowKgS / FULL_LOAD_FLOW_KGS));
		double ox = xCoord + 0.5D + dir.offsetX * 6.6D;
		double oy = yCoord + 2.5D;
		double oz = zCoord + 0.5D + dir.offsetZ * 6.6D;

		double rate = 1.6D * intensity;
		int count = (int) Math.floor(rate);
		if(worldObj.rand.nextDouble() < (rate - count)) count++;
		if(count <= 0) return;

		for(int i = 0; i < count; i++) {
			double latOff = (worldObj.rand.nextDouble() * 2.0D - 1.0D) * 1.75D;
			double yOff = (worldObj.rand.nextDouble() * 2.0D - 1.0D) * 1.65D;
			double speed = 0.08D + 0.14D * intensity;

			MakeNTMGreatAgain.proxy.spawnGasTurbineExhaust(
					worldObj,
					ox + side.offsetX * latOff, oy + yOff, oz + side.offsetZ * latOff,
					dir.offsetX * speed, 0.030D + worldObj.rand.nextDouble() * 0.025D, dir.offsetZ * speed,
					1.00F + 0.65F * (float) intensity, 0.0F, 0.06F + 0.08F * (float) intensity,
					20 + (int) Math.round(intensity * 10.0D), false, true);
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
		return type == tanks[0].getTankType() || type == tanks[1].getTankType() || isValidScrubInput(type);
	}

	/* ========================== 同步与存档 ========================== */

	@Override
	public void serialize(io.netty.buffer.ByteBuf buf) {
		super.serialize(buf);
		buf.writeBoolean(exhaustConnected);
		buf.writeBoolean(outletDuctConnected);
		buf.writeFloat(outletOpenFraction);
		buf.writeDouble(inletFlowKgS);
		buf.writeDouble(scrubFlowAvgKgS);
		buf.writeDouble(exitFlowKgS);
		buf.writeDouble(inletTempC);
		buf.writeDouble(inletGaugeKPa);
		buf.writeDouble(outletTempC);
		buf.writeDouble(outletGaugeKPa);
		buf.writeDouble(lastInUsed);
		buf.writeDouble(lastOutProduced);
		buf.writeDouble(lastEfficiency);
		tanks[0].serialize(buf);
		tanks[1].serialize(buf);
	}

	@Override
	public void deserialize(io.netty.buffer.ByteBuf buf) {
		super.deserialize(buf);
		exhaustConnected = buf.readBoolean();
		outletDuctConnected = buf.readBoolean();
		outletOpenFraction = buf.readFloat();
		inletFlowKgS = buf.readDouble();
		scrubFlowAvgKgS = buf.readDouble();
		exitFlowKgS = buf.readDouble();
		inletTempC = buf.readDouble();
		inletGaugeKPa = buf.readDouble();
		outletTempC = buf.readDouble();
		outletGaugeKPa = buf.readDouble();
		lastInUsed = buf.readDouble();
		lastOutProduced = buf.readDouble();
		lastEfficiency = buf.readDouble();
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
		nbt.setDouble("scrubFlowKgS", scrubFlowKgS);
		nbt.setDouble("exitFlowKgS", exitFlowKgS);
		if(hasValidOutletOpen) {
			nbt.setFloat("outletOpenFraction", outletOpenFraction);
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
		scrubFlowKgS = nbt.hasKey("scrubFlowKgS") ? nbt.getDouble("scrubFlowKgS") : 0.0D;
		exitFlowKgS = nbt.hasKey("exitFlowKgS") ? nbt.getDouble("exitFlowKgS") : 0.0D;
		if(nbt.hasKey("outletOpenFraction")) {
			float oo = nbt.getFloat("outletOpenFraction");
			if(!Float.isNaN(oo) && oo >= 0.0F) {
				outletOpenFraction = Math.max(0.0F, Math.min(1.0F, oo));
				hasValidOutletOpen = true;
			}
		} else {
			hasValidOutletOpen = false;
		}
		inletTempC = HotGasNetworkSolver.tempC(inletMassKg, inletEnergyJ);
		inletGaugeKPa = HotGasNetworkSolver.gaugePressureKPa(inletMassKg, inletEnergyJ);
		outletTempC = HotGasNetworkSolver.tempC(outletMassKg, outletEnergyJ);
		outletGaugeKPa = HotGasNetworkSolver.gaugePressureKPa(outletMassKg, outletEnergyJ);
		tanks[0].readFromNBT(nbt, "tank0");
		tanks[1].readFromNBT(nbt, "tank1");
		if(!isValidScrubInput(tanks[0].getTankType())) tanks[0].setTankType(Fluids.WATER);
		FluidType expectedOut = resolveOutputForInput(tanks[0].getTankType());
		if(tanks[1].getTankType() != expectedOut) tanks[1].setTankType(expectedOut);
		if(tanks[0].getMaxFill() != TANK_CAPACITY) tanks[0].changeTankSize(TANK_CAPACITY);
		if(tanks[1].getMaxFill() != TANK_CAPACITY) tanks[1].changeTankSize(TANK_CAPACITY);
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
		return AxisAlignedBB.getBoundingBox(xCoord - 8, yCoord - 1, zCoord - 8, xCoord + 9, yCoord + 13, zCoord + 9);
	}

	public int getComparatorValue() {
		return AddonRedstoneHelper.calcComparator(tanks[0].getFill(), tanks[0].getMaxFill());
	}

	@Override
	public String[] getFunctionInfo() {
		return new String[] {
			PREFIX_VALUE + "in",
			PREFIX_VALUE + "out",
			PREFIX_VALUE + "flow"
		};
	}

	@Override
	public String provideRORValue(String name) {
		if((PREFIX_VALUE + "in").equals(name)) return Integer.toString(tanks[0].getFill());
		if((PREFIX_VALUE + "out").equals(name)) return Integer.toString(tanks[1].getFill());
		if((PREFIX_VALUE + "flow").equals(name)) return Integer.toString((int) Math.round(this.exitFlowKgS));
		return null;
	}
}
