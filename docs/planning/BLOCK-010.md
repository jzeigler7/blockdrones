# BLOCK-010 — Personal Guardian: autonomous DEFEND_PLAYER

**Proposed implementation ticket — December 24, 2026. Awaiting owner approval.** Drafting this ticket does not authorize implementation, balance changes or publication of code.

## Why now

Complete the core Personal Guardian gameplay loop before opening another major feature branch. The player already has a capable manual squad: FOLLOW, contextual KILL, TURRET, orange firing controls, equipment and navigation. A player should be able to equip their first drone, select DEFEND_PLAYER, then go about normal Survival gameplay while the drone independently follows, recognizes immediate threats, protects the player and returns to escorting them. This is continuous protection, not a new manual attack command, a mobile TURRET or an automatic SHEL trigger.

This is the first autonomous *mobile* protection slice; it is a prerequisite for future escorts, mobile military units and other directives that must react to changing conditions while preserving their objective. Keep scope small enough to verify in a realistic Survival environment.

## Recommended coding agent

**GPT-6.2 Sol / high reasoning**, if available. It should be adequate for a bounded refactor and integration of the existing navigation, targeting, emitter and persistence paths. Use **GPT-6.3 Astra / high reasoning** (or an equivalent capable coding model available in the picker) if shared state/movement interactions or multiplayer regressions prove unusually complex. Avoid spending a stronger model's allowance on routine fixture setup. Model availability and compute budget are not guaranteed.

## Baseline and authority

- Read [AGENTS](../../AGENTS.md), [README](../../README.md), [handoff](HANDOFF.md), [Personal Guardian](PERSONAL_GUARDIAN.md), [DEFEND_PLAYER](../catalogs/DEFEND_PLAYER.md), [drone entity](../design/DRONE_ENTITY.md), [GUI](../design/DRONE_GUI.md), [lasers](../design/LASERS.md), [TURRET](../catalogs/TURRET.md), [FOLLOW](BLOCK-008.md), [BLOCK-009](BLOCK-009.md) and [open questions](OPEN_QUESTIONS.md).
- At drafting, remote master was at `05fe479`. The handoff records 112 required GameTests passing at three random origins, two 336-trial arena runs, a 240-trial wall regression and eight JVM tests. Inspect the actual current checkout, recent changes and working tree before implementation; reproduce a relevant baseline. Do not overwrite owner changes. No legacy-repository access.
- The canonical LASERS.md and existing BLOCK-007 balance supersede the older DEFEND_PLAYER document's provisional 12 HP/two-hit Standard example. Use the existing 24 HP raw Standard budget, 0.5 s aim, 5 s shared orange cooldown, real range/spread/recoil/wear; armor, misses and actual impact determine outcome. No balancing changes in this ticket.
- Inspect `DroneEntity`, `DroneMenu` and client screens, `DroneRoster`, `FollowSquads`, `FollowFlight`, `FollowPassage`, `SquadOrder`, `Turret`, `DirectiveEquipment`, `LaserEmitter`, `LaserCombat`, `LaserRay`, `EscapeFlight`, and tests. Reuse their relevant bounded mechanics and extract only small shared helpers as needed. Do not introduce a second emitter, copy movement engines or treat the current class names as architectural requirements.

## Milestone A — Single guardian (required)

### Assignment and lifecycle

- Add DEFEND_PLAYER to the owner-only directive selector in the ordinary nearby drone menu. Protectee is the drone's actual owner initially; no arbitrary protectee or remote assignment. Display DEFEND_PLAYER while active (including following, aiming, returning and retreating). Existing compact GUI stays intact; provide concise failure/blocked feedback outside the main inventory layout where practical. No chat command or extra control binding.
- Assignment requires a live powered drone and real usable Combat Module (use the existing equipment check and real spare replacement when applicable). Armor is optional. Reject invalid/unauthorized requests without disturbing another working assignment. Successful assignment atomically replaces the old directive, leaves FOLLOW and its HUD membership if applicable, releases any tripod/cart, reservations and stale orders, and cancels incompatible actions correctly. IDLE cancels the guardian immediately. Preserve existing FOLLOW recruitment/dismissal, action bar and squad behavior; guardians are independent of the manual squad and do not count toward its 100-member cap. Use IDLE before recruiting a guardian into FOLLOW. No implicit conversion on Caps Lock.
- Persist directive, owner identity and necessary settings via existing saves; no irreversible migration or duplicate actions. Recheck perception, route and permission after load, reconnect or target invalidation. Never fire a stale unverified shot. Preserve already-paid emitter state and cooldown according to existing shared mechanics.
- Proposed lifecycle default for this slice: when owner is dead, unavailable, in another dimension or unreachable, clear current hostile intent, stop pursuit and wait safely in loaded space with bounded retries; resume if the same live owner is again locally observable. No teleport, other-dimension tracking, forced chunk loads, automatic wake or new power policy. Manual shutdown or exhaustion cancels active protection and ordinary gravity/fall rules apply; restart through the menu. If other established directives imply a different lifecycle, flag the conflict and document the proposed choice before implementation.
- Loss of combat equipment: try an eligible real carried replacement using shared rules; otherwise cease firing and visibly report degraded escort, do not grant free attacks. No continual failed swaps or automatic material generation.

