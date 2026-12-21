package com.blockdrones;

import java.util.UUID;

import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.jspecify.annotations.Nullable;

/** Universal chassis. LivingEntity supplies unpowered travel, damage, UUID and health persistence. */
public final class DroneEntity extends LivingEntity {
    private static final double BASE_HEALTH = 10.0;
    private static final double IMPULSE_RETENTION = 0.6;
    private static final EntityDataAccessor<Long> NUMBER =
            SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> HUE =
            SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> SHELL =
            SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> FUEL_LIGHT =
            SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> SPACE_LIGHT =
            SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.BYTE);
    private @Nullable UUID ownerId;
    private final DronePower power = new DronePower();
    private final SimpleContainer armor = new SimpleContainer(1);
    private @Nullable Vec3 pendingBlast;
    private @Nullable Direction flight;
    private double distanceLeft;
    private boolean fast;
    private Vec3 previousTrackingPosition = Vec3.ZERO;
    private boolean wasMoving;
    private boolean justStopped;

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
        data.define(HUE, -1);
        data.define(SHELL, (byte) -1);
        data.define(FUEL_LIGHT, (byte) 0);
        data.define(SPACE_LIGHT, (byte) 0);
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (level() instanceof ServerLevel server) {
            previousTrackingPosition = trackingPosition();
            // One player per faction. Send only a stable hue until factions have explicit colors.
            entityData.set(HUE, ownerId == null ? -1 : Math.floorMod(ownerId.hashCode(), 360));
            refreshAppearance(server);
            if (getDroneNumber() == 0) {
                entityData.set(NUMBER, DroneIds.next(server));
            }
            if (ownerId != null && isAlive()) {
                DroneRoster.get(server).add(ownerId, this);
            }
        }
    }

    @Override
    public void onRemovedFromLevel() {
        if (level() instanceof ServerLevel server && ownerId != null) {
            DroneRoster.get(server).remove(ownerId, this);
        }
        super.onRemovedFromLevel();
    }

    public long getDroneNumber() {
        return entityData.get(NUMBER);
    }

    public int ownerHue() {
        return entityData.get(HUE);
    }

    public @Nullable Identifier shell() {
        int index = entityData.get(SHELL);
        return index < 0 ? null : Blockdrones.ARMOR.get(index).getId();
    }

    public DroneLight fuelLight() {
        return DroneLight.decode(entityData.get(FUEL_LIGHT));
    }

    public DroneLight spaceLight() {
        return DroneLight.decode(entityData.get(SPACE_LIGHT));
    }

    public DroneLight healthLight() {
        return fuelLight() == DroneLight.OFF ? DroneLight.OFF : DroneLight.fraction(getHealth() / getMaxHealth());
    }

    private void refreshAppearance(ServerLevel server) {
        var stack = armor.getItem(0);
        int shell = -1;
        if (DroneArmor.fits(stack)) {
            for (int i = 0; i < Blockdrones.ARMOR.size(); i++) {
                if (stack.is(Blockdrones.ARMOR.get(i).get())) {
                    shell = i;
                    break;
                }
            }
        }
        entityData.set(SHELL, (byte) shell);
        var fuel = DroneLight.OFF;
        var space = DroneLight.OFF;
        if (power.enabled() && isAlive()) {
            var cargo = power.estimate(server, blockPosition());
            fuel = DroneLight.fuel(cargo.hoverTicks(power.remaining()));
            if (fuel != DroneLight.OFF) {
                space = DroneLight.fraction((float) cargo.freeSlots() / DronePower.SLOTS);
            }
        }
        entityData.set(FUEL_LIGHT, (byte) fuel.ordinal());
        entityData.set(SPACE_LIGHT, (byte) space.ordinal());
    }

    @Override
    public void updateDataBeforeSync() {
        super.updateDataBeforeSync();
        if (level() instanceof ServerLevel server) {
            refreshAppearance(server);
        }
        // Relative packets round to 1/4096 block, enough for a client touching
        // one face to overlap the server's cube. Flush the exact resting pose
        // even if the last movement was below the tracker's send threshold.
        Vec3 current = trackingPosition();
        boolean moved = !current.equals(previousTrackingPosition);
        justStopped = wasMoving && !moved;
        if (justStopped) {
            needsSync = true;
        }
        wasMoving = moved;
        previousTrackingPosition = current;
    }

    @Override
    public boolean getRequiresPrecisePosition() {
        return justStopped || super.getRequiresPrecisePosition();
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

    DronePower power() {
        return power;
    }

    SimpleContainer armor() {
        return armor;
    }

    @Override
    protected float getDamageAfterArmorAbsorb(DamageSource source, float damage) {
        float amount = super.getDamageAfterArmorAbsorb(source, damage);
        return level() instanceof ServerLevel server ? DroneArmor.absorb(this, server, source, amount) : amount;
    }

    boolean canManage(Player player) {
        return isAlive() && isAddedToLevel() && player.isAlive() && !player.isSpectator()
                && isOwnedBy(player.getUUID());
    }

    boolean canOpen(Player player) {
        return canManage(player) && level() == player.level()
                && player.isWithinEntityInteractionRange(this, 0) && player.hasLineOfSight(this);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (player instanceof ServerPlayer serverPlayer) {
            if (!canOpen(player)) {
                return InteractionResult.FAIL;
            }
            serverPlayer.openMenu(new SimpleMenuProvider(
                    (id, inventory, owner) -> new DroneMenu(id, inventory, this), getName()));
        }
        return InteractionResult.SUCCESS;
    }

    boolean setPowered(boolean on) {
        if (!on) {
            shutDown();
            return true;
        }
        if (level() instanceof ServerLevel server && power.start(server, blockPosition())) {
            return true;
        }
        shutDown();
        return false;
    }

    void shutDown() {
        power.stop();
        flight = null;
    }

    boolean fly(Direction direction, boolean accelerated) {
        if (!power.enabled() || flight != null) {
            return false;
        }
        flight = direction;
        distanceLeft = 1.0;
        fast = accelerated;
        return true;
    }

    @Override
    public void travel(Vec3 input) {
        if (!(level() instanceof ServerLevel server) || !isAlive() || !power.enabled()) {
            super.travel(input);
            return;
        }
        var drive = power.payForTick(server, blockPosition(), flight != null && fast);
        if (drive == DronePower.Drive.OFF) {
            shutDown();
            super.travel(input);
            return;
        }

        // Keep external impulses separate from thrust so knockback still moves
        // the cube and a completed command cannot coast past its destination.
        Vec3 impulse = getDeltaMovement();
        if ((fallDistance > 0 || onGround()) && impulse.y < 0) {
            impulse = impulse.with(Direction.Axis.Y, 0);
        }
        resetFallDistance();
        double step = Math.min(distanceLeft, drive.step);
        Vec3 thrust = flight == null ? Vec3.ZERO : flight.getUnitVec3().scale(step);
        setDeltaMovement(impulse);
        move(MoverType.SELF, impulse.add(thrust));
        setDeltaMovement(getDeltaMovement().scale(IMPULSE_RETENTION));
        resetFallDistance();
        if (flight != null) {
            distanceLeft -= step;
            if (distanceLeft <= 0 || horizontalCollision || verticalCollision) {
                flight = null;
            }
        }
    }

    @Override
    public float maxUpStep() {
        return power.enabled() ? 0 : super.maxUpStep();
    }

    @Override
    public boolean canCollideWith(Entity other) {
        return super.canCollideWith(other) || (power.enabled() && other instanceof Player
                && other.isAlive() && !other.isSpectator() && !isPassengerOfSameVehicle(other));
    }

    // Either living entity can initiate a crowd push. Ignore rounding noise at
    // a solid face in both directions, without changing movement or knockback.
    private boolean isPlayerTouchingFace(Entity other) {
        return other instanceof Player && !getBoundingBox().deflate(Shapes.EPSILON).intersects(other.getBoundingBox());
    }

    @Override
    public void push(Entity other) {
        if (!isPlayerTouchingFace(other)) {
            super.push(other);
        }
    }

    @Override
    protected void doPush(Entity other) {
        if (!isPlayerTouchingFace(other)) {
            super.doPush(other);
        }
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        // Avoid repeated exposure raycasts and knockback on already destroyed drones.
        return isDeadOrDying() || super.ignoreExplosion(explosion);
    }

    @Override
    protected void handleKillingBlow() {
        super.handleKillingBlow();
        if (level() instanceof ServerLevel server) {
            if (ownerId != null) {
                DroneRoster.get(server).remove(ownerId, this);
            }
            flight = null;
            power.expire();
            pendingBlast = getBoundingBox().getCenter();
        }
    }

    @Override
    public void tick() {
        // Never explode inside damage handling. Pause the vanilla death timer while
        // waiting so even a burst lasting longer than 20 ticks keeps its cargo.
        if (pendingBlast != null && level() instanceof ServerLevel server) {
            var host = server.getServer();
            if (!host.getSessionData().getData(Blockdrones.BLASTS).reserve(host.getTickCount())) {
                return;
            }
            Vec3 center = pendingBlast;
            pendingBlast = null;
            DroneBlasts.detonate(server, this, center);
        }
        super.tick();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putLong("DroneNumber", getDroneNumber());
        power.save(output);
        if (!armor.isEmpty()) {
            output.store("DroneArmor", ItemStack.CODEC, armor.getItem(0));
        }
        if (pendingBlast != null) {
            output.store("PendingBlast", Vec3.CODEC, pendingBlast);
        }
        if (ownerId != null) {
            output.store("DroneOwner", UUIDUtil.CODEC, ownerId);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        // Structure copies lack the original UUID. Give them fresh IDs and no duplicate supplies.
        boolean original = input.read("UUID", UUIDUtil.CODEC).isPresent();
        long savedNumber = original ? input.getLongOr("DroneNumber", 0L) : 0L;
        entityData.set(NUMBER, Math.max(0L, savedNumber));
        ownerId = input.read("DroneOwner", UUIDUtil.CODEC).orElse(null);
        power.load(input, original);
        armor.clearContent();
        if (original) {
            input.read("DroneArmor", ItemStack.CODEC).filter(DroneArmor::fits)
                    .ifPresent(stack -> armor.setItem(0, stack));
        }
        pendingBlast = original && isDeadOrDying() ? input.read("PendingBlast", Vec3.CODEC).orElse(null) : null;
        flight = null;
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
