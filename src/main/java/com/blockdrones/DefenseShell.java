package com.blockdrones;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Two flush layers around a single standing space, plus a roof. */
final class DefenseShell {
    private static final Map<ServerPlayer, DefenseShell> ACTIVE = new WeakHashMap<>();
    private static final int[][] SIDES = {{0, 1}, {1, 1}, {-1, 1}, {1, 0}, {-1, 0}, {1, -1}, {-1, -1}, {0, -1}};
    private final List<UUID> guards = new ArrayList<>();
    private final Vec3 anchor;
    private final ResourceKey<Level> dimension;
    private final Map<UUID, FollowFlight.LocalRoute> routes = new HashMap<>();
    private int age;
    private UUID passing;
    private int passUntil;
    private int clearUntil;
    private int lastProgress;
    private int settled;

    private DefenseShell(ServerPlayer owner) {
        anchor = owner.position();
        dimension = owner.level().dimension();
    }

    static boolean active(ServerPlayer owner) {
        return ACTIVE.containsKey(owner);
    }

    static String toggle(ServerPlayer owner, List<DroneEntity> members) {
        if (active(owner)) return release(owner);
        if (owner.isPassenger()) return "Dismount to form a shell";
        var shell = new DefenseShell(owner);
        members.removeIf(d -> d.getHealth() < d.getMaxHealth() * 0.5 || !SquadOrder.approach(d, shell.anchor));
        members.sort(Comparator.comparingInt(SquadOrder::armor).reversed()
                .thenComparing(Comparator.comparingDouble(DroneEntity::getHealth).reversed())
                .thenComparingLong(DroneEntity::getDroneNumber));
        if (members.size() > 17) members.subList(17, members.size()).clear();
        var forward = owner.getDirection().getUnitVec3();
        var right = owner.getDirection().getClockWise().getUnitVec3();
        // Check every cell before assigning any orders. At a diagonal a waiting
        // follower may already overlap the corner it will shortly vacate.
        var goals = new ArrayList<Vec3>();
        for (int i = 0; i < 17; i++) {
            int[] side = SIDES[i % 8];
            var goal = i == 16 ? shell.anchor.add(0, 2, 0) : shell.anchor.add(0, i / 8, 0)
                    .add(forward.scale(side[1])).add(right.scale(side[0]));
            if (vacant(owner, goal)) goals.add(goal);
        }
        // Reusing the previous box while it is opening leaves two stacked rows
        // in the incoming flight lanes. Make room before staggered entry.
        if (members.stream().anyMatch(d -> d.position().subtract(shell.anchor).horizontalDistanceSqr() < 4)) {
            shell.clearUntil = 5;
        }
        for (var goal : goals) {
            if (members.isEmpty()) break;
            var drone = members.stream().min(Comparator.comparingDouble(d -> {
                var offset = d.position().subtract(goal);
                return 3 * offset.horizontalDistanceSqr() + Math.abs(offset.y);
            })).orElseThrow();
            members.remove(drone);
            var task = new Maneuver(SquadAction.SHEL, goal);
            task.shell = shell;
            SquadOrder.temporary(drone, task, goal);
            shell.guards.add(drone.getUUID());
        }
        if (shell.guards.isEmpty()) return "Need healthy followers and clear space";
        ACTIVE.put(owner, shell);
        return "Shell  " + shell.guards.size() + " / 17  -  Use a guard to release";
    }

