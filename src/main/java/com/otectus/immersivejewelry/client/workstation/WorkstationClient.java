package com.otectus.immersivejewelry.client.workstation;

import com.otectus.immersivejewelry.client.StationNotices;
import com.otectus.immersivejewelry.client.workstation.render.GemGeometry;
import com.otectus.immersivejewelry.client.workstation.render.Hands;
import com.otectus.immersivejewelry.client.workstation.scene.ClientStations;
import com.otectus.immersivejewelry.client.workstation.scene.FocusController;
import com.otectus.immersivejewelry.client.workstation.scene.FocusScreen;
import com.otectus.immersivejewelry.client.workstation.scene.StationBehavior;
import com.otectus.immersivejewelry.client.workstation.scene.StationView;
import com.otectus.immersivejewelry.config.ClientConfig;
import com.otectus.immersivejewelry.network.ModNetwork;
import com.otectus.immersivejewelry.network.packet.WorkClosePacket;
import com.otectus.immersivejewelry.network.packet.WorkCommandPacket;
import com.otectus.immersivejewelry.network.packet.WorkPrefsPacket;
import com.otectus.immersivejewelry.workstation.WorkCommand;
import com.otectus.immersivejewelry.workstation.station.JewelryStations;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * The client side of the workstations: the behaviours and scenes of the two stations ({@link ClientStations}), the lease this
 * client holds and the focus it starts ({@link FocusController}), the keyboard frontend while a station's overlays are open, and
 * the safety net on every way out (window focus lost, another screen, leaving the world): held actions are let go and nothing
 * keeps pressing.
 *
 * <p>A screen another mod registers as a station's child (a recipe viewer's page) can open over a station without ending it.
 * The station is still focused and the lease still held then, so keys reach the station only while its own screen is shown,
 * and everything held is let go while anything else covers it. A key the station has no use for at that moment may look up the
 * stack under the pointer in a recipe viewer ({@link RecipeLookup}).</p>
 *
 * <p>Keys reach the station through its behaviour's {@code onKey} while nothing is laid over the scene. This class bridges what
 * that hook does not cover, from Forge's screen events (which run before the screen): keys and characters while one of the
 * station's own overlays is open (the folio's search field among them: Escape then blurs the field before it closes anything,
 * and no letter is a shortcut), and every key release. While a text field has the keyboard ({@link #textInputActive}) the
 * handbook key is text too.</p>
 */
public final class WorkstationClient {
    /** The number of this lease's last command: the server drops a repeated or older one. */
    private static int commandSeq;
    private static final java.util.Set<net.minecraft.resources.ResourceLocation> KNOWN = new java.util.HashSet<>();
    private static boolean requireSketches = true;
    private static int knownVersion;

    public static void init(IEventBus modBus) {
        FocusController.init();
        modBus.addListener(WorkstationClient::onClientSetup);
        MinecraftForge.EVENT_BUS.addListener(WorkstationClient::commands);
        modBus.addListener(WorkstationClient::onReloadListeners);
        modBus.addListener(WorkstationKeys::register);
        modBus.addListener(WorkstationClient::onConfig);
        MinecraftForge.EVENT_BUS.addListener(WorkstationClient::onKey);
        MinecraftForge.EVENT_BUS.addListener(WorkstationClient::onKeyReleased);
        MinecraftForge.EVENT_BUS.addListener(WorkstationClient::onChar);
        // The folio's catalogue is rebuilt after anything it is made from changes.
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.RecipesUpdatedEvent e) -> FolioCatalogue.invalidate());
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TagsUpdatedEvent e) -> FolioCatalogue.invalidate());
        MinecraftForge.EVENT_BUS.addListener(WorkstationClient::onClientTick);
        MinecraftForge.EVENT_BUS.addListener((TickEvent.RenderTickEvent e) -> {
            if (e.phase == TickEvent.Phase.START) ClientStations.get().frame();
        });
        MinecraftForge.EVENT_BUS.addListener(WorkstationClient::onLogin);
        MinecraftForge.EVENT_BUS.addListener(WorkstationClient::onLogout);
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ClientStations.get().registerBehavior(JewelryStations.WHEEL_ID, WheelBehavior::new);
            ClientStations.get().registerBehavior(JewelryStations.BENCH_ID, BenchBehavior::new);
            WorkEffects.register();
        });
    }

    private static void commands(net.minecraftforge.client.event.RegisterClientCommandsEvent event) {
        event.getDispatcher().register(net.minecraft.commands.Commands.literal("jewelryfocus").executes(ctx -> {
            for (var id : SceneLoader.STATIONS) {
                String problem = SceneLoader.INSTANCE.problem(id);
                ctx.getSource().sendSystemMessage(Component.literal(id + " " + (problem.isEmpty() ? "ready" : "no scene: " + problem)));
            }
            ctx.getSource().sendSystemMessage(Component.literal(FocusController.get().status()));
            return 1;
        }).then(net.minecraft.commands.Commands.literal("leave").executes(ctx -> {
            FocusController.get().requestExit();
            return 1;
        })));
    }

    private static void onReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(SceneLoader.INSTANCE);
        event.registerReloadListener((barrier, manager, prep, apply, prepExec, applyExec) ->
                barrier.wait(null).thenRunAsync(() -> {
                    GemGeometry.clear();
                    Hands.clear();
                }, applyExec));
    }

    private static void onConfig(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == ClientConfig.SPEC) {
            Minecraft.getInstance().execute(WorkstationClient::refreshOptions);
        }
    }

    private static void refreshOptions() {
        boolean sceneOptions = SceneLoader.INSTANCE.refresh();
        sendPreferences();
        // The scenes were rebuilt with the new options (the station in use too): let go of everything held. The working side
        // switches by itself once nothing is pressed.
        if (sceneOptions) focused().ifPresent(WorkstationBehavior::onOptionsChanged);
    }

    // ------------------------------------------------------------------------------------------------ the lease

    /**
     * The server granted ({@code token} not 0) or ended this client's lease at {@code pos}. A granted lease starts the work there:
     * the camera goes over and the controls are the player's. When this client cannot show the station (its scene could not be
     * read, its block is not here) the lease goes straight back, and the player is told.
     */
    public static void onLease(BlockPos pos, int token) {
        if (token == 0) {
            FocusController.get().leaseEnded(pos);
            return;
        }
        if (FocusController.get().token(pos) == 0) commandSeq = 0;
        StationView view = ClientStations.get().viewAt(pos);
        if (view == null || view.broken()) {
            if (Minecraft.getInstance().getConnection() != null) ModNetwork.CHANNEL.sendToServer(new WorkClosePacket(pos, token));
            StationNotices.show(Component.translatable("workstation.immersive_jewelry.scene_unavailable", "IJ-S1"), true);
            return;
        }
        FocusController.get().enter(view, token);
    }

    public static void onKnownDesigns(java.util.List<net.minecraft.resources.ResourceLocation> learned, boolean require) {
        KNOWN.clear();
        KNOWN.addAll(learned);
        requireSketches = require;
        knownVersion++;
    }

    /** Counts the updates of the known sketches, so the folio's lists notice one. */
    static int knownVersion() {
        return knownVersion;
    }

    /** The client's definitions were replaced (a server sync): the folio's catalogue starts over. */
    public static void onDefinitionsChanged() {
        FolioCatalogue.invalidate();
    }

    /** Whether this player may use a design, as far as the client knows (the server checks again). */
    public static boolean knows(com.otectus.immersivejewelry.recipe.JewelryDesignRecipe design) {
        Minecraft mc = Minecraft.getInstance();
        if (!design.sketch() || !requireSketches || (mc.player != null && mc.player.getAbilities().instabuild)) return true;
        return KNOWN.contains(design.getId());
    }

    /** The token of this client's lease at {@code pos}, or 0. */
    public static int token(BlockPos pos) {
        return FocusController.get().token(pos);
    }

    public static boolean operates(BlockPos pos) {
        return token(pos) != 0;
    }

    static void command(BlockPos pos, long workId, WorkCommand command, CompoundTag args) {
        int token = token(pos);
        if (token != 0) ModNetwork.CHANNEL.sendToServer(new WorkCommandPacket(pos, token, ++commandSeq, workId, command, args));
    }

    /** A station command that names no work (the bench's slot gestures, putting the cursor stack away), from the scene. */
    public static void sendCommand(BlockPos pos, WorkCommand command, CompoundTag args) {
        command(pos, 0L, command, args);
    }

    static void sendPreferences() {
        if (Minecraft.getInstance().getConnection() == null) return;
        ModNetwork.CHANNEL.sendToServer(new WorkPrefsPacket(ClientConfig.get(ClientConfig.LARGER_TARGETS),
                ClientConfig.get(ClientConfig.SLOWER_MINIGAMES)));
    }

    // ------------------------------------------------------------------------------------------------ focus

    /** Test seam (the client smoke test): the view of the Jewelry station the local player works at. */
    public static Optional<StationView> focusedView() {
        return focused().map(b -> b.view);
    }

    /** Test seam: the behaviour of the station shown at {@code pos}. */
    public static Optional<StationBehavior> behaviourAt(BlockPos pos) {
        StationView view = ClientStations.get().at(pos);
        return view == null ? Optional.empty() : Optional.ofNullable(WorkstationBehavior.of(view));
    }

    /** The behaviour of the Jewelry station the local player works at (holding its lease), if any. */
    static Optional<WorkstationBehavior> focused() {
        StationView view = FocusController.get().station();
        if (view == null || FocusController.get().token(view.pos()) == 0 || view.broken()) return Optional.empty();
        return Optional.ofNullable(WorkstationBehavior.of(view));
    }

    private static boolean isStationScreen(@Nullable net.minecraft.client.gui.screens.Screen screen) {
        return ClientStations.isStationScreen(screen);
    }

    /**
     * Keys while one of the station's overlays is open: they come from Forge's event, which runs before the screen (which would
     * close the overlay on Escape and the inventory key). With no overlay the station's {@code onKey} hook has the key and nothing
     * happens here. The overlay owns what it takes, and never hands a key on to a recipe viewer behind it.
     */
    private static void onKey(ScreenEvent.KeyPressed.Pre event) {
        if (!isStationScreen(event.getScreen())) return;
        focused().ifPresent(b -> {
            if (b.overlayOpen() && b.overlayPressed(event.getKeyCode(), event.getScanCode(), event.getModifiers())) event.setCanceled(true);
        });
    }

    /** Characters for an overlay's text field. */
    private static void onChar(ScreenEvent.CharacterTyped.Pre event) {
        if (!isStationScreen(event.getScreen())) return;
        focused().ifPresent(b -> {
            if (b.overlayOpen() && b.overlayChar(event.getCodePoint(), event.getModifiers())) event.setCanceled(true);
        });
    }

    private static void onKeyReleased(ScreenEvent.KeyReleased.Pre event) {
        // Under a child screen nothing is held any more (the tick lets go), and its own keys stay its own.
        if (!isStationScreen(event.getScreen())) return;
        focused().ifPresent(b -> {
            if (b.keyUp(event.getKeyCode(), event.getScanCode())) event.setCanceled(true);
        });
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        ClientStations.get().tick();
        // Losing the window, or a child screen over the station: every held action is let go at once, and no key is held.
        if (!mc.isWindowActive() || !isStationScreen(mc.screen)) {
            focused().ifPresent(b -> {
                b.releaseAll();
                b.forgetKeys();
            });
        }
    }

    /**
     * Whether a text field at the station has the keyboard now (the folio's search): every key is text then, the handbook
     * key included.
     */
    public static boolean textInputActive() {
        return isStationScreen(Minecraft.getInstance().screen) && focused().map(WorkstationBehavior::textInputActive).orElse(false);
    }

    /** A recipe viewer's lookup of {@code stack} for a key the station did not use. */
    static boolean lookUp(int key, int scan, ItemStack stack) {
        return recipeLookup.lookUp(key, scan, stack);
    }

    // ------------------------------------------------------------------------------------------------ recipe viewers

    /** A recipe viewer's lookup at a station: show what a stack is made from or used for. */
    @FunctionalInterface
    public interface RecipeLookup {
        /** Whether the key is one of the viewer's lookup keys; if so, the viewer shows its page for {@code stack}. */
        boolean lookUp(int key, int scan, ItemStack stack);
    }

    private static RecipeLookup recipeLookup = (key, scan, stack) -> false;

    /** Set by the JEI plugin while JEI runs; null when it stops. */
    public static void setRecipeLookup(@Nullable RecipeLookup lookup) {
        recipeLookup = lookup != null ? lookup : (key, scan, stack) -> false;
    }

    /** A screen that opens over a station without ending it (a recipe viewer's page); the station returns when it closes. */
    public static void registerChildScreen(java.util.function.Predicate<net.minecraft.client.gui.screens.Screen> test) {
        ClientStations.get().registerChildScreen(test);
    }

    /** The block entity of the Jewelry station the local player works at now, if any. */
    public static Optional<com.otectus.immersivejewelry.blockentity.StationBlockEntity> focusedStation() {
        return focused().flatMap(b -> Optional.ofNullable(b.view.blockEntity()));
    }

    /** Lets go of every handle, key and tool at the focused station at once (help, a book over the station). */
    public static void releaseHeld() {
        focused().ifPresent(b -> {
            b.releaseAll();
            b.flush(true);
        });
    }

    /** Whether the local player works at a Jewelry station now (a child screen may be open over it). */
    public static boolean atStation() {
        return focused().isPresent();
    }

    /** Whether the camera is away at a station (working there, or flying over or back). */
    public static boolean focusActive() {
        return FocusController.get().active();
    }

    /** Whether the screen shown is a station's. */
    public static boolean stationScreenShown() {
        return isStationScreen(Minecraft.getInstance().screen);
    }

    /** Leaves the station the local player works at (help, a book over it): the server hears it first. */
    public static void leave() {
        FocusController.get().requestExit();
    }

    /**
     * The stack under the pointer at a Jewelry station whose screen is shown: a stack of the inventory strip, a jar or the drawer,
     * or the real stack the station shows at the hovered node (a stone in the tray, the piece in the clamp, the stone on the
     * quill). Empty elsewhere. This is what a {@link RecipeLookup} is given.
     */
    public static ItemStack stackUnderCursor() {
        if (!isStationScreen(Minecraft.getInstance().screen) || FocusScreen.covered()) return ItemStack.EMPTY;
        return focused().map(WorkstationBehavior::stackUnderCursor).orElse(ItemStack.EMPTY);
    }

    private static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        sendPreferences();
    }

    private static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        FocusController.get().reset();
        ClientStations.get().clear();
        commandSeq = 0;
        KNOWN.clear();
        GemGeometry.clear();
        Hands.clear();
    }

    private WorkstationClient() {}
}
