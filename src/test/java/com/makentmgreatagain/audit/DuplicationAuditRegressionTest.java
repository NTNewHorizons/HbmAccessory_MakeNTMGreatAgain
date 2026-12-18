package com.makentmgreatagain.audit;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

import com.hbm.inventory.FluidContainer;
import com.hbm.inventory.FluidContainerRegistry;
import com.hbm.inventory.FluidStack;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.RecipesCommon.OreDictStack;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import com.hbm.inventory.recipes.loader.GenericRecipes;
import com.hbm.render.util.EnumSymbol;
import com.makentmgreatagain.blocks.BlockBrewVat;
import com.makentmgreatagain.blocks.BlockThrexSlab;
import com.makentmgreatagain.blocks.distill.DistillTowerStats;
import com.makentmgreatagain.brew.BrewData;
import com.makentmgreatagain.brew.BrewDrunkHandler;
import com.makentmgreatagain.brew.RecipeBlindBottle;
import com.makentmgreatagain.europa.BlockEelooDecor;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.items.ItemIndustrialBottle;
import com.makentmgreatagain.recipes.DistillTowerRecipes;
import com.makentmgreatagain.recipes.MergedRecipe;
import com.makentmgreatagain.tileentity.ModuleLargeChemicalFactory;
import com.makentmgreatagain.tileentity.TileEntityAdvancedAutocrafter;
import com.makentmgreatagain.tileentity.TileEntityBrewVat;
import com.makentmgreatagain.tileentity.TileEntityDistillTower;
import com.makentmgreatagain.tileentity.TileEntityLargeCentrifuge;

import api.hbm.fluidmk2.IFillableItem;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;

/**
 * 覆盖 MNGA 1.0.463 物品复制与异常增产审查报告中全部 7 项问题的独立回归测试。
 */
public final class DuplicationAuditRegressionTest {

	private static int passed = 0;

	private static FluidType fluidCrudePlatinum;
	private static Item itemPaper;
	private static Item itemSalt;
	private static Item itemCoalDust;
	private static Item itemFluoriteDust;
	private static Item itemFluoriteBlock;
	private static Item itemDyeResult;
	private static Item itemSandA;
	private static Item itemSandB;
	private static Item itemCement;
	private static Item itemGravel;
	private static Item itemDiamondDust;

	public static void main(String[] args) throws Exception {
		bootstrapMinimalRegistries();

		test1_LargeCentrifugeBarrelAndTankCapacity();
		test2_BrewVatIFillableItemActualDrainOnly();
		test3_SlabSilkTouchSingleVsDouble();
		test4_MergedRecipeOreDictAndOverlapSupport();
		test5_AdvancedAutocrafterRejectsNonMatchingOreFallback();
		test6_DistillTowerDeductsSolidBeforeFirstOutputAndPersists();
		test7_BlindBottleRelabelDoesNotSpawnExtraEmptyBottle();

		System.out.println("ALL " + passed + " AUDIT REGRESSION TESTS PASSED");
	}

