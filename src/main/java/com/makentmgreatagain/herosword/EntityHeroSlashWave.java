package com.makentmgreatagain.herosword;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import cpw.mods.fml.common.registry.IEntityAdditionalSpawnData;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/**
 * 英雄剑穿透剑波 / 英雄圣斩 / 英雄鸣锋交叉双圣斩月牙剑气实体。
 *
 * <p>通过 {@link IEntityAdditionalSpawnData} 在生成包中一次性精确同步方向、速度、
 * 生命周期、阶位、半宽与斜斩滚转角，并屏蔽客户端位置纠偏覆写，彻底消除服务端同步包与客户端插值打架导致的卡断感。</p>
 */
public class EntityHeroSlashWave extends Entity implements IEntityAdditionalSpawnData {

	private static final int DW_STAGE     = 16;
	private static final int DW_HALFWIDTH = 17;
	private static final int DW_SANCTUM   = 18;
	private static final int DW_ROLL      = 19;

	private EntityPlayer owner;
	private ItemStack sourceSword;
	private float waveDamage = 60.0F;
	private float maxDistance = 16.0F;
	private float traveled = 0.0F;
	private int maxLifeTicks = 14;
	private final Set<Integer> hitEntityIds = new HashSet<Integer>();

	public EntityHeroSlashWave(World world) {
		super(world);
		this.noClip = true;
		this.ignoreFrustumCheck = true;
		this.setSize(1.5F, 0.9F);
	}

	public EntityHeroSlashWave(World world, EntityPlayer owner, ItemStack sword, int stage,
			float damage, float maxDistance, float halfWidth, boolean sanctum, float rollDeg) {
		this(world);
		this.owner = owner;
		this.sourceSword = sword != null ? sword.copy() : null;
		this.waveDamage = damage;
		this.maxDistance = maxDistance;
		this.setStage(stage);
		this.setHalfWidth(halfWidth);
		this.setSanctum(sanctum);
		this.setRoll(rollDeg);

		Vec3 look = owner.getLookVec();
		// 14 阶对撞波速更快；16 阶圣斩与常规剑波保持约 12~18 ticks 流畅节奏
		double speed = (stage == 14) ? 1.50D : (sanctum ? 1.38D : 1.22D);
		this.motionX = look.xCoord * speed;
		this.motionY = look.yCoord * speed;
		this.motionZ = look.zCoord * speed;
		this.maxLifeTicks = Math.max(10, Math.min(28, (int) Math.ceil(maxDistance / Math.max(0.2D, speed))));

		this.rotationYaw = owner.rotationYaw;
		this.rotationPitch = owner.rotationPitch;
		this.prevRotationYaw = this.rotationYaw;
		this.prevRotationPitch = this.rotationPitch;

		double sx = owner.posX + look.xCoord * 1.15D;
		double sy = owner.posY + owner.getEyeHeight() - 0.28D + look.yCoord * 1.15D;
		double sz = owner.posZ + look.zCoord * 1.15D;
		this.setPosition(sx, sy, sz);
		this.prevPosX = this.lastTickPosX = sx;
		this.prevPosY = this.lastTickPosY = sy;
		this.prevPosZ = this.lastTickPosZ = sz;
	}

	@Override
	protected void entityInit() {
		this.dataWatcher.addObject(DW_STAGE, Integer.valueOf(12));
		this.dataWatcher.addObject(DW_HALFWIDTH, Float.valueOf(1.4F));
		this.dataWatcher.addObject(DW_SANCTUM, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_ROLL, Float.valueOf(-32.0F));
	}

	public int getStage() { return this.dataWatcher.getWatchableObjectInt(DW_STAGE); }
	public void setStage(int stage) { this.dataWatcher.updateObject(DW_STAGE, Integer.valueOf(stage)); }

	public float getHalfWidth() { return this.dataWatcher.getWatchableObjectFloat(DW_HALFWIDTH); }
	public void setHalfWidth(float w) { this.dataWatcher.updateObject(DW_HALFWIDTH, Float.valueOf(w)); }

	public boolean isSanctum() { return this.dataWatcher.getWatchableObjectByte(DW_SANCTUM) != 0; }
	public void setSanctum(boolean sanctum) { this.dataWatcher.updateObject(DW_SANCTUM, Byte.valueOf((byte) (sanctum ? 1 : 0))); }

	public float getRoll() { return this.dataWatcher.getWatchableObjectFloat(DW_ROLL); }
	public void setRoll(float roll) { this.dataWatcher.updateObject(DW_ROLL, Float.valueOf(roll)); }

	public int getMaxLifeTicks() { return Math.max(8, this.maxLifeTicks); }

	/* ===================== 出生附加包同步（零首帧跳变） ===================== */

