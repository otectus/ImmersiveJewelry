# FAQ & Troubleshooting

Answers to common gameplay questions, workstation controls, multiplayer lease behavior, version upgrades, and what to attach to a bug report.

---

## Gameplay & Progression

### Do I need Immersive Smithing to play?
No. By default (`enableImmersiveSmithingIntegration = true`, `requireImmersiveSmithing = false`, `enableFallbackBlankRecipes = true` in `config/immersive_jewelry-common.toml`), Immersive Jewelry works either way:
- **With Immersive Smithing:** You smith metal jewelry blanks at the Smith's Forge, carrying your forging quality into the finished piece.
- **Without Immersive Smithing:** You can craft fallback metal blanks on a crafting table at a fixed baseline smithing quality (`fallbackSmithingQuality`, default `0.45`).

Server owners or pack authors who want to enforce forged blanks can set `requireImmersiveSmithing = true`. See [Configuration](CONFIGURATION.md) for details.

### Do I need Curios to wear jewelry?
No. Under `[equipment]` in `config/immersive_jewelry-common.toml`, `equipmentSystem` defaults to `AUTO`:
- When **Curios** is installed, Immersive Jewelry registers and uses Curios slots (`ring` x2, `necklace` x1, `bracelet` x1, `head` x1, plus compatibility with Curios `charm` for amulets).
- When **Curios** is absent, Immersive Jewelry automatically switches to built-in accessory slots configured by `maxRingSlots` (`2`), `maxAmuletSlots` (`1`), `maxBraceletSlots` (`1`), and `maxCircletSlots` (`1`).

### Why aren't my jewelry effects working?
Check the following in order:
1. **Cosmetic slot:** Items placed in a Curios **cosmetic** slot never grant active effects.
2. **Broken gem or depleted integrity:** When `enableJewelryWear` or `enableGemDamage` is enabled (both default `true`), severe hits can wear down integrity and leave stones `scratched`, `chipped`, or `fractured`. Inspect the item tooltip, repair the frame at the Jeweler's Bench, or remove and recut a damaged stone on the Lapidary Wheel.
3. **Trigger conditions:** Many trait expressions depend on situational conditions (such as darkness, water, sprinting, low health, sunlight, Nether, underground, rain, or sneaking). See [Jewelry, Designs, & Effects](JEWELRY_AND_EFFECTS.md).
4. **Server multiplier:** Check `jewelryPowerMultiplier` in `<world>/serverconfig/immersive_jewelry-server.toml` (default `1.0`).

### Why can't I place a gem onto the Lapidary Wheel?
Placing any recognized raw gem source item (or an already-appraised Rough Gem or Cut Gem) directly onto an empty Lapidary Wheel **auto-appraises raw sources on mount** (rolling size, clarity, and luster once). Placement is refused only if the item is unrecognized (for example, excluded by `autoDetectExclusions` or missing a gem definition), if the wheel already holds a stone, or if swapping a lap while the lap is busy in active contact.

### Why doesn't a modded gem work automatically?
With `[gems] autoDetectGemTags = true` in `config/immersive_jewelry-common.toml`, Immersive Jewelry scans common gem tags while skipping anything matching `autoDetectExclusions` (default: `["prismarine", "coal", "charcoal", "redstone", "glowstone", "experience"]`). If a modded gem uses a non-standard tag or was excluded, pack makers can add a JSON file under `data/<namespace>/immersive_jewelry/gems/<id>.json`. See [Pack Authors](PACK_AUTHORS.md).

### Can cutting a gem destroy it completely?
Not with default settings. `catastrophicGemFailure` in `<world>/serverconfig/immersive_jewelry-server.toml` defaults to `false`. Only if a pack or server enables `catastrophicGemFailure = true` can excessive mistakes ruin the stone (scaled by `gemFailureSeverity`, default `1.0`).

### How do I unlock locked jewelry designs?
When `[progression] requireDesignSketches = true` (default), locked designs require finding design sketches in treasure chests (controlled by `enableGemLoot` and `gemLootChanceMultiplier`). In creative testing or server events, operators can unlock designs with `/immersivejewelry learn <targets> all` or `/immersivejewelry learn <targets> <design>`.

---

## Workstations, Camera & Controls

### I feel stuck in a workstation camera view. How do I leave?
Run the client command:
```text
/jewelryfocus leave
```
You can also run `/jewelryfocus` to check whether both station scenes are loaded and print the current focus status. Walking beyond `maxStationDistance` (`6.0` blocks by default) also ends the server session and returns any cursor-held item to your inventory.

### Can I turn off camera zoom, screen shake, or floating hands?
Yes. In `config/immersive_jewelry-client.toml`:
- Set `noZoom = true` and `instantTransitions = true` under `[workstation]` to prevent camera zoom and smooth transitions.
- Set `reducedMotion = true` and `minigameScreenShake = 0.0` under `[accessibility]`, plus `looseItemMotion = "CALM"` under `[workstation]` and `bodyAnimation = "REDUCED"` or `"OFF"` under `[presentation]`.
- Set `workstationHands = false` (or adjust `workstationArmOpacity`, default `0.45`) under `[workstation]` to hide or fade the floating arms.
- Client config changes apply immediately without restarting the game.

