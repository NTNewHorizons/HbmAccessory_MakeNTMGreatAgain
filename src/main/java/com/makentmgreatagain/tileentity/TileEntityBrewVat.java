package com.makentmgreatagain.tileentity;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.hbm.blocks.generic.BlockNTMFlower.EnumFlowerType;
import com.hbm.blocks.generic.BlockTallPlant.EnumTallFlower;
import com.hbm.inventory.FluidContainerRegistry;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.ItemEnums.EnumPlantType;
import com.hbm.items.ModItems;
import com.hbm.items.machine.IItemFluidIdentifier;
import com.makentmgreatagain.blocks.BlockBrewVat;
import com.makentmgreatagain.blocks.BlockBrewVat.VatMaterial;
import com.makentmgreatagain.brew.BrewCatalog;
import com.makentmgreatagain.brew.BrewCellar;
import com.makentmgreatagain.brew.BrewData;
import com.makentmgreatagain.brew.BrewData.BrewEffect;
import com.makentmgreatagain.brew.BrewEngine;
import com.makentmgreatagain.brew.BrewRegistry;
import com.makentmgreatagain.brew.BrewRegistry.FluidProfile;
import com.makentmgreatagain.brew.BrewRegistry.IngredientProfile;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.items.ItemIndustrialBottle;

import api.hbm.fluidmk2.IFillableItem;
import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemBucket;
import net.minecraft.item.ItemFlintAndSteel;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.potion.Potion;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.EnumSkyBlock;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 敞口酿酒大桶/大缸 TileEntity（木/砖/铅/冰/地狱岩 5 种材质，容量统一 8000 mB = 8 瓶）：
 * <ul>
 *   <li>严禁接入管道与任何自动化（不实现 IFluidHandler / IInventory / ISidedInventory）；</li>
 *   <li>可存放任意 HBM 流体（单次容器容量不得超过 8000 mB）；投料后在暗处 (亮度 &lt; 8) 按内置计时器自动自然发酵；</li>
 *   <li>投入桶内的原料：爆炸/辐射/核装药/掉落物危险/负面词条立即生效，而正面加成属性需经过发酵与陈化阶段才逐步增长；</li>
 *   <li>内置严格计时器（1 游戏日 = 24,000 ticks，免疫 /time set 与睡觉）；冰桶见光或见热融化为木桶且保留全部酒液。</li>
 * </ul>
 */
public class TileEntityBrewVat extends TileEntity {

	public static final int BOTTLE_MB = 1000;
	public static final int MAX_CAPACITY = 8000;
	public static final int MAX_SOLID_ITEMS = 12;
	/** 1 游戏日 = 24,000 内置 ticks（完全独立于世界时间，免疫 /time set 与睡觉） */
	public static final int TICKS_PER_GAME_DAY = 24000;
	/** 酒桶满陈化上限：6 天（常规 2~6 天即可完成节点质变、隐藏地窖特质觉醒与随机异变） */
	public static final int MAX_VAT_AGE_DAYS = 6;

	public static final int STATE_EMPTY      = 0;
	public static final int STATE_FLUID      = 1; // 存放 HBM 流体（未投料，可取回或投料转发酵）
	public static final int STATE_FERMENTING = 2; // 已投料，暗处 (<8) 按内置计时器自然发酵
	public static final int STATE_LIQUOR     = 3; // 成品酒（空瓶右键接 1000 mB，可混倒/泡料/分阶段陈化）

	public int state = STATE_EMPTY;
	public int fillMb = 0;
	/** 实时液面渲染颜色 (RGB) */
	public int liquidColor = 0xD99A3B;

	public static final class FluidMixEntry {
		public FluidType type;
		public int mb;

		public FluidMixEntry(FluidType type, int mb) {
			this.type = type;
			this.mb = mb;
		}
	}

	/** STATE_FLUID / STATE_FERMENTING 阶段的主 HBM 流体（向后兼容旧存档，混装时指向占比最高的流体） */
	public FluidType mashFluid = Fluids.NONE;
	/** STATE_FLUID / STATE_FERMENTING 阶段混装的全部 HBM 流体及其占比 (mB) */
	public final List<FluidMixEntry> mixedFluids = new ArrayList<FluidMixEntry>();
	/** 桶内未发酵阶段已倒入的原版牛奶量 (mB) */
	public int milkMb = 0;
	/** 是否以原版牛奶桶作为液态基底倒入（用于奶酒/百利甜发酵与生奶舀出） */
	public boolean isMilkBase = false;
	/** 混装流体中是否含有切伦科夫发光流体（如重水/铯蓝/野火/异星等） */
	public boolean mashGlow = false;
	/** 投入或直接扔进敞口桶的固体配料（最多 12 个） */
	public final List<ItemStack> mashIngredients = new ArrayList<ItemStack>();
	/** 投料者名字（用于自然发酵成品酒落款） */
	public String brewerName = "";
	/** 内置发酵计时器 (0 .. TICKS_PER_GAME_DAY) */
	public int fermentTicks = 0;

	/** STATE_LIQUOR 阶段的成品酒数据 */
	public BrewData liquorData = null;
	/** 已混入的不同酒种数（>= 2 触发特调混酿，>= 3 触发混沌黑暗料理） */
	public int distinctLiquors = 0;
	/** 成品酒阶段额外泡入的固体原料次数 */
	public int infusedSolids = 0;
	/** 内置桶陈计时器 (0 .. TICKS_PER_GAME_DAY) */
	public int ageTicks = 0;

	/** 泡料/投料积攒的正面属性待释放池（必须经过陈化阶段才会逐步兑现，绝不秒加） */
	public float pendingScore = 0.0F;
	public float pendingAbv = 0.0F;
	public float pendingCleanse = 0.0F;
	public int pendingXp = 0;
	public final List<BrewEffect> pendingEffects = new ArrayList<BrewEffect>();

	/** 是否已盖上桶盖（空手右键开关盖；盖盖后屏蔽扔料/倒液，并推进自然发酵与桶陈，不再受亮度限制） */
	public boolean sealed = false;

	/** 酒桶主人 UUID（放下方块时绑定；旧存档酒桶为空） */
	public String ownerUUID = "";
	/** 酒桶主人显示名 */
	public String ownerName = "";
	/** 是否已锁定：锁定后只有主人可以交互 */
	public boolean locked = false;

	/** 冰桶当前受热/受光融化进度 (0..100) */
	public int meltHeatCounter = 0;

	private int internalTick = 0;
	private boolean melting = false;

	public boolean hasOwner() {
		return ownerUUID != null && !ownerUUID.isEmpty();
	}

	public boolean isOwner(EntityPlayer player) {
		return player != null && hasOwner() && ownerUUID.equals(player.getUniqueID().toString());
	}

	public void bindOwner(EntityPlayer player) {
		if(player == null) return;
		this.ownerUUID = player.getUniqueID().toString();
		this.ownerName = player.getCommandSenderName();
	}

	public void notifyOwned(EntityPlayer player) {
		if(player != null) {
			player.addChatMessage(new net.minecraft.util.ChatComponentTranslation("mnga.vat.lock.owned"));
		}
	}

	public VatMaterial getVatMaterial() {
		if(worldObj != null) {
			Block b = worldObj.getBlock(xCoord, yCoord, zCoord);
			if(b instanceof BlockBrewVat) {
				return ((BlockBrewVat) b).vatMaterial;
			}
		}
		return VatMaterial.WOOD;
	}

	@Override
	public boolean canUpdate() {
		return true;
	}

	@Override
	public void updateEntity() {
		if(worldObj == null || worldObj.isRemote || melting) return;
		internalTick++;

		VatMaterial mat = getVatMaterial();

		// 1. 冰桶融化判定：有照明设施 (方块光照 >= 8) 或紧邻热源 → 融化退化为木桶，完整保留酒液
		if(mat == VatMaterial.ICE && internalTick % 20 == 0) {
			if(isIceVatMelting()) {
				meltHeatCounter += 20;
				if(meltHeatCounter >= 100) {
					meltIceVatToWood();
					return;
				}
				sync();
			} else if(meltHeatCounter > 0) {
				meltHeatCounter = Math.max(0, meltHeatCounter - 20);
				sync();
			}
		}

		// 2. 敞口大桶直接吞入扔进去的物品（仅开盖时允许投入，每 8 tick 扫描一次，严格防刷）
		if(!sealed && !locked && fillMb > 0 && internalTick % 8 == 0) {
			absorbThrownItems();
		}

		// 2B. 欧罗巴酸雨期间：敞口且露天无顶棚遮挡的各类酒桶自动承接绿色酸雨（火山高温无雨区除外，每秒 +20 mB，上限 8000 mB）
		if(!sealed && internalTick % 20 == 0 && fillMb < MAX_CAPACITY
				&& worldObj.isRaining()
				&& com.makentmgreatagain.europa.EuropaLostMode.isEuropaWorld(worldObj)
				&& !com.makentmgreatagain.europa.ChunkProviderEuropaLost.isInVolcanoHeatZone(worldObj, xCoord + 0.5D, zCoord + 0.5D)
				&& worldObj.getPrecipitationHeight(xCoord, zCoord) <= yCoord + 1) {
			FluidType acidRain = com.makentmgreatagain.init.ModFluids.ACID_RAIN.type;
			if(acidRain != null && acidRain != Fluids.NONE
					&& (state == STATE_EMPTY || (state == STATE_FLUID && isSinglePureFluid() && mashFluid == acidRain))) {
				int add = Math.min(20, MAX_CAPACITY - fillMb);
				if(add > 0) {
					pourHbmFluid(acidRain, add, "");
				}
			}
		}

		// 3. 严格内置计时器推进自然发酵（盖盖后自动推进；只要桶内有任意流体，无需投入物品即可直接发酵）
		if((state == STATE_FERMENTING || state == STATE_FLUID) && fillMb > 0) {
			if(sealed) {
				int step = (mat == VatMaterial.NETHERRACK) ? 2 : 1;
				fermentTicks += step;
				if(fermentTicks >= TICKS_PER_GAME_DAY) {
					fermentTicks = TICKS_PER_GAME_DAY;
					finishNaturalFermentation(mat);
					sync();
				} else if(internalTick % 40 == 0) {
					sync();
				} else if(internalTick % 20 == 0) {
					markDirty();
				}
			}
			return;
		}

		// 4. 严格内置计时器推进成品酒桶内陈化（盖盖后分阶段逐步增长正面加成，取消光照判定）
		if(state == STATE_LIQUOR && fillMb > 0 && liquorData != null && liquorData.cellarDays < MAX_VAT_AGE_DAYS) {
			if(sealed) {
				int step = (mat == VatMaterial.NETHERRACK) ? 2 : 1;
				ageTicks += step;
				if(ageTicks >= TICKS_PER_GAME_DAY) {
					ageTicks -= TICKS_PER_GAME_DAY;
					advanceOneVatAgingDay(mat);
					sync();
				} else if(internalTick % 100 == 0) {
					sync();
				} else if(internalTick % 40 == 0) {
					markDirty();
				}
			}
		}
	}

