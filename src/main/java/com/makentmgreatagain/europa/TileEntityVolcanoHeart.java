package com.makentmgreatagain.europa;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.Set;

import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.init.ModNetwork;
import com.makentmgreatagain.packet.VolcanoEruptionPacket;

import cpw.mods.fml.common.network.NetworkRegistry;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;

/**
 * 火山口岩浆喉口 TileEntity（每座火山仅 1 个，超低开销设计）：
 * <ul>
 *   <li><b>极低性能开销</b>：未加载区块零消耗；已加载火山每 5 秒仅扫描单层半径 6 的 ~113 个方块（&lt; 0.005 ms），绝不主动强载外部区块；</li>
 *   <li><b>渐进凝矿封盖</b>：从外缘向中心逐步将火山口底部岩浆凝固为 {@link ModBlocks#ore_volcanic_sinter}（火山凝晶矿）；</li>
 *   <li><b>满凝大喷发</b>：附近区块已加载且底部岩浆全部封盖后，经 4 秒地震蓄压触发极具冲击力的巨型喷发——
 *       约 60% 的凝晶矿高高飞越火山口缘砸落并镶嵌在火山外壁斜坡上，约 40% 砸入火山口内壁，底部重新涌满岩浆。</li>
 * </ul>
 */
public class TileEntityVolcanoHeart extends TileEntity {

	private static final int UPWELL_INTERVAL = 40;
	private static final int SOLIDIFY_INTERVAL = 100;
	private static final int BASIN_RADIUS = 6;
	private static final int MIN_ORE_FOR_ERUPTION = 8;
	private static final int PRE_ERUPT_TICKS = 80; // 4 秒地震蓄压前震
	private static final int POST_ERUPT_COOLDOWN = 200; // 喷发后 10 秒冷却余韵期
	private static final float OUTER_WALL_RATIO = 0.60F; // 60% 凝晶矿越过火山口缘砸向外壁，40% 砸入内壁
	private static final float XEN_CLUSTER_CHANCE = 0.25F; // 每次大喷发 25% 概率于火山矿上方生出稳定X晶体簇
	private static final int XEN_CLUSTER_PITY_MAX = 5;     // 保底：至多第 5 次喷发必出 1 个稳定X晶体簇

	private static final int STATE_IDLE = 0;
	private static final int STATE_PRESSURIZING = 1;
	private static final int STATE_ERUPTING = 2;

	private static final class PendingWallImpact {
		final int tx, ty, tz;
		final Block blockToPlace;
		final boolean spawnXenCluster;
		int ticksLeft;

		PendingWallImpact(int tx, int ty, int tz, int ticksLeft, Block blockToPlace, boolean spawnXenCluster) {
			this.tx = tx;
			this.ty = ty;
			this.tz = tz;
			this.ticksLeft = ticksLeft;
			this.blockToPlace = blockToPlace;
			this.spawnXenCluster = spawnXenCluster;
		}
	}

	private int lavaLevel = -1;
	private int ticker = 0;
	private int snowSweepIndex = 0;
	private int state = STATE_IDLE;
	private int stateTicks = 0;
	private int cooldown = 0;
	private int eruptionsSinceXen = 0;
	private final List<PendingWallImpact> pendingImpacts = new ArrayList<PendingWallImpact>();

	public void setLavaLevel(int level) {
		this.lavaLevel = level;
		markDirty();
	}

	/** 轻量分片融化火山半径 76 格内地表残留积雪，确保火山口与山坡绝不出现违和白雪。 */
	private void meltSnowAroundVolcano() {
		final int rad = 76;
		final int span = rad * 2 + 1;
		final int total = span * span;
		for(int i = 0; i < 64; i++) {
			int idx = this.snowSweepIndex++;
			if(this.snowSweepIndex >= total) {
				this.snowSweepIndex = 0;
			}
			int dx = (idx % span) - rad;
			int dz = (idx / span) - rad;
			if(dx * dx + dz * dz > rad * rad) continue;
			int wx = this.xCoord + dx;
			int wz = this.zCoord + dz;
			if(!this.worldObj.blockExists(wx, 64, wz)) continue;
			int topY = this.worldObj.getHeightValue(wx, wz);
			if(topY > 1 && topY < 255) {
				if(this.worldObj.getBlock(wx, topY, wz) == Blocks.snow_layer) {
					this.worldObj.setBlockToAir(wx, topY, wz);
				}
				if(this.worldObj.getBlock(wx, topY - 1, wz) == Blocks.snow_layer) {
					this.worldObj.setBlockToAir(wx, topY - 1, wz);
				}
			}
		}
	}

