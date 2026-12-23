package com.blockdrones;

import java.util.LinkedHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Owner-issued movement orders. No block data, entity targets or camera angles are transmitted. */
final class FollowTrail {
    private static final int CAPACITY = 192;
    private static final int LIFETIME = 400;
    private record Departure(Vec3 direction, long tick) {}

    // A tread spans two foot heights. Keep one flight point over its high edge, even
    // when stepping up and crossing a block boundary happen in the same tick.
    record Crossing(BlockPos from, BlockPos to, long tick) {
        Vec3 direction() {
            return new Vec3(to.getX() - from.getX(), 0, to.getZ() - from.getZ());
        }
    }

    private final LinkedHashMap<BlockPos, Crossing> stairs = new LinkedHashMap<>();
    private @Nullable BlockPos tread;
    private final LinkedHashMap<BlockPos, Departure> steps = new LinkedHashMap<>();
    private @Nullable ResourceKey<Level> dimension;
    private @Nullable BlockPos last;

    @Nullable Crossing report(ServerPlayer owner, long now) {
        var cell = owner.blockPosition();
        var from = last;
        Crossing crossing = null;
        if (dimension != owner.level().dimension() || from == null || cell.distManhattan(from) > 2) {
            steps.clear();
            stairs.clear();
            tread = null;
            dimension = owner.level().dimension();
        } else if (cell.equals(from)) {
            return null;
        } else {
            boolean horizontal = Math.abs(from.getX() - cell.getX()) + Math.abs(from.getZ() - cell.getZ()) == 1;
            if (horizontal) {
                var next = stairHeight(owner);
                var start = tread != null ? tread : from.above();
                var end = next != null ? next : cell.above();
                stairs.remove(start);
                stairs.remove(end);
                if ((next != null || tread != null) && Math.abs(start.getY() - end.getY()) <= 1) {
                    crossing = new Crossing(start, end, now);
                    stairs.put(start, crossing);
                    if (stairs.size() > CAPACITY) stairs.pollFirstEntry();
                }
                tread = next;
            } else if (from.getX() != cell.getX() || from.getZ() != cell.getZ()) {
                tread = null;
            }
            if (cell.distManhattan(from) == 1) {
                steps.remove(from);
                steps.put(from, new Departure(Vec3.atLowerCornerOf(cell.subtract(from)), now));
                if (steps.size() > CAPACITY) steps.pollFirstEntry();
            }
        }
        // A fresh visit supersedes the choice made on an earlier pass through this fork.
        steps.remove(cell);
        last = cell;
        return crossing;
    }

    // Sample only the surface immediately under the owner's feet. During a descent
    // the player can briefly be airborne over the next tread.
    private static @Nullable BlockPos stairHeight(ServerPlayer player) {
        var pos = BlockPos.containing(player.position().add(0, -1E-5, 0));
        var level = player.level();
        if (level.getBlockState(pos).isAir()) pos = pos.below();
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof StairBlock && state.getValue(StairBlock.HALF) == Half.BOTTOM
                ? pos.above() : null;
    }

    @Nullable Crossing stair(Vec3 point, long now) {
        // The centerline of a double doorway straddles two possible tread columns.
        var cell = BlockPos.containing(point);
        var crossing = stairs.get(cell);
        if (point.x == cell.getX() || point.z == cell.getZ()) {
            var other = stairs.get(point.x == cell.getX() ? cell.west() : cell.north());
            if (other != null && (crossing == null || other.tick > crossing.tick)) crossing = other;
        }
        return crossing != null && now - crossing.tick <= LIFETIME ? crossing : null;
    }

    // In a two-wide elbow the drone straddles two blocks and the player can hug either wall.
    @Nullable Vec3 wideDirection(Vec3 here, Vec3 forward, long now) {
        var feet = here.add(0, -0.25, 0);
        var side = new Vec3(forward.z, 0, -forward.x);
        double x = Math.abs(side.x) == 1 ? 1 : 0.5;
        double z = Math.abs(side.z) == 1 ? 1 : 0.5;
        Departure latest = null;
        for (var pos : BlockPos.betweenClosed(BlockPos.containing(feet.add(-x, 0, -z)),
                BlockPos.containing(feet.add(x - 1E-5, 0, z - 1E-5)))) {
            var step = steps.get(pos);
            if (step != null && now - step.tick <= LIFETIME && step.direction.y == 0
                    && (latest == null || step.tick > latest.tick)) latest = step;
        }
        return latest == null ? null : latest.direction;
    }

    @Nullable Vec3 direction(Vec3 here, long now) {
        var step = steps.get(BlockPos.containing(here.add(0, -0.25, 0)));
        return step != null && now - step.tick <= LIFETIME ? step.direction : null;
    }
}
