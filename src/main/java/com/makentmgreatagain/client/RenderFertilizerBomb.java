package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import com.makentmgreatagain.entity.EntityFertilizerBomb;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;

/**
 * 催熟炸弹渲染器：按物品图标绘制旋转飞出的化肥炸弹。
 */
@SideOnly(Side.CLIENT)
public class RenderFertilizerBomb extends Render {

	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
		if(!(entity instanceof EntityFertilizerBomb)) return;
		ItemStack stack = ((EntityFertilizerBomb) entity).getBombStack();
		if(stack == null || stack.getItem() == null) return;

		Item item = stack.getItem();
		int meta = stack.getItemDamage();
		int passes = item.requiresMultipleRenderPasses() ? item.getRenderPasses(meta) : 1;

		GL11.glPushMatrix();
		GL11.glTranslatef((float) x, (float) y, (float) z);
		GL11.glEnable(GL12.GL_RESCALE_NORMAL);
		GL11.glScalef(0.62F, 0.62F, 0.62F);
		this.bindEntityTexture(entity);

		GL11.glRotatef(180.0F - this.renderManager.playerViewY, 0.0F, 1.0F, 0.0F);
		GL11.glRotatef(-this.renderManager.playerViewX, 1.0F, 0.0F, 0.0F);
		float spin = (entity.ticksExisted + partialTicks) * 28.0F;
		GL11.glRotatef(spin, 0.0F, 0.0F, 1.0F);

		Tessellator tess = Tessellator.instance;
		for(int pass = 0; pass < passes; pass++) {
			IIcon icon = item.getIcon(stack, pass);
			if(icon == null) continue;
			int col = item.getColorFromItemStack(stack, pass);
			float r = ((col >> 16) & 0xFF) / 255.0F;
			float g = ((col >> 8) & 0xFF) / 255.0F;
			float b = (col & 0xFF) / 255.0F;
			GL11.glColor4f(r, g, b, 1.0F);

			float u0 = icon.getMinU();
			float u1 = icon.getMaxU();
			float v0 = icon.getMinV();
			float v1 = icon.getMaxV();
			tess.startDrawingQuads();
			tess.setNormal(0.0F, 1.0F, 0.0F);
			tess.addVertexWithUV(-0.5D, -0.5D, 0.0D, u0, v1);
			tess.addVertexWithUV(0.5D, -0.5D, 0.0D, u1, v1);
			tess.addVertexWithUV(0.5D, 0.5D, 0.0D, u1, v0);
			tess.addVertexWithUV(-0.5D, 0.5D, 0.0D, u0, v0);
			tess.draw();
		}

		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		GL11.glDisable(GL12.GL_RESCALE_NORMAL);
		GL11.glPopMatrix();
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return TextureMap.locationItemsTexture;
	}
}
