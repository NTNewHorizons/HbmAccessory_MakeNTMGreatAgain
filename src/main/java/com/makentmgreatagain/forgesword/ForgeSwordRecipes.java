package com.makentmgreatagain.forgesword;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import com.hbm.inventory.OreDictManager;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.RecipesCommon.OreDictStack;
import com.hbm.inventory.recipes.anvil.AnvilRecipes;
import com.hbm.inventory.recipes.anvil.AnvilRecipes.AnvilConstructionRecipe;
import com.hbm.inventory.recipes.anvil.AnvilRecipes.AnvilOutput;
import com.hbm.inventory.recipes.anvil.AnvilSmithingRecipe;
import com.makentmgreatagain.forgesword.ForgeMaterialRegistry.MaterialSpec;

import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.oredict.RecipeSorter;

/**
 * 定制锻刀全套配方注册：
 * <ul>
 *   <li>工作台无限叠料坯料合成（{@link RecipeBilletStack}）</li>
 *   <li>工作台拼装生剑胚（{@link RecipeAssembleForgeSword}，1 剑刃 + 1 把手 + 1 托手 + 0~1 护手）</li>
 *   <li>工作台可选流体容器淬火（{@link RecipeQuenchForgeSword}）</li>
 *   <li>HBM 铁砧压型出部件（{@link AnvilSwordPartRecipe}，钢模不消耗，完整继承 NBT）</li>
 *   <li>HBM 铁砧制造 16 种钢制锻模（2 阶钢砧，4× 钢板）</li>
 * </ul>
 */
public final class ForgeSwordRecipes {

	private ForgeSwordRecipes() {}

	public static void registerStaticRecipes() {
		GameRegistry.addRecipe(new RecipeBilletStack());
		RecipeSorter.register("makentmgreatagain:forge_billet_stack", RecipeBilletStack.class,
				RecipeSorter.Category.SHAPELESS, "after:forge:shapelessore");

		GameRegistry.addRecipe(new RecipeAssembleForgeSword());
		RecipeSorter.register("makentmgreatagain:forge_sword_assemble", RecipeAssembleForgeSword.class,
				RecipeSorter.Category.SHAPELESS, "after:minecraft:shapeless");

		GameRegistry.addRecipe(new RecipeQuenchForgeSword());
		RecipeSorter.register("makentmgreatagain:forge_sword_quench", RecipeQuenchForgeSword.class,
				RecipeSorter.Category.SHAPELESS, "after:minecraft:shapeless");

		// 专属铸造锤：3 钢锭 + 2 木棍
		if(ForgeSwordItems.forging_hammer != null) {
			GameRegistry.addRecipe(new net.minecraftforge.oredict.ShapedOreRecipe(
					new ItemStack(ForgeSwordItems.forging_hammer, 1),
					"SSS", " R ", " R ",
					'S', OreDictManager.STEEL.ingot(),
					'R', "stickWood"));
		}

		// 1 阶钢锻造砧：3 钢块 + 4 钢锭
		if(ForgeSwordItems.forge_anvil != null) {
			GameRegistry.addRecipe(new net.minecraftforge.oredict.ShapedOreRecipe(
					ItemBlockForgeAnvil.createForTier(1),
					"BBB", " S ", "SSS",
					'B', OreDictManager.STEEL.block(),
					'S', OreDictManager.STEEL.ingot()));
		}
	}

