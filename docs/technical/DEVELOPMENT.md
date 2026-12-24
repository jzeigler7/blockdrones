# Blockdrones development

The owner approved this single-loader baseline on 2026-12-18 for BLOCK-000. Keep gameplay work on separate tickets. The first playable milestone is [Personal Guardian](../planning/PERSONAL_GUARDIAN.md). See [BLOCK-003](../planning/BLOCK-003.md) for Creative placement and the two menus, and [BLOCK-002](../planning/BLOCK-002.md) for powered flight, fuel and multiplayer verification.

## Pinned baseline

| Component | Selection |
| --- | --- |
| Minecraft Java Edition | 26.3, native Mojang names |
| NeoForge | 26.3.0.119 on client and server |
| Java | 64-bit JDK 25, verified locally with Microsoft OpenJDK 25.0.5.1+2 |
| Build | Gradle 9.2.1 wrapper, ModDevGradle 2.0.150, Foojay resolver 1.0.0 |
| Tests | JUnit Jupiter via JUnit BOM 6.1.3, Minecraft GameTest |
| Identity | `blockdrones`, package `com.blockdrones`, development version `0.1.0-dev` |

Derived from the [official NeoForge 26.3 ModDevGradle MDK](https://github.com/NeoForgeMDKs/MDK-26.3-ModDevGradle/tree/63c5593f7e2b26d2b689ae5b310ffe7395e7e8e6). The wrapper JAR matches [Gradle's 9.2.1 checksum](https://services.gradle.org/distributions/gradle-9.2.1-wrapper.jar.sha256), and the wrapper verifies the distribution SHA-256. The template license is in `TEMPLATE_LICENSE.txt`. Mod metadata retains the template default of All Rights Reserved pending a release licensing decision.

The approved version pairs a stable NeoForge release with the [unobfuscated Minecraft generation](https://www.minecraft.net/en-us/article/minecraft-java-edition-26-1). The newer 26.4 line was still in NeoForge beta at selection. NeoForge provides inventory transfers, network events, chunk tickets and dedicated GameTest runs. Establish performance limits through measurement. Revisit upgrades deliberately and check the exact resolved sources before using an API. There are no additional runtime libraries.

## Setup

Use a [64-bit JDK 25](https://learn.microsoft.com/en-us/java/openjdk/download). No global Gradle installation is needed. The first build requires internet access for the wrapper, plugins, dependencies and Minecraft artifacts. Initial source preparation may take several minutes.

From the repository root in PowerShell, select the user-local JDK for this shell. Adjust the path on another machine.

```powershell
$env:JAVA_HOME = "$HOME\.jdks\ms-25.0.5.1"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat --version
.\gradlew.bat tasks --all
```

In IntelliJ IDEA, open the repository root and link `build.gradle` if prompted. Use the wrapper, select JDK 25 for the project SDK and Gradle JVM, then reload Gradle. The Java toolchain in `build.gradle` targets 25. Local IDE settings stay outside the build configuration.

Use the green Run arrow beside **Client**. Its classpath should be `Blockdrones.main`, which inherits the project SDK. The generated launch configuration runs `prepareClientRun` and `gameTestClasses` before starting Minecraft so a clean build cannot leave it missing the launch arguments. If only the generic `Blockdrones` module appears, reload the linked Gradle project to regenerate the Java modules and run configurations.

## Commands

| PowerShell command | Purpose |
| --- | --- |
| `.\gradlew.bat clean build` | Compile the mod and GameTests, generate metadata, run JUnit and assemble the JAR in `build/libs/`. |
| `.\gradlew.bat test` | Run only the JVM tests. See `build/reports/tests/test/index.html`. |
| `.\gradlew.bat runGameTestServer` | Run `blockdrones:*` on a dedicated test server and exit. Inspect `runs/gameTestServer/results.xml`. |
| `.\gradlew.bat runServer` | Start the headless development server. Wait for `Done` before typing `stop` in the server console. Sending commands during startup can fail before the level exists. |
| `.\gradlew.bat runClient` | Start the development client. Exit normally from the main menu. |

Each run uses its own ignored directory under `runs/` (`client`, `server`, `gameTestServer`). Keep development worlds disposable. The development server runs in offline mode. Gradle's `prepareServerRun` creates `runs/server/server.properties` with `server-ip=127.0.0.1` when missing. Existing settings are preserved. Check this address before reusing an existing server directory. If Minecraft asks for EULA acceptance, the owner must review it before continuing.

The separate `src/gameTest` source set registers the mod-load check and drone tests in development runs. The normal JAR excludes the GameTests and JVM tests. A successful `build` alone does not execute the GameTest server.

### Two local clients

The [Drone Duo Lab](../planning/BLOCK-009.md#drone-duo-lab) exercises two Survival clients and a dedicated server on loopback. Use Java 25 with the Gradle cache populated. Close other development runs first. The launcher uses ModDev's resolved run arguments and creates independent directories for the server and both clients. The host remains allowlisted for the two offline test profiles.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\tools\duo\Test-Duo.ps1
```

The default replay checks adjacent walls, armor, planting, simultaneous fire, shells, dismissal, farming, mining and logging. Add `-Swap` for reversed profiles, closer fields and opposite corners of the shared edge. Use `-Tactics` for allied hostile targeting, RING, CLU, CAN, movement and turret deployment. Add `-Play` to control the two clients yourself. Each launch resets by creating a new world in a fresh `runs\duo-<id>\host` directory. The automated run requires `DUO PASS` in the host's `stdout.log`. The launcher restores the standard client and server configurations when it exits.

### GameTest isolation

Run the [arena audit](../planning/BLOCK-009.md#gametest-arena-audit) from the repository root with Java 25 after populating the Gradle cache.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\tools\action-lab\Test-Arenas.ps1
```

Each run resets `runs\gameTestServer\gametestserver` and starts at a new random origin. The script requires three successful trials for each test instance in `runs\gameTestServer\repeat.xml` and restores the regular run configuration. Run it separately from other Gradle or IDE runs. For one focused workload use `.\gradlew.bat --offline --console=plain -I tools/action-lab/repeat.gradle -Pfocus=turret_tunnel -Preps=48 runGameTestServer`.

- Minecraft waits for the chunks intersecting each test structure. Choose a footprint covering work sites, targets, flight paths and ray margins even for elevated courses. Center fixtures on the structure and check space with `TestArena.requireSpace`. Two structures can occupy the same chunk. Snapping to a chunk center can place two courses on top of one another.
- Remove elevated actors, terrain and incidental drops after assertions. Stop tracks dropping rails by removing rails first. Keep gameplay checks for missing or excess drops before any cleanup.
- Ordinary trials run together. The blast cluster and reload deadlines measure the same server-wide queue. Separate named environments give each its own batch, including each generated trial. Raw vanilla `--repeatCount` shares a batch across copies of a timed workload and can saturate that queue.

## BLOCK-000 verification on 2026-12-18

Windows 11 x64, Microsoft OpenJDK 25.0.5.1+2. Commands were run from the project root with the wrapper above.

| Command | Observed result |
| --- | --- |
| `.\gradlew.bat tasks --all compileJava` | Found the three launch tasks and compiled the entry point. |
| `.\gradlew.bat clean build runGameTestServer --no-build-cache --console=plain` | Build passed. One JUnit test and the required `blockdrones:mod_loaded` GameTest passed. |
| `.\gradlew.bat test --rerun-tasks --offline --console=plain` | JUnit passed again with dependencies already cached. |
| `.\gradlew.bat prepareServerRun` then `.\gradlew.bat runServer` | Confirmed loopback configuration, mod initialization, readiness on 127.0.0.1:25565, world save and clean shutdown after `stop`. |
| `.\gradlew.bat runClient` | The development client initialized Blockdrones and loaded graphics and audio. It used OpenGL after Vulkan capability warnings and exited normally on window close. |

Two clean builds produced the same SHA-256 for `build/libs/blockdrones-0.1.0-dev.jar`. The JAR contained the mod class and descriptor, with no sample gameplay or test classes. Smoke checks used Gradle development runs. Installing the packaged JAR in a separate distribution, joining a server, and multiplayer gameplay were outside these checks.

During setup, one offline server launch briefly bound to all interfaces because the launch task initially wrote settings to the project root. No player connections appeared in the log. The dedicated preparation task now writes directly to the server run directory. The corrected settings and normal shutdown were verified on a fresh configuration.
