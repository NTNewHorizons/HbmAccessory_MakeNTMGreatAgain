package com.makentmgreatagain.forgesword;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraftforge.client.IItemRenderer;

/**
 * 定制锻造剑手持渲染器：
 * <ul>
 *   <li>沿用 HBM 星辉剑 / 英雄剑同源握持矩阵（第三人称 1.7× 放大、第一人称 1.36×2 放大，手部精准握在剑柄上）；</li>
 *   <li>支持 5 层 2D 挤出染色（托手/把手/剑刃/护手/高温或淬火叠层），通过分层微厚度差彻底消除重叠面 Z-fighting，
 *       并让护手在 3D 视角下自然包覆剑刃与剑柄榫口。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class ItemRendererCustomForgeSword implements IItemRenderer {

	/** 各 Pass 挤出厚度（对称居中展开，护手与流光层略厚 0.003 以物理包覆接缝、零 Z 冲突） */
	private static final float[] PASS_THICKNESS = new float[] {
			0.0605F, // Pass 0: Pommel
			0.0615F, // Pass 1: Grip
			0.0625F, // Pass 2: Blade
			0.0655F, // Pass 3: Guard
			0.0670F  // Pass 4: Hot / Quench overlay
	};

	@Override
	public boolean handleRenderType(ItemStack item, ItemRenderType type) {
		return type == ItemRenderType.EQUIPPED || type == ItemRenderType.EQUIPPED_FIRST_PERSON;
	}

	@Override
	public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper) {
		return false;
	}

	@Override
	public void renderItem(ItemRenderType type, ItemStack item, Object... data) {
		if(item == null || !(item.getItem() instanceof ItemCustomForgeSword)) return;
		ItemCustomForgeSword sword = (item.getItem() instanceof ItemCustomForgeSword) ? (ItemCustomForgeSword) item.getItem() : null;
		if(sword == null) return;

		Minecraft mc = Minecraft.getMinecraft();
		float heatFrac = ItemCustomForgeSword.getHeatFraction(item, mc.theWorld);
		float prevLightX = net.minecraft.client.renderer.OpenGlHelper.lastBrightnessX;
		float prevLightY = net.minecraft.client.renderer.OpenGlHelper.lastBrightnessY;
		boolean boostedLight = heatFrac > 0.05F;

		GL11.glPushMatrix();
		try {
			switch(type) {
			case EQUIPPED_FIRST_PERSON:
				// 与 HBM 星辉剑 / 英雄剑一致的第一人称握持比例与手部位置
				GL11.glRotated(180.0D, 0.0D, 1.0D, 0.0D);
				GL11.glRotated(-90.0D, 0.0D, 0.0D, 1.0D);
				GL11.glTranslated(0.5D, 0.5D, 0.0D);
				GL11.glTranslated(-0.5D, -0.5D, 0.0D);
				GL11.glRotated(180.0D, 0.0D, 1.0D, 0.0D);
				GL11.glRotated(-90.0D, 0.0D, 0.0D, 1.0D);
				GL11.glTranslated(0.5D, 0.5D, 0.0D);
				GL11.glScaled(1.36D * 2.0D, 1.36D * 2.0D, 0.68D * 2.0D);
				GL11.glTranslated(-0.5D, -0.5D, 0.25D);
				break;

			case EQUIPPED:
				// 与 HBM 星辉剑 / 英雄剑一致的第三人称大剑握持比例（手正好握住把手）
				GL11.glRotated(180.0D, 0.0D, 1.0D, 0.0D);
				GL11.glRotated(-90.0D, 0.0D, 0.0D, 1.0D);
				GL11.glTranslated(0.125D, 0.625D, 0.0D);
				GL11.glRotated(45.0D, 0.0D, 0.0D, 1.0D);
				GL11.glRotated(180.0D, 0.0D, 1.0D, 0.0D);
				GL11.glRotated(-45.0D, 0.0D, 0.0D, 1.0D);
				GL11.glScaled(1.7D, 1.7D, 0.85D);
				break;

			default:
				break;
			}

			mc.getTextureManager().bindTexture(
					mc.getTextureManager().getResourceLocation(item.getItemSpriteNumber()));
			TextureUtil.func_152777_a(false, false, 1.0F);

			if(boostedLight) {
				float boost = heatFrac * 210.0F;
				net.minecraft.client.renderer.OpenGlHelper.setLightmapTextureCoords(
						net.minecraft.client.renderer.OpenGlHelper.lightmapTexUnit,
						Math.min(240.0F, prevLightX + boost),
						Math.min(240.0F, prevLightY + boost));
			}

			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
			GL11.glDepthFunc(GL11.GL_LEQUAL);

			Tessellator tess = Tessellator.instance;
			int passes = sword.getRenderPasses(item.getItemDamage());
			for(int pass = 0; pass < passes; pass++) {
				if(!sword.isRenderPassActive(item, pass)) continue;
				IIcon icon = sword.getIcon(item, pass);
				if(icon == null) continue;

				int col = sword.getColorFromItemStack(item, pass);
				float r = ((col >> 16) & 0xFF) / 255.0F;
				float g = ((col >> 8) & 0xFF) / 255.0F;
				float b = (col & 0xFF) / 255.0F;
				GL11.glColor4f(r, g, b, 1.0F);

				float thickness = (pass < PASS_THICKNESS.length) ? PASS_THICKNESS[pass] : 0.0625F;
				float zShift = (thickness - 0.0625F) * 0.5F;

				GL11.glPushMatrix();
				GL11.glTranslatef(0.0F, 0.0F, zShift);
				ItemRenderer.renderItemIn2D(
						tess,
						icon.getMaxU(), icon.getMinV(),
						icon.getMinU(), icon.getMaxV(),
						icon.getIconWidth(), icon.getIconHeight(),
						thickness);
				GL11.glPopMatrix();
			}

			GL11.glDisable(GL11.GL_BLEND);
		} finally {
			if(boostedLight) {
				net.minecraft.client.renderer.OpenGlHelper.setLightmapTextureCoords(
						net.minecraft.client.renderer.OpenGlHelper.lightmapTexUnit,
						prevLightX, prevLightY);
			}
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
			GL11.glPopMatrix();
		}
	}
}
