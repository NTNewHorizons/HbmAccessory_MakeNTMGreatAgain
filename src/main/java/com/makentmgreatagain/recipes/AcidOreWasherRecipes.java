package com.makentmgreatagain.recipes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.hbm.inventory.FluidStack;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.RecipesCommon.OreDictStack;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.ItemEnums.EnumChunkType;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.init.HBMCompat;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.init.ModFluids;
import com.makentmgreatagain.init.ModItems;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

/**
 * 工业酸洗洗矿机（Industrial Acid Ore Washer）可扩展配方注册表。
 *
 * <p>设计目标：
 * <ul>
 *   <li>支持任意 {@code (固体矿岩 AStack, 洗涤流体 FluidStack) -> (副产气体/废液 FluidStack, 最多 6 路独立概率与数量区间固体输出)}；</li>
 *   <li>后续新增其他酸液（硫酸、氢氟酸、酸腐核海水等）或矿岩配方，只需在 {@link #init()} 或外部调用 {@link #register(WasherRecipe)}，
 *       酸洗釜液面颜色、溅射粒子颜色、抓斗实时矿块渲染与 NEI 页面全部自动适配，无需改动机器或渲染代码。</li>
 * </ul>
 */
public final class AcidOreWasherRecipes {

	/** 单条固体概率产出：按 {@code chance} 判定是否产出，产出时在 {@code [minCount, maxCount]} 间均匀随机。 */
	public static final class WasherOutput {
		public final ItemStack stack;
		public final float chance;
		public final int minCount;
		public final int maxCount;

		public WasherOutput(ItemStack template, float chance, int minCount, int maxCount) {
			this.stack = template.copy();
			this.stack.stackSize = Math.max(1, minCount);
			this.chance = Math.max(0.0F, Math.min(1.0F, chance));
			this.minCount = Math.max(1, minCount);
			this.maxCount = Math.max(this.minCount, maxCount);
		}

		public ItemStack roll(Random rand, float chanceMultiplier) {
			float effChance = Math.min(1.0F, this.chance * Math.max(1.0F, chanceMultiplier));
			if(effChance < 1.0F && rand.nextFloat() > effChance) {
				return null;
			}
			int count = this.minCount;
			if(this.maxCount > this.minCount) {
				count += rand.nextInt(this.maxCount - this.minCount + 1);
			}
			ItemStack res = this.stack.copy();
			res.stackSize = count;
			return res;
		}
	}

	/** 一条酸洗洗矿配方。 */
	public static final class WasherRecipe {
		public final String id;
		public final AStack solidInput;
		public final FluidStack fluidInput;
		public final FluidStack fluidOutput; // 可为 null
		public final int duration;
		public final long powerPerTick;
		public final int bathColor; // <= 0 时自动使用 fluidInput.type.getColor()
		public final List<WasherOutput> outputs;

		public WasherRecipe(String id, AStack solidInput, FluidStack fluidInput, FluidStack fluidOutput,
				int duration, long powerPerTick, int bathColor, List<WasherOutput> outputs) {
			this.id = id;
			this.solidInput = solidInput;
			this.fluidInput = fluidInput;
			this.fluidOutput = fluidOutput;
			this.duration = Math.max(20, duration);
			this.powerPerTick = Math.max(1L, powerPerTick);
			this.bathColor = bathColor;
			this.outputs = Collections.unmodifiableList(new ArrayList<WasherOutput>(outputs));
		}

		public int resolveBathColor() {
			if(this.bathColor > 0) return this.bathColor;
			if(this.fluidInput != null && this.fluidInput.type != null) {
				int c = this.fluidInput.type.getColor();
				if(c != 0) return c;
			}
			return 0xA8DF54;
		}

		public boolean matches(ItemStack solid, FluidType fluid) {
			if(solid == null || fluid == null || this.solidInput == null || this.fluidInput == null) return false;
			if(this.fluidInput.type != fluid) return false;
			if(solid.stackSize < this.solidInput.stacksize) return false;
			return this.solidInput.matchesRecipe(solid, true);
		}

