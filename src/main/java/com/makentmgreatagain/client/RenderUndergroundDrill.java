package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.hbm.blocks.BlockDummyable;
import com.hbm.render.item.ItemRenderBase;
import com.hbm.render.tileentity.IItemRendererProvider;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.tileentity.TileEntityUndergroundDrill;

import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.Item;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.model.IModelCustom;

/**
 * 地下开采钻（Steam Pump V2）3D 渲染器：
 * <ul>
 *   <li>静态机身与 5 接口底座：{@code ConcreteBase} / {@code SteamPort} / {@code LiquidPort} / {@code SidePort_A} /
 *       {@code SidePort_B} / {@code RearPort} / {@code WellCell} / {@code PumpStand} / {@code Crown} / {@code Wellhead} /
 *       {@code TankBridge} / {@code MiddleBay} / {@code LiquidReceiver} / {@code ReceiverFeed} / {@code CylinderStand} /
 *       {@code SteamCylinder} / {@code RearBearing} / {@code SteamBend} / {@code SteamRiser} / {@code InletGauge} /
 *       {@code SteamFoot}，以及双面透明镂空手轮 {@code ReceiverValve}；</li>
 *   <li>蒸汽曲柄滑块机构：{@code Crosshead} 沿 Z 轴在气缸内往复推动 {@code SteamRod}，驱动 {@code Flywheel}（红飞轮与曲轴）
 *       绕 {@code (0, 2.125, -2.0625)} X 轴平滑旋转；</li>
 *   <li>刚性四连杆压进机构：{@code Flywheel} 外侧曲柄销通过 {@code ConnectingRod} 驱动 {@code BellCrank} 绕
 *       {@code (0, 3.125, -0.8125)} 摆动，经双侧 {@code DragLinks} 带动前塔 {@code DrillCarriage} 与中心
 *       {@code PumpRod} 上下往复钻采（所有铰链点均按 OBJ 导出静止姿态精确解析求解，零脱节/零漂移）。</li>
 * </ul>
 */
public class RenderUndergroundDrill extends TileEntitySpecialRenderer implements IItemRendererProvider {

	/** 需要单独做运动学变换或双面镂空渲染的分组（其余 21 个静态实心分组通过 renderAllExcept 一次绘制）。 */
	private static final String[] SPECIAL_PARTS = new String[] {
		"ReceiverValve",
		"Flywheel",
		"Crosshead",
		"SteamRod",
		"BellCrank",
		"ConnectingRod",
		"DragLinks",
		"DrillCarriage",
		"PumpRod"
	};

	// ===== 严格对应 steam_pump_v2.obj 静止导出姿态的刚性运动学常量 =====
	// 1. 飞轮曲轴中心与曲柄半径 (R = 5/16)
	private static final double FW_Y = 2.125D;
	private static final double FW_Z = -2.0625D;
	private static final double CRANK_R = 0.3125D;

	// OBJ 导出静止帧中内外共用曲柄销坐标 P0（此时 BellCrank 恰好位于 alpha = 0 垂直/水平中立位）
	private static final double P0_Z = -2.0234375D; // FW_Z + 5/128
	private static final double P0_Y = FW_Y + Math.sqrt(CRANK_R * CRANK_R - (P0_Z - FW_Z) * (P0_Z - FW_Z));
	private static final double THETA0 = Math.atan2(P0_Y - FW_Y, P0_Z - FW_Z);

	// 2. 蒸汽活塞十字头 & 蒸汽连杆 (L = 3/4)
	private static final double STEAM_ROD_LEN = 0.75D;
	private static final double CZ0 = P0_Z - Math.sqrt(STEAM_ROD_LEN * STEAM_ROD_LEN - (P0_Y - FW_Y) * (P0_Y - FW_Y));
	private static final double STEAM_ROD_ANG0 = Math.atan2(FW_Y - P0_Y, CZ0 - P0_Z);

	// 3. 曲柄连杆 (L = 5/4) → L 形摇臂 BellCrank
	private static final double BC_Y = 3.125D;
	private static final double BC_Z = -0.8125D;
	private static final double BC_L_DOWN = 1.0D;
	private static final double BC_L_FWD = 0.8125D;
	private static final double ROD_LEN = 1.25D;

	private static final double Q0_Y = BC_Y - BC_L_DOWN; // 2.125
	private static final double Q0_Z = BC_Z;             // -0.8125
	private static final double R0_Y = BC_Y;             // 3.125
	private static final double R0_Z = BC_Z + BC_L_FWD;  // 0.0
	private static final double ROD_ANG0 = Math.atan2(Q0_Y - P0_Y, Q0_Z - P0_Z);

