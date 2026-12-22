# Visual verification for 1.4.1

The starting revision was `c5e11fcd3f9639159fc355d5077b77ae04bc4bfa` with local 1.4.0 work and a separate NeoForge project already present. The original captures use that working tree. The local evidence directory is `visual-qa/` at the repository root. It is excluded from Git and from both production JARs. Compare `status-before` and `status-after` when reviewing changes against the starting checkout.

## Export checks

Run the following from the Forge root. The NeoForge validator also uses the shared authoring sources in the parent directory. Python 3 and Pillow are required for the visual comparisons. The Gradle `check` task on each loader runs the validator via `lintArt`.

```bash
python3 -B tools/validate_visuals.py
(cd neoforge-1.21.1 && python3 -B ../tools/validate_visuals.py)
python3 -B tools/generate_textures.py --preview visual-qa/sprites.png --showcase visual-qa/materials.png
python3 -B tools/generate_sounds.py --check
```

Both visual comparisons passed. The logs are `validation.log` and `validation-neo.log`. Each project has 38 station exports, 235 generated resources, 252 item and slot textures, 16 particle frames, two profession overlays, a worn mask, 38 body clips, three tutorial structures and 61 handbook files. The 7,344 one-stone compositions exercise the material and mask matrix independently of recipe validity. `sprites.png` is at native resolution.

The sound comparison is independent. The specification recorded 12 of 35 matching in its audit environment. This machine reproduced 0 of 35 both before and after the work on each loader. `sha256sum -c visual-qa/audio` verified all 70 retained OGG files. Do not regenerate them as part of a visual export. Both local static checks reported zero errors and zero warnings. The 31 notes concern item model variants.

## Loader matrix

Run Forge with Java 17 from the root and NeoForge with Java 21 from `neoforge-1.21.1/`. Use a fresh absolute path for each client run. Keep the screenshots, latest log and JSON report together. A successful client requires both a successful process exit and `pass: true` in `smoketest/smoketest-result.json`.

```bash
./gradlew check build compileSmokeTestJava --offline
./gradlew check --rerun-tasks --offline -PnoCurios
./gradlew check --rerun-tasks --offline -PnoSmithing
./gradlew check --rerun-tasks --offline -PnoCurios -PnoSmithing
./gradlew runGameTestServer --offline
./gradlew runClient --offline -PsmokeTest -PsmokeRunDir="$PWD/run-visual"
```

The table records the initial client matrix. The 14 passing reports cover 2,324 captures in `profile-results.log`. The initial isolated builds also passed 103 tests in 20 suites per loader. Reuse those results for unchanged features. Repeat the server task with each of the first four combinations. All eight server runs passed 71 required GameTests each. The three optional `check` runs on each loader passed after correcting a syntax error in the new vertex capture test. See `suites-forge.log`, `suites-neo.log` and the eight `gametest-*.log` files.

| Profile suffix | Gradle flags | Additional environment |
|---|---|---|
| full | defaults | `IJ_ARM_VISUALS=1 IJ_GEM_CONTINUITY=1 IJ_WORLD_ITEMS=1 IJ_MOTION=1` |
| builtin | `-PnoCurios` | `IJ_SMOKE_LANGUAGE=es_es IJ_MOTION=1` |
| independent | `-PnoSmithing` | `IJ_SMOKE_LANGUAGE=pt_br IJ_GUI_MATRIX=1 IJ_GEM_CONTINUITY=1` |
| minimal | `-PnoCurios -PnoSmithing` | `IJ_SMOKE_LANGUAGE=ru_ru` |
| reduced | `-PnoPonder -PnoPlayerAnimator` | `IJ_SMOKE_LANGUAGE=zh_cn` |
| standalone | `-PnoCurios -PnoSmithing -PnoPonder -PnoPlayerAnimator` | `IJ_RELOAD_CHECKS=1` |
| final | defaults | `IJ_NEIGHBORS=1 IJ_STATION_VISUALS_ONLY=1 IJ_VISUAL_LABEL=final` |

