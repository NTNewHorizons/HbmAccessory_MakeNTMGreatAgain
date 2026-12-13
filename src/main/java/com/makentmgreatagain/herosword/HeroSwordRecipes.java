package com.makentmgreatagain.herosword;

import com.hbm.inventory.FluidStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.recipes.ArcFurnaceRecipes;
import com.hbm.inventory.recipes.ArcFurnaceRecipes.ArcFurnaceRecipe;
import com.hbm.inventory.recipes.AssemblyMachineRecipes;
import com.hbm.inventory.recipes.BlastFurnaceRecipesNT;
import com.hbm.inventory.recipes.BreederRecipes;
import com.hbm.inventory.recipes.BreederRecipes.BreederRecipe;
import com.hbm.inventory.recipes.ChemicalPlantRecipes;
import com.hbm.inventory.recipes.CrystallizerRecipes;
import com.hbm.inventory.recipes.CrystallizerRecipes.CrystallizerRecipe;
import com.hbm.inventory.recipes.GenericRecipeNoPower;
import com.hbm.inventory.recipes.OutgasserRecipes;
import com.hbm.inventory.recipes.OutgasserRecipes.OutgasserRecipe;
import com.hbm.inventory.recipes.ParticleAcceleratorRecipes;
import com.hbm.inventory.recipes.ParticleAcceleratorRecipes.ParticleAcceleratorRecipe;
import com.hbm.inventory.recipes.PressRecipes;
import com.hbm.inventory.recipes.PyroOvenRecipes;
import com.hbm.inventory.recipes.PyroOvenRecipes.PyroOvenRecipe;
import com.hbm.inventory.recipes.anvil.AnvilRecipes;
import com.hbm.inventory.recipes.anvil.AnvilSmithingRecipe;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import com.hbm.items.machine.ItemStamp.StampType;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.init.ModFluids;
import com.makentmgreatagain.init.ModItems;
import com.makentmgreatagain.recipes.HeatChemicalRecipe;
import com.makentmgreatagain.recipes.LargeChemicalFactoryRecipes;
import com.makentmgreatagain.recipes.RecipeRegistrar;

import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * 英雄剑 16 阶全流程配方注册中心（防重载丢失、严格判重、全阶 NEI 可查）。
 */
public final class HeroSwordRecipes {

	private HeroSwordRecipes() { }

	private static boolean staticRegistered = false;

	/** 工作台（1 阶 + 欧罗巴三重共鸣）与原版熔炉（2 阶），在 CommonProxy.init 调用一次 */
	public static void registerStaticRecipes() {
		if(staticRegistered || HeroSwordItems.hero_sword_01_fractured == null) return;
		staticRegistered = true;

		// 1 阶：断裂英雄剑 — 2× 钢锭 + 1× 铁锭 + 2× 钢板 + 1× 木棍
		GameRegistry.addShapedRecipe(
				new ItemStack(HeroSwordItems.hero_sword_01_fractured, 1),
				" IS",
				"PS ",
				"KP ",
				'S', new ItemStack(com.hbm.items.ModItems.ingot_steel),
				'I', new ItemStack(Items.iron_ingot),
				'P', new ItemStack(com.hbm.items.ModItems.plate_steel),
				'K', new ItemStack(Items.stick));

		// 2 阶：破碎英雄剑 — 熔炉烧炼软化
		GameRegistry.addSmelting(
				HeroSwordItems.hero_sword_01_fractured,
				new ItemStack(HeroSwordItems.hero_sword_02_shattered, 1),
				1.5F);
	}

	/** 供 IRecipeRegisterListener 按表名回调，保证 /ntmreload 后全部配方保留且不重复 */
	public static void onRecipeLoad(String recipeClassName) {
		if(HeroSwordItems.hero_sword_01_fractured == null) return;

		if("AnvilRecipes".equals(recipeClassName)) {
			registerAnvilRecipes();
		} else if("PressRecipes".equals(recipeClassName)) {
			registerPressRecipes();
		} else if("BlastFurnaceRecipesNT".equals(recipeClassName)) {
			registerBlastFurnaceRecipes();
		} else if("ChemicalPlantRecipes".equals(recipeClassName)) {
			registerChemicalPlantRecipes();
			registerLargeChemicalExclusiveRecipes();
		} else if("PyroOvenRecipes".equals(recipeClassName)) {
			registerPyroOvenRecipes();
		} else if("AssemblyMachineRecipes".equals(recipeClassName)) {
			registerAssemblyRecipes();
		} else if("ArcFurnaceRecipes".equals(recipeClassName)) {
			registerArcFurnaceRecipes();
		} else if("CrystallizerRecipes".equals(recipeClassName)) {
			registerCrystallizerRecipes();
		} else if("BreederRecipes".equals(recipeClassName)) {
			registerBreederRecipes();
		} else if("OutgasserRecipes".equals(recipeClassName)) {
			registerOutgasserRecipes();
		} else if("ParticleAcceleratorRecipes".equals(recipeClassName)) {
			registerParticleAcceleratorRecipes();
		}
	}

