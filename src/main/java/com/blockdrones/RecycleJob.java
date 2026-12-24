package com.blockdrones;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.blockdrones.DroneModule.Family;
import com.blockdrones.WallHistory.Cell;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** A wall has one reservation and pickup list. Each member aims and pays independently. */
final class RecycleJob {
    private static final int MAX_WORKERS = 8;
    private static final int REINFORCED_LIMIT = 16;
    private final UUID id = UUID.randomUUID();
    private final List<Cell> claimed;
    private final List<Cell> pending;
    private final Direction face;
    private final boolean recorded;
    private final DropSweep drops = new DropSweep();
    private final Map<UUID, Worker> workers = new LinkedHashMap<>();
    private final List<DropSweep> collectors = new ArrayList<>();
    private final Map<BlockPos, Integer> columns = new HashMap<>();
    private final boolean large;
    private int removed;
    private boolean collecting;

    private final class Worker {
        final DropSweep pickup = new DropSweep(drops);
        final Set<Cell> blocked = new HashSet<>();
        Cell target;
        BlockPos column;
        int attempts, flank, sweeping, quiet;
        double distance;
        boolean waiting, contributed;
    }

    private RecycleJob(List<Cell> cells, Direction face, boolean recorded) {
        claimed = cells;
        pending = new ArrayList<>(cells);
        this.face = face;
        this.recorded = recorded;
        large = cells.size() > 24;
        for (var cell : cells) columns.merge(cell.pos().atY(0), 1, Integer::sum);
    }

    private static boolean capable(DroneEntity drone, BlockState state) {
        return !state.requiresCorrectToolForDrops()
                || DirectiveEquipment.available(drone, Family.EXTRACTION, stack -> usable(stack, state));
    }

    static String assign(ServerPlayer owner, HitResult hit) {
        if (!(hit instanceof BlockHitResult block) || !owner.mayBuild()) return "Aim at a wall";
        var level = owner.level();
        var squad = FollowSquads.get(level);
        // A partly dismantled legacy panel may no longer be rectangular.
        // Join its existing reservation before attempting recognition again.
        var claim = SquadOrder.claimant(level, block.getBlockPos());
        if (claim != null) {
            for (var member : squad.members(owner, true)) {
                if (member.order == null || member.order.action == null) continue;
                var job = member.order.action.recycling;
                if (job != null && job.id.equals(claim)) return job.reinforce(owner, block);
            }
            return "Wall already assigned";
        }
        var history = WallHistory.get(level);
        var cells = history.identify(owner, block);
        if (cells.isEmpty()) return "No recognizable wall here";
        if (cells.stream().anyMatch(c -> SquadOrder.claimed(level, c.pos()))) return "Wall already assigned";
        var materials = cells.stream().map(Cell::state).distinct().toList();
        var members = squad.available(owner);
        // A wall can still have builders waiting for a clear shot. Make
        // those same drones eligible without interrupting other projects.
        var builders = squad.members(owner, true).stream().filter(d -> d.order != null && d.order.action != null
                && d.order.action.wall != null && d.order.action.wall.building(cells.getFirst().wall())).toList();
        members.addAll(builders);
        members.removeIf(d -> d.power().estimate(level, d.blockPosition()).freeSlots() == 0
                || materials.stream().noneMatch(state -> capable(d, state)));
        members.sort(Comparator.comparingDouble(d -> d.distanceToSqr(block.getLocation())));
        // Include a qualified cutter for every material before filling the
        // remaining lanes with nearby helpers. Iron can still cut cobble.
        var crew = new ArrayList<DroneEntity>();
        for (var state : materials) {
            if (crew.stream().anyMatch(d -> capable(d, state))) continue;
            var cutter = members.stream().filter(d -> capable(d, state)).findFirst().orElse(null);
            if (cutter == null || crew.size() == MAX_WORKERS) return "Need free cargo and a suitable Extraction module";
            crew.add(cutter);
        }
        long columns = cells.stream().map(c -> c.pos().atY(0)).distinct().count();
        int lanes = (int) Math.min(MAX_WORKERS, Math.max(columns, Math.min(2, cells.size())));
        for (var drone : members) {
            if (crew.size() >= lanes) break;
            if (!crew.contains(drone)) crew.add(drone);
        }
        var face = block.getDirection().getAxis().isHorizontal() ? block.getDirection() : owner.getDirection().getOpposite();
        var job = new RecycleJob(cells, face, history.matches(cells.getFirst(), true));
        builders.forEach(DroneEntity::cancelOrder);
        for (var cell : cells) SquadOrder.claim(level, job.id, cell.pos());
        crew.forEach(job::enlist);
        return "Recycle " + cells.size() + " blocks with " + crew.size() + " drones";
    }

