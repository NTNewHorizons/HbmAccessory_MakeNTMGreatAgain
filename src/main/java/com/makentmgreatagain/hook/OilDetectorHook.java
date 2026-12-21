package com.makentmgreatagain.hook;

import com.hbm.main.MainRegistry;
import com.hbm.main.NTMSounds;
import com.hbm.packet.PacketDispatcher;
import com.hbm.packet.toclient.PlayerInformPacket;
import com.hbm.util.ChatBuilder;
import com.makentmgreatagain.init.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * HBM 原版「石油探测仪」运行时扩展钩子：
 * 保留油田探测逻辑，同时支持探测主世界「可燃冰矿层」与欧罗巴「Eeloo可燃冰矿层」。
 */
public final class OilDetectorHook {

	private static final int[][] NEARBY_OFFSETS = new int[][] {
		{ 5, 0 }, { -5, 0 }, { 0, 5 }, { 0, -5 },
		{ 10, 0 }, { -10, 0 }, { 0, 10 }, { 0, -10 },
		{ 5, 5 }, { -5, 5 }, { 5, -5 }, { -5, -5 },
		{ 16, 0 }, { -16, 0 }, { 0, 16 }, { 0, -16 },
		{ 12, 12 }, { -12, 12 }, { 12, -12 }, { -12, -12 }
	};

	private OilDetectorHook() { }

	public static boolean handleRightClick(Object itemObj, Object stackObj, Object worldObj, Object playerObj) {
		if(!(itemObj instanceof Item) || !(worldObj instanceof World) || !(playerObj instanceof EntityPlayer)) {
			return false;
		}
		Item item = (Item) itemObj;
		World world = (World) worldObj;
		EntityPlayer player = (EntityPlayer) playerObj;

		int x = MathHelper.floor_double(player.posX);
		int y = MathHelper.floor_double(player.posY);
		int z = MathHelper.floor_double(player.posZ);
		int topY = Math.min(255, y + 15);

		boolean directOil = false;
		boolean directHydrate = false;
		boolean nearbyOil = false;
		boolean nearbyHydrate = false;

		if(world.blockExists(x, 1, z)) {
			for(int i = topY; i >= 1; i--) {
				Block b = world.getBlock(x, i, z);
				if(b == com.hbm.blocks.ModBlocks.ore_oil) {
					directOil = true;
				} else if(isGasHydrateBlock(b)) {
					directHydrate = true;
				}
				if(directOil && directHydrate) break;
			}
		}

		for(int k = 0; k < NEARBY_OFFSETS.length; k++) {
			if(nearbyOil && nearbyHydrate) break;
			int sx = x + NEARBY_OFFSETS[k][0];
			int sz = z + NEARBY_OFFSETS[k][1];
			if(!world.blockExists(sx, 1, sz)) continue;
			for(int i = topY; i >= 1; i--) {
				Block b = world.getBlock(sx, i, sz);
				if(b == com.hbm.blocks.ModBlocks.ore_oil) {
					nearbyOil = true;
				} else if(isGasHydrateBlock(b)) {
					nearbyHydrate = true;
				}
				if(nearbyOil && nearbyHydrate) break;
			}
		}

		if(!world.isRemote && player instanceof EntityPlayerMP) {
			String baseKey = item.getUnlocalizedName();
			ChatBuilder chat;
			if(directOil && directHydrate) {
				chat = ChatBuilder.start("")
						.nextTranslation("mnga.oil_detector.bullseye_both")
						.color(EnumChatFormatting.AQUA);
			} else if(directOil) {
				chat = ChatBuilder.start("")
						.nextTranslation(baseKey + ".bullseye")
						.color(EnumChatFormatting.DARK_GREEN);
				if(nearbyHydrate) {
					chat.nextTranslation("mnga.oil_detector.suffix_hydrate_near")
							.color(EnumChatFormatting.AQUA);
				}
			} else if(directHydrate) {
				chat = ChatBuilder.start("")
						.nextTranslation("mnga.oil_detector.bullseye_hydrate")
						.color(EnumChatFormatting.AQUA);
				if(nearbyOil) {
					chat.nextTranslation("mnga.oil_detector.suffix_oil_near")
							.color(EnumChatFormatting.GOLD);
				}
			} else if(nearbyOil && nearbyHydrate) {
				chat = ChatBuilder.start("")
						.nextTranslation("mnga.oil_detector.detected_both")
						.color(EnumChatFormatting.GOLD);
			} else if(nearbyOil) {
				chat = ChatBuilder.start("")
						.nextTranslation(baseKey + ".detected")
						.color(EnumChatFormatting.GOLD);
			} else if(nearbyHydrate) {
				chat = ChatBuilder.start("")
						.nextTranslation("mnga.oil_detector.detected_hydrate")
						.color(EnumChatFormatting.DARK_AQUA);
			} else {
				chat = ChatBuilder.start("")
						.nextTranslation("mnga.oil_detector.none")
						.color(EnumChatFormatting.RED);
			}

			PacketDispatcher.wrapper.sendTo(
					new PlayerInformPacket(chat.flush(), MainRegistry.proxy.ID_DETONATOR),
					(EntityPlayerMP) player);
		}

		world.playSoundAtEntity(player, NTMSounds.TECH_BLEEP, 1.0F, 1.0F);
		player.swingItem();
		return true;
	}

	private static boolean isGasHydrateBlock(Block b) {
		return b != null && (b == ModBlocks.ore_gas_hydrate || b == ModBlocks.ore_gas_hydrate_eeloo);
	}
}
