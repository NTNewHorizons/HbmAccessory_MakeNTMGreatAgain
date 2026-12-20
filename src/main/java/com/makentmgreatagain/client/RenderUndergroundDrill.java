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
 * 地下开采钻 V2 渲染器（HBM 现代重工业阶梯式外露结构 + 128×128 紧凑原版贴图图集）：
 * <ul>
 *   <li>{@code Base}：无突出护杠倒角底座、4 个原版 {@code cm_port_steel} 接口、前门架钻塔、卧式带肋圆柱动力/加力燃烧主筒、
 *       敞开式银灰气液分离罐 + 哑光带箍灰钢管线、低矮嵌入式散热风井与后置立式加力消音排气管；</li>
 *   <li>{@code IntakeFan}：内置三叶银色散热风扇（绕 (0, 1.368, -4.71) Y 轴 6× 高速旋转）；</li>
 *   <li>{@code DrillBit}：井口中心螺旋钻杆（绕 (0, y, -0.12) Y 轴 3× 高速钻进旋转）；</li>
 *   <li>{@code Flywheel} → {@code ConnectingRod} → {@code BellCrank} → {@code DragLinks} → {@code DrillCarriage}：
 *       精确解析刚性四连杆机构，右侧六辐大舵轮直接通过水平连杆与 L 形双侧杠杆摇臂驱动前塔压力滑车与双垂直镀铬压力杆上下往复压进。</li>
 * </ul>
 */
public class RenderUndergroundDrill extends TileEntitySpecialRenderer implements IItemRendererProvider {

	// 严格对应 underground_drill.obj 导出坐标的刚性四连杆常量
	private static final double FW_Y = 1.54D;
	private static final double FW_Z = -2.85D;
	private static final double CRANK_R = 0.34D;

	private static final double BC_Y = 2.52D;
	private static final double BC_Z = -0.96D;
	private static final double BC_L_DOWN = 0.98D;
	private static final double BC_L_FWD = 0.84D;
	private static final double ROD_LEN = 1.89D;

	private static final double HEAD_Z = -0.12D;
	private static final double LINK_LEN = 0.32D;
	private static final double HEAD_NEUTRAL_Y = BC_Y + LINK_LEN; // 2.84

	private static final double FAN_Y = 1.368D;
	private static final double FAN_Z = -4.71D;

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
		double rad = Math.toRadians(rotation);
		IModelCustom model = AddonModels.undergroundDrillModel();

		// === 精确圆-圆交点解析求解刚性四连杆（零拉伸、零漂移、零脱节）===
		// 1. 舵轮偏心曲柄销 P(py, pz)
		double py = FW_Y + CRANK_R * Math.sin(rad);
		double pz = FW_Z + CRANK_R * Math.cos(rad);

		// 2. 求解摇臂下输入销 Q(qy, qz)：|Q - B| = BC_L_DOWN 且 |Q - P| = ROD_LEN
		double dz = pz - BC_Z;
		double dy = py - BC_Y;
		double dist = Math.hypot(dz, dy);
		if(dist < 1.0E-5D) dist = 1.0E-5D;
		double a = (BC_L_DOWN * BC_L_DOWN - ROD_LEN * ROD_LEN + dist * dist) / (2.0D * dist);
		double hSq = BC_L_DOWN * BC_L_DOWN - a * a;
		double h = hSq > 0.0D ? Math.sqrt(hSq) : 0.0D;
		double mz = BC_Z + a * (dz / dist);
		double my = BC_Y + a * (dy / dist);
		double c1z = mz + h * (-dy / dist);
		double c1y = my + h * (dz / dist);
		double c2z = mz - h * (-dy / dist);
		double c2y = my - h * (dz / dist);
		double qz, qy;
		if(c1y < c2y) {
			qz = c1z;
			qy = c1y;
		} else {
			qz = c2z;
			qy = c2y;
		}

		// 3. L 形摇臂摆角 alpha 与前举升臂端点 R(ry, rz)
		double alpha = Math.atan2(qz - BC_Z, -(qy - BC_Y));
		double rz = BC_Z + BC_L_FWD * Math.cos(alpha);
		double ry = BC_Y + BC_L_FWD * Math.sin(alpha);

