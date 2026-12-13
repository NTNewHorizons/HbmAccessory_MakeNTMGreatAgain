package com.makentmgreatagain.europa;

import java.util.Random;

import com.makentmgreatagain.ModCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

/**
 * 欧罗巴火山带原生矿物植物 —— 「硅刺黑蕨」：
 * <ul>
 *   <li>黑灰金属质感、锋利如黑曜石碎片的硅化晶叶丛，扎根于火山玄武岩与荒岩地表，免疫高温与酸雨；</li>
 *   <li>生物穿行时会陷入轻微减速并被锋利硅叶割伤（对敌对生物同样生效，可移植作基地外围天然拒马）；</li>
 *   <li>本体方块物品可直接粉碎/离心提取石英粉、硅粒与铁粉，<b>禁止放入工业种植站</b>。</li>
 * </ul>
 */
public class BlockSilicaThornFern extends Block {

	public static final DamageSource DMG_SILICA_FERN = new DamageSource("mnga.silica_fern")
			.setDamageBypassesArmor()
			.setDamageIsAbsolute();

	private static final String TAG_LAST_FERN_HIT = "mngaSilicaFernHitTick";
	private static final long HIT_INTERVAL_TICKS = 10L;

	public BlockSilicaThornFern() {
		super(Material.plants);
		this.setBlockName("silica_thorn_fern");
		this.setCreativeTab(ModCreativeTabs.TAB_RESOURCES);
		this.setHardness(0.75F);
		this.setResistance(6.0F);
		this.setStepSound(soundTypeGlass);
		this.setTickRandomly(true);
		this.setBlockBounds(0.12F, 0.0F, 0.12F, 0.88F, 0.82F, 0.88F);
	}

	@Override
	public void onEntityCollidedWithBlock(World world, int x, int y, int z, Entity entity) {
		if(entity == null || !entity.isEntityAlive()) return;
		if(entity instanceof com.makentmgreatagain.europa.entity.EntityAcidPitcher) return;
		if(entity instanceof EntityPlayer && ((EntityPlayer) entity).capabilities.isCreativeMode
				&& ((EntityPlayer) entity).capabilities.isFlying) return;

		// 精确 75% 强力硅刺缠挂减速（敌我通吃）+ 彻底禁止在黑蕨内部起跳
		entity.setInWeb();
		if(entity.motionY > 0.0D) {
			entity.motionY = 0.0D;
		}

		if(world.isRemote || !(entity instanceof EntityLivingBase)) return;
		if(entity instanceof EntityPlayer && ((EntityPlayer) entity).capabilities.isCreativeMode) return;

		EntityLivingBase living = (EntityLivingBase) entity;

		// 碰触瞬间立刻掉血，随后严格每 10 tick 无视护甲直接扣 2 滴血
		long now = world.getTotalWorldTime();
		long lastHit = living.getEntityData().getLong(TAG_LAST_FERN_HIT);
		if(lastHit == 0L || now < lastHit || (now - lastHit) >= HIT_INTERVAL_TICKS) {
			living.getEntityData().setLong(TAG_LAST_FERN_HIT, now);
			living.hurtResistantTime = 0;
			living.attackEntityFrom(DMG_SILICA_FERN, 2.0F);
		}
	}

	@Override
	public void updateTick(World world, int x, int y, int z, Random rand) {
		if(world.isRemote) return;
		if(!canBlockStay(world, x, y, z)) {
			world.func_147480_a(x, y, z, true);
		}
	}

	@Override
	public boolean canPlaceBlockAt(World world, int x, int y, int z) {
		Block below = world.getBlock(x, y - 1, z);
		return isValidSubstrate(below);
	}

	public static boolean isValidSubstrate(Block b) {
		if(b == null) return false;
		if(com.hbm.blocks.ModBlocks.basalt != null && b == com.hbm.blocks.ModBlocks.basalt) return true;
		if(com.hbm.blocks.ModBlocks.stone_resource != null && b == com.hbm.blocks.ModBlocks.stone_resource) return true;
		if(com.makentmgreatagain.init.ModBlocks.ore_volcanic_sinter != null
				&& b == com.makentmgreatagain.init.ModBlocks.ore_volcanic_sinter) return true;
		return b == Blocks.stone || b == Blocks.cobblestone || b == Blocks.obsidian
				|| b == Blocks.gravel || b == Blocks.netherrack || b == Blocks.dirt || b == Blocks.sand;
	}

	@Override
	public boolean canBlockStay(World world, int x, int y, int z) {
		return canPlaceBlockAt(world, x, y, z);
	}

	@Override
	public void onNeighborBlockChange(World world, int x, int y, int z, Block neighbor) {
		if(!canBlockStay(world, x, y, z)) {
			world.func_147480_a(x, y, z, true);
		}
	}

	@Override
	public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
		return null;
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
		return 1;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void randomDisplayTick(World world, int x, int y, int z, Random rand) {
		if(rand.nextInt(32) == 0 && com.hbm.blocks.ModBlocks.basalt != null
				&& world.getBlock(x, y - 1, z) == com.hbm.blocks.ModBlocks.basalt) {
			world.spawnParticle("smoke", x + 0.25D + rand.nextDouble() * 0.5D,
					y + 0.25D, z + 0.25D + rand.nextDouble() * 0.5D, 0.0D, 0.015D, 0.0D);
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		this.blockIcon = reg.registerIcon("makentmgreatagain:silica_thorn_fern");
	}
}
