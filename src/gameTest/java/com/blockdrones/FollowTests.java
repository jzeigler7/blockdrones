package com.blockdrones;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class FollowTests {
    // Keep the expanded chamber inside a ticking chunk regardless of the randomized test origin.
    private static BlockPos arena(GameTestHelper test, int height) {
        var pos = test.absolutePos(new BlockPos(2, height, 2));
        return new BlockPos((pos.getX() & ~15) + 8, pos.getY(), (pos.getZ() & ~15) + 8);
    }

    static void armor(GameTestHelper test) {
        var level = test.getLevel();
        var squads = FollowSquads.get(level);
        var owner = LaserTests.player(test);
        var origin = arena(test, 120);
        owner.snapTo(origin, 0, 0);
        var drones = new ArrayList<DroneEntity>();
        // Recruit the bare drone first and strongest last, opposite their intended exposure.
        for (int i = 0; i < 9; i++) {
            var drone = LaserTests.drone(test, owner);
            drone.snapTo(origin.offset(i % 3 * 2 - 2, 1, 2 + 2 * (i / 3)), 0, 0);
            if (i > 0) drone.armor().setItem(0, new ItemStack(Blockdrones.ARMOR.get(i > 4 ? 6 : 0).get()));
            drones.add(drone);
        }
        int count = squads.toggle(owner);
        test.assertTrue(count == 9, "recruit full rectangle " + count);
        for (int i = 0; i < 9; i++) {
            var slot = squads.observe(drones.get(i), owner);
            var offset = slot.goal.subtract(owner.position());
            boolean end = Math.abs(offset.x) > 1;
            boolean outsideRow = Math.abs(offset.z + 5) > 1;
            test.assertTrue(i == 0 ? !end && !outsideRow : i <= 4 ? end != outsideRow : end && outsideRow,
                    "armor priority at " + i + " offset " + offset);
        }
        var bare = drones.getFirst();
        var armored = drones.getLast();
        bare.armor().setItem(0, armored.armor().removeItem(0, 1));
        squads.observe(armored, owner);
        squads.observe(bare, owner);
        var center = owner.getEyePosition().add(0, -DroneEntity.LENS_HEIGHT, -5);
        test.assertTrue(squads.observe(armored, owner).goal.closerThan(center, 0.01)
                && !squads.observe(bare, owner).goal.closerThan(center, 1), "live equipment changes move the center");
        for (var drone : drones) drone.discard();
        test.succeed();
    }

    static void detour(GameTestHelper test) {
        var owner = LaserTests.player(test);
        var level = test.getLevel();
        var squads = FollowSquads.get(level);
        var origin = arena(test, 135);
        owner.snapTo(origin, 0, 0);
        var drone = LaserTests.drone(test, owner);
        drone.snapTo(origin.south(3).above(), 0, 0);
        test.assertTrue(squads.recruit(owner, drone, false), "recruit before gate closes");
        var goal = squads.observe(drone, owner).goal;
        // A roofed dead end forces retreat away from the player before either flank opens.
        for (var pos : BlockPos.betweenClosed(origin.offset(-1, 0, 1), origin.offset(1, 2, 3))) {
            if (pos.equals(origin.above().south(2)) || pos.equals(origin.above().south(3))) continue;
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        boolean backedOut = false;
        for (int i = 0; i < 130; i++) {
            var slot = squads.observe(drone, owner);
            test.assertTrue(slot != null, "retain membership and the last observed position");
            var step = slot.flight.step(drone, level, slot, owner);
            test.assertTrue(step.length() <= DronePower.Drive.FAST.step + 1E-6, "ordinary speed on detour");
            drone.move(MoverType.SELF, step);
            backedOut |= drone.getZ() >= origin.getZ() + 4.49;
            test.assertTrue(level.noBlockCollision(drone, drone.getBoundingBox().deflate(1E-6)), "clear cube");
        }
        test.assertTrue(backedOut && drone.position().closerThan(goal, 0.01),
                "round the gate and rejoin, ended at " + drone.position().subtract(owner.position()));
        for (var pos : BlockPos.betweenClosed(origin.offset(-1, 0, 1), origin.offset(1, 2, 3))) {
            level.removeBlock(pos, false);
        }
        drone.snapTo(origin.south(3).above(), 0, 0);
        squads.observe(drone, owner);
        // A broad, low wall leaves vertical clearance. Keep the flight inside the test chunk.
        var from = origin.offset(-6, -3, 1);
        var to = origin.offset(6, 2, 1);
        for (var pos : BlockPos.betweenClosed(from, to)) level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        boolean climbed = false;
        for (int tick = 0; tick < 140; tick++) {
            var slot = squads.observe(drone, owner);
            var step = slot.flight.step(drone, level, slot, owner);
            drone.move(MoverType.SELF, step);
            climbed |= drone.getY() >= origin.getY() + 3;
            test.assertTrue(level.noBlockCollision(drone, drone.getBoundingBox().deflate(1E-6)), "solid wall");
        }
        test.assertTrue(climbed && drone.position().closerThan(goal, 0.01),
                "climb over a wide wall, ended at " + drone.position().subtract(owner.position()));
        for (var pos : BlockPos.betweenClosed(from, to)) level.removeBlock(pos, false);
        var obstruction = origin.north(3).above();
        drone.snapTo(obstruction.south(), 0, 0);
        level.setBlockAndUpdate(obstruction, Blocks.STONE.defaultBlockState());
        var beside = drone.position();
        for (int tick = 0; tick < 25; tick++) {
            var slot = squads.observe(drone, owner);
            drone.move(MoverType.SELF, slot.flight.step(drone, level, slot, owner));
        }
        test.assertTrue(drone.position().equals(beside), "wait next to an occupied slot");
        level.removeBlock(obstruction, false);
        for (int tick = 0; tick < 5; tick++) {
            var slot = squads.observe(drone, owner);
            drone.move(MoverType.SELF, slot.flight.step(drone, level, slot, owner));
        }
        test.assertTrue(drone.position().closerThan(goal, 0.01), "resume when the slot opens");
        drone.discard();
        test.succeed();
    }

    static void orders(GameTestHelper test) {
        var level = test.getLevel();
        var squads = FollowSquads.get(level);
        var owner = (ServerPlayer) test.makeMockServerPlayer(GameType.SURVIVAL);
        var origin = test.absolutePos(new BlockPos(12, 85, 6));
        owner.snapTo(origin, 0, 0);
        var near = LaserTests.drone(test, owner);
        near.snapTo(origin.south(2).above(), 0, 0);
        var other = LaserTests.drone(test, LaserTests.player(test));
        other.snapTo(origin.west(2), 0, 0);
        var hidden = LaserTests.drone(test, owner);
        hidden.snapTo(origin.east(4), 0, 0);
        level.setBlockAndUpdate(origin.east(2).above(), Blocks.STONE.defaultBlockState());
        var far = LaserTests.drone(test, owner);
        far.snapTo(origin.south(65), 0, 0);
        var edge = LaserTests.drone(test, owner);
        edge.snapTo(origin.south(64), 0, 0);
        var off = LaserTests.drone(test, owner);
        off.snapTo(origin.north(3), 0, 0);
        off.shutDown();

        test.assertTrue(!edge.canOpen(owner) && !squads.recruit(owner, far, false) && !squads.recruit(owner, other, false),
                "ordinary use stays short, calling checks range and ownership");
        new FollowCommand(near.getId(), owner.getLookAngle()).handle(owner);
        test.assertTrue(!near.following(), "wait for second tap");
        FollowCommand.CONFIRM.handle(owner);
        test.assertTrue(near.following(), "single selection");
        var menu = new DroneMenu(1, owner.getInventory(), near);
        test.assertTrue(menu.directive().getString().equals("FOLLOW"), "show FOLLOW");
        test.assertTrue(menu.clickMenuButton(owner, DroneMenu.CLEAR_DIRECTIVE) && !near.following(), "menu IDLE");
        var cart = new TripodMinecart(Blockdrones.TRIPOD_MINECART.get(), level);
        cart.setInitialPos(near.getX(), near.getY() - 0.9375, near.getZ());
        test.assertTrue(level.addFreshEntity(cart), "spawn tripod cart");
        near.emitter.modules.setItem(2, LaserTests.module(DroneModule.Family.COMBAT, 3));
        near.turret.toggle(near, owner);
        near.turret.tick(near, owner);
        test.assertTrue(cart.hasPassenger(near), "board tripod cart");
        test.assertTrue(!squads.recruit(owner, near, false), "single selection cannot preempt TURRET");
        test.assertTrue(squads.toggle(owner) == 2 && near.following() && !near.turret.active() && edge.following(),
                "group includes powered TURRET and exact 64-block boundary");
        test.assertTrue(!cart.isVehicle() && !near.isPassenger(), "release cart on FOLLOW");
        cart.discard();
        test.assertTrue(!other.following() && !hidden.following() && !far.following() && !off.following(),
                "foreign, obstructed, distant and unpowered excluded");
        var lastSeen = squads.observe(near, owner).goal;
        level.setBlockAndUpdate(origin.south().above(), Blocks.STONE.defaultBlockState());
        owner.snapTo(origin, 90, 0);
        test.assertTrue(lastSeen.equals(squads.observe(near, owner).goal), "no tracking through walls");
        level.removeBlock(origin.south().above(), false);
        test.assertTrue(!lastSeen.equals(squads.observe(near, owner).goal), "reacquire sight");
        near.shutDown();
        test.assertTrue(!near.following(), "power loss releases slot");
        edge.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        level.removeBlock(origin.east(2).above(), false);
        test.assertTrue(squads.toggle(owner) == -1 && !squads.contains(owner.getUUID(), edge.getUUID())
                && !hidden.following(), "dismiss unloaded squad before recruiting anyone");
        for (var d : List.of(near, other, far, hidden, off)) d.discard();
        test.succeed();
    }

    static void call(GameTestHelper test) {
        var level = test.getLevel();
        var squads = FollowSquads.get(level);
        var owner = LaserTests.player(test);
        var origin = test.absolutePos(new BlockPos(15, 101, 5));
        owner.snapTo(origin, 0, 0);
        var distant = LaserTests.drone(test, owner);
        distant.snapTo(origin.south(60).above(), 0, 0);
        var ray = new FollowCommand(distant.getId(), distant.lensPivot().subtract(owner.getEyePosition()).normalize());
        var occluder = LaserTests.drone(test, owner);
        occluder.snapTo(origin.south(15).above(), 0, 0);
        ray.handle(owner);
        FollowCommand.CONFIRM.handle(owner);
        test.assertTrue(!distant.following(), "a nearer entity blocks a distant pick");
        occluder.discard();
        var wall = origin.south(41).above();
        level.setBlock(wall, Blocks.STONE.defaultBlockState(), 2);
        ray.handle(owner);
        FollowCommand.CONFIRM.handle(owner);
        test.assertTrue(!distant.following(), "walls block the call");
        level.removeBlock(wall, false);
        ray.handle(owner);
        FollowCommand.CONFIRM.handle(owner);
        test.assertTrue(distant.following() && squads.observe(distant, owner).visible, "call and guide beyond 32 blocks");
        for (int tick = 0; tick < 230; tick++) {
            var slot = squads.observe(distant, owner);
            distant.move(MoverType.SELF, slot.flight.step(distant, level, slot, owner));
        }
        test.assertTrue(distant.position().closerThan(squads.observe(distant, owner).goal, 0.01),
                "fly all the way from 60 blocks");
        test.assertTrue(squads.toggle(owner) == -1, "dismiss before group order");
        distant.snapTo(origin.south(58).above(), 0, 0);
        var nearby = new ArrayList<DroneEntity>();
        for (int i = 0; i < 100; i++) {
            var d = LaserTests.drone(test, owner);
            d.snapTo(origin.offset(i % 10 - 5, 1, 12 + i / 10), 0, 0);
            nearby.add(d);
        }
        test.assertTrue(squads.toggle(owner) == 100 && squads.size(owner.getUUID()) == 100
                && nearby.stream().allMatch(DroneEntity::following) && !distant.following(),
                "nearest hundred beat earlier drone number");
        test.assertTrue(!squads.recruit(owner, distant, false), "aiming cannot exceed the cap");
        var request = new SquadCommand(1, 0, origin, 0, Vec3.ZERO);
        long start = System.nanoTime();
        Maneuver.activate(owner, SquadAction.SHEL, request);
        long elapsed = System.nanoTime() - start;
        test.assertTrue(nearby.stream().filter(d -> d.order != null).count() == 17
                && squads.size(owner.getUUID()) == 100, "shell takes at most seventeen of one hundred");
        System.out.println("BLOCK-009 shell selection (100 members): " + elapsed + " ns");
        Maneuver.activate(owner, SquadAction.SHEL, request);
        test.assertTrue(nearby.stream().noneMatch(d -> d.order != null), "release entire shell");
        nearby.getLast().shutDown();
        test.assertTrue(squads.size(owner.getUUID()) == 99 && squads.recruit(owner, distant, false),
                "power loss frees one place");
        test.assertTrue(squads.toggle(owner) == -100 && squads.size(owner.getUUID()) == 0, "empty after dismissal");
        distant.discard();
        for (var d : nearby) d.discard();
        walkingCall(test, false);
        walkingCall(test, true);
        test.succeed();
    }

    private static void walkingCall(GameTestHelper test, boolean low) {
        var level = test.getLevel();
        var squads = FollowSquads.get(level);
        var owner = LaserTests.player(test);
        var origin = test.absolutePos(new BlockPos(15, 101, 5));
        var start = Vec3.atBottomCenterOf(origin);
        owner.snapTo(start, 0, 0);
        var drone = LaserTests.drone(test, owner);
        drone.snapTo(start.add(0, 1, 1.12), 0, 0);
        var roof = BlockPos.betweenClosed(origin.offset(-3, 3, -3), origin.offset(3, 3, 6));
        if (low) for (var pos : roof) level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        test.assertTrue(squads.recruit(owner, drone, false), "call a close drone in the walking lane");
        for (int tick = 0; tick < 100; tick++) {
            var slot = squads.observe(drone, owner);
            var move = slot.flight.step(drone, level, slot, owner);
            test.assertTrue(move.length() <= DronePower.Drive.FAST.step + 1E-6, "bounded evasive flight");
            drone.move(MoverType.SELF, move);
            var next = start.add(0, 0, Math.min(10, (tick + 1) * 0.215));
            test.assertTrue(!drone.getBoundingBox().intersects(owner.getBoundingBox().expandTowards(next.subtract(owner.position()))),
                    "blocked forward step " + tick + " low " + low + " at " + drone.position().subtract(start));
            owner.snapTo(next, 0, 0);
        }
        test.assertTrue(drone.position().closerThan(squads.observe(drone, owner).goal, 0.01), "rejoin behind walker");
        drone.discard();
        if (low) for (var pos : roof) level.removeBlock(pos, false);
    }

    static void sweep(GameTestHelper test) {
        var level = test.getLevel();
        var squads = FollowSquads.get(level);
        var owner = LaserTests.player(test);
        var origin = arena(test, 112);
        owner.snapTo(origin, 0, 0);
        var drones = new ArrayList<DroneEntity>();
        for (int x : new int[]{-2, 0, 2}) {
            var drone = LaserTests.drone(test, owner);
            drone.snapTo(origin.offset(x, 1, 2), 0, 0);
            drones.add(drone);
            var aim = drone.lensPivot().subtract(owner.getEyePosition()).normalize();
            new FollowCommand(drone.getId(), aim).handle(owner);
            test.assertTrue(!drone.following(), "defer every selection until the gesture resolves");
        }
        FollowCommand.CONFIRM.handle(owner);
        for (int tick = 0; tick < 80; tick++) {
            for (var drone : drones) {
                test.assertTrue(drone.following(), "one sweep adds all three");
                var slot = squads.observe(drone, owner);
                drone.move(MoverType.SELF, slot.flight.step(drone, level, slot, owner));
                var offset = drone.position().subtract(owner.position());
                test.assertTrue(Math.abs(offset.z) > 1 || Math.abs(offset.x) > 1.2 || offset.y > 2.3,
                        "leave the owner's view clear " + offset);
            }
        }
        for (var drone : drones) {
            test.assertTrue(drone.position().closerThan(squads.observe(drone, owner).goal, 0.01), "settled after sweep "
                    + drones.stream().map(d -> d.position().subtract(owner.position())).toList());
        }
        for (var drone : drones) drone.discard();
        var low = LaserTests.drone(test, owner);
        low.snapTo(origin.south(2).above(), 0, 0);
        new FollowCommand(low.getId(), Vec3.X_AXIS).handle(owner);
        FollowCommand.CONFIRM.handle(owner);
        test.assertTrue(!low.following(), "the target ID alone cannot select a drone outside the sampled ray");
        var ceiling = BlockPos.betweenClosed(origin.offset(-3, 3, -3), origin.offset(3, 3, 3));
        for (var pos : ceiling) level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        test.assertTrue(squads.recruit(owner, low, false), "recruit under ceiling");
        for (int tick = 0; tick < 60; tick++) {
            var slot = squads.observe(low, owner);
            low.move(MoverType.SELF, slot.flight.step(low, level, slot, owner));
            var offset = low.position().subtract(owner.position());
            test.assertTrue(Math.abs(offset.z) > 1 || Math.abs(offset.x) > 1.2, "pass to the side under a ceiling");
        }
        test.assertTrue(low.position().closerThan(squads.observe(low, owner).goal, 0.01), "settled after side pass");
        low.discard();
        for (var pos : ceiling) level.removeBlock(pos, false);
        test.succeed();
    }

    static void formation(GameTestHelper test) {
        var level = test.getLevel();
        var squads = FollowSquads.get(level);
        var owner = LaserTests.player(test);
        var origin = arena(test, 97);
        owner.snapTo(origin, 0, 0);
        var drones = new ArrayList<DroneEntity>();
        for (var offset : new int[][]{{0, 3}, {-4, 3}, {4, 3}, {-1, 6}, {1, 6}, {-6, 5}}) {
            var drone = LaserTests.drone(test, owner);
            drone.snapTo(origin.offset(offset[0], 1, offset[1]), 0, 0);
            drones.add(drone);
        }
        test.assertTrue(squads.toggle(owner) == 6, "assemble six");
        for (int yaw : new int[]{0, 90, -90, 45}) {
            owner.snapTo(origin, yaw, 50);
            var forward = Vec3.directionFromRotation(0, yaw);
            for (int tick = 0; tick < 85; tick++) {
                for (var d : drones) {
                    d.setOldPosAndRot();
                    var slot = squads.observe(d, owner);
                    var step = slot.flight.step(d, level, slot, owner);
                    test.assertTrue(step.length() <= DronePower.Drive.FAST.step + 1E-6, "speed cap");
                    d.move(MoverType.SELF, step);
                }
            }
            for (var d : drones) {
                var offset = d.lensPivot().subtract(owner.getEyePosition());
                test.assertTrue(Math.abs(offset.y) < 0.01 && offset.dot(forward) < -2
                        && d.position().distanceTo(squads.observe(d, owner).goal) < 0.01,
                        "settle behind at eye height, yaw " + yaw + " offset " + offset
                                + " all " + drones.stream().map(other -> other.position().subtract(owner.position())).toList());
                for (var other : drones) {
                    if (other != d) test.assertTrue(d.distanceToSqr(other) > 2, "spaced slots");
                }
            }
        }
        test.assertTrue(squads.toggle(owner) == -6, "dismiss entire formation");
        for (var drone : drones) drone.discard();
        test.succeed();
    }

    static void corners(GameTestHelper test) {
        dogleg(test, 1, false);
        dogleg(test, 2, false);
        test.succeed();
    }

    static void access(GameTestHelper test) {
        var level = test.getLevel();
        var squads = FollowSquads.get(level);
        var owner = LaserTests.player(test);
        var origin = arena(test, 184).north(3);
        var start = Vec3.atBottomCenterOf(origin);
        var door = origin;
        var trap = origin.south(3).above();
        var seal = origin.south(5).above();
        var lower = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        var upper = lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
        var hatch = Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP);
        for (var pos : BlockPos.betweenClosed(origin.offset(-3, -1, 0), origin.offset(3, 2, 6))) {
            if (pos.getX() == origin.getX() && pos.getY() >= origin.getY() && pos.getY() < origin.getY() + 2) continue;
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        owner.snapTo(start.add(0, 0, -1.5), 0, 0);
        var drones = new ArrayList<DroneEntity>();
        for (int i = 0; i < 3; i++) {
            var drone = LaserTests.drone(test, owner);
            drone.snapTo(start.add((i - 1) * 1.75, 1, -4), 0, 0);
            drones.add(drone);
        }
        test.assertTrue(squads.toggle(owner) == 3, "assemble passage squad");
        var lead = drones.get(1);
        var module = LaserTests.module(DroneModule.Family.EXTRACTION, 3);
        int before = DroneModule.remaining(module);
        var target = Vec3.atBottomCenterOf(door.above());
        lead.snapTo(target.add(0, 0, -1.125), 0, 0);
        level.setBlockAndUpdate(door, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(door.above(), Blocks.STONE_BRICKS.defaultBlockState());
        test.assertTrue(!FollowAccess.breach(lead, owner, target) && level.getBlockState(door.above()).is(Blocks.STONE_BRICKS),
                "no breach without an extraction module");
        level.removeBlock(door, false);
        level.setBlockAndUpdate(door.above(), Blocks.IRON_TRAPDOOR.defaultBlockState());
        test.assertTrue(!FollowAccess.panel(lead, owner, target), "leave iron panels alone");
        level.setBlockAndUpdate(door.above(), hatch);
        test.assertTrue(!FollowAccess.panel(lead, LaserTests.player(test), target)
                && level.getBlockState(door.above()) == hatch, "no access for another player");
        level.removeBlock(door.above(), false);
        lead.snapTo(start.add(0, 1, -4), 0, 0);
        boolean closed = false;
        boolean sealed = false;
        for (int tick = 0; tick < 180; tick++) {
            double travel = Math.min(11.5, -1.5 + tick * 0.215);
            owner.snapTo(start.add(0, 0, travel), 0, 0);
            if (tick == 0) {
                level.setBlockAndUpdate(trap, hatch);
                level.setBlock(door, lower.setValue(DoorBlock.OPEN, true), 2);
                level.setBlock(door.above(), upper.setValue(DoorBlock.OPEN, true), 2);
            }
            if (travel > 0.85 && !closed) {
                level.setBlock(door, lower, 2);
                level.setBlock(door.above(), upper, 2);
                closed = true;
            }
            if (travel > 5.85 && !sealed) {
                level.setBlockAndUpdate(seal, Blocks.STONE_BRICKS.defaultBlockState());
                level.setBlockAndUpdate(seal.below(), Blocks.STONE.defaultBlockState());
                lead.emitter.modules.setItem(0, module);
                sealed = true;
            }
            for (var drone : drones) {
                drone.setOldPosAndRot();
                var slot = squads.observe(drone, owner);
                test.assertTrue(slot != null, "lost passage at " + drone.position().subtract(start));
                drone.move(MoverType.SELF, slot.flight.step(drone, level, slot, owner));
                test.assertTrue(level.noBlockCollision(drone, drone.getBoundingBox().deflate(1E-6)), "solid walls");
            }
            if (sealed && lead.getBoundingBox().intersects(new AABB(seal))) {
                FollowAccess.repair(level, level.getGameTime() + 40);
                test.assertTrue(level.isEmptyBlock(seal), "never restore into a drone");
            }
        }
        test.assertTrue(drones.stream().allMatch(d -> d.position().closerThan(squads.observe(d, owner).goal, 0.01)),
                "regroup beyond panels and seal " + drones.stream().map(d -> d.position().subtract(start)).toList());
        test.assertTrue(sealed && level.isEmptyBlock(seal) && level.getBlockState(seal.below()).is(Blocks.STONE)
                && before - DroneModule.remaining(module) == DroneModule.UNIT, "pay once for exactly one block");
        test.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new AABB(door).expandTowards(0, 1, 5).inflate(1)).isEmpty(), "temporary access produces no drops");
        squads.toggle(owner);
        var codec = FollowAccess.TYPE.codecFactory().create(level);
        var encoded = codec.encodeStart(NbtOps.INSTANCE, level.getDataStorage().get(FollowAccess.TYPE)).getOrThrow();
        level.getDataStorage().set(FollowAccess.TYPE, codec.parse(NbtOps.INSTANCE, encoded).getOrThrow());
        FollowAccess.repair(level, level.getGameTime() + 40);
        test.assertTrue(level.getBlockState(door) == lower && level.getBlockState(door.above()) == upper
                && level.getBlockState(trap) == hatch && level.getBlockState(seal).is(Blocks.STONE_BRICKS),
                "restore original panels and wall after dismissal");
        for (var drone : drones) drone.discard();
        for (var pos : BlockPos.betweenClosed(origin.offset(-3, -1, 0), origin.offset(3, 2, 6))) {
            level.removeBlock(pos, false);
        }
        test.succeed();
    }

    static void stairs(GameTestHelper test) {
        windingStairs(test, false, 0, 0);
        windingStairs(test, true, 0, 0);
        openStairs(test, false, false);
        openStairs(test, true, false);
        openStairs(test, false, true);
        test.succeed();
    }

    static void stairReturn(GameTestHelper test) {
        windingStairs(test, false, 10.9, 0);
        windingStairs(test, true, 9.6, 20);
        windingStairs(test, false, 6.9, 0);
        windingStairs(test, true, 2.8, 15);
        test.succeed();
    }

    static void hundred(GameTestHelper test) {
        windingStairs(test, false, 10.9, 0, 50);
        windingStairs(test, false, 10.9, 20, 100);
        windingStairs(test, false, 0, 0, 100);
        test.succeed();
    }

    private static void windingStairs(GameTestHelper test, boolean spiral, double turnAt, int pause) {
        windingStairs(test, spiral, turnAt, pause, 6);
    }

    private static void windingStairs(GameTestHelper test, boolean spiral, double turnAt, int pause, int count) {
        boolean large = count > 6;
        var level = test.getLevel();
        var squads = FollowSquads.get(level);
        var owner = LaserTests.player(test);
        var origin = large ? test.absolutePos(new BlockPos(13, 65, 55)) : arena(test, turnAt > 0 ? 266 : 225).west(2);
        var start = Vec3.atBottomCenterOf(origin);
        double travel = large ? -29 : -1.5;
        owner.snapTo(start.add(0, 0, travel), 0, 0);
        var drones = new ArrayList<DroneEntity>();
        for (int i = 0; i < count; i++) {
            var drone = LaserTests.drone(test, owner);
            if (large) {
                // Start in reach of the group order, with a clear aisle around the player.
                int width = (int) Math.ceil(Math.sqrt(count));
                double column = i % width - (width - 1) / 2.0;
                double x = column * 1.25 + Math.copySign(0.475, column);
                drone.snapTo(owner.position().add(x, 1.0575, 3.25 - i / width * 1.15), 0, 0);
            } else {
                drone.snapTo(start.add((i % 3 - 1) * 1.75, 1.0575, i < 3 ? -4 : -6.5), 0, 0);
            }
            drones.add(drone);
        }
        int joined = squads.toggle(owner);
        test.assertTrue(joined == count, "assemble at the lower floor " + joined);
        // The spiral ends directly above its starting column, twelve blocks higher.
        var turns = new Direction[]{Direction.SOUTH, Direction.EAST, Direction.NORTH, Direction.WEST};
        int[] lengths = spiral ? new int[]{4, 4, 4, 4} : new int[]{5, 4, 5};
        int[] climbs = spiral ? new int[]{3, 3, 3, 3} : new int[]{4, 0, 4};
        var area = BlockPos.betweenClosed(origin.offset(-3, -1, 0), origin.offset(7, 15, 6));
        for (var pos : area) level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        var floor = origin.below();
        for (int y = 1; y <= 3; y++) level.setBlock(floor.above(y), Blocks.AIR.defaultBlockState(), 2);
        int distance = 0;
        for (int leg = 0; leg < lengths.length; leg++) {
            for (int i = 1; i <= lengths[leg]; i++) {
                distance++;
                floor = floor.relative(turns[leg]);
                if (i <= climbs[leg]) {
                    floor = floor.above();
                    level.setBlock(floor, Blocks.QUARTZ_STAIRS.defaultBlockState()
                            .setValue(StairBlock.FACING, turns[leg]), 2);
                }
                for (int y = 1; y <= 3; y++) level.setBlock(floor.above(y), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        int top = floor.getY() - origin.getY();
        var divider = BlockPos.betweenClosed(origin.offset(-4, top, -8), origin.offset(8, top, -1));
        for (var pos : divider) level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        boolean partial = turnAt > 0;
        // Two low obstructions alongside the walking lane caught the back rows in the lab.
        var posts = large && !partial ? List.of(origin.offset(-3, 1, -22), origin.offset(3, 1, -22)) : List.<BlockPos>of();
        for (var post : posts) level.setBlock(post, Blocks.STONE.defaultBlockState(), 2);
        var stops = partial ? new double[]{turnAt, -8.5} : new double[]{distance + 8, -2, distance + 8};
        if (large) {
            // Give a ten-row formation room to settle at both ends of the switchback.
            stops = partial ? new double[]{travel, turnAt, -29} : new double[]{travel, distance + 29};
        }
        for (double target : stops) {
            var landing = new HashSet<DroneEntity>();
            boolean blind = false;
            boolean assembling = large && target == travel;
            boolean turning = partial && target > 0;
            boolean returning = partial && target < 0 && !assembling;
            int ticks = large ? (target < 0 ? 340 : 2000) : 300;
            if (turning) ticks = (int) Math.ceil((target - travel) / 0.215) + pause;
            for (int tick = 0; tick < ticks; tick++) {
                // Let the reversing line round the blind bend ahead of the player.
                if (large || partial || target > 0 || tick < 20 || tick >= 82) travel += Math.clamp(target - travel, -0.215, 0.215);
                double remaining = travel;
                var pos = start.add(0, 0, Math.min(0, travel) - Math.max(0, travel - distance));
                float yaw = 180;
                for (int leg = 0; leg < lengths.length; leg++) {
                    double along = Math.clamp(remaining, 0, lengths[leg]);
                    double rise = Math.clamp(Math.floor((remaining + 0.3) * 2) / 2, 0, climbs[leg]);
                    pos = pos.add(turns[leg].getUnitVec3().scale(along)).add(0, rise, 0);
                    remaining -= lengths[leg];
                    if (remaining < 0) {
                        yaw = -90 * leg;
                        break;
                    }
                }
                owner.snapTo(pos, returning ? yaw + 180 : yaw, 0);
                boolean settled = large && !turning && travel == target;
                int visible = 0;
                for (var d : drones) {
                    d.setOldPosAndRot();
                    var slot = squads.observe(d, owner);
                    if (slot == null || !d.following()) test.fail("lost follower on stairs " + d.position().subtract(start)
                            + " target " + target + " tick " + tick + " assigned " + d.following() + " owner " + pos.subtract(start));
                    if (slot.visible) visible++;
                    settled &= slot.visible && slot.ticket == null && d.position().closerThan(slot.goal, 0.01);
                    if (returning && d.getBoundingBox().deflate(1E-5).intersects(owner.getBoundingBox())) {
                        test.fail("blocked descent from " + turnAt + " tick " + tick + " owner " + pos.subtract(start)
                                + " at " + d.position().subtract(start));
                    }
                    var step = slot.flight.step(d, level, slot, owner);
                    test.assertTrue(step.length() <= DronePower.Drive.FAST.step + 1E-6, "bounded stair flight");
                    d.move(MoverType.SELF, step);
                    var at = d.position().subtract(start);
                    if (returning && owner.getBoundingBox().intersects(d.getBoundingBox().deflate(1E-5))) {
                        test.fail("drone entered the descent lane from " + turnAt + " tick " + tick + " at " + at);
                    }
                    if (at.x > 1 && at.x < 3 && at.z > lengths[0] - 0.01 && at.y >= climbs[0]) landing.add(d);
                    if (!level.noBlockCollision(d, d.getBoundingBox().deflate(1E-6))) test.fail("clipping at " + at);
                }
                blind |= visible == 0;
                if (settled) break;
            }
            if (turning) continue;
            if (!assembling && !partial) {
                test.assertTrue(blind && landing.size() == count, "blind crossing to " + target + " reached " + landing.size());
            }
            var occupied = new HashSet<Integer>();
            for (var d : drones) {
                var slot = squads.observe(d, owner);
                test.assertTrue(slot != null && slot.visible && slot.ticket == null && occupied.add(slot.index)
                        && d.position().closerThan(slot.goal, 0.01), "stairs from " + turnAt + " to " + target
                        + " failed to regroup at " + d.position().subtract(start));
            }
        }
        if (large) {
            test.assertTrue(squads.toggle(owner) == -count && drones.stream().noneMatch(DroneEntity::following),
                    "dismiss every member of the large squad");
        }
        for (var drone : drones) drone.discard();
        for (var post : posts) level.removeBlock(post, false);
        for (var pos : divider) level.removeBlock(pos, false);
        for (var pos : area) level.removeBlock(pos, false);
    }

    // Begin upstairs with a fresh squad and no remembered return route.
    private static void openStairs(GameTestHelper test, boolean doorway, boolean crowded) {
        var level = test.getLevel();
        var squads = FollowSquads.get(level);
        var owner = LaserTests.player(test);
        var origin = arena(test, 245).north(2);
        var start = Vec3.atBottomCenterOf(origin);
        for (int z = 1; z <= 5; z++) {
            for (int x = -1; x <= 1; x++) {
                level.setBlock(origin.offset(x, 5 - z, z), Blocks.QUARTZ_STAIRS.defaultBlockState()
                        .setValue(StairBlock.FACING, Direction.NORTH), 2);
            }
        }
        if (doorway) {
            for (int y = 5; y <= 7; y++) for (int x : new int[]{-1, 2}) {
                level.setBlock(origin.offset(x, y, 0), Blocks.STONE.defaultBlockState(), 2);
            }
        }
        owner.snapTo(start.add(0, 5, -1), 0, 0);
        var drones = new ArrayList<DroneEntity>();
        int count = crowded ? 6 : 3;
        for (int i = 0; i < count; i++) {
            var d = LaserTests.drone(test, owner);
            d.snapTo(start.add((i % 3 - 1) * 1.75, 6.0575, i < 3 ? -3.5 : -5), 0, 0);
            drones.add(d);
        }
        test.assertTrue(squads.toggle(owner) == count, "fresh top-floor squad");
        // A quick about-face can leave the chosen leader boxed in by two wings.
        if (crowded) {
            owner.snapTo(start.add(0, 5, 0), 0, 0);
            double[][] offsets = {{0, 8.16, -5.4}, {0.56, 6.06, -3.95}, {-0.59, 6.06, -4.8},
                    {0, 7.11, -4.85}, {-0.16, 7.81, -3.7}, {-0.45, 6.76, -3.7}};
            for (int i = 0; i < count; i++) {
                var p = offsets[i];
                drones.get(i).snapTo(start.add(p[0], p[1], p[2]), 0, 0);
                squads.observe(drones.get(i), owner);
            }
        }
        var descended = new HashSet<DroneEntity>();
        for (int tick = 0; tick < 190; tick++) {
            // Recreate the measured queue at the mouth after the approach order was set.
            if (crowded && tick == 1) {
                double[][] gate = {{0, 8.16, -3.45}, {0.56, 6.06, -2.15}, {-0.59, 6.06, -2.15},
                        {0, 7.11, -4.65}, {-0.16, 7.81, -2.15}, {-0.12, 7.06, -3.36}};
                for (int i = 0; i < count; i++) {
                    var p = gate[i];
                    drones.get(i).snapTo(start.add(p[0], p[1], p[2]), 0, 0);
                }
            }
            double z = Math.min(11.5, (crowded ? 0.6 : -1) + tick * 0.215);
            double y = 5 - Math.clamp(Math.floor((z - 0.8) * 2) / 2, 0, 5);
            owner.snapTo(start.add(0, y, z), 0, 0);
            for (var drone : drones) {
                drone.setOldPosAndRot();
                var slot = squads.observe(drone, owner);
                test.assertTrue(slot != null, "keep descending on open flight");
                drone.move(MoverType.SELF, slot.flight.step(drone, level, slot, owner));
                var offset = drone.position().subtract(start);
                if (slot.ticket != null && offset.z > 2.5 && offset.z < 3.5 && offset.y >= 3 && offset.y <= 4) {
                    descended.add(drone);
                }
                test.assertTrue(level.noBlockCollision(drone, drone.getBoundingBox().deflate(1E-6)), "clear each tread");
            }
        }
        test.assertTrue(descended.size() == count && drones.stream().allMatch(d -> d.position()
                .closerThan(squads.observe(d, owner).goal, 0.01)), "open descent " + descended.size()
                + " at " + drones.stream().map(d -> d.position().subtract(start)).toList());
        for (var drone : drones) drone.discard();
        if (doorway) {
            for (int y = 5; y <= 7; y++) for (int x : new int[]{-1, 2}) level.removeBlock(origin.offset(x, y, 0), false);
        }
        for (int z = 1; z <= 5; z++) {
            for (int x = -1; x <= 1; x++) level.removeBlock(origin.offset(x, 5 - z, z), false);
        }
    }

    static void shaft(GameTestHelper test) {
        var level = test.getLevel();
        var squads = FollowSquads.get(level);
        var owner = LaserTests.player(test);
        var origin = arena(test, 205).north(2);
        var start = Vec3.atBottomCenterOf(origin);
        var hatch = origin.south(2).below();
        var closed = Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP);
        var area = BlockPos.betweenClosed(origin.offset(-3, -5, 0), origin.offset(3, 2, 4));
        for (var pos : area) {
            int y = pos.getY() - origin.getY();
            int z = pos.getZ() - origin.getZ();
            boolean tunnel = z == 2 || z < 2 && y >= 0 || z > 2 && y <= -3;
            if (pos.getX() == origin.getX() && tunnel && y > -5 && y < 2) continue;
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        owner.snapTo(start.add(0, 0, -1.5), 0, 0);
        var drone = LaserTests.drone(test, owner);
        drone.snapTo(start.add(0, 1, -4), 0, 0);
        test.assertTrue(squads.toggle(owner) == 1, "assemble at upper passage");
        for (int tick = 0; tick < 140; tick++) {
            double travel = Math.min(14, -1.5 + tick * 0.215);
            double drop = Math.clamp(travel - 2, 0, 4);
            owner.snapTo(start.add(0, -drop, travel - drop), 0, 0);
            if (tick == 0) level.setBlockAndUpdate(hatch, closed.setValue(TrapDoorBlock.OPEN, true));
            if (tick == 33) level.setBlockAndUpdate(hatch, closed);
            var slot = squads.observe(drone, owner);
            test.assertTrue(slot != null, "follow down shaft");
            drone.move(MoverType.SELF, slot.flight.step(drone, level, slot, owner));
            test.assertTrue(level.noBlockCollision(drone, drone.getBoundingBox().deflate(1E-6)), "no shaft clipping");
        }
        test.assertTrue(drone.position().closerThan(squads.observe(drone, owner).goal, 0.01),
                "exit into lower room at " + drone.position().subtract(start));
        FollowAccess.repair(level, level.getGameTime() + 40);
        test.assertTrue(level.getBlockState(hatch) == closed, "restore hatch");
        drone.discard();
        for (var pos : area) level.removeBlock(pos, false);
        test.succeed();
    }

    static void forks(GameTestHelper test) {
        dogleg(test, 1, true);
        dogleg(test, 2, true);
        test.succeed();
    }

    private static void dogleg(GameTestHelper test, int width, boolean forks) {
        var level = test.getLevel();
        var squads = FollowSquads.get(level);
        var owner = LaserTests.player(test);
        var origin = arena(test, forks ? 166 : 148).offset(-4, 0, -1);
        var start = Vec3.atBottomCenterOf(origin);
        owner.snapTo(start.add(0, 0, -1.5), 0, 0);
        var drones = new ArrayList<DroneEntity>();
        for (int i = 0; i < 6; i++) {
            var drone = LaserTests.drone(test, owner);
            drone.snapTo(start.add((i % 3 - 1) * 1.75, 1.0575, i < 3 ? -4 : -6.5), 0, 0);
            drones.add(drone);
        }
        test.assertTrue(squads.toggle(owner) == 6, "six before dogleg");
        var blocks = new ArrayList<BlockPos>();
        for (int x = -4; x <= 11; x++) {
            for (int z = 0; z <= 4; z++) {
                boolean tunnel = x >= 0 && x < width && z < 2 + width
                        || z >= 2 && z < 2 + width && x >= 0 && x < 7 + width
                        || x >= 7 && x < 7 + width && z >= 2;
                // A four-way intersection followed by a turn with a straight-ahead decoy.
                if (forks && (z >= 2 && z < 2 + width && x >= -3 && x <= 10
                        || x >= 0 && x < width && z == 2 + width)) tunnel = true;
                for (int y = -1; y <= 3; y++) {
                    if (tunnel && (y == 0 || y == 1)) continue;
                    var pos = origin.offset(x, y, z);
                    level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                    blocks.add(pos);
                }
            }
        }
        double travel = -1.5;
        // Keep both the forward row and the temporary return lane in the ticking chunk.
        for (double destination : new double[]{17.75, -2, 17.75}) {
            var crossed = new HashSet<DroneEntity>();
            var lostSight = new HashSet<DroneEntity>();
            boolean blind = false;
            for (int tick = 0; tick < 230; tick++) {
                // Sprint into the wide fork. Pause at the far mouth on return while
                // the reversing line passes out of sight around the corner.
                double pace = forks && width == 2 && destination > 0 ? 0.34 : 0.215;
                if (forks && width == 2 && destination < 0 && tick >= 19 && tick < 68) pace = 0;
                travel += Math.clamp(destination - travel, -pace, pace);
                // Hug the inner wall on the return trip to break sight even in the wider turn.
                double bend = width == 2 && destination < 0 ? 3.15 : 2;
                double x = Math.clamp(travel - bend, 0, 7);
                owner.snapTo(start.add(x, 0, travel - x), x > 0 && x < 7 ? -90 : 0, 0);
                int visible = 0;
                for (var drone : drones) {
                    drone.setOldPosAndRot();
                    var slot = squads.observe(drone, owner);
                    test.assertTrue(slot != null && drone.following(), "retain every follower width " + width
                            + " heading to " + destination + " tick " + tick + " id " + drones.indexOf(drone)
                            + " at " + drone.position().subtract(start) + " added " + drone.isAddedToLevel()
                            + " alive " + drone.isAlive() + " member " + drone.following());
                    if (slot.visible) visible++;
                    else lostSight.add(drone);
                    var step = slot.flight.step(drone, level, slot, owner);
                    test.assertTrue(step.length() <= DronePower.Drive.FAST.step + 1E-6, "normal flight speed");
                    drone.move(MoverType.SELF, step);
                    var offset = drone.position().subtract(start);
                    if (forks) {
                        test.assertTrue(offset.x >= -0.01 && offset.x <= 6.01 + width || Math.abs(offset.z - 2) > 0.5,
                                "missed branch at " + offset);
                        test.assertTrue(offset.x > width - 0.5 || offset.z < 1.51 + width || offset.z > 4, "entered straight decoy");
                    }
                    test.assertTrue(level.noBlockCollision(drone, drone.getBoundingBox().deflate(1E-6)), "no wall clipping");
                    if (offset.x > 3 && offset.x < 4 && offset.z >= 2 - 1E-5 && offset.z < 2 + width && offset.y <= 1) {
                        test.assertTrue(slot.ticket != null, "stay in single file around both bends");
                        crossed.add(drone);
                    }
                }
                blind |= visible == 0;
            }
            // During a wide return the player can have drones on both sides of the turn.
            if (width == 1) test.assertTrue(blind, "all six must lose sight simultaneously in the narrow dogleg");
            test.assertTrue(lostSight.size() == 6 && crossed.size() == 6, "width " + width + " lost sight "
                    + lostSight.size() + " continuously visible "
                    + drones.stream().filter(d -> !lostSight.contains(d)).map(drones::indexOf).toList()
                    + " crossed " + crossed.size()
                    + " toward " + destination + " at " + drones.stream().map(d -> d.position().subtract(start)).toList());
            for (var drone : drones) {
                var slot = squads.observe(drone, owner);
                test.assertTrue(slot.visible && slot.ticket == null && drone.position().closerThan(slot.goal, 0.01)
                                && drone.position().subtract(owner.position()).z < -2,
                        "width " + width + " regroup after dogleg " + destination + " at "
                                + drones.stream().map(d -> d.position().subtract(start)).toList());
            }
        }
        for (var drone : drones) drone.discard();
        for (var pos : blocks) level.removeBlock(pos, false);
    }

    static void passage(GameTestHelper test) {
        crossing(test, 1, false);
        crossing(test, 5, true);
        test.succeed();
    }

    private static void crossing(GameTestHelper test, int length, boolean east) {
        var level = test.getLevel();
        var squads = FollowSquads.get(level);
        var owner = LaserTests.player(test);
        var origin = arena(test, 156).offset(-1, 0, -1);
        var forward = east ? Vec3.X_AXIS : Vec3.Z_AXIS;
        var right = east ? Vec3.Z_AXIS : Vec3.X_AXIS;
        var start = Vec3.atBottomCenterOf(origin);
        float yaw = east ? -90 : 0;
        owner.snapTo(start.subtract(forward.scale(1.5)), yaw, 0);
        var drones = new ArrayList<DroneEntity>();
        for (int i = 0; i < 6; i++) {
            var drone = LaserTests.drone(test, owner);
            drone.snapTo(start.subtract(forward.scale(i < 3 ? 4 : 6)).add(right.scale((i % 3 - 1) * 1.75))
                    .add(0, 1.0575, 0), yaw, 0);
            drones.add(drone);
        }
        test.assertTrue(squads.toggle(owner) == 6, "six before passage");
        var blocks = new ArrayList<BlockPos>();
        for (int along = 0; along < length; along++) {
            for (int side = -4; side <= 4; side++) {
                for (int y = -1; y <= 3; y++) {
                    if (side == 0 && (y == 0 || y == 1)) continue;
                    var pos = origin.offset(east ? along : side, y, east ? side : along);
                    level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                    blocks.add(pos);
                }
            }
        }
        var passed = new HashSet<DroneEntity>();
        boolean queued = false;
        for (int tick = 0; tick < 185; tick++) {
            double travel = Math.min(10.5, tick * 0.215 - 1.5);
            owner.snapTo(start.add(forward.scale(travel)).add(right.scale(0.13)), yaw, 0);
            int inLine = 0;
            for (var d : drones) {
                d.setOldPosAndRot();
                var slot = squads.observe(d, owner);
                test.assertTrue(slot != null, "member stayed active");
                var move = slot.flight.step(d, level, slot, owner);
                d.move(MoverType.SELF, move);
                if (slot.ticket != null) inLine++;
                var offset = d.position().subtract(start);
                double progress = offset.dot(forward);
                if (progress >= 0 && progress <= length - 0.5) {
                    test.assertTrue(slot.ticket != null && Math.abs(offset.dot(right)) < 1E-5
                            && offset.y >= 0 && offset.y <= 1, "stay in line beneath the lintel " + offset);
                    passed.add(d);
                }
                test.assertTrue(level.noBlockCollision(d, d.getBoundingBox().deflate(1E-6)), "no clipping");
            }
            queued |= inLine == drones.size();
        }
        test.assertTrue(queued && passed.size() == drones.size(), "length " + length + " queued " + queued
                + " crossed " + passed.size() + " positions " + drones.stream().map(d -> d.position().subtract(start)).toList());
        for (var d : drones) {
            var slot = squads.observe(d, owner);
            test.assertTrue(slot.ticket == null && d.position().closerThan(slot.goal, 0.01),
                    "re-form after " + length + " at " + d.position().subtract(start));
        }
        // Walk backward without turning the camera. Reverse again while the line is still
        // passing through, then make one final uninterrupted crossing.
        double travel = 10.5;
        for (double destination : new double[]{-2, 2, -2, 10.5}) {
            int ticks = (int) Math.ceil(Math.abs(destination - travel) / 0.215);
            int settle = destination == 2 ? 0 : 115;
            for (int tick = 0; tick < ticks + settle; tick++) {
                travel += Math.clamp(destination - travel, -0.215, 0.215);
                owner.snapTo(start.add(forward.scale(travel)).add(right.scale(0.13)), yaw, 0);
                for (var drone : drones) {
                    drone.setOldPosAndRot();
                    var slot = squads.observe(drone, owner);
                    test.assertTrue(slot != null && drone.following(), "retain every follower on reversal length "
                            + length + " at " + travel + " position " + drone.position().subtract(start));
                    drone.move(MoverType.SELF, slot.flight.step(drone, level, slot, owner));
                    test.assertTrue(level.noBlockCollision(drone, drone.getBoundingBox().deflate(1E-6)), "solid passage");
                    test.assertTrue(!owner.getBoundingBox().intersects(drone.getBoundingBox().deflate(1E-5)),
                            "make room in length " + length + " at " + travel + " heading to " + destination
                                    + " drone " + drone.position().subtract(start));
                }
            }
            if (settle == 0) continue;
            for (var drone : drones) {
                var slot = squads.observe(drone, owner);
                test.assertTrue(slot.ticket == null && drone.position().closerThan(slot.goal, 0.01)
                                && drone.position().subtract(owner.position()).dot(forward) < -2,
                        "regroup length " + length + " at " + destination + " positions "
                                + drones.stream().map(d -> d.position().subtract(start)).toList());
            }
        }
        for (var d : drones) d.discard();
        for (var pos : blocks) level.removeBlock(pos, false);
    }
}
