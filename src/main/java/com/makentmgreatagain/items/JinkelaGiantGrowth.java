package com.makentmgreatagain.items;

import java.util.Random;

import com.hbm.blocks.generic.BlockNTMFlower.EnumFlowerType;
import com.hbm.blocks.generic.BlockTallPlant;
import com.hbm.blocks.generic.BlockTallPlant.EnumTallFlower;
import com.makentmgreatagain.blocks.BlockGiantHbmFlora;
import com.makentmgreatagain.entity.EntityFertilizerMist;
import com.makentmgreatagain.init.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockCactus;
import net.minecraft.block.BlockLeavesBase;
import net.minecraft.block.BlockMushroom;
import net.minecraft.block.BlockSapling;
import net.minecraft.block.BlockStem;
import net.minecraft.block.material.Material;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * 金坷垃单格右键精准催熟的「史诗奇观巨型生长」引擎：
 * <ul>
 *   <li><b>6 种原版树苗</b>：开阔空间长出 3×3 粗干、30~38 格高的物种差异化史诗世界树（带板根、粗枝与多层厚冠）；空间受限时自动优雅降级为 2×2 / 1×1 巨木或原版树；</li>
 *   <li><b>红/棕蘑菇</b>：开阔空间长出 16~20 格高、3×3 粗菌柄的超级巨型蘑菇；空间不足时自动缩放或回退原版巨蘑菇；</li>
 *   <li><b>甘蔗/仙人掌</b>：突破原版 3 格上限，在净空允许下一次直冲 16~20 格；</li>
 *   <li><b>南瓜/西瓜藤</b>：瞬满成熟并向四面全部有效空位结满最多 4 颗瓜；</li>
 *   <li><b>零破坏建筑承诺</b>：所有方块放置严格校验可替换性（仅占空气、树叶、藤蔓、薄雪、杂草），绝不破坏任何建筑、机器或容器。</li>
 * </ul>
 */
public final class JinkelaGiantGrowth {

	private JinkelaGiantGrowth() { }

	// =========================================================================
	// 一、6 种原版树苗 → 30~38 格史诗世界树（支持空间自适应降级）
	// =========================================================================

	public static boolean growGiantTree(World world, int x, int y, int z, Block saplingBlock, int saplingMeta) {
		if(world == null || world.isRemote) return false;
		Random rand = world.rand;
		int woodType = saplingMeta & 7;
		if(woodType > 5) woodType = 0;

		Block logBlock = (woodType >= 4) ? Blocks.log2 : Blocks.log;
		int logMeta = (woodType >= 4) ? (woodType - 4) : woodType;
		Block leafBlock = (woodType >= 4) ? Blocks.leaves2 : Blocks.leaves;
		int leafMeta = (woodType >= 4) ? (woodType - 4) : woodType;

		int clear3 = measureTrunkClearance(world, x, y, z, -1, 1, -1, 1, 40);
		if(clear3 >= 30 && hasOpenCanopyRoom(world, x, y + clear3 - 6, z, 5)) {
			int height = Math.min(clear3 - 2, 30 + rand.nextInt(9)); // 30~38 格
			world.setBlockToAir(x, y, z);
			buildEpicWorldTree(world, rand, x, y, z, height, woodType, logBlock, logMeta, leafBlock, leafMeta);
			return true;
		}

		int clear2 = measureTrunkClearance(world, x, y, z, 0, 1, 0, 1, 24);
		if(clear2 >= 16 && hasOpenCanopyRoom(world, x, y + clear2 - 4, z, 3)) {
			int height = Math.min(clear2 - 2, 16 + rand.nextInt(7)); // 16~22 格降级巨树
			world.setBlockToAir(x, y, z);
			buildMediumGiantTree(world, rand, x, y, z, height, woodType, logBlock, logMeta, leafBlock, leafMeta);
			return true;
		}

		int clear1 = measureTrunkClearance(world, x, y, z, 0, 0, 0, 0, 16);
		if(clear1 >= 10 && hasOpenCanopyRoom(world, x, y + clear1 - 3, z, 2)) {
			int height = Math.min(clear1 - 2, 10 + rand.nextInt(5)); // 10~14 格单干高树
			world.setBlockToAir(x, y, z);
			buildTallSingleTree(world, rand, x, y, z, height, woodType, logBlock, logMeta, leafBlock, leafMeta);
			return true;
		}

		// 极度狭窄空间：尝试原版树苗生长
		if(saplingBlock instanceof BlockSapling) {
			((BlockSapling) saplingBlock).func_149878_d(world, x, y, z, rand);
			return world.getBlock(x, y, z) != saplingBlock;
		}
		return false;
	}

	private static void buildEpicWorldTree(World world, Random rand, int cx, int baseY, int cz,
			int height, int woodType, Block logBlock, int logMeta, Block leafBlock, int leafMeta) {

		// 1. 粗壮 3×3 核心主干 + 自然向地扎根的板根（仅占空气/杂草/雪，不拆任何方块）
		int full3x3Top;
		if(woodType == 1) {
			full3x3Top = (int) (height * 0.56F); // 云杉高层收尖
		} else if(woodType == 4) {
			full3x3Top = (int) (height * 0.48F); // 金合欢中段分叉
		} else {
			full3x3Top = (int) (height * 0.68F);
		}

		for(int dy = 0; dy < full3x3Top; dy++) {
			for(int dx = -1; dx <= 1; dx++) {
				for(int dz = -1; dz <= 1; dz++) {
					setLogSafe(world, cx + dx, baseY + dy, cz + dz, logBlock, logMeta);
				}
			}
		}

		// 底层板根向四周撑开（高度 3~5 格，并向下补齐 2 格斜坡悬空根）
		int[][] buttressDirs = { { 2, 0 }, { -2, 0 }, { 0, 2 }, { 0, -2 }, { 2, 1 }, { -2, -1 }, { 1, -2 }, { -1, 2 } };
		for(int i = 0; i < buttressDirs.length; i++) {
			int rx = cx + buttressDirs[i][0];
			int rz = cz + buttressDirs[i][1];
			int bh = (i < 4 ? 3 : 2) + rand.nextInt(3);
			for(int dy = -2; dy < bh; dy++) {
				int ry = baseY + dy;
				if(dy < 0 && !world.isAirBlock(rx, ry, rz) && !isSoftPlantOrSnow(world, rx, ry, rz)) continue;
				setLogSafe(world, rx, ry, rz, logBlock, logMeta);
			}
			// 四正方向再延伸 1 格低矮地表根
			if(i < 4) {
				int ox = cx + (buttressDirs[i][0] > 0 ? 3 : (buttressDirs[i][0] < 0 ? -3 : 0));
				int oz = cz + (buttressDirs[i][1] > 0 ? 3 : (buttressDirs[i][1] < 0 ? -3 : 0));
				for(int dy = -1; dy <= 1; dy++) {
					setLogSafe(world, ox, baseY + dy, oz, logBlock, logMeta);
				}
			}
		}
		// 3×3 底座若建在略不平草坡上，向下填实 1~2 格根基
		for(int dx = -1; dx <= 1; dx++) {
			for(int dz = -1; dz <= 1; dz++) {
				for(int dy = -1; dy >= -2; dy--) {
					if(world.isAirBlock(cx + dx, baseY + dy, cz + dz) || isSoftPlantOrSnow(world, cx + dx, baseY + dy, cz + dz)) {
						setLogSafe(world, cx + dx, baseY + dy, cz + dz, logBlock, logMeta);
					}
				}
			}
		}

		// 2. 分物种上半段树干、大树枝与史诗树冠
		if(woodType == 1) {
			buildEpicSpruceTop(world, rand, cx, baseY, cz, height, full3x3Top, logBlock, logMeta, leafBlock, leafMeta);
		} else if(woodType == 4) {
			buildEpicAcaciaTop(world, rand, cx, baseY, cz, height, full3x3Top, logBlock, logMeta, leafBlock, leafMeta);
		} else if(woodType == 2) {
			buildEpicBirchTop(world, rand, cx, baseY, cz, height, full3x3Top, logBlock, logMeta, leafBlock, leafMeta);
		} else if(woodType == 3) {
			buildEpicJungleTop(world, rand, cx, baseY, cz, height, full3x3Top, logBlock, logMeta, leafBlock, leafMeta);
		} else {
			// 橡树 (0) & 深色橡树 (5)
			buildEpicOakTop(world, rand, cx, baseY, cz, height, full3x3Top, woodType == 5, logBlock, logMeta, leafBlock, leafMeta);
		}
	}

