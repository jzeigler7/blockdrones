package com.blockdrones;

import java.util.List;

import com.blockdrones.DroneModule.Family;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

final class LaserEmitter {
    static final float CANNON_STRAIN = 2F;
    static final double CANNON_KICK = 7.5;

    enum Mode {
        HARVEST(0, 0, 0, 0, 0),
        STANDARD(240, 100, 10, 1, 1.20F),
        // Only one shot can be pending. Aim must fit inside the repeat interval.
        RAPID(24, 5, 5, 1, 0.50F),
        CLUSTER(240, 100, 10, 6, 0.65F),
        CANNON(1440, 1200, 100, 1, 4.0F),
        RING(240, 1200, 10, 1, 0.65F);

        final int tenths, cooldown, aim, beams;
        final float radius;

        Mode(int tenths, int cooldown, int aim, int beams, float radius) {
            this.tenths = tenths;
            this.cooldown = cooldown;
            this.aim = aim;
            this.beams = beams;
            this.radius = radius;
        }

        int cost(ItemStack module) {
            // One TNT-strength trigger costs roughly 4/3 of the previous Cannon shot.
            // At 24 beams the full Ring spends the equivalent of 144 HP.
            return ((DroneModule) module.getItem()).cost(this == CANNON ? 1920 : this == RING ? 60 : tenths);
        }

        double recoilPerBeam() {
            // Keep physical impulse and terrain power independent of entity damage tuning.
            return switch (this) {
                case HARVEST -> 0;
                case STANDARD -> CANNON_KICK / 12;
                case RAPID -> CANNON_KICK / 120;
                case CLUSTER, RING -> CANNON_KICK / 72;
                case CANNON -> CANNON_KICK;
            };
        }
    }

    enum Result {
        READY, NEAR, POWER, MISSING, WORN, COOLING, AIMING, BLOCK, BLOCKED, LOADED,
        PROTECTED, TIER, HARVESTED, FIRED, CANCELLED, GAP, BURST, UNSAFE;

