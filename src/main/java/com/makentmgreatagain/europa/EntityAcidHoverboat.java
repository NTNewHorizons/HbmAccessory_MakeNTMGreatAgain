package com.makentmgreatagain.europa;

import com.hbm.util.TrackerUtil;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.init.ModItems;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EntityTrackerEntry;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * 欧罗巴「耐酸钛铅气垫船」载具实体：
 * <ul>
 *   <li>完全免疫酸腐核海水与火焰腐蚀，乘员高踞气垫之上，跨海航行不触发海水蚀甲；</li>
 *   <li>可在酸腐核海水 / 普通水面高速巡航（~12.4 m/s），亦可低速登岸滑行、撞岸绝不碎裂；</li>
 *   <li>玩家右键登船/下船；左键敲击优先直接收回玩家物品栏，避免落入酸海被销毁。</li>
 * </ul>
 */
public class EntityAcidHoverboat extends Entity {

	private static final int DW_FAN_SPEED = 17;
	private static final int DW_STEER = 18;
	private static final double[] SAMPLE_OX = new double[] { 0.0D, -0.65D, 0.65D, -0.65D, 0.65D };
	private static final double[] SAMPLE_OZ = new double[] { 0.0D, -0.85D, -0.85D, 0.85D, 0.85D };

	private int posRotIncrements;
	private double interpX;
	private double interpY;
	private double interpZ;
	private double interpYaw;
	private double interpPitch;
	@SideOnly(Side.CLIENT)
	private double serverVelX;
	@SideOnly(Side.CLIENT)
	private double serverVelY;
	@SideOnly(Side.CLIENT)
	private double serverVelZ;
	private double speedMultiplier = 0.07D;
	private float fanAngle;
	private float prevFanAngle;
	private float steerAngle;
	private float prevSteerAngle;
	private int soundTicker;
	private byte lastSyncedFan = Byte.MIN_VALUE;
	private byte lastSyncedSteer = Byte.MIN_VALUE;
	private double cachedWaterTop = -1.0D;
	private boolean hasCachedWaterTop = false;

	public EntityAcidHoverboat(World world) {
		super(world);
		this.preventEntitySpawning = true;
		this.setSize(1.65F, 0.72F);
		this.yOffset = 0.0F;
		this.stepHeight = 0.65F;
		this.isImmuneToFire = true;
	}

	public EntityAcidHoverboat(World world, double x, double y, double z) {
		this(world);
		this.setPosition(x, y, z);
		this.prevPosX = x;
		this.prevPosY = y;
		this.prevPosZ = z;
	}

	@Override
	protected boolean canTriggerWalking() {
		return false;
	}

	@Override
	protected void entityInit() {
		this.dataWatcher.addObject(DW_FAN_SPEED, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_STEER, Byte.valueOf((byte) 0));
	}

	public float getFanSpeed() {
		return (this.dataWatcher.getWatchableObjectByte(DW_FAN_SPEED) & 0xFF) * 0.05F;
	}

	public float getSteerSync() {
		return this.dataWatcher.getWatchableObjectByte(DW_STEER) * 0.1F;
	}

	@SideOnly(Side.CLIENT)
	public float getInterpolatedFanAngle(float partialTicks) {
		return this.prevFanAngle + (this.fanAngle - this.prevFanAngle) * partialTicks;
	}

	@SideOnly(Side.CLIENT)
	public float getInterpolatedSteer(float partialTicks) {
		return this.prevSteerAngle + (this.steerAngle - this.prevSteerAngle) * partialTicks;
	}

	@Override
	public AxisAlignedBB getCollisionBox(Entity other) {
		// 跳过自身驾驶员（防多人服自碰撞顶偏/锁死）与宠物酸海鸥
		if(other == this || other == this.riddenByEntity
				|| other instanceof com.makentmgreatagain.europa.entity.EntityAcidPetrel) {
			return null;
		}
		return other.boundingBox;
	}

	@Override
	public void applyEntityCollision(Entity other) {
		if(other == this || other == this.riddenByEntity
				|| other instanceof com.makentmgreatagain.europa.entity.EntityAcidPetrel) {
			return;
		}
		super.applyEntityCollision(other);
	}

