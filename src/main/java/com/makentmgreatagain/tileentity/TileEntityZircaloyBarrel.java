package com.makentmgreatagain.tileentity;

import com.hbm.tileentity.machine.storage.TileEntityBarrel;

/**
 * 锆钛合金流体桶 TileEntity（24,000 mB，耐高温与强腐蚀，不可装反物质，免疫欧罗巴酸雨/风暴风蚀）。
 *
 * <p>独立子类便于绑定专属渲染器 {@code RenderZircaloyBarrel} 并在 {@code EuropaStormManager} 中精确豁免。</p>
 */
public class TileEntityZircaloyBarrel extends TileEntityBarrel {

	public TileEntityZircaloyBarrel() {
		super();
	}

	public TileEntityZircaloyBarrel(int capacity) {
		super(capacity);
	}
}
