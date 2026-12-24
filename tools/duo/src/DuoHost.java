package com.blockdrones;

import java.util.*;
import java.util.function.Predicate;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Disposable loopback lab. All observations and world edits run on the server thread. */
@EventBusSubscriber(modid = "blockdrones")
public final class DuoHost {
    private static final List<DroneEntity> drones = new ArrayList<>();
    private static final Map<UUID, Integer> harvested = new HashMap<>();
    private static boolean foreignWork;
    private static final int[] sides = {-1, 1};
    private static int elapsed, age;
    private static Duo step;
    private static final Map<Integer, Mob> targets = new HashMap<>();
    private static ServerLevel level;

    private static ServerPlayer player(int side) {
        return level.getServer().getPlayerList().getPlayerByName(Duo.name(side));
    }

    private static void sign(int x, int z, String... lines) {
        var p = new BlockPos(x, 65, z);
        level.setBlock(p.south(), Blocks.POLISHED_BLACKSTONE.defaultBlockState(), 2);
        level.setBlock(p, Blocks.DARK_OAK_WALL_SIGN.defaultBlockState(), 2);
        var sign = (SignBlockEntity) level.getBlockEntity(p);
        var text = SignText.EMPTY.asMutable().setTextGlowing(true).setColor(DyeColor.YELLOW);
        for (int i = 0; i < lines.length; i++) text.setLine(i, Component.literal(lines[i]));
        sign.setText(text.asImmutable(), SignTextSlot.FRONT);
    }

    private static Item helmet(int side) {
        return side < 0 ? Items.IRON_HELMET : Items.DIAMOND_HELMET;
    }

