# BLOCK-003 — Drone inventory and civilization panel

Approved 2026-12-18 following the owner's review of the [BLOCK-002 playtest](BLOCK-002.md). See the [interface design](../design/DRONE_GUI.md) for the longer-term five-view panel.

## Play without commands

1. Start **Client** in IntelliJ or use `.\gradlew.bat runClient` with JDK 25. Create a Creative world. Cheats can stay off.
2. Search for **Drone Placer (Creative)** or look in Tools & Utilities. Take coal as well. Use the placer on the top of a block a few steps away. Try a second drone on a neighboring block.
3. Right-click the drone. The two top rows are its 18 saved slots. Use normal chest controls to deposit and retrieve cargo. Shift-click moves stacks between inventories. Try turning it on empty, then add coal and select **Turn on**.
4. **Any eligible furnace fuel in the drone can be consumed**, including wooden cargo. It takes the first usable item in slot order. Burn time shows the current balance in minutes and seconds, excluding items still in the inventory. Try a lava bucket and retrieve the empty bucket.
5. Close the menu and remove the support block. The powered drone should hover. Move away, press **K** and find its ID. Select **Turn off** to let it fall. Check the height first, since fall damage can destroy a drone. Switch it back on to use the saved balance. There is no automatic takeoff or player-directed movement.
6. **K** opens or closes the civilization panel in gameplay. Rebind **Open civilization panel** under Gameplay in Controls. With six or more loaded drones, use the page arrows. **Done** or Escape returns to the game.

## Scope and behavior

- Placement is a Creative-only testing tool with no recipe. No permission to use chat commands is needed. The server checks placement, collision, reach and ownership. All Blockdrones chat commands were removed. Automated tests exercise movement steps directly.
- Only a living, non-spectating owner can use either menu. The nearby menu also requires the same dimension, entity interaction range and line of sight. It uses the existing inventory and vanilla chest handling. Moving away, obstruction, unloading or death invalidates access. The server owns inventory transfers and power changes.
- The panel lists loaded owned drones across dimensions with ID, position, health, current burn time and power. The server indexes them by owner and display number for the current session. A page contains up to five rows. While open the panel requests an update every 20 client ticks and on user action. Each server tick accepts up to four requests per player. Power requests include both display number and persistent UUID. No remote inventory transfers, chunk loading, world scans or enemy status broadcasts.
- The panel currently has one active view. The map, units, facilities, resources and unloaded drone reporting need their supporting systems and later approval. No placeholder tabs. Equipment, directives, autonomous movement and explosions remain separate tickets.

## Verification on 2026-12-18

- Ran `.\gradlew.bat clean build runGameTestServer prepareClientRun --offline --no-build-cache --console=plain` with JDK 25. JUnit and all 14 required GameTests passed. Inspected the JAR for both screens, menu, roster and placer assets. Tests, temporary client instrumentation and the retired command class are absent.
- Adapted command tests to exercise Creative placement, collision, inventory transfer and local power through their new entry points. Two mock players exercise owner isolation. Coverage includes invalid range, obstruction, death, wrong UUID, stale roster requests, pagination, request limits and the existing fuel and movement checks.
- Ran `runServer` and `runClient` on loopback with an ignored temporary Gradle init script and a development-only client helper. The helper invoked the client interaction, shift-click, button and key mapping paths. Inspected screenshots at 960 × 720 and GUI scale 3. Verified placement, inventory access, fuel consumption, withdrawal, power changes in both screens and the empty-fuel message.
- A six-drone run exposed a dropped page change during an automatic refresh. After adjusting the request limit, restarted the server and client, checked both pages, returned to page one, switched off BD-1 remotely and reopened its menu. It retained 44 seconds and three coal. Both processes stopped normally.
- Physical keyboard and mouse usability, simultaneous human players, large populations and installation in a separate distribution remain untested.

## Owner playtest and collision follow-up

The owner liked both menus and reported an intermittent snag while running along a drone. Jumping onto it worked from some sides and consistently failed from others.

The issue reproduced with a Survival client on a loopback dedicated server. A block-centered drone allowed jumping and sliding from all four sides. Moving it by 0.12362 blocks east and 0.23430 south left the server center at X 8.62362, Z 8.73430. Minecraft's relative movement packets placed it at X 8.62353515625, Z 8.734375 on the client. At the north and east faces that error exceeded the server's player movement tolerance. The server rejected jumps and allowed only 0.014 blocks of sideways travel, compared with 1.69 on the opposite faces.

The drone now requests a full-precision position update when movement stops. It keeps its one-block collision box, normal movement cadence, player movement checks and knockback. The `drone_player_contact` GameTest reproduces the discrepancy through Minecraft's entity tracker and decoder, checks each face and verifies that the stationary drone returns to its normal packet cadence.

The first correction restored movement but revealed a second effect. A barely intersecting player could still move the drone about 0.094 blocks. Both directions of the living-entity push check now ignore player contact within Minecraft's shape tolerance. Deeper overlaps and attack knockback still use vanilla behavior.

For the live regression, temporary helpers in an ignored test run drove a Survival client against the center of each face. The client sprinted forward, then either jumped or held forward and right. The final run passed all 16 approaches (two drone positions, four faces and two movement patterns). After displacement, every face gave the same jump height and 1.69 blocks of sideways travel. The drone stayed in place. This check covers settled drones on a flat floor. Contact during ongoing flight and high network latency remain untested.
