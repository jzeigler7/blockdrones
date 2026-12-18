package com.blockdrones;

import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(Blockdrones.MOD_ID)
public final class Blockdrones {
    public static final String MOD_ID = "blockdrones";

    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(MOD_ID);
    public static final DeferredHolder<EntityType<?>, EntityType<DroneEntity>> DRONE =
            ENTITIES.registerEntityType("drone", DroneEntity::new, MobCategory.MISC,
                    builder -> builder.sized(1.0F, 1.0F).eyeHeight(0.5F).noSummon());

    public Blockdrones(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(Blockdrones::registerAttributes);
        NeoForge.EVENT_BUS.addListener(DroneCommand::register);
        LogUtils.getLogger().info("Blockdrones initialized");
    }

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(DRONE.get(), DroneEntity.createAttributes().build());
    }
}
