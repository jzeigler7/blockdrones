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
Break/harvest and place actual blocks, with distinct colored lasers and sounds inspired by the old prototype; collect and transfer real inventory items; manufacture drones and equipment; burn fuel; operate existing infrastructure and use vanilla items when possible. Ender pearl usage is strongly desired. Do not silently make player-only vanilla item behavior available to custom entities without explicit implementation and validation.

## Vanilla engineering and item agency — owner-approved 2026-12-21

**Decision:** Drones should heavily exploit vanilla redstone and physical item systems, including automated machinery and facility defenses. These are approved long-term gameplay directions, not scope expansion of Personal Guardian or authorization to implement a particular redstone, item, or autonomous-faction ticket.

- **Redstone:** Include automated machinery and defensive mechanisms built from real blocks, components, power signals and inventories. The owner explicitly wants booby-trapped facilities and TNT cannons as long-range in-game destructive implements. Actual TNT and other required materials must be acquired, transported and consumed. No free shots, abstract damage, hidden target knowledge or automatic immunity for friendly entities.
- **Approved vanilla interactions:** Invisibility potions (especially infiltration/reconnaissance), minecarts/rail transport, obsidian construction, hoppers and item distribution, shulker boxes as cargo/storage, and villager trading. Exact non-player entity interactions, item handling, trade permissions, costs and balance remain to be specified and validated. Preserve vanilla behavior where practical and genuine material requirements. Do not conflate invisible entities with impossible-to-detect entities.
- **Ender chests:** Excluded from drone logistics for now because of potential balance-breaking remote storage; do not implement them as a default interaction. This does not retract the earlier approved interest in ender pearls.
- **Sculk sensors:** Promising candidate for local intrusion alarms and facility automation; the owner's interest is tentative pending understanding of their vibration behavior. Validate vanilla event emission by custom drones, filter behavior, signal propagation, false alarms, and counterplay before finalizing. Do not assume sculk sensors identify friend/foe or reveal hidden precise unit positions.
- Candidate redstone applications: controlled entrances/airlocks, compartmentalization and facility lockdowns, automated traps and dispensers, defensive artillery positions, inventory shortage/fullness detection, hopper sorting, smelting/crafting lines, rail signaling and minecart routing. The [optional military/fuel alarm lines](DOMAIN_MODEL.md#53-optional-redstone-emergency-alarms) are separately approved for interfacility communication; do not replace periodic written reports with full redstone data transmission.
- **Candidate implementation approach:** Use reusable, tested circuit modules embedded in or connected to facility schematics, with physical construction, control, material supply and maintenance. Drones may select/position/connect modules according to available resources and needs. This is a staged alternative to requiring unrestricted automated circuit invention. No exact circuit catalog, blueprint format, custom blocks or automatic programming architecture is approved yet.
- **Open:** Detailed redstone construction/activation/maintenance actions; friendly safety and legitimate triggers; weapon emplacement targeting, ammunition handling and balance; shulker inventory access; invisibility detection and effect rules; villager trade AI; unloaded-chunk behavior, scale and performance. Do not silently invent vanilla capabilities for custom entities.

## Autonomous civilization personalities — owner-approved 2026-12-21

**Decision:** Autonomous civilizations should have differing strategic personalities expressed on spectra rather than rigid discrete classes. Sovereigns with comparable underlying capabilities and resource constraints should be able to make meaningfully different choices, and circumstance should still constrain or change what choices are feasible. Drones remain universal, loyal entities; personality variation does not introduce a new class, rebellion mechanic, special technology unlock or arbitrary mechanical advantage.

- Candidate mechanism: a persistent multi-dimensional preference profile for the sovereign/faction, with independently tunable values used as weights in higher-level decisions. Potential axes include military investment, willingness to initiate conflict, expansion appetite, economic growth versus strategic reserves, risk tolerance, and willingness to pursue eligible trade. Values could interact with local resources, actual reports and perceived threats, rather than generating random irrational behavior.
- Industrialist, militarist, isolationist, expansionist and opportunist are descriptive examples of combinations on such spectra, not required exclusive categories. A highly militarized but cautious defensive sovereign should be possible, as should an expansion-minded commercially focused sovereign.
- The preference profile must not override resource conservation, physical perception/communication, directive authority, environmental hazards or other gameplay constraints. Do not grant additional capabilities solely for possessing a particular personality.
- **Open:** Exact axes and ranges, initialization/distribution, whether tendencies vary over time, succession/inheritance, interaction with formal strategic decision-making, player visibility/customization and tuning. No fixed numerical weights, personality algorithm, diplomacy expansion or autonomous-faction implementation task is authorized by this design direction.

## Player interface (intent)
Individual inventory and directive inspection UI, current action and faction hierarchy. At scale, organized menus for command and tactical choices; economic production/consumption statistics; a world map displaying facilities and territory; select a facility and issue upgrade instructions that cause physical work. Detailed UI flow, authorization, observability and information fog remain open.
