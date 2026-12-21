# DEFEND_PLAYER — Personal Guardian directive

Owner review: 2026-12-17. This is the first gameplay vertical slice, not the whole combat system. The design is intentionally behavioral, not a mandated flowchart or class hierarchy. Implement incrementally and refine in field tests. Enemy drone combat, faction warfare and strategic military AI are deferred. Refer to DRONE_ENTITY.md and DRONE_GUI.md for universal mechanics.

## Purpose and parameters
A high-powered mechanical companion follows and protects its assigned player against vanilla hostile mobs. Persistent until reassigned or its owner becomes permanently unavailable (exact owner lifecycle policy open). Exactly one active directive; preserve existing queue/interruption conventions. Internal following, engaging, repositioning and avoiding danger need not be separate directives.

- Protected player: stable player identity; initial assignment to owner. Other players as protectees are not approved yet.
- Preferred spacing: roughly 3-block horizontal radius, roughly one block above player in open space. Coordinate reference point, tolerance and altitude in enclosed spaces are playtest choices.
- Engagement radius around player: configurable/tunable, exact default open. Threats actively attacking the player and hostile mobs sufficiently close to player are eligible, subject to legitimate perception.
- Survival policy: configurable per directive. Options should allow retreat/self-preservation and a willingness to risk destruction to defeat a threat; names/default/thresholds remain open. Neither policy authorizes deliberate friendly harm.

Prerequisites: assigned player, powered drone with usable flight fuel, usable equipped Combat Module for the integrated orange laser for ordinary offensive behavior. Armor optional but strategically important. Inventory contents enable additional behavior; no free items or abilities. Missing prerequisites produce degraded behavior and a visible diagnostic, not an endless failed action loop.

## Following and movement
- When no threat, maintain natural movement tending toward the preferred offset. Do not rigidly lock to a point or obstruct the player. With multiple defenders, distribute them around the player, potentially orbiting with staggered phases; adapt spacing to terrain.
- Follow sprinting players by increasing flight speed and fuel expenditure. Do not phase through blocks or water. Navigate real entrances, doors, caves, stairs and confined passageways where the entity fits. Do not silently teleport to solve a pathfinding failure. Exceptional player travel, portal transitions, logout/death and impossible doorway clearance are open policies.
- In water scenarios stay safely above or beside water; do not enter it. If player dives, remain at a safe reachable location and resume following when possible.
- Leave preferred radius when needed to engage an enemy, then return. Maximum pursuit distance and disengagement timing are playtest choices; do not abandon owner indefinitely.

## Threat assessment and combat
- Threat detection uses omnidirectional visual line of sight and bounded range, not hidden block/entity information. A hostile mob actively targeting/attacking player is higher priority than a distant idle hostile. Proximity threshold is tunable; neutral/passive mobs and PvP are not initially targeted by default. Exact targeting policy for neutral/aggravated mobs and owner attacks remains open.
- Select targets by danger to player, immediacy, accessibility, and ability to engage without unacceptable friendly risk. Reassess as threats change. No fixed requirement to always select nearest enemy.
- Orange combat laser uses the shared weapon action and universal mechanics per [LASERS.md](../design/LASERS.md), not guardian-specific damage implementation. Direct damage on entity impact or modest terrain explosion on block impact, realistic friendly-fire possibility, instantaneous beam travel after aiming, imperfect aim and module wear. Firing only with usable equipment and permitted shot path. Consider friendly blast exposure and avoid dangerous shots; friendly fire is possible, not a blanket immunity.
- The provisional standard shot deals 12 HP raw direct damage, typically requiring two successful hits for an ordinary unarmored 20-HP mob; do not guarantee kills, especially against armored mobs. Drone can move toward a target to achieve a viable shot and return when resolved.

