package com.makentmgreatagain.blocks;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import api.hbm.block.IToolable;
import com.hbm.blocks.ILookOverlay;
import com.hbm.blocks.ITooltipProvider;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.machine.IItemFluidIdentifier;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.init.ModFluids;
import com.makentmgreatagain.tileentity.TileEntityAdjustableVent;
import com.makentmgreatagain.tileentity.TileEntityAdjustableVent.GasEntry;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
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
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent.Pre;

/**
 * 「可调节通风口」方块（单格方块，复刻航天版通风口外观，支持任意流体排放与螺丝刀 0~100 mB/t 步进调流）。
 */
public class BlockAdjustableVent extends BlockContainer implements ILookOverlay, ITooltipProvider, IToolable {

	@SideOnly(Side.CLIENT)
	private IIcon iconTop;

	public BlockAdjustableVent() {
		super(Material.iron);
		setBlockName("machine_adjustable_vent");
		setHardness(5.0F);
		setResistance(10.0F);
		setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		setHarvestLevel("pickaxe", 1);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister iconRegister) {
		this.iconTop = iconRegister.registerIcon(MakeNTMGreatAgain.MODID + ":adjustable_vent_top");
		this.blockIcon = iconRegister.registerIcon(MakeNTMGreatAgain.MODID + ":adjustable_vent_side");
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int metadata) {
		return side == 1 ? this.iconTop : this.blockIcon;
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		return new TileEntityAdjustableVent();
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player,
			int side, float hitX, float hitY, float hitZ) {
		if(world == null || player == null) return false;
		ItemStack held = player.getHeldItem();

		// 仅手持流体识别码时在 onBlockActivated 中无限制切换排放流体；
		// 其他情况返回 false，交由 ItemTooling（螺丝刀/Desh螺丝刀）触发 onScrew 或正常放置方块
		if(held != null && held.getItem() instanceof IItemFluidIdentifier) {
			if(world.isRemote) return true;
			TileEntity te = world.getTileEntity(x, y, z);
			if(!(te instanceof TileEntityAdjustableVent)) return false;
			TileEntityAdjustableVent vent = (TileEntityAdjustableVent) te;
			FluidType selected = ((IItemFluidIdentifier) held.getItem()).getType(world, x, y, z, held);
			if(selected != null && selected != Fluids.NONE) {
				vent.setSelectedFluid(selected);
				ChatComponentTranslation msg = new ChatComponentTranslation(
						"mnga.intake.switch.success",
						new ChatComponentTranslation(selected.getConditionalName()));
				msg.getChatStyle().setColor(EnumChatFormatting.YELLOW);
				player.addChatMessage(msg);
			}
			return true;
		}
		return false;
	}

	@Override
	public boolean onScrew(World world, EntityPlayer player, int x, int y, int z,
			int side, float fX, float fY, float fZ, ToolType tool) {
		if(tool != ToolType.SCREWDRIVER || world == null || player == null) return false;
		if(world.isRemote) return true;
		TileEntity te = world.getTileEntity(x, y, z);
		if(!(te instanceof TileEntityAdjustableVent)) return false;
		TileEntityAdjustableVent vent = (TileEntityAdjustableVent) te;

		int next = vent.cycleFlowRate(player.isSneaking());
		world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "random.click", 0.45F, 0.65F + next * 0.005F);
		if(next <= 0) {
			ChatComponentTranslation msg = new ChatComponentTranslation("mnga.vent.flow_off");
			msg.getChatStyle().setColor(EnumChatFormatting.GRAY);
			player.addChatMessage(msg);
		} else {
			ChatComponentTranslation msg = new ChatComponentTranslation(
					"mnga.vent.flow_set",
					Integer.valueOf(next),
					Integer.valueOf(next * 20));
			msg.getChatStyle().setColor(EnumChatFormatting.AQUA);
			player.addChatMessage(msg);
		}
		return true;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void printHook(Pre event, World world, int x, int y, int z) {
		TileEntity te = world.getTileEntity(x, y, z);
		if(!(te instanceof TileEntityAdjustableVent)) return;
		TileEntityAdjustableVent vent = (TileEntityAdjustableVent) te;

		List<String> text = new ArrayList<String>();
		FluidType ft = vent.tank != null ? vent.tank.getTankType() : Fluids.NONE;
		if(vent.tank != null) {
			text.add(EnumChatFormatting.GREEN + "-> " + EnumChatFormatting.RESET
					+ ft.getLocalizedName() + ": " + vent.tank.getFill() + "/" + vent.tank.getMaxFill() + "mB");
		}

		if(vent.flowRate <= 0) {
			text.add(EnumChatFormatting.GRAY + I18nUtil.resolveKey("mnga.vent.hud.flow_off"));
		} else {
			text.add(EnumChatFormatting.YELLOW + StatCollector.translateToLocalFormatted(
					"mnga.vent.hud.flow_on",
					Integer.valueOf(vent.flowRate),
					Integer.valueOf(vent.flowRate * 20)));
		}

		String kpaStr = String.format(Locale.US, "%.1f", Float.valueOf(vent.syncedPressureKpa));
		String atmStr = String.format(Locale.US, "%.2f", Float.valueOf(vent.syncedPressureAtm));
		text.add(EnumChatFormatting.WHITE + StatCollector.translateToLocalFormatted(
				"mnga.vent.hud.pressure", kpaStr, atmStr));

		if(vent.syncedGases.isEmpty()) {
			text.add(EnumChatFormatting.AQUA + " - " + I18nUtil.resolveKey("mnga.vent.hud.vacuum"));
		} else {
			for(int i = 0; i < vent.syncedGases.size(); i++) {
				GasEntry g = vent.syncedGases.get(i);
				String label = resolveDisplayGasName(g.fluidName);
				String pctStr = String.format(Locale.US, "%.1f", Float.valueOf(g.pct));
				String gasAtmStr = String.format(Locale.US, "%.3f", Float.valueOf(g.atm));
				text.add(EnumChatFormatting.AQUA + " - " + label + ": " + pctStr + "% (" + gasAtmStr + " atm)");
			}
		}

		ILookOverlay.printGeneric(event, I18nUtil.resolveKey(getUnlocalizedName() + ".name"), 0x4CE0D2, 0x0E3A3E, text);
	}

	@SideOnly(Side.CLIENT)
	private static String resolveDisplayGasName(String fluidName) {
		if(fluidName == null || fluidName.isEmpty()) return "?";
		if(Fluids.OXYGEN != null && fluidName.equals(Fluids.OXYGEN.getName())) {
			return StatCollector.translateToLocal("mnga.europa.fluid.oxygen");
		}
		if(ModFluids.EELOO_AIR != null && ModFluids.EELOO_AIR.type != null
				&& fluidName.equals(ModFluids.EELOO_AIR.type.getName())) {
			return StatCollector.translateToLocal("mnga.europa.fluid.eeloo_raw");
		}
		FluidType ft = Fluids.fromName(fluidName);
		if(ft != null && ft != Fluids.NONE) {
			return ft.getLocalizedName();
		}
		return fluidName;
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("tile.machine_adjustable_vent.desc"));
	}
}
