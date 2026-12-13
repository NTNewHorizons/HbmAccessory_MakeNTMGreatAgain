package com.makentmgreatagain.brew;

import java.util.Locale;
import java.util.Random;

import com.hbm.handler.radiation.ChunkRadiationManager;
import com.makentmgreatagain.brew.BrewData.BrewEffect;
import com.makentmgreatagain.tileentity.TileEntityDisplayBottle;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.potion.Potion;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.BiomeGenOcean;

/**
 * 暗窖自然陈化核心引擎（同时供服务端 TileEntityDisplayBottle 每日结算与客户端蹲下 HUD 诊断复用）：
 * <ul>
 *   <li>常规 6 类风土（暗室 / 橡木窖 / 深层石窖 / 冰窖 / 辐射地窖 / 高温地窖），天空光照 &le; 8 即开始陈化；</li>
 *   <li>12 种隐藏地窖条件独立判定（可建复合地窖或跨窖轮陈，单瓶最多同时带 3 种事件级独有机制）；</li>
 *   <li>5 种陈年随机异变（留底续杯 / 续命回甘 / 大口快饮 / 化伤为血 / 弹跳碎瓶），同地窖也能开出不同惊喜；</li>
 *   <li>邻瓶共振（S/S+ 名酒带动 vs 废液/高辐串味）、瓶内天然起泡、低度酒过熟醋化、3/7/15/30 天节点质变。</li>
 * </ul>
 */
public final class BrewCellar {

	private BrewCellar() {}

	public static final int TERROIR_PLAIN = 0; // 暗室
	public static final int TERROIR_OAK   = 1; // 橡木窖
	public static final int TERROIR_DEEP  = 2; // 深层石窖
	public static final int TERROIR_CRYO  = 3; // 冰窖
	public static final int TERROIR_RAD   = 4; // 辐射地窖
	public static final int TERROIR_HEAT  = 5; // 高温地窖

	public static final int MAX_SKY_LIGHT = 8;
	public static final int MAX_CELLAR_DAYS = 50;
	public static final int TICKS_PER_DAY = 24000;
	public static final int STEP_INTERVAL = 200;

	public static final class CellarEnv {
		public int skyLight;
		public boolean canAge;
		public int terroir = TERROIR_PLAIN;
		/** 当前位置同时满足的全部隐藏地窖条件位掩码（允许复合地窖同时点亮多个！） */
		public int secretMask = 0;
		public float envRad = 0.0F;
		/** 不含邻瓶好酒加成的单步陈化刻数 */
		public int baseTicksPerStep = STEP_INTERVAL;
		public int ticksPerStep = STEP_INTERVAL;
		/** 该格中至少有一瓶酒实际受到「另一瓶」好酒带动 */
		public boolean hasMentor = false;
		public String mentorTag = null;
		/** 该格中至少有一瓶正常酒实际受到「另一瓶」劣酒/辐射废液串味 */
		public boolean hasTaint = false;

		boolean externalMentor = false;
		String externalMentorTag = null;
		boolean externalTaint = false;
		int selfMentorCount = 0;
		int selfFirstMentorIdx = -1;
		String selfMentorTag1 = null;
		String selfMentorTag2 = null;
		int selfTaintCount = 0;

		public boolean hasSecret(int bitIndex) {
			return bitIndex >= 0 && bitIndex < BrewData.SECRET_COUNT && (secretMask & (1 << bitIndex)) != 0;
		}

		public boolean hasAnySecret() {
			return secretMask != 0;
		}

		public float getSpeedMultiplier() {
			return (float) ticksPerStep / (float) STEP_INTERVAL;
		}

		/** 判断同格第 slotIdx 瓶酒是否受到「另一瓶」好酒带动（绝不自己带动自己）。 */
		public boolean hasMentorFor(int slotIdx, BrewData d) {
			if(externalMentor) return true;
			if(selfMentorCount <= 0) return false;
			if(slotIdx < 0) return hasMentor;
			return isMentorSource(d) ? (selfMentorCount >= 2) : (selfMentorCount >= 1);
		}

		/** 获取带动第 slotIdx 瓶酒的好酒风味标签（优先取邻格或同格另一瓶好酒的标签）。 */
		public String getMentorTagFor(int slotIdx, BrewData d) {
			if(externalMentorTag != null) return externalMentorTag;
			if(slotIdx >= 0 && slotIdx == selfFirstMentorIdx) {
				return selfMentorTag2;
			}
			return selfMentorTag1 != null ? selfMentorTag1 : mentorTag;
		}

		/** 判断同格第 slotIdx 瓶酒是否受到「另一瓶」劣酒/辐射废液串味（绝不自己污染自己）。 */
		public boolean hasTaintFor(int slotIdx, BrewData d) {
			if(isTaintSource(d)) return false;
			if(externalTaint) return true;
			if(slotIdx < 0) return hasTaint;
			return selfTaintCount >= 1;
		}

		/** 计算同格第 slotIdx 瓶酒本步实际获得的陈化刻数。 */
		public int getTicksPerStepFor(int slotIdx, BrewData d) {
			int gain = baseTicksPerStep;
			if(hasMentorFor(slotIdx, d)) {
				gain += 50;
			}
			return Math.min(640, Math.max(STEP_INTERVAL, gain));
		}
	}

	/** 扫描指定坐标的暗窖环境、全部 12 种隐藏地窖条件与邻瓶共振状态。 */
	public static CellarEnv analyze(World world, int x, int y, int z, TileEntityDisplayBottle self) {
		return analyze(world, x, y, z, self, false);
	}

