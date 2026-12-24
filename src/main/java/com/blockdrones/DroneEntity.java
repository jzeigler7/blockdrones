package com.blockdrones;

import java.util.UUID;

import net.minecraft.core.Direction;
import net.minecraft.core.Rotations;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Universal chassis. LivingEntity supplies unpowered travel, damage, UUID and health persistence. */
public final class DroneEntity extends LivingEntity {
    static final int MAX_TURN_TICKS = 5;
    private static final float TURN_PER_TICK = 180F / MAX_TURN_TICKS;
    private static final double BASE_HEALTH = 10.0;
    private static final double IMPULSE_RETENTION = 0.6;
    public static final float LENS_HEIGHT = 9F / 16;
    // Vanilla tracking quantizes rotations to 1/256 turn, enough to hide Rapid's small corrections.
    private static final EntityDataAccessor<Rotations> FACING =
            SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.ROTATIONS);
    private static final EntityDataAccessor<Boolean> ESCAPING =
            SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> CHARGE_END =
            SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.LONG);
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
    private @Nullable Rotations previousFacing, currentFacing;
    private @Nullable UUID ownerId;
    private @Nullable FollowSquads squads;
    private final DronePower power = new DronePower();
    private final SimpleContainer armor = new SimpleContainer(1);
    final LaserEmitter emitter = new LaserEmitter();
    @Nullable SquadOrder order;
    int exitTicks;
    double liftTo = Double.NEGATIVE_INFINITY;
    final Turret turret = new Turret();
    private @Nullable Vec3 pendingBlast;
    private @Nullable Direction flight;
    private final Recoil recoil = new Recoil();
    private double distanceLeft;
    private boolean fast;
    private Vec3 previousTrackingPosition = Vec3.ZERO;
    private boolean wasMoving;
    private boolean justStopped;
    private boolean directed;
    private Vec3 formationFacing;
    private int stillTicks;

    DroneEntity(EntityType<? extends DroneEntity> type, Level level) {
        super(type, level);
    }

    static AttributeSupplier.Builder createAttributes() {
        return createLivingAttributes().add(Attributes.MAX_HEALTH, BASE_HEALTH);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(FACING, new Rotations(0, 0, 0));
        data.define(ESCAPING, false);
        data.define(CHARGE_END, 0L);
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
            entityData.set(FACING, new Rotations(getXRot(), getYRot(), 0));
            previousTrackingPosition = trackingPosition();
            // One player per faction. Send only a stable hue until factions have explicit colors.
            entityData.set(HUE, ownerId == null ? -1 : Math.floorMod(ownerId.hashCode(), 360));
            refreshAppearance(server);
            if (getDroneNumber() == 0) {
                entityData.set(NUMBER, DroneIds.next(server));
            }
            if (ownerId != null && isAlive()) {
                squads = FollowSquads.get(server);
                if (order != null && !order.reserve(this)) cancelOrder();
                if (!power.enabled() || turret.active() || order != null) leaveSquad();
                else squads.loaded(ownerId, this);
                DroneRoster.get(server).add(ownerId, this);
            }
        }
    }

    @Override
    public void onRemovedFromLevel() {
        if (level() instanceof ServerLevel server && ownerId != null) {
            if (getRemovalReason() != null && getRemovalReason().shouldDestroy()) leaveSquad();
            else if (squads != null) squads.unloaded(ownerId, getUUID());
            if (order != null) order.release(this);
            squads = null;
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

    public Rotations facing() {
        return entityData.get(FACING);
    }

    public boolean escaping() {
        return entityData.get(ESCAPING);
    }

    public long chargeEnd() {
        return entityData.get(CHARGE_END);
    }

    public boolean docked() {
        return getVehicle() instanceof TripodMinecart || TripodBlock.supports(this);
    }

    public float chargeProgress() {
        if (chargeEnd() == 0 || !isAlive()) return 0;
        return Math.clamp(1F - (chargeEnd() - level().getGameTime()) / (float) LaserEmitter.Mode.CANNON.aim, 0.01F, 1F);
    }

    Vec3 lensPivot() {
        return position().add(0, LENS_HEIGHT, 0);
    }

    public Rotations renderFacing(float partialTick) {
        if (previousFacing == null || currentFacing == null) return facing();
        return new Rotations(Mth.lerp(partialTick, previousFacing.x(), currentFacing.x()),
                Mth.rotLerp(partialTick, previousFacing.y(), currentFacing.y()), 0);
    }

    private Rotations angles(Vec3 direction) {
        float yaw = direction.horizontalDistanceSqr() < 1E-14 ? getYRot()
                : (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance()));
        return new Rotations(pitch, yaw, 0);
    }

    int turnTicks(Vec3 direction) {
        return turnTicks(angles(direction));
    }

    private int turnTicks(Rotations goal) {
        float distance = Math.max(Mth.degreesDifferenceAbs(getYRot(), goal.y()), Math.abs(getXRot() - goal.x()));
        return Mth.ceil(distance / TURN_PER_TICK);
    }

    // Follow the shortest yaw arc. A large turn can take longer than the remaining charge.
    boolean turn(Vec3 direction, int remaining) {
        return turn(angles(direction), remaining);
    }

    // A unit cube sweeps a sphere of radius sqrt(3)/2 when turning. The tripod
    // seat follows the base, so it doesn't constrain the launch angle.
    public boolean hasTurningRoom(AABB box) {
        var swept = box.inflate((Math.sqrt(3) - 1) / 2);
        if (docked()) swept = swept.setMinY(box.minY);
        return level().noBlockCollision(this, swept);
    }

    public static float squareAngle(float angle) {
        return 90F * Math.round(angle / 90F);
    }

    private void alignToRailPassage(TripodMinecart cart) {
        // A live shot needs its exact aim. Once free, keep the constrained pose
        // as the starting angle for the next turn, even after leaving the tunnel.
        if (emitter.aim > 0 || (getXRot() % 90 == 0 && getYRot() % 90 == 0)) return;
        var box = getBoundingBox();
        float pitch = squareAngle(getXRot());
        float yaw = squareAngle(getYRot());
        if (!hasTurningRoom(box)) {
            setFacing(pitch, yaw);
            return;
        }
        // Start turning one rail step ahead. Ignore teleports and stationary carts.
        var step = cart.position().subtract(cart.oldPosition());
        if (step.lengthSqr() > 0 && step.lengthSqr() <= 1 && !hasTurningRoom(box.expandTowards(step))) {
            turn(new Rotations(pitch, yaw, 0), 2);
        }
    }

    // Looking straight up or down leaves yaw unconstrained. Square the edges with the shaft.
    boolean facePassage(Direction axis) {
        var goal = angles(axis.getUnitVec3());
        if (axis.getAxis().isVertical()) {
            goal = new Rotations(goal.x(), squareAngle(goal.y()), 0);
        }
        return turn(goal, 1);
    }

    private boolean turn(Rotations goal, int remaining) {
        int steps = Math.max(turnTicks(goal), remaining);
        float yaw = steps <= 1 ? goal.y() : Mth.rotLerp(1F / steps, getYRot(), goal.y());
        float pitch = steps <= 1 ? goal.x() : Mth.lerp(1F / steps, getXRot(), goal.x());
        setFacing(pitch, yaw);
        return steps <= 1;
    }

    private void setFacing(float pitch, float yaw) {
        directed = true;
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
        setXRot(pitch);
        entityData.set(FACING, new Rotations(pitch, yaw, 0));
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
                space = DroneLight.fraction((float) cargo.freeSlots() / power.inventory().getContainerSize());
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
            entityData.set(ESCAPING, turret.escaping());
            boolean charging = isAlive() && emitter.mode == LaserEmitter.Mode.CANNON && emitter.aim > 0;
            entityData.set(CHARGE_END, charging ? server.getGameTime() + emitter.aim : 0L);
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

    @Nullable UUID ownerId() {
        return ownerId;
    }

    public boolean isOwnedBy(UUID playerId) {
        return playerId.equals(ownerId);
    }

    boolean sameOwner(DroneEntity other) {
        return ownerId != null && ownerId.equals(other.ownerId);
    }

    @Nullable ServerPlayer owner(ServerLevel level) {
        return ownerId == null ? null : level.getServer().getPlayerList().getPlayer(ownerId);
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
            if (DefenseShell.click(serverPlayer, this)) return InteractionResult.SUCCESS;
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

    float angularDistance(Vec3 direction) {
        var goal = angles(direction);
        return Math.max(Mth.degreesDifferenceAbs(getYRot(), goal.y()), Math.abs(goal.x() - getXRot()));
    }

    boolean faceBeds() {
        return getXRot() == 90F || turn(new Rotations(90F, getYRot(), 0), Mth.ceil((90F - getXRot()) / 18F));
    }

    // Explicit aiming and tight passage alignment have first priority. Use
    // actual displacement, so detours face the route rather than the final goal.
    private void lookAlongFlight(Vec3 motion) {
        boolean moving = motion.lengthSqr() > 0.0016;
        stillTicks = moving || directed ? 0 : Math.min(5, stillTicks + 1);
        if (directed || emitter.aim > 0 || !power.enabled() || isPassenger()) return;
        // A farmer watches the beds through turns, pickup and short stops.
        // An explicit laser turn above still wins, including a side planting shot.
        if (order != null && order.kind == SquadOrder.Kind.FARM_CROPS) {
            faceBeds();
            return;
        }
        if (!moving && stillTicks < 3) return;
        Rotations goal;
        if (moving) {
            var heading = angles(motion);
            float yaw = motion.horizontalDistanceSqr() < 0.0016 ? getYRot() : heading.y();
            goal = new Rotations(Math.clamp(heading.x(), -55F, 55F), yaw, 0);
        } else if (formationFacing != null) {
            goal = angles(formationFacing);
        } else {
            goal = new Rotations(0, getYRot(), 0);
        }
        float distance = Math.max(Mth.degreesDifferenceAbs(getYRot(), goal.y()), Math.abs(getXRot() - goal.x()));
        if (distance < 0.5F || moving && !hasTurningRoom(getBoundingBox())) return;
        turn(goal, Mth.ceil(distance / 12F));
    }

    boolean following() {
        return squads != null && ownerId != null && squads.contains(ownerId, getUUID());
    }

    void leaveSquad() {
        if (squads != null && ownerId != null) squads.leave(ownerId, getUUID());
    }

    void cancelOrder() {
        if (order == null) return;
        order.release(this);
        order = null;
        emitter.cancel();
    }

    void shutDown() {
        cancelOrder();
        leaveSquad();
        if (turret.active()) turret.stop(this, Turret.State.NO_POWER);
        emitter.cancel();
        recoil.clear();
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

    Vec3 recoil(Vec3 direction, LaserEmitter.Mode mode) {
        if (!(level() instanceof ServerLevel server) || docked()) return Vec3.ZERO;
        var start = position();
        var kick = recoil.add(direction.scale(-mode.recoilPerBeam()));
        if (!new LaserRay(start, start.add(kick)).loaded(server, 1)) {
            recoil.clear();
            return Vec3.ZERO;
        }
        move(MoverType.SELF, kick);
        recoil.collide(horizontalCollision, verticalCollision);
        needsSync = true;
        return position().subtract(start);
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        // Explicit reassignment can board again during vanilla's automatic pickup delay.
        if (vehicle instanceof TripodMinecart) return turret.state == Turret.State.DOCKING && power.enabled();
        return super.canRide(vehicle);
    }

    @Override
    public void rideTick() {
        // The cart has already moved. Aim and trace from this tick's seat,
        // not the previous position vanilla normally updates after riding.
        if (getVehicle() instanceof TripodMinecart cart) cart.positionRider(this);
        super.rideTick();
    }

    @Override
    public void travel(Vec3 input) {
        if (getVehicle() instanceof TripodMinecart) {
            recoil.clear();
            resetFallDistance();
            return;
        }
        if (!(level() instanceof ServerLevel server) || !isAlive() || !power.enabled()) {
            super.travel(input);
            return;
        }
        Vec3 follow = Vec3.ZERO;
        boolean deploying = order != null && order.shielding();
        if (order == null && exitTicks > 0) {
            exitTicks--;
            double lift = Math.min(1.05, liftTo - getY());
            if (lift > 0 && FollowFlight.clear(this, server, new Vec3(0, lift, 0))) {
                follow = new Vec3(0, lift, 0);
                deploying = true;
            }
            if (exitTicks == 0) liftTo = Double.NEGATIVE_INFINITY;
        } else if (order != null) {
            exitTicks = 0;
            follow = order.move(this, server);
        } else if (squads != null && following()) {
            var player = owner(server);
            var slot = squads.observe(this, player);
            if (slot != null && slot.goal != null) {
                follow = slot.flight.step(this, server, slot, player);
                formationFacing = slot.forward;
            }
        }
        double followDistance = follow.length();
        var drive = power.payForTick(server, blockPosition(), turret.escaping() || (flight != null && fast)
                || followDistance > DronePower.Drive.NORMAL.step + 1E-8);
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
        // Each extra segment of a shield maneuver costs another real flight step.
        double allowance = drive.step;
        while (deploying && allowance + 1E-6 < followDistance) {
            var extra = power.payForTick(server, blockPosition(), true);
            if (extra == DronePower.Drive.OFF) break;
            allowance += extra.step;
        }
        Vec3 thrust;
        if (flight != null) thrust = flight.getUnitVec3().scale(step);
        else if (followDistance > 0) thrust = followDistance > allowance ? follow.scale(allowance / followDistance) : follow;
        else thrust = turret.thrust(this, drive.step);
        setDeltaMovement(impulse);
        // Keep the remaining displacement separate from vanilla's velocity cutoff. Even
        // tiny Rapid kicks travel their full distance and overlapping beams add as vectors.
        Vec3 motion = impulse.add(thrust);
        if (recoil.moving()) {
            needsSync = true;
            Vec3 combined = motion.add(recoil.advance());
            if (new LaserRay(position(), position().add(combined)).loaded(server, 1)) {
                motion = combined;
            } else {
                recoil.clear();
            }
        }
        move(MoverType.SELF, motion);
        if (recoil.moving()) recoil.collide(horizontalCollision, verticalCollision);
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
                && other.isAlive() && !other.isSpectator() && !isPassengerOfSameVehicle(other)
                && !getBoundingBox().deflate(1E-6).intersects(other.getBoundingBox()));
    }

    // Either living entity can initiate a crowd push. Guards need to touch
    // flush faces without nudging each other out of their one-block shafts.
    // Physical collision and combat impulses still use normal movement.
    private boolean ignoreCrowdPush(Entity other) {
        if (other instanceof DroneEntity guard && order != null && order.shielding()
                && guard.order != null && guard.order.shielding() && order.action.shell == guard.order.action.shell) {
            return true;
        }
        return other instanceof Player;
    }

    @Override
    public void push(Entity other) {
        if (!ignoreCrowdPush(other)) {
            super.push(other);
        }
    }

    @Override
    protected void doPush(Entity other) {
        if (!ignoreCrowdPush(other)) {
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
        cancelOrder();
        if (level() instanceof ServerLevel server) {
            if (ownerId != null) {
                leaveSquad();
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
        var before = position();
        directed = false;
        formationFacing = null;
        super.tick();
        if (level().isClientSide()) {
            previousFacing = currentFacing;
            currentFacing = facing();
        }
        if (level() instanceof ServerLevel server && isAlive()) {
            DronePickup.scan(this, server);
            TripodBlock.attach(server, this);
            if (order != null) order.tick(this, owner(server));
            turret.tick(this, turret.active() ? owner(server) : null);
            emitter.tick(server, this);
            // Make the shooter available on the first tick its next aim can begin.
            if (order != null && order.action != null && order.action.finishedShot(this)) cancelOrder();
            if (getVehicle() instanceof TripodMinecart cart) alignToRailPassage(cart);
            else lookAlongFlight(position().subtract(before));
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putLong("DroneNumber", getDroneNumber());
        power.save(output);
        emitter.save(output);
        turret.save(output);
        if (order != null) order.save(output);
        recoil.save(output);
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
        emitter.load(input, original, this);
        if (input.getBooleanOr("TemporaryAction", false)) emitter.cancel();
        turret.load(input, original);
        order = original && power.enabled() && !turret.active() ? SquadOrder.load(input, this) : null;
        if (original && power.enabled()) recoil.load(input);
        else recoil.clear();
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
        // Never resolve an existing player overlap by forcing a step or a downward correction.
        return isAlive() && (!(other instanceof Player)
                || !getBoundingBox().deflate(1E-6).intersects(other.getBoundingBox()));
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
