package com.makentmgreatagain.europa;

import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.init.ModItems;

import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * 电叉在欧罗巴酸腐核海水中电出的 4 种「整条欧罗巴鱼」：
 * <ul>
 *   <li>生吃极度危险（强酸/硫毒/亚硝酰氯/铁硫硬鳞硌牙），引导玩家走「四鱼四机」奇特处理或木酒桶发酵；</li>
 *   <li><b>早期清水脱酸彩蛋</b>：将「整条酸海灯鱼」丢入原版清水中浸泡 3 秒，会在水中剧烈冒酸泡中和脱酸，
 *       每条转化为 2× 酸海生鱼肉（可直接烧烤），方便前期未建化工厂时应急。</li>
 * </ul>
 */
public class ItemEuropaWholeFish extends ItemFood {

	public static final int KIND_FLUOROFIN    = 0;
	public static final int KIND_SULFUR_RAY   = 1;
	public static final int KIND_NITROSYL_EEL = 2;
	public static final int KIND_VENT_CHIMERA = 3;

	private static final String TAG_WASH_TICKS = "mngaFreshWashTicks";
	private static final int WASH_DURATION_TICKS = 60; // 3 秒清水冒泡中和脱酸

	private final int kind;

	public ItemEuropaWholeFish(String name, int kind) {
		super(1, 0.1F, false);
		this.kind = kind;
		this.setUnlocalizedName(name);
		this.setTextureName("makentmgreatagain:" + name);
		this.setCreativeTab(ModCreativeTabs.TAB_RESOURCES);
		this.setMaxStackSize(64);
	}

	public int getKind() {
		return this.kind;
	}

	@Override
	protected void onFoodEaten(ItemStack stack, World world, EntityPlayer player) {
		if(world.isRemote) return;
		switch(this.kind) {
			case KIND_FLUOROFIN:
				player.addPotionEffect(new PotionEffect(Potion.confusion.id, 140, 0));
				player.addPotionEffect(new PotionEffect(Potion.hunger.id, 200, 0));
				player.attackEntityFrom(DamageSource.magic, 1.5F);
				world.playSoundAtEntity(player, "random.fizz", 0.7F, 1.3F);
				break;
			case KIND_SULFUR_RAY:
				player.addPotionEffect(new PotionEffect(Potion.poison.id, 160, 0));
				player.addPotionEffect(new PotionEffect(Potion.confusion.id, 140, 0));
				world.playSoundAtEntity(player, "random.fizz", 0.7F, 0.9F);
				break;
			case KIND_NITROSYL_EEL:
				player.addPotionEffect(new PotionEffect(Potion.poison.id, 200, 1));
				player.addPotionEffect(new PotionEffect(Potion.blindness.id, 80, 0));
				player.attackEntityFrom(DamageSource.magic, 2.0F);
				world.playSoundAtEntity(player, "random.fizz", 0.85F, 1.1F);
				break;
			case KIND_VENT_CHIMERA:
				// 铁硫重鳞直接硌崩牙
				player.attackEntityFrom(DamageSource.generic, 3.0F);
				player.addPotionEffect(new PotionEffect(Potion.digSlowdown.id, 140, 0));
				world.playSoundAtEntity(player, "dig.stone", 1.0F, 1.35F);
				break;
			default:
				break;
		}
	}

	@Override
	public boolean onEntityItemUpdate(EntityItem entityItem) {
		if(this.kind != KIND_FLUOROFIN || entityItem == null || entityItem.worldObj == null || entityItem.isDead) {
			return false;
		}
		World world = entityItem.worldObj;
		int bx = MathHelper.floor_double(entityItem.posX);
		int by = MathHelper.floor_double(entityItem.posY + 0.15D);
		int bz = MathHelper.floor_double(entityItem.posZ);
		if(!world.blockExists(bx, by, bz)) return false;

		Block b = world.getBlock(bx, by, bz);
		if(b != Blocks.water && b != Blocks.flowing_water) {
			// 离开清水则清零脱酸计时
			if(!world.isRemote && entityItem.getEntityData().hasKey(TAG_WASH_TICKS)) {
				entityItem.getEntityData().removeTag(TAG_WASH_TICKS);
			}
			return false;
		}

		if(world.isRemote) {
			if((entityItem.ticksExisted % 3) == 0) {
				double ox = (world.rand.nextDouble() - 0.5D) * 0.35D;
				double oz = (world.rand.nextDouble() - 0.5D) * 0.35D;
				world.spawnParticle("bubble", entityItem.posX + ox, entityItem.posY + 0.25D, entityItem.posZ + oz, 0.0D, 0.08D, 0.0D);
				world.spawnParticle("smoke", entityItem.posX + ox, entityItem.posY + 0.35D, entityItem.posZ + oz, 0.0D, 0.04D, 0.0D);
			}
			return false;
		}

		NBTTagCompound ed = entityItem.getEntityData();
		int wash = ed.getInteger(TAG_WASH_TICKS) + 1;
		ed.setInteger(TAG_WASH_TICKS, wash);

		if(wash % 15 == 1) {
			world.playSoundEffect(entityItem.posX, entityItem.posY + 0.2D, entityItem.posZ, "random.fizz", 0.45F, 1.25F + world.rand.nextFloat() * 0.2F);
		}

		if(wash >= WASH_DURATION_TICKS && ModItems.acid_fish_raw != null) {
			ItemStack stack = entityItem.getEntityItem();
			int fishCount = (stack != null ? stack.stackSize : 1);
			int outTotal = fishCount * 2;
			double px = entityItem.posX;
			double py = entityItem.posY + 0.25D;
			double pz = entityItem.posZ;
			entityItem.setDead();

			world.playSoundEffect(px, py, pz, "random.fizz", 0.85F, 1.55F);
			while(outTotal > 0) {
				int batch = Math.min(64, outTotal);
				outTotal -= batch;
				EntityItem out = new EntityItem(world, px, py, pz, new ItemStack(ModItems.acid_fish_raw, batch));
				out.motionX = (world.rand.nextDouble() - 0.5D) * 0.12D;
				out.motionY = 0.22D;
				out.motionZ = (world.rand.nextDouble() - 0.5D) * 0.12D;
				out.delayBeforeCanPickup = 8;
				world.spawnEntityInWorld(out);
			}
			return true;
		}
		return false;
	}
}