	/** 判断冰桶当前是否处于非低温环境（附近有火把/萤石/灯具等照明设施或热源方块）。 */
	public boolean isIceVatMelting() {
		if(worldObj == null) return false;
		int blockLight = worldObj.getSavedLightValue(EnumSkyBlock.Block, xCoord, yCoord, zCoord);
		if(blockLight >= 8) return true;
		for(ForgeDirection d : ForgeDirection.VALID_DIRECTIONS) {
			int nx = xCoord + d.offsetX, ny = yCoord + d.offsetY, nz = zCoord + d.offsetZ;
			if(ny < 0 || ny > 255) continue;
			Block nb = worldObj.getBlock(nx, ny, nz);
			if(nb == Blocks.fire || nb == Blocks.lava || nb == Blocks.flowing_lava
					|| nb == Blocks.lit_furnace || nb == Blocks.torch || nb == Blocks.glowstone
					|| nb == Blocks.lit_pumpkin || nb == Blocks.lit_redstone_lamp
					|| nb == ModBlocks.brew_vat_netherrack) {
				return true;
			}
			if(nb != null && nb.getLightValue(worldObj, nx, ny, nz) >= 10) {
				return true;
			}
		}
		return false;
	}

	private void meltIceVatToWood() {
		if(melting) return;
		melting = true;
		NBTTagCompound saved = new NBTTagCompound();
		writeToNBT(saved);
		saved.setInteger("meltHeat", 0);

		worldObj.playSoundEffect(xCoord + 0.5D, yCoord + 0.5D, zCoord + 0.5D, "random.fizz", 0.85F, 1.05F);
		worldObj.setBlock(xCoord, yCoord, zCoord, ModBlocks.brew_vat_wood, 0, 3);
		TileEntity newTe = worldObj.getTileEntity(xCoord, yCoord, zCoord);
		if(newTe instanceof TileEntityBrewVat) {
			saved.setInteger("x", xCoord);
			saved.setInteger("y", yCoord);
			saved.setInteger("z", zCoord);
			newTe.readFromNBT(saved);
			((TileEntityBrewVat) newTe).sync();
		}
	}

	@SuppressWarnings("unchecked")
	private void absorbThrownItems() {
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				xCoord + 0.08D, yCoord + 0.20D, zCoord + 0.08D,
				xCoord + 0.92D, yCoord + 1.12D, zCoord + 0.92D);
		List<EntityItem> items = worldObj.getEntitiesWithinAABB(EntityItem.class, box);
		if(items == null || items.isEmpty()) return;

