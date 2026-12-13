package com.makentmgreatagain.europa;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import com.makentmgreatagain.MakeNTMGreatAgain;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.IWorldGenerator;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;

/**
 * 「欧罗巴失联」(Europa Lost) 模式统一入口与环境判定层。
 *
 * <p>架构解耦原则：全模组所有环境判定均经由 {@link #isEuropaWorld(World)}，绝不硬编码 {@code dim == 0}。
 * 原版 HBM 下由自定义世界类型 {@code europa_lost} 激活主世界；未来若移植航天版 (NTM: Space)，
 * 既可继续作为主世界出生星球（其余星球维度不受酸海影响），也可挂接独立 {@code WorldProvider} 无缝复用。</p>
 */
public final class EuropaLostMode {

	public static final String WORLD_TYPE_NAME = "europa_lost";
	public static final int SEA_LEVEL = 64;

	/** Forge 流体实例，供世界方块 {@link BlockAcidNuclearSeawater} 使用。 */
	public static Fluid FLUID_ACID_NUCLEAR_SEAWATER;

	/** 自定义世界类型：在创建新世界界面选择「欧罗巴失联」时启用。 */
	public static WorldType EUROPA_LOST;

	private static boolean initialized = false;
	/** 服务端经 EuropaAtmosphereSyncPacket 权威确认的欧罗巴维度 ID（仅客户端兜底，防止专用服客户端 WorldType 不同步导致雾霾与雨幕丢失）。 */
	private static volatile int clientSyncedEuropaDim = Integer.MIN_VALUE;

	private EuropaLostMode() {}

	public static void setClientSyncedEuropaDim(boolean inEuropa, int dimId) {
		clientSyncedEuropaDim = inEuropa ? dimId : Integer.MIN_VALUE;
	}

	public static void clearClientSyncedState() {
		clientSyncedEuropaDim = Integer.MIN_VALUE;
	}

	/** 在 preInit 注册方块之前调用：确保 Forge 流体与 WorldType 就绪。 */
	public static void preInit() {
		if(initialized) return;
		initialized = true;

		Fluid existing = FluidRegistry.getFluid("acid_nuclear_seawater");
		if(existing != null) {
			FLUID_ACID_NUCLEAR_SEAWATER = existing;
		} else {
			FLUID_ACID_NUCLEAR_SEAWATER = new Fluid("acid_nuclear_seawater")
					.setDensity(1350)
					.setViscosity(2000)
					.setTemperature(238)
					.setLuminosity(0)
					.setUnlocalizedName("acid_nuclear_seawater");
			FluidRegistry.registerFluid(FLUID_ACID_NUCLEAR_SEAWATER);
		}

		EUROPA_LOST = new WorldTypeEuropaLost(WORLD_TYPE_NAME);
		MakeNTMGreatAgain.LOG.info("[EuropaLost] Registered world type '" + WORLD_TYPE_NAME + "' and Forge fluid 'acid_nuclear_seawater'.");
	}

	/** 在 init 阶段注册事件总线（铁桶腐蚀惩罚、粘滞减速、下界/末地传送门彻底封禁、开局落脚台等）。 */
	public static void registerEvents() {
		// 将欧罗巴海床方块加入 HBM 水泵有效基座列表，使普通水泵放下后可正常显示「酸腐核海水」，一经通电/供汽工作即损毁化为掉落物
		if(com.makentmgreatagain.init.ModBlocks.acid_silt != null) {
			com.hbm.tileentity.machine.TileEntityMachinePumpBase.validBlocks.add(com.makentmgreatagain.init.ModBlocks.acid_silt);
		}
		if(com.makentmgreatagain.init.ModBlocks.corroded_seabed_rock != null) {
			com.hbm.tileentity.machine.TileEntityMachinePumpBase.validBlocks.add(com.makentmgreatagain.init.ModBlocks.corroded_seabed_rock);
		}
		if(com.makentmgreatagain.init.ModBlocks.eeloo_rock != null) {
			com.hbm.tileentity.machine.TileEntityMachinePumpBase.validBlocks.add(com.makentmgreatagain.init.ModBlocks.eeloo_rock);
		}

		EuropaLostEventHandler handler = new EuropaLostEventHandler();
		MinecraftForge.EVENT_BUS.register(handler);
		MinecraftForge.TERRAIN_GEN_BUS.register(handler);
		MinecraftForge.ORE_GEN_BUS.register(handler);
		FMLCommonHandler.instance().bus().register(handler);
	}

	/**
	 * 判断当前存档是否启用了「欧罗巴失联」模式（用于全存档生效规则，如锁定普通难度、封禁下界/末地传送门）。
	 */
	public static boolean isEuropaSave(World world) {
		if(world == null) return false;
		if(world.getWorldInfo() != null && world.getWorldInfo().getTerrainType() != null) {
			WorldType wt = world.getWorldInfo().getTerrainType();
			if((EUROPA_LOST != null && wt == EUROPA_LOST)
					|| WORLD_TYPE_NAME.equalsIgnoreCase(wt.getWorldTypeName())) {
				return true;
			}
		}
		if(world.isRemote && EuropaSaveRecipeController.isActive()) {
			return true;
		}
		return false;
	}

