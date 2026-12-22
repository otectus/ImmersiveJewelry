package com.otectus.immersivejewelry.smoketest;

import com.google.gson.GsonBuilder;
import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.api.jewelry.JewelryData;
import com.otectus.immersivejewelry.api.jewelry.MetalRef;
import com.otectus.immersivejewelry.block.StationBlock;
import com.otectus.immersivejewelry.blockentity.JewelersBenchBlockEntity;
import com.otectus.immersivejewelry.blockentity.LapidaryWheelBlockEntity;
import com.otectus.immersivejewelry.client.compat.jei.DesignCategory;
import com.otectus.immersivejewelry.client.compat.jei.GemCuttingCategory;
import com.otectus.immersivejewelry.client.compat.jei.ReferenceCategory;
import com.otectus.immersivejewelry.client.workstation.SceneLoader;
import com.otectus.immersivejewelry.client.workstation.WorkstationClient;
import com.otectus.immersivejewelry.client.workstation.WorkstationKeys;
import com.otectus.immersivejewelry.config.ClientConfig;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.data.cut.CutDefinition;
import com.otectus.immersivejewelry.data.gem.GemDefinition;
import com.otectus.immersivejewelry.item.CutGemItem;
import com.otectus.immersivejewelry.item.RoughGemItem;
import com.otectus.immersivejewelry.jewelry.ClientHooks;
import com.otectus.immersivejewelry.jewelry.JewelryFactory;
import com.otectus.immersivejewelry.registry.ModBlocks;
import com.otectus.immersivejewelry.registry.ModItems;
import com.otectus.immersivejewelry.registry.ModRecipeTypes;
import com.otectus.immersivejewelry.workstation.order.BenchWork;
import com.otectus.immersivejewelry.workstation.order.CutWork;
import com.otectus.immersivejewelry.workstation.sim.FacetParams;
import com.otectus.immersivejewelry.workstation.sim.FacetSim;
import com.otectus.immersivejewelry.workstation.sim.SettingSim;
import com.otectus.immersivejewelry.workstation.sim.SurfaceParams;
import com.otectus.immersivejewelry.workstation.sim.SurfaceSim;
import com.otectus.immersivejewelry.client.workstation.scene.ClientStations;
import com.otectus.immersivejewelry.client.workstation.scene.FocusScreen;
import com.otectus.immersivejewelry.client.workstation.scene.StationView;
import com.otectus.immersivejewelry.client.workstation.scene.SceneEvent;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Drives a dev client from the title screen into a fresh flat world and plays the hands-on route through the real
 * client and server: walk-up placement, the focused stations, the scene behaviours, the server's leases and
 * verdicts. Keys go through Minecraft's own keyboard handler and scene events through the station's own behaviour, so
 * every step takes the path a player's input takes. Diamond on the wheel: a round cut planned at the specimen rack, a
 * pointer stroke on the handle, keyboard grinding, leaving mid-cut and resuming, the loupe, finishing and taking the
 * stone. A solitaire ring at the bench: walk-up custody, the folio, tweezers, the framing at other window shapes, pliers
 * on every prong, the move on to the finish, the finish by hand, the loupe and taking the ring. Then the accessibility
 * options on a second stone, Jade, the handbook, tooltips, the art and JEI. No crafting screen is ever opened. Saves
 * {@code run/screenshots/smoketest_*.png} and {@code smoketest-result.json}, then quits.
 *
 * <p>The window should be left alone while it runs: real mouse motion over it reaches the focused scene too.</p>
 */
@EventBusSubscriber(modid = SmokeTestAgent.MOD_ID, value = Dist.CLIENT)
public final class ClientSmokeTest {
    private static final String OUTPUT = System.getProperty(SmokeTestAgent.OUTPUT_PROPERTY);
    static final Map<String, Object> checks = new LinkedHashMap<>();
    static boolean windowActive = true;
    private static final long START = Util.getMillis();
    static final ResourceLocation GOLD = ResourceLocation.fromNamespaceAndPath("minecraft", "gold");
    static final ResourceLocation SILVER = ResourceLocation.fromNamespaceAndPath("forge", "silver");
    private static int titleTicks;
    private static int worldTicks = -1;
    private static boolean worldRequested;
    private static boolean finished;
    static BlockPos base;

    interface Step {
        /** One tick of a step; true when it is done. */
        boolean run(Minecraft mc, int ticks);
    }

    private record Phase(String name, int timeout, Step step) {}

    private static final List<Phase> SCRIPT = new ArrayList<>();
    private static int phase;
    private static int phaseTicks;
    private static long phaseStart;
    private static final Map<String, Long> timings = new LinkedHashMap<>();
    private static final List<Long> frameNanos = new ArrayList<>();
    private static final List<Long> renderNanos = new ArrayList<>();
    private static long lastFrame;
    private static final Set<Integer> held = new LinkedHashSet<>();
    private static Vector3f grip;
    private static ResourceLocation chosenFinish;
    private static int resultAt = -1;
    private static int lastAction = -100;
    private static int cools;
    private static int enteredAt = -1;
    private static int guiScale;
    private static int focusShot = -1;
    private static long scriptStart;

    static BlockPos wheel() { return base.offset(-1, 0, -2); }
    static BlockPos bench() { return base.offset(2, 0, -2); }

    // ================================================================================================ the loop

