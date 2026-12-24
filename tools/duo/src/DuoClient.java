package com.blockdrones;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

@EventBusSubscriber(modid = "blockdrones", value = Dist.CLIENT)
public final class DuoClient {
    private static Duo current;
    private static int ticks, sequence;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        var name = client.getUser().getName();
        if (!Duo.enabled(name)) return;
        if (Duo.stopping()) {
            client.stop();
            return;
        }
        var player = client.player;
        if (Duo.PLAY || player == null || client.level == null || !player.onGround()) return;
        if (client.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen) client.gui.screen().onClose();
        if (client.gui.screen() != null) return;
        // The host uses vanilla experience level sync as a stage signal. Orders
        // still travel over each client's own normal Blockdrones connection.
        int stage = player.experienceLevel - 100;
        if (stage < 0 || stage >= Duo.values().length) return;
        var step = Duo.values()[stage];
        if (current != step) {
            current = step;
            ticks = 0;
            LogUtils.getLogger().info("DUO {} {}", name, step);
        }
        int t = ++ticks;
        int side = name.equals(Duo.name(-1)) ? -1 : 1;
        if (step == Duo.DONE) {
            client.stop();
            return;
        }
        if (step == Duo.CALL || step == Duo.DISMISS || step == Duo.RECALL) {
            if (t == 10 && (step == Duo.CALL || side < 0)) ClientPacketDistributor.sendToServer(FollowCommand.TOGGLE);
            if (t == 10 && step == Duo.RECALL && side > 0) {
                ClientPacketDistributor.sendToServer(new ActionBar.Input("SHEL",
                        new SquadCommand(++sequence, ActionBar.USE, player.blockPosition(), 0, player.getLookAngle())));
            }
            return;
        }
        if (step == Duo.OPEN && side > 0) return;
        var target = step.target(side);
        var point = Vec3.atCenterOf(target);
        if (target.getY() == 63) point = point.add(0, 0.499, 0);
        int entity = 0;
        if (step == Duo.HUNT) {
            var mobs = client.level.getEntities(player, new AABB(target).inflate(1), e -> e.getType() == EntityTypes.HUSK);
            if (mobs.isEmpty()) return;
            entity = mobs.getFirst().getId();
            point = mobs.getFirst().getBoundingBox().getCenter();
        }
        var dir = point.subtract(player.getEyePosition()).normalize();
        player.setYRot((float) Math.toDegrees(Math.atan2(-dir.x, dir.z)));
        player.setXRot((float) -Math.toDegrees(Math.asin(dir.y)));
        player.setYHeadRot(player.getYRot());
        var action = step.action(side);
        if (action == null) {
            if ((step == Duo.FARM || step == Duo.MOVE) && t == 4) {
                var previous = step == Duo.FARM ? SquadAction.SHEL : Duo.SALVO.action(side);
                ClientPacketDistributor.sendToServer(new ActionBar.Input(previous.name(),
                        new SquadCommand(++sequence, ActionBar.REMOVE, target, 0, dir)));
            }
            if (t == 14) ClientPacketDistributor.sendToServer(new SquadCommand(++sequence,
                    step == Duo.MINE ? SquadCommand.DOUBLE : step == Duo.POST ? SquadCommand.HOLD : SquadCommand.TAP,
                    target, entity, dir));
        } else if (t == 4 || t == 14 || action.automatic() && t > 14 && t <= 41) {
            int gesture = t == 4 ? ActionBar.BIND : step == Duo.PLANT ? SquadCommand.TAP
                    : t == 14 ? ActionBar.USE : t == 41 ? ActionBar.END : ActionBar.REPEAT;
            var command = new SquadCommand(++sequence, gesture, target, 0, dir);
            ClientPacketDistributor.sendToServer(new ActionBar.Input(action.name(), command));
        }
    }
}
