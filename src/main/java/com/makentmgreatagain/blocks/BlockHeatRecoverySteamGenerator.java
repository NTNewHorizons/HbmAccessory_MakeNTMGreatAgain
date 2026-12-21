package com.makentmgreatagain.blocks;

import com.makentmgreatagain.util.AddonRedstoneHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.hbm.blocks.BlockDummyable;
import com.hbm.blocks.ILookOverlay;
import com.hbm.blocks.ITooltipProvider;
import com.hbm.handler.MultiblockHandlerXR;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.tileentity.TileEntityProxyCombo;
import com.hbm.util.fauxpointtwelve.BlockPos;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.tileentity.TileEntityHeatRecoverySteamGenerator;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent.Pre;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 余热锅炉（HRSG，7 宽 × 11 高 × 20 长无 GUI 多方块）。
 *
 * <p>碰撞体按模型真实外形拆分为 4 个独立区块，两端变截面烟箱外侧与炉顶检修走台两侧全部留空，
 * 允许玩家沿走台与地面空隙自由走动：</p>
 * <ul>
 *   <li>主炉膛区：{@code x∈[-3..3], y∈[0..6], z∈[-6..+7]}（含过热/蒸发/省煤三段、承重柱与两侧给水块）；</li>
 *   <li>热端 5×5 烟箱：{@code x∈[-2..2], y∈[0..4], z∈[-9..-7]}（前端 5×5 开口直连燃气轮机或未来 5×5 排气管道）；</li>
 *   <li>冷端 5×5 烟箱：{@code x∈[-2..2], y∈[0..4], z∈[+8..+10]}（后端 5×5 预留出口）；</li>
 *   <li>上方卧式汽包：{@code x∈[-1..1], y∈[7..9], z∈[-5..+6]}（两侧检修走台与炉顶走廊完全畅通）。</li>
 * </ul>
 */
public class BlockHeatRecoverySteamGenerator extends BlockDummyable implements ILookOverlay, ITooltipProvider {

	/** 热端 5×5 法兰与膨胀节碰撞区（朝南基准：y=0..4, z=-9..-8, x=-2..+2） */
	private static final int[] INLET_BOX_DIMENSIONS = new int[] {4, 0, 9, -8, 2, 2};
	/** 冷端 5×5 膨胀节与法兰碰撞区（朝南基准：y=0..4, z=+9..+10, x=-2..+2） */
	private static final int[] OUTLET_BOX_DIMENSIONS = new int[] {4, 0, -9, 10, 2, 2};
	/** 上方卧式汽包与主蒸汽管碰撞区（朝南基准：y=7..10, z=-5..+6, x=-1..+1） */
	private static final int[] DRUM_DIMENSIONS = new int[] {10, -7, 5, 6, 1, 1};

	/** 底部两侧给水一体块输入口（只允许输入水） */
	private static final int[][] WATER_PORTS_MODEL = {
		{ -3, 0,  5, ForgeDirection.WEST.ordinal() },
		{  3, 0,  5, ForgeDirection.EAST.ordinal() }
	};

	/** 上方汽包热端 / 冷端蒸汽输出口（只允许输出热蒸汽） */
	private static final int[][] STEAM_PORTS_MODEL = {
		{  0, 8, -5, ForgeDirection.NORTH.ordinal() },
		{  0, 8,  6, ForgeDirection.SOUTH.ordinal() }
	};

	public BlockHeatRecoverySteamGenerator() {
		super(Material.iron);
	}

	@Override
	public int[] getDimensions() {
		// 主炉膛 + 两端变截面斜坡烟箱（朝南基准）：{上, 下, -Z, +Z, -X, +X} -> x∈[-3..3], y∈[0..6], z∈[-7..+8]
		return new int[] {6, 0, 7, 8, 3, 3};
	}

	@Override
	public int[][] getAllDimensions() {
		// 放置预览线框与实际 4 段式碰撞体完全一致（主炉膛含斜坡段 + 热端 5×5 烟箱 + 冷端 5×5 烟箱 + 上方汽包）
		return new int[][] {
			getDimensions(),
			INLET_BOX_DIMENSIONS,
			OUTLET_BOX_DIMENSIONS,
			DRUM_DIMENSIONS
		};
	}

