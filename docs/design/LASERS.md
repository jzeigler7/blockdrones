# Universal laser system and tool modules

Owner decisions consolidated 2026-12-21. This is the canonical laser specification, superseding the earlier separate colored laser items, equipped orange laser, generic mineral-charge reserve and green placement laser descriptions. [BLOCK-007](../planning/BLOCK-007.md) is the first implementation slice. Distinguish approved mechanics from provisional balance and future capabilities.

## 1. Universal emitter and resource economy

All drones have one integrated multifunctional emitter; laser colors indicate the action, not interchangeable laser items. No separate laser equipment for each color, no research unlocks and no fungible mineral-energy pool. Flight fuel powers hover/activity as before. Firing uses the applicable module or real consumable; it does not consume extra furnace fuel. Power-off or exhaustion prevents laser actions. Overdrive is future work and will not bypass equipment/resource restrictions.

The owner's core principle is parity with the player's personal resource economy: preserve the correct tool type, material progression, harvesting eligibility and meaningful wear. A drone cannot successfully harvest diamond-bearing ore for its proper drops with a tool below the vanilla requirement, nor obsidian without a diamond-equivalent or better tool. Model these requirements against the exact selected Minecraft version and its real block/tool rules and loot tables, not a hand-maintained invented tier hierarchy. Gold is not a universally superior mining material.

For all active colors, turn the whole drone smoothly in yaw and pitch to align the eye with the actual beam. Choose each random deviation before turning. Follow the shorter yaw arc with a provisional maximum of 36 degrees per axis per server tick. Clients interpolate the synchronized poses between ticks. A beam waits for alignment, including after movement during the turn. Keep the one-block collision box.

Reject block targets touching the drone, including its support, and require air along the segment outside the body between lens and impact. Check each beam against current obstructions. A rejected trigger spends nothing. These checks do not protect nearby blocks from the splash of a legal shot.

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

Green turns first if needed and rechecks the path. On alignment a successful shot instantaneously breaks and harvests its targeted block. No mining-progress bar, sustained beam, hardness-driven per-block mining duration or material-dependent shot travel time. Module material controls eligible harvests, durability and time before the next shot; the effective tool class depends on the target block. An agricultural module supplies hoe-equivalent harvesting; tilling belongs to a later agriculture ticket.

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

During [TURRET escape](../catalogs/TURRET.md), a successful green cut starts one fifth of the listed cooldown, rounded up to whole ticks. Iron takes 4 ticks instead of 20. Changing directives leaves a running cooldown intact. Manual harvesting retains the table above. Wear and harvest eligibility are unchanged.

The bare-hand cooldown and numeric table are test defaults, not release balance. Use single shared green cooldown across module changes; define ties/selection for multiple eligible equipped families deterministically. Extraction starts with one durability equivalent per eligible pickaxe/axe harvest and one-third for shovel-equivalent harvest, reflecting three vs one primary crafting materials. Agricultural wear starts at one hoe-equivalent point for an eligible harvest. Retain fractional wear on the physical module, do not round it away, reset it on transfer, or create extra free operations. Calibrate these defaults as needed through tests. Green range starts at a bounded, tunable 8 blocks for isolated test scenarios; final range is open.

## 4. Orange — combat and targeted destruction

Entity hits deal direct damage. Terrain hits explode with mode-specific power. Cannon matches one ordinary TNT. Raycast from the actual emitter in the aimed direction; first valid collision wins. A direct entity hit is not also a terrain explosion. A terrain hit can cause normal bounded collateral entity damage and knockback where applicable. Respect actual armor, hit rules, terrain protection, mob griefing and multiplayer permissions. Friendly fire is mechanically possible; later AI must intelligently avoid unacceptable friendly risk. No through-wall firing; shots can hit intervening entities/terrain instead of their intended target.

Instantaneous beam travel after an aiming period. Accuracy decreases with distance; no guaranteed hits or magical homing. Maximum range is 32 blocks. Standard, Ring and Cluster aim for 0.5 seconds, Rapid aims for 0.25 seconds and Cannon charges for 5 seconds. Aim and cooldown may overlap, but every shot must satisfy its aim and cooldown preconditions. Cancel pending shots if the drone powers off, loses a usable module or no valid action remains. Bounded range, deterministic test hooks and tunable spread are required.

