package com.blockdrones;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.UUID;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Loaded drones across dimensions. This index lives only for the current server session. */
public final class DroneRoster {
    public static final int PAGE_SIZE = 5;
    private final Map<UUID, NavigableMap<Long, DroneEntity>> owners = new HashMap<>();
    private final Map<ServerPlayer, RequestBudget> budgets = new WeakHashMap<>();

    // Allow a refresh and manual actions to arrive together on a single server tick.
    static final class RequestBudget {
        private int tick;
        private int used;

        boolean accept(int now) {
            if (tick != now) {
                tick = now;
                used = 0;
            }
            if (used >= 4) {
                return false;
            }
            used++;
            return true;
        }
    }

    static DroneRoster get(ServerLevel level) {
        return level.getServer().getSessionData().getData(Blockdrones.ROSTER);
    }

    void add(UUID owner, DroneEntity drone) {
        owners.computeIfAbsent(owner, ignored -> new TreeMap<>()).put(drone.getDroneNumber(), drone);
    }

    void remove(UUID owner, DroneEntity drone) {
        var drones = owners.get(owner);
        if (drones != null) {
            drones.remove(drone.getDroneNumber(), drone);
            if (drones.isEmpty()) {
                owners.remove(owner);
            }
        }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToServer(Request.TYPE, Request.CODEC, (request, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        get(player.level()).respond(player, request);
                    }
                })
                .playToClient(Page.TYPE, Page.CODEC);
    }

    private void respond(ServerPlayer player, Request request) {
        if (!budgets.computeIfAbsent(player, ignored -> new RequestBudget()).accept(player.tickCount)) {
            return;
        }
        PacketDistributor.sendToPlayer(player, page(player, request));
    }

    Page page(ServerPlayer player, Request request) {
        var drones = owners.get(player.getUUID());
        if (!player.isAlive() || player.isSpectator() || drones == null) {
            return new Page(request.after, 0, false, request.number == 0 ? Result.OK : Result.UNAVAILABLE, List.of());
        }
        Result result = Result.OK;
        if (request.number != 0) {
            var target = drones.get(request.number);
            if (target == null || !target.getUUID().equals(request.id) || !target.canManage(player)) {
                result = Result.UNAVAILABLE;
            } else if (!target.setPowered(request.on)) {
                result = Result.NO_FUEL;
            }
        }

        // A cursor avoids traversing earlier pages on each refresh.
        var iterator = drones.tailMap(request.after, false).values().iterator();
        var rows = new ArrayList<Row>(PAGE_SIZE);
        for (int i = 0; i < PAGE_SIZE && iterator.hasNext(); i++) {
            var drone = iterator.next();
            if (drone.canManage(player)) {
                rows.add(new Row(drone.getDroneNumber(), drone.getUUID(), drone.level().dimension().identifier(),
                        drone.blockPosition(), drone.getHealth(), drone.getMaxHealth(), drone.power().enabled(),
                        drone.power().remaining()));
            }
        }
        return new Page(request.after, drones.size(), iterator.hasNext(), result, rows);
    }

    public record Request(long after, long number, UUID id, boolean on) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "roster_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember(Request::write, Request::new);

        public Request(long after) {
            this(after, 0, new UUID(0, 0), false);
        }

        private Request(FriendlyByteBuf buf) {
            this(buf.readVarLong(), buf.readVarLong(), buf.readUUID(), buf.readBoolean());
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeVarLong(after);
            buf.writeVarLong(number);
            buf.writeUUID(id);
            buf.writeBoolean(on);
        }

        @Override
        public Type<Request> type() {
            return TYPE;
        }
    }

    public record Row(long number, UUID id, Identifier dimension, BlockPos pos, float health, float maxHealth,
                      boolean powered, int ticks) {
        private Row(FriendlyByteBuf buf) {
            this(buf.readVarLong(), buf.readUUID(), buf.readIdentifier(), buf.readBlockPos(), buf.readFloat(),
                    buf.readFloat(), buf.readBoolean(), buf.readVarInt());
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeVarLong(number);
            buf.writeUUID(id);
            buf.writeIdentifier(dimension);
            buf.writeBlockPos(pos);
            buf.writeFloat(health);
            buf.writeFloat(maxHealth);
            buf.writeBoolean(powered);
            buf.writeVarInt(ticks);
        }
    }

    public enum Result { OK, NO_FUEL, UNAVAILABLE }

    public record Page(long after, int total, boolean more, Result result, List<Row> rows) implements CustomPacketPayload {
        public static final Type<Page> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "roster_page"));
        static final StreamCodec<FriendlyByteBuf, Page> CODEC = StreamCodec.ofMember(Page::write, Page::new);
        private static final StreamCodec<FriendlyByteBuf, List<Row>> ROWS =
                StreamCodec.<FriendlyByteBuf, Row>ofMember(Row::write, Row::new).apply(ByteBufCodecs.list(PAGE_SIZE));

        private Page(FriendlyByteBuf buf) {
            this(buf.readVarLong(), buf.readVarInt(), buf.readBoolean(), Result.values()[buf.readUnsignedByte()],
                    ROWS.decode(buf));
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeVarLong(after);
            buf.writeVarInt(total);
            buf.writeBoolean(more);
            buf.writeByte(result.ordinal());
            ROWS.encode(buf, rows);
        }

        @Override
        public Type<Page> type() {
            return TYPE;
        }
    }
}
