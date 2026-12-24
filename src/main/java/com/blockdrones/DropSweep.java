package com.blockdrones;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** A cut records its actual drops. Later pickups require sight and physical contact. */
final class DropSweep {
    private static final Codec<Map<UUID, BlockPos>> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, BlockPos.CODEC);
    private Map<UUID, BlockPos> drops;
    private UUID chasing;
    private int pursuit;
    private UUID deferred;
    private int retry;
    private double nearest;
    private boolean full;

    DropSweep() {
        drops = new LinkedHashMap<>();
    }

    // Each collector steers independently, but all see the same outstanding
    // drops. A teammate can take over when the original carrier leaves.
    DropSweep(DropSweep shared) {
        drops = shared.drops;
    }

    void join(DropSweep other) {
        if (drops == other.drops) return;
        other.drops.putAll(drops);
        drops = other.drops;
        chasing = null;
    }

    int outstanding(ServerPlayer owner) {
        drops.keySet().removeIf(id -> !(owner.level().getEntity(id) instanceof ItemEntity item)
                || !item.isAlive() || !available(owner, item));
        return drops.size();
    }

    boolean empty() {
        return drops.isEmpty();
    }

    void releaseTarget() {
        chasing = null;
    }

    boolean pursuing() {
        return chasing != null;
    }

    private static boolean available(ServerPlayer owner, ItemEntity item) {
        return item.getTarget() == null || owner.getUUID().equals(item.getTarget()) && DronePickup.reserved(item);
    }

    void record(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof DroneEntity worker)) return;
        for (var item : event.getDrops()) {
            if (drops.size() >= 256) break;
            if (item.getTarget() != null) continue;
            DronePickup.reserve(worker, item);
            drops.put(item.getUUID(), event.getPos().immutable());
        }
    }

    // Only the last worker releases uncollected cargo on cancellation or overflow.
    void release(DroneEntity worker) {
        var level = (ServerLevel) worker.level();
        for (var id : drops.keySet()) {
            if (level.getEntity(id) instanceof ItemEntity item) DronePickup.release(worker, item);
        }
    }

    // Reserve room for the observed yield, taking stack merges into account.
    boolean needsPickup(DroneEntity drone, ServerPlayer owner) {
        if (drops.isEmpty()) return false;
        // A large patch may produce many pickups that merge before collection.
        drops.keySet().removeIf(id -> !(owner.level().getEntity(id) instanceof ItemEntity item) || !item.isAlive());
        if (drops.size() >= 240) return true;
        var cargo = drone.power().inventory();
        var projected = new SimpleContainer(cargo.getContainerSize());
        for (int i = 0; i < cargo.getContainerSize(); i++) projected.setItem(i, cargo.getItem(i).copy());
        for (var id : drops.keySet()) {
            if (owner.level().getEntity(id) instanceof ItemEntity item && item.isAlive() && available(owner, item)
                    && (item.tickCount >= 4000 || !projected.addItem(item.getItem().copy()).isEmpty())) return true;
        }
        int free = 0;
        for (int i = 0; i < projected.getContainerSize(); i++) if (projected.getItem(i).isEmpty()) free++;
        return free == 0;
    }

    boolean full() {
        return full;
    }

    boolean collect(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        return collect(order, drone, owner, null);
    }

    boolean collect(SquadOrder order, DroneEntity drone, ServerPlayer owner, Collection<DropSweep> crew) {
        return collect(order, drone, owner, crew, null);
    }

    // Wall crews pursue one remembered drop at a time. Prefer the current
    // item until it disappears or progress stalls, even as nearby drops fall.
    boolean collect(SquadOrder order, DroneEntity drone, ServerPlayer owner, Collection<DropSweep> crew,
                    Predicate<BlockPos> column) {
        var level = owner.level();
        var reach = DronePickup.reach(drone);
        double best = Double.POSITIVE_INFINITY;
        Vec3 destination = null;
        UUID next = null;
        DropSweep transfer = null;
        if (column != null) {
            if (retry > 0) retry--;
            var source = drops.get(chasing);
            if (source == null || !column.test(source)) chasing = null;
        }
        var pending = drops.entrySet().iterator();
        while (pending.hasNext()) {
            var entry = pending.next();
            if (column != null && (chasing != null && !chasing.equals(entry.getKey())
                    || retry > 0 && entry.getKey().equals(deferred) || !column.test(entry.getValue()))) continue;
            var source = Vec3.atBottomCenterOf(entry.getValue());
            if (!(level.getEntity(entry.getKey()) instanceof ItemEntity item) || !item.isAlive()
                    || !available(owner, item)) {
                if (column != null) chasing = null;
                pending.remove();
                continue;
            }
            if (transfer == null && source.distanceToSqr(drone.position()) > best + 256) continue;
            var point = item.getBoundingBox().getCenter();
            boolean visible = drone.position().closerThan(point, FollowSquads.SIGHT)
                    && new LaserRay(drone.lensPivot(), point).loaded(level, 1)
                    && level.clip(new ClipContext(drone.lensPivot(), point, ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE, drone)).getType() == HitResult.Type.MISS;
            boolean inReach = visible && reach.intersects(item.getBoundingBox());
            if (inReach && DronePickup.eligible(drone, item)) {
                if (DronePickup.take(drone, item)) {
                    pending.remove();
                    order.progress();
                    if (column != null) chasing = null;
                } else {
                    full = true;
                    chasing = null;
                    return crew == null;
                }
                continue;
            }
            DropSweep holder = null;
            if (crew != null) {
                for (var other : crew) {
                    if (other != this && entry.getKey().equals(other.chasing)) {
                        holder = other;
                        break;
                    }
                }
            }
            // Prefer unclaimed items. A free wall helper can take over a
            // visible stack if it saves a substantial flight. Compare with
            // the holder's best approach to avoid trading it back on detours.
            if (holder != null && (column == null || !visible || next != null && transfer == null
                    || drone.position().distanceTo(point) + 4 >= holder.nearest)) continue;
            // Use the cut as the initial search point for an unseen item.
            // Descend over the cell center. A loose item against a wall is within
            // pickup reach there, but the drone cannot fit directly over the item.
            var goal = visible ? Vec3.atBottomCenterOf(item.blockPosition()).with(
                    Direction.Axis.Y, Math.max(item.blockPosition().getY() + 0.04, point.y))
                    : source.add(0, 0.1, 0);
            // A fresh drop can bounce between adjacent cells during its
            // pickup delay. Keep the claim without chasing it inside reach.
            if (column != null && inReach && item.hasPickUpDelay()) goal = drone.position();
            // At the sight boundary the cut may be many blocks above
            // the fallen stack. Keep the last observed destination when
            // sight flickers instead of climbing back toward the cut.
            if (!visible && column != null && entry.getKey().equals(chasing)) goal = order.goal;
            if (!visible && drone.position().closerThan(goal, 0.5)) {
                if (crew == null) {
                    DronePickup.release(drone, item);
                    pending.remove();
                    continue;
                }
                if (column == null) goal = source.add(0, 1.2, 0);
            }
            double cost = goal.distanceToSqr(drone.position()) + (visible ? 0 : 64);
            if (cost < best || transfer != null && holder == null) {
                transfer = holder;
                best = cost;
                destination = goal;
                next = entry.getKey();
            }
        }
        if (next == null) {
            chasing = null;
            return drops.isEmpty();
        }
        if (transfer != null) transfer.releaseTarget();
        if (!next.equals(chasing)) {
            chasing = next;
            pursuit = 0;
            nearest = Double.POSITIVE_INFINITY;
        }
        if (column != null) {
            double distance = drone.position().distanceTo(destination);
            if (distance < nearest - 0.1) {
                nearest = distance;
                pursuit = 0;
            }
            if (++pursuit > 24) {
                deferred = chasing;
                retry = 30;
                chasing = null;
            } else order.goal = destination;
            return false;
        }
        if (++pursuit > (crew != null && crew.size() > 1 ? 45 : 100)) {
            if (crew == null) {
                if (level.getEntity(next) instanceof ItemEntity item) DronePickup.release(drone, item);
                drops.remove(next);
            }
            // Keep a live item on the shared list for another approach.
            chasing = null;
        } else order.goal = destination;
        return false;
    }

    void save(ValueOutput out) {
        out.store("DropSources", CODEC, drops);
    }

    void load(ValueInput in, BlockPos pos) {
        in.read("DropSources", CODEC).ifPresent(drops::putAll);
        in.read("WorkDrops", UUIDUtil.CODEC.listOf()).ifPresent(ids -> ids.forEach(id -> drops.put(id, pos)));
    }
}