	/** 由 IRecipeRegisterListener 在 AnvilRecipes 加载/重载时及 postInit 兜底调用，按类型判重防重复注册。 */
	public static void registerAnvilRecipes() {
		if(ForgeSwordItems.alloy_billet == null || ForgeSwordItems.sword_mold == null
				|| ForgeSwordItems.sword_part == null) {
			return;
		}

		// 1. 16 种钢制锻模：在 2 阶及以上 HBM 铁砧用 4× 钢板构造
		for(int i = 0; i < SwordPartType.VALUES.length; i++) {
			SwordPartType type = SwordPartType.VALUES[i];
			if(!hasMoldConstructionRecipe(type.meta)) {
				AnvilConstructionRecipe rec = new AnvilConstructionRecipe(
						new AStack[] { new OreDictStack(OreDictManager.STEEL.plate(), 4) },
						new AnvilOutput(new ItemStack(ForgeSwordItems.sword_mold, 1, type.meta)))
						.setTier(2);
				AnvilRecipes.constructionRecipes.add(rec);
			}
		}

		// 2. 16 种铁砧压型配方：坯料 + 钢模 -> 部件（钢模不消耗，部件完整继承坯料 NBT）
		for(int i = 0; i < SwordPartType.VALUES.length; i++) {
			SwordPartType type = SwordPartType.VALUES[i];
			if(!hasPartSmithingRecipe(type.meta)) {
				AnvilRecipes.smithingRecipes.add(new AnvilSwordPartRecipe(type));
			}
		}
	}

	private static boolean hasMoldConstructionRecipe(int meta) {
		for(int i = 0; i < AnvilRecipes.constructionRecipes.size(); i++) {
			AnvilConstructionRecipe r = AnvilRecipes.constructionRecipes.get(i);
			if(r == null || r.output == null || r.output.isEmpty()) continue;
			ItemStack out = r.output.get(0).stack;
			if(out != null && out.getItem() == ForgeSwordItems.sword_mold && out.getItemDamage() == meta) {
				return true;
			}
		}
		return false;
	}

	private static boolean hasPartSmithingRecipe(int meta) {
		for(int i = 0; i < AnvilRecipes.smithingRecipes.size(); i++) {
			AnvilSmithingRecipe r = AnvilRecipes.smithingRecipes.get(i);
			if(r instanceof AnvilSwordPartRecipe && ((AnvilSwordPartRecipe) r).partType.meta == meta) {
				return true;
			}
		}
		return false;
	}

	// =========================================================================
	// 铁砧压型配方：坯料 + 钢模 -> 部件（钢模不消耗）
	// =========================================================================

	public static class AnvilSwordPartRecipe extends AnvilSmithingRecipe {
		public final SwordPartType partType;

		public AnvilSwordPartRecipe(SwordPartType partType) {
			super(1,
					ItemSwordPart.createPartFromBillet(partType, ItemAlloyBillet.createSampleBillet("steel", 4)),
					new ComparableStack(ForgeSwordItems.alloy_billet, 1, 0),
					new ComparableStack(ForgeSwordItems.sword_mold, 1, partType.meta));
			this.partType = partType;
			this.makeShapeless();
		}

		@Override
		public boolean doesStackMatch(ItemStack input, AStack recipe) {
			if(input == null) return false;
			if(input.getItem() == ForgeSwordItems.alloy_billet) {
				return recipe.matchesRecipe(new ItemStack(ForgeSwordItems.alloy_billet, 1, 0), false)
						&& ItemAlloyBillet.hasAlloy(input);
			}
			return super.doesStackMatch(input, recipe);
		}

		@Override
		public ItemStack getOutput(ItemStack left, ItemStack right) {
			ItemStack billet = (left != null && left.getItem() == ForgeSwordItems.alloy_billet) ? left : right;
			return ItemSwordPart.createPartFromBillet(this.partType, billet);
		}

		@Override
		public int amountConsumed(int index, boolean mirrored) {
			// 仅消耗坯料（1 个），钢制锻模消耗 0（永久复用）
			boolean isBilletSlot = (!mirrored && index == 0) || (mirrored && index == 1);
			return isBilletSlot ? 1 : 0;
		}
	}

	// =========================================================================
	// 工作台配方 1：无限叠料合金坯料（支持 1~8 份材料 + 可选已有坯料，或 2~9 份材料直接起坯）
	// =========================================================================

	public static class RecipeBilletStack implements IRecipe {

