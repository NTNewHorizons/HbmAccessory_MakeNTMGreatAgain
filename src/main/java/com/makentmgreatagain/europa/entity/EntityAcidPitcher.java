package com.makentmgreatagain.europa.entity;

import java.util.List;

import com.hbm.handler.pollution.PollutionHandler;
import com.hbm.handler.pollution.PollutionHandler.PollutionType;
import com.hbm.inventory.fluid.Fluids;
import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.init.ModItems;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * 欧罗巴活体捕食植物 —— 「蚀雾捕酸笼」(110 HP，3×3 碰撞体积)：
 * <ul>
 *   <li>扎根不动且永久锁死朝向；</li>
 *   <li><b>野生态</b>：吞包 2.65 格内靠近的玩家，击杀必掉 1× 捕酸孢芽；</li>
 *   <li><b>家养认主态</b>：除玩家攻击外完全免疫死亡；不吞玩家、石魔、骨棘酸蛛、硅晶球与酸海鸥；
 *       10 格外弹出高拱越唇粘液长舌拖拽吞食酸鸦（多株互不抢锁同一目标）；
 *       消化敌人产生的工业化肥存入体内，右键直接领取；Shift+右键显示主人。</li>
 * </ul>
 */
public class EntityAcidPitcher extends EntityMob implements IVomitResistant {

	public static final byte STATE_IDLE   = 0;
	public static final byte STATE_SNAP   = 1;
	public static final byte STATE_ENGULF = 2;
	public static final byte STATE_SPIT   = 3;
	public static final byte STATE_TONGUE = 4;

	public static final DamageSource DMG_ACID_PITCHER = new DamageSource("mnga.acid_pitcher");

	private static final int DW_STATE       = 16;
	private static final int DW_ACID_LEVEL  = 17; // 0..100
	private static final int DW_TRAPPED_ID  = 18; // 被吞/舌捕目标 entityId，-1 为空
	private static final int DW_FLAGS       = 19; // bit 0 = TAMED
	private static final int DW_TONGUE_TICK = 20; // 0..14
	private static final int DW_FERTILIZER  = 21; // 体内储存的工业化肥 0..64

	private static final byte FLAG_TAMED = 1;

	private static final double WILD_GRAB_RANGE = 2.65D;
	private static final double TAMED_CLOSE_RANGE = 3.15D;
	private static final double TONGUE_CROW_RANGE = 11.5D;
	private static final int TONGUE_SHOOT_TICKS = 5;
	private static final int TONGUE_TOTAL_TICKS = 13;
	private static final int MAX_ENGULF_TICKS = 120;
	private static final float ESCAPE_DAMAGE_THRESH = 18.0F;
	private static final int MAX_STORED_FERTILIZER = 64;

	// ---- 服务端状态 ----
	private int stateTicks = 0;
	private int grabCooldown = 30;
	private float engulfDamageTaken = 0.0F;
	private int acidCharge = 35;
	private int storedFertilizer = 0;
	private int trappedEntityId = -1;
	private float spitDirX = 0.0F;
	private float spitDirZ = 1.0F;
	private float lockedYaw = 0.0F;
	private boolean yawInitialized = false;
	private String ownerName = "";
	private double tongueStartX = 0.0D;
	private double tongueStartY = 0.0D;
	private double tongueStartZ = 0.0D;

	// ---- 客户端平滑插值动画状态 ----
	public float lidOpen = 0.42F;
	public float prevLidOpen = 0.42F;
	public float bellyBulge = 0.0F;
	public float prevBellyBulge = 0.0F;
	public float swayPhase = 0.0F;
	public float prevSwayPhase = 0.0F;
	public float recoilBlend = 0.0F;
	public float prevRecoilBlend = 0.0F;

	public EntityAcidPitcher(World world) {
		super(world);
		this.setSize(3.0F, 3.0F);
		this.experienceValue = 22;
		this.isImmuneToFire = false;
		if(world != null) {
			this.swayPhase = world.rand.nextFloat() * 6.283F;
			this.prevSwayPhase = this.swayPhase;
		}
	}

	@Override
	protected boolean isAIEnabled() {
		return false;
	}

