package com.makentmgreatagain.forgesword;

import java.util.List;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

/**
 * 6 阶锻造砧物品形态：在物品栏、创造栏与 Tooltip 中展示阶数与材质名称。
 */
public class ItemBlockForgeAnvil extends ItemBlock {

	public ItemBlockForgeAnvil(Block block) {
		super(block);
		this.setMaxStackSize(16);
	}

	public static int getTier(ItemStack stack) {
		if(stack == null || !stack.hasTagCompound() || !stack.getTagCompound().hasKey("AnvilTier")) {
			return 1;
		}
		return Math.max(1, Math.min(6, stack.getTagCompound().getInteger("AnvilTier")));
	}

	public static ItemStack createForTier(int tier) {
		ItemStack st = new ItemStack(ForgeSwordItems.forge_anvil, 1);
		NBTTagCompound tag = new NBTTagCompound();
		tag.setInteger("AnvilTier", Math.max(1, Math.min(6, tier)));
		st.setTagCompound(tag);
		return st;
	}

	@Override
	public String getItemStackDisplayName(ItemStack stack) {
		int tier = getTier(stack);
		String tierName = StatCollector.translateToLocal("mnga.forgesword.anvil.tier_" + tier);
		return StatCollector.translateToLocalFormatted("tile.forge_anvil.tiered_name",
				Integer.valueOf(tier), tierName);
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void getSubItems(Item item, CreativeTabs tab, List list) {
		for(int t = 1; t <= 6; t++) {
			list.add(createForTier(t));
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean adv) {
		int tier = getTier(stack);
		String tierName = StatCollector.translateToLocal("mnga.forgesword.anvil.tier_" + tier);
		list.add(EnumChatFormatting.GOLD + StatCollector.translateToLocalFormatted(
				"mnga.forgesword.anvil.tooltip_tier", Integer.valueOf(tier), tierName));
		if(tier < 6) {
			String matName = StatCollector.translateToLocal("mnga.forgesword.anvil.upgrade_mat_" + (tier + 1));
			list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocalFormatted(
					"mnga.forgesword.anvil.tooltip_upgrade", Integer.valueOf(tier + 1), matName));
		} else {
			list.add(EnumChatFormatting.AQUA + StatCollector.translateToLocal("mnga.forgesword.anvil.tooltip_max"));
		}
	}
}
