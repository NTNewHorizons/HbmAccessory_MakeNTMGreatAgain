package com.makentmgreatagain.europa;

import org.lwjgl.opengl.GL11;

import com.hbm.blocks.ModBlocks;
import com.hbm.blocks.generic.BlockConcreteColoredExt;

import cpw.mods.fml.client.registry.ISimpleBlockRenderingHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;

/**
 * 轨道投放信标 3D 工业渲染器（纯方块 ISBRH，零 TileEntity 开销）：
 * <p>复用 HBM 原生工业钢板、黄黑警示边、火星基地白/灰/橙混凝土与发光信标核心材质，
 * 构造成带钢制底座、警示项圈、白灰装甲机身、顶部橙光航标灯罩与偏置通信天线的航天信标塔。</p>
 */
@SideOnly(Side.CLIENT)
public class RenderOrbitalDropBeacon implements ISimpleBlockRenderingHandler {

	private final int renderId;

	public RenderOrbitalDropBeacon(int renderId) {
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

	private static IIcon steelIcon() {
		if(ModBlocks.deco_steel != null) return ModBlocks.deco_steel.getIcon(0, 0);
		return Blocks.iron_block.getIcon(0, 0);
	}

	private static IIcon hazardIcon() {
		if(ModBlocks.concrete_colored_ext != null) {
			return ModBlocks.concrete_colored_ext.getIcon(2, BlockConcreteColoredExt.EnumConcreteType.HAZARD.ordinal());
		}
		return steelIcon();
	}

	private static IIcon whiteIcon() {
		if(ModBlocks.concrete_colored != null) return ModBlocks.concrete_colored.getIcon(2, 0);
		return Blocks.quartz_block.getIcon(0, 0);
	}

	private static IIcon grayIcon() {
		if(ModBlocks.concrete_colored != null) return ModBlocks.concrete_colored.getIcon(2, 7);
		return steelIcon();
	}

	private static IIcon orangeIcon() {
		if(ModBlocks.concrete_colored != null) return ModBlocks.concrete_colored.getIcon(2, 1);
		return Blocks.glowstone.getIcon(0, 0);
	}

	private static IIcon lampCoreIcon() {
		if(ModBlocks.spotlight_incandescent != null) return ModBlocks.spotlight_incandescent.getIcon(1, 0);
		return Blocks.glowstone.getIcon(0, 0);
	}

	@Override
	public boolean renderWorldBlock(IBlockAccess world, int x, int y, int z, Block block, int modelId, RenderBlocks renderer) {
		IIcon steel = steelIcon();
		IIcon hazard = hazardIcon();
		IIcon white = whiteIcon();
		IIcon gray = grayIcon();
		IIcon orange = orangeIcon();
		IIcon lamp = lampCoreIcon();

		// 1. 重型钢制底盘 (14×2×14 px)
		renderPartWorld(renderer, block, x, y, z, steel, 0.0625D, 0.0D, 0.0625D, 0.9375D, 0.125D, 0.9375D);

		// 2. 黄黑警示项圈 (12×1.5×12 px)
		renderPartWorld(renderer, block, x, y, z, hazard, 0.125D, 0.125D, 0.125D, 0.875D, 0.21875D, 0.875D);

		// 3. 火星基地白色装甲核心机身 (10×5.5×10 px)
		renderPartWorld(renderer, block, x, y, z, white, 0.1875D, 0.21875D, 0.1875D, 0.8125D, 0.5625D, 0.8125D);

		// 4. 四角深灰加固防撞肋柱
		renderPartWorld(renderer, block, x, y, z, gray, 0.15625D, 0.21875D, 0.15625D, 0.28125D, 0.59375D, 0.28125D);
		renderPartWorld(renderer, block, x, y, z, gray, 0.71875D, 0.21875D, 0.15625D, 0.84375D, 0.59375D, 0.28125D);
		renderPartWorld(renderer, block, x, y, z, gray, 0.15625D, 0.21875D, 0.71875D, 0.28125D, 0.59375D, 0.84375D);
		renderPartWorld(renderer, block, x, y, z, gray, 0.71875D, 0.21875D, 0.71875D, 0.84375D, 0.59375D, 0.84375D);

		// 5. 四面机身橙色识别腰带条
		renderPartWorld(renderer, block, x, y, z, orange, 0.28125D, 0.34375D, 0.175D, 0.71875D, 0.4375D, 0.825D);
		renderPartWorld(renderer, block, x, y, z, orange, 0.175D, 0.34375D, 0.28125D, 0.825D, 0.4375D, 0.71875D);

		// 6. 上部钢制发射器法兰底座 (8×1.5×8 px)
		renderPartWorld(renderer, block, x, y, z, steel, 0.25D, 0.5625D, 0.25D, 0.75D, 0.65625D, 0.75D);

		// 7. 中央发光航标灯罩 (5×3×5 px) + 钢制防雨顶帽
		renderPartWorld(renderer, block, x, y, z, lamp, 0.34375D, 0.65625D, 0.34375D, 0.65625D, 0.84375D, 0.65625D);
		renderPartWorld(renderer, block, x, y, z, gray, 0.3125D, 0.84375D, 0.3125D, 0.6875D, 0.90625D, 0.6875D);

		// 8. 东北角偏置通信天线杆 + 水平收发横振子 + 橙色航标尖端
		renderPartWorld(renderer, block, x, y, z, steel, 0.71875D, 0.5625D, 0.21875D, 0.78125D, 0.9375D, 0.28125D);
		renderPartWorld(renderer, block, x, y, z, gray,  0.625D,   0.8125D, 0.234375D, 0.875D,  0.859375D, 0.265625D);
		renderPartWorld(renderer, block, x, y, z, orange, 0.703125D, 0.9375D, 0.203125D, 0.796875D, 1.0D, 0.296875D);

		renderer.clearOverrideBlockTexture();
		return true;
	}

	private static void renderPartWorld(RenderBlocks renderer, Block block, int x, int y, int z, IIcon icon,
			double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
		renderer.setOverrideBlockTexture(icon);
		renderer.setRenderBounds(minX, minY, minZ, maxX, maxY, maxZ);
		renderer.renderStandardBlock(block, x, y, z);
	}

	@Override
	public void renderInventoryBlock(Block block, int metadata, int modelId, RenderBlocks renderer) {
		IIcon steel = steelIcon();
		IIcon hazard = hazardIcon();
		IIcon white = whiteIcon();
		IIcon gray = grayIcon();
		IIcon orange = orangeIcon();
		IIcon lamp = lampCoreIcon();

		GL11.glPushMatrix();
		GL11.glTranslatef(-0.5F, -0.5F, -0.5F);

		drawInvPart(renderer, block, steel,  0.0625D, 0.0D, 0.0625D, 0.9375D, 0.125D, 0.9375D);
		drawInvPart(renderer, block, hazard, 0.125D, 0.125D, 0.125D, 0.875D, 0.21875D, 0.875D);
		drawInvPart(renderer, block, white,  0.1875D, 0.21875D, 0.1875D, 0.8125D, 0.5625D, 0.8125D);

		drawInvPart(renderer, block, gray, 0.15625D, 0.21875D, 0.15625D, 0.28125D, 0.59375D, 0.28125D);
		drawInvPart(renderer, block, gray, 0.71875D, 0.21875D, 0.15625D, 0.84375D, 0.59375D, 0.28125D);
		drawInvPart(renderer, block, gray, 0.15625D, 0.21875D, 0.71875D, 0.28125D, 0.59375D, 0.84375D);
		drawInvPart(renderer, block, gray, 0.71875D, 0.21875D, 0.71875D, 0.84375D, 0.59375D, 0.84375D);

		drawInvPart(renderer, block, orange, 0.28125D, 0.34375D, 0.175D, 0.71875D, 0.4375D, 0.825D);
		drawInvPart(renderer, block, orange, 0.175D, 0.34375D, 0.28125D, 0.825D, 0.4375D, 0.71875D);

		drawInvPart(renderer, block, steel, 0.25D, 0.5625D, 0.25D, 0.75D, 0.65625D, 0.75D);
		drawInvPart(renderer, block, lamp,  0.34375D, 0.65625D, 0.34375D, 0.65625D, 0.84375D, 0.65625D);
		drawInvPart(renderer, block, gray,  0.3125D, 0.84375D, 0.3125D, 0.6875D, 0.90625D, 0.6875D);

		drawInvPart(renderer, block, steel,  0.71875D, 0.5625D, 0.21875D, 0.78125D, 0.9375D, 0.28125D);
		drawInvPart(renderer, block, gray,   0.625D,   0.8125D, 0.234375D, 0.875D,  0.859375D, 0.265625D);
		drawInvPart(renderer, block, orange, 0.703125D, 0.9375D, 0.203125D, 0.796875D, 1.0D, 0.296875D);

		GL11.glPopMatrix();
	}

	private static void drawInvPart(RenderBlocks renderer, Block block, IIcon icon,
			double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
		renderer.setRenderBounds(minX, minY, minZ, maxX, maxY, maxZ);
		Tessellator tess = Tessellator.instance;

		tess.startDrawingQuads();
		tess.setNormal(0.0F, -1.0F, 0.0F);
		renderer.renderFaceYNeg(block, 0.0D, 0.0D, 0.0D, icon);
		tess.draw();

		tess.startDrawingQuads();
		tess.setNormal(0.0F, 1.0F, 0.0F);
		renderer.renderFaceYPos(block, 0.0D, 0.0D, 0.0D, icon);
		tess.draw();

		tess.startDrawingQuads();
		tess.setNormal(0.0F, 0.0F, -1.0F);
		renderer.renderFaceZNeg(block, 0.0D, 0.0D, 0.0D, icon);
		tess.draw();

		tess.startDrawingQuads();
		tess.setNormal(0.0F, 0.0F, 1.0F);
		renderer.renderFaceZPos(block, 0.0D, 0.0D, 0.0D, icon);
		tess.draw();

		tess.startDrawingQuads();
		tess.setNormal(-1.0F, 0.0F, 0.0F);
		renderer.renderFaceXNeg(block, 0.0D, 0.0D, 0.0D, icon);
		tess.draw();

		tess.startDrawingQuads();
		tess.setNormal(1.0F, 0.0F, 0.0F);
		renderer.renderFaceXPos(block, 0.0D, 0.0D, 0.0D, icon);
		tess.draw();
	}
}
