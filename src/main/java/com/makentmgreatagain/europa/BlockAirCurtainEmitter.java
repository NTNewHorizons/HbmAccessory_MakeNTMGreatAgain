package com.makentmgreatagain.europa;

import java.util.ArrayList;
import java.util.List;

import com.hbm.blocks.ILookOverlay;
import com.hbm.blocks.ITooltipProvider;
import com.hbm.render.block.ct.CT;
import com.hbm.render.block.ct.CTStitchReceiver;
import com.hbm.render.block.ct.IBlockCT;
import com.hbm.util.BobMathUtil;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;

import api.hbm.block.IToolable;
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
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.util.StatCollector;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent.Pre;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 正压工业风幕发生器（1×1×1，支持 6 向自由朝向、HBM 连接纹理、任意并排堆叠与相邻导通供电）：
 * <ul>
 *   <li>Metadata 低 3 位 ({@code meta & 7}) = 出风方向（{@link ForgeDirection} 0..5：下/上/北/南/西/东）；</li>
 *   <li>Metadata 第 4 位 ({@code meta & 8}) = 通电运行标志（驱动外壳指示灯与出风口发光槽）；</li>
 *   <li>右键贴在已有风幕发生器侧面放置时自动继承其出风方向，单排/整面拼接顺滑无误转；</li>
 *   <li>手持螺丝刀右键可循环切换出风方向，给红石信号可临时关闭风幕并停止耗电。</li>
 * </ul>
 */
