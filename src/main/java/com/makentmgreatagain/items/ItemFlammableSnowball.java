package com.makentmgreatagain.items;

import com.makentmgreatagain.entity.EntityFlammableSnowball;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/**
 * 可燃雪球：既可作 800 tick 炉子燃料、4 合 1 合成可燃雪块，也可右键投掷（雪球 2 倍伤害 + 命中着火 2 秒）。
 */
public class ItemFlammableSnowball extends Item {

	@Override
	public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
		if(!player.capabilities.isCreativeMode) {
			--stack.stackSize;
		}
		world.playSoundAtEntity(player, "random.bow", 0.5F, 0.4F / (itemRand.nextFloat() * 0.4F + 0.8F));
		if(!world.isRemote) {
			world.spawnEntityInWorld(new EntityFlammableSnowball(world, player));
		}
		return stack;
	}
}
