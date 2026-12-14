package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.europa.entity.EntitySeabedCentipede;
import com.makentmgreatagain.init.ModBlocks;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

/**
 * 「渊底酸蜈」(Abyssal Acid Centipede) 多体节平滑插值渲染器：
 * 逐节按 {@code partialTicks} 插值三维位置、偏航与俯仰，支持垂直爬墙与最大 90° 弯折流畅展现，
 * 并以严格状态隔离通道叠加克制的复眼/毒缝自发光层。
 */
@SideOnly(Side.CLIENT)
public class RenderSeabedCentipede extends Render {

	private static final ResourceLocation TEX_BASE = new ResourceLocation(
			MakeNTMGreatAgain.MODID, "textures/entity/seabed_centipede.png");
	private static final ResourceLocation TEX_GLOW = new ResourceLocation(
			MakeNTMGreatAgain.MODID, "textures/entity/seabed_centipede_glow.png");

	private final ModelSeabedCentipede model = new ModelSeabedCentipede();

	public RenderSeabedCentipede() {
		this.shadowSize = 0.55F;
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return TEX_BASE;
	}

	@Override
	public void doRender(Entity entity, double x, double y, double z, float entityYaw, float partialTicks) {
		if(!(entity instanceof EntitySeabedCentipede)) return;
		EntitySeabedCentipede cent = (EntitySeabedCentipede) entity;

		int segCount = cent.getSegmentCount();
		double ex = cent.lastTickPosX + (cent.posX - cent.lastTickPosX) * partialTicks;
		double ey = cent.lastTickPosY + (cent.posY - cent.lastTickPosY) * partialTicks;
		double ez = cent.lastTickPosZ + (cent.posZ - cent.lastTickPosZ) * partialTicks;

		float walkPhase = cent.prevWalkPhase + (cent.walkPhase - cent.prevWalkPhase) * partialTicks;
		float ageInTicks = cent.ticksExisted + partialTicks;
		boolean biting = cent.isBitingVisual();
		boolean hurt = (cent.hurtTime > 0);
		float scale = 0.0625F;

		// Pass 1: 标准不透明实心几丁质渲染
		this.bindTexture(TEX_BASE);
		GL11.glPushMatrix();
		GL11.glEnable(GL12.GL_RESCALE_NORMAL);
		if(hurt) {
			GL11.glColor4f(1.0F, 0.45F, 0.45F, 1.0F);
		} else {
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		}
		renderAllSegments(cent, segCount, x, y, z, ex, ey, ez, walkPhase, biting, ageInTicks, partialTicks, scale);
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		GL11.glDisable(GL12.GL_RESCALE_NORMAL);
		GL11.glPopMatrix();

		// Pass 2: 严格隔离的自发光复眼与微弱酸腺缝隙层
		if(!cent.isInvisible()) {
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
				float glowIntensity = (!RenderEuropaFish.isCameraInAcidSea(partialTicks) && RenderEuropaFish.isEntityInAcidSea(cent)) ? 0.55F : 1.0F;
				GL11.glColor4f(1.0F, 1.0F, 1.0F, glowIntensity);

				GL11.glPushMatrix();
				renderAllSegments(cent, segCount, x, y, z, ex, ey, ez, walkPhase, biting, ageInTicks, partialTicks, scale);
				GL11.glPopMatrix();
			} finally {
				OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, savedLightX, savedLightY);
				GL11.glPopAttrib();
				this.bindTexture(TEX_BASE);
			}
		}
	}

	@Override
	public void doRenderShadowAndFire(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
		super.doRenderShadowAndFire(entity, x, y, z, yaw, partialTicks);
	}

	private void renderAllSegments(EntitySeabedCentipede cent, int segCount,
			double x, double y, double z, double ex, double ey, double ez,
			float walkPhase, boolean biting, float ageInTicks, float partialTicks, float scale) {
		for(int i = 0; i < segCount; i++) {
			double sx = cent.prevSegX[i] + (cent.segX[i] - cent.prevSegX[i]) * partialTicks;
			double sy = cent.prevSegY[i] + (cent.segY[i] - cent.prevSegY[i]) * partialTicks;
			double sz = cent.prevSegZ[i] + (cent.segZ[i] - cent.prevSegZ[i]) * partialTicks;

			float yaw = cent.prevSegYaw[i] + MathHelper.wrapAngleTo180_float(cent.segYaw[i] - cent.prevSegYaw[i]) * partialTicks;
			float pitch = cent.prevSegPitch[i] + (cent.segPitch[i] - cent.prevSegPitch[i]) * partialTicks;

			GL11.glPushMatrix();
			GL11.glTranslated(x + (sx - ex), y + (sy - ey), z + (sz - ez));
			GL11.glRotatef(180.0F - yaw, 0.0F, 1.0F, 0.0F);
			GL11.glRotatef(-pitch, 1.0F, 0.0F, 0.0F);
			// 转换到 Minecraft ModelRenderer 局部坐标系（-Y 向上，-Z 向前）
			GL11.glScalef(-1.0F, -1.0F, 1.0F);

			if(i == 0) {
				this.model.renderHead(scale, walkPhase, biting, ageInTicks);
			} else if(i == segCount - 1) {
				this.model.renderTail(scale, walkPhase, i, ageInTicks);
			} else {
				this.model.renderBodySegment(scale, walkPhase, i, segCount);
			}
			GL11.glPopMatrix();
		}
	}
}
