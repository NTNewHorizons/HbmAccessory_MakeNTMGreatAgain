package com.makentmgreatagain.blocks;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import com.hbm.blocks.ILookOverlay;
import com.hbm.blocks.ITooltipProvider;
import com.hbm.inventory.FluidContainerRegistry;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.ModItems;
import com.hbm.util.BobMathUtil;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.brew.BrewData;
import com.makentmgreatagain.client.BrewTooltipHelper;
import com.makentmgreatagain.items.ItemIndustrialBottle;
import com.makentmgreatagain.tileentity.TileEntityBrewVat;
import com.makentmgreatagain.tileentity.TileEntityBrewVat.FluidMixEntry;

import api.hbm.fluidmk2.IFillableItem;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.util.StatCollector;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent.Pre;

/**
 * 敞口酿酒大桶/大缸方块（木/砖/铅/冰/地狱岩 5 种材质，容量统一 8000 mB = 8 瓶）：
 * <ul>
 *   <li>严禁接管道与任何自动化，仅支持玩家手动倒液/取液/投料/舀酒；</li>
 *   <li>支持存取任意 HBM 流体（单容器容量 > 8000 mB 禁止倒入，防止桶装大罐溢出）；</li>
 *   <li>所有物品消耗与发放严格在服务端先验后扣再发并立即同步背包，杜绝联机刷物品。</li>
 * </ul>
 */
public class BlockBrewVat extends BlockContainer implements ILookOverlay, ITooltipProvider {

	public enum VatMaterial {
		WOOD("wood", Material.wood, soundTypeWood, 2.2F, 6.0F, 0x7A5432),
		BRICK("brick", Material.rock, soundTypeStone, 3.0F, 10.0F, 0x9C4E3B),
		LEAD("lead", Material.iron, soundTypeMetal, 4.5F, 18.0F, 0x4E5363),
		ICE("ice", Material.ice, soundTypeGlass, 1.8F, 4.0F, 0x8AD8FF),
		NETHERRACK("netherrack", Material.rock, soundTypeStone, 3.0F, 12.0F, 0x783232);

		public final String id;
		public final Material mcMaterial;
		public final SoundType soundType;
		public final float hardness;
		public final float resistance;
		public final int hudColor;

		VatMaterial(String id, Material mcMaterial, SoundType soundType, float hardness, float resistance, int hudColor) {
			this.id = id;
			this.mcMaterial = mcMaterial;
			this.soundType = soundType;
			this.hardness = hardness;
			this.resistance = resistance;
			this.hudColor = hudColor;
		}
	}

	public final VatMaterial vatMaterial;

	public BlockBrewVat(VatMaterial mat) {
		super(mat.mcMaterial);
		this.vatMaterial = mat;
		setHardness(mat.hardness);
		setResistance(mat.resistance);
		setStepSound(mat.soundType);
		setCreativeTab(ModCreativeTabs.TAB_BREW);
		setBlockBounds(0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F);
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		return new TileEntityBrewVat();
	}

