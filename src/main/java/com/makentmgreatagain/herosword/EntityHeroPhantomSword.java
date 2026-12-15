package com.makentmgreatagain.herosword;

import java.util.List;

import cpw.mods.fml.common.registry.IEntityAdditionalSpawnData;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/**
 * 英雄剑 16 阶终极技「万剑归宗·英雄剑雨」浮空/攒射光剑实体：
 * <ul>
 *   <li>{@link #MODE_ORBIT}：在玩家身周列阵悬空环绕，刀尖朝外闪耀青金光辉；</li>
 *   <li>{@link #MODE_LAUNCH}：脱离剑阵高速攒射并自动微调追踪锁定目标，命中造成高额真伤并迸发圣光粒子。</li>
 * </ul>
 */
public class EntityHeroPhantomSword extends Entity implements IEntityAdditionalSpawnData {

	public static final byte MODE_ORBIT  = 0;
	public static final byte MODE_LAUNCH = 1;

	private static final int DW_MODE       = 16;
	private static final int DW_OWNER_ID   = 17;
	private static final int DW_SLOT_IDX   = 18;
	private static final int DW_TARGET_ID  = 19;
	private static final int DW_LAUNCH_VX  = 20;
	private static final int DW_LAUNCH_VY  = 21;
	private static final int DW_LAUNCH_VZ  = 22;

	private EntityPlayer owner;
	private float swordDamage = 220.0F;
	private int orbitLifeTicks = 145;
	private int launchAge = 0;
	private boolean clientLaunched = false;

	public EntityHeroPhantomSword(World world) {
		super(world);
		this.noClip = true;
		this.ignoreFrustumCheck = true;
		this.setSize(0.6F, 0.6F);
	}

	public EntityHeroPhantomSword(World world, EntityPlayer owner, int slotIndex, float damage, int orbitLifeTicks) {
		this(world);
		this.owner = owner;
		this.swordDamage = damage;
		this.orbitLifeTicks = orbitLifeTicks;
		setMode(MODE_ORBIT);
		setOwnerId(owner.getEntityId());
		setSlotIndex(slotIndex);
		setTargetId(-1);
		updateOrbitTransform(owner, true);
	}

	@Override
	protected void entityInit() {
		this.dataWatcher.addObject(DW_MODE, Byte.valueOf(MODE_ORBIT));
		this.dataWatcher.addObject(DW_OWNER_ID, Integer.valueOf(-1));
		this.dataWatcher.addObject(DW_SLOT_IDX, Integer.valueOf(0));
		this.dataWatcher.addObject(DW_TARGET_ID, Integer.valueOf(-1));
		this.dataWatcher.addObject(DW_LAUNCH_VX, Float.valueOf(0.0F));
		this.dataWatcher.addObject(DW_LAUNCH_VY, Float.valueOf(0.0F));
		this.dataWatcher.addObject(DW_LAUNCH_VZ, Float.valueOf(0.0F));
	}

	public byte getMode() { return this.dataWatcher.getWatchableObjectByte(DW_MODE); }
	public void setMode(byte m) { this.dataWatcher.updateObject(DW_MODE, Byte.valueOf(m)); }

	public int getOwnerId() { return this.dataWatcher.getWatchableObjectInt(DW_OWNER_ID); }
	public void setOwnerId(int id) { this.dataWatcher.updateObject(DW_OWNER_ID, Integer.valueOf(id)); }

	public int getSlotIndex() { return this.dataWatcher.getWatchableObjectInt(DW_SLOT_IDX); }
	public void setSlotIndex(int idx) { this.dataWatcher.updateObject(DW_SLOT_IDX, Integer.valueOf(idx)); }

	public int getTargetId() { return this.dataWatcher.getWatchableObjectInt(DW_TARGET_ID); }
	public void setTargetId(int id) { this.dataWatcher.updateObject(DW_TARGET_ID, Integer.valueOf(id)); }