        Component message() {
            return Component.translatable("blockdrones.laser." + name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    final SimpleContainer modules = new SimpleContainer(Family.values().length) {
        @Override
        public void setChanged() {
            // Splitting the last item can leave the same, now empty, stack in the slot.
            if (aim > 0 && (mode == Mode.HARVEST || !hasCharge())) cancel();
        }
    };
    final Ring ring = new Ring();
    Mode mode = Mode.HARVEST;
    Result last = Result.READY;
    int green, orange, aim;
    private @Nullable Vec3 target, aimPoint;
    private @Nullable BlockPos harvestPos;
    private boolean repeating;
    private @Nullable LaserCombat burst;
    private ItemStack charging = ItemStack.EMPTY;

    ItemStack combat() {
        return modules.getItem(Family.COMBAT.ordinal());
    }

    private boolean hasCharge() {
        // A completed payment can consume the very last use of the original stack.
        if (burst != null && charging == ItemStack.EMPTY) return combat().isEmpty();
        return charging == combat() && Family.COMBAT.accepts(charging);
    }

    boolean paidBurst() {
        return burst != null && hasCharge();
    }

    void cycle() {
        cancel();
        mode = Mode.values()[(mode.ordinal() + 1) % Mode.values().length];
        last = Result.READY;
    }

    void release() {
        if (repeating) cancel();
    }

    void cancel() {
        if (aim > 0) {
            last = Result.CANCELLED;
        }
        var interrupted = burst;
        burst = null;
        if (interrupted != null) interrupted.cancel();
        target = aimPoint = null;
        harvestPos = null;
        repeating = false;
        charging = ItemStack.EMPTY;
        aim = 0;
    }

    Result readiness(DroneEntity drone) {
        if (!drone.power().enabled()) return Result.POWER;
        if (mode == Mode.HARVEST) {
            if (aim > 0) return Result.AIMING;
            return green > 0 ? Result.COOLING : Result.READY;
        }
        if (burst != null) return Result.BURST;
        if (mode == Mode.CANNON && drone.getHealth() <= CANNON_STRAIN) return Result.UNSAFE;
        if (!Family.COMBAT.accepts(combat())) return Result.MISSING;
        if (DroneModule.remaining(combat()) < mode.cost(combat())) return Result.WORN;
        if (aim > 0) return Result.AIMING;
        return orange > mode.aim ? Result.COOLING : Result.READY;
    }

    void trigger(DroneEntity drone, ServerPlayer player, boolean repeat) {
        if (drone.turret.active() || drone.order != null) return;
        if (repeat && (mode != Mode.RAPID || aim > 0 || player.containerMenu != player.inventoryMenu)) return;
        if (!player.isCreative() || !drone.canOpen(player)) return;
        Vec3 eye = player.getEyePosition();
        LaserRay sight = new LaserRay(eye, eye.add(player.getLookAngle().scale(
                (mode == Mode.HARVEST ? LaserRay.GREEN : LaserRay.ORANGE) + 6)));
        last = readiness(drone);
        if (last == Result.READY) {
            var hit = sight.loaded(player.level(), 1) ? sight.trace(player.level(), player) : null;
            last = hit == null ? Result.LOADED : request(drone, player, hit);
            repeating = repeat && last == Result.AIMING;
        }
        if (!repeat || last != Result.AIMING) player.sendOverlayMessage(last.message());
    }

    Result request(DroneEntity drone, ServerPlayer owner, HitResult selected) {
        if (!owner.isCreative() || !drone.canOpen(owner)) return Result.NEAR;
        Result check = readiness(drone);
        if (check != Result.READY) return check;
        if (selected instanceof BlockHitResult block && selected.getType() == HitResult.Type.BLOCK
                && LaserRay.touching(drone, block.getBlockPos())) return Result.GAP;
        if (mode != Mode.HARVEST) {
            startCombat(drone, mode, selected.getLocation(), mode == Mode.RING ? Turret.contacts(drone, owner) : List.of());
            return Result.AIMING;
        }
        if (!(selected instanceof BlockHitResult block) || block.getType() != HitResult.Type.BLOCK
                || block.isWorldBorderHit()) return Result.BLOCK;
        return harvest(drone, owner, block.getLocation(), block.getBlockPos());
    }

    void startCombat(DroneEntity drone, Mode selected, Vec3 point, List<LivingEntity> contacts) {
        mode = selected;
        target = point;
        if (mode == Mode.RING) {
            ring.start(drone.lensPivot(), contacts);
            aimPoint = drone.lensPivot().add(ring.direction());
        } else {
            aimPoint = LaserCombat.aimPoint(drone, mode, target);
        }
        charging = combat();
        aim = mode.aim;
        last = Result.AIMING;
    }

    Result cut(DroneEntity drone, ServerPlayer owner, BlockPos obstacle) {
        if (aim > 0 || green > 0 || !drone.power().enabled() || !drone.canManage(owner)
                || owner.level() != drone.level()) return Result.CANCELLED;
        Vec3 point = Vec3.atCenterOf(obstacle);
        // Aim horizontally through the bore at lens height, or square the chassis for a shaft.
        if (obstacle.getY() == drone.blockPosition().getY()) point = point.with(Direction.Axis.Y, drone.lensPivot().y);
        Vec3 delta = point.subtract(drone.lensPivot());
        if (delta.horizontalDistanceSqr() < 1E-14) {
            if (!drone.facePassage(Direction.getApproximateNearest(delta))) return Result.AIMING;
        } else if (!drone.turn(delta, 1)) return Result.AIMING;
        return last = harvest(drone, owner, point, obstacle);
    }

    Result harvest(DroneEntity drone, ServerPlayer owner, Vec3 point, BlockPos selected) {
        var level = owner.level();
        Vec3 start = LaserRay.lens(drone, point);
        Vec3 pivot = drone.lensPivot();
        // Bound the trace even for a saved target. Allow the far face of an in-range block.
        if (start.distanceTo(point) > LaserRay.GREEN + Math.sqrt(3)) return Result.BLOCKED;
        // Extend just through the selected face without moving the aim point sideways.
        var ray = new LaserRay(pivot, point.add(point.subtract(pivot).normalize().scale(0.001)));
        if (!ray.loaded(level, 1)) return Result.LOADED;
        if (!(ray.trace(level, drone) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || hit.isWorldBorderHit() || !selected.equals(hit.getBlockPos())
                || hit.getLocation().distanceTo(start) > LaserRay.GREEN) return Result.BLOCKED;
        if (!LaserRay.hasGap(drone, hit)) {
            // Inside the opened trunk the next log touches the chassis. Only
            // an active tree cut from an occupied shaft cell can use contact.
            if (drone.order == null || !drone.order.trunkContact(drone, selected)) return Result.GAP;
            start = pivot;
        }
        int turns = drone.turnTicks(point.subtract(pivot));
        if (turns > 0) {
            target = aimPoint = point;
            harvestPos = selected.immutable();
            aim = turns;
            return Result.AIMING;
        }
        var pos = hit.getBlockPos();
        var state = level.getBlockState(pos);
        if (drone.turret.escaping()) {
            if (state.hasBlockEntity() || state.is(Blockdrones.TRIPOD.get())) return Result.PROTECTED;
            DirectiveEquipment.module(drone, Family.EXTRACTION, stack -> {
                var candidate = LaserHarvest.tool(stack, Family.EXTRACTION, state);
                return candidate != null && DroneModule.remaining(stack) >= candidate.wear();
            });
        }
        LaserHarvest harvest = drone.order == null ? LaserHarvest.choose(this, state)
                : drone.order.harvest(drone, state);
        if (harvest == null) return Result.MISSING;
        Result result = harvest.perform(level, drone, owner, pos);
        if (result == Result.HARVESTED) {
            green = drone.turret.escaping() ? Math.ceilDiv(harvest.cooldown(), 5) : harvest.cooldown();
            LaserSounds.fire(drone, Mode.HARVEST);
            PacketDistributor.sendToPlayersTrackingEntity(drone, new LaserPackets.Beam(start, hit.getLocation(), LaserPackets.Color.GREEN, drone.getId(), Vec3.ZERO));
        }
        return result;
    }

    void tick(ServerLevel level, DroneEntity drone) {
        if (green > 0) green--;
        if (orange > 0) orange--;
        if (aim > 0) {
            var owner = drone.owner(level);
            advance(drone, owner);
            if (!drone.turret.active() && drone.order == null && owner != null && aim == 0) owner.sendOverlayMessage(last.message());
        }
    }

    void advance(DroneEntity drone, @Nullable ServerPlayer owner) {
        if (mode == Mode.CANNON && drone.getHealth() <= CANNON_STRAIN) {
            cancel();
            last = Result.UNSAFE;
            return;
        }
        boolean automatic = drone.turret.active();
        boolean authorized = drone.order != null ? drone.order.track(drone, owner)
                : automatic ? drone.turret.track(drone, owner)
                : owner != null && owner.isCreative() && drone.canOpen(owner);
        if (!authorized || target == null || aimPoint == null
                || (mode != Mode.HARVEST && !hasCharge()) || (repeating && (owner == null || owner.containerMenu != owner.inventoryMenu))
                || readiness(drone) != (burst == null ? Result.AIMING : Result.BURST)) {
            cancel();
            return;
        }
        if (mode == Mode.RING) {
            sweep(drone, owner);
            return;
        }
        // Finish the turn early in a long charge. Only movement needs corrections after that.
        int turnTime = burst == null ? aim - Math.max(0, mode.aim - DroneEntity.MAX_TURN_TICKS) : aim;
        boolean aligned = drone.turn(aimPoint.subtract(drone.lensPivot()), Math.clamp(turnTime, 1, DroneEntity.MAX_TURN_TICKS));
        if (--aim > 0) return;
        if (!aligned) {
            aim = 1;
            return;
        }
        if (mode == Mode.HARVEST) {
            last = owner == null || harvestPos == null ? Result.CANCELLED : harvest(drone, owner, target, harvestPos);
            cancel();
            return;
        }
        if (burst == null && orange > 0) {
            last = Result.CANCELLED;
            cancel();
            return;
        }
        var shot = burst == null ? new LaserCombat(drone, mode) : burst;
        last = shot.fire(owner, aimPoint, charging);
        if (last == Result.FIRED) {
            if (shot.fired == 1) orange = mode.cooldown;
            if (shot.fired < mode.beams && drone.isAlive() && drone.power().enabled()) {
                burst = shot;
                if (charging.isEmpty()) charging = ItemStack.EMPTY;
                aimPoint = LaserCombat.aimPoint(drone, mode, target);
                aim = 1 + drone.getRandom().nextInt(2);
                return;
            }
        }
        burst = null;
        cancel();
        shot.finish(owner);
    }

    void follow(Vec3 point) {
        if (target != null && aimPoint != null) {
            aimPoint = aimPoint.add(point.subtract(target));
            target = point;
        }
    }

    private void sweep(DroneEntity drone, @Nullable ServerPlayer owner) {
        Vec3 direction = ring.direction();
        boolean aligned = drone.turn(direction, Math.clamp(aim - 5, 1, DroneEntity.MAX_TURN_TICKS));
        if (aim > 1) {
            aim--;
            return;
        }
        if (!aligned) return;
        if (ring.complete()) {
            var result = last;
            cancel();
            last = result;
            return;
        }
        if (ring.emitting()) {
            var shot = new LaserCombat(drone, Mode.RING);
            last = shot.fire(owner, drone.lensPivot().add(direction), charging);
            shot.finish(owner);
            if (last == Result.FIRED) orange = mode.cooldown;
            // A blocked sector is skipped without wear. A broken module stops the sweep.
            if (aim == 0 || !hasCharge() || DroneModule.remaining(charging) < mode.cost(charging)) {
                var result = last;
                cancel();
                last = result;
                return;
            }
        }
        ring.next();
    }

    void save(ValueOutput out) {
        ring.save(out, mode == Mode.RING && aim > 0);
        for (Family family : Family.values()) {
            ItemStack stack = modules.getItem(family.ordinal());
            if (!stack.isEmpty()) out.store("Module_" + family, ItemStack.CODEC, stack);
        }
        out.putString("LaserMode", mode.name());
        out.putInt("GreenDelay", green);
        out.putInt("OrangeDelay", orange);
        // A held key is local input. Never resume a repeat after a disconnect or reload.
        if (aim > 0 && target != null && aimPoint != null && !repeating) {
            out.store("LaserAimPoint", Vec3.CODEC, aimPoint);
            if (harvestPos != null) out.store("LaserHarvestPos", BlockPos.CODEC, harvestPos);
            if (burst != null) burst.save(out);
            out.putInt("LaserAim", aim);
            out.store("LaserTarget", Vec3.CODEC, target);
        }
    }

    void load(ValueInput in, boolean original, DroneEntity drone) {
        cancel();
        modules.clearContent();
        if (!original) return;
        ring.load(in);
        for (Family family : Family.values()) {
            in.read("Module_" + family, ItemStack.CODEC).filter(family::accepts)
                    .ifPresent(stack -> modules.setItem(family.ordinal(), stack));
        }
        for (Mode value : Mode.values()) {
            if (value.name().equals(in.getStringOr("LaserMode", ""))) mode = value;
        }
        green = Math.clamp(in.getIntOr("GreenDelay", 0), 0, 50);
        orange = Math.clamp(in.getIntOr("OrangeDelay", 0), 0, Mode.CANNON.cooldown);
        target = in.read("LaserTarget", Vec3.CODEC).orElse(null);
        if (target == null) return;
        if (mode == Mode.HARVEST) {
            harvestPos = in.read("LaserHarvestPos", BlockPos.CODEC).orElse(null);
            aimPoint = target;
            if (harvestPos != null) aim = Math.clamp(in.getIntOr("LaserAim", 0), 0, DroneEntity.MAX_TURN_TICKS);
            return;
        }
        aimPoint = in.read("LaserAimPoint", Vec3.CODEC).orElseGet(() -> LaserCombat.aimPoint(drone, mode, target));
        int fired = in.getIntOr("ClusterFired", 0);
        if (mode == Mode.CLUSTER && fired > 0 && fired < mode.beams
                && orange > 0 && in.getIntOr("LaserAim", 0) > 0) {
            burst = LaserCombat.resume(drone, in, fired);
            charging = combat();
            aim = Math.min(2, in.getIntOr("LaserAim", 0));
        } else if (Family.COMBAT.accepts(combat())) {
            // Preserve an in-flight Rapid shot from the original ten-tick aim. Shortening
            // it on load could finish aim before its saved cooldown and drop the shot.
            int maxSavedAim = mode == Mode.RAPID ? 10 : mode.aim;
            aim = Math.clamp(in.getIntOr("LaserAim", 0), 0, maxSavedAim);
            charging = combat();
        }
    }
}
