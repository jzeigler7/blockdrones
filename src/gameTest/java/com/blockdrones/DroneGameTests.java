package com.blockdrones;

import java.util.UUID;
import java.util.function.Consumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = Blockdrones.MOD_ID)
public final class DroneGameTests {
    private static final BlockPos CENTER = new BlockPos(2, 1, 2);

    static DroneEntity deniedBuilder;

    @SubscribeEvent
    static void denyPlacement(BlockEvent.EntityPlaceEvent event) {
        if (deniedBuilder != null && event.getEntity() == deniedBuilder) event.setCanceled(true);
    }

    @SubscribeEvent
    static void registerTests(RegisterEvent event) {
        register(event, "drone_spawn", DroneGameTests::spawn);
        register(event, "drone_persistence", DroneGameTests::persistence);
        register(event, "drone_collision", DroneGameTests::collision);
        register(event, "drone_player_contact", DroneContactTest::run);
        register(event, "drone_fall", DroneGameTests::fall);
        register(event, "drone_water", DroneGameTests::water);
        register(event, "drone_controls", DronePowerTests::controls);
        register(event, "drone_roster", DronePowerTests::roster);
        register(event, "squad_dispatch", SquadTests::dispatch);
        register(event, "squad_harvest", SquadTests::harvest);
        register(event, "squad_owners", SquadTests::twoOwners);
        register(event, "squad_pursuit", SquadTests::pursuit);
        register(event, "squad_controls", SquadTests::controls);
        register(event, "squad_actions", SquadTests::actions);
        register(event, "squad_cover", SquadTests::cover);
        register(event, "squad_box", SquadTests::box);
        register(event, "squad_recycle", SquadTests::recycle);
        register(event, "squad_wallfaces", SquadTests::wallFaces);
        register(event, "squad_crew", SquadTests::crew);
        register(event, "squad_obstacles", SquadTests::obstacles);
        register(event, "squad_reform", SquadTests::reform);
        register(event, "squad_paint", SquadTests::paint);
        register(event, "squad_priority", SquadTests::priority);
        register(event, "squad_rapid", SquadTests::rapid);
        register(event, "squad_volley", SquadTests::volley);
        register(event, "squad_held", SquadTests::held);
        register(event, "squad_cannon", SquadTests::cannon);
        register(event, "squad_carrots", SquadTests::carrots);
        register(event, "squad_field", SquadTests::field);
        register(event, "reinforce_wall", SquadTests::reinforceWall);
        register(event, "reinforce_log", SquadTests::reinforceLog);
        register(event, "obscured_pickup", SquadTests::obscuredPickup);
        register(event, "cleanup_crew", SquadTests::cleanupCrew);
        register(event, "wide_recycle", SquadTests::wideRecycle);
        register(event, "blocked_farmer", SquadTests::blockedFarmer);
        register(event, "four_farmers", SquadTests::fourFarmers);
        register(event, "pickup_range", SquadTests::pickupRange);
        register(event, "flight_facing", SquadTests::flightFacing);
        register(event, "reinforce_farm", SquadTests::reinforceFarm);
        register(event, "squad_stride", SquadTests::stride);
        register(event, "squad_panel", SquadTests::panel);
        register(event, "squad_armr", SquadTests::armr);
        register(event, "squad_capacity", SquadTests::capacity);
        register(event, "squad_plant", SquadTests::plant);
        register(event, "squad_log", SquadTests::log);
        register(event, "follow_orders", FollowTests::orders);
        register(event, "follow_call", FollowTests::call);
        register(event, "follow_formation", FollowTests::formation);
        register(event, "follow_detour", FollowTests::detour);
        register(event, "follow_armor", FollowTests::armor);
        register(event, "follow_passage", FollowTests::passage);
        register(event, "follow_corners", FollowTests::corners);
        register(event, "follow_forks", FollowTests::forks);
        register(event, "follow_access", FollowTests::access);
        register(event, "follow_shaft", FollowTests::shaft);
        register(event, "follow_stairs", FollowTests::stairs);
        register(event, "follow_stair_return", FollowTests::stairReturn);
        register(event, "follow_hundred", FollowTests::hundred);
        register(event, "follow_sweep", FollowTests::sweep);
        register(event, "drone_fuel", DronePowerTests::fuel);
        register(event, "drone_power_save", DronePowerTests::save);
        register(event, "drone_flight", DronePowerTests::flight);
        register(event, "drone_exhaustion", DronePowerTests::exhaustion);
        register(event, "drone_takeoff", DronePowerTests::takeoff);
        register(event, "drone_powered_water", DronePowerTests::water);
        register(event, "drone_blast_cargo", DroneBlastTests::cargo);
        register(event, "drone_blast_damage", DroneBlastTests::damage);
        register(event, "drone_blast_protected", DroneBlastTests::protectedTerrain);
        register(event, "drone_blast_chain", DroneBlastTests::chain);
        register(event, "drone_blast_reload", DroneBlastTests::reload);
        register(event, "drone_blast_fall", DroneBlastTests::fall);
        register(event, "drone_blast_cluster", DroneBlastTests::cluster);
        register(event, "drone_armor_tiers", DroneArmorTests::tiers);
        register(event, "drone_armor_menu", DroneArmorTests::menu);
        register(event, "drone_armor_breakage", DroneArmorTests::breakage);
        register(event, "drone_armor_persistence", DroneArmorTests::persistence);
        register(event, "drone_armor_water", DroneArmorTests::water);
        register(event, "drone_lights", DronePowerTests::lights);
        register(event, "drone_chest", LaserTests::chest);
        register(event, "laser_ring_plane", LaserTests::ringPlane);
        register(event, "laser_modules", LaserTests::modules);
        register(event, "laser_harvest", LaserTests::harvest);
        register(event, "laser_progression", LaserTests::progression);
        register(event, "laser_combat", LaserTests::combat);
        register(event, "laser_miss", LaserTests::miss);
        register(event, "laser_rays", LaserTests::rays);
        register(event, "laser_terrain", LaserTests::terrain);
        register(event, "laser_protected", LaserTests::protectedTerrain);
        register(event, "laser_charge", LaserTests::charge);
        register(event, "laser_gap", LaserTests::gap);
        register(event, "laser_burst", LaserTests::burst);
        register(event, "laser_turn", LaserTests::turn);
        register(event, "laser_repeat", LaserTests::repeat);
        register(event, "laser_recoil", LaserTests::recoil);
        register(event, "laser_ring", LaserTests::ring);
        register(event, "turret_supplies", LaserTests::supplies);
        register(event, "turret_long_tunnel", LaserTests::longTunnel);
        register(event, "turret_seal", LaserTests::seal);
        register(event, "turret_tunnel", LaserTests::tunnel);
        register(event, "turret_route", LaserTests::route);
        register(event, "turret_fire_escape", LaserTests::fireDuringEscape);
        register(event, "turret_watch", LaserTests::watch);
        register(event, "turret_escape", LaserTests::escape);
        register(event, "laser_ring_damage", LaserTests::ringDamage);
        register(event, "turret_targeting", LaserTests::targeting);
        register(event, "turret", LaserTests::turret);
        register(event, "tripod_cart", TripodCartTests::cart);
        register(event, "tripod_rails", TripodCartTests::rails);
        register(event, "tripod_pose", TripodCartTests::pose);
        register(event, "tripod_approach", TripodCartTests::approach);
        register(event, "laser_tripod", LaserTests::tripod);
        register(event, "laser_safety", LaserTests::safety);
    }

