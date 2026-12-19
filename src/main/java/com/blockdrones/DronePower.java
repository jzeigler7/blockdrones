package com.blockdrones;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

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
    private final SimpleContainer inventory = new SimpleContainer(SLOTS);
    private int remaining;
    private boolean enabled;

    boolean enabled() {
        return enabled;
    }

    int remaining() {
        return remaining;
    }

    SimpleContainer inventory() {
        return inventory;
    }

    ItemStack takeStack() {
        for (int slot = inventory.getContainerSize() - 1; slot >= 0; slot--) {
            if (!inventory.getItem(slot).isEmpty()) {
                return inventory.removeItemNoUpdate(slot);
            }
        }
        return ItemStack.EMPTY;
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
                int destination = stack.getCount() == 1 ? slot : inventory.getItems().indexOf(ItemStack.EMPTY);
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
        ContainerHelper.saveAllItems(output, inventory.getItems());
        output.putInt("BurnTicks", remaining);
        output.putBoolean("Powered", enabled);
    }

    void load(ValueInput input, boolean original) {
        inventory.clearContent();
        if (!original) {
            remaining = 0;
            enabled = false;
            return;
        }
        ContainerHelper.loadAllItems(input, inventory.getItems());
        remaining = Math.max(0, input.getIntOr("BurnTicks", 0));
        enabled = input.getBooleanOr("Powered", false);
    }
}
