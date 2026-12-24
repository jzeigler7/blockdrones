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

/** Iron cutters exhaust their eligible cuts long before the obsidian is gone. */
final class CleanupReplay {
    static volatile boolean done;
    private static final Set<UUID> helpers = new HashSet<>();
    private static int peak, parallel, earlyCargo;

    static void inspect(MinecraftServer server, int t) {
        if (done || t < 80) return;
        var player = server.getPlayerList().getPlayers().getFirst();
        var level = player.level();
        var area = player.getBoundingBox().inflate(40);
        int left = 0, hard = 0;
        for (var pos : BlockPos.betweenClosed(-2,64,14,2,67,14)) {
            if (!level.isEmptyBlock(pos)) left++;
            if (level.getBlockState(pos).is(Blocks.OBSIDIAN)) hard++;
        }
        int busy = 0, squad = 0, collected = 0, active = 0, cobble = 0, obsidian = 0, cuts = 0;
        for (var d : level.getEntitiesOfClass(DroneEntity.class, area)) {
            if (d.following()) squad++;
            var inv = d.power().inventory();
            int stone = inv.countItem(Items.COBBLESTONE) - 12;
            int dark = inv.countItem(Items.OBSIDIAN);
            cobble += stone;
            obsidian += dark;
            var tool = d.emitter.modules.getItem(DroneModule.Family.EXTRACTION.ordinal());
            cuts += tool.getDamageValue();
            if (d.order == null || d.order.action == null || d.order.action.recycling == null) continue;
            busy++;
            if (hard >= 2 && tool.getDamageValue() > 0 && tool.getItem() instanceof DroneModule module
                    && module.tier == DroneModule.Tier.IRON) {
                if (d.order.action.recycling.pursuing(d)) active++;
                if (stone + dark > 0) helpers.add(d.getUUID());
                collected += stone + dark;
            }
        }
        peak = Math.max(peak, busy);
        parallel = Math.max(parallel, active);
        earlyCargo = Math.max(earlyCargo, collected);
        if (t < 950 && (t < 120 || busy > 0)) return;
        done = true;
        int loose = level.getEntitiesOfClass(ItemEntity.class, area).size();
        boolean ok = player.gameMode() == GameType.SURVIVAL && peak == 5 && squad == 5 && busy == 0
                && parallel >= 2 && helpers.size() >= 2 && cuts == 20 && left == 0 && loose == 0
                && cobble == 8 && obsidian == 12 && level.getBlockState(new BlockPos(3,64,14)).is(Blocks.COBBLESTONE);
        LogUtils.getLogger().info("Cleanup t={} cutters={} left={} cuts={} parallel={} helpers={} earlyCargo={} cargo={}/{} loose={} busy={} squad={}",
                t, peak, left, cuts, parallel, helpers.size(), earlyCargo, cobble, obsidian, loose, busy, squad);
        LogUtils.getLogger().info("CREW_CHECK {} cleanup", ok ? "PASS" : "FAIL");
    }
}
