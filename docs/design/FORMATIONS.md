# Shared squad formations

**Status: owner-approved future gameplay design, 2026-12-23.** This specifies shared behavior for ordinary human-commanded squads, [REMOTE_CONTROL](REMOTE_CONTROL.md), and [CHARIOT](../catalogs/CHARIOT.md). Existing [FOLLOW](../planning/BLOCK-008.md) rectangular rows and navigation remain the baseline; [BLOCK-009](../planning/BLOCK-009.md) contextual dispatch/action items remain a separate active ticket. This specification is not approval to expand that sprint or a new implementation ticket.

## Shared model

- A squad is an ordered, owned group of real universal drones coordinated relative to a command origin. The origin is the human player in conventional FOLLOW, the actively piloted drone in REMOTE_CONTROL, or the designated docking station/controlled platform in CHARIOT. A remote origin is a real unit, not an omniscient new character or faction authority. Reuse compatible roster, placement, motion, command/assignment and specialized action mechanisms across modes. This is a gameplay abstraction, not a mandate for particular Java interfaces or a speculative generalized autonomous commander implementation.
- Ordinary human and remote follower squads have independent 100-member limits, actual membership, owner checks and command origins. Never duplicate a follower in two competing formations. Persist membership and appropriate settings; do not force-load unassigned/irrelevant drones. Cross-dimensional operation is a special REMOTE_CONTROL connection property and does not make physical group members teleport across dimensions.
- Each preset defines a finite arrangement of slots, with scalable layouts appropriate for the number of participating drones. Individual roles and slot placement can depend on health, armor, equipment and requirements; keep existing stronger-armor perimeter policy where applicable. The existing physical constraints, real fuel, damage, collision, local perception and no hidden resource rules all apply.
- Shared formations support the same compatible actions, including contextual assignment and action items. No combat move is exclusive to a preset merely by name. A role/geometry may affect whether an action is physically possible (e.g. structural CHARIOT drones do not shoot), but not unlock free weapons or override mechanics. Support specialized task dispatch and subgroup coordination where applicable; avoid creating one independent directive system per formation.

## Approved initial preset library

| Preset | Intended spatial arrangement |
| --- | --- |
| Rectangular grid | Ordered rows/columns, as with existing FOLLOW; useful for general movement. |
| Single-file column | One-dimensional line following a path; useful for passages. |
| V formation | Wedge with two wings and a forward apex. |
| Ring | Planar perimeter around a center, including the option for the command drone to occupy the center. |
| Sphere | Filled or distributed round three-dimensional volume. |
| Hollow sphere | Spherical surface with an interior cavity; suitable for enclosing/protecting a commander. |
| Cube | Filled three-dimensional regularly ordered volume. |
| Hollow cube | Cubic surface with an interior cavity. |
| Dispersed cloud | Spaced 3D distribution rather than tight rows or walls. |
| Wall | Planar grid presenting a broad face. |
| Horizontal platform | Flat, physically usable deck; also a foundation for CHARIOT structures. |

All eleven are owner-approved design targets. Exact slot algorithms, dimensions, partial-row behavior, symmetry, depth and geometric definitions for small populations are playtest/implementation decisions. No hardcoded new drone types, no custom uploaded schematics, no user-authored arrangements, no independent width/height/depth scaling, no per-slot manual assignment and no custom preset save/load library in the initial scope. Importing custom schematics for power users is a possible separate future feature, not approved initial scope.

Additional preset variants (e.g. lifts, armored decks, gunships) may specialize existing layouts for CHARIOT without introducing a custom geometry editor. Complex airships should be staged and benchmarked.

## Player-configurable parameters

- Choose from the preset library using a clear squad-control UI (exact bindings/selector open).
- Adjust inter-drone spacing continuously or in sensible steps within safe physical bounds. The geometry must respect one-block chassis size, carried support, collision, gates, world obstacles and actual separation. Smaller spacing improves physical coverage but can cluster risks; larger spacing separates units. Do not add fictional statistical formation buffs. An actual chariot deck cannot create support across empty gaps; collision-safe adjacent structural placements are a special physically applicable case.
- Rotation can be manipulated independently of movement direction. Remote formations use a **pilot-aligned** 3D frame by default (orientation relative to the viewpoint drone, including pitch rather than locking the frame to world vertical). The independent orientation control can maintain or adjust a formation offset relative to that frame; exact input, rotation axes and handling of extreme pitch are open. Ordinary FOLLOW's present horizontal row orientation remains until updated under a later ticket.
- The owner may choose the command unit's position from supported arrangements (e.g. front, center or rear) where geometrically valid. For remote rings or airship-like layouts, a command drone can occupy the center. Define valid anchors per preset rather than a general custom coordinate editor. CHARIOT's pilot station is a physically reachable support drone, not an invisible anchor.
- A CHARIOT's passenger-supporting deck must **remain horizontal relative to the world** regardless of pitch of the pilot's gaze or direction of flight. Apply the general rotation/spacing controls only where compatible with level passenger support and actual geometry. Do not rotate occupied decks through their riders or treat movement direction as physical platform tilt.

## Navigation, transition and damage

- Formations should behave like a liquid in constrained space: temporarily break their geometric pattern, navigate physical routes around or through accessible openings, and reform when sufficient space exists. Preserve existing FOLLOW passage behavior and legal resource/permission limits. Neither free phasing nor magic regroup teleportation; do not grant autonomous miners/general combat groups permission to destroy/restoratively cut blocks merely because ordinary FOLLOW has a narrowly approved temporary-access mechanic.
- Use bounded shared planning and local clearance checks instead of unbounded per-unit searches. Avoid collisions, squeezing into invalid positions, water, blocked/unloaded space and impossible slots. A wider formation may travel in single file temporarily and regain its shape after reaching an open area. Report partial/blocked formations gracefully; never assume every geometry fits every cave.
- Maintain real per-member damage/fuel and actual individual state; recalculate valid formation slots when membership or capabilities change. CHARIOT specifically downsizes its physical structure when drones are destroyed and must honor no automatic passenger rescue. Remote primary loss ends the session rather than automatically electing a new viewpoint; intentional transfer changes the command origin while keeping the squad. See the authoritative individual mode specs for termination.
- No direct command or UI creates material resources, gives a drone free line of sight, grants target knowledge from unevaluated hidden world state, or makes a group collectively invulnerable. Formation is a coordinated movement/placement behavior, not a separate entity class or new damage system.

## Future validation targets (not implementation instructions)

Test small/partial and full-size groups for every approved preset, tight and dispersed settings, preset and anchor transitions, independent rotations, pitch-aligned remote formations and horizontal chariot geometry. Verify collision, physical occupancy, individual fuel and wear, armor-based placement, shared actions, passage/reversal/regroup around doors/corners/stairs, removal/recruitment, independent rosters, multiplayer ownership and persistence. Measure actual tick/network cost for large squads and require resettable premade playtest worlds in later tickets.

## Open details

Exact preset slot algorithms and definitions, spacing bounds/steps, orientation control UI and axes, anchor selection per preset, role allocation, transition interpolation, persistence format, replanning bounds and measured performance. Autonomous faction command origins may reuse the same behavior in future, but their permission protocol/hierarchy is separately scoped. No additional formation-exclusive combat system is approved.
