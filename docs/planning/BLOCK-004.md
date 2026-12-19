# BLOCK-004 — Drone death explosions

The owner selected this ticket after BLOCK-003. The [entity design](../design/DRONE_ENTITY.md#inventory-and-environmental-consequences) calls for a fiery blast that threatens the owner and nearby drones. The values below are for field testing.

## Behavior

- A lethal hit, fall or water contact marks the center of the drone for one server-side explosion. Death immediately invalidates the menu, removes the roster entry and expires unused burn time. Ordinary removal, unloading, dimension changes and save/load do not arm a blast.
- On December 19 the owner requested terrain damage and roughly half an ordinary creeper's damage. Use the normal creeper radius of 3 and multiply vanilla entity damage by 50% at the same distance and exposure, before target defenses. Halving radius would also change reach and falloff. Knockback, sound and terrain damage follow vanilla mob explosion rules. Blocks can break and placed TNT can ignite when `minecraft:mob_griefing` permits. Flame particles place no fire.
- Each carried TNT adds 25 percentage points and each gunpowder adds 6.25, up to 100% of ordinary creeper damage. Only damage and particle intensity scale with cargo. Consume TNT first regardless of slot order. For example, one TNT and six gunpowder reach the cap with two gunpowder left. After the explosion, drop the remaining inventory once. Later blasts, lava and other vanilla hazards can still destroy those drops.
- [Water discharge and overdrive](../design/2026-12-18_DESIGN_DECISIONS.md#4-death-in-water-electrical-discharge) are separate future decisions about how effects combine. This ticket adds no intentional detonation, attacks, armor, recipes or AI.

## Chain reactions and persistence

The server allows two drone explosions per tick across all dimensions. Death records one pending position on the dying drone. Its next entity tick takes a slot if available, clears the marker and explodes. A drone killed by that blast waits for its own tick. No nested calls or separate queue of entities are needed.

When the budget is full, the dying drone waits without advancing its removal timer. Each holds at most one pending blast and its original inventory. A chunk unload saves both. They resume when the entity ticks again. No extra chunk tickets are added. A spent drone and a structure copy without the original UUID cannot replay the blast. A continuous stream of deaths can delay later entities, with no fixed deadline under sustained overload.

## Command-free playtest

1. Use **Client** with a disposable Creative world. Take the Drone Placer, a water bucket, TNT, gunpowder and some stone. Keep isolated trials at least eight blocks apart.
2. Place an empty drone on a support 16 blocks above dirt and glass, away from builds. Remove its support. Check for a crater, no placed fire and removal from **K**. Water can shield terrain, so test water contact separately with the bucket.
3. Right-click another drone and add one TNT, six gunpowder and four stone. Repeat the water test. Look for two gunpowder and four stone after the blast. Try an unpowered drone over a 16-block drop by removing its support.
4. Place two drones side by side, load one with two TNT and destroy that one. Check the secondary explosion. Compare the timing and particle visibility with the empty case. Creative players are immune to damage.

## Verification

On JDK 25, `.\gradlew.bat build runGameTestServer --offline --console=plain` passed JUnit and all 22 required GameTests. The 100-drone cluster took 50 blast ticks with a peak whole tick of 33.66 ms.

The terrain revision uses GameTests to compare an iron golem's health loss with the 26.3 vanilla damage calculator. The empty case checks half damage and broken glass. The fully loaded case checks full damage and intact glass with mob griefing disabled. The cargo case checks destroyed dirt and glass over surviving obsidian.

### Earlier measurements before the terrain revision

- On JDK 25, `.\gradlew.bat clean build runGameTestServer prepareClientRun prepareServerRun --offline --no-build-cache --console=plain` passed JUnit and all 20 dedicated GameTests. Tests observe actual NeoForge detonations, including a Survival test owner taking damage and knockback, a secondary drone death, water and fall deaths, drops, intact terrain, menu and roster invalidation, and pending versus spent saves.
- A temporary development helper ran `runServer` twice on loopback. A live drone with three gunpowder and seven gold ingots unloaded and reloaded with the same UUID and no blast. The server stopped after lethal damage but before detonation. On restart it produced one strength-1.75 explosion, seven gold ingots and no remaining drone.
- A second loopback test used temporary helpers with `runClient` and `runServer`. The first connection failed the whitelist check. A fresh server with the test player whitelisted accepted the client. The client used the Creative placer, opened the drone menu and shift-clicked two TNT and four diamonds into one of two adjacent drones. The server applied lethal damage. It recorded strength 1 for an isolated empty drone, 3 for the loaded drone and 1 for its neighbor. Screenshots showed the transferred stacks, flames and smoke, both drones dying and the stone floor intact. Audio quality, manual controls and simultaneous human players still need field testing.
- The cluster GameTest kills 100 drones carrying two TNT each in a 5 × 4 × 5 group. It reads Minecraft's whole-server tick times for ticks with detonations. On an i7-10750H, an initial four-per-tick run peaked at 80.23 ms. Two per tick peaked at 44.26 ms. After skipping exposure checks on already dead drones, two clean runs peaked at 23.46 ms and 42.91 ms across 50 blast ticks each. These are individual runs on a dedicated test server without connected clients. They do not predict sustained live-world performance.
