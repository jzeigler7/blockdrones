# Design decisions and brainstorming — 2026-12-18

Owner review: 2026-12-18, with sections 5 and 8 amended on 2026-12-19 after further owner discussion in ChatGPT. The owner explicitly confirmed the inclusion of lightning-induced overdrive, sponge-based insulated armor, electrical discharge on death in water, naturally emergent cross-dimensional operations, and customizable enchantment libraries. This is a design record for future work, **not authorization to implement a new ticket or expand the Personal Guardian milestone**. The existing `AGENTS.md`, roadmap, approved current ticket, and owner approval process still apply.

Status terminology: **Decision** is approved direction or a requirement. **Candidate** is a possible way to satisfy a decision, not a committed mechanism. **Open** requires further owner review or playtesting. Numerical examples are provisional, not balance requirements. This dated record is newer than the initial design documents; where this record expressly resolves a previous open design question, use that decision when the relevant ticket is approved. Integrate the relevant sections into canonical design documents at a future documentation checkpoint.

## 1. Resource-driven progression and vanilla-first agency

**Decision:** Do not introduce an artificial research tree, skill unlock system, research timer, or research institute as a progression gate. The owner reconsidered the research proposal and rejected it. Drones' abilities should be limited principally by the materials, equipment, fuel, infrastructure and information legitimately available to them, not by arbitrary locked capabilities.

- A drone may understand an available interaction without having discovered a particular target, location, route or resource. Shared observations and remembered knowledge are distinct from artificially gated skills.
- Use existing Minecraft rules and resources wherever possible; custom mechanics are appropriate where the drone fantasy requires them (e.g. equipment, insulation, overdrive).
- Respect vanilla-like block placement constraints: place against valid existing block faces or otherwise obey legitimate item placement rules; no unsupported midair emergency construction or free material.
- Drones do not consult hidden world information merely because it is available in the game engine. AI perception, communication, resource acquisition and movement must remain grounded and physically meaningful.
- No research institute/skill courier/technology queue is approved. An intelligence center, archives of world knowledge, and physical communication or courier mechanisms remain separate possible future designs, not prerequisites or authorized work.

## 2. Water, rain and emergency survival

**Decision:** Direct rain exposure is instantly lethal to an unprotected drone, comparable to lethal water contact. This resolves rain lethality in the initial entity specification. Ordinary armor does not grant water immunity; functional insulated armor is the approved future exception.

**Decision:** Drones should have player-comparable weather awareness, not magical forecasting. In particular, they must not read the hidden rain countdown or receive an artificially generated early forecast. A legitimate visible change of sky or environmental appearance can trigger an emergency rain response.

- When a drone perceives the onset of rain, interrupt ordinary operations to seek shelter: enter an accessible facility or cave, descend toward known cover, excavate or construct valid shelter when actually feasible, and shelter until safe to resume. A flying drone caught in open air may be unable to survive. Do not teleport, conjure shelter, or make rain harmless merely to save the AI.
- Emergency rain procedures should interact with the existing directive interruption/resumption and survival systems. Covered corridors, roofs, nearby shelters, low-altitude routes, and settlement in rainless biomes are emergent architectural/operational incentives, not mandatory scripts.
- Vanilla sleeping can clear storms when game rules and participating players permit; no new weather-control or forecasting technology was approved.
- **Open:** Exact legitimate onset cue and timing in the selected Minecraft version; how to model visible sky darkening without granting hidden weather knowledge; direct exposure geometry and overhangs, snow, waterlogged blocks, splash effects, and emergency response thresholds. Sky darkening may provide very little warning; verify using actual selected-version behavior. Rain lethality itself is not open.

## 3. Aquatic operations and sponge-based insulated armor

**Decision:** Introduce sponge-based insulated drone armor as a future equipment upgrade enabling water immunity while functional. Oceans, rivers, ocean monuments and access to sponges should thereby gain strategic significance. Preserve water lethality for ordinary drones.

