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
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraftforge.client.IItemRenderer;

/**
 * 英雄剑系列（16 阶 + 7 款剑坯）原版星辉剑（{@code starmetal_sword}）同款 32×32 像素挤出渲染器：
 * <ul>
 *   <li>彻底弃用 3D OBJ 建模，改用 HBM 原版 {@code ItemRenderTransformer} / {@code ItemRendererMeteorSword}
 *       同源的 {@code ItemRenderer.renderItemIn2D} 像素片渲染与握持矩阵，完全融入 Minecraft / HBM 画风；</li>
 *   <li>第一/第三人称严格对齐星辉剑手部坐标与比例（{@code ttp_high={0.125,0.625,0}}、{@code stp={1.7,1.7,0.85}}、
 *       {@code sfp={1.36,1.36,0.68}}），掉落物交由原版 2D 像素渲染；</li>
 *   <li>中高阶与附魔保留克制的阶位彩色流光（{@code renderGlint3D} / {@code renderGlintFlat}）及弹反/技能微倾反馈。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class ItemRendererHeroSword implements IItemRenderer {

	@Override
	public boolean handleRenderType(ItemStack stack, ItemRenderType type) {
		return type != ItemRenderType.ENTITY;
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

		EntityLivingBase holder = (data != null && data.length > 1 && data[1] instanceof EntityLivingBase)
				? (EntityLivingBase) data[1] : null;

		boolean parryActive = (sword != null && holder != null && holder.worldObj != null
				&& HeroSwordGrowth.isParryActive(item, holder.worldObj));
		float iaiCharge = -1.0F;
		if(sword != null && holder instanceof net.minecraft.entity.player.EntityPlayer) {
			net.minecraft.entity.player.EntityPlayer ep = (net.minecraft.entity.player.EntityPlayer) holder;
			if(ep.isUsingItem() && ep.getItemInUse() != null && ep.getItemInUse().getItem() == sword
					&& sword.getSelectedSkill(item) == ItemHeroSword.SKILL_IAI) {
				int used = sword.getMaxItemUseDuration(item) - ep.getItemInUseCount();
				iaiCharge = Math.max(0.0F, Math.min(1.0F, used / (float) ItemHeroSword.IAI_FULL_CHARGE_TICKS));
				intensity = Math.max(intensity, 0.85F + 0.55F * iaiCharge);
			}
		}

		GL11.glPushMatrix();
		try {
			switch(type) {
			case EQUIPPED_FIRST_PERSON:
				// 与 HBM 原版星辉剑（starmetal_sword / ItemRenderTransformer）完全一致的第一人称握持变换
				GL11.glRotated(180.0D, 0.0D, 1.0D, 0.0D);
				GL11.glRotated(-90.0D, 0.0D, 0.0D, 1.0D);
				GL11.glTranslated(0.5D, 0.5D, 0.0D);
				GL11.glTranslated(-0.5D, -0.5D, 0.0D);
				GL11.glRotated(180.0D, 0.0D, 1.0D, 0.0D);
				GL11.glRotated(-90.0D, 0.0D, 0.0D, 1.0D);
				GL11.glTranslated(0.5D, 0.5D, 0.0D);
				GL11.glScaled(1.36D * 2.0D, 1.36D * 2.0D, 0.68D * 2.0D);
				GL11.glTranslated(-0.5D, -0.5D, 0.25D);
				if(iaiCharge >= 0.0F) {
					// 绕剑柄握点 (0.85, 0.15, 0) 做居合蓄力压低与满蓄力微颤，避免剑身翻转倒握
					double jitter = (iaiCharge >= 0.98F) ? (Math.sin(Minecraft.getSystemTime() * 0.09D) * 0.008D) : 0.0D;
					GL11.glTranslated(0.85D, 0.15D, 0.0D);
					GL11.glTranslated(0.03D * iaiCharge + jitter, -0.05D - 0.06D * iaiCharge, 0.0D);
					GL11.glRotated(-6.0D - 10.0D * iaiCharge, 0.0D, 0.0D, 1.0D);
					GL11.glRotated(8.0D * iaiCharge, 0.0D, 1.0D, 0.0D);
					GL11.glTranslated(-0.85D, -0.15D, 0.0D);
				} else if(parryActive) {
					GL11.glTranslated(0.85D, 0.15D, 0.0D);
					GL11.glRotated(-24.0D, 0.0D, 0.0D, 1.0D);
					GL11.glRotated(-18.0D, 0.0D, 1.0D, 0.0D);
					GL11.glTranslated(-0.85D, -0.15D, 0.0D);
				}
				break;

			case EQUIPPED:
				// 与 HBM 原版星辉剑（starmetal_sword / ItemRenderTransformer ttp_high）完全一致的第三人称握持变换
				GL11.glRotated(180.0D, 0.0D, 1.0D, 0.0D);
				GL11.glRotated(-90.0D, 0.0D, 0.0D, 1.0D);
				GL11.glTranslated(0.125D, 0.625D, 0.0D);
				GL11.glRotated(45.0D, 0.0D, 0.0D, 1.0D);
				GL11.glRotated(180.0D, 0.0D, 1.0D, 0.0D);
				GL11.glRotated(-45.0D, 0.0D, 0.0D, 1.0D);
				GL11.glScaled(1.7D, 1.7D, 0.85D);
				if(iaiCharge >= 0.0F) {
					// 绕剑柄握点 (0.85, 0.15, 0) 旋转，确保手部始终紧握剑柄、剑尖朝前横沉蓄势
					double jitter = (iaiCharge >= 0.98F) ? (Math.sin(Minecraft.getSystemTime() * 0.09D) * 0.008D) : 0.0D;
					GL11.glTranslated(0.85D + jitter, 0.15D, 0.0D);
					GL11.glRotated(-8.0D - 14.0D * iaiCharge, 0.0D, 0.0D, 1.0D);
					GL11.glRotated(6.0D + 8.0D * iaiCharge, 0.0D, 1.0D, 0.0D);
					GL11.glTranslated(-0.85D, -0.15D, 0.0D);
				} else if(parryActive) {
					GL11.glTranslated(0.85D, 0.15D, 0.0D);
					GL11.glRotated(-20.0D, 0.0D, 1.0D, 0.0D);
					GL11.glTranslated(-0.85D, -0.15D, 0.0D);
				}
				break;

			case INVENTORY:
				RenderHelper.enableGUIStandardItemLighting();
				break;

			default:
				break;
			}

			if(holder != null) {
				IIcon iicon = holder.getItemIcon(item, 0);
				if(iicon == null) return;

				Minecraft.getMinecraft().getTextureManager().bindTexture(
						Minecraft.getMinecraft().getTextureManager().getResourceLocation(item.getItemSpriteNumber()));
				TextureUtil.func_152777_a(false, false, 1.0F);
				Tessellator tessellator = Tessellator.instance;
				ItemRenderer.renderItemIn2D(tessellator,
						iicon.getMaxU(), iicon.getMinV(), iicon.getMinU(), iicon.getMaxV(),
						iicon.getIconWidth(), iicon.getIconHeight(), 0.0625F);

				if(intensity > 0.05F || item.hasEffect(0)) {
					float eff = Math.max(intensity, item.hasEffect(0) ? 0.55F : 0.0F);
					renderGlint3D(tessellator, 0.0625F, r, g, b, r2, g2, b2, eff);
				}
			} else {
				RenderItemStack.renderItemStackNoEffect(0, 0, 0, item);
				if(intensity > 0.05F || item.hasEffect(0)) {
					float eff = Math.max(intensity, item.hasEffect(0) ? 0.55F : 0.0F);
					renderGlintFlat(r, g, b, r2, g2, b2, eff);
				}
			}
		} finally {
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
			GL11.glPopMatrix();
		}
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

			float strength = 0.22F * intensity;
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

	private void renderGlint3D(Tessellator tessellator, float depth,
			float r, float g, float b, float r2, float g2, float b2, float intensity) {
		Minecraft mc = Minecraft.getMinecraft();
		mc.renderEngine.bindTexture(RenderMiscEffects.glint);

		GL11.glDepthFunc(GL11.GL_EQUAL);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glBlendFunc(GL11.GL_SRC_COLOR, GL11.GL_ONE);

		float strength = 0.22F * intensity;
		GL11.glMatrixMode(GL11.GL_TEXTURE);

		GL11.glPushMatrix();
		GL11.glColor4f(r * strength, g * strength, b * strength, 1.0F);
		float scale = 0.125F;
		GL11.glScalef(scale, scale, scale);
		float offset = (float) (Minecraft.getSystemTime() % 3000L) / 3000.0F * 8.0F;
		GL11.glTranslatef(offset, 0.0F, 0.0F);
		GL11.glRotatef(-50.0F, 0.0F, 0.0F, 1.0F);
		ItemRenderer.renderItemIn2D(tessellator, 0.0F, 0.0F, 1.0F, 1.0F, 255, 255, depth);
		GL11.glPopMatrix();

		GL11.glPushMatrix();
		GL11.glColor4f(r2 * strength, g2 * strength, b2 * strength, 1.0F);
		GL11.glScalef(scale, scale, scale);
		offset = (float) (Minecraft.getSystemTime() % 4873L) / 4873.0F * 8.0F;
		GL11.glTranslatef(-offset, 0.0F, 0.0F);
		GL11.glRotatef(10.0F, 0.0F, 0.0F, 1.0F);
		ItemRenderer.renderItemIn2D(tessellator, 0.0F, 0.0F, 1.0F, 1.0F, 255, 255, depth);
		GL11.glPopMatrix();

		GL11.glMatrixMode(GL11.GL_MODELVIEW);
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glEnable(GL11.GL_LIGHTING);
		GL11.glDepthFunc(GL11.GL_LEQUAL);
	}
}
