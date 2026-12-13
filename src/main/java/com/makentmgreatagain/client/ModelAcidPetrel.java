package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.makentmgreatagain.europa.entity.EntityAcidPetrel;
import com.makentmgreatagain.europa.entity.EntityEuropaFlier;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;

/**
 * 「酸海鸥」(Acid Gull) 多形态 3D 模型（64×32）：
 * <ul>
 *   <li>支持 8 种差异化形态特征：普通掠海、高冠羽、宽翼信天翁（延展翼尖）、猛禽钩喙眉骨、燕尾长翎、领翎绒颈、双羽角、稀有王冠长翎；</li>
 *   <li>携带攻击性喙爪的个体显示加长下弯猛禽喙钩与锋利前伸爪刺，俯冲攻击时利爪向前张开；</li>
 *   <li>停栖与停肩时双翼沿躯干后折贴背，零穿模。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class ModelAcidPetrel extends ModelBase {

	private final ModelRenderer body;
	private final ModelRenderer breastKeel;
	private final ModelRenderer chestArmor;
	private final ModelRenderer neckRuff;
	private final ModelRenderer neckHead;
	private final ModelRenderer beak;
	private final ModelRenderer beakHook;
	private final ModelRenderer crestFront;
	private final ModelRenderer crestRear;
	private final ModelRenderer royalCrown;
	private final ModelRenderer hornLeft;
	private final ModelRenderer hornRight;
	private final ModelRenderer browLeft;
	private final ModelRenderer browRight;
	private final ModelRenderer tail;
	private final ModelRenderer tailForkLeft;
	private final ModelRenderer tailForkRight;
	private final ModelRenderer tailPlumeCenter;
	private final ModelRenderer wingInnerLeft;
	private final ModelRenderer wingOuterLeft;
	private final ModelRenderer wingTipLeft;
	private final ModelRenderer wingInnerRight;
	private final ModelRenderer wingOuterRight;
	private final ModelRenderer wingTipRight;
	private final ModelRenderer legLeft;
	private final ModelRenderer footLeft;
	private final ModelRenderer talonLeft;
	private final ModelRenderer legRight;
	private final ModelRenderer footRight;
	private final ModelRenderer talonRight;

	private float interpPhase;
	private float interpPerch;
	private float interpGlide;
	private float interpIdleAge;

	public ModelAcidPetrel() {
		this.textureWidth = 64;
		this.textureHeight = 32;

		// 流线狭长海鸟躯干
		this.body = new ModelRenderer(this, 0, 0);
		this.body.addBox(-2.0F, -2.0F, -4.5F, 4, 4, 9);
		this.body.setRotationPoint(0.0F, 18.8F, 0.0F);

		this.breastKeel = new ModelRenderer(this, 26, 0);
		this.breastKeel.addBox(-1.5F, 1.2F, -3.5F, 3, 2, 6);
		this.breastKeel.setRotationPoint(0.0F, 0.0F, 0.0F);
		this.body.addChild(this.breastKeel);

		// 重甲型：加厚胸背覆甲盾板
		this.chestArmor = new ModelRenderer(this, 26, 0);
		this.chestArmor.addBox(-2.4F, -2.5F, -3.6F, 5, 3, 7);
		this.chestArmor.setRotationPoint(0.0F, 0.0F, 0.2F);
		this.body.addChild(this.chestArmor);

		// 领翎型 / 王冠型：厚实蓬松颈胸绒领
		this.neckRuff = new ModelRenderer(this, 46, 12);
		this.neckRuff.addBox(-2.5F, -1.0F, -1.5F, 5, 2, 3);
		this.neckRuff.setRotationPoint(0.0F, -0.4F, -3.6F);
		this.body.addChild(this.neckRuff);

		// 头部 + 冠羽 + 双角 + 猛禽眉骨 + 喙 + 猛禽弯钩喙尖
		this.neckHead = new ModelRenderer(this, 0, 13);
		this.neckHead.addBox(-1.5F, -2.5F, -4.0F, 3, 3, 4);
		this.neckHead.setRotationPoint(0.0F, -1.0F, -3.8F);
		this.body.addChild(this.neckHead);

		this.beak = new ModelRenderer(this, 14, 13);
		this.beak.addBox(-0.8F, -0.8F, -3.5F, 2, 1, 4);
		this.beak.setRotationPoint(-0.2F, -0.6F, -3.5F);
		this.beak.rotateAngleX = 0.12F;
		this.neckHead.addChild(this.beak);

		// 攻击性弯钩猛禽喙尖（仅携带攻击性喙爪的个体显示）
		this.beakHook = new ModelRenderer(this, 14, 13);
		this.beakHook.addBox(-0.5F, -0.2F, -1.6F, 1, 2, 2);
		this.beakHook.setRotationPoint(0.2F, -0.2F, -3.1F);
		this.beakHook.rotateAngleX = 0.52F;
		this.beak.addChild(this.beakHook);

		// 冠羽（冠羽型 / 猛禽型 / 王冠型显示）
		this.crestFront = new ModelRenderer(this, 46, 6);
		this.crestFront.addBox(-0.5F, -2.4F, -0.5F, 1, 3, 2);
		this.crestFront.setRotationPoint(0.0F, -2.2F, -2.6F);
		this.crestFront.rotateAngleX = -0.48F;
		this.neckHead.addChild(this.crestFront);

		this.crestRear = new ModelRenderer(this, 46, 6);
		this.crestRear.addBox(-0.5F, -2.8F, -0.5F, 1, 3, 2);
		this.crestRear.setRotationPoint(0.0F, -2.2F, -1.1F);
		this.crestRear.rotateAngleX = -0.72F;
		this.neckHead.addChild(this.crestRear);

		// 王冠型：高耸中央王冠羽翎
		this.royalCrown = new ModelRenderer(this, 40, 26);
		this.royalCrown.addBox(-0.5F, -3.8F, -0.5F, 1, 4, 2);
		this.royalCrown.setRotationPoint(0.0F, -2.4F, -1.9F);
		this.royalCrown.rotateAngleX = -0.32F;
		this.neckHead.addChild(this.royalCrown);

		// 双角型：两侧后掠耳羽角
		this.hornLeft = new ModelRenderer(this, 53, 6);
		this.hornLeft.addBox(-0.5F, -2.8F, -0.5F, 1, 3, 1);
		this.hornLeft.setRotationPoint(1.25F, -2.2F, -1.6F);
		this.hornLeft.rotateAngleX = -0.46F;
		this.hornLeft.rotateAngleZ = 0.48F;
		this.neckHead.addChild(this.hornLeft);

		this.hornRight = new ModelRenderer(this, 53, 6);
		this.hornRight.mirror = true;
		this.hornRight.addBox(-0.5F, -2.8F, -0.5F, 1, 3, 1);
		this.hornRight.setRotationPoint(-1.25F, -2.2F, -1.6F);
		this.hornRight.rotateAngleX = -0.46F;
		this.hornRight.rotateAngleZ = -0.48F;
		this.neckHead.addChild(this.hornRight);

		// 猛禽型：凌厉眉骨饰羽
		this.browLeft = new ModelRenderer(this, 30, 26);
		this.browLeft.addBox(-0.4F, -0.5F, -1.5F, 1, 1, 3);
		this.browLeft.setRotationPoint(1.3F, -2.1F, -2.4F);
		this.browLeft.rotateAngleZ = -0.18F;
		this.neckHead.addChild(this.browLeft);

		this.browRight = new ModelRenderer(this, 30, 26);
		this.browRight.mirror = true;
		this.browRight.addBox(-0.6F, -0.5F, -1.5F, 1, 1, 3);
		this.browRight.setRotationPoint(-1.3F, -2.1F, -2.4F);
		this.browRight.rotateAngleZ = 0.18F;
		this.neckHead.addChild(this.browRight);

		// 楔形尾羽 + 燕尾/王冠 V 形长尾翎
		this.tail = new ModelRenderer(this, 26, 8);
		this.tail.addBox(-2.0F, -0.5F, 0.0F, 4, 1, 6);
		this.tail.setRotationPoint(0.0F, -0.5F, 4.0F);
		this.body.addChild(this.tail);

		this.tailForkLeft = new ModelRenderer(this, 0, 26);
		this.tailForkLeft.addBox(-0.5F, -0.5F, 0.0F, 1, 1, 5);
		this.tailForkLeft.setRotationPoint(1.2F, 0.0F, 5.2F);
		this.tailForkLeft.rotateAngleY = 0.28F;
		this.tailForkLeft.rotateAngleX = 0.06F;
		this.tail.addChild(this.tailForkLeft);

		this.tailForkRight = new ModelRenderer(this, 0, 26);
		this.tailForkRight.mirror = true;
		this.tailForkRight.addBox(-0.5F, -0.5F, 0.0F, 1, 1, 5);
		this.tailForkRight.setRotationPoint(-1.2F, 0.0F, 5.2F);
		this.tailForkRight.rotateAngleY = -0.28F;
		this.tailForkRight.rotateAngleX = 0.06F;
		this.tail.addChild(this.tailForkRight);

		// 凤尾型 / 风暴型：中央修长飘逸尾翎
		this.tailPlumeCenter = new ModelRenderer(this, 0, 26);
		this.tailPlumeCenter.addBox(-0.5F, -0.5F, 0.0F, 1, 1, 7);
		this.tailPlumeCenter.setRotationPoint(0.0F, -0.2F, 5.2F);
		this.tailPlumeCenter.rotateAngleX = 0.14F;
		this.tail.addChild(this.tailPlumeCenter);

		// 双段后掠翼 + 宽翼型延展信天翁主羽翼尖
		this.wingInnerLeft = new ModelRenderer(this, 0, 20);
		this.wingInnerLeft.addBox(-0.6F, -0.5F, -1.5F, 8, 1, 5);
		this.wingInnerLeft.setRotationPoint(1.8F, -1.2F, -1.5F);
		this.body.addChild(this.wingInnerLeft);

		this.wingOuterLeft = new ModelRenderer(this, 26, 20);
		this.wingOuterLeft.addBox(-0.6F, -0.5F, -1.0F, 8, 1, 4);
		this.wingOuterLeft.setRotationPoint(7.0F, 0.0F, 0.2F);
		this.wingInnerLeft.addChild(this.wingOuterLeft);

		this.wingTipLeft = new ModelRenderer(this, 14, 26);
		this.wingTipLeft.addBox(-0.4F, -0.5F, -1.0F, 4, 1, 3);
		this.wingTipLeft.setRotationPoint(7.2F, 0.0F, 0.5F);
		this.wingOuterLeft.addChild(this.wingTipLeft);

		this.wingInnerRight = new ModelRenderer(this, 0, 20);
		this.wingInnerRight.mirror = true;
		this.wingInnerRight.addBox(-7.4F, -0.5F, -1.5F, 8, 1, 5);
		this.wingInnerRight.setRotationPoint(-1.8F, -1.2F, -1.5F);
		this.body.addChild(this.wingInnerRight);

		this.wingOuterRight = new ModelRenderer(this, 26, 20);
		this.wingOuterRight.mirror = true;
		this.wingOuterRight.addBox(-7.4F, -0.5F, -1.0F, 8, 1, 4);
		this.wingOuterRight.setRotationPoint(-7.0F, 0.0F, 0.2F);
		this.wingInnerRight.addChild(this.wingOuterRight);

		this.wingTipRight = new ModelRenderer(this, 14, 26);
		this.wingTipRight.mirror = true;
		this.wingTipRight.addBox(-3.6F, -0.5F, -1.0F, 4, 1, 3);
		this.wingTipRight.setRotationPoint(-7.2F, 0.0F, 0.5F);
		this.wingOuterRight.addChild(this.wingTipRight);

		// 细腿 + 蹼足 + 猛禽攻击利爪（停栖时脚底与爪尖齐平于 Y=23.9，绝不扎进肩膀或地面）
		this.legLeft = new ModelRenderer(this, 46, 0);
		this.legLeft.addBox(-0.5F, 0.0F, -0.5F, 1, 3, 1);
		this.legLeft.setRotationPoint(1.2F, 1.8F, 0.2F);
		this.body.addChild(this.legLeft);

		this.footLeft = new ModelRenderer(this, 50, 0);
		this.footLeft.addBox(-1.0F, 0.0F, -2.0F, 2, 1, 3);
		this.footLeft.setRotationPoint(0.0F, 2.2F, 0.0F);
		this.legLeft.addChild(this.footLeft);

		this.talonLeft = new ModelRenderer(this, 46, 0);
		this.talonLeft.addBox(-0.5F, 0.0F, -2.0F, 1, 1, 2);
		this.talonLeft.setRotationPoint(0.0F, 0.0F, -1.6F);
		this.footLeft.addChild(this.talonLeft);

		this.legRight = new ModelRenderer(this, 46, 0);
		this.legRight.addBox(-0.5F, 0.0F, -0.5F, 1, 3, 1);
		this.legRight.setRotationPoint(-1.2F, 1.8F, 0.2F);
		this.body.addChild(this.legRight);

		this.footRight = new ModelRenderer(this, 50, 0);
		this.footRight.addBox(-1.0F, 0.0F, -2.0F, 2, 1, 3);
		this.footRight.setRotationPoint(0.0F, 2.2F, 0.0F);
		this.legRight.addChild(this.footRight);

		this.talonRight = new ModelRenderer(this, 46, 0);
		this.talonRight.mirror = true;
		this.talonRight.addBox(-0.5F, 0.0F, -2.0F, 1, 1, 2);
		this.talonRight.setRotationPoint(0.0F, 0.0F, -1.6F);
		this.footRight.addChild(this.talonRight);
	}

	@Override
	public void setLivingAnimations(EntityLivingBase entity, float limbSwing, float limbSwingAmount, float partialTicks) {
		if(entity instanceof EntityEuropaFlier) {
			EntityEuropaFlier bird = (EntityEuropaFlier) entity;
			this.interpPhase = bird.prevWingPhase + (bird.wingPhase - bird.prevWingPhase) * partialTicks;
			this.interpPerch = bird.prevPerchBlend + (bird.perchBlend - bird.prevPerchBlend) * partialTicks;
			this.interpGlide = bird.prevGlideBlend + (bird.glideBlend - bird.prevGlideBlend) * partialTicks;
			if(entity instanceof EntityAcidPetrel) {
				EntityAcidPetrel gull = (EntityAcidPetrel) entity;
				this.interpIdleAge = gull.prevTameIdleAnimAge + (gull.tameIdleAnimAge - gull.prevTameIdleAnimAge) * partialTicks;
			} else {
				this.interpIdleAge = 0.0F;
			}
		} else {
			this.interpPhase = 0.0F;
			this.interpPerch = 0.0F;
			this.interpGlide = 0.0F;
			this.interpIdleAge = 0.0F;
		}
	}

	@Override
	public void render(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scale) {
		setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entity);

		boolean wideWingScale = false;
		if(entity instanceof EntityAcidPetrel) {
			EntityAcidPetrel gull = (EntityAcidPetrel) entity;
			int morph = gull.getMorphType();
			boolean combat = gull.hasCombatBeakTalons();
			boolean isRoyal = (morph == EntityAcidPetrel.MORPH_ROYAL);
			boolean isTempest = (morph == EntityAcidPetrel.MORPH_TEMPEST);
			boolean isPlume = (morph == EntityAcidPetrel.MORPH_PLUME);
			boolean isArmored = (morph == EntityAcidPetrel.MORPH_ARMORED);
			boolean isRazor = (morph == EntityAcidPetrel.MORPH_RAZORWING);
			boolean hasCrest = (morph == EntityAcidPetrel.MORPH_CRESTED
					|| morph == EntityAcidPetrel.MORPH_RAPTOR
					|| isRoyal || isPlume || isTempest);
			boolean isHorned = (morph == EntityAcidPetrel.MORPH_HORNED || isTempest);
			boolean hasBrow = (morph == EntityAcidPetrel.MORPH_RAPTOR || isArmored || isRazor || isTempest);
			boolean hasRuff = (morph == EntityAcidPetrel.MORPH_RUFFED || isRoyal || isArmored);
			boolean hasFork = (morph == EntityAcidPetrel.MORPH_FORKTAIL || isRoyal || isPlume || isRazor || isTempest);
			boolean hasPlumeTail = (isPlume || isTempest);
			boolean hasWingTips = (morph == EntityAcidPetrel.MORPH_BROADWING || isRazor || isTempest);
			wideWingScale = hasWingTips;

			this.crestFront.showModel = hasCrest;
			this.crestRear.showModel = hasCrest;
			this.royalCrown.showModel = isRoyal || isTempest;
			this.hornLeft.showModel = isHorned;
			this.hornRight.showModel = isHorned;
			this.browLeft.showModel = hasBrow;
			this.browRight.showModel = hasBrow;
			this.neckRuff.showModel = hasRuff;
			this.chestArmor.showModel = isArmored;
			this.tailForkLeft.showModel = hasFork;
			this.tailForkRight.showModel = hasFork;
			this.tailPlumeCenter.showModel = hasPlumeTail;
			this.wingTipLeft.showModel = hasWingTips && this.interpPerch < 0.65F;
			this.wingTipRight.showModel = hasWingTips && this.interpPerch < 0.65F;
			this.beakHook.showModel = combat;
			this.talonLeft.showModel = combat;
			this.talonRight.showModel = combat;
		} else {
			this.crestFront.showModel = false;
			this.crestRear.showModel = false;
			this.royalCrown.showModel = false;
			this.hornLeft.showModel = false;
			this.hornRight.showModel = false;
			this.browLeft.showModel = false;
			this.browRight.showModel = false;
			this.neckRuff.showModel = false;
			this.chestArmor.showModel = false;
			this.tailForkLeft.showModel = false;
			this.tailForkRight.showModel = false;
			this.tailPlumeCenter.showModel = false;
			this.wingTipLeft.showModel = false;
			this.wingTipRight.showModel = false;
			this.beakHook.showModel = false;
			this.talonLeft.showModel = false;
			this.talonRight.showModel = false;
		}

		if(wideWingScale && this.interpPerch < 0.5F) {
			GL11.glPushMatrix();
			GL11.glScalef(1.12F, 1.0F, 1.04F);
			this.body.render(scale);
			GL11.glPopMatrix();
		} else {
			this.body.render(scale);
		}
	}

	@Override
	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scale, Entity entity) {
		float p = this.interpPerch;
		float g = this.interpGlide;
		float phase = this.interpPhase;
		boolean attacking = (entity instanceof EntityEuropaFlier) && ((EntityEuropaFlier) entity).isPeckingVisual();
		EntityAcidPetrel petrel = (entity instanceof EntityAcidPetrel) ? (EntityAcidPetrel) entity : null;
		boolean tamed = (petrel != null) && petrel.isTamed();
		boolean shoulder = (petrel != null) && petrel.isShoulderPerched();
		int shoulderSide = (petrel != null) ? petrel.getShoulderSide() : 0;
		boolean happy = (petrel != null) && petrel.happyAnimTicks > 0;
		boolean carrying = (petrel != null) && petrel.getCarriedDisplayStack() != null;

		// 共享模型实例：先将所有可能被驯服细节动画改动的骨骼重置到默认姿态，防止影响野生海鸥
		this.body.rotateAngleZ = 0.0F;
		this.beak.rotateAngleX = 0.12F;
		this.crestFront.rotateAngleX = -0.48F;
		this.crestRear.rotateAngleX = -0.72F;
		this.royalCrown.rotateAngleX = -0.32F;
		this.hornLeft.rotateAngleX = -0.46F;
		this.hornRight.rotateAngleX = -0.46F;
		this.tail.rotateAngleY = 0.0F;
		this.tailForkLeft.rotateAngleY = 0.28F;
		this.tailForkRight.rotateAngleY = -0.28F;
		this.wingInnerLeft.rotateAngleX = 0.0F;
		this.wingInnerRight.rotateAngleX = 0.0F;
		this.legLeft.rotateAngleZ = 0.0F;
		this.legRight.rotateAngleZ = 0.0F;

		float flapInnerZ = MathHelper.sin(phase) * 0.62F - 0.06F;
		float flapOuterZ = MathHelper.sin(phase - 0.85F) * 0.56F + 0.08F;
		float glideInnerZ = -0.10F + MathHelper.sin(ageInTicks * 0.07F) * 0.04F;
		float glideOuterZ = 0.16F + MathHelper.sin(ageInTicks * 0.07F) * 0.03F;

		float flyInnerZ = flapInnerZ + (glideInnerZ - flapInnerZ) * g;
		float flyOuterZ = flapOuterZ + (glideOuterZ - flapOuterZ) * g;
		float flyInnerY = -0.16F;
		float flyOuterY = -0.10F;

		float perchInnerY = -1.36F;
		float perchInnerZ = 0.20F;
		float perchOuterY = -0.18F;
		float perchOuterZ = 0.04F;

		// 开心互动（喂食/口哨应答/归还战利品）：即使在停肩或停栖时也会俏皮轻扑双翼
		if(happy && p > 0.5F) {
			float flutter = MathHelper.sin(ageInTicks * 1.15F);
			perchInnerY = -0.92F + flutter * 0.18F;
			perchInnerZ = -0.12F + flutter * 0.34F;
			perchOuterZ = 0.16F - flutter * 0.18F;
		}

		float innerY = flyInnerY + (perchInnerY - flyInnerY) * p;
		float innerZ = flyInnerZ + (perchInnerZ - flyInnerZ) * p;
		float outerY = flyOuterY + (perchOuterY - flyOuterY) * p;
		float outerZ = flyOuterZ + (perchOuterZ - flyOuterZ) * p;

		// 贴身俯冲啄抓时双翼后掠收拢呈猛禽扑击姿态
		if(attacking && p < 0.5F) {
			innerY -= 0.42F;
			outerY -= 0.22F;
			innerZ = -0.18F + MathHelper.sin(ageInTicks * 1.1F) * 0.14F;
			outerZ = 0.12F;
		}

		this.wingInnerLeft.rotateAngleY = innerY;
		this.wingInnerLeft.rotateAngleZ = innerZ;
		this.wingOuterLeft.rotateAngleY = outerY;
		this.wingOuterLeft.rotateAngleZ = outerZ;

		this.wingInnerRight.rotateAngleY = -innerY;
		this.wingInnerRight.rotateAngleZ = -innerZ;
		this.wingOuterRight.rotateAngleY = -outerY;
		this.wingOuterRight.rotateAngleZ = -outerZ;

		float heave = (1.0F - p) * (1.0F - g) * (-MathHelper.sin(phase) * 0.45F);
		float jab = attacking ? (MathHelper.sin(ageInTicks * 1.45F) * 0.22F) : 0.0F;
		float happyBob = happy ? (Math.abs(MathHelper.sin(ageInTicks * 0.9F)) * -0.45F) : 0.0F;
		this.body.rotationPointY = 18.8F + heave + happyBob;
		this.body.rotateAngleX = -0.18F * p + (attacking ? (0.34F + jab * 0.5F) : 0.0F);

		// 鲜活的鸟类头部动态：左顾右盼（快转+凝视停顿）、好奇歪头、轻点点头；停肩时主动避开玩家头部防穿脸
		float headYawRad;
		float headPitchRad;
		float headRollRad;
		if(attacking) {
			headYawRad = 0.0F;
			headPitchRad = 0.36F + jab;
			headRollRad = 0.0F;
		} else {
			int eid = (entity != null) ? entity.getEntityId() : 1;
			float cycle = (ageInTicks + (eid * 17.3F)) * (p > 0.5F ? 0.026F : 0.020F);
			int step = MathHelper.floor_float(cycle);
			float frac = cycle - step;
			// 鸟类特征：前 18% 时间利落转头，随后 82% 专注停顿凝视
			float t = MathHelper.clamp_float(frac * 5.5F, 0.0F, 1.0F);
			float ease = t * t * (3.0F - 2.0F * t);

			float y0 = gullHashSigned(eid, step, 1);
			float y1 = gullHashSigned(eid, step + 1, 1);
			float p0 = gullHashSigned(eid, step, 2);
			float p1 = gullHashSigned(eid, step + 1, 2);
			float r0 = gullHashSigned(eid, step, 3);
			float r1 = gullHashSigned(eid, step + 1, 3);

			float scanYaw = y0 + (y1 - y0) * ease;
			float scanPitch = p0 + (p1 - p0) * ease;
			float scanRoll = r0 + (r1 - r0) * ease;

			if(shoulder) {
				// 停在左肩(1)偏向正前~左外侧，右肩(2)偏向正前~右外侧，偶尔好奇歪头瞄一眼但不穿进玩家脑袋
				float rawYaw = (shoulderSide == 1)
						? (0.14F + scanYaw * 0.42F)
						: (-0.14F + scanYaw * 0.42F);
				headYawRad = (shoulderSide == 1)
						? MathHelper.clamp_float(rawYaw, -0.14F, 0.62F)
						: MathHelper.clamp_float(rawYaw, -0.62F, 0.14F);
				headPitchRad = 0.12F + scanPitch * 0.18F + MathHelper.sin(ageInTicks * 0.12F + eid) * 0.04F;
				headRollRad = scanRoll * 0.24F;
			} else if(p > 0.5F) {
				// 地面停栖：灵动四处张望 + 好奇歪头
				float baseYaw = MathHelper.clamp_float(netHeadYaw, -45.0F, 45.0F) * (float) (Math.PI / 180.0D);
				headYawRad = MathHelper.clamp_float(baseYaw * 0.45F + scanYaw * 0.56F, -0.78F, 0.78F);
				headPitchRad = 0.14F + scanPitch * 0.22F;
				headRollRad = scanRoll * 0.22F;
			} else {
				// 空中飞行/盘旋：自然左右巡视 + 轻微低头搜寻猎物/落点
				float baseYaw = MathHelper.clamp_float(netHeadYaw, -40.0F, 40.0F) * (float) (Math.PI / 180.0D);
				headYawRad = MathHelper.clamp_float(baseYaw * 0.55F + scanYaw * 0.30F, -0.58F, 0.58F);
				headPitchRad = (carrying ? -0.08F : 0.08F) + scanPitch * 0.12F;
				headRollRad = scanRoll * 0.10F;
			}

			if(happy) {
				headPitchRad += MathHelper.sin(ageInTicks * 0.95F) * 0.22F - 0.10F;
				headRollRad += MathHelper.sin(ageInTicks * 0.55F) * 0.18F;
			}
		}

		this.neckHead.rotateAngleX = headPitchRad;
		this.neckHead.rotateAngleY = headYawRad;
		this.neckHead.rotateAngleZ = headRollRad;

		// 俯冲掠击时猛禽利爪猛烈前探抓挠；停栖/停肩时利爪水平放平贴合接触面，绝不穿进肩部或地板
		float legAngle = attacking ? (-0.95F + jab * 0.4F) : (1.28F * (1.0F - p) + 0.14F * p);
		this.legLeft.rotateAngleX = legAngle;
		this.legRight.rotateAngleX = legAngle;
		float talonCurl = attacking ? 0.65F : ((1.0F - p) * 0.44F);
		this.talonLeft.rotateAngleX = talonCurl;
		this.talonRight.rotateAngleX = talonCurl;
		this.tail.rotateAngleX = -0.10F * p + (1.0F - p) * (0.04F + MathHelper.sin(phase * 0.5F) * 0.05F)
				+ (happy ? MathHelper.sin(ageInTicks * 1.1F) * 0.14F : 0.0F);

		// ==================== 仅限驯服海鸥的细节小动画层 ====================
		if(tamed && !attacking) {
			int eid = entity.getEntityId();
			// 1. 常驻细腻呼吸起伏、羽冠微风颤动与尾羽轻平衡
			if(p > 0.5F) {
				float breath = MathHelper.sin(ageInTicks * 0.095F + eid * 1.7F);
				this.body.rotationPointY += breath * 0.11F;
				this.body.rotateAngleX += breath * 0.018F;
				this.tail.rotateAngleX -= breath * 0.032F;
				float crestSway = MathHelper.sin(ageInTicks * 0.14F + eid) * 0.045F;
				this.crestFront.rotateAngleX += crestSway;
				this.crestRear.rotateAngleX += crestSway * 1.15F;
				this.royalCrown.rotateAngleX += crestSway * 1.25F;
				this.hornLeft.rotateAngleX += crestSway * 0.85F;
				this.hornRight.rotateAngleX += crestSway * 0.85F;
			} else {
				// 飞行时的尾翎气动张合与冠羽迎风轻振
				float windFlutter = MathHelper.sin(ageInTicks * 0.65F + eid) * 0.07F;
				this.crestFront.rotateAngleX += windFlutter;
				this.crestRear.rotateAngleX += windFlutter * 1.2F;
				this.royalCrown.rotateAngleX += windFlutter * 1.3F;
				float tailSpread = 0.08F * g + MathHelper.sin(phase * 0.5F) * 0.04F;
				this.tailForkLeft.rotateAngleY = 0.28F + tailSpread;
				this.tailForkRight.rotateAngleY = -0.28F - tailSpread;
			}

			// 2. 轮播细节交互小动作（停栖 / 停肩时触发）
			int idleType = petrel.tameIdleAnimType;
			int idleDur = petrel.tameIdleAnimDuration;
			if(idleType != EntityAcidPetrel.IDLE_ANIM_NONE && idleDur > 0 && p > 0.65F && !happy) {
				float norm = MathHelper.clamp_float(this.interpIdleAge / (float) idleDur, 0.0F, 1.0F);
				// 平滑淡入淡出包络（前 18% 缓入，后 18% 缓出）
				float envIn = MathHelper.clamp_float(norm / 0.18F, 0.0F, 1.0F);
				float envOut = MathHelper.clamp_float((1.0F - norm) / 0.18F, 0.0F, 1.0F);
				float env = envIn * envIn * (3.0F - 2.0F * envIn) * envOut * envOut * (3.0F - 2.0F * envOut);

				switch(idleType) {
				case EntityAcidPetrel.IDLE_ANIM_PREEN_LEFT:
				case EntityAcidPetrel.IDLE_ANIM_PREEN_RIGHT: {
					float dir = (idleType == EntityAcidPetrel.IDLE_ANIM_PREEN_LEFT) ? 1.0F : -1.0F;
					float nibble = MathHelper.sin(this.interpIdleAge * 0.72F);
					float nibblePos = Math.max(0.0F, nibble);
					// 转头探向翼根轻啄理羽
					this.neckHead.rotateAngleY = this.neckHead.rotateAngleY * (1.0F - env) + (dir * 0.96F) * env;
					this.neckHead.rotateAngleX = this.neckHead.rotateAngleX * (1.0F - env) + (0.56F + nibble * 0.14F) * env;
					this.neckHead.rotateAngleZ = this.neckHead.rotateAngleZ * (1.0F - env) + (-dir * 0.30F) * env;
					this.beak.rotateAngleX = 0.12F + nibblePos * 0.16F * env;
					this.body.rotateAngleZ += dir * 0.07F * env;
					// 被梳理一侧的翅膀微微蓬起外展配合
					if(dir > 0.0F) {
						this.wingInnerLeft.rotateAngleY += 0.24F * env;
						this.wingInnerLeft.rotateAngleZ -= (0.20F + nibblePos * 0.08F) * env;
					} else {
						this.wingInnerRight.rotateAngleY -= 0.24F * env;
						this.wingInnerRight.rotateAngleZ += (0.20F + nibblePos * 0.08F) * env;
					}
					break;
				}
				case EntityAcidPetrel.IDLE_ANIM_FLUFF_SHAKE: {
					// 全身高频抖落灰尘 + 双翼蓬松微张 + 尾羽快摆
					float decay = (1.0F - norm * 0.55F) * env;
					float shake = MathHelper.sin(this.interpIdleAge * 2.35F) * decay;
					this.body.rotateAngleZ += shake * 0.24F;
					this.body.rotationPointY -= Math.abs(shake) * 0.26F;
					this.neckHead.rotateAngleZ += shake * 0.42F;
					this.neckHead.rotateAngleY += shake * 0.28F;
					float puff = 0.28F * env + Math.abs(shake) * 0.16F;
					this.wingInnerLeft.rotateAngleY += puff;
					this.wingInnerLeft.rotateAngleZ -= puff * 0.85F;
					this.wingInnerRight.rotateAngleY -= puff;
					this.wingInnerRight.rotateAngleZ += puff * 0.85F;
					this.tail.rotateAngleY += shake * 0.34F;
					this.tail.rotateAngleX += 0.10F * env;
					break;
				}
				case EntityAcidPetrel.IDLE_ANIM_WING_STRETCH: {
					// 优雅单侧舒展翅膀伸懒腰 + 同侧腿轻微后伸
					float s = (petrel.tameStretchSide >= 0) ? 1.0F : -1.0F;
					float hold = MathHelper.sin(norm * (float) Math.PI);
					float stretch = hold * hold * (3.0F - 2.0F * hold);
					this.body.rotateAngleZ += -s * 0.11F * stretch;
					this.body.rotateAngleX += 0.07F * stretch;
					this.neckHead.rotateAngleX -= 0.10F * stretch;
					this.tail.rotateAngleY += s * 0.16F * stretch;
					if(s > 0.0F) {
						this.wingInnerLeft.rotateAngleY += 0.88F * stretch;
						this.wingInnerLeft.rotateAngleZ -= 0.36F * stretch;
						this.wingInnerLeft.rotateAngleX += 0.18F * stretch;
						this.wingOuterLeft.rotateAngleY += 0.18F * stretch;
						this.wingOuterLeft.rotateAngleZ += 0.12F * stretch;
						if(!shoulder) {
							this.legLeft.rotateAngleX += 0.42F * stretch;
						}
					} else {
						this.wingInnerRight.rotateAngleY -= 0.88F * stretch;
						this.wingInnerRight.rotateAngleZ += 0.36F * stretch;
						this.wingInnerRight.rotateAngleX += 0.18F * stretch;
						this.wingOuterRight.rotateAngleY -= 0.18F * stretch;
						this.wingOuterRight.rotateAngleZ -= 0.12F * stretch;
						if(!shoulder) {
							this.legRight.rotateAngleX += 0.42F * stretch;
						}
					}
					break;
				}
				case EntityAcidPetrel.IDLE_ANIM_CURIOUS_TILT: {
					// 好奇大歪头凝视 + 原地交替轻踏小碎步
					float s = (petrel.tameStretchSide >= 0) ? 1.0F : -1.0F;
					float trans = MathHelper.clamp_float((norm - 0.48F) / 0.14F, 0.0F, 1.0F);
					float smoothTilt = (1.0F - trans) + (-0.78F) * trans;
					this.neckHead.rotateAngleZ = this.neckHead.rotateAngleZ * (1.0F - env) + (s * 0.48F * smoothTilt) * env;
					this.neckHead.rotateAngleX += (-0.12F) * env;
					this.body.rotateAngleX += 0.08F * env;
					if(!shoulder) {
						float step = MathHelper.sin(this.interpIdleAge * 0.65F) * env;
						this.legLeft.rotateAngleX -= Math.max(0.0F, step) * 0.28F;
						this.legRight.rotateAngleX -= Math.max(0.0F, -step) * 0.28F;
						this.body.rotationPointY -= Math.abs(step) * 0.18F;
					}
					break;
				}
				case EntityAcidPetrel.IDLE_ANIM_CHIRP_NOD: {
					// 欢快两连点头鸣叫 + 尾羽连翘
					float chirps = MathHelper.sin(norm * (float) Math.PI * 2.0F);
					float up = Math.max(0.0F, chirps);
					this.neckHead.rotateAngleX -= up * 0.28F;
					this.beak.rotateAngleX = 0.12F + up * 0.22F;
					this.body.rotationPointY -= up * 0.28F;
					this.tail.rotateAngleX -= up * 0.22F;
					this.tail.rotateAngleY += chirps * 0.14F;
					this.crestFront.rotateAngleX -= up * 0.16F;
					this.crestRear.rotateAngleX -= up * 0.18F;
					this.royalCrown.rotateAngleX -= up * 0.20F;
					break;
				}
				case EntityAcidPetrel.IDLE_ANIM_DOZE: {
					// 角落惬意缩脖打盹：身体轻沉 + 慢呼吸 + 垂头微晃
					float slowBreath = MathHelper.sin(this.interpIdleAge * 0.075F);
					this.body.rotationPointY += 0.42F * env + slowBreath * 0.14F * env;
					this.body.rotateAngleX += (-0.06F + slowBreath * 0.025F) * env;
					this.neckHead.rotateAngleX = this.neckHead.rotateAngleX * (1.0F - env) + (0.44F + slowBreath * 0.05F) * env;
					this.neckHead.rotateAngleY = this.neckHead.rotateAngleY * (1.0F - env * 0.85F);
					this.neckHead.rotateAngleZ = this.neckHead.rotateAngleZ * (1.0F - env) + (0.14F * MathHelper.sin(this.interpIdleAge * 0.04F)) * env;
					this.tail.rotateAngleX += 0.08F * env;
					break;
				}
				default:
					break;
				}
			}
		}
	}

	private static float gullHashSigned(int entityId, int step, int channel) {
		int h = entityId * 73856093 ^ step * 19349663 ^ channel * 83492791;
		h = (h ^ (h >>> 13)) * 1274126177;
		h = (h ^ (h >>> 16)) & 0xFFFF;
		return (h / 32767.5F) - 1.0F;
	}

	public ModelRenderer getBodyRenderer() {
		return this.body;
	}

	public ModelRenderer getHeadRenderer() {
		return this.neckHead;
	}
}
