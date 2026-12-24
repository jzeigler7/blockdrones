package com.blockdrones;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Count distinct workers that actually fired as well as final resources. */
final class ReinforcementReplay {
    private static final Set<UUID> farmers = new HashSet<>(), loggers = new HashSet<>(), cutters = new HashSet<>();
    private static boolean reported, overlap, idlePickup;
    private static final Set<UUID> flight = new HashSet<>();
    private static final java.util.Map<UUID, Integer> wear = new java.util.HashMap<>();
    private static int shots, offAxis;

    static void inspect(MinecraftServer server, int t, boolean harvest) {
        var player = server.getPlayerList().getPlayers().getFirst();
        var level = player.level();
        var area = player.getBoundingBox().inflate(60);
        int busy = 0, squad = 0, carrots = 0, logs = 0, cobble = 0, gold = 0;
        var jobs = new StringBuilder();
        boolean sample = server.getTickCount() % 40 == 0;
        for (var d : level.getEntitiesOfClass(DroneEntity.class, area)) {
            if (d.following()) squad++;
            var inv = d.power().inventory();
            gold += inv.countItem(Items.GOLD_INGOT);
            carrots += inv.countItem(Items.CARROT);
            logs += inv.countItem(Items.OAK_LOG);
            cobble += inv.countItem(Items.COBBLESTONE);
            if (d.order == null) continue;
            busy++;
            var motion = d.position().subtract(d.oldPosition());
            if (d.order.kind == SquadOrder.Kind.FARM_CROPS && motion.length() > 0.1
                    && d.getLookAngle().dot(motion.normalize()) > 0.92) flight.add(d.getUUID());
            if (sample) jobs.append(" ").append(d.getDroneNumber()).append("/").append(d.order.kind)
                    .append("#").append(d.emitter.modules.getItem(DroneModule.Family.AGRICULTURAL.ordinal()).getDamageValue())
                    .append("@").append(d.blockPosition().toShortString()).append("->")
                    .append(BlockPos.containing(d.order.goal).toShortString());
            if (d.order.kind == SquadOrder.Kind.FARM_CROPS) {
                int damage = d.emitter.modules.getItem(DroneModule.Family.AGRICULTURAL.ordinal()).getDamageValue();
                if (damage > wear.getOrDefault(d.getUUID(), 0)) {
                    shots++;
                    if (d.getLookAngle().y > -0.9999) offAxis++;
                    wear.put(d.getUUID(), damage);
                }
            }
            if (d.emitter.green == 0) continue;
            switch (d.order.kind) {
                case FARM_CROPS -> farmers.add(d.getUUID());
                case LOG -> loggers.add(d.getUUID());
                case ACTION -> cutters.add(d.getUUID());
                default -> { }
            }
        }
        if (harvest && gold == 7 && squad == 0 && busy == 0) idlePickup = true;
        if (harvest && carrots > 0 && !overlap) {
            for (var pos : BlockPos.betweenClosed(-11, 64, 10, -5, 64, 12)) {
                if (SquadCommand.mature(level.getBlockState(pos))) {
                    overlap = true;
                    break;
                }
            }
        }
        if (!sample && t < 1150) return;
        int beds = 0, tree = 0, wall = 0;
        for (var pos : BlockPos.betweenClosed(-11, 64, 10, -5, 64, 12)) {
            var state = level.getBlockState(pos);
            if (state.is(Blocks.CARROTS) && !SquadCommand.mature(state)) beds++;
        }
        for (var pos : BlockPos.betweenClosed(7, 64, 8, 11, 70, 12)) if (!level.isEmptyBlock(pos)) tree++;
        for (var pos : BlockPos.betweenClosed(-1, 64, 14, 1, 67, 14)) if (!level.isEmptyBlock(pos)) wall++;
        int loose = level.getEntitiesOfClass(ItemEntity.class, area).stream().mapToInt(e -> e.getItem().getCount()).sum();
        if (sample) LogUtils.getLogger().info("Reinforce {} squad {} crews {}/{}/{} beds {} tree {} wall {} cargo {}/{}/{} loose {} jobs{}",
                t, squad, farmers.size(), loggers.size(), cutters.size(), beds, tree, wall, carrots, logs, cobble, loose, jobs);
        if (t >= 1150 && !reported) {
            reported = true;
            LogUtils.getLogger().info("Pickup gold {} idle {} concurrent {} facing {} cuts {} off axis {}",
                    gold, idlePickup, overlap, flight.size(), shots, offAxis);
            boolean ok = (!harvest || gold == 7 && idlePickup && overlap && flight.size() == 4)
                    && player.gameMode() == GameType.SURVIVAL && squad == (harvest ? 11 : 12) && busy == 0
                    && farmers.size() == (harvest ? 4 : 3) && loggers.size() == 3 && cutters.size() == 5
                    && shots == 21 && offAxis == 0 && beds == 21 && tree == 0 && wall == 0 && carrots >= 21 && logs == 5 && cobble == 228 && loose == 0;
            LogUtils.getLogger().info("CREW_CHECK {} reinforcement", ok ? "PASS" : "FAIL");
        }
    }
}
