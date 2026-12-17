package com.makentmgreatagain.client;

import com.hbm.blocks.generic.BlockNTMGlassPane;
import com.hbm.render.block.ct.CT;
import com.hbm.render.block.ct.IBlockCT;
import com.makentmgreatagain.blocks.BlockErbiumGlassPane;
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
 * 铒玻璃板 CT 连接纹理渲染器：
 * - 复用 HBM 20-分片 {@link CT} 体系，实现与铒玻璃一致的水平/垂直/拐角无缝拼接；
 * - 拐角处内外侧面精确裁剪至中心柱边缘（7/16、9/16），消除 L/T/十字拐角错位缺口与重面闪烁；
 * - 顶/底边条按臂方向正确旋转 UV，使 X 轴与 Z 轴玻璃板的边框纹路完全一致。
 */
@SideOnly(Side.CLIENT)
public class RenderErbiumGlassPaneCT implements ISimpleBlockRenderingHandler {

	public static final int renderID = BlockErbiumGlassPane.PANE_CT_RENDER_ID;

	private static final double MIN_T = 7.0D / 16.0D;
	private static final double MAX_T = 9.0D / 16.0D;

	@Override
	public void renderInventoryBlock(Block block, int metadata, int modelId, RenderBlocks renderer) {
	}

	@Override
	public boolean shouldRender3DInInventory(int modelId) {
		return false;
	}

	@Override
	public int getRenderId() {
		return renderID;
	}

