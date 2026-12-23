package com.blockdrones;

import static com.blockdrones.FollowSquads.COLUMN_SPACING;
import static com.blockdrones.FollowSquads.MEMORY_TICKS;
import static com.blockdrones.FollowSquads.ROW_SPACING;
import static com.blockdrones.FollowSquads.SIGHT;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;

import com.blockdrones.FollowSquads.Slot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Follow a visible entrance, then extend the shared flight path from inside the passage. */
final class FollowPassage {
    private static final int MAX_CELLS = 128;
    private static final double APPROACH = 5.5;
    private static final int REMEMBERED_PASSAGES = 4;
    private static final int SMALL_QUEUE = 12;
    private static final int DISPATCH_LIMIT = FollowCommand.CAPACITY;
    private final FollowTrail trail = new FollowTrail();
    private final ArrayDeque<Route> past = new ArrayDeque<>();
    private @Nullable BlockPos previous;
    private @Nullable Route recent;
    private @Nullable Vec3 lastOwner;

    static final class Exit {
        private final Vec3 center;
        private final Vec3 forward;
        private long tick;
        private @Nullable Vec3 returningOwner;
        private boolean stairReturn;
        private boolean turned;
        private boolean reverseRows;

        // Keep each wing on its own side when the player faces back down the stairs.
        // Reverse both axes for a full rectangle. With a short final row, mirroring
        // only the columns preserves each drone's armor rank on the perimeter.
        void faceReturn(Collection<Slot> members, int columns, Vec3 facing) {
            if (!stairReturn || turned || members.size() <= SMALL_QUEUE || facing.dot(forward) <= 0.5) return;
            turned = true;
            reverseRows = members.size() % columns == 0;
            for (var member : members) {
                if (reverseRows) {
                    member.index = members.size() - 1 - member.index;
                    continue;
                }
                int start = member.index / columns * columns;
                int width = Math.min(columns, members.size() - start);
                member.index = start + width - 1 - member.index % columns;
            }
        }

        Exit(Vec3 center, Vec3 forward, long tick) {
            this.center = center;
            this.forward = forward;
            this.tick = tick;
        }

        void clearLane(Slot slot, int columns, int rowsBehind, long now) {
            var owner = returningOwner != null && !(stairReturn && slot.visible) ? returningOwner : slot.lastEye;
            double ownerDistance = owner.subtract(center).dot(forward);
            if (ownerDistance > SIGHT || now - tick > MEMORY_TICKS) {
                slot.exit = null;
                return;
            }
            // After a U-turn the formation swaps sides. Do not cross the player's
            // path until they have walked past the waiting row.
            var offset = slot.position.subtract(center);
            boolean descending = stairReturn && slot.forward.dot(forward) > 0.5;
            double depth = ROW_SPACING * (1 + (reverseRows ? rowsBehind : slot.index / columns));
            double release = descending
                    ? Math.max(ROW_SPACING * (1 + slot.index / columns), offset.dot(forward)) + 1.5 : 0.85;
            if (returningOwner != null && ownerDistance < release) {
                // Leave the center free for the player and for the rest of the reversing line.
                var side = new Vec3(forward.z, 0, -forward.x);
                double column = slot.index % columns - (columns - 1) / 2.0;
                if (column == 0) {
                    column = 1;
                    depth += ROW_SPACING / 2;
                }
                double lateral = Math.copySign(Math.max(1.6, Math.abs(column) * COLUMN_SPACING), column);
                // A wide queue would otherwise cross the center as the player turns.
                if (stairReturn && Math.abs(offset.dot(side)) > 0.1) {
                    lateral = Math.copySign(Math.abs(lateral), -offset.dot(side));
                }
                slot.goal = center.add(forward.scale(depth)).subtract(side.scale(lateral));
                return;
            }
            if (descending) {
                slot.exit = null;
                return;
            }
            // Compress rows near the exit. A rear center drone must leave room for later arrivals.
            double minimum = 1.15 + 1.25 * rowsBehind;
            double distance = slot.goal.subtract(center).dot(forward);
            if (distance < minimum) slot.goal = slot.goal.add(forward.scale(minimum - distance));
        }
    }

