package com.makentmgreatagain.herosword;

import java.util.List;

import cpw.mods.fml.common.registry.IEntityAdditionalSpawnData;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/**
 * 英雄剑 10 阶+ 远程技能「追踪核能弹」实体：
 * 发射 3 枚高能追踪粒子弹，自动弯折索敌（优先锁定空中与高机动敌怪），命中时触发小型无破坏冲击波并继承当前阶命中词条。
 */
public class EntityHeroHomingOrb extends Entity implements IEntityAdditionalSpawnData {

	private static final int DW_STAGE     = 16;
	private static final int DW_TARGET_ID = 17;

	private EntityPlayer owner;
	private ItemStack sourceSword;
	private float orbDamage = 80.0F;
	private int maxLifeTicks = 75;

	public EntityHeroHomingOrb(World world) {
		super(world);
		this.noClip = true;
		this.ignoreFrustumCheck = true;
		this.setSize(0.5F, 0.5F);
	}

	public EntityHeroHomingOrb(World world, EntityPlayer owner, ItemStack sword, int stage,
			float damage, float yawOffsetDeg, float pitchOffsetDeg) {
		this(world);
		this.owner = owner;
		this.sourceSword = sword != null ? sword.copy() : null;
		this.orbDamage = damage;
		setStage(stage);

		float yaw = owner.rotationYaw + yawOffsetDeg;
		float pitch = owner.rotationPitch + pitchOffsetDeg;
		double yawRad = Math.toRadians(yaw);
		double pitchRad = Math.toRadians(pitch);
		double dx = -Math.sin(yawRad) * Math.cos(pitchRad);
		double dy = -Math.sin(pitchRad);
		double dz = Math.cos(yawRad) * Math.cos(pitchRad);

		double speed = 1.05D;
		this.motionX = dx * speed;
		this.motionY = dy * speed;
		this.motionZ = dz * speed;

		Vec3 look = owner.getLookVec();
		double sx = owner.posX + look.xCoord * 0.9D + dx * 0.45D;
		double sy = owner.posY + owner.getEyeHeight() - 0.15D + look.yCoord * 0.5D;
		double sz = owner.posZ + look.zCoord * 0.9D + dz * 0.45D;
		this.setPosition(sx, sy, sz);
		this.prevPosX = this.lastTickPosX = sx;
		this.prevPosY = this.lastTickPosY = sy;
		this.prevPosZ = this.lastTickPosZ = sz;
	}

	@Override
	protected void entityInit() {
		this.dataWatcher.addObject(DW_STAGE, Integer.valueOf(10));
		this.dataWatcher.addObject(DW_TARGET_ID, Integer.valueOf(-1));
	}

	public int getTargetId() {
		return this.dataWatcher.getWatchableObjectInt(DW_TARGET_ID);
	}

	public void setTargetId(int id) {
		this.dataWatcher.updateObject(DW_TARGET_ID, Integer.valueOf(id));
	}

	/** 屏蔽 EntityTracker 每 2 tick 回拉插值造成的飞行抖动，客户端按同步的目标 ID 同频顺滑转向。 */
	@Override
	@SideOnly(Side.CLIENT)
	public void setPositionAndRotation2(double x, double y, double z, float yaw, float pitch, int incr) {
		double dx = x - this.posX;
		double dy = y - this.posY;
		double dz = z - this.posZ;
		if(dx * dx + dy * dy + dz * dz > 16.0D) {
			this.setPosition(x, y, z);
			this.prevPosX = this.lastTickPosX = x;
			this.prevPosY = this.lastTickPosY = y;
			this.prevPosZ = this.lastTickPosZ = z;
		}
	}

	public int getStage() {
		return this.dataWatcher.getWatchableObjectInt(DW_STAGE);
	}

	public void setStage(int stage) {
		this.dataWatcher.updateObject(DW_STAGE, Integer.valueOf(stage));
	}

	@Override
	public void writeSpawnData(ByteBuf buf) {
		buf.writeDouble(this.posX);
		buf.writeDouble(this.posY);
		buf.writeDouble(this.posZ);
		buf.writeDouble(this.motionX);
		buf.writeDouble(this.motionY);
		buf.writeDouble(this.motionZ);
		buf.writeByte(getStage());
	}

	@Override
	public void readSpawnData(ByteBuf buf) {
		double sx = buf.readDouble();
		double sy = buf.readDouble();
		double sz = buf.readDouble();
		this.motionX = buf.readDouble();
		this.motionY = buf.readDouble();
		this.motionZ = buf.readDouble();
		setStage(buf.readByte() & 0xFF);
		this.setPosition(sx, sy, sz);
		this.prevPosX = this.lastTickPosX = sx;
		this.prevPosY = this.lastTickPosY = sy;
		this.prevPosZ = this.lastTickPosZ = sz;
	}

