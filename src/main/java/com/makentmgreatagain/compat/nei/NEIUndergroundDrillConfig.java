package com.makentmgreatagain.compat.nei;

import com.makentmgreatagain.MakeNTMGreatAgain;

import codechicken.nei.api.API;
import codechicken.nei.api.IConfigureNEI;

/**
 * 地下开采钻的 NEI 插件入口（类名须 NEI 开头、Config 结尾，NEI 启动时自动扫描）。
 */
public class NEIUndergroundDrillConfig implements IConfigureNEI {

	@Override
	public void loadConfig() {
		UndergroundDrillHandler handler = new UndergroundDrillHandler();
		API.registerRecipeHandler(handler);
		API.registerUsageHandler(handler);
	}

	@Override
	public String getName() {
		return "MakeNTMGreatAgain - Underground Extraction Drill";
	}

	@Override
	public String getVersion() {
		return MakeNTMGreatAgain.VERSION;
	}
}
