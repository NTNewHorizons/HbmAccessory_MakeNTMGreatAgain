package com.makentmgreatagain.blocks;

import com.hbm.blocks.IRadResistantBlock;
import com.hbm.blocks.generic.BlockNTMGlassCT;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;

import net.minecraft.block.material.Material;

/**
 * 锆钛防爆观察窗：采用 HBM 原生 CT 无缝拼接，高防爆（120.0F）、严格气密、耐酸并带辐射屏蔽。
 */
public class BlockZircaloyWindow extends BlockNTMGlassCT implements IRadResistantBlock {

	public BlockZircaloyWindow() {
		super(0, MakeNTMGreatAgain.MODID + ":zircaloy_window", Material.glass);
		setBlockName("zircaloy_window");
		setStepSound(soundTypeGlass);
		setHardness(10.0F);
		setResistance(120.0F);
		setLightOpacity(0);
		setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		setHarvestLevel("pickaxe", 2);
	}

	@Override
	public int getResistance() {
		return 1;
	}
}