	/** 扫描指定坐标的环境与全部 12 种隐藏地窖条件；酒桶盖盖陈化时传入 ignoreLight=true 不受天空光照限制。 */
	public static CellarEnv analyze(World world, int x, int y, int z, TileEntityDisplayBottle self, boolean ignoreLight) {
		CellarEnv env = new CellarEnv();
		if(world == null) return env;

		env.skyLight = world.getSavedLightValue(EnumSkyBlock.Sky, x, y, z);
		env.canAge = ignoreLight || env.skyLight <= MAX_SKY_LIGHT;

		int woodBlocks = 0;
		int bookshelves = 0;
		int stoneBlocks = 0;
		int obsidianBlocks = 0;
		int iceBlocks = 0;
		int heatBlocks = 0;
		int furnaceHeatBlocks = 0;
		int waterBlocks = 0;
		int bedrockBlocks = 0;
		int endBlocks = 0;
		int preciousBlocks = 0;
		int myceliumBlocks = 0;
		int mushroomBlocks = 0;
		int redstoneBlocks = 0;
		int electricBlocks = 0;
		int leadShieldBlocks = 0;
		int workshopBlocks = 0;
		int explosiveBlocks = 0;

		for(int dx = -1; dx <= 1; dx++) {
			for(int dy = -1; dy <= 1; dy++) {
				for(int dz = -1; dz <= 1; dz++) {
					if(dx == 0 && dy == 0 && dz == 0) continue;
					Block b = world.getBlock(x + dx, y + dy, z + dz);
					if(b == null || b == Blocks.air) continue;

					if(b == Blocks.log || b == Blocks.log2 || b == Blocks.planks) {
						woodBlocks++;
					} else if(b == Blocks.bookshelf) {
						woodBlocks++;
						bookshelves++;
					} else if(b == Blocks.obsidian) {
						stoneBlocks++;
						obsidianBlocks++;
					} else if(b == Blocks.stone || b == Blocks.stonebrick || b == Blocks.cobblestone
							|| b == Blocks.brick_block || b == Blocks.hardened_clay || b == Blocks.stained_hardened_clay
							|| b == com.makentmgreatagain.init.ModBlocks.eeloo_rock
							|| b == com.makentmgreatagain.init.ModBlocks.eeloo_cobblestone
							|| b == com.makentmgreatagain.init.ModBlocks.eeloo_stone_bricks
							|| b == com.makentmgreatagain.init.ModBlocks.eeloo_chiseled_stone_bricks) {
						stoneBlocks++;
					} else if(b == Blocks.ice || b == Blocks.packed_ice || b == Blocks.snow) {
						iceBlocks++;
					} else if(b == Blocks.lava || b == Blocks.flowing_lava || b == Blocks.fire) {
						heatBlocks += 2;
						furnaceHeatBlocks += 2;
					} else if(b == Blocks.furnace || b == Blocks.lit_furnace) {
						furnaceHeatBlocks += 2;
					} else if(b == Blocks.netherrack || b == Blocks.nether_brick) {
						heatBlocks++;
						furnaceHeatBlocks++;
					} else if(b == Blocks.water || b == Blocks.flowing_water) {
						waterBlocks++;
					} else if(b == Blocks.bedrock) {
						bedrockBlocks++;
					} else if(b == Blocks.end_stone || b == Blocks.ender_chest) {
						endBlocks++;
					} else if(b == Blocks.gold_block || b == Blocks.diamond_block || b == Blocks.emerald_block) {
						preciousBlocks++;
					} else if(b == Blocks.mycelium) {
						myceliumBlocks++;
					} else if(b == Blocks.brown_mushroom_block || b == Blocks.red_mushroom_block
							|| b == Blocks.brown_mushroom || b == Blocks.red_mushroom) {
						mushroomBlocks++;
					} else if(b == Blocks.redstone_block) {
						redstoneBlocks++;
					} else if(b == Blocks.iron_block || b == Blocks.anvil || b == Blocks.crafting_table) {
						workshopBlocks++;
					} else if(b == Blocks.tnt) {
						explosiveBlocks++;
					} else {
						String unloc = b.getUnlocalizedName();
						if(unloc != null) {
							String low = unloc.toLowerCase(Locale.ROOT);
							if(low.contains("mush")) {
								mushroomBlocks++;
							} else if(low.contains("cable") || low.contains("battery") || low.contains("coil")
									|| low.contains("transformer") || low.contains("capacitor") || low.contains("substation")) {
								electricBlocks++;
							} else if(low.contains("lead") || low.contains("concrete") || low.contains("brick_concrete")
									|| low.contains("ducrete") || low.contains("cmb")) {
								leadShieldBlocks++;
							} else if(low.contains("furnace") || low.contains("crucible") || low.contains("foundry")
									|| low.contains("boiler") || low.contains("heater")) {
								furnaceHeatBlocks += 2;
							} else if(low.contains("tnt") || low.contains("det_") || low.contains("c4")
									|| low.contains("semtex") || low.contains("mine_") || low.contains("explosive")) {
								explosiveBlocks++;
							} else if(low.contains("anvil") || low.contains("steel") || low.contains("iron")) {
								workshopBlocks++;
							}
						}
					}
				}
			}
		}

		if(world.isRemote && self != null) {
			env.envRad = self.getSyncedEnvRad();
		} else {
			try {
				env.envRad = ChunkRadiationManager.proxy.getRadiation(world, x, y, z);
			} catch(Throwable ignored) {
				env.envRad = 0.0F;
			}
		}

		// 扫描同格与六邻格展示酒瓶，判定邻瓶好酒带动与串味污染
		scanNeighborBottles(world, x, y, z, self, env);

		// 常规风土判定
		int dim = world.provider != null ? world.provider.dimensionId : 0;
		if(env.envRad >= 0.5F) {
			env.terroir = TERROIR_RAD;
		} else if(dim == -1 || heatBlocks >= 4) {
			env.terroir = TERROIR_HEAT;
		} else if(iceBlocks >= 4) {
			env.terroir = TERROIR_CRYO;
		} else if(y <= 24 && stoneBlocks >= 6) {
			env.terroir = TERROIR_DEEP;
		} else if(woodBlocks >= 4) {
			env.terroir = TERROIR_OAK;
		} else {
			env.terroir = TERROIR_PLAIN;
		}

		// 12 种 HBM 隐藏地窖条件独立扫描（互不互斥，复合地窖可同时点亮多项！）
		if(env.canAge) {
			BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
			String bName = (biome != null && biome.biomeName != null) ? biome.biomeName.toLowerCase(Locale.ROOT) : "";
			boolean isOcean = (biome instanceof BiomeGenOcean) || bName.contains("ocean");

			if(isOcean && y <= 48 && waterBlocks >= 6) {
				env.secretMask |= (1 << BrewData.SECRET_BIT_DEEP_SEA);
			}
			if(y <= 8 && bedrockBlocks >= 1 && obsidianBlocks >= 4) {
				env.secretMask |= (1 << BrewData.SECRET_BIT_BEDROCK);
			}
			if(dim == 1 && endBlocks >= 4) {
				env.secretMask |= (1 << BrewData.SECRET_BIT_END_VOID);
			}
			if(preciousBlocks >= 4 && bookshelves >= 2) {
				env.secretMask |= (1 << BrewData.SECRET_BIT_GILDED);
			}
			if(myceliumBlocks >= 2 || mushroomBlocks >= 3) {
				env.secretMask |= (1 << BrewData.SECRET_BIT_MYCELIUM);
			}
			if(iceBlocks >= 4 && env.envRad >= 2.0F) {
				env.secretMask |= (1 << BrewData.SECRET_BIT_CRYO_RAD);
			}
			if(dim == -1 || furnaceHeatBlocks >= 4) {
				env.secretMask |= (1 << BrewData.SECRET_BIT_FURNACE);
			}
			if(redstoneBlocks >= 4 || electricBlocks >= 3) {
				env.secretMask |= (1 << BrewData.SECRET_BIT_REDSTONE);
			}
			if(leadShieldBlocks >= 6 && env.envRad >= 0.5F) {
				env.secretMask |= (1 << BrewData.SECRET_BIT_LEAD_SHIELD);
			}
			if(workshopBlocks >= 6) {
				env.secretMask |= (1 << BrewData.SECRET_BIT_WORKSHOP);
			}
			if(y >= 160) {
				env.secretMask |= (1 << BrewData.SECRET_BIT_SKY_LOFT);
			}
			if(obsidianBlocks >= 4 && explosiveBlocks >= 2) {
				env.secretMask |= (1 << BrewData.SECRET_BIT_ORDNANCE);
			}
		}

		// 计算陈化速度倍率
		int gain = STEP_INTERVAL;
		switch(env.terroir) {
		case TERROIR_HEAT: gain = 290; break;
		case TERROIR_DEEP: gain = 260; break;
		case TERROIR_CRYO: gain = 250; break;
		case TERROIR_OAK:  gain = woodBlocks >= 6 ? 250 : 225; break;
		case TERROIR_RAD:
			gain = Math.min(450, (int) (250 * (1.10F + Math.min(0.70F, env.envRad * 0.06F))));
			break;
		default:
			if(stoneBlocks >= 6) gain = 230;
			break;
		}

		if(env.hasSecret(BrewData.SECRET_BIT_CRYO_RAD))    gain = Math.max(gain, 500);
		if(env.hasSecret(BrewData.SECRET_BIT_END_VOID))    gain = Math.max(gain, 360);
		if(env.hasSecret(BrewData.SECRET_BIT_REDSTONE))    gain = Math.max(gain, 350);
		if(env.hasSecret(BrewData.SECRET_BIT_MYCELIUM))    gain = Math.max(gain, 330);
		if(env.hasSecret(BrewData.SECRET_BIT_FURNACE))     gain = Math.max(gain, 320);
		if(env.hasSecret(BrewData.SECRET_BIT_LEAD_SHIELD)) gain = Math.max(gain, 310);
		if(env.hasSecret(BrewData.SECRET_BIT_DEEP_SEA))    gain = Math.max(gain, 290);
		if(env.hasSecret(BrewData.SECRET_BIT_SKY_LOFT))    gain = Math.max(gain, 290);
		if(env.hasSecret(BrewData.SECRET_BIT_GILDED))      gain = Math.max(gain, 280);
		if(env.hasSecret(BrewData.SECRET_BIT_ORDNANCE))    gain = Math.max(gain, 280);
		if(env.hasSecret(BrewData.SECRET_BIT_BEDROCK))     gain = Math.max(gain, 270);
		if(env.hasSecret(BrewData.SECRET_BIT_WORKSHOP))    gain = Math.max(gain, 265);

		int secretCount = Integer.bitCount(env.secretMask);
		if(secretCount >= 2) {
			gain += (secretCount - 1) * 35; // 复合地窖额外小幅提速
		}
		env.baseTicksPerStep = Math.min(640, Math.max(STEP_INTERVAL, gain));
		if(env.hasMentor) {
			gain += 50; // 邻瓶好酒带动 +0.25×
		}
		env.ticksPerStep = Math.min(640, Math.max(STEP_INTERVAL, gain));
		return env;
	}

