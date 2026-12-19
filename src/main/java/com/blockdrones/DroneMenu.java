package com.blockdrones;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Chest click handling and synchronization, backed by the live drone on the server. */
public final class DroneMenu extends AbstractContainerMenu {
    static final int ARMOR_SLOT = DronePower.SLOTS;
    static final int PLAYER_START = ARMOR_SLOT + 1;
    public static final int ARMOR_X = 187;
    public static final int ARMOR_Y = 76;
    private final @Nullable DroneEntity drone;
    private final SimpleContainerData status = new SimpleContainerData(6);

    DroneMenu(int id, Inventory inventory, @Nullable DroneEntity drone) {
        super(Blockdrones.MENU.get(), id);
        this.drone = drone;
        var cargo = drone == null ? new SimpleContainer(DronePower.SLOTS) : drone.power().inventory();
        for (int i = 0; i < DronePower.SLOTS; i++) {
            addSlot(new Slot(cargo, i, 8 + 18 * (i % 9), 18 + 18 * (i / 9)));
        }
        var armor = drone == null ? new SimpleContainer(1) : drone.armor();
        addSlot(new Slot(armor, 0, ARMOR_X, ARMOR_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return DroneArmor.fits(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        addStandardInventorySlots(inventory, 8, 67);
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
    public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) {
            return ItemStack.EMPTY;
        }
        var slot = getSlot(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        var stack = slot.getItem();
        var original = stack.copy();
        boolean moved;
        if (index < PLAYER_START) {
            moved = moveItemStackTo(stack, PLAYER_START, slots.size(), true);
        } else if (!getSlot(ARMOR_SLOT).hasItem() && getSlot(ARMOR_SLOT).mayPlace(stack)) {
            moved = moveItemStackTo(stack, ARMOR_SLOT, PLAYER_START, false);
        } else {
            moved = moveItemStackTo(stack, 0, DronePower.SLOTS, false);
        }
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    public ItemStack equippedArmor() {
        return getSlot(ARMOR_SLOT).getItem();
    }

    public int protection() {
        return equippedArmor().getItem() instanceof DroneArmor armor ? armor.protection() : 0;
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
            status.set(3, Math.round(drone.getHealth() * 100));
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

    public float health() {
        return status.get(3) / 100F;
    }

    public int maxHealth() {
        return status.get(4);
    }

    public boolean needsFuel() {
        return status.get(5) != 0;
    }
}