### How can I make station minigames easier to see or operate?
Under `[accessibility]` and `[workstation]` in `config/immersive_jewelry-client.toml`:
- `largerTargets = true` requests wider depth windows and a wider secure band, and `slowerMinigames = true` requests a gentler work rate (when server `allowAccessibilityAssist = true`); `targetScale` (`0.75` to `2.0`, default `1.0`) scales interactive target pick zones (while `minAssistDifficulty`, default `0.5`, bounds difficulty relief granted by other mods via `IJewelryAssistSource`).
- `assistedSweep = true` makes keyboard grinding sweep the stone across the lap automatically while contact is held.
- `toggleToolUse = true` toggles **keyboard** tool use instead of holding the key; `stickyDrag = true` lets one click pick up a handle or tool and the next click put it down instead of holding the mouse button.
- `colorblindSafeColors = true`, `highContrastMinigames = true`, `numericGuide = true`, and `timingCueSounds = true` add non-color indicators and audio cues.

---

## Multiplayer, Compatibility & Upgrades

### Why does a station stop or deny access in multiplayer?
Only **one player at a time** can lease a given Lapidary Wheel or Jeweler's Bench:
- The server tracks active leases via `WorkSessionManager`.
- Twice per second, the server verifies the player is still within `maxStationDistance` (`6.0` blocks default, configurable from `2.0` to `32.0`).
- During active tool contact, the client sends periodic heartbeats; if silent longer than `400ms` plus server latency compensation, tool contact stops cleanly.
- If high network latency causes interrupted cuts or settings, server admins can raise `timingToleranceMs` (default `120`) and `maxLatencyCompensationMs` (default `400`) in `immersive_jewelry-server.toml`, or inspect active leases with `/immersivejewelry sessions`.

### Why do clients get kicked or fail to sync on join?
Client and server must run matching Immersive Jewelry versions sharing network protocol version **`7`** (`ModNetwork.VERSION = "7"`). Make sure both client and server are on the same release and neither side removed required dependencies (Patchouli and GeckoLib).

### What changed when upgrading from 1.3.x to 1.4.0?
- **No Diegesis dependency (since 1.3.2):** Diegesis was removed; workstation scenes run on Immersive Jewelry's own scene engine and protocol version bumped to `7`.
- **Resource pack texture layout (1.4.0):** Legacy `1.3.x` textures (`wheel_*` except active `block/wheel_water.png`, `bench_*`, `tool_materials`, `workstation_plain`, `textures/rig/*`) were consolidated into atlases and dedicated sheets (`station_lapidary_wheel.png`, `station_jewelers_bench.png`, `bench_tools_sheet.png`, `bench_tools_fine_sheet.png`, `jewelry_common.png`, `workshop_hud.png`, etc.). Resource packs built for `1.3.x` must be updated to `1.4.0` paths. See [Pack Authors](PACK_AUTHORS.md).

### Can I upgrade a world from Jewelcraft Reforged (`jewelcraft`)?
Yes, with `[migration] enableLegacyConversion = true` (default) in `config/immersive_jewelry-common.toml`. Immersive Jewelry remaps `jewelcraft:material_{ring,amulet,bracelet,circlet}` items, `jewelcraft:jeweler_bench` blocks/items/POIs, `jewelcraft:jeweler` villagers, and `jewelcraft:jewelry_box` (`minecraft:chest`), and automatically converts legacy `JewelcraftMaterials` NBT (`0.65` quality, round cut, polished finish) while preserving original legacy data. Always back up your world before migrating.

### Why do some modded Immersive Smithing blank metals work at the forge but not appear in JEI?
With Immersive Smithing `1.0.0`, programmatic `ISmithingRecipeProvider` recipes registered by Immersive Jewelry work normally when smithing at the Smith's Forge, while Immersive Smithing `1.0.0`'s `SmithingData.rebuild` omits provider recipes from `RecipeManager` (so JEI only displays the 17 datapack-defined blank smithing recipes). See [Compatibility](COMPATIBILITY.md) for details.

---

## Reporting a Bug

When filing an issue, include the following so it can be reproduced cleanly:
1. **Versions:** Minecraft (`1.20.1`), Forge version, Immersive Jewelry version, and versions of installed companion mods (Patchouli, GeckoLib, Curios, Immersive Smithing, JEI, Ponder, Flywheel, playerAnimator, Jade).
2. **Environment:** Singleplayer or dedicated server, and whether a datapack or resource pack overrides `immersive_jewelry` files.
3. **Config changes:** Any modified values in `immersive_jewelry-common.toml`, `immersive_jewelry-server.toml`, or `immersive_jewelry-client.toml`.
4. **Reproduction steps & diagnostics:** Exact steps to trigger the issue, the output of `/immersivejewelry inspect` (for item issues) or `/immersivejewelry sessions` + `/jewelryfocus` (for workstation issues), and `logs/latest.log`.
