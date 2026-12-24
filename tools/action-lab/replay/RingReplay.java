package com.blockdrones;

import java.util.List;

import com.mojang.logging.LogUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;

/** Two independent real-time sweeps. Never assign targets or advance the laser here. */
final class RingReplay {
    static volatile boolean done;
    private static final RingReplay flat = new RingReplay(), slope = new RingReplay();
    private List<LivingEntity> targets = List.of();
    private int shots;
    private float highest, lowest;
    private boolean finished;

    private void observe(DroneEntity drone, ServerPlayer player) {
        var laser = drone.emitter;
        if (finished || !drone.turret.active() || laser.mode != LaserEmitter.Mode.RING) return;
        if (laser.aim == LaserEmitter.Mode.RING.aim - 1) {
            targets = Turret.contacts(drone, player);
        }
        if (laser.last == LaserEmitter.Result.FIRED && laser.orange == LaserEmitter.Mode.RING.cooldown) {
            shots++;
            highest = Math.min(highest, drone.getXRot());
            lowest = Math.max(lowest, drone.getXRot());
        }
        if (laser.aim > 0 || shots == 0) return;
        finished = laser.ring.complete() && shots == 24 && laser.combat().getDamageValue() == 24
                && drone.getHealth() == 10 && targets.size() == 4
                && targets.stream().allMatch(e -> e.getType() == EntityTypes.HUSK && !e.isAlive());
    }

    static void inspect(MinecraftServer server, int t) {
        if (done || t < 80) return;
        var player = server.getPlayerList().getPlayers().getFirst();
        var area = player.getBoundingBox().inflate(32);
        int docked = 0;
        for (var drone : player.level().getEntitiesOfClass(DroneEntity.class, area)) {
            if (!drone.docked()) continue;
            docked++;
            (drone.getX() < 0 ? flat : slope).observe(drone, player);
        }
        if (t < 550 && !(flat.finished && slope.finished)) return;
        done = true;
        boolean ok = player.gameMode() == GameType.SURVIVAL && player.getHealth() == 20 && docked == 2
                && flat.finished && slope.finished && flat.highest == 0 && flat.lowest == 0
                && slope.highest < -30 && slope.lowest > 30;
        LogUtils.getLogger().info("Ring t={} docked={} flat={} contacts={} shots={} pitch={}..{} slope={} contacts={} shots={} pitch={}..{}",
                t, docked, flat.finished, flat.targets.size(), flat.shots, flat.highest, flat.lowest,
                slope.finished, slope.targets.size(), slope.shots, slope.highest, slope.lowest);
        LogUtils.getLogger().info("CREW_CHECK {} ring", ok ? "PASS" : "FAIL");
    }
}
