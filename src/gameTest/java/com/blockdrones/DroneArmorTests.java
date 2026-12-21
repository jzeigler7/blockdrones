package com.blockdrones;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

final class DroneArmorTests {
    private static final BlockPos CENTER = new BlockPos(2, 1, 2);

    static void tiers(GameTestHelper test) {
        int[] reductions = {20, 35, 45, 60, 65, 80, 90};
        int[] durability = {80, 240, 176, 240, 112, 528, 592};
        test.assertValueEqual(Blockdrones.ARMOR.size(), reductions.length, "armor tiers");
        var sources = test.getLevel().damageSources();
        for (int i = 0; i < reductions.length; i++) {
            for (var source : new DamageSource[]{
                    sources.cactus(), sources.onFire(), sources.fall(), sources.explosion(null, null)}) {
                var drone = test.spawn(Blockdrones.DRONE.get(), CENTER);
                var stack = new ItemStack(Blockdrones.ARMOR.get(i).get());
                test.assertTrue(!stack.has(DataComponents.EQUIPPABLE), "Player-wearable drone armor");
                test.assertValueEqual(stack.getMaxStackSize(), 1, "armor stack size");
                test.assertValueEqual(stack.getMaxDamage(), durability[i], "initial durability");
                drone.armor().setItem(0, stack);
                drone.updateDataBeforeSync();
                test.assertValueEqual(drone.shell(), Blockdrones.ARMOR.get(i).getId(), "visible shell");
                test.hurt(drone, source, 8);
                float expected = 10 - 8 * (100 - reductions[i]) / 100F;
                test.assertTrue(Math.abs(drone.getHealth() - expected) < 0.001F, stack + " vs " + source);
                test.assertValueEqual(stack.getDamageValue(), 2, "durability cost");
                test.hurt(drone, source, 8);
                test.assertValueEqual(stack.getDamageValue(), 2, "rejected hit caused wear");
                drone.discard();
            }
        }
        test.succeed();
    }