    // Keep the fixture's simulated focus consistent for the *whole* tick. If a second test window opens,
    // the workstation otherwise receives a release before the smoke driver sees the OS focus change.
    @SubscribeEvent
    public static void prepareWindow(ClientTickEvent.Pre event) {
        if (OUTPUT != null && !finished)
            Minecraft.getInstance().setWindowActive(windowActive);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (OUTPUT == null || finished) return;
        Minecraft mc = Minecraft.getInstance();
        try {
            if (mc.player == null || mc.level == null) {
                if (reopening) {
                    if (++returnTicks == 20) {
                        if (smokeWorld == null) throw new IllegalStateException("Missing test save");
                        mc.createWorldOpenFlows().openWorld(smokeWorld, () -> finish(mc, false, "could not reopen fixture"));
                    } else if (returnTicks > 1200) finish(mc, false, "fixture reconnect timed out");
                    return;
                }
                if (mc.screen instanceof TitleScreen && ++titleTicks == 1)
                    sizeWindow(mc, ShowcaseCapture.enabled() ? 1920 : 1280, ShowcaseCapture.enabled() ? 1080 : 720);
                if (mc.screen instanceof TitleScreen && titleTicks == 40 && !worldRequested) {
                    worldRequested = true;
                    checks.put("title_ms", Util.getMillis() - START);
                    String language = System.getenv("IJ_SMOKE_LANGUAGE");
                    if (language != null && !language.equals(mc.options.languageCode)) {
                        mc.options.languageCode = language;
                        mc.getLanguageManager().setSelected(language);
                        mc.reloadResourcePacks().thenRun(() -> mc.execute(() -> createWorld(mc)));
                    } else {
                        createWorld(mc);
                    }
                }
                return;
            }
            worldTicks++;
            mc.getToasts().clear(); // Keep recipe and movement hints off the captured workstation.
            // The agent plays with the window unattended: losing focus to the desktop must not let go of its keys, and a
            // pause menu (which pauses the integrated server) is never wanted.
            mc.setWindowActive(windowActive);
            if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) {
                log("closing an unexpected pause menu");
                mc.setScreen(null);
            }
            if (worldTicks < 40) return;
            if (worldTicks == 40) {
                scriptStart = Util.getMillis();
                WorkstationArmChecks.checkGeometry(mc, checks);
                if (ShowcaseCapture.enabled()) ShowcaseCapture.prepare(mc);
            }
            if (ShowcaseCapture.enabled()) ShowcaseCapture.tick(mc);
            if (System.getenv("IJ_STATION_VISUALS_ONLY") != null) {
                if (WorkstationVisualChecks.tick(mc, checks)) finish(mc, allPassed(), "workstation visual checks only");
                return;
            }
            if (WorkstationBenchmark.enabled()) {
                WorkstationBenchmark.tick(mc);
                return;
            }
            if (SCRIPT.isEmpty()) {
                if (System.getenv("IJ_WORN_VISUALS_ONLY") != null || System.getenv("IJ_DESIGN_VISUALS_ONLY") != null
                        || System.getenv("IJ_CARE_VISUALS_ONLY") != null) designVisualScript();
                else if (System.getenv("IJ_LIBRARIES_ONLY") != null) libraryScript();
                else {
                    script();
                    if (System.getenv("IJ_FOCUS_HUD") == null && System.getenv("IJ_WORKSHOP_ART") == null) libraryPhases();
                }
            }
            if (phase >= SCRIPT.size()) {
                if (System.getenv("IJ_CARE_VISUALS_ONLY") != null) {
                    finish(mc, allPassed(), "completed workshop care visuals");
                    return;
                }
                if (System.getenv("IJ_LIBRARIES_ONLY") != null) {
                    finish(mc, allPassed(), "completed library checks only");
                    return;
                }
                if (System.getenv("IJ_WORN_VISUALS_ONLY") != null) {
                    finish(mc, allPassed(), "completed worn visuals only");
                    return;
                }
                if (System.getenv("IJ_DESIGN_VISUALS_ONLY") != null) {
                    finish(mc, allPassed(), "completed design visuals only");
                    return;
                }
                if (System.getenv("IJ_STATION_VISUALS") != null) {
                    if (WorkstationVisualChecks.tick(mc, checks)) finish(mc, allPassed(), "complete with workstation visual checks");
                    return;
                }
                finish(mc, allPassed(), "complete");
                return;
            }
            Phase current = SCRIPT.get(phase);
            if (phaseTicks == 0) {
                phaseStart = Util.getMillis();
                lastAction = -100; // pacing of discrete presses restarts with every phase's own tick count
                log("phase " + current.name() + " :: " + state(mc));
            }
            if (System.getenv("IJ_MOTION") != null && phaseTicks >= 30 && phaseTicks < 110 && phaseTicks % 2 == 0) {
                String prefix = switch (current.name()) {
                    case "grind_half" -> "motion_1_lap_";
                    case "close_prongs" -> "motion_2_pliers_";
                    case "finish_by_hand" -> "motion_3_polish_";
                    default -> null;
                };
                if (prefix != null) shot(mc, prefix + String.format(java.util.Locale.ROOT, "%03d", phaseTicks));
            }
            boolean done = current.step().run(mc, phaseTicks++);
            if (done || phaseTicks > current.timeout()) {
                if (!done) {
                    checks.put("phase_" + current.name(), false);
                    log("phase " + current.name() + " TIMED OUT :: " + state(mc));
                }
                timings.put(current.name(), Util.getMillis() - phaseStart);
                phase++;
                phaseTicks = 0;
                // Evidence survives an interrupted run (a closed window): the result so far, marked incomplete.
                writeResult(false, "incomplete: after phase " + current.name());
            }
        } catch (Exception e) {
            ImmersiveJewelry.LOGGER.error("SMOKETEST failed in phase {}", phase, e);
            checks.put("agent_exception", e.toString());
            finish(mc, false, "agent exception");
        }
    }

    /** Frame interval and render-thread time (render frame start to end) while a station is focused. */
    @SubscribeEvent
    public static void onRenderPre(RenderFrameEvent.Pre event) {
        if (finished || OUTPUT == null) return;
        long now = Util.getNanos();
        if (lastFrame != 0L && WorkstationClient.focusActive() && frameNanos.size() < 20_000) frameNanos.add(now - lastFrame);
        lastFrame = now;
    }

    @SubscribeEvent
    public static void onRenderPost(RenderFrameEvent.Post event) {
        if (finished || OUTPUT == null) return;
        WorkstationVisualChecks.frameRendered();
        long now = Util.getNanos();
        if (WorkstationClient.focusActive() && lastFrame != 0L) {
            if (renderNanos.size() < 20_000) renderNanos.add(now - lastFrame);
            WorkstationContinuityChecks.renderFrame(Minecraft.getInstance(), checks);
        }
    }

    // ================================================================================================ the script

    /** The 1.2.2 libraries alone (IJ_LIBRARIES_ONLY): staged world, then {@link #libraryPhases}. */
    private static void libraryScript() {
        add("stage", 40, (mc, t) -> {
            if (t == 0) {
                checks.put("world_ms", Util.getMillis() - START);
                mc.options.pauseOnLostFocus = false;
                mc.options.enableVsync().set(false);
                mc.getWindow().updateVsync(false);
                mc.options.framerateLimit().set(120);
                checks.put("vsync_off_for_agent", true);
                clientChecks(mc);
                stageWorld(mc);
            }
            return t > 20;
        });
        libraryPhases();
    }

    /**
     * Patchouli, Ponder, GeckoLib and playerAnimator in a real client: the assets load, the handbook opens at the book and at
     * entries with live cards, a demonstration compiles and plays and returns to the book, the station rigs draw, and the
     * jeweler's body layer poses a working player.
     */
    private static void libraryPhases() {
        add("library_assets", 40, (mc, t) -> {
            if (t != 2) return t > 4;
            var models = software.bernie.geckolib.cache.GeckoLibCache.getBakedModels();
            var anims = software.bernie.geckolib.cache.GeckoLibCache.getBakedAnimations();
            boolean rigs = true;
            for (String rig : new String[]{"lapidary_wheel", "jewelers_bench", "bench_tools"}) {
                rigs &= models.containsKey(ImmersiveJewelry.id("geo/" + rig + ".geo.json"));
                rigs &= anims.containsKey(ImmersiveJewelry.id("animations/" + rig + ".animation.json"));
            }
            checks.put("gecko_rigs_baked", rigs);
            // The optional libraries (1.3.0): checked when present; when absent, what stands in for them is checked instead.
            checks.put("optional_ponder", com.otectus.immersivejewelry.client.presentation.OptionalLibraries.ponder() ? "present" : "absent");
            checks.put("optional_player_animator", com.otectus.immersivejewelry.client.presentation.OptionalLibraries.bodyPoses() ? "present" : "absent");
            if (com.otectus.immersivejewelry.client.presentation.OptionalLibraries.bodyPoses()) {
                boolean clips = true;
                for (var clip : com.otectus.immersivejewelry.client.presentation.anim.JewelerClip.values()) {
                    clips &= dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry.getAnimation(clip.id(false)) != null;
                    clips &= dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry.getAnimation(clip.id(true)) != null;
                }
                checks.put("player_clips_loaded", clips);
            }
            if (com.otectus.immersivejewelry.client.presentation.OptionalLibraries.ponder()) {
                List<String> problems = com.otectus.immersivejewelry.client.compat.ponder.JewelryPonder.compileAll();
                checks.put("ponder_lessons_compile", problems.isEmpty());
                if (!problems.isEmpty()) log("ponder problems: " + problems);
            } else {
                checks.put("no_ponder_lessons_reported_unavailable", !com.otectus.immersivejewelry.client.guide.HandbookNavigator.tutorialsAvailable());
            }
            checks.put("patchouli_book_registered", !vazkii.patchouli.api.PatchouliAPI.get().getBookStack(
                    com.otectus.immersivejewelry.client.guide.HandbookNavigator.BOOK).isEmpty());
            return false;
        });
        add("rigs_draw", 80, (mc, t) -> {
            if (t == 0) {
                mc.options.hideGui = true;
                stand(mc, bench(), 2.6, 35F);
            }
            if (t == 60) shot(mc, "smoketest_rigs");
            if (t == 70) {
                var rigs = com.otectus.immersivejewelry.client.presentation.geo.JewelryRigs.class;
                checks.put("gecko_rigs_draw", com.otectus.immersivejewelry.client.presentation.geo.JewelryRigs.WHEEL.working()
                        && com.otectus.immersivejewelry.client.presentation.geo.JewelryRigs.BENCH.working()
                        && com.otectus.immersivejewelry.client.presentation.geo.JewelryRigs.TOOLS.working());
                mc.options.hideGui = false;
                return true;
            }
            return false;
        });
        add("handbook_book", 80, (mc, t) -> {
            if (t == 2) com.otectus.immersivejewelry.client.guide.HandbookNavigator.openBook();
            if (t == 40) shot(mc, "smoketest_handbook");
            if (t == 45) {
                checks.put("handbook_opens", com.otectus.immersivejewelry.client.guide.HandbookNavigator.BOOK.equals(
                        vazkii.patchouli.api.PatchouliAPI.get().getOpenBookGui()));
                return true;
            }
            return false;
        });
        String[][] entries = {{"stones/gems", "1"}, {"designs/atlas", "6"}, {"wheel/cuts", "4"}, {"finishing/finishes", "4"}, {"start/controls", "1"},
                {"metal/blanks", "3"}, {"designs/preparation", "4"}};
        for (String[] entry : entries) {
            add("handbook_" + entry[0].replace('/', '_'), 60, (mc, t) -> {
                if (t == 2) com.otectus.immersivejewelry.client.guide.HandbookNavigator.openEntry(ImmersiveJewelry.id(entry[0]),
                        Integer.parseInt(entry[1]));
                if (t == 30) shot(mc, "smoketest_handbook_" + entry[0].replace('/', '_'));
                if (t == 34) {
                    checks.put("handbook_entry_" + entry[0].replace('/', '_'), com.otectus.immersivejewelry.client.guide.HandbookNavigator.BOOK
                            .equals(vazkii.patchouli.api.PatchouliAPI.get().getOpenBookGui()));
                    return true;
                }
                return false;
            });
        }
        if (!com.otectus.immersivejewelry.client.presentation.OptionalLibraries.ponder()) {
            // Without Ponder: a Watch call shows a notice and opens no screen; asking for help with a lesson opens its page.
            add("no_ponder_watch_and_help", 80, (mc, t) -> {
                if (t == 0) mc.setScreen(null); // the previous phase leaves a handbook entry open
                if (t == 2) com.otectus.immersivejewelry.client.guide.HandbookNavigator.watch(
                        com.otectus.immersivejewelry.client.guide.Lessons.FIRST_PIECE, ImmersiveJewelry.id("start/first_piece"), 4);
                if (t == 10) {
                    checks.put("no_ponder_watch_opens_nothing", mc.screen == null);
                    com.otectus.immersivejewelry.client.guide.HandbookNavigator.open(new com.otectus.immersivejewelry.client.guide.HelpTopics.Topic(
                            ImmersiveJewelry.id("start/first_piece"), 0, com.otectus.immersivejewelry.client.guide.Lessons.FIRST_PIECE), true);
                }
                if (t == 50) {
                    checks.put("no_ponder_help_opens_the_page", com.otectus.immersivejewelry.client.guide.HandbookNavigator.BOOK.equals(
                            vazkii.patchouli.api.PatchouliAPI.get().getOpenBookGui()));
                    shot(mc, "smoketest_no_ponder_help_page");
                    mc.setScreen(null);
                    return true;
                }
                return false;
            });
        }
        if (com.otectus.immersivejewelry.client.presentation.OptionalLibraries.ponder()) add("ponder_watch", 260, (mc, t) -> {
            if (t == 2) com.otectus.immersivejewelry.client.guide.HandbookNavigator.watch(com.otectus.immersivejewelry.client.guide.Lessons.FIRST_PIECE,
                    ImmersiveJewelry.id("start/first_piece"), 4);
            if (t == 20) checks.put("ponder_opens", mc.screen instanceof net.createmod.ponder.foundation.ui.AbstractPonderScreen);
            if (t == 220) shot(mc, "smoketest_ponder_first_piece");
            if (t == 230) {
                mc.setScreen(null);
                return true;
            }
            return false;
        });
        if (com.otectus.immersivejewelry.client.presentation.OptionalLibraries.ponder()) add("ponder_returns_to_book", 60, (mc, t) -> {
            if (t == 30) {
                checks.put("ponder_returns_to_book", com.otectus.immersivejewelry.client.guide.HandbookNavigator.BOOK.equals(
                        vazkii.patchouli.api.PatchouliAPI.get().getOpenBookGui()));
                mc.setScreen(null);
                return true;
            }
            return false;
        });
        for (var lesson : new com.otectus.immersivejewelry.client.guide.Lessons[]{com.otectus.immersivejewelry.client.guide.Lessons.ROUND_CUT,
                com.otectus.immersivejewelry.client.guide.Lessons.ATLAS_HALO_AMULET, com.otectus.immersivejewelry.client.guide.Lessons.ANTIQUE_FINISH,
                com.otectus.immersivejewelry.client.guide.Lessons.STAGING_AND_SUPPLIES}) {
            if (!com.otectus.immersivejewelry.client.presentation.OptionalLibraries.ponder()) break;
            add("ponder_" + lesson.id(), 300, (mc, t) -> {
                if (t == 2) com.otectus.immersivejewelry.client.guide.HandbookNavigator.watch(lesson, null, 0);
                if (t == 280) shot(mc, "smoketest_ponder_" + lesson.id());
                if (t == 290) {
                    checks.put("ponder_plays_" + lesson.id(), mc.screen instanceof net.createmod.ponder.foundation.ui.AbstractPonderScreen);
                    mc.setScreen(null);
                    return true;
                }
                return false;
            });
        }
        add("body_pose_at_bench", 160, (mc, t) -> {
            if (t == 0) {
                stand(mc, bench(), 2.0, 42F);
                give(mc, ItemStack.EMPTY);
            }
            if (t == 10 || (t == 80 && !WorkstationClient.focusActive())) use(mc, bench());
            if (com.otectus.immersivejewelry.client.presentation.OptionalLibraries.bodyPoses()) {
                if (t > 30 && WorkstationClient.focusActive() && mc.player != null
                        && com.otectus.immersivejewelry.client.presentation.anim.JewelerPoses.posing(mc.player)) {
                    checks.put("body_pose_while_operating", true);
                    mc.setScreen(null);
                    return true;
                }
                if (t == 150) checks.put("body_pose_while_operating", false);
                return false;
            }
            // Without playerAnimator: the station works the same, only no body is posed.
            if (t > 30 && WorkstationClient.focusActive() && WorkstationClient.operates(bench())) {
                checks.put("no_player_animator_station_works", true);
                mc.setScreen(null);
                return true;
            }
            if (t == 150) checks.put("no_player_animator_station_works", false);
            return false;
        });
        add("body_pose_released", 60, (mc, t) -> {
            if (t == 40) {
                checks.put("body_pose_ends_with_lease", mc.player != null
                        && (!com.otectus.immersivejewelry.client.presentation.OptionalLibraries.bodyPoses() || !com.otectus.immersivejewelry.client.presentation.anim.JewelerPoses.posing(mc.player)));
                return true;
            }
            return false;
        });
        add("help_key_from_station", 160, (mc, t) -> {
            if (t == 0) stand(mc, wheel(), 2.0, 40F);
            if (t == 10 || (t == 70 && !WorkstationClient.focusActive())) use(mc, wheel());
            if (t == 100 && WorkstationClient.focusActive()) {
                WorkstationClient.focusedStation().ifPresent(station ->
                        com.otectus.immersivejewelry.client.guide.HandbookNavigator.help(station, WorkstationClient::releaseHeld, false, false));
            }
            if (t == 150) {
                checks.put("help_leaves_station_and_opens_book", !WorkstationClient.focusActive()
                        && com.otectus.immersivejewelry.client.guide.HandbookNavigator.BOOK.equals(vazkii.patchouli.api.PatchouliAPI.get().getOpenBookGui()));
                shot(mc, "smoketest_help_from_wheel");
                mc.setScreen(null);
                return true;
            }
            return false;
        });
    }

    /** Both player builds, with the base skin, outer layers and animated poses. */
    private static void wornViews() {
        add("worn_views", 72, (mc, t) -> {
            if (t == 0) {
                var defs = JewelryDefinitions.client();
                mc.setScreen(new WornSheet(
                        piece(defs, "ring", "ruby", "round", GOLD, "polished", .9F),
                        piece(defs, "ring", "diamond", "round", GOLD, "polished", .9F),
                        piece(defs, "amulet", "emerald", "emerald", GOLD, "polished", .9F),
                        piece(defs, "bracelet", "amethyst", "cabochon", GOLD, "polished", .9F),
                        piece(defs, "circlet", "sapphire", "brilliant", GOLD, "polished", .9F)));
            }
            if (t == 12) shot(mc, "smoketest_worn");
            if (mc.screen instanceof WornSheet sheet) {
                if (t == 14) sheet.page = 1;
                if (t == 22) shot(mc, "smoketest_worn_poses");
                if (t == 24) sheet.page = 2;
                if (t == 32) shot(mc, "smoketest_worn_slots");
                if (t == 34) sheet.page = 3;
                if (t == 40) sheet.page = 4;
                if (t == 50) shot(mc, "smoketest_worn_base_skin");
            }
            if (t == 52) mc.setScreen(null);
            return t > 54;
        });
    }

    private static void designVisualScript() {
        add("stage", 40, (mc, t) -> {
            if (t == 0) {
                checks.put("world_ms", Util.getMillis() - START);
                mc.options.pauseOnLostFocus = false;
                mc.options.enableVsync().set(false);
                mc.getWindow().updateVsync(false);
                mc.options.framerateLimit().set(120);
                checks.put("vsync_off_for_agent", true);
                if (System.getenv("IJ_CARE_VISUALS_ONLY") == null) clientChecks(mc);
                stageWorld(mc);
            }
            return t > 20;
        });
        if (System.getenv("IJ_CARE_VISUALS_ONLY") != null) {
            WorkshopCareChecks.script();
            return;
        }
        if (System.getenv("IJ_WORN_LIVE") != null) {
            var layers = new WornLayerChecks(Minecraft.getInstance());
            add("worn_layers", 240, layers::tick);
        }
        wornViews();
        if (System.getenv("IJ_WORN_VISUALS_ONLY") != null) return;
        add("enter_bench_gallery", 100, (mc, t) -> {
            if (t == 0) {
                mc.options.hideGui = false;
                stand(mc, bench(), 2.0, 42F);
                give(mc, ItemStack.EMPTY);
            }
            if (t == 10 || (t == 60 && !WorkstationClient.focusActive())) use(mc, bench());
            if (t > 20 && WorkstationClient.focusActive() && WorkstationClient.operates(bench())) {
                checks.put("design_gallery_bench_focus", true);
                return true;
            }
            return false;
        });
        add("design_gallery", 280, (mc, t) -> WorkstationDesignChecks.tick(mc, checks, t));
    }

    private static java.util.concurrent.CompletableFuture<Void> resourceCheck;
    private static java.util.concurrent.CompletableFuture<Boolean> serverCheck;

    /** Exercise the F3+T and server reload paths with no input held. Only used in the isolated smoke world. */
    private static void reloadCheck(String state) {
        if (System.getenv("IJ_RELOAD_CHECKS") == null) return;
        add("reload_" + state, 1200, (mc, t) -> {
            if (t == 0) {
                resourceCheck = mc.reloadResourcePacks();
                serverCheck = null;
                return false;
            }
            if (!resourceCheck.isDone() || mc.getOverlay() != null) return false;
            resourceCheck.join();
            var server = mc.getSingleplayerServer();
            if (serverCheck == null) {
                serverCheck = java.util.concurrent.CompletableFuture.supplyAsync(
                        () -> server.reloadResources(server.getPackRepository().getSelectedIds()), server)
                        .thenCompose(future -> future).thenApplyAsync(unused -> {
                            var source = server.createCommandSourceStack().withSuppressedOutput();
                            var dispatcher = server.getCommands().getDispatcher();
                            try {
                                return dispatcher.execute("immersivejewelry listgems", source) == JewelryDefinitions.server().gems().size()
                                        && dispatcher.execute("immersivejewelry listcuts", source) == JewelryDefinitions.server().cuts().size();
                            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                                throw new IllegalStateException(e);
                            }
                        }, server);
                return false;
            }
            if (!serverCheck.isDone()) return false;
            checks.put("definition_commands_" + state, serverCheck.join());
            var wheel = clientWheel(mc);
            checks.put("reload_state_" + state, wheel != null && wheel.hasStone() == !state.equals("idle")
                    && wheel.work().map(CutWork::started).orElse(false) == state.equals("interrupted"));
            shot(mc, "smoketest_reload_" + state);
            return true;
        });
    }

    private static void script() {
        add("stage", 40, (mc, t) -> {
            if (t == 0) {
                checks.put("world_ms", Util.getMillis() - START);
                mc.options.pauseOnLostFocus = false;
                // An unattended window (another workspace, covered) gets its vsync'd frames throttled by the compositor,
                // and the hands-on stations advance with frames: render unsynchronised, capped.
                mc.options.enableVsync().set(false);
                mc.getWindow().updateVsync(false);
                mc.options.framerateLimit().set(120);
                checks.put("vsync_off_for_agent", true);
                clientChecks(mc);
                stageWorld(mc);
            }
            return t > 20;
        });
        if (System.getenv("IJ_FOCUS_HUD") != null) {
            WorkstationFocusChecks.addPhases();
            return;
        }
        if (ShowcaseCapture.overviewOnly()) {
            for (int angle = 0; angle < 4; angle++) {
                int selectedAngle = angle;
                add("showcase_overview_" + angle, 60, (mc, t) -> {
                    if (t == 0) ShowcaseCapture.overview(mc, selectedAngle);
                    if (t == 40) shot(mc, "showcase_workshop_angle_" + selectedAngle);
                    return t > 44;
                });
            }
            add("enter_showcase_designs", 100, (mc, t) -> {
                if (t == 0) { stand(mc, bench(), 2.0, 42F); give(mc, ItemStack.EMPTY); }
                if (t == 10 || (t == 60 && !WorkstationClient.focusActive())) use(mc, bench());
                return t > 20 && WorkstationClient.focusActive() && WorkstationClient.operates(bench());
            });
            add("showcase_designs", 280, (mc, t) -> WorkstationDesignChecks.tick(mc, checks, t));
            return;
        }
        add("overview", 40, (mc, t) -> {
            if (t == 0) {
                mc.options.hideGui = true;
                if (ShowcaseCapture.enabled()) ShowcaseCapture.overview(mc);
                else stand(mc, wheel(), 3.4, 30F);
            }
            if (t == 30) shot(mc, "smoketest_stations");
            return t > 32;
        });

        // ---------------------------------------------------------------------------------------- the wheel
        reloadCheck("idle");
        add("mount_walk_up", 60, (mc, t) -> {
            if (t == 0) {
                mc.options.hideGui = false;
                stand(mc, wheel(), 2.0, 40F);
                give(mc, new ItemStack(Items.DIAMOND));
            }
            if (t == 10) use(mc, wheel());
            if (t > 14 && clientWheel(mc).stone().getItem() instanceof RoughGemItem) {
                checks.put("wheel_mounted_and_appraised", RoughGemItem.data(clientWheel(mc).stone()).isPresent());
                return true;
            }
            return false;
        });
        reloadCheck("loaded");
        add("enter_wheel", 80, (mc, t) -> {
            if (t == 0) give(mc, ItemStack.EMPTY);
            if (t == 6) use(mc, wheel());
            if (t > 20 && WorkstationClient.focusActive() && WorkstationClient.operates(wheel()) && focusShot < 0) focusShot = t;
            if (focusShot > 0 && t == focusShot + 30) shot(mc, "smoketest_wheel_focus");
            if (focusShot > 0 && t > focusShot + 32) {
                checks.put("wheel_focus_and_lease", true);
                // The station's own focus screen, never a container screen (no slots of its own, nothing for JEI to lay over it).
                checks.put("wheel_station_screen", ClientStations.isStationScreen(mc.screen)
                        && !(mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>));
                return true;
            }
            return false;
        });
        add("plan_round", 60, (mc, t) -> {
            int round = Math.max(0, cutsForStone(mc).indexOf(ImmersiveJewelry.id("round")));
            if (t == 6) {
                checks.put("specimen_rack_offers_round", cutsForStone(mc).contains(ImmersiveJewelry.id("round")));
                event(new SceneEvent.Hover("specimen_" + round));
            }
            if (t == 12) shot(mc, "smoketest_wheel_specimen");
            if (t == 14) event(new SceneEvent.Click("specimen_" + round, 0));
            CutWork work = clientWheel(mc).work().orElse(null);
            if (work != null && t > 16) {
                event(new SceneEvent.Hover(null));
                checks.put("wheel_planned_round", work.cut().equals(ImmersiveJewelry.id("round")));
                return true;
            }
            return false;
        });
        add("handle_stroke", 80, (mc, t) -> {
            // The pointer path: take the handle, bring the stone down onto the lap and sweep it across.
            StationView view = WorkstationClient.focusedView().orElse(null);
            if (view == null) return false;
            if (t == 2) grip = view.node("handle").map(n -> new Vector3f(n.scenePosition())).orElse(new Vector3f(5F, 19F, 6F));
            if (grip == null) return false;
            if (t == 2) event(new SceneEvent.Stroke("handle", SceneEvent.Stroke.Phase.START, 0, grip));
            if (t > 2 && t < 50) {
                float down = Math.min(0.15F * (t - 2), 3.2F);
                float across = (float) Math.sin(t * 0.15) * 1.6F;
                event(new SceneEvent.Stroke("handle", SceneEvent.Stroke.Phase.MOVE, 0, new Vector3f(grip).add(across, -down, 0F)));
            }
            if (t == 36) shot(mc, "smoketest_wheel_contact");
            if (t == 50) event(new SceneEvent.Stroke("handle", SceneEvent.Stroke.Phase.END, 0, grip));
            if (t == 62) {
                CutWork work = clientWheel(mc).work().orElse(null);
                checks.put("pointer_stroke_grinds", work != null && work.started());
                return true;
            }
            return false;
        });
        add("grind_half", 20 * 90, (mc, t) -> continuityGrind(mc, t, 0.45F));
        add("leave_mid_cut", 80, (mc, t) -> {
            if (t == 0) releaseKeys(mc);
            if ((t == 4 || t == 24 || t == 44 || t == 64) && WorkstationClient.focusActive()) {
                log("leave_mid_cut escape before t=" + t + " " + focusExitState(mc));
                escape(mc);
                log("leave_mid_cut escape after t=" + t + " " + focusExitState(mc));
            }
            if (t > 40 && !WorkstationClient.focusActive()) {
                CutWork work = clientWheel(mc).work().orElse(null);
                checks.put("leaving_keeps_the_work", work != null && work.started() && !work.sim().contact());
                checks.put("leaving_ends_the_lease", !WorkstationClient.operates(wheel()) && !clientWheel(mc).isOperated());
                timings.put("progress_at_leave_pct", work == null ? -1L : Math.round(work.sim().overallProgress() * 100));
                return true;
            }
            return false;
        });
        reloadCheck("interrupted");
        add("resume_wheel", 80, (mc, t) -> {
            if (t == 2) use(mc, wheel());
            if (t > 20 && WorkstationClient.focusActive() && WorkstationClient.operates(wheel())) {
                checks.put("resume_after_leaving", clientWheel(mc).work().map(CutWork::started).orElse(false));
                return true;
            }
            return false;
        });
        add("grind_rest", 20 * 150, (mc, t) -> continuityGrind(mc, t, 1.01F));
        add("inspect_stone", 80, (mc, t) -> {
            if (t == 0) releaseKeys(mc);
            if (t == 4) shot(mc, "smoketest_wheel_loupe_seq_00_parked");
            if (t == 6) press(mc, WorkstationKeys.INSPECT);
            if (t == 8) shot(mc, "smoketest_wheel_loupe_seq_01_lifting");
            if (t == 11) shot(mc, "smoketest_wheel_loupe_seq_02_mid");
            if (t == 32) {
                shot(mc, "smoketest_wheel_loupe");
                shot(mc, "smoketest_wheel_loupe_seq_03_deployed");
                tap(mc, GLFW.GLFW_KEY_TAB);
            }
            if (t == 36) shot(mc, "smoketest_wheel_loupe_details");
            if (t == 38) {
                checks.put("loupe_overlay_shown", overlayShown());
                key(mc, GLFW.GLFW_KEY_ESCAPE, true);
                key(mc, GLFW.GLFW_KEY_ESCAPE, false);
            }
            if (t == 40) shot(mc, "smoketest_wheel_loupe_seq_04_retracting");
            if (t == 58) shot(mc, "smoketest_wheel_loupe_seq_05_returned");
            if (t == 60) {
                checks.put("escape_closes_only_the_loupe", !overlayShown() && WorkstationClient.focusActive());
                return true;
            }
            return false;
        });
        add("finish_cut", 100, (mc, t) -> {
            if (t == 2) {
                CutWork work = clientWheel(mc).work().orElse(null);
                checks.put("cut_ready_before_finish", work != null && work.sim().ready());
                press(mc, WorkstationKeys.CONFIRM);
            }
            if (t == 8 && clientWheel(mc).work().isPresent()) press(mc, WorkstationKeys.CONFIRM); // accepts a rough result
            if (t > 10 && clientWheel(mc).stone().getItem() instanceof CutGemItem && clientWheel(mc).work().isEmpty()) {
                GemData cut = CutGemItem.data(clientWheel(mc).stone()).orElse(null);
                checks.put("cut_quality", cut == null ? -1F : cut.cutQuality());
                checks.put("cut_is_round", cut != null && ImmersiveJewelry.id("round").equals(cut.cut()));
                checks.put("cut_quality_usable", cut != null && cut.cutQuality() >= 0.5F);
                return true;
            }
            return false;
        });
        add("take_stone", 60, (mc, t) -> {
            if (t == 10) shot(mc, "smoketest_wheel_finished");
            if (t == 12) event(new SceneEvent.Click("stone", 0));
            if (t > 16 && !clientWheel(mc).hasStone()) {
                checks.put("cut_stone_in_inventory", count(mc, ModItems.CUT_GEM.get()) == 1);
                return true;
            }
            return false;
        });
        add("leave_wheel", 60, (mc, t) -> {
            if (t == 2 || t == 22) escape(mc);
            return t > 30 && !WorkstationClient.focusActive();
        });

        // ---------------------------------------------------------------------------------------- the bench
        add("bench_walk_up", 120, (mc, t) -> {
            if (t == 0) stand(mc, bench(), 2.0, 42F);
            if (t == 4) give(mc, JewelryFactory.blank(ModItems.RING_BLANK.get(), JewelryFactory.metal(JewelryDefinitions.client(), GOLD), 0.85F));
            if (t == 10) use(mc, bench());
            if (t == 16) give(mc, new ItemStack(ModItems.JEWELERS_PLIERS.get()));
            if (t == 22) use(mc, bench());
            if (t == 28) server(mc, (server, player) -> handCutGem(player));
            if (t == 34) use(mc, bench());
            if (t == 40) give(mc, new ItemStack(ModItems.POLISHING_COMPOUND.get()));
            if (t == 46) use(mc, bench());
            if (t == 52) give(mc, ItemStack.EMPTY);
            if (t > 56) {
                JewelersBenchBlockEntity b = clientBench(mc);
                boolean ok = b.clamp().is(ModItems.RING_BLANK.get()) && !b.dock().isEmpty() && b.tray(0).is(ModItems.CUT_GEM.get())
                        && b.supply(0).is(ModItems.POLISHING_COMPOUND.get());
                if (ok || t > 100) {
                    checks.put("bench_walk_up_custody", ok);
                    return true;
                }
            }
            return false;
        });
        add("enter_bench", 120, (mc, t) -> {
            if (t == 2 || (t == 60 && !WorkstationClient.focusActive())) use(mc, bench());
            if (t > 20 && WorkstationClient.focusActive() && WorkstationClient.operates(bench())) {
                checks.put("bench_focus_and_lease", true);
                return true;
            }
            return false;
        });
        add("recipe_lookups", 160, ClientSmokeTest::recipeLookups);
        add("folio_design", 80, (mc, t) -> {
            if (t == 4) shot(mc, "smoketest_bench_focus");
            if (t == 6) press(mc, WorkstationKeys.FOLIO);
            if (t == 20) {
                checks.put("folio_overlay_shown", overlayShown());
                shot(mc, "smoketest_bench_folio");
            }
            if (t == 22) press(mc, WorkstationKeys.CONFIRM);
            if (t == 30) press(mc, WorkstationKeys.FOLIO);
            BenchWork work = clientBench(mc).work();
            if (t > 34 && work != null) {
                checks.put("folio_chose_solitaire", ImmersiveJewelry.id("designs/solitaire_ring").equals(work.design()));
                checks.put("folio_closed", !overlayShown());
                chosenFinish = work.finish();
                checks.put("folio_default_finish", chosenFinish != null);
                return true;
            }
            return false;
        });
        add("tweezers_seat", 80, (mc, t) -> {
            if (t == 2) press(mc, WorkstationKeys.TOOL);
            if (t == 8) press(mc, WorkstationKeys.NEXT);
            if (t == 10) {
                // A stone in the tweezers: the turn key turns it, also over a stack JEI could look up (the frame in the clamp).
                event(new SceneEvent.Hover("piece"));
                press(mc, WorkstationKeys.TURN);
                checks.put("station_key_beats_lookup", ClientStations.isStationScreen(mc.screen) && heldTurn() > 0.2F);
            }
            if (t == 12 && ClientStations.isStationScreen(mc.screen)) {
                // One notch of the mouse wheel, through the scene's scroll path (StationBehavior.onScroll), turns it back.
                mc.screen.mouseScrolled(mc.getWindow().getGuiScaledWidth() / 2.0, mc.getWindow().getGuiScaledHeight() / 2.0, 0.0, -1.0);
                checks.put("scroll_turns_held_stone", heldTurn() == 0F);
                event(new SceneEvent.Hover(null));
            }
            if (t == 16) shot(mc, "smoketest_bench_tweezers");
            if (t == 18) press(mc, WorkstationKeys.CONFIRM);
            if (t > 24 && clientBench(mc).socket(0).is(ModItems.CUT_GEM.get())) {
                checks.put("stone_seated_with_tweezers", clientBench(mc).tray(0).isEmpty());
                return true;
            }
            return false;
        });
        if (!ShowcaseCapture.enabled()) add("framing", 200, ClientSmokeTest::framing);
        if (WorkstationArmChecks.visualsEnabled()) add("arm_visuals", 140,
                (mc, t) -> WorkstationArmChecks.visualTick(mc, checks, t));
        add("close_prongs", 20 * 120, ClientSmokeTest::keyboardProngs);
        add("on_to_finish", 60, (mc, t) -> {
            if (t == 0) releaseKeys(mc);
            if (t == 6) {
                shot(mc, "smoketest_bench_prongs_closed");
                SettingSim sim = clientBench(mc).work() == null ? null : clientBench(mc).work().setting();
                checks.put("all_prongs_secured", sim != null && sim.allSecured());
            }
            if (t == 8) press(mc, WorkstationKeys.CONFIRM);
            BenchWork work = clientBench(mc).work();
            if (t > 12 && work != null && work.stage() == BenchWork.Stage.FINISHING) {
                checks.put("confirm_moves_on_to_finish", true);
                return true;
            }
            return false;
        });
        add("finish_by_hand", 20 * 90, ClientSmokeTest::keyboardFinish);
        add("ring_result", 80, (mc, t) -> {
            if (t == 0) releaseKeys(mc);
            if (!"NONE".equals(String.valueOf(behaviourField(bench(), "tool")))) {
                if (t % 5 == 2) press(mc, WorkstationKeys.TOOL);
                return false;
            }
            if (resultAt < 0) resultAt = t;
            if (WorkstationContinuityChecks.enabled() && t == resultAt + 8)
                shot(mc, "smoketest_bench_completed_design_closeup");
            if (t == resultAt + 16) shot(mc, "smoketest_bench_finished");
            if (t == resultAt + 18) {
                JewelryData ring = JewelryData.get(clientBench(mc).clamp()).orElse(null);
                checks.put("ring_made", ring != null && clientBench(mc).clamp().is(ModItems.RING.get()));
                if (ring != null) {
                    checks.put("ring_setting_quality", ring.settingQuality());
                    checks.put("ring_workmanship", ring.workmanship());
                    checks.put("ring_design_and_finish", ImmersiveJewelry.id("designs/solitaire_ring").equals(ring.design())
                            && chosenFinish != null && chosenFinish.equals(ring.finish()) && ring.gems().size() == 1);
                    checks.put("ring_defects", ring.defects().toString());
                }
                checks.put("supplies_used_once", clientBench(mc).supply(0).isEmpty());
                checks.put("pliers_stay_docked", !clientBench(mc).dock().isEmpty());
                return true;
            }
            return false;
        });
        add("bench_loupe", 60, (mc, t) -> {
            if (t == 1) shot(mc, "smoketest_bench_loupe_seq_00_parked");
            if (t == 2) press(mc, WorkstationKeys.INSPECT);
            if (t == 4) shot(mc, "smoketest_bench_loupe_seq_01_lifting");
            if (t == 7) shot(mc, "smoketest_bench_loupe_seq_02_mid");
            if (t == 30) {
                checks.put("bench_loupe_shown", overlayShown());
                shot(mc, "smoketest_bench_loupe");
                shot(mc, "smoketest_bench_loupe_seq_03_deployed");
                if (WorkstationContinuityChecks.enabled()) shot(mc, "smoketest_bench_completed_loupe_closeup");
            }
            if (t == 32) {
                key(mc, GLFW.GLFW_KEY_ESCAPE, true);
                key(mc, GLFW.GLFW_KEY_ESCAPE, false);
            }
            if (t == 34) shot(mc, "smoketest_bench_loupe_seq_04_retracting");
            if (t == 48) shot(mc, "smoketest_bench_loupe_seq_05_returned");
            return t > 50;
        });
        add("take_ring", 80, (mc, t) -> {
            if (t == 2) event(new SceneEvent.Click("piece", 0));
            if (t > 6 && clientBench(mc).clamp().isEmpty()) {
                checks.put("ring_in_inventory", count(mc, ModItems.RING.get()) == 1);
                return true;
            }
            return false;
        });
        // The folio's typing, the staging drawer and the working side, through real keys.
        add("beta11_folio_search", 80, ClientSmokeTest::folioSearch);
        add("beta11_drawer", 180, ClientSmokeTest::stagingDrawer);
        add("beta11_working_side", 60, ClientSmokeTest::workingSide);
        if (WorkstationDesignChecks.enabled()) add("design_gallery", 280,
                (mc, t) -> WorkstationDesignChecks.tick(mc, checks, t));
        add("leave_bench", 60, (mc, t) -> {
            if (t == 2 || t == 22) escape(mc);
            if (t > 40) {
                checks.put("bench_exit_restores", !WorkstationClient.focusActive() && mc.screen == null && !WorkstationClient.operates(bench()));
                return true;
            }
            return false;
        });

        if (ShowcaseCapture.enabled()) return;
        if (System.getenv("IJ_WORKSHOP_ART") != null) {
            wornViews();
            return;
        }

        // ---------------------------------------------------------------------------------------- accessibility
        add("accessible_wheel", 20 * 20, ClientSmokeTest::accessibleWheel);
        add("jade", 80, (mc, t) -> {
            if (t == 0) {
                mc.options.hideGui = false;
                stand(mc, wheel(), 2.2, 38F);
            }
            if (t == 24) {
                checks.put("jade_loaded", net.neoforged.fml.ModList.get().isLoaded("jade"));
                shot(mc, "smoketest_jade_wheel");
            }
            if (t == 26) stand(mc, bench(), 2.2, 27F);
            if (t == 50) shot(mc, "smoketest_jade_bench");
            return t > 52;
        });

        // ---------------------------------------------------------------------------------------- reference screens
        add("handbook", 60, (mc, t) -> {
            if (t == 0) {
                mc.getToasts().clear();
                com.otectus.immersivejewelry.client.guide.HandbookNavigator.openBook();
            }
            if (t == 20) shot(mc, "smoketest_handbook_landing");
            if (t == 22) com.otectus.immersivejewelry.client.guide.HandbookNavigator.openEntry(ImmersiveJewelry.id("wheel/wheel"), 0);
            if (t == 34) shot(mc, "smoketest_handbook_wheel");
            if (t == 36) com.otectus.immersivejewelry.client.guide.HandbookNavigator.openEntry(ImmersiveJewelry.id("setting/bench"), 0);
            if (t == 48) shot(mc, "smoketest_handbook_bench");
            if (t == 50) mc.setScreen(null);
            return t > 52;
        });
        if (System.getenv("IJ_GUI_MATRIX") != null) {
            for (int selectedScale : new int[]{1, 2, 3, 4, 0}) {
                add("gui_scale_" + selectedScale, 250, (mc, t) -> {
                    String name = "smoketest_gui_" + selectedScale + "_";
                    if (t == 0) {
                        guiScale = mc.options.guiScale().get();
                        sizeWindow(mc, 1600, 1000);
                    }
                    if (t == 8) {
                        mc.options.guiScale().set(selectedScale);
                        mc.resizeDisplay();
                        mc.setScreen(new ItemSheet());
                    }
                    if (t == 16) {
                        checks.put(name + "actual", mc.getWindow().getGuiScale());
                        shot(mc, name + "items");
                    }
                    if (t == 18) mc.setScreen(new TooltipSheet(0));
                    if (t == 24) shot(mc, name + "tooltips");
                    if (t == 26) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
                    if (t == 32) shot(mc, name + "inventory");
                    if (t == 34) mc.setScreen(new ProfessionSheet(mc));
                    if (t == 42) shot(mc, name + "professions");
                    if (t == 44) {
                        mc.setScreen(null);
                        jei(DesignCategory.TYPE);
                    }
                    if (t == 54) shot(mc, name + "jei");
                    if (t == 56) {
                        mc.setScreen(null);
                        com.otectus.immersivejewelry.client.guide.HandbookNavigator.openEntry(ImmersiveJewelry.id("setting/bench"), 0);
                    }
                    if (t == 68) shot(mc, name + "guide");
                    if (t == 70) {
                        mc.setScreen(null);
                        stand(mc, wheel(), 2.2, 38F);
                        give(mc, piece(JewelryDefinitions.client(), "ring", "diamond", "round", GOLD, "polished", .9F));
                    }
                    if (t == 88) shot(mc, name + "jade_hand_hotbar");
                    if (t == 90) {
                        server(mc, (server, player) -> player.setGameMode(GameType.CREATIVE));
                    }
                    if (t == 105) {
                        var inventory = new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(
                                mc.player, mc.level.enabledFeatures(), false);
                        mc.setScreen(inventory);
                        // Vanilla exposes no public tab selection API on this screen. Match by parameter type.
                        var tab = com.otectus.immersivejewelry.registry.ModCreativeTabs.MAIN.get();
                        var select = java.util.Arrays.stream(inventory.getClass().getDeclaredMethods())
                                .filter(m -> m.getReturnType() == void.class && m.getParameterCount() == 1
                                        && m.getParameterTypes()[0] == net.minecraft.world.item.CreativeModeTab.class
                                        && !m.isSynthetic() && !java.lang.reflect.Modifier.isStatic(m.getModifiers()))
                                .findFirst().orElseThrow();
                        try {
                            select.setAccessible(true);
                            select.invoke(inventory, tab);
                        } catch (ReflectiveOperationException e) {
                            throw new IllegalStateException(e);
                        }
                        checks.put(name + "creative_tab", mc.screen == inventory && !tab.getDisplayItems().isEmpty());
                    }
                    if (t == 115) shot(mc, name + "creative");
                    if (t == 118) {
                        mc.setScreen(null);
                        stand(mc, bench(), 2.2, 38F);
                        // This is the disposable display sample. Inventory.add can reselect the hotbar slot.
                        server(mc, (server, player) -> player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
                    }
                    if (t == 134) {
                        var advancements = mc.player.connection.getAdvancements();
                        var root = advancements.get(ImmersiveJewelry.id("root"));
                        checks.put(name + "advancement_root", root != null);
                        mc.setScreen(new net.minecraft.client.gui.screens.advancements.AdvancementsScreen(advancements));
                        if (root != null) advancements.setSelectedTab(root, true);
                    }
                    if (t == 145) shot(mc, name + "advancement");
                    if (t == 148) mc.setScreen(new ArtSheet());
                    if (t == 158) shot(mc, name + "contexts");
                    if (t == 160) {
                        mc.setScreen(null);
                        if (com.otectus.immersivejewelry.client.presentation.OptionalLibraries.ponder())
                            com.otectus.immersivejewelry.client.guide.HandbookNavigator.watch(
                                    com.otectus.immersivejewelry.client.guide.Lessons.FIRST_PIECE,
                                    ImmersiveJewelry.id("start/first_piece"), 4);
                    }
                    if (t == 216 && com.otectus.immersivejewelry.client.presentation.OptionalLibraries.ponder()) {
                        checks.put(name + "ponder_open", mc.screen instanceof net.createmod.ponder.foundation.ui.AbstractPonderScreen);
                        shot(mc, name + "ponder");
                    }
                    if (t == 220) {
                        mc.setScreen(null);
                        mc.options.guiScale().set(guiScale);
                        sizeWindow(mc, 1280, 720);
                        mc.resizeDisplay();
                    }
                    return t > 228;
                });
            }
        }
        add("worn_switches", 90, (mc, t) -> WornSheet.checkSwitches(t));
        add("sheets", 160, (mc, t) -> {
            if (t == 0) mc.setScreen(new TooltipSheet(0));
            if (t == 10) shot(mc, "smoketest_tooltips");
            if (t == 12) {
                ClientHooks.shiftDown = () -> true;
                mc.setScreen(new TooltipSheet(1));
            }
            if (t == 22) {
                shot(mc, "smoketest_tooltips_shift");
                ClientHooks.shiftDown = Screen::hasShiftDown;
            }
            if (t == 24) mc.setScreen(new ItemSheet());
            if (t == 36) shot(mc, "smoketest_items");
            if (t == 38) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            if (t == 50) shot(mc, "smoketest_inventory");
            if (t == 52) {
                checks.put("art_models", ArtSheet.checkModels(mc));
                mc.setScreen(new ArtSheet());
            }
            if (t == 68) shot(mc, "smoketest_art");
            if (t == 70) mc.setScreen(new ProfessionSheet(mc));
            if (t == 86) shot(mc, "smoketest_professions");
            if (t == 88) mc.setScreen(null);
            return t > 90;
        });
        wornViews();
        add("jei", 100, (mc, t) -> {
            if (t == 0) checks.put("jei_runtime", SmokeJeiPlugin.runtime != null);
            if (t == 2) jei(GemCuttingCategory.TYPE);
            if (t == 18) shot(mc, "smoketest_jei_cutting");
            if (t == 20) jei(DesignCategory.TYPE);
            if (t == 36) shot(mc, "smoketest_jei_designs");
            if (t == 38) jei(ReferenceCategory.FINISHING);
            if (t == 54) shot(mc, "smoketest_jei_finishing");
            if (t == 56) jei(ReferenceCategory.REWORKING);
            if (t == 72) shot(mc, "smoketest_jei_reworking");
            if (t == 74) mc.setScreen(null);
            return t > 76;
        });
        add("jewelry_slots", 40, (mc, t) -> {
            boolean builtin = com.otectus.immersivejewelry.equipment.JewelryEquipment.builtinActive();
            if (t == 2 && builtin) {
                com.otectus.immersivejewelry.network.ModNetwork.sendToServer(new com.otectus.immersivejewelry.network.packet.OpenJewelrySlotsPacket());
            }
            if (t == 14 && builtin) {
                checks.put("equipment_screen", mc.screen instanceof com.otectus.immersivejewelry.client.screen.JewelrySlotsScreen);
                shot(mc, "smoketest_jewelry_slots");
            }
            if (t == 16 && builtin) mc.player.closeContainer();
            return t > 18;
        });
        // The stations' own focus: the HUD and F1, the cursor stack, a broken scene, a lost window.
        WorkstationFocusChecks.addPhases();
        if (System.getenv("IJ_WORLD_ITEMS") != null) {
            add("world_items", 180, (mc, t) -> {
                BlockPos pos = base.offset(-3, 0, 3);
                if (t == 0 || t == 38) {
                    var block = t == 0 ? ModBlocks.LAPIDARY_WHEEL.get() : ModBlocks.JEWELERS_BENCH.get();
                    server(mc, (server, player) -> {
                        var level = server.overworld();
                        level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(StationBlock.FACING, Direction.SOUTH));
                        level.setBlockAndUpdate(pos.west(), Blocks.OAK_PLANKS.defaultBlockState());
                        level.setBlockAndUpdate(pos.east(), Blocks.OAK_PLANKS.defaultBlockState());
                        level.setBlockAndUpdate(pos.above(), Blocks.OAK_PLANKS.defaultBlockState());
                    });
                    stand(mc, pos, 2.4, 24F);
                }
                if (t == 23 || t == 61) {
                    String id = t == 23 ? "wheel" : "bench";
                    checks.put(id + "_ceiling_selection", mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
                            && hit.getBlockPos().equals(pos) && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK);
                    shot(mc, "smoketest_" + id + "_outline");
                    server(mc, (server, player) -> server.overworld().destroyBlock(pos, false));
                }
                if (t == 27 || t == 65) {
                    String id = t == 27 ? "wheel" : "bench";
                    checks.put(id + "_destroyed", mc.level.getBlockEntity(pos) == null && mc.level.isEmptyBlock(pos));
                    shot(mc, "smoketest_" + id + "_particles");
                }
                if (t == 78) {
                    server(mc, (server, player) -> {
                        var level = server.overworld();
                        level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
                        ItemStack ring = piece(JewelryDefinitions.server(), "ring", "ruby", "round", GOLD, "polished", .9F);
                        var frame = new net.minecraft.world.entity.decoration.ItemFrame(level, pos.above().south(), Direction.SOUTH);
                        frame.setItem(ring.copy(), false);
                        level.addFreshEntity(frame);
                        var drop = new net.minecraft.world.entity.item.ItemEntity(level, pos.getX()+.5, pos.getY()+.1, pos.getZ()+1.55, ring);
                        drop.setDeltaMovement(0, 0, 0);
                        drop.setNeverPickUp();
                        level.addFreshEntity(drop);
                    });
                    stand(mc, pos, 2.55, 15F);
                }
                if (t == 101) {
                    var box = new net.minecraft.world.phys.AABB(pos).inflate(1.8);
                    checks.put("world_ring_in_frame", mc.level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, box)
                            .stream().anyMatch(frame -> frame.getItem().is(ModItems.RING.get())));
                    checks.put("world_ring_dropped", mc.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box)
                            .stream().anyMatch(drop -> drop.getItem().is(ModItems.RING.get())));
                    shot(mc, "smoketest_world_frame");
                    stand(mc, pos, 2.55, 48F);
                }
                if (t == 119 || t == 136) shot(mc, "smoketest_world_drop_" + t);
                return t > 140;
            });
        }
    }

    static void add(String name, int timeout, Step step) {
        SCRIPT.add(new Phase(name, timeout, step));
    }

    // ================================================================================================ the reference players

    private static boolean continuityGrind(Minecraft mc, int t, float share) {
        if (t == 0) WorkstationContinuityChecks.begin();
        WorkstationContinuityChecks.clientTick(mc);
        boolean done = keyboardGrind(mc, t, share);
        if (done) WorkstationContinuityChecks.pause(checks);
        return done;
    }

    /**
     * Grinds with the keyboard frontend, the way a player using it would: the collar turned ({@code NEXT}) to the face
     * the plan asks for next, contact held with {@code APPLY} (the assisted sweep moves the stone), short touches near the
     * face's depth because what the server reports trails a few ticks behind, the cup ({@code COOL}) when the stone runs
     * warm. Stops at {@code share} of the planned removal, or when every face sits inside its window.
     */
    private static boolean keyboardGrind(Minecraft mc, int t, float share) {
        CutWork work = clientWheel(mc).work().orElse(null);
        if (work == null) return false;
        FacetSim sim = work.sim();
        FacetParams p = work.params();
        if (t % 400 == 200) shot(mc, "smoketest_wheel_grinding");
        int target = -1;
        for (int i : p.order()) {
            if (sim.depth(i) < p.target()[i] - p.window() * 0.3F) {
                target = i;
                break;
            }
        }
        if (sim.overallProgress() >= share || target < 0) {
            hold(mc, WorkstationKeys.APPLY, false);
            return !sim.contact();
        }
        if (sim.hot()) {
            hold(mc, WorkstationKeys.APPLY, false);
            if (!sim.contact() && t - lastAction > 20) {
                press(mc, WorkstationKeys.COOL);
                lastAction = t;
                cools++;
            }
            return false;
        }
        if (sim.region() != target) {
            hold(mc, WorkstationKeys.APPLY, false);
            if (!sim.contact() && t - lastAction > 8) {
                press(mc, WorkstationKeys.NEXT);
                lastAction = t;
            }
            return false;
        }
        float depth = sim.depth(target);
        float aim = p.target()[target];
        if (depth < aim - p.window() * 1.6F) hold(mc, WorkstationKeys.APPLY, true);
        else hold(mc, WorkstationKeys.APPLY, t % 12 < 4);
        return false;
    }

    /**
     * Closes every prong with the keyboard: the pliers ({@code TOOL}), {@code NEXT} round to the prong the setting order
     * asks for, {@code APPLY} to grip and {@code LOWER} to squeeze; the last part in short squeezes, then let go.
     */
    private static boolean keyboardProngs(Minecraft mc, int t) {
        BenchWork work = clientBench(mc).work();
        if (work == null || work.setting() == null) return false;
        SettingSim sim = work.setting();
        if (!"PLIERS".equals(String.valueOf(behaviourField(bench(), "tool")))) {
            releaseKeys(mc);
            if (t % 6 == 0) press(mc, WorkstationKeys.TOOL);
            return false;
        }
        if (t % 300 == 150) shot(mc, "smoketest_bench_prong_work");
        if (t == 90) shot(mc, "smoketest_bench_pliers");
        float tol = sim.params().tolerance();
        int targeted = (Integer) behaviourField(bench(), "targetPoint");
        if (sim.gripping()) {
            float c = sim.closure(0, sim.gripPoint());
            if (c >= 1F + tol * 0.4F) {
                hold(mc, WorkstationKeys.LOWER, false);
                hold(mc, WorkstationKeys.APPLY, false);
            } else {
                hold(mc, WorkstationKeys.APPLY, true);
                hold(mc, WorkstationKeys.LOWER, c < 0.55F || t % 6 == 0);
            }
            return false;
        }
        int open = sim.recommended(0);
        if (open < 0) {
            releaseKeys(mc);
            return work.committed();
        }
        if (targeted != open) {
            releaseKeys(mc);
            if (t - lastAction > 4) {
                press(mc, WorkstationKeys.NEXT);
                lastAction = t;
            }
            return false;
        }
        hold(mc, WorkstationKeys.APPLY, true);
        hold(mc, WorkstationKeys.LOWER, true);
        return false;
    }

    /** Finishes the piece by hand: the tool the finish calls for, {@code APPLY} held (assisted rubbing round the piece). */
    private static boolean keyboardFinish(Minecraft mc, int t) {
        JewelersBenchBlockEntity bench = clientBench(mc);
        BenchWork work = bench.work();
        if (work == null) {
            releaseKeys(mc);
            return bench.clamp().is(ModItems.RING.get());
        }
        SurfaceSim surface = work.surface();
        if (surface == null) return false;
        int id = surface.params().mode().tool(surface.phase());
        String wanted = id == SurfaceParams.TOOL_CLOTH ? "CLOTH" : id == SurfaceParams.TOOL_BURNISHER ? "BURNISHER" : "BRUSH";
        if (!wanted.equals(String.valueOf(behaviourField(bench(), "tool")))) {
            releaseKeys(mc);
            if (t - lastAction > 6) {
                press(mc, WorkstationKeys.TOOL);
                lastAction = t;
            }
            return false;
        }
        hold(mc, WorkstationKeys.APPLY, true);
        if (t % 200 == 100) shot(mc, "smoketest_bench_finishing");
        return false;
    }

    /** The bench shot at other window shapes and GUI scales while focused (the framing must hold up). */
    private static boolean framing(Minecraft mc, int t) {
        if (t == 0) guiScale = mc.options.guiScale().get();
        if (t == 2) sizeWindow(mc, 1024, 768);
        if (t == 40) {
            checks.put("framing_4x3_framebuffer", mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight());
            shot(mc, "smoketest_bench_4x3");
        }
        if (t == 42) sizeWindow(mc, 1600, 600);
        if (t == 80) {
            checks.put("framing_wide_framebuffer", mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight());
            shot(mc, "smoketest_bench_wide");
        }
        if (t == 82) {
            sizeWindow(mc, 1280, 720);
            mc.options.guiScale().set(4);
            mc.resizeDisplay();
        }
        if (t == 120) shot(mc, "smoketest_bench_gui4");
        if (t == 122) {
            mc.options.guiScale().set(guiScale);
            mc.resizeDisplay();
        }
        if (t == 140) {
            checks.put("framing_kept_focus", WorkstationClient.focusActive() && WorkstationClient.operates(bench()));
            return true;
        }
        return false;
    }

    /**
     * The accessibility options together: no zoom, instant transitions, numeric guide, high contrast, larger targets,
     * hands off. A second stone mounted at the wheel, the cut planned from the keyboard ({@code TOOL} cycles the rack),
     * a little grinding, then left on the wheel as a work in progress.
     */
    private static boolean accessibleWheel(Minecraft mc, int t) {
        if (t == 0) {
            stand(mc, wheel(), 2.0, 40F);
            give(mc, new ItemStack(Items.EMERALD));
            setAccessible(true);
        }
        if (t == 8) use(mc, wheel());
        if (t == 14) give(mc, ItemStack.EMPTY);
        if (t == 20) use(mc, wheel());
        if (t > 20 && t < 60 && WorkstationClient.focusActive() && enteredAt < 0) {
            enteredAt = t;
            checks.put("instant_transition_ticks", t - 20);
        }
        if (enteredAt > 0) {
            int s = t - enteredAt;
            if (s == 6) press(mc, WorkstationKeys.TOOL);
            if (s == 14) checks.put("keyboard_planned_cut", clientWheel(mc).work().isPresent());
            if (s == 16) hold(mc, WorkstationKeys.APPLY, true);
            if (s == 70) shot(mc, "smoketest_wheel_accessible");
            if (s == 72) hold(mc, WorkstationKeys.APPLY, false);
            if (s == 90) escape(mc);
            if (s == 110 && WorkstationClient.focusActive()) escape(mc);
            if (s > 120 && !WorkstationClient.focusActive()) {
                setAccessible(false);
                checks.put("accessible_work_left_in_progress", clientWheel(mc).work().map(CutWork::started).orElse(false));
                return true;
            }
        }
        if (t > 300) setAccessible(false);
        return false;
    }

    private static void setAccessible(boolean on) {
        ClientConfig.NO_ZOOM.set(on);
        ClientConfig.INSTANT_TRANSITIONS.set(on);
        ClientConfig.NUMERIC_GUIDE.set(on);
        ClientConfig.HIGH_CONTRAST_MINIGAMES.set(on);
        ClientConfig.LARGER_TARGETS.set(on);
        ClientConfig.WORKSTATION_HANDS.set(!on);
        SceneLoader.INSTANCE.refresh();
    }

    // ================================================================================================ beta 11

    private static int inventoryTotal(Minecraft mc) {
        int n = 0;
        if (mc.player != null) for (ItemStack s : mc.player.getInventory().items) n += s.getCount();
        return n;
    }

    private static int typedTotal = -1;

    /**
     * The folio's search field owns the keyboard: the search key focuses it, letters that are station, help, drop and close keys
     * elsewhere (E, B, H, Q, R, D) are text, Unicode arrives as characters, the first Escape leaves the field and only the second
     * closes the folio. Keys go through Minecraft's keyboard handler, characters through its character callback.
     */
    private static boolean folioSearch(Minecraft mc, int t) {
        if (t == 2) press(mc, WorkstationKeys.FOLIO);
        if (t == 8) {
            checks.put("b11_folio_open", overlayShown());
            tap(mc, GLFW.GLFW_KEY_SLASH);
        }
        if (t == 12) {
            checks.put("b11_search_focused", WorkstationClient.textInputActive());
            typedTotal = inventoryTotal(mc);
        }
        if (t == 14) for (char c : "ebhqrd".toCharArray()) type(mc, c);
        if (t == 16) {
            typedChar(mc, 0x00E9);
            typedChar(mc, 0x0436);
            typedChar(mc, 0x1F48E);
        }
        if (t == 24) {
            checks.put("b11_typing_keeps_folio", overlayShown() && WorkstationClient.textInputActive());
            checks.put("b11_typing_keeps_station", WorkstationClient.focusActive() && WorkstationClient.operates(bench())
                    && ClientStations.isStationScreen(mc.screen));
            checks.put("b11_typing_drops_nothing", inventoryTotal(mc) == typedTotal);
            shot(mc, "smoketest_bench_folio_search");
            tap(mc, GLFW.GLFW_KEY_ESCAPE);
        }
        if (t == 30) {
            checks.put("b11_escape_blurs_first", overlayShown() && !WorkstationClient.textInputActive());
            tap(mc, GLFW.GLFW_KEY_ESCAPE);
        }
        if (t == 38) {
            checks.put("b11_second_escape_closes", !overlayShown() && WorkstationClient.focusActive());
            return true;
        }
        return false;
    }

    /**
     * The staging drawer: its list by key, opened from the list, a stack the work area has no place for shift-clicked in (the
     * behaviour asks the library's hasRoomFor; the server moves it), the host state reading the bench's own array, the stack
     * back to the inventory from the list, and the drawer shut again.
     */
    private static boolean stagingDrawer(Minecraft mc, int t) {
        JewelersBenchBlockEntity b = clientBench(mc);
        StationView view = WorkstationClient.focusedView().orElse(null);
        if (t == 2) server(mc, (server, player) -> player.getInventory().add(new ItemStack(ModItems.FINE_PLIERS.get())));
        if (t == 8) press(mc, WorkstationKeys.DRAWER);
        if (t == 14) {
            checks.put("b11_drawer_list_shown", overlayShown());
            press(mc, WorkstationKeys.TOOL);
        }
        if (t == 40) {
            checks.put("b11_drawer_opened", b.drawerOpen());
            escape(mc);
        }
        if (t == 50 && view != null && mc.player != null) {
            int slot = -1;
            for (int i = 0; i < mc.player.getInventory().items.size(); i++) {
                if (mc.player.getInventory().items.get(i).is(ModItems.FINE_PLIERS.get())) slot = i;
            }
            int from = slot;
            ItemStack stack = from < 0 ? ItemStack.EMPTY : mc.player.getInventory().items.get(from).copy();
            checks.put("b11_room_for_pliers", view.hasRoomFor(stack));
            WorkstationClient.behaviourAt(view.pos()).ifPresent(bh -> checks.put("b11_shift_in_taken", from >= 0 && bh.onInventoryShiftClick(view, from, stack)));
        }
        if (t == 80) {
            checks.put("b11_staged_in_drawer", b.staged(0).is(ModItems.FINE_PLIERS.get()));
            checks.put("b11_staged_stack_has_a_place", StagingDrawerChecks.inside(b.stagedPose(0)));
            shot(mc, "smoketest_bench_drawer_open");
            press(mc, WorkstationKeys.DRAWER);
        }
        if (t == 86) press(mc, WorkstationKeys.APPLY);
        if (t == 110) {
            checks.put("b11_drawer_list_to_inventory", b.staged(0).isEmpty() && count(mc, ModItems.FINE_PLIERS.get()) == 1);
            press(mc, WorkstationKeys.TOOL);
        }
        if (t == 140) {
            checks.put("b11_drawer_shut", !b.drawerOpen());
            escape(mc);
        }
        return t > 150;
    }

    /** The left working side mirrors the camera across the block's middle while nothing is pressed, and back. */
    private static boolean workingSide(Minecraft mc, int t) {
        StationView view = WorkstationClient.focusedView().orElse(null);
        if (view == null) return t > 10;
        if (t == 2) ClientConfig.WORKING_SIDE.set(ClientConfig.WorkingSide.LEFT);
        if (t == 20) {
            checks.put("b11_mirror_left", view.cameraMirror() == 8F);
            shot(mc, "smoketest_bench_left_side");
            ClientConfig.WORKING_SIDE.set(ClientConfig.WorkingSide.RIGHT);
        }
        if (t == 40) {
            checks.put("b11_mirror_back", Float.isNaN(view.cameraMirror()));
            return true;
        }
        return false;
    }

    private static void tap(Minecraft mc, int code) {
        key(mc, code, true);
        key(mc, code, false);
    }

    /** A letter as a real key gives it: the key down, its character, the key up. */
    private static void type(Minecraft mc, char c) {
        int code = GLFW.GLFW_KEY_A + (c - 'a');
        key(mc, code, true);
        typedChar(mc, c);
        key(mc, code, false);
    }

    /** A character through Minecraft's own character callback (the path an IME's text takes too). */
    private static void typedChar(Minecraft mc, int codePoint) {
        try {
            var m = net.minecraft.client.KeyboardHandler.class.getDeclaredMethod("charTyped", long.class, int.class, int.class);
            m.setAccessible(true);
            m.invoke(mc.keyboardHandler, mc.getWindow().getWindow(), codePoint, 0);
        } catch (ReflectiveOperationException e) {
            checks.put("char_probe", e.toString());
        }
    }

    // ================================================================================================ input helpers

    static void event(SceneEvent event) {
        StationView view = WorkstationClient.focusedView().orElse(null);
        if (view == null) return;
        WorkstationClient.behaviourAt(view.pos()).ifPresent(b -> b.onEvent(view, event));
    }

    static void press(Minecraft mc, KeyMapping key) {
        hold(mc, key, true);
        hold(mc, key, false);
    }

    /** Holds or lets go of a key mapping through Minecraft's own keyboard handler (the path a real key takes). */
    static void hold(Minecraft mc, KeyMapping mapping, boolean down) {
        int code = mapping.getKey().getValue();
        if (held.contains(code) == down) return;
        if (down && !WorkstationClient.focusActive()) return; // never type into the world (T is chat there)
        if (down) held.add(code);
        else held.remove(code);
        key(mc, code, down);
    }

    static void key(Minecraft mc, int code, boolean down) {
        mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), code, 0, down ? GLFW.GLFW_PRESS : GLFW.GLFW_RELEASE, 0);
    }

    static void releaseKeys(Minecraft mc) {
        for (int code : List.copyOf(held)) {
            held.remove(code);
            key(mc, code, false);
        }
    }

    /**
     * Escape, as pressed at a station: closes an overlay first, otherwise leaves the station. Only while focused: in the
     * world Escape opens the pause menu, which would pause the integrated server under the agent.
     */
    static void escape(Minecraft mc) {
        releaseKeys(mc);
        if (!WorkstationClient.focusActive()) return;
        key(mc, GLFW.GLFW_KEY_ESCAPE, true);
        key(mc, GLFW.GLFW_KEY_ESCAPE, false);
    }

    private static String focusExitState(Minecraft mc) {
        return "overlay=" + overlayShown() + " focused=" + WorkstationClient.focusActive()
                + " screen=" + (mc.screen == null ? "-" : mc.screen.getClass().getSimpleName());
    }

    /** Whether the focused station shows a screen overlay (the loupe, the folio, the drawer's list). */
    private static boolean overlayShown() {
        return FocusScreen.covered();
    }

    /**
     * Recipe lookups and carrying at the bench, before any work: the stack under the pointer for recipe viewers (a tray stone);
     * JEI's show-recipe key over it (the turn key too, which has nothing to turn with empty tweezers) opens JEI's page as
     * a child screen that keeps the station and its lease, with no key reaching the covered station, and Escape returns
     * to the station; JEI lays nothing over the station; a stack taken from the inventory strip shows where it would go over a
     * placement node (one that takes items); the strip lists only what the bench can use.
     */
    private static boolean recipeLookups(Minecraft mc, int t) {
        JewelersBenchBlockEntity b = clientBench(mc);
        StationView view = WorkstationClient.focusedView().orElse(null);
        if (t < 40) event(new SceneEvent.Hover("tray_0")); // the scene reports its own hover changes too: keep ours
        if (t == 6) {
            checks.put("lookup_tray_stone", !b.tray(0).isEmpty() && ItemStack.matches(WorkstationClient.stackUnderCursor(), b.tray(0)));
            // JEI has no GUI on the station's screen: its list and bookmarks are not laid over the work.
            checks.put("no_jei_list_over_station", SmokeJeiPlugin.runtime != null
                    && !SmokeJeiPlugin.runtime.getIngredientListOverlay().isListDisplayed());
        }
        if (t == 8) {
            key(mc, GLFW.GLFW_KEY_R, true);
            key(mc, GLFW.GLFW_KEY_R, false);
        }
        boolean page = mc.screen instanceof mezz.jei.api.runtime.IRecipesGui;
        if (t == 30) {
            checks.put("jei_key_opens_page_over_station", page && WorkstationClient.focusActive() && WorkstationClient.operates(bench()));
            shot(mc, "smoketest_bench_jei_child");
            if (page) {
                // The apply key goes to JEI's page: read at once, before the next tick lets every held key go anyway.
                key(mc, GLFW.GLFW_KEY_SPACE, true);
                checks.put("no_station_keys_under_child_screen", !Boolean.TRUE.equals(behaviourField(bench(), "keyApply")));
                key(mc, GLFW.GLFW_KEY_SPACE, false);
            }
        }
        if (t == 34 && page) {
            key(mc, GLFW.GLFW_KEY_ESCAPE, true);
            key(mc, GLFW.GLFW_KEY_ESCAPE, false);
        }
        if (t == 50) {
            checks.put("back_at_station_after_jei", ClientStations.isStationScreen(mc.screen) && WorkstationClient.focusActive()
                    && WorkstationClient.operates(bench()));
            event(new SceneEvent.Hover(null));
            ItemStack spare = b.tray(0).copy();
            server(mc, (server, player) -> {
                player.getInventory().add(spare);
                player.getInventory().add(new ItemStack(Items.DIRT));
            });
        }
        if (t == 58 && view != null) {
            for (int slot = 0; slot < mc.player.getInventory().items.size(); slot++) {
                if (mc.player.getInventory().items.get(slot).is(ModItems.CUT_GEM.get())) {
                    view.takeFromInventory(slot);
                    break;
                }
            }
        }
        if (t > 60 && t < 92) event(new SceneEvent.Hover("tray_1"));
        if (t == 72) {
            checks.put("carried_from_strip", mc.player.containerMenu.getCarried().is(ModItems.CUT_GEM.get()));
            checks.put("placement_hint_tray_1", "Target[group=tray, index=1]".equals(String.valueOf(behaviourCall(bench(), "placement", b))));
            shot(mc, "smoketest_bench_place_hint");
        }
        if (t == 92 && view != null) {
            view.putAwayCarried();
            event(new SceneEvent.Hover(null));
        }
        if (t == 100) key(mc, GLFW.GLFW_KEY_TAB, true);
        if (t == 101) key(mc, GLFW.GLFW_KEY_TAB, false);
        if (t == 112) shot(mc, "smoketest_bench_drawer");
        if (t == 114) {
            key(mc, GLFW.GLFW_KEY_TAB, true);
            key(mc, GLFW.GLFW_KEY_TAB, false);
        }
        if (t == 120) {
            checks.put("put_away_after_hint", mc.player.containerMenu.getCarried().isEmpty());
            server(mc, (server, player) -> {
                player.getInventory().clearOrCountMatchingItems(s -> s.is(ModItems.CUT_GEM.get()), 1, player.inventoryMenu.getCraftSlots());
                player.getInventory().clearOrCountMatchingItems(s -> s.is(Items.DIRT), 1, player.inventoryMenu.getCraftSlots());
            });
        }
        return t > 126;
    }

    /** How far the bench's tweezers have turned the stone they hold (radians), or -1. */
    private static float heldTurn() {
        return behaviourField(bench(), "heldTurn") instanceof Float turn ? turn : -1F;
    }

    /** A private method of the station's behaviour, called (test-only probe); null when it is missing or fails. */
    @Nullable
    private static Object behaviourCall(BlockPos pos, String name, Object... args) {
        Object behaviour = WorkstationClient.behaviourAt(pos).orElse(null);
        for (Class<?> c = behaviour == null ? null : behaviour.getClass(); c != null; c = c.getSuperclass()) {
            for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length) continue;
                try {
                    m.setAccessible(true);
                    return m.invoke(behaviour, args);
                } catch (ReflectiveOperationException e) {
                    return null;
                }
            }
        }
        return null;
    }

    /** A private field of the station's behaviour (test-only probe of what the player sees selected). */
    @Nullable
    static Object behaviourField(BlockPos pos, String name) {
        Object behaviour = WorkstationClient.behaviourAt(pos).orElse(null);
        for (Class<?> c = behaviour == null ? null : behaviour.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(behaviour);
            } catch (NoSuchFieldException ignored) {
                // up the hierarchy
            } catch (IllegalAccessException e) {
                return null;
            }
        }
        return null;
    }

    /** Uses the station block as a click would: the server decides whether this opens the station or uses the block. */
    static void use(Minecraft mc, BlockPos pos) {
        if (mc.player == null || mc.gameMode == null) return;
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.45, 0), Direction.UP, pos, false);
        String held = mc.player.getMainHandItem().isEmpty() ? "empty hand" : mc.player.getMainHandItem().getHoverName().getString();
        var result = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
        log("use " + pos.toShortString() + " with " + held + " -> " + result + ", focused " + WorkstationClient.focusActive());
    }

    /** One line of state for the log: hand, focus, leases, what each station holds. */
    private static String state(Minecraft mc) {
        StringBuilder b = new StringBuilder();
        b.append("hand=").append(mc.player.getMainHandItem().isEmpty() ? "-" : mc.player.getMainHandItem().getHoverName().getString());
        b.append(" carried=").append(mc.player.containerMenu.getCarried().isEmpty() ? "-" : mc.player.containerMenu.getCarried().getHoverName().getString());
        b.append(" focused=").append(WorkstationClient.focusActive()).append(" screen=").append(mc.screen == null ? "-" : mc.screen.getClass().getSimpleName());
        if (base != null && mc.level.getBlockEntity(wheel()) instanceof LapidaryWheelBlockEntity w) {
            b.append(" | wheel lease=").append(WorkstationClient.operates(wheel())).append(" stone=").append(w.stone().isEmpty() ? "-" : w.stone().getHoverName().getString())
                    .append(" work=").append(w.work().map(c -> c.cut() + "@" + Math.round(c.sim().overallProgress() * 100) + "%").orElse("-"));
        }
        if (base != null && mc.level.getBlockEntity(bench()) instanceof JewelersBenchBlockEntity j) {
            b.append(" | bench lease=").append(WorkstationClient.operates(bench())).append(" clamp=").append(j.clamp().isEmpty() ? "-" : j.clamp().getHoverName().getString())
                    .append(" tray0=").append(j.tray(0).isEmpty() ? "-" : j.tray(0).getHoverName().getString())
                    .append(" socket0=").append(j.socket(0).isEmpty() ? "-" : j.socket(0).getHoverName().getString())
                    .append(" dock=").append(j.dock().isEmpty() ? "-" : "pliers").append(" supply0=").append(j.supply(0).isEmpty() ? "-" : j.supply(0).getHoverName().getString())
                    .append(" work=").append(j.work() == null ? "-" : j.work().kind() + "/" + j.work().stage());
        }
        return b.toString();
    }

    /** Puts {@code stack} in the main hand; whatever was there moves to another slot (never destroyed). */
    static void give(Minecraft mc, ItemStack stack) {
        server(mc, (server, player) -> hand(player, stack.copy()));
    }

    private static void hand(ServerPlayer player, ItemStack stack) {
        ItemStack old = player.getMainHandItem().copy();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        if (!old.isEmpty() && !player.getInventory().add(old)) player.drop(old, false);
    }

    /** One cut stone from anywhere in the inventory into the main hand. */
    private static void handCutGem(ServerPlayer player) {
        for (ItemStack s : player.getInventory().items) {
            if (s.getItem() instanceof CutGemItem) {
                hand(player, s.split(1));
                return;
            }
        }
        log("no cut stone in the inventory");
    }

    private static int count(Minecraft mc, Item item) {
        int n = 0;
        for (ItemStack s : mc.player.getInventory().items) if (s.is(item)) n += s.getCount();
        return n;
    }

    static List<ResourceLocation> cutsForStone(Minecraft mc) {
        List<ResourceLocation> out = new ArrayList<>();
        GemData data = RoughGemItem.data(clientWheel(mc).stone()).orElse(null);
        if (data == null) return out;
        JewelryDefinitions defs = JewelryDefinitions.client();
        for (CutDefinition cut : defs.cutsFor(defs.gemOrGeneric(data.gem()))) out.add(cut.id());
        return out;
    }

    private static void jei(mezz.jei.api.recipe.RecipeType<?> type) {
        if (SmokeJeiPlugin.runtime != null) SmokeJeiPlugin.runtime.getRecipesGui().showTypes(List.of(type));
    }

    private static LapidaryWheelBlockEntity clientWheel(Minecraft mc) {
        return (LapidaryWheelBlockEntity) mc.level.getBlockEntity(wheel());
    }

    static JewelersBenchBlockEntity clientBench(Minecraft mc) {
        return (JewelersBenchBlockEntity) mc.level.getBlockEntity(bench());
    }

    // ================================================================================================ staging

    /**
     * A {@code width}x{@code height} window. A tiling Wayland compositor ignores the requested size, so on Hyprland this
     * client's own window (matched by process id) is floated and sized; nothing else on the desktop is touched.
     */
    static void sizeWindow(Minecraft mc, int width, int height) {
        mc.getWindow().setWindowed(width, height);
        if (System.getenv("HYPRLAND_INSTANCE_SIGNATURE") == null) return;
        String target = "window = \"pid:" + ProcessHandle.current().pid() + "\"";
        Thread thread = new Thread(() -> {
            for (String dispatch : new String[]{"hl.dsp.window.float({ action = \"enable\", " + target + " })",
                    "hl.dsp.window.resize({ x = " + width + ", y = " + height + ", " + target + " })",
                    "hl.dsp.window.move({ x = 40, y = 40, " + target + " })"}) {
                try {
                    new ProcessBuilder("hyprctl", "dispatch", dispatch).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD)
                            .start().waitFor();
                } catch (IOException e) {
                    log("hyprctl unavailable: " + e.getMessage());
                    return;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }, "smoketest-window");
        thread.setDaemon(true);
        thread.start();
    }

    // Only the disposable world created by this process can be reopened.
    private static String smokeWorld;
    static boolean reopening;
    private static int returnTicks;

    private static void createWorld(Minecraft mc) {
        String name = "SmokeTest" + System.currentTimeMillis();
        smokeWorld = name;
        LevelSettings settings = new LevelSettings(name, GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, new GameRules(),
                WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(20260925L, false, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
    }

    private static void clientChecks(Minecraft mc) {
        JewelryDefinitions defs = JewelryDefinitions.client();
        checks.put("client_gems_ok", defs.gems().size() >= 9);
        checks.put("client_cuts_ok", defs.cuts().size() == 4);
        checks.put("client_designs_ok", mc.level.getRecipeManager().getAllRecipesFor(ModRecipeTypes.JEWELRY_DESIGN.get()).size() >= 10);
        checks.put("server_defs_match_client", JewelryDefinitions.server().gems().size() == defs.gems().size());
        checks.put("language", mc.options.languageCode);
        WorkstationVisualChecks.checkTints(checks);
        if (System.getenv("IJ_WORKSHOP_ART") != null || System.getenv("IJ_DESIGN_VISUALS_ONLY") != null
                || System.getenv("IJ_WORN_VISUALS_ONLY") != null) return;
        for (String page : List.of("welcome", "stones", "wheel", "cutting", "cuts", "blanks", "bench", "setting",
                "finishes", "wearing", "effects", "care", "designs", "jeweler")) {
            // HandbookScreen pages are vanilla book pages: 114 px lines, 14 to a page, 11 under a chapter's heading.
            int lines = mc.font.split(Component.translatable("handbook.immersive_jewelry." + page + ".text"), 114).size();
            checks.put("handbook_" + page + "_lines", lines);
            checks.put("handbook_" + page + "_sheets", lines <= 11 ? 1 : 1 + (lines - 11 + 13) / 14);
        }
        if (mc.options.languageCode.equals("ru_ru")) {
            for (String finish : List.of("polished", "burnished", "antique")) {
                int lines = mc.font.split(Component.translatable("finish.immersive_jewelry." + finish + ".description"), 120).size();
                checks.put("russian_finish_" + finish + "_fits", lines <= 5);
            }
        }
    }

    private static void stageWorld(Minecraft mc) {
        server(mc, (server, player) -> {
            ServerLevel level = server.overworld();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
            if (ShowcaseCapture.enabled()) level.getGameRules().getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, server);
            base = player.blockPosition();
            for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
                level.setBlockAndUpdate(base.offset(x, -1, z), (x + z) % 2 == 0 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState()
                        : Blocks.DEEPSLATE_TILES.defaultBlockState());
                for (int y = 0; y <= 4; y++) level.setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
            BlockState wheelState = ModBlocks.LAPIDARY_WHEEL.get().defaultBlockState().setValue(StationBlock.FACING, Direction.SOUTH);
            BlockState benchState = ModBlocks.JEWELERS_BENCH.get().defaultBlockState().setValue(StationBlock.FACING, Direction.SOUTH);
            level.setBlockAndUpdate(wheel(), wheelState);
            level.setBlockAndUpdate(bench(), benchState);
            if (ShowcaseCapture.enabled()) ShowcaseWorkshop.build(level, base);
            if (ShowcaseCapture.overviewOnly()) {
                if (level.getBlockEntity(wheel()) instanceof LapidaryWheelBlockEntity w)
                    w.setStone(RoughGemItem.create(GemData.rough(ImmersiveJewelry.id("sapphire"), 1F, .85F, .1F)));
                if (level.getBlockEntity(bench()) instanceof JewelersBenchBlockEntity b) {
                    b.setClamp(piece(JewelryDefinitions.server(), "ring", "ruby", "brilliant", GOLD, "polished", .95F));
                    b.setDock(new ItemStack(ModItems.FINE_PLIERS.get()));
                }
            }
            player.getInventory().clearContent();
            player.getInventory().setItem(8, new ItemStack(ModItems.JEWELERS_HANDBOOK.get()));
        });
    }

    static ItemStack piece(JewelryDefinitions defs, String form, String gem, String cut, ResourceLocation metal, String finish, float q) {
        GemData stone = JewelryFactory.sampleCut(defs.gem(ImmersiveJewelry.id(gem)), defs.cut(ImmersiveJewelry.id(cut)), q);
        MetalRef ref = JewelryFactory.metal(defs, metal);
        return JewelryFactory.jewelry(ImmersiveJewelry.id(form), ref, List.of(stone), null, ImmersiveJewelry.id(finish), q, q, "Otectus");
    }

    interface ServerTask {
        void run(IntegratedServer server, ServerPlayer player);
    }

    static void server(Minecraft mc, ServerTask task) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null) return;
        server.execute(() -> {
            try {
                task.run(server, server.getPlayerList().getPlayers().get(0));
            } catch (Exception e) {
                ImmersiveJewelry.LOGGER.error("SMOKETEST server task failed", e);
                checks.put("server_exception", e.toString());
            }
        });
    }

    /** Stands {@code distance} blocks south of a station, survival, looking down at it at {@code pitch}. */
    static void stand(Minecraft mc, BlockPos target, double distance, float pitch) {
        server(mc, (server, player) -> {
            player.setGameMode(GameType.SURVIVAL);
            player.teleportTo(server.overworld(), target.getX() + 0.5, target.getY(), target.getZ() + 0.5 + distance, 180F, pitch);
        });
    }

    static void shot(Minecraft mc, String name) {
        if (ShowcaseCapture.enabled()) {
            ShowcaseCapture.shot(mc, name);
            log("showcase screenshot " + name);
            return;
        }
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), msg -> log("screenshot " + name));
    }

    private static boolean allPassed() {
        WorkstationContinuityChecks.publish(checks);
        for (Object value : checks.values()) {
            if (value instanceof Boolean b && !b) return false;
        }
        return !checks.containsKey("agent_exception") && !checks.containsKey("server_exception");
    }

    static void finish(Minecraft mc, boolean pass, String reason) {
        WorkstationContinuityChecks.publish(checks);
        WorkstationArmChecks.restore(mc);
        finished = true;
        writeResult(pass, reason);
        log("finished: pass=" + pass + " (" + reason + ")");
        mc.stop();
    }

    private static void writeResult(boolean pass, String reason) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("pass", pass);
        result.put("reason", reason);
        result.put("checks", checks);
        result.put("phase_ms", timings);
        if (scriptStart > 0) {
            // Client ticks per real second over the script: 20 unless the window's frames were throttled.
            result.put("client_ticks_per_second", (worldTicks - 40) * 1000.0 / Math.max(1L, Util.getMillis() - scriptStart));
        }
        if (!frameNanos.isEmpty()) result.put("frame_interval_while_focused_ms", percentiles(frameNanos));
        if (!renderNanos.isEmpty()) result.put("render_thread_while_focused_ms", percentiles(renderNanos));
        result.put("frame_limit", "vsync off, 120 fps cap (the interval cannot go below 8.3 ms)");
        try {
            Files.createDirectories(Path.of(OUTPUT));
            Files.writeString(Path.of(OUTPUT, "smoketest-result.json"), new GsonBuilder().setPrettyPrinting().create().toJson(result), StandardCharsets.UTF_8);
        } catch (IOException e) {
            ImmersiveJewelry.LOGGER.error("SMOKETEST could not write result", e);
        }
    }

    private static Map<String, Object> percentiles(List<Long> nanos) {
        List<Long> sorted = new ArrayList<>(nanos);
        sorted.sort(Long::compare);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("samples", sorted.size());
        out.put("median", sorted.get(sorted.size() / 2) / 1_000_000.0);
        out.put("p95", sorted.get((int) (sorted.size() * 0.95)) / 1_000_000.0);
        out.put("p99", sorted.get((int) (sorted.size() * 0.99)) / 1_000_000.0);
        return out;
    }

    static void log(String message) {
        ImmersiveJewelry.LOGGER.info("SMOKETEST {}", message);
    }

    /** Tooltips of representative pieces (the details of a finished ring and a cut stone). */
    private static final class TooltipSheet extends Screen {
        private final int page;

        private TooltipSheet(int page) {
            super(Component.literal("Tooltips"));
            this.page = page;
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            renderBackground(g, mouseX, mouseY, partialTick);
            JewelryDefinitions defs = JewelryDefinitions.client();
            ItemStack[] stacks = page == 0 ? new ItemStack[]{piece(defs, "ring", "ruby", "brilliant", GOLD, "polished", 0.93F),
                    piece(defs, "amulet", "sapphire", "round", SILVER, "burnished", 0.8F)}
                    : new ItemStack[]{piece(defs, "circlet", "diamond", "brilliant", GOLD, "polished", 0.97F)};
            int x = 4;
            int y = 16;
            int rowHeight = 0;
            for (ItemStack stack : stacks) {
                List<Component> lines = Screen.getTooltipFromItem(minecraft, stack);
                int w = lines.stream().mapToInt(font::width).max().orElse(0) + 12;
                int h = lines.size() * 10 + 10;
                if (x > 16 && x + w + 16 > width) {
                    x = 16;
                    y += rowHeight + 16;
                    rowHeight = 0;
                }
                g.renderTooltip(font, stack, x - 12, y + 12);
                x += w + 28;
                rowHeight = Math.max(rowHeight, h);
            }
        }
    }

    /** Every form in several metals, gems, cuts and finishes, plus the stones, blanks, tools, carriers and stations, at 2x. */
    private static final class ItemSheet extends Screen {
        private ItemSheet() {
            super(Component.literal("Items"));
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            renderBackground(g, mouseX, mouseY, partialTick);
            JewelryDefinitions defs = JewelryDefinitions.client();
            List<ItemStack> stacks = new ArrayList<>();
            String[][] combos = {{"minecraft:gold", "ruby", "brilliant", "polished"}, {"forge:silver", "sapphire", "round", "burnished"},
                    {"minecraft:copper", "emerald", "emerald", "antique"}, {"minecraft:netherite", "diamond", "brilliant", "polished"},
                    {"minecraft:iron", "amethyst", "cabochon", "burnished"}, {"minecraft:gold", "onyx", "cabochon", "antique"}};
            for (String form : new String[]{"ring", "amulet", "bracelet", "circlet"}) {
                for (String[] c : combos) stacks.add(piece(defs, form, c[1], c[2], ResourceLocation.parse(c[0]), c[3], 0.85F));
            }
            for (GemDefinition gem : defs.gems()) {
                if (gem.auto()) continue;
                stacks.add(RoughGemItem.create(GemData.rough(gem.id(), 1F, 0.6F, 0.2F)));
                for (CutDefinition cut : defs.cutsFor(gem)) stacks.add(CutGemItem.create(JewelryFactory.sampleCut(gem, cut, 0.85F)));
            }
            for (Item blank : new Item[]{ModItems.RING_BLANK.get(), ModItems.AMULET_FRAME.get(), ModItems.BRACELET_BLANK.get(), ModItems.CIRCLET_FRAME.get()}) {
                ItemStack b = JewelryFactory.blank(blank, JewelryFactory.metal(defs, GOLD), 0.8F);
                stacks.add(b);
                stacks.add(com.otectus.immersivejewelry.item.UnfinishedJewelryItem.create(b, List.of(), new net.minecraft.nbt.CompoundTag()));
            }
            for (Item item : new Item[]{ModItems.JEWELERS_PLIERS.get(), ModItems.FINE_PLIERS.get(), ModItems.EMERY_LAP.get(),
                    ModItems.DIAMOND_LAP.get(), ModItems.POLISHING_COMPOUND.get(), ModItems.GEM_DUST.get(), ModItems.DESIGN_SKETCH.get(),
                    ModItems.JEWELERS_HANDBOOK.get(), ModItems.LAPIDARY_WHEEL.get(), ModItems.JEWELERS_BENCH.get()}) {
                stacks.add(new ItemStack(item));
            }
            int scale = 2;
            int cols = Math.max(1, (width - 10) / 36);
            if (((stacks.size()+cols-1) / cols) * 36 + 10 > height) {
                scale = 1;
                cols = Math.max(1, (width - 6) / 18);
            }
            g.pose().pushPose();
            g.pose().scale(scale, scale, 1F);
            for (int i = 0; i < stacks.size(); i++) g.renderItem(stacks.get(i), 3 + (i % cols) * 18, 3 + (i / cols) * 18);
            g.pose().popPose();
        }
    }

    private ClientSmokeTest() {}
}
