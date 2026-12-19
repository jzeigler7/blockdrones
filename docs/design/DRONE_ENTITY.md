# Universal drone entity — initial specification

Owner review: 2026-12-17. Gameplay decisions below reflect the owner’s latest instructions. Numbers are deliberately provisional playtest defaults, not release balance. This specification governs the Personal Guardian milestone and supersedes conflicting preliminary values in earlier documents. No code or loader selection is implied.

## Identity and physical mechanics
- One universal one-block cube entity (1 × 1 × 1 block); no separate worker or soldier classes. Stable internal identifier plus persistent human-readable drone ID. Owner and faction membership persist; one faction per player. The representation/allocation of IDs is an engineering decision, but display IDs must not change across saves or collide in their defined scope.
- Drones never naturally despawn; ordinary entity unloading is distinct from deletion. Server is authoritative. Persist equipment, inventories, health, fuel, ownership, current directive, queue and suspended directives as implemented. Support multiplayer and avoid client-only assumptions.
- Powered drones fly and hover. Flight obeys collisions. Unpowered drones fall and can sustain fall damage. Water contact is lethal regardless of ordinary armor. [Direct rain lethality and functional sponge insulation](2026-12-18_DESIGN_DECISIONS.md#2-water-rain-and-emergency-survival) are approved future mechanics. Exposure geometry, waterlogged blocks and precise contact rules remain open.
- Biological effects such as poison and hunger do not affect drones. Define the full status-effect matrix separately; beneficial potions and invisibility are desired. Do not assume all negative effects are biological or all effects are supported.

## Visual feedback candidates from the BLOCK-001 playtest

The owner likes the provisional mechanical shell and lens, with texture refinements deferred. Preserve the one-block silhouette and readable crosshair ID. Future armor should leave the lens and any chosen indicators visible. The following ideas are for field testing before a visual design is selected.

| Meaning | Candidate cue | What to check |
| --- | --- | --- |
| Faction | Give the lens a persistent faction hue. | Can nearby players distinguish friend from foe in shade or at night? |
| Health | Try the owner's saturated-to-pale progression, such as red to pink. Compare it with a segmented rim that loses lit sections as damage increases. | Does a damaged red drone still look like it belongs to the red faction? Can players read damage without relying on hue? |
| Low fuel | A small separate red warning light near the lens, like a dashboard indicator. Consider an amber variant or a distinctive slow double blink. | Can a red faction drone signal low fuel clearly even when damaged? |
| Power | Darken the lens center when off while retaining a colored bezel. | Is shutdown distinguishable from low health? |

Try a healthy and a damaged drone side by side with armor equipped, then toggle the fuel warning. Keep exact telemetry in the authorized UI. Decide which coarse cues opponents can see before implementing any additional synchronization.

## Starting balance (tunable)
| Property | Initial test value or intent |
| --- | --- |
| Health | 10 HP (5 hearts); brittle without armor |
| Normal flight | ~4.3 blocks/s |
| Accelerated flight | ~7 blocks/s initial test value; consumes more fuel, sufficient for ordinary sprint following subject to constraints |
| Perception | 32 blocks initial range; omnidirectional visual line of sight, never through walls |
| Inventory | 18 slots, chest expansion to 36 when implemented |
| Default directive | IDLE (candidate default; newly assigned guardian uses DEFEND_PLAYER) |
| Death | Fiery explosion, scaled by carried TNT/gunpowder |

Centralize tunable gameplay values (e.g., data definitions or a shared balance configuration); do not duplicate constants in directives. Exact acceleration, stopping distance, attack range, fuel burn, health and balance formulas are playtest variables. Do not claim unlimited speed; ordinary sprinting should be supported, while exceptional travel or unavailable paths need explicit handling.

## Power
The owner approved [BLOCK-002](../planning/BLOCK-002.md) for the first playtest. Use the saved 18-slot inventory, normal furnace burn times, immediate falling on shutdown or exhaustion and explicit power-on to restart. [BLOCK-003](../planning/BLOCK-003.md) moves all player controls into menus. The longer-term power policy remains open.

- Hovering and flight consume fuel; acceleration increases consumption. Firing a laser does not consume additional fuel; it wears the equipped laser.
- Automatically burn eligible furnace fuels from real inventory. Respect fuel values and container remainders where relevant. Exact conversion rate, capacity and burn formula open.
- Manual power on/off is available to authorized player. IDLE supports zero-consumption shutdown; powered stationary hovering is not equivalent to shutdown. Exhaustion and shutdown restore gravity. Safe landing vs immediate shutdown, wake conditions and automatic resume are unresolved.
- Do not grant infinite fuel as production behavior; developer test supplies are fine.

## Armor and equipment
Seven custom armor items are included in the initial content scope: Leather Drone Armor, Chainmail Drone Armor, Copper Drone Armor, Iron Drone Armor, Gold Drone Armor, Diamond Drone Armor, Netherite Drone Armor. Crafting recipes deferred. Use a specialized armor slot rather than vanilla humanoid armor slots (proposed GUI layout accepted as prototype).

| Tier | Initial illustrative damage reduction |
| --- | ---: |
| None | 0% |
| Leather | 20% |
| Chainmail | 35% |
| Copper | 45% |
| Iron | 60% |
| Gold | 65% |
| Diamond | 80% |
| Netherite | 90% |

Armor scaling is steep by design. These percentages are not a finalized Minecraft damage formula. Armor should protect against ordinary damage, explosions, fire and falls; water lethality is an exception. Equipment durability is real; repair, enchantment rules and exact wear calculations remain to be defined. Use a common damage/equipment system for all directives.

Initial weapon: one equipped orange combat laser, a reusable item/tool, with direct plus explosive damage, modest terrain damage, instantaneous firing, skeleton-like imperfect accuracy and real potential for friendly damage. A well-aimed ordinary shot should normally defeat a standard unarmored zombie or skeleton in one hit; avoid making this a guaranteed kill for armored or modified mobs. Final damage split, range, cooldown, explosion radius, accuracy spread and durability are playtest variables. Avoid double-counting damage accidentally when combining direct and blast effects. Laser firing wears durability but does not add fuel cost. Recipes and weapon tiers deferred.

Future/shared equipment may include mining tool, optics, chest expansion, utility items. Only implement slots and functionality needed for current work; unused planned capabilities do not justify speculative systems. Green block-placement laser is desired for defensive construction; it uses real carried blocks. A future mining/harvesting laser must have distinct consistent effects.

## Inventory and environmental consequences
- Real chest-like inventory, server-validated transfers and equipment access. No item creation or hidden supplies. Armor/weapon state must survive save/load.
- [BLOCK-004](../planning/BLOCK-004.md) implements ordinary death blasts, including on water contact. An empty drone deals half an ordinary creeper's entity damage, rising to full damage with explosives. Consume contributing TNT first, then gunpowder, and drop remaining cargo after the blast. Nearby owners and drones are at risk. Terrain damage follows mob griefing. Flames are cosmetic. The server processes at most two drone blasts per tick.
- [Aquatic discharge and lightning overdrive](2026-12-18_DESIGN_DECISIONS.md#4-death-in-water-electrical-discharge) remain future work. Decide how the effects combine before implementing either.
- Expose current state to authorized GUI/debugging; do not invent a reason string unrelated to actual AI decisions.

## Initial testing
Validate entity collision, fuel consumption vs idle, armor effect and durability, ordinary death/water death, ownership, save/load, GUI synchronization and access controls. Test against the selected Minecraft APIs, on a dedicated server as well as a development client. All balancing values remain revisable after playtesting.
