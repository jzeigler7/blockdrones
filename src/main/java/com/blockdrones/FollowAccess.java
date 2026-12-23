package com.blockdrones;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Temporarily stow a passage obstruction. The level owns the repair even if the squad leaves. */
final class FollowAccess extends SavedData {
    private static final int LIMIT = 128;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;

    private record Opening(BlockPos base, List<BlockState> blocks, long due) {
        static final Codec<Opening> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("base").forGetter(Opening::base),
                BlockState.CODEC.listOf(1, 2).fieldOf("blocks").forGetter(Opening::blocks),
                Codec.LONG.fieldOf("due").forGetter(Opening::due)).apply(i, Opening::new));

        boolean restore(ServerLevel level, long now) {
            if (now < due || !level.hasChunkAt(base)) return false;
            var bounds = new AABB(base).expandTowards(0, blocks.size() - 1, 0);
            if (!level.getEntities((Entity) null, bounds, e -> e.isAlive() && !e.isSpectator()).isEmpty()) return false;
            for (int i = 0; i < blocks.size(); i++) {
                var current = level.getBlockState(base.above(i));
                // A later player edit takes precedence. Never overwrite it.
                if (!current.isAir() && current != blocks.get(i)) return true;
            }
            if (!blocks.getFirst().canSurvive(level, base)) return false;
            for (int i = 0; i < blocks.size(); i++) {
                var pos = base.above(i);
                if (level.getBlockState(pos) != blocks.get(i) && !level.setBlock(pos, blocks.get(i), FLAGS)) return false;
            }
            return true;
        }
    }

    static final SavedDataType<FollowAccess> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "follow_access"), () -> new FollowAccess(List.of()),
            Opening.CODEC.listOf(0, LIMIT).fieldOf("openings").codec().xmap(FollowAccess::new, data -> data.openings));
    private final List<Opening> openings;

    private FollowAccess(List<Opening> saved) {
        openings = new ArrayList<>(saved);
    }

    static void tick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % 5 == 0) {
            repair(level, level.getGameTime());
        }
    }

    static void repair(ServerLevel level, long now) {
        var data = level.getDataStorage().get(TYPE);
        if (data != null && data.openings.removeIf(opening -> opening.restore(level, now))) data.setDirty();
    }

    // Only the next committed flight cell can request access. Side probes never change blocks.
    static boolean panel(DroneEntity drone, ServerPlayer owner, Vec3 next) {
        var level = owner.level();
        var pos = BlockPos.containing(next.add(0, 0.5, 0));
        if (!level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof TrapDoorBlock && state.is(BlockTags.WOODEN_TRAPDOORS)) {
            return stow(drone, owner, pos, List.of(state));
        }
        if (!DoorBlock.isWoodenDoor(state)) return false;
        var base = state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        var lower = state.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
        return stow(drone, owner, base, List.of(lower, lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER)));
    }

    static boolean breach(DroneEntity drone, ServerPlayer owner, Vec3 next) {
        var level = owner.level();
        var pos = BlockPos.containing(next);
        var emitter = drone.emitter;
        if (emitter.aim > 0 || emitter.green > 0 || !level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        // A low opening or a panel is never a reason to cut into the wall.
        if (!TunnelSeal.buildingBlock(state.getBlock().asItem().getDefaultInstance())
                || !state.isCollisionShapeFullBlock(level, pos)
                || !level.getBlockState(pos.below()).isCollisionShapeFullBlock(level, pos.below())) return false;
        var pivot = drone.lensPivot();
        var point = Vec3.atCenterOf(pos).with(Direction.Axis.Y, pivot.y);
        var ray = new LaserRay(pivot, point);
        if (!ray.loaded(level, 1) || drone.turnTicks(point.subtract(pivot)) != 0
                || !(ray.trace(level, drone) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || hit.isWorldBorderHit() || !hit.getBlockPos().equals(pos) || !LaserRay.hasGap(drone, hit)) return false;
        var harvest = LaserHarvest.choose(emitter, state);
        if (!DroneModule.Family.EXTRACTION.accepts(harvest.module())
                || DroneModule.remaining(harvest.module()) < harvest.wear()
                || !stow(drone, owner, pos, List.of(state))) return false;
        DroneModule.spend(harvest.module(), harvest.wear());
        emitter.modules.setChanged();
        emitter.green = harvest.cooldown();
        LaserSounds.fire(drone, LaserEmitter.Mode.HARVEST);
        PacketDistributor.sendToPlayersTrackingEntity(drone, new LaserPackets.Beam(
                LaserRay.lens(drone, point), hit.getLocation(), LaserPackets.Color.GREEN, drone.getId(), Vec3.ZERO));
        return true;
    }

    private static boolean stow(DroneEntity drone, ServerPlayer owner, BlockPos base, List<BlockState> blocks) {
        var level = owner.level();
        if (drone.level() != level || !drone.canManage(owner) || !drone.following() || !drone.power().enabled()
                || !owner.mayBuild() || !EventHooks.canEntityGrief(level, drone)) return false;
        var data = level.getDataStorage().computeIfAbsent(TYPE);
        if (data.openings.size() >= LIMIT) return false;
        for (int i = 0; i < blocks.size(); i++) {
            var pos = base.above(i);
            var state = blocks.get(i);
            if (!drone.position().closerThan(Vec3.atCenterOf(pos), 2) || !level.getWorldBorder().isWithinBounds(pos)
                    || level.getBlockState(pos) != state || state.hasBlockEntity() || !state.getFluidState().isEmpty()
                    || state.getValueOrElse(BlockStateProperties.POWERED, false)
                    || !owner.mayInteract(level, pos) || !state.canEntityDestroy(level, pos, drone)
                    || !EventHooks.onEntityDestroyBlock(drone, pos, state)
                    || CommonHooks.fireBlockBreak(level, owner.gameMode.getGameModeForPlayer(), owner, pos, state).isCanceled()) {
                return false;
            }
        }
        for (int i = 0; i < blocks.size(); i++) {
            if (level.getBlockState(base.above(i)) != blocks.get(i)) return false;
        }
        data.openings.add(new Opening(base.immutable(), blocks, level.getGameTime() + 30));
        data.setDirty();
        for (int i = blocks.size() - 1; i >= 0; i--) {
            if (!level.setBlock(base.above(i), Blocks.AIR.defaultBlockState(), FLAGS)) return false;
        }
        return true;
    }
}
