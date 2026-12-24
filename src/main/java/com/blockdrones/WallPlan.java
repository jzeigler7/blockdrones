package com.blockdrones;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Ground strokes are sampled by the server. Only a release commits resources. */
public final class WallPlan {
    public static final int MAX_COLUMNS = 48;
    public static final int MAX_TICKS = 200;
    static final int HEIGHT = 3;
    // Allow the front row to work across the 64-block command radius.
    static final double RANGE = 72;

    static final class Stroke {
        private final LinkedHashSet<BlockPos> bases = new LinkedHashSet<>();
        private final SquadAction action;
        private final int start;
        private final int slot;
        private final ResourceKey<Level> dimension;
        private BlockPos last;
        private boolean broken;

        Stroke(ServerPlayer owner, SquadAction action) {
            this.action = action;
            start = owner.tickCount;
            dimension = owner.level().dimension();
            slot = owner.getInventory().getSelectedSlot();
        }

        boolean valid(ServerPlayer owner, SquadAction held) {
            return action == held && owner.getInventory().getSelectedSlot() == slot
                    && owner.level().dimension() == dimension && owner.tickCount - start <= MAX_TICKS
                    && owner.containerMenu == owner.inventoryMenu && owner.isAlive() && !owner.isSpectator();
        }

        void sample(ServerPlayer owner, SquadCommand target) {
            if (bases.size() >= MAX_COLUMNS) return;
            var hit = target.pick(owner);
            if (!(hit instanceof BlockHitResult terrain) || terrain.getDirection() != Direction.UP
                    || !ground(owner, terrain.getBlockPos())) {
                broken = true;
                last = null;
                return;
            }
            var next = terrain.getBlockPos();
            if (last != null && !last.equals(next) && connects(last, next)) {
                for (var pos : line(last, next)) {
                    if (bases.size() == MAX_COLUMNS) return;
                    if (!bases.contains(pos) && visible(owner, pos)) bases.add(pos);
                }
            }
            last = next;
            if (bases.size() < MAX_COLUMNS) bases.add(next);
        }

        String finish(ServerPlayer owner, SquadCommand target) {
            if (DefenseShell.active(owner) && action == SquadAction.SHEL) return DefenseShell.release(owner);
            if (target.pick(owner) instanceof EntityHitResult hit && hit.getEntity() instanceof DroneEntity drone
                    && DefenseShell.click(owner, drone)) return "Shell released";
            if (bases.size() > 1) return assign(owner, List.copyOf(bases));
            if (action == SquadAction.SHEL) return Maneuver.activate(owner, action, target);
            if (broken || last == null) return "Aim at solid ground at least four blocks away";
            return centered(owner, last);
        }
    }

    public static boolean connects(BlockPos from, BlockPos to) {
        return from.getY() == to.getY() && from.distManhattan(to) <= 16;
    }

    // Visit edge-neighbors on both axes so diagonal strokes do not leave corner gaps.
    public static List<BlockPos> line(BlockPos a, BlockPos b) {
        var cells = new ArrayList<BlockPos>();
        int dx = b.getX() - a.getX(), dz = b.getZ() - a.getZ();
        int x = 0, z = 0;
        cells.add(a);
        while ((x != dx || z != dz) && cells.size() < MAX_COLUMNS) {
            if (z == dz || x != dx && (2 * Math.abs(x) + 1) * Math.abs(dz) <= (2 * Math.abs(z) + 1) * Math.abs(dx)) {
                x += Integer.signum(dx);
            } else z += Integer.signum(dz);
            cells.add(a.offset(x, 0, z));
        }
        return cells;
    }

    static int supplies(DroneEntity drone) {
        var cargo = drone.power().inventory();
        int blocks = 0;
        for (int i = 0; i < cargo.getContainerSize(); i++) {
            var stack = cargo.getItem(i);
            if (TunnelSeal.buildingBlock(stack)) blocks += stack.getCount();
        }
        return blocks;
    }

    static String tap(ServerPlayer owner, HitResult hit) {
        if (!(hit instanceof BlockHitResult block) || block.getDirection() != Direction.UP
                || !ground(owner, block.getBlockPos())) return "Aim at solid ground at least four blocks away";
        return centered(owner, block.getBlockPos());
    }

    private static String centered(ServerPlayer owner, BlockPos center) {
        var side = owner.getDirection().getClockWise();
        return assign(owner, List.of(center, center.relative(side), center.relative(side.getOpposite())));
    }

