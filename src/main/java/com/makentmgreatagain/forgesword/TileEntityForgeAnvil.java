package com.makentmgreatagain.forgesword;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;

/**
 * 6 阶可升级专属锻造砧 TileEntity：持久化阶数（1..6）、朝向与砧面平放的剑胚，并每 20 tick 刷新冷却温度。
 */
public class TileEntityForgeAnvil extends TileEntity {

	public int anvilTier = 1;
	public int facing = 2;
	public ItemStack mountedSword = null;

	@Override
	public void updateEntity() {
		if(this.worldObj == null || this.worldObj.isRemote) return;
		if(this.mountedSword != null && (this.worldObj.getTotalWorldTime() % 20L) == 0L) {
			NBTTagCompound data = ItemCustomForgeSword.getData(this.mountedSword);
			if(data != null && data.getFloat("TempC") > ItemCustomForgeSword.AMBIENT_TEMP_C + 0.5F) {
				float now = ItemCustomForgeSword.getCurrentTempC(this.mountedSword, this.worldObj);
				ItemCustomForgeSword.setCurrentTempC(this.mountedSword, now, this.worldObj);
				syncToClient();
			}
		}
	}

	public void syncToClient() {
		this.markDirty();
		if(this.worldObj != null) {
			this.worldObj.markBlockForUpdate(this.xCoord, this.yCoord, this.zCoord);
		}
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		nbt.setInteger("AnvilTier", Math.max(1, Math.min(6, this.anvilTier)));
		nbt.setInteger("Facing", this.facing);
		if(this.mountedSword != null) {
			NBTTagCompound sw = new NBTTagCompound();
			this.mountedSword.writeToNBT(sw);
			nbt.setTag("MountedSword", sw);
		}
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		this.anvilTier = nbt.hasKey("AnvilTier") ? Math.max(1, Math.min(6, nbt.getInteger("AnvilTier"))) : 1;
		this.facing = nbt.hasKey("Facing") ? nbt.getInteger("Facing") : 2;
		if(nbt.hasKey("MountedSword")) {
			this.mountedSword = ItemStack.loadItemStackFromNBT(nbt.getCompoundTag("MountedSword"));
		} else {
			this.mountedSword = null;
		}
	}

	@Override
	public Packet getDescriptionPacket() {
		NBTTagCompound tag = new NBTTagCompound();
		this.writeToNBT(tag);
		return new S35PacketUpdateTileEntity(this.xCoord, this.yCoord, this.zCoord, 1, tag);
	}

	@Override
	public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity pkt) {
		if(pkt != null && pkt.func_148857_g() != null) {
			this.readFromNBT(pkt.func_148857_g());
			if(this.worldObj != null) {
				this.worldObj.markBlockRangeForRenderUpdate(
						this.xCoord, this.yCoord, this.zCoord,
						this.xCoord, this.yCoord, this.zCoord);
			}
		}
	}
}