	public int getLavaLevel() {
		if(this.lavaLevel <= this.yCoord) {
			return Math.min(118, this.yCoord + 4);
		}
		return this.lavaLevel;
	}

	@Override
	public void updateEntity() {
		if(this.worldObj == null || this.worldObj.isRemote) return;
		this.ticker++;

		int targetLavaY = getLavaLevel();

		// 持续融化并清除火山热区山体与口缘上可能残存的积雪（每 10 tick 轻量扫 64 列，旧存档既有积雪亦会自动化净）
		if((this.ticker % 10) == 0) {
			meltSnowAroundVolcano();
		}

		if(!this.pendingImpacts.isEmpty()) {
			tickPendingImpacts();
		}

		if(this.state == STATE_PRESSURIZING) {
			this.stateTicks++;
			if(this.stateTicks >= PRE_ERUPT_TICKS) {
				if(areSurroundingChunksLoaded()) {
					executeCataclysmicEruption(targetLavaY);
				} else {
					this.state = STATE_IDLE;
					this.stateTicks = 0;
				}
			}
			return;
		}

		if(this.state == STATE_ERUPTING) {
			this.stateTicks++;
			if(this.pendingImpacts.isEmpty() && this.stateTicks >= 48) {
				this.state = STATE_IDLE;
				this.stateTicks = 0;
				this.cooldown = POST_ERUPT_COOLDOWN;
				markDirty();
			}
			return;
		}

		if(this.cooldown > 0) {
			this.cooldown--;
			if(this.ticker % UPWELL_INTERVAL == 0) {
				upwellMagma(targetLavaY);
			}
			return;
		}

		if(this.ticker % UPWELL_INTERVAL == 0) {
			upwellMagma(targetLavaY);
		}
		if(this.ticker % SOLIDIFY_INTERVAL == 0) {
			solidifyOneOre(targetLavaY);
			checkFullCapAndStartEruption(targetLavaY);
		}
	}

	/** 确认火山内外壁落点范围 (±36 格) 均已由玩家加载，绝不触发强制加载新区块。 */
	private boolean areSurroundingChunksLoaded() {
		return this.worldObj.checkChunksExist(
				this.xCoord - 36, 0, this.zCoord - 36,
				this.xCoord + 36, 255, this.zCoord + 36);
	}

	/** 维持火山口熔岩盆地的源岩浆：仅补填被采空/舀走的空气或流动岩浆，不冲破已凝固的凝晶矿盖层。 */
	private void upwellMagma(int targetLavaY) {
		Random rand = this.worldObj.rand;

		for(int y = this.yCoord + 1; y <= targetLavaY; y++) {
			Block cur = this.worldObj.getBlock(this.xCoord, y, this.zCoord);
			int meta = this.worldObj.getBlockMetadata(this.xCoord, y, this.zCoord);
			if(cur == Blocks.air || cur == Blocks.flowing_lava || (cur == Blocks.lava && meta != 0)) {
				this.worldObj.setBlock(this.xCoord, y, this.zCoord, Blocks.lava, 0, 3);
				return;
			}
		}

		int filled = 0;
		for(int attempt = 0; attempt < 16 && filled < 2; attempt++) {
			int dx = rand.nextInt(BASIN_RADIUS * 2 + 1) - BASIN_RADIUS;
			int dz = rand.nextInt(BASIN_RADIUS * 2 + 1) - BASIN_RADIUS;
			if(dx * dx + dz * dz > BASIN_RADIUS * BASIN_RADIUS) continue;
			int tx = this.xCoord + dx;
			int tz = this.zCoord + dz;
			for(int y = this.yCoord + 1; y <= targetLavaY; y++) {
				Block cur = this.worldObj.getBlock(tx, y, tz);
				int meta = this.worldObj.getBlockMetadata(tx, y, tz);
				boolean needsLava = (cur == Blocks.air || cur == Blocks.flowing_lava || (cur == Blocks.lava && meta != 0));
				if(!needsLava) continue;
				Block below = this.worldObj.getBlock(tx, y - 1, tz);
				if(below == Blocks.air) break;
				if(isAdjacentToLava(tx, y, tz)) {
					this.worldObj.setBlock(tx, y, tz, Blocks.lava, 0, 3);
					filled++;
					break;
				}
			}
		}
	}

