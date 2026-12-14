package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.europa.entity.EntitySilicaWheel;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

/**
 * 「硅晶吞蚀球」渲染器：
 * <ul>
 *   <li>主实体通道为深岩暗硅石与烟石英结晶质感，避免霓虹科幻风；</li>
 *   <li>克制的雾安全矿脉微光通道仅照亮内部晶洞核与岩缝深处（裂壳时明显增强，半血过载时略偏暖琥珀矿热色）；</li>
 *   <li>压电震波爆发时在水下绘制柔和半透明的水压空化扩散波纹。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class RenderSilicaWheel extends RenderLiving {

	private static final ResourceLocation TEX_BASE = new ResourceLocation(
			MakeNTMGreatAgain.MODID, "textures/entity/silica_wheel.png");
	private static final ResourceLocation TEX_GLOW = new ResourceLocation(
			MakeNTMGreatAgain.MODID, "textures/entity/silica_wheel_glow.png");

	public RenderSilicaWheel() {
		super(new ModelSilicaWheel(), 1.35F);
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return TEX_BASE;
	}

	@Override
	public void doRender(EntityLiving entity, double x, double y, double z, float entityYaw, float partialTicks) {
		super.doRender(entity, x, y, z, entityYaw, partialTicks);
		if(entity instanceof EntitySilicaWheel && !entity.isInvisible()) {
			EntitySilicaWheel wheel = (EntitySilicaWheel) entity;
			int shock = wheel.getShockTicks();
			if(shock > 0) {
				renderCavitationWave(wheel, x, y + wheel.height * 0.5D, z, shock, partialTicks);
			}
		}
	}

	@Override
	protected void renderModel(EntityLivingBase entity, float limbSwing, float limbSwingAmount, float ageInTicks,
			float netHeadYaw, float headPitch, float scale) {
		super.renderModel(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
		if(entity.isInvisible()) return;

		// 克制的天然矿脉微光（闭合巡游时低调深沉，裂壳暴露晶核或过载时增强）
		float r = 0.42F;
		float g = 0.58F;
		float b = 0.56F;
		if(entity instanceof EntitySilicaWheel) {
			EntitySilicaWheel w = (EntitySilicaWheel) entity;
			byte st = w.getWheelState();
			boolean overloaded = w.isOverloaded();
			float pulse = 0.88F + 0.12F * MathHelper.sin(ageInTicks * 0.28F);
			if(st == EntitySilicaWheel.STATE_BLOOM) {
				r = overloaded ? 0.96F : 0.78F;
				g = overloaded ? 0.88F : 0.94F;
				b = overloaded ? 0.72F : 0.90F;
			} else if(st == EntitySilicaWheel.STATE_WINDUP) {
				float flash = 0.80F + 0.20F * MathHelper.sin(ageInTicks * 1.4F);
				r = (overloaded ? 0.90F : 0.65F) * flash;
				g = 0.82F * flash;
				b = (overloaded ? 0.64F : 0.80F) * flash;
			} else if(overloaded) {
				r = 0.74F * pulse;
				g = 0.64F * pulse;
				b = 0.50F * pulse;
			} else {
				r = 0.36F * pulse;
				g = 0.52F * pulse;
				b = 0.50F * pulse;
			}
		}

		float savedLightX = OpenGlHelper.lastBrightnessX;
		float savedLightY = OpenGlHelper.lastBrightnessY;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_POLYGON_BIT);
		try {
			this.bindTexture(TEX_GLOW);
			GL11.glEnable(GL11.GL_ALPHA_TEST);
			GL11.glAlphaFunc(GL11.GL_GREATER, 0.05F);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
			GL11.glDepthMask(false);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
			GL11.glPolygonOffset(-1.0F, -1.0F);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			float maxC = Math.max(r, Math.max(g, b));
			if(maxC > 0.01F) {
				GL11.glColor4f(r / maxC, g / maxC, b / maxC, MathHelper.clamp_float(maxC, 0.0F, 1.0F));
			} else {
				GL11.glColor4f(1.0F, 1.0F, 1.0F, 0.0F);
			}

			this.mainModel.render(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
		} finally {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, savedLightX, savedLightY);
			GL11.glPopAttrib();
			this.bindTexture(TEX_BASE);
		}
	}

	/**
	 * 绘制深海晶壳骤合激发的半透明水压空化扩散波（自然水雾青灰，非激光科幻风）。
	 */
	private void renderCavitationWave(EntitySilicaWheel wheel, double cx, double cy, double cz,
			int shockTicks, float partialTicks) {
		float progress = MathHelper.clamp_float((14.0F - shockTicks + partialTicks) / 14.0F, 0.0F, 1.0F);
		float maxR = wheel.isOverloaded() ? 7.0F : 6.2F;
		float outerR = 1.5F + progress * (maxR - 1.5F);
		float ringWidth = 0.95F - 0.45F * progress;
		float innerR = Math.max(0.4F, outerR - ringWidth);
		float alpha = (1.0F - progress) * (1.0F - progress) * 0.42F;
		if(alpha <= 0.01F) return;

		float cr = wheel.isOverloaded() ? 0.82F : 0.68F;
		float cg = wheel.isOverloaded() ? 0.80F : 0.82F;
		float cb = wheel.isOverloaded() ? 0.72F : 0.80F;

		GL11.glPushMatrix();
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
				| GL11.GL_POLYGON_BIT);
		try {
			GL11.glTranslated(cx, cy, cz);
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
			GL11.glDepthMask(false);

			Tessellator tess = Tessellator.instance;
			int segs = 28;

			// 水平空化水压波带
			tess.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for(int i = 0; i <= segs; i++) {
				double a = (i % segs) * (Math.PI * 2.0D / segs);
				double cos = Math.cos(a);
				double sin = Math.sin(a);
				tess.setColorRGBA_F(cr, cg, cb, 0.0F);
				tess.addVertex(cos * innerR, 0.0D, sin * innerR);
				tess.setColorRGBA_F(cr, cg, cb, alpha);
				tess.addVertex(cos * outerR, 0.0D, sin * outerR);
			}
			tess.draw();

			// 柔和球带外缘水幕
			double bandH = 0.48D * (1.0D - progress * 0.55D);
			tess.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for(int i = 0; i <= segs; i++) {
				double a = (i % segs) * (Math.PI * 2.0D / segs);
				double cos = Math.cos(a);
				double sin = Math.sin(a);
				tess.setColorRGBA_F(cr, cg, cb, alpha * 0.75F);
				tess.addVertex(cos * outerR, -bandH, sin * outerR);
				tess.setColorRGBA_F(cr, cg, cb, alpha * 0.75F);
				tess.addVertex(cos * outerR, bandH, sin * outerR);
			}
			tess.draw();
		} finally {
			GL11.glPopAttrib();
			GL11.glPopMatrix();
		}
	}
}