    private static void prepare(int side) {
        var owner = player(side);
        int x = 4 * side;
        owner.teleportTo(level, x + 0.5, 64, 0.5, Set.of(), 0, 0, true);
        if (Duo.PLAY) owner.sendSystemMessage(Component.literal(Duo.name(side)
                + " - double-tap Caps Lock to recruit your six drones."));
        level.setBlock(new BlockPos(x, 63, 0), (side < 0 ? Blocks.GOLD_BLOCK : Blocks.LAPIS_BLOCK).defaultBlockState(), 2);
        level.setBlockAndUpdate(Duo.VOLLEY.target(side), Blocks.BEDROCK.defaultBlockState());
        if (Duo.TACTICS) {
            var husk = EntityTypes.HUSK.create(level, EntitySpawnReason.TRIGGERED);
            husk.setNoAi(true);
            husk.setPersistenceRequired();
            husk.snapTo(Duo.HUNT.target(side), 0, 0);
            targets.put(side, husk);
            if (!level.addFreshEntity(husk)) throw new IllegalStateException("husk");
            level.setBlockAndUpdate(Duo.DOCK.target(side), Blockdrones.TRIPOD.get().defaultBlockState());
            level.setBlockAndUpdate(Duo.POST.target(side), Blocks.EMERALD_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(Duo.MOVE.target(side), Blocks.DIAMOND_BLOCK.defaultBlockState());
            sign(side * 13, 6, Duo.name(side), "Double Caps", "Tap husk / stand", "Hold emerald");
        } else {
            workStations(side);
        }
        spawnDrones(side, owner, x);
    }

    private static void workStations(int side) {
        var owner = player(side);
        sign(side * 13, 4, Duo.name(side), "Double Caps", "J ARMR / SHEL", "J RCLW panel");
        sign(side * 10, 12, "Empty hand", "Tap crops/log", "Double: mine", "J PLNT on dirt");
        level.setBlockAndUpdate(Duo.PLANT.target(side), Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(Duo.MINE.target(side), Blocks.STONE.defaultBlockState());
        var crop = (CropBlock) (side < 0 ? Blocks.CARROTS : Blocks.POTATOES);
        for (int i = -1; i <= 1; i++) {
            var bed = Duo.FARM.target(side).east(i);
            level.setBlockAndUpdate(bed.below(), Blocks.FARMLAND.defaultBlockState());
            level.setBlockAndUpdate(bed, crop.getStateForAge(crop.getMaxAge()));
        }
        var trunk = Duo.LOG.target(side).below();
        for (int i = 0; i < 4; i++) level.setBlockAndUpdate(trunk.above(i),
                (side < 0 ? Blocks.OAK_LOG : Blocks.BIRCH_LOG).defaultBlockState());
        var leaves = (side < 0 ? Blocks.OAK_LEAVES : Blocks.BIRCH_LEAVES).defaultBlockState();
        for (var p : BlockPos.betweenClosed(trunk.offset(-2, 3, -2), trunk.offset(2, 4, 2))) {
            if (level.isEmptyBlock(p)) level.setBlockAndUpdate(p, leaves);
        }
        var base = Duo.wall(side);
        var id = UUID.randomUUID();
        for (var pos : BlockPos.betweenClosed(base.west(), base.east().above(2))) {
            var state = Blocks.COBBLESTONE.defaultBlockState();
            level.setBlockAndUpdate(pos, state);
            WallHistory.get(level).placed(owner, id, pos, state);
            level.setBlock(pos.atY(63), (side < 0 ? Blocks.GOLD_BLOCK : Blocks.LAPIS_BLOCK).defaultBlockState(), 2);
        }
    }

    private static void spawnDrones(int side, ServerPlayer owner, int x) {
        for (int i = 0; i < 6; i++) {
            var d = new DroneEntity(Blockdrones.DRONE.get(), level);
            d.initializeOwner(owner.getUUID());
            d.snapTo(x + 0.5 + (i % 3 - 1) * 2, 65 + (i / 3) * 2, -4.5, 0, 0);
            var cargo = d.power().inventory();
            cargo.setItem(0, new ItemStack(Items.COAL_BLOCK, 32));
            cargo.setItem(1, new ItemStack(Items.STONE, 16));
            if (i != 5) cargo.setItem(2, LaserTests.module(DroneModule.Family.EXTRACTION, 5));
            if (i < 3) cargo.setItem(3, LaserTests.module(DroneModule.Family.AGRICULTURAL, 4));
            if (i >= 3 || Duo.TACTICS && i != 0) d.emitter.modules.setItem(2, LaserTests.module(DroneModule.Family.COMBAT, 5));
            if (i == 1) cargo.setItem(4, new ItemStack(helmet(side)));
            if (i == 2) cargo.setItem(5, new ItemStack(side < 0 ? Items.OAK_SAPLING : Items.BIRCH_SAPLING));
            if (!d.setPowered(true) || !level.addFreshEntity(d)) throw new IllegalStateException("spawn failed");
            drones.add(d);
        }
    }

    private static int count(int side, Predicate<DroneEntity> filter) {
        return (int) drones.stream().filter(d -> d.canManage(player(side))).filter(filter).count();
    }

    private static int cargo(int side, Item item) {
        return drones.stream().filter(d -> d.canManage(player(side)))
                .mapToInt(d -> d.power().inventory().countItem(item)).sum();
    }

    private static int panel(int side) {
        int left = 0;
        var base = Duo.wall(side);
        for (var p : BlockPos.betweenClosed(base.west(), base.east().above(2))) {
            if (!level.isEmptyBlock(p)) left++;
        }
        return left;
    }

    private static int loose() {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(-24, 60, -12, 24, 84, 34)).size();
    }

    @SubscribeEvent
    public static void drops(net.neoforged.neoforge.event.level.BlockDropsEvent event) {
        if (step != Duo.FARM || event.getLevel() != level || !(event.getBreaker() instanceof DroneEntity d)) return;
        for (var stack : event.getDrops()) {
            if (stack.getItem().is(Items.CARROT) || stack.getItem().is(Items.POTATO)) {
                harvested.merge(d.ownerId(), stack.getItem().getCount(), Integer::sum);
            }
        }
    }

    private static boolean foreignPanel(int side) {
        var owner = player(side);
        var pos = Duo.FOREIGN.target(side);
        // Match SquadControls. The raw float-based look vector can be
        // outside the protocol's unit-length tolerance at an oblique angle.
        var command = new SquadCommand(0, ActionBar.USE, pos, 0, owner.getLookAngle().normalize());
        return command.pick(owner, true) instanceof net.minecraft.world.phys.BlockHitResult hit
                && hit.getBlockPos().equals(pos) && WallHistory.get(level).identify(owner, hit).isEmpty();
    }

    private static boolean replanted(int side) {
        for (int i = -1; i <= 1; i++) {
            var state = level.getBlockState(Duo.FARM.target(side).east(i));
            if (!state.is(side < 0 ? Blocks.CARROTS : Blocks.POTATOES) || SquadCommand.mature(state)) return false;
        }
        return true;
    }

    private static void start(Duo next) {
        step = next;
        age = 0;
        for (int side : sides) player(side).setExperienceLevels(100 + next.ordinal());
    }

    private static boolean ready(int side) {
        var owner = player(side);
        int following = FollowSquads.get(level).size(owner.getUUID());
        int busy = count(side, d -> d.order != null);
        var held = ActionBar.held(owner);
        int guards = count(side, d -> d.order != null && d.order.shielding()
                && d.position().closerThan(d.order.goal, 0.01));
        if (age % 50 == 0) LogUtils.getLogger().info(
                "DUO {} {} {} roster={} busy={} held={} guards={} left={} cargo={} loose={}",
                step, age, owner.getGameProfile().name(), following, busy, held, guards, panel(side),
                cargo(side, Items.COBBLESTONE), loose());
        if (age % 100 == 0) LogUtils.getLogger().info("DUO {} {} stone={} logs={} beds={} shooters={}",
                step, side, cargo(side, Items.STONE), cargo(side, side < 0 ? Items.OAK_LOG : Items.BIRCH_LOG),
                replanted(side), count(side, d -> d.emitter.modules.getItem(2).getDamageValue() > 0));
        if (owner.gameMode() != net.minecraft.world.level.GameType.SURVIVAL || owner.getHealth() != owner.getMaxHealth()
                || count(side, d -> true) != 6 || following != count(side, DroneEntity::following)) return false;
        return switch (step) {
            case HUNT -> !targets.get(side).isAlive() && following == 5 && busy == 0
                    && count(side, d -> d.emitter.modules.getItem(2).getDamageValue() > 0) == 1;
            case SWEEP, SALVO -> held == step.action(side) && busy == 0 && following == 5
                    && count(side, d -> d.emitter.mode == held.mode && d.emitter.orange > 0
                            && d.emitter.modules.getItem(2).getDamageValue() > 0) >= (step == Duo.SWEEP ? 1 : 2);
            case MOVE -> following == 4 && busy == 0 && count(side,
                    d -> !d.following() && d.blockPosition().equals(step.target(side).above(2))) == 1;
            case DOCK -> following == 3 && busy == 0 && count(side, d -> d.docked() && d.turret.active()) == 1;
            case POST -> following == 2 && busy == 0 && count(side, d -> d.docked() && d.turret.active()) == 1
                    && count(side, d -> !d.docked() && d.turret.active()
                    && d.blockPosition().equals(step.target(side).above(2))) == 1;
            case CALL, RECALL -> following == 6 && busy == 0;
            case BUILD -> panel(side) == 9 && busy == 0 && following == 6
                    && cargo(side, Items.STONE) + cargo(side, Items.COBBLESTONE) == 96;
            case RECLAIM -> busy == 0 && panel(side) == 0 && loose() == 0 && following == 6
                    && cargo(side, Items.STONE) + cargo(side, Items.COBBLESTONE) == 105;
            case PLANT -> busy == 0 && following == 6
                    && level.getBlockState(step.target(side).above()).is(side < 0 ? Blocks.OAK_SAPLING : Blocks.BIRCH_SAPLING)
                    && cargo(side, side < 0 ? Items.OAK_SAPLING : Items.BIRCH_SAPLING) == 0;
            case VOLLEY -> held == step.action(side) && busy == 0 && following == 6
                    && count(side, d -> d.emitter.modules.getItem(2).getDamageValue() > 0) >= 2;
            case FARM -> replanted(side) && following == 5 && busy == 0 && loose() == 0
                    && cargo(side, side < 0 ? Items.POTATO : Items.CARROT) == 0
                    && cargo(side, side < 0 ? Items.CARROT : Items.POTATO) + 3 == harvested.getOrDefault(owner.getUUID(), 0);
            case MINE -> following == 4 && busy == 0 && loose() == 0 && level.isEmptyBlock(step.target(side))
                    && cargo(side, Items.STONE) + cargo(side, Items.COBBLESTONE) == 106;
            case LOG -> following == 3 && busy == 0 && loose() == 0 && level.isEmptyBlock(step.target(side).above(3))
                    && cargo(side, side < 0 ? Items.OAK_LOG : Items.BIRCH_LOG) == 4
                    && cargo(side, side < 0 ? Items.BIRCH_LOG : Items.OAK_LOG) == 0;
            case FOREIGN -> held == step.action(side) && busy == 0 && panel(side) == 9 && !foreignWork && foreignPanel(side);
            case RECYCLE -> held == step.action(side) && busy == 0 && panel(side) == 0 && loose() == 0
                    && cargo(side, Items.COBBLESTONE) == 9 && count(side, d -> d.emitter.modules.getItem(0).getDamageValue() > 0) >= 2
                    && following == 6;
            case ARMOR -> owner.getItemBySlot(EquipmentSlot.HEAD).is(helmet(side))
                    && cargo(side, helmet(side)) == 0 && busy == 0;
            case SHELL -> DefenseShell.active(owner) && guards == 6;
            case OPEN -> side < 0 ? !DefenseShell.active(owner) && busy == 0 && following == 6
                    : DefenseShell.active(owner) && guards == 6;
            case DISMISS -> side < 0 ? following == 0 : following == 6 && DefenseShell.active(owner);
            case DONE -> true;
        };
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        if (!server.isDedicatedServer() || !Duo.enabled("host")
                || !server.getWorldData().getLevelName().equals("Drone Duo Lab")) return;
        level = server.overworld();
        if (++elapsed == 8) {
            var rules = level.getGameRules();
            rules.set(GameRules.SPAWN_MOBS, false, server);
            rules.set(GameRules.RANDOM_TICK_SPEED, 0, server);
            rules.set(GameRules.ADVANCE_TIME, false, server);
            rules.set(GameRules.ADVANCE_WEATHER, false, server);
            rules.set(GameRules.RESPAWN_RADIUS, 0, server);
            level.setRespawnData(LevelData.RespawnData.of(level.dimension(), new BlockPos(0, 64, 0), 0, 0));
        }
        if (Duo.stopping() || step == Duo.DONE && ++age > 15) {
            server.halt(false);
            return;
        }
        if (player(-1) == null || player(1) == null) return;
        if (step == null) {
            if (player(-1).tickCount < 60 || player(1).tickCount < 60) return;
            // Unallied Survival players are legal enemy contacts. Exercise
            // cooperative combat on a vanilla team, with separate ownership.
            if (Duo.TACTICS || Duo.PLAY) {
                var board = server.getScoreboard();
                var team = board.addPlayerTeam("duo");
                team.setAllowFriendlyFire(false);
                for (int side : sides) board.addPlayerToTeam(player(side).getScoreboardName(), team);
            }
            for (int side : sides) prepare(side);
            LogUtils.getLogger().info("DUO ready {}", drones.size());
            if (Duo.PLAY) step = Duo.CALL;
            else start(Duo.CALL);
        }
        if (Duo.PLAY || step == Duo.DONE) return;
        age++;
        if (step == Duo.FOREIGN && drones.stream().anyMatch(d -> d.order != null)) foreignWork = true;
        if (age >= 50 && (ready(-1) & ready(1))) {
            LogUtils.getLogger().info("DUO {} OK in {} ticks", step, age);
            if (step.next() == Duo.DONE) LogUtils.getLogger().info("DUO PASS");
            start(step.next());
        } else if (age >= (step == Duo.LOG ? 900 : 400)) {
            LogUtils.getLogger().error("DUO FAIL {}", step);
            start(Duo.DONE);
        }
    }
}
