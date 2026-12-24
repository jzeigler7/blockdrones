# Shared squad formations

**Status: owner-approved future gameplay design, updated 2026-12-24.** This specifies shared behavior for ordinary human-commanded squads, [REMOTE_CONTROL](REMOTE_CONTROL.md), and [CHARIOT](../catalogs/CHARIOT.md). Existing [FOLLOW](../planning/BLOCK-008.md) rectangular rows and navigation remain the baseline; [BLOCK-009](../planning/BLOCK-009.md) contextual dispatch/action items remain the implemented tactical baseline. This specification is not approval to expand that sprint or a new implementation ticket.

## Shared model

- A squad is an ordered, owned group of real universal drones coordinated relative to a command origin. The origin is the human player in conventional FOLLOW, the actively piloted drone in REMOTE_CONTROL, or the designated docking station/controlled platform in CHARIOT. A remote origin is a real unit, not an omniscient new character or faction authority. Reuse compatible roster, placement, motion, command/assignment and specialized action mechanisms across modes. This is a gameplay abstraction, not a mandate for particular Java interfaces or a speculative generalized autonomous commander implementation.
- Ordinary human and remote follower squads have independent 100-member limits, actual membership, owner checks and command origins. Never duplicate a follower in two competing formations. Persist membership and player formation preferences independently; do not force-load unassigned/irrelevant drones. Cross-dimensional operation is a special REMOTE_CONTROL connection property and does not make physical group members teleport across dimensions.
- Each preset defines a finite arrangement of slots, with scalable layouts appropriate for the number of participating drones. Individual roles and slot placement can depend on health, armor, equipment and requirements; keep existing stronger-armor perimeter policy where applicable. The existing physical constraints, real fuel, damage, collision, local perception and no hidden resource rules all apply.
- Shared formations support the same compatible actions, including contextual assignment and action items. No combat move is exclusive to a preset merely by name. A role/geometry may affect whether an action is physically possible (e.g. structural CHARIOT drones do not shoot), but not unlock free weapons or override mechanics. Support specialized task dispatch and subgroup coordination where applicable; avoid creating one independent directive system per formation.

## Persistent player formation (approved 2026-12-24)

Each player has a server-authoritative, saved `currentFormation` preference separate from the active human FOLLOW roster, drone directives, virtual action items and temporary tactical state. The initial/default value for new players and older saves without a valid value is `HSQR` (the existing horizontal near-square grid). A formation preference belongs to the player's persistent identity in the game save/server, not a particular drone or transient squad object.

- Select the formation codes from the same squad action console/catalog as `SHEL`, `WALL`, `CHAR` (the CHARIOT control) and the other actions. Follow the existing J/Enter virtual-control and right-click activation convention; merely equipping a code does not activate it. A formation activation sets the persistent choice, is target-independent, requires no resource or physical item payment, and can be applied even when the squad is empty; actual flight still costs normal fuel.
- Applying a code replaces the previous preference and causes available ordinary followers to reorganize into the new geometry. Reusing the same code is idempotent; it does not toggle back to HSQR. The preference survives dismissing the squad, losing its last member, recruitment, logoff/reconnect, and world save/reload. Clearing the virtual control with Q, changing slots or ending a session does not reset the preference. Validate persistence and multiplayer ownership independently of roster lifecycle; no other player may overwrite it.
- Temporary combat/work maneuvers, contextual dispatch, passage queues, SHEL and CHARIOT do not overwrite the saved choice. Followers which remain in or legally return to FOLLOW resume the selected formation when the override ends or geometry permits. A drone whose existing dispatch ends in IDLE must still be recruited normally. A selection during an active override changes the return preference without silently releasing the shell, undocking the pilot or canceling an independent order. CHARIOT remains a distinct physical support directive and uses its own deck geometry.
- The ordinary human preset anchors below are the initial definitions. The existing approved shared library remains reusable by REMOTE_CONTROL; its independent roster and pilot-aligned orientation rules still apply. How remote formation preferences are selected/stored relative to the human choice is a separate open mode-specific detail, not grounds to reset the human preference.

## Approved player formation action codes

These seventeen codes (including HSQR) select persistent arrangements of ordinary followers. Existing FOLLOW behavior defines HSQR's geometry; none of these seventeen formation-selector codes is currently registered. The expanded selector and preference are approved design targets. All geometries scale to actual membership from 1–100, with safe partial layouts if the ideal shape cannot fit. Default human directional layouts use horizontal heading, not view pitch. The named anchor and shape are the defining intent; exact spacing, coordinates, angular speed, tiering/overflow and algorithms for small or awkward populations are playtest details.

