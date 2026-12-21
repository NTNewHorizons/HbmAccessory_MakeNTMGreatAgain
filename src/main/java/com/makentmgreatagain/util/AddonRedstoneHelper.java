package com.makentmgreatagain.util;

import com.hbm.tileentity.TilePort.PortDef;
import com.hbm.util.fauxpointtwelve.BlockPos;
import com.hbm.util.fauxpointtwelve.DirPos;

import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * 附属机器统一红石 / 比较器工具（交互手感严格对齐 HBM 原版机器）：
 * <ul>
 *   <li><b>拉杆 / 红石信号</b>：与 HBM {@code TileEntityMachineDiesel} / {@code TileEntityMachineTurbofan} /
 *       {@code TileEntityMachineMiningLaser} / {@code TileEntityBatteryBase} 一致——检测核心与所有接口端口，
 *       玩家把拉杆插在机器本体或任意接口上都能直接控制。</li>
 *   <li><b>比较器输出</b>：与 HBM {@code TileEntityMachineBattery} / {@code MachineBigAssTank9000} 一致——
 *       {@code current <= 0} 返回 {@code 0}，大于 {@code 0} 时线性映射至 {@code 1..15}。</li>
 * </ul>
 */
public final class AddonRedstoneHelper {

	private AddonRedstoneHelper() {}

	/** 检测核心格及可选的 {@link PortDef} 接口数组是否收到间接红石信号。 */
	public static boolean isPowered(World world, int coreX, int coreY, int coreZ, PortDef[] ports) {
		if(world == null) return false;
		if(world.isBlockIndirectlyGettingPowered(coreX, coreY, coreZ)) return true;
		if(ports != null) {
			for(PortDef port : ports) {
				if(port == null) continue;
				if(port.portPositions != null) {
					for(BlockPos p : port.portPositions) {
						if(p != null && world.isBlockIndirectlyGettingPowered(p.getX(), p.getY(), p.getZ())) {
							return true;
						}
					}
				}
				if(port.portConnections != null) {
					for(DirPos dp : port.portConnections) {
						if(dp != null && world.isBlockIndirectlyGettingPowered(dp.getX(), dp.getY(), dp.getZ())) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	/** 检测核心格及若干额外坐标（如自定义多方块端口）是否收到间接红石信号。 */
	public static boolean isPowered(World world, int coreX, int coreY, int coreZ, BlockPos... extra) {
		if(world == null) return false;
		if(world.isBlockIndirectlyGettingPowered(coreX, coreY, coreZ)) return true;
		if(extra != null) {
			for(BlockPos p : extra) {
				if(p != null && world.isBlockIndirectlyGettingPowered(p.getX(), p.getY(), p.getZ())) {
					return true;
				}
			}
		}
		return false;
	}

	/** 检测核心格及 {@link Iterable}&lt;{@link BlockPos}&gt; 是否收到间接红石信号。 */
	public static boolean isPowered(World world, int coreX, int coreY, int coreZ, Iterable<BlockPos> extra) {
		if(world == null) return false;
		if(world.isBlockIndirectlyGettingPowered(coreX, coreY, coreZ)) return true;
		if(extra != null) {
			for(BlockPos p : extra) {
				if(p != null && world.isBlockIndirectlyGettingPowered(p.getX(), p.getY(), p.getZ())) {
					return true;
				}
			}
		}
		return false;
	}

	/** HBM 同款比较器标定：0 → 0，>0 → 1..15。 */
	public static byte calcComparator(long current, long max) {
		if(current <= 0L || max <= 0L) return 0;
		double frac = (double) current / (double) max * 15.0D;
		return (byte) MathHelper.clamp_int((int) frac + 1, 0, 15);
	}

	/** HBM 同款比较器标定（浮点进度 0..1）。 */
	public static byte calcComparator(double fraction) {
		if(fraction <= 0.0D) return 0;
		return (byte) MathHelper.clamp_int((int) (fraction * 15.0D) + 1, 0, 15);
	}

	/** 比较器值变动时通知核心与端口周边更新（无额外开销）。 */
	public static void notifyPorts(World world, int coreX, int coreY, int coreZ, Block coreBlock, PortDef[] ports) {
		if(world == null) return;
		if(coreBlock != null) {
			world.func_147453_f(coreX, coreY, coreZ, coreBlock);
		}
		if(ports != null) {
			for(PortDef port : ports) {
				if(port == null || port.portPositions == null) continue;
				for(BlockPos p : port.portPositions) {
					if(p == null || !world.blockExists(p.getX(), p.getY(), p.getZ())) continue;
					Block b = world.getBlock(p.getX(), p.getY(), p.getZ());
					if(b != null) world.func_147453_f(p.getX(), p.getY(), p.getZ(), b);
				}
			}
		}
	}

	/** 比较器工具：按 {@link BlockDummyable} 规则查找核心并转发比较器值。 */
	public static int readDummyableComparator(World world, int x, int y, int z, Class<?> teClass, ComparatorReader reader) {
		Block block = world.getBlock(x, y, z);
		int tx = x, ty = y, tz = z;
		if(block instanceof com.hbm.blocks.BlockDummyable) {
			int[] core = ((com.hbm.blocks.BlockDummyable) block).findCore(world, x, y, z);
			if(core == null) return 0;
			tx = core[0];
			ty = core[1];
			tz = core[2];
		}
		TileEntity te = world.getTileEntity(tx, ty, tz);
		if(te == null || !teClass.isInstance(te)) return 0;
		return reader.read(te);
	}

	public interface ComparatorReader {
		int read(TileEntity core);
	}

	/** 通用布尔切换/设置（ROR FUN:seton!0|1 / FUN:toggle）。 */
	public static Boolean parseToggleOrSet(String name, String[] params, boolean current, String prefixFunc) {
		if((prefixFunc + "toggle").equals(name)) {
			return Boolean.valueOf(!current);
		}
		if((prefixFunc + "seton").equals(name) && params != null && params.length > 0) {
			return Boolean.valueOf(api.hbm.redstoneoverradio.IRORInteractive.parseBool(params[0]));
		}
		return null;
	}
}
