package com.makentmgreatagain.herosword;

import org.lwjgl.opengl.GL11;

import com.hbm.render.util.RenderItemStack;
import com.hbm.render.util.RenderMiscEffects;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraftforge.client.IItemRenderer;

/**
 * 英雄剑系列 & 中间剑坯的定制物品渲染器（GUI 物品栏 + 第一人称 + 第三人称）。
 *
 * <ul>
 *   <li>GUI 物品栏：8~16 阶柔和彩色底晕、5~16 阶双层流动扫光、16 阶鎏金冰青微光边框、
 *       8~16 阶底部技能冷却进度条。</li>
 *   <li>第一/第三人称手持动画：
 *     <ul>
 *       <li>随阶位渐进放大剑身比例（1.12× 断剑 → 1.76× 英雄钢剑）。</li>
 *       <li>切枪拔剑顺滑扬锋回正动画（260 ms）。</li>
 *       <li>待机呼吸起伏与高阶悬浮稳态微摆。</li>
 *       <li>左键挥砍加强斜劈甩刃弧度；右键主动技触发突进前刺 / 横扫圣斩动画。</li>
 *       <li>无光影依赖的暗处自发光（Lightmap 240）+ 3D 流动能量扫光。</li>
 *     </ul>
 *   </li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class ItemRendererHeroSword implements IItemRenderer {

	private Item lastEquippedItem;
	private long equipStartMs;

	@Override
	public boolean handleRenderType(ItemStack stack, ItemRenderType type) {
		return type == ItemRenderType.INVENTORY
				|| type == ItemRenderType.EQUIPPED
				|| type == ItemRenderType.EQUIPPED_FIRST_PERSON;
	}

	@Override
	public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper) {
		return false;
	}

	@Override
	public void renderItem(ItemRenderType type, ItemStack item, Object... data) {
		if(item == null || item.getItem() == null) return;

		Item it = item.getItem();
		ItemHeroSword sword = (it instanceof ItemHeroSword) ? (ItemHeroSword) it : null;
		ItemHeroSwordBlank blank = (it instanceof ItemHeroSwordBlank) ? (ItemHeroSwordBlank) it : null;

		float r = sword != null ? sword.glowR : (blank != null ? blank.glowR : 0.7F);
		float g = sword != null ? sword.glowG : (blank != null ? blank.glowG : 0.85F);
		float b = sword != null ? sword.glowB : (blank != null ? blank.glowB : 1.0F);
		float r2 = (sword != null && sword.hasSecondaryColor) ? sword.secR : r;
		float g2 = (sword != null && sword.hasSecondaryColor) ? sword.secG : g;
		float b2 = (sword != null && sword.hasSecondaryColor) ? sword.secB : b;
		float intensity = sword != null ? sword.glowIntensity : (blank != null ? blank.glowIntensity : 0.0F);
		float handScale = sword != null ? sword.handScale : 1.25F;
		int stage = sword != null ? sword.stage : 0;

		long nowMs = Minecraft.getSystemTime();
		float tSec = (nowMs % 60000L) / 1000.0F;

		if(type == ItemRenderType.INVENTORY) {
			renderInventory(item, sword, stage, r, g, b, r2, g2, b2, intensity, tSec);
			return;
		}

		EntityLivingBase holder = (data != null && data.length > 1 && data[1] instanceof EntityLivingBase)
				? (EntityLivingBase) data[1] : null;
		if(holder == null) return;

		IIcon iicon = holder.getItemIcon(item, 0);
		if(iicon == null) return;

		GL11.glPushMatrix();

		if(type == ItemRenderType.EQUIPPED_FIRST_PERSON) {
			applyFirstPersonAnimation(item, holder, stage, handScale, nowMs, tSec);
		} else {
			applyThirdPersonAnimation(item, holder, stage, handScale, tSec);
		}

		// 暗处高阶剑身自发光（无光影依赖）
		float prevLightX = OpenGlHelper.lastBrightnessX;
		float prevLightY = OpenGlHelper.lastBrightnessY;
		if(intensity >= 0.40F) {
			float boost = Math.min(1.0F, (intensity - 0.30F) * 1.4F);
			float lx = prevLightX + (240.0F - prevLightX) * boost;
			float ly = prevLightY + (240.0F - prevLightY) * boost;
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lx, ly);
		}

		Minecraft mc = Minecraft.getMinecraft();
		mc.getTextureManager().bindTexture(mc.getTextureManager().getResourceLocation(item.getItemSpriteNumber()));
		TextureUtil.func_152777_a(false, false, 1.0F);

		Tessellator tess = Tessellator.instance;
		ItemRenderer.renderItemIn2D(tess,
				iicon.getMaxU(), iicon.getMinV(),
				iicon.getMinU(), iicon.getMaxV(),
				iicon.getIconWidth(), iicon.getIconHeight(),
				0.0625F);

		boolean parryActive = (sword != null && holder.worldObj != null && HeroSwordGrowth.isParryActive(item, holder.worldObj));
		boolean heroAwaken = (sword != null && holder.worldObj != null && HeroSwordGrowth.isHeroAwakenedState(item, holder.worldObj));
		boolean tierReady = (sword != null && HeroSwordGrowth.isTierAwakened(HeroSwordGrowth.readSnapshot(item, null), stage));

		if(intensity > 0.05F) {
			float pulse = 0.78F + 0.22F * (float) Math.sin(tSec * (heroAwaken ? 9.0F : (2.6F + stage * 0.12F)));
			float boost = (tierReady ? 1.18F : 0.85F) * (heroAwaken ? 1.45F : 1.0F) * (parryActive ? 1.50F : 1.0F);
			renderGlint3D(tess, 0.0625F, r, g, b, r2, g2, b2, Math.min(1.55F, intensity * pulse * boost));
		}

		if(intensity >= 0.40F) {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevLightX, prevLightY);
		}

		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		GL11.glPopMatrix();
	}

	private void applyFirstPersonAnimation(ItemStack item, EntityLivingBase holder, int stage,
			float handScale, long nowMs, float tSec) {
		Minecraft mc = Minecraft.getMinecraft();

		// 切出剑时的顺滑扬锋回正
		if(holder == mc.thePlayer && item.getItem() != this.lastEquippedItem) {
			this.lastEquippedItem = item.getItem();
			this.equipStartMs = nowMs;
		}
		float drawProgress = Math.min(1.0F, Math.max(0.0F, (nowMs - this.equipStartMs) / 260.0F));
		float drawEase = 1.0F - (1.0F - drawProgress) * (1.0F - drawProgress) * (1.0F - drawProgress);
		float drawOffset = (1.0F - drawEase);

		// 待机自然呼吸与高阶沉稳微扬
		float breathAmp = stage >= 12 ? 0.018F : (stage >= 8 ? 0.012F : 0.006F);
		float breathY = (float) Math.sin(tSec * 2.2F) * breathAmp;
		float breathRoll = (float) Math.cos(tSec * 1.6F) * (stage >= 12 ? 2.4F : 1.1F);

		// 左键挥砍加强弧度
		float swing = holder.swingProgress;
		float swingSin = (float) Math.sin(swing * Math.PI);
		float swingEase = (float) Math.sin(Math.sqrt(swing) * Math.PI);

		// 右键主动技施法动画（突进前刺 / 横扫圣斩）
		float skillProgress = 0.0F;
		int skillKind = ItemHeroSword.SKILL_NONE;
		if(item.hasTagCompound() && holder.worldObj != null) {
			long until = item.getTagCompound().getLong(ItemHeroSword.NBT_SKILL_ANIM_UNTIL);
			long rem = until - holder.worldObj.getTotalWorldTime();
			if(rem > 0L && rem <= 14L) {
				skillProgress = (float) Math.sin((rem / 12.0D) * Math.PI);
				skillKind = item.getTagCompound().getInteger(ItemHeroSword.NBT_SKILL_ANIM_KIND);
			}
		}

		// 第一人称稳定前景定位（全分辨率/4:3/3:2/16:9 均完整在右前景，不偏移出屏、不遮挡准星）
		float fpScale = (stage <= 0) ? 1.35F : (1.24F + (stage - 1) * (0.42F / 15.0F)); // 1.24 .. 1.66

		GL11.glTranslated(0.18D, 0.36D, -0.10D);
		// 略向视野内侧偏转，正面展示剑身金属高光与流光血槽
		GL11.glRotated(-10.0D, 0.0D, 1.0D, 0.0D);

		// 拔剑上扬 + 待机呼吸 + 挥砍前探
		GL11.glTranslated(
				-0.06D * swingEase - (skillKind == ItemHeroSword.SKILL_DASH ? 0.18D * skillProgress : 0.0D),
				breathY - 0.24D * drawOffset + 0.05D * swingSin,
				0.03D * drawOffset - (skillKind == ItemHeroSword.SKILL_DASH ? 0.14D * skillProgress : 0.0D));

		// 拔剑转锋 & 待机微倾
		GL11.glRotated(-22.0D * drawOffset + breathRoll, 0.0D, 0.0D, 1.0D);
		GL11.glRotated(12.0D * drawOffset, 1.0D, 0.0D, 0.0D);

		// 左键挥砍斜劈动感
		if(swing > 0.001F) {
			GL11.glRotated(-24.0D * swingEase, 0.0D, 0.0D, 1.0D);
			GL11.glRotated(14.0D * swingSin, 0.0D, 1.0D, 0.0D);
			GL11.glRotated(-12.0D * swingSin, 1.0D, 0.0D, 0.0D);
		}

		// 9~16 阶瞬时弹反横剑架势
		if(holder.worldObj != null && HeroSwordGrowth.isParryActive(item, holder.worldObj)) {
			GL11.glTranslated(-0.18D, 0.10D, -0.06D);
			GL11.glRotated(62.0D, 0.0D, 0.0D, 1.0D);
			GL11.glRotated(-24.0D, 0.0D, 1.0D, 0.0D);
			GL11.glRotated(16.0D, 1.0D, 0.0D, 0.0D);
		}

		// 右键技能专属剑势
		if(skillProgress > 0.01F) {
			if(skillKind == ItemHeroSword.SKILL_DASH) {
				GL11.glRotated(-38.0D * skillProgress, 0.0D, 0.0D, 1.0D);
				GL11.glRotated(18.0D * skillProgress, 1.0D, 0.0D, 0.0D);
			} else if(skillKind == ItemHeroSword.SKILL_WAVE) {
				GL11.glRotated(-45.0D * skillProgress, 0.0D, 1.0D, 0.0D);
				GL11.glRotated(-26.0D * skillProgress, 0.0D, 0.0D, 1.0D);
			} else if(skillKind == ItemHeroSword.SKILL_SANCTUM) {
				GL11.glRotated(-58.0D * skillProgress, 0.0D, 1.0D, 0.0D);
				GL11.glRotated(-34.0D * skillProgress, 0.0D, 0.0D, 1.0D);
				GL11.glRotated(18.0D * skillProgress, 1.0D, 0.0D, 0.0D);
			}
		}

		GL11.glScaled(fpScale, fpScale, fpScale * 0.55F);
		GL11.glTranslated(-0.35D, -0.35D, 0.0D);
	}

	private void applyThirdPersonAnimation(ItemStack item, EntityLivingBase holder, int stage,
			float handScale, float tSec) {
		float swingSin = (float) Math.sin(holder.swingProgress * Math.PI);
		// 全 16 阶渐进尺寸（1.22 .. 1.80），并严格以红皮剑柄中心 (0.22, 0.22) 锁死在手掌心，杜绝脱手
		float s = (stage <= 0) ? 1.35F : (1.22F + (stage - 1) * (0.58F / 15.0F));

		GL11.glRotated(180.0D, 0.0D, 1.0D, 0.0D);
		GL11.glRotated(-90.0D, 0.0D, 0.0D, 1.0D);
		GL11.glTranslated(0.20D, 0.55D, 0.0D);
		GL11.glRotated(45.0D - swingSin * 24.0D, 0.0D, 0.0D, 1.0D);
		GL11.glRotated(180.0D, 0.0D, 1.0D, 0.0D);
		GL11.glRotated(-45.0D + (stage >= 12 ? (float) Math.sin(tSec * 2.0F) * 1.5F : 0.0F), 0.0D, 0.0D, 1.0D);

		// 锚定手掌中心后缩放，再把贴图剑柄中心 (0.22, 0.22) 精确移回掌心
		GL11.glTranslated(0.74D, 0.74D, 0.0D);
		GL11.glScaled(s, s, s * 0.50F);
		GL11.glTranslated(-0.22D, -0.22D, 0.0D);
	}

	private void renderInventory(ItemStack item, ItemHeroSword sword, int stage,
			float r, float g, float b, float r2, float g2, float b2, float intensity, float tSec) {
		GL11.glPushMatrix();
		RenderHelper.enableGUIStandardItemLighting();

		// 1. 8~16 阶柔和底晕 & 16 阶鎏金外框
		if(stage >= 8) {
			float pulse = 0.75F + 0.25F * (float) Math.sin(tSec * 2.5F);
			float alpha = (0.14F + (stage - 8) * 0.025F) * pulse;
			drawSlotHalo(r, g, b, alpha);
			if(stage == 16) {
				drawSlotRim(r2, g2, b2, 0.42F * pulse);
			}
		}

		// 2. 主图标
		RenderItemStack.renderItemStackNoEffect(0, 0, 0, item);

		// 3. 5~16 阶与炽热剑坯的彩色流动扫光（冷却进度条交由原版 MC 耐久条渲染）
		if(intensity > 0.05F) {
			renderGlintFlat(r, g, b, r2, g2, b2, intensity);
		}

		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		GL11.glPopMatrix();
	}

	private void drawSlotHalo(float r, float g, float b, float alpha) {
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_DEPTH_TEST);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);

		Tessellator tess = Tessellator.instance;
		tess.startDrawing(GL11.GL_TRIANGLE_FAN);
		tess.setColorRGBA_F(r, g, b, alpha);
		tess.addVertex(8.0D, 8.0D, 0.0D);
		tess.setColorRGBA_F(r, g, b, 0.0F);
		int segs = 12;
		for(int i = 0; i <= segs; i++) {
			double ang = (Math.PI * 2.0D * i) / segs;
			tess.addVertex(8.0D + Math.cos(ang) * 7.8D, 8.0D + Math.sin(ang) * 7.8D, 0.0D);
		}
		tess.draw();

		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glEnable(GL11.GL_DEPTH_TEST);
		GL11.glEnable(GL11.GL_LIGHTING);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}

	private void drawSlotRim(float r, float g, float b, float alpha) {
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_DEPTH_TEST);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		GL11.glColor4f(r, g, b, alpha);
		GL11.glLineWidth(1.0F);

		Tessellator tess = Tessellator.instance;
		tess.startDrawing(GL11.GL_LINE_LOOP);
		tess.addVertex(0.5D, 0.5D, 0.0D);
		tess.addVertex(15.5D, 0.5D, 0.0D);
		tess.addVertex(15.5D, 15.5D, 0.0D);
		tess.addVertex(0.5D, 15.5D, 0.0D);
		tess.draw();

		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glEnable(GL11.GL_DEPTH_TEST);
		GL11.glEnable(GL11.GL_LIGHTING);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}

	private void drawCooldownMicroBar(float readyFrac, float r, float g, float b) {
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_DEPTH_TEST);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);

		Tessellator tess = Tessellator.instance;
		// 深色背底
		tess.startDrawingQuads();
		tess.setColorRGBA_F(0.07F, 0.09F, 0.12F, 0.85F);
		tess.addVertex(2.0D, 15.0D, 1.0D);
		tess.addVertex(14.0D, 15.0D, 1.0D);
		tess.addVertex(14.0D, 13.5D, 1.0D);
		tess.addVertex(2.0D, 13.5D, 1.0D);
		tess.draw();

		// 彩色回能进度
		double w = 12.0D * Math.max(0.0D, Math.min(1.0D, readyFrac));
		if(w > 0.2D) {
			tess.startDrawingQuads();
			tess.setColorRGBA_F(r, g, b, 0.95F);
			tess.addVertex(2.0D, 15.0D, 1.5D);
			tess.addVertex(2.0D + w, 15.0D, 1.5D);
			tess.addVertex(2.0D + w, 13.5D, 1.5D);
			tess.addVertex(2.0D, 13.5D, 1.5D);
			tess.draw();
		}

		GL11.glDisable(GL11.GL_BLEND);
		GL11.glEnable(GL11.GL_DEPTH_TEST);
		GL11.glEnable(GL11.GL_LIGHTING);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}

	private void renderGlintFlat(float r, float g, float b, float r2, float g2, float b2, float intensity) {
		Minecraft mc = Minecraft.getMinecraft();
		mc.renderEngine.bindTexture(RenderMiscEffects.glint);

		GL11.glDepthFunc(GL11.GL_EQUAL);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDepthMask(false);
		GL11.glEnable(GL11.GL_ALPHA_TEST);
		GL11.glEnable(GL11.GL_BLEND);

		for(int pass = 0; pass < 2; ++pass) {
			OpenGlHelper.glBlendFunc(772, 1, 0, 0);
			float scaleUV = 0.00390625F;
			float anim = (float) (Minecraft.getSystemTime() % (long) (3000 + pass * 1873))
					/ (3000.0F + (float) (pass * 1873)) * 256.0F;
			float sizeMultU = pass == 1 ? -1.0F : 4.0F;

			float strength = 0.42F * intensity;
			float cr = (pass == 0 ? r : r2) * strength;
			float cg = (pass == 0 ? g : g2) * strength;
			float cb = (pass == 0 ? b : b2) * strength;
			GL11.glColor4f(cr, cg, cb, 1.0F);

			Tessellator tess = Tessellator.instance;
			tess.startDrawingQuads();
			tess.addVertexWithUV(0.0D, 16.0D, 0.0D, (anim + 16.0F * sizeMultU) * scaleUV, 16.0F * scaleUV);
			tess.addVertexWithUV(16.0D, 16.0D, 0.0D, (anim + 16.0F + 16.0F * sizeMultU) * scaleUV, 16.0F * scaleUV);
			tess.addVertexWithUV(16.0D, 0.0D, 0.0D, (anim + 16.0F) * scaleUV, 0.0D);
			tess.addVertexWithUV(0.0D, 0.0D, 0.0D, anim * scaleUV, 0.0D);
			tess.draw();
		}

		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		GL11.glDepthMask(true);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glEnable(GL11.GL_LIGHTING);
		GL11.glDepthFunc(GL11.GL_LEQUAL);
	}

	private void renderGlint3D(Tessellator tess, float depth,
			float r, float g, float b, float r2, float g2, float b2, float intensity) {
		Minecraft mc = Minecraft.getMinecraft();
		mc.renderEngine.bindTexture(RenderMiscEffects.glint);

		GL11.glDepthFunc(GL11.GL_EQUAL);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glBlendFunc(GL11.GL_SRC_COLOR, GL11.GL_ONE);

		float strength = 0.44F * intensity;

		GL11.glMatrixMode(GL11.GL_TEXTURE);

		GL11.glPushMatrix();
		GL11.glColor4f(r * strength, g * strength, b * strength, 1.0F);
		float scale = 0.125F;
		GL11.glScalef(scale, scale, scale);
		float offset = (float) (Minecraft.getSystemTime() % 3000L) / 3000.0F * 8.0F;
		GL11.glTranslatef(offset, 0.0F, 0.0F);
		GL11.glRotatef(-50.0F, 0.0F, 0.0F, 1.0F);
		ItemRenderer.renderItemIn2D(tess, 0.0F, 0.0F, 1.0F, 1.0F, 255, 255, depth);
		GL11.glPopMatrix();

		GL11.glPushMatrix();
		GL11.glColor4f(r2 * strength, g2 * strength, b2 * strength, 1.0F);
		GL11.glScalef(scale, scale, scale);
		offset = (float) (Minecraft.getSystemTime() % 4873L) / 4873.0F * 8.0F;
		GL11.glTranslatef(-offset, 0.0F, 0.0F);
		GL11.glRotatef(10.0F, 0.0F, 0.0F, 1.0F);
		ItemRenderer.renderItemIn2D(tess, 0.0F, 0.0F, 1.0F, 1.0F, 255, 255, depth);
		GL11.glPopMatrix();

		GL11.glMatrixMode(GL11.GL_MODELVIEW);
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glEnable(GL11.GL_LIGHTING);
		GL11.glDepthFunc(GL11.GL_LEQUAL);
	}
}
