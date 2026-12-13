package com.makentmgreatagain.client;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

import org.lwjgl.opengl.GL11;

import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.europa.entity.EntityBoneSpider;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

/**
 * 「骨棘酸蛛」渲染器：
 * <ul>
 *   <li>直接由连续 3D 表面正交基 {@code (R, U, -F)} 构造无万向节锁 4×4 旋转矩阵，
 *       实现平地、任意斜坡与 90° 绝壁的零跳变丝滑贴附；</li>
 *   <li>实心主通道 + 雾安全加色自发光通道（复眼与腹甲酸裂纹）。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class RenderBoneSpider extends RenderLiving {

	private static final ResourceLocation TEX_BASE = new ResourceLocation(
			MakeNTMGreatAgain.MODID, "textures/entity/bone_spider.png");
	private static final ResourceLocation TEX_GLOW = new ResourceLocation(
			MakeNTMGreatAgain.MODID, "textures/entity/bone_spider_glow.png");

	private final double[] tmpBasis = new double[9];
	private final FloatBuffer matBuf = ByteBuffer.allocateDirect(16 * 4)
			.order(ByteOrder.nativeOrder()).asFloatBuffer();

	public RenderBoneSpider() {
		super(new ModelBoneSpider(), 0.95F);
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return TEX_BASE;
	}

	@Override
	protected void rotateCorpse(EntityLivingBase entity, float ageInTicks, float rotationYaw, float partialTicks) {
		if(entity instanceof EntityBoneSpider) {
			EntityBoneSpider sp = (EntityBoneSpider) entity;
			sp.setRenderPartialTicks(partialTicks);

			sp.getInterpolatedBasis(partialTicks, this.tmpBasis);
			float rx = (float) this.tmpBasis[0];
			float ry = (float) this.tmpBasis[1];
			float rz = (float) this.tmpBasis[2];
			float ux = (float) this.tmpBasis[3];
			float uy = (float) this.tmpBasis[4];
			float uz = (float) this.tmpBasis[5];
			float fx = (float) this.tmpBasis[6];
			float fy = (float) this.tmpBasis[7];
			float fz = (float) this.tmpBasis[8];

			// OpenGL 列主序旋转矩阵 [ R | U | -F ]（det = +1，零反射、零万向节锁）：
			// 绕碰撞箱几何中心 pivotY = height * 0.5F (0.825F) 旋转，
			// 使模型爪尖 (y=0) 精确落于 C - 0.825 * U，与平地/斜坡/绝壁 0 误差贴合！
			this.matBuf.clear();
			this.matBuf.put(rx).put(ry).put(rz).put(0.0F);
			this.matBuf.put(ux).put(uy).put(uz).put(0.0F);
			this.matBuf.put(-fx).put(-fy).put(-fz).put(0.0F);
			this.matBuf.put(0.0F).put(0.0F).put(0.0F).put(1.0F);
			this.matBuf.flip();

			float pivotY = sp.height * 0.5F;
			GL11.glTranslatef(0.0F, pivotY, 0.0F);
			GL11.glMultMatrix(this.matBuf);
			GL11.glTranslatef(0.0F, -pivotY, 0.0F);

			if(entity.deathTime > 0) {
				float f = ((float) entity.deathTime + partialTicks - 1.0F) / 20.0F * 1.6F;
				f = MathHelper.sqrt_float(f);
				if(f > 1.0F) f = 1.0F;
				GL11.glRotatef(f * this.getDeathMaxRotation(entity), 0.0F, 0.0F, 1.0F);
			}
			return;
		}
		super.rotateCorpse(entity, ageInTicks, rotationYaw, partialTicks);
	}

	@Override
	protected void renderModel(EntityLivingBase entity, float limbSwing, float limbSwingAmount, float ageInTicks,
			float netHeadYaw, float headPitch, float scale) {
		super.renderModel(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
		if(entity.isInvisible()) return;

		float savedLightX = OpenGlHelper.lastBrightnessX;
		float savedLightY = OpenGlHelper.lastBrightnessY;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_POLYGON_BIT | GL11.GL_FOG_BIT);
		try {
			this.bindTexture(TEX_GLOW);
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
			this.bindTexture(TEX_BASE);
		}
	}
}
