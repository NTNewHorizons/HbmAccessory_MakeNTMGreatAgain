package com.makentmgreatagain.turbine;

import java.util.List;

import com.hbm.blocks.ILookOverlay;
import com.hbm.blocks.ITooltipProvider;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.ModCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent.Pre;

/**
 * 模块化蒸汽涡轮叶片级方块（metadata 0..4：钢 / 钛 / 高速钢 / 锆钛合金 / CMB）。
 */
public class BlockTurbineBlade extends Block implements ILookOverlay, ITooltipProvider {

	public static final String[] NAMES = { "steel", "titanium", "durasteel", "zircaloy_ti", "cmb" };

	public static class ItemBlockBlade extends ItemBlockTurbineMeta {
		public ItemBlockBlade(Block block) { super(block, NAMES); }
	}

	@SideOnly(Side.CLIENT)
	private IIcon[] icons;

	public BlockTurbineBlade() {
		super(Material.iron);
		setBlockName("mturbine_blade");
		setHardness(4.5F);
		setResistance(12.0F);
		setStepSound(soundTypeMetal);
		setHarvestLevel("pickaxe", 2);
		setLightOpacity(0);
		setCreativeTab(ModCreativeTabs.TAB_MACHINES);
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
		// 成型后隐藏方块立方体表面（兼容 ChunkCache），改由 RenderModularTurbine 渲染内部 3D 旋转叶片
		int ox = x - net.minecraft.util.Facing.offsetsXForSide[side];
		int oy = y - net.minecraft.util.Facing.offsetsYForSide[side];
		int oz = z - net.minecraft.util.Facing.offsetsZForSide[side];
		if(TileEntityModularTurbineCore.findClientCoreForRender(world, ox, oy, oz) != null) {
			return false;
		}
		return super.shouldSideBeRendered(world, x, y, z, side);
	}

	@Override
	public int damageDropped(int meta) {
		return (meta >= 0 && meta < NAMES.length) ? meta : 0;
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void getSubBlocks(Item item, CreativeTabs tab, List list) {
		for(int i = 0; i < NAMES.length; i++) {
			list.add(new ItemStack(item, 1, i));
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		this.icons = new IIcon[NAMES.length];
		for(int i = 0; i < NAMES.length; i++) {
			this.icons[i] = reg.registerIcon("makentmgreatagain:mturbine_blade_" + NAMES[i]);
		}
		this.blockIcon = this.icons[0];
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int meta) {
		if(this.icons == null) return this.blockIcon;
		int idx = (meta >= 0 && meta < this.icons.length) ? meta : 0;
		return this.icons[idx];
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void printHook(Pre event, World world, int x, int y, int z) {
		TileEntityModularTurbineCore core = TileEntityModularTurbineCore.findClientCoreContaining(world, x, y, z);
		if(core == null) return;
		ILookOverlay.printGeneric(event, I18nUtil.resolveKey("mnga.mturbine.name"), 0xffff00, 0x404000, core.buildHudLines());
	}

	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		ModularTurbineMath.BladeSpec spec = ModularTurbineMath.getBlade(stack.getItemDamage());
		String maxSteam = I18nUtil.resolveKey(ModularTurbineMath.getSteamFluid(spec.maxSteamTier).getUnlocalizedName());
		list.add(EnumChatFormatting.AQUA + I18nUtil.resolveKey("mnga.mturbine.blade.flow",
				String.format(java.util.Locale.ROOT, "%.1f", spec.throughputMult),
				Integer.valueOf((int) Math.round(spec.effBase * 100.0D))));
		list.add(EnumChatFormatting.GRAY + I18nUtil.resolveKey("mnga.mturbine.blade.max_steam", maxSteam));
		if(spec.stormImmune) {
			list.add(EnumChatFormatting.GREEN + I18nUtil.resolveKey("mnga.mturbine.blade.acid_proof"));
		}
	}
}
