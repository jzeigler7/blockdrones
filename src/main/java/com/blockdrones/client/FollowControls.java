package com.blockdrones.client;

import com.blockdrones.Blockdrones;
import com.blockdrones.DroneEntity;
import com.blockdrones.FollowCommand;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

@EventBusSubscriber(modid = Blockdrones.MOD_ID, value = Dist.CLIENT)
public final class FollowControls {
    static final KeyMapping FOLLOW = new KeyMapping("key.blockdrones.follow", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_CAPSLOCK, KeyMapping.Category.GAMEPLAY);
    private static final int DOUBLE_TAP_MS = 300;
    private static long deadline;
    private static int lastTarget;
    private static boolean held;
    private static boolean pending;

    @SubscribeEvent
    static void register(RegisterKeyMappingsEvent event) {
        event.register(FOLLOW);
    }

    // Physical press events distinguish two quick taps even within one tick and exclude OS repeats.
    @SubscribeEvent
    static void key(InputEvent.Key event) {
        if (FOLLOW.matches(event.getKeyEvent())) input(event.getAction());
    }

    @SubscribeEvent
    static void mouse(InputEvent.MouseButton.Post event) {
        if (FOLLOW.matches(InputConstants.Type.MOUSE.getOrCreate(event.getButton()))) input(event.getAction());
    }

    private static boolean active(Minecraft client) {
        return client.player != null && client.player.isAlive() && !client.player.isSpectator()
                && client.gui.screen() == null && client.isWindowActive() && !client.isPaused();
    }

    private static void input(int action) {
        if (action == InputConstants.RELEASE) held = false;
        if (action != InputConstants.PRESS) return;
        var client = Minecraft.getInstance();
        if (!active(client) || !FOLLOW.isConflictContextAndModifierActive()) return;
        long now = Util.getMillis();
        if (deadline != 0 && now <= deadline) {
            deadline = 0;
            held = pending = false;
            ClientPacketDistributor.sendToServer(FollowCommand.TOGGLE);
            return;
        }
        confirm();
        deadline = now + DOUBLE_TAP_MS;
        held = true;
        lastTarget = 0;
        sample(client);
    }

    private static void confirm() {
        if (pending) ClientPacketDistributor.sendToServer(FollowCommand.CONFIRM);
        pending = false;
    }

    // Pick each rendered target, including those crossed between ticks or during the double-tap window.
    @SubscribeEvent
    static void frame(RenderFrameEvent.Post event) {
        if (!held) return;
        var client = Minecraft.getInstance();
        if (active(client)) sample(client);
    }

    private static void sample(Minecraft client) {
        // Only the call key gets a long pick ray. Leave the ordinary attack and use target alone.
        var player = client.player;
        var eye = player.getEyePosition();
        // Minecraft's trigonometric lookup can return a slightly short vector.
        var aim = player.getLookAngle().normalize();
        var end = eye.add(aim.scale(FollowCommand.RANGE + 2));
        var limit = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, player)).getLocation();
        var hit = ProjectileUtil.getEntityHitResult(player, eye, limit, new AABB(eye, limit).inflate(0.1),
                entity -> entity.isAlive() && entity.isPickable() && !entity.isSpectator(), eye.distanceToSqr(limit));
        if (hit == null || !(hit.getEntity() instanceof DroneEntity drone)
                || player.distanceToSqr(drone) > FollowCommand.RANGE * FollowCommand.RANGE) {
            lastTarget = 0;
            return;
        }
        if (lastTarget == drone.getId()) return;
        lastTarget = drone.getId();
        ClientPacketDistributor.sendToServer(new FollowCommand(lastTarget, aim));
        pending = true;
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        while (FOLLOW.consumeClick()) { /* handled by input events */ }
        if (!active(client)) {
            if (pending && client.getConnection() != null) ClientPacketDistributor.sendToServer(FollowCommand.CANCEL);
            deadline = 0;
            held = pending = false;
            return;
        }
        if (deadline != 0 && Util.getMillis() > deadline) deadline = 0;
        if (deadline == 0) confirm();
    }
}
