# Agent instructions

## Project identity and authority
This is a new standalone Minecraft Java Edition mod about intelligent, resource-constrained drone civilizations. The project is named Blockdrones. Use mod ID `blockdrones` and root package `com.blockdrones`. The owner approved Minecraft 26.3, NeoForge 26.3.0.119 and Java 25. See [development setup](docs/technical/DEVELOPMENT.md) for the build and test commands. The original Blockdrones is a separate legacy prototype, not the baseline for this repository.

The project owner sets gameplay, scope and consequential architectural decisions. Work autonomously on routine engineering, research, implementation, builds, debugging, testing and documentation. Optimize for a low-interruption workflow: the owner may be focusing on other activities while an agent performs an approved task.

## Sources of truth
- For a new session, read [the current handoff](docs/planning/HANDOFF.md) after README.md. Confirm the current ticket and working tree before editing. A proposed next ticket still needs the owner's approval.
- Start with `README.md` for the document hierarchy. Read the applicable approved requirements before proposing or implementing a feature. The first playable milestone is Personal Guardian: `docs/planning/PERSONAL_GUARDIAN.md`, `docs/design/DRONE_ENTITY.md`, `docs/design/DRONE_GUI.md` and `docs/catalogs/DEFEND_PLAYER.md`.
- The approved domain model and glossary govern shared concepts; `docs/catalogs/DIRECTIVES.md` is a living top-down catalog. The guardian specifications supersede earlier preliminary mechanics and MINE-first planning. Do not implement future directives until authorized.
- The canonical laser and drone module specification is `docs/design/LASERS.md`; it supersedes separate laser-item and color assignments in older design records.
- Consult `docs/catalogs/INDEX.md` for prospective capabilities, `docs/technical/EXPECTATIONS.md` for engineering constraints, `docs/planning/ROADMAP.md` for sequencing, and [integrated benchmark strategy](docs/planning/INTEGRATED_BENCHMARKS.md) for milestone-wide Survival regression coverage.
- Consult `docs/planning/OPEN_QUESTIONS.md` before resolving unspecified requirements.
- Treat owner requirements as authoritative. A candidate, aspiration, or open question is not permission to implement it. If requirements conflict, report the conflict rather than silently resolving it.
- Update affected docs when an approved decision changes; keep decisions and rationale durable in the repository.

## Development rules
- Inspect real source, build files and installed dependencies before changing code. Verify APIs against the exact selected Minecraft/mod-loader versions using authoritative docs and local sources.
- Bootstrap from a supported official template or development kit. Do not invent dependency coordinates, mappings or APIs. Select the technology stack with owner approval.
- Keep changes focused, composable and incrementally testable. Prefer reuse of shared capabilities over duplicate directive logic. Avoid speculative abstractions and implementing unrequested catalog entries.
- Treat the server as authoritative for simulation and multiplayer state. Validate permissions, resource consumption, world interactions and persistence. Keep client rendering/UI responsibilities separate.
- Never grant drones hidden world knowledge merely because Minecraft APIs expose block/entity data. Respect line of sight and resource constraints.
- Bound expensive searches, navigation, planning, networking and chunk activity. Establish benchmarks early; use measurements rather than claiming scalability.
- Do not perform unsafe concurrent access to Minecraft world state.
- Prefer vanilla resources and mechanics wherever appropriate; custom items are acceptable when they represent new functionality.
- Do not access or alter the legacy Blockdrones repository unless specifically authorized. When consulted, treat it as read-only and assess code individually; see `docs/technical/LEGACY_REFERENCE.md`.

