package com.makentmgreatagain.europa;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.hbm.blocks.BlockDummyable;
import com.hbm.blocks.ModBlocks;
import com.hbm.blocks.generic.BlockConcreteColoredExt;
import com.hbm.blocks.machine.MachineFluidTank;
import com.hbm.blocks.machine.MachineLiquefactor;
import com.hbm.blocks.machine.Spotlight;
import com.hbm.blocks.network.MachineBatterySocket;
import com.hbm.handler.MultiblockHandlerXR;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.ModItems;
import com.hbm.items.armor.ArmorFSBPowered;
import com.hbm.items.food.ItemConserve;
import com.hbm.items.machine.ItemBatteryPack;
import com.hbm.items.weapon.sedna.factory.GunFactory;
import com.hbm.tileentity.machine.storage.TileEntityBatteryBase;
import com.hbm.tileentity.machine.storage.TileEntityBatterySocket;
import com.hbm.tileentity.machine.storage.TileEntityCrateBase;
import com.hbm.tileentity.machine.storage.TileEntityMachineFluidTank;
import com.makentmgreatagain.MakeNTMGreatAgain;

import cpw.mods.fml.common.registry.GameRegistry;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 「欧罗巴失联」初始海上科考孤台「孤台-01」生成器 (35 × 45)。
 *
 * <p>建筑风格参考 NTM: Space 航天版「火星救援 (martian-base.nbt)」的洁白/橙色/工业灰双层混凝土
 * 航天舱体、切角轮廓、钢格栅走道、硼玻璃观景窗、电动气密滑门与荧光灯照明，并针对欧罗巴强酸核海
 * 改造成带深海沉箱立柱、下海采样栈桥与 256,000 mB 淡水主储罐的海上科考平台。</p>
 *
 * <ul>
 *   <li>占地：X ∈ [-17, +17] (35 格宽)，Z ∈ [-22, +22] (45 格长)，四角 45° 切角；</li>
 *   <li>甲板标高：Y = 66（海面 Y = 64 之上 2 格），6 根 3×3 沉箱基桩直抵海床；</li>
 *   <li>出生点：(0, 67, -2)，位于中央主栖息舱大厅正中。</li>
 * </ul>
 */
public final class EuropaStarterBaseBuilder {

	public static final int DECK_Y = EuropaLostMode.SEA_LEVEL + 2; // Y = 66
	public static final int FLOOR_Y = DECK_Y;                      // Y = 66 (室内地坪)
	public static final int INSIDE_Y = DECK_Y + 1;                 // Y = 67 (人物站立层)

	public static final int SPAWN_X = -1;
	public static final int SPAWN_Y = INSIDE_Y + 6;                // Y = 73 (二楼生活起居室室内中央，双床正前方)
	public static final int SPAWN_Z = 3;

	// concrete_colored 元数据 (原版染料色号)
	private static final int COL_WHITE = 0;
	private static final int COL_ORANGE = 1;
	private static final int COL_GRAY = 7;
	private static final int COL_LIGHT_GRAY = 8;

	// concrete_colored_ext 元数据
	private static final int EXT_MACHINE = BlockConcreteColoredExt.EnumConcreteType.MACHINE.ordinal();
	private static final int EXT_STRIPE  = BlockConcreteColoredExt.EnumConcreteType.MACHINE_STRIPE.ordinal();
	private static final int EXT_HAZARD  = BlockConcreteColoredExt.EnumConcreteType.HAZARD.ordinal();

	private EuropaStarterBaseBuilder() {}

	/** 建筑统一使用本附属的铒玻璃（CT 连接透亮材质）。 */
	private static Block glassBlock() {
		return com.makentmgreatagain.init.ModBlocks.glass_erbium != null
				? com.makentmgreatagain.init.ModBlocks.glass_erbium : ModBlocks.glass_boron;
	}

	/** 12 根 3×3 深海沉箱立柱的中心坐标（覆盖全 43×53 平台）。 */
	private static final int[][] CAISSON_LEGS = new int[][] {
		{ -20, -16 }, { -10, -16 }, { 14, -16 },
		{ -20,   0 }, { -10,   0 }, { 14,   0 },
		{ -20,  14 }, { -10,  14 }, { 14,  14 },
		{ -20,  25 }, { -10,  25 }, { 14,  25 }
	};

	private static boolean isGirderX(int x) {
		return x == -20 || x == -10 || x == 14;
	}

	private static boolean isGirderZ(int z) {
		return z == -16 || z == 0 || z == 14 || z == 25;
	}

	/** 南侧补给与起降平台（X ∈ [-23, +19], Z ∈ [37, 63]）的 9 根 3×3 深海沉箱立柱。 */
	private static final int[][] SOUTH_CAISSON_LEGS = new int[][] {
		{ -20, 41 }, { -10, 41 }, { 14, 41 },
		{ -20, 50 }, { -10, 50 }, { 14, 50 },
		{ -20, 59 }, { -10, 59 }, { 14, 59 }
	};

	private static boolean isSouthGirderX(int x) {
		return x == -20 || x == -10 || x == 0 || x == 14;
	}

	private static boolean isSouthGirderZ(int z) {
		return z == 41 || z == 50 || z == 59;
	}

	/** 南侧补给与起降平台外轮廓判定：对齐主基地 43 格宽度 (X ∈ [-23, +19])，Z ∈ [37, 63]，四角 5 格 45° 切角。 */
	private static boolean inSouthPlatform(int x, int z) {
		if(x < -23 || x > 19 || z < 37 || z > 63) return false;
		int dxL = x + 23;
		int dxR = 19 - x;
		int dzN = z - 37;
		int dzS = 63 - z;
		if(dxL + dzN < 5) return false;
		if(dxR + dzN < 5) return false;
		if(dxL + dzS < 5) return false;
		if(dxR + dzS < 5) return false;
		return true;
	}

	private static boolean isSouthPlatformEdge(int x, int z) {
		if(!inSouthPlatform(x, z)) return false;
		for(int dx = -1; dx <= 1; dx++) {
			for(int dz = -1; dz <= 1; dz++) {
				if(dx == 0 && dz == 0) continue;
				if(!inSouthPlatform(x + dx, z + dz)) return true;
			}
		}
		return false;
	}

	/** 在 (0, 66, 0) 周围建造完整的火星救援风格海上科考孤台（含高挑温室、小二层生活区与全连接钢脚手架梁）。 */
	public static void build(World world) {
		if(world == null || world.isRemote) return;

		boolean prevSpotlightFlag = Spotlight.disableOnGeneration;
		Spotlight.disableOnGeneration = false;
		try {
			clearAirEnvelope(world);
			buildCaissonLegsAndSubstructure(world);
			buildMainDeck(world);
			buildCentralHabitat(world);
			buildSecondFloorQuarters(world);
			buildEastUtilityWing(world);
			buildWestGreenhouseWing(world);
			buildSouthAirlock(world);
			buildNorthEngineeringDeck(world);
			buildSouthWorkDeckAndPier(world);
			buildSouthBridgeAndDepotPlatform(world);
			buildSouthSupplyWarehouse(world);
			buildSouthLandingPadAndTurretMounts(world);
			buildRoofDetailsAndAccess(world);
			installDoorsAndMachines(world);
			furnishAndStockLoot(world);
			// 预净化密封的南侧气闸过渡舱，避免开局首次走进气闸关门时因未联通洗涤机而被判成室外毒雾
			EuropaCleanRoomManager.SealResult airlock = EuropaCleanRoomManager.evaluateSealedVolumeFromPoint(world, 0, INSIDE_Y + 1, 10);
			if(airlock.sealed && airlock.cells != null && !airlock.cells.isEmpty()) {
				EuropaCleanRoomManager.preserveSealedZone(world, 0, INSIDE_Y + 1, 10, airlock.cells, 0.0F);
			}
		} finally {
			Spotlight.disableOnGeneration = prevSpotlightFlag;
		}
	}

	/** 43×53 平台外轮廓判定：西侧(种植侧)至 X=-23，东侧(储罐侧)至 X=+19(留 2 格通道)，南侧扩至 Z=+30，四角 5 格 45° 切角。 */
	private static boolean inPlatform(int x, int z) {
		if(x < -23 || x > 19 || z < -22 || z > 30) return false;
		if(x < 0 && z < 0) return (-x) + (-z) <= 40;
		if(x > 0 && z < 0) return x + (-z) <= 36;
		if(x < 0 && z > 0) return (-x) + z <= 48;
		if(x > 0 && z > 0) return x + z <= 44;
		return true;
	}

	/** 8 邻域外缘判定：在 45° 斜切角同时包含斜边与内角拐点，保证围栏正交连续拼接不断开。 */
	private static boolean isPlatformEdge(int x, int z) {
		if(!inPlatform(x, z)) return false;
		for(int dx = -1; dx <= 1; dx++) {
			for(int dz = -1; dz <= 1; dz++) {
				if(dx == 0 && dz == 0) continue;
				if(!inPlatform(x + dx, z + dz)) return true;
			}
		}
		return false;
	}

	private static void set(World w, int x, int y, int z, Block b, int meta) {
		if(b != null) {
			w.setBlock(x, y, z, b, meta, 2);
		}
	}

	private static void set(World w, int x, int y, int z, Block b) {
		set(w, x, y, z, b, 0);
	}

	private static void fill(World w, int x1, int y1, int z1, int x2, int y2, int z2, Block b, int meta) {
		for(int x = x1; x <= x2; x++) {
			for(int y = y1; y <= y2; y++) {
				for(int z = z1; z <= z2; z++) {
					set(w, x, y, z, b, meta);
				}
			}
		}
	}

	/** 清理海面以上至屋顶通讯塔高度的空间（含正南栈道与南侧补给起降平台）；清场前先清空并移除容器 TileEntity，防止物品喷落。 */
	private static void clearAirEnvelope(World w) {
		for(int x = -25; x <= 20; x++) {
			for(int z = -23; z <= 65; z++) {
				for(int y = DECK_Y - 1; y <= DECK_Y + 22; y++) {
					TileEntity te = w.getTileEntity(x, y, z);
					if(te != null) {
						if(te instanceof IInventory) {
							IInventory inv = (IInventory) te;
							int size = inv.getSizeInventory();
							for(int s = 0; s < size; s++) {
								inv.setInventorySlotContents(s, null);
							}
						}
						w.removeTileEntity(x, y, z);
					}
					w.setBlockToAir(x, y, z);
				}
			}
		}
	}

	/** 1. 海底 12 根 3×3 沉箱承重腿 + 水线防酸警示环 + 甲板下水平钢脚手架主梁 (Y = 海床..65)。 */
	private static void buildCaissonLegsAndSubstructure(World w) {
		Block pillar = ModBlocks.concrete_pillar != null ? ModBlocks.concrete_pillar : Blocks.stonebrick;
		Block steel = ModBlocks.deco_steel != null ? ModBlocks.deco_steel : Blocks.iron_block;
		Block conc = ModBlocks.concrete != null ? ModBlocks.concrete : Blocks.stone;
		Block ext = ModBlocks.concrete_colored_ext != null ? ModBlocks.concrete_colored_ext : conc;
		Block scaffold = ModBlocks.steel_scaffold != null ? ModBlocks.steel_scaffold : steel;
		Block acidSea = com.makentmgreatagain.init.ModBlocks.acid_nuclear_seawater;

		// 1) Y = 65 外圈承重混凝土裙边 + 水平钢脚手架 (BlockScaffold: meta=12 东西向, meta=4 南北向) 纵横主桁架
		int subY = DECK_Y - 1;
		for(int x = -23; x <= 19; x++) {
			for(int z = -22; z <= 30; z++) {
				if(!inPlatform(x, z)) continue;
				if(isPlatformEdge(x, z)) {
					set(w, x, subY, z, ext, EXT_MACHINE);
				} else {
					boolean onX = isGirderX(x);
					boolean onZ = isGirderZ(z);
					if(onX && onZ) {
						set(w, x, subY, z, ext, EXT_MACHINE);
					} else if(onX) {
						// 南北走向水平钢脚手架梁 (meta = 4)
						set(w, x, subY, z, scaffold, 4);
					} else if(onZ) {
						// 东西走向水平钢脚手架梁 (meta = 12)
						set(w, x, subY, z, scaffold, 12);
					}
				}
			}
		}

		// 2) 12 根 3×3 沉箱承重腿从海床直抵 Y = 65（再于 buildMainDeck 向上封顶至 Y = 66 完整承重盖）
		for(int i = 0; i < CAISSON_LEGS.length; i++) {
			int cx = CAISSON_LEGS[i][0];
			int cz = CAISSON_LEGS[i][1];
			for(int dx = -1; dx <= 1; dx++) {
				for(int dz = -1; dz <= 1; dz++) {
					int lx = cx + dx;
					int lz = cz + dz;
					if(!inPlatform(lx, lz)) continue;
					boolean corner = (dx != 0 && dz != 0);
					for(int y = DECK_Y - 1; y >= 5; y--) {
						Block cur = w.getBlock(lx, y, lz);
						boolean liquidOrAir = (cur == Blocks.air || cur == Blocks.water
								|| (acidSea != null && cur == acidSea));
						if(!liquidOrAir && y < DECK_Y - 3) {
							break;
						}
						if(y == DECK_Y - 1 || y == EuropaLostMode.SEA_LEVEL) {
							set(w, lx, y, lz, corner ? steel : ext, corner ? 0 : EXT_HAZARD);
						} else if(corner) {
							set(w, lx, y, lz, steel, 0);
						} else if(dx == 0 && dz == 0) {
							set(w, lx, y, lz, pillar, 0);
						} else {
							set(w, lx, y, lz, conc, 0);
						}
					}
				}
			}
		}
	}

