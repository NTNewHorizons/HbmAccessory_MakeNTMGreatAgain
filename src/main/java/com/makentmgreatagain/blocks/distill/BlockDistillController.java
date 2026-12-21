package com.makentmgreatagain.blocks.distill;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.lwjgl.input.Keyboard;

import com.hbm.blocks.ITooltipProvider;
import com.hbm.render.block.ct.CT;
import com.hbm.render.block.ct.CTStitchReceiver;
import com.hbm.render.block.ct.IBlockCT;
import com.hbm.util.fauxpointtwelve.BlockPos;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.tileentity.TileEntityDistillShell;
import com.makentmgreatagain.tileentity.TileEntityDistillTower;

import cpw.mods.fml.common.network.internal.FMLNetworkHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.util.StatCollector;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 模块化精馏塔中心控制器（仿 HBM PWR & 附属电池矩阵）：
 * <ul>
 *   <li>未成型时右键：从控制器背面泛洪检测任意封闭造型，缺口/异常处绘制 3 秒红框，合法则融合成型；</li>
 *   <li>已成型时右键：展示精馏塔物理/化工参数诊断（后续接入自定义 GUI 与双用途精馏逻辑）。</li>
 * </ul>
 */
public class BlockDistillController extends BlockContainer implements ITooltipProvider, IBlockCT {

	private static final String[] CTRL_CORE_TEX = new String[] {
		"makentmgreatagain:distill_ctrl_reboiler",
		"makentmgreatagain:distill_ctrl_tray",
		"makentmgreatagain:distill_ctrl_copper",
		"makentmgreatagain:distill_ctrl_lead",
		"makentmgreatagain:distill_ctrl_condenser",
		"makentmgreatagain:distill_ctrl_vacuum"
	};

	@SideOnly(Side.CLIENT) private IIcon iconFront;
	@SideOnly(Side.CLIENT) public CTStitchReceiver recUnformedFront;
	@SideOnly(Side.CLIENT) public CTStitchReceiver recUnformedSide;
	@SideOnly(Side.CLIENT) public CTStitchReceiver recCtrlMid;
	@SideOnly(Side.CLIENT) public CTStitchReceiver recCtrlBase;
	@SideOnly(Side.CLIENT) public CTStitchReceiver[] recCtrlCores;
	@SideOnly(Side.CLIENT) public CTStitchReceiver recSideMid;
	@SideOnly(Side.CLIENT) public CTStitchReceiver recSideBase;
	@SideOnly(Side.CLIENT) public CTStitchReceiver[] recSideCores;

	public BlockDistillController() {
		super(Material.iron);
		this.setHardness(5.0F);
		this.setResistance(12.0F);
		this.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		this.setBlockTextureName("makentmgreatagain:distill_controller_side");
	}

	@Override
	public int getRenderType() {
		return CT.renderID;
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		return new TileEntityDistillTower();
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		super.registerBlockIcons(reg);
		this.iconFront = reg.registerIcon("makentmgreatagain:distill_controller_front");
		this.recUnformedFront = IBlockCT.primeReceiver(reg, this.iconFront.getIconName(), this.iconFront);
		this.recUnformedSide = IBlockCT.primeReceiver(reg, this.blockIcon.getIconName(), this.blockIcon);

		IIcon cMid = reg.registerIcon("makentmgreatagain:distill_ctrl_mid");
		IIcon cBase = reg.registerIcon("makentmgreatagain:distill_ctrl_base");
		this.recCtrlMid = IBlockCT.primeReceiver(reg, cMid.getIconName(), cMid);
		this.recCtrlBase = IBlockCT.primeReceiver(reg, cBase.getIconName(), cBase);

		IIcon sMid = reg.registerIcon("makentmgreatagain:distill_shell");
		IIcon sBase = reg.registerIcon("makentmgreatagain:distill_shell_base");
		this.recSideMid = IBlockCT.primeReceiver(reg, sMid.getIconName(), sMid);
		this.recSideBase = IBlockCT.primeReceiver(reg, sBase.getIconName(), sBase);

		this.recCtrlCores = new CTStitchReceiver[CTRL_CORE_TEX.length];
		this.recSideCores = new CTStitchReceiver[BlockDistillShell.CORE_SHELL_TEX.length];
		for(int i = 0; i < CTRL_CORE_TEX.length; i++) {
			IIcon ci = reg.registerIcon(CTRL_CORE_TEX[i]);
			this.recCtrlCores[i] = IBlockCT.primeReceiver(reg, ci.getIconName(), ci);
			IIcon si = reg.registerIcon(BlockDistillShell.CORE_SHELL_TEX[i]);
			this.recSideCores[i] = IBlockCT.primeReceiver(reg, si.getIconName(), si);
		}
	}

