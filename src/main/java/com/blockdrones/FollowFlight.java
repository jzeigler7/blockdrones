package com.blockdrones;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Use local steering in open air. Explore one neighboring flight cell at a time when blocked. */
final class FollowFlight {
    private static final double SPEED = DronePower.Drive.FAST.step;
    private @Nullable Detour detour;
    private @Nullable Vec3 joining;
    private int retry;

    void joinFromFront(Vec3 forward) {
        joining = forward;
    }

    void reset() {
        detour = null;
        retry = 0;
        joining = null;
    }

    Vec3 step(DroneEntity drone, ServerLevel level, FollowSquads.Slot slot, ServerPlayer owner) {
        if (slot.goal == null) return Vec3.ZERO;
        if (slot.ticket != null) {
            joining = null;
            var entry = slot.ticket.approach(drone, slot);
            if (entry != null) return navigate(drone, level, entry, true);
            detour = null;
            retry = 0;
            var move = slot.ticket.step(drone, slot, owner);
            if (move != null) return move;
            slot.ticket = null;
        }
        if (joining == null && slot.visible && slot.exit == null && drone.distanceToSqr(owner) < 20) {
            var escape = clearPath(drone, level, owner, slot);
            if (escape != null) {
                detour = null;
                return escape;
            }
        }
        if (joining != null) {
            var waypoint = slot.visible ? passOwner(drone, level, slot.lastEye, joining, slot.goal) : null;
            if (waypoint != null) return navigate(drone, level, waypoint, true);
            joining = null;
        }
        boolean assigned = slot.visible || slot.exit != null;
        return navigate(drone, level, assigned ? slot.goal : slot.lastEye, assigned);
    }

    // Recheck the walking corridor after every turn, including strafing and backing up.
    private static @Nullable Vec3 clearPath(DroneEntity drone, ServerLevel level, ServerPlayer owner, FollowSquads.Slot slot) {
        var motion = owner.getLastClientMoveIntent();
        if (motion.lengthSqr() < 0.001) motion = owner.getKnownMovement().with(Direction.Axis.Y, 0);
        if (motion.lengthSqr() < 0.001) return null;
        var along = motion.normalize();
        var side = new Vec3(along.z, 0, -along.x);
        var offset = drone.position().subtract(owner.position());
        double ahead = offset.dot(along);
        double across = offset.dot(side);
        if (ahead < -0.8 || ahead > 3.8 || Math.abs(across) > 1.22 || offset.y < -1 || offset.y > 3) return null;
        var up = new Vec3(0, Math.clamp(2.45 - offset.y, 0, SPEED), 0);
        if (up.y > 1E-5 && clear(drone, level, up)) {
            if (ahead > 0 && ahead < 1.8 && offset.y < 1.9) {
                var diagonal = along.scale(0.28).add(0, 0.21, 0);
                if (clear(drone, level, diagonal)) return diagonal;
            }
            return up;
        }
        if (offset.y >= 2.4 && slot.goal.subtract(owner.position()).dot(along) < -1) {
            var back = along.scale(-SPEED);
            if (clear(drone, level, back)) return back;
        }
        var out = side.scale(across < 0 ? -SPEED : SPEED);
        if (clear(drone, level, out)) return out;
        if (Math.abs(across) < 0.5 && clear(drone, level, out.reverse())) return out.reverse();
        var away = along.scale(ahead < 0 ? -SPEED : SPEED);
        return clear(drone, level, away) ? away : null;
    }

