package com.blockdrones;

import java.util.ArrayList;
import java.util.UUID;

import com.blockdrones.LaserEmitter.Mode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import org.jspecify.annotations.Nullable;

/** Owner-issued directive. Travel and observation are server-side, using only loaded space. */
final class Turret {
    enum State {
        OFF, DOCKING, WATCHING, FREE, NO_TRIPOD, NO_GEAR, NO_POWER, BLOCKED, ESCAPING;
    }

    private static final int SEARCH = 5;
    private static final int RANGE = 10;
    private static final int MAX_CONTACTS = 64;
    private static final int ALL = 31;
    private static final Mode[] MODES = {Mode.STANDARD, Mode.RAPID, Mode.CLUSTER, Mode.CANNON, Mode.RING};
    int allowed = ALL;
    State state = State.OFF;
    boolean retreat = true;
    private @Nullable EscapeFlight escape;
    private int dangerDelay;

    boolean escaping() {
        return escape != null;
    }
    private @Nullable BlockPos dock;
    private @Nullable UUID cartDock;
    private @Nullable UUID target;
    private int travelTicks;
    private int scanDelay;
    private int retry;

    boolean active() {
        return state == State.ESCAPING || state == State.DOCKING || state == State.WATCHING || state == State.FREE;
    }

    boolean allows(Mode mode) {
        return mode != Mode.HARVEST && (allowed & (1 << (mode.ordinal() - 1))) != 0;
    }

    private boolean equipped(DroneEntity drone, Mode mode) {
        var stack = drone.emitter.combat();
        return allows(mode) && DroneModule.Family.COMBAT.accepts(stack)
                && DroneModule.remaining(stack) >= mode.cost(stack);
    }

    private boolean usable(DroneEntity drone) {
        for (Mode mode : MODES) if (equipped(drone, mode)) return true;
        return false;
    }

    void stop(DroneEntity drone, State result) {
        if (active()) {
            drone.emitter.cancel();
            retry = 0;
        }
        escape = null;
        dangerDelay = 0;
        state = result;
        if (drone.getVehicle() instanceof TripodMinecart) drone.stopRiding();
        dock = null;
        cartDock = null;
        target = null;
    }

    void toggle(DroneEntity drone, ServerPlayer owner) {
        if (active()) {
            stop(drone, State.OFF);
            return;
        }
        if (!drone.power().enabled()) {
            state = State.NO_POWER;
            return;
        }
        if (!DirectiveEquipment.module(drone, DroneModule.Family.COMBAT, stack -> {
            for (Mode mode : MODES) {
                if (allows(mode) && DroneModule.remaining(stack) >= mode.cost(stack)) return true;
            }
            return false;
        })) {
            state = State.NO_GEAR;
            return;
        }
        if (retry > 0) return;
        retry = 10;
        dock = nearest(drone);
        cartDock = nearestCart(drone, dock);
        if (cartDock != null) dock = null;
        else if (dock == null) dock = TripodBlock.deploy(drone, owner, SEARCH);
        if (cartDock == null && dock == null) {
            state = State.NO_TRIPOD;
            return;
        }
        drone.emitter.cancel();
        travelTicks = scanDelay = 0;
        state = State.DOCKING;
    }

    void posted(DroneEntity drone) {
        stop(drone, State.OFF);
        scanDelay = 0;
        state = drone.docked() ? State.WATCHING : State.FREE;
    }

    private static @Nullable BlockPos nearest(DroneEntity drone) {
        var level = (ServerLevel) drone.level();
        var origin = drone.blockPosition();
        Vec3 eye = drone.lensPivot();
        BlockPos best = null;
        double distance = Double.POSITIVE_INFINITY;
        for (var pos : BlockPos.betweenClosed(origin.offset(-SEARCH, -SEARCH, -SEARCH),
                origin.offset(SEARCH, SEARCH, SEARCH))) {
            if (!level.isLoaded(pos) || !level.getBlockState(pos).is(Blockdrones.TRIPOD.get())
                    || SquadOrder.claimed(level, pos)) continue;
            Vec3 plate = Vec3.atCenterOf(pos).add(0, 0.45, 0);
            double d = eye.distanceToSqr(plate);
            if (d >= distance || !new LaserRay(eye, plate).loaded(level, 1)) continue;
            var hit = level.clip(new ClipContext(eye, plate, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, drone));
            if (!hit.getBlockPos().equals(pos) || hit.getType() != HitResult.Type.BLOCK) continue;
            AABB space = new AABB(pos.above()).deflate(1E-5);
            if (!level.noCollision(drone, space) || !level.getEntities(drone, space,
                    e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator()).isEmpty()) continue;
            best = pos.immutable();
            distance = d;
        }
        return best;
    }

