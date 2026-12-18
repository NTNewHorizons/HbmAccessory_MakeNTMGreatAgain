package com.makentmgreatagain.audit;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.hbm.inventory.FluidContainerRegistry;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.machine.IItemFluidIdentifier;
import com.hbm.render.util.EnumSymbol;
import com.makentmgreatagain.container.ContainerHybridCatalyticFractionTower;
import com.makentmgreatagain.container.ContainerIndustrialGasTurbine;
import com.makentmgreatagain.europa.BlockLimestoneStalagmite;
import com.makentmgreatagain.europa.BlockSilicateStalactite;
import com.makentmgreatagain.europa.ItemAcidCarboy;
import com.makentmgreatagain.forgesword.ForgeMaterialRegistry;
import com.makentmgreatagain.forgesword.ForgeSwordItems;
import com.makentmgreatagain.forgesword.ItemAlloyBillet;
import com.makentmgreatagain.forgesword.ItemCustomForgeSword;
import com.makentmgreatagain.forgesword.ItemForgingHammer;
import com.makentmgreatagain.forgesword.ItemSwordPart;
import com.makentmgreatagain.forgesword.SwordPartType;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.init.ModFluids;
import com.makentmgreatagain.tileentity.TileEntityAlloyShredder;
import com.makentmgreatagain.tileentity.TileEntityAtomicProbe;
import com.makentmgreatagain.tileentity.TileEntityHybridCatalyticFractionTower;
import com.makentmgreatagain.tileentity.TileEntityIndustrialCultivationStation;
import com.makentmgreatagain.tileentity.TileEntityIndustrialGasTurbine;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 覆盖 MNGA 1.0.463 第二轮审查报告（README4.md）中全部 10 项问题的独立回归测试。
 */
public final class Round2AuditRegressionTest {

	private static int passed = 0;
	private static sun.misc.Unsafe unsafe;

	public static void main(String[] args) throws Exception {
		bootstrap();

		test1_AlloyShredderPreservesScrapNbt();
		test2_ForgingHammerNoDoubleToolRepair();
		test3_AtomicProbeNbtExtractAndRecoveryBuffer();
		test4_SilicateStalactiteNoFortuneSelfDupe();
		test5_LimestoneStalagmiteConsistentSingleSettlement();
		test6_CultivationStationFertilizerQueueNoOverwrite();
		test7_ReloadReRegistersSpecialContainers();
		test8_ForgeSwordPartSwapDoesNotEraseWear();
		test9_GasTurbineShiftClickRoutesDieselIdToFuelSlot();
		test10_HybridFractionTowerShiftClickRoutesCatalystToCatalystSlot();

		System.out.println("ALL " + passed + " ROUND-2 AUDIT REGRESSION TESTS PASSED");
	}

	private static void bootstrap() throws Exception {
		Field fmlConf = cpw.mods.fml.relauncher.FMLRelaunchLog.class.getDeclaredField("configured");
		fmlConf.setAccessible(true);
		fmlConf.setBoolean(null, true);
		Field fmlMyLog = cpw.mods.fml.relauncher.FMLRelaunchLog.class.getDeclaredField("myLog");
		fmlMyLog.setAccessible(true);
		fmlMyLog.set(cpw.mods.fml.relauncher.FMLRelaunchLog.log,
				org.apache.logging.log4j.LogManager.getLogger("FML"));

		Field unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
		unsafeField.setAccessible(true);
		unsafe = (sun.misc.Unsafe) unsafeField.get(null);

		Field loaderInst = cpw.mods.fml.common.Loader.class.getDeclaredField("instance");
		loaderInst.setAccessible(true);
		loaderInst.set(null, unsafe.allocateInstance(cpw.mods.fml.common.Loader.class));

		net.minecraft.init.Bootstrap.func_151354_b();

		if(Fluids.NONE == null) Fluids.NONE = new FluidType("NONE", 0x888888, 0, 0, 0, EnumSymbol.NONE);
		if(Fluids.WATER == null) Fluids.WATER = new FluidType("WATER", 0x3333FF, 0, 0, 0, EnumSymbol.NONE);
		if(Fluids.DIESEL == null) Fluids.DIESEL = new FluidType("DIESEL", 0xF2B233, 0, 2, 0, EnumSymbol.NONE);
		if(Fluids.GAS == null) Fluids.GAS = new FluidType("GAS", 0xFFDD66, 0, 3, 0, EnumSymbol.NONE);
		if(Fluids.LUBRICANT == null) Fluids.LUBRICANT = new FluidType("LUBRICANT", 0xC89020, 0, 1, 0, EnumSymbol.NONE);
		if(Fluids.CARBONDIOXIDE == null) Fluids.CARBONDIOXIDE = new FluidType("CARBONDIOXIDE", 0xAAAAAA, 0, 0, 0, EnumSymbol.NONE);

		TileEntity.addMapping(TileEntityAtomicProbe.class, "test_atomic_probe");
		TileEntity.addMapping(TileEntityIndustrialCultivationStation.class, "test_cultivation_station");
	}

	private static Item registerDummyItem(String regName, int id) {
		Item item = new Item().setUnlocalizedName(regName);
		Item.itemRegistry.addObject(id, regName, item);
		return item;
	}

