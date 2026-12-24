package com.blockdrones.client;

import com.blockdrones.Blockdrones;
import com.blockdrones.DroneMenu;
import com.blockdrones.DroneRoster;
import com.blockdrones.LaserPackets;
import com.blockdrones.LaserPackets.Action;
import net.minecraft.core.particles.DustParticleOptions;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@EventBusSubscriber(modid = Blockdrones.MOD_ID, value = Dist.CLIENT)
public final class DroneScreens {
    static final KeyMapping TRIGGER = new KeyMapping("key.blockdrones.trigger", InputConstants.KEY_V,
            KeyMapping.Category.GAMEPLAY);
    private static int selected;
    private static boolean rapid, wasDown;
    private static int heldDrone, nextRepeat;

    static void select(DroneMenu menu) {
        selected = menu.droneId();
        rapid = menu.rapid();
    }
    static final KeyMapping PANEL = new KeyMapping("key.blockdrones.panel", InputConstants.KEY_K,
            KeyMapping.Category.GAMEPLAY);

    @SubscribeEvent
    static void menus(RegisterMenuScreensEvent event) {
        event.register(Blockdrones.MENU.get(), DroneScreen::new);
    }

    @SubscribeEvent
    static void keys(RegisterKeyMappingsEvent event) {
        event.register(PANEL);
        event.register(TRIGGER);
    }

    @SubscribeEvent
    static void packets(RegisterClientPayloadHandlersEvent event) {
        event.register(LaserPackets.Beam.TYPE, (beam, context) -> {
            var level = Minecraft.getInstance().level;
            if (level == null) return;
            if (beam.kick().lengthSqr() > 0 && level.getEntity(beam.drone()) instanceof com.blockdrones.DroneEntity drone) {
                DroneRenderer.launch(drone, beam.kick());
            }
            int color = switch (beam.color()) {
                case ORANGE -> 0xff7415;
                case GREEN -> 0x55ff68;
                case RED -> 0xff253d;
                case WHITE -> 0xffffff;
                case BLUE -> 0x319dff;
            };
            var dust = new DustParticleOptions(color, 0.85F);
            int steps = Math.min(384, (int) Math.ceil(12 * beam.start().distanceTo(beam.end())));
            for (int i = 0; i <= steps; i++) {
                var point = beam.start().lerp(beam.end(), i / (double) Math.max(1, steps));
                level.addParticle(dust, true, true, point.x, point.y, point.z, 0, 0, 0);
            }
        });
        event.register(DroneRoster.Page.TYPE, (page, context) -> {
            if (Minecraft.getInstance().gui.screen() instanceof CivilizationScreen screen) {
                screen.receive(page);
            }
        });
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            selected = heldDrone = 0;
            rapid = false;
        }
        boolean pressed = false;
        while (TRIGGER.consumeClick()) pressed = true;
        boolean down = TRIGGER.isDown();
        boolean active = client.level != null && client.player != null && client.player.isAlive()
                && client.player.isCreative() && client.gui.screen() == null && client.isWindowActive() && !client.isPaused();
        if (heldDrone != 0 && (!active || !down || heldDrone != selected || !rapid)) {
            if (client.getConnection() != null) {
                ClientPacketDistributor.sendToServer(new LaserPackets.Trigger(heldDrone, Action.RELEASE));
            }
            heldDrone = 0;
        }
        // Ignore OS key-repeat clicks. One press also covers a complete tap between ticks.
        if (active && pressed && !wasDown) {
            ClientPacketDistributor.sendToServer(new LaserPackets.Trigger(selected, Action.PRESS));
            if (rapid && selected != 0 && down) {
                heldDrone = selected;
                nextRepeat = LaserPackets.REPEAT_TICKS;
            }
        } else if (heldDrone != 0 && --nextRepeat == 0) {
            ClientPacketDistributor.sendToServer(new LaserPackets.Trigger(heldDrone, Action.REPEAT));
            nextRepeat = LaserPackets.REPEAT_TICKS;
        }
        wasDown = down;
        while (PANEL.consumeClick()) {
            if (client.player != null && client.player.isAlive() && !client.player.isSpectator()
                    && client.gui.screen() == null) {
                client.gui.setScreen(new CivilizationScreen());
            }
        }
    }

    static Component action(boolean powered) {
        return Component.translatable(powered ? "blockdrones.stop" : "blockdrones.start");
    }

    static String duration(int seconds) {
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }
}
