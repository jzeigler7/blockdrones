package com.blockdrones;

import java.util.ArrayList;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

record LaserRay(Vec3 start, Vec3 end) {
    private static final int MAX_CANDIDATES = 128;
    private static final EntityTypeTest<Entity, Entity> ALL = EntityTypeTest.forClass(Entity.class);
    static final double GREEN = 8;
    static final double ORANGE = 32;

    static Vec3 lens(DroneEntity drone, Vec3 target) {
        Vec3 pivot = drone.lensPivot();
        return pivot.add(target.subtract(pivot).normalize().scale(0.5));
    }

    static boolean touching(DroneEntity drone, BlockPos pos) {
        return drone.getBoundingBox().distanceToSqr(new AABB(pos)) < 1E-12;
    }

    // A diagonal shot can start inside the axis-aligned chassis. Only count air beyond it.
    static boolean hasGap(DroneEntity drone, BlockHitResult block) {
        if (touching(drone, block.getBlockPos())) return false;
        Vec3 hit = block.getLocation();
        Vec3 pivot = drone.lensPivot();
        Vec3 surface = drone.getBoundingBox().clip(hit, pivot).orElse(pivot);
        Vec3 lens = lens(drone, hit);
        Vec3 from = surface.distanceToSqr(hit) < lens.distanceToSqr(hit) ? surface : lens;
        if (from.distanceToSqr(hit) < 1E-12) return false;
        return BlockGetter.traverseBlocks(from, hit, drone.level(), (level, pos) -> {
            if (!level.getBlockState(pos).isAir()) return null;
            // Ignore the zero-length cells visited at grid corners.
            AABB cell = new AABB(pos).deflate(1E-7);
            return cell.contains(from) || cell.clip(from, hit).isPresent() ? Boolean.TRUE : null;
        }, level -> false);
    }

    boolean loaded(ServerLevel level, int margin) {
        int x0 = (int) Math.floor(Math.min(start.x, end.x) - margin);
        int z0 = (int) Math.floor(Math.min(start.z, end.z) - margin);
        int x1 = (int) Math.floor(Math.max(start.x, end.x) + margin);
        int z1 = (int) Math.floor(Math.max(start.z, end.z) + margin);
        for (int x = x0 >> 4; x <= x1 >> 4; x++) {
            for (int z = z0 >> 4; z <= z1 >> 4; z++) {
                if (!level.getChunkSource().hasChunk(x, z)) {
                    return false;
                }
            }
        }
        return true;
    }

    @Nullable HitResult trace(ServerLevel level, Entity source) {
        HitResult first = level.clipIncludingBorder(new ClipContext(start, end, ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, source));
        Vec3 limit = first.getLocation();
        // Reject overfull queries rather than risk skipping a nearer collision.
        var candidates = new ArrayList<Entity>();
        level.getEntities(ALL, new AABB(start, limit).inflate(0.01), e -> e != source, candidates, MAX_CANDIDATES + 1);
        if (candidates.size() > MAX_CANDIDATES) return null;
        for (Entity entity : candidates) {
            if (!entity.isAlive() || !entity.isPickable() || entity.isSpectator()) continue;
            AABB box = entity.getBoundingBox();
            Vec3 hit = box.contains(start) ? start : box.clip(start, limit).orElse(null);
            if (hit != null && start.distanceToSqr(hit) < start.distanceToSqr(limit)) {
                first = new EntityHitResult(entity, hit);
                limit = hit;
            }
        }
        return first;
    }

    // Uniform disk in the plane normal to the shot. Angular error grows into lateral error at range.
    static LaserRay spread(Vec3 start, Vec3 direction, double radius, double angle) {
        Vec3 side = direction.cross(Math.abs(direction.y) < 0.99 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0)).normalize();
        Vec3 up = direction.cross(side);
        Vec3 aim = direction.add(side.scale(radius * Math.cos(angle))).add(up.scale(radius * Math.sin(angle)));
        return new LaserRay(start, start.add(aim.normalize().scale(ORANGE)));
    }
}
