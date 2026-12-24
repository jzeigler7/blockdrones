package com.blockdrones;

import com.mojang.logging.LogUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;

/** Observe the two shots without assigning a target or altering the actors. */
final class SentryReplay {
    static volatile boolean done;
    private static Mob attacker, nearer;
    private static boolean acquired, firstHit, secondHit;
    private static int firstTick = -1, interval;

    static void inspect(MinecraftServer server, int t) {
        if (done) return;
        var player = server.getPlayerList().getPlayers().getFirst();
        var level = player.level();
        var area = player.getBoundingBox().inflate(24);
        if (attacker == null || nearer == null) {
            for (var mob : level.getEntitiesOfClass(Mob.class, area, m -> m.getType() == EntityTypes.HUSK)) {
                if (mob.getX() > 0) attacker = mob;
                else nearer = mob;
            }
        }
        var drones = level.getEntitiesOfClass(DroneEntity.class, area);
        if (attacker == null || nearer == null || drones.size() != 1) {
            if (t > 400) {
                done = true;
                LogUtils.getLogger().error("CREW_CHECK FAIL sentry actors missing");
            }
            return;
        }
        var drone = drones.getFirst();
        var laser = drone.emitter;
        int wear = laser.combat().getDamageValue();
        if (drone.docked() && laser.aim == LaserEmitter.Mode.STANDARD.aim - 1 && wear == 0) {
            var contacts = Turret.contacts(drone, player);
            acquired = attacker.getTarget() == player && nearer.getTarget() == null
                    && drone.distanceToSqr(nearer) < drone.distanceToSqr(attacker)
                    && contacts.size() == 2 && contacts.contains(attacker) && contacts.contains(nearer);
        }
        if (laser.last == LaserEmitter.Result.FIRED && laser.orange == LaserEmitter.Mode.STANDARD.cooldown) {
            if (firstTick < 0) {
                firstTick = server.getTickCount();
                firstHit = !attacker.isAlive() && nearer.getHealth() == 20 && wear == 4;
            } else {
                interval = server.getTickCount() - firstTick;
                secondHit = !nearer.isAlive() && wear == 8;
            }
        }
        if (!secondHit && t < 450) return;
        done = true;
        boolean ok = player.gameMode() == GameType.SURVIVAL && player.getHealth() == 20
                && drone.docked() && drone.turret.active() && acquired && firstHit && secondHit
                && interval >= LaserEmitter.Mode.STANDARD.cooldown;
        LogUtils.getLogger().info("Sentry t={} docked={} acquired={} first={} second={} interval={} wear={} attacker={} nearer={}",
                t, drone.docked(), acquired, firstHit, secondHit, interval, wear, attacker.getHealth(), nearer.getHealth());
        LogUtils.getLogger().info("CREW_CHECK {} sentry", ok ? "PASS" : "FAIL");
    }
}
