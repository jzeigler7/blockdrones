# Integrated benchmark strategy

Owner direction adopted 2026-12-24. Blockdrones develops roughly in the order a player encounters its capabilities. Alongside focused implementation tickets, periodically create a representative, resettable Minecraft Survival world that exercises the *combined* implemented mod in an ordinary playthrough. The benchmark is both an integration/regression fixture and a gameplay evaluation, not a new game mechanic or a replacement for focused tests.

## Cadence and gates

| Event | Expected validation |
| --- | --- |
| Every implementation ticket | Automated unit/GameTests as applicable, the ticket's own verified premade feature lab, and a focused regression smoke pass in the latest applicable integrated benchmark once one exists. |
| Every 3–5 substantial implementation tickets, or at completion of a major gameplay milestone (whichever comes first) | Schedule a separate benchmark ticket/revision; generate or extend a representative integrated world and run a full playthrough and coverage audit. |
| Major cross-cutting changes (navigation, shared actuators, inventory, persistence, networking, etc.) | Run the relevant integrated scenarios even if the next benchmark milestone is not due. |
| Before a public release | Run the latest comprehensive Survival benchmark, dedicated tests, multiplayer verification and a measured performance/stress pass; explicitly disclose gaps. |

The cadence is a planning rule of thumb, not a calendar deadline or an instruction to regenerate a whole world after every bug fix. Record substantial tickets since the last benchmark in the handoff. Reuse the previous benchmark for regression testing; preserve its baseline and update or replace its generator deliberately at the next benchmark. If a schema or gameplay change invalidates a fixture, rebuild a compatible revision and record why, without overwriting the previous baseline. Benchmark tickets do not authorize unrelated mechanics, scope expansion or automatic public releases.

The first gate is the completed [BLOCK-010 Personal Guardian](BLOCK-010.md) scope, including its verified solo guardian and small coordinated guard group. [BLOCK-011 — Benchmark I: Personal Guardian Homestead](BLOCK-011.md) is the proposed dedicated integration ticket immediately afterward, before starting another major gameplay subsystem. Keep BLOCK-010's individual Guardian Lab. If required BLOCK-010 behavior is incomplete or acceptance is blocked, resolve/report that prerequisite rather than presenting incomplete capability as a verified benchmark.

## What a benchmark contains

- A real generated Minecraft world with a plausible Survival progression state, natural terrain, believable useful buildings and equipment, limited actual resources, and appropriately sized groups of real drones. It should feel like a saved playthrough, not a feature-lab collage. Controlled or destructive fixtures can live in a separated testing area.
- A stable scenario ID/revision, supported Minecraft/NeoForge/mod build and commit, world seed and generation parameters, reproducible generator/setup scripts, fixture manifest (including owner identity, initial drone roles/equipment and supplies), and a pristine resettable template. Keep setup deterministic where practicable. Use supported fixture APIs, preserve owner saves, keep generated saves/runtime logs/private data local, and version reusable setup code and checklists in the repository.
- A short in-world orientation with meaningful destinations, ordinary Survival controls, stocked chests, real resource accounting and a guided route that exercises the current feature set. Owner play must not require cheat commands. Developer-only seed/setup, repeatable adversarial fixtures and diagnostic scripts are allowed outside the ordinary playthrough and must be labeled.
- A feature coverage matrix derived from the actual current implementation, approved specifications, controls, handoff and prior test labs, not the aspirational catalog. Every implemented gameplay function should have an observable scenario or an explicit reason it is covered only in a focused/manual/automated test. Distinguish not-yet-implemented, failed, deferred, and verified.
- A roughly 30–45 minute owner-facing integrated Survival route (initial target, tune with feedback), plus optional focused edge-case and performance stations. Mix systems in representative workflows instead of exercising only one behavior per station. Test at least one save/reload and recovery/disruption path.
- Exact installation, launch, reset and optional multiplayer/stress instructions, with the actual save opened and verified against the intended build. A seed, screenshot, generator alone or a checklist is not a prepared owner playtest.

## How to evaluate

Run both a repeatable checklist and a less scripted period of ordinary Survival gameplay. Evaluate:

1. **Correctness:** real actions complete; no stuck/duplicated drones or resources, illegal targeting, phasing, stale jobs, lost ownership, or save/load corruption. Assert concrete outcomes where practical, including item conservation, protection, safe cancellations and role transitions.
2. **Cross-system interaction:** a player can mix guard, squad, static defense and productive jobs, move through real spaces, and return without one mechanic invalidating another.
3. **Gameplay:** usefulness, setup friction, controls, responsiveness, resource pressure, intuitiveness, unexpected interactions and opportunities. Record player feedback separately from scripted pass/fail; design or balance changes require approval.
4. **Performance:** record repeatable tick timing (e.g., MSPT/TPS with conditions, hardware/settings and sample duration), client FPS if measurable, number of loaded/active drones and scenario conditions. Compare the same fixture and workload across revisions. Keep load/stress results separate from representative Survival performance; never claim scale that was not measured.
5. **Multiplayer and persistence:** use a repeatable save/reload check, test owner isolation with two actual clients when available, record any unverified cases and retain focused automated coverage.

Record build/commit, world revision, actual commands, fixture and test outcomes, measured baselines, bugs found, regressions, owner feedback, and known limits in the benchmark's handoff/report. Distinguish simulated input, server-side fixtures, actual client input and human owner playtest. Fix regressions within separately approved scope, or file a follow-up; no weakening prior tests to make a benchmark pass. If a required scenario or prepared save cannot be delivered, mark it incomplete and explain the blocker. Success is not inferred from the mod loading.

## Proposed benchmark sequence

These are gameplay checkpoints, not commitments to implement all future mechanics or a fixed ordering of future tickets.

| Benchmark | Representative world | Milestone coverage |
| --- | --- | --- |
| I — Personal Guardian | Mid-progression Survival homestead | Individual drones, handling/equipment, manual squads, navigation, harvesting/construction actions, turrets and autonomous mobile protection. |
| II — Automated Homestead | Working player-operated production base | Basic facilities, autonomous resource production, storage and logistics. |
| III — Drone Settlement | Interdependent settlement | Manufacturing, distributed facilities, command/administration and internal economic flows. |
| IV — Drone Warfare | Contested landscape and opposing bases | Military formations, opposing drone forces, defenses and offense. |
| V — Drone Civilization | Multiple independent settlements | Large-scale economies, expansion, strategic interactions and emergent conflict. |

Reassess the scope and placement of each later benchmark when its prerequisite features are actually implemented. Additional checkpoints may be inserted for major player-control, multiplayer or simulation milestones. Always maintain a path from small, reproducible focused tests to representative integrated gameplay.
