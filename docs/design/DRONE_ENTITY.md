# Universal drone entity — initial specification

Owner review: 2026-12-17. Gameplay decisions below reflect the owner’s latest instructions. Numbers are deliberately provisional playtest defaults, not release balance. This specification governs the Personal Guardian milestone and supersedes conflicting preliminary values in earlier documents. No code or loader selection is implied.

## Identity and physical mechanics
- One universal one-block cube entity (1 × 1 × 1 block); no separate worker or soldier classes. Stable internal identifier plus persistent human-readable drone ID. Owner and faction membership persist; one faction per player. The representation/allocation of IDs is an engineering decision, but display IDs must not change across saves or collide in their defined scope.
- Drones never naturally despawn; ordinary entity unloading is distinct from deletion. Server is authoritative. Persist equipment, inventories, health, fuel, ownership, current directive, queue and suspended directives as implemented. Support multiplayer and avoid client-only assumptions.
- Powered drones fly and hover. Flight obeys collisions. Player contact does not apply crowd impulses. An existing overlap allows separation without a downward correction. FOLLOW uses the visible owner's movement input and motion to leave the walking lane. SHEL guards fly in using accelerated, fuel-paid steps and the front guards lift first on release. Powered idle drones gradually return to level pitch. Unpowered drones fall and can sustain fall damage. Water contact is lethal regardless of ordinary armor. [Direct rain lethality and functional sponge insulation](2026-12-18_DESIGN_DECISIONS.md#2-water-rain-and-emergency-survival) are approved future mechanics. Exposure geometry, waterlogged blocks and precise contact rules remain open.
- In open flight the eye follows actual movement, including detours. [FARM_CROPS](../planning/BLOCK-009.md#drone-wide-lab) holds the eye straight down in transit, stopping to aim for an angled shot. Aiming, passage alignment and tripod constraints take priority. Allow large turns to finish before firing. See [harvest and flight behavior](../planning/BLOCK-009.md#harvest-and-flight-behavior) for current tuning.
- Every powered drone automatically collects eligible visible item entities within the on-foot player's pickup margins around its own chassis. Respect reserved items, delay and cargo capacity. Unpowered drones leave drops alone.
- [Squad work drops](../planning/BLOCK-009.md#drone-duo-lab) tracked by MINE, FARM_CROPS, LOG and RCLW are reserved for the ordering player and that player's drones. Vanilla uses the pickup target to keep different owners' identical stacks separate. The last worker releases loaded leftovers on cancellation or overflow. A player-only reservation without the drone work marker still excludes drones. Unclaimed drops remain available to any nearby powered drone.
- Orange beams push the chassis back along the shot line over 14 ticks. [TURRET](../catalogs/TURRET.md) automates docking and combat. A Drone Tripod or [Minecart with Tripod](../catalogs/TURRET.md#minecart-with-tripod) absorbs the kick. A cart and its docked drone need two blocks of headroom on flat track. Cannon also costs 2 HP through armor and the drone refuses lethal recoil. See [recoil and docking](LASERS.md#recoil-docking-and-sound).
- Biological effects such as poison and hunger do not affect drones. Define the full status-effect matrix separately; beneficial potions and invisibility are desired. Do not assume all negative effects are biological or all effects are supported.

## Visual feedback

[BLOCK-006](../planning/BLOCK-006.md) implements the [approved appearance](2026-12-18_DESIGN_DECISIONS.md#8-drone-visual-language) on the one-block cube with its crosshair ID. The exposed chassis and seven shells share a central eye, circuitry and propulsion lights. The owner's saved identity supplies a stable hue pending explicit faction colors. Four separate front LEDs beneath the eye show health, estimated hover time, free cargo slots and danger from left to right. The first three progress from light blue through light green, yellow and orange to red. Danger stays black until legitimate perception exists. Shutdown and exhaustion extinguish every light. Thresholds are playtest defaults. Randomized LEDs and fuel independence belong to future overdrive work.

## Starting balance (tunable)
| Property | Initial test value or intent |
| --- | --- |
| Health | 10 HP (5 hearts); brittle without armor |
| Normal flight | ~4.3 blocks/s |
| Accelerated flight | ~7 blocks/s initial test value; consumes more fuel, sufficient for ordinary sprint following subject to constraints |
| Perception | 32 blocks initial range; omnidirectional visual line of sight, never through walls |
| Inventory | 18 slots, 36 with a vanilla chest equipped |
| Default directive | IDLE (candidate default; newly assigned guardian uses DEFEND_PLAYER) |
| Death | Fiery explosion, scaled by carried TNT/gunpowder |

Centralize tunable gameplay values (e.g., data definitions or a shared balance configuration); do not duplicate constants in directives. Exact acceleration, stopping distance, attack range, fuel burn, health and balance formulas are playtest variables. Do not claim unlimited speed; ordinary sprinting should be supported, while exceptional travel or unavailable paths need explicit handling.

## Power
The owner approved [BLOCK-002](../planning/BLOCK-002.md) for the first playtest. Use the saved 18-slot inventory, normal furnace burn times, immediate falling on shutdown or exhaustion and explicit power-on to restart. [BLOCK-003](../planning/BLOCK-003.md) moves all player controls into menus. The longer-term power policy remains open.

- Hovering and flight consume fuel; acceleration increases consumption. Firing a laser does not consume additional fuel; it uses applicable module durability or a real consumable as specified in [LASERS.md](LASERS.md).
- Automatically burn eligible furnace fuels from real inventory. Respect fuel values and container remainders where relevant. Exact conversion rate, capacity and burn formula open.
- Manual power on/off is available to authorized player. IDLE supports zero-consumption shutdown; powered stationary hovering is not equivalent to shutdown. Exhaustion and shutdown restore gravity. Safe landing vs immediate shutdown, wake conditions and automatic resume are unresolved.
- Ordinary drones must not receive infinite fuel as production behavior; developer test supplies are fine. The approved future [permanent lightning overdrive](2026-12-18_DESIGN_DECISIONS.md#5-lightning-induced-overdrive) is a deliberate exception: it is self-sustaining, consumes no fuel, and cannot suffer fuel exhaustion. Qualifying strikes risk catastrophic destruction and a large explosion. This exception is future work, not a change to BLOCK-002.

## Armor and equipment
**Decision (confirmed 2026-12-19):** Drone armor is a distinct family of Blockdrones items, separate from all ordinary player-wearable armor. Each material tier has its own drone-armor item identity, dedicated inventory icon and equipped shell appearance; never use a vanilla chestplate, helmet, leggings or boots as the drone armor item. Players may carry, craft and transfer drone armor, but cannot wear it in their own equipment slots. Drones equip it in their single specialized drone armor slot; vanilla humanoid armor cannot be inserted as drone armor. Borrowing vanilla armor durability/material values does not imply sharing the item or equipment system.

Seven custom armor items are included in the initial content scope: Leather Drone Armor, Chainmail Drone Armor, Copper Drone Armor, Iron Drone Armor, Gold Drone Armor, Diamond Drone Armor, Netherite Drone Armor. Crafting recipes deferred. The future sponge-based insulated armor form follows the same drone-only item/equipment distinction; its recipe and relationship to other tiers remain open.

The owner approved the [armor inventory sprite concept sheet](art/DRONE_ARMOR_ITEM_SPRITES.png) on 2026-12-19. Each of the seven implemented tiers has a separate 16×16 transparent PNG depicting a faction-neutral, hollow cubic protective frame. The eighth concept depicts future insulation. Equipped armor covers the edge wiring and leaves the eye, four LEDs and patches of circuitry exposed.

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

**Decision (2026-12-21):** Every drone has an integrated multifunctional emitter, not separately equippable lasers. The three drone-specific module families (Extraction, Agricultural and Combat) have seven material variants each and dedicated slots alongside the armor slot. See the canonical [laser specification](LASERS.md) and [BLOCK-007](../planning/BLOCK-007.md) for green harvesting, red placement (future), orange combat modes, instantaneous shots, eligibility, cooldowns, damage-equivalent module wear and actual item costs. No generic mineral charge or one-shot guarantee. Standard orange begins at 12 HP direct damage with terrain-only-impact explosions weaker than TNT; exact balance is tunable. This supersedes the earlier laser items and green placement concept.

One chest adds 18 real slots. Future equipment may include optics and utility items. Only implement slots and functionality needed for current work; unused planned capabilities do not justify speculative systems.

## Inventory and environmental consequences
- Real chest-like inventory, server-validated transfers and equipment access. No item creation or hidden supplies. Armor and tool-module state, including fractional wear, must survive save/load.
- [BLOCK-004](../planning/BLOCK-004.md) implements ordinary death blasts, including on water contact. An empty drone deals half an ordinary creeper's entity damage, rising to full damage with explosives. Consume contributing TNT first, then gunpowder, and drop remaining cargo after the blast. Nearby owners and drones are at risk. Terrain damage follows mob griefing. Flames are cosmetic. The server processes at most two drone blasts per tick.
- [Aquatic discharge and lightning overdrive](2026-12-18_DESIGN_DECISIONS.md#4-death-in-water-electrical-discharge) remain future work. Decide how the effects combine before implementing either.
- Expose current state to authorized GUI/debugging; do not invent a reason string unrelated to actual AI decisions.

## Initial testing
Validate entity collision, fuel consumption vs idle, armor effect and durability, ordinary death/water death, ownership, save/load, GUI synchronization and access controls. Test against the selected Minecraft APIs, on a dedicated server as well as a development client. All balancing values remain revisable after playtesting.
