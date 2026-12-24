package com.blockdrones;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.List;

import com.blockdrones.DroneModule.Family;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** Observe a small connected patch from above. Pick up only drops of this particular cut. */
final class HarvestJob {
    private final boolean farm;
    private Set<HarvestJob> field = new HashSet<>();
    private final Set<BlockPos> visited = new HashSet<>();
    private final ArrayDeque<BlockPos> pending = new ArrayDeque<>();
    private static final int BATCH = 96;
    private static final int PATCH = 256;
    private enum Phase { CUT, COLLECT, PLANT, GROW }
    private final DropSweep drops = new DropSweep();
    private final List<BlockPos> beds = new ArrayList<>();
    private final List<BlockState> seedlings = new ArrayList<>();
    private BlockPos pos;
    private BlockState expected;
    private Phase phase = Phase.CUT;
    private boolean regrown;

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
        // Neighbors share phase boundaries, but keep their own cargo, wear
        // and saved beds. Rebuild the group from reservations on load.
        field.add(this);
        for (var side : Direction.Plane.HORIZONTAL) {
            var id = SquadOrder.claimant(level, origin.relative(side));
            if (id != null && level.getEntity(id) instanceof DroneEntity other && drone.sameOwner(other)
                    && other.order != null && other.order.kind == SquadOrder.Kind.FARM_CROPS) {
                join(other.order.work);
            }
        }
        for (var bed : beds) SquadOrder.claim(level, drone.getUUID(), bed);
        if (phase == Phase.CUT && !origin.equals(pos)) SquadOrder.claim(level, drone.getUUID(), pos);
    }

    void join(HarvestJob neighbor) {
        if (neighbor.field == field) return;
        var joined = neighbor.field;
        joined.addAll(field);
        for (var member : field) member.field = joined;
    }

    void release(DroneEntity drone, BlockPos origin) {
        if (!farm) return;
        field.remove(this);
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

    private void next(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        if (!regrown && beds.size() < BATCH && !drops.needsPickup(drone, owner)) {
            while (!pending.isEmpty()) {
                pos = pending.remove();
                if (!SquadOrder.claim(owner.level(), drone.getUUID(), pos)) continue;
                order.goal = Vec3.atBottomCenterOf(pos.above(2));
                expected = Blocks.AIR.defaultBlockState();
                phase = Phase.CUT;
                return;
            }
        }
        phase = Phase.COLLECT;
        order.goal = drone.position();
    }

    private void plantNext(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        regrown = false;
        if (!beds.isEmpty()) {
            pos = beds.getLast();
            expected = seedlings.getLast();
            order.goal = Vec3.atBottomCenterOf(pos.above(2));
            phase = Phase.PLANT;
        } else if (!pending.isEmpty() && ready(drone)) next(order, drone, owner);
        else order.stop(drone, owner, null);
    }

    private void finishBed(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        beds.removeLast();
        seedlings.removeLast();
        plantNext(order, drone, owner);
    }

    private void tend(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        if (phase == Phase.PLANT) {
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
            if (beds.size() > 1) {
                finishBed(order, drone, owner);
                return;
            }
            phase = Phase.GROW;
        }
        // Wait for the other farmers' exposed beds as well as our own.
        if (field.stream().anyMatch(job -> job.phase != Phase.GROW && !job.regrown)) return;
        var state = level.getBlockState(pos);
        if (state.getBlock() == expected.getBlock()) {
            if (SquadCommand.mature(state) && ready(drone)) {
                expected = state;
                phase = Phase.CUT;
                regrown = true;
                return;
            }
            if (Cultivation.fertilize(drone, owner, pos)) return;
        }
        finishBed(order, drone, owner);
    }

    void tick(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        if (!level.isLoaded(pos) || !owner.mayBuild() || !owner.mayInteract(level, pos)
                || !level.getWorldBorder().isWithinBounds(pos)) {
            order.stop(drone, owner, "Harvest unavailable");
            return;
        }
        if (phase == Phase.COLLECT) {
            if (farm && !regrown && beds.size() < BATCH && field.size() > 1
                    && field.stream().anyMatch(job -> job.phase == Phase.CUT && !job.regrown)
                    && !drops.needsPickup(drone, owner)) return;
            if (!drops.collect(order, drone, owner)) return;
            if (drops.full() || drone.power().estimate(level, drone.blockPosition()).freeSlots() == 0) {
                order.stop(drone, owner, "Cargo full");
            } else plantNext(order, drone, owner);
            return;
        }
        if (!drone.position().closerThan(order.goal, 0.001)) return;
        if (phase != Phase.CUT) {
            tend(order, drone, owner);
            return;
        }
        var point = Vec3.atBottomCenterOf(pos).add(0, 0.05, 0);
        var ray = new LaserRay(drone.lensPivot(), point);
        if (!(ray.trace(level, drone) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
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
        if (drone.emitter.green > 0 || !drone.turn(point.subtract(drone.lensPivot()), 1)) return;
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
        in.read("WorkSeen", BlockPos.CODEC.listOf(0, PATCH)).ifPresent(visited::addAll);
        in.read("WorkPending", BlockPos.CODEC.listOf(0, PATCH)).ifPresent(pending::addAll);
    }
}
