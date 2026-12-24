package com.blockdrones;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import com.blockdrones.DroneModule.Family;
import com.blockdrones.LaserEmitter.Mode;
import com.blockdrones.LaserEmitter.Result;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class LaserTests {
    private static final int UNIT = DroneModule.UNIT;

    private static BlockPos origin(GameTestHelper test) {
        return TestArena.center(test, 2).north();
    }

    private static BlockPos targetCell(GameTestHelper test) {
        return origin(test).south(3);
    }

    static ItemStack module(Family family, int tier) {
        return new ItemStack(Blockdrones.MODULES.get(7 * family.ordinal() + tier).get());
    }

    static ServerPlayer player(GameTestHelper test) {
        var owner = (ServerPlayer) test.makeMockServerPlayer(GameType.CREATIVE);
        owner.snapTo(test.absolutePos(origin(test).east(2)), 90, 0);
        return owner;
    }

    static DroneEntity drone(GameTestHelper test, ServerPlayer owner) {
        var drone = new DroneEntity(Blockdrones.DRONE.get(), test.getLevel());
        drone.initializeOwner(owner.getUUID());
        drone.snapTo(test.absolutePos(origin(test)), 0, 0);
        test.assertTrue(test.getLevel().addFreshEntity(drone), "spawn");
        drone.power().inventory().setItem(0, new ItemStack(Items.COAL, 4));
        test.assertTrue(drone.setPowered(true), "ignition");
        return drone;
    }

    static DroneEntity reload(GameTestHelper test, DroneEntity drone) {
        var level = test.getLevel();
        var problems = new ProblemReporter.Collector();
        var out = TagValueOutput.createWithContext(problems, level.registryAccess());
        test.assertTrue(drone.save(out), "save");
        drone.discard();
        var restored = Blockdrones.DRONE.get().create(level, EntitySpawnReason.LOAD);
        restored.load(TagValueInput.create(problems, level.registryAccess(), out.buildResult()));
        test.assertTrue(problems.isEmpty(), problems.getReport());
        test.assertTrue(level.addFreshEntity(restored), "reload");
        return restored;
    }

    static void chest(GameTestHelper test) {
        var owner = player(test);
        var drone = drone(test, owner);
        var menu = new DroneMenu(1, owner.getInventory(), drone);
        int hotbar = DroneMenu.PLAYER_START + 27;
        test.assertTrue(!menu.getSlot(DroneMenu.EXTRA_START).isActive() && !menu.expanded(), "base capacity");
        menu.setCarried(new ItemStack(Items.DIAMOND));
        menu.clicked(DroneMenu.EXTRA_START, 0, ContainerInput.PICKUP, owner);
        test.assertTrue(!menu.getCarried().isEmpty() && drone.power().extra.isEmpty(), "reject hidden slot");
        menu.setCarried(ItemStack.EMPTY);
        owner.getInventory().setItem(0, new ItemStack(Items.CHEST, 2));
        menu.quickMoveStack(owner, hotbar);
        test.assertTrue(menu.expanded() && drone.power().inventory().getContainerSize() == 36
                && owner.getInventory().getItem(0).getCount() == 1, "one chest doubles storage");
        var cargo = drone.power().inventory();
        for (int i = 0; i < 18; i++) cargo.setItem(i, new ItemStack(Items.STONE, 64));
        owner.getInventory().setItem(1, new ItemStack(Items.DIAMOND, 7));
        menu.quickMoveStack(owner, hotbar + 1);
        test.assertTrue(cargo.getItem(18).getCount() == 7 && owner.getInventory().getItem(1).isEmpty(), "overflow to chest");
        cargo.setItem(35, new ItemStack(Items.COAL));
        test.assertValueEqual(drone.power().estimate(test.getLevel(), drone.blockPosition()).freeSlots(), 16, "expanded LED capacity");
        menu.clicked(DroneMenu.CHEST_SLOT, 0, ContainerInput.PICKUP, owner);
        menu.quickMoveStack(owner, DroneMenu.CHEST_SLOT);
        menu.clicked(DroneMenu.CHEST_SLOT, 1, ContainerInput.SWAP, owner);
        menu.clicked(DroneMenu.CHEST_SLOT, 1, ContainerInput.THROW, owner);
        test.assertTrue(menu.expanded() && menu.getCarried().isEmpty() && owner.getInventory().getItem(1).isEmpty(),
                "occupied chest cannot be removed, swapped or dropped");
        menu.clicked(hotbar, 0, ContainerInput.PICKUP, owner);
        menu.clicked(hotbar, 0, ContainerInput.PICKUP_ALL, owner);
        test.assertTrue(menu.expanded() && menu.getCarried().getCount() == 1, "double-click skips the locked chest");
        menu.clicked(hotbar, 0, ContainerInput.PICKUP, owner);
        menu.setCarried(new ItemStack(Items.BUNDLE));
        menu.clicked(DroneMenu.CHEST_SLOT, 0, ContainerInput.PICKUP, owner);
        test.assertTrue(menu.expanded() && menu.getCarried().is(Items.BUNDLE), "bundle cannot take locked chest");
        menu.setCarried(ItemStack.EMPTY);
        drone = reload(test, drone);
        menu = new DroneMenu(2, owner.getInventory(), drone);
        test.assertTrue(menu.expanded() && drone.power().inventory().countItem(Items.DIAMOND) == 7, "reload chest");
        menu.quickMoveStack(owner, DroneMenu.EXTRA_START);
        drone.power().inventory().setItem(0, ItemStack.EMPTY);
        menu.quickMoveStack(owner, DroneMenu.CHEST_SLOT);
        test.assertTrue(menu.expanded(), "one occupied final slot locks the chest even with spare base space");
        drone.power().expire();
        test.assertTrue(drone.setPowered(true) && drone.power().remaining() == 1600, "ignite from last slot");
        menu.quickMoveStack(owner, DroneMenu.CHEST_SLOT);
        test.assertTrue(!menu.expanded() && drone.power().inventory().getContainerSize() == 18
                && owner.getInventory().countItem(Items.CHEST) == 2 && owner.getInventory().countItem(Items.DIAMOND) == 7,
                "empty and remove without duplication");
        test.succeed();
    }

    static void modules(GameTestHelper test) {
        var owner = player(test);
        var drone = drone(test, owner);
        var menu = new DroneMenu(1, owner.getInventory(), drone);
        var identities = new HashSet<Item>();
        for (var family : Family.values()) {
            for (int i = 0; i < 7; i++) {
                var stack = module(family, i);
                var item = (DroneModule) stack.getItem();
                var tier = DroneModule.Tier.values()[i];
                test.assertTrue(identities.add(item) && item.tier == tier && item.family == family, "identity");
                test.assertTrue(!stack.has(DataComponents.TOOL) && !stack.has(DataComponents.WEAPON)
                        && stack.getMaxStackSize() == 1, "player tool");
                test.assertValueEqual(stack.getMaxDamage(), new ItemStack(tier.sword).getMaxDamage(), "capacity");
                if (family == Family.COMBAT) {
                    for (var mode : Mode.values()) {
                        test.assertValueEqual(mode.cost(stack) * new int[]{4, 5, 5, 6, 4, 7, 8}[i],
                                (mode == Mode.CANNON ? 1920 : mode == Mode.RING ? 60 : mode.tenths) * UNIT / 10, "sword-equivalent cost");
                    }
                }
                for (var other : Family.values()) {
                    var slot = menu.getSlot(DroneMenu.MODULE_START + other.ordinal());
                    test.assertValueEqual(slot.mayPlace(stack), family == other, "family");
                    test.assertTrue(!slot.mayPlace(new ItemStack(tier.sword)), "ordinary tool accepted");
                }
            }
        }
        test.assertValueEqual(identities.size(), 21, "registered modules");
        var stack = module(Family.EXTRACTION, 3);
        DroneModule.spend(stack, UNIT / 3);
        int hotbar = DroneMenu.PLAYER_START + 27;
        owner.getInventory().setItem(0, stack);
        var stranger = player(test);
        test.assertTrue(menu.quickMoveStack(stranger, hotbar).isEmpty(), "foreign transfer");
        menu.quickMoveStack(owner, hotbar);
        owner.getInventory().setItem(0, module(Family.EXTRACTION, 5));
        menu.quickMoveStack(owner, hotbar);
        test.assertTrue(owner.getInventory().getItem(0).isEmpty(), "duplicate in inventory");
        var restored = reload(test, drone);
        test.assertValueEqual(DroneModule.remaining(restored.emitter.modules.getItem(0)), 250 * UNIT - UNIT / 3, "wear");
        test.assertTrue(restored.power().inventory().getItem(1).is(module(Family.EXTRACTION, 5).getItem()), "spare");
        test.succeed();
    }

    private static BlockHitResult target(GameTestHelper test) {
        var pos = test.absolutePos(targetCell(test));
        return new BlockHitResult(Vec3.atCenterOf(pos).relative(Direction.NORTH, 0.5), Direction.NORTH, pos, false);
    }

    private static Result harvestAfterTurn(DroneEntity drone, ServerPlayer owner, BlockHitResult selected) {
        var laser = drone.emitter;
        var result = laser.request(drone, owner, selected);
        if (result != Result.AIMING) return result;
        for (int i = 0; i < 5 && laser.aim > 0; i++) laser.advance(drone, owner);
        return laser.aim == 0 ? laser.last : Result.AIMING;
    }

    static void progression(GameTestHelper test) {
        var owner = player(test);
        var drone = drone(test, owner);
        var laser = drone.emitter;
        Block[] blocks = {Blocks.STONE, Blocks.IRON_ORE, Blocks.DIAMOND_ORE, Blocks.OBSIDIAN};
        Item[] drops = {Items.COBBLESTONE, Items.RAW_IRON, Items.DIAMOND, Items.OBSIDIAN};
        int[] eligible = {0, 1, 2, 2, 3, 1, 4, 4};
        for (int i = -1; i < 7; i++) {
            for (int j = 0; j < blocks.length; j++) {
                test.setBlock(targetCell(test), blocks[j]);
                var stack = i == -1 ? ItemStack.EMPTY : module(Family.EXTRACTION, i);
                laser.modules.setItem(0, stack);
                laser.green = 0;
                boolean valid = j < eligible[i + 1];
                var result = harvestAfterTurn(drone, owner, target(test));
                test.assertValueEqual(result, valid ? Result.HARVESTED : Result.TIER, "tier " + i + " " + blocks[j]);
                test.assertValueEqual(test.getBlockState(targetCell(test)).isAir(), valid, "instant removal");
                var items = test.getEntities(EntityTypes.ITEM, targetCell(test), 1);
                test.assertValueEqual(items.size(), valid ? 1 : 0, "loot");
                if (valid) {
                    var drop = items.getFirst();
                    test.assertTrue(drop.getItem().is(drops[j]) && drop.getItem().getCount() == 1, "actual drop");
                    drop.discard();
                    test.assertValueEqual(laser.green, new int[]{40,30,25,20,8,15,12}[i], "material cooldown");
                    laser.modules.setItem(0, module(Family.EXTRACTION, 4));
                    test.assertValueEqual(laser.request(drone, owner, target(test)), Result.COOLING, "swap bypass");
                }
                test.assertValueEqual(stack.getDamageValue(), valid ? 1 : 0, "wear");
            }
        }
        test.succeed();
    }

    static void harvest(GameTestHelper test) {
        var owner = player(test);
        var drone = drone(test, owner);
        var laser = drone.emitter;
        int fuel = drone.power().remaining();
        test.setBlock(targetCell(test), Blocks.OAK_LOG);
        test.assertValueEqual(harvestAfterTurn(drone, owner, target(test)), Result.HARVESTED, "bare hand");
        test.assertValueEqual(laser.green, 50, "bare delay");
        test.assertTrue(test.getEntities(EntityTypes.ITEM, targetCell(test), 1).getFirst().getItem().is(Items.OAK_LOG), "wood");
        var extraction = module(Family.EXTRACTION, 3);
        extraction.setDamageValue(248);
        var hoe = module(Family.AGRICULTURAL, 1);
        laser.modules.setItem(0, extraction);
        laser.modules.setItem(1, hoe);
        for (var block : new Block[]{Blocks.OAK_LOG, Blocks.HAY_BLOCK, Blocks.DIRT, Blocks.DIRT, Blocks.DIRT}) {
            test.setBlock(targetCell(test), block);
            laser.green = 0;
            test.assertValueEqual(laser.request(drone, owner, target(test)), Result.HARVESTED, block.toString());
            test.assertValueEqual(laser.green, block == Blocks.HAY_BLOCK ? 30 : 20, "tool family");
        }
        test.assertTrue(extraction.isEmpty(), "third dig did not break module");
        test.assertValueEqual(hoe.getDamageValue(), 1, "hoe wear");
        test.assertValueEqual(drone.power().remaining(), fuel, "laser fuel");
        laser.green = 0;
        test.setBlock(targetCell(test), Blocks.BEDROCK);
        test.assertValueEqual(laser.request(drone, owner, target(test)), Result.PROTECTED, "bedrock");
        test.succeed();
    }

    static void rays(GameTestHelper test) {
        var owner = player(test);
        var drone = drone(test, owner);
        var point = target(test);
        test.setBlock(targetCell(test), Blocks.DIRT);
        test.setBlock(targetCell(test).north(), Blocks.GLASS);
        test.assertValueEqual(drone.emitter.request(drone, owner, point), Result.BLOCKED, "through glass");
        test.assertBlockPresent(Blocks.DIRT, targetCell(test));
        test.setBlock(targetCell(test).north(), Blocks.AIR);
        var ally = test.spawn(Blockdrones.DRONE.get(), targetCell(test).north());
        var ray = new LaserRay(LaserRay.lens(drone, point.getLocation()), point.getLocation());
        test.assertTrue(ray.trace(test.getLevel(), drone) instanceof EntityHitResult hit
                && hit.getEntity() == ally, "first collision");
        test.assertValueEqual(drone.emitter.request(drone, owner, point), Result.BLOCKED, "through ally");
        ally.armor().setItem(0, new ItemStack(Blockdrones.ARMOR.get(3).get()));
        var cluster = new LaserCombat(drone, Mode.CLUSTER);
        for (int i = 0; i < 6; i++) cluster.impact(owner, new EntityHitResult(ally));
        cluster.finish(owner);
        test.assertTrue(Math.abs(ally.getHealth() - 0.4F) < 0.001F, "cluster vs armor");
        test.assertBlockPresent(Blocks.DIRT, targetCell(test));
        test.assertValueEqual(LaserCombat.SPREAD, 0.024, "ordinary beam spread");
        test.assertValueEqual(LaserCombat.CLUSTER_SPREAD, 0.16, "cluster spread");
        for (double spread : new double[]{0, LaserCombat.SPREAD, LaserCombat.CLUSTER_SPREAD}) {
            var end = LaserRay.spread(Vec3.ZERO, new Vec3(0, 0, 1), spread, 1.5).end();
            test.assertTrue(Math.abs(end.length() - 32) < 0.00001 && Math.abs(end.z * spread
                    - Math.hypot(end.x, end.y)) < 0.00001, "spread and distance");
        }
        test.succeed();
    }

    static void combat(GameTestHelper test) {
        var owner = player(test);
        var drone = drone(test, owner);
        // An empty target produces a full-range miss. Center the lane
        // inside call_range (32 x 76), including spread, recoil and the
        // Cannon blast margin, independent of nearby tests or chunk seams.
        var origin = new BlockPos(16, 4, 16);
        var target = origin.south(3);
        drone.snapTo(test.absolutePos(origin), 0, 0);
        owner.snapTo(test.absolutePos(origin.east(2)), 90, 0);
        var lane = new LaserRay(drone.lensPivot(), drone.lensPivot().add(0, 0, LaserRay.ORANGE + 1));
        test.assertTrue(lane.loaded(test.getLevel(), 12), "loaded combat lane including blast margin");
        var pos = test.absolutePos(target);
        var selected = new BlockHitResult(Vec3.atCenterOf(pos).relative(Direction.NORTH, 0.5), Direction.NORTH, pos, false);
        var laser = drone.emitter;
        var stack = module(Family.COMBAT, 3);
        laser.modules.setItem(2, stack);
        int expected = DroneModule.remaining(stack);
        for (var mode : new Mode[]{Mode.STANDARD, Mode.RAPID, Mode.CLUSTER, Mode.CANNON}) {
            int i = mode.ordinal() - 1;
            laser.mode = mode;
            laser.orange = 0;
            var victim = test.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, target);
            var shot = new LaserCombat(drone, mode);
            for (int j = 0; j < mode.beams; j++) shot.impact(owner, new EntityHitResult(victim));
            shot.finish(owner);
            float health = new float[]{76, 97.6F, 76, 0}[i];
            test.assertTrue(Math.abs(victim.getHealth() - health) < 0.01F, "damage " + mode);
            victim.discard();
            // Aim at a fixed point after removing the victim.
            test.assertValueEqual(laser.request(drone, owner, selected), Result.AIMING, "request");
            int aimTicks = new int[]{10, 5, 10, 100}[i];
            for (int j = 1; j < aimTicks; j++) laser.advance(drone, owner);
            test.assertValueEqual(DroneModule.remaining(stack), expected, "premature wear");
            laser.advance(drone, owner);
            test.assertValueEqual(laser.last, Result.FIRED, "emission " + mode + " at " + drone.position()
                    + " aim left " + laser.aim + " direction " + drone.getLookAngle() + " hp " + drone.getHealth());
            expected -= new int[]{4 * UNIT, 2 * UNIT / 5, 4 * UNIT, 32 * UNIT}[i];
            test.assertValueEqual(DroneModule.remaining(stack), expected, "shot cost " + mode);
            test.assertValueEqual(laser.orange, new int[]{100, 5, 100, 1200}[i], "delay " + mode);
            for (int j = 1; j < mode.beams; j++) {
                test.assertValueEqual(laser.readiness(drone), Result.BURST, "pending beam");
                int delay = laser.aim;
                test.assertTrue(delay == 1 || delay == 2, "cluster spacing");
                for (int t = 0; t < delay; t++) laser.advance(drone, owner);
                test.assertValueEqual(DroneModule.remaining(stack), expected, "one payment");
            }
            test.assertValueEqual(laser.aim, 0, "all beams fired");
            test.assertValueEqual(drone.getHealth(), mode == Mode.CANNON ? 8F : 10F, "chassis strain " + mode);
        }
        laser.cycle();
        test.assertValueEqual(laser.mode, Mode.RING, "Ring follows Cannon");
        test.assertValueEqual(laser.request(drone, owner, selected), Result.COOLING, "Ring respects cooldown");
        laser.cycle();
        laser.cycle();
        laser.modules.setItem(2, module(Family.COMBAT, 6));
        test.assertValueEqual(laser.request(drone, owner, selected), Result.COOLING, "mode bypass");
        test.succeed();
    }

    static void miss(GameTestHelper test) {
        var owner = player(test);
        var drone = drone(test, owner);
        // Clear sky above the chamber, with the same horizontal chunk footprint.
        drone.snapTo(test.absolutePos(origin(test).above(30)), 0, 0);
        owner.snapTo(test.absolutePos(origin(test).above(30).east(2)), 0, 0);
        var laser = drone.emitter;
        var stack = module(Family.COMBAT, 3);
        stack.setDamageValue(248);
        laser.modules.setItem(2, stack);
        laser.mode = Mode.RAPID;
        var start = drone.getEyePosition();
        var end = start.add(0, 32, 0);
        var ray = new LaserRay(start, end);
        test.assertValueEqual(ray.trace(test.getLevel(), drone).getType(), HitResult.Type.MISS, "clear sky");
        var miss = BlockHitResult.miss(end, Direction.DOWN, BlockPos.containing(end));
        for (int shot = 1; shot <= 5; shot++) {
            test.assertValueEqual(laser.request(drone, owner, miss), Result.AIMING, "aim overlapping delay");
            int before = DroneModule.remaining(stack);
            for (int tick = 0; tick < 5; tick++) {
                test.assertValueEqual(DroneModule.remaining(stack), before, "early rapid shot");
                if (laser.orange > 0) laser.orange--;
                laser.advance(drone, owner);
            }
            test.assertValueEqual(laser.last, Result.FIRED, "miss");
            test.assertValueEqual(laser.orange, 5, "rapid cooldown");
            if (shot < 5) test.assertValueEqual(DroneModule.remaining(stack), 2 * UNIT - shot * 2 * UNIT / 5, "miss wear");
        }
        test.assertTrue(stack.isEmpty(), "last miss did not break module");
        drone.discard();
        test.succeed();
    }

    static void gap(GameTestHelper test) {
        TestArena.requireSpace(test, test.absolutePos(origin(test)), 4, 35);
        var owner = player(test);
        var drone = drone(test, owner);
        var laser = drone.emitter;
        var stack = module(Family.COMBAT, 3);
        laser.modules.setItem(2, stack);
        var front = origin(test).south();
        for (var cell : new BlockPos[]{front, origin(test).below(), origin(test).above(), front.west()}) {
            test.setBlock(cell, Blocks.DIRT);
            var pos = test.absolutePos(cell);
            var selected = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
            for (Mode mode : Mode.values()) {
                laser.mode = mode;
                test.assertValueEqual(laser.request(drone, owner, selected), Result.GAP, "touching " + cell);
                test.assertTrue(laser.aim == 0 && laser.green == 0 && laser.orange == 0, "rejected timers");
            }
            test.assertBlockPresent(Blocks.DIRT, cell);
            test.setBlock(cell, Blocks.AIR);
        }
        test.setBlock(targetCell(test), Blocks.DIRT);
        laser.mode = Mode.RAPID;
        test.assertValueEqual(laser.request(drone, owner, target(test)), Result.AIMING, "clear at selection");
        test.setBlock(front, Blocks.GLASS);
        for (int i = 0; i < 5; i++) laser.advance(drone, owner);
        test.assertValueEqual(laser.last, Result.GAP, "new adjacent obstruction");
        test.assertBlockPresent(Blocks.GLASS, front);
        test.assertTrue(laser.orange == 0 && DroneModule.remaining(stack) == 250 * UNIT, "blocked shot charged");
        test.setBlock(front, Blocks.WATER);
        test.setBlock(targetCell(test).north(), Blocks.WATER);
        test.assertTrue(!LaserRay.hasGap(drone, target(test)), "no air through water");
        test.setBlock(front, Blocks.AIR);
        test.setBlock(targetCell(test).north(), Blocks.AIR);
        laser.mode = Mode.HARVEST;
        var pos = test.absolutePos(targetCell(test).above().west());
        test.setBlock(targetCell(test).above().west(), Blocks.DIRT);
        var selected = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0, -0.5), Direction.NORTH, pos, false);
        test.assertValueEqual(harvestAfterTurn(drone, owner, selected), Result.HARVESTED, "diagonal with air");
        var dir = selected.getLocation().subtract(drone.lensPivot()).normalize();
        test.assertTrue(drone.getLookAngle().normalize().dot(dir) > 0.999999, "exact yaw and pitch");
        var axis = Vec3.directionFromRotation(drone.facing().x(), drone.facing().y());
        test.assertTrue(axis.normalize().dot(dir) > 0.999999, "rendered axis");
        test.assertTrue(Math.abs(drone.facing().x() - dir.rotation().x) < 0.00001
                && Math.abs(drone.facing().y() - dir.rotation().y) < 0.00001, "precise face angles");
        test.succeed();
    }

    static void burst(GameTestHelper test) {
        TestArena.requireSpace(test, test.absolutePos(origin(test)), 10, 36);
        var owner = player(test);
        var drone = drone(test, owner);
        var laser = drone.emitter;
        var stack = module(Family.COMBAT, 3);
        stack.setDamageValue(219);
        laser.modules.setItem(2, stack);
        laser.mode = Mode.CANNON;
        test.assertValueEqual(laser.request(drone, owner, target(test)), Result.WORN, "Cannon needs 32");
        stack.setDamageValue(218);
        test.assertValueEqual(laser.readiness(drone), Result.READY, "exact Cannon budget");

        stack.setDamageValue(246);
        laser.mode = Mode.CLUSTER;
        var victim = test.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, targetCell(test).north());
        test.assertValueEqual(laser.request(drone, owner, target(test)), Result.AIMING, "last cluster");
        for (int i = 0; i < 10; i++) laser.advance(drone, owner);
        test.assertTrue(stack.isEmpty() && laser.orange == 100, "paid once on first shot");
        test.assertValueEqual(laser.request(drone, owner, target(test)), Result.BURST, "no retrigger");
        int delay = laser.aim;
        drone = reload(test, drone);
        laser = drone.emitter;
        test.assertTrue(laser.aim == delay && laser.orange == 100, "saved delay");
        for (int beam = 1; beam < 6; beam++) {
            int ticks = laser.aim;
            test.assertTrue(ticks == 1 || ticks == 2, "resumed delay");
            for (int t = 0; t < ticks; t++) {
                laser.orange--;
                laser.advance(drone, owner);
            }
        }
        test.assertTrue(laser.aim == 0 && laser.orange >= 90 && laser.orange <= 95, "duration");
        test.assertTrue(Math.abs(victim.getHealth() - 76) < 0.01, "six combined hits across reload");
        victim.discard();
        laser.orange = 0;
        var spare = module(Family.COMBAT, 3);
        laser.modules.setItem(2, spare);
        laser.request(drone, owner, target(test));
        for (int i = 0; i < 10; i++) laser.advance(drone, owner);
        var removed = laser.modules.removeItem(2, 1);
        test.assertTrue(laser.aim == 0 && laser.orange == 100 && removed.getDamageValue() == 4,
                "interrupted burst keeps payment and cooldown");
        test.succeed();
    }

    static void turn(GameTestHelper test) {
        var owner = player(test);
        var drone = drone(test, owner);
        drone.setYRot(179);
        var wrap = Vec3.directionFromRotation(0, -179);
        drone.turn(wrap, 2);
        test.assertTrue(Math.abs(Math.abs(drone.getYRot()) - 180) < 0.01, "short arc across north");
        var laser = drone.emitter;
        test.setBlock(targetCell(test), Blocks.DIRT);
        test.assertValueEqual(laser.request(drone, owner, target(test)), Result.AIMING, "turn before harvest");
        test.assertTrue(laser.aim == 5 && laser.green == 0, "large turn");
        for (int tick = 1; tick <= 5; tick++) {
            test.assertBlockPresent(Blocks.DIRT, targetCell(test));
            float before = drone.getYRot();
            laser.advance(drone, owner);
            float step = net.minecraft.util.Mth.degreesDifferenceAbs(before, drone.getYRot());
            test.assertTrue(step > 35 && step <= 36.001, "bounded turn " + tick);
        }
        test.assertValueEqual(laser.last, Result.HARVESTED, "harvest at alignment");
        test.assertBlockPresent(Blocks.AIR, targetCell(test));
        laser.green = 0;
        test.setBlock(targetCell(test), Blocks.DIRT);
        drone.setYRot(135);
        laser.request(drone, owner, target(test));
        laser.advance(drone, owner);
        drone = reload(test, drone);
        laser = drone.emitter;
        test.assertValueEqual(laser.aim, 3, "turn persisted");
        test.setBlock(targetCell(test).north(), Blocks.GLASS);
        for (int tick = 0; tick < 3; tick++) laser.advance(drone, owner);
        test.assertValueEqual(laser.last, Result.BLOCKED, "recheck cover after turn");
        test.assertBlockPresent(Blocks.DIRT, targetCell(test));
        test.assertValueEqual(laser.green, 0, "no wear delay on interruption");
        test.succeed();
    }

    static void repeat(GameTestHelper test) {
        var owner = player(test);
        var drone = drone(test, owner);
        drone.snapTo(test.absolutePos(origin(test).above(30)), 0, 0);
        owner.snapTo(test.absolutePos(origin(test).above(30).east(2)), 0, -90);
        var laser = drone.emitter;
        var stack = module(Family.COMBAT, 3);
        laser.modules.setItem(2, stack);
        var repeat = new LaserPackets.Trigger(drone.getId(), LaserPackets.Action.REPEAT);
        var release = new LaserPackets.Trigger(drone.getId(), LaserPackets.Action.RELEASE);
        for (Mode mode : Mode.values()) {
            if (mode == Mode.RAPID) continue;
            laser.mode = mode;
            owner.tickCount += 5;
            repeat.handle(owner);
            test.assertTrue(laser.aim == 0 && laser.green == 0 && laser.orange == 0, "repeat in " + mode);
        }
        laser.mode = Mode.RAPID;
        for (int shot = 1; shot <= 3; shot++) {
            owner.tickCount += 5;
            repeat.handle(owner);
            test.assertValueEqual(laser.aim, 5, "repeat accepted");
            if (shot == 1) test.assertValueEqual(drone.getXRot(), 0F, "no snap on trigger");
            for (int tick = 0; tick < 5; tick++) {
                if (laser.orange > 0) laser.orange--;
                laser.advance(drone, owner);
                if (shot == 1 && tick == 0) {
                    test.assertTrue(drone.getXRot() < -10 && drone.getXRot() > -25, "partial pitch");
                }
            }
            test.assertValueEqual(laser.last, Result.FIRED, "held rapid shot");
            test.assertValueEqual(DroneModule.remaining(stack), 250 * UNIT - shot * 2 * UNIT / 5, "held wear");
        }
        owner.tickCount += 5;
        repeat.handle(owner);
        release.handle(player(test));
        test.assertValueEqual(laser.aim, 5, "foreign release");
        release.handle(owner);
        test.assertTrue(laser.aim == 0 && laser.orange == 5, "release cancels only pending repeat");
        owner.tickCount += 5;
        repeat.handle(owner);
        var restored = reload(test, drone);
        test.assertTrue(restored.emitter.aim == 0 && restored.emitter.orange == 5, "no sticky input on reload");
        restored.discard();
        test.succeed();
    }

    private static BlockHitResult sky(DroneEntity drone) {
        Vec3 end = drone.lensPivot().add(0, 31, 0);
        return BlockHitResult.miss(end, Direction.DOWN, BlockPos.containing(end));
    }

    static void recoil(GameTestHelper test) {
        TestArena.requireSpace(test, test.absolutePos(origin(test)), 11, 11);
        var owner = player(test);
        var drone = drone(test, owner);
        drone.snapTo(test.absolutePos(origin(test).above(30)), 0, 0);
        owner.snapTo(test.absolutePos(origin(test).above(30).east(2)), 0, 0);
        var start = drone.position();
        var laser = drone.emitter;
        laser.modules.setItem(2, module(Family.COMBAT, 3));
        laser.mode = Mode.CANNON;
        test.assertValueEqual(laser.request(drone, owner, sky(drone)), Result.AIMING, "cannon");
        for (int i = 0; i < 100; i++) laser.advance(drone, owner);
        test.assertValueEqual(laser.last, Result.FIRED, "cannon sky miss");
        test.assertValueEqual(drone.getHealth(), 8F, "internal cost");
        var direction = drone.getLookAngle().normalize();
        double first = drone.position().distanceTo(start);
        test.assertTrue(first > 1 && first < 1.6, "instant launch on emission tick");
        drone = reload(test, drone);
        double previous = first;
        for (int t = 1; t < 14; t++) {
            var before = drone.position();
            drone.travel(Vec3.ZERO);
            double speed = before.distanceTo(drone.position());
            test.assertTrue(speed < previous, "smooth impulse at tick " + t);
            previous = speed;
        }
        test.assertTrue(drone.position().distanceTo(start.subtract(direction.scale(7.5))) < 0.001,
                "7.5 blocks along actual shot after reload");
        var diagonal = new Vec3(1, 2, -1).normalize();
        for (var mode : new Mode[]{Mode.STANDARD, Mode.RAPID, Mode.CLUSTER}) {
            start = drone.position();
            for (int i = 0; i < mode.beams; i++) drone.recoil(diagonal, mode);
            for (int t = 0; t < 20; t++) drone.travel(Vec3.ZERO);
            double expected = mode == Mode.RAPID ? 7.5 / 120 : 7.5 / 12;
            test.assertTrue(drone.position().distanceTo(start.subtract(diagonal.scale(expected))) < 1E-5,
                    "proportional kick " + mode);
        }
        drone.discard();
        test.succeed();
    }

    static void tripod(GameTestHelper test) {
        TestArena.requireSpace(test, test.absolutePos(origin(test)), 11, 11);
        var owner = player(test);
        var drone = drone(test, owner);
        var plate = origin(test).below();
        test.setBlock(plate, Blockdrones.TRIPOD.get());
        var drops = Block.getDrops(test.getBlockState(plate), test.getLevel(), test.absolutePos(plate), null);
        test.assertTrue(drops.size() == 1 && drops.getFirst().is(Blockdrones.TRIPOD_ITEM.get()), "tripod drop");
        var start = drone.position();
        var laser = drone.emitter;
        laser.modules.setItem(2, module(Family.COMBAT, 3));
        laser.mode = Mode.CANNON;
        test.assertTrue(TripodBlock.supports(drone), "on plate");
        test.assertValueEqual(laser.request(drone, owner, sky(drone)), Result.AIMING, "docked aim");
        for (int i = 0; i < 100; i++) laser.advance(drone, owner);
        test.assertValueEqual(laser.last, Result.FIRED, "docked cannon");
        for (var mode : Mode.values()) drone.recoil(new Vec3(0, 0, 1), mode);
        for (int t = 0; t < 20; t++) drone.travel(Vec3.ZERO);
        test.assertTrue(drone.position().equals(start) && drone.getHealth() == 8, "anchored with strain");
        drone.setPos(start.add(0, 0.1, 0));
        test.assertTrue(!TripodBlock.supports(drone), "hovering clear");
        drone.setPos(start);
        test.setBlock(plate, Blocks.STONE);
        test.assertTrue(!TripodBlock.supports(drone), "ordinary support");
        test.setBlock(origin(test).south(2), Blocks.STONE);
        drone.recoil(new Vec3(0, 0, -1), Mode.CANNON);
        for (int t = 0; t < 20; t++) drone.travel(Vec3.ZERO);
        test.assertTrue(Math.abs(drone.getZ() - start.z - 1) < 0.001, "wall stopped recoil");
        test.succeed();
    }

    // ring_range contains the entire 32-block sweep plus the lens and blast margin.
    // GameTest waits for entity tracking in the structure's chunks. Put the south
    // zombie across a seam every time, including at negative world coordinates.
    private static BlockPos ringStand(GameTestHelper test) {
        var base = test.absolutePos(new BlockPos(37, 6, 36));
        var stand = base.south(Math.floorMod(13 - base.getZ(), 16));
        var eye = Vec3.atBottomCenterOf(stand).add(0, DroneEntity.LENS_HEIGHT, 0);
        var bounds = new LaserRay(eye.add(-36, 0, -36), eye.add(36, 0, 36));
        test.assertTrue(bounds.loaded(test.getLevel(), 0), "loaded Ring range in every direction");
        return stand;
    }

    static void ring(GameTestHelper test) {
        var owner = player(test);
        var drone = drone(test, owner);
        var stand = ringStand(test);
        drone.snapTo(stand, 0, 0);
        owner.snapTo(stand.east(2), 0, 0);
        var menu = new DroneMenu(1, owner.getInventory(), drone);
        test.assertTrue(!menu.clickMenuButton(owner, Integer.MAX_VALUE), "reject bad count");
        test.assertTrue(menu.clickMenuButton(owner, DroneMenu.settings(17, 31, 53)), "custom plane");
        var laser = drone.emitter;
        laser.mode = Mode.RING;
        laser.modules.setItem(2, module(Family.COMBAT, 3));
        test.assertTrue(Turret.contacts(drone, owner).isEmpty(), "manual sweep uses fallback angles");
        test.assertValueEqual(laser.request(drone, owner, sky(drone)), Result.AIMING, "Ring start");
        Vec3 first = laser.ring.direction();
        Vec3 normal = null;
        int emitted = 0;
        for (int t = 0; t < 120 && laser.aim > 0; t++) {
            if (t == 21) {
                drone = reload(test, drone);
                laser = drone.emitter;
                test.assertTrue(laser.ring.count == 17 && laser.ring.heading == 31 && laser.ring.tilt == 53,
                        "configuration persisted");
            }
            int before = DroneModule.remaining(laser.combat());
            Vec3 expected = laser.ring.direction();
            laser.advance(drone, owner);
            if (DroneModule.remaining(laser.combat()) == before) continue;
            test.assertTrue(drone.getLookAngle().normalize().dot(expected) > 0.99999, "exact beam heading " + drone.getLookAngle() + " expected " + expected);
            test.assertValueEqual(before - DroneModule.remaining(laser.combat()), UNIT, "one Ring beam");
            if (emitted == 1) normal = first.cross(expected).normalize();
            if (normal != null) test.assertTrue(Math.abs(normal.dot(expected)) < 1E-6, "coplanar sweep");
            emitted++;
        }
        test.assertValueEqual(emitted, 17, "configured count");
        test.assertTrue(laser.aim == 0 && laser.orange == 1200 && drone.getLookAngle().normalize().dot(first) > 0.99999,
                "complete revolution and cooldown");
        laser.orange = 0;
        var last = module(Family.COMBAT, 3);
        last.setDamageValue(247);
        laser.modules.setItem(2, last);
        laser.request(drone, owner, sky(drone));
        for (int i = 0; i < 30 && laser.aim > 0; i++) laser.advance(drone, owner);
        test.assertTrue(last.isEmpty() && laser.aim == 0, "empty after three individual shots");
        test.succeed();
    }

    static void turret(GameTestHelper test) {
        TestArena.requireSpace(test, test.absolutePos(origin(test)), 6, 35);
        var owner = player(test);
        var drone = drone(test, owner);
        var menu = new DroneMenu(1, owner.getInventory(), drone);
        menu.clickMenuButton(owner, DroneMenu.ASSIGN_TURRET);
        test.assertValueEqual(drone.turret.state, Turret.State.NO_GEAR, "needs gear");
        drone.emitter.modules.setItem(2, module(Family.COMBAT, 3));
        var plate = origin(test).south(2).below();
        test.setBlock(plate, Blockdrones.TRIPOD.get());
        test.setBlock(origin(test).south(), Blocks.STONE);
        menu.clickMenuButton(owner, DroneMenu.ASSIGN_TURRET);
        test.assertValueEqual(drone.turret.state, Turret.State.NO_TRIPOD, "hidden plate");
        test.setBlock(origin(test).south(), Blocks.AIR);
        test.setBlock(plate.south(), Blockdrones.TRIPOD.get());
        for (int i = 0; i < 10; i++) drone.turret.tick(drone, owner);
        test.assertValueEqual(drone.turret.allowed, 31, "all modes allowed");
        for (int i = 1; i < 5; i++) menu.clickMenuButton(owner, DroneMenu.MODE_FILTER + i);
        menu.clickMenuButton(owner, DroneMenu.ASSIGN_TURRET);
        test.assertValueEqual(drone.turret.state, Turret.State.DOCKING, "found tripod");
        for (int i = 0; i < 15; i++) {
            drone.travel(Vec3.ZERO);
            drone.turret.tick(drone, owner);
        }
        test.assertTrue(drone.docked() && drone.blockPosition().equals(test.absolutePos(plate.above())), "nearest dock");
        // Keep the spare tripod out of the downward recoil path after choosing the nearest one.
        test.setBlock(plate.south(), Blocks.AIR);
        drone = reload(test, drone);
        test.assertTrue(drone.turret.active() && drone.turret.allowed == 1, "persistent directive and filter");
        var victim = test.spawnWithNoFreeWill(EntityTypes.HUSK, origin(test));
        test.setBlock(origin(test).south(), Blocks.GLASS);
        for (int t = 0; t < 12; t++) drone.turret.tick(drone, owner);
        test.assertTrue(drone.emitter.aim == 0, "no vision through glass");
        test.setBlock(origin(test).south(), Blocks.AIR);
        for (int t = 0; t < 6; t++) drone.turret.tick(drone, owner);
        test.assertTrue(drone.emitter.aim > 0 && drone.emitter.mode == Mode.STANDARD, "automatic allowed mode");
        test.setBlock(plate, Blocks.AIR);
        var before = drone.position();
        for (int t = 0; t < 10; t++) {
            drone.turret.tick(drone, owner);
            drone.emitter.advance(drone, owner);
        }
        for (int t = 0; t < 14; t++) drone.travel(Vec3.ZERO);
        test.assertTrue(drone.turret.state == Turret.State.FREE && victim.getHealth() < 20, "kept firing");
        test.assertTrue(before.distanceTo(drone.position()) > 0.6, "unbraced recoil " + before + " -> " + drone.position());
        drone.emitter.modules.removeItem(2, 1);
        drone.turret.tick(drone, owner);
        test.assertTrue(!drone.turret.active(), "exits on module loss");
        test.succeed();
    }

    static void supplies(GameTestHelper test) {
        var owner = player(test);
        var drone = drone(test, owner);
        var menu = new DroneMenu(1, owner.getInventory(), drone);
        var cargo = drone.power().inventory();
        var worn = module(Family.COMBAT, 3);
        worn.setDamageValue(249);
        drone.emitter.modules.setItem(2, worn);
        drone.turret.allowed = 1;
        var spare = module(Family.COMBAT, 3);
        spare.setDamageValue(27);
        cargo.setItem(1, spare);
        cargo.setItem(2, new ItemStack(Blockdrones.TRIPOD_ITEM.get(), 2));
        var support = origin(test).below(2);
        test.setBlock(support, Blocks.STONE);
        var mount = support.above();
        menu.clickMenuButton(owner, DroneMenu.ASSIGN_TURRET);
        test.assertTrue(drone.emitter.combat() == spare && cargo.getItem(1) == worn, "swap physical module");
        test.assertBlockPresent(Blockdrones.TRIPOD.get(), mount);
        drone.turret.tick(drone, owner);
        test.assertTrue(drone.docked() && cargo.getItem(2).getCount() == 1, "use exactly one tripod");
        menu.clickMenuButton(owner, DroneMenu.ASSIGN_TURRET);
        test.assertTrue(menu.automatic() && menu.turretSelected(), "reselecting TURRET does not clear it");
        menu.clickMenuButton(owner, DroneMenu.CLEAR_DIRECTIVE);
        test.assertTrue(!menu.turretSelected() && !drone.turret.active(), "no directive stops TURRET");
        for (int i = 0; i < 10; i++) drone.turret.tick(drone, owner);
        menu.clickMenuButton(owner, DroneMenu.ASSIGN_TURRET);
        test.assertTrue(drone.turret.active() && cargo.getItem(2).getCount() == 1, "reuse visible dock");
        test.assertTrue(drone.turret.retreat, "escape by default across assignments");
        menu.clickMenuButton(owner, DroneMenu.RETREAT);
        test.assertTrue(!drone.turret.retreat, "owner can opt into holding position");
        drone = reload(test, drone);
        test.assertTrue(!drone.turret.retreat && drone.emitter.combat().getDamageValue() == 27
                && drone.power().inventory().getItem(1).getDamageValue() == 249, "save equipment and choice");
        var oldData = TagValueInput.create(new ProblemReporter.Collector(), test.getLevel().registryAccess(),
                new net.minecraft.nbt.CompoundTag());
        drone.turret.load(oldData, true);
        test.assertTrue(drone.turret.retreat, "older saves without a policy default to escape");
        test.succeed();
    }

    static void watch(GameTestHelper test) {
        var owner = player(test);
        var drone = drone(test, owner);
        var level = test.getLevel();
        var start = test.absolutePos(origin(test).above(96));
        drone.snapTo(start, 135, 0);
        owner.snapTo(start.east(2), 90, 0);
        level.setBlockAndUpdate(start.below(), Blockdrones.TRIPOD.get().defaultBlockState());
        drone.emitter.modules.setItem(2, module(Family.COMBAT, 3));
        var enemy = TestArena.target(test, EntityTypes.HUSK, start.south(5));
        drone.setHealth(2);
        drone.turret.toggle(drone, owner);
        drone.emitter.orange = 900; // Watch even between shots.
        for (int tick = 0; tick < 12; tick++) {
            if (tick == 5) enemy.snapTo(start.south(5).west(2), 0, 0);
            drone.turret.tick(drone, owner);
            double before = drone.getY();
            drone.travel(Vec3.ZERO);
            test.assertTrue(drone.getY() > before, "ascend without waiting for the turn");
            if (tick >= 4) {
                Vec3 sight = enemy.getBoundingBox().getCenter().subtract(drone.lensPivot()).normalize();
                test.assertTrue(drone.getLookAngle().dot(sight) > 0.99, "track visible walker while ascending");
            }
        }
        drone.discard();
        enemy.discard();
        level.removeBlock(start.below(), false);
        test.succeed();
    }

    static void fireDuringEscape(GameTestHelper test) {
        TestArena.requireSpace(test, test.absolutePos(origin(test)), 8, 35);
        var owner = player(test);
        var drone = drone(test, owner);
        var level = test.getLevel();
        var start = test.absolutePos(origin(test).above(88));
        drone.snapTo(start, 135, 0);
        owner.snapTo(start.east(2), 90, 0);
        level.setBlockAndUpdate(start.below(), Blockdrones.TRIPOD.get().defaultBlockState());
        drone.emitter.modules.setItem(2, module(Family.COMBAT, 3));
        var enemy = TestArena.target(test, EntityTypes.HUSK, start.south(5));
        drone.setHealth(2);
        drone.turret.allowed = 2; // Rapid only.
        drone.turret.toggle(drone, owner);
        int shots = 0;
        for (int tick = 0; tick < 45; tick++) {
            drone.travel(Vec3.ZERO);
            drone.turret.tick(drone, owner);
            if (!drone.turret.escaping()) break;
            drone.emitter.tick(level, drone);
            if (drone.emitter.orange == 5) {
                test.assertTrue(drone.getY() > start.getY() && drone.getY() < start.getY() + 5
                        && drone.emitter.mode == Mode.RAPID, "fire an allowed shot during ascent");
                shots++;
            }
        }
        test.assertTrue(shots >= 2 && enemy.getHealth() < 20 && drone.getY() >= start.getY() + 4.99,
                "keep shooting and gain height despite recoil, shots " + shots + " at " + drone.position());
        drone.discard();
        enemy.discard();
        level.removeBlock(start.below(), false);
        test.succeed();
    }

    static void escape(GameTestHelper test) {
        TestArena.requireSpace(test, test.absolutePos(origin(test)), 8, 36);
        var owner = player(test);
        var drone = drone(test, owner);
        var level = test.getLevel();
        var start = test.absolutePos(origin(test).above(48));
        drone.snapTo(start, 0, 0);
        owner.snapTo(start.east(2), 90, 0);
        level.setBlockAndUpdate(start.below(), Blockdrones.TRIPOD.get().defaultBlockState());
        drone.setYRot(137);
        level.setBlockAndUpdate(start.above(2), Blocks.STONE.defaultBlockState());
        for (var dir : Direction.Plane.HORIZONTAL) {
            level.setBlockAndUpdate(start.above(2).relative(dir), Blocks.BEDROCK.defaultBlockState());
        }
        drone.emitter.modules.setItem(2, module(Family.COMBAT, 3));
        drone.power().inventory().setItem(2, module(Family.EXTRACTION, 3));
        var enemy = TestArena.target(test, EntityTypes.HUSK, start.south(5));
        enemy.setOnGround(false); // First tick after spawning, before gravity checks the floor.
        drone.setHealth(2);
        drone.turret.retreat = false;
        drone.turret.toggle(drone, owner);
        drone.turret.tick(drone, owner);
        test.assertTrue(drone.emitter.aim > 0 && !drone.turret.escaping(), "hold when configured");
        drone.turret.retreat = true;
        boolean passed = false;
        for (int i = 0; i < 50 && enemy.isAlive(); i++) {
            drone.travel(Vec3.ZERO);
            double rise = drone.getY() - start.getY();
            if (rise > 1 && rise < 3) {
                passed = true;
                test.assertTrue(drone.facing().x() == -90 && drone.facing().y() % 90 == 0
                        && drone.getX() == start.getX() + 0.5 && drone.getZ() == start.getZ() + 0.5
                        && level.noCollision(drone), "square, centered passage through the shaft");
            }
            drone.turret.tick(drone, owner);
            if (drone.emitter.aim > 0) drone.emitter.advance(drone, owner);
        }
        test.assertTrue(passed, "passed through opening");
        for (var dir : Direction.Plane.HORIZONTAL) level.removeBlock(start.above(2).relative(dir), false);
        test.assertTrue(level.getBlockState(start.above(2)).is(Blocks.COBBLESTONE) && drone.emitter.modules.getItem(0).getDamageValue() == 1,
                "one visible stone cut and a cobblestone seal, real tool wear");
        level.removeBlock(start.above(2), false);
        test.assertTrue(drone.getY() >= start.getY() + 4.99 && !enemy.isAlive(), "elevated one-shot");
        drone.discard();
        enemy.discard();
        level.removeBlock(start.below(), false);
        TestArena.clearDrops(test, start);
        test.succeed();
    }

    static void tunnel(GameTestHelper test) {
        TestArena.requireSpace(test, test.absolutePos(origin(test)), 35, 8);
        var owner = player(test);
        var drone = drone(test, owner);
        var level = test.getLevel();
        var start = test.absolutePos(origin(test).above(72));
        drone.snapTo(start, 47, -18);
        owner.snapTo(start.south(3), 0, 0);
        var dock = start.below();
        level.setBlockAndUpdate(dock, Blockdrones.TRIPOD.get().defaultBlockState());
        var wall = start.east(2);
        for (var pos : BlockPos.betweenClosed(wall.north().below(), wall.south().above())) {
            level.setBlockAndUpdate(pos, Blocks.BEDROCK.defaultBlockState());
        }
        for (int depth = 0; depth < 3; depth++) level.setBlockAndUpdate(wall.east(depth), Blocks.STONE.defaultBlockState());
        // Make the horizontal bore the only route that increases clearance.
        for (var dir : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.UP}) {
            level.setBlockAndUpdate(start.relative(dir), Blocks.BEDROCK.defaultBlockState());
        }
        var enemy = TestArena.target(test, EntityTypes.SKELETON, start.west(6));
        drone.emitter.modules.setItem(2, module(Family.COMBAT, 3));
        drone.power().inventory().setItem(1, module(Family.EXTRACTION, 3));
        drone.setHealth(2);
        drone.turret.toggle(drone, owner);
        boolean passed = false;
        drone.power().inventory().setItem(2, new ItemStack(Items.DIRT, 2));
        int cuts = 0, lastCut = -100;
        for (int i = 0; i < 120; i++) {
            double before = drone.getX();
            drone.travel(Vec3.ZERO);
            double advance = drone.getX() - start.getX() - 0.5;
            if (advance > 1 && advance < 3) {
                passed = true;
                test.assertTrue(drone.facing().x() == 0 && drone.facing().y() == -90
                        && drone.getY() == start.getY() && drone.getZ() == start.getZ() + 0.5
                        && level.noCollision(drone), "face down the bore with no pitch or wall overlap");
            }
            drone.turret.tick(drone, owner);
            if (drone.emitter.green == 4) {
                test.assertTrue(drone.getX() > before && (cuts == 0 || i - lastCut == 4),
                        "cut in motion every four ticks with iron, interval " + (i - lastCut));
                cuts++;
                lastCut = i;
            }
            if (cuts > 0 && advance < 4) test.assertTrue(drone.getX() > before, "no stops between cuts at " + advance);
            drone.emitter.tick(level, drone);
        }
        test.assertTrue(cuts == 3 && drone.emitter.modules.getItem(0).getDamageValue() == 3, "pay for three cuts");
        test.assertTrue(passed && drone.distanceTo(enemy) >= 13.99 && level.getBlockState(wall).is(Blocks.COBBLESTONE)
                && level.isEmptyBlock(wall.east()) && level.isEmptyBlock(wall.east(2))
                && drone.power().inventory().countItem(Items.DIRT) == 2 && drone.power().inventory().countItem(Items.COBBLESTONE) == 0,
                "seal only the entrance with the first drop, wall " + level.getBlockState(wall) + " at " + drone.position());
        drone.discard();
        enemy.discard();
        for (var pos : BlockPos.betweenClosed(start.north().below(), wall.south().above())) level.removeBlock(pos, false);
        TestArena.clearDrops(test, start);
        test.succeed();
    }

    static void longTunnel(GameTestHelper test) {
        TestArena.requireSpace(test, test.absolutePos(origin(test)), 35, 8);
        var owner = player(test);
        var drone = drone(test, owner);
        var level = test.getLevel();
        var start = test.absolutePos(origin(test).above(110));
        drone.snapTo(start, -90, 0);
        owner.snapTo(start.south(3), 0, 0);
        var end = start.east(11);
        for (var pos : BlockPos.betweenClosed(start.north().below(), end.south().above())) {
            if (pos.getZ() != start.getZ() || pos.getY() != start.getY()) {
                level.setBlockAndUpdate(pos, Blocks.BEDROCK.defaultBlockState());
            } else if (pos.getX() >= start.getX() + 2) {
                level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            }
        }
        level.setBlockAndUpdate(start.below(), Blockdrones.TRIPOD.get().defaultBlockState());
        var enemy = TestArena.target(test, EntityTypes.SKELETON, start.west(2));
        drone.emitter.modules.setItem(2, module(Family.COMBAT, 3));
        drone.power().inventory().setItem(1, module(Family.EXTRACTION, 3));
        drone.setHealth(2);
        drone.turret.toggle(drone, owner);
        for (int i = 0; i < 120; i++) {
            drone.travel(Vec3.ZERO);
            drone.turret.tick(drone, owner);
            drone.emitter.tick(level, drone);
        }
        test.assertTrue(level.getBlockState(start.east(2)).is(Blocks.COBBLESTONE)
                && drone.emitter.modules.getItem(0).getDamageValue() == 10
                && level.isEmptyBlock(end) && drone.distanceTo(enemy) >= 13.99,
                "seal before leaving red range and resume cutting, reached " + drone.position());
        drone.discard();
        enemy.discard();
        for (var pos : BlockPos.betweenClosed(start.north().below(), end.south().above())) level.removeBlock(pos, false);
        TestArena.clearDrops(test, start);
        test.succeed();
    }

    static void seal(GameTestHelper test) {
        var owner = player(test);
        var drone = drone(test, owner);
        var level = test.getLevel();
        var entry = test.absolutePos(origin(test).above(80));
        owner.snapTo(entry.east(3), 90, 0);
        drone.snapTo(entry.south(2), 180, 0);
        var seal = new TunnelSeal(drone, entry, null);
        var cargo = drone.power().inventory();
        drone.snapTo(entry.north(3), 0, 0);
        seal.observePassage(drone);
        test.assertTrue(!seal.passed(drone), "a detour past the wall is not passage through it");
        drone.snapTo(entry, 0, 0);
        seal.observePassage(drone);
        test.assertTrue(!seal.passed(drone), "clear the opening before placing");
        drone.snapTo(entry.north(3), 0, 0);
        test.assertTrue(seal.passed(drone), "beyond entrance");
        level.setBlockAndUpdate(entry.below(), Blocks.STONE.defaultBlockState());
        cargo.setItem(1, new ItemStack(Items.TNT));
        cargo.setItem(2, new ItemStack(Items.CHEST));
        seal.aim(drone, owner);
        test.assertTrue(level.isEmptyBlock(entry), "no free blocks or use of explosives or equipment");
        cargo.setItem(3, new ItemStack(Items.DIRT, 2));
        level.removeBlock(entry.below(), false);
        seal.aim(drone, owner);
        test.assertTrue(level.isEmptyBlock(entry), "no unsupported placement");
        level.setBlockAndUpdate(entry.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(entry.north(), Blocks.GLASS.defaultBlockState());
        seal.aim(drone, owner);
        test.assertTrue(level.isEmptyBlock(entry), "no placement behind glass");
        level.removeBlock(entry.north(), false);
        var occupant = TestArena.target(test, EntityTypes.HUSK, entry);
        seal.aim(drone, owner);
        test.assertTrue(level.isEmptyBlock(entry), "do not wall in an occupant");
        occupant.discard();
        DroneGameTests.deniedBuilder = drone;
        try {
            seal.aim(drone, owner);
        } finally {
            DroneGameTests.deniedBuilder = null;
        }
        test.assertTrue(level.isEmptyBlock(entry) && cargo.countItem(Items.DIRT) == 2, "rollback on placement veto");
        seal.aim(drone, owner);
        test.assertTrue(level.getBlockState(entry).is(Blocks.DIRT) && cargo.countItem(Items.DIRT) == 1
                && cargo.countItem(Items.TNT) == 1 && cargo.countItem(Items.CHEST) == 1, "spend exactly one backup");
        level.removeBlock(entry, false);
        level.removeBlock(entry.below(), false);
        drone.discard();
        test.succeed();
    }

    static void route(GameTestHelper test) {
        var owner = player(test);
        var drone = drone(test, owner);
        var level = test.getLevel();
        var start = test.absolutePos(origin(test).above(60));
        drone.snapTo(start, 0, 0);
        owner.snapTo(start.east(2), 90, 0);
        var dock = start.below();
        level.setBlockAndUpdate(dock, Blockdrones.TRIPOD.get().defaultBlockState());
        var wall = start.north(3);
        for (var pos : BlockPos.betweenClosed(wall.west(2).below(2), wall.east(2).above(2))) {
            level.setBlockAndUpdate(pos, Blocks.BEDROCK.defaultBlockState());
        }
        var enemy = TestArena.target(test, EntityTypes.SKELETON, start.south(6));
        drone.emitter.modules.setItem(2, module(Family.COMBAT, 3));
        drone.setHealth(2);
        drone.turret.toggle(drone, owner);
        drone.emitter.orange = 900;
        for (int i = 0; i < 120; i++) {
            drone.travel(Vec3.ZERO);
            drone.turret.tick(drone, owner);
        }
        test.assertTrue(drone.distanceTo(enemy) >= 13.99 && !drone.docked()
                && drone.turret.active() && !drone.turret.escaping(), "route away from ranged enemy during cooldown");
        test.assertTrue(level.getBlockState(wall).is(Blocks.BEDROCK), "unbreakable wall intact");
        enemy.discard();
        drone.discard();
        level.removeBlock(dock, false);
        for (var pos : BlockPos.betweenClosed(wall.west(2).below(2), wall.east(2).above(2))) {
            level.removeBlock(pos, false);
        }
        test.succeed();
    }

    private static void startRing(GameTestHelper test, DroneEntity drone, ServerPlayer owner,
                                  List<LivingEntity> enemies) {
        var contacts = Turret.contacts(drone, owner);
        for (var enemy : enemies) {
            test.assertTrue(test.getLevel().getEntity(enemy.getUUID()) == enemy,
                    "Ring target tracked at " + enemy.blockPosition());
            test.assertTrue(contacts.contains(enemy), "Ring target visible at " + enemy.blockPosition());
        }
        test.assertTrue(contacts.size() == 4, "exactly four Ring targets, got " + contacts.size());
        drone.turret.toggle(drone, owner);
    }

    static void ringPlane(GameTestHelper test) {
        var owner = player(test);
        var drone = drone(test, owner);
        var level = test.getLevel();
        var start = ringStand(test);
        drone.snapTo(start, 0, 0);
        owner.snapTo(start.east(2).south(2), 90, 0);
        level.setBlockAndUpdate(start.below(), Blockdrones.TRIPOD.get().defaultBlockState());
        drone.emitter.modules.setItem(2, module(Family.COMBAT, 3));
        var enemies = new ArrayList<LivingEntity>();
        var pedestal = start.east(4).above(2);
        level.setBlockAndUpdate(pedestal, Blocks.BEDROCK.defaultBlockState());
        for (var pos : new BlockPos[]{start.north(5), start.south(5), start.east(4).above(3), start.west(4).below(3)}) {
            enemies.add(test.spawnWithNoFreeWill(EntityTypes.ZOMBIE, test.relativePos(pos)));
        }
        startRing(test, drone, owner, enemies);
        for (int t = 0; t < 60; t++) {
            drone.turret.tick(drone, owner);
            if (drone.emitter.aim > 0) drone.emitter.advance(drone, owner);
            if (t == 13) {
                var heading = drone.emitter.ring.direction();
                var hit = enemies.stream().filter(e -> !e.isAlive()).findFirst();
                test.assertTrue(hit.isPresent() && enemies.stream().anyMatch(e -> e.isAlive())
                        && drone.emitter.mode == Mode.RING && drone.emitter.aim > 0, "reload partway through a live sweep");
                drone = reload(test, drone);
                test.assertTrue(heading.distanceToSqr(drone.emitter.ring.direction()) < 1E-10, "keep fitted plane and progress");
                test.assertTrue(!drone.emitter.ring.reserveHit(hit.orElseThrow().getUUID()), "keep pre-reload hits");
            }
        }
        test.assertTrue(drone.emitter.mode == Mode.RING && drone.emitter.ring.tilt == 0
                && enemies.stream().noneMatch(e -> e.isAlive()), "one fitted sweep at three heights, preserve fallback");
        test.assertTrue(drone.emitter.aim == 0 && drone.emitter.ring.complete()
                && drone.emitter.combat().getDamageValue() == 24 && drone.emitter.orange == 1200,
                "one complete paid tilted sweep across reload, last result " + drone.emitter.last);
        level.removeBlock(pedestal, false);
        enemies.forEach(net.minecraft.world.entity.Entity::discard);
        drone.discard();
        level.removeBlock(start.below(), false);
        test.succeed();
    }

    static void ringDamage(GameTestHelper test) {
        var owner = player(test);
        var drone = drone(test, owner);
        var level = test.getLevel();
        var start = ringStand(test);
        drone.snapTo(start, 0, 0);
        owner.snapTo(start.east(2).south(2), 90, 0);
        level.setBlockAndUpdate(start.below(), Blockdrones.TRIPOD.get().defaultBlockState());
        drone.emitter.modules.setItem(2, module(Family.COMBAT, 3));
        var enemies = new ArrayList<LivingEntity>();
        for (var dir : Direction.Plane.HORIZONTAL) {
            var pos = start.relative(dir, 4);
            enemies.add(test.spawnWithNoFreeWill(EntityTypes.ZOMBIE, test.relativePos(pos)));
        }
        startRing(test, drone, owner, enemies);
        for (int i = 0; i < 45; i++) {
            drone.turret.tick(drone, owner);
            if (drone.emitter.aim > 0) drone.emitter.advance(drone, owner);
        }
        test.assertTrue(drone.emitter.mode == Mode.RING && drone.emitter.orange == 1200
                && enemies.stream().noneMatch(e -> e.isAlive()), "single sweep clears four zombies");
        test.assertTrue(drone.emitter.aim == 0 && drone.emitter.ring.complete(), "level sweep completed");
        test.assertTrue(drone.getHealth() == 10 && drone.emitter.combat().getDamageValue() == 24,
                "Ring costs, wear " + drone.emitter.combat().getDamageValue() + " last result " + drone.emitter.last);
        var ring = drone.emitter.ring;
        test.assertTrue(!ring.reserveHit(enemies.getFirst().getUUID()), "no repeated damage");
        test.assertTrue(ring.reserveHit(java.util.UUID.randomUUID()) && ring.reserveHit(java.util.UUID.randomUUID())
                && !ring.reserveHit(java.util.UUID.randomUUID()), "144 HP direct budget");
        drone = reload(test, drone);
        test.assertValueEqual(drone.emitter.orange, 1200, "Ring cooldown preserved");
        enemies.forEach(net.minecraft.world.entity.Entity::discard);
        drone.discard();
        level.removeBlock(start.below(), false);
        test.succeed();
    }

    static void targeting(GameTestHelper test) {
        // Start at local Z 13 so the husk five blocks south is always in the next chunk.
        // Keep both lanes and the full Standard beam inside call_range (32 x 76).
        var base = new BlockPos(16, 4, 12);
        var origin = base.south(Math.floorMod(13 - test.absolutePos(base).getZ(), 16));
        var stand = test.absolutePos(origin);
        var level = test.getLevel();
        // Block access can precede entity tracking. Wait only for the fixture,
        // never retry acquisition or a shot.
        test.startSequence().thenWaitUntil(() -> {
            for (var pos : new BlockPos[]{stand, stand.east(11), stand.south(5)}) {
                test.assertTrue(level.isPositionEntityTicking(pos), "turret lane ticking at " + pos);
            }
        }).thenExecute(() -> checkTargeting(test, origin)).thenSucceed();
    }

    private static void checkTargeting(GameTestHelper test, BlockPos origin) {
        var owner = player(test);
        var drone = drone(test, owner);
        var stranger = (ServerPlayer) test.makeMockServerPlayer(GameType.SURVIVAL);
        stranger.snapTo(test.absolutePos(origin(test).west(2)), 0, 0);
        test.assertTrue(!Turret.hostile(drone, owner, owner) && Turret.hostile(drone, owner, stranger), "survival PvP");
        test.assertTrue(!Turret.hostile(drone, owner, player(test)), "creative spared");
        test.assertTrue(!Turret.hostile(drone, owner, test.makeMockServerPlayer(GameType.ADVENTURE)), "adventure spared");
        test.assertTrue(!Turret.hostile(drone, owner, test.makeMockServerPlayer(GameType.SPECTATOR)), "spectator spared");
        var menu = new DroneMenu(2, owner.getInventory(), drone);
        test.assertTrue(!menu.clickMenuButton(stranger, DroneMenu.ASSIGN_TURRET)
                && !menu.clickMenuButton(stranger, DroneMenu.CLEAR_DIRECTIVE)
                && !menu.clickMenuButton(stranger, DroneMenu.MODE_FILTER)
                && !menu.clickMenuButton(stranger, DroneMenu.settings(99, 0, 90)), "owner controls only");
        var friend = new DroneEntity(Blockdrones.DRONE.get(), test.getLevel());
        friend.initializeOwner(owner.getUUID());
        var foreign = new DroneEntity(Blockdrones.DRONE.get(), test.getLevel());
        foreign.initializeOwner(stranger.getUUID());
        test.assertTrue(!Turret.hostile(drone, owner, friend) && Turret.hostile(drone, owner, foreign), "ownership");
        var passive = test.spawnWithNoFreeWill(EntityTypes.COW, origin(test).west());
        test.assertTrue(!Turret.hostile(drone, owner, passive), "passive spared");
        passive.discard();

        drone.snapTo(test.absolutePos(origin), -90, 0);
        var level = test.getLevel();
        var lane = new LaserRay(drone.lensPivot(), drone.lensPivot().add(0, 0, LaserRay.ORANGE + 1));
        test.assertTrue(lane.loaded(level, 5), "loaded Standard lane including spread and blast margin");
        level.setBlockAndUpdate(drone.blockPosition().below(), Blockdrones.TRIPOD.get().defaultBlockState());
        drone.emitter.modules.setItem(2, module(Family.COMBAT, 3));
        drone.turret.toggle(drone, owner);
        foreign.snapTo(drone.blockPosition().east(11), 0, 0);
        test.assertTrue(level.addFreshEntity(foreign) && level.getEntity(foreign.getUUID()) == foreign,
                "foreign drone tracked outside range");
        drone.turret.tick(drone, owner);
        test.assertTrue(drone.turret.active() && drone.emitter.aim == 0, "range");
        foreign.snapTo(drone.blockPosition().east(10), 0, 0);
        for (int i = 0; i < 5; i++) drone.turret.tick(drone, owner);
        test.assertTrue(drone.emitter.aim > 0, "ten-block boundary");
        friend.snapTo(drone.blockPosition().east(4), 0, 0);
        test.assertTrue(level.addFreshEntity(friend), "friendly drone");
        drone.emitter.advance(drone, owner);
        test.assertTrue(drone.emitter.aim == 0 && drone.emitter.orange == 0, "ally entered line");
        friend.discard();
        foreign.snapTo(drone.blockPosition().east(2), 0, 0);
        var attacker = test.spawnWithNoFreeWill(EntityTypes.HUSK, origin.south(5));
        attacker.setTarget(drone);
        var contacts = Turret.contacts(drone, owner);
        test.assertTrue(level.getEntity(attacker.getUUID()) == attacker && attacker.getTarget() == drone,
                "cross-chunk attacker tracked and targeting turret");
        test.assertTrue(contacts.size() == 2 && contacts.contains(foreign) && contacts.contains(attacker),
                "both threats visible before priority scan");
        drone.turret.allowed = 1;
        int charge = DroneModule.remaining(drone.emitter.combat());
        for (int i = 0; i < 6; i++) drone.turret.tick(drone, owner);
        test.assertTrue(drone.emitter.mode == Mode.STANDARD && drone.emitter.aim == 10,
                "start ten-tick Standard charge after ally clears");
        for (int i = 1; i < Mode.STANDARD.aim; i++) drone.emitter.advance(drone, owner);
        var direction = attacker.getBoundingBox().getCenter().subtract(drone.lensPivot()).normalize();
        test.assertTrue(drone.emitter.aim == 1 && drone.getLookAngle().dot(direction) > 0.99,
                "aim at farther attacker before emission");
        drone.emitter.advance(drone, owner);
        test.assertTrue(drone.emitter.last == Result.FIRED && drone.emitter.orange == Mode.STANDARD.cooldown
                && charge - DroneModule.remaining(drone.emitter.combat()) == Mode.STANDARD.cost(drone.emitter.combat()),
                "one paid Standard shot, got " + drone.emitter.last);
        test.assertTrue(attacker.getHealth() < 20 && foreign.getHealth() == 10, "prioritize active attacker");
        drone.turret.toggle(drone, owner);
        test.assertTrue(!drone.turret.active(), "owner can stop directive");
        attacker.discard();
        foreign.discard();
        level.removeBlock(drone.blockPosition().below(), false);
        drone.discard();
    }

    static void safety(GameTestHelper test) {
        var owner = player(test);
        var drone = drone(test, owner);
        drone.armor().setItem(0, new ItemStack(Blockdrones.ARMOR.get(6).get()));
        var laser = drone.emitter;
        var stack = module(Family.COMBAT, 3);
        laser.modules.setItem(2, stack);
        laser.mode = Mode.CANNON;
        drone.setHealth(2);
        test.assertValueEqual(laser.request(drone, owner, sky(drone)), Result.UNSAFE, "lethal refusal");
        drone.setHealth(3);
        test.assertValueEqual(laser.request(drone, owner, sky(drone)), Result.AIMING, "safe charge");
        for (int i = 0; i < 99; i++) laser.advance(drone, owner);
        drone.updateDataBeforeSync();
        test.assertTrue(drone.chargeProgress() > 0.9F, "charging");
        drone.setHealth(1);
        laser.advance(drone, owner);
        drone.updateDataBeforeSync();
        test.assertValueEqual(laser.last, Result.UNSAFE, "health fell before emission");
        test.assertTrue(drone.chargeEnd() == 0 && laser.aim == 0 && laser.orange == 0
                && DroneModule.remaining(stack) == 250 * UNIT && drone.getHealth() == 1, "free refusal");
        laser.mode = Mode.RAPID;
        test.assertValueEqual(laser.readiness(drone), Result.READY, "other modes safe");
        test.succeed();
    }

    static void charge(GameTestHelper test) {
        var owner = player(test);
        var drone = drone(test, owner);
        var laser = drone.emitter;
        laser.mode = Mode.RAPID;
        test.assertValueEqual(laser.request(drone, owner, target(test)), Result.MISSING, "no tool");
        var stack = module(Family.COMBAT, 3);
        stack.setDamageValue(249);
        laser.modules.setItem(2, stack);
        drone.shutDown();
        test.assertValueEqual(laser.request(drone, owner, target(test)), Result.POWER, "off");
        drone.setPowered(true);
        test.assertValueEqual(laser.request(drone, player(test), target(test)), Result.NEAR, "other owner");
        laser.mode = Mode.STANDARD;
        test.assertValueEqual(laser.request(drone, owner, target(test)), Result.WORN, "insufficient");
        test.assertValueEqual(DroneModule.remaining(stack), UNIT, "rejected cost");
        laser.mode = Mode.RAPID;
        laser.request(drone, owner, target(test));
        laser.modules.removeItem(2, 1);
        test.assertValueEqual(laser.aim, 0, "removed module");
        stack = module(Family.COMBAT, 3);
        stack.setDamageValue(248);
        laser.modules.setItem(2, stack);
        for (int i = 0; i < 4; i++) DroneModule.spend(stack, 2 * UNIT / 5);
        laser.request(drone, owner, target(test));
        laser.advance(drone, owner);
        laser.green = 8;
        laser.orange = 4;
        var restored = reload(test, drone);
        var saved = restored.emitter;
        test.assertTrue(saved.aim == 4 && saved.orange == 4 && saved.green == 8 && saved.mode == Mode.RAPID,
                "charge persistence");
        test.assertValueEqual(DroneModule.remaining(saved.modules.getItem(2)), 2 * UNIT / 5, "rapid fraction");
        // A save from the first balance pass can have more than five ticks left on both timers.
        saved.aim = 9;
        saved.orange = 7;
        var previous = reload(test, restored);
        test.assertTrue(previous.emitter.aim == 9 && previous.emitter.orange == 7, "original Rapid charge");
        var worn = previous.emitter.modules.getItem(2);
        previous.shutDown();
        test.assertValueEqual(previous.emitter.aim, 0, "off cancellation");
        DroneModule.spend(worn, 2 * UNIT / 5);
        test.assertTrue(worn.isEmpty(), "last rapid use");
        test.succeed();
    }

    private static int crater(GameTestHelper test, Runnable shot) {
        var cube = BlockPos.betweenClosed(0, 1, 0, 4, 3, 4);
        for (var pos : cube) test.setBlock(pos, Blocks.DIRT);
        shot.run();
        int removed = 0;
        for (var pos : cube) if (test.getBlockState(pos).isAir()) removed++;
        return removed;
    }

    static void terrain(GameTestHelper test) {
        var level = test.getLevel();
        var owner = player(test);
        var drone = drone(test, owner);
        var point = Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 4, 2)));
        var tnt = new PrimedTnt(level, point.x, point.y, point.z, null) {
            void detonate() {
                setPos(point.x, point.y - getBbHeight() * 0.0625, point.z);
                explode();
            }
        };
        for (int trial = 0; trial < 4; trial++) {
            int control = crater(test, tnt::detonate);
            for (var mode : new Mode[]{Mode.STANDARD, Mode.RAPID, Mode.CLUSTER, Mode.CANNON}) {
                int removed = crater(test, () -> {
                    for (int beam = 0; beam < mode.beams; beam++) {
                        Vec3 offset = mode == Mode.CLUSTER
                                ? new Vec3(Math.cos(beam), 0, Math.sin(beam)).scale(1.3) : Vec3.ZERO;
                        LaserCombat.explode(level, drone, owner, mode, point.add(offset));
                    }
                });
                System.out.println("Laser crater " + mode + " " + removed + " vs TNT " + control);
                if (mode == Mode.CANNON) {
                    test.assertValueEqual(mode.radius, 4F, "vanilla TNT power");
                    test.assertTrue(Math.abs(removed - control) <= 6, "TNT crater parity");
                } else {
                    test.assertTrue(removed < control, "TNT comparison " + mode);
                }
                // Original dirt fixture ranges were 13-14, 5, 26-28 and 34-39 respectively.
                boolean rebalanced = switch (mode) {
                    case STANDARD -> removed < 13;
                    case RAPID -> removed < 5;
                    case CLUSTER, RING -> removed < 26;
                    case CANNON -> removed > 65;
                    case HARVEST -> throw new AssertionError("green shot in blast test");
                };
                test.assertTrue(removed > 0 && rebalanced, "terrain balance " + mode + " removed " + removed);
            }
        }
        test.succeed();
    }

    static void protectedTerrain(GameTestHelper test) {
        var owner = player(test);
        var drone = drone(test, owner);
        test.setBlock(targetCell(test), Blocks.DIRT);
        test.assertValueEqual(harvestAfterTurn(drone, owner, target(test)), Result.PROTECTED, "harvest");
        LaserCombat.explode(test.getLevel(), drone, owner, Mode.CANNON, target(test).getLocation());
        test.assertBlockPresent(Blocks.DIRT, targetCell(test));
        test.succeed();
    }
}