		@SideOnly(Side.CLIENT)
		@SuppressWarnings("unchecked")
		public ItemStack[] getDisplaySolidInputs() {
			if(this.solidInput instanceof ComparableStack) {
				ComparableStack cs = (ComparableStack) this.solidInput;
				if(cs.meta == OreDictionary.WILDCARD_VALUE && cs.item != null) {
					List<ItemStack> sub = new ArrayList<ItemStack>();
					cs.item.getSubItems(cs.item, null, sub);
					if(!sub.isEmpty()) {
						ItemStack[] arr = new ItemStack[sub.size()];
						for(int i = 0; i < sub.size(); i++) {
							ItemStack copy = sub.get(i).copy();
							copy.stackSize = Math.max(1, cs.stacksize);
							arr[i] = copy;
						}
						return arr;
					}
					return new ItemStack[] { new ItemStack(cs.item, Math.max(1, cs.stacksize), 0) };
				}
				return new ItemStack[] { cs.toStack() };
			}
			if(this.solidInput instanceof OreDictStack) {
				OreDictStack od = (OreDictStack) this.solidInput;
				List<ItemStack> ores = OreDictionary.getOres(od.name);
				if(ores != null && !ores.isEmpty()) {
					ItemStack[] arr = new ItemStack[ores.size()];
					for(int i = 0; i < ores.size(); i++) {
						ItemStack copy = ores.get(i).copy();
						copy.stackSize = Math.max(1, od.stacksize);
						arr[i] = copy;
					}
					return arr;
				}
			}
			return new ItemStack[0];
		}
	}

	private static final List<WasherRecipe> RECIPES = new ArrayList<WasherRecipe>();

	private AcidOreWasherRecipes() {}

	/** 注册一条配方（按 id 幂等判重，不重复注册）。 */
	public static void register(WasherRecipe recipe) {
		if(recipe == null || recipe.id == null || recipe.solidInput == null || recipe.fluidInput == null) return;
		if(recipe.fluidInput.type == null || recipe.fluidInput.type == Fluids.NONE) return;
		for(int i = 0; i < RECIPES.size(); i++) {
			if(recipe.id.equals(RECIPES.get(i).id)) return;
		}
		RECIPES.add(recipe);
	}

	/** 供后续扩展使用的便捷构造入口。 */
	public static void register(String id, AStack solidInput, FluidStack fluidInput, FluidStack fluidOutput,
			int duration, long powerPerTick, WasherOutput... outputs) {
		List<WasherOutput> list = new ArrayList<WasherOutput>(outputs.length);
		for(WasherOutput out : outputs) {
			if(out != null && out.stack != null && out.stack.getItem() != null) {
				list.add(out);
			}
		}
		if(list.isEmpty()) return;
		register(new WasherRecipe(id, solidInput, fluidInput, fluidOutput, duration, powerPerTick, -1, list));
	}

	private static FluidType addonFluid(ModFluids.FluidDef def) {
		return (def != null && def.type != null) ? def.type : Fluids.NONE;
	}

	private static final String[] EUROPA_RECIPE_IDS = new String[] {
		"mnga.washer.eeloo_rock_hcl",
		"mnga.washer.acid_silt_phosphoric",
		"mnga.washer.corroded_seabed_nitric",
		"mnga.washer.eeloo_rock_fluorosulfuric"
	};

	/** 在 postInit（HBM 流体与物品全部就绪后）初始化通用酸洗配方，并按当前环境挂载/卸载欧罗巴专属酸洗配方。 */
	public static void init() {
		FluidType so2 = addonFluid(ModFluids.SULFUR_DIOXIDE);

		// 通用配方 1：1× 石墨页岩 + 500 mB 硫酸 → 250 mB 二氧化硫
		//    + 50% 1~2 石墨粉 / 40% 1~2 锂粉 / 25% 1~2 石棉粉 / 15% 1 铌粉 / 8% 1 稀土矿石块
		if(com.hbm.blocks.ModBlocks.stone_gneiss != null && ModItems.powder_graphite != null
				&& Fluids.SULFURIC_ACID != null && so2 != Fluids.NONE) {
			register("mnga.washer.stone_gneiss_sulfuric",
					new ComparableStack(com.hbm.blocks.ModBlocks.stone_gneiss, 1),
					new FluidStack(Fluids.SULFURIC_ACID, 500),
					new FluidStack(so2, 250),
					140, 450L,
					new WasherOutput(new ItemStack(ModItems.powder_graphite), 0.50F, 1, 2),
					new WasherOutput(new ItemStack(com.hbm.items.ModItems.powder_lithium), 0.40F, 1, 2),
					new WasherOutput(new ItemStack(com.hbm.items.ModItems.powder_asbestos), 0.25F, 1, 2),
					new WasherOutput(new ItemStack(com.hbm.items.ModItems.powder_niobium), 0.15F, 1, 1),
					new WasherOutput(new ItemStack(com.hbm.items.ModItems.chunk_ore, 1, EnumChunkType.RARE.ordinal()), 0.08F, 1, 1));
		}

		// 通用配方 2：1× 异虫蜂巢块（任意变体） + 500 mB 碱液 → 250 mB 增强异虫信息素
		//    + 55% 1~3 生物质 / 40% 1~2 异虫肉 / 15% 1 囊腺 / 30% 1~2 硫粉 / 25% 1~2 硝石粉
		if(com.hbm.blocks.ModBlocks.glyphid_base != null && Fluids.LYE != null && Fluids.PHEROMONE_M != null) {
			register("mnga.washer.glyphid_base_lye",
					new ComparableStack(com.hbm.blocks.ModBlocks.glyphid_base, 1, OreDictionary.WILDCARD_VALUE),
					new FluidStack(Fluids.LYE, 500),
					new FluidStack(Fluids.PHEROMONE_M, 250),
					120, 400L,
					new WasherOutput(new ItemStack(com.hbm.items.ModItems.biomass), 0.55F, 1, 3),
					new WasherOutput(new ItemStack(com.hbm.items.ModItems.glyphid_meat), 0.40F, 1, 2),
					new WasherOutput(new ItemStack(com.hbm.items.ModItems.glyphid_gland), 0.15F, 1, 1),
					new WasherOutput(new ItemStack(com.hbm.items.ModItems.sulfur), 0.30F, 1, 2),
					new WasherOutput(new ItemStack(com.hbm.items.ModItems.niter), 0.25F, 1, 2));
		}

		setEuropaRecipesEnabled(com.makentmgreatagain.europa.EuropaSaveRecipeController.isContentActive());
		MakeNTMGreatAgain.LOG.info("AcidOreWasherRecipes: registered " + RECIPES.size() + " acid ore washing recipe(s).");
	}

