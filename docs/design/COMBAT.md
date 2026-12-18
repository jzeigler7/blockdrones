# Combat design

## Core intent
Explosive lasers are the primary weapons, with variable strength and equipment-based progression. Drones should be brittle without armor but difficult to defeat when well equipped. Death should produce a fiery explosion with strength affected by carried gunpowder/TNT, inspired by the legacy mod. Detailed blast scaling, drops, chain reactions and terrain effects remain open.

Drones should exercise tactical judgment and use Minecraft's physical environment and item systems creatively. Tactical sophistication should extend from individual engagements to coordinated aerial formations and facility wars. Different roles should arise from instructions and equipment, not separate entity types. Respect line of sight, actual inventories, cooldowns, damage, fuel and vanilla constraints.

## Candidate maneuver families (not implementation assignments)
- Individual: dodge, hide, build disposable cover, retreat with fuel boost, ender pearl repositioning/escape, use potions and fishing rods, terrain-based traps, use sponges against water hazards.
- Squad: scatter, converge, coordinated target selection, escort, spherical all-direction formation, flank, disperse/re-form, defensive formation and synchronized relocation.
- Facility warfare: capture infrastructure, protect supply stores, defend automated farms, exploit Minecraft water mechanics and sponge scarcity, use traps, invisibility and terrain manipulation; recover, repair or retreat from damaged facilities.
- Strategic equipment: upgraded lasers and spyglasses, enchantments, brewing, long-range observation and possible sniper outposts. Multi-chunk engagement is an aspiration constrained by actual perception, loaded terrain, networking and performance.
- Other exploratory ideas: intentional self-destruction, hopper-based inventory interference, obsidian containment, sponge equipment granting water protection. Vanilla feasibility and multiplayer balance must be investigated.

## Design approach (proposal)
Model reusable, validated action primitives and tactical objectives rather than a giant collection of independent scripted directives. Begin with conventional combat decision-making and reproducible test scenarios; introduce multi-agent optimization or trained policies only after establishing a competent baseline. Tactical catalog entries should specify requirements, preconditions, resource cost, failure modes, counterplay and tests.

## Guardrails
All described warfare is in-game Minecraft behavior. Preserve meaningful counterplay and explicit resource costs. Never grant through-wall perception or instantaneous material creation. Balance, item behavior for non-player entities, permissions, terrain griefing and maximum blast sizes must be settled before relevant implementation.
