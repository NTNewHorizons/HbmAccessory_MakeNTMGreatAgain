package com.makentmgreatagain.europa;

import java.util.Random;

import com.makentmgreatagain.europa.entity.EntityAcidPitcher;
import com.makentmgreatagain.init.ModItems;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

/**
 * 「捕酸孢芽」幼苗方块（方案 A 育苗）：
 * <ul>
 *   <li>3 阶段成长（0→1→2→成熟），在欧罗巴露天酸雾/酸雨下自然生长，也可用骨粉或 HBM 工业化肥右键催熟；</li>
 *   <li>彻底成熟且头顶净空 ≥2 格时，原地化为<b>家养认主态</b> {@link EntityAcidPitcher}（不吞玩家、可 10 格伸舌捕杀酸鸦、吸污染产酸）；</li>
 *   <li>严禁放入工业种植站。</li>
 * </ul>
 */
public class BlockPitcherSpore extends Block implements ITileEntityProvider {

	@SideOnly(Side.CLIENT)
	private IIcon[] stageIcons;

	public BlockPitcherSpore() {
		super(Material.plants);
		this.setBlockName("pitcher_spore_block");
		this.setHardness(0.3F);
		this.setResistance(2.0F);
		this.setStepSound(soundTypeGrass);
		this.setTickRandomly(true);
		this.setBlockBounds(0.22F, 0.0F, 0.22F, 0.78F, 0.65F, 0.78F);
	}

	@Override
	public void updateTick(World world, int x, int y, int z, Random rand) {
		if(world.isRemote) return;
		if(!canBlockStay(world, x, y, z)) {
			world.func_147480_a(x, y, z, true);
			return;
		}
		boolean acidRain = EuropaLostMode.isEuropaWorld(world) && world.isRaining();
		if(rand.nextInt(acidRain ? 2 : 5) != 0) return;

		int stage = world.getBlockMetadata(x, y, z) & 3;
		if(stage < 2) {
			world.setBlockMetadataWithNotify(x, y, z, stage + 1, 2);
		} else {
			tryHatchPitcher(world, x, y, z, null);
		}
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player,
			int side, float hitX, float hitY, float hitZ) {
		ItemStack held = player != null ? player.getHeldItem() : null;
		if(held == null) return false;

		boolean isBonemeal = (held.getItem() == Items.dye && held.getItemDamage() == 15);
		boolean isFert = (com.hbm.items.ModItems.powder_fertilizer != null
				&& held.getItem() == com.hbm.items.ModItems.powder_fertilizer);
		boolean isJinkela = (com.makentmgreatagain.init.ModItems.jinkela != null
				&& held.getItem() == com.makentmgreatagain.init.ModItems.jinkela);
		if(!isBonemeal && !isFert && !isJinkela) return false;

		if(!world.isRemote) {
			boolean consumed = advanceFromFertilizer(world, x, y, z, player, isFert || isJinkela);
			if(consumed) {
				if(!player.capabilities.isCreativeMode) {
					held.stackSize--;
					if(held.stackSize <= 0) {
						player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
					}
					player.inventoryContainer.detectAndSendChanges();
				}
				world.playAuxSFX(2005, x, y, z, 0);
			}
		}
		return true;
	}

	/** 供右键骨粉/化肥/金坷垃与化肥雾气统一推进孢芽阶段（instantMax 为 true 时直接跳至成熟阶段或尝试孵化）。 */
	public boolean advanceFromFertilizer(World world, int x, int y, int z, EntityPlayer player, boolean instantMax) {
		int stage = world.getBlockMetadata(x, y, z) & 3;
		if(stage < 2) {
			int next = instantMax ? 2 : (stage + 1);
			world.setBlockMetadataWithNotify(x, y, z, next, 2);
			return true;
		}
		return tryHatchPitcher(world, x, y, z, player);
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		return new TileEntityPitcherSpore();
	}

	private boolean tryHatchPitcher(World world, int x, int y, int z, EntityPlayer owner) {
		if(!world.isAirBlock(x, y + 1, z) || !world.isAirBlock(x, y + 2, z) || !world.isAirBlock(x, y + 3, z)) {
			return false;
		}
		String resolvedOwner = "";
		TileEntity te = world.getTileEntity(x, y, z);
		if(te instanceof TileEntityPitcherSpore) {
			resolvedOwner = ((TileEntityPitcherSpore) te).getOwnerName();
		}
		if((resolvedOwner == null || resolvedOwner.isEmpty()) && owner != null) {
			resolvedOwner = owner.getCommandSenderName();
		}

		EntityAcidPitcher pitcher = new EntityAcidPitcher(world);
		float yaw = (owner != null)
				? (Math.round(owner.rotationYaw / 90.0F) * 90.0F)
				: (world.rand.nextInt(4) * 90.0F);
		pitcher.setLocationAndAngles(x + 0.5D, y + 0.02D, z + 0.5D, yaw, 0.0F);
		pitcher.setTamed(true);
		if(resolvedOwner != null && !resolvedOwner.isEmpty()) {
			pitcher.setOwnerName(resolvedOwner);
		}
		if(!world.checkNoEntityCollision(pitcher.boundingBox)) {
			return false;
		}
		world.setBlockToAir(x, y, z);
		world.spawnEntityInWorld(pitcher);
		world.playSoundAtEntity(pitcher, "mob.slime.big", 0.9F, 0.85F);
		return true;
	}

	@Override
	public boolean canPlaceBlockAt(World world, int x, int y, int z) {
		Block below = world.getBlock(x, y - 1, z);
		return below != null && below.getMaterial().isSolid() && below.isOpaqueCube();
	}

	@Override
	public boolean canBlockStay(World world, int x, int y, int z) {
		return canPlaceBlockAt(world, x, y, z);
	}

	@Override
	public void onNeighborBlockChange(World world, int x, int y, int z, Block neighbor) {
		if(!canBlockStay(world, x, y, z)) {
			world.func_147480_a(x, y, z, true);
		}
	}

	@Override
	public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
		return null;
	}

	@Override
	public Item getItemDropped(int meta, Random rand, int fortune) {
		return ModItems.pitcher_spore;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public Item getItem(World world, int x, int y, int z) {
		return ModItems.pitcher_spore;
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
		return 1;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void randomDisplayTick(World world, int x, int y, int z, Random rand) {
		int stage = world.getBlockMetadata(x, y, z) & 3;
		if(stage >= 1 && rand.nextInt(16) == 0) {
			world.spawnParticle("smoke", x + 0.35D + rand.nextDouble() * 0.3D,
					y + 0.5D, z + 0.35D + rand.nextDouble() * 0.3D, 0.0D, 0.015D, 0.0D);
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		this.stageIcons = new IIcon[3];
		this.stageIcons[0] = reg.registerIcon("makentmgreatagain:pitcher_spore_0");
		this.stageIcons[1] = reg.registerIcon("makentmgreatagain:pitcher_spore_1");
		this.stageIcons[2] = reg.registerIcon("makentmgreatagain:pitcher_spore_2");
		this.blockIcon = this.stageIcons[0];
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int meta) {
		int idx = meta & 3;
		if(idx > 2) idx = 2;
		return (this.stageIcons != null && this.stageIcons[idx] != null) ? this.stageIcons[idx] : this.blockIcon;
	}
}
