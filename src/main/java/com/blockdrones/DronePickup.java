package com.blockdrones;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;

/** Physical item contact for powered drones, independent of their directive. */
final class DronePickup {
    private static final String WORK_DROP = "blockdrones:work_drop";

    // Vanilla merges stacks only when their pickup targets match. Tag our
    // own reservations so drones cannot take ordinary player-only items.
    static void reserve(DroneEntity worker, ItemEntity item) {
        if (item.getTarget() != null || worker.ownerId() == null) return;
        item.setTarget(worker.ownerId());
        item.getPersistentData().putBoolean(WORK_DROP, true);
    }

    static boolean reserved(ItemEntity item) {
        return item.getTarget() != null && item.getPersistentData().getBooleanOr(WORK_DROP, false);
    }

    static void release(DroneEntity worker, ItemEntity item) {
        if (reserved(item) && worker.isOwnedBy(item.getTarget())) {
            item.setTarget(null);
            item.getPersistentData().remove(WORK_DROP);
        }
    }

    static boolean accessible(DroneEntity drone, ItemEntity item) {
        return item.getTarget() == null || drone.getUUID().equals(item.getTarget())
                || reserved(item) && drone.isOwnedBy(item.getTarget());
    }

    static AABB reach(DroneEntity drone) {
        // The same margins that Player.aiStep uses around the player's body.
        return drone.getBoundingBox().inflate(1, 0.5, 1);
    }

    static void scan(DroneEntity drone, ServerLevel level) {
        if (!drone.isAlive() || !drone.power().enabled()) return;
        for (var item : level.getEntitiesOfClass(ItemEntity.class, reach(drone))) {
            if (!eligible(drone, item)) continue;
            var point = item.getBoundingBox().getCenter();
            if (!new LaserRay(drone.lensPivot(), point).loaded(level, 0)
                    || level.clip(new ClipContext(drone.lensPivot(), point, ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE, drone)).getType() != HitResult.Type.MISS) continue;
            take(drone, item);
        }
    }

    static boolean eligible(DroneEntity drone, ItemEntity item) {
        return item.isAlive() && !item.hasPickUpDelay() && !item.getItem().isEmpty()
                && accessible(drone, item);
    }

    // The caller checks reach and sight. Never discard a partial stack.
    static boolean take(DroneEntity drone, ItemEntity item) {
        var stack = item.getItem();
        var rest = drone.power().inventory().addItem(stack.copy());
        if (rest.isEmpty()) {
            item.discard();
            return true;
        }
        if (rest.getCount() != stack.getCount()) item.setItem(rest);
        return false;
    }
}
