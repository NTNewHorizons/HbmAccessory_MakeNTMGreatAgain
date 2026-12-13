package com.makentmgreatagain.entity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import com.hbm.extprop.HbmLivingProps;
import com.hbm.handler.radiation.ChunkRadiationManager;
import com.hbm.util.ContaminationUtil;
import com.hbm.util.ContaminationUtil.ContaminationType;
import com.hbm.util.ContaminationUtil.HazardType;
import com.makentmgreatagain.brew.BrewData;
import com.makentmgreatagain.brew.BrewData.BrewEffect;
import com.makentmgreatagain.items.ItemIndustrialBottle;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityGolem;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

/**
 * 投掷型工业酒瓶实体：Shift+右键空气或由发射器掷出，落地碎裂后按酒瓶真实 NBT 触发对应战术/辅助效果：
 * <ul>
 *   <li>高度烈酒 / 高温自燃 → 废土莫洛托夫燃烧瓶；</li>
 *   <li>遇水反应 / 易燃易爆 → 落地冲击爆裂（遇水翻倍，不炸毁建筑方块）；</li>
 *   <li>致盲 → 闪光致盲瓶；放射性/迪伽马/石棉/煤尘 → 脏弹污染瓶；</li>
 *   <li>冰窖冷萃 → 灭火寒霜瓶；正面药酒/疗伤 → 范围群奶与友方泼洒增益；黑暗料理 → 敌怪剧毒泼洒。</li>
 * </ul>
 */
public class EntityThrownBottle extends EntityThrowable {

	private static final int DW_STACK = 10;
	/** 弹跳碎瓶异变标记：已弹跳一次后下次落地彻底碎裂；cooldown 防止同刻连续误判二次撞击 */
	private boolean bounced = false;
	private int bounceCooldown = 0;

	public EntityThrownBottle(World world) {
		super(world);
	}

	public EntityThrownBottle(World world, EntityLivingBase thrower, ItemStack bottleStack) {
		this(world, thrower, bottleStack, 0.85F);
	}

	public EntityThrownBottle(World world, EntityLivingBase thrower, ItemStack bottleStack, float velocity) {
		super(world, thrower);
		setBottleStack(bottleStack);
		if(thrower != null) {
			float yaw = thrower.rotationYaw;
			float pitch = thrower.rotationPitch;
			double vx = -MathHelper.sin(yaw / 180.0F * (float) Math.PI) * MathHelper.cos(pitch / 180.0F * (float) Math.PI);
			double vz = MathHelper.cos(yaw / 180.0F * (float) Math.PI) * MathHelper.cos(pitch / 180.0F * (float) Math.PI);
			double vy = -MathHelper.sin((pitch + this.func_70183_g()) / 180.0F * (float) Math.PI);
			this.setThrowableHeading(vx, vy, vz, velocity, 1.0F);
		}
	}

	public EntityThrownBottle(World world, double x, double y, double z, ItemStack bottleStack) {
		super(world, x, y, z);
		setBottleStack(bottleStack);
	}

	@Override
	protected void entityInit() {
		super.entityInit();
		this.dataWatcher.addObjectByDataType(DW_STACK, 5);
	}

	public void setBottleStack(ItemStack stack) {
		if(stack != null) {
			ItemStack single = stack.copy();
			single.stackSize = 1;
			this.dataWatcher.updateObject(DW_STACK, single);
		}
	}

