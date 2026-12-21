package com.makentmgreatagain.tileentity;

import api.hbm.redstoneoverradio.IRORValueProvider;
import com.makentmgreatagain.util.AddonRedstoneHelper;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.hbm.interfaces.IControlReceiver;
import com.hbm.lib.Library;
import com.hbm.tileentity.TileEntityMachineBase;
import com.hbm.tileentity.TilePort.PortDef;
import com.hbm.tileentity.TilePortShapes;

import api.hbm.energymk2.IEnergyReceiverMK2;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

/**
 * 高级自动工作台 TileEntity。
 *
 * <h3>槽位布局（共 12 格）</h3>
 * <ul>
 *   <li>0：样板槽（真物品，自动反查产出该物品的工作台配方）</li>
 *   <li>1~9：3×3 严格对位输入槽（只接收与对应蓝图格匹配的原料，禁止串位）</li>
 *   <li>10：成品输出槽</li>
 *   <li>11：电池充电槽</li>
 * </ul>
 */
public class TileEntityAdvancedAutocrafter extends TileEntityMachineBase implements IEnergyReceiverMK2, IControlReceiver, IRORValueProvider {

	private int lastComparator = -1;
	private boolean rsPowered = false;

	public static final int SLOT_SAMPLE = 0;
	public static final int SLOT_INPUT_START = 1;
	public static final int SLOT_INPUT_END = 9;
	public static final int SLOT_OUTPUT = 10;
	public static final int SLOT_BATTERY = 11;
	public static final int SLOT_COUNT = 12;

	public static final long MAX_POWER = 1_000_000L;
	public static final long CONSUMPTION = 1_000L;
	/** 可调速度档位（配方/s）：基础 1/s，最高 64/s */
	public static final int[] SPEED_TIERS = new int[] { 1, 8, 16, 64 };

	private static final int[] ACCESSIBLE_SLOTS = new int[] { 1, 2, 3, 4, 5, 6, 7, 8, 9, 10 };

	private static Field shapedOreWidthField;
	private static Field shapedOreHeightField;
	private static boolean reflectionReady = false;

	public long power = 0L;
	public boolean useOreDict = true;
	public boolean matchNbt = false;
	public int recipeIndex = 0;
	public int recipeCount = 0;
	/** 速度档位索引：0=1/s, 1=8/s, 2=16/s, 3=64/s */
	public int speedTier = 0;

	/** 当前样板匹配到的全部工作台配方及其 3×3 解析模板 */
	private final List<ParsedRecipe> parsedRecipes = new ArrayList<ParsedRecipe>();
	private ItemStack lastSampleSnapshot = null;
	private boolean lastMatchNbtSnapshot = false;
	private int tickCounter = 0;
	/** 输入槽脏标记：仅在输入变动或合成扣料后置 true，空闲/已均分时零开销 */
	private boolean inputDirty = true;

	private final InventoryCraftingAuto craftGrid = new InventoryCraftingAuto();
	protected PortDef[] cachedPorts;

	public PortDef[] getPorts() {
		if(cachedPorts == null) cachedPorts = TilePortShapes.around(xCoord, yCoord, zCoord);
		return cachedPorts;
	}

	public TileEntityAdvancedAutocrafter() {
		super(SLOT_COUNT);
	}

	@Override
	public String getName() {
		return "container.advanced_autocrafter";
	}

	/** 当前每秒可完成的配方次数（1 / 8 / 16 / 64） */
	public int getCraftsPerSecond() {
		int idx = Math.max(0, Math.min(speedTier, SPEED_TIERS.length - 1));
		return SPEED_TIERS[idx];
	}

	/** 结算周期（tick）：1/s 每 20t 结算 1 次；8/16/64/s 每 5t 批量结算 2/4/16 次 */
	private int getWorkInterval() {
		return speedTier <= 0 ? 20 : 5;
	}

	/** 单次结算周期内最多执行的合成次数 */
	private int getCraftsPerCycle() {
		switch(speedTier) {
			case 1: return 2;
			case 2: return 4;
			case 3: return 16;
			default: return 1;
		}
	}

