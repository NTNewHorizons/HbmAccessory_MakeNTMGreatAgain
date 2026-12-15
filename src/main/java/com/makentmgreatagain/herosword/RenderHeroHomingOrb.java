package com.makentmgreatagain.herosword;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

/**
 * 10 阶+ 追踪核能弹 3D 发光等离子核渲染器（无贴图依赖、自发光加法混合、随阶位变色）。
 */
@SideOnly(Side.CLIENT)
public class RenderHeroHomingOrb extends Render {

	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
		if(!(entity instanceof EntityHeroHomingOrb)) return;
		EntityHeroHomingOrb orb = (EntityHeroHomingOrb) entity;
		int stage = orb.getStage();

		float r = 1.0F, g = 0.58F, b = 0.18F;
		float r2 = 0.45F, g2 = 0.96F, b2 = 1.0F;
		if(stage == 12) { r = 0.30F; g = 1.0F; b = 0.52F; r2 = 0.72F; g2 = 1.0F; b2 = 0.78F; }
		else if(stage == 13) { r = 0.76F; g = 0.38F; b = 1.0F; r2 = 0.95F; g2 = 0.65F; b2 = 1.0F; }
		else if(stage == 14) { r = 1.0F; g = 0.40F; b = 0.22F; r2 = 0.38F; g2 = 0.94F; b2 = 1.0F; }
		else if(stage == 15) { r = 0.68F; g = 0.90F; b = 1.0F; r2 = 1.0F; g2 = 1.0F; b2 = 1.0F; }
		else if(stage >= 16) { r = 0.42F; g = 0.92F; b = 1.0F; r2 = 1.0F; g2 = 0.86F; b2 = 0.42F; }

		float prevLX = OpenGlHelper.lastBrightnessX;
		float prevLY = OpenGlHelper.lastBrightnessY;
		float spin = (orb.ticksExisted + partialTicks) * 18.0F;

		GL11.glPushMatrix();
		GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
		try {
			GL11.glTranslated(x, y, z);
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
			GL11.glDepthMask(false);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);

			// 外层旋转能量壳
			GL11.glPushMatrix();
			GL11.glRotatef(spin, 0.3F, 1.0F, 0.2F);
			drawOctahedron(0.38D, r, g, b, 0.55F);
			GL11.glPopMatrix();

			// 中层反向副色壳
			GL11.glPushMatrix();
			GL11.glRotatef(-spin * 1.4F, 1.0F, 0.4F, 0.5F);
			drawOctahedron(0.26D, r2, g2, b2, 0.78F);
			GL11.glPopMatrix();

			// 白炽内芯
			drawOctahedron(0.15D, 1.0F, 1.0F, 1.0F, 0.95F);
		} finally {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevLX, prevLY);
			GL11.glPopAttrib();
			GL11.glPopMatrix();
		}
	}

	private static void drawOctahedron(double s, float r, float g, float b, float a) {
		Tessellator t = Tessellator.instance;
		GL11.glColor4f(r, g, b, a);
		t.startDrawing(GL11.GL_TRIANGLES);
		// 上半球 4 面
		t.addVertex(0, s, 0); t.addVertex(s, 0, 0); t.addVertex(0, 0, s);
		t.addVertex(0, s, 0); t.addVertex(0, 0, s); t.addVertex(-s, 0, 0);
		t.addVertex(0, s, 0); t.addVertex(-s, 0, 0); t.addVertex(0, 0, -s);
		t.addVertex(0, s, 0); t.addVertex(0, 0, -s); t.addVertex(s, 0, 0);
		// 下半球 4 面
		t.addVertex(0, -s, 0); t.addVertex(0, 0, s); t.addVertex(s, 0, 0);
		t.addVertex(0, -s, 0); t.addVertex(-s, 0, 0); t.addVertex(0, 0, s);
		t.addVertex(0, -s, 0); t.addVertex(0, 0, -s); t.addVertex(-s, 0, 0);
		t.addVertex(0, -s, 0); t.addVertex(s, 0, 0); t.addVertex(0, 0, -s);
		t.draw();
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return null;
	}
}
