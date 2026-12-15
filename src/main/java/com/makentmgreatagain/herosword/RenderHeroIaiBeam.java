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
 * 14 阶+「对撞居合突刺」3D 光束与冲击光环渲染器：
 * 在起点与终点之间渲染十字交叉能量光刃、高亮核心光柱与数道扩散光环，平滑衰减至透明。
 */
@SideOnly(Side.CLIENT)
public class RenderHeroIaiBeam extends Render {

	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
		if(!(entity instanceof EntityHeroIaiBeam)) return;
		EntityHeroIaiBeam beam = (EntityHeroIaiBeam) entity;

		float life = (beam.ticksExisted + partialTicks) / (float) Math.max(1, beam.maxLifeTicks);
		if(life >= 1.0F) return;
		float alpha = (float) Math.pow(1.0F - life, 1.4D);

		double dx = beam.endX - beam.startX;
		double dy = beam.endY - beam.startY;
		double dz = beam.endZ - beam.startZ;
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if(len < 0.2D) return;

		double ux = dx / len, uy = dy / len, uz = dz / len;
		// 构造垂直于光束的两个正交基向量 (p1, p2)
		double rx = (Math.abs(uy) < 0.9D) ? 0.0D : 1.0D;
		double ry = (Math.abs(uy) < 0.9D) ? 1.0D : 0.0D;
		double rz = 0.0D;
		double p1x = uy * rz - uz * ry;
		double p1y = uz * rx - ux * rz;
		double p1z = ux * ry - uy * rx;
		double p1Len = Math.max(1.0E-5D, Math.sqrt(p1x * p1x + p1y * p1y + p1z * p1z));
		p1x /= p1Len; p1y /= p1Len; p1z /= p1Len;

		double p2x = uy * p1z - uz * p1y;
		double p2y = uz * p1x - ux * p1z;
		double p2z = ux * p1y - uy * p1x;

		// 相对渲染原点 (beam.posX/Y/Z 位于中点) 的局部起止点
		double hx = dx * 0.5D, hy = dy * 0.5D, hz = dz * 0.5D;

		float r1 = 1.0F, g1 = 0.42F, b1 = 0.22F;
		float r2 = 0.38F, g2 = 0.94F, b2 = 1.0F;
		if(beam.stage == 15) { r1 = 0.65F; g1 = 0.88F; b1 = 1.0F; r2 = 0.95F; g2 = 0.98F; b2 = 1.0F; }
		else if(beam.stage >= 16) { r1 = 0.42F; g1 = 0.94F; b1 = 1.0F; r2 = 1.0F; g2 = 0.86F; b2 = 0.40F; }

		float prevLX = OpenGlHelper.lastBrightnessX;
		float prevLY = OpenGlHelper.lastBrightnessY;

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

			double baseW = (0.34D + 0.22D * beam.charge) * (0.45D + 0.55D * alpha);
			double coreW = baseW * 0.38D;

			// 1. 外层双十字光刃（主色 + 副色）
			drawCrossRibbon(-hx, -hy, -hz, hx, hy, hz, p1x, p1y, p1z, p2x, p2y, p2z, baseW, r1, g1, b1, alpha * 0.72F);
			drawCrossRibbon(-hx, -hy, -hz, hx, hy, hz,
					(p1x + p2x) * 0.707D, (p1y + p2y) * 0.707D, (p1z + p2z) * 0.707D,
					(p1x - p2x) * 0.707D, (p1y - p2y) * 0.707D, (p1z - p2z) * 0.707D,
					baseW * 0.78D, r2, g2, b2, alpha * 0.65F);

			// 2. 炽白高能芯线
			drawCrossRibbon(-hx, -hy, -hz, hx, hy, hz, p1x, p1y, p1z, p2x, p2y, p2z, coreW, 1.0F, 1.0F, 1.0F, alpha * 0.95F);

			// 3. 沿斩线分布的扩散突破光环（每隔 ~6 格一道）
			int rings = Math.max(2, Math.min(6, (int) (len / 5.5D)));
			for(int k = 0; k < rings; k++) {
				double frac = (k + 0.5D) / (double) rings;
				double cx = -hx + dx * frac;
				double cy = -hy + dy * frac;
				double cz = -hz + dz * frac;
				double rad = (0.45D + 0.40D * beam.charge) + life * 1.45D;
				drawRing(cx, cy, cz, p1x, p1y, p1z, p2x, p2y, p2z, rad, rad * 0.78D, r2, g2, b2, alpha * 0.70F);
			}
		} finally {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevLX, prevLY);
			GL11.glPopAttrib();
			GL11.glPopMatrix();
		}
	}

	private static void drawCrossRibbon(double sx, double sy, double sz, double ex, double ey, double ez,
			double ax, double ay, double az, double bx, double by, double bz,
			double halfW, float r, float g, float b, float a) {
		Tessellator t = Tessellator.instance;
		GL11.glColor4f(r, g, b, a);
		t.startDrawingQuads();
		// 平面 A
		t.addVertex(sx - ax * halfW, sy - ay * halfW, sz - az * halfW);
		t.addVertex(sx + ax * halfW, sy + ay * halfW, sz + az * halfW);
		t.addVertex(ex + ax * halfW, ey + ay * halfW, ez + az * halfW);
		t.addVertex(ex - ax * halfW, ey - ay * halfW, ez - az * halfW);
		// 平面 B
		t.addVertex(sx - bx * halfW, sy - by * halfW, sz - bz * halfW);
		t.addVertex(sx + bx * halfW, sy + by * halfW, sz + bz * halfW);
		t.addVertex(ex + bx * halfW, ey + by * halfW, ez + bz * halfW);
		t.addVertex(ex - bx * halfW, ey - by * halfW, ez - bz * halfW);
		t.draw();
	}

	private static void drawRing(double cx, double cy, double cz,
			double p1x, double p1y, double p1z, double p2x, double p2y, double p2z,
			double rOut, double rIn, float r, float g, float b, float a) {
		Tessellator t = Tessellator.instance;
		GL11.glColor4f(r, g, b, a);
		int segs = 14;
		t.startDrawingQuads();
		for(int i = 0; i < segs; i++) {
			double a0 = (i / (double) segs) * Math.PI * 2.0D;
			double a1 = ((i + 1) / (double) segs) * Math.PI * 2.0D;
			double c0 = Math.cos(a0), s0 = Math.sin(a0);
			double c1 = Math.cos(a1), s1 = Math.sin(a1);
			double d0x = p1x * c0 + p2x * s0, d0y = p1y * c0 + p2y * s0, d0z = p1z * c0 + p2z * s0;
			double d1x = p1x * c1 + p2x * s1, d1y = p1y * c1 + p2y * s1, d1z = p1z * c1 + p2z * s1;
			t.addVertex(cx + d0x * rIn,  cy + d0y * rIn,  cz + d0z * rIn);
			t.addVertex(cx + d0x * rOut, cy + d0y * rOut, cz + d0z * rOut);
			t.addVertex(cx + d1x * rOut, cy + d1y * rOut, cz + d1z * rOut);
			t.addVertex(cx + d1x * rIn,  cy + d1y * rIn,  cz + d1z * rIn);
		}
		t.draw();
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return null;
	}
}
