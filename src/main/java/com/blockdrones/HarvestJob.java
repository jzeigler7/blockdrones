package com.blockdrones;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.blockdrones.DroneModule.Family;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** Observe a small connected patch from above. Pick up only drops of this particular cut. */
final class HarvestJob {
    private final boolean farm;
    private final Set<BlockPos> visited = new HashSet<>();
    private final ArrayDeque<BlockPos> pending = new ArrayDeque<>();
    private final ArrayList<UUID> drops = new ArrayList<>();
    private BlockPos pos;
    private BlockState expected;
    private boolean collecting;
    private int pickupTicks;
    private static final int PICKUP_LIMIT = 60;
    private static final double PICKUP_RADIUS = 4;

    HarvestJob(BlockPos pos, BlockState expected, boolean farm) {
        this.pos = pos;
        this.expected = expected;
        this.farm = farm;
        visited.add(pos);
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
        if (!pos.equals(event.getPos())) return;
        for (var drop : event.getDrops()) {
            if (drops.size() < 32) drops.add(drop.getUUID());
        }
    }

    // Only pursue visible, unclaimed entities from this cut. Vanilla can merge
    // several drops into one stack, so read its live count at contact.
    private void collect(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        var center = Vec3.atBottomCenterOf(pos).add(0, 0.04, 0);
        var reach = drone.getBoundingBox().inflate(0.4);
        Vec3 nearest = null;
        double best = Double.POSITIVE_INFINITY;
        var pendingDrops = drops.iterator();
        while (pendingDrops.hasNext()) {
            if (!(level.getEntity(pendingDrops.next()) instanceof ItemEntity item)
                    || !item.isAlive() || item.getTarget() != null) {
                pendingDrops.remove();
                continue;
            }
            var point = item.getBoundingBox().getCenter();
            if (farm && (!center.closerThan(point, PICKUP_RADIUS)
                    || !new LaserRay(drone.lensPivot(), point).loaded(level, 1)
                    || level.clip(new ClipContext(drone.lensPivot(), point, ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE, drone)).getType() != HitResult.Type.MISS)) continue;
            if (reach.intersects(item.getBoundingBox())) {
                var rest = drone.power().inventory().addItem(item.getItem().copy());
                if (rest.isEmpty()) item.discard();
                else item.setItem(rest);
                pendingDrops.remove();
            } else if (farm && drone.distanceToSqr(item) < best) {
                best = drone.distanceToSqr(item);
                nearest = new Vec3(point.x, Math.max(center.y, point.y), point.z);
            }
        }
        if (farm && nearest != null && ++pickupTicks <= PICKUP_LIMIT) {
            order.goal = nearest;
            return;
        }
        order.goal = center;
        if (!drone.position().closerThan(center, 0.001)) return;
        drops.clear();
        if (farm) replant(drone, owner);
        next(order, drone, owner);
    }

    private void replant(DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        var seedling = expected.getBlock().defaultBlockState();
        if (!level.isEmptyBlock(pos) || !level.getBlockState(pos.below()).is(Blocks.FARMLAND)
                || !seedling.canSurvive(level, pos) || !owner.mayInteract(level, pos.below())
                || !EventHooks.canEntityGrief(level, drone)) return;
        var cargo = drone.power().inventory();
        for (int i = 0; i < cargo.getContainerSize(); i++) {
            if (cargo.getItem(i).is(seedling.getBlock().asItem())) {
                DronePlacement.place(drone, i, pos, seedling, Direction.UP);
                return;
            }
        }
    }

    private void observe(DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        for (var side : Direction.Plane.HORIZONTAL) {
            var next = pos.relative(side);
            if (visited.size() >= 24 || visited.contains(next) || !level.isLoaded(next)) continue;
            var ray = new LaserRay(drone.lensPivot(), Vec3.atBottomCenterOf(next).add(0, 0.02, 0));
            if (!ray.loaded(level, 1) || !(ray.trace(level, drone) instanceof BlockHitResult hit)
                    || hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(next)) continue;
            if (level.getBlockState(next).getBlock() instanceof CropBlock && visited.add(next)) pending.add(next);
        }
    }

    private void next(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        collecting = false;
        while (!pending.isEmpty()) {
            pos = pending.remove();
            if (SquadOrder.claimed(owner.level(), pos)) continue;
            order.goal = Vec3.atBottomCenterOf(pos.above(2));
            expected = Blocks.AIR.defaultBlockState(); // acquire again only on arrival
            return;
        }
        order.stop(drone, owner, null);
    }

    void tick(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        if (!level.isLoaded(pos) || !owner.mayBuild() || !owner.mayInteract(level, pos)
                || !level.getWorldBorder().isWithinBounds(pos)) {
            order.stop(drone, owner, "Harvest unavailable");
            return;
        }
        if (!(collecting && farm) && !drone.position().closerThan(order.goal, 0.001)) return;
        if (collecting) {
            collect(order, drone, owner);
            return;
        }
        var point = Vec3.atBottomCenterOf(pos).add(0, 0.05, 0);
        var ray = new LaserRay(drone.lensPivot(), point);
        if (!(ray.trace(level, drone) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !hit.getBlockPos().equals(pos)) {
            next(order, drone, owner);
            return;
        }
        var state = level.getBlockState(pos);
        if (farm && expected.isAir()) expected = state;
        if (farm && state.getBlock() instanceof CropBlock) observe(drone, owner);
        if (state != expected || farm && (!SquadCommand.mature(state) || !level.getBlockState(pos.below()).is(Blocks.FARMLAND)
                || !pos.equals(order.origin) && SquadOrder.claimed(level, pos))) {
            next(order, drone, owner);
            return;
        }
        if (drone.power().estimate(level, drone.blockPosition()).freeSlots() == 0 || !ready(drone)) {
            order.stop(drone, owner, "Check cargo space and module");
            return;
        }
        if (drone.emitter.green > 0 || !drone.turn(point.subtract(drone.lensPivot()), 1)) return;
        var result = drone.emitter.harvest(drone, owner, point, pos);
        if (result != LaserEmitter.Result.HARVESTED) {
            order.stop(drone, owner, result.message().getString());
            return;
        }
        collecting = true;
        pickupTicks = 0;
        order.goal = Vec3.atBottomCenterOf(pos).add(0, 0.04, 0);
    }

    void save(ValueOutput out) {
        out.store("OrderBlock", BlockState.CODEC, expected);
        out.store("WorkPos", BlockPos.CODEC, pos);
        out.putBoolean("Collecting", collecting);
        out.putInt("PickupTicks", pickupTicks);
        out.store("WorkDrops", UUIDUtil.CODEC.listOf(), drops);
        out.store("WorkSeen", BlockPos.CODEC.listOf(), new ArrayList<>(visited));
        out.store("WorkPending", BlockPos.CODEC.listOf(), new ArrayList<>(pending));
    }

    void load(ValueInput in) {
        pos = in.read("WorkPos", BlockPos.CODEC).orElse(pos);
        collecting = in.getBooleanOr("Collecting", false);
        pickupTicks = Math.clamp(in.getIntOr("PickupTicks", 0), 0, PICKUP_LIMIT);
        in.read("WorkDrops", UUIDUtil.CODEC.listOf()).ifPresent(drops::addAll);
        in.read("WorkSeen", BlockPos.CODEC.listOf()).ifPresent(visited::addAll);
        in.read("WorkPending", BlockPos.CODEC.listOf()).ifPresent(pending::addAll);
    }
}