    // Get clear of the owner's view before closing the distance. Keep the original heading
    // while the player sweeps the crosshair over the other drones.
    private static @Nullable Vec3 passOwner(DroneEntity drone, ServerLevel level, Vec3 eye, Vec3 forward, Vec3 goal) {
        var offset = drone.position().subtract(eye);
        double ahead = offset.dot(forward);
        if (ahead <= -1.15) return null;
        // Stay in the approach lane until close enough to choose a way past the owner.
        if (ahead > 10) return drone.position().subtract(forward.scale(ahead - 6));
        var side = new Vec3(forward.z, 0, -forward.x);
        double lateral = offset.dot(side);
        var up = new Vec3(0, Math.max(0, 1.55 - offset.y), 0);
        boolean crossing = lateral * goal.subtract(eye).dot(side) < -1;
        if ((Math.abs(lateral) < 1.25 || crossing) && up.y < 4 && clear(drone, level, up)) {
            if (up.y > 1E-5) return clearLane(drone, level, forward, offset, up);
        } else if (Math.abs(lateral) < 1.55) {
            var shift = side.scale((lateral < 0 ? -1.6 : 1.6) - lateral);
            if (clear(drone, level, shift)) return clearLane(drone, level, forward, offset, shift);
            var other = side.scale((lateral < 0 ? 1.6 : -1.6) - lateral);
            if (clear(drone, level, other)) return clearLane(drone, level, forward, offset, other);
            // In a one-wide passage back away until there is room to pass.
            if (ahead >= 0 && ahead < 1.5 && offset.y < 1 && clear(drone, level, forward.scale(SPEED))) {
                return drone.position().add(forward);
            }
            return null;
        }
        return drone.position().subtract(forward.scale(ahead + 1.25));
    }

    // A stationary sidestep can still stop a walking owner for several ticks.
    // Move away at walking speed while using the rest of the thrust to clear the lane.
    private static Vec3 clearLane(DroneEntity drone, ServerLevel level, Vec3 forward, Vec3 offset, Vec3 escape) {
        double ahead = offset.dot(forward);
        if (ahead >= 0 && ahead < 2 && offset.y < 1.1) {
            var diagonal = forward.scale(0.75).add(escape.normalize().scale(0.66)).normalize();
            if (clear(drone, level, diagonal.scale(SPEED))) return drone.position().add(diagonal);
        }
        return drone.position().add(escape);
    }

    Vec3 navigate(DroneEntity drone, ServerLevel level, Vec3 goal, boolean knownGoal) {
        var delta = goal.subtract(drone.position());
        double distance = delta.length();
        if (knownGoal && distance < 1E-5) {
            detour = null;
            return Vec3.ZERO;
        }
        double speed = distance > 0.6 ? SPEED : DronePower.Drive.NORMAL.step;
        var direct = distance <= speed ? delta : delta.scale(speed / distance);
        if (retry > 0) retry--;
        if (detour == null) {
            if (knownGoal || distance > 0.5) {
                if (clear(drone, level, direct)) return direct;
                if (terrainClear(drone, level, direct)) return avoidEntity(drone, level, delta, direct, speed);
                // A wall occupying the slot itself is not a reason to leave the formation.
                if (knownGoal && distance <= 1.01) return Vec3.ZERO;
            }
            if (retry > 0) return Vec3.ZERO;
            detour = new Detour();
        }

        var move = detour.advance(drone, level, goal, knownGoal);
        if (move != null) return move;
        boolean exhausted = detour.exhausted;
        detour = null;
        if (exhausted) {
            retry = 20;
            return Vec3.ZERO;
        }
        return clear(drone, level, direct) ? direct : avoidEntity(drone, level, delta, direct, speed);
    }

    /** Paid one-cell steps around a blocked shell lane. Only probe the
     * immediate neighbors of the current position. Never plan through an
     * unseen obstacle, a guard or a player. Recheck dynamic occupancy. */
    static final class LocalRoute {
        private final double floor;
        private final Set<BlockPos> visited = new HashSet<>();
        private final ArrayDeque<Vec3> trail = new ArrayDeque<>();
        private Vec3 lastGoal, waypoint;

        LocalRoute(double floor) {
            this.floor = floor;
        }

