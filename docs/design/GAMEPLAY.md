# Gameplay and domain model

## Progression (intent)
1. Player manufactures a personal utility drone; the first playable milestone is a personal defender, with survival crafting deferred.
2. Multiple drones perform specialized jobs, and direct management becomes burdensome.
3. Drones manufacture additional drones using acquired resources.
4. Player delegates to commanders, including base-level commanders that assign work to subordinates.
5. Large factions coordinate industry, settlements and military operations through organized menus, economy statistics and a map.

Autonomous factions may be present at world generation, controlled by a world setting. Their leader may be a king/queen or equivalent root authority (candidate). Player-created drones belong to that player; drones created by player-owned drones inherit that ownership. Autonomous offspring inherit their faction membership. The player should build their own faction, not automatically assume control of an existing one. Non-aligned drones are intended to be hostile to players. Vanilla hostile mobs should also threaten drones where mechanically practical. Exact diplomacy, permissions and allegiance changes are open.

## Physical capabilities (intent)
- Cube with dimensions of one Minecraft block on each side; appearance open.
- Gravity-independent flight/levitation with no artificial altitude limit (subject to engine limits); roughly player movement speed, with faster travel at increased fuel cost.
- Brittle base health; armor dramatically improves resilience, with steep scaling relative to player armor. A well-equipped drone should be formidable to an unarmed player.
- Water is a major vulnerability; contact is intended to cause catastrophic failure/explosion. Rain, waterlogged blocks, damage and protection rules are open.
- Inventory roughly half a player's storage; chest-like accessible UI; equipped chest doubles storage. Accepted starting playtest values 18/36 slots, not final balance.
- Omnidirectional visual perception with strict line of sight. Never discover hidden ore or enemies through walls. Memory and shared observations are candidates; limits open.
- All drones can receive the same kinds of instructions, subject to equipment, resources and circumstances.

## Directives (intent)
A **directive** is a macro instruction governing the drone's behavior. Every drone is always governed by some directive, including an idle/default directive. Directives may define state transitions, interruptions and resumption (e.g., mining interrupted by combat and resumed afterward). Most drones exercise independent local judgment, while formations and other collective tasks require coordination. Commanders delegate directives to subordinates.

Candidate distinction: directive = objective and behavioral constraints; action = reusable execution primitive; assignment = delegated responsibility; maneuver = coordinated sequence of actions. Ownership, faction membership and command assignment should be represented separately (architecture proposal). See the approved domain model and living directive catalog for one active directive, interruption stack and future queue. Detailed representation, permissions and succession remain open.

## World interaction (intent)
Break/harvest and place actual blocks, with distinct colored lasers and sounds from the [universal integrated emitter](LASERS.md) (green harvests, red places; module and resource constraints apply); collect and transfer real inventory items; manufacture drones and equipment; burn fuel; operate existing infrastructure and use vanilla items when possible. Ender pearl usage is strongly desired. Do not silently make player-only vanilla item behavior available to custom entities without explicit implementation and validation.

## Vanilla engineering and item agency — owner-approved 2026-12-21

**Decision:** Drones should heavily exploit vanilla redstone and physical item systems, including automated machinery and facility defenses. These are approved long-term gameplay directions, not scope expansion of Personal Guardian or authorization to implement a particular redstone, item, or autonomous-faction ticket.