The smoke harness creates its own flat world. The test profiles disable the initial accessibility prompt and tutorial, and Forge profiles disable the early window. The motion sequences in the full and builtin profiles sample the lap, pliers and finishing pass every two client ticks. The worn sheets use a client-side player fixture with the production fitted renderer. They do not establish multiplayer visibility on their own.

## Comparison method

```bash
python3 tools/compare_captures.py visual-qa/original/screenshots visual-qa/forge-orbit/screenshots visual-qa/paired
python3 tools/compare_captures.py visual-qa/forge-orbit/screenshots visual-qa/neo-orbit/screenshots visual-qa/loaders
IJ_BENCHMARK_ROWS=1 IJ_WORKSTATION_BENCHMARK=pixels ./gradlew runClient -PsmokeTest -PsmokeRunDir="$PWD/visual-qa/bench-pixels" --offline
```

The comparison reads all 192 unique frames per input, checks matching dimensions and writes central RGB error measurements plus twelve paired crops. Each left panel is the first argument. The Forge benchmark uses seed 20260925, 1280×720, Fancy, mip level 4, view distance 8, simulation distance 5 and VSync off on Mesa Intel UHD Graphics. Each of the three idle and three active samples follows five seconds of warmup and spans 1,200 client ticks. Compare the medians of the three per-run values.

## Collision and interaction

The existing server shapes remain in `src/main/java/com/otectus/immersivejewelry/block/LapidaryWheelBlock.java` and `JewelersBenchBlock.java`. The wheel still has the previous leg and tall mast selection volumes, including a top at y=19, around a cabinet with a y=16 mast. The bench retains the earlier leg, shelf, pin and vise boxes. Selection and low-ceiling collision can therefore differ from the visible edges. Changing these shapes would change physical interaction and placement behavior. Native focus picking uses the scene anchors independently.

## Visual evidence

- `paired/` compares the starting Forge worktree with the revised one. `loaders/` compares the revised Forge and NeoForge builds. Each includes twelve paired views and a `delta.json` covering the entire 192-frame sequence. The median of each pair's mean per-channel RMS error was 14.83 out of 255 before/after and 2.35 across loaders. This measures image differences, including camera and timing effects. It does not establish gameplay parity.
- `forge-final/` and `neo-final/` each passed 298 recorded checks and measurements. These earlier lighting runs precede the final jewelry and loupe adjustments. Each set has 192 orbit/approach frames, 256 lighting and neighbor views and six fallback, reload and lifecycle frames. The client saw the station chunk leave its cache, tracked a fresh block entity on return and reconnected to the saved fixture. The missing rig fell back to its parked model. A changed automatic gem sprite and a replaced world model both reverted on pack removal.
- `forge-lighting.png` and `neo-lighting.png` show all four facings at four blocks under noon, shade, torchlight and night conditions. `rows.json` records measurements for distances 1, 4, 8 and 16 with smooth lighting on/off and mip levels 0/4. None of the 512 center crops was flat or showed a missing-texture patch. Night remains dark under vanilla lighting.
- `*-independent/screenshots/smoketest_gui_*.png` contains 55 images per loader at 1600×1000. Auto resolved to 4. The five scales include creative and survival inventories, tooltips, the advancement tab, the handbook, JEI, Jade, Ponder, professions and item display contexts. The smaller and wider bench views are separate. In response to a Portuguese overlap the loupe now suppresses the underlying caption and fits long notes to the window height.
- `*-standalone/` exercises client resource reload and integrated-server datapack reload with the wheel idle, loaded and interrupted. The checks compare the gem and cut command listings with the synchronized definitions in all three states.
- `clean-16.log` records the isolated clean builds and six optional dependency checks. `gametests-16.log` and `gametest-*-16.log` record the server test reruns. The first development server runs in `dedicated.log` ended at the Forge EULA prompt and after a manual NeoForge shutdown. Both were superseded by successful runs on the final source, recorded in `dev-ready.log`.

## Revised settings and worn fit

