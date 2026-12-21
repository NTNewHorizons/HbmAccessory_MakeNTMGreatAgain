package com.makentmgreatagain.turbine;

import java.util.List;

import com.hbm.blocks.ILookOverlay;
import com.hbm.blocks.ITooltipProvider;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.items.machine.IItemFluidIdentifier;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.ModCreativeTabs;

import api.hbm.energymk2.IEnergyConnectorBlock;
import api.hbm.fluidmk2.IFluidConnectorBlockMK2;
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
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 模块化蒸汽涡轮端口（metadata 0 = 进汽口 / 1 = 排汽口 / 2 = 供电口）。
 *
 * <p>显式实现 {@link IEnergyConnectorBlock} 与 {@link IFluidConnectorBlockMK2}，
 * 确保 HBM 电缆与流体管道在客户端与服务端均精确贴合接口面。</p>
 */
public class BlockTurbinePort extends BlockContainer
		implements ILookOverlay, ITooltipProvider, IEnergyConnectorBlock, IFluidConnectorBlockMK2 {

	public static final String[] NAMES = { "inlet", "exhaust", "power" };

	public static class ItemBlockPort extends ItemBlockTurbineMeta {
		public ItemBlockPort(net.minecraft.block.Block block) { super(block, NAMES); }
	}

	@SideOnly(Side.CLIENT)
	private IIcon[] icons;

	public BlockTurbinePort() {
		super(Material.iron);
		setBlockName("mturbine_port");
		setHardness(5.0F);
		setResistance(15.0F);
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
		return new TileEntityModularTurbinePort();
	}

	@Override
	public boolean canConnect(IBlockAccess world, int x, int y, int z, ForgeDirection dir) {
		return world != null && dir != ForgeDirection.UNKNOWN && world.getBlockMetadata(x, y, z) == 2;
	}

	@Override
	public boolean canConnect(FluidType type, IBlockAccess world, int x, int y, int z, ForgeDirection dir) {
		if(world == null || dir == ForgeDirection.UNKNOWN) return false;
		int meta = world.getBlockMetadata(x, y, z);
		if(meta != 0 && meta != 1) return false;
		TileEntity te = world.getTileEntity(x, y, z);
		if(!(te instanceof TileEntityModularTurbinePort)) return false;
		return ((TileEntityModularTurbinePort) te).canConnect(type, dir);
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
			this.icons[i] = reg.registerIcon("makentmgreatagain:mturbine_port_" + NAMES[i]);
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
		ItemStack held = player != null ? player.getHeldItem() : null;
		if(held != null && held.getItem() instanceof IItemFluidIdentifier) {
			if(world.isRemote) return true;
			TileEntity te = world.getTileEntity(x, y, z);
			if(te instanceof TileEntityModularTurbinePort) {
				TileEntityModularTurbineCore core = ((TileEntityModularTurbinePort) te).getTurbineCore();
				if(core != null) {
					FluidType selected = ((IItemFluidIdentifier) held.getItem()).getType(world, x, y, z, held);
					core.setSteamType(selected, player);
					return true;
				}
			}
		}
		return false;
	}

	@Override
	public boolean hasComparatorInputOverride() {
		return true;
	}

	@Override
	public int getComparatorInputOverride(World world, int x, int y, int z, int side) {
		TileEntity te = world.getTileEntity(x, y, z);
		if(!(te instanceof TileEntityModularTurbinePort)) return 0;
		TileEntityModularTurbineCore core = ((TileEntityModularTurbinePort) te).getTurbineCore();
		return core != null ? core.getComparatorValue() : 0;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void printHook(Pre event, World world, int x, int y, int z) {
		TileEntity te = world.getTileEntity(x, y, z);
		TileEntityModularTurbineCore core = (te instanceof TileEntityModularTurbinePort)
				? ((TileEntityModularTurbinePort) te).getTurbineCore()
				: TileEntityModularTurbineCore.findClientCoreContaining(world, x, y, z);
		if(core == null) return;
		ILookOverlay.printGeneric(event, I18nUtil.resolveKey("mnga.mturbine.name"), 0xffff00, 0x404000, core.buildHudLines());
	}

	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		int meta = stack.getItemDamage();
		if(meta == 0) {
			list.add(EnumChatFormatting.AQUA + I18nUtil.resolveKey("tile.mturbine_port.inlet.desc"));
		} else if(meta == 1) {
			list.add(EnumChatFormatting.BLUE + I18nUtil.resolveKey("tile.mturbine_port.exhaust.desc"));
		} else {
			list.add(EnumChatFormatting.GOLD + I18nUtil.resolveKey("tile.mturbine_port.power.desc"));
		}
	}
}