	/** 橡树 / 深色橡树：苍劲弯曲粗枝 + 绵延厚重的多瓣云团穹冠 */
	private static void buildEpicOakTop(World world, Random rand, int cx, int baseY, int cz,
			int height, int full3x3Top, boolean darkOak, Block logBlock, int logMeta, Block leafBlock, int leafMeta) {
		int trunkTop = baseY + height - 5;
		// 中上段收束为十字 5 格主干
		for(int y = baseY + full3x3Top; y <= trunkTop; y++) {
			setLogSafe(world, cx, y, cz, logBlock, logMeta);
			setLogSafe(world, cx + 1, y, cz, logBlock, logMeta);
			setLogSafe(world, cx - 1, y, cz, logBlock, logMeta);
			setLogSafe(world, cx, y, cz + 1, logBlock, logMeta);
			setLogSafe(world, cx, y, cz - 1, logBlock, logMeta);
		}

		// 8~10 根粗壮大树枝分两层向外上方舒展
		int branchCount = darkOak ? 10 : 8;
		for(int i = 0; i < branchCount; i++) {
			double angle = (Math.PI * 2.0D * i / branchCount) + (rand.nextDouble() - 0.5D) * 0.35D;
			int startY = baseY + (int) (height * (0.48D + (i % 3) * 0.13D));
			double reach = (darkOak ? 8.5D : 7.5D) + rand.nextDouble() * 3.5D;
			double rise = 4.5D + rand.nextDouble() * 4.5D;
			int ex = cx + MathHelper.floor_double(Math.cos(angle) * reach);
			int ey = Math.min(baseY + height - 2, startY + MathHelper.floor_double(rise));
			int ez = cz + MathHelper.floor_double(Math.sin(angle) * reach);

			drawThickBranch(world, cx, startY, cz, ex, ey, ez, true, logBlock, logMeta);
			placeLeafBlob(world, rand, ex, ey + 1, ez, darkOak ? 4.8D : 4.3D, darkOak ? 3.5D : 3.2D, leafBlock, leafMeta);

			// 次级侧枝，让树冠轮廓更饱满立体
			double subAngle = angle + (rand.nextBoolean() ? 0.55D : -0.55D);
			int mx = (cx + ex) / 2;
			int my = (startY + ey) / 2;
			int mz = (cz + ez) / 2;
			int sx = mx + MathHelper.floor_double(Math.cos(subAngle) * 4.5D);
			int sy = my + 3;
			int sz = mz + MathHelper.floor_double(Math.sin(subAngle) * 4.5D);
			drawThickBranch(world, mx, my, mz, sx, sy, sz, false, logBlock, logMeta);
			placeLeafBlob(world, rand, sx, sy + 1, sz, 3.6D, 2.7D, leafBlock, leafMeta);
		}

		// 顶冠主树冠穹顶
		placeLeafBlob(world, rand, cx, baseY + height - 2, cz, darkOak ? 7.2D : 6.5D, 4.4D, leafBlock, leafMeta);
		placeLeafBlob(world, rand, cx, baseY + height + 1, cz, 4.6D, 2.8D, leafBlock, leafMeta);
	}

	/** 云杉：参天红杉/巨松尖塔，9~11 层层叠垂枝针叶裙摆 */
	private static void buildEpicSpruceTop(World world, Random rand, int cx, int baseY, int cz,
			int height, int full3x3Top, Block logBlock, int logMeta, Block leafBlock, int leafMeta) {
		int midTop = baseY + (int) (height * 0.80F);
		for(int y = baseY + full3x3Top; y < midTop; y++) {
			setLogSafe(world, cx, y, cz, logBlock, logMeta);
			setLogSafe(world, cx + 1, y, cz, logBlock, logMeta);
			setLogSafe(world, cx - 1, y, cz, logBlock, logMeta);
			setLogSafe(world, cx, y, cz + 1, logBlock, logMeta);
			setLogSafe(world, cx, y, cz - 1, logBlock, logMeta);
		}
		for(int y = midTop; y <= baseY + height - 2; y++) {
			setLogSafe(world, cx, y, cz, logBlock, logMeta);
		}

		// 从第 7 格一路到树顶生成层叠锥形针叶轮盘
		int startY = baseY + 7;
		int topY = baseY + height;
		int span = Math.max(1, topY - startY);
		for(int y = startY; y <= topY; y++) {
			double t = (double) (y - startY) / (double) span; // 0 = 底部最宽, 1 = 树尖
			double wave = ((y - startY) % 3 == 0) ? 1.0D : (((y - startY) % 3 == 1) ? 0.72D : 0.45D);
			double maxR = (1.0D - t * 0.88D) * 8.8D * wave;
			if(t > 0.92D) maxR = Math.max(0.5D, (1.0D - t) * 14.0D);

			int rCeil = MathHelper.ceiling_double_int(maxR) + 1;
			for(int dx = -rCeil; dx <= rCeil; dx++) {
				for(int dz = -rCeil; dz <= rCeil; dz++) {
					double d = Math.sqrt(dx * dx + dz * dz);
					if(d <= maxR + (rand.nextDouble() * 0.55D - 0.15D)) {
						setLeafSafe(world, cx + dx, y, cz + dz, leafBlock, leafMeta);
						// 每层轮盘最外圈略向下垂 1 格，模拟针叶下垂感
						if(wave > 0.9D && d > maxR - 1.4D && y > startY + 1) {
							setLeafSafe(world, cx + dx, y - 1, cz + dz, leafBlock, leafMeta);
						}
					}
				}
			}

			// 中低层每隔 4 格往外伸出水平短木枝支撑厚重树裙
			if(y < midTop && (y - startY) % 4 == 0 && maxR > 3.5D) {
				int br = (int) Math.min(5, maxR - 1.5D);
				for(int s = 1; s <= br; s++) {
					setLogSafe(world, cx + s, y, cz, logBlock, logMeta | 4);
					setLogSafe(world, cx - s, y, cz, logBlock, logMeta | 4);
					setLogSafe(world, cx, y, cz + s, logBlock, logMeta | 8);
					setLogSafe(world, cx, y, cz - s, logBlock, logMeta | 8);
				}
			}
		}
		// 树尖补 2 格针尖叶
		setLeafSafe(world, cx, topY + 1, cz, leafBlock, leafMeta);
		setLeafSafe(world, cx, topY + 2, cz, leafBlock, leafMeta);
	}

	/** 白桦：高耸挺拔的银白巨桦，高层 5 叉修长直枝 + 透光多层树冠 */
	private static void buildEpicBirchTop(World world, Random rand, int cx, int baseY, int cz,
			int height, int full3x3Top, Block logBlock, int logMeta, Block leafBlock, int leafMeta) {
		int forkY = baseY + full3x3Top;
		for(int y = forkY; y <= baseY + height - 4; y++) {
			setLogSafe(world, cx, y, cz, logBlock, logMeta);
			if(y < baseY + height - 8) {
				setLogSafe(world, cx + 1, y, cz, logBlock, logMeta);
				setLogSafe(world, cx - 1, y, cz, logBlock, logMeta);
				setLogSafe(world, cx, y, cz + 1, logBlock, logMeta);
				setLogSafe(world, cx, y, cz - 1, logBlock, logMeta);
			}
		}

		// 6 根陡峭斜向上伸展的白桦高枝
		for(int i = 0; i < 6; i++) {
			double angle = (Math.PI * 2.0D * i / 6.0D) + rand.nextDouble() * 0.3D;
			int sy = baseY + (int) (height * (0.50D + (i % 2) * 0.14D));
			double reach = 5.5D + rand.nextDouble() * 2.5D;
			int ex = cx + MathHelper.floor_double(Math.cos(angle) * reach);
			int ey = Math.min(baseY + height - 1, sy + 7 + rand.nextInt(4));
			int ez = cz + MathHelper.floor_double(Math.sin(angle) * reach);
			drawThickBranch(world, cx, sy, cz, ex, ey, ez, false, logBlock, logMeta);
			placeLeafBlob(world, rand, ex, ey + 1, ez, 3.8D, 3.6D, leafBlock, leafMeta);
		}
		placeLeafBlob(world, rand, cx, baseY + height - 2, cz, 5.2D, 4.5D, leafBlock, leafMeta);
		placeLeafBlob(world, rand, cx, baseY + height + 2, cz, 3.4D, 2.5D, leafBlock, leafMeta);
	}

	/** 丛林木：雨林巨木，庞大阔伞冠 + 中层附生支干 + 外缘垂挂丛林藤蔓 */
	private static void buildEpicJungleTop(World world, Random rand, int cx, int baseY, int cz,
			int height, int full3x3Top, Block logBlock, int logMeta, Block leafBlock, int leafMeta) {
		int trunkTop = baseY + height - 4;
		for(int y = baseY + full3x3Top; y <= trunkTop; y++) {
			for(int dx = -1; dx <= 1; dx++) {
				for(int dz = -1; dz <= 1; dz++) {
					if(Math.abs(dx) == 1 && Math.abs(dz) == 1 && y > trunkTop - 6) continue;
					setLogSafe(world, cx + dx, y, cz + dz, logBlock, logMeta);
				}
			}
		}

		// 中层 4 根低空大侧枝（雨林中冠层）
		for(int i = 0; i < 4; i++) {
			double angle = Math.PI * 0.5D * i + 0.4D;
			int sy = baseY + (int) (height * 0.46D) + rand.nextInt(4);
			int ex = cx + MathHelper.floor_double(Math.cos(angle) * 7.0D);
			int ey = sy + 3;
			int ez = cz + MathHelper.floor_double(Math.sin(angle) * 7.0D);
			drawThickBranch(world, cx, sy, cz, ex, ey, ez, true, logBlock, logMeta);
			placeFlatCanopyDisc(world, rand, ex, ey + 1, ez, 4.4D, 2, leafBlock, leafMeta);
		}

		// 顶层 8 根伞骨大枝 + 巨大雨林穹顶
		for(int i = 0; i < 8; i++) {
			double angle = Math.PI * 2.0D * i / 8.0D + rand.nextDouble() * 0.25D;
			int sy = trunkTop - 3 + (i % 2) * 2;
			double reach = 8.5D + rand.nextDouble() * 3.0D;
			int ex = cx + MathHelper.floor_double(Math.cos(angle) * reach);
			int ey = Math.min(baseY + height, sy + 3 + rand.nextInt(3));
			int ez = cz + MathHelper.floor_double(Math.sin(angle) * reach);
			drawThickBranch(world, cx, sy, cz, ex, ey, ez, true, logBlock, logMeta);
			placeFlatCanopyDisc(world, rand, ex, ey + 1, ez, 4.8D, 3, leafBlock, leafMeta);
		}
		placeFlatCanopyDisc(world, rand, cx, baseY + height - 1, cz, 7.8D, 3, leafBlock, leafMeta);

		// 在主干与外冠垂挂几缕天然藤蔓增加雨林巨物感
		for(int i = 0; i < 24; i++) {
			double angle = rand.nextDouble() * Math.PI * 2.0D;
			double dist = 6.0D + rand.nextDouble() * 5.0D;
			int vx = cx + MathHelper.floor_double(Math.cos(angle) * dist);
			int vz = cz + MathHelper.floor_double(Math.sin(angle) * dist);
			int vy = baseY + height - 3;
			while(vy > baseY + 8 && world.isAirBlock(vx, vy, vz)) vy--;
			if(world.getBlock(vx, vy, vz) == leafBlock) {
				int vineLen = 4 + rand.nextInt(8);
				for(int d = 1; d <= vineLen; d++) {
					if(!world.isAirBlock(vx, vy - d, vz)) break;
					world.setBlock(vx, vy - d, vz, Blocks.vine, 0, 2);
				}
			}
		}
	}

