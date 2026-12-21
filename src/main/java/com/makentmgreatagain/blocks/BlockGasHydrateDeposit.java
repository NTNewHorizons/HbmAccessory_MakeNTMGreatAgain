package com.makentmgreatagain.blocks;

import java.util.Random;

import com.makentmgreatagain.init.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;

/**
 * 可燃冰矿层 / 枯竭可燃冰矿层（对标 HBM 原版石油矿 {@code ore_oil} / {@code ore_oil_empty}）。
 *
 * <p>活跃矿层不可精准采集，需就地由「地下开采钻」通入蒸汽热融抽采出「水」与「可燃冰混合物」；
 * 采空后转化为枯竭可燃冰矿层，钻机仍可通过枯竭矿层向周围连通脉体继续抽采。</p>
 */
public class BlockGasHydrateDeposit extends Block {

	private final boolean empty;
	private final boolean eeloo;

	public BlockGasHydrateDeposit(boolean empty, boolean eeloo) {
		super(Material.rock);
		this.empty = empty;
		this.eeloo = eeloo;
		this.setStepSound(soundTypeStone);
		this.setHardness(empty ? 2.0F : 3.0F);
		this.setResistance(empty ? 6.0F : 10.0F);
		this.setHarvestLevel("pickaxe", 1);
	}

	public boolean isEmptyDeposit() {
		return empty;
	}

	public boolean isEelooVariant() {
		return eeloo;
	}

	@Override
	public boolean canSilkHarvest() {
		// 活跃矿层禁止精准采集搬运刷矿，枯竭岩层允许正常采集
		return empty;
	}

	@Override
	public Item getItemDropped(int meta, Random rand, int fortune) {
		if(empty) {
			if(eeloo && ModBlocks.eeloo_cobblestone != null) {
				return Item.getItemFromBlock(ModBlocks.eeloo_cobblestone);
			}
			return Item.getItemFromBlock(Blocks.cobblestone);
		}
		// 人工敲碎导致甲烷水合物失压气化，仅残留少量冰屑/雪球
		return Items.snowball;
	}

	@Override
	public int quantityDropped(Random rand) {
		return empty ? 1 : (2 + rand.nextInt(3));
	}
}