	@Override
	public boolean renderWorldBlock(IBlockAccess world, int x, int y, int z, Block block, int modelId, RenderBlocks renderer) {
		if(!(block instanceof BlockNTMGlassPane) || !(block instanceof IBlockCT)) return false;
		BlockNTMGlassPane pane = (BlockNTMGlassPane) block;
		IBlockCT ct = (IBlockCT) block;

		IIcon[] fragsSouth = ct.getFragments(world, x, y, z, 3);
		IIcon[] fragsNorth = ct.getFragments(world, x, y, z, 2);
		IIcon[] fragsWest = ct.getFragments(world, x, y, z, 4);
		IIcon[] fragsEast = ct.getFragments(world, x, y, z, 5);
		if(fragsSouth == null || fragsSouth.length < 20
				|| fragsNorth == null || fragsNorth.length < 20
				|| fragsWest == null || fragsWest.length < 20
				|| fragsEast == null || fragsEast.length < 20) {
			return renderer.renderBlockStainedGlassPane(pane, x, y, z);
		}

		IIcon edgeIcon = pane.func_150097_e();
		if(edgeIcon == null) edgeIcon = pane.getIcon(0, 0);

		Tessellator t = Tessellator.instance;
		int brightness = pane.getMixedBrightnessForBlock(world, x, y, z);
		t.setBrightness(brightness);
		int tint = pane.colorMultiplier(world, x, y, z);
		float tintR = ((tint >> 16) & 255) / 255.0F;
		float tintG = ((tint >> 8) & 255) / 255.0F;
		float tintB = (tint & 255) / 255.0F;
		t.setColorOpaque_F(tintR, tintG, tintB);

		boolean connN = pane.canPaneConnectTo(world, x, y, z - 1, ForgeDirection.NORTH);
		boolean connS = pane.canPaneConnectTo(world, x, y, z + 1, ForgeDirection.SOUTH);
		boolean connW = pane.canPaneConnectTo(world, x - 1, y, z, ForgeDirection.WEST);
		boolean connE = pane.canPaneConnectTo(world, x + 1, y, z, ForgeDirection.EAST);

		boolean ctN = isCtMatch(ct, world, x, y, z - 1);
		boolean ctS = isCtMatch(ct, world, x, y, z + 1);
		boolean ctW = isCtMatch(ct, world, x - 1, y, z);
		boolean ctE = isCtMatch(ct, world, x + 1, y, z);

		boolean ctUp = isCtMatch(ct, world, x, y + 1, z);
		boolean ctDown = isCtMatch(ct, world, x, y - 1, z);

		boolean anyHoriz = connN || connS || connW || connE;

		// 孤立无水平连接时：渲染 2×2 细中心玻璃柱（或十字）；这里按原版 1.7.10 渲染无重叠十字
		if(!anyHoriz) {
			connN = connS = connW = connE = true;
		}

		// ===== X 轴连接臂（西 -X / 东 +X）=====
		if(connW) {
			double sX1 = connS ? MIN_T : (connE ? 0.5D : MAX_T);
			double nX1 = connN ? MIN_T : (connE ? 0.5D : MAX_T);
			renderXArm(world, ct, x, y, z, fragsSouth, fragsNorth, edgeIcon, true, ctW, ctUp, ctDown,
					0.0D, sX1, 0.0D, nX1, 0.0D, MIN_T, tintR, tintG, tintB);
		}
		if(connE) {
			double sX0 = connS ? MAX_T : (connW ? 0.5D : MIN_T);
			double nX0 = connN ? MAX_T : (connW ? 0.5D : MIN_T);
			renderXArm(world, ct, x, y, z, fragsSouth, fragsNorth, edgeIcon, false, ctE, ctUp, ctDown,
					sX0, 1.0D, nX0, 1.0D, MAX_T, 1.0D, tintR, tintG, tintB);
		}

		// ===== Z 轴连接臂（北 -Z / 南 +Z）=====
		if(connN) {
			double wZ1 = connW ? MIN_T : (connS ? 0.5D : MAX_T);
			double eZ1 = connE ? MIN_T : (connS ? 0.5D : MAX_T);
			renderZArm(world, ct, x, y, z, fragsWest, fragsEast, edgeIcon, true, ctN, ctUp, ctDown,
					0.0D, wZ1, 0.0D, eZ1, 0.0D, MIN_T, tintR, tintG, tintB);
		}
		if(connS) {
			double wZ0 = connW ? MAX_T : (connN ? 0.5D : MIN_T);
			double eZ0 = connE ? MAX_T : (connN ? 0.5D : MIN_T);
			renderZArm(world, ct, x, y, z, fragsWest, fragsEast, edgeIcon, false, ctS, ctUp, ctDown,
					wZ0, 1.0D, eZ0, 1.0D, MAX_T, 1.0D, tintR, tintG, tintB);
		}

		// 单臂端头补封中心立柱裸露端面
		t.setColorOpaque_F(0.75F, 0.75F, 0.75F);
		if(connE && !connW && !connN && !connS) {
			drawSideRimX(t, x + MIN_T, y, z + MIN_T, z + MAX_T, edgeIcon, false);
		} else if(connW && !connE && !connN && !connS) {
			drawSideRimX(t, x + MAX_T, y, z + MIN_T, z + MAX_T, edgeIcon, true);
		} else if(connS && !connN && !connW && !connE) {
			drawSideRimZ(t, x + MIN_T, x + MAX_T, y, z + MIN_T, edgeIcon, false);
		} else if(connN && !connS && !connW && !connE) {
			drawSideRimZ(t, x + MIN_T, x + MAX_T, y, z + MAX_T, edgeIcon, true);
		}

		// 中心柱顶/底封帽（仅画 [MIN_T, MAX_T] × [MIN_T, MAX_T]，与四臂顶底帽零重叠）
		boolean alignCenterAlongX = (connW || connE) && !(connN || connS);
		if(!ctUp) {
			t.setColorOpaque_F(1.0F, 1.0F, 1.0F);
			if(alignCenterAlongX) {
				drawTopBottomCapX(t, x + MIN_T, x + MAX_T, y + 1.0D, z + MIN_T, z + MAX_T, MIN_T, MAX_T, edgeIcon, true);
			} else {
				drawTopBottomCapZ(t, x + MIN_T, x + MAX_T, y + 1.0D, z + MIN_T, z + MAX_T, MIN_T, MAX_T, edgeIcon, true);
			}
		}
		if(!ctDown) {
			t.setColorOpaque_F(0.65F, 0.65F, 0.65F);
			if(alignCenterAlongX) {
				drawTopBottomCapX(t, x + MIN_T, x + MAX_T, y, z + MIN_T, z + MAX_T, MIN_T, MAX_T, edgeIcon, false);
			} else {
				drawTopBottomCapZ(t, x + MIN_T, x + MAX_T, y, z + MIN_T, z + MAX_T, MIN_T, MAX_T, edgeIcon, false);
			}
		}

		return true;
	}

	private static boolean isCtMatch(IBlockCT ct, IBlockAccess world, int x, int y, int z) {
		return ct.canConnect(world, x, y, z, world.getBlock(x, y, z));
	}

