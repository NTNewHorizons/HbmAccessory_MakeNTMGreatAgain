package com.makentmgreatagain.europa;

import java.util.List;

import com.hbm.handler.ArmorModHandler;
import com.hbm.items.armor.ItemArmorMod;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

/**
 * 「耐酸脚蹼」靴子护甲插件 ({@link ArmorModHandler#boots_only})：
 * <ul>
 *   <li>装在任意靴子的脚部插件槽中即可生效；</li>
 *   <li>完全抵消酸腐核海水的 50% 粘稠减速，使酸海内全向游泳与上浮速度恢复至与原版水中一致；</li>
 *   <li>在酸海或普通水中按住 Shift 可顺畅平稳下潜，大幅改善海底下矿体验。</li>
 * </ul>
 */
public class ItemAcidFlippersMod extends ItemArmorMod {

	public ItemAcidFlippersMod() {
		super(ArmorModHandler.boots_only, false, false, false, true);
		setUnlocalizedName("acid_flippers");
		setTextureName(MakeNTMGreatAgain.MODID + ":acid_flippers");
		setCreativeTab(ModCreativeTabs.TAB_GEAR);
		setMaxStackSize(1);
	}

	/** 判断玩家当前穿戴的靴子是否已安装「耐酸脚蹼」插件。 */
	public static boolean hasEquipped(EntityPlayer player) {
		if(player == null || player.inventory == null || player.inventory.armorInventory == null) return false;
		ItemStack boots = player.inventory.armorInventory[0];
		if(boots == null) return false;
		try {
			ItemStack mod = ArmorModHandler.pryMod(boots, ArmorModHandler.boots_only);
			return mod != null && mod.getItem() instanceof ItemAcidFlippersMod;
		} catch(Throwable ignored) {
			return false;
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.AQUA + StatCollector.translateToLocal("item.acid_flippers.desc1"));
		list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("item.acid_flippers.desc2"));
		list.add("");
		super.addInformation(stack, player, list, ext);
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addDesc(List list, ItemStack stack, ItemStack armor) {
		list.add(EnumChatFormatting.AQUA + "  " + stack.getDisplayName() + " ("
				+ StatCollector.translateToLocal("item.acid_flippers.short") + ")");
	}
}