        Vec3 step(DroneEntity drone, ServerLevel level, Vec3 goal) {
            var here = drone.position();
            if (!goal.equals(lastGoal) || visited.size() >= 64) {
                visited.clear();
                trail.clear();
                lastGoal = goal;
                waypoint = null;
            }
            if (waypoint != null) {
                var leg = waypoint.subtract(here);
                if (leg.lengthSqr() > 1E-8 && leg.lengthSqr() <= 1.00001 && clear(drone, level, leg)) return leg;
                waypoint = null;
            }
            var delta = goal.subtract(here);
            if (delta.lengthSqr() <= 1.0 && clear(drone, level, delta)) return delta;
            var cell = index(here, goal);
            visited.add(cell);
            double best = Double.POSITIVE_INFINITY;
            Vec3 advance = null;
            for (var side : Detour.DIRECTIONS) {
                var axis = side.getUnitVec3();
                double along = delta.dot(axis);
                // Land exactly on the goal plane on each axis, even for a
                // player standing off-grid. Preserve clearance on the last step.
                var move = axis.scale(along > 1E-6 ? Math.min(1, along) : 1);
                var next = here.add(move);
                if (next.y < Math.min(here.y, floor) - 1E-6 || !level.isInWorldBounds(BlockPos.containing(next))
                        || !level.getWorldBorder().isWithinBounds(BlockPos.containing(next))
                        || visited.contains(index(next, goal)) || !clear(drone, level, move)) continue;
                var remaining = goal.subtract(next);
                double score = remaining.length();
                if (remaining.horizontalDistanceSqr() > 1 && next.y < floor + 2) score += 1.5;
                if (score < best) {
                    best = score;
                    advance = move;
                }
            }
            if (advance != null) {
                trail.push(here);
                waypoint = here.add(advance);
                return advance;
            }
            // Backtrack only over a real, still open leg. If a teammate has
            // filled it, restart at this junction after it moves on.
            if (!trail.isEmpty()) {
                var back = trail.pop().subtract(here);
                if (back.lengthSqr() <= 1.00001 && clear(drone, level, back)) {
                    waypoint = here.add(back);
                    return back;
                }
            }
            visited.clear();
            trail.clear();
            return Vec3.ZERO;
        }

        private static BlockPos index(Vec3 pos, Vec3 goal) {
            var v = pos.subtract(goal);
            return BlockPos.containing(Math.rint(v.x * 1000), Math.rint(v.y * 1000), Math.rint(v.z * 1000));
        }
    }

    private static final class Detour {
        private static final Direction[] DIRECTIONS = Direction.values();
        private final Set<BlockPos> visited = new HashSet<>();
        private final ArrayDeque<BlockPos> trail = new ArrayDeque<>();
        private @Nullable BlockPos waypoint;
        private @Nullable Direction heading;
        private int ticks;
        private int waits;
        private boolean exhausted;

        // Unlike a world scan, this search physically flies to each junction before inspecting exits.
        private @Nullable Vec3 advance(DroneEntity drone, ServerLevel level, Vec3 goal, boolean visible) {
            if (++ticks > 160 || visited.size() >= 48) {
                exhausted = true;
                return null;
            }
            var here = BlockPos.containing(drone.getBoundingBox().getCenter());
            if (waypoint == null) waypoint = here;
            if (drone.position().closerThan(Vec3.atBottomCenterOf(waypoint), 0.001)) {
                var ray = new LaserRay(drone.lensPivot(), goal.add(0, DroneEntity.LENS_HEIGHT, 0));
                if (visible && !visited.isEmpty() && ray.loaded(level, 1)
                        && level.clip(new ClipContext(ray.start(), ray.end(), ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.ANY, drone)).getType() == HitResult.Type.MISS
                        && terrainClear(drone, level, goal.subtract(drone.position()).normalize().scale(SPEED))) {
                    return null;
                }
                visited.add(here);
                waypoint = choose(drone, level, here, goal);
                if (waypoint == null) {
                    exhausted = true;
                    return null;
                }
            }
            var delta = Vec3.atBottomCenterOf(waypoint).subtract(drone.position());
            if (delta.lengthSqr() > 1.01 || !terrainClear(drone, level, delta)) {
                // A new obstruction or knockback invalidates the leg. Recenter before choosing again.
                waypoint = null;
                return Vec3.ZERO;
            }
            var step = delta.length() <= SPEED ? delta : delta.normalize().scale(SPEED);
            if (!clear(drone, level, step)) {
                if (++waits >= 5) {
                    waypoint = null;
                    waits = 0;
                }
                return Vec3.ZERO;
            }
            waits = 0;
            return step;
        }

