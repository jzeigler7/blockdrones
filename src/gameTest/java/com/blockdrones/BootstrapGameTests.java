package com.blockdrones;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = Blockdrones.MOD_ID)
public final class BootstrapGameTests {
    @SubscribeEvent
    static void registerTests(RegisterEvent event) {
        var id = Identifier.fromNamespaceAndPath(Blockdrones.MOD_ID, "mod_loaded");
        event.register(Registries.TEST_FUNCTION, id, () -> helper -> {
            helper.assertTrue(ModList.get().isLoaded(Blockdrones.MOD_ID), "Blockdrones is missing from the mod list");
            helper.succeed();
        });
    }
}
