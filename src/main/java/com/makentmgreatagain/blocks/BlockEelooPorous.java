package com.makentmgreatagain.blocks;

import java.util.Random;

import com.makentmgreatagain.init.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/**
 * Eeloo 多孔岩（对标 HBM 原版 {@code BlockPorous} 的欧罗巴岩层变体）。
 *
 * <p>在欧罗巴维度下，卤硝岩、石墨页岩等地下岩层被「地下开采钻」原位注液采空后留下此方块；
 * 普通挖掘掉落 Eeloo 圆石，精准采集掉落 Eeloo 岩石。</p>
 */
public class BlockEelooPorous extends Block {

	public BlockEelooPorous() {
		super(Material.rock);
		this.setStepSound(soundTypeStone);
		this.setHardness(1.5F);
		this.setResistance(30.0F);
		this.setHarvestLevel("pickaxe", 0);
	}

	@Override
	public Item getItemDropped(int meta, Random rand, int fortune) {
		if(ModBlocks.eeloo_cobblestone != null) {
			return Item.getItemFromBlock(ModBlocks.eeloo_cobblestone);
		}
		return Item.getItemFromBlock(Blocks.cobblestone);
	}

	@Override
	protected boolean canSilkHarvest() {
		return true;
	}

	@Override
	protected ItemStack createStackedBlock(int meta) {
		if(ModBlocks.eeloo_rock != null) {
			return new ItemStack(ModBlocks.eeloo_rock);
		}
		return new ItemStack(Blocks.stone);
	}

	@Override
	public boolean isReplaceableOreGen(World world, int x, int y, int z, Block target) {
		return target == this || (ModBlocks.eeloo_rock != null && target == ModBlocks.eeloo_rock);
	}
}
