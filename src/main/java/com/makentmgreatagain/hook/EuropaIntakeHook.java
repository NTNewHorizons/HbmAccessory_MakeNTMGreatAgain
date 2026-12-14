package com.makentmgreatagain.hook;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

import com.hbm.blocks.BlockDummyable;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.items.machine.IItemFluidIdentifier;
import com.hbm.tileentity.machine.TileEntityMachineIntake;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.europa.EuropaCleanRoomManager;
import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.europa.EuropaRoomAtmosphere;
import com.makentmgreatagain.europa.EuropaSpaceCompat;
import com.makentmgreatagain.init.ModFluids;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * HBM 原版/航天版「空气进气机」({@link TileEntityMachineIntake} / {@code MachineIntake}) 环境气体抽取与流体识别码适配钩子：
 * <ul>
 *   <li>原版 HBM 非欧罗巴维度：保持固定 {@code Fluids.AIR} 原版行为；</li>
 *   <li>欧罗巴维度（原版与航天版）及航天版任意维度：允许流体识别码切换目标气体、限制连接管道类型，并按环境实况/气池 1:1 扣除；</li>
 *   <li>严禁任何跨版本未隔离的航天版直接类引用，确保无航天版环境零 {@code NoClassDefFoundError}。</li>
 * </ul>
 */
public final class EuropaIntakeHook {

	private static final Set<TileEntityMachineIntake> INITIALIZED_INTAKES =
			Collections.newSetFromMap(new WeakHashMap<TileEntityMachineIntake, Boolean>());

	private EuropaIntakeHook() {}

	public static void markInitialized(TileEntityMachineIntake intake) {
		if(intake == null) return;
		synchronized(INITIALIZED_INTAKES) {
			INITIALIZED_INTAKES.add(intake);
		}
	}

	private static boolean isInitialized(TileEntityMachineIntake intake) {
		if(intake == null) return false;
		synchronized(INITIALIZED_INTAKES) {
			return INITIALIZED_INTAKES.contains(intake);
		}
	}

	/** 在 {@code TileEntityMachineIntake.updateEntity()} 入口调用：仅在欧罗巴首次初始化默认抽取气体，之后尊重玩家识别码选择。 */
	public static void preUpdate(Object teObj) {
		if(!(teObj instanceof TileEntityMachineIntake)) return;
		TileEntityMachineIntake intake = (TileEntityMachineIntake) teObj;
		World world = intake.getWorldObj();
		if(world == null || world.isRemote || intake.compair == null) return;
		if(!EuropaLostMode.isEuropaWorld(world)) return;

		if(intake.compair.getTankType() != Fluids.AIR) {
			markInitialized(intake);
			return;
		}
		if(!isInitialized(intake)) {
			markInitialized(intake);
			FluidType def = resolveDefaultEuropaFluid(world, intake.xCoord, intake.yCoord, intake.zCoord);
			if(def != null && def != Fluids.NONE && def != Fluids.AIR) {
				intake.compair.setTankType(def);
				intake.compair.setFill(0);
				intake.markDirty();
			}
		}
	}

	/** 判定该进气机当前是否允许流体识别码切换及自定义环境检测（欧罗巴维度 OR 航天版任意维度）。 */
	public static boolean isSwitchableIntake(Object teObj) {
		if(!(teObj instanceof TileEntityMachineIntake)) return false;
		TileEntityMachineIntake intake = (TileEntityMachineIntake) teObj;
		World world = intake.getWorldObj();
		if(world == null) return false;
		return EuropaSpaceCompat.isSpaceModLoaded() || EuropaLostMode.isEuropaWorld(world);
	}

	/** 兼容旧调用名：同 {@link #isSwitchableIntake(Object)}。 */
	public static boolean isEuropaIntake(Object teObj) {
		return isSwitchableIntake(teObj);
	}

	/** 替代 {@code canConnect(FluidType, ForgeDirection)}：可切换环境下仅允许匹配 {@code compair} 当前流体类型的水平管道连接。 */
	public static boolean canConnectEuropa(Object teObj, Object fluidTypeObj, Object dirObj) {
		if(!(teObj instanceof TileEntityMachineIntake)) return false;
		if(!(fluidTypeObj instanceof FluidType) || !(dirObj instanceof ForgeDirection)) return false;
		ForgeDirection dir = (ForgeDirection) dirObj;
		if(dir == ForgeDirection.UP || dir == ForgeDirection.DOWN) return false;

		TileEntityMachineIntake intake = (TileEntityMachineIntake) teObj;
		FluidType query = (FluidType) fluidTypeObj;
		FluidType current = intake.compair != null ? intake.compair.getTankType() : Fluids.NONE;

		World world = intake.getWorldObj();
		if(current == Fluids.AIR && world != null && EuropaLostMode.isEuropaWorld(world)
				&& !isInitialized(intake)) {
			current = resolveDefaultEuropaFluid(world, intake.xCoord, intake.yCoord, intake.zCoord);
		}
		if(current == null || current == Fluids.NONE) return false;
		return query == current;
	}

