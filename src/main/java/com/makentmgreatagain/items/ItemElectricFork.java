package com.makentmgreatagain.items;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

import com.hbm.handler.ability.IWeaponAbility;
import com.hbm.items.tool.ItemSwordAbilityPower;
import com.hbm.main.MainRegistry;
import com.hbm.util.BobMathUtil;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.europa.EntityAcidHoverboat;
import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.europa.entity.EntityEuropaFish;
import com.makentmgreatagain.europa.entity.EuropaFishSpawner;
import com.makentmgreatagain.init.ModAchievements;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.init.ModItems;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * 电叉：近战带电的叉，可在水中右键电鱼。
 *
 * 继承 HBM 的 ItemSwordAbilityPower（= ItemSword + IBatteryItem），因此免费拿到：
 *  - 电量存 NBT 的 "charge"、耐久条按电量显示、充电站可充；
 *  - hitEntity → canOperate(charge >= consumption) → 施加武器能力 → damageItem(1)，
 *    基类 setDamage 被重写成"扣 damage*consumption 的电"，所以近战每次命中正好 500 HE。
 *
 * 数值：容量 100k HE；近战 9 点伤害（武器 attackDamage 8 + 基础 1）+ 2 级震撼 + 500 HE；
 * 电鱼 5000 HE、冷却 20 秒、随机 1~3 条鱼。
 *
 * 代价：人泡在水里、又朝自己身边的水（轴向距离不超过 SELF_SHOCK_RANGE 格）放电时，
 * 电流顺着水回灌到自己身上 —— 一次穿甲伤害 SELF_SHOCK_DAMAGE 点（1.7.10 两点点一滴血，
 * 即整整 3 颗心），并解锁成就「酥酥麻麻」。
 */
public class ItemElectricFork extends ItemSwordAbilityPower {

	public static final int FISH_COST = 5_000;
	public static final int FISH_COOLDOWN = 400;         // 20 秒

	/** 自伤半径：目标水方块与玩家所在格的最近轴距离不超过这么多格，才算"电的是自己泡着的那摊水" */
	public static final int SELF_SHOCK_RANGE = 1;
	/** 自伤量：6 点 = 3 颗心 */
	public static final float SELF_SHOCK_DAMAGE = 6.0F;
	/** 欧罗巴强酸电解海水高导电自伤半径（3 格）与回灌伤害（4 颗心） */
	public static final int ACID_SEA_SHOCK_RANGE = 3;
	public static final float ACID_SEA_SHOCK_DAMAGE = 8.0F;
	/** 欧罗巴酸海电鱼所需的最小连片酸海水体格数（防止在家里倒 1 格水坑刷鱼） */
	public static final int ACID_SEA_MIN_CONNECTED_BLOCKS = 9;

	/**
	 * 水中放电回灌到玩家自己身上的伤害源。
	 * setDamageBypassesArmor() = 无视护甲减免（1.7.10 没有 setMagicDamage，穿甲就靠这个）。
	 */
	private static final DamageSource FORK_SELF_ZAP =
			new DamageSource("electricFork").setDamageBypassesArmor();

	private static final String TAG_FISH_CD_END = "forkFishCdEnd";

	@SideOnly(Side.CLIENT)
	private IIcon iconBase;

	public ItemElectricFork() {

		// 伤害 8 → 玩家实际出手 9（1.7.10 武器 attackDamage 额外 +1 基础）
		// 容量 100k，充/放电速率 1k，单次近战消耗 500
		super(8.0F, 0.0D, MainRegistry.tMatElec, 100_000L, 1_000L, 500L);

		this.setUnlocalizedName("electric_fork");
		this.setCreativeTab(ModCreativeTabs.TAB_GEAR);
		this.setRarity(EnumRarity.rare);
		// IWeaponAbility.STUN 的 level 下标即"级"：2 → durationAtLevel[2]=5 秒、减速+虚弱 amplifier 4
		this.addAbility(IWeaponAbility.STUN, 2);
	}

	/* ================= 右键：电鱼 ================= */

	@Override
	public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {

		if (canFish(stack, world, player)) {
			doFish(stack, world, player);
		}
		return stack;
	}

	/* ================= 电鱼 ================= */

	/** 冷却中、电量不足、或准星方向找不到水方块 → false */
	private boolean canFish(ItemStack stack, World world, EntityPlayer player) {

		if (getFishCooldown(stack, world) > 0) return false;
		if (getCharge(stack) < FISH_COST) return false;

		return findWaterInSight(world, player) != null;
	}

