# CHARIOT — coordinated riding platforms

**Status: owner-approved future gameplay design, 2026-12-23.** Not implemented and not an expansion of BLOCK-009. A separate implementation ticket must be approved. See [shared formations](../design/FORMATIONS.md), [REMOTE_CONTROL](../design/REMOTE_CONTROL.md), [FOLLOW](../planning/BLOCK-008.md), [TURRET](TURRET.md), [laser mechanics](../design/LASERS.md) and [squad action items](../planning/BLOCK-009.md).

## Purpose

A player can command their active squad to form an airborne structure made out of individual physical drones. A single drone can serve as a small lift; multiple drones can form a deck, transport platform or armed airship. No separate magical vehicle entity, shared health pool, special drone class or free structure is implied. Each drone retains its existing ownership, health, armor, inventory, fuel, collision and equipment.

## Shared physical support mechanic

- **Universal movement behavior:** an entity standing on a moving drone's solid top surface is carried by its actual motion. This is not restricted to CHARIOT. Players, other living entities (including mobs), dropped items and supported tripod structures may be passengers/cargo. Ordinary relative walking, jumping, item interaction and standing must remain possible for riders. Carrying a tripod with a turret drone on its seat is an explicitly desired composition.
- Physical contact/support, world and entity collisions, gravity and fall damage must remain meaningful. No arbitrary passenger teleportation, blanket damage immunity, invisible floor or fake collision platform beyond actual drone surfaces. A rider can leave the edge, jump off, lose support, be displaced or be injured when the formation breaks.
- A passenger's own actions, weapons and squad control remain available. Riders do not all become pilots; only the authorized docked command player controls the chariot. Keep passenger movement and presentation synchronized on both server and clients.
- No additional resource consumption or weight penalty is imposed for carrying the player or passengers; ordinary individual drone flight fuel/equipment constraints apply. A single powered drone is sufficient to carry a player. Carrying capacity is a consequence of actual geometry/available surfaces, not an invented load-progression mechanic.

## Activation, structure and flight

- `CHAR` is the approved short-code [action item](../planning/BLOCK-009.md). The human player uses it to configure/enter CHARIOT with their active squad; no underfoot triple-click or compulsory item cost. Using the control to return to ordinary formation is a proposed reversible UI default. The precise preset selector is open.
- Choose from predefined structures, never arbitrary custom schematics in the initial system. Start with a small lift/flat platform; scale to larger horizontal decks and armored/turret-equipped airships using appropriate presets and the available drones, subject to the existing squad cap. Size and shape are predetermined by presets and population; no user-authored or independently resizable 3D schematic editor in this scope. Large multi-layered airships are an aspiration to validate, not a guaranteed performance target.
- A designated structural drone offers a recognizable pilot docking surface. When the authorized player physically walks or jumps onto that surface, they dock and are locked to the control position until they jump off or support is lost. No remote teleport to the pilot station. Other passengers walk normally. Exact visual indicator and re-docking debounce are open.
- Docked movement input controls the formation, not the human's world-relative walking. WASD moves it relative to the player's facing: forward is the look vector, including pitch; backward reverses that direction, and lateral strafe follows the facing-relative horizontal axes. Looking up/down controls the direction of flight, not the physical pitch of the deck. The formation remains **horizontal relative to the world** even during ascent/descent; yaw can follow heading. No Creative-style jump/shift ascension or descent. Space/jump undocks; Shift is not a vertical flight control.
- Releasing directional movement input should decelerate toward hover; exact acceleration, aiming/steering UX and braking are playtest tunables. No faster-than-member group movement: chariot speed is limited by the **slowest participating drone** under its actual conditions. Normal powered flight, fuel, obstacles and collision continue to matter. Do not presume free thrust, a new vehicle propulsion model or a mass-based fuel surcharge.
- Movement and formation transitions use [shared formation behavior](../design/FORMATIONS.md), with the horizontal chariot deck exception. Obstacles can require safe route adjustment or temporary restructuring; never phase an occupied deck through solid blocks or promise continuous support when physical geometry makes it impossible. Exact passenger-aware navigation and docking failure diagnostics require playtesting.

