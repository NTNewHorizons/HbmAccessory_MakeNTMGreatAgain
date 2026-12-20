package com.makentmgreatagain.entity;

import java.util.ArrayList;
import java.util.List;

import com.hbm.blocks.generic.BlockNTMFlower.EnumFlowerType;
import com.hbm.blocks.generic.BlockTallPlant;
import com.hbm.blocks.generic.BlockTallPlant.EnumTallFlower;
import com.hbm.items.ItemEnums.EnumPlantType;
import com.hbm.main.MainRegistry;
import com.makentmgreatagain.europa.BlockPitcherSpore;
import com.makentmgreatagain.init.ModAchievements;
import com.makentmgreatagain.items.JinkelaGiantGrowth;
import com.makentmgreatagain.tileentity.TileEntityIndustrialCultivationStation;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.BlockCactus;
import net.minecraft.block.BlockCocoa;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockMushroom;
import net.minecraft.block.BlockNetherWart;
import net.minecraft.block.BlockReed;
import net.minecraft.block.BlockSapling;
import net.minecraft.block.BlockStem;
import net.minecraft.block.IGrowable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * 化肥雾气滞留实体：由催熟炸弹 / 金坷垃催熟炸弹落地生成，形成贴地弥漫的浓密肥料雾区。
 *
 * <ul>
 *   <li>普通版：半径 3（7×7），持续 25 秒（500 ticks），稳速增肥、成熟自动收割补种、单倍产出；</li>
 *   <li>金坷垃版：半径 7（15×15），持续 45 秒（900 ticks），高速增肥、成熟自动收割补种、双倍产出并持续灌满附近工业种植站；</li>
 *   <li>全部自动收割的产物汇聚并自动合堆至雾气中心落点，方便一键拾取或在其下方放置漏斗全自动收集；</li>
 *   <li>树苗/蘑菇在雾气内按原版大小催熟（不触发 30~38 格史诗世界树，防止遮天卡顿）。</li>
 * </ul>
 */
public class EntityFertilizerMist extends Entity {

	private static final int DW_GOLDEN = 16;
	private static final int DW_RADIUS = 17;
	private static final int DW_MAX_AGE = 18;
	private static final int DW_AGE = 19;

	public static final int DURATION_NORMAL = 25 * 20;  // 25 秒
	public static final int DURATION_GOLDEN = 45 * 20;  // 45 秒
	public static final float RADIUS_NORMAL = 3.0F;     // 7×7
	public static final float RADIUS_GOLDEN = 7.0F;     // 15×15

	private String throwerName = "";
	private int scanPhase = 0;
	private int totalHarvestedItems = 0;
	private boolean farmBomberAwarded = false;

	public EntityFertilizerMist(World world) {
		super(world);
		this.noClip = true;
		this.isImmuneToFire = true;
		this.ignoreFrustumCheck = true;
		this.setSize(0.5F, 0.5F);
	}

	public EntityFertilizerMist(World world, double x, double y, double z, boolean golden, EntityPlayer thrower) {
		this(world);
		this.setPosition(x, y, z);
		this.setGolden(golden);
		this.setRadius(golden ? RADIUS_GOLDEN : RADIUS_NORMAL);
		this.setMaxAge(golden ? DURATION_GOLDEN : DURATION_NORMAL);
		if(thrower != null) {
			this.throwerName = thrower.getCommandSenderName();
		}
	}

	@Override
	protected void entityInit() {
		this.dataWatcher.addObject(DW_GOLDEN, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_RADIUS, Float.valueOf(RADIUS_NORMAL));
		this.dataWatcher.addObject(DW_MAX_AGE, Integer.valueOf(DURATION_NORMAL));
		this.dataWatcher.addObject(DW_AGE, Integer.valueOf(0));
	}

	public boolean isGolden() {
		return this.dataWatcher.getWatchableObjectByte(DW_GOLDEN) != 0;
	}

	public void setGolden(boolean golden) {
		this.dataWatcher.updateObject(DW_GOLDEN, Byte.valueOf((byte) (golden ? 1 : 0)));
	}

	public float getRadius() {
		return this.dataWatcher.getWatchableObjectFloat(DW_RADIUS);
	}

	public void setRadius(float radius) {
		this.dataWatcher.updateObject(DW_RADIUS, Float.valueOf(radius));
	}

	public int getMaxAge() {
		return Math.max(20, this.dataWatcher.getWatchableObjectInt(DW_MAX_AGE));
	}

