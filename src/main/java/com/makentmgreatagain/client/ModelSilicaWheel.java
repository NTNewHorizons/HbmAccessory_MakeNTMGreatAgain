package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.makentmgreatagain.europa.entity.EntitySilicaWheel;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;

/**
 * 「硅晶吞蚀球」(EntitySilicaWheel) 球形活体晶洞 3D 模型：
 * <ul>
 *   <li>外层由 <b>8 瓣对称八分球壳</b> 咬合构成直径 ~2.8 格的厚重暗岩多晶硅球体，
 *       表面生有天然不对称硅晶/石英尖簇（外径 ~3.5 格），巡游与冲锋时如深海巨型矿刺海胆/晶球般翻滚突进；</li>
 *   <li>晶壳裂开态（{@code STATE_BLOOM}）8 瓣球壳沿三维八角方向同步裂开外掀，
 *       如深海活体晶洞般露出内部脉动发光的原矿硅晶核心。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class ModelSilicaWheel extends ModelBase {

	private static final int OCTANTS = 8;
	private static final float CENTER_Y = 1.6F; // 24.0 - 1.4 * 16 = 1.6 -> 精确对齐 2.8 格碰撞箱几何中心
	private static final float SEAM_GAP = 0.35F;

	private static final int[][] OCTANT_SIGNS = new int[][] {
		{  1,  1,  1 },
		{  1,  1, -1 },
		{  1, -1,  1 },
		{  1, -1, -1 },
		{ -1,  1,  1 },
		{ -1,  1, -1 },
		{ -1, -1,  1 },
		{ -1, -1, -1 }
	};

	private final ModelRenderer shellPivot;
	private final ModelRenderer[] octantPlates = new ModelRenderer[OCTANTS];

	private final ModelRenderer corePivot;
	private final ModelRenderer coreCluster;

	private float renderPartialTicks = 0.0F;
	private float currentCoreScale = 1.0F;

	public ModelSilicaWheel() {
		this.textureWidth = 64;
		this.textureHeight = 128;

		// ---- 外层：8 瓣球形多晶硅岩壳 ----
		this.shellPivot = new ModelRenderer(this, 0, 0);
		this.shellPivot.setRotationPoint(0.0F, CENTER_Y, 0.0F);

		for(int i = 0; i < OCTANTS; i++) {
			int sx = OCTANT_SIGNS[i][0];
			int sy = OCTANT_SIGNS[i][1];
			int sz = OCTANT_SIGNS[i][2];

			ModelRenderer oct = new ModelRenderer(this, 0, 0);
			oct.setRotationPoint(0.0F, 0.0F, 0.0F);
			this.shellPivot.addChild(oct);
			this.octantPlates[i] = oct;

			// 1. 八分球主体厚甲块 (12x12x12) -> 8 瓣合拢形成 24.7 单位实心内核球
			ModelRenderer base = new ModelRenderer(this, 0, 0);
			base.addBox(ox(sx, 12.0F), ox(sy, 12.0F), ox(sz, 12.0F), 12, 12, 12);
			oct.addChild(base);

			// 2. 三向圆弧阶梯岩盖 -> 将立方体轮廓圆滑化为饱满球体 (半径 16.4 ~ 19.4)
			ModelRenderer capX = new ModelRenderer(this, 0, 38);
			capX.addBox(oxOffset(sx, 12.0F, 4.0F), ox(sy, 10.0F), ox(sz, 10.0F), 4, 10, 10);
			oct.addChild(capX);

			ModelRenderer capY = new ModelRenderer(this, 0, 24);
			capY.addBox(ox(sx, 10.0F), oxOffset(sy, 12.0F, 4.0F), ox(sz, 10.0F), 10, 4, 10);
			oct.addChild(capY);

			ModelRenderer capZ = new ModelRenderer(this, 0, 38);
			capZ.addBox(ox(sx, 10.0F), ox(sy, 10.0F), oxOffset(sz, 12.0F, 4.0F), 10, 10, 4);
			oct.addChild(capZ);

			// 3. 极点圆顶岩片 -> 进一步收圆三轴弧面（整体呈浑圆多面岩石球）
			ModelRenderer domeX = new ModelRenderer(this, 28, 38);
			domeX.addBox(oxOffset(sx, 16.0F, 3.0F), ox(sy, 7.0F), ox(sz, 7.0F), 3, 7, 7);
			oct.addChild(domeX);

			ModelRenderer domeY = new ModelRenderer(this, 28, 38);
			domeY.addBox(ox(sx, 7.0F), oxOffset(sy, 16.0F, 3.0F), ox(sz, 7.0F), 7, 3, 7);
			oct.addChild(domeY);

			ModelRenderer domeZ = new ModelRenderer(this, 28, 38);
			domeZ.addBox(ox(sx, 7.0F), ox(sy, 7.0F), oxOffset(sz, 16.0F, 3.0F), 7, 7, 3);
			oct.addChild(domeZ);

			// 4. 天然外生硅晶/烟石英尖簇（每瓣 1 主晶刺 + 1 副晶芽，错落长短避免机械感）
			ModelRenderer mainSpire = new ModelRenderer(this, 0, 52);
			mainSpire.setRotationPoint(sx * 11.2F, sy * 11.2F, sz * 11.2F);
			mainSpire.addBox(-2.5F, -8.8F, -2.5F, 5, 10, 5);
			// 沿八分球体对角方向朝外斜生，略带天然不对称偏角
			mainSpire.rotateAngleZ = -sx * sy * (0.76F + (i % 2) * 0.08F);
			mainSpire.rotateAngleX =  sz * sy * (0.62F + ((i + 1) % 3) * 0.06F);
			if(sy > 0) {
				mainSpire.rotateAngleZ = sx * (2.36F - (i % 2) * 0.08F);
				mainSpire.rotateAngleX = -sz * (0.62F + ((i + 1) % 3) * 0.06F);
			}
			oct.addChild(mainSpire);

			ModelRenderer sideBud = new ModelRenderer(this, 20, 52);
			sideBud.setRotationPoint(sx * 14.5F, sy * 6.5F, sz * 9.5F);
			sideBud.addBox(-2.0F, -5.5F, -2.0F, 4, 6, 4);
			sideBud.rotateAngleZ = (sy > 0) ? (sx * 1.92F) : (-sx * 1.18F);
			sideBud.rotateAngleX = (sy > 0) ? (-sz * 0.45F) : (sz * 0.52F);
			oct.addChild(sideBud);
		}

		// ---- 内核：裂壳后暴露的球状原矿硅晶核 ----
		this.corePivot = new ModelRenderer(this, 0, 0);
		this.corePivot.setRotationPoint(0.0F, CENTER_Y, 0.0F);

		this.coreCluster = new ModelRenderer(this, 0, 0);
		this.coreCluster.setRotationPoint(0.0F, 0.0F, 0.0F);
		this.corePivot.addChild(this.coreCluster);

		ModelRenderer coreMain = new ModelRenderer(this, 0, 68);
		coreMain.addBox(-6.0F, -6.0F, -6.0F, 12, 12, 12);
		this.coreCluster.addChild(coreMain);

		ModelRenderer coreLobeX = new ModelRenderer(this, 0, 92);
		coreLobeX.addBox(-7.5F, -4.5F, -4.5F, 15, 9, 9);
		this.coreCluster.addChild(coreLobeX);

		ModelRenderer coreLobeY = new ModelRenderer(this, 0, 92);
		coreLobeY.addBox(-4.5F, -7.5F, -4.5F, 9, 15, 9);
		this.coreCluster.addChild(coreLobeY);

		ModelRenderer coreLobeZ = new ModelRenderer(this, 0, 92);
		coreLobeZ.addBox(-4.5F, -4.5F, -7.5F, 9, 9, 15);
		this.coreCluster.addChild(coreLobeZ);
	}

	private static float ox(int sign, float size) {
		return sign > 0 ? SEAM_GAP : -(SEAM_GAP + size);
	}

	private static float oxOffset(int sign, float dist, float size) {
		return sign > 0 ? (SEAM_GAP + dist) : -(SEAM_GAP + dist + size);
	}

	@Override
	public void setLivingAnimations(EntityLivingBase entity, float limbSwing, float limbSwingAmount, float partialTicks) {
		this.renderPartialTicks = partialTicks;
	}

	@Override
	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks,
			float netHeadYaw, float headPitch, float scaleFactor, Entity entity) {
		float roll = ageInTicks * 0.08F;
		float bloom = 0.0F;
		float pulse = ageInTicks * 0.16F;
		byte state = EntitySilicaWheel.STATE_CRUISE;
		boolean overloaded = false;

		if(entity instanceof EntitySilicaWheel) {
			EntitySilicaWheel w = (EntitySilicaWheel) entity;
			float pt = this.renderPartialTicks;
			roll = w.prevWheelRollAngle + (w.wheelRollAngle - w.prevWheelRollAngle) * pt;
			bloom = w.prevBloomBlend + (w.bloomBlend - w.prevBloomBlend) * pt;
			pulse = w.prevCorePulsePhase + (w.corePulsePhase - w.prevCorePulsePhase) * pt;
			state = w.getWheelState();
			overloaded = w.isOverloaded();
		}

		float smoothBloom = bloom * bloom * (3.0F - 2.0F * bloom);
		float rollRad = roll * ((float) Math.PI / 180.0F);

		// 巡游/冲锋时如巨型海底矿刺球般翻滚；裂壳时放缓稳住以暴露核心
		float rollDamp = 1.0F - smoothBloom * 0.72F;
		this.shellPivot.rotateAngleX = rollRad * rollDamp;
		this.shellPivot.rotateAngleY = MathHelper.sin(rollRad * 0.35F) * 0.28F * rollDamp;
		this.shellPivot.rotateAngleZ = MathHelper.cos(rollRad * 0.42F) * 0.24F * rollDamp;

		if(state == EntitySilicaWheel.STATE_WINDUP) {
			// 蓄力前高频岩壳震颤
			this.shellPivot.rotateAngleZ += MathHelper.sin(ageInTicks * 2.1F) * 0.085F;
			this.shellPivot.rotateAngleY += MathHelper.cos(ageInTicks * 1.9F) * 0.065F;
		}

		// 8 瓣球壳裂开位移 + 轻微外翻（像被内部压力撑裂的活体晶洞）
		float crackBase = overloaded ? 0.85F : 0.0F;
		if(state == EntitySilicaWheel.STATE_WINDUP) {
			crackBase += 0.9F + MathHelper.sin(ageInTicks * 1.8F) * 0.35F;
		}
		float splitDist = crackBase + smoothBloom * 6.8F;
		float peelAngle = smoothBloom * 0.28F;

		for(int i = 0; i < OCTANTS; i++) {
			int sx = OCTANT_SIGNS[i][0];
			int sy = OCTANT_SIGNS[i][1];
			int sz = OCTANT_SIGNS[i][2];
			ModelRenderer oct = this.octantPlates[i];
			float breath = MathHelper.sin(pulse * 1.1F + i * 0.75F) * (overloaded ? 0.35F : 0.16F);
			float d = splitDist + breath;
			oct.rotationPointX = sx * d;
			oct.rotationPointY = sy * d;
			oct.rotationPointZ = sz * d;
			oct.rotateAngleX = sy * sz * peelAngle;
			oct.rotateAngleZ = -sx * sy * peelAngle;
			oct.rotateAngleY = 0.0F;
		}

		// 内部硅晶核缓慢蠕动自转与脉动膨胀
		this.coreCluster.rotateAngleX = pulse * 0.38F;
		this.coreCluster.rotateAngleY = pulse * 0.52F;
		this.coreCluster.rotateAngleZ = pulse * 0.24F;

		float coreScale = 0.92F + MathHelper.sin(pulse * 1.8F) * 0.06F + smoothBloom * 0.40F;
		if(state == EntitySilicaWheel.STATE_WINDUP) {
			coreScale += 0.12F;
		}
		if(overloaded) {
			coreScale += 0.10F;
		}
		this.currentCoreScale = coreScale;
	}

	@Override
	public void render(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
			float netHeadYaw, float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entity);

		this.shellPivot.render(scale);

		GL11.glPushMatrix();
		GL11.glTranslatef(0.0F, CENTER_Y * scale, 0.0F);
		GL11.glScalef(this.currentCoreScale, this.currentCoreScale, this.currentCoreScale);
		GL11.glTranslatef(0.0F, -CENTER_Y * scale, 0.0F);
		this.corePivot.render(scale);
		GL11.glPopMatrix();
	}
}
