package com.blockdrones;

import com.blockdrones.DroneModule.Family;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.Vec3;

final class SquadTests {
    private static ServerPlayer owner(GameTestHelper test) {
        return owner(test, new BlockPos(12, 80, 12));
    }

    private static ServerPlayer owner(GameTestHelper test, BlockPos origin) {
        var owner = (ServerPlayer) test.makeMockServerPlayer(GameType.SURVIVAL);
        owner.snapTo(test.absolutePos(origin), 0, 0);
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
        var direction = Vec3.atCenterOf(pos).add(0, gesture < 0 ? 0.499 : 0, 0).subtract(player.getEyePosition()).normalize();
        player.setXRot((float) -Math.toDegrees(Math.asin(direction.y)));
        player.setYRot((float) Math.toDegrees(Math.atan2(-direction.x, direction.z)));
        return new SquadCommand(player.tickCount, gesture, pos, 0, direction);
    }

    // Match ServerLevel.tickNonPassenger before manual movement. Avoidance compares
    // a neighbor's current position with its last tick, even after it stops moving.
    private static void travel(DroneEntity drone) {
        drone.commonTick();
        drone.travel(Vec3.ZERO);
    }

    // ItemEntity.tick alone leaves tickCount at zero and tries to merge every frame.
    private static void tickDrops(net.minecraft.server.level.ServerLevel level, net.minecraft.world.phys.AABB area) {
        for (var item : level.getEntitiesOfClass(ItemEntity.class, area)) {
            if (!item.isRemoved()) level.tickNonPassenger(item);
        }
    }

    // These loops step orders without ticking the world. Release the
    // stationary fixture drops explicitly. The live crew test ticks items.
    private static void pickup(DroneEntity drone) {
        var level = (net.minecraft.server.level.ServerLevel) drone.level();
        for (var item : level.getEntitiesOfClass(ItemEntity.class, DronePickup.reach(drone))) {
            if (DronePickup.accessible(drone, item)) item.setNoPickUpDelay();
        }
        DronePickup.scan(drone, level);
    }

    private static void run(GameTestHelper test, DroneEntity drone, ServerPlayer owner) {
        for (int t = 0; t < 400 && drone.order != null; t++) {
            travel(drone);
            pickup(drone);
            if (drone.order != null) drone.order.tick(drone, owner);
            if (drone.emitter.aim > 0) drone.emitter.advance(drone, owner);
            if (drone.emitter.green > 0) drone.emitter.green--;
            if (drone.emitter.orange > 0) drone.emitter.orange--;
        }
        test.assertTrue(drone.order == null, "finite job at " + drone.position()
                + (drone.order == null ? "" : " to " + drone.order.goal + " " + drone.order.work));
    }

    static void dispatch(GameTestHelper test) {
        var p = owner(test, new BlockPos(12, 80, 6));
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
        var other = owner(test);
        aim(other, pos, 1).handle(other);
        test.assertTrue(d.following(), "foreign owner cannot dispatch");
        var distant = p.blockPosition().south(66).above();
        TestArena.requireSpace(test, distant, 1, 1);
        level.setBlockAndUpdate(distant, Blocks.STONE.defaultBlockState());
        aim(p, distant, 1).handle(p);
        test.assertTrue(d.following(), "reject beyond 64");
        level.removeBlock(distant, false);
        var cmd = aim(p, pos, 1);
        String result = cmd.handle(p);
        test.assertTrue(!d.following() && d.order != null && cmd.handle(p).isEmpty(), "move exactly once " + result);
        d = LaserTests.reload(test, d);
        test.assertTrue(d.order != null && SquadOrder.claimed(level, pos), "save and resume in flight");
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
        var low = member(test, p);
        low.power().inventory().clearContent();
        while (low.power().remaining() > 3) low.power().payForTick(level, low.blockPosition(), true);
        aim(p, pos, 1).handle(p);
        test.assertTrue(low.following() && low.order == null, "insufficient reserve leaves worker assigned");
        low.discard();
        level.removeBlock(pos, false);
        level.removeBlock(stand, false);
        test.succeed();
    }