	/** 1. 高级粉碎机均分/收拢保留铸造废料 NBT（amount=8 不得被抹除变成 72，也不得与不同 amount 合并） */
	private static void test1_AlloyShredderPreservesScrapNbt() {
		Item scrapItem = registerDummyItem("test:casting_scrap", 6001);
		ItemStack scrap8A = new ItemStack(scrapItem, 1, 3);
		NBTTagCompound tag8 = new NBTTagCompound();
		tag8.setInteger("amount", 8);
		scrap8A.setTagCompound(tag8);

		ItemStack scrap8B = scrap8A.copy();
		ItemStack scrap72 = new ItemStack(scrapItem, 1, 3);
		NBTTagCompound tag72 = new NBTTagCompound();
		tag72.setInteger("amount", 72);
		scrap72.setTagCompound(tag72);

		TileEntityAlloyShredder te = new TileEntityAlloyShredder();
		te.slots[0] = scrap8A;
		te.slots[1] = scrap8B;
		te.slots[2] = scrap72;

		// 1a. 开启均分 redistribute()
		te.redistribute();
		int count8 = 0, count72 = 0, countMissingNbt = 0;
		for(int i = TileEntityAlloyShredder.SLOT_INPUT_START; i <= TileEntityAlloyShredder.SLOT_INPUT_END; i++) {
			ItemStack st = te.slots[i];
			if(st == null) continue;
			if(!st.hasTagCompound() || !st.getTagCompound().hasKey("amount")) {
				countMissingNbt += st.stackSize;
			} else if(st.getTagCompound().getInteger("amount") == 8) {
				count8 += st.stackSize;
			} else if(st.getTagCompound().getInteger("amount") == 72) {
				count72 += st.stackSize;
			}
		}
		check(countMissingNbt == 0 && count8 == 2 && count72 == 1,
				"1a: redistribute 后应保留 2×(amount=8) 与 1×(amount=72)，丢失NBT=" + countMissingNbt);

		// 1b. 关闭均分 compactInput()
		te.compactInput();
		count8 = 0; count72 = 0; countMissingNbt = 0;
		int occupied = 0;
		for(int i = TileEntityAlloyShredder.SLOT_INPUT_START; i <= TileEntityAlloyShredder.SLOT_INPUT_END; i++) {
			ItemStack st = te.slots[i];
			if(st == null) continue;
			occupied++;
			if(!st.hasTagCompound() || !st.getTagCompound().hasKey("amount")) {
				countMissingNbt += st.stackSize;
			} else if(st.getTagCompound().getInteger("amount") == 8) {
				count8 += st.stackSize;
			} else if(st.getTagCompound().getInteger("amount") == 72) {
				count72 += st.stackSize;
			}
		}
		check(occupied == 2 && countMissingNbt == 0 && count8 == 2 && count72 == 1,
				"1b: compactInput 后应合并为 2 格(2×amount=8, 1×amount=72)，实际格数=" + occupied);

		passed++;
	}

	/** 2. 铸造锤禁用双工具合成修复，同时制坯仍仅扣 1 点耐久 */
	private static void test2_ForgingHammerNoDoubleToolRepair() {
		ItemForgingHammer hammer = new ItemForgingHammer();
		Item.itemRegistry.addObject(6002, "mnga:forging_hammer_test", hammer);
		check(!hammer.isRepairable(), "2a: 铸造锤必须调用 setNoRepair() 禁用双工具合成修复");

		InventoryCrafting inv = new InventoryCrafting(new Container() {
			@Override public boolean canInteractWith(EntityPlayer p) { return true; }
		}, 3, 3);
		inv.setInventorySlotContents(0, new ItemStack(hammer, 1, 10));
		inv.setInventorySlotContents(1, new ItemStack(hammer, 1, 10));
		ItemStack repairOut = CraftingManager.getInstance().findMatchingRecipe(inv, null);
		check(repairOut == null, "2b: 两把铸造锤放合成格不得产生修复产物");

		// 正常作为容器物品参与制坯：仍返还原锤且只扣 1 点耐久
		ItemStack h = new ItemStack(hammer, 1, 5);
		check(hammer.hasContainerItem(h), "2c: 铸造锤制坯时仍应保持 hasContainerItem=true");
		ItemStack after = hammer.getContainerItem(h);
		check(after != null && after.getItem() == hammer && after.getItemDamage() == 6,
				"2c: 制坯后返还铸造锤应只多扣1点耐久(5->6)");

		passed++;
	}

	/** 仅允许抽取、拒绝外部插入的模拟容器（模拟发送区已满的物品传送器） */
	private static final class ExtractOnlyInventory implements ISidedInventory {
		final ItemStack[] slots;
		ExtractOnlyInventory(int size) { this.slots = new ItemStack[size]; }
		@Override public int getSizeInventory() { return slots.length; }
		@Override public ItemStack getStackInSlot(int i) { return slots[i]; }
		@Override public ItemStack decrStackSize(int i, int amt) {
			if(slots[i] == null) return null;
			if(slots[i].stackSize <= amt) { ItemStack s = slots[i]; slots[i] = null; return s; }
			return slots[i].splitStack(amt);
		}
		@Override public ItemStack getStackInSlotOnClosing(int i) { return null; }
		@Override public void setInventorySlotContents(int i, ItemStack s) { slots[i] = s; }
		@Override public String getInventoryName() { return "extract_only"; }
		@Override public boolean hasCustomInventoryName() { return false; }
		@Override public int getInventoryStackLimit() { return 64; }
		@Override public void markDirty() {}
		@Override public boolean isUseableByPlayer(EntityPlayer p) { return true; }
		@Override public void openInventory() {}
		@Override public void closeInventory() {}
		@Override public boolean isItemValidForSlot(int i, ItemStack s) { return false; }
		@Override public int[] getAccessibleSlotsFromSide(int side) {
			int[] a = new int[slots.length];
			for(int i = 0; i < slots.length; i++) a[i] = i;
			return a;
		}
		@Override public boolean canInsertItem(int i, ItemStack s, int side) { return false; }
		@Override public boolean canExtractItem(int i, ItemStack s, int side) { return true; }
	}

