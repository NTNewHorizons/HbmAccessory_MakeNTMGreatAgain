package com.makentmgreatagain.forgesword;

import java.util.List;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

/**
 * 1~6 阶独立锻造砧方块的 ItemBlock：展示当前阶数、材质与升级方式（16× 下一阶材料锭 + 上一级砧）。
 */
public class ItemBlockForgeAnvil extends ItemBlock {

	public ItemBlockForgeAnvil(Block block) {
		super(block);
		this.setMaxStackSize(16);
	}

	public static int getTier(ItemStack stack) {
		if(stack != null && stack.getItem() != null) {
			Block b = Block.getBlockFromItem(stack.getItem());
			if(b instanceof BlockForgeAnvil) {
				return ((BlockForgeAnvil) b).anvilTier;
			}
		}
		return 1;
	}

	public static ItemStack createForTier(int tier) {
		BlockForgeAnvil block = ForgeSwordItems.getAnvilForTier(tier);
		return block != null ? new ItemStack(block, 1) : null;
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean adv) {
		int tier = getTier(stack);
		String tierName = StatCollector.translateToLocal("mnga.forgesword.anvil.tier_" + tier);
		list.add(EnumChatFormatting.GOLD + StatCollector.translateToLocalFormatted(
				"mnga.forgesword.anvil.tooltip_tier", Integer.valueOf(tier), tierName));
	}
}
