package com.makentmgreatagain.herosword;

import java.util.List;

import com.hbm.util.i18n.I18nUtil;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;

/**
 * 英雄剑多段锻造中间半成品剑坯（不可直接作武器挥砍）。
 */
public class ItemHeroSwordBlank extends Item {

	public final float glowR;
	public final float glowG;
	public final float glowB;
	public final float glowIntensity;
	private final EnumRarity rarity;

	public ItemHeroSwordBlank(float glowR, float glowG, float glowB, float glowIntensity, EnumRarity rarity) {
		this.glowR = glowR;
		this.glowG = glowG;
		this.glowB = glowB;
		this.glowIntensity = glowIntensity;
		this.rarity = rarity;
		this.setMaxStackSize(1);
		this.setFull3D();
	}

	@Override
	public EnumRarity getRarity(ItemStack stack) {
		return this.rarity != null ? this.rarity : super.getRarity(stack);
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings("unchecked")
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		String descKey = this.getUnlocalizedName() + ".desc";
		String[] lines = I18nUtil.resolveKeyArray(descKey);
		if(lines != null) {
			for(String line : lines) {
				if(line != null && !line.equals(descKey)) {
					list.add(EnumChatFormatting.GRAY + "" + EnumChatFormatting.ITALIC + line);
				}
			}
		}
	}
}
