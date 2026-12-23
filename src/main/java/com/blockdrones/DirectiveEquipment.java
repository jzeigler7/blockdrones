package com.blockdrones;

import java.util.function.Predicate;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

/** Fulfil a directive prerequisite from physical cargo, keeping the replaced stack intact. */
final class DirectiveEquipment {
    static boolean available(DroneEntity drone, DroneModule.Family family, Predicate<ItemStack> suitable) {
        var current = drone.emitter.modules.getItem(family.ordinal());
        if (family.accepts(current) && suitable.test(current)) return true;
        var cargo = drone.power().inventory();
        for (int i = 0; i < cargo.getContainerSize(); i++) {
            var stack = cargo.getItem(i);
            if (family.accepts(stack) && suitable.test(stack)) return true;
        }
        return false;
    }

    static boolean module(DroneEntity drone, DroneModule.Family family, Predicate<ItemStack> suitable) {
        return equip(drone, drone.emitter.modules, family.ordinal(), stack -> family.accepts(stack) && suitable.test(stack));
    }

    static boolean equip(DroneEntity drone, SimpleContainer equipment, int slot, Predicate<ItemStack> suitable) {
        ItemStack current = equipment.getItem(slot);
        if (!current.isEmpty() && suitable.test(current)) return true;
        var cargo = drone.power().inventory();
        for (int i = 0; i < cargo.getContainerSize(); i++) {
            ItemStack candidate = cargo.getItem(i);
            if (candidate.isEmpty() || candidate.getCount() != 1 || !suitable.test(candidate)) continue;
            cargo.setItem(i, current);
            equipment.setItem(slot, candidate);
            return true;
        }
        return false;
    }

    private DirectiveEquipment() {}
}