	// 4. 双侧吊杆 DragLinks (L = 5/16) → 滑车 DrillCarriage & 泵杆 PumpRod
	private static final double HEAD_Z = 0.0D;
	private static final double LINK_LEN = 0.3125D;
	private static final double H0_Y = R0_Y + LINK_LEN;  // 3.4375
	private static final double LINK_ANG0 = Math.PI * 0.5D;

	@Override
	public void renderTileEntityAt(TileEntity tileEntity, double x, double y, double z, float f) {
		GL11.glPushMatrix();
		GL11.glTranslated(x + 0.5, y, z + 0.5);
		GL11.glEnable(GL11.GL_LIGHTING);
		GL11.glEnable(GL11.GL_CULL_FACE);

		switch(tileEntity.getBlockMetadata() - BlockDummyable.offset) {
		case 2: GL11.glRotatef(90, 0F, 1F, 0F); break;
		case 4: GL11.glRotatef(180, 0F, 1F, 0F); break;
		case 3: GL11.glRotatef(270, 0F, 1F, 0F); break;
		case 5: GL11.glRotatef(0, 0F, 1F, 0F); break;
		}

		TileEntityUndergroundDrill drill = (TileEntityUndergroundDrill) tileEntity;
		float rotation = drill.prevRot + (drill.rot - drill.prevRot) * f;
		renderDrill(rotation);

		GL11.glPopMatrix();
	}

