# Commands

Immersive Jewelry registers one server/operator command suite (`/immersivejewelry`) for testing, inspection, design unlocking, and workstation debugging, plus one client-side command (`/jewelryfocus`) for local workstation focus recovery and diagnostics.

---

## Operator Command: `/immersivejewelry`

**Required permission level:** `2` (Game Master / Operator, or enabled Cheats in singleplayer).

| Subcommand | Syntax | Default optional values | What it does |
|---|---|---|---|
| `give` | `/immersivejewelry give <targets> <form> <metal> <gem> [<cut>] [<finish>] [<quality>]` | `<cut>` = gem's preferred cut<br>`<finish>` = `immersive_jewelry:polished`<br>`<quality>` = `0.75` (`0.0`–`1.0`) | Generates finished jewelry with the specified form, metal, gem, cut, finish, and overall quality, and gives it to matching players. |
| `givegem` | `/immersivejewelry givegem <targets> <gem> [<cut>] [<quality>]` | Omit `<cut>` for appraised rough gem<br>`<quality>` = `0.8` (`0.0`–`1.0`) | Gives an appraised `rough_gem` (when `<cut>` is omitted) or a faceted/cut gem (when `<cut>` is provided). |
| `inspect` | `/immersivejewelry inspect` | — | Inspects the item in the caller's main hand (jewelry, metal blank, rough gem, or cut gem) and prints full quality, power, gem, and effect diagnostics. |
| `setquality` | `/immersivejewelry setquality <stage> <value>` | — | Updates a quality stage on the caller's main-hand item. `<stage>` is `smithing`, `cut`, `setting`, or `integrity`; `<value>` is a float from `0.0` to `1.0`. |
| `appraise` | `/immersivejewelry appraise` | — | Converts `1` valid gem source item in the caller's main hand into an appraised `rough_gem`. |
| `listgems` | `/immersivejewelry listgems` | — | Lists all loaded gem definition IDs (both datapack-defined and tag auto-detected gems). |
| `listcuts` | `/immersivejewelry listcuts` | — | Lists all loaded gem cut definition IDs. |
| `reloaddebug` | `/immersivejewelry reloaddebug` | — | Rebuilds server jewelry definitions, invalidates cached `JewelryWearers` state, and sends `SyncDefinitionsPacket` to all connected clients. |
| `sessions` | `/immersivejewelry sessions` | — | Prints active workstation leases (`WorkSessionManager`), expected next step, input batch contents, and Jeweler's Bench jar/drawer counts plus last command. |
| `worn` | `/immersivejewelry worn <target>` | — | Refreshes and prints `<target>`'s equipped jewelry slots and active piece count. |
| `learn` | `/immersivejewelry learn <targets> all`<br>`/immersivejewelry learn <targets> <design>` | — | Unlocks either every jewelry design or a specific design recipe ID for `<targets>` (used when `requireDesignSketches = true`). |

### Examples

Give yourself an emerald-cut emerald gold ring at `0.90` quality:
```text
/immersivejewelry give @s immersive_jewelry:ring forge:gold minecraft:emerald immersive_jewelry:emerald immersive_jewelry:polished 0.90
```

Give a player an appraised rough ruby and a cabochon cut at `0.85` quality:
```text
/immersivejewelry givegem @p minecraft:diamond
/immersivejewelry givegem @p minecraft:diamond immersive_jewelry:cabochon 0.85
```

Adjust setting quality on a held piece and inspect the resulting values:
```text
/immersivejewelry setquality setting 0.95
/immersivejewelry inspect
```

Unlock all craftable jewelry designs for everyone online:
```text
/immersivejewelry learn @a all
```

---

## Client Command: `/jewelryfocus`

**Required permission level:** None (runs locally on the client; no operator permissions required).

| Syntax | What it does |
|---|---|
| `/jewelryfocus` | Prints `SceneLoader` readiness for `immersive_jewelry:lapidary_wheel` and `immersive_jewelry:jewelers_bench`, along with `FocusController.status()`. |
| `/jewelryfocus leave` | Exits the current local workstation camera focus immediately if a player appears stuck in station view. |
