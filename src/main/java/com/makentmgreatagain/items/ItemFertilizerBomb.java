package com.makentmgreatagain.items;

import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.entity.EntityFertilizerBomb;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/**
 * 催熟炸弹：掷出后在地面爆开持续弥漫的化肥雾气云团，持续增肥并自动收割补种，掉落物汇聚于雾心。
 *
 * <p>普通版 7×7 持续 25 秒（单倍产出）；金坷垃版 15×15 持续 45 秒（双倍产出并持续灌满附近工业种植站）。</p>
 */
public class ItemFertilizerBomb extends ItemWithDesc {

	private final boolean golden;

	public ItemFertilizerBomb(boolean golden) {
		this.golden = golden;
		this.setMaxStackSize(16);
		this.setCreativeTab(ModCreativeTabs.TAB_RESOURCES);
		if(golden) {
			this.setRarity(EnumRarity.uncommon);
		}
	}

	public boolean isGolden() {
		return this.golden;
	}

	@Override
	public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
		if(!world.isRemote) {
			world.spawnEntityInWorld(new EntityFertilizerBomb(world, player, stack, 1.45F));
		}
		world.playSoundAtEntity(player, "random.bow", 0.55F, 0.4F / (world.rand.nextFloat() * 0.4F + 0.8F));
		if(player.capabilities.isCreativeMode) return stack;
		--stack.stackSize;
		return stack;
	}
}
