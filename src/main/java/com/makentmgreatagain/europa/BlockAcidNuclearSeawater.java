package com.makentmgreatagain.europa;

import java.util.Random;

import com.hbm.handler.HazmatRegistry;
import com.hbm.items.armor.ArmorFSBPowered;
import com.hbm.util.ContaminationUtil;
import com.hbm.util.ContaminationUtil.ContaminationType;
import com.hbm.util.ContaminationUtil.HazardType;
import com.makentmgreatagain.MakeNTMGreatAgain;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fluids.BlockFluidClassic;
import net.minecraftforge.fluids.Fluid;

/**
 * 「酸腐核海水」世界流体方块：
 * <ul>
 *   <li>欧罗巴失联模式中替代全图海洋水方块；</li>
 *   <li>具强酸性与微弱放射性：未穿足额防化服/耐酸防护下海会持续腐蚀护甲、造成酸蚀伤害并叠加辐射；</li>
 *   <li>严禁用原版铁桶舀取（详见 {@link EuropaLostEventHandler}：直接销毁铁桶并施加 25s 中毒 III + 5s 反胃）。</li>
 * </ul>
 */
public class BlockAcidNuclearSeawater extends BlockFluidClassic {

	public static final DamageSource DMG_ACID_SEA = new DamageSource("mnga.acid_sea").setDamageBypassesArmor();
	public static final String TAG_ARMOR_ACID_CORR = "mnga_acid_corr";
	private static final String TAG_LAST_ACID_TICK = "mnga_acid_sea_tick";
	private static final String TAG_LAST_CORR_TICK = "mnga_acid_corr_tick";
	private static final String TAG_ITEM_DISSOLVE_AT = "mnga_item_dissolve_at";

	@SideOnly(Side.CLIENT)
	private IIcon stillIcon;
	@SideOnly(Side.CLIENT)
	private IIcon flowIcon;