	private void renderDrill(float rotation) {
		double phi = Math.toRadians(rotation);
		IModelCustom model = AddonModels.undergroundDrillModel();

		// === 1. 曲轴与内外共用曲柄销 P(py, pz)（正绕 +X 旋转：右侧视逆时针，+Y 转向 +Z）===
		double theta = THETA0 - phi;
		double py = FW_Y + CRANK_R * Math.sin(theta);
		double pz = FW_Z + CRANK_R * Math.cos(theta);

		// === 2. 蒸汽活塞十字头滑块 C(FW_Y, cz) 与蒸汽连杆角 ===
		double steamDy = py - FW_Y;
		double steamDzSq = STEAM_ROD_LEN * STEAM_ROD_LEN - steamDy * steamDy;
		double cz = pz - (steamDzSq > 0.0D ? Math.sqrt(steamDzSq) : 0.0D);
		double steamAng = Math.atan2(FW_Y - py, cz - pz);

		// === 3. 刚性四连杆圆-圆交点解析求解 BellCrank 下输入销 Q(qy, qz) ===
		double dz = pz - BC_Z;
		double dy = py - BC_Y;
		double dist = Math.hypot(dz, dy);
		if(dist < 1.0E-5D) dist = 1.0E-5D;
		double a = (BC_L_DOWN * BC_L_DOWN - ROD_LEN * ROD_LEN + dist * dist) / (2.0D * dist);
		double hSq = BC_L_DOWN * BC_L_DOWN - a * a;
		double h = hSq > 0.0D ? Math.sqrt(hSq) : 0.0D;
		double mz = BC_Z + a * (dz / dist);
		double my = BC_Y + a * (dy / dist);
		double c1z = mz - h * (dy / dist);
		double c1y = my + h * (dz / dist);
		double c2z = mz + h * (dy / dist);
		double c2y = my - h * (dz / dist);
		double qz, qy;
		if(c1y < c2y) {
			qz = c1z;
			qy = c1y;
		} else {
			qz = c2z;
			qy = c2y;
		}

		// === 4. BellCrank 摆角 alpha、前举升销 R(ry, rz) 与滑车耳轴高度 H(hy, HEAD_Z) ===
		double alpha = Math.atan2(qz - BC_Z, -(qy - BC_Y));
		double rz = BC_Z + BC_L_FWD * Math.cos(alpha);
		double ry = BC_Y + BC_L_FWD * Math.sin(alpha);

		double dzLink = HEAD_Z - rz;
		double dyLinkSq = LINK_LEN * LINK_LEN - dzLink * dzLink;
		double hy = ry + (dyLinkSq > 1.0E-6D ? Math.sqrt(dyLinkSq) : 0.0D);

		double rodAng = Math.atan2(qy - py, qz - pz);
		double linkAng = Math.atan2(hy - ry, HEAD_Z - rz);

		GL11.glShadeModel(GL11.GL_SMOOTH);
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		bindTexture(AddonModels.underground_drill_tex);

		// 1. 静态机身（21 个闭合实心分组，开启背面剔除一次绘制）
		model.renderAllExcept(SPECIAL_PARTS);

		// 2. 顶部红色阀门手轮（单面镂空贴图四边面，开启 Alpha 测试并临时关闭背面剔除，上下视角均清晰可见）
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glEnable(GL11.GL_ALPHA_TEST);
		GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
		model.renderPart("ReceiverValve");
		GL11.glPopAttrib();

		// 3. 红色六辐飞轮 + 曲轴 + 内外曲柄销（绕 (0, FW_Y, FW_Z) 正向旋转）
		GL11.glPushMatrix();
		GL11.glTranslated(0.0D, FW_Y, FW_Z);
		GL11.glRotated(rotation, 1.0D, 0.0D, 0.0D);
		GL11.glTranslated(0.0D, -FW_Y, -FW_Z);
		model.renderPart("Flywheel");
		GL11.glPopMatrix();

		// 4. 蒸汽气缸十字头与活塞杆（沿 Z 轴水平往复滑动）
		GL11.glPushMatrix();
		GL11.glTranslated(0.0D, 0.0D, cz - CZ0);
		model.renderPart("Crosshead");
		GL11.glPopMatrix();

		// 5. 蒸汽连杆（严格铰接内曲柄销 P 与十字头销 C）
		GL11.glPushMatrix();
		GL11.glTranslated(0.0D, py, pz);
		GL11.glRotated(Math.toDegrees(STEAM_ROD_ANG0 - steamAng), 1.0D, 0.0D, 0.0D);
		GL11.glTranslated(0.0D, -P0_Y, -P0_Z);
		model.renderPart("SteamRod");
		GL11.glPopMatrix();

		// 6. L 形摇臂 BellCrank（绕 (0, BC_Y, BC_Z) 随四连杆平滑摆动）
		GL11.glPushMatrix();
		GL11.glTranslated(0.0D, BC_Y, BC_Z);
		GL11.glRotated(-Math.toDegrees(alpha), 1.0D, 0.0D, 0.0D);
		GL11.glTranslated(0.0D, -BC_Y, -BC_Z);
		model.renderPart("BellCrank");
		GL11.glPopMatrix();

		// 7. 外部长连杆 ConnectingRod（严格铰接外曲柄销 P 与摇臂下输入销 Q）
		GL11.glPushMatrix();
		GL11.glTranslated(0.0D, py, pz);
		GL11.glRotated(Math.toDegrees(ROD_ANG0 - rodAng), 1.0D, 0.0D, 0.0D);
		GL11.glTranslated(0.0D, -P0_Y, -P0_Z);
		model.renderPart("ConnectingRod");
		GL11.glPopMatrix();

		// 8. 双侧垂直吊杆 DragLinks（严格铰接摇臂前销 R 与滑车耳轴 H）
		GL11.glPushMatrix();
		GL11.glTranslated(0.0D, ry, rz);
		GL11.glRotated(Math.toDegrees(LINK_ANG0 - linkAng), 1.0D, 0.0D, 0.0D);
		GL11.glTranslated(0.0D, -R0_Y, -R0_Z);
		model.renderPart("DragLinks");
		GL11.glPopMatrix();

		// 9. 前塔压力滑车 DrillCarriage + 中心镀铬泵杆 PumpRod（同步上下往复压进）
		GL11.glPushMatrix();
		GL11.glTranslated(0.0D, hy - H0_Y, 0.0D);
		model.renderPart("DrillCarriage");
		model.renderPart("PumpRod");
		GL11.glPopMatrix();

		GL11.glShadeModel(GL11.GL_FLAT);
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
	}

	@Override
	public Item getItemForRenderer() {
		return Item.getItemFromBlock(ModBlocks.underground_drill);
	}

	@Override
	public IItemRenderer getRenderer() {
		return new ItemRenderBase() {
			@Override
			public void renderInventory() {
				GL11.glTranslated(0, -4.05, 0);
				GL11.glRotated(90, 0, 1, 0);
				GL11.glScaled(5.0, 5.0, 5.0);
			}

			@Override
			public void renderCommon() {
				GL11.glScaled(0.44, 0.44, 0.44);
				GL11.glTranslatef(0, 0, 2.0F);
				renderDrill(35.0F);
			}
		};
	}
}