| Encounter | Intended behavior |
| --- | --- |
| Single melee mob (zombie) | Intercept before it reaches player; exploit altitude to avoid melee range; fire when safe. |
| Multiple melee mobs | Remain out of reach when possible; prioritize threats to player and reposition rather than hovering directly in danger. |
| Single ranged mob (skeleton) | Engage while evading projectiles; potentially construct cover from carried blocks. |
| Multiple ranged mobs | Reposition, evaluate safe shots and available cover; avoid predictable stationary exposure. |
| Creeper | Kill at a safe range if possible; secondary option to obstruct approach using carried blocks. Avoid worsening danger to owner with blast damage. |
| Mixed group | Dynamically reprioritize based on immediate danger, range, mob behavior and practical engagement options. |
| Player low health and surrounded | Secondary behavior: place a barrier using available inventory blocks where useful, without trapping or obstructing player's escape. |
| Enemy drones or PvP | Deferred; do not conflate with initial vanilla mob protection. |
| Drone critically damaged | Separate from player and other friendly drones to reduce death-explosion risk; retreat by default as a candidate policy, or engage under configured survival policy when appropriate. |
| Broken/missing weapon | Use feasible supported alternatives, otherwise report inability to defend; no phantom laser. |
| Fuel exhausted | Lose powered flight and fall under universal rules. |

## Multi-drone coordination
Defenders of one player form a lightweight coordinated group. Shared controller calculates spatial distribution and target allocation once per bounded update, not separately in every drone. Controller need not be a new physical entity or general military hierarchy. Individual drones execute actions and obey collision, fuel, equipment and perception. Avoid redundant simultaneous shots at weak targets when other urgent threats are unassigned; allocate extra drones to stronger threats where warranted. Consider actual equipment, health, range and target urgency. Members should not be given omniscient knowledge of enemies hidden from all legitimate observers. Reassign when a target dies, drone withdraws or a member joins/leaves. Exact data sharing and controller ownership are engineering choices to validate.

## Inventory-enabled tactical extensions (staged)
Owner wants these explored during guardian development, after baseline following and laser behavior. They are not prerequisites for the first compiled version and exact behavior is not approved yet.
- Red block-placement laser: defensive cover against arrows, path obstruction against mobs, barriers for endangered player. Consume actual suitable blocks, use legal placement, avoid suffocation/trapping and uncontrolled edits. Shared placement action must use consistent red visual/sound across directives.
- Ender pearls: reposition or escape using actual items and vanilla-compatible collision/landing rules; avoid lethal water. Legacy implementation may be consulted only when authorized.
- Potions: applicable effects, including potential healing/invisibility; resolve biological-effect immunity and potion behavior first.
- Sponge: possible water protection or water removal; no assumed passive immunity without a specified rule.
- Fishing rod: possible positional interaction with mobs, subject to actual supported mechanics.
- TNT / gunpowder: inventory-dependent death blast; intentional use only after death mechanics, resource accounting, safe default survival policy and friendly-risk handling are validated.

## Completion, failures and interruption
DEFEND_PLAYER normally runs indefinitely. Owner can replace it or shut down drone. Internal tactical states are not inherently separate directives. If interrupted by another authorized directive, suspend/resume according to shared system; distinguish active directive from current action in GUI. Handle inaccessible target, lost sight, no fuel, missing owner and broken equipment explicitly; retry/path recalculation must be bounded. Exact fallback times and owner disconnect/death rules remain open, not permission to invent permanent gameplay changes.

## Test scenarios
1. One drone follows walking/sprinting owner in open space, through an accessible door, around a wall, in a cave and up/down stairs without clipping or endless stuck loops.
2. Drone remains above water when owner swims; water contact kills drone under defined rule.
3. Zombie and skeleton scenarios: ordinary successful shots deal specified damage and typically take two hits to defeat a standard unarmored mob; melee avoidance, projectile response, correct owner return.
4. Creeper near vs far from owner; verify unsafe blast decisions are avoided while friendly damage remains mechanically possible.
5. Mixed hostile group and multiple defenders: useful target allocation, no needless duplicate fire, terrain-aware spacing, retarget after losses.
6. Hidden enemy behind opaque wall is not magically acquired; legitimate perception governs combat.
7. Critically damaged drone distances itself from owner and peers; confirm survival policy and explosive death risk. Broken combat module and depleted fuel have observable fallback behavior.
8. Save/load, reconnect, multiplayer ownership isolation, actual inventory/armor/module durability and GUI state; test item extensions as individually implemented.

## Open choices before the relevant implementation task
Exact threat radius and proximity aggression; blast/line-of-fire safety margins and collateral damage behavior; retreat policy options/default; power-off landing/wake and fuel burn rate; owner death/logout/dimension handling; door interaction and clearance; damage/armor formulas; numerical combat parameters. Owner has explicitly requested field tuning instead of prematurely finalizing these. Use reversible, documented test defaults where safe and request input only for consequential gameplay decisions.
