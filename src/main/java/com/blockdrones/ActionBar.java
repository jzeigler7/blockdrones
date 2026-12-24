package com.blockdrones;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Session-local shortcuts overlay empty slots. They never enter inventory or a container menu. */
public final class ActionBar {
    public static final int REPEAT = -6;
    public static final int BEGIN = -3, DRAW = -4, END = -5;
    public static final int BIND = 0, REMOVE = -1, USE = -2;
    private static final SquadAction[] ACTIONS = SquadAction.values();
    private static final Map<ServerPlayer, ActionBar> BARS = new WeakHashMap<>();
    private final SquadAction[] slots = new SquadAction[9];
    private boolean locked;
    private int nextUse;
    private WallPlan.Stroke stroke;
    private SquadFire volley;

    static ActionBar session(ServerPlayer player) {
        return BARS.computeIfAbsent(player, ignored -> new ActionBar());
    }

    static SquadAction held(ServerPlayer player) {
        var bar = BARS.get(player);
        return bar == null || !player.getMainHandItem().isEmpty() ? null : bar.slots[player.getInventory().getSelectedSlot()];
    }

    public record Input(String code, SquadCommand target) implements CustomPacketPayload {
        static final Type<Input> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "action"));
        static final StreamCodec<FriendlyByteBuf, Input> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(4), Input::code, SquadCommand.CODEC, Input::target, Input::new);
        @Override public Type<Input> type() { return TYPE; }
    }

    public record State(long slots, int select) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "action_bar"));
        static final StreamCodec<FriendlyByteBuf, State> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, State::slots, ByteBufCodecs.VAR_INT, State::select, State::new);
        @Override public Type<State> type() { return TYPE; }

        public boolean locked() { return (slots & 1L << 40) != 0; }

        public SquadAction at(int slot) {
            int id = (int) (slots >>> (4 * slot) & 15);
            return id == 0 || id > ACTIONS.length ? null : ACTIONS[id - 1];
        }
    }

    static boolean selected(ServerPlayer player) {
        var bar = BARS.get(player);
        return bar != null && bar.slots[player.getInventory().getSelectedSlot()] != null;
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("5").playToClient(State.TYPE, State.CODEC).playToServer(Input.TYPE, Input.CODEC, (input, context) -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            var bar = session(player);
            var result = bar.handle(player, input);
            if (!result.isEmpty()) player.sendOverlayMessage(Component.literal(result));
        });
    }

    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        DefenseShell.tick(player);
        var bar = BARS.get(player);
        if (bar == null) return;
        boolean active = DefenseShell.active(player);
        if (bar.refresh(player) || active != bar.locked) {
            bar.locked = active;
            bar.sync(player, -1);
        }
        if (bar.volley != null && (held(player) != bar.volley.action || !bar.volley.active(player))) bar.stopFire();
        if (bar.stroke != null && !bar.stroke.valid(player, held(player))) bar.stroke = null;
    }

    private void stopFire() {
        if (volley != null) volley.release();
        volley = null;
    }

    boolean refresh(ServerPlayer player) {
        boolean changed = false;
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] != null && (!player.isAlive() || player.isSpectator() || !player.getInventory().getItem(i).isEmpty())) {
                slots[i] = null;
                changed = true;
            }
        }
        return changed;
    }

    State state(int select) {
        long value = locked ? 1L << 40 : 0;
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] != null) value |= (long) (1 + slots[i].ordinal()) << (4 * i);
        }
        return new State(value, select);
    }

    private void sync(ServerPlayer player, int select) {
        if (player.connection != null) PacketDistributor.sendToPlayer(player, state(select));
    }

    int bind(ServerPlayer player, SquadAction action) {
        var inventory = player.getInventory();
        int choice = inventory.getSelectedSlot();
        if (slots[choice] != null || !inventory.getItem(choice).isEmpty()) choice = -1;
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == action) return i;
            if (choice < 0 && slots[i] == null && inventory.getItem(i).isEmpty()) choice = i;
        }
        if (choice >= 0) slots[choice] = action;
        return choice;
    }

    String handle(ServerPlayer player, Input input) {
        var target = input.target();
        if (!SquadCommand.accept(player, target.sequence())) return "";
        var action = SquadAction.parse(input.code());
        if (action == null) return "Unknown action";
        if (refresh(player)) sync(player, -1);
        if (volley != null && action != volley.action || target.gesture() == BIND || target.gesture() == REMOVE) stopFire();
        if (target.gesture() == BIND) {
            stroke = null;
            int slot = bind(player, action);
            if (slot < 0) return "Hotbar full";
            player.getInventory().setSelectedSlot(slot);
            sync(player, slot);
            return action.title;
        }
        int slot = player.getInventory().getSelectedSlot();
        if (slots[slot] != action || !player.getMainHandItem().isEmpty()) return "Select the action again";
        if (target.gesture() == REMOVE) {
            stroke = null;
            slots[slot] = null;
            sync(player, -1);
            return "Removed " + action.title;
        }
        if (action == SquadAction.PLNT) {
            if (player.tickCount < nextUse || target.gesture() != SquadCommand.TAP && target.gesture() != SquadCommand.HOLD) return "";
            nextUse = player.tickCount + 3;
            return PlantJob.assign(player, target);
        }
        if (action.automatic()) {
            if (target.gesture() == END) {
                stopFire();
                return "";
            }
            if (target.gesture() == REPEAT) {
                if (volley != null) volley.sample(player, target, true);
                return "";
            }
            if (target.gesture() != USE || player.tickCount < nextUse) return "";
            stopFire();
            nextUse = player.tickCount + 3;
            volley = new SquadFire(player, action);
            return volley.sample(player, target, false);
        }
        if (action == SquadAction.WALL || action == SquadAction.SHEL) {
            if (target.gesture() == BEGIN) {
                stroke = new WallPlan.Stroke(player, action);
                stroke.sample(player, target);
                return "";
            }
            if (target.gesture() == DRAW || target.gesture() == END) {
                if (stroke == null || !stroke.valid(player, action)) return "";
                stroke.sample(player, target);
                if (target.gesture() == DRAW) return "";
                var completed = stroke;
                stroke = null;
                if (player.tickCount < nextUse) return "";
                nextUse = player.tickCount + 3;
                return completed.finish(player, target);
            }
        }
        if (target.gesture() != USE || player.tickCount < nextUse) return "";
        nextUse = player.tickCount + 3;
        return Maneuver.activate(player, action, target);
    }
}
