package com.makentmgreatagain.forgesword;

import java.util.List;

import com.makentmgreatagain.ModCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.util.StatCollector;

/**
 * 16 种钢制锻刀模具（单 Item 类按 Meta 0..15 区分，在 HBM 铁砧压型时不消耗）。
 */
public class ItemSwordMold extends Item {

	@SideOnly(Side.CLIENT)
	private IIcon[] icons;

	public ItemSwordMold() {
		this.setUnlocalizedName("forge_sword_mold");
		this.setHasSubtypes(true);
		this.setMaxDamage(0);
		this.setMaxStackSize(16);
		this.setCreativeTab(ModCreativeTabs.TAB_GEAR);
	}

	@Override
	public String getUnlocalizedName(ItemStack stack) {
		SwordPartType type = SwordPartType.byMeta(stack != null ? stack.getItemDamage() : 0);
		return "item.forge_mold_" + type.id;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerIcons(IIconRegister reg) {
		this.icons = new IIcon[SwordPartType.VALUES.length];
		for(int i = 0; i < SwordPartType.VALUES.length; i++) {
			this.icons[i] = reg.registerIcon(SwordPartType.VALUES[i].getMoldIconName());
		}
		this.itemIcon = this.icons[0];
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIconFromDamage(int meta) {
		if(this.icons == null) return this.itemIcon;
		if(meta < 0 || meta >= this.icons.length) return this.icons[0];
		return this.icons[meta];
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void getSubItems(Item item, CreativeTabs tab, List list) {
		for(int i = 0; i < SwordPartType.VALUES.length; i++) {
			list.add(new ItemStack(item, 1, i));
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean adv) {
		SwordPartType type = SwordPartType.byMeta(stack.getItemDamage());
		list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("mnga.forgesword.mold.desc"));
		list.add(EnumChatFormatting.AQUA + StatCollector.translateToLocal(type.getTraitLangKey()));
	}
}