	public ItemStack getBottleStack() {
		ItemStack st = this.dataWatcher.getWatchableObjectItemStack(DW_STACK);
		return st != null ? st : ItemIndustrialBottle.createEmpty(1);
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
	public void onUpdate() {
		if(this.bounceCooldown > 0) this.bounceCooldown--;
		super.onUpdate();
	}

	@Override
	@SuppressWarnings("unchecked")
	protected void onImpact(MovingObjectPosition mop) {
		if(this.worldObj.isRemote) return;
		if(this.bounceCooldown > 0) return;

		ItemStack stack = getBottleStack();
		BrewData d = ItemIndustrialBottle.isFilled(stack) ? BrewData.fromStack(stack) : null;

		this.worldObj.playSoundEffect(this.posX, this.posY, this.posZ,
				"dig.glass", 1.0F, 0.85F + this.rand.nextFloat() * 0.30F);
		this.worldObj.setEntityState(this, (byte) 3);

		if(d != null) {
			int cx = MathHelper.floor_double(this.posX);
			int cy = MathHelper.floor_double(this.posY);
			int cz = MathHelper.floor_double(this.posZ);
			EntityLivingBase thrower = getThrower();

			// 1) 冰窖冷萃 / 灭火酒：扑灭火焰并迟缓敌怪
			if(d.agingMode == BrewData.AGING_CRYO || d.extinguishFire) {
				for(int dx = -2; dx <= 2; dx++) {
					for(int dy = -1; dy <= 2; dy++) {
						for(int dz = -2; dz <= 2; dz++) {
							if(this.worldObj.getBlock(cx + dx, cy + dy, cz + dz) == Blocks.fire) {
								this.worldObj.setBlockToAir(cx + dx, cy + dy, cz + dz);
							}
						}
					}
				}
				List<EntityLivingBase> chillTargets = this.worldObj.getEntitiesWithinAABB(
						EntityLivingBase.class, this.boundingBox.expand(4.0D, 2.5D, 4.0D));
				for(EntityLivingBase e : chillTargets) {
					e.extinguish();
					if(!isFriendlyTarget(e, thrower)) {
						e.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 20 * 7, 1));
					}
				}
			}

			// 2) 高温流体 (>60°C) / 莫洛托夫燃烧瓶：范围内所有生物着火；高温熔融或高度烈酒同时引燃地面
			if(d.abv >= 75.0F || d.igniteBurp || d.hazHot > 0.0F) {
				double burnRadius = 3.5D + Math.min(12.5D, d.hazHot * 0.22D);
				int fireSecs = Math.min(45, d.hazHot > 0.0F ? Math.max(4, 3 + (int) (d.hazHot * 0.65F)) : (d.abv >= 90.0F ? 8 : 6));
				float burnDmg = d.hazHot >= 3.0F ? Math.min(60.0F, 3.0F + d.hazHot * 0.65F) : 2.0F;
				List<EntityLivingBase> burnTargets = this.worldObj.getEntitiesWithinAABB(
						EntityLivingBase.class, this.boundingBox.expand(burnRadius, 2.5D + Math.min(4.0D, d.hazHot * 0.08D), burnRadius));
				for(EntityLivingBase e : burnTargets) {
					e.setFire(fireSecs);
					if(d.abv >= 90.0F || d.hazHot >= 3.0F) {
						e.attackEntityFrom(DamageSource.onFire, burnDmg);
					}
				}
				if(d.abv >= 75.0F || d.hazHot >= 3.5F) {
					int fireRange = Math.min(11, 2 + (int) (d.hazHot * 0.18F));
					int patches = Math.min(42, (d.abv >= 88.0F || d.hazHot >= 5.0F ? 6 : 4) + (int) (d.hazHot * 0.65F));
					for(int p = 0; p < patches; p++) {
						int fx = cx + this.rand.nextInt(fireRange * 2 + 1) - fireRange;
						int fy = cy + this.rand.nextInt(3) - 1;
						int fz = cz + this.rand.nextInt(fireRange * 2 + 1) - fireRange;
						if(this.worldObj.isAirBlock(fx, fy, fz) && this.worldObj.getBlock(fx, fy - 1, fz).getMaterial().isSolid()) {
							this.worldObj.setBlock(fx, fy, fz, Blocks.fire);
						}
					}
				}
				this.worldObj.playSoundEffect(this.posX, this.posY, this.posZ, "mob.ghast.fireball", 0.7F, 1.15F);
			}

			// 3) 遇水反应 / 炸药易爆酒瓶：随复酿叠加当量真实放大爆破半径、实体伤害与弹坑（遇水对遇水反应物额外 ×1.6）
			if(d.hazHydro > 0.0F || d.hazExplosive > 0.0F) {
				boolean wetImpact = this.isInWater()
						|| this.worldObj.getBlock(cx, cy, cz).getMaterial() == Material.water
						|| this.worldObj.getBlock(cx, cy - 1, cz).getMaterial() == Material.water;
				float effPower = d.hazExplosive + d.hazHydro * (wetImpact ? 1.6F : 1.0F);
				boolean fiery = d.abv >= 70.0F || d.hazHot > 0.0F;
				ItemIndustrialBottle.triggerStackedBlast(this.worldObj, this.posX, this.posY, this.posZ, effPower, fiery, this);
			}

			// 4) 闪光致盲瓶（致盲半径与持续时间随 hazBlinding 叠加放大）
			if(d.hazBlinding > 0.0F) {
				double blindRadius = 6.0D + Math.min(18.0D, d.hazBlinding * 0.25D);
				int blindTicks = Math.min(20 * 45, 20 * 6 + (int) (d.hazBlinding * 10.0F));
				List<EntityLivingBase> blindTargets = this.worldObj.getEntitiesWithinAABB(
						EntityLivingBase.class, this.boundingBox.expand(blindRadius, 3.5D + Math.min(4.0D, d.hazBlinding * 0.08D), blindRadius));
				for(EntityLivingBase e : blindTargets) {
					e.addPotionEffect(new PotionEffect(Potion.blindness.id, blindTicks, 0));
					e.addPotionEffect(new PotionEffect(Potion.confusion.id, blindTicks + 40, 0));
				}
				this.worldObj.playSoundEffect(this.posX, this.posY, this.posZ, "fireworks.blast", 1.2F, 1.4F);
			}

			// 5) 脏弹污染瓶（放射性 / 迪伽马 / 石棉 / 煤尘）——污染范围与剂量均随复酿累加放大
			if(d.hazRadiation > 0.05F || d.hazDigamma > 0.0F || d.residualRad >= 1.0F
					|| d.hazAsbestos > 0.0F || d.hazCoal > 0.0F) {
				float envRad = Math.min(100_000.0F, d.hazRadiation * 2.5F + d.residualRad * 1.5F);
				if(envRad > 0.05F) {
					ChunkRadiationManager.proxy.incrementRad(this.worldObj, cx, cy, cz, envRad);
					if(envRad >= 40.0F) {
						float spread = envRad * 0.25F;
						ChunkRadiationManager.proxy.incrementRad(this.worldObj, cx + 2, cy, cz, spread);
						ChunkRadiationManager.proxy.incrementRad(this.worldObj, cx - 2, cy, cz, spread);
						ChunkRadiationManager.proxy.incrementRad(this.worldObj, cx, cy, cz + 2, spread);
						ChunkRadiationManager.proxy.incrementRad(this.worldObj, cx, cy, cz - 2, spread);
					}
				}
				double dirtyRadius = Math.min(24.0D, 5.0D + Math.log10(1.0D + d.hazRadiation + d.residualRad + d.hazAsbestos + d.hazCoal + d.hazDigamma * 50.0D) * 3.2D);
				List<EntityLivingBase> radTargets = this.worldObj.getEntitiesWithinAABB(
						EntityLivingBase.class, this.boundingBox.expand(dirtyRadius, 4.5D, dirtyRadius));
				float radDose = Math.min(25_000.0F, d.hazRadiation * 1.5F + d.residualRad);
				for(EntityLivingBase e : radTargets) {
					if(radDose > 0.5F) {
						ContaminationUtil.contaminate(e, HazardType.RADIATION, ContaminationType.CREATIVE, radDose);
					}
					if(d.hazDigamma > 0.0F) {
						ContaminationUtil.applyDigammaData(e, Math.min(6.0F, d.hazDigamma * 2.0F));
					}
					if(d.hazAsbestos > 0.0F) {
						HbmLivingProps.incrementAsbestos(e, (int) Math.max(10, Math.min(600, d.hazAsbestos * 12.0F)));
					}
					if(d.hazCoal > 0.0F) {
						HbmLivingProps.incrementBlackLung(e, (int) Math.max(10, Math.min(600, d.hazCoal * 12.0F)));
					}
				}
			}

			// 6) 带电弧光瓶：感电周围敌怪
			if(d.specialTrait == BrewData.TRAIT_ARC_DISCHARGE) {
				List<EntityLivingBase> shockTargets = this.worldObj.getEntitiesWithinAABB(
						EntityLivingBase.class, this.boundingBox.expand(4.5D, 2.5D, 4.5D));
				for(EntityLivingBase e : shockTargets) {
					if(isFriendlyTarget(e, thrower)) continue;
					e.attackEntityFrom(DamageSource.magic, 4.0F);
					e.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 20 * 4, 1));
				}
				this.worldObj.playSoundEffect(this.posX, this.posY, this.posZ, "random.fizz", 0.9F, 1.6F);
			}

			// 6B) 继承自原料的特殊掉落/砸碎机制（含 EMP/巧克力牛奶/故障物品/DRX香烟/粉金苹果等）与核爆装药/衰变引爆
			if(d.dropMask != BrewData.DROP_NONE) {
				ItemIndustrialBottle.triggerDropBehaviors(this.worldObj, this.posX, this.posY, this.posZ, d, this, false);
			}
			if(d.isNukeArmed()) {
				ItemIndustrialBottle.triggerNukeDetonation(this.worldObj, this.posX, this.posY, this.posZ, d);
			}
			if(d.decayMaxTicks > 0) {
				int timer = stack.hasTagCompound() ? stack.stackTagCompound.getInteger("decayTimer") : 0;
				float ratio = Math.min(1.0F, (float) timer / (float) Math.max(1, d.decayMaxTicks));
				float power = 2.5F + ratio * 3.0F;
				this.worldObj.newExplosion(this, this.posX, this.posY, this.posZ, power, true, false);
				ChunkRadiationManager.proxy.incrementRad(this.worldObj, cx, cy, cz, 40.0F + ratio * 40.0F);
			}

			// 7) 药效泼洒：
			//    - 所有负面效果（中毒/凋零/腐蚀瞬间伤害/反胃/失明等）对范围内全部生物（含玩家与友方）均生效！
			//    - 正面增益、疗伤、解毒与净辐对范围内友方生效（天然起泡酒泼洒范围显著扩大）
			boolean trash = d.flavorTags.contains("工业垃圾") || d.flavorTags.contains("发酵翻车");
			double splashRadius = d.hasCellarFlag(BrewData.CELLAR_BIT_SPARKLING) ? 5.4D : 3.6D;
			if(d.hasCellarFlag(BrewData.CELLAR_BIT_SPARKLING)) {
				this.worldObj.playSoundEffect(this.posX, this.posY, this.posZ, "random.pop", 1.0F, 1.3F);
			}
			List<EntityLivingBase> splashTargets = this.worldObj.getEntitiesWithinAABB(
					EntityLivingBase.class, this.boundingBox.expand(splashRadius, 2.8D, splashRadius));
			for(EntityLivingBase e : splashTargets) {
				boolean friendly = isFriendlyTarget(e, thrower);

				// 7a. 先净化旧负面状态（若瓶内同时掺了剧毒/强酸，随后仍会照常生效）
				if(friendly && !trash && d.cureDebuffs) {
					Collection<PotionEffect> active = new ArrayList<PotionEffect>(e.getActivePotionEffects());
					for(PotionEffect pe : active) {
						int pid = pe.getPotionID();
						if(pid >= 0 && pid < Potion.potionTypes.length && Potion.potionTypes[pid] != null
								&& com.hbm.potion.HbmPotion.getIsBadEffect(Potion.potionTypes[pid])) {
							e.removePotionEffect(pid);
						}
					}
				}

				// 7b. 负面效果（腐蚀瞬间伤害 / 毒性凋零 / 污染中毒 / 致盲反胃等）无差别作用于范围内所有生物
				for(int i = 0; i < d.effects.size(); i++) {
					BrewEffect be = d.effects.get(i);
					if(be.potionId < 0 || be.potionId >= Potion.potionTypes.length) continue;
					Potion p = Potion.potionTypes[be.potionId];
					if(p != null && com.hbm.potion.HbmPotion.getIsBadEffect(p)) {
						if(p.isInstant()) {
							p.affectEntity(thrower, e, be.amplifier, 1.0D);
						} else {
							e.addPotionEffect(new PotionEffect(be.potionId, Math.max(80, be.durationTicks), be.amplifier));
						}
					}
				}

				if(friendly && !trash) {
					if(d.cleanseRad > 0.05F) {
						float curRad = HbmLivingProps.getRadiation(e);
						HbmLivingProps.setRadiation(e, Math.max(0.0F, curRad - d.cleanseRad * 0.7F));
					}
					if(d.instantHeal > 0.1F) {
						e.heal(d.instantHeal * 0.7F);
					}
					for(int i = 0; i < d.effects.size(); i++) {
						BrewEffect be = d.effects.get(i);
						if(be.potionId < 0 || be.potionId >= Potion.potionTypes.length) continue;
						Potion p = Potion.potionTypes[be.potionId];
						if(p != null && !com.hbm.potion.HbmPotion.getIsBadEffect(p)) {
							boolean treatInstant = p.isInstant() && !(be.potionId == Potion.field_76443_y.id && be.durationTicks > 20);
							if(treatInstant) {
								p.affectEntity(thrower, e, be.amplifier, 1.0D);
							} else {
								e.addPotionEffect(new PotionEffect(be.potionId, Math.max(60, (int) (be.durationTicks * 0.6F)), be.amplifier));
							}
						}
					}
				} else if(!friendly) {
					if(trash || d.blendDepth >= 2) {
						e.addPotionEffect(new PotionEffect(Potion.poison.id, 20 * 6, 0));
						e.addPotionEffect(new PotionEffect(Potion.weakness.id, 20 * 8, 0));
					}
				}
			}
		}

		// 弹跳碎瓶异变：首次落点炸完后向上弹跳一次，二次落点再触发一次碎裂效果（含核爆/黑洞等毁灭级掉落物时不重复双爆）
		if(d != null && d.hasCellarMut(BrewData.MUT_FLAG_BOUNCE_THROW) && !this.bounced
				&& !d.isNukeArmed() && !d.hasDropHazard()) {
			this.bounced = true;
			this.bounceCooldown = 4;
			this.posY += 0.45D;
			this.motionX = this.motionX * 0.45D + (this.rand.nextDouble() - 0.5D) * 0.16D;
			this.motionY = 0.40D;
			this.motionZ = this.motionZ * 0.45D + (this.rand.nextDouble() - 0.5D) * 0.16D;
			this.worldObj.playSoundEffect(this.posX, this.posY, this.posZ, "random.pop", 0.9F, 1.25F);
			return;
		}

		this.setDead();
	}

	private static boolean isFriendlyTarget(EntityLivingBase e, EntityLivingBase thrower) {
		if(e instanceof EntityPlayer) return true;
		if(e instanceof EntityVillager || e instanceof EntityGolem) return true;
		if(e instanceof EntityTameable && ((EntityTameable) e).isTamed()) return true;
		return e == thrower;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void handleHealthUpdate(byte id) {
		if(id == 3) {
			ItemStack stack = getBottleStack();
			BrewData d = ItemIndustrialBottle.isFilled(stack) ? BrewData.fromStack(stack) : null;
			int col = d != null ? d.color : 0xD99A3B;
			double r = ((col >> 16) & 0xFF) / 255.0D;
			double g = ((col >> 8) & 0xFF) / 255.0D;
			double b = (col & 0xFF) / 255.0D;
			for(int i = 0; i < 20; i++) {
				this.worldObj.spawnParticle("mobSpell",
						this.posX + (this.rand.nextDouble() - 0.5D) * 1.4D,
						this.posY + 0.2D + this.rand.nextDouble() * 0.9D,
						this.posZ + (this.rand.nextDouble() - 0.5D) * 1.4D,
						r, g, b);
			}
			for(int i = 0; i < 10; i++) {
				this.worldObj.spawnParticle("splash",
						this.posX + (this.rand.nextDouble() - 0.5D) * 1.0D,
						this.posY + 0.1D,
						this.posZ + (this.rand.nextDouble() - 0.5D) * 1.0D,
						(this.rand.nextDouble() - 0.5D) * 0.25D, 0.18D, (this.rand.nextDouble() - 0.5D) * 0.25D);
			}
		}
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound nbt) {
		super.writeEntityToNBT(nbt);
		ItemStack st = getBottleStack();
		if(st != null) {
			NBTTagCompound tag = new NBTTagCompound();
			st.writeToNBT(tag);
			nbt.setTag("bottle", tag);
		}
		if(this.bounced) nbt.setBoolean("bounced", true);
	}

	@Override
	public void readEntityFromNBT(NBTTagCompound nbt) {
		super.readEntityFromNBT(nbt);
		this.bounced = nbt.getBoolean("bounced");
		if(nbt.hasKey("bottle")) {
			ItemStack st = ItemStack.loadItemStackFromNBT(nbt.getCompoundTag("bottle"));
			if(st != null) setBottleStack(st);
		}
	}
}
