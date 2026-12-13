package com.makentmgreatagain.europa.entity;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import com.makentmgreatagain.europa.EuropaLostMode;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Facing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/**
 * 「蚀甲酸鸦」(Corro-Shrike)：
 * <ul>
 *   <li>生态位：HBM 异虫风几丁质酸雾掠食飞行生物，成群向有玩家的区域集结攻击；</li>
 *   <li>紧凑体型：碰撞箱 {@code 0.72 × 0.72}，仅需 <b>1×1 单格完整方块缺口</b> 即可顺畅穿行寻路；</li>
 *   <li>分散围城啄墙：长时间（6 秒）攻击不到建筑内玩家时，尝试啄击隔着玩家的方块，固定 <b>每 2 秒啄 1 次</b>
 *       （单次 4.2 抗爆蚀伤，84 抗爆混凝土精确扛 20 下）；严格限制 <b>每个方块同时最多由 1 只酸鸦占用啄击</b>，
 *       其余同伴自动分散到相邻墙体/玻璃方块分别破防。</li>
 * </ul>
 */
public class EntityCorroShrike extends EntityEuropaFlier {

	/** 固定啄击频率：每 2 秒（40 tick）啄一次 */
	public static final int PECK_INTERVAL_TICKS = 40;
	/** 单次啄击抗爆蚀伤：84 抗爆混凝土 / 20 下 = 4.2F */
	public static final float RESISTANCE_DAMAGE_PER_PECK = 84.0F / 20.0F;
	/** 无法攻击到玩家超过 6 秒（120 tick）后转入啄墙破防模式 */
	private static final int UNREACHABLE_TO_PECK_TICKS = 120;

	/** 全局轻量方块啄击累计表（按维度+坐标索引，15 秒无啄击自动清理） */
	private static final Map<Long, PeckProgress> PECK_MAP = new HashMap<Long, PeckProgress>();
	/** 占用表：packedPos -> 正在啄该方块的酸鸦 entityId，杜绝 2 只以上同啄一块墙 */
	private static final Map<Long, Integer> BLOCK_CLAIMS = new HashMap<Long, Integer>();
	private static long lastPruneTick = 0L;

	private static final class PeckProgress {
		final int dimId;
		final int x, y, z;
		final int breakerId;
		Block block;
		float accumulated;
		long lastPeckTick;

		PeckProgress(int dimId, int x, int y, int z, Block block, long tick) {
			this.dimId = dimId;
			this.x = x;
			this.y = y;
			this.z = z;
			this.block = block;
			this.lastPeckTick = tick;
			this.breakerId = 0x5E1C0000 ^ (x * 73856093) ^ (y * 19349663) ^ (z * 83492791);
		}
	}

	private EntityPlayer targetPlayer;
	private int attackCooldown;
	private int unreachableTicks;
	private int peckCooldown;

	private boolean hasPeckTarget;
	private int peckX, peckY, peckZ;
	private int peckFace = 1;
	private long claimedBlockKey = Long.MIN_VALUE;
	private int rescanTimer;

	/** 错峰缓存视线检测，大幅降低射线开销 */
	private boolean cachedCanSee;
	/** 是否处于暴风后超远天际线滑翔来袭阶段（逐渐降低高度现身，避免突兀直冲） */
	private boolean distantApproach;
	private boolean playedApproachCry;
	private double patrolAngle;
	private double patrolCenterX;
	private double patrolCenterY;
	private double patrolCenterZ;

	public EntityCorroShrike(World world) {
		super(world);
		// 紧凑 0.72 × 0.72 体型：只需 1×1 单格完整方块缺口即可自由穿行寻路
		this.setSize(0.72F, 0.72F);
		this.experienceValue = 6;
		if(world != null) {
			this.patrolAngle = world.rand.nextDouble() * Math.PI * 2.0D;
		}
	}