	private static void renderXArm(IBlockAccess world, IBlockCT ct, int bx, int by, int bz,
	                               IIcon[] fragsSouth, IIcon[] fragsNorth, IIcon edgeIcon,
	                               boolean isWest, boolean ctHoriz, boolean ctUp, boolean ctDown,
	                               double sX0, double sX1, double nX0, double nX1,
	                               double capX0, double capX1, float tintR, float tintG, float tintB) {
		Tessellator t = Tessellator.instance;
		int hx = isWest ? (bx - 1) : (bx + 1);
		boolean diagUp = ctHoriz && ctUp && isCtMatch(ct, world, hx, by + 1, bz);
		boolean diagDown = ctHoriz && ctDown && isCtMatch(ct, world, hx, by - 1, bz);

		// 南侧面 (+Z 朝向，看过去左=-X、右=+X)
		int southCol = isWest ? CT.l : CT.r;
		IIcon sTop = fragsSouth[pickFrag(ctHoriz, ctUp, diagUp) | CT.t | southCol];
		IIcon sBot = fragsSouth[pickFrag(ctHoriz, ctDown, diagDown) | CT.b | southCol];
		double sU0 = isWest ? clamp01(sX0 * 2.0D) : clamp01((sX0 - 0.5D) * 2.0D);
		double sU1 = isWest ? clamp01(sX1 * 2.0D) : clamp01((sX1 - 0.5D) * 2.0D);
		t.setColorOpaque_F(0.85F * tintR, 0.85F * tintG, 0.85F * tintB);
		drawQuadZ(t, bx + sX0, bx + sX1, by + 0.5D, by + 1.0D, bz + MAX_T, sTop, sU0, sU1, true);
		drawQuadZ(t, bx + sX0, bx + sX1, by,        by + 0.5D, bz + MAX_T, sBot, sU0, sU1, true);

		// 北侧面 (-Z 朝向，看过去左=+X、右=-X)
		int northCol = isWest ? CT.r : CT.l;
		IIcon nTop = fragsNorth[pickFrag(ctHoriz, ctUp, diagUp) | CT.t | northCol];
		IIcon nBot = fragsNorth[pickFrag(ctHoriz, ctDown, diagDown) | CT.b | northCol];
		double nU0 = isWest ? clamp01((0.5D - nX1) * 2.0D) : clamp01((1.0D - nX1) * 2.0D);
		double nU1 = isWest ? clamp01((0.5D - nX0) * 2.0D) : clamp01((1.0D - nX0) * 2.0D);
		drawQuadZ(t, bx + nX0, bx + nX1, by + 0.5D, by + 1.0D, bz + MIN_T, nTop, nU0, nU1, false);
		drawQuadZ(t, bx + nX0, bx + nX1, by,        by + 0.5D, bz + MIN_T, nBot, nU0, nU1, false);

		// 顶/底边条（沿 X 方向旋转 90° 采样，使纹路顺着玻璃板延伸）
		if(!ctUp) {
			t.setColorOpaque_F(1.0F, 1.0F, 1.0F);
			drawTopBottomCapX(t, bx + capX0, bx + capX1, by + 1.0D, bz + MIN_T, bz + MAX_T, capX0, capX1, edgeIcon, true);
		}
		if(!ctDown) {
			t.setColorOpaque_F(0.65F, 0.65F, 0.65F);
			drawTopBottomCapX(t, bx + capX0, bx + capX1, by, bz + MIN_T, bz + MAX_T, capX0, capX1, edgeIcon, false);
		}
		if(!ctHoriz) {
			t.setColorOpaque_F(0.75F, 0.75F, 0.75F);
			drawSideRimX(t, isWest ? bx : (bx + 1.0D), by, bz + MIN_T, bz + MAX_T, edgeIcon, !isWest);
		}
	}

