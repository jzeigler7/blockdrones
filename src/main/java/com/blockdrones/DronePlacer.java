package com.blockdrones;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Creative playtest access until manufacturing exists. */
final class DronePlacer extends Item {
    DronePlacer(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        if (player == null || !player.isCreative() || !player.isAlive()) {
            return InteractionResult.FAIL;
        }
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        var pos = context.getClickedPos().relative(context.getClickedFace());
        var drone = Blockdrones.DRONE.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        if (drone == null || !level.isLoaded(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !level.mayInteract(player, pos) || !player.isWithinBlockInteractionRange(context.getClickedPos(), 0)) {
            return InteractionResult.FAIL;
        }
        float facing = player.getDirection().getOpposite().toYRot();
        drone.snapTo(pos, facing, 0.0F);
        drone.setYHeadRot(facing);
        drone.setYBodyRot(facing);
        // Placement checks allow drones to share a face without overlapping.
        var box = drone.getBoundingBox();
        if (!level.noBlockCollision(drone, box, true) || !level.noBorderCollision(drone, box)
                || !level.isUnobstructed(drone)) {
            if (player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
                serverPlayer.sendOverlayMessage(Component.translatable("blockdrones.blocked"));
            }
            return InteractionResult.FAIL;
        }
        drone.initializeOwner(player.getUUID());
        return level.addFreshEntity(drone) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }
}
