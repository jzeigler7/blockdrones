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

/** Observe actual server ticks after simulated input on a disposable Survival copy. */
final class ReliabilityReplay {
    static volatile boolean done;
    private static final Set<UUID> farmers = new HashSet<>();
    private static int meals = 4, charging, initialBeds = -1;
    private static boolean premature, emitted;
    private static int chargeStart = -1, elapsed;

    static void inspect(MinecraftServer server, int t) {
        if (done || t < 80) return;
        var player = server.getPlayerList().getPlayers().getFirst();
        var level = player.level();
        var area = player.getBoundingBox().inflate(48);
        int cuts = 0, active = 0, beds = 0, stock = 0, wear = 0, squad = 0;
        for (var p : BlockPos.betweenClosed(-11,64,10,-5,64,12)) {
            var state = level.getBlockState(p);
            if (state.is(Blocks.CARROTS) && !SquadCommand.mature(state)) beds++;
        }
        for (var d : level.getEntitiesOfClass(DroneEntity.class, area)) {
            if (d.order != null) active++;
            if (d.following()) squad++;
            stock += d.power().inventory().countItem(Items.BONE_MEAL);
            int damage = d.emitter.modules.getItem(1).getDamageValue();
            if (damage > 0) farmers.add(d.getUUID());
            cuts += damage;
            var module = d.emitter.combat();
            if (module.isEmpty()) continue;
            wear += module.getDamageValue();
            if (d.emitter.aim > 0 && d.emitter.mode == LaserEmitter.Mode.CANNON) {
                // DroneEntity starts and advances the charge in the same
                // tick. At Post we observe 99 .. 1, then 0 on emission.
                if (chargeStart < 0) chargeStart = server.getTickCount();
                charging++;
                premature |= d.emitter.aim != 100 - charging || wear != 0 || d.emitter.orange != 0 || d.getHealth() != 10;
            }
            if (d.emitter.last == LaserEmitter.Result.FIRED && d.emitter.orange == LaserEmitter.Mode.CANNON.cooldown
                    && d.getHealth() == 8 && wear == 32 && d.emitter.aim == 0) {
                emitted = true;
                elapsed = server.getTickCount() - chargeStart + 1;
            }
        }
        if (stock < meals) {
            if (initialBeds < 0) initialBeds = beds;
            premature |= beds != 21 || cuts != 21;
            meals = stock;
        }
        if (t < 1200 && (t < 350 || active != 0)) return;
        done = true;
        int loose = level.getEntitiesOfClass(ItemEntity.class, area).stream()
                .mapToInt(e -> e.getItem().is(Items.CARROT) ? e.getItem().getCount() : 0).sum();
        boolean impact = level.isEmptyBlock(new BlockPos(6,67,20));
        boolean ok = player.gameMode() == GameType.SURVIVAL && active == 0 && squad == 1
                && farmers.size() == 4 && cuts == 21 && initialBeds == 21 && beds == 21 && meals < 4 && loose == 0
                && !premature && charging == 99 && elapsed == 100 && emitted && wear == 32 && impact;
        LogUtils.getLogger().info("Reliability t={} farmers={} cuts={} firstMealBeds={} beds={} mealLeft={} loose={} active={} followers={} charge={} fired={} wear={} impact={} premature={}",
                t, farmers.size(), cuts, initialBeds, beds, meals, loose, active, squad, elapsed, emitted, wear, impact, premature);
        LogUtils.getLogger().info("CREW_CHECK {} reliability", ok ? "PASS" : "FAIL");
    }
}