	private static void bootstrapMinimalRegistries() throws Exception {
		// 0. 无头测试环境下预置 FMLRelaunchLog 并启动原版注册表（让 OreDictionary / CraftingManager 正常加载）
		Field fmlConf = cpw.mods.fml.relauncher.FMLRelaunchLog.class.getDeclaredField("configured");
		fmlConf.setAccessible(true);
		fmlConf.setBoolean(null, true);
		Field fmlMyLog = cpw.mods.fml.relauncher.FMLRelaunchLog.class.getDeclaredField("myLog");
		fmlMyLog.setAccessible(true);
		fmlMyLog.set(cpw.mods.fml.relauncher.FMLRelaunchLog.log,
				org.apache.logging.log4j.LogManager.getLogger("FML"));
		// 注入空 Loader 实例，使 GameData.addPrefix() 无需 LaunchClassLoader 即可完成原版方块/物品注册
		Field unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
		unsafeField.setAccessible(true);
		sun.misc.Unsafe unsafe = (sun.misc.Unsafe) unsafeField.get(null);
		Field loaderInst = cpw.mods.fml.common.Loader.class.getDeclaredField("instance");
		loaderInst.setAccessible(true);
		loaderInst.set(null, unsafe.allocateInstance(cpw.mods.fml.common.Loader.class));
		net.minecraft.init.Bootstrap.func_151354_b();

		// 1. 初始化所需流体（无需跑完整 Fluids.init()）
		if(Fluids.NONE == null) {
			Fluids.NONE = new FluidType("NONE", 0x888888, 0, 0, 0, EnumSymbol.NONE);
		}
		if(Fluids.WATER == null) {
			Fluids.WATER = new FluidType("WATER", 0x3333FF, 0, 0, 0, EnumSymbol.NONE);
		}
		if(Fluids.DIESEL == null) {
			Fluids.DIESEL = new FluidType("DIESEL", 0xF2B233, 0, 2, 0, EnumSymbol.NONE);
		}
		if(Fluids.ETHANOL == null) {
			Fluids.ETHANOL = new FluidType("ETHANOL", 0xE0E0A0, 0, 3, 0, EnumSymbol.NONE);
		}
		if(Fluids.BIOFUEL == null) {
			Fluids.BIOFUEL = new FluidType("BIOFUEL", 0x80B030, 0, 2, 0, EnumSymbol.NONE);
		}
		if(Fluids.UNSATURATEDS == null) {
			Fluids.UNSATURATEDS = new FluidType("UNSATURATEDS", 0xC08060, 0, 2, 0, EnumSymbol.NONE);
		}
		if(Fluids.PERFLUOROMETHYL == null) {
			Fluids.PERFLUOROMETHYL = new FluidType("PERFLUOROMETHYL", 0x3399AA, 0, 0, 0, EnumSymbol.NONE);
		}
		if(Fluids.PERFLUOROMETHYL_COLD == null) {
			Fluids.PERFLUOROMETHYL_COLD = new FluidType("PERFLUOROMETHYL_COLD", 0x66CCEE, 0, 0, 0, EnumSymbol.NONE);
		}
		if(Fluids.XPJUICE == null) {
			Fluids.XPJUICE = new FluidType("XPJUICE", 0x77FF33, 0, 0, 0, EnumSymbol.NONE);
		}
		if(Fluids.ENDERJUICE == null) {
			Fluids.ENDERJUICE = new FluidType("ENDERJUICE", 0x116655, 0, 0, 0, EnumSymbol.NONE);
		}
		if(Fluids.CONCRETE == null) {
			Fluids.CONCRETE = new FluidType("CONCRETE", 0x999999, 0, 0, 0, EnumSymbol.NONE);
		}
		fluidCrudePlatinum = new FluidType("TEST_CRUDE_PLATINUM", 0xE0A840, 0, 0, 0, EnumSymbol.NONE);

		// 2. 初始化 HBM 与附属最小物品实例
		com.hbm.items.ModItems.fluid_tank_full = registerDummyItem("test:fluid_tank_full", 5001);
		com.hbm.items.ModItems.fluid_tank_empty = registerDummyItem("test:fluid_tank_empty", 5002);
		com.hbm.items.ModItems.fluid_tank_lead_full = registerDummyItem("test:fluid_tank_lead_full", 5003);
		com.hbm.items.ModItems.fluid_tank_lead_empty = registerDummyItem("test:fluid_tank_lead_empty", 5004);
		com.hbm.items.ModItems.fluid_barrel_full = registerDummyItem("test:fluid_barrel_full", 5005);
		com.hbm.items.ModItems.fluid_barrel_empty = registerDummyItem("test:fluid_barrel_empty", 5006);

		itemPaper = Items.paper;
		itemSalt = registerDummyItem("mnga:powder_salt", 5011);
		com.makentmgreatagain.init.ModItems.powder_salt = itemSalt;

		ItemIndustrialBottle bottle = new ItemIndustrialBottle();
		Item.itemRegistry.addObject(5012, "mnga:industrial_bottle", bottle);
		com.makentmgreatagain.init.ModItems.industrial_bottle = bottle;

		itemCoalDust = registerDummyItem("test:powder_coal", 5020);
		itemFluoriteDust = registerDummyItem("test:fluorite", 5021);
		itemFluoriteBlock = registerDummyItem("test:block_fluorite", 5022);
		itemDyeResult = registerDummyItem("test:dye_result", 5023);
		itemSandA = registerDummyItem("test:sand_a", 5024);
		itemSandB = registerDummyItem("test:sand_b", 5025);
		itemCement = registerDummyItem("test:cement", 5026);
		itemGravel = registerDummyItem("test:gravel", 5027);
		itemDiamondDust = registerDummyItem("test:powder_diamond", 5028);

		// 3. 注册流体容器到 HBM FluidContainerRegistry（普通桶 16,000 mB，通用罐 1,000 mB，铅罐 1,000 mB）
		FluidContainerRegistry.clearRegistry();
		registerStandardContainers(fluidCrudePlatinum);
		registerStandardContainers(Fluids.DIESEL);
		registerStandardContainers(Fluids.PERFLUOROMETHYL_COLD);

		// 4. 注册 TileEntity 映射以支持 NBT 序列化测试
		TileEntity.addMapping(TileEntityDistillTower.class, "test_mnga_distill_tower");
	}

	private static Item registerDummyItem(String regName, int id) {
		Item item = new Item().setUnlocalizedName(regName);
		Item.itemRegistry.addObject(id, regName, item);
		return item;
	}

	private static void registerStandardContainers(FluidType type) {
		int id = type.getID();
		FluidContainerRegistry.registerContainer(new FluidContainer(
				new ItemStack(com.hbm.items.ModItems.fluid_tank_lead_full, 1, id),
				new ItemStack(com.hbm.items.ModItems.fluid_tank_lead_empty, 1),
				type, 1_000));
		FluidContainerRegistry.registerContainer(new FluidContainer(
				new ItemStack(com.hbm.items.ModItems.fluid_tank_full, 1, id),
				new ItemStack(com.hbm.items.ModItems.fluid_tank_empty, 1),
				type, 1_000));
		FluidContainerRegistry.registerContainer(new FluidContainer(
				new ItemStack(com.hbm.items.ModItems.fluid_barrel_full, 1, id),
				new ItemStack(com.hbm.items.ModItems.fluid_barrel_empty, 1),
				type, 16_000));
	}

	private static void setStaticField(Class<?> cls, String name, Object value) throws Exception {
		Field f = cls.getDeclaredField(name);
		f.setAccessible(true);
		Field modField = Field.class.getDeclaredField("modifiers");
		modField.setAccessible(true);
		modField.setInt(f, f.getModifiers() & ~java.lang.reflect.Modifier.FINAL);
		f.set(null, value);
	}

