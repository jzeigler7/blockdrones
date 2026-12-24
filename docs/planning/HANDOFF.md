# Blockdrones session handoff

Updated 2026-12-24 for [BLOCK-009](BLOCK-009.md)'s multiplayer follow-up and the pending next tickets. Read README and AGENTS, check the actual working tree and branch, preserve all owner saves and leave the legacy repository untouched. Earlier labs below are historical. The next decision is owner playtest feedback and approval of the next scope.

## Proposed next scopes (not approved for implementation)

1. [BLOCK-010 — Personal Guardian: autonomous DEFEND_PLAYER](BLOCK-010.md): complete solo autonomous mobile owner protection, then a small coordinated guardian group, preserving existing FOLLOW, TURRET, manual actions and the new multiplayer ownership regressions. Deliver the focused, resettable Guardian Lab. Owner approval and BLOCK-009 playtest feedback remain outstanding.
2. [BLOCK-011 — Benchmark I: Personal Guardian Homestead](BLOCK-011.md): only after verified completion of BLOCK-010, implement the first cumulative integrated benchmark world under the approved [integrated benchmark strategy](INTEGRATED_BENCHMARKS.md). Preserve the individual feature labs and test coverage. The benchmark is drafted, not generated or verified, and is not authorization to start it or expand gameplay scope.

The owner also approved the expanded [persistent player formation library](../design/FORMATIONS.md) on 2026-12-24: HSQR plus sixteen alternatives (no RANK), saved independently of active squads and session controls. This is a design update only; it does not change the pending BLOCK-010/BLOCK-011 sequence, register new actions or authorize a formation implementation ticket.