	/** 金合欢：非洲草原巨型伞冠树，中段多主干斜向大叉 + 宽阔平顶分层绿伞 */
	private static void buildEpicAcaciaTop(World world, Random rand, int cx, int baseY, int cz,
			int height, int full3x3Top, Block logBlock, int logMeta, Block leafBlock, int leafMeta) {
		int splitY = baseY + full3x3Top;
		int limbs = 5;
		for(int i = 0; i < limbs; i++) {
			double angle = (Math.PI * 2.0D * i / limbs) + rand.nextDouble() * 0.35D;
			double reach = 8.0D + rand.nextDouble() * 4.0D;
			int targetY = baseY + height - 4 + (i % 3) * 2;
			int midX = cx + MathHelper.floor_double(Math.cos(angle) * (reach * 0.45D));
			int midY = (splitY + targetY) / 2;
			int midZ = cz + MathHelper.floor_double(Math.sin(angle) * (reach * 0.45D));
			int endX = cx + MathHelper.floor_double(Math.cos(angle) * reach);
			int endZ = cz + MathHelper.floor_double(Math.sin(angle) * reach);

			drawThickBranch(world, cx, splitY, cz, midX, midY, midZ, true, logBlock, logMeta);
			drawThickBranch(world, midX, midY, midZ, endX, targetY, endZ, true, logBlock, logMeta);
			placeFlatCanopyDisc(world, rand, endX, targetY + 1, endZ, 6.2D + rand.nextDouble() * 1.4D, 2, leafBlock, leafMeta);
		}
		// 中央主伞
		drawThickBranch(world, cx, splitY, cz, cx, baseY + height - 1, cz, true, logBlock, logMeta);
		placeFlatCanopyDisc(world, rand, cx, baseY + height, cz, 7.2D, 2, leafBlock, leafMeta);
	}

	/** 降级档：2×2 粗干、16~22 格高大巨木 */
	private static void buildMediumGiantTree(World world, Random rand, int cx, int baseY, int cz,
			int height, int woodType, Block logBlock, int logMeta, Block leafBlock, int leafMeta) {
		for(int dy = 0; dy < height - 2; dy++) {
			setLogSafe(world, cx, baseY + dy, cz, logBlock, logMeta);
			setLogSafe(world, cx + 1, baseY + dy, cz, logBlock, logMeta);
			setLogSafe(world, cx, baseY + dy, cz + 1, logBlock, logMeta);
			setLogSafe(world, cx + 1, baseY + dy, cz + 1, logBlock, logMeta);
		}
		if(woodType == 1) {
			for(int y = baseY + 4; y <= baseY + height + 1; y++) {
				double t = (double) (y - (baseY + 4)) / (double) Math.max(1, height - 3);
				double r = (1.0D - t * 0.85D) * 5.2D * (((y - baseY) & 1) == 0 ? 1.0D : 0.7D);
				placeFlatCanopyDisc(world, rand, cx, y, cz, Math.max(0.8D, r), 1, leafBlock, leafMeta);
			}
		} else {
			for(int i = 0; i < 5; i++) {
				double angle = Math.PI * 2.0D * i / 5.0D + rand.nextDouble() * 0.4D;
				int sy = baseY + (int) (height * 0.60D);
				int ex = cx + MathHelper.floor_double(Math.cos(angle) * 4.5D);
				int ey = Math.min(baseY + height - 1, sy + 4);
				int ez = cz + MathHelper.floor_double(Math.sin(angle) * 4.5D);
				drawThickBranch(world, cx, sy, cz, ex, ey, ez, false, logBlock, logMeta);
				placeLeafBlob(world, rand, ex, ey + 1, ez, 3.0D, 2.4D, leafBlock, leafMeta);
			}
			placeLeafBlob(world, rand, cx, baseY + height - 1, cz, 4.4D, 3.0D, leafBlock, leafMeta);
		}
	}

	/** 降级档：1×1 单干、10~14 格加高大树 */
	private static void buildTallSingleTree(World world, Random rand, int cx, int baseY, int cz,
			int height, int woodType, Block logBlock, int logMeta, Block leafBlock, int leafMeta) {
		for(int dy = 0; dy < height - 1; dy++) {
			setLogSafe(world, cx, baseY + dy, cz, logBlock, logMeta);
		}
		if(woodType == 1) {
			for(int y = baseY + 3; y <= baseY + height + 1; y++) {
				double t = (double) (y - (baseY + 3)) / (double) Math.max(1, height - 2);
				double r = (1.0D - t * 0.85D) * 3.6D;
				placeFlatCanopyDisc(world, rand, cx, y, cz, Math.max(0.6D, r), 1, leafBlock, leafMeta);
			}
		} else {
			placeLeafBlob(world, rand, cx, baseY + height - 2, cz, 3.5D, 2.8D, leafBlock, leafMeta);
		}
	}

	private static void drawThickBranch(World world, int x0, int y0, int z0, int x1, int y1, int z1,
			boolean thick, Block logBlock, int logMeta) {
		int dx = x1 - x0;
		int dy = y1 - y0;
		int dz = z1 - z0;
		int steps = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
		if(steps <= 0) {
			setLogSafe(world, x0, y0, z0, logBlock, logMeta);
			return;
		}
		int axisMeta = logMeta;
		if(Math.abs(dx) >= Math.abs(dy) && Math.abs(dx) >= Math.abs(dz)) axisMeta = logMeta | 4;
		else if(Math.abs(dz) >= Math.abs(dy) && Math.abs(dz) >= Math.abs(dx)) axisMeta = logMeta | 8;

		for(int i = 0; i <= steps; i++) {
			double t = (double) i / (double) steps;
			int px = MathHelper.floor_double(x0 + dx * t + 0.5D);
			int py = MathHelper.floor_double(y0 + dy * t + 0.5D);
			int pz = MathHelper.floor_double(z0 + dz * t + 0.5D);
			setLogSafe(world, px, py, pz, logBlock, axisMeta);
			if(thick && t < 0.72D) {
				setLogSafe(world, px, py - 1, pz, logBlock, axisMeta);
				if(Math.abs(dx) > Math.abs(dz)) {
					setLogSafe(world, px, py, pz + 1, logBlock, axisMeta);
				} else {
					setLogSafe(world, px + 1, py, pz, logBlock, axisMeta);
				}
			}
		}
	}

	private static void placeLeafBlob(World world, Random rand, int cx, int cy, int cz,
			double rx, double ry, Block leafBlock, int leafMeta) {
		int irx = MathHelper.ceiling_double_int(rx) + 1;
		int iry = MathHelper.ceiling_double_int(ry) + 1;
		for(int dy = -iry; dy <= iry; dy++) {
			for(int dx = -irx; dx <= irx; dx++) {
				for(int dz = -irx; dz <= irx; dz++) {
					double nx = dx / rx;
					double ny = dy / ry;
					double nz = dz / rx;
					double d2 = nx * nx + ny * ny + nz * nz;
					if(d2 <= 1.0D + (rand.nextDouble() * 0.22D - 0.08D)) {
						setLeafSafe(world, cx + dx, cy + dy, cz + dz, leafBlock, leafMeta);
					}
				}
			}
		}
	}

	private static void placeFlatCanopyDisc(World world, Random rand, int cx, int baseY, int cz,
			double radius, int layers, Block leafBlock, int leafMeta) {
		for(int layer = 0; layer < layers; layer++) {
			double lr = radius - layer * 1.15D;
			if(lr < 0.6D) break;
			int ir = MathHelper.ceiling_double_int(lr) + 1;
			for(int dx = -ir; dx <= ir; dx++) {
				for(int dz = -ir; dz <= ir; dz++) {
					double d = Math.sqrt(dx * dx + dz * dz);
					if(d <= lr + (rand.nextDouble() * 0.4D - 0.15D)) {
						setLeafSafe(world, cx + dx, baseY + layer, cz + dz, leafBlock, leafMeta);
					}
				}
			}
		}
	}

	// =========================================================================
	// 二、红/棕蘑菇 → 16~20 格超级巨型蘑菇
	// =========================================================================

