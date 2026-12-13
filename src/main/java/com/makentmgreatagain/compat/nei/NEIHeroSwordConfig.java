package com.makentmgreatagain.compat.nei;

import codechicken.nei.api.API;
import codechicken.nei.api.IConfigureNEI;

public class NEIHeroSwordConfig implements IConfigureNEI {

	@Override
	public void loadConfig() {
		HeroSwordForgeHandler handler = new HeroSwordForgeHandler();
		API.registerRecipeHandler(handler);
		API.registerUsageHandler(handler);
	}

	@Override
	public String getName() {
		return "MakeNTMGreatAgain Hero Sword Forge NEI";
	}

	@Override
	public String getVersion() {
		return "1.0";
	}
}
