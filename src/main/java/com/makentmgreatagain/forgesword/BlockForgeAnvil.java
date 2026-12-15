package com.makentmgreatagain.forgesword;

import com.hbm.inventory.OreDictManager;
import com.hbm.items.ModItems;
import com.makentmgreatagain.ModCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.oredict.OreDictionary;

/**
 * 1~6 阶独立定制锻造砧方块（复用 HBM 原生 {@code anvil.obj} 模型与 HBM 对应材料贴图风格）：
 * <ul>
 *   <li>1 阶：钢（{@code forge_anvil_steel}）</li>
 *   <li>2 阶：钴（{@code forge_anvil_cobalt}，升级：1 阶砧 + 16× 钴锭）</li>
 *   <li>3 阶：Desh（{@code forge_anvil_desh}，升级：2 阶砧 + 16× Desh 锭）</li>
 *   <li>4 阶：铀铁合金（{@code forge_anvil_ferrouranium}，升级：3 阶砧 + 16× 铀铁合金锭）</li>
 *   <li>5 阶：铋青铜（{@code forge_anvil_bismuth_bronze}，升级：4 阶砧 + 16× 铋青铜锭）</li>
 *   <li>6 阶：CMB 钢（{@code forge_anvil_combine_steel}，升级：5 阶砧 + 16× CMB 钢锭）</li>
 * </ul>
 * 升级支持两种方式：① 在 HBM 铁砧用「上一级锻造砧 + 16× 对应材料锭」锻造（NEI 可查）；
 * ② 手持至少 16 个下一阶材料锭，对空锻造砧 Shift+右键直接原地升级替换方块。
 */
public class BlockForgeAnvil extends BlockContainer {

	public static final int UPGRADE_INGOT_COUNT = 16;
	/** 由 ClientProxy 注册 {@link RenderForgeAnvilBlock} 时赋值，避免服务端触发客户端类加载。 */
	public static int renderID = 0;

	public final int anvilTier;
	public final String matKey;

	@SideOnly(Side.CLIENT)
	private IIcon topIcon;

	public BlockForgeAnvil(int tier, String matKey) {
		super(Material.iron);
		this.anvilTier = Math.max(1, Math.min(6, tier));
		this.matKey = matKey;
		this.setBlockName("forge_anvil_" + matKey);
		this.setBlockTextureName("makentmgreatagain:forge_anvil_" + matKey);
		this.setHardness(5.0F + this.anvilTier * 0.5F);
		this.setResistance(50.0F + this.anvilTier * 20.0F);
		this.setStepSound(soundTypeAnvil);
		this.setCreativeTab(ModCreativeTabs.TAB_GEAR);
		this.setHarvestLevel("pickaxe", 2);
		this.setBlockBounds(0.125F, 0.0F, 0.0F, 0.875F, 1.0F, 1.0F);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		this.blockIcon = reg.registerIcon("makentmgreatagain:forge_anvil_" + this.matKey);
		this.topIcon = reg.registerIcon("makentmgreatagain:forge_anvil_" + this.matKey + "_top");
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int meta) {
		return (side == 1 && this.topIcon != null) ? this.topIcon : this.blockIcon;
	}

	public static Item getUpgradeIngredientForNextTier(int currentTier) {
		switch(currentTier) {
		case 1: return ModItems.ingot_cobalt;
		case 2: return ModItems.ingot_desh;
		case 3: return ModItems.ingot_ferrouranium;
		case 4: return ModItems.ingot_bismuth_bronze;
		case 5: return ModItems.ingot_combine_steel;
		default: return null;
		}
	}

	public static String getUpgradeOreDictForNextTier(int currentTier) {
		switch(currentTier) {
		case 1: return OreDictManager.CO.ingot();
		case 2: return OreDictManager.DESH.ingot();
		case 3: return OreDictManager.FERRO.ingot();
		case 4: return OreDictManager.BBRONZE.ingot();
		case 5: return OreDictManager.CMB.ingot();
		default: return null;
		}
	}

	public static boolean isUpgradeMaterialForNextTier(int currentTier, ItemStack stack) {
		if(stack == null || stack.getItem() == null) return false;
		Item direct = getUpgradeIngredientForNextTier(currentTier);
		if(direct != null && stack.getItem() == direct) {
			return true;
		}
		String oreName = getUpgradeOreDictForNextTier(currentTier);
		if(oreName != null) {
			int targetId = OreDictionary.getOreID(oreName);
			int[] ids = OreDictionary.getOreIDs(stack);
			for(int i = 0; i < ids.length; i++) {
				if(ids[i] == targetId) return true;
			}
		}
		return false;
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		return new TileEntityForgeAnvil();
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
	public int getRenderType() {
		return renderID;
	}

	@Override
	public void setBlockBoundsBasedOnState(IBlockAccess world, int x, int y, int z) {
		int meta = world.getBlockMetadata(x, y, z);
		if(meta == 4 || meta == 5) {
			this.setBlockBounds(0.0F, 0.0F, 0.125F, 1.0F, 1.0F, 0.875F);
		} else {
			this.setBlockBounds(0.125F, 0.0F, 0.0F, 0.875F, 1.0F, 1.0F);
		}
	}

	@Override
	public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
		this.setBlockBoundsBasedOnState(world, x, y, z);
		return AxisAlignedBB.getBoundingBox(
				x + this.minX, y + this.minY, z + this.minZ,
				x + this.maxX, y + this.maxY, z + this.maxZ);
	}

