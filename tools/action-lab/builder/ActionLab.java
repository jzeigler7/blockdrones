package com.blockdrones;

import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid="blockdrones")
public class ActionLab {
    static final Block orange = Blocks.CONCRETE.pick(DyeColor.ORANGE);
    static final Block teal = Blocks.CONCRETE.pick(DyeColor.CYAN);
    static final Block black = Blocks.POLISHED_BLACKSTONE;
    static ServerLevel l;
    static int ticks;
    static boolean grove, stride, reclaim, reinforce, cleanup, reliability;

    static void fill(int x,int y,int z,int X,int Y,int Z,Block b) {
        for(BlockPos p : BlockPos.betweenClosed(x,y,z,X,Y,Z)) l.setBlock(p,b.defaultBlockState(),2);
    }
    static void put(int x,int y,int z,Block b) {
        l.setBlock(new BlockPos(x,y,z),b.defaultBlockState(),2);
    }
    static void sign(int x,int y,int z,DyeColor dye,String... lines) {
        put(x,y,z+1,black);
        put(x,y,z,Blocks.DARK_OAK_WALL_SIGN);
        var sign=(SignBlockEntity)l.getBlockEntity(new BlockPos(x,y,z));
        var text=SignText.EMPTY.asMutable().setTextGlowing(true).setColor(dye);
        for(int i=0;i<lines.length;i++)text.setLine(i,Component.literal(lines[i]));
        sign.setText(text.asImmutable(),SignTextSlot.FRONT);
        sign.setWaxed(true);
        sign.setChanged();
    }


    static void drone(int i) {
        int x = i % 9 * 2 - 8, z = -5 - 4 * (i / 9);
        put(x,63,z,Blocks.SEA_LANTERN);
        var d = new DroneEntity(Blockdrones.DRONE.get(),l);
        d.armor().setItem(0,new ItemStack(Blockdrones.ARMOR.get(i % 7).get()));
        d.initializeOwner(UUIDUtil.createOfflinePlayerUUID("Dev"));
        d.snapTo(x+.5,65.0625,z+.5,0,0);
        var cargo = d.power().inventory();
        cargo.setItem(0,new ItemStack(Items.COAL_BLOCK,32));
        cargo.setItem(1,new ItemStack(Items.COBBLESTONE,12));
        if (i % 3 == 0) {
            cargo.setItem(2,LaserTests.module(DroneModule.Family.EXTRACTION,3));
            cargo.setItem(3,LaserTests.module(DroneModule.Family.AGRICULTURAL,3));
            cargo.setItem(4,new ItemStack(Items.WHEAT_SEEDS,10));
            cargo.setItem(5,new ItemStack(Items.BEETROOT_SEEDS,10));
            if (grove) {
                cargo.setItem(2,LaserTests.module(DroneModule.Family.EXTRACTION,4));
                cargo.setItem(3,LaserTests.module(DroneModule.Family.AGRICULTURAL,4));
                cargo.setItem(6,new ItemStack(Items.BONE_MEAL,10));
                cargo.setItem(7,new ItemStack(Items.OAK_SAPLING,4));
                cargo.setItem(8,LaserTests.module(DroneModule.Family.AGRICULTURAL,5));
            }
        } else {
            d.emitter.modules.setItem(2,LaserTests.module(DroneModule.Family.COMBAT,i % 2 == 0 ? 5 : 3));
            cargo.setItem(2,new ItemStack(Blockdrones.TRIPOD_ITEM.get()));
        }
        if (stride) {
            cargo.setItem(1,new ItemStack(Items.DIRT,32));
            cargo.setItem(9,new ItemStack(Items.COBBLESTONE,8));
            if (i==5 || i==13) cargo.setItem(10,new ItemStack(Items.OBSIDIAN,10));
            Item[] gear={Items.IRON_HELMET,Items.DIAMOND_CHESTPLATE,Items.NETHERITE_LEGGINGS,
                    Items.GOLDEN_BOOTS,Items.NETHERITE_HELMET,Items.IRON_CHESTPLATE,
                    Items.DIAMOND_LEGGINGS,Items.DIAMOND_BOOTS};
            if(i<gear.length) cargo.setItem(11,new ItemStack(gear[i]));
        }
        if (reclaim) {
            cargo.setItem(1,new ItemStack(Items.COBBLESTONE,24));
            if (i % 3 == 0) {
                cargo.setItem(2,LaserTests.module(DroneModule.Family.EXTRACTION,5));
                cargo.setItem(3,new ItemStack(Items.OBSIDIAN,3));
            }
        }
        if (reinforce) {
            int tier = cleanup && i != 4 ? 3 : 5;
            cargo.setItem(2,LaserTests.module(DroneModule.Family.EXTRACTION,tier));
            cargo.setItem(3,LaserTests.module(DroneModule.Family.AGRICULTURAL,5));
        }
        if (reliability) {
            if (i == 4) {
                d.emitter.modules.setItem(2,LaserTests.module(DroneModule.Family.COMBAT,3));
                cargo.setItem(3,ItemStack.EMPTY);
            } else {
                d.emitter.modules.setItem(2,ItemStack.EMPTY);
                cargo.setItem(4,new ItemStack(Items.BONE_MEAL));
            }
        }
        if (!d.setPowered(true) || !l.addFreshEntity(d)) throw new IllegalStateException();
    }

