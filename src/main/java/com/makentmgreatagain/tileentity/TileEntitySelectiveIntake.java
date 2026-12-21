package com.makentmgreatagain.tileentity;

import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.main.MainRegistry;
import com.hbm.main.NTMSounds;
import com.hbm.sound.AudioWrapper;
import com.hbm.tileentity.TileEntityLoadedBase;
import com.hbm.tileentity.TilePort.PortDef;
import com.hbm.tileentity.TilePortShapes;
import com.makentmgreatagain.europa.EuropaCleanRoomManager;
import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.europa.EuropaRoomAtmosphere;
import com.makentmgreatagain.europa.EuropaSpaceCompat;
import com.makentmgreatagain.init.ModFluids;

import api.hbm.energymk2.IEnergyReceiverMK2;
import api.hbm.fluidmk2.IFluidStandardSenderMK2;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 「多用途大气采集机」核心 TileEntity：
 * <ul>
 *   <li>欧罗巴维度（原版与航天版）及航天版任意维度支持流体识别码切换目标气体，并将玩家配置持久化到 NBT；</li>
 *   <li>欧罗巴达标正压洁净室内按 1:1 mB 真实扣减 {@link EuropaRoomAtmosphere} 气池，拒绝烟雾、{@code FT_Polluting}、原始 {@code EELOO_AIR} 与腐蚀度超过 50 的流体；</li>
 *   <li>航天版其他维度通过 {@link EuropaSpaceCompat#tryConsumeSpaceAtmosphere} 按所在大气分压安全抽取；</li>
 *   <li>原版 HBM 非欧罗巴维度仅抽取默认 {@code Fluids.AIR}。</li>
 * </ul>
 */
public class TileEntitySelectiveIntake extends TileEntityLoadedBase
		implements IEnergyReceiverMK2, IFluidStandardSenderMK2, api.hbm.redstoneoverradio.IRORValueProvider {

	public static final byte BLOCKED_NONE      = 0;
	public static final byte BLOCKED_CORROSIVE = 1;
	public static final byte BLOCKED_POLLUTING = 2;
	public static final byte BLOCKED_NO_GAS    = 3;

	/** 最大采集速率：100 mB/tick = 2,000 mB/s。 */
	public static final int MAX_EXTRACT_PER_TICK = 100;

	public FluidTank compair;
	public long power;
	private boolean userConfigured = false;
	public byte blockedReason = BLOCKED_NONE;

	public float fan = 0.0F;
	public float prevFan = 0.0F;
	private AudioWrapper audio;

	protected PortDef[] cachedPorts;
	private AxisAlignedBB bb = null;

	public TileEntitySelectiveIntake() {
		this.compair = new FluidTank(Fluids.AIR, 1_000);
	}

	public PortDef[] getPorts() {
		if(cachedPorts == null) {
			cachedPorts = TilePortShapes.solderer(xCoord, yCoord, zCoord, this.getBlockMetadata());
		}
		return cachedPorts;
	}

	/** 玩家通过流体识别码切换目标气体，持久化 {@code userConfigured = true} 以防区块重载重置。 */
	public void setSelectedFluid(FluidType selected) {
		if(selected == null || selected == Fluids.NONE) return;
		this.userConfigured = true;
		if(this.compair != null) {
			this.compair.setTankType(selected);
			this.compair.setFill(0);
		}
		this.blockedReason = BLOCKED_NONE;
		this.markDirty();
		if(worldObj != null && !worldObj.isRemote) {
			this.networkPackNT(50);
		}
	}

	@Override
	public void updateEntity() {
		if(worldObj == null) return;

		if(!worldObj.isRemote) {
			this.setupAllPorts(getPorts());
			this.updatePortPIFIFO();

			// 仅在首次放置于欧罗巴且尚未配置时初始化默认气体（室外 Eeloo大气，达标洁净室内 CO2）
			if(!this.userConfigured && EuropaLostMode.isEuropaWorld(worldObj)
					&& this.compair != null && this.compair.getTankType() == Fluids.AIR) {
				FluidType def = resolveDefaultEuropaFluid(worldObj, xCoord, yCoord, zCoord);
				if(def != null && def != Fluids.NONE && def != Fluids.AIR) {
					this.compair.setTankType(def);
					this.compair.setFill(0);
					this.markDirty();
				}
				this.userConfigured = true;
			}

			long cost = this.getMaxPower() / 20L;
			boolean rsPaused = com.makentmgreatagain.util.AddonRedstoneHelper.isPowered(worldObj, xCoord, yCoord, zCoord, getPorts());
			if(this.power >= cost && !rsPaused) {
				this.blockedReason = tryExtractAndFill();
				this.power -= cost;
			} else {
				FluidType target = this.compair != null ? this.compair.getTankType() : Fluids.NONE;
				if(EuropaRoomAtmosphere.isHighCorrosiveFluid(target)) {
					this.blockedReason = BLOCKED_CORROSIVE;
				} else if(EuropaRoomAtmosphere.isSmokeOrPollutingFluid(target)) {
					this.blockedReason = BLOCKED_POLLUTING;
				} else {
					this.blockedReason = BLOCKED_NONE;
				}
			}

			byte cmp = getComparatorValue();
			if(cmp != this.lastComparator) {
				this.lastComparator = cmp;
				com.makentmgreatagain.util.AddonRedstoneHelper.notifyPorts(worldObj, xCoord, yCoord, zCoord, getBlockType(), getPorts());
			}
			this.networkPackNT(50);
		} else {
			this.prevFan = this.fan;

			if(this.power >= this.getMaxPower() / 20L) {
				this.fan += 45.0F;
				if(this.fan >= 360.0F) {
					this.fan -= 360.0F;
					this.prevFan -= 360.0F;
				}

				if(this.audio == null) {
					this.audio = createAudioLoop();
					this.audio.startSound();
				} else if(!this.audio.isPlaying()) {
					this.audio = rebootAudio(this.audio);
				}

				this.audio.keepAlive();
				this.audio.updateVolume(this.getVolume(0.25F));
			} else if(this.audio != null) {
				this.audio.stopSound();
				this.audio = null;
			}
		}
	}

	/** 按维度与所在环境检查并执行气体抽取，返回停抽原因码（{@link #BLOCKED_NONE} 表示正常）。 */
	private byte tryExtractAndFill() {
		if(this.compair == null || worldObj == null) return BLOCKED_NO_GAS;
		FluidType target = this.compair.getTankType();
		if(target == null || target == Fluids.NONE) return BLOCKED_NO_GAS;
		if(EuropaRoomAtmosphere.isHighCorrosiveFluid(target)) return BLOCKED_CORROSIVE;

		int space = Math.max(0, this.compair.getMaxFill() - this.compair.getFill());
		int toExtract = Math.min(MAX_EXTRACT_PER_TICK, space);

		if(EuropaLostMode.isEuropaWorld(worldObj)) {
			EuropaRoomAtmosphere room = findRoomAtmosphere(worldObj, xCoord, yCoord, zCoord);
			if(room != null && room.getRawAirRatio() < 0.35F) {
				if(EuropaRoomAtmosphere.isSmokeOrPollutingFluid(target)) {
					return BLOCKED_POLLUTING;
				}
				if(!room.canExtractFluid(target)) {
					return BLOCKED_NO_GAS;
				}
				if(toExtract <= 0) {
					return BLOCKED_NONE;
				}
				int taken = room.extractFluidExact(target, toExtract);
				if(taken <= 0) {
					return BLOCKED_NO_GAS;
				}
				this.compair.setFill(Math.min(this.compair.getMaxFill(), this.compair.getFill() + taken));
				return BLOCKED_NONE;
			}

			// 欧罗巴室外：禁止烟雾与污染气体；仅允许 Eeloo大气（及航天版环境内实际存在的其他非烟雾气体）
			if(EuropaRoomAtmosphere.isSmokeOrPollutingFluid(target)) {
				return BLOCKED_POLLUTING;
			}
			if(target == getEelooAir()) {
				if(toExtract > 0) {
					if(EuropaSpaceCompat.isSpaceModLoaded()) {
						EuropaSpaceCompat.tryConsumeSpaceAtmosphere(worldObj, xCoord, yCoord, zCoord, target, toExtract);
					}
					this.compair.setFill(Math.min(this.compair.getMaxFill(), this.compair.getFill() + toExtract));
				}
				return BLOCKED_NONE;
			}
			if(EuropaSpaceCompat.isSpaceModLoaded()) {
				if(EuropaSpaceCompat.tryConsumeSpaceAtmosphere(worldObj, xCoord, yCoord, zCoord, target, toExtract)) {
					if(toExtract > 0) {
						this.compair.setFill(Math.min(this.compair.getMaxFill(), this.compair.getFill() + toExtract));
					}
					return BLOCKED_NONE;
				}
			}
			return BLOCKED_NO_GAS;
		}

		// 非欧罗巴维度
		if(EuropaSpaceCompat.isSpaceModLoaded()) {
			if(EuropaRoomAtmosphere.isSmokeOrPollutingFluid(target)) {
				return BLOCKED_POLLUTING;
			}
			if(EuropaSpaceCompat.tryConsumeSpaceAtmosphere(worldObj, xCoord, yCoord, zCoord, target, toExtract)) {
				if(toExtract > 0) {
					this.compair.setFill(Math.min(this.compair.getMaxFill(), this.compair.getFill() + toExtract));
				}
				return BLOCKED_NONE;
			}
			return BLOCKED_NO_GAS;
		}

		// 原版 HBM 非欧罗巴维度：仅抽取默认 Fluids.AIR
		if(target == Fluids.AIR) {
			if(toExtract > 0) {
				this.compair.setFill(Math.min(this.compair.getMaxFill(), this.compair.getFill() + toExtract));
			}
			return BLOCKED_NONE;
		}
		return BLOCKED_NO_GAS;
	}

	private static EuropaRoomAtmosphere findRoomAtmosphere(World world, int x, int y, int z) {
		EuropaRoomAtmosphere room = EuropaCleanRoomManager.getRoomAtmosphereAt(world, x, y, z);
		if(room == null) {
			room = EuropaCleanRoomManager.getRoomAtmosphereAt(world, x, y + 1, z);
		}
		return room;
	}

	private static FluidType resolveDefaultEuropaFluid(World world, int x, int y, int z) {
		FluidType eelooAir = getEelooAir();
		if(world == null || world.isRemote) return eelooAir;
		EuropaRoomAtmosphere room = findRoomAtmosphere(world, x, y, z);
		if(room != null && room.getRawAirRatio() < 0.35F) {
			return Fluids.CARBONDIOXIDE;
		}
		return eelooAir;
	}

	private static FluidType getEelooAir() {
		if(ModFluids.EELOO_AIR != null && ModFluids.EELOO_AIR.type != null && ModFluids.EELOO_AIR.type != Fluids.NONE) {
			return ModFluids.EELOO_AIR.type;
		}
		return Fluids.CARBONDIOXIDE;
	}

	@Override
	public AudioWrapper createAudioLoop() {
		return MainRegistry.proxy.getLoopedSound(NTMSounds.ELECTRIC_MOTOR_LOOP, xCoord, yCoord, zCoord, 0.25F, 10F, 1.0F, 20);
	}

	@Override
	public void onChunkUnload() {
		super.onChunkUnload();
		if(this.audio != null) {
			this.audio.stopSound();
			this.audio = null;
		}
	}

	@Override
	public void invalidate() {
		super.invalidate();
		if(this.audio != null) {
			this.audio.stopSound();
			this.audio = null;
		}
	}

	@Override
	public void serialize(ByteBuf buf) {
		super.serialize(buf);
		buf.writeLong(this.power);
		this.compair.serialize(buf);
		buf.writeByte(this.blockedReason);
	}

	@Override
	public void deserialize(ByteBuf buf) {
		super.deserialize(buf);
		this.power = buf.readLong();
		FluidType prevType = this.compair != null ? this.compair.getTankType() : Fluids.NONE;
		this.compair.deserialize(buf);
		this.blockedReason = buf.readByte();
		FluidType nextType = this.compair != null ? this.compair.getTankType() : Fluids.NONE;
		if(prevType != nextType && this.worldObj != null && this.worldObj.isRemote) {
			this.worldObj.markBlockRangeForRenderUpdate(
					xCoord - 2, yCoord, zCoord - 2,
					xCoord + 2, yCoord, zCoord + 2);
		}
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		this.power = nbt.getLong("power");
		this.compair.readFromNBT(nbt, "compair");
		this.userConfigured = nbt.getBoolean("userConfigured");
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		nbt.setLong("power", this.power);
		this.compair.writeToNBT(nbt, "compair");
		nbt.setBoolean("userConfigured", this.userConfigured);
	}

	@Override
	public boolean canConnect(ForgeDirection dir) {
		return dir != ForgeDirection.UP && dir != ForgeDirection.DOWN;
	}

	@Override
	public boolean canConnect(FluidType type, ForgeDirection dir) {
		if(dir == ForgeDirection.UP || dir == ForgeDirection.DOWN) return false;
		if(this.compair == null || type == null || type == Fluids.NONE) return false;
		return type == this.compair.getTankType();
	}

	@Override public void setPower(long i) { this.power = i; }
	@Override public long getPower() { return this.power; }
	@Override public long getMaxPower() { return 2_000L; }

	@Override public FluidTank[] getAllTanks() { return new FluidTank[] { this.compair }; }
	@Override public FluidTank[] getSendingTanks() { return new FluidTank[] { this.compair }; }

	@Override
	public AxisAlignedBB getRenderBoundingBox() {
		if(this.bb == null) {
			this.bb = AxisAlignedBB.getBoundingBox(
					xCoord - 1,
					yCoord,
					zCoord - 1,
					xCoord + 2,
					yCoord + 1,
					zCoord + 2);
		}
		return this.bb;
	}

	private byte lastComparator = -1;

	public byte getComparatorValue() {
		return this.compair != null
				? com.makentmgreatagain.util.AddonRedstoneHelper.calcComparator(this.compair.getFill(), this.compair.getMaxFill()) : 0;
	}

	@Override
	public String[] getFunctionInfo() {
		return new String[] {
				PREFIX_VALUE + "power",
				PREFIX_VALUE + "fill",
				PREFIX_VALUE + "max",
				PREFIX_VALUE + "blocked",
				PREFIX_VALUE + "redstone"
		};
	}

	@Override
	public String provideRORValue(String name) {
		if((PREFIX_VALUE + "power").equals(name))    return "" + this.power;
		if((PREFIX_VALUE + "fill").equals(name))     return "" + (this.compair != null ? this.compair.getFill() : 0);
		if((PREFIX_VALUE + "max").equals(name))      return "" + (this.compair != null ? this.compair.getMaxFill() : 0);
		if((PREFIX_VALUE + "blocked").equals(name))  return "" + this.blockedReason;
		if((PREFIX_VALUE + "redstone").equals(name)) return "" + (com.makentmgreatagain.util.AddonRedstoneHelper.isPowered(worldObj, xCoord, yCoord, zCoord, getPorts()) ? 1 : 0);
		return null;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public double getMaxRenderDistanceSquared() {
		return 65536.0D;
	}
}
