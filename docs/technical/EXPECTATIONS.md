# Technical expectations

## Owner intent and aspirations
Dedicated multiplayer server is the primary deployment; thousands of drones per world is an aspirational target. Drones must not naturally despawn. Persistent objectives/directives, inventories, equipment, health/fuel, knowledge and hierarchy survive server restarts. Civilizations should keep operating independently of nearby players; the owner anticipates loaded chunks, but the implementation is open. Other-mod compatibility and extensive configurability are low priorities (worldgen autonomous-faction settings are explicitly desired).

## Architecture constraints and proposals
- Server-authoritative simulation, secure command/inventory interactions and persistence are required for multiplayer.
- Use common drone capabilities for all roles. Separate directive orchestration, local action execution, equipment/state, perception and navigation; exact classes and algorithms are open.
- Treat navigation as a foundational engineering initiative. Test 3D routes, buildings, tight corners, collisions, water, dynamic obstacles, stuck recovery and long-distance travel. A one-block cube requires careful collision/clearance handling. Do not assume legacy modified A* or vanilla navigation solves this.
- Distinguish actual observations, remembered information, shared information and inferred data. Strict line of sight; avoid hidden information via arbitrary world scans.
- Bound per-tick work. Candidates: staggered/event-driven perception and planning, spatial indexes, batched searches, cache invalidation and lower-frequency faction planning. Measure effects rather than committing to exact tick frequencies.
- Investigate managed chunk tickets, simulation budgets and possibly lower-detail distant simulation; no unlimited force loading. Chunk unload is not despawn. Any abstraction must preserve approved gameplay invariants.
- Store stable identities and references; validate save/load across restarts, missing leaders, interrupted tasks and partial construction. Migration/versioning strategy TBD.

## Observability
Drone UI should expose current directive, current action and faction hierarchy alongside inventory. Candidate diagnostics: actual transition reasons, stuck status, failed actions, route nodes, perception rays, fuel and performance counters. Explanations must reflect actual engine decisions. Developer-only diagnostics and player permissions TBD.

## AI strategy
Routine actions and jobs should use conventional algorithms rather than expensive learned policies. Advanced AI and machine learning are interesting for swarm combat and faction-level strategic/economic planning. Use conventional baselines first. Candidate long-term experiment: separate simulation/training harness, repeated rounds and self-play, trained policies issuing bounded high-level directives to the same validated action system used by player factions. No commitment to runtime external services, specific ML algorithm or training infrastructure. AI-assisted offline schematic generation is a candidate.

## Validation and performance
Proposed escalating populations: 1, 10, 50, 100, 250, 500, 1,000, 2,500 and 5,000. These are test milestones, not guaranteed capacities. Establish hardware, loaded chunks, active density, world seed/scenario, tick-time distribution, memory, path latency and throughput. Minecraft's normal 20 TPS target allows 50 ms total server work per tick; the drone share must be measured.

Prefer automated tests, supported game-test tooling, dedicated-server smoke tests, reproducible test worlds, profiling and manual gameplay checks where automation is impractical. Every returned implementation ticket must also deliver a prepared, resettable owner-accessible test world/environment and verified launch/reset instructions per [AGENTS.md](../../AGENTS.md), not only automated results or screenshots. Explicitly validate persistence, no duplication/loss of resources, ownership inheritance, interruption/resumption and obstacle/LOS constraints. Never claim a game feature works merely because compilation succeeds.
