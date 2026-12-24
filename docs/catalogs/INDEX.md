# Living design catalogs — initial inventory

This is a brainstorming index. Except for general owner intents described in the design documents, names and individual entries are candidates. It is not exhaustive and is not a task backlog. Expand individual catalogs with owner review before implementing their entries.

| Catalog | Candidate entries |
|---|---|
| Directives | See [living catalog](DIRECTIVES.md). First selected: [DEFEND_PLAYER](DEFEND_PLAYER.md), supported by IDLE. SURVEY supersedes EXPLORE; HARVEST is an action; no formal colony system. |
| Actions | Observe, navigate, break/harvest block, place block, collect/deposit/withdraw items, equip item, craft, smelt, burn fuel, fire laser, throw ender pearl, use potion, use fishing rod, communicate, delegate, repair |
| Facilities | Command center, drone factory, maintenance center, armory, warehouse, fuel depot, mine, forestry operation, charcoal plant, smelting center, mob farm, amethyst facility, military outpost, fortress, observation post, logistics hub, transit station, brewing/enchanting facility |
| Items and interactions | Chest, furnace fuel, spyglass, redstone, amethyst, ender pearl, fishing rod, potions, sponge, water bucket, hopper, TNT, gunpowder, obsidian, minecart/rail, armor, laser equipment |
| Formations | [Owner-approved shared formation library](../design/FORMATIONS.md): persistent player action codes HSQR (default), VSQR, ORB, VFRM, XFRM, SFL, POLE, HLIN, ARC, DIAM, CORR, DLTA, CROS, HELX, CUBE, PYRM and VORB; previously approved shared sphere, hollow sphere, hollow cube, dispersed cloud, wall and horizontal platform geometries remain available as future designs. Separate implementation tickets required. |
| Player control modes | [CHARIOT](CHARIOT.md) and [REMOTE_CONTROL](../design/REMOTE_CONTROL.md) are approved future designs, not implementation tickets; share the formation library and applicable squad actions. |
| Combat maneuvers | Direct engagement, flanking, concentrated fire, dispersal, coordinated retreat, evasive boost, cover construction, teleportation repositioning, terrain manipulation, invisibility, escort defense |
| Blueprints | Facility archetypes, XS/S/M/L/XL variants, upgrades, aerial structures, protected underwater structures, logistics corridors |

## Proposed entry template
- Stable identifier and human-readable name
- Status (intent/candidate/aspiration/open), priority and owner approval
- Purpose and inputs / prerequisites
- Expected behavior, outputs and completion criteria
- Costs, constraints, failure modes and recovery
- Dependencies and multiplayer implications
- Acceptance tests / test-world scenario
- References to decisions and related entries

For facilities, add schematic versions, dimensions, actual material bill, staffing, inputs/outputs, throughput, accessible storage/entrances, safety constraints and upgrade compatibility. For directives, add interruption/resumption and delegation semantics. For item interactions, verify exact Minecraft mechanics for non-player entities. For combat maneuvers, specify counterplay, resource consumption and test scenarios.
