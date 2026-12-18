package com.blockdrones;

import java.util.UUID;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** Unpowered chassis. LivingEntity supplies gravity, damage, UUID and health persistence. */
public final class DroneEntity extends LivingEntity {
    private static final double BASE_HEALTH = 10.0;
    private static final EntityDataAccessor<Long> NUMBER =
            SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.LONG);
    private @Nullable UUID ownerId;

    DroneEntity(EntityType<? extends DroneEntity> type, Level level) {
        super(type, level);
    }

    static AttributeSupplier.Builder createAttributes() {
        return createLivingAttributes().add(Attributes.MAX_HEALTH, BASE_HEALTH);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(NUMBER, 0L);
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (level() instanceof ServerLevel server && getDroneNumber() == 0) {
            entityData.set(NUMBER, DroneIds.next(server));
        }
    }

    public long getDroneNumber() {
        return entityData.get(NUMBER);
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable("entity.blockdrones.drone.numbered", getDroneNumber());
    }

    void initializeOwner(UUID owner) {
        if (level().isClientSide() || isAddedToLevel() || ownerId != null) {
            throw new IllegalStateException("Ownership must be assigned once before spawning");
        }
        ownerId = owner;
    }

    public boolean isOwnedBy(UUID playerId) {
        return playerId.equals(ownerId);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putLong("DroneNumber", getDroneNumber());
        if (ownerId != null) {
            output.store("DroneOwner", UUIDUtil.CODEC, ownerId);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        // Structure placement strips the original UUID. A copy needs its own display ID too.
        long savedNumber = input.read("UUID", UUIDUtil.CODEC).isPresent() ? input.getLongOr("DroneNumber", 0L) : 0L;
        entityData.set(NUMBER, Math.max(0L, savedNumber));
        ownerId = input.read("DroneOwner", UUIDUtil.CODEC).orElse(null);
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return isAlive();
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return !effect.is(MobEffects.POISON) && !effect.is(MobEffects.HUNGER) && super.canBeAffected(effect);
    }

    @Override
    public void baseTick() {
        super.baseTick();
        if (level() instanceof ServerLevel server && isAlive() && isInWater()) {
            kill(server);
        }
    }

    @Override
    public HumanoidArm getMainArm() {
        return HumanoidArm.RIGHT;
    }
}
