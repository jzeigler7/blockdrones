# Universal laser system and tool modules

Owner decisions consolidated 2026-12-21. This is the canonical laser specification, superseding the earlier separate colored laser items, equipped orange laser, generic mineral-charge reserve and green placement laser descriptions. [BLOCK-007](../planning/BLOCK-007.md) is the first implementation slice. Distinguish approved mechanics from provisional balance and future capabilities.

## 1. Universal emitter and resource economy

All drones have one integrated multifunctional emitter; laser colors indicate the action, not interchangeable laser items. No separate laser equipment for each color, no research unlocks and no fungible mineral-energy pool. Flight fuel powers hover/activity as before. Firing uses the applicable module or real consumable; it does not consume extra furnace fuel. Power-off or exhaustion prevents laser actions. Overdrive is future work and will not bypass equipment/resource restrictions.

The owner's core principle is parity with the player's personal resource economy: preserve the correct tool type, material progression, harvesting eligibility and meaningful wear. A drone cannot successfully harvest diamond-bearing ore for its proper drops with a tool below the vanilla requirement, nor obsidian without a diamond-equivalent or better tool. Model these requirements against the exact selected Minecraft version and its real block/tool rules and loot tables, not a hand-maintained invented tier hierarchy. Gold is not a universally superior mining material.

Drones can also use legitimate vanilla items independently of lasers (e.g. potions, TNT, ender pearls and redstone); do not funnel all world interaction through the emitter.

## 2. Drone-specific tool modules

The owner chose three families of custom drone-only items instead of literal player tools. They are material-specific substrates for the emitter, not laser weapons of different colors.

| Family | Vanilla analogue | Purpose |
| --- | --- | --- |
| Extraction Module | Pickaxe, axe, shovel | Mine, chop, excavate and harvest appropriate blocks. |
| Agricultural Module | Hoe | Harvest hoe-appropriate blocks; future tilling and agriculture. |
| Combat Module | Sword | Supply damage-equivalent durability to the orange laser. |

Each family has wooden, stone, copper, iron, golden, diamond and netherite variants: 21 items total. Actual tier properties and durability derive from their corresponding vanilla tools in the selected version. Preserve gold's actual harvest limits and durability; do not invent superior output for scarce minerals. Modules are non-stackable equipment; players can carry and transfer them but they are not player-wieldable substitute tools.

Starting equipment arrangement: one dedicated slot per module family alongside the existing separate armor slot, with ordinary cargo space for spares. Actual item stack determines effects; a module in cargo is not simultaneously equipped. Automatic selection and replacement are desired later, not required in BLOCK-007. Manual equipment changes are permitted. Persist wear (including fractional wear), equipment and relevant laser cooldown/charge state across saves and restarts. Preserve inventory transfer and ownership protections.

Recipes: economic parity is the requirement; plausible starting primary material counts are three for extraction, two for agricultural, two for combat, analogous to player equipment. The final themed recipes, netherite upgrade path, recipes for secondary components, repair and crafting automation are deferred. Do not implement unapproved recipes in BLOCK-007; Creative access is required for playtesting.

Enchantments: support equivalent vanilla enchantment economics when implemented (e.g. Silk Touch/Fortune for mining, Unbreaking/Mending and appropriate combat effects). Do not assume they work for a custom item or nonplayer entity without implementing and testing them. Future laser-specific effects include Homing/Flame, cluster harvesting and Multitasker placement. Exact implementation and tiers remain open; do not add enchantment systems in BLOCK-007.

## 3. Green — harvesting

A successful shot instantaneously breaks and harvests its targeted block. No mining-progress bar, sustained beam, hardness-driven per-block mining duration or material-dependent shot travel time. Module material controls eligible harvests, durability and time before the next shot; the effective tool class depends on the target block. An agricultural module supplies hoe-equivalent harvesting; tilling belongs to a later agriculture ticket.

Respect real block eligibility, correct tool classes, unbreakable blocks, legal world edits, actual loot and item collection. No through-wall harvest or remote inventory teleports. Default to rejecting an ineligible attempt without producing loot or deleting the target; failed target validation must not create resources. Use actual drops (including vanilla behavior for ores); normal cargo collection/transport is separate unless already implemented. For eligible bare-hand harvests, the emitter can act with player bare-hand-equivalent eligibility, slower cooldown, no module wear and correct drops, allowing the first wood resources to be acquired. No separate fallback that circumvents progression. If the equipped tool breaks, do not continue using its effects or bypass eligibility.

Provisional cooldowns (seconds after firing, independent of block hardness):

| Equipped material | Cooldown |
| --- | ---: |
| None (bare-hand-equivalent) | 2.50 |
| Wood | 2.00 |
| Stone | 1.50 |
| Copper | 1.25 |
| Iron | 1.00 |
| Gold | 0.40 |
| Diamond | 0.75 |
| Netherite | 0.60 |

The bare-hand cooldown and numeric table are test defaults, not release balance. Use single shared green cooldown across module changes; define ties/selection for multiple eligible equipped families deterministically. Extraction starts with one durability equivalent per eligible pickaxe/axe harvest and one-third for shovel-equivalent harvest, reflecting three vs one primary crafting materials. Agricultural wear starts at one hoe-equivalent point for an eligible harvest. Retain fractional wear on the physical module, do not round it away, reset it on transfer, or create extra free operations. Calibrate these defaults as needed through tests. Green range starts at a bounded, tunable 8 blocks for isolated test scenarios; final range is open.