	@Override
	public void onUpdate() {
		this.prevPosX = this.posX;
		this.prevPosY = this.posY;
		this.prevPosZ = this.posZ;
		this.lastTickPosX = this.posX;
		this.lastTickPosY = this.posY;
		this.lastTickPosZ = this.posZ;

		super.onUpdate();

		if(!this.worldObj.isRemote) {
			if(this.ticksExisted >= 3) {
				steerTowardTarget();
			}
			double nx = this.posX + this.motionX;
			double ny = this.posY + this.motionY;
			double nz = this.posZ + this.motionZ;

			EntityLivingBase hitMob = findDirectHit(nx, ny, nz);
			if(hitMob != null) {
				this.setPosition(hitMob.posX, hitMob.posY + hitMob.height * 0.5D, hitMob.posZ);
				detonateOn(hitMob);
				return;
			}

			if(this.ticksExisted >= 4) {
				Vec3 from = Vec3.createVectorHelper(this.posX, this.posY, this.posZ);
				Vec3 to = Vec3.createVectorHelper(nx, ny, nz);
				MovingObjectPosition mop = this.worldObj.rayTraceBlocks(from, to, false);
				if(mop != null) {
					this.setPosition(mop.hitVec.xCoord, mop.hitVec.yCoord, mop.hitVec.zCoord);
					detonateOn(null);
					return;
				}
			}

			this.setPosition(nx, ny, nz);
			if(this.ticksExisted > this.maxLifeTicks) {
				this.setDead();
			}
		} else {
			if(this.ticksExisted >= 3) {
				steerClientTowardLocked();
			}
			this.posX += this.motionX;
			this.posY += this.motionY;
			this.posZ += this.motionZ;
			spawnTrail();
			if(this.ticksExisted > this.maxLifeTicks + 4) {
				this.setDead();
			}
		}
	}

	private void steerClientTowardLocked() {
		int tid = getTargetId();
		if(tid < 0) return;
		Entity e = this.worldObj.getEntityByID(tid);
		if(!(e instanceof EntityLivingBase) || !e.isEntityAlive()) return;
		applyHomingSteer((EntityLivingBase) e);
	}

	private void steerTowardTarget() {
		EntityLivingBase target = null;
		int tid = getTargetId();
		if(tid >= 0) {
			Entity e = this.worldObj.getEntityByID(tid);
			if(e instanceof EntityLivingBase && isValidTarget((EntityLivingBase) e)
					&& e.getDistanceSqToEntity(this) <= 34.0D * 34.0D) {
				target = (EntityLivingBase) e;
			} else {
				setTargetId(-1);
			}
		}
		if(target == null) {
			target = acquireTarget();
			if(target != null) {
				setTargetId(target.getEntityId());
			}
		}
		if(target == null) return;
		applyHomingSteer(target);
		this.velocityChanged = true;
	}

	private void applyHomingSteer(EntityLivingBase target) {
		double tx = target.posX - this.posX;
		double ty = (target.posY + target.height * 0.55D) - this.posY;
		double tz = target.posZ - this.posZ;
		double len = Math.sqrt(tx * tx + ty * ty + tz * tz);
		if(len < 0.05D) return;

		double desiredSpeed = 1.25D;
		double dx = (tx / len) * desiredSpeed;
		double dy = (ty / len) * desiredSpeed;
		double dz = (tz / len) * desiredSpeed;

		double turn = 0.28D;
		this.motionX += (dx - this.motionX) * turn;
		this.motionY += (dy - this.motionY) * turn;
		this.motionZ += (dz - this.motionZ) * turn;

		double curSpd = Math.sqrt(this.motionX * this.motionX + this.motionY * this.motionY + this.motionZ * this.motionZ);
		if(curSpd > 0.05D) {
			this.motionX = (this.motionX / curSpd) * desiredSpeed;
			this.motionY = (this.motionY / curSpd) * desiredSpeed;
			this.motionZ = (this.motionZ / curSpd) * desiredSpeed;
		}
	}