	public static boolean growSuperMushroom(World world, int x, int y, int z, Block mushroomBlock, boolean isRed) {
		if(world == null || world.isRemote) return false;
		Random rand = world.rand;
		Block hugeBlock = isRed ? Blocks.red_mushroom_block : Blocks.brown_mushroom_block;

		int clear3 = measureTrunkClearance(world, x, y, z, -1, 1, -1, 1, 22);
		if(clear3 >= 16 && hasOpenCanopyRoom(world, x, y + clear3 - 4, z, 4)) {
			int height = Math.min(clear3 - 1, 16 + rand.nextInt(5)); // 16~20 格
			world.setBlockToAir(x, y, z);
			buildGiantMushroom(world, x, y, z, height, true, isRed, hugeBlock);
			return true;
		}

		int clear1 = measureTrunkClearance(world, x, y, z, 0, 0, 0, 0, 16);
		if(clear1 >= 10 && hasOpenCanopyRoom(world, x, y + clear1 - 3, z, 3)) {
			int height = Math.min(clear1 - 1, 10 + rand.nextInt(5)); // 10~14 格降级巨蘑菇
			world.setBlockToAir(x, y, z);
			buildGiantMushroom(world, x, y, z, height, false, isRed, hugeBlock);
			return true;
		}

		// 狭窄空间回退原版巨蘑菇
		if(mushroomBlock instanceof BlockMushroom) {
			return ((BlockMushroom) mushroomBlock).func_149884_c(world, x, y, z, rand);
		}
		return false;
	}

	private static void buildGiantMushroom(World world, int cx, int baseY, int cz,
			int height, boolean thickStem, boolean isRed, Block hugeBlock) {
		int capBaseY = isRed ? (baseY + height - 6) : (baseY + height - 3);
		int stemTop = baseY + height - 2;

		// 1. 菌柄（meta 10 = 菌柄白皮面，meta 0 = 内部菌肉）
		for(int y = baseY; y <= stemTop; y++) {
			if(thickStem) {
				for(int dx = -1; dx <= 1; dx++) {
					for(int dz = -1; dz <= 1; dz++) {
						int meta = (dx == 0 && dz == 0) ? 0 : 10;
						setLogSafe(world, cx + dx, y, cz + dz, hugeBlock, meta);
					}
				}
			} else {
				setLogSafe(world, cx, y, cz, hugeBlock, 10);
			}
		}

		// 2. 巨型菌盖
		if(isRed) {
			// 红巨蘑菇：饱满高穹顶伞盖（半径 5~6 格，高度 6~7 格）
			int maxR = thickStem ? 6 : 4;
			int topY = baseY + height;
			for(int y = capBaseY; y <= topY; y++) {
				int dyFromTop = topY - y;
				int r;
				if(dyFromTop == 0) r = Math.max(2, maxR - 3);
				else if(dyFromTop == 1) r = Math.max(3, maxR - 1);
				else r = maxR;

				for(int dx = -r; dx <= r; dx++) {
					for(int dz = -r; dz <= r; dz++) {
						int d2 = dx * dx + dz * dz;
						boolean isEdge = d2 >= (r - 1) * (r - 1) && d2 <= r * r + 1;
						boolean isTopDome = (dyFromTop <= 1) && d2 <= r * r + 1;
						if(!isEdge && !isTopDome) continue;
						// 菌盖外壳使用全红伞面（meta 14），视觉最规整
						setLeafSafe(world, cx + dx, y, cz + dz, hugeBlock, 14);
					}
				}
			}
		} else {
			// 棕巨蘑菇：宽阔双层平伞盖（半径 6~7 格，厚实遮天伞盘）
			int maxR = thickStem ? 7 : 5;
			int topY = baseY + height;
			for(int layer = 0; layer < 2; layer++) {
				int y = topY - 1 + layer;
				int r = maxR - layer * 2;
				for(int dx = -r; dx <= r; dx++) {
					for(int dz = -r; dz <= r; dz++) {
						if(dx * dx + dz * dz <= r * r + 2) {
							setLeafSafe(world, cx + dx, y, cz + dz, hugeBlock, 14);
						}
					}
				}
			}
			// 伞缘略微下垂 1 格形成宽大菌裙
			int rimY = topY - 2;
			for(int dx = -maxR; dx <= maxR; dx++) {
				for(int dz = -maxR; dz <= maxR; dz++) {
					int d2 = dx * dx + dz * dz;
					if(d2 >= (maxR - 1) * (maxR - 1) && d2 <= maxR * maxR + 1) {
						setLeafSafe(world, cx + dx, rimY, cz + dz, hugeBlock, 14);
					}
				}
			}
		}
	}

	// =========================================================================
	// 三、甘蔗 / 仙人掌 → 16~20 格通天株
	// =========================================================================

	public static boolean growGiantVertical(World world, int x, int y, int z, Block block) {
		if(world == null || world.isRemote) return false;
		int baseY = y;
		while(baseY > 1 && world.getBlock(x, baseY - 1, z) == block) {
			baseY--;
		}
		int topY = y;
		while(topY < 254 && world.getBlock(x, topY + 1, z) == block) {
			topY++;
		}
		int currentHeight = topY - baseY + 1;
		int targetHeight = 16 + world.rand.nextInt(5); // 16~20 格
		if(currentHeight >= targetHeight) {
			return false;
		}

		boolean isCactus = (block instanceof BlockCactus);
		int added = 0;
		for(int ny = topY + 1; ny < baseY + targetHeight && ny < 255; ny++) {
			if(!world.isAirBlock(x, ny, z)) break;
			if(isCactus && !EntityFertilizerMist.canCactusGrowAt(world, x, ny, z)) break;
			world.setBlock(x, ny, z, block, 0, 3);
			added++;
		}
		return added > 0;
	}

	// =========================================================================
	// 四、瓜藤 → 瞬满成熟并向四面有效空地结满最多 4 颗瓜
	// =========================================================================

	public static boolean growGiantStem(World world, int x, int y, int z, BlockStem stem) {
		if(world == null || world.isRemote) return false;
		boolean changed = false;
		if(world.getBlockMetadata(x, y, z) < 7) {
			world.setBlockMetadataWithNotify(x, y, z, 7, 3);
			changed = true;
		}

		Block fruit = (stem == Blocks.melon_stem) ? Blocks.melon_block : Blocks.pumpkin;
		int[][] dirs = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
		for(int i = 0; i < dirs.length; i++) {
			int fx = x + dirs[i][0];
			int fz = z + dirs[i][1];
			if(world.isAirBlock(fx, y, fz)) {
				Block below = world.getBlock(fx, y - 1, fz);
				if(below == Blocks.dirt || below == Blocks.grass || below == Blocks.farmland) {
					world.setBlock(fx, y, fz, fruit, 0, 3);
					changed = true;
				}
			}
		}
		return changed;
	}

	// =========================================================================
	// 四点五、HBM 特色作物（大麻/芥子柳/毛地黄/烟草/颠茄）→ 金坷垃巨型植物奇观
	// =========================================================================

	/** 判断给定地面格四邻是否有水方块（与 HBM 芥子柳原生需水规则一致；不强载未加载区块）。 */
	public static boolean hasAdjacentWater(World world, int x, int groundY, int z) {
		if(world == null || groundY < 0 || groundY > 255) return false;
		return (world.blockExists(x + 1, groundY, z) && world.getBlock(x + 1, groundY, z).getMaterial() == Material.water)
				|| (world.blockExists(x - 1, groundY, z) && world.getBlock(x - 1, groundY, z).getMaterial() == Material.water)
				|| (world.blockExists(x, groundY, z + 1) && world.getBlock(x, groundY, z + 1).getMaterial() == Material.water)
				|| (world.blockExists(x, groundY, z - 1) && world.getBlock(x, groundY, z - 1).getMaterial() == Material.water);
	}

	/**
	 * 手持金坷垃右键 HBM 植物（{@code plant_flower} / {@code plant_tall}）的巨型化入口。
	 *
	 * @param rx 植株根部 X
	 * @param ry 植株根部 Y（若右键的是 2 格高植物的上半格，调用方应已折算到下半格）
	 * @param rz 植株根部 Z
	 */
	public static boolean growGiantHbmPlant(World world, int rx, int ry, int rz, Block rootBlock, int rootMeta) {
		if(world == null || world.isRemote || rootBlock == null) return false;
		if(ModBlocks.giant_plant_stem == null || ModBlocks.giant_plant_canopy == null) return false;

		if(rootBlock == com.hbm.blocks.ModBlocks.plant_flower) {
			int rec = Math.abs(rootMeta) % EnumFlowerType.values().length;
			EnumFlowerType type = EnumFlowerType.values()[rec];
			switch(type) {
				case WEED:
					return growGiantHemp(world, rx, ry, rz);
				case CD0:
				case CD1:
					return growGiantMustardWillow(world, rx, ry, rz);
				case FOXGLOVE:
					return growGiantFoxglove(world, rx, ry, rz);
				case TOBACCO:
					return growGiantTobacco(world, rx, ry, rz);
				case NIGHTSHADE:
					return growGiantNightshade(world, rx, ry, rz);
				default:
					return false;
			}
		}

		if(rootBlock == com.hbm.blocks.ModBlocks.plant_tall) {
			int rec = (rootMeta & 7) % EnumTallFlower.values().length;
			EnumTallFlower type = EnumTallFlower.values()[rec];
			if(type == EnumTallFlower.WEED) {
				return growGiantHemp(world, rx, ry, rz);
			}
			return growGiantMustardWillow(world, rx, ry, rz);
		}

		return false;
	}

