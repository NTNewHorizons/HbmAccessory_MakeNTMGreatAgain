package com.makentmgreatagain.hook;

import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.tileentity.machine.TileEntityMachineIntake;
import com.makentmgreatagain.europa.EuropaCleanRoomManager;
import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.europa.EuropaRoomAtmosphere;
import com.makentmgreatagain.init.ModFluids;

import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * HBM 原版「空气进气机」({@link TileEntityMachineIntake}) 欧罗巴适配钩子：
 * <ul>
 *   <li>在欧罗巴/Eeloo 室外运行时，自动切换输出流体为 {@code Eeloo大气}，供原版玩家接入精馏塔/化工厂；</li>
 *   <li>在欧罗巴/Eeloo 密闭洁净室内运行时，自动切换为 {@code 二氧化碳}（严禁凭空刷出地球富氧空气）；</li>
 *   <li>在其他维度与普通存档中完全不介入，保持 HBM 原版行为不变。</li>
 * </ul>
 */
public final class EuropaIntakeHook {

	private EuropaIntakeHook() {}

	/** 在 {@code TileEntityMachineIntake.updateEntity()} 入口调用：确保端口分发前流体类型已与欧罗巴环境同步。 */
	public static void preUpdate(Object teObj) {
		if(!(teObj instanceof TileEntityMachineIntake)) return;
		TileEntityMachineIntake intake = (TileEntityMachineIntake) teObj;
		World world = intake.getWorldObj();
		if(world == null || world.isRemote) return;
		if(!EuropaLostMode.isEuropaWorld(world)) return;
		if(intake.compair == null) return;

		FluidType target = resolveTargetFluid(world, intake.xCoord, intake.yCoord, intake.zCoord);
		if(target != null && target != Fluids.NONE && intake.compair.getTankType() != target) {
			intake.compair.setTankType(target);
			intake.compair.setFill(0);
			intake.markDirty();
			return;
		}

		// 室内通电抽二氧化碳：按管道/排液管实际抽走的气量，同步从所在房间气池扣除过量 CO2
		if(target == Fluids.CARBONDIOXIDE && intake.power >= intake.getMaxPower() / 20L) {
			int extracted = intake.compair.getMaxFill() - intake.compair.getFill();
			if(extracted > 0) {
				EuropaRoomAtmosphere room = EuropaCleanRoomManager.getRoomAtmosphereAt(
						world, intake.xCoord, intake.yCoord, intake.zCoord);
				if(room == null) {
					room = EuropaCleanRoomManager.getRoomAtmosphereAt(
							world, intake.xCoord, intake.yCoord + 1, intake.zCoord);
				}
				if(room != null) {
					room.exhaustExcessCO2((float) extracted);
				}
			}
		}
	}

	/** 判定该进气机当前是否处于欧罗巴/Eeloo 酸雾世界。 */
	public static boolean isEuropaIntake(Object teObj) {
		if(!(teObj instanceof TileEntityMachineIntake)) return false;
		TileEntityMachineIntake intake = (TileEntityMachineIntake) teObj;
		World world = intake.getWorldObj();
		return world != null && EuropaLostMode.isEuropaWorld(world);
	}

	/** 欧罗巴世界内替代 {@code canConnect(FluidType, ForgeDirection)}：仅允许对应环境气体管道水平接入。 */
	public static boolean canConnectEuropa(Object teObj, Object fluidTypeObj, Object dirObj) {
		if(!(teObj instanceof TileEntityMachineIntake)) return false;
		if(!(fluidTypeObj instanceof FluidType) || !(dirObj instanceof ForgeDirection)) return false;
		ForgeDirection dir = (ForgeDirection) dirObj;
		if(dir == ForgeDirection.UP || dir == ForgeDirection.DOWN) return false;

		TileEntityMachineIntake intake = (TileEntityMachineIntake) teObj;
		FluidType query = (FluidType) fluidTypeObj;
		FluidType current = intake.compair != null ? intake.compair.getTankType() : Fluids.NONE;

		if(current != null && current != Fluids.NONE && current != Fluids.AIR) {
			return query == current;
		}
		World world = intake.getWorldObj();
		FluidType target = world != null
				? resolveTargetFluid(world, intake.xCoord, intake.yCoord, intake.zCoord)
				: getEelooAir();
		return query == target;
	}

	private static FluidType resolveTargetFluid(World world, int x, int y, int z) {
		FluidType eelooAir = getEelooAir();
		if(world == null || world.isRemote) {
			return eelooAir;
		}
		float haze = EuropaCleanRoomManager.getAtmosphereHaze(world, x, y, z);
		return haze >= 0.35F ? eelooAir : Fluids.CARBONDIOXIDE;
	}

	private static FluidType getEelooAir() {
		if(ModFluids.EELOO_AIR != null && ModFluids.EELOO_AIR.type != null && ModFluids.EELOO_AIR.type != Fluids.NONE) {
			return ModFluids.EELOO_AIR.type;
		}
		return Fluids.CARBONDIOXIDE;
	}
}
