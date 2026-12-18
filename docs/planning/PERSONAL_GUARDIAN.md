# Personal Guardian — implementation scope and staging

2026-12-17. The owner wants a carefully specified first vertical slice, then iterative development, not exhaustive planning of the whole civilization. This milestone supersedes earlier action-first/MINE-first roadmap suggestions. Read the three companion specifications. DEFEND_PLAYER is the first selected gameplay directive in the living catalog. Existing directives remain prospective.

Suggested staging (not a rigid class design):
1. Bootstrap official mod template after technology approval. Establish repeatable builds, development client/server, test commands and version-specific documentation.
2. Universal entity: identity, ownership, persistence, one-block collision, powered flight/fuel, health and damage. Actual inventories and specialized armor/laser items, with Creative access for testing. Use menus for playtests and automated tests for individual movement steps. See [BLOCK-003](BLOCK-003.md).
3. Real GUI and basic directive execution (IDLE and DEFEND_PLAYER), manual power control, diagnostic state.
4. Following/navigation and baseline solo protection against vanilla hostile mobs: laser, targeting, damage/blast, safe shot selection, return to owner.
5. Refine threat prioritization, melee/ranged evasion, obstacles, water avoidance, damaged-unit separation, multi-defender coordination and configurable retreat policy.
6. Extend guardian tactics individually (green placement, ender pearls, potions, sponge, fishing rod, explosive payload as specified later). Test each; do not block initial playtesting on all extensions.
7. Playtest balance, persistence, multiplayer, performance; update documentation. Then select next feature based on experience.

Initial item scope is seven custom armor items plus one orange combat laser (eight equipment items); entity registration is separate. Spawn items, green placement equipment (if needed), recipes and additional tiers are not counted here. Do not invent item requirements. No advanced factions, industrial facilities, rail networks, mining directives, enemy-drone battles or ML required for this milestone.

Keep the shared action/mechanics boundaries, server authority, real inventories and no through-wall knowledge. Measure performance early; thousands of drones remain a long-term target, not a first-milestone guarantee. Use the legacy project only for specifically approved reference tasks. All tuning values are provisional; do not present the prototype as final balance or a tested implementation.
