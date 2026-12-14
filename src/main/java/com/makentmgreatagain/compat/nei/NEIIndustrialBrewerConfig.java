package com.makentmgreatagain.compat.nei;

import com.makentmgreatagain.MakeNTMGreatAgain;

import codechicken.nei.api.API;
import codechicken.nei.api.IConfigureNEI;

/**
 * 工业酿造机的 NEI 插件入口。
 *
 * <p>类名必须 NEI 开头、Config 结尾，NEI 才会扫描并实例化。</p>
 */
public class NEIIndustrialBrewerConfig implements IConfigureNEI {

	@Override
	public void loadConfig() {
		IndustrialBrewerHandler handler = new IndustrialBrewerHandler();
		API.registerRecipeHandler(handler);
		API.registerUsageHandler(handler);

		BrewVatHandler vatHandler = new BrewVatHandler();
		API.registerRecipeHandler(vatHandler);
		API.registerUsageHandler(vatHandler);

		SwordInfusionHandler swordHandler = new SwordInfusionHandler();
		API.registerRecipeHandler(swordHandler);
		API.registerUsageHandler(swordHandler);
	}

	@Override
	public String getName() {
		return "MakeNTMGreatAgain - Industrial Brewer";
	}

	@Override
	public String getVersion() {
		return MakeNTMGreatAgain.VERSION;
	}
}