	/** 动态挂载或卸载 4 条依赖欧罗巴专属矿岩的酸洗配方（仅航天版或欧罗巴失联存档显示）。 */
	public static void setEuropaRecipesEnabled(boolean enabled) {
		for(int i = RECIPES.size() - 1; i >= 0; i--) {
			String id = RECIPES.get(i).id;
			for(String euId : EUROPA_RECIPE_IDS) {
				if(euId.equals(id)) {
					RECIPES.remove(i);
					break;
				}
			}
		}
		if(!enabled) return;

		FluidType hcl = HBMCompat.hcl();
		FluidType phosphoric = addonFluid(ModFluids.PHOSPHORIC_ACID);
		FluidType seabedLeach = addonFluid(ModFluids.SEABED_LEACH_LIQUOR);
		FluidType fluorosulfuric = addonFluid(ModFluids.FLUOROSULFURIC_ACID);
		FluidType sif4 = addonFluid(ModFluids.SILICON_TETRAFLUORIDE);

		// 欧罗巴 1：1× Eeloo岩石（精准采集） + 500 mB 盐酸 → 250 mB 氯气
		if(ModBlocks.eeloo_rock != null && ModItems.eeloo_sulfide_concentrate != null
				&& hcl != null && hcl != Fluids.NONE && Fluids.CHLORINE != null) {
			register("mnga.washer.eeloo_rock_hcl",
					new ComparableStack(ModBlocks.eeloo_rock, 1),
					new FluidStack(hcl, 500),
					new FluidStack(Fluids.CHLORINE, 250),
					120, 400L,
					new WasherOutput(new ItemStack(Blocks.gravel), 0.45F, 1, 3),
					new WasherOutput(new ItemStack(ModItems.eeloo_sulfide_concentrate), 0.35F, 1, 2),
					new WasherOutput(new ItemStack(com.hbm.items.ModItems.fluorite), 0.30F, 1, 3),
					new WasherOutput(new ItemStack(Items.glowstone_dust), 0.20F, 1, 2),
					new WasherOutput(new ItemStack(com.hbm.items.ModItems.powder_boron), 0.10F, 1, 1));
		}

		// 欧罗巴 2：1× 酸蚀淤泥 + 400 mB 磷酸 → 250 mB 核蚀浸出母液（共 6 项产物）
		if(ModBlocks.acid_silt != null && ModItems.gypsum != null
				&& phosphoric != Fluids.NONE && seabedLeach != Fluids.NONE) {
			register("mnga.washer.acid_silt_phosphoric",
					new ComparableStack(ModBlocks.acid_silt, 1),
					new FluidStack(phosphoric, 400),
					new FluidStack(seabedLeach, 250),
					100, 350L,
					new WasherOutput(new ItemStack(Items.clay_ball), 0.50F, 1, 3),
					new WasherOutput(new ItemStack(com.hbm.items.ModItems.niter), 0.35F, 1, 2),
					new WasherOutput(new ItemStack(com.hbm.items.ModItems.sulfur), 0.30F, 1, 2),
					new WasherOutput(new ItemStack(com.hbm.items.ModItems.powder_fire), 0.25F, 1, 2),
					new WasherOutput(new ItemStack(ModItems.gypsum), 0.15F, 1, 1));
		}

		// 欧罗巴 3：1× 核蚀海床岩 + 500 mB 硝酸 → 350 mB 核蚀浸出母液
		if(ModBlocks.corroded_seabed_rock != null && ModItems.gypsum != null && ModItems.celestite != null
				&& Fluids.NITRIC_ACID != null && seabedLeach != Fluids.NONE) {
			register("mnga.washer.corroded_seabed_nitric",
					new ComparableStack(ModBlocks.corroded_seabed_rock, 1),
					new FluidStack(Fluids.NITRIC_ACID, 500),
					new FluidStack(seabedLeach, 350),
					140, 500L,
					new WasherOutput(new ItemStack(ModItems.gypsum), 0.55F, 1, 2),
					new WasherOutput(new ItemStack(com.hbm.items.ModItems.niter), 0.40F, 1, 2),
					new WasherOutput(new ItemStack(Blocks.gravel), 0.30F, 1, 2),
					new WasherOutput(new ItemStack(ModItems.celestite), 0.20F, 1, 1));
		}

		// 欧罗巴 4：1× Eeloo岩石（精准采集） + 500 mB 氟磺酸 → 250 mB 四氟化硅
		if(ModBlocks.eeloo_rock != null && ModItems.eeloo_sulfide_concentrate != null
				&& fluorosulfuric != Fluids.NONE && sif4 != Fluids.NONE) {
			register("mnga.washer.eeloo_rock_fluorosulfuric",
					new ComparableStack(ModBlocks.eeloo_rock, 1),
					new FluidStack(fluorosulfuric, 500),
					new FluidStack(sif4, 250),
					160, 800L,
					new WasherOutput(new ItemStack(ModItems.eeloo_sulfide_concentrate), 0.65F, 2, 3),
					new WasherOutput(new ItemStack(com.hbm.items.ModItems.fluorite), 0.45F, 2, 3),
					new WasherOutput(new ItemStack(com.hbm.items.ModItems.powder_boron), 0.25F, 1, 2),
					new WasherOutput(new ItemStack(com.hbm.items.ModItems.chunk_ore, 1, EnumChunkType.RARE.ordinal()), 0.10F, 1, 1));
		}
	}