The second art pass covered the ten authored designs and the generic socket layout. Each design has a lower stone center and a seat 0.34 model pixels forward of the frame face. The workplane for tools and picking follows the seat. Blank frames have no exposed prongs. The low rim and the moving tips appear with the work they describe. The worn renderer uses the actual arm, head and torso transforms, with clearance for visible sleeves, hat and jacket. It keeps both ring slots distinct.

Use a fresh directory for each run. These are the commands for the focused checks after the fit changes. Run from each loader root. Add `-PnoCurios` to the NeoForge workshop run for its built-in equipment path.

```bash
./gradlew test --tests '*WornJewelryMeshTest' --tests '*FrameDrawingTest' --tests '*StationVisualLayoutTest' --tests '*PixelStoneTest' --tests '*GemVisualContinuityTest' --tests '*WorkstationResourcesTest' build --offline
IJ_WORKSHOP_ART=1 IJ_GEM_CONTINUITY=1 IJ_ARM_VISUALS=1 IJ_MOTION=1 ./gradlew runClient -PsmokeTest -PsmokeRunDir="$PWD/run-fitted" --offline
IJ_STATION_VISUALS_ONLY=1 IJ_VISUAL_LABEL=fitted ./gradlew runClient -PsmokeTest -PnoPonder -PsmokeRunDir="$PWD/run-orbit" --offline
```

- Both builds passed 27 tests in six suites and the visual resource checks. `forge-fitted/` and `neo-fitted/` each contain 123 checks and measurements and 169 captures. The recorded render series have zero backtracks and zero alternations across 5,800 Forge and 6,271 NeoForge samples. Each orbit run passed with 39 entries and 196 captures. The comparison statistics are in `fitted-summary.log`.
- `forge-light/screenshots/` supersedes the original four Forge worn sheets. The test fixture uses the inventory light direction of the local 1.20.1 renderer. The correction affects the capture fixture only. The Forge command uses `IJ_WORN_VISUALS_ONLY=1` with `-PnoPonder -PnoPlayerAnimator`. Against `neo-fitted/screenshots/` the largest mean absolute RGB difference was 0.038 out of 255 across the four sheets. The views include classic and slim arms, individual slots, both rings, outer layers, bare skin, armor, elytra, crouch, swing, swim and flight.
- Open `visual-qa/review.html` locally. The loader switch selects `detail/forge/` or `detail/neo/`. See `designs.png`, `equipment.png`, `poses.png` and `fit.png` for the new geometry. The paired `crown.png`, `setting.png` and `loupe.png` show the most recent changes. `world.png` includes item frames, drops, block debris and the clearance fixture. The two H.264 videos, `workstations.mp4` and `workstations-neo.mp4`, each contain 120 frames at 1280×720 over 12 seconds.
- `shadows.log` compares matched in-game crops from before and after the palette revisions. On Forge, tenth-percentile brightness rose from 25 to 58 at the loupe, 29 to 39 at the rack and 35 to 61 at the setting. The loupe and setting changed by one level each at the 90th percentile. The crops include changes to geometry.
- An earlier NeoForge attempt reported a Ponder service mismatch in `earlier-runs/neo-startup-failure/logs/latest.log`. Both fitted workshop runs subsequently passed with Ponder enabled. The separate camera runs excluded Ponder.


## Occupied workshop performance

The fixture holds 16 occupied stations with the camera fixed at ten blocks. Each of `bench-original/`, `bench-detail/` and `bench-pixels/` contains six world captures plus the underlying `smoketest/workstation-*/measurements.json` and Java Flight Recorder `profile.jfr`. The first comparison after adding the 16×16 stone relief exceeded the 5% threshold. `bench-detail/cost.txt` records 22,993 of 27,694 sampled render-thread stacks inside `Geo.vertex`, including calls into the buffer builder. The fix uses each loader’s full vertex submission and checks column endpoints for support. The close-up artwork, face count and view distance are unchanged.

