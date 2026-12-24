package com.blockdrones;

import java.util.Comparator;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The first site is selected by the player. Further sites must be seen from the worker. */
final class PlantJob {
    private static final List<BlockPos> SQUARE = List.of(BlockPos.ZERO, new BlockPos(1, 0, 0),
            new BlockPos(0, 0, 1), new BlockPos(1, 0, 1));
    private final BlockPos origin;
    private final boolean many;
    private BlockPos site;
    private Block planted;
    private int cursor, plantedHere, meals, stuck;
    private boolean searching;

    private PlantJob(BlockPos site, boolean many) {
        origin = this.site = site;
        this.many = many;
    }

    static int slot(DroneEntity drone) {
        var cargo = drone.power().inventory();
        for (int i = 0; i < cargo.getContainerSize(); i++) {
            if (cargo.getItem(i).getItem() instanceof BlockItem item && item.getBlock() instanceof SaplingBlock) return i;
        }
        return -1;
    }

    static String assign(ServerPlayer owner, SquadCommand command) {
        var hit = command.pick(owner);
        if (hit instanceof EntityHitResult contact && contact.getEntity() instanceof DroneEntity guard
                && DefenseShell.click(owner, guard)) return "Shell released";
        if (!(hit instanceof BlockHitResult soil) || soil.getDirection() != Direction.UP) return "Aim at soil";
        var job = new PlantJob(soil.getBlockPos().above(), command.gesture() == SquadCommand.HOLD);
        var candidates = FollowSquads.get(owner.level()).available(owner);
        candidates.sort(Comparator.comparingDouble(d -> d.distanceToSqr(owner)));
        for (var drone : candidates) {
            int slot = slot(drone);
            if (slot < 0 || !job.valid(drone, owner, job.site, slot)) continue;
            var goal = job.hover(drone, owner.level(), job.site);
            if (goal == null || !SquadOrder.claim(owner.level(), drone.getUUID(), job.site)) continue;
            var action = new Maneuver(SquadAction.PLNT, goal);
            action.planting = job;
            SquadOrder.temporary(drone, action, goal);
            return "BD-" + drone.getDroneNumber() + "  Plant saplings";
        }
        return "Need a sapling carrier and clear soil";
    }

    private boolean valid(DroneEntity drone, ServerPlayer owner, BlockPos pos, int slot) {
        var level = owner.level();
        if (!Cultivation.permitted(drone, owner, pos) || !level.isEmptyBlock(pos)
                || !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).expandTowards(0, 2, 0),
                        e -> e.isAlive() && !e.isSpectator()).isEmpty()) return false;
        var item = (BlockItem) drone.power().inventory().getItem(slot).getItem();
        return item.getBlock().defaultBlockState().canSurvive(level, pos);
    }

    private Vec3 hover(DroneEntity drone, ServerLevel level, BlockPos pos) {
        // Keep the worker to the side of a growing trunk.
        Vec3 closest = null;
        for (var side : Direction.Plane.HORIZONTAL) {
            var goal = Vec3.atBottomCenterOf(pos.relative(side, 4).above(2));
            if (closest != null && drone.position().distanceToSqr(goal) >= drone.position().distanceToSqr(closest)) continue;
            var box = drone.getBoundingBox().move(goal.subtract(drone.position())).deflate(1E-6);
            if (new LaserRay(drone.position(), goal).loaded(level, 1) && level.getWorldBorder().isWithinBounds(box)
                    && level.noCollision(drone, box) && !level.containsAnyLiquid(box)) closest = goal;
        }
        return closest;
    }

    void release(DroneEntity drone) {
        SquadOrder.unclaim((ServerLevel) drone.level(), drone.getUUID(), site);
    }

    private void next(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        release(drone);
        if (!many || slot(drone) < 0) order.stop(drone, owner, null);
        else searching = true;
    }

    private void search(SquadOrder order, DroneEntity drone, ServerPlayer owner, int slot) {
        var level = owner.level();
        // Probe eight lines of sight per tick on a six-block grid around the first site.
        for (int i = 0; i < 8 && cursor < 81; i++, cursor++) {
            int x = cursor % 9, z = cursor / 9;
            x = (x % 2 == 0 ? -1 : 1) * ((x + 1) / 2);
            z = (z % 2 == 0 ? -1 : 1) * ((z + 1) / 2);
            var target = origin.offset(x * 6, 0, z * 6);
            if (target.equals(origin)) continue;
            var end = Vec3.atBottomCenterOf(target).add(0, -0.01, 0);
            var ray = new LaserRay(drone.lensPivot(), end);
            if (!drone.position().closerThan(end, FollowSquads.SIGHT) || !ray.loaded(level, 1)
                    || !(ray.trace(level, drone) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                    || hit.getDirection() != Direction.UP) continue;
            var candidate = hit.getBlockPos().above();
            if (!valid(drone, owner, candidate, slot)) continue;
            var hover = hover(drone, level, candidate);
            if (hover == null || !SquadOrder.claim(level, drone.getUUID(), candidate)) continue;
            site = candidate;
            cursor++;
            planted = null;
            plantedHere = meals = stuck = 0;
            searching = false;
            order.goal = hover;
            return;
        }
        if (cursor >= 81) order.stop(drone, owner, "No more visible planting sites");
    }

    void tick(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        int slot = slot(drone);
        if (searching) {
            if (slot < 0) order.stop(drone, owner, null);
            else search(order, drone, owner, slot);
            return;
        }
        if (!drone.position().closerThan(order.goal, 0.01)) {
            if (++stuck > 220) next(order, drone, owner);
            return;
        }
        if (planted == null || many && square() && plantedHere < 4) {
            if (slot < 0) {
                next(order, drone, owner);
                return;
            }
            var block = ((BlockItem) drone.power().inventory().getItem(slot).getItem()).getBlock();
            var pos = site.offset(SQUARE.get(plantedHere));
            if (planted != null && planted != block || !valid(drone, owner, pos, slot)) {
                next(order, drone, owner);
                return;
            }
            if (!Cultivation.aim(drone, pos)) return;
            if (!Cultivation.place(drone, owner, pos, block.defaultBlockState(), slot)) {
                next(order, drone, owner);
                return;
            }
            planted = block;
            plantedHere++;
            order.progress();
            return;
        }
        if (level.isLoaded(site) && level.getBlockState(site).is(planted) && meals < 16
                && (!square() || plantedHere == 4)) {
            if (!Cultivation.aim(drone, site)) return;
            meals++;
            if (Cultivation.fertilize(drone, owner, site)) return;
        }
        next(order, drone, owner);
    }

    private boolean square() {
        return planted == Blocks.DARK_OAK_SAPLING || planted == Blocks.PALE_OAK_SAPLING;
    }
}
