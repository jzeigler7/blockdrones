# Drone GUI — initial specification

Owner review: 2026-12-17. The owner approved the earlier interactive GUI concept as a prototype template, not pixel-perfect final art. Preserve the general layout and information architecture. Use Minecraft-native inventory/menu behavior where possible; server is authoritative.

## Access and header
Proposed interaction: right-click an owned drone to open the menu. Display stable drone ID, owner, faction color/name where available, active directive and power state. Authorization for other players to view or edit is not yet specified; default to owner-only mutations, with no unauthorized inventory changes or directive assignment. Read-only debug access may be a developer/admin feature. Do not expose enemy hidden data to ordinary players.

## Tabs / sections
| Section | Initial content |
| --- | --- |
| Inventory | Drone inventory (18 slots default), player's inventory/hotbar, specialized armor and orange combat laser equipment slots. Additional future equipment placeholders may be omitted or disabled; no fake functionality. Chest expansion to 36 slots when supported. |
| Directives | Current active directive; selector for IDLE and DEFEND_PLAYER; show queued/suspended assignments where supported; parameters for DEFEND_PLAYER as defined in its spec. |
| Status | Current/max health, fuel, power state, armor and weapon durability, ownership and superior where applicable. Manual power on/off. |
| Debug | Actual active directive, current action, target, visible threats, distance to owner, navigation state, interruption state, last transition or failure. |

The actual in-game UI should support normal item movement, equipment validation and appropriate item stack limits, not just a read-only inventory visualization. Preserve contents on close, reconnect and server restart. Use stable entity identity to route requests. Validate all updates on server, including ownership, interaction distance, allowed item types, entity still alive, and applicable directive parameters. Handle destruction/invalidated menu gracefully. Exact range and layout are adjustable.

## Design intent
Prioritize a functional, readable interface over final styling. Expose enough of the state to diagnose following, combat, fuel and equipment problems during field tests. Debug values must come from real state; distinguish unknown/unavailable from zero. Avoid expensive per-tick full-world scans or broadcasting private state to unrelated clients. Future faction management, economic dashboards, subordinate control and facility maps are out of scope.

## Acceptance checks
- Open the owned drone menu and identify it consistently across save/load.
- Insert, remove and equip permitted real items; reject invalid/unauthorized operations.
- Assign supported directives, observe the active directive and real action change, and manually control power.
- Health, fuel, equipment and debug information reflect actual server state.
- Two players cannot modify each other's drones; test disconnect/reconnect and death while GUI is open.
