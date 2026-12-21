# Blockdrones session handoff

Updated 2026-12-21 with the owner's selected next ticket, [BLOCK-006](BLOCK-006.md). Prior implementation notes below date from the BLOCK-005 playtest. Read [AGENTS.md](../../AGENTS.md) and [README.md](../../README.md) for project rules and the document hierarchy. Check Git status and the current files before resuming.

## Current state

- The [chassis](BLOCK-001.md), [power](BLOCK-002.md), [menus](BLOCK-003.md), [death explosions](BLOCK-004.md) and [armor](BLOCK-005.md) are implemented toward [Personal Guardian](PERSONAL_GUARDIAN.md).
- Use the green **Client** configuration in IntelliJ with JDK 25 and `Blockdrones.main`. This launch was verified after a clean build. Keep the Gradle module links. The original generic IDE module caused the missing JDK error.
- Published the revised BLOCK-004 to `origin/master` at `e4f6e7c` via the GitHub app. Local Git HTTPS push authentication previously failed. A preliminary armor commit `e24a033` is now published, but a 2026-12-21 remote check found `DroneArmor.java`, `DroneArmorTests.java` and `BLOCK-005.md` missing despite references. Check the local workspace and reconcile these prerequisites before starting BLOCK-006; preserve uncommitted work. Preserve the [December 18 decisions](../design/2026-12-18_DESIGN_DECISIONS.md).
- In Creative, search for **Drone Placer** and coal. Right-click the drone, shift-click coal into it, then turn it on. Remove the support block to test hover. Press **K** in gameplay for the civilization panel. See [BLOCK-003](BLOCK-003.md) for details.
- The owner wants command-free gameplay and manual tests. Keep individual movement instructions in automated tests. Only the nearby drone menu can transfer items. Both interfaces control power. See the [five-view panel design](../design/DRONE_GUI.md).
- The owner likes the menus. A [collision follow-up](BLOCK-003.md#owner-playtest-and-collision-follow-up) addresses snagging on specific sides of displaced drones. The server sends the precise resting position.
- Death blasts can damage terrain under mob griefing. They deal half an ordinary creeper's damage, rising to full with TNT and gunpowder. Delayed blasts survive a normal save and restart. See [verification and the 100-drone measurement](BLOCK-004.md#verification).
- Search Creative for **Drone Armor**. Shift-click a piece from your inventory to equip it. The seven tiers protect against hits, fire, falls and explosions. Water still kills. [BLOCK-005](BLOCK-005.md) covers durability, damage and verification.
- Preserve the owner-approved size, solid player collision, knockback, readable IDs, general aesthetic and falling behavior.

## Next decisions

- **Next selected ticket: [BLOCK-006](BLOCK-006.md), complete drone/armor visual implementation**. Reconcile preliminary armor files, then produce and integrate the existing approved visuals and item sprites and verify the seven-tier equipment mechanics. The orange combat laser and its equipment slot follow separate approval; future rain, aquatic discharge, insulation and overdrive mechanics remain separate scope.
- The panel currently lists loaded owned drones only. Other views, unloaded drone reporting, weapon equipment and directives are future work.
- The owner approved the [drone armor item sprite concept sheet](../design/art/DRONE_ARMOR_ITEM_SPRITES.png) on 2026-12-19; use it as the design reference for future inventory textures. The individual in-game PNGs are not yet authored or installed.
- The owner selected the future [four-LED/faction-colored chassis and armor visual direction](../design/2026-12-18_DESIGN_DECISIONS.md#8-drone-visual-language) and [risky, permanent fuel-independent lightning overdrive](../design/2026-12-18_DESIGN_DECISIONS.md#5-lightning-induced-overdrive) on 2026-12-19. Implement the approved chassis/armor appearance under BLOCK-006; acquisition probabilities, unsupported status readings and future overdrive animation remain separate or provisional.

Run `.\gradlew.bat build runGameTestServer` with JDK 25. Check the JUnit report and `runs/gameTestServer/results.xml`. The dedicated tests do not validate rendering. Keep the legacy repository untouched unless specifically authorized.