	/** postInit 兜底注册（防止某些 HBM 配方表未触发额外监听） */
	public static void registerAllMachineRecipesFallback() {
		if(HeroSwordItems.hero_sword_01_fractured == null) return;
		registerAnvilRecipes();
		registerPressRecipes();
		registerBlastFurnaceRecipes();
		registerChemicalPlantRecipes();
		registerLargeChemicalExclusiveRecipes();
		registerPyroOvenRecipes();
		registerAssemblyRecipes();
		registerArcFurnaceRecipes();
		registerCrystallizerRecipes();
		registerBreederRecipes();
		registerOutgasserRecipes();
		registerParticleAcceleratorRecipes();
	}

	/** 3 阶（T2 铁砧锻接钢板）+ 7 阶①（T3 铁砧覆 16 颗钻石） */
	public static void registerAnvilRecipes() {
		addAnvilSmithingIfMissing(2,
				new ItemStack(HeroSwordItems.hero_sword_03_welded, 1),
				new ComparableStack(HeroSwordItems.hero_sword_02_shattered, 1),
				new ComparableStack(com.hbm.items.ModItems.plate_steel, 4));

		addAnvilSmithingIfMissing(3,
				new ItemStack(HeroSwordItems.hero_blank_07_diamond_clad, 1),
				new ComparableStack(HeroSwordItems.hero_sword_06_etched, 1),
				new ComparableStack(Items.diamond, 16));
	}

	private static void addAnvilSmithingIfMissing(int tier, ItemStack out, ComparableStack left, ComparableStack right) {
		for(AnvilSmithingRecipe rec : AnvilRecipes.smithingRecipes) {
			if(rec == null) continue;
			ItemStack existing = rec.getSimpleOutput();
			if(existing != null && existing.getItem() == out.getItem()) return;
		}
		AnvilRecipes.smithingRecipes.add(new AnvilSmithingRecipe(tier, out, left, right));
	}

	/** 4 阶：金属冲压机（平冲模）锻平 */
	public static void registerPressRecipes() {
		PressRecipes.makeRecipe(StampType.FLAT,
				new ComparableStack(HeroSwordItems.hero_sword_03_welded),
				HeroSwordItems.hero_sword_04_pressed);
	}

	/** 5 阶：高炉（Stage 4 + 16× 高级合金锭） */
	public static void registerBlastFurnaceRecipes() {
		if(ModItems.ingot_advanced_alloy == null) return;
		RecipeRegistrar.add(BlastFurnaceRecipesNT.INSTANCE,
				(GenericRecipeNoPower) new GenericRecipeNoPower("makentmgreatagain.hero.stage05")
						.setDuration(1_200)
						.inputItems(
								new ComparableStack(HeroSwordItems.hero_sword_04_pressed, 1),
								new ComparableStack(ModItems.ingot_advanced_alloy, 16))
						.outputItems(new ItemStack(HeroSwordItems.hero_sword_05_alloy, 1)));
	}

	/** 6 阶：化工厂（Stage 5 + 2× 星辉锭 + 500 mB 氢氟酸） */
	public static void registerChemicalPlantRecipes() {
		if(ModFluids.HYDROFLUORIC_ACID == null || ModFluids.HYDROFLUORIC_ACID.type == null) return;
		RecipeRegistrar.add(ChemicalPlantRecipes.INSTANCE,
				new GenericRecipe("makentmgreatagain.hero.stage06")
						.setup(400, 1_500)
						.inputItems(
								new ComparableStack(HeroSwordItems.hero_sword_05_alloy, 1),
								new ComparableStack(com.hbm.items.ModItems.ingot_starmetal, 2))
						.inputFluids(new FluidStack(ModFluids.HYDROFLUORIC_ACID.type, 500))
						.outputItems(new ItemStack(HeroSwordItems.hero_sword_06_etched, 1)));
	}

