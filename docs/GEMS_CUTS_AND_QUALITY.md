# Gems, Cuts, Metals & Quality

In Immersive Jewelry, every material decision shapes the final piece: the **gemstone** sets the theme, the **cut** sets potency vs. duration, the **metal** biases effect categories and durability, the **finish** tunes brilliance vs. resilience vs. enchanting, and **workmanship** determines overall strength.

## Gemstones

### Built-in Gems

Immersive Jewelry defines **9 core gemstones**. Five match vanilla items directly; four (**Ruby**, **Sapphire**, **Topaz**, **Onyx**) match `forge:gems/*` tags when other mods are present and also spawn as pre-appraised **Rough Stones** in treasure chests and Jeweler trades so the mod is complete standalone.

| Gem | Trait (Theme) | Hardness | Brittleness | Rarity | Supported Cuts (`*` Favored, +10% potency) | Opaque? | Source Tag |
|---|---|---|---|---|---|---|---|
| **Diamond** | **Purity** *(resilience & amplification)* | `10` | `35%` | Rare | Round, **Brilliant***, Emerald | No | `#forge:gems/diamond` |
| **Emerald** | **Verdancy** *(growth, recovery, endurance)* | `7.5` | `55%` | Uncommon | Cabochon, Round, **Emerald***, Brilliant | No | `#forge:gems/emerald` |
| **Amethyst** | **Warding** *(magic, perception, protection)* | `7` | `40%` | Common | **Cabochon***, **Round***, Emerald, Brilliant | No | `#forge:gems/amethyst` |
| **Lapis Lazuli** | **Insight** *(knowledge & lessons learned)* | `5.5` | `30%` | Common | **Cabochon***, Round | **Yes** | `#forge:gems/lapis` |
| **Quartz** | **Radiance** *(light, precision, Nether heat)* | `7` | `45%` | Common | Cabochon, Round, **Emerald***, Brilliant | No | `#forge:gems/quartz` |
| **Ruby** | **Vitality** *(heat, aggression, life)* | `9` | `35%` | Rare | Cabochon, Round, Emerald, **Brilliant*** | No | `#forge:gems/ruby` |
| **Sapphire** | **Clarity** *(focus, mana, calm)* | `9` | `30%` | Rare | Cabochon, **Round***, Emerald, Brilliant | No | `#forge:gems/sapphire` |
| **Topaz** | **Fortune** *(energy, speed, luck)* | `8` | `50%` | Uncommon | Cabochon, Round, **Emerald***, Brilliant | No | `#forge:gems/topaz` |
| **Onyx** | **Shadow** *(concealment & absorption)* | `6.5` | `35%` | Uncommon | **Cabochon***, Round, Emerald | **Yes** | `#forge:gems/onyx` |

### Automatic Modded Gem Detection

