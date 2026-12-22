package com.makentmgreatagain.inventory;

import com.makentmgreatagain.tileentity.TileEntityAtomicProbe;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/**
 * 投送探头容器（严格对齐 176×196 gui_atomic_probe.png）。
 * 支持在客户端进入「搜索添加」全窗子视图时临时隐藏玩家背包槽位，返回时立即还原。
 */
public class ContainerAtomicProbe extends Container {

	private final TileEntityAtomicProbe probe;
	private final int[] origX = new int[36];
	private final int[] origY = new int[36];
	private boolean inventoryVisible = true;

	public ContainerAtomicProbe(InventoryPlayer invPlayer, TileEntityAtomicProbe probe) {
		this.probe = probe;

		// 0..26: 玩家主背包
		int idx = 0;
		for(int row = 0; row < 3; row++) {
			for(int col = 0; col < 9; col++) {
				int sx = 8 + col * 18;
				int sy = 113 + row * 18;
				origX[idx] = sx;
				origY[idx] = sy;
				idx++;
				this.addSlotToContainer(new Slot(invPlayer, col + row * 9 + 9, sx, sy));
			}
		}

		// 27..35: 玩家快捷栏
		for(int col = 0; col < 9; col++) {
			int sx = 8 + col * 18;
			int sy = 171;
			origX[idx] = sx;
			origY[idx] = sy;
			idx++;
			this.addSlotToContainer(new Slot(invPlayer, col, sx, sy));
		}
	}

	/** 客户端切换搜索全窗视图时隐藏/恢复玩家背包槽位，防止点击搜索网格误触背包。 */
	public void setInventoryVisible(boolean visible) {
		if(this.inventoryVisible == visible) return;
		this.inventoryVisible = visible;
		for(int i = 0; i < this.inventorySlots.size() && i < origX.length; i++) {
			Slot slot = (Slot) this.inventorySlots.get(i);
			if(visible) {
				slot.xDisplayPosition = origX[i];
				slot.yDisplayPosition = origY[i];
			} else {
				slot.xDisplayPosition = -2000;
				slot.yDisplayPosition = -2000;
			}
		}
	}

	public boolean isInventoryVisible() {
		return inventoryVisible;
	}

	@Override
	public boolean canInteractWith(EntityPlayer player) {
		return player != null
				&& probe != null
				&& !probe.isInvalid()
				&& probe.getWorldObj() != null
				&& player.worldObj == probe.getWorldObj()
				&& probe.getWorldObj().blockExists(probe.xCoord, probe.yCoord, probe.zCoord)
				&& probe.getWorldObj().getTileEntity(probe.xCoord, probe.yCoord, probe.zCoord) == probe
				&& player.getDistanceSq(probe.xCoord + 0.5D, probe.yCoord + 0.5D, probe.zCoord + 0.5D) <= 64.0D;
	}

	@Override
	public ItemStack transferStackInSlot(EntityPlayer player, int index) {
		return null;
	}
}
