package com.makentmgreatagain.forgesword;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.client.registry.ISimpleBlockRenderingHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;

/**
 * 1~6 阶锻造砧方块渲染器（仿 MC 原版铁砧的 4 段阶梯造型，贴合 1:1 像素 UV 与原版环境光遮蔽，
 * 材质使用各阶对应的 HBM 风格金属贴图与原版铁砧顶面击打板边框）。
 */
@SideOnly(Side.CLIENT)
public class RenderForgeAnvilBlock implements ISimpleBlockRenderingHandler {

	private final int renderId;

	public RenderForgeAnvilBlock(int renderId) {
		this.renderId = renderId;
	}

	@Override
	public int getRenderId() {
		return this.renderId;
	}

	@Override
	public boolean shouldRender3DInInventory(int modelId) {
		return true;
	}

	@Override
	public boolean renderWorldBlock(IBlockAccess world, int x, int y, int z, Block block, int modelId, RenderBlocks renderer) {
		int meta = world.getBlockMetadata(x, y, z);
		boolean axisX = (meta == 4 || meta == 5);
		IIcon bodyIcon = block.getIcon(0, meta);

		// 1. 底座 (12x4x12 px)
		renderer.setOverrideBlockTexture(bodyIcon);
		renderer.setRenderBounds(0.125D, 0.0D, 0.125D, 0.875D, 0.25D, 0.875D);
		renderer.renderStandardBlock(block, x, y, z);

		// 2. 下台阶 (8x1x10 px 或 10x1x8 px)
		if(axisX) {
			renderer.setRenderBounds(0.1875D, 0.25D, 0.25D, 0.8125D, 0.3125D, 0.75D);
		} else {
			renderer.setRenderBounds(0.25D, 0.25D, 0.1875D, 0.75D, 0.3125D, 0.8125D);
		}
		renderer.renderStandardBlock(block, x, y, z);

		// 3. 砧腰 (4x5x8 px 或 8x5x4 px)
		if(axisX) {
			renderer.setRenderBounds(0.25D, 0.3125D, 0.375D, 0.75D, 0.625D, 0.625D);
		} else {
			renderer.setRenderBounds(0.375D, 0.3125D, 0.25D, 0.625D, 0.625D, 0.75D);
		}
		renderer.renderStandardBlock(block, x, y, z);

		// 4. 砧顶击打主体 (10x6x16 px 或 16x6x10 px)，顶面使用带边框的击打板贴图并按朝向旋转 UV
		renderer.clearOverrideBlockTexture();
		if(axisX) {
			renderer.uvRotateTop = 1;
			renderer.setRenderBounds(0.0D, 0.625D, 0.1875D, 1.0D, 1.0D, 0.8125D);
		} else {
			renderer.uvRotateTop = 0;
			renderer.setRenderBounds(0.1875D, 0.625D, 0.0D, 0.8125D, 1.0D, 1.0D);
		}
		renderer.renderStandardBlock(block, x, y, z);
		renderer.uvRotateTop = 0;

		return true;
	}

	@Override
	public void renderInventoryBlock(Block block, int metadata, int modelId, RenderBlocks renderer) {
		IIcon bodyIcon = block.getIcon(0, metadata);
		IIcon topIcon = block.getIcon(1, metadata);

		GL11.glPushMatrix();
		GL11.glTranslatef(-0.5F, -0.5F, -0.5F);

		// 底座 (12x4x12)
		renderer.setRenderBounds(0.125D, 0.0D, 0.125D, 0.875D, 0.25D, 0.875D);
		drawInvBox(renderer, block, bodyIcon, bodyIcon);

		// 下台阶 (8x1x10)
		renderer.setRenderBounds(0.25D, 0.25D, 0.1875D, 0.75D, 0.3125D, 0.8125D);
		drawInvBox(renderer, block, bodyIcon, bodyIcon);

		// 砧腰 (4x5x8)
		renderer.setRenderBounds(0.375D, 0.3125D, 0.25D, 0.625D, 0.625D, 0.75D);
		drawInvBox(renderer, block, bodyIcon, bodyIcon);

		// 砧顶主体 (10x6x16)
		renderer.setRenderBounds(0.1875D, 0.625D, 0.0D, 0.8125D, 1.0D, 1.0D);
		drawInvBox(renderer, block, bodyIcon, topIcon);

		GL11.glPopMatrix();
	}

	private static void drawInvBox(RenderBlocks renderer, Block block, IIcon sideIcon, IIcon topIcon) {
		Tessellator tess = Tessellator.instance;

		tess.startDrawingQuads();
		tess.setNormal(0.0F, -1.0F, 0.0F);
		renderer.renderFaceYNeg(block, 0.0D, 0.0D, 0.0D, sideIcon);
		tess.draw();

		tess.startDrawingQuads();
		tess.setNormal(0.0F, 1.0F, 0.0F);
		renderer.renderFaceYPos(block, 0.0D, 0.0D, 0.0D, topIcon);
		tess.draw();

		tess.startDrawingQuads();
		tess.setNormal(0.0F, 0.0F, -1.0F);
		renderer.renderFaceZNeg(block, 0.0D, 0.0D, 0.0D, sideIcon);
		tess.draw();

		tess.startDrawingQuads();
		tess.setNormal(0.0F, 0.0F, 1.0F);
		renderer.renderFaceZPos(block, 0.0D, 0.0D, 0.0D, sideIcon);
		tess.draw();

		tess.startDrawingQuads();
		tess.setNormal(-1.0F, 0.0F, 0.0F);
		renderer.renderFaceXNeg(block, 0.0D, 0.0D, 0.0D, sideIcon);
		tess.draw();

		tess.startDrawingQuads();
		tess.setNormal(1.0F, 0.0F, 0.0F);
		renderer.renderFaceXPos(block, 0.0D, 0.0D, 0.0D, sideIcon);
		tess.draw();
	}
}
