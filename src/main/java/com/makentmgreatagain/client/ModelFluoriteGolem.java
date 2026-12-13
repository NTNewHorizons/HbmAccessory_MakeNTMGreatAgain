package com.makentmgreatagain.client;

import com.makentmgreatagain.europa.entity.EntityFluoriteGolem;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;

/**
 * 「氟晶石魔」(Fluorite Monolith Golem) 变形态晶体构装模型：
 * <ul>
 *   <li><b>休眠伪装态 (awaken=0)</b>：4 块灰白石灰钙石板、顶部晶冠与基座紧密合拢，
 *       伪装成一根高约 2.5 格的天然富萤石-石灰矿柱，仅从石缝隐约透出青绿冷光；</li>
 *   <li><b>苏醒/战斗态 (awaken=1)</b>：整体轰然解体浮空，中央菱方萤石晶核脉动旋转，
 *       4 块厚重钙板与萤石晶簇展开至 1.8 格宽绕核轨道公转，支持充能爆发与震地重砸动画。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class ModelFluoriteGolem extends ModelBase {

	private final ModelRenderer pedestal;
	private final ModelRenderer coreRoot;
	private final ModelRenderer coreMain;
	private final ModelRenderer coreDiag;
	private final ModelRenderer coreSpireTop;
	private final ModelRenderer coreSpireBot;

	private final ModelRenderer[] plates = new ModelRenderer[4];
	private final ModelRenderer[] crownShards = new ModelRenderer[3];

	public ModelFluoriteGolem() {
		this.textureWidth = 128;
		this.textureHeight = 128;

		// 1. 底部紧凑石灰岩基座（12x5x12，严格匹配 14x14 石灰石笋底座，不突兀膨胀）
		this.pedestal = new ModelRenderer(this, 0, 0);
		this.pedestal.addBox(-6.0F, -2.5F, -6.0F, 12, 5, 12);
		this.pedestal.setRotationPoint(0.0F, 21.5F, 0.0F);
		ModelRenderer baseCrystal = new ModelRenderer(this, 0, 82);
		baseCrystal.addBox(-3.0F, -4.5F, -3.0F, 6, 2, 6);
		this.pedestal.addChild(baseCrystal);

		// 2. 中央纤长青绿荧光氟酸晶核（精确藏于石笋躯干内部尺寸内）
		this.coreRoot = new ModelRenderer(this, 0, 80);
		this.coreRoot.setRotationPoint(0.0F, 11.5F, 0.0F);

		this.coreMain = new ModelRenderer(this, 0, 80);
		this.coreMain.addBox(-2.5F, -5.0F, -2.5F, 5, 10, 5);
		this.coreRoot.addChild(this.coreMain);

		this.coreDiag = new ModelRenderer(this, 40, 80);
		this.coreDiag.addBox(-2.0F, -4.0F, -2.0F, 4, 8, 4);
		this.coreDiag.rotateAngleY = 0.785398F;
		this.coreRoot.addChild(this.coreDiag);

		this.coreSpireTop = new ModelRenderer(this, 76, 80);
		this.coreSpireTop.addBox(-1.5F, -9.5F, -1.5F, 3, 5, 3);
		this.coreRoot.addChild(this.coreSpireTop);

		this.coreSpireBot = new ModelRenderer(this, 76, 80);
		this.coreSpireBot.addBox(-1.5F, 4.5F, -1.5F, 3, 4, 3);
		this.coreRoot.addChild(this.coreSpireBot);

		// 3. 四块破壳裂开的石灰石笋外壁护板（5x14x3 + 尖棱，合拢时与 1x2 石灰石笋体量完全吻合）
		for(int i = 0; i < 4; i++) {
			ModelRenderer p = new ModelRenderer(this, 0, 28);
			p.addBox(-2.5F, -7.0F, -1.5F, 5, 14, 3);
			// 外侧嵌生小块立方萤石晶簇
			ModelRenderer gem1 = new ModelRenderer(this, 40, 102);
			gem1.addBox(-1.5F, -3.5F, 1.0F, 3, 4, 2);
			gem1.rotateAngleZ = (i % 2 == 0) ? 0.16F : -0.16F;
			p.addChild(gem1);
			// 偏下副晶簇
			ModelRenderer gem2 = new ModelRenderer(this, 62, 102);
			gem2.addBox(0.4F, 1.5F, 1.0F, 2, 3, 2);
			gem2.rotateAngleX = 0.18F;
			p.addChild(gem2);
			// 顶部收尖石灰岩壳棱
			ModelRenderer tip = new ModelRenderer(this, 36, 28);
			tip.addBox(-2.0F, -10.5F, -1.0F, 4, 4, 2);
			p.addChild(tip);

			this.plates[i] = p;
		}

		// 4. 顶部 3 根裂开的石笋尖峰碎晶（总高恰好 ~2.0 格，与石灰石笋 1:1 衔接）
		for(int i = 0; i < 3; i++) {
			ModelRenderer s = new ModelRenderer(this, 70, 28);
			s.addBox(-1.0F, -6.0F, -1.0F, 2, 6, 2);
			ModelRenderer cap = new ModelRenderer(this, 76, 98);
			cap.addBox(-1.0F, -9.0F, -1.0F, 2, 3, 2);
			s.addChild(cap);
			this.crownShards[i] = s;
		}
	}

	@Override
	public void render(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
			float netHeadYaw, float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entity);
		this.pedestal.render(scale);
		this.coreRoot.render(scale);
		for(int i = 0; i < 4; i++) {
			this.plates[i].render(scale);
		}
		for(int i = 0; i < 3; i++) {
			this.crownShards[i].render(scale);
		}
	}

	@Override
	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks,
			float netHeadYaw, float headPitch, float scale, Entity entity) {
		float awaken = 0.0F;
		int chargeTicks = 0;
		int slamTicks = 0;

		if(entity instanceof EntityFluoriteGolem) {
			EntityFluoriteGolem g = (EntityFluoriteGolem) entity;
			byte st = g.getGolemState();
			if(st == EntityFluoriteGolem.STATE_AWAKE) {
				awaken = 1.0F;
			} else if(st == EntityFluoriteGolem.STATE_AWAKENING) {
				awaken = MathHelper.clamp_float(g.getAwakenProgress() / 20.0F, 0.0F, 1.0F);
			}
			chargeTicks = g.getChargeTicks();
			slamTicks = g.getSlamTicks();
		} else {
			awaken = 1.0F;
		}

		// 平滑缓出曲线，让矿柱解体升空富有厚重机械感
		float smooth = awaken * awaken * (3.0F - 2.0F * awaken);
		float slamOffset = 0.0F;
		float slamExpand = 0.0F;
		if(slamTicks > 0) {
			// 16..7 上举蓄力，6..0 狠砸地面并外扩冲击
			if(slamTicks > 6) {
				float up = (16 - slamTicks) / 10.0F;
				slamOffset = -5.5F * up;
			} else {
				float down = slamTicks / 6.0F;
				slamOffset = 4.5F * down;
				slamExpand = 4.5F * down;
			}
		}

		float chargeSpinBoost = chargeTicks > 0 ? (chargeTicks * 0.08F) : 0.0F;

		// 1. 底部基座：休眠贴地静止；觉醒微浮慢反旋
		this.pedestal.rotationPointY = 21.5F - smooth * 1.8F + slamOffset * 0.4F;
		this.pedestal.rotateAngleY = -ageInTicks * 0.025F * smooth;

		// 2. 中央晶核：休眠收在石笋心；觉醒轻盈浮游旋转
		float bob = MathHelper.sin(ageInTicks * 0.10F) * 1.0F * smooth;
		this.coreRoot.rotationPointY = 12.0F - smooth * 2.0F + bob + slamOffset * 0.5F;
		this.coreRoot.rotateAngleY = ageInTicks * (0.055F + chargeSpinBoost) * smooth;
		this.coreMain.rotateAngleX = MathHelper.sin(ageInTicks * 0.07F) * 0.07F * smooth;
		this.coreDiag.rotateAngleY = 0.785398F - ageInTicks * 0.08F * smooth;

		// 3. 4 块破壳石灰石护板：合拢半径 3.2 px（精准契合石笋直径）；觉醒展开至 6.4 px（总宽 ~1.0 格）
		float orbitRadius = 3.2F + smooth * 3.2F + slamExpand * 0.65F;
		float orbitAngleBase = ageInTicks * (0.045F + chargeSpinBoost * 0.5F) * smooth;
		for(int i = 0; i < 4; i++) {
			float ang = orbitAngleBase + i * ((float) Math.PI * 0.5F);
			float plateBob = MathHelper.sin(ageInTicks * 0.12F + i * 1.57F) * 1.2F * smooth;
			ModelRenderer p = this.plates[i];
			p.rotationPointX = MathHelper.sin(ang) * orbitRadius;
			p.rotationPointZ = MathHelper.cos(ang) * orbitRadius;
			p.rotationPointY = 12.0F - smooth * 1.6F + plateBob + slamOffset * 0.7F;
			p.rotateAngleY = ang;
			p.rotateAngleX = -0.10F * smooth + (chargeTicks > 0 ? -0.14F : 0.0F);
		}

		// 4. 顶部 3 根石笋尖峰碎晶：合拢成 2 格高石笋尖顶；觉醒轻悬环绕（总高 ~2.05 格）
		float crownRadius = 1.2F + smooth * 2.5F + slamExpand * 0.35F;
		float crownAngleBase = -ageInTicks * 0.065F * smooth;
		for(int i = 0; i < 3; i++) {
			float ang = crownAngleBase + i * ((float) Math.PI * 2.0F / 3.0F);
			float cBob = MathHelper.sin(ageInTicks * 0.14F + i * 2.1F) * 0.9F * smooth;
			ModelRenderer s = this.crownShards[i];
			s.rotationPointX = MathHelper.sin(ang) * crownRadius;
			s.rotationPointZ = MathHelper.cos(ang) * crownRadius;
			s.rotationPointY = 2.0F - smooth * 1.6F + cBob + slamOffset * 0.35F;
			s.rotateAngleY = ang;
			s.rotateAngleX = -0.16F * smooth;
		}
	}
}
