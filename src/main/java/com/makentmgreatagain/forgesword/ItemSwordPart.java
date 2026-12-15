package com.makentmgreatagain.forgesword;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.forgesword.ForgeMaterialRegistry.AlloyProfile;
import com.makentmgreatagain.forgesword.ForgeMaterialRegistry.MaterialSpec;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.util.StatCollector;

/**
 * 16 种锻刀成型部件（Meta 0..15，完整继承坯料成分、染色 RGB、上限温度与铁砧阶数）。
 */
public class ItemSwordPart extends Item {

	@SideOnly(Side.CLIENT)
	private IIcon[] icons;

	public ItemSwordPart() {
		this.setUnlocalizedName("forge_sword_part");
		this.setHasSubtypes(true);
		this.setMaxDamage(0);
		this.setMaxStackSize(1);
		this.setCreativeTab(ModCreativeTabs.TAB_GEAR);
	}

	public static ItemStack createPartFromBillet(SwordPartType type, ItemStack billet) {
		ItemStack out = new ItemStack(ForgeSwordItems.sword_part, 1, type.meta);
		NBTTagCompound root = new NBTTagCompound();
		NBTTagCompound alloy = ItemAlloyBillet.getAlloyTag(billet);
		if(alloy != null) {
			root.setTag(ItemAlloyBillet.NBT_ALLOY, (NBTTagCompound) alloy.copy());
		} else {
			ItemStack fallback = ItemAlloyBillet.createSampleBillet("steel", 4);
			root.setTag(ItemAlloyBillet.NBT_ALLOY, (NBTTagCompound) ItemAlloyBillet.getAlloyTag(fallback).copy());
		}
		out.setTagCompound(root);
		return out;
	}

	public static SwordPartType getPartType(ItemStack stack) {
		if(stack == null || !(stack.getItem() instanceof ItemSwordPart)) return null;
		return SwordPartType.byMeta(stack.getItemDamage());
	}

	public static NBTTagCompound getAlloyTag(ItemStack stack) {
		return ItemAlloyBillet.getAlloyTag(stack);
	}

	@Override
	public String getUnlocalizedName(ItemStack stack) {
		SwordPartType type = SwordPartType.byMeta(stack != null ? stack.getItemDamage() : 0);
		return "item.forge_part_" + type.id;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerIcons(IIconRegister reg) {
		this.icons = new IIcon[SwordPartType.VALUES.length];
		for(int i = 0; i < SwordPartType.VALUES.length; i++) {
			this.icons[i] = reg.registerIcon(SwordPartType.VALUES[i].getCenteredPartIconName());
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
	public int getColorFromItemStack(ItemStack stack, int pass) {
		return ItemAlloyBillet.getColor(stack);
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void getSubItems(Item item, CreativeTabs tab, List list) {
		ItemStack sampleBillet = ItemAlloyBillet.createSampleBillet("steel", 4);
		for(int i = 0; i < SwordPartType.VALUES.length; i++) {
			list.add(createPartFromBillet(SwordPartType.VALUES[i], sampleBillet));
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean adv) {
		SwordPartType type = SwordPartType.byMeta(stack.getItemDamage());
		list.add(EnumChatFormatting.AQUA + StatCollector.translateToLocal(type.getTraitLangKey()));

		NBTTagCompound alloy = getAlloyTag(stack);
		if(alloy != null) {
			AlloyProfile p = ForgeMaterialRegistry.computeProfile(alloy);
			list.add(EnumChatFormatting.GOLD + StatCollector.translateToLocalFormatted(
					"mnga.forgesword.part.meta_info",
					Integer.valueOf(Math.round(p.maxTempC)),
					Integer.valueOf(p.reqAnvilTier)));

			String onHitText = ItemCustomForgeSword.buildOnHitHazardText(p.hazRad, p.hazDigamma, p.hazHot, p.hazBlinding);
			if(!onHitText.isEmpty()) {
				list.add(EnumChatFormatting.GREEN + StatCollector.translateToLocalFormatted(
						"mnga.forgesword.tooltip.onhit_hazards", onHitText));
			}

			if(p.hazDestructive > 0.05F) {
				list.add(EnumChatFormatting.LIGHT_PURPLE + StatCollector.translateToLocalFormatted(
						"mnga.forgesword.tooltip.destructive_conv",
						String.format(Locale.ROOT, "%.0f%%", Float.valueOf(p.convertedPierceBonus * 100.0F)),
						String.format(Locale.ROOT, "%.0f%%", Float.valueOf(p.convertedTrueDmgRatio * 100.0F)),
						String.format(Locale.ROOT, "%.0f%%", Float.valueOf((p.convertedBurstMult - 1.0F) * 100.0F))));
			}

			List<Map.Entry<String, Integer>> sorted = p.getSortedComponents();
			int maxShow = Math.min(3, sorted.size());
			for(int i = 0; i < maxShow; i++) {
				Map.Entry<String, Integer> e = sorted.get(i);
				MaterialSpec sp = ForgeMaterialRegistry.getById(e.getKey());
				float pct = (e.getValue().intValue() * 100.0F) / Math.max(1, p.totalCount);
				list.add(EnumChatFormatting.GRAY + "  " + sp.getLocalizedName() + " "
						+ String.format(Locale.ROOT, "%.0f%%", Float.valueOf(pct)));
			}
		}
		list.add(EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("mnga.forgesword.part.hint"));
	}
}
