# Pack Authors

Reference for datapack customization, resource pack sheets, workstation scene assets, and Java API hooks in **Immersive Jewelry `1.4.1`** (`mod_id: immersive_jewelry`, Minecraft `1.20.1`).

> [!IMPORTANT]
> Datapack and resource-pack **`pack_format` for Minecraft `1.20.1` is `15`**. Server-side data definitions reload with `/reload` (or `/immersivejewelry reloaddebug`) and automatically sync to connected clients via `SyncDefinitionsPacket`.

---


The 1.4.1 model silhouettes and mounted stones are compiled from the bundled 16×16 templates. Resource packs can replace inventory layers and station textures. A replacement PNG alone does not rebuild a 3D silhouette. Existing datapack metal colors, gem profiles, finishes and tint overrides still apply at runtime.

## Datapack Folder Layout

All server-side registries inside `data/<namespace>/immersive_jewelry/` support Forge's optional top-level `"conditions": [ ... ]` array so entries can gate cleanly on loaded mods (`forge:mod_loaded`, etc.) or mod config conditions.

| Folder | Registry purpose |
|---|---|
| `data/<ns>/immersive_jewelry/gems/<id>.json` | Gem source items, hardness, brittleness, default trait, appraisal distributions, and allowed/favored cuts |
| `data/<ns>/immersive_jewelry/gem_cuts/<id>.json` | Cut geometry/profiles, facet counts, difficulty, quality/size/stability modifiers |
| `data/<ns>/immersive_jewelry/finishes/<id>.json` | Metal/bench finishes, multipliers per effect category, polish material costs |
| `data/<ns>/immersive_jewelry/jewelry_forms/<id>.json` | Form definitions (`ring`, `amulet`, `bracelet`, `circlet`), slot mapping, metal units, base integrity/enchantability |
| `data/<ns>/immersive_jewelry/metals/<id>.json` | Metal bonuses, potency, integrity, enchantability, responsiveness, repair item, piglin neutrality |
| `data/<ns>/immersive_jewelry/traits/<id>.json` | Named trait definitions mapping form IDs (or `default`) to effect expressions |
| `data/<ns>/immersive_jewelry/work_profiles/<id>.json` | Strict-parsed workstation timing, tolerance, force window, and sweep parameters |
| `data/<ns>/recipes/<path>.json` | Standard Minecraft recipe JSONs including `immersive_jewelry:jewelry_design` designs |
| `data/<ns>/loot_modifiers/<path>.json` | Global loot modifiers including `immersive_jewelry:treasure_gems` |
| `data/<ns>/tags/...` | Item, block, Curios, and POI tags |

---

## Complete Inline JSON Schemas

### 1. Gems (`data/<ns>/immersive_jewelry/gems/<id>.json`)

```json
{
  "ingredient": { "tag": "forge:gems/emerald" },
  "hardness": 7.5,
  "brittleness": 0.35,
  "default_trait": "immersive_jewelry:resonance",
  "base_color": "#2BB668",
  "sparkle_color": "#A7FFD0",
  "cutting": {
    "difficulty": 1.0,
    "size_retention": 0.90
  },
  "supported_cuts": [
    "immersive_jewelry:round",
    "immersive_jewelry:brilliant",
    "immersive_jewelry:emerald",
    "immersive_jewelry:cabochon"
  ],
  "favored_cuts": [
    "immersive_jewelry:emerald"
  ],
  "opaque": false,
  "rarity": "uncommon",
  "appraisal": {
    "size_min": 0.85,
    "size_max": 1.15,
    "quality_mean": 0.62,
    "quality_spread": 0.14,
    "inclusions_mean": 0.18,
    "inclusions_spread": 0.08
  },
  "name": "gem.immersive_jewelry.emerald",
  "auto": false
}
```

- `hardness`: `1`–`10` (default `7`)
- `brittleness`: `0.0`–`1.0` (default `0.4`)
- `cutting.difficulty`: `0.05`–`3.0`
- `cutting.size_retention`: `0.1`–`1.0`
- `rarity`: `common`, `uncommon`, `rare`, or `epic`

