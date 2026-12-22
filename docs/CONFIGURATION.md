# Configuration

Immersive Jewelry uses three standard Forge TOML configuration files. Two live in your global `config/` folder and one is stored per world in `<world>/serverconfig/`.

| File | Location | Scope & sync | When changes apply |
|---|---|---|---|
| **Common config** | `config/immersive_jewelry-common.toml` | Gameplay rules, recipe conditions, integrations, gem detection, migration. Shared server/pack defaults. | Recipe conditions apply at data/pack load; equipment & gem detection rebuild on startup and `/reload`. |
| **Server config** | `<world>/serverconfig/immersive_jewelry-server.toml` | Difficulty, quality formulas, effect power, wear, slots, and progression. Automatically synced from server to clients on join. | Immediate on save / reload in running worlds. Copy to `defaultconfigs/immersive_jewelry-server.toml` so new worlds inherit your settings. |
| **Client config** | `config/immersive_jewelry-client.toml` | Accessibility, camera/motion, workstation comfort, particles, worn rendering, and tooltips. Local to your client only. | Applies immediately, including inside open workstation scenes. |

> [!TIP]
> For modpacks and dedicated servers that generate fresh worlds, copy your tuned `<world>/serverconfig/immersive_jewelry-server.toml` into `<instance>/defaultconfigs/immersive_jewelry-server.toml`. Forge automatically copies files from `defaultconfigs/` into every new world's `serverconfig/`.

---

## Common Config (`immersive_jewelry-common.toml`)

### `[immersiveSmithing]`

| Key | Type & range | Default | Effect |
|---|---|---|---|
| `enableImmersiveSmithingIntegration` | Boolean | `true` | Enables smithing jewelry blanks at Immersive Smithing's Smith's Forge when Immersive Smithing is installed. |
| `requireImmersiveSmithing` | Boolean | `false` | When `true`, forces blanks to be smithed via Immersive Smithing (disables non-smithing paths when enforcing smithing progression). |
| `enableFallbackBlankRecipes` | Boolean | `true` | Enables the crafting-table fallback blank recipes when Immersive Smithing is not required. |
| `fallbackSmithingQuality` | Double (`0.0`–`1.0`) | `0.45` | Fixed smithing quality assigned to crafting-table fallback blanks (also used as the forge quality floor for fallback craft paths). |
| `metalBlacklist` | String list | `["forge:lead", "forge:uranium"]` | Immersive Smithing metal family IDs excluded from jewelry blank generation/integration. |

### `[equipment]`

| Key | Type & range | Default | Effect |
|---|---|---|---|
| `equipmentSystem` | Enum (`AUTO`, `CURIOS`, `BUILTIN`) | `AUTO` | Controls which wearable slot backend is active. `AUTO` uses Curios if installed and falls back to built-in slots otherwise; `CURIOS` forces Curios; `BUILTIN` forces Immersive Jewelry's own slots. |

### `[gems]`

| Key | Type & range | Default | Effect |
|---|---|---|---|
| `autoDetectGemTags` | Boolean | `true` | Automatically generates gem definitions for compatible Forge gem tags (`forge:gems/...`) not explicitly defined via JSON. |
| `autoDetectExclusions` | String list | `["prismarine", "coal", "charcoal", "redstone", "glowstone", "experience"]` | Path/name fragments skipped by tag auto-detection so non-jewelry materials are not treated as cuttable gems. |

### `[migration]`

| Key | Type & range | Default | Effect |
|---|---|---|---|
| `enableLegacyConversion` | Boolean | `true` | Enables automatic remapping and NBT migration of worlds and items upgraded from **Jewelcraft Reforged** (`jewelcraft`). |

### `[debug]`

| Key | Type & range | Default | Effect |
|---|---|---|---|
| `debugLogging` | Boolean | `false` | Enables verbose diagnostic logging for definitions, workstation state, and effect evaluation. |

---

## Server Config (`immersive_jewelry-server.toml`)

