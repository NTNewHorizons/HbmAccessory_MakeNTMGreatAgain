package com.makentmgreatagain.europa.entity;

import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.init.ModBlocks;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityFlying;
import net.minecraft.item.Item;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * 欧罗巴失联原生飞行生物公共基类：
 * <ul>
 *   <li>天然免疫欧罗巴有毒大气、强风酸雾暴侵蚀与摔落伤害；</li>
 *   <li>支持平滑三维滑翔/扑翼、机身压坡倾角（bankRoll）、俯仰角以及着陆收翅停栖姿态；</li>
 *   <li>当前阶段不产生任何掉落物。</li>
 * </ul>
 */
public abstract class EntityEuropaFlier extends EntityFlying implements IVomitResistant {

	/** DataWatcher 16: bit 0 = 停落收翅, bit 1 = 滑翔展翅, bit 2 = 啄击/攻击前冲 */
	protected static final int DW_FLIGHT_FLAGS = 16;

	public float wingPhase;
	public float prevWingPhase;
	public float bankRoll;
	public float prevBankRoll;
	public float flightPitch;
	public float prevFlightPitch;
	public float perchBlend;
	public float prevPerchBlend;
	public float glideBlend;
	public float prevGlideBlend;

	// 客户端平滑航向与位移滤波（彻底消除 EntityLivingBase 抢写 renderYawOffset 与空 motion 导致的转弯卡顿）
	private boolean clientSmoothInit = false;
	private double clientSmoothVx;
	private double clientSmoothVy;
	private double clientSmoothVz;
	private float clientSmoothYaw;
	private float prevClientSmoothYaw;

	protected int peckAnimTicks;

	public EntityEuropaFlier(World world) {
		super(world);
	}

	@Override
	protected void entityInit() {
		super.entityInit();
		this.dataWatcher.addObject(DW_FLIGHT_FLAGS, Byte.valueOf((byte) 0));
	}

	protected void setFlightFlag(int mask, boolean val) {
		byte cur = this.dataWatcher.getWatchableObjectByte(DW_FLIGHT_FLAGS);
		byte next = val ? (byte) (cur | mask) : (byte) (cur & ~mask);
		if(next != cur) {
			this.dataWatcher.updateObject(DW_FLIGHT_FLAGS, Byte.valueOf(next));
		}
	}

	public boolean getFlightFlag(int mask) {
		return (this.dataWatcher.getWatchableObjectByte(DW_FLIGHT_FLAGS) & mask) != 0;
	}

	public boolean isPerched() {
		return getFlightFlag(1);
	}

	public boolean isGliding() {
		return getFlightFlag(2);
	}

	public boolean isPeckingVisual() {
		return getFlightFlag(4);
	}

	@Override
	protected Item getDropItem() {
		return null;
	}