	public void setMaxAge(int maxAge) {
		this.dataWatcher.updateObject(DW_MAX_AGE, Integer.valueOf(Math.max(20, maxAge)));
	}

	public int getSyncedAge() {
		return this.dataWatcher.getWatchableObjectInt(DW_AGE);
	}

	public void setSyncedAge(int age) {
		this.dataWatcher.updateObject(DW_AGE, Integer.valueOf(Math.max(0, age)));
	}

	/** 替换或刷新同区域已有化肥雾气，防止连扔多颗无限叠加导致卡顿。 */
	public void replaceOverlappingMists() {
		if(this.worldObj == null || this.worldObj.isRemote) return;
		double r = Math.max(3.0D, this.getRadius() * 0.75D);
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				this.posX - r, this.posY - 4.0D, this.posZ - r,
				this.posX + r, this.posY + 4.0D, this.posZ + r);
		@SuppressWarnings("unchecked")
		List<EntityFertilizerMist> existing = this.worldObj.getEntitiesWithinAABB(EntityFertilizerMist.class, box);
		if(existing == null) return;
		boolean selfGolden = this.isGolden();
		for(int i = 0; i < existing.size(); i++) {
			EntityFertilizerMist other = existing.get(i);
			if(other == null || other == this || other.isDead) continue;
			// 金坷垃雾气覆盖任何已有雾气；普通雾气只覆盖普通雾气，不把高级金坷垃雾气顶掉
			if(selfGolden || !other.isGolden()) {
				other.setDead();
			}
		}
	}

	@Override
	public void onUpdate() {
		super.onUpdate();

		int maxAge = this.getMaxAge();
		if(!this.worldObj.isRemote) {
			if(this.ticksExisted >= maxAge) {
				this.setDead();
				return;
			}
			if(this.ticksExisted == 1 || (this.ticksExisted % 20) == 0) {
				setSyncedAge(this.ticksExisted);
			}

			boolean golden = this.isGolden();
			int interval = golden ? 5 : 10;
			if(this.ticksExisted == 1 || (this.ticksExisted % interval) == 0) {
				pulseFertilizeAndHarvest(golden);
			}

			// 附近工业种植站持续加速：普通版每 2 秒推进 20%~30%，金坷垃版每秒灌满
			int stationInterval = golden ? 20 : 40;
			if(this.ticksExisted == 1 || (this.ticksExisted % stationInterval) == 0) {
				boostNearbyCultivationStations(golden);
			}
		} else {
			spawnClientMistParticles(maxAge);
		}
	}

	private void pulseFertilizeAndHarvest(boolean golden) {
		int cx = MathHelper.floor_double(this.posX);
		int cy = MathHelper.floor_double(this.posY);
		int cz = MathHelper.floor_double(this.posZ);
		int radius = MathHelper.floor_double(this.getRadius());
		EntityPlayer thrower = resolveThrower();

		// 金坷垃版 15×15 分两帧棋盘交替扫描（每 10 tick 完整扫一遍全图），避免单 tick 卡顿峰值
		boolean splitCheck = golden && this.ticksExisted > 1;
		int parity = this.scanPhase & 1;
		this.scanPhase++;

		for(int dx = -radius; dx <= radius; dx++) {
			for(int dz = -radius; dz <= radius; dz++) {
				if(splitCheck && (((dx + dz) & 1) != parity)) continue;
				int x = cx + dx;
				int z = cz + dz;
				if(!this.worldObj.blockExists(x, cy, z)) continue;

				for(int dy = -2; dy <= 3; dy++) {
					int y = cy + dy;
					if(y <= 0 || y >= 255) continue;
					processPlantAt(this.worldObj, x, y, z, golden, thrower);
				}
			}
		}
	}

	private void processPlantAt(World world, int x, int y, int z, boolean golden, EntityPlayer thrower) {
		Block block = world.getBlock(x, y, z);
		if(block == Blocks.air || block == Blocks.dirt || block == Blocks.grass
				|| block == Blocks.farmland || block == Blocks.stone) {
			return;
		}
		int meta = world.getBlockMetadata(x, y, z);

		// 1. 原版与模组农作物（小麦/胡萝卜/马铃薯/潘马斯等继承 BlockCrops）
		if(block instanceof BlockCrops) {
			boolean mature = (meta >= 7)
					|| (block instanceof IGrowable && !((IGrowable) block).func_149851_a(world, x, y, z, false));
			if(mature) {
				harvestCropAndReplant(world, x, y, z, block, meta, golden, thrower);
			} else if(golden || world.rand.nextFloat() < 0.45F) {
				if(block == Blocks.wheat || block == Blocks.carrots || block == Blocks.potatoes) {
					int add = golden ? (3 + world.rand.nextInt(2)) : (1 + world.rand.nextInt(2));
					world.setBlockMetadataWithNotify(x, y, z, Math.min(7, meta + add), 3);
				} else if(block instanceof IGrowable) {
					IGrowable grow = (IGrowable) block;
					int tries = golden ? 2 : 1;
					for(int i = 0; i < tries; i++) {
						if(grow.func_149851_a(world, x, y, z, false)) {
							grow.func_149853_b(world, world.rand, x, y, z);
						}
					}
				}
			}
			return;
		}

		// 2. 下界疣
		if(block instanceof BlockNetherWart) {
			if(meta >= 3) {
				harvestCropAndReplant(world, x, y, z, block, meta, golden, thrower);
			} else if(golden || world.rand.nextFloat() < 0.45F) {
				int add = golden ? (2 + world.rand.nextInt(2)) : 1;
				world.setBlockMetadataWithNotify(x, y, z, Math.min(3, meta + add), 3);
			}
			return;
		}

		// 3. 可可豆（1.7.10 中低 2 位是朝向，高 2 位 (meta & 12) >> 2 才是生长阶段 0..2）
		if(block instanceof BlockCocoa) {
			int dir = meta & 3;
			int age = (meta & 12) >> 2;
			if(age >= 2) {
				harvestCropAndReplant(world, x, y, z, block, meta, golden, thrower);
			} else if(golden || world.rand.nextFloat() < 0.50F) {
				int nextAge = Math.min(2, age + (golden ? 2 : 1));
				world.setBlockMetadataWithNotify(x, y, z, (nextAge << 2) | dir, 3);
			}
			return;
		}

		// 4. 南瓜/西瓜藤：催熟藤蔓、自动收割旁边已结瓜果，并在空位催结新瓜
		if(block instanceof BlockStem) {
			if(meta < 7) {
				int add = golden ? 4 : (1 + world.rand.nextInt(2));
				world.setBlockMetadataWithNotify(x, y, z, Math.min(7, meta + add), 3);
			} else {
				Block fruit = (block == Blocks.melon_stem) ? Blocks.melon_block : Blocks.pumpkin;
				boolean harvestedFruit = harvestAdjacentFruits(world, x, y, z, fruit, golden);
				if(!harvestedFruit && (golden || world.rand.nextFloat() < 0.50F)) {
					trySpawnFruitForStem(world, x, y, z, fruit);
				}
			}
			return;
		}

		// 5. 甘蔗与仙人掌：只从根部块驱动生长与收割，严格保留最底 1 格
		if(block instanceof BlockReed || block instanceof BlockCactus) {
			if(world.getBlock(x, y - 1, z) == block) return; // 非根部跳过，避免重复扫描
			processVerticalCrop(world, x, y, z, block, golden);
			return;
		}

		// 6. 树苗与蘑菇：雾气中仅按原版规格催熟，不砍树、不触发世界树
		if(block instanceof BlockSapling || block instanceof BlockMushroom) {
			float chance = golden ? 0.35F : 0.16F;
			if(world.rand.nextFloat() < chance && block instanceof IGrowable) {
				IGrowable grow = (IGrowable) block;
				if(grow.func_149851_a(world, x, y, z, false)) {
					grow.func_149853_b(world, world.rand, x, y, z);
				}
			}
			return;
		}

		// 7. 欧罗巴酸液捕虫草孢芽
		if(block instanceof BlockPitcherSpore) {
			if(golden || world.rand.nextFloat() < 0.35F) {
				((BlockPitcherSpore) block).advanceFromFertilizer(world, x, y, z, thrower, golden);
			}
			return;
		}

		// 8. HBM 单格作物/药草（大麻 WEED、芥子柳 CD0/CD1、毛地黄/烟草/颠茄）
		if(block == com.hbm.blocks.ModBlocks.plant_flower) {
			processHbmFlower(world, x, y, z, meta, golden);
			return;
		}

		// 9. HBM 双格高作物（2 格大麻自动割顶留根、芥子柳 CD2→CD3→CD4 催熟与割顶收柳叶留根）
		if(block == com.hbm.blocks.ModBlocks.plant_tall) {
			processHbmTallPlant(world, x, y, z, meta, golden);
		}
	}

	private void processHbmFlower(World world, int x, int y, int z, int meta, boolean golden) {
		int rec = Math.abs(meta) % EnumFlowerType.values().length;
		EnumFlowerType type = EnumFlowerType.values()[rec];

		if(type == EnumFlowerType.WEED) {
			Block below = world.getBlock(x, y - 1, z);
			if(below == com.hbm.blocks.ModBlocks.dirt_dead || below == com.hbm.blocks.ModBlocks.dirt_oily) {
				return;
			}
			if(world.isAirBlock(x, y + 1, z) && (golden || world.rand.nextFloat() < 0.45F)) {
				boolean prev = BlockTallPlant.detectCut;
				BlockTallPlant.detectCut = false;
				try {
					world.setBlock(x, y, z, com.hbm.blocks.ModBlocks.plant_tall, EnumTallFlower.WEED.ordinal(), 3);
					world.setBlock(x, y + 1, z, com.hbm.blocks.ModBlocks.plant_tall, EnumTallFlower.WEED.ordinal() + 8, 3);
				} finally {
					BlockTallPlant.detectCut = prev;
				}
			}
			return;
		}

		if(type == EnumFlowerType.CD0 || type == EnumFlowerType.CD1) {
			if(!JinkelaGiantGrowth.hasAdjacentWater(world, x, y - 1, z)) return;
			if(!golden && world.rand.nextFloat() >= 0.45F) return;

			if(type == EnumFlowerType.CD0) {
				if(golden && world.isAirBlock(x, y + 1, z)) {
					boolean prev = BlockTallPlant.detectCut;
					BlockTallPlant.detectCut = false;
					try {
						world.setBlock(x, y, z, com.hbm.blocks.ModBlocks.plant_tall, EnumTallFlower.CD2.ordinal(), 3);
						world.setBlock(x, y + 1, z, com.hbm.blocks.ModBlocks.plant_tall, EnumTallFlower.CD2.ordinal() + 8, 3);
					} finally {
						BlockTallPlant.detectCut = prev;
					}
				} else {
					world.setBlock(x, y, z, com.hbm.blocks.ModBlocks.plant_flower, EnumFlowerType.CD1.ordinal(), 3);
				}
			} else if(world.isAirBlock(x, y + 1, z)) {
				boolean prev = BlockTallPlant.detectCut;
				BlockTallPlant.detectCut = false;
				try {
					world.setBlock(x, y, z, com.hbm.blocks.ModBlocks.plant_tall, EnumTallFlower.CD2.ordinal(), 3);
					world.setBlock(x, y + 1, z, com.hbm.blocks.ModBlocks.plant_tall, EnumTallFlower.CD2.ordinal() + 8, 3);
				} finally {
					BlockTallPlant.detectCut = prev;
				}
			}
			return;
		}

		// 毛地黄 / 烟草 / 颠茄：保留原植株，按控频概率复制产出并汇聚至雾心
		if(type == EnumFlowerType.FOXGLOVE || type == EnumFlowerType.TOBACCO || type == EnumFlowerType.NIGHTSHADE) {
			float chance = golden ? 0.16F : 0.10F;
			if(world.rand.nextFloat() < chance) {
				ArrayList<ItemStack> drops = new ArrayList<ItemStack>(1);
				drops.add(new ItemStack(com.hbm.blocks.ModBlocks.plant_flower, 1, rec));
				deliverDropsToCenter(world, drops, golden);
			}
		}
	}

	private void processHbmTallPlant(World world, int x, int y, int z, int meta, boolean golden) {
		// 仅从下半格驱动，避免重复处理
		if(meta > 7) return;
		if(world.getBlock(x, y + 1, z) != com.hbm.blocks.ModBlocks.plant_tall
				|| world.getBlockMetadata(x, y + 1, z) != meta + 8) {
			return;
		}

		int rec = meta % EnumTallFlower.values().length;
		EnumTallFlower type = EnumTallFlower.values()[rec];

		// 成熟 2 格大麻：只割上半格收大麻至雾心，下半格退回单格继续生长
		if(type == EnumTallFlower.WEED) {
			ArrayList<ItemStack> drops = new ArrayList<ItemStack>(1);
			drops.add(new ItemStack(com.hbm.blocks.ModBlocks.plant_flower, 1, EnumFlowerType.WEED.ordinal()));
			deliverDropsToCenter(world, drops, golden);

			boolean prev = BlockTallPlant.detectCut;
			BlockTallPlant.detectCut = false;
			try {
				world.setBlockToAir(x, y + 1, z);
				world.setBlock(x, y, z, com.hbm.blocks.ModBlocks.plant_flower, EnumFlowerType.WEED.ordinal(), 3);
			} finally {
				BlockTallPlant.detectCut = prev;
			}
			return;
		}

		// 成熟芥子柳 CD4：割掉上半格收获 3~6 片芥子柳叶（金坷垃雾气双倍）至雾心，下半格退回 CD0 留根循环
		if(type == EnumTallFlower.CD4) {
			ArrayList<ItemStack> drops = new ArrayList<ItemStack>(1);
			drops.add(new ItemStack(com.hbm.items.ModItems.plant_item,
					3 + world.rand.nextInt(4), EnumPlantType.MUSTARDWILLOW.ordinal()));
			deliverDropsToCenter(world, drops, golden);

			boolean prev = BlockTallPlant.detectCut;
			BlockTallPlant.detectCut = false;
			try {
				world.setBlockToAir(x, y + 1, z);
				world.setBlock(x, y, z, com.hbm.blocks.ModBlocks.plant_flower, EnumFlowerType.CD0.ordinal(), 3);
			} finally {
				BlockTallPlant.detectCut = prev;
			}
			return;
		}

		// CD2 / CD3：推进阶段（需邻水；CD3→CD4 时普通雾气严格要求死土/含油土，金坷垃雾气豁免死土限制）
		if(!JinkelaGiantGrowth.hasAdjacentWater(world, x, y - 1, z)) return;

		if(type == EnumTallFlower.CD2) {
			if(golden || world.rand.nextFloat() < 0.45F) {
				boolean prev = BlockTallPlant.detectCut;
				BlockTallPlant.detectCut = false;
				try {
					world.setBlockMetadataWithNotify(x, y + 1, z, EnumTallFlower.CD3.ordinal() + 8, 3);
					world.setBlockMetadataWithNotify(x, y, z, EnumTallFlower.CD3.ordinal(), 3);
				} finally {
					BlockTallPlant.detectCut = prev;
				}
			}
			return;
		}

		if(type == EnumTallFlower.CD3) {
			Block below = world.getBlock(x, y - 1, z);
			boolean pollutedSoil = (below == com.hbm.blocks.ModBlocks.dirt_dead
					|| below == com.hbm.blocks.ModBlocks.dirt_oily);
			if(!pollutedSoil && !golden) {
				return;
			}
			if(golden || world.rand.nextFloat() < 0.55F) {
				boolean prev = BlockTallPlant.detectCut;
				BlockTallPlant.detectCut = false;
				try {
					world.setBlockMetadataWithNotify(x, y + 1, z, EnumTallFlower.CD4.ordinal() + 8, 3);
					world.setBlockMetadataWithNotify(x, y, z, EnumTallFlower.CD4.ordinal(), 3);
					if(pollutedSoil) {
						world.setBlock(x, y - 1, z, Blocks.dirt, 0, 3);
					}
				} finally {
					BlockTallPlant.detectCut = prev;
				}
			}
		}
	}

	private void processVerticalCrop(World world, int x, int baseY, int z, Block block, boolean golden) {
		int height = 1;
		while(height < 16 && baseY + height < 255 && world.getBlock(x, baseY + height, z) == block) {
			height++;
		}

		// 达到 3 格高即自动收割上段（保留最底 1 格原位继续长）
		if(height >= 3) {
			int harvestedCount = 0;
			for(int h = height - 1; h >= 1; h--) {
				int ty = baseY + h;
				int tMeta = world.getBlockMetadata(x, ty, z);
				ArrayList<ItemStack> drops = block.getDrops(world, x, ty, z, tMeta, 0);
				world.setBlockToAir(x, ty, z);
				harvestedCount++;
				deliverDropsToCenter(world, drops, golden);
			}
			if(harvestedCount > 0 && world.rand.nextFloat() < 0.25F) {
				world.playSoundEffect(x + 0.5D, baseY + 1.0D, z + 0.5D, "dig.grass", 0.30F, 1.15F);
			}
			return;
		}

		// 未满 3 格则催长
		if(golden || world.rand.nextFloat() < 0.45F) {
			int growSteps = golden ? 2 : 1;
			for(int s = 0; s < growSteps && height < 3; s++) {
				int ny = baseY + height;
				if(ny >= 255 || !world.isAirBlock(x, ny, z)) break;
				if(block instanceof BlockCactus && !canCactusGrowAt(world, x, ny, z)) break;
				world.setBlock(x, ny, z, block, 0, 3);
				height++;
			}
		}
	}

	public static boolean canCactusGrowAt(World world, int x, int y, int z) {
		if(world == null || y <= 0 || y >= 255) return false;
		if(!world.blockExists(x - 1, y, z) || world.getBlock(x - 1, y, z).getMaterial().isSolid()) return false;
		if(!world.blockExists(x + 1, y, z) || world.getBlock(x + 1, y, z).getMaterial().isSolid()) return false;
		if(!world.blockExists(x, y, z - 1) || world.getBlock(x, y, z - 1).getMaterial().isSolid()) return false;
		if(!world.blockExists(x, y, z + 1) || world.getBlock(x, y, z + 1).getMaterial().isSolid()) return false;
		return true;
	}

	private boolean harvestAdjacentFruits(World world, int sx, int sy, int sz, Block fruit, boolean golden) {
		int[][] dirs = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
		boolean any = false;
		for(int i = 0; i < dirs.length; i++) {
			int fx = sx + dirs[i][0];
			int fz = sz + dirs[i][1];
			if(!world.blockExists(fx, sy, fz)) continue;
			if(world.getBlock(fx, sy, fz) == fruit) {
				int fMeta = world.getBlockMetadata(fx, sy, fz);
				ArrayList<ItemStack> drops = fruit.getDrops(world, fx, sy, fz, fMeta, 0);
				world.setBlockToAir(fx, sy, fz);
				deliverDropsToCenter(world, drops, golden);
				any = true;
			}
		}
		return any;
	}

	private boolean trySpawnFruitForStem(World world, int sx, int sy, int sz, Block fruit) {
		int[][] dirs = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
		int start = world.rand.nextInt(4);
		for(int i = 0; i < 4; i++) {
			int[] d = dirs[(start + i) & 3];
			int fx = sx + d[0];
			int fz = sz + d[1];
			if(!world.blockExists(fx, sy, fz)) continue;
			if(world.isAirBlock(fx, sy, fz)) {
				Block below = world.getBlock(fx, sy - 1, fz);
				if(below == Blocks.dirt || below == Blocks.grass || below == Blocks.farmland) {
					world.setBlock(fx, sy, fz, fruit, 0, 3);
					return true;
				}
			}
		}
		return false;
	}

	private void harvestCropAndReplant(World world, int x, int y, int z, Block block, int meta,
			boolean golden, EntityPlayer thrower) {
		ArrayList<ItemStack> drops = block.getDrops(world, x, y, z, meta, 0);
		if(drops != null && !drops.isEmpty()) {
			int wheat = 0;
			for(int i = 0; i < drops.size(); i++) {
				ItemStack st = drops.get(i);
				if(st != null && st.getItem() == Items.wheat) wheat += st.stackSize;
			}
			if(wheat > 0) {
				int totalWheat = golden ? wheat * 2 : wheat;
				if(thrower != null) {
					ModAchievements.addWheatHarvested(thrower, totalWheat);
				} else {
					ModAchievements.addWheatHarvestedNearby(world, this.posX, this.posY, this.posZ, 32.0D, totalWheat);
				}
			}
			deliverDropsToCenter(world, drops, golden);
		}

		// 原地补种（保留朝向、不破坏耕地与灵魂沙）
		if(block instanceof BlockCocoa) {
			world.setBlockMetadataWithNotify(x, y, z, meta & 3, 3);
		} else {
			world.setBlockMetadataWithNotify(x, y, z, 0, 3);
		}
	}

	/** 将收获的掉落物统一汇聚并合堆到雾气中心落点，方便一键拾取或在正下方放漏斗直收。 */
	private void deliverDropsToCenter(World world, List<ItemStack> drops, boolean golden) {
		if(drops == null || drops.isEmpty()) return;
		int mult = golden ? 2 : 1;
		int addedItems = 0;
		for(int m = 0; m < mult; m++) {
			for(int i = 0; i < drops.size(); i++) {
				ItemStack st = drops.get(i);
				if(st == null || st.stackSize <= 0) continue;
				addedItems += st.stackSize;
				spawnMergedAtCenter(world, st.copy());
			}
		}
		if(addedItems > 0 && !this.farmBomberAwarded) {
			this.totalHarvestedItems += addedItems;
			if(this.totalHarvestedItems >= ModAchievements.FARM_BOMBER_TARGET) {
				this.farmBomberAwarded = true;
				EntityPlayer thrower = resolveThrower();
				if(thrower != null) {
					ModAchievements.unlock(thrower, ModAchievements.farm_bomber);
				} else {
					ModAchievements.unlockNearby(world, this.posX, this.posY, this.posZ, 32.0D, ModAchievements.farm_bomber);
				}
			}
		}
	}

	private void spawnMergedAtCenter(World world, ItemStack stack) {
		double cx = this.posX;
		double cy = this.posY + 0.35D;
		double cz = this.posZ;

		// 优先合并到雾心已有的同类掉落物堆叠中，避免满地散落数百实体造成卡顿
		AxisAlignedBB mergeBox = AxisAlignedBB.getBoundingBox(
				cx - 1.35D, cy - 0.85D, cz - 1.35D,
				cx + 1.35D, cy + 1.15D, cz + 1.35D);
		@SuppressWarnings("unchecked")
		List<EntityItem> nearby = world.getEntitiesWithinAABB(EntityItem.class, mergeBox);
		if(nearby != null) {
			for(int i = 0; i < nearby.size() && stack.stackSize > 0; i++) {
				EntityItem existing = nearby.get(i);
				if(existing == null || existing.isDead) continue;
				ItemStack est = existing.getEntityItem();
				if(est == null || est.stackSize <= 0 || est.stackSize >= est.getMaxStackSize()) continue;
				if(est.getItem() == stack.getItem()
						&& est.getItemDamage() == stack.getItemDamage()
						&& ItemStack.areItemStackTagsEqual(est, stack)) {
					int add = Math.min(stack.stackSize, est.getMaxStackSize() - est.stackSize);
					if(add > 0) {
						ItemStack updated = est.copy();
						updated.stackSize += add;
						stack.stackSize -= add;
						existing.setEntityItemStack(updated);
						existing.age = 0;
					}
				}
			}
		}

		int maxStack = Math.max(1, stack.getMaxStackSize());
		while(stack.stackSize > 0) {
			int take = Math.min(stack.stackSize, maxStack);
			ItemStack piece = stack.copy();
			piece.stackSize = take;
			stack.stackSize -= take;

			double jx = (world.rand.nextDouble() - 0.5D) * 0.28D;
			double jz = (world.rand.nextDouble() - 0.5D) * 0.28D;
			EntityItem ent = new EntityItem(world, cx + jx, cy, cz + jz, piece);
			ent.motionX = 0.0D;
			ent.motionY = 0.06D;
			ent.motionZ = 0.0D;
			world.spawnEntityInWorld(ent);
		}
	}

	private void boostNearbyCultivationStations(boolean golden) {
		int cx = MathHelper.floor_double(this.posX);
		int cy = MathHelper.floor_double(this.posY);
		int cz = MathHelper.floor_double(this.posZ);
		int range = MathHelper.floor_double(this.getRadius()) + 2;

		for(int i = 0; i < this.worldObj.loadedTileEntityList.size(); i++) {
			Object obj = this.worldObj.loadedTileEntityList.get(i);
			if(!(obj instanceof TileEntityIndustrialCultivationStation)) continue;
			TileEntityIndustrialCultivationStation station = (TileEntityIndustrialCultivationStation) obj;
			if(station.isInvalid()) continue;
			if(Math.abs(station.xCoord - cx) > range
					|| Math.abs(station.zCoord - cz) > range
					|| Math.abs(station.yCoord - cy) > 8) {
				continue;
			}
			station.applyRipeningBomb(golden);
		}
	}

	private EntityPlayer resolveThrower() {
		if(this.throwerName == null || this.throwerName.isEmpty()) return null;
		return this.worldObj.getPlayerEntityByName(this.throwerName);
	}

	private void spawnClientMistParticles(int maxAge) {
		EntityPlayer me = MainRegistry.proxy.me();
		if(me != null && me.getDistanceSqToEntity(this) > 72.0D * 72.0D) return;

		boolean golden = this.isGolden();
		double radius = this.getRadius();
		int effectiveAge = Math.max(this.ticksExisted, this.getSyncedAge());
		float fade = MathHelper.clamp_float((maxAge - effectiveAge) / 60.0F, 0.25F, 1.0F);
		int puffs = Math.max(1, Math.round((golden ? 5 : 2) * fade));

		for(int i = 0; i < puffs; i++) {
			double angle = this.rand.nextDouble() * Math.PI * 2.0D;
			double dist = Math.sqrt(this.rand.nextDouble()) * radius;
			double px = this.posX + Math.cos(angle) * dist;
			double py = this.posY + 0.15D + this.rand.nextDouble() * (golden ? 2.4D : 1.7D);
			double pz = this.posZ + Math.sin(angle) * dist;

			int rgb;
			if(golden) {
				rgb = this.rand.nextBoolean() ? 0xE8C842 : 0x94E252;
			} else {
				rgb = this.rand.nextBoolean() ? 0x72D46E : 0x9AE88C;
			}

			NBTTagCompound fx = new NBTTagCompound();
			fx.setString("type", "tower");
			fx.setFloat("lift", golden ? 0.09F : 0.07F);
			fx.setFloat("base", golden ? 0.90F : 0.72F);
			fx.setFloat("max", golden ? 2.45F : 1.85F);
			fx.setInteger("life", (golden ? 50 : 42) + this.rand.nextInt(14));
			fx.setInteger("color", rgb);
			fx.setDouble("posX", px);
			fx.setDouble("posY", py);
			fx.setDouble("posZ", pz);
			MainRegistry.proxy.effectNT(fx);
		}

		// 作物增肥亮星 & 金坷垃金粉光点
		if(golden || (this.ticksExisted & 1) == 0) {
			int sparkles = golden ? 3 : 1;
			for(int i = 0; i < sparkles; i++) {
				double px = this.posX + (this.rand.nextDouble() * 2.0D - 1.0D) * radius;
				double py = this.posY + 0.3D + this.rand.nextDouble() * 1.6D;
				double pz = this.posZ + (this.rand.nextDouble() * 2.0D - 1.0D) * radius;
				this.worldObj.spawnParticle("happyVillager", px, py, pz, 0.0D, 0.03D, 0.0D);
				if(golden) {
					NBTTagCompound dust = new NBTTagCompound();
					dust.setString("type", "vanillaExt");
					dust.setString("mode", "colordust");
					dust.setDouble("posX", px);
					dust.setDouble("posY", py + 0.2D);
					dust.setDouble("posZ", pz);
					dust.setDouble("mX", (this.rand.nextDouble() - 0.5D) * 0.04D);
					dust.setDouble("mY", 0.04D);
					dust.setDouble("mZ", (this.rand.nextDouble() - 0.5D) * 0.04D);
					dust.setFloat("r", 1.0F);
					dust.setFloat("g", 0.85F);
					dust.setFloat("b", 0.20F);
					MainRegistry.proxy.effectNT(dust);
				}
			}
		}
	}

	@Override
	protected void readEntityFromNBT(NBTTagCompound nbt) {
		this.setGolden(nbt.getBoolean("golden"));
		float r = nbt.getFloat("radius");
		this.setRadius(r > 0.5F ? r : (this.isGolden() ? RADIUS_GOLDEN : RADIUS_NORMAL));
		int m = nbt.getInteger("maxAge");
		this.setMaxAge(m > 0 ? m : (this.isGolden() ? DURATION_GOLDEN : DURATION_NORMAL));
		this.ticksExisted = Math.max(0, nbt.getInteger("age"));
		this.setSyncedAge(this.ticksExisted);
		this.throwerName = nbt.getString("throwerName");
		this.totalHarvestedItems = nbt.getInteger("totalHarvested");
		this.farmBomberAwarded = nbt.getBoolean("farmBomberAwarded");
	}

	@Override
	protected void writeEntityToNBT(NBTTagCompound nbt) {
		nbt.setBoolean("golden", this.isGolden());
		nbt.setFloat("radius", this.getRadius());
		nbt.setInteger("maxAge", this.getMaxAge());
		nbt.setInteger("age", this.ticksExisted);
		if(this.throwerName != null && !this.throwerName.isEmpty()) {
			nbt.setString("throwerName", this.throwerName);
		}
		nbt.setInteger("totalHarvested", this.totalHarvestedItems);
		nbt.setBoolean("farmBomberAwarded", this.farmBomberAwarded);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public boolean canRenderOnFire() {
		return false;
	}

	@Override public void moveEntity(double x, double y, double z) { }
	@Override public void addVelocity(double x, double y, double z) { }
}