    static void cabin() {
        fill(-23,63,-12,-13,63,-3,Blocks.SPRUCE_PLANKS);
        fill(-23,64,-12,-13,67,-3,Blocks.OAK_PLANKS);
        fill(-22,64,-11,-14,67,-4,Blocks.AIR);
        for (int x : new int[]{-23,-13}) for (int z : new int[]{-12,-3}) fill(x,64,z,x,67,z,Blocks.SPRUCE_LOG);
        fill(-13,64,-8,-13,66,-6,Blocks.AIR);
        fill(-21,65,-3,-15,66,-3,Blocks.GLASS);
        for (int i=0;i<5;i++) fill(-24,68+i,-13+i,-12,68+i,-2-i,Blocks.DARK_OAK_PLANKS);
        put(-18,68,-8,Blocks.SEA_LANTERN);
        put(-21,64,-11,Blocks.CRAFTING_TABLE);
        put(-20,64,-11,Blocks.FURNACE);
        for (int j=0;j<2;j++) {
            put(-16-j,64,-11,Blocks.BARREL);
            var barrel=(BarrelBlockEntity)l.getBlockEntity(new BlockPos(-16-j,64,-11));
            if (j==0) {
                for (int i=0;i<9;i++) barrel.setItem(i,new ItemStack(Items.BREAD,8));
                barrel.setItem(9,new ItemStack(Items.COAL_BLOCK,64));
                barrel.setItem(10,new ItemStack(Items.COBBLESTONE,64));
                barrel.setItem(11,new ItemStack(Items.WHEAT_SEEDS,32));
                barrel.setItem(12,new ItemStack(Items.CARROT,32));
                barrel.setItem(13,new ItemStack(Items.POTATO,32));
                barrel.setItem(14,new ItemStack(Items.BEETROOT_SEEDS,32));
            } else {
                for (int i=0;i<7;i++) barrel.setItem(i,new ItemStack(Blockdrones.ARMOR.get(i).get()));
                for (int i=0;i<12;i++) barrel.setItem(9+i,LaserTests.module(DroneModule.Family.values()[i%3],3));
            }
            barrel.setChanged();
        }
    }

    static void combatDrone(int x, boolean standardOnly) {
        var drone = new DroneEntity(Blockdrones.DRONE.get(), l);
        drone.initializeOwner(UUIDUtil.createOfflinePlayerUUID("Dev"));
        drone.snapTo(x+.5,65,-4.5,0,0);
        drone.power().inventory().setItem(0,new ItemStack(Items.COAL_BLOCK,32));
        drone.emitter.modules.setItem(2,LaserTests.module(DroneModule.Family.COMBAT,3));
        if (standardOnly) drone.turret.allowed = 1;
        if (!drone.setPowered(true) || !l.addFreshEntity(drone)) throw new IllegalStateException();
    }

