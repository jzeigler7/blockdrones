# Blockdrones session handoff

Updated 2026-12-21 after [BLOCK-006](BLOCK-006.md). Read [README.md](../../README.md) and [AGENTS.md](../../AGENTS.md), check Git status and preserve local work. This implementation is local and unpublished. Include the new source, tests, item models and PNGs together if publishing is later approved. Leave the separate legacy repository untouched.

## Current state

- [Personal Guardian](PERSONAL_GUARDIAN.md) now has the [chassis](BLOCK-001.md), [power](BLOCK-002.md), [menus and collision follow-up](BLOCK-003.md), [death explosions](BLOCK-004.md), [armor mechanics](BLOCK-005.md) and [chassis, shells, icons and lights](BLOCK-006.md).
- Use the green **Client** configuration with JDK 25 and `Blockdrones.main`. Preserve the IntelliJ Gradle links. See [development setup](../technical/DEVELOPMENT.md).
- Use disposable Creative worlds and command-free tests. Find **Drone Placer**, coal and **Drone Armor**. Right-click the drone to transfer cargo, equip armor or switch power. **K** lists loaded owned drones and controls power. Switching off in midair causes falls. Death blasts can damage terrain. Keep individual movement instructions in automated tests.
- Preserve the owner-approved size, solid collision, knockback, readable IDs, menus and falling behavior. The eye and circuitry use a stable owner-derived color. LEDs show health, estimated hover time including usable cargo, and free slots. The fourth is dark until line-of-sight danger perception exists. Off and exhausted drones go dark.

## Verification and next decision

- After the visual revision, JDK 25 `.\gradlew.bat build runGameTestServer --offline --console=plain` passed four JUnit tests and all 28 dedicated GameTests. Inspected the revised chassis and all seven equipped appearances. The initial pass also verified Creative search and two-client synchronization across restart. See [verification and manual playtest](BLOCK-006.md#verification-on-2026-12-21). Helpers drove the clients. Physical input and balance still need owner playtesting.
- The [owner's visual follow-up](BLOCK-006.md#owner-feedback-and-visual-revision) uses 16×16 faces and item sprites to match vanilla pixel density. The lighting overlay uses 32×32 per face for fine wiring that crosses bare edges and disappears beneath armor. See the local comparison with vanilla blocks and items at `runs/visual/vanilla/review.html`.
- The latest armor icons have equal-width sides and taller posts. See `runs/visual/cubic/review.html` for the Creative comparison and drone menu. Two blast tests failed once during this sprite revision. All 28 GameTests passed twice afterward without changes. See [verification details](BLOCK-006.md#owner-feedback-and-visual-revision).
- Await owner review and approval of the next ticket. The orange combat laser and its equipment slot require separate approval. Other panel views, directives, rain, insulation, aquatic discharge and lightning overdrive remain separate. Preserve the [December 18 decisions](../design/2026-12-18_DESIGN_DECISIONS.md).