	@Override
	public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
		super.onBlockPlacedBy(world, x, y, z, placer, stack);
		if(world == null || world.isRemote || !(placer instanceof EntityPlayer)) return;
		TileEntity t = world.getTileEntity(x, y, z);
		if(t instanceof TileEntityBrewVat) {
			TileEntityBrewVat vat = (TileEntityBrewVat) t;
			vat.bindOwner((EntityPlayer) placer);
			vat.sync();
		}
	}

	@Override
	public int getRenderType() {
		return -1;
	}

	@Override
	public boolean isOpaqueCube() {
		return false;
	}

	@Override
	public boolean renderAsNormalBlock() {
		return false;
	}

	@Override
	public int getLightValue(IBlockAccess world, int x, int y, int z) {
		if(vatMaterial == VatMaterial.NETHERRACK) return 4;
		TileEntity t = world.getTileEntity(x, y, z);
		if(t instanceof TileEntityBrewVat) {
			TileEntityBrewVat vat = (TileEntityBrewVat) t;
			if(vat.fillMb > 0 && ((vat.liquorData != null && vat.liquorData.cherenkovGlow) || vat.mashGlow)) return 6;
		}
		return 0;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		// 直接复用 MC 原版与 HBM 原生方块贴图
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int meta) {
		return getNativeMaterialIcon(vatMaterial, side);
	}

	@SideOnly(Side.CLIENT)
	public static IIcon getNativeMaterialIcon(VatMaterial mat, int side) {
		switch(mat) {
		case BRICK:      return Blocks.brick_block.getIcon(side, 0);
		case LEAD:       return com.hbm.blocks.ModBlocks.block_lead.getIcon(side, 0);
		case ICE:        return Blocks.ice.getIcon(side, 0);
		case NETHERRACK: return Blocks.netherrack.getIcon(side, 0);
		default:         return Blocks.planks.getIcon(side, 0);
		}
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player,
			int side, float hitX, float hitY, float hitZ) {
		if(world.isRemote) return true;
		if(player == null) return false;
		TileEntity t = world.getTileEntity(x, y, z);
		if(!(t instanceof TileEntityBrewVat)) return false;
		TileEntityBrewVat te = (TileEntityBrewVat) t;

		// Shift 右键：主人锁定 / 解锁酒桶；旧存档无主酒桶由当前玩家认领
		if(player.isSneaking()) {
			if(!te.hasOwner()) {
				te.bindOwner(player);
			}
			if(!te.isOwner(player)) {
				te.notifyOwned(player);
				return true;
			}
			te.locked = !te.locked;
			te.sync();
			return true;
		}

		// 解锁状态下其他玩家仍可正常使用；锁定后非主人的一切交互都拒绝
		if(te.locked && te.hasOwner() && !te.isOwner(player)) {
			te.notifyOwned(player);
			return true;
		}

		ItemStack held = player.getCurrentEquippedItem();

		// 空手右键：盖上 / 掀开桶盖（绝不清空酒液）
		if(held == null || held.stackSize <= 0) {
			te.sealed = !te.sealed;
			te.sync();
			world.playSoundEffect(x + 0.5D, y + 0.85D, z + 0.5D,
					vatMaterial.soundType.getStepResourcePath(), 0.7F, te.sealed ? 0.85F : 1.15F);
			return true;
		}

		// 已封盖时阻挡一切倒液/投料/舀酒操作，需先空手右键掀盖
		if(te.sealed) {
			return false;
		}

		// 1. 手持空酒瓶 → 可舀出桶内任意液体 1000 mB（含未发酵原浆与 HBM 流体，先校验再扣空瓶再发瓶，严防刷物品）
		if(held.getItem() instanceof ItemIndustrialBottle && !ItemIndustrialBottle.isFilled(held)) {
			if(te.canScoopBottle()) {
				if(!player.capabilities.isCreativeMode) {
					held.stackSize--;
					if(held.stackSize <= 0) player.destroyCurrentEquippedItem();
				}
				ItemStack scooped = te.scoopBottle(player.getCommandSenderName());
				if(scooped != null) {
					giveItem(world, player, x, y, z, scooped);
					world.playSoundEffect(x + 0.5D, y + 0.6D, z + 0.5D, "game.neutral.swim", 0.7F, 1.15F);
					return true;
				}
			}
			return false;
		}

		// 2. 手持成品酒瓶 → 倒入 1000 mB（同款合并，不同款混色黑暗料理）
		if(ItemIndustrialBottle.isFilled(held)) {
			BrewData bd = BrewData.fromStack(held);
			if(bd != null && te.fillMb + TileEntityBrewVat.BOTTLE_MB <= TileEntityBrewVat.MAX_CAPACITY) {
				if(te.pourFilledBottle(bd, player.getCommandSenderName())) {
					if(!player.capabilities.isCreativeMode) {
						held.stackSize--;
						if(held.stackSize <= 0) player.destroyCurrentEquippedItem();
						giveItem(world, player, x, y, z, ItemIndustrialBottle.createEmpty(1));
					}
					syncPlayerInv(player);
					world.playSoundEffect(x + 0.5D, y + 0.6D, z + 0.5D, "game.neutral.swim.splash", 0.65F, 1.05F);
					return true;
				}
			}
			return false;
		}

		// 2B. 手持原版牛奶桶 → 直接倒入 1000 mB 牛奶（空桶/流体桶/发酵桶/成品酒桶均支持，并返还空铁桶）
		if(held.getItem() == net.minecraft.init.Items.milk_bucket) {
			if(te.fillMb + TileEntityBrewVat.BOTTLE_MB <= TileEntityBrewVat.MAX_CAPACITY
					&& te.pourMilkBucket(player.getCommandSenderName())) {
				if(!player.capabilities.isCreativeMode) {
					held.stackSize--;
					if(held.stackSize <= 0) player.destroyCurrentEquippedItem();
					giveItem(world, player, x, y, z, new ItemStack(net.minecraft.init.Items.bucket, 1));
				}
				syncPlayerInv(player);
				world.playSoundEffect(x + 0.5D, y + 0.6D, z + 0.5D, "game.neutral.swim.splash", 0.65F, 1.05F);
				return true;
			}
			return false;
		}

		// 3. 手持任意 HBM 流体容器（仅限容器容量 <= 8000 mB！）→ 倒入或从纯流体桶取回
		if(tryHandleHbmFluidContainer(world, x, y, z, player, held, te)) {
			return true;
		}

		// 4. 手持其他固体原料（含牛奶桶）→ 右键投入 1 个进敞口大桶（牛奶桶返还空铁桶，杜绝吞桶或刷物品）
		if(te.fillMb > 0 && TileEntityBrewVat.canAcceptSolidIngredient(held)) {
			boolean isMilkBucket = held.getItem() == net.minecraft.init.Items.milk_bucket;
			ItemStack single = held.copy();
			single.stackSize = 1;
			if(te.addSolidIngredient(single, player.getCommandSenderName())) {
				if(!player.capabilities.isCreativeMode) {
					held.stackSize--;
					if(held.stackSize <= 0) player.destroyCurrentEquippedItem();
					if(isMilkBucket) {
						giveItem(world, player, x, y, z, new ItemStack(net.minecraft.init.Items.bucket, 1));
					}
				}
				syncPlayerInv(player);
				world.playSoundEffect(x + 0.5D, y + 0.7D, z + 0.5D, "game.neutral.swim.splash", 0.55F, 1.2F);
				return true;
			}
		}

		return false;
	}

	private static boolean tryHandleHbmFluidContainer(World world, int x, int y, int z,
			EntityPlayer player, ItemStack held, TileEntityBrewVat te) {
		// 严格禁止无限流体桶等超容量容器
		if(held.getItem() == ModItems.fluid_barrel_infinite) return false;

		// 3a. HBM FluidContainerRegistry 满容器倒入（若该容器类型的容量 > 8000 mB 则直接拒绝！）
		FluidType ft = FluidContainerRegistry.getFluidType(held);
		if(ft != null && ft != Fluids.NONE) {
			int content = FluidContainerRegistry.getFluidContent(held, ft);
			if(content <= 0 || content > TileEntityBrewVat.MAX_CAPACITY) {
				return false;
			}
			if(te.fillMb + content <= TileEntityBrewVat.MAX_CAPACITY
					&& te.pourHbmFluid(ft, content, player.getCommandSenderName())) {
				if(!player.capabilities.isCreativeMode) {
					ItemStack empty = FluidContainerRegistry.getEmptyContainer(held);
					held.stackSize--;
					if(held.stackSize <= 0) player.destroyCurrentEquippedItem();
					if(empty != null) {
						giveItem(world, player, x, y, z, empty);
					}
				}
				syncPlayerInv(player);
				world.playSoundEffect(x + 0.5D, y + 0.6D, z + 0.5D, "game.neutral.swim.splash", 0.65F, 1.0F);
				return true;
			}
			return false;
		}

		// 3b. HBM FluidContainerRegistry 空容器从单一纯流体态 (STATE_FLUID) 舀回流体（混装后仅可空瓶舀出，防转化刷流体）
		if(te.isSinglePureFluid() && te.fillMb > 0) {
			ItemStack full = FluidContainerRegistry.getFullContainer(held, te.mashFluid);
			if(full != null) {
				int content = FluidContainerRegistry.getFluidContent(full, te.mashFluid);
				if(content > 0 && content <= TileEntityBrewVat.MAX_CAPACITY && content <= te.fillMb) {
					if(te.drainHbmFluid(content)) {
						if(!player.capabilities.isCreativeMode) {
							held.stackSize--;
							if(held.stackSize <= 0) player.destroyCurrentEquippedItem();
							giveItem(world, player, x, y, z, full);
						}
						syncPlayerInv(player);
						world.playSoundEffect(x + 0.5D, y + 0.6D, z + 0.5D, "game.neutral.swim", 0.65F, 1.1F);
						return true;
					}
				}
				return false;
			}
		}

		// 3c. IFillableItem 容器（如化学喷射器、吸液管等，单罐容量 <= 8000 mB）：先校验酒桶能否接收，再按容器实际转出量入账
		if(held.getItem() instanceof IFillableItem) {
			IFillableItem fillable = (IFillableItem) held.getItem();
			FluidType f2 = fillable.getFirstFluidType(held);
			int fill = fillable.getFill(held);
			if(f2 != null && f2 != Fluids.NONE && fillable.providesFluid(f2, held)
					&& fill > 0 && fill <= TileEntityBrewVat.MAX_CAPACITY) {
				int maxTake = Math.min(TileEntityBrewVat.BOTTLE_MB, Math.min(fill, TileEntityBrewVat.MAX_CAPACITY - te.fillMb));
				if(maxTake > 0 && te.canPourHbmFluid(f2, maxTake)) {
					boolean creative = player != null && player.capabilities.isCreativeMode;
					ItemStack drainTarget = creative ? held.copy() : held;
					int beforeFill = fillable.getFill(drainTarget);
					int drained = fillable.tryEmpty(f2, maxTake, drainTarget);
					int afterFill = fillable.getFill(drainTarget);
					int actual = Math.min(drained, maxTake);
					if(beforeFill >= afterFill) {
						actual = Math.min(actual, beforeFill - afterFill);
					}
					if(actual > 0 && te.pourHbmFluid(f2, actual, player != null ? player.getCommandSenderName() : "")) {
						if(player != null) syncPlayerInv(player);
						if(world != null) {
							world.playSoundEffect(x + 0.5D, y + 0.6D, z + 0.5D, "game.neutral.swim.splash", 0.65F, 1.0F);
						}
						return true;
					}
				}
			}
		}
		return false;
	}

	private static void giveItem(World world, EntityPlayer player, int x, int y, int z, ItemStack stack) {
		if(stack == null || stack.stackSize <= 0) return;
		if(!player.inventory.addItemStackToInventory(stack)) {
			world.spawnEntityInWorld(new EntityItem(world, x + 0.5D, y + 0.85D, z + 0.5D, stack));
		}
		syncPlayerInv(player);
	}

	private static void syncPlayerInv(EntityPlayer player) {
		player.inventory.markDirty();
		player.inventoryContainer.detectAndSendChanges();
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void randomDisplayTick(World world, int x, int y, int z, Random rand) {
		TileEntity t = world.getTileEntity(x, y, z);
		if(!(t instanceof TileEntityBrewVat)) return;
		TileEntityBrewVat te = (TileEntityBrewVat) t;

		double px = x + 0.25D + rand.nextDouble() * 0.5D;
		double py = y + 0.22D + 0.62D * (te.fillMb / (double) TileEntityBrewVat.MAX_CAPACITY);
		double pz = z + 0.25D + rand.nextDouble() * 0.5D;

		if(vatMaterial == VatMaterial.ICE && te.meltHeatCounter > 0) {
			world.spawnParticle("dripWater", px, y + 0.5D, pz, 0.0D, -0.02D, 0.0D);
		}
		if(te.fillMb <= 0) return;

		if(te.state == TileEntityBrewVat.STATE_FERMENTING && !te.sealed) {
			world.spawnParticle("bubble", px, py + 0.04D, pz, 0.0D, 0.05D, 0.0D);
		} else if(vatMaterial == VatMaterial.NETHERRACK && rand.nextInt(2) == 0) {
			world.spawnParticle("flame", px, py + 0.05D, pz, 0.0D, 0.02D, 0.0D);
		} else if(vatMaterial == VatMaterial.ICE && rand.nextInt(4) == 0) {
			world.spawnParticle("snowshovel", px, py + 0.05D, pz, 0.0D, 0.01D, 0.0D);
		} else if(te.liquorData != null && te.liquorData.cherenkovGlow && rand.nextInt(3) == 0) {
			world.spawnParticle("magicCrit", px, py + 0.06D, pz, 0.0D, 0.03D, 0.0D);
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void printHook(Pre event, World world, int x, int y, int z) {
		Minecraft mc = Minecraft.getMinecraft();
		if(mc.thePlayer == null) return;
		TileEntity t = world.getTileEntity(x, y, z);
		if(!(t instanceof TileEntityBrewVat)) return;
		TileEntityBrewVat te = (TileEntityBrewVat) t;

		boolean shift = mc.thePlayer.isSneaking()
				|| Keyboard.isKeyDown(Keyboard.KEY_LSHIFT)
				|| Keyboard.isKeyDown(Keyboard.KEY_RSHIFT);

		ScaledResolution res = event.resolution;
		int maxWidthPx = Math.min(200, Math.max(120, res.getScaledWidth() / 2 - 18));

		List<String> lines = new ArrayList<String>();
		int bottles = te.fillMb / TileEntityBrewVat.BOTTLE_MB;
		lines.add(EnumChatFormatting.AQUA + I18nUtil.resolveKey("mnga.vat.hud.volume",
				te.fillMb, TileEntityBrewVat.MAX_CAPACITY, bottles, TileEntityBrewVat.MAX_CAPACITY / TileEntityBrewVat.BOTTLE_MB));
		if(te.hasOwner()) {
			lines.add(EnumChatFormatting.GRAY + I18nUtil.resolveKey("mnga.vat.hud.owner", te.ownerName));
		}
		if(te.locked) {
			lines.add(EnumChatFormatting.RED + I18nUtil.resolveKey("mnga.vat.hud.locked"));
		}

		if(vatMaterial == VatMaterial.ICE) {
			if(te.meltHeatCounter > 0 || te.isIceVatMelting()) {
				EnumChatFormatting blinkCol = BobMathUtil.getBlink() ? EnumChatFormatting.RED : EnumChatFormatting.GOLD;
				lines.add(blinkCol + I18nUtil.resolveKey("mnga.vat.hud.ice_melting", te.meltHeatCounter));
			} else {
				lines.add(EnumChatFormatting.AQUA + I18nUtil.resolveKey("mnga.vat.hud.ice_ok"));
			}
		}

		if(!te.sealed && (te.state == TileEntityBrewVat.STATE_FERMENTING
				|| te.state == TileEntityBrewVat.STATE_FLUID
				|| te.state == TileEntityBrewVat.STATE_LIQUOR)) {
			lines.add(EnumChatFormatting.YELLOW + I18nUtil.resolveKey("mnga.vat.hud.unsealed"));
		}

		if(te.state == TileEntityBrewVat.STATE_EMPTY) {
			lines.add(EnumChatFormatting.GRAY + I18nUtil.resolveKey("mnga.vat.hud.empty"));
		} else if(te.state == TileEntityBrewVat.STATE_FLUID || te.state == TileEntityBrewVat.STATE_FERMENTING) {
			String fName = te.getFluidSummaryName();
			if(te.sealed) {
				int pct = Math.min(99, Math.max(0, te.fermentTicks * 100 / TileEntityBrewVat.TICKS_PER_GAME_DAY));
				int solidDispCount = countDisplaySolids(te);
				lines.add(EnumChatFormatting.GREEN + I18nUtil.resolveKey("mnga.vat.hud.fermenting",
						fName, solidDispCount, pct));
			} else if(te.state == TileEntityBrewVat.STATE_FLUID) {
				EnumChatFormatting col = te.isMixedFluid() ? EnumChatFormatting.LIGHT_PURPLE : EnumChatFormatting.YELLOW;
				lines.add(col + I18nUtil.resolveKey("mnga.vat.hud.fluid", fName));
			}
		} else if(te.state == TileEntityBrewVat.STATE_LIQUOR && te.liquorData != null) {
			BrewData d = te.liquorData;
			lines.add(d.getGradeColor() + I18nUtil.resolveKey("mnga.vat.hud.liquor",
					d.getDisplayName(), d.getGradeCode(), String.format(Locale.ROOT, "%.1f", d.score),
					String.format(Locale.ROOT, "%.1f", d.abv)));
			int dayPct = Math.min(99, Math.max(0, te.ageTicks * 100 / TileEntityBrewVat.TICKS_PER_GAME_DAY));
			lines.add(EnumChatFormatting.GRAY + I18nUtil.resolveKey("mnga.vat.hud.aging",
					d.cellarDays, TileEntityBrewVat.MAX_VAT_AGE_DAYS, dayPct));
			if(te.distinctLiquors >= 2 || te.infusedSolids > 0) {
				lines.add(EnumChatFormatting.LIGHT_PURPLE + I18nUtil.resolveKey("mnga.vat.hud.mixed", te.distinctLiquors, te.infusedSolids));
			}
		}

		int headerCount = lines.size();
		if(te.state != TileEntityBrewVat.STATE_EMPTY) {
			if(shift) {
				appendShiftContents(te, lines);
			} else {
				lines.add(EnumChatFormatting.DARK_GRAY + I18nUtil.resolveKey("mnga.vat.hud.shift_hint"));
			}
		}

		if(shift && lines.size() > headerCount) {
			String pageKey = "vat:" + x + "," + y + "," + z + ":" + te.state;
			BrewTooltipHelper.formatTooltip(lines, pageKey, headerCount, maxWidthPx, 8);
			// 若分页页脚过宽（如大界面缩放），再按 HUD 宽度折行避免遮挡准星
			if(!lines.isEmpty() && mc.fontRenderer.getStringWidth(lines.get(lines.size() - 1)) > maxWidthPx) {
				String footer = lines.remove(lines.size() - 1);
				BrewTooltipHelper.wrapInto(footer, maxWidthPx, lines);
			}
		} else {
			List<String> wrapped = new ArrayList<String>(lines.size() + 4);
			for(int i = 0; i < lines.size(); i++) {
				BrewTooltipHelper.wrapInto(lines.get(i), maxWidthPx, wrapped);
			}
			lines = wrapped;
		}

		String title = I18nUtil.resolveKey("tile.brew_vat_" + vatMaterial.id + ".name");
		drawInfo(event, title, 0xFFD24D, 0x3A2800, lines);
	}

	private static int countDisplaySolids(TileEntityBrewVat te) {
		boolean hasMilk = te.milkMb > 0 || te.isMilkBase;
		int c = 0;
		for(int i = 0; i < te.mashIngredients.size(); i++) {
			ItemStack st = te.mashIngredients.get(i);
			if(st == null || st.getItem() == null) continue;
			if(hasMilk && st.getItem() == net.minecraft.init.Items.milk_bucket) continue;
			c++;
		}
		return c;
	}

	@SideOnly(Side.CLIENT)
	private static void appendShiftContents(TileEntityBrewVat te, List<String> lines) {
		if(te.state == TileEntityBrewVat.STATE_FLUID || te.state == TileEntityBrewVat.STATE_FERMENTING) {
			List<FluidMixEntry> fluids = te.getEffectiveFluidList();
			boolean hasMilk = te.milkMb > 0 || (te.isMilkBase && fluids.isEmpty());
			int fluidCount = fluids.size() + (hasMilk ? 1 : 0);
			if(fluidCount > 0) {
				lines.add(EnumChatFormatting.GOLD + I18nUtil.resolveKey("mnga.vat.hud.section_fluids", fluidCount));
				for(int i = 0; i < fluids.size(); i++) {
					FluidMixEntry e = fluids.get(i);
					if(e.type != null && e.type != Fluids.NONE) {
						lines.add(EnumChatFormatting.WHITE + " - " + e.type.getLocalizedName()
								+ EnumChatFormatting.GRAY + ": " + e.mb + " mB");
					}
				}
				if(hasMilk) {
					String mName = net.minecraft.init.Items.milk_bucket.getItemStackDisplayName(
							new ItemStack(net.minecraft.init.Items.milk_bucket));
					if(mName == null || mName.length() == 0) mName = "牛奶";
					int mVol = te.milkMb > 0 ? te.milkMb : te.fillMb;
					lines.add(EnumChatFormatting.WHITE + " - " + mName
							+ EnumChatFormatting.GRAY + ": " + mVol + " mB");
				}
			}

			if(!te.mashIngredients.isEmpty()) {
				Map<String, Integer> itemCounts = new LinkedHashMap<String, Integer>();
				int totalItems = 0;
				for(int i = 0; i < te.mashIngredients.size(); i++) {
					ItemStack st = te.mashIngredients.get(i);
					if(st == null || st.getItem() == null) continue;
					if(hasMilk && st.getItem() == net.minecraft.init.Items.milk_bucket) continue;
					String name = st.getDisplayName();
					if(name == null || name.length() == 0) continue;
					Integer prev = itemCounts.get(name);
					itemCounts.put(name, Integer.valueOf(prev == null ? 1 : prev.intValue() + 1));
					totalItems++;
				}
				if(totalItems > 0) {
					lines.add(EnumChatFormatting.GOLD + I18nUtil.resolveKey("mnga.vat.hud.section_items", totalItems));
					for(Map.Entry<String, Integer> en : itemCounts.entrySet()) {
						int cnt = en.getValue().intValue();
						String suffix = cnt > 1 ? (EnumChatFormatting.GRAY + " x" + cnt) : "";
						lines.add(EnumChatFormatting.WHITE + " - " + en.getKey() + suffix);
					}
				}
			}
		} else if(te.state == TileEntityBrewVat.STATE_LIQUOR && te.liquorData != null) {
			BrewData d = te.liquorData;
			lines.add(EnumChatFormatting.GOLD + I18nUtil.resolveKey("mnga.vat.hud.section_fluids", 1));
			lines.add(EnumChatFormatting.WHITE + " - " + d.getDisplayName()
					+ EnumChatFormatting.GRAY + ": " + te.fillMb + " mB");
			if(!d.brewedItems.isEmpty()) {
				lines.add(EnumChatFormatting.GOLD + I18nUtil.resolveKey("mnga.vat.hud.section_contents", d.brewedItems.size()));
				for(int i = 0; i < d.brewedItems.size(); i++) {
					String itemName = com.makentmgreatagain.brew.BrewLocalization.resolveFluidTokens(d.brewedItems.get(i));
					if(itemName != null && itemName.length() > 0) {
						lines.add(EnumChatFormatting.WHITE + " - " + itemName);
					}
				}
			}
		}
	}

	@SideOnly(Side.CLIENT)
	private static void drawInfo(Pre event, String title, int titleCol, int bgCol, List<String> text) {
		Minecraft mc = Minecraft.getMinecraft();
		ScaledResolution res = event.resolution;
		int screenW = res.getScaledWidth();
		int screenH = res.getScaledHeight();

		int widest = mc.fontRenderer.getStringWidth(title);
		for(String line : text) {
			widest = Math.max(widest, mc.fontRenderer.getStringWidth(line));
		}

		int pX = screenW / 2 + 8;
		if(pX + widest > screenW - 6) pX = Math.max(6, screenW - 6 - widest);
		int totalH = (text.size() + 1) * 10;
		int pY = screenH / 2 - totalH / 2;
		if(pY + totalH > screenH - 6) pY = screenH - 6 - totalH;
		if(pY < 6) pY = 6;

		GL11.glPushMatrix();
		mc.fontRenderer.drawString(title, pX + 1, pY + 1, bgCol);
		mc.fontRenderer.drawString(title, pX, pY, titleCol);
		pY += 10;

		for(String line : text) {
			mc.fontRenderer.drawStringWithShadow(line, pX, pY, 0xFFFFFF);
			pY += 10;
		}
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glColor3f(1F, 1F, 1F);
		GL11.glPopMatrix();
		mc.renderEngine.bindTexture(Gui.icons);
	}

	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.GOLD + StatCollector.translateToLocal("mnga.vat.tip.cap"));
		list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("mnga.vat.tip." + vatMaterial.id));
	}
}