	@Override
	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(18.0D);
		this.getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.38D);
	}

	@Override
	protected float getFlapSpeed() {
		return 0.56F;
	}

	@Override
	public void setDead() {
		releasePeckClaim();
		super.setDead();
	}

	private void releasePeckClaim() {
		if(this.claimedBlockKey != Long.MIN_VALUE) {
			Integer owner = BLOCK_CLAIMS.get(this.claimedBlockKey);
			if(owner != null && owner.intValue() == this.getEntityId()) {
				BLOCK_CLAIMS.remove(this.claimedBlockKey);
			}
			this.claimedBlockKey = Long.MIN_VALUE;
		}
		this.hasPeckTarget = false;
	}

	private boolean isClaimedByOther(long key) {
		Integer ownerId = BLOCK_CLAIMS.get(key);
		if(ownerId == null || ownerId.intValue() == this.getEntityId()) return false;
		Entity other = this.worldObj.getEntityByID(ownerId.intValue());
		if(!(other instanceof EntityCorroShrike) || !other.isEntityAlive()) {
			BLOCK_CLAIMS.remove(key);
			return false;
		}
		EntityCorroShrike mate = (EntityCorroShrike) other;
		if(!mate.hasPeckTarget || mate.claimedBlockKey != key) {
			BLOCK_CLAIMS.remove(key);
			return false;
		}
		return true;
	}

	private void claimPeckBlock(int x, int y, int z, int face) {
		releasePeckClaim();
		long key = packPos(this.worldObj.provider.dimensionId, x, y, z);
		this.peckX = x;
		this.peckY = y;
		this.peckZ = z;
		this.peckFace = face;
		this.claimedBlockKey = key;
		this.hasPeckTarget = true;
		BLOCK_CLAIMS.put(key, Integer.valueOf(this.getEntityId()));
	}

	public void setRaidTarget(EntityPlayer player) {
		if(player != null && !player.capabilities.isCreativeMode) {
			this.targetPlayer = player;
			this.unreachableTicks = 0;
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
				this.targetPlayer = (EntityPlayer) src;
				this.unreachableTicks = 0;
				releasePeckClaim();
			}
		}
		return hit;
	}

	@Override
	protected void updateFlightBehavior() {
		if(this.attackCooldown > 0) this.attackCooldown--;
		if(this.peckCooldown > 0) this.peckCooldown--;
		if(this.rescanTimer > 0) this.rescanTimer--;

		int phaseSlot = (this.ticksExisted + this.getEntityId());
		long now = this.worldObj.getTotalWorldTime();
		if(!PECK_MAP.isEmpty() && now - lastPruneTick >= 100L) {
			lastPruneTick = now;
			pruneStalePecks(this.worldObj, now);
		}

		// 1. 错峰索敌（支持 6~7+ 区块外暴风/污染来袭集群超远锁敌：保留半径 176 格）
		if(this.targetPlayer == null || !this.targetPlayer.isEntityAlive()
				|| this.targetPlayer.capabilities.isCreativeMode
				|| this.getDistanceSqToEntity(this.targetPlayer) > 176.0D * 176.0D) {
			if((phaseSlot % 10) == 0) {
				this.targetPlayer = this.worldObj.getClosestVulnerablePlayerToEntity(this, 128.0D);
				if(this.targetPlayer == null) {
					this.unreachableTicks = 0;
					this.distantApproach = false;
					releasePeckClaim();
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
			this.patrolAngle += 0.042D;
			double tx = this.patrolCenterX + Math.cos(this.patrolAngle) * 15.0D;
			double tz = this.patrolCenterZ + Math.sin(this.patrolAngle) * 15.0D;
			double ty = this.patrolCenterY + Math.sin(this.patrolAngle * 2.0D) * 2.2D;
			steerFlyToward(tx, ty, tz, 0.32D, 0.14D);
			return;
		}

		setFlightFlag(2, false);
		double distSqToPlayer = this.getDistanceSqToEntity(this.targetPlayer);

		// 错峰每 6 tick 更新视线判断，大幅减少 raytrace 次数
		if((phaseSlot % 6) == 0) {
			this.cachedCanSee = this.canEntityBeSeen(this.targetPlayer);
		}

		// 2. 视线畅通：直接钻过 1×1 缺口或俯冲围攻玩家
		if(this.cachedCanSee && distSqToPlayer < 28.0D * 28.0D) {
			releasePeckClaim();
			this.unreachableTicks = Math.max(0, this.unreachableTicks - 2);

			double aimY = this.targetPlayer.posY + this.targetPlayer.getEyeHeight() * 0.65D;
			if(this.attackCooldown > 14) {
				steerFlyToward(this.targetPlayer.posX, aimY + 2.4D, this.targetPlayer.posZ, 0.34D, 0.18D);
			} else {
				steerFlyToward(this.targetPlayer.posX, aimY, this.targetPlayer.posZ, 0.40D, 0.26D);
			}
			nudgeThroughSingleBlockGap(this.targetPlayer.posX, aimY, this.targetPlayer.posZ);
			applyFlockSeparation(phaseSlot);

			if(this.attackCooldown <= 0 && distSqToPlayer <= 2.2D * 2.2D) {
				this.attackCooldown = 30;
				this.peckAnimTicks = 10;
				setFlightFlag(4, true);
				if(this.targetPlayer.attackEntityFrom(DamageSource.causeMobDamage(this), 4.0F)) {
					this.worldObj.playSoundAtEntity(this, "mob.bat.hurt", 0.70F, 0.62F);
				}
			}
			return;
		}

		// 3. 远距集群飞向玩家所在区域
		if(distSqToPlayer > 24.0D * 24.0D && !this.hasPeckTarget) {
			if(this.distantApproach && distSqToPlayer > 32.0D * 32.0D) {
				double dist = Math.sqrt(distSqToPlayer);
				// 随距离从 110 格逼近至 32 格，飞行高度由高空雾层平滑压低，带轻微蛇形盘旋滑翔感
				double heightAbove = 6.0D + Math.min(20.0D, (dist - 30.0D) * 0.24D);
				double flyY = Math.max(this.targetPlayer.posY + heightAbove, EuropaLostMode.SEA_LEVEL + 10.0D);
				double sway = Math.sin((this.ticksExisted + this.getEntityId() * 17) * 0.045D) * Math.min(8.0D, dist * 0.10D);
				double toX = this.targetPlayer.posX - this.posX;
				double toZ = this.targetPlayer.posZ - this.posZ;
				double norm = Math.max(1.0D, Math.sqrt(toX * toX + toZ * toZ));
				double aimX = this.targetPlayer.posX + (-toZ / norm) * sway;
				double aimZ = this.targetPlayer.posZ + (toX / norm) * sway;

				// 间歇展翅滑翔，像从极远方借气流滑来的黑鸦群
				setFlightFlag(2, ((this.ticksExisted + this.getEntityId()) % 70) > 38);
				steerFlyToward(aimX, flyY, aimZ, 0.34D, 0.11D);
				applyFlockSeparation(phaseSlot);

				// 飞入 56 格左右刚从浓雾中现身时发出一声清晰鸦鸣
				if(!this.playedApproachCry && dist < 56.0D) {
					this.playedApproachCry = true;
					this.worldObj.playSoundAtEntity(this, "mob.bat.hurt", 0.72F, 0.56F + this.rand.nextFloat() * 0.14F);
				}
				return;
			}
			this.distantApproach = false;
			double flyY = Math.max(this.targetPlayer.posY + 4.0D, EuropaLostMode.SEA_LEVEL + 6.0D);
			steerFlyToward(this.targetPlayer.posX, flyY, this.targetPlayer.posZ, 0.42D, 0.16D);
			applyFlockSeparation(phaseSlot);
			return;
		}
		this.distantApproach = false;

		// 4. 玩家被建筑挡住无法直接攻击：累计不可达计时
		this.unreachableTicks++;
		if(this.unreachableTicks < UNREACHABLE_TO_PECK_TICKS) {
			this.patrolAngle += 0.068D;
			double tx = this.targetPlayer.posX + Math.cos(this.patrolAngle) * 7.5D;
			double tz = this.targetPlayer.posZ + Math.sin(this.patrolAngle) * 7.5D;
			double ty = Math.max(this.targetPlayer.posY + 2.0D, EuropaLostMode.SEA_LEVEL + 3.0D);
			steerFlyToward(tx, ty, tz, 0.34D, 0.18D);
			applyFlockSeparation(phaseSlot);
			return;
		}

		// 5. 长时间攻击不到玩家 → 分散锁定各自独立的阻挡方块啄击（同一方块最多 1 只！）
		if(!this.hasPeckTarget || !isValidPeckBlock(this.peckX, this.peckY, this.peckZ) || this.rescanTimer <= 0) {
			this.rescanTimer = 50;
			if(!this.hasPeckTarget || !isValidPeckBlock(this.peckX, this.peckY, this.peckZ)) {
				acquireUniqueBarrierBlock();
			}
		}

		if(!this.hasPeckTarget) {
			this.patrolAngle += 0.060D;
			steerFlyToward(
					this.targetPlayer.posX + Math.cos(this.patrolAngle) * 6.5D,
					this.targetPlayer.posY + 3.0D,
					this.targetPlayer.posZ + Math.sin(this.patrolAngle) * 6.5D,
					0.30D, 0.16D);
			return;
		}

		// 悬停在目标方块外侧表面
		double hoverX = this.peckX + 0.5D + Facing.offsetsXForSide[this.peckFace] * 1.05D;
		double hoverY = this.peckY + 0.28D + Facing.offsetsYForSide[this.peckFace] * 1.05D;
		double hoverZ = this.peckZ + 0.5D + Facing.offsetsZForSide[this.peckFace] * 1.05D;

		double distToHoverSq = this.getDistanceSq(hoverX, hoverY, hoverZ);
		if(distToHoverSq > 1.25D * 1.25D) {
			steerFlyToward(hoverX, hoverY, hoverZ, 0.36D, 0.22D);
			nudgeThroughSingleBlockGap(hoverX, hoverY, hoverZ);
			applyFlockSeparation(phaseSlot);
		} else {
			this.motionX += (hoverX - this.posX) * 0.24D;
			this.motionY += (hoverY - this.posY) * 0.24D;
			this.motionZ += (hoverZ - this.posZ) * 0.24D;
			this.motionX *= 0.70D;
			this.motionY *= 0.70D;
			this.motionZ *= 0.70D;
			faceDirection((this.peckX + 0.5D) - this.posX, (this.peckZ + 0.5D) - this.posZ, 32.0F);

			if(this.peckCooldown <= 0) {
				this.peckCooldown = PECK_INTERVAL_TICKS;
				performBlockPeck(this.peckX, this.peckY, this.peckZ);
			}
		}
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
			this.motionX += ((nx + 0.5D) - this.posX) * 0.18D;
			this.motionY += ((ny + 0.15D) - this.posY) * 0.18D;
			this.motionZ += ((nz + 0.5D) - this.posZ) * 0.18D;
		}
	}

	/**
	 * 射线查找隔在玩家之间的可破方块，若该方块已被同伙占用，则在墙面上自动分散寻找相邻的空闲方块，
	 * 严格保证每个方块最多只有 1 只蚀甲酸鸦在啄。
	 */
	private void acquireUniqueBarrierBlock() {
		releasePeckClaim();
		Vec3 start = Vec3.createVectorHelper(this.posX, this.posY + this.height * 0.5D, this.posZ);
		Vec3 end = Vec3.createVectorHelper(
				this.targetPlayer.posX,
				this.targetPlayer.posY + this.targetPlayer.getEyeHeight() * 0.70D,
				this.targetPlayer.posZ);
		MovingObjectPosition mop = this.worldObj.rayTraceBlocks(start, end, false);
		if(mop == null || mop.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return;

		int bx = mop.blockX;
		int by = mop.blockY;
		int bz = mop.blockZ;
		int face = mop.sideHit;
		int dimId = this.worldObj.provider.dimensionId;

		// 1. 优先尝试正前方命中的方块（若未被占用）
		if(isValidPeckBlock(bx, by, bz) && !isClaimedByOther(packPos(dimId, bx, by, bz))) {
			claimPeckBlock(bx, by, bz, face);
			return;
		}

		// 2. 若已被同伙占用：沿同一朝向面分散搜索周围 ±2 格内的空闲相邻墙块
		int fx = Facing.offsetsXForSide[face];
		int fy = Facing.offsetsYForSide[face];
		int fz = Facing.offsetsZForSide[face];
		int bestX = 0, bestY = -1, bestZ = 0;
		double bestScore = Double.MAX_VALUE;

		for(int ox = -2; ox <= 2; ox++) {
			for(int oy = -1; oy <= 2; oy++) {
				for(int oz = -2; oz <= 2; oz++) {
					if(ox == 0 && oy == 0 && oz == 0) continue;
					// 尽量贴近同一墙面平面（法向偏移不超过 1）
					if(Math.abs(ox * fx + oy * fy + oz * fz) > 1) continue;
					int cx = bx + ox;
					int cy = by + oy;
					int cz = bz + oz;
					if(!isValidPeckBlock(cx, cy, cz)) continue;
					// 确认外侧面对空气（鸟能悬停啄到）
					if(!this.worldObj.isAirBlock(cx + fx, cy + fy, cz + fz)) continue;
					long k = packPos(dimId, cx, cy, cz);
					if(isClaimedByOther(k)) continue;

					double score = this.targetPlayer.getDistanceSq(cx + 0.5D, cy + 0.5D, cz + 0.5D)
							+ this.rand.nextDouble() * 1.5D;
					if(score < bestScore) {
						bestScore = score;
						bestX = cx;
						bestY = cy;
						bestZ = cz;
					}
				}
			}
		}

		if(bestY >= 0) {
			claimPeckBlock(bestX, bestY, bestZ, face);
		}
	}

	private boolean isValidPeckBlock(int x, int y, int z) {
		if(y <= 1 || y >= 254 || !this.worldObj.blockExists(x, y, z)) return false;
		Block b = this.worldObj.getBlock(x, y, z);
		if(b == null || b.isAir(this.worldObj, x, y, z) || b.getMaterial().isLiquid()) return false;
		float hardness = b.getBlockHardness(this.worldObj, x, y, z);
		if(hardness < 0.0F) return false;
		float res = b.getExplosionResistance(this, this.worldObj, x, y, z, x + 0.5D, y + 0.5D, z + 0.5D);
		return res < 5000.0F;
	}

	/**
	 * 执行单次啄击：固定 4.2F 抗爆蚀伤（84 抗爆混凝土最多扛 20 下，其余按抗爆线性换算）。
	 */
	private void performBlockPeck(int x, int y, int z) {
		Block b = this.worldObj.getBlock(x, y, z);
		if(!isValidPeckBlock(x, y, z)) {
			releasePeckClaim();
			return;
		}

		this.peckAnimTicks = 9;
		setFlightFlag(4, true);

		this.worldObj.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D,
				b.stepSound.getBreakSound(), 0.72F, 1.25F + this.rand.nextFloat() * 0.25F);
		this.worldObj.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D,
				"random.fizz", 0.22F, 1.55F);

		float resistance = Math.max(0.1F,
				b.getExplosionResistance(this, this.worldObj, x, y, z, x + 0.5D, y + 0.5D, z + 0.5D));

		int dimId = this.worldObj.provider.dimensionId;
		long key = packPos(dimId, x, y, z);
		long now = this.worldObj.getTotalWorldTime();
		PeckProgress prog = PECK_MAP.get(key);
		if(prog == null || prog.block != b) {
			prog = new PeckProgress(dimId, x, y, z, b, now);
			PECK_MAP.put(key, prog);
		}
		prog.lastPeckTick = now;
		prog.accumulated += RESISTANCE_DAMAGE_PER_PECK;

		if(prog.accumulated >= resistance - 0.001F) {
			this.worldObj.destroyBlockInWorldPartially(prog.breakerId, x, y, z, -1);
			PECK_MAP.remove(key);
			releasePeckClaim();
			this.worldObj.func_147480_a(x, y, z, true);
			this.cachedCanSee = true;
			this.rescanTimer = 5;
		} else {
			int stage = MathHelper.clamp_int((int) ((prog.accumulated / resistance) * 10.0F), 0, 9);
			this.worldObj.destroyBlockInWorldPartially(prog.breakerId, x, y, z, stage);
		}
	}

	@SuppressWarnings("unchecked")
	private void applyFlockSeparation(int phaseSlot) {
		if((phaseSlot & 7) != 0) return;
		List<EntityCorroShrike> peers = this.worldObj.getEntitiesWithinAABB(
				EntityCorroShrike.class, this.boundingBox.expand(2.2D, 1.8D, 2.2D));
		if(peers == null || peers.size() <= 1) return;
		for(int i = 0; i < peers.size(); i++) {
			EntityCorroShrike p = peers.get(i);
			if(p == this || !p.isEntityAlive()) continue;
			double dx = this.posX - p.posX;
			double dy = this.posY - p.posY;
			double dz = this.posZ - p.posZ;
			double dSq = dx * dx + dy * dy + dz * dz;
			if(dSq > 0.001D && dSq < 3.4D) {
				double inv = 0.055D / Math.sqrt(dSq);
				this.motionX += dx * inv;
				this.motionY += dy * inv;
				this.motionZ += dz * inv;
			}
		}
	}

	private static long packPos(int dimId, int x, int y, int z) {
		long lx = ((long) (x & 0x3FFFFFF)) << 38;
		long lz = ((long) (z & 0x3FFFFFF)) << 12;
		long ly = (y & 0xFFL) << 4;
		long ld = (dimId & 0xFL);
		return lx | lz | ly | ld;
	}

	private static void pruneStalePecks(World world, long now) {
		int dimId = world.provider.dimensionId;
		Iterator<Map.Entry<Long, PeckProgress>> it = PECK_MAP.entrySet().iterator();
		while(it.hasNext()) {
			PeckProgress p = it.next().getValue();
			if(p.dimId != dimId) continue;
			boolean stale = (now - p.lastPeckTick > 300L);
			boolean changed = world.blockExists(p.x, p.y, p.z) && world.getBlock(p.x, p.y, p.z) != p.block;
			if(stale || changed) {
				world.destroyBlockInWorldPartially(p.breakerId, p.x, p.y, p.z, -1);
				it.remove();
			}
		}
		if(!BLOCK_CLAIMS.isEmpty()) {
			Iterator<Map.Entry<Long, Integer>> cit = BLOCK_CLAIMS.entrySet().iterator();
			while(cit.hasNext()) {
				Integer id = cit.next().getValue();
				Entity e = id != null ? world.getEntityByID(id.intValue()) : null;
				if(!(e instanceof EntityCorroShrike) || !e.isEntityAlive()) {
					cit.remove();
				}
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