        private @Nullable BlockPos choose(DroneEntity drone, ServerLevel level, BlockPos here, Vec3 goal) {
            double best = Double.POSITIVE_INFINITY;
            Direction next = null;
            for (var direction : DIRECTIONS) {
                var pos = here.relative(direction);
                if (visited.contains(pos) || !level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)
                        || !clear(drone, level, direction.getUnitVec3())) continue;
                var offset = Vec3.atBottomCenterOf(pos).subtract(goal);
                double score = offset.length();
                // Keep tracing the face of a wall until the way toward the target opens.
                if (heading == direction) score -= 0.46;
                if (direction.getAxis().isVertical()) score += 0.18;
                if (score < best) {
                    best = score;
                    next = direction;
                }
            }
            heading = next;
            if (next == null) return trail.pollLast();
            trail.addLast(here);
            return here.relative(next);
        }
    }

    private static Vec3 avoidEntity(DroneEntity drone, ServerLevel level, Vec3 delta, Vec3 direct, double speed) {
        // Slide over the player and crossing squadmates before descending to the slot.
        var flat = direct.with(Direction.Axis.Y, 0);
        if (flat.lengthSqr() > 1E-6 && direct.y != 0 && clear(drone, level, flat)) return flat;
        if (delta.horizontalDistance() < 0.5 && Math.abs(direct.y) > 0.001) {
            var vertical = new Vec3(0, direct.y, 0);
            if (clear(drone, level, vertical)) return vertical;
        }
        if (Math.abs(flat.x) > 0.03 && Math.abs(flat.z) > 0.03) {
            var x = new Vec3(flat.x, 0, 0);
            var z = new Vec3(0, 0, flat.z);
            if (clear(drone, level, x)) return x;
            if (clear(drone, level, z)) return z;
        }
        if (delta.y > -2.0 && delta.horizontalDistance() > 0.5) {
            // Break a head-on tie. Only one of two approaching drones should climb.
            var ahead = drone.getBoundingBox().expandTowards(direct).deflate(1E-6);
            for (var other : level.getEntitiesOfClass(DroneEntity.class, ahead)) {
                if (other == drone || !other.following() || !drone.sameOwner(other)
                        || other.getDroneNumber() > drone.getDroneNumber() || other.getY() < drone.getY() - 0.01) continue;
                if (other.getDeltaMovement().lengthSqr() > 0 || !other.position().equals(other.oldPosition())) return Vec3.ZERO;
            }
            var up = new Vec3(0, speed, 0);
            if (clear(drone, level, up)) return up;
        }
        return Vec3.ZERO;
    }

    static boolean clear(DroneEntity drone, ServerLevel level, Vec3 step) {
        var swept = drone.getBoundingBox().expandTowards(step).deflate(1E-6);
        return new LaserRay(drone.position(), drone.position().add(step)).loaded(level, 1)
                && level.noCollision(drone, swept) && !level.containsAnyLiquid(swept);
    }

    static boolean terrainClear(DroneEntity drone, ServerLevel level, Vec3 step) {
        var swept = drone.getBoundingBox().expandTowards(step).deflate(1E-6);
        return new LaserRay(drone.position(), drone.position().add(step)).loaded(level, 1)
                && level.noBlockCollision(drone, swept) && !level.containsAnyLiquid(swept);
    }
}
