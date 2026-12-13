package com.makentmgreatagain.europa;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 正压空气洗涤机范围预览与漏气缺口高亮渲染器（客户端）：
 * <ul>
 *   <li>潜行右键点击洗涤机后持续标红 10 秒（以 2×3×2 碰撞体积为中心，前后左右上下各扩展 48 格）；</li>
 *   <li>普通右键未密闭洗涤机时，穿墙高亮具体漏气缺口方块及引导线 7 秒，便于瞬间定位墙洞/门缝/顶漏；</li>
 *   <li>渲染期间临时关闭 GL_FOG，确保在欧罗巴浓雾/风暴中也能清晰看清。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public final class ScrubberRangeRenderer {

	private static final class Entry {
		final int dim;
		final int bodyMinX, bodyMinY, bodyMinZ, bodyMaxX, bodyMaxY, bodyMaxZ;
		final int rangeMinX, rangeMinY, rangeMinZ, rangeMaxX, rangeMaxY, rangeMaxZ;
		long startMs;
		long expireMs;

		Entry(int dim, int[] body, int[] range, long startMs, long expireMs) {
			this.dim = dim;
			this.bodyMinX = body[0];
			this.bodyMinY = body[1];
			this.bodyMinZ = body[2];
			this.bodyMaxX = body[3];
			this.bodyMaxY = body[4];
			this.bodyMaxZ = body[5];
			this.rangeMinX = range[0];
			this.rangeMinY = range[1];
			this.rangeMinZ = range[2];
			this.rangeMaxX = range[3];
			this.rangeMaxY = range[4];
			this.rangeMaxZ = range[5];
			this.startMs = startMs;
			this.expireMs = expireMs;
		}
	}

	private static final class LeakEntry {
		final int dim;
		final int coreX, coreY, coreZ;
		final int primaryX, primaryY, primaryZ;
		final int[] blocks;
		final long startMs;
		final long expireMs;

		LeakEntry(int dim, int coreX, int coreY, int coreZ,
				int primaryX, int primaryY, int primaryZ, int[] blocks,
				long startMs, long expireMs) {
			this.dim = dim;
			this.coreX = coreX;
			this.coreY = coreY;
			this.coreZ = coreZ;
			this.primaryX = primaryX;
			this.primaryY = primaryY;
			this.primaryZ = primaryZ;
			this.blocks = blocks;
			this.startMs = startMs;
			this.expireMs = expireMs;
		}
	}

	private static final Map<Long, Entry> ACTIVE = new LinkedHashMap<Long, Entry>();
	private static final Map<Long, LeakEntry> ACTIVE_LEAKS = new LinkedHashMap<Long, LeakEntry>();

	private ScrubberRangeRenderer() {}

	public static void highlight(int dim, int coreX, int coreY, int coreZ, int dirOrdinal, long durationMs) {
		ForgeDirection dir = ForgeDirection.getOrientation(dirOrdinal);
		int[] body = EuropaCleanRoomManager.computeMachineBodyBounds(coreX, coreY, coreZ, dir);
		int[] range = EuropaCleanRoomManager.computeScrubberRangeBounds(coreX, coreY, coreZ, dir);
		long now = Minecraft.getSystemTime();
		long dur = Math.max(500L, durationMs);
		long key = EuropaCleanRoomManager.packPos(coreX, coreY, coreZ);
		synchronized(ACTIVE) {
			ACTIVE.put(Long.valueOf(key), new Entry(dim, body, range, now, now + dur));
		}
	}

	public static void highlightLeakBlocks(int dim, int coreX, int coreY, int coreZ,
			int primaryX, int primaryY, int primaryZ, int[] leakBlocks, long durationMs) {
		int[] copy;
		if(leakBlocks != null && leakBlocks.length >= 3) {
			copy = new int[leakBlocks.length];
			System.arraycopy(leakBlocks, 0, copy, 0, leakBlocks.length);
		} else {
			copy = new int[] { primaryX, primaryY, primaryZ };
		}
		long now = Minecraft.getSystemTime();
		long dur = Math.max(500L, durationMs);
		long key = EuropaCleanRoomManager.packPos(coreX, coreY, coreZ);
		synchronized(ACTIVE) {
			ACTIVE_LEAKS.put(Long.valueOf(key), new LeakEntry(
					dim, coreX, coreY, coreZ, primaryX, primaryY, primaryZ, copy, now, now + dur));
		}
	}

	public static void clear() {
		synchronized(ACTIVE) {
			ACTIVE.clear();
			ACTIVE_LEAKS.clear();
		}
	}

	public static void render(float partialTicks) {
		synchronized(ACTIVE) {
			if(ACTIVE.isEmpty() && ACTIVE_LEAKS.isEmpty()) return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		if(mc == null || mc.theWorld == null || mc.renderViewEntity == null) {
			clear();
			return;
		}

		int curDim = mc.theWorld.provider.dimensionId;
		long now = Minecraft.getSystemTime();
		EntityLivingBase cam = mc.renderViewEntity;
		double cx = cam.lastTickPosX + (cam.posX - cam.lastTickPosX) * partialTicks;
		double cy = cam.lastTickPosY + (cam.posY - cam.lastTickPosY) * partialTicks;
		double cz = cam.lastTickPosZ + (cam.posZ - cam.lastTickPosZ) * partialTicks;

		GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
		GL11.glPushMatrix();
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_FOG);
		GL11.glDisable(GL11.GL_DEPTH_TEST);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glDepthMask(false);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glEnable(GL11.GL_LINE_SMOOTH);
		OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);

		Tessellator t = Tessellator.instance;

		synchronized(ACTIVE) {
			Iterator<Entry> it = ACTIVE.values().iterator();
			while(it.hasNext()) {
				Entry e = it.next();
				if(now >= e.expireMs || e.dim != curDim) {
					it.remove();
					continue;
				}
				renderEntry(t, e, now, cx, cy, cz);
			}
			Iterator<LeakEntry> lit = ACTIVE_LEAKS.values().iterator();
			while(lit.hasNext()) {
				LeakEntry le = lit.next();
				if(now >= le.expireMs || le.dim != curDim) {
					lit.remove();
					continue;
				}
				renderLeakEntry(t, le, now, cx, cy, cz);
			}
		}

		GL11.glPopMatrix();
		GL11.glPopAttrib();
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
	}

	private static void renderLeakEntry(Tessellator t, LeakEntry le, long now, double cx, double cy, double cz) {
		double elapsed = (now - le.startMs) * 0.001D;
		double remain = (le.expireMs - now) * 0.001D;
		float pulse = 0.58F + 0.42F * (float) (0.5D + 0.5D * Math.sin(elapsed * 14.0D));
		float fade = remain < 0.7D ? (float) Math.max(0.0D, remain / 0.7D) : 1.0F;
		float fillAlpha = 0.42F * pulse * fade;
		float edgeAlpha = 0.98F * pulse * fade;

		// 1. 穿墙半透明亮红实体块
		t.startDrawingQuads();
		t.setColorRGBA_F(1.0F, 0.10F, 0.08F, fillAlpha);
		for(int i = 0; i + 2 < le.blocks.length; i += 3) {
			double x0 = le.blocks[i] - cx - 0.015D;
			double y0 = le.blocks[i + 1] - cy - 0.015D;
			double z0 = le.blocks[i + 2] - cz - 0.015D;
			drawBoxFaces(t, x0, y0, z0, x0 + 1.03D, y0 + 1.03D, z0 + 1.03D);
		}
		t.draw();

		// 2. 醒目亮红粗边框
		GL11.glLineWidth(3.0F);
		t.startDrawing(GL11.GL_LINES);
		t.setColorRGBA_F(1.0F, 0.25F, 0.12F, edgeAlpha);
		for(int i = 0; i + 2 < le.blocks.length; i += 3) {
			double x0 = le.blocks[i] - cx - 0.015D;
			double y0 = le.blocks[i + 1] - cy - 0.015D;
			double z0 = le.blocks[i + 2] - cz - 0.015D;
			drawBoxEdges(t, x0, y0, z0, x0 + 1.03D, y0 + 1.03D, z0 + 1.03D);
		}
		t.draw();

		// 3. 从洗涤机顶部指向主缺口的红色穿墙引导线，方便大厂房一眼找到具体缺口
		GL11.glLineWidth(2.0F);
		t.startDrawing(GL11.GL_LINES);
		t.setColorRGBA_F(1.0F, 0.18F, 0.14F, 0.78F * pulse * fade);
		t.addVertex(le.coreX + 0.5D - cx, le.coreY + 2.5D - cy, le.coreZ + 0.5D - cz);
		t.addVertex(le.primaryX + 0.5D - cx, le.primaryY + 0.5D - cy, le.primaryZ + 0.5D - cz);
		t.draw();
	}

	private static void renderEntry(Tessellator t, Entry e, long now, double cx, double cy, double cz) {
		double elapsed = (now - e.startMs) * 0.001D;
		double remain = (e.expireMs - now) * 0.001D;
		float pulse = 0.78F + 0.22F * (float) (0.5D + 0.5D * Math.sin(elapsed * 8.0D));
		float fade = remain < 0.6D ? (float) Math.max(0.0D, remain / 0.6D) : 1.0F;

		double x0 = e.rangeMinX - cx;
		double y0 = e.rangeMinY - cy;
		double z0 = e.rangeMinZ - cz;
		double x1 = (e.rangeMaxX + 1) - cx;
		double y1 = (e.rangeMaxY + 1) - cy;
		double z1 = (e.rangeMaxZ + 1) - cz;

		// 1. 轻度半透明红色范围边界壁面（6 面），站立在室内中心也能清晰感知边界位置
		float faceAlpha = 0.09F * pulse * fade;
		t.startDrawingQuads();
		t.setColorRGBA_F(1.0F, 0.12F, 0.12F, faceAlpha);
		drawBoxFaces(t, x0, y0, z0, x1, y1, z1);
		t.draw();

		// 2. 辅助红色面网格（每 16 格一条细线），解决 98×99×98 巨型线框在内部观看时的深度歧义
		float gridAlpha = 0.34F * pulse * fade;
		GL11.glLineWidth(1.2F);
		t.startDrawing(GL11.GL_LINES);
		t.setColorRGBA_F(1.0F, 0.22F, 0.18F, gridAlpha);
		drawFaceGrids(t, x0, y0, z0, x1, y1, z1, 16.0D);
		t.draw();

		// 3. 12 条明亮红色主轮廓线
		float edgeAlpha = 0.92F * pulse * fade;
		GL11.glLineWidth(2.6F);
		t.startDrawing(GL11.GL_LINES);
		t.setColorRGBA_F(1.0F, 0.15F, 0.12F, edgeAlpha);
		drawBoxEdges(t, x0, y0, z0, x1, y1, z1);
		t.draw();

		// 4. 中心 2×3×2 机体碰撞体积标红框
		double bx0 = e.bodyMinX - cx - 0.015D;
		double by0 = e.bodyMinY - cy - 0.015D;
		double bz0 = e.bodyMinZ - cz - 0.015D;
		double bx1 = (e.bodyMaxX + 1) - cx + 0.015D;
		double by1 = (e.bodyMaxY + 1) - cy + 0.015D;
		double bz1 = (e.bodyMaxZ + 1) - cz + 0.015D;

		t.startDrawingQuads();
		t.setColorRGBA_F(1.0F, 0.16F, 0.12F, 0.18F * pulse * fade);
		drawBoxFaces(t, bx0, by0, bz0, bx1, by1, bz1);
		t.draw();

		GL11.glLineWidth(2.2F);
		t.startDrawing(GL11.GL_LINES);
		t.setColorRGBA_F(1.0F, 0.30F, 0.20F, 0.95F * pulse * fade);
		drawBoxEdges(t, bx0, by0, bz0, bx1, by1, bz1);
		t.draw();
	}

	private static void drawBoxFaces(Tessellator t, double x0, double y0, double z0, double x1, double y1, double z1) {
		t.addVertex(x0, y0, z0); t.addVertex(x1, y0, z0); t.addVertex(x1, y0, z1); t.addVertex(x0, y0, z1);
		t.addVertex(x0, y1, z1); t.addVertex(x1, y1, z1); t.addVertex(x1, y1, z0); t.addVertex(x0, y1, z0);
		t.addVertex(x0, y0, z0); t.addVertex(x0, y1, z0); t.addVertex(x1, y1, z0); t.addVertex(x1, y0, z0);
		t.addVertex(x1, y0, z1); t.addVertex(x1, y1, z1); t.addVertex(x0, y1, z1); t.addVertex(x0, y0, z1);
		t.addVertex(x0, y0, z1); t.addVertex(x0, y1, z1); t.addVertex(x0, y1, z0); t.addVertex(x0, y0, z0);
		t.addVertex(x1, y0, z0); t.addVertex(x1, y1, z0); t.addVertex(x1, y1, z1); t.addVertex(x1, y0, z1);
	}

	private static void drawBoxEdges(Tessellator t, double x0, double y0, double z0, double x1, double y1, double z1) {
		t.addVertex(x0, y0, z0); t.addVertex(x1, y0, z0);
		t.addVertex(x1, y0, z0); t.addVertex(x1, y0, z1);
		t.addVertex(x1, y0, z1); t.addVertex(x0, y0, z1);
		t.addVertex(x0, y0, z1); t.addVertex(x0, y0, z0);

		t.addVertex(x0, y1, z0); t.addVertex(x1, y1, z0);
		t.addVertex(x1, y1, z0); t.addVertex(x1, y1, z1);
		t.addVertex(x1, y1, z1); t.addVertex(x0, y1, z1);
		t.addVertex(x0, y1, z1); t.addVertex(x0, y1, z0);

		t.addVertex(x0, y0, z0); t.addVertex(x0, y1, z0);
		t.addVertex(x1, y0, z0); t.addVertex(x1, y1, z0);
		t.addVertex(x1, y0, z1); t.addVertex(x1, y1, z1);
		t.addVertex(x0, y0, z1); t.addVertex(x0, y1, z1);
	}

	private static void drawFaceGrids(Tessellator t, double x0, double y0, double z0, double x1, double y1, double z1, double step) {
		for(double x = x0 + step; x < x1 - 0.5D; x += step) {
			// 底面、顶面
			t.addVertex(x, y0, z0); t.addVertex(x, y0, z1);
			t.addVertex(x, y1, z0); t.addVertex(x, y1, z1);
			// 北面、南面
			t.addVertex(x, y0, z0); t.addVertex(x, y1, z0);
			t.addVertex(x, y0, z1); t.addVertex(x, y1, z1);
		}
		for(double z = z0 + step; z < z1 - 0.5D; z += step) {
			// 底面、顶面
			t.addVertex(x0, y0, z); t.addVertex(x1, y0, z);
			t.addVertex(x0, y1, z); t.addVertex(x1, y1, z);
			// 西面、东面
			t.addVertex(x0, y0, z); t.addVertex(x0, y1, z);
			t.addVertex(x1, y0, z); t.addVertex(x1, y1, z);
		}
		for(double y = y0 + step; y < y1 - 0.5D; y += step) {
			// 四周立面横线
			t.addVertex(x0, y, z0); t.addVertex(x1, y, z0);
			t.addVertex(x0, y, z1); t.addVertex(x1, y, z1);
			t.addVertex(x0, y, z0); t.addVertex(x0, y, z1);
			t.addVertex(x1, y, z0); t.addVertex(x1, y, z1);
		}
	}
}
