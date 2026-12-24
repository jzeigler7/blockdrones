package com.blockdrones;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import com.blockdrones.DroneModule.Family;
import com.blockdrones.LaserEmitter.Mode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** One job per chassis. All transitions and reservations run on the level thread. */
final class SquadOrder {
    enum Kind { MOVE, POST, DOCK, MINE, FARM_CROPS, KILL, ACTION, LOG, LOG_AREA }

    private static final Map<ServerLevel, Map<Object, UUID>> CLAIMS = new WeakHashMap<>();
    final Kind kind;
    final BlockPos origin;
    private final UUID victim;
    Maneuver action;
    private final FollowFlight flight = new FollowFlight();
    private FollowFlight.LocalRoute approachRoute;
    private Vec3 detourGoal;
    final HarvestJob work;
    final LogJob logging;
    Vec3 goal;
    private Vec3 sight;
    private int ticks, lost;

    private SquadOrder(Kind kind, BlockPos origin, UUID victim, Vec3 goal, BlockState state) {
        this.kind = kind;
        this.origin = origin;
        this.victim = victim;
        this.goal = goal;
        sight = origin == null ? Vec3.ZERO : Vec3.atCenterOf(origin);
        logging = kind == Kind.LOG || kind == Kind.LOG_AREA ? new LogJob(origin, state, kind == Kind.LOG_AREA) : null;
        work = kind == Kind.MINE || kind == Kind.FARM_CROPS ? new HarvestJob(origin, state, kind == Kind.FARM_CROPS) : null;
    }

    static void temporary(DroneEntity drone, Maneuver action, Vec3 goal) {
        var order = new SquadOrder(Kind.ACTION, null, null, goal, null);
        order.action = action;
        drone.order = order;
    }

    static boolean claimed(ServerLevel level, Object key) {
        return claimant(level, key) != null;
    }

    static UUID claimant(ServerLevel level, Object key) {
        return CLAIMS.getOrDefault(level, Map.of()).get(key);
    }

    boolean reserve(DroneEntity drone) {
        var level = (ServerLevel) drone.level();
        var id = drone.getUUID();
        Object key = victim == null ? origin : victim;
        if (logging != null && logging.assisting()) return logging.reserve(drone, origin);
        if (!claim(level, id, key)) return false;
        if (work != null) work.reserve(drone, origin);
        if (logging != null && !logging.reserve(drone, origin)) {
            unclaim(level, id, key);
            return false;
        }
        return true;
    }

    static boolean claim(ServerLevel level, UUID id, Object key) {
        var claims = CLAIMS.computeIfAbsent(level, ignored -> new HashMap<>());
        return claims.putIfAbsent(key, id) == null;
    }

    void release(DroneEntity drone) {
        if (logging != null) logging.release(drone, origin);
        if (work != null) work.release(drone, origin);
        if (action != null && action.planting != null) action.planting.release(drone);
        if (action != null && action.wall != null) action.wall.release(drone);
        if (action != null && action.recycling != null) action.recycling.release(drone);
        if (origin != null) unclaim((ServerLevel) drone.level(), drone.getUUID(), victim == null ? origin : victim);
    }

    static void unclaim(ServerLevel level, UUID id, Object key) {
        var claims = CLAIMS.get(level);
        if (claims != null) claims.remove(key, id);
    }

    static int armor(DroneEntity drone) {
        var stack = drone.armor().getItem(0);
        return DroneArmor.fits(stack) ? ((DroneArmor) stack.getItem()).protection() : 0;
    }

    private boolean sufficient(DroneEntity drone, ItemStack stack) {
        for (var mode : Mode.values()) {
            if (mode == Mode.HARVEST || (kind == Kind.KILL ? mode != Mode.STANDARD && mode != Mode.RAPID
                    : !drone.turret.allows(mode))) continue;
            if (mode == Mode.CANNON && drone.getHealth() <= LaserEmitter.CANNON_STRAIN) continue;
            if (DroneModule.remaining(stack) >= mode.cost(stack)) return true;
        }
        return false;
    }

