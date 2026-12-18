# BLOCK-004 proposal — Drone death explosions

**Proposed for owner approval.** No implementation yet. The [entity design](../design/DRONE_ENTITY.md#inventory-and-environmental-consequences) calls for a fiery explosion that threatens the owner and nearby drones. The real inventory now makes it possible to test blast scaling and account for every item before adding armor or weapons.

## Proposed first playtest

- A destroyed drone explodes once at its last position, including after lethal fall damage or water contact. Unloading, changing dimension and ordinary save/load never count as deaths.
- Start with explosion strength 1. Add 1 per carried TNT and 0.25 per gunpowder, capped at strength 3. Tune these values after playtesting. Consume only the explosives that contribute to the blast, counting TNT first. Drop remaining inventory once after the drone's own blast. Any unused burn time expires with the drone.
- Use fiery particles and sound, damage and knockback. The owner and other drones can be hurt. Leave blocks intact and avoid placing fire for the first playtest so tests near a base are recoverable.
- Limit the number of blasts processed per server tick. Defer excess detonations to avoid recursive chain reactions. Define a queue limit and specify how to handle overload and chunk unloading before implementation.
- Exclude intentional detonation, attacks, armor, recipes and changes to drone AI.

## Acceptance checks

Use the Creative placer and right-click inventory to compare an empty drone, a loaded drone and a tightly spaced group. Check lethal damage, falls and water, nearby player risk, blast cap, protected terrain, exact item counts, invalidation of open menus and removal from the roster. Exercise simultaneous deaths, unloading and restart on a dedicated server. Measure the busiest tick of a clustered test and report its size.

The owner decision is whether to take this ticket next and whether the proposed terrain, fire, inventory and blast rules fit the first playtest.
