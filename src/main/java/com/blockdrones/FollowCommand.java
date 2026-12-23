package com.blockdrones;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;

/** Validate each sampled ray and defer recruitment until the client resolves the gesture. */
public record FollowCommand(int target, Vec3 aim) implements CustomPacketPayload {
    public static final int RANGE = 64;
    public static final int CAPACITY = 100;

    public record Count(int members) implements CustomPacketPayload {
        public static final Type<Count> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "squad_count"));
        private static final StreamCodec<FriendlyByteBuf, Count> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Count::members, Count::new);

        @Override
        public Type<Count> type() {
            return TYPE;
        }
    }

    public static final FollowCommand CONFIRM = new FollowCommand(-1, Vec3.ZERO);
    public static final FollowCommand TOGGLE = new FollowCommand(-2, Vec3.ZERO);
    public static final FollowCommand CANCEL = new FollowCommand(-3, Vec3.ZERO);
    private static final Type<FollowCommand> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "follow"));
    private static final StreamCodec<FriendlyByteBuf, FollowCommand> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FollowCommand::target, Vec3.STREAM_CODEC, FollowCommand::aim, FollowCommand::new);
    private static final Map<ServerPlayer, Input> INPUTS = new WeakHashMap<>();

    private static final class Input {
        final DroneRoster.RequestBudget budget = new DroneRoster.RequestBudget();
        final Set<Integer> selected = new LinkedHashSet<>();
        int expires;
        int nextToggle;
        int sentCount;
    }

    @Override
    public Type<FollowCommand> type() {
        return TYPE;
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("3").playToClient(Count.TYPE, Count.CODEC).playToServer(TYPE, CODEC, (command, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                var message = command.handle(player);
                if (message != null) player.sendOverlayMessage(message);
            }
        });
    }

    // Compare the saved membership once per player tick. A bulk order needs one packet,
    // and changes from shutdown, destruction or a menu reach the owner the same way.
    static void syncCount(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var input = INPUTS.computeIfAbsent(player, ignored -> new Input());
        int count = FollowSquads.get(player.level()).size(player.getUUID());
        if (count != input.sentCount) {
            PacketDistributor.sendToPlayer(player, new Count(count));
            input.sentCount = count;
        }
    }

    @Nullable Component handle(ServerPlayer player) {
        var input = INPUTS.computeIfAbsent(player, ignored -> new Input());
        if (equals(CANCEL) || !player.isAlive() || player.isSpectator() || player.containerMenu != player.inventoryMenu) {
            input.selected.clear();
            return null;
        }
        int now = player.tickCount;
        if (now > input.expires) input.selected.clear();
        var level = player.level();
        var squads = FollowSquads.get(level);
        if (equals(TOGGLE)) {
            input.selected.clear();
            if (now < input.nextToggle) return null;
            input.nextToggle = now + 4;
            int count = squads.toggle(player);
            return Component.translatable(count < 0 ? "blockdrones.squad.idle"
                    : "blockdrones.squad.follow", Math.abs(count));
        } else if (equals(CONFIRM)) {
            Component joined = null;
            for (int id : input.selected) {
                if (level.getEntity(id) instanceof DroneEntity drone && squads.recruit(player, drone, false)) {
                    joined = Component.translatable("blockdrones.follow.join", drone.getName());
                }
            }
            input.selected.clear();
            return joined;
        } else if (target > 0 && input.budget.accept(now) && input.selected.size() < 16
                && Math.abs(aim.lengthSqr() - 1) < 1E-5 && level.getEntity(target) instanceof DroneEntity drone
                && squads.canRecruit(player, drone, false)) {
            var eye = player.getEyePosition();
            // Stop just inside the selected cube. Unloaded chunks beyond it are irrelevant.
            var hitPoint = drone.getBoundingBox().clip(eye, eye.add(aim.scale(RANGE + 2))).orElse(null);
            if (hitPoint == null) return null;
            var ray = new LaserRay(eye, hitPoint.add(aim.scale(0.01)));
            if (ray.loaded(level, 0) && ray.trace(level, player) instanceof EntityHitResult hit && hit.getEntity() == drone) {
                input.selected.add(target);
                input.expires = now + 20;
            }
        }
        return null;
    }
}