    private final class Route {
        final ArrayList<Vec3> cells = new ArrayList<>();
        final ArrayDeque<Slot> waiting = new ArrayDeque<>();
        long updated;
        @Nullable Exit exit;
        boolean unfinishedStart;
        boolean blocked;
        boolean breached;
        boolean crowded;
        int stalled;
        @Nullable Vec3 stairTarget;
        @Nullable Vec3 stairHeading;
        @Nullable Vec3 ownerHeading;
        @Nullable Slot lastInLine;
        Vec3 owner = Vec3.ZERO;

        // Only the drone physically at the end of the line can discover the next leg.
        // Check adjacent swept cubes. Never aim diagonally across the inside of a corner.
        boolean extend(DroneEntity drone, ServerPlayer player, boolean visible, long now) {
            var here = cells.getLast();
            var level = (ServerLevel) drone.level();
            var forward = stairHeading != null ? stairHeading : here.subtract(cells.get(cells.size() - 2)).normalize();
            stairHeading = null;
            // Finish the second leg of a rise or drop only after reaching the corner.
            if (stairTarget != null) {
                var target = stairTarget;
                stairTarget = null;
                stairHeading = forward;
                return FollowFlight.terrainClear(drone, level, target.subtract(here)) && append(target, now);
            }
            var stair = trail.stair(here, now);
            if (stair != null && stair.direction().dot(forward) >= 0) {
                return followStair(drone, level, stair, here, forward, now);
            }
            var side = new Vec3(forward.z, 0, -forward.x);
            boolean straight = FollowFlight.terrainClear(drone, level, forward);
            boolean left = FollowFlight.terrainClear(drone, level, side.scale(-1));
            boolean right = FollowFlight.terrainClear(drone, level, side);
            boolean wide = here.x % 1 == 0 || here.z % 1 == 0;
            if (wide && (left || right) && (!straight || FollowFlight.terrainClear(drone, level, forward.scale(2)))) {
                var choice = trail.wideDirection(here, forward, now);
                if (choice != null && choice.dot(forward) >= 0 && (!visible || choice.dot(forward) == 0
                        || left && right && !FollowFlight.terrainClear(drone, level, Vec3.Y_AXIS))
                        && FollowFlight.terrainClear(drone, level, choice)
                        && FollowFlight.terrainClear(drone, level, choice.scale(2))) {
                    return append(here.add(choice), now);
                }
            }
            var order = wide ? null : trail.direction(here, now);
            if (order != null && order.dot(forward) >= 0) {
                var next = here.add(order);
                boolean clear = FollowFlight.terrainClear(drone, level, order);
                if (!clear && FollowAccess.panel(drone, player, next)) {
                    clear = FollowFlight.terrainClear(drone, level, order);
                }
                if (!clear && !straight && !left && !right && !breached && order.equals(forward) && order.y == 0
                        && !FollowFlight.terrainClear(drone, level, Vec3.Y_AXIS)) {
                    // Only a previously walked, now sealed passage, never a speculative dig.
                    if (drone.emitter.aim != 0) return false;
                    drone.turn(order, 1);
                    if (++stalled < 20) return true;
                    breached = FollowAccess.breach(drone, player, next);
                    clear = breached && FollowFlight.terrainClear(drone, level, order);
                }
                if (clear && (!visible || forward.y != 0 || order.dot(forward) == 0 || !straight
                        || left && right && !FollowFlight.terrainClear(drone, level, Vec3.Y_AXIS))) {
                    return append(next, now);
                }
                if (!clear) return false;
            }
            // A shaft has no horizontal heading. Wait for a transmitted exit, never
            // interpret the zero side vector as open space.
            if (forward.y != 0) return true;
            if (left && right) {
                // At the outside of a two-wide elbow one side ends just one block away.
                // Only look farther along a side after the first cube is clear.
                left = FollowFlight.terrainClear(drone, level, side.scale(-2));
                right = FollowFlight.terrainClear(drone, level, side.scale(2));
                if (left == right) {
                    // Either a three-wide lane or open space on both sides.
                    exit = new Exit(here, forward, now);
                    updated = now;
                    return true;
                }
            }
            if (!straight && !left && !right) return false;
            return append(here.add(straight ? forward : side.scale(right ? 1 : -1)), now);
        }

