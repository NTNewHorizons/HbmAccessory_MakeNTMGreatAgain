package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.util.MathHelper;

/**
 * 「渊底酸蜈」(Abyssal Acid Centipede) HBM 异虫风叠瓦重甲多体节 3D 模型（128×128）：
 * <ul>
 *   <li><b>节间束腰 + 叠瓦拱形背甲</b>：较窄的深色环形软甲节间轴（7×4×14px）隐藏于叠瓦背甲之下，
 *       彻底消除扁平大木块拼接感，同时在 90° 爬墙弯折时依然严密无缝；</li>
 *   <li><b>四层立体背甲轮廓</b>：微后倾叠瓦主背甲 + 拱起背脊冠 + 双列锯齿骨脊 + 外倾侧胸护板与后掠侧棘，
 *       彻底告别平板方砖感且杜绝相邻背甲 Z-fighting；</li>
 *   <li><b>生物异律宽窄变化 + 首尾渐收</b>：颈节与尾前节平滑收窄、中段体节交错宽窄起伏；</li>
 *   <li><b>三段式镰刀步足（每节 2 对）</b>：高拱股节 + 斜伸胫节 + 贴地尖爪跗节，呈真实蜈蚣行波步态；</li>
 *   <li><b>雕塑化重甲头尾</b>：双段弧形毒颚钳 + 三段挥动长触须 + 渐收尾甲 + 双段分叉弧形尾钳。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class ModelSeabedCentipede extends ModelBase {

	// ---- 头部组件 ----
	private final ModelRenderer headRoot;
	private final ModelRenderer headBase;
	private final ModelRenderer headCrown;
	private final ModelRenderer headNeck;
	private final ModelRenderer jawBaseLeft;
	private final ModelRenderer jawTipLeft;
	private final ModelRenderer jawBaseRight;
	private final ModelRenderer jawTipRight;
	private final ModelRenderer antBaseLeft;
	private final ModelRenderer antMidLeft;
	private final ModelRenderer antTipLeft;
	private final ModelRenderer antBaseRight;
	private final ModelRenderer antMidRight;
	private final ModelRenderer antTipRight;

	// ---- 中段体节组件 ----
	private final ModelRenderer jointCore;
	private final ModelRenderer ventralPlate;
	private final ModelRenderer tergitePivot;
	private final ModelRenderer tergiteBase;
	private final ModelRenderer tergiteCrown;
	private final ModelRenderer keelLeft;
	private final ModelRenderer keelRight;
	private final ModelRenderer flankLeft;
	private final ModelRenderer flankRight;
	private final ModelRenderer spurLeft;
	private final ModelRenderer spurRight;

	// ---- 尾部组件 ----
	private final ModelRenderer tailRoot;
	private final ModelRenderer tailSocket;
	private final ModelRenderer tailBase;
	private final ModelRenderer tailCrown;
	private final ModelRenderer tailTip;
	private final ModelRenderer cerciBaseLeft;
	private final ModelRenderer cerciTipLeft;
	private final ModelRenderer cerciBaseRight;
	private final ModelRenderer cerciTipRight;

	// ---- 三段式镰刀步足 ----
	private final ModelRenderer legFemurLeft;
	private final ModelRenderer legTibiaLeft;
	private final ModelRenderer legTarsusLeft;
	private final ModelRenderer legFemurRight;
	private final ModelRenderer legTibiaRight;
	private final ModelRenderer legTarsusRight;

	public ModelSeabedCentipede() {
		this.textureWidth = 128;
		this.textureHeight = 128;

		// =====================================================================
		// 1. 重甲头部（含后延颈轴 z=+2..+8 与第 1 节无缝咬合）
		// =====================================================================
		this.headRoot = new ModelRenderer(this, 0, 0);
		this.headRoot.setRotationPoint(0.0F, 0.0F, 0.0F);

		this.headBase = new ModelRenderer(this, 0, 36);
		this.headBase.addBox(-4.5F, -1.6F, -5.0F, 9, 4, 10);
		this.headBase.setRotationPoint(0.0F, 0.3F, 0.5F);
		this.headRoot.addChild(this.headBase);

		this.headCrown = new ModelRenderer(this, 40, 36);
		this.headCrown.addBox(-5.5F, -3.4F, -5.4F, 11, 3, 9);
		this.headCrown.setRotationPoint(0.0F, -0.2F, 0.8F);
		this.headCrown.rotateAngleX = 0.06F;
		this.headRoot.addChild(this.headCrown);

		this.headNeck = new ModelRenderer(this, 82, 36);
		this.headNeck.addBox(-3.0F, -1.2F, 2.5F, 6, 3, 3);
		this.headNeck.setRotationPoint(0.0F, 0.2F, 0.5F);
		this.headRoot.addChild(this.headNeck);

		// 双段弯钩毒颚钳（左/右）
		this.jawBaseLeft = new ModelRenderer(this, 0, 54);
		this.jawBaseLeft.addBox(-1.0F, -1.0F, -4.0F, 2, 2, 4);
		this.jawBaseLeft.setRotationPoint(3.4F, 1.0F, -4.6F);
		this.headRoot.addChild(this.jawBaseLeft);

		this.jawTipLeft = new ModelRenderer(this, 14, 54);
		this.jawTipLeft.addBox(-0.5F, -1.0F, -4.0F, 1, 2, 4);
		this.jawTipLeft.setRotationPoint(0.3F, 0.1F, -3.6F);
		this.jawTipLeft.rotateAngleY = 0.56F;
		this.jawBaseLeft.addChild(this.jawTipLeft);

		this.jawBaseRight = new ModelRenderer(this, 0, 54);
		this.jawBaseRight.mirror = true;
		this.jawBaseRight.addBox(-1.0F, -1.0F, -4.0F, 2, 2, 4);
		this.jawBaseRight.setRotationPoint(-3.4F, 1.0F, -4.6F);
		this.headRoot.addChild(this.jawBaseRight);

		this.jawTipRight = new ModelRenderer(this, 14, 54);
		this.jawTipRight.mirror = true;
		this.jawTipRight.addBox(-0.5F, -1.0F, -4.0F, 1, 2, 4);
		this.jawTipRight.setRotationPoint(-0.3F, 0.1F, -3.6F);
		this.jawTipRight.rotateAngleY = -0.56F;
		this.jawBaseRight.addChild(this.jawTipRight);

		// 三段长挥动触须（左/右）
		this.antBaseLeft = new ModelRenderer(this, 26, 54);
		this.antBaseLeft.addBox(-0.5F, -0.5F, -4.0F, 1, 1, 4);
		this.antBaseLeft.setRotationPoint(2.8F, -2.0F, -4.8F);
		this.headRoot.addChild(this.antBaseLeft);

		this.antMidLeft = new ModelRenderer(this, 38, 54);
		this.antMidLeft.addBox(-0.5F, -0.5F, -4.0F, 1, 1, 4);
		this.antMidLeft.setRotationPoint(0.0F, 0.0F, -3.7F);
		this.antBaseLeft.addChild(this.antMidLeft);

		this.antTipLeft = new ModelRenderer(this, 50, 54);
		this.antTipLeft.addBox(-0.5F, -0.5F, -3.0F, 1, 1, 3);
		this.antTipLeft.setRotationPoint(0.0F, 0.0F, -3.7F);
		this.antMidLeft.addChild(this.antTipLeft);

		this.antBaseRight = new ModelRenderer(this, 26, 54);
		this.antBaseRight.mirror = true;
		this.antBaseRight.addBox(-0.5F, -0.5F, -4.0F, 1, 1, 4);
		this.antBaseRight.setRotationPoint(-2.8F, -2.0F, -4.8F);
		this.headRoot.addChild(this.antBaseRight);

		this.antMidRight = new ModelRenderer(this, 38, 54);
		this.antMidRight.mirror = true;
		this.antMidRight.addBox(-0.5F, -0.5F, -4.0F, 1, 1, 4);
		this.antMidRight.setRotationPoint(0.0F, 0.0F, -3.7F);
		this.antBaseRight.addChild(this.antMidRight);

		this.antTipRight = new ModelRenderer(this, 50, 54);
		this.antTipRight.mirror = true;
		this.antTipRight.addBox(-0.5F, -0.5F, -3.0F, 1, 1, 3);
		this.antTipRight.setRotationPoint(0.0F, 0.0F, -3.7F);
		this.antMidRight.addChild(this.antTipRight);

		// =====================================================================
		// 2. 节间软甲轴 + 四层立体叠瓦背甲体节
		// =====================================================================
		// 较窄的深色环形节间软甲轴（7×4×14，90° 弯折无裂缝但保持显著节间束腰）
		this.jointCore = new ModelRenderer(this, 0, 0);
		this.jointCore.addBox(-3.5F, -1.0F, -7.0F, 7, 4, 14);
		this.jointCore.setRotationPoint(0.0F, 0.0F, 0.0F);

		this.ventralPlate = new ModelRenderer(this, 44, 0);
		this.ventralPlate.addBox(-2.5F, 2.8F, -5.0F, 5, 1, 10);
		this.ventralPlate.setRotationPoint(0.0F, 0.0F, 0.0F);
		this.jointCore.addChild(this.ventralPlate);

		// 微后倾叠瓦背甲组（后缘自然覆压于下一节前缘之上，消除平板 Z-fighting）
		this.tergitePivot = new ModelRenderer(this, 0, 0);
		this.tergitePivot.setRotationPoint(0.0F, -0.4F, 0.0F);
		this.tergitePivot.rotateAngleX = 0.065F;

		this.tergiteBase = new ModelRenderer(this, 0, 20);
		this.tergiteBase.addBox(-5.0F, -2.5F, -5.2F, 10, 2, 11);
		this.tergiteBase.setRotationPoint(0.0F, 0.0F, 0.0F);
		this.tergitePivot.addChild(this.tergiteBase);

		this.tergiteCrown = new ModelRenderer(this, 44, 20);
		this.tergiteCrown.addBox(-3.0F, -4.0F, -4.2F, 6, 2, 9);
		this.tergiteCrown.setRotationPoint(0.0F, 0.0F, 0.0F);
		this.tergitePivot.addChild(this.tergiteCrown);

		this.keelLeft = new ModelRenderer(this, 76, 20);
		this.keelLeft.addBox(-1.0F, -1.0F, -3.5F, 2, 1, 7);
		this.keelLeft.setRotationPoint(1.8F, -3.9F, 0.4F);
		this.keelLeft.rotateAngleZ = 0.14F;
		this.tergitePivot.addChild(this.keelLeft);

		this.keelRight = new ModelRenderer(this, 76, 20);
		this.keelRight.mirror = true;
		this.keelRight.addBox(-1.0F, -1.0F, -3.5F, 2, 1, 7);
		this.keelRight.setRotationPoint(-1.8F, -3.9F, 0.4F);
		this.keelRight.rotateAngleZ = -0.14F;
		this.tergitePivot.addChild(this.keelRight);

		// 斜切侧胸甲板（包裹两侧形成甲虫/异虫拱形断面 + 侧翼酸腺气孔）
		this.flankLeft = new ModelRenderer(this, 96, 20);
		this.flankLeft.addBox(-0.6F, -0.3F, -4.0F, 2, 3, 8);
		this.flankLeft.setRotationPoint(4.6F, -1.5F, 0.2F);
		this.flankLeft.rotateAngleZ = -0.38F;
		this.tergitePivot.addChild(this.flankLeft);

		this.flankRight = new ModelRenderer(this, 96, 20);
		this.flankRight.mirror = true;
		this.flankRight.addBox(-1.4F, -0.3F, -4.0F, 2, 3, 8);
		this.flankRight.setRotationPoint(-4.6F, -1.5F, 0.2F);
		this.flankRight.rotateAngleZ = 0.38F;
		this.tergitePivot.addChild(this.flankRight);

		// 背甲后缘外掠装甲骨棘
		this.spurLeft = new ModelRenderer(this, 76, 30);
		this.spurLeft.addBox(0.0F, -0.5F, -0.8F, 2, 1, 4);
		this.spurLeft.setRotationPoint(4.5F, -1.7F, 2.2F);
		this.spurLeft.rotateAngleY = 0.42F;
		this.spurLeft.rotateAngleZ = 0.18F;
		this.tergitePivot.addChild(this.spurLeft);

		this.spurRight = new ModelRenderer(this, 76, 30);
		this.spurRight.mirror = true;
		this.spurRight.addBox(-2.0F, -0.5F, -0.8F, 2, 1, 4);
		this.spurRight.setRotationPoint(-4.5F, -1.7F, 2.2F);
		this.spurRight.rotateAngleY = -0.42F;
		this.spurRight.rotateAngleZ = -0.18F;
		this.tergitePivot.addChild(this.spurRight);

		// =====================================================================
		// 3. 渐收尾甲 + 双段弧形分叉尾钳
		// =====================================================================
		this.tailRoot = new ModelRenderer(this, 0, 0);
		this.tailRoot.setRotationPoint(0.0F, 0.0F, 0.0F);

		this.tailSocket = new ModelRenderer(this, 0, 64);
		this.tailSocket.addBox(-3.5F, -1.0F, -7.5F, 7, 4, 6);
		this.tailSocket.setRotationPoint(0.0F, 0.0F, 0.0F);
		this.tailRoot.addChild(this.tailSocket);

		this.tailBase = new ModelRenderer(this, 28, 64);
		this.tailBase.addBox(-4.0F, -2.1F, -4.5F, 8, 3, 7);
		this.tailBase.setRotationPoint(0.0F, 0.0F, 0.0F);
		this.tailBase.rotateAngleX = 0.04F;
		this.tailRoot.addChild(this.tailBase);

		this.tailCrown = new ModelRenderer(this, 60, 64);
		this.tailCrown.addBox(-2.5F, -3.4F, -3.8F, 5, 2, 6);
		this.tailCrown.setRotationPoint(0.0F, 0.0F, 0.0F);
		this.tailCrown.rotateAngleX = 0.04F;
		this.tailRoot.addChild(this.tailCrown);

		this.tailTip = new ModelRenderer(this, 84, 64);
		this.tailTip.addBox(-3.0F, -1.6F, 1.8F, 6, 3, 4);
		this.tailTip.setRotationPoint(0.0F, 0.2F, 0.0F);
		this.tailRoot.addChild(this.tailTip);

		// 双段分叉弧形尾钳
		this.cerciBaseLeft = new ModelRenderer(this, 0, 78);
		this.cerciBaseLeft.addBox(-1.0F, -1.0F, 0.0F, 2, 2, 5);
		this.cerciBaseLeft.setRotationPoint(2.0F, -0.3F, 5.2F);
		this.tailRoot.addChild(this.cerciBaseLeft);

		this.cerciTipLeft = new ModelRenderer(this, 16, 78);
		this.cerciTipLeft.addBox(-0.5F, -0.5F, 0.0F, 1, 1, 5);
		this.cerciTipLeft.setRotationPoint(0.2F, -0.1F, 4.6F);
		this.cerciTipLeft.rotateAngleY = -0.34F;
		this.cerciTipLeft.rotateAngleX = 0.18F;
		this.cerciBaseLeft.addChild(this.cerciTipLeft);

		this.cerciBaseRight = new ModelRenderer(this, 0, 78);
		this.cerciBaseRight.mirror = true;
		this.cerciBaseRight.addBox(-1.0F, -1.0F, 0.0F, 2, 2, 5);
		this.cerciBaseRight.setRotationPoint(-2.0F, -0.3F, 5.2F);
		this.tailRoot.addChild(this.cerciBaseRight);

		this.cerciTipRight = new ModelRenderer(this, 16, 78);
		this.cerciTipRight.mirror = true;
		this.cerciTipRight.addBox(-0.5F, -0.5F, 0.0F, 1, 1, 5);
		this.cerciTipRight.setRotationPoint(-0.2F, -0.1F, 4.6F);
		this.cerciTipRight.rotateAngleY = 0.34F;
		this.cerciTipRight.rotateAngleX = 0.18F;
		this.cerciBaseRight.addChild(this.cerciTipRight);

		// =====================================================================
		// 4. 三段式高拱镰刀步足（脚尖精准落于 y ≈ +5.36px 贴地，零沉地穿模）
		// =====================================================================
		this.legFemurLeft = new ModelRenderer(this, 0, 90);
		this.legFemurLeft.addBox(0.0F, -0.5F, -0.5F, 4, 1, 1);
		this.legFemurLeft.setRotationPoint(4.4F, 1.0F, 0.0F);

		this.legTibiaLeft = new ModelRenderer(this, 12, 90);
		this.legTibiaLeft.addBox(-0.5F, 0.0F, -0.5F, 1, 4, 1);
		this.legTibiaLeft.setRotationPoint(3.6F, 0.0F, 0.0F);
		this.legFemurLeft.addChild(this.legTibiaLeft);

		this.legTarsusLeft = new ModelRenderer(this, 18, 90);
		this.legTarsusLeft.addBox(-0.5F, 0.0F, -0.5F, 1, 2, 1);
		this.legTarsusLeft.setRotationPoint(0.0F, 3.8F, 0.0F);
		this.legTibiaLeft.addChild(this.legTarsusLeft);

		this.legFemurRight = new ModelRenderer(this, 0, 90);
		this.legFemurRight.mirror = true;
		this.legFemurRight.addBox(-4.0F, -0.5F, -0.5F, 4, 1, 1);
		this.legFemurRight.setRotationPoint(-4.4F, 1.0F, 0.0F);

		this.legTibiaRight = new ModelRenderer(this, 12, 90);
		this.legTibiaRight.mirror = true;
		this.legTibiaRight.addBox(-0.5F, 0.0F, -0.5F, 1, 4, 1);
		this.legTibiaRight.setRotationPoint(-3.6F, 0.0F, 0.0F);
		this.legFemurRight.addChild(this.legTibiaRight);

		this.legTarsusRight = new ModelRenderer(this, 18, 90);
		this.legTarsusRight.mirror = true;
		this.legTarsusRight.addBox(-0.5F, 0.0F, -0.5F, 1, 2, 1);
		this.legTarsusRight.setRotationPoint(0.0F, 3.8F, 0.0F);
		this.legTibiaRight.addChild(this.legTarsusRight);
	}

	public void renderHead(float scale, float walkPhase, boolean biting, float ageInTicks) {
		// 弯钩毒颚开合啃咬动画
		float jaw = biting ? (0.44F + MathHelper.sin(ageInTicks * 1.9F) * 0.26F)
				: (0.10F + MathHelper.sin(ageInTicks * 0.16F) * 0.06F);
		this.jawBaseLeft.rotateAngleY = -0.26F - jaw;
		this.jawBaseRight.rotateAngleY = 0.26F + jaw;
		this.jawTipLeft.rotateAngleY = 0.56F + jaw * 0.35F;
		this.jawTipRight.rotateAngleY = -0.56F - jaw * 0.35F;

		// 三段长触须波浪摆动
		float w1 = MathHelper.sin(ageInTicks * 0.24F);
		float w2 = MathHelper.sin(ageInTicks * 0.24F - 0.9F);
		float w3 = MathHelper.cos(ageInTicks * 0.20F);

		this.antBaseLeft.rotateAngleY = -0.34F + w1 * 0.14F;
		this.antBaseLeft.rotateAngleX = -0.22F + w3 * 0.08F;
		this.antMidLeft.rotateAngleY = -0.18F + w2 * 0.16F;
		this.antMidLeft.rotateAngleX = 0.10F + w1 * 0.06F;
		this.antTipLeft.rotateAngleY = -0.14F + w3 * 0.18F;
		this.antTipLeft.rotateAngleX = 0.14F;

		this.antBaseRight.rotateAngleY = 0.34F - w1 * 0.14F;
		this.antBaseRight.rotateAngleX = -0.22F - w3 * 0.08F;
		this.antMidRight.rotateAngleY = 0.18F - w2 * 0.16F;
		this.antMidRight.rotateAngleX = 0.10F - w1 * 0.06F;
		this.antTipRight.rotateAngleY = 0.14F - w3 * 0.18F;
		this.antTipRight.rotateAngleX = 0.14F;

		this.headRoot.render(scale);
		// 头部后缘 1 对较短的前胸步足
		renderLegPairAt(scale, walkPhase, 0.0F, 2.2F, 4.0F, 0.88F);
	}

	public void renderBodySegment(float scale, float walkPhase, int segIndex, int segCount) {
		// 真实蜈蚣异律体节（宽窄交错）+ 颈/尾前平滑收窄，Z 轴保持 1.0 确保节间严丝合缝
		float widthScale;
		float heightScale;
		if(segIndex == 1) {
			widthScale = 0.93F;
			heightScale = 0.95F;
		} else if(segIndex == segCount - 2) {
			widthScale = 0.86F;
			heightScale = 0.90F;
		} else if((segIndex & 1) == 0) {
			widthScale = 1.04F;
			heightScale = 1.03F;
		} else {
			widthScale = 0.95F;
			heightScale = 0.96F;
		}

		// 先渲染固定宽度的深色节间软甲轴，确保相邻体节核心衔接零缝隙
		this.jointCore.render(scale);

		// 再按异律比例渲染四层立体叠瓦背甲（奇数节微抬后倾避免任何平面重叠闪面）
		this.tergitePivot.rotateAngleX = ((segIndex & 1) == 0) ? 0.060F : 0.082F;
		GL11.glPushMatrix();
		GL11.glScalef(widthScale, heightScale, 1.0F);
		this.tergitePivot.render(scale);
		GL11.glPopMatrix();

		// 每节 2 对密集三段式步足（前对 z=-2.8，后对 z=+2.8），相位连续错峰形成真实蜈蚣行波步态
		float attachX = 4.2F * widthScale;
		renderLegPairAt(scale, walkPhase, segIndex * 2.0F, -2.8F, attachX, 0.96F * widthScale);
		renderLegPairAt(scale, walkPhase, segIndex * 2.0F + 1.0F, 2.8F, attachX, 0.96F * widthScale);
	}

	public void renderTail(float scale, float walkPhase, int segIndex, float ageInTicks) {
		float wiggle = MathHelper.sin(ageInTicks * 0.14F) * 0.08F;
		this.cerciBaseLeft.rotateAngleY = 0.34F + wiggle;
		this.cerciBaseLeft.rotateAngleX = 0.14F;
		this.cerciBaseRight.rotateAngleY = -0.34F - wiggle;
		this.cerciBaseRight.rotateAngleX = 0.14F;

		this.tailRoot.render(scale);
		renderLegPairAt(scale, walkPhase, segIndex * 2.0F, -1.8F, 3.6F, 0.84F);
	}

	private void renderLegPairAt(float scale, float walkPhase, float legOrder, float zOffset, float attachX, float legScale) {
		float phL = walkPhase - legOrder * 0.62F;
		float phR = phL + (float) Math.PI;

		float liftL = Math.max(0.0F, MathHelper.cos(phL));
		float liftR = Math.max(0.0F, MathHelper.cos(phR));

		this.legFemurLeft.setRotationPoint(attachX, 1.0F, zOffset);
		this.legFemurLeft.rotateAngleY = MathHelper.sin(phL) * 0.40F;
		this.legFemurLeft.rotateAngleZ = -0.38F - liftL * 0.34F;
		this.legTibiaLeft.rotateAngleZ = 0.16F + liftL * 0.24F;
		this.legTarsusLeft.rotateAngleZ = 0.34F + liftL * 0.18F;

		this.legFemurRight.setRotationPoint(-attachX, 1.0F, zOffset);
		this.legFemurRight.rotateAngleY = -MathHelper.sin(phR) * 0.40F;
		this.legFemurRight.rotateAngleZ = 0.38F + liftR * 0.34F;
		this.legTibiaRight.rotateAngleZ = -0.16F - liftR * 0.24F;
		this.legTarsusRight.rotateAngleZ = -0.34F - liftR * 0.18F;

		if(Math.abs(legScale - 1.0F) > 0.01F) {
			GL11.glPushMatrix();
			GL11.glScalef(legScale, 1.0F, 1.0F);
			this.legFemurLeft.render(scale);
			this.legFemurRight.render(scale);
			GL11.glPopMatrix();
		} else {
			this.legFemurLeft.render(scale);
			this.legFemurRight.render(scale);
		}
	}
}