### Follow, perceive, engage, return

- Without a perceived threat, fly naturally near the owner, approximately 3 blocks horizontally and 1 block above the reference player position in open space, without impeding the player. Adapt offset to actual collision clearance and movement. Follow walking/sprinting, accessible entrances, blind turns and stairs using the existing resource-paid navigation work; no phasing, teleport or forced terrain editing. Don't enter water to pursue the player or a target. Stop safely when an opening isn't traversable; resume on a valid route.
- Detect vanilla hostile mobs only via bounded visual perception from the drone in currently loaded space; no privileged global target lookup, through-wall acquisition, or knowledge of unseen movements. Owner-targeting/attacking hostile mobs have priority over idle hostiles within the player-centered engagement envelope. No passive/neutral mobs, foreign drones or players in this first slice, even when existing TURRET supports them. Reassess when the target no longer qualifies.
- Proposed tunable starting values, subject to field tests: the existing 32-block maximum visual/beam range, 12-block threat radius around the owner, 16-block maximum guardian separation for pursuit, and an 8-second bounded loss-of-sight/search window consistent with FOLLOW where applicable. A closer actively attacking mob should win over a merely nearby mob; favor an actual owner attacker over a nearer idle enemy. If the selected target cannot be engaged legally/safely, choose another visible eligible threat or return rather than get stuck. Keep perception and target reevaluation staggered and measured; do not scan every mob every tick.
- For the first slice use **Standard** as the autonomous orange attack. Aim, move to clear angles, respect distance and armor, actual shot/terrain effects, recoil and real module wear, and use the common shared cooldown. No extra shots or automatic multi-mode escalation just because TURRET has them. No manual V requirement; defense must work in Survival. Never aim at or deliberately shoot through owner, friendly entities or non-targets. Check clear path and reasonable terrain-impact/blast margin before commitment and again before emission; if unsafe, reposition, wait or cancel without wear for un-emitted shots. Preserve actual friendly-fire and explosion mechanics; do not add invulnerability.
- Demonstrate a melee encounter (avoid reach when feasible), a skeleton encounter (move, do not remain a stationary easy target), creeper near/far (avoid unsafe explosion risk), and changing threat priorities. More elaborate projectile prediction, automatic WALL construction or item-enabled maneuvers are explicitly deferred. Do not claim guaranteed interception or no damage to owner.
- Once threat is defeated, lost/unsafe beyond the retry budget, outside pursuit boundary, or no longer relevant, return to the owner and resume guarding. New legitimate threats can be selected without another player command. Never turn a continuous guardian into a one-shot KILL order or let it wander after prey indefinitely.

### Self-preservation

- Default proposed policy: retreat when below the existing critical-health band (25% / 2.5 HP on current chassis). Seek an observed, collision-safe position away from owner and nearby friendly drones; use existing bounded escape movement where compatible, without automatically mining or sealing tunnels in this first slice. Do not rejoin closely while still critically damaged. Keep real fuel, water danger, armor, recoil and lethal death-blast rules.
- If core behavior is stable, expose a per-guardian saved alternate policy to press on when critically damaged, using existing compact directive settings patterns. It must not authorize deliberate friendly harm or lethal unsupported attacks. Policy wording and thresholds are provisional, not final balance. If alternate policy is not completed, report it explicitly deferred rather than pretend to support it.

## Milestone B — Small coordinated guard group (required after A is stable)

- Verify 2–4 separately assigned DEFEND_PLAYER drones protecting the same owner. Use a lightweight per-owner coordination update inspired by current formation/reservation machinery. Give stable, terrain-aware escort offsets, avoid overlap/blocked owner movement, and distribute visible targets by immediate threat and each guardian's eligibility/readiness. Avoid multiple unnecessary shots at a low-health target when a different urgent visible enemy is unassigned, but permit valid follow-up or concentration where justified.
- Each drone needs its own legal sight, path, fuel, equipped gear and shot permission to engage. Shared allocation is not omniscience; no enemy hidden from all guardians may be acquired and no member shoots through obstruction using a teammate's knowledge. Keep membership lifecycle, cancellations and reassignment after death, retreat or gear break clean; no collision with normal FOLLOW/SHEL/tactical dispatch state.
- This ticket does not establish a new squad type/formation controller API for all military units, nor guarantee 100 active guardians or large-scale faction performance. Verify several guardians alongside an ordinary FOLLOW group; report scan/query counts or tick timing for 1, 4 and a bounded larger test with actual observed measurements and limitations.
- Solo protection is the prerequisite. If coordination cannot be made stable without consequential architecture changes, return the verified solo increment and mark B incomplete with the blocker; obtain approval before expanding scope.

