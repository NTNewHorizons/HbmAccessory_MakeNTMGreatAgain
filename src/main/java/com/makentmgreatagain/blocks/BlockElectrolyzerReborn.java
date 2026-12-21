package com.makentmgreatagain.blocks;

import com.makentmgreatagain.util.AddonRedstoneHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.hbm.blocks.BlockDummyable;
import com.hbm.blocks.ILookOverlay;
import com.hbm.blocks.ITooltipProvider;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.items.machine.IItemFluidIdentifier;
import com.hbm.tileentity.TileEntityProxyCombo;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.tileentity.TileEntityElectrolyzerReborn;

import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent.Pre;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 小型电解机：3×3×4 多方块，不做 GUI。
 *
 * <p>底座四面角格共八个插座都是流体 / 电力口：八个接口都可输入或输出流体，也都可输入电力。</p>
 */
public class BlockElectrolyzerReborn extends BlockDummyable implements ILookOverlay, ITooltipProvider {

	public BlockElectrolyzerReborn() {
		super(Material.iron);
		// 3×3×4 的完整碰撞/选中框，以核心方块中心为原点
		this.bounding.add(AxisAlignedBB.getBoundingBox(-1.5D, 0D, -1.5D, 1.5D, 4D, 1.5D));
	}

	@Override
	public int[] getDimensions() {
		// {上, 下, 朝向+, 朝向-, 左, 右}
		return new int[] {3, 0, 1, 1, 1, 1};
	}

	@Override
	public int getOffset() {
		return 1;
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		if(meta >= 12) return new TileEntityElectrolyzerReborn();
		// 底座四角接口代理流体、电力、物品
		if(meta >= 6) return new TileEntityProxyCombo().fluid().power().inventory();
		return null;
	}

	@Override
	public int[][] getAllPorts(ForgeDirection dir) {
		// 3×3 底座四面角格共 8 个接口（四面各 2 个），全部支持流体与电力收发
		return rotatePorts(new int[][] {
			{ 1, 0,  1, ForgeDirection.EAST.ordinal()},
			{ 1, 0, -1, ForgeDirection.EAST.ordinal()},
			{-1, 0,  1, ForgeDirection.WEST.ordinal()},
			{-1, 0, -1, ForgeDirection.WEST.ordinal()},
			{-1, 0,  1, ForgeDirection.SOUTH.ordinal()},
			{ 1, 0,  1, ForgeDirection.SOUTH.ordinal()},
			{-1, 0, -1, ForgeDirection.NORTH.ordinal()},
			{ 1, 0, -1, ForgeDirection.NORTH.ordinal()}
		}, dir);
	}

	@Override
	public void fillSpace(World world, int x, int y, int z, ForgeDirection dir, int o) {
		super.fillSpace(world, x, y, z, dir, o);

		for(int[] port : getAllPorts(dir)) {
			this.makeExtra(world, x + port[0], y + port[1], z + port[2]);
		}
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX, float hitY, float hitZ) {

		// 客户端也吃掉这次右键，避免识别码物品再走一遍 onItemUse
		if(player.isSneaking() && player.getHeldItem() != null
				&& player.getHeldItem().getItem() instanceof IItemFluidIdentifier) {

			if(world.isRemote) return true;

			int[] pos = this.findCore(world, x, y, z);
			if(pos == null) return true;

			TileEntity te = world.getTileEntity(pos[0], pos[1], pos[2]);
			if(!(te instanceof TileEntityElectrolyzerReborn)) return true;

			FluidType type = ((IItemFluidIdentifier) player.getHeldItem().getItem())
				.getType(world, pos[0], pos[1], pos[2], player.getHeldItem());

			if(((TileEntityElectrolyzerReborn) te).setInputType(type)) {
				player.addChatComponentMessage(new ChatComponentText(EnumChatFormatting.YELLOW
					+ I18nUtil.resolveKey("info.electrolyzer_reborn.changed") + " "
					+ I18nUtil.resolveKey(type.getUnlocalizedName())));
			} else {
				player.addChatComponentMessage(new ChatComponentText(EnumChatFormatting.RED
					+ I18nUtil.resolveKey("info.electrolyzer_reborn.no_recipe")));
			}

			return true;
		}

		// 没有 GUI，普通右键什么也不做
		return false;
	}

