package com.makentmgreatagain.blocks;

import com.makentmgreatagain.util.AddonRedstoneHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.hbm.blocks.BlockDummyable;
import com.hbm.blocks.ILookOverlay;
import com.hbm.blocks.ITooltipProvider;
import com.hbm.handler.MultiblockHandlerXR;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.items.machine.IItemFluidIdentifier;
import com.hbm.tileentity.TileEntityProxyCombo;
import com.hbm.util.fauxpointtwelve.BlockPos;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.tileentity.TileEntityExhaustTreatmentUnit;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent.Pre;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 尾气处理装置（11 宽 × 12 高 × 12 长无 GUI 多方块，模型 {@code exhaust_so2.obj}）。
 *
 * <p>朝南基准（气流沿 +Z 前进，与余热锅炉、工业燃气轮机统一旋转表）：</p>
 * <ul>
 *   <li>主吸收塔区：{@code x∈[-2..+2], y∈[0..11], z∈[-4..+5]}；</li>
 *   <li>前端 5×5 尾气入口：{@code x∈[-2..+2], y∈[0..4], z=-5}（直连余热锅炉冷端、5×5 余热管道或燃气轮机）；</li>
 *   <li>后端 5×5 净化排口：{@code x∈[-2..+2], y∈[0..4], z=+6}（可续接 5×5 余热管道或直接向大气排净汽）；</li>
 *   <li>东侧喷淋管排：{@code x=+3, y∈[0..11], z∈[-3..+1]}，底部 {@code y=0, z∈{-3,-2,0,+1}} 为 4 处精确对齐模型法兰的通用流体接口；</li>
 *   <li>西侧循环浆液池与分离器：{@code x∈[-7..-3], y∈[0..5], z∈[-3..+2]} + 上部塔体 {@code x∈[-4..-3], y∈[6..11], z∈[-3..+1]}。</li>
 * </ul>
 */
public class BlockExhaustTreatmentUnit extends BlockDummyable implements ILookOverlay, ITooltipProvider {

	/** 前端 5×5 进气法兰（朝南基准：y=0..4, z=-5, x=-2..+2） */
	private static final int[] INLET_BOX_DIMENSIONS = new int[] { 4, 0, 5, -5, 2, 2 };
	/** 后端 5×5 净化排口法兰（朝南基准：y=0..4, z=+6, x=-2..+2） */
	private static final int[] OUTLET_BOX_DIMENSIONS = new int[] { 4, 0, -6, 6, 2, 2 };
	/** 东侧喷淋立管与 4 处流体法兰管排（朝南基准：y=0..11, z=-3..+1, x=+3） */
	private static final int[] MANIFOLD_BOX_DIMENSIONS = new int[] { 11, 0, 3, 1, -3, 3 };
	/** 西侧浆液循环池与底座（朝南基准：y=0..5, z=-3..+2, x=-7..-3） */
	private static final int[] SIDE_BASE_DIMENSIONS = new int[] { 5, 0, 3, 2, 7, -3 };
	/** 西侧上部旋风/分离塔（朝南基准：y=6..11, z=-3..+1, x=-4..-3） */
	private static final int[] SIDE_TOWER_DIMENSIONS = new int[] { 11, -6, 3, 1, 4, -3 };

	/**
	 * 东侧 4 处精确对齐 {@code exhaust_so2.obj} 法兰口（Z=-3.5, Y=0.5, X=2.5/3.5/5.5/6.5）的通用流体接口。
	 * 4 处均同时支持输入洗涤液与输出产物。
	 */
	private static final int[][] FLUID_PORTS_MODEL = {
		{ 3, 0, -3, ForgeDirection.EAST.ordinal() },
		{ 3, 0, -2, ForgeDirection.EAST.ordinal() },
		{ 3, 0,  0, ForgeDirection.EAST.ordinal() },
		{ 3, 0,  1, ForgeDirection.EAST.ordinal() }
	};

	public BlockExhaustTreatmentUnit() {
		super(Material.iron);
	}

	@Override
	public int[] getDimensions() {
		// 主吸收塔（朝南基准）：{U, D, N(-Z), S(+Z), W(-X), E(+X)} -> x∈[-2..+2], y∈[0..11], z∈[-4..+5]
		return new int[] { 11, 0, 4, 5, 2, 2 };
	}

	@Override
	public int[][] getAllDimensions() {
		return new int[][] {
			getDimensions(),
			INLET_BOX_DIMENSIONS,
			OUTLET_BOX_DIMENSIONS,
			MANIFOLD_BOX_DIMENSIONS,
			SIDE_BASE_DIMENSIONS,
			SIDE_TOWER_DIMENSIONS
		};
	}

	@Override
	public int getOffset() {
		// 放置时核心位于点击格前方 6 格，前端 5×5 进气法兰 (z=-5) 恰好落在点击格前方 1 格处
		return 6;
	}

