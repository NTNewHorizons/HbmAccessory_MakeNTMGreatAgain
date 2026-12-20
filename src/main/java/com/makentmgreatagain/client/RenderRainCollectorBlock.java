package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.hbm.render.block.ct.CTContext;
import com.hbm.render.block.ct.CTContext.CTFace;
import com.hbm.render.block.ct.IBlockCT;
import com.makentmgreatagain.europa.BlockAcidRainCollector;
import com.makentmgreatagain.europa.BlockRainCatchmentMesh;

import cpw.mods.fml.client.registry.ISimpleBlockRenderingHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 酸雨核心集液器与导流集雨网板共用自定义方块渲染器：
 * <ul>
 *   <li>顶面采用 HBM {@link CTContext} 四象限连接纹理（CTM），实现核心与薄板顶面无缝拼接；</li>
 *   <li>其余 5 面走原版 {@link RenderBlocks}，完整保留 3/16 薄板高度、统一四面钢壳与底面 HBM 接口。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class RenderRainCollectorBlock implements ISimpleBlockRenderingHandler {

	private final TopOnlyCTRenderBlocks ctRenderer = new TopOnlyCTRenderBlocks();

	@Override
	public void renderInventoryBlock(Block block, int metadata, int modelId, RenderBlocks renderer) {
		if(block instanceof BlockRainCatchmentMesh) {
			// 直接设置 RenderBlocks 边界居中绘制薄板，不修改方块单例的 minY/maxY
			renderer.setRenderBounds(0.0D, 0.40625D, 0.0D, 1.0D, 0.59375D, 1.0D);
		} else {
			renderer.setRenderBounds(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D);
		}

		Tessellator tess = Tessellator.instance;
		GL11.glRotatef(90.0F, 0.0F, 1.0F, 0.0F);
		GL11.glTranslatef(-0.5F, -0.5F, -0.5F);

		tess.startDrawingQuads();
		tess.setNormal(0.0F, -1.0F, 0.0F);
		renderer.renderFaceYNeg(block, 0.0D, 0.0D, 0.0D, renderer.getBlockIconFromSideAndMetadata(block, 0, metadata));
		tess.draw();

		tess.startDrawingQuads();
		tess.setNormal(0.0F, 1.0F, 0.0F);
		renderer.renderFaceYPos(block, 0.0D, 0.0D, 0.0D, renderer.getBlockIconFromSideAndMetadata(block, 1, metadata));
		tess.draw();

		tess.startDrawingQuads();
		tess.setNormal(0.0F, 0.0F, -1.0F);
		renderer.renderFaceZNeg(block, 0.0D, 0.0D, 0.0D, renderer.getBlockIconFromSideAndMetadata(block, 2, metadata));
		tess.draw();

		tess.startDrawingQuads();
		tess.setNormal(0.0F, 0.0F, 1.0F);
		renderer.renderFaceZPos(block, 0.0D, 0.0D, 0.0D, renderer.getBlockIconFromSideAndMetadata(block, 3, metadata));
		tess.draw();

		tess.startDrawingQuads();
		tess.setNormal(-1.0F, 0.0F, 0.0F);
		renderer.renderFaceXNeg(block, 0.0D, 0.0D, 0.0D, renderer.getBlockIconFromSideAndMetadata(block, 4, metadata));
		tess.draw();

		tess.startDrawingQuads();
		tess.setNormal(1.0F, 0.0F, 0.0F);
		renderer.renderFaceXPos(block, 0.0D, 0.0D, 0.0D, renderer.getBlockIconFromSideAndMetadata(block, 5, metadata));
		tess.draw();

		GL11.glTranslatef(0.5F, 0.5F, 0.5F);
	}

	@Override
	public boolean renderWorldBlock(IBlockAccess world, int x, int y, int z, Block block,
			int modelId, RenderBlocks renderer) {
		ctRenderer.blockAccess = world;
		ctRenderer.overrideBlockTexture = renderer.overrideBlockTexture;
		if(block instanceof BlockRainCatchmentMesh) {
			ctRenderer.setRenderBounds(0.0D, BlockRainCatchmentMesh.MIN_Y, 0.0D, 1.0D, BlockRainCatchmentMesh.MAX_Y, 1.0D);
		} else {
			ctRenderer.setRenderBounds(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D);
		}

		CTContext.loadContext(world, x, y, z, block);
		boolean rendered = ctRenderer.renderStandardBlock(block, x, y, z);
		CTContext.dropContext();
		return rendered;
	}

	@Override
	public boolean shouldRender3DInInventory(int modelId) {
		return true;
	}

	@Override
	public int getRenderId() {
		return BlockAcidRainCollector.renderID;
	}

	/** 仅对顶面启用 HBM 四象限 CTM，其余 5 面保持标准非 CTM 渲染与精准边界高度。 */
	private static final class TopOnlyCTRenderBlocks extends RenderBlocks {

		@Override
		public void renderFaceYPos(Block block, double x, double y, double z, IIcon icon) {
			if(this.hasOverrideBlockTexture() || !(block instanceof IBlockCT) || CTContext.faces == null) {
				super.renderFaceYPos(block, x, y, z, icon);
				return;
			}
			CTFace face = CTContext.faces[ForgeDirection.UP.ordinal()];
			if(face == null) {
				super.renderFaceYPos(block, x, y, z, icon);
				return;
			}
			IIcon itl = face.getTopLeft();
			IIcon itr = face.getTopRight();
			IIcon ibl = face.getBottomLeft();
			IIcon ibr = face.getBottomRight();
			if(itl == null || itr == null || ibl == null || ibr == null) {
				super.renderFaceYPos(block, x, y, z, icon);
				return;
			}

			double topY = y + this.renderMaxY;
			double x0 = x + this.renderMinX;
			double x2 = x + this.renderMaxX;
			double x1 = (x0 + x2) * 0.5D;
			double z0 = z + this.renderMinZ;
			double z2 = z + this.renderMaxZ;
			double z1 = (z0 + z2) * 0.5D;

			// RenderBlocks.renderFaceYPos 顶面 AO 顶点映射：
			// TopLeft=(x2,z2), BottomLeft=(x2,z0), BottomRight=(x0,z0), TopRight=(x0,z2)
			// 按 HBM RenderBlocksCT 顶面顺序：ftl=(x0,z0), ftr=(x2,z0), fbl=(x0,z2), fbr=(x2,z2)
			float rTL = this.colorRedBottomRight,   gTL = this.colorGreenBottomRight,   bTL = this.colorBlueBottomRight;
			float rTR = this.colorRedBottomLeft,    gTR = this.colorGreenBottomLeft,    bTR = this.colorBlueBottomLeft;
			float rBL = this.colorRedTopRight,      gBL = this.colorGreenTopRight,      bBL = this.colorBlueTopRight;
			float rBR = this.colorRedTopLeft,       gBR = this.colorGreenTopLeft,       bBR = this.colorBlueTopLeft;
			int   brTL = this.brightnessBottomRight;
			int   brTR = this.brightnessBottomLeft;
			int   brBL = this.brightnessTopRight;
			int   brBR = this.brightnessTopLeft;

			float rTC = (rTL + rTR) * 0.5F, gTC = (gTL + gTR) * 0.5F, bTC = (bTL + bTR) * 0.5F;
			float rBC = (rBL + rBR) * 0.5F, gBC = (gBL + gBR) * 0.5F, bBC = (bBL + bBR) * 0.5F;
			float rCL = (rTL + rBL) * 0.5F, gCL = (gTL + gBL) * 0.5F, bCL = (bTL + bBL) * 0.5F;
			float rCR = (rTR + rBR) * 0.5F, gCR = (gTR + gBR) * 0.5F, bCR = (bTR + bBR) * 0.5F;
			float rCC = (rTC + rBC) * 0.5F, gCC = (gTC + gBC) * 0.5F, bCC = (bTC + bBC) * 0.5F;

			int brTC = avgBrightness(brTL, brTR);
			int brBC = avgBrightness(brBL, brBR);
			int brCL = avgBrightness(brTL, brBL);
			int brCR = avgBrightness(brTR, brBR);
			int brCC = avgBrightness(brTC, brBC);

			drawTopQuad(x0, z0, x1, z1, topY, itl, rTL, gTL, bTL, brTL, rTC, gTC, bTC, brTC, rCL, gCL, bCL, brCL, rCC, gCC, bCC, brCC);
			drawTopQuad(x1, z0, x2, z1, topY, itr, rTC, gTC, bTC, brTC, rTR, gTR, bTR, brTR, rCC, gCC, bCC, brCC, rCR, gCR, bCR, brCR);
			drawTopQuad(x0, z1, x1, z2, topY, ibl, rCL, gCL, bCL, brCL, rCC, gCC, bCC, brCC, rBL, gBL, bBL, brBL, rBC, gBC, bBC, brBC);
			drawTopQuad(x1, z1, x2, z2, topY, ibr, rCC, gCC, bCC, brCC, rCR, gCR, bCR, brCR, rBC, gBC, bBC, brBC, rBR, gBR, bBR, brBR);
		}

		private void drawTopQuad(
				double xa, double za, double xb, double zb, double y, IIcon icon,
				float rTL, float gTL, float bTL, int brTL,
				float rTR, float gTR, float bTR, int brTR,
				float rBL, float gBL, float bBL, int brBL,
				float rBR, float gBR, float bBR, int brBR) {
			Tessellator tess = Tessellator.instance;
			double minU = icon.getMinU();
			double maxU = icon.getMaxU();
			double minV = icon.getMinV();
			double maxV = icon.getMaxV();

			// 顶面法向 +Y：按 (TR -> TL -> BL -> BR) 逆时针绕序与 RenderBlocksCT 一致
			addVert(tess, xb, y, za, maxU, minV, rTR, gTR, bTR, brTR);
			addVert(tess, xa, y, za, minU, minV, rTL, gTL, bTL, brTL);
			addVert(tess, xa, y, zb, minU, maxV, rBL, gBL, bBL, brBL);
			addVert(tess, xb, y, zb, maxU, maxV, rBR, gBR, bBR, brBR);
		}

		private void addVert(Tessellator tess, double x, double y, double z, double u, double v,
				float r, float g, float b, int brightness) {
			if(this.enableAO) {
				tess.setColorOpaque_F(r, g, b);
				tess.setBrightness(brightness);
			}
			tess.addVertexWithUV(x, y, z, u, v);
		}

		private static int avgBrightness(int a, int b) {
			int skyA = (a >> 16) & 0xFFFF;
			int skyB = (b >> 16) & 0xFFFF;
			int blkA = a & 0xFFFF;
			int blkB = b & 0xFFFF;
			return (((skyA + skyB) >> 1) << 16) | ((blkA + blkB) >> 1);
		}
	}
}