Synced automatically from server to client on player join.

### `[minigames]`

| Key | Type & range | Default | Effect |
|---|---|---|---|
| `gemCuttingDifficultyMultiplier` | Double (`0.25`–`4.0`) | `1.0` | Global multiplier applied to Lapidary Wheel cutting challenge difficulty. |
| `stoneSettingDifficultyMultiplier` | Double (`0.25`–`4.0`) | `1.0` | Global multiplier applied to Jeweler's Bench setting and finishing difficulty. |
| `allowAccessibilityAssist` | Boolean | `true` | Honors client accessibility options (`largerTargets` and `slowerMinigames`): wider work windows and a gentler work rate. |
| `minAssistDifficulty` | Double (`0.25`–`1.0`) | `0.5` | Floor on the difficulty relief other mods may grant a player at the wheel and bench (`IJewelryAssistSource`). `1.0` refuses all assistance; `0.5` allows difficulty to be halved. |
| `timingToleranceMs` | Integer (`0`–`2000`) | `120` | Timing forgiveness window (milliseconds) for server-side validation of client actions. |
| `maxLatencyCompensationMs` | Integer (`0`–`5000`) | `400` | Maximum network latency allowance (milliseconds) added to the workstation heartbeat contact window (`400ms + latencyAllowance`). |
| `maxStationDistance` | Double (`2.0`–`32.0`) | `6.0` | Maximum player distance in blocks from a leased workstation before the server closes the session automatically (checked twice per second). |

### `[quality]`

| Key | Type & range | Default | Effect |
|---|---|---|---|
| `catastrophicGemFailure` | Boolean | `false` | When `true`, severe mistakes during gem cutting can destroy the gem instead of only penalizing quality/size. |
| `gemFailureSeverity` | Double (`0.0`–`3.0`) | `1.0` | Multiplier for cutting/setting mistake penalties (and failure severity when enabled). |
| `cutGradeThresholds` | Float list (5 values, `0.0`–`1.0`) | `[0.20, 0.40, 0.60, 0.78, 0.92]` | Five minimum score thresholds dividing the quality/cut bands from lowest to masterwork. |
| `workmanshipWeightSmithing` | Double (`0.0`–`1.0`) | `0.35` | Weight of blank smithing quality in overall jewelry workmanship. |
| `workmanshipWeightCut` | Double (`0.0`–`1.0`) | `0.35` | Weight of average cut gem quality in overall jewelry workmanship. |
| `workmanshipWeightSetting` | Double (`0.0`–`1.0`) | `0.30` | Weight of stone-setting quality in overall jewelry workmanship. |

### `[effects]`

| Key | Type & range | Default | Effect |
|---|---|---|---|
| `jewelryPowerMultiplier` | Double (`0.0`–`10.0`) | `1.0` | Global multiplier scaling final active power of worn jewelry effects. |
| `maxRingSlots` | Integer (`0`–`16`) | `2` | Maximum active rings (used by built-in equipment slots and active slot limits). |
| `maxAmuletSlots` | Integer (`0`–`16`) | `1` | Maximum active amulets/necklaces. |
| `maxBraceletSlots` | Integer (`0`–`16`) | `1` | Maximum active bracelets. |
| `maxCircletSlots` | Integer (`0`–`16`) | `1` | Maximum active circlets/headpieces. |

### `[wear]`

| Key | Type & range | Default | Effect |
|---|---|---|---|
| `enableJewelryWear` | Boolean | `true` | Enables integrity loss on worn jewelry when taking severe hits. |
| `enableGemDamage` | Boolean | `true` | Enables progressive gem damage states (`scratched`, `chipped`, `fractured`) on very worn jewelry under severe hits. |
| `severeHitFraction` | Double (`0.05`–`1.0`) | `0.35` | Fraction of player max health a single incoming hit must reach to count as a severe hit causing wear/gem damage. |
| `wearPerSevereHit` | Double (`0.0`–`1.0`) | `0.02` | Base integrity lost per severe hit when wear triggers. |
| `reworkIntegrityCost` | Double (`0.0`–`1.0`) | `0.08` | Integrity penalty applied each time an existing piece is reworked/re-set. |
| `repairAmount` | Double (`0.01`–`1.0`) | `0.3` | Base integrity restored per repair pass at the Jeweler's Bench. |