	@Override
	public AxisAlignedBB getBoundingBox() {
		return this.boundingBox;
	}

	@Override
	public boolean canBePushed() {
		return true;
	}

	@Override
	public boolean canBeCollidedWith() {
		return !this.isDead;
	}

	@Override
	public double getMountedYOffset() {
		// 保持乘员脚底碰撞箱高于船底（+0.56 - 0.50 = +0.06），既不穿透船底也不触及酸海液面
		return 0.56D;
	}

	@Override
	public void updateRiderPosition() {
		if(this.riddenByEntity != null) {
			double rad = Math.toRadians(this.rotationYaw);
			// 对齐驾驶舱座椅中心（ModelAcidHoverboat 坐垫位于 Z = -6..+2 像素，中心约 -0.10 格）
			double offFwd = -0.10D;
			double rx = this.posX - Math.sin(rad) * offFwd;
			double rz = this.posZ + Math.cos(rad) * offFwd;
			this.riddenByEntity.setPosition(rx, this.posY + this.getMountedYOffset() + this.riddenByEntity.getYOffset(), rz);
			if(this.worldObj != null && this.worldObj.isRemote && this.riddenByEntity instanceof EntityPlayer) {
				((EntityPlayer) this.riddenByEntity).renderYawOffset = this.rotationYaw;
			}
		}
	}

	@Override
	public boolean interactFirst(EntityPlayer player) {
		if(this.riddenByEntity != null && this.riddenByEntity instanceof EntityPlayer && this.riddenByEntity != player) {
			return true;
		}
		if(!this.worldObj.isRemote) {
			player.mountEntity(this);
		}
		return true;
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount) {
		if(this.isEntityInvulnerable() || this.isDead) return false;
		// 完全免疫酸腐核海水、火焰、熔岩与溺水伤害
		if(source == BlockAcidNuclearSeawater.DMG_ACID_SEA
				|| source == DamageSource.inFire
				|| source == DamageSource.onFire
				|| source == DamageSource.lava
				|| source == DamageSource.drown
				|| source == DamageSource.fall) {
			return false;
		}
		if(this.worldObj.isRemote) return true;

		Entity attacker = source.getEntity();
		if(attacker instanceof EntityPlayer) {
			EntityPlayer player = (EntityPlayer) attacker;
			// 仅在空船或玩家潜行左键时整船回收，防止驾驶中误敲掉船
			if(this.riddenByEntity != null && !player.isSneaking()) {
				return false;
			}
			if(this.riddenByEntity != null) {
				this.riddenByEntity.mountEntity(null);
			}
			if(!player.capabilities.isCreativeMode && ModItems.acid_hoverboat != null) {
				ItemStack item = new ItemStack(ModItems.acid_hoverboat, 1);
				// 优先直接收进玩家背包，避免掉落到酸腐核海水中被静默销毁
				if(!player.inventory.addItemStackToInventory(item)) {
					this.entityDropItem(item, 0.5F);
				} else {
					player.inventory.markDirty();
					if(player.inventoryContainer != null) {
						player.inventoryContainer.detectAndSendChanges();
					}
				}
			}
			this.worldObj.playSoundAtEntity(this, "random.pop", 0.75F, 0.9F);
			this.setDead();
			return true;
		}
		return false;
	}

