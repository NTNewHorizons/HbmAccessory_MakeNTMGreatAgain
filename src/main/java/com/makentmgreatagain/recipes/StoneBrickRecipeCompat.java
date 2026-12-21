package com.makentmgreatagain.recipes;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.RecipesCommon.NBTStack;
import com.hbm.inventory.RecipesCommon.OreDictStack;
import com.hbm.inventory.recipes.ShredderRecipes;
import com.hbm.inventory.recipes.anvil.AnvilRecipes;
import com.hbm.inventory.recipes.anvil.AnvilRecipes.AnvilConstructionRecipe;
import com.hbm.inventory.recipes.anvil.AnvilSmithingRecipe;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import com.hbm.inventory.recipes.loader.GenericRecipes;
import com.hbm.inventory.recipes.loader.SerializableRecipe;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.init.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

/**
 * 统一把原版石砖 ({@link Blocks#stonebrick}) 的各类配方兼容到矿辞 {@code "stoneBricks"}，
 * 让欧罗巴失联的 Eeloo 石砖 ({@link ModBlocks#eeloo_stone_bricks}) 可以直接替代原版石砖：
 * <ul>
 *   <li>HBM 铁砧建筑/锻造配方（含高炉 {@code machine_blast_furnace}、钢炉、复式炼焦炉、回转窑、电动泵、湮灭炉等）；</li>
 *   <li>HBM 全部 {@link GenericRecipes}（装配机、精密装配机、航天装配机、化工厂、砧转装配模板等）；</li>
 *   <li>HBM 粉碎机配方（补齐 Eeloo 石砖/岩石/圆石 → 沙砾）；</li>
 *   <li>工作台合成表（HBM 铁炉、机械臂各套件、铸造排渣口，以及其它模组使用原版石砖的合成表，同时避开原版石砖台阶/楼梯以免与 Eeloo 装饰方块冲突）；</li>
 *   <li>铸造盘、浅铸造池、铸造浇道、铸造池四条配方中的原版平滑石头台阶，允许使用 Eeloo岩石台阶替代。</li>
 * </ul>
 */
public final class StoneBrickRecipeCompat {

	public static final String KEY_STONE_BRICKS = "stoneBricks";
	/** 原版平滑石头台阶与 Eeloo岩石台阶共用的内部矿辞。 */
	public static final String KEY_STONE_SLAB = "mngaStoneSlab";

	private StoneBrickRecipeCompat() {
	}

	/** 幂等确保原版/Eeloo 石砖和岩石台阶都已注册到对应矿辞。 */
	public static void ensureOreDict() {
		registerIfAbsent(KEY_STONE_BRICKS, new ItemStack(Blocks.stonebrick, 1, 0));
		if(ModBlocks.eeloo_stone_bricks != null) {
			registerIfAbsent(KEY_STONE_BRICKS, new ItemStack(ModBlocks.eeloo_stone_bricks, 1, 0));
		}
		registerIfAbsent(KEY_STONE_SLAB, new ItemStack(Blocks.stone_slab, 1, 0));
		if(ModBlocks.eeloo_rock_slab != null) {
			registerIfAbsent(KEY_STONE_SLAB, new ItemStack(ModBlocks.eeloo_rock_slab, 1, 0));
		}
		if(ModBlocks.eeloo_cobblestone_slab != null) {
			registerIfAbsent(KEY_STONE_SLAB, new ItemStack(ModBlocks.eeloo_cobblestone_slab, 1, 0));
		}
	}

	private static void registerIfAbsent(String key, ItemStack target) {
		if(target == null || target.getItem() == null) return;
		List<ItemStack> existing = OreDictionary.getOres(key);
		if(existing != null) {
			for(ItemStack s : existing) {
				if(s == null || s.getItem() != target.getItem()) continue;
				int dmg = s.getItemDamage();
				if(dmg == target.getItemDamage() || dmg == OreDictionary.WILDCARD_VALUE) {
					return;
				}
			}
		}
		OreDictionary.registerOre(key, target.copy());
	}

	private static boolean isVanillaStoneBrickStack(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return false;
		if(stack.getItem() != Item.getItemFromBlock(Blocks.stonebrick)) return false;
		int dmg = stack.getItemDamage();
		return dmg == 0 || dmg == OreDictionary.WILDCARD_VALUE;
	}

	private static boolean isVanillaStoneSlabStack(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return false;
		if(stack.getItem() != Item.getItemFromBlock(Blocks.stone_slab)) return false;
		int dmg = stack.getItemDamage();
		return dmg == 0 || dmg == OreDictionary.WILDCARD_VALUE;
	}

