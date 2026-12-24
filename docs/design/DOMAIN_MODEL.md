# Conceptual domain model

Phase II, section 01 — 2026-12-11. Approved design directions and explicitly labeled proposals. This document and GLOSSARY.md supersede conflicting preliminary Phase I terminology and assumptions. No Java architecture, technology stack or implementation scope is implied.

## 1. Factions and command

- A player owns at most one faction; collaborative faction governance is out of scope.
- Autonomous factions are governed by a leader; colors are the initial visual identifiers. Drones are completely loyal: no rebellions or faction splintering.
- Manufactured drones inherit the faction/ownership of their creator. Player-controlled factions originate from player manufacture, not commandeering independent drones.
- Autonomous sovereign replacement upon death is favored; exact succession procedure and player death consequences are open. Proposal: player death does not dissolve the faction.
- Command hierarchy is flexible and task-dependent, not a global fixed rank ladder. Each facility has a manager, who may delegate to equipment managers, operational personnel and defenders as appropriate.
- Managers generally focus on management instead of simultaneously doing ordinary work. No formal role field is needed to permanently classify drones. Reassignment may be temporary or permanent and require equipment changes.
- Commanders create and assign directives for subordinates. No need for a separate self-assignment mechanism has been established.
- Proposal: at most one immediate superior, multiple possible subordinates, no cycles. Exact authority, reassignment and failure/succession rules remain open.
- Do not require all drones to belong to formal armies, fleets, squads or convoys. Context-specific coordinated groups may be introduced when needed. No formal colony domain object is required.

### 1.1 Player-commanded squads and control modes (approved 2026-12-23)

- [Shared formations](FORMATIONS.md) describe context-specific player squads with predefined geometry, configurable spacing/orientation, a command origin and physical member behavior. Human and remote follower squads are independently capped at 100; no mandatory formal group membership or new permanent ranks. The owner-approved `currentFormation` preference (default `HSQR`) belongs to the player, is saved separately from squad membership and session action controls, and persists across dismissal, re-recruitment and logoff. Temporary maneuvers override geometry without replacing that preference.
- [CHARIOT](../catalogs/CHARIOT.md) coordinates physical drone support/riding and an authorized human docking station. [REMOTE_CONTROL](REMOTE_CONTROL.md) is direct player embodiment of one owned drone, with a vulnerable human body, an independent remote group and manual nearby viewpoint transfer. Both reuse shared capabilities and real resource accounting.
- REMOTE_CONTROL has no distance/obstruction/dimension limit as an explicit player-facing exception. It does **not** expand autonomous faction command permissions, yellow-laser line of sight, ordinary physical recruitment/interaction ranges, knowledge discovery or written-report/redstone logistics. The controlled drone and its followers must still act through real local perception and lawful physical interactions. Use bounded actual simulation for both endpoints, not omniscient telemetry or global force-loading.
- These designs are approved for future implementation only through separate tickets; see the roadmap.

## 2. Directive execution

- Exactly one active directive per drone. Configurable parameters are essential; validity, termination and resumption rules are directive-specific.
- Future directives can be queued. A temporary interrupt (e.g., self-defense during mining) suspends the active directive, executes the interrupt as the sole active directive, then pops the interruption and resumes the prior assignment if still valid.
- Distinguish pending assignments from suspended work. Proposal: an ordered pending queue and a LIFO interruption stack, with persistence and clear cancellation/recovery rules. This is a semantic model, not a requirement to use particular Java collections.
- A kill directive can end upon target death; mining may end when inventory is full or equipment breaks. Whether these mining conditions mean success, failure or blocked completion will be defined in the directive catalog. Do not assume automatic refueling, unloading or repair is part of every directive.
- Action is a concrete operation used to execute directives. Avoid forcing all gameplay into a formal objective/task taxonomy. Higher-level faction planning may internally reason about economic targets, but player control is generally concrete: facilities, capacity upgrades, resource priorities and directive parameters.
- Mining facility menus may expose target-resource selection/priorities. Broad collection with downstream distribution is also a candidate; exact behavior undecided.

## 3. Facilities and territory

- Facilities are created by drones using specific schematics and actual physical materials. No arbitrary player-built facility registration or conversion of existing buildings in the planned scope. Existing structures may instead be harvested for materials.
- Facilities have persistent identities independent of personnel and owner. Capture changes ownership but preserves facility identity. Detailed capture conditions and handling of existing personnel, reservations and assignments remain open.
- Damage should trigger physical repair requests and construction/maintenance work using actual materials. Destruction thresholds, repair priority, and staffing model remain open.
- Facilities may be geographically distributed without formal colonies or settlement boundaries. Upgrades (XS–XL) physically modify structures and capacity; specific schematics and dimensions TBD.
- Territory is influence-based: dedicated beacon infrastructure projects a radius from its position; upgrades increase radius. Claims cover horizontal coordinates across all elevations for the initial design and are shown on a 2D map.
- Claims do not inherently prevent opponents or players from entering, building or interacting. Effective control depends on patrols and defenses. Overlap, contested influence, loss of beacon and capture rules remain open.
- Railway networks may include defensive drones and peripheral sniper nests. Exact transport and defense mechanics deferred.

## 4. Economic ownership

