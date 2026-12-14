package com.makentmgreatagain.alchemy_sword;

import com.makentmgreatagain.ModCreativeTabs;

import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.init.Items;
import net.minecraft.item.Item.ToolMaterial;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.oredict.ShapedOreRecipe;

/**
 * 淬炼魔剑模块统一注册入口（参考 {@link com.makentmgreatagain.herosword.HeroSwordItems}）。
 */
public final class AlchemySwordItems {

	public static ToolMaterial MAT_ALCHEMY_SWORD;
	public static ItemAlchemySword alchemy_sword;

	private static boolean initialized = false;

	private AlchemySwordItems() { }

	public static void init() {
		if(initialized) return;
		initialized = true;

		MAT_ALCHEMY_SWORD = EnumHelper.addToolMaterial("MNGA_ALCHEMY_SWORD", 3, 0, 12.0F, 0.0F, 18);

		alchemy_sword = new ItemAlchemySword(MAT_ALCHEMY_SWORD);
		alchemy_sword.setUnlocalizedName("alchemy_sword");
		alchemy_sword.setTextureName("makentmgreatagain:alchemy_sword");
		alchemy_sword.setCreativeTab(ModCreativeTabs.TAB_GEAR);
		GameRegistry.registerItem(alchemy_sword, "alchemy_sword");

		// 合成配方：钢锭/石英 + 玻璃瓶 + 铁剑，前期即可打造并靠吸收经验逐步成长
		GameRegistry.addRecipe(new ShapedOreRecipe(
				new ItemStack(alchemy_sword, 1),
				" B ",
				"GSG",
				" R ",
				'B', new ItemStack(Items.glass_bottle),
				'G', "ingotSteel",
				'S', new ItemStack(Items.iron_sword),
				'R', "gemQuartz"));

		MinecraftForge.EVENT_BUS.register(new AlchemySwordEvents());
	}
}