	private static void scanNeighborBottles(World world, int x, int y, int z,
			TileEntityDisplayBottle self, CellarEnv env) {
		// 1) 扫描六邻格展示酒瓶（外部邻居）
		int[][] dirs = new int[][] {
				{ 1, 0, 0 }, { -1, 0, 0 }, { 0, 0, 1 }, { 0, 0, -1 }, { 0, 1, 0 }, { 0, -1, 0 }
		};
		for(int k = 0; k < dirs.length; k++) {
			TileEntity te = world.getTileEntity(x + dirs[k][0], y + dirs[k][1], z + dirs[k][2]);
			if(!(te instanceof TileEntityDisplayBottle)) continue;
			TileEntityDisplayBottle bte = (TileEntityDisplayBottle) te;
			int n = bte.getCount();
			for(int i = 0; i < n; i++) {
				BrewData bd = bte.getBrewDataAt(i);
				if(bd == null) continue;
				if(isTaintSource(bd)) {
					env.externalTaint = true;
				} else if(isMentorSource(bd)) {
					env.externalMentor = true;
					if(env.externalMentorTag == null) {
						env.externalMentorTag = pickShareableTag(bd);
					}
				}
			}
		}

		// 2) 扫描同格酒瓶，严格排除“单瓶自己带动自己 / 自己污染自己”
		TileEntityDisplayBottle own = self;
		if(own == null) {
			TileEntity te = world.getTileEntity(x, y, z);
			if(te instanceof TileEntityDisplayBottle) own = (TileEntityDisplayBottle) te;
		}

		int selfFilledCount = 0;
		int selfNonTaintCount = 0;
		if(own != null) {
			int n = own.getCount();
			for(int i = 0; i < n; i++) {
				BrewData bd = own.getBrewDataAt(i);
				if(bd == null) continue;
				selfFilledCount++;
				if(isTaintSource(bd)) {
					env.selfTaintCount++;
				} else {
					selfNonTaintCount++;
					if(isMentorSource(bd)) {
						env.selfMentorCount++;
						String tag = pickShareableTag(bd);
						if(env.selfFirstMentorIdx < 0) {
							env.selfFirstMentorIdx = i;
							env.selfMentorTag1 = tag;
						} else if(env.selfMentorTag2 == null) {
							env.selfMentorTag2 = tag;
						}
					}
				}
			}
		}

		if(own == null) {
			env.hasMentor = env.externalMentor;
			env.hasTaint = env.externalTaint;
		} else {
			env.hasMentor = (env.externalMentor && selfFilledCount > 0)
					|| (env.selfMentorCount >= 2)
					|| (env.selfMentorCount == 1 && selfFilledCount >= 2);
			env.hasTaint = selfNonTaintCount > 0 && (env.externalTaint || env.selfTaintCount >= 1);
		}
		env.mentorTag = env.externalMentorTag != null ? env.externalMentorTag : env.selfMentorTag1;
	}