	public static List<WasherRecipe> getAll() {
		return Collections.unmodifiableList(RECIPES);
	}

	public static WasherRecipe match(ItemStack solid, FluidType fluid) {
		if(solid == null || fluid == null || fluid == Fluids.NONE) return null;
		for(int i = 0; i < RECIPES.size(); i++) {
			WasherRecipe r = RECIPES.get(i);
			if(r.matches(solid, fluid)) return r;
		}
		return null;
	}

	/** 判断该固体是否是任意已注册酸洗配方的合法输入（供容器 Shift-Click 与漏斗/管道过滤）。 */
	public static boolean isValidSolidInput(ItemStack solid) {
		if(solid == null || solid.getItem() == null) return false;
		for(int i = 0; i < RECIPES.size(); i++) {
			WasherRecipe r = RECIPES.get(i);
			if(r.solidInput != null && r.solidInput.matchesRecipe(solid, true)) return true;
		}
		return false;
	}

	/** 判断该流体是否是任意已注册酸洗配方的合法输入流体。 */
	public static boolean isValidFluidInput(FluidType fluid) {
		if(fluid == null || fluid == Fluids.NONE) return false;
		for(int i = 0; i < RECIPES.size(); i++) {
			WasherRecipe r = RECIPES.get(i);
			if(r.fluidInput != null && r.fluidInput.type == fluid) return true;
		}
		return false;
	}

	/** 根据输入流体推导默认的输出流体类型（便于储罐与管道在未放入矿石时提前锁定输出类型）。 */
	public static FluidType getDefaultOutputFluid(FluidType inputFluid) {
		if(inputFluid == null || inputFluid == Fluids.NONE) return Fluids.NONE;
		for(int i = 0; i < RECIPES.size(); i++) {
			WasherRecipe r = RECIPES.get(i);
			if(r.fluidInput != null && r.fluidInput.type == inputFluid) {
				return (r.fluidOutput != null && r.fluidOutput.type != null) ? r.fluidOutput.type : Fluids.NONE;
			}
		}
		return Fluids.NONE;
	}

	/** 默认初始输入流体（欧罗巴/航天模式优先盐酸，普通非欧罗巴优先硫酸，其次首条已注册配方流体）。 */
	public static FluidType getDefaultInputFluid() {
		if(com.makentmgreatagain.europa.EuropaSaveRecipeController.isContentActive()) {
			FluidType hcl = HBMCompat.hcl();
			if(hcl != null && hcl != Fluids.NONE) return hcl;
		}
		if(Fluids.SULFURIC_ACID != null && Fluids.SULFURIC_ACID != Fluids.NONE) return Fluids.SULFURIC_ACID;
		if(!RECIPES.isEmpty() && RECIPES.get(0).fluidInput != null) {
			return RECIPES.get(0).fluidInput.type;
		}
		return Fluids.WATER;
	}
}
