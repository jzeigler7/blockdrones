package com.blockdrones;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.blockdrones.DroneModule.Family;
import com.blockdrones.LaserEmitter.Mode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Temporary flight within FOLLOW. Never restore an unfinished attack as a manual shot. */
final class Maneuver {
    private final SquadAction action;
    private Vec3 point;
    private UUID entity;
    private BlockPos block;
    private boolean started;
    private int attempts;
    private Direction side;
    private int section;
    private int placed;
    private TunnelSeal placement;

    private Maneuver(SquadAction action, Vec3 point) {
        this.action = action;
        this.point = point;
    }

    private boolean usable(ItemStack stack) {
        return DroneModule.remaining(stack) >= action.mode.cost(stack);
    }

    private static boolean supplies(DroneEntity drone) {
        var cargo = drone.power().inventory();
        for (int i = 0; i < cargo.getContainerSize(); i++) if (TunnelSeal.buildingBlock(cargo.getItem(i))) return true;
        return false;
    }

    static String activate(ServerPlayer owner, SquadAction action, SquadCommand target) {
        var squads = FollowSquads.get(owner.level());
        if (action == SquadAction.SHEL) return shell(owner, squads.members(owner, true));
        var hit = target.pick(owner);
        if (hit == null) return "Aim at a clear target within 64 blocks";
        var task = new Maneuver(action, hit.getLocation());
        if (hit instanceof EntityHitResult direct) {
            if (action == SquadAction.WALL || !(direct.getEntity() instanceof LivingEntity)) return "Invalid target";
            task.entity = direct.getEntity().getUUID();
            task.point = direct.getEntity().getBoundingBox().getCenter();
        } else if (hit instanceof BlockHitResult terrain) {
            task.block = terrain.getBlockPos();
            if (action == SquadAction.WALL) {
                if (terrain.getDirection() != Direction.UP || !owner.mayBuild()
                        || !owner.level().getBlockState(task.block).isFaceSturdy(owner.level(), task.block, Direction.UP)
                        || owner.position().distanceTo(task.point) < 4) return "Aim at solid ground at least four blocks away";
                task.side = owner.getDirection().getClockWise();
            }
        }
        var members = squads.available(owner);
        members.sort(Comparator.comparingDouble((DroneEntity d) -> d.position().distanceToSqr(task.point))
                .thenComparingLong(DroneEntity::getDroneNumber));
        Vec3 forward = task.point.subtract(owner.getEyePosition()).normalize();
        double distance = owner.getEyePosition().distanceTo(task.point);
        double travel = Math.max(1.8, distance - (action == SquadAction.WALL ? 4 : 18));
        Vec3 station = owner.getEyePosition().add(forward.scale(travel)).add(0, 1.5, 0);
        if (action == SquadAction.RING) station = owner.position().add(forward.scale(Math.min(4, distance * 0.5))).add(0, 0.7, 0);
        if (action == SquadAction.WALL) station = Vec3.atBottomCenterOf(task.block.above(5));
        for (var drone : members) {
            if (action == SquadAction.WALL) {
                if (!supplies(drone)) continue;
            } else if (drone.emitter.orange > action.mode.aim || !DirectiveEquipment.available(drone, Family.COMBAT, task::usable)
                    || action == SquadAction.CAN && drone.getHealth() <= LaserEmitter.CANNON_STRAIN
                    || hit instanceof EntityHitResult direct && !Turret.hostile(drone, owner, direct.getEntity())) continue;
            var power = drone.power();
            if (power.estimate(owner.level(), drone.blockPosition()).hoverTicks(power.remaining())
                    < 10 + (action.mode == null ? 0 : action.mode.aim) + 6 * drone.position().distanceTo(station)) continue;
            var goal = task.station(owner, drone, station);
            if (goal == null) continue;
            if (action.mode != null) DirectiveEquipment.module(drone, Family.COMBAT, task::usable);
            if (!SquadOrder.temporary(drone, task, goal, action == SquadAction.WALL ? task.block : null)) {
                return "Cover already assigned here";
            }
            return "BD-" + drone.getDroneNumber() + "  " + action.title;
        }
        return action == SquadAction.WALL ? "Need a clear approach and blocks in FOLLOW cargo"
                : "No ready FOLLOW shooter / check gear, fuel, cooldown and space";
    }

