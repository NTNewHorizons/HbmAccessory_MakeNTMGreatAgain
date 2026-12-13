package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.makentmgreatagain.europa.BlockLimestoneStalagmite;

import cpw.mods.fml.client.registry.ISimpleBlockRenderingHandler;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;

/**
 * 「石灰石笋」(正立钟乳石) 阶梯锥形 ISBRH 渲染器：
 * <ul>
 *   <li>下段（meta 0/1）：14×14 宽底座 → 11×11 粗岩柱 → 9×9 收腰体，附轻微不对称溶蚀岩肋，直接贴合大面积 HBM 石灰石地表；</li>
 *   <li>上段（meta 2/3）：7×7 锥体 → 5×5 窄笋身 → 3×3 尖顶，呈现清晰的正立钟乳石（石笋）轮廓；</li>
 *   <li>真矿物与石魔拟态渲染通道 100% 完全一致，开采前绝无任何视觉破绽。</li>
 * </ul>
 */
public class RenderLimestoneStalagmite implements ISimpleBlockRenderingHandler {

	@Override
	public void renderInventoryBlock(Block block, int metadata, int modelId, RenderBlocks renderer) {
		Tessellator tess = Tessellator.instance;
		IIcon icon = block.getIcon(0, 0);
		GL11.glTranslatef(-0.5F, -0.5F, -0.5F);

		// 物品栏内渲染缩略完整 4 层正立石笋轮廓
		renderInvBox(block, renderer, tess, icon, 0.125D, 0.0D,    0.125D, 0.875D, 0.25D,  0.875D);
		renderInvBox(block, renderer, tess, icon, 0.21875D, 0.25D, 0.21875D, 0.78125D, 0.53D, 0.78125D);
		renderInvBox(block, renderer, tess, icon, 0.3125D, 0.53D,  0.3125D, 0.6875D, 0.78D, 0.6875D);
		renderInvBox(block, renderer, tess, icon, 0.40625D, 0.78D, 0.40625D, 0.59375D, 1.0D, 0.59375D);

		GL11.glTranslatef(0.5F, 0.5F, 0.5F);
	}

	private static void renderInvBox(Block block, RenderBlocks renderer, Tessellator tess, IIcon icon,
			double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
		renderer.setRenderBounds(minX, minY, minZ, maxX, maxY, maxZ);
		tess.startDrawingQuads();
		tess.setNormal(0.0F, -1.0F, 0.0F); renderer.renderFaceYNeg(block, 0, 0, 0, icon);
		tess.setNormal(0.0F, 1.0F, 0.0F);  renderer.renderFaceYPos(block, 0, 0, 0, icon);
		tess.setNormal(0.0F, 0.0F, -1.0F); renderer.renderFaceZNeg(block, 0, 0, 0, icon);
		tess.setNormal(0.0F, 0.0F, 1.0F);  renderer.renderFaceZPos(block, 0, 0, 0, icon);
		tess.setNormal(-1.0F, 0.0F, 0.0F); renderer.renderFaceXNeg(block, 0, 0, 0, icon);
		tess.setNormal(1.0F, 0.0F, 0.0F);  renderer.renderFaceXPos(block, 0, 0, 0, icon);
		tess.draw();
	}

	@Override
	public boolean renderWorldBlock(IBlockAccess world, int x, int y, int z, Block block, int modelId, RenderBlocks renderer) {
		int meta = world.getBlockMetadata(x, y, z);
		// 基于坐标做确定性微小偏置（±0.03125），让同一片石灰石上的石笋自然错落，真假同样受坐标决定绝无差异
		int hash = (x * 73428767) ^ (z * 912931);
		double ox = (((hash & 3) - 1.5D) * 0.02D);
		double oz = ((((hash >> 2) & 3) - 1.5D) * 0.02D);

		if(BlockLimestoneStalagmite.isTopMeta(meta)) {
			// 上段：从 9x9 无缝收窄至 3x3 尖顶（正立钟乳石/石笋尖峰）
			renderer.setRenderBounds(0.28125D + ox, 0.0D, 0.28125D + oz, 0.71875D + ox, 0.375D, 0.71875D + oz);
			renderer.renderStandardBlock(block, x, y, z);

			renderer.setRenderBounds(0.34375D + ox, 0.375D, 0.34375D + oz, 0.65625D + ox, 0.71875D, 0.65625D + oz);
			renderer.renderStandardBlock(block, x, y, z);

			renderer.setRenderBounds(0.40625D + ox, 0.71875D, 0.40625D + oz, 0.59375D + ox, 0.96875D, 0.59375D + oz);
			renderer.renderStandardBlock(block, x, y, z);
		} else {
			// 下段：宽大贴地石灰石基盘 → 粗壮柱体 → 自然收腰
			renderer.setRenderBounds(0.0625D, 0.0D, 0.0625D, 0.9375D, 0.28125D, 0.9375D);
			renderer.renderStandardBlock(block, x, y, z);

			double midMinX = 0.15625D + ox * 0.5D;
			double midMaxX = 0.84375D + ox * 0.5D;
			double midMinZ = 0.15625D + oz * 0.5D;
			double midMaxZ = 0.84375D + oz * 0.5D;

			// 侧面小副笋/溶蚀岩瘤（严格贴于主柱体外侧，零共面重叠）
			if((hash & 4) != 0) {
				renderer.setRenderBounds(0.0625D, 0.28125D, 0.25D, midMinX, 0.53125D, 0.5625D);
				renderer.renderStandardBlock(block, x, y, z);
			} else {
				renderer.setRenderBounds(midMaxX, 0.28125D, 0.4375D, 0.9375D, 0.53125D, 0.75D);
				renderer.renderStandardBlock(block, x, y, z);
			}

			renderer.setRenderBounds(midMinX, 0.28125D, midMinZ, midMaxX, 0.65625D, midMaxZ);
			renderer.renderStandardBlock(block, x, y, z);

			renderer.setRenderBounds(0.21875D + ox, 0.65625D, 0.21875D + oz,
					0.78125D + ox, 1.0D, 0.78125D + oz);
			renderer.renderStandardBlock(block, x, y, z);
		}

		renderer.setRenderBounds(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D);
		return true;
	}

	@Override
	public boolean shouldRender3DInInventory(int modelId) {
		return true;
	}

	@Override
	public int getRenderId() {
		return BlockLimestoneStalagmite.renderID;
	}
}
