package com.makentmgreatagain.forgesword;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.IItemRenderer;

/**
 * 6 阶锻造砧渲染器（TileEntitySpecialRenderer + IItemRenderer）：
 * 按 {@code anvilTier} 对砧体染色，并在砧顶面 {@code y = 1.0} 处平放渲染 2D 挤出多层剑胚（高温时整体均匀自发光）。
 */
@SideOnly(Side.CLIENT)
public class RenderForgeAnvil extends TileEntitySpecialRenderer implements IItemRenderer {

	private static final ResourceLocation ANVIL_TEX =
			new ResourceLocation("makentmgreatagain", "textures/blocks/forge_anvil.png");

	@Override
	public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partialTicks) {
		if(!(tile instanceof TileEntityForgeAnvil)) return;
		TileEntityForgeAnvil te = (TileEntityForgeAnvil) tile;

		GL11.glPushMatrix();
		GL11.glTranslated(x + 0.5D, y, z + 0.5D);
		float rotY = (te.facing == 4 || te.facing == 5) ? 90.0F : 0.0F;
		GL11.glRotatef(rotY, 0.0F, 1.0F, 0.0F);

		this.bindTexture(ANVIL_TEX);
		renderAnvilGeometry(BlockForgeAnvil.getTierColor(te.anvilTier));

		if(te.mountedSword != null && te.mountedSword.getItem() != null) {
			renderMountedSword(te.mountedSword);
		}

		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		GL11.glPopMatrix();
	}

	private void renderMountedSword(ItemStack stack) {
		Item item = stack.getItem();
		ItemCustomForgeSword forgeSword = (item instanceof ItemCustomForgeSword) ? (ItemCustomForgeSword) item : null;

		Minecraft mc = Minecraft.getMinecraft();
		float heatFrac = (forgeSword != null && mc != null)
				? ItemCustomForgeSword.getHeatFraction(stack, mc.theWorld) : 0.0F;
		float prevLightX = OpenGlHelper.lastBrightnessX;
		float prevLightY = OpenGlHelper.lastBrightnessY;
		boolean boostedLight = heatFrac > 0.05F;

		GL11.glPushMatrix();
		try {
			// 精确贴合砧顶面 y = 1.002D，平放沿砧面长轴摆放（绝不悬空）
			GL11.glTranslated(0.0D, 1.002D, 0.0D);
			GL11.glRotatef(90.0F, 1.0F, 0.0F, 0.0F);
			GL11.glRotatef(-45.0F, 0.0F, 0.0F, 1.0F);
			GL11.glScalef(0.95F, 0.95F, 0.95F);
			GL11.glTranslatef(-0.5F, -0.5F, -0.0225F);

			this.bindTexture(TextureMap.locationItemsTexture);
			if(boostedLight) {
				float boost = heatFrac * 210.0F;
				OpenGlHelper.setLightmapTextureCoords(
						OpenGlHelper.lightmapTexUnit,
						Math.min(240.0F, prevLightX + boost),
						Math.min(240.0F, prevLightY + boost));
			}

			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
			GL11.glDepthFunc(GL11.GL_LEQUAL);

			float[] thicknesses = new float[] { 0.042F, 0.0435F, 0.045F, 0.048F, 0.050F };
			Tessellator tess = Tessellator.instance;
			int passes = item.requiresMultipleRenderPasses() ? item.getRenderPasses(stack.getItemDamage()) : 1;
			for(int pass = 0; pass < passes; pass++) {
				if(forgeSword != null && !forgeSword.isRenderPassActive(stack, pass)) continue;
				IIcon icon = item.getIcon(stack, pass);
				if(icon == null) continue;
				int col = item.getColorFromItemStack(stack, pass);
				float r = ((col >> 16) & 0xFF) / 255.0F;
				float g = ((col >> 8) & 0xFF) / 255.0F;
				float b = (col & 0xFF) / 255.0F;
				GL11.glColor4f(r, g, b, 1.0F);
				float th = (pass < thicknesses.length) ? thicknesses[pass] : 0.045F;
				GL11.glPushMatrix();
				GL11.glTranslatef(0.0F, 0.0F, (th - 0.045F) * 0.5F);
				ItemRenderer.renderItemIn2D(
						tess,
						icon.getMaxU(), icon.getMinV(),
						icon.getMinU(), icon.getMaxV(),
						icon.getIconWidth(), icon.getIconHeight(),
						th);
				GL11.glPopMatrix();
			}
			GL11.glDisable(GL11.GL_BLEND);
		} finally {
			if(boostedLight) {
				OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevLightX, prevLightY);
			}
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
			GL11.glPopMatrix();
		}
	}

	private static void renderAnvilGeometry(int rgb) {
		float r = ((rgb >> 16) & 0xFF) / 255.0F;
		float g = ((rgb >> 8) & 0xFF) / 255.0F;
		float b = (rgb & 0xFF) / 255.0F;
		GL11.glColor4f(r, g, b, 1.0F);

		Tessellator t = Tessellator.instance;
		// 底座 (0.75 x 0.25 x 0.75)
		drawBox(t, -0.375D, 0.0D, -0.375D, 0.375D, 0.25D, 0.375D);
		// 下台阶 (0.50 x 0.0625 x 0.625)
		drawBox(t, -0.25D, 0.25D, -0.3125D, 0.25D, 0.3125D, 0.3125D);
		// 砧腰 (0.25 x 0.3125 x 0.50)
		drawBox(t, -0.125D, 0.3125D, -0.25D, 0.125D, 0.625D, 0.25D);
		// 砧顶主体 (0.625 x 0.375 x 1.00)，顶面精确落在 y = 1.0
		drawBox(t, -0.3125D, 0.625D, -0.50D, 0.3125D, 1.00D, 0.50D);
	}

	private static void drawBox(Tessellator t, double minX, double minY, double minZ,
			double maxX, double maxY, double maxZ) {
		t.startDrawingQuads();
		// Top (+Y)
		t.setNormal(0.0F, 1.0F, 0.0F);
		t.addVertexWithUV(minX, maxY, maxZ, 0.0D, 1.0D);
		t.addVertexWithUV(maxX, maxY, maxZ, 1.0D, 1.0D);
		t.addVertexWithUV(maxX, maxY, minZ, 1.0D, 0.0D);
		t.addVertexWithUV(minX, maxY, minZ, 0.0D, 0.0D);
		// Bottom (-Y)
		t.setNormal(0.0F, -1.0F, 0.0F);
		t.addVertexWithUV(minX, minY, minZ, 0.0D, 0.0D);
		t.addVertexWithUV(maxX, minY, minZ, 1.0D, 0.0D);
		t.addVertexWithUV(maxX, minY, maxZ, 1.0D, 1.0D);
		t.addVertexWithUV(minX, minY, maxZ, 0.0D, 1.0D);
		// North (-Z)
		t.setNormal(0.0F, 0.0F, -1.0F);
		t.addVertexWithUV(minX, minY, minZ, 0.0D, 1.0D);
		t.addVertexWithUV(minX, maxY, minZ, 0.0D, 0.0D);
		t.addVertexWithUV(maxX, maxY, minZ, 1.0D, 0.0D);
		t.addVertexWithUV(maxX, minY, minZ, 1.0D, 1.0D);
		// South (+Z)
		t.setNormal(0.0F, 0.0F, 1.0F);
		t.addVertexWithUV(maxX, minY, maxZ, 0.0D, 1.0D);
		t.addVertexWithUV(maxX, maxY, maxZ, 0.0D, 0.0D);
		t.addVertexWithUV(minX, maxY, maxZ, 1.0D, 0.0D);
		t.addVertexWithUV(minX, minY, maxZ, 1.0D, 1.0D);
		// West (-X)
		t.setNormal(-1.0F, 0.0F, 0.0F);
		t.addVertexWithUV(minX, minY, maxZ, 0.0D, 1.0D);
		t.addVertexWithUV(minX, maxY, maxZ, 0.0D, 0.0D);
		t.addVertexWithUV(minX, maxY, minZ, 1.0D, 0.0D);
		t.addVertexWithUV(minX, minY, minZ, 1.0D, 1.0D);
		// East (+X)
		t.setNormal(1.0F, 0.0F, 0.0F);
		t.addVertexWithUV(maxX, minY, minZ, 0.0D, 1.0D);
		t.addVertexWithUV(maxX, maxY, minZ, 0.0D, 0.0D);
		t.addVertexWithUV(maxX, maxY, maxZ, 1.0D, 0.0D);
		t.addVertexWithUV(maxX, minY, maxZ, 1.0D, 1.0D);
		t.draw();
	}

	@Override
	public boolean handleRenderType(ItemStack item, ItemRenderType type) {
		return true;
	}

	@Override
	public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper) {
		return true;
	}

	@Override
	public void renderItem(ItemRenderType type, ItemStack item, Object... data) {
		int tier = ItemBlockForgeAnvil.getTier(item);
		GL11.glPushMatrix();
		if(type == ItemRenderType.ENTITY) {
			GL11.glTranslated(0.0D, -0.5D, 0.0D);
		} else if(type == ItemRenderType.EQUIPPED || type == ItemRenderType.EQUIPPED_FIRST_PERSON) {
			GL11.glTranslated(0.5D, 0.0D, 0.5D);
		} else if(type == ItemRenderType.INVENTORY) {
			GL11.glTranslated(0.0D, -0.5D, 0.0D);
			GL11.glRotatef(90.0F, 0.0F, 1.0F, 0.0F);
		}
		Minecraft.getMinecraft().getTextureManager().bindTexture(ANVIL_TEX);
		renderAnvilGeometry(BlockForgeAnvil.getTierColor(tier));
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		GL11.glPopMatrix();
	}
}