	/** 严格电池判定：仅允许 HBM 电池（IBatteryItem）与创造无限电池 */
	public static boolean isValidBattery(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return false;
		return stack.getItem() == com.hbm.items.ModItems.battery_creative
			|| stack.getItem() instanceof api.hbm.energymk2.IBatteryItem;
	}

	@Override
	public void updateEntity() {
		ensureRecipesUpToDate();

		if(!worldObj.isRemote) {
			PortDef[] ports = getPorts();
			this.setupPowerPorts(ports);
			this.updatePortPIFIFO();
			this.rsPowered = AddonRedstoneHelper.isPowered(worldObj, xCoord, yCoord, zCoord, ports);

			this.power = Library.chargeTEFromItems(slots, SLOT_BATTERY, power, MAX_POWER);

			if(inputDirty) {
				inputDirty = false;
				balanceInputSlots();
			}

			if(!this.rsPowered) {
				tickCounter++;
				if(tickCounter >= getWorkInterval()) {
					tickCounter = 0;
					runCraftBatch();
				}
			}

			int cmp = getComparatorValue();
			if(cmp != this.lastComparator) {
				this.lastComparator = cmp;
				AddonRedstoneHelper.notifyPorts(worldObj, xCoord, yCoord, zCoord, this.getBlockType(), ports);
			}

			this.networkPackNT(25);
		}
	}

	private void runCraftBatch() {
		if(!com.makentmgreatagain.hook.EuropaMachineEnvHook.canOperatePrecisionOrChem(this)) return;
		ParsedRecipe current = getCurrentRecipe();
		if(current == null || this.power < CONSUMPTION) return;

		int limit = getCraftsPerCycle();
		boolean changed = false;

		for(int n = 0; n < limit; n++) {
			if(this.power < CONSUMPTION) break;
			if(!inputsMatchCurrent(current)) break;

			ItemStack result = computeResult(current);
			if(result == null || result.stackSize <= 0) break;
			if(!canOutputFit(result)) break;

			// 写入产物
			if(slots[SLOT_OUTPUT] == null) {
				slots[SLOT_OUTPUT] = result.copy();
			} else {
				slots[SLOT_OUTPUT].stackSize += result.stackSize;
			}

			// 扣除对应输入格各 1 个（保留容器物品）
			for(int i = 0; i < 9; i++) {
				if(current.pattern[i] == null) continue;
				int slotIdx = SLOT_INPUT_START + i;
				ItemStack ing = slots[slotIdx];
				if(ing == null) continue;

				ItemStack container = null;
				if(ing.getItem().hasContainerItem(ing)) {
					container = ing.getItem().getContainerItem(ing);
					if(container != null && container.isItemStackDamageable() && container.getItemDamage() > container.getMaxDamage()) {
						container = null;
					}
				}

				ing.stackSize--;
				if(ing.stackSize <= 0) {
					slots[slotIdx] = container;
				} else if(container != null) {
					// 若容器无法留在本格（本格还有堆叠原料），尝试不丢失地忽略/仅在空槽放回
				}
			}

			this.power -= CONSUMPTION;
			changed = true;
		}

		if(changed) {
			this.inputDirty = true;
			this.markDirty();
		}
	}

