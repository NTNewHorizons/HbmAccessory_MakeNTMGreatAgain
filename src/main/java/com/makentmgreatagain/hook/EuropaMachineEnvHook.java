package com.makentmgreatagain.hook;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import com.hbm.blocks.BlockDummyable;
import com.hbm.module.machine.ModuleMachineBase;
import com.hbm.tileentity.TileEntityMachineBase;
import com.hbm.tileentity.machine.TileEntityCondenser;
import com.hbm.tileentity.machine.TileEntityDiFurnace;
import com.hbm.tileentity.machine.TileEntityElectrolyser;
import com.hbm.tileentity.machine.TileEntityFireboxBase;
import com.hbm.tileentity.machine.TileEntityFurnaceBrick;
import com.hbm.tileentity.machine.TileEntityFurnaceIron;
import com.hbm.tileentity.machine.TileEntityHeaterOilburner;
import com.hbm.tileentity.machine.TileEntityMachineArcWelder;
import com.hbm.tileentity.machine.TileEntityMachineAssemblyFactory;
import com.hbm.tileentity.machine.TileEntityMachineAssemblyMachine;
import com.hbm.tileentity.machine.TileEntityMachineBlastFurnace;
import com.hbm.tileentity.machine.TileEntityMachineCentrifuge;
import com.hbm.tileentity.machine.TileEntityMachineChemicalFactory;
import com.hbm.tileentity.machine.TileEntityMachineChemicalPlant;
import com.hbm.tileentity.machine.TileEntityMachineCombustionEngine;
import com.hbm.tileentity.machine.TileEntityMachineCrystallizer;
import com.hbm.tileentity.machine.TileEntityMachineDiesel;
import com.hbm.tileentity.machine.TileEntityMachineGasCent;
import com.hbm.tileentity.machine.TileEntityMachineMixer;
import com.hbm.tileentity.machine.TileEntityMachinePUREX;
import com.hbm.tileentity.machine.TileEntityMachinePrecAss;
import com.hbm.tileentity.machine.TileEntityMachineRotaryFurnace;
import com.hbm.tileentity.machine.TileEntityMachineSolderingStation;
import com.hbm.tileentity.machine.TileEntityMachineSuperComputer;
import com.hbm.tileentity.machine.TileEntityMachineTurbineGas;
import com.hbm.tileentity.machine.TileEntityMachineTurbofan;
import com.hbm.tileentity.machine.TileEntityMachineWoodBurner;
import com.hbm.tileentity.machine.TileEntityTowerLarge;
import com.hbm.tileentity.machine.TileEntityTowerSmall;
import com.hbm.tileentity.machine.oil.TileEntityMachineGasFlare;
import com.makentmgreatagain.europa.EuropaCleanRoomManager;
import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.europa.EuropaRoomAtmosphere;
import com.makentmgreatagain.tileentity.TileEntityAdvancedAutocrafter;
import com.makentmgreatagain.tileentity.TileEntityElectrolyzerReborn;
import com.makentmgreatagain.tileentity.TileEntityHybridCatalyticFractionTower;
import com.makentmgreatagain.tileentity.TileEntityIndustrialBrewer;
import com.makentmgreatagain.tileentity.TileEntityIndustrialFermenter;
import com.makentmgreatagain.tileentity.TileEntityIndustrialGasTurbine;
import com.makentmgreatagain.tileentity.TileEntityLargeCatalyticChemicalFactory;
import com.makentmgreatagain.tileentity.TileEntityLargeCentrifuge;
import com.makentmgreatagain.tileentity.TileEntityLargeThermalPowerStation;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

/**
 * 欧罗巴维度机器准入与环境限制统一 Hook：
 * <ol>
 *   <li><b>冷却塔全局禁用</b>：辅助冷却塔（{@link TileEntityTowerSmall}）与大型冷却塔（{@link TileEntityTowerLarge}）在欧罗巴室内外均拒行；</li>
 *   <li><b>精密与化工类机器</b>：仅限达标正压洁净室内运行，室外或未达标室内直接拒行并提示原因（不破坏机器本体）；</li>
 *   <li><b>燃烧类设备（对齐 HBM Space 航天版）</b>：室外无游离氧拒行；移入达标正压洁净室后可正常燃烧，并按机组规模消耗 200–1000 mB/s 室内氧气、产出等量二氧化碳。</li>
 * </ol>
 */
