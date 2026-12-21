package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.hbm.main.ResourceManager;
import com.hbm.render.tileentity.RenderBatterySocket;
import com.hbm.tileentity.machine.storage.TileEntityBatterySocket;
import com.makentmgreatagain.init.ModItems;
import com.makentmgreatagain.items.ItemAddonBatteryPack.EnumAddonBatteryPack;

import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;

/**
 * 包装 HBM 原版 {@link RenderBatterySocket}：
 * 当电池座内安装附属电池/电容（磷酸铁锂电池、锆钛电容器）时，直接渲染原版 {@code battery.obj}
 * 的 {@code Battery} / {@code Capacitor} 模型与对应贴图；其余所有物品完全交由原版渲染器处理。
 */
public class RenderAddonBatterySocket extends RenderBatterySocket {

	@Override
	public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float interp) {
		if(tile instanceof TileEntityBatterySocket) {
			TileEntityBatterySocket socket = (TileEntityBatterySocket) tile;
			ItemStack render = socket.syncStack;
			if(render != null && render.getItem() == ModItems.addon_battery_pack) {
				GL11.glPushMatrix();
				GL11.glTranslated(x + 0.5, y, z + 0.5);
				GL11.glEnable(GL11.GL_LIGHTING);
				GL11.glEnable(GL11.GL_CULL_FACE);

				switch(tile.getBlockMetadata() - 10) {
				case 2: GL11.glRotatef(90, 0F, 1F, 0F); break;
				case 4: GL11.glRotatef(180, 0F, 1F, 0F); break;
				case 3: GL11.glRotatef(270, 0F, 1F, 0F); break;
				case 5: GL11.glRotatef(0, 0F, 1F, 0F); break;
				}

				GL11.glTranslated(-0.5, 0, 0.5);

				GL11.glShadeModel(GL11.GL_SMOOTH);
				bindTexture(ResourceManager.battery_socket_tex);
				ResourceManager.battery_socket.renderPart("Socket");

				if(socket.frame) {
					ResourceManager.battery_socket.renderPart("Supports");
				}

				EnumAddonBatteryPack pack = EnumAddonBatteryPack.fromMeta(render.getItemDamage());
				bindTexture(pack.texture);
				ResourceManager.battery_socket.renderPart(pack.isCapacitor() ? "Capacitor" : "Battery");

				GL11.glShadeModel(GL11.GL_FLAT);
				GL11.glPopMatrix();
				return;
			}
		}

		super.renderTileEntityAt(tile, x, y, z, interp);
	}
}
