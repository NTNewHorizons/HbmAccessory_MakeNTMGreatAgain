package com.makentmgreatagain.europa;

import java.util.List;
import java.util.Map;

import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.main.MainRegistry;
import com.hbm.module.portmanager.ModulePortManFluidAdaptive;
import com.hbm.module.portmanager.ModulePortManPower;
import com.hbm.sound.AudioWrapper;
import com.hbm.tileentity.TileEntityLoadedBase;
import com.hbm.tileentity.TilePort.PortDef;
import com.hbm.tileentity.network.TileEntityPipeBaseNT;
import com.hbm.util.fauxpointtwelve.DirPos;

import api.hbm.energymk2.IEnergyReceiverMK2;
import api.hbm.fluidmk2.IFluidStandardReceiverMK2;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.common.util.Constants;

/**
 * 「正压空气洗涤机」TileEntity（参考航天版大气排放器 2×3×2 架构，专职欧罗巴严密气密洁净室正压维持）：
 * <ul>
 *   <li>蓄电 100,000 HE：纯电过滤 50 HE/t（440 mB/s），通入淡水或氧气增效洗涤仅需 20 HE/t + 2 mB/s（640 mB/s）；</li>
 *   <li>自动对所在空间执行严格 6 向气密泛洪（最大 48×48×48 = 110,592 m³），断电或气密泄漏时立即撤除正压保护；</li>
 *   <li>客户端运转时顶部风扇平滑旋转、释放淡青白洁净气流粒子并伴随柔和风机声。</li>
 * </ul>
 */