	/** 巨型大麻塔（15~20 格高，多层轮生锯齿掌状叶星冠）。 */
	private static boolean growGiantHemp(World world, int x, int y, int z) {
		Random rand = world.rand;
		int clear = measureHbmPlantClearance(world, x, y, z, 22);
		Block stem = ModBlocks.giant_plant_stem;
		Block leaf = ModBlocks.giant_plant_canopy;

		if(clear >= 15 && hasOpenCanopyRoom(world, x, y + Math.min(clear - 2, 12), z, 3)) {
			int height = Math.min(clear, 15 + rand.nextInt(6)); // 15~20
			clearOriginHbmPlant(world, x, y, z);

			// 底部 4 向纤维支撑根
			int[][] card = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
			for(int i = 0; i < 4; i++) {
				int bx = x + card[i][0];
				int bz = z + card[i][1];
				int bh = 1 + rand.nextInt(2);
				for(int dy = 0; dy < bh; dy++) {
					setLogSafe(world, bx, y + dy, bz, stem, BlockGiantHbmFlora.STEM_HEMP);
				}
			}

			// 主纤维干
			for(int dy = 0; dy < height - 1; dy++) {
				setLogSafe(world, x, y + dy, z, stem, BlockGiantHbmFlora.STEM_HEMP);
			}

			// 自下而上多层轮生星状掌叶
			int tierIdx = 0;
			for(int ty = y + 3; ty <= y + height - 3; ty += 3) {
				float frac = (float) (ty - y) / (float) height;
				int armLen = Math.max(2, Math.round(4.8F - frac * 3.0F));
				boolean diag = (tierIdx & 1) == 1;
				buildHempStarWhorl(world, x, ty, z, armLen, diag, stem, leaf);
				tierIdx++;
			}

			// 顶端嫩芽尖塔
			for(int dy = height - 2; dy <= height; dy++) {
				setLeafSafe(world, x, y + dy, z, leaf, BlockGiantHbmFlora.CANOPY_HEMP);
			}
			for(int i = 0; i < 4; i++) {
				setLeafSafe(world, x + card[i][0], y + height - 2, z + card[i][1], leaf, BlockGiantHbmFlora.CANOPY_HEMP);
			}
			return true;
		}

		if(clear >= 9) {
			int height = Math.min(clear, 9 + rand.nextInt(5)); // 9~13
			clearOriginHbmPlant(world, x, y, z);
			for(int dy = 0; dy < height - 1; dy++) {
				setLogSafe(world, x, y + dy, z, stem, BlockGiantHbmFlora.STEM_HEMP);
			}
			int tierIdx = 0;
			for(int ty = y + 2; ty <= y + height - 2; ty += 2) {
				float frac = (float) (ty - y) / (float) height;
				int armLen = Math.max(1, Math.round(3.2F - frac * 2.0F));
				buildHempStarWhorl(world, x, ty, z, armLen, (tierIdx & 1) == 1, stem, leaf);
				tierIdx++;
			}
			setLeafSafe(world, x, y + height - 1, z, leaf, BlockGiantHbmFlora.CANOPY_HEMP);
			setLeafSafe(world, x, y + height, z, leaf, BlockGiantHbmFlora.CANOPY_HEMP);
			return true;
		}

		// 极狭小空间降级：催成 2 格高大麻并额外奖励 2 株大麻
		boolean prev = BlockTallPlant.detectCut;
		BlockTallPlant.detectCut = false;
		try {
			if(world.isAirBlock(x, y + 1, z) || world.getBlock(x, y + 1, z) == com.hbm.blocks.ModBlocks.plant_tall) {
				world.setBlock(x, y, z, com.hbm.blocks.ModBlocks.plant_tall, EnumTallFlower.WEED.ordinal(), 3);
				world.setBlock(x, y + 1, z, com.hbm.blocks.ModBlocks.plant_tall, EnumTallFlower.WEED.ordinal() + 8, 3);
			}
		} finally {
			BlockTallPlant.detectCut = prev;
		}
		spawnFallbackDrop(world, x, y, z, new ItemStack(com.hbm.blocks.ModBlocks.plant_flower, 2, EnumFlowerType.WEED.ordinal()));
		return true;
	}

	private static void buildHempStarWhorl(World world, int cx, int cy, int cz, int armLen,
			boolean diagonal, Block stem, Block leaf) {
		int[][] dirs = diagonal
				? new int[][] { { 1, 1 }, { -1, 1 }, { 1, -1 }, { -1, -1 } }
				: new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

		for(int i = 0; i < dirs.length; i++) {
			int dx = dirs[i][0];
			int dz = dirs[i][1];
			int perpX = diagonal ? -dz : dz;
			int perpZ = diagonal ? dx : dx;

			for(int step = 1; step <= armLen; step++) {
				int px = cx + dx * step;
				int pz = cz + dz * step;
				int py = cy + (step == armLen && armLen >= 3 ? -1 : 0);

				if(step == 1 && armLen >= 3) {
					setLogSafe(world, px, py, pz, stem, BlockGiantHbmFlora.STEM_HEMP);
				} else {
					setLeafSafe(world, px, py, pz, leaf, BlockGiantHbmFlora.CANOPY_HEMP);
				}

				// 中段锯齿侧叶，做出标志性的掌状复叶轮廓
				if(step >= 2 && step < armLen) {
					setLeafSafe(world, px + perpX, py, pz + perpZ, leaf, BlockGiantHbmFlora.CANOPY_HEMP);
					setLeafSafe(world, px - perpX, py, pz - perpZ, leaf, BlockGiantHbmFlora.CANOPY_HEMP);
				}
			}
		}
		// 节点上方点缀一圈嫩叶
		for(int ox = -1; ox <= 1; ox++) {
			for(int oz = -1; oz <= 1; oz++) {
				if(ox == 0 && oz == 0) continue;
				if(Math.abs(ox) + Math.abs(oz) == 1) {
					setLeafSafe(world, cx + ox, cy + 1, cz + oz, leaf, BlockGiantHbmFlora.CANOPY_HEMP);
				}
			}
		}
	}

	/** 巨型垂枝芥子柳（16~22 格高，赤红曲干 + 漫天垂落的橙红镉柳帘幕；需邻水，金坷垃豁免死土/含油土）。 */
	private static boolean growGiantMustardWillow(World world, int x, int y, int z) {
		if(!hasAdjacentWater(world, x, y - 1, z)) {
			return false;
		}
		Random rand = world.rand;
		int clear = measureHbmPlantClearance(world, x, y, z, 24);
		Block stem = ModBlocks.giant_plant_stem;
		Block leaf = ModBlocks.giant_plant_canopy;

		// 若脚下本身是死土/含油土，呼应原版顺带净化成普通泥土
		Block soil = world.getBlock(x, y - 1, z);
		boolean cleanseSoil = (soil == com.hbm.blocks.ModBlocks.dirt_dead || soil == com.hbm.blocks.ModBlocks.dirt_oily);

		if(clear >= 16 && hasOpenCanopyRoom(world, x, y + Math.min(clear - 3, 14), z, 4)) {
			int height = Math.min(clear, 16 + rand.nextInt(7)); // 16~22
			clearOriginHbmPlant(world, x, y, z);
			if(cleanseSoil) world.setBlock(x, y - 1, z, Blocks.dirt, 0, 3);

			// 粗壮赤柳主干（底部 2×2 优先，否则 1×1 配合 4 向板根）
			boolean use2x2 = measureTrunkClearance(world, x, y, z, 0, 1, 0, 1, height / 2) >= height / 2;
			int trunkTop = y + (int) (height * 0.56F);
			for(int ty = y; ty <= trunkTop; ty++) {
				setLogSafe(world, x, ty, z, stem, BlockGiantHbmFlora.STEM_WILLOW);
				if(use2x2 && ty <= y + (int) (height * 0.45F)) {
					setLogSafe(world, x + 1, ty, z, stem, BlockGiantHbmFlora.STEM_WILLOW);
					setLogSafe(world, x, ty, z + 1, stem, BlockGiantHbmFlora.STEM_WILLOW);
					setLogSafe(world, x + 1, ty, z + 1, stem, BlockGiantHbmFlora.STEM_WILLOW);
				}
			}
			// 地面四向曲折板根
			int[][] roots = { { -1, 0 }, { 2, 0 }, { 0, -1 }, { 0, 2 }, { -1, -1 }, { 2, 2 } };
			for(int i = 0; i < roots.length; i++) {
				int rx = x + (use2x2 ? roots[i][0] : MathHelper.clamp_int(roots[i][0], -1, 1));
				int rz = z + (use2x2 ? roots[i][1] : MathHelper.clamp_int(roots[i][1], -1, 1));
				int rh = 1 + rand.nextInt(3);
				for(int dy = 0; dy < rh; dy++) {
					setLogSafe(world, rx, y + dy, rz, stem, BlockGiantHbmFlora.STEM_WILLOW);
				}
			}

			// 6 根优雅拱起的赤红大枝 + 顶部柳冠
			int crownY = y + height - 3;
			int branchCount = 6;
			double baseAngle = rand.nextDouble() * Math.PI * 2.0D;
			for(int i = 0; i < branchCount; i++) {
				double ang = baseAngle + (Math.PI * 2.0D * i) / branchCount + (rand.nextDouble() - 0.5D) * 0.35D;
				int reach = 5 + rand.nextInt(2);
				int startY = trunkTop - 2 + (i % 3);
				int endX = x + (int) Math.round(Math.cos(ang) * reach);
				int endZ = z + (int) Math.round(Math.sin(ang) * reach);
				int endY = Math.min(y + height - 2, crownY - 1 + rand.nextInt(3));
				buildBranchLine(world, x, startY, z, endX, endY, endZ, stem, BlockGiantHbmFlora.STEM_WILLOW);
				placeFloraBlob(world, endX, endY, endZ, 2.8D, 2.0D, leaf, BlockGiantHbmFlora.CANOPY_WILLOW, rand);
			}

			// 伞状巨型赤红柳冠 + 漫天垂柳帘幕
			int domeRad = 6;
			for(int dy = -2; dy <= 3; dy++) {
				double layerR = domeRad - Math.abs(dy) * 1.15D;
				int rCeil = MathHelper.ceiling_double_int(layerR);
				for(int dx = -rCeil; dx <= rCeil; dx++) {
					for(int dz = -rCeil; dz <= rCeil; dz++) {
						double dist = Math.sqrt(dx * dx + dz * dz);
						if(dist <= layerR + (rand.nextDouble() * 0.45D - 0.15D)) {
							int wx = x + dx;
							int wy = crownY + dy;
							int wz = z + dz;
							setLeafSafe(world, wx, wy, wz, leaf, BlockGiantHbmFlora.CANOPY_WILLOW);

							// 在树冠外圈向下垂挂错落有致的橙红柳条（离地至少保留 2 格通行高度）
							if(dy == -2 && dist >= 3.2D && dist <= domeRad + 0.3D && rand.nextFloat() < 0.42F) {
								int drapeLen = 4 + rand.nextInt(7); // 4~10 格垂柳帘
								for(int drop = 1; drop <= drapeLen; drop++) {
									int py = wy - drop;
									if(py <= y + 2 || !world.blockExists(wx, py, wz)) break;
									if(!world.isAirBlock(wx, py, wz)) break;
									world.setBlock(wx, py, wz, leaf, BlockGiantHbmFlora.CANOPY_WILLOW, 2);
								}
							}
						}
					}
				}
			}
			return true;
		}

		if(clear >= 10) {
			int height = Math.min(clear, 10 + rand.nextInt(5)); // 10~14
			clearOriginHbmPlant(world, x, y, z);
			if(cleanseSoil) world.setBlock(x, y - 1, z, Blocks.dirt, 0, 3);

			int crownY = y + height - 2;
			for(int ty = y; ty <= crownY - 1; ty++) {
				setLogSafe(world, x, ty, z, stem, BlockGiantHbmFlora.STEM_WILLOW);
			}
			int[][] dirs = { { 3, 0 }, { -3, 0 }, { 0, 3 }, { 0, -3 } };
			for(int i = 0; i < dirs.length; i++) {
				buildBranchLine(world, x, crownY - 3, z, x + dirs[i][0], crownY, z + dirs[i][1],
						stem, BlockGiantHbmFlora.STEM_WILLOW);
			}
			for(int dy = -1; dy <= 2; dy++) {
				double layerR = 4.0D - Math.abs(dy) * 0.9D;
				int rCeil = MathHelper.ceiling_double_int(layerR);
				for(int dx = -rCeil; dx <= rCeil; dx++) {
					for(int dz = -rCeil; dz <= rCeil; dz++) {
						double dist = Math.sqrt(dx * dx + dz * dz);
						if(dist <= layerR) {
							setLeafSafe(world, x + dx, crownY + dy, z + dz, leaf, BlockGiantHbmFlora.CANOPY_WILLOW);
							if(dy == -1 && dist >= 2.3D && rand.nextFloat() < 0.45F) {
								int drapeLen = 3 + rand.nextInt(4);
								for(int drop = 1; drop <= drapeLen; drop++) {
									int py = crownY + dy - drop;
									if(py <= y + 1 || !world.blockExists(x + dx, py, z + dz) || !world.isAirBlock(x + dx, py, z + dz)) break;
									world.setBlock(x + dx, py, z + dz, leaf, BlockGiantHbmFlora.CANOPY_WILLOW, 2);
								}
							}
						}
					}
				}
			}
			return true;
		}

		// 狭小空间降级：直接催熟至满阶 2 格芥子柳 CD4（同样豁免死土/含油土）
		if(world.isAirBlock(x, y + 1, z) || world.getBlock(x, y + 1, z) == com.hbm.blocks.ModBlocks.plant_tall) {
			boolean prev = BlockTallPlant.detectCut;
			BlockTallPlant.detectCut = false;
			try {
				world.setBlock(x, y, z, com.hbm.blocks.ModBlocks.plant_tall, EnumTallFlower.CD4.ordinal(), 3);
				world.setBlock(x, y + 1, z, com.hbm.blocks.ModBlocks.plant_tall, EnumTallFlower.CD4.ordinal() + 8, 3);
				if(cleanseSoil) world.setBlock(x, y - 1, z, Blocks.dirt, 0, 3);
			} finally {
				BlockTallPlant.detectCut = prev;
			}
			return true;
		}
		return false;
	}