    private void enlist(DroneEntity drone) {
        var action = new Maneuver(SquadAction.RCLW, drone.position());
        action.recycling = this;
        var worker = new Worker();
        workers.put(drone.getUUID(), worker);
        collectors.add(worker.pickup);
        SquadOrder.temporary(drone, action, drone.position());
    }

    private String reinforce(ServerPlayer owner, BlockHitResult hit) {
        if (workers.size() >= REINFORCED_LIMIT || pending.isEmpty()
                || workers.size() >= claimed.size() - removed) return "All cuts covered";
        var materials = pending.stream().map(Cell::state).distinct().toList();
        var drone = FollowSquads.get(owner.level()).available(owner).stream()
                .filter(d -> d.power().estimate(owner.level(), d.blockPosition()).freeSlots() > 0
                        && materials.stream().anyMatch(state -> capable(d, state)))
                .min(Comparator.comparingDouble(d -> d.distanceToSqr(hit.getLocation()))).orElse(null);
        if (drone == null) return "No available recycler with cargo space and the right tool";
        enlist(drone);
        // The front lanes are already occupied. Reserve a cut immediately
        // and bring the reinforcement in from its nearest outside shoulder.
        var worker = workers.get(drone.getUUID());
        worker.flank = drone.position().subtract(hit.getLocation()).dot(face.getClockWise().getUnitVec3()) < 0 ? -3 : 3;
        if (!collecting) worker.target = next(drone, worker);
        return "BD-" + drone.getDroneNumber() + " joined RCLW  " + workers.size() + " drones";
    }

    void release(DroneEntity drone) {
        var worker = workers.remove(drone.getUUID());
        if (worker == null) return;
        collectors.remove(worker.pickup);
        if (worker.target != null) requeue(worker.target);
        if (workers.isEmpty()) {
            for (var cell : claimed) SquadOrder.unclaim((ServerLevel) drone.level(), id, cell.pos());
        }
    }

    private static boolean usable(ItemStack stack, BlockState state) {
        var tool = LaserHarvest.tool(stack, Family.EXTRACTION, state);
        return tool != null && DroneModule.remaining(stack) >= tool.wear();
    }

    LaserHarvest tool(DroneEntity drone, BlockState state) {
        var worker = workers.get(drone.getUUID());
        if (worker == null || worker.target == null || worker.target.state() != state) return null;
        if (DirectiveEquipment.module(drone, Family.EXTRACTION, stack -> usable(stack, state))) {
            return LaserHarvest.tool(drone.emitter.modules.getItem(Family.EXTRACTION.ordinal()), Family.EXTRACTION, state);
        }
        return state.requiresCorrectToolForDrops() ? null : LaserHarvest.choose(drone.emitter, state);
    }

    void drops(BlockDropsEvent event) {
        if (event.getBreaker() instanceof DroneEntity drone && workers.get(drone.getUUID()) instanceof Worker worker
                && worker.target != null && worker.target.pos().equals(event.getPos())) drops.record(event);
    }

    private void advance(SquadOrder order, DroneEntity drone, Worker worker, boolean retry) {
        if (retry) {
            worker.blocked.add(worker.target);
            requeue(worker.target);
        }
        if (!retry) {
            var column = worker.target.pos().atY(0);
            columns.computeIfPresent(column, (key, count) -> count == 1 ? null : count - 1);
            if (large && !columns.containsKey(column)) worker.sweeping = 55;
        }
        worker.target = null;
        worker.attempts = 0;
        order.goal = drone.position();
    }

    private void requeue(Cell cell) {
        pending.add(cell);
        for (var worker : workers.values()) worker.waiting = false;
    }