    private boolean combat() {
        return kind == Kind.POST || kind == Kind.DOCK || kind == Kind.KILL;
    }

    static boolean approach(DroneEntity drone, Vec3 goal) {
        var level = (ServerLevel) drone.level();
        if (!new LaserRay(drone.position(), goal).loaded(level, 1)) return false;
        Vec3 delta = goal.subtract(drone.position());
        if (delta.lengthSqr() < 1E-6 || FollowFlight.terrainClear(drone, level, delta.normalize().scale(0.2))) return true;
        for (var direction : net.minecraft.core.Direction.values()) {
            if (FollowFlight.terrainClear(drone, level, direction.getUnitVec3().scale(0.2))) return true;
        }
        return false;
    }

    private boolean ready(DroneEntity drone, ServerPlayer player, LivingEntity mob) {
        var level = player.level();
        if (!approach(drone, goal)) return false;
        var power = drone.power();
        var estimate = power.estimate(level, drone.blockPosition());
        if (estimate.hoverTicks(power.remaining()) < 10 + drone.position().distanceTo(goal) * 6) return false;
        if (combat() && !DirectiveEquipment.available(drone, Family.COMBAT, stack -> sufficient(drone, stack))) return false;
        if (mob != null && !Turret.hostile(drone, player, mob)) return false;
        if (logging != null) return estimate.freeSlots() > 0 && logging.ready(drone);
        return work == null || estimate.freeSlots() > 0 && work.ready(drone);
    }

    static String assign(ServerPlayer player, Kind kind, BlockPos pos, LivingEntity mob) {
        var level = player.level();
        boolean tree = kind == Kind.LOG || kind == Kind.LOG_AREA;
        var claim = claimant(level, mob == null ? pos : mob.getUUID());
        DroneEntity lead = null;
        HarvestJob patch = null;
        if (claim != null) {
            if (!(level.getEntity(claim) instanceof DroneEntity busy) || !busy.canManage(player)
                    || busy.order == null) return "Target already assigned";
            if (kind == Kind.FARM_CROPS && busy.order.kind == kind) {
                var bed = HarvestJob.nearbyBed(player, pos);
                if (bed == null) return "No other visible ripe crop";
                patch = busy.order.work;
                pos = bed;
            } else if (tree && busy.order.logging != null && busy.order.logging.accepts(pos, level.getBlockState(pos))) lead = busy;
            else return "Target already assigned";
        } else if (tree) {
            lead = LogJob.leader(player, pos, level.getBlockState(pos));
        }
        var state = level.getBlockState(pos);
        if ((tree || kind == Kind.MINE || kind == Kind.FARM_CROPS) && (!player.mayBuild()
                || state.getDestroySpeed(level, pos) < 0 || state.hasBlockEntity())) return "Cannot harvest here";
        Vec3 goal = Vec3.atBottomCenterOf(pos.above(kind == Kind.DOCK ? 1 : 2));
        if (tree) {
            goal = lead == null ? LogJob.approach(level, player.position(), pos)
                    : lead.order.logging.station(level, lead.order.goal);
            if (goal == null) return "No clear approach to trunk";
        } else if (mob == null && !vacant(level, goal)) {
            if (kind == Kind.DOCK) return "Tripod occupied or blocked";
            goal = goal.add(0, -1, 0);
            if (!vacant(level, goal) || kind == Kind.MINE || kind == Kind.FARM_CROPS) return "No clear hover space";
        }
        var order = new SquadOrder(kind, pos, mob == null ? null : mob.getUUID(), goal, state);
        if (lead != null) order.logging.assist(lead, goal);
        var members = FollowSquads.get(level).available(player);
        Comparator<DroneEntity> rank = Comparator.comparingDouble(d -> order.combat() ? -armor(d) - d.getHealth()
                : order.work == null && !tree ? 0 : -d.power().estimate(level, d.blockPosition()).freeSlots());
        members.sort(rank.thenComparingDouble(d -> d.position().distanceToSqr(order.goal))
                .thenComparingLong(DroneEntity::getDroneNumber));
        for (var drone : members) {
            if (!order.ready(drone, player, mob)) continue;
            if (!order.reserve(drone)) return "Target already assigned";
            if (patch != null) order.work.join(patch);
            if (order.combat()) DirectiveEquipment.module(drone, Family.COMBAT, stack -> order.sufficient(drone, stack));
            if (mob != null) order.sight = mob.getBoundingBox().getCenter();
            drone.leaveSquad();
            drone.turret.stop(drone, Turret.State.OFF);
            drone.order = order;
            return "BD-" + drone.getDroneNumber() + "  " + kind + "  " + pos.toShortString();
        }
        return members.isEmpty() ? "No available powered FOLLOW drone" : "Check fuel, path, cargo and modules for " + kind;
    }

