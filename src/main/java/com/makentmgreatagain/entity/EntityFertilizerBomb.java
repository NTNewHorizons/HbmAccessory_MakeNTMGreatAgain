package com.makentmgreatagain.entity;

import java.util.List;

import com.hbm.handler.threading.PacketThreading;
import com.hbm.packet.toclient.AuxParticlePacketNT;
import com.hbm.util.ArmorRegistry;
import com.hbm.util.ArmorRegistry.HazardClass;
import com.hbm.util.ArmorUtil;
import com.makentmgreatagain.items.ItemFertilizerBomb;

import cpw.mods.fml.common.network.NetworkRegistry.TargetPoint;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

/**
 * 催熟炸弹投掷实体：落地爆开一团氨气肥料雾区（{@link EntityFertilizerMist}），
 * 持续提供范围增肥、成熟自动收割补种与雾心聚拢堆叠。
 *
 * <p>普通版 7×7 持续 25 秒（单倍产出），金坷垃版 15×15 持续 45 秒（双倍产出并灌满附近工业种植站）；
 * 起爆瞬间对未戴防毒面具/防护服的附近玩家施加 3 秒氨味反胃。</p>
 */
public class EntityFertilizerBomb extends EntityThrowable {

	private static final int DW_STACK = 10;

	public EntityFertilizerBomb(World world) {
		super(world);
	}

	public EntityFertilizerBomb(World world, EntityLivingBase thrower, ItemStack stack, float velocity) {
		super(world, thrower);
		setBombStack(stack);
		if(thrower != null) {
			float yaw = thrower.rotationYaw;
			float pitch = thrower.rotationPitch;
			double vx = -MathHelper.sin(yaw / 180.0F * (float) Math.PI) * MathHelper.cos(pitch / 180.0F * (float) Math.PI);
			double vz = MathHelper.cos(yaw / 180.0F * (float) Math.PI) * MathHelper.cos(pitch / 180.0F * (float) Math.PI);
			double vy = -MathHelper.sin((pitch + this.func_70183_g()) / 180.0F * (float) Math.PI);
			this.setThrowableHeading(vx, vy, vz, velocity, 1.0F);
		}
	}

	public EntityFertilizerBomb(World world, double x, double y, double z, ItemStack stack) {
		super(world, x, y, z);
		setBombStack(stack);
	}

	@Override
	protected void entityInit() {
		super.entityInit();
		this.dataWatcher.addObjectByDataType(DW_STACK, 5);
	}

	public void setBombStack(ItemStack stack) {
		if(stack != null) {
			ItemStack single = stack.copy();
			single.stackSize = 1;
			this.dataWatcher.updateObject(DW_STACK, single);
		}
	}

	public ItemStack getBombStack() {
		return this.dataWatcher.getWatchableObjectItemStack(DW_STACK);
	}

	public boolean isGolden() {
		ItemStack stack = getBombStack();
		return stack != null && stack.getItem() instanceof ItemFertilizerBomb
				&& ((ItemFertilizerBomb) stack.getItem()).isGolden();
	}

	@Override
	protected float getGravityVelocity() {
		return 0.038F;
	}

	@Override
	protected float func_70182_d() {
		return 0.85F;
	}

