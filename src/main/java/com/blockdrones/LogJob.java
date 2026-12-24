package com.blockdrones;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import com.blockdrones.DroneModule.Family;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** Follow exposed trunk faces down to the foot, then work from inside the opened shaft. */
final class LogJob {
    private enum Phase { BASE, ENTER, CUT, COLLECT, SEARCH }
    private static final int MAX_CELLS = 512;
    private final boolean area;
    private final DropSweep drops = new DropSweep();
    private final Set<BlockPos> logs = new LinkedHashSet<>();
    private final Set<BlockPos> leaves = new LinkedHashSet<>();
    private final Set<BlockPos> wood = new HashSet<>();
    private final Set<BlockPos> cut = new HashSet<>();
    private final Set<BlockPos> visited = new HashSet<>();
    private Phase phase = Phase.BASE;
    private BlockState species;
    private BlockPos root, target;
    private int cursor;
    private boolean reserved;
    private BlockPos resume;
    private UUID leader;
    private BlockPos station;
    private UUID collector;
    private DropSweep trunkDrops;

    private record LoggingStation(BlockPos pos) {}

    LogJob(BlockPos pos, BlockState state, boolean area) {
        root = target = pos;
        species = state;
        this.area = area;
    }

    boolean pursuing() {
        return phase == Phase.COLLECT && drops.pursuing() || trunkDrops != null && trunkDrops.pursuing();
    }

    boolean assisting() {
        return leader != null;
    }

    boolean accepts(BlockPos pos, BlockState state) {
        return state.is(species.getBlock()) && !assisting() && phase != Phase.COLLECT && phase != Phase.SEARCH
                && (root.equals(pos) || target.equals(pos) || logs.contains(pos)
                || root.getX() == pos.getX() && root.getZ() == pos.getZ() && Math.abs(root.getY() - pos.getY()) <= 40);
    }

    // Check reservations along this trunk, without reading hidden wood.
    static DroneEntity leader(ServerPlayer owner, BlockPos pos, BlockState state) {
        var level = owner.level();
        for (int delta = 1; delta <= 40; delta++) {
            for (int offset : new int[]{-delta, delta}) {
                var id = SquadOrder.claimant(level, pos.above(offset));
                if (id != null && level.getEntity(id) instanceof DroneEntity drone && drone.canManage(owner)
                        && drone.order != null && drone.order.logging != null && drone.order.logging.accepts(pos, state)) return drone;
            }
        }
        return null;
    }

    Vec3 station(ServerLevel level, Vec3 approach) {
        for (int radius = 3; radius <= 4; radius++) {
            for (var side : Direction.Plane.HORIZONTAL) {
                var cell = root.relative(side, radius);
                var goal = Vec3.atBottomCenterOf(cell);
                if (goal.closerThan(approach, 2.1) || SquadOrder.claimed(level, new LoggingStation(cell))) continue;
                if (SquadOrder.vacant(level, goal)) return goal;
            }
        }
        return null;
    }

    void assist(DroneEntity forester, Vec3 goal) {
        leader = forester.getUUID();
        station = BlockPos.containing(goal);
        root = forester.order.logging.root;
        species = forester.order.logging.species;
    }

    static Vec3 approach(ServerLevel level, Vec3 from, BlockPos pos) {
        Vec3 best = null;
        for (var side : Direction.Plane.HORIZONTAL) {
            var point = Vec3.atBottomCenterOf(pos.relative(side, 2));
            if (best != null && from.distanceToSqr(point) >= from.distanceToSqr(best)) continue;
            if (SquadOrder.vacant(level, point)) best = point;
        }
        return best;
    }

    boolean ready(DroneEntity drone) {
        return DirectiveEquipment.available(drone, Family.EXTRACTION, s -> DroneModule.remaining(s) >= DroneModule.UNIT);
    }

    private boolean leaf(BlockState state) {
        return state.is(BlockTags.LEAVES) && !state.getValueOrElse(LeavesBlock.PERSISTENT, false);
    }