    static void menu(GameTestHelper test) {
        var player = test.makeMockServerPlayer(GameType.SURVIVAL);
        var other = test.makeMockServerPlayer(GameType.SURVIVAL);
        var drone = new DroneEntity(Blockdrones.DRONE.get(), test.getLevel());
        drone.initializeOwner(player.getUUID());
        drone.snapTo(test.absolutePos(CENTER), 0, 0);
        test.assertTrue(test.getLevel().addFreshEntity(drone), "Spawn failed");
        var near = test.absolutePos(CENTER.north(2));
        player.snapTo(near, 0, 30);
        other.snapTo(near, 0, 30);
        var menu = new DroneMenu(1, player.getInventory(), drone);
        var armor = menu.getSlot(DroneMenu.ARMOR_SLOT);
        test.assertValueEqual(drone.power().inventory().getContainerSize(), 18, "cargo slots");
        test.assertValueEqual(armor.getMaxStackSize(), 1, "armor slot size");
        menu.setCarried(new ItemStack(Items.IRON_CHESTPLATE));
        menu.clicked(DroneMenu.ARMOR_SLOT, 0, ContainerInput.PICKUP, player);
        test.assertTrue(!armor.hasItem() && menu.getCarried().is(Items.IRON_CHESTPLATE), "Accepted player armor");
        menu.setCarried(ItemStack.EMPTY);
        var iron = Blockdrones.ARMOR.get(3).get();
        var spare = Blockdrones.ARMOR.getLast().get();
        int hotbar = DroneMenu.PLAYER_START + 27;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(iron));
        menu.quickMoveStack(other, hotbar);
        test.assertTrue(!armor.hasItem(), "Foreign deposit");
        menu.quickMoveStack(player, hotbar);
        test.assertTrue(armor.getItem().is(iron) && player.getMainHandItem().isEmpty(), "Auto equip");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(spare));
        menu.quickMoveStack(player, hotbar);
        test.assertTrue(menu.getSlot(0).getItem().is(spare) && menu.protection() == 60, "Spare cargo");
        test.hurt(drone, drone.damageSources().generic(), 1);
        menu.broadcastChanges();
        test.assertValueEqual(menu.health(), 9.6F, "only equipped armor mitigates damage");
        test.assertValueEqual(menu.equippedArmor().getDamageValue(), 1, "menu wear");
        menu.quickMoveStack(other, DroneMenu.ARMOR_SLOT);
        player.snapTo(test.absolutePos(CENTER.north(9)), 0, 0);
        menu.clicked(DroneMenu.ARMOR_SLOT, 0, ContainerInput.PICKUP, player);
        test.assertTrue(armor.hasItem() && menu.getCarried().isEmpty(), "Unauthorized withdrawal");
        player.snapTo(near, 0, 30);
        for (int i = 0; i < 36; i++) {
            player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        }
        menu.quickMoveStack(player, DroneMenu.ARMOR_SLOT);
        test.assertTrue(armor.hasItem() && player.getInventory().countItem(iron) == 0, "Full inventory loss");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        menu.quickMoveStack(player, DroneMenu.ARMOR_SLOT);
        test.assertTrue(!armor.hasItem() && player.getInventory().countItem(iron) == 1, "Unequip");
        drone.updateDataBeforeSync();
        test.assertTrue(drone.shell() == null, "Cargo rendered after unequip");
        menu.clicked(0, 0, ContainerInput.PICKUP, player);
        menu.clicked(DroneMenu.ARMOR_SLOT, 0, ContainerInput.PICKUP, player);
        test.assertTrue(menu.getCarried().isEmpty() && menu.protection() == 90, "Equip from cargo");
        drone.kill(test.getLevel());
        menu.quickMoveStack(player, DroneMenu.ARMOR_SLOT);
        test.assertTrue(armor.hasItem() && !menu.stillValid(player), "Dead drone transfer");
        test.succeedWhen(() -> test.assertItemEntityCountIs(spare, CENTER, 2, 1));
    }

    static void breakage(GameTestHelper test) {
        var drone = test.spawn(Blockdrones.DRONE.get(), CENTER);
        var stack = new ItemStack(Blockdrones.ARMOR.getLast().get());
        stack.setDamageValue(stack.getMaxDamage() - 1);
        drone.armor().setItem(0, stack);
        drone.updateDataBeforeSync();
        test.assertTrue(drone.shell() != null, "Missing damaged shell");
        test.hurt(drone, drone.damageSources().fall(), 10);
        drone.updateDataBeforeSync();
        test.assertTrue(drone.shell() == null, "Broken shell still visible");
        test.assertValueEqual(drone.getHealth(), 9F, "breaking hit protected");
        test.assertTrue(drone.armor().isEmpty(), "Broken armor retained");
        test.runAfterDelay(22, () -> {
            test.hurt(drone, drone.damageSources().generic(), 2);
            test.assertValueEqual(drone.getHealth(), 7F, "phantom armor");
            test.succeed();
        });
    }

    static void persistence(GameTestHelper test) {
        var level = test.getLevel();
        var drone = test.spawn(Blockdrones.DRONE.get(), CENTER);
        var stack = new ItemStack(Blockdrones.ARMOR.get(5).get());
        stack.setDamageValue(17);
        drone.armor().setItem(0, stack);
        var problems = new ProblemReporter.Collector();
        var output = TagValueOutput.createWithContext(problems, level.registryAccess());
        test.assertTrue(drone.save(output), "Could not save armor");
        drone.discard();
        var data = output.buildResult();
        var restored = Blockdrones.DRONE.get().create(level, EntitySpawnReason.LOAD);
        restored.load(TagValueInput.create(problems, level.registryAccess(), data));
        test.assertTrue(level.addFreshEntity(restored), "Could not reload");
        test.assertTrue(ItemStack.matches(restored.armor().getItem(0), stack), "Lost equipment or durability");
        test.assertValueEqual(restored.shell(), Blockdrones.ARMOR.get(5).getId(), "restored shell");
        data.remove("UUID");
        var copy = Blockdrones.DRONE.get().create(level, EntitySpawnReason.STRUCTURE);
        copy.load(TagValueInput.create(problems, level.registryAccess(), data));
        test.assertTrue(copy.armor().isEmpty(), "Structure duplicated armor");
        test.assertTrue(problems.isEmpty(), problems.getReport());
        test.hurt(restored, restored.damageSources().generic(), 4);
        test.assertValueEqual(restored.getHealth(), 9.2F, "restored protection");
        test.succeed();
    }

    static void water(GameTestHelper test) {
        var drone = test.spawn(Blockdrones.DRONE.get(), CENTER);
        var stack = new ItemStack(Blockdrones.ARMOR.getLast().get());
        stack.setDamageValue(3);
        var expected = stack.copy();
        drone.armor().setItem(0, stack);
        test.setBlock(CENTER, Blocks.WATER);
        test.succeedWhen(() -> {
            test.assertTrue(drone.isDeadOrDying(), "Armor blocked water death");
            test.assertTrue(drone.armor().isEmpty(), "Retained armor after blast");
            var items = test.getEntities(EntityTypes.ITEM, CENTER, 3);
            test.assertValueEqual(items.size(), 1, "armor drop count");
            test.assertTrue(ItemStack.matches(items.getFirst().getItem(), expected), "Armor drop changed");
        });
    }
}
