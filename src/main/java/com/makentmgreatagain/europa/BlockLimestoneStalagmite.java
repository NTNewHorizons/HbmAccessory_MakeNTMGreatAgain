package com.makentmgreatagain.europa;

import java.util.ArrayList;
import java.util.Random;

import com.hbm.blocks.BlockEnums.EnumStoneType;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.europa.entity.EntityFluoriteGolem;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * 欧罗巴「石灰石笋」（正立钟乳石造型，2 格高阶梯尖锥，外壳直接复用 HBM 石灰石贴图）：
 * <ul>
 *   <li>meta 0：真·石灰石矿物石笋（下段）；meta 2：真·石灰石矿物石笋（上段尖顶）；</li>
 *   <li>meta 1：伪装氟晶石魔石笋（下段）；meta 3：伪装氟晶石魔石笋（上段尖顶）；</li>
 *   <li><b>外观、碰撞箱、名称、挖掘速度与硬度完全一致</b>，开采前绝对无法分辨真假；</li>
 *   <li>挖掉任意一段（仅需挖一次，自动同步移除配对段）后揭晓真相：
 *     <ul>
 *       <li>真矿物石笋：掉落 <b>2–4× 钙粉</b> + <b>1–3× 萤石</b>；</li>
 *       <li>拟态石魔石笋：外壳轰然碎裂，原地唤醒一只 <b>氟晶石魔</b>（{@link EntityFluoriteGolem}）直扑挖掘者！</li>
 *     </ul>
 *   </li>
 * </ul>
 */
public class BlockLimestoneStalagmite extends Block {

	public static final int META_MINERAL_BOTTOM = 0;
	public static final int META_MIMIC_BOTTOM   = 1;
	public static final int META_MINERAL_TOP    = 2;
	public static final int META_MIMIC_TOP      = 3;

	public static int renderID = -1;

	public BlockLimestoneStalagmite() {
		super(Material.rock);
		setBlockName("limestone_stalagmite");
		setHardness(2.0F);
		setResistance(10.0F);
		setHarvestLevel("pickaxe", 0);
		setStepSound(soundTypeStone);
		setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
	}

	public static boolean isTopMeta(int meta) {
		return meta >= 2;
	}

	public static boolean isMimicMeta(int meta) {
		return (meta & 1) == 1;
	}

	/** 便捷放置整根 2 格高石灰石笋（mimic=true 为氟晶石魔拟态，false 为真矿物石笋）。 */
	public static boolean placeStalagmite(World world, int x, int baseY, int z, boolean mimic) {
		if(world == null || baseY <= 1 || baseY >= 253) return false;
		int botMeta = mimic ? META_MIMIC_BOTTOM : META_MINERAL_BOTTOM;
		int topMeta = mimic ? META_MIMIC_TOP : META_MINERAL_TOP;
		world.setBlock(x, baseY, z, com.makentmgreatagain.init.ModBlocks.limestone_stalagmite, botMeta, 2);
		world.setBlock(x, baseY + 1, z, com.makentmgreatagain.init.ModBlocks.limestone_stalagmite, topMeta, 2);
		return true;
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
	public int getRenderType() {
		return renderID;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		// 运行期直接复用 HBM 石灰石贴图，确保与欧罗巴大面积石灰石无缝融合
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int meta) {
		if(com.hbm.blocks.ModBlocks.stone_resource != null) {
			IIcon lime = com.hbm.blocks.ModBlocks.stone_resource.getIcon(side, EnumStoneType.LIMESTONE.ordinal());
			if(lime != null) return lime;
		}
		return Blocks.stone.getIcon(side, 0);
	}

	@Override
	public void setBlockBoundsBasedOnState(IBlockAccess world, int x, int y, int z) {
		int meta = world.getBlockMetadata(x, y, z);
		if(isTopMeta(meta)) {
			this.setBlockBounds(0.21875F, 0.0F, 0.21875F, 0.78125F, 1.0F, 0.78125F);
		} else {
			this.setBlockBounds(0.0625F, 0.0F, 0.0625F, 0.9375F, 1.0F, 0.9375F);
		}
	}

	@Override
	public void setBlockBoundsForItemRender() {
		this.setBlockBounds(0.125F, 0.0F, 0.125F, 0.875F, 1.0F, 0.875F);
	}

	@Override
	public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
		int meta = world.getBlockMetadata(x, y, z);
		if(isTopMeta(meta)) {
			return AxisAlignedBB.getBoundingBox(x + 0.25D, y, z + 0.25D, x + 0.75D, y + 0.95D, z + 0.75D);
		}
		return AxisAlignedBB.getBoundingBox(x + 0.125D, y, z + 0.125D, x + 0.875D, y + 1.0D, z + 0.875D);
	}

	@Override
	public boolean canPlaceBlockAt(World world, int x, int y, int z) {
		if(y <= 1 || y >= 253) return false;
		Block below = world.getBlock(x, y - 1, z);
		if(below == null || !below.isOpaqueCube()) return false;
		Block above = world.getBlock(x, y + 1, z);
		return above == null || above.isReplaceable(world, x, y + 1, z);
	}

