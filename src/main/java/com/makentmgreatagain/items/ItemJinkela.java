package com.makentmgreatagain.items;

import com.hbm.blocks.ModBlocks;
import com.hbm.blocks.generic.BlockNTMFlower.EnumFlowerType;
import com.hbm.blocks.generic.BlockTallPlant.EnumTallFlower;
import com.hbm.handler.threading.PacketThreading;
import com.hbm.packet.toclient.AuxParticlePacketNT;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.europa.BlockPitcherSpore;

import cpw.mods.fml.common.eventhandler.Event.Result;
import cpw.mods.fml.common.network.NetworkRegistry.TargetPoint;
import net.minecraft.block.Block;
import net.minecraft.block.BlockCactus;
import net.minecraft.block.BlockCocoa;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockGrass;
import net.minecraft.block.BlockMushroom;
import net.minecraft.block.BlockNetherWart;
import net.minecraft.block.BlockReed;
import net.minecraft.block.BlockSapling;
import net.minecraft.block.BlockStem;
import net.minecraft.block.IGrowable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.BonemealEvent;

/**
 * 金坷垃（袋装高能复合肥）：
 * <ul>
 *   <li>放进工业种植站化肥槽可提供 6× 长速与 +3 额外产出；</li>
 *   <li>手持右键单格精准催熟：1 袋必满熟（兼容农作物、下界疣、可可豆、瓜藤、捕虫草孢芽及模组 {@link IGrowable} 作物）；</li>
 *   <li>对准树苗、红/棕蘑菇、甘蔗、仙人掌右键时，在空间允许的情况下突破原版上限触发史诗巨型生长
 *       （30~38 格 3×3 世界树、16~20 格通天甘蔗/仙人掌、16~20 格超级巨型蘑菇）。</li>
 * </ul>
 */
public class ItemJinkela extends ItemWithDesc {

	public ItemJinkela() {
		this.setCreativeTab(ModCreativeTabs.TAB_RESOURCES);
		this.setRarity(EnumRarity.uncommon);
	}

	@Override
	public boolean onItemUse(ItemStack stack, EntityPlayer player, World world,
			int x, int y, int z, int side, float hitX, float hitY, float hitZ) {
		if(player == null || !player.canPlayerEdit(x, y, z, side, stack)) {
			return false;
		}

		Block block = world.getBlock(x, y, z);
		if(block == null || block == Blocks.air) return false;

		BonemealEvent event = new BonemealEvent(player, world, block, x, y, z);
		if(MinecraftForge.EVENT_BUS.post(event)) {
			return false;
		}
		if(event.getResult() == Result.ALLOW) {
			if(!world.isRemote) {
				consumeAndBurst(stack, player, world, x, y, z, false);
			}
			return true;
		}

		// 欧罗巴捕虫草孢芽已在 BlockPitcherSpore.onBlockActivated 内原生处理，避免重复扣袋
		if(block instanceof BlockPitcherSpore) {
			return false;
		}

		if(world.isRemote) {
			return canTargetRespondClient(world, x, y, z, block);
		}

		boolean giant = false;
		boolean success = false;
		int meta = world.getBlockMetadata(x, y, z);

		if(block instanceof BlockSapling) {
			success = JinkelaGiantGrowth.growGiantTree(world, x, y, z, block, meta);
			giant = success;
		} else if(block == ModBlocks.plant_flower || block == ModBlocks.plant_tall) {
			int rx = x;
			int ry = y;
			int rz = z;
			Block rootBlock = block;
			int rootMeta = meta;
			if(block == ModBlocks.plant_tall && meta > 7 && world.getBlock(x, y - 1, z) == ModBlocks.plant_tall) {
				ry = y - 1;
				rootBlock = world.getBlock(rx, ry, rz);
				rootMeta = world.getBlockMetadata(rx, ry, rz);
			}
			success = JinkelaGiantGrowth.growGiantHbmPlant(world, rx, ry, rz, rootBlock, rootMeta);
			giant = success;
		} else if(block instanceof BlockMushroom) {
			success = JinkelaGiantGrowth.growSuperMushroom(world, x, y, z, block, block == Blocks.red_mushroom);
			giant = success;
		} else if(block instanceof BlockReed || block instanceof BlockCactus) {
			success = JinkelaGiantGrowth.growGiantVertical(world, x, y, z, block);
			giant = success;
		} else if(block instanceof BlockStem) {
			success = JinkelaGiantGrowth.growGiantStem(world, x, y, z, (BlockStem) block);
		} else if(block instanceof BlockCrops) {
			if(block == Blocks.wheat || block == Blocks.carrots || block == Blocks.potatoes) {
				if(meta < 7) {
					world.setBlockMetadataWithNotify(x, y, z, 7, 3);
					success = true;
				}
			} else if(block instanceof IGrowable) {
				IGrowable grow = (IGrowable) block;
				for(int i = 0; i < 8; i++) {
					if(!grow.func_149851_a(world, x, y, z, false)) break;
					grow.func_149853_b(world, world.rand, x, y, z);
					success = true;
				}
			}
		} else if(block instanceof BlockNetherWart) {
			if(meta < 3) {
				world.setBlockMetadataWithNotify(x, y, z, 3, 3);
				success = true;
			}
		} else if(block instanceof BlockCocoa) {
			int dir = meta & 3;
			int age = (meta & 12) >> 2;
			if(age < 2) {
				world.setBlockMetadataWithNotify(x, y, z, (2 << 2) | dir, 3);
				success = true;
			}
		} else if(block instanceof IGrowable) {
			IGrowable grow = (IGrowable) block;
			if(grow.func_149851_a(world, x, y, z, false)) {
				int tries = (block instanceof BlockGrass) ? 1 : 6;
				for(int i = 0; i < tries; i++) {
					if(!grow.func_149851_a(world, x, y, z, false)) break;
					grow.func_149853_b(world, world.rand, x, y, z);
					success = true;
				}
			}
		}

		if(success) {
			consumeAndBurst(stack, player, world, x, y, z, giant);
			if(giant) {
				com.makentmgreatagain.init.ModAchievements.unlock(
						player, com.makentmgreatagain.init.ModAchievements.jinkela_giant);
			}
			return true;
		}
		return false;
	}