		@Override
		public boolean matches(InventoryCrafting inv, World world) {
			int billets = 0;
			int materials = 0;
			for(int i = 0; i < inv.getSizeInventory(); i++) {
				ItemStack st = inv.getStackInSlot(i);
				if(st == null) continue;
				if(st.getItem() == ForgeSwordItems.alloy_billet) {
					billets++;
					if(billets > 1) return false;
				} else if(ForgeMaterialRegistry.resolve(st) != null) {
					materials++;
				} else {
					return false;
				}
			}
			// 已有坯料时：投入 1~8 份原料无限叠加；无坯料时：投入 2~8 份原料（或含 1 个高阶材质）避免抢占原版 1 锭变粒配方
			if(billets == 1) {
				return materials >= 1 && materials <= 8;
			}
			// 无坯料起新坯：要求至少 2 份原料（杜绝与原版「1 铁锭 → 9 铁粒 / 1 锭 → 其他」冲突）
			return materials >= 2 && materials <= 8;
		}

		@Override
		public ItemStack getCraftingResult(InventoryCrafting inv) {
			Map<String, Integer> comp = new LinkedHashMap<String, Integer>();
			float totalRadSum = 0.0F;
			float totalDigSum = 0.0F;
			float totalHotSum = 0.0F;
			float totalBliSum = 0.0F;
			float totalDesSum = 0.0F;

			for(int i = 0; i < inv.getSizeInventory(); i++) {
				ItemStack st = inv.getStackInSlot(i);
				if(st == null) continue;
				if(st.getItem() == ForgeSwordItems.alloy_billet) {
					NBTTagCompound alloy = ItemAlloyBillet.getAlloyTag(st);
					if(alloy != null && alloy.hasKey("Mats")) {
						int prevTotal = Math.max(0, alloy.getInteger("Total"));
						if(prevTotal > 0) {
							ForgeMaterialRegistry.AlloyProfile prevProf = ForgeMaterialRegistry.computeProfile(alloy);
							totalRadSum += prevProf.hazRad * prevTotal;
							totalDigSum += prevProf.hazDigamma * prevTotal;
							totalHotSum += prevProf.hazHot * prevTotal;
							totalBliSum += prevProf.hazBlinding * prevTotal;
							totalDesSum += prevProf.hazDestructive * prevTotal;
						}
						NBTTagCompound mats = alloy.getCompoundTag("Mats");
						@SuppressWarnings("unchecked")
						Iterator<String> it = mats.func_150296_c().iterator();
						while(it.hasNext()) {
							String k = it.next();
							int c = mats.getInteger(k);
							if(c > 0) {
								Integer prev = comp.get(k);
								comp.put(k, Integer.valueOf((prev != null ? prev.intValue() : 0) + c));
							}
						}
					}
				} else {
					MaterialSpec spec = ForgeMaterialRegistry.resolve(st);
					if(spec == null) return null;
					Integer prev = comp.get(spec.id);
					comp.put(spec.id, Integer.valueOf((prev != null ? prev.intValue() : 0) + 1));

					ForgeMaterialRegistry.HazardBundle hb = ForgeMaterialRegistry.extractHazards(st);
					totalRadSum += hb.rad;
					totalDigSum += hb.digamma;
					totalHotSum += hb.hot;
					totalBliSum += hb.blinding;
					totalDesSum += hb.destructive;
				}
			}
			if(comp.isEmpty()) return null;
			return ItemAlloyBillet.createBillet(comp, totalRadSum, totalDigSum, totalHotSum, totalBliSum, totalDesSum);
		}

		@Override
		public int getRecipeSize() {
			return 9;
		}

		@Override
		public ItemStack getRecipeOutput() {
			return ItemAlloyBillet.createSampleBillet("steel", 2);
		}
	}

	// =========================================================================
	// 工作台配方 2：拼装生剑胚（1 剑刃 + 1 把手 + 1 托手 + 可选 1 护手）
	// =========================================================================

	public static class RecipeAssembleForgeSword implements IRecipe {

