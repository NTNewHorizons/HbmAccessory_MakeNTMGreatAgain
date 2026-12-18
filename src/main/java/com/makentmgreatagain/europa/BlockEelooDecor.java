package com.makentmgreatagain.europa;

import java.util.List;
import java.util.Random;

import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.init.ModBlocks;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockWall;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemSlab;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

/**
 * 「Eeloo岩石」衍生建筑方块集合（圆石、石砖、錾制石砖、台阶、楼梯、圆石墙）。
 * 硬度、抗爆、音效与挖掘等级与原版对应石头/圆石/石砖完全一致。
 */
public final class BlockEelooDecor {

	private BlockEelooDecor() {}

	/** 普通实心衍生石块（Eeloo圆石 / Eeloo石砖 / 錾制Eeloo石砖）。 */
	public static class BlockEelooStoneSolid extends Block {
		public BlockEelooStoneSolid(String name, String tex, float hardness) {
			super(Material.rock);
			setBlockName(name);
			setBlockTextureName(MakeNTMGreatAgain.MODID + ":" + tex);
			setHardness(hardness);
			setResistance(10.0F);
			setStepSound(soundTypeStone);
			setHarvestLevel("pickaxe", 0);
			setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		}
	}

	/** Eeloo 系列台阶（kind: 0=岩石, 1=圆石, 2=石砖）。 */
	public static class BlockEelooSlab extends BlockSlab {
		private final boolean isDouble;
		private final int kind;

		public BlockEelooSlab(boolean isDouble, int kind, String name, String tex, float hardness) {
			super(isDouble, Material.rock);
			this.isDouble = isDouble;
			this.kind = kind;
			setBlockName(name);
			setBlockTextureName(MakeNTMGreatAgain.MODID + ":" + tex);
			setHardness(hardness);
			setResistance(10.0F);
			setStepSound(soundTypeStone);
			setHarvestLevel("pickaxe", 0);
			this.useNeighborBrightness = !isDouble;
			if(!isDouble) {
				setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
			}
		}

		private Block getSingleSlabBlock() {
			if(kind == 0) return ModBlocks.eeloo_rock_slab;
			if(kind == 1) return ModBlocks.eeloo_cobblestone_slab;
			return ModBlocks.eeloo_stone_bricks_slab;
		}

		@Override
		public Item getItemDropped(int meta, Random rand, int fortune) {
			return Item.getItemFromBlock(getSingleSlabBlock());
		}

		@Override
		@SideOnly(Side.CLIENT)
		public Item getItem(World world, int x, int y, int z) {
			return Item.getItemFromBlock(getSingleSlabBlock());
		}

		@Override
		protected ItemStack createStackedBlock(int meta) {
			return new ItemStack(Item.getItemFromBlock(getSingleSlabBlock()), this.isDouble ? 2 : 1, 0);
		}

		@Override
		public String func_150002_b(int meta) {
			return getUnlocalizedName();
		}
	}

	public static class ItemEelooRockSlab extends ItemSlab {
		public ItemEelooRockSlab(Block block) {
			super(block,
					(BlockSlab) ModBlocks.eeloo_rock_slab,
					(BlockSlab) ModBlocks.eeloo_rock_double_slab,
					block == ModBlocks.eeloo_rock_double_slab);
		}
	}

	public static class ItemEelooCobbleSlab extends ItemSlab {
		public ItemEelooCobbleSlab(Block block) {
			super(block,
					(BlockSlab) ModBlocks.eeloo_cobblestone_slab,
					(BlockSlab) ModBlocks.eeloo_cobblestone_double_slab,
					block == ModBlocks.eeloo_cobblestone_double_slab);
		}
	}

	public static class ItemEelooBrickSlab extends ItemSlab {
		public ItemEelooBrickSlab(Block block) {
			super(block,
					(BlockSlab) ModBlocks.eeloo_stone_bricks_slab,
					(BlockSlab) ModBlocks.eeloo_stone_bricks_double_slab,
					block == ModBlocks.eeloo_stone_bricks_double_slab);
		}
	}

	/** Eeloo 系列楼梯。 */
	public static class BlockEelooStairs extends BlockStairs {
		public BlockEelooStairs(Block base, String name, float hardness) {
			super(base, 0);
			setBlockName(name);
			setHardness(hardness);
			setResistance(10.0F);
			setStepSound(soundTypeStone);
			setHarvestLevel("pickaxe", 0);
			this.useNeighborBrightness = true;
			setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		}
	}

	/** Eeloo 圆石墙（单变体，去除原版苔石墙子项，材质直取 Eeloo圆石）。 */
	public static class BlockEelooWall extends BlockWall {
		private final Block base;

		public BlockEelooWall(Block base, String name) {
			super(base);
			this.base = base;
			setBlockName(name);
			setHardness(2.0F);
			setResistance(10.0F);
			setStepSound(soundTypeStone);
			setHarvestLevel("pickaxe", 0);
			setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		}

		@Override
		@SideOnly(Side.CLIENT)
		public IIcon getIcon(int side, int meta) {
			return base.getBlockTextureFromSide(side);
		}

		@Override
		@SideOnly(Side.CLIENT)
		@SuppressWarnings({ "rawtypes", "unchecked" })
		public void getSubBlocks(Item item, CreativeTabs tab, List list) {
			list.add(new ItemStack(item, 1, 0));
		}
	}
}