	private void doFish(ItemStack stack, World world, EntityPlayer player) {

		if (world.isRemote) return;                       // 只服务端结算

		int[] water = findWaterInSight(world, player);
		if (water == null) return;

		boolean isAcidSea = (ModBlocks.acid_nuclear_seawater != null
				&& world.getBlock(water[0], water[1], water[2]) == ModBlocks.acid_nuclear_seawater);

		if (isAcidSea && !hasConnectedAcidSea(world, water[0], water[1], water[2], ACID_SEA_MIN_CONNECTED_BLOCKS)) {
			ChatComponentTranslation msg = new ChatComponentTranslation("mnga.electric_fork.acid_too_small");
			msg.getChatStyle().setColor(EnumChatFormatting.YELLOW);
			player.addChatMessage(msg);
			return;
		}

		dischargeBattery(stack, FISH_COST);
		startFishCooldown(stack, world);

		// 先把自己电一下（坐在耐酸气垫船上不泡水完全安全）。放在抓鱼之前：就算被电死，鱼照样到手。
		if (isAcidSea) {
			if (isZappingOwnWater(world, player, water, ACID_SEA_SHOCK_RANGE)) {
				shockSelf(player, ACID_SEA_SHOCK_DAMAGE);
			}
			stunNearbyEuropaFish(world, player, water[0] + 0.5D, water[1] + 0.5D, water[2] + 0.5D);
			ModAchievements.unlock(player, ModAchievements.acid_sea_dredge);
		} else if (isZappingOwnWater(world, player, water, SELF_SHOCK_RANGE)) {
			shockSelf(player, SELF_SHOCK_DAMAGE);
		}

		int count = 1 + world.rand.nextInt(3);
		for (int i = 0; i < count; i++) {

			ItemStack fish = isAcidSea
					? randomEuropaFish(world, water[0], water[1], water[2], world.rand)
					: randomFish(world.rand);
			if (fish == null) continue;

			if (!player.inventory.addItemStackToInventory(fish.copy())) {
				player.dropPlayerItemWithRandomChoice(fish.copy(), false);
			}
		}
		player.inventoryContainer.detectAndSendChanges();

		world.playSoundEffect(water[0] + 0.5, water[1] + 0.5, water[2] + 0.5, "random.fizz",
				isAcidSea ? 1.25F : 1.0F, isAcidSea ? 0.85F : 0.6F);
	}

	/**
	 * 玩家是否正泡在自己电的那摊水里。两个条件都要满足：
	 * ① 身体浸在水中（isInWater，乘坐耐酸气垫船悬停水面视为绝缘安全）；
	 * ② 准星命中的那个水方块离玩家所在格在导电半径内。
	 */
	private boolean isZappingOwnWater(World world, EntityPlayer player, int[] water, int range) {

		if (!player.isInWater()) return false;
		if (player.ridingEntity instanceof EntityAcidHoverboat) return false;

		int dx = Math.abs(MathHelper.floor_double(player.posX) - water[0]);
		int dy = Math.abs(MathHelper.floor_double(player.posY) - water[1]);
		int dz = Math.abs(MathHelper.floor_double(player.posZ) - water[2]);

		return Math.max(dx, Math.max(dy, dz)) <= range;
	}

	/** 回灌自伤：穿甲伤害 + 一声"兹啦" + 解锁「酥酥麻麻」。只在服务端调用。 */
	private void shockSelf(EntityPlayer player, float damage) {

		player.attackEntityFrom(FORK_SELF_ZAP, damage);

		player.worldObj.playSoundEffect(player.posX, player.posY + 0.5D, player.posZ, "random.fizz", 1.0F, 1.6F);

		ModAchievements.unlock(player, ModAchievements.fork_shock);
	}