*(When `autoDetectGemTags = true` in `common` config, untagged-override Forge gems are generated automatically unless matched by `autoDetectExclusions`.)*

### 2. Gem Cuts (`data/<ns>/immersive_jewelry/gem_cuts/<id>.json`)

```json
{
  "name": "cut.immersive_jewelry.emerald",
  "adjective": "cut.immersive_jewelry.emerald.adj",
  "description": "cut.immersive_jewelry.emerald.desc",
  "difficulty": 1.15,
  "facets": 8,
  "pattern": "step",
  "quality_modifier": 1.10,
  "size_retention": 0.88,
  "stability": 1.05,
  "visual_profile": "emerald",
  "sort_order": 30,
  "work_profile": "immersive_jewelry:cut_emerald"
}
```

- `difficulty`: `0.05`–`3.0`
- `facets`: `2`–`16` (default `6`)
- `pattern`: `"radial"`, `"step"`, or `"dome"`
- `quality_modifier`: `0.1`–`3.0`
- `size_retention`: `0.1`–`1.0`
- `stability`: `0.1`–`3.0`
- `visual_profile`: `"round"`, `"brilliant"`, `"emerald"`, or `"cabochon"`

### 3. Finishes (`data/<ns>/immersive_jewelry/finishes/<id>.json`)

```json
{
  "name": "finish.immersive_jewelry.burnished",
  "description": "finish.immersive_jewelry.burnished.desc",
  "gem_potency_multiplier": 1.0,
  "integrity_multiplier": 1.15,
  "enchantability_multiplier": 1.0,
  "stability_multiplier": 1.10,
  "category_multipliers": {
    "offense": 1.0,
    "defense": 1.10,
    "magic": 1.0,
    "mobility": 1.0,
    "utility": 1.0
  },
  "visual_profile": "burnished",
  "highlight_color": "#FFF2CC",
  "recess_color": "#5C4724",
  "highlight_mix": 0.30,
  "shade": 0.25,
  "cost": {
    "ingredient": { "tag": "immersive_jewelry:polishing_dusts" },
    "count": 1
  },
  "sort_order": 20,
  "work_profile": "immersive_jewelry:finish_burnished"
}
```

- Multipliers: `gem_potency_multiplier` (`0`–`5`), `integrity_multiplier` (`0.05`–`5`), `enchantability_multiplier` (`0`–`5`), `stability_multiplier` (`0.1`–`5`).
- `visual_profile`: `"polished"`, `"burnished"`, or `"antique"`.

### 4. Jewelry Forms (`data/<ns>/immersive_jewelry/jewelry_forms/<id>.json`)

```json
{
  "slot": "ring",
  "blank": "immersive_jewelry:ring_blank",
  "max_gems": 3,
  "base_integrity": 0.9,
  "enchantability": 12,
  "metal_units": 4,
  "anvil_pattern": "immersive_jewelry:ring_blank",
  "sort_order": 0
}
```

- `max_gems`: `1`–`8`
- `base_integrity`: `0.05`–`5.0`
- `enchantability`: `0`–`100`
- `metal_units`: `1`–`81`

### 5. Metals (`data/<ns>/immersive_jewelry/metals/<id>.json`)

Metal IDs align with Immersive Smithing metal family IDs — for example `data/forge/immersive_jewelry/metals/silver.json` yields `forge:silver`.

```json
{
  "name": "metal.forge.silver",
  "color": "#DCE6F2",
  "potency": 1.08,
  "integrity": 0.90,
  "enchantability": 1.25,
  "responsiveness": 1.15,
  "affinities": {
    "magic": 1.15
  },
  "bonus": [
    {
      "type": "immersive_jewelry:damage_reduction",
      "category": "defense",
      "name": "effect.immersive_jewelry.hallowed_ward"
    }
  ],
  "repair": { "tag": "forge:ingots/silver" },
  "piglin_neutral": false
}
```