| Frame time (ms) | Starting checkout | Detailed geometry | Final | Final vs. start |
|---|---:|---:|---:|---:|
| Idle median | 6.343 | 8.204 | 3.285 | −48.21% |
| Idle p95 | 8.161 | 10.510 | 4.760 | −41.67% |
| Active median | 6.345 | 7.718 | 3.305 | −47.92% |
| Active p95 | 8.356 | 9.491 | 4.781 | −42.78% |

`performance-detail.txt` and `performance-final.txt` include the three raw observations for each cell. The first idle screenshot pair was pixel-identical. The other five pairs differed by less than 0.42 levels per channel on average in the 480×275 workstation crop, including rotating laps. See `bench-pixels/comparison.txt`. These measurements apply to the local Forge 47.4.23 fixture.

## Player renderer and tracking

Run these targeted checks from each loader root. They exercise the equipped player in a disposable integrated world. The first invocation includes the ten finished designs and Curios. The second selects the native slots. `WornLayerChecks.java` is in the smoke source set and has no production entry point.

```bash
IJ_WORN_LIVE=1 IJ_DESIGN_VISUALS_ONLY=1 ./gradlew runClient -PsmokeTest -PnoPonder -PnoPlayerAnimator -PsmokeRunDir="$PWD/run-pixels" --offline
IJ_WORN_LIVE=1 IJ_WORN_VISUALS_ONLY=1 ./gradlew runClient -PsmokeTest -PnoCurios -PnoPonder -PnoPlayerAnimator -PsmokeRunDir="$PWD/run-slots" --offline
```

The server supplies the functional stacks. The camera shows the two ring slots separately, both rings, all five pieces from front and rear and the empty state after removal. Curios visibility and the cosmetic replacement are set in the client's slot handler for the two special captures. The functional ring remains in slot two. The observer sees a server-side `FakePlayer` equipped before tracking starts. The fixture checks that all five slots arrive on the remote player and that the player departs. This exercises multiplayer tracking through the integrated server. The observer is the local client.

Each Curios profile passed with 53 checks and measurements. Each built-in profile passed with 39. See `forge-pixels/`, `neo-pixels/`, `forge-slots/` and `neo-slots/`. The in-game selector in `review.html` compares both systems across eight views and includes the two additional Curios captures. The close-up comparison uses the fixed 335×270 crop starting at (480,140) of each design screenshot to exclude the neighboring docked tools. The largest mean absolute error against the earlier fitted versions was 0.0343 out of 255 on Forge and 0.0289 on NeoForge. See `design-diff.log`.

## Keyboard controls and rework

For each loader, start with a disposable client profile and set `reducedMotion`, `highContrastMinigames`, `largerTargets` and `numericGuide` to `true` in its `config/immersive_jewelry-client.toml`. Run from the loader root with the path to that profile.

```bash
IJ_CARE_VISUALS_ONLY=1 ./gradlew runClient -PsmokeTest -PsmokeRunDir="$PWD/run-care" -PnoPonder -PnoPlayerAnimator --offline
```

Both `forge-care/` and `neo-care/` passed with 48 recorded entries each, including 32 workshop assertions and 23 screenshots per client. See `smoketest/smoketest-result.json`, `logs/latest.log` and `screenshots/care_*.png` under each directory. The workshop section in `review.html` shows the same sequence with either loader selected.

- The largest rough ruby stayed in view. Keyboard input took the quill past 0.7 in both directions. Captures show cooling, a recut, the four cut profiles, a chipped emerald, both laps and the empty quill.
- The bench began with a full tray, three supplies and all four drawer spaces filled. Canceling a plan returned the stone. Packing and reopening preserved the closed bezel and seated stone. The checks also covered polishing, retightening, repair, burnishing, patina, wiping and removal. Each consumable decreased by one. Removal left a blank in the vise and a full tray.
- `WorkshopCareChecks.java` uses the client key bindings to move the quill and operate tools. The integrated server prepares the work and uses `SettingBot` and `SurfaceBot` to advance operations between captures. The overbend warning in the retightening frame precedes the successful correction. The fixture runs in the smoke source set only.

## Distribution checks