	/**
	 * 内部自动均分：将 3×3 输入区中可共享同种物品的匹配槽位平摊到差值 <= 1，
	 * 彻底解决外部漏斗/管道/投送探头按槽序塞满前几格导致后格空置卡料的问题。
	 * 仅在 {@link #inputDirty} 为真时按需执行，平时零开销。
	 */
	private void balanceInputSlots() {
		ParsedRecipe current = getCurrentRecipe();
		if(current == null) return;

		boolean[] visited = new boolean[9];
		int[] group = new int[9];
		boolean moved = false;

		for(int i = 0; i < 9; i++) {
			if(visited[i] || current.pattern[i] == null) continue;
			ItemStack rep = slots[SLOT_INPUT_START + i];
			if(rep == null || rep.stackSize <= 0 || rep.getMaxStackSize() <= 1) continue;

			int groupSize = 0;
			int total = 0;
			int minCount = Integer.MAX_VALUE;
			int maxCount = 0;

			for(int j = 0; j < 9; j++) {
				if(visited[j] || current.pattern[j] == null) continue;
				if(!matchesIngredient(current.pattern[j], rep)) continue;
				ItemStack st = slots[SLOT_INPUT_START + j];
				if(st != null && (!st.isItemEqual(rep) || !ItemStack.areItemStackTagsEqual(st, rep))) {
					continue;
				}
				visited[j] = true;
				group[groupSize++] = j;
				int cnt = st != null ? st.stackSize : 0;
				total += cnt;
				if(cnt < minCount) minCount = cnt;
				if(cnt > maxCount) maxCount = cnt;
			}

			if(groupSize <= 1 || maxCount - minCount <= 1) continue;

			int base = total / groupSize;
			int rem = total % groupSize;
			for(int k = 0; k < groupSize; k++) {
				int slotIdx = SLOT_INPUT_START + group[k];
				int target = base + (k < rem ? 1 : 0);
				if(target <= 0) {
					slots[slotIdx] = null;
				} else if(slots[slotIdx] == null) {
					ItemStack copy = rep.copy();
					copy.stackSize = target;
					slots[slotIdx] = copy;
				} else {
					slots[slotIdx].stackSize = target;
				}
			}
			moved = true;
		}

		if(moved) {
			this.markDirty();
		}
	}

	private boolean inputsMatchCurrent(ParsedRecipe current) {
		for(int i = 0; i < 9; i++) {
			Object req = current.pattern[i];
			ItemStack in = slots[SLOT_INPUT_START + i];
			if(req == null) continue;
			if(in == null || in.stackSize <= 0) return false;
			if(!matchesIngredient(req, in)) return false;
		}
		return true;
	}

	private ItemStack computeResult(ParsedRecipe current) {
		for(int i = 0; i < 9; i++) {
			craftGrid.setSlotDirect(i, current.pattern[i] != null ? slots[SLOT_INPUT_START + i] : null);
		}
		ItemStack res = null;
		try {
			if(current.recipe.matches(craftGrid, worldObj)) {
				res = current.recipe.getCraftingResult(craftGrid);
			}
		} catch(Throwable ignored) {
			res = null;
		} finally {
			for(int i = 0; i < 9; i++) {
				craftGrid.setSlotDirect(i, null);
			}
		}
		if(res == null || res.getItem() == null || res.stackSize <= 0) {
			return null;
		}
		return res;
	}

	private boolean canOutputFit(ItemStack result) {
		ItemStack out = slots[SLOT_OUTPUT];
		if(out == null) return result.stackSize <= result.getMaxStackSize();
		if(!out.isItemEqual(result)) return false;
		if(!ItemStack.areItemStackTagsEqual(out, result)) return false;
		return out.stackSize + result.stackSize <= Math.min(getInventoryStackLimit(), out.getMaxStackSize());
	}

	// ================= 样板反查与 3×3 蓝图解析 =================

	public void ensureRecipesUpToDate() {
		ItemStack sample = slots[SLOT_SAMPLE];
		if(lastMatchNbtSnapshot == matchNbt && sameSample(sample, lastSampleSnapshot)) {
			return;
		}
		lastSampleSnapshot = sample != null ? sample.copy() : null;
		lastMatchNbtSnapshot = matchNbt;
		rebuildRecipes();
	}

	private static boolean sameSample(ItemStack a, ItemStack b) {
		if(a == null && b == null) return true;
		if(a == null || b == null) return false;
		return a.getItem() == b.getItem()
			&& a.getItemDamage() == b.getItemDamage()
			&& ItemStack.areItemStackTagsEqual(a, b);
	}

