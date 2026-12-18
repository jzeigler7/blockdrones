# BLOCK-001 — Universal drone entity foundation

The owner authorized this first [Personal Guardian](PERSONAL_GUARDIAN.md) ticket on 2026-12-18. The drone is an unpowered test chassis. The [entity specification](../design/DRONE_ENTITY.md) describes the full milestone.

## Original playtest

[BLOCK-003](BLOCK-003.md) replaced the spawn command with the Creative Drone Placer. The steps below describe the original checkpoint.

1. Use the [JDK 25 setup](../technical/DEVELOPMENT.md) and run `.\gradlew.bat runClient`. Create a disposable Creative world with commands enabled.
2. Look at the top of a solid block two or three blocks ahead. Run `/blockdrones spawn`. The command places the drone in the neighboring space on the face you selected. It requires a player with the same command permission as vanilla summon. The server assigns that player's UUID as owner. There is no spawn egg or direct vanilla summon route.
3. Aim at the drone to see its name, such as `Drone BD-1`. Walk around it, place blocks next to it and try a second drone. Check whether the shape, spacing, legibility and physical contact feel right in a cramped build.
4. Optionally remove a support block over a drop or put a drone in water. An unpowered drone falls, can take fall damage and dies in water. There is no death explosion yet.

To inspect the nearest drone as an operator, use `/data get entity @e[type=blockdrones:drone,sort=nearest,limit=1] Health`. Replace `Health` with `DroneNumber`, `UUID` or `DroneOwner` to inspect the identifiers. Compare the owner with `/data get entity @s UUID`. Use a world with just one nearby drone for unambiguous results.

## Owner playtest and follow-up

The owner approved the cube's size, solid block-like contact with players, knockback when struck, ID visibility and falling behavior. Preserve those properties. Keep the current aesthetic for now and revisit the [visual cues](../design/DRONE_ENTITY.md#visual-feedback-candidates-from-the-block-001-playtest) when the underlying state is available.

The owner reported that spawning next to an existing drone could fail. Minecraft's movement query expands its entity search, which counted a touching cube as an obstruction. The spawn command now uses the block-placement obstruction check together with block, fluid and border checks. Aim at the **ground immediately beside** the first drone. The command targets a block face, so aiming at the drone itself does not select its side.

The owner reaffirmed the fiery death explosion in the entity specification. The current foundation uses ordinary death. A separate damage ticket should cover blast limits, fire, terrain damage, nearby players and drones, and bounded chain reactions. Inventory-dependent scaling follows real inventory support.

## Implementation decisions

- A single `blockdrones:drone` extends `LivingEntity`. Vanilla handles gravity, UUID, saving, basic damage and death. This base has no natural distance despawn logic or mob AI. The collision box measures 1 × 1 × 1 with its origin at bottom center. The initial health of 10 HP is tunable.
- The server issues a monotonically increasing number from world-wide saved data, shared across dimensions. A normal reload keeps the number. Structure copies that omit the original UUID get a new number. Back up the entire save, including `data/blockdrones/drone_ids.dat`. Editing NBT or restoring only part of a save can invalidate uniqueness.
- The public number syncs through entity data. Ownership stays server-side. Gameplay access checks for inventories and directive controls remain part of their respective tickets.
- The client renders a provisional pixel-art cube with a cyan lens. The lens is decorative. The server uses vanilla `isInWater()` as the initial contact test. Rain alone does not trigger it. Precise fluid edge cases remain open for playtesting. Poison and hunger are rejected.
- Flight, fuel, faction systems, inventories, equipment, explosive death, menus, directives, navigation and combat remain out of scope.

## Verification

The playtest regression reproduced the original failure with one drone where two were expected. After the placement fix, `.\gradlew.bat build runGameTestServer --no-build-cache` passed JUnit and all six GameTests. The spawn test now covers exact overlap, partial overlap after displacement and legal face-to-face contact. The collision test also checks that a knockback impulse still moves the drone.

The command `.\gradlew.bat clean build runGameTestServer --no-build-cache --console=plain` passed the JUnit metadata check and all six required GameTests. These cover mod loading, player permissions and overlapping spawns, ownership and identity round trips, damage, status effects, collision, falling and water death. The packaged JAR contains the entity, client renderer, localization and texture. Test fixtures stay in the development source set.

A local development client joined a dedicated server on loopback. The smoke test used temporary Gradle run directories and a whitelisted test player. The server ran `execute as dronetest at @s run blockdrones spawn` with that player's view aimed at a platform. The client rendered the cube and its nameplate. After 3 damage, a world save, complete shutdown and server restart, BD-1 retained its UUID, owner UUID, display number and 7 HP. The client rejoined, the next drone was BD-2, and a repeated spawn in the occupied space failed. The temporary test chunk ticket was released and both processes stopped normally.

The restart check used one client. Concurrent players, large populations and separate installation of the packaged JAR remain untested.
