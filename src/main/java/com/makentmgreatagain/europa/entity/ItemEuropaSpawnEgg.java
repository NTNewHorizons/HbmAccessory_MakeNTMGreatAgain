package com.makentmgreatagain.europa.entity;

import java.util.List;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Facing;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.fluids.IFluidBlock;

/**
 * 欧罗巴原生水生鱼类刷怪蛋（放入原版「杂项 / Miscellaneous」创造标签栏，与原版刷怪蛋并列）：
 * <ul>
 *   <li>meta 0: 氟膜灯鳉 ({@link EntityFluorofin})</li>
 *   <li>meta 1: 硫囊蝠鲼 ({@link EntitySulfurRay})</li>
 *   <li>meta 2: 裂渊硝鳗 ({@link EntityNitrosylEel})</li>
 *   <li>meta 3: 熔壳热液鱼 ({@link EntityVentChimera})</li>
 * </ul>
 * <p>支持右键实心方块及直接右键酸腐核海水 / 水面投放。</p>
 */
public class ItemEuropaSpawnEgg extends Item {

	public static final int META_FLUOROFIN    = 0;
	public static final int META_SULFUR_RAY   = 1;
	public static final int META_NITROSYL_EEL = 2;
	public static final int META_VENT_CHIMERA = 3;
	public static final int META_ACID_PETREL  = 4;
	public static final int META_CORRO_SHRIKE = 5;
	public static final int META_SEABED_CENTIPEDE = 6;
	public static final int META_BONE_SPIDER      = 7;
	public static final int META_FLUORITE_GOLEM   = 8;
	public static final int META_SILICA_WHEEL     = 9;
	public static final int META_ACID_PITCHER     = 10;
	public static final int COUNT = 11;

	private static final String[] ENTITY_LANG_KEYS = new String[] {
		"entity.makentmgreatagain.mnga_fluorofin.name",
		"entity.makentmgreatagain.mnga_sulfur_ray.name",
		"entity.makentmgreatagain.mnga_nitrosyl_eel.name",
		"entity.makentmgreatagain.mnga_vent_chimera.name",
		"entity.makentmgreatagain.mnga_acid_petrel.name",
		"entity.makentmgreatagain.mnga_corro_shrike.name",
		"entity.makentmgreatagain.mnga_seabed_centipede.name",
		"entity.makentmgreatagain.mnga_bone_spider.name",
		"entity.makentmgreatagain.mnga_fluorite_golem.name",
		"entity.makentmgreatagain.mnga_silica_wheel.name",
		"entity.makentmgreatagain.mnga_acid_pitcher.name"
	};

	private static final int[] BASE_COLORS = new int[] {
		0xB8DDD6, // 氟膜灯鳉：淡青白全氟膜
		0x4A5438, // 硫囊蝠鲼：暗橄榄背甲
		0x1B1D24, // 裂渊硝鳗：深渊焦黑鳞
		0x3E3B39, // 熔壳热液鱼：暗铁硫重甲
		0xDCE4E8, // 氟羽酸鸥：极地雪白羽翼
		0x25262E, // 蚀甲酸鸦：焦黑掠食鸦羽
		0x34382E, // 渊底酸蜈：暗橄榄几丁质背甲
		0x2E342A, // 骨棘酸蛛：暗灰绿几丁质重甲
		0x9FA69B, // 氟晶石魔：灰白欧罗巴石灰钙岩
		0x363C44, // 硅晶吞蚀球：暗石墨多晶硅岩壳
		0x462648  // 蚀雾捕酸笼：暗锈紫肉质捕虫囊
	};

	private static final int[] SPOT_COLORS = new int[] {
		0x55F29E, // 氟膜灯鳉：青绿荧光鳍纹
		0xE89B2D, // 硫囊蝠鲼：琥珀浮力油囊
		0xD93B2B, // 裂渊硝鳗：亚硝酰氯红鳃
		0xF26D1F, // 熔壳热液鱼：热液熔橘甲缝
		0x4A6B78, // 氟羽酸鸥：石板蓝翅尖
		0xC83E2B, // 蚀甲酸鸦：赤红警示眼与羽纹
		0x968C64, // 渊底酸蜈：骨脊背棱与酸腺斑点
		0xE2DCBE, // 骨棘酸蛛：惨白磷化背棘
		0x3EE6B5, // 氟晶石魔：青绿荧光萤石晶核
		0xA8C6C8, // 硅晶吞蚀球：霜白烟石英晶簇与内核
		0x9CC23E  // 蚀雾捕酸笼：囊内暗绿强酸液
	};

	@SideOnly(Side.CLIENT)
	private IIcon overlayIcon;

	public ItemEuropaSpawnEgg() {
		this.setHasSubtypes(true);
		this.setUnlocalizedName("europa_spawn_egg");
		this.setCreativeTab(CreativeTabs.tabMisc);
	}

