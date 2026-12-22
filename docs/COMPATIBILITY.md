# Compatibility

Immersive Jewelry is built for **Minecraft `1.20.1`**, **Minecraft Forge `47.4.23+`** (`[47,)`), and **Java 17**. This page documents required and optional dependencies, mod integrations, multiplayer sync, and world migration from Jewelcraft Reforged.

---

## Dependencies & Integrations

| Mod | Side | Status | Version range | What it provides |
|---|---|---|---|---|
| **Patchouli** | Both | **Required** | `1.20.1-85-FORGE` (`[1.20.1-85-FORGE,1.20.1-86)`) | Powers the in-game *Jeweler's Handbook* guide book. |
| **GeckoLib** | Both | **Required** | `4.8.4` (`[4.8.4,4.9)`) | Powers animated workstation block/item/entity models (bundles `mclib` 20). |
| **Curios API** | Both | Optional | `5.14.1+1.20.1` (`[5.4,)`) | Registers `ring` (`x2`), `necklace` (`x1`), `bracelet` (`x1`), and `head` (`x1`) accessory slots. Falls back cleanly to built-in slots if omitted. |
| **Immersive Smithing** | Both | Optional | `1.0.0` (`[1.0,)`) | Lets players forge metal jewelry blanks at the Smith's Forge, carrying actual smithing quality into the final piece. |
| **JEI (Just Enough Items)** | Both | Optional | `15.20.0.135` (`[15.0,)`) | Adds all 4 recipe categories (**Gem Cutting**, **Jewelry Design**, **Finishing**, **Reworking**), jewelry/gem subtype interpretation, and workstation lookups. |
| **Ponder** + **Flywheel** | Client | Optional | Ponder `1.0.91` (`[1.0.91,1.1)`), Flywheel `1.0.5` (`[1.0.5,2.0)`) | Interactive 3D animated Pondering tutorials for workstations and workflow stages. |
| **playerAnimator** | Client | Optional | `1.0.2-rc1+1.20` (`[1.0.2-rc1,1.0.3)`) | Third-person crafting body animations while players operate the Lapidary Wheel or Jeweler's Bench. |
| **Jade** | Client | Optional | `11.13` | Block tooltip details on placed Lapidary Wheels and Jeweler's Benches (`JewelryJadePlugin`). |

> [!NOTE]
> Since version **1.3.2**, Immersive Jewelry no longer uses or depends on **Diegesis**. Both stations run directly on Immersive Jewelry's built-in workstation scene engine (`immersive_jewelry:lapidary_wheel` and `immersive_jewelry:jewelers_bench`).

---

## Immersive Smithing Integration

Under `[immersiveSmithing]` in `config/immersive_jewelry-common.toml`:
- `enableImmersiveSmithingIntegration` (`true`) enables blank smithing integration whenever Immersive Smithing is installed.
- Blanks smithed at the Smith's Forge retain their real forging quality instead of the flat fallback baseline (`fallbackSmithingQuality`, default `0.45`).
- Metals listed in `metalBlacklist` (default `["forge:lead", "forge:uranium"]`) are skipped when generating blank smithing recipes.
- Set `requireImmersiveSmithing = true` to gate jewelry blanks strictly behind the Smith's Forge.

### Known Immersive Smithing `1.0.0` recipe-sync quirk
Immersive Jewelry registers smithing recipes via both:
1. Datapack recipes under `recipes/smithing/<form>/<namespace>/<metal>.json` for all 17 built-in defined metals.
2. Programmatic `ISmithingRecipeProvider` recipes (`SmithingBlankRecipes`) for any additional Immersive Smithing metal families.

In **Immersive Smithing `1.0.0`**, forging works at the Smith's Forge for **every** metal family, but `SmithingData.rebuild` omits programmatic `ISmithingRecipeProvider` entries from `RecipeManager`. As a result, **JEI only shows the 17 datapack-defined blank smithing recipes** unless extra metals also ship JSON recipes. (In dev environments with Jade installed, Immersive Smithing `1.0.0` also omits `config.jade.plugin_immersive_smithing.*` localization keys, which does not affect normal gameplay.)

