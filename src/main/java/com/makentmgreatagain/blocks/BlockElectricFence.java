package com.makentmgreatagain.blocks;

import java.util.List;
import java.util.Random;

import com.hbm.blocks.ITooltipProvider;
import com.hbm.lib.ModDamageSource;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.init.ModAchievements;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.tileentity.TileEntityElectricFencePost;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFence;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;

/**
 * 高压电铁丝网（中间网片，无 TileEntity，零每 tick 开销）：
 * <ul>
 *   <li>像 HBM 金属铁丝网一样四向自动连接，支持任意高度自由堆叠；</li>
 *   <li>{@code meta == 0} 未通电，{@code meta == 1..10} 通电带电（对应 1~10 级电力档位）；</li>
 *   <li>通电状态由端点 {@link BlockElectricFencePost} 统一扩散维护，触碰直接扣血，站立在上方直接清除目标。</li>
 * </ul>
 */
public class BlockElectricFence extends BlockFence implements ITooltipProvider {

	/** 由 ClientProxy 注册时分配，避免专用服务端静态加载 RenderingRegistry。 */
	public static int renderID = -1;

	public static final float SHOCK_DAMAGE = 8.0F;

	@SideOnly(Side.CLIENT)
	public IIcon iconOn;
	@SideOnly(Side.CLIENT)
	public IIcon iconPost;

	public BlockElectricFence() {
		super("", Material.iron);
		setHardness(5.0F);
		setResistance(15.0F);
		setStepSound(soundTypeMetal);
	}

	@Override
	public int getRenderType() {
		return renderID;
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
	public int damageDropped(int meta) {
		return 0;
	}

	@Override
	@SuppressWarnings("rawtypes")
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		this.addStandardInfo(stack, player, list, ext);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		this.blockIcon = reg.registerIcon(MakeNTMGreatAgain.MODID + ":electric_fence");
		this.iconOn = reg.registerIcon(MakeNTMGreatAgain.MODID + ":electric_fence_on");
		this.iconPost = reg.registerIcon(MakeNTMGreatAgain.MODID + ":electric_fence_thin_post");
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int meta) {
		return meta > 0 ? this.iconOn : this.blockIcon;
	}

	@Override
	public boolean canConnectFenceTo(IBlockAccess world, int x, int y, int z) {
		Block b = world.getBlock(x, y, z);
		if(b == this || b == ModBlocks.electric_fence_post) return true;
		return b.getMaterial().isOpaque() && b.renderAsNormalBlock() && b.getMaterial() != Material.gourd;
	}

	@Override
	@SuppressWarnings("rawtypes")
	public void addCollisionBoxesToList(World world, int x, int y, int z, AxisAlignedBB aabb, List list, Entity entity) {
		boolean zNeg = this.canConnectFenceTo(world, x, y, z - 1);
		boolean zPos = this.canConnectFenceTo(world, x, y, z + 1);
		boolean xNeg = this.canConnectFenceTo(world, x - 1, y, z);
		boolean xPos = this.canConnectFenceTo(world, x + 1, y, z);

		// 顶部若无继续堆叠的电铁丝网，保留 1.5 格防翻越高度；叠高时每格严格 1.0 高实现无缝叠加
		Block above = world.getBlock(x, y + 1, z);
		float maxY = (above == this || above == ModBlocks.electric_fence_post) ? 1.0F : 1.5F;

		float minX = 0.40F;
		float maxX = 0.60F;
		float minZ = 0.40F;
		float maxZ = 0.60F;

		if(zNeg) minZ = 0.0F;
		if(zPos) maxZ = 1.0F;
		if(zNeg || zPos) {
			this.setBlockBounds(minX, 0.0F, minZ, maxX, maxY, maxZ);
			addCol(world, x, y, z, aabb, list, entity);
		}

		minZ = 0.40F;
		maxZ = 0.60F;
		if(xNeg) minX = 0.0F;
		if(xPos) maxX = 1.0F;
		if(xNeg || xPos || (!zNeg && !zPos)) {
			this.setBlockBounds(minX, 0.0F, minZ, maxX, maxY, maxZ);
			addCol(world, x, y, z, aabb, list, entity);
		}

		if(zNeg) minZ = 0.0F;
		if(zPos) maxZ = 1.0F;
		this.setBlockBounds(minX, 0.0F, minZ, maxX, 1.0F, maxZ);
	}

