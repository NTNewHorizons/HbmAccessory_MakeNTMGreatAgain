package com.makentmgreatagain.render.tileentity;

import org.lwjgl.opengl.GL11;

import com.hbm.render.item.ItemRenderBase;
import com.hbm.render.tileentity.IItemRendererProvider;
import com.makentmgreatagain.client.AddonModels;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.tileentity.TileEntitySelectiveIntake;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.Item;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.client.IItemRenderer;

/**
 * 「多用途大气采集机」TESR 与物品栏 3D 渲染器（使用附属独立登记的模型与换色贴图）。
 */
@SideOnly(Side.CLIENT)
public class RenderSelectiveIntake extends TileEntitySpecialRenderer implements IItemRendererProvider {

	@Override
	public void renderTileEntityAt(TileEntity tileEntity, double x, double y, double z, float partialTicks) {
		if(!(tileEntity instanceof TileEntitySelectiveIntake)) return;
		TileEntitySelectiveIntake intake = (TileEntitySelectiveIntake) tileEntity;

		GL11.glPushMatrix();
		GL11.glTranslated(x + 0.5D, y, z + 0.5D);
		GL11.glEnable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_CULL_FACE);

		switch(tileEntity.getBlockMetadata() - 10) {
			case 2: GL11.glRotatef(90.0F, 0.0F, 1.0F, 0.0F); break;
			case 4: GL11.glRotatef(180.0F, 0.0F, 1.0F, 0.0F); break;
			case 3: GL11.glRotatef(270.0F, 0.0F, 1.0F, 0.0F); break;
			case 5: GL11.glRotatef(0.0F, 0.0F, 1.0F, 0.0F); break;
			default: break;
		}

		GL11.glTranslated(-0.5D, 0.0D, 0.5D);

		bindTexture(AddonModels.selective_intake_tex);
		AddonModels.selectiveIntakeModel().renderPart("Base");

		float rot = intake.prevFan + (intake.fan - intake.prevFan) * partialTicks;
		GL11.glPushMatrix();
		GL11.glRotatef(-rot, 0.0F, 1.0F, 0.0F);
		AddonModels.selectiveIntakeModel().renderPart("Fan");
		GL11.glPopMatrix();

		GL11.glEnable(GL11.GL_CULL_FACE);
		GL11.glPopMatrix();
	}

	@Override
	public Item getItemForRenderer() {
		return Item.getItemFromBlock(ModBlocks.machine_selective_intake);
	}

	@Override
	public IItemRenderer getRenderer() {
		return new ItemRenderBase() {
			@Override
			public void renderInventory() {
				GL11.glScaled(5.0D, 5.0D, 5.0D);
			}

			@Override
			public void renderCommon() {
				bindTexture(AddonModels.selective_intake_tex);
				AddonModels.selectiveIntakeModel().renderAll();
			}
		};
	}
}
