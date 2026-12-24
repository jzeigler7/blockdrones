package com.blockdrones;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** One ordered squad per owner. A dismissal also covers unloaded members without loading chunks. */
final class FollowSquads extends SavedData {
    private static final int RANGE = FollowCommand.RANGE;
    static final int SIGHT = 32;
    static final int MEMORY_TICKS = 160;
    static final double COLUMN_SPACING = 1.75;
    // Keep rows clear of the default third-person camera four blocks behind the player.
    static final double ROW_SPACING = 2.5;
    private static final SavedDataType<FollowSquads> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "follow_squads"), FollowSquads::new,
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDUtil.CODEC.listOf())
                    .fieldOf("members").codec().xmap(FollowSquads::new, FollowSquads::save));

    static final class Slot {
        int index;
        private int protection;
        private int readiness;
        @Nullable Vec3 goal;
        @Nullable Vec3 position;
        FollowPassage.@Nullable Ticket ticket;
        FollowPassage.@Nullable Exit exit;
        Vec3 lastEye = Vec3.ZERO;
        boolean visible;
        final FollowFlight flight = new FollowFlight();
        Vec3 forward = Vec3.ZERO;
        private long seen;

        Slot(int index) {
            this.index = index;
        }
    }

    private static final class Squad {
        final Map<UUID, Slot> members = new LinkedHashMap<>();
        final FollowPassage passage = new FollowPassage();
        boolean changed = true;
        SquadAction held;
        long checked = Long.MIN_VALUE;

        void prepare(ServerPlayer owner, long now) {
            var action = ActionBar.held(owner);
            if (checked == now && held == action) return;
            checked = now;
            if (held == action && (action == null || now % 5 != 0 && !changed)) return;
            held = action;
            for (var entry : members.entrySet()) {
                var slot = entry.getValue();
                int score = action != null && owner.level().getEntity(entry.getKey()) instanceof DroneEntity d
                        && d.canManage(owner) && d.power().enabled() ? Maneuver.priority(d, action) : 0;
                if (score != slot.readiness) changed = true;
                slot.readiness = score;
            }
        }

        void refreshArmor(DroneEntity drone, Slot slot) {
            var stack = drone.armor().getItem(0);
            int protection = DroneArmor.fits(stack) ? ((DroneArmor) stack.getItem()).protection() : 0;
            if (slot.protection != protection) {
                slot.protection = protection;
                changed = true;
            }
        }

        // Prefer the outermost ring, then its corners. A short final row has its own ends.
        private int depth(int index, int columns) {
            int row = index / columns;
            int width = Math.min(columns, members.size() - row * columns);
            int end = Math.min(index % columns, width - 1 - index % columns);
            int side = Math.min(row, (members.size() - 1) / columns - row);
            return 2 * Math.min(end, side) + (end == side ? 0 : 1);
        }

        void arrange(int columns) {
            if (!changed) return;
            changed = false;
            var drones = new ArrayList<>(members.values());
            drones.sort(Comparator.comparingInt((Slot s) -> s.readiness)
                    .thenComparingInt(s -> s.protection).reversed());
            var positions = new ArrayList<Integer>(drones.size());
            for (int i = 0; i < drones.size(); i++) positions.add(i);
            if (held == null) positions.sort(Comparator.comparingInt(i -> depth(i, columns)));
            else positions.sort(Comparator.comparingInt((Integer i) -> i / columns)
                    .thenComparingDouble(i -> Math.abs(i % columns - (columns - 1) / 2.0)));
            // Preserve recruitment order among ties, including an entirely unarmored squad.
            for (int start = 0; start < drones.size();) {
                int end = start + 1;
                while (end < drones.size() && drones.get(end).readiness == drones.get(start).readiness
                        && drones.get(end).protection == drones.get(start).protection) end++;
                positions.subList(start, end).sort(null);
                for (int i = start; i < end; i++) drones.get(i).index = positions.get(i);
                start = end;
            }
        }
    }

    private final Map<UUID, Squad> squads = new HashMap<>();

    private FollowSquads() {}

    private FollowSquads(Map<UUID, List<UUID>> saved) {
        saved.forEach((owner, ids) -> ids.forEach(id -> add(owner, id)));
    }

    private Map<UUID, List<UUID>> save() {
        Map<UUID, List<UUID>> saved = new HashMap<>();
        squads.forEach((owner, squad) -> saved.put(owner, List.copyOf(squad.members.keySet())));
        return saved;
    }

    static FollowSquads get(ServerLevel level) {
        return level.getServer().getDataStorage().computeIfAbsent(TYPE);
    }

    private void add(UUID owner, UUID id) {
        var squad = squads.computeIfAbsent(owner, ignored -> new Squad());
        if (squad.members.size() >= FollowCommand.CAPACITY) return;
        squad.members.putIfAbsent(id, new Slot(squad.members.size()));
        squad.changed = true;
    }

    void loaded(UUID owner, DroneEntity drone) {
        var squad = squads.get(owner);
        if (squad == null) return;
        var slot = squad.members.get(drone.getUUID());
        if (slot != null) {
            squad.refreshArmor(drone, slot);
            slot.position = drone.position();
        }
    }

    void unloaded(UUID owner, UUID id) {
        var squad = squads.get(owner);
        if (squad == null) return;
        var slot = squad.members.get(id);
        if (slot != null) {
            slot.position = null;
            slot.ticket = null;
            slot.exit = null;
            slot.flight.reset();
        }
    }

    boolean contains(UUID owner, UUID id) {
        var squad = squads.get(owner);
        return squad != null && squad.members.containsKey(id);
    }

    void leave(UUID owner, UUID id) {
        var squad = squads.get(owner);
        if (squad == null) return;
        var removed = squad.members.remove(id);
        if (removed == null) return;
        removed.ticket = null;
        if (squad.members.isEmpty()) squads.remove(owner);
        squad.changed = true;
        setDirty();
    }

    int size(UUID owner) {
        var squad = squads.get(owner);
        return squad == null ? 0 : squad.members.size();
    }

    List<DroneEntity> available(ServerPlayer player) {
        return members(player, false);
    }

    List<DroneEntity> members(ServerPlayer player, boolean includeBusy) {
        var members = new ArrayList<DroneEntity>();
        var squad = squads.get(player.getUUID());
        if (squad == null) return members;
        for (UUID id : squad.members.keySet()) {
            if (player.level().getEntity(id) instanceof DroneEntity drone && drone.canManage(player)
                    && drone.power().enabled() && (includeBusy || drone.order == null && drone.emitter.aim == 0)
                    && !drone.turret.active() && player.distanceToSqr(drone) <= RANGE * RANGE) members.add(drone);
        }
        return members;
    }

    boolean canRecruit(ServerPlayer player, DroneEntity drone, boolean group) {
        return size(player.getUUID()) < FollowCommand.CAPACITY && drone.canManage(player)
                && drone.level() == player.level() && drone.power().enabled() && !drone.following()
                && (group || drone.order == null && drone.turret.state == Turret.State.OFF)
                && player.distanceToSqr(drone) <= RANGE * RANGE && visible(player, drone);
    }

    boolean recruit(ServerPlayer player, DroneEntity drone, boolean group) {
        if (!canRecruit(player, drone, group)) return false;
        join(player, drone);
        return true;
    }

    private void join(ServerPlayer player, DroneEntity drone) {
        drone.cancelOrder();
        drone.turret.stop(drone, Turret.State.OFF);
        drone.emitter.cancel();
        add(player.getUUID(), drone.getUUID());
        loaded(player.getUUID(), drone);
        var forward = Vec3.directionFromRotation(0, player.getYRot());
        if (drone.position().subtract(player.position()).dot(forward) > 0) {
            squads.get(player.getUUID()).members.get(drone.getUUID()).flight.joinFromFront(forward);
        }
        setDirty();
    }

    // A negative count reports dismissal. Never apply both branches to the same gesture.
    int toggle(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return 0;
        // Start the front guards' exit before dismissal removes their FOLLOW orders.
        if (DefenseShell.active(player)) DefenseShell.release(player);
        var previous = squads.remove(player.getUUID());
        if (previous != null) {
            setDirty();
            return -previous.members.size();
        }
        var nearby = player.level().getEntitiesOfClass(DroneEntity.class,
                player.getBoundingBox().inflate(RANGE), d -> d.isOwnedBy(player.getUUID()));
        var byNumber = Comparator.comparingLong(DroneEntity::getDroneNumber);
        nearby.sort(Comparator.comparingDouble((DroneEntity d) -> player.distanceToSqr(d)).thenComparing(byNumber));
        var selected = new ArrayList<DroneEntity>();
        for (var drone : nearby) {
            if (canRecruit(player, drone, true)) selected.add(drone);
            if (selected.size() == FollowCommand.CAPACITY) break;
        }
        // Distance decides who joins. Keep the established formation order among equal armor.
        selected.sort(byNumber);
        for (var drone : selected) join(player, drone);
        return selected.size();
    }

    private static boolean visible(ServerPlayer player, DroneEntity drone) {
        return new LaserRay(player.getEyePosition(), drone.lensPivot()).loaded(player.level(), 0)
                && player.hasLineOfSight(drone, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, drone.lensPivot().y);
    }

    @Nullable Slot observe(DroneEntity drone, @Nullable ServerPlayer player) {
        if (player == null || drone.level() != player.level() || !drone.canManage(player)) return null;
        var squad = squads.get(player.getUUID());
        if (squad == null) return null;
        var slot = squad.members.get(drone.getUUID());
        if (slot == null) return null;
        squad.refreshArmor(drone, slot);
        slot.position = drone.position();
        long now = player.level().getGameTime();
        squad.passage.report(player, squad.members.values(), now);
        int columns = (int) Math.ceil(Math.sqrt(squad.members.size()));
        int lastRow = (squad.members.size() - 1) / columns;
        slot.visible = drone.distanceToSqr(player) <= RANGE * RANGE && visible(player, drone);
        if (!slot.visible) {
            // The route command does not change the last visual sighting or formation yaw.
            if (slot.ticket != null && slot.ticket.current(now)) return slot;
            if (slot.exit != null) {
                slot.exit.clearLane(slot, columns, lastRow - slot.index / columns, now);
                if (slot.exit != null) return slot;
            }
            return slot.goal != null && now - slot.seen <= MEMORY_TICKS ? slot : null;
        }
        slot.seen = now;
        slot.lastEye = player.getEyePosition().subtract(0, DroneEntity.LENS_HEIGHT, 0);
        squad.prepare(player, now);
        squad.arrange(columns);
        var forward = Vec3.directionFromRotation(0, player.getYRot());
        if (slot.exit != null) slot.exit.faceReturn(squad.members.values(), columns, forward);
        int index = slot.index;
        int row = index / columns;
        int width = Math.min(columns, squad.members.size() - row * columns);
        double lateral = (index % columns - (width - 1) / 2.0) * COLUMN_SPACING;
        // Open a clear lane beside the player's head before the trigger is pressed.
        if (row == 0 && slot.readiness > 0 && squad.held != SquadAction.SHEL) {
            lateral += lateral < 0 ? -1.1 : 1.1;
        }
        slot.forward = forward;
        slot.goal = slot.lastEye
                .add(forward.scale(-(row + 1) * ROW_SPACING))
                .add(forward.z * lateral, 0, -forward.x * lateral);
        squad.passage.observe(drone, player, squad.members.values(), now);
        if (slot.exit != null) slot.exit.clearLane(slot, columns, lastRow - row, now);
        return slot;
    }
}