	@SuppressWarnings({ "rawtypes", "unchecked" })
	private void addCol(World world, int x, int y, int z, AxisAlignedBB aabb, List list, Entity entity) {
		AxisAlignedBB box = this.getCollisionBoundingBoxFromPool(world, x, y, z);
		if(box != null && aabb.intersectsWith(box)) {
			list.add(box);
		}
	}

	/**
	 * 站在通电铁丝网或供电柱上方时的即死/彻底抹除逻辑：
	 * 不走任何护甲、事件、无敌帧或常规死亡判定；
	 * 对所有模组的非玩家实体直接清零血量、绕过覆写的 setDead/setHealth，并从世界、区块与客户端追踪器中强制剔除。
	 *
	 * @param hardErase 是否处于安全时机（如 TileEntity tick 中，非 loadedEntityList 迭代期），
	 *                  为 {@code true} 时直接从 loadedEntityList / Chunk / EntityTracker 强制剔除。
	 */
	public static void instantEliminate(Entity entity, boolean hardErase) {
		if(entity == null || entity.worldObj == null || entity.worldObj.isRemote) return;
		if(entity instanceof EntityPlayer) {
			EntityPlayer player = (EntityPlayer) entity;
			if(player.capabilities.isCreativeMode) return;
			// 防止玩家停留在死亡界面时每 tick 重复触发 onDeath 刷屏死亡消息
			if(player.isDead || player.deathTime > 0 || player.getHealth() <= 0.0F) return;
			player.setHealth(0.0F);
			player.onDeath(ModDamageSource.electricity);
			ModAchievements.unlock(player, ModAchievements.electric_law);
			return;
		}

		// 若命中多部件 Boss 子碰撞箱（如末影龙及同类模组 Boss），同步抹除主体
		if(entity instanceof EntityDragonPart) {
			Object parent = ((EntityDragonPart) entity).entityDragonObj;
			if(parent instanceof Entity && parent != entity) {
				instantEliminate((Entity) parent, hardErase);
			}
		}

		World world = entity.worldObj;
		try {
			if(entity.ridingEntity != null) entity.mountEntity(null);
			if(entity.riddenByEntity != null) entity.riddenByEntity.mountEntity(null);
		} catch(Throwable ignored) {
		}

		if(entity instanceof EntityLivingBase) {
			EntityLivingBase living = (EntityLivingBase) entity;
			try {
				living.setHealth(0.0F);
			} catch(Throwable ignored) {
			}
			// 直接写 DataWatcher 血量槽位，绕过部分模组 Boss 对 setHealth() 的覆写拦截
			try {
				living.getDataWatcher().updateObject(6, Float.valueOf(0.0F));
			} catch(Throwable ignored) {
			}
			living.deathTime = 20;
		}

		try {
			entity.setDead();
		} catch(Throwable ignored) {
		}
		entity.isDead = true;

		if(hardErase) {
			try {
				world.removePlayerEntityDangerously(entity);
			} catch(Throwable ignored) {
			}
			try {
				if(entity.addedToChunk) {
					Chunk chunk = world.getChunkFromChunkCoords(entity.chunkCoordX, entity.chunkCoordZ);
					if(chunk != null) {
						chunk.removeEntity(entity);
					}
				}
			} catch(Throwable ignored) {
			}
			try {
				world.loadedEntityList.remove(entity);
			} catch(Throwable ignored) {
			}
			if(world instanceof WorldServer) {
				try {
					((WorldServer) world).getEntityTracker().removeEntityFromAllTrackingPlayers(entity);
				} catch(Throwable ignored) {
				}
			}
		} else {
			try {
				world.removeEntity(entity);
			} catch(Throwable ignored) {
			}
		}
	}