    static void twoOwners(GameTestHelper test) {
        var a = owner(test);
        var b = owner(test, new BlockPos(16, 80, 12));
        var level = a.level();
        var miner = member(test, a);
        var neighbor = member(test, b);
        var squads = FollowSquads.get(level);
        var pos = a.blockPosition().south(7);
        level.setBlockAndUpdate(pos.below(), Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        for (var d : java.util.List.of(miner, neighbor)) {
            d.power().inventory().setItem(1, LaserTests.module(Family.EXTRACTION, 3));
        }
        test.assertTrue(!squads.recruit(b, miner, false), "a foreign caller cannot recruit a follower");
        aim(a, pos, SquadCommand.DOUBLE).handle(a);
        aim(b, pos, SquadCommand.DOUBLE).handle(b);
        test.assertTrue(!miner.following() && neighbor.following() && neighbor.order == null
                && miner.getUUID().equals(SquadOrder.claimant(level, pos)), "only the first miner owns the cut");
        for (int t = 0; t < 160 && !level.isEmptyBlock(pos) && miner.order != null; t++) {
            travel(miner);
            miner.order.tick(miner, a);
        }
        var area = new net.minecraft.world.phys.AABB(pos).inflate(3);
        var items = level.getEntitiesOfClass(ItemEntity.class, area);
        test.assertTrue(items.size() == 1 && items.getFirst().getItem().is(Items.COBBLESTONE), "one real drop");
        var drop = items.getFirst();
        drop.setNoPickUpDelay();
        neighbor.snapTo(drop.position(), 0, 0);
        DronePickup.scan(neighbor, level);
        test.assertTrue(drop.isAlive() && neighbor.power().inventory().countItem(Items.COBBLESTONE) == 0,
                "neighbor cannot intercept the other squad's harvest");
        neighbor.snapTo(b.blockPosition().north(3), 0, 0);
        run(test, miner, a);
        test.assertTrue(miner.power().inventory().countItem(Items.COBBLESTONE) == 1
                && level.getEntitiesOfClass(ItemEntity.class, area).isEmpty() && !SquadOrder.claimed(level, pos)
                && !miner.following() && neighbor.following() && squads.size(b.getUUID()) == 1,
                "miner recovered its cargo and returned to idle without dismissing the other squad");

        // Identical stacks from both owners reach the same cell. Exercise
        // vanilla's stationary merge pass before interrupting either worker.
        var other = pos.east(4);
        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(other, Blocks.STONE.defaultBlockState());
        miner.snapTo(a.blockPosition().above().north(3), 0, 0);
        neighbor.snapTo(b.blockPosition().above().north(3), 0, 0);
        test.assertTrue(squads.recruit(a, miner, false), "recall the miner");
        aim(a, pos, SquadCommand.DOUBLE).handle(a);
        aim(b, other, SquadCommand.DOUBLE).handle(b);
        for (int t = 0; t < 160 && (!level.isEmptyBlock(pos) || !level.isEmptyBlock(other)); t++) {
            for (var d : java.util.List.of(miner, neighbor)) {
                if (level.isEmptyBlock(d == miner ? pos : other)) continue;
                test.assertTrue(d.order != null, "both miners deployed");
                travel(d);
                d.order.tick(d, d == miner ? a : b);
                if (d.emitter.green > 0) d.emitter.green--;
            }
        }
        var overlap = area.inflate(3);
        items = level.getEntitiesOfClass(ItemEntity.class, overlap);
        test.assertTrue(items.size() == 2, "both cuts dropped stone");
        for (var item : items) {
            item.setPos(Vec3.atBottomCenterOf(pos));
            item.setDeltaMovement(Vec3.ZERO);
            item.setNoGravity(true);
        }
        for (int t = 0; t < 41; t++) tickDrops(level, overlap);
        test.assertTrue(items.stream().allMatch(i -> i.isAlive() && i.getItem().getCount() == 1)
                && items.stream().filter(i -> DronePickup.eligible(miner, i)).count() == 1
                && items.stream().filter(i -> DronePickup.eligible(neighbor, i)).count() == 1,
                "overlapping work drops stay separate");
        miner.cancelOrder();
        test.assertTrue(items.stream().filter(i -> i.getTarget() == null).count() == 1
                && neighbor.getUUID().equals(SquadOrder.claimant(level, other)), "cancel releases only one order");
        neighbor.cancelOrder();
        test.assertTrue(items.stream().allMatch(i -> i.getTarget() == null), "release interrupted work drops");
        neighbor.snapTo(Vec3.atBottomCenterOf(pos), 0, 0);
        DronePickup.scan(neighbor, level);
        test.assertTrue(neighbor.power().inventory().countItem(Items.COBBLESTONE) == 2
                && level.getEntitiesOfClass(ItemEntity.class, overlap).isEmpty(), "ordinary pickup resumes");
        miner.discard();
        neighbor.discard();
        level.removeBlock(pos.below(), false);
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
        var broken = LaserTests.module(Family.EXTRACTION, 3);
        broken.setDamageValue(broken.getMaxDamage());
        cargo.setItem(1, broken);
        aim(p, pos, 2).handle(p);
        test.assertTrue(d.following(), "broken module rejected");
        cargo.setItem(1, LaserTests.module(Family.EXTRACTION, 3));
        for (int i = 2; i < cargo.getContainerSize(); i++) cargo.setItem(i, new ItemStack(Items.DIRT, 64));
        aim(p, pos, 2).handle(p);
        test.assertTrue(d.following(), "full cargo");
        for (int i = 2; i < cargo.getContainerSize(); i++) cargo.setItem(i, ItemStack.EMPTY);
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
        mob.discard();
        d.snapTo(p.blockPosition().north(3).above(), 0, 0);
        test.assertTrue(FollowSquads.get(p.level()).recruit(p, d, false), "recall hunter");
        var second = test.spawnWithNoFreeWill(EntityTypes.HUSK, new BlockPos(2, 1, 2));
        second.snapTo(p.blockPosition().south(7), 0, 0);
        SquadOrder.assign(p, SquadOrder.Kind.KILL, second.blockPosition(), second);
        var wall = p.blockPosition().south(3);
        for (int i = 0; i < 6; i++) p.level().setBlockAndUpdate(wall.above(i), Blocks.STONE.defaultBlockState());
        for (int i = 0; i < 82 && d.order != null; i++) d.order.tick(d, p);
        test.assertTrue(d.order == null && second.getHealth() == second.getMaxHealth(), "lose sight without phantom hits");
        for (int i = 0; i < 6; i++) p.level().removeBlock(wall.above(i), false);
        second.discard();
        d.discard();
        TestArena.clearDrops(test, p.blockPosition());
        test.succeed();
    }

    static void controls(GameTestHelper test) {
        var p = owner(test);
        var bar = new ActionBar();
        var inv = p.getInventory();
        inv.setSelectedSlot(4);
        inv.setItem(4, new ItemStack(Items.DIAMOND, 7));
        test.assertTrue(SquadAction.parse("std") == SquadAction.STD && SquadAction.parse("BOOM") == null,
                "registry");
        var bind = new ActionBar.Input("Std", aim(p, p.blockPosition(), ActionBar.BIND));
        test.assertTrue(bar.handle(p, bind).equals("Standard Shot") && inv.getSelectedSlot() == 0
                && bar.state(-1).at(0) == SquadAction.STD && bar.handle(p, bind).isEmpty(), "bind only and select");
        bar.handle(p, new ActionBar.Input("STD", aim(p, p.blockPosition(), ActionBar.REMOVE)));
        test.assertTrue(bar.state(-1).at(0) == null && inv.getItem(0).isEmpty(), "discard without item");
        inv.setSelectedSlot(4);
        test.assertTrue(bar.bind(p, SquadAction.STD) == 0 && bar.bind(p, SquadAction.STD) == 0,
                "first empty, reuse existing");
        inv.setSelectedSlot(7);
        test.assertTrue(bar.bind(p, SquadAction.CAN) == 7 && bar.state(-1).at(7) == SquadAction.CAN
                && inv.getItem(7).isEmpty(), "virtual only");
        for (int i = 0; i < 9; i++) if (inv.getItem(i).isEmpty()) inv.setItem(i, new ItemStack(Items.DIRT));
        test.assertTrue(bar.refresh(p) && bar.state(-1).slots() == 0 && bar.bind(p, SquadAction.RAP) == -1
                && inv.countItem(Items.DIAMOND) == 7 && inv.countItem(Items.DIRT) == 8, "real items take precedence");
        test.succeed();
    }

    static void actions(GameTestHelper test) {
        var p = owner(test, TestArena.center(test, 80).south(1));
        var d = member(test, p);
        var level = p.level();
        var pos = p.blockPosition().south(16);
        var module = LaserTests.module(Family.COMBAT, 3);
        d.power().inventory().setItem(3, module);
        var bar = new ActionBar();
        TestArena.requireSpace(test, d.blockPosition(), 36, 36);
        for (var action : new SquadAction[]{SquadAction.STD, SquadAction.RAP, SquadAction.CAN, SquadAction.CLU, SquadAction.RING}) {
            level.setBlockAndUpdate(pos, Blocks.OBSIDIAN.defaultBlockState());
            d.snapTo(p.blockPosition().north(3).above(), 0, 0);
            d.emitter.orange = 0;
            p.tickCount += 4;
            p.getInventory().setSelectedSlot(bar.bind(p, action));
            int initial = DroneModule.remaining(module);
            var input = new ActionBar.Input(action.name(), aim(p, pos, ActionBar.USE));
            var result = bar.handle(p, input);
            test.assertTrue(d.order != null && d.following() && bar.handle(p, input).isEmpty(), "single activation " + result);
            test.assertTrue(d.order.goal.equals(d.position()), "fire from current formation slot");
            d.order.tick(d, p);
            test.assertTrue(d.emitter.aim == action.mode.aim, "aim begins on the first server tick");
            run(test, d, p);
            int paid = initial - DroneModule.remaining(module);
            test.assertTrue(d.following() && d.emitter.mode == action.mode && d.emitter.orange > 0
                    && (action == SquadAction.RING ? paid > 0 : paid == action.mode.cost(module)),
                    action + " exact trigger and cooldown " + paid + " " + d.emitter.last);
            if (action == SquadAction.CAN) test.assertTrue(d.getHealth() == 8, "cannon strain");
            if (action == SquadAction.STD) {
                p.tickCount += 5;
                bar.handle(p, new ActionBar.Input("STD", aim(p, pos, ActionBar.USE)));
                test.assertTrue(d.order == null, "no cooldown bypass");
            }
        }
        d.discard();
        level.removeBlock(pos, false);
        test.succeed();
    }

    static void cover(GameTestHelper test) {
        var p = owner(test);
        var d = member(test, p);
        var level = p.level();
        var pos = p.blockPosition().south(10).below();
        for (int i = -1; i <= 1; i++) level.setBlockAndUpdate(pos.east(i), Blocks.STONE.defaultBlockState());
        var target = aim(p, pos, ActionBar.USE);
        Maneuver.activate(p, SquadAction.SHEL, target);
        test.assertTrue(d.order != null && d.following(), "partial shell");
        for (int i = 0; i < 60; i++) {
            travel(d);
            d.order.tick(d, p);
        }
        test.assertTrue(d.position().closerThan(d.order.goal, 0.1) && !d.getBoundingBox().intersects(p.getBoundingBox()), "physical cover");
        Maneuver.activate(p, SquadAction.SHEL, target);
        test.assertTrue(d.order == null && d.following(), "toggle off");
        d.snapTo(p.blockPosition().north(3).above(), 0, 0);
        d.power().inventory().setItem(3, new ItemStack(Items.COBBLESTONE, 5));
        var result = Maneuver.activate(p, SquadAction.WALL, target);
        run(test, d, p);
        int count = 0;
        for (int i = -1; i <= 1; i++) for (int h = 0; h <= 3; h++) {
            var cell = pos.east(i).above(h);
            if (level.getBlockState(cell).is(Blocks.COBBLESTONE)) count++;
            level.removeBlock(cell, false);
        }
        test.assertTrue(count == 5 && d.power().inventory().countItem(Items.COBBLESTONE) == 0 && d.following(),
                "partial wall spends five " + count + " " + result);
        d.discard();
        test.succeed();
    }

    static void log(GameTestHelper test) {
        var p = owner(test, TestArena.center(test, 80).west(6).north(12));
        var d = member(test, p);
        var level = p.level();
        var root = p.blockPosition().south(10);
        var cargo = d.power().inventory();
        cargo.setItem(2, LaserTests.module(Family.EXTRACTION, 5));
        cargo.setItem(3, LaserTests.module(Family.AGRICULTURAL, 5));
        for (int i = 0; i < 3; i++) {
            var base = root.east(6 * i);
            var log = i == 0 ? Blocks.OAK_LOG : Blocks.BIRCH_LOG;
            var leaves = i == 0 ? Blocks.OAK_LEAVES : Blocks.BIRCH_LEAVES;
            for (int h = 0; h < 4; h++) {
                level.setBlockAndUpdate(base.above(h), log.defaultBlockState());
                if (i == 2) {
                    for (var cell : BlockPos.betweenClosed(base.above(h), base.above(h).east().south())) {
                        level.setBlockAndUpdate(cell, log.defaultBlockState());
                    }
                }
            }
            if (i == 0) level.setBlockAndUpdate(base.above(3).east(), log.defaultBlockState());
            for (var cell : BlockPos.betweenClosed(base.above(3).north(2).west(2), base.above(5).south(2).east(2))) {
                if (level.isEmptyBlock(cell)) level.setBlockAndUpdate(cell, leaves.defaultBlockState());
            }
        }
        for (int pass = 0; pass < 2; pass++) {
            var base = root.east(pass * 6);
            var answer = aim(p, base.above(), pass == 0 ? SquadCommand.TAP : SquadCommand.HOLD).handle(p);
            test.assertTrue(d.order != null && !d.following(), "logging starts " + answer);
            boolean entered = false;
            for (int t = 0; t < 4500 && d.order != null; t++) {
                travel(d);
                pickup(d);
                if (d.position().closerThan(Vec3.atBottomCenterOf(base), 0.01)
                        && level.getBlockState(base.above()).is(net.minecraft.tags.BlockTags.LOGS)) entered = true;
                d.order.tick(d, p);
                if (d.emitter.green > 0) d.emitter.green--;
            }
            test.assertTrue(entered && d.order == null, "base first, occupy, then finish " + pass + " " + d.position().subtract(p.position()));
            if (pass == 0) {
                test.assertTrue(level.getBlockState(root.east(6)).is(Blocks.BIRCH_LOG)
                        && cargo.countItem(Items.OAK_LOG) == 5, "only first tree with branch " + cargo.countItem(Items.OAK_LOG));
                test.assertTrue(FollowSquads.get(level).recruit(p, d, false), "recall after one tree");
            }
        }
        test.assertTrue(cargo.countItem(Items.BIRCH_LOG) == 20, "find second and wide third tree " + cargo.countItem(Items.BIRCH_LOG));
        for (var pos : BlockPos.betweenClosed(root.west(2).north(2), root.east(14).south(2).above(5))) {
            test.assertTrue(level.isEmptyBlock(pos), "canopy cleared " + pos.subtract(root));
        }
        d.discard();
        test.succeed();
    }

    private static java.util.List<DroneEntity> helpers(GameTestHelper test, ServerPlayer owner, int count) {
        var group = new java.util.ArrayList<DroneEntity>();
        for (int i = 0; i < count; i++) {
            var d = member(test, owner);
            d.snapTo(owner.position().add(i * 2 - 2, 1, -3), 0, 0);
            d.power().inventory().setItem(2, LaserTests.module(Family.EXTRACTION, 5));
            d.power().inventory().setItem(3, LaserTests.module(Family.AGRICULTURAL, 5));
            group.add(d);
        }
        return group;
    }

    // Both candidates start closer than the equipped crew. Neither can join.
    private static java.util.List<DroneEntity> unsuitable(GameTestHelper test, ServerPlayer owner) {
        var empty = member(test, owner);
        empty.snapTo(owner.position().add(-5, 1, 3), 0, 0);
        var full = member(test, owner);
        full.snapTo(owner.position().add(5, 1, 3), 0, 0);
        var cargo = full.power().inventory();
        cargo.setItem(1, LaserTests.module(Family.EXTRACTION, 5));
        cargo.setItem(2, LaserTests.module(Family.AGRICULTURAL, 5));
        for (int slot = 3; slot < cargo.getContainerSize(); slot++) cargo.setItem(slot, new ItemStack(Items.DIRT, 64));
        return java.util.List.of(empty, full);
    }

    private static void stillFollowing(GameTestHelper test, java.util.List<DroneEntity> drones) {
        for (var drone : drones) {
            test.assertTrue(drone.following() && drone.order == null, "skip full and unequipped followers");
            drone.discard();
        }
    }

    private static void complete(GameTestHelper test, ServerPlayer owner, java.util.List<DroneEntity> group) {
        for (int t = 0; t < 1500 && group.stream().anyMatch(d -> d.order != null); t++) {
            for (var d : group) {
                if (d.order == null) continue;
                travel(d);
                pickup(d);
                if (d.order != null) d.order.tick(d, owner);
                if (d.emitter.green > 0) d.emitter.green--;
            }
        }
        test.assertTrue(group.stream().allMatch(d -> d.order == null), "finite team job " +
                group.stream().map(d -> d.position().subtract(owner.position()) + " " +
                        (d.order == null ? "done" : d.order.goal.subtract(owner.position()))).toList());
    }

    private static ItemEntity loose(DroneEntity drone, double x, double y, int count) {
        var item = new ItemEntity(drone.level(), drone.getX() + x, drone.getY() + y, drone.getZ(),
                new ItemStack(Items.CARROT, count), 0, 0, 0);
        drone.level().addFreshEntity(item);
        return item;
    }

    static void pickupRange(GameTestHelper test) {
        var owner = owner(test);
        var d = LaserTests.drone(test, owner);
        d.snapTo(owner.position().add(0, 3, 0), 0, 0);
        var cargo = d.power().inventory();
        var inside = loose(d, 1.48, 1.48, 3);
        var outside = loose(d, 1.7, 0, 1);
        var high = loose(d, 0, 1.55, 1);
        var delayed = loose(d, 0, 0, 2);
        delayed.setPickUpDelay(10);
        var reserved = loose(d, 0, 0, 2);
        reserved.setTarget(owner.getUUID());
        d.tick();
        test.assertTrue(!inside.isAlive() && outside.isAlive() && high.isAlive() && delayed.isAlive()
                && reserved.isAlive() && cargo.countItem(Items.CARROT) == 3, "idle player reach and item protections");
        for (int slot = 1; slot < cargo.getContainerSize(); slot++) cargo.setItem(slot, new ItemStack(Items.DIRT, 64));
        cargo.setItem(1, new ItemStack(Items.CARROT, 63));
        delayed.setNoPickUpDelay();
        d.tick();
        d.tick();
        test.assertTrue(delayed.isAlive() && delayed.getItem().getCount() == 1 && cargo.countItem(Items.CARROT) == 64,
                "one partial pickup without duplication");
        cargo.setItem(2, ItemStack.EMPTY);
        d.shutDown();
        d.tick();
        test.assertTrue(delayed.isAlive(), "unpowered drone leaves drop");
        test.assertTrue(d.setPowered(true), "power on");
        d.tick();
        test.assertTrue(!delayed.isAlive() && cargo.countItem(Items.CARROT) == 65, "resume after freeing space");
        outside.discard();
        high.discard();
        reserved.discard();
        d.discard();
        test.succeed();
    }

    static void flightFacing(GameTestHelper test) {
        var owner = owner(test);
        var d = LaserTests.drone(test, owner);
        d.snapTo(owner.position().add(0, 3, 0), 0, 0);
        for (int t = 0; t < 16; t++) {
            d.fly(net.minecraft.core.Direction.EAST, true);
            float before = d.getYRot();
            d.tick();
            test.assertTrue(net.minecraft.util.Mth.degreesDifferenceAbs(before, d.getYRot()) <= 12.01F, "smooth steering");
        }
        test.assertTrue(d.getLookAngle().x > 0.99, "eye follows eastward flight");
        d.discard();
        test.succeed();
    }

    static void reinforceFarm(GameTestHelper test) {
        farmCrew(test, 3, true);
    }

    static void blockedFarmer(GameTestHelper test) {
        var owner = owner(test);
        var level = owner.level();
        var pos = owner.blockPosition().south(10);
        var bed = Vec3.atBottomCenterOf(pos);
        var farmer = helpers(test, owner, 1).getFirst();
        var carrot = (CropBlock) Blocks.CARROTS;
        level.setBlockAndUpdate(pos.below(), Blocks.FARMLAND.defaultBlockState());
        level.setBlockAndUpdate(pos, carrot.getStateForAge(7));
        aim(owner, pos, SquadCommand.TAP).handle(owner);
        test.assertTrue(farmer.order != null, "accept the ripe bed");

        // A head-on neighbor and a second one above prevent both the
        // direct step and the ordinary climb. There is room on either side.
        var front = member(test, owner);
        var above = member(test, owner);
        farmer.snapTo(bed.add(4, 2, 0), 0, 90);
        front.snapTo(bed.add(3, 2, 0), 0, 0);
        above.snapTo(bed.add(4, 3, 0), 0, 0);
        var cargo = farmer.power().inventory();
        var area = new net.minecraft.world.phys.AABB(pos).inflate(2);
        for (int t = 0; t < 180 && farmer.order != null; t++) {
            travel(farmer);
            pickup(farmer);
            farmer.order.tick(farmer, owner);
            if (farmer.emitter.green > 0) farmer.emitter.green--;
            if (cargo.countItem(Items.CARROT) > 0 && level.getEntitiesOfClass(ItemEntity.class, area).isEmpty()) break;
        }
        int seeds = cargo.countItem(Items.CARROT);
        test.assertTrue(farmer.order != null && level.isEmptyBlock(pos) && seeds > 0
                && level.getEntitiesOfClass(ItemEntity.class, area).isEmpty(), "detour, harvest and collect");
        above.discard();

        // Hold the planting beam blocked beyond the old 40-tick cutoff.
        // Keep the planter at the firing position and the blocker over the bed.
        farmer.snapTo(bed.add(0, 2, 0), 0, 90);
        front.snapTo(bed.add(0, 0.1, 0), 0, 0);
        for (int t = 0; t < 55 && farmer.order != null; t++) {
            travel(farmer);
            farmer.order.tick(farmer, owner);
        }
        test.assertTrue(farmer.order != null && SquadOrder.claimed(level, pos)
                && level.isEmptyBlock(pos) && cargo.countItem(Items.CARROT) == seeds,
                "occlusion preserves the assignment and seed");
        // Raising the blocker opens an angled ray while the vertical ray stays blocked.
        front.snapTo(bed.add(0, 0.9, 0), 0, 0);
        run(test, farmer, owner);
        test.assertTrue(level.getBlockState(pos).is(Blocks.CARROTS) && !SquadCommand.mature(level.getBlockState(pos))
                && cargo.countItem(Items.CARROT) == seeds - 1 && !SquadOrder.claimed(level, pos),
                "replant from the side and pay once");
        front.discard();
        farmer.discard();
        level.removeBlock(pos, false);
        level.removeBlock(pos.below(), false);
        test.succeed();
    }

    static void fourFarmers(GameTestHelper test) {
        farmCrew(test, 4, true);
        farmCrew(test, 4, false);
    }

    private static void farmCrew(GameTestHelper test, int count, boolean meal) {
        var owner = owner(test);
        var level = owner.level();
        var extras = unsuitable(test, owner);
        var group = helpers(test, owner, count);
        var base = owner.blockPosition().south(9);
        var carrot = (CropBlock) Blocks.CARROTS;
        var beds = BlockPos.betweenClosed(base.west(3), base.east(3).south(2));
        for (var pos : beds) {
            level.setBlockAndUpdate(pos.below(), Blocks.FARMLAND.defaultBlockState());
            level.setBlockAndUpdate(pos, carrot.getStateForAge(7));
        }
        for (int i = 1; i <= count; i++) {
            String result = aim(owner, base, SquadCommand.TAP).handle(owner);
            test.assertTrue(group.stream().filter(d -> d.order != null && !d.following()).count() == i, "farm " + i + " " + result);
        }
        aim(owner, base, SquadCommand.TAP).handle(owner);
        stillFollowing(test, extras);
        // Require every farmer to wait for the other exposed beds before
        // using its first meal. A single dose cannot fully regrow a carrot.
        if (meal) for (var d : group) d.power().inventory().setItem(5, new ItemStack(Items.BONE_MEAL));
        boolean fertilized = false, overlap = false;
        for (int t = 0; t < 900 && !fertilized && group.stream().anyMatch(d -> d.order != null); t++) {
            for (var d : group) {
                if (d.order == null) continue;
                var before = d.position();
                travel(d);
                test.assertTrue(d.getY() < d.order.origin.getY() + 10, "farmers stay near their beds");
                if (!d.position().closerThan(before, 0.001)) test.assertTrue(d.getXRot() == 90F, "travel facing the soil");
                pickup(d);
                d.order.tick(d, owner);
                if (d.emitter.green > 0) d.emitter.green--;
                if (!overlap && d.power().inventory().countItem(Items.CARROT) > 0) {
                    for (var pos : beds) if (SquadCommand.mature(level.getBlockState(pos))) overlap = true;
                }
                if (meal && d.power().inventory().countItem(Items.BONE_MEAL) == 0) {
                    for (var pos : beds) test.assertTrue(level.getBlockState(pos).is(Blocks.CARROTS),
                            "cover entire patch before growth " + pos + " " + level.getBlockState(pos));
                    fertilized = true;
                }
            }
        }
        test.assertTrue(meal ? fertilized : group.stream().allMatch(d -> d.order == null),
                "crew completes planting with or without bone meal " + group.stream().map(d ->
                d.order == null ? "done" : d.order.work + " " + d.position().subtract(owner.position()) + " -> "
                        + d.order.goal.subtract(owner.position())).toList());
        test.assertTrue(overlap, "carrots collected while ripe beds remained");
        complete(test, owner, group);
        int cuts = 0;
        for (var d : group) {
            int wear = d.emitter.modules.getItem(Family.AGRICULTURAL.ordinal()).getDamageValue();
            test.assertTrue(wear > 0 && !d.following(), "each farmer harvested and idled");
            cuts += wear;
        }
        test.assertTrue(cuts == 21, "exactly one cut per ripe bed " + cuts);
        for (var pos : beds) {
            test.assertTrue(!SquadOrder.claimed(level, pos) && level.getBlockState(pos).is(Blocks.CARROTS)
                    && !SquadCommand.mature(level.getBlockState(pos)), "replanted " + pos);
            level.removeBlock(pos, false);
            level.removeBlock(pos.below(), false);
        }
        group.forEach(DroneEntity::discard);
        test.succeed();
    }

    static void reinforceLog(GameTestHelper test) {
        var owner = owner(test);
        var level = owner.level();
        var extras = unsuitable(test, owner);
        var group = helpers(test, owner, 3);
        var base = owner.blockPosition().south(10);
        for (int h = 0; h < 5; h++) level.setBlockAndUpdate(base.above(h), Blocks.OAK_LOG.defaultBlockState());
        for (var cell : BlockPos.betweenClosed(base.offset(-2,4,-2), base.offset(2,6,2))) {
            if (level.isEmptyBlock(cell)) level.setBlockAndUpdate(cell, Blocks.OAK_LEAVES.defaultBlockState());
        }
        for (int i = 1; i <= 3; i++) {
            String result = aim(owner, base.above(i == 3 ? 2 : 1), SquadCommand.TAP).handle(owner);
            test.assertTrue(group.stream().filter(d -> d.order != null && !d.following()).count() == i, "log " + i + " " + result);
        }
        aim(owner, base.above(), SquadCommand.TAP).handle(owner);
        stillFollowing(test, extras);
        complete(test, owner, group);
        for (var d : group) {
            test.assertTrue(!d.following() && d.emitter.modules.getItem(Family.EXTRACTION.ordinal()).getDamageValue()
                    + d.emitter.modules.getItem(Family.AGRICULTURAL.ordinal()).getDamageValue() > 0, "each logger cut and idled");
        }
        test.assertTrue(group.stream().mapToInt(d -> d.power().inventory().countItem(Items.OAK_LOG)).sum() == 5,
                "recover all five logs " + group.stream().map(d -> d.power().inventory().countItem(Items.OAK_LOG)).toList());
        for (var cell : BlockPos.betweenClosed(base.offset(-2,0,-2), base.offset(2,6,2))) {
            test.assertTrue(level.isEmptyBlock(cell) && !SquadOrder.claimed(level, cell), "trim and release " + cell.subtract(base));
        }
        group.forEach(DroneEntity::discard);
        test.succeed();
    }

    static void reinforceWall(GameTestHelper test) {
        var owner = owner(test);
        var level = owner.level();
        var extras = unsuitable(test, owner);
        var group = helpers(test, owner, 5);
        var base = owner.blockPosition().south(13);
        var wall = BlockPos.betweenClosed(base.west(), base.east().above(3));
        for (var pos : BlockPos.betweenClosed(base.offset(-3,-1,-3), base.offset(3,-1,3))) {
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        for (var pos : wall) level.setBlockAndUpdate(pos, Blocks.COBBLESTONE.defaultBlockState());
        var bar = new ActionBar();
        owner.getInventory().setSelectedSlot(bar.bind(owner, SquadAction.RCLW));
        for (int count = 3; count <= 5; count++) {
            if (count == 5) {
                for (int t = 0; t < 120 && !level.isEmptyBlock(base.above(3)); t++) {
                    for (var drone : group) {
                        if (drone.order == null) continue;
                        travel(drone);
                        drone.order.tick(drone, owner);
                        if (drone.emitter.green > 0) drone.emitter.green--;
                    }
                }
                test.assertTrue(level.isEmptyBlock(base.above(3)), "join after the first cuts");
            }
            var input = new ActionBar.Input("RCLW", aim(owner, base.above(), ActionBar.USE));
            String result = bar.handle(owner, input);
            test.assertTrue(bar.handle(owner, input).isEmpty(), "discard duplicate sequence");
            test.assertTrue(group.stream().filter(d -> d.order != null).count() == count, "wall " + count + " " + result);
        }
        bar.handle(owner, new ActionBar.Input("RCLW", aim(owner, base.above(), ActionBar.USE)));
        stillFollowing(test, extras);
        complete(test, owner, group);
        test.assertTrue(group.stream().allMatch(d -> d.following()
                && d.emitter.modules.getItem(Family.EXTRACTION.ordinal()).getDamageValue() > 0), "all cutters participated "
                + group.stream().map(d -> d.emitter.modules.getItem(0).getDamageValue() + " at " + d.position().subtract(owner.position())).toList()
                + " left " + java.util.stream.StreamSupport.stream(wall.spliterator(), false).filter(pos -> !level.isEmptyBlock(pos)).count());
        test.assertTrue(group.stream().mapToInt(d -> d.power().inventory().countItem(Items.COBBLESTONE)).sum() == 12, "12 drops");
        group.forEach(DroneEntity::discard);
        test.succeed();
    }

    static void field(GameTestHelper test) {
        var p = owner(test);
        var d = member(test, p);
        var level = p.level();
        var pos = p.blockPosition().south(8);
        var cargo = d.power().inventory();
        cargo.setItem(2, LaserTests.module(Family.AGRICULTURAL, 3));
        cargo.setItem(3, new ItemStack(Items.BONE_MEAL, 6));
        var carrot = (CropBlock) Blocks.CARROTS;
        for (int i = 0; i < 30; i++) {
            level.setBlockAndUpdate(pos.east(i % 6).south(i / 6).below(), Blocks.FARMLAND.defaultBlockState());
            level.setBlockAndUpdate(pos.east(i % 6).south(i / 6), carrot.getStateForAge(carrot.getMaxAge()));
        }
        aim(p, pos, 1).handle(p);
        boolean cleared = false, fed = false;
        for (int t = 0; t < 2600 && d.order != null; t++) {
            travel(d);
            pickup(d);
            d.order.tick(d, p);
            if (d.emitter.green > 0) d.emitter.green--;
            if (!fed && cargo.countItem(Items.BONE_MEAL) < 6) {
                for (int i = 0; i < 30; i++) {
                    test.assertTrue(level.getBlockState(pos.east(i % 6).south(i / 6)).is(Blocks.CARROTS),
                            "every bed covered before first bone meal");
                }
                fed = true;
            }
            if (!cleared && level.isEmptyBlock(pos.east(5).south(4))) {
                test.assertTrue(level.isEmptyBlock(pos) && cargo.countItem(Items.CARROT) == 0, "cut entire field before pickup");
                cleared = true;
            }
        }
        test.assertTrue(cleared && fed && d.order == null && cargo.countItem(Items.CARROT) >= 30
                && cargo.countItem(Items.BONE_MEAL) == 0 && d.emitter.modules.getItem(1).getDamageValue() > 30,
                "regrown carrots cut again, then IDLE");
        for (int i = 0; i < 30; i++) {
            test.assertTrue(level.getBlockState(pos.east(i % 6).south(i / 6)).is(Blocks.CARROTS)
                    && !SquadCommand.mature(level.getBlockState(pos.east(i % 6).south(i / 6))), "replanted");
            level.removeBlock(pos.east(i % 6).south(i / 6), false);
            level.removeBlock(pos.east(i % 6).south(i / 6).below(), false);
        }
        d.discard();
        test.succeed();
    }

    static void capacity(GameTestHelper test) {
        var p = owner(test);
        var d = member(test, p);
        var level = p.level();
        var pos = p.blockPosition().south(7);
        var cargo = d.power().inventory();
        d.emitter.modules.setItem(Family.AGRICULTURAL.ordinal(), LaserTests.module(Family.AGRICULTURAL, 3));
        for (int i = 1; i < cargo.getContainerSize() - 1; i++) cargo.setItem(i, new ItemStack(Items.DIRT, 64));
        var carrot = (CropBlock) Blocks.CARROTS;
        for (int i = 0; i < 3; i++) {
            level.setBlockAndUpdate(pos.east(i).below(), Blocks.FARMLAND.defaultBlockState());
            level.setBlockAndUpdate(pos.east(i), carrot.getStateForAge(carrot.getMaxAge()));
        }
        aim(p, pos, 1).handle(p);
        run(test, d, p);
        test.assertTrue(!d.following() && cargo.countItem(Items.CARROT) > 0
                && SquadCommand.mature(level.getBlockState(pos.east())), "last slot taken, leave remaining plants and idle");
        for (int i = 0; i < 3; i++) {
            level.removeBlock(pos.east(i), false);
            level.removeBlock(pos.east(i).below(), false);
        }
        d.discard();
        test.succeed();
    }

    static void plant(GameTestHelper test) {
        var p = owner(test);
        var d = member(test, p);
        var level = p.level();
        var pos = p.blockPosition().south(9).below();
        for (int i = -1; i <= 2; i++) level.setBlockAndUpdate(pos.east(i * 6), Blocks.DIRT.defaultBlockState());
        var cargo = d.power().inventory();
        cargo.setItem(1, new ItemStack(Items.OAK_SAPLING, 4));
        var bar = new ActionBar();
        bar.bind(p, SquadAction.PLNT);
        for (int mode : new int[]{SquadCommand.TAP, SquadCommand.HOLD}) {
            var target = mode == SquadCommand.TAP ? pos.east(12) : pos;
            p.tickCount += 5;
            var input = new ActionBar.Input("PLNT", aim(p, target, ActionBar.USE));
            var pick = input.target();
            String result = bar.handle(p, new ActionBar.Input("PLNT",
                    new SquadCommand(pick.sequence(), mode, pick.pos(), 0, pick.direction())));
            test.assertTrue(d.order != null, "accepted PLNT " + result);
            run(test, d, p);
            test.assertTrue(cargo.countItem(Items.OAK_SAPLING) == (mode == SquadCommand.TAP ? 3 : 0)
                    && d.following(), "exact sapling payment " + mode + " left=" + cargo.countItem(Items.OAK_SAPLING));
        }
        for (int i = -1; i <= 2; i++) {
            var soil = pos.east(i * 6);
            test.assertTrue(level.getBlockState(soil.above()).is(Blocks.OAK_SAPLING), "live sapling");
            level.removeBlock(soil.above(), false);
            level.removeBlock(soil, false);
        }
        d.discard();
        test.succeed();
    }

    static void carrots(GameTestHelper test) {
        var p = owner(test);
        var d = member(test, p);
        var level = p.level();
        var pos = p.blockPosition().south(7);
        var crop = (CropBlock) Blocks.CARROTS;
        for (int x = -3; x <= 3; x++) level.setBlockAndUpdate(pos.east(x).below(), Blocks.FARMLAND.defaultBlockState());
        level.setBlockAndUpdate(pos, crop.getStateForAge(crop.getMaxAge()));
        var cargo = d.power().inventory();
        cargo.setItem(3, LaserTests.module(Family.AGRICULTURAL, 3));
        aim(p, pos, 1).handle(p);
        for (int t = 0; t < 100 && !level.isEmptyBlock(pos) && d.order != null; t++) {
            travel(d);
            d.order.tick(d, p);
        }
        var drops = level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(1));
        int count = 0;
        for (var item : drops) {
            count += item.getItem().getCount();
            item.setPos(Vec3.atBottomCenterOf(pos.east(count % 2 == 0 ? 2 : -2)));
        }
        test.assertTrue(count > 1 && cargo.countItem(Items.CARROT) == 0, "live scattered carrots");
        var stray = new ItemEntity(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, new ItemStack(Items.CARROT));
        stray.setTarget(p.getUUID());
        level.addFreshEntity(stray);
        run(test, d, p);
        test.assertTrue(stray.isAlive() && drops.stream().noneMatch(ItemEntity::isAlive)
                && cargo.countItem(Items.CARROT) == count - 1 && level.getBlockState(pos) == crop.getStateForAge(0),
                "recover bounced drops, respect a player reservation and spend one replant");
        stray.discard();
        d.discard();
        level.removeBlock(pos, false);
        for (int x = -3; x <= 3; x++) level.removeBlock(pos.east(x).below(), false);
        test.succeed();
    }

    private static DroneEntity shooter(GameTestHelper test, ServerPlayer p, double x) {
        var d = member(test, p);
        d.snapTo(p.position().add(x, 1.05, -2.5), 0, 0);
        d.emitter.modules.setItem(2, LaserTests.module(Family.COMBAT, 3));
        return d;
    }

    static void cannon(GameTestHelper test) {
        var p = owner(test, new BlockPos(16, 80, 16));
        var level = p.level();
        var a = shooter(test, p, -1.5);
        var b = shooter(test, p, 1.5);
        var pos = p.blockPosition().south(14).above();
        level.setBlockAndUpdate(pos, Blocks.GLASS.defaultBlockState());
        var bar = new ActionBar();
        bar.bind(p, SquadAction.CAN);
        for (int t = 0; t < 112; t++) {
            if (t == 0 || t == 8) bar.handle(p, new ActionBar.Input("CAN", aim(p, pos, ActionBar.USE)));
            else p.tickCount++;
            if (t == 99) {
                test.assertTrue(a.emitter.aim > 0 && b.emitter.aim > 0, "two concurrent charges");
                level.removeBlock(pos, false);
                p.setYRot(90);
            }
            for (var d : new DroneEntity[]{a, b}) {
                if (d.order != null) d.order.tick(d, p);
                if (d.emitter.aim > 0) d.emitter.advance(d, p);
            }
        }
        for (var d : new DroneEntity[]{a, b}) {
            test.assertTrue(d.emitter.last == LaserEmitter.Result.FIRED && d.getHealth() == 8 && d.emitter.orange == 1200
                    && Math.abs(d.getYRot()) < 20, "Cannon retains its original shot after target loss");
            d.discard();
        }
        test.succeed();
    }

    private static void rapidTick(DroneEntity d, ServerPlayer p) {
        if (d.order != null) d.order.tick(d, p);
        if (d.emitter.orange > 0) d.emitter.orange--;
        if (d.emitter.aim > 0) d.emitter.advance(d, p);
        if (d.order != null && d.order.action.finishedShot(d)) d.cancelOrder();
    }

    static void held(GameTestHelper test) {
        var p = owner(test, TestArena.center(test, 80).north(15));
        var level = p.level();
        var left = p.blockPosition().south(16).above().west(5);
        var right = left.east(10);
        level.setBlockAndUpdate(left, Blocks.OBSIDIAN.defaultBlockState());
        level.setBlockAndUpdate(right, Blocks.OBSIDIAN.defaultBlockState());
        var bar = new ActionBar();
        for (var mode : new SquadAction[]{SquadAction.STD, SquadAction.CLU, SquadAction.CAN}) {
            var a = shooter(test, p, -1.5);
            var b = shooter(test, p, 1.5);
            p.getInventory().setSelectedSlot(bar.bind(p, mode));
            for (int t = 0; t < 120; t++) {
                int end = mode == SquadAction.CAN ? 8 : 30;
                if (t <= end) {
                    int phase = t == 0 ? ActionBar.USE : t == end ? ActionBar.END : ActionBar.REPEAT;
                    bar.handle(p, new ActionBar.Input(mode.name(), aim(p, t < 5 ? left : right, phase)));
                } else p.tickCount++;
                rapidTick(a, p);
                rapidTick(b, p);
                if (t == 6) test.assertTrue(a.emitter.aim > 0 && b.emitter.aim > 0, "overlapping " + mode);
            }
            test.assertTrue(a.emitter.last == LaserEmitter.Result.FIRED && b.emitter.last == LaserEmitter.Result.FIRED
                    && a.order == null && b.order == null, "held shots finish " + mode);
            if (mode == SquadAction.CAN) test.assertTrue(a.getYRot() > 0 && b.getYRot() < 0,
                    "each cannon locked at charge start");
            a.discard();
            b.discard();
        }
        level.removeBlock(left, false);
        level.removeBlock(right, false);
        test.succeed();
    }

    static void volley(GameTestHelper test) {
        var p = owner(test);
        var bar = new ActionBar();
        bar.bind(p, SquadAction.RAP);
        var pos = p.blockPosition().south(16).above();
        p.level().setBlockAndUpdate(pos, Blocks.OBSIDIAN.defaultBlockState());
        var members = new DroneEntity[10];
        int[] paid = new int[members.length];
        for (int i = 0; i < members.length; i++) {
            var d = shooter(test, p, (1 + i / 2) * (i % 2 == 0 ? 1.5 : -1.5));
            members[i] = d;
            paid[i] = DroneModule.remaining(d.emitter.combat());
        }
        for (int t = 0; t < 15; t++) {
            var target = aim(p, pos, t == 0 ? ActionBar.USE : ActionBar.REPEAT);
            bar.handle(p, new ActionBar.Input("RAP", target));
            for (var d : members) rapidTick(d, p);
        }
        // Switch slots with unpaid aims in flight. No further shot may fire.
        p.getInventory().setSelectedSlot(1);
        for (int t = 0; t < 6; t++) for (var d : members) rapidTick(d, p);
        int total = 0;
        for (int i = 0; i < members.length; i++) {
            var d = members[i];
            var module = d.emitter.combat();
            int spent = paid[i] - DroneModule.remaining(module);
            int cost = LaserEmitter.Mode.RAPID.cost(module);
            test.assertTrue((spent == 2 * cost || spent == 3 * cost) && d.order == null, "fair turns and slot cancellation");
            total += spent / cost;
            d.discard();
        }
        test.assertTrue(total == 21, "tap plus ten ticks with two turns each " + total);
        p.level().removeBlock(pos, false);
        test.succeed();
    }

    static void rapid(GameTestHelper test) {
        var p = owner(test);
        var level = p.level();
        var members = new DroneEntity[]{shooter(test, p, -1.5), shooter(test, p, 1.5), shooter(test, p, 3.5)};
        var pos = p.blockPosition().south(15).above();
        var left = pos.west(4);
        var right = pos.east(4);
        level.setBlockAndUpdate(left, Blocks.OBSIDIAN.defaultBlockState());
        level.setBlockAndUpdate(right, Blocks.OBSIDIAN.defaultBlockState());
        var bar = new ActionBar();
        bar.bind(p, SquadAction.RAP);
        int[] shots = new int[3];
        for (int t = 0; t < 30; t++) {
            int phase = t == 0 ? ActionBar.USE : t == 23 ? ActionBar.END : ActionBar.REPEAT;
            var input = new ActionBar.Input("RAP", aim(p, t < 2 ? left : right, phase));
            bar.handle(p, input);
            test.assertTrue(bar.handle(p, input).isEmpty(), "ignore replay");
            for (int i = 0; i < members.length; i++) {
                var d = members[i];
                rapidTick(d, p);
                if (d.emitter.orange == 5) {
                    test.assertTrue(t < 23 && t == 4 + i + 5 * shots[i], "round robin cadence " + t + " / " + i);
                    if (i == 0) test.assertTrue(d.getYRot() < 0, "follow new aim before first shot");
                    shots[i]++;
                }
            }
        }
        for (int i = 0; i < members.length; i++) {
            var d = members[i];
            test.assertTrue(shots[i] == 4 && d.order == null && d.emitter.aim == 0, "four paid turns " + i + " / " + shots[i]);
            d.discard();
        }
        level.removeBlock(left, false);
        level.removeBlock(right, false);
        test.succeed();
    }

    static void priority(GameTestHelper test) {
        var p = owner(test);
        var squad = FollowSquads.get(p.level());
        var members = new java.util.ArrayList<DroneEntity>();
        for (int n = 0; n < 9; n++) {
            var drone = member(test, p);
            drone.snapTo(p.position().add((n % 3 - 1) * 1.75, 1.05, -(n / 3 + 1) * 2.5), 0, 0);
            members.add(drone);
        }
        var shooter = members.get(8);
        var builder = members.get(7);
        shooter.emitter.modules.setItem(2, LaserTests.module(Family.COMBAT, 3));
        builder.power().inventory().setItem(3, new ItemStack(Items.STONE, 12));
        var bar = ActionBar.session(p);
        int shot = bar.bind(p, SquadAction.STD);
        int wall = bar.bind(p, SquadAction.WALL);
        p.getInventory().setSelectedSlot(shot);
        var slot = squad.observe(shooter, p);
        test.assertTrue(slot.index < 3 && Math.abs(slot.goal.x - p.getX()) >= 1, "clear front firing lane");
        p.getInventory().setSelectedSlot(wall);
        test.assertTrue(squad.observe(builder, p).index < 3 && slot.index >= 3, "builder replaces shooter");
        p.getInventory().setSelectedSlot(8);
        test.assertTrue(squad.observe(shooter, p).index == 8, "recruitment order restored");
        members.forEach(DroneEntity::discard);
        test.succeed();
    }

    static void reform(GameTestHelper test) {
        var p = owner(test);
        var center = p.position();
        var guards = new java.util.ArrayList<DroneEntity>();
        for (int n = 0; n < 17; n++) {
            var d = member(test, p);
            d.snapTo(center.add((n % 5 - 2) * 1.75, 1.05, -(n / 5 + 1) * 2.5), 0, 0);
            guards.add(d);
        }
        var squad = FollowSquads.get(p.level());
        for (int pass = 0; pass < 6; pass++) {
            p.setYRot(78 * pass);
            String result = DefenseShell.toggle(p, squad.available(p));
            for (int t = 0; t < 85; t++) {
                DefenseShell.tick(p);
                for (var d : guards) {
                    travel(d);
                    if (d.order != null) d.order.tick(d, p);
                }
            }
            var stuck = guards.stream().filter(d -> d.order == null || !d.position().closerThan(d.order.goal, 0.001))
                    .map(d -> d.position().subtract(p.position()) + " to " +
                            (d.order == null ? "idle" : d.order.goal.subtract(p.position()))).toList();
            test.assertTrue(stuck.isEmpty(), "reform " + pass + " " + result + " " + stuck);
            DefenseShell.release(p);
            for (int t = 0; t < 3 + pass * 3; t++) {
                for (var d : guards) {
                    if (d.exitTicks > 0) travel(d);
                    else {
                        var slot = squad.observe(d, p);
                        d.move(net.minecraft.world.entity.MoverType.SELF, slot.flight.step(d, p.level(), slot, p));
                    }
                }
            }
            p.setPos(p.position().add(0.35, 0, 0.25));
        }
        guards.forEach(DroneEntity::discard);
        test.succeed();
    }

    static void obstacles(GameTestHelper test) {
        var p = owner(test);
        var level = p.level();
        var center = p.position();
        var roof = p.blockPosition().above(3);
        for (int layout = 0; layout < 3; layout++) {
            var blocks = new java.util.ArrayList<BlockPos>();
            for (int x = -3; x <= 3; x++) blocks.add(roof.offset(x, 0, -3));
            if (layout > 0) {
                blocks.add(roof.north());
                blocks.add(roof.east());
                blocks.add(roof.north(4).below());
            }
            if (layout == 2) {
                blocks.add(roof);
                blocks.add(roof.south());
                blocks.add(roof.west());
            }
            for (var b : blocks) level.setBlockAndUpdate(b, Blocks.STONE.defaultBlockState());
            var guards = new java.util.ArrayList<DroneEntity>();
            for (int i = 0; i < 17; i++) {
                var d = member(test, p);
                d.snapTo(center.add((i % 5 - 2) * 1.75, 1.05, -(i / 5 + 1) * 2.5), 0, 0);
                guards.add(d);
            }
            p.setYRot(layout * 91);
            DefenseShell.toggle(p, FollowSquads.get(level).available(p));
            for (int tick = 0; tick < 155; tick++) {
                DefenseShell.tick(p);
                for (var d : guards) {
                    var before = d.position();
                    travel(d);
                    test.assertTrue(before.distanceTo(d.position()) <= 1.051
                            && level.noBlockCollision(d, d.getBoundingBox().deflate(1E-6)), "continuous clear flight");
                    if (d.order != null) d.order.tick(d, p);
                }
            }
            var stuck = guards.stream().filter(d -> d.order == null || !d.position().closerThan(d.order.goal, 0.001))
                    .map(d -> d.position().subtract(center) + " -> " +
                            (d.order == null ? "idle" : d.order.goal.subtract(center))).toList();
            test.assertTrue(stuck.isEmpty(), "obstacles " + layout + " " + stuck);
            DefenseShell.release(p);
            guards.forEach(DroneEntity::discard);
            for (var b : blocks) level.removeBlock(b, false);
        }
        test.succeed();
    }

    static void box(GameTestHelper test) {
        for (float yaw : new float[]{0, 37, 120, -140, 1}) box(test, yaw);
        test.succeed();
    }

    private static void box(GameTestHelper test, float yaw) {
        var p = owner(test);
        p.setYRot(yaw);
        var forward = Vec3.directionFromRotation(0, yaw);
        var guards = new java.util.ArrayList<DroneEntity>();
        for (int n = 0; n < 17; n++) {
            var d = member(test, p);
            double side = (n % 5 - 2) * 1.75;
            d.snapTo(p.position().add(forward.scale(-(n / 5 + 1) * 2.5))
                    .add(side * forward.z, 1.05, -side * forward.x), 0, 0);
            if (yaw == 1) {
                // Incoming drones crossing diagonally after an action change.
                d.snapTo(p.position().add((n % 5 - 2) * 1.2 + (n / 5 % 2) * 0.6, 1.1 + (n % 3) * 0.38,
                        -(n / 5 + 1) * 1.7 - 1), 0, 0);
            }
            guards.add(d);
        }
        var center = p.position();
        var result = DefenseShell.toggle(p, FollowSquads.get(p.level()).available(p));
        test.assertTrue(guards.stream().allMatch(d -> d.order != null), "start box " + yaw + " " + result);
        test.assertTrue(guards.stream().noneMatch(d -> d.position().closerThan(d.order.goal, 0.001)),
                "guards start in formation and fly to their cells");
        p.setPos(center.add(0.4, 0, 0));
        DefenseShell.tick(p);
        test.assertTrue(p.position().equals(center), "fixed center");
        for (int t = 0; t < 50; t++) {
            DefenseShell.tick(p);
            for (var d : guards) {
                travel(d);
                if (d.order != null) d.order.tick(d, p);
            }
        }
        var cells = new java.util.HashSet<Vec3>();
        for (var d : guards) {
            test.assertTrue(d.order != null && cells.add(d.order.goal), "unique guard slot " + yaw + " " + result + " " + d.position().subtract(center));
            test.assertTrue(d.position().closerThan(d.order.goal, 0.001), "guard at " + yaw + " "
                    + d.position().subtract(center) + " -> " + d.order.goal.subtract(center));
        }
        if (yaw == 0) {
            var face = guards.stream().filter(d -> d.order.goal.equals(center.add(0, 1, 1))).findFirst().orElseThrow();
            var neighbor = guards.stream().filter(d -> d.order.goal.equals(center.add(1, 1, 1))).findFirst().orElseThrow();
            face.push(neighbor);
            test.assertTrue(face.getDeltaMovement().lengthSqr() == 0 && neighbor.getDeltaMovement().lengthSqr() == 0,
                    "flush guards resist mutual crowd pushes");
        }
        test.assertTrue(!DefenseShell.click(owner(test), guards.getFirst()), "only owner can release");
        test.assertTrue(DefenseShell.click(p, guards.getFirst()) && !DefenseShell.active(p)
                && guards.stream().allMatch(d -> d.order == null && d.following()), "release back to formation");
        if (yaw == 0) {
            for (int t = 0; t < 6; t++) for (var d : guards) travel(d);
            test.assertTrue(guards.stream().noneMatch(d -> d.getBoundingBox().intersects(
                    p.getBoundingBox().expandTowards(0, 0, 1.5))), "front opens for walking " + guards.stream().map(d -> d.position().subtract(center)).toList());
        }
        if (yaw == 37) {
            var squad = FollowSquads.get(p.level());
            DefenseShell.toggle(p, squad.available(p));
            test.assertTrue(squad.toggle(p) == -17 && !DefenseShell.active(p)
                    && guards.stream().anyMatch(d -> d.exitTicks == 9), "dismissal opens the front too");
        }
        guards.forEach(DroneEntity::discard);
    }

    static void wallFaces(GameTestHelper test) {
        var p = owner(test);
        var level = p.level();
        var base = p.blockPosition().south(7);
        var history = WallHistory.get(level);
        for (var pos : BlockPos.betweenClosed(base.west().below(), base.east().above(2))) {
            level.setBlockAndUpdate(pos, Blocks.COBBLESTONE.defaultBlockState());
            if (pos.getY() < base.getY()) level.setBlockAndUpdate(pos.south(), Blocks.STONE.defaultBlockState());
        }
        var start = p.position();
        for (var eye : java.util.List.of(start, start.add(0, 5, 6), start.add(5, 0, 6), start.add(-5, 0, 6))) {
            p.setPos(eye);
            for (var pos : BlockPos.betweenClosed(base.west(), base.east().above(2))) {
                var point = Vec3.atCenterOf(pos);
                if (eye.y > start.y) point = point.add(0, 0.499, 0);
                else if (eye.x != start.x) point = point.add(Math.signum(eye.x - start.x) * 0.499, 0, 0);
                var ray = new LaserRay(p.getEyePosition(), point);
                var hit = (net.minecraft.world.phys.BlockHitResult) ray.trace(level, p);
                test.assertTrue(history.identify(p, hit).size() == 9, "unrecorded " + hit.getDirection() + " " + hit.getBlockPos());
            }
        }
        test.succeed();
    }

    static void obscuredPickup(GameTestHelper test) {
        var owner = owner(test);
        var level = owner.level();
        var drone = member(test, owner);
        var start = owner.blockPosition().south(3);
        drone.snapTo(Vec3.atBottomCenterOf(start), 0, 0);
        var landing = start.south(8);
        var point = Vec3.atBottomCenterOf(landing);
        var item = new ItemEntity(level, point.x, point.y, point.z, new ItemStack(Items.COBBLESTONE));
        level.addFreshEntity(item);
        var drops = new DropSweep();
        var crew = java.util.List.of(drops);
        drops.record(new net.neoforged.neoforge.event.level.BlockDropsEvent(level, landing.above(9),
                Blocks.COBBLESTONE.defaultBlockState(), null, java.util.List.of(item), drone, ItemStack.EMPTY));
        SquadOrder.temporary(drone, new Maneuver(SquadAction.RCLW, drone.position()), drone.position());
        drops.collect(drone.order, drone, owner, crew, source -> true);
        var seen = drone.order.goal;
        test.assertTrue(seen.closerThan(point, 0.5), "approach the fallen item");
        var obstruction = start.south(4);
        level.setBlockAndUpdate(obstruction, Blocks.STONE.defaultBlockState());
        item.setPos(point.add(0, 0, 2));
        drops.collect(drone.order, drone, owner, crew, source -> true);
        test.assertTrue(seen.equals(drone.order.goal), "hold the last sighting through occlusion");
        level.removeBlock(obstruction, false);
        drops.collect(drone.order, drone, owner, crew, source -> true);
        test.assertTrue(drone.order.goal.closerThan(item.position(), 0.5), "reacquire the moved stack");
        var helper = member(test, owner);
        var pickup = new DropSweep(drops);
        crew = java.util.List.of(drops, pickup);
        helper.snapTo(point.add(0, 0, -5), 0, 0);
        SquadOrder.temporary(helper, new Maneuver(SquadAction.RCLW, helper.position()), helper.position());
        pickup.collect(helper.order, helper, owner, crew, source -> true);
        test.assertTrue(drops.pursuing() && !pickup.pursuing(), "keep similar approaches stable");
        helper.snapTo(point.add(0, 0, -1), 0, 0);
        pickup.collect(helper.order, helper, owner, crew, source -> true);
        drops.collect(drone.order, drone, owner, crew, source -> true);
        test.assertTrue(!drops.pursuing() && pickup.pursuing() && helper.order.goal.closerThan(item.position(), 0.5)
                && item.isAlive(), "nearby helper takes the sole claim without remote pickup");
        item.setDefaultPickUpDelay();
        for (int t = 0; t < 8; t++) {
            item.setPos(helper.position().add(t % 2 == 0 ? 0.55 : -0.55, 0.5, 0));
            pickup.collect(helper.order, helper, owner, crew, source -> true);
            test.assertTrue(pickup.pursuing() && helper.order.goal.equals(helper.position()) && item.isAlive(),
                    "hold still while a delayed drop bounces within pickup reach");
        }
        item.setNoPickUpDelay();
        pickup.collect(helper.order, helper, owner, crew, source -> true);
        test.assertTrue(!item.isAlive() && drops.empty() && helper.power().inventory().countItem(Items.COBBLESTONE) == 1,
                "collect once the pickup delay expires");
        helper.cancelOrder();
        helper.discard();
        drone.cancelOrder();
        drone.discard();
        test.succeed();
    }

    static void cleanupCrew(GameTestHelper test) {
        var owner = owner(test);
        var level = owner.level();
        var base = owner.blockPosition().south(14);
        var crew = helpers(test, owner, 5);
        var diamond = crew.get(2);
        for (var drone : crew) {
            if (drone != diamond) drone.power().inventory().setItem(2, LaserTests.module(Family.EXTRACTION, 3));
        }
        TestArena.requireSpace(test, base, 11, 8);
        var floor = BlockPos.betweenClosed(base.offset(-10,-1,-7), base.offset(10,-1,7));
        for (var p : floor) level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
        var wall = BlockPos.betweenClosed(base.west(2), base.east(2).above(3));
        var stroke = java.util.UUID.randomUUID();
        for (var p : wall) {
            var block = p.getY() < base.getY() + 2 || p.getX() == base.getX() ? Blocks.OBSIDIAN : Blocks.COBBLESTONE;
            level.setBlockAndUpdate(p, block.defaultBlockState());
            WallHistory.get(level).placed(owner, stroke, p, block.defaultBlockState());
        }
        var bar = new ActionBar();
        owner.getInventory().setSelectedSlot(bar.bind(owner, SquadAction.RCLW));
        bar.handle(owner, new ActionBar.Input("RCLW", aim(owner, base.above(), ActionBar.USE)));
        var area = new net.minecraft.world.phys.AABB(base).inflate(11, 8, 8);
        int parallel = 0, early = 0;
        for (int t = 0; t < 900 && crew.stream().anyMatch(d -> d.order != null); t++) {
            for (var d : crew) {
                if (d.order == null) continue;
                travel(d);
                DronePickup.scan(d, level);
                d.order.tick(d, owner);
                if (d.emitter.green > 0) d.emitter.green--;
            }
            tickDrops(level, area);
            int hard = 0;
            for (var p : wall) if (level.getBlockState(p).is(Blocks.OBSIDIAN)) hard++;
            // At least one unassigned cut is still pending. Only diamond can take it.
            if (hard < 2) continue;
            int chasing = 0, carrying = 0;
            for (var d : crew) {
                test.assertTrue(d.order != null, "stay with the crew until cleanup");
                if (d == diamond || d.emitter.modules.getItem(0).getDamageValue() == 0) continue;
                if (d.order.action.recycling.pursuing(d)) chasing++;
                var cargo = d.power().inventory();
                if (cargo.countItem(Items.COBBLESTONE) + cargo.countItem(Items.OBSIDIAN) > 0) carrying++;
            }
            parallel = Math.max(parallel, chasing);
            early = Math.max(early, carrying);
        }
        test.assertTrue(parallel >= 2 && early >= 2, "finished cutters help with pending obsidian: "
                + parallel + " pursuing, " + early + " carrying");
        test.assertTrue(crew.stream().allMatch(d -> d.order == null && d.following())
                && crew.stream().mapToInt(d -> d.power().inventory().countItem(Items.COBBLESTONE)).sum() == 8
                && crew.stream().mapToInt(d -> d.power().inventory().countItem(Items.OBSIDIAN)).sum() == 12
                && level.getEntitiesOfClass(ItemEntity.class, area).isEmpty(), "recover the complete mixed wall");
        for (var p : wall) test.assertTrue(level.isEmptyBlock(p) && !SquadOrder.claimed(level, p), "released");
        crew.forEach(DroneEntity::discard);
        for (var p : floor) level.removeBlock(p, false);
        test.succeed();
    }

    static void wideRecycle(GameTestHelper test) {
        var owner = owner(test, TestArena.center(test, 80).north(15));
        var level = owner.level();
        var base = owner.blockPosition().south(15);
        TestArena.requireSpace(test, base, 22, 17);
        var crew = helpers(test, owner, 16);
        for (int i = 0; i < crew.size(); i++) {
            crew.get(i).snapTo(owner.position().add(2 * (i % 8) - 7, 1, -3 - 2 * (i / 8)), 0, 0);
        }
        // Drops ejected from an upper row can travel beyond the wall
        // before landing. Keep them on the platform and inside tickDrops.
        var floor = BlockPos.betweenClosed(base.offset(-21,-1,-9), base.offset(21,-1,9));
        for (var p : floor) level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
        var wall = BlockPos.betweenClosed(base.west(12), base.east(11).above(7));
        var stroke = java.util.UUID.randomUUID();
        for (var p : wall) {
            var state = Blocks.COBBLESTONE.defaultBlockState();
            level.setBlockAndUpdate(p, state);
            WallHistory.get(level).placed(owner, stroke, p, state);
        }
        var bar = new ActionBar();
        owner.getInventory().setSelectedSlot(bar.bind(owner, SquadAction.RCLW));
        for (int i = 0; i < 9; i++) {
            var click = new ActionBar.Input("RCLW", aim(owner, base.above(3), ActionBar.USE));
            bar.handle(owner, click);
        }
        test.assertTrue(crew.stream().allMatch(d -> d.order != null), "full 16-drone crew");
        var area = new net.minecraft.world.phys.AABB(base).inflate(22, 17, 17);
        int lastCut = 0, cuts = 0, longest = 0, flips = 0;
        var motion = new Vec3[16];
        int[] reversals = new int[16];
        for (int t = 0; t < 1200 && crew.stream().anyMatch(d -> d.order != null); t++) {
            for (int i = 0; i < crew.size(); i++) {
                var d = crew.get(i);
                if (d.order == null) continue;
                var before = d.position();
                travel(d);
                var delta = d.position().subtract(before);
                reversals[i] = motion[i] != null && motion[i].length() > 0.05 && delta.length() > 0.05
                        && motion[i].normalize().dot(delta.normalize()) < -0.85 ? reversals[i] + 1 : 0;
                if (reversals[i] == 3) System.out.println("Wide reversal at " + t + " drone " + i + " from "
                        + before.subtract(owner.position()) + " move " + delta + " to " + d.order.goal.subtract(owner.position())
                        + " pickup " + d.order.action.recycling.pursuing(d));
                flips = Math.max(flips, reversals[i]);
                motion[i] = delta;
                DronePickup.scan(d, level);
                d.order.tick(d, owner);
                if (d.emitter.green > 0) d.emitter.green--;
            }
            tickDrops(level, area);
            int wear = crew.stream().mapToInt(d -> d.emitter.modules.getItem(0).getDamageValue()).sum();
            if (wear > cuts) lastCut = t;
            if (wear < 192 && cuts > 0) longest = Math.max(longest, t - lastCut);
            cuts = wear;
        }
        int cargo = crew.stream().mapToInt(d -> d.power().inventory().countItem(Items.COBBLESTONE)).sum();
        test.assertTrue(cuts == 192 && cargo == 192 && level.getEntitiesOfClass(ItemEntity.class, area).isEmpty()
                && crew.stream().allMatch(d -> d.order == null && d.following() && d.emitter.modules.getItem(0).getDamageValue() > 0)
                && flips < 6 && longest < 100, "wide wall cuts " + cuts + " cargo " + cargo + " pause " + longest
                + " flips " + flips + " busy " + crew.stream().filter(d -> d.order != null).map(d -> d.position().subtract(owner.position())
                        + " -> " + d.order.goal.subtract(owner.position())).toList());
        for (var p : wall) test.assertTrue(level.isEmptyBlock(p) && !SquadOrder.claimed(level, p), "clear all reservations");
        crew.forEach(DroneEntity::discard);
        for (var p : floor) level.removeBlock(p, false);
        test.succeed();
    }

    static void crew(GameTestHelper test) {
        crew(test, 2, 3);
        crew(test, 3, 5); // Exercise staggered pickup on mixed materials.
        test.succeed();
    }

    private static void crew(GameTestHelper test, int radius, int height) {
        var p = owner(test);
        var level = p.level();
        var base = p.blockPosition().south(12);
        var group = new java.util.ArrayList<DroneEntity>();
        for (int i = -1; i <= 1; i++) {
            var d = member(test, p);
            d.snapTo(p.position().add(3 * i, 1, -3), 0, 0);
            d.power().inventory().setItem(3, LaserTests.module(Family.EXTRACTION, i == 0 ? 5 : 3));
            group.add(d);
        }
        var bar = new ActionBar();
        p.getInventory().setSelectedSlot(bar.bind(p, SquadAction.RCLW));
        TestArena.requireSpace(test, base, 11, 8);
        var floor = BlockPos.betweenClosed(base.offset(-10,-1,-7), base.offset(10,-1,7));
        for (var pos : floor) {
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        var id = java.util.UUID.randomUUID();
        var wall = BlockPos.betweenClosed(base.west(radius), base.east(radius).above(height - 1));
        for (var pos : wall) {
            if (pos.getX() == base.getX()) continue;
            var state = Blocks.COBBLESTONE.defaultBlockState();
            level.setBlockAndUpdate(pos, state);
            WallHistory.get(level).placed(p, id, pos, state);
        }
        // Losing a middle column cannot turn a single drawing into two
        // partial orders. Simulate a staggered build and fill the gap later.
        var history = WallHistory.get(level);
        var side = aim(p, base.west(radius), SquadCommand.TAP);
        var hit = (net.minecraft.world.phys.BlockHitResult) side.pick(p);
        test.assertTrue(hit != null && history.identify(p, hit).size() == 2 * radius * height, "same stroke across gap");
        for (int y = 0; y < height; y++) {
            var pos = base.above(y);
            level.setBlockAndUpdate(pos, Blocks.OBSIDIAN.defaultBlockState());
            history.placed(p, id, pos, Blocks.OBSIDIAN.defaultBlockState());
        }
        var edge = new SquadCommand(side.sequence(), ActionBar.USE, base.west(radius - 1), 0, side.direction());
        test.assertTrue(edge.pick(p) == null && edge.pick(p, true) != null, "same wall seam only for RCLW");
        var unrelated = new SquadCommand(side.sequence(), ActionBar.USE, base.west(radius + 1), 0, side.direction());
        test.assertTrue(unrelated.pick(p, true) == null, "unrelated seam rejected");
        for (var pos : wall) {
            p.tickCount += 5;
            var dir = aim(p, pos.immutable(), SquadCommand.TAP);
            var click = new SquadCommand(dir.sequence(), ActionBar.USE, dir.pos(), 0, dir.direction());
            String result = bar.handle(p, new ActionBar.Input("RCLW", click));
            test.assertTrue(group.stream().allMatch(d -> d.order != null), "crew on " + pos + " " + result);
            for (var cell : wall) test.assertTrue(SquadOrder.claimed(level, cell), "whole wall reserved");
            for (var d : group) d.cancelOrder();
        }
        p.tickCount += 5;
        bar.handle(p, new ActionBar.Input("RCLW", aim(p, base.east(2).above(2), ActionBar.USE)));
        var area = new net.minecraft.world.phys.AABB(base).inflate(11, 8, 8);
        var cutters = new java.util.HashSet<DroneEntity>();
        boolean simultaneous = false;
        for (int tick = 0; tick < 600 && group.stream().anyMatch(d -> d.order != null); tick++) {
            for (var d : group) {
                if (d.order == null) continue;
                travel(d);
                DronePickup.scan(d, level);
                d.order.tick(d, p);
                if (d.emitter.green > 0) {
                    cutters.add(d);
                    d.emitter.green--;
                }
            }
            if (group.stream().filter(d -> d.emitter.green > 0).count() > 1) simultaneous = true;
            tickDrops(level, area);
            test.assertTrue(group.stream().allMatch(d -> d.order != null)
                    || level.getEntitiesOfClass(ItemEntity.class, area).isEmpty(), "no early regroup");
        }
        int items = group.stream().mapToInt(d -> d.power().inventory().countItem(Items.COBBLESTONE)
                + d.power().inventory().countItem(Items.OBSIDIAN)).sum();
        test.assertTrue(simultaneous && cutters.size() == 3 && items == (2 * radius + 1) * height && group.stream().allMatch(d -> d.order == null && d.following()),
                "cutters " + cutters.size() + " recovered " + items + " " + group.stream().map(d -> d.position().subtract(p.position()) + "->" +
                        (d.order == null ? "done" : d.order.goal.subtract(p.position()))).toList()
                        + " drops " + level.getEntitiesOfClass(ItemEntity.class, area.inflate(3, 200, 3)).stream()
                        .map(item -> item.position().subtract(p.position())).toList()
                        + " remaining " + java.util.stream.StreamSupport.stream(wall.spliterator(), false).filter(cell -> !level.isEmptyBlock(cell)).map(cell -> cell.subtract(base)).toList());
        for (var cell : wall) test.assertTrue(level.isEmptyBlock(cell) && !SquadOrder.claimed(level, cell), "released");
        group.forEach(DroneEntity::discard);
        for (var pos : floor) level.removeBlock(pos, false);
    }

    static void recycle(GameTestHelper test) {
        var level = test.getLevel();
        var p = new net.neoforged.neoforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "wall-owner"));
        p.snapTo(test.absolutePos(new BlockPos(12, 80, 12)), 0, 0);
        level.addNewPlayer(p);
        p.setGameMode(GameType.SURVIVAL);
        p.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
        var d = member(test, p);
        var cargo = d.power().inventory();
        cargo.setItem(1, new ItemStack(Items.OBSIDIAN, 3));
        cargo.setItem(2, new ItemStack(Items.COBBLESTONE, 6));
        var base = p.blockPosition().south().below();
        for (int x = -2; x <= 2; x++) {
            level.setBlockAndUpdate(base.east(x), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(base.north().east(x), Blocks.STONE.defaultBlockState());
        }
        var bar = new ActionBar();
        p.getInventory().setSelectedSlot(bar.bind(p, SquadAction.WALL));
        String result = bar.handle(p, new ActionBar.Input("WALL", aim(p, base, ActionBar.USE)));
        run(test, d, p);
        test.assertTrue(cargo.countItem(Items.OBSIDIAN) == 0 && cargo.countItem(Items.COBBLESTONE) == 0
                && level.isEmptyBlock(p.blockPosition()), "all nine adjacent, player clear " + result
                + " remaining " + cargo.countItem(Items.OBSIDIAN) + "/" + cargo.countItem(Items.COBBLESTONE) + " " + d.position().subtract(p.position()));
        var other = base.east(2).above();
        level.setBlockAndUpdate(other, Blocks.COBBLESTONE.defaultBlockState());
        var target = base.above(2);
        var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(target), net.minecraft.core.Direction.NORTH,
                target, false);
        test.assertTrue(WallHistory.get(level).identify(owner(test), hit).isEmpty(), "another owner cannot claim the panel");
        p.tickCount += 4;
        p.getInventory().setSelectedSlot(bar.bind(p, SquadAction.RCLW));
        cargo.setItem(3, LaserTests.module(Family.EXTRACTION, 3));
        bar.handle(p, new ActionBar.Input("RCLW", aim(p, target, ActionBar.USE)));
        test.assertTrue(d.order == null, "iron cannot recover obsidian");
        cargo.setItem(3, LaserTests.module(Family.EXTRACTION, 5));
        // Reissue from the surface of every paid block at arm's length.
        // Center rays would actually intersect a different row or column.
        for (var pos : BlockPos.betweenClosed(base.west().above(), base.east().above(3))) {
            var direction = Vec3.atCenterOf(pos).add(0, 0, -0.499).subtract(p.getEyePosition()).normalize();
            p.setXRot((float) -Math.toDegrees(Math.asin(direction.y)));
            p.setYRot((float) Math.toDegrees(Math.atan2(-direction.x, direction.z)));
            p.tickCount += 4;
            var click = new SquadCommand(p.tickCount, ActionBar.USE, pos.immutable(), 0, direction);
            result = bar.handle(p, new ActionBar.Input("RCLW", click));
            test.assertTrue(d.order != null && SquadOrder.claimed(level, target), "adjacent " + pos + " " + result);
            d.cancelOrder();
        }
        p.tickCount += 4;
        result = bar.handle(p, new ActionBar.Input("RCLW", aim(p, target, ActionBar.USE)));
        test.assertTrue(d.order != null, "accepted " + result);
        p.snapTo(p.position().add(0, 0, -5), 0, 0);
        boolean edgeDrop = false;
        for (int i = 0; i < 600 && d.order != null; i++) {
            travel(d);
            pickup(d);
            d.order.tick(d, p);
            // Reproduce a loose drop resting against the unrelated column.
            if (!edgeDrop && level.isEmptyBlock(other.west())) {
                for (var item : level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(other.west()))) {
                    item.setPos(Vec3.atBottomCenterOf(other.west()).add(0.36, 0, 0));
                    edgeDrop = true;
                    break;
                }
            }
            if (d.emitter.green > 0) d.emitter.green--;
        }
        test.assertTrue(edgeDrop, "actual drop beside adjacent column");
        test.assertTrue(d.order == null && d.following() && cargo.countItem(Items.OBSIDIAN) == 3
                && cargo.countItem(Items.COBBLESTONE) == 6 && level.getBlockState(other).is(Blocks.COBBLESTONE),
                "actual drops and separate neighbor " + cargo.countItem(Items.OBSIDIAN) + " " + cargo.countItem(Items.COBBLESTONE)
                        + " " + d.position().subtract(p.position()));
        for (var cell : BlockPos.betweenClosed(base.west().above(), base.east().above(3))) {
            test.assertTrue(level.isEmptyBlock(cell) && !SquadOrder.claimed(level, cell), "clear and release " + cell);
            level.setBlockAndUpdate(cell, Blocks.COBBLESTONE.defaultBlockState());
        }
        level.removeBlock(other, false);
        d.snapTo(p.position().add(2, 1, -3), 0, 0);
        test.assertTrue(WallHistory.get(level).identify(p, hit).size() == 9, "recognize a freestanding older wall");
        level.setBlockAndUpdate(target.south(), Blocks.COBBLESTONE.defaultBlockState());
        test.assertTrue(WallHistory.get(level).identify(p, hit).isEmpty(), "reject a backed or thick structure");
        level.removeBlock(target.south(), false);
        for (var cell : BlockPos.betweenClosed(base.west(2).north(), base.east(2).above(3))) level.removeBlock(cell, false);
        d.discard();
        level.removePlayerImmediately(p, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        test.succeed();
    }