	public BlockAcidNuclearSeawater(Fluid fluid) {
		super(fluid, Material.water);
		setBlockName("acid_nuclear_seawater");
		// 降低光学衰减使阳光可穿透至深海床，配合 Pass 1 半透明渲染让水面与水下清晰看见海底生物
		setLightOpacity(1);
		setQuantaPerBlock(5);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public int getRenderBlockPass() {
		// BlockFluidClassic 默认返回 0（不透明通道且关闭混合），会彻底遮挡水下实体与海床；
		// 改为 Pass 1（与原版水一致的半透明渲染通道），确保透过海面可见海底地形与海洋生物。
		return 1;
	}

	@Override
	public int tickRate(World world) {
		// 原版水扩散步频为 5 tick，酸腐核海水扩散速度降为水的 50% (10 tick)
		return 10;
	}

	@Override
	public void updateTick(World world, int x, int y, int z, Random rand) {
		// 像原版水一样自带源方块填补：水平相邻至少 2 个海水源方块，且下方为固体方块或海水源方块时自动补成源方块
		if(!world.isRemote && !isSourceBlock(world, x, y, z)) {
			int adjacentSources = 0;
			if(isSourceBlock(world, x + 1, y, z)) adjacentSources++;
			if(isSourceBlock(world, x - 1, y, z)) adjacentSources++;
			if(isSourceBlock(world, x, y, z + 1)) adjacentSources++;
			if(isSourceBlock(world, x, y, z - 1)) adjacentSources++;

			if(adjacentSources >= 2) {
				Block below = world.getBlock(x, y - 1, z);
				if(below.getMaterial().isSolid() || isSourceBlock(world, x, y - 1, z)) {
					world.setBlockMetadataWithNotify(x, y, z, 0, 3);
				}
			}
		}
		super.updateTick(world, x, y, z, rand);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		stillIcon = reg.registerIcon(MakeNTMGreatAgain.MODID + ":acid_nuclear_seawater_still");
		flowIcon = reg.registerIcon(MakeNTMGreatAgain.MODID + ":acid_nuclear_seawater_flow");
		if(getFluid() != null) {
			getFluid().setIcons(stillIcon, flowIcon);
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int meta) {
		return (side == 0 || side == 1) ? stillIcon : flowIcon;
	}

	/**
	 * 多尺度旋转平滑洋流染色：打破大洋表面 16×16 贴图平铺的整齐格子感，
	 * 形成 10~30 格尺度的自然酸雾洋流深浅波纹与暗绿深海色带（仅在区块网格重建时 O(1) 计算，零帧率开销）。
	 */
	@Override
	@SideOnly(Side.CLIENT)
	public int colorMultiplier(IBlockAccess world, int x, int y, int z) {
		// 旋转坐标系采样 28 格大尺度洋流 + 11 格中尺度酸藻涡流，彻底消除正交轴向规律感
		double u1 = (x * 0.80D + z * 0.60D) / 28.0D;
		double v1 = (-x * 0.60D + z * 0.80D) / 28.0D;
		double u2 = (x * 0.50D - z * 0.866D) / 11.0D;
		double v2 = (x * 0.866D + z * 0.50D) / 11.0D;

		double n1 = smoothValueNoise(u1, v1, 1337);
		double n2 = smoothValueNoise(u2, v2, 7331);
		// 组合至 [0.0, 1.0]，大洋流占 65%、中涡流占 35%
		double blend = n1 * 0.65D + n2 * 0.35D;

		// 平滑按深度轻度压暗（避免在 y = SEA_LEVEL - 4 处出现生硬的块状亮度跳变）
		double depth = Math.max(0.0D, Math.min(12.0D, (double) (EuropaLostMode.SEA_LEVEL - y)));
		double depthFactor = 1.0D - (depth / 12.0D) * 0.08D;

		// R: 0.83..1.00, G: 0.88..1.00, B: 0.76..0.95 —— 暗部偏深橄榄绿，亮部偏酸黄绿
		int r = clampByte((int) Math.round((212.0D + blend * 43.0D) * depthFactor));
		int g = clampByte((int) Math.round((224.0D + blend * 31.0D) * depthFactor));
		int b = clampByte((int) Math.round((194.0D + (1.0D - blend) * 44.0D) * depthFactor));
		return (r << 16) | (g << 8) | b;
	}

	private static int clampByte(int v) {
		return v < 0 ? 0 : (v > 255 ? 255 : v);
	}

	private static double smoothValueNoise(double x, double z, int seed) {
		int ix = (int) Math.floor(x);
		int iz = (int) Math.floor(z);
		double fx = x - ix;
		double fz = z - iz;
		double sx = fx * fx * (3.0D - 2.0D * fx);
		double sz = fz * fz * (3.0D - 2.0D * fz);

		double v00 = hash01(ix,     iz,     seed);
		double v10 = hash01(ix + 1, iz,     seed);
		double v01 = hash01(ix,     iz + 1, seed);
		double v11 = hash01(ix + 1, iz + 1, seed);

		double nx0 = v00 + (v10 - v00) * sx;
		double nx1 = v01 + (v11 - v01) * sx;
		return nx0 + (nx1 - nx0) * sz;
	}

	private static double hash01(int x, int z, int seed) {
		int h = x * 374761393 + z * 668265263 + seed * 1442695041;
		h = (h ^ (h >>> 13)) * 1274126177;
		h ^= (h >>> 16);
		return (h & 0x7FFFFFFF) / (double) 0x7FFFFFFF;
	}

	@Override
	public boolean canDisplace(IBlockAccess world, int x, int y, int z) {
		if(world.getBlock(x, y, z).getMaterial().isLiquid()) return false;
		return super.canDisplace(world, x, y, z);
	}

	@Override
	public boolean displaceIfPossible(World world, int x, int y, int z) {
		if(world.getBlock(x, y, z).getMaterial().isLiquid()) return false;
		return super.displaceIfPossible(world, x, y, z);
	}

	@Override
	public void onEntityCollidedWithBlock(World world, int x, int y, int z, Entity entity) {
		if(world == null || world.isRemote || entity == null || entity.isDead) return;

		// 0. 欧罗巴耐酸气垫船、其乘员以及欧罗巴原生海洋鱼类/飞行生物/渊底酸蜈免疫酸腐核海水腐蚀
		if(entity instanceof EntityAcidHoverboat
				|| entity.ridingEntity instanceof EntityAcidHoverboat
				|| entity instanceof com.makentmgreatagain.europa.entity.EntityEuropaFish
				|| entity instanceof com.makentmgreatagain.europa.entity.EntityEuropaFlier
				|| entity instanceof com.makentmgreatagain.europa.entity.EntitySeabedCentipede
				|| entity instanceof com.makentmgreatagain.europa.entity.EntityCentipedePart
				|| entity instanceof com.makentmgreatagain.europa.entity.EntityBoneSpider
				|| entity instanceof com.makentmgreatagain.europa.entity.EntityFluoriteGolem
				|| entity instanceof com.makentmgreatagain.europa.entity.EntitySilicaWheel
				|| entity instanceof com.makentmgreatagain.europa.entity.EntityAcidPitcher
				|| entity instanceof com.makentmgreatagain.europa.entity.EntityEuropaSpike
				|| entity instanceof com.makentmgreatagain.europa.entity.EntityCentipedeAcidSpit) {
			return;
		}

		// 1. 掉落物落入酸腐核海水后在 40~80 tick (2~4 秒) 内腐蚀销毁（无音效）：
		//    按实体 ID 错峰每 20 tick 仅检测一次，大幅节省多掉落物落海时的碰撞判定开销；
		//    欧罗巴原生生物的抗酸组织掉落物免疫酸海溶解。
		if(entity instanceof EntityItem) {
			if(entity instanceof com.makentmgreatagain.herosword.EntityItemHeroSword) return;
			long now = world.getTotalWorldTime();
			if(((now + (entity.getEntityId() & 0x7FFFFFFF)) % 20L) != 0L) return;

			NBTTagCompound ed = entity.getEntityData();
			long lastTick = ed.getLong(TAG_LAST_ACID_TICK);
			if(lastTick == now) return;
			ed.setLong(TAG_LAST_ACID_TICK, now);

			ItemStack st = ((EntityItem) entity).getEntityItem();
			if(isAcidProofNativeDrop(st)) return;

			long dissolveAt = ed.getLong(TAG_ITEM_DISSOLVE_AT);
			if(dissolveAt <= 0L || (lastTick > 0L && now - lastTick > 45L)) {
				// 首次入海（或离海超过 2 秒后再次入海）：配合 0~19 tick 错峰，均匀落在 40~79 tick 溶解
				dissolveAt = now + 30L + world.rand.nextInt(21);
				ed.setLong(TAG_ITEM_DISSOLVE_AT, dissolveAt);
				return;
			}
			if(now >= dissolveAt) {
				entity.setDead();
			}
			return;
		}

		// 每实体每 10 tick (0.5 秒) 结算一次强酸伤害，防止同时重叠多个海水方块时刷屏瞬杀
		long now = world.getTotalWorldTime();
		NBTTagCompound ed = entity.getEntityData();
		if(now - ed.getLong(TAG_LAST_ACID_TICK) < 10L) return;
		ed.setLong(TAG_LAST_ACID_TICK, now);

		// 2. 非生物实体（木船、矿车等）：原版木船每 tick 自动衰减 1 点受损值，单次给予 6.0F (+60) 可在 ~1 秒内迅速腐蚀解体
		if(!(entity instanceof EntityLivingBase)) {
			entity.attackEntityFrom(DMG_ACID_SEA, 6.0F);
			return;
		}

		EntityLivingBase living = (EntityLivingBase) entity;
		if(living instanceof EntityPlayer && ((EntityPlayer) living).capabilities.isCreativeMode) return;

		// 3. 玩家专属下海防酸判定：仅全套 4 件护甲且胸甲装有有效「耐酸防腐覆层插件」时免疫海水伤害与护甲腐蚀
		boolean oneSecElapsed = (now - ed.getLong(TAG_LAST_CORR_TICK) >= 20L);
		if(living instanceof EntityPlayer) {
			EntityPlayer player = (EntityPlayer) living;
			if(ItemAcidProofMod.hasFullArmorSet(player) && ItemAcidProofMod.getInstalledMod(player) != null) {
				if(oneSecElapsed) {
					ed.setLong(TAG_LAST_CORR_TICK, now);
					if(ItemAcidProofMod.consumeImmersionSecond(player)) {
						return;
					}
				} else {
					return;
				}
			}
			if(oneSecElapsed) {
				ed.setLong(TAG_LAST_CORR_TICK, now);
				corrodePlayerArmor(world, player);
			}
		}

		// 4. 其余所有海内生物（未穿耐酸防护的玩家及一切非玩家生物）均持续受到高额穿透护甲强酸伤害与辐射
		float hazRes = 0.0F;
		if(living instanceof EntityPlayer) {
			try {
				hazRes = HazmatRegistry.getResistance((EntityPlayer) living);
			} catch(Throwable ignored) {}
		}

		// 每 0.5 秒结算一次：无防护实体 3.0F (6 血/秒)，部分防化 2.0F (4 血/秒)，满防化无耐酸插件 1.25F (2.5 血/秒)
		float dmg = (living instanceof EntityPlayer)
				? (hazRes >= 0.85F ? 1.25F : (hazRes >= 0.40F ? 2.0F : 3.0F))
				: 3.0F;
		living.hurtResistantTime = 0;
		living.attackEntityFrom(DMG_ACID_SEA, dmg);

		// 核海水微弱辐射沾染
		if(hazRes < 0.85F) {
			try {
				ContaminationUtil.contaminate(living, HazardType.RADIATION, ContaminationType.CREATIVE, 0.35F);
			} catch(Throwable ignored) {}
		}

		// 无防护浸入时附加酸毒
		if(hazRes < 0.25F) {
			living.addPotionEffect(new PotionEffect(Potion.poison.id, 20 * 4, 1));
		}
	}

	/**
	 * 强酸海水腐蚀玩家身上所有未受耐酸插件保护的护甲：
	 * <ul>
	 *   <li>动力护甲（如 M1TTY 环境套装）与无常规耐久护甲：按每秒 +5% 累积强酸腐蚀度并损耗电量，达 100%（约 20 秒）整件蚀毁；</li>
	 *   <li>普通可损坏护甲：按每秒至少 4 点或 1/24 最大耐久高速蚀耗，耐久耗尽立即蚀毁。</li>
	 * </ul>
	 */
	private static void corrodePlayerArmor(World world, EntityPlayer player) {
		if(player == null || player.inventory == null || player.inventory.armorInventory == null) return;
		boolean corrodedAny = false;
		boolean dissolvedAny = false;

		for(int slot = 0; slot < 4; slot++) {
			ItemStack armor = player.inventory.armorInventory[slot];
			if(armor == null || armor.getItem() == null) continue;
			if(isZircaloyCorrosionProofArmor(armor.getItem())) continue;
			corrodedAny = true;

			if((armor.getItem() instanceof ArmorFSBPowered) || !armor.isItemStackDamageable() || armor.getMaxDamage() <= 0) {
				if(armor.stackTagCompound == null) {
					armor.stackTagCompound = new NBTTagCompound();
				}
				int corr = armor.stackTagCompound.getInteger(TAG_ARMOR_ACID_CORR) + 5;
				if(armor.getItem() instanceof ArmorFSBPowered) {
					ArmorFSBPowered powered = (ArmorFSBPowered) armor.getItem();
					long drain = Math.max(1L, powered.getMaxCharge(armor) / 25L);
					powered.dischargeBattery(armor, drain);
				}
				if(corr >= 100) {
					player.inventory.armorInventory[slot] = null;
					dissolvedAny = true;
				} else {
					armor.stackTagCompound.setInteger(TAG_ARMOR_ACID_CORR, corr);
				}
			} else {
				int maxDmg = armor.getMaxDamage();
				int step = Math.max(4, maxDmg / 24);
				int nextDmg = armor.getItemDamage() + step;
				if(nextDmg >= maxDmg) {
					player.inventory.armorInventory[slot] = null;
					dissolvedAny = true;
				} else {
					armor.setItemDamage(nextDmg);
				}
			}
		}

		if(corrodedAny) {
			player.inventory.markDirty();
			if(player.inventoryContainer != null) {
				player.inventoryContainer.detectAndSendChanges();
			}
			world.playSoundAtEntity(player, "random.fizz", 0.55F, 0.85F + world.rand.nextFloat() * 0.25F);
		}
		if(dissolvedAny) {
			world.playSoundAtEntity(player, "random.break", 0.9F, 0.85F);
			ChatComponentTranslation msg = new ChatComponentTranslation("mnga.europa.armor.dissolved");
			msg.getChatStyle().setColor(EnumChatFormatting.RED);
			player.addChatComponentMessage(msg);
		}
	}

	private static boolean isZircaloyCorrosionProofArmor(net.minecraft.item.Item item) {
		if(item == null) return false;
		return item == com.makentmgreatagain.init.ModItems.zircaloy_ti_helmet
				|| item == com.makentmgreatagain.init.ModItems.zircaloy_ti_plate
				|| item == com.makentmgreatagain.init.ModItems.zircaloy_ti_legs
				|| item == com.makentmgreatagain.init.ModItems.zircaloy_ti_boots;
	}

	private static boolean isAcidProofNativeDrop(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return false;
		net.minecraft.item.Item it = stack.getItem();
		return it == com.makentmgreatagain.init.ModItems.acid_fish_raw
				|| it == com.makentmgreatagain.init.ModItems.acid_fish_membrane
				|| it == com.makentmgreatagain.init.ModItems.sulfur_ray_hide
				|| it == com.makentmgreatagain.init.ModItems.sulfur_mist_sac
				|| it == com.makentmgreatagain.init.ModItems.abyssal_eel_fang
				|| it == com.makentmgreatagain.init.ModItems.nitrosyl_venom_sac
				|| it == com.makentmgreatagain.init.ModItems.magma_iron_scale
				|| it == com.makentmgreatagain.init.ModItems.acid_feather
				|| it == com.makentmgreatagain.init.ModItems.corro_crow_beak
				|| it == com.makentmgreatagain.init.ModItems.acid_black_feather
				|| it == com.makentmgreatagain.init.ModItems.centipede_chitin_plate
				|| it == com.makentmgreatagain.init.ModItems.centipede_venom_gland
				|| it == com.makentmgreatagain.init.ModItems.phosphor_bone_cluster
				|| it == com.makentmgreatagain.init.ModItems.fluor_calcium_crust
				|| it == com.makentmgreatagain.init.ModItems.silica_carapace_plate
				|| it == com.makentmgreatagain.init.ModItems.europa_whole_fluorofin
				|| it == com.makentmgreatagain.init.ModItems.europa_whole_sulfur_ray
				|| it == com.makentmgreatagain.init.ModItems.europa_whole_nitrosyl_eel
				|| it == com.makentmgreatagain.init.ModItems.europa_whole_vent_chimera
				|| it == com.makentmgreatagain.init.ModItems.deacid_fluorofin_fillet
				|| it == com.makentmgreatagain.init.ModItems.pressed_sulfur_ray_jerky
				|| it == com.makentmgreatagain.init.ModItems.detoxed_eel_cutlet
				|| it == com.makentmgreatagain.init.ModItems.seared_abyssal_eel
				|| it == com.makentmgreatagain.init.ModItems.arc_seared_ironfish
				|| it == com.makentmgreatagain.init.ModItems.calcified_bone_reed
				|| it == com.makentmgreatagain.init.ModItems.pitcher_acid_gland
				|| it == com.makentmgreatagain.init.ModItems.pitcher_spore
				|| it == net.minecraft.item.Item.getItemFromBlock(com.makentmgreatagain.init.ModBlocks.silica_thorn_fern)
				|| it == com.hbm.items.ModItems.ingot_silicon
				|| it == net.minecraft.init.Items.quartz;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void randomDisplayTick(World world, int x, int y, int z, Random rand) {
		if(rand.nextInt(40) == 0 && world.isAirBlock(x, y + 1, z)) {
			double px = x + rand.nextDouble();
			double py = y + 0.94D;
			double pz = z + rand.nextDouble();
			world.spawnParticle("smoke", px, py, pz, 0.0D, 0.025D, 0.0D);
		}
	}
}