	public static boolean isMentorSource(BrewData d) {
		return d != null && !isTaintSource(d) && d.score >= 88.0F && !d.blindLabel;
	}

	public static boolean isTaintSource(BrewData d) {
		if(d == null) return false;
		return d.score < 35.0F
				|| d.flavorTags.contains("工业垃圾")
				|| d.flavorTags.contains("发酵翻车")
				|| d.hazRadiation >= 10.0F
				|| d.residualRad >= 20.0F
				|| d.hazDigamma > 0.0F;
	}

	private static String pickShareableTag(BrewData mentor) {
		for(int i = 0; i < mentor.flavorTags.size(); i++) {
			String t = mentor.flavorTags.get(i);
			if(t == null || t.length() == 0) continue;
			if("地窖老熟".equals(t) || "静置醇熟".equals(t) || "复酿勾兑".equals(t)
					|| "串味污染".equals(t) || "陈年老醋".equals(t)) continue;
			return t;
		}
		return null;
	}

	/**
	 * 为单瓶酒推进 1 个暗窖陈化日（满 24000 刻调用一次）：
	 * 依次执行风土演进、邻瓶共振、起泡/醋化、3/7/15/30 天节点、12 种隐藏地窖多特质叠层与 5 种随机陈年异变。
	 */
	public static void advanceOneDay(BrewData d, CellarEnv env, Random rand) {
		advanceOneDay(d, env, rand, -1);
	}

