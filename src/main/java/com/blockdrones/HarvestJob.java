package com.blockdrones;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.blockdrones.DroneModule.Family;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** Observe a connected patch and share observed cuts and drops with nearby farmers. */
final class HarvestJob {
    private final boolean farm;
    private Set<HarvestJob> field = new LinkedHashSet<>();
    private DroneEntity worker;
    private final Set<BlockPos> visited = new HashSet<>();
    private final ArrayDeque<BlockPos> pending = new ArrayDeque<>();
    private static final int BATCH = 96;
    private static final int PATCH = 256;
    private enum Phase { CUT, COLLECT, PLANT, GROW, CLEAR }
    private final DropSweep drops = new DropSweep();
    private final List<BlockPos> beds = new ArrayList<>();
    private final List<BlockState> seedlings = new ArrayList<>();
    private BlockPos pos;
    private BlockState expected;
    private Phase phase = Phase.CUT;
    private boolean regrown;
    private int obstructed;

    HarvestJob(BlockPos pos, BlockState expected, boolean farm) {
        this.pos = pos;
        this.expected = expected;
        this.farm = farm;
        visited.add(pos);
    }

    // A second click on the same plant starts at another visible bed in the
    // connected patch. Never scan through intervening terrain or other crops.
    static BlockPos nearbyBed(ServerPlayer owner, BlockPos start) {
        var level = owner.level();
        var seen = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty() && seen.size() < PATCH) {
            var from = queue.remove();
            for (var side : Direction.Plane.HORIZONTAL) {
                var cell = from.relative(side);
                if (!seen.add(cell) || !level.isLoaded(cell) || !level.getWorldBorder().isWithinBounds(cell)) continue;
                for (double y : new double[]{0.87, 0.49, 0.02}) {
                    var ray = new LaserRay(owner.getEyePosition(), Vec3.atBottomCenterOf(cell).add(0, y, 0));
                    if (!ray.start().closerThan(ray.end(), FollowCommand.RANGE) || !ray.loaded(level, 0)) break;
                    if (!(ray.trace(level, owner) instanceof BlockHitResult hit)
                            || hit.getType() != HitResult.Type.BLOCK || !cell.equals(hit.getBlockPos())) continue;
                    var state = level.getBlockState(cell);
                    if (!(state.getBlock() instanceof CropBlock) || !owner.mayInteract(level, cell)) break;
                    if (SquadCommand.mature(state) && !SquadOrder.claimed(level, cell)
                            && SquadOrder.vacant(level, Vec3.atBottomCenterOf(cell.above(2)))) return cell;
                    queue.add(cell);
                    break;
                }
            }
        }
        return null;
    }

    void reserve(DroneEntity drone, BlockPos origin) {
        if (!farm) return;
        var level = (ServerLevel) drone.level();
        // Rebuild the crew from reservations on load. Cargo and tool
        // wear stay on the chassis that actually performed the work.
        worker = drone;
        field.add(this);
        for (var side : Direction.Plane.HORIZONTAL) {
            var id = SquadOrder.claimant(level, origin.relative(side));
            if (id != null && level.getEntity(id) instanceof DroneEntity other && drone.sameOwner(other)
                    && other.order != null && other.order.kind == SquadOrder.Kind.FARM_CROPS) {
                join(other.order.work);
            }
        }
        for (var bed : beds) {
            SquadOrder.claim(level, drone.getUUID(), bed);
            visited.add(bed);
        }
        if (phase == Phase.CUT && !origin.equals(pos)) SquadOrder.claim(level, drone.getUUID(), pos);
    }

    void join(HarvestJob neighbor) {
        if (neighbor.field == field) return;
        var joined = neighbor.field;
        joined.addAll(field);
        for (var member : field) {
            member.drops.join(neighbor.drops);
            member.field = joined;
        }
    }

    void release(DroneEntity drone, BlockPos origin) {
        field.remove(this);
        if (field.isEmpty()) drops.release(drone);
        if (!farm) return;
        worker = null;
        var level = (ServerLevel) drone.level();
        for (var cell : visited) {
            if (!cell.equals(origin)) SquadOrder.unclaim(level, drone.getUUID(), cell);
        }
    }

    private LaserHarvest candidate(ItemStack stack, Family family) {
        if (!family.accepts(stack)) return null;
        var tier = ((DroneModule) stack.getItem()).tier;
        var tool = farm ? new LaserHarvest(stack, new ItemStack(tier.hoe), DroneModule.UNIT, tier.cooldown)
                : LaserHarvest.tool(stack, family, expected);
        return tool != null && DroneModule.remaining(stack) >= tool.wear() ? tool : null;
    }

    boolean ready(DroneEntity drone) {
        if (farm) return DirectiveEquipment.available(drone, Family.AGRICULTURAL,
                stack -> candidate(stack, Family.AGRICULTURAL) != null);
        return !expected.requiresCorrectToolForDrops() || DirectiveEquipment.available(drone, Family.EXTRACTION,
                stack -> candidate(stack, Family.EXTRACTION) != null);
    }

    LaserHarvest tool(DroneEntity drone, BlockState state) {
        if (state != expected) return null;
        for (var family : farm ? new Family[]{Family.AGRICULTURAL} : new Family[]{Family.EXTRACTION, Family.AGRICULTURAL}) {
            if (DirectiveEquipment.module(drone, family, stack -> candidate(stack, family) != null)) {
                return candidate(drone.emitter.modules.getItem(family.ordinal()), family);
            }
        }
        return farm || state.requiresCorrectToolForDrops() ? null : LaserHarvest.choose(drone.emitter, state);
    }

    void drops(BlockDropsEvent event) {
        if (pos.equals(event.getPos())) drops.record(event);
    }

    private void observe(DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        for (var side : Direction.Plane.HORIZONTAL) {
            var next = pos.relative(side);
            if (visited.size() >= PATCH || visited.contains(next) || !level.isLoaded(next)) continue;
            var ray = new LaserRay(drone.lensPivot(), Vec3.atBottomCenterOf(next).add(0, 0.02, 0));
            if (!ray.loaded(level, 1) || !(ray.trace(level, drone) instanceof BlockHitResult hit)
                    || hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(next)) continue;
            if (level.getBlockState(next).getBlock() instanceof CropBlock && visited.add(next)) pending.add(next);
        }
    }

    private boolean takeCut(SquadOrder order, DroneEntity drone, HarvestJob source) {
        var level = (ServerLevel) drone.level();
        while (!source.pending.isEmpty()) {
            var cell = source.pending.remove();
            if (!SquadOrder.claim(level, drone.getUUID(), cell)) continue;
            visited.add(cell);
            pos = cell;
            order.goal = Vec3.atBottomCenterOf(pos.above(2));
            expected = Blocks.AIR.defaultBlockState();
            phase = Phase.CUT;
            return true;
        }
        return false;
    }

    private boolean findCut(SquadOrder order, DroneEntity drone) {
        if (takeCut(order, drone, this)) return true;
        if (visited.size() < PATCH) {
            for (var job : field) {
                if (job != this && takeCut(order, drone, job)) return true;
            }
        }
        return false;
    }

    private void next(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        // Let everyone start by cutting. Peel off a collector once there is
        // a real batch, then share observed frontiers as the rows run out.
        boolean gather = field.size() > 1 && beds.size() >= 2 && !drops.empty()
                && field.stream().noneMatch(job -> job.phase == Phase.COLLECT);
        if (!regrown && !gather && beds.size() < BATCH && !drops.needsPickup(drone, owner)
                && findCut(order, drone)) return;
        phase = Phase.COLLECT;
        order.goal = drone.position();
    }

    @Override public String toString() {
        return phase + " beds=" + beds.size() + " pending=" + pending.size() + " drops=" + !drops.empty()
                + " chasing=" + drops.pursuing() + " bed=" + pos;
    }

    boolean pursuing() {
        return phase == Phase.COLLECT && drops.pursuing();
    }

    // Merged stacks and automatic pickup can put all the seeds in a
    // teammate's hold. Move planting assignments, never the actual items.
    private void distributeBeds() {
        var balances = new HashMap<HarvestJob, HashMap<Item, Integer>>();
        for (var job : field) {
            var spare = new HashMap<Item, Integer>();
            var cargo = job.worker.power().inventory();
            for (int i = 0; i < cargo.getContainerSize(); i++) {
                var stack = cargo.getItem(i);
                if (!stack.isEmpty()) spare.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
            for (var plant : job.seedlings) spare.merge(plant.getBlock().asItem(), -1, Integer::sum);
            balances.put(job, spare);
        }
        for (var job : field) {
            if (job.regrown) continue;
            var balance = balances.get(job);
            for (int i = job.beds.size() - 1; i >= 0; i--) {
                var seed = job.seedlings.get(i).getBlock().asItem();
                if (balance.get(seed) >= 0) continue;
                HarvestJob best = null;
                for (var other : field) {
                    if (other.regrown || other.beds.size() >= BATCH || best != null && best.beds.size() <= other.beds.size()) continue;
                    if (balances.get(other).getOrDefault(seed, 0) > 0) best = other;
                }
                if (best == null) continue;
                var bed = job.beds.remove(i);
                best.beds.add(bed);
                best.seedlings.add(job.seedlings.remove(i));
                balance.merge(seed, 1, Integer::sum);
                balances.get(best).merge(seed, -1, Integer::sum);
            }
        }
    }

    private boolean collect(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        if (field.size() < 2 || regrown) return drops.collect(order, drone, owner);
        var crew = field.stream().map(job -> job.drops).toList();
        boolean clear = drops.collect(order, drone, owner, crew);
        if (drops.full()) return true;
        if (clear && beds.size() < BATCH && ready(drone) && findCut(order, drone)) return false;
        if (!clear || field.stream().anyMatch(job -> job.phase == Phase.CUT && !job.regrown)) {
            // Stay below the cutters when leaving the pickup lane. Trying
            // to climb directly through a descending worker pins both cubes.
            if (!drops.pursuing()) {
                double floor = pos.getY() + 0.25;
                if (drone.getY() < pos.getY() + 1.99) {
                    if (drone.getY() > floor + 0.01) order.goal = new Vec3(drone.getX(), floor, drone.getZ());
                    else order.goal = Vec3.atBottomCenterOf(pos).add(0, 0.25, 0);
                } else {
                    // A collector can lose its target mid-flight between
                    // two rows. Leave the cutting lane instead of parking
                    // a fraction of a block inside the next hover cell.
                    order.goal = Vec3.atBottomCenterOf(pos.above(4));
                }
            }
            return false;
        }
        if (field.stream().allMatch(job -> job.phase == Phase.COLLECT)) distributeBeds();
        return true;
    }

    private void plantNext(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        regrown = false;
        if (!beds.isEmpty()) {
            pos = beds.getLast();
            expected = seedlings.getLast();
            order.goal = Vec3.atBottomCenterOf(pos.above(2));
            phase = Phase.PLANT;
        } else if (!pending.isEmpty() && ready(drone)) next(order, drone, owner);
        else if (field.size() > 1 && drone.getY() < pos.getY() + 3) {
            // Leave room for other planters even when this carrier ended
            // up without seed. Do not go IDLE on an exposed bed.
            phase = Phase.CLEAR;
            order.goal = drone.position().with(Direction.Axis.Y, pos.getY() + 4);
            obstructed = 0;
        } else order.stop(drone, owner, null);
    }

    private void finishBed(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        beds.removeLast();
        seedlings.removeLast();
        plantNext(order, drone, owner);
    }

    private void tend(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        if (phase == Phase.PLANT) {
            if (!Cultivation.aim(drone, pos)) return;
            var sight = new LaserRay(drone.lensPivot(), Vec3.atBottomCenterOf(pos).add(0, 0.05, 0));
            var first = sight.loaded(level, 1) ? sight.trace(level, drone) : null;
            // A blocked beam does not complete a bed. Keep the seed and
            // assignment, and look for another clear angle while obstructed.
            if (first == null || first instanceof EntityHitResult || first instanceof BlockHitResult block
                    && block.getType() == HitResult.Type.BLOCK && !block.getBlockPos().equals(pos)) {
                if (++obstructed % 8 == 0) sideView(order, drone, level, sight.end());
                else if (!overBed(drone)) order.goal = Vec3.atBottomCenterOf(pos.above(2));
                return;
            }
            obstructed = 0;
            var cargo = drone.power().inventory();
            int slot = 0;
            while (slot < cargo.getContainerSize() && !cargo.getItem(slot).is(expected.getBlock().asItem())) slot++;
            if (slot == cargo.getContainerSize() || !level.getBlockState(pos.below()).is(Blocks.FARMLAND)
                    || !Cultivation.place(drone, owner, pos, expected, slot)) {
                finishBed(order, drone, owner);
                return;
            }
            order.progress();
            // Cover all the bare farmland before spending time on repeat harvests.
            if (beds.size() > 1 || cargo.countItem(Items.BONE_MEAL) == 0) {
                finishBed(order, drone, owner);
                return;
            }
            phase = Phase.GROW;
            // Leave the two-block planting lane open for slower carriers.
            if (field.size() > 1) order.goal = Vec3.atBottomCenterOf(pos.above(4));
        }
        // Wait for the other farmers' exposed beds as well as our own.
        if (!drone.position().closerThan(order.goal, 0.001)) return;
        if (field.stream().anyMatch(job -> job.phase != Phase.GROW && job.phase != Phase.CLEAR && !job.regrown)) return;
        var state = level.getBlockState(pos);
        if (state.getBlock() == expected.getBlock()) {
            if (SquadCommand.mature(state) && ready(drone)) {
                expected = state;
                phase = Phase.CUT;
                regrown = true;
                return;
            }
            if (!Cultivation.aim(drone, pos) || Cultivation.fertilize(drone, owner, pos)) return;
        }
        finishBed(order, drone, owner);
    }

    // A finished carrier may be parked above an empty bed. A different
    // approach keeps that chassis out of both the flight path and the beam.
    private void sideView(SquadOrder order, DroneEntity drone, ServerLevel level, Vec3 target) {
        var lens = drone.lensPivot().subtract(drone.position());
        for (var side : Direction.Plane.HORIZONTAL) {
            var goal = Vec3.atBottomCenterOf(pos.above(2).relative(side, 2));
            if (goal.equals(order.goal) || !SquadOrder.vacant(level, goal)) continue;
            var ray = new LaserRay(goal.add(lens), target);
            if (!ray.loaded(level, 1)) continue;
            var hit = ray.trace(level, drone);
            if (hit != null && hit.getType() == HitResult.Type.MISS) {
                order.goal = goal;
                return;
            }
        }
    }

    private boolean overBed(DroneEntity drone) {
        return drone.getY() >= pos.getY() + 1
                && Vec3.atBottomCenterOf(pos).subtract(drone.position()).horizontalDistanceSqr() < 1E-6;
    }

    void tick(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        if (!level.isLoaded(pos) || !owner.mayBuild() || !owner.mayInteract(level, pos)
                || !level.getWorldBorder().isWithinBounds(pos)) {
            order.stop(drone, owner, "Harvest unavailable");
            return;
        }
        if (phase == Phase.COLLECT) {
            if (!collect(order, drone, owner)) return;
            if (drops.full() || drone.power().estimate(level, drone.blockPosition()).freeSlots() == 0) {
                order.stop(drone, owner, "Cargo full");
            } else plantNext(order, drone, owner);
            return;
        }
        if (phase == Phase.CLEAR) {
            if (drone.getY() >= pos.getY() + 3 || field.size() == 1) order.stop(drone, owner, null);
            return;
        }
        if (!drone.position().closerThan(order.goal, 0.001)) {
            // A neighbor can occupy the exact hover cell. A clear,
            // in-range planting shot from above is equally valid.
            if (phase != Phase.PLANT && phase != Phase.GROW
                    || drone.getY() < pos.getY() + 1.9 && !overBed(drone)
                    || !drone.position().closerThan(order.goal, 3)) return;
            var shot = new LaserRay(drone.lensPivot(), Vec3.atBottomCenterOf(pos).add(0, 0.05, 0));
            var first = shot.loaded(level, 1) ? shot.trace(level, drone) : null;
            if (phase == Phase.GROW) {
                if (field.stream().anyMatch(job -> job.phase == Phase.PLANT)
                        || !(first instanceof BlockHitResult block) || !block.getBlockPos().equals(pos)) return;
            } else if (first == null || first.getType() != HitResult.Type.MISS) {
                if (first instanceof EntityHitResult && ++obstructed % 8 == 0) sideView(order, drone, level, shot.end());
                return;
            }
            order.goal = drone.position();
            return; // Stop before turning away from the ground for a side shot.
        }
        if (phase != Phase.CUT) {
            tend(order, drone, owner);
            return;
        }
        var point = Vec3.atBottomCenterOf(pos).add(0, 0.05, 0);
        var ray = new LaserRay(drone.lensPivot(), point);
        var first = ray.trace(level, drone);
        if (farm && first instanceof EntityHitResult blocker
                && blocker.getEntity() instanceof DroneEntity other && drone.sameOwner(other)
                && ++obstructed <= 40) return;
        obstructed = 0;
        if (!(first instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !hit.getBlockPos().equals(pos)) {
            if (regrown) finishBed(order, drone, owner);
            else next(order, drone, owner);
            return;
        }
        var state = level.getBlockState(pos);
        if (farm && expected.isAir()) expected = state;
        if (farm && !regrown && state.getBlock() instanceof CropBlock) observe(drone, owner);
        if (state != expected || farm && (!SquadCommand.mature(state) || !level.getBlockState(pos.below()).is(Blocks.FARMLAND)
                || !drone.getUUID().equals(SquadOrder.claimant(level, pos)))) {
            if (regrown) finishBed(order, drone, owner);
            else next(order, drone, owner);
            return;
        }
        if (drone.power().estimate(level, drone.blockPosition()).freeSlots() == 0) {
            order.stop(drone, owner, "Cargo full");
            return;
        }
        if (!ready(drone)) {
            pending.clear();
            phase = Phase.COLLECT;
            return;
        }
        if (!drone.turn(point.subtract(drone.lensPivot()), 1) || drone.emitter.green > 0) return;
        var result = drone.emitter.harvest(drone, owner, point, pos);
        if (result != LaserEmitter.Result.HARVESTED) {
            if (beds.isEmpty()) order.stop(drone, owner, result.message().getString());
            else {
                pending.clear();
                phase = Phase.COLLECT;
            }
            return;
        }
        order.progress();
        if (farm && !regrown) {
            beds.add(pos);
            seedlings.add(state.getBlock().defaultBlockState());
        }
        next(order, drone, owner);
    }

    void save(ValueOutput out) {
        out.store("OrderBlock", BlockState.CODEC, expected);
        out.store("WorkPos", BlockPos.CODEC, pos);
        out.putString("HarvestPhase", phase.name());
        out.putBoolean("Regrown", regrown);
        out.store("WorkBeds", BlockPos.CODEC.listOf(), beds);
        out.store("WorkPlants", BlockState.CODEC.listOf(), seedlings);
        drops.save(out);
        out.store("WorkSeen", BlockPos.CODEC.listOf(), new ArrayList<>(visited));
        out.store("WorkPending", BlockPos.CODEC.listOf(), new ArrayList<>(pending));
    }

    void load(ValueInput in) {
        pos = in.read("WorkPos", BlockPos.CODEC).orElse(pos);
        for (var value : Phase.values()) if (value.name().equals(in.getStringOr("HarvestPhase", ""))) phase = value;
        regrown = in.getBooleanOr("Regrown", false);
        in.read("WorkBeds", BlockPos.CODEC.listOf(0, BATCH)).ifPresent(beds::addAll);
        in.read("WorkPlants", BlockState.CODEC.listOf(0, BATCH)).ifPresent(seedlings::addAll);
        if (beds.size() != seedlings.size()) {
            beds.clear();
            seedlings.clear();
        }
        if (in.getBooleanOr("Collecting", false)) {
            phase = Phase.COLLECT;
            if (farm) {
                beds.add(pos);
                seedlings.add(expected.getBlock().defaultBlockState());
            }
        }
        if (beds.isEmpty() && (regrown || phase == Phase.GROW || phase == Phase.PLANT)) {
            regrown = false;
            phase = Phase.COLLECT;
        }
        drops.load(in, pos);
        in.read("WorkSeen", BlockPos.CODEC.listOf(0, PATCH + BATCH)).ifPresent(visited::addAll);
        in.read("WorkPending", BlockPos.CODEC.listOf(0, PATCH)).ifPresent(pending::addAll);
    }
}