	/** 3. 物品投送探头按精确 Item+meta+NBT 规划/计数/抽取，退回失败余量进持久恢复缓冲不丢货 */
	private static void test3_AtomicProbeNbtExtractAndRecoveryBuffer() throws Exception {
		ItemStack normalIron = new ItemStack(Items.iron_ingot, 1);
		ItemStack renamedIron = new ItemStack(Items.iron_ingot, 1);
		renamedIron.setStackDisplayName("SpecialIngot");

		// 3a. 源箱：槽0=普通铁锭，槽1=改名铁锭；目标箱：所有槽满，仅1格为63个改名铁锭
		final ExtractOnlyInventory srcInv = new ExtractOnlyInventory(2);
		srcInv.slots[0] = normalIron.copy();
		srcInv.slots[1] = renamedIron.copy();

		final InventoryBasic dstInv = new InventoryBasic("dst", false, 2);
		dstInv.setInventorySlotContents(0, new ItemStack(Items.apple, 64));
		ItemStack dstStack = renamedIron.copy();
		dstStack.stackSize = 63;
		dstInv.setInventorySlotContents(1, dstStack);

		// 用轻量匿名子类覆写 getHostInventory/getSecondChest 避免依赖完整 World
		class TestProbe extends TileEntityAtomicProbe {
			IInventory host;
			TestProbe(IInventory host, boolean isRecv) { this.host = host; this.isReceiver = isRecv; }
			@Override public ForgeDirection getFacing() { return ForgeDirection.UP; }
			// 利用反射测私有方法前，借 World=null 时覆盖 getHostInventory 不行（private），因此通过伪 World 提供 TE
		}

		// 构造一个极简 FakeWorld 挂接容器 TE 与探头 TE
		final Map<String, TileEntity> teMap = new HashMap<String, TileEntity>();
		World fakeWorld = allocateFakeWorld(teMap, null);

		class InvTE extends TileEntity implements ISidedInventory {
			final IInventory delegate;
			InvTE(IInventory d) { this.delegate = d; }
			@Override public int getSizeInventory() { return delegate.getSizeInventory(); }
			@Override public ItemStack getStackInSlot(int i) { return delegate.getStackInSlot(i); }
			@Override public ItemStack decrStackSize(int i, int c) { return delegate.decrStackSize(i, c); }
			@Override public ItemStack getStackInSlotOnClosing(int i) { return delegate.getStackInSlotOnClosing(i); }
			@Override public void setInventorySlotContents(int i, ItemStack s) { delegate.setInventorySlotContents(i, s); }
			@Override public String getInventoryName() { return delegate.getInventoryName(); }
			@Override public boolean hasCustomInventoryName() { return delegate.hasCustomInventoryName(); }
			@Override public int getInventoryStackLimit() { return delegate.getInventoryStackLimit(); }
			@Override public boolean isUseableByPlayer(EntityPlayer p) { return true; }
			@Override public void openInventory() {}
			@Override public void closeInventory() {}
			@Override public boolean isItemValidForSlot(int i, ItemStack s) { return delegate.isItemValidForSlot(i, s); }
			@Override public int[] getAccessibleSlotsFromSide(int side) {
				if(delegate instanceof ISidedInventory) return ((ISidedInventory) delegate).getAccessibleSlotsFromSide(side);
				int[] a = new int[delegate.getSizeInventory()];
				for(int i = 0; i < a.length; i++) a[i] = i;
				return a;
			}
			@Override public boolean canInsertItem(int i, ItemStack s, int side) {
				return !(delegate instanceof ISidedInventory) || ((ISidedInventory) delegate).canInsertItem(i, s, side);
			}
			@Override public boolean canExtractItem(int i, ItemStack s, int side) {
				return !(delegate instanceof ISidedInventory) || ((ISidedInventory) delegate).canExtractItem(i, s, side);
			}
		}

		TileEntityAtomicProbe sender = new TileEntityAtomicProbe();
		sender.setWorldObj(fakeWorld);
		sender.xCoord = 0; sender.yCoord = 65; sender.zCoord = 0;
		sender.isReceiver = false;
		sender.whitelist = true;
		sender.matchNbt = true;
		sender.filters[0] = renamedIron.copy();

		TileEntityAtomicProbe receiver = new TileEntityAtomicProbe();
		receiver.setWorldObj(fakeWorld);
		receiver.xCoord = 5; receiver.yCoord = 65; receiver.zCoord = 0;
		receiver.isReceiver = true;

		// getFacing() meta=1(UP) -> attachDir=DOWN -> host at y-1=64
		teMap.put("0,64,0", new InvTE(srcInv));
		teMap.put("5,64,0", new InvTE(dstInv));
		teMap.put("0,65,0", sender);
		teMap.put("5,65,0", receiver);

		Method planMethod = TileEntityAtomicProbe.class.getDeclaredMethod("planTransferTo", TileEntityAtomicProbe.class);
		planMethod.setAccessible(true);
		Object plan = planMethod.invoke(sender, receiver);
		check(plan != null, "3a: 应规划出改名铁锭传输计划");

		Field fSample = plan.getClass().getDeclaredField("sample");
		Field fCount = plan.getClass().getDeclaredField("count");
		Field fExact = plan.getClass().getDeclaredField("exact");
		fSample.setAccessible(true); fCount.setAccessible(true); fExact.setAccessible(true);

		Field pSample = TileEntityAtomicProbe.class.getDeclaredField("pendingSample");
		Field pCount = TileEntityAtomicProbe.class.getDeclaredField("pendingCount");
		Field pExact = TileEntityAtomicProbe.class.getDeclaredField("pendingExact");
		pSample.setAccessible(true); pCount.setAccessible(true); pExact.setAccessible(true);
		pSample.set(sender, fSample.get(plan));
		pCount.set(sender, fCount.get(plan));
		pExact.set(sender, fExact.get(plan));

		Method execMethod = TileEntityAtomicProbe.class.getDeclaredMethod("executeDirectTransfer", TileEntityAtomicProbe.class);
		execMethod.setAccessible(true);
		execMethod.invoke(sender, receiver);

		// 普通铁锭必须原地留在源箱槽0，改名铁锭被精准抽出并叠入目标箱变成 64 个
		check(srcInv.slots[0] != null && srcInv.slots[0].getItem() == Items.iron_ingot
				&& !srcInv.slots[0].hasDisplayName() && srcInv.slots[0].stackSize == 1,
				"3a: 槽0的普通铁锭绝不应被误抽走");
		check(srcInv.slots[1] == null, "3a: 槽1的改名铁锭应已抽出");
		check(dstInv.getStackInSlot(1).stackSize == 64, "3a: 目标箱改名铁锭应叠至64");
		check(sender.recoveryBuffer.isEmpty(), "3a: 正常入箱时恢复缓冲应为空");

		// 3b. 模拟目标插入失败 + 源容器拒绝回填（ExtractOnlyInventory）：余量必须进持久恢复缓冲且可经 NBT 保存并重投
		srcInv.slots[1] = renamedIron.copy();
		// 构造一个谎称有空间但 insert 返回原物品的“半途塞满”接收箱，复现规划后目标拒收的竞态
		TileEntityAtomicProbe rejectReceiver = new TileEntityAtomicProbe() {
			@Override public int computeAcceptRoom(ItemStack sample, int requested) { return requested; }
			@Override public ItemStack insertIntoHost(ItemStack stack) { return stack; }
		};
		rejectReceiver.setWorldObj(fakeWorld);
		rejectReceiver.isReceiver = true;

		pSample.set(sender, renamedIron.copy());
		pCount.set(sender, 1);
		pExact.set(sender, false);
		execMethod.invoke(sender, rejectReceiver);

		check(srcInv.slots[1] == null, "3b: 物品已从源容器抽出");
		check(sender.recoveryBuffer.size() == 1
				&& sender.recoveryBuffer.get(0).stackSize == 1
				&& ItemStack.areItemStackTagsEqual(sender.recoveryBuffer.get(0), renamedIron),
				"3b: 退回源容器失败的改名铁锭必须存入持久恢复缓冲，绝不能吞货");

		// NBT 存档/重载后恢复缓冲完整保留
		NBTTagCompound tag = new NBTTagCompound();
		sender.writeToNBT(tag);
		TileEntityAtomicProbe reloaded = new TileEntityAtomicProbe();
		reloaded.readFromNBT(tag);
		check(reloaded.recoveryBuffer.size() == 1
				&& reloaded.recoveryBuffer.get(0).stackSize == 1
				&& ItemStack.areItemStackTagsEqual(reloaded.recoveryBuffer.get(0), renamedIron),
				"3c: 恢复缓冲经 NBT 重载后必须完整保留");

		// 当源容器恢复可写入（换成普通可写入容器）时，flushRecoveryBuffer 自动归还，总数守恒
		InventoryBasic writableHost = new InventoryBasic("writable", false, 4);
		teMap.put("0,64,0", new InvTE(writableHost));
		reloaded.setWorldObj(fakeWorld);
		reloaded.xCoord = 0; reloaded.yCoord = 65; reloaded.zCoord = 0;
		reloaded.flushRecoveryBuffer();
		check(reloaded.recoveryBuffer.isEmpty(), "3d: flushRecoveryBuffer 后缓冲应清空");
		check(writableHost.getStackInSlot(0) != null
				&& writableHost.getStackInSlot(0).stackSize == 1
				&& ItemStack.areItemStackTagsEqual(writableHost.getStackInSlot(0), renamedIron),
				"3d: 物品应完整归还容器，总数守恒");

		passed++;
	}

