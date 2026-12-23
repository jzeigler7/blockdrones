# BLOCK-008 — FOLLOW squads

Implemented locally on 2026-12-23 for Minecraft 26.3 and NeoForge 26.3.0.119.

**Agent recommendation.** Use GPT-6.2 Sol with medium reasoning if available on the owner's plan. Existing flight, targeting and test fixtures cover much of the work. Use GPT-6.3 Astra with medium reasoning as a fallback for multiplayer state and collision debugging if offered in the picker.

## Owner decisions

- **Caps Lock** replaces the initial Tab proposal. Aim at a powered IDLE drone within 64 blocks and tap to recruit it. Hold the key and sweep over more eligible drones. Tab keeps the vanilla player list.
- **Double-tap Caps Lock** to dismiss the entire squad to IDLE. If empty, recruit the nearest eligible powered drones in sight within 64 blocks, up to 100. This includes TURRET drones, even on a tripod or a moving cart. They leave their station and stop automated combat. Dismissal leaves them powered at their new position.
- The squad flies behind the player in a rectangular grid with lenses at eye height. FOLLOW handles movement and temporary access. DEFEND_PLAYER is separate.
- The owner requested obstacle recovery and a preference for more armor around the outside. The [Pathfinder Lab](#drone-pathfinder-lab) follow-up implements both.
- The owner requested automatic single-file travel through doorways and narrow tunnels, followed by a return to formation. See [Drone Passage Lab](#drone-passage-lab).
- Owner playtesting found a follower blocking the return trip, two drones caught at the wall, missed targets while sweeping, and recruits flying directly into view. The [Return Lab](#drone-return-lab) follow-up addresses those reports.
- The owner requested continued flight around sharp tunnel bends when the whole squad loses sight. See [Drone Corner Lab](#drone-corner-lab).
- The owner authorized continuous route orders to their own FOLLOW squad after a lost turn at a branch. They approved temporary door and trapdoor removal with replacement and a single plain solid block as a last resort with an extraction module and exact restoration. See [Drone Indoor Lab](#drone-indoor-lab).
- The owner requested continuous following on stairs and winding landings between floors. See [Drone Stair Lab](#drone-stair-lab).
- The owner requested that the squad reverse and leave room to descend after a turn partway up a winding staircase. See [Drone Turnaround Lab](#drone-turnaround-lab).
- The owner asked to try larger squads with a target of 100 drones at a time. See [Drone Hundred Lab](#drone-hundred-lab). The owner subsequently made 100 a hard limit, chose nearest first for group calls and extended tapping, sweeping and group calls to 64 blocks. This supersedes the earlier reach and ten-block defaults.
- Owner playtesting found front recruits blocking forward movement. The owner also requested a live counter with a fading zero. See [Drone Call Lab](#drone-call-lab).

## Field-test defaults

The key is rebindable in Gameplay. The client samples the crosshair on press and each rendered frame while held. The server retraces each sampled direction from the player's eye, checking the first hit, ownership, life, power, visibility and call range. Ordinary menu and attack reach stay unchanged. It accepts up to four target samples per tick and remembers up to 16 distinct candidates during the initial 300 ms. A double-tap cancels these selections and applies only the squad toggle. Otherwise the server confirms them together and accepts further selections during the same hold. OS repeats do not count. Caps Lock can also change normal capitalization. Spectators cannot issue orders. The group call uses a 64-block sphere between entity positions, inclusive, and block collision sight from player eye to lens in any direction.

The first row starts 2.5 blocks behind the owner, with 2.5 blocks between rows and 1.75 between columns. Width is the square root of the count rounded up, with a centered partial last row. Bulk selection uses drone number order. Yaw rotates the formation. Looking up or down keeps rows horizontal. Normal flight costs one furnace tick per tick and catch-up can spend two to fly at seven blocks per second.

The squad ranks equipped, intact shells by their actual damage reduction. The strongest take the outer corners, then the remaining perimeter, then inner rings. Recruitment order breaks initial ties. [Large squads](#large-squads) can mirror equivalent positions during a stair reversal. Changes to membership and protection trigger reassignment, including armor removal and breakage. A short last row has its own ends.

Each follower checks the swept cube for unloaded space, obstacles and liquids. It can slide along an axis or climb to pass another drone or the player. When terrain blocks the flight, it aligns to the block grid and tries neighboring cells in six directions, preferring progress toward the goal and a consistent heading along walls. It can backtrack at dead ends and checks clearance again during movement. A nearby occupied slot can make it wait until the space opens.

Each attempt is bounded to 48 visited cells or 160 ticks with a 20-tick retry delay after exhaustion. Outside an active crossing, a drone that loses sight or exceeds 64 blocks uses the last observed owner position for up to eight seconds. This replaces the initial two-second grace period. An absent owner or one in another dimension leaves the drone hovering. There is no teleportation or chunk forcing. Large mazes, sealed rooms and sustained separation can still defeat the search. Return to sight to resume.

World saved data stores the ordered member UUIDs by owner. Dismissal clears membership even when a drone is unloaded. Shutdown, exhaustion, destruction or choosing IDLE or TURRET from the drone menu removes the individual member. The menu reports FOLLOW while assigned.

## Drone Call Lab

Launch IntelliJ **Client** with Java 25 and `Blockdrones.main` or run `.\gradlew.bat runClient`. Use **Dev** and choose **Singleplayer → Drone Call Lab**. The disposable save is at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Call Lab`.

1. Stay on diamond. Face the purple stripe behind you and tap Caps Lock on the single drone 61 blocks away. Check for `1/100`, then double-tap to dismiss.
2. Face the blue stripe. Hold Caps Lock and sweep across the eight distant drones. Check for `8/100`, double-tap and watch `0/100` fade.
3. Face the cyan lane. Double-tap and walk straight toward the gold tile while the nearest 100 approach. Check for `100/100` and a clear path. Use F5 twice from first person to see the rows behind you. Double-tap to dismiss.

Close Minecraft and run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\CallLab-template\Restore.ps1` from the project root. It archives the played copy and restores `runs\CallLab-template\Drone Call Lab`.

### Calling and making room

The HUD counts all saved squad members, including unloaded drones. The server checks for a change once per player tick and sends just the new count to the owner. The client displays the count while positive. On transition to zero it holds for 1.5 seconds and fades over 750 ms. The FOLLOW network registration is now version 3. Update both sides together.

The group call checks distance first, with drone number breaking ties. The nearest eligible 100 keep the usual formation ordering by armor and drone number. A full squad cannot take more through tapping or sweeping. If an older save has more than 100 assigned members, only the first 100 in saved order remain assigned. Excess drones stay in the world.

Front recruits keep their approach lane at long range, then check overhead and side clearance, including nearby entities. A close drone can divide its normal catch-up thrust between moving ahead with a walking owner and clearing their lane. Physical collision and fuel costs still apply. A fully sealed path or a drone pinned on all sides can still block movement.

## Drone Hundred Lab

Find the prepared save at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Hundred Lab`. Launch IntelliJ **Client** with Java 25 and `Blockdrones.main`, or launch with `.\gradlew.bat runClient`. Use **Dev** and choose **Singleplayer → Drone Hundred Lab**.

1. On diamond, double-tap Caps Lock and give the 100 fueled, armored drones eight seconds to form ten rows of ten. F5 twice from first person looks back at them.
2. Follow cyan upstairs. Turn left on each orange tile. Pause between the emerald walls, turn around, walk down and turn right twice. Keep walking to diamond so every row has room.
3. Reset for a full climb. Follow the same course through the emerald walls and keep going to gold. Face down the cyan strip and let the entire line arrive. The last drone needs about a minute to reach the upper floor after you stop. Double-tap to dismiss everyone.

Close Minecraft and run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\HundredLab-template\Restore.ps1` from the project root. This archives the played save and copies `runs\HundredLab-template\Drone Hundred Lab` into the client saves.

### Large squads

A full ten-by-ten formation spans 16.75 blocks including drone width, with the last row centered 25 blocks behind the player. Give the squad open space to reform. The narrow crossing still takes one drone at a time. A large group needs time to clear the previous passage before attempting another.

With more than twelve waiting, drones keep their spacing while the lead explores. Once it confirms an exit, the columns advance together and the front wings move inward. Waiting drones can rise over a low obstruction if their swept volume is clear. Each departure selects the closest ready drone from up to 100 waiting members. Reaching a flight waypoint refreshes the shared route timer, so progress keeps the tail following through a long crossing. Normal terrain, entity, chunk, visibility and power checks still apply.

When a large squad reverses on the stairs, it keeps the wings on their original sides. A full rectangle reverses the row and column order. A short last row keeps its own width. Both preserve the armor ranking. A returning player has to pass each waiting row before its drones move into the walking lane.

## Drone Turnaround Lab

Find the prepared save at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Turnaround Lab`. Launch IntelliJ **Client** with Java 25 and `Blockdrones.main` or run `.\gradlew.bat runClient`. Use **Dev** and open **Singleplayer → Drone Turnaround Lab**.

1. Double-tap Caps Lock on diamond. Give the six fueled drones four seconds to form up.
2. Follow cyan up the stairs and turn left on each orange tile. Halfway up the second flight, turn around between the emerald walls and walk straight back down. Turn right twice to return to diamond.
3. Check for two rows of three with F5 twice. Repeat the trip, pausing between the emerald walls before descending. For a shorter turn, reverse on the landing.

With Minecraft closed, run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\TurnaroundLab-template\Restore.ps1` from the project root. This archives the previous playthrough and restores `runs\TurnaroundLab-template\Drone Turnaround Lab`.

### Reversing on a staircase

FOLLOW compares horizontal movement in the owner's continuous route reports. Turning the camera while standing still leaves the order unchanged. Walking back can reverse the line while the lead drone is still around a bend. Each drone already inside retraces its own part of the shared route. Drones still approaching the first step move aside. The return stays active across bends the lead drone had yet to reach.

Flying the vertical and horizontal parts of a step separately takes longer than walking down it. During a stair crossing, the leader leaves about 4.25 blocks of clearance from the owner and the rest leave space between their turns. On reversal they can use normal catch-up power. At the lower entrance they stay to the sides until the owner passes their row, then reform. Fuel, collision and loaded-space checks remain in effect.

## Drone Stair Lab

The prepared save is at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Stair Lab`. Use Java 25, the **Dev** identity and IntelliJ **Client** with `Blockdrones.main`, or launch `.\gradlew.bat runClient`. Choose **Singleplayer → Drone Stair Lab**.

1. On diamond, double-tap Caps Lock. Give the six fueled drones four seconds to form up. At **01 Straight**, follow cyan up the quartz steps. Stop on gold in the middle room and press F5 twice to check both rows.
2. Continue through **02 Switchback**. Turn left on each orange tile and follow the second flight to the top floor. Wait on gold and check that all six caught up. The top room is directly over the middle room.
3. Turn around for **03 Return**. Descend, turn right twice, and continue to the middle gold tile. Walk down the straight flight to diamond.

With Minecraft closed, run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\StairLab-template\Restore.ps1` from the project root. It archives the previous playthrough and restores the pristine `runs\StairLab-template\Drone Stair Lab`.

### Stair flight

A player can change elevation while crossing into another block or move across both halves of a tread without leaving that column. FOLLOW now records a flight point above the high edge of each upright stair the owner traverses. The owner supplies the route from the surface underfoot. These temporary movement orders share the existing 20-second lifetime and have a separate 192-entry limit. They confer no extra sight.

The lead drone splits a height change into vertical and horizontal moves, checking the swept cube at each step. It keeps the horizontal heading through vertical moves so it can turn across a landing. Open stairs can start a queue even without a narrow door. Return trips use the height of the local flight when matching a remembered path. A drone on a different floor can continue even if its horizontal position is close to the owner. If a quick turn boxes in the assigned leader for five ticks, a nearer waiting drone within three blocks of the entrance can go first. Ordinary collision and fuel costs apply.

## Drone Indoor Lab

The save is at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Indoor Lab`. Launch IntelliJ **Client** on Java 25 with `Blockdrones.main` or run `.\gradlew.bat runClient`. Use **Dev** and select **Singleplayer → Drone Indoor Lab**.

1. Double-tap Caps Lock on diamond and wait four seconds for the six powered drones. They carry fuel, mixed armor and equipped extraction modules.
2. Follow cyan through **01 Forks**. Turn on orange, passing the unmarked branches. Stop on the gold tile in the middle room without turning around. Press F5 twice from first person to see both rows.
3. Follow cyan through **02 Panels**. Pass the open oak door and overhead trapdoor. The plate near the last turn closes the stone-brick wall behind you. Keep walking to gold at **03 Regroup**. Count all six, check the wall and inspect the restored panels in Creative. The plate makes this a one-way course.

With Minecraft closed, run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\IndoorLab-template\Restore.ps1` from the project root. It archives the played copy and restores `runs\IndoorLab-template\Drone Indoor Lab`.

### Branches and temporary access

The server samples the same-dimension owner's movement while FOLLOW is active. Each squad remembers the latest departure from up to 192 cells for 20 seconds. Revisiting a cell replaces the old choice. A dimension change or a large jump clears the trail. These transient orders supply movement and spacing only. Camera orientation, block data and combat targets still require normal observation. Recruitment still requires sight.

The lead drone matches the route at each junction, allowing for the player walking on either side of a two-wide passage. It checks actual clearance locally before committing the line to a turn. Low junctions keep the line together. In a shaft the line waits for the next vertical or horizontal order. Continuous steps work best. Teleports, skipped cells, an unseen entrance, long delays or routes beyond the search bounds can still interrupt following.

Drones keep their normal collision box. A blocking dry, unpowered wooden door or trapdoor in a committed flight cell can come down temporarily. Both halves of a door must match. For a newly sealed straight run with no local forward, side or upper exit, the lead drone waits a second and backs off for a clear shot. It needs a solid lower block, a plain full building block above, a clear beam and a suitable equipped extraction module. One cut per passage uses ordinary green cooldown and wear. A thick wall can still stop the squad.

Access requires an active owner, build and interaction permissions, loaded terrain, world border clearance, mob griefing permission and successful destruction checks for every block. Blocks with stored inventories or fluids are excluded. No drops or cargo are generated. The level saves the exact states of up to 128 pending repairs. After 30 ticks it checks every five ticks for loaded, vacant space and valid support, even after dismissal or reload. Later conflicting edits take precedence. Removing the support or occupying the opening can delay restoration.

## Drone Corner Lab

Save at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Corner Lab`. Launch IntelliJ **Client** on Java 25 with `Blockdrones.main` or run `.\gradlew.bat runClient`. Keep the **Dev** identity. Choose **Singleplayer → Drone Corner Lab**.

1. Double-tap **Caps Lock** on the diamond tile and give the six fueled drones about four seconds to form up.
2. At **01 Two bends**, follow cyan and turn at the orange floor tiles. Keep moving around both right angles without waiting for the drones. Stop on gold facing along the course and press **F5 twice** from first person. Expect two rows of three with the stronger shells at the corners.
3. At **02 Four bends**, do the same through the longer tunnel. Wait at **03 Regroup** on gold. For a return test, back along cyan with **S**, changing your facing at each bend. Wait on the middle gold tile, then continue to the diamond tile.

With Minecraft closed, run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\CornerLab-template\Restore.ps1` from the project root. It archives the played copy and restores `runs\CornerLab-template\Drone Corner Lab`.

### Blind turns

Once a member sees the owner enter a narrow passage, the drone leading the line checks the next block ahead and the space on either side. If the front is blocked and only one side continues, the lead drone reaches the corner before turning. The other drones follow those same points in order and check their own clearance. Only the owner's movement orders continue through walls. A drone can continue around successive bends while the owner is out of sight.

The squad keeps up to four previous passages in memory for return trips. Each route is bounded to 128 points and every step still requires loaded space, collision clearance and flight power. Progress along a newly discovered leg refreshes the eight-second memory of the crossing. A blocked route releases the drones to ordinary obstacle recovery. At a junction the lead drone now checks [the owner's route](#branches-and-temporary-access). The route memory is temporary and clears on restart.

## Drone Return Lab

The save is at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Return Lab`. Launch IntelliJ **Client** with Java 25 and `Blockdrones.main` or run `.\gradlew.bat runClient`. Keep the **Dev** identity and choose **Singleplayer → Drone Return Lab**.

1. At the diamond tile, hold Caps Lock once and sweep across the three nearest drones. Watch them rise or move to the side and settle behind you. Look back with F5 twice from first person.
2. Double-tap to dismiss the three. Double-tap again at spawn to recruit all six. Let them form two rows.
3. Follow cyan through the first opening. Before everyone has crossed, hold **S** to back through it without turning. Continue several blocks into the open and count six followers.
4. Walk forward again. Reverse halfway through the glass tunnel. Try the whole tunnel in both directions and repeat at the open oak doors. Use the gold tiles to check the formation between runs.

With Minecraft closed, run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\ReturnLab-template\Restore.ps1` from the project root. It archives the played copy and restores `runs\ReturnLab-template\Drone Return Lab`.

### Making room

New recruits approaching from the front use the original heading while the owner continues aiming. They climb before closing in or take a side path under a low ceiling. Normal collision, fuel and obstacle recovery still apply.

On a return trip the squad reuses the last observed passage. Drones inside reverse from their current positions. A drone in the player's path gets priority, falls back with the player and slows once there is room. The wings wait for the player to pass the entrance. Drones already clear of the passage spread to the sides, then return to their armor-ranked positions. A trailing drone can finish one crossing while remembering the next. Pausing in the opening can leave followers waiting until there is room to pass.

## Drone Passage Lab

Save at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Passage Lab`. Launch IntelliJ **Client** with Java 25 and `Blockdrones.main` or run `.\gradlew.bat runClient`. Keep the **Dev** identity. Choose **Singleplayer → Drone Passage Lab**.

1. Double-tap **Caps Lock** at spawn. Give the six fueled drones about four seconds to form two rows of three.
2. Walk along cyan through **01 Doorway**. Stop on gold facing down the course. Press **F5 twice** from first person to watch the drones file through and fan out. Press F5 once more to return to first person.
3. Repeat at **02 Tunnel** and **03 Oak doors**. Wait for all six at each gold tile. The glass tunnel is eleven blocks long. The open oak doors form a pair. Check that the stronger shells return to the corners.

With Minecraft closed, run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\PassageLab-template\Restore.ps1` from the project root. This archives the played copy and restores `runs\PassageLab-template\Drone Passage Lab`.

### How passage flight works

When a follower sees the owner enter a one- or two-block-wide opening, the squad temporarily queues by distance, giving priority to drones in the center lane. Drones approach the entrance in turn and follow the observed centerline, dipping below two-block ceilings. Each drone checks its own movement and spends flight power as usual. As drones clear the exit they make space for the followers behind them and resume their assigned armor-ranked positions. Walk several blocks past the opening to leave room for the rear row.

The [blind turn update](#blind-turns) lets the squad continue through bends after losing sight. Closing the passage can still interrupt the crossing. Drones occupy a full block. A clear one-block doorway works, but an open vanilla door in a single-block frame leaves only 13/16 of a block. A single wooden panel now uses [temporary access](#branches-and-temporary-access).

## Drone Pathfinder Lab

Save at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Pathfinder Lab`. Launch IntelliJ **Client** on Java 25 with `Blockdrones.main` or run `.\gradlew.bat runClient`. Keep the **Dev** identity. Choose **Singleplayer → Drone Pathfinder Lab**.

1. **01 Detour** — Tap Caps Lock on BD-1 from spawn and wait three seconds for it to settle behind you. Walk straight across the pressure plate to the gold tile. The orange gate closes behind you. Press F5 twice to watch the drone back out of the passage, round the obstruction and return. Keep facing down the cyan stripe.
2. Double-tap Caps Lock at the gold tile to dismiss BD-1. Return to first person and walk along cyan to the diamond tile at the second station.
3. **02 Armor** — Double-tap Caps Lock facing the drones. Press F5 twice and tilt the view to see the rows. The larger call radius may also reach BD-1. Check that the diamond shells take the outer corners. The floor markers show the intended arrangement.

The gate is single-use. With Minecraft closed, run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\PathfinderLab-template\Restore.ps1` from the project root. It archives the played copy before restoring `runs\PathfinderLab-template\Drone Pathfinder Lab`.

## Drone Squad Lab

Save at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\Drone Squad Lab`. Launch IntelliJ **Client** with Java 25 and `Blockdrones.main` or run `.\gradlew.bat runClient`. Keep the **Dev** identity and choose **Singleplayer → Drone Squad Lab**. All eight owned drones are powered and supplied with coal blocks.

1. On the diamond tile at **01**, tap Caps Lock on BD-1. Press F5 twice from first person to look back. A centered drone can obscure the rear camera after just one F5.
2. At **02**, double-tap to dismiss. Double-tap again without moving. The radius now includes BD-8 if visible. You can also start with the double-tap while looking at BD-1.
3. At **03** and **04**, check that BD-7 stays behind the wall. BD-8 is twelve blocks from spawn and now in range. Walk the cyan line toward **05**, turn, and watch the squad catch up. Double-tap again to leave them hovering.
4. To try a sweep, face the dismissed drones within 64 blocks, then hold Caps Lock and move the crosshair across them.

With Minecraft closed, reset from the project root. The script archives the played copy and restores the pristine save from `runs\SquadLab-template\Drone Squad Lab`.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\SquadLab-template\Restore.ps1
```

## Verification

### Call Lab follow-up

- The new `follow_call` GameTest reproduced the close recruit blocking the second walking step. Tests now check player clearance under a ceiling and in open air, first-hit and wall rejection, a 60-block approach, nearest-first recruitment, the 100 limit, shutdown and dismissal. Updated `follow_orders` to check 64 and 65 blocks, plus unchanged right-click range. The larger empty `call_range` fixture keeps the test in ticking chunks.
- Generated the lab with `.\gradlew.bat --offline --console=plain -I runs/008/call-host.gradle runServer` and launched copies with `.\gradlew.bat --offline --console=plain -I runs/008/call-play.gradle runClient`. The first two sweeps selected five of eight. Minecraft's lookup tables produced slightly short direction vectors at three angles. Normalizing the client direction fixed all three while keeping server validation. The final run tapped a drone 61 blocks away, acquired all eight at 48–50 blocks with one hold, and called the nearest 100 of 109. The owner walked the 37-block lane with no recorded horizontal collision or follower overlap. All 100 formed up. Checked client screenshots of the count, zero, partial fade and disappearance.
- Ran `.\gradlew.bat --offline --console=plain build prepareClientRun runGameTestServer` on Java 25. Seven JUnit tests and all 76 required GameTests passed. Early avoidance changes stalled drones leaving passages. Restored normal obstacle recovery when there is no clear way to yield. An earlier laser ring plane failure passed unchanged on the final runs. Reset twice and verified 35 files by hash. Saves, screenshots and development harnesses remain under ignored `runs`.
- Simulated key events, camera angles and normal walking in the integrated client. No physical keyboard, sprint, second live player or obstructed 100-drone corridor test. Distant targeting depends on the client tracking the drone. Older playtest worlds may call additional drones with the expanded radius.

### Hundred Lab follow-up

- Reproduced a player collision on descent. A subsequent run kept the lane clear but left 85 drones out of place. Mirroring the wide formation and keeping waiting drones on their own side solved the crossing problem. In an early full climb just 60 reached the landing in 2,300 simulated ticks. Feeding the front rows and dispatching nearby drones allowed 100 through.
- The required `follow_hundred` GameTest uses an empty 32 × 8 × 64 hangar to keep the course in ticking chunks. It recruits 50 and 100 at once, checks immediate and paused reversals at walking speed, and runs a separate 100-drone climb. Assertions cover membership, player clearance during the return, flight speed, solid blocks, all members reaching the landing on the full climb, unique formation slots and dismissal.
- Generated the lab with `.\gradlew.bat --offline --console=plain -I runs/008/hundred-host.gradle runServer`. The first spawn landed on the upper floor. After adjusting the floor, two sign supports in the lower hall interfered with regrouping and left ten drones downstairs on a full climb. Moved the labels overhead, added clearance checks for climbing over low obstacles while queued and retained both low obstructions in the full-climb GameTest.
- Opened fresh copies of the prepared save with `.\gradlew.bat --console=plain --offline -I runs/008/hundred-play.gradle runClient` for the reversal and `.\gradlew.bat --console=plain --offline -I runs/008/hundred-climb.gradle runClient` for the full climb. Automated Caps Lock, camera and walking input in the integrated client. In the final runs all 100 were recruited, stayed in FOLLOW, and occupied distinct slots after each trip. No sampled overlap with the walking player. The line reversed after a 24-tick pause and settled 32 client ticks after the player stopped on diamond. On the separate full climb, all 100 passed the landing and the last slot filled 1,070 client ticks after stopping on gold (about 54 seconds).
- On the local Core i7-10750H with Java 25, render distance 16 and simulation distance 12, the integrated server tick event interval from Pre to Post measured a median of 2.18 ms and 95th percentile of 4.80 ms during the turnaround (709 samples), and 2.26 and 5.92 ms respectively during the climb (1,427 samples). These cover the start of walking through the end of each run. They measure whole-server work between those hooks, excluding the sampling code. They do not isolate drone cost or measure rendering. No second live player, sprinting, long chains of passages or larger populations tested.
- Ran `.\gradlew.bat --offline --console=plain build prepareClientRun runGameTestServer`. Seven JUnit tests and all 75 required GameTests passed. The existing laser ring damage and plane tests failed intermittently on an earlier development run and passed unchanged on the final run. Restored twice and verified the 35 installed files by hash. The lab, launch harnesses and logs stay under ignored `runs`.

### Turnaround Lab follow-up

- Reproduced a drone blocking the bottom step. Further tests exposed a second queue at a bend and early regrouping across the owner's path. The new `follow_stair_return` GameTest checks a six-drone switchback and square spiral. It covers turns on the first flight, the landing and the next flight, both immediate and paused returns. It checks player clearance before and after movement, terrain, speed, membership and formation.
- Generated the save with `.\gradlew.bat --offline --console=plain -I runs/008/turnaround-host.gradle runServer` and opened a fresh copy with `.\gradlew.bat --console=plain --offline -I runs/008/turnaround-play.gradle runClient`. Simulated Caps Lock, walking and camera input drove two trips to the emerald walls in the same session. The first reversed immediately and the second paused for 24 client ticks. All six stayed in FOLLOW, with no sampled player overlap. All six lost sight of the player together in 216 samples. They returned to two rows of three on both trips.
- Ran `.\gradlew.bat --offline --console=plain build prepareClientRun runGameTestServer` with Java 25. Seven JUnit tests and all 74 required GameTests passed. Ran the [reset](#drone-turnaround-lab) twice and verified all 33 installed files against the pristine copy by hash. The development harnesses, logs and saves stay under ignored `runs`.
- Tested at walking speed on upright stairs with a clear lower exit. Sprinting, larger squads, a blocked exit and a second live client remain unverified.

### Stair Lab follow-up

- The original squad missed the winding landing. Early fixes exposed a second queue forming during a reversal and a double doorway choosing the wrong side of the stairwell. The stair GameTest now checks a six-drone switchback and a square spiral that exits twelve blocks above the entrance. Each route runs up, down and up again with speed, collision, sight loss, landing and formation checks. Three new followers also descend without prior route memory, both on open stairs and through a double doorway.
- Generated **Drone Stair Lab** with `.\gradlew.bat --offline --console=plain -I runs/008/stair-host.gradle runServer` and opened fresh copies with `.\gradlew.bat --console=plain --offline -I runs/008/stair-play.gradle runClient`. The first ceiling blocked the walking player. Raised the stairwell ceilings and verified the route with simulated Caps Lock, walking and camera input. Server samples every two client ticks recorded all six crossing the straight flight and switchback both ways and reforming at all four stops. The squad lost sight together around the bends and retained all members. No second live client or physical keyboard test.
- A repeat client run after a quick turn on the top floor left all six waiting for a leader that two of them had boxed in. Replayed the measured positions in the stair GameTest. Zero crossed before the change. All six crossed after allowing a closer waiting drone to lead. The final client run confirmed six at each stop and both crossings of each staircase. All six lost sight together in 22 samples.
- Ran `.\gradlew.bat --offline --console=plain build prepareClientRun runGameTestServer` on Java 25. Seven JUnit tests and all 73 required GameTests passed. Some earlier runs saw intermittent failures in the existing laser ring damage and plane tests. A concurrent development launch also interrupted one test run with a missing test class. Ran the final build after the client closed. No changes to the laser or blast tests.
- Ran the reset twice and compared all 33 installed files to the template by hash. The saves, logs and launch harnesses remain under ignored `runs`. Standard upright stair blocks were tested. Interrupted routes, skipped steps and separations beyond the existing route and memory limits can still require regrouping.

### Indoor Lab follow-up

- Reproduced the wrong branch with a straight decoy. A second issue at wider intersections released the line too early. Tested the correction through one- and two-wide forks in both directions with all six losing sight. The access test covers a door that closes behind the player, a trapdoor, a sealing wall, a rejected cut without equipment, iron panel and ownership exclusions, collision, module wear, no item drops and the saved repair after dismissal. A separate test descends through a hatch to a lower room.
- Generated the world with `.\gradlew.bat --offline --console=plain -I runs/008/indoor-host.gradle runServer` and launched fresh copies with `.\gradlew.bat --console=plain --offline -I runs/008/indoor-play.gradle runClient`. The initial shot lacked an air gap. The final lead drone backed up one eighth of a block and cut only the upper stone brick. Both bricks, the open oak door and the closed overhead trapdoor were in place at the finish.
- Simulated Caps Lock, walking and camera input. Server samples every two client ticks found no wrong turns in either hallway. All six were out of sight together in 11 samples and recovered their two rows in both rooms. The client course runs forward only. No second live player, physical keypresses or large squads tested.
- Ran `.\gradlew.bat --offline --console=plain build prepareClientRun runGameTestServer` with Java 25. Seven JUnit tests and all 72 required GameTests passed. Earlier runs saw intermittent failures in the existing laser ring damage and plane tests. Both passed without changes to those systems. Ran the reset twice and compared all 33 installed files with the template by hash. Generated worlds, harnesses and logs remain local under ignored `runs`.

### Corner Lab follow-up

- Ran `.\gradlew.bat --offline --console=plain build prepareClientRun runGameTestServer` on Java 25. Seven JUnit tests and all 69 required GameTests passed. Before the change none of the six drones traversed the first blind dogleg. The new GameTest checks forward, reverse and repeated crossings through both one- and two-block-wide bends. It verifies sight loss, single-file travel, speed, wall clearance, membership and regrouping. The return through the wider tunnel hugs the inside wall to break sight. Kept the flight fixtures inside the ticking chunk after a drone unloaded at the boundary.
- Generated the save with `.\gradlew.bat --offline --console=plain -I runs/008/corner-host.gradle runServer` and opened fresh copies with `.\gradlew.bat --console=plain --offline -I runs/008/corner-play.gradle runClient`. The first return trip stalled at the earlier tunnel after the squad had crossed a second one. Remembering previous routes fixed that case. The final run used simulated movement and camera input. Server samples showed all six traversing the two-bend and four-bend tunnels, then backing through both. All six were out of sight together during the longer crossing. They stayed in FOLLOW and recovered their two rows at all four stops. No second live player or branching maze tested.
- Ran the reset twice. The played copy was archived and all 33 installed files matched the template. Generated saves, harnesses and logs are local under ignored `runs`.

### Return Lab follow-up

- Ran `.\gradlew.bat --offline --console=plain build prepareClientRun runGameTestServer` on Java 25. All seven JUnit tests and 68 required GameTests passed. The passage test now reverses repeatedly with six drones and checks owner clearance, collision, squad membership and regrouping. A new sweep test checks deferred recruitment, a mismatched ray, overhead clearance and passing sideways below a low ceiling. An earlier run reported a failure in the existing laser ring damage test, which passed on subsequent runs without changes to laser code.
- Generated the save with `.\gradlew.bat --offline --console=plain -I runs/008/return-host.gradle runServer` and opened fresh copies with `.\gradlew.bat --console=plain --offline -I runs/008/return-play.gradle runClient`. Early passes exposed a follower waiting in the player's lane, a wing cutting across the exit and the last drone dropping its first route when the player reached a second opening. Center priority, temporary clearance beside the exit and finishing the first crossing addressed these cases. The harness used synthetic NeoForge input, camera rotation and normal walking keys. The last runs recorded server positions without calling the navigation code.

- In the final client run one hold acquired all three near drones across the 300 ms boundary. After dismissal and a group call, all six stayed in FOLLOW. They returned to the expected two rows after reversing at the doorway, midway down the tunnel, after clearing the tunnel and through the oak doors. Every sampled crossing stayed on the centerline. Ran the reset twice and compared all 33 files with the pristine template. No physical keyboard, second live player, sharp bends or large squads tested. The FOLLOW payload uses version 2, so update client and server together.

### Passage Lab follow-up

- Ran `.\gradlew.bat --offline --console=plain build prepareClientRun runGameTestServer` with Java 25. Seven JUnit tests and all 67 required GameTests passed. The new GameTest moves an off-center player south through a doorway and east through a five-block tunnel. It checks six followers for queue entry, clearance, alignment and formation recovery. An earlier run also saw a failure in the unrelated laser ring plane test. It passed on subsequent runs without changes to the laser code.
- Generated the lab with `.\gradlew.bat --offline --console=plain -I runs/008/file-host2.gradle runServer`. Opened fresh copies with `.\gradlew.bat --console=plain --offline -I runs/008/file-play.gradle runClient`. An early run exposed a rear-center follower blocking the exit. The squad now leaves space for later arrivals. A subsequent run drifted off course before the oak doors. Repeating with the test player's yaw held straight confirmed that all six passed all three stations on the centerline and returned to their assigned slots. The integrated client used simulated keys and walking input. No second client, tight bends or large squads were tested.
- Ran the reset twice and checked all 33 files against the pristine template. The saves, launch harnesses and logs stay in ignored `runs`.

### Pathfinder Lab follow-up

- Ran `.\gradlew.bat --offline --console=plain build prepareClientRun runGameTestServer` with Java 25. Seven JUnit tests and 66 required GameTests passed. New checks cover a closed dead end, climbing a wide wall, waiting for a blocked slot to clear, armor ranking and a live armor swap. Early tests exposed a search that kept moving backward and a test arena that could extend outside a ticking chunk. Scoring now uses straight-line distance with a small heading preference. The expanded test arenas are centered in a ticking chunk.
- Generated the lab using `.\gradlew.bat --offline --console=plain -I runs/008/route-host2.gradle runServer` after the original roof caused a rooftop spawn. Opened fresh copies with `.\gradlew.bat --offline --console=plain -I runs/008/route-play.gradle runClient`. The integrated client used synthetic key events and walking input. The pressure plate sealed the orange gate. BD-1 backed out, flew around the side and settled 2.5 blocks behind Dev. At the second station all nine reached their assigned slots with diamond at the corners, iron at the edge middles and the bare chassis at center. The reset archived the old copy and all 33 restored files matched the template. No second simultaneous client or large-squad benchmark.

### Original Squad Lab

- Ran `.\gradlew.bat --offline --console=plain build prepareClientRun runGameTestServer` with Java 25. Seven JUnit tests and all 64 required GameTests passed. The new tests cover targeting, power, ownership, the ten-block boundary, occlusion, a mounted TURRET, unloaded dismissal and six-drone crossings at four headings. Early failures exposed a mock player without a network connection and a blocked descent. Separating message delivery from command evaluation and adding vertical clearance moves resolved both.
- Generated the disposable lab with `.\gradlew.bat --offline --console=plain -I runs/008/world.gradle runServer`. Opened copies with `.\gradlew.bat --offline --console=plain -I runs/008/play.gradle runClient`. The local harness supplied NeoForge key events through the client binding. Checked a single tap, holding across targets, repeat events, double-taps over a drone and over empty space, restart with six members, turning, walking and dismissal. The initial crossing test showed two drones climbing together. Axis slides, yielding and a short memory of the last visible slot restored formation. The final spacing kept the second row clear of the default rear camera. All six reached their slots after walking, both excluded drones stayed idle, and dismissal left all eight outside FOLLOW.
- Ran the reset script twice and compared all 32 installed files with the template. Generated saves, harnesses and logs are local under ignored `runs`. No physical keyboard or second live multiplayer client was tested. Owner feedback requested on tap timing, row spacing and turns.
