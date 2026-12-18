# BLOCK-002 — Powered hover and short test flights

Owner approved on 2026-12-18. This slice of [Personal Guardian](PERSONAL_GUARDIAN.md) tests [drone power](../design/DRONE_ENTITY.md#power) on the existing chassis.

## Original playtest

[BLOCK-003](BLOCK-003.md) replaced the commands below with Creative placement and two menus. The owner reviewed this workflow before trying it personally and found the repeated targeting and chat commands too cumbersome for testing or gameplay. Keep individual movement steps in automated tests.

1. Spawn a drone as in [BLOCK-001](BLOCK-001.md). Aim at it within interaction range. Try powering it on empty. It should stay off.
2. Hold two coal in the main hand and run `/blockdrones fuel`. Transfer only what fits in the drone's 18 saved slots, even in Creative. Loading fuel leaves the power switch alone.
3. Run `/blockdrones power on`, then `/blockdrones fly up`. The drone should rise one block and hover. Use `/blockdrones status` twice to check that the remaining burn time falls while hovering.
4. Try `/blockdrones fly east` and `/blockdrones fly east fast` in open space and against a wall. Each request moves at most one block along a world axis. Stop on contact and retain normal collision and knockback.
5. Run `/blockdrones power off`. The drone should fall immediately and keep its unused burn time. Turn it back on to use the balance. Test exhaustion over a drop with a small fuel item. Refueling a grounded drone should require a separate power-on command to resume.

Use `/blockdrones unload` with an empty main hand to retrieve one stack at a time, starting at the last occupied slot. Try a lava bucket and retrieve the empty bucket after ignition. Already converted burn time stays with the drone.

All commands require the same permission as vanilla summon. The new controls require a living, non-spectating owner. Aim at the drone within entity interaction range (capped at six blocks). The server stops the selection ray at blocks and checks the first pickable entity. Command feedback goes to the caller.

## Test defaults

- Minecraft 26.3 resolves the cooking fuel component in a container context. A temporary furnace supplies that context without placing a block. The drone consumes one item on power-up or when the previous balance runs out. Ignition checks up to 18 slots in order and skips stacks whose remainder cannot fit.
- Hover and normal flight use one furnace tick per powered movement tick. Fast flight uses two. A single remaining tick buys a normal step. Normal and fast speeds are 4.3 and 7 blocks per second at 20 TPS. A coal gives 1,600 ticks, or 80 seconds of hover. Shutdown uses zero.
- Choose `up`, `down`, `north`, `south`, `east` or `west`, optionally followed by `fast`. The server moves the cube through vanilla collision checks, with no stepping over obstacles. A blocked move ends, and another move must wait until the first finishes. Knockback is independent of thrust. Water remains lethal.
- Inventory, burn ticks and power persist. Reload cancels an unfinished flight command. Old saves and structure copies without an original UUID start empty and off. Powered drones consume fuel while ticking even without a nearby owner. No chunk tickets are added. Ordinary death drops the stored items through the equipment drop hook for this test. Final death and explosion rules remain open.

## Acceptance checks

- Reject unauthorized, obstructed, distant and invalid transfers without changing either inventory. Exercise partial transfers, full storage, automatic fuel rollover and remainders.
- Verify paid hover, both speeds, collisions, shutdown, exhaustion, fall damage, water death and save/load on the dedicated GameTest server. Keep the BLOCK-001 regressions passing.
- Check the client playtest above, adjacent placement and two-player access isolation. Record which checks were run.

Navigation, following, directives, equipment, GUI, visual changes, automatic landing and death explosions remain separate decisions.

## Verification on 2026-12-18

- On JDK 25, `.\gradlew.bat clean build runGameTestServer prepareClientRun --offline --no-build-cache --console=plain` passed the JUnit metadata check and all 13 required GameTests. The seven new tests cover command access and transfers, fuel accounting, saved power and death drops, short flights, exhaustion, takeoff and powered water death. The JAR excludes test classes and the temporary client observer.
- Ran `runServer` and `runClient` with temporary Gradle init scripts under the ignored `runs/block002-smoke` directory. The first launch used the default development server directory and was stopped before testing. The isolated server used loopback and a whitelist with offline test UUIDs. The server ran commands as the connected players. A temporary client observer logged positions for both IDs. The client saw adjacent placement, a one-block rise, fast eastward flight, normal westward flight and a fall back beside the second cube. Shutdown and restart of power preserved 1,310 burn ticks.
- Saved BD-1 hovering at Y=101 with one spare coal. Restarted the dedicated server and loaded the test chunk with simulation frozen. BD-1 still had 1,300 ticks, power on and one coal. After 20 simulated ticks, it had 1,280 ticks, the same coal and unchanged position.
- With two clients connected, the guest could neither transfer coal nor control BD-1. The owner could retrieve and reload the spare coal from the same position. Confirmed no remaining forced chunks. Both clients and the server exited normally.

The live checks used developer commands issued by the server. Manual review of chat interaction, motion smoothness and fuel balance is still useful. No population benchmark or separate packaged installation was run.