	public static void advanceOneDay(BrewData d, CellarEnv env, Random rand, int slotIdx) {
		if(d == null || env == null) return;
		boolean mentored = env.hasMentorFor(slotIdx, d);
		boolean tainted = env.hasTaintFor(slotIdx, d);
		String sharedTag = env.getMentorTagFor(slotIdx, d);
		d.cellarDays++;
		d.agingYears++;

		// 1) 初始无陈酿/静置熟化的酒按当前地窖风土自动定型
		if(d.agingMode == BrewData.AGING_NONE || d.agingMode == BrewData.AGING_RESTED) {
			if(env.hasSecret(BrewData.SECRET_BIT_CRYO_RAD) || (env.terroir == TERROIR_RAD && env.envRad >= 2.0F)) {
				d.agingMode = BrewData.AGING_GAMMA;
				d.cherenkovGlow = true;
			} else if(env.terroir == TERROIR_CRYO) {
				d.agingMode = BrewData.AGING_CRYO;
			} else if(env.terroir == TERROIR_OAK) {
				d.agingMode = BrewData.AGING_NATURAL;
			} else if(env.terroir == TERROIR_DEEP) {
				d.agingMode = BrewData.AGING_STONE;
			} else {
				d.agingMode = BrewData.AGING_RESTED;
			}
		}

		// 2) 基础评分与酸苦柔化
		float scoreCap = 96.0F;
		if(d.cellarDays >= 15) scoreCap = 98.5F;
		if(env.hasSecret(BrewData.SECRET_BIT_BEDROCK) || env.hasSecret(BrewData.SECRET_BIT_GILDED)
				|| env.hasSecret(BrewData.SECRET_BIT_CRYO_RAD) || d.getCellarSecretCount() >= 2) {
			scoreCap = 100.0F;
		}
		boolean isBadSlop = d.score < 35.0F || d.flavorTags.contains("工业垃圾") || d.flavorTags.contains("发酵翻车");
		if(!isBadSlop && d.score < scoreCap) {
			float bump = (env.terroir != TERROIR_PLAIN) ? 1.2F : 0.8F;
			if(env.hasSecret(BrewData.SECRET_BIT_GILDED)) bump *= 1.7F;
			else if(env.hasAnySecret()) bump *= 1.3F;
			if(mentored && d.score < 92.0F) bump += 0.4F;
			d.score = Math.min(scoreCap, Math.round((d.score + bump) * 10.0F) / 10.0F);
			d.bitter = Math.max(0, d.bitter - (env.terroir == TERROIR_DEEP || env.terroir == TERROIR_OAK ? 2 : 1));
			d.sour = Math.max(0, d.sour - (env.terroir == TERROIR_DEEP ? 2 : 1));
		}

		// 3) 常规风土每日演化
		applyTerroirDailyEvolution(d, env, rand);

		// 4) 邻瓶共振：好酒带动 vs 串味污染
		if(mentored && !isBadSlop && d.cellarDays >= 5 && !d.hasCellarFlag(BrewData.CELLAR_BIT_MENTOR_BLESS)) {
			if(rand == null || rand.nextFloat() < 0.35F) {
				d.cellarFlags |= BrewData.CELLAR_BIT_MENTOR_BLESS;
				d.xpBonus = Math.min(350, d.xpBonus + 18);
				if(sharedTag != null) {
					addOrReplaceTag(d, sharedTag, "静置醇熟");
				}
			}
		}
		if(tainted && !isTaintSource(d) && !env.hasSecret(BrewData.SECRET_BIT_END_VOID)
				&& !env.hasSecret(BrewData.SECRET_BIT_CRYO_RAD)) {
			if(rand != null && rand.nextFloat() < 0.30F) {
				d.score = Math.max(15.0F, Math.round((d.score - 0.8F) * 10.0F) / 10.0F);
				d.residualRad = Math.round((d.residualRad + 1.5F) * 10.0F) / 10.0F;
				d.normalizeRadiation();
				addOrReplaceTag(d, "串味污染", "静置醇熟");
			}
		}

		// 5) 瓶内二次发酵：天然起泡
		if(!d.hasCellarFlag(BrewData.CELLAR_BIT_SPARKLING) && !d.hasCellarFlag(BrewData.CELLAR_BIT_VINEGAR)
				&& !isBadSlop && d.cellarDays >= 5
				&& (d.routeId == BrewData.ROUTE_CRAFT || d.sweet >= 35) && d.abv < 45.0F) {
			if(rand != null && rand.nextFloat() < 0.22F) {
				d.cellarFlags |= BrewData.CELLAR_BIT_SPARKLING;
				addOrReplaceTag(d, "天然起泡", "静置醇熟");
			}
		}

		// 6) 低度酒过熟醋化（ABV < 12% 且超过 30 天、非低温/末地/深海护存）
		if(!d.hasCellarFlag(BrewData.CELLAR_BIT_VINEGAR) && d.cellarDays > 30
				&& d.abv < 12.0F && !isBadSlop
				&& env.terroir != TERROIR_CRYO
				&& !env.hasSecret(BrewData.SECRET_BIT_END_VOID)
				&& !env.hasSecret(BrewData.SECRET_BIT_DEEP_SEA)
				&& !env.hasSecret(BrewData.SECRET_BIT_CRYO_RAD)) {
			if(rand != null && rand.nextFloat() < 0.16F) {
				d.cellarFlags |= BrewData.CELLAR_BIT_VINEGAR;
				d.abv = 2.0F;
				d.sour = 95;
				d.sweet = Math.max(5, d.sweet / 2);
				d.cureDebuffs = true;
				d.instantHeal = Math.max(d.instantHeal, 4.0F);
				d.antiDizzy = true;
				addOrReplaceTag(d, "陈年老醋", "地窖老熟");
			}
		}

		// 7) 节点质变（3 / 7 / 15 / 30 天）
		if(d.cellarDays >= 3 && !d.flavorTags.contains("地窖老熟") && !d.hasCellarFlag(BrewData.CELLAR_BIT_VINEGAR)) {
			addOrReplaceTag(d, "地窖老熟", "静置醇熟");
		}
		if(d.cellarDays >= 7 && !d.hasCellarFlag(BrewData.CELLAR_BIT_MILESTONE_7)) {
			d.cellarFlags |= BrewData.CELLAR_BIT_MILESTONE_7;
			extendPositiveEffectDurations(d, 1.20F);
			if(env.terroir == TERROIR_OAK) {
				d.antiDizzy = true;
				d.spicy = Math.max(0, d.spicy - 10);
			} else if(env.terroir == TERROIR_DEEP) {
				purifyOneMildDebuff(d);
			} else if(env.terroir == TERROIR_CRYO) {
				d.extinguishFire = true;
				if(d.specialTrait == BrewData.TRAIT_NONE) d.specialTrait = BrewData.TRAIT_CRYO_NOVA;
			}
		}
		if(d.cellarDays >= 15 && !d.hasCellarFlag(BrewData.CELLAR_BIT_MILESTONE_15)) {
			d.cellarFlags |= BrewData.CELLAR_BIT_MILESTONE_15;
			purifyOneMildDebuff(d);
			extendPositiveEffectDurations(d, 1.15F);
			d.xpBonus = Math.min(400, d.xpBonus + 25);
		}
		if(d.cellarDays >= 30 && !d.hasCellarFlag(BrewData.CELLAR_BIT_MILESTONE_30)) {
			d.cellarFlags |= BrewData.CELLAR_BIT_MILESTONE_30;
			d.xpBonus = Math.min(500, d.xpBonus + 45);
		}

		// 8) 12 种隐藏地窖独有机制觉醒（可跨窖轮陈或复合地窖叠加，单瓶最多同时带 3 种！）
		if(env.hasAnySecret()) {
			applyHiddenSecretsEvolution(d, env, rand);
		}

		// 9) 随机陈年异变（满 10 天 / 20 天有概率额外开出 1 条稀罕随机特质，单瓶最多 2 条）
		if(!isBadSlop && rand != null && d.cellarDays >= 10 && d.getCellarMutCount() < BrewData.MAX_CELLAR_MUTS) {
			int capNow = d.cellarDays >= 20 ? 2 : 1;
			if(d.getCellarMutCount() < capNow && rand.nextFloat() < 0.22F) {
				int pick = rand.nextInt(BrewData.MUT_COUNT);
				for(int attempt = 0; attempt < BrewData.MUT_COUNT; attempt++) {
					int idx = (pick + attempt) % BrewData.MUT_COUNT;
					int flag = 1 << idx;
					if(d.addCellarMut(flag)) {
						break;
					}
				}
			}
		}

		d.sealColor = BrewData.computeSealColor(d.score, d.cherenkovGlow);
	}

