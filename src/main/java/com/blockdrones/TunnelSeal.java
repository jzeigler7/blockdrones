package com.blockdrones;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/** One real block for the first opening cut in this escape. Never fill an existing passage. */
final class TunnelSeal {
    private final BlockPos entrance;
    private final Direction forward;
    private @Nullable ItemEntity drop;
    private @Nullable Item salvaged;
    private boolean entered;
    private int turns;
    private boolean placed;

    TunnelSeal(DroneEntity drone, BlockPos entrance, @Nullable ItemEntity drop) {
        this.entrance = entrance;
        forward = Direction.getApproximateNearest(Vec3.atCenterOf(entrance).subtract(drone.lensPivot()));
        this.drop = drop;
    }

    static boolean buildingBlock(ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem item) || !stack.getComponentsPatch().isEmpty()) return false;
        var state = item.getBlock().defaultBlockState();
        return !state.hasBlockEntity() && (state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.BASE_STONE_NETHER) || state.is(BlockTags.PLANKS)
                || state.is(BlockTags.STONE_BRICKS) || state.is(BlockTags.TERRACOTTA)
                || state.is(BlockTags.WOOL) || state.is(BlockTags.CONCRETE) || state.is(BlockTags.LOGS)
                || state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.COBBLESTONE)
                || state.is(Blocks.COBBLED_DEEPSLATE) || state.is(Blocks.MOSSY_COBBLESTONE)
                || state.is(Blocks.BRICKS) || state.is(Blocks.SANDSTONE) || state.is(Blocks.END_STONE));
    }

    // The drop event runs before spawning. Only recover a live, unclaimed item as
    // the drone passes it. Cancellation, a full inventory or another pickup wins.
    void observePassage(DroneEntity drone) {
        if (BlockPos.containing(drone.getBoundingBox().getCenter()).equals(entrance)) entered = true;
        if (drop == null || !drop.isAlive() || !drop.isAddedToLevel() || drop.level() != drone.level()
                || drop.getTarget() != null || !drone.getBoundingBox().inflate(0.35).intersects(drop.getBoundingBox())) return;
        ItemStack stack = drop.getItem();
        if (!buildingBlock(stack) || !drone.power().inventory().addItem(stack.copyWithCount(1)).isEmpty()) return;
        salvaged = stack.getItem();
        if (stack.getCount() == 1) drop.discard();
        else drop.setItem(stack.copyWithCount(stack.getCount() - 1));
        drop = null;
    }

    private int material(DroneEntity drone) {
        var cargo = drone.power().inventory();
        int first = -1;
        for (int i = 0; i < cargo.getContainerSize(); i++) {
            var stack = cargo.getItem(i);
            if (!buildingBlock(stack)) continue;
            if (stack.getItem() == salvaged) return i;
            if (first < 0) first = i;
        }
        return first;
    }

    private double progress(DroneEntity drone) {
        return drone.getBoundingBox().getCenter().subtract(Vec3.atCenterOf(entrance)).dot(forward.getUnitVec3());
    }

    boolean nearLimit(DroneEntity drone) {
        return entered && progress(drone) >= LaserRay.GREEN - 2;
    }

    boolean passed(DroneEntity drone) {
        return entered && progress(drone) > 1.001;
    }

    // True only while turning. A failed placement never holds up escape.
    boolean aim(DroneEntity drone, @Nullable ServerPlayer owner) {
        var level = (ServerLevel) drone.level();
        if (!passed(drone) || owner == null || owner.level() != level || !drone.canManage(owner) || !owner.mayBuild()
                || !drone.power().enabled() || ++turns > DroneEntity.MAX_TURN_TICKS + 1) return false;
        return place(drone, owner, LaserRay.GREEN, material(drone), Vec3.ZERO);
    }

    boolean placed() {
        return placed;
    }

    boolean place(DroneEntity drone, ServerPlayer owner, double range, int slot, Vec3 offset) {
        var level = owner.level();
        if (slot < 0) return false;
        Vec3 pivot = drone.lensPivot();
        Vec3 point = Vec3.atCenterOf(entrance).add(offset);
        if (drone.blockPosition().getY() == entrance.getY()) point = point.with(Direction.Axis.Y, pivot.y);
        var ray = new LaserRay(pivot, point);
        if (pivot.distanceTo(point) > range || !ray.loaded(level, 1)
                || !level.isInWorldBounds(entrance) || !level.getWorldBorder().isWithinBounds(entrance)
                || !level.isEmptyBlock(entrance)) return false;
        var hit = ray.trace(level, drone);
        var box = new AABB(entrance);
        var edge = box.clip(pivot, point);
        if (hit == null || hit.getType() != HitResult.Type.MISS || edge.isEmpty()
                || !LaserRay.hasGap(drone, new BlockHitResult(edge.get(), forward, entrance, false))) return false;

        if (!drone.turn(point.subtract(pivot), 1)) return true;
        if (!owner.mayInteract(level, entrance) || !EventHooks.canEntityGrief(level, drone)
                || !level.noCollision(drone, box.deflate(1E-6))
                || !level.getEntities(drone, box, e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator()).isEmpty()) return false;
        var material = drone.power().inventory().getItem(slot);
        if (!(material.getItem() instanceof BlockItem item)) return false;
        var state = item.getBlock().defaultBlockState();
        if (!state.isCollisionShapeFullBlock(level, entrance) || !state.canSurvive(level, entrance)) return false;
        for (Direction face : Direction.values()) {
            var support = entrance.relative(face.getOpposite());
            if (!level.isInWorldBounds(support) || !level.getWorldBorder().isWithinBounds(support)
                    || !level.getBlockState(support).isFaceSturdy(level, support, face)
                    || !owner.mayInteract(level, support)) continue;
            if (DronePlacement.place(drone, slot, entrance, state, face)) {
                placed = true;
                drone.playSound(LaserSounds.HARVEST.get(), 0.9F, 0.65F);
                PacketDistributor.sendToPlayersTrackingEntity(drone, new LaserPackets.Beam(
                        LaserRay.lens(drone, point), edge.get(), LaserPackets.Color.RED, drone.getId(), Vec3.ZERO));
            }
            break;
        }
        return false;
    }
}
