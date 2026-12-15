package com.makentmgreatagain.forgesword;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;

/**
 * 定制锻造砧 TileEntitySpecialRenderer：
 * 砧体本身直接由 HBM 原生 {@code RenderAnvil}（{@code anvil.obj}）按各独立方块的 HBM 风格贴图渲染；
 * 本渲染器只负责在砧顶击打平面（{@code y = 0.6885}）上平放渲染 2D 挤出多层剑胚（高温时整体均匀自发光）。
 */
@SideOnly(Side.CLIENT)
public class RenderForgeAnvil extends TileEntitySpecialRenderer {

	@Override
	public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partialTicks) {
		if(!(tile instanceof TileEntityForgeAnvil)) return;
		TileEntityForgeAnvil te = (TileEntityForgeAnvil) tile;
		if(te.mountedSword == null || te.mountedSword.getItem() == null) return;

		int meta = te.getBlockMetadata();
		float rotY = (meta == 4 || meta == 5) ? 90.0F : 0.0F;

		GL11.glPushMatrix();
		GL11.glTranslated(x + 0.5D, y, z + 0.5D);
		GL11.glRotatef(rotY, 0.0F, 1.0F, 0.0F);
		renderMountedSword(te.mountedSword);
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		GL11.glPopMatrix();
	}

	private void renderMountedSword(ItemStack stack) {
		Item item = stack.getItem();
		ItemCustomForgeSword forgeSword = (item instanceof ItemCustomForgeSword) ? (ItemCustomForgeSword) item : null;

		Minecraft mc = Minecraft.getMinecraft();
		float heatFrac = (forgeSword != null && mc != null)
				? ItemCustomForgeSword.getHeatFraction(stack, mc.theWorld) : 0.0F;
		float prevLightX = OpenGlHelper.lastBrightnessX;
		float prevLightY = OpenGlHelper.lastBrightnessY;
		boolean boostedLight = heatFrac > 0.05F;

		GL11.glPushMatrix();
		try {
			// 原版铁砧造型顶面精确在 y = 1.0，长轴沿 Z，剑胚平放居中紧贴砧顶（不悬空、不穿模）
			GL11.glTranslated(0.0D, 1.024D, 0.0D);
			GL11.glRotatef(90.0F, 1.0F, 0.0F, 0.0F);
			GL11.glRotatef(45.0F, 0.0F, 0.0F, 1.0F);
			GL11.glScalef(0.92F, 0.92F, 0.92F);
			GL11.glTranslatef(-0.5F, -0.5F, 0.0225F);

			this.bindTexture(TextureMap.locationItemsTexture);
			if(boostedLight) {
				float boost = heatFrac * 210.0F;
				OpenGlHelper.setLightmapTextureCoords(
						OpenGlHelper.lightmapTexUnit,
						Math.min(240.0F, prevLightX + boost),
						Math.min(240.0F, prevLightY + boost));
			}

			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
			GL11.glDepthFunc(GL11.GL_LEQUAL);

			float[] thicknesses = new float[] { 0.042F, 0.0435F, 0.045F, 0.048F, 0.050F };
			Tessellator tess = Tessellator.instance;
			int passes = item.requiresMultipleRenderPasses() ? item.getRenderPasses(stack.getItemDamage()) : 1;
			for(int pass = 0; pass < passes; pass++) {
				if(forgeSword != null && !forgeSword.isRenderPassActive(stack, pass)) continue;
				IIcon icon = item.getIcon(stack, pass);
				if(icon == null) continue;
				int col = item.getColorFromItemStack(stack, pass);
				float r = ((col >> 16) & 0xFF) / 255.0F;
				float g = ((col >> 8) & 0xFF) / 255.0F;
				float b = (col & 0xFF) / 255.0F;
				GL11.glColor4f(r, g, b, 1.0F);
				float th = (pass < thicknesses.length) ? thicknesses[pass] : 0.045F;
				GL11.glPushMatrix();
				GL11.glTranslatef(0.0F, 0.0F, (th - 0.045F) * 0.5F);
				ItemRenderer.renderItemIn2D(
						tess,
						icon.getMaxU(), icon.getMinV(),
						icon.getMinU(), icon.getMaxV(),
						icon.getIconWidth(), icon.getIconHeight(),
						th);
				GL11.glPopMatrix();
			}
			GL11.glDisable(GL11.GL_BLEND);
		} finally {
			if(boostedLight) {
				OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevLightX, prevLightY);
			}
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
			GL11.glPopMatrix();
		}
	}
}