- Sponge should remain a valuable vanilla resource: monument exploration and elder guardian loot are its natural sources; wet sponges are reusable after drying. The owner wants expensive insulation relative to the total sponge supply; **eight sponges per armor piece** is an initial candidate, not a finalized recipe.
- Insulation should impose meaningful tradeoffs. Candidate: protection against ordinary damage is substantially reduced (roughly half as an initial illustration), and/or durability is reduced. Insulation ceasing to function underwater would expose the drone to its normal lethal water vulnerability; exact armor failure/repair handling is open.
- Potential access paths for a faction with no insulated drones or sponges: displace water with ordinary blocks and excavate sealed dry access, approach beneath a monument via dry tunnels, obtain sponge via a human player/trade, or expend drones in risky aquatic engagements. None is a requirement to implement a scripted monument raid procedure.
- Previously acquired sponges can facilitate later drainage and recovery; preserve actual blocks, storage, travel and drying mechanics. Verify vanilla loot conditions and mob AI for the selected version: custom drone kills may need an explicit policy for legitimate loot; Guardians' hostility to drones cannot be assumed without compatibility testing.
- Fully underwater facilities and water-separated territories should be feasible and exceptionally defensible against ordinary drones, with construction, access, resource distribution, insulation investment and counterplay as tradeoffs. Do not grant a facility artificial immunity merely because it is underwater.

**Open:** Insulation upgrade recipe and application to armor tiers; durability, repair and enchantment interactions; water contact detection, protection against rain versus immersion, and balance/access to the first sponges. The design intent is for intact insulated armor to remove the drone's water vulnerability; exact implementation and numerical balance need owner review.

## 4. Death in water: electrical discharge

**Decision:** A drone destroyed in water produces a powerful fictional electrical discharge that substantially damages or potentially kills nearby creatures in the surrounding water. This is in addition to the existing approved direction that drone deaths produce explosions; the exact interaction between those effects is not settled. The owner specifically wants immersion death to have extraordinary consequences and permits the possibility of self-sacrificial drones clearing aquatic hostiles.

- This is a game mechanic, not a simulation of real electrical safety.
- Candidate safeguards: a bounded radius, affect connected water rather than unrelated bodies separated by solid barriers, friendly fire, distance-dependent damage, and appropriate insulation interaction. Prevent uncontrolled chain reactions or cheap expendable drones trivially dominating aquatic combat.
- **Open:** Radius, magnitude/lethality, falloff, affected entity types (including friendly drones), tissue/armor/insulation interaction, terrain damage, chain reactions, inventory drops, and whether a rain death has any discharge at all (the approved discharge is specifically death in water). Decide whether ordinary death explosion and electrical discharge are separate effects or a combined event to avoid accidental double counting.

## 5. Lightning-induced overdrive

**Decision (amended 2026-12-19):** Include a rare, permanent, self-sustaining overdriven drone state obtained through lightning, in the spirit of a charged creeper but with Blockdrones' own mechanics. Overdrive must be difficult and risky to acquire; it is not a guaranteed upgrade. A qualifying lightning strike on an ordinary drone can permanently transform it or catastrophically destroy it in a very large explosion. This newly approved acquisition hazard is distinct from the enhanced explosion when an already-overdriven drone dies.

