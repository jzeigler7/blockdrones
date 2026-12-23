# BLOCK-007 — Universal laser system and drone tool modules

**Implemented locally on 2026-12-22.** See the [prepared range](#laser-range) and [verification](#verification). See [TURRET Survival Lab](#turret-survival-lab) for the latest owner feedback and revised test save. The [canonical laser specification](../design/LASERS.md) supersedes earlier separate laser items.

## Recommended agent

**GPT-6.3 Astra, high reasoning** if available in the owner's coding-agent picker. This is a cross-cutting gameplay change involving exact-version Minecraft APIs, custom items, fractional durability, collision/raycasting, server-authoritative networking, rendering, persistence, tests and visual playtesting. A capable higher-reasoning model is warranted. **GPT-6.2 Sol, high reasoning** is a reasonable faster/allowance-conscious alternative. Use equivalent available models if the picker differs; do not assume a model is available on the owner's plan.

## Goal

Make the one-block drone's integrated emitter genuinely useful for harvesting and combat, while anchoring its resource economy in vanilla player tool progression. Validate both mechanics independently of autonomous directives. Do not restore separate colored laser items or generic mineral charge.

## Prerequisite

Preserve [BLOCK-001](BLOCK-001.md) through [BLOCK-006](BLOCK-006.md), including the revised chassis/armor, three live status LEDs and dark danger LED, inventory/power, owner-only menus and death blasts. Confirm working tree, existing artifacts and baseline build/tests with approved JDK 25 and selected Minecraft/NeoForge versions. Do not assume referenced assets are present locally; check before editing. Do not access the legacy repository.

## Deliverables

1. **Modules:** register all 21 drone-only non-stackable items (Extraction, Agricultural, Combat × wood, stone, copper, iron, gold, diamond, netherite) with unique recognizable themed 16×16 item sprites, appropriate names and Creative inventory access. Implement and validate family-specific equipment slots plus cargo spare handling. Derive tier data from actual version-specific vanilla tool rules. Save/load all item state, including fractional wear. Keep existing armor distinct. Manual equipment changes suffice; automatic selection, crafting recipes, enchantment additions and repair are deferred.
2. **Shared emitter:** reusable server-side validated action/targeting, cooldown, raycast, module checks, wear, beam/impact visual and sound synchronization; power state, range and physical line of sight are real constraints. No new emitter equipment item. Render discrete beams from the optical emitter without changing approved chassis/armor, distinguish green and orange effects. Implement only what the two active functions need, without speculative systems for later colors.
3. **Green harvesting:** instantaneous on successful shot, never a block mining-duration mechanic. Material eligibility and durability match player tools; cooldown table and bare-hand fallback in LASERS.md. Choose extraction/hoe-equivalent behavior appropriate to actual target and equipped module. Actual vanilla-compatible loot/harvest restrictions and no hidden block knowledge. Ineligible targets cannot yield drops; use real legal block edits and item entities/cargo handling. No mining directive, farming, tilling or harvesting clusters in this ticket.
4. **Orange combat:** all four modes and aim/cooldowns described in LASERS.md, with instantaneous imperfect beam, direct entity damage or terrain explosion (not both on entity impact), shared cooldown, and sword-damage-equivalent module wear. Relative shot output affects wear and terrain effect, not an additional terrain resource cost. Compare with ordinary TNT on matched terrain. Standard, Rapid and the complete Cluster burst stay below TNT. Cannon now matches one TNT with a higher module cost. Respect armor, legitimate friendly damage, world settings, collision and bounded workload. No autonomous targeting/DEFEND_PLAYER in this ticket.
5. **GUI & playtest controls:** expose all three slots, recognizable module types, remaining/max effective durability, current mode, cooldown/aim readiness and actionable real failure reasons for power/resource/target restrictions in existing nearby owner-controlled menu. Use a bounded, easily understood command-free Creative-only test interaction that selects an explicit target and triggers the actual server action path; ordinary players must not gain a hidden remote firing cheat or auto-target knowledge. Keep low-level controls test-only; no permanent manual movement buttons or production combat directive. Use existing client launch workflow and preserve owner permissions.
6. **Premade test environment (required delivery):** supply a named, resettable, ready-to-open disposable Creative test world for BLOCK-007, not merely a seed, list of commands, screenshots, or instructions to construct one. Prepare stocked materials, all module variants, fueled and appropriately equipped drones (usable by the owner), target/ore stations, a firing range with safe barriers and distance markers, and replaceable matched TNT/laser comparison targets. Include stations for bare-hand harvesting, invalid vs valid harvest tiers (iron ore, diamond ore, obsidian), gold vs durable tiers/cooldowns, fractional wear and breakage, all four orange modes, occlusion, power-off and missing modules, armor/friendly impact, and a safe save/reload check. Provide clear labels/navigation and straightforward interaction prompts; no chat commands required to observe mechanics. Provide the exact local world path, world selection name, launch instructions, reset/restore steps, and scenario checklist in the handoff and final report. Keep the pristine template or a reproducible setup available; do not edit the owner's existing saves, ship private player data or commit bulky generated runtime saves by default. Generate the world, open it on the selected build, verify that it is usable, and report actual validation. Screenshots are supplementary, not a replacement.

## Acceptance checks

- Automated tests: 21 item identities/tier mapping, slot/family rejections, inventory accounting and transfer/reload, fractional durability persistence and breakage (including across rapid shots and cluster), no cost on rejected requests, actual cost on emitted misses, no mode/slot switching cooldown bypass, powerless or insufficient-wear rejection, collision and LOS, distance/spread bounds, single hit damage vs terrain blast, armor/friendly effects, protected world settings, per-mode damage budget and TNT comparison.
- Green: instantaneous legal harvest with correct loot/set of eligible blocks, enforce wood/stone/iron/diamond/netherite progression and gold limitations; wrong/insufficient tier cannot collect the restricted drops from ores/obsidian, bare-hand fallback only for legitimate targets; use exact version-specific tool and loot data. Verify cooldown varies by material but not block hardness; shovel and agricultural wear accounted for; no free items after transfer or save/load.
- Run the relevant automated unit and dedicated GameTests, then the full applicable build/test suite on approved toolchain. Preserve old tests. Report actual commands, counts, results, and unresolved intermittent failures. Verify client rendering, all 21 icons, equipment UI, beam endpoints and effects; exercise reconnect/multiplayer ownership and synchronization.
- Open the prepared test world in the client as used by the owner, validate each station is stocked and functional and verify reset path. Return exact artifact location and concrete steps. No claim of completed feature based solely on compiling or an automated test world with no accessible manual controls.
- Review diff for regressions, bounded tick/network work, no resource duplication, server authority, non-omniscient targeting and correct save/load. Update LASERS.md only where actual measured tuning or approved new decisions warrant it. Update implementation status and handoff with verified state, evidence, remaining owner playtest/feedback and next model recommendation.

## Out of scope

Red/blue/yellow/purple/black/white laser functionality, permanent laser enchantment system, recipes/maintenance/automation, dedicated mining or combat directives and autonomous target selection or module swapping, pathfinding, player following, threat perception/danger LED activation, faction warfare, insulation, rain/discharge and lightning overdrive. Do not merge unrelated visual redesigns or dependencies. Do not publish code remotely unless owner separately authorizes that operation; the planning-document commit is not a standing publishing permission.

## Laser range

The local **BLOCK-007 Laser Range** is in `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\BLOCK-007 Laser Range`. Use the green **Client** configuration (JDK 25, `Blockdrones.main`) or `.\gradlew.bat runClient` and select it under **Singleplayer**. Use the default development profile **Dev**, which owns the drones. No chat commands are needed. This save and its template live outside Git.

Follow the stripe to the right. The left barrel at each pad has all 21 modules and blocks. The right barrel has extra materials, fuel, armor, a placer, TNT and buttons. Stand on cyan next to the drone, right-click it, check the selected mode and click its name to cycle. Close with Esc, aim beside the drone and tap **V**. In Rapid, hold **V** for repeated shots. Keep the drone within reach and visible during aim. Reopen for the last result, timers, charge and remaining durability. Use ordinary inventory clicks to replace equipment. Shift-clicking a spare from the player inventory sends it to cargo when its slot is full.

| Lanes | Try this |
| --- | --- |
| 01–02 | Harvest oak without equipment. Try the Stone Extraction Module on iron ore, then diamond ore. Switch to iron for diamond ore and diamond for obsidian. Check the item drops at the wall. |
| 03–04 | Compare gold and diamond cooldowns on stone. Shoot hay to use the hoe equivalent. In 04 the module starts with one point left. Dig one dirt block, save and reopen, then dig two more to break it. |
| 05–06 | Try the powered-off drone, then switch on and select Standard without a Combat Module. Equip one. Check that glass intercepts a shot in 06. |
| 07 | Shoot the armored friendly drone and inspect its armor and health. Aim to its right for the iron golem. Avoid killing the drone unless testing a chain reaction. |
| 08–11 | Fire each preset at the middle of its dirt wall. Compare the individual shots, Rapid fractions, six Cluster beams and five-second Cannon charge. Fire into the sky to check paid misses. |
| 12 | Walk down the lane and press the stone button on the TNT. Compare the crater with the four matched walls. Each wall is seven wide, five high and four deep. Replace dirt and TNT from the barrels or reset. |

With the client closed, run the following from the project root to archive the used range under `runs\BLOCK-007-template\Played-*` and restore a fresh copy. The pristine folder is `runs\BLOCK-007-template\BLOCK-007 Laser Range`. You can also move the used range out of saves and copy the pristine folder there manually.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\BLOCK-007-template\Restore.ps1
```

## Implementation notes

- The server computes the player's sight ray and then traces from the drone lens. A trigger packet carries the selected drone ID and press, repeat or release action. Owner, Creative mode, power, range and visibility are checked server-side. Orange locks a point, with no tracking. Losing the module, switching modes during aim, powering off or leaving control range cancels the charge. Switching mode never clears either cooldown.
- Vanilla tool components select pickaxe, axe, shovel, then hoe in that order on overlapping tags. Bare hands apply only when the block allows them. Damage and cooldown use the chosen module. Remaining durability displays up to two decimals. Internally 2,100 units per point represent all approved fractions exactly, including thirds and Rapid with each vanilla sword. A golden module cannot fund Cannon at full durability (32 available, 48 required).
- Ordinary orange spread samples a disk of radius 0.024 per block, Cluster 0.16. Each of six staggered rays checks current cover at emission. Hits on one entity combine before vanilla armor and hurt timing. One trigger pays once. The server rejects unloaded paths and overfull collision queries (128 candidates per ray), rate-limits manual requests and sends precise angles and endpoints only to tracking clients. These limits are provisional. No fleet performance claim.
- Only the two specified actions are implemented. Crafting, automation, additional colors and autonomous targeting remain deferred.

## Verification

The following checks describe the original implementation before owner balance revisions.

On 2026-12-22, Microsoft OpenJDK 25.0.5.1, Minecraft 26.3 and NeoForge 26.3.0.119:

- Baseline `.\gradlew.bat build runGameTestServer --offline --console=plain` passed four JUnit and 28 dedicated tests. The planning-only fast-forward to `f40e512` left the existing BLOCK-006 files intact.
- Final `.\gradlew.bat clean build runGameTestServer prepareClientRun --no-build-cache --offline --console=plain` passed five JUnit and all 37 dedicated tests. See `runs/007/clean.log`, `runs/gameTestServer/results.xml` and `build/reports/tests/test/index.html`. New checks cover all sprites and tier mappings, real loot and wrong-tier refusal, transfer, charge, fractional wear and last uses, paid misses, timing, spread, armor and protected terrain.
- Before the balance pass, the crater test reset a 5 × 5 × 3 dirt volume before each impact. Across four clean-run trials, ordinary primed TNT removed 71–72 of 75 blocks. Standard removed 14, Rapid 5, six Cluster impacts together 26–28 and Cannon 34–39. Cluster used a fixed 1.3-block offset pattern. These figures describe that fixture only. The playable range uses larger vertical walls and random shot spread.
- Local Gradle init scripts under `runs/007` added temporary helpers to development runs. `runServer -I runs/007/forge.gradle` generated the template. `runClient -I runs/007/play.gradle` opened the actual delivered path and exercised each lane. Verified Dev Creative spawn, module search, all 24 stocked barrels, 11 shooter menus, four orange modes, wood and fractional digging, tier and power rejection, glass interception, friendly fire lane and a working TNT button. Screenshots are under `runs/client/screenshots/BLOCK007-*`. The restore script archived that check and all 34 restored files matched the template by SHA-256.
- Loopback `runServer` and `runClient` with `-I runs/007/mp.gradle` checked two clients, reconnect and restart. Guest7 could neither open nor trigger Dev's drone. Dev's iron module read 249.80/250 after a Rapid shot and reconnect, 249.60/250 after a second shot and server restart, then 249.40/250. The observer captured the beam and impact (`runs/007/mpGuest7/screenshots/again112.png`). Logs include `actual.log`, `mpserver2.log`, `reconnect.log` and `mprestart.log` in `runs/007`. Helper code is excluded from normal runs and the JAR.
- Resolved registration-time access to unbound vanilla components and a charging cancellation bug when removing the last item left the original stack empty. The first range had an obstructing sign and the first offline host rejected both test profiles under its default allowlist. Regenerated the range and retried with both development identities allowlisted on a fresh loopback host. The idle first host was stopped separately.
- Client checks used scripted input. Owner feedback is still needed on physical controls, readability, audio, spread, crater feel and balance. Earlier intermittent BLOCK-006 blast failures are [documented separately](BLOCK-006.md#owner-feedback-and-visual-revision). No new directive or publishing approval is implied.

## Orange balance pass

The owner requested smaller craters for Standard, Rapid and Cluster, a larger Cannon blast, a shorter Rapid cooldown and wider Cluster spread. The following values are provisional. The two runs used the same 75-block dirt fixture and four trials each (`runs/007/clean.log` and `runs/007/tune1.log`).

| Trigger | Blast radius before → after | Dirt blocks removed before | After |
| --- | ---: | ---: | ---: |
| Standard | 1.65 → 1.20 | 14 | 9 |
| Rapid | 0.85 → 0.50 | 5 | 1 |
| Cluster, all six | 0.95 → 0.65 per impact | 26–28 | 13 |
| Cannon | 2.65 → 3.15 | 34–39 | 52–54 |
| Vanilla TNT | unchanged | 71–72 | 71–73 |

The fixed Cluster offsets isolate blast strength. In play, six independent rays can now land up to 3.2 blocks off center at 20 blocks, previously 1.7. The new radii also affect vanilla splash damage and knockback. Direct damage and module wear per trigger stay the same.

Rapid aim and cooldown both dropped from ten ticks to five. Only one shot can be pending, so the old aim would have limited repeat fire to the old rate. Tests cover five consecutive paid shots, timing, preservation of an older pending charge, spread bounds and crater sizes relative to the original trials and TNT. See the [new proving ground](HANDOFF.md#orange-blast-comparison) for the playable comparison and reset instructions.

## Facing and staggered fire

The owner liked Rapid and Cluster destruction and requested staggered Cluster fire, TNT parity and higher cost for Cannon, precise drone facing and an air gap before block targets. This supersedes the initial below-TNT limit for Cannon only. The [canonical settings](../design/LASERS.md#module-cost-and-terrain-balance) preserve direct damage budgets.

- The server turns the chassis about the eye axis, corrects for actual spread on every beam and synchronizes pitch and yaw at float precision. The collision box remains one block. The block check excludes the drone's interior and touching blocks, including supports. It also rejects a new adjacent obstruction when the shot is due. Legal explosions can still damage neighboring blocks.
- Cluster keeps its six 0.65-power impacts and spread, with random 1–2 tick gaps. Only the first beam charges the module and starts cooldown. Remaining count, next delay, confirmed direct hits and aim survive a save. A module broken by payment can complete the burst. Removing a usable module cancels the remainder. Direct hits on each entity combine at burst end to preserve the armor and damage budget.
- Cannon power is 4.0. Wear rises by one third (24 → 32 on iron), roughly proportional to the dirt increase. The final four 75-block trials removed 71–74 for Cannon and 72–74 for TNT. Standard removed 9, Rapid 1 and Cluster 13 using the same fixed offsets as before. Real holes vary with impact position, timing and material.
- Added gap and burst GameTests. An early run exposed a module removal that looked like a paid break and a small sideways bias in the harvest ray. Fixed both and reran successfully. JDK 25 `.\gradlew.bat build runGameTestServer prepareClientRun prepareServerRun --no-build-cache --offline --console=plain` passed five JUnit tests and 39 dedicated GameTests. Logs include `runs/007/aim4.log` and `runs/007/aim-final.log`.
- Local `runServer -I runs/007/aim.gradle` prepared **Orange Laser Proving Ground 3**. Scripted `runClient -I runs/007/aim-client.gradle` opened a copy and checked all six stations, repeated Rapid corrections, six distinct Cluster orientations, scoreboard counts and rebuilds. See `runs/007/aim-play.log` and `runs/007/aim-verify/screenshots`. This pass used an integrated client and dedicated GameTests. The earlier two-client session predates the facing changes.
- Earlier saves remain untouched. The next revision replaces instant facing changes with a gradual turn.

## Continuous Rapid fire and smooth turning

The owner requested continuous Rapid while holding V and smooth turns before firing. The default **V** binding remains remappable.

- A tap requests one action in every mode. While held in Rapid, the client requests a fresh shot every five ticks. Each request uses the current server-side sight ray, validates Creative ownership and proximity, and pays normal wear at emission. OS repeat clicks do not accelerate fire. Release cancels a pending repeat even within the packet rate limit. A quick tap retains its first shot. Held input stops on focus loss or a menu and does not persist across reloads.
- The server samples spread once for each beam and turns to that point along the shorter yaw arc. Pitch and yaw change by at most 36 degrees each tick. The client interpolates the synchronized angles. Large turns may extend aim until aligned. Green rechecks the block and intervening cover after the turn, then harvests instantly. A long Cannon charge finishes turning within the first five ticks if stationary.
- New GameTests cover the yaw boundary, partial pitch, no premature harvest, cover during a saved turn, mode restrictions, paid repeats, owner-only cancellation and reload. The previous damage, cost, cooldown, timing and air-gap checks still apply.
- Local `runServer -I runs/007/hold.gradle` created **Orange Laser Proving Ground 4**. The Rapid drone faces away from the target so its first shot demonstrates a half-turn. `runClient -I runs/007/hold-client.gradle` exercised all six lanes, including a sustained press, simulated keyboard repeats, changing aim and release. Seven shots fired at five-tick intervals, with no further wear after release. See `runs/007/hold-play.log`. The first walkthrough showed the stationary Cannon sending tiny corrections throughout the charge. Limited its initial rotation to the first five ticks and repeated the walkthrough with `runs/007/hold-recheck.gradle`.
- On the final client run Cannon completed its turn in five updates and stayed aligned. A single Rapid tap and seven held shots cost 1.6 iron durability total. The wall and refreshed counter both showed eight missing blocks. Release stopped further shots, all six lanes worked, and the dirt reset passed. See `runs/007/hold-recheck.log`. Verification used scripted input in the integrated client. This revision has not had a new two-client playthrough.
- JDK 25 `.\gradlew.bat build runGameTestServer prepareClientRun prepareServerRun --no-build-cache --offline --console=plain` passed five JUnit tests and 41 dedicated GameTests (`runs/007/hold-final.log`). The normal launch configuration contains no playback helpers. See the [playtest handoff](HANDOFF.md#orange-blast-comparison) for launch, the installed save, reset and owner checks.

## Sounds, recoil and tripod

The owner requested distinct beam sounds, proportional physical recoil, five blocks of Cannon kick, survivable recoil damage, charge vibration and a kettle whistle, plus a placeable tripod that absorbs the movement. The [laser specification](../design/LASERS.md#recoil-docking-and-sound) records the implementation. The provisional scale uses direct damage per emitted beam so even misses have consistent recoil. Internal Cannon damage is 2 HP even with armor or a tripod. Existing damage, blast powers, timing and module costs are unchanged.

### Owner playtest

Start the green **Client** configuration as **Dev** or run `.\gradlew.bat runClient`. In Singleplayer open **Orange Laser Proving Ground 5** at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Orange Laser Proving Ground 5`. Follow the stripe right. From cyan, right-click the drone, press Esc, aim at the center and press **V**.

- Compare Standard, held Rapid and Cluster at **01–03**. Watch the free Cannon kick to the gold marker at **04** and compare the stationary Cannon on its tripod at **05**. Both spend 2 HP. Walk away during charge to test cancellation.
- Try the 2 HP refusal at **06**, TNT at **07**, and green Harvest at **08**. Use **COUNT** before rebuilding the walls. The range includes a hidden sign.
- Close Minecraft and run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\Orange5-template\Restore.ps1` from the project root to archive the playthrough and restore the pristine copy. See the [handoff](HANDOFF.md#orange-blast-comparison) for details.

### Verification of recoil and audio

- Synthesized six original mono 48 kHz Ogg Vorbis clips locally using `node runs/007/synth.cjs` and FFmpeg. Checked the files with FFprobe and FFmpeg. The actual client reported playback of every custom sound, including one pulse per Cluster beam. Subjective sound and volume still need owner feedback.
- Used JDK 25 and `.\gradlew.bat runServer -I runs/007/kick.gradle --no-configuration-cache --offline --console=plain` to prepare the range. The builder verified the stations and hidden sign. Installed using the restore script and verified all 34 file hashes against the pristine template.
- Ran `.\gradlew.bat runClient -I runs/007/kick-client.gradle --no-configuration-cache --offline --console=plain` on a separate copy as Dev. Scripted inputs exercised all eight lanes. Standard moved 0.417 blocks, five Rapid shots moved 0.208 combined and six spread Cluster beams moved 0.415 combined. Both Cannons ended at 8 HP, the docked drone stayed put and the 2 HP drone refused. The counters matched the missing blocks. See `runs/007/kick-play.log`.
- Repeated the client command with `runs/007/kick-extra.gradle` and then `runs/007/kick-confirm.gradle` after extending the loaded-chunk check to the travel path. Leaving range stopped the whistle at 10 HP without firing. On retry, whistle pitch rose through the charge and stopped at emission. The free drone settled exactly five blocks from launch within floating-point precision. See `runs/007/kick-confirm-play.log`. No fresh two-client run for this revision.
- `.\gradlew.bat build runGameTestServer prepareClientRun prepareServerRun --no-build-cache --offline --console=plain` passed seven JUnit tests and 44 dedicated GameTests. Tests cover sound and model resources, recoil through reload, collision, tripod contact and drop, armor and refusal on the final charging tick. See `runs/007/kick-final.log`. Normal launch arguments and compiled classes contain no playback helpers.

## TURRET and Ring

The owner chose individual Cluster-strength beams for [Ring](../design/LASERS.md#ring) and a tripod search extending five blocks along each axis for [TURRET](../catalogs/TURRET.md). Require a visible free tripod and usable combat gear to enter. Exit on loss of usable gear. Continue shooting unbraced after dock destruction. These decisions extend the original manual-only scope.

The first playtest used 24 horizontal beams with one sixth of Cluster's wear per emission. See [the revised damage, wear and critical-health choices](#changes-after-owner-playtesting) for current values. All five orange modes are allowed by default. TURRET prioritizes threats attacking the drone or owner, then distance. The first client run exposed a tendency to choose Cannon on weak targets while Standard cooled down. Choose the preferred affordable weapon before considering its cooldown. Physical recoil distances increased by 50% over 14 ticks. Internal Cannon damage stays at 2 HP. The tripod has narrower struts and a seat that follows the drone's base.

### Installed directive range

Restart the green **Client** configuration with JDK 25 and `Blockdrones.main` or run `.\gradlew.bat runClient`. Use the default **Dev** identity and choose **Singleplayer → TURRET and Ring Range**. The installed save is `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\TURRET and Ring Range`.

Follow the orange stripe right from spawn. Stand on cyan and right-click the drone.

- **01** Choose **Start TURRET**, then close the menu. Watch it fly to the nearer stand. Press **Single** and look at the white seat from the side. Press **Surround** to add four husks. Try disabling all modes except Rapid before breaking the tripod to see unbraced fire.
- **02** Close the menu and tap **V** for a 24-beam horizontal Ring. Try **36 shots, yaw 30, tilt 25 → Apply** in the main menu, then close and fire again after cooldown. The emerald button rebuilds the walls.
- **03** Try starting with no gear. Equip the barrel's combat module, retry, open the gate and retry again. Watch the drone dock five blocks away. Walk up and remove the module to see it leave TURRET.
- **04–05** Compare free and docked Cannon. Aim at the center of each wall, tap **V** and stay nearby for five seconds. The gold strip marks 7.5 blocks. **06–08** compare held Rapid, Cluster and Standard.

Close Minecraft and run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\Turret-template\Restore.ps1` from the repository root. It archives the used save and restores `runs\Turret-template\TURRET and Ring Range`. Earlier saves remain untouched.

### Validation of TURRET and Ring

- Built the world with JDK 25 using `.\gradlew.bat runServer -I runs/007/turret.gradle --no-configuration-cache --offline --console=plain`. Installed with the restore script and checked all 34 files against the template by SHA-256. Helpers and saves are local under ignored `runs`.
- Ran `.\gradlew.bat runClient -I runs/007/turret-client.gradle --no-configuration-cache --offline --console=plain` on a copy as Dev. Tested all eight stations, including a 36-beam manual sweep at yaw 30° and tilt 25°, returning to its starting direction. Measured 7.5 blocks of free Cannon recoil, zero docked and 8 HP remaining on each. Compared held Rapid, Cluster and Standard. See `runs/007/turret-client.log`.
- Repeated with `runs/007/turret2-client.gradle` after tuning weapon selection and shortening the timer label. Verified autonomous docking, Standard against the raised husk, the tilted seat in profile and Ring hitting all four surrounding husks. The gear station rejected the obscured tripod and docked after opening the gate. See `runs/007/turret2-client.log`. These were scripted integrated-client runs. Multiplayer targeting was covered with server-side test players. No fresh live two-client session.
- `.\gradlew.bat build runGameTestServer prepareClientRun prepareServerRun --no-build-cache --offline --console=plain` passed seven JUnit tests and 47 dedicated GameTests. These cover recoil through reload, collisions, Ring geometry and fractional wear, survival and non-survival targeting, owner-only controls, allied cover, range, threat prioritization, docking, mode filtering, persistence, destroyed stands and gear loss. Normal launch arguments and compiled output exclude the helper classes. See `runs/007/turret-final.log`.

## TURRET Survival Lab

Start the green **Client** configuration with Java 25 and `Blockdrones.main` or run `.\gradlew.bat runClient`. Use the default **Dev** identity. Select **Singleplayer → TURRET Survival Lab**. The installed world is `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\TURRET Survival Lab`.

Follow the orange stripe right. Stand on cyan and right-click the drone. At 01–06 choose **Start TURRET**, close the screen and press the station button. **TURRET settings** shows the mode filter and critical-health choice.

- **01** Watch one Ring sweep clear four full-health zombies.
- **02** Check cargo before and after starting. The drone equips the combat module, places one tripod, keeps a spare and kills a zombie with Standard.
- **03–04** Compare **Hold position** and **Escape and fire** at 2 HP. The second drone climbs five blocks before returning fire.
- **05** Watch it equip Extraction, cut through two stone blocks and shoot from above.
- **06** Fly up to watch the drone turn around a wall and retreat 14 blocks from the skeleton.
- **07** Leave TURRET off. Right-click the drone, press Esc, aim at the wall and tap **V**. Stay near it for the five-second Cannon charge. Watch for movement with the flash and braking toward the 7.5-block gold marker.

With Minecraft closed, run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\SurvivalLab-template\Restore.ps1` from the project root. This archives the played copy and reinstalls `runs\SurvivalLab-template\TURRET Survival Lab`. Saves and test helpers are local and ignored by Git.

### Changes after owner playtesting

The owner reported late kickback and weak direct damage, particularly when surrounded. Launch now moves the drone on the firing tick, with a decelerating tail and a visual offset to cover client interpolation. Terrain damage and total recoil distances stay unchanged. Standard does 24 HP, Rapid 2.4 and Cluster six hits of 4. Cannon retains 144 HP and 2 HP strain. Ring now hits each distinct target once for 24 HP, with a six-target cap on direct damage and a 60-second cooldown from the last emission. Its default 24 beams cost a total of 24 iron durability if all fire. The owner confirmed this damage budget and the default beam count. The 60-second cooldown remains a playtest value. Armor, missed rays, occlusion and friendly-fire checks still matter. See [LASERS](../design/LASERS.md#ring).

The [main menu](../design/DRONE_GUI.md) keeps cargo, equipment and general controls visible. [TURRET](../catalogs/TURRET.md) has its own settings page. Assignment uses the shared directive equipment check before seeking a visible stand or placing one carried tripod. The owner chose **Escape and fire** by default below 25% health, with vertical separation against recognized melee walkers and a 14-block retreat against other threats. Opt into **Hold position** to remain on the tripod. Drones with saved policies retain them across assignments and reloads. Route finding uses observed space, can backtrack and can use permitted green cuts. A 240-tick planning attempt cannot guarantee an exit in every enclosure. The owner must be present in the same dimension for cuts.

### Survival Lab verification

- After the owner selected escape by default, ran `runClient -I runs/007/policy-client.gradle` against an isolated lab copy. A newly spawned drone at 05 showed **Escape and fire** without a toggle, cut both roof blocks and fired from above. The saved hold drone at 03 stayed docked at 2 HP.
- Rebuilt the world with `.\gradlew.bat runServer -I runs/007/safe4.gradle --no-configuration-cache --offline --console=plain` and replayed all seven stations with `.\gradlew.bat runClient -I runs/007/defaults-client.gradle --no-configuration-cache --offline --console=plain`. Only 03 had **Hold position** selected. Archived the earlier copy. Checked all 34 files installed by the restore script against the template with SHA-256.
- On the previous template, ran `.\gradlew.bat runClient -I runs/007/survival2-client.gradle --no-configuration-cache --offline --console=plain` on a fresh copy. The scripted Dev client opened both screens, toggled the policy and exercised all seven stations. Four zombies went from 20 to 0 HP in a single sweep. One sector was skipped near the player. The two-layer ceiling cleared, the drone fired from above, and the skeleton escape ended 14 blocks away. Cannon began moving on the same observed client tick as its 2 HP strain and stopped 7.5 blocks away. Repeated 05 with `survival3-client.gradle` after fixing autonomous harvest audio. Recorded two harvest events followed by Standard.
- Ran `.\gradlew.bat build runGameTestServer prepareClientRun prepareServerRun --no-build-cache --offline --console=plain`. Seven unit tests and all 51 required GameTests passed, including Ring damage, equipment and placement, tunnelling and corner routing. Restored normal run arguments. No second live multiplayer client was used for this pass.
