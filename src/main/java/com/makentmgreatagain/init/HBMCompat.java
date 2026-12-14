package com.makentmgreatagain.init;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.hbm.inventory.OreDictManager;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.RecipesCommon.OreDictStack;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.trait.FT_Corrosive;
import com.hbm.inventory.fluid.trait.FluidTrait;
import com.hbm.inventory.material.MaterialShapes;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.inventory.recipes.ArcFurnaceRecipes;
import com.hbm.inventory.recipes.ArcFurnaceRecipes.ArcFurnaceRecipe;
import com.hbm.inventory.recipes.RefineryRecipes;
import com.hbm.inventory.recipes.anvil.AnvilRecipes;
import com.hbm.inventory.recipes.anvil.AnvilRecipes.AnvilConstructionRecipe;
import com.hbm.inventory.recipes.anvil.AnvilSmithingRecipe;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import com.hbm.inventory.recipes.loader.GenericRecipes;
import com.hbm.render.util.EnumSymbol;
import com.hbm.util.CompatFluidRegistry;
import com.makentmgreatagain.MakeNTMGreatAgain;

import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

/**
 * 跨 HBM 版本兼容层（dev X5860 ⇄ 航天版 X5778）。
 *
 * <p>职责：补注册航天版有、dev 版没有的流体（盐酸），并注入依赖它的配方（炼油厂热盐水）。</p>
 *
 * <p><b>铁律</b>：引用盐酸一律用 {@link #hcl()}，永远不要写 {@code Fluids.HCL}——
 * dev 版源码没有这个字段，直接引用会编译失败。</p>
 */
public class HBMCompat {

	/** 盐酸流体的注册名（= 航天版原版字段名的小写来源），两版通用查找键 */
	public static final String HCL_NAME = "HCL";

	/** 仅在 dev 版补注册时使用的专属 ID。注意 2001~2003 已被
	 *  SALT_WATER/HOT_SALT_WATER/SEA_WATER 占用，不要用 2003！ */
	private static final int HCL_ID = 2004;

	private HBMCompat() { }

	/** 取盐酸流体。两版都没有时返回 Fluids.NONE（调用方需判空）。 */
	public static FluidType hcl() {
		return Fluids.fromName(HCL_NAME);
	}

	/** 盐酸 tooltip 描述的语言键，两版共用（文案在附属 lang 里） */
	private static final String HCL_LORE_KEY = "hbmfluid.hcl.desc";

	/** 盐酸腐蚀等级：照抄航天版 HCL 的 30，保证两版同一流体同一数值 */
	private static final int HCL_CORROSIVE = 30;

	private static boolean loreTraitRegistered = false;

	/**
	 * 给盐酸加属性：腐蚀 50 + 一段描述文字。
	 *
	 * 腐蚀等级取航天版原值 30，所以对宿主流体只是重复写入同值、不改行为；
	 * 描述文字只有在这儿挂了才会显示（FT_FluidLore 不在 HBM 内置 trait 表里）。
	 * addTraits 按类名覆盖，重复调用安全。
	 */
	private static void applyHCLFlavor(FluidType fluid) {
		if (fluid == null || fluid == Fluids.NONE) return;

		// FT_FluidLore 不在 HBM 内置的 traitList/traitNameMap 里，手动登记一次：
		// traitList 决定 FluidType.addInfo 会不会遍历到它（不登记就不显示）；
		// traitNameMap 决定 hbmFluidTraits.json 读写时叫什么名字（不登记写模板会拿到 null 键名）。
		if (!loreTraitRegistered) {
			if (!FluidTrait.traitList.contains(FT_FluidLore.class)) {
				FluidTrait.traitList.add(FT_FluidLore.class);
			}
			if (!FluidTrait.traitNameMap.containsValue(FT_FluidLore.class)) {
				FluidTrait.traitNameMap.put(FT_FluidLore.TRAIT_NAME, FT_FluidLore.class);
			}
			loreTraitRegistered = true;
		}

		fluid.addTraits(new FT_Corrosive(HCL_CORROSIVE));
		fluid.addTraits(new FT_FluidLore(HCL_LORE_KEY));
	}