	/** 由万剑归宗控制器触发：脱离环绕剑阵，向锁定目标或玩家准星方向高速攒射。 */
	public void launchAt(EntityLivingBase target, Vec3 fallbackDir) {
		if(getMode() == MODE_LAUNCH) return;
		setMode(MODE_LAUNCH);
		this.launchAge = 0;

		double dx, dy, dz;
		if(target != null && target.isEntityAlive()) {
			setTargetId(target.getEntityId());
			dx = target.posX - this.posX;
			dy = (target.posY + target.height * 0.55D) - this.posY;
			dz = target.posZ - this.posZ;
		} else {
			setTargetId(-1);
			dx = fallbackDir != null ? fallbackDir.xCoord : 0.0D;
			dy = fallbackDir != null ? fallbackDir.yCoord : 0.0D;
			dz = fallbackDir != null ? fallbackDir.zCoord : 1.0D;
		}
		double len = Math.max(0.01D, Math.sqrt(dx * dx + dy * dy + dz * dz));
		double speed = 1.85D;
		this.motionX = (dx / len) * speed;
		this.motionY = (dy / len) * speed;
		this.motionZ = (dz / len) * speed;
		this.dataWatcher.updateObject(DW_LAUNCH_VX, Float.valueOf((float) this.motionX));
		this.dataWatcher.updateObject(DW_LAUNCH_VY, Float.valueOf((float) this.motionY));
		this.dataWatcher.updateObject(DW_LAUNCH_VZ, Float.valueOf((float) this.motionZ));
		updateAnglesFromMotion();
		this.velocityChanged = true;
		this.worldObj.playSoundAtEntity(this, "random.bow", 0.45F, 1.55F + this.rand.nextFloat() * 0.35F);
	}

	/**
	 * 屏蔽服务端 EntityTracker 每 2 tick 的回拉位置包：
	 * 环绕态由客户端按玩家实时插值坐标平滑计算；攒射态由客户端按同步初速 + 锁定目标同频追踪，彻底根除抖动。
	 */
	@Override
	@SideOnly(Side.CLIENT)
	public void setPositionAndRotation2(double x, double y, double z, float yaw, float pitch, int incr) {
		if(getMode() == MODE_ORBIT) {
			return;
		}
		double dx = x - this.posX;
		double dy = y - this.posY;
		double dz = z - this.posZ;
		if(dx * dx + dy * dy + dz * dz > 25.0D) {
			this.setPosition(x, y, z);
			this.prevPosX = this.lastTickPosX = x;
			this.prevPosY = this.lastTickPosY = y;
			this.prevPosZ = this.lastTickPosZ = z;
		}
	}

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
		buf.writeByte(getMode());
		buf.writeInt(getOwnerId());
		buf.writeByte(getSlotIndex());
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
		setMode(buf.readByte());
		setOwnerId(buf.readInt());
		setSlotIndex(buf.readByte() & 0xFF);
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
		this.prevRotationYaw = this.rotationYaw;
		this.prevRotationPitch = this.rotationPitch;

		super.onUpdate();

		EntityPlayer resolvedOwner = resolveOwner();

		if(getMode() == MODE_ORBIT) {
			if(resolvedOwner == null || !resolvedOwner.isEntityAlive()) {
				if(!this.worldObj.isRemote) this.setDead();
				return;
			}
			updateOrbitTransform(resolvedOwner, false);
			if(!this.worldObj.isRemote && this.ticksExisted > this.orbitLifeTicks) {
				this.setDead();
			}
			return;
		}

