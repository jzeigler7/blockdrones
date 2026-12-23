# Blockdrones

Blockdrones is a standalone Minecraft Java Edition mod about intelligent, resource-constrained drone civilizations. The [universal drone](docs/planning/BLOCK-001.md) supports [fuel and hover](docs/planning/BLOCK-002.md), a [drone inventory and a civilization panel](docs/planning/BLOCK-003.md) on the way to Personal Guardian.

Run `.\gradlew.bat runClient` and create a Creative world. No cheats or chat commands are needed.

1. Search the Creative inventory for **Drone Placer** and **Coal**. Use the placer on a block face.
2. Right-click your drone, shift-click coal into its inventory and press the square power icon beside the hearts. The icon glows light blue when powered and red when off. Remove its support block to test hovering.
3. Press **K** in-game to see your loaded drones and control power remotely. Switching off an airborne drone makes it fall.
4. Search Creative for **Drone Armor**. Shift-click a piece from your inventory in the nearby drone menu to equip it. Check the armor sprite and its wear bar. See the [armor playtest](docs/planning/BLOCK-005.md).
5. Equip a normal **Chest** in the chest outline beside the armor. The two new rows at the top double cargo from 18 to 36 slots. Empty those rows to remove the chest.

Each tier has a hollow frame icon and a matching shell. The eye and circuitry light up in a color derived from the owner. The four front lights show health, estimated hover time, free cargo slots and danger, from left to right. **Danger stays dark** until drones can perceive threats. All lights go out on shutdown or exhaustion. See the [visual guide](docs/planning/BLOCK-006.md).

**Destroyed drones explode and can damage terrain.** Lethal falls and water count. An empty drone deals half an ordinary creeper's blast damage. TNT and gunpowder increase it. Keep tests away from builds. See [BLOCK-004](docs/planning/BLOCK-004.md) for the drop rules and a Creative playtest.

## Trying the integrated laser

To revisit the **BLOCK-007 Laser Range**, use the [restore instructions](docs/planning/BLOCK-007.md#laser-range) before opening the development client. In other Creative worlds search for **Module**. Shift-click to equip Extraction, Agricultural and Combat modules. A second module in the same family goes to cargo.

Open a powered drone with **IDLE**, choose **Laser settings** and click the mode button to cycle from **Harvest** through **Standard**, **Rapid**, **Cluster**, **Cannon** and **Ring**, then press Esc. Stand beside the drone, aim at a block or entity and press **V**. Stay within interaction range through the shot. This test key is Creative-only. Green harvests drop real loot where the block was. Orange shots can hit friendly targets and damage terrain. See the [laser specification](docs/design/LASERS.md). Leave air between the drone and its block target. The drone turns smoothly before each beam. Hold **V** in Rapid to keep firing while you move the crosshair. Release to stop. Ring automatically fits its plane to nearby visible enemies. Edit shot count and fallback angles on the settings page and click **Apply Ring**.

## Trying TURRET

Open a powered drone, expand **IDLE** and select **TURRET**. Select **IDLE** again to stop it. It can equip a usable combat module and deploy a tripod from cargo if needed. Open **TURRET settings** to choose the allowed modes and change the default critical-health behavior from **Escape and fire** to **Hold position**. The drone flies to the nearest free visible tripod or tripod cart within five blocks on each axis and engages visible threats within ten blocks. Destroying the stand leaves [TURRET](docs/catalogs/TURRET.md) running with recoil. Removing the module ends it.

For rail defense, combine a **Minecart** and **Drone Tripod** in any crafting grid or find **Minecart with Tripod** under Tools & Utilities. Place it on rails with one full block clear above it. Select **TURRET** on a nearby equipped drone. A loaded cart fits a two-block tunnel and stops before a one-block opening. **IDLE** and emergency escape undock the drone. The drone keeps its tunnel angle on exit until it needs to aim again. Try the five tracks in **[Drone Circuit Lab](docs/planning/HANDOFF.md#drone-circuit-lab)**. The fifth track loops through four curves, a climb, a glass bridge and a covered descent.

In open flight a retreating drone keeps firing. During a tunnel escape it cuts with green and seals the entrance with red. It tries to recover the first cut's drop and can spend one ordinary building block from cargo as backup.

Restore **[Drone Escape Lab](docs/planning/BLOCK-007.md#drone-escape-lab)** to compare a Ring sweep at three elevations, chest locking, automatic equipment, Rapid fire during ascent, tunnel cutting and sealing, escape routes and instant recoil. Cannon whistles and shakes during its five-second charge, then kicks back 7.5 blocks in open space. A Drone Tripod absorbs the kick. Cannon still costs 2 HP and the drone refuses lethal recoil.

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
