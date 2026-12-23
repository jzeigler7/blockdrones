package com.blockdrones;

import java.util.Locale;
import com.blockdrones.LaserEmitter.Mode;

/** A control has no ItemStack representation. Real inventory contents always win. */
public enum SquadAction {
    STD("Standard Shot", "One shot / combat module", Mode.STANDARD, 0xffffad57),
    SHEL("Defensive Shell", "Toggle cover / healthy followers", null, 0xff79e2ec),
    RAP("Rapid Strike", "One rapid shot / combat module", Mode.RAPID, 0xffffdd54),
    CAN("Cannon Shot", "5 s charge / combat module, >2 HP", Mode.CANNON, 0xffff7565),
    CLU("Cluster Shot", "Six beams / combat module", Mode.CLUSTER, 0xffff9762),
    RING("Ring Sweep", "Configured sweep / combat module", Mode.RING, 0xffdea1ff),
    WALL("Construct Shield", "3 x 2 cover / solid blocks in cargo", null, 0xff99e48c);

    public final String title, hint;
    public final int color;
    final Mode mode;

    SquadAction(String title, String hint, Mode mode, int color) {
        this.title = title;
        this.hint = hint;
        this.color = color;
        this.mode = mode;
    }

    public static SquadAction parse(String value) {
        for (var action : values()) if (action.name().equals(value.toUpperCase(Locale.ROOT))) return action;
        return null;
    }
}
