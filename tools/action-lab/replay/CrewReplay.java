package com.blockdrones;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Test-Crew.ps1 only. Simulate client input and measure outcomes on the integrated server. */
@EventBusSubscriber(modid = "blockdrones", value = Dist.CLIENT)
public final class CrewReplay {
    private static final String RING = "Drone Ring Lab";
    private static final String SENTRY = "Drone Sentry Lab";
    private static final String RELIABILITY = "Drone Reliability Lab";
    private static final String CLEANUP = "Drone Cleanup Lab";
    private static final String WIDE = "Drone Wide Lab";
    private static final String WORLD = "Drone Crew Lab";
    private static final String REINFORCE = "Drone Reinforcement Lab";
    private static final String HARVEST = "Drone Harvest Lab";
    private static volatile int tick;
    private static int elapsed;
    private static final java.util.Set<String> passed = new java.util.TreeSet<>();

    private static void key(int code) {
        var event = new KeyEvent(code, 0, 0);
        var key = InputConstants.Type.KEYBOARD.getOrCreate(code);
        KeyMapping.set(key, true);
        KeyMapping.click(key);
        NeoForge.EVENT_BUS.post(new InputEvent.Key(event, InputConstants.PRESS));
        KeyMapping.set(key, false);
        NeoForge.EVENT_BUS.post(new InputEvent.Key(event, InputConstants.RELEASE));
    }

