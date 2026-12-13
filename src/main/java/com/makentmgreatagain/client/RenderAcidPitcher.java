package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.europa.entity.EntityAcidPitcher;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

/**
 * 「蚀雾捕酸笼」渲染器（3×3 巨型体格 + 高拱越唇无穿模 3D 粘液长舌）：
 * <ul>
 *   <li>通过 {@code preRenderCallback} 缩放至 3×3 碰撞体积匹配尺寸；</li>
 *   <li>舌体沿二次贝塞尔高拱曲线先越过顶部囊唇再伸向目标，任意侧向/低位角度零穿模。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class RenderAcidPitcher extends RenderLiving {

	private static final ResourceLocation TEX_BASE = new ResourceLocation(
			MakeNTMGreatAgain.MODID, "textures/entity/acid_pitcher.png");
	private static final ResourceLocation TEX_GLOW = new ResourceLocation(
			MakeNTMGreatAgain.MODID, "textures/entity/acid_pitcher_glow.png");

	private static final float SCALE_XZ = 1.85F;
	private static final float SCALE_Y  = 1.32F;

	public RenderAcidPitcher() {
		super(new ModelAcidPitcher(), 1.45F);
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return TEX_BASE;
	}

	@Override
	protected void preRenderCallback(EntityLivingBase entity, float partialTicks) {
		GL11.glScalef(SCALE_XZ, SCALE_Y, SCALE_XZ);
	}

	@Override
	public void doRender(EntityLiving entity, double x, double y, double z, float entityYaw, float partialTicks) {
		super.doRender(entity, x, y, z, entityYaw, partialTicks);
		if(entity instanceof EntityAcidPitcher && !entity.isInvisible()) {
			EntityAcidPitcher pitcher = (EntityAcidPitcher) entity;
			if(pitcher.getPitcherState() == EntityAcidPitcher.STATE_TONGUE) {
				renderElasticTongue(pitcher, x, y, z, partialTicks);
			}
		}
	}

	@Override
	protected void renderModel(EntityLivingBase entity, float limbSwing, float limbSwingAmount, float ageInTicks,
			float netHeadYaw, float headPitch, float scale) {
		boolean prevCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
		GL11.glDisable(GL11.GL_CULL_FACE);
		try {
			super.renderModel(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
		} finally {
			if(prevCull) GL11.glEnable(GL11.GL_CULL_FACE);
		}
		if(entity.isInvisible()) return;

		float intensity = 0.35F;
		if(entity instanceof EntityAcidPitcher) {
			EntityAcidPitcher p = (EntityAcidPitcher) entity;
			float acidFrac = p.getAcidLevel() / 100.0F;
			float pulse = 0.85F + 0.15F * MathHelper.sin(ageInTicks * 0.22F);
			intensity = (0.28F + acidFrac * 0.62F) * pulse;
			if(p.getPitcherState() == EntityAcidPitcher.STATE_ENGULF
					|| p.getPitcherState() == EntityAcidPitcher.STATE_TONGUE) {
				intensity = 0.85F + 0.15F * MathHelper.sin(ageInTicks * 0.6F);
			}
		}

		float savedLightX = OpenGlHelper.lastBrightnessX;
		float savedLightY = OpenGlHelper.lastBrightnessY;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
				| GL11.GL_POLYGON_BIT | GL11.GL_FOG_BIT);
		try {
			this.bindTexture(TEX_GLOW);
			GL11.glFog(GL11.GL_FOG_COLOR, RenderEuropaFlier.BLACK_FOG_COLOR);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
			GL11.glDepthMask(false);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
			GL11.glPolygonOffset(-1.0F, -1.0F);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			GL11.glColor4f(intensity * 0.78F, intensity, intensity * 0.42F, 1.0F);

			this.mainModel.render(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
		} finally {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, savedLightX, savedLightY);
			GL11.glPopAttrib();
			this.bindTexture(TEX_BASE);
		}
	}

	/**
	 * 二次贝塞尔高拱越唇粘液舌：
	 * 起点在囊腔正中上方 ({@code ry + 2.35})，控制点越过顶部囊唇 ({@code >= ry + 3.65})，
	 * 彻底避免目标位于侧面或偏低位置时舌头穿出囊壁！
	 */
	private void renderElasticTongue(EntityAcidPitcher pitcher, double rx, double ry, double rz, float partialTicks) {
		int targetId = pitcher.getTrappedEntityId();
		if(targetId == -1 || pitcher.worldObj == null) return;
		Entity target = pitcher.worldObj.getEntityByID(targetId);
		if(target == null || !target.isEntityAlive()) return;

		double px = pitcher.prevPosX + (pitcher.posX - pitcher.prevPosX) * partialTicks;
		double py = pitcher.prevPosY + (pitcher.posY - pitcher.prevPosY) * partialTicks;
		double pz = pitcher.prevPosZ + (pitcher.posZ - pitcher.prevPosZ) * partialTicks;

		double tx = target.prevPosX + (target.posX - target.prevPosX) * partialTicks;
		double ty = target.prevPosY + (target.posY - target.prevPosY) * partialTicks + target.height * 0.5D;
		double tz = target.prevPosZ + (target.posZ - target.prevPosZ) * partialTicks;

		int tTick = pitcher.getTongueTick();
		double maxU = (tTick <= 5)
				? MathHelper.clamp_float((Math.max(1, tTick) - 1.0F + partialTicks) / 4.2F, 0.10F, 1.0F)
				: 1.0D;

		// 二次贝塞尔控制点：P0(囊喉) -> P1(囊口正上高拱点，严格高出唇缘) -> P2(目标中心)
		double p0x = rx;
		double p0y = ry + 2.35D;
		double p0z = rz;

		double p2x = rx + (tx - px);
		double p2y = ry + (ty - py);
		double p2z = rz + (tz - pz);

		double p1x = rx + (tx - px) * 0.24D;
		double p1y = Math.max(ry + 3.75D, Math.max(p0y, p2y) + 0.90D);
		double p1z = rz + (tz - pz) * 0.24D;

		double totalDist = Math.sqrt((p2x - p0x) * (p2x - p0x) + (p2y - p0y) * (p2y - p0y) + (p2z - p0z) * (p2z - p0z));
		if(totalDist < 0.10D) return;

		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_POLYGON_BIT);
		try {
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_CULL_FACE);

			Tessellator tess = Tessellator.instance;
			int segs = 12;
			double[] ringCos = new double[] { 1.0D, 0.0D, -1.0D, 0.0D };
			double[] ringSin = new double[] { 0.0D, 1.0D, 0.0D, -1.0D };

			for(int s = 0; s < segs; s++) {
				double u0 = ((double) s / segs) * maxU;
				double u1 = ((double) (s + 1) / segs) * maxU;

				double om0 = 1.0D - u0;
				double c0x = om0 * om0 * p0x + 2.0D * om0 * u0 * p1x + u0 * u0 * p2x;
				double c0y = om0 * om0 * p0y + 2.0D * om0 * u0 * p1y + u0 * u0 * p2y;
				double c0z = om0 * om0 * p0z + 2.0D * om0 * u0 * p1z + u0 * u0 * p2z;

				double om1 = 1.0D - u1;
				double c1x = om1 * om1 * p0x + 2.0D * om1 * u1 * p1x + u1 * u1 * p2x;
				double c1y = om1 * om1 * p0y + 2.0D * om1 * u1 * p1y + u1 * u1 * p2y;
				double c1z = om1 * om1 * p0z + 2.0D * om1 * u1 * p1z + u1 * u1 * p2z;

				double ax = c1x - c0x;
				double ay = c1y - c0y;
				double az = c1z - c0z;
				double segLen = Math.sqrt(ax * ax + ay * ay + az * az);
				if(segLen < 1e-4D) continue;
				ax /= segLen; ay /= segLen; az /= segLen;

				double upX = 0.0D, upY = 1.0D, upZ = 0.0D;
				if(Math.abs(ay) > 0.92D) {
					upX = 1.0D; upY = 0.0D; upZ = 0.0D;
				}
				double ux = ay * upZ - az * upY;
				double uy = az * upX - ax * upZ;
				double uz = ax * upY - ay * upX;
				double uLen = Math.max(1e-4D, Math.sqrt(ux * ux + uy * uy + uz * uz));
				ux /= uLen; uy /= uLen; uz /= uLen;

				double vx = ay * uz - az * uy;
				double vy = az * ux - ax * uz;
				double vz = ax * uy - ay * ux;

				double f0 = (double) s / segs;
				double f1 = (double) (s + 1) / segs;
				double r0 = (s == segs - 1) ? 0.19D : (0.18D - f0 * 0.07D);
				double r1 = (s == segs - 1) ? 0.07D : ((s == segs - 2) ? 0.19D : (0.18D - f1 * 0.07D));

				float rCol = (s >= segs - 2) ? 0.62F : 0.48F;
				float gCol = (s >= segs - 2) ? 0.44F : 0.21F;
				float bCol = (s >= segs - 2) ? 0.34F : 0.35F;

				tess.startDrawing(GL11.GL_QUADS);
				for(int k = 0; k < 4; k++) {
					int kn = (k + 1) & 3;
					float shade = (k == 1) ? 1.05F : ((k == 3) ? 0.72F : 0.88F);
					tess.setColorRGBA_F(rCol * shade, gCol * shade, bCol * shade, 1.0F);

					double a0x = (ux * ringCos[k] + vx * ringSin[k]) * r0;
					double a0y = (uy * ringCos[k] + vy * ringSin[k]) * r0;
					double a0z = (uz * ringCos[k] + vz * ringSin[k]) * r0;

					double b0x = (ux * ringCos[kn] + vx * ringSin[kn]) * r0;
					double b0y = (uy * ringCos[kn] + vy * ringSin[kn]) * r0;
					double b0z = (uz * ringCos[kn] + vz * ringSin[kn]) * r0;

					double b1x = (ux * ringCos[kn] + vx * ringSin[kn]) * r1;
					double b1y = (uy * ringCos[kn] + vy * ringSin[kn]) * r1;
					double b1z = (uz * ringCos[kn] + vz * ringSin[kn]) * r1;

					double a1x = (ux * ringCos[k] + vx * ringSin[k]) * r1;
					double a1y = (uy * ringCos[k] + vy * ringSin[k]) * r1;
					double a1z = (uz * ringCos[k] + vz * ringSin[k]) * r1;

					tess.addVertex(c0x + a0x, c0y + a0y, c0z + a0z);
					tess.addVertex(c0x + b0x, c0y + b0y, c0z + b0z);
					tess.addVertex(c1x + b1x, c1y + b1y, c1z + b1z);
					tess.addVertex(c1x + a1x, c1y + a1y, c1z + a1z);
				}
				tess.draw();
			}
		} finally {
			GL11.glPopAttrib();
		}
	}
}
