package com.blockdrones;

import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;

enum Duo {
    CALL, FOREIGN, RECYCLE, ARMOR, BUILD, RECLAIM, PLANT, VOLLEY, SHELL, OPEN, DISMISS, RECALL, FARM, MINE, LOG,
    HUNT, SWEEP, SALVO, MOVE, DOCK, POST, DONE;

    static final boolean TACTICS = Boolean.getBoolean("duo.tactics");

    Duo next() {
        if (this == CALL && TACTICS) return HUNT;
        if (this == LOG) return DONE;
        return values()[ordinal() + 1];
    }

    static final boolean PLAY = Boolean.getBoolean("duo.play");
    static final boolean SWAP = Boolean.getBoolean("duo.swap");

    static boolean enabled(String folder) {
        String id = System.getProperty("duo.id", "");
        var dir = Path.of("").toAbsolutePath().normalize();
        return id.matches("[a-f0-9]{32}") && dir.getFileName().toString().equals(folder)
                && dir.getParent().getFileName().toString().equals("duo-" + id);
    }

    static boolean stopping() {
        return Files.exists(Path.of("..", "stop"));
    }

    static String name(int side) {
        return (side < 0) != SWAP ? "Amber" : "Blue";
    }

    static BlockPos wall(int side) {
        return new BlockPos(side < 0 ? -1 : 2, 64, 10);
    }

    BlockPos target(int side) {
        return switch (this) {
            case FOREIGN -> wall(-side).above();
            case BUILD -> wall(side).below();
            case PLANT -> new BlockPos(11 * side, 63, 5);
            case HUNT -> new BlockPos(side * 7, 64, 10);
            case MOVE -> new BlockPos(side * 2, 63, 8);
            case DOCK -> new BlockPos(side * 10, 64, 5);
            case POST -> new BlockPos(side * 5, 63, 6);
            case SALVO, SWEEP, VOLLEY -> new BlockPos(4 * side, 69, 22);
            case FARM -> SWAP ? new BlockPos(2 * side, 64, 12) : new BlockPos(8 * side, 64, 8);
            case RECYCLE, RECLAIM -> SWAP ? wall(side).east(-side).above(side < 0 ? 2 : 0) : wall(side).above();
            case MINE -> new BlockPos(side * 2, 64, 14);
            case LOG -> new BlockPos(15 * side, 65, 10);
            default -> wall(side).above();
        };
    }

    SquadAction action(int side) {
        return switch (this) {
            case BUILD -> SquadAction.WALL;
            case PLANT -> SquadAction.PLNT;
            case SWEEP -> SquadAction.RING;
            case SALVO -> side < 0 ? SquadAction.CLU : SquadAction.CAN;
            case VOLLEY -> side < 0 ? SquadAction.RAP : SquadAction.STD;
            case FOREIGN, RECYCLE, RECLAIM -> SquadAction.RCLW;
            case ARMOR -> SquadAction.ARMR;
            case SHELL, OPEN -> SquadAction.SHEL;
            default -> null;
        };
    }
}
