package com.blockdrones;

import net.minecraft.world.SimpleContainer;
import net.minecraft.network.chat.Component;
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
    static final int MODULE_START = ARMOR_SLOT + 1;
    static final int PLAYER_START = MODULE_START + DroneModule.Family.values().length;
    public static final int ARMOR_X = 187;
    public static final int ARMOR_Y = 61;
    private final @Nullable DroneEntity drone;
    private final SimpleContainerData status = new SimpleContainerData(20);
    public static final int DIRECTIVE = 3;
    public static final int MODE_FILTER = 4;
    public static final int RETREAT = 9;
    private static final int RING_SETTINGS = 1000;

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
        var modules = drone == null ? new SimpleContainer(DroneModule.Family.values().length) : drone.emitter.modules;
        for (var family : DroneModule.Family.values()) {
            addSlot(new Slot(modules, family.ordinal(), ARMOR_X, moduleY(family)) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return family.accepts(stack);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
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
        } else {
            moved = moveItemStackTo(stack, ARMOR_SLOT, PLAYER_START, false)
                    || moveItemStackTo(stack, 0, DronePower.SLOTS, false);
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
        if (drone == null || !stillValid(player)) {
            return false;
        }
        var turret = drone.turret;
        if (id == DIRECTIVE && player instanceof net.minecraft.server.level.ServerPlayer owner) {
            turret.toggle(drone, owner);
        } else if (id == RETREAT) {
            turret.retreat = !turret.retreat;
        } else if (id >= MODE_FILTER && id < MODE_FILTER + 5) {
            turret.allowed ^= 1 << (id - MODE_FILTER);
            if (turret.active() && !turret.allows(drone.emitter.mode)) drone.emitter.cancel();
        } else if (id >= RING_SETTINGS) {
            int packed = id - RING_SETTINGS;
            int count = packed / 91 / 360;
            if (count < 1 || count > Short.MAX_VALUE) return false;
            if (drone.emitter.mode == LaserEmitter.Mode.RING) drone.emitter.cancel();
            var ring = drone.emitter.ring;
            ring.count = count;
            ring.heading = packed / 91 % 360;
            ring.tilt = packed % 91;
        } else if (id == 2 && player.isCreative() && !turret.active()) {
            drone.emitter.cycle();
        } else if (id == 0 || id == 1) {
            status.set(5, drone.setPowered(id == 1) ? 0 : 1);
        } else {
            return false;
        }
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
            var laser = drone.emitter;
            status.set(6, drone.getId() & 0xffff);
            status.set(7, drone.getId() >>> 16);
            status.set(8, laser.mode.ordinal());
            status.set(9, laser.green);
            status.set(10, laser.orange);
            status.set(11, laser.aim);
            status.set(12, laser.readiness(drone).ordinal());
            status.set(13, laser.last.ordinal());
            status.set(14, drone.turret.state.ordinal());
            status.set(15, drone.turret.allowed);
            status.set(16, laser.ring.count);
            status.set(17, laser.ring.heading);
            status.set(18, laser.ring.tilt);
            status.set(19, drone.turret.retreat ? 1 : 0);
            if (powered()) {
                status.set(5, 0);
            }
        }
    }

    public static int settings(int count, int heading, int tilt) {
        if (count < 1 || count > Short.MAX_VALUE || heading < 0 || heading >= 360 || tilt < 0 || tilt > 90) return -1;
        return RING_SETTINGS + (count * 360 + heading) * 91 + tilt;
    }

    public boolean automatic() {
        var state = Turret.State.values()[status.get(14)];
        return state == Turret.State.ESCAPING || state == Turret.State.DOCKING || state == Turret.State.WATCHING || state == Turret.State.FREE;
    }

    public boolean retreat() {
        return status.get(19) != 0;
    }

    public boolean ring() {
        return status.get(8) == LaserEmitter.Mode.RING.ordinal();
    }

    public Component directive() {
        return Component.translatable("blockdrones.turret." + status.get(14));
    }

    public boolean allowed(int index) {
        return (status.get(15) & (1 << index)) != 0;
    }

    public int setting(int index) {
        return status.get(16 + index);
    }

    public boolean powered() {
        return status.get(0) != 0;
    }

    public static int moduleY(DroneModule.Family family) {
        return ARMOR_Y + 24 * (family.ordinal() + 1);
    }

    public ItemStack module(DroneModule.Family family) {
        return getSlot(MODULE_START + family.ordinal()).getItem();
    }

    public int droneId() {
        return (status.get(6) & 0xffff) | (status.get(7) << 16);
    }

    public Component mode() {
        return Component.translatable("blockdrones.mode." + status.get(8));
    }

    public boolean rapid() {
        return status.get(8) == LaserEmitter.Mode.RAPID.ordinal();
    }

    public Component readiness() {
        return LaserEmitter.Result.values()[status.get(12)].message();
    }

    public Component last() {
        return LaserEmitter.Result.values()[status.get(13)].message();
    }

    public String timing() {
        return String.format(java.util.Locale.ROOT, "G %.2fs  O %.2fs  Aim %.2fs",
                status.get(9) / 20F, status.get(10) / 20F, status.get(11) / 20F);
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
