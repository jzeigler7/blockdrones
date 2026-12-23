package com.blockdrones;

import com.blockdrones.DroneModule.Family;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.Vec3;

final class SquadTests {
    private static ServerPlayer owner(GameTestHelper test) {
        var owner = (ServerPlayer) test.makeMockServerPlayer(GameType.SURVIVAL);
        owner.snapTo(test.absolutePos(new BlockPos(12, 80, 12)), 0, 0);
        return owner;
    }

    private static DroneEntity member(GameTestHelper test, ServerPlayer player) {
        var d = LaserTests.drone(test, player);
        d.snapTo(player.blockPosition().above().north(3), 0, 0);
        test.assertTrue(FollowSquads.get(player.level()).recruit(player, d, false), "recruit");
        return d;
    }

    private static SquadCommand aim(ServerPlayer player, BlockPos pos, int gesture) {
        player.tickCount++;
        var direction = Vec3.atCenterOf(pos).subtract(player.getEyePosition()).normalize();
        player.setXRot((float) -Math.toDegrees(Math.asin(direction.y)));
        player.setYRot((float) Math.toDegrees(Math.atan2(-direction.x, direction.z)));
        return new SquadCommand(player.tickCount, gesture, pos, 0, direction);
    }

    private static void run(GameTestHelper test, DroneEntity drone, ServerPlayer owner) {
        for (int t = 0; t < 400 && drone.order != null; t++) {
            drone.travel(Vec3.ZERO);
            if (drone.order != null) drone.order.tick(drone, owner);
            if (drone.emitter.aim > 0) drone.emitter.advance(drone, owner);
            if (drone.emitter.green > 0) drone.emitter.green--;
            if (drone.emitter.orange > 0) drone.emitter.orange--;
        }
        test.assertTrue(drone.order == null, "finite job at " + drone.position());
    }

    static void dispatch(GameTestHelper test) {
        var p = owner(test);
        var level = p.level();
        var pos = p.blockPosition().south(10);
        var stand = pos.east(2);
        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(stand, Blockdrones.TRIPOD.get().defaultBlockState());
        test.assertTrue(SquadCommand.terrain(level.getBlockState(pos)) && !SquadCommand.terrain(Blocks.OAK_DOOR.defaultBlockState())
                && !SquadCommand.terrain(Blocks.CHEST.defaultBlockState()), "only ordinary terrain");
        test.assertTrue(aim(p, pos, 1).handle(p).contains("No available"), "empty squad");
        var d = member(test, p);
        var squads = FollowSquads.get(level);
        aim(p, pos, 3).handle(p);
        test.assertTrue(d.following(), "no combat module");
        var wall = p.blockPosition().south(3).above();
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        aim(p, pos, 1).handle(p);
        test.assertTrue(d.following(), "blocked owner ray");
        level.removeBlock(wall, false);
        var cmd = aim(p, pos, 1);
        String result = cmd.handle(p);
        test.assertTrue(!d.following() && d.order != null && cmd.handle(p).isEmpty(), "move exactly once " + result);
        run(test, d, p);
        test.assertTrue(!d.turret.active() && d.blockPosition().equals(pos.above(2)), "arrive idle");
        test.assertTrue(squads.recruit(p, d, false), "call worker");
        d.power().inventory().setItem(2, LaserTests.module(Family.COMBAT, 3));
        d.power().inventory().setItem(3, new ItemStack(Blockdrones.TRIPOD_ITEM.get()));
        aim(p, pos, 3).handle(p);
        run(test, d, p);
        test.assertTrue(d.turret.state == Turret.State.FREE && !d.docked() && !d.power().inventory().getItem(3).isEmpty(), "unbraced post");
        test.assertTrue(!squads.recruit(p, d, false) && squads.toggle(p) == 1, "group recall");
        d.snapTo(p.blockPosition().north(2).above(), 0, 0);
        SquadOrder.assign(p, SquadOrder.Kind.DOCK, stand, null);
        test.assertTrue(SquadOrder.claimed(level, stand) && SquadOrder.assign(p, SquadOrder.Kind.DOCK, stand, null)
                .contains("already"), "reserve exact distant tripod");
        run(test, d, p);
        test.assertTrue(d.docked() && d.turret.active() && !SquadOrder.claimed(level, stand), "dock");
        d.discard();
        level.removeBlock(pos, false);
        level.removeBlock(stand, false);
        test.succeed();
    }

    static void harvest(GameTestHelper test) {
        var p = owner(test);
        var level = p.level();
        var pos = p.blockPosition().south(6);
        var d = member(test, p);
        var cargo = d.power().inventory();
        level.setBlockAndUpdate(pos.below(), Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        aim(p, pos, 2).handle(p);
        test.assertTrue(d.following(), "stone needs gear");
        cargo.setItem(1, LaserTests.module(Family.EXTRACTION, 3));
        String result = aim(p, pos, 2).handle(p);
        run(test, d, p);
        test.assertTrue(level.isEmptyBlock(pos) && cargo.countItem(Items.COBBLESTONE) == 1
                && d.emitter.modules.getItem(0).getDamageValue() == 1, "one real drop and wear " + result + " " + d.position());
        d.snapTo(p.blockPosition().north(2).above(), 0, 0);
        test.assertTrue(FollowSquads.get(level).recruit(p, d, false), "recall");
        var wheat = (CropBlock) Blocks.WHEAT;
        for (int i = 0; i < 3; i++) {
            level.setBlockAndUpdate(pos.east(i).below(), Blocks.FARMLAND.defaultBlockState());
            level.setBlockAndUpdate(pos.east(i), wheat.getStateForAge(i == 1 ? 2 : 7));
        }
        cargo.setItem(3, LaserTests.module(Family.AGRICULTURAL, 3));
        cargo.setItem(4, new ItemStack(Items.WHEAT_SEEDS, 2));
        result = aim(p, pos, 1).handle(p);
        run(test, d, p);
        test.assertTrue(cargo.countItem(Items.WHEAT) == 2 && d.emitter.modules.getItem(1).getDamageValue() == 2,
                "two mature crops " + result + " count " + cargo.countItem(Items.WHEAT) + " " + d.position());
        for (int i = 0; i < 3; i++) {
            test.assertTrue(level.getBlockState(pos.east(i)) == wheat.getStateForAge(i == 1 ? 2 : 0), "replant " + i);
            level.removeBlock(pos.east(i), false);
            level.removeBlock(pos.east(i).below(), false);
        }
        d.discard();
        test.succeed();
    }

    static void pursuit(GameTestHelper test) {
        var p = owner(test);
        var d = member(test, p);
        d.emitter.modules.setItem(2, LaserTests.module(Family.COMBAT, 3));
        var mob = test.spawnWithNoFreeWill(EntityTypes.HUSK, new BlockPos(2, 1, 2));
        mob.snapTo(p.blockPosition().south(14), 0, 0);
        SquadOrder.assign(p, SquadOrder.Kind.KILL, mob.blockPosition(), mob);
        run(test, d, p);
        test.assertTrue(!mob.isAlive() && !d.following() && !d.turret.active(), "pursue only selected hostile");
        d.discard();
        mob.discard();
        test.succeed();
    }
}