	/** 4. 硅酸盐钟乳柱不受时运增产（任何时运等级均只掉 1 个自身） */
	private static void test4_SilicateStalactiteNoFortuneSelfDupe() {
		BlockSilicateStalactite blk = new BlockSilicateStalactite();
		Random rng = new Random(42L);
		for(int fortune = 0; fortune <= 5; fortune++) {
			for(int meta = 0; meta <= 2; meta++) {
				for(int trial = 0; trial < 30; trial++) {
					int qty = blk.quantityDropped(meta, fortune, rng);
					check(qty == 1, "4: 硅酸盐钟乳柱(meta=" + meta + ", fortune=" + fortune + ")应恒掉1个，实际=" + qty);
				}
			}
		}
		passed++;
	}

	/** 5. 石灰石笋挖尖顶、挖下段、挖掉支撑三种途径均严格结算 1 次（矿物掉 1 次、拟态刷 1 只石魔） */
	private static void test5_LimestoneStalagmiteConsistentSingleSettlement() throws Exception {
		com.hbm.items.ModItems.powder_calcium = registerDummyItem("test:powder_calcium", 6010);
		com.hbm.items.ModItems.fluorite = registerDummyItem("test:fluorite", 6011);

		final int[] golemSpawns = new int[1];
		final int[] itemDrops = new int[1];

		final Map<String, Block> blocks = new HashMap<String, Block>();
		final Map<String, Integer> metas = new HashMap<String, Integer>();

		// 轻量假 World：真实模拟 setBlock/setBlockToAir + 6 邻格 onNeighborBlockChange 级联通知与实体生成计数
		final World simWorld = allocateBlockSimWorld(blocks, metas, golemSpawns, itemDrops);

		BlockLimestoneStalagmite stalagmite = new BlockLimestoneStalagmite() {
			@Override
			public void dropBlockAsItemWithChance(World w, int x, int y, int z, int m, float chance, int fortune) {
				ArrayList<ItemStack> drops = getDrops(w, x, y, z, m, fortune);
				if(!drops.isEmpty()) itemDrops[0]++;
			}
		};
		ModBlocks.limestone_stalagmite = stalagmite;

		// 5a. 真矿物石笋：挖尖顶 / 挖下段 / 挖支撑 -> 均严格结算 1 次掉落
		for(int mode = 0; mode < 3; mode++) {
			blocks.clear(); metas.clear(); golemSpawns[0] = 0; itemDrops[0] = 0;
			setSimBlock(blocks, metas, 0, 63, 0, Blocks.stone, 0);
			setSimBlock(blocks, metas, 0, 64, 0, stalagmite, BlockLimestoneStalagmite.META_MINERAL_BOTTOM);
			setSimBlock(blocks, metas, 0, 65, 0, stalagmite, BlockLimestoneStalagmite.META_MINERAL_TOP);

			if(mode == 0) { // 挖尖顶
				int m = simWorld.getBlockMetadata(0, 65, 0);
				boolean ok = stalagmite.removedByPlayer(simWorld, null, 0, 65, 0, true);
				if(ok) stalagmite.dropBlockAsItemWithChance(simWorld, 0, 65, 0, m, 1.0F, 0);
			} else if(mode == 1) { // 挖下段
				int m = simWorld.getBlockMetadata(0, 64, 0);
				boolean ok = stalagmite.removedByPlayer(simWorld, null, 0, 64, 0, true);
				if(ok) stalagmite.dropBlockAsItemWithChance(simWorld, 0, 64, 0, m, 1.0F, 0);
			} else { // 挖掉支撑块
				simWorld.setBlockToAir(0, 63, 0);
			}
			check(itemDrops[0] == 1 && golemSpawns[0] == 0,
					"5a: 矿物石笋 mode=" + mode + " 应精确结算1次掉落、0石魔，实际drops=" + itemDrops[0] + " golems=" + golemSpawns[0]);
			check(simWorld.getBlock(0, 64, 0) == Blocks.air && simWorld.getBlock(0, 65, 0) == Blocks.air,
					"5a: mode=" + mode + " 后上下两段均应清为空气");
		}

		// 5b. 拟态石魔石笋：挖尖顶 / 挖下段 / 挖支撑 -> 均严格刷 1 只氟晶石魔、0 掉落
		for(int mode = 0; mode < 3; mode++) {
			blocks.clear(); metas.clear(); golemSpawns[0] = 0; itemDrops[0] = 0;
			setSimBlock(blocks, metas, 0, 63, 0, Blocks.stone, 0);
			setSimBlock(blocks, metas, 0, 64, 0, stalagmite, BlockLimestoneStalagmite.META_MIMIC_BOTTOM);
			setSimBlock(blocks, metas, 0, 65, 0, stalagmite, BlockLimestoneStalagmite.META_MIMIC_TOP);

			if(mode == 0) {
				int m = simWorld.getBlockMetadata(0, 65, 0);
				boolean ok = stalagmite.removedByPlayer(simWorld, null, 0, 65, 0, true);
				if(ok) stalagmite.dropBlockAsItemWithChance(simWorld, 0, 65, 0, m, 1.0F, 0);
			} else if(mode == 1) {
				int m = simWorld.getBlockMetadata(0, 64, 0);
				boolean ok = stalagmite.removedByPlayer(simWorld, null, 0, 64, 0, true);
				if(ok) stalagmite.dropBlockAsItemWithChance(simWorld, 0, 64, 0, m, 1.0F, 0);
			} else {
				simWorld.setBlockToAir(0, 63, 0);
			}
			check(golemSpawns[0] == 1 && itemDrops[0] == 0,
					"5b: 拟态石笋 mode=" + mode + " 应精确唤醒1只氟晶石魔、0掉落，实际golems=" + golemSpawns[0] + " drops=" + itemDrops[0]);
			check(simWorld.getBlock(0, 64, 0) == Blocks.air && simWorld.getBlock(0, 65, 0) == Blocks.air,
					"5b: mode=" + mode + " 后上下两段均应清为空气");
		}

		passed++;
	}

