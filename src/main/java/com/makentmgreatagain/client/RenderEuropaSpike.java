package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.makentmgreatagain.europa.entity.EntityEuropaSpike;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

/**
 * 欧罗巴尖刺投射物 3D 棱锥渲染器（磷化骨刺 = 惨白骨锥；氟晶棱刺 = 青绿荧光菱锥）。
 */
@SideOnly(Side.CLIENT)
public class RenderEuropaSpike extends Render {

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return null;
	}

	@Override
	public void doRender(Entity entity, double x, double y, double z, float entityYaw, float partialTicks) {
		if(!(entity instanceof EntityEuropaSpike)) return;
		EntityEuropaSpike spike = (EntityEuropaSpike) entity;
		byte st = spike.getSpikeType();
		boolean fluorite = (st == EntityEuropaSpike.TYPE_FLUORITE_SHARD);
		boolean silica   = (st == EntityEuropaSpike.TYPE_SILICA_SHARD);
		boolean glowing  = fluorite;

		float yaw = spike.prevRotationYaw + (spike.rotationYaw - spike.prevRotationYaw) * partialTicks;
		float pitch = spike.prevRotationPitch + (spike.rotationPitch - spike.prevRotationPitch) * partialTicks;
		float spin = (spike.ticksExisted + partialTicks) * (glowing ? 20.0F : 9.0F);

		float savedLightX = OpenGlHelper.lastBrightnessX;
		float savedLightY = OpenGlHelper.lastBrightnessY;

		GL11.glPushMatrix();
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_POLYGON_BIT);
		try {
			GL11.glTranslated(x, y, z);
			GL11.glRotatef(yaw, 0.0F, 1.0F, 0.0F);
			GL11.glRotatef(-pitch, 1.0F, 0.0F, 0.0F);
			GL11.glRotatef(spin, 0.0F, 0.0F, 1.0F);

			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_CULL_FACE);
			if(glowing) {
				GL11.glDisable(GL11.GL_LIGHTING);
				OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			}

			float rFront = silica ? 0.80F : (fluorite ? 0.45F : 0.90F);
			float gFront = silica ? 0.87F : (fluorite ? 0.96F : 0.87F);
			float bFront = silica ? 0.89F : (fluorite ? 0.78F : 0.76F);

			float rBack  = silica ? 0.34F : (fluorite ? 0.18F : 0.56F);
			float gBack  = silica ? 0.40F : (fluorite ? 0.65F : 0.54F);
			float bBack  = silica ? 0.45F : (fluorite ? 0.52F : 0.46F);

			double halfW = silica ? 0.13D : (fluorite ? 0.11D : 0.085D);
			double tipZ  = silica ? 0.58D : (fluorite ? 0.46D : 0.52D);
			double tailZ = silica ? -0.38D : (fluorite ? -0.34D : -0.40D);

			Tessellator tess = Tessellator.instance;
			tess.startDrawing(GL11.GL_TRIANGLES);

			// 四面棱锥（前端尖刺 + 后端收尾，360° 无死角可见）
			double[][] ring = new double[][] {
				{  0.0D,  halfW },
				{  halfW, 0.0D  },
				{  0.0D, -halfW },
				{ -halfW, 0.0D  }
			};
			for(int i = 0; i < 4; i++) {
				double[] a = ring[i];
				double[] b = ring[(i + 1) & 3];
				float shade = (i % 2 == 0) ? 1.0F : 0.82F;

				// 前端棱面
				tess.setColorRGBA_F(rFront * shade, gFront * shade, bFront * shade, 1.0F);
				tess.addVertex(0.0D, 0.0D, tipZ);
				tess.addVertex(a[0], a[1], 0.0D);
				tess.addVertex(b[0], b[1], 0.0D);

				// 后端棱面
				tess.setColorRGBA_F(rBack * shade, gBack * shade, bBack * shade, 1.0F);
				tess.addVertex(0.0D, 0.0D, tailZ);
				tess.addVertex(b[0], b[1], 0.0D);
				tess.addVertex(a[0], a[1], 0.0D);
			}

			tess.draw();
		} finally {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, savedLightX, savedLightY);
			GL11.glPopAttrib();
			GL11.glPopMatrix();
		}
	}
}
