package com.makentmgreatagain.hook;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.hbm.entity.projectile.EntityChemical;
import com.hbm.entity.projectile.EntityChemical.ChemicalStyle;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.trait.FluidTrait;
import com.hbm.tileentity.IRepairable.EnumExtinguishType;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.MovingObjectPosition;

/**
 * 化学喷射器（{@link EntityChemical}）特色流体 ASM 统一回调与注册表。
 *
 * <p>严格不引用任何 {@code @SideOnly(Side.CLIENT)} 渲染类，专用服务端安全；
 * 气雾染色渲染回调独立放在 {@link com.makentmgreatagain.client.ChemRenderHook}。</p>
 */
public final class ChemthrowerFluidHook {

	public static interface IChemFluidHandler {
		default ChemicalStyle getStyleOverride(FluidType type, ChemicalStyle defaultStyle) { return defaultStyle; }
		default int getMaxAgeOverride(FluidType type, int defaultMaxAge) { return defaultMaxAge; }
		default double getGravityOverride(FluidType type, double defaultGravity) { return defaultGravity; }
		default float getAirDragOverride(FluidType type, float defaultAirDrag) { return defaultAirDrag; }
		default float getWaterDragOverride(FluidType type, float defaultWaterDrag) { return defaultWaterDrag; }
		default void onSpawn(EntityChemical chem) { }
		default boolean onClientTick(EntityChemical chem) { return false; }
		default void onServerTick(EntityChemical chem) { }
		default boolean onAffectEntity(EntityChemical chem, Entity target, double intensity) { return false; }
		default boolean onImpactBlock(EntityChemical chem, MovingObjectPosition mop) { return false; }
		default boolean isExtinguishingOverride(FluidType type, boolean defaultVal) { return defaultVal; }
		default EnumExtinguishType getExtinguishingTypeOverride(FluidType type, EnumExtinguishType defaultVal) { return defaultVal; }
		default int getCloudColorOverride(EntityChemical chem) { return -1; }
		default double getCloudScaleOverride(EntityChemical chem) { return -1.0D; }
		default int getCloudAlphaOverride(EntityChemical chem) { return -1; }
	}

	private static final Map<String, IChemFluidHandler> HANDLERS = new HashMap<String, IChemFluidHandler>();

	/** 按字段名反射解析 GASEOUS/EVAP trait 类，避免 HBM 本体与航天版之间字段描述符差异导致 NoSuchFieldError。 */
	private static final Class<? extends FluidTrait> TRAIT_GASEOUS = resolveTraitClass("GASEOUS");
	private static final Class<? extends FluidTrait> TRAIT_EVAP = resolveTraitClass("EVAP");

	private ChemthrowerFluidHook() { }

	@SuppressWarnings("unchecked")
	private static Class<? extends FluidTrait> resolveTraitClass(String fieldName) {
		try {
			Field f = Fluids.class.getField(fieldName);
			Object v = f.get(null);
			if(v instanceof FluidTrait) {
				return (Class<? extends FluidTrait>) v.getClass();
			}
		} catch(Throwable ignored) { }
		return null;
	}

	public static void registerHandler(String fluidName, IChemFluidHandler handler) {
		if(fluidName == null || fluidName.isEmpty() || handler == null) return;
		HANDLERS.put(fluidName, handler);
	}

	public static IChemFluidHandler getHandler(FluidType type) {
		if(type == null || type == Fluids.NONE || HANDLERS.isEmpty()) return null;
		return HANDLERS.get(type.getName());
	}

	public static DamageSource createChemicalDamage(EntityChemical chem, String name) {
		EntityLivingBase thrower = chem != null ? chem.getThrower() : null;
		if(thrower != null) {
			return new EntityDamageSourceIndirect(name, chem, thrower);
		}
		return new DamageSource(name);
	}

	// ---- 以下均由 ChemthrowerFluidTransformer 字节码调用 ----

	public static void onChemicalFluidSet(Object chemObj) {
		if(!(chemObj instanceof EntityChemical)) return;
		EntityChemical chem = (EntityChemical) chemObj;
		if(chem.ticksExisted != 0) return;
		IChemFluidHandler handler = getHandler(chem.getType());
		if(handler != null) {
			handler.onSpawn(chem);
		}
	}

