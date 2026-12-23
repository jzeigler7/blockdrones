package com.blockdrones;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import org.jspecify.annotations.Nullable;

/** Short-lived map of flight cells actually seen during this escape. */
final class EscapeFlight {
    private static final int MEMORY = 160;
    // Accept a small recoil offset between open-air legs. Exact grid alignment
    // still matters before entering a shaft or firing down a one-block bore.
    private static final double OPEN_TOLERANCE_SQR = 0.15 * 0.15;
    private static final int CLIMB = 5;
    private static final int CLEARANCE = 14;
    private static final Direction[] DIRECTIONS = Direction.values();
    private final Set<BlockPos> open = new HashSet<>();
    private final Set<BlockPos> visited = new HashSet<>();
    private final Set<BlockPos> rejected = new HashSet<>();
    private List<Vec3> threats = List.of();
    private @Nullable Vec3 watchPoint;
    private boolean align;
    private boolean climb;
    private int ticks;
    private int stalled;
    private @Nullable BlockPos waypoint;
    private @Nullable BlockPos cutting;
    private @Nullable ItemEntity firstDrop;
    private @Nullable TunnelSeal seal;
    private boolean sealing;
    private boolean cutEntrance;
    private boolean turning;
    private boolean boring;
    private double boreSpeed = Double.POSITIVE_INFINITY;
    private double lastDistance = Double.POSITIVE_INFINITY;

    private static boolean melee(LivingEntity entity) {
        var type = entity.getType();
        // A newly spawned walker may not yet have run a ground collision tick.
        // Classify by attack and movement capability, including walkers mid-jump.
        return !entity.isNoGravity() && !entity.isInWater() && !entity.isPassenger()
                && !(entity instanceof RangedAttackMob)
                && (entity instanceof Zombie || type == EntityTypes.VINDICATOR || type == EntityTypes.PIGLIN_BRUTE
                || type == EntityTypes.SILVERFISH || type == EntityTypes.ENDERMITE);
    }

    void observe(DroneEntity drone, List<LivingEntity> visible) {
        if (visible.isEmpty()) return;
        // Only refresh the aim from a real sighting, including around corners.
        watchPoint = visible.stream().min(Comparator.comparingDouble(e -> drone.distanceToSqr(e)))
                .orElseThrow().getBoundingBox().getCenter();
        boolean grounded = visible.stream().allMatch(EscapeFlight::melee);
        if (!threats.isEmpty() && !climb && grounded) return; // Remember a ranged threat beyond a corner.
        climb = grounded;
        threats = visible.stream().map(LivingEntity::position).toList();
    }

    private double clearance(Vec3 position) {
        double closest = Double.POSITIVE_INFINITY;
        for (var enemy : threats) {
            closest = Math.min(closest, climb ? position.y - enemy.y : position.distanceTo(enemy));
        }
        return closest;
    }

    boolean safe(DroneEntity drone) {
        return clearance(drone.position()) >= (climb ? CLIMB : CLEARANCE) - 0.01;
    }

    Vec3 thrust(DroneEntity drone, double speed) {
        if (waypoint == null) return Vec3.ZERO;
        Vec3 delta = Vec3.atBottomCenterOf(waypoint).subtract(drone.position());
        if (delta.lengthSqr() > 4 || !new LaserRay(drone.position(), drone.position().add(delta))
                .loaded((ServerLevel) drone.level(), 1)) return Vec3.ZERO;
        if (align && !sealing) {
            var axis = Direction.getApproximateNearest(delta.x, delta.y, delta.z);
            // After sealing, a backwards-facing cube still clears the same bore.
            if (!boring && cutting == null && drone.getLookAngle().dot(axis.getUnitVec3()) < -0.99) {
                axis = axis.getOpposite();
            }
            turning = !drone.facePassage(axis);
            if (turning) return Vec3.ZERO;
        } else if (!sealing && watchPoint != null && drone.emitter.aim == 0) {
            // Track independently of thrust, even while still turning to face the enemy.
            drone.turn(watchPoint.subtract(drone.lensPivot()), 1);
        }
        if (boring) {
            // Reserve a little air ahead until the next legal shot. Keep the
            // previous tool's cadence across grid boundaries in a straight bore.
            speed = Math.min(speed, boreSpeed);
            if (cutting != null && drone.emitter.green > 0) {
                speed = Math.min(speed, delta.length() / (drone.emitter.green + 2));
            }
        }
        return delta.length() <= speed ? delta : delta.normalize().scale(speed);
    }

