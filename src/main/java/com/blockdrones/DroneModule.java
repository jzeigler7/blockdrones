package com.blockdrones;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ToolMaterial;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Only temporary loot-context stacks are vanilla tools. Modules grant no tool or attack attributes. */
public final class DroneModule extends Item {
    public enum Family {
        EXTRACTION, AGRICULTURAL, COMBAT;

        boolean accepts(ItemStack stack) {
            return stack.getItem() instanceof DroneModule module && module.family == this
                    && stack.getCount() == 1 && stack.isDamageableItem() && !stack.isBroken()
                    && stack.getMaxDamage() == module.capacity && fraction(stack) >= 0 && fraction(stack) < UNIT;
        }
    }

    enum Tier {
        WOODEN(40, ToolMaterial.WOOD, Items.WOODEN_PICKAXE, Items.WOODEN_AXE, Items.WOODEN_SHOVEL, Items.WOODEN_HOE, Items.WOODEN_SWORD),
        STONE(30, ToolMaterial.STONE, Items.STONE_PICKAXE, Items.STONE_AXE, Items.STONE_SHOVEL, Items.STONE_HOE, Items.STONE_SWORD),
        COPPER(25, ToolMaterial.COPPER, Items.COPPER_PICKAXE, Items.COPPER_AXE, Items.COPPER_SHOVEL, Items.COPPER_HOE, Items.COPPER_SWORD),
        IRON(20, ToolMaterial.IRON, Items.IRON_PICKAXE, Items.IRON_AXE, Items.IRON_SHOVEL, Items.IRON_HOE, Items.IRON_SWORD),
        GOLDEN(8, ToolMaterial.GOLD, Items.GOLDEN_PICKAXE, Items.GOLDEN_AXE, Items.GOLDEN_SHOVEL, Items.GOLDEN_HOE, Items.GOLDEN_SWORD),
        DIAMOND(15, ToolMaterial.DIAMOND, Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, Items.DIAMOND_SHOVEL, Items.DIAMOND_HOE, Items.DIAMOND_SWORD),
        NETHERITE(12, ToolMaterial.NETHERITE, Items.NETHERITE_PICKAXE, Items.NETHERITE_AXE, Items.NETHERITE_SHOVEL, Items.NETHERITE_HOE, Items.NETHERITE_SWORD);

        final int cooldown;
        final ToolMaterial material;
        final Item pick, axe, shovel, hoe, sword;

        Tier(int cooldown, ToolMaterial material, Item pick, Item axe, Item shovel, Item hoe, Item sword) {
            this.cooldown = cooldown;
            this.material = material;
            this.pick = pick;
            this.axe = axe;
            this.shovel = shovel;
            this.hoe = hoe;
            this.sword = sword;
        }

        int swordDamage() {
            double base = Player.createAttributes().build().getBaseValue(Attributes.ATTACK_DAMAGE);
            double damage = sword.components().get(DataComponents.ATTRIBUTE_MODIFIERS)
                    .compute(Attributes.ATTACK_DAMAGE, base, EquipmentSlot.MAINHAND);
            if (damage <= 0 || damage != (int) damage) {
                throw new IllegalStateException("Unexpected vanilla sword damage " + damage);
            }
            return (int) damage;
        }
    }

    // Divisible by 3 and by every denominator of (tenths of HP / 10 / sword damage).
    static final int UNIT = 2100;
    final Tier tier;
    final Family family;
    private final int capacity;
    private int swordDamage;

    private DroneModule(Properties properties, Tier tier, Family family, int capacity) {
        super(properties.durability(capacity).setNoCombineRepair());
        this.family = family;
        this.tier = tier;
        this.capacity = capacity;
    }

    static List<DeferredItem<DroneModule>> register(DeferredRegister.Items items) {
        List<DeferredItem<DroneModule>> result = new ArrayList<>();
        for (Family family : Family.values()) {
            for (Tier tier : Tier.values()) {
                String id = (tier + "_" + family + "_module").toLowerCase(Locale.ROOT);
                result.add(items.registerItem(id, properties ->
                        new DroneModule(properties, tier, family, tier.material.durability())));
            }
        }
        return List.copyOf(result);
    }

    int cost(int tenths) {
        // Item components are bound only after registry initialization.
        if (swordDamage == 0) swordDamage = tier.swordDamage();
        int units = tenths * UNIT;
        if (units % (10 * swordDamage) != 0) {
            throw new IllegalStateException("Unrepresentable damage budget");
        }
        return units / (10 * swordDamage);
    }

    private static int fraction(ItemStack stack) {
        return stack.getOrDefault(Blockdrones.WEAR.get(), 0);
    }

    static int remaining(ItemStack stack) {
        return (stack.getMaxDamage() - stack.getDamageValue()) * UNIT - fraction(stack);
    }

    static void spend(ItemStack stack, int units) {
        if (units <= 0 || units > remaining(stack)) {
            throw new IllegalArgumentException("Invalid module wear");
        }
        int total = fraction(stack) + units;
        stack.setDamageValue(stack.getDamageValue() + total / UNIT);
        if (stack.isBroken()) {
            stack.shrink(1);
        } else if (total % UNIT == 0) {
            stack.remove(Blockdrones.WEAR.get());
        } else {
            stack.set(Blockdrones.WEAR.get(), total % UNIT);
        }
    }
}
