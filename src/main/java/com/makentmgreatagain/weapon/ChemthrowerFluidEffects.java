package com.makentmgreatagain.weapon;

import java.awt.Color;
import java.util.List;

import com.hbm.blocks.ModBlocks;
import com.hbm.entity.effect.EntityFireLingering;
import com.hbm.entity.effect.EntityMist;
import com.hbm.entity.projectile.EntityChemical;
import com.hbm.entity.projectile.EntityChemical.ChemicalStyle;
import com.hbm.extprop.HbmLivingProps;
import com.hbm.handler.threading.PacketThreading;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.trait.FT_Flammable;
import com.hbm.items.weapon.sedna.BulletConfig;
import com.hbm.lib.ModDamageSource;
import com.hbm.main.MainRegistry;
import com.hbm.packet.toclient.AuxParticlePacketNT;
import com.hbm.particle.helper.FlameCreator;
import com.hbm.tileentity.IRepairable.EnumExtinguishType;
import com.hbm.util.ArmorUtil;
import com.hbm.util.DamageResistanceHandler.DamageClass;
import com.hbm.util.EntityDamageUtil;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.europa.EuropaStormManager;
import com.makentmgreatagain.europa.entity.EntityCentipedePart;
import com.makentmgreatagain.europa.entity.EntitySeabedCentipede;
import com.makentmgreatagain.hook.ChemthrowerFluidHook;
import com.makentmgreatagain.hook.ChemthrowerFluidHook.IChemFluidHandler;
import com.makentmgreatagain.init.ModFluids;

import cpw.mods.fml.common.network.NetworkRegistry.TargetPoint;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

/**
 * 化学喷射器（{@link EntityChemical}）附属特色流体效果注册中心（共 10 组 / 13 种流体）。
 *
 * <p>所有处理器按流体内部名（{@code FluidType.getName()}）索引，兼容 {@code /ntmreload} 重载及航天版原生流体复用；
 * 底层由 {@link com.makentmgreatagain.core.ChemthrowerFluidTransformer} 零入侵挂接。</p>
 *
 * <p><b>零拆家原则</b>：所有爆燃、酸雾、烟幕、冲击波均不破坏任何普通方块（仅磷酸/液氮/六氯乙硅烷扑灭火焰方块）。</p>
 */
public final class ChemthrowerFluidEffects {

	private static final String TAG_HYPERGOLIC_TICK = "mnga_n2o4_hypergolic_tick";

	private static boolean initialized = false;

	private ChemthrowerFluidEffects() { }

	/** 双端 {@code CommonProxy.postInit} 唯一入口（幂等防重）。 */
	public static void init() {
		if(initialized) return;
		initialized = true;

		registerChemHandlers();

		MakeNTMGreatAgain.LOG.info("Registered specialty fluid effects for Chemthrower (10 groups / 13 fluids).");
	}