	@Override
	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(110.0D);
		this.getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.0D);
		this.getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(4.0D);
		this.getEntityAttribute(SharedMonsterAttributes.knockbackResistance).setBaseValue(1.0D);
	}

	@Override
	protected void entityInit() {
		super.entityInit();
		this.dataWatcher.addObject(DW_STATE, Byte.valueOf(STATE_IDLE));
		this.dataWatcher.addObject(DW_ACID_LEVEL, Byte.valueOf((byte) 35));
		this.dataWatcher.addObject(DW_TRAPPED_ID, Integer.valueOf(-1));
		this.dataWatcher.addObject(DW_FLAGS, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_TONGUE_TICK, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_FERTILIZER, Byte.valueOf((byte) 0));
	}

	public byte getPitcherState() {
		return this.dataWatcher.getWatchableObjectByte(DW_STATE);
	}

	private void setPitcherState(byte st) {
		if(getPitcherState() != st) {
			this.dataWatcher.updateObject(DW_STATE, Byte.valueOf(st));
		}
		this.stateTicks = 0;
		if(st != STATE_TONGUE) {
			setTongueTick(0);
		}
	}

	public int getAcidLevel() {
		return this.dataWatcher.getWatchableObjectByte(DW_ACID_LEVEL) & 0xFF;
	}

	private void setAcidLevel(int lv) {
		int clamped = MathHelper.clamp_int(lv, 0, 100);
		this.acidCharge = clamped;
		if(getAcidLevel() != clamped) {
			this.dataWatcher.updateObject(DW_ACID_LEVEL, Byte.valueOf((byte) clamped));
		}
	}

	public int getStoredFertilizer() {
		return this.dataWatcher.getWatchableObjectByte(DW_FERTILIZER) & 0xFF;
	}

	private void setStoredFertilizer(int count) {
		int clamped = MathHelper.clamp_int(count, 0, MAX_STORED_FERTILIZER);
		this.storedFertilizer = clamped;
		if(getStoredFertilizer() != clamped) {
			this.dataWatcher.updateObject(DW_FERTILIZER, Byte.valueOf((byte) clamped));
		}
	}

	public int getTrappedEntityId() {
		return this.dataWatcher.getWatchableObjectInt(DW_TRAPPED_ID);
	}

	private void setTrappedEntityId(int id) {
		this.trappedEntityId = id;
		if(getTrappedEntityId() != id) {
			this.dataWatcher.updateObject(DW_TRAPPED_ID, Integer.valueOf(id));
		}
	}

	public boolean isTamed() {
		return (this.dataWatcher.getWatchableObjectByte(DW_FLAGS) & FLAG_TAMED) != 0;
	}

	public void setTamed(boolean tamed) {
		byte cur = this.dataWatcher.getWatchableObjectByte(DW_FLAGS);
		byte next = tamed ? (byte) (cur | FLAG_TAMED) : (byte) (cur & ~FLAG_TAMED);
		if(next != cur) {
			this.dataWatcher.updateObject(DW_FLAGS, Byte.valueOf(next));
		}
		this.isImmuneToFire = tamed;
	}

	public void setOwnerName(String name) {
		this.ownerName = name != null ? name : "";
	}

	public String getOwnerName() {
		return this.ownerName;
	}

	public int getTongueTick() {
		return this.dataWatcher.getWatchableObjectByte(DW_TONGUE_TICK) & 0xFF;
	}

	private void setTongueTick(int t) {
		int clamped = MathHelper.clamp_int(t, 0, 20);
		if(getTongueTick() != clamped) {
			this.dataWatcher.updateObject(DW_TONGUE_TICK, Byte.valueOf((byte) clamped));
		}
	}

	@Override
	public boolean canBePushed() {
		return false;
	}

	@Override
	protected void collideWithEntity(Entity entity) {}

	@Override
	public void applyEntityCollision(Entity entity) {}

	@Override
	public void knockBack(Entity attacker, float strength, double dx, double dz) {}

	@Override
	protected boolean canDespawn() {
		return false;
	}

	@Override
	public boolean isPotionApplicable(PotionEffect effect) {
		if(isTamed()) return false;
		if(effect != null && (effect.getPotionID() == Potion.poison.id
				|| effect.getPotionID() == Potion.wither.id)) {
			return false;
		}
		return super.isPotionApplicable(effect);
	}

	@Override
	public void addVelocity(double x, double y, double z) {}

	@Override
	protected void jump() {}

	@Override
	public void moveEntityWithHeading(float strafe, float forward) {
		this.motionX = 0.0D;
		this.motionZ = 0.0D;
		this.isJumping = false;
		// 客户端完全由服务端同步坐标驱动，避免本地重力与位置同步包互搏造成抖动/弹跳
		if(this.worldObj.isRemote) {
			this.motionY = -0.0784000015258789D;
			return;
		}
		// 捕酸笼永久扎根，禁止正向上升速度（防止航天版低重力/零重力 LivingUpdateEvent 反向抬升反复弹跳）
		if(this.motionY > 0.0D) {
			this.motionY = 0.0D;
		}
		this.moveEntity(0.0D, this.motionY, 0.0D);
		// 严格遵循原版 EntityLivingBase 末尾重力契约：着地后保留 -0.08 * 0.98 = -0.0784D，
		// 兼容 HBM Space ModEventHandler.onLivingUpdate 的低重力逆推公式
		this.motionY -= 0.08D;
		this.motionY *= 0.9800000190734863D;
		if(this.motionY < -1.2D) {
			this.motionY = -1.2D;
		}
		this.motionX = 0.0D;
		this.motionZ = 0.0D;
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount) {
		if(source == null) return false;

		// 家养捕酸笼：除玩家（含玩家弹幕）与虚空外，免疫一切非玩家伤害，绝不会意外死亡
		if(isTamed()) {
			boolean byPlayer = (source.getEntity() instanceof EntityPlayer)
					|| (source.getSourceOfDamage() instanceof EntityPlayer);
			if(!byPlayer && source != DamageSource.outOfWorld) {
				return false;
			}
		}

		if(source == DamageSource.drown || source == DamageSource.fall || source == DamageSource.inWall) {
			return false;
		}
		float adj = (!isTamed() && source.isFireDamage()) ? (amount * 1.35F) : amount;
		boolean hit = super.attackEntityFrom(source, adj);
		if(hit && !this.worldObj.isRemote) {
			if(getPitcherState() == STATE_ENGULF) {
				EntityLivingBase trapped = getTrappedLiving();
				if(trapped instanceof EntityPlayer) {
					this.engulfDamageTaken += adj;
					if(this.engulfDamageTaken >= ESCAPE_DAMAGE_THRESH || this.getHealth() <= 0.0F) {
						spitOutTrappedTarget(true);
					}
				} else if(this.getHealth() <= 0.0F) {
					spitOutTrappedTarget(false);
				}
			}
		}
		return hit;
	}

	@Override
	public void onDeath(DamageSource cause) {
		if(!this.worldObj.isRemote && (this.trappedEntityId != -1 || this.riddenByEntity != null)) {
			spitOutTrappedTarget(false);
		}
		super.onDeath(cause);
	}

	@Override
	public void setDead() {
		if(!this.worldObj.isRemote && (this.trappedEntityId != -1 || this.riddenByEntity != null)) {
			spitOutTrappedTarget(false);
		}
		super.setDead();
	}

	@Override
	public double getMountedYOffset() {
		// EntityPlayer.getYOffset() = yOffset - 0.5F，+0.55D 使双端玩家脚底精确落在 posY + 0.05D 囊腔内
		return 0.55D;
	}

	@Override
	public void updateRiderPosition() {
		if(this.riddenByEntity != null) {
			this.riddenByEntity.setPosition(
					this.posX,
					this.posY + this.getMountedYOffset() + this.riddenByEntity.getYOffset(),
					this.posZ);
			this.riddenByEntity.fallDistance = 0.0F;
		}
	}

	@Override
	public boolean canRiderInteract() {
		// 允许被吞玩家在囊腔内直接挥砍捕酸笼本体以打满挣脱伤害阈值
		return true;
	}

	@Override
	public boolean shouldRiderSit() {
		return false;
	}

	@Override
	public boolean shouldDismountInWater(Entity rider) {
		return false;
	}

	@Override
	protected void updateEntityActionState() {}

	@Override
	@cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
	public void setPositionAndRotation2(double x, double y, double z, float yaw, float pitch, int steps) {
		this.setPosition(x, y, z);
		if(!this.yawInitialized) {
			this.lockedYaw = yaw;
			this.yawInitialized = true;
		}
		lockOrientation();
	}

	private void lockOrientation() {
		this.rotationYaw = this.lockedYaw;
		this.prevRotationYaw = this.lockedYaw;
		this.renderYawOffset = this.lockedYaw;
		this.prevRenderYawOffset = this.lockedYaw;
		this.rotationYawHead = this.lockedYaw;
		this.prevRotationYawHead = this.lockedYaw;
		this.rotationPitch = 0.0F;
		this.prevRotationPitch = 0.0F;
	}

	@Override
	public void onLivingUpdate() {
		if(!this.yawInitialized) {
			this.lockedYaw = this.rotationYaw;
			this.yawInitialized = true;
		}
		if(isTamed()) {
			this.isImmuneToFire = true;
			if(this.isBurning()) this.extinguish();
		}
		super.onLivingUpdate();
		this.motionX = 0.0D;
		this.motionZ = 0.0D;
		lockOrientation();

		if(!this.worldObj.isRemote) {
			tickServerBehavior();
		} else {
			tickClientAnimations();
		}
	}

	private void tickServerBehavior() {
		if(this.getHealth() <= 0.0F) {
			if(this.trappedEntityId != -1 || this.riddenByEntity != null) spitOutTrappedTarget(false);
			return;
		}

		if(this.grabCooldown > 0) this.grabCooldown--;
		this.stateTicks++;

		if((this.ticksExisted % 40) == 0) {
			tickPollutionAndAcid();
		}

		byte state = getPitcherState();
		if(state != STATE_SNAP && state != STATE_ENGULF && this.riddenByEntity != null) {
			this.riddenByEntity.mountEntity(null);
		}
		if(state == STATE_IDLE) {
			if(this.grabCooldown <= 0 && (this.ticksExisted % 3) == 0) {
				if(isTamed()) {
					EntityCorroShrike crow = findNearbyCrowForTongue();
					if(crow != null) {
						beginTongueSnatch(crow);
					} else {
						EntityLivingBase mob = findNearbyEdibleMob();
						if(mob != null) {
							beginCloseSnap(mob);
						}
					}
				} else {
					EntityPlayer victim = findNearbyGrabbablePlayer();
					if(victim != null) {
						beginCloseSnap(victim);
					}
				}
			}
		} else if(state == STATE_TONGUE) {
			tickServerTongue();
		} else if(state == STATE_SNAP) {
			tickServerSnap();
		} else if(state == STATE_ENGULF) {
			tickServerEngulf();
		} else if(state == STATE_SPIT) {
			if(this.stateTicks >= 16) {
				setPitcherState(STATE_IDLE);
			}
		}
	}

	private void beginCloseSnap(EntityLivingBase target) {
		double dx = target.posX - this.posX;
		double dz = target.posZ - this.posZ;
		double len = Math.sqrt(dx * dx + dz * dz);
		if(len > 0.01D) {
			this.spitDirX = (float) (dx / len);
			this.spitDirZ = (float) (dz / len);
		}
		setTrappedEntityId(target.getEntityId());
		this.engulfDamageTaken = 0.0F;
		setPitcherState(STATE_SNAP);
		if(target instanceof EntityPlayer) {
			// 多人服下改用原生骑乘通道约束玩家，彻底避免每 tick 改写 pos / 刷 S08PacketPlayerPosLook 引发 hasMoved 锁死与假丢包
			target.fallDistance = 0.0F;
			target.motionX = 0.0D;
			target.motionY = 0.0D;
			target.motionZ = 0.0D;
			target.mountEntity(this);
		}
		this.worldObj.playSoundAtEntity(this, "mob.slime.big", 1.15F, 0.72F);
	}

	private void beginTongueSnatch(EntityCorroShrike crow) {
		double dx = crow.posX - this.posX;
		double dz = crow.posZ - this.posZ;
		double len = Math.sqrt(dx * dx + dz * dz);
		if(len > 0.01D) {
			this.spitDirX = (float) (dx / len);
			this.spitDirZ = (float) (dz / len);
		}
		this.tongueStartX = crow.posX;
		this.tongueStartY = crow.posY;
		this.tongueStartZ = crow.posZ;
		setTrappedEntityId(crow.getEntityId());
		setTongueTick(1);
		setPitcherState(STATE_TONGUE);
		this.worldObj.playSoundAtEntity(this, "mob.slime.big", 1.05F, 1.42F);
	}

	private void tickServerTongue() {
		EntityLivingBase target = getTrappedLiving();
		if(target == null || target.getDistanceSqToEntity(this) > 16.0D * 16.0D) {
			releaseClean();
			return;
		}
		setTongueTick(this.stateTicks);

		if(this.stateTicks < TONGUE_SHOOT_TICKS) {
			this.tongueStartX = target.posX;
			this.tongueStartY = target.posY;
			this.tongueStartZ = target.posZ;
		} else if(this.stateTicks == TONGUE_SHOOT_TICKS) {
			this.tongueStartX = target.posX;
			this.tongueStartY = target.posY;
			this.tongueStartZ = target.posZ;
			target.attackEntityFrom(DMG_ACID_PITCHER, 2.0F);
			target.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 40, 3));
			this.worldObj.playSoundAtEntity(target, "mob.slime.attack", 1.0F, 1.15F);
		} else {
			// 高拱越唇回收曲线：先抬高越过 3×3 囊口唇缘，再竖直拽入囊腔（杜绝侧面拖穿囊壁）
			int reelStep = this.stateTicks - TONGUE_SHOOT_TICKS;
			int reelDur = Math.max(1, TONGUE_TOTAL_TICKS - TONGUE_SHOOT_TICKS);
			double t = Math.min(1.0D, (double) reelStep / (double) reelDur);

			double p0x = this.tongueStartX;
			double p0y = this.tongueStartY;
			double p0z = this.tongueStartZ;

			double rimY = this.posY + 3.45D;
			double p1x = this.posX + (p0x - this.posX) * 0.30D;
			double p1y = Math.max(rimY, p0y + 0.85D);
			double p1z = this.posZ + (p0z - this.posZ) * 0.30D;

			double p2x = this.posX;
			double p2y = this.posY + 0.55D;
			double p2z = this.posZ;

			double omt = 1.0D - t;
			double nx = omt * omt * p0x + 2.0D * omt * t * p1x + t * t * p2x;
			double ny = omt * omt * p0y + 2.0D * omt * t * p1y + t * t * p2y;
			double nz = omt * omt * p0z + 2.0D * omt * t * p1z + t * t * p2z;

			target.motionX = 0.0D;
			target.motionY = 0.0D;
			target.motionZ = 0.0D;
			target.fallDistance = 0.0F;
			if(target instanceof EntityCorroShrike) {
				((EntityCorroShrike) target).suppressWhileTrapped(4);
			}
			target.setPosition(nx, ny, nz);

			if(this.stateTicks >= TONGUE_TOTAL_TICKS) {
				setTongueTick(0);
				setPitcherState(STATE_ENGULF);
				this.worldObj.playSoundAtEntity(this, "mob.zombie.wood", 0.95F, 0.65F);
			}
		}
	}

	private void tickServerSnap() {
		EntityLivingBase target = getTrappedLiving();
		if(target == null) {
			releaseClean();
			return;
		}
		if(target instanceof EntityPlayer) {
			if(target.ridingEntity != this) {
				if(target.getDistanceSqToEntity(this) > 36.0D) {
					releaseClean();
					return;
				}
				target.mountEntity(this);
			}
			target.fallDistance = 0.0F;
		} else {
			double t = Math.min(1.0D, this.stateTicks / 6.0D);
			double tx = target.posX + (this.posX - target.posX) * Math.min(1.0D, 0.45D + t * 0.55D);
			double ty = target.posY + ((this.posY + 0.04D) - target.posY) * Math.min(1.0D, 0.45D + t * 0.55D);
			double tz = target.posZ + (this.posZ - target.posZ) * Math.min(1.0D, 0.45D + t * 0.55D);
			holdMobAt(target, tx, ty, tz);
		}

		if(this.stateTicks >= 6) {
			setPitcherState(STATE_ENGULF);
			if(!(target instanceof EntityPlayer)) {
				holdMobAt(target, this.posX, this.posY + 0.04D, this.posZ);
			}
			this.worldObj.playSoundAtEntity(this, "mob.zombie.wood", 0.95F, 0.62F);
		}
	}

	private void tickServerEngulf() {
		EntityLivingBase target = getTrappedLiving();
		if(target == null) {
			if(this.riddenByEntity != null) {
				this.riddenByEntity.mountEntity(null);
			}
			// 被吞的敌对怪/酸鸦消化死亡 → 蓄酸 + 回血 + 产生的工业化肥存入体内待玩家右键领取
			if(isTamed()) {
				setAcidLevel(this.acidCharge + 35);
				this.heal(10.0F);
				if(this.storedFertilizer < MAX_STORED_FERTILIZER) {
					setStoredFertilizer(this.storedFertilizer + 1);
				}
				this.grabCooldown = 50;
				setTrappedEntityId(-1);
				setPitcherState(STATE_SPIT);
			} else {
				releaseClean();
			}
			return;
		}
		if(target.getDistanceSqToEntity(this) > 36.0D) {
			releaseClean();
			return;
		}

		if(target instanceof EntityPlayer) {
			EntityPlayer p = (EntityPlayer) target;
			if(p.ridingEntity != this) {
				p.mountEntity(this);
			}
			p.fallDistance = 0.0F;
			if((this.stateTicks % 15) == 5) {
				float dmg = computeDigestDamage(p);
				p.attackEntityFrom(DMG_ACID_PITCHER, dmg);
				p.addPotionEffect(new PotionEffect(Potion.blindness.id, 38, 0));
				p.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 32, 3));
				this.worldObj.playSoundAtEntity(this, "mob.slime.small", 0.85F, 0.68F + this.rand.nextFloat() * 0.2F);
				this.worldObj.playSoundAtEntity(this, "random.fizz", 0.55F, 1.15F);
				setAcidLevel(this.acidCharge + 4);
			}
			if(this.stateTicks >= MAX_ENGULF_TICKS) {
				spitOutTrappedTarget(true);
			}
		} else {
			holdMobAt(target, this.posX, this.posY + 0.04D, this.posZ);
			if((this.stateTicks % 12) == 4) {
				target.hurtResistantTime = 0;
				target.attackEntityFrom(DMG_ACID_PITCHER, 10.0F);
				if(!target.isEntityAlive()) {
					target.motionX = 0.0D;
					target.motionY = 0.0D;
					target.motionZ = 0.0D;
				}
				this.worldObj.playSoundAtEntity(this, "mob.slime.small", 0.8F, 0.72F + this.rand.nextFloat() * 0.2F);
				this.worldObj.playSoundAtEntity(this, "random.fizz", 0.45F, 1.2F);
			}
			if(this.stateTicks >= 90) {
				spitOutTrappedTarget(true);
			}
		}
	}

	private void tickPollutionAndAcid() {
		int bx = MathHelper.floor_double(this.posX);
		int by = MathHelper.floor_double(this.posY + 1.0D);
		int bz = MathHelper.floor_double(this.posZ);

		float absorbMult = isTamed() ? 2.0F : 1.0F;
		boolean absorbed = false;
		try {
			float poll = EuropaPollutionHelper.getPointPollution(this.worldObj, bx, by, bz);
			if(poll > 0.2F) {
				PollutionHandler.decrementPollution(this.worldObj, bx, by, bz, PollutionType.SOOT, 0.14F * absorbMult);
				PollutionHandler.decrementPollution(this.worldObj, bx, by, bz, PollutionType.POISON, 0.10F * absorbMult);
				PollutionHandler.decrementPollution(this.worldObj, bx, by, bz, PollutionType.HEAVYMETAL, 0.05F * absorbMult);
				absorbed = true;
			}
		} catch(Throwable ignored) {}

		boolean acidRain = EuropaLostMode.isEuropaWorld(this.worldObj) && this.worldObj.isRaining()
				&& this.worldObj.canBlockSeeTheSky(bx, by + 2, bz);
		int gain = 1 + (acidRain ? 3 : 0) + (absorbed ? (isTamed() ? 3 : 2) : 0);
		if(this.acidCharge < 100) {
			setAcidLevel(this.acidCharge + gain);
		}
	}

	/** 检查目标是否已被周边其他捕酸笼锁定或正在吞食，彻底避免多株抢锁同一目标。 */
	@SuppressWarnings("unchecked")
	private boolean isTargetClaimedByOtherPitcher(Entity target) {
		if(target == null) return true;
		int tid = target.getEntityId();
		List<EntityAcidPitcher> others = this.worldObj.getEntitiesWithinAABB(
				EntityAcidPitcher.class, this.boundingBox.expand(24.0D, 16.0D, 24.0D));
		if(others == null) return false;
		for(int i = 0; i < others.size(); i++) {
			EntityAcidPitcher o = others.get(i);
			if(o == null || o == this || !o.isEntityAlive()) continue;
			if(o.getTrappedEntityId() == tid) {
				return true;
			}
		}
		return false;
	}

	@SuppressWarnings("unchecked")
	private EntityPlayer findNearbyGrabbablePlayer() {
		List<EntityPlayer> list = this.worldObj.getEntitiesWithinAABB(
				EntityPlayer.class, this.boundingBox.expand(1.5D, 0.8D, 1.5D));
		if(list == null || list.isEmpty()) return null;

		EntityPlayer best = null;
		double bestDist = WILD_GRAB_RANGE * WILD_GRAB_RANGE;
		for(int i = 0; i < list.size(); i++) {
			EntityPlayer p = list.get(i);
			if(p == null || !p.isEntityAlive() || p.capabilities.isCreativeMode) continue;
			if(p.ridingEntity != null) continue;
			if(isTargetClaimedByOtherPitcher(p)) continue;
			double dx = p.posX - this.posX;
			double dz = p.posZ - this.posZ;
			double dy = Math.abs(p.posY - this.posY);
			if(dy > 2.0D) continue;
			double dSq = dx * dx + dz * dz;
			if(dSq <= bestDist) {
				bestDist = dSq;
				best = p;
			}
		}
		return best;
	}

	@SuppressWarnings("unchecked")
	private EntityCorroShrike findNearbyCrowForTongue() {
		List<EntityCorroShrike> crows = this.worldObj.getEntitiesWithinAABB(
				EntityCorroShrike.class,
				this.boundingBox.expand(TONGUE_CROW_RANGE, TONGUE_CROW_RANGE, TONGUE_CROW_RANGE));
		if(crows == null || crows.isEmpty()) return null;

		EntityCorroShrike best = null;
		double bestDist = TONGUE_CROW_RANGE * TONGUE_CROW_RANGE;
		for(int i = 0; i < crows.size(); i++) {
			EntityCorroShrike c = crows.get(i);
			if(c == null || !c.isEntityAlive()) continue;
			if(c.posY < this.posY - 1.5D || c.posY > this.posY + 12.5D) continue;
			if(isTargetClaimedByOtherPitcher(c)) continue;
			double dSq = this.getDistanceSqToEntity(c);
			if(dSq <= bestDist && this.canEntityBeSeen(c)) {
				bestDist = dSq;
				best = c;
			}
		}
		return best;
	}

	@SuppressWarnings("unchecked")
	private EntityLivingBase findNearbyEdibleMob() {
		List<EntityLivingBase> list = this.worldObj.getEntitiesWithinAABB(
				EntityLivingBase.class, this.boundingBox.expand(2.2D, 1.4D, 2.2D));
		if(list == null || list.isEmpty()) return null;

		EntityLivingBase best = null;
		double bestDist = TAMED_CLOSE_RANGE * TAMED_CLOSE_RANGE;
		for(int i = 0; i < list.size(); i++) {
			EntityLivingBase e = list.get(i);
			if(!isEdibleMobForTamed(e)) continue;
			if(isTargetClaimedByOtherPitcher(e)) continue;
			double dx = e.posX - this.posX;
			double dz = e.posZ - this.posZ;
			double dSq = dx * dx + dz * dz;
			if(dSq <= bestDist) {
				bestDist = dSq;
				best = e;
			}
		}
		return best;
	}

	private boolean isEdibleMobForTamed(EntityLivingBase e) {
		if(e == null || e == this || !e.isEntityAlive()) return false;
		if(e instanceof EntityPlayer) return false;
		if(e instanceof EntityFluoriteGolem) return false;
		if(e instanceof EntityBoneSpider) return false;
		if(e instanceof EntitySilicaWheel) return false;
		if(e instanceof EntityAcidPitcher) return false;
		if(e instanceof EntityAcidPetrel) return false;
		if(e instanceof EntitySeabedCentipede) return false;
		if(!(e instanceof IMob) && !(e instanceof EntityCorroShrike)) return false;
		return e.width <= 1.6F && e.height <= 2.4F;
	}

	private EntityLivingBase getTrappedLiving() {
		if(this.trappedEntityId == -1) return null;
		Entity e = this.worldObj.getEntityByID(this.trappedEntityId);
		if(!(e instanceof EntityLivingBase)) return null;
		EntityLivingBase living = (EntityLivingBase) e;
		if(!living.isEntityAlive()) return null;
		if(living instanceof EntityPlayer && ((EntityPlayer) living).capabilities.isCreativeMode) return null;
		return living;
	}

	private void holdMobAt(EntityLivingBase target, double x, double y, double z) {
		target.motionX = 0.0D;
		target.motionY = 0.0D;
		target.motionZ = 0.0D;
		target.fallDistance = 0.0F;
		if(target instanceof EntityCorroShrike) {
			((EntityCorroShrike) target).suppressWhileTrapped(4);
		}
		target.setPosition(x, y, z);
	}

	private double[] findSafeSpitOutPos(EntityLivingBase target) {
		double hw = Math.max(0.3D, target.width * 0.5D);
		double h = Math.max(1.8D, target.height);
		double baseAngle = Math.atan2(this.spitDirZ, this.spitDirX);
		double[] dists = new double[] { 2.65D, 2.25D, 1.85D };
		double[] angleOffsets = new double[] {
				0.0D, 0.5236D, -0.5236D, 1.0472D, -1.0472D, 1.5708D, -1.5708D, 2.0944D, -2.0944D, 3.1416D
		};
		for(int ai = 0; ai < angleOffsets.length; ai++) {
			double ang = baseAngle + angleOffsets[ai];
			double cos = Math.cos(ang);
			double sin = Math.sin(ang);
			for(int di = 0; di < dists.length; di++) {
				double cx = this.posX + cos * dists[di];
				double cz = this.posZ + sin * dists[di];
				for(int dy = 0; dy <= 2; dy++) {
					double cy = this.posY + 0.55D + dy * 0.85D;
					AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
							cx - hw, cy, cz - hw, cx + hw, cy + h, cz + hw);
					if(this.worldObj.getCollidingBoundingBoxes(target, box).isEmpty()) {
						return new double[] { cx, cy, cz };
					}
				}
			}
		}
		return new double[] { this.posX, this.posY + 3.15D, this.posZ };
	}

	private float computeDigestDamage(EntityPlayer p) {
		int pieces = 0;
		for(int i = 0; i < 4; i++) {
			if(p.inventory.armorInventory[i] != null) pieces++;
		}
		if(pieces >= 4) return 1.5F;
		if(pieces >= 2) return 2.5F;
		return 4.0F;
	}

	private void spitOutTrappedTarget(boolean enterSpitAnim) {
		EntityLivingBase target = getTrappedLiving();
		Entity rider = this.riddenByEntity;
		if(target == null && rider instanceof EntityLivingBase) {
			target = (EntityLivingBase) rider;
		}
		setTrappedEntityId(-1);
		setTongueTick(0);
		this.engulfDamageTaken = 0.0F;
		this.grabCooldown = isTamed() ? 45 : 130;

		if(rider != null) {
			rider.mountEntity(null);
		}

		if(target != null && target.isEntityAlive()) {
			double[] out = findSafeSpitOutPos(target);
			double outX = out[0];
			double outY = out[1];
			double outZ = out[2];
			double dirX = outX - this.posX;
			double dirZ = outZ - this.posZ;
			double dLen = Math.sqrt(dirX * dirX + dirZ * dirZ);
			if(dLen > 0.05D) {
				dirX /= dLen;
				dirZ /= dLen;
			} else {
				dirX = this.spitDirX;
				dirZ = this.spitDirZ;
			}
			target.fallDistance = 0.0F;
			if(target instanceof EntityPlayerMP && ((EntityPlayerMP) target).playerNetServerHandler != null) {
				EntityPlayerMP mp = (EntityPlayerMP) target;
				mp.playerNetServerHandler.setPlayerLocation(outX, outY, outZ, mp.rotationYaw, mp.rotationPitch);
			} else {
				target.setPosition(outX, outY, outZ);
			}
			target.motionX = dirX * 0.55D;
			target.motionY = 0.42D;
			target.motionZ = dirZ * 0.55D;
			target.velocityChanged = true;
		}
		this.worldObj.playSoundAtEntity(this, "mob.slime.big", 1.2F, 1.15F);
		this.worldObj.playSoundAtEntity(this, "random.fizz", 0.9F, 0.85F);
		if(enterSpitAnim) {
			setPitcherState(STATE_SPIT);
		} else {
			setPitcherState(STATE_IDLE);
		}
	}

	private void releaseClean() {
		if(this.riddenByEntity != null) {
			this.riddenByEntity.mountEntity(null);
		}
		setTrappedEntityId(-1);
		setTongueTick(0);
		this.engulfDamageTaken = 0.0F;
		this.grabCooldown = 40;
		setPitcherState(STATE_IDLE);
	}

	@Override
	protected boolean interact(EntityPlayer player) {
		if(player == null) return false;
		ItemStack held = player.getHeldItem();
		Item it = (held != null) ? held.getItem() : null;

		// 1) Shift + 剪刀右键家养株：连根收起回孢芽（同时归还体内储存化肥）
		if(it == Items.shears && ModItems.pitcher_spore != null && isTamed() && player.isSneaking()) {
			if(!this.worldObj.isRemote) {
				giveOrDrop(player, new ItemStack(ModItems.pitcher_spore, 1));
				if(this.storedFertilizer > 0 && com.hbm.items.ModItems.powder_fertilizer != null) {
					giveOrDrop(player, new ItemStack(com.hbm.items.ModItems.powder_fertilizer, this.storedFertilizer));
					setStoredFertilizer(0);
				}
				player.inventoryContainer.detectAndSendChanges();
				held.damageItem(1, player);
				this.worldObj.playSoundAtEntity(this, "mob.sheep.shear", 0.9F, 0.95F);
				this.setDead();
			}
			return true;
		}

		// 2) Shift + 右键（非剪刀）：精简显示主人
		if(player.isSneaking()) {
			if(!this.worldObj.isRemote) {
				ChatComponentTranslation msg;
				if(!isTamed()) {
					msg = new ChatComponentTranslation("mnga.acid_pitcher.wild");
				} else if(this.ownerName != null && !this.ownerName.isEmpty()) {
					msg = new ChatComponentTranslation("mnga.acid_pitcher.owner", this.ownerName);
				} else {
					msg = new ChatComponentTranslation("mnga.acid_pitcher.tamed");
				}
				msg.getChatStyle().setColor(EnumChatFormatting.GRAY);
				player.addChatMessage(msg);
			}
			return true;
		}

		if(getPitcherState() != STATE_IDLE) return false;

		// 3) 剪刀右键满囊株：采 1× 捕酸孢芽
		if(it == Items.shears && ModItems.pitcher_spore != null) {
			if(getAcidLevel() >= 100) {
				if(!this.worldObj.isRemote) {
					setAcidLevel(40);
					giveOrDrop(player, new ItemStack(ModItems.pitcher_spore, 1));
					player.inventoryContainer.detectAndSendChanges();
					held.damageItem(1, player);
					this.worldObj.playSoundAtEntity(this, "mob.sheep.shear", 0.85F, 1.15F);
				}
				return true;
			}
			if(!this.worldObj.isRemote) {
				ChatComponentTranslation msg = new ChatComponentTranslation("mnga.acid_pitcher.not_full", Integer.valueOf(getAcidLevel()));
				msg.getChatStyle().setColor(EnumChatFormatting.GRAY);
				player.addChatMessage(msg);
			}
			return true;
		}

		// 4) 家养株喂食（腐肉/酸鱼/硫粉）
		boolean isFeed = isTamed() && it != null && (it == Items.rotten_flesh
				|| (ModItems.acid_fish_raw != null && it == ModItems.acid_fish_raw)
				|| (ModItems.europa_whole_fluorofin != null && it == ModItems.europa_whole_fluorofin)
				|| (com.hbm.items.ModItems.sulfur != null && it == com.hbm.items.ModItems.sulfur));
		if(isFeed && (this.getHealth() < this.getMaxHealth() || getAcidLevel() < 100)) {
			if(!this.worldObj.isRemote) {
				this.heal(25.0F);
				setAcidLevel(this.acidCharge + 25);
				if(!player.capabilities.isCreativeMode) {
					held.stackSize--;
					if(held.stackSize <= 0) {
						player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
					}
					player.inventoryContainer.detectAndSendChanges();
				}
				this.worldObj.playSoundAtEntity(this, "mob.slime.small", 0.8F, 1.1F);
			}
			return true;
		}

		// 5) 满囊抽硫酸罐 / 捕酸囊腺
		boolean isTank = (com.hbm.items.ModItems.fluid_tank_empty != null
				&& it == com.hbm.items.ModItems.fluid_tank_empty
				&& com.hbm.items.ModItems.fluid_tank_full != null);
		boolean isBottle = (it == Items.glass_bottle && ModItems.pitcher_acid_gland != null);
		if(isTank || isBottle) {
			if(getAcidLevel() < 100) {
				if(!this.worldObj.isRemote) {
					ChatComponentTranslation msg = new ChatComponentTranslation("mnga.acid_pitcher.not_full", Integer.valueOf(getAcidLevel()));
					msg.getChatStyle().setColor(EnumChatFormatting.GRAY);
					player.addChatMessage(msg);
				}
				return true;
			}
			if(!this.worldObj.isRemote) {
				setAcidLevel(0);
				if(!player.capabilities.isCreativeMode) {
					held.stackSize--;
					if(held.stackSize <= 0) {
						player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
					}
				}
				ItemStack reward = isTank
						? new ItemStack(com.hbm.items.ModItems.fluid_tank_full, 1, Fluids.SULFURIC_ACID.getID())
						: new ItemStack(ModItems.pitcher_acid_gland, 1);
				giveOrDrop(player, reward);
				player.inventoryContainer.detectAndSendChanges();
				this.worldObj.playSoundAtEntity(this, "game.player.swim.splash", 0.7F, 0.9F);
				this.worldObj.playSoundAtEntity(this, "random.fizz", 0.5F, 1.3F);
			}
			return true;
		}

		// 6) 右键领取体内储存的工业化肥
		if(isTamed() && getStoredFertilizer() > 0 && com.hbm.items.ModItems.powder_fertilizer != null) {
			if(!this.worldObj.isRemote) {
				int amt = this.storedFertilizer;
				setStoredFertilizer(0);
				giveOrDrop(player, new ItemStack(com.hbm.items.ModItems.powder_fertilizer, amt));
				player.inventoryContainer.detectAndSendChanges();
				this.worldObj.playSoundAtEntity(this, "random.pop", 0.8F, 1.1F);
				ChatComponentTranslation msg = new ChatComponentTranslation("mnga.acid_pitcher.take_fert", Integer.valueOf(amt));
				msg.getChatStyle().setColor(EnumChatFormatting.GRAY);
				player.addChatMessage(msg);
			}
			return true;
		}

		return false;
	}

	private static void giveOrDrop(EntityPlayer player, ItemStack stack) {
		if(stack == null || stack.stackSize <= 0) return;
		if(!player.inventory.addItemStackToInventory(stack)) {
			player.dropPlayerItemWithRandomChoice(stack, false);
		}
	}

	private void tickClientAnimations() {
		this.prevLidOpen = this.lidOpen;
		this.prevBellyBulge = this.bellyBulge;
		this.prevSwayPhase = this.swayPhase;
		this.prevRecoilBlend = this.recoilBlend;

		byte st = getPitcherState();
		this.swayPhase += (st == STATE_ENGULF) ? 0.34F : 0.085F;

		float targetLid;
		float targetBulge;
		float targetRecoil;
		if(st == STATE_TONGUE) {
			targetLid = 1.24F;
			targetBulge = 0.12F;
			targetRecoil = 0.45F;
		} else if(st == STATE_SNAP) {
			targetLid = 1.15F;
			targetBulge = 0.25F;
			targetRecoil = 0.35F;
		} else if(st == STATE_ENGULF) {
			targetLid = 0.04F;
			targetBulge = 1.0F;
			targetRecoil = 0.0F;
		} else if(st == STATE_SPIT) {
			targetLid = 1.25F;
			targetBulge = -0.15F;
			targetRecoil = 1.0F;
		} else {
			targetLid = (getAcidLevel() >= 100) ? 0.68F : 0.44F;
			targetBulge = 0.0F;
			targetRecoil = 0.0F;
		}

		this.lidOpen += (targetLid - this.lidOpen) * (st == STATE_SNAP || st == STATE_SPIT || st == STATE_TONGUE ? 0.48F : 0.18F);
		this.bellyBulge += (targetBulge - this.bellyBulge) * 0.24F;
		this.recoilBlend += (targetRecoil - this.recoilBlend) * 0.28F;

		int acid = getAcidLevel();
		if(st == STATE_TONGUE && (this.ticksExisted % 2 == 0)) {
			this.worldObj.spawnParticle("slime",
					this.posX + (this.rand.nextDouble() - 0.5D) * 0.7D,
					this.posY + 2.65D,
					this.posZ + (this.rand.nextDouble() - 0.5D) * 0.7D,
					0.0D, 0.09D, 0.0D);
		} else if(st == STATE_ENGULF && (this.ticksExisted % 2 == 0)) {
			double ox = (this.rand.nextDouble() - 0.5D) * 1.5D;
			double oz = (this.rand.nextDouble() - 0.5D) * 1.5D;
			this.worldObj.spawnParticle("slime", this.posX + ox, this.posY + 2.3D, this.posZ + oz, 0.0D, 0.06D, 0.0D);
			this.worldObj.spawnParticle("smoke", this.posX + ox * 0.6D, this.posY + 2.6D, this.posZ + oz * 0.6D, 0.0D, 0.04D, 0.0D);
		} else if(st == STATE_SPIT) {
			for(int k = 0; k < 3; k++) {
				double ox = (this.rand.nextDouble() - 0.5D) * 1.2D;
				double oz = (this.rand.nextDouble() - 0.5D) * 1.2D;
				this.worldObj.spawnParticle("slime", this.posX + ox, this.posY + 2.5D, this.posZ + oz,
						(this.rand.nextDouble() - 0.5D) * 0.25D, 0.18D, (this.rand.nextDouble() - 0.5D) * 0.25D);
			}
		} else if(acid >= 80 && (this.ticksExisted % 6 == 0)) {
			double ox = (this.rand.nextDouble() - 0.5D) * 0.9D;
			double oz = (this.rand.nextDouble() - 0.5D) * 0.9D;
			this.worldObj.spawnParticle("smoke", this.posX + ox, this.posY + 2.5D, this.posZ + oz, 0.0D, 0.025D, 0.0D);
		}
	}

	@Override
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		int loot = Math.max(0, lootingModifier);
		if(ModItems.pitcher_spore != null) {
			this.dropItem(ModItems.pitcher_spore, 1);
		}
		if(ModItems.pitcher_acid_gland != null) {
			int glands = 2 + this.rand.nextInt(2) + (loot > 0 ? this.rand.nextInt(loot + 1) : 0);
			this.dropItem(ModItems.pitcher_acid_gland, glands);
		}
		if(com.hbm.items.ModItems.sulfur != null) {
			int s = 1 + this.rand.nextInt(2) + (loot > 0 ? this.rand.nextInt(loot + 1) : 0);
			this.dropItem(com.hbm.items.ModItems.sulfur, s);
		}
		if(com.hbm.items.ModItems.powder_fertilizer != null) {
			int f = (isTamed() ? this.storedFertilizer : (1 + this.rand.nextInt(2)));
			if(f > 0) {
				this.dropItem(com.hbm.items.ModItems.powder_fertilizer, f);
			}
			setStoredFertilizer(0);
		}
	}

	@Override
	protected String getLivingSound() {
		// 待机时不播放环境音，避免使用原版史莱姆音效造成出戏
		return null;
	}

	@Override
	protected String getHurtSound() {
		return "mob.slime.big";
	}

	@Override
	protected String getDeathSound() {
		return "mob.slime.big";
	}

	@Override
	protected float getSoundPitch() {
		return 0.65F;
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound nbt) {
		super.writeEntityToNBT(nbt);
		nbt.setInteger("AcidCharge", this.acidCharge);
		nbt.setInteger("StoredFertilizer", this.storedFertilizer);
		nbt.setFloat("LockedYaw", this.lockedYaw);
		nbt.setBoolean("Tamed", isTamed());
		if(this.ownerName != null && !this.ownerName.isEmpty()) {
			nbt.setString("OwnerName", this.ownerName);
		}
	}

	@Override
	public void readEntityFromNBT(NBTTagCompound nbt) {
		super.readEntityFromNBT(nbt);
		if(nbt.hasKey("AcidCharge")) {
			setAcidLevel(nbt.getInteger("AcidCharge"));
		}
		if(nbt.hasKey("StoredFertilizer")) {
			setStoredFertilizer(nbt.getInteger("StoredFertilizer"));
		}
		if(nbt.hasKey("LockedYaw")) {
			this.lockedYaw = nbt.getFloat("LockedYaw");
			this.yawInitialized = true;
			lockOrientation();
		}
		if(nbt.hasKey("Tamed")) {
			setTamed(nbt.getBoolean("Tamed"));
		}
		if(nbt.hasKey("OwnerName")) {
			this.ownerName = nbt.getString("OwnerName");
		}
	}
}