	/** 1. 大型离心机装桶/卸桶按注册容量结算（普通桶 16,000 mB，通用罐 1,000 mB），余量不足禁产满桶 */
	private static void test1_LargeCentrifugeBarrelAndTankCapacity() throws Exception {
		Method fillOut = TileEntityLargeCentrifuge.class.getDeclaredMethod("fillOutputCanisters");
		fillOut.setAccessible(true);
		Method handleIn = TileEntityLargeCentrifuge.class.getDeclaredMethod("handleCanisterInput");
		handleIn.setAccessible(true);

		TileEntityLargeCentrifuge te = new TileEntityLargeCentrifuge();
		te.tanksOut[0].setTankType(fluidCrudePlatinum);
		te.tanksOut[0].setFill(4_000);
		te.slots[TileEntityLargeCentrifuge.SLOT_FLUID_CAN] = new ItemStack(com.hbm.items.ModItems.fluid_barrel_empty, 4);

		// 4,000 mB 不足 16,000 mB，必须禁止生成满桶
		fillOut.invoke(te);
		check(te.slots[TileEntityLargeCentrifuge.SLOT_FILLED] == null, "1a: 余量不足16000时不应生成满流体桶");
		check(te.tanksOut[0].getFill() == 4_000, "1a: 余量不足时输出罐存量不应变化");
		check(te.slots[TileEntityLargeCentrifuge.SLOT_FLUID_CAN].stackSize == 4, "1a: 空桶不应被消耗");

		// 补到 20,000 mB：装 1 个满桶应扣 16,000 mB，剩余 4,000 mB
		te.tanksOut[0].setFill(20_000);
		fillOut.invoke(te);
		check(te.tanksOut[0].getFill() == 4_000, "1b: 装1个普通流体桶应扣除16000mB，实际剩=" + te.tanksOut[0].getFill());
		ItemStack filledBarrel = te.slots[TileEntityLargeCentrifuge.SLOT_FILLED];
		check(filledBarrel != null && filledBarrel.getItem() == com.hbm.items.ModItems.fluid_barrel_full
				&& filledBarrel.stackSize == 1 && filledBarrel.getItemDamage() == fluidCrudePlatinum.getID(),
				"1b: 应产出1个对应流体的满流体桶");

		// 把这 1 个满桶反向卸入第二台离心机：应完整入账 16,000 mB，零损耗、零复制
		TileEntityLargeCentrifuge te2 = new TileEntityLargeCentrifuge();
		te2.slots[TileEntityLargeCentrifuge.SLOT_CAN_IN] = filledBarrel.copy();
		handleIn.invoke(te2);
		check(te2.tankIn.getTankType() == fluidCrudePlatinum && te2.tankIn.getFill() == 16_000,
				"1c: 卸出1个满流体桶应入账16000mB，实际=" + te2.tankIn.getFill());
		check(te2.slots[TileEntityLargeCentrifuge.SLOT_CAN_IN] == null, "1c: 满桶应已清空");
		check(te2.slots[TileEntityLargeCentrifuge.SLOT_CAN_OUT] != null
				&& te2.slots[TileEntityLargeCentrifuge.SLOT_CAN_OUT].getItem() == com.hbm.items.ModItems.fluid_barrel_empty,
				"1c: 应返还1个空流体桶");

		// 余量仅 4,000 mB 空间时放入 16,000 mB 满桶：必须拒收防止吞液
		te2.tankIn.setFill(TileEntityLargeCentrifuge.TANK_CAP - 4_000);
		te2.slots[TileEntityLargeCentrifuge.SLOT_CAN_IN] = filledBarrel.copy();
		te2.slots[TileEntityLargeCentrifuge.SLOT_CAN_OUT] = null;
		handleIn.invoke(te2);
		check(te2.tankIn.getFill() == TileEntityLargeCentrifuge.TANK_CAP - 4_000, "1d: 目标罐剩余空间不足16000时不得卸桶");
		check(te2.slots[TileEntityLargeCentrifuge.SLOT_CAN_IN] != null, "1d: 拒收时满桶应保留");

		// 通用流体罐（1,000 mB）装卸仍按 1,000 mB 守恒
		te.slots[TileEntityLargeCentrifuge.SLOT_FLUID_CAN] = new ItemStack(com.hbm.items.ModItems.fluid_tank_empty, 4);
		te.slots[TileEntityLargeCentrifuge.SLOT_FILLED] = null;
		for(int k = 0; k < 4; k++) fillOut.invoke(te);
		check(te.tanksOut[0].getFill() == 0, "1e: 4个通用流体罐应扣净4000mB");
		check(te.slots[TileEntityLargeCentrifuge.SLOT_FILLED].stackSize == 4, "1e: 应产出4个满通用流体罐");

		passed++;
	}

	/** 模拟 ItemGunChemthrower：单次 tryEmpty 最多转出 50 mB */
	private static final class MockChemthrower extends Item implements IFillableItem {
		private final FluidType type;
		private final int transferCap;

		MockChemthrower(FluidType type, int transferCap) {
			this.type = type;
			this.transferCap = transferCap;
		}

		@Override public boolean acceptsFluid(FluidType t, ItemStack stack) { return false; }
		@Override public int tryFill(FluidType t, int amount, ItemStack stack) { return amount; }
		@Override public boolean providesFluid(FluidType t, ItemStack stack) { return t == type && getFill(stack) > 0; }
		@Override public FluidType getFirstFluidType(ItemStack stack) { return getFill(stack) > 0 ? type : Fluids.NONE; }

		@Override
		public int getFill(ItemStack stack) {
			return stack.hasTagCompound() ? stack.stackTagCompound.getInteger("fill") : 0;
		}

		void setFill(ItemStack stack, int v) {
			if(!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
			stack.stackTagCompound.setInteger("fill", v);
		}

		@Override
		public int tryEmpty(FluidType t, int amount, ItemStack stack) {
			int cur = getFill(stack);
			int take = Math.min(Math.min(cur, amount), transferCap);
			setFill(stack, cur - take);
			return take;
		}
	}