	/** 从外缘向中心逐步将火山口底部熔岩湖凝固为火山凝晶矿，直至整个湖面彻底封盖。 */
	private void solidifyOneOre(int targetLavaY) {
		Block ore = ModBlocks.ore_volcanic_sinter;
		if(ore == null) return;

		List<int[]> rimCandidates = new ArrayList<int[]>();
		List<int[]> innerCandidates = new ArrayList<int[]>();

		for(int dx = -BASIN_RADIUS; dx <= BASIN_RADIUS; dx++) {
			for(int dz = -BASIN_RADIUS; dz <= BASIN_RADIUS; dz++) {
				int d2 = dx * dx + dz * dz;
				if(d2 > BASIN_RADIUS * BASIN_RADIUS) continue;
				int tx = this.xCoord + dx;
				int tz = this.zCoord + dz;
				Block cur = this.worldObj.getBlock(tx, targetLavaY, tz);
				if(cur == Blocks.lava || cur == Blocks.flowing_lava) {
					if(isHorizontallyAdjacentToSolid(tx, targetLavaY, tz)) {
						rimCandidates.add(new int[] { tx, targetLavaY, tz });
					} else {
						innerCandidates.add(new int[] { tx, targetLavaY, tz });
					}
				}
			}
		}

		List<int[]> pool = !rimCandidates.isEmpty() ? rimCandidates : innerCandidates;
		if(pool.isEmpty()) return;

		Random rand = this.worldObj.rand;
		int[] pick = pool.get(rand.nextInt(pool.size()));
		this.worldObj.setBlock(pick[0], pick[1], pick[2], ore, 0, 3);
		this.worldObj.playSoundEffect(pick[0] + 0.5D, pick[1] + 0.5D, pick[2] + 0.5D,
				"random.fizz", 0.45F, 1.3F + rand.nextFloat() * 0.4F);
	}

	/** 检测底部熔岩湖面是否已全部凝固为火山凝晶矿；若周边区块已加载则启动 4 秒地震蓄压前震。 */
	private void checkFullCapAndStartEruption(int targetLavaY) {
		Block ore = ModBlocks.ore_volcanic_sinter;
		if(ore == null || !areSurroundingChunksLoaded()) return;

		int lavaCount = 0;
		int oreCount = 0;
		for(int dx = -BASIN_RADIUS; dx <= BASIN_RADIUS; dx++) {
			for(int dz = -BASIN_RADIUS; dz <= BASIN_RADIUS; dz++) {
				if(dx * dx + dz * dz > BASIN_RADIUS * BASIN_RADIUS) continue;
				Block cur = this.worldObj.getBlock(this.xCoord + dx, targetLavaY, this.zCoord + dz);
				if(cur == Blocks.lava || cur == Blocks.flowing_lava) {
					lavaCount++;
				} else if(cur == ore) {
					oreCount++;
				}
			}
		}

		if(lavaCount == 0 && oreCount >= MIN_ORE_FOR_ERUPTION) {
			this.state = STATE_PRESSURIZING;
			this.stateTicks = 0;
			markDirty();
			if(ModNetwork.NETWORK != null) {
				ModNetwork.NETWORK.sendToAllAround(
						new VolcanoEruptionPacket(VolcanoEruptionPacket.PHASE_PRE, this.xCoord, targetLavaY, this.zCoord, null),
						new NetworkRegistry.TargetPoint(this.worldObj.provider.dimensionId,
								this.xCoord + 0.5D, targetLavaY + 1.0D, this.zCoord + 0.5D, 200.0D));
			}
		}
	}