	/** 巨型毛地黄花塔（15~20 格高，微弯绿茎螺旋垂挂 6~7 朵中空 3D 斑点紫粉巨铃铛 + 微光花蕊）。 */
	private static boolean growGiantFoxglove(World world, int x, int y, int z) {
		Random rand = world.rand;
		int clear = measureHbmPlantClearance(world, x, y, z, 22);
		Block stem = ModBlocks.giant_plant_stem;
		Block canopy = ModBlocks.giant_plant_canopy;

		if(clear >= 15 && hasOpenCanopyRoom(world, x, y + Math.min(clear - 3, 12), z, 3)) {
			int height = Math.min(clear, 15 + rand.nextInt(6)); // 15~20
			clearOriginHbmPlant(world, x, y, z);

			// 底部宽大翠绿莲座基叶
			double leanAng = rand.nextDouble() * Math.PI * 2.0D;
			double leanDx = Math.cos(leanAng);
			double leanDz = Math.sin(leanAng);
			int[][] rosette = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 }, { 1, 1 }, { -1, 1 }, { 1, -1 }, { -1, -1 } };
			for(int i = 0; i < rosette.length; i++) {
				int rx = rosette[i][0];
				int rz = rosette[i][1];
				setLogSafe(world, x + rx, y, z + rz, stem, BlockGiantHbmFlora.STEM_FOXGLOVE);
				if(Math.abs(rx) + Math.abs(rz) == 1) {
					setLogSafe(world, x + rx * 2, y, z + rz * 2, stem, BlockGiantHbmFlora.STEM_FOXGLOVE);
					setLogSafe(world, x + rx * 2, y + 1, z + rz * 2, stem, BlockGiantHbmFlora.STEM_FOXGLOVE);
					setLogSafe(world, x + rx * 3, y + 1, z + rz * 3, stem, BlockGiantHbmFlora.STEM_FOXGLOVE);
				}
			}

			// 微弯挺拔花序主茎
			int[] spineX = new int[height + 1];
			int[] spineZ = new int[height + 1];
			for(int dy = 0; dy <= height; dy++) {
				double bend = Math.pow((double) dy / (double) height, 1.8D) * 2.2D;
				spineX[dy] = x + (int) Math.round(leanDx * bend);
				spineZ[dy] = z + (int) Math.round(leanDz * bend);
				if(dy < height - 1) {
					setLogSafe(world, spineX[dy], y + dy, spineZ[dy], stem, BlockGiantHbmFlora.STEM_FOXGLOVE);
				}
			}

			// 沿花茎中上段螺旋垂挂 6~7 朵巨型中空紫粉铃铛花
			double spiral = rand.nextDouble() * Math.PI * 2.0D;
			int bellCount = 0;
			for(int dy = 5; dy <= height - 3; dy += 2) {
				double ang = spiral + bellCount * 2.15D; // ~123度黄金角螺旋分布
				int offX = (int) Math.round(Math.cos(ang) * 2.2D);
				int offZ = (int) Math.round(Math.sin(ang) * 2.2D);
				int bx = spineX[dy] + offX;
				int bz = spineZ[dy] + offZ;
				// 绿花梗连接到主茎
				buildBranchLine(world, spineX[dy], y + dy, spineZ[dy], bx, y + dy, bz, stem, BlockGiantHbmFlora.STEM_FOXGLOVE);
				boolean largeBell = (dy <= height - 6);
				buildFoxgloveBell(world, bx, y + dy - 1, bz, largeBell, canopy);
				bellCount++;
			}