    // Prefer exposed upper rows and short flight paths. Reserve only one cut
    // at a time so fast workers can take over for slower or interrupted ones.
    private Cell next(DroneEntity drone, Worker worker) {
        var tools = new HashMap<BlockState, Boolean>();
        Cell best = null;
        double score = Double.POSITIVE_INFINITY;
        // Keep the front clear by cutting whole vertical strips. Spread
        // new assignments laterally, then stay with that column as it falls.
        var penalties = new HashMap<BlockPos, Double>();
        if (large) {
            for (var other : workers.values()) {
                if (other == worker || other.column == null || !columns.containsKey(other.column)) continue;
                penalties.put(other.column, 10000.0);
                for (var side : Direction.Plane.HORIZONTAL) {
                    penalties.merge(other.column.relative(side), 32.0, Double::sum);
                    penalties.merge(other.column.relative(side, 2), 6.0, Double::sum);
                }
            }
        }
        for (var cell : pending) {
            if (worker.blocked.contains(cell) || !tools.computeIfAbsent(cell.state(), s -> capable(drone, s))) continue;
            var pos = cell.pos();
            double cost = drone.position().distanceTo(Vec3.atCenterOf(pos)) - pos.getY() * 4.0;
            if (large) {
                var column = pos.atY(0);
                cost += penalties.getOrDefault(column, 0.0);
                if (column.equals(worker.column)) cost -= 256;
            }
            if (cost < score) {
                best = cell;
                score = cost;
            }
        }
        if (best != null) {
            pending.remove(best);
            worker.column = best.pos().atY(0);
            worker.distance = Double.POSITIVE_INFINITY;
        }
        return best;
    }

    private void approach(SquadOrder order, DroneEntity drone, ServerLevel level, Worker worker) {
        // After a pickup break a worker may be touching the remaining
        // wall. Do not spend another 50 ticks hovering at a blocked angle.
        if (large && worker.attempts > 0) {
            double left = drone.position().distanceTo(order.goal);
            if (left < worker.distance - 0.15 && left > 0.1) {
                worker.distance = left;
                return;
            }
        }
        int retry = 25;
        if (++worker.attempts > retry * 4) {
            advance(order, drone, worker, true);
            return;
        }
        if (worker.attempts != 1 && worker.attempts % retry != 0) return;
        var side = switch (worker.attempts / retry) {
            case 0 -> face;
            case 1 -> face.getClockWise();
            case 2 -> face.getOpposite();
            default -> face.getCounterClockWise();
        };
        for (int distance = 3; distance <= 5; distance++) {
            var offset = worker.target.pos().relative(side, distance).above(2);
            if (!large && worker.flank != 0 && worker.attempts == 1) {
                offset = offset.relative(side.getClockWise(), worker.flank);
            }
            var goal = Vec3.atBottomCenterOf(offset);
            if (SquadOrder.vacant(level, goal) && SquadOrder.approach(drone, goal)) {
                order.goal = goal;
                worker.distance = drone.position().distanceTo(goal);
                break;
            }
        }
    }

    private void progress(ServerLevel level) {
        for (var member : workers.keySet()) {
            if (level.getEntity(member) instanceof DroneEntity drone && drone.order != null) drone.order.progress();
        }
    }

    private void finish(ServerPlayer owner, String reason) {
        for (var member : List.copyOf(workers.keySet())) {
            if (owner.level().getEntity(member) instanceof DroneEntity d && d.order != null
                    && d.order.action != null && d.order.action.recycling == this) {
                d.order.stop(d, owner, reason);
                reason = null;
            }
        }
    }

    boolean pursuing(DroneEntity drone) {
        var worker = workers.get(drone.getUUID());
        return worker != null && worker.pickup.pursuing();
    }

    private void waitAbove(SquadOrder order, DroneEntity drone, Worker worker) {
        // Losing a stack to contact pickup can leave a one-tick gap before
        // the next claim. Don't climb out of the lane between nearby items.
        if (large && worker.quiet < 3) {
            worker.quiet++;
            order.goal = drone.position();
            return;
        }
        // Vacate the pickup lane for teammates and keep this worker on duty.
        if (drone.getY() < order.goal.y - 0.01) return;
        order.goal = drone.position();
        if (drone.getY() < claimed.getFirst().pos().getY() + 2
                && FollowFlight.clear(drone, (ServerLevel) drone.level(), new Vec3(0, 1, 0))) {
            order.goal = drone.position().add(0, 1, 0);
        }
    }

    private void collect(SquadOrder order, DroneEntity drone, ServerPlayer owner, Worker worker) {
        if (!drops.empty()) {
            if (!worker.pickup.full()) worker.pickup.collect(order, drone, owner, collectors, source -> true);
            if (!worker.pickup.pursuing()) waitAbove(order, drone, worker);
            if (collectors.stream().allMatch(DropSweep::full)) {
                finish(owner, "Cargo full - drops remain");
                return;
            }
            if (!drops.empty()) return;
        }
        if (pending.isEmpty()) {
            finish(owner, removed < claimed.size() ? "Removed " + removed + " of " + claimed.size() + " wall blocks" : null);
        } else {
            progress(owner.level());
            for (var member : workers.values()) member.waiting = false;
            collecting = false;
            for (var member : workers.values()) member.sweeping = 0;
        }
    }

