package com.makentmgreatagain.forgesword;

import cpw.mods.fml.common.registry.GameRegistry;

/**
 * 定制锻刀系统物品集中注册入口（由 {@code ModItems#init()} 统一调用）。
 */
public final class ForgeSwordItems {

	public static ItemAlloyBillet alloy_billet;
	public static ItemSwordMold sword_mold;
	public static ItemSwordPart sword_part;
	public static ItemCustomForgeSword custom_forge_sword;

	private ForgeSwordItems() {}

	public static void init() {
		ForgeMaterialRegistry.init();

		alloy_billet = new ItemAlloyBillet();
		GameRegistry.registerItem(alloy_billet, "forge_alloy_billet");

		sword_mold = new ItemSwordMold();
		GameRegistry.registerItem(sword_mold, "forge_sword_mold");

		sword_part = new ItemSwordPart();
		GameRegistry.registerItem(sword_part, "forge_sword_part");

		custom_forge_sword = new ItemCustomForgeSword();
		GameRegistry.registerItem(custom_forge_sword, "custom_forge_sword");
	}
}
