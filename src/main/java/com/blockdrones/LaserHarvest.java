package com.blockdrones;

import com.blockdrones.DroneModule.Family;
import com.blockdrones.LaserEmitter.Result;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.GameMasterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;
import org.jspecify.annotations.Nullable;

/** Resolve the physical module and the vanilla stack used for this one loot roll together. */
record LaserHarvest(ItemStack module, ItemStack tool, int wear, int cooldown) {
    static LaserHarvest choose(LaserEmitter emitter, BlockState state) {
        // Stable precedence even when data packs put a block in several tool tags.
        for (Family family : new Family[]{Family.EXTRACTION, Family.AGRICULTURAL}) {
            ItemStack stack = emitter.modules.getItem(family.ordinal());
            if (!family.accepts(stack)) {
                continue;
            }
            var selection = tool(stack, family, state);
            if (selection != null) return selection;
        }
        return new LaserHarvest(ItemStack.EMPTY, ItemStack.EMPTY, 0, 50);
    }

    static @Nullable LaserHarvest tool(ItemStack stack, Family family, BlockState state) {
        var tier = ((DroneModule) stack.getItem()).tier;
        Item[] tools = family == Family.EXTRACTION ? new Item[]{tier.pick, tier.axe, tier.shovel} : new Item[]{tier.hoe};
        for (Item item : tools) {
            var tool = new ItemStack(item);
            if (tool.isCorrectToolForDrops(state)) {
                return new LaserHarvest(stack, tool, item == tier.shovel ? DroneModule.UNIT / 3 : DroneModule.UNIT,
                        tier.cooldown);
            }
        }
        return null;
    }

    Result perform(ServerLevel level, DroneEntity drone, ServerPlayer owner, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getDestroySpeed(level, pos) < 0 || state.getBlock() instanceof GameMasterBlock
                || !owner.mayInteract(level, pos) || !EventHooks.canEntityGrief(level, drone)
                || !state.canEntityDestroy(level, pos, drone)) {
            return Result.PROTECTED;
        }
        if (tool.isEmpty() && state.requiresCorrectToolForDrops()) {
            return Result.TIER;
        }
        if (wear > 0 && DroneModule.remaining(module) < wear) {
            return Result.WORN;
        }
        if (!EventHooks.onEntityDestroyBlock(drone, pos, state)
                || CommonHooks.fireBlockBreak(level, owner.gameMode.getGameModeForPlayer(), owner, pos, state).isCanceled()
                || level.getBlockState(pos) != state) {
            return Result.PROTECTED;
        }
        var tile = level.getBlockEntity(pos);
        if (!state.onDestroyedByPlayer(level, pos, owner, tool, true, state.getFluidState())) {
            return Result.PROTECTED;
        }
        if (wear > 0) {
            DroneModule.spend(module, wear);
            drone.emitter.modules.setChanged();
        }
        state.getBlock().destroy(level, pos, state);
        Block.dropResources(state, level, pos, tile, drone, tool);
        return Result.HARVESTED;
    }
}