	/**
	 * 判断指定世界维度是否属于「欧罗巴失联」酸海环境：
	 * <ul>
	 *   <li><b>航天版 Eeloo 模式</b>：仅 Sarnus 卫星 Eeloo 维度 ({@code dim = 413026}) 为酸腐核海与欧罗巴大气环境，
	 *       主世界 Kerbin ({@code dim = 0}) 及其他星球/轨道站完全按航天版原生规则运行；</li>
	 *   <li><b>普通 HBM 原版模式</b>：主世界 ({@code dim = 0}) 选用「欧罗巴失联」世界类型时即为酸腐核海世界；</li>
	 *   <li><b>专用服务端联机兜底</b>：客户端同时认可服务端权威同步的维度标记与模式标记，防止多人服 WorldType 未匹配导致雾霾消失。</li>
	 * </ul>
	 */
	public static boolean isEuropaWorld(World world) {
		if(world == null || world.provider == null || world.getWorldInfo() == null) return false;
		int dim = world.provider.dimensionId;
		if(world.isRemote && clientSyncedEuropaDim == dim) {
			return true;
		}
		if(EuropaSpaceCompat.isEelooModeActive()) {
			return dim == EuropaSpaceCompat.getEelooDimensionId();
		}
		if(dim != 0) return false;
		WorldType wt = world.getWorldInfo().getTerrainType();
		if(wt != null && ((EUROPA_LOST != null && wt == EUROPA_LOST)
				|| WORLD_TYPE_NAME.equalsIgnoreCase(wt.getWorldTypeName()))) {
			return true;
		}
		return world.isRemote && EuropaSaveRecipeController.isActive();
	}

	/**
	 * 为 Forge {@link GameRegistry} 中所有已注册的 {@link IWorldGenerator} 包一层欧罗巴隔离拦截器：
	 * <ul>
	 *   <li>在「欧罗巴失联」/ Eeloo 维度内直接短路跳过 HBM 原版 {@code HbmWorldGen}（防地雷、地堡、哑弹、陨石、飞船）、
	 *       {@code NTMWorldGenerator}（防主世界 NBT 发射井与遗迹）、航天版 {@code WorldGeneratorCelestial}
	 *       （防多余氟石/硝石/原版矿/长流程基岩矿）及其他模组的外部世界生成器；</li>
	 *   <li>所有非欧罗巴世界/维度 100% 原样透传，零副作用；方法幂等，可于 {@code loadComplete} 与 {@code serverStarting} 安全调用。</li>
	 * </ul>
	 */
	@SuppressWarnings("unchecked")
	public static void installWorldGeneratorGuard() {
		try {
			Field fGens = GameRegistry.class.getDeclaredField("worldGenerators");
			Field fIdx = GameRegistry.class.getDeclaredField("worldGeneratorIndex");
			Field fSorted = GameRegistry.class.getDeclaredField("sortedGeneratorList");
			fGens.setAccessible(true);
			fIdx.setAccessible(true);
			fSorted.setAccessible(true);

			Set<IWorldGenerator> gens = (Set<IWorldGenerator>) fGens.get(null);
			Map<IWorldGenerator, Integer> index = (Map<IWorldGenerator, Integer>) fIdx.get(null);
			if(gens == null || index == null) return;

			List<IWorldGenerator> snapshot = new ArrayList<IWorldGenerator>(gens);
			int wrappedCount = 0;
			Map<IWorldGenerator, Integer> nextIndex = new HashMap<IWorldGenerator, Integer>(index.size());
			List<IWorldGenerator> nextGens = new ArrayList<IWorldGenerator>(snapshot.size());

			for(IWorldGenerator gen : snapshot) {
				if(gen == null) continue;
				Integer weight = index.get(gen);
				if(weight == null) weight = Integer.valueOf(0);
				if(gen instanceof EuropaGuardedWorldGenerator) {
					nextGens.add(gen);
					nextIndex.put(gen, weight);
				} else {
					IWorldGenerator wrapped = new EuropaGuardedWorldGenerator(gen);
					nextGens.add(wrapped);
					nextIndex.put(wrapped, weight);
					wrappedCount++;
				}
			}

			if(wrappedCount > 0) {
				gens.clear();
				gens.addAll(nextGens);
				index.clear();
				index.putAll(nextIndex);
				fSorted.set(null, null);
				MakeNTMGreatAgain.LOG.info("[EuropaLost] Guarded " + wrappedCount
						+ " IWorldGenerator(s) against spawning stray mines/structures/ores on Europa/Eeloo.");
			}
		} catch(Throwable t) {
			MakeNTMGreatAgain.LOG.warn("[EuropaLost] Failed to install IWorldGenerator guard: " + t.getMessage());
		}
	}

	private static final class EuropaGuardedWorldGenerator implements IWorldGenerator {
		private final IWorldGenerator delegate;

		EuropaGuardedWorldGenerator(IWorldGenerator delegate) {
			this.delegate = delegate;
		}

		@Override
		public void generate(Random random, int chunkX, int chunkZ, World world,
				IChunkProvider chunkGenerator, IChunkProvider chunkProvider) {
			if(EuropaLostMode.isEuropaWorld(world)) return;
			delegate.generate(random, chunkX, chunkZ, world, chunkGenerator, chunkProvider);
		}
	}
}