	/** 强酸导电扩散：顺带震晕落点周围 5.5 格内的真实欧罗巴原生鱼类。 */
	@SuppressWarnings("unchecked")
	private void stunNearbyEuropaFish(World world, EntityPlayer player, double cx, double cy, double cz) {
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				cx - 5.5D, cy - 4.0D, cz - 5.5D,
				cx + 5.5D, cy + 4.0D, cz + 5.5D);
		List<EntityEuropaFish> fishes = world.getEntitiesWithinAABB(EntityEuropaFish.class, box);
		if (fishes == null || fishes.isEmpty()) return;
		DamageSource src = DamageSource.causePlayerDamage(player);
		for (int i = 0; i < fishes.size(); i++) {
			EntityEuropaFish f = fishes.get(i);
			if (f == null || !f.isEntityAlive()) continue;
			f.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 60, 3));
			f.attackEntityFrom(src, 3.0F);
		}
	}

	/** 6 邻域轻量 BFS 校验是否为连片酸腐核海水（至多遍历 targetCount 格即停止，开销极低）。 */
	private boolean hasConnectedAcidSea(World world, int sx, int sy, int sz, int targetCount) {
		Block acid = ModBlocks.acid_nuclear_seawater;
		if (acid == null || world.getBlock(sx, sy, sz) != acid) return false;

		Queue<int[]> queue = new ArrayDeque<int[]>();
		Set<Long> visited = new HashSet<Long>();
		long startKey = packPos(sx, sy, sz);
		visited.add(Long.valueOf(startKey));
		queue.add(new int[] { sx, sy, sz });

		final int[][] dirs = new int[][] {
			{ 1, 0, 0 }, { -1, 0, 0 },
			{ 0, 0, 1 }, { 0, 0, -1 },
			{ 0, 1, 0 }, { 0, -1, 0 }
		};

		while (!queue.isEmpty() && visited.size() < targetCount) {
			int[] cur = queue.poll();
			for (int i = 0; i < dirs.length; i++) {
				int nx = cur[0] + dirs[i][0];
				int ny = cur[1] + dirs[i][1];
				int nz = cur[2] + dirs[i][2];
				if (ny < 1 || ny > 254) continue;
				long key = packPos(nx, ny, nz);
				if (visited.contains(Long.valueOf(key))) continue;
				if (!world.blockExists(nx, ny, nz)) continue;
				if (world.getBlock(nx, ny, nz) == acid) {
					visited.add(Long.valueOf(key));
					if (visited.size() >= targetCount) return true;
					queue.add(new int[] { nx, ny, nz });
				}
			}
		}
		return visited.size() >= targetCount;
	}

	private static long packPos(int x, int y, int z) {
		return (((long) x & 0x3FFFFFFL) << 38) | (((long) y & 0xFFFL) << 26) | ((long) z & 0x3FFFFFFL);
	}

	/**
	 * 欧罗巴酸腐核海水按海域特征加权电出 4 种「整条欧罗巴鱼」（绝不出原版鱼）：
	 * 火山/玄武岩区偏熔鳞铁鱼；深渊/深水区偏深渊毒鳗；浅海偏酸海灯鱼；中层开阔海偏酸雾鳐鱼；
	 * 任意海域均保底 ≥10% 概率可电出其余 3 种鱼。
	 */
	private ItemStack randomEuropaFish(World world, int wx, int wy, int wz, java.util.Random rand) {
		boolean volcanic = EuropaFishSpawner.isNearVolcanicHabitat(world, wx, wy, wz);
		boolean deep = (wy <= 36) || (wy > 14 && world.getBlock(wx, wy - 10, wz) == ModBlocks.acid_nuclear_seawater);
		boolean shallow = !deep && (wy >= EuropaLostMode.SEA_LEVEL - 10);

		int wFluorofin, wRay, wEel;
		if (volcanic) {
			wFluorofin = 18; wRay = 22; wEel = 12; // 铁鱼 48%
		} else if (deep) {
			wFluorofin = 16; wRay = 28; wEel = 44; // 铁鱼 12%
		} else if (shallow) {
			wFluorofin = 55; wRay = 23; wEel = 12; // 铁鱼 10%
		} else {
			wFluorofin = 32; wRay = 38; wEel = 18; // 铁鱼 12%
		}

		int roll = rand.nextInt(100);
		Item chosen;
		if (roll < wFluorofin) {
			chosen = ModItems.europa_whole_fluorofin;
		} else if (roll < wFluorofin + wRay) {
			chosen = ModItems.europa_whole_sulfur_ray;
		} else if (roll < wFluorofin + wRay + wEel) {
			chosen = ModItems.europa_whole_nitrosyl_eel;
		} else {
			chosen = ModItems.europa_whole_vent_chimera;
		}
		if (chosen == null) return null;
		return new ItemStack(chosen, 1);
	}

	private static boolean isFishableWaterBlock(Block b) {
		if (b == null) return false;
		return b.getMaterial() == Material.water
				|| (ModBlocks.acid_nuclear_seawater != null && b == ModBlocks.acid_nuclear_seawater);
	}

	/** 沿视线取样找水方块；找不到返回 null。玩家站在水里（未乘气垫船）时以自身格为准。 */
	private int[] findWaterInSight(World world, EntityPlayer player) {

		if (!(player.ridingEntity instanceof EntityAcidHoverboat)) {
			int bx = MathHelper.floor_double(player.posX);
			int bz = MathHelper.floor_double(player.posZ);
			int by = MathHelper.floor_double(player.posY);
			if (isFishableWaterBlock(world.getBlock(bx, by, bz))) return new int[] { bx, by, bz };
		}

		float yaw = player.rotationYaw;
		float pitch = player.rotationPitch;
		double ex = player.posX;
		double ey = player.posY + player.getEyeHeight();
		double ez = player.posZ;

		float f2 = MathHelper.cos(-yaw * 0.017453292F - (float) Math.PI);
		float f3 = MathHelper.sin(-yaw * 0.017453292F - (float) Math.PI);
		float f4 = -MathHelper.cos(-pitch * 0.017453292F);
		float f5 = MathHelper.sin(-pitch * 0.017453292F);
		double vx = f3 * f4;
		double vy = f5;
		double vz = f2 * f4;

		for (int step = 1; step <= 50; step++) {           // 0.25 格步进，共约 12.5 格射程

			double d = step * 0.25D;
			int sx = MathHelper.floor_double(ex + vx * d);
			int sy = MathHelper.floor_double(ey + vy * d);
			int sz = MathHelper.floor_double(ez + vz * d);

			Block b = world.getBlock(sx, sy, sz);
			if (isFishableWaterBlock(b)) return new int[] { sx, sy, sz };
			if (b.isOpaqueCube()) return null;   // 被实心方块挡住
		}
		return null;
	}

	/** 随机一条鱼（生鱼/生鲑鱼/小丑鱼/河豚），河豚稀有 */
	private ItemStack randomFish(java.util.Random rand) {

		int roll = rand.nextInt(100);
		int meta;
		if (roll < 40) meta = 0;          // 生鱼
		else if (roll < 75) meta = 1;    // 生鲑鱼
		else if (roll < 95) meta = 2;    // 小丑鱼
		else meta = 3;                    // 河豚

		return new ItemStack(Items.fish, 1, meta);
	}

	/* ================= 电鱼冷却 =================
	 *
	 * 冷却用"结束时刻"表示，只在放电那一 tick 写一次标签，之后靠世界时间差推算剩余量。
	 *
	 * 为什么不能每 tick 递减：Item.onUpdate 会对玩家背包（含快捷栏、副手）里的每个物品
	 * 每 tick 调一次。若在此处写 stackTagCompound，服务端的 Container.detectAndSendChanges
	 * 会因为 ItemStack.matches 含标签比较而每 tick 重发该槽位物品，客户端每 tick 换一个
	 * ItemStack 实例，手持物品的摆动/位置插值被反复打断 —— 表现就是拿在手里上下抽搐抖动。
	 * 顺带好处：倒计时与是否手持无关，收进背包、丢地上再捡起来都照常走。
	 */

	/** 剩余冷却 tick，由世界时间推算；未在冷却中返回 0 */
	public static int getFishCooldown(ItemStack stack, World world) {

		if (!stack.hasTagCompound() || world == null) return 0;

		long remain = stack.stackTagCompound.getLong(TAG_FISH_CD_END) - world.getTotalWorldTime();
		if (remain <= 0) return 0;

		// 钳制上限：换维度/读档后时间基准可能比结束时刻小很多，避免算出离谱的剩余值
		return (int) Math.min(remain, FISH_COOLDOWN);
	}

	/** 上锁：记录冷却结束的世界时刻。整个冷却期只写这一次标签。 */
	public static void startFishCooldown(ItemStack stack, World world) {

		if (stack.stackTagCompound == null) stack.stackTagCompound = new net.minecraft.nbt.NBTTagCompound();
		stack.stackTagCompound.setLong(TAG_FISH_CD_END, world.getTotalWorldTime() + FISH_COOLDOWN);
	}

	/* ================= 提示 ================= */

	@Override
	@SideOnly(Side.CLIENT)
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {

		//list.add(BobMathUtil.getShortNumber(getCharge(stack)) + " / " + BobMathUtil.getShortNumber(maxPower) + " HE");
		list.add(net.minecraft.util.StatCollector.translateToLocal("mnga.electric_fork.tip.fish"));

		int cd = getFishCooldown(stack, player != null ? player.worldObj : null);
		if (cd > 0) list.add(net.minecraft.util.StatCollector.translateToLocalFormatted("mnga.electric_fork.tip.cooldown", cd / 20));

		super.addInformation(stack, player, list, ext);
	}

	/* ================= 图标 ================= */

	@Override
	@SideOnly(Side.CLIENT)
	public void registerIcons(IIconRegister reg) {

		this.iconBase = reg.registerIcon(MakeNTMGreatAgain.MODID + ":Electric_fork");
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIconIndex(ItemStack stack) { return this.iconBase; }

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(ItemStack stack, int pass) { return this.iconBase; }

	@Override
	public boolean hasEffect(ItemStack stack) {
		return false;
	}
}
