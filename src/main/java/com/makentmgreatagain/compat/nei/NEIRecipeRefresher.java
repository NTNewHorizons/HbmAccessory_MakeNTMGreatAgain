package com.makentmgreatagain.compat.nei;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.hbm.handler.nei.ArcFurnaceSolidHandler;
import com.hbm.handler.nei.CentrifugeRecipeHandler;
import com.hbm.handler.nei.CrystallizerRecipeHandler;
import com.hbm.handler.nei.ElectrolyserFluidHandler;
import com.hbm.handler.nei.FractioningHandler;
import com.hbm.handler.nei.MixerHandler;
import com.hbm.handler.nei.NEIUniversalHandler;
import com.hbm.handler.nei.PyroHandler;
import com.hbm.handler.nei.RotaryFurnaceHandler;
import com.hbm.inventory.recipes.ArcFurnaceRecipes;
import com.hbm.inventory.recipes.CentrifugeRecipes;
import com.hbm.inventory.recipes.CrystallizerRecipes;
import com.hbm.inventory.recipes.ElectrolyserFluidRecipes;
import com.hbm.inventory.recipes.FractionRecipes;
import com.hbm.inventory.recipes.MixerRecipes;
import com.hbm.inventory.recipes.PyroOvenRecipes;
import com.hbm.inventory.recipes.RotaryFurnaceRecipes;
import com.hbm.main.NEIRegistry;
import com.hbm.util.Tuple.Pair;

import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.GuiUsageRecipe;

/**
 * 仅客户端 + 已安装 NEI 时通过反射调用的配方快照刷新器。
 *
 * <p>HBM 本体继承自 {@link NEIUniversalHandler} 的 8 个处理器会在构造时把配方表一次性拷贝到
 * {@code handler.recipes} 字段中，后续动态增删配方（如切入/切出「欧罗巴失联」存档或 {@code /ntmreload}）
 * 不会自动反映到 NEI 中。本类在每次切换欧罗巴配方状态时重建这 8 个处理器的 {@code recipes} 列表。</p>
 */
public final class NEIRecipeRefresher {

	private NEIRecipeRefresher() {}

	/** 刷新所有已注册的受影响 HBM {@link NEIUniversalHandler} 实例的配方快照。 */
	public static void refreshAll() {
		IdentityHashMap<NEIUniversalHandler, Boolean> targets = new IdentityHashMap<NEIUniversalHandler, Boolean>();

		collectFromList(targets, NEIRegistry.handlers);
		try {
			collectFromList(targets, GuiCraftingRecipe.craftinghandlers);
		} catch(Throwable ignored) {}
		try {
			collectFromList(targets, GuiUsageRecipe.usagehandlers);
		} catch(Throwable ignored) {}

		if(targets.isEmpty()) return;

		for(NEIUniversalHandler handler : targets.keySet()) {
			HashMap<?, ?> fresh = fetchFreshRecipes(handler);
			if(fresh == null) continue;
			List<Pair<Object, Object>> rebuilt = new ArrayList<Pair<Object, Object>>(fresh.size());
			for(Map.Entry<?, ?> entry : fresh.entrySet()) {
				rebuilt.add(new Pair<Object, Object>(entry.getKey(), entry.getValue()));
			}
			synchronized(handler.recipes) {
				handler.recipes.clear();
				handler.recipes.addAll(rebuilt);
			}
		}
	}

	private static void collectFromList(IdentityHashMap<NEIUniversalHandler, Boolean> out, List<?> list) {
		if(list == null || list.isEmpty()) return;
		List<?> snapshot = new ArrayList<Object>(list);
		for(Object obj : snapshot) {
			if(obj instanceof NEIUniversalHandler) {
				out.put((NEIUniversalHandler) obj, Boolean.TRUE);
			}
		}
	}

	private static HashMap<?, ?> fetchFreshRecipes(NEIUniversalHandler handler) {
		if(handler instanceof ArcFurnaceSolidHandler) {
			return ArcFurnaceRecipes.getSolidRecipes();
		}
		if(handler instanceof CentrifugeRecipeHandler) {
			return CentrifugeRecipes.getRecipes();
		}
		if(handler instanceof CrystallizerRecipeHandler) {
			return CrystallizerRecipes.getRecipes();
		}
		if(handler instanceof ElectrolyserFluidHandler) {
			return ElectrolyserFluidRecipes.getRecipes();
		}
		if(handler instanceof FractioningHandler) {
			return FractionRecipes.getFractionRecipesForNEI();
		}
		if(handler instanceof MixerHandler) {
			return MixerRecipes.getRecipes();
		}
		if(handler instanceof PyroHandler) {
			return PyroOvenRecipes.getRecipes();
		}
		if(handler instanceof RotaryFurnaceHandler) {
			return RotaryFurnaceRecipes.getRecipes();
		}
		return null;
	}
}