        private boolean followStair(DroneEntity drone, ServerLevel level, FollowTrail.Crossing stair,
                                    Vec3 here, Vec3 forward, long now) {
            var start = Vec3.atBottomCenterOf(stair.from());
            if (!here.closerThan(start, 1E-5)) {
                // Move from the center of a double doorway into the pilot's stair lane.
                stairHeading = forward;
                return FollowFlight.terrainClear(drone, level, start.subtract(here)) && append(start, now);
            }
            var target = Vec3.atBottomCenterOf(stair.to());
            var direction = stair.direction();
            stairHeading = direction;
            boolean across = FollowFlight.terrainClear(drone, level, direction);
            if (here.y == target.y) return across && append(target, now);

            // Cross an edge before descending. A riser or lintel can require
            // changing height first. In either case check the second leg on arrival.
            var first = across ? direction : new Vec3(0, target.y - here.y, 0);
            if (!across && !FollowFlight.terrainClear(drone, level, first)) return false;
            stairTarget = target;
            return append(here.add(first), now);
        }

        private boolean append(Vec3 next, long now) {
            if (cells.size() >= MAX_CELLS || cells.contains(next)) return false;
            stalled = 0;
            cells.add(next);
            updated = now;
            return true;
        }

        void queue(Collection<Slot> members, Vec3 forward, long now, @Nullable Route recentRoute) {
            var entry = cells.getFirst();
            var order = new ArrayList<Slot>();
            for (var slot : members) {
                if (slot.position == null || slot.goal == null) continue;
                // The owner can reach a second opening before the tail clears the first.
                // Finish that crossing, remembering at most one subsequent passage.
                var prior = slot.ticket;
                boolean finishing = prior != null && prior.route != recentRoute && prior.current(now)
                        && prior.route.exit != null;
                if (finishing) prior.pending = null;
                if (slot.position.distanceToSqr(entry) > SIGHT * SIGHT) {
                    if (slot.ticket != null && slot.ticket.route == recentRoute) slot.ticket = null;
                    continue;
                }
                if (!finishing) slot.flight.reset();
                slot.exit = null;
                var offset = slot.position.subtract(entry);
                double progress = offset.dot(forward);
                // On reversal, the old waypoint index identifies the exact leg even when
                // several parallel stretches of tunnel pass close to each other.
                if (prior != null && prior.route == recentRoute && prior.next > 0) {
                    slot.ticket = new Ticket(this);
                    int reversed = recentRoute.cells.size() - prior.next + (unfinishedStart ? 1 : 0);
                    slot.ticket.next = Math.clamp(reversed, 1, cells.size());
                    continue;
                }
                // A drone still approaching the bottom belongs outside the stairwell.
                if (ownerHeading != null && unfinishedStart && exit != null && prior != null && prior.route == recentRoute) {
                    slot.ticket = null;
                    slot.exit = exit;
                    continue;
                }
                if (exit != null && slot.position.subtract(exit.center).dot(exit.forward) >= -1E-5
                        && slot.position.distanceToSqr(exit.center) < offset.lengthSqr()) {
                    if (!finishing) slot.ticket = null;
                    slot.exit = exit;
                    continue;
                }
                if (finishing) {
                    prior.pending = this;
                    order.add(slot);
                    continue;
                }
                slot.ticket = new Ticket(this);
                // A drone already inside must reverse in place, never fly back to the new entrance.
                if (progress > 1E-5 && offset.subtract(forward.scale(progress)).lengthSqr() < 0.01) {
                    while (slot.ticket.next < cells.size()
                            && cells.get(slot.ticket.next).subtract(slot.position).dot(forward) <= 1E-5) {
                        slot.ticket.next++;
                    }
                } else {
                    order.add(slot);
                }
            }
            var side = new Vec3(forward.z, 0, -forward.x);
            order.sort(Comparator.comparingDouble(s -> {
                var delta = s.position.subtract(entry);
                // Clear the player's path before bringing in the wings.
                return delta.length() + (Math.abs(delta.dot(side)) < 0.8 ? 0 : 3);
            }));
            waiting.addAll(order);
            crowded = order.size() > SMALL_QUEUE;
            updated = now;
        }

