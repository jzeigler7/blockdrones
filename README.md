# Blockdrones

Blockdrones is a standalone Minecraft Java Edition mod about intelligent, resource-constrained drone civilizations. The [unpowered drone foundation](docs/planning/BLOCK-001.md) is the first step toward Personal Guardian.

To try it, run `.\gradlew.bat runClient`, create a Creative world with commands enabled, aim at an empty spot on the ground a few blocks ahead and enter `/blockdrones spawn`. Look directly at the cube to see its ID. Flight, fuel, menus, equipment and combat are future work.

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
3. [Drone entity](docs/design/DRONE_ENTITY.md), [Drone GUI](docs/design/DRONE_GUI.md), and [DEFEND_PLAYER](docs/catalogs/DEFEND_PLAYER.md) — current behavioral specifications and tunable defaults.
4. [Domain model](docs/design/DOMAIN_MODEL.md) and [glossary](docs/design/GLOSSARY.md) — approved terminology and domain rules.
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
