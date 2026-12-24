package com.blockdrones;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class LaserPackets {
    private static final Map<ServerPlayer, Integer> LAST = new WeakHashMap<>();

    public enum Action { PRESS, REPEAT, RELEASE }

    public static final int REPEAT_TICKS = LaserEmitter.Mode.RAPID.cooldown;

    // The server still selects the mode, target and timing for every shot.
    public record Trigger(int drone, Action action) implements CustomPacketPayload {
        static final Type<Trigger> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "trigger"));
        static final StreamCodec<FriendlyByteBuf, Trigger> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Trigger::drone,
                ByteBufCodecs.idMapper(id -> Action.values()[id], Action::ordinal), Trigger::action,
                Trigger::new);

        @Override
        public Type<Trigger> type() {
            return TYPE;
        }

        void handle(ServerPlayer player) {
            // A release can arrive immediately after a repeat. Never rate-limit cancellation.
            if (action == Action.RELEASE) {
                if (player.level().getEntity(drone) instanceof DroneEntity selected && selected.isOwnedBy(player.getUUID())) {
                    selected.emitter.release();
                }
                return;
            }
            if (!player.isCreative() || player.tickCount - LAST.getOrDefault(player, -5) < 3) return;
            LAST.put(player, player.tickCount);
            if (player.level().getEntity(drone) instanceof DroneEntity selected && selected.canOpen(player)) {
                selected.emitter.trigger(selected, player, action == Action.REPEAT);
            } else if (action == Action.PRESS) {
                player.sendOverlayMessage(LaserEmitter.Result.NEAR.message());
            }
        }
    }

    public enum Color { ORANGE, GREEN, RED, WHITE, BLUE }

    public record Beam(Vec3 start, Vec3 end, Color color, int drone, Vec3 kick) implements CustomPacketPayload {
        public static final Type<Beam> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "beam"));
        static final StreamCodec<FriendlyByteBuf, Beam> CODEC = StreamCodec.composite(
                Vec3.STREAM_CODEC, Beam::start,
                Vec3.STREAM_CODEC, Beam::end,
                ByteBufCodecs.idMapper(id -> Color.values()[id], Color::ordinal), Beam::color,
                ByteBufCodecs.VAR_INT, Beam::drone,
                Vec3.STREAM_CODEC, Beam::kick,
                Beam::new);

        @Override
        public Type<Beam> type() {
            return TYPE;
        }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("6").playToClient(Beam.TYPE, Beam.CODEC)
                .playToServer(Trigger.TYPE, Trigger.CODEC, (request, context) -> {
                    if (context.player() instanceof ServerPlayer player) request.handle(player);
                });
    }
}