    static void ringStation(int x, int y, boolean slope) {
        combatDrone(Integer.signum(x)*2,false);
        var stand = new BlockPos(x,y,14);
        fill(x,63,14,x,y-2,14,Blocks.OBSIDIAN);
        put(x,y-2,14,Blocks.SEA_LANTERN);
        put(x,y-1,14,Blockdrones.TRIPOD.get());
        for (var dir : Direction.Plane.HORIZONTAL) {
            int distance = slope && dir.getAxis() == Direction.Axis.Z ? 5 : 4;
            var feet = stand.relative(dir,distance).above(slope ? dir.getStepX()*3 : 0);
            put(feet.getX(),feet.getY()-1,feet.getZ(),Blocks.OBSIDIAN);
            put(feet.getX(),63,feet.getZ(),slope ? orange : teal);
            var husk = EntityTypes.HUSK.create(l,EntitySpawnReason.TRIGGERED);
            husk.snapTo(feet,180,0);
            husk.setNoAi(true);
            husk.setPersistenceRequired();
            if (!l.addFreshEntity(husk)) throw new IllegalStateException();
        }
    }

    static void sentry() {
        combatDrone(0,true);
        put(0,63,7,Blocks.SEA_LANTERN);
        put(0,64,7,Blockdrones.TRIPOD.get());
        // Keep both lanes still. Only the farther husk can acquire the Survival player.
        for (int x : new int[]{-4,6}) {
            int z = x < 0 ? 7 : 10;
            put(x,63,z,x < 0 ? teal : orange);
            var husk = EntityTypes.HUSK.create(l,EntitySpawnReason.TRIGGERED);
            husk.snapTo(x+.5,64,z+.5,180,0);
            husk.setNoAi(x < 0);
            husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            husk.setPersistenceRequired();
            if (!l.addFreshEntity(husk)) throw new IllegalStateException();
        }
        sign(-3,67,4,DyeColor.LIGHT_BLUE,"Stand on diamond","Double Caps","Empty hands","Tap tripod");
        sign(3,67,4,DyeColor.YELLOW,"Watch the shots","Orange first","Cyan second","5 seconds later");
        sign(6,66,11,DyeColor.ORANGE,"01 Attacker","Targets you");
        sign(-4,66,8,DyeColor.CYAN,"02 Nearer husk","No target");
        System.out.println("SENTRY LAB READY");
    }

