package com.makentmgreatagain.forgesword;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;

/**
 * 1~6 阶独立锻造砧共用 TileEntity：持久化砧面平放的剑胚，并每 20 tick 刷新冷却温度。
 */
public class TileEntityForgeAnvil extends TileEntity {

	public ItemStack mountedSword = null;

	public int getAnvilTier() {
		Block b = this.getBlockType();
		return (b instanceof BlockForgeAnvil) ? ((BlockForgeAnvil) b).anvilTier : 1;
	}

	@Override
	public void updateEntity() {
		if(this.worldObj == null || this.worldObj.isRemote) return;
		// 冷却曲线已按 LastTempTick 实时推算，仅在彻底冷却回常温时落盘同步一次，避免每 20 tick 向全服广播 S35 包
		if(this.mountedSword != null && (this.worldObj.getTotalWorldTime() % 40L) == 0L) {
			NBTTagCompound data = ItemCustomForgeSword.getData(this.mountedSword);
			if(data != null && data.getFloat("TempC") > ItemCustomForgeSword.AMBIENT_TEMP_C + 0.5F) {
				float now = ItemCustomForgeSword.getCurrentTempC(this.mountedSword, this.worldObj);
				if(now <= ItemCustomForgeSword.AMBIENT_TEMP_C + 0.5F) {
					ItemCustomForgeSword.setCurrentTempC(this.mountedSword, ItemCustomForgeSword.AMBIENT_TEMP_C, this.worldObj);
					syncToClient();
				}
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
		if(this.mountedSword != null) {
			NBTTagCompound sw = new NBTTagCompound();
			this.mountedSword.writeToNBT(sw);
			nbt.setTag("MountedSword", sw);
		}
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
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