| Mode | Direct damage budget (HP) | Cooldown | Shot behavior |
| --- | ---: | ---: | --- |
| Standard | 24 | 5 s | Single beam |
| Rapid | 2.4 | 0.25 s | Single weaker beam |
| Cluster | 24 total | 5 s | Six 4 HP beams, 1–2 ticks apart |
| Cannon | 144 | 60 s | Single high-output beam with long charge |
| Ring | 24 per distinct target, 144 total | 60 s from last emission | One complete revolution in the configured plane |

These approved playtest starting values are intentionally tunable, not final balance. Standard should kill a normal, unequipped zombie with one direct hit. Armor can still save equipped targets. Respect vanilla damage timing/armor without accidentally granting six full-strength hits or silently replacing balance. Use a shared orange cooldown determined by the fired mode; switching between modes, equipment or menus must not bypass it.

### Module cost and terrain balance

Divide the mode's wear budget by the material's actual fully charged vanilla sword damage. Standard, Rapid and Cluster use their direct damage budgets. Cannon uses a provisional 192 HP equivalent for wear while retaining 144 HP direct damage. The increase from 144 to 192 approximates the measured increase from 52–54 to about 72 dirt blocks destroyed. An iron module therefore spends 4, 0.4, 4 and 32 durability per trigger respectively. Material affects capacity. Use the same shot strength for every eligible module.

Charge each action at emission, including misses. Cluster pays for the whole burst on the first beam. Ring pays for each beam separately. Keep fractional wear on the physical stack. There is no extra terrain surcharge, TNT item or fuel cost. A final paid Cluster burst can finish after consuming the last use. Reject insufficient durability before firing.

