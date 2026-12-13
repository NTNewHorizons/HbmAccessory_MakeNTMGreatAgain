package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.europa.entity.EntityAcidPetrel;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

/**
 * 「酸海鸥」(Acid Gull) 多色多形态渲染器：
 * <ul>
 *   <li>支持 6 种独立羽色贴图、幼鸟缩小渲染与猛禽形态放大；</li>
 *   <li>停靠肩头时在第一人称自动隐藏防遮挡视野（对齐原版鹦鹉体验），在第三人称与其他玩家视角精准立足肩顶。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class RenderAcidPetrel extends RenderEuropaFlier {

	private static final ResourceLocation[] VARIANT_TEXTURES = new ResourceLocation[] {
		new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/acid_petrel.png"),
		new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/acid_petrel_1.png"),
		new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/acid_petrel_2.png"),
		new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/acid_petrel_3.png"),
		new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/acid_petrel_4.png"),
		new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/acid_petrel_5.png"),
		new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/acid_petrel_6.png"),
		new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/acid_petrel_7.png"),
		new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/acid_petrel_8.png"),
		new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/acid_petrel_9.png"),
		new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/acid_petrel_10.png"),
		new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/acid_petrel_11.png"),
		new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/acid_petrel_12.png"),
		new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/acid_petrel_13.png"),
		new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/acid_petrel_14.png"),
		new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/acid_petrel_15.png")
	};

	public RenderAcidPetrel() {
		super(new ModelAcidPetrel(), "acid_petrel", 0.30F, 0.95F);
	}

	@Override
	public void doRender(EntityLiving entity, double x, double y, double z, float entityYaw, float partialTicks) {
		if(entity instanceof EntityAcidPetrel) {
			EntityAcidPetrel gull = (EntityAcidPetrel) entity;
			if(gull.isShoulderPerched()) {
				Minecraft mc = Minecraft.getMinecraft();
				if(mc != null && mc.thePlayer != null && mc.gameSettings.thirdPersonView == 0
						&& gull.getShoulderOwnerId() == mc.thePlayer.getEntityId()) {
					// 第一人称下隐藏停在自己肩上的酸海鸥，防止遮挡屏幕视野
					return;
				}
				// 第三人称 / 多人视角：按 partialTicks 实时插值贴紧行走/跳跃/下蹲中的玩家肩顶，彻底消除抖动延迟
				int oid = gull.getShoulderOwnerId();
				if(oid > 0 && gull.worldObj != null) {
					Entity oEnt = gull.worldObj.getEntityByID(oid);
					if(oEnt instanceof EntityPlayer) {
						EntityPlayer owner = (EntityPlayer) oEnt;
						double ox = owner.lastTickPosX + (owner.posX - owner.lastTickPosX) * partialTicks;
						double oy = owner.lastTickPosY + (owner.posY - owner.lastTickPosY) * partialTicks;
						double oz = owner.lastTickPosZ + (owner.posZ - owner.lastTickPosZ) * partialTicks;
						double feetOffset = (owner.boundingBox != null) ? (owner.boundingBox.minY - owner.posY) : -owner.yOffset;
						double feetY = oy + feetOffset;
						float bodyYaw = owner.prevRenderYawOffset
								+ MathHelper.wrapAngleTo180_float(owner.renderYawOffset - owner.prevRenderYawOffset) * partialTicks;
						float yawRad = bodyYaw * (float) (Math.PI / 180.0D);
						double sideSign = (gull.getShoulderSide() == 1) ? 1.0D : -1.0D;
						double crouch = owner.isSneaking() ? -0.22D : 0.0D;
						double sit = (owner.ridingEntity != null) ? -0.22D : 0.0D;

						double sx = ox + Math.cos(yawRad) * (0.45D * sideSign) + Math.sin(yawRad) * 0.02D;
						double sy = feetY + 1.44D + crouch + sit;
						double sz = oz + Math.sin(yawRad) * (0.45D * sideSign) - Math.cos(yawRad) * 0.02D;

						// 丝滑落肩缓动过渡（cubic ease-out），消除落肩瞬间的小幅瞬移与朝向跳变
						float blend = MathHelper.clamp_float(
								gull.prevShoulderMountBlend + (gull.shoulderMountBlend - gull.prevShoulderMountBlend) * partialTicks,
								0.0F, 1.0F);
						double inv = 1.0D - blend;
						double ease = 1.0D - inv * inv * inv;
						double rx = gull.mountStartX + (sx - gull.mountStartX) * ease;
						double ry = gull.mountStartY + (sy - gull.mountStartY) * ease + Math.sin(blend * Math.PI) * 0.06D;
						double rz = gull.mountStartZ + (sz - gull.mountStartZ) * ease;
						float ryaw = gull.mountStartYaw
								+ MathHelper.wrapAngleTo180_float(bodyYaw - gull.mountStartYaw) * (float) ease;

						gull.renderYawOffset = ryaw;
						gull.prevRenderYawOffset = ryaw;
						gull.rotationYaw = ryaw;
						gull.prevRotationYaw = ryaw;

						super.doRender(entity,
								rx - RenderManager.renderPosX,
								ry - RenderManager.renderPosY,
								rz - RenderManager.renderPosZ,
								ryaw, partialTicks);
						return;
					}
				}
			}
		}
		super.doRender(entity, x, y, z, entityYaw, partialTicks);
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		if(entity instanceof EntityAcidPetrel) {
			int idx = ((EntityAcidPetrel) entity).getColorVariant();
			if(idx >= 0 && idx < VARIANT_TEXTURES.length) {
				return VARIANT_TEXTURES[idx];
			}
		}
		return VARIANT_TEXTURES[0];
	}

	private static float getMorphBaseScale(int morph) {
		switch(morph) {
		case EntityAcidPetrel.MORPH_TEMPEST:   return 1.10F;
		case EntityAcidPetrel.MORPH_ARMORED:   return 1.09F;
		case EntityAcidPetrel.MORPH_RAPTOR:    return 1.08F;
		case EntityAcidPetrel.MORPH_ROYAL:     return 1.07F;
		case EntityAcidPetrel.MORPH_RAZORWING: return 1.05F;
		case EntityAcidPetrel.MORPH_RUFFED:    return 1.04F;
		case EntityAcidPetrel.MORPH_HORNED:    return 1.03F;
		case EntityAcidPetrel.MORPH_PLUME:     return 1.02F;
		default: return 1.0F;
		}
	}

	@Override
	protected void preRenderCallback(EntityLivingBase entity, float partialTicks) {
		super.preRenderCallback(entity, partialTicks);
		if(entity instanceof EntityAcidPetrel) {
			EntityAcidPetrel gull = (EntityAcidPetrel) entity;
			float baseScale = getMorphBaseScale(gull.getMorphType());
			if(gull.isBabyGull()) {
				GL11.glScalef(0.54F, 0.54F, 0.54F);
			} else if(gull.isShoulderPerched() || gull.shoulderMountBlend > 0.01F) {
				float t = MathHelper.clamp_float(
						gull.prevShoulderMountBlend + (gull.shoulderMountBlend - gull.prevShoulderMountBlend) * partialTicks,
						0.0F, 1.0F);
				float s = baseScale + (0.66F - baseScale) * t;
				GL11.glScalef(s, s, s);
			} else if(baseScale != 1.0F) {
				GL11.glScalef(baseScale, baseScale, baseScale);
			}
		}
	}

	/** 叼着战利品飞向主人时，在鸟喙前端实时渲染携带的物品，交互表现更直观生动。 */
	@Override
	protected void renderEquippedItems(EntityLivingBase entity, float partialTicks) {
		super.renderEquippedItems(entity, partialTicks);
		if(!(entity instanceof EntityAcidPetrel)) return;
		EntityAcidPetrel gull = (EntityAcidPetrel) entity;
		ItemStack carried = gull.getCarriedDisplayStack();
		if(carried == null || carried.getItem() == null) return;
		if(!(this.mainModel instanceof ModelAcidPetrel)) return;

		ModelAcidPetrel m = (ModelAcidPetrel) this.mainModel;
		GL11.glPushMatrix();
		m.getBodyRenderer().postRender(0.0625F);
		m.getHeadRenderer().postRender(0.0625F);
		GL11.glTranslatef(0.0F, -0.05F, -0.40F);
		GL11.glScalef(0.36F, 0.36F, 0.36F);
		GL11.glRotatef(90.0F, 1.0F, 0.0F, 0.0F);
		GL11.glRotatef(45.0F, 0.0F, 0.0F, 1.0F);
		this.renderManager.itemRenderer.renderItem(entity, carried, 0);
		GL11.glPopMatrix();
	}
}
