package com.makentmgreatagain.client;

import com.makentmgreatagain.europa.entity.EntityBoneSpider;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;

/**
 * 「骨棘酸蛛」(Bone-Spined Acid Spider) 高脚重棘异虫模型：
 * <ul>
 *   <li>实际渲染包络约 <b>2.4 格宽 × 2.5 格高</b>（以地面 Y=24 为基准，腿跨 ±19 px，背棘最高达 Y=-16）；</li>
 *   <li>8 条两段式关节长肢（股节上拱 + 胫节带骨护膝斜插地面），交替步态清晰流畅；</li>
 *   <li>高耸带 7 根磷化骨棘的巨型腹甲，支持骨刺齐射前摇抬腹炸刺、螯肢张合撕咬以及狂暴断棘表现。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class ModelBoneSpider extends ModelBase {

	private final ModelRenderer bodyRoot;
	private final ModelRenderer thorax;
	private final ModelRenderer thoraxPlate;
	private final ModelRenderer head;
	private final ModelRenderer browCrest;
	private final ModelRenderer fangLeft;
	private final ModelRenderer fangRight;
	private final ModelRenderer palpLeft;
	private final ModelRenderer palpRight;

	private final ModelRenderer abdomen;
	private final ModelRenderer spineCenterRear;
	private final ModelRenderer spineCenterMid;
	private final ModelRenderer spineCenterFront;
	private final ModelRenderer spineSideL1;
	private final ModelRenderer spineSideR1;
	private final ModelRenderer spineSideL2;
	private final ModelRenderer spineSideR2;

	private final ModelRenderer[] legHipL   = new ModelRenderer[4];
	private final ModelRenderer[] legUpperL = new ModelRenderer[4];
	private final ModelRenderer[] legLowerL = new ModelRenderer[4];
	private final ModelRenderer[] legHipR   = new ModelRenderer[4];
	private final ModelRenderer[] legUpperR = new ModelRenderer[4];
	private final ModelRenderer[] legLowerR = new ModelRenderer[4];

	private static final float[] LEG_BASE_YAW = EntityBoneSpider.LEG_BASE_YAW_SHARED;
	private static final float[] LEG_X_OFF    = EntityBoneSpider.LEG_X_OFF_SHARED;
	private static final float[] LEG_Z_OFF    = EntityBoneSpider.LEG_Z_OFF_SHARED;

	private static final float LEG_L1 = 13.5F;
	private static final float LEG_L2 = 26.0F;
	private static final float HALF_PI = (float) (Math.PI * 0.5D);
	private final float[] ikAnglesOut = new float[2];
	private final double[] tmpBasis = new double[9];

	public ModelBoneSpider() {
		this.textureWidth = 128;
		this.textureHeight = 128;

		// 整体躯干锚点（使外张 31° 的高拱蛛足爪尖精准贴地 Y=24.0）
		this.bodyRoot = new ModelRenderer(this, 0, 0);
		this.bodyRoot.setRotationPoint(0.0F, 9.0F, 0.0F);

		// 胸甲主体略前移至 z=-3，使整只巨蛛重心居中于 8 条足支撑包络正中央
		this.thorax = new ModelRenderer(this, 0, 0);
		this.thorax.addBox(-6.0F, -4.0F, -7.0F, 12, 8, 14);
		this.thorax.setRotationPoint(0.0F, 0.0F, -3.0F);
		this.bodyRoot.addChild(this.thorax);

		// 胸背磷骨甲棱
		this.thoraxPlate = new ModelRenderer(this, 56, 0);
		this.thoraxPlate.addBox(-4.5F, -6.5F, -5.0F, 9, 3, 10);
		this.thorax.addChild(this.thoraxPlate);

		// 头部与六眼眉棱（带自发光复眼区域）
		this.head = new ModelRenderer(this, 0, 26);
		this.head.addBox(-5.0F, -3.5F, -8.0F, 10, 7, 8);
		this.head.setRotationPoint(0.0F, 1.0F, -7.0F);
		this.thorax.addChild(this.head);

		this.browCrest = new ModelRenderer(this, 40, 26);
		this.browCrest.addBox(-5.5F, -5.0F, -7.5F, 11, 2, 5);
		this.head.addChild(this.browCrest);

		// 一对惨白锯齿骨螯肢
		this.fangLeft = new ModelRenderer(this, 0, 88);
		this.fangLeft.addBox(-1.2F, 0.0F, -3.5F, 2, 7, 3);
		this.fangLeft.setRotationPoint(2.6F, 1.5F, -7.2F);
		this.fangLeft.rotateAngleX = -0.35F;
		this.fangLeft.rotateAngleZ = -0.18F;
		this.head.addChild(this.fangLeft);

		this.fangRight = new ModelRenderer(this, 0, 88);
		this.fangRight.mirror = true;
		this.fangRight.addBox(-0.8F, 0.0F, -3.5F, 2, 7, 3);
		this.fangRight.setRotationPoint(-2.6F, 1.5F, -7.2F);
		this.fangRight.rotateAngleX = -0.35F;
		this.fangRight.rotateAngleZ = 0.18F;
		this.head.addChild(this.fangRight);

		// 触须前肢
		this.palpLeft = new ModelRenderer(this, 14, 88);
		this.palpLeft.addBox(-1.0F, -1.0F, -6.0F, 2, 2, 6);
		this.palpLeft.setRotationPoint(4.8F, 1.5F, -5.5F);
		this.palpLeft.rotateAngleY = -0.25F;
		this.palpLeft.rotateAngleX = 0.28F;
		this.head.addChild(this.palpLeft);

		this.palpRight = new ModelRenderer(this, 14, 88);
		this.palpRight.mirror = true;
		this.palpRight.addBox(-1.0F, -1.0F, -6.0F, 2, 2, 6);
		this.palpRight.setRotationPoint(-4.8F, 1.5F, -5.5F);
		this.palpRight.rotateAngleY = 0.25F;
		this.palpRight.rotateAngleX = 0.28F;
		this.head.addChild(this.palpRight);

		// 高耸重甲腹部（宽 16 × 高 12 × 长 18，略微上翘）
		this.abdomen = new ModelRenderer(this, 0, 44);
		this.abdomen.addBox(-8.0F, -8.0F, 0.0F, 16, 12, 18);
		this.abdomen.setRotationPoint(0.0F, -1.5F, 5.0F);
		this.abdomen.rotateAngleX = 0.22F;
		this.thorax.addChild(this.abdomen);

		// 7 根巨型惨白磷化背棘（位于纹理下半骨质区域 y=80..124）
		this.spineCenterFront = new ModelRenderer(this, 36, 80);
		this.spineCenterFront.addBox(-1.5F, -12.0F, -1.5F, 3, 12, 3);
		this.spineCenterFront.setRotationPoint(0.0F, -7.0F, 4.0F);
		this.spineCenterFront.rotateAngleX = -0.18F;
		this.abdomen.addChild(this.spineCenterFront);

		this.spineCenterMid = new ModelRenderer(this, 50, 76);
		this.spineCenterMid.addBox(-2.0F, -16.0F, -2.0F, 4, 16, 4);
		this.spineCenterMid.setRotationPoint(0.0F, -7.5F, 9.5F);
		this.spineCenterMid.rotateAngleX = -0.30F;
		this.abdomen.addChild(this.spineCenterMid);

		this.spineCenterRear = new ModelRenderer(this, 36, 80);
		this.spineCenterRear.addBox(-1.5F, -11.0F, -1.5F, 3, 11, 3);
		this.spineCenterRear.setRotationPoint(0.0F, -6.5F, 14.5F);
		this.spineCenterRear.rotateAngleX = -0.48F;
		this.abdomen.addChild(this.spineCenterRear);

		// 两侧对称肋刺（向外张开，增强 2.4 格宽轮廓压迫感）
		this.spineSideL1 = new ModelRenderer(this, 68, 82);
		this.spineSideL1.addBox(-1.5F, -11.0F, -1.5F, 3, 11, 3);
		this.spineSideL1.setRotationPoint(6.2F, -5.5F, 6.0F);
		this.spineSideL1.rotateAngleZ = 0.58F;
		this.spineSideL1.rotateAngleX = -0.15F;
		this.abdomen.addChild(this.spineSideL1);

		this.spineSideR1 = new ModelRenderer(this, 68, 82);
		this.spineSideR1.mirror = true;
		this.spineSideR1.addBox(-1.5F, -11.0F, -1.5F, 3, 11, 3);
		this.spineSideR1.setRotationPoint(-6.2F, -5.5F, 6.0F);
		this.spineSideR1.rotateAngleZ = -0.58F;
		this.spineSideR1.rotateAngleX = -0.15F;
		this.abdomen.addChild(this.spineSideR1);

		this.spineSideL2 = new ModelRenderer(this, 68, 82);
		this.spineSideL2.addBox(-1.5F, -10.0F, -1.5F, 3, 10, 3);
		this.spineSideL2.setRotationPoint(6.5F, -5.0F, 12.5F);
		this.spineSideL2.rotateAngleZ = 0.68F;
		this.spineSideL2.rotateAngleX = -0.32F;
		this.abdomen.addChild(this.spineSideL2);

		this.spineSideR2 = new ModelRenderer(this, 68, 82);
		this.spineSideR2.mirror = true;
		this.spineSideR2.addBox(-1.5F, -10.0F, -1.5F, 3, 10, 3);
		this.spineSideR2.setRotationPoint(-6.5F, -5.0F, 12.5F);
		this.spineSideR2.rotateAngleZ = -0.68F;
		this.spineSideR2.rotateAngleX = -0.32F;
		this.abdomen.addChild(this.spineSideR2);

		// 8 条三节点髋-股-胫高脚节肢：
		// legHip 只绕 Y 轴水平展角/迈步，legUpper/legLower 只在各自径向竖直平面绕 Z 轴抬落，
		// 彻底规避 MC 1.7.10 ModelRenderer 先 Z 后 Y 欧拉角导致的前后足侧向扭转与腿位畸变！
		for(int i = 0; i < 4; i++) {
			// 左侧腿 (+X)
			ModelRenderer hL = new ModelRenderer(this, 70, 20);
			hL.setRotationPoint(LEG_X_OFF[i], 0.5F, LEG_Z_OFF[i]);

			ModelRenderer uL = new ModelRenderer(this, 70, 20);
			uL.addBox(0.0F, -1.5F, -1.5F, 14, 3, 3);
			uL.setRotationPoint(0.0F, 0.0F, 0.0F);
			// 膝部白骨护棘：严格置于股节顶面 y=-1.5 之上，零重叠
			ModelRenderer kneeL = new ModelRenderer(this, 84, 82);
			kneeL.addBox(11.4F, -5.5F, -1.0F, 2, 4, 2);
			uL.addChild(kneeL);

			ModelRenderer lL = new ModelRenderer(this, 70, 30);
			lL.addBox(-1.0F, 0.0F, -1.0F, 2, 22, 2);
			lL.setRotationPoint(13.5F, 0.2F, 0.0F);
			// 胫尖骨爪：严格接续在胫节底端 y=22.0 之下，零穿模
			ModelRenderer clawL = new ModelRenderer(this, 84, 92);
			clawL.addBox(-1.0F, 22.0F, -1.0F, 2, 4, 2);
			lL.addChild(clawL);
			uL.addChild(lL);
			hL.addChild(uL);

			this.legHipL[i] = hL;
			this.legUpperL[i] = uL;
			this.legLowerL[i] = lL;
			this.thorax.addChild(hL);

			// 右侧腿 (-X)
			ModelRenderer hR = new ModelRenderer(this, 70, 20);
			hR.setRotationPoint(-LEG_X_OFF[i], 0.5F, LEG_Z_OFF[i]);

			ModelRenderer uR = new ModelRenderer(this, 70, 20);
			uR.mirror = true;
			uR.addBox(-14.0F, -1.5F, -1.5F, 14, 3, 3);
			uR.setRotationPoint(0.0F, 0.0F, 0.0F);
			ModelRenderer kneeR = new ModelRenderer(this, 84, 82);
			kneeR.mirror = true;
			kneeR.addBox(-13.4F, -5.5F, -1.0F, 2, 4, 2);
			uR.addChild(kneeR);

			ModelRenderer lR = new ModelRenderer(this, 70, 30);
			lR.mirror = true;
			lR.addBox(-1.0F, 0.0F, -1.0F, 2, 22, 2);
			lR.setRotationPoint(-13.5F, 0.2F, 0.0F);
			ModelRenderer clawR = new ModelRenderer(this, 84, 92);
			clawR.mirror = true;
			clawR.addBox(-1.0F, 22.0F, -1.0F, 2, 4, 2);
			lR.addChild(clawR);
			uR.addChild(lR);
			hR.addChild(uR);

			this.legHipR[i] = hR;
			this.legUpperR[i] = uR;
			this.legLowerR[i] = lR;
			this.thorax.addChild(hR);
		}
	}

	@Override
	public void render(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
			float netHeadYaw, float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entity);
		this.bodyRoot.render(scale);
	}

	@Override
	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks,
			float netHeadYaw, float headPitch, float scale, Entity entity) {
		boolean enraged = false;
		int volleyTicks = 0;
		int biteTicks = 0;
		boolean lunging = false;
		float pt = 0.0F;
		EntityBoneSpider sp = null;

		if(entity instanceof EntityBoneSpider) {
			sp = (EntityBoneSpider) entity;
			enraged = sp.isEnraged();
			volleyTicks = sp.getVolleyAnimTicks();
			biteTicks = sp.getBiteAnimTicks();
			lunging = sp.isLunging();
			pt = sp.getRenderPartialTicks();
		}

		// 轻柔低幅呼吸（躯干偏移反向同步给 8 足世界 IK，使已着岩爪尖纹丝不动）
		float breathe = MathHelper.sin(ageInTicks * (enraged ? 0.22F : 0.11F)) * 0.35F;
		float baseBodyY = 9.0F;
		this.bodyRoot.rotationPointY = baseBodyY + breathe;

		float segHeadOff = sp != null ? sp.getSegHeadPitchOffset(pt) : 0.0F;
		float segAbdOff  = sp != null ? sp.getSegAbdPitchOffset(pt)  : 0.0F;

		this.thorax.rotateAngleX = lunging ? -0.18F : 0.0F;
		this.thorax.rotateAngleY = 0.0F;
		this.thorax.rotateAngleZ = 0.0F;

		// 3D 正交基投影头部追踪（在平地、45° 山坡、90° 绝壁上都能准确转头注视目标且不穿岩）
		if(sp != null && sp.ticksExisted > 0) {
			sp.getInterpolatedBasis(pt, this.tmpBasis);
			double rx = this.tmpBasis[0], ry = this.tmpBasis[1], rz = this.tmpBasis[2];
			double ux = this.tmpBasis[3], uy = this.tmpBasis[4], uz = this.tmpBasis[5];
			double fx = this.tmpBasis[6], fy = this.tmpBasis[7], fz = this.tmpBasis[8];

			float yawHeadDeg = sp.prevRotationYawHead + EntityBoneSpider.wrapDegrees(sp.rotationYawHead - sp.prevRotationYawHead) * pt;
			float pitchDeg = sp.prevRotationPitch + (sp.rotationPitch - sp.prevRotationPitch) * pt;
			float yawRad = yawHeadDeg * 0.017453292F;
			float pitchRad = pitchDeg * 0.017453292F;
			float cosP = MathHelper.cos(pitchRad);
			double lx = -MathHelper.sin(yawRad) * cosP;
			double ly = -MathHelper.sin(pitchRad);
			double lz =  MathHelper.cos(yawRad) * cosP;

			double lFwd   = lx * fx + ly * fy + lz * fz;
			double lRight = lx * rx + ly * ry + lz * rz;
			double lUp    = lx * ux + ly * uy + lz * uz;

			float localHeadYaw = (float) Math.atan2(lRight, Math.max(0.25D, lFwd));
			float horizLen = (float) Math.sqrt(lFwd * lFwd + lRight * lRight);
			float localHeadPitch = -(float) Math.atan2(lUp, Math.max(0.25F, horizLen)) + segHeadOff * 0.80F;

			this.head.rotateAngleY = MathHelper.clamp_float(localHeadYaw, -0.60F, 0.60F);
			this.head.rotateAngleX = MathHelper.clamp_float(localHeadPitch, -0.50F, 0.25F);
		} else {
			this.head.rotateAngleY = MathHelper.clamp_float(netHeadYaw * 0.017453292F, -0.60F, 0.60F);
			this.head.rotateAngleX = MathHelper.clamp_float(headPitch * 0.017453292F, -0.40F, 0.45F);
		}

		// 螯肢撕咬张合 + 触须微摆
		float bitePhase = biteTicks > 0 ? MathHelper.sin((biteTicks / 12.0F) * (float) Math.PI) : 0.0F;
		float idleFang = MathHelper.sin(ageInTicks * 0.16F) * 0.08F;
		this.fangLeft.rotateAngleZ = -0.18F - bitePhase * 0.48F - idleFang;
		this.fangRight.rotateAngleZ = 0.18F + bitePhase * 0.48F + idleFang;
		this.fangLeft.rotateAngleX = -0.35F - bitePhase * 0.35F;
		this.fangRight.rotateAngleX = -0.35F - bitePhase * 0.35F;

		float palpWave = MathHelper.sin(ageInTicks * 0.22F) * 0.10F;
		this.palpLeft.rotateAngleX = 0.30F + palpWave;
		this.palpRight.rotateAngleX = 0.30F - palpWave;

		// 腹部独立贴地/贴壁弯折 + 齐射炸刺
		float volleyFactor = volleyTicks > 0 ? MathHelper.sin(Math.min(1.0F, volleyTicks / 16.0F) * (float) Math.PI * 0.5F) : 0.0F;
		float quiver = volleyTicks > 0 ? MathHelper.sin(ageInTicks * 1.9F) * 0.08F : 0.0F;
		this.abdomen.rotateAngleX = MathHelper.clamp_float(
				0.18F + segAbdOff + volleyFactor * 0.42F + MathHelper.sin(ageInTicks * 0.11F) * 0.035F,
				-0.30F, 0.78F);
		this.abdomen.rotateAngleY = 0.0F;
		this.abdomen.rotateAngleZ = quiver;

		// 狂暴态中央最大背棘已崩断半截
		this.spineCenterMid.isHidden = enraged;
		this.spineSideL1.rotateAngleZ = 0.58F + volleyFactor * 0.28F;
		this.spineSideR1.rotateAngleZ = -0.58F - volleyFactor * 0.28F;
		this.spineSideL2.rotateAngleZ = 0.68F + volleyFactor * 0.30F;
		this.spineSideR2.rotateAngleZ = -0.68F - volleyFactor * 0.30F;

		// =====================================================================
		// 8 足真实 3D 世界坐标 -> 精确 3 关节逆向运动学（Hip.Y + Femur.Z + Tibia.Z）
		// =====================================================================
		if(sp != null && sp.hasProceduralLegsReady() && sp.ticksExisted > 0) {
			double rx = this.tmpBasis[0], ry = this.tmpBasis[1], rz = this.tmpBasis[2];
			double ux = this.tmpBasis[3], uy = this.tmpBasis[4], uz = this.tmpBasis[5];
			double fx = this.tmpBasis[6], fy = this.tmpBasis[7], fz = this.tmpBasis[8];

			double ex = sp.lastTickPosX + (sp.posX - sp.lastTickPosX) * pt;
			double ey = sp.lastTickPosY + (sp.posY - sp.lastTickPosY) * pt;
			double ez = sp.lastTickPosZ + (sp.posZ - sp.lastTickPosZ) * pt;
			double pivotY = sp.height * 0.5D;
			double cx = ex;
			double cy = ey + pivotY;
			double cz = ez;
			double hipUpFromPivot = ((24.0D - (baseBodyY + breathe + 0.5D)) * 0.0625D) - pivotY;

			for(int i = 0; i < 4; i++) {
				float rearLiftPx = (i == 0) ? (lunging ? 12.0F : volleyFactor * 7.5F) : 0.0F;

				// ---- 左侧第 i 条腿（索引 i，向外为 -R） ----
				double rightOffL = (-LEG_X_OFF[i]) * 0.0625D;
				double fwdOffL = (-(LEG_Z_OFF[i] - 3.0D)) * 0.0625D;
				double hLx = cx + rx * rightOffL + ux * hipUpFromPivot + fx * fwdOffL;
				double hLy = cy + ry * rightOffL + uy * hipUpFromPivot + fy * fwdOffL;
				double hLz = cz + rz * rightOffL + uz * hipUpFromPivot + fz * fwdOffL;

				double dLx = sp.getFootWorldX(i, pt) - hLx;
				double dLy = sp.getFootWorldY(i, pt) - hLy;
				double dLz = sp.getFootWorldZ(i, pt) - hLz;

				double outL = (-(dLx * rx + dLy * ry + dLz * rz)) * 16.0D;
				double fwdL = (dLx * fx + dLy * fy + dLz * fz) * 16.0D;
				double dnL  = (-(dLx * ux + dLy * uy + dLz * uz)) * 16.0D - rearLiftPx;

				float yawL = (float) Math.atan2(fwdL, Math.max(4.0D, outL));
				yawL = MathHelper.clamp_float(yawL, LEG_BASE_YAW[i] - 0.65F, LEG_BASE_YAW[i] + 0.65F);
				float radL = (float) Math.sqrt(Math.max(0.0D, outL) * Math.max(0.0D, outL) + fwdL * fwdL);

				solveTwoBoneLegIK(radL, (float) dnL, this.ikAnglesOut);
				this.legHipL[i].rotateAngleY   = yawL;
				this.legUpperL[i].rotateAngleZ = this.ikAnglesOut[0];
				this.legLowerL[i].rotateAngleZ = this.ikAnglesOut[1];

				// ---- 右侧第 i 条腿（索引 4 + i，向外为 +R） ----
				double rightOffR = LEG_X_OFF[i] * 0.0625D;
				double hRx = cx + rx * rightOffR + ux * hipUpFromPivot + fx * fwdOffL;
				double hRy = cy + ry * rightOffR + uy * hipUpFromPivot + fy * fwdOffL;
				double hRz = cz + rz * rightOffR + uz * hipUpFromPivot + fz * fwdOffL;

				double dRx = sp.getFootWorldX(4 + i, pt) - hRx;
				double dRy = sp.getFootWorldY(4 + i, pt) - hRy;
				double dRz = sp.getFootWorldZ(4 + i, pt) - hRz;

				double outR = (dRx * rx + dRy * ry + dRz * rz) * 16.0D;
				double fwdR = (dRx * fx + dRy * fy + dRz * fz) * 16.0D;
				double dnR  = (-(dRx * ux + dRy * uy + dRz * uz)) * 16.0D - rearLiftPx;

				float yawR = -(float) Math.atan2(fwdR, Math.max(4.0D, outR));
				yawR = MathHelper.clamp_float(yawR, -LEG_BASE_YAW[i] - 0.65F, -LEG_BASE_YAW[i] + 0.65F);
				float radR = (float) Math.sqrt(Math.max(0.0D, outR) * Math.max(0.0D, outR) + fwdR * fwdR);

				solveTwoBoneLegIK(radR, (float) dnR, this.ikAnglesOut);
				this.legHipR[i].rotateAngleY   = yawR;
				this.legUpperR[i].rotateAngleZ = -this.ikAnglesOut[0];
				this.legLowerR[i].rotateAngleZ = -this.ikAnglesOut[1];
			}
		} else {
			// GUI 预览或首帧兜底：标准平稳站姿
			solveTwoBoneLegIK(19.5F, 14.5F, this.ikAnglesOut);
			for(int i = 0; i < 4; i++) {
				this.legHipL[i].rotateAngleY   = LEG_BASE_YAW[i];
				this.legUpperL[i].rotateAngleZ = this.ikAnglesOut[0];
				this.legLowerL[i].rotateAngleZ = this.ikAnglesOut[1];

				this.legHipR[i].rotateAngleY   = -LEG_BASE_YAW[i];
				this.legUpperR[i].rotateAngleZ = -this.ikAnglesOut[0];
				this.legLowerR[i].rotateAngleZ = -this.ikAnglesOut[1];
			}
		}
	}

	/**
	 * 左侧腿径向平面 (R 向外, H 向下) 的精确解析 2-Bone 逆向运动学（余弦定理）：
	 * <ul>
	 *   <li>股节 {@code L1=13.5} 从 (0,0) 沿 +R 旋转 {@code theta1}（膝盖向上拱起，取负值）；</li>
	 *   <li>胫节+骨爪 {@code L2=26.0} 从膝端沿 +H 旋转 {@code theta1 + theta2}，爪尖精确命中 (targetR, targetH)。</li>
	 * </ul>
	 */
	private static void solveTwoBoneLegIK(float targetR, float targetH, float[] outAngles) {
		float r = Math.max(8.5F, targetR);
		float h = targetH;

		float distSq = r * r + h * h;
		float dist = MathHelper.sqrt_float(distSq);
		float minDist = 14.5F;
		float maxDist = LEG_L1 + LEG_L2 - 1.2F; // 38.3 px，保留微屈避免奇异点僵直
		if(dist < minDist) {
			float s = minDist / Math.max(0.01F, dist);
			r *= s;
			h *= s;
			dist = minDist;
			distSq = dist * dist;
		} else if(dist > maxDist) {
			float s = maxDist / dist;
			r *= s;
			h *= s;
			dist = maxDist;
			distSq = dist * dist;
		}

		float gamma = (float) Math.atan2(h, r);
		float cosBeta = (LEG_L1 * LEG_L1 + distSq - LEG_L2 * LEG_L2) / (2.0F * LEG_L1 * dist);
		cosBeta = MathHelper.clamp_float(cosBeta, -0.999F, 0.999F);
		float beta = (float) Math.acos(cosBeta);

		// 膝盖始终向上（-H 侧）高拱
		float theta1 = MathHelper.clamp_float(gamma - beta, -1.38F, 0.45F);
		float kneeR = LEG_L1 * MathHelper.cos(theta1);
		float kneeH = LEG_L1 * MathHelper.sin(theta1);
		float alpha = (float) Math.atan2(h - kneeH, r - kneeR);
		float theta2 = alpha - theta1 - HALF_PI;

		outAngles[0] = theta1;
		outAngles[1] = theta2;
	}
}
