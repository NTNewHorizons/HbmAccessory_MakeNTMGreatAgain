package com.makentmgreatagain.blocks;

import com.hbm.blocks.generic.BlockNTMGlassCT;

import net.minecraft.block.material.Material;

/**
 * 铒玻璃：采用淡粉色铒金属细框与微透淡玫瑰粉玻璃面的连接式观察窗。
 * 复用 HBM 的 CT 连接渲染系统（参考 Threx 屏蔽玻璃），相邻自动无缝拼接。
 */
public class BlockErbiumGlass extends BlockNTMGlassCT {

	public BlockErbiumGlass() {
		super(0, "makentmgreatagain:glass_erbium", Material.glass, true);
		setStepSound(soundTypeGlass);
		setHardness(3.0F);
		// 1.7.10 中 getExplosionResistance(null) = resistance * 3 / 5，140 * 0.6 = 84.0
		setResistance(140.0F);
		setLightOpacity(0);
	}
}