	@SuppressWarnings("unchecked")
	private void rebuildRecipes() {
		parsedRecipes.clear();
		ItemStack sample = slots[SLOT_SAMPLE];
		if(sample != null) {
			List<IRecipe> all = CraftingManager.getInstance().getRecipeList();
			for(int i = 0; i < all.size(); i++) {
				IRecipe rec = all.get(i);
				if(rec == null) continue;
				ItemStack out = rec.getRecipeOutput();
				if(out == null || out.getItem() == null) continue;
				if(!matchesSampleOutput(sample, out)) continue;

				Object[] pattern = extractPattern(rec);
				if(pattern != null) {
					parsedRecipes.add(new ParsedRecipe(rec, out.copy(), pattern));
				}
			}
		}

		recipeCount = parsedRecipes.size();
		if(recipeCount <= 0) {
			recipeIndex = 0;
		} else if(recipeIndex < 0 || recipeIndex >= recipeCount) {
			recipeIndex = 0;
		}
	}

	private boolean matchesSampleOutput(ItemStack sample, ItemStack output) {
		if(sample.getItem() != output.getItem()) return false;
		int outDmg = output.getItemDamage();
		if(outDmg != OreDictionary.WILDCARD_VALUE && sample.getItemDamage() != outDmg) return false;
		if(matchNbt && !ItemStack.areItemStackTagsEqual(sample, output)) return false;
		return true;
	}

	public ParsedRecipe getCurrentRecipe() {
		ensureRecipesUpToDate();
		if(parsedRecipes.isEmpty()) return null;
		int idx = Math.max(0, Math.min(recipeIndex, parsedRecipes.size() - 1));
		return parsedRecipes.get(idx);
	}

	/** 判断蓝图格 gridIdx (0..8) 是否需要原料 */
	public boolean isGridSlotActive(int gridIdx) {
		if(gridIdx < 0 || gridIdx >= 9) return false;
		ParsedRecipe cur = getCurrentRecipe();
		return cur != null && cur.pattern[gridIdx] != null;
	}

	/** 判断物品是否允许进入蓝图格 gridIdx (0..8) —— 严格对位，禁止串位 */
	public boolean matchesGridSlot(int gridIdx, ItemStack stack) {
		if(stack == null || gridIdx < 0 || gridIdx >= 9) return false;
		ParsedRecipe cur = getCurrentRecipe();
		if(cur == null || cur.pattern[gridIdx] == null) return false;
		return matchesIngredient(cur.pattern[gridIdx], stack);
	}

	/** 客户端渲染用：获取蓝图格 gridIdx 的当前展示物品（矿辞多候选时每秒轮播） */
	@SuppressWarnings("unchecked")
	public ItemStack getGhostDisplayStack(int gridIdx, long worldTick) {
		if(gridIdx < 0 || gridIdx >= 9) return null;
		ParsedRecipe cur = getCurrentRecipe();
		if(cur == null) return null;
		Object ing = cur.pattern[gridIdx];
		if(ing == null) return null;
		if(ing instanceof ItemStack) {
			return normalizeDisplay((ItemStack) ing);
		}
		if(ing instanceof List) {
			List<ItemStack> list = (List<ItemStack>) ing;
			if(list.isEmpty()) return null;
			int idx = useOreDict ? (int) ((worldTick / 20L) % list.size()) : 0;
			return normalizeDisplay(list.get(idx));
		}
		return null;
	}

	private static ItemStack normalizeDisplay(ItemStack raw) {
		if(raw == null) return null;
		if(raw.getItemDamage() == OreDictionary.WILDCARD_VALUE) {
			ItemStack copy = raw.copy();
			copy.setItemDamage(0);
			return copy;
		}
		return raw;
	}

	@SuppressWarnings("unchecked")
	private boolean matchesIngredient(Object req, ItemStack stack) {
		if(req == null || stack == null) return false;

		// 固定物品格仅接受精确物品匹配（非矿辞配方槽位绝不因共享宽泛矿辞如 dye 而放行替代物）
		if(req instanceof ItemStack) {
			return exactMatch((ItemStack) req, stack);
		}

		if(req instanceof List) {
			List<ItemStack> list = (List<ItemStack>) req;
			if(list.isEmpty()) return false;
			if(!useOreDict) {
				return exactMatch(list.get(0), stack);
			}
			for(int i = 0; i < list.size(); i++) {
				if(exactMatch(list.get(i), stack)) return true;
			}
			return false;
		}

		return false;
	}