	/** 2. 酒桶交互严格按 IFillableItem.tryEmpty() 实际转出量入账，拒收时不扣容器 */
	private static void test2_BrewVatIFillableItemActualDrainOnly() throws Exception {
		// 跳过 BrewRegistry.init() 里依赖完整原版注册表的静态物品扫描
		Field initField = com.makentmgreatagain.brew.BrewRegistry.class.getDeclaredField("initialized");
		initField.setAccessible(true);
		initField.setBoolean(null, true);

		Method handleContainer = BlockBrewVat.class.getDeclaredMethod(
				"tryHandleHbmFluidContainer", World.class, int.class, int.class, int.class,
				EntityPlayer.class, ItemStack.class, TileEntityBrewVat.class);
		handleContainer.setAccessible(true);

		MockChemthrower gun = new MockChemthrower(Fluids.DIESEL, 50);
		ItemStack held = new ItemStack(gun, 1);
		gun.setFill(held, 3_000);

		TileEntityBrewVat vat = new TileEntityBrewVat();
		// 连续倒入 8 次：每次只应从喷射器扣 50 mB、酒桶进 50 mB，总量恒为 3,000 mB
		for(int i = 0; i < 8; i++) {
			boolean ok = (Boolean) handleContainer.invoke(null, null, 0, 0, 0, null, held, vat);
			check(ok, "2a: 第" + (i + 1) + "次倒入应成功");
			int total = gun.getFill(held) + vat.fillMb;
			check(total == 3_000, "2a: 第" + (i + 1) + "次后总流体应守恒为3000mB，实际=" + total);
		}
		check(gun.getFill(held) == 2_600, "2b: 喷射器应剩2600mB，实际=" + gun.getFill(held));
		check(vat.fillMb == 400, "2b: 酒桶应仅入账400mB，实际=" + vat.fillMb);

		// 酒桶封盖时拒收：双方存量保持不变
		vat.sealed = true;
		boolean blockedSealed = (Boolean) handleContainer.invoke(null, null, 0, 0, 0, null, held, vat);
		check(!blockedSealed, "2c: 封盖酒桶应拒收");
		check(gun.getFill(held) == 2_600 && vat.fillMb == 400, "2c: 封盖拒收时双方存量均不应改变");

		// 酒桶接近满容量（剩 30 mB 空间）：仅扣 30 mB、入账 30 mB，且满后再次点击拒收
		vat.sealed = false;
		vat.fillMb = TileEntityBrewVat.MAX_CAPACITY - 30;
		boolean partialOk = (Boolean) handleContainer.invoke(null, null, 0, 0, 0, null, held, vat);
		check(partialOk, "2d: 剩余30mB空间时应允许部分倒入");
		check(vat.fillMb == TileEntityBrewVat.MAX_CAPACITY, "2d: 酒桶应恰好满8000mB");
		check(gun.getFill(held) == 2_570, "2d: 喷射器应只扣30mB剩2570mB，实际=" + gun.getFill(held));

		boolean blockedFull = (Boolean) handleContainer.invoke(null, null, 0, 0, 0, null, held, vat);
		check(!blockedFull && gun.getFill(held) == 2_570, "2e: 满桶后应拒收且不扣喷射器");

		passed++;
	}

	/** 3. Threx 与三种 Eeloo 台阶 createStackedBlock 按单双层分别返回 1 / 2 */
	private static void test3_SlabSilkTouchSingleVsDouble() throws Exception {
		BlockThrexSlab threxSingle = new BlockThrexSlab(false);
		BlockThrexSlab threxDouble = new BlockThrexSlab(true);
		ModBlocks.threx_slab = threxSingle;
		ModBlocks.threx_double_slab = threxDouble;

		BlockEelooDecor.BlockEelooSlab rockSingle = new BlockEelooDecor.BlockEelooSlab(false, 0, "eeloo_rock_slab", "eeloo_rock", 1.5F);
		BlockEelooDecor.BlockEelooSlab rockDouble = new BlockEelooDecor.BlockEelooSlab(true, 0, "eeloo_rock_double_slab", "eeloo_rock", 1.5F);
		ModBlocks.eeloo_rock_slab = rockSingle;
		ModBlocks.eeloo_rock_double_slab = rockDouble;

		BlockEelooDecor.BlockEelooSlab cobbleSingle = new BlockEelooDecor.BlockEelooSlab(false, 1, "eeloo_cobble_slab", "eeloo_cobble", 2.0F);
		BlockEelooDecor.BlockEelooSlab cobbleDouble = new BlockEelooDecor.BlockEelooSlab(true, 1, "eeloo_cobble_double_slab", "eeloo_cobble", 2.0F);
		ModBlocks.eeloo_cobblestone_slab = cobbleSingle;
		ModBlocks.eeloo_cobblestone_double_slab = cobbleDouble;

		BlockEelooDecor.BlockEelooSlab brickSingle = new BlockEelooDecor.BlockEelooSlab(false, 2, "eeloo_brick_slab", "eeloo_brick", 1.5F);
		BlockEelooDecor.BlockEelooSlab brickDouble = new BlockEelooDecor.BlockEelooSlab(true, 2, "eeloo_brick_double_slab", "eeloo_brick", 1.5F);
		ModBlocks.eeloo_stone_bricks_slab = brickSingle;
		ModBlocks.eeloo_stone_bricks_double_slab = brickDouble;

		registerBlockItem(2001, "mnga:threx_slab", threxSingle);
		registerBlockItem(2002, "mnga:eeloo_rock_slab", rockSingle);
		registerBlockItem(2003, "mnga:eeloo_cobble_slab", cobbleSingle);
		registerBlockItem(2004, "mnga:eeloo_brick_slab", brickSingle);

		assertSlabPair("Threx", threxSingle, threxDouble);
		assertSlabPair("EelooRock", rockSingle, rockDouble);
		assertSlabPair("EelooCobble", cobbleSingle, cobbleDouble);
		assertSlabPair("EelooBricks", brickSingle, brickDouble);

		passed++;
	}