	/** 2. 主甲板层 (Y = 66)：外缘连续护栏 + 沉箱实心顶盖/纵横实心梁(与下层脚手架无缝顶接) + 钢格栅开敞区 + 室内地坪。 */
	private static void buildMainDeck(World w) {
		Block col = ModBlocks.concrete_colored;
		Block ext = ModBlocks.concrete_colored_ext;
		Block steel = ModBlocks.deco_steel != null ? ModBlocks.deco_steel : Blocks.iron_block;
		Block grate = ModBlocks.steel_grate;
		Block fence = ModBlocks.fence_metal;
		Block cageLamp = ModBlocks.spotlight_incandescent;

		for(int x = -23; x <= 19; x++) {
			for(int z = -22; z <= 30; z++) {
				if(!inPlatform(x, z)) continue;
				if(isPlatformEdge(x, z)) {
					set(w, x, DECK_Y, z, ext, EXT_STRIPE);
					// 外围全圈连续工业金属护栏（正南连接栈道口与西缘下海采样栈桥开口处除外）
					boolean southBridgeOpening = (z >= 29 && x >= -2 && x <= 2);
					boolean westPierOpening = (x <= -22 && z >= 16 && z <= 22);
					if(!southBridgeOpening && !westPierOpening) {
						set(w, x, INSIDE_Y, z, fence, 0);
					}
				} else if(isGirderX(x) || isGirderZ(z)) {
					// 正对下层水平钢脚手架主梁的上方全部采用完整方块混凝土梁，杜绝非完整钢格栅与主梁悬空脱节
					set(w, x, DECK_Y, z, ext, EXT_MACHINE);
				} else {
					// 主梁划分出的开敞格间铺设齐平顶面钢格栅 (meta = 7)
					set(w, x, DECK_Y, z, grate, 7);
				}
			}
		}

		// 12 根 3×3 沉箱立柱顶部在 Y = 66 用完整工业钢板/混凝土盖板严密封顶（彻底消除立柱接钢格栅的空隙）
		for(int i = 0; i < CAISSON_LEGS.length; i++) {
			int cx = CAISSON_LEGS[i][0];
			int cz = CAISSON_LEGS[i][1];
			for(int dx = -1; dx <= 1; dx++) {
				for(int dz = -1; dz <= 1; dz++) {
					int lx = cx + dx;
					int lz = cz + dz;
					if(!inPlatform(lx, lz) || isPlatformEdge(lx, lz)) continue;
					boolean corner = (dx != 0 && dz != 0);
					set(w, lx, DECK_Y, lz, corner ? steel : ext, corner ? 0 : EXT_MACHINE);
				}
			}
		}

		// 建筑覆盖区域铺实体防滑浅灰/深灰混凝土底板
		fill(w, -16, FLOOR_Y, -10, 16, FLOOR_Y, 6, col, COL_LIGHT_GRAY);
		fill(w, -3, FLOOR_Y, 7, 3, FLOOR_Y, 13, col, COL_LIGHT_GRAY);

		// 西侧种植舱外扩作业甲板：铺设一段平整水泥作业台与两盏码头照明灯柱
		fill(w, -21, DECK_Y, -7, -18, DECK_Y, 3, col, COL_LIGHT_GRAY);
		for(int z = -7; z <= 3; z++) {
			set(w, -21, DECK_Y, z, ext, EXT_HAZARD);
		}
		int[][] westPosts = new int[][] { { -21, -8 }, { -21, 4 } };
		for(int[] p : westPosts) {
			set(w, p[0], INSIDE_Y, p[1], col, COL_GRAY);
			set(w, p[0], INSIDE_Y + 1, p[1], col, COL_ORANGE);
			set(w, p[0], INSIDE_Y + 2, p[1], cageLamp, 2);
		}
	}

	/** 3. 中央主栖息舱 (X ∈ [-9, +9], Z ∈ [-10, +6], Y = 67..73)：白橙航天涂装 + 铒玻璃观景窗与天窗。 */
	private static void buildCentralHabitat(World w) {
		Block col = ModBlocks.concrete_colored;
		Block ext = ModBlocks.concrete_colored_ext;
		Block conc = ModBlocks.concrete;
		Block glass = glassBlock();
		Block light = ModBlocks.spotlight_fluoro;

		// 室内深灰十字主通道纹路
		fill(w, -1, FLOOR_Y, -9, 1, FLOOR_Y, 5, col, COL_GRAY);
		fill(w, -8, FLOOR_Y, -3, 8, FLOOR_Y, -1, col, COL_GRAY);

		// 东南角第 3 期「正压空气洗涤机」预留区警示框 (X = 5..8, Z = 2..5)
		for(int x = 5; x <= 8; x++) {
			for(int z = 2; z <= 5; z++) {
				boolean border = (x == 5 || x == 8 || z == 2 || z == 5);
				set(w, x, FLOOR_Y, z, border ? ext : col, border ? EXT_HAZARD : COL_GRAY);
			}
		}

		// 西北角室内预留设备/工作区警示框 (X = -8..-4, Z = -9..-5，原补给堆已迁往南侧物资仓库)
		for(int x = -8; x <= -4; x++) {
			for(int z = -9; z <= -5; z++) {
				boolean border = (x == -8 || x == -4 || z == -9 || z == -5);
				set(w, x, FLOOR_Y, z, border ? ext : col, border ? EXT_HAZARD : COL_GRAY);
			}
		}

		// 外墙 Y = 67..71（经典火星救援：工业灰底座 + 洁白舱壁 + 橙色识别腰线 + 灰顶檐）
		for(int x = -9; x <= 9; x++) {
			for(int z = -10; z <= 6; z++) {
				boolean onX = (x == -9 || x == 9);
				boolean onZ = (z == -10 || z == 6);
				if(!onX && !onZ) continue;
				boolean rib = (onX && onZ) || (onZ && (Math.abs(x) == 4 || Math.abs(x) == 9))
						|| (onX && (z == -10 || z == -6 || z == 2 || z == 6));

				for(int y = INSIDE_Y; y <= INSIDE_Y + 4; y++) {
					int relY = y - INSIDE_Y;
					if(rib) {
						set(w, x, y, z, relY == 0 ? ext : col, relY == 0 ? EXT_MACHINE : COL_GRAY);
					} else if(relY == 0) {
						set(w, x, y, z, ext, EXT_STRIPE);
					} else if(relY == 2) {
						set(w, x, y, z, col, COL_ORANGE);
					} else if(relY == 4) {
						set(w, x, y, z, col, COL_GRAY);
					} else {
						set(w, x, y, z, col, COL_WHITE);
					}
				}
			}
		}

		// 北墙与南墙铒玻璃全景观察窗 (Y = 68..70)
		for(int y = INSIDE_Y + 1; y <= INSIDE_Y + 3; y++) {
			for(int x = -7; x <= -5; x++) {
				set(w, x, y, -10, glass, 0);
				set(w, x, y, 6, glass, 0);
			}
			for(int x = 5; x <= 7; x++) {
				set(w, x, y, -10, glass, 0);
				set(w, x, y, 6, glass, 0);
			}
			// 北墙中段五格观景窗
			for(int x = -2; x <= 2; x++) {
				set(w, x, y, -10, glass, 0);
			}
		}

		// 东西隔断墙顶部的正压通风百叶（钢格栅 Y=70, Z=-2..-1），使主舱正压空气洗涤机同时为西侧温室与东侧储罐室供气保压
		Block ventGrate = ModBlocks.steel_grate != null ? ModBlocks.steel_grate : Blocks.air;
		set(w, -9, INSIDE_Y + 3, -2, ventGrate, 0);
		set(w, -9, INSIDE_Y + 3, -1, ventGrate, 0);
		set(w,  9, INSIDE_Y + 3, -2, ventGrate, 0);
		set(w,  9, INSIDE_Y + 3, -1, ventGrate, 0);

		// 屋顶阶梯穹顶 (Y = 72 外圈收边 + Y = 73 主屋面；天窗北移至 Z = -5..-3，给南半部小二层留出完整楼板)
		int roofLow = INSIDE_Y + 5;  // Y = 72
		int roofHigh = INSIDE_Y + 6; // Y = 73
		for(int x = -9; x <= 9; x++) {
			for(int z = -10; z <= 6; z++) {
				boolean rim = (x == -9 || x == 9 || z == -10 || z == 6);
				boolean innerRim = (x == -8 || x == 8 || z == -9 || z == 5);
				if(rim) {
					set(w, x, roofLow, z, col, COL_GRAY);
				} else if(innerRim) {
					set(w, x, roofLow, z, conc, 0);
					set(w, x, roofHigh, z, col, COL_WHITE);
				} else {
					boolean skylight = (x >= -2 && x <= 2 && z >= -5 && z <= -3);
					set(w, x, roofHigh, z, skylight ? glass : col, skylight ? 0 : COL_WHITE);
				}
			}
		}

		// 1 层天花板荧光灯带 (北半部贴于 Y = 72，南半部待 buildSecondFloorQuarters 在 Y = 71 吸顶补装)
		int lampY = roofHigh - 1;
		int[] lampXs = new int[] { -6, -3, 3, 6 };
		for(int lx : lampXs) {
			set(w, lx, lampY, -7, light, 0);
			set(w, lx, lampY, -2, light, 0);
		}
		set(w, 6, lampY, 3, light, 0);
	}

	/**
	 * 3b. 小二层「生活起居舱」(X ∈ [-9, +5], Z ∈ [-1, +6], 楼板 Y = 72, 室内 Y = 73..76, 屋顶 Y = 77)：
	 * <ul>
	 *   <li>从一楼西南内墙 (Z = +5, X = -7..-2) 经 6 级混凝土阶梯直接步入二层起居室；</li>
	 *   <li>摆放双床、书架、生活储物柜与观景终端，西窗直接俯瞰挑高 8 格的温室树冠，南北窗眺望酸海与天线塔。</li>
	 * </ul>
	 */
	private static void buildSecondFloorQuarters(World w) {
		Block col = ModBlocks.concrete_colored;
		Block ext = ModBlocks.concrete_colored_ext;
		Block glass = glassBlock();
		Block light = ModBlocks.spotlight_fluoro;
		Block fence = ModBlocks.fence_metal;
		Block stairs = ModBlocks.concrete_smooth_stairs != null ? ModBlocks.concrete_smooth_stairs : Blocks.stone_brick_stairs;

		int floor2 = INSIDE_Y + 5; // Y = 72
		int room2Y = floor2 + 1;   // Y = 73
		int roof2  = room2Y + 4;   // Y = 77

		// 1) 清理二层空间并铺平 Y = 72 楼板
		fill(w, -9, room2Y, -1, 5, roof2, 6, Blocks.air, 0);
		fill(w, -9, floor2, -1, 5, floor2, 6, col, COL_LIGHT_GRAY);
		// 二层楼板下挂两盏 1 层荧光灯 (Y = 71)，保证一楼南侧同样明亮
		set(w, -3, floor2 - 1, 2, light, 0);
		set(w,  2, floor2 - 1, 2, light, 0);

		// 2) 二层外墙 (X = -9, +5; Z = -1, +6; Y = 73..76) 延续白橙灰火星救援涂装
		for(int x = -9; x <= 5; x++) {
			for(int z = -1; z <= 6; z++) {
				boolean onX = (x == -9 || x == 5);
				boolean onZ = (z == -1 || z == 6);
				if(!onX && !onZ) continue;
				boolean corner = (onX && onZ) || (onZ && (x == -3 || x == 5));
				for(int y = room2Y; y <= room2Y + 3; y++) {
					int rel = y - room2Y;
					if(corner) {
						set(w, x, y, z, rel == 0 ? ext : col, rel == 0 ? EXT_MACHINE : COL_GRAY);
					} else if(rel == 0) {
						set(w, x, y, z, ext, EXT_STRIPE);
					} else if(rel == 1) {
						set(w, x, y, z, col, COL_ORANGE);
					} else if(rel == 3) {
						set(w, x, y, z, col, COL_GRAY);
					} else {
						set(w, x, y, z, col, COL_WHITE);
					}
				}
			}
		}

		// 3) 二层三面铒玻璃全景窗
		// 西墙窗 (X = -9, Z = 0..3, Y = 73..74)：严格位于温室屋顶 Y=75 下方，直望挑高温室内部，不切半截窗
		for(int z = 0; z <= 3; z++) {
			set(w, -9, room2Y,     z, glass, 0);
			set(w, -9, room2Y + 1, z, glass, 0);
		}
		// 南墙窗 (Z = 6, X = -7..-4 与 X = -1..3, Y = 74..75)：眺望南甲板与酸海
		for(int x = -7; x <= -4; x++) {
			set(w, x, room2Y + 1, 6, glass, 0);
			set(w, x, room2Y + 2, 6, glass, 0);
		}
		for(int x = -1; x <= 3; x++) {
			set(w, x, room2Y + 1, 6, glass, 0);
			set(w, x, room2Y + 2, 6, glass, 0);
		}
		// 北墙窗 (Z = -1, X = -7..-4 与 X = 0..3, Y = 74..75)：眺望屋顶天线与北工程甲板
		for(int x = -7; x <= -4; x++) {
			set(w, x, room2Y + 1, -1, glass, 0);
			set(w, x, room2Y + 2, -1, glass, 0);
		}
		for(int x = 0; x <= 3; x++) {
			set(w, x, room2Y + 1, -1, glass, 0);
			set(w, x, room2Y + 2, -1, glass, 0);
		}
		// 东墙小观景窗 (X = 5, Z = 1..3, Y = 74..75)
		for(int z = 1; z <= 3; z++) {
			set(w, 5, room2Y + 1, z, glass, 0);
			set(w, 5, room2Y + 2, z, glass, 0);
		}

		// 4) 二层屋顶 (Y = 77) + 3×3 铒玻璃天窗 + 荧光灯
		for(int x = -9; x <= 5; x++) {
			for(int z = -1; z <= 6; z++) {
				boolean rim = (x == -9 || x == 5 || z == -1 || z == 6);
				boolean skylight = (x >= -3 && x <= -1 && z >= 1 && z <= 3);
				set(w, x, roof2, z, skylight ? glass : col, skylight ? 0 : (rim ? COL_GRAY : COL_WHITE));
			}
		}
		set(w, -6, roof2 - 1, 2, light, 0);
		set(w,  2, roof2 - 1, 2, light, 0);
		set(w, -2, roof2 - 1, 4, light, 0);

		// 5) 两排回旋 L 形楼梯：
		//    第 1 排沿西墙 X = -8 自北向南爬升 3 级 (-8,67,2)->(-8,68,3)->(-8,69,4) 至转角平台 (-8,69,5)；
		//    第 2 排沿南墙 Z = 5 自西向东拐弯爬升 3 级 (-7,70,5)->(-6,71,5)->(-5,72,5) 步入二层 (-4,73,5)
		//    先清空整个 L 形楼梯井净空（含楼板开口）
		fill(w, -8, INSIDE_Y,     2, -8, roof2 - 1, 5, Blocks.air, 0);
		fill(w, -7, INSIDE_Y + 3, 5, -5, roof2 - 1, 5, Blocks.air, 0);
		//    转角承重柱与转角平台 (-8, 69, 5)
		set(w, -8, INSIDE_Y,     5, col, COL_GRAY);
		set(w, -8, INSIDE_Y + 1, 5, col, COL_GRAY);
		set(w, -8, INSIDE_Y + 2, 5, col, COL_LIGHT_GRAY);

		// 第 1 排：面向北、高侧在南，向南上楼 (meta = 2)
		set(w, -8, INSIDE_Y,     2, stairs, 2);
		set(w, -8, INSIDE_Y + 1, 3, stairs, 2);
		set(w, -8, INSIDE_Y + 2, 4, stairs, 2);
		// 楼板开口保留北段 (-8, 72, 2)，切开 (-8, 72, 3..5) 与 (-7..-5, 72, 5)
		set(w, -8, floor2, 2, col, COL_LIGHT_GRAY);

		// 第 2 排：面向西、高侧在东，向东上楼 (meta = 0)
		set(w, -7, INSIDE_Y + 3, 5, stairs, 0);
		set(w, -6, INSIDE_Y + 4, 5, stairs, 0);
		set(w, -5, INSIDE_Y + 5, 5, stairs, 0);

		// 二层 L 形楼梯井安全护栏 (Y = 73)
		set(w, -7, room2Y, 3, fence, 0);
		set(w, -7, room2Y, 4, fence, 0);
		set(w, -6, room2Y, 4, fence, 0);
		set(w, -5, room2Y, 4, fence, 0);
	}

