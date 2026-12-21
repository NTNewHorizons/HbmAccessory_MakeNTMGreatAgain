package com.makentmgreatagain.compat.nei;

import com.makentmgreatagain.MakeNTMGreatAgain;

import codechicken.nei.api.API;
import codechicken.nei.api.IConfigureNEI;

/**
 * 工业酸洗洗矿机的 NEI 插件入口（类名须 NEI 开头、Config 结尾，NEI 启动时自动扫描）。
 */
public class NEIAcidOreWasherConfig implements IConfigureNEI {

	@Override
	public void loadConfig() {
		AcidOreWasherHandler handler = new AcidOreWasherHandler();
		API.registerRecipeHandler(handler);
		API.registerUsageHandler(handler);
	}

	@Override
	public String getName() {
		return "MakeNTMGreatAgain - Acid Ore Washer";
	}

	@Override
	public String getVersion() {
		return MakeNTMGreatAgain.VERSION;
	}
}