| Code | Formation | Initial human-squad geometry |
| --- | --- | --- |
| `HSQR` | Horizontal square | Existing FOLLOW: approximately square ordered rows behind the player at eye height, with a centered partial final row. Preserve existing default spacing, clearance and armor ordering. |
| `VSQR` | Vertical square | Rotate HSQR upward into a vertical square-like grid, with the player at its base; use the X-Y or Z-Y plane according to horizontal facing (nearest suitable cardinal orientation). The former trailing rows extend upward, not underground. |
| `ORB` | Orbit | Horizontal ring centered on the player, with its hovering plane one block above the player's head. Drones slowly orbit around the center rather than simply standing in a stationary ring; tune angular speed and safe fallbacks. |
| `VFRM` | V formation | Player at the forward apex; two wings trail outward and backward, with an open interior. |
| `XFRM` | X formation | Four diagonal arms in the horizontal plane, intersecting at the player's center; leave a safe central gap for the player. |
| `SFL` | Single file | Player leads one trailing line of drones; follow the actual accessible path, particularly through bends and passages. A deliberate SFL selection remains single file in open space. |
| `POLE` | Pole | One vertical column extending upward from the player, starting clear of the player's head/body. |
| `HLIN` | Horizontal line | One line abreast of the player, centered on the player's position and extending to the left and right; maintain safe central clearance. |
| `ARC` | Crescent | Semicircular arc in front of the player, with the ends to the sides; broad frontal positioning, no fictional protection bonus. |
| `DIAM` | Diamond | Horizontal diamond perimeter around the player, with its points oriented forward, aft, left and right. |
| `CORR` | Corridor | Two parallel files on either side of the player, leaving the central walking/flying corridor unobstructed. |
| `DLTA` | Delta | Filled triangular layout trailing the player's forward apex, unlike the open wings of VFRM. |
| `CROS` | Cross | Four axial arms extending forward, aft, left and right from the player in the horizontal plane; distinct from the diagonal XFRM. |
| `HELX` | Helix | Vertical spiral of separated drones winding around the player and rising above them. |
| `CUBE` | Cube | Compact filled three-dimensional cubic lattice above the human player, without occupying the player's body. |
| `PYRM` | Pyramid | Inverted stepped pyramid rising from the player at its lowest vertex, expanding on successive levels. |
| `VORB` | Vertical orbit | Vertical ring centered around the player, in a plane perpendicular to horizontal heading. Use physical clearance and safe partial formation where lower slots would intersect terrain; orbit movement is subject to the same constraints as ORB. |

No separate `RANK`/ranked-formation action is approved. Established rows in HSQR and the existing armor/equipment-based slot ordering are unaffected.

## Additional previously approved shared geometries

The 2026-12-23 library also includes these six geometries for future shared/mode-specific use. They are retained, but no new ordinary player action codes or immediate implementation scope for them are implied here. The other five previous geometries are covered by HSQR, SFL, VFRM, ORB and CUBE above.

| Preset | Intended spatial arrangement |
| --- | --- |
| Sphere | Filled or distributed round three-dimensional volume. |
| Hollow sphere | Spherical surface with an interior cavity; suitable for enclosing/protecting a commander. |
| Hollow cube | Cubic surface with an interior cavity. |
| Dispersed cloud | Spaced 3D distribution rather than tight rows or walls. |
| Wall | Planar grid presenting a broad face; a physical drone geometry, distinct from the WALL block-construction action. |
| Horizontal platform | Flat, physically usable deck; also a foundation for CHARIOT structures. |

SHEL remains a temporary protective maneuver rather than a persistent hollow-volume preset. All approved presets remain design targets. Exact slot algorithms, dimensions, partial-row behavior, symmetry, depth and geometric definitions for small populations are playtest/implementation decisions. No hardcoded new drone types, no custom uploaded schematics, no user-authored arrangements, no independent width/height/depth scaling, no per-slot manual assignment and no custom preset save/load library in the initial scope. Importing custom schematics for power users is a possible separate future feature, not approved initial scope.

Additional preset variants (e.g. lifts, armored decks, gunships) may specialize existing layouts for CHARIOT without introducing a custom geometry editor. Complex airships should be staged and benchmarked.

## Player-configurable parameters

