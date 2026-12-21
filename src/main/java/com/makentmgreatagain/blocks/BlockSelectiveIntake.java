package com.makentmgreatagain.blocks;

import java.util.ArrayList;
import java.util.List;

import com.hbm.blocks.BlockDummyable;
import com.hbm.blocks.ILookOverlay;
import com.hbm.blocks.ITooltipProvider;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.machine.IItemFluidIdentifier;
import com.hbm.tileentity.TileEntityProxyCombo;
import com.hbm.util.BobMathUtil;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.europa.EuropaRoomAtmosphere;
import com.makentmgreatagain.europa.EuropaSpaceCompat;
import com.makentmgreatagain.tileentity.TileEntitySelectiveIntake;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent.Pre;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 「多用途大气采集机」方块（2×1×2，复用进气机多方块结构与 8 水平端口，支持流体识别码选气与欧罗巴气池 1:1 抽取）。
 */
public class BlockSelectiveIntake extends BlockDummyable implements ILookOverlay, ITooltipProvider {

	public BlockSelectiveIntake() {
		super(Material.iron);
		setBlockName("machine_selective_intake");
		setBlockTextureName("hbm:block_steel_machine");
		setHardness(10.0F);
		setResistance(20.0F);
		setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		setHarvestLevel("pickaxe", 2);
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		if(meta >= 12) return new TileEntitySelectiveIntake();
		return new TileEntityProxyCombo().power().fluid();
	}

	@Override
	public int[] getDimensions() {
		return new int[] { 0, 0, 1, 0, 1, 0 };
	}

	@Override
	public int getOffset() {
		return 0;
	}

	@Override
	public int[][] getAllPorts(ForgeDirection dir) {
		return rotatePorts(new int[][] {
			{ 1, 0,  0, ForgeDirection.SOUTH.ordinal() },
			{ 0, 0,  0, ForgeDirection.SOUTH.ordinal() },
			{ 0, 0, -1, ForgeDirection.NORTH.ordinal() },
			{ 1, 0, -1, ForgeDirection.NORTH.ordinal() },
			{ 1, 0,  0, ForgeDirection.EAST.ordinal() },
			{ 1, 0, -1, ForgeDirection.EAST.ordinal() },
			{ 0, 0,  0, ForgeDirection.WEST.ordinal() },
			{ 0, 0, -1, ForgeDirection.WEST.ordinal() }
		}, dir);
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player,
			int side, float hitX, float hitY, float hitZ) {
		if(world == null || player == null) return false;
		ItemStack held = player.getHeldItem();
		if(held == null || !(held.getItem() instanceof IItemFluidIdentifier)) {
			return false;
		}
		if(world.isRemote) {
			return true;
		}

		int[] pos = this.findCore(world, x, y, z);
		if(pos == null) return false;
		TileEntity te = world.getTileEntity(pos[0], pos[1], pos[2]);
		if(!(te instanceof TileEntitySelectiveIntake)) return false;

		TileEntitySelectiveIntake intake = (TileEntitySelectiveIntake) te;
		if(!EuropaSpaceCompat.isSpaceModLoaded() && !EuropaLostMode.isEuropaWorld(world)) {
			ChatComponentTranslation msg = new ChatComponentTranslation("mnga.intake.switch.disabled");
			msg.getChatStyle().setColor(EnumChatFormatting.RED);
			player.addChatMessage(msg);
			return true;
		}

		FluidType selected = ((IItemFluidIdentifier) held.getItem()).getType(world, pos[0], pos[1], pos[2], held);
		if(selected == null || selected == Fluids.NONE) return true;

		intake.setSelectedFluid(selected);
		ChatComponentTranslation msg = new ChatComponentTranslation(
				"mnga.intake.switch.success",
				new ChatComponentTranslation(selected.getConditionalName()));
		msg.getChatStyle().setColor(EnumChatFormatting.YELLOW);
		player.addChatMessage(msg);
		return true;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void printHook(Pre event, World world, int x, int y, int z) {
		int[] pos = this.findCore(world, x, y, z);
		if(pos == null) return;
		TileEntity te = world.getTileEntity(pos[0], pos[1], pos[2]);
		if(!(te instanceof TileEntitySelectiveIntake)) return;

		TileEntitySelectiveIntake intake = (TileEntitySelectiveIntake) te;
		List<String> text = new ArrayList<String>();
		text.add((intake.power < intake.getMaxPower() / 20L ? EnumChatFormatting.RED : EnumChatFormatting.GREEN)
				+ "Power: " + BobMathUtil.getShortNumber(intake.power) + "HE");

		FluidType target = intake.compair != null ? intake.compair.getTankType() : Fluids.NONE;
		if(intake.compair != null) {
			text.add(EnumChatFormatting.RED + "<- " + EnumChatFormatting.RESET
					+ target.getLocalizedName() + ": " + intake.compair.getFill() + "/" + intake.compair.getMaxFill() + "mB");
		}

		if(intake.blockedReason == TileEntitySelectiveIntake.BLOCKED_CORROSIVE
				|| EuropaRoomAtmosphere.isHighCorrosiveFluid(target)) {
			text.add(EnumChatFormatting.RED + I18nUtil.resolveKey("mnga.intake.hud.corrosive_blocked"));
		} else if(intake.blockedReason == TileEntitySelectiveIntake.BLOCKED_POLLUTING
				|| EuropaRoomAtmosphere.isSmokeOrPollutingFluid(target)) {
			text.add(EnumChatFormatting.RED + I18nUtil.resolveKey("mnga.intake.hud.polluting_blocked"));
		} else if(intake.power >= intake.getMaxPower() / 20L
				&& intake.blockedReason == TileEntitySelectiveIntake.BLOCKED_NO_GAS) {
			text.add(EnumChatFormatting.RED + I18nUtil.resolveKey("mnga.intake.hud.no_target_gas"));
		}

		ILookOverlay.printGeneric(event, I18nUtil.resolveKey(getUnlocalizedName() + ".name"), 0x4CE0D2, 0x0E3A3E, text);
	}

	@Override
	public boolean hasComparatorInputOverride() {
		return true;
	}

	@Override
	public int getComparatorInputOverride(World world, int x, int y, int z, int side) {
		return com.makentmgreatagain.util.AddonRedstoneHelper.readDummyableComparator(world, x, y, z, TileEntitySelectiveIntake.class,
				new com.makentmgreatagain.util.AddonRedstoneHelper.ComparatorReader() {
					@Override public int read(TileEntity core) { return ((TileEntitySelectiveIntake) core).getComparatorValue(); }
				});
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("tile.machine_selective_intake.desc"));
	}
}
