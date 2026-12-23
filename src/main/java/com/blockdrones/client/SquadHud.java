package com.blockdrones.client;

import com.blockdrones.Blockdrones;
import com.blockdrones.FollowCommand;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@EventBusSubscriber(modid = Blockdrones.MOD_ID, value = Dist.CLIENT)
public final class SquadHud {
    private static final long HOLD_MS = 1500;
    private static final long FADE_MS = 750;
    private static int members;
    private static long hideAt;

    @SubscribeEvent
    static void packets(RegisterClientPayloadHandlersEvent event) {
        event.register(FollowCommand.Count.TYPE, (count, context) -> {
            if (members > 0 && count.members() == 0) hideAt = Util.getMillis() + HOLD_MS + FADE_MS;
            members = count.members();
        });
    }

    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        members = 0;
        hideAt = 0;
    }

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CONTEXTUAL_INFO_BAR,
                Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "squad_count"), (graphics, delta) -> {
            var client = Minecraft.getInstance();
            var hud = client.gui.hud;
            if (client.player == null || client.player.isSpectator() || hud.isHidden()) return;
            long remaining = hideAt - Util.getMillis();
            if (members == 0 && remaining <= 0) return;
            int alpha = members > 0 ? 255 : (int) (255 * Math.min(remaining, FADE_MS) / FADE_MS);
            if (alpha < 4) return;

            String label = members + "/" + FollowCommand.CAPACITY;
            int right = graphics.guiWidth() / 2 + 90;
            int left = right - client.font.width(label) - 8;
            int y = graphics.guiHeight() - hud.rightHeight - 4;
            graphics.fill(left, y - 2, right, y + 10, (alpha * 3 / 4 << 24) | 0x0c1720);
            graphics.fill(left, y - 2, left + 1, y + 10, (alpha << 24) | 0x75e6d2);
            graphics.text(client.font, label, left + 5, y, (alpha << 24) | 0xe8fffc, false);
            hud.rightHeight += 14;
        });
    }
}