- All drone-held resources are collectively owned by their faction. Facilities have allocations and budgets, and managers control permitted imports/exports. Friendly affiliation alone does not authorize arbitrary removal from another facility.
- Commanders can reserve materials for construction or other future work. Transfers must be authorized and physically executed; reservations must not create items or duplicate inventory.
- Expose detailed resource statistics: physical stock, in-transit inventory, reserved quantities and currently available quantities; also production/consumption rates as developed.
- Accounting proposal: distinguish physical location from commitment status. A reserved item may simultaneously be in storage or transit. Use a canonical physical-stock count and separate commitments, avoiding double counting. Exact reservation and transfer protocols remain open.

## 5. Knowledge and communication

**Owner-approved direction (2026-12-21).** The civilization's information system is primarily for strategic discoveries and economic/administrative coordination. This supersedes the earlier candidate for automatic, complete subordinate telemetry and the earlier default against physical communication infrastructure. This is future gameplay design, not approval to implement it during Personal Guardian.

### 5.1 Discoveries and local agency

- Preserve strict physical line of sight and proximity constraints on perception and direct yellow-laser communication. Drones cannot directly perceive hidden blocks/entities through walls or consult unseen world state. No automatic faction-wide knowledge propagation.
- Drones performing any directive, including scouts, may discover and report geographically or strategically significant information to administrators: biomes, enemy military units and facilities, naturally generated structures, and other significant world features. High-level decisions should depend on information actually received, which can become outdated. Exact discovery schemas, significance criteria and map/reporting behavior remain open.
- Routine local knowledge and problem solving belong to individual directive execution. Miners discover and harvest visible ore as they work; individual drones handle ordinary obstacles, clear paths where legitimately feasible, and react to nearby threats. Do not introduce a dedicated group-intelligence tier or share every local observation merely for architectural completeness.
- Nearby drones may communicate directly through yellow lasers. Coordinating nearby drones into a combat formation when outnumbered is a candidate application, not a finalized command-permission or combat behavior specification.

### 5.2 Physical written reports

**Decision:** Facility managers and other appropriate contacts in the command hierarchy periodically communicate detailed operational information through actual written books. Reports are physically delivered to the intended recipient using existing item transportation infrastructure where available; delivery by courier is also a candidate. The receiving administrator learns the reported information upon receipt, rather than having omniscient access to each facility's current state.

- Reports include facility personnel and their condition (including drone health), inventory/resources, fuel status and requested supplies. Additional relevant operational details, such as equipment condition and production, may be included as those systems develop.
- Reports should be readable by players in-game as written books and interpretable by recipient drones. They must reflect information legitimately available to their author. Do not invent resources, bypass physical item transport, or silently update a recipient's knowledge before delivery.
- A report is a snapshot, not a live remote inventory. Sender/facility identity and report time are recommended metadata. Delayed or lost reports can leave superiors with incomplete or outdated knowledge.
- The canonical server-side accounting of actual items remains distinct from an autonomous administrator's reported knowledge; this does not settle what the player's civilization panel may display.

### 5.3 Optional redstone emergency alarms

**Decision:** Facilities may optionally construct physical redstone connections to their appropriate administrative point of contact. These provide rapid, simple emergency signals; detailed information remains the purpose of written reports. The initial approved alarm types are:

| Alarm | Purpose |
| --- | --- |
| Military emergency | Request prompt reinforcements when the facility is under attack and its local defenses are insufficient. |
| Fuel emergency | Request expedited fuel delivery when ordinary supply arrangements are unlikely to prevent a critical shortage. |

- Alarm infrastructure is optional, not a prerequisite for building or operating a facility. It uses actual world infrastructure and materials, subject to legitimate redstone connectivity, simulation and chunk-loading constraints.
- Severed or unavailable connections cannot deliver an alarm. Redundant or protected infrastructure and shared transport/communication tunnels are natural options, not mandatory designs.
- A facility may send an expedited written report alongside an alarm to explain its circumstances. An initial response can be based on the alarm, with subsequent decisions refined by the report.
- A third dedicated infrastructure alarm for catastrophic damage, flooding or fire was considered; defer it unless a demonstrated need merits inclusion. Do not add additional alert types or a general-purpose redstone data-transmission protocol by default.

**Open:** Report format, physical authoring and receipt mechanics, cadence, event-driven reporting, recipient identity and routing, book consumption/storage, stale or lost reports, exact yellow-laser permissions and protocol, alarm thresholds, signal encoding/acknowledgment/reset, connection verification and loaded/unloaded chunk behavior. Decide the player-facing map and statistics visibility separately. Validate selected-version mechanics and performance before implementation.

## 6. Non-goals and design discipline

Avoid permanent occupations, universal formal ranks, mandatory group membership, formal colonies, collaborative faction ownership, rebellion mechanics, general facility registration, and mandatory communications networks. Optional physical written-report logistics and redstone emergency alarms are now approved (section 5). Model real gameplay requirements, not every possible abstraction. Preserve previous foundational requirements: no natural despawn, persistence, actual resource costs, multiplayer authority, vanilla-first interactions and scale targets.

## 7. Next design step

Work top-down: select a directive, specify its behavior, derive the reusable actions it needs, and apply universal entity mechanics. DEFEND_PLAYER is the first selected directive (see the Personal Guardian specifications). Do not require exhaustive action or directive catalogs before implementation.
