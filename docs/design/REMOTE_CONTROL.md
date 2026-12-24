# REMOTE_CONTROL — direct drone embodiment and remote squads

**Status: owner-approved future gameplay design, 2026-12-23.** Not implemented; separate approval/ticket required before development. See [shared formations](FORMATIONS.md), [CHARIOT](../catalogs/CHARIOT.md), [FOLLOW](../planning/BLOCK-008.md), [squad action items](../planning/BLOCK-009.md), [drone mechanics](DRONE_ENTITY.md), [lasers](LASERS.md) and [domain model](DOMAIN_MODEL.md).

## Intent

A human player can directly inhabit and pilot an owned drone as a secondary controllable character. This is neither spectator mode nor a detached remote camera: the human body stays in the world, while the pilot controls the real drone and its actual capabilities. The drone can lead a remote squad, including a remotely operated airship-shaped formation.

## Establishing the session

- Initiate REMOTE_CONTROL from a dedicated button in the drone's **local GUI** using existing ownership/access checks. This is the approved entry point, not a remote button on the civilization overview or an arbitrary global drone selection.
- A human UUID and a single primary piloted drone are associated for the duration. The server authoritatively establishes/revokes input authority; no simultaneous piloting of the same unit by multiple players and no access to foreign drones. A primary drone is directly controlled, not also executing an independent movement directive. Use the existing directive/interruption semantics rather than simultaneous contradictory behaviors.
- The view and movement input switch to the selected drone, ideally its actual optical viewpoint. The human remains physically at the original location (subject to ordinary external movement). No inventory or entity teleportation, invisible clone, or removal of the vulnerable body.
- The connection has **no maximum distance, no line-of-sight/physical-obstacle requirement and can cross Minecraft dimensions**. A sealed underground room, intervening terrain, distance, or a legal portal transition cannot by themselves sever a valid remote-control link. This is an explicit special player control mechanic, not a change to yellow-laser communication, ordinary local squad recruitment, discovery, report delivery or physical interaction range.
- The human body is in vulnerable stasis: player-controlled movement/actions are suspended, hunger depletion is paused, and all normal damage and status effects still apply. External pushing/displacement is permitted and does not by itself end the connection. No invulnerability or no-clip ability for either body or drone, no hunger bypass after returning, and no status-effect freeze.

## Input, inventory and capability parity

- Direct drone flight and aiming follow player inputs, mouse orientation and physical drone flight constraints. Exact keybindings, camera mode and control UX are playtest decisions. CHARIOT's player docking/jump behavior is not required here.
- As existing capabilities become available, the piloted drone can perform whatever an ordinary drone can legitimately do: drive its lasers/modes, harvest/collect/place, operate its real inventory and modules, use items/potions, and interact with supported containers, workstations, redstone and other world mechanics. This is not approval to invent unfinished action capabilities. Use the same resource accounting, cooldown, wear, collision, flight fuel, armor, permissions, targeting, and water vulnerability as autonomous drones.
- Action/item selection is based on the **drone's real inventory/equipment** and reusable non-economic squad controls, not the remote human's inventory magically becoming available to it. An appropriate control HUD/inventory interface may expose the full available capabilities; exact UI layout and keybindings remain open.
- Direct observation/targeting is based on the remotely piloted drone's real viewpoint and localized world interaction. Unlimited transmission distance does not authorize revealing unseen blocks, automatically supplying the human's knowledge to unrelated autonomous drones, remotely editing terrain without a capable drone, or applying damage independently of the existing action rules.

## Remote squads

- Caps Lock recruits eligible owned drones near the primary piloted drone; hold/sweep and double-tap analogues match existing human FOLLOW controls. The origin, target ray and visibility are the primary drone's position/viewpoint, not the distant human's body. The initial default is the existing 64-block local call/recruitment range, nearest eligible first, and existing validation/capacity semantics.
- The remote squad has the same **100-member cap** as the human squad. Implementation interpretation to verify: the directly piloted drone is its command origin rather than a recruited follower, analogous to the human command origin. Do not create duplicate membership or multiple command origins for the same follower.
- The human's existing squad remains with the human during remote control; it is not absorbed or transferred. If the player wants those drones to be available for the remote squad, dismiss the human squad first and recruit them from the remote drone. A follower cannot be in competing squads simultaneously. Existing human-squad power/fuel and movement behavior remains normal.
- Both squads use [shared formation presets](FORMATIONS.md), spacing/orientation control and compatible specialized actions, contextual dispatch and reusable command controls. Formation-based squad commands are evaluated from the active command origin and its actual accessible members. The remote primary can directly act and coordinate specialists rather than needing a separate drone class.
- Remote formations may be a V, ring around the pilot, cube, hollow sphere, dispersed cloud, airship shape, etc. These are spatial coordination of real entities. Use the pilot-aligned 3D frame and the formation controls in FORMATIONS.md; do not force the chariot's horizontal platform rule onto remote free-flight formations.
- A deliberate **viewpoint/control transfer to a nearby eligible owned drone** is approved, preserving the existing remote squad and human stasis session. Perform an atomic authority handoff and update the formation command origin; verify the new primary's power/fuel/availability, ownership and legitimate proximity before transfer. No magical relocation of the old or new drone. Exact selection UI, transfer radius and old-primary membership assignment remain open; do not auto-transfer just because the current primary is dying. Prevent exceeding the squad cap or leaving duplicates.
- Dedicated remote pilots of passenger-carrying CHARIOT are not approved at this time. A remote airship-shaped formation is still supported by the standard preset library.

