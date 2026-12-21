# BLOCK-006 — Complete drone and armor visual implementation

**Implemented locally on 2026-12-21.** The owner selected the approved universal chassis, seven equipped shells and seven inventory sprites before the combat laser. See [verification](#verification-on-2026-12-21) for results and remaining playtesting.

## Visual guide

The dark chassis and each material variant use the same one-block model. The renderer selects the bare or armored light map along with the skin for the actual armor slot. Each 64×32 skin includes the exposed chassis so the shell adds no second opaque draw or collision volume. The seven hollow, faction-neutral 16×16 item sprites have their own generated item models. The placer shows the unpowered chassis.

### Owner feedback and visual revision

The owner found the first pass bulky and the mirrored wiring around the eye too spider-like. The revised chassis uses different circuit layouts on each side. Traces cross the bare edges in recessed channels. Moving the traces to the perimeter leaves the round camera lens clear. The four LEDs now measure 1/16 block per side, down from 3/32, with the same status order and thresholds.

The owner then requested that equipped armor cover the wiring at the edges. The rails and corner plates of every tier hide both the recessed channels and their glow. The eye, four LED positions, vents and circuitry inside the open faces remain visible. Removing or breaking the armor exposes the continuous wiring again. Asset tests check the seams of the bare light map and the coverage of both lit and unlit wires on every shell.

The owner requested a coarser pixel scale to fit vanilla blocks and items. Chassis and armor faces went from 64×64 to 16×16, and armor icons went from 32×32 to 16×16. The 128×64 emissive textures use 32×32 samples per face so the narrow glowing wires occupy half a surface pixel. The eye and four LED sockets align to the 16×16 grid.

Compared the revised chassis and all seven shells with a furnace and crafting table in a loopback Creative world. Checked the armor icons and placer alongside vanilla materials at GUI scale 3. Full-pixel glowing wires looked bulky in the first trial, so only the lighting uses a finer grid. The local comparison is `runs/visual/vanilla/review.html`. The packaged JAR contains the revised skins, both light maps and all seven transparent sprites. Four JUnit tests and 28 dedicated GameTests passed on JDK 25 with `.\gradlew.bat build runGameTestServer --offline --console=plain`.

The owner liked the in-world drones but found the smaller inventory frames squished. All seven 16×16 sprites now use a centered front post, evenly sized side openings and longer uprights. The asset test checks that the post separates the two open sides and that the top stays open. The chassis, equipped shells and lighting are unchanged.

Reviewed the cubic frames in Creative search, the hotbar and the drone menu at GUI scale 3 using the loopback client. The local comparison is `runs/visual/cubic/review.html`. Verified all seven packaged icons against their source files. With the same JDK 25 build and GameTest command, all four JUnit tests passed. The first server run failed `drone_blast_cargo` waiting for removal and `drone_blast_reload` waiting for a pending explosion. Two unchanged reruns passed all 28 GameTests. The cause of the intermittent failures remains unconfirmed.

### Color and status readings

Until explicit faction colors exist, the server derives a stable hue from the saved owner UUID. Unowned drones use white. Colors can coincide and have no role in permissions. The server synchronizes the hue, equipped tier and two cargo readings through tracked entity data. Health already synchronizes through Minecraft. No cargo stacks, owner UUID or per-tick fuel counters are sent for rendering.

The four front positions read left to right. The thresholds are playtest defaults.

| Light | Health | Fuel at normal hover | Free cargo slots (18 total) |
| --- | --- | --- | --- |
| Light blue | ≥90% | ≥45 min | 17–18 |
| Light green | ≥70% to <90% | 30 to <45 min | 13–16 |
| Yellow | ≥50% to <70% | 15 to <30 min | 9–12 |
| Orange | ≥25% to <50% | 5 to <15 min | 5–8 |
| Red | Alive below 25% | Positive, below 5 min | 0–4 |

The fourth position, **danger**, stays black. Drones lack line-of-sight threat perception, so this carries no safety information. Power-off, death and fuel exhaustion extinguish every light. Overdrive remains future work.

Fuel includes the current burn plus usable furnace fuels in cargo, allowing for container remainders. The server caches the reserve and number of empty slots until cargo or block position changes. The estimate assumes 20 ticks per second and ordinary hover. Accelerated travel spends ticks faster. The nearby menu still shows only the active burn. Partial stacks occupy their slots.

## Command-free playtest

1. In a disposable Creative world search for **Drone Armor**. Compare the seven hollow frames with the Drone Placer in the hotbar. Look for two equally wide sides and an open top on each frame. Place a drone facing you and check the dark eye and four black lenses beneath it.
2. Transfer 16 coal and turn it on. With full health and no other cargo, expect light blue, yellow, light blue and black. Withdraw the spare coal to make fuel red, then return it. Fill the other slots to check red capacity.
3. Equip each tier in the nearby menu and walk around the cube. Compare the leather stitching, chain links, copper patches, iron, gold, diamond and dark netherite trim. Check the eye, circuitry and crosshair ID. Remove a piece and confirm that cargo alone never renders.
4. Turn off on solid ground and inspect all faces. Restart, save and rejoin. Compare with a second player. For exhaustion use a fresh drone with a single stick and wait about five seconds after starting. Keep fall and destruction tests away from builds.

## Verification on 2026-12-21

- Microsoft JDK 25, Minecraft 26.3 and NeoForge 26.3.0.119. Before changes, `.\gradlew.bat build runGameTestServer --offline --console=plain` passed all 27 required tests. After changes, `.\gradlew.bat test --offline --console=plain` and `.\gradlew.bat clean build runGameTestServer prepareClientRun prepareServerRun --offline --no-build-cache --console=plain` passed. Reports show two JUnit tests and 28 required dedicated GameTests. Checked the JAR for all 28 tier assets and the absence of test helpers.
- Tests cover the seven protection and durability values, non-wearability, rejected hits, breaking hit, drops, water exception, persistence, menu permissions and slot rules. Added shell selection, removal, breakage, asset resolution, owner hue, fuel stages, bucket remainders, full cargo, health, shutdown and exhaustion checks. BLOCK-005 balance remains provisional.
- Used temporary helpers under ignored `runs/visual/` with Gradle `runServer` and `runClient` and local init scripts. Helpers supplied Creative items, drove placement, menu transfers and power controls and captured real client frames. Reviewed Creative search, the equipment menu, the chassis, all tiers, front and side detail, IDs, power changes and removal at 1080×720, GUI scale 3. A helper set leather to one durability and applied four points of fall damage. The shell disappeared, health fell to 6.8 HP and the first LED changed to yellow.
- Restarted the loopback server and connected two clients. Both saw the same saved UUID, gold shell, hue and yellow/yellow/blue readings. Both then showed diamond and all lights off after the owner's menu change. The owner restored power and gold after the observer left. Local review page and original screenshots are under `runs/visual/gallery/review.html` and `runs/visual/gallery/screenshots/`. These are ignored local evidence.
- Physical mouse and keyboard play, other GUI scales and live balance remain for owner review. Fuel exhaustion was verified on the dedicated server, with manual shutdown also checked visually.

## Original prerequisite

The seven functional drone armor items and their equipment mechanics are the [BLOCK-005](BLOCK-005.md) baseline. Previously missing armor source, tests, item definitions and documentation were published in `02e48ad` and merged into `master` in `2981f10`. The baseline used placeholder vanilla chestplate icons. Preserve uncommitted work, follow repository approval rules for publishing and leave the legacy repository untouched.

## Approved references

- [Universal drone entity: armor, equipment and starting balance](../design/DRONE_ENTITY.md#armor-and-equipment).
- [Four-LED/faction-colored visual language](../design/2026-12-18_DESIGN_DECISIONS.md#8-drone-visual-language).
- [Approved drone armor inventory sprite concept sheet](../design/art/DRONE_ARMOR_ITEM_SPRITES.png), approved 2026-12-19. It is a design reference, not a final in-game texture atlas.
- Preserve the initial one-block silhouette, solid collision, crosshair ID, falling behavior, ownership, fuel and armor mechanics.

## Deliverables

1. **Unarmored chassis:** Complete the dark, cybernetic exposed-circuit chassis and central optical eye. Retain a one-block silhouette, the intended faction-colored optical eye, circuitry and visual propulsion cues, using real faction/owner appearance state where available. Do not invent an unrelated full faction-management system in this ticket.
2. **Equipped material shells:** Render each of the seven existing equipment tiers (leather, chainmail, copper, iron, gold, diamond, netherite) as a recognizable material-specific shell over the shared chassis. Keep the central eye, all four front LED positions and patches of faction-colored circuitry visible. Equipped shell appearance must reflect the actual armor slot, disappear when removed/broken, and synchronize correctly across clients.
3. **Inventory art:** Produce and install seven separate transparent inventory textures depicting faction-neutral hollow cubic protective frames, not humanoid armor or complete powered drones. Follow the approved sprite concept sheet, remove all seven placeholder vanilla chestplate icons, install the custom textures in the resource pack, check readability at Minecraft inventory scale, use the proposed 32×32 production target if suitable, and verify actual item/model registration for the selected game version. The eighth concept (sponge-based insulated armor) remains a future mechanic; no new functional item or recipe is authorized in this ticket.
4. **Status visual language:** Provide four distinct, single front LEDs in fixed order (health, fuel, inventory capacity, danger). Use the approved light blue → light green → yellow → orange → red progression, with black/unlit when appropriate; all lights (including eye and circuitry) extinguish on ordinary power-off or fuel exhaustion. Bind supported status readings to real server state, including actual remaining fuel; no fake values, omniscient threat detection or misleading all-clear display. If the danger indicator lacks its underlying legitimate perception capability, retain its visual position, explicitly report the missing semantic capability and defer it rather than inventing through-wall sensing. Exact thresholds are still tunable. The future overdrive animation is not required.
5. **Armor mechanics preservation:** Confirm actual armor items remain drone-only, equippable via the dedicated slot, and retain the preliminary protection, durability, break/drop, persistence and menu rules. Run and preserve the existing armor tests; distinguish verified implementation from provisional playtest defaults.

## Out of scope

New armor tiers, insulated armor mechanics, rain lethality, overdrive, recipes, repair/enchanting progression, orange lasers, movement/directive AI, broad faction-system implementation and autonomous civilization features. This ticket finishes the chassis/armor visuals and verifies the existing seven-tier mechanics, rather than redesigning balance or the approved sprite concept.

## Acceptance and validation

- Verify the project is complete locally, with no missing referenced source, test or asset files.
- Build and run applicable GameTests with the selected JDK/NeoForge version. Test armor protection, durability/breakage, water exception, equipment persistence and menu validation; report actual results.
- Launch the development client. Use Creative inventory and the existing command-free placement, power and armor UI to manually inspect the unarmored chassis, all seven equipped appearances, all seven icons, actual equipment removal/breakage and powered/unpowered lights. Inspect front/side views and readability at ordinary gameplay distance and inventory scale; render client screenshots for review. GameTests alone cannot verify rendering.
- Check ownership/faction tint and status display across save/load and client synchronization to the extent that the underlying supported data is available. Document any deliberately deferred visual/status behavior and distinguish exact verified behavior from concept intent.
- Update the current handoff and any affected documentation with the actual implementation state, tests, visual review and remaining issues.

Do not publish unverified code or claim finished assets based solely on the approved concept sheet.
