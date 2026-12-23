package com.blockdrones;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.imageio.ImageIO;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DroneArtTest {
    private static final int FACE = 16;
    private static final int LIGHT_FACE = 2 * FACE;

    @Test
    void laserSoundsHaveDistinctClipsAndCaptions() throws IOException {
        var sounds = json("sounds");
        var names = json("lang/en_us");
        var clips = new java.util.HashSet<String>();
        for (String mode : List.of("harvest", "standard", "rapid", "cluster", "cannon", "charge")) {
            var sound = sounds.getAsJsonObject("laser." + mode);
            assertTrue(names.has(sound.get("subtitle").getAsString()));
            String clip = sound.getAsJsonArray("sounds").get(0).getAsString();
            assertTrue(clips.add(clip) && clip.startsWith("blockdrones:"));
            try (var stream = resource(clip.replace("blockdrones:", "sounds/") + ".ogg")) {
                assertEquals("OggS", new String(stream.readNBytes(4), StandardCharsets.US_ASCII));
            }
        }
    }

    @Test
    void tripodItemAndBlockUseTheSameModel() throws IOException {
        var item = json("items/tripod").getAsJsonObject("model").getAsJsonArray("models");
        var block = json("blockstates/tripod").getAsJsonArray("multipart");
        for (int index = 0; index < 2; index++) {
            String part = index == 0 ? "tripod" : "tripod_seat";
            String model = item.get(index).getAsJsonObject().get("model").getAsString();
            assertEquals("blockdrones:block/" + part, model);
            assertEquals(model, block.get(index).getAsJsonObject().getAsJsonObject("apply").get("model").getAsString());
            assertTrue(json("models/block/" + part).has("elements"));
        }
        assertEquals("false", block.get(1).getAsJsonObject().getAsJsonObject("when").get("occupied").getAsString());
        assertTrue(json("lang/en_us").has("block.blockdrones.tripod"));
    }

    @Test
    void modulesHaveDistinctNamedSprites() throws IOException {
        var pixels = new java.util.HashSet<Integer>();
        var names = json("lang/en_us");
        for (String tier : List.of("wooden", "stone", "copper", "iron", "golden", "diamond", "netherite")) {
            for (String family : List.of("extraction", "agricultural", "combat")) {
                String id = tier + "_" + family + "_module";
                String model = "blockdrones:item/" + id;
                assertTrue(names.has("item.blockdrones." + id));
                assertEquals(model, json("items/" + id).getAsJsonObject("model").get("model").getAsString());
                assertEquals(model, json("models/item/" + id).getAsJsonObject("textures").get("layer0").getAsString());
                var sprite = texture("item/" + id);
                assertEquals(FACE, sprite.getWidth());
                assertEquals(FACE, sprite.getHeight());
                assertTrue(pixels.add(java.util.Arrays.hashCode(sprite.getRGB(0, 0, FACE, FACE, null, 0, FACE))), id);
            }
        }
    }

    @Test
    void wiringMeetsAcrossCubeEdges() throws IOException {
        var lights = texture("entity/drone_lights");
        assertEquals(4 * LIGHT_FACE, lights.getWidth());
        assertEquals(2 * LIGHT_FACE, lights.getHeight());
        // ModelPart unwraps the four walls in a strip. Both caps put their front edge at the bottom.
        for (int wall = 0; wall < 4; wall++) {
            int start = wall * LIGHT_FACE;
            int next = (start + LIGHT_FACE) % lights.getWidth();
            int crossings = 0;
            for (int i = 0; i < LIGHT_FACE; i++) {
                int end = start + LIGHT_FACE - 1;
                int wire = lights.getRGB(end, LIGHT_FACE + i);
                assertEquals(wire, lights.getRGB(next, LIGHT_FACE + i), "wall seam " + wall);
                if ((wire >>> 24) != 0) crossings++;
            }
            assertTrue(crossings > 0, "No wiring across wall seam " + wall);
        }
        for (int cap = 1; cap <= 2; cap++) {
            int x = cap * LIGHT_FACE;
            int y = cap == 1 ? LIGHT_FACE : 2 * LIGHT_FACE - 1;
            for (int i = 0; i < LIGHT_FACE; i++) {
                assertEquals(lights.getRGB(i, y), lights.getRGB(x, i), "left edge");
                assertEquals(lights.getRGB(LIGHT_FACE + i, y), lights.getRGB(x + i, LIGHT_FACE - 1), "front edge");
                assertEquals(lights.getRGB(3 * LIGHT_FACE - 1 - i, y), lights.getRGB(x + LIGHT_FACE - 1, i), "right edge");
                assertEquals(lights.getRGB(4 * LIGHT_FACE - 1 - i, y), lights.getRGB(x + i, 0), "back edge");
            }
        }
    }

    @Test
    void armorHidesOnlyTheWiringUnderItsFrame() throws IOException {
        var bare = texture("entity/drone_lights");
        var armored = texture("entity/drone_armored_lights");
        assertEquals(bare.getWidth(), armored.getWidth());
        assertEquals(bare.getHeight(), armored.getHeight());
        for (int y = 0; y < bare.getHeight(); y++) {
            for (int x = 0; x < bare.getWidth(); x++) {
                int expected = underFrame(x / 2, y / 2) ? 0 : bare.getRGB(x, y);
                assertEquals(expected, armored.getRGB(x, y), "armored light map at " + x + ", " + y);
            }
        }
    }

    private static boolean underFrame(int x, int y) {
        // The two unused corners of the unfolded texture include the LED sample patch.
        if (y < FACE && (x < FACE || x >= 3 * FACE)) return false;
        int dx = Math.min(x % FACE, FACE - 1 - x % FACE);
        int dy = Math.min(y % FACE, FACE - 1 - y % FACE);
        return dx < 2 || dy < 2 || (dx < 3 && dy < 3);
    }

    @Test
    void armorAssetsResolveAndLeaveLightsExposed() throws IOException {
        var chassis = texture("entity/drone");
        assertEquals(4 * FACE, chassis.getWidth());
        assertEquals(2 * FACE, chassis.getHeight());
        var bareLights = texture("entity/drone_lights");
        var lights = texture("entity/drone_armored_lights");
        for (String tier : List.of("leather", "chainmail", "copper", "iron", "gold", "diamond", "netherite")) {
            String id = tier + "_drone_armor";
            var model = json("items/" + id).getAsJsonObject("model");
            assertEquals("minecraft:model", model.get("type").getAsString());
            assertEquals("blockdrones:item/" + id, model.get("model").getAsString());
            var sprite = json("models/item/" + id);
            assertEquals("minecraft:item/generated", sprite.get("parent").getAsString());
            assertEquals("blockdrones:item/" + id, sprite.getAsJsonObject("textures").get("layer0").getAsString());
            var icon = texture("item/" + id);
            assertEquals(16, icon.getWidth());
            assertEquals(16, icon.getHeight());
            assertEquals(0, icon.getRGB(0, 0) >>> 24, id);
            // The front post separates two open sides beneath the open top.
            assertEquals(0, icon.getRGB(8, 4) >>> 24, id);
            for (int y = 8; y <= 10; y++) {
                assertEquals(0, icon.getRGB(4, y) >>> 24, id);
                assertEquals(255, icon.getRGB(7, y) >>> 24, id);
                assertEquals(255, icon.getRGB(8, y) >>> 24, id);
                assertEquals(0, icon.getRGB(11, y) >>> 24, id);
            }

            var shell = texture("entity/" + id);
            assertEquals(4 * FACE, shell.getWidth());
            assertEquals(2 * FACE, shell.getHeight());
            // A single surface pixel spans four samples in the finer wiring overlay.
            for (int v = 0; v < lights.getHeight(); v++) {
                for (int u = 0; u < lights.getWidth(); u++) {
                    int x = u / 2;
                    int y = v / 2;
                    boolean ledPanel = y >= FACE + 11 && y < FACE + 14 && x >= FACE + 3 && x < FACE + 13;
                    if ((lights.getRGB(u, v) >>> 24) != 0 || ledPanel) {
                        assertEquals(chassis.getRGB(x, y), shell.getRGB(x, y), id + " covers a light");
                    }
                    if (underFrame(x, y) && (bareLights.getRGB(u, v) >>> 24) != 0) {
                        assertNotEquals(chassis.getRGB(x, y), shell.getRGB(x, y), id + " exposes an edge wire");
                    }
                }
            }
        }
    }

    private InputStream resource(String path) {
        var stream = getClass().getResourceAsStream("/assets/blockdrones/" + path);
        assertNotNull(stream, path);
        return stream;
    }

    private JsonObject json(String path) throws IOException {
        try (var stream = resource(path + ".json")) {
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private BufferedImage texture(String path) throws IOException {
        try (var stream = resource("textures/" + path + ".png")) {
            return ImageIO.read(stream);
        }
    }
}