	/**
	 * 供酒桶每日陈化结算调用（适配 2~6 天紧凑桶陈周期）：
	 * 按桶周边方块环境在 2~6 天内解锁 12 种隐藏地窖特质、天然起泡、陈年老醋与随机陈年异变
	 * （不重复增加 cellarDays，也不受天空光照限制）。
	 */
	public static void applyVatEnvironmentDay(BrewData d, World world, int x, int y, int z,
			boolean isIceVat, boolean isBrickVat, Random rand) {
		if(d == null || world == null) return;
		CellarEnv env = analyze(world, x, y, z, null, true);
		boolean isBadSlop = d.score < 35.0F;

		// 1) 桶内二次发酵：天然起泡（第 2 天起即可触发）
		if(!d.hasCellarFlag(BrewData.CELLAR_BIT_SPARKLING) && !d.hasCellarFlag(BrewData.CELLAR_BIT_VINEGAR)
				&& !isBadSlop && d.cellarDays >= 2
				&& (d.routeId == BrewData.ROUTE_CRAFT || d.sweet >= 35) && d.abv < 45.0F) {
			if(rand != null && rand.nextFloat() < 0.42F) {
				d.cellarFlags |= BrewData.CELLAR_BIT_SPARKLING;
				addOrReplaceTag(d, "天然起泡", "静置醇熟");
			}
		}

		// 2) 低度酒过熟醋化（ABV < 12% 且陈满 6 天、非冰桶/低温/末地/深海护存；砖缸不易变酸）
		if(!d.hasCellarFlag(BrewData.CELLAR_BIT_VINEGAR) && d.cellarDays >= 6
				&& d.abv < 12.0F && !isBadSlop && !isIceVat
				&& env.terroir != TERROIR_CRYO
				&& !env.hasSecret(BrewData.SECRET_BIT_END_VOID)
				&& !env.hasSecret(BrewData.SECRET_BIT_DEEP_SEA)
				&& !env.hasSecret(BrewData.SECRET_BIT_CRYO_RAD)) {
			float vinegarChance = isBrickVat ? 0.05F : 0.15F;
			if(rand != null && rand.nextFloat() < vinegarChance) {
				d.cellarFlags |= BrewData.CELLAR_BIT_VINEGAR;
				d.abv = 2.0F;
				d.sour = 95;
				d.sweet = Math.max(5, d.sweet / 2);
				d.cureDebuffs = true;
				d.instantHeal = Math.max(d.instantHeal, 4.0F);
				d.antiDizzy = true;
				addOrReplaceTag(d, "陈年老醋", "地窖老熟");
			}
		}

		if(d.cellarDays >= 2 && !d.flavorTags.contains("地窖老熟") && !d.hasCellarFlag(BrewData.CELLAR_BIT_VINEGAR)) {
			addOrReplaceTag(d, "地窖老熟", "静置醇熟");
		}

		// 3) 12 种隐藏地窖特质觉醒（酒桶紧凑模式：2~5 天内即可觉醒 1~3 种）
		if(env.hasAnySecret()) {
			applyHiddenSecretsEvolution(d, env, rand, true);
		}

		// 4) 随机陈年异变（第 3 天起可开第 1 条，第 5 天起可开第 2 条）
		if(!isBadSlop && rand != null && d.cellarDays >= 3 && d.getCellarMutCount() < BrewData.MAX_CELLAR_MUTS) {
			int capNow = d.cellarDays >= 5 ? 2 : 1;
			if(d.getCellarMutCount() < capNow && rand.nextFloat() < 0.35F) {
				int pick = rand.nextInt(BrewData.MUT_COUNT);
				for(int attempt = 0; attempt < BrewData.MUT_COUNT; attempt++) {
					int idx = (pick + attempt) % BrewData.MUT_COUNT;
					int flag = 1 << idx;
					if(d.addCellarMut(flag)) {
						break;
					}
				}
			}
		}
	}

	private static void applyTerroirDailyEvolution(BrewData d, CellarEnv env, Random rand) {
		switch(env.terroir) {
		case TERROIR_OAK:
			d.spicy = Math.max(0, d.spicy - 1);
			if(d.cellarDays % 5 == 0) {
				extendPositiveEffectDurations(d, 1.06F);
			}
			break;
		case TERROIR_CRYO:
			d.abv = Math.min(96.0F, Math.round((d.abv + 0.8F) * 10.0F) / 10.0F);
			d.extinguishFire = true;
			d.color = blendColor(d.color, 0x8CE8FF, 0.08F);
			break;
		case TERROIR_HEAT:
			d.abv = Math.min(98.0F, Math.round((d.abv + 1.2F) * 10.0F) / 10.0F);
			d.spicy = Math.min(100, d.spicy + 2);
			d.sweet = Math.min(100, d.sweet + 1);
			d.igniteBurp = true;
			if(d.cellarDays >= 5) {
				addOrUpgradeEffect(d, Potion.fireResistance.id, 20 * 240, 0);
				if(d.specialTrait == BrewData.TRAIT_NONE) d.specialTrait = BrewData.TRAIT_THERMAL_SHOCK;
			}
			break;
		case TERROIR_DEEP:
			if(d.cellarDays >= 7 && d.cellarDays % 4 == 0) {
				purifyOneMildDebuff(d);
			}
			break;
		case TERROIR_RAD:
			d.cherenkovGlow = true;
			d.xpBonus = Math.min(400, d.xpBonus + 2);
			if(env.envRad >= 25.0F && !env.hasSecret(BrewData.SECRET_BIT_CRYO_RAD) && rand != null && rand.nextFloat() < 0.25F) {
				if(d.score >= 55.0F) {
					d.specialTrait = rand.nextBoolean() ? BrewData.TRAIT_PHASE_BLINK : BrewData.TRAIT_RAD_PULSE;
					d.xpBonus = Math.min(500, d.xpBonus + 30);
					addOrReplaceTag(d, "半衰期窖变", "地窖老熟");
				} else {
					d.hazRadiation += 8.0F;
					d.residualRad += 10.0F;
					d.normalizeRadiation();
					addOrReplaceTag(d, "核变废浆", "地窖老熟");
				}
			}
			break;
		default:
			break;
		}
	}

