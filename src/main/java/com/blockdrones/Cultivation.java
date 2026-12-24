package com.blockdrones;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.network.PacketDistributor;

/** Ground placement and vanilla growth shared by field and orchard workers. */
final class Cultivation {
    static boolean permitted(DroneEntity drone, ServerPlayer owner, BlockPos pos) {
        var level = owner.level();
        return owner.mayBuild() && level.isLoaded(pos) && level.isInWorldBounds(pos)
                && level.getWorldBorder().isWithinBounds(pos) && owner.mayInteract(level, pos)
                && owner.mayInteract(level, pos.below()) && EventHooks.canEntityGrief(level, drone);
    }

    static boolean aim(DroneEntity drone, BlockPos pos) {
        return drone.turn(Vec3.atBottomCenterOf(pos).add(0, 0.05, 0).subtract(drone.lensPivot()), 1);
    }

    static boolean place(DroneEntity drone, ServerPlayer owner, BlockPos pos, BlockState plant, int slot) {
        var level = owner.level();
        if (!permitted(drone, owner, pos) || !level.isEmptyBlock(pos) || !plant.canSurvive(level, pos)) return false;
        var target = Vec3.atBottomCenterOf(pos).add(0, 0.05, 0);
        var ray = new LaserRay(drone.lensPivot(), target);
        if (!ray.loaded(level, 1) || drone.lensPivot().distanceTo(target) > LaserRay.GREEN
                || !(ray.trace(level, drone) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.MISS
                || !DronePlacement.place(drone, slot, pos, plant, Direction.UP)) return false;
        beam(drone, target, LaserPackets.Color.RED);
        return true;
    }

    static boolean fertilize(DroneEntity drone, ServerPlayer owner, BlockPos pos) {
        var level = owner.level();
        var cargo = drone.power().inventory();
        int slot = 0;
        while (slot < cargo.getContainerSize() && !cargo.getItem(slot).is(Items.BONE_MEAL)) slot++;
        if (slot == cargo.getContainerSize() || !permitted(drone, owner, pos)) return false;
        var point = Vec3.atBottomCenterOf(pos).add(0, 0.05, 0);
        var ray = new LaserRay(drone.lensPivot(), point);
        if (!ray.loaded(level, 1) || drone.lensPivot().distanceTo(point) > LaserRay.GREEN
                || !(ray.trace(level, drone) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(pos)) return false;
        if (level.getBlockState(pos).getBlock() instanceof SaplingBlock && (!level.isAreaLoaded(pos, 16)
                || !level.getWorldBorder().isWithinBounds(pos.offset(-16, 0, -16))
                || !level.getWorldBorder().isWithinBounds(pos.offset(16, 0, 16)))) return false;
        var meal = cargo.getItem(slot);
        int count = meal.getCount();
        if (!BoneMealItem.applyBonemeal(meal, level, pos, owner) || count == meal.getCount()) return false;
        cargo.setChanged();
        level.levelEvent(1505, pos, 15);
        beam(drone, point, LaserPackets.Color.WHITE);
        return true;
    }

    private static void beam(DroneEntity drone, Vec3 point, LaserPackets.Color color) {
        PacketDistributor.sendToPlayersTrackingEntity(drone, new LaserPackets.Beam(
                LaserRay.lens(drone, point), point, color, drone.getId(), Vec3.ZERO));
    }
}