The final focused builds are recorded in `build-final.log`, `gradle-.-test-20261222-080029.log` and `gradle-neoforge-1.21.1-test-20261222-080046.log`. The resource comparison, version check, ZIP integrity and exclusion checks are in `jar-check.log`. Both packages matched all 518 corresponding source assets byte-for-byte. Neither archive contained smoke or GameTest classes, bot fixtures, authoring sources, reference art or Diegesis. From the repository root, run `sha256sum -c visual-qa/SHA256SUMS` to verify the two outputs.

### Visual and usability overhaul verification (`visual-qa/overhaul/`)

The complete visual and usability overhaul pass re-verified all exported 16×16 masks and 7,344 material/finish composites (`sprites_native.png`, `sprites_light_dark_4x.png`, `materials_showcase.png`), the articulated two-link brass folding loupe (`FoldingLoupe`, `StationVisualLayoutTest`, 6-frame motion sequences `loupe_motion_sequence_wheel.png` and `loupe_motion_sequence_bench.png`), complete removal of workstation player arms/sleeves (`WorkstationArmChecks`), subtle target-specific brass selection cues (`SceneRendering`), centered content-sized `FolioOverlay` and `DrawerOverlay`, grouped-facet `InspectionOverlay` with `[Tab]` detail toggle, deduplicated `StationNotices`, velvet `JewelrySlotsScreen`, Patchouli metallic finish swatches, JEI baize-felt outputs, concise contextual prompts across all five locales, GUI scales 1–4 + Auto, narrow 4:3 window layout, and keyboard/accessibility rework (`forge-full/`, `forge-builtin-ru/`, `forge-care/`, `neo-full/`, `neo-builtin-es/`, and 7-row `before_after_comparison.png`). All four headless `runGameTestServer` runs (default and `-PnoSmithing -PnoCurios` on Forge 1.20.1 and NeoForge 1.21.1) and both clean production JAR builds passed.

| Client | Production package | Required libraries |
|---|---|---|
| Forge 47.4.23 | `build/libs/immersive-jewelry-1.4.1.jar` | Patchouli 1.20.1-85 and GeckoLib 4.8.4 |
| NeoForge 21.1.268 | `neoforge-1.21.1/build/libs/immersive-jewelry-neoforge-1.21.1-1.4.1.jar` | Patchouli 1.21.1-93 and GeckoLib 4.8.3 |

The isolated production clients reached the title screen. Each `production-*/classes.txt` records one `net.minecraft.client.gui.screens.TitleScreen` and one `com.otectus.immersivejewelry.ImmersiveJewelry` from `immersive_jewelry@1.4.1`. These were offline launches with cached libraries. The local narrator library was unavailable and online profile and Realms checks were outside the test. See `prod-forge.log`, `prod-neo.log` and the two client console logs.

### Dedicated servers

With the owner's EULA authorization, both production packages started in isolated, loopback-only fixtures. Each contained the corresponding client-verified mod JAR and its two required libraries. The console reported `Done` after 13.312 seconds on Forge and 4.824 seconds on NeoForge. Forge listed the enabled pack `mod:immersive_jewelry`. NeoForge listed the shared pack `mod_data` and identified the loaded mod as `Immersive Jewelry 1.4.1 (immersive_jewelry)`. Both `immersivejewelry listgems` and `immersivejewelry listcuts` returned the same nine gems and four cuts. After `save-all flush` and `stop`, both servers saved the three dimensions and exited with status 0. See `server-production.log`, `server-definitions.log` and `server-production-*/console.log`.

The two isolated development copies in `server-ready/ImmersiveJewelry/` ran `./gradlew runServer --init-script <absolute-path-to-visual-qa>/dedicated-input.gradle -PnoSmithing -PnoCurios -PnoPonder -PnoPlayerAnimator --offline`. The script supplies the console commands and a normal stop through standard input. Both Gradle tasks passed. The flat generator in the development fixtures fell back to the default layers after reporting an empty preset. The production fixtures used normal terrain generation. See `dev-ready.log` and both `server-ready/**/logs/latest.log` files.
