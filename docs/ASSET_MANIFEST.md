# Visual assets in 1.4.1

Both projects load `src/main/resources/assets/immersive_jewelry/`. Forge lives at the repository root. NeoForge lives in `neoforge-1.21.1/`. The shared source of truth for the station geometry, palette and masks lives at the repository root.

| Editable source | Exports | Comparison command |
|---|---|---|
| `tools/generate_rigs.py`, `art/station_display.json` | 42 files per loader including station bases (stationary brass loupe mounting collars only; zero static parked loupe duplicate in world bases), parked parts (`*_parts.json`), held pliers, 64×64 material tiles, three geometry files, three clip files and four 128×128 rig sheets | `python3 tools/generate_rigs.py --check` from root |
| `art/jewelry_pixels.py`, `art/workpiece_pixels.py`, `art/jewelry_art.py`, `art/workshop_pixels.py`, `art/professions_and_effects.json` | 265 item and slot textures (jewelry, stones, blanks, tools, sketches and slot guides), separate 16×16 solid workpiece indices in `client/workstation/render/ItemPixels.java`, both 64×64 profession overlays and 16 particle frames | `python3 tools/generate_textures.py --check` |
| `tools/generate_worn.py` | `textures/entity/jewelry/worn.png`, a white 32×32 material mask | `python3 tools/generate_worn.py --check` |
| Loader-specific `tools/generate_resources.py` | Both `models/block/*_full.json` assemblies, blockstates, item model layers, predicates and existing data exports | `python3 tools/generate_resources.py --check` |
| `tools/generate_poses.py` and `art/jewelry_poses.py` | 19 standard and 19 reduced body animation clips | `python3 tools/generate_poses.py --check` |
| `tools/generate_book.py`, `tools/generate_ponder.py` | Handbook root, 60 book resources and three demonstration structures | Run each generator with `--check` |

Use `--write` only for the output family being edited. Export the rigs before composing the station models. Run the loader-local generators in each project. The shared validator compares decoded textures across loaders and rejects stale output. Source art and review captures stay outside the resource sets.

The native scenes in `workstations/` (including the overhead `"loupe"` glance shots and bench task-lamp light level), the clean parchment handbook (`textures/gui/handbook_book.png`) and workshop HUD atlas (`textures/gui/workshop_hud.png` — walnut panel, parchment & green-baize-felt slots, felt showcase well, walnut/brass HUD pill, ring & felt-drawer icons, brass arrow, and six 9-slice control states including green-felt primary action), and the common swatch, contact shadow and water animation in `textures/block/` remain directly maintained and palette-enforced via `tools/lint_art.py`. Keep `textures/gui/stone.png` and `textures/gui/slot.png` retired. The two station items reference `*_full.json` (which includes `*_parts.json` so held/inventory icons show the parked loupe). Blockstates reference only the stationary bases while `FoldingLoupe` renders the articulated swing-arm loupe live in the world and focus scenes.

See [pack migration](PACK_AUTHORS.md) and [validation](WORKSTATION_VALIDATION.md).