public class TileEntityPositiveAirScrubber extends TileEntityLoadedBase
		implements IEnergyReceiverMK2, IFluidStandardReceiverMK2 {

	public static final long MAX_POWER = 100_000L;
	public static final long POWER_DRY_PER_TICK = 50L;
	public static final long POWER_WET_PER_TICK = 20L;
	public static final int  FLUID_CAPACITY = 16_000;

	public FluidTank tank;
	public long power;

	public boolean isSealed = false;
	public boolean isRunning = false;
	public int sealFailReason = EuropaCleanRoomManager.SealResult.FAIL_NONE;
	public int roomStatus = EuropaRoomAtmosphere.STATUS_UNSEALED;
	public int sealedVolume = 0;
	public int leakX = 0;
	public int leakY = 0;
	public int leakZ = 0;
	/** 未密闭时的具体漏气缺口方块坐标列表 [x0,y0,z0,...]（最多 24 格）。 */
	public int[] leakBlocks = new int[0];
	/** 右键触发漏气缺口高亮的自增序号（服务端递增并打包同步，客户端检测变化后高亮 7 秒）。 */
	public int leakHighlightNonce = 0;
	private int clientLastLeakNonce = -1;
	/** 室内雾霾浓度：0.0 = 完全净化洁净室，1.0 = 充满室外酸绿雾霾。 */
	public float hazeLevel = 1.0F;

	/** 客户端/服务端同步的气池比例快照，用于 HUD 与状态栏展示。 */
	public float syncedO2Ratio = 0.0F;
	public float syncedCO2Ratio = 0.0F;
	public float syncedRawRatio = 1.0F;
	public float syncedSmokeRatio = 0.0F;
	public float syncedOtherRatio = 0.0F;
	public float syncedToxicRatio = 0.0F;
	public float syncedCorrosiveRatio = 0.0F;
	public float syncedPressureKpa = 101.3F;
	public String topOtherGasName1 = "";
	public float topOtherGasRatio1 = 0.0F;
	public String topOtherGasName2 = "";
	public float topOtherGasRatio2 = 0.0F;

	public float fan = 0.0F;
	public float prevFan = 0.0F;

	private int sealCheckTimer = 0;
	private int gasTickCounter = 0;
	private int fluidTickCounter = 0;
	private int pipeAdaptTimer = 0;
	private int lastBreachCount = 1;
	private boolean pendingChunkReload = false;
	private EuropaCleanRoomManager.CleanCellVolume lastRoomCells = null;
	private EuropaRoomAtmosphere roomAtmosphere = null;
	private NBTTagCompound pendingAtmosphereNbt = null;
	private AudioWrapper audio;

	protected ModulePortManFluidAdaptive moduleFluidPorts;
	protected ModulePortManPower modulePowerPorts;
	protected PortDef[] cachedPorts;

	private AxisAlignedBB bb;

	public TileEntityPositiveAirScrubber() {
		this.tank = new FluidTank(Fluids.WATER, FLUID_CAPACITY);
		this.moduleFluidPorts = new ModulePortManFluidAdaptive(this).setInputTanks(getReceivingTanks());
		this.modulePowerPorts = new ModulePortManPower(this).onlyInput();
	}

	public static boolean isAcceptedWashFluid(FluidType type) {
		return type == Fluids.WATER || type == Fluids.OXYGEN;
	}

	@Override
	public void updateEntity() {
		if(!worldObj.isRemote) {
			// 空罐时自动适配紧邻管道的淡水/氧气流体类型，无需强制先用流体识别器切液
			if(tank.getFill() == 0) {
				if(pipeAdaptTimer <= 0) {
					pipeAdaptTimer = 10;
					autoAdaptAdjacentPipeFluid();
				} else {
					pipeAdaptTimer--;
				}
			}

			PortDef[] ports = getPorts();
			this.moduleFluidPorts.update(ports);
			this.modulePowerPorts.update(ports);

			// 定期重测气密状态（中小舱室每 10 tick 响应气闸开关门；大型厂房或室外未密封时放缓以节省服务器开销）
			if(sealCheckTimer <= 0) {
				recheckSeal();
				if(pendingChunkReload) {
					sealCheckTimer = 20;
				} else if(!isSealed) {
					sealCheckTimer = 40;
				} else if(sealedVolume > 65536) {
					sealCheckTimer = 60;
				} else if(sealedVolume > 16384) {
					sealCheckTimer = 40;
				} else if(sealedVolume > 4096) {
					sealCheckTimer = 20;
				} else {
					sealCheckTimer = 10;
				}
			} else {
				sealCheckTimer--;
			}

			boolean wetBoost = isAcceptedWashFluid(tank.getTankType()) && tank.getFill() > 0;
			long needPower = wetBoost ? POWER_WET_PER_TICK : POWER_DRY_PER_TICK;

			gasTickCounter++;
			boolean settleGas = (gasTickCounter >= 20);
			if(settleGas) {
				gasTickCounter = 0;
			}

			if(isSealed && power >= needPower) {
				power -= needPower;
				isRunning = true;
				if(wetBoost) {
					fluidTickCounter++;
					if(fluidTickCounter >= 10) {
						fluidTickCounter = 0;
						tank.setFill(Math.max(0, tank.getFill() - 1));
					}
				}
				if(roomAtmosphere != null) {
					roomAtmosphere.setStatus(EuropaRoomAtmosphere.STATUS_SEALED, 0);
					if(settleGas) {
						roomAtmosphere.tickScrubberSecond(wetBoost);
					}
					syncFieldsFromAtmosphere();
					this.roomAtmosphere = EuropaCleanRoomManager.updateRoomAtmosphere(
							worldObj, xCoord, yCoord, zCoord, lastRoomCells, roomAtmosphere);
					if(roomAtmosphere.isCompliantCleanRoom()) {
						EuropaSpaceCompat.registerScrubberAtmosphere(this);
					} else {
						EuropaSpaceCompat.unregisterScrubberAtmosphere(this);
					}
				}
			} else if(isSealed) {
				// 室内依然严格密封，只是洗涤机断电停机：锁住当前气池，不漏气也不再产氧
				isRunning = false;
				if(roomAtmosphere != null) {
					roomAtmosphere.setStatus(EuropaRoomAtmosphere.STATUS_SEALED, 0);
					if(settleGas) {
						roomAtmosphere.tickPassiveSecond();
					}
					syncFieldsFromAtmosphere();
					this.roomAtmosphere = EuropaCleanRoomManager.updateRoomAtmosphere(
							worldObj, xCoord, yCoord, zCoord, lastRoomCells, roomAtmosphere);
					if(roomAtmosphere.isCompliantCleanRoom()) {
						EuropaSpaceCompat.registerScrubberAtmosphere(this);
					} else {
						EuropaSpaceCompat.unregisterScrubberAtmosphere(this);
					}
				}
			} else {
				isRunning = false;
				EuropaSpaceCompat.unregisterScrubberAtmosphere(this);
				if(roomAtmosphere != null && lastRoomCells != null && roomAtmosphere.hasSignificantNonRawGases()) {
					// 气密破损或超限：绝不瞬间清空杂气，保留原气池转入缓慢泄压换气态（按缺口数 5%-15%/s 排空）
					roomAtmosphere.setStatus(EuropaRoomAtmosphere.STATUS_DEPRESSURIZING, lastBreachCount);
					if(settleGas) {
						float[] ventedPoll = roomAtmosphere.tickDepressurizeSecond(lastBreachCount);
						EuropaCleanRoomManager.emitVentedPollutionOutdoors(worldObj, leakX, leakY, leakZ, ventedPoll);
					}
					syncFieldsFromAtmosphere();
					if(roomAtmosphere.getRawAirRatio() >= 0.99F && !roomAtmosphere.hasSignificantNonRawGases()) {
						roomAtmosphere.setStatus(
								sealFailReason == EuropaCleanRoomManager.SealResult.FAIL_OVERSIZED
										? EuropaRoomAtmosphere.STATUS_OVERSIZED
										: EuropaRoomAtmosphere.STATUS_UNSEALED,
								lastBreachCount);
						syncFieldsFromAtmosphere();
						EuropaCleanRoomManager.unregisterCleanRoom(worldObj, xCoord, yCoord, zCoord);
					} else {
						EuropaCleanRoomManager.updateRoomAtmosphere(worldObj, xCoord, yCoord, zCoord, lastRoomCells, roomAtmosphere);
					}
				} else {
					// 全新未建压或已彻底泄压完毕
					this.hazeLevel = 1.0F;
					this.syncedO2Ratio = 0.0F;
					this.syncedCO2Ratio = 0.0F;
					this.syncedRawRatio = 1.0F;
					this.syncedSmokeRatio = 0.0F;
					this.syncedOtherRatio = 0.0F;
					this.syncedToxicRatio = 0.0F;
					this.syncedCorrosiveRatio = 0.0F;
					this.syncedPressureKpa = ItemAtmosphereDetector.getOutdoorPressureKpa(worldObj);
					this.topOtherGasName1 = "";
					this.topOtherGasRatio1 = 0.0F;
					this.topOtherGasName2 = "";
					this.topOtherGasRatio2 = 0.0F;
					this.roomStatus = (sealFailReason == EuropaCleanRoomManager.SealResult.FAIL_OVERSIZED)
							? EuropaRoomAtmosphere.STATUS_OVERSIZED
							: EuropaRoomAtmosphere.STATUS_UNSEALED;
					EuropaCleanRoomManager.unregisterCleanRoom(worldObj, xCoord, yCoord, zCoord);
				}
			}

			if(settleGas || (worldObj.getTotalWorldTime() % 10L) == 0L) {
				if(roomAtmosphere != null) {
					syncFieldsFromAtmosphere();
				}
				networkPackNT(100);
			}
		} else {
			prevFan = fan;
			if(isRunning) {
				fan += 32.0F;
				if(fan >= 360.0F) {
					fan -= 360.0F;
					prevFan -= 360.0F;
				}
				if(audio == null) {
					audio = createAudioLoop();
					if(audio != null) audio.startSound();
				} else if(!audio.isPlaying()) {
					audio = rebootAudio(audio);
				}
				if(audio != null) {
					audio.keepAlive();
					audio.updateVolume(getVolume(0.18F));
				}

				// 顶部淡青白洁净气流微粒
				if(worldObj.rand.nextInt(4) == 0) {
					ForgeDirection dir = ForgeDirection.getOrientation(Math.max(2, getBlockMetadata() - 10));
					ForgeDirection rot = dir.getRotation(ForgeDirection.UP);
					double cx = xCoord + 0.5D - dir.offsetX * 0.5D + rot.offsetX * 0.5D;
					double cz = zCoord + 0.5D - dir.offsetZ * 0.5D + rot.offsetZ * 0.5D;
					double px = cx + (worldObj.rand.nextDouble() - 0.5D) * 0.9D;
					double pz = cz + (worldObj.rand.nextDouble() - 0.5D) * 0.9D;
					worldObj.spawnParticle("reddust", px, yCoord + 2.95D, pz, -0.35D, 0.95D, 0.95D);
				}
			} else if(audio != null) {
				audio.stopSound();
				audio = null;
			}
		}
	}

	/** 当洗涤罐为空时，检查 8 个接口外侧的流体管道，若接入了淡水或氧气管道则自动切换储罐类型。 */
	private void autoAdaptAdjacentPipeFluid() {
		if(worldObj == null || tank.getFill() > 0) return;
		for(PortDef def : getPorts()) {
			if(def == null || def.portConnections == null) continue;
			for(DirPos con : def.portConnections) {
				TileEntity te = worldObj.getTileEntity(con.getX(), con.getY(), con.getZ());
				if(te instanceof TileEntityPipeBaseNT) {
					FluidType pipeType = ((TileEntityPipeBaseNT) te).getType();
					if(isAcceptedWashFluid(pipeType) && pipeType != tank.getTankType()) {
						tank.setTankType(pipeType);
						markDirty();
						return;
					}
				}
			}
		}
	}

	private void syncFieldsFromAtmosphere() {
		if(roomAtmosphere == null) return;
		this.roomStatus = roomAtmosphere.getStatus();
		this.hazeLevel = roomAtmosphere.getEffectiveHaze();
		this.syncedO2Ratio = roomAtmosphere.getO2Ratio();
		this.syncedCO2Ratio = roomAtmosphere.getCO2Ratio();
		this.syncedRawRatio = roomAtmosphere.getRawAirRatio();
		this.syncedSmokeRatio = roomAtmosphere.getSmokeRatio();
		this.syncedOtherRatio = roomAtmosphere.getOtherGasRatio();
		float[] hz = roomAtmosphere.computeHazardGasRatios();
		this.syncedToxicRatio = hz[0];
		this.syncedCorrosiveRatio = hz[1];
		this.syncedPressureKpa = ItemAtmosphereDetector.computeCurrentPressureKpa(worldObj, roomAtmosphere);

		List<Map.Entry<String, Float>> top = roomAtmosphere.getTopOtherGases(2);
		float total = roomAtmosphere.getTotalGasMb();
		if(top.size() >= 1) {
			this.topOtherGasName1 = top.get(0).getKey();
			this.topOtherGasRatio1 = total > 0.0F ? (top.get(0).getValue().floatValue() / total) : 0.0F;
		} else {
			this.topOtherGasName1 = "";
			this.topOtherGasRatio1 = 0.0F;
		}
		if(top.size() >= 2) {
			this.topOtherGasName2 = top.get(1).getKey();
			this.topOtherGasRatio2 = total > 0.0F ? (top.get(1).getValue().floatValue() / total) : 0.0F;
		} else {
			this.topOtherGasName2 = "";
			this.topOtherGasRatio2 = 0.0F;
		}
	}

	/** 立即执行一次严格气密检查并同步洁净空间注册表与房间气池。 */
	public void recheckSeal() {
		if(worldObj == null || worldObj.isRemote) return;
		ForgeDirection dir = ForgeDirection.getOrientation(Math.max(2, getBlockMetadata() - 10));
		EuropaCleanRoomManager.SealResult res = EuropaCleanRoomManager.evaluateSealedVolume(
				worldObj, xCoord, yCoord, zCoord, dir);
		if(res.isUnloaded()) {
			// 碰到未加载区块边界：保留上一帧有效气密/气池状态，不误判超限，等待区块加载后重检
			this.pendingChunkReload = true;
			if(this.sealFailReason == EuropaCleanRoomManager.SealResult.FAIL_OVERSIZED) {
				this.sealFailReason = EuropaCleanRoomManager.SealResult.FAIL_NONE;
			}
			return;
		}
		this.pendingChunkReload = false;

		this.isSealed = res.sealed;
		this.sealFailReason = res.failReason;
		this.sealedVolume = res.sealed ? res.cells.size() : 0;
		this.leakX = res.leakX;
		this.leakY = res.leakY;
		this.leakZ = res.leakZ;
		this.leakBlocks = res.sealed ? new int[0] : res.leakBlocks;
		this.lastBreachCount = res.getBreachBlockCount();

		if(res.sealed) {
			EuropaCleanRoomManager.CleanCellVolume prevCells = this.lastRoomCells;
			this.lastRoomCells = res.cells;
			EuropaRoomAtmosphere working = this.roomAtmosphere;
			if(working == null && this.pendingAtmosphereNbt != null) {
				working = new EuropaRoomAtmosphere(Math.max(1, res.cells.size()), this.hazeLevel);
				working.readFromNBT(this.pendingAtmosphereNbt);
				this.pendingAtmosphereNbt = null;
			}
			// 1) 先以真实未膨胀容积物理守恒合并/接管重叠的无洗涤机残留洁净室
			working = EuropaCleanRoomManager.absorbResidualZonesInCells(worldObj, res.cells, working);
			// 2) 若同一密封舱室内还有其他洗涤机，共享并物理合并为同一个权威房间气池
			working = EuropaCleanRoomManager.registerCleanRoom(
					worldObj, xCoord, yCoord, zCoord, res.cells, working);
			// 3) 若既无残留室也无同室洗涤机，则为全新密封房间创建默认气池并注册
			if(working == null) {
				working = new EuropaRoomAtmosphere(res.cells.size(), this.hazeLevel);
				working = EuropaCleanRoomManager.registerCleanRoom(
						worldObj, xCoord, yCoord, zCoord, res.cells, working);
			}
			// 4) 合并完成后再平滑适配实际房间格数，避免分舱/合舱产生幽灵气体或体积翻倍
			working.adaptVolume(res.cells.size());
			working.setStatus(EuropaRoomAtmosphere.STATUS_SEALED, 0);
			this.roomAtmosphere = working;
			// 若玩家刚关闭气闸内门/隔断门，把脱离出来的密闭子舱室按容积等比继承气池并转交保压
			if(prevCells != null && res.cells.size() < prevCells.size()) {
				EuropaCleanRoomManager.preservePartitionedSubRooms(worldObj, prevCells, res.cells, this.roomAtmosphere);
			}
			syncFieldsFromAtmosphere();
		} else {
			if(this.roomAtmosphere != null && this.lastRoomCells != null && this.roomAtmosphere.hasSignificantNonRawGases()) {
				this.roomAtmosphere.setStatus(EuropaRoomAtmosphere.STATUS_DEPRESSURIZING, this.lastBreachCount);
				EuropaCleanRoomManager.updateRoomAtmosphere(worldObj, xCoord, yCoord, zCoord, this.lastRoomCells, this.roomAtmosphere);
				syncFieldsFromAtmosphere();
			} else {
				this.roomStatus = (this.sealFailReason == EuropaCleanRoomManager.SealResult.FAIL_OVERSIZED)
						? EuropaRoomAtmosphere.STATUS_OVERSIZED
						: EuropaRoomAtmosphere.STATUS_UNSEALED;
				EuropaCleanRoomManager.unregisterCleanRoom(worldObj, xCoord, yCoord, zCoord);
			}
		}
	}

	/** 供其他逻辑查询本洗涤机当前关联的房间气池。 */
	public EuropaRoomAtmosphere getRoomAtmosphere() {
		return this.roomAtmosphere;
	}

	/** 右键洗涤机时立即复检气密：若处于未密闭状态，递增高亮序号并立即同步至客户端标红漏气方块 7 秒。 */
	public boolean triggerLeakHighlightOnClick() {
		if(worldObj == null || worldObj.isRemote) return false;
		recheckSeal();
		if(this.pendingChunkReload) {
			networkPackNT(100);
			return false;
		}
		if(!this.isSealed) {
			if(this.sealFailReason != EuropaCleanRoomManager.SealResult.FAIL_OVERSIZED) {
				this.leakHighlightNonce++;
			}
			networkPackNT(100);
			return true;
		}
		networkPackNT(100);
		return false;
	}

	/** 玩家拆掉洗涤机时，若当前室内依然严密气密，则把精确气池无缝转交为残留气密室，不瞬间变成 Eeloo大气。 */
	public void preserveSealedRoomOnBreak() {
		if(worldObj == null || worldObj.isRemote) return;
		if(this.isSealed && this.roomAtmosphere != null && this.lastRoomCells != null && !this.lastRoomCells.isEmpty()) {
			EuropaCleanRoomManager.preserveSealedZone(
					worldObj, xCoord, yCoord + 1, zCoord, this.lastRoomCells, this.roomAtmosphere);
		}
	}

	/**
	 * 2×3×2 底座 4 格的 8 向外露接口（每格 1 个唯一 PortDef 带 2 个外向连接方向，避免重复 BlockPos 覆盖节点）。
	 */
	public PortDef[] getPorts() {
		if(cachedPorts == null) {
			ForgeDirection dir = ForgeDirection.getOrientation(Math.max(2, getBlockMetadata() - 10));
			ForgeDirection rot = dir.getRotation(ForgeDirection.UP);
			cachedPorts = new PortDef[] {
				PortDef.make(xCoord, yCoord, zCoord, dir, rot.getOpposite()),
				PortDef.make(xCoord + rot.offsetX, yCoord, zCoord + rot.offsetZ, dir, rot),
				PortDef.make(xCoord - dir.offsetX, yCoord, zCoord - dir.offsetZ, dir.getOpposite(), rot.getOpposite()),
				PortDef.make(xCoord - dir.offsetX + rot.offsetX, yCoord, zCoord - dir.offsetZ + rot.offsetZ, dir.getOpposite(), rot)
			};
		}
		return cachedPorts;
	}

	@Override
	public AudioWrapper createAudioLoop() {
		return MainRegistry.proxy.getLoopedSound("hbm:block.motor", xCoord, yCoord, zCoord, 0.18F, 10.0F, 1.0F, 20);
	}

	@Override
	public void onChunkUnload() {
		super.onChunkUnload();
		if(worldObj != null && !worldObj.isRemote) {
			this.modulePowerPorts.destroy();
			this.moduleFluidPorts.destroy();
			EuropaCleanRoomManager.unregisterCleanRoom(worldObj, xCoord, yCoord, zCoord);
			EuropaSpaceCompat.unregisterScrubberAtmosphere(this);
		}
		if(audio != null) {
			audio.stopSound();
			audio = null;
		}
	}

	@Override
	public void invalidate() {
		super.invalidate();
		if(worldObj != null && !worldObj.isRemote) {
			this.modulePowerPorts.destroy();
			this.moduleFluidPorts.destroy();
			EuropaCleanRoomManager.unregisterCleanRoom(worldObj, xCoord, yCoord, zCoord);
			EuropaSpaceCompat.unregisterScrubberAtmosphere(this);
		}
		if(audio != null) {
			audio.stopSound();
			audio = null;
		}
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		this.power = nbt.getLong("power");
		this.tank.readFromNBT(nbt, "tank");
		this.isSealed = nbt.getBoolean("sealed");
		this.isRunning = nbt.getBoolean("running");
		this.sealFailReason = nbt.getInteger("fail");
		this.roomStatus = nbt.hasKey("rst") ? nbt.getInteger("rst")
				: (this.isSealed ? EuropaRoomAtmosphere.STATUS_SEALED : EuropaRoomAtmosphere.STATUS_UNSEALED);
		this.sealedVolume = nbt.getInteger("vol");
		this.leakX = nbt.getInteger("lx");
		this.leakY = nbt.getInteger("ly");
		this.leakZ = nbt.getInteger("lz");
		this.hazeLevel = nbt.hasKey("haze") ? nbt.getFloat("haze") : (this.isRunning ? 0.0F : 1.0F);
		if(nbt.hasKey("gasPool", Constants.NBT.TAG_COMPOUND)) {
			this.pendingAtmosphereNbt = (NBTTagCompound) nbt.getCompoundTag("gasPool").copy();
			this.roomAtmosphere = new EuropaRoomAtmosphere(Math.max(1, this.sealedVolume), this.hazeLevel);
			this.roomAtmosphere.readFromNBT(this.pendingAtmosphereNbt);
			syncFieldsFromAtmosphere();
		} else {
			this.pendingAtmosphereNbt = null;
			this.roomAtmosphere = null;
		}
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		nbt.setLong("power", this.power);
		this.tank.writeToNBT(nbt, "tank");
		nbt.setBoolean("sealed", this.isSealed);
		nbt.setBoolean("running", this.isRunning);
		nbt.setInteger("fail", this.sealFailReason);
		nbt.setInteger("rst", this.roomStatus);
		nbt.setInteger("vol", this.sealedVolume);
		nbt.setInteger("lx", this.leakX);
		nbt.setInteger("ly", this.leakY);
		nbt.setInteger("lz", this.leakZ);
		nbt.setFloat("haze", this.hazeLevel);
		if(this.roomAtmosphere != null) {
			nbt.setTag("gasPool", this.roomAtmosphere.writeToNBT());
		} else if(this.pendingAtmosphereNbt != null) {
			nbt.setTag("gasPool", this.pendingAtmosphereNbt.copy());
		}
	}

	@Override
	public void serialize(ByteBuf buf) {
		buf.writeLong(this.power);
		this.tank.serialize(buf);
		buf.writeBoolean(this.isSealed);
		buf.writeBoolean(this.isRunning);
		buf.writeByte(this.sealFailReason);
		buf.writeByte(this.roomStatus);
		buf.writeInt(this.sealedVolume);
		buf.writeInt(this.leakX);
		buf.writeInt(this.leakY);
		buf.writeInt(this.leakZ);
		buf.writeFloat(this.hazeLevel);
		buf.writeFloat(this.syncedO2Ratio);
		buf.writeFloat(this.syncedCO2Ratio);
		buf.writeFloat(this.syncedRawRatio);
		buf.writeFloat(this.syncedSmokeRatio);
		buf.writeFloat(this.syncedOtherRatio);
		buf.writeFloat(this.syncedToxicRatio);
		buf.writeFloat(this.syncedCorrosiveRatio);
		buf.writeFloat(this.syncedPressureKpa);
		boolean hasTop = this.syncedOtherRatio > 0.001F && this.topOtherGasName1 != null && !this.topOtherGasName1.isEmpty();
		buf.writeBoolean(hasTop);
		if(hasTop) {
			ByteBufUtils.writeUTF8String(buf, this.topOtherGasName1);
			buf.writeFloat(this.topOtherGasRatio1);
			boolean hasTop2 = this.topOtherGasName2 != null && !this.topOtherGasName2.isEmpty();
			buf.writeBoolean(hasTop2);
			if(hasTop2) {
				ByteBufUtils.writeUTF8String(buf, this.topOtherGasName2);
				buf.writeFloat(this.topOtherGasRatio2);
			}
		}
		buf.writeInt(this.leakHighlightNonce);
		int count = (!this.isSealed && this.sealFailReason != EuropaCleanRoomManager.SealResult.FAIL_OVERSIZED && this.leakBlocks != null)
				? Math.min(24, this.leakBlocks.length / 3) : 0;
		buf.writeByte(count);
		for(int i = 0; i < count; i++) {
			int dx = this.leakBlocks[i * 3] - this.leakX;
			int dy = this.leakBlocks[i * 3 + 1] - this.leakY;
			int dz = this.leakBlocks[i * 3 + 2] - this.leakZ;
			buf.writeByte(Math.max(-127, Math.min(127, dx)));
			buf.writeByte(Math.max(-127, Math.min(127, dy)));
			buf.writeByte(Math.max(-127, Math.min(127, dz)));
		}
	}

	@Override
	public void deserialize(ByteBuf buf) {
		this.power = buf.readLong();
		this.tank.deserialize(buf);
		this.isSealed = buf.readBoolean();
		this.isRunning = buf.readBoolean();
		this.sealFailReason = buf.readByte() & 0xFF;
		this.roomStatus = buf.readByte() & 0xFF;
		this.sealedVolume = buf.readInt();
		this.leakX = buf.readInt();
		this.leakY = buf.readInt();
		this.leakZ = buf.readInt();
		this.hazeLevel = buf.readFloat();
		this.syncedO2Ratio = buf.readFloat();
		this.syncedCO2Ratio = buf.readFloat();
		this.syncedRawRatio = buf.readFloat();
		this.syncedSmokeRatio = buf.readFloat();
		this.syncedOtherRatio = buf.readFloat();
		this.syncedToxicRatio = buf.readFloat();
		this.syncedCorrosiveRatio = buf.readFloat();
		this.syncedPressureKpa = buf.readFloat();
		if(buf.readBoolean()) {
			this.topOtherGasName1 = ByteBufUtils.readUTF8String(buf);
			this.topOtherGasRatio1 = buf.readFloat();
			if(buf.readBoolean()) {
				this.topOtherGasName2 = ByteBufUtils.readUTF8String(buf);
				this.topOtherGasRatio2 = buf.readFloat();
			} else {
				this.topOtherGasName2 = "";
				this.topOtherGasRatio2 = 0.0F;
			}
		} else {
			this.topOtherGasName1 = "";
			this.topOtherGasRatio1 = 0.0F;
			this.topOtherGasName2 = "";
			this.topOtherGasRatio2 = 0.0F;
		}
		int newNonce = buf.readInt();
		int count = buf.readByte() & 0xFF;
		if(count > 0 && count <= 24) {
			this.leakBlocks = new int[count * 3];
			for(int i = 0; i < count; i++) {
				this.leakBlocks[i * 3]     = this.leakX + buf.readByte();
				this.leakBlocks[i * 3 + 1] = this.leakY + buf.readByte();
				this.leakBlocks[i * 3 + 2] = this.leakZ + buf.readByte();
			}
		} else {
			this.leakBlocks = new int[0];
		}
		if(this.clientLastLeakNonce == -1) {
			this.clientLastLeakNonce = newNonce;
		} else if(newNonce != this.clientLastLeakNonce) {
			this.clientLastLeakNonce = newNonce;
			if(!this.isSealed && this.sealFailReason != EuropaCleanRoomManager.SealResult.FAIL_OVERSIZED
					&& this.worldObj != null && this.worldObj.provider != null
					&& com.makentmgreatagain.MakeNTMGreatAgain.proxy != null) {
				com.makentmgreatagain.MakeNTMGreatAgain.proxy.highlightAirScrubberLeaks(
						this.worldObj.provider.dimensionId,
						this.xCoord, this.yCoord, this.zCoord,
						this.leakX, this.leakY, this.leakZ,
						this.leakBlocks, 7000L);
			}
		}
	}

	@Override public FluidTank[] getAllTanks() { return new FluidTank[] { this.tank }; }
	@Override public FluidTank[] getReceivingTanks() { return new FluidTank[] { this.tank }; }

	@Override public void setPower(long i) { this.power = Math.max(0L, Math.min(MAX_POWER, i)); }
	@Override public long getPower() { return this.power; }
	@Override public long getMaxPower() { return MAX_POWER; }

	@Override
	public AxisAlignedBB getRenderBoundingBox() {
		if(bb == null) {
			bb = AxisAlignedBB.getBoundingBox(xCoord - 1, yCoord, zCoord - 1, xCoord + 2, yCoord + 3, zCoord + 2);
		}
		return bb;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public double getMaxRenderDistanceSquared() {
		return 65536.0D;
	}
}
