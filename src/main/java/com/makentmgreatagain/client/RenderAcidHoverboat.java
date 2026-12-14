package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.europa.EntityAcidHoverboat;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

/**
 * 欧罗巴「耐酸钛铅气垫船」HBM × Minecraft 工业风格渲染器：
 * <ul>
 *   <li>主通道绑定 256×128 像素贴图渲染船体、橡胶围裙、动力舱、旋转桨叶与转向联动双尾舵；</li>
 *   <li>叠加自发光通道点亮船艏双联卤素探照灯、驾驶舱 CRT 示波器仪表屏与防滚架警示信标；</li>
 *   <li>独立半透明混合通道渲染防酸石英挡风玻璃，确保零深度穿插与清晰斜纹反光。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class RenderAcidHoverboat extends Render {

	private static final ResourceLocation BASE_TEX = new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/acid_hoverboat.png");
	private static final ResourceLocation GLOW_TEX = new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/entity/acid_hoverboat_glow.png");

	private final ModelAcidHoverboat model = new ModelAcidHoverboat();

	public RenderAcidHoverboat() {
		this.shadowSize = 0.85F;
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return BASE_TEX;
	}

	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
		if(!(entity instanceof EntityAcidHoverboat)) return;
		EntityAcidHoverboat boat = (EntityAcidHoverboat) entity;

		float interpYaw = boat.prevRotationYaw
				+ MathHelper.wrapAngleTo180_float(boat.rotationYaw - boat.prevRotationYaw) * partialTicks;
		float interpPitch = boat.prevRotationPitch + (boat.rotationPitch - boat.prevRotationPitch) * partialTicks;
		float fanDeg = boat.getInterpolatedFanAngle(partialTicks);
		float steerNorm = boat.getInterpolatedSteer(partialTicks);
		float fanSpd = boat.getFanSpeed();

		// 转向时轻微向内压坡 + 气垫悬浮微幅呼吸起伏
		float bankRoll = steerNorm * 4.5F;
		float hoverBob = (fanSpd > 0.05F)
				? MathHelper.sin((boat.ticksExisted + partialTicks) * 0.22F) * 0.016F
				: MathHelper.sin((boat.ticksExisted + partialTicks) * 0.09F) * 0.008F;

		this.model.applyPose(fanDeg, steerNorm);

		GL11.glPushMatrix();
		GL11.glTranslated(x, y + hoverBob, z);
		// Minecraft 实体航向：yaw=0 朝 +Z
		GL11.glRotatef(-interpYaw, 0.0F, 1.0F, 0.0F);
		GL11.glRotatef(interpPitch, 1.0F, 0.0F, 0.0F);
		GL11.glRotatef(bankRoll, 0.0F, 0.0F, 1.0F);

		// 转换到 Minecraft ModelBase 坐标系（Y=24 对应地面 0，+Z 朝船艏）
		GL11.glTranslatef(0.0F, 1.5F, 0.0F);
		GL11.glScalef(-1.0F, -1.0F, 1.0F);
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);

		// 1. 实心主通道（铆接装甲、橡胶围裙、风机、尾舵）
		this.bindTexture(BASE_TEX);
		this.model.renderOpaque(0.0625F);

		// 2. 自发光通道（船艏卤素探照灯、CRT 仪表屏、顶部琥珀警示灯）
		if(!boat.isInvisible()) {
			float savedLightX = OpenGlHelper.lastBrightnessX;
			float savedLightY = OpenGlHelper.lastBrightnessY;
			GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_POLYGON_BIT);
			try {
				this.bindTexture(GLOW_TEX);
				GL11.glEnable(GL11.GL_ALPHA_TEST);
				GL11.glAlphaFunc(GL11.GL_GREATER, 0.05F);
				GL11.glEnable(GL11.GL_BLEND);
				GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
				GL11.glDepthMask(false);
				GL11.glDisable(GL11.GL_LIGHTING);
				GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
				GL11.glPolygonOffset(-1.0F, -1.0F);
				OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
				GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);

				this.model.renderOpaque(0.0625F);
			} finally {
				OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, savedLightX, savedLightY);
				GL11.glPopAttrib();
			}
		}

		// 3. 半透明强化石英挡风玻璃通道
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
		try {
			this.bindTexture(BASE_TEX);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
			GL11.glDepthMask(false);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);

			this.model.renderGlass(0.0625F);
		} finally {
			GL11.glPopAttrib();
		}

		GL11.glPopMatrix();
	}
}
