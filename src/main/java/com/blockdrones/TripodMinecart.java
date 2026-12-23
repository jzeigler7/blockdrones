package com.blockdrones;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Vanilla rail movement, with a second block of clearance only while occupied. */
public final class TripodMinecart extends AbstractMinecart {
    private boolean blocked;

    TripodMinecart(EntityType<? extends TripodMinecart> type, Level level) {
        super(type, level);
    }

    @Override
    protected Item getDropItem() {
        return Blockdrones.TRIPOD_MINECART_ITEM.get();
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(getDropItem());
    }

    @Override
    public BlockState getDefaultDisplayBlockState() {
        return Blockdrones.TRIPOD.get().defaultBlockState().setValue(BlockStateProperties.OCCUPIED, isVehicle());
    }

    @Override
    public int getDefaultDisplayOffset() {
        return 4;
    }

    Vec3 seat() {
        // Cart origins are already raised by the rail. Put the drone's feet
        // exactly one block above the track, including on a two-high route.
        return position().add(0, useExperimentalMovement(level()) ? 0.9 : 0.9375, 0);
    }

    private static AABB space(Vec3 feet) {
        return AABB.ofSize(feet.add(0, 0.5, 0), 1, 1, 1);
    }

    boolean available(DroneEntity drone) {
        if (!(level() instanceof ServerLevel level) || !isAlive() || isVehicle() || drone.isPassenger()) return false;
        Vec3 plate = seat().add(0, -0.05, 0);
        var sight = new LaserRay(drone.lensPivot(), plate);
        if (!sight.loaded(level, 1)) return false;
        var hit = sight.trace(level, drone);
        if (hit == null || !(hit.getType() == HitResult.Type.MISS
                || hit instanceof EntityHitResult entity && entity.getEntity() == this)) return false;
        var box = space(seat()).deflate(1E-6);
        return box.maxY <= level.getMaxY() + 1 && level.getWorldBorder().isWithinBounds(box)
                && level.noCollision(drone, box, true)
                && level.getEntities(drone, box, e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator()).isEmpty();
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return passenger instanceof DroneEntity drone && drone.position().distanceToSqr(seat()) <= 1E-8 && available(drone);
    }

    @Override
    public Vec3 getPassengerRidingPosition(Entity passenger) {
        return seat();
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return seat();
    }

    @Override
    public void move(MoverType type, Vec3 delta) {
        if (level() instanceof ServerLevel level && getFirstPassenger() instanceof DroneEntity drone) {
            // Vanilla checks only the lower cart. Sweep the rider independently
            // without making the upper half an extra target for attacks on the cart.
            var box = space(seat());
            var allowed = Entity.collideBoundingBox(drone, delta, box, level,
                    level.getEntityCollisions(drone, box.expandTowards(delta)));
            if (allowed.distanceToSqr(delta) > 1E-14) {
                blocked = true;
                delta = allowed;
            }
        }
        super.move(type, delta);
    }

    @Override
    public void tick() {
        Vec3 before = position();
        blocked = false;
        super.tick();
        if (level() instanceof ServerLevel level && getFirstPassenger() instanceof DroneEntity drone) {
            // Slopes and curves also snap the cart to the rail outside move().
            if (!level.noBlockCollision(drone, space(seat()).deflate(1E-6))) {
                setPos(before);
                blocked = true;
            }
            if (blocked) setDeltaMovement(Vec3.ZERO);
        }
    }
}
