package com.makentmgreatagain.packet;

import com.hbm.tileentity.TileEntityMachineBase;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/** Shared server-side authorization for machine control packets. */
public final class MachinePacketSecurity {

    /**
     * 兜底半径：与 HBM 机器基类 getUseRange() 的 12 格对齐。
     * 旧值 8 格比"界面能开的距离"还小：大型机核心格内缩于机身，玩家贴着机身远端
     * 开界面时距核心格 9~11 格，界面能开但控制包被静默丢弃，客户端预显约 1 秒后
     * 被服务端同步弹回（燃气轮机阀门"怎么调都回 0"的根因）。
     */
    private static final double MAX_DISTANCE_SQ = 144.0D;
    /** 查方块/TE 之前的粗略距离硬上限（36 格），防止伪造坐标绕过 blockExists 之前做无意义查询。 */
    private static final double PRECHECK_MAX_DISTANCE_SQ = 36.0D * 36.0D;

    private MachinePacketSecurity() {
    }

    /**
     * 在调用 {@link World#getTileEntity} 之前先做维度、高度、距离与 {@link World#blockExists} 校验，
     * 彻底杜绝恶意客户端伪造坐标强制服务端加载/生成任意区块。
     */
    @SuppressWarnings("unchecked")
    public static <T extends TileEntity> T getLoadedTileEntityInRange(
            EntityPlayer player, World world, int x, int y, int z, Class<T> expectedType, double maxDistSq) {
        if(player == null || world == null || world.isRemote || player.worldObj != world) return null;
        if(y < 0 || y >= 256) return null;
        if(player.getDistanceSq(x + 0.5D, y + 0.5D, z + 0.5D) > maxDistSq) return null;
        if(!world.blockExists(x, y, z)) return null;
        TileEntity te = world.getTileEntity(x, y, z);
        if(te == null || te.isInvalid() || !expectedType.isInstance(te)) return null;
        return (T) te;
    }

    /** 先校验已加载区块与类型，再执行完整的 {@link #canOperate} 权限/操作半径检查。 */
    public static <T extends TileEntity> T getOperableTileEntity(
            EntityPlayer player, World world, int x, int y, int z, Class<T> expectedType) {
        T te = getLoadedTileEntityInRange(player, world, x, y, z, expectedType, PRECHECK_MAX_DISTANCE_SQ);
        if(te == null || !canOperate(player, te)) return null;
        return te;
    }

    public static boolean canOperate(EntityPlayer player, TileEntity tile) {
        if(player == null || tile == null || tile.isInvalid() || player.worldObj == null) return false;
        if(tile.getWorldObj() != player.worldObj || tile.getWorldObj().isRemote) return false;
        if(!player.worldObj.blockExists(tile.xCoord, tile.yCoord, tile.zCoord)) return false;

        // 控制包的有效范围必须与"界面能开的范围"一致：HBM 基类按 getUseRange() 判，
        // 这里复用同一判定，避免两套距离标准互相打架
        double distanceSq = player.getDistanceSq(tile.xCoord + 0.5D, tile.yCoord + 0.5D,
                tile.zCoord + 0.5D);
        if(tile instanceof TileEntityMachineBase) {
            if(!((TileEntityMachineBase) tile).isUseableByPlayer(player)) return false;
        } else if(distanceSq > MAX_DISTANCE_SQ) {
            return false;
        }

        return player.canPlayerEdit(tile.xCoord, tile.yCoord, tile.zCoord, 0, null);
    }
}