    private Vec3 station(ServerPlayer owner, DroneEntity drone, Vec3 center) {
        for (int i : new int[]{0, 1, -1, 2, -2}) {
            var pos = center.add(owner.getDirection().getClockWise().getUnitVec3().scale(i * 1.6));
            if (SquadOrder.vacant(owner.level(), pos) && SquadOrder.approach(drone, pos)) return pos;
        }
        return null;
    }

    private static String shell(ServerPlayer owner, List<DroneEntity> members) {
        int count = 0;
        for (var drone : members) {
            if (drone.order != null && drone.order.action != null && drone.order.action.action == SquadAction.SHEL) {
                drone.cancelOrder();
                count++;
            }
        }
        if (count > 0) return "Shell released";
        members.sort(Comparator.comparingInt(SquadOrder::armor).reversed()
                .thenComparing(Comparator.comparingDouble(DroneEntity::getHealth).reversed())
                .thenComparingLong(DroneEntity::getDroneNumber));
        // Leave gaps for the owner. Use two staggered rings and an overhead guard.
        int[] sequence = {0, 4, 2, 6, 1, 7, 3, 5};
        int slot = 0;
        for (var drone : members) {
            if (drone.order != null || drone.emitter.aim > 0 || drone.getHealth() < drone.getMaxHealth() * 0.5) continue;
            while (slot < 17) {
                int n = slot++;
                double angle = Math.toRadians(owner.getYRot() + 45 * sequence[n % 8] + (n < 8 ? 0 : 22.5));
                Vec3 offset = n == 16 ? new Vec3(0, 2.7, 0) :
                        new Vec3(-2.4 * Math.sin(angle), n < 8 ? 0.55 : 1.95, 2.4 * Math.cos(angle));
                var goal = owner.position().add(offset);
                if (!SquadOrder.vacant(owner.level(), goal)) continue;
                if (!SquadOrder.approach(drone, goal)) {
                    slot--;
                    break;
                }
                SquadOrder.temporary(drone, new Maneuver(SquadAction.SHEL, offset), goal, null);
                count++;
                break;
            }
        }
        return count == 0 ? "Need healthy followers and space" : "Shell  " + count + " / 17";
    }

    void tick(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        if (action == SquadAction.SHEL) {
            var goal = owner.position().add(point);
            if (drone.getHealth() < drone.getMaxHealth() * 0.5 || !owner.position().closerThan(drone.position(), 64)
                    || !new LaserRay(drone.position(), goal).loaded(owner.level(), 1)) {
                drone.cancelOrder();
                return;
            }
            order.goal = goal;
            return;
        }
        if (started) {
            if (drone.emitter.aim == 0) order.stop(drone, owner,
                    drone.emitter.last == LaserEmitter.Result.FIRED ? null : drone.emitter.last.message().getString());
            return;
        }
        if (++attempts > 320) {
            order.stop(drone, owner, "Approach blocked");
            return;
        }
        if (!drone.position().closerThan(order.goal, 0.001)) return;
        if (action == SquadAction.WALL) {
            build(order, drone, owner);
            return;
        }
        if (action != SquadAction.RING && !acquire(drone, owner)) {
            order.stop(drone, owner, "Firing lane blocked");
            return;
        }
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
        if (!acquire(drone, owner)) return false;
        drone.emitter.follow(point);
        return true;
    }

    private void build(SquadOrder order, DroneEntity drone, ServerPlayer owner) {
        var level = owner.level();
        if (!owner.mayBuild() || !supplies(drone) || section >= 6) {
            order.stop(drone, owner, "Cover  " + placed + " / 6");
            return;
        }
        var cell = block.above(1 + section / 3).relative(side, section % 3 - 1);
        if (owner.getBoundingBox().inflate(1).intersects(new net.minecraft.world.phys.AABB(cell))
                || !level.isLoaded(cell) || !level.isEmptyBlock(cell)
                || !level.getBlockState(cell.below()).isFaceSturdy(level, cell.below(), Direction.UP)) {
            section++;
            placement = null;
            return;
        }
        if (placement == null) placement = new TunnelSeal(drone, cell, null);
        if (placement.place(drone, owner)) return;
        if (!level.isEmptyBlock(cell)) placed++;
        placement = null;
        section++;
    }
}