			// 顶端未绽放紫粉花蕾尖顶
			int tx = spineX[height - 1];
			int tz = spineZ[height - 1];
			setLeafSafe(world, tx, y + height - 1, tz, canopy, BlockGiantHbmFlora.CANOPY_FOXGLOVE_PETAL);
			setLeafSafe(world, tx, y + height, tz, canopy, BlockGiantHbmFlora.CANOPY_FOXGLOVE_PETAL);
			setLeafSafe(world, tx + 1, y + height - 2, tz, canopy, BlockGiantHbmFlora.CANOPY_FOXGLOVE_PETAL);
			setLeafSafe(world, tx - 1, y + height - 2, tz, canopy, BlockGiantHbmFlora.CANOPY_FOXGLOVE_PETAL);
			return true;
		}

		if(clear >= 9) {
			int height = Math.min(clear, 9 + rand.nextInt(4)); // 9~12
			clearOriginHbmPlant(world, x, y, z);
			for(int dy = 0; dy < height - 1; dy++) {
				setLogSafe(world, x, y + dy, z, stem, BlockGiantHbmFlora.STEM_FOXGLOVE);
			}
			int[][] bellDirs = { { 2, 0 }, { -2, 0 }, { 0, 2 }, { 0, -2 } };
			int idx = 0;
			for(int dy = 4; dy <= height - 2; dy += 2) {
				int[] d = bellDirs[(idx++) & 3];
				buildBranchLine(world, x, y + dy, z, x + d[0], y + dy, z + d[1], stem, BlockGiantHbmFlora.STEM_FOXGLOVE);
				buildFoxgloveBell(world, x + d[0], y + dy - 1, z + d[1], false, canopy);
			}
			setLeafSafe(world, x, y + height - 1, z, canopy, BlockGiantHbmFlora.CANOPY_FOXGLOVE_PETAL);
			return true;
		}

		// 极狭小空间降级：保留原花并额外复制 3 朵毛地黄
		spawnFallbackDrop(world, x, y, z, new ItemStack(com.hbm.blocks.ModBlocks.plant_flower, 3, EnumFlowerType.FOXGLOVE.ordinal()));
		return true;
	}

	/** 建造一朵开口向下、内含微光鹅黄花蕊的 3D 中空毛地黄巨型铃铛花。 */
	private static void buildFoxgloveBell(World world, int cx, int topY, int cz, boolean large, Block canopy) {
		// 铃铛顶帽
		setLeafSafe(world, cx, topY, cz, canopy, BlockGiantHbmFlora.CANOPY_FOXGLOVE_PETAL);
		// 内嵌发光鹅黄花蕊核
		setLeafSafe(world, cx, topY - 1, cz, canopy, BlockGiantHbmFlora.CANOPY_FOXGLOVE_STAMEN);

		int[][] sides = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
		int[][] corners = { { 1, 1 }, { -1, 1 }, { 1, -1 }, { -1, -1 } };

		// 铃铛中壁（中空包裹花蕊）
		for(int i = 0; i < 4; i++) {
			setLeafSafe(world, cx + sides[i][0], topY, cz + sides[i][1], canopy, BlockGiantHbmFlora.CANOPY_FOXGLOVE_PETAL);
			setLeafSafe(world, cx + sides[i][0], topY - 1, cz + sides[i][1], canopy, BlockGiantHbmFlora.CANOPY_FOXGLOVE_PETAL);
			setLeafSafe(world, cx + sides[i][0], topY - 2, cz + sides[i][1], canopy, BlockGiantHbmFlora.CANOPY_FOXGLOVE_PETAL);
		}
		// 大铃铛加宽外扩花裙口（底部中空可仰望内部花蕊！）
		if(large) {
			for(int i = 0; i < 4; i++) {
				setLeafSafe(world, cx + corners[i][0], topY - 1, cz + corners[i][1], canopy, BlockGiantHbmFlora.CANOPY_FOXGLOVE_PETAL);
				setLeafSafe(world, cx + corners[i][0], topY - 2, cz + corners[i][1], canopy, BlockGiantHbmFlora.CANOPY_FOXGLOVE_PETAL);
			}
		}
	}

	/** 巨型阔叶烟草丛（11~15 格高，多轮超宽弧形巨叶层叠伸展，霸气十足）。 */
	private static boolean growGiantTobacco(World world, int x, int y, int z) {
		Random rand = world.rand;
		int clear = measureHbmPlantClearance(world, x, y, z, 17);
		Block stem = ModBlocks.giant_plant_stem;
		Block leaf = ModBlocks.giant_plant_canopy;

		if(clear >= 10 && hasOpenCanopyRoom(world, x, y + Math.min(clear - 2, 8), z, 4)) {
			int height = Math.min(clear, 11 + rand.nextInt(5)); // 11~15
			clearOriginHbmPlant(world, x, y, z);

			// 肥厚烟梗基座 + 主茎
			int[][] card = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
			for(int i = 0; i < 4; i++) {
				for(int dy = 0; dy < 3; dy++) {
					setLogSafe(world, x + card[i][0], y + dy, z + card[i][1], stem, BlockGiantHbmFlora.STEM_TOBACCO);
				}
			}
			for(int dy = 0; dy <= height - 2; dy++) {
				setLogSafe(world, x, y + dy, z, stem, BlockGiantHbmFlora.STEM_TOBACCO);
			}

			// 3~4 层错位辐射伸展的巨型宽阔烟叶
			double rot0 = rand.nextDouble() * Math.PI * 2.0D;
			int tierCount = 0;
			for(int ty = y + 2; ty <= y + height - 2; ty += 3) {
				float frac = (float) (ty - y) / (float) height;
				int leafLen = Math.max(3, Math.round(6.2F - frac * 2.5F));
				int blades = (frac < 0.65F) ? 6 : 5;
				double tierRot = rot0 + tierCount * 0.55D;
				for(int b = 0; b < blades; b++) {
					double ang = tierRot + (Math.PI * 2.0D * b) / blades;
					buildGiantTobaccoBlade(world, x, ty, z, ang, leafLen, stem, leaf);
				}
				tierCount++;
			}

			// 顶端竖生嫩烟心
			setLeafSafe(world, x, y + height - 1, z, leaf, BlockGiantHbmFlora.CANOPY_TOBACCO);
			setLeafSafe(world, x, y + height, z, leaf, BlockGiantHbmFlora.CANOPY_TOBACCO);
			for(int i = 0; i < 4; i++) {
				setLeafSafe(world, x + card[i][0], y + height - 1, z + card[i][1], leaf, BlockGiantHbmFlora.CANOPY_TOBACCO);
			}
			return true;
		}

		if(clear >= 6) {
			int height = Math.min(clear, 7 + rand.nextInt(3)); // 7~9
			clearOriginHbmPlant(world, x, y, z);
			for(int dy = 0; dy < height - 1; dy++) {
				setLogSafe(world, x, y + dy, z, stem, BlockGiantHbmFlora.STEM_TOBACCO);
			}
			for(int ty = y + 2; ty <= y + height - 2; ty += 3) {
				for(int b = 0; b < 4; b++) {
					double ang = (Math.PI * 0.5D * b) + (ty * 0.4D);
					buildGiantTobaccoBlade(world, x, ty, z, ang, 3, stem, leaf);
				}
			}
			setLeafSafe(world, x, y + height - 1, z, leaf, BlockGiantHbmFlora.CANOPY_TOBACCO);
			return true;
		}

		spawnFallbackDrop(world, x, y, z, new ItemStack(com.hbm.blocks.ModBlocks.plant_flower, 3, EnumFlowerType.TOBACCO.ordinal()));
		return true;
	}

	/** 建造一片宽大拱起、叶尖微垂、全 6 邻面连贯（绝不断裂悬空）的巨型烟草阔叶。 */
	private static void buildGiantTobaccoBlade(World world, int cx, int cy, int cz, double angle,
			int length, Block stem, Block leaf) {
		double dx = Math.cos(angle);
		double dz = Math.sin(angle);
		double px = -dz;
		double pz = dx;

		int steps = Math.max(length * 4, 8);
		int prevX = cx;
		int prevY = cy;
		int prevZ = cz;

		for(int i = 1; i <= steps; i++) {
			double t = (double) i / (double) steps;
			double dist = t * length;
			// 平滑拱起再自然微垂的连续弧线，消除突变断层
			double arc = Math.sin(t * Math.PI * 0.85D) * 1.45D - (t * t * 1.15D);
			int mx = cx + (int) Math.round(dx * dist);
			int mz = cz + (int) Math.round(dz * dist);
			int my = cy + (int) Math.round(arc);

			boolean isMidribStem = (t <= 0.45D);

			// 逐轴桥接 (prevX, prevY, prevZ) -> (mx, my, mz)，保证主叶脉严格 6 邻面相连绝不悬空
			while(prevX != mx || prevY != my || prevZ != mz) {
				if(prevX != mx) {
					prevX += (mx > prevX) ? 1 : -1;
				} else if(prevZ != mz) {
					prevZ += (mz > prevZ) ? 1 : -1;
				} else {
					prevY += (my > prevY) ? 1 : -1;
				}
				placeTobaccoBladeCell(world, prevX, prevY, prevZ, isMidribStem, stem, leaf);
			}

			// 中段向两侧密采样铺展阔叶叶面，且每一步均做面桥接，杜绝斜角镂空与浮空块
			if(t >= 0.18D && t <= 0.88D) {
				double halfW = (t <= 0.72D) ? 1.25D : 0.80D;
				for(int side = -1; side <= 1; side += 2) {
					int lxPrev = mx;
					int lzPrev = mz;
					for(double w = 0.35D; w <= halfW + 0.01D; w += 0.35D) {
						int lx = mx + (int) Math.round(px * w * side);
						int lz = mz + (int) Math.round(pz * w * side);
						while(lxPrev != lx || lzPrev != lz) {
							if(lxPrev != lx) {
								lxPrev += (lx > lxPrev) ? 1 : -1;
							} else {
								lzPrev += (lz > lzPrev) ? 1 : -1;
							}
							setLeafSafe(world, lxPrev, my, lzPrev, leaf, BlockGiantHbmFlora.CANOPY_TOBACCO);
						}
					}
				}
			}
		}
	}

	private static void placeTobaccoBladeCell(World world, int x, int y, int z,
			boolean isStem, Block stem, Block leaf) {
		if(isStem) {
			setLogSafe(world, x, y, z, stem, BlockGiantHbmFlora.STEM_TOBACCO);
		} else {
			setLeafSafe(world, x, y, z, leaf, BlockGiantHbmFlora.CANOPY_TOBACCO);
		}
	}

	/** 巨型颠茄毒花树（12~16 格高，扭曲分叉暗紫毒茎 + 哥特毒花伞冠 + 垂挂毒花串）。 */
	private static boolean growGiantNightshade(World world, int x, int y, int z) {
		Random rand = world.rand;
		int clear = measureHbmPlantClearance(world, x, y, z, 18);
		Block stem = ModBlocks.giant_plant_stem;
		Block blossom = ModBlocks.giant_plant_canopy;

		if(clear >= 12 && hasOpenCanopyRoom(world, x, y + Math.min(clear - 3, 10), z, 3)) {
			int height = Math.min(clear, 12 + rand.nextInt(5)); // 12~16
			clearOriginHbmPlant(world, x, y, z);

			int forkY = y + 4 + rand.nextInt(2);
			for(int ty = y; ty <= forkY; ty++) {
				setLogSafe(world, x, ty, z, stem, BlockGiantHbmFlora.STEM_NIGHTSHADE);
			}
			// 地面扭曲根须
			int[][] roots = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
			for(int i = 0; i < 4; i++) {
				setLogSafe(world, x + roots[i][0], y, z + roots[i][1], stem, BlockGiantHbmFlora.STEM_NIGHTSHADE);
				if(rand.nextBoolean()) {
					setLogSafe(world, x + roots[i][0], y + 1, z + roots[i][1], stem, BlockGiantHbmFlora.STEM_NIGHTSHADE);
				}
			}

			// 4 根向外张开的扭曲分叉主枝 + 枝顶暗紫毒花冠 + 倒垂花串
			int limbs = 4;
			double rot0 = rand.nextDouble() * Math.PI * 2.0D;
			for(int i = 0; i < limbs; i++) {
				double ang = rot0 + (Math.PI * 2.0D * i) / limbs + (rand.nextDouble() - 0.5D) * 0.45D;
				int midR = 2;
				int endR = 4 + rand.nextInt(2);
				int midX = x + (int) Math.round(Math.cos(ang) * midR);
				int midZ = z + (int) Math.round(Math.sin(ang) * midR);
				int midY = forkY + 3 + rand.nextInt(2);
				int endX = x + (int) Math.round(Math.cos(ang + 0.25D) * endR);
				int endZ = z + (int) Math.round(Math.sin(ang + 0.25D) * endR);
				int endY = Math.min(y + height - 2, midY + 3 + rand.nextInt(3));

				buildBranchLine(world, x, forkY, z, midX, midY, midZ, stem, BlockGiantHbmFlora.STEM_NIGHTSHADE);
				buildBranchLine(world, midX, midY, midZ, endX, endY, endZ, stem, BlockGiantHbmFlora.STEM_NIGHTSHADE);
				placeFloraBlob(world, endX, endY + 1, endZ, 2.7D, 2.0D, blossom, BlockGiantHbmFlora.CANOPY_NIGHTSHADE, rand);

				// 枝梢垂挂 2~3 格幽紫毒花铃串
				int pendLen = 2 + rand.nextInt(2);
				for(int drop = 1; drop <= pendLen; drop++) {
					if(endY - drop <= y + 1 || !world.blockExists(endX, endY - drop, endZ) || !world.isAirBlock(endX, endY - drop, endZ)) break;
					world.setBlock(endX, endY - drop, endZ, blossom, BlockGiantHbmFlora.CANOPY_NIGHTSHADE, 2);
				}
			}

			// 中央主冠补满层次
			buildBranchLine(world, x, forkY, z, x, y + height - 2, z, stem, BlockGiantHbmFlora.STEM_NIGHTSHADE);
			placeFloraBlob(world, x, y + height - 1, z, 3.0D, 2.2D, blossom, BlockGiantHbmFlora.CANOPY_NIGHTSHADE, rand);
			return true;
		}

		if(clear >= 8) {
			int height = Math.min(clear, 8 + rand.nextInt(3)); // 8~10
			clearOriginHbmPlant(world, x, y, z);
			int forkY = y + 3;
			for(int ty = y; ty <= forkY; ty++) {
				setLogSafe(world, x, ty, z, stem, BlockGiantHbmFlora.STEM_NIGHTSHADE);
			}
			for(int i = 0; i < 3; i++) {
				double ang = (Math.PI * 2.0D * i) / 3.0D + rand.nextDouble() * 0.4D;
				int endX = x + (int) Math.round(Math.cos(ang) * 3.0D);
				int endZ = z + (int) Math.round(Math.sin(ang) * 3.0D);
				int endY = y + height - 2;
				buildBranchLine(world, x, forkY, z, endX, endY, endZ, stem, BlockGiantHbmFlora.STEM_NIGHTSHADE);
				placeFloraBlob(world, endX, endY, endZ, 2.0D, 1.6D, blossom, BlockGiantHbmFlora.CANOPY_NIGHTSHADE, rand);
			}
			return true;
		}

		spawnFallbackDrop(world, x, y, z, new ItemStack(com.hbm.blocks.ModBlocks.plant_flower, 3, EnumFlowerType.NIGHTSHADE.ordinal()));
		return true;
	}

	private static int measureHbmPlantClearance(World world, int cx, int baseY, int cz, int maxCheck) {
		for(int dy = 1; dy <= maxCheck; dy++) {
			int y = baseY + dy;
			if(y >= 254) return dy - 1;
			// 放行自身 2 格高 HBM 植物的上半格，避免把自身误判成天花板障碍
			if(dy == 1 && world.getBlock(cx, y, cz) == com.hbm.blocks.ModBlocks.plant_tall) {
				continue;
			}
			if(!isReplaceableForGiant(world, cx, y, cz)) {
				return dy - 1;
			}
		}
		return maxCheck;
	}

	private static void clearOriginHbmPlant(World world, int x, int y, int z) {
		boolean prev = BlockTallPlant.detectCut;
		BlockTallPlant.detectCut = false;
		try {
			if(world.getBlock(x, y + 1, z) == com.hbm.blocks.ModBlocks.plant_tall) {
				world.setBlockToAir(x, y + 1, z);
			}
			world.setBlockToAir(x, y, z);
		} finally {
			BlockTallPlant.detectCut = prev;
		}
	}

	private static void buildBranchLine(World world, int x0, int y0, int z0,
			int x1, int y1, int z1, Block stemBlock, int stemMeta) {
		int dx = x1 - x0;
		int dy = y1 - y0;
		int dz = z1 - z0;
		int steps = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
		if(steps <= 0) {
			setLogSafe(world, x0, y0, z0, stemBlock, stemMeta);
			return;
		}
		for(int s = 0; s <= steps; s++) {
			double t = (double) s / (double) steps;
			int px = x0 + (int) Math.round(dx * t);
			int py = y0 + (int) Math.round(dy * t);
			int pz = z0 + (int) Math.round(dz * t);
			setLogSafe(world, px, py, pz, stemBlock, stemMeta);
		}
	}

	private static void placeFloraBlob(World world, int cx, int cy, int cz, double rXZ, double rY,
			Block block, int meta, Random rand) {
		int rx = MathHelper.ceiling_double_int(rXZ);
		int ry = MathHelper.ceiling_double_int(rY);
		for(int dy = -ry; dy <= ry; dy++) {
			for(int dx = -rx; dx <= rx; dx++) {
				for(int dz = -rx; dz <= rx; dz++) {
					double n = (dx * dx + dz * dz) / (rXZ * rXZ) + (dy * dy) / (rY * rY);
					if(n <= 1.0D + (rand.nextDouble() * 0.25D - 0.10D)) {
						setLeafSafe(world, cx + dx, cy + dy, cz + dz, block, meta);
					}
				}
			}
		}
	}

	private static void spawnFallbackDrop(World world, int x, int y, int z, ItemStack stack) {
		if(stack == null || stack.stackSize <= 0) return;
		EntityItem item = new EntityItem(world, x + 0.5D, y + 0.45D, z + 0.5D, stack);
		item.motionX = (world.rand.nextDouble() - 0.5D) * 0.12D;
		item.motionY = 0.20D;
		item.motionZ = (world.rand.nextDouble() - 0.5D) * 0.12D;
		world.spawnEntityInWorld(item);
	}

	// =========================================================================
	// 五、净空检测与零拆家安全放置辅助
	// =========================================================================

	private static int measureTrunkClearance(World world, int cx, int baseY, int cz,
			int minDx, int maxDx, int minDz, int maxDz, int maxCheck) {
		for(int dy = 1; dy <= maxCheck; dy++) {
			int y = baseY + dy;
			if(y >= 254) return dy - 1;
			for(int dx = minDx; dx <= maxDx; dx++) {
				for(int dz = minDz; dz <= maxDz; dz++) {
					if(!isReplaceableForGiant(world, cx + dx, y, cz + dz)) {
						return dy - 1;
					}
				}
			}
		}
		return maxCheck;
	}

	private static boolean hasOpenCanopyRoom(World world, int cx, int cy, int cz, int radius) {
		if(cy <= 2 || cy >= 253) return false;
		int total = 0;
		int open = 0;
		for(int dx = -radius; dx <= radius; dx += 2) {
			for(int dz = -radius; dz <= radius; dz += 2) {
				total++;
				if(isReplaceableForGiant(world, cx + dx, cy, cz + dz)) {
					open++;
				}
			}
		}
		return total > 0 && open * 10 >= total * 6;
	}

	private static boolean isReplaceableForGiant(World world, int x, int y, int z) {
		if(y <= 0 || y >= 255 || !world.blockExists(x, y, z)) return false;
		if(world.isAirBlock(x, y, z)) return true;
		Block b = world.getBlock(x, y, z);
		return (b instanceof BlockLeavesBase) || isSoftPlantOrSnow(world, x, y, z);
	}

	private static boolean isSoftPlantOrSnow(World world, int x, int y, int z) {
		Block b = world.getBlock(x, y, z);
		return b == Blocks.vine
				|| b == Blocks.snow_layer
				|| b == Blocks.tallgrass
				|| b == Blocks.double_plant
				|| b == Blocks.sapling
				|| b == Blocks.red_mushroom
				|| b == Blocks.brown_mushroom;
	}

	private static void setLogSafe(World world, int x, int y, int z, Block block, int meta) {
		if(y <= 0 || y >= 255 || !world.blockExists(x, y, z)) return;
		if(isReplaceableForGiant(world, x, y, z) || world.getBlock(x, y, z) == block) {
			world.setBlock(x, y, z, block, meta, 2);
		}
	}

	private static void setLeafSafe(World world, int x, int y, int z, Block block, int meta) {
		if(y <= 0 || y >= 255 || !world.blockExists(x, y, z)) return;
		if(world.isAirBlock(x, y, z) || isSoftPlantOrSnow(world, x, y, z)) {
			world.setBlock(x, y, z, block, meta, 2);
		}
	}
}
