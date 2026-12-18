package com.makentmgreatagain.europa;

import java.util.Random;

import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.item.Item;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 硅酸盐钟乳柱（欧罗巴酸蚀巨拱石林拱底倒挂矿物柱）：
 * <ul>
 *   <li>metadata 表示节段形态：{@code 0 = 底尖 (TIP)}、{@code 1 = 中柱 (MIDDLE)}、{@code 2 = 顶座 (BASE)}，
 *       世界生成与玩家摆放均自动根据上下邻块动态衔接；</li>
 *   <li>需倒挂于实心岩顶或另一节硅酸盐钟乳柱下方，上方支撑断开时整串自然断裂掉落；</li>
 *   <li>可进粉碎机（石英粉）、离心机（石英粉/钙粉/锂/硼）与化工厂（石英/硼砂/氟石粉）提取多种资源。</li>
 * </ul>
 */
public class BlockSilicateStalactite extends Block {

	public static final int PART_TIP = 0;
	public static final int PART_MIDDLE = 1;
	public static final int PART_BASE = 2;

	public static int renderID = -1;

	public BlockSilicateStalactite() {
		super(Material.rock);
		setBlockName("silicate_stalactite");
		setBlockTextureName(MakeNTMGreatAgain.MODID + ":silicate_stalactite");
		setHardness(1.8F);
		setResistance(6.0F);
		setStepSound(Block.soundTypeStone);
		setHarvestLevel("pickaxe", 1);
		setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		setLightOpacity(0);
	}

	@Override
	public boolean isOpaqueCube() {
		return false;
	}

	@Override
	public boolean renderAsNormalBlock() {
		return false;
	}

	@Override
	public int getRenderType() {
		return renderID >= 0 ? renderID : 0;
	}

	@Override
	public void setBlockBoundsBasedOnState(IBlockAccess world, int x, int y, int z) {
		int meta = world.getBlockMetadata(x, y, z);
		if(meta == PART_BASE) {
			setBlockBounds(0.0625F, 0.0F, 0.0625F, 0.9375F, 1.0F, 0.9375F);
		} else if(meta == PART_MIDDLE) {
			setBlockBounds(0.1875F, 0.0F, 0.1875F, 0.8125F, 1.0F, 0.8125F);
		} else {
			setBlockBounds(0.25F, 0.0625F, 0.25F, 0.75F, 1.0F, 0.75F);
		}
	}

	@Override
	public void setBlockBoundsForItemRender() {
		setBlockBounds(0.1875F, 0.0F, 0.1875F, 0.8125F, 1.0F, 0.8125F);
	}

	@Override
	public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
		setBlockBoundsBasedOnState(world, x, y, z);
		return super.getCollisionBoundingBoxFromPool(world, x, y, z);
	}

	@Override
	public boolean canPlaceBlockAt(World world, int x, int y, int z) {
		return super.canPlaceBlockAt(world, x, y, z) && canHangFrom(world, x, y + 1, z);
	}

	@Override
	public boolean canBlockStay(World world, int x, int y, int z) {
		return canHangFrom(world, x, y + 1, z);
	}

	private boolean canHangFrom(World world, int x, int y, int z) {
		if(y >= 256) return false;
		Block above = world.getBlock(x, y, z);
		if(above == this) return true;
		return above != null && (above.isOpaqueCube() || above.isSideSolid(world, x, y, z, ForgeDirection.DOWN));
	}

	@Override
	public void onBlockAdded(World world, int x, int y, int z) {
		if(!world.isRemote) {
			updatePartMetadata(world, x, y, z);
			if(world.getBlock(x, y + 1, z) == this) {
				updatePartMetadata(world, x, y + 1, z);
			}
		}
	}

	@Override
	public void onNeighborBlockChange(World world, int x, int y, int z, Block neighbor) {
		if(world.isRemote) return;
		if(!canBlockStay(world, x, y, z)) {
			dropBlockAsItem(world, x, y, z, world.getBlockMetadata(x, y, z), 0);
			world.setBlockToAir(x, y, z);
			return;
		}
		updatePartMetadata(world, x, y, z);
	}

	private void updatePartMetadata(World world, int x, int y, int z) {
		if(world.getBlock(x, y, z) != this) return;
		boolean aboveSelf = (world.getBlock(x, y + 1, z) == this);
		boolean belowSelf = (world.getBlock(x, y - 1, z) == this);
		int desired;
		if(!belowSelf) {
			desired = PART_TIP;
		} else if(!aboveSelf) {
			desired = PART_BASE;
		} else {
			desired = PART_MIDDLE;
		}
		if(world.getBlockMetadata(x, y, z) != desired) {
			world.setBlockMetadataWithNotify(x, y, z, desired, 2);
		}
	}

	@Override
	public Item getItemDropped(int meta, Random rand, int fortune) {
		return Item.getItemFromBlock(this);
	}

	@Override
	public int damageDropped(int meta) {
		return 0;
	}

	@Override
	public int quantityDropped(int meta, int fortune, Random rand) {
		// 掉落自身且可重新摆放的方块不受时运增产，防止放回反复采挖自复制
		return 1;
	}
}
