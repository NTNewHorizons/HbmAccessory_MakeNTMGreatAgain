package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.hbm.main.ResourceManager;
import com.hbm.render.item.ItemRenderBase;
import com.makentmgreatagain.items.ItemAddonBatteryPack.EnumAddonBatteryPack;

import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;

/**
 * 附属电池/电容 3D 物品渲染器：与原版 {@code ItemRenderBatteryPack} 完全一致，
 * 直接复用 {@code ResourceManager.battery_socket} 的 {@code Battery} / {@code Capacitor} 部件。
 */
public class ItemRenderAddonBatteryPack extends ItemRenderBase {

	@Override
	public void renderInventory() {
		GL11.glTranslated(0, -3, 0);
		GL11.glScaled(5, 5, 5);
	}

	@Override
	public void renderCommonWithStack(ItemStack item) {
		EnumAddonBatteryPack pack = EnumAddonBatteryPack.fromMeta(item != null ? item.getItemDamage() : 0);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		Minecraft.getMinecraft().getTextureManager().bindTexture(pack.texture);
		ResourceManager.battery_socket.renderPart(pack.isCapacitor() ? "Capacitor" : "Battery");
		GL11.glShadeModel(GL11.GL_FLAT);
	}
}
