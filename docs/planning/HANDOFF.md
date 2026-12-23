# Blockdrones session handoff

Updated 2026-12-22 after [Drone Circuit Lab](BLOCK-007.md#drone-circuit-lab). Read [README.md](../../README.md) and [AGENTS.md](../../AGENTS.md) and check Git status. The checkout is at `45622ab` with local changes. Preserve all untracked BLOCK-006 and BLOCK-007 sources, tests, models, textures and sounds together. Leave the legacy repository untouched.

## Current state

[Personal Guardian](PERSONAL_GUARDIAN.md) has the universal chassis, hover, inventory, owner controls, armor, lighting and death blasts through [BLOCK-006](BLOCK-006.md). The integrated [laser](../design/LASERS.md) now supports instant green harvesting, red tunnel sealing and five orange modes, plus 21 modules with exact fractional wear. Only Creative owners can test-fire nearby drones. The fourth LED remains dark. [TURRET](../catalogs/TURRET.md) is the first autonomous directive. The Minecart with Tripod has a shapeless recipe. DEFEND_PLAYER, other colors and general manufacturing remain separate.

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

## Verification and next decision

- [Circuit Lab verification](BLOCK-007.md#circuit-lab-verification) covers the new loop. Three full laps kept the rider on the seat through all four bends and the four-block elevation change. Seven unit tests and 62 GameTests passed. The 14 older BLOCK-007 test saves are archived.
- [Angle Lab verification](BLOCK-007.md#angle-lab-verification) covers the owner's Patrol report. A mounted drone now keeps its tunnel angle on exit and turns from there to its next target. The integrated client held the angle across both exits. The final build passed seven unit tests and all 62 GameTests. The ticket records a transient Ring test failure and a separate test-world save error on earlier runs.
- [Rail Lab verification](BLOCK-007.md#rail-lab-verification) covers the recipe, boarding, moving defense and tunnel clearance. The owner chose the nearest visible free stand or cart, with release on IDLE and emergency escape. Seven unit tests and 61 required GameTests passed. All four client stations worked and all 33 installed files matched the template. Use the same build on both sides. No second client or experimental rail walkthrough this pass.
- [Escape Lab verification](BLOCK-007.md#escape-lab-verification) covers airborne firing, fast green cuts and red placement with the first drop or spare cargo. Below 25% health **Escape and fire** is the default. Saved policies persist, including **Hold position** at 03. The owner confirmed 24 Ring beams by default, 24 HP per distinct victim and a 144 HP direct cap. Bounded routes can fail, and green and red actions require the owner in the same dimension.
- [Original verification](BLOCK-007.md#verification) covers all 12 general stations and two-client ownership, reconnect and beam synchronization before the balance passes.
- Await owner feedback on the circuit bends, slopes and tunnel transitions, then approval for the next ticket. For cross-cutting follow-up work use **GPT-6.3 Astra / high** if available, with **GPT-6.2 Sol / high** as fallback. Preserve the [December 18 decisions](../design/2026-12-18_DESIGN_DECISIONS.md).
