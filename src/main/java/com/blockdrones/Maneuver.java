package com.blockdrones;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.blockdrones.DroneModule.Family;
import com.blockdrones.LaserEmitter.Mode;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A temporary assignment holds its place in FOLLOW. */
final class Maneuver {
    private final SquadAction action;
    private Vec3 point;
    private UUID entity;
    private BlockPos block;
    private SquadFire volley;
    private boolean repeat;
    private boolean started;
    private int attempts;
    DefenseShell shell;
    WallPlan wall;
    PlantJob planting;
    ArmorJob outfitting;
    RecycleJob recycling;

    Maneuver(SquadAction action, Vec3 point) {
        this.action = action;
        this.point = point;
    }

    boolean finishedShot(DroneEntity drone) {
        return volley != null && started && drone.emitter.aim == 0;
    }

    private boolean usable(ItemStack stack) {
        return DroneModule.remaining(stack) >= action.mode.cost(stack);
    }

    static int priority(DroneEntity drone, SquadAction action) {
        if (action == SquadAction.RCLW) return DirectiveEquipment.available(drone, Family.EXTRACTION,
                stack -> DroneModule.remaining(stack) >= DroneModule.UNIT) ? 1 : 0;
        if (action == SquadAction.ARMR) return ArmorJob.carrying(drone) ? 1 : 0;
        if (action == SquadAction.PLNT) return PlantJob.slot(drone) < 0 ? 0 : 1;
        if (action == SquadAction.SHEL) return Math.round(drone.getHealth()) + SquadOrder.armor(drone);
        if (action == SquadAction.WALL) {
            double strength = WallPlan.strength(drone);
            return strength < 0 ? 0 : 1 + (int) (strength * 1000);
        }
        var mode = action.mode;
        if (mode == Mode.CANNON && drone.getHealth() <= LaserEmitter.CANNON_STRAIN) return 0;
        if (!DirectiveEquipment.available(drone, Family.COMBAT, stack -> DroneModule.remaining(stack) >= mode.cost(stack))) return 0;
        int ready = drone.emitter.orange <= mode.aim ? 4 : 1;
        return ready + (Family.COMBAT.accepts(drone.emitter.combat()) ? 1 : 0);
    }

    static String activate(ServerPlayer owner, SquadAction action, SquadCommand target) {
        var squads = FollowSquads.get(owner.level());
        if (action == SquadAction.SHEL) {
            // A defensive order takes precedence over unfinished construction.
            for (var member : squads.members(owner, true)) {
                if (member.order != null && member.order.action != null && member.order.action.wall != null) {
                    member.cancelOrder();
                }
            }
            return DefenseShell.toggle(owner, squads.available(owner));
        }
        var hit = target.pick(owner, action == SquadAction.RCLW);
        if (hit instanceof EntityHitResult direct && direct.getEntity() instanceof DroneEntity guard
                && DefenseShell.click(owner, guard)) return "Shell released";
        if (action == SquadAction.ARMR) return ArmorJob.assign(owner);
        if (hit == null) return "Aim at a clear target within 64 blocks";
        if (action == SquadAction.WALL) return WallPlan.tap(owner, hit);
        if (action == SquadAction.RCLW) return RecycleJob.assign(owner, hit);
        var task = new Maneuver(action, hit.getLocation());
        if (hit instanceof EntityHitResult direct) {
            if (!(direct.getEntity() instanceof LivingEntity)) return "Invalid target";
            task.entity = direct.getEntity().getUUID();
            task.point = direct.getEntity().getBoundingBox().getCenter();
        } else if (hit instanceof BlockHitResult terrain) {
            task.block = terrain.getBlockPos();
        }
        return task.assign(owner);
    }

    static String volley(ServerPlayer owner, SquadFire fire, boolean repeat) {
        var task = new Maneuver(fire.action, fire.point);
        task.volley = fire;
        task.repeat = repeat;
        if (!task.retarget(owner)) return "No clear aim";
        return task.assign(owner);
    }

    private boolean retarget(ServerPlayer owner) {
        if (volley == null) return true;
        if (!volley.active(owner)) return !repeat;
        if (volley.point == null) return false;
        point = volley.point;
        block = volley.block;
        entity = volley.entity;
        return true;
    }

    private String assign(ServerPlayer owner) {
        var squad = FollowSquads.get(owner.level());
        var members = squad.members(owner, repeat);
        int limit = 1;
        if (repeat) {
            int participating = 0;
            for (var drone : members) {
                if (drone.order != null) {
                    if (drone.order.action != null && drone.order.action.volley == volley) participating++;
                } else if (drone.emitter.aim == 0 && drone.emitter.orange <= action.mode.aim
                        && priority(drone, action) > 0) participating++;
            }
            limit = volley.quota(participating);
            members.removeIf(d -> d.order != null || d.emitter.aim != 0);
        }
        var rank = Comparator.comparingDouble((DroneEntity d) -> d.distanceToSqr(owner))
                .thenComparingLong(DroneEntity::getDroneNumber);
        members.sort(volley == null ? rank : Comparator.comparingInt(volley::lastTurn).thenComparing(rank));
        DroneEntity fallback = null;
        Vec3 lift = null;
        int assigned = 0;
        for (var drone : members) {
            if (drone.emitter.orange > action.mode.aim || priority(drone, action) == 0
                    || entity != null && (!(owner.level().getEntity(entity) instanceof LivingEntity mob)
                    || !Turret.hostile(drone, owner, mob))) continue;
            var power = drone.power();
            if (power.estimate(owner.level(), drone.blockPosition()).hoverTicks(power.remaining()) < action.mode.aim + 1) continue;
            if (action == SquadAction.RING || acquire(drone, owner)) {
                if (!repeat) return issue(drone, drone.position());
                // Every overlapping aim owns its own charge and firing state.
                var shot = new Maneuver(action, point);
                shot.volley = volley;
                shot.repeat = true;
                shot.issue(drone, drone.position());
                if (++assigned == limit) return "";
                continue;
            }
            // A centered follower may have its owner in the beam. Prefer every clear
            // muzzle before trying a short vertical adjustment above the same slot.
            if (fallback == null && drone.lensPivot().distanceTo(point) <= LaserRay.ORANGE
                    && FollowFlight.clear(drone, owner.level(), new Vec3(0, 1.25, 0))) {
                fallback = drone;
                lift = drone.position().add(0, 1.25, 0);
            }
        }
        if (assigned > 0) return "";
        return fallback == null ? "Need a ready shooter and a clear lane within 32 blocks" : issue(fallback, lift);
    }