	/** 4. 东翼「水电与 256k 淡水储罐公用舱」(X ∈ [+9, +16], Z ∈ [-9, +4], 顶盖 Y = 71)。 */
	private static void buildEastUtilityWing(World w) {
		Block col = ModBlocks.concrete_colored;
		Block ext = ModBlocks.concrete_colored_ext;
		Block glass = glassBlock();
		Block light = ModBlocks.spotlight_fluoro;

		// 储罐底座防滑灰砖区
		fill(w, 12, FLOOR_Y, -4, 14, FLOOR_Y, 0, ext, EXT_MACHINE);

		// 外墙 (X = 16, Z = -9, Z = +4；西侧共用主舱 X = 9 墙体)
		for(int x = 10; x <= 16; x++) {
			for(int z = -9; z <= 4; z++) {
				boolean onWall = (x == 16 || z == -9 || z == 4);
				if(!onWall) continue;
				boolean corner = (x == 16 && (z == -9 || z == 4));
				for(int y = INSIDE_Y; y <= INSIDE_Y + 3; y++) {
					int relY = y - INSIDE_Y;
					if(corner) {
						set(w, x, y, z, col, COL_GRAY);
					} else if(relY == 0) {
						set(w, x, y, z, ext, EXT_STRIPE);
					} else if(relY == 2) {
						set(w, x, y, z, col, COL_ORANGE);
					} else {
						set(w, x, y, z, col, COL_WHITE);
					}
				}
			}
		}

		// 东墙铒玻璃检修观察窗 (Y = 68..69, Z = -5..+1)
		for(int y = INSIDE_Y + 1; y <= INSIDE_Y + 2; y++) {
			for(int z = -5; z <= 1; z++) {
				if(z == -2) continue; // 中间留一根结构肋柱
				set(w, 16, y, z, glass, 0);
			}
		}

		// 东翼屋顶 (Y = 71，内净高 4 格足够容纳 3 格高的 256k 大储罐)
		int roofY = INSIDE_Y + 4; // Y = 71
		for(int x = 10; x <= 16; x++) {
			for(int z = -9; z <= 4; z++) {
				boolean rim = (x == 16 || z == -9 || z == 4);
				set(w, x, roofY, z, col, rim ? COL_GRAY : COL_WHITE);
			}
		}

		// 室内荧光照明灯 (Y = 70)
		set(w, 11, roofY - 1, -6, light, 0);
		set(w, 11, roofY - 1,  1, light, 0);
		set(w, 15, roofY - 1, -6, light, 0);
		set(w, 15, roofY - 1,  1, light, 0);
	}

	/** 5. 西翼「挑高 8 格密闭生态温室舱」(X ∈ [-16, -9], Z ∈ [-9, +4], 顶盖 Y = 75)：确保橡树可自由生长。 */
	private static void buildWestGreenhouseWing(World w) {
		Block col = ModBlocks.concrete_colored;
		Block ext = ModBlocks.concrete_colored_ext;
		Block glass = glassBlock();
		Block light = ModBlocks.spotlight_fluoro;

		int roofY = INSIDE_Y + 8; // Y = 75（室内净高 Y = 67..74 共 8 格，橡树生长完全不受限）

		// 温室铒玻璃挑高外墙与白灰航天骨架 (Y = 67..74)：去除中间横梁，玻璃上下 6 格完全连成整片
		for(int x = -16; x <= -10; x++) {
			for(int z = -9; z <= 4; z++) {
				boolean onWall = (x == -16 || z == -9 || z == 4);
				if(!onWall) continue;
				boolean frame = (x == -16 && (z == -9 || z == -5 || z == 0 || z == 4))
						|| ((z == -9 || z == 4) && (x == -13 || x == -16));
				for(int y = INSIDE_Y; y <= roofY - 1; y++) {
					int relY = y - INSIDE_Y;
					if(relY == 0) {
						set(w, x, y, z, ext, EXT_STRIPE);
					} else if(relY == 7 || frame) {
						set(w, x, y, z, col, relY == 7 ? COL_GRAY : COL_WHITE);
					} else {
						set(w, x, y, z, glass, 0);
					}
				}
			}
		}

		// 补齐温室东侧与主舱屋顶之间的实心过渡墙 (X = -9, Y = 72..74, Z = -9..-2)，不再隔玻璃看到实心混凝土侧面
		for(int z = -9; z <= -2; z++) {
			for(int y = INSIDE_Y + 5; y <= roofY - 1; y++) {
				set(w, -9, y, z, col, (y == roofY - 1) ? COL_GRAY : COL_WHITE);
			}
		}

		// 温室顶盖 (Y = 75：大面积铒玻璃采光顶 + 混凝土纵梁)
		for(int x = -16; x <= -9; x++) {
			for(int z = -9; z <= 4; z++) {
				if(x == -9 && z >= -1) continue; // 南段紧贴二层西墙，不覆盖二层墙体
				boolean rim = (x == -16 || x == -9 || z == -9 || z == 4 || z == -2);
				set(w, x, roofY, z, rim ? col : glass, rim ? COL_WHITE : 0);
			}
		}

		// 顶部补光灯 (Y = 74，避开东北角树苗正上方 X=-12..-10, Z=-8..-6)
		set(w, -14, roofY - 1, -6, light, 0);
		set(w, -14, roofY - 1,  1, light, 0);
		set(w, -11, roofY - 1,  1, light, 0);

		// 平地两列种植区 (全部与地面 FLOOR_Y = 66 平高，零凸起围栏)：
		//   - 西列 X = -15，东列 X = -13，中间 X = -14 为平地湿润水渠（下方 Y = 65 垫实心混凝土防漏水）
		//   - 北边缘 8 格 (Z = -8..-5 × 2 列) 湿润耕地：种植 HBM 大麻 (plant_flower meta = WEED)
		//   - 中段 10 格 (Z = -4..0 × 2 列) 湿润耕地：西列种小麦，东列种土豆
		//   - 南边缘另一边 (Z = +1..+3 × 2 列) 草方块：种植原版向日葵 (double_plant)
		int weedMeta = com.hbm.blocks.generic.BlockNTMFlower.EnumFlowerType.WEED.ordinal();
		for(int z = -8; z <= 3; z++) {
			// 整片耕地与中央水渠下方 Y = 65 全铺实心混凝土气密衬底，防止水体渗透且保证温室底部严格气密
			set(w, -15, FLOOR_Y - 1, z, col, COL_GRAY);
			set(w, -14, FLOOR_Y - 1, z, col, COL_GRAY);
			set(w, -13, FLOOR_Y - 1, z, col, COL_GRAY);
			set(w, -14, FLOOR_Y,     z, Blocks.water, 0);

			if(z <= -5) {
				// 北边缘 8 格湿润土地 -> HBM 大麻
				set(w, -15, FLOOR_Y, z, Blocks.farmland, 7);
				set(w, -13, FLOOR_Y, z, Blocks.farmland, 7);
				if(ModBlocks.plant_flower != null) {
					set(w, -15, INSIDE_Y, z, ModBlocks.plant_flower, weedMeta);
					set(w, -13, INSIDE_Y, z, ModBlocks.plant_flower, weedMeta);
				}
			} else if(z <= 0) {
				// 中段湿润土地 -> 一边小麦，一边土豆
				set(w, -15, FLOOR_Y, z, Blocks.farmland, 7);
				set(w, -13, FLOOR_Y, z, Blocks.farmland, 7);
				int stage = (Math.abs(z) % 2 == 0) ? 4 : 3;
				set(w, -15, INSIDE_Y, z, Blocks.wheat, stage);
				set(w, -13, INSIDE_Y, z, Blocks.potatoes, stage);
			} else {
				// 南边缘另一边 -> 向日葵 (双格植物：下半 meta=0，上半 meta=8)
				set(w, -15, FLOOR_Y, z, Blocks.grass, 0);
				set(w, -13, FLOOR_Y, z, Blocks.grass, 0);
				set(w, -15, INSIDE_Y,     z, Blocks.double_plant, 0);
				set(w, -15, INSIDE_Y + 1, z, Blocks.double_plant, 8);
				set(w, -13, INSIDE_Y,     z, Blocks.double_plant, 0);
				set(w, -13, INSIDE_Y + 1, z, Blocks.double_plant, 8);
			}
		}

		// 东北角平地树苗格 (X = -11, Z = -7，与地面平高，上方净空 8 格供橡树生长)
		set(w, -11, FLOOR_Y, -7, Blocks.dirt, 0);
		set(w, -11, INSIDE_Y, -7, Blocks.sapling, 0);
	}

	/** 6. 南侧「双道气闸过渡舱」(X ∈ [-3, +3], Z ∈ [+6, +13], 顶盖 Y = 70)：复刻火星基地经典气闸。 */
	private static void buildSouthAirlock(World w) {
		Block col = ModBlocks.concrete_colored;
		Block ext = ModBlocks.concrete_colored_ext;
		Block glass = glassBlock();
		Block cageLamp = ModBlocks.spotlight_incandescent;

		// 地板：中间深灰通道，两侧警示条
		for(int z = 7; z <= 12; z++) {
			set(w, 0, FLOOR_Y, z, col, COL_GRAY);
			set(w, -2, FLOOR_Y, z, ext, EXT_HAZARD);
			set(w,  2, FLOOR_Y, z, ext, EXT_HAZARD);
		}

		// 气闸墙体 (X = ±3, Z = 7..13, 南封墙 Z = 13)
		for(int x = -3; x <= 3; x++) {
			for(int z = 7; z <= 13; z++) {
				boolean onWall = (Math.abs(x) == 3 || z == 13);
				if(!onWall) continue;
				for(int y = INSIDE_Y; y <= INSIDE_Y + 2; y++) {
					int relY = y - INSIDE_Y;
					if(relY == 0) {
						set(w, x, y, z, ext, EXT_STRIPE);
					} else if(relY == 1 && Math.abs(x) == 3 && (z == 8 || z == 10)) {
						set(w, x, y, z, glass, 0);
					} else if(relY == 1 && z == 13 && Math.abs(x) == 2) {
						set(w, x, y, z, col, COL_ORANGE);
					} else {
						set(w, x, y, z, col, COL_WHITE);
					}
				}
			}
		}

		// 气闸顶盖 (Y = 70)
		int roofY = INSIDE_Y + 3; // Y = 70
		for(int x = -3; x <= 3; x++) {
			for(int z = 7; z <= 13; z++) {
				boolean rim = (Math.abs(x) == 3 || z == 13);
				set(w, x, roofY, z, col, rim ? COL_GRAY : COL_WHITE);
			}
		}

		// 气闸暖色工业笼灯 (Y = 69 吸顶)
		set(w, 0, roofY - 1, 8, cageLamp, 0);
		set(w, 0, roofY - 1, 11, cageLamp, 0);
	}

	/** 7. 北侧「露天工程扩展甲板」(Z ∈ [-21, -11])：预留平整工业地基，供前期机器与第 2 期中和槽使用。 */
	private static void buildNorthEngineeringDeck(World w) {
		Block smooth = ModBlocks.concrete_smooth;
		Block ext = ModBlocks.concrete_colored_ext;
		Block col = ModBlocks.concrete_colored;
		Block cageLamp = ModBlocks.spotlight_incandescent;

		// 中央 19×8 平整工业水泥机位 (X = -9..9, Z = -19..-12)
		for(int x = -9; x <= 9; x++) {
			for(int z = -19; z <= -12; z++) {
				boolean border = (x == -9 || x == 9 || z == -19 || z == -12);
				set(w, x, DECK_Y, z, border ? ext : smooth, border ? EXT_HAZARD : 0);
			}
		}

		// 4 根低矮甲板灯柱 + 工业笼灯
		int[][] posts = new int[][] { { -10, -19 }, { 10, -19 }, { -10, -12 }, { 10, -12 } };
		for(int[] p : posts) {
			set(w, p[0], INSIDE_Y, p[1], col, COL_GRAY);
			set(w, p[0], INSIDE_Y + 1, p[1], col, COL_ORANGE);
			set(w, p[0], INSIDE_Y + 2, p[1], cageLamp, 2); // 朝上安装
		}
	}

