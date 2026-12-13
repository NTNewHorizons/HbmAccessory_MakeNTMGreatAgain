package com.makentmgreatagain.europa;

import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.init.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/**
 * 「钙化骨苇」杆件物品：
 * <ul>
 *   <li>右键地面/同种骨苇可种植（不实现 {@code IPlantable}，防止误入工业种植站）；</li>
 *   <li>化工产线中用于蒸煮木质浆料（{@code WOOD_MASH}）与组装木框架（{@code wood_frame}）。</li>
 * </ul>
 */
public class ItemCalcifiedBoneReed extends Item {

	public ItemCalcifiedBoneReed() {
		this.setUnlocalizedName("calcified_bone_reed");
		this.setTextureName("makentmgreatagain:calcified_bone_reed");
		this.setCreativeTab(ModCreativeTabs.TAB_RESOURCES);
		this.setMaxStackSize(64);
	}

	@Override
	public boolean onItemUse(ItemStack stack, EntityPlayer player, World world,
			int x, int y, int z, int side, float hitX, float hitY, float hitZ) {
		Block reed = ModBlocks.calcified_bone_reed;
		if(reed == null) return false;

		Block clicked = world.getBlock(x, y, z);
		if(clicked == net.minecraft.init.Blocks.snow_layer && (world.getBlockMetadata(x, y, z) & 7) < 1) {
			side = 1;
		} else if(clicked != net.minecraft.init.Blocks.vine
				&& clicked != net.minecraft.init.Blocks.tallgrass
				&& clicked != net.minecraft.init.Blocks.deadbush) {
			if(side == 0) y--;
			if(side == 1) y++;
			if(side == 2) z--;
			if(side == 3) z++;
			if(side == 4) x--;
			if(side == 5) x++;
		}

		if(stack.stackSize == 0) return false;
		if(!player.canPlayerEdit(x, y, z, side, stack)) return false;
		if(y == 255) return false;

		if(world.canPlaceEntityOnSide(reed, x, y, z, false, side, null, stack)
				&& reed.canPlaceBlockAt(world, x, y, z)) {
			if(world.setBlock(x, y, z, reed, 0, 3)) {
				reed.onBlockPlacedBy(world, x, y, z, player, stack);
				world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D,
						reed.stepSound.func_150496_b(),
						(reed.stepSound.getVolume() + 1.0F) * 0.5F,
						reed.stepSound.getPitch() * 0.85F);
				if(!player.capabilities.isCreativeMode) {
					stack.stackSize--;
				}
				return true;
			}
		}
		return false;
	}
}