	@Override
	public IIcon[] getFragments(IBlockAccess world, int x, int y, int z, int side) {
		int meta = world.getBlockMetadata(x, y, z);
		TileEntity te = world.getTileEntity(x, y, z);
		boolean formed = te instanceof TileEntityDistillTower && ((TileEntityDistillTower) te).assembled;
		if(!formed) {
			return side == meta ? recUnformedFront.fragCache : recUnformedSide.fragCache;
		}

		TileEntityDistillTower tower = (TileEntityDistillTower) te;
		boolean isBase = tower.stats != null && tower.stats.sizeY > 0 && y == tower.stats.minY;
		int coreMeta = (!isBase && side >= 2) ? BlockDistillShell.detectLayerCoreMeta(world, x, y, z, side) : -1;

		if(side == meta) {
			if(isBase) return recCtrlBase.fragCache;
			if(coreMeta >= 0 && coreMeta < recCtrlCores.length) return recCtrlCores[coreMeta].fragCache;
			return recCtrlMid.fragCache;
		}
		if(isBase) return recSideBase.fragCache;
		if(coreMeta >= 0 && coreMeta < recSideCores.length) return recSideCores[coreMeta].fragCache;
		return recSideMid.fragCache;
	}

	@Override
	public boolean canConnect(IBlockAccess world, int x, int y, int z, Block block) {
		return block == ModBlocks.distill_shell;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int meta) {
		int front = (meta >= 2 && meta <= 5) ? meta : 3;
		return side == front ? iconFront : this.blockIcon;
	}

