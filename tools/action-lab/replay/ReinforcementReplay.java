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
    private static boolean reported;

    static void inspect(MinecraftServer server, int t) {
        var player = server.getPlayerList().getPlayers().getFirst();
        var level = player.level();
        var area = player.getBoundingBox().inflate(60);
        int busy = 0, squad = 0, carrots = 0, logs = 0, cobble = 0;
        var jobs = new StringBuilder();
        boolean sample = server.getTickCount() % 40 == 0;
        for (var d : level.getEntitiesOfClass(DroneEntity.class, area)) {
            if (d.following()) squad++;
            var inv = d.power().inventory();
            carrots += inv.countItem(Items.CARROT);
            logs += inv.countItem(Items.OAK_LOG);
            cobble += inv.countItem(Items.COBBLESTONE);
            if (d.order == null) continue;
            busy++;
            if (sample) jobs.append(" ").append(d.getDroneNumber()).append("/").append(d.order.kind)
                    .append("@").append(d.blockPosition().toShortString()).append("->")
                    .append(BlockPos.containing(d.order.goal).toShortString());
            if (d.emitter.green == 0) continue;
            switch (d.order.kind) {
                case FARM_CROPS -> farmers.add(d.getUUID());
                case LOG -> loggers.add(d.getUUID());
                case ACTION -> cutters.add(d.getUUID());
                default -> { }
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
            boolean ok = player.gameMode() == GameType.SURVIVAL && squad == 12 && busy == 0
                    && farmers.size() == 3 && loggers.size() == 3 && cutters.size() == 5
                    && beds == 21 && tree == 0 && wall == 0 && carrots >= 21 && logs == 5 && cobble == 228 && loose == 0;
            LogUtils.getLogger().info("CREW_CHECK {} reinforcement", ok ? "PASS" : "FAIL");
        }
    }
}