	public static boolean onChemicalTickPre(Object chemObj) {
		if(!(chemObj instanceof EntityChemical)) return false;
		EntityChemical chem = (EntityChemical) chemObj;
		FluidType type = chem.getType();
		IChemFluidHandler handler = getHandler(type);
		if(handler == null) return false;

		if(!chem.worldObj.isRemote) {
			int maxAge = chem.getMaxAge();
			if(chem.ticksExisted > maxAge) {
				chem.setDead();
			}
			handler.onServerTick(chem);

			if(!chem.isDead) {
				ChemicalStyle style = chem.getStyle();
				boolean isGas = style == ChemicalStyle.GAS
						|| style == ChemicalStyle.GASFLAME
						|| (TRAIT_GASEOUS != null && type.hasTrait(TRAIT_GASEOUS))
						|| (TRAIT_EVAP != null && type.hasTrait(TRAIT_EVAP));
				if(isGas) {
					double intensity = Math.max(0.0D, 1.0D - (double) chem.ticksExisted / (double) Math.max(1, maxAge));
					@SuppressWarnings("unchecked")
					List<Entity> affected = chem.worldObj.getEntitiesWithinAABBExcludingEntity(
							chem.getThrower(),
							chem.boundingBox.expand(intensity * 2.5D, intensity * 2.5D, intensity * 2.5D));
					if(affected != null) {
						for(int i = 0; i < affected.size(); i++) {
							Entity e = affected.get(i);
							if(e == null || e == chem || e instanceof EntityChemical || e.isDead) continue;
							handler.onAffectEntity(chem, e, intensity);
							if(chem.isDead) break;
						}
					}
				}
			}
			return true;
		}

		return handler.onClientTick(chem);
	}

	public static boolean onChemicalAffect(Object chemObj, Object targetObj, double intensity) {
		if(!(chemObj instanceof EntityChemical) || !(targetObj instanceof Entity)) return false;
		EntityChemical chem = (EntityChemical) chemObj;
		Entity target = (Entity) targetObj;
		IChemFluidHandler handler = getHandler(chem.getType());
		if(handler == null) return false;
		if(target == chem || target instanceof EntityChemical || target.isDead) return true;
		return handler.onAffectEntity(chem, target, intensity);
	}

	public static boolean onChemicalImpact(Object chemObj, Object mopObj) {
		if(!(chemObj instanceof EntityChemical) || !(mopObj instanceof MovingObjectPosition)) return false;
		EntityChemical chem = (EntityChemical) chemObj;
		if(chem.worldObj.isRemote) return false;
		MovingObjectPosition mop = (MovingObjectPosition) mopObj;
		if(mop.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return false;
		IChemFluidHandler handler = getHandler(chem.getType());
		if(handler == null) return false;
		return handler.onImpactBlock(chem, mop);
	}

	public static float overrideAirDrag(Object chemObj, float def) {
		if(!(chemObj instanceof EntityChemical)) return def;
		FluidType type = ((EntityChemical) chemObj).getType();
		IChemFluidHandler handler = getHandler(type);
		return handler != null ? handler.getAirDragOverride(type, def) : def;
	}

	public static float overrideWaterDrag(Object chemObj, float def) {
		if(!(chemObj instanceof EntityChemical)) return def;
		FluidType type = ((EntityChemical) chemObj).getType();
		IChemFluidHandler handler = getHandler(type);
		return handler != null ? handler.getWaterDragOverride(type, def) : def;
	}

	public static int overrideMaxAge(Object chemObj, int def) {
		if(!(chemObj instanceof EntityChemical)) return def;
		FluidType type = ((EntityChemical) chemObj).getType();
		IChemFluidHandler handler = getHandler(type);
		return handler != null ? handler.getMaxAgeOverride(type, def) : def;
	}

	public static double overrideGravity(Object chemObj, double def) {
		if(!(chemObj instanceof EntityChemical)) return def;
		FluidType type = ((EntityChemical) chemObj).getType();
		IChemFluidHandler handler = getHandler(type);
		return handler != null ? handler.getGravityOverride(type, def) : def;
	}

	public static boolean overrideExtinguishing(Object chemObj, boolean def) {
		if(!(chemObj instanceof EntityChemical)) return def;
		FluidType type = ((EntityChemical) chemObj).getType();
		IChemFluidHandler handler = getHandler(type);
		return handler != null ? handler.isExtinguishingOverride(type, def) : def;
	}

	public static EnumExtinguishType overrideExtinguishingType(Object typeObj, Object defObj) {
		EnumExtinguishType def = defObj instanceof EnumExtinguishType ? (EnumExtinguishType) defObj : null;
		if(!(typeObj instanceof FluidType)) return def;
		FluidType type = (FluidType) typeObj;
		IChemFluidHandler handler = getHandler(type);
		return handler != null ? handler.getExtinguishingTypeOverride(type, def) : def;
	}

	public static ChemicalStyle overrideStyle(Object typeObj, Object defObj) {
		ChemicalStyle def = defObj instanceof ChemicalStyle ? (ChemicalStyle) defObj : ChemicalStyle.NULL;
		if(!(typeObj instanceof FluidType)) return def;
		FluidType type = (FluidType) typeObj;
		IChemFluidHandler handler = getHandler(type);
		return handler != null ? handler.getStyleOverride(type, def) : def;
	}
}
