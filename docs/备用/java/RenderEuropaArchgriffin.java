package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.europa.entity.EntityEuropaArchgriffin;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.BossStatus;
import net.minecraft.util.ResourceLocation;

/**
 * 渊蚀大狮鹫渲染器：
 * <ul>
 *   <li>2.45× 巨物缩放（翼展约 20 格、体长约 11 格、抬头约 6.5 格）；</li>
 *   <li>自动驱动原版顶部 Boss 血条 ({@link BossStatus#setBossStatus})；</li>
 *   <li>叠加第二遍全亮发光蒙版，展现双目、硅晶冠羽与二阶段翼脉荧光。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class RenderEuropaArchgriffin extends RenderLiving {

	private static final ResourceLocation TEX_BASE = new ResourceLocation(
			MakeNTMGreatAgain.MODID, "textures/entity/europa_archgriffin.png");
	private static final ResourceLocation TEX_GLOW = new ResourceLocation(
			MakeNTMGreatAgain.MODID, "textures/entity/europa_archgriffin_glow.png");

	public RenderEuropaArchgriffin() {
		super(new ModelEuropaArchgriffin(), 2.6F);
		this.setRenderPassModel(new ModelEuropaArchgriffin());
	}

	@Override
	public void doRender(EntityLiving entity, double x, double y, double z, float yaw, float partialTicks) {
		if(entity instanceof EntityEuropaArchgriffin) {
			BossStatus.setBossStatus((EntityEuropaArchgriffin) entity, true);
		}
		super.doRender(entity, x, y, z, yaw, partialTicks);
	}

	@Override
	protected void preRenderCallback(EntityLivingBase entity, float partialTicks) {
		GL11.glScalef(2.35F, 2.35F, 2.35F);
	}

	@Override
	protected int shouldRenderPass(EntityLivingBase entity, int pass, float partialTicks) {
		if(pass != 0) return -1;
		this.bindTexture(TEX_GLOW);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
		GL11.glDepthMask(false);

		int light = 61680;
		OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (float) (light % 65536), (float) (light / 65536));

		if(entity instanceof EntityEuropaArchgriffin) {
			EntityEuropaArchgriffin g = (EntityEuropaArchgriffin) entity;
			if(g.isPhaseInvulnerable()) {
				float pulse = 0.72F + 0.28F * (float) Math.sin((entity.ticksExisted + partialTicks) * 0.35F);
				GL11.glColor4f(1.0F * pulse, 0.90F * pulse, 0.45F * pulse, 1.0F);
			} else if(g.getBossState() == EntityEuropaArchgriffin.STATE_FIRE_STRAFE) {
				GL11.glColor4f(1.0F, 0.58F, 0.20F, 1.0F);
			} else if(g.isPhase3()) {
				GL11.glColor4f(1.0F, 0.38F, 0.38F, 1.0F);
			} else if(g.isPhase2()) {
				GL11.glColor4f(0.85F, 1.0F, 0.72F, 1.0F);
			} else {
				GL11.glColor4f(0.62F, 0.72F, 0.65F, 1.0F);
			}
		} else {
			GL11.glColor4f(0.62F, 0.72F, 0.65F, 1.0F);
		}
		return 1;
	}

	@Override
	protected int inheritRenderPass(EntityLivingBase entity, int pass, float partialTicks) {
		GL11.glDepthMask(true);
		GL11.glEnable(GL11.GL_ALPHA_TEST);
		GL11.glDisable(GL11.GL_BLEND);
		return -1;
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return TEX_BASE;
	}
}