	@Override
	public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase player, ItemStack stack) {
		int i = MathHelper.floor_double(player.rotationYaw * 4.0F / 360.0F + 0.5D) & 3;
		if(i == 0) world.setBlockMetadataWithNotify(x, y, z, 2, 2);
		if(i == 1) world.setBlockMetadataWithNotify(x, y, z, 5, 2);
		if(i == 2) world.setBlockMetadataWithNotify(x, y, z, 3, 2);
		if(i == 3) world.setBlockMetadataWithNotify(x, y, z, 4, 2);
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player,
			int side, float hx, float hy, float hz) {
		if(world.isRemote) return true;
		if(player.isSneaking()) return false;

		TileEntity t = world.getTileEntity(x, y, z);
		if(!(t instanceof TileEntityDistillTower)) return true;
		TileEntityDistillTower te = (TileEntityDistillTower) t;

		if(!te.assembled) {
			assemble(world, x, y, z, player, te);
		} else {
			FMLNetworkHandler.openGui(player, MakeNTMGreatAgain.instance,
					MakeNTMGreatAgain.GUI_DISTILL_TOWER, world, x, y, z);
		}
		return true;
	}

	private void assemble(World world, int x, int y, int z, EntityPlayer player, TileEntityDistillTower te) {
		ForgeDirection backDir = ForgeDirection.getOrientation(world.getBlockMetadata(x, y, z)).getOpposite();
		DistillTowerValidator.ValidationResult res = DistillTowerValidator.validate(world, x, y, z, backDir);

		if(res.error != null) {
			ChatComponentTranslation msg = new ChatComponentTranslation("mnga.distill.msg.prefix", res.error);
			msg.getChatStyle().setColor(EnumChatFormatting.RED);
			player.addChatComponentMessage(msg);
			markBad(player, res.badPositions);
			te.disassemble();
			return;
		}

		// 1) 替换外壳、观察窗与端口为无缝成型壳（保留原方块记录供无损拆解）
		for(Map.Entry<BlockPos, Block> e : res.shellBlocks.entrySet()) {
			BlockPos p = e.getKey();
			Block orig = e.getValue();
			if(orig == ModBlocks.distill_glass) {
				world.setBlock(p.getX(), p.getY(), p.getZ(), ModBlocks.distill_shell_glass, 0, 3);
			} else {
				int meta = ((orig == ModBlocks.distill_port) ? 1 : 0) | ((p.getY() == res.stats.minY) ? 2 : 0);
				world.setBlock(p.getX(), p.getY(), p.getZ(), ModBlocks.distill_shell, meta, 3);
			}
			bindShellTile(world, p, orig, x, y, z);
		}

		// 2) 替换内部核心构件为可视核心占位壳（透过观察窗可直接看到塔内真实构件排布）
		for(Map.Entry<BlockPos, DistillCoreType> e : res.coreBlocks.entrySet()) {
			BlockPos p = e.getKey();
			DistillCoreType ct = e.getValue();
			Block orig = world.getBlock(p.getX(), p.getY(), p.getZ());
			world.setBlock(p.getX(), p.getY(), p.getZ(), ModBlocks.distill_shell_core, ct.meta, 3);
			bindShellTile(world, p, orig, x, y, z);
		}

		te.setup(res.ports, res.stats);

		ChatComponentTranslation ok = new ChatComponentTranslation("mnga.distill.msg.assembled",
				res.stats.sizeX, res.stats.sizeY, res.stats.sizeZ,
				String.format(Locale.ROOT, "%.1f", res.stats.effectiveStages));
		ok.getChatStyle().setColor(EnumChatFormatting.GREEN);
		player.addChatComponentMessage(ok);
		sendTowerDiagnostics(player, res.stats);
	}

	private static void bindShellTile(World world, BlockPos p, Block orig, int cx, int cy, int cz) {
		TileEntity st = world.getTileEntity(p.getX(), p.getY(), p.getZ());
		if(st instanceof TileEntityDistillShell) {
			TileEntityDistillShell shell = (TileEntityDistillShell) st;
			shell.orig = orig;
			shell.coreX = cx;
			shell.coreY = cy;
			shell.coreZ = cz;
			shell.markDirty();
		}
	}

	private static void sendTowerDiagnostics(EntityPlayer player, DistillTowerStats s) {
		if(player == null || s == null) return;
		int tankCap = TileEntityDistillTower.computeTankCapacity(s);
		ChatComponentTranslation head = new ChatComponentTranslation("mnga.distill.diag.header",
				s.sizeX, s.sizeY, s.sizeZ, s.interiorHeight, s.portCount, tankCap);
		head.getChatStyle().setColor(EnumChatFormatting.AQUA);
		player.addChatComponentMessage(head);

		ChatComponentTranslation thermal = new ChatComponentTranslation("mnga.distill.diag.thermal",
				String.format(Locale.ROOT, "%.1f", s.effectiveStages),
				String.format(Locale.ROOT, "%.1f", s.reboilerPower),
				String.format(Locale.ROOT, "%.1f", s.condenserCapacity),
				String.format(Locale.ROOT, "%.2f", s.refluxBalance));
		thermal.getChatStyle().setColor(s.refluxBalance >= 1.0F ? EnumChatFormatting.GREEN : EnumChatFormatting.YELLOW);
		player.addChatComponentMessage(thermal);

		String vacStatus = StatCollector.translateToLocal(s.isVacuumReady()
				? "mnga.distill.diag.vac_ready" : "mnga.distill.diag.vac_off");
		ChatComponentTranslation pack = new ChatComponentTranslation("mnga.distill.diag.packing",
				String.format(Locale.ROOT, "%.1f", s.copperEfficiency),
				String.format(Locale.ROOT, "%.1f", s.radScrubPower),
				vacStatus,
				Math.round(s.vacuumStrength * 100.0F));
		pack.getChatStyle().setColor(EnumChatFormatting.GRAY);
		player.addChatComponentMessage(pack);
	}

	private static void markBad(EntityPlayer player, List<int[]> bad) {
		if(!(player instanceof EntityPlayerMP) || bad == null || bad.isEmpty()) return;
		int limit = Math.min(32, bad.size());
		for(int i = 0; i < limit; i++) {
			int[] p = bad.get(i);
			NBTTagCompound data = new NBTTagCompound();
			data.setString("type", "marker");
			data.setInteger("color", 0xFF0000);
			data.setInteger("expires", 3000);
			data.setDouble("dist", 128.0D);
			com.hbm.handler.threading.PacketThreading.createSendToThreadedPacket(
					new com.hbm.packet.toclient.AuxParticlePacketNT(data, p[0], p[1], p[2]),
					(EntityPlayerMP) player);
		}
	}

	@Override
	public void breakBlock(World world, int x, int y, int z, Block block, int meta) {
		TileEntity t = world.getTileEntity(x, y, z);
		if(t instanceof TileEntityDistillTower) {
			TileEntityDistillTower te = (TileEntityDistillTower) t;
			if(!world.isRemote && te.slots != null) {
				for(int i = 0; i < te.slots.length; i++) {
					ItemStack stack = te.slots[i];
					if(stack != null) {
						float rx = world.rand.nextFloat() * 0.8F + 0.1F;
						float ry = world.rand.nextFloat() * 0.8F + 0.1F;
						float rz = world.rand.nextFloat() * 0.8F + 0.1F;
						EntityItem ei = new EntityItem(world, x + rx, y + ry, z + rz, stack.copy());
						world.spawnEntityInWorld(ei);
						te.slots[i] = null;
					}
				}
			}
			te.disassemble();
		}
		super.breakBlock(world, x, y, z, block, meta);
	}

	@Override
	@cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.AQUA + StatCollector.translateToLocal("mnga.distill.controller.desc1"));
		list.add(EnumChatFormatting.GOLD + StatCollector.translateToLocal("mnga.distill.controller.desc2"));
		list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("mnga.distill.controller.desc3"));
		if(Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT)) {
			list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("mnga.distill.controller.shift1"));
			list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("mnga.distill.controller.shift2"));
			list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("mnga.distill.controller.shift3"));
			list.add(EnumChatFormatting.YELLOW + StatCollector.translateToLocal("mnga.distill.controller.shift_wd"));
			list.add(EnumChatFormatting.AQUA + StatCollector.translateToLocal("mnga.distill.controller.shift_cd"));
		} else {
			list.add(EnumChatFormatting.DARK_GRAY + "" + EnumChatFormatting.ITALIC
					+ StatCollector.translateToLocal("mnga.distill.tooltip.hold_shift"));
		}
	}

	@Override
	public boolean hasComparatorInputOverride() {
		return true;
	}

	@Override
	public int getComparatorInputOverride(World world, int x, int y, int z, int side) {
		TileEntity te = world.getTileEntity(x, y, z);
		return te instanceof TileEntityDistillTower ? ((TileEntityDistillTower) te).getComparatorValue() : 0;
	}
}
