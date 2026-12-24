# Living directive catalog

Phase II — owner review, December 16, 2026. This is a design register, not an implementation backlog or a frozen API. Names are working identifiers. Inclusion means a behavior is desired or worth investigating, not that its detailed contract is approved. Expand, consolidate, or retire entries as design evolves. This document supersedes the action-first sequencing in the earlier domain model, but does not change its approved ownership and hierarchy rules.

## 1. Shared behavioral contract

- Define behaviors top-down: directives first, then derive reusable actions, then specify the common entity mechanics. Granularity is determined case by case, not by a universal rule about duration or number of actions.
- Exactly one active directive per drone; future assignments may be queued and temporary interruptions suspend/resume work via a stack. Preserve meaningful runtime state across restarts. Each directive specifies its own completion, failure, retry and interruption behavior.
- A directive is a parameterized instruction. A concrete operation such as firing a combat laser, harvesting a block or placing a block is an action, not a separate high-level directive merely because several behaviors use it.
- Shared actions must have consistent mechanical costs, targeting rules, visual effects and sounds regardless of the current directive. Block breaking/harvesting uses green and placement uses red, as specified in [LASERS.md](../design/LASERS.md); exact sounds remain open.
- All drones remain the same underlying entity. Specialization is through assignments and equipment, not hardcoded classes. Maintain real inventories, physical resource costs, equipment durability, fuel constraints and unobstructed physical perception.
- Drones normally defend themselves when threatened, including routine workers. A drone already protected by an escort may not need to engage. Tactical commanders should be able to set engagement/retreat policies for military groups. Drones should be capable of fleeing when they judge death likely. Exact threat and survival thresholds, escort effectiveness and interruption priorities are open.
- Hybrid maintenance: drones detect low fuel, damage or broken equipment; their superior coordinates refueling, recovery and equipment provisioning. Emergency behavior when fuel is critically low, or when no superior is available, remains open.
- Managers delegate assignments. Coordinated groups may use shared planning/controller logic instead of every member separately computing group-level decisions. No formal group membership for all drones is required. Individual movement and actions still obey the same mechanics.
- IDLE should allow powered-down inactivity with no fuel consumption and loss of antigravity. Minecart riding is intended to consume no onboard movement fuel. Rail infrastructure still requires real construction and maintenance. Other fuel details are open.

## 2. Catalog — desired candidates

Descriptions below record the owner's directions and indicate details to specify. Parameters and completion rules are suggestions unless explicitly stated. Each entry remains subject to review.

### Basic behavior and navigation

| Working directive | Purpose and scope | Details to define |
| --- | --- | --- |
| IDLE | Power down and remain inactive; stop consuming fuel and lose antigravity. | Safe landing, falling, wake-up, threat detection and unassigned default behavior. |
| [FOLLOW](../planning/BLOCK-008.md) | Powered drones fly in rows at eye level with stronger armor outside. They follow the owner's route through forks and winding staircases in single file, reverse and explore local exits. They can temporarily remove wooden panels and, as a last resort, use extraction to open and restore one plain block. Tap Caps Lock to select one or hold to sweep within 64 blocks. Double-tap to dismiss the squad or, if empty, call the nearest 100 visible powered drones within 64 blocks. The hotbar counter fades at zero. | Test [long-range calls and the counter](../planning/BLOCK-008.md#drone-call-lab), [100-drone squads](../planning/BLOCK-008.md#drone-hundred-lab), [mid-stair reversals](../planning/BLOCK-008.md#drone-turnaround-lab), [stairs and stacked floors](../planning/BLOCK-008.md#drone-stair-lab), [branching halls and repairs](../planning/BLOCK-008.md#drone-indoor-lab), [blind corners](../planning/BLOCK-008.md#drone-corner-lab), [backtracking and recruitment](../planning/BLOCK-008.md#drone-return-lab), [passages](../planning/BLOCK-008.md#drone-passage-lab) and [detours](../planning/BLOCK-008.md#drone-pathfinder-lab). |
| [CHARIOT](CHARIOT.md) | Owner-approved future squad directive: form a horizontally level moving platform of real drones, physically carry passengers and control it from a designated docking drone via player movement and gaze; optionally carry separate tripod-mounted turrets. | Moving solid support, pilot docking, slowest-member speed, downsizing and no automatic fall rescue; see canonical design. Separate ticket required. |
| MOVE | Travel to a coordinate, individually or in formation, by flight or transportation infrastructure. | Arrival tolerance, routing, obstacle failures, mode selection, group coordination. |
| SURVEY | Travel in a direction and obtain geographic/map information; encompasses EXPLORE concept. | Range, survey extent, observation model, map output, completion, ownership and visibility of information. |
| PATROL | Traverse an assigned route or area, particularly to defend transportation networks. | Route, repeat policy, engagement rules, handoff to combat. |

