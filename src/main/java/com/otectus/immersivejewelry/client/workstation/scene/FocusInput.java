package com.otectus.immersivejewelry.client.workstation.scene;

import com.otectus.immersivejewelry.blockentity.JewelersBenchBlockEntity;
import com.otectus.immersivejewelry.client.workstation.WorkstationClient;
import com.otectus.immersivejewelry.workstation.BenchOperations;
import com.otectus.immersivejewelry.workstation.BenchStorage;
import com.otectus.immersivejewelry.workstation.WorkCommand;
import com.otectus.immersivejewelry.workstation.station.StagingDrawer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The pointer at the station this player works at: what it rests on, and what a press, a drag, a release and the wheel do there.
 * Mirrors the gestures the stations were built with:
 * <ul>
 *   <li>Pick zones: the free pointer hovers the nearest enabled zone under it (while carrying, only zones that take items, the jars
 *   and the drawer's stacks); a press on a stroke zone starts a stroke (START, a MOVE every frame, END on release), elsewhere it is
 *   a click; a stack carried onto a zone is offered to the station ({@code onItemClick}).</li>
 *   <li>The bench's jars and the drawer's stacks: click, split, shift-click, double click, the wheel and drags, as station commands
 *   ({@link BenchStorage}); a carried stack over the open drawer stands where it would be put down (the wheel turns it), and a press
 *   puts it there (the right button: one).</li>
 *   <li>The inventory strip: the game's own inventory clicks (pick up, put down, split, gather, spread), and a shift-click offered
 *   to the station.</li>
 *   <li>A stack picked up and let go somewhere else is put down there; the right button over nothing puts the carried stack
 *   away.</li>
 * </ul>
 * Points are in the station's own scene pixels. Nothing here changes an item: every move is a request the server decides.
 */
final class FocusInput {
    private static final long DOUBLE_CLICK_MS = 250L;
    private static final double DRAG_TRAVEL = 5.0;

    /** A place a stack can be clicked on: a slot of the inventory strip (inventory index), a jar, a staged stack. */
    record Target(Kind kind, int index) {
        enum Kind { STRIP, SUPPLY, STAGING }

        String group() {
            return kind == Kind.SUPPLY ? BenchOperations.SUPPLY : BenchOperations.STAGING;
        }
    }

    private record Stroke(StationView station, NodeView node, int button, boolean held) {}

    @Nullable private static NodeView hovered;
    @Nullable private static Target hoveredTarget;
    private static int stripSlot = -1;
    private static boolean overStrip;
    private static double mouseX, mouseY;
    @Nullable private static Stroke stroke;
    @Nullable private static Stroke ending;
    // A drag that shares the carried stack out: where it started, the places so far, its button.
    @Nullable private static Target.Kind spreadKind;
    private static final List<Integer> spreadTargets = new ArrayList<>();
    private static int spreadButton = -1;
    // A stack picked up from a place: let go far enough from where it was picked, it goes where the pointer is.
    @Nullable private static Target dragFrom;
    private static int dragButton;
    private static double dragX, dragY;
    @Nullable private static Target lastClicked;
    private static int lastButton;
    private static long lastClickTime;
    // The drawer: where the carried stack would stand, and its turn.
    @Nullable private static StagingDrawer.Pose preview;
    private static float previewTurn;
    @Nullable private static Item previewItem;

    // ------------------------------------------------------------------------------------------------ state

    static void reset() {
        cancel();
        previewTurn = 0F;
        previewItem = null;
        lastClicked = null;
    }

    /** Lets go of every gesture (an END for a stroke under way) and forgets what the pointer rests on. */
    static void cancel() {
        Stroke s = stroke;
        stroke = null;
        if (s != null) report(s, SceneEvent.Stroke.Phase.END);
        spreadTargets.clear();
        spreadKind = null;
        spreadButton = -1;
        dragFrom = null;
        preview = null;
        setHovered(null, null);
        hoveredTarget = null;
    }

    @Nullable
    static NodeView hovered() {
        return hovered;
    }

    @Nullable
    static Target hoveredTarget() {
        return hoveredTarget;
    }

    @Nullable
    static StagingDrawer.Pose preview() {
        return preview;
    }

    static boolean busy() {
        return stroke != null || spreadButton >= 0;
    }

    /** Indices of the places a spread under way covers so far, for drawing them; empty otherwise. */
    static List<Integer> spreading(Target.Kind kind) {
        return spreadKind == kind ? spreadTargets : List.of();
    }

    /** The stack under the pointer: a strip slot's, a jar's or a staged one (the drawer and the strip's items), else empty. */
    static ItemStack hoveredStack(StationView view) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return ItemStack.EMPTY;
        if (stripSlot >= 0) return player.getInventory().getItem(stripSlot);
        Target target = hoveredTarget;
        if (target != null && view.blockEntity() instanceof JewelersBenchBlockEntity bench) {
            return target.kind() == Target.Kind.SUPPLY ? bench.supply(target.index()) : bench.staged(target.index());
        }
        return ItemStack.EMPTY;
    }

    static void holdStroke(StationView view) {
        Stroke s = ending;
        if (s != null && s.station() == view && stroke == null) stroke = new Stroke(s.station(), s.node(), s.button(), true);
    }

    private static ItemStack carried() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? ItemStack.EMPTY : player.containerMenu.getCarried();
    }

    // ------------------------------------------------------------------------------------------------ rays and picking

    /** The pointer's ray in the station's scene pixels: origin and direction. */
    @Nullable
    static Vector3f[] ray(StationView view, double x, double y) {
        Vec3[] world = FocusController.get().rayAt(x, y);
        if (world == null) return null;
        Matrix4f inverse = view.stationToWorld(new Matrix4f()).invert();
        Vec3 origin = world[0].subtract(view.pos().getX(), view.pos().getY(), view.pos().getZ());
        Vector3f o = inverse.transformPosition(new Vector3f((float) origin.x, (float) origin.y, (float) origin.z));
        Vector3f d = inverse.transformDirection(new Vector3f((float) world[1].x, (float) world[1].y, (float) world[1].z)).normalize();
        return new Vector3f[]{o, d};
    }

    /** The distance along the ray to the box, or a negative number when it misses. */
    static float hit(Vector3f[] ray, Vector3f min, Vector3f max) {
        float near = Float.NEGATIVE_INFINITY, far = Float.POSITIVE_INFINITY;
        for (int axis = 0; axis < 3; axis++) {
            float o = ray[0].get(axis), d = ray[1].get(axis);
            if (Math.abs(d) < 1.0E-7F) {
                if (o < min.get(axis) || o > max.get(axis)) return -1F;
                continue;
            }
            float a = (min.get(axis) - o) / d, b = (max.get(axis) - o) / d;
            near = Math.max(near, Math.min(a, b));
            far = Math.min(far, Math.max(a, b));
        }
        return far >= Math.max(near, 0F) ? Math.max(near, 0F) : -1F;
    }

    /** A pick zone's box in scene pixels, or null for a node that takes no pointer. */
    @Nullable
    static Vector3f[] box(NodeView node) {
        SceneDefinition.Node def = node.definition();
        Vector3f at = new Vector3f(node.position());
        if (def.collider() != null) {
            return new Vector3f[]{new Vector3f(at).add(def.collider().from()), new Vector3f(at).add(def.collider().to())};
        }
        if (def.slot() != null) {
            float half = def.slot().size() / 2F;
            return new Vector3f[]{new Vector3f(at.x - half, at.y - 0.1F, at.z - half), new Vector3f(at.x + half, at.y + def.slot().size(), at.z + half)};
        }
        return null;
    }

    /** A staged stack's box in scene pixels, where it stands now (the drawer's slide included). */
    static Vector3f[] stagedBox(StationView view, JewelersBenchBlockEntity bench, int index) {
        StagingDrawer.Pose pose = bench.stagedPose(index);
        Vector3f offset = view.surfaceOffset(0);
        float half = StagingDrawer.ITEM_SIZE / 2F;
        float floor = StagingDrawer.SURFACES.get(0).height() + offset.y;
        return new Vector3f[]{new Vector3f(pose.x() - half, floor, pose.z() + offset.z - half),
                new Vector3f(pose.x() + half, floor + 0.7F, pose.z() + offset.z + half)};
    }

    private record Picked(@Nullable NodeView node, @Nullable Target target) {}

    /**
     * The nearest thing under the pointer: a pick zone, a jar or a staged stack. Carrying, only what takes items is picked (zones
     * that take items, the jars, the drawer's stacks).
     */
    private static Picked pick(StationView view, @Nullable Vector3f[] ray, boolean carrying) {
        if (ray == null) return new Picked(null, null);
        NodeView bestNode = null;
        Target bestTarget = null;
        float best = Float.MAX_VALUE;
        for (NodeView node : view.nodes()) {
            SceneDefinition.Node def = node.definition();
            if (!def.pickZone() || !node.isEnabled()) continue;
            if (carrying && !def.takesItems() && def.slot() == null) continue;
            Vector3f[] box = box(node);
            if (box == null) continue;
            float t = hit(ray, box[0], box[1]);
            if (t < 0F || t >= best) continue;
            best = t;
            bestNode = node;
            bestTarget = def.slot() != null ? slotTarget(def.slot()) : null;
        }
        if (view.blockEntity() instanceof JewelersBenchBlockEntity bench && bench.drawerOpen() && view.placingShown()) {
            for (int i = 0; i < JewelersBenchBlockEntity.STAGING; i++) {
                if (bench.staged(i).isEmpty()) continue;
                Vector3f[] box = stagedBox(view, bench, i);
                float t = hit(ray, box[0], box[1]);
                if (t < 0F || t >= best) continue;
                best = t;
                bestNode = null;
                bestTarget = new Target(Target.Kind.STAGING, i);
            }
        }
        return new Picked(bestNode, bestTarget);
    }

    @Nullable
    private static Target slotTarget(SceneDefinition.Slot slot) {
        if (BenchOperations.SUPPLY.equals(slot.group())) return new Target(Target.Kind.SUPPLY, slot.index());
        if (BenchOperations.STAGING.equals(slot.group())) return new Target(Target.Kind.STAGING, slot.index());
        return null;
    }

    private static void setHovered(@Nullable NodeView node, @Nullable StationView view) {
        if (node == hovered) return;
        hovered = node;
        if (view != null) {
            StationBehavior behavior = view.behavior();
            SceneEvent event = new SceneEvent.Hover(node == null ? null : node.id());
            if (behavior != null) view.run("onEvent", () -> behavior.onEvent(view, event));
        }
    }

    /**
     * Where the pointer's ray meets the upright plane through {@code node} that faces the camera (the camera's horizontal heading
     * from the middle of the screen): a stroke's point.
     */
    static Vector3f strokePoint(StationView view, NodeView node) {
        Vector3f[] ray = ray(view, mouseX, mouseY);
        var window = Minecraft.getInstance().getWindow();
        Vector3f[] centre = ray(view, window.getGuiScaledWidth() / 2.0, window.getGuiScaledHeight() / 2.0);
        if (ray == null || centre == null) return new Vector3f(node.position());
        Vector3f facing = new Vector3f(centre[1].x, 0F, centre[1].z);
        if (facing.lengthSquared() < 1.0E-6F) facing.set(0F, 0F, 1F);
        facing.normalize();
        Vector3f origin = new Vector3f(node.position());
        float along = ray[1].dot(facing);
        float t = Math.abs(along) < 1.0E-5F ? 0F : new Vector3f(origin).sub(ray[0]).dot(facing) / along;
        return new Vector3f(ray[1]).mul(t).add(ray[0]);
    }

    private static void report(Stroke s, SceneEvent.Stroke.Phase phase) {
        StationView view = s.station();
        StationBehavior behavior = view.behavior();
        if (behavior == null) return;
        SceneEvent event = new SceneEvent.Stroke(s.node().id(), phase, s.button(), strokePoint(view, s.node()));
        view.run("onEvent", () -> behavior.onEvent(view, event));
    }

    // ------------------------------------------------------------------------------------------------ every frame

    /** Once per frame while the station takes the pointer: what it rests on, the stroke under way, the drawer's preview. */
    static void frame(StationView view, double x, double y, boolean strip, int slot) {
        mouseX = x;
        mouseY = y;
        overStrip = strip;
        stripSlot = slot;
        boolean carrying = !carried().isEmpty();
        Vector3f[] ray = strip ? null : ray(view, x, y);
        if (stroke == null) {
            Picked picked = pick(view, ray, carrying);
            setHovered(picked.node(), view);
            hoveredTarget = picked.target();
        }
        if (stroke != null) report(stroke, SceneEvent.Stroke.Phase.MOVE);
        else if (!carrying && hovered != null && hovered.definition().strokes()) {
            StationBehavior behavior = view.behavior();
            SceneEvent event = new SceneEvent.Stroke(hovered.id(), SceneEvent.Stroke.Phase.HOVER, -1, strokePoint(view, hovered));
            if (behavior != null) view.run("onEvent", () -> behavior.onEvent(view, event));
        }
        updatePreview(view, ray, carrying);
    }

    /** Where the carried stack would stand in the open drawer under the pointer (null: not over the drawer, or no room there). */
    private static void updatePreview(StationView view, @Nullable Vector3f[] ray, boolean carrying) {
        preview = null;
        ItemStack carried = carried();
        if (!carrying || ray == null || stroke != null || !(view.blockEntity() instanceof JewelersBenchBlockEntity bench)) return;
        if (carried.getItem() != previewItem) {
            previewItem = carried.getItem();
            previewTurn = 0F;
        }
        if (!bench.drawerOpen() || !view.placingShown() || !BenchOperations.isStageable(carried) || bench.firstEmptyStaging() < 0) return;
        // A stack of the same item under the pointer takes the carried one in instead (a click there merges).
        if (hoveredTarget != null && hoveredTarget.kind() == Target.Kind.STAGING
                && ItemStack.isSameItemSameComponents(bench.staged(hoveredTarget.index()), carried)) return;
        if (hovered != null) return;
        Vector3f offset = view.surfaceOffset(0);
        for (StagingDrawer.Surface surface : StagingDrawer.SURFACES) {
            float height = surface.height() + offset.y;
            if (Math.abs(ray[1].y) < 1.0E-5F) return;
            float t = (height - ray[0].y) / ray[1].y;
            if (t <= 0F) continue;
            float px = ray[0].x + ray[1].x * t, pz = ray[0].z + ray[1].z * t - offset.z;
            if (!surface.holds(px, pz, 0.3F)) continue;
            StagingDrawer.Pose wanted = StagingDrawer.clamped(px, pz, previewTurn);
            preview = wanted == null ? null : StagingDrawer.nearestClear(bench.stagedPoses(), -1, wanted);
            return;
        }
    }

    // ------------------------------------------------------------------------------------------------ presses

    static void press(StationView view, double x, double y, int button, boolean shift, boolean strip, int slot) {
        mouseX = x;
        mouseY = y;
        overStrip = strip;
        stripSlot = slot;
        if (stroke != null && stroke.held()) {
            finishStroke();
            return;
        }
        if (stroke != null || spreadButton >= 0 || button > 1) return;
        ItemStack carried = carried();
        if (strip) {
            if (slot >= 0) clickStrip(view, slot, button, shift);
            return;
        }
        if (!carried.isEmpty()) {
            if (preview != null) {
                placeCarried(view, button == 1 ? 1 : 0);
                return;
            }
            NodeView node = hovered;
            StationBehavior behavior = view.behavior();
            if (node != null && behavior != null && view.ask("onItemClick", () -> behavior.onItemClick(view, node.id(), carried, button, shift))) return;
            if (hoveredTarget != null) {
                clickPlace(view, hoveredTarget, button, shift);
                return;
            }
            if (button == 1) WorkstationClient.sendCommand(view.pos(), WorkCommand.PUT_AWAY, new CompoundTag());
            return;
        }
        if (hoveredTarget != null) {
            clickPlace(view, hoveredTarget, button, shift);
            return;
        }
        NodeView node = hovered;
        if (node == null) return;
        StationBehavior behavior = view.behavior();
        if (behavior == null) return;
        // A stroke starts with Shift held too: the bench pries with Shift (or the right button) from the stroke's start.
        if (node.definition().strokes()) {
            stroke = new Stroke(view, node, button, false);
            report(stroke, SceneEvent.Stroke.Phase.START);
        } else {
            SceneEvent event = new SceneEvent.Click(node.id(), button);
            view.run("onEvent", () -> behavior.onEvent(view, event));
        }
    }

    private static boolean doubleClick(Target target, int button) {
        long now = Util.getMillis();
        boolean twice = target.equals(lastClicked) && button == lastButton && now - lastClickTime < DOUBLE_CLICK_MS;
        lastClicked = twice ? null : target;
        lastButton = button;
        lastClickTime = now;
        return twice;
    }

    /** A press on a jar or a staged stack (see the class comment). */
    private static void clickPlace(StationView view, Target target, int button, boolean shift) {
        boolean twice = doubleClick(target, button);
        ItemStack carried = carried();
        if (shift) {
            slot(view, target, BenchStorage.QUICK, button, null);
        } else if (twice && button == 0 && !carried.isEmpty()) {
            slot(view, target, BenchStorage.GATHER, 0, null);
        } else if (!carried.isEmpty()) {
            // The press starts a spread; a release on the same place makes it a plain click.
            spreadKind = target.kind();
            spreadButton = button;
            spreadTargets.clear();
            spreadTargets.add(target.index());
        } else {
            if (target.kind() == Target.Kind.STAGING && view.blockEntity() instanceof JewelersBenchBlockEntity bench) {
                previewTurn = bench.stagedPose(target.index()).turn();
                previewItem = bench.staged(target.index()).getItem();
            }
            slot(view, target, BenchStorage.PICKUP, button, null);
            startDrag(target, button);
        }
    }

    /** A press on a slot of the inventory strip: the game's own inventory clicks, a shift-click offered to the station first. */
    private static void clickStrip(StationView view, int slot, int button, boolean shift) {
        Target target = new Target(Target.Kind.STRIP, slot);
        boolean twice = doubleClick(target, button);
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        ItemStack stack = player.getInventory().getItem(slot);
        ItemStack carried = carried();
        if (shift && carried.isEmpty()) {
            StationBehavior behavior = view.behavior();
            if (!stack.isEmpty() && behavior != null && view.ask("onInventoryShiftClick", () -> behavior.onInventoryShiftClick(view, slot, stack))) return;
            inventoryClick(slot, 0, ClickType.QUICK_MOVE);
        } else if (twice && button == 0 && !carried.isEmpty()) {
            inventoryClick(slot, 0, ClickType.PICKUP_ALL);
        } else if (!carried.isEmpty()) {
            spreadKind = Target.Kind.STRIP;
            spreadButton = button;
            spreadTargets.clear();
            spreadTargets.add(slot);
        } else if (!stack.isEmpty()) {
            inventoryClick(slot, button, ClickType.PICKUP);
            startDrag(target, button);
        }
    }

    private static void startDrag(Target target, int button) {
        dragFrom = target;
        dragButton = button;
        dragX = mouseX;
        dragY = mouseY;
    }

    // ------------------------------------------------------------------------------------------------ drags and releases

    static void drag(StationView view, double x, double y, boolean strip, int slot) {
        mouseX = x;
        mouseY = y;
        overStrip = strip;
        stripSlot = slot;
        if (spreadButton < 0 || spreadKind == null) return;
        ItemStack carried = carried();
        if (carried.isEmpty()) return;
        int index = -1;
        if (spreadKind == Target.Kind.STRIP) {
            if (strip && slot >= 0) index = slot;
        } else if (!strip) {
            Picked picked = pick(view, ray(view, x, y), true);
            if (picked.target() != null && picked.target().kind() == spreadKind) index = picked.target().index();
        }
        if (index < 0 || spreadTargets.contains(index)) return;
        if (spreadButton == 0 && carried.getCount() <= spreadTargets.size()) return;
        spreadTargets.add(index);
    }

    static void release(StationView view, double x, double y, int button, boolean strip, int slot) {
        mouseX = x;
        mouseY = y;
        overStrip = strip;
        stripSlot = slot;
        if (stroke != null) {
            if (!stroke.held()) finishStroke();
            return;
        }
        if (dragFrom != null && button == dragButton) dropDragged(view, x, y, strip, slot);
        if (spreadButton >= 0 && button == spreadButton && spreadKind != null) finishSpread(view);
    }

    private static void finishStroke() {
        Stroke s = stroke;
        stroke = null;
        if (s == null) return;
        ending = s;
        try {
            report(s, SceneEvent.Stroke.Phase.END);
        } finally {
            ending = null;
        }
    }

    private static void finishSpread(StationView view) {
        Target.Kind kind = spreadKind;
        int button = spreadButton;
        List<Integer> targets = List.copyOf(spreadTargets);
        spreadTargets.clear();
        spreadKind = null;
        spreadButton = -1;
        if (targets.isEmpty() || kind == null) return;
        if (kind == Target.Kind.STRIP) {
            if (targets.size() == 1) {
                inventoryClick(targets.get(0), button, ClickType.PICKUP);
            } else {
                // The game's own spreading: start, each slot, end.
                inventoryClick(-999, net.minecraft.world.inventory.AbstractContainerMenu.getQuickcraftMask(0, button), ClickType.QUICK_CRAFT);
                for (int target : targets) inventoryClick(target, net.minecraft.world.inventory.AbstractContainerMenu.getQuickcraftMask(1, button), ClickType.QUICK_CRAFT);
                inventoryClick(-999, net.minecraft.world.inventory.AbstractContainerMenu.getQuickcraftMask(2, button), ClickType.QUICK_CRAFT);
            }
            return;
        }
        Target first = new Target(kind, targets.get(0));
        if (targets.size() == 1) {
            slot(view, first, BenchStorage.PICKUP, button, null);
        } else {
            CompoundTag extra = new CompoundTag();
            extra.putIntArray("Targets", targets.stream().mapToInt(Integer::intValue).toArray());
            slot(view, first, BenchStorage.SPREAD, button, extra);
        }
    }

    /** A stack picked up at {@code dragFrom} and let go far enough away: put down where the pointer is now. */
    private static void dropDragged(StationView view, double x, double y, boolean strip, int slot) {
        Target from = dragFrom;
        dragFrom = null;
        if (from == null || Math.hypot(x - dragX, y - dragY) < DRAG_TRAVEL || carried().isEmpty()) return;
        if (strip) {
            if (slot >= 0 && !(from.kind() == Target.Kind.STRIP && from.index() == slot)) inventoryClick(slot, dragButton, ClickType.PICKUP);
            return;
        }
        updatePreview(view, ray(view, x, y), true);
        if (preview != null) {
            placeCarried(view, dragButton == 1 ? 1 : 0);
            return;
        }
        Picked picked = pick(view, ray(view, x, y), true);
        ItemStack carried = carried();
        if (picked.node() != null && picked.target() == null) {
            StationBehavior behavior = view.behavior();
            NodeView node = picked.node();
            if (behavior != null) view.ask("onItemClick", () -> behavior.onItemClick(view, node.id(), carried, dragButton, false));
            return;
        }
        if (picked.target() != null && !picked.target().equals(from)) slot(view, picked.target(), BenchStorage.PICKUP, dragButton, null);
    }

    // ------------------------------------------------------------------------------------------------ the wheel

    static void scroll(StationView view, double x, double y, double amount) {
        mouseX = x;
        mouseY = y;
        if (amount == 0 || stroke != null || spreadButton >= 0 || overStrip) return;
        StationBehavior behavior = view.behavior();
        String node = hovered == null ? null : hovered.id();
        if (behavior != null && view.ask("onScroll", () -> behavior.onScroll(view, node, amount))) return;
        ItemStack carried = carried();
        Target target = hoveredTarget;
        if (!carried.isEmpty()) {
            if (target != null) {
                CompoundTag extra = new CompoundTag();
                extra.putInt("Amount", amount < 0 ? -1 : 1);
                slot(view, target, BenchStorage.WHEEL, 0, extra);
            } else if (preview != null) {
                previewTurn = net.minecraft.util.Mth.wrapDegrees(previewTurn + (amount > 0 ? 1 : -1) * turnStep(view));
            }
            return;
        }
        if (target != null && target.kind() == Target.Kind.STAGING && view.blockEntity() instanceof JewelersBenchBlockEntity bench) {
            StagingDrawer.Pose pose = bench.stagedPose(target.index()).turned((amount > 0 ? 1 : -1) * turnStep(view));
            CompoundTag args = new CompoundTag();
            args.putInt("Index", target.index());
            args.putFloat("X", pose.x());
            args.putFloat("Z", pose.z());
            args.putFloat("Turn", pose.turn());
            args.putInt("Gen", bench.generation(BenchOperations.STAGING, target.index()));
            WorkstationClient.sendCommand(view.pos(), WorkCommand.STAGE_POSE, args);
        }
    }

    private static float turnStep(StationView view) {
        SceneDefinition.Placing placing = view.scene().placing();
        return placing == null ? StagingDrawer.TURN_STEP : placing.turnStep();
    }

    // ------------------------------------------------------------------------------------------------ requests

    private static void slot(StationView view, Target target, String kind, int button, @Nullable CompoundTag extra) {
        if (target.kind() == Target.Kind.STRIP || !(view.blockEntity() instanceof JewelersBenchBlockEntity bench)) return;
        CompoundTag args = extra == null ? new CompoundTag() : extra.copy();
        args.putString("Group", target.group());
        args.putInt("Index", target.index());
        args.putInt("Button", button);
        args.putString("Kind", kind);
        if (!BenchStorage.GATHER.equals(kind) && !BenchStorage.SPREAD.equals(kind)) args.putInt("Gen", bench.generation(target.group(), target.index()));
        WorkstationClient.sendCommand(view.pos(), WorkCommand.SLOT, args);
    }

    private static void placeCarried(StationView view, int count) {
        StagingDrawer.Pose pose = preview;
        if (pose == null) return;
        CompoundTag args = new CompoundTag();
        args.putFloat("X", pose.x());
        args.putFloat("Z", pose.z());
        args.putFloat("Turn", pose.turn());
        args.putInt("Count", count);
        WorkstationClient.sendCommand(view.pos(), WorkCommand.STAGE_AT, args);
        preview = null;
    }

    /** One of the game's own clicks on the player's inventory menu, at inventory index {@code slot} (-999: outside). */
    static void inventoryClick(int slot, int button, ClickType type) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.gameMode == null || player.containerMenu != player.inventoryMenu) return;
        int menuSlot = slot == -999 ? -999 : slot < 9 ? slot + 36 : slot;
        mc.gameMode.handleInventoryMouseClick(player.inventoryMenu.containerId, menuSlot, button, type, player);
    }

    private FocusInput() {}
}