- **Redstone:** Include automated machinery and defensive mechanisms built from real blocks, components, power signals and inventories. The owner explicitly wants booby-trapped facilities and TNT cannons as long-range in-game destructive implements. Actual TNT and other required materials must be acquired, transported and consumed. No free shots, abstract damage, hidden target knowledge or automatic immunity for friendly entities.
- **Approved vanilla interactions:** Invisibility potions (especially infiltration/reconnaissance), minecarts/rail transport, obsidian construction, hoppers and item distribution, shulker boxes as cargo/storage, and villager trading. Exact non-player entity interactions, item handling, trade permissions, costs and balance remain to be specified and validated. Preserve vanilla behavior where practical and genuine material requirements. Do not conflate invisible entities with impossible-to-detect entities.
- **Ender chests:** Excluded from drone logistics for now because of potential balance-breaking remote storage; do not implement them as a default interaction. This does not retract the earlier approved interest in ender pearls.
- **Sculk sensors:** Approved for local intrusion detection and facility automation as part of the approved redstone applications below. Validate vanilla event emission by custom drones, filter behavior, signal propagation, false alarms, and counterplay before implementation. Do not assume sculk sensors identify friend/foe or reveal hidden precise unit positions.
- The [optional military/fuel alarm lines](DOMAIN_MODEL.md#53-optional-redstone-emergency-alarms) are separately approved for interfacility communication; do not replace periodic written reports with full redstone data transmission.
- **Candidate implementation approach:** Use reusable, tested circuit modules embedded in or connected to facility schematics, with physical construction, control, material supply and maintenance. Drones may select/position/connect modules according to available resources and needs. This is a staged alternative to requiring unrestricted automated circuit invention. No exact circuit catalog, blueprint format, custom blocks or automatic programming architecture is approved yet.
- **Open:** Detailed redstone construction/activation/maintenance actions; friendly safety and legitimate triggers; weapon emplacement targeting, ammunition handling and balance; shulker inventory access; invisibility detection and effect rules; villager trade AI; unloaded-chunk behavior, scale and performance. Do not silently invent vanilla capabilities for custom entities.

### Approved redstone applications (owner review, 2026-12-21)

The owner reviewed all 18 proposed applications and approved 1–15, 17 and 18. Number 16 remains tentative. These are approved capability directions for later tickets, **not** detailed circuit specifications, mandatory features in every facility, approval of a particular module architecture, or authorization to implement them now. Reuse real vanilla mechanics, equipment, resources and physical infrastructure; consider legitimate triggers, prospective friendly harm, available supplies, maintenance, and counterplay.

| # | Application | Status and gameplay intent |
| --- | --- | --- |
| 1 | Automated projectile defenses | Approved. Dispenser arrays use actual arrows, fire charges and/or applicable splash potions or splash water bottles. Supplies need replenishment. |
| 2 | Artillery emplacements | Approved. Construct, operate, resupply and defend physical TNT cannons for long-range in-game destructive effects. |
| 3 | Retractable floors and containment traps | Approved. Piston-operated floors and barriers can isolate or divert intruders into real hazards, including water. |
| 4 | Water curtains | Approved; specifically favored by owner. Deploy controllable flowing water across entrances or corridors to obstruct ordinary drones; insulated defenders can traverse it while their insulation functions. Account for containment and friendly personnel. |
| 5 | Automatic lockdowns | Approved. Compartmentalized fortified doors/barriers isolate sections of a threatened facility. |
| 6 | Intrusion detection networks | Approved. Sculk sensors, tripwires and other physical detectors may activate local alarms, summon guards or trigger defenses; do not assume automatic affiliation recognition. |
| 7 | Automated production lines | Approved. Use vanilla machinery, including applicable smelting, crafting, farming and item-transfer mechanisms, with real inputs and outputs. |
| 8 | Automated warehouses | Approved. Automatic sorting and centralized receiving reduce individual inventory-handling travel. |
| 9 | Automated demand signals | Approved. Local inventory thresholds and redstone signals indicate input shortages or output congestion, informing manager actions. |
| 10 | Automated renewable resource production | Approved. Construct and operate feasible vanilla farms for renewable resources, subject to actual world rules and constraints. |
| 11 | Automatic rail junctions | Approved. Redstone-operated switches permit shared rail networks and destination routing. |
| 12 | Automated cargo terminals | Approved. Physically load/unload minecarts and permit dispatch without continuous manual supervision. |
| 13 | Shulker box logistics | Approved. Packing and unpacking stations support high-capacity cargo transport using real shulker boxes and their contents. |
| 14 | Infrastructure corridors | Approved. Physical, potentially protected tunnels combine rails, item delivery, optional redstone emergency alarm lines and maintenance access. |
| 15 | Automated overdrive acquisition chambers | Approved. Fortified chambers manage access and isolate risky lightning-acquisition attempts; this does not resolve exact overdrive acquisition mechanics or guarantee safety. |
| 16 | Emergency weather shelter automation | Tentative; owner not yet convinced. Automated entrances/shelters may aid rain response, but no dedicated module is required. Existing rain lethality and local emergency shelter behavior remain approved. |
| 17 | Automated military mobilization | Approved. Authorized alerts prepare armories, reserved equipment, transportation and defensive installations as appropriate; drones execute actual deployment directives. |
| 18 | Concealed infrastructure | Approved. Hidden entrances, caches, concealed/retractable defense positions and decoy corridors exploit physical camouflage and redstone mechanisms. |

### Decoy facilities — owner-approved direction (2026-12-21)

**Decision:** Include deliberately deceptive facilities as a future strategic capability. A convincing exterior could suggest a factory, command center, warehouse or other valuable installation, while the interior contains little or no productive infrastructure or valuable cargo and may contain automated redstone defenses, including explosive traps. The intent is to divert enemy attention and resources away from genuine installations, rather than create an economically productive facility.

- Decoys should use real blocks, circuits, explosives and other materials, with real construction and maintenance costs. They may be unstaffed or lightly staffed where practical. Do not fabricate valuable stored items, force enemy AI to target decoys, or create false discoveries through hidden engine metadata.
- Their effectiveness should come from an opponent's limited observations and reported intelligence: an enemy may misclassify a convincing exterior, reassess through reconnaissance or discovery, and eventually realize the site was a decoy. A genuine facility-like appearance need not imply that a site actually fulfills its apparent function.
- Automated redstone defenses, including explosive traps, are approved applications of the decoy concept. Deception beyond exterior appearance remains a candidate refinement; no exact decoy blueprint, dedicated mandatory facility category, intelligence deception protocol, or specific trigger is settled. Balance construction and expendable defense costs against the resources diverted from genuine defenses.

## Autonomous civilization personalities — owner-approved 2026-12-21

**Decision:** Autonomous civilizations should have differing strategic personalities expressed on spectra rather than rigid discrete classes. Sovereigns with comparable underlying capabilities and resource constraints should be able to make meaningfully different choices, and circumstance should still constrain or change what choices are feasible. Drones remain universal, loyal entities; personality variation does not introduce a new class, rebellion mechanic, special technology unlock or arbitrary mechanical advantage.

- Candidate mechanism: a persistent multi-dimensional preference profile for the sovereign/faction, with independently tunable values used as weights in higher-level decisions. Potential axes include military investment, willingness to initiate conflict, expansion appetite, economic growth versus strategic reserves, risk tolerance, and willingness to pursue eligible trade. Values could interact with local resources, actual reports and perceived threats, rather than generating random irrational behavior.
- Industrialist, militarist, isolationist, expansionist and opportunist are descriptive examples of combinations on such spectra, not required exclusive categories. A highly militarized but cautious defensive sovereign should be possible, as should an expansion-minded commercially focused sovereign.
- The preference profile must not override resource conservation, physical perception/communication, directive authority, environmental hazards or other gameplay constraints. Do not grant additional capabilities solely for possessing a particular personality.
- **Open:** Exact axes and ranges, initialization/distribution, whether tendencies vary over time, succession/inheritance, interaction with formal strategic decision-making, player visibility/customization and tuning. No fixed numerical weights, personality algorithm, diplomacy expansion or autonomous-faction implementation task is authorized by this design direction.

## Player interface (intent)
Individual inventory and directive inspection UI, current action and faction hierarchy. At scale, organized menus for command and tactical choices; economic production/consumption statistics; a world map displaying facilities and territory; select a facility and issue upgrade instructions that cause physical work. Detailed UI flow, authorization, observability and information fog remain open.
