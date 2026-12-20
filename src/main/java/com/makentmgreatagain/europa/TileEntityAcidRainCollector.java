package com.makentmgreatagain.europa;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;

import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.tileentity.TileEntityLoadedBase;
import com.hbm.tileentity.TilePort.PortDef;
import com.makentmgreatagain.init.ModAchievements;
import com.makentmgreatagain.init.ModFluids;

import api.hbm.energymk2.IEnergyReceiverMK2;
import api.hbm.fluidmk2.IFluidStandardSenderMK2;
import io.netty.buffer.ByteBuf;
import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 酸雨核心集液器 TileEntity：
 * <ul>
 *   <li>储液容量 64,000 mB（欧罗巴维度自动收集酸雨，其他维度收集淡水），底面标准 HBM 接口自动输出液体并接收可选供电；</li>
 *   <li>每 40 tick 沿同层水平方向 BFS 扫描相连的 {@link BlockRainCatchmentMesh}（最多 48 块，半径 7 格），仅计入露天网板；</li>
 *   <li>基础速率：核心本体 40 mB/s + 每块露天网板 12 mB/s（满载 48 块约 616 mB/s）；雷雨 ×1.5；欧罗巴强风暴期通电（200 HE/t）启用静电集雾 ×2.5（无降水也能捕雾）；</li>
 *   <li>位于欧罗巴火山高温区时因高温蒸发暂停集液。</li>
 * </ul>
 */
