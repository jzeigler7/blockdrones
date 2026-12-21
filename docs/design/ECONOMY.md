# Economy and infrastructure

## Manufacturing and maintenance
Intent: the first drone requires a diverse collection of resources, meaningful labor and exploration. Furnace and chest are intended components representing energy and storage. Candidate ingredients include redstone, a custom microchip, spyglass, iron block, amethyst, wood and stone. Recipe and crafting process are open. Amethyst geodes should be economically important.

All vanilla furnace fuel items should power ordinary drones. The approved future [permanent overdrive](2026-12-18_DESIGN_DECISIONS.md#5-lightning-induced-overdrive) is a rare, hazardous-to-acquire exception that consumes no fuel. Coal and charcoal are key; autonomous forestry, wood harvesting, charcoal smelting and distribution form a plausible renewable supply chain. Lava harvesting is a candidate. Initial power behavior is specified in DRONE_ENTITY.md: hover consumes fuel, shutdown does not, acceleration increases consumption, exhaustion restores gravity. Exact fuel costs remain open. Do not assume free travel or fuel production.

Equipment should have material tiers and durability; drone health should be restorable, potentially at maintenance centers. The [approved laser and tool-module design](LASERS.md) replaces individual laser items with an innate emitter and custom Extraction, Agricultural and Combat modules at seven vanilla-equivalent material tiers. Mining eligibility, durability and combat lifetime damage capacity follow actual player tool economics; higher tiers do not inherently make a standard orange shot stronger. Green harvesting is instantaneous with tier-dependent cooldown. There is no generic mineral energy pool. Initial specialized armor items are leather, chainmail, copper, iron, gold, diamond and netherite, as specified in DRONE_ENTITY.md. Module recipes, repair, enchanting and brewing require further design.

## Physical facilities
A civilization should construct, staff, operate, upgrade, defend and capture physical structures. Candidate five-tier capacity system: XS, S, M, L, XL. Upgrades entail builders modifying the actual structure, expanding rooms and capacity, and using real materials. Capture may involve replacing personnel; capture criteria and ownership transitions are open.

Facilities can be distributed across terrain with wilderness between them; consider aerial bases, dry underwater fortresses made accessible using sponges, rail/minecart transit tubes and transportation corridors. These are candidate infrastructure designs, not approved blueprint specifications.

Specialized facility types should emerge from needs, not arbitrary unlocks. See catalog. Automatic hostile mob farms (e.g., skeletons/endermen) should be a long-term capability; drones construct, supply and defend them, with vanilla mechanics operating wherever feasible. Facility schematic libraries may be generated with AI during development and validated in Minecraft (candidate approach).

## Logistics and economic intelligence
Intent: resources physically exist in inventories and storage. Factions use couriers and supply chains between sites. Track supply, stock, consumption, production and shortages. Reallocate personnel/facilities when demand exceeds capacity or surpluses arise. Forecast future demand from sector growth and anticipate dependencies: expanding a mine may require more workers, equipment, building materials and increased production elsewhere.

Candidate technical concepts: production dependency graphs, inventory reservations, strategic reserves, demand forecasts, transport costs, planning horizons and resource accounting. Do not invent resources to satisfy a plan or grant unobserved enemy information.

## Growth and balance
Initial manufacturing should be slow enough to require exploration and labor. Established factions may grow much faster than individual players. Population-growth constraints are deliberately deferred; investigate natural resource, energy, logistics and maintenance constraints before defining gameplay caps. Technical population limits are separate.

The player is intended to survive hostile civilizations through avoiding detection and building their own drones. Water defenses and possible concealment equipment are additional options. Difficulty tuning and terrain-destruction policies remain open; avoid silently imposing extra settings beyond the explicitly desired worldgen faction option.