		// MODE_LAUNCH: 高速追踪攒射
		this.launchAge++;
		if(!this.worldObj.isRemote) {
			steerTowardLockedTarget();
			double nx = this.posX + this.motionX;
			double ny = this.posY + this.motionY;
			double nz = this.posZ + this.motionZ;

			EntityLivingBase hitMob = findDirectHit(nx, ny, nz, resolvedOwner);
			if(hitMob != null) {
				this.setPosition(hitMob.posX, hitMob.posY + hitMob.height * 0.55D, hitMob.posZ);
				impactTarget(hitMob, resolvedOwner);
				return;
			}

			if(this.launchAge >= 3) {
				Vec3 from = Vec3.createVectorHelper(this.posX, this.posY, this.posZ);
				Vec3 to = Vec3.createVectorHelper(nx, ny, nz);
				MovingObjectPosition mop = this.worldObj.rayTraceBlocks(from, to, false);
				if(mop != null) {
					this.setPosition(mop.hitVec.xCoord, mop.hitVec.yCoord, mop.hitVec.zCoord);
					spawnImpactBurst();
					this.setDead();
					return;
				}
			}

			this.setPosition(nx, ny, nz);
			updateAnglesFromMotion();
			if(this.launchAge > 45) {
				this.setDead();
			}
		} else {
			if(!this.clientLaunched) {
				this.clientLaunched = true;
				float vx = this.dataWatcher.getWatchableObjectFloat(DW_LAUNCH_VX);
				float vy = this.dataWatcher.getWatchableObjectFloat(DW_LAUNCH_VY);
				float vz = this.dataWatcher.getWatchableObjectFloat(DW_LAUNCH_VZ);
				if(vx * vx + vy * vy + vz * vz > 0.01F) {
					this.motionX = vx;
					this.motionY = vy;
					this.motionZ = vz;
				}
				updateAnglesFromMotion();
				this.prevRotationYaw = this.rotationYaw;
				this.prevRotationPitch = this.rotationPitch;
			}
			steerTowardLockedTarget();
			this.posX += this.motionX;
			this.posY += this.motionY;
			this.posZ += this.motionZ;
			updateAnglesFromMotion();
			spawnLaunchTrail();
			if(this.launchAge > 50) {
				this.setDead();
			}
		}
	}

	public EntityPlayer resolveOwner() {
		if(this.owner != null) return this.owner;
		int id = getOwnerId();
		if(id >= 0 && this.worldObj != null) {
			Entity e = this.worldObj.getEntityByID(id);
			if(e instanceof EntityPlayer) {
				this.owner = (EntityPlayer) e;
				return this.owner;
			}
		}
		return null;
	}

	private void updateOrbitTransform(EntityPlayer p, boolean snap) {
		int idx = getSlotIndex();
		// 12 把英雄钢剑虚影在玩家身周构成浮空环阵，随时间优雅旋转并轻微上下起伏
		double angle = (idx / 12.0D) * Math.PI * 2.0D + (p.ticksExisted * 0.055D);
		double radius = 1.95D;
		double tx = p.posX + Math.cos(angle) * radius;
		double ty = p.posY + 1.35D + Math.sin(angle * 2.0D + p.ticksExisted * 0.10D) * 0.32D;
		double tz = p.posZ + Math.sin(angle) * radius;

		this.setPosition(tx, ty, tz);
		if(snap) {
			this.prevPosX = this.lastTickPosX = tx;
			this.prevPosY = this.lastTickPosY = ty;
			this.prevPosZ = this.lastTickPosZ = tz;
		}
		this.rotationYaw = p.rotationYaw;
		this.rotationPitch = p.rotationPitch;
	}

	private void steerTowardLockedTarget() {
		int tid = getTargetId();
		if(tid < 0) return;
		Entity e = this.worldObj.getEntityByID(tid);
		if(!(e instanceof EntityLivingBase) || !e.isEntityAlive()) {
			setTargetId(-1);
			return;
		}
		double dx = e.posX - this.posX;
		double dy = (e.posY + e.height * 0.55D) - this.posY;
		double dz = e.posZ - this.posZ;
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if(len < 0.05D) return;
		double speed = 1.95D;
		double turn = 0.36D;
		this.motionX += ((dx / len) * speed - this.motionX) * turn;
		this.motionY += ((dy / len) * speed - this.motionY) * turn;
		this.motionZ += ((dz / len) * speed - this.motionZ) * turn;
		double cur = Math.max(0.05D, Math.sqrt(this.motionX * this.motionX + this.motionY * this.motionY + this.motionZ * this.motionZ));
		this.motionX = (this.motionX / cur) * speed;
		this.motionY = (this.motionY / cur) * speed;
		this.motionZ = (this.motionZ / cur) * speed;
	}

	private void updateAnglesFromMotion() {
		double horiz = Math.sqrt(this.motionX * this.motionX + this.motionZ * this.motionZ);
		if(horiz > 0.001D || Math.abs(this.motionY) > 0.001D) {
			this.rotationYaw = (float) (Math.atan2(-this.motionX, this.motionZ) * 180.0D / Math.PI);
			this.rotationPitch = (float) (-Math.atan2(this.motionY, horiz) * 180.0D / Math.PI);
		}
	}

	@SuppressWarnings("unchecked")
	private EntityLivingBase findDirectHit(double nx, double ny, double nz, EntityPlayer p) {
		double pad = 0.75D;
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				Math.min(this.posX, nx) - pad, Math.min(this.posY, ny) - pad, Math.min(this.posZ, nz) - pad,
				Math.max(this.posX, nx) + pad, Math.max(this.posY, ny) + pad, Math.max(this.posZ, nz) + pad);
		List<EntityLivingBase> list = this.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, box);
		for(EntityLivingBase e : list) {
			if(isValidTarget(e, p)) return e;
		}
		return null;
	}

	public static boolean isValidTarget(EntityLivingBase e, EntityPlayer p) {
		if(e == null || !e.isEntityAlive()) return false;
		if(e == p) return false;
		if(p != null) {
			if(e == p.ridingEntity || e.riddenByEntity == p) return false;
			if(e instanceof EntityPlayer && !p.canAttackPlayer((EntityPlayer) e)) return false;
			if(e instanceof EntityTameable && ((EntityTameable) e).isTamed()) {
				EntityLivingBase petOwner = ((EntityTameable) e).getOwner();
				if(petOwner == p) return false;
				if(petOwner instanceof EntityPlayer && !p.canAttackPlayer((EntityPlayer) petOwner)) return false;
			}
		}
		return true;
	}

	private void impactTarget(EntityLivingBase target, EntityPlayer p) {
		DamageSource src = (p != null) ? DamageSource.causePlayerDamage(p) : DamageSource.magic;
		ItemHeroSword.dealSourceDamage(target, src, this.swordDamage * 0.75F);
		if(p != null) {
			ItemHeroSword.dealBypassDamage(target, p, this.swordDamage * 0.25F, true);
		}
		this.worldObj.playSoundEffect(this.posX, this.posY, this.posZ, "random.orb", 0.55F, 1.65F + this.rand.nextFloat() * 0.25F);
		spawnImpactBurst();
		this.setDead();
	}

	private void spawnImpactBurst() {
		if(this.worldObj instanceof net.minecraft.world.WorldServer) {
			((net.minecraft.world.WorldServer) this.worldObj).func_147487_a(
					"magicCrit", this.posX, this.posY, this.posZ, 8, 0.3D, 0.3D, 0.3D, 0.08D);
		}
	}

	@SideOnly(Side.CLIENT)
	private void spawnLaunchTrail() {
		this.worldObj.spawnParticle("magicCrit", this.posX, this.posY, this.posZ,
				-this.motionX * 0.1D, -this.motionY * 0.1D, -this.motionZ * 0.1D);
	}

	@Override
	public boolean shouldRenderInPass(int pass) {
		return pass == 1;
	}

	@Override
	protected void readEntityFromNBT(NBTTagCompound tag) {
		this.setDead();
	}

	@Override
	protected void writeEntityToNBT(NBTTagCompound tag) {}
}
