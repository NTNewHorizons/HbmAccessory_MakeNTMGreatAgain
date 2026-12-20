package com.makentmgreatagain.turbine;

import java.util.List;

import com.hbm.blocks.ITooltipProvider;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;

/**
 * 通用带 metadata 子名的模块化涡轮 ItemBlock（自动转发 {@link ITooltipProvider}）。
 */
public class ItemBlockTurbineMeta extends ItemBlock {

	private final String[] suffixes;

	public ItemBlockTurbineMeta(Block block, String[] suffixes) {
		super(block);
		this.suffixes = suffixes;
		this.setHasSubtypes(true);
		this.setMaxDamage(0);
	}

	@Override
	public int getMetadata(int meta) {
		return (meta >= 0 && meta < suffixes.length) ? meta : 0;
	}

	@Override
	public String getUnlocalizedName(ItemStack stack) {
		int m = getMetadata(stack.getItemDamage());
		return super.getUnlocalizedName() + "." + suffixes[m];
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings("rawtypes")
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		if(this.field_150939_a instanceof ITooltipProvider) {
			((ITooltipProvider) this.field_150939_a).addInformation(stack, player, list, ext);
		}
	}
}