## Acceptance and regression plan

Preserve all prior tests, test deadlines, existing laser balance and arena-isolation improvements. Add reusable GameTests with footprints covering loaded actors, routes, rays and blast margins; verify entities are actually tracked, assert before cleanup, remove elevated debris and isolate timed blast workloads as documented. Tests must demonstrate outcomes rather than just state labels.

| Scenario | Required observable result |
| --- | --- |
| Assignment and role switch | Owner-only menu, real prerequisites, IDLE cancellation, compatible TURRET/FOLLOW transition, no stale seats/orders/membership; unaffected manual squad. |
| Escort navigation | Follow walk/sprint and return to preferred local offset; accessible doorway, stairs, turning route, blocked passage and water-adjacent case without illegal movement or endlessly repeated route attempts. |
| Autonomous combat | Real Survival protection against visible zombie, skeleton and creeper; correct priority for owner attacker over closer idle enemy; successive encounters, return to escort; actual aim, cooldown, HP and module payment. |
| Sight and friendly safety | Hidden hostile or occluded target not illegally acquired/fired upon; owner or friendly moving across aim during charge suppresses unsafe shot; no unauthorized neutral/player/foreign drone target; valid shot resumes after obstruction. |
| Disruption | Owner crosses pursuit boundary, target dies/despawns, module runs out with/without spare, critically damaged guardian retreats, power/fuel loss follows existing rules; no stale post-cancel shot or item duplication. |
| Persistence and multiplayer | Save/load while following and during an aim or return; recheck pending actions; disconnect/death/dimension change; second owner cannot command or redirect guardian; no cross-owner target sharing. |
| Coordination | 2–4 guardians spread and engage distinct eligible urgent threats; reassignment on removal/death/retreat, no unnecessary repeated shots after kill, escort regroup, ordinary FOLLOW squad coexists. |

- Include repeat runs at varied arena placement, near/far target geometry, corner/chunk seams and a crowded or obstructed approach. Run full JDK 25 build, JVM tests and dedicated GameTests; use `tools/action-lab/Test-Arenas.ps1` or the repeat runner where relevant. Investigate failures; don't weaken existing assertions or remove missed trials.
- Run actual integrated client tests in Survival including at least one adverse layout; distinguish physical input, simulated input and server-side fixture results. Conduct a two-client owner-isolation/defense check if available; otherwise explicitly record the gap. Report commands, observed results and unresolved balance/behavior.

## Required premade owner playtest

Deliver a disposable **Drone Guardian Lab**, not just a checklist. Use a compact survival-like house/farm/clearing and a separated combat range; use actual owner-bound fueled drones, Combat Modules, spare modules, armor, coal, basic player supplies, and labeled stations. Preserve any existing owner worlds. Launch the actual build under the normal Dev profile in Survival and verify a resettable copy using menu-driven interaction, no chat cheats required.

1. Equip one drone and assign DEFEND_PLAYER; walk through yard, door and stairs.
2. Release or approach controlled vanilla hostile encounters, including a melee mob and a ranged mob. Confirm automatic protection and return without pressing an action code.
3. Observe target prioritization and a safe/blocked firing lane; move past a water obstacle, then recall/clear to IDLE.
4. Observe critical-health escape, depleted module/cargo spare and fuel failure using controlled fixtures in an isolated station away from the house.
5. Assign the small guard group and walk with an ordinary FOLLOW squad; observe separate jobs, target allocation and regrouping.

Provide exact installed save location, pristine template/reset script and launch/reset instructions, then actually open and verify them. Preserve a reproducible generator/replay where helpful; keep bulky saves, runtime logs and private data local. Report an incomplete deliverable if environment limitations prevent generation or verification.

## Non-goals and next decision

No survival crafting recipes, facilities/manufacturing, full mining, remote embodiment, CHARIOT, general formation presets, new equipment tiers, overdrive, global danger LED semantics, faction combat, PvP protection, autonomous explosives, potion tactics, or full defensive construction. Do not implement unrelated features. Existing TURRET/laser behavior stays intact. Draft-specific numeric and lifecycle choices above are proposed test defaults, not owner-approved permanent design.

After the owner approves and the ticket is executed, update README controls, DEFEND_PLAYER/GUI documentation, ROADMAP and HANDOFF with actual verified results, tradeoffs, local playtest path and owner-feedback needs. After the required BLOCK-010 milestones are verified, the next proposed ticket is [BLOCK-011 — Benchmark I: Personal Guardian Homestead](BLOCK-011.md), following the [integrated benchmark strategy](INTEGRATED_BENCHMARKS.md). It is a separate QA/world-generation scope, not a substitute for this ticket's Guardian Lab. A legitimate Survival crafting/equipment loop or other owner-approved gameplay scope may follow that integrated benchmark and owner feedback. Commit focused implementation locally according to AGENTS; no remote code publication without separate authorization.