	private boolean isLocalPilot() {
		return this.worldObj != null && this.worldObj.isRemote
				&& this.riddenByEntity != null
				&& com.makentmgreatagain.MakeNTMGreatAgain.proxy != null
				&& com.makentmgreatagain.MakeNTMGreatAgain.proxy.isLocalPlayer(this.riddenByEntity);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void setVelocity(double x, double y, double z) {
		this.serverVelX = x;
		this.serverVelY = y;
		this.serverVelZ = z;
		this.motionX = x;
		this.motionY = y;
		this.motionZ = z;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void setPositionAndRotation2(double x, double y, double z, float yaw, float pitch, int incr) {
		// 服务端单一权威：客户端始终紧跟服务端坐标与航向做短周期平滑插值（配合 2-tick 同步频率），彻底杜绝双端坐标脱节与假丢包
		this.posRotIncrements = isLocalPilot() ? 2 : Math.max(2, incr);
		this.interpX = x;
		this.interpY = y;
		this.interpZ = z;
		this.interpYaw = yaw;
		this.interpPitch = pitch;
		this.motionX = this.serverVelX;
		this.motionY = this.serverVelY;
		this.motionZ = this.serverVelZ;
	}

	private boolean isHoverLiquid(Block b) {
		if(b == null) return false;
		if(ModBlocks.acid_nuclear_seawater != null && b == ModBlocks.acid_nuclear_seawater) return true;
		return b.getMaterial() == Material.water;
	}

	/** 采样船底多点液面高度，返回 -1 表示下方无液面（陆地/冰面滑行）。严格带 blockExists 防护，永不触发同步加载区块。 */
	private double sampleWaterSurfaceY() {
		double bestY = -1.0D;
		int baseY = MathHelper.floor_double(this.posY);

		for(int i = 0; i < SAMPLE_OX.length; i++) {
			int bx = MathHelper.floor_double(this.posX + SAMPLE_OX[i]);
			int bz = MathHelper.floor_double(this.posZ + SAMPLE_OZ[i]);
			if(baseY < 2 || baseY > 253 || !this.worldObj.blockExists(bx, baseY, bz)) continue;

			// 优先检测 baseY 与 baseY - 1（巡航时 99% 命中），再查 baseY + 1（冲浪爬坡）
			Block bTop = this.worldObj.getBlock(bx, baseY + 1, bz);
			if(isHoverLiquid(bTop)) {
				double top = baseY + 2.0D;
				if(top > bestY) bestY = top;
				continue;
			}
			Block bMid = this.worldObj.getBlock(bx, baseY, bz);
			if(isHoverLiquid(bMid)) {
				double top = baseY + 1.0D;
				if(top > bestY) bestY = top;
				continue;
			}
			Block bLow = this.worldObj.getBlock(bx, baseY - 1, bz);
			if(isHoverLiquid(bLow)) {
				double top = baseY;
				if(top > bestY) bestY = top;
			}
		}
		return bestY;
	}

	@Override
	public void onUpdate() {
		super.onUpdate();
		this.prevPosX = this.posX;
		this.prevPosY = this.posY;
		this.prevPosZ = this.posZ;
		this.prevRotationYaw = this.rotationYaw;
		this.prevRotationPitch = this.rotationPitch;
		this.prevFanAngle = this.fanAngle;
		this.prevSteerAngle = this.steerAngle;

		// ---- 客户端：仅做服务端权威位置/航向平滑插值、风扇/舵面动画与尾烟粒子（不再独立跑物理，根治多人失步与船体扭曲） ----
		if(this.worldObj.isRemote) {
			float fSpd = getFanSpeed();
			this.fanAngle += 8.0F + fSpd * 34.0F;
			float targetSteer = getSteerSync();
			this.steerAngle += (targetSteer - this.steerAngle) * 0.35F;

			if(this.posRotIncrements > 0) {
				double nx = this.posX + (this.interpX - this.posX) / (double) this.posRotIncrements;
				double ny = this.posY + (this.interpY - this.posY) / (double) this.posRotIncrements;
				double nz = this.posZ + (this.interpZ - this.posZ) / (double) this.posRotIncrements;
				double dyaw = MathHelper.wrapAngleTo180_double(this.interpYaw - (double) this.rotationYaw);
				this.rotationYaw = (float) ((double) this.rotationYaw + dyaw / (double) this.posRotIncrements);
				this.rotationPitch = (float) ((double) this.rotationPitch + (this.interpPitch - (double) this.rotationPitch) / (double) this.posRotIncrements);
				this.posRotIncrements--;
				this.setPosition(nx, ny, nz);
				this.setRotation(this.rotationYaw, this.rotationPitch);
			}

			if(fSpd > 0.15F && (this.ticksExisted & 1) == 0) {
				double rad = Math.toRadians(this.rotationYaw);
				double side = ((this.ticksExisted & 2) == 0) ? 0.56D : -0.56D;
				double bx = this.posX + Math.sin(rad) * 0.63D + Math.cos(rad) * side;
				double bz = this.posZ - Math.cos(rad) * 0.63D + Math.sin(rad) * side;
				this.worldObj.spawnParticle("smoke",
						bx + (this.rand.nextDouble() - 0.5D) * 0.08D,
						this.posY + 0.96D,
						bz + (this.rand.nextDouble() - 0.5D) * 0.08D,
						Math.sin(rad) * 0.07D, 0.035D, -Math.cos(rad) * 0.07D);
			}
			return;
		}

		// ---- 服务端单一权威物理与舵向操控（A/D 直接控舵、W/S 进退，兼容倒车与原地转向，参考 HBM EntityBoatRubber） ----
		if(this.riddenByEntity != null && this.riddenByEntity.isDead) {
			this.riddenByEntity = null;
		}

		boolean idleBoat = (this.riddenByEntity == null
				&& Math.abs(this.motionX) < 1.0E-4D
				&& Math.abs(this.motionZ) < 1.0E-4D
				&& Math.abs(this.motionY) < 1.0E-4D);
		double waterTop;
		if(idleBoat && this.hasCachedWaterTop && ((this.ticksExisted & 3) != 0)) {
			waterTop = this.cachedWaterTop;
		} else {
			waterTop = sampleWaterSurfaceY();
			this.cachedWaterTop = waterTop;
			this.hasCachedWaterTop = true;
		}
		boolean overLiquid = (waterTop > 0.0D);

		double prevSpeed = Math.sqrt(this.motionX * this.motionX + this.motionZ * this.motionZ);
		float forwardInput = 0.0F;
		float strafeInput = 0.0F;
		float yawDelta = 0.0F;
		if(this.riddenByEntity instanceof EntityLivingBase) {
			EntityLivingBase driver = (EntityLivingBase) this.riddenByEntity;
			forwardInput = driver.moveForward;
			strafeInput = driver.moveStrafing;

			// A(moveStrafing > 0) 左转减小 yaw，D(moveStrafing < 0) 右转增大 yaw
			if(Math.abs(strafeInput) > 0.01F) {
				float turnRate = overLiquid ? 4.2F : 3.4F;
				yawDelta = -strafeInput * turnRate;
				this.rotationYaw = MathHelper.wrapAngleTo180_float(this.rotationYaw + yawDelta);

				// 气垫船转向抓地：将现有水平速度平滑转入新航向（75% 舵向转向 + 25% 柔和气垫漂移）
				double turnRad = Math.toRadians(yawDelta * 0.75D);
				double cosT = Math.cos(turnRad);
				double sinT = Math.sin(turnRad);
				double rotX = this.motionX * cosT - this.motionZ * sinT;
				double rotZ = this.motionX * sinT + this.motionZ * cosT;
				this.motionX = rotX;
				this.motionZ = rotZ;
			}

			if(Math.abs(forwardInput) > 0.01F) {
				double rad = Math.toRadians(this.rotationYaw);
				double fwdX = -Math.sin(rad);
				double fwdZ = Math.cos(rad);
				double thrust = (forwardInput > 0.0F)
						? (overLiquid ? 0.055D : 0.036D)
						: (overLiquid ? 0.032D : 0.024D);
				this.motionX += fwdX * this.speedMultiplier * (double) forwardInput * thrust;
				this.motionZ += fwdZ * this.speedMultiplier * (double) forwardInput * thrust;
			}
		}

		// 速度上限与平滑加速曲线（水上高速巡航，陆地平稳低速登岸）
		double maxSpeed = overLiquid ? 0.50D : 0.26D;
		double curSpeed = Math.sqrt(this.motionX * this.motionX + this.motionZ * this.motionZ);
		if(curSpeed > maxSpeed) {
			double scale = maxSpeed / curSpeed;
			this.motionX *= scale;
			this.motionZ *= scale;
			curSpeed = maxSpeed;
		}

		if(curSpeed > prevSpeed && this.speedMultiplier < maxSpeed) {
			this.speedMultiplier += (maxSpeed - this.speedMultiplier) / 35.0D;
			if(this.speedMultiplier > maxSpeed) {
				this.speedMultiplier = maxSpeed;
			}
		} else {
			this.speedMultiplier -= (this.speedMultiplier - 0.07D) / 35.0D;
			if(this.speedMultiplier < 0.07D) {
				this.speedMultiplier = 0.07D;
			}
		}

		// 气垫垂直浮力（悬浮于酸海液面之上 +0.14 格，确保乘员不受液面溅蚀）
		if(overLiquid) {
			double targetY = waterTop + 0.14D;
			double diff = targetY - this.posY;
			this.motionY += diff * 0.28D;
			this.motionY *= 0.65D;
		} else {
			this.motionY -= 0.045D;
			if(this.motionY < -0.55D) this.motionY = -0.55D;
			if(this.onGround) {
				this.motionX *= 0.80D;
				this.motionZ *= 0.80D;
			}
		}

		this.moveEntity(this.motionX, this.motionY, this.motionZ);
		if(this.onGround && !overLiquid) {
			this.motionY = 0.0D;
		}

		// 水面滑行阻尼（贴近原版船惯性滑行）
		double drag = overLiquid ? 0.985D : 0.88D;
		this.motionX *= drag;
		this.motionZ *= drag;

		// 加速轻微仰角与航向写回（不再用 posX-prevPosX 反推 atan2，杜绝倒车甩头与纠偏扭曲）
		float targetPitch = (float) MathHelper.clamp_double(-forwardInput * curSpeed * 4.5D, -3.0D, 2.0D);
		this.rotationPitch += (targetPitch - this.rotationPitch) * 0.25F;
		this.setRotation(this.rotationYaw, this.rotationPitch);

		// 转向时主动触发 EntityTrackerEntry 朝向包刷新（与 HBM EntityBoatRubber 一致，消除 1.7.10 航向同步死区）
		if(Math.abs(yawDelta) > 0.1F && this.worldObj instanceof WorldServer) {
			try {
				EntityTrackerEntry entry = TrackerUtil.getTrackerEntry((WorldServer) this.worldObj, this.getEntityId());
				if(entry != null) {
					entry.lastYaw = MathHelper.floor_float(this.rotationYaw * 256.0F / 360.0F) + 10;
				}
			} catch(Throwable ignored) {}
		}

		float fanVal = (this.riddenByEntity != null) ? (0.35F + (float) (curSpeed / maxSpeed) * 0.95F) : 0.0F;
		float steerVal = MathHelper.clamp_float(-strafeInput, -1.0F, 1.0F);
		this.fanAngle += 8.0F + fanVal * 34.0F;
		this.steerAngle += (steerVal - this.steerAngle) * 0.40F;

		// 量化为粗粒度 byte 且仅在变化时写 DataWatcher，彻底杜绝每 tick 狂发 S1C 元数据包
		byte fanByte = (byte) MathHelper.clamp_int(Math.round(fanVal * 20.0F), 0, 40);
		byte steerByte = (byte) MathHelper.clamp_int(Math.round(steerVal * 10.0F), -10, 10);
		if(fanByte != this.lastSyncedFan) {
			this.lastSyncedFan = fanByte;
			this.dataWatcher.updateObject(DW_FAN_SPEED, Byte.valueOf(fanByte));
		}
		if(steerByte != this.lastSyncedSteer) {
			this.lastSyncedSteer = steerByte;
			this.dataWatcher.updateObject(DW_STEER, Byte.valueOf(steerByte));
		}

		// 柔和的低频工业风机巡航音效
		if(this.riddenByEntity != null && curSpeed > 0.12D) {
			this.soundTicker++;
			if(this.soundTicker >= 18) {
				this.soundTicker = 0;
				this.worldObj.playSoundAtEntity(this, "minecart.base", 0.18F, 0.55F + (float) (curSpeed * 0.55D));
			}
		}

		this.fallDistance = 0.0F;
		// 注意：切勿在此手动调用 updateRiderPosition()！
		// MC 1.7.10 World.updateEntityWithOptionalForce 会在本方法返回后立即更新乘员：
		// 先保存乘员上一 tick 的 lastTickPos/prevPos，再通过 updateRidden() 调用 updateRiderPosition()。
	}

	@Override
	protected void readEntityFromNBT(NBTTagCompound nbt) {
	}

	@Override
	protected void writeEntityToNBT(NBTTagCompound nbt) {
	}
}