	private static void renderZArm(IBlockAccess world, IBlockCT ct, int bx, int by, int bz,
	                               IIcon[] fragsWest, IIcon[] fragsEast, IIcon edgeIcon,
	                               boolean isNorth, boolean ctHoriz, boolean ctUp, boolean ctDown,
	                               double wZ0, double wZ1, double eZ0, double eZ1,
	                               double capZ0, double capZ1, float tintR, float tintG, float tintB) {
		Tessellator t = Tessellator.instance;
		int hz = isNorth ? (bz - 1) : (bz + 1);
		boolean diagUp = ctHoriz && ctUp && isCtMatch(ct, world, bx, by + 1, hz);
		boolean diagDown = ctHoriz && ctDown && isCtMatch(ct, world, bx, by - 1, hz);

		// 西侧面 (-X 朝向，看过去左=-Z、右=+Z)
		int westCol = isNorth ? CT.l : CT.r;
		IIcon wTop = fragsWest[pickFrag(ctHoriz, ctUp, diagUp) | CT.t | westCol];
		IIcon wBot = fragsWest[pickFrag(ctHoriz, ctDown, diagDown) | CT.b | westCol];
		double wU0 = isNorth ? clamp01(wZ0 * 2.0D) : clamp01((wZ0 - 0.5D) * 2.0D);
		double wU1 = isNorth ? clamp01(wZ1 * 2.0D) : clamp01((wZ1 - 0.5D) * 2.0D);
		t.setColorOpaque_F(0.75F * tintR, 0.75F * tintG, 0.75F * tintB);
		drawQuadX(t, bx + MIN_T, by + 0.5D, by + 1.0D, bz + wZ0, bz + wZ1, wTop, wU0, wU1, false);
		drawQuadX(t, bx + MIN_T, by,        by + 0.5D, bz + wZ0, bz + wZ1, wBot, wU0, wU1, false);

		// 东侧面 (+X 朝向，看过去左=+Z、右=-Z)
		int eastCol = isNorth ? CT.r : CT.l;
		IIcon eTop = fragsEast[pickFrag(ctHoriz, ctUp, diagUp) | CT.t | eastCol];
		IIcon eBot = fragsEast[pickFrag(ctHoriz, ctDown, diagDown) | CT.b | eastCol];
		double eU0 = isNorth ? clamp01((0.5D - eZ1) * 2.0D) : clamp01((1.0D - eZ1) * 2.0D);
		double eU1 = isNorth ? clamp01((0.5D - eZ0) * 2.0D) : clamp01((1.0D - eZ0) * 2.0D);
		drawQuadX(t, bx + MAX_T, by + 0.5D, by + 1.0D, bz + eZ0, bz + eZ1, eTop, eU0, eU1, true);
		drawQuadX(t, bx + MAX_T, by,        by + 0.5D, bz + eZ0, bz + eZ1, eBot, eU0, eU1, true);

		// 顶/底边条（沿 Z 方向采样）
		if(!ctUp) {
			t.setColorOpaque_F(1.0F, 1.0F, 1.0F);
			drawTopBottomCapZ(t, bx + MIN_T, bx + MAX_T, by + 1.0D, bz + capZ0, bz + capZ1, capZ0, capZ1, edgeIcon, true);
		}
		if(!ctDown) {
			t.setColorOpaque_F(0.65F, 0.65F, 0.65F);
			drawTopBottomCapZ(t, bx + MIN_T, bx + MAX_T, by, bz + capZ0, bz + capZ1, capZ0, capZ1, edgeIcon, false);
		}
		if(!ctHoriz) {
			t.setColorOpaque_F(0.85F, 0.85F, 0.85F);
			drawSideRimZ(t, bx + MIN_T, bx + MAX_T, by, isNorth ? bz : (bz + 1.0D), edgeIcon, !isNorth);
		}
	}

	private static double clamp01(double v) {
		return v < 0.0D ? 0.0D : (v > 1.0D ? 1.0D : v);
	}

	private static int pickFrag(boolean horiz, boolean vert, boolean diag) {
		if(horiz && vert) return diag ? CT.c : CT.j;
		if(horiz) return CT.h;
		if(vert) return CT.v;
		return CT.f;
	}

	private static void drawQuadZ(Tessellator t, double x0, double x1, double y0, double y1, double z,
	                              IIcon icon, double fracU0, double fracU1, boolean posZ) {
		double minU = icon.getMinU(), maxU = icon.getMaxU();
		double u0 = minU + (maxU - minU) * fracU0;
		double u1 = minU + (maxU - minU) * fracU1;
		double v0 = icon.getMinV(), v1 = icon.getMaxV();
		if(posZ) {
			t.addVertexWithUV(x0, y1, z, u0, v0);
			t.addVertexWithUV(x0, y0, z, u0, v1);
			t.addVertexWithUV(x1, y0, z, u1, v1);
			t.addVertexWithUV(x1, y1, z, u1, v0);
		} else {
			t.addVertexWithUV(x1, y1, z, u0, v0);
			t.addVertexWithUV(x1, y0, z, u0, v1);
			t.addVertexWithUV(x0, y0, z, u1, v1);
			t.addVertexWithUV(x0, y1, z, u1, v0);
		}
	}

	private static void drawQuadX(Tessellator t, double x, double y0, double y1, double z0, double z1,
	                              IIcon icon, double fracU0, double fracU1, boolean posX) {
		double minU = icon.getMinU(), maxU = icon.getMaxU();
		double u0 = minU + (maxU - minU) * fracU0;
		double u1 = minU + (maxU - minU) * fracU1;
		double v0 = icon.getMinV(), v1 = icon.getMaxV();
		if(posX) {
			t.addVertexWithUV(x, y1, z1, u0, v0);
			t.addVertexWithUV(x, y0, z1, u0, v1);
			t.addVertexWithUV(x, y0, z0, u1, v1);
			t.addVertexWithUV(x, y1, z0, u1, v0);
		} else {
			t.addVertexWithUV(x, y1, z0, u0, v0);
			t.addVertexWithUV(x, y0, z0, u0, v1);
			t.addVertexWithUV(x, y0, z1, u1, v1);
			t.addVertexWithUV(x, y1, z1, u1, v0);
		}
	}

