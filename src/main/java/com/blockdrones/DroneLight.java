package com.blockdrones;

/** Provisional visual thresholds. Only the stage is sent to observers. */
public enum DroneLight {
    OFF, RED, ORANGE, YELLOW, GREEN, BLUE;

    private static final DroneLight[] STAGES = values();

    static DroneLight decode(byte stage) {
        return STAGES[stage];
    }

    static DroneLight fuel(long ticks) {
        long minutes = ticks / (20 * 60);
        if (minutes >= 45) return BLUE;
        if (minutes >= 30) return GREEN;
        if (minutes >= 15) return YELLOW;
        if (minutes >= 5) return ORANGE;
        return ticks > 0 ? RED : OFF;
    }

    static DroneLight fraction(float value) {
        if (value >= 0.9F) return BLUE;
        if (value >= 0.7F) return GREEN;
        if (value >= 0.5F) return YELLOW;
        if (value >= 0.25F) return ORANGE;
        return RED;
    }
}