    static void armr(GameTestHelper test) {
        var level = test.getLevel();
        var p = new net.neoforged.neoforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "armor-owner"));
        p.snapTo(test.absolutePos(new BlockPos(12, 80, 12)), 0, 0);
        level.addNewPlayer(p);
        p.setGameMode(GameType.SURVIVAL);
        p.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
        var left = member(test, p);
        var right = member(test, p);
        left.snapTo(p.position().add(-2, 1, -3), 0, 0);
        right.snapTo(p.position().add(2, 1, -3), 0, 0);
        var a = left.power().inventory();
        var b = right.power().inventory();
        var old = new ItemStack(Items.IRON_HELMET);
        old.setDamageValue(9);
        p.setItemSlot(EquipmentSlot.HEAD, old);
        a.setItem(1, new ItemStack(Items.GOLDEN_HELMET));
        a.setItem(2, new ItemStack(Items.DIAMOND_BOOTS));
        a.setItem(3, new ItemStack(Items.NETHERITE_CHESTPLATE));
        b.setItem(1, new ItemStack(Items.DIAMOND_HELMET));
        b.setItem(2, new ItemStack(Items.DIAMOND_CHESTPLATE));
        b.setItem(3, new ItemStack(Items.IRON_LEGGINGS));
        var bar = new ActionBar();
        p.getInventory().setSelectedSlot(bar.bind(p, SquadAction.ARMR));
        var input = new ActionBar.Input("ARMR", aim(p, p.blockPosition().south(6), ActionBar.USE));
        var result = bar.handle(p, input);
        test.assertTrue(left.order != null && right.order != null, "two armor carriers " + result);
        b.setItem(3, new ItemStack(Items.DIRT));
        var block = p.blockPosition().west().north(2).above();
        level.setBlockAndUpdate(block, Blocks.STONE.defaultBlockState());
        for (int i = 0; i < 8; i++) left.order.tick(left, p);
        test.assertTrue(p.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && a.getItem(3).is(Items.NETHERITE_CHESTPLATE),
                "blue transfer requires an open beam");
        level.removeBlock(block, false);
        run(test, left, p);
        run(test, right, p);
        test.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET)
                && p.getItemBySlot(EquipmentSlot.CHEST).is(Items.NETHERITE_CHESTPLATE)
                && p.getItemBySlot(EquipmentSlot.FEET).is(Items.DIAMOND_BOOTS)
                && p.getItemBySlot(EquipmentSlot.LEGS).isEmpty(), "best per slot, cancel changed cargo " + result + " "
                + java.util.Arrays.stream(EquipmentSlot.values()).map(p::getItemBySlot).toList());
        test.assertTrue(b.getItem(1).is(Items.IRON_HELMET) && b.getItem(1).getDamageValue() == 9
                && b.getItem(2).is(Items.DIAMOND_CHESTPLATE) && a.getItem(1).is(Items.GOLDEN_HELMET)
                && a.getItem(2).isEmpty() && a.getItem(3).isEmpty() && b.getItem(3).is(Items.DIRT), "conserve armor");
        left.discard();
        right.discard();
        level.removePlayerImmediately(p, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        test.succeed();
    }

    static void stride(GameTestHelper test) {
        var p = owner(test);
        var d = member(test, p);
        var start = p.position();
        d.snapTo(start.add(0.1, 1.4, 0.1), 0, 0);
        p.setDeltaMovement(Vec3.ZERO);
        d.push(p);
        d.doPush(p);
        test.assertTrue(p.getDeltaMovement().equals(Vec3.ZERO) && p.position().equals(start)
                && !p.canCollideWith(d), "no correction or push on an existing overlap");
        d.snapTo(start.add(0, 1, -2.5), 0, 0);
        p.setLastClientInput(new net.minecraft.world.entity.player.Input(false, true, false, false, false, false, false));
        for (int t = 0; t < 16; t++) {
            var slot = FollowSquads.get(p.level()).observe(d, p);
            d.move(net.minecraft.world.entity.MoverType.SELF, slot.flight.step(d, p.level(), slot, p));
            var delta = new Vec3(0, 0, -0.25);
            test.assertTrue(!p.getBoundingBox().expandTowards(delta).intersects(d.getBoundingBox()), "backing up " + t + " " + d.position().subtract(p.position()) + " " + p.getLastClientMoveIntent());
            p.setPos(p.position().add(delta));
        }
        d.leaveSquad();
        d.setXRot(-75);
        for (int t = 0; t < 10; t++) d.tick();
        test.assertTrue(d.getXRot() == 0, "idle levels out");
        d.discard();
        test.succeed();
    }

    static void panel(GameTestHelper test) {
        var p = owner(test);
        var level = p.level();
        var a = member(test, p);
        var b = member(test, p);
        var bar = new ActionBar();
        p.getInventory().setSelectedSlot(bar.bind(p, SquadAction.WALL));
        for (var facing : new net.minecraft.core.Direction[]{net.minecraft.core.Direction.SOUTH, net.minecraft.core.Direction.EAST}) {
            var side = facing.getClockWise();
            var center = p.blockPosition().relative(facing, 14).below();
            var first = center.relative(side, -2);
            for (int i = 0; i < 5; i++) level.setBlockAndUpdate(first.relative(side, i), Blocks.STONE.defaultBlockState());
            a.snapTo(p.position().add(side.getUnitVec3().scale(2)).add(0, 1, 0), 0, 0);
            b.snapTo(p.position().add(side.getUnitVec3().scale(-2)).add(0, 1, 0), 0, 0);
            var cargo = a.power().inventory();
            cargo.setItem(1, new ItemStack(Items.DIRT, 30));
            cargo.setItem(2, new ItemStack(Items.COBBLESTONE, 30));
            b.power().inventory().setItem(1, new ItemStack(Items.OBSIDIAN, 5));
            p.tickCount += 4;
            bar.handle(p, new ActionBar.Input("WALL", aim(p, first, ActionBar.BEGIN)));
            bar.handle(p, new ActionBar.Input("WALL", aim(p, first.relative(side, 4).above(5), ActionBar.DRAW)));
            String result = bar.handle(p, new ActionBar.Input("WALL", aim(p, first, ActionBar.END)));
            for (int t = 0; t < 100; t++) {
                if (a.order != null) a.order.tick(a, p);
                if (b.order != null) b.order.tick(b, p);
            }
            test.assertTrue(a.order == null && b.order == null && cargo.countItem(Items.DIRT) == 30
                    && cargo.countItem(Items.COBBLESTONE) == 10 && b.power().inventory().countItem(Items.OBSIDIAN) == 0,
                    "5x5 vertical wall " + facing + " " + result + " " + cargo.countItem(Items.COBBLESTONE));
            for (int i = 0; i < 5; i++) {
                var base = first.relative(side, i);
                for (int j = 5; j >= 0; j--) {
                    if (j > 0) test.assertTrue(level.getBlockState(base.above(j)).is(i == 0 ? Blocks.OBSIDIAN : Blocks.COBBLESTONE),
                            "sturdy first " + i + " " + j);
                    level.removeBlock(base.above(j), false);
                }
            }
        }
        a.discard();
        b.discard();
        test.succeed();
    }

    static void paint(GameTestHelper test) {
        var p = owner(test);
        var level = p.level();
        var d = member(test, p);
        d.snapTo(p.position().add(1.75, 1.05, -2.5), 0, 0);
        var cargo = d.power().inventory();
        cargo.setItem(4, new ItemStack(Items.COBBLESTONE, 40));
        var pos = p.blockPosition().south(16).below();
        for (var cell : BlockPos.betweenClosed(pos.west(4), pos.east(4).south(5))) {
            level.setBlockAndUpdate(cell, Blocks.STONE.defaultBlockState());
        }
        var bar = new ActionBar();
        bar.bind(p, SquadAction.WALL);
        var first = d.position();
        String result = bar.handle(p, new ActionBar.Input("WALL", aim(p, pos, ActionBar.USE)));
        run(test, d, p);
        test.assertTrue(cargo.countItem(Items.COBBLESTONE) == 31 && first.equals(d.position()), "3x3 from formation " + result);
        for (var cell : BlockPos.betweenClosed(pos.west().above(), pos.east().above(3))) {
            test.assertTrue(level.getBlockState(cell).is(Blocks.COBBLESTONE), "tap covers nine");
            level.removeBlock(cell, false);
        }
        var start = pos.west(3).south(4);
        var bend = pos.east(1).south(4);
        var end = pos.east(1);
        bar.handle(p, new ActionBar.Input("WALL", aim(p, start, ActionBar.BEGIN)));
        bar.handle(p, new ActionBar.Input("WALL", aim(p, bend, ActionBar.DRAW)));
        test.assertTrue(d.order == null, "no building before release");
        result = bar.handle(p, new ActionBar.Input("WALL", aim(p, end, ActionBar.END)));
        run(test, d, p);
        test.assertTrue(cargo.countItem(Items.COBBLESTONE) == 4, "nine painted columns " + result + " left=" + cargo.countItem(Items.COBBLESTONE));
        for (var cell : BlockPos.betweenClosed(pos.west(4), pos.east(4).south(5).above(3))) {
            var base = cell.atY(pos.getY());
            if (!base.equals(cell)) {
                boolean inLine = WallPlan.line(start, bend).contains(base) || WallPlan.line(bend, end).contains(base);
                test.assertTrue(level.getBlockState(cell).is(Blocks.COBBLESTONE) == inLine, "stroke shape");
            }
            level.removeBlock(cell, false);
        }
        // A second builder can finish the column when the first runs out of blocks.
        var helper = member(test, p);
        helper.snapTo(p.position().add(-1.75, 1.05, -2.5), 0, 0);
        var extra = helper.power().inventory();
        extra.setItem(4, new ItemStack(Items.COBBLESTONE, 2));
        for (int i = 0; i < 2; i++) level.setBlockAndUpdate(pos.east(i), Blocks.STONE.defaultBlockState());
        p.getInventory().setSelectedSlot(bar.bind(p, SquadAction.SHEL));
        p.tickCount += 4;
        bar.handle(p, new ActionBar.Input("SHEL", aim(p, pos, ActionBar.BEGIN)));
        bar.handle(p, new ActionBar.Input("SHEL", aim(p, pos.east(), ActionBar.END)));
        test.assertTrue(!DefenseShell.active(p) && d.order == null && helper.order == null,
                "brush packets cannot build with SHEL");
        p.getInventory().setSelectedSlot(bar.bind(p, SquadAction.WALL));
        bar.handle(p, new ActionBar.Input("WALL", aim(p, pos, ActionBar.USE)));
        test.assertTrue(SquadOrder.claimed(level, pos) && d.order != null && helper.order != null, "pending wall");
        p.getInventory().setSelectedSlot(bar.bind(p, SquadAction.SHEL));
        p.tickCount += 4;
        bar.handle(p, new ActionBar.Input("SHEL", aim(p, pos, ActionBar.USE)));
        test.assertTrue(DefenseShell.active(p) && d.order.shielding() && helper.order.shielding(), "SHEL only defends");
        test.assertTrue(!SquadOrder.claimed(level, pos) && !SquadOrder.claimed(level, pos.east()),
                "SHEL recalls unfinished builders and releases their sites");
        DefenseShell.release(p);
        p.getInventory().setSelectedSlot(bar.bind(p, SquadAction.WALL));
        p.tickCount += 4;
        bar.handle(p, new ActionBar.Input("WALL", aim(p, pos, ActionBar.BEGIN)));
        bar.handle(p, new ActionBar.Input("WALL", aim(p, pos.east(), ActionBar.END)));
        test.assertTrue(d.order != null && helper.order != null, "share a WALL stroke");
        for (int i = 0; i < 20; i++) {
            for (var worker : new DroneEntity[]{d, helper}) {
                if (worker.order != null) worker.order.tick(worker, p);
            }
        }
        test.assertTrue(d.order == null && helper.order == null && cargo.countItem(Items.COBBLESTONE)
                + extra.countItem(Items.COBBLESTONE) == 0, "spend the combined stock");
        for (var base : new BlockPos[]{pos, pos.east()}) {
            test.assertTrue(!SquadOrder.claimed(level, base), "released shared reservation");
            for (int i = 3; i >= 0; i--) {
                if (i > 0) test.assertTrue(level.getBlockState(base.above(i)).is(Blocks.COBBLESTONE), "shared column");
                level.removeBlock(base.above(i), false);
            }
        }
        helper.discard();
        d.discard();
        test.succeed();
    }
}