	@Override
	public String getItemStackDisplayName(ItemStack stack) {
		int meta = stack != null ? stack.getItemDamage() : 0;
		if(meta < 0 || meta >= COUNT) meta = 0;
		String prefix = StatCollector.translateToLocal("item.monsterPlacer.name").trim();
		String mobName = StatCollector.translateToLocal(ENTITY_LANG_KEYS[meta]).trim();
		return prefix + " " + mobName;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public boolean requiresMultipleRenderPasses() {
		return true;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerIcons(IIconRegister reg) {
		this.itemIcon = reg.registerIcon("minecraft:spawn_egg");
		this.overlayIcon = reg.registerIcon("minecraft:spawn_egg_overlay");
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIconFromDamageForRenderPass(int meta, int pass) {
		return pass > 0 ? this.overlayIcon : this.itemIcon;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public int getColorFromItemStack(ItemStack stack, int pass) {
		int meta = stack != null ? stack.getItemDamage() : 0;
		if(meta < 0 || meta >= COUNT) meta = 0;
		return pass == 0 ? BASE_COLORS[meta] : SPOT_COLORS[meta];
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void getSubItems(Item item, CreativeTabs tab, List list) {
		for(int i = 0; i < COUNT; i++) {
			list.add(new ItemStack(item, 1, i));
		}
	}

	@Override
	public boolean onItemUse(ItemStack stack, EntityPlayer player, World world,
			int x, int y, int z, int side, float hitX, float hitY, float hitZ) {
		if(world.isRemote) return true;

		Block b = world.getBlock(x, y, z);
		int tx = x + Facing.offsetsXForSide[side];
		int ty = y + Facing.offsetsYForSide[side];
		int tz = z + Facing.offsetsZForSide[side];
		double yOff = (side == 1 && b != null && b.getRenderType() == 11) ? 0.5D : 0.0D;

		EntityLiving spawned = spawnFish(world, stack.getItemDamage(), tx + 0.5D, ty + yOff, tz + 0.5D);
		if(spawned != null) {
			if(stack.hasDisplayName()) {
				spawned.setCustomNameTag(stack.getDisplayName());
			}
			if(!player.capabilities.isCreativeMode) {
				stack.stackSize--;
			}
		}
		return true;
	}

	@Override
	public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
		if(world.isRemote) return stack;

		MovingObjectPosition mop = this.getMovingObjectPositionFromPlayer(world, player, true);
		if(mop == null) return stack;

		if(mop.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
			int bx = mop.blockX;
			int by = mop.blockY;
			int bz = mop.blockZ;
			if(!world.canMineBlock(player, bx, by, bz)) return stack;
			if(!player.canPlayerEdit(bx, by, bz, mop.sideHit, stack)) return stack;

			Block hit = world.getBlock(bx, by, bz);
			if(hit instanceof BlockLiquid || hit instanceof IFluidBlock || EntityEuropaFish.isSwimmableLiquid(hit)) {
				EntityLiving spawned = spawnFish(world, stack.getItemDamage(), bx + 0.5D, by + 0.25D, bz + 0.5D);
				if(spawned != null) {
					if(stack.hasDisplayName()) {
						spawned.setCustomNameTag(stack.getDisplayName());
					}
					if(!player.capabilities.isCreativeMode) {
						stack.stackSize--;
					}
				}
			}
		}
		return stack;
	}

	public static EntityLiving spawnFish(World world, int meta, double x, double y, double z) {
		if(world == null) return null;
		EntityLiving mob;
		switch(meta) {
			case META_FLUOROFIN:    mob = new EntityFluorofin(world); break;
			case META_SULFUR_RAY:   mob = new EntitySulfurRay(world); break;
			case META_NITROSYL_EEL: mob = new EntityNitrosylEel(world); break;
			case META_VENT_CHIMERA: mob = new EntityVentChimera(world); break;
			case META_ACID_PETREL:  mob = new EntityAcidPetrel(world); break;
			case META_CORRO_SHRIKE: mob = new EntityCorroShrike(world); break;
			case META_SEABED_CENTIPEDE: mob = new EntitySeabedCentipede(world); break;
			case META_BONE_SPIDER:      mob = new EntityBoneSpider(world); break;
			case META_FLUORITE_GOLEM:   mob = new EntityFluoriteGolem(world); break;
			case META_SILICA_WHEEL:     mob = new EntitySilicaWheel(world); break;
			case META_ACID_PITCHER:     mob = new EntityAcidPitcher(world); break;
			default: return null;
		}
		float yaw = MathHelper.wrapAngleTo180_float(world.rand.nextFloat() * 360.0F);
		mob.setLocationAndAngles(x, y, z, yaw, 0.0F);
		mob.rotationYawHead = yaw;
		mob.renderYawOffset = yaw;
		mob.onSpawnWithEgg(null);
		world.spawnEntityInWorld(mob);
		mob.playLivingSound();
		return mob;
	}
}