	/**
	 * 收集单格碰撞箱：对热端（lz=-7）与冷端（lz=+8）上方变截面斜坡段（ly=5, 6）提供贴合 0.5 格阶梯斜面碰撞箱，
	 * 既防止穿入斜坡钢板、又能沿斜面平顺走上炉顶，且不向外侧膨胀节上方凸出隐形方块。
	 */
	private void collectCellBoxes(World world, int x, int y, int z, List<AxisAlignedBB> out) {
		int[] core = this.findCore(world, x, y, z);
		if(core == null) {
			out.add(AxisAlignedBB.getBoundingBox(x, y, z, x + 1.0D, y + 1.0D, z + 1.0D));
			return;
		}
		int meta = world.getBlockMetadata(core[0], core[1], core[2]) - BlockDummyable.offset;
		ForgeDirection dir = ForgeDirection.getOrientation(meta);
		if(dir != ForgeDirection.NORTH && dir != ForgeDirection.SOUTH
				&& dir != ForgeDirection.EAST && dir != ForgeDirection.WEST) {
			out.add(AxisAlignedBB.getBoundingBox(x, y, z, x + 1.0D, y + 1.0D, z + 1.0D));
			return;
		}

		int ly = y - core[1];
		int lz = (x - core[0]) * dir.offsetX + (z - core[2]) * dir.offsetZ;

		// 热端斜坡烟箱（lz == -7）：u∈[0,0.5] 为外侧（靠近膨胀节，较低），u∈[0.5,1] 为内侧（贴近主炉膛，较高）
		if(lz == -7 && (ly == 5 || ly == 6)) {
			if(ly == 5) {
				out.add(makeDirectionalBox(x, y, z, dir, 0.0D, 0.5D, 0.0D, 0.5D));
				out.add(makeDirectionalBox(x, y, z, dir, 0.5D, 1.0D, 0.0D, 1.0D));
			} else {
				out.add(makeDirectionalBox(x, y, z, dir, 0.5D, 1.0D, 0.0D, 0.75D));
			}
			return;
		}

		// 冷端斜坡烟箱（lz == +8）：u∈[0,0.5] 为内侧（贴近主炉膛，较高），u∈[0.5,1] 为外侧（靠近膨胀节，较低）
		if(lz == 8 && (ly == 5 || ly == 6)) {
			if(ly == 5) {
				out.add(makeDirectionalBox(x, y, z, dir, 0.0D, 0.5D, 0.0D, 1.0D));
				out.add(makeDirectionalBox(x, y, z, dir, 0.5D, 1.0D, 0.0D, 0.5D));
			} else {
				out.add(makeDirectionalBox(x, y, z, dir, 0.0D, 0.5D, 0.0D, 0.75D));
			}
			return;
		}

		out.add(AxisAlignedBB.getBoundingBox(x, y, z, x + 1.0D, y + 1.0D, z + 1.0D));
	}

	private static AxisAlignedBB makeDirectionalBox(int x, int y, int z, ForgeDirection dir,
			double u0, double u1, double y0, double y1) {
		double minX = 0.0D, maxX = 1.0D;
		double minZ = 0.0D, maxZ = 1.0D;
		if(dir.offsetX > 0) { minX = u0; maxX = u1; }
		else if(dir.offsetX < 0) { minX = 1.0D - u1; maxX = 1.0D - u0; }
		else if(dir.offsetZ > 0) { minZ = u0; maxZ = u1; }
		else if(dir.offsetZ < 0) { minZ = 1.0D - u1; maxZ = 1.0D - u0; }
		return AxisAlignedBB.getBoundingBox(x + minX, y + y0, z + minZ, x + maxX, y + y1, z + maxZ);
	}

	private AxisAlignedBB getCellUnionBox(World world, int x, int y, int z) {
		List<AxisAlignedBB> boxes = new ArrayList<AxisAlignedBB>(2);
		collectCellBoxes(world, x, y, z, boxes);
		if(boxes.isEmpty()) return null;
		AxisAlignedBB first = boxes.get(0);
		double minX = first.minX, minY = first.minY, minZ = first.minZ;
		double maxX = first.maxX, maxY = first.maxY, maxZ = first.maxZ;
		for(int i = 1; i < boxes.size(); i++) {
			AxisAlignedBB b = boxes.get(i);
			if(b.minX < minX) minX = b.minX;
			if(b.minY < minY) minY = b.minY;
			if(b.minZ < minZ) minZ = b.minZ;
			if(b.maxX > maxX) maxX = b.maxX;
			if(b.maxY > maxY) maxY = b.maxY;
			if(b.maxZ > maxZ) maxZ = b.maxZ;
		}
		return AxisAlignedBB.getBoundingBox(minX, minY, minZ, maxX, maxY, maxZ);
	}

