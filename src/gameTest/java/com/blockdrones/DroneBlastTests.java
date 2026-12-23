package com.blockdrones;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.ExplosionEvent;

@EventBusSubscriber(modid = Blockdrones.MOD_ID)
public final class DroneBlastTests {
    private static final BlockPos CENTER = new BlockPos(2, 1, 2);
    private static final Map<DroneEntity, List<Blast>> WATCHED = new WeakHashMap<>();

    record Blast(int tick, float radius, Vec3 center) {}

    static List<Blast> watch(DroneEntity drone) {
        var events = new ArrayList<Blast>();
        WATCHED.put(drone, events);
        return events;
    }

    @SubscribeEvent
    static void observe(ExplosionEvent.Detonate event) {
        var explosion = event.getExplosion();
        if (explosion.getDirectSourceEntity() instanceof DroneEntity drone) {
            var events = WATCHED.get(drone);
            if (events != null) {
                events.add(new Blast(explosion.level().getServer().getTickCount(), explosion.radius(), explosion.center()));
            }
        }
    }

    static void cargo(GameTestHelper test) {
        var inventory = new SimpleContainer(DronePower.SLOTS);
        test.assertValueEqual(DroneBlasts.consumeExplosives(inventory), 0.5F, "empty blast");
        inventory.setItem(0, new ItemStack(Items.GUNPOWDER, 3));
        test.assertValueEqual(DroneBlasts.consumeExplosives(inventory), 0.6875F, "partial charge");
        inventory.setItem(0, new ItemStack(Items.GUNPOWDER, 2));
        inventory.setItem(5, new ItemStack(Items.GUNPOWDER, 6));
        inventory.setItem(17, new ItemStack(Items.TNT));
        test.assertValueEqual(DroneBlasts.consumeExplosives(inventory), 1F, "mixed cap");
        test.assertValueEqual(inventory.countItem(Items.GUNPOWDER), 4, "powder remaining");
        test.assertValueEqual(inventory.countItem(Items.TNT), 0, "TNT priority");

        floor(test, Blocks.OBSIDIAN);
        test.setBlock(CENTER.east(), Blocks.GLASS);
        test.setBlock(CENTER.west(), Blocks.DIRT);
        var drone = test.spawn(Blockdrones.DRONE.get(), CENTER);
        var blasts = watch(drone);
        var cargo = drone.power().inventory();
        cargo.setItem(0, new ItemStack(Items.GUNPOWDER, 9));
        cargo.setItem(1, new ItemStack(Items.TNT));
        cargo.setItem(2, new ItemStack(Items.TNT, 8));
        cargo.setItem(17, new ItemStack(Items.DIAMOND, 5));
        drone.power().chest.setItem(0, new ItemStack(Items.CHEST));
        cargo.setItem(35, new ItemStack(Items.EMERALD, 2));
        test.hurt(drone, drone.damageSources().generic(), 20F);
        test.assertTrue(blasts.isEmpty(), "Explosion inside damage processing");
        test.assertItemEntityNotPresent(Items.DIAMOND);
        test.succeedWhen(() -> {
            test.assertTrue(drone.isRemoved(), "Waiting for the death animation");
            test.assertValueEqual(blasts.size(), 1, "death blast count");
            test.assertValueEqual(blasts.getFirst().radius(), 3F, "blast radius");
            test.assertTrue(cargo.isEmpty(), "Retained inventory");
            test.assertItemEntityCountIs(Items.TNT, CENTER, 3, 7);
            test.assertItemEntityCountIs(Items.GUNPOWDER, CENTER, 3, 9);
            test.assertItemEntityCountIs(Items.DIAMOND, CENTER, 3, 5);
            test.assertItemEntityCountIs(Items.CHEST, CENTER, 3, 1);
            test.assertItemEntityCountIs(Items.EMERALD, CENTER, 3, 2);
            test.assertBlockPresent(Blocks.OBSIDIAN, CENTER.below());
            test.assertBlockNotPresent(Blocks.GLASS, CENTER.east());
            test.assertBlockNotPresent(Blocks.DIRT, CENTER.west());
            test.assertBlockNotPresent(Blocks.FIRE, CENTER);
        });
    }

