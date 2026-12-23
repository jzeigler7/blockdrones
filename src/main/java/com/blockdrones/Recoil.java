package com.blockdrones;

import java.util.ArrayDeque;
import java.util.List;

import net.minecraft.core.Direction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Superpose short impulses without restarting an earlier beam's braking phase. */
final class Recoil {
    private static final int TICKS = 14;
    private final ArrayDeque<Vec3> steps = new ArrayDeque<>();

    Vec3 add(Vec3 displacement) {
        // Apply the launch now. Queue only the braking tail so a second shot cannot
        // advance any earlier shot twice in one tick.
        int pending = steps.size();
        double initial = Math.pow(1 - 1.0 / TICKS, 3);
        double previous = initial;
        for (int i = 2; i <= TICKS; i++) {
            double next = Math.pow(1 - i / (double) TICKS, 3);
            Vec3 step = displacement.scale(previous - next);
            steps.addLast(i - 1 <= pending ? steps.removeFirst().add(step) : step);
            previous = next;
        }
        return displacement.scale(1 - initial);
    }

    boolean moving() {
        return !steps.isEmpty();
    }

    Vec3 advance() {
        return steps.removeFirst();
    }

    void collide(boolean horizontal, boolean vertical) {
        if (!horizontal && !vertical) return;
        for (int i = steps.size(); i > 0; i--) {
            Vec3 step = steps.removeFirst();
            if (horizontal) step = new Vec3(0, step.y, 0);
            if (vertical) step = step.with(Direction.Axis.Y, 0);
            steps.addLast(step);
        }
    }

    void clear() {
        steps.clear();
    }

    void save(ValueOutput out) {
        if (moving()) out.store("RecoilSteps", Vec3.CODEC.listOf(1, TICKS), List.copyOf(steps));
    }

    void load(ValueInput in) {
        clear();
        in.read("RecoilSteps", Vec3.CODEC.listOf(1, TICKS))
                .filter(list -> list.stream().mapToDouble(Vec3::length).sum() <= 10)
                .ifPresentOrElse(steps::addAll, () -> in.read("LaserRecoil", Vec3.CODEC)
                        .filter(v -> v.lengthSqr() <= 36).ifPresent(v -> steps.addFirst(add(v))));
    }
}