	private static void registerBlockItem(int id, String name, Block block) {
		Block.blockRegistry.addObject(id, name, block);
		Item.itemRegistry.addObject(id, name, new ItemBlock(block));
	}

	private static void assertSlabPair(String tag, Block singleSlab, Block doubleSlab) throws Exception {
		Method createStacked = Block.class.getDeclaredMethod("createStackedBlock", int.class);
		createStacked.setAccessible(true);

		Item expectedItem = Item.getItemFromBlock(singleSlab);
		ItemStack bottom = (ItemStack) createStacked.invoke(singleSlab, 0);
		ItemStack top = (ItemStack) createStacked.invoke(singleSlab, 8);
		ItemStack dbl = (ItemStack) createStacked.invoke(doubleSlab, 0);

		check(bottom != null && bottom.getItem() == expectedItem && bottom.stackSize == 1,
				"3:" + tag + " 下半砖应返回1个单层台阶，实际=" + (bottom != null ? bottom.stackSize : -1));
		check(top != null && top.getItem() == expectedItem && top.stackSize == 1,
				"3:" + tag + " 上半砖应返回1个单层台阶，实际=" + (top != null ? top.stackSize : -1));
		check(dbl != null && dbl.getItem() == expectedItem && dbl.stackSize == 2,
				"3:" + tag + " 双层砖应返回2个单层台阶，实际=" + (dbl != null ? dbl.stackSize : -1));
	}

	/** 4. 大化工 MF 多配方合并：矿辞原料按名累加且不串类，并校验重叠槽位不重复计数 */
	private static void test4_MergedRecipeOreDictAndOverlapSupport() throws Exception {
		OreDictionary.registerOre("testSand", new ItemStack(itemSandA));
		OreDictionary.registerOre("testSand", new ItemStack(itemSandB));
		OreDictionary.registerOre("testDiamondDust", new ItemStack(itemDiamondDust));
		OreDictionary.registerOre("testAltSameHead", new ItemStack(itemSandA));

		GenericRecipes set = new GenericRecipes() {
			@Override public int inputItemLimit() { return 16; }
			@Override public int inputFluidLimit() { return 8; }
			@Override public int outputItemLimit() { return 8; }
			@Override public int outputFluidLimit() { return 8; }
			@Override public String getFileName() { return "test"; }
			@Override public GenericRecipe instantiateRecipe(String name) { return new GenericRecipe(name); }
			@Override public void registerDefaults() {}
		};

		GenericRecipe rConcrete = new GenericRecipe("chem.concrete").setup(100, 100)
				.inputItems(new ComparableStack(itemCement, 1), new ComparableStack(itemGravel, 8), new OreDictStack("testSand", 8))
				.inputFluids(new FluidStack(Fluids.WATER, 2_000))
				.outputItems(new ItemStack(itemFluoriteBlock, 16));
		GenericRecipe rLiquidConk = new GenericRecipe("chem.liquidconk").setup(100, 100)
				.inputItems(new ComparableStack(itemCement, 1), new ComparableStack(itemGravel, 8), new OreDictStack("testSand", 8))
				.inputFluids(new FluidStack(Fluids.WATER, 2_000))
				.outputFluids(new FluidStack(Fluids.CONCRETE, 16_000));

		GenericRecipe rEnderA = new GenericRecipe("chem.epearl").setup(100, 300)
				.inputItems(new OreDictStack("testDiamondDust", 1))
				.inputFluids(new FluidStack(Fluids.XPJUICE, 500))
				.outputFluids(new FluidStack(Fluids.ENDERJUICE, 100));
		GenericRecipe rEnderB = new GenericRecipe("mixer.epearl").setup(100, 300)
				.inputItems(new OreDictStack("testDiamondDust", 1))
				.inputFluids(new FluidStack(Fluids.XPJUICE, 500))
				.outputFluids(new FluidStack(Fluids.ENDERJUICE, 100));

		GenericRecipe rOtherOre = new GenericRecipe("test.other_ore").setup(100, 100)
				.inputItems(new OreDictStack("testAltSameHead", 4))
				.outputItems(new ItemStack(itemDyeResult, 1));
		GenericRecipe rExactDiamond = new GenericRecipe("test.exact_diamond").setup(100, 100)
				.inputItems(new ComparableStack(itemDiamondDust, 1))
				.outputItems(new ItemStack(itemDyeResult, 1));

		set.register(rConcrete);
		set.register(rLiquidConk);
		set.register(rEnderA);
		set.register(rEnderB);
		set.register(rOtherOre);
		set.register(rExactDiamond);

		// 4a. 两种顺序合并平滑混凝土与液态混凝土：沙子合计 16（非 8），原配方未污染
		for(String[] order : new String[][] {
				{ "chem.concrete", "chem.liquidconk" },
				{ "chem.liquidconk", "chem.concrete" }
		}) {
			GenericRecipe merged = MergedRecipe.merge(set, order);
			check(merged != null && merged.inputItem != null && merged.inputItem.length == 3,
					"4a: 合并后应有3种物品输入");
			int sandNeed = 0;
			for(AStack st : merged.inputItem) {
				if(st instanceof OreDictStack && "testSand".equals(((OreDictStack) st).name)) {
					sandNeed += st.stacksize;
				}
			}
			check(sandNeed == 16, "4a: 合并沙子需求应为16，实际=" + sandNeed);
		}
		check(rConcrete.inputItem[2].stacksize == 8 && rLiquidConk.inputItem[2].stacksize == 8,
				"4a: 合并不得修改静态原配方中的 stacksize");

		// 4b. 两个末影液配方合并：钻石粉应为 2（16 倍并行需 32）
		GenericRecipe mergedEnder = MergedRecipe.merge(set, new String[] { "chem.epearl", "mixer.epearl" });
		check(mergedEnder != null && mergedEnder.inputItem.length == 1
				&& mergedEnder.inputItem[0] instanceof OreDictStack
				&& mergedEnder.inputItem[0].stacksize == 2,
				"4b: 合并末影液钻石粉需求应为2，实际=" + (mergedEnder != null ? mergedEnder.inputItem[0].stacksize : -1));

		// 4c. 不同矿辞名即便首个候选物品相同也不得错误合并
		GenericRecipe mergedDiffOre = MergedRecipe.merge(set, new String[] { "chem.concrete", "test.other_ore" });
		check(mergedDiffOre != null && mergedDiffOre.inputItem.length == 4,
				"4c: 不同矿辞名 testSand 与 testAltSameHead 不应误合并，实际项数=" + mergedDiffOre.inputItem.length);

		// 4d. OreDictStack + ComparableStack 指向同种物品时，supportsMF 必须按槽位余量试扣（1 份钻石粉不足以同时满足 1+1）
		GenericRecipe mergedMixed = MergedRecipe.merge(set, new String[] { "chem.epearl", "test.exact_diamond" });
		ItemStack[] slots = new ItemStack[32];
		slots[0] = new ItemStack(itemDiamondDust, 1);
		FluidTank[] inTanks = new FluidTank[8];
		FluidTank[] outTanks = new FluidTank[8];
		for(int i = 0; i < 8; i++) {
			inTanks[i] = new FluidTank(Fluids.XPJUICE, 16_000);
			inTanks[i].setFill(4_000);
			outTanks[i] = new FluidTank(Fluids.NONE, 16_000);
		}
		ModuleLargeChemicalFactory mod = new ModuleLargeChemicalFactory(0, null, slots, inTanks, outTanks, 0, 16);
		Method supportsMF = ModuleLargeChemicalFactory.class.getDeclaredMethod("supportsMF", GenericRecipe.class, int.class);
		supportsMF.setAccessible(true);
		boolean enoughWith1 = (Boolean) supportsMF.invoke(mod, mergedMixed, 1);
		check(!enoughWith1, "4d: 仅1份钻石粉不应满足 OreDictStack(1)+ComparableStack(1) 共2份需求");
		slots[0] = new ItemStack(itemDiamondDust, 2);
		boolean enoughWith2 = (Boolean) supportsMF.invoke(mod, mergedMixed, 1);
		check(enoughWith2, "4d: 2份钻石粉应满足 OreDictStack(1)+ComparableStack(1) 需求");

		passed++;
	}