	@Override
	public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
		return getCellUnionBox(world, x, y, z);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public AxisAlignedBB getSelectedBoundingBoxFromPool(World world, int x, int y, int z) {
		AxisAlignedBB box = getCellUnionBox(world, x, y, z);
		return box != null ? box : AxisAlignedBB.getBoundingBox(x, y, z, x, y, z);
	}

	@SuppressWarnings({ "rawtypes", "unchecked" })
	@Override
	public void addCollisionBoxesToList(World world, int x, int y, int z, AxisAlignedBB entityBounding, List list, Entity entity) {
		List<AxisAlignedBB> boxes = new ArrayList<AxisAlignedBB>(2);
		collectCellBoxes(world, x, y, z, boxes);
		for(int i = 0; i < boxes.size(); i++) {
			AxisAlignedBB box = boxes.get(i);
			if(box.intersectsWith(entityBounding)) {
				list.add(box);
			}
		}
	}

	@Override
	public MovingObjectPosition collisionRayTrace(World world, int x, int y, int z, Vec3 startVec, Vec3 endVec) {
		List<AxisAlignedBB> boxes = new ArrayList<AxisAlignedBB>(2);
		collectCellBoxes(world, x, y, z, boxes);
		if(boxes.isEmpty()) return null;
		MovingObjectPosition best = null;
		double bestDistSq = Double.MAX_VALUE;
		for(int i = 0; i < boxes.size(); i++) {
			MovingObjectPosition hit = boxes.get(i).calculateIntercept(startVec, endVec);
			if(hit != null && hit.hitVec != null) {
				double d2 = startVec.squareDistanceTo(hit.hitVec);
				if(d2 < bestDistSq) {
					bestDistSq = d2;
					best = hit;
				}
			}
		}
		if(best == null) return null;
		return new MovingObjectPosition(x, y, z, best.sideHit, best.hitVec);
	}

	@Override
	public int getOffset() {
		// 放置时核心格位于点击格前方 10 格，前端 5×5 热气入口 (z=-9) 刚好在玩家前方 1 格处
		return 10;
	}

	/** 与渲染器及工业燃气轮机保持一致的旋转表：南 0°、东 90°、北 180°、西 270°。 */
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

	private static int[][] rotateModelPorts(int[][] model, ForgeDirection dir) {
		int[][] out = new int[model.length][4];
		for(int i = 0; i < model.length; i++) {
			int[] p = rotateXZ(model[i][0], model[i][2], dir);
			ForgeDirection face = rotateFace(ForgeDirection.getOrientation(model[i][3]), dir);
			out[i] = new int[] { p[0], model[i][1], p[1], face.ordinal() };
		}
		return out;
	}

	public int[][] getWaterPortsAtCore(ForgeDirection dir) {
		return rotateModelPorts(WATER_PORTS_MODEL, dir);
	}

	public int[][] getSteamPortsAtCore(ForgeDirection dir) {
		return rotateModelPorts(STEAM_PORTS_MODEL, dir);
	}

