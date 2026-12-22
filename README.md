# Immersive Jewelry

A hands-on jewelry crafting mod for **Minecraft 1.21.1 (NeoForge)** (`mod_id: immersive_jewelry`, version `1.4.1`, by **Otectus**). Appraise rough stones, facet gems on a spinning **Lapidary Wheel**, forge or craft metal jewelry blanks, and set, finish, and care for custom rings, amulets, bracelets, and circlets at the **Jeweler's Bench**.

## Key Features

- **In-world workstation craft:** Cut gems on the Lapidary Wheel (rough shaping, lap polishing, water mist cooling, wheel speed, and pressure control) and assemble jewelry on the Jeweler's Bench (staging drawer, supply jars, searchable folio, stone setting, and surface finishing).
- **Rich material & quality system:** 9 built-in gems (plus automatic tag detection), 4 cuts, 17 defined metals (plus Immersive Smithing blank integration or fallback crafting blanks), 3 finishes, quality grades, workmanship & power formulas, and progressive wear/repair.
- **4 equipment forms & 10 designs:** Rings, amulets, bracelets, and circlets across 10 traits and 32 built-in effect types, playable with **Curios** slots or standalone built-in slots.
- **Progression & discovery:** Structure chest treasure gems and unlockable design sketches, a **Jeweler** villager profession, in-game *Jeweler's Handbook* (Patchouli), and 12 advancements.
- **Accessibility & customization:** Client-side camera/motion/assist controls (`noZoom`, `reducedMotion`, `toggleToolUse`, `colorblindSafeColors`, etc.), comprehensive TOML configs, full datapack support, and Java API / IMC hooks.

## Requirements

- **Required (client & server):** Minecraft `1.21.1`, NeoForge `21.1.150` or newer in the `21.1` series, Java `21`, **Patchouli**, and **GeckoLib**.
- **Optional (both sides):** **Curios API**, **Immersive Smithing**, **JEI**.
- **Optional (client):** **Ponder** + **Flywheel**, **playerAnimator**, **Jade**.

## Documentation

The shared guides list Forge versions and paths. Use the requirements above for this branch.

Browse the full documentation index in **[docs/README.md](docs/README.md)** or start directly with **[docs/GETTING_STARTED.md](docs/GETTING_STARTED.md)**:

- **Players:**
  - [Getting Started](docs/GETTING_STARTED.md) — requirements, keybinds, workflow overview, and your first ten minutes
  - [Workstations](docs/WORKSTATIONS.md) — recipes, tools, Lapidary Wheel cutting, Jeweler's Bench setting/finishing, and comfort options
  - [Gems, Cuts & Quality](docs/GEMS_CUTS_AND_QUALITY.md) — gems, appraisal, cuts, blanks, metals, finishes, quality bands, and wear
  - [Jewelry & Effects](docs/JEWELRY_AND_EFFECTS.md) — forms, designs, slots, all 10 traits, enchanting, care/rework, loot, villagers, and advancements
  - [FAQ & Troubleshooting](docs/FAQ.md) — common gameplay questions, controls, multiplayer leases, upgrades, and bug reporting
- **Server owners & pack makers:**
  - [Commands](docs/COMMANDS.md) — `/immersivejewelry` (11 subcommands) and client `/jewelryfocus`
  - [Configuration](docs/CONFIGURATION.md) — `common`, `serverconfig`, and `client` TOML options + `defaultconfigs/`
  - [Compatibility](docs/COMPATIBILITY.md) — dependencies, Immersive Smithing, Curios, JEI, Jade, protocol `7`, and Jewelcraft Reforged migration
  - [Pack Authors](docs/PACK_AUTHORS.md) — datapack schemas, 32 effect types, strict work profiles, tags, `1.4.1` resource-pack sheets, and API hooks

## Development & License

- Build and run automated checks: `./gradlew check`
- Licensed under **GPL-3.0** (see [LICENSE](LICENSE)).