    private static @Nullable UUID nearestCart(DroneEntity drone, @Nullable BlockPos stand) {
        var level = (ServerLevel) drone.level();
        var origin = drone.blockPosition();
        Vec3 eye = drone.lensPivot();
        double distance = stand == null ? Double.POSITIVE_INFINITY
                : eye.distanceToSqr(Vec3.atCenterOf(stand).add(0, 0.45, 0));
        var carts = new ArrayList<TripodMinecart>();
        var area = new AABB(origin).inflate(SEARCH);
        level.getEntities(EntityTypeTest.forClass(TripodMinecart.class), area,
                cart -> area.contains(cart.position()) && !cart.isVehicle(), carts, MAX_CONTACTS);
        UUID best = null;
        for (var cart : carts) {
            double d = eye.distanceToSqr(cart.seat().add(0, -0.05, 0));
            if (d < distance && cart.available(drone)) {
                distance = d;
                best = cart.getUUID();
            }
        }
        return best;
    }

    private @Nullable TripodMinecart cart(DroneEntity drone) {
        return cartDock != null && ((ServerLevel) drone.level()).getEntity(cartDock) instanceof TripodMinecart cart
                ? cart : null;
    }

    Vec3 thrust(DroneEntity drone, double speed) {
        if (escape != null) return escape.thrust(drone, speed);
        if (state != State.DOCKING) return Vec3.ZERO;
        var level = (ServerLevel) drone.level();
        Vec3 goal;
        if (cartDock != null) {
            var cart = cart(drone);
            if (cart == null || !cart.available(drone)) {
                stop(drone, State.BLOCKED);
                return Vec3.ZERO;
            }
            goal = cart.seat();
        } else {
            if (dock == null || !level.isLoaded(dock) || !level.getBlockState(dock).is(Blockdrones.TRIPOD.get())) {
                stop(drone, State.BLOCKED);
                return Vec3.ZERO;
            }
            goal = Vec3.atBottomCenterOf(dock.above());
        }
        Vec3 delta = goal.subtract(drone.position());
        if (++travelTicks > 100 || delta.lengthSqr() > 121 || !new LaserRay(drone.position(), goal).loaded(level, 1)) {
            stop(drone, State.BLOCKED);
            return Vec3.ZERO;
        }
        // Approach from above, so the chassis clears the lip of the plate on the way in.
        if (delta.y > 1E-6 && delta.horizontalDistance() < 1.5) delta = new Vec3(0, delta.y, 0);
        if (delta.y < 0 && delta.horizontalDistance() > 0.01) delta = new Vec3(delta.x, 0, delta.z);
        return delta.length() <= speed ? delta : delta.normalize().scale(speed);
    }

    static void observeDrops(BlockDropsEvent event) {
        if (event.getBreaker() instanceof DroneEntity worker && worker.order != null) worker.order.drops(event);
        if (event.getBreaker() instanceof DroneEntity drone && drone.turret.escape != null) {
            drone.turret.escape.observeDrops(event);
        }
    }