	/** 6. 工业种植站混合骨粉与化肥粉：不论投入顺序，11 骨粉 + 1 化肥粉 100 次收获均恒得 312 小麦 */
	private static void test6_CultivationStationFertilizerQueueNoOverwrite() throws Exception {
		com.hbm.items.ModItems.powder_fertilizer = registerDummyItem("test:powder_fertilizer", 6020);

		int yieldFertLast = runCultivation100Harvests(false);
		int yieldBoneLast = runCultivation100Harvests(true);

		check(yieldFertLast == 312, "6a: 11骨粉后加1化肥粉 100次收获应得312小麦，实际=" + yieldFertLast);
		check(yieldBoneLast == 312, "6b: 1化肥粉后加11骨粉 100次收获应得312小麦，实际=" + yieldBoneLast);

		// 验证队列 NBT 持久化不丢失分段
		TileEntityIndustrialCultivationStation te = new TileEntityIndustrialCultivationStation();
		Method enq = TileEntityIndustrialCultivationStation.class.getDeclaredMethod("enqueueFertilizer", int.class, float.class, int.class);
		enq.setAccessible(true);
		enq.invoke(te, 880, 1.5F, 1);
		enq.invoke(te, 120, 3.0F, 2);

		NBTTagCompound tag = new NBTTagCompound();
		te.writeToNBT(tag);
		TileEntityIndustrialCultivationStation reloaded = new TileEntityIndustrialCultivationStation();
		reloaded.readFromNBT(tag);
		check(reloaded.fertilizerBuffer == 1000, "6c: 重载后总肥力应仍为1000");

		Method peek = TileEntityIndustrialCultivationStation.class.getDeclaredMethod("peekHarvestExactBonus", int.class);
		Method consume = TileEntityIndustrialCultivationStation.class.getDeclaredMethod("consumeFertilizer", int.class);
		peek.setAccessible(true); consume.setAccessible(true);
		int totalBonus = 0;
		for(int h = 0; h < 100; h++) {
			totalBonus += (int) Math.floor(((Double) peek.invoke(reloaded, 10)).doubleValue() + 1e-6D);
			consume.invoke(reloaded, 10);
		}
		check(totalBonus == 88 * 1 + 12 * 2, "6c: NBT重载后100次收获总额外产量应为112，实际=" + totalBonus);

		passed++;
	}

	private static int runCultivation100Harvests(boolean fertilizerFirst) throws Exception {
		TileEntityIndustrialCultivationStation te = new TileEntityIndustrialCultivationStation();
		Method enq = TileEntityIndustrialCultivationStation.class.getDeclaredMethod("enqueueFertilizer", int.class, float.class, int.class);
		Method peek = TileEntityIndustrialCultivationStation.class.getDeclaredMethod("peekHarvestExactBonus", int.class);
		Method consume = TileEntityIndustrialCultivationStation.class.getDeclaredMethod("consumeFertilizer", int.class);
		enq.setAccessible(true); peek.setAccessible(true); consume.setAccessible(true);

		ItemStack bone = new ItemStack(Items.dye, 1, 15);
		ItemStack fert = new ItemStack(com.hbm.items.ModItems.powder_fertilizer, 1);

		if(fertilizerFirst) {
			enq.invoke(te, TileEntityIndustrialCultivationStation.getFertilizerCharge(fert),
					TileEntityIndustrialCultivationStation.getFertilizerSpeed(fert),
					TileEntityIndustrialCultivationStation.getFertilizerBonusYield(fert));
			for(int i = 0; i < 11; i++) {
				enq.invoke(te, TileEntityIndustrialCultivationStation.getFertilizerCharge(bone),
						TileEntityIndustrialCultivationStation.getFertilizerSpeed(bone),
						TileEntityIndustrialCultivationStation.getFertilizerBonusYield(bone));
			}
		} else {
			for(int i = 0; i < 11; i++) {
				enq.invoke(te, TileEntityIndustrialCultivationStation.getFertilizerCharge(bone),
						TileEntityIndustrialCultivationStation.getFertilizerSpeed(bone),
						TileEntityIndustrialCultivationStation.getFertilizerBonusYield(bone));
			}
			enq.invoke(te, TileEntityIndustrialCultivationStation.getFertilizerCharge(fert),
					TileEntityIndustrialCultivationStation.getFertilizerSpeed(fert),
					TileEntityIndustrialCultivationStation.getFertilizerBonusYield(fert));
		}

		int wheat = 0;
		for(int h = 0; h < 100; h++) {
			double exactBonus = ((Double) peek.invoke(te, TileEntityIndustrialCultivationStation.FERTILIZER_PER_HARVEST)).doubleValue();
			int fertYield = (int) Math.floor(exactBonus + 1e-6D);
			wheat += 2 + fertYield;
			consume.invoke(te, TileEntityIndustrialCultivationStation.FERTILIZER_PER_HARVEST);
		}
		return wheat;
	}

