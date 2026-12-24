# Domain glossary

Phase II, section 01 — 2026-12-11. Living terminology for the new standalone Minecraft drone civilization mod. These decisions supersede conflicting preliminary terminology from Phase I. Definitions describe gameplay, not mandatory Java types.

| Term | Meaning |
| --- | --- |
| Drone | Universal, manufacturable entity. All drones share the same fundamental capabilities; behavior and equipment determine specialization. |
| Faction | A collectively owned drone civilization governed by one player or an autonomous leader. Identified visually by color; stable internal identity independent of color is recommended. |
| Sovereign | Working term for the ultimate authority: player or autonomous king/queen (name not finalized). |
| Commander | A drone that delegates directives to subordinates. Not a permanent class or fixed rank. |
| Facility manager | Commander responsible for a facility, its personnel and authorized material flows. |
| Superior / subordinate | A command relationship conferring delegation authority; at most one immediate superior is recommended, pending approval. |
| Directive | Parameterized instruction governing behavior, with directive-specific execution and termination rules. Exactly one active directive per drone. |
| Action | A concrete operation performed while executing a directive, such as moving, breaking a block or firing a laser. |
| Directive queue | Future assignments awaiting execution; distinct from interrupted directives. |
| Interruption stack | Suspended directives that may resume after temporary higher-priority behavior completes. |
| Squad | Context-specific owned group of drones coordinated relative to a human or remote command origin. Human and remote follower squads are independently capped at 100. See [formations](FORMATIONS.md). |
| Formation | Preset spatial arrangement of squad members with adjustable spacing, orientation and supported command-unit anchor locations. Not a separate physical entity. See the [approved formation codes](FORMATIONS.md#approved-player-formation-action-codes). |
| Current formation (`currentFormation`) | Player-specific saved ordinary FOLLOW preset, initially `HSQR` (horizontal square). Independent of active squad membership, temporary maneuvers and virtual action controls; persists through dismissal and logoff. |
| Command origin | The entity or position relative to which a squad is recruited, organized and controlled; a human or primary remotely piloted drone for the approved player modes. |
| CHARIOT | [Squad directive](../catalogs/CHARIOT.md) coordinating drones as a physical horizontally level riding platform. |
| Pilot station | Designated structural drone whose actual top surface provides a human docking lock for chariot flight controls. |
| REMOTE_CONTROL | [Player control session](REMOTE_CONTROL.md) directly embodying a real owned drone while the human body remains vulnerable in stasis. |
| Primary piloted drone | The single directly controlled drone and remote squad command origin; can be voluntarily transferred to an eligible nearby drone. |
| Facility | Persistent, schematic-built physical infrastructure with a recognized function, manager, faction affiliation, personnel and resource allocation. |
| Schematic | Definition of a physical structure that drones construct using actual materials. |
| Facility tier | Physical capacity classification (XS, S, M, L, XL); exact dimensions and requirements TBD. |
| Territory beacon | Working term for infrastructure projecting an upgradeable radius of territorial influence. |
| Territory | Informational horizontal area of claimed influence; all elevations count together. Control requires practical defense, not magical claim enforcement. |
| Allocation | Resources or personnel assigned to an operation or facility. |
| Reservation | Commitment of resources to a particular project or future use; not necessarily a separate physical inventory. |
| Transfer | Authorized movement of actual resources between inventories or facilities. |
| In transit | Resources physically being transported to a destination. |
| Available resources | Resources eligible for allocation after commitments and access constraints are accounted for. |

## Terms that are descriptive, not mandatory domain entities

- Miner, soldier, courier, worker: descriptions of current assignments, not formal roles or immutable drone types.
- Army, fleet, squadron, convoy, garrison: useful contextual labels for organized forces; no mandatory membership system for every drone.
- Colony, base, settlement, outpost: informal geographic or functional descriptions. No formal colony entity or arbitrary settlement boundary is required.
- Objective/task: may be useful internal planning language, but no mandatory player-facing objective/directive/task/action taxonomy. The player generally configures concrete facilities and directives.

## Open terminology

Autonomous sovereign title, exact territory beacon name, command permission model, facility lifecycle states, and directive identifiers will be refined as the respective catalogs are developed.