    void observeDrops(BlockDropsEvent event) {
        if (!cutEntrance && event.getPos().equals(cutting)) {
            firstDrop = event.getDrops().stream().limit(16)
                    .filter(drop -> TunnelSeal.buildingBlock(drop.getItem())).findFirst().orElse(null);
        }
    }

    private LaserEmitter.Result cut(DroneEntity drone, ServerPlayer owner, BlockPos pos) {
        firstDrop = null;
        var result = drone.emitter.cut(drone, owner, pos);
        if (result == LaserEmitter.Result.HARVESTED && !cutEntrance) {
            cutEntrance = true;
            seal = new TunnelSeal(drone, pos, firstDrop);
        }
        firstDrop = null;
        return result;
    }

    boolean needsEye() {
        return align || cutting != null || sealing;
    }

    boolean tick(DroneEntity drone, @Nullable ServerPlayer owner) {
        if (++ticks > 240) return false;
        // On a long bore, turn back at a cell boundary before the entrance
        // leaves red range. Don't run a forward cut during that turn.
        if (seal != null && waypoint == null && sealing && seal.passed(drone)) {
            if (!seal.aim(drone, owner)) seal = null;
            return true;
        }
        boolean moving = !safe(drone) && advance(drone, owner);
        if (!moving) waypoint = null;
        sealing = false;
        if (seal != null) {
            seal.observePassage(drone);
            // Finish the forward cuts first. Fly backwards during the turn to
            // seal the opening, even if the last few degrees happen at safety.
            if (boring && seal.nearLimit(drone)) {
                waypoint = null;
                cutting = null;
                boring = false;
            }
            if ((!moving || (!boring && cutting == null)) && seal.passed(drone)) {
                sealing = true;
                if (!seal.aim(drone, owner)) seal = null;
            }
        }
        return moving || sealing;
    }

    private boolean advance(DroneEntity drone, @Nullable ServerPlayer owner) {
        if (waypoint != null) {
            double distance = drone.position().distanceToSqr(Vec3.atBottomCenterOf(waypoint));
            if (distance > (align ? 1E-6 : OPEN_TOLERANCE_SQR)) {
                if (boring && !turning && cutting != null && drone.emitter.green == 0) {
                    if (owner != null && owner.level() == drone.level()) {
                        var result = cut(drone, owner, cutting);
                        if (result == LaserEmitter.Result.HARVESTED) {
                            boreSpeed = 1.0 / drone.emitter.green;
                        } else if (result != LaserEmitter.Result.AIMING) rejected.add(cutting);
                        if (result != LaserEmitter.Result.AIMING) cutting = null;
                    } else cutting = null;
                }
                if (distance < lastDistance - 1E-9) stalled = 0;
                lastDistance = distance;
                if (turning || ++stalled < 10) return true;
                rejected.add(waypoint);
                open.remove(waypoint);
            }
            waypoint = null;
            if (boring) cutting = null;
            lastDistance = Double.POSITIVE_INFINITY;
            stalled = 0;
        }
        if (cutting != null) {
            if (owner != null && owner.level() == drone.level()) {
                if (drone.emitter.green > 0) return true;
                var result = cut(drone, owner, cutting);
                if (result == LaserEmitter.Result.AIMING) return true;
                if (result != LaserEmitter.Result.HARVESTED) rejected.add(cutting);
            }
            cutting = null;
        }
        boring = false;
        plan(drone, owner != null && owner.level() == drone.level());
        turning = false;
        if (waypoint != null) {
            Vec3 travel = Vec3.atBottomCenterOf(waypoint).subtract(drone.position());
            align = boring || !drone.hasTurningRoom(drone.getBoundingBox().expandTowards(travel));
            if (align) {
                var here = BlockPos.containing(drone.position().add(0, 0.5, 0));
                if (drone.position().distanceToSqr(Vec3.atBottomCenterOf(here)) > 1E-6 && !rejected.contains(here)) {
                    waypoint = here;
                    cutting = null;
                    boring = false;
                }
            }
        }
        if (!boring) boreSpeed = Double.POSITIVE_INFINITY;
        return waypoint != null || cutting != null;
    }