    static boolean vacant(ServerLevel level, Vec3 feet) {
        var box = new AABB(feet.add(-0.5, 0, -0.5), feet.add(0.5, 1, 0.5)).deflate(1E-5);
        return level.isInWorldBounds(BlockPos.containing(feet)) && level.getWorldBorder().isWithinBounds(box)
                && new LaserRay(feet, feet).loaded(level, 1) && level.noCollision(null, box)
                && !level.containsAnyLiquid(box) && level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && !e.isSpectator()).isEmpty();
    }

    Vec3 move(DroneEntity drone, ServerLevel level) {
        if (action != null && !drone.following()) return Vec3.ZERO;
        if (drone.emitter.aim > 0 || drone.position().closerThan(goal, shielding() ? 1E-6 : 0.001)) return Vec3.ZERO;
        if (shielding()) return action.shell.step(drone, level, goal);
        if (kind == Kind.FARM_CROPS && !drone.faceBeds()) return Vec3.ZERO;
        boolean recycler = action != null && action.recycling != null;
        boolean collecting = recycler && action.recycling.pursuing(drone);
        if ((recycler || kind == Kind.FARM_CROPS) && approachRoute != null) {
            // A falling stack changes height every tick. Keep the same local
            // route through small changes so each sidestep can finish before
            // steering back to the stack. Reacquire on arrival or a cell away.
            if (goal.equals(detourGoal) || collecting && goal.x == detourGoal.x && goal.z == detourGoal.z
                    && Math.abs(goal.y - detourGoal.y) < 1 && !drone.position().closerThan(detourGoal, 0.001)) {
                return approachRoute.step(drone, level, detourGoal);
            }
            approachRoute = null;
        }
        // A line of collectors hovering shoulder to shoulder can block
        // every horizontal approach to the last item. Use the clear space
        // below them instead of waiting to align exactly over it.
        if (collecting
                || goal.y < drone.getY() && (work != null && work.pursuing() || logging != null && logging.pursuing())) {
            var delta = goal.subtract(drone.position());
            double step = DronePower.Drive.FAST.step;
            var direct = delta.length() <= step ? delta : delta.normalize().scale(step);
            if (FollowFlight.clear(drone, level, direct)) return direct;
            var down = new Vec3(0, Math.max(-step, delta.y), 0);
            if (delta.y < -0.001 && FollowFlight.clear(drone, level, down)) return down;
            // Formation steering would climb over the neighboring drone,
            // then the pickup descent would undo that climb next tick.
            // Complete a checked detour before descending again.
            if (recycler) return detour(drone, level);
        }
        // Two adjacent beds are exactly one chassis apart. Align a
        // fractional horizontal error before climbing into the work plane,
        // otherwise the two swept boxes can pin one another indefinitely.
        if (work != null && goal.y > drone.getY()) {
            double step = DronePower.Drive.FAST.step;
            var flat = goal.subtract(drone.position()).with(Direction.Axis.Y, 0);
            if (flat.lengthSqr() > 1E-10 && (flat.length() < step
                    || goal.y - drone.getY() > step && !FollowFlight.clear(drone, level, new Vec3(0, step, 0)))) {
                var slide = flat.length() > step ? flat.normalize().scale(step) : flat;
                if (FollowFlight.clear(drone, level, slide)) return slide;
            }
        }
        Vec3 destination = goal;
        // First clear the plate, crop or owner's head. Descend only over the destination.
        if (goal.y < drone.getY() && goal.subtract(drone.position()).horizontalDistance() > 0.01) {
            destination = new Vec3(goal.x, drone.getY(), goal.z);
        }
        // A builder can be less than a block from its perch with a floating
        // block between them. The ordinary formation steering waits there.
        if (action != null && action.wall != null) {
            if (approachRoute == null && !FollowFlight.terrainClear(drone, level,
                    destination.subtract(drone.position()).normalize().scale(DronePower.Drive.FAST.step))) {
                approachRoute = new FollowFlight.LocalRoute(Math.min(goal.y, drone.getY()) - 1);
            }
            if (approachRoute != null) return approachRoute.step(drone, level, goal);
        }
        var step = flight.navigate(drone, level, destination, true);
        // A planter or cutter blocked both ahead and above needs a
        // lateral route. Waiting in place can pin the final cutter forever.
        boolean pinned = (recycler || kind == Kind.FARM_CROPS && !work.pursuing()) && step.lengthSqr() < 1E-10;
        if (pinned || (kind == Kind.FARM_CROPS || recycler) && step.y > 0 && drone.getY() >= goal.y + 1) {
            return detour(drone, level);
        }
        return step;
    }

    private Vec3 detour(DroneEntity drone, ServerLevel level) {
        detourGoal = goal;
        approachRoute = new FollowFlight.LocalRoute(Math.min(drone.getY(), goal.y) - 1);
        return approachRoute.step(drone, level, goal);
    }

    boolean shielding() {
        return action != null && action.shell != null;
    }

    void progress() {
        ticks = 0;
    }

    void tick(DroneEntity drone, ServerPlayer owner) {
        var level = (ServerLevel) drone.level();
        if (owner == null || owner.level() != level || !drone.canManage(owner) || !drone.power().enabled()
                || !shielding() && ++ticks > (action != null || work != null || logging != null ? 1200 : 600)
                || action == null && !level.isLoaded(origin)
                || !level.getWorldBorder().isWithinBounds(BlockPos.containing(goal))) {
            stop(drone, owner, "Order interrupted");
            return;
        }
        if (action != null) {
            if (!drone.following()) drone.cancelOrder();
            else action.tick(this, drone, owner);
        } else if (logging != null) {
            logging.tick(this, drone, owner);
        } else if (work != null) {
            work.tick(this, drone, owner);
        } else if (kind == Kind.KILL) {
            pursue(drone, owner);
        } else if (drone.position().closerThan(goal, 0.001)) {
            if (kind == Kind.DOCK && (!owner.mayInteract(level, origin) || !drone.docked()
                    || !level.getBlockState(origin).is(Blockdrones.TRIPOD.get()))) {
                stop(drone, owner, "Tripod unavailable");
                return;
            }
            if (kind == Kind.POST && drone.docked()) {
                stop(drone, owner, "Cannot post on a stand");
                return;
            }
            drone.cancelOrder();
            if (combat()) drone.turret.posted(drone);
        }
    }

    void stop(DroneEntity drone, ServerPlayer owner, String reason) {
        if (reason != null && owner != null && owner.connection != null) owner.sendOverlayMessage(Component.literal("BD-" + drone.getDroneNumber() + "  " + reason));
        drone.cancelOrder();
    }

    private boolean observe(DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        if (!(level.getEntity(victim) instanceof LivingEntity mob) || !Turret.hostile(drone, owner, mob)
                || drone.distanceToSqr(mob) > 64 * 64) return false;
        var ray = new LaserRay(drone.lensPivot(), mob.getBoundingBox().getCenter());
        if (!ray.loaded(level, 1) || !(ray.trace(level, drone) instanceof EntityHitResult hit) || hit.getEntity() != mob) return false;
        sight = ray.end();
        return true;
    }

    private void pursue(DroneEntity drone, ServerPlayer owner) {
        var laser = drone.emitter;
        var target = owner.level().getEntity(victim);
        if (target == null || !target.isAlive()) {
            stop(drone, owner, null);
            return;
        }
        if (laser.aim > 0) return;
        boolean visible = observe(drone, owner);
        lost = visible ? 0 : lost + 1;
        if (lost > 80 || !DirectiveEquipment.module(drone, Family.COMBAT, stack -> sufficient(drone, stack))) {
            stop(drone, owner, "Lost target or combat module");
            return;
        }
        if (!visible || drone.lensPivot().distanceTo(sight) > 10) {
            goal = sight.add(0, 2, 0);
            return;
        }
        goal = drone.position();
        var mode = DroneModule.remaining(laser.combat()) >= Mode.STANDARD.cost(laser.combat()) ? Mode.STANDARD : Mode.RAPID;
        if (laser.orange <= mode.aim) laser.startCombat(drone, mode, sight, List.of());
    }

    boolean track(DroneEntity drone, ServerPlayer owner) {
        if (action != null) return action.track(drone, owner);
        if (owner == null || owner.level() != drone.level() || !drone.canManage(owner)
                || victim == null || !observe(drone, owner)) return false;
        drone.emitter.follow(sight);
        return true;
    }

    boolean safe(DroneEntity drone, ServerPlayer owner, HitResult hit, Mode mode) {
        if (hit.getType() == HitResult.Type.BLOCK && (owner == null || !owner.mayBuild())) return false;
        if (action != null && hit instanceof EntityHitResult contact) return Turret.hostile(drone, owner, contact.getEntity());
        if (hit instanceof EntityHitResult direct && !direct.getEntity().getUUID().equals(victim)) return false;
        return drone.turret.safe(drone, owner, hit, mode);
    }

    LaserHarvest harvest(DroneEntity drone, BlockState state) {
        if (action != null && action.recycling != null) return action.recycling.tool(drone, state);
        if (logging != null) return logging.tool(drone, state);
        return work == null ? null : work.tool(drone, state);
    }

    boolean trunkContact(DroneEntity drone, BlockPos pos) {
        return logging != null && logging.contact(drone, pos);
    }

    void drops(BlockDropsEvent event) {
        if (action != null && action.recycling != null) action.recycling.drops(event);
        if (logging != null) logging.drops(event);
        if (work != null) work.drops(event);
    }

    void save(ValueOutput out) {
        if (action != null) {
            out.putBoolean("TemporaryAction", true);
            return;
        }
        out.putString("Order", kind.name());
        out.store("OrderStart", BlockPos.CODEC, origin);
        out.store("OrderGoal", Vec3.CODEC, goal);
        out.putInt("OrderTicks", ticks);
        if (victim != null) {
            out.store("OrderVictim", UUIDUtil.CODEC, victim);
            out.store("OrderSeen", Vec3.CODEC, sight);
        }
        if (work != null) work.save(out);
        if (logging != null) logging.save(out);
    }

    static SquadOrder load(ValueInput in, DroneEntity drone) {
        var origin = in.read("OrderStart", BlockPos.CODEC).orElse(null);
        var goal = in.read("OrderGoal", Vec3.CODEC).orElse(null);
        if (origin == null || goal == null || !goal.closerThan(drone.position(), 160)) return null;
        for (var kind : Kind.values()) {
            if (kind == Kind.ACTION || !kind.name().equals(in.getStringOr("Order", ""))) continue;
            var victim = in.read("OrderVictim", UUIDUtil.CODEC).orElse(null);
            if ((kind == Kind.KILL) != (victim != null)) return null;
            var state = in.read("OrderBlock", BlockState.CODEC).orElse(null);
            if ((kind == Kind.MINE || kind == Kind.FARM_CROPS || kind == Kind.LOG || kind == Kind.LOG_AREA) && state == null) return null;
            var order = new SquadOrder(kind, origin, victim, goal, state);
            order.sight = in.read("OrderSeen", Vec3.CODEC).orElse(order.sight);
            order.ticks = Math.max(0, in.getIntOr("OrderTicks", 0));
            if (order.work != null) order.work.load(in);
            if (order.logging != null) order.logging.load(in);
            return order;
        }
        return null;
    }
}