	private boolean exactMatch(ItemStack target, ItemStack stack) {
		if(target == null || stack == null) return false;
		if(target.getItem() != stack.getItem()) return false;
		int tDmg = target.getItemDamage();
		if(tDmg != OreDictionary.WILDCARD_VALUE && tDmg != stack.getItemDamage()) return false;
		if(matchNbt && !ItemStack.areItemStackTagsEqual(target, stack)) return false;
		return true;
	}

	@SuppressWarnings("rawtypes")
	private static Object[] extractPattern(IRecipe rec) {
		Object[] grid = new Object[9];
		boolean any = false;

		if(rec instanceof ShapedRecipes) {
			ShapedRecipes sr = (ShapedRecipes) rec;
			if(sr.recipeWidth > 3 || sr.recipeHeight > 3 || sr.recipeItems == null) return null;
			for(int r = 0; r < sr.recipeHeight; r++) {
				for(int c = 0; c < sr.recipeWidth; c++) {
					int idx = r * sr.recipeWidth + c;
					if(idx < sr.recipeItems.length && sr.recipeItems[idx] != null) {
						grid[r * 3 + c] = sr.recipeItems[idx];
						any = true;
					}
				}
			}
			return any ? grid : null;
		}

		if(rec instanceof ShapelessRecipes) {
			ShapelessRecipes sl = (ShapelessRecipes) rec;
			if(sl.recipeItems == null || sl.recipeItems.size() > 9) return null;
			for(int i = 0; i < sl.recipeItems.size(); i++) {
				Object o = sl.recipeItems.get(i);
				if(o instanceof ItemStack) {
					grid[i] = o;
					any = true;
				}
			}
			return any ? grid : null;
		}

		if(rec instanceof ShapedOreRecipe) {
			ShapedOreRecipe sor = (ShapedOreRecipe) rec;
			Object[] inputs = sor.getInput();
			if(inputs == null || inputs.length == 0 || inputs.length > 9) return null;
			int w = getShapedOreDim(sor, true);
			int h = getShapedOreDim(sor, false);
			if(w <= 0 || h <= 0 || w > 3 || h > 3) {
				for(int i = 0; i < Math.min(9, inputs.length); i++) {
					Object norm = normalizeOreInput(inputs[i]);
					if(norm != null) { grid[i] = norm; any = true; }
				}
			} else {
				for(int r = 0; r < h; r++) {
					for(int c = 0; c < w; c++) {
						int idx = r * w + c;
						if(idx < inputs.length) {
							Object norm = normalizeOreInput(inputs[idx]);
							if(norm != null) { grid[r * 3 + c] = norm; any = true; }
						}
					}
				}
			}
			return any ? grid : null;
		}

		if(rec instanceof ShapelessOreRecipe) {
			ShapelessOreRecipe slor = (ShapelessOreRecipe) rec;
			List inputs = slor.getInput();
			if(inputs == null || inputs.size() > 9) return null;
			for(int i = 0; i < inputs.size(); i++) {
				Object norm = normalizeOreInput(inputs.get(i));
				if(norm != null) {
					grid[i] = norm;
					any = true;
				}
			}
			return any ? grid : null;
		}

		return null;
	}

	@SuppressWarnings("unchecked")
	private static Object normalizeOreInput(Object raw) {
		if(raw == null) return null;
		if(raw instanceof ItemStack) return raw;
		if(raw instanceof List) {
			List<ItemStack> list = (List<ItemStack>) raw;
			return list.isEmpty() ? null : list;
		}
		if(raw instanceof String) {
			List<ItemStack> ores = OreDictionary.getOres((String) raw);
			return (ores == null || ores.isEmpty()) ? null : ores;
		}
		return null;
	}

