package com.makentmgreatagain.inventory;

import com.hbm.items.machine.IItemFluidIdentifier;
import com.makentmgreatagain.tileentity.TileEntityFluidProbe;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/**
 * 流体投送探头容器：
 * - Slot 0：流体识别码槽位（位于 9 格流体槽上方 (8, 36)，仅在「过滤」页非搜索态显示）
 * - Slot 1..36：玩家背包与快捷栏（在全窗搜索态下隐藏）
 */
public class ContainerFluidProbe extends Container {

	public static final int ID_SLOT_X = 8;
	public static final int ID_SLOT_Y = 36;

	private final TileEntityFluidProbe probe;
	private final Slot identifierSlot;
	private final int[] invOrigX = new int[36];
	private final int[] invOrigY = new int[36];
	private boolean inventoryVisible = true;
	private boolean identifierVisible = false;

	public ContainerFluidProbe(InventoryPlayer invPlayer, TileEntityFluidProbe probe) {
		this.probe = probe;

		// Slot 0: 流体识别码专用槽位
		this.identifierSlot = new Slot(probe, 0, -2000, -2000) {
			@Override
			public boolean isItemValid(ItemStack stack) {
				return stack != null && stack.getItem() instanceof IItemFluidIdentifier;
			}

			@Override
			public int getSlotStackLimit() {
				return 1;
			}
		};
		this.addSlotToContainer(this.identifierSlot);

		// Slot 1..27: 玩家主背包
		int idx = 0;
		for(int row = 0; row < 3; row++) {
			for(int col = 0; col < 9; col++) {
				int sx = 8 + col * 18;
				int sy = 113 + row * 18;
				invOrigX[idx] = sx;
				invOrigY[idx] = sy;
				idx++;
				this.addSlotToContainer(new Slot(invPlayer, col + row * 9 + 9, sx, sy));
			}
		}

		// Slot 28..36: 玩家快捷栏
		for(int col = 0; col < 9; col++) {
			int sx = 8 + col * 18;
			int sy = 171;
			invOrigX[idx] = sx;
			invOrigY[idx] = sy;
			idx++;
			this.addSlotToContainer(new Slot(invPlayer, col, sx, sy));
		}
	}

	public void setSlotVisibility(boolean showInventory, boolean showIdentifier) {
		if(this.inventoryVisible != showInventory) {
			this.inventoryVisible = showInventory;
			for(int i = 0; i < invOrigX.length && (i + 1) < this.inventorySlots.size(); i++) {
				Slot slot = (Slot) this.inventorySlots.get(i + 1);
				if(showInventory) {
					slot.xDisplayPosition = invOrigX[i];
					slot.yDisplayPosition = invOrigY[i];
				} else {
					slot.xDisplayPosition = -2000;
					slot.yDisplayPosition = -2000;
				}
			}
		}
		if(this.identifierVisible != showIdentifier) {
			this.identifierVisible = showIdentifier;
			if(showIdentifier) {
				identifierSlot.xDisplayPosition = ID_SLOT_X;
				identifierSlot.yDisplayPosition = ID_SLOT_Y;
			} else {
				identifierSlot.xDisplayPosition = -2000;
				identifierSlot.yDisplayPosition = -2000;
			}
		}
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
		Slot slot = (Slot) this.inventorySlots.get(index);
		if(slot == null || !slot.getHasStack()) return null;
		ItemStack stack = slot.getStack();
		ItemStack copy = stack.copy();

		if(index == 0) {
			if(!this.mergeItemStack(stack, 1, 37, true)) return null;
		} else {
			if(stack.getItem() instanceof IItemFluidIdentifier) {
				if(!this.mergeItemStack(stack, 0, 1, false)) return null;
			} else {
				return null;
			}
		}

		if(stack.stackSize == 0) slot.putStack(null);
		else slot.onSlotChanged();
		return copy;
	}
}
