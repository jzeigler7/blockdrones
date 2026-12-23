package com.blockdrones;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/** Commit a validated placement and pay from the same cargo slot, or restore the world. */
final class DronePlacement {
    static boolean place(DroneEntity drone, int slot, BlockPos pos, BlockState state, Direction face) {
        var level = (ServerLevel) drone.level();
        var cargo = drone.power().inventory();
        var payment = cargo.getItem(slot).copy();
        if (!payment.is(state.getBlock().asItem()) || !level.isEmptyBlock(pos)) return false;
        var snapshot = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlock(pos, state, Block.UPDATE_CLIENTS)) return false;
        if (EventHooks.onBlockPlace(drone, snapshot, face) || !drone.isAlive()
                || !ItemStack.matches(cargo.getItem(slot), payment) || level.getBlockState(pos) != state) {
            snapshot.restore();
            return false;
        }
        cargo.removeItem(slot, 1);
        level.updateNeighborsAt(pos, state.getBlock());
        return true;
    }
}