## 4. Orange — combat and targeted destruction

The owner approved direct damage on entity impact and a weaker-than-TNT explosion on terrain impact. Raycast from the actual emitter in the aimed direction; first valid collision wins. A direct entity hit is not also a terrain explosion. A terrain hit can cause normal bounded collateral entity damage and knockback where applicable. Respect actual armor, hit rules, terrain protection, mob griefing and multiplayer permissions. Friendly fire is mechanically possible; later AI must intelligently avoid unacceptable friendly risk. No through-wall firing; shots can hit intervening entities/terrain instead of their intended target.

Instantaneous beam travel after an aiming period. Accuracy decreases with distance; no guaranteed hits or magical homing. Use provisional 32-block maximum range, 0.5-second ordinary aiming time and 5-second Cannon charging time. Aim and cooldown may overlap, but every shot must satisfy its aim and cooldown preconditions. Cancel pending shots if the drone powers off, loses a usable module or no valid action remains. Bounded range, deterministic test hooks and tunable spread are required.

| Mode | Direct damage budget (HP) | Cooldown | Shot behavior |
| --- | ---: | ---: | --- |
| Standard | 12 | 5 s | Single beam |
| Rapid | 1.2 | 0.5 s | Single weaker beam |
| Cluster | 12 total | 5 s | Six deviated beams, each one-sixth of the standard budget |
| Cannon | 144 | 60 s | Single high-output beam with long charge |

These approved playtest starting values are intentionally tunable, not final balance. Standard aims for two hits against an ordinary 20-HP unarmored target rather than the superseded one-shot guardian plan. Respect vanilla damage timing/armor without accidentally granting six full-strength hits or silently replacing balance. Use a shared orange cooldown determined by the fired mode; switching between modes, equipment or menus must not bypass it.

Combat-module durability cost is proportional to the theoretical raw damage budget of the fired shot divided by the vanilla sword's ordinary fully charged base damage for that material. For illustrative iron sword damage 6 HP, a standard shot costs 2 durability; rapid 0.2, cluster 2 combined, cannon 24. Use actual version-specific values; do not hard-code guessed sword attributes. All material variants support the same firing modes and damage defaults when sufficient durability is available; material affects lifetime economic capacity, not ordinary shot strength. Charge the module on firing regardless of a miss, armor reduction or target count; do not charge on rejected requests. Consume all required wear atomically or do not fire. Store fractional wear on the item stack and handle breaking/last-use behavior without free shots; quantify any representational rounding and ensure it cannot be exploited. No extra fuel/charge resource.

Terrain damage has **no additional** economic cost beyond the same standard combat-module wear. Distinct modes may vary terrain effect, but output does not linearly scale blast radius. Starting balance: limit every single trigger (including the combined cluster and Cannon) to less terrain-destructive effect than ordinary vanilla TNT in comparable test terrain. TNT remains preferable for significant demolition and when conserving mineral-derived module durability. Confirm this comparatively with Minecraft tests, do not add a custom mineral surcharge or implement a new TNT mechanic. Exact blast strengths and shape remain tuning variables; apply the existing world's terrain permissions, avoid double accounting, and bound total blast work. Measure damage/crater results rather than assuming an explosion parameter establishes parity.

## 5. Other colors (approved direction, future tickets)

| Color | Role | Resource / constraint |
| --- | --- | --- |
| Red | Block placement/construction | Actual carried blocks; valid placement, no free midair construction. |
| Blue | Inventory/logistics | Actual transfers to/from legitimate inventories or nearby drones, close proximity and line of sight, no material creation or cost per pulse. |
| Yellow (gold) | Direct communication/delegation | Proximity and line of sight; obey future command permissions, no automatic faction-wide telemetry. |
| Purple | Allegiance conversion | Exceptional and extremely difficult to obtain/use; hierarchy conversion is a desired direction, specific acquisition, cost, consent/permissions and rules unresolved. |
| Black | Ignition | Flint-and-steel-equivalent real resource/durability; exact provision/module interaction unresolved. |
| White | Fertilization | Real bone meal, with valid vanilla fertilization behavior. |

These roles replace earlier proposals for green placement and individual colored weapon items. The above does not authorize implementation now; different colors need consistent visual/audio cues when their actions are implemented.

## 6. Testing and architecture

Separate shared laser mechanics, module/equipment resource accounting, rendering, and future autonomous targeting/directives. Server validates target geometry, power, ownership/permissions, cooldown, resource eligibility and wear; sends only necessary synchronized beam/impact/state data to clients. Preserve the existing one-block chassis, faction lights, armor, death blasts, inventory and menu behavior. Debug signals describe real outcomes; no false danger indicator, no client-only damage, no visual-only action, no hidden world knowledge or unbounded scanning.

Use actual game tests, client visual playback and owner-accessible prepared test worlds. See [BLOCK-007](../planning/BLOCK-007.md) for scope and acceptance criteria.