	/**
	 * 触发火山口满凝大喷发：
	 * 炸飞底部几乎全部火山凝晶矿，回填炽热源岩浆，约 60% 飞越口缘砸落到火山外壁斜坡上、约 40% 砸入火山口内壁，
	 * 并向 220 格内所有玩家广播震撼视听与抛射弹道包。
	 */
	@SuppressWarnings("unchecked")
	private void executeCataclysmicEruption(int targetLavaY) {
		Block ore = ModBlocks.ore_volcanic_sinter;
		if(ore == null) {
			this.state = STATE_IDLE;
			return;
		}

		List<int[]> floorOres = new ArrayList<int[]>();
		for(int dx = -BASIN_RADIUS; dx <= BASIN_RADIUS; dx++) {
			for(int dz = -BASIN_RADIUS; dz <= BASIN_RADIUS; dz++) {
				if(dx * dx + dz * dz > BASIN_RADIUS * BASIN_RADIUS) continue;
				for(int y = Math.max(this.yCoord + 1, targetLavaY - 1); y <= targetLavaY + 1; y++) {
					if(this.worldObj.getBlock(this.xCoord + dx, y, this.zCoord + dz) == ore) {
						floorOres.add(new int[] { this.xCoord + dx, y, this.zCoord + dz });
					}
				}
			}
		}

		if(floorOres.isEmpty()) {
			this.state = STATE_IDLE;
			return;
		}

		Random rand = this.worldObj.rand;
		int keepCount = (floorOres.size() > 14) ? (1 + rand.nextInt(2)) : 0;
		List<int[]> ejectaOrigins = new ArrayList<int[]>(floorOres.size());
		for(int i = 0; i < floorOres.size(); i++) {
			int[] pos = floorOres.get(i);
			int d2 = (pos[0] - this.xCoord) * (pos[0] - this.xCoord) + (pos[2] - this.zCoord) * (pos[2] - this.zCoord);
			if(keepCount > 0 && d2 >= 20 && rand.nextInt(4) == 0) {
				keepCount--;
				continue;
			}
			ejectaOrigins.add(pos);
			if(pos[1] <= targetLavaY) {
				this.worldObj.setBlock(pos[0], pos[1], pos[2], Blocks.lava, 0, 3);
			} else {
				this.worldObj.setBlockToAir(pos[0], pos[1], pos[2]);
			}
		}

		// 2) 为每块凝晶矿分配去重落点：60% 飞越火山口缘砸向火山外壁斜坡，40% 砸入火山口内壁；
		//    并在飞向外壁的弹道中以低概率夹带 1~2 块深部地幔「星辉凝核矿」
		Block starmetalNucleus = ModBlocks.ore_starmetal_nucleus;
		int starmetalBudget = 0;
		if(starmetalNucleus != null) {
			float roll = rand.nextFloat();
			if(ejectaOrigins.size() >= 16) {
				starmetalBudget = (roll < 0.25F) ? 2 : 1;
			} else if(roll < 0.15F) {
				starmetalBudget = 2;
			} else if(roll < 0.70F) {
				starmetalBudget = 1;
			}
		}

		List<Integer> arcBuf = new ArrayList<Integer>(ejectaOrigins.size() * 7);
		Set<Long> usedTargets = new HashSet<Long>();
		int total = ejectaOrigins.size();
		List<PendingWallImpact> outerImpacts = new ArrayList<PendingWallImpact>();
		for(int i = 0; i < total; i++) {
			int[] src = ejectaOrigins.get(i);
			double baseAngle = (Math.PI * 2.0D * i) / Math.max(1, total) + (rand.nextDouble() - 0.5D) * 0.45D;
			boolean sendOuter = (rand.nextFloat() < OUTER_WALL_RATIO);

			int[] target = sendOuter
					? findOuterSlopeImpactTarget(baseAngle, rand, usedTargets)
					: findCraterWallImpactTarget(targetLavaY, baseAngle, rand, usedTargets);
			boolean landedOuter = sendOuter && (target != null);
			if(target == null) {
				// 兜底：若该方向外坡未找到合适岩面则回退内壁
				target = findCraterWallImpactTarget(targetLavaY, baseAngle, rand, usedTargets);
			}
			if(target == null) continue;
			usedTargets.add(packPos(target[0], target[1], target[2]));

			double dist = Math.sqrt(
					(target[0] - src[0]) * (target[0] - src[0])
					+ (target[1] - src[1]) * (target[1] - src[1])
					+ (target[2] - src[2]) * (target[2] - src[2]));
			int flightTicks = landedOuter
					? Math.max(22, Math.min(44, (int) Math.round(14.0D + dist * 0.72D + rand.nextInt(6))))
					: Math.max(10, Math.min(26, (int) Math.round(8.0D + dist * 0.55D + rand.nextInt(5))));

			PendingWallImpact imp = new PendingWallImpact(target[0], target[1], target[2], flightTicks, ore, false);
			this.pendingImpacts.add(imp);
			if(landedOuter) {
				outerImpacts.add(imp);
			}
			arcBuf.add(Integer.valueOf(src[0]));
			arcBuf.add(Integer.valueOf(src[1]));
			arcBuf.add(Integer.valueOf(src[2]));
			arcBuf.add(Integer.valueOf(target[0]));
			arcBuf.add(Integer.valueOf(target[1]));
			arcBuf.add(Integer.valueOf(target[2]));
			arcBuf.add(Integer.valueOf(flightTicks));
		}

		// 将本次喷发分配到的 1~2 块「星辉凝核矿」随机升级到外壁落点（若无外壁落点则退回全体落点）
		if(starmetalBudget > 0 && starmetalNucleus != null) {
			List<PendingWallImpact> pool = !outerImpacts.isEmpty() ? outerImpacts : this.pendingImpacts;
			int n = Math.min(starmetalBudget, pool.size());
			for(int k = 0; k < n; k++) {
				int pickIdx = rand.nextInt(pool.size());
				PendingWallImpact old = pool.remove(pickIdx);
				int idxInPending = this.pendingImpacts.indexOf(old);
				if(idxInPending >= 0) {
					this.pendingImpacts.set(idxInPending,
							new PendingWallImpact(old.tx, old.ty, old.tz, old.ticksLeft, starmetalNucleus, false));
				}
			}
		}

		// 每次火山大喷发有 25% 概率（且至多第 5 次喷发保底必出），于其中 1 块火山喷发矿的正上方生成「稳定X晶体簇」
		// 仅筛选上方一格为空气的落点（优先选露天外壁坡面），确保晶体簇严格生长在火山产生的矿石正上方
		if(ModBlocks.xen_crystal_cluster != null && !this.pendingImpacts.isEmpty()) {
			boolean hitPity = (this.eruptionsSinceXen >= XEN_CLUSTER_PITY_MAX - 1);
			if(hitPity || rand.nextFloat() < XEN_CLUSTER_CHANCE) {
				List<PendingWallImpact> outerAir = new ArrayList<PendingWallImpact>();
				List<PendingWallImpact> allAir = new ArrayList<PendingWallImpact>();
				for(int i = 0; i < this.pendingImpacts.size(); i++) {
					PendingWallImpact c = this.pendingImpacts.get(i);
					if(c.ty < 250 && this.worldObj.blockExists(c.tx, c.ty + 1, c.tz)
							&& this.worldObj.isAirBlock(c.tx, c.ty + 1, c.tz)) {
						allAir.add(c);
						if(outerImpacts.contains(c)) {
							outerAir.add(c);
						}
					}
				}
				List<PendingWallImpact> xenPool = !outerAir.isEmpty() ? outerAir
						: (!allAir.isEmpty() ? allAir : (!outerImpacts.isEmpty() ? outerImpacts : this.pendingImpacts));
				PendingWallImpact picked = xenPool.get(rand.nextInt(xenPool.size()));
				int idxInPending = this.pendingImpacts.indexOf(picked);
				if(idxInPending >= 0) {
					this.pendingImpacts.set(idxInPending,
							new PendingWallImpact(picked.tx, picked.ty, picked.tz, picked.ticksLeft, picked.blockToPlace, true));
				}
			}
			// 先累加一次喷发计数；待晶体簇在 tickPendingImpacts 实际成功生成于火山矿上方后再清零，避免落点失效吞保底
			this.eruptionsSinceXen++;
		}

		// 3) 火山口核心区强力气浪击飞与热浪冲击波
		AxisAlignedBB blastBox = AxisAlignedBB.getBoundingBox(
				this.xCoord - 14.0D, targetLavaY - 2.0D, this.zCoord - 14.0D,
				this.xCoord + 14.0D, targetLavaY + 34.0D, this.zCoord + 14.0D);
		List<EntityLivingBase> entities = this.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, blastBox);
		if(entities != null) {
			for(int i = 0; i < entities.size(); i++) {
				EntityLivingBase e = entities.get(i);
				if(e == null || !e.isEntityAlive()) continue;
				if(e instanceof EntityPlayer && ((EntityPlayer) e).capabilities.isCreativeMode) continue;
				double dx = e.posX - (this.xCoord + 0.5D);
				double dz = e.posZ - (this.zCoord + 0.5D);
				double horiz = Math.sqrt(dx * dx + dz * dz);
				if(horiz > 15.0D) continue;
				double power = Math.max(0.25D, 1.0D - horiz / 15.0D);
				double nx = (horiz > 0.05D) ? (dx / horiz) : (rand.nextDouble() - 0.5D);
				double nz = (horiz > 0.05D) ? (dz / horiz) : (rand.nextDouble() - 0.5D);
				e.motionX += nx * (1.25D * power);
				e.motionZ += nz * (1.25D * power);
				e.motionY += 1.05D + 0.70D * power;
				e.velocityChanged = true;
				e.attackEntityFrom(DamageSource.lava, (float) (10.0D * power));
			}
		}