		// 4. 压力滑车耳轴高度 H(hy, HEAD_Z) 与各刚体欧拉角（严格匹配 OpenGL 右手定则）
		double dzLink = HEAD_Z - rz;
		double dyLinkSq = LINK_LEN * LINK_LEN - dzLink * dzLink;
		double hy = ry + (dyLinkSq > 1.0E-4D ? Math.sqrt(dyLinkSq) : 0.01D);

		double rodDeg = Math.toDegrees(Math.atan2(qy - py, qz - pz));
		double alphaDeg = Math.toDegrees(alpha);
		double dragDeg = Math.toDegrees(Math.atan2(HEAD_Z - rz, hy - ry));

		GL11.glShadeModel(GL11.GL_SMOOTH);
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		bindTexture(AddonModels.underground_drill_tex);

		// 1. 静态机身（全部严格外向 CCW 面片，保持背面剔除干净渲染）
		model.renderPart("Base");

		// 2. 尾部低矮嵌入式三叶散热风扇（单面薄扇叶临时关闭背面剔除）
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glPushMatrix();
		GL11.glTranslated(0.0D, FAN_Y, FAN_Z);
		GL11.glRotatef(-rotation * 6.0F, 0F, 1F, 0F);
		model.renderPart("IntakeFan");
		GL11.glPopMatrix();
		GL11.glEnable(GL11.GL_CULL_FACE);

		// 3. 井口中心螺旋钻杆（绕 (0, y, -0.12) 3× 高速钻进旋转）
		GL11.glPushMatrix();
		GL11.glTranslated(0.0D, 0.0D, HEAD_Z);
		GL11.glRotatef(rotation * 3.0F, 0F, 1F, 0F);
		model.renderPart("DrillBit");
		GL11.glPopMatrix();

		// 4. 右侧六辐重型舵轮（绕 (0, 1.46, -2.85) X 轴旋转）
		GL11.glPushMatrix();
		GL11.glTranslated(0.0D, FW_Y, FW_Z);
		GL11.glRotated(-rotation, 1.0D, 0.0D, 0.0D);
		model.renderPart("Flywheel");
		GL11.glPopMatrix();

		// 5. 水平刚性钢制连杆（双端严格铰接曲柄销 P 与摇臂下销 Q）
		GL11.glPushMatrix();
		GL11.glTranslated(0.0D, py, pz);
		GL11.glRotated(-rodDeg, 1.0D, 0.0D, 0.0D);
		model.renderPart("ConnectingRod");
		GL11.glPopMatrix();

		// 6. L 形重型杠杆摇臂与贯通左右双举升臂（绕 (0, 2.44, -0.96) 平滑摆动）
		GL11.glPushMatrix();
		GL11.glTranslated(0.0D, BC_Y, BC_Z);
		GL11.glRotated(-alphaDeg, 1.0D, 0.0D, 0.0D);
		model.renderPart("BellCrank");
		GL11.glPopMatrix();

		// 7. 双侧垂直卡箍吊杆（严格衔接举升臂端点 R 与压力滑车耳轴 H）
		GL11.glPushMatrix();
		GL11.glTranslated(0.0D, ry, rz);
		GL11.glRotated(dragDeg, 1.0D, 0.0D, 0.0D);
		model.renderPart("DragLinks");
		GL11.glPopMatrix();

		// 8. 压力滑车 + 双垂直镀铬压力杆（随四连杆上下往复压进）
		GL11.glPushMatrix();
		GL11.glTranslated(0.0D, hy - HEAD_NEUTRAL_Y, 0.0D);
		model.renderPart("DrillCarriage");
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
				GL11.glTranslated(0, -2.0, 0);
				GL11.glRotated(90, 0, 1, 0);
				GL11.glScaled(3.6, 3.6, 3.6);
			}

			@Override
			public void renderCommon() {
				GL11.glScaled(0.46, 0.46, 0.46);
				GL11.glTranslatef(0, 0, 2.5F);
				renderDrill(35.0F);
			}
		};
	}
}
