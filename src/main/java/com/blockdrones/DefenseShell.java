package com.blockdrones;

import java.util.ArrayList;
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
    private int age;
    private UUID passing;
    private int passUntil;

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
        for (var goal : goals) {
            if (members.isEmpty()) break;
            var drone = members.stream().min(Comparator.comparingDouble(d -> d.position().distanceToSqr(goal))).orElseThrow();
            members.remove(drone);
            var task = new Maneuver(SquadAction.SHEL, goal);
            task.shell = shell;
            SquadOrder.temporary(drone, task, goal);
            shell.guards.add(drone.getUUID());
        }
        if (shell.guards.isEmpty()) return "Need healthy followers and clear space";
        // Assign first so diagonal formations can vacate one another's cells.
        // Snap only along a clear, loaded route. Keep local steering for detours.
        for (var id : shell.guards) {
            if (owner.level().getEntity(id) instanceof DroneEntity drone) shell.deploy(drone, owner.level());
        }
        ACTIVE.put(owner, shell);
        return "Shell  " + shell.guards.size() + " / 17  -  Use a guard to release";
    }

    private void deploy(DroneEntity drone, ServerLevel level) {
        var goal = drone.order.goal;
        var start = drone.position();
        var high = new Vec3(start.x, anchor.y + 2.3, start.z);
        var over = new Vec3(goal.x, high.y, goal.z);
        if (!clear(level, drone, start, high) || !clear(level, drone, high, over)
                || !clear(level, drone, over, goal)) return;
        var box = drone.getBoundingBox().move(goal.subtract(start)).deflate(1E-6);
        if (!level.getEntities(drone, box, e -> e.isAlive() && !e.isSpectator()
                && (e instanceof LivingEntity || e.canBeCollidedWith(drone))).isEmpty()) return;
        var power = drone.power();
        int ticks = (int) Math.ceil((start.distanceTo(high) + high.distanceTo(over)
                + over.distanceTo(goal)) / DronePower.Drive.FAST.step);
        if (power.estimate(level, drone.blockPosition()).hoverTicks(power.remaining()) <= 2L * ticks) return;
        for (int i = 0; i < ticks; i++) {
            if (power.payForTick(level, drone.blockPosition(), true) == DronePower.Drive.OFF) return;
        }
        drone.setDeltaMovement(Vec3.ZERO);
        drone.snapTo(goal, drone.getYRot(), drone.getXRot());
    }

    private static boolean clear(ServerLevel level, DroneEntity drone, Vec3 from, Vec3 to) {
        if (!new LaserRay(from, to).loaded(level, 1)) return false;
        var path = to.subtract(from);
        int steps = Math.max(1, (int) Math.ceil(path.length()));
        var step = path.scale(1.0 / steps);
        var box = drone.getBoundingBox().move(from.subtract(drone.position())).expandTowards(step).deflate(1E-6);
        for (int i = 0; i < steps; i++, box = box.move(step)) {
            if (!level.noBlockCollision(drone, box) || level.containsAnyLiquid(box)) return false;
        }
        return true;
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
                if (owner.level().getEntity(id) instanceof DroneEntity drone && shell.contains(drone)) drone.cancelOrder();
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

    Vec3 step(DroneEntity drone, ServerLevel level, Vec3 goal) {
        // Stagger approaches. Fly above the waiting formation, align exactly over
        // the assigned cell and descend without cutting across the adjacent column.
        if (age < guards.indexOf(drone.getUUID()) * 4) return Vec3.ZERO;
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
        if (Math.abs(climb) > 1E-6) return advance(drone, level, new Vec3(0, climb, 0));
        var step = advance(drone, level, new Vec3(delta.x, 0, delta.z));
        if (step.lengthSqr() > 0) return step;
        // A diagonal sweep can touch a neighboring lane. Slide along the
        // free axis, then let one blocked guard at a time pass overhead.
        step = advance(drone, level, new Vec3(delta.x, 0, 0));
        if (step.lengthSqr() == 0) step = advance(drone, level, new Vec3(0, 0, delta.z));
        if (step.lengthSqr() == 0 && passing == null && FollowFlight.clear(drone, level, new Vec3(0, 1.1, 0))) {
            passing = id;
            passUntil = age + 48;
        }
        return step;
    }

    private static Vec3 advance(DroneEntity drone, ServerLevel level, Vec3 delta) {
        if (delta.lengthSqr() < 1E-12) return Vec3.ZERO;
        double speed = DronePower.Drive.FAST.step;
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
