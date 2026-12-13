package com.makentmgreatagain.europa;

import java.util.List;
import java.util.Random;

import com.hbm.blocks.ITooltipProvider;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StatCollector;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 「酸海冷光棒」(Acid-Proof Chemical Glowstick)：
 * <ul>
 *   <li>密封硫氟化学发光管：不依赖自由氧，在欧罗巴无氧室外、深层矿洞与酸腐核海水海底均可稳定发光（亮度 14）；</li>
 *   <li>支持插地与四面插墙（沿用原版火把立体渲染），自定义防水材质阻止海水与流动水冲毁；</li>
 *   <li>无实体碰撞箱，穿行挖掘不卡脚。</li>
 * </ul>
 */
public class BlockAcidGlowstick extends Block implements ITooltipProvider {

	/** 非实心但 blocksMovement=true：既允许玩家穿行，又能阻止酸腐核海水与原版水流冲掉已插好的冷光棒。 */
	public static final Material MATERIAL_WATERPROOF_GLOW = new Material(MapColor.airColor) {
		@Override
		public boolean isSolid() {
			return false;
		}

		@Override
		public boolean getCanBlockGrass() {
			return false;
		}

		@Override
		public boolean blocksMovement() {
			return true;
		}
	};

	public BlockAcidGlowstick() {
		super(MATERIAL_WATERPROOF_GLOW);
		setBlockName("acid_glowstick");
		setBlockTextureName(MakeNTMGreatAgain.MODID + ":acid_glowstick");
		setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		setHardness(0.0F);
		setResistance(2.0F);
		setLightLevel(0.9375F); // 亮度 14（与原版火把一致）
		setStepSound(soundTypeGlass);
	}