	@Override
	protected void onImpact(MovingObjectPosition mop) {
		if(this.worldObj.isRemote) return;

		boolean golden = isGolden();
		double impactX = (mop != null && mop.hitVec != null) ? mop.hitVec.xCoord : this.posX;
		double impactY = (mop != null && mop.hitVec != null) ? mop.hitVec.yCoord : this.posY;
		double impactZ = (mop != null && mop.hitVec != null) ? mop.hitVec.zCoord : this.posZ;
		if(mop != null && mop.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK && mop.sideHit == 1) {
			impactY = mop.blockY + 1.02D;
		}

		this.worldObj.playSoundEffect(impactX, impactY, impactZ,
				"random.fizz", 1.0F, golden ? 1.20F : 0.95F);
		this.worldObj.playSoundEffect(impactX, impactY, impactZ,
				"random.explode", 0.45F, golden ? 1.55F : 1.35F);
		sendImpactBurstParticles(impactX, impactY, impactZ, golden);

		EntityLivingBase thrower = getThrower();
		EntityPlayer throwerPlayer = (thrower instanceof EntityPlayer) ? (EntityPlayer) thrower : null;

		// 生成持续肥料雾气云团（自动替换同区域旧雾防无限叠加卡服）
		EntityFertilizerMist mist = new EntityFertilizerMist(this.worldObj, impactX, impactY, impactZ, golden, throwerPlayer);
		mist.replaceOverlappingMists();
		this.worldObj.spawnEntityInWorld(mist);

		// 氨味反胃：仅在起爆瞬间触发 3 秒，佩戴防毒面具或全套防护服可豁免
		double radius = golden ? EntityFertilizerMist.RADIUS_GOLDEN : EntityFertilizerMist.RADIUS_NORMAL;
		AxisAlignedBB playerBox = AxisAlignedBB.getBoundingBox(
				impactX - radius - 1.0D, impactY - 2.0D, impactZ - radius - 1.0D,
				impactX + radius + 1.0D, impactY + 4.5D, impactZ + radius + 1.0D);
		@SuppressWarnings("unchecked")
		List<EntityPlayer> players = this.worldObj.getEntitiesWithinAABB(EntityPlayer.class, playerBox);
		if(players != null) {
			for(int i = 0; i < players.size(); i++) {
				EntityPlayer player = players.get(i);
				if(player == null || hasAmmoniaMaskProtection(player)) continue;
				player.addPotionEffect(new PotionEffect(Potion.confusion.id, 60, 0));
			}
		}

		this.setDead();
	}

	private static boolean hasAmmoniaMaskProtection(EntityPlayer player) {
		if(player.capabilities.isCreativeMode) return true;
		if(ArmorRegistry.hasAnyProtection(player, 3, HazardClass.GAS_LUNG, HazardClass.GAS_MONOXIDE, HazardClass.GAS_BLISTERING)) {
			return true;
		}
		return ArmorUtil.checkForHazmat(player) || ArmorUtil.checkForHaz2(player);
	}

	/** 服务端直接通过网络粒子包广播起爆烟雾与骨粉星花，避免同 tick 调 setEntityState + setDead 在多人服丢包或错色。 */
	private void sendImpactBurstParticles(double x, double y, double z, boolean golden) {
		int bx = MathHelper.floor_double(x);
		int by = MathHelper.floor_double(y);
		int bz = MathHelper.floor_double(z);
		this.worldObj.playAuxSFX(2005, bx, by, bz, 0);

		int puffs = golden ? 8 : 5;
		double spread = golden ? 2.2D : 1.3D;
		int dim = this.worldObj.provider.dimensionId;
		for(int i = 0; i < puffs; i++) {
			double px = x + (this.rand.nextDouble() - 0.5D) * spread;
			double py = y + this.rand.nextDouble() * 0.65D;
			double pz = z + (this.rand.nextDouble() - 0.5D) * spread;
			NBTTagCompound fx = new NBTTagCompound();
			fx.setString("type", "tower");
			fx.setFloat("lift", 0.25F);
			fx.setFloat("base", golden ? 1.15F : 0.85F);
			fx.setFloat("max", golden ? 2.9F : 2.0F);
			fx.setInteger("life", 36 + this.rand.nextInt(14));
			fx.setInteger("color", golden ? 0xF0CC48 : 0x76D872);
			PacketThreading.createAllAroundThreadedPacket(
					new AuxParticlePacketNT(fx, px, py, pz),
					new TargetPoint(dim, px, py, pz, 64));
		}
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound nbt) {
		super.writeEntityToNBT(nbt);
		ItemStack stack = getBombStack();
		if(stack != null) nbt.setTag("stack", stack.writeToNBT(new NBTTagCompound()));
	}

	@Override
	public void readEntityFromNBT(NBTTagCompound nbt) {
		super.readEntityFromNBT(nbt);
		if(nbt.hasKey("stack")) {
			ItemStack stack = ItemStack.loadItemStackFromNBT(nbt.getCompoundTag("stack"));
			if(stack != null) setBombStack(stack);
		}
	}
}