	/** 5. 高级自动工作台拒绝不合配方的共享矿辞替代物，且实际配方匹配失败/空结果/异常时绝不复制样板产出 */
	@SuppressWarnings("unchecked")
	private static void test5_AdvancedAutocrafterRejectsNonMatchingOreFallback() throws Exception {
		OreDictionary.registerOre("dye", new ItemStack(itemCoalDust));
		OreDictionary.registerOre("dye", new ItemStack(itemFluoriteDust));

		ItemStack[] nineFluorite = new ItemStack[9];
		Arrays.fill(nineFluorite, new ItemStack(itemFluoriteDust));
		IRecipe fluoriteRecipe = new ShapedRecipes(3, 3, nineFluorite, new ItemStack(itemFluoriteBlock, 1));
		IRecipe dyeOreRecipe = new ShapedOreRecipe(new ItemStack(itemDyeResult, 1), "D", 'D', "dye");

		List<IRecipe> recipes = CraftingManager.getInstance().getRecipeList();
		recipes.add(fluoriteRecipe);
		recipes.add(dyeOreRecipe);

		TileEntityAdvancedAutocrafter te = new TileEntityAdvancedAutocrafter();
		te.useOreDict = true;
		te.power = 100_000L;
		te.slots[TileEntityAdvancedAutocrafter.SLOT_SAMPLE] = new ItemStack(itemFluoriteBlock, 1);
		te.ensureRecipesUpToDate();

		// 5a. 开启矿辞时，固定氟石粉配方绝不允许煤粉入槽
		check(!te.matchesGridSlot(0, new ItemStack(itemCoalDust)), "5a: 固定氟石块配方不应因共享 dye 矿辞接受煤粉");
		check(te.matchesGridSlot(0, new ItemStack(itemFluoriteDust)), "5a: 氟石块配方应接受氟石粉");

		// 5b. 即使强行写入 9 份煤粉，computeResult 也必须返回 null，且绝不产出氟石块、不扣煤粉
		Method computeResult = TileEntityAdvancedAutocrafter.class.getDeclaredMethod(
				"computeResult", TileEntityAdvancedAutocrafter.ParsedRecipe.class);
		computeResult.setAccessible(true);

		for(int i = 0; i < 9; i++) {
			te.slots[TileEntityAdvancedAutocrafter.SLOT_INPUT_START + i] = new ItemStack(itemCoalDust, 1);
		}
		ItemStack forged = (ItemStack) computeResult.invoke(te, te.getCurrentRecipe());
		check(forged == null, "5b: 9份煤粉调用 computeResult 必须返回 null，不得回退复制样板产物");

		// 5c. 正常 9 份氟石粉可正确产出 1 个氟石块
		for(int i = 0; i < 9; i++) {
			te.slots[TileEntityAdvancedAutocrafter.SLOT_INPUT_START + i] = new ItemStack(itemFluoriteDust, 1);
		}
		ItemStack valid = (ItemStack) computeResult.invoke(te, te.getCurrentRecipe());
		check(valid != null && valid.getItem() == itemFluoriteBlock && valid.stackSize == 1,
				"5c: 9份氟石粉应正常产出1个氟石块");

		// 5d. 真正的矿辞配方（ShapedOreRecipe "dye"）开启矿辞时依然正常接受煤粉
		te.setInventorySlotContents(TileEntityAdvancedAutocrafter.SLOT_SAMPLE, new ItemStack(itemDyeResult, 1));
		check(te.matchesGridSlot(0, new ItemStack(itemCoalDust)), "5d: 真正的矿辞配方应正常接受煤粉");
		te.slots[TileEntityAdvancedAutocrafter.SLOT_INPUT_START] = new ItemStack(itemCoalDust, 1);
		for(int i = 1; i < 9; i++) te.slots[TileEntityAdvancedAutocrafter.SLOT_INPUT_START + i] = null;
		ItemStack dyeOut = (ItemStack) computeResult.invoke(te, te.getCurrentRecipe());
		check(dyeOut != null && dyeOut.getItem() == itemDyeResult, "5d: 矿辞配方应正常合成产出");

		// 5e. 配方抛异常或返回 null 时严禁回退复制样板产物
		IRecipe throwingRecipe = new IRecipe() {
			@Override public boolean matches(InventoryCrafting inv, World w) { throw new RuntimeException("boom"); }
			@Override public ItemStack getCraftingResult(InventoryCrafting inv) { return null; }
			@Override public int getRecipeSize() { return 1; }
			@Override public ItemStack getRecipeOutput() { return new ItemStack(itemFluoriteBlock, 1); }
		};
		Object[] pat = new Object[9];
		pat[0] = new ItemStack(itemFluoriteDust);
		TileEntityAdvancedAutocrafter.ParsedRecipe brokenParsed =
				new TileEntityAdvancedAutocrafter.ParsedRecipe(throwingRecipe, new ItemStack(itemFluoriteBlock, 1), pat);
		te.slots[TileEntityAdvancedAutocrafter.SLOT_INPUT_START] = new ItemStack(itemFluoriteDust, 1);
		check(computeResult.invoke(te, brokenParsed) == null, "5e: 配方抛异常时 computeResult 必须返回 null");

		recipes.remove(fluoriteRecipe);
		recipes.remove(dyeOreRecipe);
		passed++;
	}

