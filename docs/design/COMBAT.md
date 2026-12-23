# Combat design

## Core intent
The orange function of the [integrated universal emitter](LASERS.md) is the primary directed weapon, with five variable-output modes and sword-damage-equivalent combat-module durability. Entity hits deal direct damage. Cannon pays higher module wear on every trigger for a TNT-strength terrain blast. Standard, Rapid and Cluster remain weaker than TNT. Ring sweeps a configurable plane with Cluster-scale terrain impacts and up to 144 HP of direct damage across six targets. Material variants change lifetime economic capacity rather than ordinary shot strength. See [BLOCK-007](../planning/BLOCK-007.md) for the initial mechanics and [TURRET](../catalogs/TURRET.md) for autonomous defense. Drones should be brittle without armor but difficult to defeat when well equipped. Death should produce a fiery explosion with strength affected by carried gunpowder/TNT, inspired by the legacy mod. Detailed blast scaling, drops, chain reactions and terrain effects remain open.

Drones should exercise tactical judgment and use Minecraft's physical environment and item systems creatively. Tactical sophistication should extend from individual engagements to coordinated aerial formations and facility wars. Different roles should arise from instructions and equipment, not separate entity types. Respect line of sight, actual inventories, cooldowns, damage, fuel and vanilla constraints.

## Candidate maneuver families (not implementation assignments)
- Individual: dodge, hide, build disposable cover, retreat with fuel boost, ender pearl repositioning/escape, use potions and fishing rods, terrain-based traps, use sponges against water hazards.
- Squad: scatter, converge, coordinated target selection, escort, spherical all-direction formation, flank, disperse/re-form, defensive formation and synchronized relocation.
- Facility warfare: capture infrastructure, protect supply stores, defend automated farms, exploit Minecraft water mechanics and sponge scarcity, use traps, invisibility and terrain manipulation; recover, repair or retreat from damaged facilities.
- Strategic equipment: upgraded combat modules and spyglasses, enchantments, brewing, long-range observation and possible sniper outposts. Multi-chunk engagement is an aspiration constrained by actual perception, loaded terrain, networking and performance.
- Other exploratory ideas: intentional self-destruction, hopper-based inventory interference, obsidian containment, sponge equipment granting water protection. Vanilla feasibility and multiplayer balance must be investigated.

## Emergency signal spoofing (approved future capability)

**Decision (2026-12-22):** Invading drones should be able to exploit an enemy civilization's physical redstone emergency network to fabricate an emergency at a location other than the intended invasion target. If defenders respond by diverting reinforcements, the invading force can exploit the resulting reduction in defensive strength. This is an emergent military deception tactic, not a guaranteed outcome or a new implementation assignment.

- Use legitimate in-game redstone interactions and discovered infrastructure rather than an abstract hacking ability, dedicated hacking laser, or access to hidden enemy state.
- The response must follow the defending faction's actual emergency response policies, available personnel and known information. Spoofing must not automatically remove defenders or guarantee an undefended target.
- Candidate counterplay: protected or concealed circuits, independent verification of alarms, minimum garrisons and infrastructure patrols. These are proposals, not mandatory designs.
- Related candidates: suppression of emergency signals, false fuel emergencies and multiple false alarms.
- Open: how drones identify signal semantics and destinations, coordinate deception with other units, assess whether a diversion succeeded, and distinguish genuine emergencies from fabricated ones. Preserve physical access, perception, resource and multiplayer constraints.

Implement only after the relevant redstone emergency infrastructure, reconnaissance, world interactions and coordinated military response systems exist and a corresponding ticket is approved. Future tests should demonstrate both a successful diversion and a failed attempt against a defender that retains its garrison or verifies the alarm.

## Design approach (proposal)
Model reusable, validated action primitives and tactical objectives rather than a giant collection of independent scripted directives. Begin with conventional combat decision-making and reproducible test scenarios; introduce multi-agent optimization or trained policies only after establishing a competent baseline. Tactical catalog entries should specify requirements, preconditions, resource cost, failure modes, counterplay and tests.

## Guardrails
All described warfare is in-game Minecraft behavior. Preserve meaningful counterplay and explicit resource costs. Never grant through-wall perception or instantaneous material creation. Balance, item behavior for non-player entities, permissions, terrain griefing and maximum blast sizes must be settled before relevant implementation.