public final class EuropaMachineEnvHook {

	/** 是否运行在自带 TileEntityMachineBase.breatheAir 的 HBM Space 航天版上（用于避免原版燃烧 Hook 与航天版双扣氧）。 */
	public static final boolean HAS_SPACE_BREATHE_AIR;

	static {
		boolean found = false;
		try {
			TileEntityMachineBase.class.getDeclaredMethod("breatheAir",
					World.class, int.class, int.class, int.class, int.class);
			found = true;
		} catch(Throwable ignored) {}
		HAS_SPACE_BREATHE_AIR = found;
	}

	private static final Map<UUID, Long> INTERACT_HINT_COOLDOWN = new HashMap<UUID, Long>();
	/** 按 TE 实例记录上次扣氧的世界 tick，防止同一 tick 内多次调用 breatheAir 造成双倍扣氧。 */
	private static final Map<TileEntity, Long> LAST_BURN_O2_TICK =
			Collections.synchronizedMap(new WeakHashMap<TileEntity, Long>());

	private EuropaMachineEnvHook() {}

	/** 停服/切换存档时清空交互提示冷却与燃烧扣氧时间缓存，避免切到低 worldTime 存档后长期静默。 */
	public static void clearAllServerState() {
		INTERACT_HINT_COOLDOWN.clear();
		LAST_BURN_O2_TICK.clear();
	}

	public static void clearPlayer(UUID uid) {
		if(uid != null) INTERACT_HINT_COOLDOWN.remove(uid);
	}

	// ---- 1. 冷却塔全局禁用 ----

	/** 由 ASM 注入 {@link TileEntityCondenser#extraCondition(int)}：欧罗巴内禁用辅助/大型冷却塔，保留闭式冷凝器。 */
	public static boolean isBlockedCoolingTower(TileEntity te) {
		if(te == null || te.getWorldObj() == null) return false;
		if(!EuropaLostMode.isEuropaWorld(te.getWorldObj())) return false;
		return (te instanceof TileEntityTowerSmall) || (te instanceof TileEntityTowerLarge);
	}

	/** 由 ASM 注入 {@code MachineTowerSmall.printHook} / {@code MachineTowerLarge.printHook}：在冷却塔准星 HUD 追加禁用原因。 */
	@SideOnly(Side.CLIENT)
	public static void appendCoolingTowerOverlay(World world, List<String> lines) {
		if(world == null || lines == null || !EuropaLostMode.isEuropaWorld(world)) return;
		lines.add(EnumChatFormatting.RED + StatCollector.translateToLocal("mnga.europa.machine.cooling_tower_hud1"));
		lines.add(EnumChatFormatting.GOLD + StatCollector.translateToLocal("mnga.europa.machine.cooling_tower_hud2"));
	}

	// ---- 2. 精密与化工类机器（仅限达标正压洁净室） ----

	public static boolean isPrecisionOrChemMachine(TileEntity te) {
		if(te == null) return false;
		return te instanceof TileEntityMachineAssemblyMachine
				|| te instanceof TileEntityMachineAssemblyFactory
				|| te instanceof TileEntityMachinePrecAss
				|| te instanceof TileEntityMachineChemicalPlant
				|| te instanceof TileEntityMachineChemicalFactory
				|| te instanceof TileEntityMachinePUREX
				|| te instanceof TileEntityMachineCentrifuge
				|| te instanceof TileEntityMachineGasCent
				|| te instanceof TileEntityMachineMixer
				|| te instanceof TileEntityMachineCrystallizer
				|| te instanceof TileEntityMachineSolderingStation
				|| te instanceof TileEntityMachineArcWelder
				|| te instanceof TileEntityElectrolyser
				|| te instanceof TileEntityMachineSuperComputer
				|| te instanceof TileEntityLargeCatalyticChemicalFactory
				|| te instanceof TileEntityLargeCentrifuge
				|| te instanceof TileEntityAdvancedAutocrafter
				|| te instanceof TileEntityElectrolyzerReborn
				|| te instanceof TileEntityHybridCatalyticFractionTower
				|| te instanceof TileEntityIndustrialFermenter
				|| te instanceof TileEntityIndustrialBrewer;
	}

