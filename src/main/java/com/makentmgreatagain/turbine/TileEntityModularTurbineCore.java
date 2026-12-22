package com.makentmgreatagain.turbine;

import com.makentmgreatagain.util.AddonRedstoneHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;

import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.inventory.fluid.trait.FT_Coolable;
import com.hbm.inventory.fluid.trait.FT_Coolable.CoolingType;
import com.hbm.tileentity.TileEntityLoadedBase;
import com.hbm.tileentity.TilePort.PortDef;
import com.hbm.util.fauxpointtwelve.BlockPos;
import com.hbm.util.i18n.I18nUtil;

import api.hbm.energymk2.IEnergyProviderMK2;
import api.hbm.fluidmk2.IFluidStandardTransceiverMK2;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 模块化奇数截面蒸汽涡轮主控核心（挂载于 {@link BlockTurbineStator}）。
 *
 * <p>结构规则（沿水平轴向 X 或 Z，中心轴贯穿定子核心）：</p>
 * <ul>
 *   <li>外截面为奇数正方形 {@code D×D}（{@code D ∈ {3,5,7,9,11,13,15}}），外圈与两端端墙由
 *       机壳 / 端口 / 定子核心组成；</li>
 *   <li>内腔 {@code (D-2)×(D-2)} 的每一层若填满涡轮叶片（可混搭 5 种材质），即计为 1 级有效叶片；</li>
 *   <li>整条结构至少需 1 个进汽口（meta 0）与 1 个排汽口（meta 1）；供电可通过供电口（meta 2）或定子核心自身导出；</li>
 *   <li>无 GUI，所有组件准星对准均复用余热锅炉风格 {@code ILookOverlay} HUD 显示完整工况。</li>
 * </ul>
 */
