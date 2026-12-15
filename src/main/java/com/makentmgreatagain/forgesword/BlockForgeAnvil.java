package com.makentmgreatagain.forgesword;

import java.util.ArrayList;

import com.hbm.items.ModItems;
import com.makentmgreatagain.ModCreativeTabs;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * 6 阶可升级专属锻造砧：
 * <ul>
 *   <li>1 阶：钢（默认合成，0x8A939E）</li>
 *   <li>2 阶：钴（4× 钴锭，0x4A78C2）</li>
 *   <li>3 阶：Desh（4× Desh 锭，0xC85442）</li>
 *   <li>4 阶：铀铁合金（4× 铀铁合金锭，0x6E8F64）</li>
 *   <li>5 阶：铋青铜（4× 铋青铜锭，0x68A89A）</li>
 *   <li>6 阶：CMB 钢（4× CMB 钢锭，0x52589C）</li>
 * </ul>
 */
public class BlockForgeAnvil extends BlockContainer {

	private static final int[] TIER_COLORS = {
		0x8A939E, // 1: Steel
		0x4A78C2, // 2: Cobalt
		0xC85442, // 3: Desh
		0x6E8F64, // 4: Ferrouranium
		0x68A89A, // 5: Bismuth Bronze
		0x52589C  // 6: CMB Steel
	};

	public BlockForgeAnvil() {
		super(Material.iron);
		this.setBlockName("forge_anvil");
		this.setBlockTextureName("makentmgreatagain:forge_anvil");
		this.setHardness(5.0F);
		this.setResistance(20.0F);
		this.setStepSound(soundTypeAnvil);
		this.setCreativeTab(ModCreativeTabs.TAB_GEAR);
		this.setHarvestLevel("pickaxe", 2);
		this.setBlockBounds(0.125F, 0.0F, 0.0F, 0.875F, 1.0F, 1.0F);
	}

	public static int getTierColor(int tier) {
		int idx = Math.max(1, Math.min(6, tier)) - 1;
		return TIER_COLORS[idx];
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
		return -1;
	}

	@Override
	public void setBlockBoundsBasedOnState(IBlockAccess world, int x, int y, int z) {
		TileEntity te = world.getTileEntity(x, y, z);
		int facing = (te instanceof TileEntityForgeAnvil) ? ((TileEntityForgeAnvil) te).facing : 2;
		if(facing == 4 || facing == 5) {
			this.setBlockBounds(0.0F, 0.0F, 0.125F, 1.0F, 1.0F, 0.875F);
		} else {
			this.setBlockBounds(0.125F, 0.0F, 0.0F, 0.875F, 1.0F, 1.0F);
		}
	}

	@Override
	public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
		TileEntity te = world.getTileEntity(x, y, z);
		if(te instanceof TileEntityForgeAnvil) {
			TileEntityForgeAnvil anvil = (TileEntityForgeAnvil) te;
			int l = MathHelper.floor_double((double) (placer.rotationYaw * 4.0F / 360.0F) + 0.5D) & 3;
			// 0: South(2), 1: West(4), 2: North(3), 3: East(5) -> 垂直于玩家视线横向摆开
			switch(l) {
			case 0: anvil.facing = 4; break;
			case 1: anvil.facing = 2; break;
			case 2: anvil.facing = 5; break;
			default: anvil.facing = 3; break;
			}
			anvil.anvilTier = ItemBlockForgeAnvil.getTier(stack);
			anvil.syncToClient();
		}
	}

	@Override
	public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z, boolean willHarvest) {
		if(willHarvest) return true;
		return super.removedByPlayer(world, player, x, y, z, false);
	}

	@Override
	public void harvestBlock(World world, EntityPlayer player, int x, int y, int z, int meta) {
		super.harvestBlock(world, player, x, y, z, meta);
		world.setBlockToAir(x, y, z);
	}

	@Override
	public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int metadata, int fortune) {
		ArrayList<ItemStack> drops = new ArrayList<ItemStack>();
		TileEntity te = world.getTileEntity(x, y, z);
		int tier = (te instanceof TileEntityForgeAnvil) ? ((TileEntityForgeAnvil) te).anvilTier : 1;
		drops.add(ItemBlockForgeAnvil.createForTier(tier));
		return drops;
	}

	@Override
	public void breakBlock(World world, int x, int y, int z, Block block, int meta) {
		TileEntity te = world.getTileEntity(x, y, z);
		if(te instanceof TileEntityForgeAnvil && !world.isRemote) {
			TileEntityForgeAnvil anvil = (TileEntityForgeAnvil) te;
			if(anvil.mountedSword != null) {
				EntityItem ei = new EntityItem(world, x + 0.5D, y + 1.05D, z + 0.5D, anvil.mountedSword.copy());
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

		// 1. Shift+右键空砧：逐级升级（消耗 4× 下一阶指定锭）
		if(player.isSneaking()) {
			if(te.mountedSword != null) return false;
			if(te.anvilTier >= 6) {
				if(!world.isRemote) {
					ForgeSwordEventHandler.sendNotice(player, EnumChatFormatting.AQUA, "mnga.forgesword.msg.anvil_max_tier");
				}
				return true;
			}
			Item nextIng = getUpgradeIngredientForNextTier(te.anvilTier);
			if(nextIng != null && held != null && held.getItem() == nextIng
					&& (player.capabilities.isCreativeMode || held.stackSize >= 4)) {
				if(!world.isRemote) {
					if(!player.capabilities.isCreativeMode) {
						held.stackSize -= 4;
						if(held.stackSize <= 0) {
							player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
						}
						player.inventoryContainer.detectAndSendChanges();
					}
					te.anvilTier++;
					te.syncToClient();
					world.playSoundEffect(x + 0.5D, y + 0.8D, z + 0.5D, "random.anvil_use", 1.0F, 1.15F);
					spawnSparks(world, x + 0.5D, y + 1.02D, z + 0.5D, 16);
					ForgeSwordEventHandler.sendNotice(player, EnumChatFormatting.AQUA,
							"mnga.forgesword.msg.anvil_upgraded",
							Integer.valueOf(te.anvilTier),
							new ChatComponentTranslation("mnga.forgesword.anvil.tier_" + te.anvilTier));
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

		if(held != null && held.getItem() instanceof ItemForgingHammer) {
			if(!world.isRemote) {
				performStrike(player, world, te, held);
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
		if(held == null || !(held.getItem() instanceof ItemForgingHammer)) return;
		TileEntity raw = world.getTileEntity(x, y, z);
		if(!(raw instanceof TileEntityForgeAnvil)) return;
		TileEntityForgeAnvil te = (TileEntityForgeAnvil) raw;
		if(te.mountedSword != null) {
			performStrike(player, world, te, held);
		}
	}

	private static void performStrike(EntityPlayer player, World world, TileEntityForgeAnvil te, ItemStack hammer) {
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
		if(te.anvilTier < reqTier) {
			world.playSoundEffect(sx, sy, sz, "random.anvil_land", 0.65F, 0.55F);
			ForgeSwordEventHandler.sendNotice(player, EnumChatFormatting.RED, "mnga.forgesword.msg.anvil_tier_low",
					Integer.valueOf(reqTier), Integer.valueOf(te.anvilTier));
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

		boolean finished = ItemCustomForgeSword.applyHammerStrike(sword, world, te.anvilTier);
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
			int effMax = ItemCustomForgeSword.getEffectiveForgeMaxHits(sword, te.anvilTier);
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