    void tick(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        var worker = workers.get(drone.getUUID());
        if (worker == null) return;
        if (worker.target != null || worker.pickup.pursuing()) worker.quiet = 0;
        if (worker.target != null && drone.emitter.green > 0) return;
        if (worker.target == null && !collecting && worker.sweeping > 0) {
            worker.sweeping--;
            if (!worker.pickup.full() && !drops.empty()) {
                worker.pickup.collect(order, drone, owner, collectors, source -> source.atY(0).equals(worker.column));
                if (worker.pickup.pursuing() && worker.sweeping > 0) return;
                worker.pickup.releaseTarget();
            }
            worker.sweeping = 0;
        }
        // A cutter that has already fired can sweep the ground while
        // the other drones finish their committed shots overhead.
        if (!collecting && worker.target == null && worker.contributed && workers.size() > 1
                && !drops.empty() && !worker.pickup.full()
                && workers.values().stream().anyMatch(w -> w.target != null)
                && pending.isEmpty() && (large || worker.pickup.pursuing() || collectors.stream().noneMatch(DropSweep::pursuing))) {
            worker.pickup.collect(order, drone, owner, collectors, source -> !columns.containsKey(source.atY(0)));
            if (worker.pickup.pursuing()) return;
            waitAbove(order, drone, worker);
        }
        if (worker.target == null && !worker.waiting && !collecting && !pending.isEmpty()) {
            if (drone.emitter.green > 0) return;
            if (!worker.pickup.full() && drone.power().estimate(level, drone.blockPosition()).freeSlots() > 0) {
                worker.pickup.releaseTarget();
                worker.target = next(drone, worker);
            }
            worker.waiting = worker.target == null;
        }
        if (worker.target == null) {
            // Finish the batch only once every committed shot resolves.
            if (workers.values().stream().anyMatch(w -> w.target != null)) return;
            if (!collecting && !pending.isEmpty()) {
                if (workers.values().stream().anyMatch(w -> !w.waiting)) return;
                pending.clear(); // No remaining worker can safely take these cuts.
            }
            collecting = true;
            collect(order, drone, owner, worker);
            return;
        }
        if (drone.power().estimate(level, drone.blockPosition()).freeSlots() == 0) {
            advance(order, drone, worker, true);
            return;
        }
        var cell = worker.target;
        var pos = cell.pos();
        if (!owner.mayBuild() || !level.isLoaded(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !owner.mayInteract(level, pos) || !WallHistory.get(level).matches(cell, recorded)) {
            advance(order, drone, worker, false);
            return;
        }
        var point = Vec3.atCenterOf(pos);
        var ray = new LaserRay(drone.lensPivot(), point);
        if (!ray.start().closerThan(point, LaserRay.GREEN) || !ray.loaded(level, 1)
                || !(ray.trace(level, drone) instanceof BlockHitResult seen) || seen.getType() != HitResult.Type.BLOCK
                || !seen.getBlockPos().equals(pos) || !LaserRay.hasGap(drone, seen)) {
            approach(order, drone, level, worker);
            return;
        }
        order.goal = drone.position();
        if (level.getBlockState(pos) != cell.state()) {
            advance(order, drone, worker, false);
            return;
        }
        if (!drone.turn(point.subtract(drone.lensPivot()), 1)) return;
        var result = drone.emitter.harvest(drone, owner, point, pos);
        if (result == LaserEmitter.Result.HARVESTED) {
            progress(level);
            worker.contributed = true;
            removed++;
            // Leave headroom for in-flight shots in the bounded drop list.
            // Only exceptional pressure needs a synchronized pickup break.
            collecting |= large ? drops.outstanding(owner) >= 224 : drops.needsPickup(drone, owner);
        }
        // The emitter traces slightly past the aim point. At a corner it
        // can reject a line that the initial center trace accepted. Leave
        // the block available for another approach, never count it as gone.
        advance(order, drone, worker, switch (result) {
            case MISSING, WORN, BLOCKED, GAP, LOADED -> true;
            default -> false;
        });
    }
}