	/** 7. 模拟 /ntmreload 清空 FluidContainerRegistry 后，特殊容器（铅陶罐、正电子、奇异夸克）全部完整重注册且不重复 */
	private static void test7_ReloadReRegistersSpecialContainers() throws Exception {
		com.makentmgreatagain.init.ModItems.acid_carboy = registerDummyItem("mnga:acid_carboy", 6030);
		com.makentmgreatagain.init.ModItems.particle_positron = registerDummyItem("mnga:particle_positron", 6031);
		com.hbm.items.ModItems.particle_strange = registerDummyItem("hbm:particle_strange", 6032);
		com.hbm.items.ModItems.particle_empty = registerDummyItem("hbm:particle_empty", 6033);

		ModFluids.ACID_NUCLEAR_SEAWATER.type = new FluidType("TEST_ACID_SEA", 0x33AA33, 0, 0, 0, EnumSymbol.NONE);
		ModFluids.POSITRON.type = new FluidType("TEST_POSITRON", 0xFF55FF, 0, 0, 0, EnumSymbol.NONE);
		ModFluids.STRANGE_QUARK.type = new FluidType("TEST_STRANGE_QUARK", 0xAA00FF, 0, 0, 0, EnumSymbol.NONE);

		Method addCarboy = ModFluids.class.getDeclaredMethod("addAcidCarboyContainers");
		Method addPos = ModFluids.class.getDeclaredMethod("addPositronContainer");
		Method addStr = ModFluids.class.getDeclaredMethod("addStrangeContainer");
		addCarboy.setAccessible(true); addPos.setAccessible(true); addStr.setAccessible(true);

		// 首轮注册
		FluidContainerRegistry.clearRegistry();
		addCarboy.invoke(null);
		addPos.invoke(null);
		addStr.invoke(null);
		assertSpecialContainersPresent("首次注册");

		// 模拟 /ntmreload：清空注册表后在流体 ID 不变的情况下重注册
		FluidContainerRegistry.clearRegistry();
		addCarboy.invoke(null);
		addPos.invoke(null);
		addStr.invoke(null);
		assertSpecialContainersPresent("第一次 /ntmreload 后");

		// 同轮重复调用不得重复追加条目
		int beforeSize = FluidContainerRegistry.allContainers.size();
		addCarboy.invoke(null);
		addPos.invoke(null);
		addStr.invoke(null);
		check(FluidContainerRegistry.allContainers.size() == beforeSize,
				"7c: 未清空时重复调用不应产生重复容器条目");

		passed++;
	}

	private static void assertSpecialContainersPresent(String phase) {
		Item carboy = com.makentmgreatagain.init.ModItems.acid_carboy;
		ItemStack acidCarboy = new ItemStack(carboy, 1, ItemAcidCarboy.META_ACID_SEA);
		ItemStack waterCarboy = new ItemStack(carboy, 1, ItemAcidCarboy.META_WATER);
		ItemStack positronCap = new ItemStack(com.makentmgreatagain.init.ModItems.particle_positron, 1);
		ItemStack strangeCap = new ItemStack(com.hbm.items.ModItems.particle_strange, 1);

		check(FluidContainerRegistry.getFluidContent(acidCarboy, ModFluids.ACID_NUCLEAR_SEAWATER.type) == 1000,
				"7(" + phase + "): 酸腐核海水铅陶罐映射缺失");
		check(FluidContainerRegistry.getFluidContent(waterCarboy, Fluids.WATER) == 1000,
				"7(" + phase + "): 淡水铅陶罐映射缺失");
		check(FluidContainerRegistry.getFluidContent(positronCap, ModFluids.POSITRON.type) == 1000,
				"7(" + phase + "): 正电子胶囊映射缺失");
		check(FluidContainerRegistry.getFluidContent(strangeCap, ModFluids.STRANGE_QUARK.type) == 1000,
				"7(" + phase + "): 奇异夸克胶囊映射缺失");
	}

