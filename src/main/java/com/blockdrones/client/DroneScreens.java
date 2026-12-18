package com.blockdrones.client;

import com.blockdrones.Blockdrones;
import com.blockdrones.DroneRoster;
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
    static final KeyMapping PANEL = new KeyMapping("key.blockdrones.panel", InputConstants.KEY_K,
            KeyMapping.Category.GAMEPLAY);

    @SubscribeEvent
    static void menus(RegisterMenuScreensEvent event) {
        event.register(Blockdrones.MENU.get(), DroneScreen::new);
    }

    @SubscribeEvent
    static void keys(RegisterKeyMappingsEvent event) {
        event.register(PANEL);
    }

    @SubscribeEvent
    static void packets(RegisterClientPayloadHandlersEvent event) {
        event.register(DroneRoster.Page.TYPE, (page, context) -> {
            if (Minecraft.getInstance().gui.screen() instanceof CivilizationScreen screen) {
                screen.receive(page);
            }
        });
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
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