	/** 8. 南侧「露天作业前甲板 + 正南贯通主道 + 西缘下沉式下海采样栈桥」(Z ∈ [+14, +30])。 */
	private static void buildSouthWorkDeckAndPier(World w) {
		Block col = ModBlocks.concrete_colored;
		Block ext = ModBlocks.concrete_colored_ext;
		Block stairs = ModBlocks.concrete_smooth_stairs != null ? ModBlocks.concrete_smooth_stairs : Blocks.stone_brick_stairs;
		Block fence = ModBlocks.fence_metal;
		Block cageLamp = ModBlocks.spotlight_incandescent;

		// 气闸出口向正南笔直贯通至连接栈道的混凝土主道 (X = -2..2, Z = 14..30)
		fill(w, -2, DECK_Y, 14, 2, DECK_Y, 30, col, COL_GRAY);
		for(int z = 14; z <= 30; z++) {
			set(w, -3, DECK_Y, z, ext, EXT_HAZARD);
			set(w,  3, DECK_Y, z, ext, EXT_HAZARD);
		}

		// 东西两侧宽敞作业平板（供前期放冲压机/高炉/第 2 期中和沉降槽与堆料）
		fill(w, -16, DECK_Y, 15, -6, DECK_Y, 24, col, COL_LIGHT_GRAY);
		fill(w,   6, DECK_Y, 15, 15, DECK_Y, 24, col, COL_LIGHT_GRAY);

		// 连接西侧作业平板与西缘采样栈桥的短通道 (X = -19..-17, Z = 16..22)
		fill(w, -19, DECK_Y, 17, -17, DECK_Y, 21, col, COL_GRAY);
		for(int x = -19; x <= -17; x++) {
			set(w, x, DECK_Y, 16, ext, EXT_HAZARD);
			set(w, x, DECK_Y, 22, ext, EXT_HAZARD);
		}

		// 下沉式下海采样栈桥（改道至南甲板西缘 X = -23..-20, Z = 16..22，降到 Y = 65 紧贴西侧开阔酸海，亦便停靠气垫船）
		for(int x = -23; x <= -20; x++) {
			for(int z = 16; z <= 22; z++) {
				w.setBlockToAir(x, INSIDE_Y, z);
				w.setBlockToAir(x, DECK_Y, z);
				if(x == -20 && z >= 17 && z <= 21) {
					// 楼梯高侧在东(+X)、低侧在西(-X)，向东上楼 / 向西下海 (meta = 0)
					set(w, x, DECK_Y, z, stairs, 0);
					set(w, x, DECK_Y - 1, z, ext, EXT_MACHINE);
				} else {
					boolean rim = (z == 16 || z == 22 || x == -23);
					set(w, x, DECK_Y - 1, z, rim ? ext : col, rim ? EXT_HAZARD : COL_GRAY);
				}
			}
		}
		// 栈桥南北护栏与码头指示灯（正西 X = -23 保持敞开，低头即可安全用铅陶罐舀酸海水或下水气垫船）
		for(int x = -22; x <= -20; x++) {
			set(w, x, DECK_Y, 16, fence, 0);
			set(w, x, DECK_Y, 22, fence, 0);
		}
		set(w, -23, DECK_Y, 16, col, COL_ORANGE);
		set(w, -23, INSIDE_Y, 16, cageLamp, 2);
		set(w, -23, DECK_Y, 22, col, COL_ORANGE);
		set(w, -23, INSIDE_Y, 22, cageLamp, 2);
	}

	/** 8b. 正南跨海连接栈道 (Z ∈ [31, 36]) 与南侧「补给仓库 & 空投起降平台」(X ∈ [-23, +19], Z ∈ [37, 63]) 基桩与主甲板。 */
	private static void buildSouthBridgeAndDepotPlatform(World w) {
		Block pillar = ModBlocks.concrete_pillar != null ? ModBlocks.concrete_pillar : Blocks.stonebrick;
		Block steel = ModBlocks.deco_steel != null ? ModBlocks.deco_steel : Blocks.iron_block;
		Block conc = ModBlocks.concrete != null ? ModBlocks.concrete : Blocks.stone;
		Block col = ModBlocks.concrete_colored;
		Block ext = ModBlocks.concrete_colored_ext != null ? ModBlocks.concrete_colored_ext : conc;
		Block scaffold = ModBlocks.steel_scaffold != null ? ModBlocks.steel_scaffold : steel;
		Block grate = ModBlocks.steel_grate;
		Block fence = ModBlocks.fence_metal;
		Block cageLamp = ModBlocks.spotlight_incandescent;
		Block acidSea = com.makentmgreatagain.init.ModBlocks.acid_nuclear_seawater;

		int subY = DECK_Y - 1;

		// ---- 1) 正南跨海连接栈道 (X ∈ [-3, +3], Z ∈ [31, 36]) ----
		for(int z = 31; z <= 36; z++) {
			// Y = 65 桥下承重梁
			set(w, -3, subY, z, ext, EXT_MACHINE);
			set(w,  3, subY, z, ext, EXT_MACHINE);
			set(w,  0, subY, z, scaffold, 4); // 南北向钢脚手架主梁
			if(z == 33 || z == 34) {
				for(int x = -2; x <= 2; x++) {
					if(x != 0) set(w, x, subY, z, scaffold, 12); // 东西横撑
				}
			}
			// Y = 66 桥面
			for(int x = -2; x <= 2; x++) {
				set(w, x, DECK_Y, z, col, COL_GRAY);
			}
			set(w, -3, DECK_Y, z, ext, EXT_HAZARD);
			set(w,  3, DECK_Y, z, ext, EXT_HAZARD);
			// Y = 67 护栏（两端灯柱位由下方覆写）
			set(w, -3, INSIDE_Y, z, fence, 0);
			set(w,  3, INSIDE_Y, z, fence, 0);
		}
		// 栈道中段水下桥墩 (X = ±3, Z = 33..34 直抵海床)
		int[][] bridgePiers = new int[][] { { -3, 33 }, { -3, 34 }, { 3, 33 }, { 3, 34 } };
		for(int[] bp : bridgePiers) {
			for(int y = DECK_Y - 1; y >= 5; y--) {
				Block cur = w.getBlock(bp[0], y, bp[1]);
				boolean liquidOrAir = (cur == Blocks.air || cur == Blocks.water
						|| (acidSea != null && cur == acidSea));
				if(!liquidOrAir && y < DECK_Y - 3) break;
				if(y == DECK_Y - 1 || y == EuropaLostMode.SEA_LEVEL) {
					set(w, bp[0], y, bp[1], ext, EXT_HAZARD);
				} else {
					set(w, bp[0], y, bp[1], steel, 0);
				}
			}
		}
		// 栈道两端 4 盏工业照明灯柱
		int[][] bridgePosts = new int[][] { { -3, 31 }, { 3, 31 }, { -3, 36 }, { 3, 36 } };
		for(int[] p : bridgePosts) {
			set(w, p[0], INSIDE_Y,     p[1], col, COL_GRAY);
			set(w, p[0], INSIDE_Y + 1, p[1], col, COL_ORANGE);
			set(w, p[0], INSIDE_Y + 2, p[1], cageLamp, 2);
		}

		// ---- 2) 南侧平台 Y = 65 外圈承重裙边与钢脚手架桁架 ----
		for(int x = -23; x <= 19; x++) {
			for(int z = 37; z <= 63; z++) {
				if(!inSouthPlatform(x, z)) continue;
				if(isSouthPlatformEdge(x, z)) {
					set(w, x, subY, z, ext, EXT_MACHINE);
				} else {
					boolean onX = isSouthGirderX(x);
					boolean onZ = isSouthGirderZ(z);
					if(onX && onZ) {
						set(w, x, subY, z, ext, EXT_MACHINE);
					} else if(onX) {
						set(w, x, subY, z, scaffold, 4);
					} else if(onZ) {
						set(w, x, subY, z, scaffold, 12);
					}
				}
			}
		}

		// ---- 3) 9 根 3×3 深海沉箱立柱直抵海床 ----
		for(int i = 0; i < SOUTH_CAISSON_LEGS.length; i++) {
			int cx = SOUTH_CAISSON_LEGS[i][0];
			int cz = SOUTH_CAISSON_LEGS[i][1];
			for(int dx = -1; dx <= 1; dx++) {
				for(int dz = -1; dz <= 1; dz++) {
					int lx = cx + dx;
					int lz = cz + dz;
					if(!inSouthPlatform(lx, lz)) continue;
					boolean corner = (dx != 0 && dz != 0);
					for(int y = DECK_Y - 1; y >= 5; y--) {
						Block cur = w.getBlock(lx, y, lz);
						boolean liquidOrAir = (cur == Blocks.air || cur == Blocks.water
								|| (acidSea != null && cur == acidSea));
						if(!liquidOrAir && y < DECK_Y - 3) break;
						if(y == DECK_Y - 1 || y == EuropaLostMode.SEA_LEVEL) {
							set(w, lx, y, lz, corner ? steel : ext, corner ? 0 : EXT_HAZARD);
						} else if(corner) {
							set(w, lx, y, lz, steel, 0);
						} else if(dx == 0 && dz == 0) {
							set(w, lx, y, lz, pillar, 0);
						} else {
							set(w, lx, y, lz, conc, 0);
						}
					}
				}
			}
		}

		// ---- 4) 南侧平台 Y = 66 主甲板 + 外围连续护栏 + 沉箱顶盖 ----
		for(int x = -23; x <= 19; x++) {
			for(int z = 37; z <= 63; z++) {
				if(!inSouthPlatform(x, z)) continue;
				if(isSouthPlatformEdge(x, z)) {
					set(w, x, DECK_Y, z, ext, EXT_STRIPE);
					boolean bridgeEntry = (z <= 38 && x >= -2 && x <= 2);
					if(!bridgeEntry) {
						set(w, x, INSIDE_Y, z, fence, 0);
					}
				} else if(isSouthGirderX(x) || isSouthGirderZ(z)) {
					set(w, x, DECK_Y, z, ext, EXT_MACHINE);
				} else {
					set(w, x, DECK_Y, z, grate, 7);
				}
			}
		}
		for(int i = 0; i < SOUTH_CAISSON_LEGS.length; i++) {
			int cx = SOUTH_CAISSON_LEGS[i][0];
			int cz = SOUTH_CAISSON_LEGS[i][1];
			for(int dx = -1; dx <= 1; dx++) {
				for(int dz = -1; dz <= 1; dz++) {
					int lx = cx + dx;
					int lz = cz + dz;
					if(!inSouthPlatform(lx, lz) || isSouthPlatformEdge(lx, lz)) continue;
					boolean corner = (dx != 0 && dz != 0);
					set(w, lx, DECK_Y, lz, corner ? steel : ext, corner ? 0 : EXT_MACHINE);
				}
			}
		}

		// ---- 5) 中央装卸主通道与北侧分流缓冲坪 ----
		// 栈道上岛北侧分流通道 (X = -3..+3, Z = 37..41) 与中央装卸大道 (X = -3..0, Z = 42..59)
		fill(w, -2, DECK_Y, 37, 2, DECK_Y, 41, col, COL_GRAY);
		set(w, -3, DECK_Y, 37, ext, EXT_HAZARD);
		set(w,  3, DECK_Y, 37, ext, EXT_HAZARD);
		for(int z = 38; z <= 41; z++) {
			set(w, -3, DECK_Y, z, ext, EXT_HAZARD);
			set(w,  3, DECK_Y, z, ext, EXT_HAZARD);
		}
		// 中央南北货运道（夹在西侧仓库 X=-4 与东侧着陆坪 X=+1 之间）
		fill(w, -3, DECK_Y, 42, 0, DECK_Y, 59, col, COL_GRAY);
		// 仓库大门口装卸警示区 (X = -3..0, Z = 48..51)
		for(int x = -3; x <= 0; x++) {
			set(w, x, DECK_Y, 48, ext, EXT_HAZARD);
			set(w, x, DECK_Y, 51, ext, EXT_HAZARD);
		}
	}

