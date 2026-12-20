package com.hbm.inventory.recipes;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.hbm.inventory.OreDictManager.*;
import static com.hbm.inventory.material.Mats.*;
import static com.hbm.inventory.material.MaterialShapes.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.stream.JsonWriter;
import com.hbm.inventory.FluidStack;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.RecipesCommon.OreDictStack;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.inventory.recipes.loader.SerializableRecipe;
import com.hbm.items.ModItems;
import com.hbm.items.machine.ItemFluidIcon;
import com.hbm.items.machine.ItemScraps;

import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraftforge.oredict.OreDictionary;

public class RotaryFurnaceRecipes extends SerializableRecipe {

	public static List<RotaryFurnaceRecipe> recipes = new ArrayList();

	@Override
	public void registerDefaults() {

		recipes.add(new RotaryFurnaceRecipe(new MaterialStack(MAT_STEEL, INGOT.q(1)), 100, 100, new OreDictStack(IRON.ingot()), new OreDictStack(COAL.gem())));
		recipes.add(new RotaryFurnaceRecipe(new MaterialStack(MAT_STEEL, INGOT.q(1)), 100, 100, new OreDictStack(IRON.ingot()), new OreDictStack(ANY_COKE.gem())));

		recipes.add(new RotaryFurnaceRecipe(new MaterialStack(MAT_STEEL, INGOT.q(2)), 200, 25, new OreDictStack(IRON.fragment(), 9), new OreDictStack(COAL.gem())));
		recipes.add(new RotaryFurnaceRecipe(new MaterialStack(MAT_STEEL, INGOT.q(3)), 200, 25, new OreDictStack(IRON.fragment(), 9), new OreDictStack(ANY_COKE.gem())));
		recipes.add(new RotaryFurnaceRecipe(new MaterialStack(MAT_STEEL, INGOT.q(4)), 400, 25, new OreDictStack(IRON.fragment(), 9), new OreDictStack(ANY_COKE.gem()), new ComparableStack(ModItems.powder_flux)));

		recipes.add(new RotaryFurnaceRecipe(new MaterialStack(MAT_DESH, INGOT.q(1)), 100, 200, new FluidStack(Fluids.LIGHTOIL, 100), new ComparableStack(ModItems.powder_desh_ready)));

		recipes.add(new RotaryFurnaceRecipe(new MaterialStack(MAT_GUNMETAL, INGOT.q(4)), 200, 100, new OreDictStack(CU.ingot(), 3), new OreDictStack(AL.ingot(), 1)));
		recipes.add(new RotaryFurnaceRecipe(new MaterialStack(MAT_WEAPONSTEEL, INGOT.q(1)), 200, 400, new FluidStack(Fluids.GAS_COKER, 100), new OreDictStack(STEEL.ingot(), 1), new ComparableStack(ModItems.powder_flux, 2)));
		recipes.add(new RotaryFurnaceRecipe(new MaterialStack(MAT_SATURN, INGOT.q(2)), 200, 400, new FluidStack(Fluids.REFORMGAS, 250), new OreDictStack(DURA.dust(), 4), new OreDictStack(CU.dust())));
		recipes.add(new RotaryFurnaceRecipe(new MaterialStack(MAT_SATURN, INGOT.q(4)), 200, 300, new FluidStack(Fluids.REFORMGAS, 250), new OreDictStack(DURA.dust(), 4), new OreDictStack(CU.dust()), new OreDictStack(BORAX.dust())));
		recipes.add(new RotaryFurnaceRecipe(new MaterialStack(MAT_ALUMINIUM, INGOT.q(2)), 100, 400, new FluidStack(Fluids.SODIUM_ALUMINATE, 150)));
		recipes.add(new RotaryFurnaceRecipe(new MaterialStack(MAT_ALUMINIUM, INGOT.q(3)), 40, 200, new FluidStack(Fluids.SODIUM_ALUMINATE, 150), new ComparableStack(ModItems.powder_flux, 2)));
		recipes.add(new RotaryFurnaceRecipe(new MaterialStack(MAT_TITANIUM, INGOT.q(4)), 40, 100, new FluidStack(Fluids.TITANIUM_TETRACHLORIDE, 1_000), new ComparableStack(ModItems.powder_flux, 1)));
	}

