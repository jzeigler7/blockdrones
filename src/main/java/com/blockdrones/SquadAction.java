package com.blockdrones;

import java.util.Locale;
import com.blockdrones.LaserEmitter.Mode;

/** A control has no ItemStack representation. Real inventory contents always win. */
public enum SquadAction {
    STD("Standard Shot", "Tap once / hold for squad fire", Mode.STANDARD, 0xffffad57),
    SHEL("Defensive Shell", "Use to form or release the shell", null, 0xff79e2ec),
    RAP("Rapid Strike", "Hold to fire / sweep to aim", Mode.RAPID, 0xffffdd54),
    CAN("Cannon Shot", "Hold to stagger / locks at charge", Mode.CANNON, 0xffff7565),
    CLU("Cluster Shot", "Hold for rotating six-beam bursts", Mode.CLUSTER, 0xffff9762),
    RING("Ring Sweep", "Configured sweep / combat module", Mode.RING, 0xffdea1ff),
    WALL("Construct Shield", "Tap 3x3 / drag up for height", null, 0xff99e48c),
    PLNT("Plant Saplings", "Tap one / hold for nearby sites", null, 0xff9fea68),
    ARMR("Equip Armor", "Use to swap armor with squad cargo", null, 0xff60bfff),
    RCLW("Recycle Wall", "Aim at a wall / recover its drops", null, 0xff94e6ba);

    public final String title, hint;
    public final int color;
    final Mode mode;

    SquadAction(String title, String hint, Mode mode, int color) {
        this.title = title;
        this.hint = hint;
        this.color = color;
        this.mode = mode;
    }

    public boolean automatic() {
        return mode != null && mode != Mode.RING;
    }

    public static SquadAction parse(String value) {
        for (var action : values()) if (action.name().equals(value.toUpperCase(Locale.ROOT))) return action;
        return null;
    }
}
