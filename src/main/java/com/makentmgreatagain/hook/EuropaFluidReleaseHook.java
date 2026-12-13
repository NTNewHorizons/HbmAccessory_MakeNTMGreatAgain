package com.makentmgreatagain.hook;

import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.inventory.fluid.trait.FluidTrait.FluidReleaseType;
import com.makentmgreatagain.europa.EuropaCleanRoomManager;
import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.europa.EuropaRoomAtmosphere;

import net.minecraft.world.World;

/**
 * 欧罗巴排液管、储罐、火炬塔与管道泄流统一拦截 Hook：
 * <ul>
 *   <li>由 ASM 注入 {@code com.hbm.inventory.fluid.trait.FluidTrait.onRelease(...)}，并由 {@code HBMVersionCompat.onFluidRelease} 同步调用；</li>
 *   <li>室外排放：原样放行，走 HBM 原版/航天版室外污染与释放逻辑；</li>
 *   <li>室内排放（含正压洁净室及泄压中舱室）：自动按 {@code FluidTrait} 分类并入房间气池（O2/CO2 并入主气池、蒸汽自然衰减、SMOKE 由洗涤机慢清、其余气态流体写入顽固杂气 {@code otherGases}）。</li>
 * </ul>
 */
public final class EuropaFluidReleaseHook {

	private EuropaFluidReleaseHook() {}

	/**
	 * @return {@code true} 表示该气体排放已被欧罗巴洁净室气池截留，原 {@code FluidTrait.onRelease} 应立即返回；
	 *         {@code false} 表示室外排放或非气态液体，照常执行原版特性回调。
	 */
	public static boolean interceptFluidRelease(World world, int x, int y, int z,
			FluidType type, FluidTank tank, FluidReleaseType releaseType, int mB) {
		if(world == null || world.isRemote || type == null || type == Fluids.NONE || mB <= 0) return false;
		if(!EuropaLostMode.isEuropaWorld(world)) return false;

		EuropaRoomAtmosphere room = EuropaCleanRoomManager.getRoomAtmosphereAt(world, x, y, z);
		if(room == null) {
			room = EuropaCleanRoomManager.getRoomAtmosphereAt(world, x, y + 1, z);
		}
		if(room == null) {
			return false;
		}
		return room.injectReleasedFluid(type, (float) mB, releaseType);
	}
}