	/** 7 阶②：热解炉（英雄剑坯(覆钻) + 1000 mB 石油气或重油 → 重铸英雄剑(淬火)） */
	public static void registerPyroOvenRecipes() {
		addPyroIfMissing(HeroSwordItems.hero_blank_07_diamond_clad, Fluids.PETROLEUM, 1_000, HeroSwordItems.hero_sword_07_quenched, 300);
		addPyroIfMissing(HeroSwordItems.hero_blank_07_diamond_clad, Fluids.HEAVYOIL,  1_000, HeroSwordItems.hero_sword_07_quenched, 300);
	}

	private static void addPyroIfMissing(Item inItem, com.hbm.inventory.fluid.FluidType fluid, int amount, Item outItem, int duration) {
		if(inItem == null || outItem == null || fluid == null || fluid == Fluids.NONE) return;
		for(PyroOvenRecipe r : PyroOvenRecipes.recipes) {
			if(r == null || r.outputItem == null || r.inputFluid == null) continue;
			if(r.outputItem.getItem() == outItem && r.inputFluid.type == fluid) return;
		}
		PyroOvenRecipes.recipes.add(new PyroOvenRecipe(duration)
				.in(new ComparableStack(inItem, 1))
				.in(new FluidStack(fluid, amount))
				.out(new ItemStack(outItem, 1)));
	}

