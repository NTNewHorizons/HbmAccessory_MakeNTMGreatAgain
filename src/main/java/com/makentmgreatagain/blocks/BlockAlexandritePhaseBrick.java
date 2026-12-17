package com.makentmgreatagain.blocks;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import com.hbm.blocks.ITooltipProvider;
import com.hbm.blocks.network.BlockCablePaintable;
import com.hbm.interfaces.ICopiable;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.europa.ItemMinerHeadlampMod;
import com.makentmgreatagain.init.ModBlocks;

import api.hbm.block.IToolable;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.Facing;
import net.minecraft.util.IIcon;
import net.minecraft.world.Explosion;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

/**
 * 可喷漆光敏相变砖（普通全方块渲染 + 零每 tick 开销 TileEntity 涂装伪装 + HBM 设定工具复制）：
 * <ul>
 *   <li>Metadata 位定义：{@code bit 0} 极性（0 = 见光虚化 / 隐形墙门，1 = 见光凝实 / 光控踏板桥）；
 *       {@code bit 1} 环境人造光（BlockLight &ge; 9）或红石/同极性连锁激发；
 *       {@code bit 2} 玩家便携光源近距临时激发（30 tick 自动衰减）；</li>
 *   <li>实心态：显示喷漆伪装方块贴图（未喷漆时为默认工业晶核全方块），严格气密、完整碰撞、遮光；</li>
 *   <li>虚化态：半透明紫红晶格可穿行、透光、视为开放通道；</li>
 *   <li>右键实心方块喷漆伪装；螺丝刀清除涂装（未喷漆时可切极性）；拆弹器直接切换相变极性；支持 HBM 设定工具复制涂装与极性；</li>
 *   <li>只能被爆炸破坏并 100% 完整回收本体。</li>
 * </ul>
 */
public class BlockAlexandritePhaseBrick extends BlockContainer implements ITooltipProvider, IToolable {

	public static final int LIGHT_THRESHOLD = 9;
	private static final int NETWORK_MAX_RADIUS = 8;
	private static final int NETWORK_MAX_BLOCKS = 64;
	private static final int PORTABLE_MAX_RADIUS = 4;
	private static final int PORTABLE_MAX_BLOCKS = 32;
	private static final int PORTABLE_HOLD_TICKS = 30;
	private static final int ANTISUFFOCATE_RETRY_TICKS = 10;

	private static final int[][] DIRS = new int[][] {
		{ 1, 0, 0 }, { -1, 0, 0 },
		{ 0, 1, 0 }, { 0, -1, 0 },
		{ 0, 0, 1 }, { 0, 0, -1 }
	};

	private static boolean updatingNetwork = false;

	@SideOnly(Side.CLIENT) private IIcon iconGhost;

	public BlockAlexandritePhaseBrick() {
		super(Material.rock);
		setBlockName("alexandrite_phase_brick");
		setBlockTextureName(MakeNTMGreatAgain.MODID + ":alexandrite_phase_solid");
		setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		setStepSound(soundTypeStone);
		setBlockUnbreakable();
		setResistance(15.0F);
		setTickRandomly(true);
		this.useNeighborBrightness = true;
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		return new TileEntityPhaseBrick();
	}

	public static boolean isLightSolidPolarity(int meta) {
		return (meta & 1) != 0;
	}

	public static boolean isExcitedMeta(int meta) {
		return (meta & 6) != 0;
	}

	public static boolean isGhostMeta(int meta) {
		boolean excited = isExcitedMeta(meta);
		return isLightSolidPolarity(meta) ? !excited : excited;
	}

