# BLOCK-006 — Complete drone and armor visual implementation

**Owner selected next (2026-12-21).** Complete the already approved aesthetic design for the universal drone chassis, equipped armor shells, and dedicated armor inventory sprites before proceeding to the combat laser. This is the next scoped Personal Guardian implementation ticket, not permission to start unrelated future mechanics.

## Prerequisite: verify existing armor baseline

The seven functional drone armor items and their equipment mechanics are the [BLOCK-005](BLOCK-005.md) baseline. Previously missing armor source, tests, item definitions and documentation were published in `02e48ad` and merged into `master` in `2981f10`; their presence was verified on 2026-12-21. BLOCK-005 documents a successful prior build and all 27 dedicated GameTests passing, but rerun applicable verification in the actual workspace. The items still use placeholder vanilla chestplate icons; replacing these and implementing the finished equipped shell rendering are explicit deliverables, not optional polish. Inspect Git status and actual local files first; preserve uncommitted work. Follow repository approval rules for publishing; do not touch the legacy repository.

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
