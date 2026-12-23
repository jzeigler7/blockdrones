# Drone GUI — initial specification

Owner review: 2026-12-17. The owner approved the earlier interactive GUI concept as a prototype template, not pixel-perfect final art. Preserve the general layout and information architecture. Use Minecraft-native inventory/menu behavior where possible; server is authoritative.

## Owner direction on 2026-12-18

After reviewing the BLOCK-002 commands, the owner found the proposed interaction cumbersome even for testing. This was feedback on the design before a personal client playtest. Gameplay and manual playtests should work without chat commands. The player chooses objectives, and the drone handles individual movements. Keep low-level flight steps in automated tests. Do not add directional buttons to the menus.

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

[BLOCK-005](../planning/BLOCK-005.md) adds one armor slot in the status panel, distinct from the 18 cargo slots. Show protection, remaining and maximum durability, and fractional health. Shift-clicking armor from the player fills an empty equipment slot first. Extra pieces go to cargo. Shift-clicking equipped armor returns it to the player.

[BLOCK-007](../planning/BLOCK-007.md) adds the three module slots, family validation, usable wear readings and supported laser state to the existing menu. A directive can equip a required module from cargo when it starts. Preserve existing armor slot and 18 cargo slots.

The main menu keeps cargo, equipment, owner status, power and manual firing controls together. **Start TURRET** assigns the directive directly. **TURRET settings** opens its own screen with the allowed modes, live status, critical-health policy and [Ring settings](LASERS.md#ring). **Main menu** returns to the inventory. The Ring fields are also available directly on the main menu when Ring is selected. The mode button and manual test key are unavailable while TURRET is active.

Right-click an owned drone to access its inventory, status and power. This is the only player interface for depositing and withdrawing items. Both menus can switch power. Display stable drone ID, owner, faction color/name where available, active directive and power state. Default to owner-only access. Do not expose enemy hidden data.

## Tabs / sections
| Section | Initial content |
| --- | --- |
| Inventory | Drone inventory (18 slots default), player's inventory/hotbar, specialized armor and three dedicated Extraction, Agricultural and Combat module equipment slots per [LASERS.md](LASERS.md) and [BLOCK-007](../planning/BLOCK-007.md). Additional future equipment placeholders may be omitted or disabled; no fake functionality. Chest expansion to 36 slots when supported. |
| Directives | TURRET is the first active directive. Future work includes selectors for IDLE and DEFEND_PLAYER, queued and suspended assignments and the parameters in the DEFEND_PLAYER specification. |
| Status | Current/max health, fuel, power state, armor and module durability, laser mode/readiness where supported, ownership and superior where applicable. Manual power on/off. |
| Debug | Actual active directive, current action, target, visible threats, distance to owner, navigation state, interruption state, last transition or failure. |

The actual in-game UI should support normal item movement, equipment validation and appropriate item stack limits, not just a read-only inventory visualization. Preserve contents on close, reconnect and server restart. Use stable entity identity to route requests. Validate all updates on server, including ownership, interaction distance, allowed item types, entity still alive, and applicable directive parameters. Handle destruction/invalidated menu gracefully. Exact range and layout are adjustable.

## Design intent
Prioritize a functional, readable interface over final styling. Expose enough of the state to diagnose following, combat, fuel and equipment problems during field tests. Debug values must come from real state. Distinguish unknown or unavailable values from zero. Avoid expensive per-tick full-world scans or broadcasting private state to unrelated clients. Keep civilization-wide management in the separate panel.

## Acceptance checks
- Open the owned drone menu and identify it consistently across save/load.
- Insert, remove and equip permitted real items; reject invalid/unauthorized operations.
- Assign supported directives, observe the active directive and real action change, and manually control power.
- Health, fuel, equipment and debug information reflect actual server state.
- Two players cannot modify each other's drones; test disconnect/reconnect and death while GUI is open.
