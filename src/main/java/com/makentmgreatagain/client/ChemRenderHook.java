package com.makentmgreatagain.client;

import java.util.Random;

import org.lwjgl.opengl.GL11;

import com.hbm.entity.projectile.EntityChemical;
import com.makentmgreatagain.hook.ChemthrowerFluidHook;
import com.makentmgreatagain.hook.ChemthrowerFluidHook.IChemFluidHandler;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;

/**
 * 化学喷射器自定义气雾云团的客户端渲染钩子（由 {@code ChemthrowerFluidTransformer} 注入 {@code RenderChemical.renderGasCloud}）。
 */
@SideOnly(Side.CLIENT)
public final class ChemRenderHook {

	private ChemRenderHook() { }

	public static boolean renderCustomGasCloud(Object renderObj, Object chemObj, float interp) {
		if(!(chemObj instanceof EntityChemical)) return false;
		EntityChemical chem = (EntityChemical) chemObj;
		IChemFluidHandler handler = ChemthrowerFluidHook.getHandler(chem.getType());
		if(handler == null) return false;

		double customScale = handler.getCloudScaleOverride(chem);
		int customColor = handler.getCloudColorOverride(chem);
		int customAlpha = handler.getCloudAlphaOverride(chem);
		if(customScale <= 0.0D && customColor < 0 && customAlpha <= 0) {
			return false;
		}

		double exp = (double) (chem.ticksExisted + interp) / (double) Math.max(1, chem.getMaxAge());
		double size = exp * (customScale > 0.0D ? customScale : 10.0D);
		int color = customColor >= 0 ? customColor : chem.getType().getColor();
		int baseAlpha = customAlpha > 0 ? customAlpha : 127;

		GL11.glEnable(GL11.GL_BLEND);
		GL11.glAlphaFunc(GL11.GL_GREATER, 0.0F);
		OpenGlHelper.glBlendFunc(770, 771, 1, 0);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glDepthMask(false);

		Tessellator tess = Tessellator.instance;
		GL11.glRotatef(180.0F - RenderManager.instance.playerViewY, 0.0F, 1.0F, 0.0F);
		GL11.glRotatef(-RenderManager.instance.playerViewX, 1.0F, 0.0F, 0.0F);

		Random rand = new Random(chem.getEntityId());
		int i = rand.nextInt(2);
		int j = rand.nextInt(2);

		tess.startDrawingQuads();
		tess.setNormal(0.0F, 1.0F, 0.0F);
		tess.setColorRGBA_I(color, (int) Math.max(baseAlpha * (1.0D - exp), 0.0D));
		tess.addVertexWithUV(-size, -size, 0.0D, 1 - i, 1 - j);
		tess.addVertexWithUV(size, -size, 0.0D, i, 1 - j);
		tess.addVertexWithUV(size, size, 0.0D, i, j);
		tess.addVertexWithUV(-size, size, 0.0D, 1 - i, j);
		tess.draw();

		GL11.glDepthMask(true);
		GL11.glEnable(GL11.GL_ALPHA_TEST);
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glAlphaFunc(GL11.GL_GEQUAL, 0.1F);
		return true;
	}
}