	/**
	 * 8c. 南侧平台西翼「挑高单层气密物资仓库」(X ∈ [-21, -4], Z ∈ [42, 58], 内净高 Y = 67..71, 屋顶 Y = 72..73)。
	 * <p>延续主基地白/橙/工业灰航天涂装与全封闭气密壳体，但<strong>不预装空气洗涤机</strong>（东北内角预留警示机位）。</p>
	 */
	private static void buildSouthSupplyWarehouse(World w) {
		Block col = ModBlocks.concrete_colored;
		Block ext = ModBlocks.concrete_colored_ext;
		Block conc = ModBlocks.concrete;
		Block glass = glassBlock();
		Block light = ModBlocks.spotlight_fluoro;
		Block cageLamp = ModBlocks.spotlight_incandescent;
		Block scaffold = ModBlocks.steel_scaffold != null ? ModBlocks.steel_scaffold : ModBlocks.deco_steel;

		// 1) 室内全实心气密地坪 (Y = 66)
		fill(w, -21, FLOOR_Y, 42, -4, FLOOR_Y, 58, col, COL_LIGHT_GRAY);
		// 中央东西装卸通道纹路 (Z = 49..50, X = -19..-4)
		fill(w, -19, FLOOR_Y, 49, -4, FLOOR_Y, 50, col, COL_GRAY);

		// 东北内角 5×5「矿渣/散料堆放区」警示框 (X = -9..-5, Z = 43..47，用于堆放最高 3 层的 HBM 矿渣块)
		for(int x = -9; x <= -5; x++) {
			for(int z = 43; z <= 47; z++) {
				boolean border = (x == -9 || x == -5 || z == 43 || z == 47);
				set(w, x, FLOOR_Y, z, border ? ext : col, border ? EXT_HAZARD : COL_GRAY);
			}
		}

		// 西北/西南双板条箱托盘区警示边框
		for(int x = -20; x <= -14; x++) {
			for(int z = 43; z <= 47; z++) {
				boolean border = (x == -14 || z == 47);
				if(border) set(w, x, FLOOR_Y, z, ext, EXT_HAZARD);
			}
		}
		for(int x = -20; x <= -16; x++) {
			for(int z = 53; z <= 57; z++) {
				boolean border = (x == -16 || z == 53);
				if(border) set(w, x, FLOOR_Y, z, ext, EXT_HAZARD);
			}
		}

		// 2) 外墙 Y = 67..71（工业灰基座 + 洁白舱壁 + 橙色识别腰线 + 灰顶檐 + 周期结构肋柱）
		for(int x = -21; x <= -4; x++) {
			for(int z = 42; z <= 58; z++) {
				boolean onX = (x == -21 || x == -4);
				boolean onZ = (z == 42 || z == 58);
				if(!onX && !onZ) continue;
				boolean rib = (onX && onZ)
						|| (onZ && (x == -17 || x == -12 || x == -8))
						|| (onX && (z == 47 || z == 52));
				for(int y = INSIDE_Y; y <= INSIDE_Y + 4; y++) {
					int relY = y - INSIDE_Y;
					if(rib) {
						set(w, x, y, z, relY == 0 ? ext : col, relY == 0 ? EXT_MACHINE : COL_GRAY);
					} else if(relY == 0) {
						set(w, x, y, z, ext, EXT_STRIPE);
					} else if(relY == 2) {
						set(w, x, y, z, col, COL_ORANGE);
					} else if(relY == 4) {
						set(w, x, y, z, col, COL_GRAY);
					} else {
						set(w, x, y, z, col, COL_WHITE);
					}
				}
			}
		}

		// 3) 铒玻璃高窗（Y = 69..70，保持气密且采光充沛，避开堆箱区底部与结构肋柱）
		for(int y = INSIDE_Y + 2; y <= INSIDE_Y + 3; y++) {
			// 北墙与南墙高窗
			for(int x = -19; x <= -18; x++) {
				set(w, x, y, 42, glass, 0);
				set(w, x, y, 58, glass, 0);
			}
			for(int x = -15; x <= -14; x++) {
				set(w, x, y, 42, glass, 0);
				set(w, x, y, 58, glass, 0);
			}
			for(int x = -11; x <= -9; x++) {
				set(w, x, y, 42, glass, 0);
				set(w, x, y, 58, glass, 0);
			}
			// 西墙高窗
			for(int z = 44; z <= 46; z++) set(w, -21, y, z, glass, 0);
			for(int z = 48; z <= 51; z++) set(w, -21, y, z, glass, 0);
			for(int z = 53; z <= 56; z++) set(w, -21, y, z, glass, 0);
			// 东墙（滑门两侧观察窗，门洞 Z = 49..50 上方保持实心）
			for(int z = 44; z <= 46; z++) set(w, -4, y, z, glass, 0);
			for(int z = 53; z <= 56; z++) set(w, -4, y, z, glass, 0);
		}

		// 4) 阶梯屋顶 (Y = 72 外圈收边 + Y = 73 主屋面与两条铒玻璃采光天窗带)
		int roofLow = INSIDE_Y + 5;  // Y = 72
		int roofHigh = INSIDE_Y + 6; // Y = 73
		for(int x = -21; x <= -4; x++) {
			for(int z = 42; z <= 58; z++) {
				boolean rim = (x == -21 || x == -4 || z == 42 || z == 58);
				boolean innerRim = (x == -20 || x == -5 || z == 43 || z == 57);
				if(rim) {
					set(w, x, roofLow, z, col, COL_GRAY);
				} else if(innerRim) {
					set(w, x, roofLow, z, conc, 0);
					set(w, x, roofHigh, z, col, COL_WHITE);
				} else {
					boolean skylight = (x >= -17 && x <= -8) && ((z >= 46 && z <= 47) || (z >= 53 && z <= 54));
					set(w, x, roofHigh, z, skylight ? glass : col, skylight ? 0 : COL_WHITE);
				}
			}
		}

		// 5) 室内工业钢脚手架托盘分区立柱（贴顶承重感，不阻挡过道）
		int[][] rackPosts = new int[][] { { -14, 43 }, { -14, 47 }, { -16, 53 }, { -16, 57 } };
		for(int[] rp : rackPosts) {
			for(int y = INSIDE_Y; y <= roofLow; y++) {
				set(w, rp[0], y, rp[1], scaffold, 0);
			}
		}

		// 6) 室内荧光灯带 (Y = 72 吸顶) + 屋顶四角低矮航空警示灯
		int[] wLampXs = new int[] { -18, -12, -7 };
		for(int lx : wLampXs) {
			set(w, lx, roofLow, 45, light, 0);
			set(w, lx, roofLow, 50, light, 0);
			set(w, lx, roofLow, 55, light, 0);
		}
		int[][] roofBeacons = new int[][] { { -20, 43 }, { -5, 43 }, { -20, 57 }, { -5, 57 } };
		for(int[] rb : roofBeacons) {
			set(w, rb[0], roofHigh + 1, rb[1], col, COL_ORANGE);
			set(w, rb[0], roofHigh + 2, rb[1], cageLamp, 2);
		}
	}

	/**
	 * 8d. 南侧平台东翼「17×17 露天着陆/空投坪」(X ∈ [1, 17], Z ∈ [42, 58]) 与 3 座外角预留空炮塔基座。
	 */
	private static void buildSouthLandingPadAndTurretMounts(World w) {
		Block smooth = ModBlocks.concrete_smooth != null ? ModBlocks.concrete_smooth : ModBlocks.concrete;
		Block col = ModBlocks.concrete_colored;
		Block ext = ModBlocks.concrete_colored_ext;
		Block cageLamp = ModBlocks.spotlight_incandescent;

		// 1) 17×17 平滑混凝土净空着陆坪（中心 (9, 66, 50)，头顶零遮挡）
		for(int x = 1; x <= 17; x++) {
			for(int z = 42; z <= 58; z++) {
				boolean border = (x == 1 || x == 17 || z == 42 || z == 58);
				boolean westApproach = (x == 1 && z >= 49 && z <= 51);
				if(westApproach) {
					set(w, x, DECK_Y, z, col, COL_GRAY);
				} else if(border) {
					set(w, x, DECK_Y, z, ext, EXT_HAZARD);
					set(w, x, DECK_Y - 1, z, ext, EXT_MACHINE);
				} else {
					set(w, x, DECK_Y, z, smooth, 0);
				}
			}
		}

		// 2) 中央高辨识度橙白着陆标线（中心 (9, 66, 50) H 字与十字靶标）
		//    H 左右竖杠 (X = 6, 12; Z = 46..54) + 中间横杠 (X = 7..11; Z = 50) + 中心橙色靶点
		for(int z = 46; z <= 54; z++) {
			set(w, 6,  DECK_Y, z, col, COL_WHITE);
			set(w, 12, DECK_Y, z, col, COL_WHITE);
		}
		for(int x = 7; x <= 11; x++) {
			set(w, x, DECK_Y, 50, col, COL_WHITE);
		}
		set(w, 9, DECK_Y, 50, col, COL_ORANGE);
		//    四角 3 格 L 形定位角标
		int[][] cornerSigns = new int[][] {
			{ 4, 45 }, { 5, 45 }, { 4, 46 },
			{ 14, 45 }, { 13, 45 }, { 14, 46 },
			{ 4, 55 }, { 5, 55 }, { 4, 54 },
			{ 14, 55 }, { 13, 55 }, { 14, 54 }
		};
		for(int[] cs : cornerSigns) {
			set(w, cs[0], DECK_Y, cs[1], col, COL_ORANGE);
		}

		// 2b) 着陆坪正中心预装可移动「轨道投放信标」(9, 67, 50)，绑定高空降落伞补给落点
		if(com.makentmgreatagain.init.ModBlocks.orbital_drop_beacon != null) {
			set(w, 9, INSIDE_Y, 50, com.makentmgreatagain.init.ModBlocks.orbital_drop_beacon, 0);
			EuropaSupplyDropManager.setBeacon(w, 9, INSIDE_Y, 50);
		}

		// 3) 着陆坪外侧低矮航空导引灯柱（严禁侵入 17×17 着陆净空；NW 角让出跨海栈道入口不立柱）
		int[][] padBeacons = new int[][] { { 17, 41 }, { 1, 59 }, { 17, 59 } };
		for(int[] pb : padBeacons) {
			set(w, pb[0], INSIDE_Y,     pb[1], col, COL_GRAY);
			set(w, pb[0], INSIDE_Y + 1, pb[1], col, COL_ORANGE);
			set(w, pb[0], INSIDE_Y + 2, pb[1], cageLamp, 2);
		}

		// 4) 平台外缘 3 座 2×2 抬高混凝土空炮塔基座（兼容 1×1 布朗哨兵炮塔与 2×2 麦克斯韦炮塔）
		int[][] turretMounts = new int[][] {
			{ 12, 39 }, // 停机坪东北外侧
			{ 12, 60 }, // 停机坪东南外侧
			{ -15, 60 } // 物资仓库西南外侧
		};
		for(int[] tm : turretMounts) {
			int tx = tm[0], tz = tm[1];
			// 基座下方与周边地坪补实
			for(int dx = 0; dx <= 1; dx++) {
				for(int dz = 0; dz <= 1; dz++) {
					set(w, tx + dx, DECK_Y,   tz + dz, ext, EXT_HAZARD);
					set(w, tx + dx, INSIDE_Y, tz + dz, ext, EXT_MACHINE);
				}
			}
		}
	}

	/** 9. 屋顶 HBM 标准钢架通讯天线塔（零浮空结构：桁架底座 + 连续钢构主塔 + 内嵌双卫星接收盘 + 天线针顶）。 */
	private static void buildRoofDetailsAndAccess(World w) {
		Block col = ModBlocks.concrete_colored;
		Block ext = ModBlocks.concrete_colored_ext;
		Block ladder = ModBlocks.ladder_steel != null ? ModBlocks.ladder_steel : Blocks.ladder;
		Block sat = ModBlocks.pole_satellite_receiver;
		Block poleTop = ModBlocks.pole_top;
		Block cageLamp = ModBlocks.spotlight_incandescent;
		Block scaffold = ModBlocks.steel_scaffold != null ? ModBlocks.steel_scaffold : ModBlocks.deco_steel;
		Block poles = ModBlocks.steel_poles != null ? ModBlocks.steel_poles : scaffold;

		int roofTop = INSIDE_Y + 6; // Y = 73
		int ax = 0, az = -7;

		// 1) 3×3 混凝土设备基座 + 十字形钢架裙脚支撑 (Y = 74)
		fill(w, ax - 1, roofTop, az - 1, ax + 1, roofTop, az + 1, ext, EXT_MACHINE);
		set(w, ax,     roofTop + 1, az,     scaffold, 0);
		set(w, ax - 1, roofTop + 1, az,     scaffold, 0);
		set(w, ax + 1, roofTop + 1, az,     scaffold, 0);
		set(w, ax,     roofTop + 1, az - 1, scaffold, 0);
		set(w, ax,     roofTop + 1, az + 1, scaffold, 0);

		// 2) 下段加粗钢架塔身 (Y = 75..76)
		set(w, ax, roofTop + 2, az, scaffold, 0);
		set(w, ax, roofTop + 3, az, scaffold, 0);

		// 3) 中上段 HBM 原生钢构天线塔柱 (steel_poles) + 同轴直连双卫星接收盘 + 原生天线避雷针顶 (pole_top)
		//    所有组件同轴堆叠，严丝合缝、无任何浮空铁丝网或突兀方块
		set(w, ax, roofTop + 4, az, poles, 0);
		set(w, ax, roofTop + 5, az, poles, 0);
		set(w, ax, roofTop + 6, az, sat != null ? sat : poles, sat != null ? 3 : 0); // 面向南接收盘
		set(w, ax, roofTop + 7, az, poles, 0);
		set(w, ax, roofTop + 8, az, poles, 0);
		set(w, ax, roofTop + 9, az, sat != null ? sat : poles, sat != null ? 2 : 0); // 面向北接收盘
		set(w, ax, roofTop + 10, az, poles, 0);
		set(w, ax, roofTop + 11, az, poleTop != null ? poleTop : poles, 0);

		// 塔基东/西侧两盏低矮航标警示笼灯（贴实底座，不浮空）
		set(w, ax - 1, roofTop + 2, az, cageLamp, 2);
		set(w, ax + 1, roofTop + 2, az, cageLamp, 2);

		// 屋顶四角航空警示灯（北屋面两角 + 二层屋面南侧两角，避开与二层墙体重叠）
		int[][] northCorners = new int[][] { { -8, -9 }, { 8, -9 } };
		for(int[] c : northCorners) {
			set(w, c[0], roofTop + 1, c[1], col, COL_ORANGE);
			set(w, c[0], roofTop + 2, c[1], cageLamp, 2);
		}
		int roof2Top = INSIDE_Y + 10; // Y = 77
		int[][] upperCorners = new int[][] { { -8, 5 }, { 4, 5 } };
		for(int[] c : upperCorners) {
			set(w, c[0], roof2Top + 1, c[1], col, COL_ORANGE);
			set(w, c[0], roof2Top + 2, c[1], cageLamp, 2);
		}

		// 北墙外侧检修钢梯 (X = -4, Z = -11, 面向北 meta = 2，从甲板 Y=67 爬至屋檐 Y=72)
		for(int y = INSIDE_Y; y <= INSIDE_Y + 5; y++) {
			set(w, -4, y, -11, ladder, 2);
		}
	}

