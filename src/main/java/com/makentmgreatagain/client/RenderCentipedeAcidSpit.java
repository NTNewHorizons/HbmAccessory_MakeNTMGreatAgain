package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.makentmgreatagain.europa.entity.EntityCentipedeAcidSpit;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

/**
 * 喷酸蜈酸液弹轻量化发光液滴渲染器（黄绿高饱和核心 + 半透明外层酸膜）。
 */
@SideOnly(Side.CLIENT)
public class RenderCentipedeAcidSpit extends Render {

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return null;
	}

	@Override
	public void doRender(Entity entity, double x, double y, double z, float entityYaw, float partialTicks) {
		if(!(entity instanceof EntityCentipedeAcidSpit)) return;
		EntityCentipedeAcidSpit spit = (EntityCentipedeAcidSpit) entity;

		float yaw = spit.prevRotationYaw + (spit.rotationYaw - spit.prevRotationYaw) * partialTicks;
		float pitch = spit.prevRotationPitch + (spit.rotationPitch - spit.prevRotationPitch) * partialTicks;
		float spin = (spit.ticksExisted + partialTicks) * 16.0F;

		float savedLightX = OpenGlHelper.lastBrightnessX;
		float savedLightY = OpenGlHelper.lastBrightnessY;

		GL11.glPushMatrix();
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_POLYGON_BIT | GL11.GL_DEPTH_BUFFER_BIT);
		try {
			GL11.glTranslated(x, y, z);
			GL11.glRotatef(yaw, 0.0F, 1.0F, 0.0F);
			GL11.glRotatef(-pitch, 1.0F, 0.0F, 0.0F);
			GL11.glRotatef(spin, 0.0F, 0.0F, 1.0F);

			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_CULL_FACE);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);

			// 内核：亮黄绿实心液滴
			drawDroplet(0.11D, 0.24D, -0.26D, 0.78F, 1.00F, 0.26F, 1.00F);

			// 外膜：半透明荧光酸雾晕
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
			GL11.glDepthMask(false);
			drawDroplet(0.18D, 0.34D, -0.36D, 0.62F, 0.96F, 0.20F, 0.42F);
		} finally {
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, savedLightX, savedLightY);
			GL11.glPopAttrib();
			GL11.glPopMatrix();
		}
	}

	private static void drawDroplet(double halfW, double frontZ, double backZ, float r, float g, float b, float a) {
		double[][] ring = new double[][] {
			{  0.0D,  halfW },
			{  halfW, 0.0D  },
			{  0.0D, -halfW },
			{ -halfW, 0.0D  }
		};
		Tessellator tess = Tessellator.instance;
		tess.startDrawing(GL11.GL_TRIANGLES);
		for(int i = 0; i < 4; i++) {
			double[] p0 = ring[i];
			double[] p1 = ring[(i + 1) & 3];
			float shade = ((i & 1) == 0) ? 1.0F : 0.86F;
			tess.setColorRGBA_F(r * shade, g * shade, b * shade, a);
			tess.addVertex(0.0D, 0.0D, frontZ);
			tess.addVertex(p0[0], p0[1], 0.0D);
			tess.addVertex(p1[0], p1[1], 0.0D);

			tess.setColorRGBA_F(r * 0.72F * shade, g * 0.80F * shade, b * 0.65F * shade, a);
			tess.addVertex(0.0D, 0.0D, backZ);
			tess.addVertex(p1[0], p1[1], 0.0D);
			tess.addVertex(p0[0], p0[1], 0.0D);
		}
		tess.draw();
	}
}
