package com.blockdrones;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** One monotonic display number sequence for all dimensions of a save. */
final class DroneIds extends SavedData {
    private static final SavedDataType<DroneIds> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "drone_ids"),
            () -> new DroneIds(0),
            Codec.LONG.fieldOf("last_id").codec().xmap(DroneIds::new, ids -> ids.lastId));

    private long lastId;

    private DroneIds(long lastId) {
        this.lastId = lastId;
    }

    static long next(ServerLevel level) {
        var ids = level.getServer().getDataStorage().computeIfAbsent(TYPE);
        ids.lastId = Math.incrementExact(ids.lastId);
        ids.setDirty();
        return ids.lastId;
    }
}