	/** 10. 安装 HBM 多方块电动气密门与 256,000 mB 淡水主储罐。 */
	private static void installDoorsAndMachines(World w) {
		// 1) 南侧双道气闸门：HBM 气密滑门 (sliding_seal_door, 1×2)
		placeDummyableDoor(w, 0, INSIDE_Y, 6, ModBlocks.sliding_seal_door, ForgeDirection.SOUTH);
		placeDummyableDoor(w, 0, INSIDE_Y, 13, ModBlocks.sliding_seal_door, ForgeDirection.SOUTH);

		// 2) 主舱通往东翼(储罐舱)与西翼(生态温室)的双宽电动滑门 (qe_sliding_door, 2×2, Z = -2..-1)
		placeDummyableDoor(w,  9, INSIDE_Y, -2, ModBlocks.qe_sliding_door, ForgeDirection.EAST);
		placeDummyableDoor(w, -9, INSIDE_Y, -2, ModBlocks.qe_sliding_door, ForgeDirection.EAST);
		// 2b) 南侧物资仓库东侧双宽电动气密滑门 (X = -4, Z = 49..50，朝东面向装卸大道与着陆坪)
		placeDummyableDoor(w, -4, INSIDE_Y, 49, ModBlocks.qe_sliding_door, ForgeDirection.EAST);

		// 3) 东翼贮藏室双大罐并排（面向西，中间留 1 格通道 Z=-2）：北罐满载淡水 (WATER)，南罐满载液氧 (LOX) 且内放氧气转轮
		if(ModBlocks.machine_fluidtank instanceof MachineFluidTank) {
			MachineFluidTank tankBlock = (MachineFluidTank) ModBlocks.machine_fluidtank;
			placeFullFluidTank(w, tankBlock, 13, INSIDE_Y, -5, ForgeDirection.WEST, Fluids.WATER, null);
			placeFullFluidTank(w, tankBlock, 13, INSIDE_Y,  1, ForgeDirection.WEST, Fluids.OXYGEN, createPreferredOxyPinwheel());
		}

		// 4) 主舱东南角警示机位 (X = 6..7, Y = 67..69, Z = 3..4)：预装 1 台满电且带 8,000 mB 淡水的「正压空气洗涤机」
		if(com.makentmgreatagain.init.ModBlocks.positive_air_scrubber instanceof BlockPositiveAirScrubber) {
			BlockPositiveAirScrubber scrubberBlock =
					(BlockPositiveAirScrubber) com.makentmgreatagain.init.ModBlocks.positive_air_scrubber;
			int sx = 6, sy = INSIDE_Y, sz = 3;
			fill(w, sx, sy, sz, sx + 1, sy + 2, sz + 1, Blocks.air, 0);
			scrubberBlock.placeInWorld(w, sx, sy, sz, ForgeDirection.NORTH);
			TileEntity ste = w.getTileEntity(sx, sy, sz);
			if(ste instanceof TileEntityPositiveAirScrubber) {
				TileEntityPositiveAirScrubber sc = (TileEntityPositiveAirScrubber) ste;
				sc.power = TileEntityPositiveAirScrubber.MAX_POWER;
				sc.tank.setTankType(Fluids.WATER);
				sc.tank.setFill(8_000);
				sc.hazeLevel = 0.0F; // 初始密闭孤台开局已完成空气净化
				sc.markDirty();
			}
		}

		// 5) 洗涤机西侧紧贴南墙 (X = 2..3, Y = 67..68, Z = 4..5)：放置 HBM 电池座 + 72% 电量钠离子电池，并拉电缆直连洗涤机
		if(ModBlocks.machine_battery_socket instanceof MachineBatterySocket) {
			MachineBatterySocket socketBlock = (MachineBatterySocket) ModBlocks.machine_battery_socket;
			int bx = 2, by = INSIDE_Y, bz = 4;
			ForgeDirection bDir = ForgeDirection.NORTH; // 占据 X=2..3, Y=67..68, Z=4..5，接口朝北正对大厅
			fill(w, bx, by, bz, bx + 1, by + 1, bz + 1, Blocks.air, 0);

			BlockDummyable.safeRem = true;
			w.setBlock(bx, by, bz, socketBlock, bDir.ordinal() + BlockDummyable.offset, 3);
			MultiblockHandlerXR.fillSpace(w, bx, by, bz, socketBlock.getDimensions(), socketBlock, bDir);
			socketBlock.makeExtra(w, bx + 1, by, bz);
			socketBlock.makeExtra(w, bx,     by, bz + 1);
			socketBlock.makeExtra(w, bx + 1, by, bz + 1);
			BlockDummyable.safeRem = false;

			TileEntity bte = w.getTileEntity(bx, by, bz);
			if(bte instanceof TileEntityBatterySocket && ModItems.battery_pack instanceof ItemBatteryPack) {
				TileEntityBatterySocket socket = (TileEntityBatterySocket) bte;
				ItemBatteryPack packItem = (ItemBatteryPack) ModItems.battery_pack;
				ItemBatteryPack.EnumBatteryPack sodium = ItemBatteryPack.EnumBatteryPack.BATTERY_SODIUM;
				ItemStack sodiumStack = new ItemStack(packItem, 1, sodium.ordinal());
				long charge72 = Math.round(sodium.capacity * 0.72D);
				packItem.setCharge(sodiumStack, charge72);
				socket.setInventorySlotContents(0, sodiumStack);
				socket.redLow = (short) TileEntityBatteryBase.mode_buffer; // 双向充放电，开局即自动向洗涤机供电
				socket.markDirty();
			}

			// 用 HBM 电缆直连电池座东端口 (3, 67, 4) 与正压空气洗涤机西端口 (6, 67, 4)
			if(ModBlocks.red_cable != null) {
				set(w, 4, INSIDE_Y, 4, ModBlocks.red_cable, 0);
				set(w, 5, INSIDE_Y, 4, ModBlocks.red_cable, 0);
			}
		}

		// 6) 一楼南侧西半区 (核心 -5, 67, 3，占据 X=-6..-4, Y=67..70, Z=2..4)：预装 1 台 HBM 液化机，不接线
		if(ModBlocks.machine_liquefactor instanceof MachineLiquefactor) {
			MachineLiquefactor liqBlock = (MachineLiquefactor) ModBlocks.machine_liquefactor;
			int lx = -5, ly = INSIDE_Y, lz = 3;
			ForgeDirection lDir = ForgeDirection.NORTH;
			int[] rot = MultiblockHandlerXR.rotate(liqBlock.getDimensions(), lDir);
			fill(w, lx - rot[4], ly - rot[1], lz - rot[2], lx + rot[5], ly + rot[0], lz + rot[3], Blocks.air, 0);

			BlockDummyable.safeRem = true;
			w.setBlock(lx, ly, lz, liqBlock, lDir.ordinal() + BlockDummyable.offset, 3);
			MultiblockHandlerXR.fillSpace(w, lx, ly, lz, liqBlock.getDimensions(), liqBlock, lDir);
			int[][] lPorts = liqBlock.getAllPorts(lDir);
			for(int[] p : lPorts) {
				liqBlock.makeExtra(w, lx + p[0], ly + p[1], lz + p[2]);
			}
			BlockDummyable.safeRem = false;
		}
	}

	private static void placeFullFluidTank(World w, MachineFluidTank tankBlock,
			int tx, int ty, int tz, ForgeDirection dir, com.hbm.inventory.fluid.FluidType fluidType, ItemStack slot2Item) {
		int[] rot = MultiblockHandlerXR.rotate(tankBlock.getDimensions(), dir);
		fill(w, tx - rot[4], ty - rot[1], tz - rot[2], tx + rot[5], ty + rot[0], tz + rot[3], Blocks.air, 0);

		BlockDummyable.safeRem = true;
		w.setBlock(tx, ty, tz, tankBlock, dir.ordinal() + BlockDummyable.offset, 3);
		MultiblockHandlerXR.fillSpace(w, tx, ty, tz, tankBlock.getDimensions(), tankBlock, dir);
		int[][] ports = tankBlock.getAllPorts(dir);
		for(int[] p : ports) {
			tankBlock.makeExtra(w, tx + p[0], ty + p[1], tz + p[2]);
		}
		BlockDummyable.safeRem = false;

		TileEntity te = w.getTileEntity(tx, ty, tz);
		if(te instanceof TileEntityMachineFluidTank) {
			TileEntityMachineFluidTank ft = (TileEntityMachineFluidTank) te;
			ft.tank.setTankType(fluidType);
			ft.tank.setFill(ft.tank.getMaxFill());
			if(slot2Item != null) {
				// 槽位 2 = 储罐 GUI 左上第 2 格（流体输入/无限转轮槽）
				ft.setInventorySlotContents(2, slot2Item);
			}
			ft.markDirty();
		}
	}

	/** 优先返回航天版原生氧气转轮 (hbm:item.oxy_pinwheel)，基础 HBM 环境回退为本附属氧气转轮。 */
	private static ItemStack createPreferredOxyPinwheel() {
		Item nativePinwheel = GameRegistry.findItem("hbm", "item.oxy_pinwheel");
		if(nativePinwheel == null) {
			nativePinwheel = GameRegistry.findItem("hbm", "oxy_pinwheel");
		}
		if(nativePinwheel != null) {
			return new ItemStack(nativePinwheel, 1, 0);
		}
		if(com.makentmgreatagain.init.ModItems.oxy_pinwheel != null) {
			return new ItemStack(com.makentmgreatagain.init.ModItems.oxy_pinwheel, 1, 0);
		}
		return null;
	}

	private static void placeDummyableDoor(World w, int cx, int cy, int cz, Block doorBlock, ForgeDirection dir) {
		if(!(doorBlock instanceof BlockDummyable)) return;
		BlockDummyable dummy = (BlockDummyable) doorBlock;
		int[] rot = MultiblockHandlerXR.rotate(dummy.getDimensions(), dir);
		for(int x = cx - rot[4]; x <= cx + rot[5]; x++) {
			for(int y = cy - rot[1]; y <= cy + rot[0]; y++) {
				for(int z = cz - rot[2]; z <= cz + rot[3]; z++) {
					w.setBlockToAir(x, y, z);
				}
			}
		}
		BlockDummyable.safeRem = true;
		w.setBlock(cx, cy, cz, dummy, dir.ordinal() + BlockDummyable.offset, 3);
		MultiblockHandlerXR.fillSpace(w, cx, cy, cz, dummy.getDimensions(), dummy, dir);
		BlockDummyable.safeRem = false;
	}

	private static String loc(String key) {
		return MakeNTMGreatAgain.proxy != null ? MakeNTMGreatAgain.proxy.localize(key) : key;
	}

