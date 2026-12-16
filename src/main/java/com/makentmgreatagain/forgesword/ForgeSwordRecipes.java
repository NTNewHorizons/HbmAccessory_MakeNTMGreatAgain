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

		GameRegistry.addRecipe(new RecipeHeatTreatForgeSword());
		RecipeSorter.register("makentmgreatagain:forge_sword_heattreat", RecipeHeatTreatForgeSword.class,
				RecipeSorter.Category.SHAPELESS, "after:minecraft:shapeless");

		GameRegistry.addRecipe(new RecipeClayCoatForgeSword());
		RecipeSorter.register("makentmgreatagain:forge_sword_claycoat", RecipeClayCoatForgeSword.class,
				RecipeSorter.Category.SHAPELESS, "after:minecraft:shapeless");

		// 专属铸造锤：5 钢锭 + 2 木棍（重锤造型，避免与钢镐 SSS/ R / R 冲突）
		if(ForgeSwordItems.forging_hammer != null) {
			GameRegistry.addRecipe(new net.minecraftforge.oredict.ShapedOreRecipe(
					new ItemStack(ForgeSwordItems.forging_hammer, 1),
					"SSS", "SRS", " R ",
					'S', OreDictManager.STEEL.ingot(),
					'R', "stickWood"));
		}

		// 1 阶钢锻造砧：3 钢块 + 4 钢锭
		if(ForgeSwordItems.forge_anvil_steel != null) {
			GameRegistry.addRecipe(new net.minecraftforge.oredict.ShapedOreRecipe(
					new ItemStack(ForgeSwordItems.forge_anvil_steel, 1),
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

		// 3. 2~6 阶独立锻造砧升级配方（HBM 铁砧锻造：上一级砧 + 该等级材料锭 × 16）
		registerAnvilUpgradeSmithing(ForgeSwordItems.forge_anvil_steel, ForgeSwordItems.forge_anvil_cobalt,
				new OreDictStack(OreDictManager.CO.ingot(), BlockForgeAnvil.UPGRADE_INGOT_COUNT));
		registerAnvilUpgradeSmithing(ForgeSwordItems.forge_anvil_cobalt, ForgeSwordItems.forge_anvil_desh,
				new OreDictStack(OreDictManager.DESH.ingot(), BlockForgeAnvil.UPGRADE_INGOT_COUNT));
		registerAnvilUpgradeSmithing(ForgeSwordItems.forge_anvil_desh, ForgeSwordItems.forge_anvil_ferrouranium,
				new ComparableStack(com.hbm.items.ModItems.ingot_ferrouranium, BlockForgeAnvil.UPGRADE_INGOT_COUNT));
		registerAnvilUpgradeSmithing(ForgeSwordItems.forge_anvil_ferrouranium, ForgeSwordItems.forge_anvil_bismuth_bronze,
				new OreDictStack(OreDictManager.BBRONZE.ingot(), BlockForgeAnvil.UPGRADE_INGOT_COUNT));
		registerAnvilUpgradeSmithing(ForgeSwordItems.forge_anvil_bismuth_bronze, ForgeSwordItems.forge_anvil_combine_steel,
				new OreDictStack(OreDictManager.CMB.ingot(), BlockForgeAnvil.UPGRADE_INGOT_COUNT));
	}

	private static void registerAnvilUpgradeSmithing(BlockForgeAnvil prevAnvil, BlockForgeAnvil nextAnvil, AStack materialStack) {
		if(prevAnvil == null || nextAnvil == null || materialStack == null) return;
		if(hasAnvilUpgradeRecipe(nextAnvil)) return;
		AnvilRecipes.smithingRecipes.add(new AnvilSmithingRecipe(
				1,
				new ItemStack(nextAnvil, 1),
				new ComparableStack(prevAnvil, 1),
				materialStack).makeShapeless());
	}

	private static boolean hasAnvilUpgradeRecipe(BlockForgeAnvil targetAnvil) {
		net.minecraft.item.Item targetItem = net.minecraft.item.Item.getItemFromBlock(targetAnvil);
		if(targetItem == null) return false;
		for(int i = 0; i < AnvilRecipes.smithingRecipes.size(); i++) {
			AnvilSmithingRecipe r = AnvilRecipes.smithingRecipes.get(i);
			if(r == null) continue;
			ItemStack out = r.getSimpleOutput();
			if(out != null && out.getItem() == targetItem) {
				return true;
			}
		}
		return false;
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

		private static final int MAX_DISTINCT_MATERIALS = 48;
		private static final int MAX_BILLET_TOTAL = 100000;

		@Override
		public boolean matches(InventoryCrafting inv, World world) {
			int billets = 0;
			int hammers = 0;
			int materials = 0;
			ItemStack existingBillet = null;
			for(int i = 0; i < inv.getSizeInventory(); i++) {
				ItemStack st = inv.getStackInSlot(i);
				if(st == null) continue;
				if(st.getItem() == ForgeSwordItems.alloy_billet) {
					billets++;
					if(billets > 1) return false;
					existingBillet = st;
				} else if(st.getItem() instanceof ItemForgingHammer) {
					hammers++;
					if(hammers > 1) return false;
				} else if(ForgeMaterialRegistry.resolve(st) != null) {
					materials++;
				} else {
					return false;
				}
			}
			// 1. 已有坯料 + 1~8 份材料：无限叠料（绝不与任何原版/HBM 配方冲突）
			if(billets == 1 && hammers == 0) {
				if(materials < 1 || materials > 8) return false;
				NBTTagCompound alloy = ItemAlloyBillet.getAlloyTag(existingBillet);
				if(alloy != null) {
					if(alloy.getInteger("Total") + materials > MAX_BILLET_TOTAL) return false;
					if(alloy.hasKey("Mats") && alloy.getCompoundTag("Mats").func_150296_c().size() >= MAX_DISTINCT_MATERIALS) {
						// 已达材质种类上限时，仅允许继续叠加已有成分
						NBTTagCompound mats = alloy.getCompoundTag("Mats");
						for(int i = 0; i < inv.getSizeInventory(); i++) {
							ItemStack st = inv.getStackInSlot(i);
							if(st == null || st.getItem() == ForgeSwordItems.alloy_billet) continue;
							MaterialSpec sp = ForgeMaterialRegistry.resolve(st);
							if(sp == null || !mats.hasKey(sp.id)) return false;
						}
					}
				}
				return true;
			}
			// 2. 起新坯：必须放 1× 铸造锤 + 1~8 份任意材料（铸造锤留格扣 1 耐久，彻底杜绝挤掉原版/HBM 坯料与工具配方）
			return billets == 0 && hammers == 1 && materials >= 1 && materials <= 8;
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
				if(st.getItem() instanceof ItemForgingHammer) continue;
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
			// 记录原始保存温度与时间戳，落地掷骰时按服务端实时 worldTime 精确换算入液温度
			NBTTagCompound srcData = ItemCustomForgeSword.getData(sword);
			float savedTemp = (srcData != null && srcData.hasKey("TempC"))
					? srcData.getFloat("TempC") : ItemCustomForgeSword.AMBIENT_TEMP_C;
			long savedTick = (srcData != null) ? srcData.getLong("LastTempTick") : 0L;
			int quenchColor = QuenchFluidType.getContainerFluidColor(container, quench);
			ItemCustomForgeSword.applyQuenchPreview(out, quench, quenchColor);
			out.getTagCompound().setString("PendingQuench", quench.id);
			out.getTagCompound().setFloat("PendingQuenchTemp", savedTemp);
			out.getTagCompound().setLong("PendingQuenchTick", savedTick);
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

	// =========================================================================
	// 工作台配方 4：二次热处理（已淬火剑 + 1000mB 油类 >=180°C 回火 / 低温 <=80°C 深冷）
	// =========================================================================

	public static class RecipeHeatTreatForgeSword implements IRecipe {

		@Override
		public boolean matches(InventoryCrafting inv, World world) {
			ItemStack sword = null;
			QuenchFluidType fluid = null;
			for(int i = 0; i < inv.getSizeInventory(); i++) {
				ItemStack st = inv.getStackInSlot(i);
				if(st == null) continue;
				if(st.getItem() instanceof ItemCustomForgeSword) {
					if(sword != null) return false;
					if(ItemCustomForgeSword.getState(st) != ItemCustomForgeSword.STATE_QUENCHED) return false;
					if(ItemCustomForgeSword.getHeatTreatment(st) != ItemCustomForgeSword.HeatTreatment.NONE) return false;
					sword = st;
				} else {
					QuenchFluidType q = QuenchFluidType.fromFluidContainer(st);
					if(q != QuenchFluidType.OIL && q != QuenchFluidType.CRYO) return false;
					if(fluid != null) return false;
					fluid = q;
				}
			}
			if(sword == null || fluid == null) return false;
			float temp = ItemCustomForgeSword.getCurrentTempC(sword, world);
			if(fluid == QuenchFluidType.OIL) return temp >= 180.0F;
			return temp <= 80.0F;
		}

		@Override
		public ItemStack getCraftingResult(InventoryCrafting inv) {
			ItemStack sword = null;
			QuenchFluidType fluid = null;
			for(int i = 0; i < inv.getSizeInventory(); i++) {
				ItemStack st = inv.getStackInSlot(i);
				if(st == null) continue;
				if(st.getItem() instanceof ItemCustomForgeSword) sword = st;
				else fluid = QuenchFluidType.fromFluidContainer(st);
			}
			if(sword == null || fluid == null) return null;

			ItemCustomForgeSword.HeatTreatment ht = (fluid == QuenchFluidType.OIL)
					? ItemCustomForgeSword.HeatTreatment.OIL_TEMPER
					: ItemCustomForgeSword.HeatTreatment.CRYO_TREAT;
			ItemStack out = sword.copy();
			ItemCustomForgeSword.applyHeatTreatment(out, ht);
			out.getTagCompound().setString("PendingHeatTreat", ht.id);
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

	// =========================================================================
	// 工作台配方 5：覆土烧刃前处理（已锻造未淬火剑 + 黏土球 / 黏土块 / 石英粉）
	// =========================================================================

	public static class RecipeClayCoatForgeSword implements IRecipe {

		private static boolean isClayCoatingMaterial(ItemStack st) {
			if(st == null || st.getItem() == null) return false;
			if(st.getItem() == net.minecraft.init.Items.clay_ball) return true;
			if(st.getItem() == net.minecraft.item.Item.getItemFromBlock(net.minecraft.init.Blocks.clay)) return true;
			return com.hbm.items.ModItems.powder_quartz != null && st.getItem() == com.hbm.items.ModItems.powder_quartz;
		}

		@Override
		public boolean matches(InventoryCrafting inv, World world) {
			ItemStack sword = null;
			int clayCount = 0;
			for(int i = 0; i < inv.getSizeInventory(); i++) {
				ItemStack st = inv.getStackInSlot(i);
				if(st == null) continue;
				if(st.getItem() instanceof ItemCustomForgeSword) {
					if(sword != null) return false;
					if(ItemCustomForgeSword.getState(st) != ItemCustomForgeSword.STATE_FORGED) return false;
					if(ItemCustomForgeSword.isClayCoated(st) || ItemCustomForgeSword.isClayQuenched(st)) return false;
					sword = st;
				} else if(isClayCoatingMaterial(st)) {
					clayCount++;
					if(clayCount > 1) return false;
				} else {
					return false;
				}
			}
			return sword != null && clayCount == 1;
		}

		@Override
		public ItemStack getCraftingResult(InventoryCrafting inv) {
			ItemStack sword = null;
			for(int i = 0; i < inv.getSizeInventory(); i++) {
				ItemStack st = inv.getStackInSlot(i);
				if(st != null && st.getItem() instanceof ItemCustomForgeSword) {
					sword = st;
					break;
				}
			}
			if(sword == null) return null;
			ItemStack out = sword.copy();
			ItemCustomForgeSword.setClayCoated(out, true);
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
