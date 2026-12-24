package com.blockdrones;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;

/** GameTest waits for the chunks intersecting its structure. Keep elevated work in those columns too. */
final class TestArena {
    private TestArena() {}

    static BlockPos center(GameTestHelper test, int height) {
        var center = test.getRelativeBounds().getCenter();
        return BlockPos.containing(center.x, height, center.z);
    }

    static void requireSpace(GameTestHelper test, BlockPos absolute, int xRadius, int zRadius) {
        var bounds = test.getBounds();
        test.assertTrue(absolute.getX() - xRadius >= bounds.minX && absolute.getX() + xRadius < bounds.maxX
                        && absolute.getZ() - zRadius >= bounds.minZ && absolute.getZ() + zRadius < bounds.maxZ,
                "fixture needs +/-" + xRadius + " X, +/-" + zRadius + " Z at " + test.relativePos(absolute));
    }

    static <T extends Mob> T target(GameTestHelper test, EntityType<T> type, BlockPos absolute) {
        requireSpace(test, absolute, 1, 1);
        var target = test.spawnWithNoFreeWill(type, test.relativePos(absolute));
        test.assertTrue(test.getLevel().getEntity(target.getUUID()) == target,
                "target tracked at " + test.relativePos(absolute));
        return target;
    }

    // Vanilla clears the structure volume, but does not clear drops from elevated fixtures.
    static void clearDrops(GameTestHelper test, BlockPos origin) {
        var box = test.getBounds();
        var layer = new AABB(box.minX, origin.getY() - 4, box.minZ, box.maxX, origin.getY() + 8, box.maxZ);
        for (var item : test.getLevel().getEntitiesOfClass(ItemEntity.class, layer)) item.discard();
    }
}
