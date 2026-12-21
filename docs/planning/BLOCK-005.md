# BLOCK-005 — Drone armor

The owner approved seven tiers of drone armor and a dedicated equipment slot on 2026-12-19. See the [entity design](../design/DRONE_ENTITY.md#armor-and-equipment) and [menu requirements](../design/DRONE_GUI.md).

## Command-free playtest

1. Launch **Client** and use a disposable Creative world. Find the **Drone Placer** and search for **Drone Armor** in the Creative inventory. Armor is also in Combat. Hover to check the item name. Drone armor uses vanilla chestplate icons.
2. Place a drone, right-click it and shift-click Iron Drone Armor from your inventory. The slot beside the cargo grid should show 60% protection and 240 / 240 durability. All 18 cargo slots remain free. Shift-click another piece to stow it as cargo. Try placing a vanilla chestplate in the equipment slot.
3. Leave the drone off and remove a support over a five-block drop. Check health and wear. Compare with an unarmored drone at the same height. Shift-click the equipped piece to retrieve it, or drag another tier onto it to swap. Close and reopen the menu, then save and rejoin.
4. Keep water and lethal drops away from builds. All seven tiers die in water. [Death blasts](BLOCK-004.md) can destroy terrain, hit bystanders and trigger other drones.

## Playtest defaults

| Tier | Reduction | Durability |
| --- | ---: | ---: |
| Leather | 20% | 80 |
| Chainmail | 35% | 240 |
| Copper | 45% | 176 |
| Iron | 60% | 240 |
| Gold | 65% | 112 |
| Diamond | 80% | 528 |
| Netherite | 90% | 592 |

Only the equipped piece counts. The nearby owner menu accepts a single usable drone armor item. Players can carry these items but cannot wear them. The civilization panel has no equipment controls.

The server applies the tier reduction during armor processing for accepted hits, including explosions, fire and falls. Ordinary armor bypass rules still apply to other special sources, except generic damage. Drowning, water contact, void and forced kills bypass drone armor. The durability values come from the matching vanilla chestplates. Each protected hit costs one durability per four incoming damage points, rounded down with a minimum of one. The breaking hit receives protection. Later hits use the unarmored chassis.

The item and its wear persist across reloads. Old drones start with an empty slot. Structure copies without the original UUID receive no equipment. Surviving equipment drops once after the drone's own explosion. Nearby blasts and environmental hazards can destroy dropped items.

Recipes, repairs, enchantment support, insulation, combat lasers and changes to the drone's external appearance remain separate work.

## Verification on 2026-12-19

- With JDK 25, `.\gradlew.bat clean build runGameTestServer prepareClientRun prepareServerRun --offline --no-build-cache --console=plain` passed one JUnit test and all 27 required dedicated GameTests. The 100-drone blast test recorded a peak whole tick of 32.69 ms over 50 blast ticks. The JAR contains all seven item definitions and excludes test classes.
- Five armor tests cover each tier against ordinary damage, fire, falls and explosions, rejected hits, breakage, player and cargo transfers, full inventory, invalid armor, owner and range checks, persistence, structure copies, water death and exact drops.
- Temporary helpers ran `runServer` and `runClient` twice on loopback. The Creative client placed a drone, opened its menu and shift-clicked diamond armor. Eight points of fall damage left 8.4 HP and 526 / 528 durability. After stopping both processes and reconnecting, the same UUID, armor, health and wear returned. Screenshots at 960 × 720 and GUI scale 3 verified the seven icons, corrected leather tint, equipment slot and status readout.
- Physical mouse and keyboard use, simultaneous human players and balance in a live world still need playtesting.
