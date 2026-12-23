package com.blockdrones;

import java.util.List;

import com.blockdrones.DroneModule.Family;
import com.blockdrones.LaserEmitter.Mode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityProcessor;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

final class TripodCartTests {
    private static final BlockPos ORIGIN = new BlockPos(2, 2, 1);
    private static final BlockPos TARGET = new BlockPos(2, 2, 4);

    private static TripodMinecart putCart(GameTestHelper test, ServerPlayer owner, BlockPos track) {
        var level = test.getLevel();
        var item = Blockdrones.TRIPOD_MINECART_ITEM.get();
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(track), Direction.UP, track, false);
        test.assertTrue(item.useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND, hit)).consumesAction(),
                "place cart on rail");
        var cart = level.getEntitiesOfClass(TripodMinecart.class, new AABB(track)).getFirst();
        test.assertTrue(cart.getPickResult().is(item) && cart.getDropItem() == item, "cart item identity");
        return cart;
    }

    static void cart(GameTestHelper test) {
        var owner = LaserTests.player(test);
        var drone = LaserTests.drone(test, owner);
        var level = test.getLevel();
        var input = CraftingInput.of(1, 2, List.of(new ItemStack(Blockdrones.TRIPOD_ITEM.get()), new ItemStack(Items.MINECART)));
        var recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        var result = recipe.value().assemble(input);
        test.assertTrue(result.is(Blockdrones.TRIPOD_MINECART_ITEM.get()) && result.getCount() == 1, "shapeless cart recipe");
        var track = test.absolutePos(ORIGIN.above(116));
        level.setBlockAndUpdate(track.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(track, Blocks.RAIL.defaultBlockState());
        owner.snapTo(track.east(2), 90, 0);
        drone.snapTo(track.above().north(2), 0, 0);
        drone.emitter.modules.setItem(2, LaserTests.module(Family.COMBAT, 3));
        var cart = putCart(test, owner, track);
        level.setBlockAndUpdate(track.above(), Blocks.STONE_SLAB.defaultBlockState());
        drone.turret.toggle(drone, owner);
        test.assertTrue(!drone.startRiding(cart) && drone.turret.state == Turret.State.NO_TRIPOD,
                "even partial obstruction prevents docking");
        level.removeBlock(track.above(), false);
        level.setBlockAndUpdate(track.above().north(), Blocks.GLASS.defaultBlockState());
        test.assertTrue(!cart.available(drone), "no seeing the cart through a wall");
        level.removeBlock(track.above().north(), false);
        for (int i = 0; i < 10; i++) drone.turret.tick(drone, owner);
        level.setBlockAndUpdate(track.south(2), Blockdrones.TRIPOD.get().defaultBlockState());
        drone.turret.toggle(drone, owner);
        for (int i = 0; i < 16; i++) {
            drone.travel(Vec3.ZERO);
            drone.turret.tick(drone, owner);
        }
        test.assertTrue(drone.getVehicle() == cart && drone.docked() && !cart.available(drone),
                "choose the nearer minecart and occupy its single seat");
        test.assertTrue(drone.recoil(new Vec3(1, 0, 0), Mode.CANNON).equals(Vec3.ZERO), "braced on rail");
        drone.turret.stop(drone, Turret.State.OFF);
        test.assertTrue(!cart.isVehicle() && !drone.docked() && drone.position().equals(cart.seat()),
                "IDLE releases the cart in place");
        drone.turret.toggle(drone, owner);
        drone.turret.tick(drone, owner);
        test.assertTrue(cart.hasPassenger(drone), "reboard after IDLE");
        var problems = new ProblemReporter.Collector();
        var saved = TagValueOutput.createWithContext(problems, level.registryAccess());
        test.assertTrue(cart.save(saved), "save mounted unit");
        drone.discard();
        cart.discard();
        var restored = EntityType.loadEntityRecursive(TagValueInput.create(problems, level.registryAccess(), saved.buildResult()),
                level, EntitySpawnReason.LOAD, EntityProcessor.NOP);
        test.assertTrue(problems.isEmpty() && restored instanceof TripodMinecart
                && level.tryAddFreshEntityWithPassengers(restored), "restore minecart and passenger " + problems.getReport());
        var rider = (DroneEntity) restored.getFirstPassenger();
        test.assertTrue(rider.docked() && rider.turret.active() && rider.isOwnedBy(owner.getUUID()), "restore defense");
        var enemy = test.spawnWithNoFreeWill(EntityTypes.HUSK, TARGET);
        enemy.snapTo(track.above().north(4), 0, 0);
        rider.setHealth(2);
        rider.turret.tick(rider, owner);
        test.assertTrue(rider.turret.escaping() && !rider.isPassenger() && !restored.isVehicle(), "emergency undock");
        enemy.discard();
        rider.discard();
        restored.discard();
        level.removeBlock(track.south(2), false);
        level.removeBlock(track, false);
        level.removeBlock(track.below(), false);
        test.succeed();
    }

    static void rails(GameTestHelper test) {
        var owner = LaserTests.player(test);
        var drone = LaserTests.drone(test, owner);
        var level = test.getLevel();
        var start = test.absolutePos(ORIGIN.above(125));
        for (int i = 0; i < 13; i++) {
            var rail = start.south(i);
            level.setBlockAndUpdate(rail.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(rail, Blocks.POWERED_RAIL.defaultBlockState());
            if (i >= 3 && i <= 5) level.setBlockAndUpdate(rail.above(2), Blocks.GLASS.defaultBlockState());
        }
        var low = start.south(8).above();
        level.setBlockAndUpdate(low, Blocks.STONE.defaultBlockState());
        owner.snapTo(start.east(2), 90, 0);
        var cart = putCart(test, owner, start);
        drone.snapTo(start.above(), 0, 0);
        drone.emitter.modules.setItem(2, LaserTests.module(Family.COMBAT, 3));
        drone.turret.toggle(drone, owner);
        drone.turret.tick(drone, owner);
        test.assertTrue(drone.getVehicle() == cart, "dock above rail");
        var target = test.spawnWithNoFreeWill(EntityTypes.HUSK, TARGET);
        target.snapTo(start.south(3).west(4).above(), 0, 0);
        cart.setDeltaMovement(0, 0, 0.35);
        int fuel = drone.power().remaining();
        for (int i = 0; i < 32; i++) {
            cart.tick();
            drone.rideTick();
            test.assertTrue(drone.position().equals(cart.seat()) && level.noBlockCollision(drone, drone.getBoundingBox())
                    && drone.getBoundingBox().maxY == start.getY() + 2 && drone.getBoundingBox().maxZ <= low.getZ() + 1E-6,
                    "two-block unit clears high roof and stops at low roof on tick " + i + " " + drone.position());
        }
        test.assertTrue(cart.getZ() >= low.getZ() - 0.51 && cart.getDeltaMovement().horizontalDistance() < 0.001
                && drone.power().remaining() == fuel && !target.isAlive(), "moving turret fires, brakes and saves flight fuel");
        drone.turret.stop(drone, Turret.State.OFF);
        drone.discard();
        cart.setDeltaMovement(0, 0, 0.3);
        for (int i = 0; i < 7; i++) cart.tick();
        test.assertTrue(cart.getZ() > low.getZ() + 1, "empty minecart passes under low roof");
        cart.discard();
        target.discard();
        for (var pos : BlockPos.betweenClosed(start.below(), start.south(12).above(2))) level.removeBlock(pos, false);
        test.succeed();
    }

    static void pose(GameTestHelper test) {
        var owner = LaserTests.player(test);
        var drone = LaserTests.drone(test, owner);
        var level = test.getLevel();
        var start = test.absolutePos(ORIGIN.above(142));
        for (int i = 0; i <= 9; i++) {
            var rail = start.south(i);
            level.setBlockAndUpdate(rail.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(rail, Blocks.RAIL.defaultBlockState());
        }
        level.setBlockAndUpdate(start.south(4).above(2), Blocks.GLASS.defaultBlockState());
        owner.snapTo(start.east(2), 90, 0);
        var cart = putCart(test, owner, start);
        drone.snapTo(start.above(), 0, 0);
        drone.emitter.modules.setItem(2, LaserTests.module(Family.COMBAT, 3));
        drone.turret.toggle(drone, owner);
        drone.turret.tick(drone, owner);
        test.assertTrue(drone.getVehicle() == cart, "board for tunnel crossing");
        for (int i = 0; i < 5; i++) drone.turn(new Vec3(1, 0.5, 0.85), 1);
        var initial = drone.facing();
        test.assertTrue(initial.y() < -45 && initial.y() > -90 && initial.x() < 0, "oblique aim");
        for (int i = 0; i <= 40; i++) {
            cart.setOldPosAndRot();
            cart.setPos(Vec3.atBottomCenterOf(start).add(0, 0.0625, Math.min(i, 40 - i) * 0.4));
            drone.rideTick();
            if (i == 3) test.assertTrue(drone.facing().equals(initial), "preserve aim on open track");
            if (i == 6) test.assertTrue(drone.facing().y() < initial.y() && drone.facing().y() > -90,
                    "begin turning before reaching the roof");
            if (i >= 7) {
                test.assertTrue(drone.facing().x() == 0 && drone.facing().y() == -90
                        && drone.getXRot() == 0 && drone.getYRot() == -90,
                        "retain tunnel pose through both exits on tick " + i + " " + drone.facing());
            }
        }
        var target = test.spawnWithNoFreeWill(EntityTypes.HUSK, TARGET);
        target.snapTo(start.south(2).west(4).above(), 0, 0);
        for (int i = 0; i < 30 && target.isAlive(); i++) {
            float before = drone.facing().y();
            drone.rideTick();
            test.assertTrue(Mth.degreesDifferenceAbs(before, drone.facing().y()) <= 180F / DroneEntity.MAX_TURN_TICKS + 0.01F,
                    "turn smoothly from the retained angle");
        }
        test.assertTrue(!target.isAlive(), "reacquire and fire after the return trip");
        target.discard();
        drone.discard();
        cart.discard();
        for (var pos : BlockPos.betweenClosed(start.below(), start.south(9).above(2))) level.removeBlock(pos, false);
        test.succeed();
    }

    static void approach(GameTestHelper test) {
        var owner = LaserTests.player(test);
        var drone = LaserTests.drone(test, owner);
        var level = test.getLevel();
        var start = test.absolutePos(ORIGIN.above(133));
        for (int i = 0; i < 6; i++) {
            level.setBlockAndUpdate(start.south(i).below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(start.south(i), Blocks.RAIL.defaultBlockState());
        }
        owner.snapTo(start.east(3), 90, 0);
        drone.snapTo(start.above().west(2), 0, 0);
        drone.emitter.modules.setItem(2, LaserTests.module(Family.COMBAT, 3));
        var cart = putCart(test, owner, start);
        drone.turret.toggle(drone, owner);
        test.assertTrue(drone.turret.state == Turret.State.DOCKING, "start with clear space");
        level.setBlockAndUpdate(start.above(), Blocks.GLASS.defaultBlockState());
        drone.travel(Vec3.ZERO);
        test.assertTrue(!drone.turret.active() && !cart.isVehicle(), "recheck headroom during approach");
        level.removeBlock(start.above(), false);
        drone.turret.toggle(drone, owner);
        cart.setDeltaMovement(0, 0, 0.08);
        for (int i = 0; i < 30 && !cart.isVehicle(); i++) {
            cart.tick();
            drone.travel(Vec3.ZERO);
            drone.turret.tick(drone, owner);
        }
        test.assertTrue(cart.hasPassenger(drone) && cart.getZ() > start.getZ() + 1, "intercept moving cart");
        cart.discard();
        drone.turret.tick(drone, owner);
        test.assertTrue(!drone.docked() && drone.turret.state == Turret.State.FREE, "unbraced after cart loss");
        drone.discard();
        for (var pos : BlockPos.betweenClosed(start.below(), start.south(5))) level.removeBlock(pos, false);
        test.succeed();
    }
}
