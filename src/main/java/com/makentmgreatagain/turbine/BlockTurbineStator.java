package com.makentmgreatagain.turbine;

import java.util.List;
import java.util.Locale;

import com.hbm.blocks.ILookOverlay;
import com.hbm.blocks.ITooltipProvider;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.items.machine.IItemFluidIdentifier;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.ModCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent.Pre;

/**
 * 模块化蒸汽涡轮发电机定子主控（metadata 0 = 铜 / 1 = 金 / 2 = BSCCO 超导）。
 */
public class BlockTurbineStator extends BlockContainer implements ILookOverlay, ITooltipProvider {

	public static final String[] NAMES = { "copper", "gold", "bscco" };

	public static class ItemBlockStator extends ItemBlockTurbineMeta {
		public ItemBlockStator(net.minecraft.block.Block block) { super(block, NAMES); }
	}

	@SideOnly(Side.CLIENT)
	private IIcon[] icons;

	public BlockTurbineStator() {
		super(Material.iron);
		setBlockName("mturbine_stator");
		setHardness(6.0F);
		setResistance(20.0F);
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
	public TileEntity createNewTileEntity(World world, int meta) {
		return new TileEntityModularTurbineCore();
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
			this.icons[i] = reg.registerIcon("makentmgreatagain:mturbine_stator_" + NAMES[i]);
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
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player,
			int side, float hitX, float hitY, float hitZ) {
		TileEntity te = world.getTileEntity(x, y, z);
		if(!(te instanceof TileEntityModularTurbineCore)) return false;
		TileEntityModularTurbineCore core = (TileEntityModularTurbineCore) te;

		ItemStack held = player != null ? player.getHeldItem() : null;
		if(held != null && held.getItem() instanceof IItemFluidIdentifier) {
			if(world.isRemote) return true;
			FluidType selected = ((IItemFluidIdentifier) held.getItem()).getType(world, x, y, z, held);
			core.setSteamType(selected, player);
			return true;
		}
		if(!world.isRemote) {
			core.requestRescan();
		}
		return true;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void printHook(Pre event, World world, int x, int y, int z) {
		TileEntity te = world.getTileEntity(x, y, z);
		if(!(te instanceof TileEntityModularTurbineCore)) return;
		ILookOverlay.printGeneric(event, I18nUtil.resolveKey("mnga.mturbine.name"), 0xffff00, 0x404000,
				((TileEntityModularTurbineCore) te).buildHudLines());
	}

	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		ModularTurbineMath.StatorSpec spec = ModularTurbineMath.getStator(stack.getItemDamage());
		list.add(EnumChatFormatting.GOLD + I18nUtil.resolveKey("mnga.mturbine.stator.cap",
				String.format(Locale.US, "%,d", spec.maxPowerPerTick),
				Integer.valueOf((int) Math.round(spec.effMult * 100.0D))));
		list.add(EnumChatFormatting.GRAY + I18nUtil.resolveKey("tile.mturbine_stator.desc"));
	}
}
