package com.makentmgreatagain.europa;

import java.util.ArrayList;
import java.util.List;

import com.hbm.blocks.ILookOverlay;
import com.hbm.blocks.ITooltipProvider;
import com.hbm.render.block.ct.CTStitchReceiver;
import com.hbm.render.block.ct.IBlockCT;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;

import api.hbm.energymk2.IEnergyConnectorBlock;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.util.StatCollector;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent.Pre;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 酸雨核心集液器（1×1×1 工业主体方块）：
 * <ul>
 *   <li>顶面与「导流集雨网板」共用 CTM 连接纹理；四面统一为工业视液槽钢壳（空/储液双态）；底面为标准 HBM 接口（流体输出 + 可选供电）；</li>
 *   <li>欧罗巴维度收集酸雨，其他维度收集淡水；免疫欧罗巴酸雨与强风暴破坏；</li>
 *   <li>底部接 HBM 流体管道自动输出，底部接电后可在欧罗巴强风暴期启用静电集雾 2.5 倍增产。</li>
 * </ul>
 */
public class BlockAcidRainCollector extends BlockContainer
		implements IBlockCT, ILookOverlay, ITooltipProvider, IEnergyConnectorBlock {

	/** 客户端在 ClientProxy 中分配，保存在公共方块类上避免专用服务端加载客户端渲染类。 */
	public static int renderID = -1;

	@SideOnly(Side.CLIENT) private IIcon iconTop;
	@SideOnly(Side.CLIENT) private IIcon iconSideDry;
	@SideOnly(Side.CLIENT) private IIcon iconSideWet;
	@SideOnly(Side.CLIENT) private IIcon iconBottom;
	@SideOnly(Side.CLIENT) public CTStitchReceiver recTop;

	public BlockAcidRainCollector() {
		super(Material.iron);
		setBlockName("acid_rain_collector");
		setBlockTextureName(MakeNTMGreatAgain.MODID + ":rain_collector_side_dry");
		setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		setHardness(5.0F);
		setResistance(25.0F);
		setStepSound(soundTypeMetal);
		setHarvestLevel("pickaxe", 2);
	}

	@Override
	public int getRenderType() {
		return renderID;
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		return new TileEntityAcidRainCollector();
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		this.iconTop = reg.registerIcon(MakeNTMGreatAgain.MODID + ":rain_mesh_top");
		this.iconSideDry = reg.registerIcon(MakeNTMGreatAgain.MODID + ":rain_collector_side_dry");
		this.iconSideWet = reg.registerIcon(MakeNTMGreatAgain.MODID + ":rain_collector_side_wet");
		this.iconBottom = reg.registerIcon(MakeNTMGreatAgain.MODID + ":rain_collector_bottom");
		this.blockIcon = this.iconSideDry;
		this.recTop = IBlockCT.primeReceiver(reg, this.iconTop.getIconName(), this.iconTop);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int meta) {
		if(side == 1) return this.iconTop != null ? this.iconTop : this.blockIcon;
		if(side == 0) return this.iconBottom != null ? this.iconBottom : this.blockIcon;
		return (meta & 1) != 0
				? (this.iconSideWet != null ? this.iconSideWet : this.blockIcon)
				: (this.iconSideDry != null ? this.iconSideDry : this.blockIcon);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon[] getFragments(IBlockAccess world, int x, int y, int z, int side) {
		return this.recTop != null ? this.recTop.fragCache : null;
	}

	@Override
	public boolean canConnect(IBlockAccess world, int x, int y, int z, Block block) {
		return block == this || block instanceof BlockRainCatchmentMesh;
	}

	/** 仅底面接入 HBM 电缆（用于可选的风暴静电集雾增效）。 */
	@Override
	public boolean canConnect(IBlockAccess world, int x, int y, int z, ForgeDirection dir) {
		return dir == ForgeDirection.DOWN;
	}

	@Override
	public void onNeighborBlockChange(World world, int x, int y, int z, Block neighbor) {
		super.onNeighborBlockChange(world, x, y, z, neighbor);
		if(world.isRemote) return;
		TileEntity te = world.getTileEntity(x, y, z);
		if(te instanceof TileEntityAcidRainCollector) {
			((TileEntityAcidRainCollector) te).requestImmediateRescan();
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void printHook(Pre event, World world, int x, int y, int z) {
		TileEntity raw = world.getTileEntity(x, y, z);
		if(!(raw instanceof TileEntityAcidRainCollector)) return;
		TileEntityAcidRainCollector te = (TileEntityAcidRainCollector) raw;

		List<String> text = new ArrayList<String>();
		String fluidName = (te.tank != null && te.tank.getTankType() != null)
				? I18nUtil.resolveKey(te.tank.getTankType().getUnlocalizedName())
				: "-";
		int fill = te.tank != null ? te.tank.getFill() : 0;
		int maxFill = te.tank != null ? te.tank.getMaxFill() : TileEntityAcidRainCollector.TANK_CAPACITY;
		text.add(EnumChatFormatting.GREEN + fluidName + ": "
				+ EnumChatFormatting.WHITE + fill + " / " + maxFill + " mB");

		if(te.status == TileEntityAcidRainCollector.STATUS_HEAT_BLOCKED) {
			text.add(EnumChatFormatting.RED + I18nUtil.resolveKey("mnga.rain_collector.hud.heat_blocked"));
		} else if(te.status == TileEntityAcidRainCollector.STATUS_NO_SKY) {
			text.add(EnumChatFormatting.YELLOW + I18nUtil.resolveKey("mnga.rain_collector.hud.no_sky"));
		} else if(te.status == TileEntityAcidRainCollector.STATUS_STORM_BOOST) {
			text.add(EnumChatFormatting.AQUA + I18nUtil.resolveKey("mnga.rain_collector.hud.storm_boost",
					Integer.valueOf(te.lastRatePerSec)));
		} else if(te.status == TileEntityAcidRainCollector.STATUS_COLLECTING) {
			text.add(EnumChatFormatting.GREEN + I18nUtil.resolveKey("mnga.rain_collector.hud.collecting",
					Integer.valueOf(te.lastRatePerSec)));
		} else {
			text.add(EnumChatFormatting.GRAY + I18nUtil.resolveKey("mnga.rain_collector.hud.idle"));
		}

		text.add(EnumChatFormatting.GRAY + I18nUtil.resolveKey("mnga.rain_collector.hud.mesh",
				Integer.valueOf(te.exposedPanels),
				Integer.valueOf(te.connectedPanels),
				Integer.valueOf(TileEntityAcidRainCollector.MAX_MESH_PANELS)));

		ILookOverlay.printGeneric(event, I18nUtil.resolveKey(getUnlocalizedName() + ".name"), 0x7ED957, 0x16291A, text);
	}

	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.GREEN + StatCollector.translateToLocal("tile.acid_rain_collector.desc1"));
	}
}