## Task lifecycle
1. Read relevant requirements and inspect the repository.
2. Form a bounded plan. Request approval for consequential architecture or gameplay decisions, dependency/framework changes, destructive operations or scope expansion. Make routine reversible decisions independently.
3. Implement the approved task and appropriate automated tests or reproducible test scenarios.
   - For gameplay fixes reproduce reported failures before editing when feasible. Keep regression cases that vary input angle, edges and corners, near and distant targets, rapid reuse, obstructions and interruptions where relevant. For squads exercise both single and mixed-capability groups. Assert actual participation, completion time bounds, item conservation including loose drops, unaffected neighboring blocks and return to the intended state.
   - Repeat representative scenarios on fresh copies in the real client. Include at least one adverse layout or interaction sequence. Compare actual results against expectations, investigate intermittent failures and record remaining coverage gaps. Keep reusable tests or harnesses in the repository and keep saves and runtime logs local.
4. Run relevant builds/tests; investigate failures and iterate within scope. Do not delete or weaken tests to hide failures.
5. Review the diff for regressions, resource conservation, performance and multiplayer correctness where applicable.
6. Deliver the premade owner playtest world/environment described below, open it against the actual build, and verify the intended scenarios work. A test checklist alone is not a deliverable.
7. Update documentation and report changes, decisions, commands actually run, results, unresolved issues, the exact playtest environment location and how to launch/reset it, and any necessary owner feedback. Do not claim unperformed validation.

## Ticket authoring and prepared playtest delivery
- Every newly written implementation ticket must include a recommended coding-agent model and reasoning effort, a brief task-specific rationale, and a fallback if unavailable. Recommend the least costly model that is reasonably capable of the scope; acknowledge picker/plan availability rather than guarantee a model. Existing approved tickets need not be retroactively rewritten.
- Every returned implementation ticket must include a ready-to-use, resettable, premade test world or equivalent test environment that demonstrates the update's features. For Minecraft gameplay, prepare a named disposable save with actual features, required items/resources, relevant owned drones, clearly labeled stations and command-free owner interaction. Provide a pristine copy or repeatable reset; launch and verify it before returning. Do not substitute a seed, instructions to build it from scratch, automated test reports or screenshots. For a non-gameplay task, provide an appropriate prepared runnable environment/fixture and explain the distinction.
- At substantial gameplay milestones or after roughly 3–5 substantial implementation tickets, schedule a separate integrated benchmark ticket following [the benchmark strategy](docs/planning/INTEGRATED_BENCHMARKS.md). Keep focused ticket labs and automated tests; once the first benchmark exists, smoke-test the relevant interactions in the latest applicable benchmark on subsequent tickets. Preserve the pristine save, reproducible setup, scenario coverage and measured baseline; track benchmark cadence in the handoff.
- Report the exact local artifact location/name, launch and reset instructions, and a short scenario checklist in the ticket handoff and final response. Preserve existing owner saves and avoid private data or bulky generated runtime artifacts in Git; keep reproducible setup code where useful. If genuinely blocked from producing or verifying an environment, report the blocker and explicitly mark the deliverable incomplete.

## Operational guardrails
Stay within the authorized workspace and tool permissions. Do not install system-wide software, access secrets, push remotely, or perform destructive operations without approval. Do not expose private data or use external runtime AI services without explicit approval. Preserve a recoverable Git history; follow the owner's commit policy. If a required network, tool or permission is unavailable, report the blocker rather than fabricating evidence.

## Session continuity
Keep standing engineering guidance here. At ticket boundaries or before changing chats, refresh [the handoff](docs/planning/HANDOFF.md) with the current scope, tested behavior, unresolved issues, and next decision. Keep it short and link to detailed specifications. Record owner playtest feedback in the applicable ticket or design document and distinguish confirmed behavior from brainstorming.

Suggest a fresh chat when a long thread reaches a natural stopping point. Give the owner a short starting prompt and surface the next approval needed. Future sessions should be able to resume from the workspace without relying on chat history.

Preserve the existing Git workspace and documentation. Do not initialize a nested repository. Keep local IntelliJ metadata out of commits and preserve the working Gradle module links and Java 25 SDK configuration. The Client run configuration uses `Blockdrones.main`.
