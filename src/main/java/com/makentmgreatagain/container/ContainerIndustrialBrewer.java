package com.makentmgreatagain.container;

import com.makentmgreatagain.alchemy_sword.ItemAlchemySword;
import com.makentmgreatagain.brew.BrewRegistry;
import com.makentmgreatagain.items.ItemIndustrialBottle;
import com.makentmgreatagain.tileentity.TileEntityIndustrialBrewer;

import api.hbm.energymk2.IBatteryItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/**
 * 工业酿造机容器（1:1 像素对齐用户重绘的 gui_industrial_brewer.png 176×197 布局）：
 * <ul>
 *   <li>0: 电池槽 (8, 70)；1: 流体识别码槽 (41, 71)；</li>
 *   <li>2..4: 3 个自由配料槽 (63, 19) / (81, 19) / (99, 19)；</li>
 *   <li>5: 陈酿器皿 / 催陈工艺槽 (81, 71)；</li>
 *   <li>6: 空酒瓶输入槽 (63, 53)；7: 成品酒瓶输出槽 (99, 71)；8: 固体副产物输出槽 (134, 53)；</li>
 *   <li>玩家背包 (8, 115) + 快捷栏 (8, 173)。</li>
 * </ul>
 */
public class ContainerIndustrialBrewer extends Container {

	public static final int MACHINE_SLOT_COUNT = TileEntityIndustrialBrewer.TOTAL_SLOTS;

	private final TileEntityIndustrialBrewer te;

	public ContainerIndustrialBrewer(InventoryPlayer invPlayer, TileEntityIndustrialBrewer te) {
		this.te = te;

		// 0: 电池槽 (8, 71)
		this.addSlotToContainer(new Slot(te, TileEntityIndustrialBrewer.SLOT_BATTERY, 8, 71) {
			@Override
			public boolean isItemValid(ItemStack stack) {
				return stack != null && stack.getItem() instanceof IBatteryItem;
			}
		});

		// 1: 流体识别码槽 (41, 71)
		this.addSlotToContainer(new Slot(te, TileEntityIndustrialBrewer.SLOT_FLUID_ID, 41, 71) {
			@Override
			public boolean isItemValid(ItemStack stack) {
				return stack != null && stack.getItem() instanceof com.hbm.items.machine.IItemFluidIdentifier;
			}
		});

		// 2..4: 3 个自由配料槽 (63/81/99, 19)——仅允许物品与植物/真菌，禁止方块与机器
		for(int i = 0; i < 3; i++) {
			this.addSlotToContainer(new Slot(te, TileEntityIndustrialBrewer.SLOT_ING_1 + i, 63 + i * 18, 19) {
				@Override
				public boolean isItemValid(ItemStack stack) {
					if(stack == null || stack.getItem() instanceof ItemAlchemySword) return false;
					return BrewRegistry.isAllowedIngredient(stack);
				}
			});
		}

		// 5: 陈酿器皿 / 催陈工艺槽 (81, 71)——禁止放入无标酒瓶与淬炼魔剑
		this.addSlotToContainer(new Slot(te, TileEntityIndustrialBrewer.SLOT_CATALYST, 81, 71) {
			@Override
			public boolean isItemValid(ItemStack stack) {
				return stack != null && !ItemIndustrialBottle.isBlind(stack)
						&& !(stack.getItem() instanceof ItemAlchemySword);
			}
		});

		// 6: 空酒瓶 / 淬炼魔剑输入槽 (63, 53)
		this.addSlotToContainer(new Slot(te, TileEntityIndustrialBrewer.SLOT_BOTTLE_IN, 63, 53) {
			@Override
			public boolean isItemValid(ItemStack stack) {
				if(stack == null) return false;
				if(stack.getItem() instanceof ItemAlchemySword) return true;
				return stack.getItem() instanceof ItemIndustrialBottle
						&& stack.getItemDamage() == ItemIndustrialBottle.META_EMPTY;
			}
		});

		// 7: 成品酒瓶输出槽 (99, 71，只取不放)
		this.addSlotToContainer(new Slot(te, TileEntityIndustrialBrewer.SLOT_BOTTLE_OUT, 99, 71) {
			@Override public boolean isItemValid(ItemStack stack) { return false; }
		});

		// 8: 右侧固体副产物输出槽 (134, 53，只取不放)
		this.addSlotToContainer(new Slot(te, TileEntityIndustrialBrewer.SLOT_BYPRODUCT, 134, 53) {
			@Override public boolean isItemValid(ItemStack stack) { return false; }
		});

		// 玩家背包 (9×3: x=8, y=115)
		for(int row = 0; row < 3; row++) {
			for(int col = 0; col < 9; col++) {
				this.addSlotToContainer(new Slot(invPlayer, col + row * 9 + 9, 8 + col * 18, 115 + row * 18));
			}
		}

		// 玩家快捷栏 (9: x=8, y=173)
		for(int col = 0; col < 9; col++) {
			this.addSlotToContainer(new Slot(invPlayer, col, 8 + col * 18, 173));
		}
	}