**Player control mode (not an ordinary autonomous directive):** [REMOTE_CONTROL](../design/REMOTE_CONTROL.md) is an owner-approved future direct piloting session with a vulnerable human body, unlimited cross-dimensional connection, real drone capabilities and an independent remote squad using the [shared formations](../design/FORMATIONS.md). It does not alter autonomous communications/authority. A separate implementation ticket is required.

### Resource acquisition

| Working directive | Purpose and scope | Details to define |
| --- | --- | --- |
| MINE | [Single exposed block](../planning/BLOCK-009.md) implemented. Equipment and cargo constrain the current single cut. Legacy mining/visual harvesting are strong reference candidates. Multiple squads may work in separate areas for a facility. | Resource priorities, excavation and exploration policy, boundaries, quota, behavior when inventory fills/equipment breaks, delivery and reporting. |
| LOG | [Tap a trunk](../planning/BLOCK-009.md#drone-grove-lab) for one tree or hold for more visible trees. Enter the base, clear wood and foliage, collect drops and idle. | Configurable regions, coordinated workers and complex trees. |
| PLANT_TREES | PLNT sends one sapling carrier to one site or a bounded set of visible sites. Apply carried bone meal after planting. | Coordinated planting and custom spacing. |
| FARM_CROPS | Harvest mature wheat, carrots, potatoes and beetroot in a connected patch. A lone farmer cuts before bulk pickup. A crew can collect while teammates keep cutting. Replant the batch from cargo before fertilizing the last bed and harvesting its regrowth. Idle on full cargo. | Additional crop types, irrigation and facility interface. |
| HUNT | Pursue designated mobs for desired drops. | Target selection, loot acquisition, search limits, combat delegation and failure. |
| PILLAGE | Enter a village and extract items from discovered chests. Reference legacy implementation selectively. | Village bounds, chest discovery under line-of-sight constraints, target filters, inventory limits, ownership, completion. |

HARVEST should be a reusable action rather than a high-level directive. COLLECT and SALVAGE as standalone directives are uncertain; item pickup and material recovery can be shared actions. Do not assume that the legacy pillage implementation's discovery mechanism is valid for the new perception rules.

### Construction and industry

| Working directive | Purpose and scope | Details to define |
| --- | --- | --- |
| CONSTRUCT | Major foundational behavior: build a schematic using actual materials, potentially with several cooperating builders. | Site selection, material reservations, dependencies/order of placement, work partitioning, concurrency, completion, recovery. |
| DECONSTRUCT | Dismantle specified structures or portions of them. | Authorization, material recovery, scope, sequencing. |
| REPAIR_STRUCTURE | Physically restore damaged facilities using materials. | Damage detection, schematic comparison, prioritization and repair completion. |
| CRAFT | Produce specified items. | Recipes, workstations, inputs, quantities, output handling. |
| SMELT | Process resources in furnaces. | Fuel, batches, output retrieval and monitoring. |
| MANUFACTURE_DRONE | Create new faction-owned drones, ultimately within dedicated manufacturing facilities. | Recipe, manufacturing process, equipment, labor, ownership inheritance and initial assignment. |
| BREW | Produce potions using brewing infrastructure. | Recipes, inputs, batching and outputs. |
| ENCHANT | Enchant equipment using applicable Minecraft mechanics. | Enchantment selection, cost, infrastructure and feasibility. |

Construction intelligence may eventually use advanced planning or learning; do not require ML for the first working implementation. Facility schematics and automatic mob farm designs can be researched and validated separately; physical materials and normal world constraints still apply.

### Logistics

| Working directive | Purpose and scope | Details to define |
| --- | --- | --- |
| TRANSPORT | Act as courier for authorized transfers of actual items. | Origin/destination, cargo, mode, reservations, loss and delivery acknowledgement. |
| DEPOSIT | Place items into authorized storage. | Item selection, quantities, destination, capacity and blocked outcomes. |
| WITHDRAW | Retrieve authorized items from storage. | Access, quantity, availability, reservations and blocked outcomes. |
| DISTRIBUTE | Deliver specified supplies to multiple recipients. | Allocation, recipient sequence, priority and incomplete deliveries. |
| SORT | Organize storage contents. | Sorting rules, capacity, inventory consistency and authorization. |

Facility ports should support inbound/outbound item and drone flows, with monitoring for resource accounting. A port/import-export manager may coordinate transfers as a subordinate of the facility manager; exact directive and interface are open. Rail tunnels can transport drones and items; minecart item transport reduces courier travel but exposes physical cargo and infrastructure to in-game theft and damage. Security is an important facility/route design requirement. No item teleportation or implicit resource creation.

### Combat and defense

These are desired behavior families, not a settled list of distinct directive classes.

| Working directive / family | Purpose and scope | Details to define |
| --- | --- | --- |
| [TURRET](TURRET.md) | First implemented directive. Dock on a visible tripod and engage nearby enemies using the allowed orange modes. | Tune target priorities and Ring after playtesting. |
| KILL | [Explicit order](../planning/BLOCK-009.md) to pursue one selected hostile mob. Ends in IDLE. | Further combat policy remains open. |
| DEFEND_PLAYER | Planned guardian directive. Follow and protect the assigned player from vanilla hostile mobs. See [detailed specification](DEFEND_PLAYER.md). | Stage baseline solo protection before group and item-enabled tactics; tune in playtests. |
| ATTACK | Engage designated hostile targets. | Single versus multiple mobs, drone opponents, range, targeting, engagement and completion. |
| SELF_DEFENSE | Respond to immediate threats during other assignments. | Threat detection, whether protected by escort, attack versus flee, resume prior directive. |
| GUARD / DEFEND | Protect a facility, entity, location or position. | Guard radius, threat assessment, patrol versus stationary defense, response and persistence. |
| ESCORT | Protect designated moving drones, cargo or groups. | Protection coverage, relative movement, engagement, handoff and loss conditions. |
| RETREAT | Disengage and move to safety. | Safety target, urgency, fuel, destination and subsequent recovery. |
| INVADE | Participate in capturing hostile facilities. | Command structure, capture mechanics, objective termination and coordination. |
| INTERCEPT | Engage approaching threats. | Target identification, response range, termination and fallback. |
| [FORMATION](../design/FORMATIONS.md) / group combat | Owner-approved shared preset library, adjustable spacing, independent rotation, command-unit anchors and fluid obstacle regrouping; supports human, remote and chariot squads where physically applicable. Seventeen named player formation actions including HSQR (default) change the saved player-specific preference without replacing a drone directive or temporary tactic. | Exact slot algorithms, additional parameter controls, tactical roles and autonomous military policy remain open. Separate ticket required. |
| HOLD_POSITION | Maintain assigned position if needed. | Whether this is a separate directive, an action or a guard parameter. |

Combat architecture is open. The owner wants distinct behavior for single ordinary mobs, groups of mobs, individual opposing drones, and organized fleets/armies. These may be separate directives, policy variants of a common combat directive, or a small high-level family backed by reusable tactical logic. Shared group planning is desired to avoid duplicated computations. Laser firing remains an action; combat maneuvers and numerical balance are separate design topics. Survival behavior should include the ability to flee, with local judgment and applicable commander policies.

### Maintenance and equipment

| Working directive | Purpose and scope | Details to define |
| --- | --- | --- |
| REFUEL | Replenish energy from available, authorized fuel. | Fuel threshold, source, consumption, reserve and failure. |
| REPAIR_SELF | Recover drone health. | Maintenance facility, cost, availability and completion. |
| REPAIR_EQUIPMENT | Restore equipment durability. | Repair methods, costs, replacement policy, eligibility. |
| REEQUIP | Acquire and install specified equipment. | Equipment eligibility, authorized issue/return and inventory rules. |

A superior normally coordinates maintenance after a drone detects a need. Automatic emergency response and behavior for personal assistants or sovereigns without drone superiors require a separate rule.

### Command and management

| Working directive / family | Purpose and scope | Details to define |
| --- | --- | --- |
| MANAGE_FACILITY | Coordinate subordinate personnel, physical inventories, production needs and authorized imports/exports. | Facility-specific policies, staffing, task allocation, inventory reporting and escalation. |
| COMMAND_FORCE | Coordinate an organized military force. | Formation control, delegation, tactical planning, reassignment and group state. |
| GOVERN | Direct an autonomous faction through the hierarchy, using aggregated operational and economic information. | Strategic planning, allocation, interface, bounded knowledge and succession. |
| COMMAND | Generic subordinate coordination, if useful independently. | Whether it adds anything beyond specialized manager directives. |
| MANAGE_LOGISTICS | Coordinate transfers, if separate from facility and port management. | Responsibilities and boundaries; not confirmed as independent directive. |

The sovereign should be able to access subordinate operational/economic information for civilization-wide resource planning. This supports hierarchical allocation without requiring peer-to-peer discovery broadcasts or magical physical perception. Exact telemetry scope and freshness remain open.

## 3. Facility and infrastructure implications (cross-reference future catalog)

- Configurable mines and possible mining squads; forestry operations and potentially large artificial indoor forests; separate crop facilities; underground and aerial facilities supported where practical.
- Specialized automatic hostile mob farm variants, using validated Minecraft schematics; physical protection and resource collection should matter.
- Drone factories, maintenance centers, equipment provisioning and storage remain important.
- Facility ports and authorized transfers; rail tunnels with item and drone transport, security patrols and potential defensive nests.
- Construction teams should share work and use real resources, with no duplicated material consumption or conflicting placement.

## 4. Specification template (for later individual review)

For every selected directive, document:

1. Identifier, purpose and expected behavior.
2. Parameters, defaults and valid ranges; who can assign/configure it.
3. Preconditions and resource/equipment requirements.
4. Execution flow and shared actions; group coordination if applicable.
5. Completion and termination conditions; report success, failure, cancellation or blocked state as appropriate.
6. Interruption, suspension and resumption; what state is preserved.
7. Failure handling, retries and escalation, explicitly chosen for this directive.
8. Observable UI/debug state and acceptance tests.

This is a documentation convention, not a mandate for a specific Java interface or a formal task hierarchy.

## 5. Open decisions and next review

- FOLLOW and TURRET are implemented. [Repeated right-clicks](../planning/BLOCK-009.md#repeat-orders) add available followers to FARM_CROPS, LOG and RCLW. [Contextual dispatch](../planning/BLOCK-009.md) includes MOVE, an unbraced or exact tripod assignment, single-block MINE, local FARM_CROPS, LOG and one-target KILL. PLNT, [ARMR](../planning/BLOCK-009.md#drone-stride-lab) and [RCLW](../planning/BLOCK-009.md#repeat-orders) are temporary FOLLOW actions. DEFEND_PLAYER and general mining remain future work.
- Settle combat policy architecture later with concrete combat scenarios; do not create a separate directive for every enemy count or hardcode every maneuver.
- Define powered-down IDLE wake/landing behavior, general unassigned behavior, emergency fuel and maintenance fallback, and what constitutes valid protection by an escort.
- Decide the division between facility, port, force and general command directives; avoid duplicative management abstractions.
- Resolve SURVEY outputs and access rules without violating physical line of sight, and facility capture and routing semantics as related systems are designed.
- Define universal movement, fuel, health, equipment, perception and item-use mechanics in their own shared specification. Do not duplicate those rules in each directive.

Catalog entries are living and tentative unless expressly marked owner-approved and specified in a linked design. No implementation or numerical balance is authorized merely by appearing in this file.
