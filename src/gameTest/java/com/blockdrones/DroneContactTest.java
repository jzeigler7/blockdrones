package com.blockdrones;

import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.VecDeltaCodec;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.UpdateInterval;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

/** Follow actual tracker packets, including the rounding a connected client sees. */
final class DroneContactTest implements ServerEntity.Synchronizer {
    private final VecDeltaCodec client = new VecDeltaCodec();
    private int positionPackets;

    static void run(GameTestHelper test) {
        var drone = test.spawn(Blockdrones.DRONE.get(), new BlockPos(2, 1, 2));
        var receiver = new DroneContactTest();
        receiver.client.setBase(drone.position());
        int interval = drone.getType().updateInterval();
        var tracker = new ServerEntity(test.getLevel(), drone, UpdateInterval.periodic(interval), true, receiver);
        tracker.sendChanges();

        // Opposite rounding errors in X and Z used to block the east and north faces.
        for (var delta : new Vec3[]{new Vec3(0.12362, 0, 0.23430), new Vec3(-0.00015, 0, 0.00015)}) {
            drone.move(MoverType.SELF, delta);
            for (int i = 0; i <= interval; i++) {
                tracker.sendChanges();
            }
            checkFaces(test, drone, receiver.client.getBase());
            test.assertValueEqual(receiver.client.getBase(), drone.position(), "client collision position at rest");
        }

        int settled = receiver.positionPackets;
        for (int i = 0; i < 60; i++) {
            tracker.sendChanges();
        }
        test.assertTrue(receiver.positionPackets - settled <= 1, "Stationary drone spams position packets");
        test.succeed();
    }

    private static void checkFaces(GameTestHelper test, DroneEntity drone, Vec3 clientPosition) {
        var player = test.makeMockServerPlayer(GameType.SURVIVAL);
        double contact = (drone.getBbWidth() + (double) player.getBbWidth()) / 2;
        for (Direction normal : Direction.Plane.HORIZONTAL) {
            var outward = normal.getUnitVec3();
            var tangent = normal.getClockWise().getUnitVec3();
            player.snapTo(clientPosition.add(outward.scale(contact)), 0, 0);
            // Same tolerance as the server's new-collision check for player movement.
            var box = player.getBoundingBox().deflate(1.0e-5F);
            test.assertTrue(test.getLevel().getEntityCollisions(player, box.move(tangent.scale(0.15))).isEmpty(),
                    "Sideways contact rejected at " + normal);
            test.assertTrue(test.getLevel().getEntityCollisions(player, box.move(0, 0.42, 0)).isEmpty(),
                    "Jump rejected at " + normal);
            test.assertTrue(!test.getLevel().getEntityCollisions(player, box.move(outward.scale(-0.01))).isEmpty(),
                    "Lost solid contact at " + normal);
            // Floating-point noise can leave the boxes barely intersecting after a slide.
            player.setPos(player.position().subtract(outward.scale(Shapes.EPSILON / 2)));
            drone.push(player);
            drone.doPush(player);
            test.assertValueEqual(drone.getDeltaMovement(), Vec3.ZERO, "Contact nudged drone at " + normal);
            test.assertValueEqual(player.getDeltaMovement(), Vec3.ZERO, "Contact nudged player at " + normal);
        }
    }

    @Override
    public void sendToTrackingPlayers(Packet<? super ClientGamePacketListener> packet) {
        if (packet instanceof ClientboundEntityPositionSyncPacket absolute) {
            client.setBase(absolute.position().endPosition());
            positionPackets++;
        } else if (packet instanceof ClientboundMoveEntityPacket relative && relative.hasPosition()) {
            client.setBase(relative.getPositionDelta().decode(client).endPosition());
            positionPackets++;
        }
    }

    @Override
    public void sendToTrackingPlayersAndSelf(Packet<? super ClientGamePacketListener> packet) {
        sendToTrackingPlayers(packet);
    }

    @Override
    public void sendToTrackingPlayersFiltered(Packet<? super ClientGamePacketListener> packet,
            Predicate<ServerPlayer> filter) {
        // Filtered broadcasts do not carry drone movement.
    }
}
