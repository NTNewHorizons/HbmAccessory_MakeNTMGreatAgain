package com.makentmgreatagain.forgesword;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;

/**
 * 将架设在 HBM 铁砧顶面的 {@link EntityAnvilSword} 以平放 2D 挤出多层染色形式渲染在铁砧砧面上。
 */
@SideOnly(Side.CLIENT)
public class RenderAnvilSword extends Render {

	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
		if(!(entity instanceof EntityAnvilSword)) return;
		EntityAnvilSword anvilSword = (EntityAnvilSword) entity;
		ItemStack stack = anvilSword.getSwordStack();
		if(stack == null || stack.getItem() == null) return;

		Item item = stack.getItem();
		int facing = anvilSword.getAnvilFacing();
		// HBM NTMAnvil metadata: 2/3 沿东西向，4/5 沿南北向
		float rotY = (facing == 4 || facing == 5) ? 90.0F : 0.0F;

		GL11.glPushMatrix();
		GL11.glTranslated(x, y + 0.03D, z);
		GL11.glRotatef(rotY, 0.0F, 1.0F, 0.0F);
		// 平铺在铁砧顶面，并把 45° 对角线剑身旋转摆正沿砧面长轴放置
		GL11.glRotatef(90.0F, 1.0F, 0.0F, 0.0F);
		GL11.glRotatef(-45.0F, 0.0F, 0.0F, 1.0F);
		GL11.glScalef(1.10F, 1.10F, 1.10F);
		GL11.glTranslatef(-0.5F, -0.5F, 0.0F);

		this.bindTexture(TextureMap.locationItemsTexture);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		GL11.glDepthFunc(GL11.GL_LEQUAL);

		ItemCustomForgeSword forgeSword = (item instanceof ItemCustomForgeSword) ? (ItemCustomForgeSword) item : null;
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

		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glPopMatrix();
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return TextureMap.locationItemsTexture;
	}
}
