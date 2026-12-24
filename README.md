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

## Trying FOLLOW

Aim at one of your powered **IDLE** drones up to **64 blocks** away and tap **Caps Lock**. To recruit several, hold the key once and sweep across them. Drones in front of you rise above you or pass to the side before settling into rows at eye level. Press **F5 twice** from first person to look back at the formation.

**Double-tap Caps Lock** to dismiss your squad to **IDLE**. With an empty squad, the same gesture calls your nearest visible powered drones within 64 blocks, including **TURRET** drones on stands or carts. Squads hold up to 100. Right-click reach is unchanged.

Watch the count above the right side of the hotbar. When the squad empties, `0/100` lingers briefly and fades. Try [Drone Call Lab](docs/planning/BLOCK-008.md#drone-call-lab) in Singleplayer to call a drone 61 blocks away, sweep across eight more and walk through a group of 100 incoming drones.

In **[Drone Pathfinder Lab](docs/planning/BLOCK-008.md#drone-pathfinder-lab)**, lead a follower through a closing gate, then call the group to see the strongest armor take the corners. Blocked drones can backtrack and fly around or over obstacles. Outside a known passage, they can search near the last place they saw you for up to eight seconds.

Walk through a narrow opening and the squad falls into single file. Keep walking until there is room behind you for the rows to spread out again. Try the doorway, glass tunnel and open double doors in **[Drone Passage Lab](docs/planning/BLOCK-008.md#drone-passage-lab)**. Drones need one full block of clearance. A single open door panel takes up part of that space.

You can also back through the same opening. Drones in your way back up with you, then move aside to let the rest of the squad through. Try sweeping and reversing in **[Drone Return Lab](docs/planning/BLOCK-008.md#drone-return-lab)**.

In a narrow tunnel you can keep walking around blind corners. The lead drone checks the way around each bend and the others follow the same path. Try the two-turn and four-turn tunnels in **[Drone Corner Lab](docs/planning/BLOCK-008.md#drone-corner-lab)**.

Your FOLLOW squad receives your route through branching tunnels even when everyone loses sight. Try **[Drone Indoor Lab](docs/planning/BLOCK-008.md#drone-indoor-lab)** for winding halls, rooms and a gate that seals behind you. Drones can temporarily take down obstructing wooden doors and trapdoors. If a narrow route seals completely, an equipped lead drone can cut one ordinary block as a last resort. The opening closes again once clear.

Walk up or down stairs to take the squad between floors. In **[Drone Stair Lab](docs/planning/BLOCK-008.md#drone-stair-lab)**, follow cyan up the straight flight, turn left twice at the orange landing and regroup on the top floor. Turn around and lead the squad back down.

You can turn around partway up a winding staircase. Start walking down and the drones reverse along the steps and wait to the sides at the bottom. Try the immediate return and the paused return in **[Drone Turnaround Lab](docs/planning/BLOCK-008.md#drone-turnaround-lab)**.

For a larger squad, try **[Drone Hundred Lab](docs/planning/BLOCK-008.md#drone-hundred-lab)**. Double-tap Caps Lock on diamond to call 100 drones at once. Walk to the end of the cyan strip after crossing the stairs so all ten rows have space to regroup.

## Squad orders in Survival

Open **Drone Squad Action Lab** as **Dev**. [The lab guide](docs/planning/BLOCK-009.md#drone-squad-action-lab) includes the reset command and station map. Double-tap Caps Lock at spawn and walk a few blocks along cyan, past the signs.

With both hands empty, keep the crosshair on the target. **Right-click** ordinary ground to send one follower to hover, **double-click** a block to mine it or **hold** to post an unbraced turret. Tap an empty tripod to dock, a ripe crop to farm or a hostile mob to pursue it. On a natural trunk, tap for one tree or hold for more visible trees. Tap the same ripe plant or trunk again to send another worker while there is room and work left. Crouch and double-click to mine a single natural log. A worker needs an Extraction module for logs. Each dispatch removes one drone from FOLLOW. Recall finished workers with Caps Lock. Use the drone menu to stop TURRET or dismiss and call the whole group.

Press **J**, type a code and press **Enter**. Aim and right-click to use the selected control. These temporary actions keep the drone in FOLLOW. The control is reusable. **Q** clears it. Real items always take priority over virtual slots.

| Code | Action |
| --- | --- |
| STD / RAP / CLU | Tap for one Standard shot, Rapid shot or Cluster burst. Hold to rotate ready drones as you sweep your crosshair |
| CAN | Tap or hold for Cannon fire. Each drone locks its own aim when charging starts |
| RING | One configured sweep |
| SHEL | Tap to lock in place while guards fly into a box. Right-click a guard or tap again to lift the front guards and release |
| PLNT | Aim at soil. Tap for one sapling or hold to send one carrier to plant its supply at visible sites |
| RCLW | Right-click a wall to send up to eight cutters. Tap again for one more per tap, up to 16 while cuts remain |
| WALL | Tap for 3 by 3. Trace the ground for three-high cover. Drag from the ground up and across for a vertical rectangle |
| ARMR | Right-click to equip the best available player armor from squad cargo. Replaced pieces go back to their carriers |

Try **[Drone Reliability Lab](docs/planning/BLOCK-009.md#drone-reliability-lab)** as **Dev**. Double-tap Caps Lock, tap the same ripe carrot four times with empty hands and fire CAN at the bullseye. Check all 21 beds before bone meal and the five-second charge.

Try **[Drone Cleanup Lab](docs/planning/BLOCK-009.md#drone-cleanup-lab)** as **Dev**. Double-tap Caps Lock, equip RCLW and tap the mixed wall once. Watch the iron cutters collect drops while the diamond cutter breaks obsidian.

Try **[Drone Wide Lab](docs/planning/BLOCK-009.md#drone-wide-lab)** as **Dev**. Double-tap Caps Lock on diamond, tap a ripe carrot four times and use RCLW nine times on the big wall. Farmers look down in flight. Recyclers work down separate columns and collect as each strip clears.

Try **[Drone Harvest Lab](docs/planning/BLOCK-009.md#drone-harvest-lab)** as **Dev**. Watch a powered drone pick up gold behind you, then double-tap Caps Lock on diamond. With empty hands tap the same ripe carrot four times. Watch the farmers keep their eyes pointed at the ground as they fly. One worker collects while the others keep cutting. Powered drones also pick up nearby loose items between orders.

Try **[Drone Reinforcement Lab](docs/planning/BLOCK-009.md#drone-reinforcement-lab)** as **Dev**. Double-tap Caps Lock on diamond. With empty hands, tap the same ripe carrot three times and the same oak trunk three times. Equip RCLW and tap the middle wall three times. Look for three farmers, three loggers and five recyclers.

Open **[Drone Crew Lab](docs/planning/BLOCK-009.md#drone-crew-lab)** as **Dev**. Double-tap Caps Lock on diamond. Repeat SHEL under the suspended lights. Use WALL on gold, then right-click any visible block of that wall with RCLW. Try the older panel on the right and the bend on the left. The column on emerald should remain. Players can still pick up nearby items first.

Open **[Drone Reclaim Lab](docs/planning/BLOCK-009.md#drone-reclaim-lab)** as **Dev**. Double-tap Caps Lock on diamond. Use SHEL repeatedly while turning. SHEL only forms and releases the box. Use WALL on the gold strip beside you, then RCLW on its face. Try RCLW on the older straight wall and the recorded bend. Keep clear of loose drops if you want the drone to pick them up.

Try **[Drone Stride Lab](docs/planning/BLOCK-009.md#drone-stride-lab)** as **Dev**. Double-tap Caps Lock. Test SHEL and walk forward on release. Use ARMR, then draw WALL rectangles on both orange strips. Clear the control with Q and tap the carrots or oak. The farmer replants the field before spending bone meal on the last bed.

Try **[Drone Grove Lab](docs/planning/BLOCK-009.md#drone-grove-lab)** as **Dev**. Double-tap Caps Lock on diamond. Test SHEL, sweep the range with STD and CLU, then move your aim while charging CAN. Clear the control with Q. Tap the carrots, tap the oak trunk and hold on the birch trunk. Use PLNT on the dirt. Workers spend carried bone meal on new plants. Farmers cut mature crops before collecting, replant and harvest again if growth succeeds.

Open **[Drone Volley Lab](docs/planning/BLOCK-009.md#drone-volley-lab)** as **Dev**. Double-tap Caps Lock and sweep RAP across the three targets. Click CAN twice on the same glass panel before the first shot fires. Both drones keep their aim if the first shot breaks the target. Clear the selected control with Q and tap the ripe carrots with both hands empty. Watch the farmer retrieve scattered drops before replanting.

Try **[Drone Rampart Lab](docs/planning/BLOCK-009.md#drone-rampart-lab)** as **Dev**. Double-tap Caps Lock on diamond. Select STD to bring armed followers forward and shoot from formation. Try SHEL in the clearing, then WALL on gold. With WALL selected, hold Use and sweep the crosshair across the cyan ground. Release to build from cargo. Each column costs three blocks. Start on visible ground. You can build right beside your feet.

## Trying the integrated laser

To revisit the **BLOCK-007 Laser Range**, use the [restore instructions](docs/planning/BLOCK-007.md#laser-range) before opening the development client. In other Creative worlds search for **Module**. Shift-click to equip Extraction, Agricultural and Combat modules. A second module in the same family goes to cargo.

Open a powered drone with **IDLE**, choose **Laser settings** and click the mode button to cycle from **Harvest** through **Standard**, **Rapid**, **Cluster**, **Cannon** and **Ring**, then press Esc. Stand beside the drone, aim at a block or entity and press **V**. Stay within interaction range through the shot. This test key is Creative-only. Green harvests drop real loot where the block was. Orange shots can hit friendly targets and damage terrain. See the [laser specification](docs/design/LASERS.md). Leave air between the drone and its block target. The drone turns smoothly before each beam. Hold **V** in Rapid to keep firing while you move the crosshair. Release to stop. Ring automatically fits its plane to nearby visible enemies. Edit shot count and fallback angles on the settings page and click **Apply Ring**.

## Trying TURRET

Try **[Drone Ring Lab](docs/planning/BLOCK-009.md#drone-ring-lab)** as **Dev**. Double-tap Caps Lock on diamond. With empty hands, right-click the low tripod on the right and then the high one on the left. Watch the two drones each clear four husks, first on level ground and then at three heights.

Try **[Drone Sentry Lab](docs/planning/BLOCK-009.md#drone-sentry-lab)** as **Dev**. Double-tap Caps Lock on diamond and right-click the tripod with empty hands. Watch for the shot at the farther attacker on orange before the nearer husk on cyan.

Open a powered drone, expand **IDLE** and select **TURRET**. Select **IDLE** again to stop it. It can equip a usable combat module and deploy a tripod from cargo if needed. Open **TURRET settings** to choose the allowed modes and change the default critical-health behavior from **Escape and fire** to **Hold position**. The drone flies to the nearest free visible tripod or tripod cart within five blocks on each axis and engages visible threats within ten blocks. Destroying the stand leaves [TURRET](docs/catalogs/TURRET.md) running with recoil. Removing the module ends it.

For rail defense, combine a **Minecart** and **Drone Tripod** in any crafting grid or find **Minecart with Tripod** under Tools & Utilities. Place it on rails with one full block clear above it. Select **TURRET** on a nearby equipped drone. A loaded cart fits a two-block tunnel and stops before a one-block opening. **IDLE** and emergency escape undock the drone. The drone keeps its tunnel angle on exit until it needs to aim again. Try the five tracks in **[Drone Circuit Lab](docs/planning/HANDOFF.md#drone-circuit-lab)**. The fifth track loops through four curves, a climb, a glass bridge and a covered descent.

In open flight a retreating drone keeps firing. During a tunnel escape it cuts with green and seals the entrance with red. It tries to recover the first cut's drop and can spend one ordinary building block from cargo as backup.

Restore **[Drone Escape Lab](docs/planning/BLOCK-007.md#drone-escape-lab)** to compare a Ring sweep at three elevations, chest locking, automatic equipment, Rapid fire during ascent, tunnel cutting and sealing, escape routes and instant recoil. Cannon whistles and shakes during its five-second charge, then kicks back 7.5 blocks in open space. A Drone Tripod absorbs the kick. Cannon still costs 2 HP and the drone refuses lethal recoil.

## Multiplayer squads

Play [Drone Duo Lab](docs/planning/BLOCK-009.md#drone-duo-lab) with two local clients. Run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\tools\duo\Test-Duo.ps1 -Play` with Java 25. Double-tap Caps Lock in each window to call separate squads. Recycle the touching panels above the matching colored strips. Each squad protects its own work drops while collecting.

For cooperative combat, put the players on the same vanilla team. In PvP, [unaligned Survival players and their drones](docs/catalogs/TURRET.md) can be hostile contacts, including during a RING sweep. The interactive lab puts both players on one team.

## Development

Use Minecraft **26.3**, NeoForge **26.3.0.119** and a 64-bit **JDK 25**. With Java 25 selected, run these commands from the repository root in PowerShell.

```powershell
.\gradlew.bat clean build
.\gradlew.bat runGameTestServer
```

For a three-pass GameTest stress run, use [Test-Arenas.ps1](tools/action-lab/Test-Arenas.ps1). See the [development guide](docs/technical/DEVELOPMENT.md) for the approved toolchain, IntelliJ setup, client and dedicated server commands, and verification limits.

## Start here

For a new session, see the [current handoff](docs/planning/HANDOFF.md) for the latest verified state and remaining decisions. [BLOCK-010 — autonomous DEFEND_PLAYER](docs/planning/BLOCK-010.md) is the proposed next scope, awaiting owner approval. [BLOCK-011 — Benchmark I: Personal Guardian Homestead](docs/planning/BLOCK-011.md) is drafted to follow its successful completion.

1. [AGENTS.md](AGENTS.md) — persistent engineering rules and approval boundaries.
2. [Personal Guardian](docs/planning/PERSONAL_GUARDIAN.md) — first playable milestone and staged delivery.
3. [Drone entity](docs/design/DRONE_ENTITY.md), [Drone GUI](docs/design/DRONE_GUI.md), and [DEFEND_PLAYER](docs/catalogs/DEFEND_PLAYER.md), and [universal lasers and modules](docs/design/LASERS.md) — current behavioral specifications and tunable defaults.
4. [Domain model](docs/design/DOMAIN_MODEL.md) and [glossary](docs/design/GLOSSARY.md) — approved terminology and domain rules. See the [December 18 decisions](docs/design/2026-12-18_DESIGN_DECISIONS.md) for later design directions and their scope.
5. [Vision](docs/design/VISION.md), [gameplay](docs/design/GAMEPLAY.md), [economy](docs/design/ECONOMY.md), and [combat](docs/design/COMBAT.md) — broad ambitions and historical design context.
6. [Directive catalog](docs/catalogs/DIRECTIVES.md) and [catalog index](docs/catalogs/INDEX.md) — future possibilities; not a release checklist.
7. [Shared formations](docs/design/FORMATIONS.md), [CHARIOT](docs/catalogs/CHARIOT.md) and [REMOTE_CONTROL](docs/design/REMOTE_CONTROL.md) — owner-approved future player-control designs; includes 17 persistent player-selectable formation codes (HSQR default), not implemented; separate implementation tickets required.
8. [Technical expectations](docs/technical/EXPECTATIONS.md), [legacy reference](docs/technical/LEGACY_REFERENCE.md), [roadmap](docs/planning/ROADMAP.md), [bootstrap assignment](docs/planning/BOOTSTRAP.md) and [open questions](docs/planning/OPEN_QUESTIONS.md).
9. [Integrated benchmark strategy](docs/planning/INTEGRATED_BENCHMARKS.md) — recurring milestone-wide Survival regression/playtesting worlds, including [Benchmark I](docs/planning/BLOCK-011.md) after BLOCK-010.

## Authority and scope

The owner's latest explicit decisions govern. The initial guardian specifications take precedence over earlier preliminary gameplay values, the approved domain documents govern organizational concepts, and the roadmap governs sequencing. A proposed detail is not an approved permanent requirement; a long-term ambition does not belong in the initial build unless explicitly selected. The agent should flag real contradictions rather than quietly discarding requirements.

- **Intent / requirement:** stated by the owner; implementation details may remain open.
- **Candidate:** optional idea or proposed design, not a mandate.
- **Aspiration:** long-term target requiring validation.
- **Tunable:** accepted starting value for field tests; not final balance.
- **Open:** deliberately undecided.

The original handoff was consolidated on 2026-12-18. Preserve the existing Git workspace, IDE metadata and documentation. Consult the separate legacy repository only with explicit authorization.