- `potency` (`0`–`5`), `integrity` (`0.05`–`5`), `enchantability` (`0`–`5`), `responsiveness` (`0.1`–`5`), `repair` (Ingredient), `piglin_neutral` (boolean), `bonus` (array of effect expression objects).

### 6. Traits (`data/<ns>/immersive_jewelry/traits/<id>.json`)

```json
{
  "name": "trait.immersive_jewelry.custom_focus",
  "theme": "utility",
  "color": "#4AD3B8",
  "category": "utility",
  "expressions": {
    "immersive_jewelry:ring": {
      "type": "immersive_jewelry:mining_focus",
      "category": "utility"
    },
    "immersive_jewelry:amulet": [
      {
        "type": "immersive_jewelry:experience_boost",
        "category": "utility"
      }
    ]
  },
  "default": {
    "type": "immersive_jewelry:attribute",
    "category": "utility"
  }
}
```

- `category`: `offense`, `defense`, `magic`, `mobility`, or `utility`.
- `expressions`: maps jewelry form IDs (e.g. `immersive_jewelry:ring`) to a single expression object or an array of expression objects; `default` provides a fallback expression when a form is not explicitly keyed.
- Every expression object supports `"type"`, optional `"category"`, optional `"name"`, and optional `"fallback"` (plus parameters for the chosen effect type and condition).

### 7. Built-in Effect Types & Conditions

All **32 built-in effect types** (`immersive_jewelry:*`):

- **Offense & combat:** `attribute`, `momentum`, `critical_edge`, `focused_strike`, `mark_target`, `projectile_focus`, `charge_strike`, `on_hit`, `on_kill`, `siphon`
- **Defense & resilience:** `emergency_ward`, `absorption_shell`, `regeneration_pulse`, `damage_reduction`, `cleanse`, `effect_immunity`, `on_hurt`, `adaptive_ward`, `fall_cushion`
- **Stealth, senses & utility:** `conditional_effect`, `mining_focus`, `harvest_restore`, `restore_food`, `experience_boost`, `trophy_experience`, `looting_bonus`, `bonemeal_boost`, `muffle_vibrations`, `sense_hostiles`, `stealth`, `quickdraw`, `amplify_jewelry`

All **11 built-in expression conditions**:

| Condition ID | Parameters | When active |
|---|---|---|
| `always` | — | Always active while equipped and intact |
| `in_darkness` | `max_light` | Light level at wearer is at or below `max_light` |
| `submerged` | — | Wearer's eyes/body are submerged |
| `in_water` | — | Wearer is in water |
| `sprinting` | `min_ticks` | Wearer has been sprinting for at least `min_ticks` |
| `low_health` | `below` | Wearer's health ratio is below `below` |
| `sunlight` | — | Exposed to daytime sky light |
| `in_nether` | — | Wearer is in the Nether dimension |
| `underground` | — | Below ground / unexposed to sky |
| `raining` | — | Wearer is in rain |
| `sneaking` | — | Wearer is crouching / sneaking |

### 8. Work Profiles (`data/<ns>/immersive_jewelry/work_profiles/<id>.json`)

> [!CAUTION]
> The `work_profiles` parser is **strict**: any unknown field causes the entire work profile JSON to fail validation and be rejected.

```json
{
  "schema_version": 1,
  "interaction": "facet",
  "target_active_seconds": 14.0,
  "tolerance_scale": 1.0,
  "force_window": {
    "minimum": 0.25,
    "maximum": 0.72
  },
  "sweep_tolerance": 1.5
}
```

- `schema_version`: must be `1`
- `interaction`: `"facet"`, `"dome"`, `"prong"`, `"bezel"`, `"polish"`, `"burnish"`, `"patina"`, or `"repair"`
- `target_active_seconds`: `1.0`–`600.0`
- `tolerance_scale`: `0.25`–`4.0`
- `force_window` (`facet` and `dome` only): `minimum` (`0.05`–`0.90`), `maximum` (`0.10`–`0.95`), with `maximum - minimum >= 0.10`
- `sweep_tolerance` (`facet` and `dome` only): `0.2`–`8.0`

