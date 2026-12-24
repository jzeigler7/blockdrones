package com.blockdrones;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Actual red placements, per dimension. A shared face alone never joins distinct orders. */
final class WallHistory extends SavedData {
    private static final int LIMIT = 65536;
    private static final int MAX_WALL = WallPlan.MAX_COLUMNS * 32;
    record Cell(BlockPos pos, BlockState state, UUID wall, UUID owner) {
        static final Codec<Cell> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Cell::pos),
                BlockState.CODEC.fieldOf("state").forGetter(Cell::state),
                UUIDUtil.CODEC.fieldOf("wall").forGetter(Cell::wall),
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Cell::owner)).apply(i, Cell::new));
    }

    static final SavedDataType<WallHistory> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "walls"), () -> new WallHistory(List.of()),
            Cell.CODEC.listOf(0, LIMIT).fieldOf("cells").codec().xmap(WallHistory::new, data -> List.copyOf(data.cells.values())));
    private final LinkedHashMap<BlockPos, Cell> cells = new LinkedHashMap<>();

    private final Map<UUID, LinkedHashSet<BlockPos>> walls = new HashMap<>();

    private WallHistory(List<Cell> saved) {
        for (var cell : saved) remember(cell);
    }

    private void remember(Cell cell) {
        forget(cell.pos);
        cells.put(cell.pos, cell);
        walls.computeIfAbsent(cell.wall, key -> new LinkedHashSet<>()).add(cell.pos);
        if (cells.size() > LIMIT) forget(cells.firstEntry().getKey());
    }

    private void forget(BlockPos pos) {
        var old = cells.remove(pos);
        if (old == null) return;
        var group = walls.get(old.wall);
        group.remove(pos);
        if (group.isEmpty()) walls.remove(old.wall);
        setDirty();
    }

    static WallHistory get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    void placed(ServerPlayer owner, UUID id, BlockPos pos, BlockState state) {
        var cell = new Cell(pos.immutable(), state, id, owner.getUUID());
        remember(cell);
        setDirty();
    }

    static void removed(BlockDropsEvent event) {
        if (event.getLevel().getBlockState(event.getPos()) != event.getState()) {
            forget(event.getLevel(), event.getPos());
        }
    }

    // Creative removal can bypass drops. A new placement in the same space
    // must never inherit the previous owner's record, even for identical stone.
    static void replaced(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getBlockSnapshot().getState().isAir()) {
            forget(level, event.getPos());
        }
    }

    private static void forget(ServerLevel level, BlockPos pos) {
        var history = level.getDataStorage().get(TYPE);
        if (history != null) history.forget(pos);
    }

    boolean sameWall(ServerPlayer owner, BlockPos a, BlockPos b) {
        var first = cells.get(a);
        var second = cells.get(b);
        return first != null && second != null && first.wall.equals(second.wall)
                && first.owner.equals(owner.getUUID()) && first.owner.equals(second.owner);
    }

    boolean matches(Cell cell, boolean recorded) {
        return recorded ? cell.equals(cells.get(cell.pos)) : !cells.containsKey(cell.pos);
    }

    List<Cell> identify(ServerPlayer owner, BlockHitResult hit) {
        var first = cells.get(hit.getBlockPos());
        if (first == null) return olderPanel(owner, hit);
        if (!first.owner.equals(owner.getUUID()) || owner.level().getBlockState(first.pos) != first.state) return List.of();
        // A delayed middle column or a hole must not split one stroke into
        // click-dependent fragments. Look up the paid placements, never flood
        // into neighboring terrain. Workers still verify each individual cut.
        var result = new ArrayList<Cell>();
        for (var pos : walls.get(first.wall)) {
            var cell = cells.get(pos);
            if (first.owner.equals(cell.owner)) result.add(cell);
            if (result.size() >= MAX_WALL) break;
        }
        return result;
    }

    // Older saves have no placement records. Accept only a whole, visible,
    // freestanding rectangular face with a clear top, clear ends and solid footing.
    private List<Cell> olderPanel(ServerPlayer owner, BlockHitResult hit) {
        var eye = owner.getEyePosition();
        var pos = hit.getBlockPos();
        // Infer the broad face from the panel itself. The click can land on
        // its top or either end, even when looking along it at a steep angle.
        for (var face : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST}) {
            var normal = face.getUnitVec3();
            if (eye.subtract(Vec3.atCenterOf(pos)).dot(normal) <= 0.5 || !exposed(owner.level(), pos, face)) continue;
            var panel = olderPanel(owner, hit, face);
            if (!panel.isEmpty()) return panel;
        }
        return List.of();
    }

    private List<Cell> olderPanel(ServerPlayer owner, BlockHitResult hit, Direction face) {
        var level = owner.level();
        var side = face.getClockWise();
        var bottom = hit.getBlockPos();
        while (bottom.getY() > hit.getBlockPos().getY() - 31 && exposed(level, bottom.below(), face)) {
            bottom = bottom.below();
        }
        var start = bottom;
        for (int i = 1; i < WallPlan.MAX_COLUMNS && exposed(level, start.relative(side, -1), face); i++) {
            start = start.relative(side, -1);
        }
        int width = 0, height = 0;
        while (width < WallPlan.MAX_COLUMNS && exposed(level, start.relative(side, width), face)) width++;
        while (height < 32 && exposed(level, bottom.above(height), face)) height++;
        if (width < 2 || height < 2 || width * height > 192) return List.of();
        var panel = new ArrayList<Cell>();
        var id = UUID.randomUUID();
        for (int x = 0; x < width; x++) {
            var base = start.relative(side, x);
            if (!level.isEmptyBlock(base.above(height))
                    || !level.getBlockState(base.below()).isFaceSturdy(level, base.below(), Direction.UP)) return List.of();
            for (int y = 0; y < height; y++) {
                var pos = base.above(y);
                if (!exposed(level, pos, face) || x == 0 && !level.isEmptyBlock(pos.relative(side, -1))
                        || x == width - 1 && !level.isEmptyBlock(pos.relative(side))) return List.of();
                // Aim just inside the visible surface. A ray to the center can
                // cross another cell of this same panel at grazing angles.
                var ray = new LaserRay(owner.getEyePosition(), Vec3.atCenterOf(pos).add(face.getUnitVec3().scale(0.49999)));
                if (!ray.start().closerThan(ray.end(), FollowCommand.RANGE) || !ray.loaded(level, 1)
                        || !(ray.trace(level, owner) instanceof BlockHitResult seen)
                        || seen.getType() != HitResult.Type.BLOCK || !seen.getBlockPos().equals(pos)
                        || !owner.mayInteract(level, pos)) return List.of();
                var state = level.getBlockState(pos);
                if (!WallPlan.suitable(state.getBlock().asItem().getDefaultInstance()) || state.hasBlockEntity()) return List.of();
                panel.add(new Cell(pos, state, id, owner.getUUID()));
            }
        }
        if (panel.stream().noneMatch(cell -> cell.pos.equals(hit.getBlockPos()))) return List.of();
        return panel;
    }

    private boolean exposed(ServerLevel level, BlockPos pos, Direction face) {
        return !cells.containsKey(pos) && level.isInWorldBounds(pos) && level.getWorldBorder().isWithinBounds(pos)
                && level.isAreaLoaded(pos, 1) && !level.isEmptyBlock(pos)
                && level.isEmptyBlock(pos.relative(face)) && level.isEmptyBlock(pos.relative(face.getOpposite()));
    }
}
