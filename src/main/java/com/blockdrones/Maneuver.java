package com.blockdrones;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.blockdrones.DroneModule.Family;
import com.blockdrones.LaserEmitter.Mode;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A temporary assignment holds its place in FOLLOW. */
final class Maneuver {
    private final SquadAction action;
    private Vec3 point;
    private UUID entity;
    private BlockPos block;
    private boolean started;
    private int attempts;
    DefenseShell shell;
    WallPlan wall;

    Maneuver(SquadAction action, Vec3 point) {
        this.action = action;
        this.point = point;
    }

    private boolean usable(ItemStack stack) {
        return DroneModule.remaining(stack) >= action.mode.cost(stack);
    }

    static int priority(DroneEntity drone, SquadAction action) {
        if (action == SquadAction.SHEL) return Math.round(drone.getHealth()) + SquadOrder.armor(drone);
        if (action == SquadAction.WALL) {
            // Keep equally capable builders in place when they spend a block.
            int supplies = WallPlan.supplies(drone);
            return supplies >= 9 ? 3 : supplies >= WallPlan.HEIGHT ? 2 : supplies > 0 ? 1 : 0;
        }
        var mode = action.mode;
        if (mode == Mode.CANNON && drone.getHealth() <= LaserEmitter.CANNON_STRAIN) return 0;
        if (!DirectiveEquipment.available(drone, Family.COMBAT, stack -> DroneModule.remaining(stack) >= mode.cost(stack))) return 0;
        int ready = drone.emitter.orange <= mode.aim ? 4 : 1;
        return ready + (Family.COMBAT.accepts(drone.emitter.combat()) ? 1 : 0);
    }

    static String activate(ServerPlayer owner, SquadAction action, SquadCommand target) {
        var squads = FollowSquads.get(owner.level());
        if (action == SquadAction.SHEL) return DefenseShell.toggle(owner, squads.available(owner));
        var hit = target.pick(owner);
        if (hit == null) return "Aim at a clear target within 64 blocks";
        if (hit instanceof EntityHitResult direct && direct.getEntity() instanceof DroneEntity guard
                && DefenseShell.click(owner, guard)) return "Shell released";
        if (action == SquadAction.WALL) return WallPlan.tap(owner, hit);
        var task = new Maneuver(action, hit.getLocation());
        if (hit instanceof EntityHitResult direct) {
            if (!(direct.getEntity() instanceof LivingEntity)) return "Invalid target";
            task.entity = direct.getEntity().getUUID();
            task.point = direct.getEntity().getBoundingBox().getCenter();
        } else if (hit instanceof BlockHitResult terrain) {
            task.block = terrain.getBlockPos();
        }
        var members = squads.available(owner);
        members.sort(Comparator.comparingDouble((DroneEntity d) -> d.distanceToSqr(owner))
                .thenComparingLong(DroneEntity::getDroneNumber));
        DroneEntity fallback = null;
        Vec3 lift = null;
        for (var drone : members) {
            if (drone.emitter.orange > action.mode.aim || priority(drone, action) == 0
                    || hit instanceof EntityHitResult direct && !Turret.hostile(drone, owner, direct.getEntity())) continue;
            var power = drone.power();
            if (power.estimate(owner.level(), drone.blockPosition()).hoverTicks(power.remaining()) < action.mode.aim + 1) continue;
            if (action == SquadAction.RING || task.acquire(drone, owner)) return task.issue(drone, drone.position());
            // A centered follower may have its owner in the beam. Prefer every clear
            // muzzle before trying a short vertical adjustment above the same slot.
            if (fallback == null && drone.lensPivot().distanceTo(task.point) <= LaserRay.ORANGE
                    && FollowFlight.clear(drone, owner.level(), new Vec3(0, 1.25, 0))) {
                fallback = drone;
                lift = drone.position().add(0, 1.25, 0);
            }
        }
        return fallback == null ? "Need a ready shooter and a clear lane within 32 blocks" : task.issue(fallback, lift);
    }

    private String issue(DroneEntity drone, Vec3 goal) {
        DirectiveEquipment.module(drone, Family.COMBAT, this::usable);
        SquadOrder.temporary(drone, this, goal);
        return "BD-" + drone.getDroneNumber() + "  " + action.title;
    }

    void tick(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        if (shell != null) {
            shell.update(order, drone, owner);
            return;
        }
        if (wall != null) {
            wall.build(order, drone, owner);
            return;
        }
        if (started) {
            if (drone.emitter.aim == 0) order.stop(drone, owner,
                    drone.emitter.last == LaserEmitter.Result.FIRED ? null : drone.emitter.last.message().getString());
            return;
        }
        if (++attempts > 16) {
            order.stop(drone, owner, "Firing lane blocked");
            return;
        }
        if (action != SquadAction.RING && !acquire(drone, owner)) {
            if (drone.position().closerThan(order.goal, 0.01)) order.stop(drone, owner, "Firing lane blocked");
            return;
        }
        order.goal = drone.position();
        var laser = drone.emitter;
        if (!DirectiveEquipment.module(drone, Family.COMBAT, this::usable)
                || laser.orange > action.mode.aim || action == SquadAction.CAN && drone.getHealth() <= LaserEmitter.CANNON_STRAIN) {
            order.stop(drone, owner, "Shooter unavailable");
            return;
        }
        started = true;
        laser.startCombat(drone, action.mode, point, action == SquadAction.RING ? Turret.contacts(drone, owner) : List.of());
    }

    private boolean acquire(DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        if (entity != null) {
            if (!(level.getEntity(entity) instanceof LivingEntity mob) || !Turret.hostile(drone, owner, mob)) return false;
            point = mob.getBoundingBox().getCenter();
        }
        Vec3 eye = drone.lensPivot();
        var ray = new LaserRay(eye, point.add(point.subtract(eye).normalize().scale(0.01)));
        if (eye.distanceTo(point) > LaserRay.ORANGE || !ray.loaded(level, 1)) return false;
        var hit = ray.trace(level, drone);
        if (entity != null) return hit instanceof EntityHitResult direct && direct.getEntity().getUUID().equals(entity);
        return hit instanceof BlockHitResult terrain && terrain.getType() == HitResult.Type.BLOCK
                && block.equals(terrain.getBlockPos()) && owner.mayInteract(level, block) && LaserRay.hasGap(drone, terrain);
    }

    boolean track(DroneEntity drone, ServerPlayer owner) {
        if (!started || owner == null || !drone.canManage(owner) || owner.level() != drone.level() || !drone.following()) return false;
        if (action == SquadAction.RING || drone.emitter.paidBurst()) return true;
        if (!acquire(drone, owner)) return false;
        drone.emitter.follow(point);
        return true;
    }
}