	@Override
	public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
		if(world.isRemote) return;
		int meta = world.getBlockMetadata(x, y, z);
		if(!isTopMeta(meta)) {
			int topMeta = isMimicMeta(meta) ? META_MIMIC_TOP : META_MINERAL_TOP;
			world.setBlock(x, y + 1, z, this, topMeta, 2);
		}
	}

	@Override
	public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z, boolean willHarvest) {
		int meta = world.getBlockMetadata(x, y, z);
		boolean top = isTopMeta(meta);
		boolean mimic = isMimicMeta(meta);
		int baseY = top ? (y - 1) : y;
		int otherY = top ? (y - 1) : (y + 1);

		// 必须先移除当前被挖块本身，再清除配对段：
		// 若先删底段再调 super，底段变更会触发顶段 onNeighborBlockChange 提前把顶段删成空气，
		// 导致 super.removedByPlayer 返回 false，挖尖顶时零掉落且不刷拟态氟晶石魔。
		boolean removed = super.removedByPlayer(world, player, x, y, z, willHarvest);

		if(removed && !world.isRemote) {
			if(world.getBlock(x, otherY, z) == this) {
				world.setBlockToAir(x, otherY, z);
			}
			if(mimic) {
				// 创造模式下潜行拆除允许安静清理；其余情况（生存挖掘或创造直接测试）均立即破壳唤醒氟晶石魔
				boolean silentCreativeDelete = (player != null && player.capabilities.isCreativeMode && player.isSneaking());
				if(!silentCreativeDelete) {
					revealFluoriteGolem(world, x, baseY, z, player);
				}
			}
		}
		return removed;
	}

	@Override
	public void onNeighborBlockChange(World world, int x, int y, int z, Block neighbor) {
		if(world.isRemote) return;
		if(world.getBlock(x, y, z) != this) return;
		int meta = world.getBlockMetadata(x, y, z);
		boolean top = isTopMeta(meta);
		boolean mimic = isMimicMeta(meta);

		if(top) {
			// 下段已不存在时清理残留顶段（不重复结算掉落/石魔）
			if(world.getBlock(x, y - 1, z) != this) {
				world.setBlockToAir(x, y, z);
			}
			return;
		}

		// 若底段下方的支撑方块被挖空：先原子清除底段自身，防止删顶段时邻居通知重入导致结算两次
		Block below = world.getBlock(x, y - 1, z);
		if(below == null || !below.isOpaqueCube()) {
			if(!world.setBlockToAir(x, y, z)) return;
			if(world.getBlock(x, y + 1, z) == this) {
				world.setBlockToAir(x, y + 1, z);
			}
			if(mimic) {
				EntityPlayer near = world.getClosestVulnerablePlayer(x + 0.5D, y + 1.0D, z + 0.5D, 16.0D);
				revealFluoriteGolem(world, x, y, z, near);
			} else {
				this.dropBlockAsItem(world, x, y, z, meta, 0);
			}
		}
	}

	private static void revealFluoriteGolem(World world, int x, int baseY, int z, EntityPlayer triggerPlayer) {
		world.playSoundEffect(x + 0.5D, baseY + 1.0D, z + 0.5D, "mob.irongolem.hit", 1.35F, 0.55F);
		world.playSoundEffect(x + 0.5D, baseY + 1.0D, z + 0.5D, "dig.glass", 1.15F, 0.80F);

		EntityFluoriteGolem golem = new EntityFluoriteGolem(world);
		float yaw = triggerPlayer != null
				? (float) (Math.atan2(triggerPlayer.posZ - (z + 0.5D), triggerPlayer.posX - (x + 0.5D)) * 180.0D / Math.PI) - 90.0F
				: world.rand.nextFloat() * 360.0F;
		golem.setLocationAndAngles(x + 0.5D, baseY + 0.05D, z + 0.5D, yaw, 0.0F);
		golem.rotationYawHead = yaw;
		golem.renderYawOffset = yaw;
		golem.triggerAwaken(triggerPlayer);
		world.spawnEntityInWorld(golem);
	}

	@Override
	public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int metadata, int fortune) {
		ArrayList<ItemStack> drops = new ArrayList<ItemStack>();
		// 拟态石魔挖碎后直接现出本体，不从方块阶段额外掉矿
		if(isMimicMeta(metadata)) {
			return drops;
		}
		Random r = world != null ? world.rand : new Random();
		int bonus = Math.max(0, fortune);
		// 真·石灰石笋：2~4 个钙粉 + 1~3 个萤石（受时运小幅增产）
		if(com.hbm.items.ModItems.powder_calcium != null) {
			int calc = 2 + r.nextInt(3) + (bonus > 0 ? r.nextInt(bonus + 1) : 0);
			drops.add(new ItemStack(com.hbm.items.ModItems.powder_calcium, calc));
		}
		if(com.hbm.items.ModItems.fluorite != null) {
			int fluo = 1 + r.nextInt(3) + (bonus > 0 ? r.nextInt(bonus + 1) : 0);
			drops.add(new ItemStack(com.hbm.items.ModItems.fluorite, fluo));
		}
		return drops;
	}

	@Override
	public boolean canSilkHarvest(World world, EntityPlayer player, int x, int y, int z, int metadata) {
		return false;
	}
}
