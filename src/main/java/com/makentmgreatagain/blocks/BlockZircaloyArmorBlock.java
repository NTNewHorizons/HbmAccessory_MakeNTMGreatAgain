package com.makentmgreatagain.blocks;

import com.hbm.blocks.IRadResistantBlock;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.compat.HBMVersionCompat;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;

/**
 * 锆钛防爆装甲板：铆接工业金属防爆墙体。
 * 具备高防爆（200.0F）、中度辐射屏蔽（IRadResistantBlock + PRISM）、严格气密与耐酸属性。
 */
public class BlockZircaloyArmorBlock extends Block implements IRadResistantBlock {

	public BlockZircaloyArmorBlock() {
		super(Material.iron);
		setBlockName("zircaloy_armor_block");
		setBlockTextureName(MakeNTMGreatAgain.MODID + ":zircaloy_armor_block");
		setStepSound(HBMVersionCompat.plateMetalSound());
		setHardness(18.0F);
		setResistance(200.0F);
		setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		setHarvestLevel("pickaxe", 2);
	}

	@Override
	public int getResistance() {
		return 1;
	}
}
