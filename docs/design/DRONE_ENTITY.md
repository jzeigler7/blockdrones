# Universal drone entity — initial specification

Owner review: 2026-12-17. Gameplay decisions below reflect the owner’s latest instructions. Numbers are deliberately provisional playtest defaults, not release balance. This specification governs the Personal Guardian milestone and supersedes conflicting preliminary values in earlier documents. No code or loader selection is implied.

## Identity and physical mechanics
- One universal one-block cube entity (1 × 1 × 1 block); no separate worker or soldier classes. Stable internal identifier plus persistent human-readable drone ID. Owner and faction membership persist; one faction per player. The representation/allocation of IDs is an engineering decision, but display IDs must not change across saves or collide in their defined scope.
- Drones never naturally despawn; ordinary entity unloading is distinct from deletion. Server is authoritative. Persist equipment, inventories, health, fuel, ownership, current directive, queue and suspended directives as implemented. Support multiplayer and avoid client-only assumptions.
- Powered drones fly and hover. Flight obeys collisions. Unpowered drones fall and can sustain fall damage. Water contact is lethal regardless of ordinary armor. [Direct rain lethality and functional sponge insulation](2026-12-18_DESIGN_DECISIONS.md#2-water-rain-and-emergency-survival) are approved future mechanics. Exposure geometry, waterlogged blocks and precise contact rules remain open.
- Biological effects such as poison and hunger do not affect drones. Define the full status-effect matrix separately; beneficial potions and invisibility are desired. Do not assume all negative effects are biological or all effects are supported.

## Visual feedback candidates from the BLOCK-001 playtest

The owner's 2026-12-19 follow-up selected the future visual direction in [the amended design record](2026-12-18_DESIGN_DECISIONS.md#8-drone-visual-language), superseding the earlier visual candidates. Preserve the one-block cube and crosshair ID. An exposed cybernetic chassis and material-specific armor shells share a central faction-colored optical eye and circuitry. Four separate front LEDs beneath the eye (left to right: health, fuel, inventory capacity, danger level) use light blue, light green, yellow, orange, red and unlit black. The eye, LEDs and some faction-colored patches remain exposed on every shell. Normal drones extinguish all lights when off or out of fuel; future permanent overdrive uses continuously randomized LEDs with faction-colored eye/circuitry and no fuel requirement. Exact texture geometry, balance thresholds and manual overdrive shutdown are open. Keep current implemented visuals until an appropriate ticket is approved; this is design documentation, not an implementation assignment.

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
- Ordinary drones must not receive infinite fuel as production behavior; developer test supplies are fine. The approved future [permanent lightning overdrive](2026-12-18_DESIGN_DECISIONS.md#5-lightning-induced-overdrive) is a deliberate exception: it is self-sustaining, consumes no fuel, and cannot suffer fuel exhaustion. Qualifying strikes risk catastrophic destruction and a large explosion. This exception is future work, not a change to BLOCK-002.

## Armor and equipment
**Decision (confirmed 2026-12-19):** Drone armor is a distinct family of Blockdrones items, separate from all ordinary player-wearable armor. Each material tier has its own drone-armor item identity, dedicated inventory icon and equipped shell appearance; never use a vanilla chestplate, helmet, leggings or boots as the drone armor item. Players may carry, craft and transfer drone armor, but cannot wear it in their own equipment slots. Drones equip it in their single specialized drone armor slot; vanilla humanoid armor cannot be inserted as drone armor. Borrowing vanilla armor durability/material values does not imply sharing the item or equipment system.

Seven custom armor items are included in the initial content scope: Leather Drone Armor, Chainmail Drone Armor, Copper Drone Armor, Iron Drone Armor, Gold Drone Armor, Diamond Drone Armor, Netherite Drone Armor. Crafting recipes deferred. The future sponge-based insulated armor form follows the same drone-only item/equipment distinction; its recipe and relationship to other tiers remain open.

Inventory art should depict the standalone, unequipped protective shell or frame sized for the one-block chassis, not a humanoid chestplate, not a complete drone, and not a faction-colored powered device. The owner approved the [armor inventory sprite concept sheet](art/DRONE_ARMOR_ITEM_SPRITES.png) on 2026-12-19: eight faction-neutral, hollow cubic protective frames, one per material (including the future insulated form). This approved image is the visual reference, not a finished game texture atlas. A 32×32 transparent PNG per item is a proposed production target; recreate and verify each at inventory scale during an approved asset ticket. Equipped armor follows the [approved visual direction](2026-12-18_DESIGN_DECISIONS.md#8-drone-visual-language), retaining the eye, four LEDs and visible faction-colored circuitry.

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

[BLOCK-005](../planning/BLOCK-005.md) uses these reductions for ordinary hits, explosions, fire and falls. Water remains lethal. Durability matches the corresponding vanilla chestplate. Protected hits wear the piece by at least one point. Protection and wear remain playtest values. Repair and enchantment rules remain open.

Initial weapon: one equipped orange combat laser, a reusable item/tool, with direct plus explosive damage, modest terrain damage, instantaneous firing, skeleton-like imperfect accuracy and real potential for friendly damage. A well-aimed ordinary shot should normally defeat a standard unarmored zombie or skeleton in one hit; avoid making this a guaranteed kill for armored or modified mobs. Final damage split, range, cooldown, explosion radius, accuracy spread and durability are playtest variables. Avoid double-counting damage accidentally when combining direct and blast effects. Laser firing wears durability but does not add fuel cost. Recipes and weapon tiers deferred.

Future/shared equipment may include mining tool, optics, chest expansion, utility items. Only implement slots and functionality needed for current work; unused planned capabilities do not justify speculative systems. Green block-placement laser is desired for defensive construction; it uses real carried blocks. A future mining/harvesting laser must have distinct consistent effects.

## Inventory and environmental consequences
- Real chest-like inventory, server-validated transfers and equipment access. No item creation or hidden supplies. Armor/weapon state must survive save/load.
- [BLOCK-004](../planning/BLOCK-004.md) implements ordinary death blasts, including on water contact. An empty drone deals half an ordinary creeper's entity damage, rising to full damage with explosives. Consume contributing TNT first, then gunpowder, and drop remaining cargo after the blast. Nearby owners and drones are at risk. Terrain damage follows mob griefing. Flames are cosmetic. The server processes at most two drone blasts per tick.
- [Aquatic discharge and lightning overdrive](2026-12-18_DESIGN_DECISIONS.md#4-death-in-water-electrical-discharge) remain future work. Decide how the effects combine before implementing either.
- Expose current state to authorized GUI/debugging; do not invent a reason string unrelated to actual AI decisions.

## Initial testing
Validate entity collision, fuel consumption vs idle, armor effect and durability, ordinary death/water death, ownership, save/load, GUI synchronization and access controls. Test against the selected Minecraft APIs, on a dedicated server as well as a development client. All balancing values remain revisable after playtesting.
