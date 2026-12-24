# Drone GUI — initial specification

Owner review: 2026-12-17. The owner approved the earlier interactive GUI concept as a prototype template, not pixel-perfect final art. Preserve the general layout and information architecture. Use Minecraft-native inventory/menu behavior where possible; server is authoritative.

## Owner direction on 2026-12-18

After reviewing the BLOCK-002 commands, the owner found the proposed interaction cumbersome even for testing. This was feedback on the design before a personal client playtest. Gameplay and manual playtests should work without chat commands. The player chooses objectives, and the drone handles individual movements. Keep low-level flight steps in automated tests. Do not add directional buttons to the menus.

## Squad counter

[BLOCK-008](../planning/BLOCK-008.md#drone-call-lab) adds the owner's current FOLLOW count and capacity above the right side of the hotbar, for example `8/100`. It sits above the vanilla status bars, hides with F1 and stays hidden in spectator mode. The server sends the owner a count when membership changes, including loaded and unloaded members. When the last drone leaves, `0/100` holds for 1.5 seconds and fades over 0.75 seconds. Joining during the fade restores the live count right away. Starting without a squad shows no counter.

## Civilization panel

Provide a civilization-wide control panel accessible from gameplay at any time, independent of the player's proximity to a drone. Organize it around five views.

| View | Purpose |
| --- | --- |
| Map | 2D world map annotated with known facilities and mod-relevant features. Respect discovery and visibility rules. |
| Drones | All owned drones with comprehensive status and individual power controls. |
| Units | All multi-drone units and their members. |
| Facilities | All owned facilities and their status. |
| Resources | Civilization-wide holdings and availability. |

The owner approved [BLOCK-003](../planning/BLOCK-003.md) to start with loaded owned drones and remote power. Full coverage of unloaded drones needs a later decision on stale status, persistence and control delivery. Avoid force-loading or discovering hidden terrain to populate the UI. Add the other views when their underlying systems exist.

## Individual drone menu

The owner's compact layout supersedes the initial status panel. Right-click an owned drone. Keep the drone ID, 18 cargo slots, player inventory, [armor](../planning/BLOCK-005.md), three [module slots](LASERS.md), hearts and remaining burn time on the main screen. Shift-click prioritizes matching equipment slots. Item bars show wear. The 16×16 power button glows light blue when on and red when off. Empty equipment slots use outlines of the armor, chest, pickaxe, sprout and sword. The separate exterior drone lights are unchanged.

Equip one ordinary Minecraft chest beside armor to show 18 extra slots above the original two rows. The empty slot shows a three-quarter chest outline with the latch on the right face. A single occupied extra slot locks the chest, even when there is space in the original rows. Empty both extra rows before removing or swapping the chest. Keep all slot IDs stable. Inactive slots must reject input on both sides. Both banks participate in fuel selection, equipment swaps, drops and the free-space indicator.

The dropdown assigns **TURRET** or clears the directive with **IDLE**. The adjacent button opens **TURRET settings** for the allowed modes, critical-health policy and Ring configuration. If assignment fails, show the reason and keep settings accessible for correction. Choose TURRET again to retry. While IDLE, Creative owners have **Laser settings** for manual test mode and Ring configuration. Keep inventory interaction on the main screen. Omit diagnostic text, power labels, numeric health and wear, dock status, cooldowns and mode readouts there.

## Tabs / sections
| Section | Initial content |
| --- | --- |
| Inventory | Drone inventory (18 slots default), player's inventory/hotbar, specialized armor and three dedicated Extraction, Agricultural and Combat module equipment slots per [LASERS.md](LASERS.md) and [BLOCK-007](../planning/BLOCK-007.md). Additional future equipment placeholders may be omitted or disabled; no fake functionality. One chest expands storage to 36 slots. |
| Directives | Select TURRET in the menu or assign [FOLLOW](../planning/BLOCK-008.md) with Caps Lock. The button displays the current directive. Select IDLE to disengage one drone. Future work includes DEFEND_PLAYER and queued and suspended assignments. |
| Status | Hearts, burn time, illuminated power button, equipment wear bars and directive selection. |

The actual in-game UI should support normal item movement, equipment validation and appropriate item stack limits, not just a read-only inventory visualization. Preserve contents on close, reconnect and server restart. Use stable entity identity to route requests. Validate all updates on server, including ownership, interaction distance, allowed item types, entity still alive, and applicable directive parameters. Handle destruction/invalidated menu gracefully. Exact range and layout are adjustable.

## Design intent
Prioritize a functional, readable interface over final styling. Expose enough of the state to diagnose following, combat, fuel and equipment problems during field tests. Debug values must come from real state. Distinguish unknown or unavailable values from zero. Avoid expensive per-tick full-world scans or broadcasting private state to unrelated clients. Keep civilization-wide management in the separate panel.

## Acceptance checks
- Open the owned drone menu and identify it consistently across save/load.
- Insert, remove and equip permitted real items; reject invalid/unauthorized operations.
- Assign supported directives, observe the active directive and real action change, and manually control power.
- Health, fuel, equipment and directive choices reflect actual server state.
- Two players cannot modify each other's drones; test disconnect/reconnect and death while GUI is open.

## Squad actions

[BLOCK-009](../planning/BLOCK-009.md) adds a separate **J** console, with a remappable gameplay binding, code list, Enter to equip and Esc to cancel. The hotbar shows session-only controls over empty slots. Q clears the selected control. Selecting the same code again finds the existing slot. To move a control, clear it, select an empty slot and enter the code again. Filling the slot with a real item, dying or disconnecting clears it. Inventory and container screens only show physical stacks. The drone menu reports finite orders while active. Temporary maneuvers keep FOLLOW displayed.

**Approved future formation controls (2026-12-24; not implemented):** the same action console will include the [17 persistent formation codes](FORMATIONS.md#approved-player-formation-action-codes), including `HSQR` to restore the existing default geometry, alongside `CHAR`, SHEL, WALL and other squad actions. Equip the reusable virtual control and right-click to set the player's saved `currentFormation` (even without followers); provide concise confirmation of the selected formation. The selected preset is distinct from the ephemeral hotbar control and temporary maneuver. Q, dismissal and logout clear only the relevant transient state, not the saved formation. A subsequent squad uses that preset and regroups into it after compatible temporary actions. Actual code registration, persistence and movement require a separate approved implementation ticket.
