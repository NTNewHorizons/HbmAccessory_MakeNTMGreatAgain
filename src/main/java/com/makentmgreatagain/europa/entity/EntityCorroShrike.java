package com.makentmgreatagain.europa.entity;

import java.util.List;

import com.makentmgreatagain.europa.EuropaCleanRoomManager;
import com.makentmgreatagain.europa.EuropaLostMode;

import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * 「蚀墙酸鸦」(Corro-Crow / Corro-Shrike)：
 * <ul>
 *   <li>生态位：HBM 异虫风高机动群聚掠食飞行生物，不再破坏任何方块；</li>
 *   <li>高空盘旋伏击：目标躲在基地建筑/室内时，整群酸鸦在玩家上空 8~16 格盘旋徘徊等待；</li>
 *   <li>群体联动俯冲：一旦任意成员发现玩家走出室外/进入视线，立刻鸣叫通知半径 56 格内整群同时高速扑下围攻；</li>
 *   <li>高机动性：巡航、盘旋、转向与俯冲加速度整体提升 50%，并保留 0.72×0.72 紧凑体型可钻过 1×1 缺口。</li>
 * </ul>
 */
public class EntityCorroShrike extends EntityEuropaFlier {

	/** 机动性倍率：整体航速、转向角速度与加速度相对旧版 +50% */
	private static final double MOBILITY_MULT = 1.50D;
	/** 群警报广播半径（格） */
	private static final double FLOCK_ALERT_RADIUS = 56.0D;

	/** 避免 30 只同时鸣叫爆音或重复扫表 */
	private static long lastFlockAlertTick = 0L;
	private static long lastSwarmCryTick = 0L;

	private EntityPlayer targetPlayer;
	private int attackCooldown;
	/** 群体围攻俯冲计时：>0 时无视盘旋，整群高速俯冲追击目标 */
	private int swarmDiveTicks;

	/** 错峰缓存视线与室外暴露检测，大幅降低 30 只集群的射线开销 */
	private boolean cachedCanSee;
	private boolean cachedPlayerExposed;

	/** 是否处于暴风后超远天际线滑翔来袭阶段（逐渐降低高度现身，避免突兀直冲） */
	private boolean distantApproach;
	private boolean playedApproachCry;
	private double patrolAngle;
	private double patrolCenterX;
	private double patrolCenterY;
	private double patrolCenterZ;
	private double orbitRadius = 12.0D;
	private double orbitHeightOffset = 10.5D;
	private double orbitDir = 1.0D;

	public EntityCorroShrike(World world) {
		super(world);
		// 紧凑 0.72 × 0.72 体型：只需 1×1 单格完整方块缺口即可顺畅穿行
		this.setSize(0.72F, 0.72F);
		this.experienceValue = 6;
		if(world != null) {
			this.patrolAngle = world.rand.nextDouble() * Math.PI * 2.0D;
			this.orbitRadius = 8.5D + world.rand.nextDouble() * 10.5D;
			this.orbitHeightOffset = 7.5D + world.rand.nextDouble() * 8.5D;
			this.orbitDir = world.rand.nextBoolean() ? 1.0D : -1.0D;
		}
	}