	private static boolean isVanillaStoneBrickAStack(AStack stack) {
		if(!(stack instanceof ComparableStack) || stack instanceof NBTStack) return false;
		ComparableStack comp = (ComparableStack) stack;
		if(comp.item != Item.getItemFromBlock(Blocks.stonebrick)) return false;
		return comp.meta == 0 || comp.meta == OreDictionary.WILDCARD_VALUE;
	}

	/** 把 HBM 铁砧建筑/锻造配方中的原版石砖替换为 {@code OreDictStack("stoneBricks", N)}。 */
	public static void patchAnvilRecipes() {
		ensureOreDict();
		int patched = 0;

		List<AnvilConstructionRecipe> list = AnvilRecipes.getConstruction();
		if(list != null) {
			for(AnvilConstructionRecipe recipe : list) {
				if(recipe == null || recipe.input == null) continue;
				for(int i = 0; i < recipe.input.size(); i++) {
					AStack in = recipe.input.get(i);
					if(isVanillaStoneBrickAStack(in)) {
						recipe.input.set(i, new OreDictStack(KEY_STONE_BRICKS, in.stacksize));
						patched++;
					}
				}
			}
		}

		List<AnvilSmithingRecipe> smithing = AnvilRecipes.getSmithing();
		if(smithing != null && !smithing.isEmpty()) {
			try {
				Field leftField = AnvilSmithingRecipe.class.getDeclaredField("left");
				Field rightField = AnvilSmithingRecipe.class.getDeclaredField("right");
				leftField.setAccessible(true);
				rightField.setAccessible(true);
				for(AnvilSmithingRecipe rec : smithing) {
					if(rec == null) continue;
					Object l = leftField.get(rec);
					if(l instanceof AStack && isVanillaStoneBrickAStack((AStack) l)) {
						leftField.set(rec, new OreDictStack(KEY_STONE_BRICKS, ((AStack) l).stacksize));
						patched++;
					}
					Object r = rightField.get(rec);
					if(r instanceof AStack && isVanillaStoneBrickAStack((AStack) r)) {
						rightField.set(rec, new OreDictStack(KEY_STONE_BRICKS, ((AStack) r).stacksize));
						patched++;
					}
				}
			} catch(Throwable t) {
				MakeNTMGreatAgain.LOG.warn("[StoneBrickCompat] Failed to inspect AnvilSmithingRecipe fields", t);
			}
		}

		if(patched > 0) {
			MakeNTMGreatAgain.LOG.info("[StoneBrickCompat] Patched " + patched + " stonebrick input(s) in AnvilRecipes.");
		}
	}

	/** 替换单个 {@link GenericRecipes} 表中所有原版石砖原料。 */
	public static int patchGenericRecipes(GenericRecipes<?> handler) {
		if(handler == null || handler.recipeOrderedList == null) return 0;
		ensureOreDict();
		int patched = 0;
		for(Object obj : handler.recipeOrderedList) {
			if(!(obj instanceof GenericRecipe)) continue;
			GenericRecipe rec = (GenericRecipe) obj;
			if(rec.inputItem == null) continue;
			for(int i = 0; i < rec.inputItem.length; i++) {
				AStack in = rec.inputItem[i];
				if(isVanillaStoneBrickAStack(in)) {
					rec.inputItem[i] = new OreDictStack(KEY_STONE_BRICKS, in.stacksize);
					patched++;
				}
			}
		}
		return patched;
	}

	/** 按配方表类名查找并修补对应的 {@link GenericRecipes}（供 {@code IRecipeRegisterListener} 调用）。 */
	public static void patchGenericRecipesByName(String recipeClassName) {
		if(recipeClassName == null || SerializableRecipe.recipeHandlers == null) return;
		for(SerializableRecipe handler : SerializableRecipe.recipeHandlers) {
			if(handler instanceof GenericRecipes && recipeClassName.equals(handler.getClass().getSimpleName())) {
				int patched = patchGenericRecipes((GenericRecipes<?>) handler);
				if(patched > 0) {
					MakeNTMGreatAgain.LOG.info("[StoneBrickCompat] Patched " + patched
							+ " stonebrick input(s) in " + recipeClassName + ".");
				}
			}
		}
	}

	/** 修补全部已注册的 {@link GenericRecipes}（兜底，含装配机与航天版扩展表）。 */
	public static void patchAllGenericRecipes() {
		if(SerializableRecipe.recipeHandlers == null) return;
		ensureOreDict();
		int total = 0;
		for(SerializableRecipe handler : SerializableRecipe.recipeHandlers) {
			if(handler instanceof GenericRecipes) {
				total += patchGenericRecipes((GenericRecipes<?>) handler);
			}
		}
		if(total > 0) {
			MakeNTMGreatAgain.LOG.info("[StoneBrickCompat] Patched " + total + " stonebrick input(s) across GenericRecipes.");
		}
	}

