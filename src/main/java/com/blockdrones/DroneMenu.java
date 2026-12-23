package com.blockdrones;

import net.minecraft.resources.Identifier;
import net.minecraft.world.SimpleContainer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** Chest click handling and synchronization, backed by the live drone on the server. */
public final class DroneMenu extends AbstractContainerMenu {
    static final int ARMOR_SLOT = DronePower.SLOTS;
    static final int MODULE_START = ARMOR_SLOT + 1;
    public static final int CHEST_SLOT = MODULE_START + DroneModule.Family.values().length;
    static final int EXTRA_START = CHEST_SLOT + 1;
    static final int PLAYER_START = EXTRA_START + DronePower.SLOTS;
    private final @Nullable DroneEntity drone;
    private final SimpleContainerData status = new SimpleContainerData(16);
    public static final int ASSIGN_TURRET = 3;
    public static final int CLEAR_DIRECTIVE = 10;
    public static final int MODE_FILTER = 4;
    public static final int RETREAT = 9;
    private static final int RING_SETTINGS = 1000;

    DroneMenu(int id, Inventory inventory, @Nullable DroneEntity drone) {
        super(Blockdrones.MENU.get(), id);
        this.drone = drone;
        var power = drone == null ? new DronePower() : drone.power();
        var cargo = power.inventory();
        for (int i = 0; i < DronePower.SLOTS; i++) {
            addSlot(new Slot(cargo, i, 8 + 18 * (i % 9), 18 + 18 * (i / 9)));
        }
        var armor = drone == null ? new SimpleContainer(1) : drone.armor();
        addSlot(new Slot(armor, 0, 207, 64) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return DroneArmor.fits(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        }.setBackground(icon("armor")));
        var modules = drone == null ? new SimpleContainer(DroneModule.Family.values().length) : drone.emitter.modules;
        for (var family : DroneModule.Family.values()) {
            addSlot(new Slot(modules, family.ordinal(), 193 + 30 * family.ordinal(), 104) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return family.accepts(stack);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            }.setBackground(icon(family.name().toLowerCase(java.util.Locale.ROOT))));
        }
        addSlot(new Slot(power.chest, 0, 237, 64) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.CHEST) && power.extra.isEmpty();
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public boolean mayPickup(Player player) {
                return power.extra.isEmpty();
            }
        }.setBackground(icon("chest")));
        for (int i = 0; i < DronePower.SLOTS; i++) {
            addSlot(new Slot(power.extra, i, 8 + 18 * (i % 9), -18 + 18 * (i / 9)) {
                @Override
                public boolean isActive() {
                    return expanded();
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return isActive();
                }

                @Override
                public boolean mayPickup(Player player) {
                    return isActive();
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
        if (!stillValid(player) || (slot >= EXTRA_START && slot < PLAYER_START && !expanded())) return;
        // Item-specific pickup handlers run before vanilla checks Slot.mayPickup.
        if (slot == CHEST_SLOT && input == ContainerInput.PICKUP && !getSlot(slot).mayPickup(player)) return;
        status.set(5, 0);
        super.clicked(slot, button, input, player);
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
            moved = moveItemStackTo(stack, ARMOR_SLOT, EXTRA_START, false)
                    || moveItemStackTo(stack, 0, DronePower.SLOTS, false)
                    || (expanded() && moveItemStackTo(stack, EXTRA_START, PLAYER_START, false));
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
        if (id == ASSIGN_TURRET && player instanceof net.minecraft.server.level.ServerPlayer owner) {
            drone.cancelOrder();
            drone.leaveSquad();
            if (!turret.active()) turret.toggle(drone, owner);
        } else if (id == CLEAR_DIRECTIVE) {
            drone.cancelOrder();
            drone.leaveSquad();
            turret.stop(drone, Turret.State.OFF);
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
        } else if (id == 2 && player.isCreative() && drone.order == null && !turret.active()) {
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
            status.set(9, drone.turret.state.ordinal());
            status.set(10, drone.turret.allowed);
            status.set(11, laser.ring.count);
            status.set(12, laser.ring.heading);
            status.set(13, laser.ring.tilt);
            status.set(14, drone.turret.retreat ? 1 : 0);
            status.set(15, drone.following() ? 1 : drone.order == null ? 0 : 2 + drone.order.kind.ordinal());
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
        var state = Turret.State.values()[status.get(9)];
        return state == Turret.State.ESCAPING || state == Turret.State.DOCKING || state == Turret.State.WATCHING || state == Turret.State.FREE;
    }

    public boolean retreat() {
        return status.get(14) != 0;
    }

    public boolean turretSelected() {
        return status.get(9) != Turret.State.OFF.ordinal();
    }

    public Component directive() {
        if (status.get(15) >= 2) return Component.literal(SquadOrder.Kind.values()[status.get(15) - 2].name());
        if (status.get(15) == 1) return Component.translatable("blockdrones.follow");
        return Component.translatable("blockdrones.turret." + status.get(9));
    }

    public boolean allowed(int index) {
        return (status.get(10) & (1 << index)) != 0;
    }

    public int setting(int index) {
        return status.get(11 + index);
    }

    public boolean powered() {
        return status.get(0) != 0;
    }

    public boolean expanded() {
        return getSlot(CHEST_SLOT).hasItem();
    }

    public boolean equipment(int index) {
        return index >= ARMOR_SLOT && index <= CHEST_SLOT;
    }

    private static Identifier icon(String name) {
        return Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "slot/" + name);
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
