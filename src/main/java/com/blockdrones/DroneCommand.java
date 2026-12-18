package com.blockdrones;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

final class DroneCommand {
    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("blockdrones")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("spawn").executes(context -> spawn(context.getSource()))));
    }

    private static int spawn(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var level = player.level();
        if (!(player.pick(player.blockInteractionRange(), 1.0F, false) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) {
            source.sendFailure(Component.translatable("commands.blockdrones.aim"));
            return 0;
        }

        var pos = hit.getBlockPos().relative(hit.getDirection());
        var drone = Blockdrones.DRONE.get().create(level, EntitySpawnReason.COMMAND);
        if (drone == null || !level.isLoaded(pos) || !level.getWorldBorder().isWithinBounds(pos)) {
            source.sendFailure(Component.translatable("commands.blockdrones.invalid"));
            return 0;
        }
        float facing = player.getDirection().getOpposite().toYRot();
        drone.snapTo(pos, facing, 0.0F);
        drone.setYHeadRot(facing);
        drone.setYBodyRot(facing);
        // Movement queries expand the entity search box. Use block-placement overlap
        // rules so a neighboring drone may share a face with this one.
        var box = drone.getBoundingBox();
        if (!level.noBlockCollision(drone, box, true) || !level.noBorderCollision(drone, box)
                || !level.isUnobstructed(drone)) {
            source.sendFailure(Component.translatable("commands.blockdrones.blocked"));
            return 0;
        }
        drone.initializeOwner(player.getUUID());
        if (!level.addFreshEntity(drone)) {
            source.sendFailure(Component.translatable("commands.blockdrones.invalid"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("commands.blockdrones.spawned", drone.getName()), false);
        return 1;
    }
}
