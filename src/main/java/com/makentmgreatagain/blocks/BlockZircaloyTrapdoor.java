package com.makentmgreatagain.blocks;

import com.hbm.blocks.IRadResistantBlock;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.compat.HBMVersionCompat;

import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;

/**
 * 锆钛耐酸气密活板门：高防爆（150.0F）、耐酸抗蚀、辐射屏蔽；
 * 支持右键直接启闭与红石信号控制，关闭时在正压洁净室中自动气密。
 */
public class BlockZircaloyTrapdoor extends BlockTrapDoor implements IRadResistantBlock {

	public BlockZircaloyTrapdoor() {
		super(Material.iron);
		setBlockName("zircaloy_trapdoor");
		setBlockTextureName(MakeNTMGreatAgain.MODID + ":zircaloy_trapdoor");
		setStepSound(HBMVersionCompat.plateMetalSound());
		setHardness(14.0F);
		setResistance(150.0F);
		setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		setHarvestLevel("pickaxe", 2);
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player,
			int side, float hitX, float hitY, float hitZ) {
		int meta = world.getBlockMetadata(x, y, z);
		world.setBlockMetadataWithNotify(x, y, z, meta ^ 4, 2);
		world.playAuxSFXAtEntity(player, 1003, x, y, z, 0);
		return true;
	}

	@Override
	public int getResistance() {
		return 1;
	}
}