	@Override
	public boolean canInteractWith(EntityPlayer player) {
		return te.isUseableByPlayer(player);
	}

	@Override
	public ItemStack transferStackInSlot(EntityPlayer player, int index) {
		ItemStack copy = null;
		Slot slot = (Slot) this.inventorySlots.get(index);
		if(slot != null && slot.getHasStack()) {
			ItemStack stack = slot.getStack();
			copy = stack.copy();

			if(index < MACHINE_SLOT_COUNT) {
				if(!this.mergeItemStack(stack, MACHINE_SLOT_COUNT, this.inventorySlots.size(), true)) {
					return null;
				}
			} else {
				// 无标酒瓶禁止通过 Shift+点击放入酿造机任何槽位
				if(ItemIndustrialBottle.isBlind(stack)) {
					return null;
				}
				if(stack.getItem() instanceof IBatteryItem) {
					if(!this.mergeItemStack(stack, TileEntityIndustrialBrewer.SLOT_BATTERY, TileEntityIndustrialBrewer.SLOT_BATTERY + 1, false)) {
						return null;
					}
				} else if(stack.getItem() instanceof com.hbm.items.machine.IItemFluidIdentifier) {
					if(!this.mergeItemStack(stack, TileEntityIndustrialBrewer.SLOT_FLUID_ID, TileEntityIndustrialBrewer.SLOT_FLUID_ID + 1, false)) {
						return null;
					}
				} else if((stack.getItem() instanceof ItemIndustrialBottle
						&& stack.getItemDamage() == ItemIndustrialBottle.META_EMPTY)
						|| stack.getItem() instanceof ItemAlchemySword) {
					if(!this.mergeItemStack(stack, TileEntityIndustrialBrewer.SLOT_BOTTLE_IN, TileEntityIndustrialBrewer.SLOT_BOTTLE_IN + 1, false)) {
						return null;
					}
				} else if(BrewRegistry.getVesselType(stack) != BrewRegistry.VESSEL_NONE) {
					// 陈酿器皿/放射源优先进入陈酿槽 (81,71)；若是合法原料物品，满后再进配料槽
					if(!this.mergeItemStack(stack, TileEntityIndustrialBrewer.SLOT_CATALYST, TileEntityIndustrialBrewer.SLOT_CATALYST + 1, false)) {
						if(!BrewRegistry.isAllowedIngredient(stack)
								|| !this.mergeItemStack(stack, TileEntityIndustrialBrewer.SLOT_ING_1, TileEntityIndustrialBrewer.SLOT_ING_3 + 1, false)) {
							return null;
						}
					}
				} else if(!BrewRegistry.isAllowedIngredient(stack)
						|| !this.mergeItemStack(stack, TileEntityIndustrialBrewer.SLOT_ING_1, TileEntityIndustrialBrewer.SLOT_ING_3 + 1, false)) {
					return null;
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
}
