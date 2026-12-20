package com.makentmgreatagain.blocks;

import com.hbm.blocks.IRadResistantBlock;

/**
 * 锆钛耐蚀合金储存块：继承 {@link BlockStorageMetal} 并接入 HBM {@link IRadResistantBlock} 辐射屏蔽接口。
 */
public class BlockZircaloyBlock extends BlockStorageMetal implements IRadResistantBlock {

	public BlockZircaloyBlock() {
		super();
		setHardness(12.0F);
		setResistance(80.0F);
	}

	@Override
	public int getResistance() {
		return 1;
	}
}
