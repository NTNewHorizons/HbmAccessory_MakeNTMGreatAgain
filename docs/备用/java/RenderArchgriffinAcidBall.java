package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.makentmgreatagain.europa.entity.EntityArchgriffinAcidBall;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

/**
 * 渊蚀大狮鹫强酸吐息弹渲染器：
 * 飞行时为发光八面体高浓氟酸球，落地后展开为地面沸腾荧光酸雾环。
 */
@SideOnly(Side.CLIENT)
public class RenderArchgriffinAcidBall extends Render {

	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
		boolean puddle = (entity instanceof EntityArchgriffinAcidBall) && ((EntityArchgriffinAcidBall) entity).isPuddleMode();

		GL11.glPushMatrix();
		GL11.glTranslated(x, y, z);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);

		Tessellator t = Tessellator.instance;
		if(puddle) {
			float pulse = 1.0F + 0.08F * (float) Math.sin((entity.ticksExisted + partialTicks) * 0.25D);
			double r = 2.3D * pulse;
			t.startDrawing(GL11.GL_TRIANGLE_FAN);
			t.setColorRGBA_F(0.28F, 0.95F, 0.56F, 0.45F);
			t.addVertex(0.0D, 0.06D, 0.0D);
			t.setColorRGBA_F(0.14F, 0.72F, 0.36F, 0.08F);
			for(int i = 0; i <= 16; i++) {
				double ang = i * Math.PI * 2.0D / 16.0D;
				t.addVertex(Math.cos(ang) * r, 0.06D, Math.sin(ang) * r);
			}
			t.draw();
		} else {
			GL11.glRotatef((entity.ticksExisted + partialTicks) * 18.0F, 0.4F, 1.0F, 0.3F);
			drawOctahedron(t, 0.52D, 0.22F, 0.94F, 0.52F, 0.65F);
			drawOctahedron(t, 0.28D, 0.72F, 1.00F, 0.80F, 0.95F);
		}

		GL11.glDisable(GL11.GL_BLEND);
		GL11.glEnable(GL11.GL_CULL_FACE);
		GL11.glEnable(GL11.GL_LIGHTING);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		GL11.glPopMatrix();
	}

	private static void drawOctahedron(Tessellator t, double s, float r, float g, float b, float a) {
		t.startDrawing(GL11.GL_TRIANGLES);
		t.setColorRGBA_F(r, g, b, a);
		double[][] pts = new double[][] {
			{ s, 0, 0 }, { 0, 0, s }, { -s, 0, 0 }, { 0, 0, -s }
		};
		for(int i = 0; i < 4; i++) {
			double[] p0 = pts[i];
			double[] p1 = pts[(i + 1) & 3];
			t.addVertex(0, s, 0);  t.addVertex(p0[0], p0[1], p0[2]); t.addVertex(p1[0], p1[1], p1[2]);
			t.addVertex(0, -s, 0); t.addVertex(p1[0], p1[1], p1[2]); t.addVertex(p0[0], p0[1], p0[2]);
		}
		t.draw();
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return null;
	}
}