The merge that included the Drone Duo Lab and benchmark documentation retained both tickets; their next-step references are restored here together with the newer multiplayer baseline. Follow the actual current checkout and fresh verification when implementing. The prior [GameTest arena audit](BLOCK-009.md#gametest-arena-audit) remains applicable; run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\\tools\\action-lab\\Test-Arenas.ps1` with Java 25. Latest recorded results are 113 tests and 339 verified trials (three per test); use the current registered test count, not a hard-coded historical total. See the Duo verification below for current coverage and gaps.

## Drone Duo Lab

Use Java 25 at the project root. The prepared two-client launcher is `C:\Users\jacob\OneDrive\Documents\Blockdrones\tools\duo\Test-Duo.ps1`. Run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\tools\duo\Test-Duo.ps1 -Play`. Wait for Amber and Blue to join, then Alt+Tab between the two Survival clients. Quit both and rerun for a fresh server and save. Verified interactive save at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\duo-e82c200f9ced45938d6399fce6f7edc7\host\Drone Duo Lab`.

1. Double-tap Caps Lock in each window. Aim RCLW at the other player's panel and then your own. Check nine blocks recovered per owner. Rebuild with WALL on the matching strip.
2. Use ARMR, form both SHEL orders and release one. Check that the other squad stays boxed in. Try farming, mining, logging and PLNT with the [lab instructions](BLOCK-009.md#drone-duo-lab).
3. Add `-Tactics` for the allied combat lab. Omit `-Play` for automated runs and add `-Swap` to exchange roles.

The [multiplayer investigation](BLOCK-009.md#multiplayer-findings) reproduced and fixed interception of active work drops. Unaligned players and their drones remain eligible hostile targets under the approved combat rules. Use a shared vanilla team for co-op. The lab does this for interactive and combat runs. Both work layouts and both combat layouts passed with two real clients using scripted input. Verification passed 24 ownership repeats, eight unit tests, all 113 GameTests and 339 repeated arena trials. Manual play mode was launched and verified through startup. Physical inputs, WAN latency and reconnects remain untested.

For another ticket, start a fresh chat with "Read README and HANDOFF, check the working tree and continue with the owner-approved scope." The next scope needs owner approval.

See the [arena audit](BLOCK-009.md#gametest-arena-audit), [Ring](BLOCK-009.md#drone-ring-lab), [Sentry](BLOCK-009.md#drone-sentry-lab), [Reliability](BLOCK-009.md#drone-reliability-lab), [Cleanup](BLOCK-009.md#drone-cleanup-lab), [Wide](BLOCK-009.md#drone-wide-lab), [Harvest](BLOCK-009.md#drone-harvest-lab), [Reinforcement](BLOCK-009.md#drone-reinforcement-lab), [Crew](BLOCK-009.md#drone-crew-lab), [Reclaim](BLOCK-009.md#drone-reclaim-lab), [Stride](BLOCK-009.md#drone-stride-lab), [Grove](BLOCK-009.md#drone-grove-lab) and [Volley](BLOCK-009.md#drone-volley-lab) for earlier test environments.

## Earlier Drone Rampart Lab

The [BLOCK-009 follow-up](BLOCK-009.md#drone-rampart-lab) adds painted walls, stationary cover and formation firing. Launch IntelliJ **Client** on Java 25 with `Blockdrones.main` or run `.\gradlew.bat runClient`. As **Dev**, open **Singleplayer > Drone Rampart Lab** at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Rampart Lab`.

1. Double-tap Caps Lock on diamond. Use **J**, the code and Enter to equip **STD**. Right-click a husk. Watch combat drones take the front slots.
2. Equip **SHEL**. Tap, try walking and let the 17 guards box you in. Q clears the control. Right-click a guard to release the shell and watch the squad regroup.
3. Tap **WALL** on gold. Hold Use with WALL, trace the cyan L and release. Check the nine-block wall and the 36-block bend.
4. With the game closed, run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\RampartLab-template\Restore.ps1` from the project root to archive the previous run and restore the pristine save.

[Rampart verification](BLOCK-009.md#rampart-verification) covers eight passing JUnit tests, 85 dedicated GameTests and simulated Dev input. Both boxes reached 17 guards and both releases returned all 18 followers. The 45 placements cost exactly 45 blocks. All 38 restored files matched. Use open overhead space. Obstructions or small squads can leave gaps. Existing orange aim delays still apply. No live multiplayer pair or physical input test. The next decision is owner feedback on the feel of drawing and firing.

## Earlier Drone Squad Action Lab

Launch **Client** with Java 25 and `Blockdrones.main` or run `.\gradlew.bat runClient` from the project root. Use **Dev** and select **Singleplayer > Drone Squad Action Lab** at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Squad Action Lab`.

1. Double-tap Caps Lock on diamond and follow cyan past the signs. With both hands empty, tap emerald, double-click iron ore, hold on gold and tap the tripod. Tap a ripe crop and a husk. Each order takes one follower. Recall IDLE workers with Caps Lock.
2. Press J, type SHEL and hit Enter. Right-click to form and release. Try WALL on orange, then STD, RAP, CLU, CAN and RING at the range. Keep clear of blasts. Q removes a control. Use the cabin barrels for full-bar and equipment checks.
3. Close the game. Run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\ActionLab-template\Restore.ps1` to archive the played copy and restore `runs\ActionLab-template\Drone Squad Action Lab`. All 38 files matched.

[Verification and defaults](BLOCK-009.md#verification) cover eight passing JUnit tests, 82 passing dedicated GameTests and simulated single-player input. Both sides need the updated mod. The console uses session-only controls. The Rampart update supersedes the original shell and wall defaults. No live multiplayer pair or physical input test. Six stretch codes remain unregistered. The owner has not yet evaluated timing or balance.

## Drone Call Lab

Launch IntelliJ **Client** with Java 25 and `Blockdrones.main` or run `.\gradlew.bat runClient`. Use **Dev** and choose **Singleplayer → Drone Call Lab**. The disposable save is at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Call Lab`.

1. Stay on diamond. Face the purple stripe behind you and tap Caps Lock on the single drone 61 blocks away. Check for `1/100`, then double-tap to dismiss.
2. Face the blue stripe. Hold Caps Lock and sweep across the eight distant drones. Check for `8/100`, double-tap and watch `0/100` fade.
3. Face the cyan lane. Double-tap and walk straight toward the gold tile while the nearest 100 approach. Check for `100/100` and a clear path. Use F5 twice from first person to see the rows behind you. Double-tap to dismiss.

Close Minecraft and run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\CallLab-template\Restore.ps1` from the project root. It archives the played copy and restores `runs\CallLab-template\Drone Call Lab`.

The owner chose 64 blocks for all calls and a hard limit of 100, nearest eligible first. The HUD shows saved membership. Front recruits move ahead while climbing or sidestepping to let a walking owner pass. Keep client and server on FOLLOW protocol 3. The last integrated client run got one distant drone, all eight on one sweep and the nearest 100 of 109. All 100 formed up without blocking the 37-block walk. Seven JUnit tests and 76 GameTests passed. Verified 35 reset files. See [coverage and limits](BLOCK-008.md#call-lab-follow-up). Await owner feedback on the range and front approach before choosing another ticket.

## Earlier Drone Hundred Lab

Find the prepared save at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Hundred Lab`. Launch IntelliJ **Client** with Java 25 and `Blockdrones.main`, or launch with `.\gradlew.bat runClient`. Use **Dev** and choose **Singleplayer → Drone Hundred Lab**.

1. On diamond, double-tap Caps Lock and give the 100 fueled, armored drones eight seconds to form ten rows of ten. F5 twice from first person looks back at them.
2. Follow cyan upstairs. Turn left on each orange tile. Pause between the emerald walls, turn around, walk down and turn right twice. Keep walking to diamond so every row has room.
3. Reset for a full climb. Follow the same course through the emerald walls and keep going to gold. Face down the cyan strip and let the entire line arrive. The last drone needs about a minute to reach the upper floor after you stop. Double-tap to dismiss everyone.

Close Minecraft and run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\HundredLab-template\Restore.ps1` from the project root. This archives the played save and copies `runs\HundredLab-template\Drone Hundred Lab` into the client saves.

In the 100-drone client reversal the full formation came back together about 1.6 seconds after returning to diamond. On a separate climb all 100 crossed the winding landing and settled upstairs about 54 seconds after the player reached gold. Simulated single-player input only. Seven JUnit tests and 75 GameTests passed, including a 50-drone reversal and a 100-drone climb past low obstacles. Verified all 35 reset files. See [verification and limits](BLOCK-008.md#hundred-lab-follow-up).

This lab needs open space for a 16.75-block-wide formation extending 25 blocks behind the player. See [large squads](BLOCK-008.md#large-squads).

## Earlier Drone Turnaround Lab

Find the prepared save at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Turnaround Lab`. Launch IntelliJ **Client** with Java 25 and `Blockdrones.main` or run `.\gradlew.bat runClient`. Use **Dev** and open **Singleplayer → Drone Turnaround Lab**.

1. Double-tap Caps Lock on diamond. Give the six fueled drones four seconds to form up.
2. Follow cyan up the stairs and turn left on each orange tile. Halfway up the second flight, turn around between the emerald walls and walk straight back down. Turn right twice to return to diamond.
3. Check for two rows of three with F5 twice. Repeat the trip, pausing between the emerald walls before descending. For a shorter turn, reverse on the landing.

With Minecraft closed, run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\TurnaroundLab-template\Restore.ps1` from the project root. This archives the previous playthrough and restores `runs\TurnaroundLab-template\Drone Turnaround Lab`.

Walking back partway up a winding staircase now reverses the squad. A camera turn alone leaves the queue in place. Followers wait to the sides downstairs until the player passes. In the integrated client all six regrouped twice with simulated walking input and no sampled overlap. Seven JUnit tests and all 74 GameTests passed. Verified all 33 reset files. See [coverage and limits](BLOCK-008.md#turnaround-lab-follow-up).

## Earlier Drone Stair Lab

The [BLOCK-008 stair update](BLOCK-008.md#drone-stair-lab) follows elevation changes on upright stair blocks, including blind turns and rooms directly above one another. The lead checks each segment for clearance. Returning followers reuse the route on the correct floor.

Launch IntelliJ **Client** on Java 25 with `Blockdrones.main` as **Dev** or run `.\gradlew.bat runClient`. Choose **Singleplayer → Drone Stair Lab** at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Stair Lab`.

1. Double-tap Caps Lock on diamond, wait four seconds, then follow cyan upstairs. Pause on gold and use F5 twice to count six.
2. Turn left twice on orange through the switchback. Regroup on the top gold tile. Turn around and descend, turning right twice. Stop on the middle gold tile before continuing to diamond.
3. With Minecraft closed, run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\StairLab-template\Restore.ps1` from the project root. This archives the previous run.

Seven JUnit tests and all 73 GameTests passed. All six regrouped on every floor in both directions in the integrated client with simulated input. Verified 33 reset files. See [test coverage and limits](BLOCK-008.md#stair-lab-follow-up).

## Earlier Drone Indoor Lab

The [BLOCK-008 indoor update](BLOCK-008.md#drone-indoor-lab) sends owner movement orders to their own FOLLOW squad through blind forks. Temporary wooden panels and one last-resort extraction cut restore from level data when clear. See [limits and permissions](BLOCK-008.md#branches-and-temporary-access). A conflicting edit takes priority.

Launch IntelliJ **Client** on Java 25 with `Blockdrones.main` as **Dev** or run `.\gradlew.bat runClient`. Choose **Singleplayer → Drone Indoor Lab** at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Indoor Lab`.

1. Double-tap Caps Lock on diamond. Wait four seconds, follow cyan and turn on orange. Stop on each gold tile and press F5 twice to check both rows.
2. Pass the oak door and trapdoor. Keep walking past the plate that seals the hall. Watch for a single opening and check the repair. The course is one-way.
3. Close Minecraft. Run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\IndoorLab-template\Restore.ps1` from the project root to archive and reset.

Seven JUnit tests and 72 GameTests passed. In the integrated client all six stayed on course during complete sight loss and regrouped twice. Verified the panels, wall and 33 reset files. Simulated single-player input only. See [verification](BLOCK-008.md#indoor-lab-follow-up).

## Earlier Drone Corner Lab

The [BLOCK-008 corner follow-up](BLOCK-008.md#drone-corner-lab) adds single-file flight around blind bends. The lead drone checks local clearance at each turn. The squad remembers up to four previous passages for returns and still checks each step. The later Indoor Lab adds route orders at forks.

Launch IntelliJ **Client** with Java 25 and `Blockdrones.main` as **Dev** or run `.\gradlew.bat runClient`. Choose **Singleplayer → Drone Corner Lab** at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Corner Lab`.

1. Double-tap Caps Lock on diamond and wait four seconds. Follow cyan and turn at orange through the two-bend and four-bend tunnels.
2. Stop on each gold tile facing down the course. F5 twice from first person shows all six regrouping. Backtrack to diamond with S, adjusting your facing at the turns.
3. Close Minecraft and run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\CornerLab-template\Restore.ps1` from the project root. It archives the played copy before restoring.

Seven JUnit tests and 69 required GameTests passed. In the integrated client all six crossed both tunnels in both directions and regrouped at each stop, including after all six lost sight together. Verified all 33 restored files. Simulated single-player input only.

## Earlier Drone Return Lab

The [Return Lab follow-up](BLOCK-008.md#drone-return-lab) addresses blocked reversals, two stranded drones, missed selections during a hold and new recruits flying into view. Use the updated build on both sides of a multiplayer connection. The FOLLOW packet now carries the sampled direction.

Launch IntelliJ **Client** with Java 25 and `Blockdrones.main` as **Dev** or run `.\gradlew.bat runClient`. Choose **Singleplayer → Drone Return Lab** at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Return Lab`.

1. Hold Caps Lock once and sweep over the three nearest drones. Watch them climb or pass to the side. Double-tap to dismiss and double-tap again at spawn to call all six.
2. Follow cyan. Hold S without turning just past the doorway and halfway through the glass tunnel. Repeat after reaching the far gold tile. Use F5 twice from first person to count all six returning to position.
3. Close Minecraft and run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\ReturnLab-template\Restore.ps1` from the project root to archive and reset.

Seven JUnit tests and all 68 required GameTests passed. One hold selected three drones in the integrated client. All six regrouped after reversing at the door, mid-tunnel, through the full tunnel and through paired doors. Reset and verified all 33 files. The run used simulated input.

## Earlier Drone Passage Lab

The [first passage change](BLOCK-008.md#drone-passage-lab) puts followers in single file at narrow passages. Launch IntelliJ **Client** with `Blockdrones.main` as **Dev** or run `.\gradlew.bat runClient` with Java 25. Open **Singleplayer → Drone Passage Lab** at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Passage Lab`.

1. Double-tap Caps Lock at spawn. Give the six drones four seconds to form up.
2. Walk along cyan through the doorway, glass tunnel and open double doors. Wait on each gold tile facing forward. F5 twice from first person shows the line spreading back into two rows.
3. With Minecraft closed, run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\PassageLab-template\Restore.ps1` from the project root. It archives the previous run. All 33 restored files matched.

Seven JUnit tests and all 67 required GameTests passed. In the integrated client all six stayed centered and recovered their assigned positions at each station. A single open door panel in a one-block frame leaves too little clearance.

## Earlier Drone Pathfinder Lab

The [BLOCK-008 follow-up](BLOCK-008.md#drone-pathfinder-lab) adds obstacle recovery and armor-based formation order. Open **Client** as **Dev** or run `.\gradlew.bat runClient` with Java 25. Choose **Singleplayer → Drone Pathfinder Lab** at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Pathfinder Lab`.

1. Tap Caps Lock on BD-1, wait three seconds and walk across the pressure plate to gold. Press F5 twice and watch the drone escape the closing gate.
2. Double-tap to dismiss at gold. Continue along cyan to diamond. Double-tap to call the group. The wider radius can include BD-1. Look back for diamond corners.
3. With Minecraft closed, run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\PathfinderLab-template\Restore.ps1`. The gate is single-use. The reset archives the previous copy.

Both stations passed in the integrated client. Seven JUnit tests and 66 GameTests passed. All 33 restored files matched. The search is limited to 48 cells or 160 ticks per attempt. Loss of sight allows eight seconds of searching from the last observation. Sealed spaces, sustained separation and complex mazes can still leave drones waiting. Await feedback on detours and armor placement, then approval for the next ticket.

## Earlier Drone Squad Lab

The owner replaced Tab and Shift+Caps Lock with **Caps Lock** for single or held selection and **double-tap Caps Lock** for the squad toggle. That version used ten blocks. The current call includes visible powered TURRETs within 64 blocks. [BLOCK-008](BLOCK-008.md#verification) passed seven JUnit tests and 64 GameTests. Integrated client checks used simulated key events, including a save/restart. No second live client or physical keyboard test.

Launch **Client** as **Dev** or run `.\gradlew.bat runClient` with Java 25. Choose **Singleplayer → Drone Squad Lab** at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Squad Lab`.

1. Tap Caps Lock on BD-1. Double-tap to dismiss. Double-tap again from diamond. BD-7 behind the wall stays put. BD-8 is now in range.
2. Press F5 twice from first person. Walk and turn to watch the formation. Double-tap to dismiss, then hold Caps Lock across visible IDLE drones within 64 blocks.
3. With Minecraft closed, run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\SquadLab-template\Restore.ps1` from the project root. It archives the old copy. All 32 restored files matched the template.

The rear camera can be obscured by the front row. Use F5 twice from first person for a clearer view.

## Current state

[Personal Guardian](PERSONAL_GUARDIAN.md) has the universal chassis, hover, inventory, owner controls, armor, lighting and death blasts through [BLOCK-006](BLOCK-006.md). The integrated [laser](../design/LASERS.md) now supports instant green harvesting, red tunnel sealing and five orange modes, plus 21 modules with exact fractional wear. Only Creative owners can test-fire nearby drones with V. Survival squad orders use the action console. The fourth LED remains dark. [TURRET](../catalogs/TURRET.md) is the first autonomous directive. The Minecart with Tripod has a shapeless recipe. DEFEND_PLAYER, other colors and general manufacturing remain separate.

## Drone Circuit Lab

Run the **Client** configuration with Java 25 and `Blockdrones.main`, or use `.\gradlew.bat runClient`. Keep the **Dev** identity. Choose **Singleplayer → Drone Circuit Lab** at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Circuit Lab`.

1. Spawn faces **05 Circuit**. Stand on cyan in front of the drone. Right-click it, select **IDLE → TURRET**, close the menu and wait until it sits on the cart.
2. Press the stone button on the emerald block to the right. A husk gives the drone a target. A detector rail changes the starting bumper into a curve after launch so the cart can circle continuously.
3. Follow the cyan steps inside the loop to the viewing deck, or fly alongside in Creative. Watch the open four-block climb, high bends and glass bridge, stepped tunnel down to the two-block passage, then the return corners. Watch the drone's angle and its seat as the track levels out and the cart reverses heading.
4. Follow the orange stripe to the right from spawn for **01 Patrol**, **02 Brake**, **03 Low roof** and **04 Try it**. See the [original track guide](BLOCK-007.md#drone-rail-lab).

To reset, close Minecraft and run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\CircuitLab-template\Restore.ps1` from the project root. It archives the played copy before restoring `runs\CircuitLab-template\Drone Circuit Lab`.

### Earlier saves

The 14 previous BLOCK-007 playtests have moved out of Singleplayer to `runs\Playtest-archive-20261222`. With Minecraft closed, copy the desired folder back to `runs\client\saves` to resume it, or use the corresponding restore script from [BLOCK-007](BLOCK-007.md) for a clean copy. Earlier save paths in the ticket describe the original installations. The separate `Blockdrones test world 1` was left in place.

## Orange blast comparison

**Orange Laser Proving Ground 5** is archived. Use its **07** station for TNT and **08** for Harvest. Its older five-block markers predate the new 7.5-block kick. Reset with Minecraft closed using `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\Orange5-template\Restore.ps1`.

## Earlier verification

- [Circuit Lab verification](BLOCK-007.md#circuit-lab-verification) covers the new loop. Three full laps kept the rider on the seat through all four bends and the four-block elevation change. Seven unit tests and 62 GameTests passed. The 14 older BLOCK-007 test saves are archived.
- [Angle Lab verification](BLOCK-007.md#angle-lab-verification) covers the owner's Patrol report. A mounted drone now keeps its tunnel angle on exit and turns from there to its next target. The integrated client held the angle across both exits. The final build passed seven unit tests and all 62 GameTests. The ticket records a transient Ring test failure and a separate test-world save error on earlier runs.
- [Rail Lab verification](BLOCK-007.md#rail-lab-verification) covers the recipe, boarding, moving defense and tunnel clearance. The owner chose the nearest visible free stand or cart, with release on IDLE and emergency escape. Seven unit tests and 61 required GameTests passed. All four client stations worked and all 33 installed files matched the template. Use the same build on both sides. No second client or experimental rail walkthrough this pass.
- [Escape Lab verification](BLOCK-007.md#escape-lab-verification) covers airborne firing, fast green cuts and red placement with the first drop or spare cargo. Below 25% health **Escape and fire** is the default. Saved policies persist, including **Hold position** at 03. The owner confirmed 24 Ring beams by default, 24 HP per distinct victim and a 144 HP direct cap. Bounded routes can fail, and green and red actions require the owner in the same dimension.
- [Original verification](BLOCK-007.md#verification) covers all 12 general stations and two-client ownership, reconnect and beam synchronization before the balance passes.
- Circuit feedback remains open. Preserve the [December 18 decisions](../design/2026-12-18_DESIGN_DECISIONS.md).