	/** 检查精密/化工机器当前是否处于允许运行的环境（非欧罗巴恒为 true；欧罗巴内必须位于达标正压洁净室）。 */
	public static boolean canOperatePrecisionOrChem(TileEntity te) {
		if(te == null || te.getWorldObj() == null || te.getWorldObj().isRemote) return true;
		World world = te.getWorldObj();
		if(!EuropaLostMode.isEuropaWorld(world)) return true;
		return EuropaCleanRoomManager.isInCompliantCleanRoom(world, te.xCoord, te.yCoord, te.zCoord)
				|| EuropaCleanRoomManager.isInCompliantCleanRoom(world, te.xCoord, te.yCoord + 1, te.zCoord);
	}

	/** 由 ASM 注入 {@link ModuleMachineBase#canProcess}：统一门控装配机、装配工厂、化工厂、大型化工厂、精密装配机与 PUREX。 */
	public static boolean canModuleMachineProcess(ModuleMachineBase module) {
		if(module == null || !(module.battery instanceof TileEntity)) return true;
		TileEntity te = (TileEntity) module.battery;
		if(!isPrecisionOrChemMachine(te)) return true;
		return canOperatePrecisionOrChem(te);
	}

	// ---- 3. 燃烧类设备（对齐航天版，消耗室内 O2 产出等量 CO2） ----

	public static boolean isCombustionMachine(TileEntity te) {
		if(te == null) return false;
		if(te instanceof TileEntityDiFurnace
				|| te instanceof TileEntityFireboxBase
				|| te instanceof TileEntityFurnaceBrick
				|| te instanceof TileEntityFurnaceIron
				|| te instanceof TileEntityHeaterOilburner
				|| te instanceof TileEntityMachineBlastFurnace
				|| te instanceof TileEntityMachineCombustionEngine
				|| te instanceof TileEntityMachineDiesel
				|| te instanceof TileEntityMachineRotaryFurnace
				|| te instanceof TileEntityMachineTurbineGas
				|| te instanceof TileEntityMachineTurbofan
				|| te instanceof TileEntityMachineWoodBurner
				|| te instanceof TileEntityMachineGasFlare
				|| te instanceof TileEntityFurnace
				|| te instanceof TileEntityLargeThermalPowerStation
				|| te instanceof TileEntityIndustrialGasTurbine) {
			return true;
		}
		// 兼容航天版独有 TileEntityFurnaceSpace（无需编译期硬依赖）
		String simple = te.getClass().getSimpleName();
		return "TileEntityFurnaceSpace".equals(simple);
	}

	/** 按机组规模返回燃烧设备每秒消耗氧气量（140–650 mB/s，产出等量 CO2）：
	 *  保证 1–3 台常见燃烧炉（复式炼焦炉/加热炉/高炉）能在单台洗涤机房间中正常运行，但会缓慢掉氧无法长期稳态挂机。 */
	public static float getCombustionO2PerSecond(TileEntity te) {
		if(te == null) return 180.0F;
		if(te instanceof TileEntityLargeThermalPowerStation) return 650.0F;
		if(te instanceof TileEntityIndustrialGasTurbine) return 550.0F;
		if(te instanceof TileEntityMachineTurbineGas || te instanceof TileEntityMachineTurbofan) return 450.0F;
		if(te instanceof TileEntityMachineBlastFurnace || te instanceof TileEntityMachineCombustionEngine) {
			return 260.0F;
		}
		if(te instanceof TileEntityHeaterOilburner || te instanceof TileEntityMachineRotaryFurnace) {
			return 250.0F;
		}
		if(te instanceof TileEntityFireboxBase
				|| te instanceof TileEntityMachineDiesel
				|| te instanceof TileEntityMachineGasFlare) {
			return 240.0F;
		}
		return 140.0F; // 复式炼焦炉、木炭发电机、砖炉、铁炉、原版熔炉等中小型燃烧炉
	}