	@Override
	public int[][] getAllPorts(ForgeDirection dir) {
		int[][] w = getWaterPortsAtCore(dir);
		int[][] s = getSteamPortsAtCore(dir);
		int[][] all = new int[w.length + s.length][4];
		int idx = 0;
		int o = getOffset();
		for(int[] port : w) {
			all[idx++] = new int[] { port[0] - dir.offsetX * o, port[1], port[2] - dir.offsetZ * o, port[3] };
		}
		for(int[] port : s) {
			all[idx++] = new int[] { port[0] - dir.offsetX * o, port[1], port[2] - dir.offsetZ * o, port[3] };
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
		return MultiblockHandlerXR.checkSpace(world, cx, cy, cz, DRUM_DIMENSIONS, x, y, z, dir);
	}

	@Override
	public void fillSpace(World world, int x, int y, int z, ForgeDirection dir, int o) {
		super.fillSpace(world, x, y, z, dir, o);

		int cx = x + dir.offsetX * o;
		int cy = y + dir.offsetY * o;
		int cz = z + dir.offsetZ * o;
		MultiblockHandlerXR.fillSpace(world, cx, cy, cz, INLET_BOX_DIMENSIONS, this, dir);
		MultiblockHandlerXR.fillSpace(world, cx, cy, cz, OUTLET_BOX_DIMENSIONS, this, dir);
		MultiblockHandlerXR.fillSpace(world, cx, cy, cz, DRUM_DIMENSIONS, this, dir);

		for(int[] port : getWaterPortsAtCore(dir)) {
			placeFluidPort(world, cx + port[0], cy + port[1], cz + port[2], cx, cy, cz);
		}
		for(int[] port : getSteamPortsAtCore(dir)) {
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
		if(meta >= 12) return new TileEntityHeatRecoverySteamGenerator();
		if(hasExtra(meta)) return new TileEntityProxyCombo().fluid();
		return null;
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player,
			int side, float hitX, float hitY, float hitZ) {
		return false;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.GRAY + I18nUtil.resolveKey("mnga.hrsg.desc.size"));
		list.add(EnumChatFormatting.AQUA + I18nUtil.resolveKey("mnga.hrsg.desc.ports"));
		list.add(EnumChatFormatting.GOLD + I18nUtil.resolveKey("mnga.hrsg.desc.ratio"));
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void printHook(Pre event, World world, int x, int y, int z) {
		int[] pos = this.findCore(world, x, y, z);
		if(pos == null) return;

		TileEntity te = world.getTileEntity(pos[0], pos[1], pos[2]);
		if(!(te instanceof TileEntityHeatRecoverySteamGenerator)) return;

		TileEntityHeatRecoverySteamGenerator hrsg = (TileEntityHeatRecoverySteamGenerator) te;
		List<String> text = new ArrayList<String>();

		if(hrsg.exhaustConnected) {
			text.add(EnumChatFormatting.GREEN + I18nUtil.resolveKey("mnga.hrsg.hud.connected",
					String.format(Locale.ROOT, "%.1f", hrsg.hxFlowAvgKgS),
					String.format(Locale.ROOT, "%.1f", hrsg.inletTempC),
					String.format(Locale.ROOT, "%+.3f", hrsg.inletGaugeKPa)));
		} else {
			text.add(EnumChatFormatting.GRAY + I18nUtil.resolveKey("mnga.hrsg.hud.disconnected",
					String.format(Locale.ROOT, "%+.3f", hrsg.inletGaugeKPa)));
		}

		int steamPct = (int) Math.round(hrsg.getSteamWarmupFactor() * 100.0D);
		text.add(EnumChatFormatting.GOLD + I18nUtil.resolveKey("mnga.hrsg.hud.thermal",
				String.format(Locale.ROOT, "%.1f", hrsg.bodyTempC),
				steamPct,
				String.format(Locale.ROOT, "%.1f", hrsg.tailTempC),
				String.format(Locale.ROOT, "%+.3f", hrsg.outletGaugeKPa)));

		FluidTank water = hrsg.tanks[0];
		FluidTank steam = hrsg.tanks[1];
		text.add(EnumChatFormatting.AQUA + "-> " + EnumChatFormatting.RESET + water.getTankType().getLocalizedName() + ": "
				+ String.format(Locale.US, "%,d", water.getFill()) + "/" + String.format(Locale.US, "%,d", water.getMaxFill()) + "mB"
				+ EnumChatFormatting.GRAY + " (-" + String.format(Locale.ROOT, "%.1f", hrsg.lastWaterUsed) + "mB/t)");
		text.add(EnumChatFormatting.RED + "<- " + EnumChatFormatting.RESET + steam.getTankType().getLocalizedName() + ": "
				+ String.format(Locale.US, "%,d", steam.getFill()) + "/" + String.format(Locale.US, "%,d", steam.getMaxFill()) + "mB"
				+ EnumChatFormatting.GRAY + " (+" + String.format(Locale.ROOT, "%,.0f", hrsg.lastSteamProduced) + "mB/t)");

		ILookOverlay.printGeneric(event, I18nUtil.resolveKey(getUnlocalizedName() + ".name"), 0xffff00, 0x404000, text);
	}

	@Override
	public boolean hasComparatorInputOverride() {
		return true;
	}

	@Override
	public int getComparatorInputOverride(World world, int x, int y, int z, int side) {
		return AddonRedstoneHelper.readDummyableComparator(world, x, y, z, TileEntityHeatRecoverySteamGenerator.class, new AddonRedstoneHelper.ComparatorReader() {
			@Override
			public int read(TileEntity core) {
				return ((TileEntityHeatRecoverySteamGenerator) core).getComparatorValue();
			}
		});
	}
}
