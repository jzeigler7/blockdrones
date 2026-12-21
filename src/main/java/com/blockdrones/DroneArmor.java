package com.blockdrones;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;

/** Drone-only equipment. It grants no player armor attributes or wearable slots. */
final class DroneArmor extends Item {
    private final int protection;

    DroneArmor(Properties properties, ArmorMaterial material, int protection) {
        super(properties.durability(ArmorType.CHESTPLATE.getDurability(material.durability())).setNoCombineRepair());
        this.protection = protection;
    }

    int protection() {
        return protection;
    }

    static boolean fits(ItemStack stack) {
        return stack.getItem() instanceof DroneArmor && stack.getCount() == 1
                && stack.isDamageableItem() && !stack.isBroken();
    }

    static float absorb(DroneEntity drone, ServerLevel level, DamageSource source, float amount) {
        var slot = drone.armor();
        var stack = slot.getItem(0);
        if (amount <= 0 || !fits(stack) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || source.is(DamageTypes.DROWN)) {
            return amount;
        }
        // Fire and falls can bypass humanoid armor but must still hit the drone shell.
        if (source.is(DamageTypeTags.BYPASSES_ARMOR) && !source.is(DamageTypes.GENERIC)
                && !source.is(DamageTypeTags.IS_FIRE) && !source.is(DamageTypeTags.IS_FALL)
                && !source.is(DamageTypeTags.IS_EXPLOSION)) {
            return amount;
        }
        var armor = (DroneArmor) stack.getItem();
        int wear = Math.max(1, (int) (amount / 4));
        stack.hurtAndBreak(wear, level, drone, broken -> drone.playSound(SoundEvents.ITEM_BREAK.value()));
        if (stack.isEmpty()) {
            slot.setItem(0, ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return amount * (100 - armor.protection) / 100;
    }
}