	public static HashMap getRecipes() {

		ensureIngotDustCompat();
		HashMap<Object, Object> recipes = new HashMap<Object, Object>();

		for(RotaryFurnaceRecipe recipe : RotaryFurnaceRecipes.recipes) {

			int size = recipe.ingredients.length + (recipe.fluid != null ? 1 : 0);
			Object[] array = new Object[size];

			for(int i = 0; i < recipe.ingredients.length; i++) {
				array[i] = recipe.ingredients[i];
			}

			if(recipe.fluid != null) array[size - 1] = ItemFluidIcon.make(recipe.fluid);

			recipes.put(array, ItemScraps.create(recipe.output, true));
		}

		return recipes;
	}

	public static RotaryFurnaceRecipe getRecipe(FluidType fluid, ItemStack... inputs) {

		ensureIngotDustCompat();
		outer:
		for(RotaryFurnaceRecipe recipe : recipes) {
			
			// never try to match if a fluid is required and our tank doesn't match it
			if(recipe.fluid != null && recipe.fluid.type != fluid) continue;

			List<AStack> recipeList = new ArrayList();
			for(AStack ingredient : recipe.ingredients) recipeList.add(ingredient);

			for(int i = 0; i < inputs.length; i++) {

				ItemStack inputStack = inputs[i];

				if(inputStack != null) {

					boolean hasMatch = false;
					Iterator<AStack> iterator = recipeList.iterator();

					while(iterator.hasNext()) {
						AStack recipeStack = iterator.next();

						if(recipeStack.matchesRecipe(inputStack, true) && inputStack.stackSize >= recipeStack.stacksize) {
							hasMatch = true;
							recipeList.remove(recipeStack);
							break;
						}
					}

					if(!hasMatch) {
						continue outer;
					}
				}
			}

			if(recipeList.isEmpty()) return recipe;
		}

		return null;
	}

	/**
	 * 让只接受锭的配方同样接受能直接熔炼成该锭的粉。
	 * 每次配方重载后数组里的原料都会被还原，因此这里在访问配方时按需包装。
	 */
	private static void ensureIngotDustCompat() {

		for(RotaryFurnaceRecipe recipe : recipes) {
			for(int i = 0; i < recipe.ingredients.length; i++) {
				AStack ingredient = recipe.ingredients[i];

				if(ingredient instanceof OreDictStack && !(ingredient instanceof IngotDustStack)) {
					OreDictStack ore = (OreDictStack) ingredient;

					if(ore.name != null && ore.name.toLowerCase(Locale.ROOT).startsWith("ingot")) {
						List<ItemStack> dusts = findSmeltableDusts(ore);

						if(!dusts.isEmpty()) {
							recipe.ingredients[i] = new IngotDustStack(ore.name, ore.stacksize, dusts);
						}
					}
				}
			}
		}
	}

	/**
	 * 从原版熔炉配方中找出能直接烧成指定锭的粉。
	 * 只收矿辞为 dust* 或名字带 powder/dust 的输入，避免把矿石、碎片等也混进来。
	 */
	private static List<ItemStack> findSmeltableDusts(OreDictStack ingotStack) {

		List<ItemStack> dusts = new ArrayList<ItemStack>();
		Map smelting = FurnaceRecipes.smelting().getSmeltingList();

		for(Object obj : smelting.entrySet()) {
			Map.Entry entry = (Map.Entry) obj;
			ItemStack input = (ItemStack) entry.getKey();

			if(input == null || !isDust(input)) continue;

			ItemStack result = FurnaceRecipes.smelting().getSmeltingResult(input);
			if(result == null || result.stackSize <= 0) continue;

			ItemStack ingot = result.copy();
			ingot.stackSize = 1;

			if(!ingotStack.matchesRecipe(ingot, true)) continue;

			boolean duplicate = false;
			for(ItemStack dust : dusts) {
				if(dust.getItem() == input.getItem() && dust.getItemDamage() == input.getItemDamage()) {
					duplicate = true;
					break;
				}
			}

			if(!duplicate) {
				ItemStack dust = input.copy();
				dust.stackSize = 1;
				dusts.add(dust);
			}
		}

		return dusts;
	}

	private static boolean isDust(ItemStack stack) {

		int[] ids = OreDictionary.getOreIDs(stack);

		if(ids != null) {
			for(int id : ids) {
				String name = OreDictionary.getOreName(id);

				if(name != null && name.toLowerCase(Locale.ROOT).startsWith("dust")) return true;
			}
		}

		String name = stack.getItem().getUnlocalizedName(stack).toLowerCase(Locale.ROOT);
		return name.contains("powder") || name.contains("dust");
	}

