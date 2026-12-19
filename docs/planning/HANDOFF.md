# Blockdrones session handoff

Updated 2026-12-19 after [BLOCK-004](BLOCK-004.md). Read [AGENTS.md](../../AGENTS.md) and [README.md](../../README.md) for project rules and the document hierarchy. Check Git status and the current files before resuming.

## Current state

- The [chassis](BLOCK-001.md), [power](BLOCK-002.md), [menus](BLOCK-003.md) and [death explosions](BLOCK-004.md) are implemented toward [Personal Guardian](PERSONAL_GUARDIAN.md). The owner approved drone armor and its dedicated equipment slot next.
- Use the green **Client** configuration in IntelliJ with JDK 25 and `Blockdrones.main`. This launch was verified after a clean build. Keep the Gradle module links. The original generic IDE module caused the missing JDK error.
- Published BLOCK-002 and BLOCK-003 to `origin/master` at `8173442`, preserving the [December 18 decisions](../design/2026-12-18_DESIGN_DECISIONS.md). The owner authorized publishing the revised BLOCK-004 checkpoint.
- In Creative, search for **Drone Placer** and coal. Right-click the drone, shift-click coal into it, then turn it on. Remove the support block to test hover. Press **K** in gameplay for the civilization panel. See [BLOCK-003](BLOCK-003.md) for details.
- The owner wants command-free gameplay and manual tests. Keep individual movement instructions in automated tests. Only the nearby drone menu can transfer items. Both interfaces control power. See the [five-view panel design](../design/DRONE_GUI.md).
- The owner likes the menus. A [collision follow-up](BLOCK-003.md#owner-playtest-and-collision-follow-up) addresses snagging on specific sides of displaced drones. The server sends the precise resting position.
- Death blasts can damage terrain under mob griefing. They deal half an ordinary creeper's damage, rising to full with TNT and gunpowder. Delayed blasts survive a normal save and restart. See [verification and the 100-drone measurement](BLOCK-004.md#verification).
- Preserve the owner-approved size, solid player collision, knockback, readable IDs, general aesthetic and falling behavior.

## Next decisions

- Gather [blast playtest feedback](BLOCK-004.md#command-free-playtest). Future rain, aquatic discharge, insulation and overdrive work requires separate scope.
- The panel currently lists loaded owned drones only. Other views, unloaded drone reporting, equipment and directives are future work.
- [Visual feedback ideas](../design/DRONE_ENTITY.md#visual-feedback-candidates-from-the-block-001-playtest) are candidates. Keep the current appearance until a design is selected.

Run `.\gradlew.bat build runGameTestServer` with JDK 25. Check the JUnit report and `runs/gameTestServer/results.xml`. The dedicated tests do not validate rendering. Keep the legacy repository untouched unless specifically authorized.