    private static void type(Minecraft client, String code) {
        var screen = client.gui.screen();
        if (screen == null) return;
        code.chars().forEach(c -> screen.charTyped(new CharacterEvent(c)));
        screen.keyPressed(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
    }

    private static void aim(Minecraft client, double x, double y, double z) {
        var player = client.player;
        var delta = new Vec3(x + 0.5, y, z + 0.5).subtract(player.getEyePosition()).normalize();
        player.setYRot((float) Math.toDegrees(Math.atan2(-delta.x, delta.z)));
        player.setXRot((float) -Math.toDegrees(Math.asin(delta.y)));
        player.setYHeadRot(player.getYRot());
    }

    @SubscribeEvent
    public static void input(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        // A stale IDE test class must never drive or close a normal client.
        if (elapsed == 0 && !client.gameDirectory.toPath().toAbsolutePath().normalize()
                .getFileName().toString().matches("crew-[a-f0-9]{32}")) return;
        if (++elapsed > 3000) {
            client.stop();
            return;
        }
        if (client.player == null || client.level == null || client.getSingleplayerServer() == null) return;
        var world = client.getSingleplayerServer().getWorldData().getLevelName();
        if (!RING.equals(world) && !SENTRY.equals(world) && !RELIABILITY.equals(world) && !CLEANUP.equals(world)
                && !WIDE.equals(world) && !WORLD.equals(world) && !REINFORCE.equals(world) && !HARVEST.equals(world)) return;
        if (client.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen) client.gui.screen().onClose();
        if (tick == 0 && (client.gui.screen() != null || !client.player.onGround())) return;
        int t = ++tick;
        if (RING.equals(world)) {
            if (t < 200) aim(client, -10, 64.95, 14);
            else aim(client, 10, 69.95, 14);
            switch (t) {
                case 20, 23 -> key(InputConstants.KEY_CAPSLOCK);
                case 80, 225 -> mouse(client, InputConstants.PRESS);
                case 81, 226 -> mouse(client, InputConstants.RELEASE);
            }
            if (RingReplay.done || t > 600) client.stop();
            return;
        }
        if (SENTRY.equals(world)) {
            aim(client, 0, 64.95, 7);
            switch (t) {
                case 20, 23 -> key(InputConstants.KEY_CAPSLOCK);
                case 80 -> mouse(client, InputConstants.PRESS);
                case 81 -> mouse(client, InputConstants.RELEASE);
            }
            if (SentryReplay.done || t > 500) client.stop();
            return;
        }
        if (RELIABILITY.equals(world)) {
            if (t < 110) aim(client, -8, 64.3, 10);
            else aim(client, 6, 67.5, 20);
            switch (t) {
                case 20, 23 -> key(InputConstants.KEY_CAPSLOCK);
                case 110 -> key(InputConstants.KEY_J);
                case 115 -> type(client, "can");
                case 80, 83, 86, 89, 145 -> mouse(client, InputConstants.PRESS);
                case 81, 84, 87, 90, 146 -> mouse(client, InputConstants.RELEASE);
            }
            if (ReliabilityReplay.done || t > 1250) client.stop();
            return;
        }
        if (CLEANUP.equals(world)) {
            aim(client, 0, 65.5, 14);
            switch (t) {
                case 20, 23 -> key(InputConstants.KEY_CAPSLOCK);
                case 50 -> key(InputConstants.KEY_J);
                case 55 -> type(client, "rclw");
                case 80 -> mouse(client, InputConstants.PRESS);
                case 81 -> mouse(client, InputConstants.RELEASE);
            }
            if (CleanupReplay.done || t > 1000) client.stop();
            return;
        }
        if (WIDE.equals(world)) {
            if (t < 110) aim(client, -8, 64.3, 10);
            else aim(client, 0, 67.5, 20);
            if (t == 20 || t == 23) key(InputConstants.KEY_CAPSLOCK);
            if (t == 110) key(InputConstants.KEY_J);
            if (t == 115) type(client, "rclw");
            if (t >= 80 && t < 92 || t >= 140 && t < 167) {
                if (t % 3 == 2) mouse(client, InputConstants.PRESS);
                if (t % 3 == 0) mouse(client, InputConstants.RELEASE);
            }
            if (WideReplay.done || t > 1800) client.stop();
            return;
        }
        // Let the delayed gold stack become available while every drone
        // is still idle. Keep the original spacing of the actual orders.
        if (HARVEST.equals(world)) t -= 60;
        if (REINFORCE.equals(world) || HARVEST.equals(world)) {
            if (t < 110) aim(client, -8, 64.3, 10);
            else if (t < 180) aim(client, 9, 65.5, 10);
            else aim(client, 0, 65.5, 14);
            switch (t) {
                case 20, 23 -> key(InputConstants.KEY_CAPSLOCK);
                case 190 -> key(InputConstants.KEY_J);
                case 195 -> type(client, "rclw");
                case 89, 90 -> {
                    if (HARVEST.equals(world)) mouse(client, t == 89 ? InputConstants.PRESS : InputConstants.RELEASE);
                }
                case 80, 83, 86, 145, 148, 151, 230, 233, 236 -> mouse(client, InputConstants.PRESS);
                case 81, 84, 87, 146, 149, 152, 231, 234, 237 -> mouse(client, InputConstants.RELEASE);
                case 1200 -> client.stop();
            }
            return;
        }
        if (t < 85) aim(client, 0, 64, 14);
        else if (t < 103) aim(client, Math.min(6, t - 85), 64 + (t - 85) * 0.4, 14);
        else if (t < 149) aim(client, 0, 65.6, 14);
        else if (t < 255) aim(client, -12, 65.6, 3);
        else if (t < 358) aim(client, 9, 65.6, 12);
        else if (t < 475) aim(client, 0, 64, 1);
        else if (t < 745) aim(client, -1.4, 66.9, 1);
        else if (t < 1040) aim(client, -11, 64.5, 12);
        else if (t < 1560) aim(client, 11, 66.5, 12);
        else aim(client, 0, 64, 14);
        switch (t) {
            case 20, 23 -> key(InputConstants.KEY_CAPSLOCK);
            case 45, 380, 480, 1580, 1634 -> key(InputConstants.KEY_J);
            case 50, 1636 -> type(client, "shel");
            case 385, 1585 -> type(client, "wall");
            case 485 -> type(client, "rclw");
            case 83, 148, 154, 252, 262, 357, 423, 510, 790, 1090, 1630, 1639, 1750 -> mouse(client, InputConstants.PRESS);
            case 103, 150, 156, 254, 264, 359, 425, 512, 792, 1092, 1632, 1646, 1752 -> mouse(client, InputConstants.RELEASE);
            case 1810 -> client.stop();
        }
    }

    private static void mouse(Minecraft client, int action) {
        client.mouseHandler.onButton(client.getWindow().handle(), new MouseButtonInfo(InputConstants.MOUSE_BUTTON_RIGHT, 0), action);
    }

    @SubscribeEvent
    public static void begin(ServerTickEvent.Pre event) {
        if (tick > 0 && WIDE.equals(event.getServer().getWorldData().getLevelName())) WideReplay.start = System.nanoTime();
    }

    @SubscribeEvent
    public static void inspect(ServerTickEvent.Post event) {
        var server = event.getServer();
        int t = tick;
        if (t < 1 || server.getPlayerList().getPlayers().isEmpty()) return;
        if (RING.equals(server.getWorldData().getLevelName())) {
            RingReplay.inspect(server, t);
            return;
        }
        if (SENTRY.equals(server.getWorldData().getLevelName())) {
            SentryReplay.inspect(server, t);
            return;
        }
        if (RELIABILITY.equals(server.getWorldData().getLevelName())) {
            ReliabilityReplay.inspect(server, t);
            return;
        }
        if (CLEANUP.equals(server.getWorldData().getLevelName())) {
            CleanupReplay.inspect(server, t);
            return;
        }
        if (WIDE.equals(server.getWorldData().getLevelName())) {
            WideReplay.inspect(server, t);
            return;
        }
        boolean harvest = HARVEST.equals(server.getWorldData().getLevelName());
        if (harvest || REINFORCE.equals(server.getWorldData().getLevelName())) {
            ReinforcementReplay.inspect(server, harvest ? t - 60 : t, harvest);
            return;
        }
        if (!WORLD.equals(server.getWorldData().getLevelName())) return;
        var player = server.getPlayerList().getPlayers().getFirst();
        var level = player.level();
        int settled = 0, squad = 0, green = 0, busy = 0;
        int cobble = player.getInventory().countItem(Items.COBBLESTONE);
        int obsidian = player.getInventory().countItem(Items.OBSIDIAN);
        var area = player.getBoundingBox().inflate(60);
        for (var drone : level.getEntitiesOfClass(DroneEntity.class, area)) {
            if (drone.following()) squad++;
            if (drone.emitter.green > 0) green++;
            if (drone.order != null) {
                busy++;
                if (drone.order.shielding() && drone.position().closerThan(drone.order.goal, 0.001)) settled++;
            }
            cobble += drone.power().inventory().countItem(Items.COBBLESTONE);
            obsidian += drone.power().inventory().countItem(Items.OBSIDIAN);
        }
        int front = 0, old = 0, bend = 0, spared = 0;
        for (var pos : BlockPos.betweenClosed(-1, 64, 1, 1, 66, 1)) if (!level.isEmptyBlock(pos)) front++;
        for (var pos : BlockPos.betweenClosed(-11, 64, 12, -9, 66, 12)) if (!level.isEmptyBlock(pos)) old++;
        for (var pos : BlockPos.betweenClosed(9, 64, 12, 11, 66, 14)) if (!level.isEmptyBlock(pos)) bend++;
        for (var pos : BlockPos.betweenClosed(8, 64, 12, 8, 66, 12)) if (!level.isEmptyBlock(pos)) spared++;
        int loose = level.getEntitiesOfClass(ItemEntity.class, area).stream().mapToInt(e -> e.getItem().getCount()).sum();
        if (server.getTickCount() % 20 == 0) LogUtils.getLogger().info(
                "Crew tick {} settled {} busy {} green {} walls {}/{}/{}/{} cargo {}/{} loose {}",
                t, settled, busy, green, front, old, bend, spared, cobble, obsidian, loose);
        if (squad != 18 || player.gameMode() != GameType.SURVIVAL || spared != 3) return;
        if (settled == 17) {
            if (t < 148) passed.add("first");
            if (t > 170 && t < 252) passed.add("second");
            if (t > 275 && t < 357) passed.add("third");
            if (t > 1650 && t < 1750) passed.add("fourth");
        }
        if (t < 510 && front == 9 && cobble + obsidian == 441) passed.add("built");
        if (green > 1) passed.add(t < 790 ? "near-parallel" : t < 1090 ? "old-parallel" : "bend-parallel");
        if (busy == 0 && loose == 0 && front == 0) {
            if (t > 510 && t < 790 && cobble == 432 && obsidian == 18) passed.add("near");
            if (t > 790 && t < 1090 && old == 0 && cobble == 441 && obsidian == 18) passed.add("old");
            if (t > 1090 && t < 1560 && old == 0 && bend == 0 && cobble == 453 && obsidian == 21) passed.add("bend");
            if (t > 1760 && passed.add("released")) {
                LogUtils.getLogger().info("CREW_CHECK {} {}", passed.size() == 12 ? "PASS" : "FAIL", passed);
            }
        }
    }
}
