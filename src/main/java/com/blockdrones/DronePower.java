package com.blockdrones;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** Server-side inventory and unspent furnace ticks. */
final class DronePower {
    enum Drive {
        OFF(0, 0), NORMAL(1, 4.3), FAST(2, 7.0);

        private final int cost;
        final double step;

        Drive(int cost, double blocksPerSecond) {
            this.cost = cost;
            step = blocksPerSecond / 20;
        }
    }

    static final int SLOTS = 18;
    private SimpleContainer storage(int size) {
        return new SimpleContainer(size) {
            @Override
            public void setChanged() {
                estimate = null;
            }
        };
    }

    final SimpleContainer chest = storage(1);
    private final SimpleContainer base = storage(SLOTS);
    final SimpleContainer extra = storage(SLOTS);
    private final Cargo inventory = new Cargo();

    // Stable slot identities across live equipment changes. Simulation only
    // enumerates the second bank while a real chest is installed.
    final class Cargo extends CompoundContainer {
        Cargo() {
            super(base, extra);
        }

        @Override
        public int getContainerSize() {
            return chest.isEmpty() ? SLOTS : SLOTS * 2;
        }

        ItemStack addItem(ItemStack stack) {
            var rest = base.addItem(stack);
            return chest.isEmpty() ? rest : extra.addItem(rest);
        }
    }
    private @Nullable CargoEstimate estimate;
    private int remaining;
    private boolean enabled;

    boolean enabled() {
        return enabled;
    }

    int remaining() {
        return remaining;
    }

    Cargo inventory() {
        return inventory;
    }

    ItemStack takeStack() {
        for (int slot = inventory.getContainerSize() - 1; slot >= 0; slot--) {
            if (!inventory.getItem(slot).isEmpty()) {
                estimate = null;
                return inventory.removeItemNoUpdate(slot);
            }
        }
        return ItemStack.EMPTY;
    }

    record CargoEstimate(BlockPos position, long reserve, int freeSlots) {
        long hoverTicks(int remaining) {
            return (remaining + reserve) / Drive.NORMAL.cost;
        }
    }

    /** Resolve contextual fuels again only after moving or changing cargo. Never ignite for display. */
    CargoEstimate estimate(ServerLevel level, BlockPos pos) {
        if (estimate != null && pos.equals(estimate.position())) {
            return estimate;
        }
        long reserve = 0;
        int freeSlots = 0;
        int remainderSpace = 0;
        for (var stack : inventory) {
            if (stack.isEmpty()) {
                freeSlots++;
                remainderSpace++;
            } else if (stack.getCraftingRemainder() == null) {
                int ticks = burnTime(level, pos, stack);
                if (ticks > 0) {
                    reserve += (long) ticks * stack.getCount();
                    remainderSpace++;
                }
            }
        }
        // Ignition can revisit blocked stacks once ordinary fuels have freed their slots.
        for (var stack : inventory) {
            var remainder = stack.getCraftingRemainder();
            if (remainder == null) {
                continue;
            }
            int ticks = burnTime(level, pos, stack);
            var container = remainder.create();
            if (ticks <= 0 || container.getCount() > inventory.getMaxStackSize(container)) {
                continue;
            }
            // Only the last item in a stack can leave its container in its own slot.
            int needed = stack.getCount() - 1;
            int usable = needed <= remainderSpace ? stack.getCount() : remainderSpace;
            remainderSpace -= Math.min(needed, remainderSpace);
            reserve += (long) ticks * usable;
        }
        estimate = new CargoEstimate(pos.immutable(), reserve, freeSlots);
        return estimate;
    }

    boolean start(ServerLevel level, BlockPos pos) {
        enabled = remaining > 0 || ignite(level, pos);
        return enabled;
    }

    void stop() {
        enabled = false;
    }

    void expire() {
        stop();
        remaining = 0;
    }

    /** With just one tick left, finish at normal speed before lighting another item. */
    Drive payForTick(ServerLevel level, BlockPos pos, boolean fast) {
        if (!enabled || (remaining == 0 && !start(level, pos))) {
            return Drive.OFF;
        }
        Drive drive = fast && remaining >= Drive.FAST.cost ? Drive.FAST : Drive.NORMAL;
        remaining -= drive.cost;
        return drive;
    }

    private int firstEmpty() {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).isEmpty()) return i;
        }
        return -1;
    }

    private boolean ignite(ServerLevel level, BlockPos pos) {
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            int ticks = burnTime(level, pos, stack);
            if (ticks <= 0) {
                continue;
            }
            var remainder = stack.getCraftingRemainder();
            if (remainder != null) {
                // A single item frees its own slot. Leave stacked fuel intact
                // if the inventory cannot also hold its container.
                int destination = stack.getCount() == 1 ? slot : firstEmpty();
                ItemStack container = remainder.create();
                if (destination < 0 || container.getCount() > inventory.getMaxStackSize(container)) {
                    continue;
                }
                inventory.removeItem(slot, 1);
                inventory.setItem(destination, container);
            } else {
                inventory.removeItem(slot, 1);
            }
            remaining = ticks;
            return true;
        }
        return false;
    }

    private static int burnTime(ServerLevel level, BlockPos pos, ItemStack stack) {
        if (!stack.has(DataComponents.COOKING_FUEL)) {
            return 0;
        }
        return new FuelLookup(pos).getBurnDuration(level, stack);
    }

    // 26.3 resolves burn time in the cooking container's loot context. Use the
    // ordinary furnace implementation without placing or ticking a world block.
    private static final class FuelLookup extends FurnaceBlockEntity {
        FuelLookup(BlockPos pos) {
            super(pos, Blocks.FURNACE.defaultBlockState());
        }

        @Override
        public int getBurnDuration(ServerLevel level, ItemStack stack) {
            return super.getBurnDuration(level, stack);
        }
    }

    void save(ValueOutput output) {
        ContainerHelper.saveAllItems(output, base.getItems());
        if (!chest.isEmpty()) {
            output.store("DroneChest", ItemStack.CODEC, chest.getItem(0));
            ContainerHelper.saveAllItems(output.child("ExtraCargo"), extra.getItems());
        }
        output.putInt("BurnTicks", remaining);
        output.putBoolean("Powered", enabled);
    }

    void load(ValueInput input, boolean original) {
        inventory.clearContent();
        chest.clearContent();
        if (!original) {
            remaining = 0;
            enabled = false;
            return;
        }
        ContainerHelper.loadAllItems(input, base.getItems());
        input.read("DroneChest", ItemStack.CODEC).filter(stack -> stack.is(Items.CHEST) && stack.getCount() == 1)
                .ifPresent(stack -> {
                    chest.setItem(0, stack);
                    ContainerHelper.loadAllItems(input.childOrEmpty("ExtraCargo"), extra.getItems());
                });
        remaining = Math.max(0, input.getIntOr("BurnTicks", 0));
        enabled = input.getBooleanOr("Powered", false);
    }
}
