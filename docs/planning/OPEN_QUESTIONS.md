# Open design decisions

Do not confuse a reversible test default with permanent balance. Ask the owner only for significant decisions that block the approved work.

## Bootstrap
- The owner approved the [technology stack and development workflow](../technical/DEVELOPMENT.md) on 2026-12-18.
- The owner authorized publishing through BLOCK-004 and specifically authorized the BLOCK-007 planning-document commit. Future implementation commit and remote policy remains open; documentation approval is not blanket code-publishing permission.

## Personal Guardian — resolve when relevant
- [BLOCK-002](BLOCK-002.md) uses immediate falling, manual restart and furnace ticks for testing. Revisit acceleration, burn rates, safe landing, automatic wake and owner logout/death/portal behavior after playtesting.
- Playtest health, movement, 32-block perception starting range, 18/36-slot inventories, armor scaling, laser accuracy/damage/range/cooldown and equipment durability. Use the [canonical laser playtest defaults](../design/LASERS.md) and [BLOCK-007](BLOCK-007.md), not a fresh design exercise. The module families, material eligibility, instant harvesting, orange impact distinction, damage-equivalent wear and no additional terrain surcharge are settled.
- Exact water contacts, rain exposure geometry, waterlogging, biological status-effect matrix and sponge mechanics. [Direct rain lethality, insulation, aquatic discharge and overdrive](../design/2026-12-18_DESIGN_DECISIONS.md) are approved directions. Overdrive is now approved as permanent and fuel-independent, with catastrophic destruction as a possible lightning-acquisition outcome; acquisition odds, manual overdrive shutdown and how the special blasts/discharge interact with [ordinary blasts](BLOCK-004.md) remain open. Field-test blast strength, drop rules and chain timing.
- Threat proximity and neutral/aggravated mob rules, engagement limit, survival policies/defaults, group perception/assignment sharing, friendly blast mitigation.
- [BLOCK-003](BLOCK-003.md) limits both menus to owners and inventory transfers to the nearby drone menu. Future decisions include reporting unloaded drones, remote power delivery when unloaded, map discovery rules, and which status fields to add as capabilities arrive.
- Placement/use of additional inventory items, weapon break fallback and diagnostic policies.

## Future player control modes — approved direction, open technical details

- [CHARIOT](../catalogs/CHARIOT.md): physical moving-surface collision/support implementation, pilot station interface, preset geometry and downsizing, acceleration/braking and passenger-aware navigation, moving tripod support, unmanned/deactivation/persistence behavior. Approved: horizontal deck, slowest participating drone speed, no extra passenger fuel cost, structural drones not firing, replacement station without automatic catch/rescue.
- [REMOTE_CONTROL](../design/REMOTE_CONTROL.md): camera/input and real drone inventory UX, bounded simulation across dimensions, lifecycle cleanup and reconnect, transfer selection/radius and disposition of old primary. Approved: local GUI entry, unlimited and cross-dimensional connection regardless of obstacles, vulnerable human with paused hunger, human damage/primary destruction/fuel exhaustion immediately disconnect, independent human/remote squads, manual nearby transfer, remote followers become IDLE. Do not reopen these decisions as technical shortcuts.
- [Shared formations](../design/FORMATIONS.md): exact slot algorithms, small/partial/overflow behavior, safe spacing bounds, orbit speed, orientation UI/axes, optional command-origin anchors, remote preference handling, transition/replanning and performance. Approved: seventeen named persistent player formation codes with HSQR as the default, player-specific preference persistence through dismissal/recruitment and logoff, existing action-console selection, temporary overrides returning to the saved preset, six additional prior shared geometries, spacing and independent rotation, pilot-aligned remote forms, horizontal chariot support and fluid obstacle regrouping. No separate RANK action, custom schematics or formation-exclusive combat moves initially.

## Future systems — not bootstrap blockers
- Manufacturing/armor/module crafting recipes, maintenance and repairs. Module primary-material cost examples are provisional; actual themed recipes and netherite upgrade/enchanting/repair paths remain open. [BLOCK-005](BLOCK-005.md) uses vanilla chestplate durability and provisional wear, with no repair or enchantment system.
- Representation and failure rules of additional directives; command permissions, succession, reported subordinate status and ownership on player death. [Physical written reports and optional military/fuel redstone alarms](../design/DOMAIN_MODEL.md#5-knowledge-and-communication) are approved; format, timing, delivery, routing, alarm thresholds, signal/reset behavior, chunk activity, and player-facing visibility remain open. No automatic omniscient facility telemetry or dedicated group-intelligence tier.
- Facility blueprint formats, capture and repair details, upgrade costs, economic forecasts, reservations and authorized transfer protocols.
- Population and autonomous faction starting conditions; influence overlap; Nether traversal.
- Scale benchmarks/hardware/density, managed chunk loading, persistence migration, owner-offline rules.
- Machine learning algorithms and training environment. Diplomacy, historical chronicles, other-mod compatibility, extensive configuration and dimensional conquest are low priority.

Settled: project name Blockdrones; first playable milestone Personal Guardian (DEFEND_PLAYER); one faction per player, no collaborative governance or rebellion; one universal drone type, flexible hierarchy and no formal occupation/colony requirement. Consult the domain model and guardian specs rather than reopening these decisions.
