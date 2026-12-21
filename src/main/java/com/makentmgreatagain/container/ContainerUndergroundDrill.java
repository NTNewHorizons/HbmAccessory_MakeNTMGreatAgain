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
 * 地下开采钻容器（对齐 202×189 新版 GUI 贴图：左电槽 + 左蒸汽槽 + 右可燃冰混合物输出槽（左列）+ 右水输出槽（右列）+ 双升级槽）。
 */
public class ContainerUndergroundDrill extends Container {

	private final TileEntityUndergroundDrill drill;

	public ContainerUndergroundDrill(InventoryPlayer invPlayer, TileEntityUndergroundDrill te) {
		this.drill = te;

		// 0: 电池槽
		this.addSlotToContainer(new Slot(te, 0, 8, 54));
		// 1~2: 水储罐导出容器输入 / 输出（显示在右列，槽位号保持不变以兼容旧存档）
		this.addSlotToContainer(new Slot(te, 1, 148, 18));
		this.addSlotToContainer(new SlotTakeOnly(te, 2, 148, 54));
		// 3~4: 可燃冰混合物储罐导出容器输入 / 输出（显示在左列，主产物放左边）
		this.addSlotToContainer(new Slot(te, 3, 112, 18));
		this.addSlotToContainer(new SlotTakeOnly(te, 4, 112, 54));
		// 5~6: 升级槽
		this.addSlotToContainer(new Slot(te, 5, 174, 32));
		this.addSlotToContainer(new Slot(te, 6, 174, 50));

		// 玩家背包（3×9）
		for(int i = 0; i < 3; i++) {
			for(int j = 0; j < 9; j++) {
				this.addSlotToContainer(new Slot(invPlayer, j + i * 9 + 9, 21 + j * 18, 107 + i * 18));
			}
		}

		// 玩家快捷栏（1×9）
		for(int i = 0; i < 9; i++) {
			this.addSlotToContainer(new Slot(invPlayer, i, 21 + i * 18, 165));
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
					if(!this.mergeItemStack(stack, 0, 1, false)) {
						if(!this.mergeItemStack(stack, 3, 4, false)) {
							if(!this.mergeItemStack(stack, 1, 2, false)) {
								return null;
							}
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