    private static boolean vacant(ServerPlayer owner, Vec3 feet) {
        var box = new AABB(feet.add(-0.5, 0, -0.5), feet.add(0.5, 1, 0.5)).deflate(1E-6);
        var level = owner.level();
        return level.isInWorldBounds(BlockPos.containing(feet)) && level.getWorldBorder().isWithinBounds(box)
                && new LaserRay(feet, feet).loaded(level, 1) && level.noBlockCollision(null, box)
                && !level.containsAnyLiquid(box) && level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && !e.isSpectator() && !(e instanceof DroneEntity drone
                        && drone.following() && drone.canManage(owner) && drone.order == null)).isEmpty();
    }

    static boolean click(ServerPlayer owner, DroneEntity drone) {
        if (!drone.canManage(owner) || drone.order == null || !drone.order.shielding()
                || drone.order.action.shell != ACTIVE.get(owner)) return false;
        release(owner);
        return true;
    }

    static String release(ServerPlayer owner) {
        var shell = ACTIVE.remove(owner);
        if (shell != null) {
            for (var id : shell.guards) {
                if (!(owner.level().getEntity(id) instanceof DroneEntity drone) || !shell.contains(drone)) continue;
                var offset = drone.position().subtract(owner.position());
                var forward = Vec3.directionFromRotation(0, owner.getYRot());
                // Open the two front rows before anyone crosses the exit to regroup.
                if (offset.horizontalDistanceSqr() < 3 && offset.dot(forward) > 0.35) {
                    drone.liftTo = owner.getY() + 2.25 + Math.clamp(offset.y, 0, 1);
                    drone.exitTicks = 9;
                } else {
                    drone.liftTo = Double.NEGATIVE_INFINITY;
                    drone.exitTicks = 4;
                }
                drone.cancelOrder();
            }
        }
        return "Shell released";
    }

    private boolean contains(DroneEntity drone) {
        return drone.order != null && drone.order.shielding() && drone.order.action.shell == this;
    }

    static void tick(ServerPlayer owner) {
        var shell = ACTIVE.get(owner);
        if (shell == null) return;
        var level = owner.level();
        var anchor = shell.anchor;
        shell.age++;
        shell.guards.removeIf(id -> !(level.getEntity(id) instanceof DroneEntity drone)
                || !shell.contains(drone) || !drone.following() || !drone.canManage(owner));
        int arrived = 0;
        for (var id : shell.guards) {
            if (level.getEntity(id) instanceof DroneEntity d && d.position().closerThan(d.order.goal, 1E-6)) arrived++;
        }
        if (arrived < shell.guards.size()) shell.clearLanes(level);
        if (arrived != shell.settled) {
            shell.settled = arrived;
            shell.lastProgress = shell.age;
        }
        if (arrived < shell.guards.size() && shell.age - shell.lastProgress > 16) {
            // A static row of settled guards can seal the direct lane even
            // when the floating obstacle is no longer adjacent. Give every
            // stalled guard an independent search instead of repeating entry.
            for (var id : shell.guards) {
                if (level.getEntity(id) instanceof DroneEntity d && !d.position().closerThan(d.order.goal, 1E-6)) {
                    shell.routes.computeIfAbsent(id, ignored -> new FollowFlight.LocalRoute(anchor.y));
                }
            }
            shell.lastProgress = shell.age + 12;
            shell.passing = null;
        }
        if (shell.guards.isEmpty() || !owner.isAlive() || owner.isSpectator() || owner.isPassenger() || shell.dimension != level.dimension()
                || !owner.position().closerThan(anchor, 3) || owner.getY() < anchor.y - 0.3) {
            release(owner);
            return;
        }
        // Client input is suppressed while enclosed. Correct drift within the standing
        // cell, but never pull the owner back from a teleport, fall or changed terrain.
        if (!owner.position().closerThan(anchor, 0.16)) {
            if (!level.noCollision(owner, owner.getBoundingBox().move(anchor.subtract(owner.position())).deflate(1E-5))) {
                release(owner);
                return;
            }
            owner.setDeltaMovement(Vec3.ZERO);
            if (owner.connection == null) owner.setPos(anchor);
            else owner.connection.teleport(anchor.x, anchor.y, anchor.z, owner.getYRot(), owner.getXRot());
        }
    }

    private void clearLanes(ServerLevel level) {
        // Each vertical lane fills bottom first. On a second activation an
        // upper guard may already be directly between the lower guard and its
        // destination. Trade assignments instead of trying to pass through it.
        for (var id : guards) {
            if (!(level.getEntity(id) instanceof DroneEntity upper)) continue;
            var top = upper.order.goal;
            if (Math.abs(top.y - anchor.y - 1) > 1E-5
                    || upper.position().subtract(top).horizontalDistanceSqr() > 1E-12) continue;
            for (var other : guards) {
                if (!(level.getEntity(other) instanceof DroneEntity lower)
                        || !lower.order.goal.closerThan(top.add(0, -1, 0), 1E-5)) continue;
                if (lower.position().subtract(top).horizontalDistanceSqr() > 1E-12
                        || lower.getY() > upper.getY()) {
                    upper.order.goal = lower.order.goal;
                    lower.order.goal = top;
                }
                break;
            }
        }
    }

    Vec3 step(DroneEntity drone, ServerLevel level, Vec3 goal) {
        // Stagger approaches. Fly above the waiting formation, align exactly over
        // the assigned cell and descend without cutting across the adjacent column.
        var route = routes.get(drone.getUUID());
        if (route != null) return route.step(drone, level, goal);
        if (clearUntil > 0 && age <= clearUntil) return spread(drone, level, goal);
        if (age - clearUntil < guards.indexOf(drone.getUUID())) return Vec3.ZERO;
        var step = direct(drone, level, goal);
        if (step.lengthSqr() > 0) return step;
        // A floating ledge can block either the climb, the crossing or the
        // descent. Stop retrying the same flight path once terrain is in it.
        var delta = goal.subtract(drone.position());
        double climb = anchor.y + 2.3 - drone.getY();
        var vertical = new Vec3(0, delta.horizontalDistanceSqr() <= 1E-12 ? delta.y : climb, 0);
        var horizontal = new Vec3(delta.x, 0, delta.z);
        if (FollowFlight.terrainClear(drone, level, limited(vertical))
                && FollowFlight.terrainClear(drone, level, limited(horizontal))) return Vec3.ZERO;
        route = new FollowFlight.LocalRoute(anchor.y);
        routes.put(drone.getUUID(), route);
        return route.step(drone, level, goal);
    }

    private static Vec3 limited(Vec3 delta) {
        return delta.lengthSqr() <= 1.1025 ? delta : delta.normalize().scale(1.05);
    }

    private Vec3 direct(DroneEntity drone, ServerLevel level, Vec3 goal) {
        var delta = goal.subtract(drone.position());
        var id = drone.getUUID();
        if (age >= passUntil) passing = null;
        if (delta.horizontalDistanceSqr() <= 1E-12) {
            if (id.equals(passing)) passing = null;
            return advance(drone, level, delta);
        }
        if (delta.horizontalDistanceSqr() < 0.01) {
            var correction = advance(drone, level, new Vec3(delta.x, 0, delta.z));
            if (correction.lengthSqr() > 0) return correction;
        }
        double climb = anchor.y + (id.equals(passing) ? 3.4 : 2.3) - drone.getY();
        if (Math.abs(climb) > 1E-6) {
            var rising = advance(drone, level, new Vec3(0, climb, 0));
            if (rising.lengthSqr() > 0 || climb > 0 && drone.getY() < anchor.y + 2) return rising;
        }
        var step = advance(drone, level, new Vec3(delta.x, 0, delta.z));
        if (step.lengthSqr() > 0) return step;
        // A diagonal sweep can touch a neighboring lane. Slide along the
        // free axis, then let one blocked guard at a time pass overhead.
        step = advance(drone, level, new Vec3(delta.x, 0, 0));
        if (step.lengthSqr() == 0) step = advance(drone, level, new Vec3(0, 0, delta.z));
        if (step.lengthSqr() == 0 && passing == null && FollowFlight.clear(drone, level, new Vec3(0, 1.1, 0))) {
            passing = id;
            passUntil = age + 18;
        }
        return step;
    }

    // Separate stalled neighbors along their nearest clear axis, without
    // moving settled guards, clipping through the owner or teleporting.
    private Vec3 spread(DroneEntity drone, ServerLevel level, Vec3 goal) {
        var offset = drone.position().subtract(anchor);
        if (offset.horizontalDistanceSqr() >= 10) return Vec3.ZERO;
        var away = offset.horizontalDistanceSqr() < 0.01 ? goal.subtract(anchor) : offset;
        Direction out = Math.abs(away.x) > Math.abs(away.z)
                ? (away.x < 0 ? Direction.WEST : Direction.EAST) : (away.z < 0 ? Direction.NORTH : Direction.SOUTH);
        for (var side : new Direction[]{out, out.getClockWise(), out.getCounterClockWise(), Direction.UP}) {
            if (side.getAxis().isHorizontal() && offset.dot(side.getUnitVec3()) < -0.01) continue;
            var move = side.getUnitVec3().scale(0.7);
            if (FollowFlight.clear(drone, level, move)) return move;
        }
        return Vec3.ZERO;
    }

    private static Vec3 advance(DroneEntity drone, ServerLevel level, Vec3 delta) {
        if (delta.lengthSqr() < 1E-12) return Vec3.ZERO;
        double speed = Math.min(1.05, 0.42 + delta.length() * 0.35);
        var step = delta.length() <= speed ? delta : delta.normalize().scale(speed);
        return FollowFlight.clear(drone, level, step) ? step : Vec3.ZERO;
    }

    void update(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        if (ACTIVE.get(owner) != this || drone.getHealth() < drone.getMaxHealth() * 0.5) {
            drone.cancelOrder();
            return;
        }
        var offset = order.goal.subtract(anchor);
        drone.facePassage(offset.horizontalDistanceSqr() == 0 ? Direction.UP
                : Direction.getApproximateNearest(new Vec3(offset.x, 0, offset.z)));
    }
}
