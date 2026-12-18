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

## Player interface (intent)
Individual inventory and directive inspection UI, current action and faction hierarchy. At scale, organized menus for command and tactical choices; economic production/consumption statistics; a world map displaying facilities and territory; select a facility and issue upgrade instructions that cause physical work. Detailed UI flow, authorization, observability and information fog remain open.
