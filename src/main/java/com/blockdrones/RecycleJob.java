package com.blockdrones;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.List;

import com.blockdrones.DroneModule.Family;
import com.blockdrones.WallHistory.Cell;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** One carrier works top down and picks up real drops before returning to FOLLOW. */
final class RecycleJob {
    private final List<Cell> claimed;
    private final ArrayDeque<Cell> pending;
    private final Direction face;
    private final boolean recorded;
    private final DropSweep drops = new DropSweep();
    private int attempts, batch, recovered;
    private boolean collecting;

    private RecycleJob(List<Cell> cells, Direction face, boolean recorded) {
        claimed = cells;
        pending = new ArrayDeque<>(cells);
        this.face = face;
        this.recorded = recorded;
    }

    static String assign(ServerPlayer owner, HitResult hit) {
        if (!(hit instanceof BlockHitResult block) || !owner.mayBuild()) return "Aim at a wall";
        var level = owner.level();
        var history = WallHistory.get(level);
        var cells = history.identify(owner, block);
        if (cells.isEmpty()) return "No recognizable wall here";
        if (cells.stream().anyMatch(c -> SquadOrder.claimed(level, c.pos()))) return "Wall already assigned";
        var materials = cells.stream().map(Cell::state).distinct().toList();
        var members = FollowSquads.get(level).available(owner);
        members.removeIf(d -> d.power().estimate(level, d.blockPosition()).freeSlots() == 0
                || !materials.stream().allMatch(state -> !state.requiresCorrectToolForDrops()
                        || DirectiveEquipment.available(d, Family.EXTRACTION, stack -> usable(stack, state))));
        if (members.isEmpty()) return "Need free cargo and a suitable Extraction module";
        var drone = members.stream().min(Comparator.comparingDouble(d -> d.distanceToSqr(block.getLocation()))).orElseThrow();
        cells.sort(Comparator.comparingInt((Cell c) -> c.pos().getY()).reversed()
                .thenComparingDouble(c -> c.pos().distSqr(block.getBlockPos())));
        for (var cell : cells) SquadOrder.claim(level, drone.getUUID(), cell.pos());
        var face = block.getDirection().getAxis().isHorizontal() ? block.getDirection() : owner.getDirection().getOpposite();
        var action = new Maneuver(SquadAction.RCLW, drone.position());
        action.recycling = new RecycleJob(cells, face, history.matches(cells.getFirst(), true));
        SquadOrder.temporary(drone, action, drone.position());
        return "BD-" + drone.getDroneNumber() + "  Recycle " + cells.size() + " blocks";
    }

    void release(DroneEntity drone) {
        for (var cell : claimed) SquadOrder.unclaim((ServerLevel) drone.level(), drone.getUUID(), cell.pos());
    }

    private static boolean usable(ItemStack stack, BlockState state) {
        var tool = LaserHarvest.tool(stack, Family.EXTRACTION, state);
        return tool != null && DroneModule.remaining(stack) >= tool.wear();
    }

    LaserHarvest tool(DroneEntity drone, BlockState state) {
        if (pending.isEmpty() || pending.getFirst().state() != state) return null;
        if (DirectiveEquipment.module(drone, Family.EXTRACTION, stack -> usable(stack, state))) {
            return LaserHarvest.tool(drone.emitter.modules.getItem(Family.EXTRACTION.ordinal()), Family.EXTRACTION, state);
        }
        return state.requiresCorrectToolForDrops() ? null : LaserHarvest.choose(drone.emitter, state);
    }

    void drops(BlockDropsEvent event) {
        if (!pending.isEmpty() && pending.getFirst().pos().equals(event.getPos())) drops.record(event);
    }

    private void advance(SquadOrder order, DroneEntity drone) {
        pending.remove();
        attempts = 0;
        order.goal = drone.position();
    }

    private void approach(SquadOrder order, DroneEntity drone, ServerLevel level, Cell cell) {
        // Try the aimed face first. Use a side lane or the opposite face if obstructed.
        if (++attempts > 200) {
            advance(order, drone);
            return;
        }
        if (attempts != 1 && attempts % 50 != 0) return;
        var side = switch (attempts / 50) {
            case 0 -> face;
            case 1 -> face.getClockWise();
            case 2 -> face.getOpposite();
            default -> face.getCounterClockWise();
        };
        var goal = Vec3.atBottomCenterOf(cell.pos().relative(side, 3).above(2));
        if (SquadOrder.vacant(level, goal) && SquadOrder.approach(drone, goal)) order.goal = goal;
    }

    void tick(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        if (collecting || pending.isEmpty()) {
            if (!drops.collect(order, drone, owner)) return;
            collecting = false;
            batch = 0;
            if (drops.full() || pending.isEmpty()) {
                order.stop(drone, owner, drops.full() ? "Cargo full" : recovered < claimed.size()
                        ? "Removed " + recovered + " of " + claimed.size() + " wall blocks" : null);
                return;
            }
            order.goal = drone.position();
        }
        if (drone.emitter.green > 0) return;
        if (drone.power().estimate(level, drone.blockPosition()).freeSlots() == 0) {
            order.stop(drone, owner, "Cargo full");
            return;
        }
        var cell = pending.getFirst();
        var pos = cell.pos();
        if (!owner.mayBuild() || !level.isLoaded(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !owner.mayInteract(level, pos) || !WallHistory.get(level).matches(cell, recorded)) {
            advance(order, drone);
            return;
        }
        var point = Vec3.atCenterOf(pos);
        var ray = new LaserRay(drone.lensPivot(), point);
        if (!ray.start().closerThan(point, LaserRay.GREEN) || !ray.loaded(level, 1)
                || !(ray.trace(level, drone) instanceof BlockHitResult seen) || seen.getType() != HitResult.Type.BLOCK
                || !seen.getBlockPos().equals(pos) || !LaserRay.hasGap(drone, seen)) {
            approach(order, drone, level, cell);
            return;
        }
        order.goal = drone.position();
        if (level.getBlockState(pos) != cell.state()) {
            advance(order, drone);
            return;
        }
        if (!drone.turn(point.subtract(drone.lensPivot()), 1)) return;
        var result = drone.emitter.harvest(drone, owner, point, pos);
        if (result == LaserEmitter.Result.HARVESTED) {
            order.progress();
            recovered++;
            collecting = ++batch >= 24 || drops.needsPickup(drone, owner);
        } else if (result == LaserEmitter.Result.MISSING || result == LaserEmitter.Result.WORN) {
            pending.clear();
            return;
        }
        advance(order, drone);
    }
}