    private String issue(DroneEntity drone, Vec3 goal) {
        if (volley != null) volley.selected(drone);
        DirectiveEquipment.module(drone, Family.COMBAT, this::usable);
        SquadOrder.temporary(drone, this, goal);
        return "BD-" + drone.getDroneNumber() + "  " + action.title;
    }

    void tick(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        if (recycling != null) {
            recycling.tick(order, drone, owner);
            return;
        }
        if (outfitting != null) {
            outfitting.tick(order, drone, owner);
            return;
        }
        if (planting != null) {
            planting.tick(order, drone, owner);
            return;
        }
        if (shell != null) {
            shell.update(order, drone, owner);
            return;
        }
        if (wall != null) {
            wall.build(order, drone, owner);
            return;
        }
        if (started) {
            if (drone.emitter.aim == 0) order.stop(drone, owner,
                    drone.emitter.last == LaserEmitter.Result.FIRED ? null : drone.emitter.last.message().getString());
            return;
        }
        if (!retarget(owner)) {
            drone.cancelOrder();
            return;
        }
        if (++attempts > 16) {
            order.stop(drone, owner, repeat ? null : "Firing lane blocked");
            return;
        }
        if (action != SquadAction.RING && !acquire(drone, owner)) {
            if (drone.position().closerThan(order.goal, 0.01)) order.stop(drone, owner, repeat ? null : "Firing lane blocked");
            return;
        }
        order.goal = drone.position();
        var laser = drone.emitter;
        if (!DirectiveEquipment.module(drone, Family.COMBAT, this::usable)
                || laser.orange > action.mode.aim || action == SquadAction.CAN && drone.getHealth() <= LaserEmitter.CANNON_STRAIN) {
            order.stop(drone, owner, "Shooter unavailable");
            return;
        }
        started = true;
        laser.startCombat(drone, action.mode, point, action == SquadAction.RING ? Turret.contacts(drone, owner) : List.of());
    }

    private boolean acquire(DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        if (entity != null) {
            if (!(level.getEntity(entity) instanceof LivingEntity mob) || !Turret.hostile(drone, owner, mob)) return false;
            point = mob.getBoundingBox().getCenter();
        }
        Vec3 eye = drone.lensPivot();
        if (volley != null && entity == null) {
            // A spray can cross open sky or the edge of a hole made by
            // the preceding beam. Never shoot through an intervening body.
            var direction = point.subtract(eye).normalize();
            var lane = new LaserRay(eye, eye.add(direction.scale(LaserRay.ORANGE)));
            var contact = lane.loaded(level, 1) ? lane.trace(level, drone) : null;
            if (contact == null || contact instanceof EntityHitResult) return false;
            if (contact.getType() == HitResult.Type.MISS) return true;
            if (!(contact instanceof BlockHitResult terrain) || terrain.isWorldBorderHit()
                    || !owner.mayBuild() || !owner.mayInteract(level, terrain.getBlockPos())
                    || !LaserRay.hasGap(drone, terrain)) return false;
            var sight = point.subtract(owner.getEyePosition()).normalize();
            var offset = terrain.getLocation().subtract(owner.getEyePosition());
            return offset.dot(sight) > 0 && offset.cross(sight).lengthSqr() <= 2.25;
        }
        var ray = new LaserRay(eye, point.add(point.subtract(eye).normalize().scale(0.01)));
        if (eye.distanceTo(point) > LaserRay.ORANGE || !ray.loaded(level, 1)) return false;
        var hit = ray.trace(level, drone);
        if (entity != null) return hit instanceof EntityHitResult direct && direct.getEntity().getUUID().equals(entity);
        return hit instanceof BlockHitResult terrain && terrain.getType() == HitResult.Type.BLOCK
                && block.equals(terrain.getBlockPos()) && owner.mayInteract(level, block) && LaserRay.hasGap(drone, terrain);
    }

    boolean track(DroneEntity drone, ServerPlayer owner) {
        if (!started || owner == null || !drone.canManage(owner) || owner.level() != drone.level() || !drone.following()) return false;
        if (action == SquadAction.RING || drone.emitter.paidBurst()) return true;
        // Cannon retains the original spread-adjusted world point for its full
        // charge. LaserCombat traces the actual first collision at emission.
        if (action == SquadAction.CAN) {
            return block == null || owner.mayBuild() && owner.level().isLoaded(block) && owner.mayInteract(owner.level(), block)
                    && owner.level().getWorldBorder().isWithinBounds(block);
        }
        if (!retarget(owner) || !acquire(drone, owner)) return false;
        drone.emitter.follow(point);
        return true;
    }
}
