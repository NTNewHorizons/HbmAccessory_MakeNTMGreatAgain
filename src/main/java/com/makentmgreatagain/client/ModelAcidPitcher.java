package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.makentmgreatagain.europa.entity.EntityAcidPitcher;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;

/**
 * 「蚀雾捕酸笼」(EntityAcidPitcher) 3D 活体捕食植物模型：
 * <ul>
 *   <li>底部 4 条主锚根 + 4 条细侧须扎进岩表；</li>
 *   <li>主囊为<b>真实中空厚壁八角肉囊</b>（外侧厚重紫褐脉纹，内壁清晰可见，玩家被吞入囊内时四壁与合拢齿瓣真正将其包裹）；</li>
 *   <li>囊内蓄有随蓄酸度（0..100）实时升降并微微晃动的暗绿酸液面；</li>
 *   <li>顶部 4 瓣带骨刺倒钩的肉质盖瓣支持丝滑呼吸、猛然张口、紧闭合盖蠕动消化与痛嘶反张吐人动画。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class ModelAcidPitcher extends ModelBase {

	private final ModelRenderer rootBase;
	private final ModelRenderer sacPivot;
	private final ModelRenderer sacBody;
	private final ModelRenderer acidPool;
	private final ModelRenderer[] lidPivots = new ModelRenderer[4];
	private final ModelRenderer[] tendrils = new ModelRenderer[4];

	private float renderPartialTicks = 0.0F;
	private float sacScaleXZ = 1.0F;
	private float sacScaleY = 1.0F;
	private float acidSurfaceY = -6.0F;

	public ModelAcidPitcher() {
		this.textureWidth = 128;
		this.textureHeight = 128;

		// ---- 1. 贴地锚根底座 (Y = 24 为地面) ----
		this.rootBase = new ModelRenderer(this, 0, 0);
		this.rootBase.setRotationPoint(0.0F, 24.0F, 0.0F);

		// 底部厚根盘 (16x4x16) UV (0, 0)
		ModelRenderer rootCore = new ModelRenderer(this, 0, 0);
		rootCore.addBox(-8.0F, -4.0F, -8.0F, 16, 4, 16);
		this.rootBase.addChild(rootCore);

		// 4 条粗壮抓地主根 + 4 条对角辅根 UV (64, 0)
		for(int i = 0; i < 4; i++) {
			ModelRenderer legPivot = new ModelRenderer(this, 0, 0);
			legPivot.rotateAngleY = (float) (i * Math.PI * 0.5D);
			this.rootBase.addChild(legPivot);

			ModelRenderer mainRoot = new ModelRenderer(this, 64, 0);
			mainRoot.setRotationPoint(0.0F, -3.5F, 6.5F);
			mainRoot.addBox(-2.5F, -2.0F, 0.0F, 5, 4, 9);
			mainRoot.rotateAngleX = -0.34F;
			legPivot.addChild(mainRoot);

			ModelRenderer diagPivot = new ModelRenderer(this, 0, 0);
			diagPivot.rotateAngleY = (float) (i * Math.PI * 0.5D + Math.PI * 0.25D);
			this.rootBase.addChild(diagPivot);

			ModelRenderer subRoot = new ModelRenderer(this, 64, 14);
			subRoot.setRotationPoint(0.0F, -2.5F, 6.0F);
			subRoot.addBox(-1.5F, -1.5F, 0.0F, 3, 3, 7);
			subRoot.rotateAngleX = -0.26F;
			diagPivot.addChild(subRoot);
		}

		// ---- 2. 中空厚壁主肉囊（围绕根颈 Y=21 摇曳、膨胀、蠕动） ----
		this.sacPivot = new ModelRenderer(this, 0, 0);
		this.sacPivot.setRotationPoint(0.0F, 21.0F, 0.0F);

		this.sacBody = new ModelRenderer(this, 0, 0);
		this.sacBody.setRotationPoint(0.0F, 0.0F, 0.0F);
		this.sacPivot.addChild(this.sacBody);

		// 囊底碗盆 (18x4x18) UV (0, 20)
		ModelRenderer sacFloor = new ModelRenderer(this, 0, 20);
		sacFloor.addBox(-9.0F, -4.0F, -9.0F, 18, 4, 18);
		this.sacBody.addChild(sacFloor);

		// 4 面厚肉囊壁（每面厚 3，宽 16，高 22，中空内腔 14x14 完整容纳玩家） UV (0, 44)
		for(int i = 0; i < 4; i++) {
			ModelRenderer sidePivot = new ModelRenderer(this, 0, 0);
			sidePivot.rotateAngleY = (float) (i * Math.PI * 0.5D);
			this.sacBody.addChild(sidePivot);

			// 主囊壁
			ModelRenderer wall = new ModelRenderer(this, 0, 44);
			wall.addBox(-8.0F, -25.0F, 7.0F, 16, 22, 3);
			sidePivot.addChild(wall);

			// 下腹鼓胀肉肋 (14x12x2) UV (40, 44)
			ModelRenderer bellyRib = new ModelRenderer(this, 40, 44);
			bellyRib.addBox(-7.0F, -15.0F, 9.5F, 14, 12, 2);
			sidePivot.addChild(bellyRib);

			// 外翻厚囊唇 (18x4x4) UV (0, 72)
			ModelRenderer lip = new ModelRenderer(this, 0, 72);
			lip.addBox(-9.0F, -27.5F, 6.8F, 18, 4, 4);
			sidePivot.addChild(lip);

			// 对角八角收圆肉柱 (5x21x5) UV (74, 44)
			ModelRenderer cornerPivot = new ModelRenderer(this, 0, 0);
			cornerPivot.rotateAngleY = (float) (i * Math.PI * 0.5D + Math.PI * 0.25D);
			this.sacBody.addChild(cornerPivot);

			ModelRenderer corner = new ModelRenderer(this, 74, 44);
			corner.addBox(-2.5F, -24.5F, 8.2F, 5, 21, 5);
			cornerPivot.addChild(corner);

			// 口缘下垂触须 (2x10x2) UV (96, 44)
			ModelRenderer tendril = new ModelRenderer(this, 96, 44);
			tendril.setRotationPoint(0.0F, -24.5F, 11.2F);
			tendril.addBox(-1.0F, 0.0F, -1.0F, 2, 10, 2);
			tendril.rotateAngleX = 0.22F;
			cornerPivot.addChild(tendril);
			this.tendrils[i] = tendril;
		}

		// ---- 3. 囊内酸液面 (14x2x14) UV (0, 82) ----
		this.acidPool = new ModelRenderer(this, 0, 82);
		this.acidPool.setRotationPoint(0.0F, -8.0F, 0.0F);
		this.acidPool.addBox(-7.0F, -1.0F, -7.0F, 14, 2, 14);
		this.sacBody.addChild(this.acidPool);

		// ---- 4. 顶部 4 瓣带骨齿倒钩盖瓣 ----
		for(int i = 0; i < 4; i++) {
			ModelRenderer mount = new ModelRenderer(this, 0, 0);
			mount.rotateAngleY = (float) (i * Math.PI * 0.5D);
			this.sacBody.addChild(mount);

			ModelRenderer lid = new ModelRenderer(this, 0, 0);
			lid.setRotationPoint(0.0F, -26.5F, 9.2F);
			mount.addChild(lid);
			this.lidPivots[i] = lid;

			// 盖瓣主叶 (14x10x3) UV (56, 72)
			ModelRenderer blade = new ModelRenderer(this, 56, 72);
			blade.addBox(-7.0F, -10.0F, -2.5F, 14, 10, 3);
			lid.addChild(blade);

			// 盖瓣收尖 (9x6x2) UV (56, 86)
			ModelRenderer tip = new ModelRenderer(this, 56, 86);
			tip.setRotationPoint(0.0F, -10.0F, -1.0F);
			tip.addBox(-4.5F, -6.0F, -1.0F, 9, 6, 2);
			tip.rotateAngleX = -0.35F;
			lid.addChild(tip);

			// 3 枚向内弯曲的骨白捕食倒刺 UV (92, 72)
			for(int t = -1; t <= 1; t++) {
				ModelRenderer fang = new ModelRenderer(this, 92, 72);
				fang.setRotationPoint(t * 4.2F, -7.2F, -2.4F);
				fang.addBox(-1.0F, -3.5F, -1.0F, 2, 4, 2);
				fang.rotateAngleX = -0.68F;
				lid.addChild(fang);
			}
		}
	}

	@Override
	public void setLivingAnimations(EntityLivingBase entity, float limbSwing, float limbSwingAmount, float partialTicks) {
		this.renderPartialTicks = partialTicks;
	}

	@Override
	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks,
			float netHeadYaw, float headPitch, float scaleFactor, Entity entity) {
		float lid = 0.45F;
		float bulge = 0.0F;
		float sway = ageInTicks * 0.085F;
		float recoil = 0.0F;
		int acid = 40;
		byte state = EntityAcidPitcher.STATE_IDLE;

		if(entity instanceof EntityAcidPitcher) {
			EntityAcidPitcher p = (EntityAcidPitcher) entity;
			float pt = this.renderPartialTicks;
			lid = p.prevLidOpen + (p.lidOpen - p.prevLidOpen) * pt;
			bulge = p.prevBellyBulge + (p.bellyBulge - p.prevBellyBulge) * pt;
			sway = p.prevSwayPhase + (p.swayPhase - p.prevSwayPhase) * pt;
			recoil = p.prevRecoilBlend + (p.recoilBlend - p.prevRecoilBlend) * pt;
			acid = p.getAcidLevel();
			state = p.getPitcherState();
		}

		// 肉囊有机摇曳 + 吞包挣扎扭动 + 吐人前倾反冲
		float idleSwayX = MathHelper.sin(sway) * 0.045F;
		float idleSwayZ = MathHelper.cos(sway * 0.78F) * 0.045F;
		if(state == EntityAcidPitcher.STATE_ENGULF) {
			idleSwayX = MathHelper.sin(sway * 2.1F) * 0.11F;
			idleSwayZ = MathHelper.cos(sway * 1.85F) * 0.11F;
		} else if(state == EntityAcidPitcher.STATE_SNAP) {
			idleSwayX -= 0.18F;
		} else if(state == EntityAcidPitcher.STATE_TONGUE) {
			idleSwayX -= 0.12F;
			idleSwayZ = MathHelper.sin(sway * 2.4F) * 0.05F;
		} else if(state == EntityAcidPitcher.STATE_SPIT) {
			idleSwayX += recoil * 0.22F;
		}
		this.sacPivot.rotateAngleX = idleSwayX;
		this.sacPivot.rotateAngleZ = idleSwayZ;

		// 呼吸膨胀与吞包蠕动缩放
		float breath = MathHelper.sin(sway * 1.35F) * 0.025F;
		float squirm = (state == EntityAcidPitcher.STATE_ENGULF) ? (MathHelper.sin(sway * 2.6F) * 0.075F) : 0.0F;
		this.sacScaleXZ = 1.0F + breath + bulge * 0.17F + squirm - recoil * 0.12F;
		this.sacScaleY  = 1.0F - breath * 0.6F - bulge * 0.06F - squirm * 0.6F + recoil * 0.10F;

		// 囊内酸液面随蓄酸百分比升降 + 轻微波荡
		this.acidSurfaceY = -5.5F - (acid / 100.0F) * 14.5F + MathHelper.sin(sway * 1.6F) * 0.45F;
		this.acidPool.rotationPointY = this.acidSurfaceY;
		this.acidPool.rotateAngleX = MathHelper.sin(sway * 1.3F) * 0.045F;
		this.acidPool.rotateAngleZ = MathHelper.cos(sway * 1.1F) * 0.045F;

		// 4 瓣齿状盖瓣开合角：
		// lid = 0 -> rotateAngleX = -1.18 (完全向内合拢紧锁顶部，齿钩交错包住玩家)
		// lid = 0.5 -> rotateAngleX = -0.22 (微张捕酸诱敌)
		// lid = 1.2 -> rotateAngleX = +0.92 (猛然外翻大张吞人/吐人)
		for(int i = 0; i < 4; i++) {
			float asym = MathHelper.sin(sway * 1.2F + i * 1.45F) * (state == EntityAcidPitcher.STATE_ENGULF ? 0.03F : 0.065F);
			this.lidPivots[i].rotateAngleX = -1.18F + lid * 1.75F + asym;
			this.tendrils[i].rotateAngleX = 0.20F + MathHelper.sin(sway * 1.4F + i * 1.57F) * 0.18F + lid * 0.25F;
			this.tendrils[i].rotateAngleZ = MathHelper.cos(sway * 1.1F + i * 1.57F) * 0.12F;
		}
	}

	@Override
	public void render(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
			float netHeadYaw, float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entity);

		this.rootBase.render(scale);

		GL11.glPushMatrix();
		GL11.glTranslatef(0.0F, 21.0F * scale, 0.0F);
		GL11.glScalef(this.sacScaleXZ, this.sacScaleY, this.sacScaleXZ);
		GL11.glTranslatef(0.0F, -21.0F * scale, 0.0F);
		this.sacPivot.render(scale);
		GL11.glPopMatrix();
	}
}
