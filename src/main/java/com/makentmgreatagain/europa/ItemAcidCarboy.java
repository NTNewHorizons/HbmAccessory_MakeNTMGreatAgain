package com.makentmgreatagain.europa;

import java.util.List;

import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.init.ModBlocks;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

/**
 * 耐酸铅陶罐（前期手动取酸腐核海水 / 洁净淡水的专用耐酸容器，1000 mB）：
 * <ul>
 *   <li>meta 0：空耐酸铅陶罐（右键海面酸腐核海水或普通水源直接舀取，不腐蚀不中毒）；</li>
 *   <li>meta 1：酸腐核海水铅陶罐（1000 mB，已接入 HBM FluidContainerRegistry，可倒入铅衬储罐与后续中和池）；</li>
 *   <li>meta 2：洁净淡水铅陶罐（1000 mB，已接入 HBM FluidContainerRegistry）。</li>
 * </ul>
 */
public class ItemAcidCarboy extends Item {

	public static final int META_EMPTY = 0;
	public static final int META_ACID_SEA = 1;
	public static final int META_WATER = 2;

	@SideOnly(Side.CLIENT)
	private IIcon[] icons;

	public ItemAcidCarboy() {
		setHasSubtypes(true);
		setMaxDamage(0);
		setMaxStackSize(16);
		setUnlocalizedName("acid_carboy");
		setCreativeTab(ModCreativeTabs.TAB_RESOURCES);
	}

	@Override
	public int getItemStackLimit(ItemStack stack) {
		return (stack != null && stack.getItemDamage() == META_EMPTY) ? 16 : 4;
	}

	@Override
	public boolean hasContainerItem(ItemStack stack) {
		return stack != null && stack.getItemDamage() != META_EMPTY;
	}

	@Override
	public ItemStack getContainerItem(ItemStack stack) {
		return hasContainerItem(stack) ? new ItemStack(this, 1, META_EMPTY) : null;
	}

	@Override
	public String getUnlocalizedName(ItemStack stack) {
		int meta = stack != null ? stack.getItemDamage() : 0;
		switch(meta) {
		case META_ACID_SEA: return "item.acid_carboy_acid";
		case META_WATER:    return "item.acid_carboy_water";
		default:            return "item.acid_carboy_empty";
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerIcons(IIconRegister reg) {
		icons = new IIcon[3];
		icons[META_EMPTY]    = reg.registerIcon(MakeNTMGreatAgain.MODID + ":acid_carboy_empty");
		icons[META_ACID_SEA] = reg.registerIcon(MakeNTMGreatAgain.MODID + ":acid_carboy_acid");
		icons[META_WATER]    = reg.registerIcon(MakeNTMGreatAgain.MODID + ":acid_carboy_water");
		this.itemIcon = icons[META_EMPTY];
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIconFromDamage(int meta) {
		if(icons == null) return this.itemIcon;
		if(meta < 0 || meta >= icons.length) meta = 0;
		return icons[meta];
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void getSubItems(Item item, CreativeTabs tab, List list) {
		list.add(new ItemStack(item, 1, META_EMPTY));
		list.add(new ItemStack(item, 1, META_ACID_SEA));
		list.add(new ItemStack(item, 1, META_WATER));
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean adv) {
		int meta = stack != null ? stack.getItemDamage() : 0;
		if(meta == META_EMPTY) {
			list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("mnga.europa.carboy.tip_empty"));
		} else if(meta == META_ACID_SEA) {
			list.add(EnumChatFormatting.YELLOW + StatCollector.translateToLocal("mnga.europa.carboy.tip_acid"));
			list.add(EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("mnga.europa.carboy.tip_pour"));
		} else if(meta == META_WATER) {
			list.add(EnumChatFormatting.AQUA + StatCollector.translateToLocal("mnga.europa.carboy.tip_water"));
			list.add(EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("mnga.europa.carboy.tip_pour"));
		}
	}

	@Override
	public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
		if(stack == null || player == null) return stack;
		int meta = stack.getItemDamage();

		// 空罐：右键直接舀取酸腐核海水源方块或普通水源方块
		if(meta == META_EMPTY) {
			MovingObjectPosition mop = this.getMovingObjectPositionFromPlayer(world, player, true);
			if(mop == null || mop.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return stack;
			int x = mop.blockX;
			int y = mop.blockY;
			int z = mop.blockZ;
			if(!world.canMineBlock(player, x, y, z) || !player.canPlayerEdit(x, y, z, mop.sideHit, stack)) {
				return stack;
			}
			Block b = world.getBlock(x, y, z);
			int bMeta = world.getBlockMetadata(x, y, z);
			int targetMeta = -1;
			if(b == ModBlocks.acid_nuclear_seawater && bMeta == 0) {
				targetMeta = META_ACID_SEA;
			} else if((b == Blocks.water || b == Blocks.flowing_water) && bMeta == 0) {
				targetMeta = META_WATER;
			}
			if(targetMeta < 0) return stack;

			if(!world.isRemote) {
				world.setBlockToAir(x, y, z);
				world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "game.neutral.swim.splash", 0.65F, 1.15F);
				ItemStack filled = new ItemStack(this, 1, targetMeta);
				if(player.capabilities.isCreativeMode) {
					return stack;
				}
				if(stack.stackSize == 1) {
					return filled;
				}
				stack.stackSize--;
				if(!player.inventory.addItemStackToInventory(filled)) {
					player.dropPlayerItemWithRandomChoice(filled, false);
				}
				player.inventory.markDirty();
				player.inventoryContainer.detectAndSendChanges();
			}
			return stack;
		}

		// 满罐：潜行右键将液体倒回世界
		if(player.isSneaking()) {
			MovingObjectPosition mop = this.getMovingObjectPositionFromPlayer(world, player, false);
			if(mop == null || mop.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return stack;
			int px = mop.blockX;
			int py = mop.blockY;
			int pz = mop.blockZ;
			switch(mop.sideHit) {
			case 0: py--; break;
			case 1: py++; break;
			case 2: pz--; break;
			case 3: pz++; break;
			case 4: px--; break;
			case 5: px++; break;
			default: break;
			}
			if(!player.canPlayerEdit(px, py, pz, mop.sideHit, stack)) return stack;
			Block dest = world.getBlock(px, py, pz);
			if(!world.isAirBlock(px, py, pz) && !dest.isReplaceable(world, px, py, pz)) return stack;

			Block placeFluid = (meta == META_ACID_SEA) ? ModBlocks.acid_nuclear_seawater : Blocks.flowing_water;
			if(placeFluid == null) return stack;

			if(!world.isRemote) {
				world.setBlock(px, py, pz, placeFluid, 0, 3);
				world.playSoundEffect(px + 0.5D, py + 0.5D, pz + 0.5D, "game.neutral.swim.splash", 0.65F, 0.95F);
				if(player.capabilities.isCreativeMode) {
					return stack;
				}
				ItemStack empty = new ItemStack(this, 1, META_EMPTY);
				if(stack.stackSize == 1) {
					return empty;
				}
				stack.stackSize--;
				if(!player.inventory.addItemStackToInventory(empty)) {
					player.dropPlayerItemWithRandomChoice(empty, false);
				}
				player.inventory.markDirty();
				player.inventoryContainer.detectAndSendChanges();
			}
		}
		return stack;
	}
}