	/** 沿 Z 轴玻璃板的顶/底边条（u 跨厚度 X，v 沿长度 Z）。 */
	private static void drawTopBottomCapZ(Tessellator t, double x0, double x1, double y, double z0, double z1,
	                                      double fracV0, double fracV1, IIcon icon, boolean isTop) {
		double u0 = icon.getInterpolatedU(7.0D), u1 = icon.getInterpolatedU(9.0D);
		double v0 = icon.getInterpolatedV(fracV0 * 16.0D), v1 = icon.getInterpolatedV(fracV1 * 16.0D);
		if(isTop) {
			t.addVertexWithUV(x0, y, z1, u0, v1);
			t.addVertexWithUV(x1, y, z1, u1, v1);
			t.addVertexWithUV(x1, y, z0, u1, v0);
			t.addVertexWithUV(x0, y, z0, u0, v0);
		} else {
			t.addVertexWithUV(x0, y, z0, u0, v0);
			t.addVertexWithUV(x1, y, z0, u1, v0);
			t.addVertexWithUV(x1, y, z1, u1, v1);
			t.addVertexWithUV(x0, y, z1, u0, v1);
		}
	}

	/** 沿 X 轴玻璃板的顶/底边条（UV 旋转 90°：u 跨厚度 Z，v 沿长度 X，消除横纹错位）。 */
	private static void drawTopBottomCapX(Tessellator t, double x0, double x1, double y, double z0, double z1,
	                                      double fracV0, double fracV1, IIcon icon, boolean isTop) {
		double u0 = icon.getInterpolatedU(7.0D), u1 = icon.getInterpolatedU(9.0D);
		double v0 = icon.getInterpolatedV(fracV0 * 16.0D), v1 = icon.getInterpolatedV(fracV1 * 16.0D);
		if(isTop) {
			t.addVertexWithUV(x0, y, z1, u1, v0);
			t.addVertexWithUV(x1, y, z1, u1, v1);
			t.addVertexWithUV(x1, y, z0, u0, v1);
			t.addVertexWithUV(x0, y, z0, u0, v0);
		} else {
			t.addVertexWithUV(x0, y, z0, u0, v0);
			t.addVertexWithUV(x1, y, z0, u0, v1);
			t.addVertexWithUV(x1, y, z1, u1, v1);
			t.addVertexWithUV(x0, y, z1, u1, v0);
		}
	}

	private static void drawSideRimX(Tessellator t, double x, double y, double z0, double z1, IIcon icon, boolean posX) {
		double u0 = icon.getInterpolatedU(7.0D), u1 = icon.getInterpolatedU(9.0D);
		double v0 = icon.getMinV(), v1 = icon.getMaxV();
		if(posX) {
			t.addVertexWithUV(x, y + 1.0D, z1, u0, v0);
			t.addVertexWithUV(x, y,        z1, u0, v1);
			t.addVertexWithUV(x, y,        z0, u1, v1);
			t.addVertexWithUV(x, y + 1.0D, z0, u1, v0);
		} else {
			t.addVertexWithUV(x, y + 1.0D, z0, u0, v0);
			t.addVertexWithUV(x, y,        z0, u0, v1);
			t.addVertexWithUV(x, y,        z1, u1, v1);
			t.addVertexWithUV(x, y + 1.0D, z1, u1, v0);
		}
	}

	private static void drawSideRimZ(Tessellator t, double x0, double x1, double y, double z, IIcon icon, boolean posZ) {
		double u0 = icon.getInterpolatedU(7.0D), u1 = icon.getInterpolatedU(9.0D);
		double v0 = icon.getMinV(), v1 = icon.getMaxV();
		if(posZ) {
			t.addVertexWithUV(x0, y + 1.0D, z, u0, v0);
			t.addVertexWithUV(x0, y,        z, u0, v1);
			t.addVertexWithUV(x1, y,        z, u1, v1);
			t.addVertexWithUV(x1, y + 1.0D, z, u1, v0);
		} else {
			t.addVertexWithUV(x1, y + 1.0D, z, u0, v0);
			t.addVertexWithUV(x1, y,        z, u0, v1);
			t.addVertexWithUV(x0, y,        z, u1, v1);
			t.addVertexWithUV(x0, y + 1.0D, z, u1, v0);
		}
	}
}