	/** 与余热锅炉、工业燃气轮机保持一致的水平旋转表：南 0°、东 90°、北 180°、西 270°。 */
	private static int[] rotateXZ(int x, int z, ForgeDirection dir) {
		switch(dir) {
		case EAST:  return new int[] {  z, -x };
		case NORTH: return new int[] { -x, -z };
		case WEST:  return new int[] { -z,  x };
		case SOUTH:
		default:    return new int[] {  x,  z };
		}
	}

	private static ForgeDirection rotateFace(ForgeDirection face, ForgeDirection dir) {
		int[] r = rotateXZ(face.offsetX, face.offsetZ, dir);
		for(ForgeDirection d : new ForgeDirection[] {
				ForgeDirection.NORTH, ForgeDirection.SOUTH, ForgeDirection.WEST, ForgeDirection.EAST }) {
			if(d.offsetX == r[0] && d.offsetZ == r[1]) return d;
		}
		return face;
	}

	public int[][] getFluidPortsAtCore(ForgeDirection dir) {
		int[][] out = new int[FLUID_PORTS_MODEL.length][4];
		for(int i = 0; i < FLUID_PORTS_MODEL.length; i++) {
			int[] p = rotateXZ(FLUID_PORTS_MODEL[i][0], FLUID_PORTS_MODEL[i][2], dir);
			ForgeDirection face = rotateFace(ForgeDirection.getOrientation(FLUID_PORTS_MODEL[i][3]), dir);
			out[i] = new int[] { p[0], FLUID_PORTS_MODEL[i][1], p[1], face.ordinal() };
		}
		return out;
	}

	@Override
	public int[][] getAllPorts(ForgeDirection dir) {
		int[][] ports = getFluidPortsAtCore(dir);
		int[][] all = new int[ports.length][4];
		int o = getOffset();
		for(int i = 0; i < ports.length; i++) {
			all[i] = new int[] {
				ports[i][0] - dir.offsetX * o,
				ports[i][1],
				ports[i][2] - dir.offsetZ * o,
				ports[i][3]
			};
		}
		return all;
	}

	@Override
	protected boolean checkRequirement(World world, int x, int y, int z, ForgeDirection dir, int o) {
		if(!super.checkRequirement(world, x, y, z, dir, o)) return false;
		int cx = x + dir.offsetX * o;
		int cy = y + dir.offsetY * o;
		int cz = z + dir.offsetZ * o;
		if(!MultiblockHandlerXR.checkSpace(world, cx, cy, cz, INLET_BOX_DIMENSIONS, x, y, z, dir)) return false;
		if(!MultiblockHandlerXR.checkSpace(world, cx, cy, cz, OUTLET_BOX_DIMENSIONS, x, y, z, dir)) return false;
		if(!MultiblockHandlerXR.checkSpace(world, cx, cy, cz, MANIFOLD_BOX_DIMENSIONS, x, y, z, dir)) return false;
		if(!MultiblockHandlerXR.checkSpace(world, cx, cy, cz, SIDE_BASE_DIMENSIONS, x, y, z, dir)) return false;
		return MultiblockHandlerXR.checkSpace(world, cx, cy, cz, SIDE_TOWER_DIMENSIONS, x, y, z, dir);
	}

	@Override
	public void fillSpace(World world, int x, int y, int z, ForgeDirection dir, int o) {
		super.fillSpace(world, x, y, z, dir, o);

		int cx = x + dir.offsetX * o;
		int cy = y + dir.offsetY * o;
		int cz = z + dir.offsetZ * o;
		MultiblockHandlerXR.fillSpace(world, cx, cy, cz, INLET_BOX_DIMENSIONS, this, dir);
		MultiblockHandlerXR.fillSpace(world, cx, cy, cz, OUTLET_BOX_DIMENSIONS, this, dir);
		MultiblockHandlerXR.fillSpace(world, cx, cy, cz, MANIFOLD_BOX_DIMENSIONS, this, dir);
		MultiblockHandlerXR.fillSpace(world, cx, cy, cz, SIDE_BASE_DIMENSIONS, this, dir);
		MultiblockHandlerXR.fillSpace(world, cx, cy, cz, SIDE_TOWER_DIMENSIONS, this, dir);

		for(int[] port : getFluidPortsAtCore(dir)) {
			placeFluidPort(world, cx + port[0], cy + port[1], cz + port[2], cx, cy, cz);
		}
		world.markBlockForUpdate(cx, cy, cz);
	}

