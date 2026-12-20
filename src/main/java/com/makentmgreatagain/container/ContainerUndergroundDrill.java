package com.makentmgreatagain.container;

import com.hbm.inventory.SlotTakeOnly;
import com.hbm.items.machine.ItemMachineUpgrade;
import com.makentmgreatagain.tileentity.TileEntityUndergroundDrill;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/**
 * 地下开采钻容器（完整复刻 HBM 原版 ContainerMachineOilWell）。
 */
public class ContainerUndergroundDrill extends Container {

	private final TileEntityUndergroundDrill drill;

	public ContainerUndergroundDrill(InventoryPlayer invPlayer, TileEntityUndergroundDrill te) {
		this.drill = te;

		// 电池槽
		this.addSlotToContainer(new Slot(te, 0, 8, 58));
		// 主流体容器输入 / 输出
		this.addSlotToContainer(new Slot(te, 1, 94, 22));
		this.addSlotToContainer(new SlotTakeOnly(te, 2, 94, 58));
		// 气体容器输入 / 输出
		this.addSlotToContainer(new Slot(te, 3, 130, 22));
		this.addSlotToContainer(new SlotTakeOnly(te, 4, 130, 58));
		// 升级槽
		this.addSlotToContainer(new Slot(te, 5, 156, 36));
		this.addSlotToContainer(new Slot(te, 6, 156, 54));

		for(int i = 0; i < 3; i++) {
			for(int j = 0; j < 9; j++) {
				this.addSlotToContainer(new Slot(invPlayer, j + i * 9 + 9, 12 + j * 18, 108 + i * 18));
			}
		}

		for(int i = 0; i < 9; i++) {
			this.addSlotToContainer(new Slot(invPlayer, i, 12 + i * 18, 166));
		}
	}

	@Override
	public ItemStack transferStackInSlot(EntityPlayer player, int index) {
		ItemStack copy = null;
		Slot slot = (Slot) this.inventorySlots.get(index);

		if(slot != null && slot.getHasStack()) {
			ItemStack stack = slot.getStack();
			copy = stack.copy();

			if(index <= 6) {
				if(!this.mergeItemStack(stack, 7, this.inventorySlots.size(), true)) {
					return null;
				}
			} else {
				if(stack.getItem() instanceof ItemMachineUpgrade) {
					if(!this.mergeItemStack(stack, 5, 7, true)) {
						return null;
					}
				} else {
					if(!this.mergeItemStack(stack, 0, 2, false)) {
						if(!this.mergeItemStack(stack, 3, 4, false)) {
							return null;
						}
					}
				}
			}

			if(stack.stackSize == 0) {
				slot.putStack(null);
			} else {
				slot.onSlotChanged();
			}
		}

		return copy;
	}

	@Override
	public boolean canInteractWith(EntityPlayer player) {
		return drill.isUseableByPlayer(player);
	}
}
