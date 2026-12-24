package com.blockdrones;

import java.util.*;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Stress a full crew and measure stalls independently of server tick cost. */
final class WideReplay {
    static volatile boolean done;
    static long start;
    private static final List<Long> ticks = new ArrayList<>();
    private static final Set<UUID> cutters = new HashSet<>(), farmers = new HashSet<>();
    private static final Map<UUID, Vec3> previous = new HashMap<>();
    private static final Map<UUID, Integer> flips = new HashMap<>(), idle = new HashMap<>();
    private static int lastChange, remaining = 480, pause, worstFlip, peak, offAxis, steps, longestWait;

    static void inspect(MinecraftServer server, int t) {
        if (done || start == 0 || t < 80) return;
        long cost = System.nanoTime() - start;
        var player = server.getPlayerList().getPlayers().getFirst();
        var level = player.level();
        var area = player.getBoundingBox().inflate(60);
        int cargo = 0, busy = 0, still = 0, squad = 0, count = 0, carrots = 0, harvested = 0, farming = 0;
        var detail = new StringBuilder();
        for (var d : level.getEntitiesOfClass(DroneEntity.class, area)) {
            count++;
            if (d.following()) squad++;
            cargo += d.power().inventory().countItem(Items.COBBLESTONE);
            carrots += d.power().inventory().countItem(Items.CARROT);
            if (farmers.contains(d.getUUID())) harvested += d.emitter.modules.getItem(1).getDamageValue();
            if (d.order == null) continue;
            var move = d.position().subtract(d.oldPosition());
            var id = d.getUUID();
            if (d.order.kind == SquadOrder.Kind.FARM_CROPS) {
                farming++;
                if (t % 200 == 0) detail.append(" ").append(d.getDroneNumber()).append("/").append(d.order.work)
                        .append("@").append(d.position()).append("->").append(d.order.goal);
                if (d.emitter.green > 0) farmers.add(id);
                if (move.length() > 0.05) {
                    steps++;
                    if (d.getLookAngle().y > -0.99) offAxis++;
                }
                continue;
            }
            if (d.order.action == null || d.order.action.recycling == null) continue;
            busy++;
            if (d.emitter.green > 0) cutters.add(id);
            var prior = previous.put(id, move);
            boolean flip = prior != null && prior.length() > 0.05 && move.length() > 0.05
                    && prior.normalize().dot(move.normalize()) < -0.85;
            worstFlip = Math.max(worstFlip, flips.compute(id, (k, v) -> flip ? (v == null ? 1 : v + 1) : 0));
            if (flips.get(id) >= 2) LogUtils.getLogger().info("Reversal {} at {} drone {} pos {} move {} goal {} pickup {}",
                    flips.get(id), t, d.getDroneNumber(), d.position(), move, d.order.goal, d.order.action.recycling.pursuing(d));
            boolean waiting = move.lengthSqr() < 1E-6 && d.emitter.green == 0;
            if (waiting) still++;
            longestWait = Math.max(longestWait, idle.compute(id, (k, v) -> waiting ? (v == null ? 1 : v + 1) : 0));
            if (t % 200 == 0) detail.append(" ").append(d.getDroneNumber()).append("@")
                    .append(d.blockPosition().toShortString()).append("->").append(BlockPos.containing(d.order.goal).toShortString());
        }
        peak = Math.max(peak, busy);
        if (busy > 0) ticks.add(cost);
        if (t < 170 || t % 5 != 0) return;
        int left = 0;
        for (var p : BlockPos.betweenClosed(-20,64,20,19,75,20)) if (!level.isEmptyBlock(p)) left++;
        if (left != remaining || lastChange == 0) lastChange = t;
        if (left > 0) pause = Math.max(pause, t - lastChange);
        remaining = left;
        int loose = level.getEntitiesOfClass(ItemEntity.class, area).stream().mapToInt(e -> e.getItem().getCount()).sum();
        if (t % 100 == 0) LogUtils.getLogger().info("Wide {} left {} cargo {} busy {} still {} loose {} pause {} idle {} flips {}{}",
                t, left, cargo - 12 * count, busy, still, loose, pause, longestWait, worstFlip, detail);
        if (t < 1750 && (t < 420 || (busy > 0 || farming > 0) && pause < 300)) return;
        done = true;
        if (left > 0 && left < 32) {
            for (var pos : BlockPos.betweenClosed(-20,64,20,19,75,20)) {
                if (!level.isEmptyBlock(pos)) LogUtils.getLogger().info("Uncut {} state {}", pos, level.getBlockState(pos));
            }
        }
        int beds = 0;
        for (var p : BlockPos.betweenClosed(-11,64,10,-5,64,12)) {
            if (level.getBlockState(p).is(Blocks.CARROTS) && !SquadCommand.mature(level.getBlockState(p))) beds++;
            else LogUtils.getLogger().info("Missed bed {} state {}", p, level.getBlockState(p));
        }
        LogUtils.getLogger().info("Field cuts {} carrots {} active {}", harvested, carrots, farming);
        ticks.sort(Long::compare);
        var p95 = ticks.isEmpty() ? 0 : ticks.get(ticks.size()*95/100) / 1e6;
        LogUtils.getLogger().info("Wide result t={} left={} cargo={} busy={} peak={} cutters={} farmers={} beds={} look={}/{} squad={} loose={} pause={} idle={} flips={} p95ms={}",
                t, left, cargo - 12 * count, busy, peak, cutters.size(), farmers.size(), beds, offAxis, steps, squad, loose, pause, longestWait, worstFlip, p95);
        boolean ok = count == 22 && farming == 0 && harvested == 21 && busy == 0 && peak == 16 && cutters.size() == 16 && left == 0 && cargo == 12 * count + 480
                && loose == 0 && level.getBlockState(new BlockPos(20,64,20)).is(Blocks.COBBLESTONE)
                && farmers.size() == 4 && beds == 21 && steps > 0 && offAxis == 0 && squad == 18
                && pause < 100 && worstFlip < 6;
        LogUtils.getLogger().info("CREW_CHECK {} wide", ok ? "PASS" : "FAIL");
    }
}
