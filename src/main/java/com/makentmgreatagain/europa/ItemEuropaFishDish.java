package com.makentmgreatagain.europa;

import java.util.List;

import com.makentmgreatagain.ModCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

/**
 * 欧罗巴原生鱼经奇特重工业工序处理后的特色料理 / 半成品鱼肉。
 */
public class ItemEuropaFishDish extends ItemFood {

	private final int buff1Id;
	private final int buff1Dur;
	private final int buff1Amp;
	private final int buff2Id;
	private final int buff2Dur;
	private final int buff2Amp;
	private final String descKey;

	public ItemEuropaFishDish(String name, int healAmount, float saturation,
			int buff1Id, int buff1Dur, int buff1Amp,
			int buff2Id, int buff2Dur, int buff2Amp,
			String descKey) {
		super(healAmount, saturation, false);
		this.buff1Id = buff1Id;
		this.buff1Dur = buff1Dur;
		this.buff1Amp = buff1Amp;
		this.buff2Id = buff2Id;
		this.buff2Dur = buff2Dur;
		this.buff2Amp = buff2Amp;
		this.descKey = descKey;
		this.setUnlocalizedName(name);
		this.setTextureName("makentmgreatagain:" + name);
		this.setCreativeTab(ModCreativeTabs.TAB_RESOURCES);
		if(buff1Id > 0) {
			this.setAlwaysEdible();
		}
	}

	@Override
	protected void onFoodEaten(ItemStack stack, World world, EntityPlayer player) {
		super.onFoodEaten(stack, world, player);
		if(world.isRemote) return;
		if(this.buff1Id > 0 && this.buff1Dur > 0) {
			player.addPotionEffect(new PotionEffect(this.buff1Id, this.buff1Dur, this.buff1Amp));
		}
		if(this.buff2Id > 0 && this.buff2Dur > 0) {
			player.addPotionEffect(new PotionEffect(this.buff2Id, this.buff2Dur, this.buff2Amp));
		}
		// 仅成品料理（带 buff1Id > 0）触发「米其林负三星」，排除未熟制的生鱼排半成品
		if(this.buff1Id > 0) {
			com.makentmgreatagain.init.ModAchievements.unlock(player, com.makentmgreatagain.init.ModAchievements.michelin_minus3);
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean adv) {
		if(this.descKey != null && !this.descKey.isEmpty()) {
			list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal(this.descKey));
		}
	}
}