	/**
	 * 航天版专用统一入口：由 ASM 注入 {@code TileEntityMachineBase.breatheAir(World, int, int, int, int)}。
	 * 返回值编码：{@code -1} = 非欧罗巴维度（继续执行航天版原逻辑）；{@code 0} = 欧罗巴缺氧拒行；{@code 1} = 欧罗巴达标洁净室准行并已扣氧。
	 */
	public static int interceptSpaceBreatheAir(World world, int x, int y, int z, int amount) {
		if(world == null || !EuropaLostMode.isEuropaWorld(world)) return -1;
		if(world.isRemote) return 1;

		EuropaRoomAtmosphere room = findRoomAtMachine(world, x, y, z);
		if(room == null || !room.isCompliantCleanRoom()) {
			return 0;
		}
		if(room.getO2Ratio() < 0.05F || room.getOxygenMb() < 5.0F) {
			return 0;
		}
		if(amount <= 0) {
			return 1;
		}
		TileEntity te = world.blockExists(x, y, z) ? world.getTileEntity(x, y, z) : null;
		float perTick = getCombustionO2PerSecond(te) / 20.0F;
		if(te != null) {
			long now = world.getTotalWorldTime();
			Long prev = LAST_BURN_O2_TICK.get(te);
			if(prev != null && prev.longValue() == now) {
				return 1;
			}
			LAST_BURN_O2_TICK.put(te, Long.valueOf(now));
		}
		return room.consumeOxygenProduceCO2(perTick, true) ? 1 : 0;
	}

	/**
	 * 原版 HBM（无 breatheAir）燃烧机器统一门控与扣氧入口（航天版运行时自动跳过，防止与 breatheAir 双扣氧）。
	 * @param consumeNow 本 tick 是否实际处于燃烧耗氧状态（为 false 时仅校验是否可点火）
	 */
	public static boolean checkBaseHbmCombustion(TileEntity te, boolean consumeNow) {
		if(HAS_SPACE_BREATHE_AIR) return true;
		return consumeCombustionOxygen(te, consumeNow);
	}

	/** 供原版 HBM ASM 过滤燃烧机器布尔开关字段（如 isOn / doesBurn），不修改原字段值且无栈帧变动。 */
	public static boolean filterBaseCombustionFlag(TileEntity te, boolean flag) {
		if(!flag || HAS_SPACE_BREATHE_AIR) return flag;
		return consumeCombustionOxygen(te, true);
	}

	/** 供原版 HBM ASM 过滤涡扇发动机（TileEntityMachineTurbofan）的燃烧量 amountToBurn。 */
	public static int filterBaseTurbofanBurn(TileEntity te, int amountToBurn) {
		if(amountToBurn <= 0 || HAS_SPACE_BREATHE_AIR) return amountToBurn;
		return consumeCombustionOxygen(te, true) ? amountToBurn : 0;
	}

	/** 供原版 HBM ASM 过滤火箱/木炭发电机燃料点火时长（未在达标洁净室或无氧时拒绝消耗新燃料）。 */
	public static int filterBaseFuelIgniteTime(TileEntity te, int burnTime) {
		if(burnTime <= 0 || HAS_SPACE_BREATHE_AIR) return burnTime;
		return consumeCombustionOxygen(te, false) ? burnTime : 0;
	}

	/** 供原版 HBM ASM 过滤火箱（TileEntityFireboxBase）运行状态：无氧时暂停产热并返还当 tick 燃烧时间。 */
	public static boolean filterBaseFireboxWasOn(TileEntityFireboxBase te, boolean wasOn) {
		if(!wasOn || HAS_SPACE_BREATHE_AIR) return wasOn;
		if(consumeCombustionOxygen(te, true)) return true;
		if(te != null && te.burnTime >= 0 && te.burnTime < te.maxBurnTime) {
			te.burnTime++;
		}
		return false;
	}

	/** 原版熔炉（TileEntityFurnace）在欧罗巴的需氧检查（岩浆桶与航天版一致免氧，其余燃料需室内氧气）。 */
	public static boolean checkVanillaFurnaceCombustion(TileEntityFurnace furnace, boolean consumeNow) {
		if(furnace == null || furnace.getWorldObj() == null || furnace.getWorldObj().isRemote) return true;
		if(!EuropaLostMode.isEuropaWorld(furnace.getWorldObj())) return true;
		// 兼容航天版 TileEntityFurnaceSpace（它自己已调 breatheAir）
		if(HAS_SPACE_BREATHE_AIR && "TileEntityFurnaceSpace".equals(furnace.getClass().getSimpleName())) return true;
		ItemStack fuel = furnace.getStackInSlot(1);
		if(fuel != null && fuel.getItem() == Items.lava_bucket) return true;
		return consumeCombustionOxygen(furnace, consumeNow);
	}