	@Override
	public void writeSpawnData(ByteBuf buf) {
		buf.writeDouble(this.posX);
		buf.writeDouble(this.posY);
		buf.writeDouble(this.posZ);
		buf.writeDouble(this.motionX);
		buf.writeDouble(this.motionY);
		buf.writeDouble(this.motionZ);
		buf.writeFloat(this.rotationYaw);
		buf.writeFloat(this.rotationPitch);
		buf.writeByte(getStage());
		buf.writeBoolean(isSanctum());
		buf.writeFloat(getHalfWidth());
		buf.writeFloat(getRoll());
		buf.writeFloat(this.maxDistance);
		buf.writeShort(this.maxLifeTicks);
	}

	@Override
	public void readSpawnData(ByteBuf buf) {
		double sx = buf.readDouble();
		double sy = buf.readDouble();
		double sz = buf.readDouble();
		this.motionX = buf.readDouble();
		this.motionY = buf.readDouble();
		this.motionZ = buf.readDouble();
		this.rotationYaw = buf.readFloat();
		this.rotationPitch = buf.readFloat();
		this.prevRotationYaw = this.rotationYaw;
		this.prevRotationPitch = this.rotationPitch;
		setStage(buf.readByte() & 0xFF);
		setSanctum(buf.readBoolean());
		setHalfWidth(buf.readFloat());
		setRoll(buf.readFloat());
		this.maxDistance = buf.readFloat();
		this.maxLifeTicks = Math.max(8, buf.readShort());

		this.setPosition(sx, sy, sz);
		this.prevPosX = this.lastTickPosX = sx;
		this.prevPosY = this.lastTickPosY = sy;
		this.prevPosZ = this.lastTickPosZ = sz;
	}

	/**
	 * 剑气为严格匀速直线飞行实体：屏蔽原版网络位置包对客户端坐标的硬覆盖，
	 * 防止服务端每 tick 同步包与客户端线性插值互相拉扯产生卡断感。
	 */
	@Override
	@SideOnly(Side.CLIENT)
	public void setPositionAndRotation2(double x, double y, double z, float yaw, float pitch, int incr) {
		// 仅在极端错位（如超过 8 格）时才兜底纠偏
		double dx = x - this.posX;
		double dy = y - this.posY;
		double dz = z - this.posZ;
		if(dx * dx + dy * dy + dz * dz > 64.0D) {
			this.setPosition(x, y, z);
			this.prevPosX = this.lastTickPosX = x;
			this.prevPosY = this.lastTickPosY = y;
			this.prevPosZ = this.lastTickPosZ = z;
		}
	}

	@Override
	public void onUpdate() {
		this.prevPosX = this.posX;
		this.prevPosY = this.posY;
		this.prevPosZ = this.posZ;
		this.lastTickPosX = this.posX;
		this.lastTickPosY = this.posY;
		this.lastTickPosZ = this.posZ;
		this.prevRotationYaw = this.rotationYaw;
		this.prevRotationPitch = this.rotationPitch;

		super.onUpdate();

		this.posX += this.motionX;
		this.posY += this.motionY;
		this.posZ += this.motionZ;

		double step = Math.sqrt(this.motionX * this.motionX + this.motionY * this.motionY + this.motionZ * this.motionZ);
		this.traveled += (float) step;

		if(!this.worldObj.isRemote) {
			checkHits();
			// 给客户端多留 1 tick 完成收尾淡出至 alpha=0，彻底消除半透明闪灭
			if(this.ticksExisted > this.maxLifeTicks + 1 || this.traveled >= this.maxDistance + step || step < 0.05D) {
				this.setDead();
			}
		} else {
			spawnTrailParticles();
			if(this.ticksExisted > this.maxLifeTicks + 2) {
				this.setDead();
			}
		}
	}

