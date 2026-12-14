package com.makentmgreatagain.tileentity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.inventory.fluid.trait.FT_Polluting;
import com.hbm.inventory.fluid.trait.FluidTrait.FluidReleaseType;
import com.hbm.main.MainRegistry;
import com.hbm.module.portmanager.ModulePortManFluidAdaptive;
import com.hbm.tileentity.TileEntityLoadedBase;
import com.hbm.tileentity.TilePort.PortDef;
import com.hbm.tileentity.TilePortShapes;
import com.makentmgreatagain.europa.EuropaCleanRoomManager;
import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.europa.EuropaRoomAtmosphere;
import com.makentmgreatagain.europa.EuropaSpaceCompat;
import com.makentmgreatagain.europa.ItemAtmosphereDetector;
import com.makentmgreatagain.init.ModFluids;

import api.hbm.fluidmk2.IFluidStandardReceiverMK2;
import cpw.mods.fml.common.network.ByteBufUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 「可调节通风口」核心 TileEntity：
 * <ul>
 *   <li>无流体类型限制、无排放容积上限：只要储罐有流体且设定流量 {@code flowRate > 0}，即按每 tick 最多 {@code flowRate}（最大 100 mB/t）直接向所在室内/室外环境排放；</li>
 *   <li>欧罗巴室内直接按 1:1 mB 写入 {@link EuropaRoomAtmosphere#injectVentGasUnlimited}，与随身大气检测仪、洗涤机和航天版大气检测实时完全同步；</li>
 *   <li>欧罗巴室外与航天版其他维度同步调用 {@link EuropaSpaceCompat#emitGasToSpaceAtmosphere}，并保留污染流体的室外污染释放；</li>
 *   <li>右键单次递增 {@code +10 mB/t}（0 → 10 → … → 100 → 0），潜行右键递减 {@code -10 mB/t}。</li>
 * </ul>
 */
public class TileEntityAdjustableVent extends TileEntityLoadedBase implements IFluidStandardReceiverMK2 {

	public static final int MAX_FLOW_RATE = 100;
	public static final int FLOW_STEP = 10;
	public static final int TANK_CAPACITY = 16_000;

	public static final class GasEntry {
		public final String fluidName;
		public final float pct;
		public final float atm;

		public GasEntry(String fluidName, float pct, float atm) {
			this.fluidName = fluidName;
			this.pct = pct;
			this.atm = atm;
		}
	}

	public FluidTank tank;
	public int flowRate = 0;
	private int onTicks = 0;

	protected ModulePortManFluidAdaptive moduleFluidPorts;
	protected PortDef[] cachedPorts;

	// 客户端 HUD 同步快照（与随身大气检测仪使用完全相同的气压与组分公式）
	public float syncedPressureKpa = 0.0F;
	public float syncedPressureAtm = 0.0F;
	public final List<GasEntry> syncedGases = new ArrayList<GasEntry>();

	public TileEntityAdjustableVent() {
		this.tank = new FluidTank(Fluids.OXYGEN, TANK_CAPACITY);
		this.moduleFluidPorts = new ModulePortManFluidAdaptive(this).setInputTanks(getReceivingTanks());
	}

	public PortDef[] getPorts() {
		if(cachedPorts == null) {
			cachedPorts = TilePortShapes.around(xCoord, yCoord, zCoord);
		}
		return cachedPorts;
	}

	/** 循环调节排放速率：普通右键 +10 mB/t（100→0），潜行右键 -10 mB/t（0→100）。 */
	public int cycleFlowRate(boolean decrease) {
		if(!decrease) {
			this.flowRate = (this.flowRate >= MAX_FLOW_RATE) ? 0 : Math.min(MAX_FLOW_RATE, this.flowRate + FLOW_STEP);
		} else {
			this.flowRate = (this.flowRate <= 0) ? MAX_FLOW_RATE : Math.max(0, this.flowRate - FLOW_STEP);
		}
		this.markDirty();
		if(worldObj != null && !worldObj.isRemote) {
			this.networkPackNT(100);
		}
		return this.flowRate;
	}

	/** 流体识别码无限制切换目标排放流体。 */
	public void setSelectedFluid(FluidType selected) {
		if(selected == null || selected == Fluids.NONE) return;
		this.tank.setTankType(selected);
		this.tank.setFill(0);
		this.markDirty();
		if(worldObj != null && !worldObj.isRemote) {
			this.networkPackNT(100);
		}
	}

	@Override
	public void updateEntity() {
		if(worldObj == null) return;

		if(!worldObj.isRemote) {
			this.moduleFluidPorts.update(getPorts());

			if(this.onTicks > 0) this.onTicks--;

			if(this.flowRate > 0 && this.tank.getFill() > 0) {
				FluidType ft = this.tank.getTankType();
				if(ft != null && ft != Fluids.NONE) {
					int toEmit = Math.min(this.flowRate, this.tank.getFill());
					if(toEmit > 0) {
						this.tank.setFill(this.tank.getFill() - toEmit);
						emitToEnvironment(ft, toEmit);
						this.onTicks = 10;
						this.markDirty();
					}
				}
			}

			if(worldObj.getTotalWorldTime() % 5L == 0L) {
				refreshAtmosphereSnapshot();
			}

			this.networkPackNT(100);
		} else if(this.onTicks > 0) {
			spawnParticles();
		}
	}

	private void emitToEnvironment(FluidType ft, int amountMb) {
		if(EuropaLostMode.isEuropaWorld(worldObj)) {
			EuropaRoomAtmosphere room = findRoomAtmosphere(worldObj, xCoord, yCoord, zCoord);
			if(room != null) {
				room.injectVentGasUnlimited(ft, (float) amountMb);
				return;
			}
			// 欧罗巴室外：航天版同步写入行星大气，同时保留室外污染释放
			if(EuropaSpaceCompat.isSpaceModLoaded()) {
				EuropaSpaceCompat.emitGasToSpaceAtmosphere(worldObj, ft, (double) amountMb);
			}
			releaseOutdoorPollution(ft, amountMb);
			return;
		}

		// 非欧罗巴维度
		if(EuropaSpaceCompat.isSpaceModLoaded()) {
			EuropaSpaceCompat.emitGasToSpaceAtmosphere(worldObj, ft, (double) amountMb);
		}
		releaseOutdoorPollution(ft, amountMb);
	}

	private void releaseOutdoorPollution(FluidType ft, int amountMb) {
		FT_Polluting poll = ft.getTrait(FT_Polluting.class);
		if(poll != null) {
			poll.onFluidRelease(worldObj, xCoord, yCoord, zCoord, this.tank, amountMb, FluidReleaseType.SPILL);
		}
	}

	/** 同步当前所处环境的气压与各气体组分（与随身大气检测仪完全一致）。 */
	private void refreshAtmosphereSnapshot() {
		this.syncedGases.clear();

		if(EuropaLostMode.isEuropaWorld(worldObj)) {
			EuropaRoomAtmosphere room = findRoomAtmosphere(worldObj, xCoord, yCoord, zCoord);
			if(room != null) {
				float kpa = ItemAtmosphereDetector.computeCurrentPressureKpa(worldObj, room);
				float atm = kpa / 101.325F;
				this.syncedPressureKpa = kpa;
				this.syncedPressureAtm = atm;

				float total = Math.max(1.0F, room.getTotalGasMb());
				addRoomGasIfPresent(Fluids.OXYGEN.getName(), room.getOxygenMb(), total, atm, true);
				addRoomGasIfPresent(Fluids.CARBONDIOXIDE.getName(), room.getCo2Mb(), total, atm, true);

				FluidType eelooAir = getEelooAir();
				addRoomGasIfPresent(eelooAir.getName(), room.getRawEelooAirMb(), total, atm, false);
				addRoomGasIfPresent(Fluids.STEAM.getName(), room.getSteamMb(), total, atm, false);
				addRoomGasIfPresent(Fluids.SMOKE.getName(), room.getSmokeMb(), total, atm, false);

				List<Map.Entry<String, Float>> others = room.getTopOtherGases(16);
				for(int i = 0; i < others.size(); i++) {
					Map.Entry<String, Float> e = others.get(i);
					if(e.getValue() == null) continue;
					addRoomGasIfPresent(e.getKey(), e.getValue().floatValue(), total, atm, false);
				}
				return;
			}

			// 欧罗巴室外：若航天版读到额外组分则展示完整列表，否则展示标准欧罗巴室外气压
			if(EuropaSpaceCompat.isSpaceModLoaded()) {
				Map<String, Double> entries = EuropaSpaceCompat.readSpaceAtmosphereEntries(worldObj, xCoord, yCoord, zCoord);
				if(entries != null && !entries.isEmpty()) {
					populateFromSpaceMap(entries);
					return;
				}
			}
			float kpa = ItemAtmosphereDetector.getOutdoorPressureKpa(worldObj);
			float atm = kpa / 101.325F;
			this.syncedPressureKpa = kpa;
			this.syncedPressureAtm = atm;
			this.syncedGases.add(new GasEntry(getEelooAir().getName(), 100.0F, atm));
			return;
		}

		if(EuropaSpaceCompat.isSpaceModLoaded()) {
			Map<String, Double> entries = EuropaSpaceCompat.readSpaceAtmosphereEntries(worldObj, xCoord, yCoord, zCoord);
			if(entries != null && !entries.isEmpty()) {
				populateFromSpaceMap(entries);
				return;
			}
			this.syncedPressureKpa = 0.0F;
			this.syncedPressureAtm = 0.0F;
			return;
		}

		// 原版 HBM 非欧罗巴维度
		this.syncedPressureKpa = 101.3F;
		this.syncedPressureAtm = 1.0F;
		this.syncedGases.add(new GasEntry(Fluids.AIR.getName(), 100.0F, 1.0F));
	}

	private void addRoomGasIfPresent(String fluidName, float mb, float totalMb, float totalAtm, boolean alwaysIfPositive) {
		if(fluidName == null || fluidName.isEmpty() || mb <= 0.0F) return;
		float ratio = mb / totalMb;
		float pct = ratio * 100.0F;
		if(!alwaysIfPositive && pct < 0.05F) return;
		this.syncedGases.add(new GasEntry(fluidName, pct, totalAtm * ratio));
	}

	private void populateFromSpaceMap(Map<String, Double> entries) {
		double totalAtm = 0.0D;
		for(Double val : entries.values()) {
			if(val != null && val.doubleValue() > 0.0D) {
				totalAtm += val.doubleValue();
			}
		}
		this.syncedPressureAtm = (float) totalAtm;
		this.syncedPressureKpa = this.syncedPressureAtm * 101.325F;
		if(totalAtm <= 0.0001D) return;
		int count = 0;
		for(Map.Entry<String, Double> e : entries.entrySet()) {
			if(count >= 16) break;
			if(e.getValue() == null || e.getValue().doubleValue() <= 0.0001D) continue;
			float atm = e.getValue().floatValue();
			float pct = (float) ((e.getValue().doubleValue() / totalAtm) * 100.0D);
			if(pct < 0.05F) continue;
			this.syncedGases.add(new GasEntry(e.getKey(), pct, atm));
			count++;
		}
	}

	/** 依次检测自身及六邻格，兼容平嵌在洁净室地板/墙面/天花板中的通风口。 */
	private static EuropaRoomAtmosphere findRoomAtmosphere(World world, int x, int y, int z) {
		EuropaRoomAtmosphere room = EuropaCleanRoomManager.getRoomAtmosphereAt(world, x, y, z);
		if(room != null) return room;
		room = EuropaCleanRoomManager.getRoomAtmosphereAt(world, x, y + 1, z);
		if(room != null) return room;
		for(ForgeDirection dir : ForgeDirection.VALID_DIRECTIONS) {
			if(dir == ForgeDirection.UP) continue;
			room = EuropaCleanRoomManager.getRoomAtmosphereAt(world, x + dir.offsetX, y + dir.offsetY, z + dir.offsetZ);
			if(room != null) return room;
		}
		return null;
	}

	private static FluidType getEelooAir() {
		if(ModFluids.EELOO_AIR != null && ModFluids.EELOO_AIR.type != null && ModFluids.EELOO_AIR.type != Fluids.NONE) {
			return ModFluids.EELOO_AIR.type;
		}
		return Fluids.CARBONDIOXIDE;
	}

	private void spawnParticles() {
		if(worldObj.getTotalWorldTime() % 2L == 0L) {
			NBTTagCompound data = new NBTTagCompound();
			data.setString("type", "tower");
			data.setFloat("lift", 0.1F);
			data.setFloat("base", 0.3F);
			data.setFloat("max", 1.0F);
			data.setInteger("life", 20 + worldObj.rand.nextInt(20));
			data.setInteger("color", this.tank.getTankType().getColor());
			data.setDouble("posX", xCoord + 0.5D + worldObj.rand.nextDouble() - 0.5D);
			data.setDouble("posZ", zCoord + 0.5D + worldObj.rand.nextDouble() - 0.5D);
			data.setDouble("posY", yCoord + 1.0D);
			MainRegistry.proxy.effectNT(data);
		}
	}

	@Override
	public void invalidate() {
		super.invalidate();
		if(this.moduleFluidPorts != null) {
			this.moduleFluidPorts.destroy();
		}
	}

	@Override
	public void onChunkUnload() {
		super.onChunkUnload();
		if(this.moduleFluidPorts != null) {
			this.moduleFluidPorts.destroy();
		}
	}

	@Override
	public void serialize(ByteBuf buf) {
		super.serialize(buf);
		buf.writeInt(this.flowRate);
		buf.writeInt(this.onTicks);
		this.tank.serialize(buf);
		buf.writeFloat(this.syncedPressureKpa);
		buf.writeFloat(this.syncedPressureAtm);
		int count = Math.min(16, this.syncedGases.size());
		buf.writeByte(count);
		for(int i = 0; i < count; i++) {
			GasEntry g = this.syncedGases.get(i);
			ByteBufUtils.writeUTF8String(buf, g.fluidName);
			buf.writeFloat(g.pct);
			buf.writeFloat(g.atm);
		}
	}

	@Override
	public void deserialize(ByteBuf buf) {
		super.deserialize(buf);
		this.flowRate = buf.readInt();
		this.onTicks = buf.readInt();
		this.tank.deserialize(buf);
		this.syncedPressureKpa = buf.readFloat();
		this.syncedPressureAtm = buf.readFloat();
		this.syncedGases.clear();
		int count = buf.readByte() & 0xFF;
		for(int i = 0; i < count; i++) {
			String name = ByteBufUtils.readUTF8String(buf);
			float pct = buf.readFloat();
			float atm = buf.readFloat();
			this.syncedGases.add(new GasEntry(name, pct, atm));
		}
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		this.tank.readFromNBT(nbt, "tank");
		this.flowRate = Math.max(0, Math.min(MAX_FLOW_RATE, nbt.getInteger("flowRate")));
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		this.tank.writeToNBT(nbt, "tank");
		nbt.setInteger("flowRate", this.flowRate);
	}

	@Override
	public FluidTank[] getAllTanks() {
		return new FluidTank[] { this.tank };
	}

	@Override
	public FluidTank[] getReceivingTanks() {
		return new FluidTank[] { this.tank };
	}

	@Override
	public boolean canConnect(FluidType type, ForgeDirection dir) {
		return this.tank != null && type != null && type != Fluids.NONE && type == this.tank.getTankType();
	}
}
