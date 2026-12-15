package com.makentmgreatagain.herosword;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;

/**
 * 16 阶「万剑归宗·英雄剑雨」浮空光剑渲染器：
 * 直接借用 16 阶英雄钢剑（{@code hero_sword_16_hero_steel}）的 32×32 像素图标做自发光 2D 挤出，
 * 环绕列阵时刀尖斜指向前，攒射时刀尖精准朝向飞行方向。
 */
@SideOnly(Side.CLIENT)
public class RenderHeroPhantomSword extends Render {

	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
		if(!(entity instanceof EntityHeroPhantomSword)) return;
		if(HeroSwordItems.hero_sword_16_hero_steel == null) return;
		EntityHeroPhantomSword sw = (EntityHeroPhantomSword) entity;
		IIcon icon = HeroSwordItems.hero_sword_16_hero_steel.getIconFromDamage(0);
		if(icon == null) return;

		float rYaw = sw.prevRotationYaw + (sw.rotationYaw - sw.prevRotationYaw) * partialTicks;
		float rPitch = sw.prevRotationPitch + (sw.rotationPitch - sw.prevRotationPitch) * partialTicks;

		// 环绕态按玩家帧级插值位置直接计算坐标，实现 60/144 FPS 零抖动丝滑环绕
		double rx = x, ry = y, rz = z;
		if(sw.getMode() == EntityHeroPhantomSword.MODE_ORBIT) {
			net.minecraft.entity.player.EntityPlayer owner = sw.resolveOwner();
			if(owner != null) {
				double curEntX = sw.lastTickPosX + (sw.posX - sw.lastTickPosX) * partialTicks;
				double curEntY = sw.lastTickPosY + (sw.posY - sw.lastTickPosY) * partialTicks;
				double curEntZ = sw.lastTickPosZ + (sw.posZ - sw.lastTickPosZ) * partialTicks;
				double ownX = owner.lastTickPosX + (owner.posX - owner.lastTickPosX) * partialTicks;
				double ownY = owner.lastTickPosY + (owner.posY - owner.lastTickPosY) * partialTicks;
				double ownZ = owner.lastTickPosZ + (owner.posZ - owner.lastTickPosZ) * partialTicks;
				double tSmooth = owner.ticksExisted + partialTicks;
				double angle = (sw.getSlotIndex() / 12.0D) * Math.PI * 2.0D + tSmooth * 0.055D;
				double targetX = ownX + Math.cos(angle) * 1.95D;
				double targetY = ownY + 1.35D + Math.sin(angle * 2.0D + tSmooth * 0.10D) * 0.32D;
				double targetZ = ownZ + Math.sin(angle) * 1.95D;
				rx = x + (targetX - curEntX);
				ry = y + (targetY - curEntY);
				rz = z + (targetZ - curEntZ);
				rYaw = owner.prevRotationYaw + (owner.rotationYaw - owner.prevRotationYaw) * partialTicks;
				rPitch = owner.prevRotationPitch + (owner.rotationPitch - owner.prevRotationPitch) * partialTicks;
			}
		}

		float prevLX = OpenGlHelper.lastBrightnessX;
		float prevLY = OpenGlHelper.lastBrightnessY;

		GL11.glPushMatrix();
		GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
		try {
			GL11.glTranslated(rx, ry, rz);
			GL11.glRotatef(-rYaw, 0.0F, 1.0F, 0.0F);
			GL11.glRotatef(rPitch, 1.0F, 0.0F, 0.0F);

			// renderItemIn2D(maxU,minV,minU,maxV) 中剑尖在 (-0.5,+0.5,0)：
			// 先绕 Z 转 +45° 把剑尖对齐到 -X，再绕 Y 转 +90° 使其精确沿 +Z（飞行前方）笔直刺出！
			GL11.glRotatef(90.0F, 0.0F, 1.0F, 0.0F);
			GL11.glRotatef(45.0F, 0.0F, 0.0F, 1.0F);
			float scale = (sw.getMode() == EntityHeroPhantomSword.MODE_LAUNCH) ? 1.35F : 1.15F;
			GL11.glScalef(scale, scale, scale);
			GL11.glTranslatef(-0.5F, -0.5F, 0.025F);

			this.bindTexture(TextureMap.locationItemsTexture);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
			GL11.glDepthMask(false);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);

			// 青金圣光虚影
			GL11.glColor4f(0.60F, 0.96F, 1.00F, 0.85F);
			Tessellator tess = Tessellator.instance;
			ItemRenderer.renderItemIn2D(tess,
					icon.getMaxU(), icon.getMinV(),
					icon.getMinU(), icon.getMaxV(),
					icon.getIconWidth(), icon.getIconHeight(),
					0.05F);

			// 微扩一层淡金外晕
			GL11.glColor4f(1.00F, 0.88F, 0.45F, 0.35F);
			GL11.glScalef(1.08F, 1.08F, 1.08F);
			GL11.glTranslatef(-0.04F, -0.04F, 0.0F);
			ItemRenderer.renderItemIn2D(tess,
					icon.getMaxU(), icon.getMinV(),
					icon.getMinU(), icon.getMaxV(),
					icon.getIconWidth(), icon.getIconHeight(),
					0.05F);
		} finally {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevLX, prevLY);
			GL11.glPopAttrib();
			GL11.glPopMatrix();
		}
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return TextureMap.locationItemsTexture;
	}
}