	/** 6. 精馏塔在首次液相产出前先扣固体原料，并持久化已扣料状态与批次进度，中断/重载既不漏扣也不重扣 */
	private static void test6_DistillTowerDeductsSolidBeforeFirstOutputAndPersists() throws Exception {
		DistillTowerRecipes.invalidate();
		DistillTowerRecipes.ensureInit();

		Method tickDistill = TileEntityDistillTower.class.getDeclaredMethod("tickDistillProcess", boolean.class);
		tickDistill.setAccessible(true);

		TileEntityDistillTower te = createReadyEthanolTower();
		te.tanks[0].setTankType(Fluids.ETHANOL);
		te.tanks[0].setFill(1_000);
		te.slots[TileEntityDistillTower.SLOT_SOLID_IN] = new ItemStack(itemSalt, 2);

		// 跑 50 tick（每 tick 10 mB → 恰好处理 500 mB 乙醇）
		for(int t = 0; t < 50; t++) {
			tickDistill.invoke(te, false);
		}
		check(te.progress == 500, "6a: 50t后进度应为500，实际=" + te.progress);
		check(te.slots[TileEntityDistillTower.SLOT_SOLID_IN] != null
				&& te.slots[TileEntityDistillTower.SLOT_SOLID_IN].stackSize == 1,
				"6a: 首次液相产出前应已扣除1份盐粉，剩余应为1");

		// 模拟报告中的中断手法：在 500 mB 时抽走剩余全部盐粉，空转 1 tick，再经过 NBT 存盘重载，然后放回盐粉跑完剩余 500 mB
		ItemStack pulledSalt = te.slots[TileEntityDistillTower.SLOT_SOLID_IN];
		te.slots[TileEntityDistillTower.SLOT_SOLID_IN] = null;

		// 空盐槽时因本批盐粉已预付，允许继续处理本批剩余；若同时模拟断电 1 tick 再重载
		long savedPower = te.power;
		te.power = 0L;
		tickDistill.invoke(te, false);
		check(te.progress == 500, "6b: 断电中断后已付料批次进度应保留为500，实际=" + te.progress);

		NBTTagCompound tag = new NBTTagCompound();
		te.writeToNBT(tag);
		TileEntityDistillTower reloaded = new TileEntityDistillTower();
		reloaded.readFromNBT(tag);
		reloaded.power = savedPower;
		reloaded.temperature = 180.0F;
		reloaded.slots[TileEntityDistillTower.SLOT_SOLID_IN] = pulledSalt; // 放回原来的第 2 份盐粉

		// 再跑 50 tick 处理完剩余 500 mB
		for(int t = 0; t < 50; t++) {
			tickDistill.invoke(reloaded, false);
		}
		check(reloaded.tanks[0].getFill() == 0, "6c: 1000mB乙醇应全部处理完毕");
		check(reloaded.tanks[1].getFill() == 700, "6c: 生物燃料应为700mB，实际=" + reloaded.tanks[1].getFill());
		check(reloaded.tanks[2].getFill() == 150, "6c: 不饱和烃应为150mB，实际=" + reloaded.tanks[2].getFill());
		check(reloaded.tanks[3].getFill() == 100, "6c: 水应为100mB，实际=" + reloaded.tanks[3].getFill());
		check(reloaded.slots[TileEntityDistillTower.SLOT_SOLID_IN] != null
				&& reloaded.slots[TileEntityDistillTower.SLOT_SOLID_IN].stackSize == 1,
				"6c: 重载并完成本批后总计只应消耗1份盐粉（不漏扣、不重扣），剩余应为1");
		check(reloaded.progress == 0, "6c: 整批完成后进度应归零");

		// 拿走第 2 份盐粉、再注入 1,000 mB 乙醇：无盐粉时绝不能开工或产出任何液体
		reloaded.slots[TileEntityDistillTower.SLOT_SOLID_IN] = null;
		reloaded.tanks[0].setFill(1_000);
		for(int t = 0; t < 10; t++) {
			tickDistill.invoke(reloaded, false);
		}
		check(reloaded.tanks[0].getFill() == 1_000 && reloaded.tanks[1].getFill() == 700,
				"6d: 新批次缺少盐粉时不得消耗乙醇或产出任何馏分");

		passed++;
	}

