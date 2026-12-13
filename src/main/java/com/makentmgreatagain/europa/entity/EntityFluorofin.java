package com.makentmgreatagain.europa.entity;

import java.util.List;

import com.makentmgreatagain.europa.EntityAcidHoverboat;
import com.makentmgreatagain.europa.EuropaLostMode;

import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * 「氟膜灯鳉」(Fluorofin)：
 * <ul>
 *   <li>生态位：浅海表层与酸蚀巨拱石林的常见群居小鱼，通体半透明全氟抗酸膜 + 荧光青绿/硫黄鳍纹 + 硅晶脊骨；</li>
 *   <li>行为：温顺群居（Boid 鱼群协同游动），会被水下光源温和吸引；遇玩家贴近、气垫船引擎或裂渊硝鳗掠食时高速齐刷刷四散，紧急时可短暂跃出酸海面滑翔。</li>
 * </ul>
 */
public class EntityFluorofin extends EntityEuropaFish {

	private int fleeTimer;
	private double fleeOriginX;
	private double fleeOriginY;
	private double fleeOriginZ;
	private int breachCooldown;

	public EntityFluorofin(World world) {
		super(world);
		this.setSize(0.55F, 0.40F);
		this.experienceValue = 2;
	}

	@Override
	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(8.0D);
		this.getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.28D);
	}

	@Override
	protected double getCruiseSpeed() {
		return 0.13D;
	}

	@Override
	protected double getBurstSpeed() {
		return 0.30D;
	}

	@Override
	protected int getPreferredMinY() {
		return 46;
	}

	@Override
	protected int getPreferredMaxY() {
		return EuropaLostMode.SEA_LEVEL - 2;
	}

	@Override
	protected double getTurnResponsiveness() {
		return 0.24D;
	}

	@Override
	protected float getBaseTailFrequency() {
		return 0.36F;
	}

	@Override
	protected boolean allowSurfaceBreach() {
		return this.fleeTimer > 20 && this.breachCooldown <= 0;
	}

	/** 检查周边 3 格海面是否全为开阔酸海，防止受惊跃水时跳上陆地、冰川或基地栈桥搁浅窒息。 */
	private boolean hasOpenSurfaceForBreach(int bx, int bz) {
		int surfY = EuropaLostMode.SEA_LEVEL - 1;
		for(int dx = -3; dx <= 3; dx += 3) {
			for(int dz = -3; dz <= 3; dz += 3) {
				if(!isAcidSeawater(this.worldObj.getBlock(bx + dx, surfY, bz + dz))) {
					return false;
				}
			}
		}
		return true;
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount) {
		boolean hit = super.attackEntityFrom(source, amount);
		if(hit && !this.worldObj.isRemote) {
			Entity attacker = source != null ? source.getEntity() : null;
			triggerSchoolFlee(
					attacker != null ? attacker.posX : this.posX,
					attacker != null ? attacker.posY : this.posY,
					attacker != null ? attacker.posZ : this.posZ,
					75);
		}
		return hit;
	}

	/** 受惊时带动周围 8 格内的同群氟膜灯鳉一起惊散。 */
	@SuppressWarnings("unchecked")
	private void triggerSchoolFlee(double dangerX, double dangerY, double dangerZ, int ticks) {
		boolean alreadyFleeing = this.fleeTimer >= ticks - 10;
		this.fleeTimer = Math.max(this.fleeTimer, ticks);
		this.fleeOriginX = dangerX;
		this.fleeOriginY = dangerY;
		this.fleeOriginZ = dangerZ;
		if(alreadyFleeing) return;

		List<EntityFluorofin> school = this.worldObj.getEntitiesWithinAABB(
				EntityFluorofin.class, this.boundingBox.expand(8.0D, 4.0D, 8.0D));
		if(school != null) {
			for(int i = 0; i < school.size(); i++) {
				EntityFluorofin peer = school.get(i);
				if(peer == this || !peer.isEntityAlive()) continue;
				if(peer.fleeTimer < ticks - 15) {
					peer.fleeTimer = ticks - 10;
					peer.fleeOriginX = dangerX;
					peer.fleeOriginY = dangerY;
					peer.fleeOriginZ = dangerZ;
				}
			}
		}
	}

	@Override
	@SuppressWarnings("unchecked")
	protected double updateAquaticBehavior() {
		if(this.breachCooldown > 0) this.breachCooldown--;

		int slot = this.ticksExisted + this.getEntityId();

		// 1. 合并单次错峰实体扫描（每 10 tick 一次）：同时完成威胁检测与 Boid 鱼群协同，大幅降低 AABB 扫描开销
		if((slot % 10) == 0) {
			List<Entity> nearby = this.worldObj.getEntitiesWithinAABBExcludingEntity(
					this, this.boundingBox.expand(9.0D, 4.5D, 9.0D));
			if(nearby != null && !nearby.isEmpty()) {
				double cx = 0.0D, cy = 0.0D, cz = 0.0D;
				double ax = 0.0D, ay = 0.0D, az = 0.0D;
				double sx = 0.0D, sy = 0.0D, sz = 0.0D;
				int peerCount = 0;

				for(int i = 0; i < nearby.size(); i++) {
					Entity e = nearby.get(i);
					if(e instanceof EntityNitrosylEel) {
						triggerSchoolFlee(e.posX, e.posY, e.posZ, 65);
						break;
					}
					if(e instanceof EntityAcidHoverboat && this.getDistanceSqToEntity(e) < 81.0D) {
						triggerSchoolFlee(e.posX, e.posY, e.posZ, 50);
						break;
					}
					if(e instanceof EntityPlayer) {
						EntityPlayer p = (EntityPlayer) e;
						if(!p.capabilities.isCreativeMode && !p.isSneaking() && this.getDistanceSqToEntity(p) < 28.0D) {
							triggerSchoolFlee(p.posX, p.posY, p.posZ, 45);
							break;
						}
					}
					if(this.fleeTimer <= 0 && e instanceof EntityFluorofin && e.isEntityAlive()) {
						EntityFluorofin peer = (EntityFluorofin) e;
						peerCount++;
						cx += peer.posX;
						cy += peer.posY;
						cz += peer.posZ;
						ax += peer.swimDirX;
						ay += peer.swimDirY;
						az += peer.swimDirZ;
						double distSq = this.getDistanceSqToEntity(peer);
						if(distSq > 0.001D && distSq < 1.8D) {
							double inv = 1.0D / Math.sqrt(distSq);
							sx += (this.posX - peer.posX) * inv;
							sy += (this.posY - peer.posY) * inv;
							sz += (this.posZ - peer.posZ) * inv;
						}
					}
				}
				if(this.fleeTimer <= 0 && peerCount > 0) {
					steerToward(cx / peerCount, cy / peerCount, cz / peerCount, 0.24D);
					this.swimDirX += (ax / peerCount) * 0.30D + sx * 0.32D;
					this.swimDirY += (ay / peerCount) * 0.18D + sy * 0.24D;
					this.swimDirZ += (az / peerCount) * 0.30D + sz * 0.32D;
				}
			}
		}

		// 2. 惊散逃窜模式（偶尔近海面跃水滑翔）
		if(this.fleeTimer > 0) {
			this.fleeTimer--;
			setStateFlag(1, true);
			steerAwayFrom(this.fleeOriginX, this.fleeOriginY, this.fleeOriginZ, 0.85D);

			if(this.breachCooldown <= 0 && this.posY >= EuropaLostMode.SEA_LEVEL - 2.2D && this.rand.nextInt(45) == 0) {
				int bx = MathHelper.floor_double(this.posX);
				int bz = MathHelper.floor_double(this.posZ);
				if(this.worldObj.isAirBlock(bx, MathHelper.floor_double(this.posY + 1.5D), bz)
						&& hasOpenSurfaceForBreach(bx, bz)) {
					this.motionY = 0.42D;
					this.motionX = this.swimDirX * 0.42D;
					this.motionZ = this.swimDirZ * 0.42D;
					this.breachCooldown = 140;
					this.worldObj.playSoundAtEntity(this, "liquid.splash", 0.35F, 1.55F);
				}
			}
			return getBurstSpeed();
		}

		setStateFlag(1, false);
		tickRandomCruise(28, 70, 0.45D);

		// 3. 水下趋光性（每 60 tick 轻量抽样 4 点）
		if((slot % 60) == 0) {
			int bx = MathHelper.floor_double(this.posX);
			int by = MathHelper.floor_double(this.posY);
			int bz = MathHelper.floor_double(this.posZ);
			int bestLight = 7;
			int lx = bx, ly = by, lz = bz;
			for(int k = 0; k < 4; k++) {
				int rx = bx + this.rand.nextInt(15) - 7;
				int ry = by + this.rand.nextInt(7) - 3;
				int rz = bz + this.rand.nextInt(15) - 7;
				if(ry < 5 || ry > 250) continue;
				int lv = this.worldObj.getBlock(rx, ry, rz).getLightValue(this.worldObj, rx, ry, rz);
				if(lv > bestLight) {
					bestLight = lv;
					lx = rx;
					ly = ry;
					lz = rz;
				}
			}
			if(bestLight > 7) {
				steerToward(lx + 0.5D, ly + 0.5D, lz + 0.5D, 0.42D);
			}
		}

		return getCruiseSpeed();
	}

	@Override
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		if(!wasRecentlyHit) return;
		if(com.makentmgreatagain.init.ModItems.acid_fish_raw != null) {
			int fishCount = 1 + this.rand.nextInt(2 + Math.max(0, lootingModifier));
			this.dropItem(this.isBurning() && com.makentmgreatagain.init.ModItems.acid_fish_cooked != null
					? com.makentmgreatagain.init.ModItems.acid_fish_cooked
					: com.makentmgreatagain.init.ModItems.acid_fish_raw, fishCount);
		}
		if(com.makentmgreatagain.init.ModItems.acid_fish_membrane != null) {
			int memCount = 1 + (lootingModifier > 0 ? this.rand.nextInt(lootingModifier + 1) : 0);
			this.dropItem(com.makentmgreatagain.init.ModItems.acid_fish_membrane, memCount);
		}
	}
}