	private static int getShapedOreDim(ShapedOreRecipe sor, boolean wantWidth) {
		if(!reflectionReady) {
			reflectionReady = true;
			try {
				shapedOreWidthField = ShapedOreRecipe.class.getDeclaredField("width");
				shapedOreWidthField.setAccessible(true);
				shapedOreHeightField = ShapedOreRecipe.class.getDeclaredField("height");
				shapedOreHeightField.setAccessible(true);
			} catch(Throwable ignored) {
			}
		}
		try {
			Field f = wantWidth ? shapedOreWidthField : shapedOreHeightField;
			if(f != null) return f.getInt(sor);
		} catch(Throwable ignored) {
		}
		return 0;
	}

	// ================= IInventory / ISidedInventory 严格防串位 =================

	@Override
	public boolean isItemValidForSlot(int slot, ItemStack stack) {
		if(stack == null) return false;
		if(slot == SLOT_SAMPLE) return true;
		if(slot == SLOT_BATTERY) return isValidBattery(stack);
		if(slot >= SLOT_INPUT_START && slot <= SLOT_INPUT_END) {
			return matchesGridSlot(slot - SLOT_INPUT_START, stack);
		}
		return false;
	}

	@Override
	public int[] getAccessibleSlotsFromSide(int side) {
		return ACCESSIBLE_SLOTS;
	}

	@Override
	public boolean canInsertItem(int slot, ItemStack stack, int side) {
		if(slot >= SLOT_INPUT_START && slot <= SLOT_INPUT_END) {
			return matchesGridSlot(slot - SLOT_INPUT_START, stack);
		}
		return false;
	}

	@Override
	public boolean canExtractItem(int slot, ItemStack stack, int side) {
		if(slot == SLOT_OUTPUT) return true;
		// 若输入格残留返还容器（不再匹配该槽所需原料），允许管道抽出避免堵槽
		if(slot >= SLOT_INPUT_START && slot <= SLOT_INPUT_END) {
			return !matchesGridSlot(slot - SLOT_INPUT_START, stack);
		}
		return false;
	}

	@Override
	public void setInventorySlotContents(int slot, ItemStack stack) {
		super.setInventorySlotContents(slot, stack);
		if(slot == SLOT_SAMPLE) {
			recipeIndex = 0;
			ensureRecipesUpToDate();
			inputDirty = true;
		} else if(slot >= SLOT_INPUT_START && slot <= SLOT_INPUT_END) {
			inputDirty = true;
		}
	}

	@Override
	public ItemStack decrStackSize(int slot, int amount) {
		ItemStack res = super.decrStackSize(slot, amount);
		if(slot == SLOT_SAMPLE) {
			recipeIndex = 0;
			ensureRecipesUpToDate();
			inputDirty = true;
		} else if(slot >= SLOT_INPUT_START && slot <= SLOT_INPUT_END) {
			inputDirty = true;
		}
		return res;
	}

	// ================= 网络同步与控制包 =================

	@Override
	public void serialize(ByteBuf buf) {
		super.serialize(buf);
		buf.writeLong(power);
		buf.writeBoolean(useOreDict);
		buf.writeBoolean(matchNbt);
		buf.writeInt(recipeIndex);
		buf.writeInt(recipeCount);
		buf.writeByte(speedTier);
	}

	@Override
	public void deserialize(ByteBuf buf) {
		super.deserialize(buf);
		power = buf.readLong();
		useOreDict = buf.readBoolean();
		matchNbt = buf.readBoolean();
		recipeIndex = buf.readInt();
		recipeCount = buf.readInt();
		speedTier = Math.max(0, Math.min(SPEED_TIERS.length - 1, buf.readByte()));
		ensureRecipesUpToDate();
	}

	@Override
	public boolean hasPermission(EntityPlayer player) {
		return isUseableByPlayer(player);
	}

