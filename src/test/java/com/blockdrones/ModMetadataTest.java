package com.blockdrones;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import net.neoforged.fml.common.Mod;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ModMetadataTest {
    @Test
    void generatedDescriptorMatchesEntrypoint() throws IOException {
        var mod = Blockdrones.class.getAnnotation(Mod.class);
        assertNotNull(mod);
        assertEquals("blockdrones", mod.value());

        try (var resource = Blockdrones.class.getResourceAsStream("/META-INF/neoforge.mods.toml")) {
            assertNotNull(resource, "Missing NeoForge descriptor");
            String descriptor = new String(resource.readAllBytes(), StandardCharsets.UTF_8);
            assertFalse(descriptor.contains("${"), "Unexpanded template placeholder");
            assertTrue(descriptor.contains("modId=\"" + mod.value() + "\""));
            assertTrue(descriptor.contains("displayName=\"Blockdrones\""));
        }
    }
}
