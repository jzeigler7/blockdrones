# TURRET

The first implemented directive. Owner decisions and playtest defaults, 2026-12-22. See the [prepared range](../planning/HANDOFF.md#drone-circuit-lab).

## Assignment

Choose **TURRET** from the directive dropdown in the owned drone's menu. Select **IDLE** to stop it. Reselecting an active TURRET keeps it running. The five orange modes are initially enabled. Open **TURRET settings** and click their names to choose a subset. The filter applies to this directive. Ring uses the configured shot count and automatically fits the sweep to visible enemies. Manual firing shares this behavior and uses the saved angles when no enemies are visible.

The server requires power and a combat module with enough durability for an allowed mode. On assignment the shared directive equipment check keeps suitable equipment or swaps the first suitable cargo stack into the correct slot. It puts any displaced item back into that cargo slot, preserving wear. Future directives should use the same check for equipment prerequisites. It looks for the nearest visible free Drone Tripod or Minecart with Tripod within **five blocks on each axis** of the drone's block, including the boundary of the 11 × 11 × 11 cube. The seat must be in loaded space and visible from the eye. If neither is usable, use one carried tripod on the nearest visible solid top face in that search area with room for the stand and drone. Check owner permission, entity griefing rules, collision and NeoForge placement cancellation before spending the item. An existing usable dock takes precedence over deploying a new one. The drone flies to the center of the plate at normal powered flight speed. The approach uses collisions and a five-second timeout. An obstruction can prevent docking. The drone reports the failure in the menu.

- **Docked** means the plate absorbs laser recoil. The white seat follows the chassis. Cannon still costs 2 HP.
- **Unbraced** means the drone lost contact after docking, including destruction of the stand. It continues to engage from its current position with full recoil.
- Losing usable combat gear, disabling every mode, powering off or running out of fuel ends the directive. A paid final Cluster can finish. Replace missing gear and start again.
- The directive, docking destination, selected modes, Ring configuration, pending aim and cooldown survive save/load. The server rechecks targets before firing. Manual Creative firing is disabled during TURRET.

## Squad dispatch

[BLOCK-009](../planning/BLOCK-009.md) adds two approaches for a FOLLOW member. Hold Use on terrain with empty hands for an unbraced post, or tap a free Drone Tripod to reserve that exact stand. Neither order deploys a carried tripod or searches for a substitute. Normal TURRET targeting, filters, recoil and critical health policy take over on arrival. The menu and minecart workflows above still use local discovery.

## Minecart with Tripod

Use **Tools & Utilities** or combine one minecart with one Drone Tripod in any crafting grid. Picking up a tripod unlocks the recipe. The cart uses vanilla rails and accepts one drone. It follows powered rails, carries the drone as a passenger and drops the combined item on ordinary Survival destruction.

- The drone tracks the chosen cart during approach. It must reach the seat while the cart remains visible and available. Check full one-block clearance above the seat again at boarding, including partial block collisions and other occupants. A fast-moving cart can outrun the approach.
- On flat track the rider occupies the whole block immediately above the rail cell. A loaded cart can traverse a two-block passage. The drone's collision box limits cart movement so a one-block opening stops the whole unit. The empty cart fits under that roof.
- The drone aims from the moving seat and retains normal weapon costs and Cannon strain. Rails supply motion without spending drone flight fuel. The drone must still have power and working gear. The cart absorbs recoil. As a narrow opening approaches, the drone turns to the nearest right angle in pitch and yaw. It keeps that angle in open space, including when the cart reverses, until it has a reason to turn again. Active shots still track their targets. The rendered chassis and seat stay square wherever turning would clip the tunnel.
- **IDLE**, loss of power or gear and emergency escape release the cart. **Hold position** stays aboard. If the cart breaks, an active TURRET continues unbraced. The passenger and its directive persist across reload.

## Critical health

The owner can switch between **Escape and fire** (default) and **Hold position** from TURRET settings. New drones and saves without a recorded policy use Escape and fire. A saved choice persists across assignments and reloads. Critical means the red health band below 25%, or below 2.5 HP on the current chassis.

- Hold position keeps the normal firing behavior. The lethal Cannon recoil check still applies.
- Start evading even during cooldown. Keep aiming and firing at visible enemies while moving in open space. All mode filters, targeting, timing, wear, recoil and friendly-fire checks still apply. For grounded melee threats, rise five blocks above the highest threat's feet. Prefer an aimed beam over a horizontal Ring from that height. Ranged, flying, mixed and uncertain threats prompt flight to at least 14 blocks from the last observed danger. The drone stays in TURRET and remains unbraced after escape.
- Use accelerated flight when fuel allows. The planner samples six sight lines up to five cells long and searches a bounded map of observed clear cells. It can turn corners and backtrack. The drone can cut a visible obstruction with green, equipping a suitable Extraction module from cargo. Real cooldowns, drops, tool tier, wear, loaded space, owner permission and griefing checks apply. Keep an air gap, stepping back when necessary. Preserve containers, other block entities and tripods.
- In open space, thrust starts immediately. When between shots the eye turns smoothly toward the nearest observed threat. Allow up to 0.15 blocks of drift at intermediate open-air waypoints so repeated recoil cannot pin the drone in place. Use the last sighting between scans and never follow unseen movement.
- Narrow passages, green cuts and red placement take priority over shooting because all three need the same eye. In tight passages, center the chassis and square it with the path before moving. For a vertical shaft, align yaw to the nearest 90°. Aim horizontal cuts at lens height. Center the model through the opening and keep it square when a turn would overlap the walls.
- Fire green during the approach. Successful escape cuts use one fifth of the usual cooldown rounded up to whole ticks. A straight iron tunnel sustains five cuts per second at 20 TPS. Turns, obstructions, an initial missing air gap or exhausted tools can interrupt progress.
- Seal the first cut of an escape after passing through. Collect one suitable drop from that cut on the way past and prefer it over ordinary building blocks in cargo. Fire [red](../design/LASERS.md#5-red-tunnel-sealing) back into the entrance when the forward cuts finish or before leaving range. Leave the rest of the tunnel open. Skip an unsafe or unaffordable seal.
- A route attempt lasts at most 240 ticks. If blocked, resume combat and reassess. An owner in the same dimension is required for green cuts and red placement. The flight map and pending seal are temporary. After a reload the drone reassesses visible threats.

## Target selection

[Drone Sentry Lab](../planning/BLOCK-009.md#drone-sentry-lab) demonstrates priority for a mob attacking the owner. The [dedicated test](../planning/BLOCK-009.md#turret-targeting-investigation) covers a mob attacking the drone across a chunk boundary.

Look for live, visible enemies within a ten-block sphere of the drone. Eligible targets include vanilla enemies, unaligned Survival players subject to server PvP rules, and drones of other owners. Spare the owner, same-owner drones, allies, non-Survival players and passive mobs. Treat neutral enemies as threats only when attacking the drone or owner. Ownership and vanilla team relationships are the current alignment signals. The drone checks team relationships between owners when they are online. With the owner offline, the drone can still hit enemy mobs and foreign drones directly. Player shots require owner permission checks and terrain blasts require the owner in the same dimension.

Current targeting defaults favor active attackers of the drone or owner, then the nearer threat. Break ties by entity ID. Scan up to 64 nearby living candidates per acquisition, normally every five ticks while searching. Aim follows the visible target during charging. Losing the target or sight cancels a pending shot. A started Ring completes the sweep, checking each individual ray. Suppress shots into non-targets and risky terrain impacts near the drone or visible bystanders. Explosions and terrain damage remain possible.

| Visible situation, in priority order | Preferred mode |
| --- | --- |
| Three or more threats | Ring |
| Selected target at 40 HP or more | Cannon |
| Two threats | Cluster |
| Selected target at 3 HP or less | Rapid |
| Other | Standard |

If the preferred mode is disabled, unaffordable or unsafe for Cannon strain, try Standard, Rapid, Cluster, Cannon and Ring in order. Respect the selected mode's shared cooldown. The [shared laser mechanics](../design/LASERS.md) govern aim, collision, spread, damage, armor, fuel, wear and recoil. These priorities are provisional. Additional directives remain separate decisions.