	@Override
	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(18.0D);
		// 机动性 +50%：0.38 -> 0.57
		this.getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.38D * MOBILITY_MULT);
	}

	@Override
	protected float getFlapSpeed() {
		return 0.74F;
	}

	@Override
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
		// 转向机动同步提升 50%：18° -> 27°/tick
		faceDirection(this.motionX, this.motionZ, 27.0F);
	}

	public void setRaidTarget(EntityPlayer player) {
		if(player != null && !player.capabilities.isCreativeMode) {
			this.targetPlayer = player;
		}
	}

	/** 暴风后远距天际线袭扰专用：赋予远距滑翔逼近姿态并保护其飞抵前不误刷消失。 */
	public void setDistantRaidTarget(EntityPlayer player) {
		setRaidTarget(player);
		this.distantApproach = true;
		this.playedApproachCry = false;
	}

	@Override
	protected boolean canDespawn() {
		// 正在从 6~7 区块外雾墙滑翔赶来的暴风后袭扰酸鸦，飞抵前（前 60 秒）不被 128 格规则误删
		if(this.distantApproach && this.targetPlayer != null && this.ticksExisted < 1200) {
			return false;
		}
		return super.canDespawn();
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount) {
		boolean hit = super.attackEntityFrom(source, amount);
		if(hit && !this.worldObj.isRemote && source != null) {
			Entity src = source.getEntity();
			if(src instanceof EntityPlayer && !((EntityPlayer) src).capabilities.isCreativeMode) {
				EntityPlayer attacker = (EntityPlayer) src;
				this.targetPlayer = attacker;
				this.distantApproach = false;
				this.swarmDiveTicks = Math.max(this.swarmDiveTicks, 120);
				alertFlockToDive(attacker, true);
			}
		}
		return hit;
	}

	/** 判定目标玩家是否已经离开室内/顶棚庇护，暴露在室外空域或大门外。 */
	private boolean isPlayerExposedOutside(EntityPlayer player) {
		if(player == null || !player.isEntityAlive()) return false;
		int px = MathHelper.floor_double(player.posX);
		int py = MathHelper.clamp_int(MathHelper.floor_double(player.posY), 1, 252);
		int pz = MathHelper.floor_double(player.posZ);
		if(!this.worldObj.blockExists(px, py, pz)) return false;
		// 在正压洁净室内视为未出来
		if(EuropaCleanRoomManager.getAtmosphereHaze(this.worldObj, px, py, pz) < 0.35F) {
			return false;
		}
		// 处于露天（头顶 1~2 格可直见天空）即判定为已经走出来
		return this.worldObj.canBlockSeeTheSky(px, py + 1, pz)
				|| this.worldObj.canBlockSeeTheSky(px, py + 2, pz);
	}

	/** 群体联动警报：任意成员发现玩家走出掩体后，立刻召唤附近整群酸鸦同步俯冲围攻。 */
	@SuppressWarnings("unchecked")
	private void alertFlockToDive(EntityPlayer player, boolean forceNow) {
		if(player == null || player.capabilities.isCreativeMode) return;
		long now = this.worldObj.getTotalWorldTime();
		if(!forceNow && (now - lastFlockAlertTick) < 12L) return;
		lastFlockAlertTick = now;

		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				player.posX - FLOCK_ALERT_RADIUS, Math.max(1.0D, player.posY - 24.0D), player.posZ - FLOCK_ALERT_RADIUS,
				player.posX + FLOCK_ALERT_RADIUS, Math.min(254.0D, player.posY + 48.0D), player.posZ + FLOCK_ALERT_RADIUS);
		List<EntityCorroShrike> flock = this.worldObj.getEntitiesWithinAABB(EntityCorroShrike.class, box);
		if(flock == null) return;
		for(int i = 0; i < flock.size(); i++) {
			EntityCorroShrike mate = flock.get(i);
			if(mate == null || !mate.isEntityAlive()) continue;
			mate.targetPlayer = player;
			mate.distantApproach = false;
			mate.swarmDiveTicks = Math.max(mate.swarmDiveTicks, 100);
		}
		if((now - lastSwarmCryTick) >= 24L) {
			lastSwarmCryTick = now;
			this.worldObj.playSoundAtEntity(this, "mob.bat.hurt", 0.90F, 0.54F + this.rand.nextFloat() * 0.14F);
		}
	}

	@Override
	protected void updateFlightBehavior() {
		if(this.attackCooldown > 0) this.attackCooldown--;
		if(this.swarmDiveTicks > 0) this.swarmDiveTicks--;

		int phaseSlot = (this.ticksExisted + this.getEntityId());

		// 1. 错峰索敌（支持 6~7+ 区块外暴风/污染来袭集群超远锁敌：保留半径 176 格）
		if(this.targetPlayer == null || !this.targetPlayer.isEntityAlive()
				|| this.targetPlayer.capabilities.isCreativeMode
				|| this.getDistanceSqToEntity(this.targetPlayer) > 176.0D * 176.0D) {
			if((phaseSlot % 10) == 0) {
				this.targetPlayer = this.worldObj.getClosestVulnerablePlayerToEntity(this, 128.0D);
				if(this.targetPlayer == null) {
					this.distantApproach = false;
					this.swarmDiveTicks = 0;
				}
			}
		}

		if(this.targetPlayer == null) {
			setFlightFlag(2, (this.ticksExisted % 80) > 45);
			if(this.patrolCenterY < 1.0D) {
				this.patrolCenterX = this.posX;
				this.patrolCenterY = Math.max(this.posY + 4.0D, EuropaLostMode.SEA_LEVEL + 12.0D);
				this.patrolCenterZ = this.posZ;
			}
			this.patrolAngle += 0.042D * MOBILITY_MULT;
			double tx = this.patrolCenterX + Math.cos(this.patrolAngle) * 15.0D;
			double tz = this.patrolCenterZ + Math.sin(this.patrolAngle) * 15.0D;
			double ty = this.patrolCenterY + Math.sin(this.patrolAngle * 2.0D) * 2.2D;
			steerFlyToward(tx, ty, tz, 0.32D * MOBILITY_MULT, 0.14D * MOBILITY_MULT);
			return;
		}

		double distSqToPlayer = this.getDistanceSqToEntity(this.targetPlayer);

		// 错峰每 6 tick 更新视线与玩家室外暴露状态
		if((phaseSlot % 6) == 0) {
			this.cachedCanSee = (distSqToPlayer <= 48.0D * 48.0D) && this.canEntityBeSeen(this.targetPlayer);
			this.cachedPlayerExposed = (distSqToPlayer <= 56.0D * 56.0D) && isPlayerExposedOutside(this.targetPlayer);
		}

		// 2. 一旦发现玩家出来（直视可见或暴露在露天室外），立刻触发整群联动扑杀！
		boolean spottedOutside = this.cachedCanSee || this.cachedPlayerExposed;
		if(spottedOutside && distSqToPlayer <= 52.0D * 52.0D) {
			this.distantApproach = false;
			boolean freshAlert = (this.swarmDiveTicks <= 20);
			this.swarmDiveTicks = Math.max(this.swarmDiveTicks, 90);
			if(freshAlert || (phaseSlot % 20) == 0) {
				alertFlockToDive(this.targetPlayer, false);
			}
		} else if(this.swarmDiveTicks > 32) {
			// 玩家退回室内并关上门后，快速收束追击计时，整群平滑拉升回上空继续盘旋盯防
			this.swarmDiveTicks = 32;
		}

		// 3. 群体俯冲围攻阶段：高机动直扑玩家，拉起与再俯冲全面加速 +50%
		if(this.swarmDiveTicks > 0 && distSqToPlayer <= 58.0D * 58.0D) {
			setFlightFlag(2, false);
			double aimY = this.targetPlayer.posY + this.targetPlayer.getEyeHeight() * 0.65D;
			if(this.attackCooldown > 10) {
				// 命中后快速折返拉升再切入，保持高机动压迫感
				double pullAng = this.patrolAngle + this.orbitDir * 0.14D;
				this.patrolAngle = pullAng;
				double pullX = this.targetPlayer.posX + Math.cos(pullAng) * 4.5D;
				double pullZ = this.targetPlayer.posZ + Math.sin(pullAng) * 4.5D;
				steerFlyToward(pullX, aimY + 3.0D, pullZ, 0.34D * MOBILITY_MULT, 0.18D * MOBILITY_MULT);
			} else {
				steerFlyToward(this.targetPlayer.posX, aimY, this.targetPlayer.posZ,
						0.40D * MOBILITY_MULT, 0.26D * MOBILITY_MULT);
			}
			nudgeThroughSingleBlockGap(this.targetPlayer.posX, aimY, this.targetPlayer.posZ);
			applyFlockSeparation(phaseSlot);

			if(this.attackCooldown <= 0 && distSqToPlayer <= 2.35D * 2.35D && this.cachedCanSee) {
				this.attackCooldown = 22;
				this.peckAnimTicks = 9;
				setFlightFlag(4, true);
				if(this.targetPlayer.attackEntityFrom(DamageSource.causeMobDamage(this), 4.0F)) {
					this.worldObj.playSoundAtEntity(this, "mob.bat.hurt", 0.70F, 0.62F);
				}
			}
			return;
		}

		// 4. 远距集群飞向玩家上空区域（机动 +50%）
		if(distSqToPlayer > 28.0D * 28.0D) {
			if(this.distantApproach && distSqToPlayer > 34.0D * 34.0D) {
				double dist = Math.sqrt(distSqToPlayer);
				double heightAbove = 9.0D + Math.min(20.0D, (dist - 30.0D) * 0.22D);
				double flyY = Math.max(this.targetPlayer.posY + heightAbove, EuropaLostMode.SEA_LEVEL + 12.0D);
				double sway = Math.sin((this.ticksExisted + this.getEntityId() * 17) * 0.055D) * Math.min(8.5D, dist * 0.10D);
				double toX = this.targetPlayer.posX - this.posX;
				double toZ = this.targetPlayer.posZ - this.posZ;
				double norm = Math.max(1.0D, Math.sqrt(toX * toX + toZ * toZ));
				double aimX = this.targetPlayer.posX + (-toZ / norm) * sway;
				double aimZ = this.targetPlayer.posZ + (toX / norm) * sway;

				setFlightFlag(2, ((this.ticksExisted + this.getEntityId()) % 70) > 40);
				steerFlyToward(aimX, flyY, aimZ, 0.34D * MOBILITY_MULT, 0.11D * MOBILITY_MULT);
				applyFlockSeparation(phaseSlot);

				if(!this.playedApproachCry && dist < 58.0D) {
					this.playedApproachCry = true;
					long now = this.worldObj.getTotalWorldTime();
					if((now - lastSwarmCryTick) >= 20L) {
						lastSwarmCryTick = now;
						this.worldObj.playSoundAtEntity(this, "mob.bat.hurt", 0.72F, 0.56F + this.rand.nextFloat() * 0.14F);
					}
				}
				return;
			}
			this.distantApproach = false;
			double flyY = Math.max(this.targetPlayer.posY + this.orbitHeightOffset, EuropaLostMode.SEA_LEVEL + 10.0D);
			steerFlyToward(this.targetPlayer.posX, flyY, this.targetPlayer.posZ,
					0.42D * MOBILITY_MULT, 0.16D * MOBILITY_MULT);
			applyFlockSeparation(phaseSlot);
			return;
		}
		this.distantApproach = false;

		// 5. 玩家仍在室内/建筑掩体中：不再啄墙破坏方块，整群在玩家上空附近高低错落盘旋徘徊，等待玩家出来！
		this.patrolAngle += this.orbitDir * (0.068D * MOBILITY_MULT);
		double radWave = this.orbitRadius + Math.sin(this.patrolAngle * 1.5D + (this.getEntityId() & 7)) * 2.2D;
		double tx = this.targetPlayer.posX + Math.cos(this.patrolAngle) * radWave;
		double tz = this.targetPlayer.posZ + Math.sin(this.patrolAngle) * radWave;
		double baseHoverY = Math.max(this.targetPlayer.posY + this.orbitHeightOffset, EuropaLostMode.SEA_LEVEL + 10.0D);
		double ty = baseHoverY + Math.sin(this.patrolAngle * 2.0D + (this.getEntityId() & 15)) * 1.8D;

		setFlightFlag(2, ((this.ticksExisted + this.getEntityId() * 11) % 64) > 40);
		steerFlyToward(tx, ty, tz, 0.34D * MOBILITY_MULT, 0.18D * MOBILITY_MULT);
		applyFlockSeparation(phaseSlot);
	}

	/**
	 * 1×1 单格缺口精确对中辅助：当高速飞行蹭到 1×1 墙洞边缘时，
	 * 自动将机身向当前空气格的中心对齐，保证 0.72×0.72 碰撞箱顺滑穿过单格缺口不卡框。
	 */
	private void nudgeThroughSingleBlockGap(double tx, double ty, double tz) {
		if(!this.isCollidedHorizontally && !this.isCollidedVertically) return;
		double dx = tx - this.posX;
		double dy = ty - this.posY;
		double dz = tz - this.posZ;
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if(len < 0.1D) return;
		int nx = MathHelper.floor_double(this.posX + (dx / len) * 0.9D);
		int ny = MathHelper.floor_double(this.posY + 0.36D + (dy / len) * 0.9D);
		int nz = MathHelper.floor_double(this.posZ + (dz / len) * 0.9D);
		if(this.worldObj.isAirBlock(nx, ny, nz)) {
			this.motionX += ((nx + 0.5D) - this.posX) * 0.24D;
			this.motionY += ((ny + 0.15D) - this.posY) * 0.24D;
			this.motionZ += ((nz + 0.5D) - this.posZ) * 0.24D;
		}
	}

	@SuppressWarnings("unchecked")
	private void applyFlockSeparation(int phaseSlot) {
		if((phaseSlot & 7) != 0) return;
		List<EntityCorroShrike> peers = this.worldObj.getEntitiesWithinAABB(
				EntityCorroShrike.class, this.boundingBox.expand(2.6D, 2.0D, 2.6D));
		if(peers == null || peers.size() <= 1) return;
		int checked = 0;
		for(int i = 0; i < peers.size() && checked < 8; i++) {
			EntityCorroShrike p = peers.get(i);
			if(p == this || !p.isEntityAlive()) continue;
			checked++;
			double dx = this.posX - p.posX;
			double dy = this.posY - p.posY;
			double dz = this.posZ - p.posZ;
			double dSq = dx * dx + dy * dy + dz * dz;
			if(dSq > 0.001D && dSq < 4.5D) {
				double inv = 0.075D / Math.sqrt(dSq);
				this.motionX += dx * inv;
				this.motionY += dy * inv;
				this.motionZ += dz * inv;
			}
		}
	}

	@Override
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		if(com.makentmgreatagain.init.ModItems.acid_black_feather != null) {
			int feathers = 1 + this.rand.nextInt(2 + Math.max(0, lootingModifier));
			this.dropItem(com.makentmgreatagain.init.ModItems.acid_black_feather, feathers);
		}
		if(com.makentmgreatagain.init.ModItems.corro_crow_beak != null) {
			if(this.rand.nextInt(100) < (60 + Math.max(0, lootingModifier) * 15)) {
				this.dropItem(com.makentmgreatagain.init.ModItems.corro_crow_beak, 1);
			}
		}
	}

	@Override
	protected String getLivingSound() {
		return "mob.bat.idle";
	}

	@Override
	protected String getHurtSound() {
		return "mob.bat.hurt";
	}

	@Override
	protected String getDeathSound() {
		return "mob.bat.death";
	}

	@Override
	protected float getSoundPitch() {
		return 0.65F + this.rand.nextFloat() * 0.18F;
	}
}
