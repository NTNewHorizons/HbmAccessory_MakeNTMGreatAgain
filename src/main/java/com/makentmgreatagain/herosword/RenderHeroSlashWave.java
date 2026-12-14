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
 * 英雄剑立体月牙穿透剑波 / 英雄圣斩渲染器（无光影依赖，纯 GL 立体楔形弧刃 + 动态尾焰）。
 *
 * <ul>
 *   <li>局部 {@code +Z} 精确对齐 MC 飞行方向 {@code (-sin(yaw)*cos(pitch), -sin(pitch), cos(yaw)*cos(pitch))}，
 *       月牙凸锋朝前破空、尾焰向后拖曳，彻底修正旧版 180° 倒飞与俯仰反转；</li>
 *   <li>全生命周期平滑曲线（出鞘迅猛展刃 → 破空拉长尾焰 → 末端平滑消散至 alpha=0），配合 {@code partialTicks} 无缝插值；</li>
 *   <li>三层立体几何：宽幅能量气浪尾焰 + 菱形截面双面月牙刃体 + 前缘白炽锐锋，任何视角（含第一人称正后方）均立体饱满不纸片化。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class RenderHeroSlashWave extends Render {

	private static final int ARC_SEGMENTS = 24;

	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
		if(!(entity instanceof EntityHeroSlashWave)) return;
		EntityHeroSlashWave wave = (EntityHeroSlashWave) entity;

		int stage = wave.getStage();
		float hw = wave.getHalfWidth();
		boolean sanctum = wave.isSanctum();

		float age = wave.ticksExisted + partialTicks;
		float maxLife = (float) wave.getMaxLifeTicks();
		float t = age / maxLife;
		if(t < 0.0F) t = 0.0F;
		if(t >= 1.02F) return;
		if(t > 1.0F) t = 1.0F;

		// 1. 生命周期平滑动画曲线：
		//    - 出鞘展刃 (0.00..0.18)：从 0.36x 迅猛弹射展开至 1.02x
		//    - 破空滑斩 (0.18..0.72)：弧宽缓慢扩张 (1.02 -> 1.15)，尾焰拉长
		//    - 末端消散 (0.72..1.00)：平滑淡出至 alpha = 0，零突兀闪灭
		float widthScale;
		float depthScale;
		float alphaCurve;
		if(t < 0.18F) {
			float k = t / 0.18F;
			float easeOut = 1.0F - (1.0F - k) * (1.0F - k) * (1.0F - k);
			widthScale = 0.36F + 0.66F * easeOut;
			depthScale = 0.55F + 0.45F * easeOut;
			alphaCurve = 0.35F + 0.65F * easeOut;
		} else if(t < 0.72F) {
			float k = (t - 0.18F) / 0.54F;
			widthScale = 1.02F + 0.13F * k;
			depthScale = 1.00F + 0.10F * k;
			alphaCurve = 1.0F - 0.10F * k;
		} else {
			float k = (t - 0.72F) / 0.28F;
			float fade = 1.0F - k;
			widthScale = 1.15F + 0.10F * k;
			depthScale = 1.10F - 0.28F * k;
			alphaCurve = 0.90F * fade * fade;
		}
		if(alphaCurve <= 0.01F) return;

		// 轻微高频能量脉动
		float shimmer = 0.94F + 0.06F * (float) Math.sin(age * 1.65F);

		// 2. 分阶主色 / 副色 / 刃芯高亮色（拉开层次，绝不糊成一片白）
		float r1, g1, b1, r2, g2, b2, rCore, gCore, bCore;
		switch(stage) {
			case 12: // 增殖翠绿
				r1 = 0.12F; g1 = 0.78F; b1 = 0.36F;
				r2 = 0.48F; g2 = 1.00F; b2 = 0.68F;
				rCore = 0.92F; gCore = 1.00F; bCore = 0.94F;
				break;
			case 13: // 异晶紫辉
				r1 = 0.52F; g1 = 0.18F; b1 = 0.92F;
				r2 = 0.84F; g2 = 0.54F; b2 = 1.00F;
				rCore = 0.97F; gCore = 0.90F; bCore = 1.00F;
				break;
			case 14: // 对撞炽橙 + 电青
				r1 = 0.96F; g1 = 0.28F; b1 = 0.08F;
				r2 = 0.24F; g2 = 0.88F; b2 = 1.00F;
				rCore = 1.00F; gCore = 0.94F; bCore = 0.82F;
				break;
			case 15: // 凝核冰银蓝
				r1 = 0.24F; g1 = 0.62F; b1 = 0.98F;
				r2 = 0.74F; g2 = 0.92F; b2 = 1.00F;
				rCore = 0.98F; gCore = 0.99F; bCore = 1.00F;
				break;
			default: // 16 阶英雄钢剑：深星青 + 鎏金副弧 + 白炽锐锋
				r1 = 0.16F; g1 = 0.74F; b1 = 0.98F;
				r2 = 1.00F; g2 = 0.80F; b2 = 0.30F;
				rCore = 0.92F; gCore = 0.99F; bCore = 1.00F;
				break;
		}

		float interpYaw = wave.prevRotationYaw + (wave.rotationYaw - wave.prevRotationYaw) * partialTicks;
		float interpPitch = wave.prevRotationPitch + (wave.rotationPitch - wave.prevRotationPitch) * partialTicks;
		// 飞行中伴随极轻微的自然顺势旋刃微倾（+5°），增强斩击动势
		float dynRoll = wave.getRoll() + (wave.getRoll() >= 0.0F ? 5.0F : -5.0F) * t;

		float prevLX = OpenGlHelper.lastBrightnessX;
		float prevLY = OpenGlHelper.lastBrightnessY;

		GL11.glPushMatrix();
		GL11.glTranslated(x, y, z);
		// 精确对齐局部 +Z 到 MC lookVec = (-sin(yaw)*cos(pitch), -sin(pitch), +cos(yaw)*cos(pitch))
		GL11.glRotatef(-interpYaw, 0.0F, 1.0F, 0.0F);
		GL11.glRotatef(interpPitch, 1.0F, 0.0F, 0.0F);
		GL11.glRotatef(dynRoll, 0.0F, 0.0F, 1.0F);

		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glDepthMask(false);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);

		float curHalfW = hw * widthScale;
		float curChord = (sanctum ? 1.35F : 0.95F) * depthScale;
		float curThick = (sanctum ? 0.34F : 0.24F) * (1.0F - 0.35F * t);
		float trailLen = curChord * (sanctum ? 2.25F : 1.75F) * (0.65F + 0.55F * Math.min(1.0F, t * 2.2F));

		// 主立体月牙剑气
		drawSlashBlade3D(curHalfW, curChord, curThick, trailLen,
				r1, g1, b1, r2, g2, b2, rCore, gCore, bCore,
				alphaCurve * shimmer);

		// 16 阶英雄圣斩专属：交错鎏金副弧（立体交叉星芒）
		if(sanctum) {
			GL11.glPushMatrix();
			GL11.glRotatef(44.0F, 0.0F, 0.0F, 1.0F);
			GL11.glTranslated(0.0D, 0.0D, -0.08D);
			drawSlashBlade3D(curHalfW * 0.84F, curChord * 0.82F, curThick * 0.72F, trailLen * 0.78F,
					r2, g2, b2, r2, g2, b2, rCore, gCore, bCore,
					alphaCurve * 0.72F * shimmer);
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

	/**
	 * 绘制 3D 立体楔形月牙剑气：
	 * <ol>
	 *   <li>宽幅破空能量尾焰（主色向后平滑衰减至 0）；</li>
	 *   <li>上下立体菱形斜面刃体（前刃锋 → 隆起上/下脊 → 后缘，任意角度立体可见）；</li>
	 *   <li>前缘白炽锐锋（高亮极细前沿弧线）。</li>
	 * </ol>
	 */
	private void drawSlashBlade3D(float halfWidth, float chordDepth, float thickness, float trailLen,
			float r1, float g1, float b1,
			float r2, float g2, float b2,
			float rCore, float gCore, float bCore,
			float alpha) {
		Tessellator tess = Tessellator.instance;

		// ---- Layer 1: 长拉尾焰气浪（水平扇面 + 立体微倾双翼）----
		float tailA = alpha * 0.42F;
		tess.startDrawing(GL11.GL_QUAD_STRIP);
		for(int i = 0; i <= ARC_SEGMENTS; i++) {
			float u = ((float) i / (float) ARC_SEGMENTS) * 2.0F - 1.0F; // -1..+1
			float env = (1.0F - u * u);
			float tipSoft = (float) Math.pow(Math.max(0.0F, env), 0.75D);
			double px = u * halfWidth * 1.10D;
			double zFront = env * chordDepth * 0.92D;
			double zTail = zFront - trailLen * (0.35D + 0.65D * env);

			tess.setColorRGBA_F(r1, g1, b1, tailA * tipSoft);
			tess.addVertex(px, 0.0D, zFront);
			tess.setColorRGBA_F(r1 * 0.55F, g1 * 0.55F, b1 * 0.55F, 0.0F);
			tess.addVertex(px, 0.0D, zTail);
		}
		tess.draw();

		// ---- Layer 2: 立体双斜面月牙刃体（上半楔面 + 下半楔面，从正后方平视也有强烈立体弧面！）----
		float bodyA = alpha * 0.68F;
		float ridgeA = alpha * 0.50F;
		for(int sign = -1; sign <= 1; sign += 2) {
			// 前斜面：锐利前锋 (y=0, zFront) -> 隆起中脊 (y=±hy, zRidge)
			tess.startDrawing(GL11.GL_QUAD_STRIP);
			for(int i = 0; i <= ARC_SEGMENTS; i++) {
				float u = ((float) i / (float) ARC_SEGMENTS) * 2.0F - 1.0F;
				float env = 1.0F - u * u;
				float sharp = env * (0.45F + 0.55F * env);
				double px = u * halfWidth;
				double zFront = env * chordDepth;
				double zRidge = zFront - chordDepth * (0.36D * env + 0.06D);
				double hy = sign * thickness * sharp;

				tess.setColorRGBA_F(r2, g2, b2, bodyA * env);
				tess.addVertex(px, 0.0D, zFront);
				tess.setColorRGBA_F(r1, g1, b1, ridgeA * env);
				tess.addVertex(px, hy, zRidge);
			}
			tess.draw();

			// 后斜面：隆起中脊 (y=±hy, zRidge) -> 渐隐后刃 (y=0, zBack)
			tess.startDrawing(GL11.GL_QUAD_STRIP);
			for(int i = 0; i <= ARC_SEGMENTS; i++) {
				float u = ((float) i / (float) ARC_SEGMENTS) * 2.0F - 1.0F;
				float env = 1.0F - u * u;
				float sharp = env * (0.45F + 0.55F * env);
				double px = u * halfWidth;
				double zFront = env * chordDepth;
				double zRidge = zFront - chordDepth * (0.36D * env + 0.06D);
				double zBack = zFront - chordDepth * (1.05D * env + 0.10D);
				double hy = sign * thickness * sharp;

				tess.setColorRGBA_F(r1, g1, b1, ridgeA * env);
				tess.addVertex(px, hy, zRidge);
				tess.setColorRGBA_F(r1 * 0.6F, g1 * 0.6F, b1 * 0.6F, 0.0F);
				tess.addVertex(px, 0.0D, zBack);
			}
			tess.draw();
		}

		// ---- Layer 3: 前缘白炽锐锋（清晰勾勒锋利弯月刃口，层次分明不糊白）----
		float edgeA = alpha * 0.92F;
		tess.startDrawing(GL11.GL_QUAD_STRIP);
		for(int i = 0; i <= ARC_SEGMENTS; i++) {
			float u = ((float) i / (float) ARC_SEGMENTS) * 2.0F - 1.0F;
			float env = 1.0F - u * u;
			double px = u * halfWidth * 0.99D;
			double zLead = env * chordDepth * 1.03D;
			double zInner = zLead - chordDepth * (0.20D * env + 0.03D);

			tess.setColorRGBA_F(rCore, gCore, bCore, edgeA * env);
			tess.addVertex(px, 0.0D, zLead);
			tess.setColorRGBA_F(r2, g2, b2, edgeA * 0.15F * env);
			tess.addVertex(px, 0.0D, zInner);
		}
		tess.draw();

		// 前锋竖向微刃辉光，确保完全水平正视时锐锋依旧凌厉清晰
		tess.startDrawing(GL11.GL_QUAD_STRIP);
		for(int i = 0; i <= ARC_SEGMENTS; i++) {
			float u = ((float) i / (float) ARC_SEGMENTS) * 2.0F - 1.0F;
			float env = 1.0F - u * u;
			double px = u * halfWidth * 0.98D;
			double zLead = env * chordDepth * 1.01D;
			double hy = thickness * 0.28D * env;

			tess.setColorRGBA_F(rCore, gCore, bCore, edgeA * 0.72F * env);
			tess.addVertex(px, hy, zLead);
			tess.addVertex(px, -hy, zLead);
		}
		tess.draw();
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return null;
	}
}