		// 4) 广播大喷发视听与抛射弹道包（220 格内玩家均可目睹冲天火山喷柱与雷鸣震感）
		int[] arcs = new int[arcBuf.size()];
		for(int i = 0; i < arcBuf.size(); i++) {
			arcs[i] = arcBuf.get(i).intValue();
		}
		if(ModNetwork.NETWORK != null) {
			ModNetwork.NETWORK.sendToAllAround(
					new VolcanoEruptionPacket(VolcanoEruptionPacket.PHASE_BLAST, this.xCoord, targetLavaY, this.zCoord, arcs),
					new NetworkRegistry.TargetPoint(this.worldObj.provider.dimensionId,
							this.xCoord + 0.5D, targetLavaY + 2.0D, this.zCoord + 0.5D, 220.0D));
		}

		this.state = STATE_ERUPTING;
		this.stateTicks = 0;
		markDirty();
	}

	private static Long packPos(int x, int y, int z) {
		return Long.valueOf((((long) (x & 0x3FFFFFF)) << 38) | (((long) (z & 0x3FFFFFF)) << 12) | (long) (y & 0xFFF));
	}

	/** 为 60% 的喷发凝晶矿定位火山外壁斜坡落点（距中心 14~34 格的外侧玄武岩坡面）。 */
	private int[] findOuterSlopeImpactTarget(double angle, Random rand, Set<Long> usedTargets) {
		for(int retry = 0; retry < 16; retry++) {
			double a = angle + (retry == 0 ? 0.0D : (rand.nextDouble() - 0.5D) * 1.05D);
			double dist = 14.0D + rand.nextDouble() * 20.0D; // 14..34 格，覆盖火山口外侧中上玄武岩外壁（严格在 ±36 加载区内）
			int wx = this.xCoord + (int) Math.round(Math.cos(a) * dist);
			int wz = this.zCoord + (int) Math.round(Math.sin(a) * dist);
			if(!this.worldObj.blockExists(wx, 100, wz)) continue;

			for(int y = 122; y >= EuropaLostMode.SEA_LEVEL + 4; y--) {
				Block b = this.worldObj.getBlock(wx, y, wz);
				if(b == Blocks.air) continue;
				if(isReplaceableVolcanoWall(b) && !usedTargets.contains(packPos(wx, y, wz))) {
					return new int[] { wx, y, wz };
				}
				if(isVolcanoProducedOre(b) && y < 121
						&& this.worldObj.getBlock(wx, y + 1, wz) == Blocks.air
						&& !usedTargets.contains(packPos(wx, y + 1, wz))) {
					return new int[] { wx, y + 1, wz };
				}
				break;
			}
		}
		return null;
	}

	private boolean isVolcanoProducedOre(Block b) {
		if(b == null) return false;
		return (ModBlocks.ore_volcanic_sinter != null && b == ModBlocks.ore_volcanic_sinter)
				|| (ModBlocks.ore_starmetal_nucleus != null && b == ModBlocks.ore_starmetal_nucleus);
	}

	/** 沿水平方位角向外扫描，定位火山口内壁暴露的天然岩壁面。 */
	private int[] findCraterWallImpactTarget(int lavaY, double angle, Random rand, Set<Long> usedTargets) {
		double cos = Math.cos(angle);
		double sin = Math.sin(angle);

		for(int retry = 0; retry < 8; retry++) {
			double a = angle + (retry == 0 ? 0.0D : (rand.nextDouble() - 0.5D) * 0.85D);
			double c = (retry == 0) ? cos : Math.cos(a);
			double s = (retry == 0) ? sin : Math.sin(a);
			int targetY = Math.min(119, lavaY + 3 + rand.nextInt(21));

			int lastAirX = Integer.MIN_VALUE;
			int lastAirZ = Integer.MIN_VALUE;
			for(int step = 4; step <= 18; step++) {
				int wx = this.xCoord + (int) Math.round(c * step);
				int wz = this.zCoord + (int) Math.round(s * step);
				Block b = this.worldObj.getBlock(wx, targetY, wz);
				if(b == Blocks.air) {
					lastAirX = wx;
					lastAirZ = wz;
					continue;
				}
				if(isReplaceableVolcanoWall(b) && !usedTargets.contains(packPos(wx, targetY, wz))) {
					return new int[] { wx, targetY, wz };
				}
				if(b == ModBlocks.ore_volcanic_sinter && lastAirX != Integer.MIN_VALUE
						&& !usedTargets.contains(packPos(lastAirX, targetY, lastAirZ))
						&& this.worldObj.getBlock(lastAirX, targetY - 1, lastAirZ) != ModBlocks.hydrothermal_vent) {
					return new int[] { lastAirX, targetY, lastAirZ };
				}
				break;
			}
		}
		return null;
	}

	private boolean isReplaceableVolcanoWall(Block b) {
		if(b == null || b == Blocks.air
				|| b == ModBlocks.hydrothermal_vent
				|| b == ModBlocks.volcano_magma_vent
				|| b == ModBlocks.ore_starmetal_nucleus
				|| b == ModBlocks.xen_crystal_cluster) {
			return false;
		}
		return b == com.hbm.blocks.ModBlocks.basalt
				|| b == com.hbm.blocks.ModBlocks.stone_gneiss
				|| b == ModBlocks.eeloo_rock
				|| b == ModBlocks.corroded_seabed_rock
				|| b == Blocks.obsidian
				|| b == Blocks.stone;
	}

	private void tickPendingImpacts() {
		Block defaultOre = ModBlocks.ore_volcanic_sinter;
		if(defaultOre == null) {
			this.pendingImpacts.clear();
			return;
		}
		Iterator<PendingWallImpact> it = this.pendingImpacts.iterator();
		while(it.hasNext()) {
			PendingWallImpact imp = it.next();
			imp.ticksLeft--;
			if(imp.ticksLeft > 0) continue;
			it.remove();

			if(!this.worldObj.blockExists(imp.tx, imp.ty, imp.tz)) continue;
			Block cur = this.worldObj.getBlock(imp.tx, imp.ty, imp.tz);
			// 1) 先在目标位嵌入火山喷发矿（火山凝晶矿 / 星辉凝核矿）
			if(isReplaceableVolcanoWall(cur) || cur == Blocks.air) {
				Block toPlace = (imp.blockToPlace != null) ? imp.blockToPlace : defaultOre;
				this.worldObj.setBlock(imp.tx, imp.ty, imp.tz, toPlace, 0, 3);
				if(toPlace == ModBlocks.ore_starmetal_nucleus) {
					this.worldObj.playSoundEffect(imp.tx + 0.5D, imp.ty + 0.5D, imp.tz + 0.5D,
							"random.orb", 0.9F, 0.65F);
				}
			}
			// 2) 稳定X晶体簇严格只能生长在火山产生的矿石正上方（矿石顶部必须为空气）
			if(imp.spawnXenCluster && ModBlocks.xen_crystal_cluster != null && imp.ty < 250) {
				Block baseOre = this.worldObj.getBlock(imp.tx, imp.ty, imp.tz);
				if(isVolcanoProducedOre(baseOre) && this.worldObj.isAirBlock(imp.tx, imp.ty + 1, imp.tz)) {
					this.worldObj.setBlock(imp.tx, imp.ty + 1, imp.tz, ModBlocks.xen_crystal_cluster, 0, 3);
					this.worldObj.playSoundEffect(imp.tx + 0.5D, imp.ty + 1.5D, imp.tz + 0.5D,
							"random.orb", 1.0F, 1.35F);
					this.eruptionsSinceXen = 0;
					markDirty();
				}
			}
		}
	}

	private boolean isAdjacentToLava(int x, int y, int z) {
		return isLava(x + 1, y, z) || isLava(x - 1, y, z)
				|| isLava(x, y, z + 1) || isLava(x, y, z - 1)
				|| isLava(x, y - 1, z);
	}

	private boolean isLava(int x, int y, int z) {
		Block b = this.worldObj.getBlock(x, y, z);
		return b == Blocks.lava || b == Blocks.flowing_lava;
	}

	private boolean isHorizontallyAdjacentToSolid(int x, int y, int z) {
		return isSolidRim(x + 1, y, z) || isSolidRim(x - 1, y, z)
				|| isSolidRim(x, y, z + 1) || isSolidRim(x, y, z - 1);
	}

	private boolean isSolidRim(int x, int y, int z) {
		Block b = this.worldObj.getBlock(x, y, z);
		return b != null && b != Blocks.air && !b.getMaterial().isLiquid();
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		this.lavaLevel = nbt.getInteger("lavaLevel");
		this.ticker = nbt.getInteger("ticker");
		this.state = nbt.getInteger("eruptState");
		this.stateTicks = nbt.getInteger("eruptTicks");
		this.cooldown = nbt.getInteger("eruptCooldown");
		this.eruptionsSinceXen = Math.max(0, nbt.getInteger("eruptionsSinceXen"));
		if(this.state == STATE_ERUPTING) {
			this.state = STATE_IDLE;
			this.stateTicks = 0;
		}
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		nbt.setInteger("lavaLevel", this.lavaLevel);
		nbt.setInteger("ticker", this.ticker);
		nbt.setInteger("eruptState", this.state);
		nbt.setInteger("eruptTicks", this.stateTicks);
		nbt.setInteger("eruptCooldown", this.cooldown);
		nbt.setInteger("eruptionsSinceXen", this.eruptionsSinceXen);
	}
}
