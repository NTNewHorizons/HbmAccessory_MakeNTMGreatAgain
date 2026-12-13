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
 * 「工业矿灯」头盔护甲插件（装在头盔的 {@link ArmorModHandler#extra} 特殊附件槽，不与防毒面具冲突）：
 * <ul>
 *   <li>纯客户端本地随身动态局部光，自动照亮玩家周围约 11 格（水下约 7 格），不放置隐形方块、零服务端开销；</li>
 *   <li>不触发夜视效果，完美兼容欧罗巴禁用夜视规则，同时保留远处深海的压迫感。</li>
 * </ul>
 */
public class ItemMinerHeadlampMod extends ItemArmorMod {

	public ItemMinerHeadlampMod() {
		super(ArmorModHandler.extra, true, false, false, false);
		setUnlocalizedName("miner_headlamp");
		setTextureName(MakeNTMGreatAgain.MODID + ":miner_headlamp");
		setCreativeTab(ModCreativeTabs.TAB_GEAR);
		setMaxStackSize(1);
	}

	/** 判断玩家当前穿戴的头盔是否已安装「工业矿灯」插件。 */
	public static boolean hasEquipped(EntityPlayer player) {
		if(player == null || player.inventory == null || player.inventory.armorInventory == null) return false;
		ItemStack helmet = player.inventory.armorInventory[3];
		if(helmet == null) return false;
		try {
			ItemStack mod = ArmorModHandler.pryMod(helmet, ArmorModHandler.extra);
			return mod != null && mod.getItem() instanceof ItemMinerHeadlampMod;
		} catch(Throwable ignored) {
			return false;
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.YELLOW + StatCollector.translateToLocal("item.miner_headlamp.desc1"));
		list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("item.miner_headlamp.desc2"));
		list.add("");
		super.addInformation(stack, player, list, ext);
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addDesc(List list, ItemStack stack, ItemStack armor) {
		list.add(EnumChatFormatting.YELLOW + "  " + stack.getDisplayName() + " ("
				+ StatCollector.translateToLocal("item.miner_headlamp.short") + ")");
	}
}