	@Override
	@cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
	public void printHook(Pre event, World world, int x, int y, int z) {

		int[] pos = this.findCore(world, x, y, z);
		if(pos == null) return;

		TileEntity te = world.getTileEntity(pos[0], pos[1], pos[2]);
		if(!(te instanceof TileEntityElectrolyzerReborn)) return;

		TileEntityElectrolyzerReborn machine = (TileEntityElectrolyzerReborn) te;
		List<String> text = new ArrayList<String>();

		// 电力：放在标题正下方一行；存量和上限都用 k/M 简写，连一次耗电都不够时标红
		EnumChatFormatting powerColor = machine.power < machine.getUsage() ? EnumChatFormatting.RED : EnumChatFormatting.YELLOW;
		text.add(powerColor + I18nUtil.resolveKey("info.electrolyzer_reborn.power") + ": "
			+ shortPower(machine.power) + "/" + shortPower(TileEntityElectrolyzerReborn.MAX_POWER) + " HE");

		// 输入：红色 →
		text.add(EnumChatFormatting.RED + "→ " + fluidName(machine.tanks[0]) + " " + amount(machine.tanks[0]));

		// 输出：绿色 ←；NONE 的第二产物不显示
		if(machine.tanks[1].getTankType() != Fluids.NONE) {
			text.add(EnumChatFormatting.GREEN + "← " + fluidName(machine.tanks[1]) + " " + amount(machine.tanks[1]));
		}
		if(machine.tanks[2].getTankType() != Fluids.NONE) {
			text.add(EnumChatFormatting.GREEN + "← " + fluidName(machine.tanks[2]) + " " + amount(machine.tanks[2]));
		}

		// 有副产才多一行
		String byproducts = byproducts(machine);
		if(byproducts != null) {
			text.add(EnumChatFormatting.GOLD + I18nUtil.resolveKey("info.electrolyzer_reborn.byproduct") + ": " + byproducts);
		}

		ILookOverlay.printGeneric(event, I18nUtil.resolveKey(getUnlocalizedName() + ".name"), 0xffff00, 0x404000, text);
	}

	private static String fluidName(FluidTank tank) {
		FluidType type = tank.getTankType();
		return type == null || type == Fluids.NONE ? "-" : I18nUtil.resolveKey(type.getUnlocalizedName());
	}

	private static String amount(FluidTank tank) {
		return String.format(Locale.US, "%,d/%,d mB", tank.getFill(), tank.getMaxFill());
	}

	/** 电力简写：5k、10k、1M、2M，避免提示行太长 */
	private static String shortPower(long amount) {
		if(amount >= 1_000_000L) {
			return amount % 1_000_000L == 0
				? (amount / 1_000_000L) + "M"
				: String.format(Locale.US, "%.1fM", amount / 1_000_000.0D);
		}
		if(amount >= 1_000L) {
			return amount % 1_000L == 0
				? (amount / 1_000L) + "k"
				: String.format(Locale.US, "%.1fk", amount / 1_000.0D);
		}
		return Long.toString(amount);
	}

	private static String byproducts(TileEntityElectrolyzerReborn machine) {

		StringBuilder builder = null;

		for(ItemStack stack : machine.slots) {
			if(stack == null) continue;
			if(builder == null) builder = new StringBuilder();
			else builder.append(", ");
			builder.append(stack.getDisplayName()).append(" x").append(stack.stackSize);
		}

		return builder == null ? null : builder.toString();
	}

	@Override
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		this.addStandardInfo(stack, player, list, ext);
	}

	@Override
	public boolean hasComparatorInputOverride() {
		return true;
	}

	@Override
	public int getComparatorInputOverride(World world, int x, int y, int z, int side) {
		return AddonRedstoneHelper.readDummyableComparator(world, x, y, z, TileEntityElectrolyzerReborn.class, new AddonRedstoneHelper.ComparatorReader() {
			@Override
			public int read(TileEntity core) {
				return ((TileEntityElectrolyzerReborn) core).getComparatorValue();
			}
		});
	}
}
