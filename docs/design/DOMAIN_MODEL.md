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

- Preserve the strict physical line-of-sight requirement: drones cannot directly perceive hidden blocks/entities through walls. Miners discover and harvest visible resources as they work.
- No automatic faction-wide sharing of discovered resource locations or dedicated scouting/communications infrastructure is required. Do not build a shared resource-discovery database merely for architectural completeness.
- Candidate rule (not yet approved): a commander has complete organizational knowledge of subordinate activity, but not peers or superiors. Recommended interpretation is privileged operational telemetry rather than magical physical perception. A commander may know a subordinate's directive, status and inventory without obtaining hidden terrain knowledge.
- Scope of telemetry (direct versus transitive subordinates), update frequency, whether visible observations are relayed, commander/player access and persistence are unresolved. Command messages are possible without simulating physical radio relays; delivery rules TBD.

## 6. Non-goals and design discipline

Avoid permanent occupations, universal formal ranks, mandatory group membership, formal colonies, collaborative faction ownership, rebellion mechanics, general facility registration, and physical communications networks unless requirements change. Model real gameplay requirements, not every possible abstraction. Preserve previous foundational requirements: no natural despawn, persistence, actual resource costs, multiplayer authority, vanilla-first interactions and scale targets.

## 7. Next design step

Work top-down: select a directive, specify its behavior, derive the reusable actions it needs, and apply universal entity mechanics. DEFEND_PLAYER is the first selected directive (see the Personal Guardian specifications). Do not require exhaustive action or directive catalogs before implementation.
