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
 * 英雄剑月牙穿透剑波 / 英雄圣斩渲染器（无光影依赖，纯 GL 叠加双层发光弧刃）。
 */
@SideOnly(Side.CLIENT)
public class RenderHeroSlashWave extends Render {

	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
		if(!(entity instanceof EntityHeroSlashWave)) return;
		EntityHeroSlashWave wave = (EntityHeroSlashWave) entity;

		int stage = wave.getStage();
		float hw = wave.getHalfWidth();
		boolean sanctum = wave.isSanctum();

		float r1, g1, b1, r2, g2, b2;
		switch(stage) {
			case 12: r1 = 0.25F; g1 = 0.96F; b1 = 0.48F; r2 = 0.78F; g2 = 1.00F; b2 = 0.84F; break; // 增殖翠绿
			case 13: r1 = 0.72F; g1 = 0.34F; b1 = 1.00F; r2 = 0.94F; g2 = 0.76F; b2 = 1.00F; break; // 异晶紫辉
			case 14: r1 = 1.00F; g1 = 0.36F; b1 = 0.20F; r2 = 0.36F; g2 = 0.94F; b2 = 1.00F; break; // 对撞炽橙+电青
			case 15: r1 = 0.56F; g1 = 0.86F; b1 = 1.00F; r2 = 0.96F; g2 = 0.98F; b2 = 1.00F; break; // 凝核银蓝
			default: r1 = 0.38F; g1 = 0.92F; b1 = 1.00F; r2 = 1.00F; g2 = 0.86F; b2 = 0.42F; break; // 16 阶英雄钢剑：冰青+鎏金
		}

		float age = wave.ticksExisted + partialTicks;
		float fade = Math.max(0.15F, 1.0F - age / 24.0F);

		float prevLX = OpenGlHelper.lastBrightnessX;
		float prevLY = OpenGlHelper.lastBrightnessY;

		GL11.glPushMatrix();
		GL11.glTranslated(x, y, z);
		GL11.glRotatef(180.0F - wave.rotationYaw, 0.0F, 1.0F, 0.0F);
		GL11.glRotatef(-wave.rotationPitch, 1.0F, 0.0F, 0.0F);
		GL11.glRotatef(wave.getRoll(), 0.0F, 0.0F, 1.0F);

		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glDepthMask(false);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);

		// 外层宽光晕弧刃
		drawCrescent(hw * 1.15F, sanctum ? 1.15F : 0.78F, sanctum ? 0.24F : 0.16F, r1, g1, b1, 0.55F * fade);
		// 核心白炽锋刃
		drawCrescent(hw * 0.96F, sanctum ? 0.56F : 0.38F, sanctum ? 0.10F : 0.06F, r2, g2, b2, 0.92F * fade);

		// 英雄圣斩额外交叉金芒副弧
		if(sanctum) {
			GL11.glPushMatrix();
			GL11.glRotatef(22.0F, 0.0F, 0.0F, 1.0F);
			drawCrescent(hw * 0.82F, 0.42F, 0.08F, r2, g2, b2, 0.70F * fade);
			GL11.glPopMatrix();
		}

		OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevLX, prevLY);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glDepthMask(true);
		GL11.glEnable(GL11.GL_CULL_FACE);
		GL11.glEnable(GL11.GL_LIGHTING);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		GL11.glPopMatrix();
	}

	private void drawCrescent(float halfWidth, float chordDepth, float thickness, float r, float g, float b, float alpha) {
		Tessellator tess = Tessellator.instance;
		int segs = 16;

		// 上下双面厚度月牙（水平面 + 竖直纵脊）
		tess.startDrawing(GL11.GL_QUAD_STRIP);
		for(int i = 0; i <= segs; i++) {
			float t = (float) i / (float) segs; // 0..1
			float u = t * 2.0F - 1.0F;          // -1..1
			float tipFade = 1.0F - u * u;       // 0 at tips, 1 at center
			double px = u * halfWidth;
			double zFront = (1.0D - u * u) * chordDepth;
			double zBack = zFront - chordDepth * (0.55D * tipFade + 0.05D);

			tess.setColorRGBA_F(r, g, b, alpha * tipFade);
			tess.addVertex(px, 0.0D, zFront);
			tess.setColorRGBA_F(r, g, b, 0.05F * alpha * tipFade);
			tess.addVertex(px, 0.0D, zBack);
		}
		tess.draw();

		// 竖直微厚度辉光，防止正平视时纸片化
		tess.startDrawing(GL11.GL_QUAD_STRIP);
		for(int i = 0; i <= segs; i++) {
			float t = (float) i / (float) segs;
			float u = t * 2.0F - 1.0F;
			float tipFade = 1.0F - u * u;
			double px = u * halfWidth;
			double zFront = (1.0D - u * u) * chordDepth;
			double hy = thickness * tipFade;

			tess.setColorRGBA_F(r, g, b, alpha * 0.65F * tipFade);
			tess.addVertex(px, hy, zFront);
			tess.addVertex(px, -hy, zFront);
		}
		tess.draw();
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return null;
	}
}