	@Override
	public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
		int l = MathHelper.floor_double((double) (placer.rotationYaw * 4.0F / 360.0F) + 0.5D) & 3;
		// 垂直于玩家视线横向摆开（与原版 MC 铁砧一致）：0/2 -> X轴(4/5)，1/3 -> Z轴(2/3)
		int meta;
		if(l == 0) meta = 4;
		else if(l == 1) meta = 2;
		else if(l == 2) meta = 5;
		else meta = 3;
		world.setBlockMetadataWithNotify(x, y, z, meta, 2);
	}

	@Override
	public void breakBlock(World world, int x, int y, int z, Block block, int meta) {
		TileEntity te = world.getTileEntity(x, y, z);
		if(te instanceof TileEntityForgeAnvil && !world.isRemote) {
			TileEntityForgeAnvil anvil = (TileEntityForgeAnvil) te;
			if(anvil.mountedSword != null) {
				EntityItem ei = new EntityItem(world, x + 0.5D, y + 0.85D, z + 0.5D, anvil.mountedSword.copy());
				world.spawnEntityInWorld(ei);
				anvil.mountedSword = null;
			}
		}
		super.breakBlock(world, x, y, z, block, meta);
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player,
			int side, float hitX, float hitY, float hitZ) {
		TileEntity raw = world.getTileEntity(x, y, z);
		if(!(raw instanceof TileEntityForgeAnvil)) return false;
		TileEntityForgeAnvil te = (TileEntityForgeAnvil) raw;
		ItemStack held = player.getHeldItem();

		// 1. Shift+右键空砧：原地消耗 16× 下一阶对应材料锭，直接替换为下一阶独立锻造砧方块
		if(player.isSneaking()) {
			if(te.mountedSword != null) return false;
			if(this.anvilTier >= 6) {
				if(!world.isRemote) {
					ForgeSwordEventHandler.sendNotice(player, EnumChatFormatting.AQUA, "mnga.forgesword.msg.anvil_max_tier");
				}
				return true;
			}
			if(isUpgradeMaterialForNextTier(this.anvilTier, held)) {
				if(!player.capabilities.isCreativeMode && held.stackSize < UPGRADE_INGOT_COUNT) {
					if(!world.isRemote) {
						ForgeSwordEventHandler.sendNotice(player, EnumChatFormatting.YELLOW,
								"mnga.forgesword.msg.anvil_need_ingots",
								Integer.valueOf(UPGRADE_INGOT_COUNT),
								new ChatComponentTranslation("mnga.forgesword.anvil.upgrade_mat_" + (this.anvilTier + 1)));
					}
					return true;
				}
				if(!world.isRemote) {
					if(!player.capabilities.isCreativeMode) {
						held.stackSize -= UPGRADE_INGOT_COUNT;
						if(held.stackSize <= 0) {
							player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
						}
						player.inventoryContainer.detectAndSendChanges();
					}
					int nextTier = this.anvilTier + 1;
					BlockForgeAnvil nextBlock = ForgeSwordItems.getAnvilForTier(nextTier);
					int meta = world.getBlockMetadata(x, y, z);
					world.setBlock(x, y, z, nextBlock, meta, 3);
					world.playSoundEffect(x + 0.5D, y + 0.8D, z + 0.5D, "random.anvil_use", 1.0F, 1.15F);
					spawnSparks(world, x + 0.5D, y + 1.02D, z + 0.5D, 18);
					ForgeSwordEventHandler.sendNotice(player, EnumChatFormatting.AQUA,
							"mnga.forgesword.msg.anvil_upgraded",
							Integer.valueOf(nextTier),
							new ChatComponentTranslation("mnga.forgesword.anvil.tier_" + nextTier));
				}
				return true;
			}
			return false;
		}

		// 2. 非潜行：空砧放剑 / 持铸造锤敲击 / 其他物品或空手取剑
		if(te.mountedSword == null) {
			if(held != null && held.getItem() instanceof ItemCustomForgeSword) {
				if(!world.isRemote) {
					ItemStack copy = held.copy();
					copy.stackSize = 1;
					te.mountedSword = copy;
					if(!player.capabilities.isCreativeMode) {
						held.stackSize--;
						if(held.stackSize <= 0) {
							player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
						}
						player.inventoryContainer.detectAndSendChanges();
					}
					te.syncToClient();
					world.playSoundEffect(x + 0.5D, y + 1.0D, z + 0.5D, "random.anvil_land", 0.55F, 1.25F);
				}
				return true;
			}
			return false;
		}

		if(held != null && isForgeHammer(held)) {
			if(!world.isRemote) {
				performStrike(player, world, te, held, this.anvilTier);
			}
			return true;
		}

		// 取回砧面上的剑
		if(!world.isRemote) {
			ItemStack take = te.mountedSword.copy();
			te.mountedSword = null;
			te.syncToClient();
			if(held == null) {
				player.inventory.setInventorySlotContents(player.inventory.currentItem, take);
			} else if(!player.inventory.addItemStackToInventory(take)) {
				player.dropPlayerItemWithRandomChoice(take, false);
			}
			player.inventoryContainer.detectAndSendChanges();
			world.playSoundAtEntity(player, "random.pop", 0.6F, 1.1F);
		}
		return true;
	}

	@Override
	public void onBlockClicked(World world, int x, int y, int z, EntityPlayer player) {
		if(world.isRemote || player == null) return;
		ItemStack held = player.getHeldItem();
		if(held == null || !isForgeHammer(held)) return;
		TileEntity raw = world.getTileEntity(x, y, z);
		if(!(raw instanceof TileEntityForgeAnvil)) return;
		TileEntityForgeAnvil te = (TileEntityForgeAnvil) raw;
		if(te.mountedSword != null) {
			performStrike(player, world, te, held, this.anvilTier);
		}
	}

	private static boolean isForgeHammer(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return false;
		return stack.getItem() instanceof ItemForgingHammer;
	}

	private static void performStrike(EntityPlayer player, World world, TileEntityForgeAnvil te,
			ItemStack hammer, int anvilTier) {
		ItemStack sword = te.mountedSword;
		if(sword == null || !(sword.getItem() instanceof ItemCustomForgeSword)) return;

		double sx = te.xCoord + 0.5D;
		double sy = te.yCoord + 1.02D;
		double sz = te.zCoord + 0.5D;

		int state = ItemCustomForgeSword.getState(sword);
		if(state != ItemCustomForgeSword.STATE_RAW_BLANK) {
			ForgeSwordEventHandler.sendNotice(player, EnumChatFormatting.GREEN, "mnga.forgesword.msg.already_forged");
			return;
		}

		int reqTier = ItemCustomForgeSword.getReqAnvilTier(sword);
		if(anvilTier < reqTier) {
			world.playSoundEffect(sx, sy, sz, "random.anvil_land", 0.65F, 0.55F);
			ForgeSwordEventHandler.sendNotice(player, EnumChatFormatting.RED, "mnga.forgesword.msg.anvil_tier_low",
					Integer.valueOf(reqTier), Integer.valueOf(anvilTier));
			return;
		}

		float temp = ItemCustomForgeSword.getCurrentTempC(sword, world);
		float plastic = ItemCustomForgeSword.getPlasticThresholdC(sword);
		if(temp < plastic) {
			world.playSoundEffect(sx, sy, sz, "random.anvil_land", 0.55F, 0.65F);
			ForgeSwordEventHandler.sendNotice(player, EnumChatFormatting.YELLOW, "mnga.forgesword.msg.too_cold",
					Integer.valueOf(Math.round(temp)));
			return;
		}

		boolean finished = ItemCustomForgeSword.applyHammerStrike(sword, world, anvilTier);
		te.syncToClient();

		if(!player.capabilities.isCreativeMode && hammer.isItemStackDamageable()) {
			hammer.damageItem(1, player);
		}

		world.playSoundEffect(sx, sy, sz,
				finished ? "random.anvil_use" : "random.anvil_land",
				1.0F, finished ? 1.18F : (0.95F + world.rand.nextFloat() * 0.25F));
		spawnSparks(world, sx, sy + 0.06D, sz, finished ? 18 : 9);

		if(finished) {
			ForgeSwordEventHandler.sendNotice(player, EnumChatFormatting.GREEN, "mnga.forgesword.msg.forge_complete");
		} else {
			ItemCustomForgeSword.ComputedStats st = ItemCustomForgeSword.computeStats(sword);
			int effMax = ItemCustomForgeSword.getEffectiveForgeMaxHits(sword, anvilTier);
			int pct = (st.forgeHits * 100) / Math.max(1, effMax);
			ForgeSwordEventHandler.sendNotice(player, EnumChatFormatting.GOLD, "mnga.forgesword.msg.forge_progress",
					Integer.valueOf(pct), Integer.valueOf(Math.round(ItemCustomForgeSword.getCurrentTempC(sword, world))));
		}
	}

	private static void spawnSparks(World world, double x, double y, double z, int count) {
		if(!(world instanceof WorldServer)) return;
		WorldServer ws = (WorldServer) world;
		ws.func_147487_a("lava", x, y, z, count, 0.25D, 0.12D, 0.25D, 0.08D);
		ws.func_147487_a("flame", x, y, z, count / 2, 0.20D, 0.10D, 0.20D, 0.04D);
	}
}
