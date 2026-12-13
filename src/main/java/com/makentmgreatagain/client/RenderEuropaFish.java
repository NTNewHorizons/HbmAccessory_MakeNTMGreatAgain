package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.europa.entity.EntityEuropaFish;
import com.makentmgreatagain.init.ModBlocks;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

/**
 * 欧罗巴原生水生鱼类渲染器：
 * <ul>
 *   <li>第一遍走标准原版实心光照渲染（完整深度写入、红闪受击、阴影）；</li>
 *   <li>第二遍在 {@code glPushAttrib / glPopAttrib} 严格隔离下叠加自发光荧光层（{@code *_glow.png}），
 *       杜绝混合/深度状态泄露，并启用微弱多边形偏移防止 Z-Fighting。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class RenderEuropaFish extends RenderLiving {

	private final ResourceLocation baseTexture;
	private final ResourceLocation glowTexture;
	private final float modelScale;

	public RenderEuropaFish(ModelBase model, String textureBaseName, float shadowSize, float modelScale) {
		super(model, shadowSize);
		this.baseTexture = new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/" + textureBaseName + ".png");
		this.glowTexture = new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/" + textureBaseName + "_glow.png");
		this.modelScale = modelScale;
	}

	/** 判断当前观察相机是否位于酸腐核海水液面之下（同时兼容第一/第三人称）。 */
	public static boolean isCameraInAcidSea(float partialTicks) {
		Block acidSea = ModBlocks.acid_nuclear_seawater;
		if(acidSea == null) return false;
		Minecraft mc = Minecraft.getMinecraft();
		if(mc == null || mc.theWorld == null || mc.renderViewEntity == null) return false;
		Block viewBlock = ActiveRenderInfo.getBlockAtEntityViewpoint(mc.theWorld, mc.renderViewEntity, partialTicks);
		return viewBlock == acidSea;
	}

	/**
	 * 相机在酸腐核海水液面上方空气中时，隐藏浸没在浑浊酸海中的生物（含贴近海面 1 格处游动的水生生物），
	 * 避免 Pass 0 实体的空气雾剪影与自发光穿透半透明液面形成“透视白影”；潜入水下后恢复正常可见。
	 */
	public static boolean isHiddenUnderAcidSea(Entity entity, float partialTicks) {
		if(entity == null || entity.worldObj == null || ModBlocks.acid_nuclear_seawater == null) return false;
		if(isCameraInAcidSea(partialTicks)) return false;
		Block sea = ModBlocks.acid_nuclear_seawater;
		int bx = MathHelper.floor_double(entity.posX);
		int bz = MathHelper.floor_double(entity.posZ);
		double minY = (entity.boundingBox != null) ? entity.boundingBox.minY : entity.posY;
		double maxY = (entity.boundingBox != null) ? entity.boundingBox.maxY : (entity.posY + Math.max(0.4D, entity.height));
		int byFeet = MathHelper.floor_double(minY + 0.08D);
		int byMid  = MathHelper.floor_double((minY + maxY) * 0.5D);
		int byTop  = MathHelper.floor_double(maxY - 0.05D);

		// 原生海生生物只要身处酸海中（哪怕紧贴表层 1 格导致头顶略微触及空气），在岸上俯视时一律隐藏
		if(entity instanceof EntityEuropaFish
				|| entity instanceof com.makentmgreatagain.europa.entity.EntitySeabedCentipede) {
			if(entity.worldObj.getBlock(bx, byFeet, bz) == sea
					|| entity.worldObj.getBlock(bx, byMid, bz) == sea
					|| entity.worldObj.getBlock(bx, byTop, bz) == sea) {
				return true;
			}
			return entity.isInWater() && entity.worldObj.getBlock(bx, byFeet - 1, bz) == sea;
		}
		// 其余非水生生物：只有顶部也完全没入酸海液面之下时才隐藏，避免浮水上下起伏时躯干中点跨过海面边界导致闪烁消失
		double visualTopY = (entity instanceof com.makentmgreatagain.europa.entity.EntityBoneSpider)
				? (minY + 2.35D)
				: (maxY - 0.05D);
		int byVisualTop = MathHelper.floor_double(visualTopY);
		return entity.worldObj.getBlock(bx, byMid, bz) == sea
				&& entity.worldObj.getBlock(bx, byVisualTop, bz) == sea;
	}

	@Override
	public void doRender(EntityLiving entity, double x, double y, double z, float entityYaw, float partialTicks) {
		if(isHiddenUnderAcidSea(entity, partialTicks)) return;
		super.doRender(entity, x, y, z, entityYaw, partialTicks);
	}

	@Override
	public void doRenderShadowAndFire(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
		if(isHiddenUnderAcidSea(entity, partialTicks)) return;
		super.doRenderShadowAndFire(entity, x, y, z, yaw, partialTicks);
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return this.baseTexture;
	}

	@Override
	protected void preRenderCallback(EntityLivingBase entity, float partialTicks) {
		if(this.modelScale != 1.0F) {
			GL11.glScalef(this.modelScale, this.modelScale, this.modelScale);
		}
	}

	@Override
	protected void rotateCorpse(EntityLivingBase entity, float ageInTicks, float rotationYaw, float partialTicks) {
		super.rotateCorpse(entity, ageInTicks, rotationYaw, partialTicks);
		if(entity instanceof EntityEuropaFish) {
			EntityEuropaFish fish = (EntityEuropaFish) entity;
			float pitch = fish.prevSwimPitch + (fish.swimPitch - fish.prevSwimPitch) * partialTicks;
			float flop = fish.prevFlopTilt + (fish.flopTilt - fish.prevFlopTilt) * partialTicks;
			GL11.glTranslatef(0.0F, fish.height * 0.5F, 0.0F);
			if(Math.abs(pitch) > 0.1F) {
				GL11.glRotatef(pitch, 1.0F, 0.0F, 0.0F);
			}
			if(Math.abs(flop) > 0.1F) {
				GL11.glRotatef(flop, 0.0F, 0.0F, 1.0F);
			}
			GL11.glTranslatef(0.0F, -fish.height * 0.5F, 0.0F);
		}
	}

	@Override
	protected void renderModel(EntityLivingBase entity, float limbSwing, float limbSwingAmount, float ageInTicks,
			float netHeadYaw, float headPitch, float scale) {
		// 1. 原版标准不透明实心渲染（完全不透明，不破坏深度缓冲）
		super.renderModel(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);

		// 2. 严格状态隔离的自发光荧光层叠加
		if(this.glowTexture == null || entity.isInvisible()) return;

		float savedLightX = OpenGlHelper.lastBrightnessX;
		float savedLightY = OpenGlHelper.lastBrightnessY;

		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_POLYGON_BIT | GL11.GL_FOG_BIT);
		try {
			this.bindTexture(this.glowTexture);
			GL11.glFog(GL11.GL_FOG_COLOR, RenderEuropaFlier.BLACK_FOG_COLOR);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
			GL11.glDepthMask(false);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
			GL11.glPolygonOffset(-1.0F, -1.0F);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);

			this.mainModel.render(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
		} finally {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, savedLightX, savedLightY);
			GL11.glPopAttrib();
			this.bindTexture(this.baseTexture);
		}
	}
}
