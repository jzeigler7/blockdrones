package com.blockdrones;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EntityBasedExplosionDamageCalculator;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** One budget per server. Waiting drones retain their own cargo and death position. */
final class DroneBlasts {
    static final int PER_TICK = 2;
    private static final float CREEPER_RADIUS = 3;
    private static final float BASE = 0.5F;
    private static final float MAX = 1;
    private static final float TNT = 0.25F;
    private static final float POWDER = 0.0625F;

    private int tick;
    private int used;

    boolean reserve(int now) {
        if (tick != now) {
            tick = now;
            used = 0;
        }
        if (used >= PER_TICK) {
            return false;
        }
        used++;
        return true;
    }

    static void detonate(ServerLevel level, DroneEntity drone, Vec3 center) {
        var power = drone.power();
        float multiplier = consumeExplosives(power.inventory());
        // Radius also controls falloff. Scale the damage after vanilla computes exposure.
        var calculator = new EntityBasedExplosionDamageCalculator(drone) {
            @Override
            public float getEntityDamageAmount(Explosion explosion, Entity entity, float exposure) {
                return multiplier * super.getEntityDamageAmount(explosion, entity, exposure);
            }
        };
        level.explode(drone, null, calculator, center, CREEPER_RADIUS, false, Level.ExplosionInteraction.MOB);
        level.sendParticles(ParticleTypes.FLAME, center.x, center.y, center.z,
                (int) (48 * multiplier), 0.25, 0.25, 0.25, 0.24 * multiplier);

        // Only expose the remaining items to the world after this blast has finished.
        var offset = center.subtract(drone.position());
        drone.spawnAtLocation(level, drone.armor().removeItemNoUpdate(0), offset);
        for (var family : DroneModule.Family.values()) {
            drone.spawnAtLocation(level, drone.emitter.modules.removeItemNoUpdate(family.ordinal()), offset);
        }
        for (var stack = power.takeStack(); !stack.isEmpty(); stack = power.takeStack()) {
            drone.spawnAtLocation(level, stack, offset);
        }
        drone.spawnAtLocation(level, power.chest.removeItemNoUpdate(0), offset);
    }

    static float consumeExplosives(Container inventory) {
        float strength = consume(inventory, Items.TNT, TNT, BASE);
        return consume(inventory, Items.GUNPOWDER, POWDER, strength);
    }

    private static float consume(Container inventory, Item item, float contribution, float strength) {
        for (int slot = 0; slot < inventory.getContainerSize() && strength < MAX; slot++) {
            if (inventory.getItem(slot).is(item)) {
                int needed = (int) ((MAX - strength) / contribution);
                strength += inventory.removeItem(slot, needed).getCount() * contribution;
            }
        }
        return strength;
    }
}