	private void placeFluidPort(World world, int px, int py, int pz, int cx, int cy, int cz) {
		this.makeExtra(world, px, py, pz);
		TileEntity te = world.getTileEntity(px, py, pz);
		if(!(te instanceof TileEntityProxyCombo)) {
			te = new TileEntityProxyCombo().fluid();
			world.setTileEntity(px, py, pz, te);
		}
		((TileEntityProxyCombo) te).cachedPosition = new BlockPos(cx, cy, cz);
		te.markDirty();
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		if(meta >= 12) return new TileEntityExhaustTreatmentUnit();
		if(hasExtra(meta)) return new TileEntityProxyCombo().fluid();
		return null;
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player,
			int side, float hitX, float hitY, float hitZ) {
		if(player == null) return false;
		ItemStack held = player.getHeldItem();
		if(held == null || !(held.getItem() instanceof IItemFluidIdentifier)) return false;

		int[] core = this.findCore(world, x, y, z);
		if(core == null) return false;
		TileEntity te = world.getTileEntity(core[0], core[1], core[2]);
		if(!(te instanceof TileEntityExhaustTreatmentUnit)) return false;

		if(!world.isRemote) {
			TileEntityExhaustTreatmentUnit unit = (TileEntityExhaustTreatmentUnit) te;
			FluidType target = ((IItemFluidIdentifier) held.getItem()).getType(world, x, y, z, held);
			if(unit.trySetScrubFluid(target)) {
				player.addChatMessage(new ChatComponentTranslation("mnga.exhaust_unit.mode_set",
						unit.tanks[0].getTankType().getLocalizedName(),
						unit.tanks[1].getTankType().getLocalizedName()));
			} else {
				player.addChatMessage(new ChatComponentTranslation("mnga.exhaust_unit.mode_invalid"));
			}
		}
		return true;
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.GRAY + I18nUtil.resolveKey("mnga.exhaust_unit.desc.size"));
		list.add(EnumChatFormatting.AQUA + I18nUtil.resolveKey("mnga.exhaust_unit.desc.ports"));
		list.add(EnumChatFormatting.GOLD + I18nUtil.resolveKey("mnga.exhaust_unit.desc.modes"));
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void printHook(Pre event, World world, int x, int y, int z) {
		int[] pos = this.findCore(world, x, y, z);
		if(pos == null) return;
		TileEntity te = world.getTileEntity(pos[0], pos[1], pos[2]);
		if(!(te instanceof TileEntityExhaustTreatmentUnit)) return;

		TileEntityExhaustTreatmentUnit unit = (TileEntityExhaustTreatmentUnit) te;
		List<String> text = new ArrayList<String>();

		if(unit.exhaustConnected) {
			text.add(EnumChatFormatting.GREEN + I18nUtil.resolveKey("mnga.exhaust_unit.hud.connected",
					String.format(Locale.ROOT, "%.1f", unit.scrubFlowAvgKgS),
					String.format(Locale.ROOT, "%.1f", unit.inletTempC),
					String.format(Locale.ROOT, "%+.3f", unit.inletGaugeKPa)));
		} else {
			text.add(EnumChatFormatting.GRAY + I18nUtil.resolveKey("mnga.exhaust_unit.hud.disconnected",
					String.format(Locale.ROOT, "%+.3f", unit.inletGaugeKPa)));
		}

		int effPct = (int) Math.round(unit.lastEfficiency * 100.0D);
		text.add(EnumChatFormatting.GOLD + I18nUtil.resolveKey("mnga.exhaust_unit.hud.outlet",
				String.format(Locale.ROOT, "%.1f", unit.outletTempC),
				String.format(Locale.ROOT, "%+.3f", unit.outletGaugeKPa),
				Integer.valueOf(effPct)));

		FluidTank inTank = unit.tanks[0];
		FluidTank outTank = unit.tanks[1];
		text.add(EnumChatFormatting.AQUA + "-> " + EnumChatFormatting.RESET + inTank.getTankType().getLocalizedName() + ": "
				+ String.format(Locale.US, "%,d", inTank.getFill()) + "/" + String.format(Locale.US, "%,d", inTank.getMaxFill()) + "mB"
				+ EnumChatFormatting.GRAY + " (-" + String.format(Locale.ROOT, "%.1f", unit.lastInUsed) + "mB/t)");
		text.add(EnumChatFormatting.YELLOW + "<- " + EnumChatFormatting.RESET + outTank.getTankType().getLocalizedName() + ": "
				+ String.format(Locale.US, "%,d", outTank.getFill()) + "/" + String.format(Locale.US, "%,d", outTank.getMaxFill()) + "mB"
				+ EnumChatFormatting.GRAY + " (+" + String.format(Locale.ROOT, "%.1f", unit.lastOutProduced) + "mB/t)");

		ILookOverlay.printGeneric(event, I18nUtil.resolveKey(getUnlocalizedName() + ".name"), 0xffff00, 0x404000, text);
	}

	@Override
	public boolean hasComparatorInputOverride() {
		return true;
	}

	@Override
	public int getComparatorInputOverride(World world, int x, int y, int z, int side) {
		return AddonRedstoneHelper.readDummyableComparator(world, x, y, z, TileEntityExhaustTreatmentUnit.class, new AddonRedstoneHelper.ComparatorReader() {
			@Override
			public int read(TileEntity core) {
				return ((TileEntityExhaustTreatmentUnit) core).getComparatorValue();
			}
		});
	}
}
