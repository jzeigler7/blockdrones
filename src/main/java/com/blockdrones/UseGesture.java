package com.blockdrones;

/** Physical input edges only. A pending tap has no effect until its window closes. */
public final class UseGesture {
    private final int doubleMs, holdMs;
    private long deadline;
    private boolean down;

    public UseGesture(int doubleMs, int holdMs) {
        this.doubleMs = doubleMs;
        this.holdMs = holdMs;
    }

    public int press(long now) {
        if (pending() && !down && now <= deadline) {
            reset();
            return SquadCommand.DOUBLE;
        }
        down = true;
        deadline = now + holdMs;
        return 0;
    }

    public int release(long now) {
        if (!down) return 0;
        if (now >= deadline) return poll(now);
        down = false;
        deadline = now + doubleMs;
        return 0;
    }

    public boolean pending() { return deadline != 0; }

    public int poll(long now) {
        if (!pending() || now < deadline) return 0;
        int gesture = down ? SquadCommand.HOLD : SquadCommand.TAP;
        reset();
        return gesture;
    }

    public void reset() {
        down = false;
        deadline = 0;
    }
}
