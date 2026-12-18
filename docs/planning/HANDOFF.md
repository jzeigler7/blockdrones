# Blockdrones session handoff

Updated 2026-12-18 for the first local checkpoint. Read [AGENTS.md](../../AGENTS.md) and [README.md](../../README.md) for project rules and the document hierarchy. Check Git status and the current files before resuming.

## Current state

- [BLOCK-000](../technical/DEVELOPMENT.md) and the [BLOCK-001 unpowered chassis](BLOCK-001.md) are implemented. The next milestone is still [Personal Guardian](PERSONAL_GUARDIAN.md). No further gameplay ticket is authorized yet.
- Use the green **Client** configuration in IntelliJ with JDK 25 and `Blockdrones.main`. This launch was verified after a clean build. Keep the Gradle module links. The original generic IDE module caused the missing JDK error.
- The first local commit on `master` covers BLOCK-000, BLOCK-001 and the adjacent placement fix. IntelliJ metadata, runtime worlds and build outputs remain local. The owner authorized this checkpoint only. No push was requested.
- In Creative with commands enabled, aim at a block face and use `/blockdrones spawn`. One client connected to a local dedicated server. Identity, ownership, damaged health and the ID sequence survived a restart.
- The owner likes the size, solid player collision, knockback, readable IDs, general aesthetic and falling behavior. Preserve these during flight work. Adjacent placement was corrected after this playtest. The remaining manual check is to place drones on neighboring ground blocks in a newly launched client.

## Next decisions

- Proposed BLOCK-002 is powered flight and fuel. Agree on the first testable scope before implementation, including how real fuel is supplied. No free flight. Equipment, directives and combat are later work.
- The owner reaffirmed that death must produce an explosion. It is pending a focused ticket. See [open questions](OPEN_QUESTIONS.md) for blast, terrain, inventory and chain reaction decisions.
- [Visual feedback ideas](../design/DRONE_ENTITY.md#visual-feedback-candidates-from-the-block-001-playtest) are candidates. Keep the current appearance until a design is selected.

Run `.\gradlew.bat build runGameTestServer` with JDK 25. Check the JUnit report and `runs/gameTestServer/results.xml`. The dedicated tests do not validate rendering. Keep the legacy repository untouched unless specifically authorized.
