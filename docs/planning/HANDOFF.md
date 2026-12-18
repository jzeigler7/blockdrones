# Blockdrones session handoff

Updated 2026-12-18 after [BLOCK-003](BLOCK-003.md). Read [AGENTS.md](../../AGENTS.md) and [README.md](../../README.md) for project rules and the document hierarchy. Check Git status and the current files before resuming.

## Current state

- [BLOCK-000](../technical/DEVELOPMENT.md), the [BLOCK-001 chassis](BLOCK-001.md), [BLOCK-002 powered flight](BLOCK-002.md) and [BLOCK-003 menus](BLOCK-003.md) are implemented toward [Personal Guardian](PERSONAL_GUARDIAN.md). No further gameplay ticket is authorized yet.
- Use the green **Client** configuration in IntelliJ with JDK 25 and `Blockdrones.main`. This launch was verified after a clean build. Keep the Gradle module links. The original generic IDE module caused the missing JDK error.
- The first commit on `master` covers BLOCK-000 and BLOCK-001. BLOCK-002 and BLOCK-003 changes are uncommitted. No further commit or push was authorized.
- In Creative, search for **Drone Placer** and coal. Right-click the drone, shift-click coal into it, then turn it on. Remove the support block to test hover. Press **K** in gameplay for the civilization panel. See [BLOCK-003](BLOCK-003.md) for details.
- The owner wants command-free gameplay and manual tests. Keep individual movement instructions in automated tests. Only the nearby drone menu can transfer items. Both interfaces control power. See the [five-view panel design](../design/DRONE_GUI.md).
- The owner likes the menus. A [collision follow-up](BLOCK-003.md#owner-playtest-and-collision-follow-up) addresses snagging on specific sides of displaced drones. The server sends the precise resting position. The suite now includes JUnit and 15 dedicated GameTests.
- Preserve the owner-approved size, solid player collision, knockback, readable IDs, general aesthetic and falling behavior.

## Next decisions

- [Proposed BLOCK-004](BLOCK-004.md) covers fiery death explosions. Owner approval is pending for scope, terrain and fire effects, inventory accounting and chain reactions. No explosion code yet.
- The panel currently lists loaded owned drones only. Other views, unloaded drone reporting, equipment and directives are future work.
- [Visual feedback ideas](../design/DRONE_ENTITY.md#visual-feedback-candidates-from-the-block-001-playtest) are candidates. Keep the current appearance until a design is selected.

Run `.\gradlew.bat build runGameTestServer` with JDK 25. Check the JUnit report and `runs/gameTestServer/results.xml`. The dedicated tests do not validate rendering. Keep the legacy repository untouched unless specifically authorized.
