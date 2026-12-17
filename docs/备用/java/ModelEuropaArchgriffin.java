package com.makentmgreatagain.client;

import com.makentmgreatagain.europa.entity.EntityEuropaArchgriffin;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;

/**
 * 终极精修版《巫师 3》风格「渊蚀大狮鹫」模型（256×256 UV）：
 * <ul>
 *   <li><b>翅膀底部与后缘零缝无缝衔接</b>：翼根深入胸腔 5 像素 + 胸侧斜向羽腋（Wing Gusset）承托翼底；
 *       内翼(18px) → 肘部后缘过渡片 → 中翼(17.5px) → 腕部羽膜(16px) → 5 根指状初级飞羽呈单调平滑收弧，
 *       任何角度（含仰视翼底）均无缝隙、无阶梯断口；</li>
 *   <li><b>真·金雕 M 形拍翼动力学</b>：下拍全幅平展有力推风（告别 U 形香蕉弯翼），上拍回拉时肘部自然微折呈经典猛禽 M 拱形减阻；</li>
 *   <li><b>流线后收飞行四肢 + 精准贴地 Y=24.0 地面四足 + 匀称 S 形狮尾</b>。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class ModelEuropaArchgriffin extends ModelBase {

	private static final int PRIMARY_COUNT = 5;

	private float currentPartialTicks = 0.0F;

	// ===== 躯干 =====
	private final ModelRenderer bodyRoot;
	private final ModelRenderer chest;
	private final ModelRenderer keel;
	private final ModelRenderer waist;
	private final ModelRenderer pelvis;

	// ===== 弧形羽颈 + 鹰首 =====
	private final ModelRenderer neck1;
	private final ModelRenderer neck2;
	private final ModelRenderer hackles;
	private final ModelRenderer skull;
	private final ModelRenderer lowerJaw;
	private final ModelRenderer tongue;
	private final ModelRenderer earTuftL;
	private final ModelRenderer earTuftR;

	// ===== 无缝三段气动大翼 + 5 根初级飞羽 =====
	private final ModelRenderer wingLShoulder;
	private final ModelRenderer wingLForearm;
	private final ModelRenderer wingLHand;
	private final ModelRenderer[] wingLPrimaries = new ModelRenderer[PRIMARY_COUNT];

	private final ModelRenderer wingRShoulder;
	private final ModelRenderer wingRForearm;
	private final ModelRenderer wingRHand;
	private final ModelRenderer[] wingRPrimaries = new ModelRenderer[PRIMARY_COUNT];

	// ===== 猛禽前肢（精准贴地 Y=24.0 + 独立 4 爪）=====
	private final ModelRenderer frontLShoulder;
	private final ModelRenderer frontLTarsus;
	private final ModelRenderer[] frontLTalons = new ModelRenderer[4];

	private final ModelRenderer frontRShoulder;
	private final ModelRenderer frontRTarsus;
	private final ModelRenderer[] frontRTalons = new ModelRenderer[4];

	// ===== 趾行雄狮后肢（精准贴地 Y=24.0）=====
	private final ModelRenderer hindLThigh;
	private final ModelRenderer hindLShin;
	private final ModelRenderer hindLAnkle;

	private final ModelRenderer hindRThigh;
	private final ModelRenderer hindRShin;
	private final ModelRenderer hindRAnkle;

	// ===== 匀称 4 段 S 形狮尾 + 收尖羽簇 =====
	private final ModelRenderer tail1;
	private final ModelRenderer tail2;
	private final ModelRenderer tail3;
	private final ModelRenderer tail4;
	private final ModelRenderer tailTuft;

	public ModelEuropaArchgriffin() {
		this.textureWidth = 256;
		this.textureHeight = 256;

		// ===== 躯干（基准 Y=6.0 -> 地面 Y=24.0）=====
		this.bodyRoot = new ModelRenderer(this, 0, 0);
		this.bodyRoot.setRotationPoint(0.0F, 6.0F, 0.0F);

		this.chest = new ModelRenderer(this, 0, 0);
		this.chest.addBox(-7.5F, -6.2F, -13.5F, 15, 12, 17);
		this.bodyRoot.addChild(this.chest);

		this.keel = new ModelRenderer(this, 68, 0);
		this.keel.setRotationPoint(0.0F, 2.2F, -7.2F);
		this.keel.addBox(-5.6F, -3.8F, -6.8F, 11, 8, 14);
		this.keel.rotateAngleX = 0.16F;
		this.chest.addChild(this.keel);

		// 肩羽披肩（盖住翼根上方）
		ModelRenderer ruffMantle = new ModelRenderer(this, 0, 0);
		ruffMantle.setRotationPoint(0.0F, -3.8F, -9.2F);
		ruffMantle.addBox(-8.6F, -2.8F, -5.0F, 17, 7, 11);
		ruffMantle.rotateAngleX = -0.04F;
		this.chest.addChild(ruffMantle);

		// 左右翼根羽腋承托（贴合胸腹下缘与翼根底部，既无缝隙又不顶穿背部）
		ModelRenderer wingGussetL = new ModelRenderer(this, 128, 0);
		wingGussetL.setRotationPoint(6.6F, -0.8F, -4.5F);
		wingGussetL.addBox(-1.5F, -1.8F, -5.0F, 3, 4, 12);
		wingGussetL.rotateAngleZ = 0.28F;
		this.chest.addChild(wingGussetL);

		ModelRenderer wingGussetR = new ModelRenderer(this, 128, 0);
		wingGussetR.setRotationPoint(-6.6F, -0.8F, -4.5F);
		wingGussetR.addBox(-1.5F, -1.8F, -5.0F, 3, 4, 12);
		wingGussetR.rotateAngleZ = -0.28F;
		this.chest.addChild(wingGussetR);

		// 胸-腰过渡肋腹
		ModelRenderer ribBridge = new ModelRenderer(this, 0, 34);
		ribBridge.setRotationPoint(0.0F, 0.2F, 1.5F);
		ribBridge.addBox(-6.5F, -5.0F, -2.0F, 13, 10, 7);
		this.bodyRoot.addChild(ribBridge);

		this.waist = new ModelRenderer(this, 0, 34);
		this.waist.setRotationPoint(0.0F, 0.2F, 4.0F);
		this.waist.addBox(-5.8F, -4.6F, -1.5F, 12, 9, 10);
		this.bodyRoot.addChild(this.waist);

		this.pelvis = new ModelRenderer(this, 48, 34);
		this.pelvis.setRotationPoint(0.0F, -0.2F, 7.2F);
		this.pelvis.addBox(-6.2F, -4.8F, -1.5F, 12, 10, 14);
		this.waist.addChild(this.pelvis);

		// ===== 流畅弧形羽颈 + 凶猛金雕鹰首 =====
		this.neck1 = new ModelRenderer(this, 0, 64);
		this.neck1.setRotationPoint(0.0F, -2.4F, -11.5F);
		this.neck1.addBox(-4.6F, -4.0F, -7.2F, 9, 8, 9);
		this.chest.addChild(this.neck1);

		this.neck2 = new ModelRenderer(this, 42, 64);
		this.neck2.setRotationPoint(0.0F, -0.4F, -6.2F);
		this.neck2.addBox(-3.8F, -3.5F, -6.4F, 8, 7, 8);
		this.neck1.addChild(this.neck2);

		this.hackles = new ModelRenderer(this, 36, 110);
		this.hackles.setRotationPoint(0.0F, -3.2F, -2.0F);
		this.hackles.addBox(-2.0F, -1.6F, 0.0F, 4, 3, 7);
		this.neck2.addChild(this.hackles);

		this.skull = new ModelRenderer(this, 0, 86);
		this.skull.setRotationPoint(0.0F, -0.5F, -5.4F);
		this.skull.addBox(-4.3F, -4.0F, -9.8F, 9, 8, 10);
		this.neck2.addChild(this.skull);

		ModelRenderer browL = new ModelRenderer(this, 42, 86);
		browL.setRotationPoint(3.3F, -3.9F, -6.0F);
		browL.addBox(-1.2F, -0.8F, -3.2F, 3, 2, 7);
		browL.rotateAngleZ = 0.22F;
		this.skull.addChild(browL);

		ModelRenderer browR = new ModelRenderer(this, 42, 86);
		browR.setRotationPoint(-3.3F, -3.9F, -6.0F);
		browR.addBox(-1.8F, -0.8F, -3.2F, 3, 2, 7);
		browR.rotateAngleZ = -0.22F;
		this.skull.addChild(browR);

		ModelRenderer cere = new ModelRenderer(this, 64, 86);
		cere.setRotationPoint(0.0F, -0.9F, -9.4F);
		cere.addBox(-2.5F, -1.5F, -2.2F, 5, 3, 3);
		this.skull.addChild(cere);

		ModelRenderer upperBeak = new ModelRenderer(this, 86, 86);
		upperBeak.setRotationPoint(0.0F, -1.2F, -11.0F);
		upperBeak.addBox(-1.9F, -0.9F, -4.6F, 4, 3, 5);
		upperBeak.rotateAngleX = 0.14F;
		this.skull.addChild(upperBeak);

		ModelRenderer beakHook = new ModelRenderer(this, 112, 86);
		beakHook.setRotationPoint(0.0F, -0.2F, -4.2F);
		beakHook.addBox(-1.2F, -0.4F, -1.9F, 3, 4, 3);
		beakHook.rotateAngleX = 0.30F;
		upperBeak.addChild(beakHook);

		this.lowerJaw = new ModelRenderer(this, 42, 98);
		this.lowerJaw.setRotationPoint(0.0F, 1.3F, -8.8F);
		this.lowerJaw.addBox(-1.6F, 0.0F, -5.0F, 3, 2, 5);
		this.skull.addChild(this.lowerJaw);

		this.tongue = new ModelRenderer(this, 68, 98);
		this.tongue.setRotationPoint(0.0F, -0.2F, -0.6F);
		this.tongue.addBox(-0.8F, -0.3F, -3.6F, 2, 1, 4);
		this.lowerJaw.addChild(this.tongue);

		this.earTuftL = new ModelRenderer(this, 0, 108);
		this.earTuftL.setRotationPoint(3.2F, -3.0F, -3.2F);
		this.earTuftL.addBox(-0.7F, -0.7F, 0.0F, 2, 2, 7);
		this.skull.addChild(this.earTuftL);

		this.earTuftR = new ModelRenderer(this, 0, 108);
		this.earTuftR.setRotationPoint(-3.2F, -3.0F, -3.2F);
		this.earTuftR.addBox(-1.3F, -0.7F, 0.0F, 2, 2, 7);
		this.skull.addChild(this.earTuftR);

		// ===== 翼底与后缘完全无缝衔接的三段金雕大翼（枢轴略低至 y=-3.2 并深嵌胸侧 ±5.6）=====
		this.wingLShoulder = buildWing(true, this.wingLPrimaries);
		this.wingLShoulder.setRotationPoint(5.6F, -3.2F, -8.2F);
		this.chest.addChild(this.wingLShoulder);
		this.wingLForearm = (ModelRenderer) this.wingLShoulder.childModels.get(this.wingLShoulder.childModels.size() - 1);
		this.wingLHand = (ModelRenderer) this.wingLForearm.childModels.get(this.wingLForearm.childModels.size() - 1);

		this.wingRShoulder = buildWing(false, this.wingRPrimaries);
		this.wingRShoulder.setRotationPoint(-5.6F, -3.2F, -8.2F);
		this.chest.addChild(this.wingRShoulder);
		this.wingRForearm = (ModelRenderer) this.wingRShoulder.childModels.get(this.wingRShoulder.childModels.size() - 1);
		this.wingRHand = (ModelRenderer) this.wingRForearm.childModels.get(this.wingRForearm.childModels.size() - 1);

		// ===== 猛禽前肢（精准贴地 Y=24.0）=====
		this.frontLShoulder = buildRaptorForeleg(true, this.frontLTalons);
		this.frontLShoulder.setRotationPoint(6.2F, 2.5F, -8.6F);
		this.chest.addChild(this.frontLShoulder);
		this.frontLTarsus = (ModelRenderer) this.frontLShoulder.childModels.get(0);

		this.frontRShoulder = buildRaptorForeleg(false, this.frontRTalons);
		this.frontRShoulder.setRotationPoint(-6.2F, 2.5F, -8.6F);
		this.chest.addChild(this.frontRShoulder);
		this.frontRTarsus = (ModelRenderer) this.frontRShoulder.childModels.get(0);

		// ===== 趾行雄狮后肢（略抬枢轴至 y=+0.8，确保迈步/蹲伏时后狮掌精准贴草面、绝不埋土！）=====
		this.hindLThigh = buildLionHindleg(true);
		this.hindLThigh.setRotationPoint(5.6F, 0.8F, 8.2F);
		this.pelvis.addChild(this.hindLThigh);
		this.hindLShin = (ModelRenderer) this.hindLThigh.childModels.get(0);
		this.hindLAnkle = (ModelRenderer) this.hindLShin.childModels.get(0);

		this.hindRThigh = buildLionHindleg(false);
		this.hindRThigh.setRotationPoint(-5.6F, 0.8F, 8.2F);
		this.pelvis.addChild(this.hindRThigh);
		this.hindRShin = (ModelRenderer) this.hindRThigh.childModels.get(0);
		this.hindRAnkle = (ModelRenderer) this.hindRShin.childModels.get(0);

		// ===== 匀称比例 4 段 S 形狮尾（总长 34px，协调贴合《巫师 3》狮鹫比例）=====
		this.tail1 = new ModelRenderer(this, 0, 192);
		this.tail1.setRotationPoint(0.0F, -1.6F, 11.8F);
		this.tail1.addBox(-1.8F, -1.8F, -0.5F, 4, 4, 8);
		this.pelvis.addChild(this.tail1);

		this.tail2 = new ModelRenderer(this, 34, 192);
		this.tail2.setRotationPoint(0.0F, 0.0F, 7.2F);
		this.tail2.addBox(-1.4F, -1.4F, -0.5F, 3, 3, 8);
		this.tail1.addChild(this.tail2);

		this.tail3 = new ModelRenderer(this, 66, 192);
		this.tail3.setRotationPoint(0.0F, 0.0F, 7.2F);
		this.tail3.addBox(-1.1F, -1.1F, -0.5F, 2, 2, 7);
		this.tail2.addChild(this.tail3);

		this.tail4 = new ModelRenderer(this, 96, 192);
		this.tail4.setRotationPoint(0.0F, 0.0F, 6.2F);
		this.tail4.addBox(-0.9F, -0.9F, -0.5F, 2, 2, 6);
		this.tail3.addChild(this.tail4);

		this.tailTuft = new ModelRenderer(this, 0, 212);
		this.tailTuft.setRotationPoint(0.0F, 0.0F, 5.2F);
		this.tailTuft.addBox(-1.7F, -1.3F, 0.0F, 3, 3, 5);
		ModelRenderer tuftTip = new ModelRenderer(this, 0, 212);
		tuftTip.addBox(-1.0F, -0.8F, 4.4F, 2, 2, 4);
		this.tailTuft.addChild(tuftTip);
		this.tail4.addChild(this.tailTuft);
	}

	private ModelRenderer buildWing(boolean isLeft, ModelRenderer[] primaryOut) {
		float dir = isLeft ? 1.0F : -1.0F;

		// 1. 内翼（内缘 -1.5 精准贴合肩铰链，翼旋转竖起时绝不刺穿背部；厚 2 像素无缝翼底）
		ModelRenderer shoulder = new ModelRenderer(this, 128, 0);
		shoulder.addBox(isLeft ? -1.5F : -16.5F, -2.0F, -2.2F, 18, 4, 5);

		ModelRenderer innerPlumes = new ModelRenderer(this, 128, 38);
		innerPlumes.addBox(isLeft ? -1.5F : -17.5F, -0.8F, 1.0F, 19, 2, 17);
		shoulder.addChild(innerPlumes);

		// 2. 中翼（向内深叠内翼 4 像素，厚 2 像素连续翼底，Y 偏置 +0.08 杜绝闪面）
		ModelRenderer forearm = new ModelRenderer(this, 128, 14);
		forearm.setRotationPoint(dir * 15.0F, 0.0F, 0.0F);
		forearm.addBox(isLeft ? -3.5F : -17.0F, -1.7F, -2.1F, 20, 3, 4);

		ModelRenderer midPlumes = new ModelRenderer(this, 128, 60);
		midPlumes.addBox(isLeft ? -4.0F : -17.5F, -0.72F, 1.0F, 21, 2, 16);
		forearm.addChild(midPlumes);

		// 3. 外翼掌部（handWeb 同样保持厚 2 像素与中翼底部完全齐平，消除仰视翼底阶梯！）
		ModelRenderer hand = new ModelRenderer(this, 128, 26);
		hand.setRotationPoint(dir * 16.5F, 0.0F, 0.0F);
		hand.addBox(isLeft ? -3.5F : -13.5F, -1.3F, -1.8F, 17, 3, 4);

		ModelRenderer handWeb = new ModelRenderer(this, 128, 60);
		handWeb.addBox(isLeft ? -4.0F : -13.5F, -0.68F, 0.8F, 17, 2, 15);
		hand.addChild(handWeb);

		// 5 根顺滑贴齐前缘、后缘自然连成金雕弧线的初级飞羽
		float[] px = new float[] { 12.2F, 10.8F, 9.0F, 6.8F, 4.2F };
		float[] pz = new float[] {  0.0F,  1.8F, 3.8F, 6.0F, 8.2F };
		int[]   pl = new int[]   { 20,    18,    16,   14,   12   };
		for(int i = 0; i < PRIMARY_COUNT; i++) {
			ModelRenderer p = new ModelRenderer(this, 128, 88);
			p.setRotationPoint(dir * px[i], -0.45F - i * 0.04F, pz[i]);
			p.addBox(isLeft ? -3.5F : -(pl[i] - 3.5F), -0.5F, -1.2F, pl[i], 1, 4);
			hand.addChild(p);
			primaryOut[i] = p;
		}

		forearm.addChild(hand);
		shoulder.addChild(forearm);
		return shoulder;
	}

	private ModelRenderer buildRaptorForeleg(boolean isLeft, ModelRenderer[] talonsOut) {
		ModelRenderer upper = new ModelRenderer(this, 0, 144);
		upper.addBox(-3.0F, -1.0F, -3.4F, 6, 8, 7);

		ModelRenderer tarsus = new ModelRenderer(this, 34, 144);
		tarsus.setRotationPoint(0.0F, 7.0F, 0.4F);
		tarsus.addBox(-2.1F, 0.0F, -2.1F, 4, 8, 4);

		for(int i = 0; i < 3; i++) {
			int slot = i - 1;
			ModelRenderer talon = new ModelRenderer(this, 58, 144);
			talon.setRotationPoint(slot * 1.7F, 7.5F, -1.3F);
			talon.addBox(-0.8F, -0.9F, -5.0F, 2, 2, 5);
			talon.rotateAngleY = slot * 0.28F;
			tarsus.addChild(talon);
			talonsOut[i] = talon;
		}
		ModelRenderer rearTalon = new ModelRenderer(this, 58, 144);
		rearTalon.setRotationPoint(0.0F, 7.5F, 1.3F);
		rearTalon.addBox(-0.8F, -0.9F, 0.0F, 2, 2, 4);
		tarsus.addChild(rearTalon);
		talonsOut[3] = rearTalon;

		upper.addChild(tarsus);
		return upper;
	}

	private ModelRenderer buildLionHindleg(boolean isLeft) {
		ModelRenderer thigh = new ModelRenderer(this, 0, 166);
		thigh.addBox(-3.4F, -1.5F, -4.4F, 7, 9, 9);

		ModelRenderer shin = new ModelRenderer(this, 38, 166);
		shin.setRotationPoint(0.0F, 6.8F, 1.0F);
		shin.addBox(-2.3F, 0.0F, -2.4F, 5, 7, 5);

		ModelRenderer ankle = new ModelRenderer(this, 64, 166);
		ankle.setRotationPoint(0.0F, 5.6F, 0.5F);
		ankle.addBox(-1.9F, 0.0F, -1.9F, 4, 4, 4);

		ModelRenderer paw = new ModelRenderer(this, 84, 166);
		paw.setRotationPoint(0.0F, 2.2F, -0.5F);
		paw.addBox(-2.7F, -0.8F, -4.6F, 6, 2, 6);
		ankle.addChild(paw);

		shin.addChild(ankle);
		thigh.addChild(shin);
		return thigh;
	}

	@Override
	public void setLivingAnimations(EntityLivingBase entity, float limbSwing, float limbSwingAmount, float partialTicks) {
		this.currentPartialTicks = partialTicks;
	}

	@Override
	public void render(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scale) {
		setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entity);
		this.bodyRoot.render(scale);
	}

	private static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	private static float smoothstep(float t) {
		float c = MathHelper.clamp_float(t, 0.0F, 1.0F);
		return c * c * (3.0F - 2.0F * c);
	}

	@Override
	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scale, Entity entity) {
		float pt = this.currentPartialTicks;

		float wingPhase = ageInTicks * 0.24F;
		float airB = 1.0F, glideB = 0.0F, diveB = 0.0F, shieldB = 0.0F;
		float grabB = 0.0F, fireB = 0.0F, flareB = 0.0F;
		float bankRoll = 0.0F, bodyPitch = 0.0F, jaw = 0.0F, crest = 0.1F;
		float strikeP = 0.0F, takeoffP = 0.0F;
		float walkPhase = limbSwing * 0.65F;
		float walkAmp = limbSwingAmount;
		byte wingSide = 0;
		byte state = EntityEuropaArchgriffin.STATE_SOAR_HUNT;
		boolean pouncing = false;

		if(entity instanceof EntityEuropaArchgriffin) {
			EntityEuropaArchgriffin g = (EntityEuropaArchgriffin) entity;
			wingPhase = lerp(g.prevWingPhase, g.wingPhase, pt);
			airB      = lerp(g.prevAirBlend, g.airBlend, pt);
			glideB    = lerp(g.prevGlideBlend, g.glideBlend, pt);
			diveB     = lerp(g.prevDiveBlend, g.diveBlend, pt);
			shieldB   = lerp(g.prevShieldBlend, g.shieldBlend, pt);
			grabB     = lerp(g.prevGrabBlend, g.grabBlend, pt);
			fireB     = lerp(g.prevFireBlend, g.fireBlend, pt);
			flareB    = lerp(g.prevLandingFlareBlend, g.landingFlareBlend, pt);
			bankRoll  = lerp(g.prevBankRoll, g.bankRoll, pt);
			bodyPitch = lerp(g.prevBodyPitch, g.bodyPitch, pt);
			jaw       = lerp(g.prevJawOpen, g.jawOpen, pt);
			crest     = lerp(g.prevCrestFlare, g.crestFlare, pt);
			strikeP   = lerp(g.prevWingStrikeProg, g.wingStrikeProg, pt);
			takeoffP  = lerp(g.prevTakeoffProg, g.takeoffProg, pt);
			walkPhase = lerp(g.prevWalkPhase, g.walkPhase, pt);
			walkAmp   = Math.max(limbSwingAmount, lerp(g.prevWalkAmp, g.walkAmp, pt));
			wingSide  = g.getWingSide();
			state     = g.getBossState();
			pouncing  = g.isGroundPouncing();
		}

		float groundB = 1.0F - airB;

		// ===== 1. 躯干整体动态 =====
		float flapSin  = MathHelper.sin(wingPhase);
		float flapCos  = MathHelper.cos(wingPhase);
		// upstroke 仅在上拍回拉期间平滑升至 1.0（下拍推风期间为 0.0，翼面笔直有力！）
		float upstroke = smoothstep(Math.max(0.0F, -flapCos));
		float flapLag  = MathHelper.sin(wingPhase - 0.85F);
		float powerFactor = (1.0F - glideB) * (1.0F - diveB);

		float takeCrouch = 0.0F, takeBurst = 0.0F;
		if(takeoffP > 0.001F) {
			if(takeoffP < 0.45F) {
				takeCrouch = smoothstep(takeoffP / 0.45F);
			} else if(takeoffP < 0.75F) {
				float u = smoothstep((takeoffP - 0.45F) / 0.30F);
				takeCrouch = 1.0F - u;
				takeBurst = u;
			} else {
				takeBurst = 1.0F - smoothstep((takeoffP - 0.75F) / 0.25F);
			}
		}

		float strikeCoil = 0.0F, strikeSweep = 0.0F;
		if(strikeP > 0.001F) {
			if(strikeP < 0.42F) {
				strikeCoil = smoothstep(strikeP / 0.42F);
			} else if(strikeP < 0.68F) {
				float u = smoothstep((strikeP - 0.42F) / 0.26F);
				strikeCoil = 1.0F - u;
				strikeSweep = u;
			} else {
				strikeSweep = 1.0F - smoothstep((strikeP - 0.68F) / 0.32F);
			}
		}

		float bobY = -flapSin * 1.45F * airB * powerFactor;
		// 沉稳厚重的巨兽步态微沉（0.18px，绝不高频上下颠簸！）
		float strideBob = MathHelper.cos(walkPhase * 2.0F) * 0.18F * walkAmp * groundB;

		this.bodyRoot.rotationPointY = 6.0F + bobY + strideBob + takeCrouch * 1.4F - takeBurst * 2.2F;
		this.bodyRoot.rotateAngleX = bodyPitch + takeCrouch * 0.14F - takeBurst * 0.36F - strikeCoil * 0.14F + strikeSweep * 0.12F;
		this.bodyRoot.rotateAngleZ = bankRoll;

		float twistDir = (wingSide == 0) ? 1.0F : (wingSide == 1 ? -1.0F : 0.0F);
		this.bodyRoot.rotateAngleY = twistDir * (-strikeCoil * 0.28F + strikeSweep * 0.34F);

		float spineFlex = MathHelper.sin(walkPhase) * 0.10F * walkAmp * groundB;
		this.waist.rotateAngleX = -0.02F + spineFlex;
		this.waist.rotateAngleY = -bankRoll * 0.28F - this.bodyRoot.rotateAngleY * 0.55F;
		this.pelvis.rotateAngleX = -0.03F - spineFlex * 0.85F;

		// ===== 2. 主动盯敌转头 =====
		float yawRad = MathHelper.clamp_float(netHeadYaw * 0.015F, -0.85F, 0.85F);
		float pitchRad = MathHelper.clamp_float(headPitch * 0.014F, -0.45F, 0.65F);

		float pitchComp = -bodyPitch * 0.55F * airB;
		this.neck1.rotateAngleX = lerp(-0.38F, -0.04F, airB) + pitchComp + fireB * 0.24F + takeCrouch * 0.20F - takeBurst * 0.22F;
		this.neck1.rotateAngleY = yawRad * 0.42F - this.bodyRoot.rotateAngleY * 0.45F;
		this.neck2.rotateAngleX = lerp(0.20F, 0.08F, airB) + pitchRad * 0.35F + fireB * 0.08F;
		this.neck2.rotateAngleY = yawRad * 0.34F;

		this.skull.rotateAngleX = lerp(0.16F, 0.08F, airB) + pitchRad * 0.45F - fireB * 0.10F;
		this.skull.rotateAngleY = yawRad * 0.28F;

		this.lowerJaw.rotateAngleX = 0.02F + jaw * 0.52F;
		this.tongue.rotateAngleX = -0.08F + jaw * 0.16F;

		this.earTuftL.rotateAngleX = 0.12F + crest * 0.20F;
		this.earTuftL.rotateAngleY = 0.22F + crest * 0.08F;
		this.earTuftR.rotateAngleX = 0.12F + crest * 0.20F;
		this.earTuftR.rotateAngleY = -0.22F - crest * 0.08F;
		this.hackles.rotateAngleX = 0.24F + crest * 0.26F;

		// ===== 3. 真·金雕 M 拱形拍翼（下拍笔直平展推风，上拍肘部折收减阻，彻底告别 U 形香蕉翼！）=====
		float airRoll  = (flapSin * 0.36F - 0.04F) * powerFactor
				+ glideB * (-0.06F + MathHelper.sin(ageInTicks * 0.06F) * 0.02F)
				+ diveB * 0.06F - flareB * 0.30F;
		float airSweep = (-0.08F - upstroke * 0.12F) * powerFactor - glideB * 0.05F - diveB * 0.62F + flareB * 0.30F;
		float airPitch = -flareB * 0.78F + diveB * 0.10F + upstroke * 0.12F * powerFactor;
		// 下拍(upstroke=0): forearmZ=+0.05, handZ=-0.04 -> 平展如刃！
		// 上拍(upstroke=1): forearmZ=+0.46, handZ=+0.22 -> 经典金雕 M 拱形回拉！
		float airForeZ = (0.05F + upstroke * 0.42F) * powerFactor + glideB * 0.04F + diveB * 0.28F + flareB * 0.12F;
		float airForeY = (-upstroke * 0.14F) * powerFactor - diveB * 0.20F;
		float airHandZ = (-0.04F + upstroke * 0.24F) * powerFactor + glideB * (-0.04F) + diveB * 0.16F + flareB * 0.06F;
		float airHandY = -diveB * 0.14F;

		// 地面收折与双翼前拢装甲护盾墙（离地悬空零插土）
		float breathe = MathHelper.sin(ageInTicks * 0.12F) * 0.03F;
		float gFoldRoll = -0.56F + breathe, gFoldSweep = -0.72F, gFoldPitch = -0.45F;
		float gFoldForeZ = 0.75F, gFoldForeY = -0.25F, gFoldHandZ = 0.25F, gFoldHandY = -0.35F;

		// 自然猛禽护体披风（Eagle Mantling）：
		// 柔和舒展的自然鸟翼角（告别 86° 直角方盒折叠！），羽面 45° 前倾如装甲斗篷护住胸肩，全翼 Y=[6.2..14.4] 离地 1.5 格绝不插草！
		float gShRoll  = -0.42F + breathe;
		float gShSweep =  0.22F;
		float gShPitch = -0.78F;
		float gShForeZ =  0.42F;
		float gShForeY = -0.15F;
		float gShHandZ =  0.22F;
		float gShHandY = -0.22F;

		float gRoll  = lerp(gFoldRoll,  gShRoll,  shieldB);
		float gSweep = lerp(gFoldSweep, gShSweep, shieldB);
		float gPitch = lerp(gFoldPitch, gShPitch, shieldB);
		float gForeZ = lerp(gFoldForeZ, gShForeZ, shieldB);
		float gForeY = lerp(gFoldForeY, gShForeY, shieldB);
		float gHandZ = lerp(gFoldHandZ, gShHandZ, shieldB);
		float gHandY = lerp(gFoldHandY, gShHandY, shieldB);

		float rollL  = lerp(gRoll,  airRoll,  airB);
		float sweepL = lerp(gSweep, airSweep, airB);
		float pitchL = lerp(gPitch, airPitch, airB);
		float foreZL = lerp(gForeZ, airForeZ, airB);
		float foreYL = lerp(gForeY, airForeY, airB);
		float handZL = lerp(gHandZ, airHandZ, airB);
		float handYL = lerp(gHandY, airHandY, airB);

		float rollR = rollL, sweepR = sweepL, pitchR = pitchL;
		float foreZR = foreZL, foreYR = foreYL, handZR = handZL, handYR = handYL;

		float takeWeight = Math.max(takeCrouch, takeBurst);
		if(takeWeight > 0.001F) {
			float tRoll  = lerp(-0.75F, 0.26F, takeBurst);
			float tSweep = lerp(-0.08F, 0.22F, takeBurst);
			float tPitch = lerp(0.16F,  0.04F, takeBurst);
			rollL  = lerp(rollL,  tRoll,  takeWeight); rollR  = lerp(rollR,  tRoll,  takeWeight);
			sweepL = lerp(sweepL, tSweep, takeWeight); sweepR = lerp(sweepR, tSweep, takeWeight);
			pitchL = lerp(pitchL, tPitch, takeWeight); pitchR = lerp(pitchR, tPitch, takeWeight);
			foreZL = lerp(foreZL, 0.12F,  takeWeight); foreZR = lerp(foreZR, 0.12F,  takeWeight);
			foreYL = lerp(foreYL, 0.0F,   takeWeight); foreYR = lerp(foreYR, 0.0F,   takeWeight);
			handZL = lerp(handZL, 0.04F,  takeWeight); handZR = lerp(handZR, 0.04F,  takeWeight);
			handYL = lerp(handYL, 0.0F,   takeWeight); handYR = lerp(handYR, 0.0F,   takeWeight);
		}

		// 自然舒展的巨翼横劈（蓄力高展后拉 Y=[-13.4..13.7] -> 胸口高度雷霆横扫 Y=[1.7..10.3]，流畅舒展绝无直角折翼！）
		float atkWeight = Math.max(strikeCoil, strikeSweep);
		if(atkWeight > 0.001F) {
			float aRoll  = gShRoll - strikeCoil * 0.20F + strikeSweep * 0.14F;
			float aSweep = gShSweep - strikeCoil * 0.77F + strikeSweep * 0.50F;
			float aPitch = gShPitch + strikeCoil * 0.48F + strikeSweep * 0.23F;
			float aForeZ = gShForeZ - strikeCoil * 0.20F - strikeSweep * 0.17F;
			float aForeY = gShForeY + strikeCoil * 0.05F + strikeSweep * 0.27F;
			float aHandZ = gShHandZ - strikeCoil * 0.12F - strikeSweep * 0.08F;
			float aHandY = gShHandY + strikeCoil * 0.12F + strikeSweep * 0.32F;

			if(wingSide == 0 || wingSide == 2) {
				rollR = aRoll; sweepR = aSweep; pitchR = aPitch;
				foreZR = aForeZ; foreYR = aForeY; handZR = aHandZ; handYR = aHandY;
			}
			if(wingSide == 1 || wingSide == 2) {
				rollL = aRoll; sweepL = aSweep; pitchL = aPitch;
				foreZL = aForeZ; foreYL = aForeY; handZL = aHandZ; handYL = aHandY;
			}
		}

		applyWingRig(true,  rollL, sweepL, pitchL, foreZL, foreYL, handZL, handYL, airB, glideB, diveB, upstroke);
		applyWingRig(false, rollR, sweepR, pitchR, foreZR, foreYR, handZR, handYR, airB, glideB, diveB, upstroke);

		// ===== 4. 飞行流线后收 + 抓扑前探 + 地面精准步态的前鹰肢 =====
		float walkCosL = MathHelper.cos(walkPhase);
		float walkCosR = MathHelper.cos(walkPhase + (float) Math.PI);
		float walkSinL = MathHelper.sin(walkPhase);
		float walkSinR = MathHelper.sin(walkPhase + (float) Math.PI);

		float idleShiftL = MathHelper.sin(ageInTicks * 0.10F) * 0.05F * (1.0F - walkAmp);
		float idleShiftR = MathHelper.sin(ageInTicks * 0.10F + 1.8F) * 0.05F * (1.0F - walkAmp);

		float gFrontLX = pouncing ? -0.72F : (-0.08F + walkCosL * 0.52F * walkAmp + idleShiftL + takeCrouch * 0.24F - takeBurst * 0.60F);
		float gFrontRX = pouncing ? -0.72F : (-0.08F + walkCosR * 0.52F * walkAmp + idleShiftR + takeCrouch * 0.24F - takeBurst * 0.60F);
		float gForeLX  = pouncing ?  0.14F : ( 0.10F - Math.max(0.0F, walkSinL) * 0.38F * walkAmp - takeCrouch * 0.30F);
		float gForeRX  = pouncing ?  0.14F : ( 0.10F - Math.max(0.0F, walkSinR) * 0.38F * walkAmp - takeCrouch * 0.30F);

		float reachOut = Math.max(flareB, grabB);
		float airTuckFrontL = 0.98F + flapSin * 0.12F * powerFactor;
		float airTuckFrontR = 0.98F + flapSin * 0.12F * powerFactor;
		float airTuckForeL  = 0.26F + flapLag * 0.14F * powerFactor;
		float airTuckForeR  = 0.26F + flapLag * 0.14F * powerFactor;

		float reachFront = (state == EntityEuropaArchgriffin.STATE_GRAB_CARRY) ? 0.12F : -0.58F;
		float reachFore  = (state == EntityEuropaArchgriffin.STATE_GRAB_CARRY) ? -0.18F : 0.18F;

		this.frontLShoulder.rotateAngleX = lerp(gFrontLX, lerp(airTuckFrontL, reachFront, reachOut), airB);
		this.frontLTarsus.rotateAngleX   = lerp(gForeLX,  lerp(airTuckForeL,  reachFore,  reachOut), airB);
		this.frontRShoulder.rotateAngleX = lerp(gFrontRX, lerp(airTuckFrontR, reachFront, reachOut), airB);
		this.frontRTarsus.rotateAngleX   = lerp(gForeRX,  lerp(airTuckForeR,  reachFore,  reachOut), airB);

		float baseTalonL, baseTalonR;
		if(state == EntityEuropaArchgriffin.STATE_GRAB_CARRY) {
			baseTalonL = 0.88F; baseTalonR = 0.88F;
		} else if(state == EntityEuropaArchgriffin.STATE_GRAB_SWOOP || flareB > 0.35F) {
			baseTalonL = -0.42F + MathHelper.sin(ageInTicks * 0.42F) * 0.08F;
			baseTalonR = -0.42F + MathHelper.sin(ageInTicks * 0.42F + 1.0F) * 0.08F;
		} else {
			float groundCurlL = 0.02F + Math.max(0.0F, walkSinL) * 0.52F * walkAmp;
			float groundCurlR = 0.02F + Math.max(0.0F, walkSinR) * 0.52F * walkAmp;
			float airCurlL = 0.55F + flapLag * 0.20F;
			float airCurlR = 0.55F + flapLag * 0.20F;
			baseTalonL = lerp(groundCurlL, airCurlL, airB);
			baseTalonR = lerp(groundCurlR, airCurlR, airB);
		}
		setTalonCurl(this.frontLTalons, baseTalonL);
		setTalonCurl(this.frontRTalons, baseTalonR);

		// ===== 5. 飞行流线后掠 + 地面精准趾行的雄狮后肢 =====
		float gBackLX  = pouncing ? 0.58F : (-0.20F + walkCosR * 0.48F * walkAmp + takeCrouch * 0.26F - takeBurst * 0.28F);
		float gBackRX  = pouncing ? 0.58F : (-0.20F + walkCosL * 0.48F * walkAmp + takeCrouch * 0.26F - takeBurst * 0.28F);
		float gShinLX  =  0.42F - Math.max(0.0F, walkSinR) * 0.32F * walkAmp + takeCrouch * 0.18F;
		float gShinRX  =  0.42F - Math.max(0.0F, walkSinL) * 0.32F * walkAmp + takeCrouch * 0.18F;
		float gAnkleLX = -0.22F + Math.max(0.0F, walkSinR) * 0.26F * walkAmp - takeCrouch * 0.15F;
		float gAnkleRX = -0.22F + Math.max(0.0F, walkSinL) * 0.26F * walkAmp - takeCrouch * 0.15F;

		float airBackL  = lerp(1.08F + flapLag * 0.12F * powerFactor,  0.15F, flareB);
		float airBackR  = lerp(1.08F + flapLag * 0.12F * powerFactor,  0.15F, flareB);
		float airShinL  = lerp(0.18F + flapSin * 0.08F * powerFactor,  0.35F, flareB);
		float airShinR  = lerp(0.18F + flapSin * 0.08F * powerFactor,  0.35F, flareB);
		float airAnkleL = lerp(-0.10F,                                -0.20F, flareB);
		float airAnkleR = lerp(-0.10F,                                -0.20F, flareB);

		this.hindLThigh.rotateAngleX = lerp(gBackLX,  airBackL,  airB);
		this.hindLShin.rotateAngleX  = lerp(gShinLX,  airShinL,  airB);
		this.hindLAnkle.rotateAngleX = lerp(gAnkleLX, airAnkleL, airB);

		this.hindRThigh.rotateAngleX = lerp(gBackRX,  airBackR,  airB);
		this.hindRShin.rotateAngleX  = lerp(gShinRX,  airShinR,  airB);
		this.hindRAnkle.rotateAngleX = lerp(gAnkleRX, airAnkleR, airB);

		// ===== 6. 匀称柔顺 S 形狮尾 =====
		float tailFreq = lerp(0.15F, 0.13F, airB);
		float tailYawA = lerp(0.24F, 0.16F, airB);
		float tailPitA = lerp(0.08F, 0.12F, airB);
		float rudderY  = -bankRoll * 0.50F;
		float pitchWave = flapSin * 0.07F * airB * powerFactor;

		this.tail1.rotateAngleX = lerp(-0.24F, -0.18F, airB) + pitchWave - bodyPitch * 0.35F;
		this.tail1.rotateAngleY = rudderY + MathHelper.sin(ageInTicks * tailFreq) * tailYawA;
		this.tail2.rotateAngleX = lerp( 0.04F, -0.05F, airB) + MathHelper.sin(ageInTicks * tailFreq - 0.7F) * tailPitA;
		this.tail2.rotateAngleY = MathHelper.sin(ageInTicks * tailFreq - 0.70F) * (tailYawA * 1.15F);
		this.tail3.rotateAngleX = lerp( 0.16F,  0.10F, airB) + MathHelper.sin(ageInTicks * tailFreq - 1.4F) * tailPitA;
		this.tail3.rotateAngleY = MathHelper.sin(ageInTicks * tailFreq - 1.40F) * (tailYawA * 1.25F);
		this.tail4.rotateAngleX = lerp( 0.14F,  0.12F, airB) + MathHelper.sin(ageInTicks * tailFreq - 2.1F) * tailPitA;
		this.tail4.rotateAngleY = MathHelper.sin(ageInTicks * tailFreq - 2.10F) * (tailYawA * 1.30F);
	}

	private void applyWingRig(boolean isLeft, float zRoll, float ySweep, float xPitch,
			float forearmZ, float forearmY, float handZ, float handY,
			float airB, float glideB, float diveB, float upstroke) {
		float s = isLeft ? 1.0F : -1.0F;
		ModelRenderer shoulder = isLeft ? this.wingLShoulder : this.wingRShoulder;
		ModelRenderer forearm  = isLeft ? this.wingLForearm  : this.wingRForearm;
		ModelRenderer hand     = isLeft ? this.wingLHand     : this.wingRHand;
		ModelRenderer[] prims  = isLeft ? this.wingLPrimaries : this.wingRPrimaries;

		shoulder.rotateAngleZ = s * zRoll;
		shoulder.rotateAngleY = s * ySweep;
		shoulder.rotateAngleX = xPitch;
		forearm.rotateAngleZ  = s * forearmZ;
		forearm.rotateAngleY  = s * forearmY;
		hand.rotateAngleZ     = s * handZ;
		hand.rotateAngleY     = s * handY;

		// 5 根平滑指状飞羽：下拍/滑翔微翘(-0.07)，上拍随翼尖柔顺微垂(+0.10)
		float[] baseAngles = new float[] { -0.02F, -0.10F, -0.20F, -0.32F, -0.44F };
		float splayScale = (1.0F - diveB * 0.45F) * (0.94F + glideB * 0.10F);
		float tipCurl = (-0.07F * (1.0F - upstroke) + 0.10F * upstroke) * airB * (1.0F - diveB);
		for(int i = 0; i < PRIMARY_COUNT; i++) {
			float frac = (float) i / (float) (PRIMARY_COUNT - 1);
			prims[i].rotateAngleY = s * (baseAngles[i] * splayScale);
			prims[i].rotateAngleZ = s * (tipCurl * (1.0F - frac * 0.45F));
		}
	}

	private static void setTalonCurl(ModelRenderer[] talons, float curl) {
		for(int i = 0; i < 3; i++) {
			talons[i].rotateAngleX = curl;
		}
		talons[3].rotateAngleX = -curl * 0.85F;
	}
}
