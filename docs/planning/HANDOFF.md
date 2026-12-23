# Blockdrones session handoff

Updated 2026-12-22 after [TURRET Survival Lab](BLOCK-007.md#turret-survival-lab). Read [README.md](../../README.md) and [AGENTS.md](../../AGENTS.md) and check Git status. Local implementation is unpublished. The checkout was fast-forwarded to the approved planning commit `f40e512`. Preserve all untracked BLOCK-006 and BLOCK-007 sources, tests, models, textures and sounds together. Leave the legacy repository untouched.

## Current state

[Personal Guardian](PERSONAL_GUARDIAN.md) has the universal chassis, hover, inventory, owner controls, armor, lighting and death blasts through [BLOCK-006](BLOCK-006.md). The integrated [laser](../design/LASERS.md) now supports instant green harvesting and five orange modes, plus 21 modules with exact fractional wear. Only Creative owners can test-fire nearby drones. The fourth LED remains dark. [TURRET](../catalogs/TURRET.md) is the first autonomous directive. DEFEND_PLAYER, other colors and recipes remain separate.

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

The previous **TURRET and Ring Range** remains available. Its Fire controls page has been replaced by the main screen and **TURRET settings**. See the [earlier range and reset](BLOCK-007.md#installed-directive-range).

## Ready-to-play range

- Run the green **Client** configuration with `Blockdrones.main` and JDK 25 or `.\gradlew.bat runClient`. Keep the default **Dev** identity. Choose **Singleplayer → BLOCK-007 Laser Range** at `C:\Users\jacob\OneDrive\Documents\Blockdrones\runs\client\saves\BLOCK-007 Laser Range`.
- Stand on cyan, right-click the drone, click the mode name to cycle if needed, then Esc, aim and tap **V**. Stay close. The left barrel holds all modules. Follow the stripe right through the [station checklist](BLOCK-007.md#laser-range).
- **01–04** cover bare hands, ore tiers, gold, hay and the last three digs. Save and reopen after one dig. **05–07** cover power, missing equipment, glass and armored allies. **08–11** compare Standard, Rapid, Cluster and Cannon. **12** has a vanilla TNT button. These tests can damage terrain.
- Close Minecraft and run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\BLOCK-007-template\Restore.ps1` from the project root. It archives the used range and restores `runs\BLOCK-007-template\BLOCK-007 Laser Range`. The world, template, restore script and helper runs are local and ignored by Git.

## Orange blast comparison

**Orange Laser Proving Ground 5** remains available at `runs\client\saves\Orange Laser Proving Ground 5`. Use its **07** station for TNT and **08** for Harvest. Its older five-block markers predate the new 7.5-block kick. Reset with Minecraft closed using `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\runs\Orange5-template\Restore.ps1`.

## Verification and next decision

- [Survival Lab verification](BLOCK-007.md#survival-lab-verification) passed all seven stations in the integrated client, seven unit tests and 51 dedicated GameTests. The installed copy matches all 34 pristine files. Below 25% health **Escape and fire** is the default. Saved policies persist, including **Hold position** at 03. The owner confirmed 24 Ring beams by default, 24 HP per distinct victim and a 144 HP direct cap. Bounded routes can fail, and green cuts require the owner in the same dimension.
- [Original verification](BLOCK-007.md#verification) covers all 12 general stations and two-client ownership, reconnect and beam synchronization before the balance passes.
- Await owner feedback on the 60-second Ring cooldown, escape routes and immediate kick, then approval for the next ticket. For cross-cutting follow-up work use **GPT-6.3 Astra / high** if available, with **GPT-6.2 Sol / high** as fallback. Preserve the [December 18 decisions](../design/2026-12-18_DESIGN_DECISIONS.md).
