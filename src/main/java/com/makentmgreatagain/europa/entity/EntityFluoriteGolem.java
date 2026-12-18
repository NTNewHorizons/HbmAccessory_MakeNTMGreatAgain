package com.makentmgreatagain.europa.entity;

import java.util.List;

import com.makentmgreatagain.init.ModItems;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackOnCollide;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * 欧罗巴原生晶体构装生命 —— 「氟晶石魔」(Fluorite Monolith Golem)：
 * <ul>
 *   <li>体型：<b>1.8 格宽 × 2.6 格高</b>，中央青绿荧光氟酸晶核牵引 4 块悬浮石灰钙板与尖锐立方萤石棱柱；</li>
 *   <li>伪装伏击：常态处于 {@link #STATE_DORMANT}，收拢石板伪装成天然富萤石-石灰矿柱；
 *       当非创造玩家接近 8 格内或受到攻击时轰然解体浮起进入 {@link #STATE_AWAKE} 战斗态；</li>
 *   <li>攻防机制：旋转钙板削减 45% 远程投射物伤害，而<b>镐类工具造成 1.5 倍破甲伤害</b>；
 *       远程连续发射高能氟晶棱刺，近身发动震地晶柱冲击波；</li>
 *   <li>定位：大量萤石（氟石）与钙粉的核心原生来源。</li>
 * </ul>
 */
public class EntityFluoriteGolem extends EntityMob implements IVomitResistant {

	public static final byte STATE_DORMANT   = 0;
	public static final byte STATE_AWAKENING = 1;
	public static final byte STATE_AWAKE     = 2;

	private static final int DW_STATE        = 16; // 0=伪装休眠矿柱, 1=解体苏醒中, 2=浮空战斗态
	private static final int DW_AWAKEN_PROG  = 17; // 0..20 苏醒展开进度
	private static final int DW_CHARGE_TICKS = 18; // 0..16 晶核充能发射倒计时
	private static final int DW_SLAM_TICKS   = 19; // 0..16 震地冲击动画倒计时

	private int awakenTimer = 0;
	private int idleSleepTicks = 0;
	private int shardCooldown = 45;
	private int shardChargeTicks = 0;
	private int slamCooldown = 70;
	private int slamAnimTicks = 0;

	public EntityFluoriteGolem(World world) {
		super(world);
		this.setSize(1.05F, 2.05F);
		this.stepHeight = 1.5F;
		this.isImmuneToFire = true;
		this.experienceValue = 22;

		this.tasks.addTask(1, new EntityAIAttackOnCollide(this, EntityPlayer.class, 1.0D, false));
		this.tasks.addTask(2, new EntityAIAttackOnCollide(this, EntityLivingBase.class, 1.0D, false));
		this.tasks.addTask(3, new EntityAIWander(this, 0.60D));
		this.tasks.addTask(4, new EntityAIWatchClosest(this, EntityPlayer.class, 12.0F));
		this.tasks.addTask(5, new EntityAILookIdle(this));

		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true));
		this.targetTasks.addTask(2, new EntityAINearestAttackableTarget(this, EntityPlayer.class, 0, true));
	}

	@Override
	protected boolean isAIEnabled() {
		return true;
	}

	@Override
	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(110.0D);
		this.getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.24D);
		this.getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(10.0D);
		this.getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(28.0D);
		this.getEntityAttribute(SharedMonsterAttributes.knockbackResistance).setBaseValue(0.85D);
	}

	@Override
	protected void entityInit() {
		super.entityInit();
		this.dataWatcher.addObject(DW_STATE, Byte.valueOf(STATE_DORMANT));
		this.dataWatcher.addObject(DW_AWAKEN_PROG, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_CHARGE_TICKS, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_SLAM_TICKS, Byte.valueOf((byte) 0));
	}

	public byte getGolemState() {
		return this.dataWatcher.getWatchableObjectByte(DW_STATE);
	}

	public boolean isDormant() {
		return getGolemState() == STATE_DORMANT;
	}

	public boolean isAwake() {
		return getGolemState() == STATE_AWAKE;
	}

	public int getAwakenProgress() {
		return this.dataWatcher.getWatchableObjectByte(DW_AWAKEN_PROG) & 0xFF;
	}

	public int getChargeTicks() {
		return this.dataWatcher.getWatchableObjectByte(DW_CHARGE_TICKS) & 0xFF;
	}

	public int getSlamTicks() {
		return this.dataWatcher.getWatchableObjectByte(DW_SLAM_TICKS) & 0xFF;
	}

	public void triggerAwaken(EntityLivingBase triggerTarget) {
		if(this.worldObj.isRemote) return;
		if(getGolemState() == STATE_DORMANT) {
			this.dataWatcher.updateObject(DW_STATE, Byte.valueOf(STATE_AWAKENING));
			this.awakenTimer = 0;
			this.idleSleepTicks = 0;
			this.worldObj.playSoundAtEntity(this, "mob.irongolem.hit", 1.3F, 0.55F);
			this.worldObj.playSoundAtEntity(this, "dig.stone", 1.2F, 0.65F);
		}
		if(triggerTarget != null && triggerTarget.isEntityAlive()) {
			if(!(triggerTarget instanceof EntityPlayer && ((EntityPlayer) triggerTarget).capabilities.isCreativeMode)) {
				this.setAttackTarget(triggerTarget);
			}
		}
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	protected void fall(float distance) {
		// 悬浮矿物构装体免疫摔落伤害
	}

	@Override
	public boolean isPotionApplicable(PotionEffect effect) {
		if(effect != null) {
			int id = effect.getPotionID();
			if(id == Potion.poison.id || id == Potion.wither.id) return false;
		}
		return super.isPotionApplicable(effect);
	}

	@Override
	protected boolean canDespawn() {
		return !this.hasCustomNameTag();
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount) {
		if(source == null) return super.attackEntityFrom(source, amount);
		if(source == DamageSource.drown || source == DamageSource.fall || source == DamageSource.inFire || source == DamageSource.onFire) {
			return false;
		}

		// 受到任何攻击立即苏醒
		Entity attacker = source.getEntity();
		if(!this.worldObj.isRemote && isDormant()) {
			triggerAwaken(attacker instanceof EntityLivingBase ? (EntityLivingBase) attacker : null);
		}

		float adjusted = amount;
		// 旋转石灰钙板格挡 45% 远程投射物伤害
		if(source.isProjectile() && isAwake()) {
			adjusted *= 0.55F;
			if(!this.worldObj.isRemote) {
				this.worldObj.playSoundAtEntity(this, "random.anvil_land", 0.45F, 1.55F);
			}
		}
		// 镐类工具对矿物晶甲造成 1.5x 破甲伤害
		if(attacker instanceof EntityLivingBase) {
			ItemStack held = ((EntityLivingBase) attacker).getHeldItem();
			if(held != null && held.getItem() instanceof ItemPickaxe) {
				adjusted *= 1.5F;
				if(!this.worldObj.isRemote) {
					this.worldObj.playSoundAtEntity(this, "dig.glass", 0.85F, 0.9F + this.rand.nextFloat() * 0.2F);
				}
			}
		}
		return super.attackEntityFrom(source, adjusted);
	}

	@Override
	public void onLivingUpdate() {
		if(!this.isEntityAlive() || this.deathTime > 0) {
			super.onLivingUpdate();
			if(!this.worldObj.isRemote) {
				this.setAttackTarget(null);
				this.slamAnimTicks = 0;
				this.shardChargeTicks = 0;
			}
			return;
		}

		byte st = getGolemState();

		// 休眠伪装态：彻底锁死移动与寻路，像天然萤石-石灰矿柱一样静立
		if(st == STATE_DORMANT) {
			this.motionX = 0.0D;
			this.motionZ = 0.0D;
			if(!this.worldObj.isRemote) {
				this.getNavigator().clearPathEntity();
				this.setAttackTarget(null);
				// 每 10 tick 检查是否有生存玩家靠近 8 格内
				if((this.ticksExisted % 10) == 0) {
					EntityPlayer nearest = this.worldObj.getClosestVulnerablePlayerToEntity(this, 8.0D);
					if(nearest != null && nearest.isEntityAlive() && !nearest.capabilities.isCreativeMode) {
						triggerAwaken(nearest);
					}
				}
			}
			super.onLivingUpdate();
			this.motionX = 0.0D;
			this.motionZ = 0.0D;
			return;
		}

		// 苏醒展开过渡态（20 tick = 1 秒解体浮空动画）
		if(st == STATE_AWAKENING) {
			this.motionX = 0.0D;
			this.motionZ = 0.0D;
			if(!this.worldObj.isRemote) {
				this.getNavigator().clearPathEntity();
				this.awakenTimer++;
				int prog = MathHelper.clamp_int(this.awakenTimer, 0, 20);
				this.dataWatcher.updateObject(DW_AWAKEN_PROG, Byte.valueOf((byte) prog));
				if(this.awakenTimer >= 20) {
					this.dataWatcher.updateObject(DW_STATE, Byte.valueOf(STATE_AWAKE));
					this.worldObj.playSoundAtEntity(this, "mob.irongolem.throw", 1.15F, 0.65F);
				}
			} else if((this.ticksExisted % 2) == 0) {
				this.worldObj.spawnParticle("happyVillager",
						this.posX + (this.rand.nextDouble() - 0.5D) * 1.4D,
						this.posY + 0.5D + this.rand.nextDouble() * 1.8D,
						this.posZ + (this.rand.nextDouble() - 0.5D) * 1.4D,
						0.0D, 0.06D, 0.0D);
			}
			super.onLivingUpdate();
			return;
		}

		// 战斗活跃态
		super.onLivingUpdate();

		if(!this.worldObj.isRemote) {
			if(this.shardCooldown > 0) this.shardCooldown--;
			if(this.slamCooldown > 0) this.slamCooldown--;
			if(this.slamAnimTicks > 0) {
				this.slamAnimTicks--;
				this.dataWatcher.updateObject(DW_SLAM_TICKS, Byte.valueOf((byte) this.slamAnimTicks));
				if(this.slamAnimTicks == 6) {
					performGroundCrystalSlam();
				}
			}

			EntityLivingBase target = this.getAttackTarget();
			if(target != null && (target instanceof EntityBoneSpider || target instanceof EntityFluoriteGolem
					|| target instanceof EntitySilicaWheel || target instanceof EntityAcidPitcher
					|| target instanceof EntityEuropaFish || !target.isEntityAlive())) {
				this.setAttackTarget(null);
				target = null;
			}

			if(target != null) {
				this.idleSleepTicks = 0;
				tickCombatSkills(target);
			} else {
				if(this.shardChargeTicks > 0) {
					this.shardChargeTicks = 0;
					this.dataWatcher.updateObject(DW_CHARGE_TICKS, Byte.valueOf((byte) 0));
				}
				// 脱战 20 秒且周围 14 格无玩家 → 自动重新合拢为休眠矿柱
				this.idleSleepTicks++;
				if(this.idleSleepTicks > 400 && (this.ticksExisted % 20 == 0)) {
					EntityPlayer near = this.worldObj.getClosestVulnerablePlayerToEntity(this, 14.0D);
					if(near == null) {
						this.dataWatcher.updateObject(DW_STATE, Byte.valueOf(STATE_DORMANT));
						this.dataWatcher.updateObject(DW_AWAKEN_PROG, Byte.valueOf((byte) 0));
						this.idleSleepTicks = 0;
						this.worldObj.playSoundAtEntity(this, "dig.stone", 0.9F, 0.7F);
					}
				}
			}
		} else {
			// 客户端活跃晶核浮游粒子
			if((this.ticksExisted % 6) == 0) {
				this.worldObj.spawnParticle("happyVillager",
						this.posX + (this.rand.nextDouble() - 0.5D) * 1.1D,
						this.posY + 1.1D + this.rand.nextDouble() * 1.0D,
						this.posZ + (this.rand.nextDouble() - 0.5D) * 1.1D,
						0.0D, 0.02D, 0.0D);
			}
			// 震地冲击晶簇环特效
			if(getSlamTicks() == 6) {
				for(int i = 0; i < 20; i++) {
					double ang = (i / 20.0D) * Math.PI * 2.0D;
					double r = 2.0D + this.rand.nextDouble() * 2.8D;
					this.worldObj.spawnParticle("happyVillager",
							this.posX + Math.cos(ang) * r,
							this.posY + 0.35D,
							this.posZ + Math.sin(ang) * r,
							Math.cos(ang) * 0.15D, 0.25D, Math.sin(ang) * 0.15D);
					this.worldObj.spawnParticle("largesmoke",
							this.posX + Math.cos(ang) * r * 0.8D,
							this.posY + 0.2D,
							this.posZ + Math.sin(ang) * r * 0.8D,
							0.0D, 0.05D, 0.0D);
				}
			}
		}
	}

	private void tickCombatSkills(EntityLivingBase target) {
		double distSq = this.getDistanceSqToEntity(target);

		// 1. 正在蓄力发射氟晶棱刺
		if(this.shardChargeTicks > 0) {
			this.shardChargeTicks--;
			this.dataWatcher.updateObject(DW_CHARGE_TICKS, Byte.valueOf((byte) Math.min(16, this.shardChargeTicks)));
			this.faceEntity(target, 25.0F, 25.0F);
			this.motionX *= 0.7D;
			this.motionZ *= 0.7D;
			if(this.shardChargeTicks == 6 || this.shardChargeTicks == 1) {
				fireFluoriteShard(target);
			}
			return;
		}

		// 2. 近距离（<= 5.5 格）蓄力震地萤石冲击波
		if(this.slamCooldown <= 0 && this.slamAnimTicks <= 0 && distSq <= 30.25D) {
			this.slamAnimTicks = 16;
			this.dataWatcher.updateObject(DW_SLAM_TICKS, Byte.valueOf((byte) 16));
			this.slamCooldown = 95;
			this.motionY = Math.max(this.motionY, 0.30D);
			this.worldObj.playSoundAtEntity(this, "mob.irongolem.throw", 1.1F, 0.52F);
			return;
		}

		// 3. 中远程（6.5 ~ 25 格）连发 2 枚高能氟晶棱刺
		if(this.shardCooldown <= 0 && distSq >= 42.25D && distSq <= 625.0D && this.canEntityBeSeen(target)) {
			this.shardChargeTicks = 14;
			this.dataWatcher.updateObject(DW_CHARGE_TICKS, Byte.valueOf((byte) 14));
			this.shardCooldown = 72;
			this.worldObj.playSoundAtEntity(this, "random.orb", 0.9F, 0.55F);
		}
	}

	private void fireFluoriteShard(EntityLivingBase target) {
		EntityEuropaSpike shard = new EntityEuropaSpike(
				this.worldObj, this, EntityEuropaSpike.TYPE_FLUORITE_SHARD, 7.5F);
		double dx = target.posX - this.posX;
		double dz = target.posZ - this.posZ;
		double h = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
		shard.setPosition(
				this.posX + (dx / h) * 0.75D,
				this.posY + 1.25D,
				this.posZ + (dz / h) * 0.75D);
		shard.launchToward(target.posX, target.boundingBox.minY + target.height * 0.55D, target.posZ, 1.65F, 1.5F);
		this.worldObj.spawnEntityInWorld(shard);
		this.worldObj.playSoundAtEntity(this, "random.glass", 1.0F, 1.35F + this.rand.nextFloat() * 0.2F);
	}

	@SuppressWarnings("unchecked")
	private void performGroundCrystalSlam() {
		this.worldObj.playSoundAtEntity(this, "random.explode", 0.95F, 0.72F);
		this.worldObj.playSoundAtEntity(this, "dig.glass", 1.15F, 0.75F);

		List<EntityLivingBase> list = this.worldObj.getEntitiesWithinAABB(
				EntityLivingBase.class, this.boundingBox.expand(4.4D, 2.2D, 4.4D));
		if(list == null) return;
		for(int i = 0; i < list.size(); i++) {
			EntityLivingBase v = list.get(i);
			if(v == null || v == this || !v.isEntityAlive()) continue;
			if(v instanceof EntityFluoriteGolem || v instanceof EntityBoneSpider
					|| v instanceof EntitySilicaWheel || v instanceof EntityAcidPitcher
					|| v instanceof EntityEuropaFish) continue;
			if(v instanceof EntityPlayer && ((EntityPlayer) v).capabilities.isCreativeMode) continue;

			double dSq = this.getDistanceSqToEntity(v);
			if(dSq > 28.0D) continue;
			v.attackEntityFrom(DamageSource.causeMobDamage(this), 9.0F);
			double kx = v.posX - this.posX;
			double kz = v.posZ - this.posZ;
			double kl = Math.sqrt(kx * kx + kz * kz);
			if(kl > 0.05D) {
				v.motionX += (kx / kl) * 0.55D;
				v.motionZ += (kz / kl) * 0.55D;
			}
			v.motionY = Math.max(v.motionY, 0.48D);
		}
	}

	@Override
	public boolean attackEntityAsMob(Entity target) {
		if(!isAwake()) return false;
		boolean hit = super.attackEntityAsMob(target);
		if(hit) {
			this.worldObj.playSoundAtEntity(this, "mob.irongolem.throw", 1.0F, 0.75F);
			target.motionY += 0.35D;
		}
		return hit;
	}

	@Override
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		int loot = Math.max(0, lootingModifier);
		if(ModItems.fluor_calcium_crust != null) {
			int crusts = 2 + this.rand.nextInt(3) + (loot > 0 ? this.rand.nextInt(loot + 1) : 0);
			this.dropItem(ModItems.fluor_calcium_crust, crusts);
		}
		if(com.hbm.items.ModItems.fluorite != null) {
			int fluorites = 3 + this.rand.nextInt(3) + (loot > 0 ? this.rand.nextInt(loot + 1) : 0);
			this.dropItem(com.hbm.items.ModItems.fluorite, fluorites);
		}
		if(com.hbm.items.ModItems.powder_calcium != null) {
			int calciums = 2 + this.rand.nextInt(3) + (loot > 0 ? this.rand.nextInt(loot + 1) : 0);
			this.dropItem(com.hbm.items.ModItems.powder_calcium, calciums);
		}
	}

	@Override
	protected String getLivingSound() {
		return isDormant() ? null : "mob.irongolem.walk";
	}

	@Override
	protected String getHurtSound() {
		return "mob.irongolem.hit";
	}

	@Override
	protected String getDeathSound() {
		return "mob.irongolem.death";
	}

	@Override
	protected void func_145780_a(int x, int y, int z, Block block) {
		if(isAwake()) {
			this.playSound("mob.irongolem.walk", 0.55F, 0.65F);
		}
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound nbt) {
		super.writeEntityToNBT(nbt);
		nbt.setByte("GolemState", getGolemState());
	}

	@Override
	public void readEntityFromNBT(NBTTagCompound nbt) {
		super.readEntityFromNBT(nbt);
		byte st = nbt.getByte("GolemState");
		if(st == STATE_AWAKE) {
			this.dataWatcher.updateObject(DW_STATE, Byte.valueOf(STATE_AWAKE));
			this.dataWatcher.updateObject(DW_AWAKEN_PROG, Byte.valueOf((byte) 20));
		} else {
			this.dataWatcher.updateObject(DW_STATE, Byte.valueOf(STATE_DORMANT));
			this.dataWatcher.updateObject(DW_AWAKEN_PROG, Byte.valueOf((byte) 0));
		}
	}
}