	/** 扫描当前位置满足的全部隐藏地窖，按所需天数依次觉醒（单瓶最多累计 3 种不同隐藏地窖特质）。 */
	private static void applyHiddenSecretsEvolution(BrewData d, CellarEnv env, Random rand) {
		applyHiddenSecretsEvolution(d, env, rand, false);
	}

	private static void applyHiddenSecretsEvolution(BrewData d, CellarEnv env, Random rand, boolean fastVatMode) {
		// 菌丝地窖独有翻盘：哪怕是 <35 分的翻车废液，酒桶满 3 天 / 瓶藏满 10 天也有概率救活成正经酒
		int myceliumNeed = fastVatMode ? 3 : 10;
		if(env.hasSecret(BrewData.SECRET_BIT_MYCELIUM) && d.score < 35.0F && d.cellarDays >= myceliumNeed
				&& rand != null && rand.nextFloat() < (fastVatMode ? 0.50F : 0.35F)) {
			d.score = 84.0F + rand.nextFloat() * 10.0F;
			d.flavorTags.remove("工业垃圾");
			d.flavorTags.remove("发酵翻车");
			purifyOneMildDebuff(d);
		}

		if(d.getCellarSecretCount() >= BrewData.MAX_CELLAR_SECRETS) return;

		// 如果复合地窖同时满足多个条件，每天最多觉醒 1 条新特质（有层次感，先从已满天数的候选中随机挑一条）
		int[] candidates = new int[BrewData.SECRET_COUNT];
		int candCount = 0;
		for(int bit = 0; bit < BrewData.SECRET_COUNT; bit++) {
			if(!env.hasSecret(bit) || d.hasCellarSecret(bit)) continue;
			int need = fastVatMode
					? (getVatSecretUnlockDays(bit) + d.getCellarSecretCount())
					: (getSecretUnlockDays(bit) + d.getCellarSecretCount() * 3);
			if(d.cellarDays >= need) {
				candidates[candCount++] = bit;
			}
		}
		if(candCount <= 0) return;

		int chosen = candidates[rand != null ? rand.nextInt(candCount) : 0];
		if(!d.addCellarSecret(chosen)) return;

		switch(chosen) {
		case BrewData.SECRET_BIT_DEEP_SEA:
			addOrReplaceTag(d, "深水工程", "地窖老熟");
			d.color = blendColor(d.color, 0x1E90D6, 0.30F);
			break;
		case BrewData.SECRET_BIT_BEDROCK:
			addOrReplaceTag(d, "压窖保命", "地窖老熟");
			d.color = blendColor(d.color, 0x4A1C7A, 0.32F);
			break;
		case BrewData.SECRET_BIT_END_VOID:
			addOrReplaceTag(d, "稳态隔绝", "地窖老熟");
			while(purifyOneMildDebuff(d)) {}
			d.color = blendColor(d.color, 0xA855F7, 0.30F);
			break;
		case BrewData.SECRET_BIT_GILDED:
			addOrReplaceTag(d, "金窖保养", "地窖老熟");
			d.color = blendColor(d.color, 0xF5C542, 0.32F);
			break;
		case BrewData.SECRET_BIT_MYCELIUM:
			addOrReplaceTag(d, "催产菌酿", "地窖老熟");
			d.color = blendColor(d.color, 0x7A5C99, 0.28F);
			break;
		case BrewData.SECRET_BIT_CRYO_RAD:
			addOrReplaceTag(d, "核池冷酿", "地窖老熟");
			d.cherenkovGlow = true;
			d.color = blendColor(d.color, 0x2CE6FF, 0.38F);
			break;
		case BrewData.SECRET_BIT_FURNACE:
			addOrReplaceTag(d, "工坊催产", "地窖老熟");
			d.igniteBurp = true;
			d.color = blendColor(d.color, 0xD9481E, 0.35F);
			break;
		case BrewData.SECRET_BIT_REDSTONE:
			addOrReplaceTag(d, "机房充能", "地窖老熟");
			d.color = blendColor(d.color, 0xE63946, 0.30F);
			break;
		case BrewData.SECRET_BIT_LEAD_SHIELD:
			addOrReplaceTag(d, "清肺排毒", "地窖老熟");
			d.color = blendColor(d.color, 0x628099, 0.35F);
			break;
		case BrewData.SECRET_BIT_WORKSHOP:
			addOrReplaceTag(d, "拆迁工兵", "地窖老熟");
			d.color = blendColor(d.color, 0xA8B0B8, 0.32F);
			break;
		case BrewData.SECRET_BIT_SKY_LOFT:
			addOrReplaceTag(d, "高空施工", "地窖老熟");
			d.color = blendColor(d.color, 0xCBE8FF, 0.35F);
			break;
		case BrewData.SECRET_BIT_ORDNANCE:
			addOrReplaceTag(d, "防爆工兵", "地窖老熟");
			d.color = blendColor(d.color, 0x7A3828, 0.35F);
			break;
		default:
			break;
		}
	}

