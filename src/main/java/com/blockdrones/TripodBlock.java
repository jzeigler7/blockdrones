package com.blockdrones;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jspecify.annotations.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class TripodBlock extends Block {
    // Three splayed feet, telescoping struts and a full-height docking plate.
    private static final VoxelShape SHAPE = Shapes.or(
            box(3, 14, 3, 13, 16, 13), box(5, 9, 5, 11, 14, 11),
            box(3, 4, 5, 7, 10, 8), box(9, 4, 5, 13, 10, 8), box(7, 4, 8, 9, 10, 13),
            box(1, 0, 3, 5, 4, 7), box(11, 0, 3, 15, 4, 7), box(6, 0, 11, 10, 4, 16));

    TripodBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.OCCUPIED, false));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.OCCUPIED);
    }

    // Render a docked seat with the chassis. Only change the block model on transitions.
    static void attach(ServerLevel level, DroneEntity drone) {
        if (!supports(drone)) return;
        var pos = drone.blockPosition().below();
        var state = level.getBlockState(pos);
        if (state.is(Blockdrones.TRIPOD.get()) && !state.getValue(BlockStateProperties.OCCUPIED)) {
            level.setBlock(pos, state.setValue(BlockStateProperties.OCCUPIED, true), Block.UPDATE_CLIENTS);
            level.scheduleTick(pos, state.getBlock(), 5);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.getEntitiesOfClass(DroneEntity.class, new AABB(pos.above()),
                drone -> drone.isAlive() && supports(drone)).isEmpty()) {
            level.scheduleTick(pos, this, 5);
        } else {
            level.setBlock(pos, state.setValue(BlockStateProperties.OCCUPIED, false), Block.UPDATE_CLIENTS);
        }
    }

    static @Nullable BlockPos deploy(DroneEntity drone, ServerPlayer owner, int radius) {
        var level = (ServerLevel) drone.level();
        var cargo = drone.power().inventory();
        int slot = 0;
        while (slot < cargo.getContainerSize() && !cargo.getItem(slot).is(Blockdrones.TRIPOD_ITEM.get())) slot++;
        if (slot == cargo.getContainerSize() || owner.level() != level || !drone.canOpen(owner)
                || !EventHooks.canEntityGrief(level, drone)) return null;

        var origin = drone.blockPosition();
        BlockPos best = null;
        double distance = Double.POSITIVE_INFINITY;
        Vec3 eye = drone.lensPivot();
        for (var pos : BlockPos.betweenClosed(origin.offset(-radius, -radius, -radius),
                origin.offset(radius, radius, radius))) {
            var floor = pos.below();
            var surface = Vec3.atBottomCenterOf(pos);
            double d = eye.distanceToSqr(surface);
            if (d >= distance || eye.y <= surface.y || !level.isInWorldBounds(pos.above())
                    || !level.isInWorldBounds(floor) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.isLoaded(pos) || !level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())
                    || !level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) continue;
            var ray = new LaserRay(eye, surface.add(0, -0.01, 0));
            if (!ray.loaded(level, 1) || !(ray.trace(level, drone) instanceof BlockHitResult hit)
                    || hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(floor)
                    || hit.getDirection() != Direction.UP || !owner.mayInteract(level, floor)
                    || !owner.mayInteract(level, pos)) continue;
            var space = new AABB(pos).expandTowards(0, 1, 0).deflate(1E-5);
            if (drone.getBoundingBox().intersects(new AABB(pos).deflate(1E-5))
                    || !level.noCollision(drone, space) || !level.getEntities(drone, space,
                    e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator()).isEmpty()) continue;
            best = pos.immutable();
            distance = d;
        }
        if (best == null) return null;
        return DronePlacement.place(drone, slot, best, Blockdrones.TRIPOD.get().defaultBlockState(), Direction.UP)
                ? best : null;
    }

    static boolean supports(DroneEntity drone) {
        BlockPos plate = BlockPos.containing(drone.getX(), drone.getY() - 1E-5, drone.getZ());
        return Math.abs(drone.getY() - (plate.getY() + 1)) < 1E-5
                && Math.abs(drone.getX() - plate.getX() - 0.5) <= 5.0 / 16
                && Math.abs(drone.getZ() - plate.getZ() - 0.5) <= 5.0 / 16
                && drone.level().isLoaded(plate) && drone.level().getBlockState(plate).is(Blockdrones.TRIPOD.get());
    }
}