	/** 航天版 {@code TileEntityMachineIntake.canCompress()Z} 替换入口。 */
	public static boolean canCompressCustom(Object teObj) {
		return canExtractAndConsume(teObj);
	}

	/** 原版 HBM {@code updateEntity()} 中拦截 {@code compair.setFill(compair.getMaxFill())} 的注入入口。 */
	public static void tryExtractAndFill(Object tankObj, int maxFill, Object teObj) {
		if(!(tankObj instanceof FluidTank) || !(teObj instanceof TileEntityMachineIntake)) return;
		FluidTank tank = (FluidTank) tankObj;
		TileEntityMachineIntake intake = (TileEntityMachineIntake) teObj;
		World world = intake.getWorldObj();
		if(world == null) return;
		if(!isSwitchableIntake(intake)) {
			tank.setFill(maxFill);
			return;
		}
		if(canExtractAndConsume(intake)) {
			tank.setFill(maxFill);
		}
	}

	/** 核心环境检测与 1:1 真实扣除判定（返回 true 时由调用方将 compair 填满至 maxFill；部分抽取不足时直接增补部分量并返回 false）。 */
	public static boolean canExtractAndConsume(Object teObj) {
		if(!(teObj instanceof TileEntityMachineIntake)) return false;
		TileEntityMachineIntake intake = (TileEntityMachineIntake) teObj;
		World world = intake.getWorldObj();
		if(world == null || world.isRemote || intake.compair == null) return false;

		FluidType target = intake.compair.getTankType();
		if(target == null || target == Fluids.NONE) return false;
		if(EuropaRoomAtmosphere.isHighCorrosiveFluid(target)) return false;

		int needed = Math.max(0, intake.compair.getMaxFill() - intake.compair.getFill());

		if(EuropaLostMode.isEuropaWorld(world)) {
			EuropaRoomAtmosphere room = findRoomAtmosphere(world, intake.xCoord, intake.yCoord, intake.zCoord);
			if(room != null && room.getRawAirRatio() < 0.35F) {
				if(!room.canExtractFluid(target)) return false;
				if(needed <= 0) return true;
				int taken = room.extractFluidExact(target, needed);
				if(taken <= 0) return false;
				if(taken < needed) {
					intake.compair.setFill(intake.compair.getFill() + taken);
					return false;
				}
				return true;
			}

			// 欧罗巴室外：禁止烟雾与污染气体，仅允许 EELOO_AIR（及航天版环境内实际存在的其他非烟雾气体）
			if(EuropaRoomAtmosphere.isSmokeOrPollutingFluid(target)) {
				return false;
			}
			if(target == getEelooAir()) {
				if(EuropaSpaceCompat.isSpaceModLoaded()) {
					if(EuropaSpaceCompat.tryConsumeSpaceAtmosphere(world, intake.xCoord, intake.yCoord, intake.zCoord, target, needed)) {
						return true;
					}
					// 若航天版代理未在该坐标返回气体（如未注册 Blob 前的纯野外），欧罗巴室外仍保底可抽 EELOO_AIR
					return true;
				}
				return true;
			}
			if(EuropaSpaceCompat.isSpaceModLoaded()) {
				return EuropaSpaceCompat.tryConsumeSpaceAtmosphere(world, intake.xCoord, intake.yCoord, intake.zCoord, target, needed);
			}
			return false;
		}

		if(EuropaSpaceCompat.isSpaceModLoaded()) {
			return EuropaSpaceCompat.tryConsumeSpaceAtmosphere(world, intake.xCoord, intake.yCoord, intake.zCoord, target, needed);
		}

		return target == Fluids.AIR;
	}

