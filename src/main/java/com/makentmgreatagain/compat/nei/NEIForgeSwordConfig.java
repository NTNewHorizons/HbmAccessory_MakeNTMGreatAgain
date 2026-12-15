package com.makentmgreatagain.compat.nei;

import codechicken.nei.api.API;
import codechicken.nei.api.IConfigureNEI;

public class NEIForgeSwordConfig implements IConfigureNEI {

	@Override
	public void loadConfig() {
		ForgeSwordNEIHandler handler = new ForgeSwordNEIHandler();
		API.registerRecipeHandler(handler);
		API.registerUsageHandler(handler);
	}

	@Override
	public String getName() {
		return "MakeNTMGreatAgain Custom Forge Sword NEI";
	}

	@Override
	public String getVersion() {
		return "1.0";
	}
}
