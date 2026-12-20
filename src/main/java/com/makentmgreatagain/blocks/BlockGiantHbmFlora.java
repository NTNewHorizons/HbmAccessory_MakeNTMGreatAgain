package com.makentmgreatagain.blocks;

import java.util.ArrayList;
import java.util.List;

import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * 金坷垃巨型 HBM 植物方块族（仅占 2 个方块 ID：茎干方块 + 叶簇/花冠方块）：
 * <ul>
 *   <li>巨型大麻（{@code hemp}）：粗壮纤维茎 + 锯齿掌状叶簇，破坏掉落 HBM 大麻；</li>
 *   <li>巨型芥子柳（{@code willow}）：深褐红镉木干 + 炽烈橙红垂柳叶，破坏掉落芥子柳叶与少量幼苗；</li>
 *   <li>巨型毛地黄（{@code foxglove}）：浓绿肉质花茎 + 斑点玫粉紫铃瓣 + 微光鹅黄花蕊，破坏掉落毛地黄；</li>
 *   <li>巨型烟草（{@code tobacco}）：青绿粗壮烟梗 + 金脉阔烟叶，破坏掉落烟草与少量烟叶；</li>
 *   <li>巨型颠茄（{@code nightshade}）：紫脉暗绿毒茎 + 幽紫毒花黑果簇，破坏掉落颠茄。</li>
 * </ul>
 */
public final class BlockGiantHbmFlora {

	private BlockGiantHbmFlora() {}

	// ==================== 茎干元数据 (0..4) ====================
	public static final int STEM_HEMP       = 0;
	public static final int STEM_WILLOW     = 1;
	public static final int STEM_FOXGLOVE   = 2;
	public static final int STEM_TOBACCO    = 3;
	public static final int STEM_NIGHTSHADE = 4;

	public static final String[] STEM_KEYS = new String[] {
		"hemp", "willow", "foxglove", "tobacco", "nightshade"
	};

	// ==================== 叶簇 / 花冠元数据 (0..5) ====================
	public static final int CANOPY_HEMP            = 0;
	public static final int CANOPY_WILLOW          = 1;
	public static final int CANOPY_FOXGLOVE_PETAL  = 2;
	public static final int CANOPY_FOXGLOVE_STAMEN = 3;
	public static final int CANOPY_TOBACCO         = 4;
	public static final int CANOPY_NIGHTSHADE      = 5;

	public static final String[] CANOPY_KEYS = new String[] {
		"hemp_leaf", "willow_leaf", "foxglove_petal", "foxglove_stamen", "tobacco_leaf", "nightshade_blossom"
	};

	// ==================== 巨型植物茎干方块 ====================

	public static class BlockGiantPlantStem extends Block {

		@SideOnly(Side.CLIENT)
		private IIcon[] sideIcons;
		@SideOnly(Side.CLIENT)
		private IIcon[] topIcons;

		public BlockGiantPlantStem() {
			super(Material.wood);
			this.setBlockName("giant_plant_stem");
			this.setHardness(0.75F);
			this.setResistance(2.5F);
			this.setStepSound(Block.soundTypeWood);
			this.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		}

		public static String getKey(int meta) {
			return (meta >= 0 && meta < STEM_KEYS.length) ? STEM_KEYS[meta] : STEM_KEYS[0];
		}

		@Override
		@SideOnly(Side.CLIENT)
		public void registerBlockIcons(IIconRegister reg) {
			this.sideIcons = new IIcon[STEM_KEYS.length];
			this.topIcons = new IIcon[STEM_KEYS.length];
			for(int i = 0; i < STEM_KEYS.length; i++) {
				this.sideIcons[i] = reg.registerIcon(MakeNTMGreatAgain.MODID + ":giant_stem_" + STEM_KEYS[i] + "_side");
				this.topIcons[i] = reg.registerIcon(MakeNTMGreatAgain.MODID + ":giant_stem_" + STEM_KEYS[i] + "_top");
			}
			this.blockIcon = this.sideIcons[0];
		}

		@Override
		@SideOnly(Side.CLIENT)
		public IIcon getIcon(int side, int meta) {
			int idx = (meta >= 0 && meta < STEM_KEYS.length) ? meta : 0;
			if(side == 0 || side == 1) {
				return (this.topIcons != null && this.topIcons[idx] != null) ? this.topIcons[idx] : this.blockIcon;
			}
			return (this.sideIcons != null && this.sideIcons[idx] != null) ? this.sideIcons[idx] : this.blockIcon;
		}

		@Override
		protected boolean canSilkHarvest() {
			return true;
		}

		@Override
		public int damageDropped(int meta) {
			return (meta >= 0 && meta < STEM_KEYS.length) ? meta : 0;
		}

		@Override
		public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int meta, int fortune) {
			ArrayList<ItemStack> drops = new ArrayList<ItemStack>(1);
			drops.add(new ItemStack(this, 1, damageDropped(meta)));
			return drops;
		}

