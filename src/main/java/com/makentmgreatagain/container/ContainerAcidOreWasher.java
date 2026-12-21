package com.makentmgreatagain.container;

import com.hbm.inventory.SlotCraftingOutput;
import com.hbm.items.ModItems;
import com.hbm.items.machine.IItemFluidIdentifier;
import com.hbm.items.machine.ItemMachineUpgrade;
import com.makentmgreatagain.recipes.AcidOreWasherRecipes;
import com.makentmgreatagain.tileentity.TileEntityAcidOreWasher;

import api.hbm.energymk2.IBatteryItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/**
 * 工业酸洗洗矿机容器（槽位布局 100% 对齐 HBM 原版 {@code ContainerOreSlopper}）。
 */
public class ContainerAcidOreWasher extends Container {

	public final TileEntityAcidOreWasher washer;

	public ContainerAcidOreWasher(InventoryPlayer player, TileEntityAcidOreWasher washer) {
		this.washer = washer;

		// 0: 电池槽
		this.addSlotToContainer(new Slot(washer, 0, 8, 72));
		// 1: 流体识别码（可自由切换任意已注册酸洗流体）
		this.addSlotToContainer(new Slot(washer, 1, 26, 72));
		// 2: 矿岩输入槽
		this.addSlotToContainer(new Slot(washer, 2, 71, 27));
		// 3..8: 6 个独立输出槽
		this.addSlotToContainer(new SlotCraftingOutput(player.player, washer, 3, 134, 18));
		this.addSlotToContainer(new SlotCraftingOutput(player.player, washer, 4, 152, 18));
		this.addSlotToContainer(new SlotCraftingOutput(player.player, washer, 5, 134, 36));
		this.addSlotToContainer(new SlotCraftingOutput(player.player, washer, 6, 152, 36));
		this.addSlotToContainer(new SlotCraftingOutput(player.player, washer, 7, 134, 54));
		this.addSlotToContainer(new SlotCraftingOutput(player.player, washer, 8, 152, 54));
		// 9..10: 升级槽（速度 / 效能）
		this.addSlotToContainer(new Slot(washer, 9, 62, 72));
		this.addSlotToContainer(new Slot(washer, 10, 80, 72));

		for(int i = 0; i < 3; i++) {
			for(int j = 0; j < 9; j++) {
				this.addSlotToContainer(new Slot(player, j + i * 9 + 9, 8 + j * 18, 122 + i * 18));
			}
		}

		for(int i = 0; i < 9; i++) {
			this.addSlotToContainer(new Slot(player, i, 8 + i * 18, 180));
		}
	}

	@Override
	public ItemStack transferStackInSlot(EntityPlayer player, int index) {
		ItemStack ret = null;
		Slot slot = (Slot) this.inventorySlots.get(index);

		if(slot != null && slot.getHasStack()) {
			ItemStack stack = slot.getStack();
			ret = stack.copy();

			if(index <= 10) {
				if(!this.mergeItemStack(stack, 11, this.inventorySlots.size(), true)) {
					return null;
				}
			} else {
				if(AcidOreWasherRecipes.isValidSolidInput(ret)) {
					if(!this.mergeItemStack(stack, 2, 3, false)) {
						return null;
					}
				} else if(ret.getItem() instanceof ItemMachineUpgrade) {
					if(!this.mergeItemStack(stack, 9, 11, false)) {
						return null;
					}
				} else if(ret.getItem() instanceof IItemFluidIdentifier) {
					if(!this.mergeItemStack(stack, 1, 2, false)) {
						return null;
					}
				} else if(ret.getItem() instanceof IBatteryItem || ret.getItem() == ModItems.battery_creative) {
					if(!this.mergeItemStack(stack, 0, 1, false)) {
						return null;
					}
				} else {
					return null;
				}
			}

			if(stack.stackSize == 0) {
				slot.putStack((ItemStack) null);
			} else {
				slot.onSlotChanged();
			}
		}

		return ret;
	}

	@Override
	public boolean canInteractWith(EntityPlayer player) {
		return washer.isUseableByPlayer(player);
	}
}