	/** 补齐 Eeloo 石砖/雕纹石砖/岩石/圆石 → 沙砾 的粉碎机配方（对齐原版石砖/石头/圆石）。 */
	public static void patchShredderRecipes() {
		boolean changed = false;
		changed |= addShredderIfAbsent(ModBlocks.eeloo_stone_bricks, new ItemStack(Blocks.gravel, 1));
		changed |= addShredderIfAbsent(ModBlocks.eeloo_chiseled_stone_bricks, new ItemStack(Blocks.gravel, 1));
		changed |= addShredderIfAbsent(ModBlocks.eeloo_rock, new ItemStack(Blocks.gravel, 1));
		changed |= addShredderIfAbsent(ModBlocks.eeloo_cobblestone, new ItemStack(Blocks.gravel, 1));
		if(changed) {
			ShredderRecipes.neiShredderRecipes = null;
		}
	}

	private static boolean addShredderIfAbsent(Block block, ItemStack output) {
		if(block == null || output == null || ShredderRecipes.shredderRecipes == null) return false;
		ComparableStack key = new ComparableStack(block);
		if(ShredderRecipes.shredderRecipes.containsKey(key)) return false;
		ShredderRecipes.setRecipe(block, output);
		return true;
	}

	/**
	 * 扫描工作台合成表，把使用原版石砖的配方升级为接受 {@code "stoneBricks"} 矿辞，
	 * 同时把使用原版平滑石头台阶 (meta 0) 的配方升级为接受 Eeloo岩石台阶
	 * （铸造盘、浅铸造池、铸造浇道、铸造池）。
	 * 自动跳过原版石砖台阶/楼梯/石砖本体以及 Eeloo 石砖自身装饰配方，防止合成冲突。
	 */
	@SuppressWarnings("unchecked")
	public static void patchCraftingRecipes() {
		ensureOreDict();
		List<Object> recipes = CraftingManager.getInstance().getRecipeList();
		if(recipes == null || recipes.isEmpty()) return;

		ArrayList<ItemStack> stoneBricksOres = OreDictionary.getOres(KEY_STONE_BRICKS);
		ArrayList<ItemStack> stoneSlabOres = OreDictionary.getOres(KEY_STONE_SLAB);
		int patched = 0;

		for(int i = 0; i < recipes.size(); i++) {
			Object rec = recipes.get(i);
			if(!(rec instanceof IRecipe)) continue;

			ItemStack out = ((IRecipe) rec).getRecipeOutput();
			if(shouldSkipCraftingOutput(out)) continue;

			if(rec instanceof ShapedOreRecipe) {
				Object[] input = ((ShapedOreRecipe) rec).getInput();
				if(input == null) continue;
				boolean hit = false;
				for(int k = 0; k < input.length; k++) {
					if(input[k] instanceof ItemStack) {
						ItemStack ingredient = (ItemStack) input[k];
						if(isVanillaStoneBrickStack(ingredient)) {
							input[k] = stoneBricksOres;
							hit = true;
						} else if(isVanillaStoneSlabStack(ingredient)) {
							input[k] = stoneSlabOres;
							hit = true;
						}
					}
				}
				if(hit) patched++;
			} else if(rec instanceof ShapelessOreRecipe) {
				ArrayList<Object> input = ((ShapelessOreRecipe) rec).getInput();
				if(input == null) continue;
				boolean hit = false;
				for(int k = 0; k < input.size(); k++) {
					Object entry = input.get(k);
					if(entry instanceof ItemStack) {
						ItemStack ingredient = (ItemStack) entry;
						if(isVanillaStoneBrickStack(ingredient)) {
							input.set(k, stoneBricksOres);
							hit = true;
						} else if(isVanillaStoneSlabStack(ingredient)) {
							input.set(k, stoneSlabOres);
							hit = true;
						}
					}
				}
				if(hit) patched++;
			} else if(rec.getClass() == ShapedRecipes.class) {
				ShapedRecipes sr = (ShapedRecipes) rec;
				ShapedOreRecipe converted = convertShapedRecipe(sr, out);
				if(converted != null) {
					recipes.set(i, converted);
					patched++;
				}
			} else if(rec.getClass() == ShapelessRecipes.class) {
				ShapelessRecipes sl = (ShapelessRecipes) rec;
				ShapelessOreRecipe converted = convertShapelessRecipe(sl, out);
				if(converted != null) {
					recipes.set(i, converted);
					patched++;
				}
			}
		}

		if(patched > 0) {
			MakeNTMGreatAgain.LOG.info("[StoneBrickCompat] Patched " + patched + " workbench recipe(s) to accept stoneBricks/stone slab.");
		}
	}