### 9. Jewelry Design Recipes (`data/<ns>/recipes/<path>.json`)

```json
{
  "type": "immersive_jewelry:jewelry_design",
  "name": "design.immersive_jewelry.solitaire_ring",
  "form": "immersive_jewelry:ring",
  "stones": 1,
  "setting": {
    "style": "prong",
    "points": 4,
    "tightness": 1.0
  },
  "protection": 0.85,
  "allowed_cuts": [
    "immersive_jewelry:round",
    "immersive_jewelry:brilliant",
    "immersive_jewelry:emerald",
    "immersive_jewelry:cabochon"
  ],
  "allowed_gems": [],
  "allowed_finishes": [
    "immersive_jewelry:polished",
    "immersive_jewelry:burnished",
    "immersive_jewelry:antique"
  ],
  "sketch": false,
  "sort_order": 10,
  "work_profile": "immersive_jewelry:set_prong"
}
```

- `stones` (also accepts `gem_slots`): `1`–`8`
- `setting.style`: `"prong"` or `"bezel"`
- `setting.points`: `2`–`12`
- `setting.tightness`: `0.25`–`4.0`
- `protection`: `0.1`–`5.0`
- `allowed_cuts`, `allowed_gems`, `allowed_finishes`: empty array `[]` permits any registered entry.
- `sketch`: when `true`, players must unlock the design if server config `requireDesignSketches = true`.

### 10. Global Loot Modifier (`data/<ns>/loot_modifiers/<path>.json`)

```json
{
  "type": "immersive_jewelry:treasure_gems",
  "conditions": [
    {
      "condition": "forge:loot_table_id",
      "loot_table_id": "minecraft:chests/simple_dungeon"
    }
  ],
  "gem_chance": 0.25,
  "max_gems": 2,
  "sketch_chance": 0.15,
  "min_rarity": 0
}
```

- `min_rarity`: `0` (`common`) to `3` (`epic`).
- Scaled by server `[progression]` settings `enableGemLoot` and `gemLootChanceMultiplier`.

---

## Tags

| Registry | Tag ID | Used for |
|---|---|---|
| Item | `immersive_jewelry:blanks` | Recognized metal jewelry blanks |
| Item | `immersive_jewelry:gem_sources` | Items eligible for appraisal / gem scanning |
| Item | `immersive_jewelry:jewelry` | Completed jewelry pieces |
| Item | `immersive_jewelry:laps` | Grinding laps accepted by the Lapidary Wheel |
| Item | `immersive_jewelry:pliers` | Pliers accepted by the Jeweler's Bench |
| Item | `immersive_jewelry:polishing_dusts` | Polishing dust compounds used for finishes |
| Item | `immersive_jewelry:quickdraw` | Tools/items affected by the `quickdraw` trait effect |
| Item (Curios) | `curios:ring`, `curios:necklace`, `curios:charm`, `curios:bracelet`, `curios:head` | Curios slot placement tags |
| Block | `minecraft:mineable/axe` | Station harvest tool tag |
| POI | `minecraft:acquirable_job_site` | Marks `immersive_jewelry:jewelers_bench` as a Jeweler villager job site |

---

## Resource Packs (`1.4.1` Layout)

> [!WARNING]
### Migrating a resource pack to 1.4.1

Under `assets/immersive_jewelry/`, keep the existing registered item IDs. Match the complete model and texture set when replacing a silhouette. A pack replacing only the old three frame layers affects the empty frame. Cut frames now carve the setting out of the metal. An active mask pixel is opaque white, with exactly one owner. Unused cells are transparent.

| Model | Layers in index order |
|---|---|
| Empty jewelry | m2 m1 m4 m0 m3 |
| Set jewelry | m2 m1 m4 g2 g4 m0 m3 g0 g1 g3 side1 side2 |
| Blank | m2 m4 m0 m1 m3 |
| Rough or cut gem | g2 g4 g0 g1 g3 |
| Unfinished | m2 m4 tag m0 m1 m3 |

