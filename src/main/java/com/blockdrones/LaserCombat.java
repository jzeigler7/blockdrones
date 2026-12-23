package com.blockdrones;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.blockdrones.LaserEmitter.Mode;
import com.blockdrones.LaserEmitter.Result;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EntityBasedExplosionDamageCalculator;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

final class LaserCombat {
    static final double SPREAD = 0.024;
    static final double CLUSTER_SPREAD = 0.16;

    private final DroneEntity drone;
    private final Mode mode;
    private final List<UUID> direct = new ArrayList<>();
    int fired;

    LaserCombat(DroneEntity drone, Mode mode) {
        this.drone = drone;
        this.mode = mode;
    }

    // Lock the deviated point before turning. Never roll a second deviation at emission.
    static Vec3 aimPoint(DroneEntity drone, Mode mode, Vec3 target) {
        Vec3 pivot = drone.lensPivot();
        Vec3 offset = target.subtract(pivot);
        var random = drone.getRandom();
        double spread = mode == Mode.CLUSTER ? CLUSTER_SPREAD : SPREAD;
        var ray = LaserRay.spread(pivot, offset.normalize(), Math.sqrt(random.nextDouble()) * spread,
                random.nextDouble() * 2 * Math.PI);
        return pivot.lerp(ray.end(), offset.length() / LaserRay.ORANGE);
    }

    Result fire(@Nullable ServerPlayer owner, Vec3 aim, ItemStack module) {
        var level = (ServerLevel) drone.level();
        Vec3 pivot = drone.lensPivot();
        Vec3 direction = aim.subtract(pivot).normalize();
        if (!(direction.lengthSqr() > 0.99)) return Result.CANCELLED;
        Vec3 start = LaserRay.lens(drone, aim);
        // Trace from inside the body so a tilted lens cannot peek through the adjacent cell.
        var ray = new LaserRay(pivot, start.add(direction.scale(LaserRay.ORANGE)));
        if (!ray.loaded(level, (int) Math.ceil(mode.radius * 2 + 1))) return Result.LOADED;
        var hit = ray.trace(level, drone);
        if (hit == null) return Result.LOADED;
        if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK
                && !LaserRay.hasGap(drone, block)) return Result.GAP;

        if (drone.order != null && !drone.order.safe(drone, owner, hit, mode)) return Result.BLOCKED;
        if (drone.turret.active() && !drone.turret.safe(drone, owner, hit, mode)) return Result.BLOCKED;

        // Reserve the entire trigger on the first emitted beam, including misses and last uses.
        if (fired == 0) {
            DroneModule.spend(module, mode.cost(module));
            drone.emitter.modules.setChanged();
        }
        fired++;
        // Internal chassis strain is the same on a mount and through armor. The emitter
        // checks the exact health cost on selection and on every tick through emission.
        if (mode == Mode.CANNON) drone.setHealth(drone.getHealth() - LaserEmitter.CANNON_STRAIN);
        LaserSounds.fire(drone, mode);
        Vec3 kick = drone.recoil(direction, mode);
        PacketDistributor.sendToPlayersTrackingEntity(drone,
                new LaserPackets.Beam(start, hit.getLocation(), LaserPackets.Color.ORANGE, drone.getId(), kick));
        impact(owner, hit);
        return Result.FIRED;
    }

    void impact(@Nullable ServerPlayer owner, HitResult hit) {
        var level = (ServerLevel) drone.level();
        if (hit instanceof EntityHitResult entity && permitted(owner, entity.getEntity())) {
            var id = entity.getEntity().getUUID();
            if (mode != Mode.RING || drone.emitter.ring.reserveHit(id)) direct.add(id);
        } else if (owner != null && owner.level() == level && hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK
                && !block.isWorldBorderHit() && owner.mayInteract(level, block.getBlockPos())) {
            explode(level, drone, owner, mode, hit.getLocation());
        }
    }

    // Group only confirmed hits. Vanilla hurt immunity would otherwise swallow later beams.
    void finish(@Nullable ServerPlayer owner) {
        if (direct.isEmpty() || !(drone.level() instanceof ServerLevel level)) return;
        Map<UUID, Integer> damage = new LinkedHashMap<>();
        for (UUID id : direct) damage.merge(id, mode.tenths / mode.beams, Integer::sum);
        direct.clear();
        damage.forEach((id, tenths) -> {
            Entity entity = level.getEntity(id);
            if (entity != null && entity.isAlive() && permitted(owner, entity)) {
                entity.hurtServer(level, drone.damageSources().mobAttack(drone), tenths / 10F);
            }
        });
    }

    void cancel() {
        if (drone.level() instanceof ServerLevel level) finish(drone.owner(level));
    }

    void save(ValueOutput out) {
        out.putInt("ClusterFired", fired);
        out.store("ClusterHits", UUIDUtil.CODEC.listOf(0, fired), direct);
    }

    static LaserCombat resume(DroneEntity drone, ValueInput in, int fired) {
        var burst = new LaserCombat(drone, Mode.CLUSTER);
        burst.fired = fired;
        in.read("ClusterHits", UUIDUtil.CODEC.listOf(0, fired)).ifPresent(burst.direct::addAll);
        return burst;
    }

    private static boolean permitted(@Nullable ServerPlayer owner, Entity entity) {
        if (owner == null) return !(entity instanceof Player);
        return owner.doTeamsAllowDamage(entity) && (!(entity instanceof Player player) || owner.canHarmPlayer(player));
    }

    static void explode(ServerLevel level, DroneEntity drone, ServerPlayer owner, Mode mode, Vec3 point) {
        var calculator = new EntityBasedExplosionDamageCalculator(drone) {
            @Override
            public boolean shouldBlockExplode(Explosion explosion, BlockGetter world, BlockPos pos, BlockState state, float power) {
                return owner.mayInteract(level, pos) && state.canEntityDestroy(level, pos, drone)
                        && super.shouldBlockExplode(explosion, world, pos, state, power);
            }

            @Override
            public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
                return permitted(owner, entity);
            }

            @Override
            public float getKnockbackMultiplier(Entity entity) {
                return permitted(owner, entity) ? 1 : 0;
            }
        };
        level.explode(drone, null, calculator, point, mode.radius, false, Level.ExplosionInteraction.MOB);
    }
}
