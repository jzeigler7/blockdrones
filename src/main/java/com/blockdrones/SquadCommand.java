package com.blockdrones;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The supplied position is an assertion. Only the first server hit can receive an order. */
public record SquadCommand(int sequence, int gesture, BlockPos pos, int entity, Vec3 direction) implements CustomPacketPayload {
    public static final int TAP = 1, DOUBLE = 2, HOLD = 3;
    private static final Type<SquadCommand> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "dispatch"));
    static final StreamCodec<FriendlyByteBuf, SquadCommand> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SquadCommand::sequence, ByteBufCodecs.VAR_INT, SquadCommand::gesture,
            BlockPos.STREAM_CODEC, SquadCommand::pos, ByteBufCodecs.VAR_INT, SquadCommand::entity,
            Vec3.STREAM_CODEC, SquadCommand::direction, SquadCommand::new);

    private static final Map<ServerPlayer, Input> INPUTS = new WeakHashMap<>();
    private static final class Input {
        final DroneRoster.RequestBudget budget = new DroneRoster.RequestBudget();
        int sequence;
    }

    @Override public Type<SquadCommand> type() { return TYPE; }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, (command, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                String result = command.handle(player);
                if (!result.isEmpty()) player.sendOverlayMessage(Component.literal(result));
            }
        });
    }

    // Exclude vanilla and modded use handlers, including switches without block entities.
    private static final ClassValue<Boolean> INTERACTIVE = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> type) {
            for (var block = type; block != null && block != BlockBehaviour.class; block = block.getSuperclass()) {
                for (var method : block.getDeclaredMethods()) {
                    if (method.getName().equals("useWithoutItem") || method.getName().equals("useItemOn")) return true;
                }
            }
            return false;
        }
    };

    public static boolean terrain(BlockState state) {
        return !state.isAir() && !state.hasBlockEntity() && state.getFluidState().isEmpty()
                && !(state.getBlock() instanceof CropBlock) && !state.is(Blockdrones.TRIPOD.get())
                && !INTERACTIVE.get(state.getBlock().getClass());
    }

    public static boolean explicit(BlockState state) {
        return state.is(Blockdrones.TRIPOD.get()) || mature(state);
    }

    static boolean mature(BlockState state) {
        return (state.is(Blocks.WHEAT) || state.is(Blocks.CARROTS) || state.is(Blocks.POTATOES)
                || state.is(Blocks.BEETROOTS)) && state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
    }

    static boolean accept(ServerPlayer player, int sequence) {
        var input = INPUTS.computeIfAbsent(player, ignored -> new Input());
        if (sequence <= input.sequence || !input.budget.accept(player.tickCount)) return false;
        input.sequence = sequence;
        return player.isAlive() && !player.isSpectator() && player.containerMenu == player.inventoryMenu;
    }

    // A held spray can cross empty sky or a freshly destroyed block. Use the
    // first server contact along the validated direction on every sample.
    HitResult fireSight(ServerPlayer player) {
        if (!aimed(player)) return null;
        var eye = player.getEyePosition();
        var level = player.level();
        var ray = new LaserRay(eye, eye.add(direction.normalize().scale(LaserRay.ORANGE)));
        if (!ray.loaded(level, 0)) return null;
        var hit = ray.trace(level, player);
        if (hit == null || !level.getWorldBorder().isWithinBounds(BlockPos.containing(hit.getLocation()))) return null;
        if (hit instanceof BlockHitResult b && (b.isWorldBorderHit()
                || hit.getType() == HitResult.Type.BLOCK && !player.mayInteract(level, b.getBlockPos()))) return null;
        return hit;
    }

    boolean aimed(ServerPlayer player) {
        return Math.abs(direction.lengthSqr() - 1) < 1E-5 && direction.dot(player.getLookAngle()) > 0.98;
    }

    HitResult pick(ServerPlayer player) {
        return pick(player, false);
    }

    HitResult pick(ServerPlayer player, boolean recycle) {
        if (!aimed(player)) return null;
        var eye = player.getEyePosition();
        var level = player.level();
        // Check chunks to the claimed target, so an unloaded chunk behind it cannot veto a close pick.
        Vec3 center = Vec3.atCenterOf(pos);
        double length = Math.min(FollowCommand.RANGE, eye.distanceTo(center) + 2);
        var ray = new LaserRay(eye, eye.add(direction.normalize().scale(length)));
        if (!ray.loaded(level, 0)) return null;
        var hit = ray.trace(level, player);
        if (hit == null || hit.getType() == HitResult.Type.MISS) return null;
        if (hit instanceof EntityHitResult direct) {
            var target = direct.getEntity();
            return target.getId() == entity && level.getWorldBorder().isWithinBounds(target.blockPosition()) ? hit : null;
        }
        if (entity != 0 || !(hit instanceof BlockHitResult block) || block.isWorldBorderHit()) return null;
        var actual = block.getBlockPos();
        // A moving eye can change the first hit at a seam. Only RCLW targets
        // an entire wall, and only the server's visible, permitted cell wins.
        if (!pos.equals(actual) && !(recycle && pos.distManhattan(actual) == 1
                && WallHistory.get(level).sameWall(player, pos, actual))) return null;
        return level.getWorldBorder().isWithinBounds(actual) && player.mayInteract(level, actual) ? block : null;
    }

    String handle(ServerPlayer player) {
        if (!accept(player, sequence) || !player.getMainHandItem().isEmpty()
                || ActionBar.selected(player) || !player.getOffhandItem().isEmpty()
                || gesture < TAP || gesture > HOLD) return "";
        var hit = pick(player);
        if (hit instanceof EntityHitResult direct && direct.getEntity() instanceof LivingEntity mob
                && mob instanceof Enemy && gesture == TAP) {
            return SquadOrder.assign(player, SquadOrder.Kind.KILL, mob.blockPosition(), mob);
        }
        if (!(hit instanceof BlockHitResult)) return "No clear target within 64 blocks";
        var state = player.level().getBlockState(pos);
        SquadOrder.Kind kind;
        if (state.is(net.minecraft.tags.BlockTags.OVERWORLD_NATURAL_LOGS) && gesture != DOUBLE) {
            return SquadOrder.assign(player, gesture == HOLD ? SquadOrder.Kind.LOG_AREA : SquadOrder.Kind.LOG, pos, null);
        }
        if (explicit(state) && gesture == TAP) {
            kind = mature(state) ? SquadOrder.Kind.FARM_CROPS : SquadOrder.Kind.DOCK;
        } else if (terrain(state)) {
            kind = gesture == DOUBLE ? SquadOrder.Kind.MINE : gesture == HOLD ? SquadOrder.Kind.POST : SquadOrder.Kind.MOVE;
        } else return "Choose terrain, a tripod, a mature crop or a hostile mob";
        return SquadOrder.assign(player, kind, pos, null);
    }
}
