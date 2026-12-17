package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.hbm.blocks.BlockDummyable;
import com.hbm.render.item.ItemRenderBase;
import com.hbm.render.tileentity.IItemRendererProvider;
import com.makentmgreatagain.init.ModBlocks;

import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.Item;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.client.IItemRenderer;

/**
 * 余热锅炉（HRSG）渲染器：7 宽 × 11 高 × 20 长。
 *
 * <p>模型原点位于核心格底面中心（朝南基准下 X∈[-3.5,3.5]、Y∈[0,11]、Z∈[-9.5,10.5]），
 * 与 {@link RenderIndustrialGasTurbine} 沿用同一套朝向旋转表：南 0° / 东 90° / 北 180° / 西 270°。</p>
 */
public class RenderHeatRecoverySteamGenerator extends TileEntitySpecialRenderer implements IItemRendererProvider {

	@Override
	public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float interp) {
		GL11.glPushMatrix();
		GL11.glTranslated(x + 0.5D, y, z + 0.5D);
		GL11.glEnable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_CULL_FACE);

		switch(tile.getBlockMetadata() - BlockDummyable.offset) {
		case 2: GL11.glRotatef(180F, 0F, 1F, 0F); break; // 北
		case 3: GL11.glRotatef(0F, 0F, 1F, 0F); break;   // 南
		case 4: GL11.glRotatef(270F, 0F, 1F, 0F); break; // 西
		case 5: GL11.glRotatef(90F, 0F, 1F, 0F); break;  // 东
		}

		renderModel();

		GL11.glEnable(GL11.GL_CULL_FACE);
		GL11.glPopMatrix();
	}

	private void renderModel() {
		GL11.glPushMatrix();
		// hot_gas_boiler.obj 原始坐标为 X∈[-10,10], Y∈[0,11], Z∈[-3.5,3.5]（热端入口在 -X）：
		// 绕 Y 轴旋转 -90° 使热端 -X 转向北面 -Z（冷端 +X 转向南面 +Z），并沿 +Z 平移 0.5 格对齐 20 格偶数长度 Z∈[-9.5,10.5]
		GL11.glTranslated(0.0D, 0.0D, 0.5D);
		GL11.glRotatef(-90F, 0F, 1F, 0F);
		GL11.glEnable(GL11.GL_ALPHA_TEST);
		GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);

		bindTexture(AddonModels.hrsg_tex);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
		AddonModels.heatRecoverySteamGeneratorModel().renderAll();

		GL11.glPopMatrix();
	}

	@Override
	public Item getItemForRenderer() {
		return Item.getItemFromBlock(ModBlocks.heat_recovery_steam_generator);
	}

	@Override
	public IItemRenderer getRenderer() {
		return new ItemRenderBase() {
			@Override
			public void renderInventory() {
				// 7 宽 × 11 高 × 20 长：等轴测投影严格居中至物品栏 (8, 8)（约 13.9×11.8 px）
				GL11.glTranslated(0.0, -0.81, -0.40);
				GL11.glScaled(0.80, 0.80, 0.80);
			}
			@Override
			public void renderNonInv() {
				// 放大掉落物与手持尺寸，按模型 Z 中心 (+0.5) 回中且底部不陷地
				GL11.glScaled(0.30, 0.30, 0.30);
				GL11.glTranslated(0.0, 0.0, -0.5);
			}
			@Override
			public void renderCommon() {
				GL11.glDisable(GL11.GL_CULL_FACE);
				renderModel();
				GL11.glEnable(GL11.GL_CULL_FACE);
			}
		};
	}
}