    void tick(DroneEntity drone, @Nullable ServerPlayer owner) {
        if (retry > 0) retry--;
        if (!active()) return;
        LaserEmitter laser = drone.emitter;
        if (!drone.power().enabled()) {
            stop(drone, State.NO_POWER);
            return;
        }
        if (!usable(drone) && !laser.paidBurst()) {
            stop(drone, State.NO_GEAR);
            return;
        }
        if (state == State.DOCKING) {
            if (cartDock != null) {
                var cart = cart(drone);
                if (cart == null) {
                    stop(drone, State.BLOCKED);
                    return;
                }
                if (drone.position().distanceToSqr(cart.seat()) > 1E-8) return;
                if (!drone.startRiding(cart)) {
                    stop(drone, State.BLOCKED);
                    return;
                }
                cart.positionRider(drone);
                cartDock = null;
            } else if (dock == null || drone.position().distanceToSqr(Vec3.atBottomCenterOf(dock.above())) > 1E-8) return;
            if (!drone.docked()) {
                stop(drone, State.NO_TRIPOD);
                return;
            }
        }
        boolean critical = retreat && drone.getHealth() < drone.getMaxHealth() * 0.25F;
        if (!critical) escape = null;
        if (critical && dangerDelay-- <= 0) {
            dangerDelay = 4;
            var visible = contacts(drone, owner);
            if (!visible.isEmpty()) {
                var flight = escape == null ? new EscapeFlight() : escape;
                flight.observe(drone, visible);
                if (!flight.safe(drone) && escape == null) {
                    if (drone.getVehicle() instanceof TripodMinecart) drone.stopRiding();
                    scanDelay = 0;
                    escape = flight;
                    state = State.ESCAPING;
                }
            }
        }
        if (escape != null) {
            if (!escape.tick(drone, owner)) {
                escape = null;
                dangerDelay = 20;
                scanDelay = 0;
            } else if (escape.needsEye()) {
                // One emitter. Clear the tool path before the next movement tick.
                if (laser.aim > 0) laser.cancel();
                target = null;
                scanDelay = 0;
                return;
            }
        }
        if (escape == null) state = drone.docked() ? State.WATCHING : State.FREE;
        if (laser.aim > 0 || scanDelay-- > 0) return;
        scanDelay = 4;
        target = null;
        if (laser.orange > (allows(Mode.CANNON) ? Mode.CANNON.aim : Mode.STANDARD.aim)) return;
        var contacts = contacts(drone, owner);
        LivingEntity best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        int count = 0;
        for (var entity : contacts) {
            count++;
            double score = drone.distanceToSqr(entity);
            if (entity instanceof Mob mob && (mob.getTarget() == drone || (owner != null && mob.getTarget() == owner))) {
                score -= 200;
            }
            if (score < bestScore || (score == bestScore && best != null && entity.getId() < best.getId())) {
                best = entity;
                bestScore = score;
            }
        }
        if (best == null) return;
        Mode preferred = count >= 3 && !(critical && drone.getY() > best.getY() + 3) ? Mode.RING : best.getHealth() >= 40 ? Mode.CANNON
                : count == 2 ? Mode.CLUSTER : best.getHealth() <= 3 ? Mode.RAPID : Mode.STANDARD;
        for (Mode mode : new Mode[]{preferred, Mode.STANDARD, Mode.RAPID, Mode.CLUSTER, Mode.CANNON, Mode.RING}) {
            if (!equipped(drone, mode) || (mode == Mode.CANNON && drone.getHealth() <= LaserEmitter.CANNON_STRAIN)) continue;
            // A long wind-up must not promote Cannon just because it can start aiming sooner.
            if (laser.orange > mode.aim) return;
            scanDelay = 0;
            target = best.getUUID();
            laser.startCombat(drone, mode, best.getBoundingBox().getCenter(), contacts);
            return;
        }
    }

    static ArrayList<LivingEntity> contacts(DroneEntity drone, @Nullable ServerPlayer owner) {
        var level = (ServerLevel) drone.level();
        var contacts = new ArrayList<LivingEntity>();
        level.getEntities(EntityTypeTest.forClass(LivingEntity.class),
                drone.getBoundingBox().inflate(RANGE), e -> e != drone && e.isAlive(), contacts, MAX_CONTACTS);
        contacts.removeIf(e -> !visible(drone, owner, e));
        return contacts;
    }

    boolean track(DroneEntity drone, @Nullable ServerPlayer owner) {
        var laser = drone.emitter;
        if (!allows(laser.mode) || state == State.DOCKING) return false;
        if (laser.mode == Mode.RING && laser.aim == 1) return true;
        if (target == null || !(((ServerLevel) drone.level()).getEntity(target) instanceof LivingEntity entity)
                || !visible(drone, owner, entity)) return false;
        laser.follow(entity.getBoundingBox().getCenter());
        return true;
    }