---

## Curios Integration

When `equipmentSystem = AUTO` (default) and Curios is present, or `equipmentSystem = CURIOS`:
- **Registered slot types** (`data/immersive_jewelry/curios/slots/` and `entities/player.json`):
  - `ring`: size `2` (`operation: "SET"`, `replace: false`)
  - `necklace`: size `1`
  - `bracelet`: size `1`
  - `head`: size `1`
- **Additional slot compatibility:** Amulets (`necklace` items) are also permitted inside Curios's `charm` slot and generic `curio` slots.
- **Piglin neutrality:** Worn Curios pieces carrying a `piglin_neutral` metal bonus (such as Gold or Rose Gold) notify Piglins via Curios `makesPiglinsNeutral`.
- **Cosmetic slots ignored:** Any jewelry placed in a Curios **cosmetic** (`cosmetic()`) sub-slot never grants active stats or trait effects.

Setting `equipmentSystem = BUILTIN` disables Curios slot reading for Immersive Jewelry and switches solely to the built-in slot storage (controlled by `maxRingSlots`, `maxAmuletSlots`, `maxBraceletSlots`, and `maxCircletSlots` in `immersive_jewelry-server.toml`).

---

## Mod & Modpack Extensibility (API & IMC)

Immersive Jewelry provides `com.otectus.immersivejewelry.api.ImmersiveJewelryAPI`, Forge events, and `InterModComms` extension hooks so companion mods can contribute custom equipment slots, trait effects, active-wear gates, crafting gates, and assist logic without mixin conflicts. See [Pack Authors](PACK_AUTHORS.md) for the list of IMC keys and events.

Immersive Jewelry ships **zero Mixins** of its own; its only Forge access transformers adjust `Camera#setPosition` and `Camera#detached` for smooth optional first-person workstation camera framing.

---

## Multiplayer, Protocol & Station Sync

- **Network channel & version:** `immersive_jewelry:main`, protocol version **`7`** (`ModNetwork.VERSION = "7"`, 12 packets). Client and server must use the exact same protocol version.
- **Server-authoritative stations:** `WorkSessionManager` enforces a single-player lease per placed wheel or bench. A twice-per-second distance check closes leases cleanly if the player leaves `maxStationDistance` (`6.0` blocks default), returning any cursor-held item to the player's inventory.
- **Datapack sync:** `gems`, `gem_cuts`, `finishes`, `jewelry_forms`, `metals`, `traits`, and `work_profiles` are loaded on the server and synchronized to connected clients on login and `/reload` via `SyncDefinitionsPacket`.
- **Server config sync:** Values in `<world>/serverconfig/immersive_jewelry-server.toml` sync automatically from server to client on join.

---

## Migrating from Jewelcraft Reforged (`jewelcraft`)

With `[migration] enableLegacyConversion = true` (enabled by default in `config/immersive_jewelry-common.toml`), Immersive Jewelry automatically migrates existing `jewelcraft` worlds and inventories:
- **Item & block remapping:**
  - `jewelcraft:material_ring` → `immersive_jewelry:ring`
  - `jewelcraft:material_amulet` → `immersive_jewelry:amulet`
  - `jewelcraft:material_bracelet` → `immersive_jewelry:bracelet`
  - `jewelcraft:material_circlet` → `immersive_jewelry:circlet`
  - `jewelcraft:jeweler_bench` (item, block, and POI) → `immersive_jewelry:jewelers_bench`
  - `jewelcraft:jeweler` (villager profession) → `immersive_jewelry:jeweler`
  - `jewelcraft:jewelry_box` → `minecraft:chest`
- **NBT conversion:** Items carrying legacy `JewelcraftMaterials` NBT are converted once on load into Immersive Jewelry data (`0.65` quality, `round` cut, `polished` finish, `legacyConverted = true`), while retaining the original `Legacy` compound so embedded effects remain consistent.

Always create a full world backup before loading an old save with new mods.