    LaserHarvest tool(DroneEntity drone, BlockState state) {
        var family = leaf(state) ? Family.AGRICULTURAL : Family.EXTRACTION;
        if (!leaf(state) && !state.is(species.getBlock())) return null;
        if (!DirectiveEquipment.module(drone, family, s -> DroneModule.remaining(s) >= DroneModule.UNIT)) {
            return family == Family.AGRICULTURAL ? new LaserHarvest(ItemStack.EMPTY, ItemStack.EMPTY, 0, 10) : null;
        }
        var module = drone.emitter.modules.getItem(family.ordinal());
        var tier = ((DroneModule) module.getItem()).tier;
        return new LaserHarvest(module, new ItemStack(family == Family.EXTRACTION ? tier.axe : tier.hoe),
                DroneModule.UNIT, family == Family.AGRICULTURAL ? Math.clamp(tier.cooldown / 5, 2, 5) : tier.cooldown);
    }

    boolean contact(DroneEntity drone, BlockPos pos) {
        return phase == Phase.CUT && target.equals(pos) && wood.contains(drone.blockPosition())
                && drone.blockPosition().distManhattan(pos) <= 3;
    }

    void drops(BlockDropsEvent event) {
        if (event.getPos().equals(target)) drops.record(event);
    }

    boolean reserve(DroneEntity drone, BlockPos origin) {
        if (assisting()) return SquadOrder.claim((ServerLevel) drone.level(), drone.getUUID(), new LoggingStation(station));
        if (phase == Phase.BASE || phase == Phase.SEARCH || root.equals(origin)) return true;
        reserved = SquadOrder.claim((ServerLevel) drone.level(), drone.getUUID(), root);
        return reserved;
    }

    void release(DroneEntity drone, BlockPos origin) {
        drops.release(drone);
        if (assisting()) {
            SquadOrder.unclaim((ServerLevel) drone.level(), drone.getUUID(), new LoggingStation(station));
            return;
        }
        if (reserved && !root.equals(origin)) SquadOrder.unclaim((ServerLevel) drone.level(), drone.getUUID(), root);
        reserved = false;
    }

