package com.blockdrones.client;

import java.util.LinkedHashSet;

import com.blockdrones.ActionBar;
import com.blockdrones.Blockdrones;
import com.blockdrones.FollowCommand;
import com.blockdrones.SquadCommand;
import com.blockdrones.SquadAction;
import com.blockdrones.UseGesture;
import com.blockdrones.WallPlan;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.tags.BlockTags;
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
    private static boolean logging;
    private static SquadAction brush;
    private static BlockPos previous;
    private static WallPlan.Panel panel;
    private static int brushSlot;
    private static SquadAction firing;
    private static int plantSlot = -1;
    private static long plantDeadline;
    private static int fireSlot = -1;
    private static final LinkedHashSet<BlockPos> TRAIL = new LinkedHashSet<>();
    private static final DustParticleOptions CHALK = new DustParticleOptions(0x6effec, 1.2F);
    private static int heldTicks;

    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        GESTURE.reset();
        pending = null;
        plantSlot = -1;
        fireSlot = -1;
        brush = null;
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
        if (action == InputConstants.RELEASE && fireSlot >= 0) stopFire(client);
        if (active(client) && ActionHud.selected(client) != null) {
            var selected = ActionHud.selected(client);
            if (action == InputConstants.PRESS) {
                if (selected == SquadAction.PLNT) {
                    plantSlot = client.player.getInventory().getSelectedSlot();
                    plantDeadline = Util.getMillis() + Integer.getInteger("blockdrones.holdMs", 450);
                } else if (selected == SquadAction.WALL) {
                    brush = selected;
                    brushSlot = client.player.getInventory().getSelectedSlot();
                    paint(client, ActionBar.BEGIN);
                } else {
                    if (selected.automatic()) {
                        firing = selected;
                        fireSlot = client.player.getInventory().getSelectedSlot();
                    }
                    ActionHud.send(selected, ActionBar.USE);
                }
            } else if (action == InputConstants.RELEASE && plantSlot >= 0) {
                if (selected == SquadAction.PLNT && plantSlot == client.player.getInventory().getSelectedSlot()) {
                    ActionHud.send(selected, Util.getMillis() >= plantDeadline ? SquadCommand.HOLD : SquadCommand.TAP);
                }
                plantSlot = -1;
            } else if (action == InputConstants.RELEASE && brush != null) {
                if (brush == selected && brushSlot == client.player.getInventory().getSelectedSlot()) paint(client, ActionBar.END);
                brush = null;
            }
        }
        if (!empty(client)) {
            GESTURE.reset();
            return;
        }
        long now = Util.getMillis();
        if (action == InputConstants.RELEASE) {
            int gesture = GESTURE.release(now);
            if (logging && GESTURE.pending()) {
                // Independent trunk taps recruit helpers. Crouching retains
                // the ordinary double-click gesture for a single-block mine.
                GESTURE.reset();
                gesture = SquadCommand.TAP;
            }
            send(client, gesture);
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
            logging = state.is(BlockTags.OVERWORLD_NATURAL_LOGS) && !client.player.isShiftKeyDown();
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

    private static void paint(Minecraft client, int phase) {
        var sample = pick(client, phase);
        if (phase == ActionBar.BEGIN) {
            previous = null;
            panel = null;
            heldTicks = 0;
            TRAIL.clear();
        }
        ClientPacketDistributor.sendToServer(new ActionBar.Input(brush.name(), sample));
        // A local guide only. The server independently picks and validates each sample.
        var pos = sample.pos();
        boolean solid = sample.entity() == 0 && !client.level.getBlockState(pos).isAir();
        if (panel == null && solid) panel = new WallPlan.Panel(pos, client.player.getDirection());
        else if (panel != null) {
            panel.sample(client.player.getEyePosition(), sample.direction(), solid && panel.onGround(pos));
            if (panel.height() > 0) {
                TRAIL.clear();
                var bases = panel.bases();
                for (var base : bases) {
                    TRAIL.add(base);
                    TRAIL.add(base.above(panel.height()));
                }
                for (int i = 1; i < panel.height(); i++) {
                    TRAIL.add(bases.getFirst().above(i));
                    TRAIL.add(bases.getLast().above(i));
                }
                return;
            }
        }
        if (!solid) {
            previous = null;
            return;
        }
        if (previous != null && WallPlan.connects(previous, pos)) {
            for (var cell : WallPlan.line(previous, pos)) mark(client, cell);
        }
        mark(client, pos);
        previous = pos;
    }

    static String dimensions() {
        return brush != null && panel != null && panel.height() > 0
                ? panel.width() + " wide x " + panel.height() + " high" : null;
    }

    private static void mark(Minecraft client, BlockPos pos) {
        if (TRAIL.size() < WallPlan.MAX_COLUMNS && TRAIL.add(pos)) dot(client, pos);
    }

    private static void dot(Minecraft client, BlockPos pos) {
        client.level.addParticle(CHALK, pos.getX() + 0.5, pos.getY() + 1.08, pos.getZ() + 0.5, 0, 0, 0);
    }

    private static void stopFire(Minecraft client) {
        fireSlot = -1;
        if (client.getConnection() != null) ActionHud.send(firing, ActionBar.END);
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        if (plantSlot >= 0) {
            if (!active(client) || ActionHud.selected(client) != SquadAction.PLNT
                    || plantSlot != client.player.getInventory().getSelectedSlot()) plantSlot = -1;
            else if (Util.getMillis() >= plantDeadline) {
                ActionHud.send(SquadAction.PLNT, SquadCommand.HOLD);
                plantSlot = -1;
            }
        }
        if (fireSlot >= 0) {
            if (!active(client) || ActionHud.selected(client) != firing
                    || fireSlot != client.player.getInventory().getSelectedSlot()) stopFire(client);
            else ActionHud.send(firing, ActionBar.REPEAT);
        }
        if (brush != null) {
            if (!active(client) || ActionHud.selected(client) != brush
                    || brushSlot != client.player.getInventory().getSelectedSlot()) brush = null;
            else if (++heldTicks > WallPlan.MAX_TICKS) brush = null;
            else {
                paint(client, ActionBar.DRAW);
                if (heldTicks % 5 == 0) for (var pos : TRAIL) dot(client, pos);
            }
        }
        if (!GESTURE.pending()) return;
        if (!empty(client) || client.player.getInventory().getSelectedSlot() != pendingSlot) GESTURE.reset();
        else send(client, GESTURE.poll(Util.getMillis()));
    }
}