        // A broad formation can have several rows at the mouth. Dispatch a nearby
        // drone instead of waiting for one at the back to fly over every other row.
        void advanceQueue() {
            waiting.removeFirst();
            if (!crowded || exit == null) return;
            var entry = cells.getFirst();
            Slot closest = null;
            double best = Double.POSITIVE_INFINITY;
            int checked = 0;
            for (var candidate : waiting) {
                if (++checked > DISPATCH_LIMIT) break;
                if (candidate.position == null || candidate.ticket == null || candidate.ticket.route != this) continue;
                double distance = candidate.position.distanceToSqr(entry);
                if (distance < best) {
                    closest = candidate;
                    best = distance;
                }
            }
            if (closest != null && closest != waiting.peekFirst()) {
                waiting.remove(closest);
                waiting.addFirst(closest);
            }
        }

        void skipDeparted() {
            while (!waiting.isEmpty()) {
                var ticket = waiting.getFirst().ticket;
                if (ticket != null && (ticket.route == this || ticket.pending == this)) break;
                waiting.removeFirst();
            }
        }
    }

    private void remember(@Nullable Route route) {
        if (route == null || route.blocked || route.exit == null || route.unfinishedStart) return;
        if (past.size() == REMEMBERED_PASSAGES) past.removeLast();
        past.addFirst(route);
    }

    // A trip back through successive tunnels has to clear the lane before the owner
    // reaches each mouth. Recall only previously flown routes and recheck every move.
    private void recall(Vec3 owner, Vec3 movement) {
        for (var route : past) {
            var exit = route.exit;
            if (route.blocked || exit == null || movement.dot(exit.forward) >= -0.02) continue;
            var offset = owner.subtract(exit.center);
            double along = offset.dot(exit.forward);
            if (along < 0 || along > APPROACH || Math.abs(offset.y) > 1.5
                    || offset.subtract(exit.forward.scale(along)).horizontalDistance() > 0.95) continue;
            past.remove(route);
            remember(recent);
            recent = route;
            return;
        }
    }

    private void reverse(Route route, Vec3 owner, Collection<Slot> members, long now, Vec3 direction) {
        var end = route.cells.getLast();
        var back = new Route();
        back.unfinishedStart = route.exit == null;
        if (back.unfinishedStart) back.ownerHeading = route.ownerHeading;
        if (back.unfinishedStart) back.cells.add(end.add(direction));
        back.cells.addAll(route.cells.reversed());
        if (route.unfinishedStart) back.cells.removeLast();
        else {
            var finish = back.cells.getLast();
            back.exit = new Exit(finish, finish.subtract(back.cells.get(back.cells.size() - 2)), now);
            back.exit.returningOwner = owner;
            back.exit.stairReturn = back.ownerHeading != null;
        }
        back.owner = owner;
        back.queue(members, back.cells.get(1).subtract(back.cells.getFirst()), now, route);
        recent = back;
    }

    // Measure a reversal along the local leg, not the chord joining the two mouths.
    private boolean retrace(Vec3 owner, Collection<Slot> members, long now) {
        var last = lastOwner;
        lastOwner = owner;
        if (last == null) return false;
        var movement = owner.subtract(last);
        if (movement.lengthSqr() > SIGHT * SIGHT) {
            past.clear();
            recent = null;
            return false;
        }
        if (recent != null && recent.blocked) recent = null;
        if (movement.lengthSqr() > 0 && (recent == null || recent.exit != null)) recall(owner, movement);
        var route = recent;
        if (route == null) return false;
        var end = route.cells.getLast();
        if (route.exit != null && owner.distanceToSqr(end) > SIGHT * SIGHT) {
            remember(route);
            recent = null;
            return false;
        }
        route.owner = owner;
        if (route.exit == null) route.updated = now;
        if (route.ownerHeading != null) {
            if (route.exit == null) return true;
            // A turn can be beyond the lead drone. Until the owner reaches the lower
            // mouth, these are the same stairs, even on legs the squad never flew.
            var offset = owner.subtract(route.exit.center);
            if (Math.abs(offset.y) > 1.5 || offset.dot(route.exit.forward) < 0) return true;
        }
        if (owner.equals(last)) return route.exit == null;
        int count = route.cells.size();
        var direction = end.subtract(route.cells.get(count - 2)).normalize();
        double along = owner.subtract(end).dot(direction);
        boolean near = Math.abs(owner.y - end.y) <= 1.5
                && owner.subtract(end.add(direction.scale(along))).horizontalDistance() <= 0.95
                && along >= -1 && along <= APPROACH;
        if (!near && route.exit != null) {
            // The owner may be turning back partway along an already known winding tunnel.
            for (int i = count - 2; i > 0; i--) {
                var b = route.cells.get(i);
                var leg = b.subtract(route.cells.get(i - 1));
                var offset = owner.subtract(b);
                double distance = offset.dot(leg);
                // In a two-wide turn the player may hug the opposite wall from the flight lane.
                if (leg.y != 0 || Math.abs(offset.y) > 1.5 || distance < -1 || distance > 0
                        || offset.subtract(leg.scale(distance)).horizontalDistance() > 1.25) continue;
                near = true;
                direction = leg;
                along = distance - (count - 1 - i);
                break;
            }
        }
        if (!near || movement.lengthSqr() > 4) return route.exit == null;
        if (movement.dot(direction) < -0.02) {
            reverse(route, owner, members, now, direction);
            return true;
        }
        if (route.exit != null) {
            if (route.exit.returningOwner != null) route.exit.returningOwner = owner;
            route.updated = route.exit.tick = now;
        }
        return route.exit == null || along < -0.5;
    }