	/** 11. 室内家具、基础工台、标牌与开局补给箱（不含水桶，给残血低级防化服与起步火种）。 */
	private static void furnishAndStockLoot(World w) {
		Block col = ModBlocks.concrete_colored;
		Block crateIron = ModBlocks.crate_iron != null ? ModBlocks.crate_iron : Blocks.chest;
		Block crateSteel = ModBlocks.crate_steel != null ? ModBlocks.crate_steel : Blocks.chest;

		// ---- A. 小二层「生活起居舱」(Y = 73)：双床、书架、办公桌、生活物品储物柜 ----
		int y2 = INSIDE_Y + 6; // Y = 73
		// 双床（东侧起居区，脚朝南 Z=1 meta=2，头朝北 Z=0 meta=10）
		set(w, 0, y2, 1, Blocks.bed, 2);
		set(w, 0, y2, 0, Blocks.bed, 10);
		set(w, 2, y2, 1, Blocks.bed, 2);
		set(w, 2, y2, 0, Blocks.bed, 10);
		// 书架与床头柜
		set(w, 4, y2, 0, Blocks.bookshelf, 0);
		set(w, 4, y2 + 1, 0, Blocks.bookshelf, 0);
		set(w, 4, y2, 1, Blocks.bookshelf, 0);
		set(w, 4, y2, 3, crateIron, 0);
		fillCrate(w, 4, y2, 3, new ItemStack[] {
			new ItemStack(ModItems.canned_conserve, 12, 0),
			new ItemStack(ModItems.radaway, 4),
			new ItemStack(Items.book, 6),
			new ItemStack(Items.paper, 16),
			new ItemStack(Blocks.torch, 16)
		});
		// 二层西窗观景桌 + 电脑终端 (面向东 meta=12)
		set(w, -8, y2, 0, col, COL_GRAY);
		set(w, -8, y2, 1, col, COL_GRAY);
		if(ModBlocks.deco_computer != null) set(w, -8, y2 + 1, 0, ModBlocks.deco_computer, 12);

		// ---- A2. 一楼北窗中段基础生存铁箱与终端区 (X = -2..-1, Z = -9) ----
		//   （原一楼补给板条箱堆与防御炮塔军械箱已全部迁至南侧物资仓库，一楼西北角腾空为室内预留机位）
		// 铁箱 #1 (-2, 67, -9)：生存与探测物资（上方摆放电脑终端）
		set(w, -2, INSIDE_Y, -9, crateIron, 0);
		if(ModBlocks.deco_computer != null) set(w, -2, INSIDE_Y + 1, -9, ModBlocks.deco_computer, 4);
		fillCrate(w, -2, INSIDE_Y, -9, new ItemStack[] {
			new ItemStack(ModItems.geiger_counter, 1),
			new ItemStack(ModItems.radaway, 4),
			new ItemStack(ModItems.canned_conserve, 12, 0),
			new ItemStack(Items.iron_pickaxe, 1),
			new ItemStack(Items.iron_shovel, 1),
			ModItems.crowbar != null ? new ItemStack(ModItems.crowbar, 1) : null,
			new ItemStack(Blocks.torch, 16)
		});
		// 铁箱 #2 (-1, 67, -9)：空储物铁箱
		set(w, -1, INSIDE_Y, -9, crateIron, 0);

		// ---- B. 主舱东北科研与加工区：工作台、双熔炉、铁砧、护甲台、终端 ----
		set(w, 4, INSIDE_Y, -9, col, COL_GRAY);
		set(w, 5, INSIDE_Y, -9, col, COL_GRAY);
		// deco_computer: (rot << 2) | style -> rot=1(meta=4) 面向南(+Z)正对室内
		if(ModBlocks.deco_computer != null) set(w, 4, INSIDE_Y + 1, -9, ModBlocks.deco_computer, 4);
		// deco_crt: style*4 + i -> style=2(点亮屏幕) + i=2(面向南+Z) = meta 10
		if(ModBlocks.deco_crt != null)      set(w, 5, INSIDE_Y + 1, -9, ModBlocks.deco_crt, 10);
		set(w, 6, INSIDE_Y, -9, Blocks.crafting_table, 0);
		// 原版熔炉 onBlockAdded 会根据邻接墙覆盖 meta，必须随后显式写回 meta=3(面向南)
		set(w, 7, INSIDE_Y, -9, Blocks.furnace, 3);
		w.setBlockMetadataWithNotify(7, INSIDE_Y, -9, 3, 2);
		set(w, 8, INSIDE_Y, -9, Blocks.furnace, 3);
		w.setBlockMetadataWithNotify(8, INSIDE_Y, -9, 3, 2);
		if(ModBlocks.anvil_iron != null)          set(w, 8, INSIDE_Y, -7, ModBlocks.anvil_iron, 4);
		if(ModBlocks.machine_armor_table != null) set(w, 8, INSIDE_Y, -6, ModBlocks.machine_armor_table, 0);

		// ---- D. 东翼(储罐公用舱)物资箱与空钢桶 ----
		// 1) 合并后的单个钢箱 (13, 67, -8)：合并原工业起步物资 + 6 个空耐酸铅陶罐
		set(w, 13, INSIDE_Y, -8, crateSteel, 0);
		fillCrate(w, 13, INSIDE_Y, -8, new ItemStack[] {
			new ItemStack(Items.iron_ingot, 24),
			new ItemStack(ModItems.ingot_copper, 24),
			new ItemStack(ModItems.ingot_lead, 24),
			new ItemStack(Items.brick, 32),
			new ItemStack(Blocks.glass, 16),
			new ItemStack(Blocks.clay, 32),
			new ItemStack(Items.coal, 32, 1), // 木炭
			new ItemStack(Blocks.log, 24, 0),
			new ItemStack(Items.paper, 16),
			com.makentmgreatagain.init.ModItems.acid_carboy != null
					? new ItemStack(com.makentmgreatagain.init.ModItems.acid_carboy, 6, ItemAcidCarboy.META_EMPTY)
					: null,
			com.makentmgreatagain.init.ModBlocks.machine_selective_intake != null
					? new ItemStack(com.makentmgreatagain.init.ModBlocks.machine_selective_intake, 1)
					: (ModBlocks.machine_intake != null ? new ItemStack(ModBlocks.machine_intake, 1) : null),
			ModBlocks.machine_drain != null ? new ItemStack(ModBlocks.machine_drain, 1) : null,
			ModBlocks.fluid_duct_neo != null ? new ItemStack(ModBlocks.fluid_duct_neo, 16) : null
		});

		// 2) 西北角落堆放 4 个全空钢桶 (11,67,-8)、(10,67,-7)、(10,67,-8) 及其上方的 (10,68,-8)
		if(ModBlocks.barrel_steel != null) {
			set(w, 11, INSIDE_Y,     -8, ModBlocks.barrel_steel, 0);
			set(w, 10, INSIDE_Y,     -7, ModBlocks.barrel_steel, 0);
			set(w, 10, INSIDE_Y,     -8, ModBlocks.barrel_steel, 0);
			set(w, 10, INSIDE_Y + 1, -8, ModBlocks.barrel_steel, 0);
		}

		// ---- E. 西翼(生态温室)农资补给箱（含 4 棵丛林树苗用于前期压树脂生橡胶） ----
		set(w, -11, INSIDE_Y, 2, crateIron, 0);
		fillCrate(w, -11, INSIDE_Y, 2, new ItemStack[] {
			new ItemStack(Blocks.dirt, 16),
			new ItemStack(Items.potato, 16),
			new ItemStack(Items.wheat_seeds, 12),
			new ItemStack(Blocks.sapling, 4, 0),
			new ItemStack(Blocks.sapling, 4, 3), // 丛林树苗 ×4（生橡胶起步）
			new ItemStack(Items.dye, 8, 15), // 骨粉
			new ItemStack(Items.stone_hoe, 1)
		});

		// ---- F. 南侧气闸装备柜：4 套满电 M1TTY 环境套装（每套预装满氧 PLSS）+ 1 备用 PLSS + 5 枚耐酸防腐覆层插件 + 2 空陶罐 + 1 气象探测预警仪 ----
		set(w, 2, INSIDE_Y, 9, crateIron, 0);
		ItemStack[] gearItems = new ItemStack[25];
		int gi = 0;
		for(int setIdx = 0; setIdx < 4; setIdx++) {
			ItemStack helmet = makeChargedArmor(ModItems.envsuit_helmet);
			ItemStack plate  = makeChargedArmor(ModItems.envsuit_plate);
			ItemStack legs   = makeChargedArmor(ModItems.envsuit_legs);
			ItemStack boots  = makeChargedArmor(ModItems.envsuit_boots);
			ItemStack plss = ItemEuropaPLSS.createPreferredPlssStack(ItemEuropaPLSS.MAX_OXYGEN);
			if(plss != null) {
				if(plate != null && com.hbm.handler.ArmorModHandler.isApplicable(plate, plss)) {
					com.hbm.handler.ArmorModHandler.applyMod(plate, plss);
				} else if(helmet != null && com.hbm.handler.ArmorModHandler.isApplicable(helmet, plss)) {
					com.hbm.handler.ArmorModHandler.applyMod(helmet, plss);
				}
			}
			gearItems[gi++] = helmet;
			gearItems[gi++] = plate;
			gearItems[gi++] = legs;
			gearItems[gi++] = boots;
		}
		gearItems[gi++] = ItemEuropaPLSS.createPreferredPlssStack(ItemEuropaPLSS.MAX_OXYGEN);
		for(int mIdx = 0; mIdx < 5; mIdx++) {
			gearItems[gi++] = ItemAcidProofMod.createFull();
		}
		gearItems[gi++] = com.makentmgreatagain.init.ModItems.acid_carboy != null
				? new ItemStack(com.makentmgreatagain.init.ModItems.acid_carboy, 2, ItemAcidCarboy.META_EMPTY)
				: null;
		gearItems[gi++] = com.makentmgreatagain.init.ModItems.storm_barometer != null
				? new ItemStack(com.makentmgreatagain.init.ModItems.storm_barometer, 1)
				: null;
		gearItems[gi++] = com.makentmgreatagain.init.ModItems.atmosphere_detector != null
				? new ItemStack(com.makentmgreatagain.init.ModItems.atmosphere_detector, 1)
				: null;
		fillCrate(w, 2, INSIDE_Y, 9, gearItems);

		// ---- G. 舱内警示与功能标牌（随建图时的游戏语言自动生成中文或英文） ----
		// 1) 主舱东南角第 3 期正压洗涤机预留位 (贴东墙 X=8, 面向西 meta=4)
		placeWallSign(w, 8, INSIDE_Y + 1, 3, 4,
				loc("mnga.europa.sign.scrubber.1"),
				loc("mnga.europa.sign.scrubber.2"),
				loc("mnga.europa.sign.scrubber.3"),
				loc("mnga.europa.sign.scrubber.4"));
		// 2) 东翼淡水储罐标识牌 (贴北墙 X=12, Z=-8 面向南 meta=3)
		placeWallSign(w, 12, INSIDE_Y + 1, -8, 3,
				loc("mnga.europa.sign.tank.1"),
				loc("mnga.europa.sign.tank.2"),
				loc("mnga.europa.sign.tank.3"),
				loc("mnga.europa.sign.tank.4"));
		// 3) 气闸西墙警示牌 (贴 X=-2 面向东 meta=5)
		placeWallSign(w, -2, INSIDE_Y + 1, 9, 5,
				loc("mnga.europa.sign.warn.1"),
				loc("mnga.europa.sign.warn.2"),
				loc("mnga.europa.sign.warn.3"),
				loc("mnga.europa.sign.warn.4"));
		placeWallSign(w, -2, INSIDE_Y + 1, 11, 5,
				loc("mnga.europa.sign.airlock.1"),
				loc("mnga.europa.sign.airlock.2"),
				loc("mnga.europa.sign.airlock.3"),
				loc("mnga.europa.sign.airlock.4"));

		// ---- H. 南侧物资仓库全套补给、存粮、军械、医疗防化与基建库存 ----
		furnishAndStockSouthDepot(w);
	}

	/** 填充南侧物资仓库：翻倍随机补给板条箱（38~68 个）、炮塔军械箱、战备存粮区、医疗防化箱、基建管线箱与标牌。 */
	private static void furnishAndStockSouthDepot(World w) {
		Block crateIron = ModBlocks.crate_iron != null ? ModBlocks.crate_iron : Blocks.chest;
		Block crateSteel = ModBlocks.crate_steel != null ? ModBlocks.crate_steel : Blocks.chest;

		// 1) 西北 & 西南双托盘区：按种子随机堆叠大量补给板条箱（至少 3 层、最高 4 层，合计 82~103 个）
		buildDoubledSupplyPileInWarehouse(w);

		// 1b) 东北角 5×5 散料堆放区：堆放自然坡度的 HBM 矿渣块（最高 3 层）
		buildCoalFuelStockpile(w);

		// 2) 北墙军械与安防铁箱 (-13, 67, 43)：原主基地炮塔军械箱迁入（为 5×5 燃料区留出 X=-10 过道）
		set(w, -13, INSIDE_Y, 43, crateIron, 0);
		List<ItemStack> defenseLoot = new ArrayList<ItemStack>(24);
		if(ModBlocks.turret_sentry != null) {
			defenseLoot.add(new ItemStack(ModBlocks.turret_sentry, 5));
		}
		if(ModItems.ammo_standard != null) {
			int p9Meta = GunFactory.EnumAmmo.P9_SP.ordinal();
			for(int s = 0; s < 10; s++) {
				defenseLoot.add(new ItemStack(ModItems.ammo_standard, 64, p9Meta));
			}
		}
		if(ModBlocks.turret_maxwell != null) {
			defenseLoot.add(new ItemStack(ModBlocks.turret_maxwell, 2));
		}
		if(ModItems.turret_chip != null) {
			for(int c = 0; c < 7; c++) {
				defenseLoot.add(new ItemStack(ModItems.turret_chip, 1));
			}
		}
		fillCrate(w, -13, INSIDE_Y, 43, defenseLoot.toArray(new ItemStack[defenseLoot.size()]));

		// 3) 北墙医疗与防化补给铁箱 (-11, 67, 43)
		set(w, -11, INSIDE_Y, 43, crateIron, 0);
		List<ItemStack> medLoot = new ArrayList<ItemStack>(16);
		if(ModItems.radaway != null)               medLoot.add(new ItemStack(ModItems.radaway, 16));
		if(ModItems.radaway_strong != null)        medLoot.add(new ItemStack(ModItems.radaway_strong, 8));
		if(ModItems.syringe_metal_stimpak != null) medLoot.add(new ItemStack(ModItems.syringe_metal_stimpak, 16));
		if(ModItems.med_bag != null)               medLoot.add(new ItemStack(ModItems.med_bag, 8));
		for(int i = 0; i < 6; i++) {
			medLoot.add(ItemAcidProofMod.createFull());
		}
		for(int i = 0; i < 2; i++) {
			medLoot.add(ItemEuropaPLSS.createPreferredPlssStack(ItemEuropaPLSS.MAX_OXYGEN));
		}
		if(com.makentmgreatagain.init.ModItems.acid_carboy != null) {
			medLoot.add(new ItemStack(com.makentmgreatagain.init.ModItems.acid_carboy, 4, ItemAcidCarboy.META_EMPTY));
		}
		fillCrate(w, -11, INSIDE_Y, 43, medLoot.toArray(new ItemStack[medLoot.size()]));

		// 4) 南墙战备存粮区（3 箱：多口味 HBM 罐头主箱 + 干粮农产箱 + 饮品提神箱）
		// 4a) 钢箱 (-14, 67, 57)：13 种安全风味 HBM 罐头各 32 罐
		set(w, -14, INSIDE_Y, 57, crateSteel, 0);
		if(ModItems.canned_conserve != null) {
			ItemConserve.EnumFoodType[] safeCans = new ItemConserve.EnumFoodType[] {
				ItemConserve.EnumFoodType.BEEF,
				ItemConserve.EnumFoodType.TUNA,
				ItemConserve.EnumFoodType.PASHTET,
				ItemConserve.EnumFoodType.CHEESE,
				ItemConserve.EnumFoodType.MILK,
				ItemConserve.EnumFoodType.PIZZA,
				ItemConserve.EnumFoodType.TOMATO,
				ItemConserve.EnumFoodType.HOTDOGS,
				ItemConserve.EnumFoodType.YOGURT,
				ItemConserve.EnumFoodType.STEW,
				ItemConserve.EnumFoodType.CHINESE,
				ItemConserve.EnumFoodType.SPAM,
				ItemConserve.EnumFoodType.FRIED
			};
			ItemStack[] canStacks = new ItemStack[safeCans.length];
			for(int i = 0; i < safeCans.length; i++) {
				canStacks[i] = new ItemStack(ModItems.canned_conserve, 32, safeCans[i].ordinal());
			}
			fillCrate(w, -14, INSIDE_Y, 57, canStacks);
		}
		// 4b) 铁箱 (-12, 67, 57)：原版干粮与种子主食储备
		set(w, -12, INSIDE_Y, 57, crateIron, 0);
		fillCrate(w, -12, INSIDE_Y, 57, new ItemStack[] {
			new ItemStack(Items.bread, 64),
			new ItemStack(Items.baked_potato, 64),
			new ItemStack(Items.cooked_beef, 64),
			new ItemStack(Items.cooked_porkchop, 48),
			new ItemStack(Items.apple, 48),
			new ItemStack(Items.wheat, 64),
			new ItemStack(Items.potato, 64),
			new ItemStack(Items.carrot, 48),
			new ItemStack(Items.sugar, 32),
			new ItemStack(Items.pumpkin_pie, 32)
		});
		// 4c) 铁箱 (-10, 67, 57)：HBM 咖啡、甜点与饮品补给
		set(w, -10, INSIDE_Y, 57, crateIron, 0);
		List<ItemStack> drinkLoot = new ArrayList<ItemStack>(10);
		if(ModItems.coffee != null)         drinkLoot.add(new ItemStack(ModItems.coffee, 16));
		if(ModItems.chocolate_milk != null) drinkLoot.add(new ItemStack(ModItems.chocolate_milk, 16));
		if(ModItems.chocolate != null)      drinkLoot.add(new ItemStack(ModItems.chocolate, 32));
		if(ModItems.twinkie != null)        drinkLoot.add(new ItemStack(ModItems.twinkie, 24));
		if(ModItems.pudding != null)        drinkLoot.add(new ItemStack(ModItems.pudding, 16));
		if(ModItems.bottle_nuka != null)    drinkLoot.add(new ItemStack(ModItems.bottle_nuka, 16));
		if(ModItems.bottle_cherry != null)  drinkLoot.add(new ItemStack(ModItems.bottle_cherry, 16));
		if(ModItems.bottle2_korl != null)   drinkLoot.add(new ItemStack(ModItems.bottle2_korl, 16));
		fillCrate(w, -10, INSIDE_Y, 57, drinkLoot.toArray(new ItemStack[drinkLoot.size()]));

		// 5) 东南角备用基建与管线区：1 钢箱建材管线 + 2 空铁箱 + 4 室内空钢桶 + 3 门外卸货空钢桶
		set(w, -7, INSIDE_Y, 57, crateSteel, 0);
		List<ItemStack> buildLoot = new ArrayList<ItemStack>(16);
		if(ModBlocks.concrete_colored != null) {
			buildLoot.add(new ItemStack(ModBlocks.concrete_colored, 64, COL_WHITE));
			buildLoot.add(new ItemStack(ModBlocks.concrete_colored, 64, COL_GRAY));
			buildLoot.add(new ItemStack(ModBlocks.concrete_colored, 64, COL_LIGHT_GRAY));
			buildLoot.add(new ItemStack(ModBlocks.concrete_colored, 32, COL_ORANGE));
		}
		if(ModBlocks.concrete_colored_ext != null) {
			buildLoot.add(new ItemStack(ModBlocks.concrete_colored_ext, 32, EXT_HAZARD));
			buildLoot.add(new ItemStack(ModBlocks.concrete_colored_ext, 32, EXT_STRIPE));
		}
		if(ModBlocks.steel_grate != null)      buildLoot.add(new ItemStack(ModBlocks.steel_grate, 64, 7));
		if(ModBlocks.fence_metal != null)      buildLoot.add(new ItemStack(ModBlocks.fence_metal, 32));
		if(glassBlock() != null)               buildLoot.add(new ItemStack(glassBlock(), 32));
		if(ModBlocks.red_cable != null)        buildLoot.add(new ItemStack(ModBlocks.red_cable, 64));
		if(ModBlocks.fluid_duct_neo != null)   buildLoot.add(new ItemStack(ModBlocks.fluid_duct_neo, 64));
		if(ModBlocks.barrel_steel != null)     buildLoot.add(new ItemStack(ModBlocks.barrel_steel, 4));
		if(ModBlocks.spotlight_fluoro != null) buildLoot.add(new ItemStack(ModBlocks.spotlight_fluoro, 8));
		buildLoot.add(new ItemStack(Blocks.torch, 64));
		fillCrate(w, -7, INSIDE_Y, 57, buildLoot.toArray(new ItemStack[buildLoot.size()]));

		set(w, -6, INSIDE_Y, 57, crateIron, 0);
		set(w, -5, INSIDE_Y, 57, crateIron, 0);

		if(ModBlocks.barrel_steel != null) {
			// 仓内东南角空钢桶堆
			set(w, -5, INSIDE_Y,     55, ModBlocks.barrel_steel, 0);
			set(w, -5, INSIDE_Y,     54, ModBlocks.barrel_steel, 0);
			set(w, -6, INSIDE_Y,     55, ModBlocks.barrel_steel, 0);
			set(w, -5, INSIDE_Y + 1, 55, ModBlocks.barrel_steel, 0);
			// 仓库东门外卸货缓冲空钢桶
			set(w, -3, INSIDE_Y,     46, ModBlocks.barrel_steel, 0);
			set(w, -3, INSIDE_Y,     47, ModBlocks.barrel_steel, 0);
			set(w, -3, INSIDE_Y + 1, 46, ModBlocks.barrel_steel, 0);
		}

		// 6) 仓库内外工业标识牌
		// 6a) 东北固体燃料堆放区标牌（贴东内墙 X=-5, Z=48 紧邻燃料区南缘，面向西 meta=4，不被煤堆遮挡）
		placeWallSign(w, -5, INSIDE_Y + 1, 48, 4,
				loc("mnga.europa.sign.depot_fuel.1"),
				loc("mnga.europa.sign.depot_fuel.2"),
				loc("mnga.europa.sign.depot_fuel.3"),
				loc("mnga.europa.sign.depot_fuel.4"));
		// 6b) 存粮区标牌（贴南内墙 Z=57 上方，面向北 meta=2）
		placeWallSign(w, -12, INSIDE_Y + 1, 57, 2,
				loc("mnga.europa.sign.depot_rations.1"),
				loc("mnga.europa.sign.depot_rations.2"),
				loc("mnga.europa.sign.depot_rations.3"),
				loc("mnga.europa.sign.depot_rations.4"));
		// 6c) 门外货仓铭牌（贴东外墙 X=-3，面向东 meta=5）
		placeWallSign(w, -3, INSIDE_Y + 1, 48, 5,
				loc("mnga.europa.sign.depot_exterior.1"),
				loc("mnga.europa.sign.depot_exterior.2"),
				loc("mnga.europa.sign.depot_exterior.3"),
				loc("mnga.europa.sign.depot_exterior.4"));
		// 6d) 门外着陆坪指引牌（贴东外墙 X=-3，面向东 meta=5）
		placeWallSign(w, -3, INSIDE_Y + 1, 51, 5,
				loc("mnga.europa.sign.pad.1"),
				loc("mnga.europa.sign.pad.2"),
				loc("mnga.europa.sign.pad.3"),
				loc("mnga.europa.sign.pad.4"));
	}