	@Override
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		// 暂不做掉落物
	}

	@Override
	protected void dropRareDrop(int par1) {
		// 暂不做掉落物
	}

	protected abstract void updateFlightBehavior();

	protected float getFlapSpeed() {
		return 0.42F;
	}

	protected boolean shouldAvoidLiquidSurface() {
		return !isPerched();
	}

	@Override
	public void onLivingUpdate() {
		super.onLivingUpdate();

		if(this.peckAnimTicks > 0) {
			this.peckAnimTicks--;
			if(!this.worldObj.isRemote && this.peckAnimTicks == 0) {
				setFlightFlag(4, false);
			}
		}

		if(!this.worldObj.isRemote) {
			if(this.isEntityAlive() && this.deathTime <= 0) {
				this.fallDistance = 0.0F;
				updateFlightBehavior();

				// 防止飞入酸腐核海水或岩浆：贴近液面立即拉升（正在向船上主人肩头降落时放宽以免被弹飞）
				if(shouldAvoidLiquidSurface()) {
					int bx = MathHelper.floor_double(this.posX);
					int by = MathHelper.floor_double(this.posY - 0.6D);
					int bz = MathHelper.floor_double(this.posZ);
					Block below = this.worldObj.getBlock(bx, by, bz);
					Block at = this.worldObj.getBlock(bx, MathHelper.floor_double(this.posY), bz);
					if((below != null && below.getMaterial().isLiquid())
							|| (at != null && at.getMaterial().isLiquid())
							|| (ModBlocks.acid_nuclear_seawater != null && below == ModBlocks.acid_nuclear_seawater)) {
						this.motionY = Math.max(this.motionY + 0.14D, 0.24D);
					}
				}
			} else {
				// 死亡动画期间（deathTime 1..20）彻底停用飞行与攻击 AI，仅保留平滑减速坠落
				setFlightFlag(2, false);
				setFlightFlag(4, false);
				this.motionX *= 0.78D;
				this.motionZ *= 0.78D;
				if(this.onGround) {
					this.motionY = 0.0D;
				} else {
					this.motionY = Math.max(-0.35D, this.motionY - 0.06D);
				}
			}
		}

		// 客户端同步扑翼、收翅过渡、滑翔过渡、机身压坡与俯仰动画
		this.prevWingPhase = this.wingPhase;
		this.prevBankRoll = this.bankRoll;
		this.prevFlightPitch = this.flightPitch;
		this.prevPerchBlend = this.perchBlend;
		this.prevGlideBlend = this.glideBlend;

		boolean perched = isPerched();
		boolean gliding = isGliding();
		this.perchBlend += ((perched ? 1.0F : 0.0F) - this.perchBlend) * 0.28F;
		this.glideBlend += (((!perched && gliding) ? 1.0F : 0.0F) - this.glideBlend) * 0.16F;

		if(this.worldObj.isRemote) {
			double dispX = this.posX - this.prevPosX;
			double dispY = this.posY - this.prevPosY;
			double dispZ = this.posZ - this.prevPosZ;
			// 超远瞬移/区块刚加载时重置滤波器，防止速度尖峰甩头
			if(!this.clientSmoothInit || (dispX * dispX + dispY * dispY + dispZ * dispZ) > 16.0D) {
				this.clientSmoothInit = true;
				this.clientSmoothVx = 0.0D;
				this.clientSmoothVy = 0.0D;
				this.clientSmoothVz = 0.0D;
				this.clientSmoothYaw = this.renderYawOffset;
				this.prevClientSmoothYaw = this.renderYawOffset;
			} else {
				this.clientSmoothVx += (dispX - this.clientSmoothVx) * 0.34D;
				this.clientSmoothVy += (dispY - this.clientSmoothVy) * 0.34D;
				this.clientSmoothVz += (dispZ - this.clientSmoothVz) * 0.34D;
				this.prevClientSmoothYaw = this.clientSmoothYaw;
			}

			if(!perched && this.isEntityAlive() && this.deathTime <= 0) {
				double hSpeed = Math.sqrt(this.clientSmoothVx * this.clientSmoothVx + this.clientSmoothVz * this.clientSmoothVz);
				float rate = gliding ? 0.05F : (getFlapSpeed() + (float) Math.min(0.40D, hSpeed * 0.75D));
				this.wingPhase += rate;

				float targetPitch = 0.0F;
				if(hSpeed > 0.015D) {
					targetPitch = (float) (-Math.atan2(this.clientSmoothVy, Math.max(0.04D, hSpeed)) * (180.0D / Math.PI));
					targetPitch = MathHelper.clamp_float(targetPitch, -34.0F, 34.0F);
				}
				this.flightPitch += (targetPitch - this.flightPitch) * 0.18F;

				float desiredYaw = (hSpeed > 0.025D)
						? ((float) (Math.atan2(this.clientSmoothVz, this.clientSmoothVx) * (180.0D / Math.PI)) - 90.0F)
						: this.rotationYaw;
				float yawDiff = MathHelper.wrapAngleTo180_float(desiredYaw - this.clientSmoothYaw);
				float yawStep = MathHelper.clamp_float(yawDiff * 0.24F, -18.0F, 18.0F);
				this.clientSmoothYaw += yawStep;

				// 连续覆盖 prevRenderYawOffset / renderYawOffset，保证 60 FPS partialTicks 插值零断层
				this.prevRenderYawOffset = this.prevClientSmoothYaw;
				this.renderYawOffset = this.clientSmoothYaw;
				this.prevRotationYawHead = this.prevClientSmoothYaw;
				this.rotationYawHead = this.clientSmoothYaw;

				float targetRoll = MathHelper.clamp_float(-yawStep * 3.0F, -32.0F, 32.0F);
				this.bankRoll += (targetRoll - this.bankRoll) * 0.18F;
			} else {
				this.clientSmoothYaw = this.renderYawOffset;
				this.prevClientSmoothYaw = this.prevRenderYawOffset;
				this.flightPitch *= 0.75F;
				this.bankRoll *= 0.75F;
			}
		} else {
			if(!perched && this.isEntityAlive() && this.deathTime <= 0) {
				double hSpeed = Math.sqrt(this.motionX * this.motionX + this.motionZ * this.motionZ);
				float rate = gliding ? 0.05F : (getFlapSpeed() + (float) Math.min(0.40D, hSpeed * 0.75D));
				this.wingPhase += rate;
			} else {
				this.flightPitch *= 0.75F;
				this.bankRoll *= 0.75F;
			}
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void setPositionAndRotation2(double x, double y, double z, float yaw, float pitch, int incr) {
		// 保持平稳 2 tick 客户端插值窗口，配合 20Hz 同步彻底消除 3-tick 跳顿
		super.setPositionAndRotation2(x, y, z, yaw, pitch, Math.max(2, Math.min(3, incr)));
	}

	@Override
	public void moveEntityWithHeading(float strafe, float forward) {
		// 客户端完全由 EntityLivingBase 的 newPosRotationIncrements 平滑插值驱动位置，禁止叠加 client moveEntity 双重位移造成卡顿回弹！
		if(this.worldObj.isRemote) {
			return;
		}
		if(isPerched()) {
			// 停栖地面时启用正常站立重力，稳稳落在方块上不漂移
			this.motionX *= 0.55D;
			this.motionZ *= 0.55D;
			this.motionY -= 0.08D;
			this.moveEntity(this.motionX, this.motionY, this.motionZ);
			if(this.onGround) {
				this.motionY = 0.0D;
			}
		} else {
			// 三维平滑飞行阻力
			this.moveEntity(this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.91D;
			this.motionY *= 0.89D;
			this.motionZ *= 0.91D;
		}
	}

	protected void steerFlyToward(double tx, double ty, double tz, double speed, double accel) {
		double dx = tx - this.posX;
		double dy = ty - this.posY;
		double dz = tz - this.posZ;
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if(len < 0.001D) return;
		double vx = (dx / len) * speed;
		double vy = (dy / len) * speed;
		double vz = (dz / len) * speed;
		this.motionX += (vx - this.motionX) * accel;
		this.motionY += (vy - this.motionY) * accel;
		this.motionZ += (vz - this.motionZ) * accel;
		faceDirection(this.motionX, this.motionZ, 18.0F);
	}

	protected void faceDirection(double dx, double dz, float maxTurn) {
		if(dx * dx + dz * dz < 0.0002D) return;
		float targetYaw = (float) (Math.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
		float delta = MathHelper.wrapAngleTo180_float(targetYaw - this.rotationYaw);
		this.rotationYaw += MathHelper.clamp_float(delta, -maxTurn, maxTurn);
		this.renderYawOffset = this.rotationYaw;
		this.rotationYawHead = this.rotationYaw;
	}

	@Override
	protected void updateEntityActionState() {
		// 完全由自定义三维飞行状态机驱动；保留自然刷没计数与清理（已驯服海鸥由 canDespawn() 豁免）
		++this.entityAge;
		this.despawnEntity();
	}

	@Override
	public boolean getCanSpawnHere() {
		return this.posY >= EuropaLostMode.SEA_LEVEL + 4 && this.worldObj.checkNoEntityCollision(this.boundingBox);
	}

	@Override
	protected boolean canDespawn() {
		return true;
	}

	@Override
	protected float getSoundVolume() {
		return 0.50F;
	}
}
