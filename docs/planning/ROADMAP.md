# Development roadmap

Design broadly, specify locally, implement incrementally, validate continuously. The owner wants a low-interruption second-monitor workflow; agents should handle ordinary technical overhead independently.

## Current milestone: Personal Guardian

BLOCK-000 established the development environment. [BLOCK-001](BLOCK-001.md) added the universal entity. [BLOCK-002](BLOCK-002.md) added real fuel, powered hover and bounded test flights. [BLOCK-003](BLOCK-003.md) replaced chat commands with Creative placement, a drone menu and the first civilization panel. [BLOCK-004](BLOCK-004.md) added inventory-scaled death explosions. [BLOCK-005](BLOCK-005.md) added seven drone armor tiers and a dedicated equipment slot. [BLOCK-006](BLOCK-006.md) adds the exposed chassis, seven shell appearances, matching inventory sprites and powered status lights. [BLOCK-007](BLOCK-007.md) adds the integrated emitter, 21 specialized modules, green harvesting and five orange modes with Creative test controls. Owner follow-up added [TURRET](../catalogs/TURRET.md) as the first autonomous directive. Its canonical requirements are in [LASERS.md](../design/LASERS.md). Additional directives, other laser functions and later systems require separate tickets.

[BLOCK-008](BLOCK-008.md) adds owner-controlled FOLLOW squads and a resettable formation playtest. Autonomous player defense remains separate.

[BLOCK-009](BLOCK-009.md) implements contextual squad dispatch, short-code tactical action items, reusable laser actions and defensive shell. The latest handoff records its reliability audit; owner playtesting remains open. More complex inventory-enabled maneuvers are staged candidates.

**Proposed next ticket (awaiting owner approval):** [BLOCK-010 — Personal Guardian: autonomous DEFEND_PLAYER](BLOCK-010.md). Complete autonomous mobile owner protection and a small coordinated guard group using existing flight, targeting and laser capabilities before another major subsystem. This ticket is a draft, not implementation authorization.

**Following verified BLOCK-010 (proposed):** [BLOCK-011 — Benchmark I: Personal Guardian Homestead](BLOCK-011.md). Generate and verify the first integrated, resettable Survival benchmark across all implemented gameplay through the Personal Guardian milestone before opening another major subsystem. Keep the focused Guardian Lab. Follow the recurring [integrated benchmark strategy](INTEGRATED_BENCHMARKS.md) (roughly every 3–5 substantial tickets or major gameplay milestone, with relevant regression passes in the latest benchmark between checkpoints). This is a separate draft ticket; no benchmark generation or new gameplay is yet authorized.

1. Research and recommend a technology stack; obtain owner approval.
2. Bootstrap from an official template or development kit, verify reproducible build and mod loading, and establish tests and development run commands. Preserve documentation and existing Git history. Do not implement gameplay during bootstrap.
3. Execute [Personal Guardian](PERSONAL_GUARDIAN.md) in small reviewable stages: shared entity mechanics, inventory and equipment, GUI, IDLE and DEFEND_PLAYER, navigation and combat refinements, coordinated multi-defender behavior, then item-enabled tactics and validation.

No exhaustive catalog completion is necessary. Derive only the actions required for each approved directive, and keep shared mechanics consistent. Numerical tuning is for playtesting. Benchmark I validates the combined implemented milestone; future benchmark coverage follows actual approved implementation rather than the aspirational catalog.

## Approved future player control designs (separate tickets required)

Owner decisions, 2026-12-23–24: [shared formation system](../design/FORMATIONS.md), [CHARIOT](../catalogs/CHARIOT.md) and [REMOTE_CONTROL](../design/REMOTE_CONTROL.md) are approved design targets, not an expansion of BLOCK-009. The formation design now includes a saved player-specific `currentFormation` (HSQR default) and seventeen selectable persistent formation action codes alongside existing tactical actions. Stage implementation separately: physical drone support/contact and riding, docking/controlled lift and multi-drone chariots; shared preset/spacing/orientation and obstacle transitions; direct drone embodiment with body vulnerability, cross-dimensional session management and remote squads. Scheduling depends on owner approval and playtesting. Review actual implementation prerequisites and scale before assigning tickets; do not infer an immediate change to the Personal Guardian milestone.

## Future candidate slices (not a fixed order)

| Slice | Demonstration |
|---|---|
| Resource loop | Mine, harvest, collect and store real resources; targeted legacy mining review only with approval. |
| Construction | Place blocks, build schematics physically and coordinate workers. |
| Manufacturing | Craft/equip drones, inherit ownership and sustain fuel/equipment. |
| Cooperative operations | Delegated directives, facility assignments and commander coordination. |
| Economy | Distributed facilities, physical production, storage and logistics. |
| Military | Drone-vs-drone combat, formations, facility defense and capture. |
| Territory | Beacons, map, facility upgrades and contested regions. |
| Autonomous factions | Worldgen options, economic planning and competition. |
| Scale/research | Progressive profiling, large persistent populations, optional learned strategic policies and spectator experiments. |

Future slice ordering depends on playtesting and owner decisions. Persistence, multiplayer correctness, diagnostic visibility, resource accounting, bounded computational work and real verification are cross-cutting from the beginning. Keep every completed slice testable in isolation.