	/** 供附属自有燃烧机器（大型火力发电站、工业燃气轮机）及原版燃烧 Hook 统一调用的耗氧/产 CO2 接口。 */
	public static boolean consumeCombustionOxygen(TileEntity te, boolean consumeNow) {
		if(te == null || te.getWorldObj() == null || te.getWorldObj().isRemote) return true;
		World world = te.getWorldObj();
		if(!EuropaLostMode.isEuropaWorld(world)) return true;

		EuropaRoomAtmosphere room = findRoomAtMachine(world, te.xCoord, te.yCoord, te.zCoord);
		if(room == null || !room.isCompliantCleanRoom()) {
			return false;
		}
		if(room.getO2Ratio() < 0.05F || room.getOxygenMb() < 5.0F) {
			return false;
		}
		if(!consumeNow) {
			return true;
		}
		long now = world.getTotalWorldTime();
		Long prev = LAST_BURN_O2_TICK.get(te);
		if(prev != null && prev.longValue() == now) {
			return true;
		}
		LAST_BURN_O2_TICK.put(te, Long.valueOf(now));
		float perTick = getCombustionO2PerSecond(te) / 20.0F;
		return room.consumeOxygenProduceCO2(perTick, true);
	}

	private static EuropaRoomAtmosphere findRoomAtMachine(World world, int x, int y, int z) {
		EuropaRoomAtmosphere room = EuropaCleanRoomManager.getRoomAtmosphereAt(world, x, y, z);
		if(room != null) return room;
		room = EuropaCleanRoomManager.getRoomAtmosphereAt(world, x, y + 1, z);
		if(room != null) return room;
		return EuropaCleanRoomManager.getRoomAtmosphereAt(world, x, y + 2, z);
	}

	// ---- 4. 玩家右键受限机器时的清晰原因提示（绝不破坏机器本体，也不阻止打开 GUI 取物） ----

	public static void notifyPlayerOnBlockInteract(World world, int x, int y, int z, EntityPlayer player) {
		if(world == null || world.isRemote || player == null || !EuropaLostMode.isEuropaWorld(world)) return;

		int cx = x, cy = y, cz = z;
		Block block = world.getBlock(x, y, z);
		if(block instanceof BlockDummyable) {
			int[] core = ((BlockDummyable) block).findCore(world, x, y, z);
			if(core != null) {
				cx = core[0];
				cy = core[1];
				cz = core[2];
			}
		}
		TileEntity te = world.getTileEntity(cx, cy, cz);
		if(te == null) return;

		if(isBlockedCoolingTower(te)) {
			sendRateLimitedMsg(player, "mnga.europa.machine.cooling_tower_blocked", EnumChatFormatting.RED);
			return;
		}
		if(isPrecisionOrChemMachine(te) && !canOperatePrecisionOrChem(te)) {
			sendRateLimitedMsg(player, "mnga.europa.machine.cleanroom_required", EnumChatFormatting.GOLD);
			return;
		}
		if(isCombustionMachine(te)) {
			EuropaRoomAtmosphere room = findRoomAtMachine(world, te.xCoord, te.yCoord, te.zCoord);
			if(room == null || !room.isCompliantCleanRoom()) {
				sendRateLimitedMsg(player, "mnga.europa.machine.combustion_outdoor", EnumChatFormatting.GOLD);
			} else if(room.getO2Ratio() < 0.05F) {
				sendRateLimitedMsg(player, "mnga.europa.machine.combustion_low_o2", EnumChatFormatting.RED);
			}
		}
	}

	private static void sendRateLimitedMsg(EntityPlayer player, String langKey, EnumChatFormatting color) {
		if(player == null || player.worldObj == null) return;
		long now = player.worldObj.getTotalWorldTime();
		UUID uid = player.getUniqueID();
		Long prev = INTERACT_HINT_COOLDOWN.get(uid);
		if(prev != null && (now - prev.longValue()) < 40L) return;
		INTERACT_HINT_COOLDOWN.put(uid, Long.valueOf(now));
		ChatComponentTranslation msg = new ChatComponentTranslation(langKey);
		msg.getChatStyle().setColor(color);
		player.addChatComponentMessage(msg);
	}
}