    private void plan(DroneEntity drone, boolean canCut) {
        var level = (ServerLevel) drone.level();
        BlockPos here = BlockPos.containing(drone.position().add(0, 0.5, 0));
        // An unbraced drone can begin between grid cells after recoil.
        if (drone.position().distanceToSqr(Vec3.atBottomCenterOf(here)) > OPEN_TOLERANCE_SQR
                && !rejected.contains(here) && level.isEmptyBlock(here)) {
            waypoint = here;
            return;
        }
        if (open.size() >= MEMORY) open.clear();
        open.add(here);
        visited.add(here);
        double current = clearance(Vec3.atBottomCenterOf(here));
        double bestCut = current;
        BlockPos wall = null;
        Direction back = null;
        // Observe only the first obstacle along each sight line. Never query cells behind it.
        for (var direction : DIRECTIONS) {
            for (int distance = 1; distance <= 5; distance++) {
                var pos = here.relative(direction, distance);
                if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)) break;
                var ray = new LaserRay(drone.lensPivot(), Vec3.atCenterOf(pos));
                if (!ray.loaded(level, 1)) break;
                var hit = ray.trace(level, drone);
                if (hit == null || hit.getType() != HitResult.Type.MISS || !level.isEmptyBlock(pos)) {
                    open.remove(pos);
                    if (canCut && hit instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK
                            && block.getBlockPos().equals(pos) && !rejected.contains(pos)) {
                        var state = level.getBlockState(pos);
                        double score = clearance(Vec3.atBottomCenterOf(pos));
                        if (score > bestCut && !state.hasBlockEntity() && state.getFluidState().isEmpty()
                                && !state.is(Blockdrones.TRIPOD.get()) && state.getDestroySpeed(level, pos) >= 0) {
                            wall = pos;
                            bestCut = score;
                            back = LaserRay.touching(drone, pos) ? direction.getOpposite() : null;
                        }
                    }
                    break;
                }
                if (!rejected.contains(pos)) open.add(pos);
            }
        }
        // Breadth-first routes through the observed cells can turn corners and backtrack.
        var frontier = new ArrayDeque<BlockPos>();
        var parent = new HashMap<BlockPos, BlockPos>();
        frontier.add(here);
        parent.put(here, here);
        double best = Double.NEGATIVE_INFINITY;
        BlockPos goal = here;
        while (!frontier.isEmpty() && parent.size() < MEMORY) {
            var from = frontier.removeFirst();
            for (var direction : DIRECTIONS) {
                var next = from.relative(direction);
                if (!open.contains(next) || parent.putIfAbsent(next, from) != null) continue;
                frontier.addLast(next);
                if (visited.contains(next)) continue;
                double score = clearance(Vec3.atBottomCenterOf(next));
                if (score > best) {
                    best = score;
                    goal = next;
                }
            }
        }
        if (wall != null && bestCut > best && best < current + 2) {
            if (back == null) {
                cutting = wall;
                var toward = Direction.getApproximateNearest(Vec3.atLowerCornerOf(wall.subtract(here)));
                var next = here.relative(toward);
                if (open.contains(next) && !next.equals(wall)) {
                    waypoint = next;
                    boring = true;
                }
                return;
            }
            // Step back to maintain the air gap required by the harvesting laser.
            var retreat = here.relative(back);
            if (open.contains(retreat)) {
                waypoint = retreat;
                cutting = wall;
                return;
            }
        }
        if (goal.equals(here)) return;
        while (!parent.get(goal).equals(here)) goal = parent.get(goal);
        waypoint = goal;
    }
}