    static void range() {
        fill(-25,63,28,25,63,52,Blocks.SMOOTH_STONE);
        for (int x=-24;x<=24;x+=8) {
            fill(x-1,63,29,x+1,63,45,x==0 ? teal : Blocks.POLISHED_ANDESITE);
            fill(x-2,64,45,x+2,67,46,Blocks.BRICKS);
            put(x,65,45,Blocks.TARGET);
            var mob=EntityTypes.HUSK.create(l,EntitySpawnReason.TRIGGERED);
            mob.snapTo(x+.5,64,40.5,180,0);
            mob.setNoAi(true);
            mob.setPersistenceRequired();
            l.addFreshEntity(mob);
        }
        fill(14,64,34,18,67,34,Blocks.GLASS);
        sign(18,65,28,DyeColor.LIGHT_BLUE,"Glass lane","Blocked shot","Check first hit","and cooldown");
        sign(-3,65,28,DyeColor.YELLOW,"Husk lane","Empty tap","sends KILL","or J for STD");
        sign(3,65,28,DyeColor.ORANGE,"Orange range","RAP  CLU  CAN","RING sweep","Stay back!");
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post e) {
        var s=e.getServer();
        boolean ringLab = s.getWorldData().getLevelName().equals("Drone Ring Lab");
        boolean sentry = s.getWorldData().getLevelName().equals("Drone Sentry Lab");
        boolean harvest = s.getWorldData().getLevelName().equals("Drone Harvest Lab");
        boolean wide = s.getWorldData().getLevelName().equals("Drone Wide Lab");
        cleanup = s.getWorldData().getLevelName().equals("Drone Cleanup Lab");
        reliability = s.getWorldData().getLevelName().equals("Drone Reliability Lab");
        reinforce = reliability || cleanup || wide || harvest || s.getWorldData().getLevelName().equals("Drone Reinforcement Lab");
        boolean crew = s.getWorldData().getLevelName().equals("Drone Crew Lab");
        reclaim = crew || s.getWorldData().getLevelName().equals("Drone Reclaim Lab");
        stride = s.getWorldData().getLevelName().equals("Drone Stride Lab");
        grove = stride || s.getWorldData().getLevelName().equals("Drone Grove Lab");
        boolean paint = s.getWorldData().getLevelName().equals("Drone Rampart Lab");
        boolean volley = s.getWorldData().getLevelName().equals("Drone Volley Lab");
        if (!s.isDedicatedServer() || !ringLab && !sentry && !reinforce && !reclaim && !grove && !paint && !volley && !s.getWorldData().getLevelName().equals("Drone Squad Action Lab")) return;
        l=s.overworld();
        if (++ticks==8) {
            var rules=l.getGameRules();
            rules.set(GameRules.SPAWN_MOBS,false,s);
            rules.set(GameRules.RANDOM_TICK_SPEED,0,s);
            rules.set(GameRules.ADVANCE_TIME,false,s);
            rules.set(GameRules.ADVANCE_WEATHER,false,s);
            rules.set(GameRules.RESPAWN_RADIUS,0,s);
            s.clockManager().setTotalTicks(l.dimensionType().defaultClock().orElseThrow(),6000);
            l.setRespawnData(LevelData.RespawnData.of(l.dimension(),new BlockPos(0,64,0),0,0));
        }
        if (ticks==10) {
            cabin();
            fill(-1,63,0,1,63,27,teal);
            fill(-16,63,7,12,63,7,Blocks.SMOOTH_STONE);
            put(0,63,0,Blocks.DIAMOND_BLOCK);
            if (ringLab) {
                ringStation(-10,65,false);
                ringStation(10,70,true);
                sign(0,66,5,DyeColor.YELLOW,"Stay on diamond","Double Caps","Empty hands","Tap each tripod");
                sign(-2,66,5,DyeColor.LIGHT_BLUE,"01 Right","Low tripod","Level sweep","4 husks");
                sign(2,66,5,DyeColor.ORANGE,"02 Left","High tripod","Tilted sweep","3 heights");
                System.out.println("RING LAB READY");
                return;
            }
            if (sentry) {
                sentry();
                return;
            }
            if (reliability) {
                for (int i=2;i<=6;i++) drone(i);
                fill(-11,63,10,-5,63,12,Blocks.FARMLAND);
                for (var pos : BlockPos.betweenClosed(-11,64,10,-5,64,12))
                    l.setBlock(pos,((CropBlock)Blocks.CARROTS).getStateForAge(7),2);
                fill(2,64,20,10,70,23,Blocks.DIRT);
                put(6,67,20,Blocks.TARGET);
                sign(-4,67,4,DyeColor.LIGHT_BLUE,"01 Double Caps","Empty hands","4 quick taps","on one carrot");
                sign(4,67,4,DyeColor.YELLOW,"02 J CAN Enter","Tap bullseye","5 sec charge","Stay on diamond");
                sign(-12,65,13,DyeColor.LIME,"Carrots","21 beds first","then bone meal","4 farmers");
                sign(11,65,19,DyeColor.YELLOW,"Cannon range","One iron shot","32 durability","2 HP strain");
                System.out.println("RELIABILITY LAB READY");
                return;
            }
            if (cleanup) {
                for (int i=2;i<=6;i++) drone(i);
                var dev = new net.neoforged.neoforge.common.util.FakePlayer(l,
                        new com.mojang.authlib.GameProfile(UUIDUtil.createOfflinePlayerUUID("Dev"),"Dev"));
                var stroke = java.util.UUID.randomUUID();
                fill(-6,63,10,6,63,18,Blocks.STONE);
                for (var pos : BlockPos.betweenClosed(-2,64,14,2,67,14)) {
                    var block = pos.getY() < 66 || pos.getX() == 0 ? Blocks.OBSIDIAN : Blocks.COBBLESTONE;
                    l.setBlock(pos,block.defaultBlockState(),2);
                    WallHistory.get(l).placed(dev,stroke,pos,block.defaultBlockState());
                }
                put(3,63,14,Blocks.EMERALD_BLOCK);
                put(3,64,14,Blocks.COBBLESTONE);
                sign(3,66,4,DyeColor.LIGHT_BLUE,"01 Double Caps","5 drones","J RCLW Enter","Tap wall once");
                sign(-3,66,4,DyeColor.YELLOW,"02 Watch","4 iron helpers","gather while","diamond cuts");
                sign(4,65,13,DyeColor.LIME,"Control","Keep stone","on emerald");
                System.out.println("CLEANUP LAB READY");
                return;
            }
            for (int i=0;i<18;i++) drone(i);
            if (wide) {
                for (int i=18;i<22;i++) drone(i);
                var dev = new net.neoforged.neoforge.common.util.FakePlayer(l,
                        new com.mojang.authlib.GameProfile(UUIDUtil.createOfflinePlayerUUID("Dev"),"Dev"));
                var stroke = java.util.UUID.randomUUID();
                fill(-23,63,16,23,63,24,Blocks.STONE);
                for (var pos : BlockPos.betweenClosed(-20,64,20,19,75,20)) {
                    l.setBlock(pos,Blocks.COBBLESTONE.defaultBlockState(),2);
                    WallHistory.get(l).placed(dev,stroke,pos,Blocks.COBBLESTONE.defaultBlockState());
                }
                put(20,63,20,Blocks.EMERALD_BLOCK);
                put(20,64,20,Blocks.COBBLESTONE);
                fill(-11,63,10,-5,63,12,Blocks.FARMLAND);
                for (var pos : BlockPos.betweenClosed(-11,64,10,-5,64,12))
                    l.setBlock(pos,((CropBlock)Blocks.CARROTS).getStateForAge(7),2);
                sign(4,67,4,DyeColor.LIGHT_BLUE,"01 Double Caps","Empty hands","4 taps carrots","Watch the eyes");
                sign(5,67,4,DyeColor.YELLOW,"02 J RCLW","9 taps center","480 blocks","16 recyclers");
                sign(-12,65,13,DyeColor.YELLOW,"Carrots","4 taps quickly","21 plants","Eyes down");
                sign(21,65,18,DyeColor.LIME,"Control","Keep stone","on emerald","Separate block");
                System.out.println("WIDE LAB READY");
                return;
            }
            if (reinforce) {
                fill(-11,63,10,-5,63,12,Blocks.FARMLAND);
                for (var pos : BlockPos.betweenClosed(-11,64,10,-5,64,12)) {
                    l.setBlock(pos,((CropBlock)Blocks.CARROTS).getStateForAge(7),2);
                }
                fill(7,68,8,11,70,12,Blocks.OAK_LEAVES);
                fill(9,64,10,9,68,10,Blocks.OAK_LOG);
                fill(-1,64,14,1,67,14,Blocks.COBBLESTONE);
                sign(3,67,4,DyeColor.LIGHT_BLUE,"01 Double Caps","Empty hands","Tap repeatedly","to add drones");
                sign(-12,65,13,DyeColor.YELLOW,"02 Carrots","Tap one ripe",harvest ? "plant 4 times" : "plant 3 times","Watch replant");
                if (harvest) {
                    put(1,64,-5,Blocks.GOLD_BLOCK);
                    var gold = new net.minecraft.world.entity.item.ItemEntity(l,1.5,65,-4.5,
                            new ItemStack(Items.GOLD_INGOT,7),0,0,0);
                    gold.setPickUpDelay(55);
                    l.addFreshEntity(gold);
                    sign(4,67,4,DyeColor.YELLOW,"Before Caps","Gold behind","Drone picks up","7 ingots");
                }
                sign(12,65,13,DyeColor.LIME,"03 Oak","Tap trunk 3x","One enters","Others assist");
                sign(3,65,15,DyeColor.LIGHT_BLUE,"04 J then RCLW","Tap wall 3x","3 then 4 then 5","Check drops");
                System.out.println("REINFORCEMENT LAB READY");
                return;
            }
            if (reclaim) {
                fill(-1,63,1,1,63,1,Blocks.GOLD_BLOCK);
                fill(-1,63,14,1,63,14,orange);
                fill(-11,64,12,-9,66,12,Blocks.COBBLESTONE);
                var dev = new net.neoforged.neoforge.common.util.FakePlayer(l,
                        new com.mojang.authlib.GameProfile(UUIDUtil.createOfflinePlayerUUID("Dev"),"Dev"));
                var id = java.util.UUID.randomUUID();
                for (int i=0;i<5;i++) for (int y=64;y<67;y++) {
                    var pos=new BlockPos(9+Math.min(i,2),y,12+Math.max(i-2,0));
                    var block=i==0?Blocks.OBSIDIAN:Blocks.COBBLESTONE;
                    l.setBlock(pos,block.defaultBlockState(),2);
                    WallHistory.get(l).placed(dev,id,pos,block.defaultBlockState());
                }
                fill(8,64,12,8,66,12,Blocks.COBBLESTONE);
                put(8,63,12,Blocks.EMERALD_BLOCK);
                sign(5,67,5,DyeColor.LIGHT_BLUE,"01 Double Caps","J then SHEL","Use, turn, use","Repeat quickly");
                sign(-5,67,5,DyeColor.YELLOW,"02 J then WALL","Gold up close","Orange ahead","Use RCLW");
                sign(-13,65,13,DyeColor.LIME,"03 Older wall","J then RCLW","Aim at face","Collect nine");
                sign(7,65,15,DyeColor.LIME,"04 Bent wall","Aim at black","Spare column","on emerald");
                if (crew) {
                    fill(-3,67,-3,3,67,-3,Blocks.SEA_LANTERN);
                    put(0,67,-1,Blocks.SEA_LANTERN);
                    put(1,67,0,Blocks.SEA_LANTERN);
                    sign(7,65,15,DyeColor.LIME,"04 Bent wall","Any block","Spare column","on emerald");
                    sign(4,67,-2,DyeColor.LIGHT_BLUE,"05 SHEL","Fly around","the lights","17 guards");
                }
                System.out.println(crew ? "CREW LAB READY" : "RECLAIM LAB READY");
                return;
            }
            if (stride) {
                fill(-2,63,17,2,63,17,orange);
                fill(18,63,-2,18,63,2,orange);
                fill(-14,63,10,-11,63,11,Blocks.FARMLAND);
                for (var pos : BlockPos.betweenClosed(-14,64,10,-11,64,11)) {
                    l.setBlock(pos,((CropBlock)Blocks.CARROTS).getStateForAge(7),2);
                }
                fill(10,64,11,10,68,11,Blocks.OAK_LOG);
                put(11,68,11,Blocks.OAK_LOG);
                fill(8,69,9,12,70,13,Blocks.OAK_LEAVES);
                fill(9,71,10,11,71,12,Blocks.OAK_LEAVES);
                put(-4,64,4,Blocks.BARREL);
                var armor=(BarrelBlockEntity)l.getBlockEntity(new BlockPos(-4,64,4));
                int index=0;
                for (Item piece : new Item[]{Items.LEATHER_HELMET,Items.LEATHER_CHESTPLATE,
                        Items.LEATHER_LEGGINGS,Items.LEATHER_BOOTS}) armor.setItem(index++,new ItemStack(piece));
                armor.setChanged();
                sign(4,67,4,DyeColor.LIGHT_BLUE,"01 Double Caps","J then SHEL","Tap twice","Walk on cyan");
                sign(-4,67,4,DyeColor.LIGHT_BLUE,"02 J then ARMR","Leather below","Wear then Use","Check armor");
                sign(-6,65,18,DyeColor.ORANGE,"03 WALL","Orange strips","Drag up and","across, release");
                sign(16,65,5,DyeColor.ORANGE,"04 WALL","Face east","Try the other","vertical plane");
                sign(-13,65,13,DyeColor.YELLOW,"05 Farm","Empty hands","Tap carrots","Replant first");
                sign(10,65,15,DyeColor.LIME,"06 Oak","Empty hands","Tap trunk","Watch angle");
                System.out.println("STRIDE LAB READY");
                return;
            }
            if (grove) {
                fill(-7,64,21,7,68,22,Blocks.OBSIDIAN);
                for (int x : new int[]{-4,0,4}) put(x,65,21,Blocks.TARGET);
                fill(-15,63,13,-12,63,14,Blocks.FARMLAND);
                for (var pos : BlockPos.betweenClosed(-15,64,13,-12,64,14)) {
                    l.setBlock(pos,((CropBlock)Blocks.CARROTS).getStateForAge(7),2);
                }
                fill(-14,63,1,-10,63,5,Blocks.MOSS_BLOCK);
                put(-12,63,3,Blocks.DIRT);
                for (int i=0;i<3;i++) {
                    int x=10+i*7, z=12-i*2;
                    Block logs=i==0?Blocks.OAK_LOG:i==1?Blocks.BIRCH_LOG:Blocks.SPRUCE_LOG;
                    Block leaves=i==0?Blocks.OAK_LEAVES:i==1?Blocks.BIRCH_LEAVES:Blocks.SPRUCE_LEAVES;
                    fill(x,64,z,x+(i==2?1:0),67,z,logs);
                    if(i==0)put(x+1,67,z,logs);
                    fill(x-1,68,z-1,x+1,68,z+1,leaves);
                    fill(x,69,z-1,x,69,z+1,leaves);
                }
                sign(-4,67,5,DyeColor.LIGHT_BLUE,"01 Squad","Double Caps","J then SHEL","Use to toggle");
                sign(0,69,21,DyeColor.ORANGE,"02 Fire","Hold STD CLU","Sweep CAN","Stand back");
                sign(-15,65,16,DyeColor.YELLOW,"03 Farm","Empty hands","Tap carrots","Watch regrowth");
                sign(11,65,15,DyeColor.LIME,"04 Trees","Tap one trunk","Hold for more","Check cargo");
                sign(-14,65,6,DyeColor.GREEN,"05 PLNT","Dirt on moss","Tap one","Hold for all");
                System.out.println("GROVE LAB READY");
                return;
            }
            if (volley) {
                fill(-6,64,20,6,67,20,Blocks.OBSIDIAN);
                for (int x : new int[]{-4,0,4}) put(x,65,20,Blocks.TARGET);
                fill(-15,64,23,-8,68,23,Blocks.OBSIDIAN);
                fill(-13,64,17,-9,67,17,Blocks.GLASS);
                put(-11,65,17,Blocks.TARGET);
                fill(9,63,7,12,63,9,Blocks.FARMLAND);
                for (var pos : BlockPos.betweenClosed(9,64,7,12,64,9)) {
                    l.setBlock(pos,((CropBlock)Blocks.CARROTS).getStateForAge(7),2);
                }
                sign(-4,67,5,DyeColor.LIGHT_BLUE,"01 Recruit","Double Caps","Stay on blue","J then code");
                sign(0,68,20,DyeColor.ORANGE,"02 RAP","Hold Use","Sweep targets","Release");
                sign(-11,69,23,DyeColor.YELLOW,"03 CAN","Shoot glass","Click twice","Watch charges");
                sign(12,65,11,DyeColor.LIME,"04 Carrots","Empty hands","Tap crop","Inspect cargo");
                System.out.println("VOLLEY LAB READY");
                return;
            }
            if (paint) {
                fill(-10,63,8,10,63,20,Blocks.SMOOTH_STONE);
                fill(-8,63,13,-4,63,15,orange);
                put(-6,63,14,Blocks.GOLD_BLOCK);
                fill(1,63,15,7,63,15,teal);
                fill(7,63,10,7,63,15,teal);
                sign(-4,67,6,DyeColor.LIGHT_BLUE,"01 SHEL","Double Caps","J then SHEL","Tap to box in");
                sign(4,67,6,DyeColor.LIME,"02 Release","Use a guard","to release","or tap SHEL");
                sign(-10,65,18,DyeColor.YELLOW,"03 WALL","Tap gold","3 by 3 wall","9 blocks");
                sign(10,65,18,DyeColor.LIGHT_BLUE,"04 Brush","Hold WALL","Trace cyan","Release");
                sign(0,67,22,DyeColor.ORANGE,"05 Fire","J then STD","Aim at husks","from diamond");
                for (int x : new int[]{-8,0,8}) {
                    fill(x-2,64,27,x+2,67,27,Blocks.BRICKS);
                    put(x,65,27,Blocks.TARGET);
                    var mob=EntityTypes.HUSK.create(l,EntitySpawnReason.TRIGGERED);
                    mob.snapTo(x+.5,64,24.5,180,0);
                    mob.setNoAi(true);
                    mob.setPersistenceRequired();
                    l.addFreshEntity(mob);
                }
                System.out.println("RAMPART LAB READY");
                return;
            }
            sign(-3,65,3,DyeColor.LIGHT_BLUE,"01 Recruit","Double-tap","Caps Lock","18 on lamps");
            sign(3,65,3,DyeColor.LIME,"02 Actions","J then code","Enter to equip","Use / Q drops");
            sign(6,65,3,DyeColor.YELLOW,"03 SHEL","Call 1 or 18","Use to toggle","physical cover");
            sign(-9,65,3,DyeColor.YELLOW,"Cabin behind","Two barrels","Fill hotbar","J tests full");
            for (int x : new int[]{-6,0,6,11}) {
                fill(x-1,63,9,x+1,63,11,black);
                put(x,64,10,x==0 ? Blocks.IRON_ORE : x==6 ? Blocks.EMERALD_BLOCK :
                        x==-6 ? Blocks.GOLD_BLOCK : Blockdrones.TRIPOD.get());
            }
            sign(6,66,12,DyeColor.LIME,"04 Hover","Empty hands","Tap emerald","then IDLE");
            sign(0,66,12,DyeColor.YELLOW,"05 Mine","Double click","iron ore","Check cargo");
            sign(-6,66,12,DyeColor.YELLOW,"06 Post","Hold on gold","Free TURRET","No tripod");
            sign(11,66,12,DyeColor.LIGHT_BLUE,"07 Dock","Tap tripod","Braced","TURRET");
            for (int i=0;i<4;i++) for (int j=0;j<3;j++) {
                var crop=(CropBlock)new Block[]{Blocks.WHEAT,Blocks.CARROTS,Blocks.POTATOES,Blocks.BEETROOTS}[i];
                put(-14+i,63,9+j,Blocks.FARMLAND);
                l.setBlock(new BlockPos(-14+i,64,9+j),crop.getStateForAge(j==1 ? 1 : crop.getMaxAge()),2);
            }
            fill(-15,63,9,-15,63,11,Blocks.WATER);
            sign(-13,66,13,DyeColor.LIME,"08 Farm","Tap ripe crop","Middle young","Check seeds");
            fill(-8,63,20,-4,63,22,orange);
            sign(-9,65,22,DyeColor.YELLOW,"09 WALL","J then WALL","Aim at orange","9 cargo blocks");
            range();
            System.out.println("ACTION LAB READY");
        }
        if (ticks==55) s.halt(false);
    }
}
