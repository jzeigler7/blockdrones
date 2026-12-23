package com.blockdrones.client;

import com.blockdrones.ActionBar;
import com.blockdrones.Blockdrones;
import com.blockdrones.FollowCommand;
import com.blockdrones.SquadCommand;
import com.blockdrones.UseGesture;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

@EventBusSubscriber(modid = Blockdrones.MOD_ID, value = Dist.CLIENT)
public final class SquadControls {
    private static final UseGesture GESTURE = new UseGesture(
            Integer.getInteger("blockdrones.doubleMs", 250), Integer.getInteger("blockdrones.holdMs", 450));
    private static BlockPos pending;
    private static int sequence;
    private static int pendingSlot;

    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        GESTURE.reset();
        pending = null;
    }

    static int next() { return ++sequence; }

    @SubscribeEvent
    static void key(InputEvent.Key event) {
        if (Minecraft.getInstance().options.keyUse.matches(event.getKeyEvent())) input(event.getAction());
    }

    @SubscribeEvent
    static void mouse(InputEvent.MouseButton.Post event) {
        if (Minecraft.getInstance().options.keyUse.matches(InputConstants.Type.MOUSE.getOrCreate(event.getButton()))) {
            input(event.getAction());
        }
    }

    static boolean active(Minecraft client) {
        return client.player != null && client.player.isAlive() && !client.player.isSpectator()
                && client.gui.screen() == null && client.isWindowActive() && !client.isPaused();
    }

    static SquadCommand pick(Minecraft client, int gesture) {
        var player = client.player;
        var eye = player.getEyePosition();
        var aim = player.getLookAngle().normalize();
        var end = eye.add(aim.scale(FollowCommand.RANGE));
        var block = client.level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        var limit = block.getLocation();
        var hit = ProjectileUtil.getEntityHitResult(player, eye, limit, new AABB(eye, limit).inflate(0.1),
                e -> e.isAlive() && e.isPickable() && !e.isSpectator(), eye.distanceToSqr(limit));
        return new SquadCommand(next(), gesture, hit == null ? block.getBlockPos() : BlockPos.containing(hit.getLocation()),
                hit == null ? 0 : hit.getEntity().getId(), aim);
    }

    private static boolean empty(Minecraft client) {
        var player = client.player;
        return active(client) && ActionHud.selected(client) == null && player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty();
    }

    private static void input(int action) {
        var client = Minecraft.getInstance();
        if (active(client) && ActionHud.selected(client) != null && action == InputConstants.PRESS) {
            ActionHud.send(ActionHud.selected(client), ActionBar.USE);
        }
        if (!empty(client)) {
            GESTURE.reset();
            return;
        }
        long now = Util.getMillis();
        if (action == InputConstants.RELEASE) {
            send(client, GESTURE.release(now));
            return;
        }
        if (action != InputConstants.PRESS) return;
        var target = pick(client, SquadCommand.TAP);
        if (target.entity() != 0 || !target.pos().equals(pending)) GESTURE.reset();
        if (target.entity() != 0) {
            if (client.level.getEntity(target.entity()) instanceof Enemy) ClientPacketDistributor.sendToServer(target);
            return;
        }
        var state = client.level.getBlockState(target.pos());
        if (SquadCommand.explicit(state)) {
            GESTURE.reset();
            ClientPacketDistributor.sendToServer(target);
        } else if (SquadCommand.terrain(state)) {
            pendingSlot = client.player.getInventory().getSelectedSlot();
            pending = target.pos();
            send(client, GESTURE.press(now));
        } else GESTURE.reset();
    }

    private static void send(Minecraft client, int gesture) {
        if (gesture == 0) return;
        var target = pick(client, gesture);
        if (target.entity() == 0 && target.pos().equals(pending) && SquadCommand.terrain(client.level.getBlockState(pending))) {
            ClientPacketDistributor.sendToServer(target);
        }
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        if (!GESTURE.pending()) return;
        if (!empty(client) || client.player.getInventory().getSelectedSlot() != pendingSlot) GESTURE.reset();
        else send(client, GESTURE.poll(Util.getMillis()));
    }
}
