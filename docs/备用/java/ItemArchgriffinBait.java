package com.makentmgreatagain.europa;

import java.util.List;

import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.europa.entity.EntityEuropaArchgriffin;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MathHelper;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

/**
 * 皇鹫酸腥诱饵（酸鱼 + 不稳态X晶体 + 高纯硅晶甲片）：
 * 在欧罗巴露天地面右键激活，从酸雾高空引来 20 格翼展巨型 Boss「渊蚀大狮鹫」。
 */
public class ItemArchgriffinBait extends Item {

	public ItemArchgriffinBait() {
		setUnlocalizedName("archgriffin_bait");
		setTextureName(MakeNTMGreatAgain.MODID + ":archgriffin_bait");
		setCreativeTab(ModCreativeTabs.TAB_RESOURCES);
		setMaxStackSize(16);
	}

	@Override
	@SuppressWarnings("rawtypes")
	public boolean onItemUse(ItemStack stack, EntityPlayer player, World world,
			int x, int y, int z, int side, float hitX, float hitY, float hitZ) {
		if(world.isRemote) {
			if(EuropaLostMode.isEuropaWorld(world) && world.canBlockSeeTheSky(x, y + 1, z)) {
				for(int i = 0; i < 24; i++) {
					world.spawnParticle("happyVillager",
							x + 0.5D + (world.rand.nextDouble() - 0.5D) * 1.4D,
							y + 1.0D + i * 0.9D,
							z + 0.5D + (world.rand.nextDouble() - 0.5D) * 1.4D,
							0.0D, 0.25D, 0.0D);
				}
			}
			return true;
		}

		if(!EuropaLostMode.isEuropaWorld(world)) {
			return true;
		}
		if(!world.canBlockSeeTheSky(x, y + 1, z)) {
			return true;
		}

		AxisAlignedBB check = AxisAlignedBB.getBoundingBox(
				x - 96.0D, 0.0D, z - 96.0D,
				x + 96.0D, 256.0D, z + 96.0D);
		List existing = world.getEntitiesWithinAABB(EntityEuropaArchgriffin.class, check);
		if(existing != null && !existing.isEmpty()) {
			return true;
		}

		// 在玩家视线前方 18 格、高空 +22 格的酸雾云层中召唤巨型渊蚀大狮鹫俯冲登场
		double radYaw = Math.toRadians(player.rotationYaw);
		double sx = x + 0.5D - Math.sin(radYaw) * 18.0D;
		double sz = z + 0.5D + Math.cos(radYaw) * 18.0D;
		double sy = Math.min(242.0D, y + 23.0D);

		EntityEuropaArchgriffin boss = new EntityEuropaArchgriffin(world);
		float yawToPlayer = (float) (Math.atan2(player.posZ - sz, player.posX - sx) * 180.0D / Math.PI) - 90.0F;
		yawToPlayer = MathHelper.wrapAngleTo180_float(yawToPlayer);
		boss.setLocationAndAngles(sx, sy, sz, yawToPlayer, 0.0F);
		boss.rotationYawHead = yawToPlayer;
		boss.renderYawOffset = yawToPlayer;
		boss.setAttackTarget(player);
		boss.setBossState(EntityEuropaArchgriffin.STATE_DESCEND);
		world.spawnEntityInWorld(boss);

		world.playSoundEffect(x + 0.5D, y + 1.0D, z + 0.5D, "mob.enderdragon.growl", 3.0F, 0.68F);
		world.playSoundEffect(x + 0.5D, y + 1.0D, z + 0.5D, "ambient.weather.thunder", 2.0F, 0.85F);

		if(!player.capabilities.isCreativeMode) {
			stack.stackSize--;
		}
		return true;
	}

	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("item.archgriffin_bait.desc"));
	}
}