- Choose a persistent player formation using the existing squad action console and reusable virtual controls as specified above. Additional configuration controls (spacing, independent rotation, alternate anchors) remain open.
- Adjust inter-drone spacing continuously or in sensible steps within safe physical bounds. The geometry must respect one-block chassis size, carried support, collision, gates, world obstacles and actual separation. Smaller spacing improves physical coverage but can cluster risks; larger spacing separates units. Do not add fictional statistical formation buffs. An actual chariot deck cannot create support across empty gaps; collision-safe adjacent structural placements are a special physically applicable case.
- Rotation can be manipulated independently of movement direction. Remote formations use a **pilot-aligned** 3D frame by default (orientation relative to the viewpoint drone, including pitch rather than locking the frame to world vertical). The independent orientation control can maintain or adjust a formation offset relative to that frame; exact input, rotation axes and handling of extreme pitch are open. Ordinary FOLLOW uses yaw-based orientation for its default directional presets, with VSQR's cardinal-plane exception and world-vertical constraints for vertical human presets. Preserve HSQR's current horizontal behavior. Independent orientation overrides and any additional supported axes remain later-ticket details.
- The owner may choose the command unit's position from supported arrangements (e.g. front, center or rear) where geometrically valid, while preserving the defining initial anchors above unless a later design explicitly offers a compatible alternative. For remote rings or airship-like layouts, a command drone can occupy the center. Define valid anchors per preset rather than a general custom coordinate editor. CHARIOT's pilot station is a physically reachable support drone, not an invisible anchor.
- A CHARIOT's passenger-supporting deck must **remain horizontal relative to the world** regardless of pitch of the pilot's gaze or direction of flight. Apply the general rotation/spacing controls only where compatible with level passenger support and actual geometry. Do not rotate occupied decks through their riders or treat movement direction as physical platform tilt.

## Navigation, transition and damage

- Formations should behave like a liquid in constrained space: temporarily break their geometric pattern, navigate physical routes around or through accessible openings, and reform when sufficient space exists. Preserve existing FOLLOW passage behavior and legal resource/permission limits. Neither free phasing nor magic regroup teleportation; do not grant autonomous miners/general combat groups permission to destroy/restoratively cut blocks merely because ordinary FOLLOW has a narrowly approved temporary-access mechanic.
- Use bounded shared planning and local clearance checks instead of unbounded per-unit searches. Avoid collisions, squeezing into invalid positions, water, blocked/unloaded space and impossible slots. A wider formation may travel in single file temporarily and regain its shape after reaching an open area. Report partial/blocked formations gracefully; never assume every geometry fits every cave.
- Maintain real per-member damage/fuel and actual individual state; recalculate valid formation slots when membership or capabilities change. Prefer balanced/symmetric placements and stable assignments; do not reshuffle unnecessarily on recruitment, removal or movement. A drone may temporarily deviate around physical obstacles, then regain its assigned or equivalent slot. Apply existing armor/action-priority ordering where geometrically meaningful; actual combat and movement capabilities remain unchanged. CHARIOT specifically downsizes its physical structure when drones are destroyed and must honor no automatic passenger rescue. Remote primary loss ends the session rather than automatically electing a new viewpoint; intentional transfer changes the command origin while keeping the squad. See the authoritative individual mode specs for termination.
- No direct command or UI creates material resources, gives a drone free line of sight, grants target knowledge from unevaluated hidden world state, or makes a group collectively invulnerable. Formation is a coordinated movement/placement behavior, not a separate entity class or new damage system.

## Future validation targets (not implementation instructions)

Test empty-squad configuration, 1-, odd-, even-, partial- and 100-member groups for every player preset, the selected HSQR fallback for older saves, and the distinct XFRM/CROS, VFRM/DLTA, deliberate SFL/passage queue and ORB/VORB behaviors. Exercise changing preference during SHEL, temporary work/firing, dismissal, CHARIOT and obstruction, then confirm legal return to the selected preset. Verify the choice survives the last follower leaving, later recruitment, clearing action controls, two independent owners, logoff/reconnect and full save/reload. Test small/partial and full-size groups for every additional approved preset, tight and dispersed settings, preset and anchor transitions, independent rotations, pitch-aligned remote formations and horizontal chariot geometry. Verify collision, physical occupancy, individual fuel and wear, armor-based placement, shared actions, passage/reversal/regroup around doors/corners/stairs, removal/recruitment, independent rosters, multiplayer ownership and persistence. Measure actual tick/network cost for large squads and require resettable premade playtest worlds in later tickets.

## Open details

Exact slot calculations, partial/overflow behavior (especially very tall POLE/VSQR/PYRM and ground-constrained VORB), orbit speed, spacing bounds/steps, orientation control UI and axes, optional anchor choices, role allocation, transition interpolation, persistence format, remote-vs-human preference handling, replanning bounds and measured performance. The player-specific persistence rules, named initial geometries, HSQR default and shared action-console entry are settled. Autonomous faction command origins may reuse the same behavior in future, but their permission protocol/hierarchy is separately scoped. No additional formation-exclusive combat system is approved.
