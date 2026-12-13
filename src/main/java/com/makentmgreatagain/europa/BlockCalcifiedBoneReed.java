package com.makentmgreatagain.europa;

import java.util.Random;

import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.init.ModItems;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * 欧罗巴原生植物 —— 「钙化骨苇」：
 * <ul>
 *   <li>惨白灰褐中空钙化管茎，生于欧罗巴酸海岸与石灰岩滩，无叶绿素、免疫酸雨与强风暴；</li>
 *   <li>像甘蔗一样可拔高至 4 格，支持室外原版活塞全自动收割，<b>禁止放入工业种植站</b>；</li>
 *   <li>酸雨天生长速度提升 3 倍；空玻璃瓶右键成熟茎节可抽出 1 瓶滤水；</li>
 *   <li>核心工业用途：接通木质浆料（{@code WOOD_MASH}）与木框架（{@code wood_frame}）化工线，
 *       彻底解放欧罗巴木头产能而不破坏无树星球设定。</li>
 * </ul>
 */
public class BlockCalcifiedBoneReed extends Block {

	private static final int MAX_HEIGHT = 4;

	@SideOnly(Side.CLIENT)
	private IIcon iconStem;
	@SideOnly(Side.CLIENT)
	private IIcon iconTip;

	public BlockCalcifiedBoneReed() {
		super(Material.plants);
		this.setBlockName("calcified_bone_reed");
		this.setHardness(0.35F);
		this.setResistance(2.5F);
		this.setStepSound(soundTypeStone);
		this.setTickRandomly(true);
		float r = 0.375F;
		this.setBlockBounds(0.5F - r, 0.0F, 0.5F - r, 0.5F + r, 1.0F, 0.5F + r);
	}

	@Override
	public void updateTick(World world, int x, int y, int z, Random rand) {
		if(world.isRemote) return;
		if(!canBlockStay(world, x, y, z)) {
			world.func_147480_a(x, y, z, true);
			return;
		}
		int meta = world.getBlockMetadata(x, y, z);
		boolean drained = (meta & 8) != 0;
		int age = meta & 7;

		boolean acidRain = EuropaLostMode.isEuropaWorld(world) && world.isRaining();
		// 酸雨淋滤自动回充管腔滤水
		if(drained && acidRain && rand.nextInt(3) == 0) {
			world.setBlockMetadataWithNotify(x, y, z, age, 2);
			drained = false;
		}

		if(!world.isAirBlock(x, y + 1, z)) return;

		int height = 1;
		while(world.getBlock(x, y - height, z) == this && height <= MAX_HEIGHT) {
			height++;
		}
		if(height >= MAX_HEIGHT) return;

		int step = acidRain ? 3 : 1;
		age += step;
		if(age >= 7) {
			world.setBlock(x, y + 1, z, this, 0, 2);
			world.setBlockMetadataWithNotify(x, y, z, drained ? 8 : 0, 2);
		} else {
			world.setBlockMetadataWithNotify(x, y, z, (drained ? 8 : 0) | age, 2);
		}
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player,
			int side, float hitX, float hitY, float hitZ) {
		ItemStack held = player != null ? player.getHeldItem() : null;
		if(held == null || held.getItem() != Items.glass_bottle) return false;

		int meta = world.getBlockMetadata(x, y, z);
		// 仅成熟茎节（基部或有相邻茎节）且尚未抽干时可取滤水
		if((meta & 8) != 0) return false;
		boolean mature = (world.getBlock(x, y - 1, z) == this) || (world.getBlock(x, y + 1, z) == this);
		if(!mature) return false;

		if(!world.isRemote) {
			world.setBlockMetadataWithNotify(x, y, z, meta | 8, 2);
			if(!player.capabilities.isCreativeMode) {
				held.stackSize--;
				if(held.stackSize <= 0) {
					player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
				}
			}
			ItemStack waterBottle = new ItemStack(Items.potionitem, 1, 0);
			if(!player.inventory.addItemStackToInventory(waterBottle)) {
				player.dropPlayerItemWithRandomChoice(waterBottle, false);
			}
			player.inventoryContainer.detectAndSendChanges();
			world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "game.player.swim.splash", 0.5F, 1.35F);
		}
		return true;
	}

	@Override
	public boolean canPlaceBlockAt(World world, int x, int y, int z) {
		Block below = world.getBlock(x, y - 1, z);
		if(below == this) return true;
		if(!isValidSubstrate(below)) return false;

		// 欧罗巴露天可直接靠酸雾/酸雨成活；其余维度或室内需 2 格内有酸海或水
		if(EuropaLostMode.isEuropaWorld(world) && world.canBlockSeeTheSky(x, y, z)) {
			return true;
		}
		for(int dx = -2; dx <= 2; dx++) {
			for(int dz = -2; dz <= 2; dz++) {
				if(dx == 0 && dz == 0) continue;
				Block n1 = world.getBlock(x + dx, y - 1, z + dz);
				Block n2 = world.getBlock(x + dx, y, z + dz);
				if(isHydrationBlock(n1) || isHydrationBlock(n2)) {
					return true;
				}
			}
		}
		return false;
	}

	public static boolean isValidSubstrate(Block b) {
		if(b == null) return false;
		if(b == Blocks.sand || b == Blocks.gravel || b == Blocks.dirt || b == Blocks.stone
				|| b == Blocks.cobblestone || b == Blocks.clay || b == Blocks.hardened_clay) {
			return true;
		}
		if(com.hbm.blocks.ModBlocks.stone_resource != null && b == com.hbm.blocks.ModBlocks.stone_resource) return true;
		if(com.hbm.blocks.ModBlocks.basalt != null && b == com.hbm.blocks.ModBlocks.basalt) return true;
		return false;
	}

	private static boolean isHydrationBlock(Block b) {
		if(b == null) return false;
		if(ModBlocks.acid_nuclear_seawater != null && b == ModBlocks.acid_nuclear_seawater) return true;
		return b == Blocks.water || b == Blocks.flowing_water || b.getMaterial() == Material.water;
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
		return ModItems.calcified_bone_reed;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public Item getItem(World world, int x, int y, int z) {
		return ModItems.calcified_bone_reed;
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
		if(world.isRaining() && EuropaLostMode.isEuropaWorld(world) && rand.nextInt(14) == 0) {
			// 酸雨淋到钙化管口发出淡淡细雾
			world.spawnParticle("smoke", x + 0.3D + rand.nextDouble() * 0.4D,
					y + 0.85D, z + 0.3D + rand.nextDouble() * 0.4D, 0.0D, 0.015D, 0.0D);
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		this.iconStem = reg.registerIcon("makentmgreatagain:calcified_bone_reed_stem");
		this.iconTip  = reg.registerIcon("makentmgreatagain:calcified_bone_reed_tip");
		this.blockIcon = this.iconStem;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(IBlockAccess world, int x, int y, int z, int side) {
		return (world.getBlock(x, y + 1, z) == this) ? this.iconStem : this.iconTip;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int meta) {
		return this.iconStem;
	}
}