	@Override
	public int getRenderType() {
		return 0;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public int getRenderBlockPass() {
		return 0;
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
	public int getLightOpacity(IBlockAccess world, int x, int y, int z) {
		return isGhostMeta(world.getBlockMetadata(x, y, z)) ? 0 : 255;
	}

	@Override
	public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
		if(isGhostMeta(world.getBlockMetadata(x, y, z))) {
			return null;
		}
		return super.getCollisionBoundingBoxFromPool(world, x, y, z);
	}

	@Override
	public boolean canCollideCheck(int meta, boolean hitIfLiquid) {
		return true;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public boolean shouldSideBeRendered(IBlockAccess world, int x, int y, int z, int side) {
		Block neighbor = world.getBlock(x, y, z);
		if(neighbor == this) {
			int ox = x - Facing.offsetsXForSide[side];
			int oy = y - Facing.offsetsYForSide[side];
			int oz = z - Facing.offsetsZForSide[side];
			boolean selfGhost = isGhostMeta(world.getBlockMetadata(ox, oy, oz));
			boolean otherGhost = isGhostMeta(world.getBlockMetadata(x, y, z));
			return selfGhost != otherGhost;
		}
		return super.shouldSideBeRendered(world, x, y, z, side);
	}

	@Override
	public boolean canDropFromExplosion(Explosion explosion) {
		return false;
	}

	@Override
	public void onBlockExploded(World world, int x, int y, int z, Explosion explosion) {
		super.onBlockExploded(world, x, y, z, explosion);
		if(!world.isRemote) {
			dropBlockAsItem(world, x, y, z, new ItemStack(this, 1, 0));
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		this.blockIcon = reg.registerIcon(MakeNTMGreatAgain.MODID + ":alexandrite_phase_solid");
		this.iconGhost = reg.registerIcon(MakeNTMGreatAgain.MODID + ":alexandrite_phase_ghost");
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int meta) {
		return isGhostMeta(meta)
				? (this.iconGhost != null ? this.iconGhost : this.blockIcon)
				: this.blockIcon;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(IBlockAccess world, int x, int y, int z, int side) {
		int meta = world.getBlockMetadata(x, y, z);
		if(isGhostMeta(meta)) {
			return this.iconGhost != null ? this.iconGhost : this.blockIcon;
		}
		TileEntity tile = world.getTileEntity(x, y, z);
		if(tile instanceof TileEntityPhaseBrick) {
			TileEntityPhaseBrick te = (TileEntityPhaseBrick) tile;
			if(te.paintBlock != null) {
				IIcon painted = te.paintBlock.getIcon(side, te.paintMeta);
				if(painted != null) {
					return painted;
				}
			}
		}
		return this.blockIcon;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public int colorMultiplier(IBlockAccess world, int x, int y, int z) {
		if(isGhostMeta(world.getBlockMetadata(x, y, z))) {
			return 0xFFFFFF;
		}
		TileEntity tile = world.getTileEntity(x, y, z);
		if(tile instanceof TileEntityPhaseBrick) {
			TileEntityPhaseBrick te = (TileEntityPhaseBrick) tile;
			if(te.paintBlock != null) {
				return te.paintBlock.getRenderColor(te.paintMeta);
			}
		}
		return 0xFFFFFF;
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player,
			int side, float fX, float fY, float fZ) {
		ItemStack stack = player.getHeldItem();
		if(stack != null && stack.getItem() instanceof ItemBlock) {
			ItemBlock ib = (ItemBlock) stack.getItem();
			Block block = ib.field_150939_a;
			if(BlockCablePaintable.allowedPaint(block, this)) {
				TileEntity tile = world.getTileEntity(x, y, z);
				if(tile instanceof TileEntityPhaseBrick) {
					TileEntityPhaseBrick te = (TileEntityPhaseBrick) tile;
					if(te.paintBlock == null) {
						if(!world.isRemote) {
							te.paintBlock = block;
							te.paintMeta = stack.getItemDamage() & 15;
							te.markDirty();
							world.markBlockForUpdate(x, y, z);
						}
						return true;
					}
				}
			}
		}
		return super.onBlockActivated(world, x, y, z, player, side, fX, fY, fZ);
	}

	@Override
	public void onBlockAdded(World world, int x, int y, int z) {
		super.onBlockAdded(world, x, y, z);
		if(!world.isRemote) {
			int polarity = world.getBlockMetadata(x, y, z) & 1;
			recalculateNetwork(world, x, y, z, polarity, false);
		}
	}

	@Override
	public void onNeighborBlockChange(World world, int x, int y, int z, Block neighbor) {
		if(world.isRemote || updatingNetwork) return;
		int polarity = world.getBlockMetadata(x, y, z) & 1;
		recalculateNetwork(world, x, y, z, polarity, true);
	}

	@Override
	public void breakBlock(World world, int x, int y, int z, Block block, int meta) {
		super.breakBlock(world, x, y, z, block, meta);
		if(world.isRemote || updatingNetwork) return;
		int polarity = meta & 1;
		for(int[] d : DIRS) {
			int nx = x + d[0], ny = y + d[1], nz = z + d[2];
			if(ny > 0 && ny < 255 && world.blockExists(nx, ny, nz) && world.getBlock(nx, ny, nz) == this) {
				if((world.getBlockMetadata(nx, ny, nz) & 1) == polarity) {
					recalculateNetwork(world, nx, ny, nz, polarity, false);
				}
			}
		}
	}

	@Override
	public void updateTick(World world, int x, int y, int z, Random rand) {
		if(world.isRemote) return;
		int meta = world.getBlockMetadata(x, y, z);
		int polarity = meta & 1;

		if((meta & 4) != 0) {
			if(hasPortableLightPlayerNear(world, x, y, z)) {
				world.scheduleBlockUpdate(x, y, z, this, PORTABLE_HOLD_TICKS);
			} else {
				int cleared = meta & ~4;
				boolean wasGhost = isGhostMeta(meta);
				boolean willBeGhost = isGhostMeta(cleared);
				if(wasGhost && !willBeGhost && hasLivingEntityInside(world, x, y, z)) {
					world.scheduleBlockUpdate(x, y, z, this, ANTISUFFOCATE_RETRY_TICKS);
				} else {
					updatingNetwork = true;
					try {
						world.setBlockMetadataWithNotify(x, y, z, cleared, 3);
					} finally {
						updatingNetwork = false;
					}
					if(wasGhost != willBeGhost) {
						world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "random.orb", 0.25F, willBeGhost ? 1.35F : 0.85F);
					}
				}
			}
		}

		recalculateNetwork(world, x, y, z, polarity, true);
	}

	@Override
	public boolean onScrew(World world, EntityPlayer player, int x, int y, int z, int side,
			float fX, float fY, float fZ, ToolType tool) {
		if(tool == ToolType.SCREWDRIVER) {
			TileEntity tile = world.getTileEntity(x, y, z);
			if(tile instanceof TileEntityPhaseBrick) {
				TileEntityPhaseBrick te = (TileEntityPhaseBrick) tile;
				if(te.paintBlock != null) {
					if(!world.isRemote) {
						te.paintBlock = null;
						te.paintMeta = 0;
						te.markDirty();
						world.markBlockForUpdate(x, y, z);
					}
					return true;
				}
			}
			return togglePolarity(world, player, x, y, z);
		}

		if(tool == ToolType.DEFUSER) {
			return togglePolarity(world, player, x, y, z);
		}

		return false;
	}

	private boolean togglePolarity(World world, EntityPlayer player, int x, int y, int z) {
		if(world.isRemote) return true;
		int oldMeta = world.getBlockMetadata(x, y, z);
		int oldPolarity = oldMeta & 1;
		int newPolarity = oldPolarity ^ 1;
		applyPolarity(world, x, y, z, oldPolarity, newPolarity);

		world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "random.click", 0.6F, newPolarity == 1 ? 1.3F : 0.9F);
		if(player != null) {
			String key = newPolarity == 1 ? "mnga.phase_brick.mode.light_solid" : "mnga.phase_brick.mode.light_ghost";
			ChatComponentTranslation msg = new ChatComponentTranslation(key);
			msg.getChatStyle().setColor(newPolarity == 1 ? EnumChatFormatting.GREEN : EnumChatFormatting.LIGHT_PURPLE);
			player.addChatMessage(msg);
		}
		return true;
	}

	void applyPolarity(World world, int x, int y, int z, int oldPolarity, int newPolarity) {
		int oldMeta = world.getBlockMetadata(x, y, z);
		int nextMeta = (oldMeta & ~1) | (newPolarity & 1);

		updatingNetwork = true;
		try {
			world.setBlockMetadataWithNotify(x, y, z, nextMeta, 3);
		} finally {
			updatingNetwork = false;
		}

		recalculateNetwork(world, x, y, z, newPolarity & 1, false);
		if((oldPolarity & 1) != (newPolarity & 1)) {
			for(int[] d : DIRS) {
				int nx = x + d[0], ny = y + d[1], nz = z + d[2];
				if(ny > 0 && ny < 255 && world.blockExists(nx, ny, nz)
						&& world.getBlock(nx, ny, nz) == this
						&& (world.getBlockMetadata(nx, ny, nz) & 1) == (oldPolarity & 1)) {
					recalculateNetwork(world, nx, ny, nz, oldPolarity & 1, false);
				}
			}
		}
	}

	/**
	 * 供玩家近距轮询调用：当火把/光源放在 2~5 格远未触发邻居更新时，及时同步环境光状态。
	 *
	 * @param allowDecayCheck 是否允许对“已激发但本格无直接光源”的连锁砖发起整网复核（由调用方限频，避免连片墙体重复 BFS）
	 * @return 本次是否实际执行了一次整网 BFS 复核
	 */
	public boolean syncAmbientLightAt(World world, int x, int y, int z, boolean allowDecayCheck) {
		if(world.isRemote || updatingNetwork) return false;
		int meta = world.getBlockMetadata(x, y, z);
		boolean currentlyFlagged = (meta & 2) != 0;
		boolean localExcited = isLocallyStaticallyExcited(world, x, y, z);
		if(localExcited && !currentlyFlagged) {
			recalculateNetwork(world, x, y, z, meta & 1, true);
			return true;
		}
		if(!localExcited && currentlyFlagged && allowDecayCheck) {
			recalculateNetwork(world, x, y, z, meta & 1, true);
			return true;
		}
		return false;
	}

	/** 供玩家携带便携光源靠近时调用：临时激发同极性相连砖群（最多 32 格），30 tick 无光源后自动恢复。 */
	public void triggerPortableLight(World world, int startX, int startY, int startZ) {
		if(world.isRemote || updatingNetwork) return;
		if(!world.blockExists(startX, startY, startZ) || world.getBlock(startX, startY, startZ) != this) return;
		if((world.getBlockMetadata(startX, startY, startZ) & 4) != 0) return;

		int polarity = world.getBlockMetadata(startX, startY, startZ) & 1;
		ArrayDeque<int[]> queue = new ArrayDeque<int[]>();
		Set<Long> visited = new HashSet<Long>();
		queue.add(new int[] { startX, startY, startZ });
		visited.add(packPos(startX, startY, startZ));

		boolean anyStateFlipped = false;
		boolean toGhost = false;

		updatingNetwork = true;
		try {
			while(!queue.isEmpty() && visited.size() <= PORTABLE_MAX_BLOCKS) {
				int[] pos = queue.poll();
				int bx = pos[0], by = pos[1], bz = pos[2];
				int meta = world.getBlockMetadata(bx, by, bz);

				if((meta & 4) == 0) {
					int newMeta = meta | 4;
					boolean wasGhost = isGhostMeta(meta);
					boolean willBeGhost = isGhostMeta(newMeta);
					if(!(wasGhost && !willBeGhost && hasLivingEntityInside(world, bx, by, bz))) {
						world.setBlockMetadataWithNotify(bx, by, bz, newMeta, 3);
						if(wasGhost != willBeGhost) {
							anyStateFlipped = true;
							toGhost = willBeGhost;
						}
					}
					world.scheduleBlockUpdate(bx, by, bz, this, PORTABLE_HOLD_TICKS);
				}

				for(int[] d : DIRS) {
					int nx = bx + d[0], ny = by + d[1], nz = bz + d[2];
					if(ny <= 0 || ny >= 255) continue;
					if(Math.abs(nx - startX) > PORTABLE_MAX_RADIUS
							|| Math.abs(ny - startY) > PORTABLE_MAX_RADIUS
							|| Math.abs(nz - startZ) > PORTABLE_MAX_RADIUS) {
						continue;
					}
					long key = packPos(nx, ny, nz);
					if(visited.contains(key) || visited.size() >= PORTABLE_MAX_BLOCKS) continue;
					if(world.blockExists(nx, ny, nz) && world.getBlock(nx, ny, nz) == this
							&& (world.getBlockMetadata(nx, ny, nz) & 1) == polarity) {
						visited.add(key);
						queue.add(new int[] { nx, ny, nz });
					}
				}
			}
		} finally {
			updatingNetwork = false;
		}

		if(anyStateFlipped) {
			world.playSoundEffect(startX + 0.5D, startY + 0.5D, startZ + 0.5D, "random.orb", 0.3F, toGhost ? 1.35F : 0.85F);
		}
	}

	private void recalculateNetwork(World world, int startX, int startY, int startZ, int polarity, boolean playSound) {
		if(updatingNetwork) return;
		if(!world.blockExists(startX, startY, startZ) || world.getBlock(startX, startY, startZ) != this) return;

		List<int[]> members = new ArrayList<int[]>();
		ArrayDeque<int[]> queue = new ArrayDeque<int[]>();
		Set<Long> visited = new HashSet<Long>();

		queue.add(new int[] { startX, startY, startZ });
		visited.add(packPos(startX, startY, startZ));

		boolean networkExcited = false;

		while(!queue.isEmpty() && members.size() < NETWORK_MAX_BLOCKS) {
			int[] pos = queue.poll();
			int bx = pos[0], by = pos[1], bz = pos[2];
			members.add(pos);

			boolean local = isLocallyStaticallyExcited(world, bx, by, bz);
			TileEntity memberTe = world.getTileEntity(bx, by, bz);
			if(memberTe instanceof TileEntityPhaseBrick) {
				((TileEntityPhaseBrick) memberTe).lastLocalState = local ? 1 : 0;
			}
			if(local) {
				networkExcited = true;
			}

			for(int[] d : DIRS) {
				int nx = bx + d[0], ny = by + d[1], nz = bz + d[2];
				if(ny <= 0 || ny >= 255) continue;
				if(Math.abs(nx - startX) > NETWORK_MAX_RADIUS
						|| Math.abs(ny - startY) > NETWORK_MAX_RADIUS
						|| Math.abs(nz - startZ) > NETWORK_MAX_RADIUS) {
					continue;
				}
				long key = packPos(nx, ny, nz);
				if(visited.contains(key) || visited.size() >= NETWORK_MAX_BLOCKS) continue;
				if(world.blockExists(nx, ny, nz) && world.getBlock(nx, ny, nz) == this
						&& (world.getBlockMetadata(nx, ny, nz) & 1) == polarity) {
					visited.add(key);
					queue.add(new int[] { nx, ny, nz });
				}
			}
		}

		boolean anyStateFlipped = false;
		boolean toGhost = false;

		updatingNetwork = true;
		try {
			for(int[] pos : members) {
				int bx = pos[0], by = pos[1], bz = pos[2];
				int oldMeta = world.getBlockMetadata(bx, by, bz);
				int newMeta = networkExcited ? (oldMeta | 2) : (oldMeta & ~2);
				if(newMeta == oldMeta) continue;

				boolean wasGhost = isGhostMeta(oldMeta);
				boolean willBeGhost = isGhostMeta(newMeta);

				if(wasGhost && !willBeGhost && hasLivingEntityInside(world, bx, by, bz)) {
					world.scheduleBlockUpdate(bx, by, bz, this, ANTISUFFOCATE_RETRY_TICKS);
					continue;
				}

				world.setBlockMetadataWithNotify(bx, by, bz, newMeta, 3);
				if(wasGhost != willBeGhost) {
					anyStateFlipped = true;
					toGhost = willBeGhost;
				}
			}
		} finally {
			updatingNetwork = false;
		}

		if(playSound && anyStateFlipped) {
			world.playSoundEffect(startX + 0.5D, startY + 0.5D, startZ + 0.5D, "random.orb", 0.35F, toGhost ? 1.35F : 0.85F);
		}
	}

	private static boolean isLocallyStaticallyExcited(World world, int x, int y, int z) {
		if(world.isBlockIndirectlyGettingPowered(x, y, z)) {
			return true;
		}
		// 同时判定太阳光（SkyLight - skylightSubtracted）与人造方块光（BlockLight），覆盖本格及 6 个相邻面
		if(getEffectiveLightAt(world, x, y, z) >= LIGHT_THRESHOLD) {
			return true;
		}
		for(int[] d : DIRS) {
			int nx = x + d[0], ny = y + d[1], nz = z + d[2];
			if(getEffectiveLightAt(world, nx, ny, nz) >= LIGHT_THRESHOLD) {
				return true;
			}
		}
		return false;
	}

	private static int getEffectiveLightAt(World world, int x, int y, int z) {
		if(y < 0) return 0;
		if(y >= 256) return Math.max(0, 15 - world.skylightSubtracted);
		if(!world.blockExists(x, y, z)) return 0;
		Chunk ch = world.getChunkFromChunkCoords(x >> 4, z >> 4);
		if(ch == null) return 0;
		return ch.getBlockLightValue(x & 15, y, z & 15, world.skylightSubtracted);
	}

	@SuppressWarnings("rawtypes")
	private static boolean hasLivingEntityInside(World world, int x, int y, int z) {
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(x, y, z, x + 1.0D, y + 1.0D, z + 1.0D);
		List list = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
		return list != null && !list.isEmpty();
	}

	@SuppressWarnings("rawtypes")
	private static boolean hasPortableLightPlayerNear(World world, int x, int y, int z) {
		AxisAlignedBB area = AxisAlignedBB.getBoundingBox(
				x - 4.5D, y - 4.5D, z - 4.5D,
				x + 5.5D, y + 5.5D, z + 5.5D);
		List players = world.getEntitiesWithinAABB(EntityPlayer.class, area);
		if(players == null || players.isEmpty()) return false;
		for(int i = 0; i < players.size(); i++) {
			EntityPlayer p = (EntityPlayer) players.get(i);
			if(p != null && p.isEntityAlive() && isPlayerCarryingPortableLight(p)) {
				return true;
			}
		}
		return false;
	}

	/** 判定玩家是否佩戴工业矿灯，或手持火把、酸性荧光棒、红石火把、萤石等高亮度光源方块。 */
	public static boolean isPlayerCarryingPortableLight(EntityPlayer player) {
		if(player == null) return false;
		if(ItemMinerHeadlampMod.hasEquipped(player)) return true;

		ItemStack held = player.getHeldItem();
		if(held == null || held.getItem() == null) return false;
		Block heldBlock = Block.getBlockFromItem(held.getItem());
		if(heldBlock == null || heldBlock == Blocks.air) return false;
		if(heldBlock == Blocks.torch
				|| heldBlock == Blocks.redstone_torch
				|| heldBlock == Blocks.glowstone
				|| heldBlock == Blocks.lit_pumpkin
				|| (ModBlocks.acid_glowstick != null && heldBlock == ModBlocks.acid_glowstick)) {
			return true;
		}
		return heldBlock.getLightValue() >= 10;
	}

	private static long packPos(int x, int y, int z) {
		return (((long) x & 0x3FFFFFFL) << 38) | (((long) z & 0x3FFFFFFL) << 12) | ((long) y & 0xFFFL);
	}

	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.YELLOW + I18nUtil.resolveKey("trait.tile.depth"));
		this.addStandardInfo(stack, player, list, ext);
	}

	/**
	 * 轻量涂装与环境光感知 TileEntity：
	 * - 每 16 tick 按坐标错峰检测一次太阳光/人造光/红石变化，仅在本格局部状态真正翻转时才触发一次整网重算；
	 * - 与 HBM 可喷漆导管/电缆共用 {@code paintblock}/{@code paintmeta} 键，支持 HBM 设定工具互通复制。
	 */
	public static class TileEntityPhaseBrick extends TileEntity implements ICopiable {

		public Block paintBlock;
		public int paintMeta;
		/** 服务端本地静态光源状态缓存：-1 = 未初始化，0 = 暗/无信号，1 = 有光/有信号。 */
		transient int lastLocalState = -1;

		@Override
		public void updateEntity() {
			if(this.worldObj == null || this.worldObj.isRemote) return;
			long phase = (this.worldObj.getTotalWorldTime()
					+ (this.xCoord * 31L) + (this.yCoord * 17L) + (this.zCoord * 13L)) & 15L;
			if(phase != 0L) return;

			Block self = this.worldObj.getBlock(this.xCoord, this.yCoord, this.zCoord);
			if(!(self instanceof BlockAlexandritePhaseBrick)) return;
			BlockAlexandritePhaseBrick brick = (BlockAlexandritePhaseBrick) self;

			int nowLocal = isLocallyStaticallyExcited(this.worldObj, this.xCoord, this.yCoord, this.zCoord) ? 1 : 0;
			if(this.lastLocalState == -1) {
				int meta = this.worldObj.getBlockMetadata(this.xCoord, this.yCoord, this.zCoord);
				boolean flagged = (meta & 2) != 0;
				this.lastLocalState = nowLocal;
				if((nowLocal == 1 && !flagged) || (nowLocal == 0 && flagged)) {
					brick.recalculateNetwork(this.worldObj, this.xCoord, this.yCoord, this.zCoord, meta & 1, false);
				}
				return;
			}

			if(nowLocal != this.lastLocalState) {
				this.lastLocalState = nowLocal;
				int meta = this.worldObj.getBlockMetadata(this.xCoord, this.yCoord, this.zCoord);
				brick.recalculateNetwork(this.worldObj, this.xCoord, this.yCoord, this.zCoord, meta & 1, true);
			}
		}

		@Override
		public Packet getDescriptionPacket() {
			NBTTagCompound nbt = new NBTTagCompound();
			this.writeToNBT(nbt);
			return new S35PacketUpdateTileEntity(this.xCoord, this.yCoord, this.zCoord, 0, nbt);
		}

		@Override
		public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity pkt) {
			this.readFromNBT(pkt.func_148857_g());
			if(this.worldObj != null) {
				this.worldObj.markBlockForUpdate(this.xCoord, this.yCoord, this.zCoord);
			}
		}

		@Override
		public void readFromNBT(NBTTagCompound nbt) {
			super.readFromNBT(nbt);
			this.paintBlock = null;
			if(nbt.hasKey("paintName")) {
				Block b = Block.getBlockFromName(nbt.getString("paintName"));
				if(b != null && b != Blocks.air) {
					this.paintBlock = b;
				}
			} else if(nbt.hasKey("block")) {
				int id = nbt.getInteger("block");
				this.paintBlock = id == 0 ? null : Block.getBlockById(id);
			}
			this.paintMeta = nbt.getInteger("meta") & 15;
		}

		@Override
		public void writeToNBT(NBTTagCompound nbt) {
			super.writeToNBT(nbt);
			if(this.paintBlock != null) {
				String regName = Block.blockRegistry.getNameForObject(this.paintBlock);
				if(regName != null && !regName.isEmpty()) {
					nbt.setString("paintName", regName);
				}
				nbt.setInteger("block", Block.getIdFromBlock(this.paintBlock));
			}
			nbt.setInteger("meta", this.paintMeta);
		}

		@Override
		public NBTTagCompound getSettings(World world, int x, int y, int z) {
			NBTTagCompound nbt = new NBTTagCompound();
			if(this.paintBlock != null) {
				nbt.setInteger("paintblock", Block.getIdFromBlock(this.paintBlock));
				nbt.setInteger("paintmeta", this.paintMeta);
			}
			nbt.setInteger("phasePolarity", world.getBlockMetadata(x, y, z) & 1);
			return nbt;
		}

		@Override
		public void pasteSettings(NBTTagCompound nbt, int index, World world, EntityPlayer player, int x, int y, int z) {
			if(world == null || world.isRemote || nbt == null) return;
			boolean changed = false;

			if(nbt.hasKey("paintblock")) {
				Block candidate = Block.getBlockById(nbt.getInteger("paintblock"));
				if(candidate != null && BlockCablePaintable.allowedPaint(candidate, ModBlocks.alexandrite_phase_brick)) {
					this.paintBlock = candidate;
					this.paintMeta = nbt.getInteger("paintmeta") & 15;
					changed = true;
				}
			} else if(nbt.hasKey("phasePolarity") && this.paintBlock != null) {
				// 从未喷漆的相变砖复制过来时，同步清掉目标涂装
				this.paintBlock = null;
				this.paintMeta = 0;
				changed = true;
			}

			if(nbt.hasKey("phasePolarity")) {
				int newPol = nbt.getInteger("phasePolarity") & 1;
				int oldPol = world.getBlockMetadata(x, y, z) & 1;
				if(newPol != oldPol && ModBlocks.alexandrite_phase_brick instanceof BlockAlexandritePhaseBrick) {
					((BlockAlexandritePhaseBrick) ModBlocks.alexandrite_phase_brick).applyPolarity(world, x, y, z, oldPol, newPol);
				}
			}

			if(changed) {
				this.markDirty();
				world.markBlockForUpdate(x, y, z);
			}
		}
	}
}