	/**
	 * {@code MachineIntake.onBlockActivated} 注入入口：
	 * 手持流体识别码右键/潜行右键空气进气机时切换目标气体；
	 * 客户端直接返回 {@code true}，既允许右击包正常发往服务端，又阻止 {@code ItemFluidIDMulti.onItemRightClick} 误切主副流体或弹 GUI。
	 */
	public static boolean onBlockActivated(Object blockObj, Object worldObj, int x, int y, int z, Object playerObj) {
		if(!(blockObj instanceof BlockDummyable) || !(worldObj instanceof World) || !(playerObj instanceof EntityPlayer)) {
			return false;
		}
		EntityPlayer player = (EntityPlayer) playerObj;
		ItemStack held = player.getHeldItem();
		if(held == null || !(held.getItem() instanceof IItemFluidIdentifier)) {
			return false;
		}

		World world = (World) worldObj;
		if(world.isRemote) {
			return true;
		}

		int[] pos = ((BlockDummyable) blockObj).findCore(world, x, y, z);
		if(pos == null) return false;
		net.minecraft.tileentity.TileEntity te = world.getTileEntity(pos[0], pos[1], pos[2]);
		if(!(te instanceof TileEntityMachineIntake)) return false;

		TileEntityMachineIntake intake = (TileEntityMachineIntake) te;
		if(!isSwitchableIntake(intake)) {
			ChatComponentTranslation msg = new ChatComponentTranslation("mnga.intake.switch.disabled");
			msg.getChatStyle().setColor(EnumChatFormatting.RED);
			player.addChatMessage(msg);
			return true;
		}

		FluidType selected = ((IItemFluidIdentifier) held.getItem()).getType(world, pos[0], pos[1], pos[2], held);
		if(selected == null || selected == Fluids.NONE) return true;

		markInitialized(intake);
		if(intake.compair != null) {
			intake.compair.setTankType(selected);
			intake.compair.setFill(0);
		}
		intake.markDirty();
		intake.networkPackNT(50);

		ChatComponentTranslation msg = new ChatComponentTranslation(
				"mnga.intake.switch.success",
				new ChatComponentTranslation(selected.getConditionalName()));
		msg.getChatStyle().setColor(EnumChatFormatting.YELLOW);
		player.addChatMessage(msg);
		return true;
	}

	/** {@code MachineIntake.printHook} 准星 HUD 注入：在无目标气体或烟雾/污染气体受阻时追加红色提示。 */
	@SuppressWarnings("unchecked")
	public static void appendIntakeHudStatus(List textObj, Object worldObj, int x, int y, int z) {
		if(textObj == null || !(worldObj instanceof World)) return;
		World world = (World) worldObj;
		Block block = world.getBlock(x, y, z);
		if(!(block instanceof BlockDummyable)) return;
		int[] pos = ((BlockDummyable) block).findCore(world, x, y, z);
		if(pos == null) return;
		net.minecraft.tileentity.TileEntity te = world.getTileEntity(pos[0], pos[1], pos[2]);
		if(!(te instanceof TileEntityMachineIntake)) return;

		TileEntityMachineIntake intake = (TileEntityMachineIntake) te;
		if(!isSwitchableIntake(intake) || intake.compair == null) return;

		FluidType target = intake.compair.getTankType();
		if(EuropaRoomAtmosphere.isHighCorrosiveFluid(target)) {
			textObj.add(EnumChatFormatting.RED + I18nUtil.resolveKey("mnga.intake.hud.corrosive_blocked"));
			return;
		}
		if(EuropaRoomAtmosphere.isSmokeOrPollutingFluid(target)) {
			textObj.add(EnumChatFormatting.RED + I18nUtil.resolveKey("mnga.intake.hud.polluting_blocked"));
			return;
		}
		if(intake.power >= intake.getMaxPower() / 20L && intake.compair.getFill() < intake.compair.getMaxFill()) {
			textObj.add(EnumChatFormatting.RED + I18nUtil.resolveKey("mnga.intake.hud.no_target_gas"));
		}
	}

	private static EuropaRoomAtmosphere findRoomAtmosphere(World world, int x, int y, int z) {
		EuropaRoomAtmosphere room = EuropaCleanRoomManager.getRoomAtmosphereAt(world, x, y, z);
		if(room == null) {
			room = EuropaCleanRoomManager.getRoomAtmosphereAt(world, x, y + 1, z);
		}
		return room;
	}

	private static FluidType resolveDefaultEuropaFluid(World world, int x, int y, int z) {
		FluidType eelooAir = getEelooAir();
		if(world == null || world.isRemote) return eelooAir;
		EuropaRoomAtmosphere room = findRoomAtmosphere(world, x, y, z);
		if(room != null && room.getRawAirRatio() < 0.35F) {
			return Fluids.CARBONDIOXIDE;
		}
		return eelooAir;
	}

	private static FluidType getEelooAir() {
		if(ModFluids.EELOO_AIR != null && ModFluids.EELOO_AIR.type != null && ModFluids.EELOO_AIR.type != Fluids.NONE) {
			return ModFluids.EELOO_AIR.type;
		}
		return Fluids.CARBONDIOXIDE;
	}
}
