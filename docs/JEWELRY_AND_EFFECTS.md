# Jewelry Forms, Designs & Effects

## Jewelry Forms & Designs

Every piece of jewelry belongs to one of four **Forms** (`ring`, `amulet`, `bracelet`, `circlet`) and is built using one of the **10 Jewelry Designs**:

| Form | Equipment Slot | Base Integrity | Base Enchantability | Smithing Metal Units | Max Gems |
|---|---|---|---|---|---|
| **Ring** | `ring` | `0.9` | `12` | `4` | `3` |
| **Amulet** | `necklace` (or Curios `charm`) | `1.0` | `14` | `6` | `3` |
| **Bracelet** | `bracelet` | `1.2` | `10` | `9` | `3` |
| **Circlet** | `head` | `1.0` | `16` | `12` | `3` |

### Built-in Designs

![Leather-bound Jeweler's Folio open to ring, amulet, bracelet, and circlet setting templates](/screenshots/docs/immersive-jewelry/jewelers-folio-design-selection.webp "Select any unlocked design in the Jeweler's Folio before mounting settings on the clamp.")

| Design | Form | Stones | Setting Style | Points / Stone | Tightness | Wear Protection | Allowed Cuts | Design Sketch Required? |
|---|---|---|---|---|---|---|---|---|
| **Solitaire Ring** | Ring | `1` | Prong | `4` | `1.00×` | `1.00×` | Round, Brilliant, Emerald | No (Known) |
| **Bezel Ring** | Ring | `1` | Bezel | `6` | `1.00×` | **`1.35×`** | Cabochon, Round, Emerald | No (Known) |
| **Trilogy Ring** | Ring | `3` | Prong | `4` | `1.20×` | `1.00×` | Round, Brilliant | **Yes (Sketch)** |
| **Pendant Amulet** | Amulet | `1` | Prong | `6` | `1.00×` | `1.00×` | Any | No (Known) |
| **Locket Amulet** | Amulet | `1` | Bezel | `8` | `1.00×` | **`1.40×`** | Cabochon, Emerald | No (Known) |
| **Halo Amulet** | Amulet | `3` | Prong | `4` | `1.15×` | `1.00×` | Round, Brilliant | **Yes (Sketch)** |
| **Cuff Bracelet** | Bracelet | `1` | Bezel | `6` | `1.00×` | **`1.30×`** | Any | No (Known) |
| **Link Bracelet** | Bracelet | `3` | Prong | `4` | `1.00×` | `1.00×` | Round, Emerald, Cabochon | **Yes (Sketch)** |
| **Simple Circlet** | Circlet | `1` | Prong | `6` | `1.00×` | `1.00×` | Any | No (Known) |
| **Diadem** | Circlet | `3` | Prong | `4` | `1.25×` | `1.00×` | Brilliant, Round, Emerald | **Yes (Sketch)** |

> [!NOTE]
> Multi-stone designs require all **3 stones** to be the **same gemstone kind** (for example, three Rubies or three Emeralds), though their cuts, carat sizes, and qualities are evaluated individually.

---

## Wearing Jewelry, Slots & Enchanting

### Equipment Slots & Limits

- **With Curios API:** Jewelry equips directly into Curios' `ring` (2 slots), `necklace` (1 slot), `bracelet` (1 slot), and `head` (1 slot) slots. Amulets are also accepted in Curios' `charm` slot for legacy Jewelcraft Reforged setups. Cosmetic toggles in Curios hide worn 3D models without disabling effects.
- **Without Curios (Built-in Slots):** Press `J`, click the ring button next to your player preview in the inventory screen, or right-click a finished piece in hand to quick-equip into 5 built-in slots (`2× Ring`, `1× Amulet`, `1× Bracelet`, `1× Circlet`). Contents persist with your player and drop on death unless `keepInventory` is `true`.
- **Active Slot Caps:** By default, at most **2 rings**, **1 amulet**, **1 bracelet**, and **1 circlet** can be active at once (`maxRingSlots`, `maxAmuletSlots`, `maxBraceletSlots`, `maxCircletSlots` in server config). Extra pieces equipped via expanded Curios slots stay worn but inert.
- **When a Piece Becomes Inert:** A piece stops granting effects if its Integrity reaches `0%` (**Broken**), if it has no stone, if its gem has no known trait, if it exceeds the active slot cap, or if an integration mod's `IJewelryWearGate` refuses it.

### Enchanting

Finished jewelry can be enchanted on an Enchanting Table or Anvil using vanilla or modded books/enchantments targeting `EnchantmentCategory` `IMMERSIVE_JEWELRY` (or any general enchantment whose `canEnchant` accepts it). Effective enchantability is stack-sensitive:
$$\text{Enchantability} = \text{Form Enchantability} \times \text{Metal Enchantability} \times \text{Finish Enchantability}$$
*(For example, an Antique Gold Circlet has `16 × 1.6 × 1.3 = 33` enchantability.)*

---

## Gem Traits & Form Expressions

Every gem expresses its **Trait** differently depending on the form you set it into. Values below scale with your piece's resolved **Power**, **Stability** (status/buff duration), and **Metal Responsiveness** (shorter cooldowns).

### 1. Vitality *(Ruby — heat, aggression, life)*

![Ornate gold Ruby Locket necklace cradled cleanly on the Jeweler's Bench cushion](/screenshots/docs/immersive-jewelry/ruby-locket-pendant-clamp.webp "Amulets and lockets mount to Curios necklace slots with distinct set bonuses.")

- **Ring — Kindling Strikes:** Consecutive melee hits on the same target build heat (up to `3` stacks within `3s`), adding `+0.75 × power` damage per stack; at full heat, the payoff strike adds `+2.5 × power` damage and ignites the foe for `3s` (scaled by stability).
- **Amulet — Last Ember:** Triggered when a hit drops you below `35%` health (`120s` base cooldown): extinguishes fire, grants `4 × power` Absorption, **Fire Resistance** (`10s`), and **Regeneration II** (`4s`).
- **Bracelet — Fervor:** Sprinting for `1.5s` charges your next melee strike (within `2s` of stopping) for `+2.0 × power` bonus damage and `0.5 × power` knockback.
- **Circlet — Pyromancer's Focus / Vital Spark:** With *Iron's Spellbooks*, adds `+10% × power` **Fire Spell Power**. Without it, falls back to **Vital Spark**: every `10` XP picked up heals `1.0 × power` HP.

### 2. Clarity *(Sapphire — focus, mana, calm)*

![Royal Sapphire Diadem circlet finished and displayed atop the Jeweler's Bench](/screenshots/docs/immersive-jewelry/sapphire-diadem-circlet-clamp.webp "Circlets and diadems crown the Jewelry progression tree with high enchantment capacity.")

- **Ring — Precise Focus:** Fully charged (`≥ 95%`) melee attacks deal `+15% × power` bonus damage.
- **Amulet — Tidal Clarity:** While submerged underwater, grants **Water Breathing** (`5s`) and **Night Vision** (`13s`).
- **Bracelet — Quickdraw:** Bows, crossbows, and tridents (`#immersive_jewelry:quickdraw`) draw `20% × power` faster.
- **Circlet — Wellspring of Mana / Clear Mind:** With *Iron's Spellbooks* or *Ars Nouveau*, grants `+60 × power` Max Mana & `+10% × power` Mana Regen (Iron's) and/or `+40 × power` Max Mana (Ars Nouveau). Without either mod, falls back to **Clear Mind**: immunity to **Nausea**, **Blindness**, and **Darkness**.

### 3. Verdancy *(Emerald — growth, recovery, endurance)*

![Three-stone Emerald Trilogy Ring showcased mounted in the central bench clamp](/screenshots/docs/immersive-jewelry/emerald-trilogy-ring-clamp.webp "Multi-stone settings such as Trilogy Rings combine passive gem traits and attributes.")

- **Ring — Verdant Touch:** Bone meal you use applies roughly `+1 × power` extra growth steps.
- **Amulet — Evergreen:** After `5s` out of combat, heals `1.0 × power` HP every `4s`.
- **Bracelet — Forager's Band:** Harvesting ripe crops restores `1 × power` hunger (with `0.4` saturation, `1s` cooldown).
- **Circlet — Verdant Mind:** While in direct daylight, restores `1 × power` hunger every `12s`.

### 4. Purity *(Diamond — resilience and amplification)*

- **Ring — Keen Edge:** Critical hits deal `+25% × power` extra damage.
- **Amulet — Adamant Ward:** Reforms an **Absorption** shell of `4 × power` HP after `10s` (scaled by responsiveness) unhurt.
- **Bracelet — Diamond Grip:** Mine `18% × power` faster when using the proper tool.
- **Circlet — Prism Crown:** Amplifies all your **other** worn jewelry pieces by `+10% × power` (capped at `+50%` per source and `+100%` total across worn pieces) and grants immunity to **Blindness** and **Darkness**.

### 5. Warding *(Amethyst — magic, perception, protection)*

![Multi-gem Amethyst Link Bracelet held inside the brass workbench clamp](/screenshots/docs/immersive-jewelry/amethyst-link-bracelet-clamp.webp "Link bracelets socket multiple aligned stones along articulated metalwork.")

- **Ring — Resonant Mark:** Melee hits mark the target for `5s` (`× stability`), increasing your follow-up damage against it by `+15% × power`.
- **Amulet — Warding Geode:** Every `30s` (scaled by responsiveness), cleanses the longest harmful status effect on you, and passively reduces incoming **magic** damage by `12% × power`.
- **Bracelet — Hush Band:** Muffles all your footsteps, landings, and water splashes so Sculk sensors cannot detect your movement vibrations.
- **Circlet — Arcane Attunement / Scrying:** With *Iron's Spellbooks* or *Ars Nouveau*, adds `+8% × power` Spell Power (Iron's) and/or `+1 × power` Spell Damage (Ars Nouveau). Without them, falls back to **Scrying**: chimes and makes hostile mobs glow for `4s` when they target you (`15s` cooldown).

### 6. Insight *(Lapis Lazuli — knowledge and lessons learned)*

- **Ring — Scholar's Seal:** Defeated mobs drop `+35% × power` more experience.
- **Amulet — Lesson Learned:** After taking damage from a mob type or damage source, further hits from that kind deal `15% × power` less damage for `30s` (tracks up to 3 recent sources).
- **Bracelet — Tidewalker:** Grants `+25% × power` Swim Speed (`forge:swim_speed`) and removes `50% × power` of the underwater mining speed penalty.
- **Circlet — Insight:** Experience orbs picked up are worth `+25% × power` more XP.

### 7. Radiance *(Quartz — light, precision, the Nether's heat)*

- **Ring — Marksman's Loop:** Arrows, crossbow bolts, and tridents you shoot deal `+15% × power` more damage.
- **Amulet — Hearth-Glass:** Reduces incoming fire and lava damage by `25% × power`.
- **Bracelet — Mason's Reach:** Adds `+0.75 × power` block reach distance (`forge:block_reach`).
- **Circlet — Lumen:** Grants **Night Vision** (`13s`) whenever your eye position is in darkness (light level `≤ 4`).

### 8. Fortune *(Topaz — energy, speed, luck)*

- **Ring — Fortune's Favor:** Grants `+1` Looting at `power ≥ 0.55` (up to `+2` at `power ≥ 1.35`, or none if too poorly made).
- **Amulet — Quicksilver Flight:** Triggered below `40%` health (`90s` base cooldown): grants **Speed II** (`5s`) and **Jump Boost I** (`5s`).
- **Bracelet — Momentum Stride:** After sprinting `2s`, grants **Speed I** (`2s`), plus passively reduces fall damage by `20% × power` and adds a small jump height boost.
- **Circlet — Quick Wit / Adrenal Spark:** With *Iron's Spellbooks*, grants `+8% × power` Cooldown Reduction. Without it, falls back to **Adrenal Spark**: on kill, grants **Haste II** (`5s`) and **Speed I** (`5s`).

### 9. Shadow *(Onyx — concealment and absorption)*

- **Ring — Umbral Siphon:** Melee hits heal you for `8% × power` of damage dealt, up to `3.0` HP (`0.5s` cooldown).
- **Amulet — Obsidian Veil:** Reduces incoming projectile and explosion damage by `18% × power`.
- **Bracelet — Shadowstep:** Taking a hit of `5+` damage (`45s` base cooldown) grants **Invisibility** (`3s`) and **Speed I** (`3s`).
- **Circlet — Shade:** Reduces creature detection distance (`LivingVisibilityEvent`) by `30% × power` (capped at `65%`).

### 10. Resonance *(Auto-detected modded gems — gentle harmony)*

- **Ring — Resonant Luck:** `+0.5 × power` Luck (`minecraft:generic.luck`).
- **Amulet — Resonant Vigor:** `+2 × power` Max Health (`minecraft:generic.max_health`).
- **Bracelet — Resonant Step:** Reduces fall damage by `20% × power`.
- **Circlet — Resonant Mind:** Increases experience orb value by `+10% × power`.

*(Additionally, **Silver** frames add **Hallowed**: `-10% × framePower` incoming damage from undead attackers regardless of the gem inside.)*

---

## Care, Integrity, Repair & Reworking

### Wear & Integrity

Jewelry uses **Integrity** (`0–100%`) instead of vanilla item durability:
- Ordinary small hits never damage jewelry.
- Only **severe hits** dealing at least `35%` of your maximum health (`severeHitFraction`) wear worn pieces (`2%` base per hit, resisted by metal integrity, finish integrity, form integrity, and design protection like bezels).
- When a piece is worn below `30%` Integrity and takes another severe hit, a gem inside can become **Scratched**, **Chipped**, or **Fractured** (brittle gems chip more easily).
- At `0%` Integrity, the piece breaks and turns **inert**, staying safely in your slot until repaired.

### Reworking at the Jeweler's Bench

Place a finished piece in the bench's clamp and open the **Folio** (`B`) to access the **Rework** page:

1. **Retighten:** Opens/adjusts the setting again with pliers (or bezel pusher) so you can fix **Loose**, **Bent**, or **Crooked** defects and improve setting quality. Does not repair Integrity or fix a chipped gem.
2. **Repair the frame:** Uses **1× metal repair item** (typically 1 nugget, copper ingot, or netherite scrap—put it in a supply jar) and the **Burnisher** to restore up to `30%` Integrity per pass, capped at:
   $$\text{Repair Cap} = \max(0.50,\; 1.00 - 0.06 \times \text{Reworks})$$
3. **Refinish:** Applies a different finish (`Polished`, `Burnished`, or `Antique`) allowed by the design. Preserves the existing rework count (`reworks` only increments when stripping stones back to a blank).
4. **Take the stones out:** Open each prong (with pliers/right-click/Shift) or bezel rim (with pusher) until unlocked, then lift every stone back out with the **Tweezers**. All stones return to the tray intact (unless strained heavily during clumsy removal), and the frame reverts to a blank minus `8%` base integrity cost (scaled by removal skill) and `+1` rework count. Chipped stones can then be **recut** on the Lapidary Wheel.

---

## Treasure Loot, Jeweler Villagers & Advancements

### Treasure Chests

Rough pre-appraised gemstones and **Design Sketches** spawn in vanilla loot tables (`enableGemLoot = true`):

| Loot Group | Chests | Gem Chance (Max Gems) | Sketch Chance | Min Gem Rarity |
|---|---|---|---|---|
| **Dungeons & Mines** | Simple Dungeon, Abandoned Mineshaft, Pillager Outpost | `30%` (up to `2`) | `3%` | Common |
| **Temples & Mansions** | Desert Pyramid, Jungle Temple, Woodland Mansion | `40%` (up to `2`) | `6%` | Common |
| **Sea Treasure** | Buried Treasure, Shipwreck Treasure | `60%` (up to `3`) | `5%` | Common |
| **Strongholds** | Stronghold Corridor, Crossing, Library | `30%` (up to `2`) | `25%` | Uncommon |
| **Deep & End** | Ancient City, Bastion Treasure, End City Treasure | `50%` (up to `2`) | `20%` | Rare |

### The Jeweler Villager

An unemployed villager that claims a **Jeweler's Bench** becomes a **Jeweler**. Trades scale from live datapack definitions when leveling up:

| Level | Trades Offered |
|---|---|
| **Novice (1)** | Rough Common Gem (`3–5 Emeralds`), `4× Polishing Compound` (`1 Emerald`), sells `18× Gold Nuggets` (`1 Emerald`), `Jeweler's Pliers` (`5 Emeralds`) |
| **Apprentice (2)** | Cut Common Gem (`6–9 Emeralds`), sells `6× Amethyst Shards` (`1 Emerald`), `Jeweler's Handbook` (`3 Emeralds`) |
| **Journeyman (3)** | Rough Uncommon Gem (`8–12 Emeralds`), `Emery Lap` (`10 Emeralds`), `Fine Pliers` (`14 Emeralds`) |
| **Expert (4)** | Rough Rare Gem (`15–24 Emeralds`), **Design Sketch** (`20 Emeralds`), Cut Uncommon Gem (`16–22 Emeralds`) |
| **Master (5)** | High-luster Rare/Epic Rough Gem (`28–40 Emeralds`), `Diamond Lap` (`24 Emeralds`), **Design Sketch** (`28 Emeralds`), Polished Gold/Silver Finished Jewelry (`26–36 Emeralds`, capped at `78%` Workmanship so player Masterworks stay unmatched) |

### Advancements (12 Total)

- **Immersive Jewelry** *(root)* → Obtain any `#immersive_jewelry:gem_sources` item.
  - **Grinding Wheel** → Craft/obtain a Lapidary Wheel → **First Facet** → Cut a stone → **Without a Flaw** *(Challenge)* → Cut a Flawless stone.
  - **Something to Hold It** → Forge or craft any blank → **At the Jeweler's Bench** → Craft/obtain a Jeweler's Bench → **Set in Stone** → Finish your first piece of jewelry.
    - **Fine Jewelry** *(Goal)* → Finish a piece of Fine workmanship or better → **Masterwork** *(Challenge)* → Finish a Masterwork piece.
    - **Nothing Lost** → Take stones back out of a piece at the bench.
    - **A New Design** → Use a Design Sketch to learn a design.
    - **Good as New** → Repair a worn frame at the bench.
