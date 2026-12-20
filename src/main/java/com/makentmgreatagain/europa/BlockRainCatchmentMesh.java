package com.makentmgreatagain.europa;

import com.hbm.render.block.ct.CTStitchReceiver;
import com.hbm.render.block.ct.IBlockCT;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 导流集雨网板（3/16 格厚，顶部与 1×1 方块顶面齐平，无 TileEntity 零性能开销）：
 * <ul>
 *   <li>顶面与「酸雨核心集液器」共用 HBM 连接纹理（CTM），铺成一片后自动融合外框；</li>
 *   <li>玩家可在网板与核心集液器顶面平稳行走，板下留空 13/16 格便于走管道与电缆；</li>
 *   <li>与核心集液器同层水平相连即可扩大集雨面积（每块露天网板 +12 mB/s，单台最多 48 块）。</li>
 * </ul>
 */
public class BlockRainCatchmentMesh extends Block implements IBlockCT {

	public static final float MIN_Y = 0.8125F;
	public static final float MAX_Y = 1.0F;

	@SideOnly(Side.CLIENT) private IIcon iconTop;
	@SideOnly(Side.CLIENT) private IIcon iconSide;
	@SideOnly(Side.CLIENT) private IIcon iconBottom;
	@SideOnly(Side.CLIENT) public CTStitchReceiver recTop;

	public BlockRainCatchmentMesh() {
		super(Material.iron);
		setBlockName("rain_catchment_mesh");
		setBlockTextureName(MakeNTMGreatAgain.MODID + ":rain_mesh_top");
		setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		setHardness(3.0F);
		setResistance(18.0F);
		setStepSound(soundTypeMetal);
		setHarvestLevel("pickaxe", 1);
		setBlockBounds(0.0F, MIN_Y, 0.0F, 1.0F, MAX_Y, 1.0F);
		setLightOpacity(0);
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
	public boolean isSideSolid(IBlockAccess world, int x, int y, int z, ForgeDirection side) {
		return side == ForgeDirection.UP;
	}

	/** 不再修改全局单例的 minY/maxY，避免物品渲染污染已放置网板的碰撞箱与选中框（物品居中偏移由 RenderRainCollectorBlock 处理）。 */
	@Override
	public void setBlockBoundsForItemRender() {
		setBlockBounds(0.0F, MIN_Y, 0.0F, 1.0F, MAX_Y, 1.0F);
	}

	@Override
	public void setBlockBoundsBasedOnState(IBlockAccess world, int x, int y, int z) {
		setBlockBounds(0.0F, MIN_Y, 0.0F, 1.0F, MAX_Y, 1.0F);
	}

	@Override
	public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
		return AxisAlignedBB.getBoundingBox(
				x, y + MIN_Y, z,
				x + 1.0D, y + MAX_Y, z + 1.0D);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public AxisAlignedBB getSelectedBoundingBoxFromPool(World world, int x, int y, int z) {
		return AxisAlignedBB.getBoundingBox(
				x, y + MIN_Y, z,
				x + 1.0D, y + MAX_Y, z + 1.0D);
	}

	@Override
	public int getRenderType() {
		return BlockAcidRainCollector.renderID;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		this.iconTop = reg.registerIcon(MakeNTMGreatAgain.MODID + ":rain_mesh_top");
		this.iconSide = reg.registerIcon(MakeNTMGreatAgain.MODID + ":rain_mesh_side");
		this.iconBottom = reg.registerIcon(MakeNTMGreatAgain.MODID + ":rain_mesh_bottom");
		this.blockIcon = this.iconTop;
		this.recTop = IBlockCT.primeReceiver(reg, this.iconTop.getIconName(), this.iconTop);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int meta) {
		if(side == 1) return this.iconTop != null ? this.iconTop : this.blockIcon;
		if(side == 0) return this.iconBottom != null ? this.iconBottom : this.blockIcon;
		return this.iconSide != null ? this.iconSide : this.blockIcon;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon[] getFragments(IBlockAccess world, int x, int y, int z, int side) {
		return this.recTop != null ? this.recTop.fragCache : null;
	}

	@Override
	public boolean canConnect(IBlockAccess world, int x, int y, int z, Block block) {
		return block == this || block instanceof BlockAcidRainCollector;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public boolean shouldSideBeRendered(IBlockAccess world, int x, int y, int z, int side) {
		if(side >= 2) {
			Block neighbor = world.getBlock(x, y, z);
			if(neighbor == this || neighbor instanceof BlockAcidRainCollector) {
				return false;
			}
		}
		return super.shouldSideBeRendered(world, x, y, z, side);
	}
}