    static void damage(GameTestHelper test) {
        damage(test, true);
    }

    static void protectedTerrain(GameTestHelper test) {
        damage(test, false);
    }

    private static void damage(GameTestHelper test, boolean griefing) {
        floor(test, Blocks.OBSIDIAN);
        var level = test.getLevel();
        test.assertValueEqual(level.getGameRules().get(GameRules.MOB_GRIEFING), griefing, "mob griefing");
        var origin = CENTER.west();
        var center = Vec3.atCenterOf(test.absolutePos(origin));
        var target = test.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, CENTER.east());
        var creeper = EntityTypes.CREEPER.create(level, EntitySpawnReason.TRIGGERED);
        var vanilla = new ExplosionDamageCalculator();
        var reference = new ServerExplosion(level, creeper, null, vanilla, center, 3, false,
                Explosion.BlockInteraction.DESTROY_WITH_DECAY);
        float full = vanilla.getEntityDamageAmount(reference, target, ServerExplosion.getSeenPercent(center, target));
        float health = target.getHealth();
        var drone = test.spawn(Blockdrones.DRONE.get(), origin);
        if (!griefing) {
            drone.power().inventory().addItem(new ItemStack(Items.TNT, 2));
        }
        test.setBlock(origin.west(), Blocks.GLASS);
        drone.kill(level);
        test.succeedWhen(() -> {
            float expected = griefing ? full / 2 : full;
            test.assertTrue(Math.abs(health - target.getHealth() - expected) < 0.001F, "Creeper damage scaling");
            if (griefing) {
                test.assertBlockNotPresent(Blocks.GLASS, origin.west());
            } else {
                test.assertBlockPresent(Blocks.GLASS, origin.west());
            }
        });
    }

    static void chain(GameTestHelper test) {
        var level = test.getLevel();
        var owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "blast-owner"));
        owner.setPermanentlyInvulnerable(false);
        owner.snapTo(test.absolutePos(CENTER.north(2)), 0, 0);
        level.addNewPlayer(owner);
        owner.setGameMode(GameType.SURVIVAL);
        owner.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        var drone = new DroneEntity(Blockdrones.DRONE.get(), level);
        drone.initializeOwner(owner.getUUID());
        drone.snapTo(test.absolutePos(CENTER), 0, 0);
        test.assertTrue(level.addFreshEntity(drone), "Missing drone");
        var neighbor = test.spawn(Blockdrones.DRONE.get(), CENTER.east());
        var first = watch(drone);
        var second = watch(neighbor);
        drone.power().inventory().addItem(new ItemStack(Items.TNT));
        drone.kill(level);
        test.succeedWhen(() -> {
            test.assertValueEqual(first.size(), 1, "initial detonation");
            test.assertValueEqual(second.size(), 1, "secondary detonation");
            test.assertValueEqual(first.getFirst().radius(), 3F, "TNT blast radius");
            test.assertValueEqual(second.getFirst().radius(), 3F, "empty blast radius");
            test.assertTrue(owner.getHealth() < owner.getMaxHealth(), "Owner was immune");
            test.assertTrue(owner.getDeltaMovement().lengthSqr() > 0, "Missing owner knockback");
            level.removePlayerImmediately(owner, Entity.RemovalReason.DISCARDED);
        });
    }

    static void reload(GameTestHelper test) {
        var level = test.getLevel();
        floor(test, Blocks.OBSIDIAN);
        var drone = test.spawn(Blockdrones.DRONE.get(), CENTER);
        var center = drone.getBoundingBox().getCenter();
        drone.power().inventory().addItem(new ItemStack(Items.GUNPOWDER, 5));
        drone.power().inventory().addItem(new ItemStack(Items.GOLD_INGOT, 3));
        var original = watch(drone);
        drone.kill(level);
        var pending = reloadDrone(test, drone);
        var blasts = watch(pending);
        test.runAfterDelay(8, () -> {
            test.assertTrue(original.isEmpty(), "Unloaded entity detonated");
            test.assertValueEqual(blasts.size(), 1, "saved pending blast");
            test.assertValueEqual(blasts.getFirst().center(), center, "death position");
            test.assertValueEqual(blasts.getFirst().radius(), 3F, "restored blast radius");
            var spent = reloadDrone(test, pending);
            var repeats = watch(spent);
            test.succeedWhen(() -> {
                test.assertTrue(spent.isRemoved(), "Waiting for removal");
                test.assertTrue(repeats.isEmpty(), "Spent blast repeated");
                test.assertItemEntityCountIs(Items.GOLD_INGOT, CENTER, 3, 3);
                test.assertItemEntityNotPresent(Items.GUNPOWDER);
            });
        });
    }

    private static void floor(GameTestHelper test, Block block) {
        // Keep vanilla item scatter inside the fixture through the death animation.
        for (var pos : BlockPos.betweenClosed(0, 0, 0, 4, 0, 4)) {
            test.setBlock(pos, block);
        }
    }

    private static DroneEntity reloadDrone(GameTestHelper test, DroneEntity drone) {
        var level = test.getLevel();
        var errors = new ProblemReporter.Collector();
        var output = TagValueOutput.createWithContext(errors, level.registryAccess());
        test.assertTrue(drone.save(output), "Could not save dying drone");
        drone.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        var restored = Blockdrones.DRONE.get().create(level, EntitySpawnReason.LOAD);
        restored.load(TagValueInput.create(errors, level.registryAccess(), output.buildResult()));
        test.assertTrue(errors.isEmpty(), errors.getReport());
        test.assertTrue(level.addFreshEntity(restored), "Could not restore dying drone");
        return restored;
    }

    static void fall(GameTestHelper test) {
        test.setBlock(CENTER.below(), Blocks.STONE);
        var drone = test.spawn(Blockdrones.DRONE.get(), CENTER.above(5));
        drone.setHealth(1F);
        var blasts = watch(drone);
        test.succeedWhen(() -> {
            test.assertTrue(drone.isDeadOrDying(), "Fall was not lethal");
            test.assertValueEqual(blasts.size(), 1, "fall death blast");
            test.assertValueEqual(blasts.getFirst().center(), Vec3.atCenterOf(test.absolutePos(CENTER)), "impact");
        });
    }

    static void cluster(GameTestHelper test) {
        // Let the other fixtures finish before timing the entire server tick.
        test.runAfterDelay(45, () -> {
            var server = test.getLevel().getServer();
            var logs = new ArrayList<List<Blast>>();
            for (var pos : BlockPos.betweenClosed(0, 1, 0, 4, 4, 4)) {
                var drone = test.spawn(Blockdrones.DRONE.get(), pos);
                logs.add(watch(drone));
                drone.power().inventory().addItem(new ItemStack(Items.TNT, 2));
                drone.kill(test.getLevel());
            }
            test.runAfterDelay(60, () -> {
                var counts = new HashMap<Integer, Integer>();
                for (var events : logs) {
                    test.assertValueEqual(events.size(), 1, "blast per drone");
                    counts.merge(events.getFirst().tick(), 1, Integer::sum);
                }
                long peak = 0;
                for (var entry : counts.entrySet()) {
                    test.assertTrue(entry.getValue() <= DroneBlasts.PER_TICK, "Exceeded server blast budget");
                    peak = Math.max(peak, server.getTickTimesNanos()[entry.getKey() % 100]);
                }
                LogUtils.getLogger().info("Cluster: {} deaths, {} blast ticks, peak whole tick {} ms",
                        logs.size(), counts.size(), peak / 1_000_000.0);
                test.succeed();
            });
        });
    }
}
