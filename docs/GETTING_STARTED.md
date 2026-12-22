# Getting Started

**Jewelry is made, not crafted.** Immersive Jewelry replaces crafting-table jewelry with hands-on lapidary and bench work in the world. Cut rough stones on the **Lapidary Wheel**, forge or craft a metal blank, seat and secure the stones by hand at the **Jeweler's Bench**, and apply a finish. Every ring, amulet, bracelet, and circlet draws its identity, strength, and behavior from its gemstone, cut, form, metal, finish, and your craftsmanship.

Immersive Jewelry is the reworked successor to **Jewelcraft Reforged** (`jewelcraft`), with automatic migration for existing worlds.

## Requirements

| Mod / Dependency | Version (`1.20.1`) | Side | Required? | Notes |
|---|---|---|---|---|
| Minecraft | `1.20.1` (`[1.20.1,1.20.2)`) | Both | Required | — |
| Minecraft Forge | `47.4.23` (`[47,)`) | Both | Required | Java 17 |
| Patchouli | `1.20.1-85-FORGE` (`[1.20.1-85-FORGE,1.20.1-86)`) | Both | **Required** | Powers the in-game *Jeweler's Handbook* with live server data cards |
| GeckoLib 4 | `4.8.4` (`[4.8.4,4.9)`) | Both | **Required** | Animates the Lapidary Wheel, Jeweler's Bench vise, and bench tools |
| Immersive Smithing | `1.0.0` (`[1.0,)`) | Both | Optional | When installed, blanks are forged on the Smith's Forge and Anvil and keep their metalwork score; otherwise crafting-table fallbacks apply |
| Curios API | `5.14.1+1.20.1` (`[5.4,)`) | Both | Optional | Uses Curios' `ring` (×2), `necklace`, `bracelet`, and `head` slots; without it, Immersive Jewelry provides 5 built-in jewelry slots |
| JEI (Just Enough Items) | `15.20.0.135` (`[15.0,)`) | Both (UI client) | Optional | Adds *Gem Cutting*, *Jewelry Design*, *Finishing*, and *Reworking* categories plus in-station cursor lookups |
| Ponder | `1.0.91` (`[1.0.91,1.1)`) | Client | Optional | Enables 34 interactive 3D demonstrations from the handbook's **Watch** buttons (requires Flywheel) |
| Flywheel | `1.0.5` (`[1.0.5,2.0)`) | Client | Optional | Required only when Ponder is installed |
| playerAnimator | `1.0.2-rc1+1.20` (`[1.0.2-rc1,1.0.3)`) | Client | Optional | Animates jewelers' third-person body poses while working at stations |
| Jade | `11.13` (tested) | Client | Optional | Displays live stone, lap, stage, progress, and operator overlays on stations |

> [!NOTE]
> If Ponder or playerAnimator is omitted on the client, all gameplay works identically—only the handbook's **Watch** demonstration buttons are disabled and third-person body poses are skipped.

## Keybinds & Core Controls

Every action at a workstation works with the mouse and also has a rebindable keyboard control under **Controls → Immersive Jewelry**.