	@Override
	public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
		return null;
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
		return 2; // 原版火把立体插地/斜插墙渲染模型
	}

	private boolean canPlaceOnTop(World world, int x, int y, int z) {
		if(World.doesBlockHaveSolidTopSurface(world, x, y, z)) {
			return true;
		}
		Block b = world.getBlock(x, y, z);
		return b != null && b.canPlaceTorchOnTop(world, x, y, z);
	}

	@Override
	public boolean canPlaceBlockAt(World world, int x, int y, int z) {
		return world.isSideSolid(x - 1, y, z, ForgeDirection.EAST, true)
				|| world.isSideSolid(x + 1, y, z, ForgeDirection.WEST, true)
				|| world.isSideSolid(x, y, z - 1, ForgeDirection.SOUTH, true)
				|| world.isSideSolid(x, y, z + 1, ForgeDirection.NORTH, true)
				|| canPlaceOnTop(world, x, y - 1, z);
	}

	@Override
	public int onBlockPlaced(World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ, int meta) {
		int m = meta;
		if(side == 1 && canPlaceOnTop(world, x, y - 1, z)) m = 5;
		if(side == 2 && world.isSideSolid(x, y, z + 1, ForgeDirection.NORTH, true)) m = 4;
		if(side == 3 && world.isSideSolid(x, y, z - 1, ForgeDirection.SOUTH, true)) m = 3;
		if(side == 4 && world.isSideSolid(x + 1, y, z, ForgeDirection.WEST, true)) m = 2;
		if(side == 5 && world.isSideSolid(x - 1, y, z, ForgeDirection.EAST, true)) m = 1;
		return m;
	}

	@Override
	public void onBlockAdded(World world, int x, int y, int z) {
		if(world.getBlockMetadata(x, y, z) == 0) {
			if(world.isSideSolid(x - 1, y, z, ForgeDirection.EAST, true)) {
				world.setBlockMetadataWithNotify(x, y, z, 1, 2);
			} else if(world.isSideSolid(x + 1, y, z, ForgeDirection.WEST, true)) {
				world.setBlockMetadataWithNotify(x, y, z, 2, 2);
			} else if(world.isSideSolid(x, y, z - 1, ForgeDirection.SOUTH, true)) {
				world.setBlockMetadataWithNotify(x, y, z, 3, 2);
			} else if(world.isSideSolid(x, y, z + 1, ForgeDirection.NORTH, true)) {
				world.setBlockMetadataWithNotify(x, y, z, 4, 2);
			} else if(canPlaceOnTop(world, x, y - 1, z)) {
				world.setBlockMetadataWithNotify(x, y, z, 5, 2);
			}
		}
		checkAttachedOrDrop(world, x, y, z);
	}

	@Override
	public void onNeighborBlockChange(World world, int x, int y, int z, Block neighbor) {
		checkAttachedOrDrop(world, x, y, z);
	}

	private boolean checkAttachedOrDrop(World world, int x, int y, int z) {
		if(!canPlaceBlockAt(world, x, y, z)) {
			if(world.getBlock(x, y, z) == this) {
				dropBlockAsItem(world, x, y, z, world.getBlockMetadata(x, y, z), 0);
				world.setBlockToAir(x, y, z);
			}
			return false;
		}
		int m = world.getBlockMetadata(x, y, z);
		boolean detached = false;
		if(!world.isSideSolid(x - 1, y, z, ForgeDirection.EAST, true) && m == 1) detached = true;
		if(!world.isSideSolid(x + 1, y, z, ForgeDirection.WEST, true) && m == 2) detached = true;
		if(!world.isSideSolid(x, y, z - 1, ForgeDirection.SOUTH, true) && m == 3) detached = true;
		if(!world.isSideSolid(x, y, z + 1, ForgeDirection.NORTH, true) && m == 4) detached = true;
		if(!canPlaceOnTop(world, x, y - 1, z) && m == 5) detached = true;
		if(detached) {
			dropBlockAsItem(world, x, y, z, m, 0);
			world.setBlockToAir(x, y, z);
			return false;
		}
		return true;
	}

	@Override
	public MovingObjectPosition collisionRayTrace(World world, int x, int y, int z, Vec3 start, Vec3 end) {
		int m = world.getBlockMetadata(x, y, z) & 7;
		float f = 0.15F;
		if(m == 1) {
			setBlockBounds(0.0F, 0.2F, 0.5F - f, f * 2.0F, 0.8F, 0.5F + f);
		} else if(m == 2) {
			setBlockBounds(1.0F - f * 2.0F, 0.2F, 0.5F - f, 1.0F, 0.8F, 0.5F + f);
		} else if(m == 3) {
			setBlockBounds(0.5F - f, 0.2F, 0.0F, 0.5F + f, 0.8F, f * 2.0F);
		} else if(m == 4) {
			setBlockBounds(0.5F - f, 0.2F, 1.0F - f * 2.0F, 0.5F + f, 0.8F, 1.0F);
		} else {
			f = 0.1F;
			setBlockBounds(0.5F - f, 0.0F, 0.5F - f, 0.5F + f, 0.6F, 0.5F + f);
		}
		return super.collisionRayTrace(world, x, y, z, start, end);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void randomDisplayTick(World world, int x, int y, int z, Random rand) {
		if(rand.nextInt(3) != 0) return;
		int m = world.getBlockMetadata(x, y, z);
		double px = (double) x + 0.5D;
		double py = (double) y + 0.70D;
		double pz = (double) z + 0.5D;
		double dy = 0.22D;
		double dh = 0.27D;
		if(m == 1) {
			px -= dh; py += dy;
		} else if(m == 2) {
			px += dh; py += dy;
		} else if(m == 3) {
			pz -= dh; py += dy;
		} else if(m == 4) {
			pz += dh; py += dy;
		}
		// 轻微青绿色化学冷光微粒（不冒火、不产生浓烟）
		world.spawnParticle("reddust", px, py, pz, -0.75D, 0.95D, 0.72D);
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.AQUA + StatCollector.translateToLocal("tile.acid_glowstick.desc1"));
		list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("tile.acid_glowstick.desc2"));
	}
}