	/** 8. 锻造剑在 CMB 钢刃与铁刃之间来回替换 8 轮，磨损不得被四舍五入清零或缩减 */
	private static void test8_ForgeSwordPartSwapDoesNotEraseWear() {
		ForgeMaterialRegistry.init();
		ForgeSwordItems.alloy_billet = new ItemAlloyBillet();
		ForgeSwordItems.sword_part = new ItemSwordPart();
		ForgeSwordItems.custom_forge_sword = new ItemCustomForgeSword();
		Item.itemRegistry.addObject(6040, "mnga:test_billet", ForgeSwordItems.alloy_billet);
		Item.itemRegistry.addObject(6041, "mnga:test_part", ForgeSwordItems.sword_part);
		Item.itemRegistry.addObject(6042, "mnga:test_sword", ForgeSwordItems.custom_forge_sword);

		ItemStack cmbBlade = ItemSwordPart.createPartFromBillet(
				SwordPartType.BLADE_VANILLA, ItemAlloyBillet.createSampleBillet("combine_steel", 8));
		ItemStack ironBlade = ItemSwordPart.createPartFromBillet(
				SwordPartType.BLADE_VANILLA, ItemAlloyBillet.createSampleBillet("iron", 4));
		ItemStack steelGrip = ItemSwordPart.createPartFromBillet(
				SwordPartType.GRIP_STANDARD, ItemAlloyBillet.createSampleBillet("steel", 4));
		ItemStack steelPommel = ItemSwordPart.createPartFromBillet(
				SwordPartType.POMMEL_PLAIN, ItemAlloyBillet.createSampleBillet("steel", 4));

		ItemStack sword = ItemCustomForgeSword.assembleBlank(cmbBlade, steelGrip, steelPommel, null);
		NBTTagCompound data = sword.getTagCompound().getCompoundTag(ItemCustomForgeSword.NBT_ROOT);
		data.setInteger("State", ItemCustomForgeSword.STATE_FORGED);
		ItemCustomForgeSword.recomputeAndCacheDurability(sword);

		sword.setItemDamage(8);
		ItemStack spareBlade = ironBlade;

		for(int round = 0; round < 8; round++) {
			// CMB 刃 -> 铁刃
			ItemStack detachedCmb = ItemCustomForgeSword.replacePart(sword, spareBlade);
			check(detachedCmb != null, "8a: 换下旧CMB刃不应为null");
			check(sword.getItemDamage() >= 1,
					"8a: 第" + (round + 1) + "轮换铁刃后磨损不得归零，实际=" + sword.getItemDamage());

			// 铁刃 -> 换回 CMB 刃
			spareBlade = ItemCustomForgeSword.replacePart(sword, detachedCmb);
			check(spareBlade != null, "8b: 换下铁刃不应为null");
			check(sword.getItemDamage() == 8,
					"8b: 第" + (round + 1) + "轮换回CMB刃后磨损应保持为8，实际=" + sword.getItemDamage());
		}

		// 验证若在铁刃上又砍了 1 点磨损再换回 CMB 刃，磨损应增加而不是减少
		ItemStack detachedCmb = ItemCustomForgeSword.replacePart(sword, spareBlade);
		sword.setItemDamage(sword.getItemDamage() + 1);
		ItemCustomForgeSword.replacePart(sword, detachedCmb);
		check(sword.getItemDamage() > 8, "8c: 临时刃新增磨损换回后总磨损应严格增加，实际=" + sword.getItemDamage());

		passed++;
	}

	/** 9. 工业燃气轮机 Shift 点击柴油识别码进入燃料槽(1)而非润滑槽(0)，且润滑油识别码进润滑槽(0) */
	private static void test9_GasTurbineShiftClickRoutesDieselIdToFuelSlot() {
		Item dummyId = new DummyFluidIdItem();
		Item.itemRegistry.addObject(6050, "test:fluid_id", dummyId);

		TileEntityIndustrialGasTurbine te = new TileEntityIndustrialGasTurbine();
		InventoryPlayer invPlayer = new InventoryPlayer(null);
		ItemStack dieselId = new ItemStack(dummyId, 1, Fluids.DIESEL.getID());
		ItemStack lubeId = new ItemStack(dummyId, 1, Fluids.LUBRICANT.getID());
		invPlayer.mainInventory[0] = dieselId;
		invPlayer.mainInventory[1] = lubeId;

		ContainerIndustrialGasTurbine container = new ContainerIndustrialGasTurbine(invPlayer, te);
		// 快捷栏槽 0 在容器中的索引：7(机器槽) + 27(主背包) + 0 = 34；快捷栏槽 1 = 35
		container.transferStackInSlot(null, 34);
		check(te.getStackInSlot(TileEntityIndustrialGasTurbine.SLOT_ID_LUBE) == null,
				"9a: Shift点击柴油识别码不得进入润滑槽(0)");
		check(te.getStackInSlot(TileEntityIndustrialGasTurbine.SLOT_ID_FUEL) != null
				&& te.getStackInSlot(TileEntityIndustrialGasTurbine.SLOT_ID_FUEL).getItemDamage() == Fluids.DIESEL.getID(),
				"9a: Shift点击柴油识别码应直接进入燃料识别槽(1)");

		container.transferStackInSlot(null, 35);
		check(te.getStackInSlot(TileEntityIndustrialGasTurbine.SLOT_ID_LUBE) != null
				&& te.getStackInSlot(TileEntityIndustrialGasTurbine.SLOT_ID_LUBE).getItemDamage() == Fluids.LUBRICANT.getID(),
				"9b: Shift点击润滑油识别码应进入润滑识别槽(0)");

		passed++;
	}

	/** 10. 混合催化分馏塔 Shift 点击铂合金催化转换器进入催化剂槽(6)而非进料桶槽(2) */
	private static void test10_HybridFractionTowerShiftClickRoutesCatalystToCatalystSlot() {
		Item ptCatalyst = registerDummyItem("mnga:platinum_converter", 6060);
		com.makentmgreatagain.init.ModItems.platinum_converter = ptCatalyst;

		TileEntityHybridCatalyticFractionTower te = new TileEntityHybridCatalyticFractionTower();
		InventoryPlayer invPlayer = new InventoryPlayer(null);
		invPlayer.mainInventory[0] = new ItemStack(ptCatalyst, 1);

		ContainerHybridCatalyticFractionTower container = new ContainerHybridCatalyticFractionTower(invPlayer, te);
		// 16(机器槽) + 27(主背包) + 0 = 43
		container.transferStackInSlot(null, 43);
		check(te.getStackInSlot(2) == null, "10a: Shift点击铂合金催化转换器不得进入进料桶槽(2)");
		check(te.getStackInSlot(6) != null && te.getStackInSlot(6).getItem() == ptCatalyst,
				"10a: Shift点击铂合金催化转换器应进入催化剂槽(6)");
		te.syncCatalystType();
		check(te.catalystType == 2, "10b: 催化剂等级应为2，实际=" + te.catalystType);

		// 验证进料桶槽在空罐时同样拒收催化剂
		check(!te.isItemValidForSlot(2, new ItemStack(ptCatalyst, 1)), "10c: 进料桶槽不得接收催化剂");

		passed++;
	}

	private static final class DummyFluidIdItem extends Item implements IItemFluidIdentifier {
		@Override
		public FluidType getType(World world, int x, int y, int z, ItemStack stack) {
			return stack != null ? Fluids.fromID(stack.getItemDamage()) : Fluids.NONE;
		}
	}

	private static String key(int x, int y, int z) {
		return x + "," + y + "," + z;
	}