	@SuppressWarnings("unchecked")
	private EntityLivingBase acquireTarget() {
		double r = 28.0D;
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				this.posX - r, this.posY - r, this.posZ - r,
				this.posX + r, this.posY + r, this.posZ + r);
		List<EntityLivingBase> list = this.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, box);
		EntityLivingBase best = null;
		double bestScore = Double.MAX_VALUE;

		double curLen = Math.max(0.01D, Math.sqrt(this.motionX * this.motionX + this.motionY * this.motionY + this.motionZ * this.motionZ));
		double fx = this.motionX / curLen, fy = this.motionY / curLen, fz = this.motionZ / curLen;

		for(EntityLivingBase e : list) {
			if(!isValidTarget(e)) continue;
			double dx = e.posX - this.posX;
			double dy = (e.posY + e.height * 0.5D) - this.posY;
			double dz = e.posZ - this.posZ;
			double distSq = dx * dx + dy * dy + dz * dz;
			if(distSq > r * r) continue;
			double dist = Math.sqrt(distSq);
			double dot = (dx * fx + dy * fy + dz * fz) / Math.max(0.05D, dist);
			// 优先前方敌怪与空中高机动目标
			double score = dist * (1.25D - 0.45D * dot);
			if(e instanceof IMob) score *= 0.72D;
			if(!e.onGround || (this.owner != null && e.posY > this.owner.posY + 1.8D)) {
				score *= 0.75D;
			}
			if(score < bestScore) {
				bestScore = score;
				best = e;
			}
		}
		return best;
	}

	@SuppressWarnings("unchecked")
	private EntityLivingBase findDirectHit(double nx, double ny, double nz) {
		double pad = 0.65D;
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				Math.min(this.posX, nx) - pad, Math.min(this.posY, ny) - pad, Math.min(this.posZ, nz) - pad,
				Math.max(this.posX, nx) + pad, Math.max(this.posY, ny) + pad, Math.max(this.posZ, nz) + pad);
		List<EntityLivingBase> list = this.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, box);
		for(EntityLivingBase e : list) {
			if(isValidTarget(e)) return e;
		}
		return null;
	}

	private boolean isValidTarget(EntityLivingBase e) {
		if(e == null || !e.isEntityAlive()) return false;
		if(e == this.owner) return false;
		if(this.owner != null) {
			if(e == this.owner.ridingEntity || e.riddenByEntity == this.owner) return false;
			if(e instanceof EntityPlayer && !this.owner.canAttackPlayer((EntityPlayer) e)) return false;
			if(e instanceof EntityTameable && ((EntityTameable) e).isTamed()) {
				EntityLivingBase petOwner = ((EntityTameable) e).getOwner();
				if(petOwner == this.owner) return false;
				if(petOwner instanceof EntityPlayer && !this.owner.canAttackPlayer((EntityPlayer) petOwner)) return false;
			}
		}
		return true;
	}

	@SuppressWarnings("unchecked")
	private void detonateOn(EntityLivingBase direct) {
		DamageSource src = this.owner != null
				? DamageSource.causePlayerDamage(this.owner)
				: DamageSource.magic;
		if(direct != null) {
			boolean hit;
			HeroSwordWorldEvents.enterSuppressedDamage();
			try {
				direct.hurtResistantTime = 0;
				hit = direct.attackEntityFrom(src, this.orbDamage);
			} finally {
				HeroSwordWorldEvents.exitSuppressedDamage();
			}
			if(hit && this.owner != null && this.sourceSword != null && this.sourceSword.getItem() instanceof ItemHeroSword) {
				ItemHeroSword sword = (ItemHeroSword) this.sourceSword.getItem();
				sword.hitEntity(this.sourceSword, direct, this.owner);
				if(sword.stage == 12) {
					ItemStack held = this.owner.getHeldItem();
					if(held != null && held.getItem() instanceof ItemHeroSword) {
						HeroSwordGrowth.reduceSkillCooldown(held, this.worldObj, 8);
					}
				}
			}
		}

		// 小范围无破坏热能溅射（半径 2.4 格）
		double splashR = 2.4D;
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				this.posX - splashR, this.posY - splashR, this.posZ - splashR,
				this.posX + splashR, this.posY + splashR, this.posZ + splashR);
		List<EntityLivingBase> near = this.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, box);
		for(EntityLivingBase e : near) {
			if(e == direct || !isValidTarget(e)) continue;
			ItemHeroSword.dealSourceDamage(e, src, this.orbDamage * 0.45F);
			e.setFire(3);
		}

		this.worldObj.playSoundEffect(this.posX, this.posY, this.posZ, "fireworks.blast", 0.75F, 1.45F);
		if(this.worldObj instanceof net.minecraft.world.WorldServer) {
			((net.minecraft.world.WorldServer) this.worldObj).func_147487_a(
					getStage() >= 14 ? "magicCrit" : "flame",
					this.posX, this.posY, this.posZ, 10, 0.35D, 0.35D, 0.35D, 0.08D);
		}
		this.setDead();
	}

	@SideOnly(Side.CLIENT)
	private void spawnTrail() {
		String p = getStage() >= 14 ? "magicCrit" : "flame";
		this.worldObj.spawnParticle(p, this.posX, this.posY, this.posZ,
				-this.motionX * 0.12D, -this.motionY * 0.12D, -this.motionZ * 0.12D);
		if((this.ticksExisted & 1) == 0) {
			this.worldObj.spawnParticle("crit", this.posX, this.posY, this.posZ, 0.0D, 0.02D, 0.0D);
		}
	}

	@Override
	public boolean shouldRenderInPass(int pass) {
		return pass == 1;
	}

	@Override
	protected void readEntityFromNBT(NBTTagCompound tag) {
		this.orbDamage = tag.getFloat("dmg");
		setStage(tag.getInteger("stage"));
	}

	@Override
	protected void writeEntityToNBT(NBTTagCompound tag) {
		tag.setFloat("dmg", this.orbDamage);
		tag.setInteger("stage", getStage());
	}
}
