package com.makentmgreatagain.europa;

import com.hbm.tileentity.TileEntityLoadedBase;
import com.hbm.tileentity.TilePort.PortDef;
import com.makentmgreatagain.init.ModBlocks;

import api.hbm.energymk2.IEnergyReceiverMK2;
import io.netty.buffer.ByteBuf;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 正压工业风幕发生器 TileEntity：
 * <ul>
 *   <li>通过 {@link TilePortShapes#around} 接入 UNINOS 电网，并排/堆叠相邻的风幕发生器自动共享同一电网，仅需一端接电即可整排运转；</li>
 *   <li>运行耗电 {@value #POWER_PER_TICK} HE/t，向出风方向最远投射 {@value #MAX_RANGE} 格无碰撞气密风幕（{@link BlockAirCurtainField}），遇实心方块或反向风幕自动停止；</li>
 *   <li>红石激活时立即停机并收回风幕、停止耗电；断电或拆毁时同样立即收回风幕。</li>
 * </ul>
 */
public class TileEntityAirCurtainEmitter extends TileEntityLoadedBase implements IEnergyReceiverMK2 {

	public static final long MAX_POWER = 10_000L;
	public static final long POWER_PER_TICK = 10L;
	public static final int MAX_RANGE = 12;

	public long power = 0L;
	public boolean isActive = false;
	public boolean redstoneDisabled = false;
	public int projectedLength = 0;

	private int syncTimer = 0;
	private boolean immediateSync = true;
	protected PortDef[] cachedPorts;

	/** 除出风口外其余 5 个面接入 UNINOS 电网：与方块 canConnect 视觉严格一致，并排堆叠自动导通供电。 */
	public PortDef[] getPorts() {
		if(cachedPorts == null) {
			int blowDir = (worldObj != null ? worldObj.getBlockMetadata(xCoord, yCoord, zCoord) : this.getBlockMetadata()) & 7;
			ForgeDirection[] dirs = new ForgeDirection[5];
			int idx = 0;
			for(int i = 0; i < 6; i++) {
				if(i == blowDir) continue;
				dirs[idx++] = ForgeDirection.getOrientation(i);
			}
			cachedPorts = new PortDef[] { PortDef.make(xCoord, yCoord, zCoord, dirs) };
		}
		return cachedPorts;
	}

	/** 螺丝刀切换出风方向后销毁旧电网节点并重建 5 面端口，确保新出风口立即断电、原出风口立即通电。 */
	public void rebuildPowerPorts() {
		this.destroyAllPorts();
		this.cachedPorts = null;
	}

	public void requestImmediateSync() {
		this.immediateSync = true;
	}

	@Override
	public boolean shouldRefresh(Block oldBlock, Block newBlock, int oldMeta, int newMeta, World world, int x, int y, int z) {
		// 仅切换通电指示位 (meta bit 3) 或螺丝刀转向时保留 TileEntity 与电网节点
		return oldBlock != newBlock;
	}

	@Override
	public void updateEntity() {
		if(worldObj == null || worldObj.isRemote) return;

		this.setupPowerPorts(getPorts());
		this.updateAllPorts();
		this.receivePower();

		int meta = worldObj.getBlockMetadata(xCoord, yCoord, zCoord);
		int blowDirOrd = meta & 7;
		boolean prevActive = this.isActive;
		boolean prevRedstone = this.redstoneDisabled;

		this.redstoneDisabled = worldObj.isBlockIndirectlyGettingPowered(xCoord, yCoord, zCoord);
		if(!this.redstoneDisabled && this.power >= POWER_PER_TICK) {
			this.power -= POWER_PER_TICK;
			this.isActive = true;
		} else {
			this.isActive = false;
		}

		boolean stateChanged = (this.isActive != prevActive) || (this.redstoneDisabled != prevRedstone);
		int targetMeta = blowDirOrd | (this.isActive ? 8 : 0);
		if(meta != targetMeta) {
			worldObj.setBlockMetadataWithNotify(xCoord, yCoord, zCoord, targetMeta, 3);
		}

		if(stateChanged || this.immediateSync || this.syncTimer <= 0) {
			this.immediateSync = false;
			this.syncTimer = 10;
			syncCurtainField(blowDirOrd, this.isActive);
		} else {
			this.syncTimer--;
		}

		if(stateChanged || (worldObj.getTotalWorldTime() % 10L) == 0L) {
			this.networkPackNT(64);
		}
	}

	private void syncCurtainField(int blowDirOrd, boolean active) {
		if(worldObj == null || ModBlocks.air_curtain_field == null) return;
		if(!active) {
			retractCurtain(blowDirOrd);
			this.projectedLength = 0;
			return;
		}

		ForgeDirection dir = ForgeDirection.getOrientation(blowDirOrd);
		int newLen = 0;
		for(int d = 1; d <= MAX_RANGE; d++) {
			int tx = xCoord + dir.offsetX * d;
			int ty = yCoord + dir.offsetY * d;
			int tz = zCoord + dir.offsetZ * d;
			if(ty < 1 || ty > 254 || !worldObj.blockExists(tx, ty, tz)) break;

			Block cur = worldObj.getBlock(tx, ty, tz);
			if(cur == Blocks.air || cur.isAir(worldObj, tx, ty, tz)) {
				worldObj.setBlock(tx, ty, tz, ModBlocks.air_curtain_field, blowDirOrd, 3);
				newLen = d;
			} else if(cur == ModBlocks.air_curtain_field) {
				int fMeta = worldObj.getBlockMetadata(tx, ty, tz) & 7;
				if(fMeta == blowDirOrd) {
					newLen = d;
				} else {
					// 遇到反向或正交风幕，无缝止步不覆盖对方元数据
					break;
				}
			} else {
				break;
			}
		}

		// 若原本更远的风幕被中途新放置的方块截断，清理其后方残留的同向孤立风幕
		if(newLen < this.projectedLength) {
			for(int d = newLen + 1; d <= this.projectedLength; d++) {
				int tx = xCoord + dir.offsetX * d;
				int ty = yCoord + dir.offsetY * d;
				int tz = zCoord + dir.offsetZ * d;
				if(ty < 1 || ty > 254 || !worldObj.blockExists(tx, ty, tz)) break;
				Block cur = worldObj.getBlock(tx, ty, tz);
				if(cur == ModBlocks.air_curtain_emitter) break;
				if(cur == ModBlocks.air_curtain_field && (worldObj.getBlockMetadata(tx, ty, tz) & 7) == blowDirOrd) {
					worldObj.setBlockToAir(tx, ty, tz);
				}
			}
		}
		this.projectedLength = newLen;
	}

	/** 沿指定出风方向收回本发生器投射出的全部同向风幕格。 */
	public void retractCurtain(int blowDirOrd) {
		if(worldObj == null || worldObj.isRemote || ModBlocks.air_curtain_field == null) return;
		ForgeDirection dir = ForgeDirection.getOrientation(blowDirOrd & 7);
		for(int d = 1; d <= MAX_RANGE; d++) {
			int tx = xCoord + dir.offsetX * d;
			int ty = yCoord + dir.offsetY * d;
			int tz = zCoord + dir.offsetZ * d;
			if(ty < 1 || ty > 254 || !worldObj.blockExists(tx, ty, tz)) break;
			Block cur = worldObj.getBlock(tx, ty, tz);
			if(cur == ModBlocks.air_curtain_emitter) break;
			if(cur == ModBlocks.air_curtain_field && (worldObj.getBlockMetadata(tx, ty, tz) & 7) == (blowDirOrd & 7)) {
				worldObj.setBlockToAir(tx, ty, tz);
			}
		}
		this.projectedLength = 0;
	}

	@Override
	public boolean canConnect(ForgeDirection dir) {
		if(dir == null || dir == ForgeDirection.UNKNOWN) return false;
		if(worldObj == null) return true;
		int blowDir = worldObj.getBlockMetadata(xCoord, yCoord, zCoord) & 7;
		return dir.ordinal() != blowDir;
	}

	@Override public long getPower() { return this.power; }
	@Override public void setPower(long i) { this.power = Math.max(0L, Math.min(MAX_POWER, i)); }
	@Override public long getMaxPower() { return MAX_POWER; }

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		this.power = Math.max(0L, Math.min(MAX_POWER, nbt.getLong("power")));
		this.isActive = nbt.getBoolean("active");
		this.redstoneDisabled = nbt.getBoolean("rsOff");
		this.projectedLength = Math.max(0, Math.min(MAX_RANGE, nbt.getInteger("projLen")));
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		nbt.setLong("power", this.power);
		nbt.setBoolean("active", this.isActive);
		nbt.setBoolean("rsOff", this.redstoneDisabled);
		nbt.setInteger("projLen", this.projectedLength);
	}

	@Override
	public void serialize(ByteBuf buf) {
		super.serialize(buf);
		buf.writeLong(this.power);
		buf.writeBoolean(this.isActive);
		buf.writeBoolean(this.redstoneDisabled);
		buf.writeByte(this.projectedLength);
	}

	@Override
	public void deserialize(ByteBuf buf) {
		super.deserialize(buf);
		this.power = buf.readLong();
		this.isActive = buf.readBoolean();
		this.redstoneDisabled = buf.readBoolean();
		this.projectedLength = buf.readByte() & 0xFF;
	}
}