    private static boolean ground(ServerPlayer owner, BlockPos pos) {
        var level = owner.level();
        var top = Vec3.atBottomCenterOf(pos.above());
        return owner.mayBuild() && owner.position().distanceTo(top) >= 4
                && owner.getEyePosition().distanceTo(top) <= FollowCommand.RANGE
                && level.isLoaded(pos) && level.getWorldBorder().isWithinBounds(pos)
                && owner.mayInteract(level, pos) && level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP);
    }

    private static boolean visible(ServerPlayer owner, BlockPos pos) {
        if (!ground(owner, pos)) return false;
        var ray = new LaserRay(owner.getEyePosition(), Vec3.atBottomCenterOf(pos.above()).add(0, -0.001, 0));
        return ray.loaded(owner.level(), 0) && ray.trace(owner.level(), owner) instanceof BlockHitResult b
                && b.getType() == HitResult.Type.BLOCK && b.getBlockPos().equals(pos);
    }

    // The stroke owns the claims. If one builder loses its lane or its cargo,
    // another can complete that column without placing or paying twice.
    private final UUID id = UUID.randomUUID();
    private final Set<UUID> builders = new HashSet<>();
    private final List<Column> columns = new ArrayList<>();
    private int placed;
    private int requested;

    private static final class Column {
        final BlockPos base;
        final int depth;
        final Set<UUID> blocked = new HashSet<>();
        int height;
        UUID builder;
        TunnelSeal placement;

        Column(BlockPos base, BlockPos origin) {
            this.base = base;
            depth = Math.max(Math.abs(base.getX() - origin.getX()), Math.abs(base.getZ() - origin.getZ()));
        }

        void reset() {
            builder = null;
            placement = null;
        }
    }

    private static String assign(ServerPlayer owner, List<BlockPos> bases) {
        var level = owner.level();
        var plan = new WallPlan();
        for (var base : bases) {
            if (visible(owner, base) && !SquadOrder.claimed(level, base)) {
                plan.columns.add(new Column(base, owner.blockPosition()));
            }
        }
        if (plan.columns.isEmpty()) return "No visible unclaimed building site";
        plan.columns.sort(Comparator.comparingInt((Column column) -> column.depth).reversed());
        var members = FollowSquads.get(level).available(owner);
        members.removeIf(d -> supplies(d) == 0 || d.power().estimate(level, d.blockPosition())
                .hoverTicks(d.power().remaining()) < 4);
        members.sort(Comparator.comparingDouble((DroneEntity d) -> d.distanceToSqr(owner))
                .thenComparingLong(DroneEntity::getDroneNumber));
        var obstructed = new ArrayList<DroneEntity>();
        int limit = Math.min(8, plan.columns.size());
        for (var drone : members) {
            if (plan.builders.size() >= limit) break;
            var ray = new LaserRay(drone.lensPivot(), Vec3.atCenterOf(plan.columns.getFirst().base.above()));
            var hit = ray.loaded(level, 1) ? ray.trace(level, drone) : null;
            if (hit != null && hit.getType() == HitResult.Type.MISS) plan.enlist(drone, drone.position());
            else obstructed.add(drone);
        }
        // A centered follower can lift over its owner's head in the same slot.
        for (var drone : obstructed) {
            if (plan.builders.size() >= limit) break;
            if (FollowFlight.clear(drone, level, new Vec3(0, 1.25, 0))) {
                plan.enlist(drone, drone.position().add(0, 1.25, 0));
            }
        }
        if (plan.builders.isEmpty()) return "Need FOLLOW cargo blocks and a clear lane";
        plan.columns.removeIf(c -> !SquadOrder.claim(level, plan.id, c.base));
        plan.requested = plan.columns.size() * HEIGHT;
        return "Cover  " + plan.columns.size() + " columns";
    }

    private void enlist(DroneEntity drone, Vec3 goal) {
        builders.add(drone.getUUID());
        var task = new Maneuver(SquadAction.WALL, goal);
        task.wall = this;
        SquadOrder.temporary(drone, task, goal);
    }

    void release(DroneEntity drone) {
        builders.remove(drone.getUUID());
        for (var column : columns) {
            if (drone.getUUID().equals(column.builder)) column.reset();
            if (builders.isEmpty()) SquadOrder.unclaim((ServerLevel) drone.level(), id, column.base);
        }
    }

    private Column next(UUID builder) {
        // Finish each distant row before raising a nearer row across its beams.
        Column free = null;
        for (var column : columns) {
            if (column.depth != columns.getFirst().depth) break;
            if (builder.equals(column.builder)) return column;
            if (free == null && column.builder == null && !column.blocked.contains(builder)) free = column;
        }
        return free;
    }

    void build(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        if (!owner.mayBuild() || supplies(drone) == 0 || columns.isEmpty()) {
            order.stop(drone, owner, builders.size() == 1 && placed < requested
                    ? "Cover stopped at " + placed + " / " + requested + " blocks" : null);
            return;
        }
        if (!drone.position().closerThan(order.goal, 0.01)) return;
        var column = next(drone.getUUID());
        if (column == null) {
            column = columns.getFirst();
            if (!column.blocked.containsAll(builders)) return;
        } else {
            var cell = column.base.above(column.height + 1);
            if (!owner.getBoundingBox().inflate(1).intersects(new AABB(cell))
                    && level.isLoaded(cell) && level.isEmptyBlock(cell)
                    && level.getBlockState(cell.below()).isFaceSturdy(level, cell.below(), Direction.UP)) {
                column.builder = drone.getUUID();
                if (column.placement == null) column.placement = new TunnelSeal(drone, cell, null);
                if (column.placement.place(drone, owner, RANGE)) return;
                column.reset();
                if (level.isEmptyBlock(cell)) {
                    column.blocked.add(drone.getUUID());
                    if (!column.blocked.containsAll(builders)) return;
                } else {
                    placed++;
                    column.blocked.clear();
                    if (++column.height < HEIGHT) return;
                }
            }
        }
        SquadOrder.unclaim(level, id, column.base);
        columns.remove(column);
    }
}
