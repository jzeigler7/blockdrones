# BLOCK-000 — Technology selection and bootstrap

The owner approved Part A and authorized Part B on 2026-12-18. See the [development guide](../technical/DEVELOPMENT.md) for the selected versions, rationale, commands and verification results. Gameplay requires a separate ticket.

## Part A: research only
Inspect the existing workspace and read AGENTS.md and the current documentation. Compare stable Minecraft versions and Forge, NeoForge and Fabric using current official sources; account for Java compatibility, Gradle and mappings, custom entities, server-side AI/navigation, rendering, inventories/menus, networking, persistence, automated game tests and long-term maintainability. Assess legacy compatibility only conceptually; do not read the original repository. Recommend one stack, alternatives and tradeoffs, exact proposed versions or how they will be resolved, prerequisites, and a bootstrap plan. Link authoritative sources and identify uncertainty. Stop for owner approval; no repository modifications yet.

## Part B: after stack approval
Use the official supported template/toolchain. Preserve the documentation and existing Git history; avoid nested repositories and unnecessary dependencies. Configure mod metadata, package, Gradle wrapper, resources, development client/server and tests. Ensure .gitignore excludes build outputs, runtime worlds and inappropriate IDE/generated files. Build, test, attempt a mod-load smoke check insofar as available, resolve routine issues and document exact commands and versions. Do not claim in-game validation unless actually performed. Record the selected stack and decisions. Do not push remotely or install system-wide tools without approval.

## Exit criteria
A reproducible build and documented client/server development commands, a clean reviewable diff, verification results with explicit limitations, and a recommended next focused ticket for Personal Guardian. No gameplay implementation yet.
