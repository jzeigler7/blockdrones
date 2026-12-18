package com.blockdrones;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Chest click handling and synchronization, backed by the live drone on the server. */
public final class DroneMenu extends ChestMenu {
    private final @Nullable DroneEntity drone;
    private final SimpleContainerData status = new SimpleContainerData(6);

    DroneMenu(int id, Inventory inventory, @Nullable DroneEntity drone) {
        super(Blockdrones.MENU.get(), id, inventory,
                drone == null ? new SimpleContainer(DronePower.SLOTS) : drone.power().inventory(), 2);
        this.drone = drone;
        addDataSlots(status);
        refresh();
    }

    @Override
    public boolean stillValid(Player player) {
        return drone == null ? player.level().isClientSide() : drone.canOpen(player);
    }

    @Override
    public void clicked(int slot, int button, ContainerInput input, Player player) {
        if (stillValid(player)) {
            status.set(5, 0);
            super.clicked(slot, button, input, player);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return stillValid(player) ? super.quickMoveStack(player, slot) : ItemStack.EMPTY;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (drone == null || !stillValid(player) || (id != 0 && id != 1)) {
            return false;
        }
        status.set(5, drone.setPowered(id == 1) ? 0 : 1);
        refresh();
        return true;
    }

    @Override
    public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    private void refresh() {
        if (drone != null) {
            status.set(0, drone.power().enabled() ? 1 : 0);
            // Vanilla menu data packets carry signed shorts. Send whole seconds.
            int seconds = (int) Math.ceil(drone.power().remaining() / 20.0);
            status.set(1, seconds & 0xffff);
            status.set(2, seconds >>> 16);
            status.set(3, (int) Math.ceil(drone.getHealth()));
            status.set(4, (int) Math.ceil(drone.getMaxHealth()));
            if (powered()) {
                status.set(5, 0);
            }
        }
    }

    public boolean powered() {
        return status.get(0) != 0;
    }

    public int seconds() {
        return (status.get(1) & 0xffff) | (status.get(2) << 16);
    }

    public int health() {
        return status.get(3);
    }

    public int maxHealth() {
        return status.get(4);
    }

    public boolean needsFuel() {
        return status.get(5) != 0;
    }
}
