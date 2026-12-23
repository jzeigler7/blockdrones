package com.blockdrones;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import net.minecraft.core.UUIDUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A sweep fixes its plane and phase at acquisition. Saved manual angles are the fallback. */
final class Ring {
    int count = 24;
    int heading;
    int tilt;
    private static final int MAX_SAMPLES = 12;
    private static final int MAX_HITS = LaserEmitter.Mode.CANNON.tenths / LaserEmitter.Mode.RING.tenths;
    private final List<UUID> hits = new ArrayList<>(MAX_HITS);
    private int step;
    private int interval;
    private Vec3 forward = Vec3.ZERO;
    private Vec3 across = Vec3.ZERO;

    void start() {
        double yaw = Math.toRadians(heading);
        double pitch = Math.toRadians(tilt);
        forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        across = new Vec3(-Math.cos(yaw) * Math.cos(pitch), Math.sin(pitch), -Math.sin(yaw) * Math.cos(pitch));
        // Even a single shot sweeps all the way around, including the arc back to zero.
        interval = Math.ceilDiv(20, count);
        hits.clear();
        step = 0;
    }

    void start(Vec3 eye, List<LivingEntity> contacts) {
        start();
        if (contacts.isEmpty()) return;
        // Try planes through observed enemy pairs. Anchor a beam on one of them
        // and score the actual beam spacing, without tracing every possible ray.
        var boxes = contacts.stream().map(LivingEntity::getBoundingBox)
                .sorted(Comparator.comparingDouble(box -> box.distanceToSqr(eye)))
                .limit(MAX_SAMPLES).toList();
        var offsets = boxes.stream().map(box -> box.getCenter().subtract(eye)).toList();
        // At opposite ends of a slope the beam passes through both bodies
        // at the same height above their feet. Center-only fits can strike
        // the upper target's supporting block before reaching its feet.
        var levelOffsets = boxes.stream().map(box -> {
            Vec3 center = box.getCenter();
            return new Vec3(center.x, Math.min(center.y, box.minY + DroneEntity.LENS_HEIGHT), center.z).subtract(eye);
        }).toList();
        int best = fit(eye, boxes, offsets, levelOffsets, 0);
        if (best < boxes.size()) fit(eye, boxes, offsets, offsets, best);
    }

    private int fit(Vec3 eye, List<AABB> boxes, List<Vec3> centers, List<Vec3> offsets, int best) {
        for (var offset : offsets) {
            if (offset.lengthSqr() < 1E-8) continue;
            Vec3 first = offset.normalize();
            Vec3 horizontal = new Vec3(-first.z, 0, first.x).normalize();
            for (int i = -1; i < offsets.size(); i++) {
                Vec3 u = first;
                Vec3 v;
                if (i < 0) {
                    if (horizontal.lengthSqr() < 0.99) continue;
                    v = horizontal;
                    u = Vec3.Y_AXIS.cross(v);
                } else {
                    Vec3 other = offsets.get(i);
                    v = other.subtract(u.scale(other.dot(u))).normalize();
                    if (v.lengthSqr() < 0.99) {
                        v = horizontal.lengthSqr() < 0.99 ? Vec3.X_AXIS : horizontal;
                    }
                }
                int score = coverage(eye, boxes, centers, u, v);
                if (score > best) {
                    forward = u;
                    across = v;
                    best = score;
                    if (best == boxes.size()) return best;
                }
            }
        }
        return best;
    }

    private int coverage(Vec3 eye, List<AABB> boxes, List<Vec3> offsets, Vec3 u, Vec3 v) {
        double spacing = 2 * Math.PI / count;
        int hits = 0;
        for (int i = 0; i < boxes.size(); i++) {
            Vec3 offset = offsets.get(i);
            double angle = spacing * Math.round(Math.atan2(offset.dot(v), offset.dot(u)) / spacing);
            Vec3 beam = u.scale(Math.cos(angle)).add(v.scale(Math.sin(angle)));
            if (boxes.get(i).clip(eye, eye.add(beam.scale(LaserRay.ORANGE))).isPresent()) hits++;
        }
        return hits;
    }

    Vec3 direction() {
        double angle = 2 * Math.PI * step / (count * interval);
        return forward.scale(Math.cos(angle)).add(across.scale(Math.sin(angle)));
    }

    boolean complete() {
        return step == count * interval;
    }

    boolean emitting() {
        return step % interval == 0;
    }

    boolean reserveHit(UUID victim) {
        if (hits.size() >= MAX_HITS || hits.contains(victim)) return false;
        hits.add(victim);
        return true;
    }

    void next() {
        step++;
    }

    void save(ValueOutput out, boolean active) {
        out.putInt("RingCount", count);
        out.putInt("RingHeading", heading);
        out.putInt("RingTilt", tilt);
        if (active) {
            out.putInt("RingStep", step);
            out.store("RingForward", Vec3.CODEC, forward);
            out.store("RingAcross", Vec3.CODEC, across);
            out.store("RingHits", UUIDUtil.CODEC.listOf(0, MAX_HITS), hits);
        }
    }

    void load(ValueInput in) {
        count = Math.clamp(in.getIntOr("RingCount", 24), 1, Short.MAX_VALUE);
        heading = Math.floorMod(in.getIntOr("RingHeading", 0), 360);
        tilt = Math.clamp(in.getIntOr("RingTilt", 0), 0, 90);
        start();
        Vec3 u = in.read("RingForward", Vec3.CODEC).orElse(Vec3.ZERO);
        Vec3 v = in.read("RingAcross", Vec3.CODEC).orElse(Vec3.ZERO);
        if (Math.abs(u.lengthSqr() - 1) < 1E-6 && Math.abs(v.lengthSqr() - 1) < 1E-6 && Math.abs(u.dot(v)) < 1E-6) {
            forward = u;
            across = v;
        }
        in.read("RingHits", UUIDUtil.CODEC.listOf(0, MAX_HITS)).ifPresent(hits::addAll);
        step = Math.clamp(in.getIntOr("RingStep", 0), 0, count * interval);
    }
}