	private static int getVatSecretUnlockDays(int bitIndex) {
		switch(bitIndex) {
		case BrewData.SECRET_BIT_DEEP_SEA:
		case BrewData.SECRET_BIT_END_VOID:
		case BrewData.SECRET_BIT_CRYO_RAD:
		case BrewData.SECRET_BIT_FURNACE:
		case BrewData.SECRET_BIT_SKY_LOFT:
			return 2;
		case BrewData.SECRET_BIT_GILDED:
			return 4;
		default:
			return 3;
		}
	}

	private static int getSecretUnlockDays(int bitIndex) {
		switch(bitIndex) {
		case BrewData.SECRET_BIT_DEEP_SEA:
		case BrewData.SECRET_BIT_END_VOID:
		case BrewData.SECRET_BIT_CRYO_RAD:
		case BrewData.SECRET_BIT_FURNACE:
		case BrewData.SECRET_BIT_SKY_LOFT:
			return 5;
		case BrewData.SECRET_BIT_GILDED:
			return 8;
		default:
			return 6;
		}
	}

	private static void extendPositiveEffectDurations(BrewData d, float factor) {
		for(int i = 0; i < d.effects.size(); i++) {
			BrewEffect e = d.effects.get(i);
			if(e.potionId < 0 || e.potionId >= Potion.potionTypes.length) continue;
			Potion p = Potion.potionTypes[e.potionId];
			if(p == null || com.hbm.potion.HbmPotion.getIsBadEffect(p) || p.isInstant()) continue;
			int newDur = Math.min(20 * 720, (int) Math.round(e.durationTicks * factor));
			d.effects.set(i, new BrewEffect(e.potionId, newDur, e.amplifier));
		}
	}

	private static boolean purifyOneMildDebuff(BrewData d) {
		for(int i = 0; i < d.effects.size(); i++) {
			int pid = d.effects.get(i).potionId;
			if(pid == Potion.confusion.id || pid == Potion.hunger.id
					|| pid == Potion.moveSlowdown.id || pid == Potion.weakness.id
					|| pid == Potion.digSlowdown.id) {
				d.effects.remove(i);
				return true;
			}
		}
		return false;
	}

	private static void addOrUpgradeEffect(BrewData d, int potionId, int dur, int amp) {
		if(potionId < 0) return;
		int cleanAmp = BrewData.isSingleLevelPotion(potionId) ? 0 : Math.min(3, Math.max(0, amp));
		for(int i = 0; i < d.effects.size(); i++) {
			BrewEffect cur = d.effects.get(i);
			if(cur.potionId == potionId) {
				d.effects.set(i, new BrewEffect(potionId, Math.max(cur.durationTicks, dur), Math.max(cur.amplifier, cleanAmp)));
				return;
			}
		}
		d.effects.add(new BrewEffect(potionId, dur, cleanAmp));
	}

	private static void addOrReplaceTag(BrewData d, String newTag, String replaceTarget) {
		if(d.flavorTags.contains(newTag)) return;
		int idx = replaceTarget != null ? d.flavorTags.indexOf(replaceTarget) : -1;
		if(idx >= 0) {
			d.flavorTags.set(idx, newTag);
		} else if(d.flavorTags.size() < 4) {
			d.flavorTags.add(newTag);
		} else {
			d.flavorTags.set(d.flavorTags.size() - 1, newTag);
		}
	}

	private static int blendColor(int base, int target, float ratio) {
		int r1 = (base >> 16) & 0xFF, g1 = (base >> 8) & 0xFF, b1 = base & 0xFF;
		int r2 = (target >> 16) & 0xFF, g2 = (target >> 8) & 0xFF, b2 = target & 0xFF;
		int r = Math.min(255, Math.max(0, Math.round(r1 + (r2 - r1) * ratio)));
		int g = Math.min(255, Math.max(0, Math.round(g1 + (g2 - g1) * ratio)));
		int b = Math.min(255, Math.max(0, Math.round(b1 + (b2 - b1) * ratio)));
		return (r << 16) | (g << 8) | b;
	}

	public static String getTerroirLangKey(int terroir) {
		switch(terroir) {
		case TERROIR_OAK:  return "mnga.brew.cellar.terroir.oak";
		case TERROIR_DEEP: return "mnga.brew.cellar.terroir.deep";
		case TERROIR_CRYO: return "mnga.brew.cellar.terroir.cryo";
		case TERROIR_RAD:  return "mnga.brew.cellar.terroir.rad";
		case TERROIR_HEAT: return "mnga.brew.cellar.terroir.heat";
		default:           return "mnga.brew.cellar.terroir.plain";
		}
	}

	public static int getNextMilestoneDay(int cellarDays) {
		if(cellarDays < 3) return 3;
		if(cellarDays < 7) return 7;
		if(cellarDays < 15) return 15;
		if(cellarDays < 30) return 30;
		if(cellarDays < MAX_CELLAR_DAYS) return MAX_CELLAR_DAYS;
		return 0;
	}

	public static int computeComparatorLevel(TileEntityDisplayBottle te) {
		if(te == null || te.getCount() <= 0) return 0;
		int maxDays = -1;
		boolean hasFilled = false;
		for(int i = 0; i < te.getCount(); i++) {
			BrewData d = te.getBrewDataAt(i);
			if(d != null) {
				hasFilled = true;
				if(d.cellarDays > maxDays) maxDays = d.cellarDays;
			}
		}
		if(!hasFilled) return 0;
		if(maxDays >= MAX_CELLAR_DAYS) return 15;
		if(maxDays >= 30) return 14;
		if(maxDays >= 15) return 10 + (maxDays - 15) * 4 / 15;
		if(maxDays >= 7) return 6 + (maxDays - 7) * 4 / 8;
		if(maxDays >= 3) return 3 + (maxDays - 3) * 3 / 4;
		return 1 + maxDays * 2 / 3;
	}
}
