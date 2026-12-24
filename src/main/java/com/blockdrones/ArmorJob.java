package com.blockdrones;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Reserve each winning cargo slot on its carrier. Swap only at blue beam contact. */
final class ArmorJob {
    private record Piece(DroneEntity carrier, int index, EquipmentSlot slot, ItemStack offered, ItemStack worn,
                         double armor, double toughness, int protection, double knockback, int remaining) {}
    private static final Comparator<Piece> BEST = Comparator.comparingDouble(Piece::armor)
            .thenComparingDouble(Piece::toughness).thenComparingInt(Piece::protection)
            .thenComparingDouble(Piece::knockback).thenComparingInt(Piece::remaining);
    private final List<Piece> pieces = new ArrayList<>();
    private int ticks;

    private static EquipmentSlot slot(ItemStack item) {
        if (item.isEmpty() || item.getCount() != 1 || item.isBroken()) return null;
        var wearable = item.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
        if (wearable == null) return null;
        var slot = wearable.slot();
        return switch (slot) {
            case HEAD, CHEST, LEGS, FEET -> item.getAttributeModifiers().compute(Attributes.ARMOR, 0, slot) > 0 ? slot : null;
            default -> null;
        };
    }

    static boolean carrying(DroneEntity drone) {
        var cargo = drone.power().inventory();
        for (int i = 0; i < cargo.getContainerSize(); i++) if (slot(cargo.getItem(i)) != null) return true;
        return false;
    }

    private static boolean removable(ServerPlayer owner, ItemStack worn) {
        return worn.isEmpty() || owner.isCreative()
                || !EnchantmentHelper.has(worn, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
    }

    static String assign(ServerPlayer owner) {
        var best = new EnumMap<EquipmentSlot, Piece>(EquipmentSlot.class);
        var protection = owner.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION);
        for (var drone : FollowSquads.get(owner.level()).members(owner, true)) {
            if (drone.order != null && drone.order.action != null && drone.order.action.outfitting != null) {
                return "Armor transfer in progress";
            }
            if (drone.order != null || drone.emitter.aim != 0) continue;
            var cargo = drone.power().inventory();
            for (int i = 0; i < cargo.getContainerSize(); i++) {
                var item = cargo.getItem(i);
                var slot = slot(item);
                if (slot == null || !item.canEquip(slot, owner)) continue;
                var worn = owner.getItemBySlot(slot);
                if (!removable(owner, worn)) continue;
                var stats = item.getAttributeModifiers();
                var piece = new Piece(drone, i, slot, item.copy(), worn.copy(), stats.compute(Attributes.ARMOR, 0, slot),
                        stats.compute(Attributes.ARMOR_TOUGHNESS, 0, slot), item.getEnchantmentLevel(protection),
                        stats.compute(Attributes.KNOCKBACK_RESISTANCE, 0, slot), item.getMaxDamage() - item.getDamageValue());
                best.merge(slot, piece, java.util.function.BinaryOperator.maxBy(BEST));
            }
        }
        for (var piece : best.values()) {
            var drone = piece.carrier;
            if (drone.order == null) {
                var task = new Maneuver(SquadAction.ARMR, drone.position());
                task.outfitting = new ArmorJob();
                SquadOrder.temporary(drone, task, drone.position());
            }
            drone.order.action.outfitting.pieces.add(piece);
        }
        return best.isEmpty() ? "No wearable armor available in squad cargo" : "Equipping " + best.size() + " armor pieces";
    }

    void tick(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        if (++ticks > 240 || !owner.isAlive() || owner.isSpectator() || owner.containerMenu != owner.inventoryMenu
                || !owner.position().closerThan(drone.position(), FollowCommand.RANGE + 1)) {
            order.stop(drone, owner, "Armor transfer interrupted");
            return;
        }
        var point = owner.getBoundingBox().getCenter();
        var ray = new LaserRay(drone.lensPivot(), point);
        if (!ray.start().closerThan(point, 8) || !ray.loaded(owner.level(), 1)
                || !(ray.trace(owner.level(), drone) instanceof EntityHitResult hit) || hit.getEntity() != owner) {
            // Approach from the side, then try another angle if a squadmate blocks the beam.
            double angle = (drone.getDroneNumber() + ticks / 30) * Math.PI / 2;
            order.goal = owner.position().add(2.5 * Math.cos(angle), 2.25, 2.5 * Math.sin(angle));
            return;
        }
        order.goal = drone.position();
        if (!drone.turn(point.subtract(drone.lensPivot()), 1)) return;
        var cargo = drone.power().inventory();
        int moved = 0;
        for (var piece : pieces) {
            var worn = owner.getItemBySlot(piece.slot);
            if (piece.index >= cargo.getContainerSize() || !ItemStack.matches(worn, piece.worn) || !removable(owner, worn)) continue;
            var next = cargo.getItem(piece.index);
            if (!ItemStack.matches(next, piece.offered) || !next.canEquip(piece.slot, owner)) continue;
            cargo.setItem(piece.index, worn);
            owner.setItemSlot(piece.slot, next);
            moved++;
        }
        if (moved > 0) {
            owner.inventoryMenu.broadcastChanges();
            PacketDistributor.sendToPlayersTrackingEntity(drone, new LaserPackets.Beam(
                    LaserRay.lens(drone, point), hit.getLocation(), LaserPackets.Color.BLUE, drone.getId(), Vec3.ZERO));
        }
        order.stop(drone, owner, moved == pieces.size() ? null : "Equipment changed during transfer");
    }
}
