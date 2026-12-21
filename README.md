# Blockdrones

Blockdrones is a standalone Minecraft Java Edition mod about intelligent, resource-constrained drone civilizations. The [universal drone](docs/planning/BLOCK-001.md) supports [fuel and hover](docs/planning/BLOCK-002.md), a [drone inventory and a civilization panel](docs/planning/BLOCK-003.md) on the way to Personal Guardian.

Run `.\gradlew.bat runClient` and create a Creative world. No cheats or chat commands are needed.

1. Search the Creative inventory for **Drone Placer** and **Coal**. Use the placer on a block face.
2. Right-click your drone, shift-click coal into its inventory and select **Turn on**. Remove its support block to test hovering.
3. Press **K** in-game to see your loaded drones and control power remotely. Switching off an airborne drone makes it fall.
4. Search Creative for **Drone Armor**. Shift-click a piece from your inventory in the nearby drone menu to equip it. Check protection and remaining durability beside the slot. See the [armor playtest](docs/planning/BLOCK-005.md).

Each tier has a hollow frame icon and a matching shell. The eye and circuitry light up in a color derived from the owner. The four front lights show health, estimated hover time, free cargo slots and danger, from left to right. **Danger stays dark** until drones can perceive threats. All lights go out on shutdown or exhaustion. See the [visual guide](docs/planning/BLOCK-006.md).

**Destroyed drones explode and can damage terrain.** Lethal falls and water count. An empty drone deals half an ordinary creeper's blast damage. TNT and gunpowder increase it. Keep tests away from builds. See [BLOCK-004](docs/planning/BLOCK-004.md) for the drop rules and a Creative playtest.

Power enables hover. Autonomous movement, weapons and combat are future work. The next planned [BLOCK-007](docs/planning/BLOCK-007.md) implements the [integrated laser and tool-module system](docs/design/LASERS.md), not the autonomous guardian directive.

## Development

Use Minecraft **26.3**, NeoForge **26.3.0.119** and a 64-bit **JDK 25**. With Java 25 selected, run these commands from the repository root in PowerShell.

```powershell
.\gradlew.bat clean build
.\gradlew.bat runGameTestServer
```

See the [development guide](docs/technical/DEVELOPMENT.md) for the approved toolchain, IntelliJ setup, client and dedicated server commands, and verification limits.

## Start here

For a new session, see the [current handoff](docs/planning/HANDOFF.md) for the latest verified state and remaining decisions.

1. [AGENTS.md](AGENTS.md) — persistent engineering rules and approval boundaries.
2. [Personal Guardian](docs/planning/PERSONAL_GUARDIAN.md) — first playable milestone and staged delivery.
3. [Drone entity](docs/design/DRONE_ENTITY.md), [Drone GUI](docs/design/DRONE_GUI.md), and [DEFEND_PLAYER](docs/catalogs/DEFEND_PLAYER.md), and [universal lasers and modules](docs/design/LASERS.md) — current behavioral specifications and tunable defaults.
4. [Domain model](docs/design/DOMAIN_MODEL.md) and [glossary](docs/design/GLOSSARY.md) — approved terminology and domain rules. See the [December 18 decisions](docs/design/2026-12-18_DESIGN_DECISIONS.md) for later design directions and their scope.
5. [Vision](docs/design/VISION.md), [gameplay](docs/design/GAMEPLAY.md), [economy](docs/design/ECONOMY.md), and [combat](docs/design/COMBAT.md) — broad ambitions and historical design context.
6. [Directive catalog](docs/catalogs/DIRECTIVES.md) and [catalog index](docs/catalogs/INDEX.md) — future possibilities; not a release checklist.
7. [Technical expectations](docs/technical/EXPECTATIONS.md), [legacy reference](docs/technical/LEGACY_REFERENCE.md), [roadmap](docs/planning/ROADMAP.md), [bootstrap assignment](docs/planning/BOOTSTRAP.md) and [open questions](docs/planning/OPEN_QUESTIONS.md).

## Authority and scope

The owner's latest explicit decisions govern. The initial guardian specifications take precedence over earlier preliminary gameplay values, the approved domain documents govern organizational concepts, and the roadmap governs sequencing. A proposed detail is not an approved permanent requirement; a long-term ambition does not belong in the initial build unless explicitly selected. The agent should flag real contradictions rather than quietly discarding requirements.

- **Intent / requirement:** stated by the owner; implementation details may remain open.
- **Candidate:** optional idea or proposed design, not a mandate.
- **Aspiration:** long-term target requiring validation.
- **Tunable:** accepted starting value for field tests; not final balance.
- **Open:** deliberately undecided.

The original handoff was consolidated on 2026-12-18. Preserve the existing Git workspace, IDE metadata and documentation. Consult the separate legacy repository only with explicit authorization.