    static final class Ticket {
        private final Route route;
        private @Nullable Route pending;
        private int next;
        private int approachWait;
        private @Nullable Slot ahead;
        private @Nullable Vec3 approachPosition;

        Ticket(Route route) {
            this.route = route;
        }

        boolean current(long now) {
            return !route.blocked && now - route.updated <= MEMORY_TICKS;
        }

        private boolean yieldToOwner(Vec3 position) {
            var entry = route.cells.getFirst();
            var forward = route.cells.get(1).subtract(entry).normalize();
            if (route.owner.subtract(entry).dot(forward) >= 1.45 || Math.abs(route.owner.y - entry.y) > 2) return false;
            var side = new Vec3(forward.z, 0, -forward.x);
            // After a hairpin the owner may be behind the entrance on a different leg.
            if (Math.abs(route.owner.subtract(entry).dot(side)) > 1.45) return false;
            return position.subtract(route.owner).dot(forward) < 0
                    || Math.abs(position.subtract(entry).dot(side)) > 0.8;
        }

        @Nullable Vec3 approach(DroneEntity drone, Slot slot) {
            if (next != 0 || !current(drone.level().getGameTime())) return null;
            route.skipDeparted();
            var entry = route.cells.getFirst();
            if (yieldToOwner(drone.position()) || drone.position().closerThan(entry, 1E-5)) return null;
            var lead = route.waiting.peekFirst();
            if (lead != slot) {
                // A wing can arrive ahead of the assigned leader after the owner turns
                // around. Let it clear the mouth if the leader is pinned behind it.
                if (lead == null || lead.ticket == null || lead.ticket.route != route || lead.ticket.next != 0
                        || lead.ticket.approachWait < 5 || lead.position == null
                        || drone.position().distanceToSqr(entry) >= lead.position.distanceToSqr(entry)
                        || !drone.position().closerThan(entry, 3) || !route.waiting.remove(slot)) return null;
                lead.ticket.approachWait = 0;
                route.waiting.addFirst(slot);
            }
            if (drone.position().equals(approachPosition)) approachWait++;
            else approachWait = 0;
            approachPosition = drone.position();
            return entry;
        }

