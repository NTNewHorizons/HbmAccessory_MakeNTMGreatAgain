package com.makentmgreatagain.forgesword;

import com.makentmgreatagain.ModCreativeTabs;

import net.minecraft.item.Item;

/**
 * 定制锻造专属铸造锤：用于在 {@link BlockForgeAnvil} 锻造砧上锤击加热后的定制剑胚。
 */
public class ItemForgingHammer extends Item {

	public ItemForgingHammer() {
		this.setUnlocalizedName("forging_hammer");
		this.setTextureName("makentmgreatagain:sword/forging_hammer");
		this.setMaxStackSize(1);
		this.setMaxDamage(512);
		this.setFull3D();
		this.setCreativeTab(ModCreativeTabs.TAB_GEAR);
	}
}