		for(int i = 0; i < items.size(); i++) {
			EntityItem ei = items.get(i);
			if(ei == null || ei.isDead || ei.age < 8) continue;
			ItemStack st = ei.getEntityItem();
			if(st == null || st.stackSize <= 0 || !canAcceptSolidIngredient(st)) continue;

			ItemStack one = st.copy();
			one.stackSize = 1;
			boolean isMilkBucket = one.getItem() == net.minecraft.init.Items.milk_bucket;
			if(addSolidIngredient(one, null)) {
				st.stackSize--;
				if(st.stackSize <= 0) {
					ei.setDead();
				} else {
					ei.setEntityItemStack(st);
				}
				if(isMilkBucket) {
					worldObj.spawnEntityInWorld(new EntityItem(worldObj, xCoord + 0.5D, yCoord + 1.05D, zCoord + 0.5D,
							new ItemStack(net.minecraft.init.Items.bucket, 1)));
				}
				worldObj.playSoundEffect(xCoord + 0.5D, yCoord + 0.7D, zCoord + 0.5D,
						"game.neutral.swim.splash", 0.5F, 1.15F + worldObj.rand.nextFloat() * 0.2F);
				return;
			}
		}
	}

	/** 过滤掉酒瓶、各类流体容器（含 HBM 满/空流体罐与流体桶）与工具护甲，避免误吞容器。 */
	public static boolean canAcceptSolidIngredient(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return false;
		Item item = stack.getItem();
		if(item instanceof ItemIndustrialBottle) return false;
		if(item instanceof ItemBucket || item instanceof IFillableItem || item instanceof IItemFluidIdentifier) return false;
		if(item == ModItems.fluid_barrel_infinite || item == ModItems.fluid_barrel_empty || item == ModItems.fluid_barrel_full
				|| item == ModItems.fluid_tank_empty || item == ModItems.fluid_tank_full
				|| item == ModItems.fluid_tank_lead_empty || item == ModItems.fluid_tank_lead_full
				|| item == ModItems.canister_empty || item == ModItems.canister_full
				|| item == ModItems.gas_empty || item == ModItems.gas_full) {
			return false;
		}
		if(FluidContainerRegistry.getFluidType(stack) != Fluids.NONE) return false;
		if(item instanceof ItemTool || item instanceof ItemSword || item instanceof ItemArmor
				|| item instanceof ItemHoe || item instanceof ItemShears || item instanceof ItemFlintAndSteel) {
			return false;
		}
		// 与工业酿造机（BrewRegistry.isAllowedIngredient）保持一致：禁止投入普通方块与机器，仅保留植物/真菌/爆炸物等特定配料
		return BrewRegistry.isAllowedIngredient(stack);
	}

	/**
	 * 往敞口桶投入 1 个固体原料：
	 * - 流体态：进入自然发酵（需在暗处 <8 满 1 游戏日后才成酒）；
	 * - 成品酒态：爆炸/辐射/核装药/掉落物危险/负面词条立即生效，正面属性进入待释放池，经后续陈化阶段逐步增长。
	 */
	public boolean addSolidIngredient(ItemStack single, String playerName) {
		if(single == null || single.getItem() == null || fillMb <= 0) return false;
		BrewRegistry.init();

		if(state == STATE_FLUID || state == STATE_FERMENTING) {
			if(mashIngredients.size() >= MAX_SOLID_ITEMS) return false;
			ItemStack copy = single.copy();
			copy.stackSize = 1;
			mashIngredients.add(copy);
			if(playerName != null && playerName.length() > 0) {
				this.brewerName = playerName;
			}
			IngredientProfile ip = BrewRegistry.resolveIngredient(copy);
			if(ip != null) {
				liquidColor = blendRgb(liquidColor, ip.color, 0.20F);
			}
			if(state == STATE_FLUID) {
				state = STATE_FERMENTING;
				fermentTicks = 0;
			}
			sync();
			return true;
		}

		if(state == STATE_LIQUOR && liquorData != null) {
			if(infusedSolids >= MAX_SOLID_ITEMS) return false;
			infuseSolidIntoLiquor(single);
			infusedSolids++;
			sync();
			return true;
		}
		return false;
	}

	/** 倒入 1 桶 (1000 mB) 原版牛奶：空桶可直接倒奶起底，已有流体/酒则按体积比例混色并保留牛奶属性。 */
	public boolean pourMilkBucket(String playerName) {
		if(fillMb + BOTTLE_MB > MAX_CAPACITY) return false;
		int milkCol = 0xF7F5EE;

		if(state == STATE_EMPTY) {
			state = STATE_FERMENTING;
			mixedFluids.clear();
			mashFluid = Fluids.NONE;
			isMilkBase = true;
			milkMb = BOTTLE_MB;
			mashGlow = false;
			fillMb = BOTTLE_MB;
			liquidColor = milkCol;
			mashIngredients.clear();
			mashIngredients.add(new ItemStack(net.minecraft.init.Items.milk_bucket, 1));
			if(playerName != null && playerName.length() > 0) this.brewerName = playerName;
			fermentTicks = 0;
			clearPendingBonuses();
			sync();
			return true;
		}
		if(state == STATE_FLUID || state == STATE_FERMENTING) {
			float w = (float) BOTTLE_MB / (float) (fillMb + BOTTLE_MB);
			liquidColor = blendRgb(liquidColor, milkCol, w);
			fillMb += BOTTLE_MB;
			milkMb += BOTTLE_MB;
			if(playerName != null && playerName.length() > 0) this.brewerName = playerName;
			if(mashIngredients.size() < MAX_SOLID_ITEMS && countMilkInMash() < 2) {
				mashIngredients.add(new ItemStack(net.minecraft.init.Items.milk_bucket, 1));
			}
			if(state == STATE_FLUID) {
				state = STATE_FERMENTING;
				fermentTicks = 0;
			}
			sync();
			return true;
		}
		if(state == STATE_LIQUOR && liquorData != null) {
			BrewData milk = new BrewData();
			milk.autoName = "牛奶";
			milk.color = milkCol;
			milk.sealColor = 0xE6E2D5;
			milk.abv = 0.0F;
			milk.score = 60.0F;
			milk.sweet = 24;
			milk.cureDebuffs = true;
			milk.antiDizzy = true;
			milk.brewedItems.add("牛奶");
			milk.brewerName = (playerName != null && playerName.length() > 0) ? playerName : "酒窖桶藏";
			blendLiquorIntoVat(milk, BOTTLE_MB);
			sync();
			return true;
		}
		return false;
	}

	private int countMilkInMash() {
		int c = 0;
		for(int i = 0; i < mashIngredients.size(); i++) {
			ItemStack st = mashIngredients.get(i);
			if(st != null && st.getItem() == net.minecraft.init.Items.milk_bucket) c++;
		}
		return c;
	}

	/** 校验当前酒桶能否接收指定类型与数量的 HBM 流体（纯判定，不修改桶内状态）。 */
	public boolean canPourHbmFluid(FluidType type, int amountMb) {
		if(this.sealed) return false;
		if(type == null || type == Fluids.NONE || amountMb <= 0 || amountMb > MAX_CAPACITY) return false;
		if(fillMb + amountMb > MAX_CAPACITY) return false;
		return state == STATE_EMPTY
				|| state == STATE_FLUID
				|| state == STATE_FERMENTING
				|| (state == STATE_LIQUOR && liquorData != null);
	}

	/** 倒入指定量的 HBM 流体（调用方已校验容器总容量 <= 8000 mB 且余量足够）；支持桶内任意混装并按体积比例混色与保留全部属性。 */
	public boolean pourHbmFluid(FluidType type, int amountMb, String playerName) {
		if(!canPourHbmFluid(type, amountMb)) return false;
		BrewRegistry.init();
		int col = resolveFluidColor(type);

		if(state == STATE_EMPTY) {
			state = STATE_FLUID;
			mixedFluids.clear();
			milkMb = 0;
			isMilkBase = false;
			mashGlow = false;
			addOrAccumulateFluid(type, amountMb);
			fillMb = amountMb;
			liquidColor = col;
			mashIngredients.clear();
			if(playerName != null && playerName.length() > 0) this.brewerName = playerName;
			fermentTicks = 0;
			clearPendingBonuses();
			sync();
			return true;
		}
		if(state == STATE_FLUID || state == STATE_FERMENTING) {
			float w = (float) amountMb / (float) (fillMb + amountMb);
			liquidColor = blendRgb(liquidColor, col, w);
			fillMb += amountMb;
			addOrAccumulateFluid(type, amountMb);
			if(playerName != null && playerName.length() > 0) this.brewerName = playerName;
			sync();
			return true;
		}
		if(state == STATE_LIQUOR && liquorData != null) {
			// 往成品酒里直接倒 HBM 流体 → 立即混色并完整保留该流体的全部特性/毒性/高温/腐蚀危害
			BrewData raw = buildSingleFluidRawBrew(type, playerName);
			blendLiquorIntoVat(raw, amountMb);
			sync();
			return true;
		}
		return false;
	}

	private static int resolveFluidColor(FluidType type) {
		if(type == null || type == Fluids.NONE) return 0x9AD8F5;
		FluidProfile fp = BrewRegistry.resolveFluid(type);
		if(fp != null && (fp.color & 0xFFFFFF) != 0) return fp.color & 0xFFFFFF;
		int c = type.getColor() & 0xFFFFFF;
		return c != 0 ? c : 0x7EB8D9;
	}

	private void addOrAccumulateFluid(FluidType type, int amountMb) {
		if(type == null || type == Fluids.NONE || amountMb <= 0) return;
		boolean found = false;
		for(int i = 0; i < mixedFluids.size(); i++) {
			FluidMixEntry e = mixedFluids.get(i);
			if(e.type == type) {
				e.mb += amountMb;
				found = true;
				break;
			}
		}
		if(!found && mixedFluids.size() < 16) {
			mixedFluids.add(new FluidMixEntry(type, amountMb));
		}
		// 更新主流体为占比最高者
		FluidType best = mashFluid;
		int bestMb = -1;
		for(int i = 0; i < mixedFluids.size(); i++) {
			FluidMixEntry e = mixedFluids.get(i);
			if(e.type != null && e.type != Fluids.NONE && e.mb > bestMb) {
				best = e.type;
				bestMb = e.mb;
			}
		}
		if(best != null && best != Fluids.NONE) {
			this.mashFluid = best;
		}
		FluidProfile fp = BrewRegistry.resolveFluid(type);
		if(fp != null && fp.cherenkov) {
			this.mashGlow = true;
		}
	}

	/** 仅当桶内是未混装的单一纯 HBM 流体时，才允许用空流体罐/桶原样取回（杜绝混液转化刷流体）。 */
	public boolean isSinglePureFluid() {
		if(state != STATE_FLUID || fillMb <= 0 || milkMb > 0 || isMilkBase) return false;
		if(mixedFluids.size() == 1) {
			FluidType ft = mixedFluids.get(0).type;
			return ft != null && ft != Fluids.NONE;
		}
		return mixedFluids.isEmpty() && mashFluid != null && mashFluid != Fluids.NONE;
	}

	public int getDistinctFluidCount() {
		int c = 0;
		for(int i = 0; i < mixedFluids.size(); i++) {
			FluidMixEntry e = mixedFluids.get(i);
			if(e.type != null && e.type != Fluids.NONE && e.mb > 0) c++;
		}
		if(c == 0 && !isMilkBase && mashFluid != null && mashFluid != Fluids.NONE && fillMb > 0
				&& (state == STATE_FLUID || state == STATE_FERMENTING)) {
			c = 1;
		}
		if(milkMb > 0 || (isMilkBase && c == 0 && fillMb > 0)) c++;
		return c;
	}

	public boolean isMixedFluid() {
		return getDistinctFluidCount() >= 2;
	}

	/** 返回当前桶内流体（或混装流体）的简明名称，用于 HUD 与未发酵酒瓶命名。 */
	public String getFluidSummaryName() {
		List<String> names = new ArrayList<String>();
		List<FluidMixEntry> list = getEffectiveFluidList();
		for(int i = 0; i < list.size(); i++) {
			FluidType ft = list.get(i).type;
			if(ft != null && ft != Fluids.NONE) {
				String n = BrewRegistry.getSafeFluidName(ft);
				if(n != null && n.length() > 0 && !names.contains(n)) names.add(n);
			}
		}
		if(milkMb > 0 || (isMilkBase && names.isEmpty())) {
			String mName = BrewRegistry.getSafeItemName(new ItemStack(net.minecraft.init.Items.milk_bucket));
			if(mName == null || mName.length() == 0) mName = "牛奶";
			if(!names.contains(mName)) names.add(mName);
		}
		if(names.isEmpty()) return "?";
		if(names.size() == 1) return names.get(0);
		if(names.size() == 2) return names.get(0) + "+" + names.get(1);
		return names.get(0) + "+" + names.get(1) + "+" + (names.size() - 2);
	}

	public List<FluidMixEntry> getEffectiveFluidList() {
		if(!mixedFluids.isEmpty()) return mixedFluids;
		List<FluidMixEntry> fallback = new ArrayList<FluidMixEntry>();
		if(!isMilkBase && mashFluid != null && mashFluid != Fluids.NONE && fillMb > 0) {
			fallback.add(new FluidMixEntry(mashFluid, fillMb));
		}
		return fallback;
	}

	private void scaleMixedFluidsOnDrain(int oldFill, int newFill) {
		if(oldFill <= 0 || newFill <= 0) return;
		float ratio = (float) newFill / (float) oldFill;
		for(int i = 0; i < mixedFluids.size(); i++) {
			FluidMixEntry e = mixedFluids.get(i);
			e.mb = Math.max(1, Math.round(e.mb * ratio));
		}
		if(milkMb > 0) {
			milkMb = Math.max(1, Math.round(milkMb * ratio));
		}
	}

	/** 桶内直接舀出未发酵纯流体时的真实酒精度（HBM 工业乙醇/甲醇原液按 95.0% vol 计，具备可燃燃料热值）。 */
	private static float resolveRawFluidAbv(FluidType type, FluidProfile fp) {
		if(type == Fluids.ETHANOL) return 95.0F;
		if(com.makentmgreatagain.init.ModFluids.METHANOL != null
				&& type == com.makentmgreatagain.init.ModFluids.METHANOL.type) {
			return 95.0F;
		}
		return fp != null ? fp.baseAbv : 0.0F;
	}

	private BrewData buildSingleFluidRawBrew(FluidType type, String playerName) {
		BrewRegistry.init();
		FluidProfile fp = BrewRegistry.resolveFluid(type);
		BrewData raw = new BrewData();
		raw.autoName = fp != null ? fp.namePrefix : BrewRegistry.getSafeFluidName(type);
		raw.color = resolveFluidColor(type);
		raw.sealColor = 0x7A7A7A;
		raw.abv = resolveRawFluidAbv(type, fp);
		raw.score = 24.0F;
		raw.sweet = fp != null ? fp.sweet : 10;
		raw.sour = fp != null ? fp.sour : 10;
		raw.bitter = fp != null ? fp.bitter : 15;
		raw.spicy = fp != null ? fp.spicy : 5;
		raw.residualRad = fp != null ? fp.radAdd : 0.0F;
		raw.cleanseRad = fp != null ? fp.cleanseRad : 0.0F;
		raw.xpBonus = fp != null ? fp.xpBonus : 0;
		raw.cherenkovGlow = fp != null && fp.cherenkov;
		raw.brewerName = (playerName != null && playerName.length() > 0) ? playerName : "酒窖桶藏";
		String fLoc = BrewRegistry.getSafeFluidName(type);
		if(fLoc != null && fLoc.length() > 0) raw.brewedItems.add(fLoc);
		applyFluidTraitsToBrew(type, raw);
		return raw;
	}

	/** 从纯流体态 (单一未混装 STATE_FLUID) 取出指定量 HBM 流体（用于空桶/空罐取回存液）。 */
	public boolean drainHbmFluid(int amountMb) {
		if(!isSinglePureFluid()) return false;
		if(amountMb <= 0 || amountMb > fillMb) return false;
		fillMb -= amountMb;
		if(fillMb <= 0) {
			clearVat();
		} else if(mixedFluids.size() == 1) {
			mixedFluids.get(0).mb = fillMb;
		}
		sync();
		return true;
	}

	/** 倒入 1 瓶成品酒 (1000 mB)：空桶直接入桶，同款酒合并桶陈，不同酒实时混色做黑暗料理。 */
	public boolean pourFilledBottle(BrewData incoming, String playerName) {
		if(incoming == null) return false;
		if(fillMb + BOTTLE_MB > MAX_CAPACITY) return false;

		BrewData cleanIn = incoming.copy();
		cleanIn.blindLabel = false;
		if(BrewCatalog.isCatalogSample(cleanIn)) {
			cleanIn.brewerName = (playerName != null && playerName.length() > 0) ? playerName : "酒窖桶藏";
		}

		if(state == STATE_EMPTY) {
			state = STATE_LIQUOR;
			fillMb = BOTTLE_MB;
			liquorData = cleanIn;
			liquidColor = liquorData.color;
			distinctLiquors = 1;
			infusedSolids = 0;
			ageTicks = 0;
			clearPendingBonuses();
			sync();
			return true;
		}
		if(state == STATE_LIQUOR && liquorData != null) {
			blendLiquorIntoVat(cleanIn, BOTTLE_MB);
			sync();
			return true;
		}
		if(state == STATE_FLUID || state == STATE_FERMENTING) {
			BrewData base = buildUnfermentedBottleData(playerName);
			int prevDistinct = Math.max(1, getDistinctFluidCount());
			int prevSolids = mashIngredients.size();
			state = STATE_LIQUOR;
			liquorData = base;
			distinctLiquors = prevDistinct;
			infusedSolids = prevSolids;
			ageTicks = 0;
			mashIngredients.clear();
			mixedFluids.clear();
			milkMb = 0;
			isMilkBase = false;
			mashGlow = false;
			clearPendingBonuses();
			blendLiquorIntoVat(cleanIn, BOTTLE_MB);
			sync();
			return true;
		}
		return false;
	}

	/** 桶内只要有 >= 1000 mB 的任意液体（成品酒、未发酵原浆或任意 HBM 流体），均可拿空酒瓶舀出。 */
	public boolean canScoopBottle() {
		if(fillMb < BOTTLE_MB) return false;
		if(state == STATE_LIQUOR) return liquorData != null;
		return state == STATE_FLUID || state == STATE_FERMENTING;
	}

	/** 拿空酒瓶直接舀出 1 瓶 (1000 mB) 桶内液体（含未发酵混装流体/原浆与任意 HBM 流体，完整保留混色与全部属性 NBT）。 */
	public ItemStack scoopBottle(String playerName) {
		if(!canScoopBottle()) return null;
		BrewData out;
		if(state == STATE_LIQUOR && liquorData != null) {
			out = liquorData.copy();
			out.color = this.liquidColor;
			if(BrewCatalog.isCatalogSample(out)) {
				out.brewerName = (playerName != null && playerName.length() > 0) ? playerName : "酒窖桶藏";
			}
		} else {
			out = buildUnfermentedBottleData(playerName);
		}
		ItemStack bottle = ItemIndustrialBottle.createFilled(out);
		int oldFill = fillMb;
		fillMb -= BOTTLE_MB;
		if(fillMb <= 0) {
			clearVat();
		} else if(state == STATE_FLUID || state == STATE_FERMENTING) {
			scaleMixedFluidsOnDrain(oldFill, fillMb);
		}
		sync();
		return bottle;
	}

	/** 将单个 HBM 流体的药效、原生特性（腐蚀/毒性/污染/温度/可燃/反物质/等离子等）与危害完整写入目标 BrewData。 */
	private static boolean applyFluidTraitsToBrew(FluidType ft, BrewData out) {
		if(ft == null || ft == Fluids.NONE || out == null) return false;
		FluidProfile fp = BrewRegistry.resolveFluid(ft);
		if(fp != null) {
			if(fp.cherenkov) out.cherenkovGlow = true;
			if(fp.potionId >= 0) {
				mergeEffectList(out.effects, fp.potionId, fp.potionDur, fp.potionAmp);
			}
			if(fp.tag != null && fp.tag.length() > 0 && out.flavorTags.size() < 5) {
				addTagUnique(out, fp.tag);
			}
		}
		List<BrewEffect> extras = BrewRegistry.extractFluidExtraEffects(ft);
		for(int i = 0; i < extras.size(); i++) {
			BrewEffect fe = extras.get(i);
			mergeEffectList(out.effects, fe.potionId, fe.durationTicks, fe.amplifier);
		}
		boolean anyDanger = BrewEngine.applyImmediateFluidHazards(ft, out);
		if(ft == Fluids.ENDERJUICE) {
			if(out.specialTrait == BrewData.TRAIT_NONE) out.specialTrait = BrewData.TRAIT_PHASE_BLINK;
		} else if(ft == Fluids.LAVA || ft == Fluids.BALEFIRE || ft == Fluids.NITAN || ft.temperature >= 300) {
			if(out.specialTrait == BrewData.TRAIT_NONE) out.specialTrait = BrewData.TRAIT_THERMAL_SHOCK;
		}
		if(ft == Fluids.SALIENT || ft == Fluids.MUG || ft == Fluids.MUG_HOT) {
			out.antiDizzy = true;
		}
		if(ft.temperature <= -50) {
			out.extinguishFire = true;
			if(ft.temperature <= -150 && out.specialTrait == BrewData.TRAIT_NONE) {
				out.specialTrait = BrewData.TRAIT_CRYO_NOVA;
			}
		}
		if(ft.temperature > 60) {
			out.igniteBurp = true;
		}
		if(fp != null && fp.toxic) {
			anyDanger = true;
		}
		return anyDanger;
	}

	/** 将桶内未发酵原浆、单种或混装的任意 HBM 流体打包为完整 BrewData（保留混合液色与每种流体的全部属性及危险 NBT）。 */
	private BrewData buildUnfermentedBottleData(String playerName) {
		BrewRegistry.init();
		List<FluidMixEntry> fluids = getEffectiveFluidList();
		boolean hasMilk = milkMb > 0 || (isMilkBase && fluids.isEmpty());
		int distinctCount = fluids.size() + (hasMilk ? 1 : 0);
		boolean mixed = distinctCount >= 2;
		boolean hasNonMilkSolids = mashIngredients.size() > countMilkInMash();

		BrewData out = new BrewData();
		if(mixed) {
			String summary = getFluidSummaryName();
			if(hasNonMilkSolids) {
				out.autoName = (distinctCount <= 2) ? (summary + "生醪") : "混合生醪";
				addTagUnique(out, "混合流体");
				addTagUnique(out, "未熟原浆");
			} else {
				out.autoName = (distinctCount <= 2) ? (summary + "混合液") : "混合原液";
				addTagUnique(out, "混合流体");
			}
		} else if(hasMilk && fluids.isEmpty()) {
			if(!hasNonMilkSolids) {
				out.autoName = "牛奶";
			} else {
				out.autoName = "牛奶生醪";
				addTagUnique(out, "未熟原浆");
			}
		} else {
			FluidType ft = fluids.isEmpty() ? Fluids.WATER : fluids.get(0).type;
			FluidProfile fp = BrewRegistry.resolveFluid(ft);
			String safeFluidName = BrewRegistry.getSafeFluidName(ft);
			String fluidTitle = (fp != null && fp.namePrefix != null && fp.namePrefix.length() > 0)
					? fp.namePrefix : safeFluidName;
			if(state == STATE_FERMENTING && !mashIngredients.isEmpty()) {
				out.autoName = fluidTitle + "生醪";
				addTagUnique(out, "未熟原浆");
			} else {
				out.autoName = safeFluidName;
			}
		}

		out.brewerName = (playerName != null && playerName.length() > 0) ? playerName : "酒窖桶藏";
		FluidType rawPrimary = fluids.isEmpty() ? Fluids.WATER : fluids.get(0).type;
		out.routeId = chooseNaturalRoute(getVatMaterial(), rawPrimary,
				mashIngredients.toArray(new ItemStack[mashIngredients.size()]));
		out.color = this.liquidColor;
		out.agingMode = BrewData.AGING_NONE;
		out.agingYears = 0;

		// 按各流体体积比例加权计算度数/风味/净辐/经验，同时完整叠加每种流体的全部特性、药效与危害
		int totalVol = hasMilk ? Math.max(1, milkMb > 0 ? milkMb : fillMb) : 0;
		for(int i = 0; i < fluids.size(); i++) {
			totalVol += Math.max(1, fluids.get(i).mb);
		}
		if(totalVol <= 0) totalVol = 1;

		float abvSum = 0.0F;
		float sweetSum = 0.0F, sourSum = 0.0F, bitterSum = 0.0F, spicySum = 0.0F;
		float cleanseSum = 0.0F, xpSum = 0.0F;
		float radSum = 0.0F;
		boolean anyDanger = false;

		if(hasMilk) {
			float share = (float) Math.max(1, milkMb > 0 ? milkMb : fillMb) / (float) totalVol;
			sweetSum += 24.0F * share;
			out.cureDebuffs = true;
			out.antiDizzy = true;
			if(mixed && out.brewedItems.size() < 12) {
				String mName = net.minecraft.init.Items.milk_bucket.getItemStackDisplayName(
						new ItemStack(net.minecraft.init.Items.milk_bucket));
				if(mName != null && mName.length() > 0 && !out.brewedItems.contains(mName)) {
					out.brewedItems.add(mName);
				}
			}
		}

		for(int i = 0; i < fluids.size(); i++) {
			FluidMixEntry e = fluids.get(i);
			FluidType ft = e.type;
			if(ft == null || ft == Fluids.NONE) continue;
			float share = (float) Math.max(1, e.mb) / (float) totalVol;
			FluidProfile fp = BrewRegistry.resolveFluid(ft);
			abvSum += resolveRawFluidAbv(ft, fp) * share;
			if(fp != null) {
				sweetSum += fp.sweet * share;
				sourSum += fp.sour * share;
				bitterSum += fp.bitter * share;
				spicySum += fp.spicy * share;
				cleanseSum += fp.cleanseRad * share;
				xpSum += fp.xpBonus * share;
				if(fp.radAdd > 0.0F) {
					radSum += fp.radAdd * Math.max(0.5F, share);
				}
			}
			if(mixed) {
				String fLoc = BrewRegistry.getSafeFluidName(ft);
				if(fLoc != null && fLoc.length() > 0 && out.brewedItems.size() < 12 && !out.brewedItems.contains(fLoc)) {
					out.brewedItems.add(fLoc);
				}
			}
			if(applyFluidTraitsToBrew(ft, out)) {
				anyDanger = true;
			}
		}

		out.abv = Math.round(abvSum * 10.0F) / 10.0F;
		out.sweet = clamp100(Math.round(sweetSum));
		out.sour = clamp100(Math.round(sourSum));
		out.bitter = clamp100(Math.round(bitterSum));
		out.spicy = clamp100(Math.round(spicySum));
		out.cleanseRad = Math.min(300.0F, Math.round(cleanseSum * 10.0F) / 10.0F);
		out.xpBonus = Math.min(500, Math.round(xpSum));
		out.residualRad += radSum;

		// 逐个继承已投入桶内的固体原料成分、染色、爆炸/辐射/核装药/掉落危险与负面效果（未发酵不给正面加成）
		for(int i = 0; i < mashIngredients.size(); i++) {
			ItemStack st = mashIngredients.get(i);
			if(st == null || st.getItem() == null) continue;
			String dName = BrewRegistry.getSafeItemName(st);
			if(dName != null && dName.length() > 0 && out.brewedItems.size() < 12 && !out.brewedItems.contains(dName)) {
				out.brewedItems.add(dName);
			}
			if(BrewEngine.applyImmediateSolidHazards(st, out)) {
				anyDanger = true;
			}
			IngredientProfile ip = BrewRegistry.resolveIngredient(st);
			if(ip != null) {
				if(ip.radAdd > 0.0F) {
					out.residualRad += ip.radAdd * 0.6F;
					anyDanger = true;
				}
				if(ip.cherenkov) out.cherenkovGlow = true;
				if(ip.igniteBurp) out.igniteBurp = true;
				if(ip.potionId >= 0 && ip.potionId < Potion.potionTypes.length) {
					Potion p = Potion.potionTypes[ip.potionId];
					if(p != null && com.hbm.potion.HbmPotion.getIsBadEffect(p)) {
						mergeEffectList(out.effects, ip.potionId, Math.max(200, ip.potionDur), ip.potionAmp);
					}
				}
			}
		}

		// 未发酵状态保持较低生料评分，随已发酵进度微幅过渡
		float progFrac = ((state == STATE_FERMENTING || state == STATE_FLUID) && fermentTicks > 0)
				? Math.min(0.95F, Math.max(0.0F, fermentTicks / (float) TICKS_PER_GAME_DAY))
				: 0.0F;
		float rawScore = anyDanger ? 18.0F : (24.0F + progFrac * 14.0F);
		out.score = Math.round(rawScore * 10.0F) / 10.0F;
		out.sealColor = computeSealColorByScore(out.score);
		return out;
	}

	public void clearVat() {
		state = STATE_EMPTY;
		fillMb = 0;
		liquidColor = 0xD99A3B;
		mashFluid = Fluids.NONE;
		mixedFluids.clear();
		milkMb = 0;
		isMilkBase = false;
		mashGlow = false;
		mashIngredients.clear();
		fermentTicks = 0;
		liquorData = null;
		distinctLiquors = 0;
		infusedSolids = 0;
		ageTicks = 0;
		clearPendingBonuses();
	}

	private void clearPendingBonuses() {
		pendingScore = 0.0F;
		pendingAbv = 0.0F;
		pendingCleanse = 0.0F;
		pendingXp = 0;
		pendingEffects.clear();
	}

	// ==================== 自然发酵结算（基础起酿 + 后续分阶段成长） ====================

	private void finishNaturalFermentation(VatMaterial mat) {
		Random rand = worldObj.rand;
		List<FluidMixEntry> fluids = new ArrayList<FluidMixEntry>(getEffectiveFluidList());
		boolean hadMixed = isMixedFluid();
		boolean hadMilk = milkMb > 0 || isMilkBase;
		int prevVatColor = this.liquidColor;

		FluidType primary = Fluids.WATER;
		int bestMb = -1;
		for(int i = 0; i < fluids.size(); i++) {
			FluidMixEntry e = fluids.get(i);
			if(e.type != null && e.type != Fluids.NONE && e.mb > bestMb) {
				primary = e.type;
				bestMb = e.mb;
			}
		}

		List<ItemStack> evalIngs = new ArrayList<ItemStack>(mashIngredients.size() + 1);
		boolean hasMilkInIngs = false;
		for(int i = 0; i < mashIngredients.size(); i++) {
			ItemStack st = mashIngredients.get(i);
			if(st != null && st.getItem() != null) {
				evalIngs.add(st);
				if(st.getItem() == Items.milk_bucket) hasMilkInIngs = true;
			}
		}
		if(hadMilk && !hasMilkInIngs) {
			evalIngs.add(new ItemStack(Items.milk_bucket, 1));
		}

		ItemStack[] ingArr = evalIngs.toArray(new ItemStack[evalIngs.size()]);
		ItemStack vesselCatalyst = getVirtualVatCatalyst(mat, ingArr);
		int routeId = chooseNaturalRoute(mat, primary, ingArr);
		double[] win = BrewEngine.getRouteTempWindow(routeId);
		double idealTemp = (win[0] + win[1]) * 0.5D;

		BrewData result = BrewEngine.evaluate(
				primary,
				ingArr, vesselCatalyst, routeId, idealTemp, idealTemp, 1,
				"", (brewerName != null && brewerName.length() > 0) ? brewerName : "酒窖自然酿", 1, 1L, rand,
				hadMixed || hadMilk);

		// 若发酵前混装了多种流体，完整保留其余流体的属性/药效/危害与混合液色
		boolean isRapidDecay = "快速衰变".equals(result.autoName);
		if(hadMixed) {
			boolean pureRapidDecayMix = isRapidDecay && !hadMilk;
			if(pureRapidDecayMix) {
				for(int i = 0; i < fluids.size(); i++) {
					FluidType ft = fluids.get(i).type;
					if(ft != null && ft != Fluids.NONE && !com.makentmgreatagain.brew.BrewLegendary.isRapidDecayFluid(ft)) {
						pureRapidDecayMix = false;
						break;
					}
				}
			}
			if(!pureRapidDecayMix) {
				result.color = blendRgb(prevVatColor, result.color, 0.30F);
			}
			for(int i = 0; i < fluids.size(); i++) {
				FluidType ft = fluids.get(i).type;
				if(ft == null || ft == Fluids.NONE || ft == primary) continue;
				if(!pureRapidDecayMix) {
					applyFluidTraitsToBrew(ft, result);
				}
				String fLoc = BrewRegistry.getSafeFluidName(ft);
				if(fLoc != null && fLoc.length() > 0 && result.brewedItems.size() < 12 && !result.brewedItems.contains(fLoc)) {
					result.brewedItems.add(fLoc);
				}
			}
			if(hadMilk) {
				result.cureDebuffs = true;
				result.antiDizzy = true;
			}
			addTagUnique(result, "混液发酵");
		}

		// 材质标记（拉长流程：初酿分温和，高分靠多天暗窖陈化慢慢养出；保留伽马/石瓮等专属陈化模式）
		if(result.agingMode == BrewData.AGING_NONE) {
			result.agingMode = mapVatAgingMode(mat);
		}
		result.agingYears = Math.max(1, result.agingYears);
		if(mat == VatMaterial.WOOD) addTagUnique(result, "橡木桶酿");
		else if(mat == VatMaterial.BRICK) addTagUnique(result, "砖缸慢酿");
		else if(mat == VatMaterial.LEAD) addTagUnique(result, "铅桶净酿");
		else if(mat == VatMaterial.ICE) addTagUnique(result, "冰桶冷萃");
		else if(mat == VatMaterial.NETHERRACK) addTagUnique(result, "炽桶热酿");

		if(!isRapidDecay) {
			result.sealColor = computeSealColorByScore(result.score);
		}

		this.liquorData = result;
		this.liquidColor = result.color;
		this.state = STATE_LIQUOR;
		this.distinctLiquors = Math.max(1, fluids.size() + (hadMilk ? 1 : 0));
		this.infusedSolids = 0;
		this.ageTicks = 0;
		this.mashIngredients.clear();
		this.mixedFluids.clear();
		this.milkMb = 0;
		this.isMilkBase = false;
		this.mashGlow = false;
		clearPendingBonuses();
		worldObj.playSoundEffect(xCoord + 0.5D, yCoord + 0.6D, zCoord + 0.5D, "random.levelup", 0.45F, 1.2F);
	}

	private static ItemStack getVirtualVatCatalyst(VatMaterial mat, ItemStack[] ingArr) {
		switch(mat) {
		case BRICK:
			return new ItemStack(Blocks.brick_block, 1);
		case LEAD:
			ItemStack radSrc = findRadioactiveIngredient(ingArr);
			if(radSrc != null) return radSrc;
			return com.hbm.blocks.ModBlocks.block_lead != null
					? new ItemStack(com.hbm.blocks.ModBlocks.block_lead, 1)
					: new ItemStack(ModItems.ingot_lead, 1);
		case ICE:
			return new ItemStack(Blocks.packed_ice, 1);
		case NETHERRACK:
			if(hasClayOrBrick(ingArr)) {
				return new ItemStack(Blocks.brick_block, 1);
			}
			return new ItemStack(ModItems.ingot_copper, 1);
		default:
			return new ItemStack(Blocks.log, 1, 0);
		}
	}

	private static int chooseNaturalRoute(VatMaterial mat, FluidType primary, ItemStack[] ingArr) {
		if(mat == VatMaterial.NETHERRACK) return BrewData.ROUTE_DISTILL;
		if(mat == VatMaterial.LEAD) {
			if(primary == Fluids.HEAVYWATER || primary == Fluids.HEAVYWATER_HOT || hasNuclearIngredient(ingArr)) {
				return BrewData.ROUTE_NUCLEAR;
			}
			if(hasPharmaIngredient(ingArr)) {
				return BrewData.ROUTE_PHARMA;
			}
			return BrewData.ROUTE_NUCLEAR;
		}
		if(hasPharmaIngredient(ingArr)) {
			return BrewData.ROUTE_PHARMA;
		}
		return BrewData.ROUTE_CRAFT;
	}

	private static ItemStack findRadioactiveIngredient(ItemStack[] ingArr) {
		if(ingArr == null) return null;
		for(int i = 0; i < ingArr.length; i++) {
			ItemStack st = ingArr[i];
			if(st != null && st.getItem() != null && BrewRegistry.getCatalystRadiation(st) > 0.05F) {
				ItemStack one = st.copy();
				one.stackSize = 1;
				return one;
			}
		}
		return null;
	}

	private static boolean hasClayOrBrick(ItemStack[] ingArr) {
		if(ingArr == null) return false;
		for(int i = 0; i < ingArr.length; i++) {
			ItemStack st = ingArr[i];
			if(st == null || st.getItem() == null) continue;
			if(st.getItem() == Items.clay_ball || st.getItem() == Items.brick) return true;
		}
		return false;
	}

	private static boolean hasNuclearIngredient(ItemStack[] ingArr) {
		if(ingArr == null) return false;
		for(int i = 0; i < ingArr.length; i++) {
			ItemStack st = ingArr[i];
			if(st == null || st.getItem() == null) continue;
			Item it = st.getItem();
			if(it == ModItems.powder_cobalt || it == ModItems.powder_uranium || it == ModItems.powder_plutonium
					|| it == com.makentmgreatagain.init.ModItems.crystal_xen
					|| it == com.makentmgreatagain.init.ModItems.crystal_xen_unstable
					|| BrewRegistry.getCatalystRadiation(st) > 0.05F) {
				return true;
			}
		}
		return false;
	}

	private static boolean hasPharmaIngredient(ItemStack[] ingArr) {
		if(ingArr == null) return false;
		Item flowerItem = com.hbm.blocks.ModBlocks.plant_flower != null
				? Item.getItemFromBlock(com.hbm.blocks.ModBlocks.plant_flower) : null;
		Item tallItem = com.hbm.blocks.ModBlocks.plant_tall != null
				? Item.getItemFromBlock(com.hbm.blocks.ModBlocks.plant_tall) : null;
		Item poppyItem = Item.getItemFromBlock(Blocks.red_flower);
		Item tallGrassItem = Item.getItemFromBlock(Blocks.tallgrass);
		for(int i = 0; i < ingArr.length; i++) {
			ItemStack st = ingArr[i];
			if(st == null || st.getItem() == null) continue;
			Item it = st.getItem();
			int meta = st.getItemDamage();
			if(it == ModItems.radaway || it == ModItems.radx || it == ModItems.pill_herbal
					|| it == Items.nether_wart || it == poppyItem) {
				return true;
			}
			if(it == tallGrassItem && meta == 2) return true;
			if(flowerItem != null && it == flowerItem
					&& (meta == EnumFlowerType.FOXGLOVE.ordinal() || meta == EnumFlowerType.WEED.ordinal()
							|| meta == EnumFlowerType.CD0.ordinal() || meta == EnumFlowerType.CD1.ordinal())) {
				return true;
			}
			if(tallItem != null && it == tallItem && meta == EnumTallFlower.WEED.ordinal()) {
				return true;
			}
			if(ModItems.plant_item != null && it == ModItems.plant_item
					&& meta == EnumPlantType.MUSTARDWILLOW.ordinal()) {
				return true;
			}
		}
		return false;
	}

	private static int mapVatAgingMode(VatMaterial mat) {
		switch(mat) {
		case BRICK:      return BrewData.AGING_STONE;
		case LEAD:       return BrewData.AGING_LEAD;
		case ICE:        return BrewData.AGING_CRYO;
		case NETHERRACK: return BrewData.AGING_COPPER;
		default:         return BrewData.AGING_NATURAL;
		}
	}

	// ==================== 桶内混酿 & 泡酒（危险立刻生效，正面加成走阶段增长） ====================

	private void blendLiquorIntoVat(BrewData in, int inAmountMb) {
		BrewData base = this.liquorData;
		float wIn = (float) inAmountMb / (float) (fillMb + inAmountMb);
		float wBase = 1.0F - wIn;

		String baseName = encodeVatBottleHistory(base);
		String inName = encodeVatBottleHistory(in);
		boolean sameKind = base.getDisplayName() != null && base.getDisplayName().equals(in.getDisplayName());

		base.color = blendRgb(base.color, in.color, wIn);
		this.liquidColor = base.color;
		base.abv = Math.round((base.abv * wBase + in.abv * wIn) * 10.0F) / 10.0F;
		base.sweet = Math.round(base.sweet * wBase + in.sweet * wIn);
		base.sour = Math.round(base.sour * wBase + in.sour * wIn);
		base.bitter = Math.round(base.bitter * wBase + in.bitter * wIn);
		base.spicy = Math.round(base.spicy * wBase + in.spicy * wIn);
		base.agingYears = Math.round(base.agingYears * wBase + in.agingYears * wIn);
		base.cellarDays = Math.round(base.cellarDays * wBase + in.cellarDays * wIn);
		base.residualRad = Math.max(base.residualRad, in.residualRad * 0.85F) + Math.min(base.residualRad, in.residualRad) * 0.25F;
		base.cleanseRad = Math.min(300.0F, base.cleanseRad * wBase + in.cleanseRad * wIn);
		base.instantHeal = Math.max(base.instantHeal, in.instantHeal);
		base.restoreFood = Math.max(base.restoreFood, in.restoreFood);
		base.xpBonus = Math.max(base.xpBonus, in.xpBonus);
		base.cherenkovGlow = base.cherenkovGlow || in.cherenkovGlow;
		base.igniteBurp = base.igniteBurp || in.igniteBurp;
		base.cureDebuffs = base.cureDebuffs || in.cureDebuffs;
		base.extinguishFire = base.extinguishFire || in.extinguishFire;
		base.antiDizzy = base.antiDizzy || in.antiDizzy;
		if(base.specialTrait == BrewData.TRAIT_NONE && in.specialTrait != BrewData.TRAIT_NONE) {
			base.specialTrait = in.specialTrait;
		}

		// 危险词条 / 特殊掉落 / 临界核装药 / 衰变立即叠加生效
		base.hazRadiation = Math.max(base.hazRadiation, in.hazRadiation);
		base.hazDigamma = Math.max(base.hazDigamma, in.hazDigamma);
		base.hazHot = Math.max(base.hazHot, in.hazHot);
		base.hazBlinding = Math.max(base.hazBlinding, in.hazBlinding);
		base.hazAsbestos = Math.max(base.hazAsbestos, in.hazAsbestos);
		base.hazCoal = Math.max(base.hazCoal, in.hazCoal);
		base.hazHydro = Math.max(base.hazHydro, in.hazHydro);
		base.hazExplosive = Math.max(base.hazExplosive, in.hazExplosive);
		for(int b = 0; b < BrewData.DROP_FLAG_COUNT; b++) {
			int lv = Math.max(base.getDropLevel(b), in.getDropLevel(b));
			if(base.getDropLevel(b) > 0 && in.getDropLevel(b) > 0) lv = Math.min(BrewData.MAX_DROP_STACK, lv + 1);
			if(lv > 0) base.setDropStack(b, lv);
		}
		if(in.decayMaxTicks > 0) {
			base.decayMaxTicks = base.decayMaxTicks > 0 ? Math.min(base.decayMaxTicks, in.decayMaxTicks) : in.decayMaxTicks;
			base.decayNuclear = base.decayNuclear || in.decayNuclear;
		}
		base.nukeCoreYield = Math.min(BrewData.MAX_NUKE_YIELD, base.nukeCoreYield + in.nukeCoreYield);
		base.nukeIgniter = base.nukeIgniter || in.nukeIgniter;
		if(in.nukeType > base.nukeType) base.nukeType = in.nukeType;

		for(int i = 0; i < in.effects.size(); i++) {
			BrewEffect e = in.effects.get(i);
			mergeEffectList(base.effects, e.potionId, e.durationTicks, e.amplifier);
		}
		for(int i = 0; i < in.flavorTags.size() && base.flavorTags.size() < 5; i++) {
			addTagUnique(base, in.flavorTags.get(i));
		}
		if(!sameKind) {
			if(base.brewedItems.isEmpty() && baseName != null && baseName.length() > 0) {
				base.brewedItems.add(baseName);
			}
			if(in.brewedItems.isEmpty() && inName != null && inName.length() > 0 && base.brewedItems.size() < 24 && !base.brewedItems.contains(inName)) {
				base.brewedItems.add(inName);
			}
		}
		for(int i = 0; i < in.brewedItems.size() && base.brewedItems.size() < 24; i++) {
			String itemName = in.brewedItems.get(i);
			if(!base.brewedItems.contains(itemName)) base.brewedItems.add(itemName);
		}

		if(sameKind) {
			base.score = Math.round((base.score * wBase + in.score * wIn) * 10.0F) / 10.0F;
		} else {
			distinctLiquors++;
			base.blendDepth = Math.min(9, Math.max(base.blendDepth, in.blendDepth) + 1);
			boolean messy = distinctLiquors >= 3 || base.score < 50.0F || in.score < 50.0F
					|| base.hazRadiation > 0.1F || base.hazExplosive > 0.1F;
			if(messy) {
				base.score = Math.max(8.0F, Math.round((base.score * wBase + in.score * wIn - 8.0F) * 10.0F) / 10.0F);
				base.autoName = distinctLiquors >= 4 ? "深渊黑暗料理" : "混沌黑暗料理";
				base.customName = "";
				addTagUnique(base, "黑暗料理");
			} else {
				base.score = Math.round((base.score * wBase + in.score * wIn) * 10.0F) / 10.0F;
				base.autoName = "桶调混酿";
				base.customName = "";
				addTagUnique(base, "桶内混酿");
			}
		}

		base.sealColor = computeSealColorByScore(base.score);
		fillMb += inAmountMb;
	}

	/**
	 * 往成品酒桶里扔原料：
	 * 1) 爆炸/辐射/核燃料/起爆器/掉落危险/衰变/负面药效/染色 立即生效；
	 * 2) 评分提升、酒精度增长、正面药效、净辐与经验加成 进入待释放池，必须经过后续陈化阶段才逐步兑现！
	 */
	private void infuseSolidIntoLiquor(ItemStack stack) {
		BrewRegistry.init();
		BrewData d = this.liquorData;
		String dispName = BrewRegistry.getSafeItemName(stack);
		if(dispName != null && dispName.length() > 0 && d.brewedItems.size() < 12 && !d.brewedItems.contains(dispName)) {
			d.brewedItems.add(dispName);
		}

		// 1) 立即生效：所有 HBM 爆炸、辐射、自燃、遇水、掉落物危险、核核心/引信、衰变
		boolean anyDanger = BrewEngine.applyImmediateSolidHazards(stack, d);

		IngredientProfile ip = BrewRegistry.resolveIngredient(stack);
		if(ip != null) {
			d.color = blendRgb(d.color, ip.color, 0.16F);
			this.liquidColor = d.color;
			d.sweet = clamp100(d.sweet + Math.round(ip.sweet * 0.25F));
			d.sour = clamp100(d.sour + Math.round(ip.sour * 0.25F));
			d.bitter = clamp100(d.bitter + Math.round(ip.bitter * 0.25F));
			d.spicy = clamp100(d.spicy + Math.round(ip.spicy * 0.25F));

			// 立即生效的负面/危险属性
			if(ip.radAdd > 0.0F) {
				d.residualRad = Math.max(0.0F, d.residualRad + ip.radAdd * 0.6F);
				anyDanger = true;
			}
			if(ip.cherenkov) d.cherenkovGlow = true;
			if(ip.igniteBurp) d.igniteBurp = true;

			if(ip.potionId >= 0 && ip.potionId < Potion.potionTypes.length) {
				Potion p = Potion.potionTypes[ip.potionId];
				if(p != null) {
					if(com.hbm.potion.HbmPotion.getIsBadEffect(p)) {
						// 负面效果立即生效
						mergeEffectList(d.effects, ip.potionId, Math.max(200, ip.potionDur), ip.potionAmp);
					} else {
						// 正面药效挂入待释放池，必须经过陈化阶段才会逐个解锁
						mergeEffectList(pendingEffects, ip.potionId, Math.max(200, Math.round(ip.potionDur * 0.85F)), ip.potionAmp);
					}
				}
			}

			boolean badItem = anyDanger || ip.category == BrewRegistry.CAT_TOXIC
					|| ip.category == BrewRegistry.CAT_INDUSTRIAL || ip.harmonyDelta < -4.0F;
			if(badItem) {
				d.score = Math.max(5.0F, Math.round((d.score - 8.0F) * 10.0F) / 10.0F);
				d.blendDepth = Math.min(9, Math.max(1, d.blendDepth + 1));
				d.autoName = "桶泡黑暗料理";
				d.customName = "";
				addTagUnique(d, "黑暗料理");
			} else {
				// 正面属性全部进入待释放池（总池有软上限，避免无脑塞满瞬间爆表）
				float scorePot = Math.max(0.0F, Math.min(2.5F, ip.harmonyDelta * 0.22F));
				pendingScore = Math.min(12.0F, pendingScore + scorePot);
				if(ip.abvDelta > 0.0F) {
					pendingAbv = Math.min(12.0F, pendingAbv + ip.abvDelta * 0.25F);
				}
				if(ip.cleanseRad > 0.0F) {
					pendingCleanse = Math.min(80.0F, pendingCleanse + ip.cleanseRad * 0.4F);
				}
				if(ip.xpBonus > 0) {
					pendingXp = Math.min(120, pendingXp + Math.round(ip.xpBonus * 0.4F));
				}
			}
		}

		d.sealColor = computeSealColorByScore(d.score);
	}

	// ==================== 桶内每日陈化阶段结算（正面加成在此逐步释放） ====================

	private void advanceOneVatAgingDay(VatMaterial mat) {
		BrewData d = this.liquorData;
		if(d == null) return;
		d.cellarDays++;
		d.agingYears++;

		// 1. 桶材质基础陈化增长（适配 2~6 天紧凑陈化周期，6 天即可养出顶级陈酿）
		float scoreGain = 0.0F;
		switch(mat) {
		case WOOD:
			scoreGain = d.score < 92.0F ? 1.80F : 0.80F;
			d.sweet = clamp100(d.sweet + 3);
			break;
		case BRICK:
			scoreGain = d.score < 96.0F ? 2.20F : 1.00F;
			break;
		case LEAD:
			scoreGain = d.score < 92.0F ? 1.60F : 0.70F;
			if(d.residualRad > 0.0F) {
				d.residualRad = Math.max(0.0F, d.residualRad - 8.0F);
				d.cleanseRad = Math.min(250.0F, d.cleanseRad + 4.0F);
			}
			if(d.hazRadiation > 0.0F) {
				d.hazRadiation = Math.max(0.0F, d.hazRadiation * 0.72F);
			}
			break;
		case ICE:
			scoreGain = d.score < 94.0F ? 1.80F : 0.80F;
			d.abv = Math.min(72.0F, Math.round((d.abv + 1.4F) * 10.0F) / 10.0F);
			d.antiDizzy = true;
			if(d.cellarDays >= 2) d.cellarFlags |= BrewData.CELLAR_BIT_SPARKLING;
			break;
		case NETHERRACK:
			scoreGain = d.score < 90.0F ? 1.50F : 0.60F;
			d.abv = Math.min(96.0F, Math.round((d.abv + 2.0F) * 10.0F) / 10.0F);
			d.spicy = clamp100(d.spicy + 5);
			break;
		}

		// 2. 分阶段释放泡入原料的正面加成池（约 2~3 天完全释放）
		if(pendingScore > 0.05F) {
			float release = Math.min(pendingScore, Math.max(2.0F, pendingScore * 0.55F));
			scoreGain += release;
			pendingScore = Math.max(0.0F, pendingScore - release);
		}
		if(pendingAbv > 0.05F) {
			float abvRel = Math.min(pendingAbv, Math.max(1.5F, pendingAbv * 0.55F));
			d.abv = Math.min(98.0F, Math.round((d.abv + abvRel) * 10.0F) / 10.0F);
			pendingAbv = Math.max(0.0F, pendingAbv - abvRel);
		}
		if(pendingCleanse > 0.1F) {
			float cRel = Math.min(pendingCleanse, Math.max(10.0F, pendingCleanse * 0.55F));
			d.cleanseRad = Math.min(300.0F, d.cleanseRad + cRel);
			pendingCleanse = Math.max(0.0F, pendingCleanse - cRel);
		}
		if(pendingXp > 0) {
			int xRel = Math.min(pendingXp, Math.max(6, (pendingXp + 1) / 2));
			d.xpBonus = Math.min(500, d.xpBonus + xRel);
			pendingXp -= xRel;
		}
		for(int unlockCount = 0; unlockCount < 2 && !pendingEffects.isEmpty(); unlockCount++) {
			BrewEffect unlocked = pendingEffects.remove(0);
			mergeEffectList(d.effects, unlocked.potionId, unlocked.durationTicks, unlocked.amplifier);
			addTagUnique(d, "桶泡风味");
		}

		d.score = Math.min(100.0F, Math.round((d.score + scoreGain) * 10.0F) / 10.0F);
		// 节点质变压缩至 2 / 4 / 6 天
		if(d.cellarDays == 2) {
			d.cellarFlags |= BrewData.CELLAR_BIT_MILESTONE_7;
			extendPositiveEffects(d, 1.15F);
		} else if(d.cellarDays == 4) {
			d.cellarFlags |= BrewData.CELLAR_BIT_MILESTONE_15;
			d.cureDebuffs = true;
			extendPositiveEffects(d, 1.10F);
		} else if(d.cellarDays == 6) {
			d.cellarFlags |= BrewData.CELLAR_BIT_MILESTONE_30;
			d.xpBonus = Math.min(500, d.xpBonus + 40);
		}
		// 同步酒桶周边环境陈化（2~6 天内解锁 12 种隐藏地窖特质、天然起泡与随机陈年异变）
		BrewCellar.applyVatEnvironmentDay(d, worldObj, xCoord, yCoord, zCoord,
				mat == VatMaterial.ICE, mat == VatMaterial.BRICK, worldObj.rand);
		this.liquidColor = d.color;
		d.sealColor = computeSealColorByScore(d.score);
	}

	private static void extendPositiveEffects(BrewData d, float mult) {
		for(int i = 0; i < d.effects.size(); i++) {
			BrewEffect e = d.effects.get(i);
			if(e.potionId >= 0 && e.potionId < Potion.potionTypes.length) {
				Potion p = Potion.potionTypes[e.potionId];
				if(p != null && !com.hbm.potion.HbmPotion.getIsBadEffect(p) && !p.isInstant()) {
					d.effects.set(i, new BrewEffect(e.potionId, Math.min(20 * 1200, Math.round(e.durationTicks * mult)), e.amplifier));
				}
			}
		}
	}

	private static String encodeVatBottleHistory(BrewData d) {
		if(d == null) return "";
		if(d.customName != null && d.customName.trim().length() > 0) {
			return d.customName.trim();
		}
		if(d.autoName != null && d.autoName.trim().length() > 0
				&& !cpw.mods.fml.common.FMLCommonHandler.instance().getEffectiveSide().isClient()) {
			return "「@auto:" + d.autoName.trim() + "」";
		}
		return d.getDisplayName();
	}

	private static void mergeEffectList(List<BrewEffect> list, int potionId, int dur, int amp) {
		if(potionId < 0 || potionId >= Potion.potionTypes.length || Potion.potionTypes[potionId] == null) return;
		for(int i = 0; i < list.size(); i++) {
			BrewEffect e = list.get(i);
			if(e.potionId == potionId) {
				list.set(i, new BrewEffect(potionId, Math.min(20 * 1200, Math.max(e.durationTicks, dur)), Math.max(e.amplifier, amp)));
				return;
			}
		}
		if(list.size() < 8) {
			list.add(new BrewEffect(potionId, dur, amp));
		}
	}

	private static void addTagUnique(BrewData d, String tag) {
		if(tag == null || tag.length() == 0) return;
		if(!d.flavorTags.contains(tag)) {
			d.flavorTags.add(tag);
		}
	}

	private static int computeSealColorByScore(float score) {
		if(score >= 92.0F) return 0xFFD24D;
		if(score >= 82.0F) return 0xE6B84C;
		if(score >= 70.0F) return 0x55CCAA;
		if(score >= 55.0F) return 0xA8B8C8;
		return 0x7A746C;
	}

	private static int clamp100(int v) {
		return Math.max(0, Math.min(100, v));
	}

	public static int blendRgb(int c1, int c2, float t) {
		float a = Math.max(0.0F, Math.min(1.0F, t));
		float b = 1.0F - a;
		int r = Math.min(255, Math.max(0, Math.round(((c1 >> 16) & 0xFF) * b + ((c2 >> 16) & 0xFF) * a)));
		int g = Math.min(255, Math.max(0, Math.round(((c1 >> 8) & 0xFF) * b + ((c2 >> 8) & 0xFF) * a)));
		int bl = Math.min(255, Math.max(0, Math.round((c1 & 0xFF) * b + (c2 & 0xFF) * a)));
		return (r << 16) | (g << 8) | bl;
	}

	// ==================== 严格服务端->客户端同步与 NBT ====================

	public void sync() {
		markDirty();
		if(worldObj != null && !worldObj.isRemote) {
			worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
		}
	}

	@Override
	public Packet getDescriptionPacket() {
		NBTTagCompound tag = new NBTTagCompound();
		writeToNBT(tag);
		return new S35PacketUpdateTileEntity(xCoord, yCoord, zCoord, 0, tag);
	}

	@Override
	public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity pkt) {
		readFromNBT(pkt.func_148857_g());
		if(worldObj != null) {
			worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
		}
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		this.state = nbt.getByte("vatState");
		this.fillMb = Math.max(0, Math.min(MAX_CAPACITY, nbt.getInteger("fillMb")));
		this.liquidColor = nbt.hasKey("liqCol") ? nbt.getInteger("liqCol") : 0xD99A3B;
		this.mashFluid = Fluids.fromID(nbt.getInteger("mashFluid"));
		this.isMilkBase = nbt.getBoolean("milkBase");
		this.milkMb = nbt.hasKey("milkMb") ? Math.max(0, nbt.getInteger("milkMb"))
				: (this.isMilkBase && this.fillMb > 0 ? this.fillMb : 0);
		this.mashGlow = nbt.getBoolean("mashGlow");
		this.mixedFluids.clear();
		if(nbt.hasKey("mixFluids", Constants.NBT.TAG_LIST)) {
			NBTTagList flist = nbt.getTagList("mixFluids", Constants.NBT.TAG_COMPOUND);
			for(int i = 0; i < flist.tagCount(); i++) {
				NBTTagCompound ft = flist.getCompoundTagAt(i);
				FluidType f = Fluids.fromID(ft.getInteger("id"));
				int mb = Math.max(1, ft.getInteger("mb"));
				if(f != null && f != Fluids.NONE) {
					this.mixedFluids.add(new FluidMixEntry(f, mb));
				}
			}
		} else if((this.state == STATE_FLUID || this.state == STATE_FERMENTING)
				&& this.fillMb > 0 && !this.isMilkBase && this.mashFluid != null && this.mashFluid != Fluids.NONE) {
			// 兼容旧存档单流体桶数据
			this.mixedFluids.add(new FluidMixEntry(this.mashFluid, this.fillMb));
		}
		this.mashIngredients.clear();
		if(nbt.hasKey("mashIngs", Constants.NBT.TAG_LIST)) {
			NBTTagList list = nbt.getTagList("mashIngs", Constants.NBT.TAG_COMPOUND);
			for(int i = 0; i < list.tagCount(); i++) {
				ItemStack st = ItemStack.loadItemStackFromNBT(list.getCompoundTagAt(i));
				if(st != null) mashIngredients.add(st);
			}
		}
		this.brewerName = nbt.getString("brewerName");
		this.fermentTicks = nbt.getInteger("fermTicks");
		this.liquorData = nbt.hasKey("liquor", Constants.NBT.TAG_COMPOUND)
				? BrewData.readFromNBT(nbt.getCompoundTag("liquor")) : null;
		this.distinctLiquors = nbt.getInteger("distinctLiq");
		this.infusedSolids = nbt.getInteger("infusedSol");
		this.ageTicks = nbt.getInteger("ageTicks");
		this.pendingScore = nbt.getFloat("pendScore");
		this.pendingAbv = nbt.getFloat("pendAbv");
		this.pendingCleanse = nbt.getFloat("pendCleanse");
		this.pendingXp = nbt.getInteger("pendXp");
		this.pendingEffects.clear();
		if(nbt.hasKey("pendEffs", Constants.NBT.TAG_LIST)) {
			NBTTagList elist = nbt.getTagList("pendEffs", Constants.NBT.TAG_COMPOUND);
			for(int i = 0; i < elist.tagCount(); i++) {
				NBTTagCompound et = elist.getCompoundTagAt(i);
				pendingEffects.add(new BrewEffect(et.getInteger("id"), et.getInteger("dur"), et.getByte("amp")));
			}
		}
		this.sealed = nbt.getBoolean("sealed");
		this.ownerUUID = nbt.getString("ownerUUID");
		this.ownerName = nbt.getString("ownerName");
		this.locked = nbt.getBoolean("locked");
		this.meltHeatCounter = nbt.getInteger("meltHeat");
		if(this.fillMb <= 0) {
			this.state = STATE_EMPTY;
			this.liquorData = null;
		}
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		nbt.setByte("vatState", (byte) state);
		nbt.setInteger("fillMb", fillMb);
		nbt.setInteger("liqCol", liquidColor);
		nbt.setInteger("mashFluid", mashFluid != null ? mashFluid.getID() : Fluids.NONE.getID());
		nbt.setBoolean("milkBase", isMilkBase);
		nbt.setInteger("milkMb", milkMb);
		nbt.setBoolean("mashGlow", mashGlow);
		NBTTagList flist = new NBTTagList();
		for(int i = 0; i < mixedFluids.size(); i++) {
			FluidMixEntry e = mixedFluids.get(i);
			if(e.type != null && e.type != Fluids.NONE && e.mb > 0) {
				NBTTagCompound ft = new NBTTagCompound();
				ft.setInteger("id", e.type.getID());
				ft.setInteger("mb", e.mb);
				flist.appendTag(ft);
			}
		}
		nbt.setTag("mixFluids", flist);
		NBTTagList list = new NBTTagList();
		for(int i = 0; i < mashIngredients.size(); i++) {
			NBTTagCompound it = new NBTTagCompound();
			mashIngredients.get(i).writeToNBT(it);
			list.appendTag(it);
		}
		nbt.setTag("mashIngs", list);
		nbt.setString("brewerName", brewerName != null ? brewerName : "");
		nbt.setInteger("fermTicks", fermentTicks);
		if(liquorData != null) nbt.setTag("liquor", liquorData.writeToNBT());
		nbt.setInteger("distinctLiq", distinctLiquors);
		nbt.setInteger("infusedSol", infusedSolids);
		nbt.setInteger("ageTicks", ageTicks);
		nbt.setFloat("pendScore", pendingScore);
		nbt.setFloat("pendAbv", pendingAbv);
		nbt.setFloat("pendCleanse", pendingCleanse);
		nbt.setInteger("pendXp", pendingXp);
		NBTTagList elist = new NBTTagList();
		for(int i = 0; i < pendingEffects.size(); i++) {
			BrewEffect e = pendingEffects.get(i);
			NBTTagCompound et = new NBTTagCompound();
			et.setInteger("id", e.potionId);
			et.setInteger("dur", e.durationTicks);
			et.setByte("amp", (byte) e.amplifier);
			elist.appendTag(et);
		}
		nbt.setTag("pendEffs", elist);
		nbt.setBoolean("sealed", sealed);
		nbt.setString("ownerUUID", ownerUUID != null ? ownerUUID : "");
		nbt.setString("ownerName", ownerName != null ? ownerName : "");
		nbt.setBoolean("locked", locked);
		nbt.setInteger("meltHeat", meltHeatCounter);
	}
}