        // null releases this drone back to normal flight. A zero step holds its place in line.
        @Nullable Vec3 step(DroneEntity drone, Slot slot, ServerPlayer owner) {
            if (!current(drone.level().getGameTime())) return null;
            route.skipDeparted();
            var position = drone.position();
            if (next == 0 && yieldToOwner(position)) return Vec3.ZERO;
            if (next == 0 && route.waiting.peekFirst() != slot) {
                // Close gaps in the queue as it moves. In particular the drone immediately
                // behind a backing player cannot wait for everyone ahead to clear the door.
                var entry = route.cells.getFirst();
                var forward = route.cells.get(1).subtract(entry).normalize();
                double distance = entry.subtract(position).dot(forward);
                // Leave room to reverse a broad formation while the pilot is exploring.
                // Once the exit is known, feed the next rows into the crossing.
                if (route.crowded && route.exit == null) return Vec3.ZERO;
                Vec3 move;
                if (distance >= 1.2) {
                    move = forward.scale(Math.min(DronePower.Drive.FAST.step, distance - 1.15));
                } else if (route.crowded && distance > 1) {
                    var side = new Vec3(forward.z, 0, -forward.x);
                    double lateral = entry.subtract(position).dot(side);
                    if (Math.abs(lateral) < 1.25) return Vec3.ZERO;
                    move = side.scale(Math.copySign(Math.min(DronePower.Drive.FAST.step, Math.abs(lateral) - 1.2), lateral));
                } else return Vec3.ZERO;
                var level = (ServerLevel) drone.level();
                if (FollowFlight.clear(drone, level, move)) return move;
                // The pilot may still be many rows ahead. A low obstacle in one
                // column must not pin that whole column until the pilot returns.
                if (route.crowded && position.y < entry.y + 1.5
                        && !FollowFlight.terrainClear(drone, level, move)) {
                    var rise = Vec3.Y_AXIS.scale(DronePower.Drive.FAST.step);
                    if (FollowFlight.clear(drone, level, rise)) return rise;
                }
                return Vec3.ZERO;
            }
            while (next < route.cells.size() && position.closerThan(route.cells.get(next), 1E-5)) {
                next++;
                // Keep the shared crossing alive while the line is actually advancing.
                route.updated = drone.level().getGameTime();
                if (next == 1) {
                    ahead = route.lastInLine;
                    route.lastInLine = slot;
                }
                if (next == 2 && route.waiting.peekFirst() == slot) route.advanceQueue();
            }
            if (next == route.cells.size() && route.exit == null && !route.extend(drone, owner, slot.visible, drone.level().getGameTime())) {
                route.blocked = true;
                return null;
            }
            if (next == route.cells.size()) {
                if (route.exit == null) {
                    // Leave air between the lens and the wall before firing the extraction beam.
                    if (route.stalled == 1) {
                        var back = route.cells.get(next - 2).subtract(position).scale(0.125);
                        if (FollowFlight.clear(drone, (ServerLevel) drone.level(), back)) return back;
                    }
                    return Vec3.ZERO;
                }
                slot.ticket = pending == null ? null : new Ticket(pending);
                if (slot.ticket == null && slot.exit == null) {
                    slot.exit = route.exit;
                    if (slot.forward.dot(route.exit.forward) < -0.5) slot.flight.joinFromFront(slot.forward);
                }
                return Vec3.ZERO;
            }
            // Leave an empty leg between drones on a climb. Touching cubes at a
            // right angle otherwise have to wait for the entire tail to reverse.
            if (route.ownerHeading != null && route.exit == null && ahead != null && ahead.ticket != null
                    && ahead.ticket.route == route && ahead.ticket.next < next + 3) return Vec3.ZERO;
            var delta = route.cells.get(next).subtract(position);
            if (delta.lengthSqr() > SIGHT * SIGHT) return null;
            // Leave the pilot room to back off from a newly sealed face.
            if (route.exit == null && next == route.cells.size() - 2 && next > 0
                    && delta.length() <= DronePower.Drive.FAST.step) return Vec3.ZERO;
            var direction = delta.normalize();
            slot.forward = direction;
            // Once there is room to spare, match walking speed instead of racing away.
            double lead = position.subtract(route.owner).dot(direction);
            boolean clearing = route.exit != null && route.exit.stairReturn;
            double speed = !clearing && lead > ROW_SPACING ? DronePower.Drive.NORMAL.step : DronePower.Drive.FAST.step;
            var move = delta.length() > speed ? direction.scale(speed) : delta;
            // Flight over a tread takes two moves. Keep enough room to unwind the
            // line when a walking player starts down from a standstill.
            if (route.ownerHeading != null && route.exit == null
                    && position.add(move).closerThan(route.owner.add(0, 1, 0), 4.25)) return Vec3.ZERO;
            double gap = route.exit != null && next == route.cells.size() - 1 ? 0.85 : 1.4;
            if (!clearing && slot.visible && lead < 0 && Math.abs(position.y - route.owner.y) < 2
                    && position.add(move).subtract(route.owner).horizontalDistance() < gap) return Vec3.ZERO;
            var level = (ServerLevel) drone.level();
            if (FollowFlight.clear(drone, level, move)) return move;
            // Wait behind a preceding drone. A closed entrance needs normal obstacle recovery.
            if (!FollowFlight.terrainClear(drone, level, move)) {
                if (delta.lengthSqr() <= 1.00001 && FollowAccess.panel(drone, owner, route.cells.get(next))) {
                    return FollowFlight.clear(drone, level, move) ? move : Vec3.ZERO;
                }
                route.blocked = true;
                return null;
            }
            return Vec3.ZERO;
        }
    }