	/**
	 * 盐酸补注册（幂等，可反复调用）：
	 * - 航天版：HCL 是 HBM 原生流体，不重复注册流体对象、不占 2004，但腐蚀与描述照样补齐；
	 * - dev 版：查不到 → 用同名 "HCL" 补注册一个（id 2004），
	 *   之后 fromName("HCL") 两版都能拿到有效流体。
	 */
	public static void ensureHCL() {
		if (hcl() != Fluids.NONE) {   // 已有（航天版路径）→ 用它的流体对象，只补属性
			applyHCLFlavor(hcl());
			return;
		}

		FluidType fluid = CompatFluidRegistry.registerFluid(
				HCL_NAME, HCL_ID,
				0x00D452,                     // 盐酸绿：照抄航天版 HCL 的颜色
				3, 0, 3,                      // 毒3/可燃0/反应3：同上，与航天版逐项一致
				EnumSymbol.ACID,
				new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/gui/fluids/hcl.png")); // 附属自己的液面图
		fluid.setTemp(20);
		fluid.addTraits(Fluids.LIQUID);
		fluid.addContainers(new Fluids.CD_Canister(0x00D452));     // 允许铁罐装运（罐内液体色同盐酸绿）

		// 储罐模型贴图：assets/makentmgreatagain/textures/tank/tank_HCL.png
		ModFluids.addTankTexture(fluid, "tank_HCL");

		// 进流体识别码/列表。reloadFluids 的回调期间不要加 —— 它收尾时会自己把
		// foreignFluids 里的流体（含这个盐酸）加进 metaOrder，这里再加就重复了。
		if (!ModFluids.isDuringReload() && !Fluids.metaOrder.contains(fluid)) {
			Fluids.metaOrder.add(fluid);    // 进流体识别码/列表
		}

		applyHCLFlavor(fluid);

		MakeNTMGreatAgain.LOG.info("此 HBM 版本没有盐酸流体，附属已补注册 " + HCL_NAME + " (id " + HCL_ID + ")");
	}

	/** 四氯化钛的注册名（新版 HBM 原生字段同名），两版通用查找键 */
	public static final String TICL4_NAME = "TITANIUM_TETRACHLORIDE";

	/** 补注册用 ID：照抄新版原生的 156（旧版该号空闲，已用字节码核实） */
	private static final int TICL4_ID = 156;

	/**
	 * 四氯化钛补注册（幂等，可反复调用）：
	 * - 新版 HBM（X5852+）原生有 TITANIUM_TETRACHLORIDE（id 156）→ 直接复用，不重复注册；
	 * - 旧版（如 X5687）没有 → 按新版原值补注册一个同名流体，
	 *   之后 Fluids.fromName("TITANIUM_TETRACHLORIDE") 两版都能拿到有效流体。
	 * 数值照抄新版注册：色 0xDBF796、毒3/可燃0/反应2、NOWATER 符号、铁罐 0xE1E549。
	 */
	public static void ensureTitaniumTetrachloride() {
		FluidType existing = Fluids.fromName(TICL4_NAME);
		if (existing != Fluids.NONE) return;   // 新版路径：原生流体已在，直接用

		FluidType fluid = CompatFluidRegistry.registerFluid(
				TICL4_NAME, TICL4_ID,
				0xDBF796,                     // 新版原色
				3, 0, 2,                      // 毒3/可燃0/反应2：与新版逐项一致
				EnumSymbol.NOWATER,
				new ResourceLocation("hbm", "textures/gui/fluids/titanium_tetrachloride.png"));
		fluid.setTemp(20);
		fluid.addTraits(Fluids.LIQUID);
		fluid.addContainers(new Fluids.CD_Canister(0xE1E549));

		// 进流体识别码/列表。reloadFluids 回调期间不要加——收尾会统一把 foreignFluids 塞进 metaOrder
		if (!ModFluids.isDuringReload() && !Fluids.metaOrder.contains(fluid)) {
			Fluids.metaOrder.add(fluid);
		}

		MakeNTMGreatAgain.LOG.info("此 HBM 版本没有四氯化钛流体，附属已补注册 " + TICL4_NAME + " (id " + TICL4_ID + ")");
	}

	/** 氢气、氯气、盐酸、低压蒸汽、钠 */
	public static void addHotBrineRefineryRecipe() {
		FluidType in = ModFluids.HOT_SALT_WATER.type;
		if (in == null) return;                                  // 流体尚未注册（时机异常）
		if (RefineryRecipes.getRefinery(in) != null) return;     // 已有配方 → 不管

		FluidType hcl = hcl();
		if (hcl == Fluids.NONE) {
			MakeNTMGreatAgain.LOG.warn("盐酸(HCL)尚未就绪，炼油厂热盐水配方本次跳过");
			return;
		}

		try {
			Class<?> owner = Class.forName("com.hbm.inventory.recipes.RefineryRecipes");
			Class<?> entry = Class.forName("com.hbm.inventory.recipes.RefineryRecipes$RefineryRecipe");

			// 真实构造（dev源码核实）：RefineryRecipe(FluidStack, FluidStack, FluidStack, FluidStack, ItemStack)
			// 固体槽必须给非 null：HBM 的 NEI 处理器比较固体时不判空，null 会让查看配方直接崩溃
			Constructor<?> ctor = entry.getConstructors()[0];
			Object recipe = ctor.newInstance(
					new com.hbm.inventory.FluidStack(Fluids.HYDROGEN,  40),
					new com.hbm.inventory.FluidStack(Fluids.CHLORINE,  35),
					new com.hbm.inventory.FluidStack(hcl,              15),   
					new com.hbm.inventory.FluidStack(Fluids.SPENTSTEAM,10),
					new ItemStack(com.hbm.items.ModItems.powder_sodium, 1));     // 副产物：钠粉

			Field f = owner.getDeclaredField("recipes");
			f.setAccessible(true);
			@SuppressWarnings("unchecked")
			Map<FluidType, Object> map = (Map<FluidType, Object>) f.get(null);
			map.put(in, recipe);

			MakeNTMGreatAgain.LOG.info("已注入炼油厂配方：热盐水 → 氢40/氯35/盐酸15/低压蒸汽10");
		} catch (Throwable ex) {
			MakeNTMGreatAgain.LOG.error("炼油厂配方注入失败（HBM 内部结构可能随版本变化），请反馈日志", ex);
		}
	}

	/* ---------------- 矿物词典：锌粉 ---------------- */

	/**
	 * 锌粉矿辞名。HBM 的材质系统按 {@code MaterialShapes.DUST.name() + 材质名} 拼名字，
	 * 所以材质 Zinc 的粉末就是 {@code dustZinc}；本附属的 powder_zinc_isp 也注册在这条下面。
	 */
	public static final String ZINC_DUST_OD = "dustZinc";

	private static boolean zincSmeltingRegistered = false;
	private static boolean zincInterchangeRegistered = false;
	private static boolean zincPostInitPatched = false;

	/**
	 * 航天版 HBM 锌粉全链路适配（{@code init} 阶段调用，幂等且对非航天版零影响）：
	 * <ol>
	 *   <li>确保附属 {@code powder_zinc_isp} 与航天版 {@code hbm:powder_zinc} 同在 {@code dustZinc} 矿辞下；</li>
	 *   <li>当航天版存在 {@code hbm:ingot_zinc} 时，补注熔炉烧锭（覆盖原版熔炉、电炉、微波炉、高炉、电弧炉固相烧锭）；</li>
	 *   <li>当航天版存在 {@code hbm:powder_zinc} 时，补注 1:1 工作台无损互转（方便玩家与 AE2/箱子统一堆叠）。</li>
	 * </ol>
	 */
	public static void ensureZincDust() {
		Item addonZinc = com.makentmgreatagain.init.ModItems.powder_zinc_isp;
		if (addonZinc != null) {
			ensureOreDict(ZINC_DUST_OD, new ItemStack(addonZinc, 1));
		}

		ItemStack spaceZinc = hbmItem("powder_zinc");
		ensureOreDict(ZINC_DUST_OD, spaceZinc);

		// 1. 熔炉烧锭：航天版 SmeltingRecipes 只按精确 Item 注册了 hbm:powder_zinc -> hbm:ingot_zinc
		ItemStack spaceZincIngot = hbmItem("ingot_zinc");
		if (addonZinc != null && spaceZincIngot != null && !zincSmeltingRegistered) {
			ItemStack existing = FurnaceRecipes.smelting().getSmeltingResult(new ItemStack(addonZinc, 1));
			if (existing == null) {
				GameRegistry.addSmelting(addonZinc, spaceZincIngot.copy(), 1.0F);
			}
			// 同步加入 HBM 电弧炉固相烧锭白名单，保证 ArcFurnaceRecipes（含 /ntmreload 后）自动生成固相烧锭配方
			try {
				OreDictManager.arcSmeltable.add(new ComparableStack(addonZinc));
			} catch (Throwable ignored) {}
			zincSmeltingRegistered = true;
			MakeNTMGreatAgain.LOG.info("已为附属锌粉补充航天版熔炉/电弧炉烧锭配方：powder_zinc_isp → hbm:ingot_zinc");
		}

		// 2. 工作台 1:1 双向无损互转（仅航天版生效），解决双锌粉混堆问题
		if (addonZinc != null && spaceZinc != null && !zincInterchangeRegistered) {
			GameRegistry.addShapelessRecipe(spaceZinc.copy(), new ItemStack(addonZinc, 1));
			GameRegistry.addShapelessRecipe(new ItemStack(addonZinc, 1), spaceZinc.copy());
			zincInterchangeRegistered = true;
			MakeNTMGreatAgain.LOG.info("已注册附属锌粉 ↔ 航天版锌粉 1:1 工作台互转配方");
		}
	}

	/**
	 * 航天版锌粉 {@code postInit} 兜底适配（在 HBM 全部配方表与材质表构建完毕后执行）：
	 * <ol>
	 *   <li>确保附属锌粉在 {@code Mats}（坩埚/铸造）与 {@code ArcFurnaceRecipes}（固相烧锭 + 液相熔锌）均有效；</li>
	 *   <li>把航天版工作台（如 {@code laser_crystal_dnt}）与通用机器/铁砧配方里硬编码的 {@code hbm:powder_zinc}
	 *       升级为矿辞 {@code dustZinc}，使两种锌粉在全部配方中无缝通用。</li>
	 * </ol>
	 */
	public static void patchSpaceZincRecipesPostInit() {
		if (zincPostInitPatched) return;
		zincPostInitPatched = true;

		Item addonZinc = com.makentmgreatagain.init.ModItems.powder_zinc_isp;
		ItemStack spaceZinc = hbmItem("powder_zinc");
		ItemStack spaceZincIngot = hbmItem("ingot_zinc");
		if (addonZinc == null || (spaceZinc == null && spaceZincIngot == null)) return;

		// 1. 兜底 Mats.MAT_ZINC（坩埚/铸造熔融锌）
		NTMMaterial matZinc = hbmMat("MAT_ZINC");
		if (matZinc != null) {
			try {
				List<MaterialStack> existingMats = Mats.getMaterialsFromItem(new ItemStack(addonZinc, 1));
				if (existingMats == null || existingMats.isEmpty()) {
					List<MaterialStack> add = new ArrayList<MaterialStack>(1);
					add.add(new MaterialStack(matZinc, MaterialShapes.DUST.q(1)));
					Mats.materialEntries.put(new ComparableStack(addonZinc).makeSingular(), add);
				}
			} catch (Throwable ignored) {}
		}

		// 2. 兜底 ArcFurnaceRecipes（固相烧锭 + 液相熔锌）
		try {
			ItemStack addonStack = new ItemStack(addonZinc, 1);
			if (spaceZincIngot != null && ArcFurnaceRecipes.getOutput(addonStack, false) == null) {
				ArcFurnaceRecipes.register(new ComparableStack(addonZinc),
						new ArcFurnaceRecipe().solid(spaceZincIngot.copy()));
			}
			if (matZinc != null && ArcFurnaceRecipes.getOutput(addonStack, true) == null) {
				ArcFurnaceRecipes.register(new ComparableStack(addonZinc),
						new ArcFurnaceRecipe().fluid(new MaterialStack(matZinc, MaterialShapes.DUST.q(1))));
			}
		} catch (Throwable ignored) {}

		// 3. 把工作台里硬编码 hbm:powder_zinc 的航天版配方（如 laser_crystal_dnt）转为矿辞 dustZinc
		if (spaceZinc != null) {
			int patchedCraft = patchCraftingRecipesForZinc(spaceZinc.getItem(), addonZinc);
			int patchedAnvil = patchAnvilRecipesForZinc(spaceZinc.getItem());
			int patchedGeneric = patchGenericRecipesForZinc(spaceZinc.getItem());
			if (patchedCraft > 0 || patchedAnvil > 0 || patchedGeneric > 0) {
				MakeNTMGreatAgain.LOG.info("已将航天版硬编码锌粉配方适配为 dustZinc 矿辞："
						+ "工作台=" + patchedCraft + "，铁砧=" + patchedAnvil + "，通用机器=" + patchedGeneric);
			}
		}
	}

	/** 反射读取 com.hbm.inventory.material.Mats 的材质字段，非航天版无此字段时返回 null */
	public static NTMMaterial hbmMat(String fieldName) {
		try {
			Field field = Mats.class.getField(fieldName);
			Object value = field.get(null);
			return value instanceof NTMMaterial ? (NTMMaterial) value : null;
		} catch (Throwable ignored) {
			return null;
		}
	}

	/** 判断物品栈是否属于锌粉（附属 powder_zinc_isp、航天版 hbm:powder_zinc 或任意 dustZinc 矿辞物品） */
	public static boolean isZincDust(ItemStack stack) {
		if (stack == null || stack.getItem() == null) return false;
		if (stack.getItem() == com.makentmgreatagain.init.ModItems.powder_zinc_isp) return true;
		for (int id : OreDictionary.getOreIDs(stack)) {
			if (ZINC_DUST_OD.equals(OreDictionary.getOreName(id))) return true;
		}
		return false;
	}

	@SuppressWarnings("unchecked")
	private static int patchCraftingRecipesForZinc(Item spaceZincItem, Item addonZincItem) {
		int patched = 0;
		List<IRecipe> recipes = CraftingManager.getInstance().getRecipeList();
		ArrayList<ItemStack> dustZincOres = OreDictionary.getOres(ZINC_DUST_OD);
		if (recipes == null || dustZincOres == null || dustZincOres.isEmpty()) return 0;

		for (int i = 0; i < recipes.size(); i++) {
			IRecipe r = recipes.get(i);
			if (r == null) continue;
			ItemStack out = r.getRecipeOutput();
			// 跳过我们自己的 1:1 双向互转配方，避免自转死循环
			if (out != null && (out.getItem() == spaceZincItem || out.getItem() == addonZincItem)) continue;

			if (r instanceof ShapedOreRecipe) {
				Object[] inputs = ((ShapedOreRecipe) r).getInput();
				boolean changed = false;
				if (inputs != null) {
					for (int k = 0; k < inputs.length; k++) {
						if (inputs[k] instanceof ItemStack && ((ItemStack) inputs[k]).getItem() == spaceZincItem) {
							inputs[k] = dustZincOres;
							changed = true;
						}
					}
				}
				if (changed) patched++;
			} else if (r instanceof ShapelessOreRecipe) {
				ArrayList<Object> inputs = ((ShapelessOreRecipe) r).getInput();
				boolean changed = false;
				if (inputs != null) {
					for (int k = 0; k < inputs.size(); k++) {
						Object o = inputs.get(k);
						if (o instanceof ItemStack && ((ItemStack) o).getItem() == spaceZincItem) {
							inputs.set(k, dustZincOres);
							changed = true;
						}
					}
				}
				if (changed) patched++;
			} else if (r instanceof ShapedRecipes) {
				ShapedRecipes sr = (ShapedRecipes) r;
				if (containsItem(sr.recipeItems, spaceZincItem) && out != null) {
					IRecipe replacement = convertShapedToOre(sr, spaceZincItem);
					if (replacement != null) {
						recipes.set(i, replacement);
						patched++;
					}
				}
			} else if (r instanceof ShapelessRecipes) {
				ShapelessRecipes sl = (ShapelessRecipes) r;
				if (sl.recipeItems != null && out != null) {
					boolean has = false;
					for (Object o : sl.recipeItems) {
						if (o instanceof ItemStack && ((ItemStack) o).getItem() == spaceZincItem) {
							has = true;
							break;
						}
					}
					if (has) {
						Object[] args = new Object[sl.recipeItems.size()];
						for (int k = 0; k < sl.recipeItems.size(); k++) {
							Object o = sl.recipeItems.get(k);
							args[k] = (o instanceof ItemStack && ((ItemStack) o).getItem() == spaceZincItem)
									? ZINC_DUST_OD : o;
						}
						recipes.set(i, new ShapelessOreRecipe(out.copy(), args));
						patched++;
					}
				}
			}
		}
		return patched;
	}

	private static boolean containsItem(ItemStack[] arr, Item target) {
		if (arr == null || target == null) return false;
		for (ItemStack st : arr) {
			if (st != null && st.getItem() == target) return true;
		}
		return false;
	}

	private static IRecipe convertShapedToOre(ShapedRecipes sr, Item spaceZincItem) {
		if (sr.recipeWidth <= 0 || sr.recipeHeight <= 0 || sr.recipeItems == null) return null;
		List<Object> params = new ArrayList<Object>();
		char nextKey = 'A';
		List<Object> keyPairs = new ArrayList<Object>();
		for (int row = 0; row < sr.recipeHeight; row++) {
			StringBuilder sb = new StringBuilder(sr.recipeWidth);
			for (int col = 0; col < sr.recipeWidth; col++) {
				int idx = row * sr.recipeWidth + col;
				ItemStack st = (idx < sr.recipeItems.length) ? sr.recipeItems[idx] : null;
				if (st == null) {
					sb.append(' ');
				} else {
					char c = nextKey++;
					sb.append(c);
					keyPairs.add(Character.valueOf(c));
					keyPairs.add(st.getItem() == spaceZincItem ? ZINC_DUST_OD : st.copy());
				}
			}
			params.add(sb.toString());
		}
		params.addAll(keyPairs);
		try {
			return new ShapedOreRecipe(sr.getRecipeOutput().copy(), params.toArray());
		} catch (Throwable ignored) {
			return null;
		}
	}

	private static int patchAnvilRecipesForZinc(Item spaceZincItem) {
		int patched = 0;
		try {
			for (AnvilConstructionRecipe cr : AnvilRecipes.getConstruction()) {
				if (cr == null || cr.input == null) continue;
				boolean changed = false;
				for (int i = 0; i < cr.input.size(); i++) {
					AStack a = cr.input.get(i);
					if (a instanceof ComparableStack && ((ComparableStack) a).item == spaceZincItem) {
						cr.input.set(i, new OreDictStack(ZINC_DUST_OD, Math.max(1, a.stacksize)));
						changed = true;
					}
				}
				if (changed) patched++;
			}
		} catch (Throwable ignored) {}
		try {
			Field fLeft = AnvilSmithingRecipe.class.getDeclaredField("left");
			Field fRight = AnvilSmithingRecipe.class.getDeclaredField("right");
			fLeft.setAccessible(true);
			fRight.setAccessible(true);
			for (AnvilSmithingRecipe sr : AnvilRecipes.getSmithing()) {
				if (sr == null) continue;
				boolean changed = false;
				Object l = fLeft.get(sr);
				if (l instanceof ComparableStack && ((ComparableStack) l).item == spaceZincItem) {
					fLeft.set(sr, new OreDictStack(ZINC_DUST_OD, Math.max(1, ((ComparableStack) l).stacksize)));
					changed = true;
				}
				Object r = fRight.get(sr);
				if (r instanceof ComparableStack && ((ComparableStack) r).item == spaceZincItem) {
					fRight.set(sr, new OreDictStack(ZINC_DUST_OD, Math.max(1, ((ComparableStack) r).stacksize)));
					changed = true;
				}
				if (changed) patched++;
			}
		} catch (Throwable ignored) {}
		return patched;
	}

	private static int patchGenericRecipesForZinc(Item spaceZincItem) {
		int patched = 0;
		String[] recipeClasses = new String[] {
				"com.hbm.inventory.recipes.AssemblerRecipes",
				"com.hbm.inventory.recipes.ChemicalPlantRecipes",
				"com.hbm.inventory.recipes.PrecAssRecipes",
				"com.hbm.inventory.recipes.SolderingRecipes",
				"com.hbm.inventory.recipes.BlastFurnaceRecipesNT"
		};
		for (String clsName : recipeClasses) {
			try {
				Class<?> cls = Class.forName(clsName);
				Field instField = cls.getField("INSTANCE");
				Object inst = instField.get(null);
				if (!(inst instanceof GenericRecipes)) continue;
				@SuppressWarnings("unchecked")
				List<GenericRecipe> list = ((GenericRecipes<GenericRecipe>) inst).recipeOrderedList;
				if (list == null) continue;
				for (GenericRecipe gr : list) {
					if (gr == null || gr.inputItem == null) continue;
					boolean changed = false;
					for (int i = 0; i < gr.inputItem.length; i++) {
						AStack a = gr.inputItem[i];
						if (a instanceof ComparableStack && ((ComparableStack) a).item == spaceZincItem) {
							gr.inputItem[i] = new OreDictStack(ZINC_DUST_OD, Math.max(1, a.stacksize));
							changed = true;
						}
					}
					if (changed) patched++;
				}
			} catch (Throwable ignored) {}
		}
		return patched;
	}

	/** 反射取 com.hbm.items.ModItems 的字段，取不到（该版本没有这个物品）返回 null */
	public static ItemStack hbmItem(String fieldName) {
		try {
			Field field = com.hbm.items.ModItems.class.getField(fieldName);
			Object value = field.get(null);
			return value instanceof Item ? new ItemStack((Item) value, 1) : null;
		} catch (Throwable ignored) {
			return null;
		}
	}

	/** 栈还没进该矿辞才登记：OreDictionary 自己不去重，重复条目会让同一物品在 NEI 里出现多次 */
	private static void ensureOreDict(String name, ItemStack stack) {
		if (stack == null) return;

		for (int id : OreDictionary.getOreIDs(stack)) {
			if (name.equals(OreDictionary.getOreName(id))) return;
		}

		OreDictionary.registerOre(name, stack);
		MakeNTMGreatAgain.LOG.info("HBM 自带的" + stack.getUnlocalizedName() + " 未登记矿物词典 "
				+ name + "，已由附属补登记（两种锌粉现在通用）");
	}
}
