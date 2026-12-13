package com.makentmgreatagain.europa;

import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.init.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/**
 * 「捕酸孢芽」物品：右键实心岩面种下，成熟后长成家养认主态蚀雾捕酸笼（不实现 {@code IPlantable}，禁入工业种植站）。
 */
public class ItemPitcherSpore extends Item {

	public ItemPitcherSpore() {
		this.setUnlocalizedName("pitcher_spore");
		this.setTextureName("makentmgreatagain:pitcher_spore");
		this.setCreativeTab(ModCreativeTabs.TAB_RESOURCES);
		this.setMaxStackSize(16);
	}

	@Override
	public boolean onItemUse(ItemStack stack, EntityPlayer player, World world,
			int x, int y, int z, int side, float hitX, float hitY, float hitZ) {
		Block sporeBlock = ModBlocks.pitcher_spore_block;
		if(sporeBlock == null || side != 1) return false;

		int tx = x;
		int ty = y + 1;
		int tz = z;
		if(stack.stackSize <= 0 || ty >= 254) return false;
		if(!player.canPlayerEdit(tx, ty, tz, side, stack)) return false;
		if(!world.isAirBlock(tx, ty, tz)) return false;
		if(!sporeBlock.canPlaceBlockAt(world, tx, ty, tz)) return false;

		if(!world.isRemote) {
			if(world.setBlock(tx, ty, tz, sporeBlock, 0, 3)) {
				net.minecraft.tileentity.TileEntity te = world.getTileEntity(tx, ty, tz);
				if(te instanceof TileEntityPitcherSpore) {
					((TileEntityPitcherSpore) te).setOwnerName(player.getCommandSenderName());
				}
				world.playSoundEffect(tx + 0.5D, ty + 0.5D, tz + 0.5D, "mob.slime.small", 0.65F, 1.25F);
				if(!player.capabilities.isCreativeMode) {
					stack.stackSize--;
					if(stack.stackSize <= 0) {
						player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
					}
					player.inventoryContainer.detectAndSendChanges();
				}
				return true;
			}
		}
		return true;
	}
}