When `autoDetectGemTags = true` (default), any `forge:gems/<name>` tag not already claimed by a gem definition or excluded by `autoDetectExclusions` (default: `prismarine`, `coal`, `charcoal`, `redstone`, `glowstone`, `experience`) becomes a cuttable generic gem (`forge:<name>`):
- Hardness `6.5`, brittleness `40%`, cutting difficulty `0.7`, size retention `90%`, rarity `uncommon`.
- Supports **all** cuts and carries the neutral **Resonance** trait (sampled automatically from the item's texture color).

### Appraisal & Natural Stone Character

When a raw gem item first hits the Lapidary Wheel (or spawns as a Rough Stone in treasure/trades), it is appraised once with three permanent traits:

| Trait | Tooltip Words (Thresholds) | Effect |
|---|---|---|
| **Size (carats)** | **Tiny** (`< 0.35`), **Small** (`0.35–0.70`), **Medium** (`0.70–1.05`), **Large** (`1.05–1.40`), **Exceptional** (`≥ 1.40`) | Larger carats boost stone potency (`0.7 + 0.3 × min(size, 1.6)`). Cutting removes material (`gem retention × cut retention`). |
| **Clarity (inclusions)** | **Clean** (`< 6%`), **Lightly Included** (`6–20%`), **Included** (`20–42%`), **Heavily Included** (`≥ 42%`) | High inclusions reduce potency (`1 - 0.35 × inclusions`) and increase heat/chip risk on the wheel. |
| **Luster (natural quality)** | **Dull** (`< 30%`), **Fair** (`30–55%`), **Bright** (`55–80%`), **Radiant** (`≥ 80%`) | Raises stone potency (`0.75 + 0.45 × natural`). |

---

## Gem Cuts

| Cut | Faces & Pattern | Difficulty | Effect Strength (`quality_modifier`) | Size Kept (`size_retention`) | Duration / Stability (`stability`) | Notes |
|---|---|---|---|---|---|---|
| **Cabochon** | 4 Dome zones | `0.55×` | `0.88×` | `86%` | `1.06×` | Very forgiving; kind to opaque stones (Lapis, Onyx); Diamond cannot take this cut |
| **Round Cut** | 6 Radial facets | `0.85×` | `1.00×` | `72%` | `1.00×` | Balanced starter cut; accepted by every built-in gem |
| **Emerald Cut** | 8 Step facets (sides + corners) | `1.00×` | `0.97×` | `80%` | **`1.18×`** | High size retention and longest status-effect/buff durations; watch corners |
| **Brilliant Cut** | 10 Radial facets | `1.20×` | **`1.15×`** | `62%` | `0.92×` | Strongest trait expression, highest waste, and tightest cutting tolerances |

> [!NOTE]
> Recutting a previously cut stone only applies `sqrt(cut.size_retention)` before chip losses, instead of both gem skin loss and full cut waste.

---

## Blanks, Frames & Metals

### Forging vs. Crafting Blanks

- **With Immersive Smithing (Intended Route):** Blanks are forged at the **Smith's Forge** (`immersive_jewelry:small_workpiece`, 2–3 phases) and shaped on the **Smith's Anvil** (`ring_blank`, `amulet_frame`, `bracelet_blank`, `circlet_frame`), then quenched.
  - **Metal units required:** Ring Blank (`4`), Amulet Frame (`6`), Bracelet Blank (`9`), Circlet Frame (`12`).
  - Your Smithing `overallScore / 100` becomes the blank's **Metalwork** (`Faulty` results are capped at `0.15`).
  - Any Immersive Smithing material family works automatically (except blacklisted ones like `forge:lead` and `forge:uranium`).
  - **Recycling safety:** Unset blanks can be melted back in Immersive Smithing; finished jewelry (and unfinished carriers) are protected from recycling so gemstones are never destroyed.
- **Without Immersive Smithing (Fallback Route):** When Immersive Smithing is absent (or disabled in common config), crafting-table recipes unlock for 15 metals at fixed **`0.45` (`45%`, Standard) Metalwork**:

| Form | Copper Pattern (Ingots) | Other 14 Metals Pattern (Nuggets + Iron/Gold/Silver/etc.) |
|---|---|---|
| **Ring Blank** | `[ ] [I] [ ]`<br>`[I] [ ] [I]` *(×3)* | `[ ] [N] [ ]`<br>`[N] [ ] [N]`<br>`[ ] [N] [ ]` *(×1)* |
| **Amulet Frame** | `[I] [ ] [I]`<br>`[ ] [I] [ ]` *(×2)* | `[N] [ ] [N]`<br>`[N] [ ] [N]`<br>`[ ] [N] [ ]` *(×1)* |
| **Bracelet Blank** | `[I] [I] [I]` *(×2)* | `[N] [N] [N]`<br>`[N] [ ] [N]`<br>`[N] [N] [N]` *(×1)* |
| **Circlet Frame** | `[I] [ ] [I]`<br>`[I] [I] [I]` *(×2)* | `[N] [I] [N]`<br>`[N] [ ] [N]` *(×1)* |

*(Fallback nugget metals: `iron`, `gold`, `silver`, `tin`, `lead`, `nickel`, `steel`, `bronze`, `electrum`, `platinum`, `aluminum`, `invar`, `constantan`, `netherite`. Note that `lead` is still blacklisted in Immersive Smithing mode, and `rose_gold` has no crafting-table fallback.)*

### All 17 Defined Metals

Metals not listed below (from other mods via Immersive Smithing) use a neutral `1.0` profile and inherit their family's display name and color.

| Metal ID | Potency | Integrity | Enchantability | Responsiveness (Cooldowns) | Category Affinities | Repair Material & Special Perks |
|---|---|---|---|---|---|---|
| `minecraft:gold` | `1.05×` | `0.80×` | **`1.60×`** | `1.00×` | Magic `1.15×`, Defense `0.95×` | `#forge:nuggets/gold` · **Piglin Neutral** (in Curios) |
| `minecraft:iron` | `0.90×` | `1.30×` | `0.90×` | `1.00×` | Defense `1.08×`, Magic `0.90×` | `#forge:nuggets/iron` |
| `minecraft:copper` | `0.95×` | `0.90×` | `1.10×` | **`1.20×`** | Utility `1.10×`, Mobility `1.05×` | `#forge:ingots/copper` |
| `minecraft:netherite` | `1.10×` | **`1.60×`** | `1.10×` | `1.00×` | Offense `1.08×`, Defense `1.08×` | `minecraft:netherite_scrap` |
| `forge:silver` | `1.00×` | `1.00×` | `1.25×` | `1.00×` | Defense `1.12×`, Magic `1.05×` | `#forge:nuggets/silver` · **Hallowed**: `-10%` damage from undead |
| `forge:rose_gold` | `1.05×` | `0.90×` | `1.50×` | `1.00×` | Utility `1.08×`, Magic `1.08×` | Nugget/Ingot fallback · **Piglin Neutral** (in Curios) |
| `forge:steel` | `0.92×` | `1.45×` | `0.85×` | `1.00×` | Defense `1.10×`, Offense `1.05×` | `#forge:nuggets/steel` |
| `forge:bronze` | `0.95×` | `1.15×` | `1.00×` | `1.08×` | Offense `1.06×` | `#forge:nuggets/bronze` |
| `forge:electrum` | `1.08×` | `0.85×` | `1.50×` | `1.10×` | Magic `1.12×` | `#forge:nuggets/electrum` |
| `forge:platinum` | `1.10×` | `1.20×` | `1.30×` | `1.00×` | Magic `1.06×`, Defense `1.06×` | `#forge:nuggets/platinum` |
| `forge:tin` | `0.88×` | `0.85×` | `1.00×` | `1.00×` | — | `#forge:nuggets/tin` |
| `forge:nickel` | `0.92×` | `1.10×` | `0.95×` | `1.00×` | — | `#forge:nuggets/nickel` |
| `forge:aluminum` | `0.90×` | `0.90×` | `1.00×` | `1.10×` | Mobility `1.08×` | `#forge:nuggets/aluminum` |
| `forge:mithril` | `1.12×` | `1.30×` | `1.40×` | `1.00×` | Magic `1.15×` | Nugget/Ingot fallback |
| `forge:manasteel` | `1.08×` | `1.20×` | `1.30×` | `1.00×` | Magic `1.12×` | Nugget/Ingot fallback |
| `forge:terrasteel` | **`1.15×`** | `1.35×` | `1.20×` | `1.00×` | Defense `1.06×`, Magic `1.06×` | Nugget/Ingot fallback |
| `forge:elementium` | `1.08×` | `1.00×` | `1.35×` | `1.00×` | Mobility `1.10×`, Magic `1.05×` | Nugget/Ingot fallback |

---

## Finishes

![Applying finishing compound and polishing a mounted metal ring on the bench](/screenshots/docs/immersive-jewelry/burnishing-and-polishing-ring.webp "Finish metalwork with Polished, Burnished, or Antique treatments to refine Integrity.")

| Finish | Bench Tool(s) | Material Cost | Gem Potency | Frame Integrity | Enchantability | Stability | Special Bonus |
|---|---|---|---|---|---|---|---|
| **Polished** | Cloth | `1× Polishing Compound` | **`1.06×`** | `0.92×` | `1.00×` | `1.00×` | Brightest highlights and strongest gem expression |
| **Burnished** | Burnisher | None | `0.97×` | **`1.25×`** | `0.95×` | **`1.08×`** | Tougher satin frame and longer effect durations |
| **Antique** | Patina Brush → Cloth | `1× Gunpowder` | `0.99×` | `1.00×` | **`1.30×`** | `1.00×` | **`1.08×` Magic category multiplier** and dark recessed patina |

---

## Quality Grades, Defects & Power Formula

### Quality Bands

| Stage | Bands & Thresholds (Default) |
|---|---|
| **Cut Grade** *(configurable)* | **Ruined** (`< 20%`) · **Chipped** (`20–39%`) · **Acceptable** (`40–59%`) · **Fine** (`60–77%`) · **Excellent** (`78–91%`) · **Flawless** (`≥ 92%`) |
| **Metalwork Grade** | **Crude** (`< 35%`) · **Standard** (`35–69%`) · **Fine** (`70–89%`) · **Masterwork** (`≥ 90%`) |
| **Overall Workmanship** | **Faulty** (`< 35%`) · **Common** (`35–59%`) · **Fine** (`60–79%`) · **Exceptional** (`80–91%`) · **Masterwork** (`≥ 92%`) |

**Workmanship formula** (default weights, normalized):
$$\text{Workmanship} = 0.35 \times \text{Metalwork} + 0.35 \times \text{Cut} + 0.30 \times \text{Setting}$$

Multi-stone pieces average the cut quality of all set stones, and each extra stone adds **+12% stone potency** (`1 + 0.12 × (stones - 1)`), so all three stones in a Trilogy, Halo, Link, or Diadem piece count.

### Effect Power, Stability & Integrity

- **Stone Potency:** `(0.75 + 0.45 × natural) × (1 - 0.35 × inclusions) × (0.7 + 0.3 × min(size, 1.6)) × damageMultiplier × cutModifier × (0.6 + 0.5 × cutQuality) × (1.1 if favored cut)`
- **Damage Multiplier:** `Sound` (`1.00×`), `Scratched` (`0.92×`), `Chipped` (`0.75×`), `Fractured` (`0.45×`).
- **Base Piece Power:** `gemsPotency × (0.7 + 0.5 × workmanship) × finishPotency × metalPotency × integrityFactor × powerMultiplier` (soft-capped above `1.0` at `1 + (power - 1) × 0.7`, and category-clamped up to `4.0`).
- **Integrity Factor:** Full power down to `25%` integrity (`min(1.0, 0.4 + integrity × 2.4)`), fading below `25%`, and **`0`** (`Inert`) when broken at `0%`.

### Setting Defects

Poor bench work leaves named flaws on the piece's tooltip:
- **Loose setting** / **Bent prong** / **Crooked setting** — Can be fixed at any time with **Retighten** on the bench's rework page.
- **Scratched metal** — Left behind by excessive prying on prongs; lowers setting quality.
- **Chipped stone** — Left if an overbent prong/bezel cracked a brittle stone; only **Taking apart** the piece and **Recutting** the stone on the Lapidary Wheel clears stone damage.