	/** 在南侧物资仓库西北/西南双托盘区按当前存档种子随机堆叠大量补给箱（星辉 20~26、武器 10~14、罐头 38~46、危险品 14~17，合计 82~103 个，两侧保底达到 3 层、高档达 4 层）。 */
	private static void buildDoubledSupplyPileInWarehouse(World w) {
		Random rng = new Random(w.getSeed() ^ 0x5E7A11F3C9B204D1L);
		int ammoCount   = 20 + rng.nextInt(7); // 20..26 星辉补给箱
		int weaponCount = 10 + rng.nextInt(5); // 10..14 武器补给箱
		int canCount    = 38 + rng.nextInt(9); // 38..46 罐头补给箱
		int leadCount   = 14 + rng.nextInt(4); // 14..17 危险品补给箱

		List<Block> crates = new ArrayList<Block>(103);
		for(int i = 0; i < ammoCount && ModBlocks.crate_ammo != null; i++)     crates.add(ModBlocks.crate_ammo);
		for(int i = 0; i < weaponCount && ModBlocks.crate_weapon != null; i++) crates.add(ModBlocks.crate_weapon);
		for(int i = 0; i < canCount && ModBlocks.crate_can != null; i++)       crates.add(ModBlocks.crate_can);
		for(int i = 0; i < leadCount && ModBlocks.crate_lead != null; i++)     crates.add(ModBlocks.crate_lead);
		Collections.shuffle(crates, rng);

		// 103 个严格自底向上、分置于西北托盘区 (X=-20..-15, Z=43..46) 与西南托盘区 (X=-20..-17, Z=54..57) 的堆叠槽位：
		// 第 1 层 40 格（西北 24 + 西南 16），第 2 层 32 格（西北 20 + 西南 12），
		// 第 3 层 21 格（西北 12 + 西南 9，左右交替写入确保两侧保底叠到第 3 层），第 4 层 10 格（西北 6 + 西南 4，交替写入）
		List<int[]> slots = new ArrayList<int[]>(103);
		// Layer 0 (Y = INSIDE_Y, 40 slots)
		for(int z = 43; z <= 46; z++) {
			for(int x = -20; x <= -15; x++) slots.add(new int[] { x, 0, z });
		}
		for(int z = 54; z <= 57; z++) {
			for(int x = -20; x <= -17; x++) slots.add(new int[] { x, 0, z });
		}
		// Layer 1 (Y = INSIDE_Y + 1, 32 slots)
		for(int z = 43; z <= 46; z++) {
			for(int x = -20; x <= -16; x++) slots.add(new int[] { x, 1, z });
		}
		for(int z = 55; z <= 57; z++) {
			for(int x = -20; x <= -17; x++) slots.add(new int[] { x, 1, z });
		}
		// Layer 2 (Y = INSIDE_Y + 2, 21 slots — 西北 12 与西南 9 交替排布，保底两侧均叠满第 3 层)
		List<int[]> nwL2 = new ArrayList<int[]>(12);
		for(int z = 43; z <= 45; z++) {
			for(int x = -20; x <= -17; x++) nwL2.add(new int[] { x, 2, z });
		}
		List<int[]> swL2 = new ArrayList<int[]>(9);
		for(int z = 55; z <= 57; z++) {
			for(int x = -20; x <= -18; x++) swL2.add(new int[] { x, 2, z });
		}
		for(int i = 0; i < Math.max(nwL2.size(), swL2.size()); i++) {
			if(i < nwL2.size()) slots.add(nwL2.get(i));
			if(i < swL2.size()) slots.add(swL2.get(i));
		}
		// Layer 3 (Y = INSIDE_Y + 3, 10 slots — 西北 6 与西南 4 交替排布)
		List<int[]> nwL3 = new ArrayList<int[]>(6);
		for(int z = 43; z <= 44; z++) {
			for(int x = -20; x <= -18; x++) nwL3.add(new int[] { x, 3, z });
		}
		List<int[]> swL3 = new ArrayList<int[]>(4);
		for(int z = 56; z <= 57; z++) {
			for(int x = -20; x <= -19; x++) swL3.add(new int[] { x, 3, z });
		}
		for(int i = 0; i < Math.max(nwL3.size(), swL3.size()); i++) {
			if(i < nwL3.size()) slots.add(nwL3.get(i));
			if(i < swL3.size()) slots.add(swL3.get(i));
		}

		int count = Math.min(crates.size(), slots.size());
		for(int i = 0; i < count; i++) {
			int[] p = slots.get(i);
			set(w, p[0], INSIDE_Y + p[1], p[2], crates.get(i), 0);
		}
	}

	/** 在南侧物资仓库东北角 5×5 堆放区 (X = -9..-5, Z = 43..47) 堆放最高 3 层的 HBM 矿渣块散料堆。 */
	private static void buildCoalFuelStockpile(World w) {
		Block slagBlock = ModBlocks.block_slag != null ? ModBlocks.block_slag : Blocks.coal_block;
		Random rng = new Random(w.getSeed() ^ 0x3C91F4A72D8E6B15L);
		// 以东北墙角 (-5, 43) 为最高峰，向西南逐级递减，严格落在 5×5 范围内且高度为 1~3 层
		for(int x = -9; x <= -5; x++) {
			for(int z = 43; z <= 47; z++) {
				int dist = (-5 - x) + (z - 43); // 0(东北角) .. 8(西南角)
				int height;
				if(dist <= 2) {
					height = 3; // 顶峰 3 层（紧贴东北角）
				} else if(dist == 3) {
					height = rng.nextInt(2) == 0 ? 3 : 2;
				} else if(dist <= 5) {
					height = 2; // 中段 2 层
				} else if(dist == 6) {
					height = rng.nextInt(3) == 0 ? 2 : 1;
				} else if(dist == 7) {
					height = 1; // 外缘 1 层
				} else {
					height = rng.nextInt(2); // 最外角 (-9, 47) 0 或 1 块，营造散堆层次
				}
				for(int dy = 0; dy < height; dy++) {
					set(w, x, INSIDE_Y + dy, z, slagBlock, 0);
				}
			}
		}
	}

	/** 生成满电动力护甲单件（如 M1TTY 环境套装）。 */
	private static ItemStack makeChargedArmor(Item item) {
		if(item == null) return null;
		ItemStack stack = new ItemStack(item, 1, 0);
		if(item instanceof ArmorFSBPowered) {
			ArmorFSBPowered powered = (ArmorFSBPowered) item;
			powered.setCharge(stack, powered.getMaxCharge(stack));
		}
		return stack;
	}

	/** 生成按比例损耗耐久的残血装备（例如 wearFraction = 0.65 表示已损耗 65%，剩 35% 耐久）。 */
	private static ItemStack makeWornArmor(Item item, float wearFraction) {
		if(item == null) return null;
		ItemStack stack = new ItemStack(item, 1, 0);
		int maxDmg = stack.getMaxDamage();
		if(maxDmg > 1) {
			int dmg = Math.max(1, Math.min(maxDmg - 1, Math.round(maxDmg * wearFraction)));
			stack.setItemDamage(dmg);
		}
		return stack;
	}

	private static void fillCrate(World w, int x, int y, int z, ItemStack[] items) {
		if(items == null) return;
		TileEntity te = w.getTileEntity(x, y, z);
		if(te instanceof TileEntityCrateBase) {
			TileEntityCrateBase crate = (TileEntityCrateBase) te;
			int slot = 0;
			for(ItemStack st : items) {
				if(st != null && slot < crate.getSizeInventory()) {
					crate.setInventorySlotContents(slot++, st);
				}
			}
			crate.markDirty();
		} else if(te instanceof net.minecraft.inventory.IInventory) {
			net.minecraft.inventory.IInventory inv = (net.minecraft.inventory.IInventory) te;
			int slot = 0;
			for(ItemStack st : items) {
				if(st != null && slot < inv.getSizeInventory()) {
					inv.setInventorySlotContents(slot++, st);
				}
			}
			te.markDirty();
		}
	}

	private static void placeWallSign(World w, int x, int y, int z, int meta,
			String l1, String l2, String l3, String l4) {
		set(w, x, y, z, Blocks.wall_sign, meta);
		TileEntity te = w.getTileEntity(x, y, z);
		if(te instanceof TileEntitySign) {
			TileEntitySign sign = (TileEntitySign) te;
			sign.signText[0] = l1 != null ? l1 : "";
			sign.signText[1] = l2 != null ? l2 : "";
			sign.signText[2] = l3 != null ? l3 : "";
			sign.signText[3] = l4 != null ? l4 : "";
			sign.markDirty();
		}
	}
}