	public static void instantEliminate(Entity entity) {
		instantEliminate(entity, false);
	}

	@Override
	public void onEntityWalking(World world, int x, int y, int z, Entity entity) {
		if(world.isRemote) return;
		if(world.getBlockMetadata(x, y, z) > 0) {
			instantEliminate(entity);
		}
	}

	@Override
	public void onEntityCollidedWithBlock(World world, int x, int y, int z, Entity entity) {
		if(world.isRemote) return;
		int level = world.getBlockMetadata(x, y, z);
		if(level <= 0) return;

		// 若任意实体位于网片上方，直接跳过后续判定执行清除
		if(entity.boundingBox != null && entity.boundingBox.minY >= y + 0.9D) {
			instantEliminate(entity);
			return;
		}

		if(!(entity instanceof EntityLivingBase)) return;
		if(entity instanceof EntityPlayer && ((EntityPlayer) entity).capabilities.isCreativeMode) return;

		EntityLivingBase living = (EntityLivingBase) entity;
		if(!living.isEntityAlive() || living.getHealth() <= 0.0F) return;
		if(living.hurtResistantTime > 0) return;

		// 扣除关联供电柱对应电力等级的电击放电耗电（若全部供电柱已没电则不触发电击）
		if(!TileEntityElectricFencePost.consumeShockPowerNear(world, x, y, z, level)) {
			world.setBlockMetadataWithNotify(x, y, z, 0, 3);
			return;
		}

		// 直接修改生命值，无视护甲、附魔、抗性提升与任何减伤机制
		float damage = TileEntityElectricFencePost.getDirectDamage(level);
		float newHp = living.getHealth() - damage;
		if(newHp <= 0.0F) {
			living.setHealth(0.0F);
			living.onDeath(ModDamageSource.electricity);
			if(living instanceof EntityPlayer) {
				ModAchievements.unlock((EntityPlayer) living, ModAchievements.electric_law);
			}
		} else {
			living.setHealth(newHp);
			living.hurtTime = living.maxHurtTime = 10;
			living.hurtResistantTime = 20;
			world.setEntityState(living, (byte) 2);
		}

		living.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 40, 1));

		double dx = living.posX - (x + 0.5D);
		double dz = living.posZ - (z + 0.5D);
		double dist = Math.sqrt(dx * dx + dz * dz);
		if(dist < 0.01D) {
			dx = 0.0D;
			dz = 1.0D;
			dist = 1.0D;
		}
		living.motionX = (dx / dist) * 0.45D;
		living.motionY = 0.22D;
		living.motionZ = (dz / dist) * 0.45D;
		living.velocityChanged = true;

		world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "random.fizz", 0.55F, 1.8F + world.rand.nextFloat() * 0.4F);
	}

	@Override
	public void onBlockAdded(World world, int x, int y, int z) {
		super.onBlockAdded(world, x, y, z);
		if(!world.isRemote) {
			TileEntityElectricFencePost.notifyNetworkDirty(world, x, y, z);
		}
	}

	@Override
	public void breakBlock(World world, int x, int y, int z, Block block, int meta) {
		super.breakBlock(world, x, y, z, block, meta);
		if(!world.isRemote) {
			TileEntityElectricFencePost.notifyNetworkDirty(world, x, y, z);
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void randomDisplayTick(World world, int x, int y, int z, Random rand) {
		if(world.getBlockMetadata(x, y, z) <= 0) return;
		if(rand.nextInt(5) != 0) return;
		double px = x + 0.35D + rand.nextDouble() * 0.30D;
		double py = y + 0.20D + rand.nextDouble() * 0.65D;
		double pz = z + 0.35D + rand.nextDouble() * 0.30D;
		world.spawnParticle("reddust", px, py, pz, 0.20D, 0.85D, 1.0D);
	}
}