	private static void setSimBlock(Map<String, Block> blocks, Map<String, Integer> metas, int x, int y, int z, Block b, int m) {
		blocks.put(key(x, y, z), b);
		metas.put(key(x, y, z), m);
	}

	private static World allocateFakeWorld(final Map<String, TileEntity> teMap, final Random rng) throws Exception {
		// 使用最小子类并跳过父类重型构造器（通过 Unsafe 分配实例）
		class TeOnlyWorld extends World {
			TeOnlyWorld() {
				super((net.minecraft.world.storage.ISaveHandler) null, (String) null,
						(net.minecraft.world.WorldProvider) null, (net.minecraft.world.WorldSettings) null,
						(net.minecraft.profiler.Profiler) null);
			}
			@Override protected net.minecraft.world.chunk.IChunkProvider createChunkProvider() { return null; }
			@Override protected int func_152379_p() { return 0; }
			@Override public Entity getEntityByID(int id) { return null; }
			@Override public boolean blockExists(int x, int y, int z) { return teMap.containsKey(key(x, y, z)); }
			@Override public TileEntity getTileEntity(int x, int y, int z) { return teMap.get(key(x, y, z)); }
			@Override public Block getBlock(int x, int y, int z) { return Blocks.air; }
			@Override public int getBlockMetadata(int x, int y, int z) { return 1; }
			@Override public void markTileEntityChunkModified(int x, int y, int z, TileEntity te) {}
			@Override public void func_147453_f(int x, int y, int z, Block b) {}
			@Override public void markBlockForUpdate(int x, int y, int z) {}
		}
		TeOnlyWorld w = (TeOnlyWorld) unsafe.allocateInstance(TeOnlyWorld.class);
		Field fTeMap = TeOnlyWorld.class.getDeclaredField("val$teMap");
		fTeMap.setAccessible(true);
		fTeMap.set(w, teMap);
		w.isRemote = false;
		w.rand = rng != null ? rng : new Random(1L);
		return w;
	}

	private static World allocateBlockSimWorld(final Map<String, Block> blocks, final Map<String, Integer> metas,
			final int[] golemSpawns, final int[] itemDrops) throws Exception {
		class BlockSimWorld extends World {
			BlockSimWorld() {
				super((net.minecraft.world.storage.ISaveHandler) null, (String) null,
						(net.minecraft.world.WorldProvider) null, (net.minecraft.world.WorldSettings) null,
						(net.minecraft.profiler.Profiler) null);
			}
			@Override protected net.minecraft.world.chunk.IChunkProvider createChunkProvider() { return null; }
			@Override protected int func_152379_p() { return 0; }
			@Override public Entity getEntityByID(int id) { return null; }

			@Override
			public Block getBlock(int x, int y, int z) {
				Block b = blocks.get(key(x, y, z));
				return b != null ? b : Blocks.air;
			}

			@Override
			public int getBlockMetadata(int x, int y, int z) {
				Integer m = metas.get(key(x, y, z));
				return m != null ? m.intValue() : 0;
			}

			@Override
			public boolean setBlock(int x, int y, int z, Block b, int meta, int flags) {
				Block old = getBlock(x, y, z);
				if(old == b && getBlockMetadata(x, y, z) == meta) return false;
				blocks.put(key(x, y, z), b);
				metas.put(key(x, y, z), meta);
				if((flags & 1) != 0) {
					notifyNeighbors(x, y, z, b);
				}
				return true;
			}

			@Override
			public boolean setBlockToAir(int x, int y, int z) {
				return setBlock(x, y, z, Blocks.air, 0, 3);
			}

			private void notifyNeighbors(int x, int y, int z, Block changed) {
				int[][] dirs = { {0, -1, 0}, {0, 1, 0}, {-1, 0, 0}, {1, 0, 0}, {0, 0, -1}, {0, 0, 1} };
				for(int[] d : dirs) {
					int nx = x + d[0], ny = y + d[1], nz = z + d[2];
					Block nb = getBlock(nx, ny, nz);
					if(nb != null && nb != Blocks.air) {
						nb.onNeighborBlockChange(this, nx, ny, nz, changed);
					}
				}
			}

			@Override public void playSoundEffect(double x, double y, double z, String s, float v, float p) {}
			@Override public void playSoundAtEntity(Entity e, String s, float v, float p) {}
			@Override public EntityPlayer getClosestVulnerablePlayer(double x, double y, double z, double dist) { return null; }

			@Override
			public boolean spawnEntityInWorld(Entity ent) {
				if(ent instanceof com.makentmgreatagain.europa.entity.EntityFluoriteGolem) {
					golemSpawns[0]++;
				}
				return true;
			}
		}
		BlockSimWorld w = (BlockSimWorld) unsafe.allocateInstance(BlockSimWorld.class);
		Field fB = BlockSimWorld.class.getDeclaredField("val$blocks");
		Field fM = BlockSimWorld.class.getDeclaredField("val$metas");
		Field fG = BlockSimWorld.class.getDeclaredField("val$golemSpawns");
		fB.setAccessible(true); fM.setAccessible(true); fG.setAccessible(true);
		fB.set(w, blocks); fM.set(w, metas); fG.set(w, golemSpawns);
		w.isRemote = false;
		w.rand = new Random(7L);
		Field fProf = World.class.getDeclaredField("theProfiler");
		fProf.setAccessible(true);
		Field modF = Field.class.getDeclaredField("modifiers");
		modF.setAccessible(true);
		modF.setInt(fProf, fProf.getModifiers() & ~java.lang.reflect.Modifier.FINAL);
		fProf.set(w, new net.minecraft.profiler.Profiler());
		Field fProv = World.class.getDeclaredField("provider");
		fProv.setAccessible(true);
		modF.setInt(fProv, fProv.getModifiers() & ~java.lang.reflect.Modifier.FINAL);
		fProv.set(w, new net.minecraft.world.WorldProviderSurface());
		Field fInfo = World.class.getDeclaredField("worldInfo");
		fInfo.setAccessible(true);
		fInfo.set(w, new net.minecraft.world.storage.WorldInfo(new NBTTagCompound()));
		return w;
	}

	private static void check(boolean cond, String msg) {
		if(!cond) throw new AssertionError("FAIL: " + msg);
	}

	private Round2AuditRegressionTest() {}
}
