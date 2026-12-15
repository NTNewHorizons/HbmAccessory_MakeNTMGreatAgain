package com.makentmgreatagain.forgesword;

import cpw.mods.fml.common.registry.GameRegistry;

/**
 * 定制锻刀系统物品与 6 阶独立锻造砧方块集中注册入口（由 {@code ModItems#init()} 统一调用）。
 */
public final class ForgeSwordItems {

	public static ItemAlloyBillet alloy_billet;
	public static ItemSwordMold sword_mold;
	public static ItemSwordPart sword_part;
	public static ItemCustomForgeSword custom_forge_sword;
	public static ItemForgingHammer forging_hammer;

	/** 1~6 阶独立锻造砧方块（兼容别名 {@link #forge_anvil} 指向 1 阶钢砧）。 */
	public static BlockForgeAnvil forge_anvil_steel;
	public static BlockForgeAnvil forge_anvil_cobalt;
	public static BlockForgeAnvil forge_anvil_desh;
	public static BlockForgeAnvil forge_anvil_ferrouranium;
	public static BlockForgeAnvil forge_anvil_bismuth_bronze;
	public static BlockForgeAnvil forge_anvil_combine_steel;
	public static BlockForgeAnvil forge_anvil;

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

		forging_hammer = new ItemForgingHammer();
		GameRegistry.registerItem(forging_hammer, "forging_hammer");

		forge_anvil_steel = registerAnvil(1, "steel");
		forge_anvil_cobalt = registerAnvil(2, "cobalt");
		forge_anvil_desh = registerAnvil(3, "desh");
		forge_anvil_ferrouranium = registerAnvil(4, "ferrouranium");
		forge_anvil_bismuth_bronze = registerAnvil(5, "bismuth_bronze");
		forge_anvil_combine_steel = registerAnvil(6, "combine_steel");
		forge_anvil = forge_anvil_steel;

		GameRegistry.registerTileEntity(TileEntityForgeAnvil.class, "makentmgreatagain.forge_anvil");
	}

	private static BlockForgeAnvil registerAnvil(int tier, String matKey) {
		BlockForgeAnvil block = new BlockForgeAnvil(tier, matKey);
		GameRegistry.registerBlock(block, ItemBlockForgeAnvil.class, "forge_anvil_" + matKey);
		return block;
	}

	public static BlockForgeAnvil getAnvilForTier(int tier) {
		switch(Math.max(1, Math.min(6, tier))) {
		case 1: return forge_anvil_steel;
		case 2: return forge_anvil_cobalt;
		case 3: return forge_anvil_desh;
		case 4: return forge_anvil_ferrouranium;
		case 5: return forge_anvil_bismuth_bronze;
		case 6: return forge_anvil_combine_steel;
		default: return forge_anvil_steel;
		}
	}

	public static BlockForgeAnvil[] getAllAnvils() {
		return new BlockForgeAnvil[] {
			forge_anvil_steel,
			forge_anvil_cobalt,
			forge_anvil_desh,
			forge_anvil_ferrouranium,
			forge_anvil_bismuth_bronze,
			forge_anvil_combine_steel
		};
	}
}
