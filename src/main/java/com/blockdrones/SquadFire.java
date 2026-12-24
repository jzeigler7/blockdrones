package com.blockdrones;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** One physical press. Share the newest server ray across shots still turning. */
final class SquadFire {
    private final Map<UUID, Integer> turns = new LinkedHashMap<>();
    final SquadAction action;
    private final int slot;
    private final int start;
    private int turn;
    private int sampled;
    private boolean released;
    Vec3 point;
    BlockPos block;
    UUID entity;

    SquadFire(ServerPlayer owner, SquadAction action) {
        this.action = action;
        slot = owner.getInventory().getSelectedSlot();
        start = owner.tickCount;
        sampled = start - 1;
    }

    boolean active(ServerPlayer owner) {
        return !released && owner.tickCount - sampled <= 3 && owner.getInventory().getSelectedSlot() == slot
                && owner.getMainHandItem().isEmpty() && owner.containerMenu == owner.inventoryMenu
                && owner.isAlive() && !owner.isSpectator();
    }

    void release() {
        released = true;
    }

    // Spread a full rotation across the five-tick cooldown. More than five
    // shooters can share a tick, but every shooter still pays for its own aim.
    int quota(int shooters) {
        int period = action.mode.cooldown;
        int phase = (sampled - start) % period;
        return Math.max(1, (phase + 1) * shooters / period - phase * shooters / period);
    }

    int lastTurn(DroneEntity drone) {
        return turns.getOrDefault(drone.getUUID(), 0);
    }

    void selected(DroneEntity drone) {
        turns.put(drone.getUUID(), ++turn);
        if (turns.size() > FollowCommand.CAPACITY) turns.remove(turns.keySet().iterator().next());
    }

    String sample(ServerPlayer owner, SquadCommand command, boolean repeat) {
        if (!active(owner) || sampled == owner.tickCount) return "";
        sampled = owner.tickCount;
        // Give a normal click time to release before committing extra expensive shots.
        if (repeat && action != SquadAction.RAP && sampled - start < 5) return "";
        point = null;
        block = null;
        entity = null;
        var hit = command.fireSight(owner);
        if (hit == null) return "No clear aim";
        if (hit instanceof EntityHitResult direct) {
            if (!repeat && direct.getEntity() instanceof DroneEntity guard && DefenseShell.click(owner, guard)) {
                release();
                return "Shell released";
            }
            entity = direct.getEntity().getUUID();
        } else if (hit instanceof BlockHitResult terrain && hit.getType() == HitResult.Type.BLOCK) {
            block = terrain.getBlockPos();
        }
        point = hit.getLocation();
        return Maneuver.volley(owner, this, repeat);
    }
}