    static boolean hostile(DroneEntity drone, @Nullable ServerPlayer owner, Entity entity) {
        if (entity == drone || !entity.isAlive() || entity.isSpectator() || entity.isInvisible()
                || drone.isAlliedTo(entity) || (owner != null && owner.isAlliedTo(entity))) return false;
        if (entity instanceof ServerPlayer player) {
            return owner != null && !drone.isOwnedBy(player.getUUID()) && player.gameMode() == GameType.SURVIVAL
                    && owner.canHarmPlayer(player);
        }
        if (entity instanceof DroneEntity other) {
            var pilot = other.owner((ServerLevel) drone.level());
            return !drone.sameOwner(other) && (owner == null || pilot == null || !owner.isAlliedTo(pilot));
        }
        return entity instanceof Enemy && (!(entity instanceof NeutralMob) || entity instanceof Mob mob
                && (mob.getTarget() == drone || (owner != null && mob.getTarget() == owner)));
    }

    private static boolean visible(DroneEntity drone, @Nullable ServerPlayer owner, LivingEntity entity) {
        if (drone.distanceToSqr(entity) > RANGE * RANGE || !hostile(drone, owner, entity)) return false;
        var level = (ServerLevel) drone.level();
        var ray = new LaserRay(drone.lensPivot(), entity.getBoundingBox().getCenter());
        return ray.loaded(level, 1) && ray.trace(level, drone) instanceof EntityHitResult hit && hit.getEntity() == entity;
    }

    boolean safe(DroneEntity drone, @Nullable ServerPlayer owner, HitResult hit, Mode mode) {
        if (hit instanceof EntityHitResult direct) {
            return drone.distanceToSqr(direct.getEntity()) <= RANGE * RANGE && hostile(drone, owner, direct.getEntity());
        }
        if (hit.getType() != HitResult.Type.BLOCK) return true;
        var level = (ServerLevel) drone.level();
        var nearby = new ArrayList<LivingEntity>();
        level.getEntities(EntityTypeTest.forClass(LivingEntity.class),
                new AABB(hit.getLocation(), hit.getLocation()).inflate(2 * mode.radius),
                e -> e.isAlive() && !e.isSpectator(), nearby, MAX_CONTACTS);
        if (nearby.size() == MAX_CONTACTS) return false;
        for (var entity : nearby) {
            if (entity == drone) return false;
            if (entity.isInvisible() || hostile(drone, owner, entity)) continue;
            var ray = new LaserRay(drone.lensPivot(), entity.getBoundingBox().getCenter());
            if (ray.loaded(level, 1) && ray.trace(level, drone) instanceof EntityHitResult contact
                    && contact.getEntity() == entity) return false;
        }
        return true;
    }

    void save(ValueOutput out) {
        out.putInt("TurretModes", allowed);
        out.putBoolean("TurretRetreat", retreat);
        if (!active()) return;
        out.putString("Directive", "TURRET");
        if (state == State.DOCKING && cartDock != null) out.store("TurretCart", UUIDUtil.CODEC, cartDock);
        else if (state == State.DOCKING && dock != null) out.store("TurretDock", BlockPos.CODEC, dock);
        if (target != null) out.store("TurretTarget", UUIDUtil.CODEC, target);
    }

    void load(ValueInput in, boolean original) {
        state = State.OFF;
        if (!original) return;
        retreat = in.getBooleanOr("TurretRetreat", true);
        allowed = in.getIntOr("TurretModes", ALL) & ALL;
        if (!"TURRET".equals(in.getStringOr("Directive", ""))) return;
        cartDock = in.read("TurretCart", UUIDUtil.CODEC).orElse(null);
        dock = in.read("TurretDock", BlockPos.CODEC).orElse(null);
        target = in.read("TurretTarget", UUIDUtil.CODEC).orElse(null);
        state = dock == null && cartDock == null ? State.FREE : State.DOCKING;
    }
}