- **Decision:** An overdriven drone consumes no fuel and cannot run out of power through fuel exhaustion. Its overdrive is permanent until destruction; there is no expiry or routine recharging requirement. This supersedes the earlier prohibition on infinite fuel for overdrive specifically. Ordinary drones still require real fuel, and overdrive does not waive unrelated resource, equipment, perception or world-interaction constraints.
- Potential additional benefits: higher flight and tool throughput, enhanced combat capabilities, reduced weapon/tool cooldowns, possibly increased in-game decision-making opportunity. Exact benefits, values and which systems are affected are open; no free actions or unbounded CPU use.
- **Decision:** Catastrophic failure instantly destroys the struck drone and produces an exceptionally powerful in-game explosion, materially more destructive than an ordinary drone death blast. Deliberate acquisition therefore risks nearby drones, structures and other assets. Exact blast strength, terrain effects, fire, friendly damage, drops and interaction with ordinary death blasts are open; avoid double-counting.
- **Candidate playtest outcome distribution per qualifying strike:** 10% successful permanent overdrive; 70% catastrophic destruction; 20% survival without transformation (eligible for a future attempt). The existence of the success/destruction risk is approved; these percentages and the no-transformation outcome are provisional, not settled balance. If repeat attempts are independent under this example distribution, expect seven destroyed ordinary drones per overdriven drone obtained. Whether armor, insulation or a specific charging setup influences the odds remains open.
- Overdriven drones could be particularly valuable in military formations and also in mining, construction, logistics and other civilian work. Isolated, reinforced experimental facilities and economically rational decisions about risking drones are emergent incentives, not required scripted AI or new tickets.
- **Decision:** Death of an already-overdriven drone should produce a substantially more destructive, potentially incendiary explosion than an ordinary drone. Exact magnitude, terrain effects, fire, friendly damage and chain reactions are open.
- Candidate acquisition: protected standby or charging bays beneath/near an exposed vanilla lightning rod, potentially a copper block as part of a deliberately designed mod interaction; idle time and unpredictable thunderstorms are opportunity costs. Vanilla copper does not automatically conduct lightning charge into a drone; if required, implement a clearly defined charging interaction on top of real vanilla events, not an assumed vanilla mechanic. Direct strikes and legitimate shelter interactions also need evaluation.
- Vanilla Channeling tridents can call lightning onto rods during thunderstorms. Their acquisition through drowned, trial-chamber loot, enchanting, enchanted books, or trade suggests emergent economic and logistical opportunities. Verify selected-version behavior and balance repeat charging; avoid inventing free lightning or artificial research unlocks.
- A lightning charging station/complex is a candidate facility archetype, not a construction ticket.
- **Decision:** Overdrive is visible through the four independent, rapidly and continuously randomized front LEDs (section 8). The eye and exposed circuitry retain the drone's faction hue. Fuel exhaustion cannot override this display because overdriven drones do not consume fuel.
- **Open:** Exact lightning qualification/protected charging configuration and distance/contact conditions; rain immunity while charging (do not arbitrarily bypass rain lethality); manual shutdown behavior for overdriven drones; repeat strikes on an already-overdriven drone; exact probabilities and stat modifiers; charging cost/cooldown/armor effects; explosion interactions with aquatic and ordinary death. Do not implement any of these future mechanics before the relevant ticket is approved.

## 6. Cross-dimensional travel, logistics and warfare

**Decision:** Cross-dimensional logistics and warfare should emerge from the world and the general action/AI systems, rather than be a special scripted technology tree, action sequence or separate artificial gameplay mode. Drones and factions should eventually be able to exploit legitimate vanilla portal construction, travel and the Nether's environment when they possess what is required.

- The Nether's 8:1 horizontal coordinate relationship with the Overworld can make portal routes much more efficient over long distances. Real portal linking, reachable terrain, remembered destinations, fuel, materials, actual physical portal transitions and incomplete information must still govern navigation.
- Emergent use cases include retreat from a cornered situation by constructing a portal with available obsidian and ignition equipment; temporarily securing an exit or obstructing pursuit; expeditions and invasions approaching via Nether portal routes; defensive Nether counterparts to important Overworld positions; trade, reinforcements and industrial supply routes.
- Nether environmental differences matter naturally: no ordinary placed water or rainfall, so water-based attacks cannot serve as the usual threat or tactic; lava, fire, hazardous terrain and hostile mobs remain relevant. Abundant lava can supply actual furnace fuel, while ancient debris/netherite and fortress exploration motivate expeditions. Vanilla dimension-specific interactions (e.g. exploding beds) may create additional opportunities if drones eventually support the relevant generic item interactions.
- Do not give drones knowledge of the far side of unexplored portals, guarantee any chosen destination, or hardcode a high-level invasion behavior before the constituent navigation, planning, construction, perception and combat capabilities are authorized.
- **Open:** Portal construction and safe traversal, destination linkage and dimension-aware knowledge, routing and communication, chunk activity, exceptional travel cases, controlling/capturing portals and facilities, and counterplay. Apply existing performance and multiplayer constraints.

## 7. Enchantment libraries and functional architecture

**Decision:** Include libraries as beautiful, customizable, physically functional enchantment facilities. The owner wants sprawling, visually appealing science-fiction-inspired interiors: multiple rooms, shelves, enchanting stations, attractive lighting, and structures whose aesthetic features have mechanical purpose where possible. Libraries are specifically for enchantments, not skill research.