	private static boolean canTargetRespondClient(World world, int x, int y, int z, Block block) {
		if(block instanceof BlockSapling || block instanceof BlockMushroom) {
			return true;
		}
		int meta = world.getBlockMetadata(x, y, z);
		if(block instanceof BlockReed || block instanceof BlockCactus) {
			int baseY = y;
			while(baseY > 1 && world.getBlock(x, baseY - 1, z) == block) baseY--;
			int topY = y;
			while(topY < 254 && world.getBlock(x, topY + 1, z) == block) topY++;
			int height = topY - baseY + 1;
			if(height >= 20 || topY + 1 >= 255 || !world.isAirBlock(x, topY + 1, z)) return false;
			return !(block instanceof BlockCactus) || com.makentmgreatagain.entity.EntityFertilizerMist.canCactusGrowAt(world, x, topY + 1, z);
		}
		if(block instanceof BlockStem) {
			if(meta < 7) return true;
			int[][] dirs = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
			for(int i = 0; i < dirs.length; i++) {
				int fx = x + dirs[i][0];
				int fz = z + dirs[i][1];
				if(world.blockExists(fx, y, fz) && world.isAirBlock(fx, y, fz)) {
					Block below = world.getBlock(fx, y - 1, fz);
					if(below == Blocks.dirt || below == Blocks.grass || below == Blocks.farmland) return true;
				}
			}
			return false;
		}
		if(block == ModBlocks.plant_flower) {
			int rec = Math.abs(meta) % EnumFlowerType.values().length;
			EnumFlowerType ft = EnumFlowerType.values()[rec];
			if(ft == EnumFlowerType.CD0 || ft == EnumFlowerType.CD1) {
				return JinkelaGiantGrowth.hasAdjacentWater(world, x, y - 1, z);
			}
			return true;
		}
		if(block == ModBlocks.plant_tall) {
			int rootY = (meta > 7 && world.getBlock(x, y - 1, z) == ModBlocks.plant_tall) ? (y - 1) : y;
			int rec = (meta & 7) % EnumTallFlower.values().length;
			if(rec == EnumTallFlower.WEED.ordinal()) return true;
			return JinkelaGiantGrowth.hasAdjacentWater(world, x, rootY - 1, z);
		}
		if(block instanceof BlockNetherWart) return meta < 3;
		if(block instanceof BlockCocoa) return ((meta & 12) >> 2) < 2;
		if(block instanceof IGrowable) return ((IGrowable) block).func_149851_a(world, x, y, z, true);
		return false;
	}

	private static void consumeAndBurst(ItemStack stack, EntityPlayer player, World world,
			int x, int y, int z, boolean giant) {
		if(world.isRemote) return;
		if(!player.capabilities.isCreativeMode) {
			stack.stackSize--;
			if(stack.stackSize <= 0) {
				player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
			}
			player.inventoryContainer.detectAndSendChanges();
		}
		world.playAuxSFX(2005, x, y, z, 0);
		world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D,
				giant ? "random.levelup" : "dig.grass",
				giant ? 0.85F : 0.65F,
				giant ? 0.72F : 1.25F);

		// 金坷垃标志性金光催熟脉冲粒子
		NBTTagCompound fx = new NBTTagCompound();
		fx.setString("type", "tower");
		fx.setFloat("lift", giant ? 0.35F : 0.16F);
		fx.setFloat("base", giant ? 1.2F : 0.55F);
		fx.setFloat("max", giant ? 3.2F : 1.35F);
		fx.setInteger("life", giant ? 38 : 22);
		fx.setInteger("color", 0xF5D042);
		PacketThreading.createAllAroundThreadedPacket(
				new AuxParticlePacketNT(fx, x + 0.5D, y + 0.5D, z + 0.5D),
				new TargetPoint(world.provider.dimensionId, x + 0.5D, y + 0.5D, z + 0.5D, 64));
	}
}