	private void checkHits() {
		// 沿本 tick 轨迹起点到终点连续扫掠判定，防止高速穿怪漏判
		float hw = getHalfWidth();
		double minX = Math.min(this.prevPosX, this.posX) - hw;
		double minY = Math.min(this.prevPosY, this.posY) - 1.15D;
		double minZ = Math.min(this.prevPosZ, this.posZ) - hw;
		double maxX = Math.max(this.prevPosX, this.posX) + hw;
		double maxY = Math.max(this.prevPosY, this.posY) + 1.15D;
		double maxZ = Math.max(this.prevPosZ, this.posZ) + hw;
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(minX, minY, minZ, maxX, maxY, maxZ);

		@SuppressWarnings("unchecked")
		List<EntityLivingBase> list = this.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, box);
		for(EntityLivingBase target : list) {
			if(target == null || !target.isEntityAlive()) continue;
			if(target == this.owner) continue;
			if(this.owner != null && (target == this.owner.ridingEntity || target.riddenByEntity == this.owner)) continue;
			if(target instanceof EntityTameable && ((EntityTameable) target).isTamed()) {
				EntityLivingBase petOwner = ((EntityTameable) target).getOwner();
				if(petOwner == this.owner) continue;
			}
			if(!this.hitEntityIds.add(Integer.valueOf(target.getEntityId()))) continue;

			float dmg = this.waveDamage;

			DamageSource src = this.owner != null
					? DamageSource.causePlayerDamage(this.owner)
					: DamageSource.magic;
			boolean hit;
			HeroSwordWorldEvents.enterSuppressedDamage();
			try {
				target.hurtResistantTime = 0;
				hit = target.attackEntityFrom(src, dmg);
			} finally {
				HeroSwordWorldEvents.exitSuppressedDamage();
			}
			if(hit) {
				if(this.owner != null && this.sourceSword != null && this.sourceSword.getItem() instanceof ItemHeroSword) {
					ItemHeroSword sword = (ItemHeroSword) this.sourceSword.getItem();
					sword.hitEntity(this.sourceSword, target, this.owner);
					// 12 阶增殖：剑波每命中 1 怪缩减手持剑 0.4s 主技能冷却
					if(sword.stage == 12) {
						ItemStack held = this.owner.getHeldItem();
						if(held != null && held.getItem() instanceof ItemHeroSword) {
							HeroSwordGrowth.reduceSkillCooldown(held, this.worldObj, 8);
						}
					}
				}
				if(isSanctum()) {
					double len = Math.max(0.01D, Math.sqrt(this.motionX * this.motionX + this.motionZ * this.motionZ));
					target.motionX += (this.motionX / len) * 0.45D;
					target.motionY += 0.18D;
					target.motionZ += (this.motionZ / len) * 0.45D;
				}
			}
		}
	}

	/** 沿真实的 3D 斜斩弧面（含 yaw / pitch / roll）每 tick 连续撒布细腻尾迹粒子。 */
	private void spawnTrailParticles() {
		float lifeT = (float) this.ticksExisted / (float) getMaxLifeTicks();
		if(lifeT > 0.92F) return;

		float hw = getHalfWidth();
		double yawRad = Math.toRadians(this.rotationYaw);
		double pitchRad = Math.toRadians(this.rotationPitch);
		double rollRad = Math.toRadians(this.getRoll());

		double cy = Math.cos(yawRad), sy = Math.sin(yawRad);
		double cp = Math.cos(pitchRad), sp = Math.sin(pitchRad);
		double cr = Math.cos(rollRad), sr = Math.sin(rollRad);

		// 与 RenderHeroSlashWave 完全一致的局部坐标系：
		// forward (+Z) = (-sy*cp, -sp, cy*cp)
		// right0  (+X) = (cy, 0, sy)
		// up0     (+Y) = (-sy*sp, cp, cy*sp)
		double fx = -sy * cp, fy = -sp, fz = cy * cp;
		double r0x = cy,      r0y = 0.0D, r0z = sy;
		double u0x = -sy * sp, u0y = cp,  u0z = cy * sp;

		// 绕 +Z 旋转 roll：right = r0*cr + u0*sr
		double rx = r0x * cr + u0x * sr;
		double ry = r0y * cr + u0y * sr;
		double rz = r0z * cr + u0z * sr;

		int count = isSanctum() ? 4 : 2;
		String p = isSanctum() ? "magicCrit" : (getStage() == 14 ? "flame" : "crit");
		for(int i = 0; i < count; i++) {
			double u = (this.rand.nextDouble() * 2.0D - 1.0D);
			double side = u * hw * 0.95D;
			double back = -(u * u) * 0.65D - this.rand.nextDouble() * 0.45D;
			double px = this.posX + rx * side + fx * back;
			double py = this.posY + ry * side + fy * back;
			double pz = this.posZ + rz * side + fz * back;
			this.worldObj.spawnParticle(p, px, py, pz,
					this.motionX * 0.14D, this.motionY * 0.14D + 0.01D, this.motionZ * 0.14D);
		}
	}

	@Override
	public boolean shouldRenderInPass(int pass) {
		return pass == 1;
	}

	@Override
	protected void readEntityFromNBT(NBTTagCompound tag) {
		this.waveDamage = tag.getFloat("dmg");
		this.maxDistance = tag.getFloat("maxD");
		this.traveled = tag.getFloat("trav");
		this.maxLifeTicks = Math.max(8, tag.hasKey("maxL") ? tag.getInteger("maxL") : 14);
		setStage(tag.getInteger("stage"));
		setHalfWidth(tag.getFloat("hw"));
		setSanctum(tag.getBoolean("sanctum"));
		setRoll(tag.hasKey("roll") ? tag.getFloat("roll") : -32.0F);
	}

	@Override
	protected void writeEntityToNBT(NBTTagCompound tag) {
		tag.setFloat("dmg", this.waveDamage);
		tag.setFloat("maxD", this.maxDistance);
		tag.setFloat("trav", this.traveled);
		tag.setInteger("maxL", this.maxLifeTicks);
		tag.setInteger("stage", getStage());
		tag.setFloat("hw", getHalfWidth());
		tag.setBoolean("sanctum", isSanctum());
		tag.setFloat("roll", getRoll());
	}
}
