package com.makentmgreatagain.forgesword;

import com.makentmgreatagain.ModCreativeTabs;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * 定制锻造专属铸造锤：用于在 {@link BlockForgeAnvil} 锻造砧上锤击加热后的定制剑胚，
 * 也可在工作台搭配 1~8 份 HBM 金属/晶体起出初始合金坯料（留在合成格内仅扣 1 点耐久）。
 */
public class ItemForgingHammer extends Item {

	public ItemForgingHammer() {
		this.setUnlocalizedName("forging_hammer");
		this.setTextureName("makentmgreatagain:sword/forging_hammer");
		this.setMaxStackSize(1);
		this.setMaxDamage(512);
		this.setNoRepair();
		this.setFull3D();
		this.setCreativeTab(ModCreativeTabs.TAB_GEAR);
	}

	@Override
	public boolean hasContainerItem(ItemStack stack) {
		return true;
	}

	@Override
	public boolean doesContainerItemLeaveCraftingGrid(ItemStack stack) {
		return false;
	}

	@Override
	public ItemStack getContainerItem(ItemStack stack) {
		if(stack == null) return null;
		ItemStack copy = stack.copy();
		copy.stackSize = 1;
		copy.setItemDamage(copy.getItemDamage() + 1);
		return copy;
	}
}