		@Override
		public boolean matches(InventoryCrafting inv, World world) {
			ItemStack blade = null, grip = null, pommel = null, guard = null;
			for(int i = 0; i < inv.getSizeInventory(); i++) {
				ItemStack st = inv.getStackInSlot(i);
				if(st == null) continue;
				SwordPartType t = ItemSwordPart.getPartType(st);
				if(t == null) return false;
				switch(t.category) {
				case BLADE:
					if(blade != null) return false;
					blade = st;
					break;
				case GRIP:
					if(grip != null) return false;
					grip = st;
					break;
				case POMMEL:
					if(pommel != null) return false;
					pommel = st;
					break;
				case GUARD:
					if(guard != null) return false;
					guard = st;
					break;
				}
			}
			return blade != null && grip != null && pommel != null;
		}

		@Override
		public ItemStack getCraftingResult(InventoryCrafting inv) {
			ItemStack blade = null, grip = null, pommel = null, guard = null;
			for(int i = 0; i < inv.getSizeInventory(); i++) {
				ItemStack st = inv.getStackInSlot(i);
				if(st == null) continue;
				SwordPartType t = ItemSwordPart.getPartType(st);
				if(t == null) return null;
				switch(t.category) {
				case BLADE:  blade = st; break;
				case GRIP:   grip = st; break;
				case POMMEL: pommel = st; break;
				case GUARD:  guard = st; break;
				}
			}
			if(blade == null || grip == null || pommel == null) return null;
			return ItemCustomForgeSword.assembleBlank(blade, grip, pommel, guard);
		}

		@Override
		public int getRecipeSize() {
			return 4;
		}

		@Override
		public ItemStack getRecipeOutput() {
			return new ItemStack(ForgeSwordItems.custom_forge_sword, 1);
		}
	}

	// =========================================================================
	// 工作台配方 3：可选流体容器淬火（已锻热剑 + 流体容器）
	// =========================================================================

	public static class RecipeQuenchForgeSword implements IRecipe {

		@Override
		public boolean matches(InventoryCrafting inv, World world) {
			ItemStack sword = null;
			ItemStack container = null;
			for(int i = 0; i < inv.getSizeInventory(); i++) {
				ItemStack st = inv.getStackInSlot(i);
				if(st == null) continue;
				if(st.getItem() instanceof ItemCustomForgeSword) {
					if(sword != null) return false;
					if(ItemCustomForgeSword.getState(st) != ItemCustomForgeSword.STATE_FORGED) return false;
					if(ItemCustomForgeSword.getCurrentTempC(st, world) < ForgeSwordEventHandler.MIN_QUENCH_TEMP_C) {
						return false;
					}
					sword = st;
				} else if(QuenchFluidType.fromFluidContainer(st) != null) {
					if(container != null) return false;
					container = st;
				} else {
					return false;
				}
			}
			return sword != null && container != null;
		}

		@Override
		public ItemStack getCraftingResult(InventoryCrafting inv) {
			ItemStack sword = null;
			ItemStack container = null;
			QuenchFluidType quench = null;
			for(int i = 0; i < inv.getSizeInventory(); i++) {
				ItemStack st = inv.getStackInSlot(i);
				if(st == null) continue;
				if(st.getItem() instanceof ItemCustomForgeSword) {
					sword = st;
				} else {
					quench = QuenchFluidType.fromFluidContainer(st);
					container = st;
				}
			}
			if(sword == null || quench == null) return null;

			ItemStack out = sword.copy();
			// 记录入液温度并标记待落地掷骰（在 ItemCraftedEvent 结算淬裂）
			float entryTemp = ItemCustomForgeSword.getCurrentTempC(sword, null);
			int quenchColor = QuenchFluidType.getContainerFluidColor(container, quench);
			ItemCustomForgeSword.applyQuenchPreview(out, quench, quenchColor);
			out.getTagCompound().setString("PendingQuench", quench.id);
			out.getTagCompound().setFloat("PendingQuenchTemp", entryTemp);
			return out;
		}

		@Override
		public int getRecipeSize() {
			return 2;
		}

		@Override
		public ItemStack getRecipeOutput() {
			return new ItemStack(ForgeSwordItems.custom_forge_sword, 1);
		}
	}
}