![Setting cut gemstones into delicate metal prongs clamped on the Jeweler's Bench](/screenshots/docs/immersive-jewelry/jewelers-bench-stone-setting.webp "Inspect prongs, seat stones, and crimp bezels interactively on the Jeweler's Bench clamp.")

| Key (Default) | Name | Where it works | Effect |
|---|---|---|---|
| `H` | Jeweler's Handbook / help | Anywhere | Opens the *Jeweler's Handbook*. Hovering an item opens its entry; at a station, tap for the current step's page or hold (~0.6s) to play its Ponder demonstration |
| `J` | Jewelry Slots | In-game (built-in slots only) | Opens the 5-slot Jewelry screen when Curios is absent or `equipmentSystem = BUILTIN` |
| `Space` | Apply the tool | Focused at a station | Lowers/presses the quill on the wheel (with optional auto-sweep) or squeezes pliers / pushes bezel / rubs finishing tool on the bench |
| `Arrow Keys` | Raise / Lower / Left / Right | Focused at a station | Moves the quill handle, adjusts tool pressure, or sweeps across the piece |
| `X` / `Z` | Next / Previous | Focused at a station | Turns the wheel's index collar to the next/previous face, or cycles target stone/prong on the bench |
| `C` / `V` | Fine trim up / down | Focused at the wheel | Trims the index collar alignment when faces run wide |
| `T` | Pick up a tool / plan | Focused at a station | Cycles available cut plans on the wheel or cycles tools on the bench |
| `R` | Turn the held stone | Focused at a station | Rotates a cut stone held in tweezers on the bench (or cycles cut plan on the wheel) |
| `F` | Inspect with the loupe | Focused at a station | Glances through the loupe and displays detailed facet/prong/surface notes |
| `G` | Cool the stone | Focused at the wheel | Dips the stone in the ceramic cooling cup |
| `B` | Design folio | Focused at the bench | Opens or closes the Design & Rework Folio |
| `N` | Staging drawer (list) | Focused at the bench | Opens the 4-slot staging drawer overlay |
| `Enter` | Confirm | Focused at a station | Pulls the wheel's release lever, seats a stone, finishes setting, or lifts an opened stone during removal |
| `Esc` | Leave station | Focused at a station | Releases tools cleanly and returns the camera to normal (your work stays saved on the station) |

## Your First 10 Minutes

Follow this route to make your first finished ring from scratch:

![Warm oak jeweler workshop holding Lapidary Wheel, Jeweler's Bench, anvil, and supply jars](/screenshots/docs/immersive-jewelry/jewelers-workshop-overview.webp "A jeweler's workshop pairing the Lapidary Wheel for cutting gems with the Jeweler's Bench.")

1. **Gather basic materials and a gemstone.** Mine **diamonds**, **emeralds**, **lapis lazuli**, **nether quartz**, or **amethyst shards**—or loot rough **rubies**, **sapphires**, **topaz**, or **onyx** from dungeon, temple, or buried treasure chests. Craft a **Jeweler's Handbook** (`Book + Amethyst Shard`) anytime to view live server data in-game.
2. **Craft your two workstations and starting tools.** Craft a **Lapidary Wheel**, a **Jeweler's Bench**, **Jeweler's Pliers**, and **Polishing Compound** (and optionally an **Emery Lap** for faster, steadier grinding). See [Workstations](WORKSTATIONS.md) for the exact crafting grids.
3. **Mount and cut your gemstone on the Lapidary Wheel.**
   - Right-click the wheel while holding an **Emery Lap** (optional) to fit it onto the spindle.
   - Right-click the wheel holding a gemstone (e.g. a **Diamond** or **Amethyst Shard**) to mount it—this appraises its **size**, **clarity**, and **luster** permanently.
   - Right-click the wheel with an **empty hand** to step up to the station.
   - Click a specimen cut on the rack (start with **Round Cut** for 6 balanced facets).
   - Grab the quill handle (or hold `Space`) to lower the stone onto the turning lap and sweep smoothly side to side. When a face approaches its brass depth line, lift off, turn the index collar (`X` or click/scroll the collar) to the next face, and repeat. If the stone gets hot, pause or dip it in the cooling cup (`G`).
   - Once all faces reach their window, pull the release lever (`Enter`) to collect your **Cut Stone**.
4. **Prepare a metal blank.**
   - *With Immersive Smithing installed:* Heat ingots (4 metal units for a ring blank) in the **Smith's Forge** and shape the blank on the **Smith's Anvil** using the small workpiece pattern, then quench it.
   - *Without Immersive Smithing:* Craft a **Ring Blank** at a crafting table using 4 gold/iron/silver/etc. nuggets in a diamond ring pattern (or 3 copper ingots in a V).
5. **Assemble and polish at the Jeweler's Bench.**
   - Right-click the bench with your **Ring Blank** (goes into the vise clamp), your **Cut Stone** (goes into the stone tray), **Jeweler's Pliers** (goes into the pliers dock), and **Polishing Compound** (goes into a supply jar).
   - Right-click the bench with an **empty hand** to sit down.
   - Open the **Design Folio** (`B`), choose **Solitaire Ring** (known by default) and **Polished** finish, and click **Use this design**.
   - Pick up the **Tweezers**, click your stone in the tray, and release it centered in the ring's socket cup.
   - Pick up the **Pliers** from the dock, grip each of the 4 prongs in opposite pairs, and squeeze gently until the prong turns green/meets the stone (`Secure`)—stop before pushing past into `Overbent`. Press `Enter` once all stones are secured.
   - Pick up the **Polishing Cloth** and rub evenly across the ring until polishing reaches completion (`Polished` uses 1 Polishing Compound from the jar on the first stroke).
6. **Collect and equip your ring.** Click the finished ring in the clamp (or sneak-right-click the bench with an empty hand outside the station), then equip it in your **Curios** ring slot or press `J` (or click the ring button in your inventory) to open the **Built-in Jewelry Slots**.

## Helpful Tips

- **One-click rule at stations:** Walking up and right-clicking a station with an item the station accepts places that item; sneak-right-clicking with an empty main hand takes items back; right-clicking with an empty hand (or an item the station does not currently take) focuses the station.
- **No timers or penalties for pausing:** Both workstations only advance while you actively move a tool. Press `Esc` or `H` at any time—partially cut stones keep their progress in item NBT, and the bench can pack in-progress work into an **Unfinished Jewelry** item via the pouch.
- **Hold `Shift` on items:** With default server and client settings, holding `Shift` over a gem, blank, or finished piece reveals exact percentages for metalwork, cut quality, setting quality, workmanship, integrity, and effect power.