	private static TileEntityDistillTower createReadyEthanolTower() {
		TileEntityDistillTower te = new TileEntityDistillTower();
		te.assembled = true;
		te.chemicalMode = true;
		te.vacuumEnabled = false;
		te.stats = new DistillTowerStats();
		te.stats.sizeX = 5;
		te.stats.sizeY = 8;
		te.stats.sizeZ = 5;
		te.stats.reboilerCount = 1;
		te.stats.reboilerPower = 1.0F;
		te.stats.effectiveStages = 8.0F;
		te.stats.refluxBalance = 1.0F;
		te.power = TileEntityDistillTower.MAX_POWER;
		te.temperature = 180.0F;
		return te;
	}

	/** 7. 满酒瓶贴标不额外返还空瓶，循环 3 轮净增 0 空瓶；常规消耗酒液的配方仍正常返还空瓶 */
	private static void test7_BlindBottleRelabelDoesNotSpawnExtraEmptyBottle() {
		RecipeBlindBottle recipe = new RecipeBlindBottle();
		BrewDrunkHandler handler = new BrewDrunkHandler();

		BrewData data = new BrewData();
		data.autoName = "测试威士忌";
		data.abv = 45.0F;
		data.score = 82.0F;
		data.color = 0xD99A3B;

		ItemStack bottle = ItemIndustrialBottle.createFilled(data);
		int extraEmptyBottles = 0;

		for(int round = 0; round < 3; round++) {
			InventoryCrafting inv = new InventoryCrafting(new Container() {
				@Override public boolean canInteractWith(EntityPlayer p) { return true; }
			}, 3, 3);
			inv.setInventorySlotContents(0, bottle);
			inv.setInventorySlotContents(1, new ItemStack(itemPaper, 1));

			check(recipe.matches(inv, null), "7a: 第" + (round + 1) + "轮应匹配贴标配方");
			ItemStack crafted = recipe.getCraftingResult(inv);
			check(ItemIndustrialBottle.isBlind(crafted), "7a: 产物应为无标满瓶");

			// 精确复现 Minecraft 1.7.10 SlotCrafting.onPickupFromSlot 执行顺序：
			// 先触发 ItemCraftedEvent，再逐格 decrStackSize(1) 并检查 hasContainerItem/getContainerItem
			handler.onItemCrafted(new PlayerEvent.ItemCraftedEvent(null, crafted, inv));

			for(int i = 0; i < inv.getSizeInventory(); i++) {
				ItemStack ing = inv.getStackInSlot(i);
				if(ing == null) continue;
				inv.decrStackSize(i, 1);
				if(ing.getItem().hasContainerItem(ing)) {
					ItemStack container = ing.getItem().getContainerItem(ing);
					if(container != null) {
						extraEmptyBottles += container.stackSize;
					}
				}
			}

			// 倒入空酒桶清除无标状态后再用 1 个空瓶舀回（净变化 0 空瓶）
			TileEntityBrewVat vat = new TileEntityBrewVat();
			check(vat.pourFilledBottle(BrewData.fromStack(crafted), "tester"), "7b: 无标满瓶应能倒入空酒桶");
			check(vat.fillMb == 1_000, "7b: 酒液总量应恒为1000mB");
			bottle = vat.scoopBottle("tester");
			check(ItemIndustrialBottle.isFilled(bottle) && !ItemIndustrialBottle.isBlind(bottle),
					"7b: 从酒桶舀回后应恢复有标满瓶");
		}

		check(extraEmptyBottles == 0, "7c: 连续3轮贴标额外返还空瓶应为0，实际=" + extraEmptyBottles);

		// 验证非贴标常规消耗（如燃料/其他合成配方）依然保留返还空瓶行为
		ItemStack normalBottle = ItemIndustrialBottle.createFilled(data);
		check(normalBottle.getItem().hasContainerItem(normalBottle), "7d: 常规消耗场景满瓶仍应有空瓶容器");
		ItemStack emptyBack = normalBottle.getItem().getContainerItem(normalBottle);
		check(emptyBack != null && emptyBack.getItem() == com.makentmgreatagain.init.ModItems.industrial_bottle
				&& !ItemIndustrialBottle.isFilled(emptyBack) && emptyBack.stackSize == 1,
				"7d: 常规消耗场景应返还1个空酒瓶");

		passed++;
	}

	private static void check(boolean cond, String msg) {
		if(!cond) throw new AssertionError("FAIL: " + msg);
	}

	private DuplicationAuditRegressionTest() {}
}