Standard, Rapid and the complete Cluster trigger should each remove less terrain than ordinary TNT in matched tests. Cannon now targets parity, superseding the original limit. Blast powers are 1.20, 0.50, 0.65 per Cluster impact and 4.0 respectively. These affect splash and knockback. Preserve mob griefing and owner permissions. Compare [actual craters](../planning/BLOCK-007.md#facing-and-staggered-fire) since materials, placement and random blast rays affect results.

After Cluster's normal aim, fire the first beam and start the shared cooldown. Choose a fresh 1–2 tick delay before each of the five remaining beams. Check the original aim point from the current drone position with fresh spread and collision for each beam. Apply terrain hits immediately. Combine confirmed direct hits per target at burst end for vanilla armor and hurt immunity. Interrupting the burst stops future shots and preserves the original wear and cooldown.

Each Cluster ray samples a disk with a radius of 0.16 blocks per block forward, up to 3.2 blocks off center at 20 blocks. Standard, Rapid and Cannon use 0.024. Ring uses evenly spaced directions in its configured plane. Rapid can repeat every five ticks because its aim and cooldown overlap. Tap the test key (default **V**) for one trigger or hold for continuous Rapid. Each repeat requests a fresh server-side sight ray and pays its own wear. Releasing the key cancels any unfinished repeat while preserving the initial tap. Menus, focus loss and loss of control stop held input. Holding the key in another mode sends only the initial trigger. A held repeat never resumes from a saved world.

### Ring

[Drone Ring Lab](../planning/BLOCK-009.md#drone-ring-lab) demonstrates a level sweep and a fitted sweep across three heights. The [dedicated tests](../planning/BLOCK-009.md#ring-investigation) also cover targets across chunk boundaries and a mid-sweep reload.

At the start of each manual or autonomous sweep, fit a plane through the eye using up to 12 nearest visible enemies from the same ten-block scan used by TURRET. Consider level shots and planes through enemy pairs. Try a consistent height above their feet for slopes and also try their centers. Score the predicted hits against their actual boxes at the configured beam spacing. Lock the selected basis for the sweep and preserve it on reload. Individual shots still trace real obstructions. Moving or widely scattered enemies can evade the sweep.

Open **Laser settings** in Creative while **IDLE** or open **TURRET settings** to set the number of individual shots (1–32,767, default 24), fallback yaw (0–359°) and tilt (0–90°) for sweeps without visible enemies. Yaw 0 faces south, 90 west, 180 north and 270 east. Tilt 0 is horizontal, 90 vertical. The heading defines a horizontal line in the plane. The other axis tilts upward. The plane passes through the current lens pivot. The sweep returns to its starting direction without duplicating the first beam.

The first six distinct direct contacts per revolution receive up to 24 HP each before armor. A single target cannot take repeated direct damage during one sweep. A saved sweep remembers these hits. The 144 HP limit applies to direct damage. Terrain power stays at 0.65 per impact and splash remains possible. Ring has a 60-second cooldown and no internal damage. Each beam spends 6 HP equivalent in wear, or 1 iron durability. A default 24-shot sweep spends 24 iron durability. Allow at most one emission per server tick and interpolate between sparse shots. Check the current path, loaded space and air gap for each beam. Skip blocked sectors without charging wear. Insufficient gear stops the sweep. Cooldown restarts on each actual emission. Use **V** in Creative for a manual sweep or allow Ring in [TURRET](../catalogs/TURRET.md).

### Recoil, docking and sound

The server applies recoil opposite the actual beam after spread, including misses. The physical distances below remain independent of direct damage tuning, target armor and wall material.

| Mode | Blocks per emitted beam |
| --- | ---: |
| Standard | 0.625 |
| Rapid | 0.0625 |
| Cluster | 0.1042 × 6, with each direction rolled separately |
| Ring | 0.1042 per beam |
| Cannon | 7.5 |

Overlapping kicks add as vectors. The drone moves on the emission tick with peak speed, then brakes over 13 further ticks. The client uses the actual collision-limited launch displacement to show the onset alongside the beam during position interpolation. Obstacles stop blocked movement. Remaining motion survives a save and reload. Green Harvest has no recoil.

Place a **Drone Tripod** and use the Drone Placer on its top face. Docking is automatic when the center of the drone's base rests on the top plate. The white plate tilts and turns with the base of the drone. At each emission the plate absorbs the entire kick. Lifting off, moving clear or removing the tripod ends support. Normal flight and outside forces still apply. A [Minecart with Tripod](../catalogs/TURRET.md#minecart-with-tripod) provides the same recoil protection while carrying a drone. Trace and aim from the current seat position after rail movement.

Each Cannon shot costs **2 HP** of internal damage, a playtest value that applies through armor and on a tripod. At 2 HP or less the drone declines the shot, including if its health drops during the charge. Refusal costs no health, wear or cooldown. This check covers recoil only. Nearby explosions can still be dangerous.

Ring and Cluster share the same spatial pulse. The other modes have distinct sounds. Each Cluster emission plays a separate pulse. During Cannon's five-second charge the chassis visibly vibrates and a kettle whistle rises in pitch and volume. Both follow the synchronized charge and stop on cancellation or firing. Visual shake leaves server aim and collisions unchanged.

## 5. Red tunnel sealing

The owner approved a limited placement action for [TURRET](../catalogs/TURRET.md). Green still creates normal drops. When passing the first opening it has cut, the drone can collect one nearby, unclaimed building block from that specific drop into cargo. A cancelled drop, full inventory or another pickup can prevent collection. Prefer the recovered material. Otherwise spend one common solid building block from cargo, such as dirt, cobblestone, stone, planks, concrete or bricks. Skip equipment, explosives, containers and customized stacks.

After the chassis passes and leaves an air gap, turn back toward the entrance. Red for tunnel sealing reaches eight blocks and needs a clear path, an empty destination, a sturdy adjacent face, owner permission, mob griefing and a successful placement event. Check for occupants. On success show a red beam with a low placement tone and consume exactly one block. Skip the seal if validation fails. This action has no recoil. General construction and manual red aiming remain outside scope.

### Squad use

[BLOCK-009](../planning/BLOCK-009.md) uses the same red placement checks for ground-supported walls. Only WALL draws. The owner selects ground within 64 blocks, including adjacent ground. Skip placements intersecting the owner. A builder can rise above the player for a clear downward shot. Red reaches up to 72 blocks from the lens pivot to allow the front rows to work from formation. A tap on WALL requests three columns. A stroke follows the selected footprint. A ground stroke is three blocks high. Drag upward from a ground anchor to draw a vertical rectangle. Each placement spends one eligible cargo block. For WALL prefer blast resistance, breaking ties with hardness. An assigned farm worker uses a real Agricultural module, its tier cooldown and one hoe-equivalent wear per mature harvest. A seed or crop from cargo pays for each successful replant. Tactical orange controls start aiming from formation in Survival. The 32-block beam range is measured from the drone. The separate V trigger is still Creative-only.

Hold STD, RAP, CLU or CAN for [rotating squad fire](../planning/BLOCK-009.md#drone-grove-lab). Sample the crosshair once per server tick. Update Standard, Rapid and Cluster aim while held. Each Cannon fixes its spread-adjusted point when charging begins, even for a moving entity or a block destroyed before emission. Release ends repeats. A committed Cannon charge or paid Cluster burst can finish. Keep the current first-collision, safety, wear and per-drone cooldown checks. Aim can overlap the end of cooldown. RING remains single-use per press.

[RCLW](../planning/BLOCK-009.md#drone-crew-lab) deconstructs wall cells using green, with ordinary first-hit checks, owner permission, module wear, tier cooldowns and vanilla drops. Up to eight cutters start with individual cooldowns. [Additional taps](../planning/BLOCK-009.md#repeat-orders) can bring the crew to 16. [Large walls](../planning/BLOCK-009.md#drone-wide-lab) use staggered collection as individual columns clear. [Finished cutters](../planning/BLOCK-009.md#cleanup-decisions) gather drops from across the wall while other drones keep cutting. They prefer unclaimed stacks and can take over a visible stack when much closer. A pinned cutter can detour around teammates. Collectors keep short detours as drops fall and wait for the pickup delay when an item is already in reach. Workers physically retrieve items from a shared list before returning to formation. No direct refund is issued.

Repeated taps can add LOG workers beside the trunk or FARM_CROPS workers on separate beds. Each uses its own tools and cargo. LOG uses green with Extraction axe wear on exposed trunk and branch logs. In the opened trunk only, allow contact cuts from a cell the worker has already cleared of wood. Keep the first-hit test. Use Agricultural hoe wear on leaves where available and bare-hand yield otherwise. LOG alone uses a two to five tick cooldown on foliage with a hoe or ten ticks without one. Sweep toward the next leaf during cooldown, limiting the turn to 12 degrees per axis per tick. PLNT and FARM_CROPS use paid red placement and white fertilization. Bone meal comes from worker cargo and uses vanilla growth rolls and events. Aim the lens at the bed or sapling before placing or fertilizing. FARM_CROPS finishes replanting its batch before repeating growth and harvest on the last bed. [Shared fields](../planning/BLOCK-009.md#harvest-and-flight-behavior) overlap cutting and collection, then assign beds to drones carrying the required seed. [Blocked planters](../planning/BLOCK-009.md#farming-and-cannon-investigation) retain the bed and seed while seeking a clear angle. Waiting workers clear the planting lane.

## 6. Other colors

| Color | Role | Resource / constraint |
| --- | --- | --- |
| Blue | Inventory/logistics | ARMR swaps real armor between a FOLLOW carrier and its owner within eight blocks and with a clear beam. No extra item cost per pulse. Other logistics remain future work. |
| Yellow (gold) | Direct communication/delegation | Proximity and line of sight; obey future command permissions, no automatic faction-wide telemetry. |
| Purple | Allegiance conversion | Exceptional and extremely difficult to obtain/use; hierarchy conversion is a desired direction, specific acquisition, cost, consent/permissions and rules unresolved. |
| Black | Ignition | Flint-and-steel-equivalent real resource/durability; exact provision/module interaction unresolved. |
| White | Fertilization | Implemented for new crops and saplings in [BLOCK-009](../planning/BLOCK-009.md#drone-grove-lab). |

These roles replace earlier proposals for green placement and individual colored weapon items. Yellow, purple and black remain future work.

## 7. Testing and architecture

Separate shared laser mechanics, module/equipment resource accounting, rendering, and future autonomous targeting/directives. Server validates target geometry, power, ownership/permissions, cooldown, resource eligibility and wear; sends only necessary synchronized beam/impact/state data to clients. Preserve the existing one-block chassis, faction lights, armor, death blasts, inventory and menu behavior. Debug signals describe real outcomes; no false danger indicator, no client-only damage, no visual-only action, no hidden world knowledge or unbounded scanning.

Use actual game tests, client visual playback and owner-accessible prepared test worlds. See [BLOCK-007](../planning/BLOCK-007.md) for scope and acceptance criteria.