		@Override
		@SideOnly(Side.CLIENT)
		@SuppressWarnings({ "rawtypes", "unchecked" })
		public void getSubBlocks(Item item, CreativeTabs tab, List list) {
			for(int i = 0; i < STEM_KEYS.length; i++) {
				list.add(new ItemStack(item, 1, i));
			}
		}
	}

	public static class ItemGiantPlantStem extends ItemBlock {

		public ItemGiantPlantStem(Block block) {
			super(block);
			this.setHasSubtypes(true);
			this.setMaxDamage(0);
		}

		@Override
		public int getMetadata(int damage) {
			return (damage >= 0 && damage < STEM_KEYS.length) ? damage : 0;
		}

		@Override
		public String getUnlocalizedName(ItemStack stack) {
			int meta = stack != null ? stack.getItemDamage() : 0;
			return "tile.giant_plant_stem." + BlockGiantPlantStem.getKey(meta);
		}
	}

	// ==================== 巨型植物叶簇 / 花冠方块 ====================

	public static class BlockGiantPlantCanopy extends Block {

		@SideOnly(Side.CLIENT)
		private IIcon[] icons;

		public BlockGiantPlantCanopy() {
			super(Material.leaves);
			this.setBlockName("giant_plant_canopy");
			this.setHardness(0.25F);
			this.setResistance(0.6F);
			this.setLightOpacity(1);
			this.setStepSound(Block.soundTypeGrass);
			this.setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		}

		public static String getKey(int meta) {
			return (meta >= 0 && meta < CANOPY_KEYS.length) ? CANOPY_KEYS[meta] : CANOPY_KEYS[0];
		}

		private static boolean isSolidPetalMeta(int meta) {
			return meta == CANOPY_FOXGLOVE_PETAL || meta == CANOPY_FOXGLOVE_STAMEN;
		}

		@Override
		@SideOnly(Side.CLIENT)
		public void registerBlockIcons(IIconRegister reg) {
			this.icons = new IIcon[CANOPY_KEYS.length];
			for(int i = 0; i < CANOPY_KEYS.length; i++) {
				this.icons[i] = reg.registerIcon(MakeNTMGreatAgain.MODID + ":giant_canopy_" + CANOPY_KEYS[i]);
			}
			this.blockIcon = this.icons[0];
		}

		@Override
		@SideOnly(Side.CLIENT)
		public IIcon getIcon(int side, int meta) {
			if(this.icons == null || this.icons.length == 0) return this.blockIcon;
			int idx = (meta >= 0 && meta < this.icons.length) ? meta : 0;
			return this.icons[idx] != null ? this.icons[idx] : this.blockIcon;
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
		@SideOnly(Side.CLIENT)
		public boolean shouldSideBeRendered(IBlockAccess world, int x, int y, int z, int side) {
			if(world != null && side >= 0 && side < 6) {
				// 计算自身坐标：shouldSideBeRendered 传入的 (x, y, z) 是相邻方块坐标
				int sx = x - net.minecraft.util.Facing.offsetsXForSide[side];
				int sy = y - net.minecraft.util.Facing.offsetsYForSide[side];
				int sz = z - net.minecraft.util.Facing.offsetsZForSide[side];
				int selfMeta = world.getBlockMetadata(sx, sy, sz);

				if(isSolidPetalMeta(selfMeta)) {
					Block neighbor = world.getBlock(x, y, z);
					if(neighbor == this && world.getBlockMetadata(x, y, z) == selfMeta) {
						return false;
					}
				}
			}
			return super.shouldSideBeRendered(world, x, y, z, side);
		}

		@Override
		public int getLightValue(IBlockAccess world, int x, int y, int z) {
			if(world == null) return 0;
			int meta = world.getBlockMetadata(x, y, z);
			if(meta == CANOPY_FOXGLOVE_STAMEN) return 9;
			if(meta == CANOPY_WILLOW) return 4;
			return 0;
		}

		@Override
		protected boolean canSilkHarvest() {
			return true;
		}

		@Override
		public int damageDropped(int meta) {
			return (meta >= 0 && meta < CANOPY_KEYS.length) ? meta : 0;
		}

		@Override
		public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int meta, int fortune) {
			ArrayList<ItemStack> drops = new ArrayList<ItemStack>(1);
			drops.add(new ItemStack(this, 1, damageDropped(meta)));
			return drops;
		}

		@Override
		@SideOnly(Side.CLIENT)
		@SuppressWarnings({ "rawtypes", "unchecked" })
		public void getSubBlocks(Item item, CreativeTabs tab, List list) {
			for(int i = 0; i < CANOPY_KEYS.length; i++) {
				list.add(new ItemStack(item, 1, i));
			}
		}
	}

	public static class ItemGiantPlantCanopy extends ItemBlock {

		public ItemGiantPlantCanopy(Block block) {
			super(block);
			this.setHasSubtypes(true);
			this.setMaxDamage(0);
		}

		@Override
		public int getMetadata(int damage) {
			return (damage >= 0 && damage < CANOPY_KEYS.length) ? damage : 0;
		}

		@Override
		public String getUnlocalizedName(ItemStack stack) {
			int meta = stack != null ? stack.getItemDamage() : 0;
			return "tile.giant_plant_canopy." + BlockGiantPlantCanopy.getKey(meta);
		}
	}
}
