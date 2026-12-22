# Workstations & Hands-On Crafting

Immersive Jewelry has two in-world workstations: the **Lapidary Wheel** (for appraising and cutting gemstones) and the **Jeweler's Bench** (for selecting designs, seating stones, closing settings, finishing, repairing, and reworking pieces). Both run directly in the world with no time limits—simulations step only while you actively work.

## Crafting Recipes

### Lapidary Wheel

![Shaping and faceting a sparkling gemstone directly atop the spinning Lapidary Wheel](/screenshots/docs/immersive-jewelry/lapidary-wheel-gem-cutting.webp "Grind rough stones on the Lapidary Wheel to unlock high-clarity gem cuts.")

| Grid | Ingredients |
|---|---|
| `[ ] [S] [ ]`<br>`[C] [G] [C]`<br>`[P] [P] [P]` | **S:** Smooth Stone Slab<br>**C:** Copper Ingot (`#forge:ingots/copper`)<br>**G:** Grindstone<br>**P:** Planks (`#minecraft:planks`) |

### Jeweler's Bench

| Grid | Ingredients |
|---|---|
| `[W] [N] [L]`<br>`[P] [P] [P]`<br>`[F] [ ] [F]` | **W:** Wooden Slab (`#minecraft:wooden_slabs`)<br>**N:** Iron Nugget (`#forge:nuggets/iron`)<br>**L:** Leather (`#forge:leather`)<br>**P:** Planks (`#minecraft:planks`)<br>**F:** Logs (`#minecraft:logs`) |

### Tools, Laps & Supplies

| Item | Pattern / Recipe | Durability / Output | Purpose |
|---|---|---|---|
| **Emery Lap** | `[ ] [F] [ ]`<br>`[F] [I] [F]`<br>`[ ] [F] [ ]`<br>**F:** Flint · **I:** Iron Ingot | 48 cuts | Upgrades the wheel: **+20% speed**, **+12% precision**, **+15% steadiness**, +10% cooling |
| **Diamond Lap** | Shapeless: `Emery Lap` + 2× `#forge:gems/diamond` | 256 cuts | Top-tier lap: **+35% speed**, **+28% precision**, **+35% steadiness**, +30% cooling |
| **Jeweler's Pliers** | `[ ] [N] [ ]`<br>`[I] [ ] [I]`<br>`[S] [ ] [S]`<br>**N:** Iron Nugget · **I:** Iron Ingot · **S:** Stick | 192 uses (repaired with Iron Ingot) | Docked at the bench to close, retighten, and open prongs (baseline precision) |
| **Fine Pliers** | `[ ] [A] [ ]`<br>`[G] [ ] [G]`<br>`[I] [ ] [I]`<br>**A:** Amethyst (`#forge:gems/amethyst`) · **G:** Gold Nugget · **I:** Iron Ingot | 640 uses (repaired with Iron Ingot) | Docked at the bench for **+30% precision** (wider safe prong closure band) |
| **Polishing Compound** | Shapeless: `#forge:nuggets/iron` + `Bone Meal` + `#forge:sand` | 4× Polishing Compound | Consumable for the **Polished** finish (1 per finish/refinish) |
| **Polishing Compound (from Gem Grit)** | Shapeless: `#immersive_jewelry:polishing_dusts` (`Gem Grit`) + `Bone Meal` | 6× Polishing Compound | Salvages **Gem Grit** from shattered stones into extra Polishing Compound |
| **Jeweler's Handbook** | Shapeless: `Book` + `#forge:gems/amethyst` | 1× Handbook | In-game Patchouli guide with live server data cards and Ponder links |