	private static void registerChemHandlers() {
		// ---------- [一-1] 液化高能混合燃气：青蓝高压穿甲焰 ----------
		ChemthrowerFluidHook.registerHandler("LIQUEFIED_HIGH_ENERGY_GAS", new IChemFluidHandler() {
			@Override public ChemicalStyle getStyleOverride(FluidType type, ChemicalStyle def) { return ChemicalStyle.BURNING; }
			@Override public int getMaxAgeOverride(FluidType type, int def) { return 42; }
			@Override public double getGravityOverride(FluidType type, double def) { return 0.0D; }
			@Override public float getAirDragOverride(FluidType type, float def) { return 0.995F; }
			@Override
			public void onSpawn(EntityChemical chem) {
				chem.motionX *= 1.55D;
				chem.motionY *= 1.55D;
				chem.motionZ *= 1.55D;
			}
			@Override
			public boolean onClientTick(EntityChemical chem) {
				if(isWithinClientFxRange(chem, 110.0D)) {
					FlameCreator.composeEffectClient(chem.worldObj, chem.posX, chem.posY - 0.12D, chem.posZ, FlameCreator.META_OXY);
					spawnColorDustClient(chem.worldObj, chem.posX, chem.posY, chem.posZ,
							chem.motionX * 0.15D, chem.motionY * 0.15D, chem.motionZ * 0.15D, 0x38D6FF);
				}
				return true;
			}
			@Override
			public boolean onAffectEntity(EntityChemical chem, Entity target, double intensity) {
				EntityLivingBase living = unwrapLiving(target);
				if(living == null && !isExtraDamageablePart(target)) return true;
				DamageSource ds = ChemthrowerFluidHook.createChemicalDamage(chem, ModDamageSource.s_flamethrower);
				ds.setFireDamage();
				if(living != null) {
					EntityDamageUtil.attackEntityFromNT(living, ds, 4.8F, true, true, 0.05D, 8.0F, 0.45F);
					HbmLivingProps props = HbmLivingProps.getData(living);
					if(props.fire < 120) props.fire = 120;
					living.setFire(6);
				} else {
					EntityDamageUtil.attackEntityFromIgnoreIFrame(target, ds, 4.8F);
				}
				return true;
			}
			@Override
			public boolean onImpactBlock(EntityChemical chem, MovingObjectPosition mop) {
				// 清洁高压蓝焰：不点燃建筑方块，直接消散
				chem.setDead();
				return true;
			}
		});

		// ---------- [一-2] 硝基甲烷 & 二硝基苯：水中不灭富氧爆燃脉冲 ----------
		ChemthrowerFluidHook.registerHandler("NITROMETHANE", createNitroChemHandler(2.8D, 3.6F, 0.30D, 0.15D, false));
		ChemthrowerFluidHook.registerHandler("DINITROBENZENE", createNitroChemHandler(3.4D, 4.8F, 0.38D, 0.18D, true));

		// ---------- [一-3] 氟苯 & 含氟石脑油：毒火双修 ----------
		ChemthrowerFluidHook.registerHandler("FLUOROBENZENE", createFluoroFireChemHandler(3.2F, 2.0F));
		ChemthrowerFluidHook.registerHandler("FLUORO_NAPHTHA", createFluoroFireChemHandler(2.2F, 1.4F));

		// ---------- [二-5] 氟磺酸：终极破甲溶壳 ----------
		ChemthrowerFluidHook.registerHandler("FLUOROSULFURIC_ACID", new IChemFluidHandler() {
			@Override public int getMaxAgeOverride(FluidType type, int def) { return 120; }
			@Override public double getGravityOverride(FluidType type, double def) { return 0.022D; }
			@Override
			public void onSpawn(EntityChemical chem) {
				chem.motionX *= 1.15D;
				chem.motionY *= 1.15D;
				chem.motionZ *= 1.15D;
			}
			@Override
			public boolean onClientTick(EntityChemical chem) {
				spawnColorDustClient(chem.worldObj, chem.posX, chem.posY, chem.posZ,
						chem.motionX + chem.worldObj.rand.nextGaussian() * 0.05D,
						chem.motionY - 0.14D + chem.worldObj.rand.nextGaussian() * 0.05D,
						chem.motionZ + chem.worldObj.rand.nextGaussian() * 0.05D,
						0x6CF2B8);
				if((chem.ticksExisted & 1) == 0) {
					chem.worldObj.spawnParticle("smoke", chem.posX, chem.posY + 0.08D, chem.posZ, 0.0D, 0.05D, 0.0D);
				}
				return true;
			}
			@Override
			public boolean onAffectEntity(EntityChemical chem, Entity target, double intensity) {
				EntityLivingBase living = unwrapLiving(target);
				if(living == null && !isExtraDamageablePart(target)) return true;
				DamageSource acid = ChemthrowerFluidHook.createChemicalDamage(chem, ModDamageSource.s_acid);
				if(living != null) {
					float dmg = 2.8F;
					boolean heavyArmor = (living.getTotalArmorValue() >= 8)
							|| (living instanceof EntitySeabedCentipede
									&& ((EntitySeabedCentipede) living).getVariant() == EntitySeabedCentipede.VARIANT_ARMORED);
					if(heavyArmor) {
						dmg += 1.8F; // 专克重甲与重甲酸蜈
					}
					EntityDamageUtil.attackEntityFromNT(living, acid, dmg, true, true, 0.04D, 12.0F, 0.70F);
					damageArmorLight(living, 4);
					living.addPotionEffect(new PotionEffect(Potion.weakness.id, 100, 1));
					living.addPotionEffect(new PotionEffect(Potion.poison.id, 100, 1));
				} else {
					EntityDamageUtil.attackEntityFromIgnoreIFrame(target, acid, 2.8F);
				}
				return true;
			}
			@Override
			public boolean onImpactBlock(EntityChemical chem, MovingObjectPosition mop) {
				if(mop != null && mop.hitVec != null) {
					FluidType hso3f = ModFluids.FLUOROSULFURIC_ACID != null ? ModFluids.FLUOROSULFURIC_ACID.type : null;
					spawnControlledMist(chem.worldObj, hso3f, mop.hitVec.xCoord, mop.hitVec.yCoord + 0.2D, mop.hitVec.zCoord, 3.0F, 2.0F, 55);
					if((chem.worldObj.getTotalWorldTime() % 5L) == 0L) {
						chem.worldObj.playSoundEffect(mop.hitVec.xCoord, mop.hitVec.yCoord, mop.hitVec.zCoord,
								"random.fizz", 0.45F, 1.35F + chem.worldObj.rand.nextFloat() * 0.25F);
					}
				}
				chem.setDead();
				return true;
			}
		});

		// ---------- [二-6] 硫酰氯 & 亚硝酰氯：遇水/酸雨水解增幅毒烟 ----------
		ChemthrowerFluidHook.registerHandler("SULFURYL_CHLORIDE", createHydrolysisChemHandler(false, 0xD8D06A));
		ChemthrowerFluidHook.registerHandler("NITROSYL_CHLORIDE", createHydrolysisChemHandler(true, 0xE59B38));

		// ---------- [二-7] 磷酸：粘滞减速 + 阻燃灭火（可灭白磷火与狱火） ----------
		ChemthrowerFluidHook.registerHandler("PHOSPHORIC_ACID", new IChemFluidHandler() {
			@Override public int getMaxAgeOverride(FluidType type, int def) { return 110; }
			@Override public double getGravityOverride(FluidType type, double def) { return 0.028D; }
			@Override public boolean isExtinguishingOverride(FluidType type, boolean def) { return true; }
			@Override public EnumExtinguishType getExtinguishingTypeOverride(FluidType type, EnumExtinguishType def) { return EnumExtinguishType.CO2; }
			@Override
			public boolean onClientTick(EntityChemical chem) {
				spawnColorDustClient(chem.worldObj, chem.posX, chem.posY, chem.posZ,
						chem.motionX + chem.worldObj.rand.nextGaussian() * 0.04D,
						chem.motionY - 0.16D,
						chem.motionZ + chem.worldObj.rand.nextGaussian() * 0.04D,
						0xE2D69A);
				return true;
			}
			@Override
			public void onServerTick(EntityChemical chem) {
				if((chem.ticksExisted & 1) == 0) {
					extinguishLingeringFiresAround(chem.worldObj, chem.posX, chem.posY, chem.posZ, 2.2D);
				}
			}
			@Override
			public boolean onAffectEntity(EntityChemical chem, Entity target, double intensity) {
				EntityLivingBase living = unwrapLiving(target);
				if(living == null && !isExtraDamageablePart(target)) return true;
				boolean wasBurning = target.isBurning();
				if(living != null) {
					HbmLivingProps props = HbmLivingProps.getData(living);
					if(props.fire > 0 || props.balefire > 0 || props.blackFire > 0) {
						wasBurning = true;
						props.fire = 0;
						props.balefire = Math.max(0, props.balefire - 60);
						props.blackFire = Math.max(0, props.blackFire - 60);
					}
				}
				target.extinguish();

				// 着火的玩家优先救火，不施加敌意粘滞与酸伤
				if(living instanceof EntityPlayer && wasBurning) {
					return true;
				}
				DamageSource acid = ChemthrowerFluidHook.createChemicalDamage(chem, ModDamageSource.s_acid);
				if(living != null) {
					EntityDamageUtil.attackEntityFromNT(living, acid, 1.4F, true, true, 0.02D, 2.0F, 0.15F);
					// 粘稠强力减速（Slowness III，有效粘住疾行幼蜈等高速单位）
					living.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 100, 2));
					living.addPotionEffect(new PotionEffect(Potion.poison.id, 80, 0));
					living.motionX *= 0.72D;
					living.motionZ *= 0.72D;
				} else {
					EntityDamageUtil.attackEntityFromIgnoreIFrame(target, acid, 1.4F);
				}
				return true;
			}
			@Override
			public boolean onImpactBlock(EntityChemical chem, MovingObjectPosition mop) {
				if(mop != null) {
					World w = chem.worldObj;
					int bx = mop.blockX;
					int by = mop.blockY;
					int bz = mop.blockZ;
					int extinguished = 0;
					// 扑灭半径 2 格内的普通火与狱火方块
					for(int dx = -2; dx <= 2; dx++) {
						for(int dy = -1; dy <= 2; dy++) {
							for(int dz = -2; dz <= 2; dz++) {
								if(!w.blockExists(bx + dx, by + dy, bz + dz)) continue;
								Block b = w.getBlock(bx + dx, by + dy, bz + dz);
								if(b == Blocks.fire || b == ModBlocks.balefire) {
									w.setBlock(bx + dx, by + dy, bz + dz, Blocks.air);
									extinguished++;
								}
							}
						}
					}
					extinguished += extinguishLingeringFiresAround(w, bx + 0.5D, by + 0.5D, bz + 0.5D, 3.5D);
					if(extinguished > 0 && (w.getTotalWorldTime() % 4L) == 0L) {
						w.playSoundEffect(bx + 0.5D, by + 0.5D, bz + 0.5D, "random.fizz", 0.70F, 1.15F);
						sendSteamPuff(w, bx + 0.5D, by + 1.0D, bz + 0.5D, 0xF2EFE2, 1.6F);
					}
				}
				// 返回 false 顺带保留原版对燃烧多方块机器的 tryExtinguish(CO2) 调用
				return false;
			}
		});

		// ---------- [二-8] 六氯乙硅烷：遇湿水解战术浓白烟幕 ----------
		ChemthrowerFluidHook.registerHandler("HEXACHLORODISILANE", new IChemFluidHandler() {
			@Override public ChemicalStyle getStyleOverride(FluidType type, ChemicalStyle def) { return ChemicalStyle.GAS; }
			@Override public int getMaxAgeOverride(FluidType type, int def) { return 72; }
			@Override public double getGravityOverride(FluidType type, double def) { return -0.002D; }
			@Override public float getAirDragOverride(FluidType type, float def) { return 0.93F; }
			@Override public int getCloudColorOverride(EntityChemical chem) { return 0xF2F6FA; }
			@Override public double getCloudScaleOverride(EntityChemical chem) { return 11.5D; }
			@Override public int getCloudAlphaOverride(EntityChemical chem) { return 210; }
			@Override public boolean isExtinguishingOverride(FluidType type, boolean def) { return true; }
			@Override
			public void onSpawn(EntityChemical chem) {
				chem.motionX *= 1.10D;
				chem.motionY *= 1.10D;
				chem.motionZ *= 1.10D;
			}
			@Override
			public boolean onClientTick(EntityChemical chem) {
				if((chem.ticksExisted % 2) == 0 && isWithinClientFxRange(chem, 90.0D)) {
					double r = 0.5D + (chem.ticksExisted / (double) Math.max(1, chem.getMaxAge())) * 2.4D;
					chem.worldObj.spawnParticle("explode",
							chem.posX + (chem.worldObj.rand.nextDouble() - 0.5D) * r,
							chem.posY + (chem.worldObj.rand.nextDouble() - 0.5D) * r * 0.7D,
							chem.posZ + (chem.worldObj.rand.nextDouble() - 0.5D) * r,
							0.0D, 0.02D, 0.0D);
				}
				return true;
			}
			@Override
			public boolean onAffectEntity(EntityChemical chem, Entity target, double intensity) {
				EntityLivingBase living = unwrapLiving(target);
				if(living == null || living == chem.getThrower()) return true;
				living.addPotionEffect(new PotionEffect(Potion.blindness.id, 100, 0));
				living.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 80, 1));
				// 浓白硅烟干扰敌对生物视觉与索敌仇恨
				if(living instanceof EntityLiving) {
					EntityLiving mob = (EntityLiving) living;
					mob.setAttackTarget(null);
					mob.setRevengeTarget(null);
					if(mob instanceof EntityCreature) {
						((EntityCreature) mob).setTarget(null);
					}
				}
				return true;
			}
			@Override
			public boolean onImpactBlock(EntityChemical chem, MovingObjectPosition mop) {
				if(mop != null) {
					World w = chem.worldObj;
					for(int dx = -1; dx <= 1; dx++) {
						for(int dy = -1; dy <= 1; dy++) {
							for(int dz = -1; dz <= 1; dz++) {
								if(!w.blockExists(mop.blockX + dx, mop.blockY + dy, mop.blockZ + dz)) continue;
								if(w.getBlock(mop.blockX + dx, mop.blockY + dy, mop.blockZ + dz) == Blocks.fire) {
									w.setBlock(mop.blockX + dx, mop.blockY + dy, mop.blockZ + dz, Blocks.air);
								}
							}
						}
					}
				}
				chem.setDead();
				return true;
			}
		});

		// ---------- [二-9] 四氧化二氮 (N2O4)：红棕氧化毒雾 + 自燃双元引爆剂 ----------
		ChemthrowerFluidHook.registerHandler("N2O4", new IChemFluidHandler() {
			@Override public ChemicalStyle getStyleOverride(FluidType type, ChemicalStyle def) { return ChemicalStyle.GAS; }
			@Override public int getMaxAgeOverride(FluidType type, int def) { return 50; }
			@Override public float getAirDragOverride(FluidType type, float def) { return 0.945F; }
			@Override public int getCloudColorOverride(EntityChemical chem) { return 0xB24628; }
			@Override public double getCloudScaleOverride(EntityChemical chem) { return 7.5D; }
			@Override public int getCloudAlphaOverride(EntityChemical chem) { return 165; }
			@Override
			public boolean onClientTick(EntityChemical chem) {
				if((chem.ticksExisted & 1) == 0) {
					spawnColorDustClient(chem.worldObj, chem.posX, chem.posY, chem.posZ,
							(chem.worldObj.rand.nextDouble() - 0.5D) * 0.08D,
							0.02D,
							(chem.worldObj.rand.nextDouble() - 0.5D) * 0.08D,
							0xB84A26);
				}
				return true;
			}
			@Override
			public void onServerTick(EntityChemical chem) {
				// 接触地面燃烧的油火/白磷火团时触发自燃双元引爆！
				if((chem.ticksExisted % 3) != 0) return;
				World w = chem.worldObj;
				AxisAlignedBB box = chem.boundingBox.expand(1.4D, 1.4D, 1.4D);
				@SuppressWarnings("unchecked")
				List<EntityFireLingering> fires = w.getEntitiesWithinAABB(EntityFireLingering.class, box);
				if(fires != null && !fires.isEmpty()) {
					EntityFireLingering f = fires.get(0);
					if(!f.isDead) {
						f.setDead();
						triggerHypergolicDetonation(w, chem, chem.getThrower(), f.posX, f.posY + 0.5D, f.posZ);
						chem.setDead();
					}
				}
			}
			@Override
			public boolean onAffectEntity(EntityChemical chem, Entity target, double intensity) {
				EntityLivingBase living = unwrapLiving(target);
				if(living == null) return true;
				HbmLivingProps props = HbmLivingProps.getData(living);
				boolean fuelPresent = target.isBurning() || props.fire > 0 || props.balefire > 0 || HbmLivingProps.getOil(living) > 0;
				if(fuelPresent) {
					long now = chem.worldObj.getTotalWorldTime();
					NBTTagCompound ed = living.getEntityData();
					if(now - ed.getLong(TAG_HYPERGOLIC_TICK) >= 8L) {
						ed.setLong(TAG_HYPERGOLIC_TICK, now);
						HbmLivingProps.setOil(living, 0);
						triggerHypergolicDetonation(chem.worldObj, chem, chem.getThrower(),
								living.posX, living.posY + living.height * 0.5D, living.posZ);
						chem.setDead();
						return true;
					}
				}
				// 单喷：强氧化红棕毒雾
				DamageSource ds = ChemthrowerFluidHook.createChemicalDamage(chem, ModDamageSource.s_acid);
				EntityDamageUtil.attackEntityFromNT(living, ds, (float) (1.6D * Math.max(0.35D, intensity)), true, true, 0.0D, 3.0F, 0.20F);
				living.addPotionEffect(new PotionEffect(Potion.poison.id, (int) (100 * Math.max(0.4D, intensity)), 1));
				living.addPotionEffect(new PotionEffect(Potion.weakness.id, 80, 0));
				return true;
			}
		});

		// ---------- [三-10] 液氮 (NITROGEN)：深寒冻结控场 ----------
		ChemthrowerFluidHook.registerHandler("NITROGEN", new IChemFluidHandler() {
			@Override public ChemicalStyle getStyleOverride(FluidType type, ChemicalStyle def) { return ChemicalStyle.GAS; }
			@Override public int getMaxAgeOverride(FluidType type, int def) { return 46; }
			@Override public float getAirDragOverride(FluidType type, float def) { return 0.94F; }
			@Override public int getCloudColorOverride(EntityChemical chem) { return 0xC8EEFF; }
			@Override public double getCloudScaleOverride(EntityChemical chem) { return 6.5D; }
			@Override public int getCloudAlphaOverride(EntityChemical chem) { return 155; }
			@Override public boolean isExtinguishingOverride(FluidType type, boolean def) { return true; }
			@Override public EnumExtinguishType getExtinguishingTypeOverride(FluidType type, EnumExtinguishType def) { return EnumExtinguishType.CO2; }
			@Override
			public boolean onClientTick(EntityChemical chem) {
				if(isWithinClientFxRange(chem, 90.0D)) {
					chem.worldObj.spawnParticle("snowshovel",
							chem.posX + (chem.worldObj.rand.nextDouble() - 0.5D) * 0.45D,
							chem.posY + (chem.worldObj.rand.nextDouble() - 0.5D) * 0.45D,
							chem.posZ + (chem.worldObj.rand.nextDouble() - 0.5D) * 0.45D,
							chem.motionX * 0.2D, -0.04D, chem.motionZ * 0.2D);
					spawnColorDustClient(chem.worldObj, chem.posX, chem.posY, chem.posZ, 0.0D, -0.02D, 0.0D, 0xB8E8FF);
				}
				return true;
			}
			@Override
			public boolean onAffectEntity(EntityChemical chem, Entity target, double intensity) {
				EntityLivingBase living = unwrapLiving(target);
				if(living == null && !isExtraDamageablePart(target)) return true;
				boolean wasBurning = target.isBurning();
				if(living != null) {
					HbmLivingProps props = HbmLivingProps.getData(living);
					if(props.fire > 0) {
						wasBurning = true;
						props.fire = 0;
					}
				}
				target.extinguish();

				DamageSource cryo = ChemthrowerFluidHook.createChemicalDamage(chem, ModDamageSource.s_cryolator);
				float dmg = (float) (1.8D * Math.max(0.35D, intensity));
				if(wasBurning) dmg += 2.0F; // 冷热骤变热冲击额外伤
				if(living != null) {
					EntityDamageUtil.attackEntityFromNT(living, cryo, dmg, true, true, 0.0D, 3.0F, 0.25F);
					living.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 80, 3)); // 缓慢 IV
					living.addPotionEffect(new PotionEffect(Potion.digSlowdown.id, 80, 2));  // 挖掘疲劳 III
					living.motionX *= 0.68D;
					living.motionZ *= 0.68D;
				} else {
					EntityDamageUtil.attackEntityFromIgnoreIFrame(target, cryo, dmg);
				}
				return true;
			}
			@Override
			public boolean onImpactBlock(EntityChemical chem, MovingObjectPosition mop) {
				if(mop != null) {
					World w = chem.worldObj;
					for(int dx = -2; dx <= 2; dx++) {
						for(int dy = -1; dy <= 2; dy++) {
							for(int dz = -2; dz <= 2; dz++) {
								if(!w.blockExists(mop.blockX + dx, mop.blockY + dy, mop.blockZ + dz)) continue;
								if(w.getBlock(mop.blockX + dx, mop.blockY + dy, mop.blockZ + dz) == Blocks.fire) {
									w.setBlock(mop.blockX + dx, mop.blockY + dy, mop.blockZ + dz, Blocks.air);
								}
							}
						}
					}
				}
				return false;
			}
		});

		// ---------- [三-11] 超临界蒸汽 (SUPERCRITICAL_STEAM)：高压热风炮 ----------
		ChemthrowerFluidHook.registerHandler("SUPERCRITICAL_STEAM", new IChemFluidHandler() {
			@Override public ChemicalStyle getStyleOverride(FluidType type, ChemicalStyle def) { return ChemicalStyle.GAS; }
			@Override public int getMaxAgeOverride(FluidType type, int def) { return 24; }
			@Override public double getGravityOverride(FluidType type, double def) { return 0.0D; }
			@Override public float getAirDragOverride(FluidType type, float def) { return 0.992F; }
			@Override public int getCloudColorOverride(EntityChemical chem) { return 0x98F0FF; }
			@Override public double getCloudScaleOverride(EntityChemical chem) { return 3.2D; }
			@Override public int getCloudAlphaOverride(EntityChemical chem) { return 175; }
			@Override
			public void onSpawn(EntityChemical chem) {
				chem.motionX *= 2.15D;
				chem.motionY *= 2.15D;
				chem.motionZ *= 2.15D;
			}
			@Override
			public boolean onClientTick(EntityChemical chem) {
				if(isWithinClientFxRange(chem, 110.0D)) {
					chem.worldObj.spawnParticle("cloud", chem.posX, chem.posY, chem.posZ,
							chem.motionX * 0.25D, chem.motionY * 0.25D, chem.motionZ * 0.25D);
					spawnColorDustClient(chem.worldObj, chem.posX, chem.posY, chem.posZ,
							chem.motionX * 0.15D, chem.motionY * 0.15D, chem.motionZ * 0.15D, 0x78E8FF);
				}
				return true;
			}
			@Override
			public boolean onAffectEntity(EntityChemical chem, Entity target, double intensity) {
				if(target == chem.getThrower()) return true;
				EntityLivingBase living = unwrapLiving(target);
				if(living == null && !isExtraDamageablePart(target)) return true;

				// 2200℃ 高压穿甲烫伤
				DamageSource boil = ChemthrowerFluidHook.createChemicalDamage(chem, ModDamageSource.s_boil);
				boil.setFireDamage();
				float dmg = (float) (3.2D * Math.max(0.40D, intensity));
				if(living != null) {
					EntityDamageUtil.attackEntityFromNT(living, boil, dmg, true, true, 0.0D, 6.0F, 0.35F);
					living.setFire(3);
				} else {
					EntityDamageUtil.attackEntityFromIgnoreIFrame(target, boil, dmg);
				}

				// 超强定向高压热风击退（直接吹飞甲板上的虫群，无视普通抗击退）
				Entity pushEntity = (living != null) ? living : target;
				double spd = Math.sqrt(chem.motionX * chem.motionX + chem.motionZ * chem.motionZ);
				if(spd > 0.01D) {
					double nx = chem.motionX / spd;
					double nz = chem.motionZ / spd;
					double force = 0.52D * Math.max(0.45D, intensity);
					pushEntity.motionX = MathHelper.clamp_double(pushEntity.motionX + nx * force, -1.65D, 1.65D);
					pushEntity.motionZ = MathHelper.clamp_double(pushEntity.motionZ + nz * force, -1.65D, 1.65D);
					pushEntity.motionY = Math.min(0.65D, Math.max(pushEntity.motionY + 0.12D, 0.22D));
					pushEntity.velocityChanged = true;
				}
				return true;
			}
			@Override
			public boolean onImpactBlock(EntityChemical chem, MovingObjectPosition mop) {
				if(mop != null && mop.hitVec != null && (chem.worldObj.getTotalWorldTime() % 4L) == 0L) {
					sendSteamPuff(chem.worldObj, mop.hitVec.xCoord, mop.hitVec.yCoord, mop.hitVec.zCoord, 0xA8F4FF, 1.2F);
				}
				chem.setDead();
				return true;
			}
		});
	}

	// =========================================================================
	// 复用处理器工厂与公共辅助方法
	// =========================================================================

	private static IChemFluidHandler createNitroChemHandler(final double radius, final float pulseDmg,
			final double knockHoriz, final double knockVert, final boolean heavySmoke) {
		return new IChemFluidHandler() {
			@Override public ChemicalStyle getStyleOverride(FluidType type, ChemicalStyle def) { return ChemicalStyle.BURNING; }
			@Override public int getMaxAgeOverride(FluidType type, int def) { return 80; }
			@Override public float getWaterDragOverride(FluidType type, float def) { return 0.98F; }
			@Override
			public void onSpawn(EntityChemical chem) {
				chem.motionX *= 1.15D;
				chem.motionY *= 1.15D;
				chem.motionZ *= 1.15D;
			}
			@Override
			public boolean onClientTick(EntityChemical chem) {
				if(isWithinClientFxRange(chem, 100.0D)) {
					FlameCreator.composeEffectClient(chem.worldObj, chem.posX, chem.posY - 0.12D, chem.posZ, FlameCreator.META_FIRE);
					spawnColorDustClient(chem.worldObj, chem.posX, chem.posY, chem.posZ,
							0.0D, 0.03D, 0.0D, heavySmoke ? 0xE6A028 : 0xFFE066);
				}
				return true;
			}
			@Override
			public boolean onAffectEntity(EntityChemical chem, Entity target, double intensity) {
				if(unwrapLiving(target) == null && !isExtraDamageablePart(target)) return true;
				float dmg = pulseDmg;
				if(isWetOrAcidWeather(chem.worldObj, target)) {
					dmg *= 1.20F; // 自带硝基氧：雨中/水中爆燃更猛
				}
				triggerNoGriefDeflagrationPulse(chem.worldObj, chem, chem.getThrower(),
						target.posX, target.posY + target.height * 0.5D, target.posZ,
						radius, dmg, 4.0F, 0.20F, knockHoriz, knockVert, 4, true);
				chem.setDead();
				return true;
			}
			@Override
			public boolean onImpactBlock(EntityChemical chem, MovingObjectPosition mop) {
				if(mop != null && mop.hitVec != null) {
					triggerNoGriefDeflagrationPulse(chem.worldObj, chem, chem.getThrower(),
							mop.hitVec.xCoord, mop.hitVec.yCoord + 0.15D, mop.hitVec.zCoord,
							radius, pulseDmg * 0.85F, 4.0F, 0.20F, knockHoriz, knockVert, 4, true);
				}
				chem.setDead();
				return true;
			}
		};
	}

	private static IChemFluidHandler createFluoroFireChemHandler(final float fireDmg, final float acidDmg) {
		return new IChemFluidHandler() {
			@Override public ChemicalStyle getStyleOverride(FluidType type, ChemicalStyle def) { return ChemicalStyle.BURNING; }
			@Override public int getMaxAgeOverride(FluidType type, int def) { return 90; }
			@Override
			public boolean onClientTick(EntityChemical chem) {
				if(isWithinClientFxRange(chem, 100.0D)) {
					FlameCreator.composeEffectClient(chem.worldObj, chem.posX, chem.posY - 0.12D, chem.posZ,
							(chem.ticksExisted & 1) == 0 ? FlameCreator.META_FIRE : FlameCreator.META_BALEFIRE);
					spawnColorDustClient(chem.worldObj, chem.posX, chem.posY, chem.posZ,
							0.0D, 0.04D, 0.0D, 0x88EC44);
				}
				return true;
			}
			@Override
			public boolean onAffectEntity(EntityChemical chem, Entity target, double intensity) {
				EntityLivingBase living = unwrapLiving(target);
				if(living == null && !isExtraDamageablePart(target)) return true;
				DamageSource fire = ChemthrowerFluidHook.createChemicalDamage(chem, ModDamageSource.s_flamethrower);
				fire.setFireDamage();
				DamageSource acid = ChemthrowerFluidHook.createChemicalDamage(chem, ModDamageSource.s_acid);
				if(living != null) {
					EntityDamageUtil.attackEntityFromNT(living, fire, fireDmg, true, true, 0.02D, 3.0F, 0.20F);
					EntityDamageUtil.attackEntityFromNT(living, acid, acidDmg, true, true, 0.0D, 4.0F, 0.25F);
					damageArmorLight(living, 1);
					living.setFire(5);
					living.addPotionEffect(new PotionEffect(Potion.poison.id, 100, 1));
				} else {
					EntityDamageUtil.attackEntityFromIgnoreIFrame(target, fire, fireDmg);
				}
				spawnSafeFluoroMist(chem.worldObj, target.posX, target.posY + 0.2D, target.posZ, 3.0F, 2.0F, 50);
				return true;
			}
			@Override
			public boolean onImpactBlock(EntityChemical chem, MovingObjectPosition mop) {
				if(mop != null && mop.hitVec != null) {
					spawnSafeFluoroMist(chem.worldObj, mop.hitVec.xCoord, mop.hitVec.yCoord + 0.2D, mop.hitVec.zCoord, 3.2F, 2.0F, 60);
				}
				chem.setDead();
				return true;
			}
		};
	}

	private static IChemFluidHandler createHydrolysisChemHandler(final boolean isGas, final int tintRgb) {
		return new IChemFluidHandler() {
			@Override public int getMaxAgeOverride(FluidType type, int def) { return isGas ? 56 : 110; }
			@Override public int getCloudColorOverride(EntityChemical chem) { return tintRgb; }
			@Override public double getCloudScaleOverride(EntityChemical chem) { return 8.0D; }
			@Override public int getCloudAlphaOverride(EntityChemical chem) { return 160; }
			@Override
			public boolean onClientTick(EntityChemical chem) {
				spawnColorDustClient(chem.worldObj, chem.posX, chem.posY, chem.posZ,
						(chem.worldObj.rand.nextDouble() - 0.5D) * 0.08D,
						0.03D,
						(chem.worldObj.rand.nextDouble() - 0.5D) * 0.08D,
						tintRgb);
				if(!isGas && (chem.ticksExisted & 1) == 0) {
					chem.worldObj.spawnParticle("smoke", chem.posX, chem.posY + 0.1D, chem.posZ, 0.0D, 0.05D, 0.0D);
				}
				return true;
			}
			@Override
			public boolean onAffectEntity(EntityChemical chem, Entity target, double intensity) {
				EntityLivingBase living = unwrapLiving(target);
				if(living == null && !isExtraDamageablePart(target)) return true;
				boolean wetBoost = isWetOrAcidWeather(chem.worldObj, target);
				float scale = (float) Math.max(0.40D, intensity);
				float dmg = (isGas ? 1.8F : 2.2F) * scale * (wetBoost ? 2.0F : 1.0F);
				DamageSource acid = ChemthrowerFluidHook.createChemicalDamage(chem, ModDamageSource.s_acid);

				if(living != null) {
					EntityDamageUtil.attackEntityFromNT(living, acid, dmg, true, true, 0.02D, wetBoost ? 6.0F : 3.0F, wetBoost ? 0.35F : 0.15F);
					living.addPotionEffect(new PotionEffect(Potion.poison.id, 100, 1));
					living.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, wetBoost ? 90 : 60, wetBoost ? 1 : 0));
					if(wetBoost) {
						living.addPotionEffect(new PotionEffect(Potion.blindness.id, 80, 0));
						living.addPotionEffect(new PotionEffect(Potion.wither.id, 60, 0));
						damageArmorLight(living, 2);
						spawnControlledMist(chem.worldObj, chem.getType(), living.posX, living.posY + 0.3D, living.posZ, 3.6F, 2.2F, 65);
						if((chem.worldObj.getTotalWorldTime() % 5L) == 0L) {
							chem.worldObj.playSoundEffect(living.posX, living.posY, living.posZ, "random.fizz", 0.60F, 1.25F);
						}
					}
				} else {
					EntityDamageUtil.attackEntityFromIgnoreIFrame(target, acid, dmg);
				}
				return true;
			}
			@Override
			public boolean onImpactBlock(EntityChemical chem, MovingObjectPosition mop) {
				if(mop != null && mop.hitVec != null) {
					boolean wet = isPosWetOrAcidWeather(chem.worldObj, mop.blockX, mop.blockY + 1, mop.blockZ);
					if(wet) {
						spawnControlledMist(chem.worldObj, chem.getType(), mop.hitVec.xCoord, mop.hitVec.yCoord + 0.25D, mop.hitVec.zCoord, 4.0F, 2.4F, 70);
						if((chem.worldObj.getTotalWorldTime() % 5L) == 0L) {
							chem.worldObj.playSoundEffect(mop.hitVec.xCoord, mop.hitVec.yCoord, mop.hitVec.zCoord, "random.fizz", 0.55F, 1.20F);
						}
					}
				}
				chem.setDead();
				return true;
			}
		};
	}

	/** 触发一次完全无拆家的富氧/自燃爆燃脉冲（对范围内活体结算范围爆伤、击退与点燃，节流音画防卡服）。 */
	private static void triggerNoGriefDeflagrationPulse(World world, Entity projectile, EntityLivingBase thrower,
			double x, double y, double z, double radius, float damage, float pierceDT, float pierce,
			double knockHoriz, double knockVert, int fireSeconds, boolean throttleAudio) {
		if(world == null || world.isRemote) return;
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				x - radius, y - radius, z - radius,
				x + radius, y + radius, z + radius);
		@SuppressWarnings("unchecked")
		List<EntityLivingBase> list = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
		DamageSource ds = BulletConfig.getDamage(projectile, thrower, DamageClass.EXPLOSIVE);

		if(list != null) {
			for(int i = 0; i < list.size(); i++) {
				EntityLivingBase living = list.get(i);
				if(living == null || living == thrower || !living.isEntityAlive()) continue;
				double dx = living.posX - x;
				double dy = (living.posY + living.height * 0.5D) - y;
				double dz = living.posZ - z;
				double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
				if(dist > radius) continue;

				double falloff = 1.0D - (dist / radius) * 0.55D;
				EntityDamageUtil.attackEntityFromNT(living, ds, (float) (damage * falloff), true, true, 0.0D, pierceDT, pierce);
				if(fireSeconds > 0) {
					living.setFire(fireSeconds);
				}

				double hLen = Math.sqrt(dx * dx + dz * dz);
				if(hLen > 0.01D) {
					living.motionX = MathHelper.clamp_double(living.motionX + (dx / hLen) * knockHoriz * falloff, -1.35D, 1.35D);
					living.motionZ = MathHelper.clamp_double(living.motionZ + (dz / hLen) * knockHoriz * falloff, -1.35D, 1.35D);
				}
				living.motionY = Math.min(0.55D, Math.max(living.motionY, knockVert * falloff));
				living.velocityChanged = true;
			}
		}

		// 节流脉冲声效与爆闪粒子，避免 20 发/秒刷屏卡顿
		if(!throttleAudio || (world.getTotalWorldTime() % 4L) == 0L) {
			NBTTagCompound fx = new NBTTagCompound();
			fx.setString("type", "vanillaExt");
			fx.setString("mode", "largeexplode");
			fx.setFloat("size", (float) Math.max(0.8D, radius * 0.35D));
			fx.setByte("count", (byte) 1);
			PacketThreading.createAllAroundThreadedPacket(
					new AuxParticlePacketNT(fx, x, y, z),
					new TargetPoint(world.provider.dimensionId, x, y, z, 64));
			world.playSoundEffect(x, y, z, "random.explode", throttleAudio ? 0.55F : 1.15F, 1.35F + world.rand.nextFloat() * 0.25F);
		}
	}

	/** 四氧化二氮接触燃料/明火时的自燃双元推进剂引爆（无拆家高额爆燃 + 炫目橙红闪光）。 */
	private static void triggerHypergolicDetonation(World world, Entity source, EntityLivingBase thrower,
			double x, double y, double z) {
		triggerNoGriefDeflagrationPulse(world, source, thrower, x, y, z,
				3.8D, 16.0F, 10.0F, 0.45F, 0.60D, 0.30D, 8, false);
		sendSteamPuff(world, x, y + 0.3D, z, 0xFF6B24, 2.2F);
	}

	private static void spawnSafeFluoroMist(World world, double x, double y, double z, float width, float height, int duration) {
		// 选用不含 FT_Flammable 的含氟卤酸雾，绝对避免 EntityMist 着火引发拆家爆炸
		FluidType safeAcid = (ModFluids.ACID_RAIN_HALIDE != null && ModFluids.ACID_RAIN_HALIDE.type != null)
				? ModFluids.ACID_RAIN_HALIDE.type
				: (ModFluids.HYDROFLUORIC_ACID != null ? ModFluids.HYDROFLUORIC_ACID.type : null);
		spawnControlledMist(world, safeAcid, x, y, z, width, height, duration);
	}

	private static void spawnControlledMist(World world, FluidType fluid, double x, double y, double z,
			float width, float height, int duration) {
		if(world == null || world.isRemote || fluid == null || fluid == Fluids.NONE) return;
		// 严防带 FT_Flammable 的流体进入 EntityMist（EntityMist 着火会 15F 拆家爆炸）
		if(fluid.hasTrait(FT_Flammable.class)) return;
		AxisAlignedBB check = AxisAlignedBB.getBoundingBox(x - 3.0D, y - 2.0D, z - 3.0D, x + 3.0D, y + 2.0D, z + 3.0D);
		@SuppressWarnings("unchecked")
		List<EntityMist> existing = world.getEntitiesWithinAABB(EntityMist.class, check);
		if(existing != null && !existing.isEmpty()) return;

		EntityMist mist = new EntityMist(world);
		mist.setType(fluid).setArea(width, height).setDuration(duration);
		mist.setPosition(x, y, z);
		world.spawnEntityInWorld(mist);
	}

	private static int extinguishLingeringFiresAround(World world, double x, double y, double z, double radius) {
		if(world == null || world.isRemote) return 0;
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				x - radius, y - radius, z - radius,
				x + radius, y + radius, z + radius);
		@SuppressWarnings("unchecked")
		List<EntityFireLingering> fires = world.getEntitiesWithinAABB(EntityFireLingering.class, box);
		int count = 0;
		if(fires != null) {
			for(int i = 0; i < fires.size(); i++) {
				EntityFireLingering f = fires.get(i);
				if(f != null && !f.isDead) {
					f.setDead();
					count++;
				}
			}
		}
		return count;
	}

	private static boolean isWetOrAcidWeather(World world, Entity e) {
		if(world == null || e == null) return false;
		if(e.isWet() || e.isInWater()) return true;
		int bx = MathHelper.floor_double(e.posX);
		int by = MathHelper.floor_double(e.posY + 0.25D);
		int bz = MathHelper.floor_double(e.posZ);
		return isPosWetOrAcidWeather(world, bx, by, bz);
	}

	private static boolean isPosWetOrAcidWeather(World world, int x, int y, int z) {
		if(world == null || y < 0 || y > 255 || !world.blockExists(x, y, z)) return false;
		Block at = world.getBlock(x, y, z);
		Block below = (y > 0) ? world.getBlock(x, y - 1, z) : Blocks.air;
		Block acidSea = com.makentmgreatagain.init.ModBlocks.acid_nuclear_seawater;
		if((acidSea != null && (at == acidSea || below == acidSea))
				|| at.getMaterial().isLiquid() || below.getMaterial().isLiquid()) {
			return true;
		}
		boolean sky = world.canBlockSeeTheSky(x, Math.min(255, y + 1), z);
		return sky && (world.isRaining() || EuropaStormManager.isStormActive(world));
	}

	/** 兼容多体节生物（如渊底酸蜈的 EntityCentipedePart），统一解析回本体活体以便正确结算 Buff/破甲。 */
	private static EntityLivingBase unwrapLiving(Entity target) {
		if(target instanceof EntityLivingBase) return (EntityLivingBase) target;
		if(target instanceof EntityCentipedePart) {
			EntityCentipedePart part = (EntityCentipedePart) target;
			if(part.entityDragonObj instanceof EntityLivingBase) {
				return (EntityLivingBase) part.entityDragonObj;
			}
		}
		return null;
	}

	private static boolean isExtraDamageablePart(Entity target) {
		return target instanceof EntityDragonPart;
	}

	private static void damageArmorLight(EntityLivingBase living, int amount) {
		if(living == null || amount <= 0) return;
		for(int i = 0; i < 4; i++) {
			ArmorUtil.damageSuit(living, i, amount);
		}
	}

	private static boolean isWithinClientFxRange(Entity entity, double maxDist) {
		EntityPlayer me = MainRegistry.proxy.me();
		return me != null && me.getDistanceToEntity(entity) < maxDist;
	}

	private static void spawnColorDustClient(World world, double x, double y, double z,
			double mx, double my, double mz, int rgb) {
		Color c = new Color(rgb);
		NBTTagCompound data = new NBTTagCompound();
		data.setString("type", "vanillaExt");
		data.setString("mode", "colordust");
		data.setDouble("posX", x);
		data.setDouble("posY", y);
		data.setDouble("posZ", z);
		data.setDouble("mX", mx);
		data.setDouble("mY", my);
		data.setDouble("mZ", mz);
		data.setFloat("r", c.getRed() / 255.0F);
		data.setFloat("g", c.getGreen() / 255.0F);
		data.setFloat("b", c.getBlue() / 255.0F);
		MainRegistry.proxy.effectNT(data);
	}

	private static void sendSteamPuff(World world, double x, double y, double z, int rgb, float maxScale) {
		NBTTagCompound fx = new NBTTagCompound();
		fx.setString("type", "tower");
		fx.setFloat("lift", 0.35F);
		fx.setFloat("base", 0.65F);
		fx.setFloat("max", maxScale);
		fx.setInteger("life", 24);
		fx.setInteger("color", rgb);
		PacketThreading.createAllAroundThreadedPacket(
				new AuxParticlePacketNT(fx, x, y, z),
				new TargetPoint(world.provider.dimensionId, x, y, z, 64));
	}
}
