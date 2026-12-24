package com.blockdrones.client;

import com.blockdrones.ActionBar;
import com.blockdrones.Blockdrones;
import com.blockdrones.SquadAction;
import com.blockdrones.SquadCommand;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

@EventBusSubscriber(modid = Blockdrones.MOD_ID, value = Dist.CLIENT)
public final class ActionHud {
    static final KeyMapping CONSOLE = new KeyMapping("key.blockdrones.actions", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_J, KeyMapping.Category.GAMEPLAY);
    private static ActionBar.State bar = new ActionBar.State(0, -1);
    private static SquadAction last;
    private static long tooltip;
    private static final ClientInput STATIONARY = new ClientInput();
    private static ClientInput movement;

    @SubscribeEvent static void register(RegisterKeyMappingsEvent event) {
        event.register(CONSOLE);
    }

    @SubscribeEvent static void packets(RegisterClientPayloadHandlersEvent event) {
        event.register(ActionBar.State.TYPE, (state, context) -> {
            bar = state;
            var player = Minecraft.getInstance().player;
            if (player != null && state.select() >= 0 && state.select() < 9) {
                player.getInventory().setSelectedSlot(state.select());
                last = null;
            }
        });
    }

    @SubscribeEvent static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        bar = new ActionBar.State(0, -1);
        movement = null;
        last = null;
    }

    static SquadAction selected(Minecraft client) {
        var p = client.player;
        return p == null || !p.getMainHandItem().isEmpty() ? null : bar.at(p.getInventory().getSelectedSlot());
    }

    static void send(SquadAction action, int operation) {
        var target = operation == ActionBar.USE || operation == ActionBar.REPEAT || operation > 0 ? SquadControls.pick(Minecraft.getInstance(), operation)
                : new SquadCommand(SquadControls.next(), operation, BlockPos.ZERO, 0, Vec3.ZERO);
        ClientPacketDistributor.sendToServer(new ActionBar.Input(action.name(), target));
    }

    @SubscribeEvent static void movement(ClientTickEvent.Pre event) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        if (bar.locked() && player.isAlive() && !player.isSpectator()) {
            if (player.input != STATIONARY) {
                movement = player.input;
                player.input = STATIONARY;
            }
        } else if (player.input == STATIONARY && movement != null) {
            player.input = movement;
            movement = null;
        }
    }

    @SubscribeEvent static void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        while (CONSOLE.consumeClick()) {
            if (SquadControls.active(client)) client.gui.setScreen(new ActionConsole());
        }
    }

    @SubscribeEvent static void use(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isUseItem() && selected(Minecraft.getInstance()) != null) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent static void key(InputEvent.Key event) {
        if (event.getAction() == InputConstants.PRESS && Minecraft.getInstance().options.keyDrop.matches(event.getKeyEvent())) discard();
    }

    @SubscribeEvent static void mouse(InputEvent.MouseButton.Post event) {
        if (event.getAction() == InputConstants.PRESS && Minecraft.getInstance().options.keyDrop.matches(
                InputConstants.Type.MOUSE.getOrCreate(event.getButton()))) discard();
    }

    private static void discard() {
        var client = Minecraft.getInstance();
        var action = selected(client);
        if (action != null && SquadControls.active(client)) send(action, ActionBar.REMOVE);
    }

    @SubscribeEvent static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CONTEXTUAL_INFO_BAR,
                Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "actions"), (g, delta) -> draw(g));
    }

    private static final int[][] ICONS = java.util.Arrays.stream(SquadAction.values()).map(action ->
            switch (action) {
                case STD -> new int[]{1, 3, 6, 12, 24, 48, 64};
                case RAP -> new int[]{36, 18, 9, 9, 18, 36, 0};
                case CAN -> new int[]{7, 15, 31, 30, 124, 112, 80};
                case CLU -> new int[]{8, 42, 28, 119, 28, 42, 8};
                case SHEL -> new int[]{8, 62, 127, 99, 34, 28, 8};
                case RING -> new int[]{28, 34, 65, 73, 65, 34, 28};
                case PLNT -> new int[]{0, 6, 70, 60, 8, 8, 62};
                case ARMR -> new int[]{99, 119, 127, 62, 62, 62, 62};
                case RCLW -> new int[]{12, 30, 51, 97, 67, 102, 60};
                case WALL -> new int[]{0, 119, 119, 93, 93, 119, 119};
            }).toArray(int[][]::new);

    private static void draw(GuiGraphicsExtractor g) {
        var client = Minecraft.getInstance();
        var p = client.player;
        if (p == null || !p.isAlive()) {
            bar = new ActionBar.State(0, -1);
            return;
        }
        if (p.isSpectator() || client.gui.hud.isHidden()) return;
        int mid = g.guiWidth() / 2;
        for (int i = 0; i < 9; i++) {
            var action = bar.at(i);
            if (action == null || !p.getInventory().getItem(i).isEmpty()) continue;
            int x = mid - 88 + i * 20, y = g.guiHeight() - 19;
            g.fill(x, y, x + 16, y + 16, 0xff14202d);
            int[] rows = ICONS[action.ordinal()];
            for (int r = 0; r < 7; r++) for (int c = 0; c < 7; c++) {
                if ((rows[r] & 64 >> c) == 0) continue;
                g.fill(x + 1 + c * 2, y + 1 + r * 2, x + 3 + c * 2, y + 3 + r * 2, action.color);
            }
        }
        var current = selected(client);
        if (current != last) tooltip = Util.getMillis() + 3200;
        last = current;
        String size = SquadControls.dimensions();
        if (current == null || size == null && Util.getMillis() > tooltip) return;
        String title = size == null ? current.name() + "  " + current.title : "WALL  " + size;
        String hint = size == null ? current.hint : "Release to build";
        int y = g.guiHeight() - 119;
        g.fill(mid - 116, y - 4, mid + 116, y + 23, 0xd0101b25);
        g.text(client.font, title, mid - client.font.width(title) / 2, y, current.color, false);
        g.text(client.font, hint, mid - client.font.width(hint) / 2, y + 11, 0xffeffaff, false);
    }
}