public class TileEntityAcidRainCollector extends TileEntityLoadedBase
		implements IFluidStandardSenderMK2, IEnergyReceiverMK2 {

	public static final long MAX_POWER = 100_000L;
	public static final long STORM_POWER_PER_TICK = 200L;
	public static final int TANK_CAPACITY = 64_000;
	public static final int MAX_MESH_PANELS = 48;
	public static final int MAX_SCAN_RADIUS = 7;
	public static final int CORE_BASE_MB_PER_SEC = 40;
	public static final int MESH_PANEL_MB_PER_SEC = 12;

	public static final byte STATUS_IDLE = 0;
	public static final byte STATUS_COLLECTING = 1;
	public static final byte STATUS_STORM_BOOST = 2;
	public static final byte STATUS_NO_SKY = 3;
	public static final byte STATUS_HEAT_BLOCKED = 4;

	private static final int[] DX = { 1, -1, 0, 0 };
	private static final int[] DZ = { 0, 0, 1, -1 };

	public FluidTank tank;
	public long power;
	public int connectedPanels = 0;
	public int exposedPanels = 0;
	public int lastRatePerSec = 0;
	public byte status = STATUS_IDLE;
	public boolean stormBoostActive = false;

	private boolean coreSkyExposed = false;
	private int scanCooldown = 0;
	private int collectTickCounter = 0;
	private boolean forceSync = true;
	protected PortDef[] cachedPorts;

	public TileEntityAcidRainCollector() {
		this.tank = new FluidTank(Fluids.WATER, TANK_CAPACITY);
	}

	/** 切换干/湿侧窗视液贴图 (meta 0 ↔ 1) 时保留 TileEntity、网板计数与端口网络。 */
	@Override
	public boolean shouldRefresh(Block oldBlock, Block newBlock, int oldMeta, int newMeta, World world, int x, int y, int z) {
		return oldBlock != newBlock;
	}

	public PortDef[] getPorts() {
		if(cachedPorts == null) {
			cachedPorts = new PortDef[] {
					PortDef.make(xCoord, yCoord, zCoord, ForgeDirection.DOWN)
			};
		}
		return cachedPorts;
	}

	public void requestImmediateRescan() {
		this.scanCooldown = 0;
	}

	@Override
	public void updateEntity() {
		if(worldObj == null || worldObj.isRemote) return;

		this.setupAllPorts(getPorts());
		this.updatePortPIFIFO();

		// 按所在维度自动匹配目标流体（空罐时切换）
		boolean isEuropa = EuropaLostMode.isEuropaWorld(worldObj);
		FluidType expectedFluid = (isEuropa && ModFluids.ACID_RAIN != null && ModFluids.ACID_RAIN.type != null)
				? ModFluids.ACID_RAIN.type
				: Fluids.WATER;
		if(this.tank != null && this.tank.getTankType() != expectedFluid && this.tank.getFill() == 0) {
			this.tank.setTankType(expectedFluid);
			this.markDirty();
		}

		// 每 40 tick 扫描同层相连的导流集雨网板
		if(this.scanCooldown <= 0) {
			scanConnectedMeshPanels();
			this.scanCooldown = 40;
		} else {
			this.scanCooldown--;
		}

		boolean inHeatZone = isEuropa
				&& ChunkProviderEuropaLost.isInVolcanoHeatZone(worldObj, xCoord + 0.5D, zCoord + 0.5D);
		boolean hasAnySky = this.coreSkyExposed || this.exposedPanels > 0;
		boolean isEuropaStorm = false;
		if(isEuropa) {
			EuropaStormManager.StormData data = EuropaStormManager.getData(worldObj);
			isEuropaStorm = (data != null && data.state == EuropaStormManager.STATE_STORM);
		}

		// 强风暴期通电：每 tick 消耗 200 HE 维持静电集雾增效（满罐时不浪费电）
		boolean needFluid = this.tank != null && this.tank.getFill() < this.tank.getMaxFill();
		if(isEuropaStorm && !inHeatZone && hasAnySky && needFluid && this.power >= STORM_POWER_PER_TICK) {
			this.power -= STORM_POWER_PER_TICK;
			this.stormBoostActive = true;
		} else {
			this.stormBoostActive = false;
		}

		// 每秒结算一次集液量
		if(++this.collectTickCounter >= 20) {
			this.collectTickCounter = 0;
			if(inHeatZone) {
				this.status = STATUS_HEAT_BLOCKED;
				this.lastRatePerSec = 0;
			} else if(!hasAnySky) {
				this.status = STATUS_NO_SKY;
				this.lastRatePerSec = 0;
			} else {
				boolean raining = worldObj.isRaining();
				boolean thundering = worldObj.isThundering();
				if(raining || this.stormBoostActive) {
					int baseRate = (this.coreSkyExposed ? CORE_BASE_MB_PER_SEC : 0)
							+ this.exposedPanels * MESH_PANEL_MB_PER_SEC;
					double mult = 1.0D;
					if(this.stormBoostActive) {
						mult = 2.5D;
					} else if(thundering) {
						mult = 1.5D;
					}
					int rate = (int) Math.round(baseRate * mult);
					this.lastRatePerSec = rate;
					this.status = this.stormBoostActive ? STATUS_STORM_BOOST : STATUS_COLLECTING;
					if(this.tank != null && rate > 0 && this.tank.getFill() < this.tank.getMaxFill()) {
						int added = Math.min(rate, this.tank.getMaxFill() - this.tank.getFill());
						this.tank.setFill(this.tank.getFill() + added);
						this.markDirty();
						if(isEuropa && this.exposedPanels > 0) {
							ModAchievements.unlockNearby(worldObj, xCoord + 0.5D, yCoord + 0.5D, zCoord + 0.5D,
									24.0D, ModAchievements.acid_rain_harvest);
						}
					}
				} else {
					this.status = STATUS_IDLE;
					this.lastRatePerSec = 0;
				}
			}

			// 同步干/湿侧窗视液贴图状态（meta 0=空，1=有液）
			int targetMeta = (this.tank != null && this.tank.getFill() > 0) ? 1 : 0;
			if(worldObj.getBlockMetadata(xCoord, yCoord, zCoord) != targetMeta) {
				worldObj.setBlockMetadataWithNotify(xCoord, yCoord, zCoord, targetMeta, 2);
			}
		}

		// 对齐世界时钟 % 10 同步，确保命中 TileEntityLoadedBase.networkPackNT 的 % 20 心跳，防止客户端永久卡在 0/0
		if(this.forceSync || (worldObj.getTotalWorldTime() % 10L) == 0L) {
			this.forceSync = false;
			this.networkPackNT(50);
		}
	}

	private void scanConnectedMeshPanels() {
		this.coreSkyExposed = worldObj.getPrecipitationHeight(xCoord, zCoord) <= yCoord + 1;
		int found = 0;
		int exposed = 0;

		Set<Long> visited = new HashSet<Long>();
		Queue<int[]> queue = new ArrayDeque<int[]>();
		visited.add(packXZ(xCoord, zCoord));
		queue.add(new int[] { xCoord, zCoord });

		while(!queue.isEmpty() && found < MAX_MESH_PANELS) {
			int[] cur = queue.poll();
			for(int i = 0; i < 4; i++) {
				int nx = cur[0] + DX[i];
				int nz = cur[1] + DZ[i];
				if(Math.abs(nx - xCoord) > MAX_SCAN_RADIUS || Math.abs(nz - zCoord) > MAX_SCAN_RADIUS) {
					continue;
				}
				long key = packXZ(nx, nz);
				if(!visited.add(key)) continue;

				if(!worldObj.blockExists(nx, yCoord, nz)) continue;
				Block b = worldObj.getBlock(nx, yCoord, nz);
				if(b instanceof BlockRainCatchmentMesh) {
					found++;
					if(worldObj.getPrecipitationHeight(nx, nz) <= yCoord + 1) {
						exposed++;
					}
					if(found >= MAX_MESH_PANELS) break;
					queue.add(new int[] { nx, nz });
				}
			}
		}

		if(this.connectedPanels != found || this.exposedPanels != exposed) {
			this.connectedPanels = found;
			this.exposedPanels = exposed;
			this.forceSync = true;
		}
	}

	private static long packXZ(int x, int z) {
		return (((long) x) << 32) ^ (z & 0xFFFFFFFFL);
	}

	@Override
	public void serialize(ByteBuf buf) {
		super.serialize(buf);
		buf.writeLong(this.power);
		this.tank.serialize(buf);
		buf.writeShort(this.connectedPanels);
		buf.writeShort(this.exposedPanels);
		buf.writeInt(this.lastRatePerSec);
		buf.writeByte(this.status);
		buf.writeBoolean(this.stormBoostActive);
	}

	@Override
	public void deserialize(ByteBuf buf) {
		super.deserialize(buf);
		this.power = buf.readLong();
		this.tank.deserialize(buf);
		this.connectedPanels = buf.readShort();
		this.exposedPanels = buf.readShort();
		this.lastRatePerSec = buf.readInt();
		this.status = buf.readByte();
		this.stormBoostActive = buf.readBoolean();
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		this.power = nbt.getLong("power");
		this.tank.readFromNBT(nbt, "tank");
		this.connectedPanels = nbt.getInteger("connectedPanels");
		this.exposedPanels = nbt.getInteger("exposedPanels");
		this.scanCooldown = 0;
		this.forceSync = true;
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		nbt.setLong("power", this.power);
		this.tank.writeToNBT(nbt, "tank");
		nbt.setInteger("connectedPanels", this.connectedPanels);
		nbt.setInteger("exposedPanels", this.exposedPanels);
	}

	@Override
	public boolean canConnect(ForgeDirection dir) {
		return dir == ForgeDirection.DOWN;
	}

	@Override
	public boolean canConnect(FluidType type, ForgeDirection dir) {
		if(dir != ForgeDirection.DOWN) return false;
		if(this.tank == null || type == null || type == Fluids.NONE) return false;
		return type == this.tank.getTankType();
	}

	@Override public void setPower(long i) { this.power = i; }
	@Override public long getPower() { return this.power; }
	@Override public long getMaxPower() { return MAX_POWER; }

	@Override public FluidTank[] getAllTanks() { return new FluidTank[] { this.tank }; }
	@Override public FluidTank[] getSendingTanks() { return new FluidTank[] { this.tank }; }
}