    void report(ServerPlayer player, Collection<Slot> members, long now) {
        var stair = trail.report(player, now);
        var route = recent;
        if (route != null && !route.blocked) {
            var owner = player.position();
            var delta = owner.subtract(route.owner);
            route.owner = owner;
            if (route.exit != null && route.exit.returningOwner != null) route.exit.returningOwner = owner;
            if (route.exit == null) {
                // A lead drone can be multiple bends behind. Compare consecutive owner
                // movements, never the pitch of a vertical flight step or camera yaw.
                if (route.ownerHeading == null && stair != null) route.ownerHeading = stair.direction();
                if (route.ownerHeading != null && delta.horizontalDistance() > 0.02 && delta.lengthSqr() <= 4) {
                    var heading = new Vec3(delta.x, 0, delta.z).normalize();
                    if (route.ownerHeading.dot(heading) < -0.8) {
                        var end = route.cells.getLast();
                        reverse(route, owner, members, now, end.subtract(route.cells.get(route.cells.size() - 2)));
                        lastOwner = owner;
                        return;
                    }
                    route.ownerHeading = heading;
                }
                return;
            }
            if (route.exit.stairReturn) {
                route.updated = route.exit.tick = now;
                if (owner.subtract(route.exit.center).dot(route.exit.forward) >= 1.5
                        && Math.abs(owner.y - route.exit.center.y) <= 1.5) recent = null;
                return;
            }
        }
        if (stair == null) return;
        // Open stairs have no jambs. Queue at the last flat cell even if the player
        // has just disappeared below the edge of the floor.
        var forward = stair.direction();
        var start = Vec3.atBottomCenterOf(stair.from());
        if (recent != null && !recent.blocked && (recent.exit == null || recent.cells.contains(start))) return;
        remember(recent);
        recent = new Route();
        recent.ownerHeading = forward;
        recent.cells.add(start.subtract(forward));
        recent.cells.add(start);
        recent.owner = player.position();
        recent.queue(members, forward, now, null);
    }

    void observe(DroneEntity drone, ServerPlayer player, Collection<Slot> members, long now) {
        var cell = player.blockPosition();
        if (retrace(player.position(), members, now)) {
            previous = cell;
            return;
        }
        if (cell.equals(previous)) return;
        var from = previous;
        if (from == null) {
            previous = cell;
            return;
        }
        int dx = cell.getX() - from.getX();
        int dz = cell.getZ() - from.getZ();
        if (Math.abs(dx) + Math.abs(dz) != 1 || Math.abs(cell.getY() - from.getY()) > 1) {
            previous = cell;
            return;
        }
        var forward = new Vec3(dx, 0, dz);
        var side = new Vec3(forward.z, 0, -forward.x);
        var center = Vec3.atBottomCenterOf(cell).add(0, 1, 0);
        int left = wall(drone, center, side.scale(-1));
        int right = wall(drone, center, side);
        // Leave an occluded edge for another observer.
        if (left == 0 || right == 0) return;
        previous = cell;
        if (left + right > 3) return;
        center = center.add(side.scale((right - left) * 0.5));
        remember(recent);
        recent = new Route();
        recent.cells.add(center.subtract(forward));
        recent.cells.add(center);
        recent.owner = player.position();
        recent.queue(members, forward, now, null);
    }

    // Trace to the two jambs at the observed crossing, stopping at the first solid face.
    private static int wall(DroneEntity drone, Vec3 center, Vec3 side) {
        var level = (ServerLevel) drone.level();
        var start = drone.lensPivot();
        var eye = center.add(0, 0.5, 0);
        for (int i = 1; i <= 2; i++) {
            var end = eye.add(side.scale(i - 0.4999));
            if (!new LaserRay(start, end).loaded(level, 0)) break;
            var hit = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, drone));
            if (hit.getType() == HitResult.Type.MISS) continue;
            if (hit.getBlockPos().equals(BlockPos.containing(end))) return i;
            if (level.getBlockState(hit.getBlockPos()).getBlock() instanceof DoorBlock
                    && hit.getBlockPos().equals(BlockPos.containing(eye.add(side.scale(i - 1))))) return i;
            if (i == 1) return 0;
            break;
        }
        return 4;
    }
}