- Vanilla regular bookshelves provide enchanting power within legitimate placement rules (capped at fifteen effective shelves per table); more tables increase throughput, not an arbitrary higher power per table. Chiseled bookshelves hold actual books, including enchanted books, and do not boost enchanting power themselves. Verify exact mechanics in the selected version.
- Candidate functional zones: enchanting stations, physical enchanted-book shelves, anvil/repair and application stations, grindstones, storage of lapis/books/equipment, receiving/distribution areas, and potentially villager trading interfaces. Enchanting requires legitimate resources and XP; no free enchantments or fabricated inventories.
- Commanders should be able to customize facility architecture — lighting style, wall/ceiling/floor materials, structural and window materials, and overall decorative palette — according to available resources, desired aesthetic and resilience. Functional block requirements remain intact; construction must use real materials and legal placements. Autonomous factions may eventually choose palettes based on their circumstances, not a mandated visual identity.
- This aesthetic/function principle should generalize to other facility archetypes when designed.
- **Open:** Schematic/blueprint and parameterized palette representation, available aesthetic options, facility capacity/layout/modules, item logistics, legitimate drone XP collection/spending, enchantment applicability to drone equipment, and physical book inventory. Intelligence/knowledge archives remain separate candidates and are not an approved library requirement.

## 8. Drone visual language

**Decision (amended 2026-12-19):** A universal one-block drone has a cybernetic dark exposed-circuit chassis when unarmored. Equipped armor fits a material-specific protective shell over that same chassis. Its central optical eye, illuminated circuitry and other allegiance lights (including the propulsion glow when used) share the faction's hue. The purple concept drone is an example of a purple faction, not a fixed chassis color.

- Four independent single LEDs, in a horizontal row on the front directly below the eye, always appear in the following left-to-right order: health, fuel, inventory capacity, danger level. Do not substitute segmented bars or use a status LED as a separate faction indicator.
- All four indicators use five illuminated stages: light blue (optimal), light green, yellow, orange, red (critical), followed by black/unlit. Full health is light blue. Plentiful free inventory space is light blue; the indicator shifts toward red as storage fills, without requiring an exactly empty inventory for blue. Health and capacity percentage thresholds and terminal-state behavior remain open.
- **Provisional fuel thresholds, expressed as estimated remaining operating time:** light blue >=45 minutes; light green >=30 and <45; yellow >=15 and <30; orange >=5 and <15; red >0 and <5 minutes. Exhausted fuel is black. Estimation must respect actual available fuel and consumption assumptions; exact estimation and balance remain open.
- Danger is light blue when no hostile creature, enemy drone, non-aligned player or water is within visual line of sight. The LED progresses toward red as the nearest detected danger gets closer. Exact proximity bins and interactions with functional insulation remain open. Do not use hidden world knowledge.
- A normal drone that is manually powered off or exhausts its fuel has all lights off, including all four LEDs, the eye and allegiance circuitry. An overdriven drone instead has four independently randomized LED colors changing rapidly forever; it does not consume fuel and cannot be shut down by fuel exhaustion. Manual shutdown of an overdriven drone is not yet specified.
- All armor shells leave the eye, all four LEDs and some patches of faction-colored circuitry exposed. Armor material changes the shell's appearance, not indicator semantics, faction hue or indicator placement. Keep the one-block silhouette and readable crosshair ID. The initial armor tier list remains unchanged.
- Exact asset geometry, texture resolution, palette values, accessibility cues and animation speed/implementation are playtest/art-production details; concept art is a design reference, not a final texture atlas or authorization to implement visual changes in the current ticket.

## Integration notes for the implementation agent

This record preserves owner decisions and brainstorming from the 2026-12-18 discussion. When working on an approved relevant ticket, consult:
- `VISION.md` for resource-driven and vanilla-first progression.
- `DRONE_ENTITY.md` for water/rain, future insulation/overdrive, visual indicators and death behavior.
- `COMBAT.md` for water discharge and environmental/cross-dimensional tactics as appropriate.
- `GAMEPLAY.md` and `ECONOMY.md` for emergent resource dependencies and dimensional logistics.
- `../catalogs/INDEX.md` for facility candidates and future interactions.
- `../planning/OPEN_QUESTIONS.md` for remaining technical and balance questions.

Rain lethality and the resource-driven progression direction resolve earlier uncertainties, but this document does **not** authorize implementation now. Do not reintroduce the rejected research mechanic or expand the current ticket. The next authorized ticket and any updated handoff govern ongoing work. Integrate into canonical documents during an approved documentation checkpoint, retaining the distinction between approved inclusion and unresolved details.