public class TileEntityModularTurbineCore extends TileEntityLoadedBase
		implements IEnergyProviderMK2, IFluidStandardTransceiverMK2, api.hbm.redstoneoverradio.IRORValueProvider {

	/** 客户端缓存活跃核心集合（无客户端类依赖，专用服务端安全），使纯方块无需创建 TileEntity 也能 O(1) 弹出统一 HUD。 */
	public static final Set<TileEntityModularTurbineCore> CLIENT_CORES =
			Collections.newSetFromMap(new WeakHashMap<TileEntityModularTurbineCore, Boolean>());

	public static final byte STATUS_INCOMPLETE = 0;
	public static final byte STATUS_IDLE = 1;
	public static final byte STATUS_RUNNING = 2;
	public static final byte STATUS_CAPPED = 3;

	public static final int BASE_IN_TANK = 128_000;
	public static final int BASE_OUT_TANK = 1_280_000;

	public FluidTank[] tanks;
	public long powerBuffer = 0L;

	// ---- 结构状态（同步至客户端供 HUD 显示）----
	public boolean formed = false;
	public byte status = STATUS_INCOMPLETE;
	public String failKey = "mnga.mturbine.err.no_shell";
	public int diameter = 0;
	public int length = 0;
	public int stageCount = 0;
	public int axisDirOrd = ForgeDirection.EAST.ordinal();
	public int negLen = 0;
	public int posLen = 0;
	public int minX, minY, minZ, maxX, maxY, maxZ;
	public int[] bladeCounts = new int[ModularTurbineMath.BLADES.length];
	public byte[] sliceMats = new byte[0];
	public byte[] sliceOuterR = new byte[0]; // 内腔每层外截面半径 (1..7)
	public byte[] sliceBladeR = new byte[0]; // 内腔每层叶片芯半径 (-1=空腔, 0=1x1, 1=3x3...)
	public byte endOuterR0 = 1;              // 负端墙 (s == -negLen) 外截面半径
	public byte endOuterR1 = 1;              // 正端墙 (s == posLen) 外截面半径
	public byte profileType = 0;
	public byte inletD = 3;
	public byte exitD = 3;
	public byte cavityCount = 0;
	public byte dominantCasingMeta = 0;
	public byte[] windowCoords = new byte[0]; // [relS, relU, relV] per window block
	public byte[] portCoords = new byte[0];   // [relS, relU, relV, meta] per port block
	public int warningMask = 0;

	// ---- 客户端 3D 旋转叶片与蒸汽流相位插值 ----
	public float rotorAngle = 0.0F;
	public float prevRotorAngle = 0.0F;
	public float steamPhase = 0.0F;
	public float prevSteamPhase = 0.0F;

	// ---- 实时工况（同步至客户端）----
	public double spin = 0.0D;
	public double efficiency = 0.0D;
	public long lastOutputHe = 0L;
	public int lastSteamUsed = 0;
	public int lastExhaustOut = 0;
	public long maxOutputCap = 250_000L;

	private double flywheelEnergy = 0.0D;
	private double flywheelMaxEnergy = 1.0e7D;
	private double casingEffBonus = 0.0D;
	private int scanCooldown = 0;
	private boolean needsPortRebuild = true;
	private int lastSyncTick = 0;
	private ModularTurbineMath.TurbineMetrics metrics = new ModularTurbineMath.TurbineMetrics();
	private ModularTurbineMath.SliceSpec[] cachedSliceSpecs = new ModularTurbineMath.SliceSpec[0];

	private List<PortDef> cachedInPorts = new ArrayList<PortDef>();
	private List<PortDef> cachedOutPorts = new ArrayList<PortDef>();
	private List<PortDef> cachedPowerPorts = new ArrayList<PortDef>();

	public TileEntityModularTurbineCore() {
		this.tanks = new FluidTank[2];
		this.tanks[0] = new FluidTank(Fluids.STEAM, BASE_IN_TANK);
		this.tanks[1] = new FluidTank(Fluids.SPENTSTEAM, BASE_OUT_TANK);
	}

	@Override
	public void validate() {
		super.validate();
		if(worldObj != null && worldObj.isRemote) {
			registerClientCore(this);
		}
	}

	@Override
	public void invalidate() {
		super.invalidate();
		if(worldObj != null && worldObj.isRemote) {
			unregisterClientCore(this);
		}
	}

	@Override
	public void onChunkUnload() {
		super.onChunkUnload();
		if(worldObj != null && worldObj.isRemote) {
			unregisterClientCore(this);
		}
	}

	private static void registerClientCore(TileEntityModularTurbineCore core) {
		CLIENT_CORES.add(core);
	}

	private static void unregisterClientCore(TileEntityModularTurbineCore core) {
		CLIENT_CORES.remove(core);
	}

	public void requestRescan() {
		this.scanCooldown = 0;
	}

	public boolean containsBlock(int x, int y, int z) {
		if(!this.formed || x < this.minX || x > this.maxX
				|| y < this.minY || y > this.maxY
				|| z < this.minZ || z > this.maxZ) {
			return false;
		}
		ForgeDirection axis = ForgeDirection.getOrientation(this.axisDirOrd);
		if(axis != ForgeDirection.EAST && axis != ForgeDirection.SOUTH) return true;
		ForgeDirection perp = (axis == ForgeDirection.EAST) ? ForgeDirection.SOUTH : ForgeDirection.EAST;
		int dx = x - this.xCoord;
		int dz = z - this.zCoord;
		int s = dx * axis.offsetX + dz * axis.offsetZ;
		int u = dx * perp.offsetX + dz * perp.offsetZ;
		int v = y - this.yCoord;
		int sr;
		if(s == -this.negLen) {
			sr = this.endOuterR0;
		} else if(s == this.posLen) {
			sr = this.endOuterR1;
		} else {
			int idx = s - (-this.negLen + 1);
			sr = (this.sliceOuterR != null && idx >= 0 && idx < this.sliceOuterR.length)
					? this.sliceOuterR[idx]
					: ((this.diameter - 1) / 2);
		}
		return Math.abs(u) <= sr && Math.abs(v) <= sr;
	}

	public int getStatorMeta() {
		if(worldObj == null) return 0;
		return Math.max(0, Math.min(ModularTurbineMath.STATORS.length - 1,
				worldObj.getBlockMetadata(xCoord, yCoord, zCoord)));
	}

	public int getSteamTier() {
		FluidType t = this.tanks[0].getTankType();
		if(t == Fluids.ULTRAHOTSTEAM) return 3;
		if(t == Fluids.SUPERHOTSTEAM) return 2;
		if(t == Fluids.HOTSTEAM) return 1;
		return 0;
	}

	public boolean setSteamType(FluidType selected, EntityPlayer player) {
		if(!ModularTurbineMath.isAllowedSteam(selected)) {
			if(player != null && !worldObj.isRemote) {
				ChatComponentTranslation msg = new ChatComponentTranslation("mnga.mturbine.msg.invalid_steam");
				msg.getChatStyle().setColor(EnumChatFormatting.RED);
				player.addChatComponentMessage(msg);
			}
			return false;
		}
		if(this.tanks[0].getTankType() != selected) {
			this.tanks[0].setTankType(selected);
			this.tanks[0].setFill(0);
			FluidType ex = ModularTurbineMath.getExhaustFluid(selected);
			this.tanks[1].setTankType(ex);
			this.tanks[1].setFill(0);
			this.needsPortRebuild = true;
			this.scanCooldown = 0;
			this.markDirty();
			this.syncPortBlocks();
		}
		if(player != null && !worldObj.isRemote) {
			ChatComponentTranslation msg = new ChatComponentTranslation(
					"mnga.mturbine.msg.steam_set", I18nUtil.resolveKey(selected.getUnlocalizedName()));
			msg.getChatStyle().setColor(EnumChatFormatting.YELLOW);
			player.addChatComponentMessage(msg);
		}
		return true;
	}

	@Override
	public void updateEntity() {
		if(worldObj == null) return;
		if(worldObj.isRemote) {
			registerClientCore(this);
			this.prevRotorAngle = this.rotorAngle;
			this.prevSteamPhase = this.steamPhase;
			if(this.formed && (this.spin > 0.001D || this.lastSteamUsed > 0)) {
				float speed = this.spin >= 0.5D ? 32.0F : (float) (Math.pow(this.spin * 2.0D, 0.55D) * 32.0F);
				this.rotorAngle += speed;
				if(this.rotorAngle >= 360.0F) {
					this.rotorAngle -= 360.0F;
					this.prevRotorAngle -= 360.0F;
				}
				// 蒸汽粒子累计位移（格/tick，与转子转速无缝同步，无突变抖动）
				float flow = (float) Math.min(1.0D, Math.log10(1.0D + Math.max(0, this.lastSteamUsed) * 0.05D) / 3.0D);
				float stepBlocks = (float) (0.04D + this.spin * 0.42D + flow * 0.14D);
				this.steamPhase += stepBlocks;
				if(this.steamPhase > 10000.0F) {
					this.steamPhase -= 10000.0F;
					this.prevSteamPhase -= 10000.0F;
				}
			}
			return;
		}

		if(this.scanCooldown <= 0) {
			rescanStructure();
			this.scanCooldown = 60;
		} else {
			this.scanCooldown--;
		}

		int statorMeta = getStatorMeta();
		ModularTurbineMath.StatorSpec stator = ModularTurbineMath.getStator(statorMeta);
		this.maxOutputCap = stator.maxPowerPerTick;

		if(this.needsPortRebuild) {
			rebuildPorts();
			this.needsPortRebuild = false;
		}

		if(this.formed) {
			this.updatePortPOFIFO();
		}

		this.powerBuffer = 0L;
		this.lastSteamUsed = 0;
		this.lastExhaustOut = 0;
		this.lastOutputHe = 0L;

		if(!this.formed) {
			this.status = STATUS_INCOMPLETE;
			this.spin = 0.0D;
			this.flywheelEnergy = 0.0D;
		} else {
			FluidType in = this.tanks[0].getTankType();
			if(!ModularTurbineMath.isAllowedSteam(in)) {
				this.tanks[0].setTankType(Fluids.STEAM);
				in = Fluids.STEAM;
			}
			FluidType out = ModularTurbineMath.getExhaustFluid(in);
			if(this.tanks[1].getTankType() != out) {
				this.tanks[1].setTankType(out);
			}

			FT_Coolable trait = in.getTrait(FT_Coolable.class);
			if(trait != null && this.metrics.maxOpsPerTick > 0) {
				double eff = this.metrics.efficiency * trait.getEfficiency(CoolingType.TURBINE);
				int inputOps = Math.min(this.metrics.maxOpsPerTick, this.tanks[0].getFill() / trait.amountReq);
				int outputOps = (this.tanks[1].getMaxFill() - this.tanks[1].getFill()) / trait.amountProduced;
				int ops = Math.min(inputOps, outputOps);
				long generated = 0L;

				boolean rsPaused = com.makentmgreatagain.util.AddonRedstoneHelper.isPowered(worldObj, xCoord, yCoord, zCoord);
				if(ops > 0 && !rsPaused) {
					this.lastSteamUsed = ops * trait.amountReq;
					this.lastExhaustOut = ops * trait.amountProduced;
					this.tanks[0].setFill(this.tanks[0].getFill() - this.lastSteamUsed);
					this.tanks[1].setFill(this.tanks[1].getFill() + this.lastExhaustOut);
					generated = (long) Math.floor(ops * trait.heatEnergy * eff);
					this.flywheelEnergy += generated;
					this.markDirty();
				}

				long theoreticalMax = (long) Math.max(1L, Math.floor(this.metrics.maxOpsPerTick * trait.heatEnergy * eff));
				// 转动惯量缓冲（对齐 HBM 工业蒸汽涡轮手感）
				this.flywheelMaxEnergy = Math.max(2.0e6D, theoreticalMax * 35.0D * Math.max(0.5D, this.metrics.flywheelMass / 4.0D));
				if(this.flywheelEnergy > this.flywheelMaxEnergy * 1.25D) {
					this.flywheelEnergy = this.flywheelMaxEnergy * 1.25D;
				}
				this.spin = Math.max(0.0D, Math.min(1.0D, this.flywheelEnergy / this.flywheelMaxEnergy));

				long rawOut = Math.min((long) Math.floor(Math.max(this.spin, 0.05D) * theoreticalMax), (long) this.flywheelEnergy);
				this.flywheelEnergy -= rawOut;
				if(rawOut > stator.maxPowerPerTick) {
					this.powerBuffer = stator.maxPowerPerTick;
					this.status = STATUS_CAPPED;
				} else {
					this.powerBuffer = rawOut;
					this.status = (rawOut > 0L || ops > 0) ? STATUS_RUNNING : STATUS_IDLE;
				}
				this.lastOutputHe = this.powerBuffer;
			}
		}

		byte cmp = getComparatorValue();
		if(cmp != this.lastComparator) {
			this.lastComparator = cmp;
			AddonRedstoneHelper.notifyPorts(worldObj, xCoord, yCoord, zCoord, getBlockType(), this.cachedInPorts.toArray(new PortDef[0]));
			AddonRedstoneHelper.notifyPorts(worldObj, xCoord, yCoord, zCoord, null, this.cachedOutPorts.toArray(new PortDef[0]));
			AddonRedstoneHelper.notifyPorts(worldObj, xCoord, yCoord, zCoord, null, this.cachedPowerPorts.toArray(new PortDef[0]));
		}

		// 按世界 tick 对齐每 10 tick 同步，确保每 20 tick 必中 TileEntityLoadedBase.networkPackNT 底层心跳，避免重进区块后客户端长期未成型
		if(this.worldObj.getTotalWorldTime() % 10L == 0L) {
			this.lastSyncTick = 0;
			this.networkPackNT(80);
		}
	}

	private void rebuildPorts() {
		this.destroyAllPorts();
		this.powerPorts = null;
		this.fluidInPorts = null;
		this.fluidOutPorts = null;
		if(!this.formed) return;

		if(!this.cachedPowerPorts.isEmpty()) {
			this.setupPowerPorts(this.cachedPowerPorts.toArray(new PortDef[0]));
		}
		if(!this.cachedInPorts.isEmpty()) {
			this.setupFluidInPorts(new FluidTank[] { this.tanks[0] }, PortDef.combine(this.cachedInPorts.toArray(new PortDef[0])));
		}
		if(!this.cachedOutPorts.isEmpty()) {
			this.setupFluidOutPorts(new FluidTank[] { this.tanks[1] }, PortDef.combine(this.cachedOutPorts.toArray(new PortDef[0])));
		}
		this.syncPortBlocks();
	}

	private void syncPortBlocks() {
		if(worldObj == null || worldObj.isRemote) return;
		syncPortList(this.cachedInPorts);
		syncPortList(this.cachedOutPorts);
		syncPortList(this.cachedPowerPorts);
	}

	private void syncPortList(List<PortDef> list) {
		for(PortDef def : list) {
			if(def == null || def.portPositions == null) continue;
			for(BlockPos bp : def.portPositions) {
				if(bp == null) continue;
				int px = bp.getX(), py = bp.getY(), pz = bp.getZ();
				if(px == this.xCoord && py == this.yCoord && pz == this.zCoord) continue;
				worldObj.markBlockForUpdate(px, py, pz);
				worldObj.notifyBlocksOfNeighborChange(px, py, pz, worldObj.getBlock(px, py, pz));
			}
		}
	}

	/** 沿两个水平轴向（X 或 Z）自动识别奇数截面 D×D（3..15）模块化涡轮。 */
	public void rescanStructure() {
		boolean wasFormed = this.formed;
		int oldDiameter = this.diameter;
		int oldLength = this.length;
		int oldStages = this.stageCount;
		int oldInCount = this.cachedInPorts.size();
		int oldOutCount = this.cachedOutPorts.size();
		int oldPwrCount = this.cachedPowerPorts.size();

		this.formed = false;
		this.cachedInPorts.clear();
		this.cachedOutPorts.clear();
		this.cachedPowerPorts.clear();
		this.diameter = 0;
		this.length = 0;
		this.negLen = 0;
		this.posLen = 0;
		this.stageCount = 0;
		this.warningMask = 0;
		this.sliceMats = new byte[0];
		this.sliceOuterR = new byte[0];
		this.sliceBladeR = new byte[0];
		this.cachedSliceSpecs = new ModularTurbineMath.SliceSpec[0];
		this.endOuterR0 = 1;
		this.endOuterR1 = 1;
		this.profileType = 0;
		this.inletD = 3;
		this.exitD = 3;
		this.cavityCount = 0;
		this.windowCoords = new byte[0];
		this.portCoords = new byte[0];
		this.dominantCasingMeta = 0;
		for(int i = 0; i < this.bladeCounts.length; i++) this.bladeCounts[i] = 0;

		if(tryScanAxis(ForgeDirection.EAST) || tryScanAxis(ForgeDirection.SOUTH)) {
			this.formed = true;
			this.metrics = ModularTurbineMath.evaluateSlices(
					this.cachedSliceSpecs, getStatorMeta(), this.tanks[0].getTankType());
			this.metrics.efficiency *= (1.0D + this.casingEffBonus);
			this.efficiency = this.metrics.efficiency;
			this.warningMask = this.metrics.warnings;
			this.profileType = (byte) this.metrics.profileType;
			this.inletD = (byte) this.metrics.inletD;
			this.exitD = (byte) this.metrics.exitD;
			this.cavityCount = (byte) this.metrics.cavityCount;

			int bore = Math.max(1, this.diameter - 2);
			int scale = Math.max(1, bore * bore);
			int targetIn = Math.min(8_000_000, Math.max(BASE_IN_TANK, 16_000 * scale));
			int targetOut = Math.min(40_000_000, Math.max(BASE_OUT_TANK, targetIn * 4));
			this.tanks[0].changeTankSize(targetIn);
			this.tanks[1].changeTankSize(targetOut);
		} else {
			this.metrics = new ModularTurbineMath.TurbineMetrics();
			this.efficiency = 0.0D;
		}

		if(wasFormed != this.formed || oldDiameter != this.diameter || oldLength != this.length
				|| oldStages != this.stageCount || oldInCount != this.cachedInPorts.size()
				|| oldOutCount != this.cachedOutPorts.size() || oldPwrCount != this.cachedPowerPorts.size()) {
			this.needsPortRebuild = true;
			this.lastSyncTick = 10;
		}
	}

	private boolean tryScanAxis(ForgeDirection axis) {
		ForgeDirection perp = (axis == ForgeDirection.EAST) ? ForgeDirection.SOUTH : ForgeDirection.EAST;

		// 1. 从定子核心探测端墙半径 r0（奇数截面 3..15）
		int r0 = detectEndWallRadius(xCoord, yCoord, zCoord, perp);
		if(r0 < 1 || r0 > 7 || !isFullShellWall(xCoord, yCoord, zCoord, perp, r0)) {
			this.failKey = "mnga.mturbine.err.no_shell";
			return false;
		}

		// 2. 向正负两个轴向分别探测哪一侧存在合法变径/等径涡轮腔体及对面端墙
		return tryScanDirection(axis, perp, r0, 1) || tryScanDirection(axis, perp, r0, -1);
	}

	private int detectEndWallRadius(int cx, int cy, int cz, ForgeDirection perp) {
		int rPos = 0, rNeg = 0;
		for(int i = 1; i <= 7; i++) {
			if(isShellBlock(cx + perp.offsetX * i, cy, cz + perp.offsetZ * i)) rPos = i;
			else break;
		}
		for(int i = 1; i <= 7; i++) {
			if(isShellBlock(cx - perp.offsetX * i, cy, cz - perp.offsetZ * i)) rNeg = i;
			else break;
		}
		return Math.min(rPos, rNeg);
	}

	private int detectSliceRadius(int cx, int cy, int cz, ForgeDirection perp) {
		int rPos = 0, rNeg = 0, rUp = 0, rDn = 0;
		for(int i = 1; i <= 7; i++) { if(isShellBlock(cx + perp.offsetX * i, cy, cz + perp.offsetZ * i)) { rPos = i; break; } }
		for(int i = 1; i <= 7; i++) { if(isShellBlock(cx - perp.offsetX * i, cy, cz - perp.offsetZ * i)) { rNeg = i; break; } }
		for(int i = 1; i <= 7; i++) { if(isShellBlock(cx, cy + i, cz)) { rUp = i; break; } }
		for(int i = 1; i <= 7; i++) { if(isShellBlock(cx, cy - i, cz)) { rDn = i; break; } }
		if(rPos == 0 || rNeg == 0 || rUp == 0 || rDn == 0) return -1;
		int r = Math.min(Math.min(rPos, rNeg), Math.min(rUp, rDn));
		return (r >= 1 && r <= 7 && isRingShell(cx, cy, cz, perp, r)) ? r : -1;
	}

	private boolean tryScanDirection(ForgeDirection axis, ForgeDirection perp, int r0, int dirSign) {
		List<Integer> innerRs = new ArrayList<Integer>();
		int oppDist = -1;
		int oppR = -1;

		for(int d = 1; d < ModularTurbineMath.MAX_LENGTH; d++) {
			int s = d * dirSign;
			int sx = xCoord + axis.offsetX * s;
			int sz = zCoord + axis.offsetZ * s;

			int rEnd = detectEndWallRadius(sx, yCoord, sz, perp);
			if(rEnd >= 1 && isFullShellWall(sx, yCoord, sz, perp, rEnd)) {
				oppDist = d;
				oppR = rEnd;
				break;
			}
			int rS = detectSliceRadius(sx, yCoord, sz, perp);
			if(rS < 1) break;
			innerRs.add(Integer.valueOf(rS));
		}

		if(oppDist < 2) {
			if(this.failKey == null || this.failKey.isEmpty()) this.failKey = "mnga.mturbine.err.open_shell";
			return false;
		}
		int totalLen = oppDist + 1;
		if(totalLen < 3 || totalLen > ModularTurbineMath.MAX_LENGTH) {
			this.failKey = "mnga.mturbine.err.bad_length";
			return false;
		}

		int nLen = (dirSign < 0) ? oppDist : 0;
		int pLen = (dirSign > 0) ? oppDist : 0;
		int oppS = (dirSign > 0) ? oppDist : -oppDist;
		ForgeDirection oppDir = (dirSign > 0) ? axis : axis.getOpposite();

		int innerCount = totalLen - 2;
		byte[] matsArr = new byte[innerCount];
		byte[] outerRArr = new byte[innerCount];
		byte[] bladeRArr = new byte[innerCount];
		ModularTurbineMath.SliceSpec[] orderedSpecs = new ModularTurbineMath.SliceSpec[innerCount];
		for(int i = 0; i < innerCount; i++) {
			matsArr[i] = -1;
			bladeRArr[i] = -1;
		}

		List<PortDef> inPorts = new ArrayList<PortDef>();
		List<PortDef> outPorts = new ArrayList<PortDef>();
		List<PortDef> pwrPorts = new ArrayList<PortDef>();
		int[] counts = new int[ModularTurbineMath.BLADES.length];
		int stages = 0;
		int maxR = Math.max(r0, oppR);

		int bMinX = Integer.MAX_VALUE, bMinY = Integer.MAX_VALUE, bMinZ = Integer.MAX_VALUE;
		int bMaxX = Integer.MIN_VALUE, bMaxY = Integer.MIN_VALUE, bMaxZ = Integer.MIN_VALUE;
		int casingCount = 0, steelCount = 0, duraCount = 0, zircCount = 0;
		List<Byte> winList = new ArrayList<Byte>();
		List<Byte> portList = new ArrayList<Byte>();
		boolean hasOppCenterPower = false;
		boolean hasInletOnStatorEnd = false;
		boolean hasExhaustOnOppEnd = false;

		// 严格按 d = 0 (定子进汽端) -> oppDist (对面排汽端) 扫描
		for(int d = 0; d <= oppDist; d++) {
			int s = d * dirSign;
			boolean isStatorEnd = (d == 0);
			boolean isOppEnd = (d == oppDist);
			boolean isEnd = isStatorEnd || isOppEnd;
			int rCur = isStatorEnd ? r0 : (isOppEnd ? oppR : innerRs.get(d - 1).intValue());
			if(rCur > maxR) maxR = rCur;

			int cx = xCoord + axis.offsetX * s;
			int cz = zCoord + axis.offsetZ * s;

			int sliceBladeCount = 0;
			int bMinU = Integer.MAX_VALUE, bMaxU = Integer.MIN_VALUE;
			int bMinV = Integer.MAX_VALUE, bMaxV = Integer.MIN_VALUE;
			int[] sliceCounts = new int[ModularTurbineMath.BLADES.length];

			for(int u = -rCur; u <= rCur; u++) {
				for(int v = -rCur; v <= rCur; v++) {
					int bx = cx + perp.offsetX * u;
					int by = yCoord + v;
					int bz = cz + perp.offsetZ * u;

					if(bx < bMinX) bMinX = bx;
					if(by < bMinY) bMinY = by;
					if(bz < bMinZ) bMinZ = bz;
					if(bx > bMaxX) bMaxX = bx;
					if(by > bMaxY) bMaxY = by;
					if(bz > bMaxZ) bMaxZ = bz;

					boolean isBorder = (Math.abs(u) == rCur || Math.abs(v) == rCur);
					Block blk = worldObj.getBlock(bx, by, bz);

					if(isEnd || isBorder) {
						if(!isShellBlock(bx, by, bz)) {
							this.failKey = "mnga.mturbine.err.open_shell";
							return false;
						}
						if(blk instanceof BlockTurbineCasing) {
							casingCount++;
							int cm = worldObj.getBlockMetadata(bx, by, bz);
							if(cm == 1) duraCount++;
							else if(cm == 2) zircCount++;
							else steelCount++;
						}
						if(blk instanceof BlockTurbineWindow) {
							if(winList.size() < 768) {
								winList.add(Byte.valueOf((byte) s));
								winList.add(Byte.valueOf((byte) u));
								winList.add(Byte.valueOf((byte) v));
							}
						}
						if(blk instanceof BlockTurbinePort) {
							int pm = worldObj.getBlockMetadata(bx, by, bz);
							if(pm == 0 && !isStatorEnd) {
								this.failKey = "mnga.mturbine.err.inlet_pos";
								return false;
							}
							if(pm == 1 && !isOppEnd) {
								this.failKey = "mnga.mturbine.err.exhaust_pos";
								return false;
							}
							if(pm == 2 && (!isOppEnd || u != 0 || v != 0)) {
								this.failKey = "mnga.mturbine.err.power_pos";
								return false;
							}
							if(portList.size() < 512) {
								portList.add(Byte.valueOf((byte) s));
								portList.add(Byte.valueOf((byte) u));
								portList.add(Byte.valueOf((byte) v));
								portList.add(Byte.valueOf((byte) pm));
							}
							TileEntity pte = worldObj.getTileEntity(bx, by, bz);
							if(pte instanceof TileEntityModularTurbinePort) {
								((TileEntityModularTurbinePort) pte).cachedPosition = new BlockPos(xCoord, yCoord, zCoord);
								pte.markDirty();
							}
							List<ForgeDirection> outDirs = computeOutDirs(axis, perp, s, -nLen, pLen, u, v, rCur);
							for(ForgeDirection dOut : outDirs) {
								if(pm == 0) {
									inPorts.add(PortDef.make(bx, by, bz, dOut));
									hasInletOnStatorEnd = true;
								} else if(pm == 1) {
									outPorts.add(PortDef.make(bx, by, bz, dOut));
									hasExhaustOnOppEnd = true;
								} else if(pm == 2 && dOut == oppDir) {
									pwrPorts.add(PortDef.make(bx, by, bz, dOut));
									hasOppCenterPower = true;
								}
							}
						}
					} else {
						// 内腔：允许满铺、居中奇数正方形叶片芯（含 1×1）或全空腔
						if(blk instanceof BlockTurbineBlade) {
							sliceBladeCount++;
							if(u < bMinU) bMinU = u;
							if(u > bMaxU) bMaxU = u;
							if(v < bMinV) bMinV = v;
							if(v > bMaxV) bMaxV = v;
							int bm = worldObj.getBlockMetadata(bx, by, bz);
							if(bm >= 0 && bm < counts.length) {
								counts[bm]++;
								sliceCounts[bm]++;
							}
						} else if(!blk.isAir(worldObj, bx, by, bz)) {
							// 内腔中若有非叶片非空气方块（如多余机壳/杂物），判未成型防止穿模
							this.failKey = "mnga.mturbine.err.partial_stage";
							return false;
						}
					}
				}
			}

			if(!isEnd) {
				int bladeR = -1;
				int dom = -1;
				if(sliceBladeCount > 0) {
					// 校验是否为严格居中奇数正方形（1×1, 3×3, 5×5 ... <= 内腔边长）
					if(bMinU != -bMaxU || bMinV != -bMaxV || bMaxU != bMaxV) {
						this.failKey = "mnga.mturbine.err.partial_stage";
						return false;
					}
					bladeR = bMaxU;
					int side = bladeR * 2 + 1;
					if(sliceBladeCount != side * side) {
						this.failKey = "mnga.mturbine.err.partial_stage";
						return false;
					}
					dom = 0;
					for(int i = 1; i < sliceCounts.length; i++) {
						if(sliceCounts[i] > sliceCounts[dom]) dom = i;
					}
					stages++;
				}
				int sIdx = s - (-nLen + 1);
				if(sIdx >= 0 && sIdx < innerCount) {
					outerRArr[sIdx] = (byte) rCur;
					bladeRArr[sIdx] = (byte) bladeR;
					matsArr[sIdx] = (byte) dom;
				}
				// orderedSpecs 严格按 d=1 (进汽端首级) -> oppDist-1 (排汽端末级) 排序
				orderedSpecs[d - 1] = new ModularTurbineMath.SliceSpec(rCur, bladeR, sliceCounts);
			}
		}

		if(stages <= 0) {
			this.failKey = "mnga.mturbine.err.no_blades";
			return false;
		}
		if(!hasInletOnStatorEnd || inPorts.isEmpty()) {
			this.failKey = "mnga.mturbine.err.inlet_pos";
			return false;
		}
		if(!hasExhaustOnOppEnd || outPorts.isEmpty()) {
			this.failKey = "mnga.mturbine.err.exhaust_pos";
			return false;
		}
		if(!hasOppCenterPower || pwrPorts.isEmpty()) {
			this.failKey = "mnga.mturbine.err.power_pos";
			return false;
		}

		this.axisDirOrd = axis.ordinal();
		this.diameter = maxR * 2 + 1;
		this.length = totalLen;
		this.negLen = nLen;
		this.posLen = pLen;
		this.endOuterR0 = (byte) (dirSign < 0 ? oppR : r0);
		this.endOuterR1 = (byte) (dirSign > 0 ? oppR : r0);
		this.stageCount = stages;
		this.sliceMats = matsArr;
		this.sliceOuterR = outerRArr;
		this.sliceBladeR = bladeRArr;
		this.cachedSliceSpecs = orderedSpecs;
		byte domCas = 0;
		if(duraCount >= steelCount && duraCount >= zircCount && duraCount > 0) domCas = 1;
		else if(zircCount >= steelCount && zircCount > duraCount && zircCount > 0) domCas = 2;
		this.dominantCasingMeta = domCas;
		this.windowCoords = new byte[winList.size()];
		for(int i = 0; i < winList.size(); i++) this.windowCoords[i] = winList.get(i).byteValue();
		this.portCoords = new byte[portList.size()];
		for(int i = 0; i < portList.size(); i++) this.portCoords[i] = portList.get(i).byteValue();
		this.casingEffBonus = (casingCount > 0)
				? (0.03D * duraCount + 0.02D * zircCount) / (double) casingCount
				: 0.0D;
		this.minX = bMinX; this.minY = bMinY; this.minZ = bMinZ;
		this.maxX = bMaxX; this.maxY = bMaxY; this.maxZ = bMaxZ;
		System.arraycopy(counts, 0, this.bladeCounts, 0, counts.length);
		this.cachedInPorts.addAll(inPorts);
		this.cachedOutPorts.addAll(outPorts);
		this.cachedPowerPorts.addAll(pwrPorts);
		this.failKey = "";
		return true;
	}

	private static List<ForgeDirection> computeOutDirs(ForgeDirection axis, ForgeDirection perp,
			int s, int sMin, int sMax, int u, int v, int r) {
		List<ForgeDirection> dirs = new ArrayList<ForgeDirection>(3);
		if(s == sMin) dirs.add(axis.getOpposite());
		if(s == sMax) dirs.add(axis);
		if(u == -r) dirs.add(perp.getOpposite());
		if(u == r) dirs.add(perp);
		if(v == -r) dirs.add(ForgeDirection.DOWN);
		if(v == r) dirs.add(ForgeDirection.UP);
		return dirs;
	}

	private boolean isShellBlock(int x, int y, int z) {
		if(worldObj == null || !worldObj.blockExists(x, y, z)) return false;
		Block b = worldObj.getBlock(x, y, z);
		return b instanceof BlockTurbineCasing
				|| b instanceof BlockTurbinePort
				|| b instanceof BlockTurbineStator
				|| b instanceof BlockTurbineWindow;
	}

	private boolean isRingShell(int cx, int cy, int cz, ForgeDirection perp, int r) {
		for(int u = -r; u <= r; u++) {
			for(int v = -r; v <= r; v++) {
				if(Math.abs(u) != r && Math.abs(v) != r) continue;
				if(!isShellBlock(cx + perp.offsetX * u, cy + v, cz + perp.offsetZ * u)) return false;
			}
		}
		return true;
	}

	private boolean isFullShellWall(int cx, int cy, int cz, ForgeDirection perp, int r) {
		for(int u = -r; u <= r; u++) {
			for(int v = -r; v <= r; v++) {
				if(!isShellBlock(cx + perp.offsetX * u, cy + v, cz + perp.offsetZ * u)) return false;
			}
		}
		return true;
	}

	/** 供客户端 HUD 统一拼装（余热锅炉同款风格）。 */
	@SideOnly(Side.CLIENT)
	public List<String> buildHudLines() {
		List<String> text = new ArrayList<String>();
		if(!this.formed) {
			text.add(EnumChatFormatting.RED + I18nUtil.resolveKey("mnga.mturbine.hud.incomplete"));
			if(this.failKey != null && !this.failKey.isEmpty()) {
				text.add(EnumChatFormatting.YELLOW + I18nUtil.resolveKey(this.failKey));
			}
			return text;
		}

		String stateStr;
		EnumChatFormatting stateCol;
		if(this.status == STATUS_CAPPED) {
			stateStr = I18nUtil.resolveKey("mnga.mturbine.state.capped");
			stateCol = EnumChatFormatting.GOLD;
		} else if(this.status == STATUS_RUNNING) {
			stateStr = I18nUtil.resolveKey("mnga.mturbine.state.running");
			stateCol = EnumChatFormatting.GREEN;
		} else {
			stateStr = I18nUtil.resolveKey("mnga.mturbine.state.idle");
			stateCol = EnumChatFormatting.GRAY;
		}

		text.add(stateCol + I18nUtil.resolveKey("mnga.mturbine.hud.head",
				stateStr,
				Integer.valueOf(this.diameter),
				Integer.valueOf(this.diameter),
				Integer.valueOf(this.length),
				Integer.valueOf(this.stageCount)));

		text.add(EnumChatFormatting.GOLD + I18nUtil.resolveKey("mnga.mturbine.hud.perf",
				String.format(Locale.ROOT, "%.1f", this.spin * 100.0D),
				String.format(Locale.ROOT, "%.1f", this.efficiency * 100.0D)));
		text.add(EnumChatFormatting.YELLOW + I18nUtil.resolveKey("mnga.mturbine.hud.power",
				formatPower(this.lastOutputHe),
				formatPower(this.maxOutputCap)));
		String profKey = "mnga.mturbine.profile.uniform";
		if(this.profileType == ModularTurbineMath.PROFILE_DIVERGING) profKey = "mnga.mturbine.profile.diverging";
		else if(this.profileType == ModularTurbineMath.PROFILE_CONVERGING) profKey = "mnga.mturbine.profile.converging";
		else if(this.profileType == ModularTurbineMath.PROFILE_MIXED) profKey = "mnga.mturbine.profile.mixed";
		text.add(EnumChatFormatting.DARK_AQUA + I18nUtil.resolveKey("mnga.mturbine.hud.profile",
				I18nUtil.resolveKey(profKey),
				Integer.valueOf(this.inletD),
				Integer.valueOf(this.exitD),
				Integer.valueOf(this.cavityCount)));

		FluidTank in = this.tanks[0];
		FluidTank out = this.tanks[1];
		text.add(EnumChatFormatting.AQUA + "-> " + EnumChatFormatting.RESET + in.getTankType().getLocalizedName() + ": "
				+ formatFluid(in.getFill()) + "/" + formatFluid(in.getMaxFill()) + "mB"
				+ EnumChatFormatting.GRAY + " (-" + formatFluid(this.lastSteamUsed) + "mB/t)");
		text.add(EnumChatFormatting.BLUE + "<- " + EnumChatFormatting.RESET + out.getTankType().getLocalizedName() + ": "
				+ formatFluid(out.getFill()) + "/" + formatFluid(out.getMaxFill()) + "mB"
				+ EnumChatFormatting.GRAY + " (+" + formatFluid(this.lastExhaustOut) + "mB/t)");

		// 黄字工程警示（只降效不炸机）
		if((this.warningMask & ModularTurbineMath.WARN_MATERIAL_LOW) != 0) {
			text.add(EnumChatFormatting.YELLOW + I18nUtil.resolveKey("mnga.mturbine.warn.mat_low"));
		}
		if((this.warningMask & ModularTurbineMath.WARN_UNDER_STAGES) != 0) {
			text.add(EnumChatFormatting.YELLOW + I18nUtil.resolveKey("mnga.mturbine.warn.under_stages"));
		}
		if((this.warningMask & ModularTurbineMath.WARN_OVER_STAGES) != 0) {
			text.add(EnumChatFormatting.YELLOW + I18nUtil.resolveKey("mnga.mturbine.warn.over_stages"));
		}
		if((this.warningMask & ModularTurbineMath.WARN_DIAMETER_SMALL) != 0) {
			text.add(EnumChatFormatting.YELLOW + I18nUtil.resolveKey("mnga.mturbine.warn.diam_small"));
		}
		if((this.warningMask & ModularTurbineMath.WARN_DIAMETER_LARGE) != 0) {
			text.add(EnumChatFormatting.YELLOW + I18nUtil.resolveKey("mnga.mturbine.warn.diam_large"));
		}
		if((this.warningMask & ModularTurbineMath.WARN_CONVERGING) != 0) {
			text.add(EnumChatFormatting.YELLOW + I18nUtil.resolveKey("mnga.mturbine.warn.converging"));
		}
		if((this.warningMask & ModularTurbineMath.WARN_OVER_EXPAND) != 0) {
			text.add(EnumChatFormatting.YELLOW + I18nUtil.resolveKey("mnga.mturbine.warn.over_expand"));
		}
		if((this.warningMask & ModularTurbineMath.WARN_ABRUPT_STEP) != 0) {
			text.add(EnumChatFormatting.YELLOW + I18nUtil.resolveKey("mnga.mturbine.warn.abrupt_step"));
		}
		if((this.warningMask & ModularTurbineMath.WARN_TIP_LEAKAGE) != 0) {
			text.add(EnumChatFormatting.YELLOW + I18nUtil.resolveKey("mnga.mturbine.warn.tip_leak"));
		}
		if((this.warningMask & ModularTurbineMath.WARN_EXCESS_CAVITY) != 0) {
			text.add(EnumChatFormatting.YELLOW + I18nUtil.resolveKey("mnga.mturbine.warn.excess_cavity"));
		}
		return text;
	}

	private static String formatPower(long v) {
		long abs = Math.abs(v);
		if(abs >= 1_000_000_000_000L) return trimScaled(v / 1.0e12D) + "T";
		if(abs >= 1_000_000_000L) return trimScaled(v / 1.0e9D) + "G";
		if(abs >= 1_000_000L) return trimScaled(v / 1.0e6D) + "M";
		if(abs >= 1_000L) return trimScaled(v / 1.0e3D) + "k";
		return Long.toString(v);
	}

	private static String formatFluid(int v) {
		int abs = Math.abs(v);
		if(abs >= 1_000_000) return trimScaled(v / 1.0e6D) + "M";
		if(abs >= 10_000) return trimScaled(v / 1.0e3D) + "k";
		return String.format(Locale.US, "%,d", v);
	}

	private static String trimScaled(double val) {
		String s = String.format(Locale.ROOT, "%.2f", val);
		int dot = s.indexOf('.');
		if(dot >= 0) {
			int end = s.length();
			while(end > dot + 1 && s.charAt(end - 1) == '0') end--;
			if(end == dot + 1) end = dot;
			s = s.substring(0, end);
		}
		return s;
	}

	@SideOnly(Side.CLIENT)
	public static TileEntityModularTurbineCore findClientCoreContaining(World world, int x, int y, int z) {
		for(TileEntityModularTurbineCore core : CLIENT_CORES) {
			if(core != null && !core.isInvalid() && core.worldObj == world && core.containsBlock(x, y, z)) {
				return core;
			}
		}
		return null;
	}

	/** 兼容渲染阶段的 ChunkCache（1.7.10 中 ChunkCache 不是 World 实例）。 */
	@SideOnly(Side.CLIENT)
	public static TileEntityModularTurbineCore findClientCoreForRender(net.minecraft.world.IBlockAccess world, int x, int y, int z) {
		World realWorld = (world instanceof World) ? (World) world : net.minecraft.client.Minecraft.getMinecraft().theWorld;
		if(realWorld == null) return null;
		return findClientCoreContaining(realWorld, x, y, z);
	}

	@Override
	public void serialize(ByteBuf buf) {
		super.serialize(buf);
		this.tanks[0].serialize(buf);
		this.tanks[1].serialize(buf);
		buf.writeBoolean(this.formed);
		buf.writeByte(this.status);
		buf.writeByte(this.diameter);
		buf.writeByte(this.length);
		buf.writeByte(this.negLen);
		buf.writeByte(this.posLen);
		buf.writeByte(this.stageCount);
		buf.writeByte(this.axisDirOrd);
		buf.writeInt(this.minX); buf.writeInt(this.minY); buf.writeInt(this.minZ);
		buf.writeInt(this.maxX); buf.writeInt(this.maxY); buf.writeInt(this.maxZ);
		buf.writeInt(this.warningMask);
		buf.writeDouble(this.spin);
		buf.writeDouble(this.efficiency);
		buf.writeLong(this.lastOutputHe);
		buf.writeInt(this.lastSteamUsed);
		buf.writeInt(this.lastExhaustOut);
		buf.writeLong(this.maxOutputCap);
		buf.writeByte(this.sliceMats != null ? this.sliceMats.length : 0);
		if(this.sliceMats != null && this.sliceMats.length > 0) {
			buf.writeBytes(this.sliceMats);
		}
		buf.writeByte(this.sliceOuterR != null ? this.sliceOuterR.length : 0);
		if(this.sliceOuterR != null && this.sliceOuterR.length > 0) {
			buf.writeBytes(this.sliceOuterR);
		}
		buf.writeByte(this.sliceBladeR != null ? this.sliceBladeR.length : 0);
		if(this.sliceBladeR != null && this.sliceBladeR.length > 0) {
			buf.writeBytes(this.sliceBladeR);
		}
		buf.writeByte(this.endOuterR0);
		buf.writeByte(this.endOuterR1);
		buf.writeByte(this.profileType);
		buf.writeByte(this.inletD);
		buf.writeByte(this.exitD);
		buf.writeByte(this.cavityCount);
		buf.writeByte(this.dominantCasingMeta);
		int winLen = this.windowCoords != null ? Math.min(this.windowCoords.length, 768) : 0;
		buf.writeShort(winLen);
		if(winLen > 0) buf.writeBytes(this.windowCoords, 0, winLen);
		int portLen = this.portCoords != null ? Math.min(this.portCoords.length, 512) : 0;
		buf.writeShort(portLen);
		if(portLen > 0) buf.writeBytes(this.portCoords, 0, portLen);
		byte[] failBytes = (this.failKey != null ? this.failKey : "").getBytes(java.nio.charset.Charset.forName("UTF-8"));
		buf.writeShort(failBytes.length);
		buf.writeBytes(failBytes);
	}

	@Override
	public void deserialize(ByteBuf buf) {
		super.deserialize(buf);
		FluidType prevIn = this.tanks[0].getTankType();
		FluidType prevOut = this.tanks[1].getTankType();
		this.tanks[0].deserialize(buf);
		this.tanks[1].deserialize(buf);
		boolean prevFormed = this.formed;
		int pMinX = this.minX, pMinY = this.minY, pMinZ = this.minZ;
		int pMaxX = this.maxX, pMaxY = this.maxY, pMaxZ = this.maxZ;
		int pStage = this.stageCount;
		this.formed = buf.readBoolean();
		this.status = buf.readByte();
		this.diameter = buf.readByte();
		this.length = buf.readByte();
		this.negLen = buf.readByte();
		this.posLen = buf.readByte();
		this.stageCount = buf.readByte();
		this.axisDirOrd = buf.readByte();
		this.minX = buf.readInt(); this.minY = buf.readInt(); this.minZ = buf.readInt();
		this.maxX = buf.readInt(); this.maxY = buf.readInt(); this.maxZ = buf.readInt();
		this.warningMask = buf.readInt();
		this.spin = buf.readDouble();
		this.efficiency = buf.readDouble();
		this.lastOutputHe = buf.readLong();
		this.lastSteamUsed = buf.readInt();
		this.lastExhaustOut = buf.readInt();
		this.maxOutputCap = buf.readLong();
		int sliceCountLen = buf.readUnsignedByte();
		if(sliceCountLen > 0 && buf.readableBytes() >= sliceCountLen) {
			this.sliceMats = new byte[sliceCountLen];
			buf.readBytes(this.sliceMats);
		} else {
			this.sliceMats = new byte[0];
		}
		int prevOuterHash = java.util.Arrays.hashCode(this.sliceOuterR);
		int prevBladeRHash = java.util.Arrays.hashCode(this.sliceBladeR);
		int outerRLen = buf.readableBytes() >= 1 ? buf.readUnsignedByte() : 0;
		if(outerRLen > 0 && buf.readableBytes() >= outerRLen) {
			this.sliceOuterR = new byte[outerRLen];
			buf.readBytes(this.sliceOuterR);
		} else {
			this.sliceOuterR = new byte[0];
		}
		int bladeRLen = buf.readableBytes() >= 1 ? buf.readUnsignedByte() : 0;
		if(bladeRLen > 0 && buf.readableBytes() >= bladeRLen) {
			this.sliceBladeR = new byte[bladeRLen];
			buf.readBytes(this.sliceBladeR);
		} else {
			this.sliceBladeR = new byte[0];
		}
		this.endOuterR0 = buf.readableBytes() >= 1 ? buf.readByte() : 1;
		this.endOuterR1 = buf.readableBytes() >= 1 ? buf.readByte() : 1;
		this.profileType = buf.readableBytes() >= 1 ? buf.readByte() : 0;
		this.inletD = buf.readableBytes() >= 1 ? buf.readByte() : 3;
		this.exitD = buf.readableBytes() >= 1 ? buf.readByte() : 3;
		this.cavityCount = buf.readableBytes() >= 1 ? buf.readByte() : 0;
		byte prevCas = this.dominantCasingMeta;
		int prevWinHash = java.util.Arrays.hashCode(this.windowCoords);
		int prevPortHash = java.util.Arrays.hashCode(this.portCoords);
		this.dominantCasingMeta = buf.readableBytes() >= 1 ? buf.readByte() : 0;
		int winLen = buf.readableBytes() >= 2 ? buf.readUnsignedShort() : 0;
		if(winLen > 0 && buf.readableBytes() >= winLen) {
			this.windowCoords = new byte[winLen];
			buf.readBytes(this.windowCoords);
		} else {
			this.windowCoords = new byte[0];
		}
		int portLen = buf.readableBytes() >= 2 ? buf.readUnsignedShort() : 0;
		if(portLen > 0 && buf.readableBytes() >= portLen) {
			this.portCoords = new byte[portLen];
			buf.readBytes(this.portCoords);
		} else {
			this.portCoords = new byte[0];
		}
		if(worldObj != null && worldObj.isRemote && (prevFormed != this.formed || pStage != this.stageCount
				|| pMinX != this.minX || pMaxX != this.maxX || pMinZ != this.minZ || pMaxZ != this.maxZ
				|| prevIn != this.tanks[0].getTankType() || prevOut != this.tanks[1].getTankType()
				|| prevCas != this.dominantCasingMeta
				|| prevOuterHash != java.util.Arrays.hashCode(this.sliceOuterR)
				|| prevBladeRHash != java.util.Arrays.hashCode(this.sliceBladeR)
				|| prevWinHash != java.util.Arrays.hashCode(this.windowCoords)
				|| prevPortHash != java.util.Arrays.hashCode(this.portCoords))) {
			if(prevFormed) {
				worldObj.markBlockRangeForRenderUpdate(pMinX - 1, pMinY - 1, pMinZ - 1, pMaxX + 1, pMaxY + 1, pMaxZ + 1);
			}
			if(this.formed) {
				worldObj.markBlockRangeForRenderUpdate(this.minX - 1, this.minY - 1, this.minZ - 1, this.maxX + 1, this.maxY + 1, this.maxZ + 1);
			}
		}
		int len = buf.readShort();
		if(len > 0 && buf.readableBytes() >= len) {
			byte[] bytes = new byte[len];
			buf.readBytes(bytes);
			this.failKey = new String(bytes, java.nio.charset.Charset.forName("UTF-8"));
		} else {
			this.failKey = "";
		}
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		this.tanks[0].readFromNBT(nbt, "tankIn");
		this.tanks[1].readFromNBT(nbt, "tankOut");
		this.flywheelEnergy = nbt.getDouble("flywheel");
		this.scanCooldown = 0;
		this.needsPortRebuild = true;
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		this.tanks[0].writeToNBT(nbt, "tankIn");
		this.tanks[1].writeToNBT(nbt, "tankOut");
		nbt.setDouble("flywheel", this.flywheelEnergy);
	}

	@Override
	public boolean canConnect(ForgeDirection dir) {
		return false; // 电力严格由对面端墙正中心供电口导出
	}

	@Override
	public boolean canConnect(FluidType type, ForgeDirection dir) {
		return false; // 定子核心本体只走电力；流体通过进/排汽口连接
	}

	@Override public long getPower() { return this.powerBuffer; }
	@Override public void setPower(long power) { this.powerBuffer = power; }
	@Override public long getMaxPower() { return this.maxOutputCap; }

	@Override public FluidTank[] getAllTanks() { return this.tanks; }
	@Override public FluidTank[] getReceivingTanks() { return new FluidTank[] { this.tanks[0] }; }
	@Override public FluidTank[] getSendingTanks() { return new FluidTank[] { this.tanks[1] }; }

	@Override
	@SideOnly(Side.CLIENT)
	public net.minecraft.util.AxisAlignedBB getRenderBoundingBox() {
		if(this.formed) {
			return net.minecraft.util.AxisAlignedBB.getBoundingBox(
					this.minX, this.minY, this.minZ,
					this.maxX + 1.0D, this.maxY + 1.0D, this.maxZ + 1.0D);
		}
		return super.getRenderBoundingBox();
	}

	private byte lastComparator = -1;

	public byte getComparatorValue() {
		return com.makentmgreatagain.util.AddonRedstoneHelper.calcComparator(this.tanks[0].getFill(), this.tanks[0].getMaxFill());
	}

	@Override
	public String[] getFunctionInfo() {
		return new String[] {
				PREFIX_VALUE + "formed",
				PREFIX_VALUE + "rpm",
				PREFIX_VALUE + "efficiency",
				PREFIX_VALUE + "output",
				PREFIX_VALUE + "steam",
				PREFIX_VALUE + "exhaust",
				PREFIX_VALUE + "redstone"
		};
	}

	@Override
	public String provideRORValue(String name) {
		if((PREFIX_VALUE + "formed").equals(name))     return "" + (this.formed ? 1 : 0);
		if((PREFIX_VALUE + "rpm").equals(name))        return "" + Math.round(this.spin * 100.0D);
		if((PREFIX_VALUE + "efficiency").equals(name)) return "" + Math.round(this.efficiency * 100.0D);
		if((PREFIX_VALUE + "output").equals(name))     return "" + this.lastOutputHe;
		if((PREFIX_VALUE + "steam").equals(name))      return "" + this.tanks[0].getFill();
		if((PREFIX_VALUE + "exhaust").equals(name))    return "" + this.tanks[1].getFill();
		if((PREFIX_VALUE + "redstone").equals(name))   return "" + (com.makentmgreatagain.util.AddonRedstoneHelper.isPowered(worldObj, xCoord, yCoord, zCoord) ? 1 : 0);
		return null;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public double getMaxRenderDistanceSquared() {
		return 65536.0D;
	}
}