### `[display]`

| Key | Type & range | Default | Effect |
|---|---|---|---|
| `showNumericQuality` | Boolean | `true` | Controls whether exact numeric quality/percentage details appear on jewelry and gem tooltips. |

### `[progression]`

| Key | Type & range | Default | Effect |
|---|---|---|---|
| `requireDesignSketches` | Boolean | `true` | When `true`, designs flagged `"sketch": true` must be unlocked via chest sketch items or `/immersivejewelry learn` before crafting. |
| `enableVillagerJeweler` | Boolean | `true` | Enables the Jeweler villager profession (uses the Jeweler's Bench POI). |
| `villagerMaxWorkmanship` | Double (`0.0`–`1.0`) | `0.78` | Upper workmanship cap on finished jewelry sold by Jeweler villagers. |
| `enableGemLoot` | Boolean | `true` | Enables the `immersive_jewelry:treasure_gems` global loot modifier in structure treasure chests. |
| `gemLootChanceMultiplier` | Double (`0.0`–`10.0`) | `1.0` | Multiplier applied to treasure loot gem/sketch roll chances. |
| `cuttingExperience` | Integer (`0`–`100`) | `3` | Base XP awarded when completing a gem cut on the Lapidary Wheel. |
| `settingExperience` | Integer (`0`–`100`) | `5` | Base XP awarded when completing stone setting/finishing on the Jeweler's Bench. |

---

## Client Config (`immersive_jewelry-client.toml`)

Local to your Minecraft client; takes effect immediately.

### `[accessibility]`

| Key | Type & range | Default | Effect |
|---|---|---|---|
| `minigameScreenShake` | Double (`0.0`–`1.0`) | `1.0` | Scales camera shake intensity during workstation feedback and slip events. Set `0.0` to disable shake. |
| `reducedMotion` | Boolean | `false` | Reduces sweeping motion, pulsing, and animated camera movements. |
| `largerTargets` | Boolean | `false` | Asks the server for wider depth windows and a wider secure band at the workstations (when the server allows assists; applies to work planned from then on). |
| `slowerMinigames` | Boolean | `false` | Requests slower workstation timing pacing (subject to server `allowAccessibilityAssist` and `minAssistDifficulty`). |
| `colorblindSafeColors` | Boolean | `false` | Switches cue and band indicators to a colorblind-safe palette. |
| `highContrastMinigames` | Boolean | `false` | Increases indicator contrast against station surfaces. |
| `timingCueSounds` | Boolean | `true` | Enables distinct audio cues for timing, facet contact, and sweet-spot feedback. |
| `soundCueVolume` | Double (`0.0`–`1.0`) | `0.8` | Volume multiplier for accessibility timing cue sounds. |
| `feedbackLabelMs` | Integer (`500`–`10000`) | `2500` | How long (in milliseconds) feedback callout labels remain visible. |
| `stationNotices` | Boolean | `true` | Shows brief contextual workstation guidance notices. |
| `noticeSeconds` | Integer (`2`–`60`) | `8` | Duration (in seconds) before workstation notices fade out. |

### `[workstation]`

| Key | Type & range | Default | Effect |
|---|---|---|---|
| `noZoom` | Boolean | `false` | Keeps the camera out instead of zooming cleanly into the station workspace. |
| `instantTransitions` | Boolean | `false` | Snaps directly into and out of station camera focus with zero transition ease. |
| `workstationHands` | Boolean | `true` | Renders first-person workstation hands gripping and guiding tools/stones. |
| `workstationArmOpacity` | Double (`0.0`–`1.0`) | `0.45` | Opacity of rendered workstation arms so they do not obscure fine work. |
| `toggleToolUse` | Boolean | `false` | Tool use with the keyboard key toggles instead of being held. |
| `stickyDrag` | Boolean | `false` | A click picks up a handle or tool and the next click puts it down, instead of holding the mouse button. |
| `pointerSensitivity` | Double (`0.25`–`4.0`) | `1.0` | Scales pointer speed within focused workstation scenes. |
| `targetScale` | Double (`0.75`–`2.0`) | `1.0` | Multiplier for hotspot and guide sizes on the wheel and bench. |
| `numericGuide` | Boolean | `false` | Displays numeric guidance metrics alongside visual indicators. |
| `workHints` | Boolean | `true` | Displays next-step tool and socket hints on active workstations. |
| `visualCues` | Boolean | `true` | Displays visual rings, contact highlights, and sheen indicators. |
| `toolSoundVolume` | Double (`0.0`–`1.0`) | `1.0` | Volume multiplier for station grinding, setting, and finishing sounds. |
| `gemTranslucency` | Boolean | `false` | Enables enhanced translucent depth rendering for faceted transparent gems. |
| `assistedSweep` | Boolean | `true` | Keyboard grinding sweeps the stone across the lap by itself while contact is held. |
| `drawerShowsEverything` | Boolean | `false` | The inventory drawer at a station lists every stack you carry (off: only stacks that station can use). |
| `folioFavorites` | String list | `[]` | Saved favorite design recipe IDs pinned in the Jeweler's Folio search overlay. |
| `workingSide` | Enum (`RIGHT`, `LEFT`) | `RIGHT` | Flips dominant working hand / side layout in focused bench/wheel scenes. |
| `looseItemMotion` | Enum (`AUTO`, `NATURAL`, `CALM`) | `AUTO` | Controls subtle idle/tray motion of loose stones and tools (`AUTO` follows `reducedMotion`). |
| `workLamp` | Boolean | `true` | Enables warm work-lamp illumination over the bench workspace. |

### `[visuals]`

| Key | Type & range | Default | Effect |
|---|---|---|---|
| `particleDensity` | Double (`0.0`–`2.0`) | `1.0` | Scales workstation dust, spark, water mist, and gem sparkle particle density. |
| `gemSparkleIntensity` | Double (`0.0`–`1.0`) | `1.0` | Scales glint and sparkle effect intensity on gems and finished pieces. |
| `enableWorkstationAnimations` | Boolean | `true` | Enables GeckoLib animated wheel rotation, water/splash motion, and bench tool motion. |

### `[presentation]`

| Key | Type & range | Default | Effect |
|---|---|---|---|
| `bodyAnimation` | Enum (`FULL`, `REDUCED`, `OFF`) | `FULL` | Controls optional **playerAnimator** body poses while seated/standing at stations (`FULL`, `REDUCED`, or `OFF`). |
| `reducedTutorialMotion` | Boolean | `false` | Reduces animated movement in Ponder tutorial scenes and motion callouts. |
| `showWornJewelry` | Boolean | `true` | Master toggle for rendering worn jewelry layers on players. |
| `showWornRings` | Boolean | `true` | Renders equipped rings on player hands/models. |
| `showWornAmulets` | Boolean | `true` | Renders equipped amulets/necklaces on player chests. |
| `showWornBracelets` | Boolean | `true` | Renders equipped bracelets on player wrists/arms. |
| `showWornCirclets` | Boolean | `true` | Renders equipped circlets on player heads. |

### `[interface]`

| Key | Type & range | Default | Effect |
|---|---|---|---|
| `showAdvancedTooltips` | Boolean | `true` | Displays full breakdown tooltips (component qualities, finish modifiers, integrity, traits, and gem wear). |
| `showGemSourceHints` | Boolean | `true` | Adds helpful appraisal/cutting hints onto raw gem sources and rough gems. |
| `showInventoryButton` | Boolean | `true` | Shows the jewelry-slots button on the inventory screen (built-in slots only). |