## Structural and combat roles

- Structural drones maintain the platform and **do not fire weapons** while serving that role. Do not let independent aim/recoil or ordinary self-defense make a support member abandon its position or start firing. They remain physically vulnerable.
- Separate designated TURRET drones may be affixed to tripods supported on top of structural drones; they fly with the chariot as riders on those physical supports. Use actual tripod items, ordinary turret attachment, gearing, targeting, line of sight, recoil/health rules and ownership. A turret drone is not automatically a structural shooter. Validate moving tripod support as a general physical interaction, not a magically braced laser.
- Different drones can be assigned compatible transient roles as prescribed by presets; there is no permanent pilot/structural/turret drone type. Keep armor, fuel, inventories and wear local to each unit.
- Ordinary shared squad actions may be used wherever physically compatible; no moves are exclusive to a formation solely because it is CHARIOT. A piloting human should be able to aim/use items and direct available nonstructural squad capabilities without surrendering the lock. An independent heading lock and special chariot steering UI were discussed but are not approved requirements.
- Dedicated remote-drone piloting of a passenger-carrying CHARIOT is **not currently approved**. [REMOTE_CONTROL](../design/REMOTE_CONTROL.md) may command moving airship-shaped formations; the universal fact that a rider can stand on a moving drone is separate from a dedicated remote passenger-chariot mode.

## Damage, loss and recovery

- Take damage on each real drone, with existing armor, destruction and death-explosion mechanics. When supporting drones are destroyed, **downsize/reconfigure** the structure to suit the remaining members; do not conjure replacements or preserve an impossible platform geometry. Preset downsizing algorithm and routing are open; all movement is physically executed.
- Destruction of the docked pilot drone immediately releases the docking lock. Another eligible nearby drone becomes the designated pilot station if available, but the player must physically reach it to dock. **There is no automatic catch, rescue, teleportation, automatic docking onto a replacement, invulnerability or fall-damage protection.** Falling from the sky is an intentional consequence of losing the support/pilot drone in combat. If no replacement is available, the chariot cannot be piloted until a valid station is available.
- Loss of a supporting drone, tripod, fuel or other prerequisite may leave a real gap or cause carried entities to fall. A structural collapse cannot silently move passengers to safety. Treat actual damage, death and resource exhaustion under existing universal mechanics; do not reduce death risk merely to make the vehicle comfortable.

## Future validation sequence (not an implementation ticket)

1. A powered drone carries a walking, jumping and stationary player; controlled upward/downward displacement, dropped items and mobs; vehicle/contact collision, client interpolation, latency, save/reload and ordinary fall damage.
2. Single-drone docked control: directional movement, pitched flight vector while level, jump disengagement, owner-only controls, fuel loss and explicit physical boarding.
3. Multiple drones maintain a horizontal deck and move at the slowest member's speed without a passenger fuel surcharge; passengers walk and use their own items/squads.
4. Verify a carried tripod and mounted TURRET work as actual moving entities; structural drones never shoot.
5. Destroy nonpilot and pilot drones at altitude: downsizing/replacement station, actual unsupported falls, no magical catch. Test passenger departure, constrained geometry, high-latency multiplayer ownership and combat.
6. Benchmark large formations before claiming a 100-drone airship is practical. When a later ticket is written, require a verified resettable premade riding/airship playtest environment under AGENTS.md.

## Open details

Preset-specific geometry, docking visual/interface, speed acceleration and braking, exact turret transport mechanics, unmanned behavior, passenger-aware obstacle routing, landing/boundary behavior, chariot deactivation mechanics, action integration and recovery/persistence details. None of these reopen the approved speed, horizontal deck, no extra passenger cost, or no automatic rescue decisions.