public class BlockAirCurtainEmitter extends BlockContainer
		implements IBlockCT, ILookOverlay, ITooltipProvider, IEnergyConnectorBlock, IToolable {

	@SideOnly(Side.CLIENT) private IIcon iconBodyOff;
	@SideOnly(Side.CLIENT) private IIcon iconBodyOn;
	@SideOnly(Side.CLIENT) private IIcon iconNozzleOff;
	@SideOnly(Side.CLIENT) private IIcon iconNozzleOn;

	@SideOnly(Side.CLIENT) public CTStitchReceiver recBodyOff;
	@SideOnly(Side.CLIENT) public CTStitchReceiver recBodyOn;
	@SideOnly(Side.CLIENT) public CTStitchReceiver recNozzleOff;
	@SideOnly(Side.CLIENT) public CTStitchReceiver recNozzleOn;

	public BlockAirCurtainEmitter() {
		super(Material.iron);
		setBlockName("air_curtain_emitter");
		setBlockTextureName(MakeNTMGreatAgain.MODID + ":air_curtain_emitter_on");
		setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		setHardness(5.0F);
		setResistance(25.0F);
		setStepSound(soundTypeMetal);
		setHarvestLevel("pickaxe", 2);
	}

	@Override
	public int getRenderType() {
		return CT.renderID;
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		return new TileEntityAirCurtainEmitter();
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		this.iconBodyOff = reg.registerIcon(MakeNTMGreatAgain.MODID + ":air_curtain_emitter_off");
		this.iconBodyOn = reg.registerIcon(MakeNTMGreatAgain.MODID + ":air_curtain_emitter_on");
		this.iconNozzleOff = reg.registerIcon(MakeNTMGreatAgain.MODID + ":air_curtain_nozzle_off");
		this.iconNozzleOn = reg.registerIcon(MakeNTMGreatAgain.MODID + ":air_curtain_nozzle_on");
		this.blockIcon = this.iconBodyOn;

		this.recBodyOff = IBlockCT.primeReceiver(reg, this.iconBodyOff.getIconName(), this.iconBodyOff);
		this.recBodyOn = IBlockCT.primeReceiver(reg, this.iconBodyOn.getIconName(), this.iconBodyOn);
		this.recNozzleOff = IBlockCT.primeReceiver(reg, this.iconNozzleOff.getIconName(), this.iconNozzleOff);
		this.recNozzleOn = IBlockCT.primeReceiver(reg, this.iconNozzleOn.getIconName(), this.iconNozzleOn);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int meta) {
		// 物品栏/掉落物预览：正面与底面展示出风口百叶，其余面展示工业钢壳与指示灯
		if(side == 0 || side == 3) {
			return this.iconNozzleOn != null ? this.iconNozzleOn : this.blockIcon;
		}
		return this.iconBodyOn != null ? this.iconBodyOn : this.blockIcon;
	}

	@Override
	public IIcon[] getFragments(IBlockAccess world, int x, int y, int z, int side) {
		int meta = world.getBlockMetadata(x, y, z);
		int blowDir = meta & 7;
		boolean active = (meta & 8) != 0;
		if(side == blowDir) {
			return active ? recNozzleOn.fragCache : recNozzleOff.fragCache;
		}
		return active ? recBodyOn.fragCache : recBodyOff.fragCache;
	}

	@Override
	public boolean canConnect(IBlockAccess world, int x, int y, int z, Block block) {
		return block == this;
	}

	/** 除出风口外其余 5 面均可连接 HBM 电缆（相邻风幕发生器内部经 UNINOS 自动导通供电）。 */
	@Override
	public boolean canConnect(IBlockAccess world, int x, int y, int z, ForgeDirection dir) {
		if(dir == null || dir == ForgeDirection.UNKNOWN) return false;
		int blowDir = world.getBlockMetadata(x, y, z) & 7;
		return dir.ordinal() != blowDir;
	}

	@Override
	public int onBlockPlaced(World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ, int meta) {
		ForgeDirection clickedFace = ForgeDirection.getOrientation(side);
		int ax = x - clickedFace.offsetX;
		int ay = y - clickedFace.offsetY;
		int az = z - clickedFace.offsetZ;
		if(ay >= 0 && ay <= 255 && world.getBlock(ax, ay, az) == this) {
			// 紧贴已有风幕发生器侧面延展堆叠时，自动继承其出风方向
			return world.getBlockMetadata(ax, ay, az) & 7;
		}
		return side & 7;
	}

	@Override
	public void onNeighborBlockChange(World world, int x, int y, int z, Block neighbor) {
		super.onNeighborBlockChange(world, x, y, z, neighbor);
		if(world.isRemote) return;
		TileEntity te = world.getTileEntity(x, y, z);
		if(te instanceof TileEntityAirCurtainEmitter) {
			((TileEntityAirCurtainEmitter) te).requestImmediateSync();
		}
	}

	@Override
	public void breakBlock(World world, int x, int y, int z, Block block, int meta) {
		if(!world.isRemote) {
			TileEntity te = world.getTileEntity(x, y, z);
			if(te instanceof TileEntityAirCurtainEmitter) {
				((TileEntityAirCurtainEmitter) te).retractCurtain(meta & 7);
			}
		}
		super.breakBlock(world, x, y, z, block, meta);
	}

	@Override
	public boolean onScrew(World world, EntityPlayer player, int x, int y, int z, int side,
			float fX, float fY, float fZ, ToolType tool) {
		if(tool != ToolType.SCREWDRIVER) return false;
		if(world.isRemote) return true;

		int meta = world.getBlockMetadata(x, y, z);
		int oldDir = meta & 7;
		int newDir = (oldDir + 1) % 6;

		TileEntity te = world.getTileEntity(x, y, z);
		if(te instanceof TileEntityAirCurtainEmitter) {
			((TileEntityAirCurtainEmitter) te).retractCurtain(oldDir);
		}
		world.setBlockMetadataWithNotify(x, y, z, newDir | (meta & 8), 3);
		if(te instanceof TileEntityAirCurtainEmitter) {
			((TileEntityAirCurtainEmitter) te).rebuildPowerPorts();
			((TileEntityAirCurtainEmitter) te).requestImmediateSync();
		}
		world.notifyBlocksOfNeighborChange(x, y, z, this);
		world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "random.click", 0.6F, 1.25F);
		if(player != null) {
			ChatComponentTranslation msg = new ChatComponentTranslation(
					"mnga.air_curtain.dir_changed",
					new ChatComponentTranslation(getDirLangKey(newDir)));
			msg.getChatStyle().setColor(EnumChatFormatting.AQUA);
			player.addChatMessage(msg);
		}
		return true;
	}

	public static String getDirLangKey(int dirOrd) {
		switch(dirOrd & 7) {
		case 0: return "mnga.air_curtain.dir.down";
		case 1: return "mnga.air_curtain.dir.up";
		case 2: return "mnga.air_curtain.dir.north";
		case 3: return "mnga.air_curtain.dir.south";
		case 4: return "mnga.air_curtain.dir.west";
		case 5: return "mnga.air_curtain.dir.east";
		default: return "mnga.air_curtain.dir.down";
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void printHook(Pre event, World world, int x, int y, int z) {
		TileEntity raw = world.getTileEntity(x, y, z);
		if(!(raw instanceof TileEntityAirCurtainEmitter)) return;
		TileEntityAirCurtainEmitter te = (TileEntityAirCurtainEmitter) raw;
		int meta = world.getBlockMetadata(x, y, z);
		int dirOrd = meta & 7;

		List<String> text = new ArrayList<String>();
		EnumChatFormatting pCol = te.power >= TileEntityAirCurtainEmitter.POWER_PER_TICK
				? EnumChatFormatting.GREEN : EnumChatFormatting.RED;
		text.add(pCol + I18nUtil.resolveKey("mnga.air_curtain.hud.power") + ": "
				+ BobMathUtil.getShortNumber(te.power) + "/" + BobMathUtil.getShortNumber(TileEntityAirCurtainEmitter.MAX_POWER) + " HE"
				+ EnumChatFormatting.GRAY + " (" + TileEntityAirCurtainEmitter.POWER_PER_TICK + " HE/t)");

		if(te.redstoneDisabled) {
			text.add(EnumChatFormatting.YELLOW + I18nUtil.resolveKey("mnga.air_curtain.hud.redstone_off"));
		} else if(te.isActive) {
			text.add(EnumChatFormatting.AQUA + I18nUtil.resolveKey("mnga.air_curtain.hud.active",
					Integer.valueOf(te.projectedLength), Integer.valueOf(TileEntityAirCurtainEmitter.MAX_RANGE)));
		} else {
			text.add(EnumChatFormatting.RED + I18nUtil.resolveKey("mnga.air_curtain.hud.no_power"));
		}

		text.add(EnumChatFormatting.GRAY + I18nUtil.resolveKey("mnga.air_curtain.hud.dir",
				I18nUtil.resolveKey(getDirLangKey(dirOrd))));

		ILookOverlay.printGeneric(event, I18nUtil.resolveKey(getUnlocalizedName() + ".name"), 0x4CE0D2, 0x0E3A3E, text);
	}

	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.AQUA + StatCollector.translateToLocal("tile.air_curtain_emitter.desc1"));
		list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("tile.air_curtain_emitter.desc2"));
	}
}
