package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.lib.Library;
import com.hbm.main.ResourceManager;
import com.hbm.render.util.DiamondPronter;
import com.hbm.render.util.EnumSymbol;
import com.hbm.tileentity.machine.storage.TileEntityBarrel;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;

/**
 * 锆钛合金流体桶 TESR：复用 HBM 原版桶 OBJ 模型与管道连接/NFPA 菱形标志，绑定本附属锆钛贴图。
 */
@SideOnly(Side.CLIENT)
public class RenderZircaloyBarrel extends TileEntitySpecialRenderer {

	public static final ResourceLocation TEXTURE =
			new ResourceLocation("makentmgreatagain", "textures/blocks/barrel_zircaloy_ti.png");

	@Override
	public void renderTileEntityAt(TileEntity te, double x, double y, double z, float interp) {
		if(!(te instanceof TileEntityBarrel)) return;
		TileEntityBarrel barrel = (TileEntityBarrel) te;
		FluidType type = barrel.tank.getTankType();
		if(type == null || type == Fluids.NONE) return;

		GL11.glPushMatrix();
		GL11.glTranslated(x + 0.5D, y + 0.5D, z + 0.5D);
		GL11.glEnable(GL11.GL_LIGHTING);

		int poison = type.poison;
		int flammability = type.flammability;
		int reactivity = type.reactivity;
		EnumSymbol symbol = type.symbol;

		int cx = te.xCoord;
		int cy = te.yCoord;
		int cz = te.zCoord;

		bindTexture(TEXTURE);

		if(Library.canConnectFluid(te.getWorldObj(), cx + 1, cy, cz, Library.POS_X, type)) {
			GL11.glTranslatef(0.0F, -0.5F, 0.0F);
			ResourceManager.barrel.renderPart("Connector");
			GL11.glTranslatef(0.0F, 0.5F, 0.0F);
		}
		if(Library.canConnectFluid(te.getWorldObj(), cx - 1, cy, cz, Library.NEG_X, type)) {
			GL11.glRotatef(180F, 0F, 1F, 0F);
			GL11.glTranslatef(0.0F, -0.5F, 0.0F);
			ResourceManager.barrel.renderPart("Connector");
			GL11.glTranslatef(0.0F, 0.5F, 0.0F);
			GL11.glRotatef(-180F, 0F, 1F, 0F);
		}
		if(Library.canConnectFluid(te.getWorldObj(), cx, cy, cz - 1, Library.NEG_Z, type)) {
			GL11.glRotatef(90F, 0F, 1F, 0F);
			GL11.glTranslatef(0.0F, -0.5F, 0.0F);
			ResourceManager.barrel.renderPart("Connector");
			GL11.glTranslatef(0.0F, 0.5F, 0.0F);
			GL11.glRotatef(-90F, 0F, 1F, 0F);
		}
		if(Library.canConnectFluid(te.getWorldObj(), cx, cy, cz + 1, Library.POS_Z, type)) {
			GL11.glRotatef(-90F, 0F, 1F, 0F);
			GL11.glTranslatef(0.0F, -0.5F, 0.0F);
			ResourceManager.barrel.renderPart("Connector");
			GL11.glTranslatef(0.0F, 0.5F, 0.0F);
			GL11.glRotatef(90F, 0F, 1F, 0F);
		}

		RenderHelper.disableStandardItemLighting();
		for(int j = 0; j < 4; j++) {
			GL11.glPushMatrix();
			GL11.glTranslated(0.4D, 0.30D, -0.24D);
			GL11.glScalef(1.0F, 0.25F, 0.25F);
			DiamondPronter.pront(poison, flammability, reactivity, symbol);
			GL11.glPopMatrix();
			GL11.glRotatef(90F, 0F, 1F, 0F);
		}
		RenderHelper.enableStandardItemLighting();

		GL11.glPopMatrix();
	}
}