## Termination and consequences

End the session immediately on the server when any of the following occurs:

| Trigger | Result |
| --- | --- |
| Human character takes damage | Restore human input and camera immediately, regardless of the drone's situation. |
| Primary piloted drone is destroyed | Return to the human with no additional penalty beyond the actual loss of the drone and relevant in-world consequences. No automatic transfer to another drone. |
| Primary drone exhausts its usable flight fuel | Completely sever remote control; no continued remote inventory/refueling session. Existing powered-flight exhaustion and fall behavior still apply. Overdrive/fuel-independent capabilities must follow their separately approved rules rather than a free bypass. |
| Player deliberately disconnects | Return to the human normally. |

Merely being pushed, distance, terrain/obstruction and a change of dimension are not failure triggers. Cancel any outstanding remote input immediately, revoke control, restore viewing/control of the same human body, and stop the remote squad's coordinated action. The remaining remote-squad followers become **IDLE**; surviving primary also ceases direct control (IDLE is the starting fallback). Unloaded members must be reconciled so they cannot resume a dead session later. The independent human squad remains unaffected. Do not automatically switch to a replacement drone on primary destruction or auto-return an expedition to the human. Releasing control does not magically move, heal, refuel or protect either body.

Lifecycle/technical edge cases such as deliberate power-off, host logout, server shutdown, death/respawn and disconnected clients need a safe cleanup/reconnect policy in an implementation ticket; do not turn them into invented ordinary distance or obstruction failures. Status effect alone does not end a link unless it produces human damage or another approved terminating condition.

## Technical constraints for later implementation

- Both the human body's vicinity and the active primary's local simulation must remain live, even when separated by arbitrary distance and in different dimensions. Use the minimum necessary, bounded, per-session chunk activity; follow each relevant entity's actual location and release tickets when no longer required. Do not force-load a continuous path between devices, entire dimensions or every remote-owned drone. Validate portal transitions, dimension changes, unloading, multiple sessions and server permissions on the exact Minecraft/NeoForge version before selecting an approach.
- Ensure actual damage and fuel-exhaustion events revoke authority in the same server-side lifecycle, so pending commands cannot continue from stale input. Preserve actual inventories and entity identity; handle sequence/order issues, replayed packets, player death, disconnect, transfer failure and server restart without persistent invulnerable/immobile humans or duplicate control.
- Keep client camera/rendering/input separate from physical server ownership. Rendering across dimensions must be supported by legitimate synchronization of the actual remote world; do not fake the body as absent. Measure resource usage and document any platform limits; report blockers rather than quietly adding a range limit against the approved design.

## Future validation sequence (not an implementation ticket)

1. Local GUI connect, drone viewpoint, flight/aim, actual inventory and ordinary resource usage; human body visibly stays physically present. Attack human while remote, including environmental damage, and confirm immediate return, hunger restoration and active status effects. Push the body without damaging it; connection remains.
2. Legal long-distance and cross-dimensional travel/control without obstruction/range loss; both areas simulated, legitimate observation, proper camera return and no runaway chunk loading.
3. Destroy and separately exhaust primary drone fuel; immediate disconnect, existing destruction/falling mechanics, no other penalty or automatic transfer. Test intentional disconnect and cleanup.
4. Human squad remains at the original body; remote recruitment/dismissal uses the drone as origin. Test independent 100-member limits, ownership, no duplicate rosters, remote group IDLE on interruption, and no stale work after reload.
5. Switch to a nearby owned eligible drone, preserve remote squad, validate all rejection cases and uninterrupted human stasis; physically perform shared combat/resource actions and every approved formation transition with real costs.
6. Demonstrate multiplayer and reconnect behavior, bounded chunk and tick/network activity, and report actual results. Future implementation ticket must include a verified resettable premade test environment under AGENTS.md.

## Open details

Optical/third-person view, exact controls, remote UI/inventory action selection, manual transfer selection/range and old-primary disposition, handling explicit power-off vs fuel exhaustion, save/reconnect/session cleanup, technical chunk/camera synchronization and perf measurements. These do not reopen unlimited distance, cross-dimension access, body vulnerability, fuel-loss disconnection, manual transfer or separate squad decisions.