    private static void register(RegisterEvent event, String path, Consumer<GameTestHelper> test) {
        event.register(Registries.TEST_FUNCTION, Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, path), () -> test);
    }

    private static void spawn(GameTestHelper test) {
        var survival = test.makeMockServerPlayer(GameType.SURVIVAL);
        var player = test.makeMockServerPlayer(GameType.CREATIVE);
        test.setBlock(CENTER.below(), Blocks.STONE);
        player.snapTo(test.absolutePos(CENTER.north(2)), 0, 39);
        var placer = Blockdrones.PLACER.get();
        var floor = test.absolutePos(CENTER.below());
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(floor.above()), Direction.UP, floor, false);
        survival.snapTo(player.position(), 0, 39);
        survival.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(placer));
        placer.useOn(new UseOnContext(survival, InteractionHand.MAIN_HAND, hit));
        test.assertTrue(test.getEntities(Blockdrones.DRONE.get()).isEmpty(), "Survival placement succeeded");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(placer));
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
        placer.useOn(context);
        var drones = test.getEntities(Blockdrones.DRONE.get());
        test.assertValueEqual(drones.size(), 1, "Creative spawn count");
        test.assertTrue(drones.getFirst().isOwnedBy(player.getUUID()), "Wrong owner");
        placer.useOn(context);
        test.assertValueEqual(test.getEntities(Blockdrones.DRONE.get()).size(), 1, "overlapping spawn count");

        test.setBlock(CENTER.east().below(), Blocks.STONE);
        player.snapTo(test.absolutePos(CENTER.east().north(2)), 0, 39);
        context = new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(hit.getLocation().add(1, 0, 0), Direction.UP, floor.east(), false));
        var first = drones.getFirst();
        var original = first.position();
        first.setPos(original.add(0.125, 0, 0));
        placer.useOn(context);
        test.assertValueEqual(test.getEntities(Blockdrones.DRONE.get()).size(), 1, "partial overlap spawn count");
        first.setPos(original);
        placer.useOn(context);
        var pair = test.getEntities(Blockdrones.DRONE.get());
        test.assertValueEqual(pair.size(), 2, "side-by-side spawn count");
        test.assertTrue(pair.stream().anyMatch(d -> d.blockPosition().equals(test.absolutePos(CENTER.east()))),
                "Second drone must occupy the adjacent block");
        test.assertTrue(!pair.getFirst().getBoundingBox().intersects(pair.getLast().getBoundingBox()),
                "Adjacent drones overlap");
        test.succeed();
    }

    private static void persistence(GameTestHelper test) {
        var level = test.getLevel();
        UUID owner = UUID.randomUUID();
        var drone = new DroneEntity(Blockdrones.DRONE.get(), level);
        drone.initializeOwner(owner);
        drone.snapTo(test.absolutePos(CENTER), 0, 0);
        test.assertTrue(level.addFreshEntity(drone), "Could not insert drone");
        long number = drone.getDroneNumber();
        test.assertTrue(number > 0, "Missing display ID");
        test.assertValueEqual(drone.getHealth(), 10F, "initial health");
        test.hurt(drone, drone.damageSources().generic(), 3F);
        test.assertValueEqual(drone.getHealth(), 7F, "unarmored damage");
        var problems = new ProblemReporter.Collector();
        var output = TagValueOutput.createWithContext(problems, level.registryAccess());
        test.assertTrue(drone.save(output), "Drone refused to save");
        drone.discard();
        var input = TagValueInput.create(problems, level.registryAccess(), output.buildResult());
        var restored = Blockdrones.DRONE.get().create(level, EntitySpawnReason.LOAD);
        restored.load(input);
        test.assertTrue(problems.isEmpty(), problems.getReport());
        test.assertTrue(level.addFreshEntity(restored), "Could not reload drone");
        test.assertValueEqual(restored.getUUID(), drone.getUUID(), "internal ID");
        test.assertValueEqual(restored.getDroneNumber(), number, "display ID");
        test.assertTrue(restored.isOwnedBy(owner) && !restored.isOwnedBy(UUID.randomUUID()), "Owner mismatch");
        test.assertValueEqual(restored.getHealth(), 7F, "saved health");
        var copiedTag = output.buildResult().copy();
        copiedTag.remove("UUID");
        var copy = Blockdrones.DRONE.get().create(level, EntitySpawnReason.STRUCTURE);
        copy.load(TagValueInput.create(problems, level.registryAccess(), copiedTag));
        copy.snapTo(test.absolutePos(CENTER.east()), 0, 0);
        test.assertTrue(level.addFreshEntity(copy), "Could not add structure copy");
        test.assertTrue(copy.getDroneNumber() > number, "Structure copy reused display ID");
        test.assertTrue(problems.isEmpty(), problems.getReport());
        restored.checkDespawn();
        test.assertTrue(restored.isAlive(), "Despawned without a nearby player");
        test.assertTrue(!restored.addEffect(new MobEffectInstance(MobEffects.POISON, 100)), "Poison applied");
        test.assertTrue(!restored.addEffect(new MobEffectInstance(MobEffects.HUNGER, 100)), "Hunger applied");
        test.hurt(restored, restored.damageSources().generic(), 20F);
        test.assertTrue(!restored.isAlive(), "Lethal damage failed");
        test.succeed();
    }

    private static void collision(GameTestHelper test) {
        var drone = test.spawn(Blockdrones.DRONE.get(), CENTER);
        var box = drone.getBoundingBox();
        test.assertValueEqual(box.getXsize(), 1.0, "width");
        test.assertValueEqual(box.getYsize(), 1.0, "height");
        test.assertValueEqual(box.getZsize(), 1.0, "depth");
        test.setBlock(CENTER.east(), Blocks.STONE);
        drone.move(MoverType.SELF, new Vec3(1, 0, 0));
        test.assertValueEqual(drone.getBoundingBox(), box, "wall collision");
        test.assertTrue(!test.getLevel().noCollision(box), "Drone did not block the occupied space");
        drone.knockback(0.4, 1, 0, drone.damageSources().generic(), 1F, false);
        test.assertTrue(drone.getDeltaMovement().x < 0, "Solid collision should still allow knockback");
        test.succeed();
    }

    private static void fall(GameTestHelper test) {
        test.setBlock(CENTER.below(), Blocks.STONE);
        var drone = test.spawn(Blockdrones.DRONE.get(), CENTER.above(5));
        test.succeedWhen(() -> {
            test.assertTrue(drone.onGround(), "Unpowered drone did not land");
            test.assertValueEqual(drone.blockPosition(), test.absolutePos(CENTER), "landing position");
            test.assertTrue(drone.isAlive() && drone.getHealth() < 10F, "Expected nonlethal fall damage");
        });
    }

    private static void water(GameTestHelper test) {
        test.setBlock(CENTER, Blocks.WATER);
        var drone = test.spawn(Blockdrones.DRONE.get(), CENTER);
        test.succeedWhen(() -> test.assertTrue(drone.isDeadOrDying(), "Water contact was not lethal"));
    }
}
