package com.blockdrones;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

final class DronePowerTests {
    private static final BlockPos CENTER = new BlockPos(2, 1, 2);

    private static DroneEntity owned(GameTestHelper test, ServerPlayer owner, BlockPos pos) {
        var drone = new DroneEntity(Blockdrones.DRONE.get(), test.getLevel());
        drone.initializeOwner(owner.getUUID());
        drone.snapTo(test.absolutePos(pos), 0, 0);
        test.assertTrue(test.getLevel().addFreshEntity(drone), "Could not insert drone");
        return drone;
    }

    static void controls(GameTestHelper test) {
        var player = (ServerPlayer) test.makeMockServerPlayer(GameType.SURVIVAL);
        var other = test.makeMockServerPlayer(GameType.CREATIVE);
        var drone = owned(test, player, CENTER);
        var near = test.absolutePos(CENTER.north(2));
        player.snapTo(near, 0, 29);
        other.snapTo(near, 0, 29);
        var menu = new DroneMenu(1, player.getInventory(), drone);
        test.assertTrue(menu.stillValid(player) && !menu.stillValid(other), "Owner access");
        menu.clickMenuButton(player, 1);
        test.assertTrue(menu.needsFuel() && !drone.power().enabled(), "Started empty");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COAL, 2));
        int hotbar = DroneMenu.PLAYER_START + 27;
        test.setBlock(CENTER.north().above(), Blocks.STONE);
        test.assertTrue(!menu.stillValid(player), "Opened through wall");
        menu.quickMoveStack(player, hotbar);
        test.setBlock(CENTER.north().above(), Blocks.AIR);
        player.snapTo(test.absolutePos(CENTER.north(8)), 0, 8);
        menu.quickMoveStack(player, hotbar);
        player.snapTo(near, 0, 29);
        menu.quickMoveStack(other, hotbar);
        test.assertValueEqual(player.getMainHandItem().getCount(), 2, "blocked, distant or foreign transfer");
        menu.quickMoveStack(player, hotbar);
        test.assertTrue(player.getMainHandItem().isEmpty() && !drone.power().enabled(), "Fuel transfer or wake");
        test.assertTrue(!menu.clickMenuButton(other, 1) && !menu.clickMenuButton(player, 2), "Invalid control");
        menu.clickMenuButton(player, 1);
        test.assertValueEqual(drone.power().remaining(), 1600, "coal ignition");
        test.assertTrue(menu.powered() && !menu.needsFuel() && menu.seconds() == 80, "Power feedback");
        drone.fly(Direction.UP, true);
        drone.travel(Vec3.ZERO);
        test.assertValueEqual(drone.power().remaining(), 1598, "fast flight");
        menu.clickMenuButton(player, 0);
        test.assertTrue(!drone.power().enabled(), "Shutdown failed");
        menu.quickMoveStack(other, 0);
        test.assertValueEqual(menu.getSlot(0).getItem().getCount(), 1, "foreign withdrawal");
        menu.quickMoveStack(player, 0);
        test.assertValueEqual(player.getInventory().countItem(Items.COAL), 1, "unburned coal");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 4));
        menu.quickMoveStack(player, hotbar);
        test.assertValueEqual(menu.getSlot(0).getItem().getCount(), 4, "cargo transfer");
        drone.kill(test.getLevel());
        test.assertTrue(!menu.stillValid(player) && !menu.clickMenuButton(player, 1), "Dead drone menu");
        test.assertValueEqual(drone.power().remaining(), 0, "unused fuel expired");
        test.assertValueEqual(DroneRoster.get(test.getLevel()).page(player, new DroneRoster.Request(0)).total(),
                0, "Dead drone still listed");
        test.succeedWhen(() -> test.assertItemEntityCountIs(Items.STONE, CENTER, 2, 4));
    }

    static void roster(GameTestHelper test) {
        var budget = new DroneRoster.RequestBudget();
        test.assertTrue(budget.accept(1) && budget.accept(1) && budget.accept(1),
                "Refresh, page change and power click must fit in the same server tick");
        test.assertTrue(budget.accept(1) && !budget.accept(1) && budget.accept(2), "Request limit and reset");
        var roster = DroneRoster.get(test.getLevel());
        var player = (ServerPlayer) test.makeMockServerPlayer(GameType.SURVIVAL);
        var other = (ServerPlayer) test.makeMockServerPlayer(GameType.CREATIVE);
        var first = owned(test, player, CENTER);
        for (int i = 0; i < DroneRoster.PAGE_SIZE; i++) {
            owned(test, player, new BlockPos(i, 4, 2));
        }
        owned(test, other, CENTER.east());
        player.snapTo(test.absolutePos(CENTER.north(10)), 0, 0);
        var page = roster.page(player, new DroneRoster.Request(0));
        test.assertTrue(page.more() && page.total() == 6 && page.rows().size() == 5, "Owner page size");
        long cursor = page.rows().getLast().number();
        var last = roster.page(player, new DroneRoster.Request(cursor));
        test.assertTrue(!last.more() && last.rows().size() == 1 && last.rows().getFirst().number() > cursor,
                "Roster pagination");
        var row = page.rows().getFirst();
        var start = new DroneRoster.Request(0, row.number(), row.id(), true);
        test.assertValueEqual(roster.page(player, start).result(), DroneRoster.Result.NO_FUEL, "No fuel feedback");
        first.power().inventory().addItem(new ItemStack(Items.COAL));
        var wrong = new DroneRoster.Request(0, row.number(), UUID.randomUUID(), true);
        test.assertValueEqual(roster.page(player, wrong).result(), DroneRoster.Result.UNAVAILABLE, "Wrong identity");
        test.assertValueEqual(roster.page(other, start).result(), DroneRoster.Result.UNAVAILABLE, "Foreign control");
        test.assertTrue(!first.power().enabled() && !first.canOpen(player), "Distant inventory or foreign control");
        test.assertTrue(roster.page(player, start).rows().getFirst().powered(), "Remote power on");
        roster.page(player, new DroneRoster.Request(0, row.number(), row.id(), false));
        test.assertTrue(!first.power().enabled(), "Remote shutdown");
        first.discard();
        test.assertValueEqual(roster.page(player, start).result(), DroneRoster.Result.UNAVAILABLE, "Stale control");
        test.assertValueEqual(roster.page(player, new DroneRoster.Request(0)).total(), 5, "Removed row");
        test.succeed();
    }

    static void fuel(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(CENTER);
        var power = new DronePower();
        power.inventory().addItem(new ItemStack(Items.STONE));
        test.assertTrue(!power.start(level, pos), "Nonfuel ignited");
        power.takeStack();
        for (int i = 0; i < 17; i++) {
            test.assertTrue(power.inventory().addItem(new ItemStack(Items.LAVA_BUCKET)).isEmpty(), "lava transfer");
        }
        power.inventory().addItem(new ItemStack(Items.COAL, 63));
        var held = power.inventory().addItem(new ItemStack(Items.COAL, 3));
        test.assertValueEqual(held.getCount(), 2, "partial transfer");
        test.assertValueEqual(power.inventory().addItem(held).getCount(), 2, "overflow");
        test.assertTrue(power.start(level, pos), "Lava ignition failed");
        test.assertValueEqual(power.remaining(), 20000, "lava burn time");
        test.assertValueEqual(power.estimate(level, pos).hoverTicks(power.remaining()),
                17L * 20000 + 64L * 1600, "bucket remainders and coal reserve");
        test.assertValueEqual(power.takeStack().getCount(), 64, "merged coal");
        for (int i = 0; i < 16; i++) {
            test.assertTrue(power.takeStack().is(Items.LAVA_BUCKET), "Lost unused lava");
        }
        test.assertTrue(power.takeStack().is(Items.BUCKET) && power.takeStack().isEmpty(), "Bucket remainder");

        var sticks = new DronePower();
        sticks.inventory().addItem(new ItemStack(Items.STICK, 2));
        sticks.start(level, pos);
        for (int i = 0; i < 101; i++) {
            sticks.payForTick(level, pos, false);
        }
        test.assertValueEqual(sticks.remaining(), 99, "second stick burn");
        test.assertTrue(sticks.takeStack().isEmpty(), "Burned item retained");
        test.succeed();
    }

    static void lights(GameTestHelper test) {
        var level = test.getLevel();
        var owner = (ServerPlayer) test.makeMockServerPlayer(GameType.CREATIVE);
        var drone = owned(test, owner, CENTER);
        var cargo = drone.power().inventory();
        cargo.setItem(0, new ItemStack(Items.COAL, 34));
        drone.updateDataBeforeSync();
        test.assertTrue(drone.ownerHue() >= 0 && drone.fuelLight() == DroneLight.OFF, "Unpowered appearance");
        test.assertTrue(drone.setPowered(true), "Power on");
        drone.updateDataBeforeSync();
        test.assertValueEqual(drone.fuelLight(), DroneLight.BLUE, "active burn plus 33 coal");
        test.assertValueEqual(drone.spaceLight(), DroneLight.BLUE, "room for cargo");
        test.assertValueEqual(drone.healthLight(), DroneLight.BLUE, "full health");
        test.assertValueEqual(cargo.countItem(Items.COAL), 33, "estimate consumed fuel");
        test.assertTrue(drone.power().estimate(level, drone.blockPosition())
                == drone.power().estimate(level, drone.blockPosition()), "Rescanned unchanged cargo");
        var stages = new DroneLight[]{DroneLight.GREEN, DroneLight.YELLOW, DroneLight.ORANGE, DroneLight.RED};
        int[] remove = {11, 11, 8, 3};
        for (int i = 0; i < stages.length; i++) {
            cargo.removeItem(0, remove[i]);
            drone.updateDataBeforeSync();
            test.assertValueEqual(drone.fuelLight(), stages[i], "withdrawal " + i);
        }
        for (int i = 0; i < DronePower.SLOTS; i++) {
            cargo.setItem(i, new ItemStack(Items.STONE, 64));
        }
        test.hurt(drone, drone.damageSources().generic(), 6);
        drone.updateDataBeforeSync();
        test.assertValueEqual(drone.spaceLight(), DroneLight.RED, "full cargo");
        test.assertValueEqual(drone.healthLight(), DroneLight.ORANGE, "damaged chassis");
        drone.setPowered(false);
        drone.updateDataBeforeSync();
        test.assertTrue(drone.fuelLight() == DroneLight.OFF && drone.healthLight() == DroneLight.OFF
                && drone.spaceLight() == DroneLight.OFF, "Shutdown left lights on");
        test.assertValueEqual(drone.power().remaining(), 1600, "shutdown lost fuel");
        test.succeed();
    }

    static void save(GameTestHelper test) {
        var level = test.getLevel();
        var drone = owned(test, (ServerPlayer) test.makeMockServerPlayer(GameType.CREATIVE), CENTER);
        var pos = drone.blockPosition();
        drone.power().inventory().addItem(new ItemStack(Items.LAVA_BUCKET));
        drone.power().inventory().addItem(new ItemStack(Items.COAL, 2));
        drone.power().start(level, pos);
        drone.fly(Direction.UP, false);
        drone.travel(Vec3.ZERO);
        var problems = new ProblemReporter.Collector();
        var output = TagValueOutput.createWithContext(problems, level.registryAccess());
        test.assertTrue(drone.save(output), "Drone refused to save");
        drone.discard();
        var restored = Blockdrones.DRONE.get().create(level, EntitySpawnReason.LOAD);
        restored.load(TagValueInput.create(problems, level.registryAccess(), output.buildResult()));
        var copiedTag = output.buildResult().copy();
        copiedTag.remove("UUID");
        var copy = Blockdrones.DRONE.get().create(level, EntitySpawnReason.STRUCTURE);
        copy.load(TagValueInput.create(problems, level.registryAccess(), copiedTag));
        test.assertTrue(!copy.power().enabled() && copy.power().remaining() == 0 && copy.power().takeStack().isEmpty(),
                "Structure copy duplicated supplies");
        test.assertTrue(problems.isEmpty(), problems.getReport());
        test.assertTrue(level.addFreshEntity(restored), "Could not reload drone");
        test.assertTrue(restored.power().enabled(), "Lost power state");
        test.assertValueEqual(restored.ownerHue(), drone.ownerHue(), "saved owner hue");
        test.assertValueEqual(restored.fuelLight(), DroneLight.YELLOW, "lava and coal on reload");
        test.assertValueEqual(restored.power().remaining(), 19999, "saved burn time");
        var before = restored.position();
        restored.travel(Vec3.ZERO);
        test.assertValueEqual(restored.position(), before, "stale flight after reload");
        test.assertValueEqual(restored.power().remaining(), 19998, "restored burn time");
        test.hurt(restored, restored.damageSources().generic(), 20F);
        test.succeedWhen(() -> {
            test.assertItemEntityCountIs(Items.COAL, CENTER, 2, 2);
            test.assertItemEntityCountIs(Items.BUCKET, CENTER, 2, 1);
            test.assertItemEntityNotPresent(Items.LAVA_BUCKET);
        });
    }

    static void takeoff(GameTestHelper test) {
        var level = test.getLevel();
        test.setBlock(CENTER.below(), Blocks.STONE);
        var drone = test.spawn(Blockdrones.DRONE.get(), CENTER);
        var start = drone.position();
        drone.power().inventory().addItem(new ItemStack(Items.STICK));
        test.runAfterDelay(5, () -> {
            test.assertTrue(drone.onGround(), "Drone should start grounded");
            drone.power().start(level, drone.blockPosition());
            drone.fly(Direction.UP, false);
            test.runAfterDelay(7, () -> {
                test.assertTrue(drone.position().distanceTo(start.add(0, 1, 0)) < 1e-6, "Short takeoff");
                var second = test.spawn(Blockdrones.DRONE.get(), CENTER.above().east());
                drone.fly(Direction.EAST, true);
                drone.travel(Vec3.ZERO);
                test.assertTrue(!drone.getBoundingBox().intersects(second.getBoundingBox()), "Flew into drone");
                drone.shutDown();
                int balance = drone.power().remaining();
                test.runAfterDelay(3, () -> {
                    test.assertTrue(drone.fallDistance > 0, "Drone should be falling");
                    var falling = drone.position();
                    drone.power().start(level, drone.blockPosition());
                    drone.travel(Vec3.ZERO);
                    test.assertValueEqual(drone.position(), falling, "Midair restart failed to brake");
                    test.assertValueEqual(drone.power().remaining(), balance - 1, "restart fuel");
                    test.succeed();
                });
            });
        });
    }

    static void water(GameTestHelper test) {
        var drone = test.spawn(Blockdrones.DRONE.get(), CENTER);
        drone.power().inventory().addItem(new ItemStack(Items.COAL));
        drone.power().start(test.getLevel(), drone.blockPosition());
        test.setBlock(CENTER, Blocks.WATER);
        var blasts = DroneBlastTests.watch(drone);
        test.succeedWhen(() -> {
            test.assertTrue(drone.isDeadOrDying(), "Powered drone survived water");
            test.assertValueEqual(blasts.size(), 1, "water death explosion");
            test.assertBlockPresent(Blocks.WATER, CENTER);
        });
    }

    static void flight(GameTestHelper test) {
        var level = test.getLevel();
        var drone = test.spawn(Blockdrones.DRONE.get(), CENTER.above(2));
        var start = drone.position();
        drone.power().inventory().addItem(new ItemStack(Items.COAL));
        drone.power().start(level, drone.blockPosition());
        test.assertTrue(drone.fly(Direction.UP, false), "Flight rejected");
        test.assertTrue(!drone.fly(Direction.DOWN, true), "Overlapping flight accepted");
        for (int i = 0; i < 5; i++) {
            drone.travel(Vec3.ZERO);
            test.assertTrue(Math.abs(drone.getY() - start.y - Math.min(1, (i + 1) * 0.215)) < 1e-6, "Normal speed");
        }
        test.assertTrue(drone.fly(Direction.EAST, true), "Fast flight rejected");
        for (int i = 0; i < 3; i++) {
            drone.travel(Vec3.ZERO);
            test.assertTrue(Math.abs(drone.getX() - start.x - Math.min(1, (i + 1) * 0.35)) < 1e-6, "Fast speed");
        }
        test.assertValueEqual(drone.power().remaining(), 1589, "flight cost");
        var end = drone.position();
        test.setBlock(CENTER.above(3).east(2), Blocks.STONE);
        drone.fly(Direction.EAST, false);
        drone.travel(Vec3.ZERO);
        test.assertTrue(drone.position().distanceTo(end) < 1e-6, "Passed through wall");
        test.setBlock(CENTER.above(3).east(2), Blocks.AIR);
        test.runAfterDelay(6, () -> {
            test.assertTrue(drone.position().distanceTo(end) < 1e-6, "Drifted after wall removed");
            test.assertTrue(drone.power().remaining() < 1588, "Hover was free");
            drone.knockback(0.4, 1, 0, drone.damageSources().generic(), 1F, false);
            drone.travel(Vec3.ZERO);
            test.assertTrue(drone.getX() < end.x, "Powered drone ignored knockback");
            drone.shutDown();
            int remaining = drone.power().remaining();
            test.runAfterDelay(5, () -> {
                test.assertTrue(drone.getY() < end.y, "Shutdown did not restore gravity");
                test.assertValueEqual(drone.power().remaining(), remaining, "shutdown burn time");
                test.succeed();
            });
        });
    }

    static void exhaustion(GameTestHelper test) {
        test.setBlock(CENTER.below(), Blocks.STONE);
        var drone = test.spawn(Blockdrones.DRONE.get(), CENTER.above(5));
        var start = drone.position();
        var level = test.getLevel();
        drone.power().inventory().addItem(new ItemStack(Items.STICK));
        drone.power().start(level, drone.blockPosition());
        test.runAfterDelay(90, () -> {
            test.assertValueEqual(drone.position(), start, "hover position");
            test.assertTrue(drone.power().remaining() > 0 && drone.power().remaining() < 15, "Wrong burn rate");
            int ticks = drone.power().remaining();
            for (int i = 1; i < ticks; i++) {
                drone.travel(Vec3.ZERO);
            }
            drone.fly(Direction.EAST, true);
            drone.travel(Vec3.ZERO);
            test.assertTrue(Math.abs(drone.getX() - start.x - 0.215) < 1e-6, "Last tick bought free acceleration");
            test.succeedWhen(() -> {
                test.assertTrue(!drone.power().enabled() && drone.onGround(), "Did not fall on exhaustion");
                test.assertTrue(Math.abs(drone.getX() - start.x - 0.215) < 1e-6, "Continued thrust without fuel");
                test.assertValueEqual(drone.power().remaining(), 0, "exhausted fuel");
                drone.updateDataBeforeSync();
                test.assertTrue(drone.fuelLight() == DroneLight.OFF && drone.healthLight() == DroneLight.OFF
                        && drone.spaceLight() == DroneLight.OFF, "Exhaustion left lights on");
                test.assertTrue(drone.isAlive() && drone.getHealth() < 10F, "Expected fall damage");
            });
        });
    }
}