    private static BlockPos first(DroneEntity drone, ServerLevel level, BlockPos endpoint) {
        var ray = new LaserRay(drone.lensPivot(), Vec3.atCenterOf(endpoint));
        if (!drone.position().closerThan(ray.end(), FollowSquads.SIGHT) || !ray.loaded(level, 0)
                || !(ray.trace(level, drone) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK || hit.isWorldBorderHit()) return null;
        return hit.getBlockPos().immutable();
    }

    private boolean crown(DroneEntity drone, ServerLevel level) {
        // Reject simple beams, pillars and persistent decorative leaves.
        for (int height : new int[]{3, 5, 8, 13, 20, 30}) {
            for (var side : Direction.Plane.HORIZONTAL) {
                var found = first(drone, level, root.above(height).relative(side, 2));
                if (found != null && found.getY() > root.getY() && leaf(level.getBlockState(found))) return true;
            }
        }
        return false;
    }

    private void base(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        if (!root.equals(first(drone, level, root)) || !level.getBlockState(root).is(species.getBlock())) {
            finish(order, drone, owner);
            return;
        }
        if (!reserved) {
            // Follow the lower exposed face. A bent trunk may step to one side.
            BlockPos lower = null;
            for (var offset : BlockPos.betweenClosed(root.offset(-1, -1, -1), root.offset(1, -1, 1))) {
                var seen = first(drone, level, offset);
                if (seen == null || seen.getY() >= root.getY() || !level.getBlockState(seen).is(species.getBlock())) continue;
                lower = seen;
                if (seen.equals(root.below())) break;
            }
            if (lower != null && lower.getY() > order.origin.getY() - 40) {
                var goal = approach(level, drone.position(), lower);
                if (goal != null) {
                    order.goal = goal;
                    root = target = lower;
                    return;
                }
            }
            if (!crown(drone, level) || !root.equals(order.origin)
                    && !SquadOrder.claim(level, drone.getUUID(), root)) {
                finish(order, drone, owner);
                return;
            }
            reserved = true;
        }
        if (!chop(order, drone, owner)) return;
        phase = Phase.ENTER;
        order.goal = Vec3.atBottomCenterOf(root);
    }

    private boolean chop(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        if (!level.isLoaded(target) || !level.getWorldBorder().isWithinBounds(target)
                || !owner.mayInteract(level, target) || !owner.mayBuild()) {
            phase = Phase.COLLECT;
            return false;
        }
        var point = Vec3.atCenterOf(target);
        var direction = point.subtract(drone.lensPivot());
        int steps = leaves.contains(target) ? (int) Math.ceil(drone.angularDistance(direction) / 12) : 1;
        if (!drone.turn(direction, steps) || drone.emitter.green > 0) return false;
        var state = level.getBlockState(target);
        if (!state.is(species.getBlock()) && !leaf(state)) {
            logs.remove(target);
            leaves.remove(target);
            return false;
        }
        var result = drone.emitter.harvest(drone, owner, point, target);
        if (result != LaserEmitter.Result.HARVESTED) {
            if (phase == Phase.BASE || result == LaserEmitter.Result.MISSING || result == LaserEmitter.Result.PROTECTED) {
                phase = Phase.COLLECT;
            }
            logs.remove(target);
            leaves.remove(target);
            return false;
        }
        order.progress();
        cut.add(target);
        if (state.is(species.getBlock())) wood.add(target);
        logs.remove(target);
        leaves.remove(target);
        return true;
    }

    private void observe(DroneEntity drone, ServerLevel level, BlockPos around) {
        for (var p : BlockPos.betweenClosed(around.offset(-1, -1, -1), around.offset(1, 1, 1))) {
            if (p.getY() < root.getY() || p.getY() > root.getY() + 40
                    || Math.abs(p.getX() - root.getX()) > 7 || Math.abs(p.getZ() - root.getZ()) > 7
                    || cut.contains(p) || logs.contains(p) || leaves.contains(p)) continue;
            if (!p.equals(first(drone, level, p))) continue;
            var state = level.getBlockState(p);
            if (state.is(species.getBlock()) && wood.stream().anyMatch(w -> w.distSqr(p) <= 3)) {
                logs.add(p.immutable());
            } else if (leaf(state) && wood.stream().anyMatch(w -> w.distSqr(p) <= 25)) {
                leaves.add(p.immutable());
            }
        }
    }

    private void trim(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        if (cut.size() >= MAX_CELLS || logs.isEmpty() && leaves.isEmpty()) {
            phase = Phase.COLLECT;
            return;
        }
        if (drone.emitter.green == 0 && drops.needsPickup(drone, owner)) {
            resume = drone.blockPosition();
            phase = Phase.COLLECT;
            return;
        }
        var queue = logs.isEmpty() ? leaves : logs;
        // The straight shaft wins before side branches, then clear the nearest foliage.
        // Sweep the crown in short arcs. Keep a chosen target through cooldown and turning.
        if (!queue.contains(target)) {
            target = queue.stream().min(Comparator.comparingDouble(p -> {
                var delta = Vec3.atCenterOf(p).subtract(drone.lensPivot());
                if (logs.isEmpty()) return drone.angularDistance(delta) + 2 * delta.lengthSqr();
                return delta.lengthSqr() - (p.getX() == root.getX() && p.getZ() == root.getZ() ? 2000 : 0);
            })).orElseThrow();
        }
        if (!target.equals(first(drone, level, target)) || !drone.lensPivot().closerThan(Vec3.atCenterOf(target), LaserRay.GREEN)) {
            queue.remove(target);
            return;
        }
        if (!chop(order, drone, owner)) return;
        observe(drone, level, target);
        if (wood.contains(target) && target.getX() == root.getX() && target.getZ() == root.getZ()
                && target.getY() > drone.getY() + 3 && SquadOrder.vacant(level, Vec3.atBottomCenterOf(target))) {
            order.goal = Vec3.atBottomCenterOf(target);
            phase = Phase.ENTER;
        }
    }

    private void finish(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        release(drone, order.origin);
        visited.add(root);
        if (!area || visited.size() >= 24 || !ready(drone) || drops.full()) {
            order.stop(drone, owner, drops.full() ? "Cargo full" : null);
            return;
        }
        cursor = 0;
        phase = Phase.SEARCH;
        // Look under nearby crowns even if the final drop was high in the canopy.
        var foot = Vec3.atBottomCenterOf(root);
        order.goal = wood.contains(root) && SquadOrder.vacant(owner.level(), foot) ? foot : drone.position();
    }

    private void search(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        // Look horizontally across the clearing. Inspect only the first hit on each ray.
        for (int i = 0; i < 12 && cursor < 256; i++, cursor++) {
            double angle = (cursor % 128) * Math.PI / 64;
            var end = root.offset((int) Math.round(18 * Math.sin(angle)), cursor < 128 ? 1 : 3,
                    (int) Math.round(18 * Math.cos(angle)));
            var found = first(drone, level, end);
            if (found == null || !found.closerThan(order.origin, 40) || visited.contains(found)
                    || SquadOrder.claimed(level, found) || !owner.mayInteract(level, found)) continue;
            var state = level.getBlockState(found);
            if (!state.is(BlockTags.OVERWORLD_NATURAL_LOGS)) continue;
            var goal = approach(level, drone.position(), found);
            if (goal == null) continue;
            visited.add(found);
            root = target = found;
            species = state;
            collector = null;
            cut.clear();
            wood.clear();
            logs.clear();
            leaves.clear();
            order.goal = goal;
            phase = Phase.BASE;
            return;
        }
        if (cursor >= 256) order.stop(drone, owner, null);
    }

    private void help(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        if (!(level.getEntity(leader) instanceof DroneEntity forester) || !forester.canManage(owner)
                || forester.order == null || forester.order.logging == null || forester.order.logging.assisting()) {
            phase = Phase.COLLECT;
            return;
        }
        var job = forester.order.logging;
        if (job.phase == Phase.SEARCH || job.phase == Phase.COLLECT || job.cut.size() >= MAX_CELLS
                || !job.species.is(species.getBlock()) || !ready(drone)
                || drone.power().estimate(level, drone.blockPosition()).freeSlots() == 0
                || drone.emitter.green == 0 && drops.needsPickup(drone, owner)) {
            phase = Phase.COLLECT;
            return;
        }
        // Once the trunk is open, one helper can recover the leader's
        // ground drops during the canopy sweep. Leave the shaft clear
        // during wood cutting and resume the helper's post afterwards.
        if (job.phase == Phase.CUT && job.logs.isEmpty() && !cut.isEmpty()
                && (trunkDrops != null || cursor >= 12) && !job.drops.empty()
                && (job.collector == null || job.collector.equals(drone.getUUID()))) {
            job.collector = drone.getUUID();
            if (trunkDrops == null) trunkDrops = new DropSweep(job.drops);
            if (!trunkDrops.collect(order, drone, owner)) return;
        }
        if (trunkDrops != null) {
            trunkDrops = null;
            order.goal = Vec3.atBottomCenterOf(station);
        }
        // One drone opens and occupies the shaft. Helpers cut from separate
        // side stations and only work on the lead's observed tree.
        if (job.phase != Phase.CUT || !drone.position().closerThan(order.goal, 0.001)) return;
        phase = Phase.CUT;
        var queue = job.logs.isEmpty() ? job.leaves : job.logs;
        if (!queue.contains(target) || !drone.lensPivot().closerThan(Vec3.atCenterOf(target), LaserRay.GREEN)
                || !target.equals(first(drone, level, target))) {
            if (cursor++ % 4 != 0) return;
            var next = queue.stream().limit(64)
                    .filter(p -> drone.lensPivot().closerThan(Vec3.atCenterOf(p), LaserRay.GREEN)
                            && p.equals(first(drone, level, p)))
                    .min(Comparator.comparingDouble(p -> drone.angularDistance(Vec3.atCenterOf(p).subtract(drone.lensPivot()))))
                    .orElse(null);
            if (next == null) return;
            cursor = 0;
            target = next;
        }
        if (job.leaves.contains(target)) leaves.add(target);
        if (!chop(order, drone, owner)) return;
        // Publish a successful real cut before the next chassis ticks. A
        // teammate can then aim elsewhere without paying twice for the block.
        job.logs.remove(target);
        job.leaves.remove(target);
        job.cut.add(target);
        if (wood.contains(target)) job.wood.add(target);
        job.observe(drone, level, target);
        job.observe(forester, level, target);
        forester.order.progress();
    }

    void tick(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        if (assisting()) {
            if (phase != Phase.COLLECT) help(order, drone, owner);
            if (phase == Phase.COLLECT) {
                if (drops.collect(order, drone, owner)) order.stop(drone, owner, drops.full() ? "Cargo full" : null);
            }
            return;
        }
        if (phase == Phase.COLLECT) {
            if (!drops.collect(order, drone, owner)) return;
            if (resume != null && !drops.full()) {
                order.goal = Vec3.atBottomCenterOf(resume);
                resume = null;
                phase = Phase.ENTER;
            } else finish(order, drone, owner);
            return;
        }
        if (drone.power().estimate(owner.level(), drone.blockPosition()).freeSlots() == 0) {
            order.stop(drone, owner, "Cargo full");
            return;
        }
        if (!drone.position().closerThan(order.goal, 0.001)) return;
        switch (phase) {
            case BASE -> base(order, drone, owner);
            case ENTER -> {
                observe(drone, owner.level(), drone.blockPosition());
                phase = Phase.CUT;
            }
            case CUT -> trim(order, drone, owner);
            case SEARCH -> search(order, drone, owner);
            default -> throw new IllegalStateException();
        }
    }

    void save(ValueOutput out) {
        out.store("OrderBlock", BlockState.CODEC, species);
        if (assisting()) {
            out.store("TreeLeader", UUIDUtil.CODEC, leader);
            out.store("TreeStation", BlockPos.CODEC, station);
        }
        if (resume != null) out.store("TreeResume", BlockPos.CODEC, resume);
        out.store("TreeRoot", BlockPos.CODEC, root);
        out.store("TreeTarget", BlockPos.CODEC, target);
        out.putString("TreePhase", phase.name());
        out.store("TreeLogs", BlockPos.CODEC.listOf(), new ArrayList<>(logs));
        out.store("TreeLeaves", BlockPos.CODEC.listOf(), new ArrayList<>(leaves));
        out.store("TreeWood", BlockPos.CODEC.listOf(), new ArrayList<>(wood));
        out.store("TreeCut", BlockPos.CODEC.listOf(), new ArrayList<>(cut));
        out.store("TreeSeen", BlockPos.CODEC.listOf(), new ArrayList<>(visited));
        drops.save(out);
    }

    void load(ValueInput in) {
        station = in.read("TreeStation", BlockPos.CODEC).orElse(null);
        if (station != null) leader = in.read("TreeLeader", UUIDUtil.CODEC).orElse(null);
        resume = in.read("TreeResume", BlockPos.CODEC).orElse(null);
        root = in.read("TreeRoot", BlockPos.CODEC).orElse(root);
        target = in.read("TreeTarget", BlockPos.CODEC).orElse(root);
        for (var value : Phase.values()) if (value.name().equals(in.getStringOr("TreePhase", ""))) phase = value;
        var cells = BlockPos.CODEC.listOf(0, MAX_CELLS);
        in.read("TreeLogs", cells).ifPresent(logs::addAll);
        in.read("TreeLeaves", cells).ifPresent(leaves::addAll);
        in.read("TreeWood", cells).ifPresent(wood::addAll);
        in.read("TreeCut", cells).ifPresent(cut::addAll);
        in.read("TreeSeen", cells).ifPresent(visited::addAll);
        drops.load(in, root);
    }
}
