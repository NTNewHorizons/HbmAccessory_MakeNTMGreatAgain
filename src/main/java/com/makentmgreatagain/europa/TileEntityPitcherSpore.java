package com.makentmgreatagain.europa;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

/**
 * 仅记录捕酸孢芽种植者名称的零更新开销 TileEntity（{@code canUpdate() == false}，不占任何 TPS）。
 */
public class TileEntityPitcherSpore extends TileEntity {

	private String ownerName = "";

	@Override
	public boolean canUpdate() {
		return false;
	}

	public String getOwnerName() {
		return this.ownerName;
	}

	public void setOwnerName(String name) {
		this.ownerName = name != null ? name : "";
		this.markDirty();
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		if(this.ownerName != null && !this.ownerName.isEmpty()) {
			nbt.setString("OwnerName", this.ownerName);
		}
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		this.ownerName = nbt.getString("OwnerName");
	}
}