	@Override
	public void receiveControl(EntityPlayer player, NBTTagCompound data) {
		if(worldObj.isRemote || data == null) return;
		if(data.hasKey("prevRecipe")) {
			ensureRecipesUpToDate();
			if(recipeCount > 0) {
				recipeIndex = (recipeIndex - 1 + recipeCount) % recipeCount;
			}
			inputDirty = true;
			markDirty();
		} else if(data.hasKey("nextRecipe")) {
			ensureRecipesUpToDate();
			if(recipeCount > 0) {
				recipeIndex = (recipeIndex + 1) % recipeCount;
			}
			inputDirty = true;
			markDirty();
		} else if(data.hasKey("speedDelta")) {
			int d = data.getInteger("speedDelta");
			speedTier = Math.max(0, Math.min(SPEED_TIERS.length - 1, speedTier + d));
			markDirty();
		} else if(data.hasKey("cycleSpeed")) {
			speedTier = (speedTier + 1) % SPEED_TIERS.length;
			markDirty();
		}
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		power = nbt.getLong("power");
		useOreDict = !nbt.hasKey("useOreDict") || nbt.getBoolean("useOreDict");
		matchNbt = nbt.getBoolean("matchNbt");
		recipeIndex = nbt.getInteger("recipeIndex");
		speedTier = Math.max(0, Math.min(SPEED_TIERS.length - 1, nbt.getInteger("speedTier")));
		lastSampleSnapshot = null;
		inputDirty = true;
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		nbt.setLong("power", power);
		nbt.setBoolean("useOreDict", useOreDict);
		nbt.setBoolean("matchNbt", matchNbt);
		nbt.setInteger("recipeIndex", recipeIndex);
		nbt.setInteger("speedTier", speedTier);
	}

	// ================= IEnergyReceiverMK2 =================

	@Override public long getPower() { return power; }
	@Override public void setPower(long power) { this.power = Math.max(0L, Math.min(MAX_POWER, power)); }
	@Override public long getMaxPower() { return MAX_POWER; }

	// ================= 内部辅助类 =================

	public static final class ParsedRecipe {
		public final IRecipe recipe;
		public final ItemStack output;
		public final Object[] pattern;

		public ParsedRecipe(IRecipe recipe, ItemStack output, Object[] pattern) {
			this.recipe = recipe;
			this.output = output;
			this.pattern = pattern;
		}
	}

	private static final class InventoryCraftingAuto extends InventoryCrafting {
		private final ItemStack[] backing = new ItemStack[9];

		public InventoryCraftingAuto() {
			super(new Container() {
				@Override public boolean canInteractWith(EntityPlayer p) { return false; }
			}, 3, 3);
		}

		public void setSlotDirect(int idx, ItemStack stack) {
			backing[idx] = stack;
		}

		@Override public int getSizeInventory() { return 9; }
		@Override public ItemStack getStackInSlot(int slot) { return slot >= 0 && slot < 9 ? backing[slot] : null; }
		@Override public ItemStack getStackInRowAndColumn(int col, int row) {
			if(col < 0 || col >= 3 || row < 0 || row >= 3) return null;
			return backing[col + row * 3];
		}
		@Override public void setInventorySlotContents(int slot, ItemStack stack) {
			if(slot >= 0 && slot < 9) backing[slot] = stack;
		}
		@Override public ItemStack decrStackSize(int slot, int count) { return null; }
		@Override public ItemStack getStackInSlotOnClosing(int slot) { return null; }
	}

	public int getComparatorValue() {
		return AddonRedstoneHelper.calcComparator(this.power, MAX_POWER);
	}

	@Override
	public String[] getFunctionInfo() {
		return new String[] {
			PREFIX_VALUE + "power",
			PREFIX_VALUE + "output",
			PREFIX_VALUE + "redstone"
		};
	}

	@Override
	public String provideRORValue(String name) {
		if((PREFIX_VALUE + "power").equals(name)) return Long.toString(this.power);
		if((PREFIX_VALUE + "output").equals(name)) return Integer.toString(slots[SLOT_OUTPUT] != null ? slots[SLOT_OUTPUT].stackSize : 0);
		if((PREFIX_VALUE + "redstone").equals(name)) return this.rsPowered ? "1" : "0";
		return null;
	}
}