	private static boolean shouldSkipCraftingOutput(ItemStack out) {
		if(out == null || out.getItem() == null) return false;
		Block b = Block.getBlockFromItem(out.getItem());
		if(b == null) return false;
		// 跳过原版石砖本体及其台阶/楼梯，避免与 Eeloo 石砖台阶/楼梯产生配方冲突
		if(b == Blocks.stonebrick || b == Blocks.stone_slab || b == Blocks.stone_brick_stairs) return true;
		if(b == ModBlocks.eeloo_stone_bricks
				|| b == ModBlocks.eeloo_chiseled_stone_bricks
				|| b == ModBlocks.eeloo_stone_bricks_slab
				|| b == ModBlocks.eeloo_stone_bricks_stairs) {
			return true;
		}
		return false;
	}

	private static ShapedOreRecipe convertShapedRecipe(ShapedRecipes sr, ItemStack out) {
		if(sr == null || out == null || sr.recipeItems == null || sr.recipeWidth <= 0 || sr.recipeHeight <= 0) {
			return null;
		}
		boolean hasCompatInput = false;
		for(ItemStack st : sr.recipeItems) {
			if(isVanillaStoneBrickStack(st) || isVanillaStoneSlabStack(st)) {
				hasCompatInput = true;
				break;
			}
		}
		if(!hasCompatInput) return null;

		int w = sr.recipeWidth;
		int h = sr.recipeHeight;
		String[] rows = new String[h];
		List<Object> bindings = new ArrayList<Object>();
		char nextKey = 'A';
		char stoneBrickKey = 'Z';
		char stoneSlabKey = 'Y';
		boolean stoneBrickBound = false;
		boolean stoneSlabBound = false;

		for(int r = 0; r < h; r++) {
			StringBuilder row = new StringBuilder(w);
			for(int c = 0; c < w; c++) {
				int idx = r * w + c;
				ItemStack st = idx < sr.recipeItems.length ? sr.recipeItems[idx] : null;
				if(st == null || st.getItem() == null) {
					row.append(' ');
				} else if(isVanillaStoneBrickStack(st)) {
					row.append(stoneBrickKey);
					if(!stoneBrickBound) {
						bindings.add(Character.valueOf(stoneBrickKey));
						bindings.add(KEY_STONE_BRICKS);
						stoneBrickBound = true;
					}
				} else if(isVanillaStoneSlabStack(st)) {
					row.append(stoneSlabKey);
					if(!stoneSlabBound) {
						bindings.add(Character.valueOf(stoneSlabKey));
						bindings.add(KEY_STONE_SLAB);
						stoneSlabBound = true;
					}
				} else {
					char k = nextKey++;
					while(k == stoneBrickKey || k == stoneSlabKey) k = nextKey++;
					row.append(k);
					ItemStack copy = st.copy();
					copy.stackSize = 1;
					bindings.add(Character.valueOf(k));
					bindings.add(copy);
				}
			}
			rows[r] = row.toString();
		}

		Object[] params = new Object[h + bindings.size()];
		for(int r = 0; r < h; r++) {
			params[r] = rows[r];
		}
		for(int b = 0; b < bindings.size(); b++) {
			params[h + b] = bindings.get(b);
		}
		return new ShapedOreRecipe(out.copy(), params);
	}

	private static ShapelessOreRecipe convertShapelessRecipe(ShapelessRecipes sl, ItemStack out) {
		if(sl == null || out == null || sl.recipeItems == null || sl.recipeItems.isEmpty()) {
			return null;
		}
		boolean hasCompatInput = false;
		for(Object obj : sl.recipeItems) {
			if(obj instanceof ItemStack) {
				ItemStack st = (ItemStack) obj;
				if(isVanillaStoneBrickStack(st) || isVanillaStoneSlabStack(st)) {
					hasCompatInput = true;
					break;
				}
			}
		}
		if(!hasCompatInput) return null;

		Object[] args = new Object[sl.recipeItems.size()];
		for(int k = 0; k < sl.recipeItems.size(); k++) {
			Object obj = sl.recipeItems.get(k);
			if(obj instanceof ItemStack) {
				ItemStack st = (ItemStack) obj;
				if(isVanillaStoneBrickStack(st)) {
					args[k] = KEY_STONE_BRICKS;
				} else if(isVanillaStoneSlabStack(st)) {
					args[k] = KEY_STONE_SLAB;
				} else {
					ItemStack copy = st.copy();
					copy.stackSize = 1;
					args[k] = copy;
				}
			} else {
				args[k] = obj;
			}
		}
		return new ShapelessOreRecipe(out.copy(), args);
	}
}