> [!TIP]
> **Gunpowder** is also used at the bench (1 per job) as the patina reagent for the **Antique** finish, and a metal **nugget**, **ingot**, or **Netherite Scrap** (matching the piece's metal) is used when **Repairing** a worn frame.

---

## Walk-Up Rules & Station Ownership

Clicking either station in the world follows one predictable rule:

1. **Place:** Holding an item the station accepts right now puts one into the appropriate slot (or a lap onto the wheel's spindle, or pliers into an empty dock).
2. **Take:** Sneak-right-clicking with an **empty main hand** retrieves an item back into your inventory (on the wheel: the stone first, or the lap if empty; on the bench: finished piece/idle clamp first, packed committed work, tray stones, supply jars, staged drawer stacks, then pliers).
3. **Focus:** Right-clicking with an empty hand (or an item the station does not currently take, such as pliers when the dock is already filled) opens the hands-on station view.

Only **one player** can operate a station at a time. Other nearby players can stand around the workshop to watch and hear the work live, while protection checks, line of sight, and `maxStationDistance` (default `6.0` blocks) prevent unauthorized or distant interference. Getting hurt, teleporting, changing dimensions, moving out of reach, or pressing `Esc` ends your lease cleanly without losing any progress.

---

## The Lapidary Wheel

Every gemstone starts unshaped. When you first mount a raw gem source (like a vanilla Diamond or modded `#forge:gems/ruby`) onto the wheel, the server appraises it once and converts it into a **Rough Stone** (`immersive_jewelry:rough_gem`) with permanent **Size**, **Luster** (natural quality), and **Clarity** (inclusions). Canceling, removing the stone, changing laps, or relogging never rerolls those traits.

### Wheel Components

- **Spindle / Lap:** Without an item installed, the wheel grinds on its built-in **Sandstone** surface (`1.0×` speed, precision, stability, cooling). Right-click with an **Emery Lap** or **Diamond Lap** to install or swap laps (cannot be swapped while the stone is pressed onto the lap). A lap loses **1 durability** once per cut at the first contact.
- **Quill & Handle:** Holds the stone above the spinning lap. Grabbing and dragging the handle (or holding `Space` / `Down`) lowers the stone onto the lap; further downward pull controls grinding **force**. Moving sideways sweeps the stone across the lap face.
- **Index Collar:** Rotates the stone between facets/zones (`Click` = next, `Right-click` = previous, `Scroll` = step, `Shift + Scroll` = trim alignment; keyboard `X`/`Z` and `C`/`V`). The collar refuses to turn while the stone touches the lap—lift off first.
- **Specimen Rack:** Displays small model previews for every cut the mounted stone supports (`Cabochon`, `Round`, `Emerald`, `Brilliant`). Hovering shows % size kept, resulting carats, and difficulty dots.
- **Ceramic Cooling Cup:** Click (or press `G`) to dip the stone in coolant water when it heats up.
- **Loupe:** Click (or press `F`) to lean in closely and read per-facet depth and flaw diagnostics.
- **Release Lever:** Click (or press `Enter`) to complete the cut once every facet/zone is in its target window.

### Cutting Technique & Avoiding Mistakes

| Mistake | Cause | Effect on the Stone |
|---|---|---|
| **Scratches** (`"Pressing too hard"`) | Lowering past the comfortable force window (`0.28–0.72` by default) | Scars that facet and lowers cut quality without grinding any faster |
| **Rocking / Rounded Edges** (`"Smoother strokes"`) | Jerking the handle sideways faster than the sweep tolerance | Rounds edges and reduces quality |
| **Flat Spot / Unevenness** | Holding a Cabochon dome (or facet) completely stationary while grinding | Degrades surface evenness (`"flat spot"`) |
| **Overcut** (`"Overcut! Lift away"`) | Grinding a facet deeper than its brass target window | Wastes extra gem size and lowers cut quality |
| **Overheating & Chips** (`"The stone runs hot"`) | Sustained grinding without lifting or cooling; brittle/included stones heat faster | Chips the active face, lowering cut quality and permanently dropping `qualityCap` by `0.03 × severity` per chip |
| **Shattering** (optional config) | Only when `catastrophicGemFailure = true` AND quality falls below half the Ruined threshold with `3+` chips | Destroys the stone into **Gem Grit** (`1–2` pieces), usable to craft Polishing Compound |

- **Changing your mind:** Before your first grind on a plan, selecting a different cut on the specimen rack switches freely. After grinding begins, selecting another cut prompts for confirmation—re-selecting commits to **recutting** from the stone's remaining size and existing damage.
- **Finishing early:** Pulling the release lever before every face reaches its window warns `"Not every face is cut: again to accept a rougher result"`. Confirming a second time outputs the cut stone at reduced quality.
- **Portable progress:** Taking a partially cut stone off the wheel stores its full `CutWork` simulation state inside the stone's NBT. You can store it in a chest and finish it later on any Lapidary Wheel.

---

## The Jeweler's Bench

The Jeweler's Bench is used both to **assemble new jewelry** from blanks and cut gems and to **rework, repair, retighten, refinish, or salvage** finished pieces.

### Bench Layout & Storage

| Area | Capacity | Purpose & Interactions |
|---|---|---|
| **Vise Clamp** | 1 item | Holds a **Blank/Frame** (for assembly), a **Finished Piece** (for rework), or an **Unfinished Jewelry** carrier (unpacks on placement). |
| **Stone Tray** | 8 stacks | Holds **Cut Gems** ready to be seated with tweezers. |
| **Pliers Dock** | 1 pair | Holds **Jeweler's Pliers** or **Fine Pliers**. Required to close, retighten, or open **prong** settings (bezel settings use the bench's built-in pusher). Pliers lose **1 durability** once per setting job at first closure. |
| **Supply Jars** | 3 slots | Real container slots for **Polishing Compound**, **Gunpowder**, or metal **repair materials**. Supports click, right-click split, shift-click, double-click gather, scroll wheel (1 in/out), and drag spread. Items are only consumed on the first stroke of finishing/repairing. |
| **Staging Drawer** | 4 stacks | Loose felt compartments in front of the vise for staging extra stones, blanks, tools, or supplies. Click the brass handle (or press `N`) to open/close; nothing inside is ever auto-consumed. When open, items stand where you place them (scroll turns them); press `N` anytime (open or shut) for a numbered list to move stacks to the bench or your pack. |
| **Design Folio** | Book UI | Press `B` or click the folio to browse designs, search by name/gem/cut/finish (`/` or `Ctrl+F`), filter (`Known`, `Frame`, `Stones`, `★ Starred`), pick a finish, auto-transfer matching stones (`Prepare stones…`), or start a Rework operation. |
| **Travel Pouch** | Action | Click the pouch to pack committed assembly or rework progress into an **Unfinished Jewelry** item so you can carry it away or clear the bench. |

### Assembly Workflow (3 Stages)

1. **Plan & Seat (Reversible):**
   - Place a blank in the clamp, cut stones in the tray, and (for prong designs) pliers in the dock.
   - Open the **Folio** (`B`), choose a design for that blank's form, choose a **Finish**, and click **Use this design**. Tip: use **Prepare stones…** in the folio to pull the exact number of matching cut stones (highest cut quality first, or your preferred slots) from your inventory/drawer into the tray.
   - Pick up the **Tweezers**, click a cut stone in the tray, rotate if desired (`R` or scroll), and release it centered into each socket cup (a faint alignment guide helps center it). Before any prong/bezel is closed, you can still lift stones back out or cancel the plan freely.
2. **Set the Stones (Commits at first closure):**
   - **Prong settings:** Pick up the docked **Pliers**, hover a prong, and press and drag downward (or hold `Space`) to squeeze until it clicks into the green **Secure** band, then release to check. Work **opposite prongs in turn** so the stone stays level.
     - *Overbent prongs:* Squeezing past the secure band overbends the metal and can chip brittle stones. **Right-click** or hold **`Shift` + drag/Space** while gripping an overbent prong to **pry/ease it back** slightly (works once or twice per prong, though prying can mark the metal).
   - **Bezel settings:** Pick up the built-in **Bezel Pusher** (no pliers needed), press the rim inward, and sweep smoothly all the way around every section until every point meets the stone evenly.
   - Use the **Loupe** (`F`) to verify every socket is seated, level, and secure, then press `Enter` (or pick up a finishing tool) to move to Finishing.
3. **Apply Finish:**
   - **Polished** *(1× Polishing Compound in jar)*: Pick up the **Polishing Cloth** and rub in overlapping arcs around the piece until coverage completes.
   - **Burnished** *(no reagent)*: Pick up the **Burnisher** and glide in smooth passes along the frame (`travel` along the ring/band counts—rubbing one single spot never completes).
   - **Antique** *(1× Gunpowder in jar)*: First dab **Patina** all over the piece with the **Patina Brush**; once prompted (`"Now wipe the high points"`), switch to/use the **Polishing Cloth** to wipe the raised edges bright.

Once finishing reaches completion, the finished ring, amulet, bracelet, or circlet rests in the clamp ready to claim!

---

## Comfort & Accessibility Options

All presentation and accessibility settings live in `config/immersive_jewelry-client.toml` (see [Configuration](CONFIGURATION.md)) and take effect immediately—even while focused at a station—with **zero hidden penalty** to item quality:

- **Camera & Motion:** `noZoom` (keeps your normal FOV and skips loupe zoom), `instantTransitions`, `reducedMotion` (disables wheel shake, pulsing highlights, HUD sliding, and slows keyboard handles), `looseItemMotion = CALM`, `workingSide = LEFT` (mirrors the station camera for left-hand preference), and `workLamp` toggle.
- **Controls:** `toggleToolUse` (tap `Space` on/off instead of holding), `stickyDrag` (click once to grab handle/tool, click again to drop), `assistedSweep` (automatic back-and-forth sweep when using `Space`), `pointerSensitivity`, and `targetScale` (up to `2.0×` larger pick zones).
- **Visual & Audio Guidance:** `numericGuide` (shows exact depth/closure/coverage percentages), `workHints`, `visualCues`, `colorblindSafeColors` (blue/orange instead of green/red), `highContrastMinigames`, `timingCueSounds`, and separate `soundCueVolume` / `toolSoundVolume`.
- **Server-Honored Assists:** When `allowAccessibilityAssist = true` on the server, `largerTargets` and `slowerMinigames` gently widen target windows and slow grind/closure rates on the server simulation itself.
