package com.makentmgreatagain.client;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

/**
 * 为 HBM 原版「石油探测仪」追加可燃冰矿层探测说明行。
 */
@SideOnly(Side.CLIENT)
public final class OilDetectorTooltip {

	@SubscribeEvent
	public void onItemTooltip(ItemTooltipEvent event) {
		if(event.itemStack == null || com.hbm.items.ModItems.oil_detector == null) return;
		if(event.itemStack.getItem() != com.hbm.items.ModItems.oil_detector) return;
		event.toolTip.add(EnumChatFormatting.AQUA
				+ StatCollector.translateToLocal("mnga.oil_detector.desc_hydrate"));
	}
}