The letters m and g select metal and gemstone. Stops 0–4 are contour, recess, body, light and glint. The tag retains its original colors. Absent side settings use m2. Keep the numbered texture keys consecutive. Both loaders use `immersive_jewelry:masked_item` for five, six and twelve layers. Each visible pixel belongs to one layer so enchantment glint draws once. Keep `item/jewelry_display` and a full-color `item/palette/<model>/particle` sprite. Check model JSON for shared masks. Many roles point to a single texture.

The `immersive_jewelry:sketch` predicate maps trilogy ring, halo amulet, link bracelet and diadem to 0.1 through 0.4. Custom and missing IDs use the general drawing. The existing `immersive_jewelry:form` and `immersive_jewelry:cut` properties are unchanged. The worn material mask is `textures/entity/jewelry/worn.png` at 32×32.

Re-export station overrides against the 64×64 tiles named by each base and parked model. The four 128×128 rig sheets use new UV rectangles. Discard overrides for the retired `textures/rig/` directory. See [asset ownership](ASSET_MANIFEST.md).

- **Station, tool & UI sheets (`assets/immersive_jewelry/textures/`):**
  - `block/station_lapidary_wheel.png`
  - `block/station_jewelers_bench.png`
  - `block/bench_tools_sheet.png`
  - `block/bench_tools_fine_sheet.png`
  - `block/jewelry_common.png`
  - `block/fx_shadow.png`
  - `block/wheel_water.png`
  - `gui/workshop_hud.png`
  - `gui/handbook_book.png`
  - `gui/handbook_filler.png`
  - `gui/slot/empty_head.png`, `empty_ring.png`, `empty_bracelet.png`, `empty_necklace.png`
- **Scenes & animations (`assets/immersive_jewelry/`):**
  - Interactive scene manifests: `workstations/lapidary_wheel.json`, `workstations/jewelers_bench.json`
  - GeckoLib geometry & keyframes: `geo/`, `animations/`
  - Optional playerAnimator poses: `player_animation/`
- **Locales (`assets/immersive_jewelry/lang/`):**
  - Built-in languages: `en_us.json`, `es_es.json`, `pt_br.json`, `ru_ru.json`, `zh_cn.json` (all 5 maintain full translation key parity).

---

## Java API & InterModComms (`ImmersiveJewelryAPI`)

Third-party mods can integrate directly via `com.otectus.immersivejewelry.api.ImmersiveJewelryAPI`, `InterModComms`, or Forge event listeners:

- **IMC message keys:**
  - `effect_type` — register custom effect types
  - `equipment_provider` — plug in custom wearable slot providers
  - `effect_contributor` — inject external effect sources onto wearers
  - `craft_gate` — conditionally allow/deny crafting actions
  - `wear_gate` — conditionally allow/deny whether a player may wear or keep jewelry active (`IJewelryWearGate`)
  - `assist_source` — supply custom accessibility assist factors
- **Forge events (`com.otectus.immersivejewelry.api.event.*`):**
  - `GemCutEvent`
  - `JewelryCraftedEvent`
  - `JewelryReworkedEvent`
  - `JewelryBrokenEvent`
  - `JewelryEquipEvent.Equipped` / `JewelryEquipEvent.Unequipped`

---

## World Upgrade & Safe Removal Notes

- **Upgrading within 1.x:** Safe in place. Authors updating older packs should migrate the layers and station tiles above. Worlds no longer require Diegesis from `1.3.2+`.
- **Migrating from Jewelcraft Reforged:** Leave `enableLegacyConversion = true` in `immersive_jewelry-common.toml` when loading legacy saves for the first time, after making a world backup.
- **Removing Immersive Jewelry from an existing world:** Placed `lapidary_wheel` and `jewelers_bench` blocks and mod items (`ring`, `amulet`, `bracelet`, `circlet`, tools, laps, gems, handbook) will be removed by Forge's missing-registry handler on load, and Curios items left inside Curios slots will clear cleanly. Always back up the world before removing content mods.