	@Override
	public String getFileName() {
		return "hbmRotaryFurnace.json";
	}

	@Override
	public Object getRecipeObject() {
		return recipes;
	}

	@Override
	public void deleteRecipes() {
		recipes.clear();
	}

	@Override
	public void readRecipe(JsonElement recipe) {
		JsonObject obj = (JsonObject) recipe;

		AStack[] inputs = this.readAStackArray(obj.get("inputs").getAsJsonArray());
		FluidStack fluid = obj.has("fluid") ? this.readFluidStack(obj.get("fluid").getAsJsonArray()) : null;

		JsonArray array = obj.get("output").getAsJsonArray();
		MaterialStack stack = new MaterialStack(Mats.matByName.get(array.get(0).getAsString()), array.get(1).getAsInt());

		int duration = obj.get("duration").getAsInt();
		int steam = obj.get("steam").getAsInt();

		recipes.add(new RotaryFurnaceRecipe(stack, duration, steam, fluid, inputs));
	}

	@Override
	public void writeRecipe(Object obj, JsonWriter writer) throws IOException {
		RotaryFurnaceRecipe recipe = (RotaryFurnaceRecipe) obj;

		writer.name("inputs").beginArray();
		for(AStack aStack : recipe.ingredients) {
			this.writeAStack(aStack, writer);
		}
		writer.endArray();

		if(recipe.fluid != null) {
			writer.name("fluid");
			this.writeFluidStack(recipe.fluid, writer);
		}

		writer.name("output").beginArray();
		writer.setIndent("");
		writer.value(recipe.output.material.names[0]).value(recipe.output.amount);
		writer.endArray();
		writer.setIndent("  ");

		writer.name("duration").value(recipe.duration);
		writer.name("steam").value(recipe.steam);
	}

	/**
	 * 锭/粉共用原料：匹配、NEI 展示都同时包含原矿辞锭和可熔炼成该锭的粉。
	 * 继承 OreDictStack 以便原有配方去重和 JSON 写出逻辑无需改动。
	 */
	private static class IngotDustStack extends OreDictStack {

		private final List<ItemStack> dusts;

		public IngotDustStack(String name, int stacksize, List<ItemStack> dusts) {
			super(name, stacksize);
			this.dusts = new ArrayList<ItemStack>();

			for(ItemStack dust : dusts) {
				ItemStack copy = dust.copy();
				copy.stackSize = 1;
				this.dusts.add(copy);
			}
		}

		@Override
		public boolean matchesRecipe(ItemStack stack, boolean ignoreSize) {

			if(stack == null) return false;
			if(!ignoreSize && stack.stackSize < this.stacksize) return false;
			if(super.matchesRecipe(stack, true)) return true;

			for(ItemStack dust : dusts) {
				if(dust.getItem() == stack.getItem() && dust.getItemDamage() == stack.getItemDamage()) return true;
			}

			return false;
		}

		@Override
		public List<ItemStack> extractForNEI() {

			List<ItemStack> stacks = new ArrayList<ItemStack>();

			for(ItemStack stack : super.extractForNEI()) {
				stacks.add(stack);
			}

			for(ItemStack dust : dusts) {
				ItemStack copy = dust.copy();
				copy.stackSize = this.stacksize;
				stacks.add(copy);
			}

			return stacks;
		}

		@Override
		public OreDictStack copy() {
			return new IngotDustStack(this.name, this.stacksize, this.dusts);
		}

		@Override
		public OreDictStack copy(int stacksize) {
			return new IngotDustStack(this.name, stacksize, this.dusts);
		}
	}

	public static class RotaryFurnaceRecipe {

		public AStack[] ingredients;
		public FluidStack fluid;
		public MaterialStack output;
		public int duration;
		public int steam;

		public RotaryFurnaceRecipe(MaterialStack output, int duration, int steam, FluidStack fluid, AStack... ingredients) {
			this.ingredients = ingredients;
			this.fluid = fluid;
			this.output = output;
			this.duration = duration;
			this.steam = steam;
		}

		public RotaryFurnaceRecipe(MaterialStack output, int duration, int steam, AStack... ingredients) {
			this(output, duration, steam, null, ingredients);
		}
	}
}