	/** 8 阶①（装配碳化钨/PEEK/金板 → 未煅钨钴剑坯）+ 13 阶①（装配稳态X/气凝胶/铒镜片 → 未煅异晶剑坯） */
	public static void registerAssemblyRecipes() {
		if(ModItems.powder_cobalt_tungsten_ingot != null && ModItems.ingot_peek != null) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE,
					new GenericRecipe("makentmgreatagain.hero.stage08_blank")
							.setup(300, 2_500)
							.inputItems(
									new ComparableStack(HeroSwordItems.hero_sword_07_quenched, 1),
									new ComparableStack(ModItems.powder_cobalt_tungsten_ingot, 4),
									new ComparableStack(ModItems.ingot_peek, 2),
									new ComparableStack(com.hbm.items.ModItems.plate_gold, 2))
							.outputItems(new ItemStack(HeroSwordItems.hero_blank_08_wc_0, 1)));
		}

		if(ModItems.crystal_xen != null && ModItems.ingot_aerogel != null && ModItems.erbium_polarized_lens != null) {
			RecipeRegistrar.add(AssemblyMachineRecipes.INSTANCE,
					new GenericRecipe("makentmgreatagain.hero.stage13_blank")
							.setup(400, 10_000)
							.inputItems(
									new ComparableStack(HeroSwordItems.hero_sword_12_bred, 1),
									new ComparableStack(ModItems.crystal_xen, 4),
									new ComparableStack(ModItems.ingot_aerogel, 4),
									new ComparableStack(ModItems.erbium_polarized_lens, 2))
							.outputItems(new ItemStack(HeroSwordItems.hero_blank_13_xen_0, 1)));
		}
	}

	/** 8 阶②（电弧炉 4 遍煅烧）+ 13 阶②（电弧炉 2 遍煅烧） */
	public static void registerArcFurnaceRecipes() {
		addArcSolidIfMissing(HeroSwordItems.hero_blank_08_wc_0, HeroSwordItems.hero_blank_08_wc_1);
		addArcSolidIfMissing(HeroSwordItems.hero_blank_08_wc_1, HeroSwordItems.hero_blank_08_wc_2);
		addArcSolidIfMissing(HeroSwordItems.hero_blank_08_wc_2, HeroSwordItems.hero_blank_08_wc_3);
		addArcSolidIfMissing(HeroSwordItems.hero_blank_08_wc_3, HeroSwordItems.hero_sword_08_tungsten);

		addArcSolidIfMissing(HeroSwordItems.hero_blank_13_xen_0, HeroSwordItems.hero_blank_13_xen_1);
		addArcSolidIfMissing(HeroSwordItems.hero_blank_13_xen_1, HeroSwordItems.hero_sword_13_xen);
	}

	private static void addArcSolidIfMissing(Item in, Item out) {
		if(in == null || out == null) return;
		ComparableStack key = new ComparableStack(in);
		if(ArcFurnaceRecipes.occupiedSolid.contains(key)) return;
		ArcFurnaceRecipes.register(key, new ArcFurnaceRecipe().solid(new ItemStack(out, 1)));
		ArcFurnaceRecipes.fastCacheSolid.clear();
	}

	/** 9 阶：结晶器（Stage 8 + 6000 mB Sa酸） */
	public static void registerCrystallizerRecipes() {
		CrystallizerRecipes.registerRecipe(
				new ComparableStack(HeroSwordItems.hero_sword_08_tungsten),
				new CrystallizerRecipe(HeroSwordItems.hero_sword_09_crystallized, 600),
				new FluidStack(Fluids.SCHRABIDIC, 6_000));
	}

	/** 11 阶 & 15 阶：大型催化化工厂独占配方（本体化工厂不可见） */
	public static void registerLargeChemicalExclusiveRecipes() {
		if(ModItems.plate_welded_platinum != null && !LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.hero.stage11")) {
			HeatChemicalRecipe r11 = new HeatChemicalRecipe("makentmgreatagain.hero.stage11", 500_000);
			r11.setup(600, 100_000L);
			r11.inputItems(
					new ComparableStack(HeroSwordItems.hero_sword_10_nuke_quenched, 1),
					new ComparableStack(ModItems.plate_welded_platinum, 16));
			r11.inputFluids(new FluidStack(Fluids.AMAT, 16_000));
			r11.outputItems(new ItemStack(HeroSwordItems.hero_sword_11_platinum, 1));
			r11.setIcon(new ItemStack(HeroSwordItems.hero_sword_11_platinum, 1));
			LargeChemicalFactoryRecipes.registerExclusive(r11);
		}

		if(ModItems.ingot_condensed_neutronium != null
				&& ModFluids.STRANGE_QUARK != null && ModFluids.STRANGE_QUARK.type != null
				&& !LargeChemicalFactoryRecipes.hasExclusive("makentmgreatagain.hero.stage15")) {
			HeatChemicalRecipe r15 = new HeatChemicalRecipe("makentmgreatagain.hero.stage15", 850_000);
			r15.setup(1_200, 250_000L);
			r15.inputItems(
					new ComparableStack(HeroSwordItems.hero_sword_14_collider, 1),
					new ComparableStack(ModItems.ingot_condensed_neutronium, 2));
			r15.inputFluids(new FluidStack(ModFluids.STRANGE_QUARK.type, 16_000));
			r15.outputItems(new ItemStack(HeroSwordItems.hero_sword_15_neutron, 1));
			r15.setIcon(new ItemStack(HeroSwordItems.hero_sword_15_neutron, 1));
			LargeChemicalFactoryRecipes.registerExclusive(r15);
		}
	}

	/** 12 阶：原版增殖堆兜底（单 tick 门槛 500，另有核爆发生器 50,000 通量与 RBMK 辐照通道） */
	public static void registerBreederRecipes() {
		BreederRecipes.recipes.put(
				new ComparableStack(HeroSwordItems.hero_sword_11_platinum),
				new BreederRecipe(new ItemStack(HeroSwordItems.hero_sword_12_bred, 1), 500));
	}

	/** 12 阶：RBMK 辐照通道 / 聚变增殖炉（原生 OutgasserHandler NEI 可查） */
	public static void registerOutgasserRecipes() {
		ComparableStack key = new ComparableStack(HeroSwordItems.hero_sword_11_platinum);
		if(!OutgasserRecipes.recipes.containsKey(key)) {
			OutgasserRecipes.recipes.put(key, new OutgasserRecipe(new ItemStack(HeroSwordItems.hero_sword_12_bred, 1), null));
		}
	}

	/** 14 阶：粒子加速器（Stage 13 + 1× Spark 粒子胶囊，25,000 动量） */
	public static void registerParticleAcceleratorRecipes() {
		for(ParticleAcceleratorRecipe rec : ParticleAcceleratorRecipes.recipes) {
			if(rec != null && rec.output1 != null && rec.output1.getItem() == HeroSwordItems.hero_sword_14_collider) {
				return;
			}
		}
		ParticleAcceleratorRecipes.recipes.add(new ParticleAcceleratorRecipe(
				new ComparableStack(HeroSwordItems.hero_sword_13_xen),
				new ComparableStack(com.hbm.items.ModItems.particle_sparkticle),
				25_000,
				new ItemStack(HeroSwordItems.hero_sword_14_collider, 1),
				new ItemStack(com.hbm.items.ModItems.particle_empty, 1)));
		MakeNTMGreatAgain.LOG.info("[HeroSword] Registered Particle Accelerator recipe for Stage 14.");
	}
}
