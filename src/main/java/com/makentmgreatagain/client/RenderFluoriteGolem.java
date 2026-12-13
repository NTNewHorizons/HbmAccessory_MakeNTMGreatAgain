package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.europa.entity.EntityFluoriteGolem;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

/**
 * 「氟晶石魔」渲染器：灰白石灰钙岩与青绿萤石主通道 + 雾安全青绿荧光自发光通道（休眠微光，觉醒/充能高亮脉动）。
 */
@SideOnly(Side.CLIENT)
public class RenderFluoriteGolem extends RenderLiving {

	private static final ResourceLocation TEX_BASE = new ResourceLocation(
			MakeNTMGreatAgain.MODID, "textures/entity/fluorite_golem.png");
	private static final ResourceLocation TEX_GLOW = new ResourceLocation(
			MakeNTMGreatAgain.MODID, "textures/entity/fluorite_golem_glow.png");

	public RenderFluoriteGolem() {
		super(new ModelFluoriteGolem(), 0.58F);
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return TEX_BASE;
	}

	@Override
	protected void renderModel(EntityLivingBase entity, float limbSwing, float limbSwingAmount, float ageInTicks,
			float netHeadYaw, float headPitch, float scale) {
		super.renderModel(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
		if(entity.isInvisible()) return;

		float glowIntensity = 0.85F;
		if(entity instanceof EntityFluoriteGolem) {
			EntityFluoriteGolem g = (EntityFluoriteGolem) entity;
			if(g.isDormant()) {
				// 休眠伪装态仅露微弱矿脉冷光
				glowIntensity = 0.35F + 0.10F * MathHelper.sin(ageInTicks * 0.06F);
			} else if(g.getChargeTicks() > 0) {
				glowIntensity = 1.0F;
			} else {
				glowIntensity = 0.78F + 0.16F * MathHelper.sin(ageInTicks * 0.14F);
			}
		}

		float savedLightX = OpenGlHelper.lastBrightnessX;
		float savedLightY = OpenGlHelper.lastBrightnessY;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_POLYGON_BIT | GL11.GL_FOG_BIT);
		try {
			this.bindTexture(TEX_GLOW);
			GL11.glFog(GL11.GL_FOG_COLOR, RenderEuropaFlier.BLACK_FOG_COLOR);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
			GL11.glDepthMask(false);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
			GL11.glPolygonOffset(-1.0F, -1.0F);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			GL11.glColor4f(glowIntensity, glowIntensity, glowIntensity, 1.0F);

			this.mainModel.render(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
		} finally {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, savedLightX, savedLightY);
			GL11.glPopAttrib();
			this.bindTexture(TEX_BASE);
		}
	}
}
