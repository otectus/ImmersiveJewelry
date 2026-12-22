package com.otectus.immersivejewelry.blockentity;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.item.CutGemItem;
import com.otectus.immersivejewelry.item.UnfinishedJewelryItem;
import com.otectus.immersivejewelry.registry.ModBlockEntities;
import com.otectus.immersivejewelry.workstation.WorkSessionManager;
import com.otectus.immersivejewelry.workstation.order.BenchWork;
import com.otectus.immersivejewelry.workstation.station.StagingDrawer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The Jeweler's Bench's canonical contents. Every item here is a real stack the bench owns:
 * <ul>
 *   <li>{@code clamp}: the frame being worked (a blank, a finished piece being reworked, or the finished result resting on
 *   the pad until it is collected);</li>
 *   <li>{@code sockets}: stones seated in the frame's cups (resting while planning, committed once the first closure was
 *   made);</li>
 *   <li>{@code tray}: loose cut stones staged for the piece, never committed;</li>
 *   <li>{@code supplies}: consumables staged for finishing or repair, consumed only at their first effective use;</li>
 *   <li>{@code dock}: real pliers handed to the bench;</li>
 *   <li>{@code staging}: up to four loose stacks in the staging drawer, put there by hand (uncommitted; nothing is ever
 *   consumed from here: moving a stack on into the tray, the supplies, the clamp or the dock is its own deliberate action).</li>
 * </ul>
 * The {@link BenchWork} is the state of the work on them. Breaking the bench drops progressed work as one
 * unfinished-jewelry carrier (frame, committed stones and work together), plus the uncommitted tray, supplies, staging
 * drawer and tools: every item exactly once.
 *
 * <p>The arrays here are the only owner of every stack, whatever gesture moved it (walk-up use, a station command, the jars' and
 * the drawer's own clicks). Where each staged stack stands on the drawer's felt ({@link StagingDrawer.Pose}, saved under
 * {@code StagingPoses}) is presentation kept beside its stack: it goes when the stack leaves or changes identity, and a stack
 * without one stands at the drawer's next free spot. The drawer's wanted position ({@code DrawerOpen}) is the bench's.</p>
 *
 * <p>Every position also has a generation, raised whenever its stack changes (transient, sent with every update): a
 * discrete command may name the generation it saw, so a click made on a stale picture changes nothing.</p>
 *
 * <p>Saved format 2. A bench saved by 1.3.0 or 1.3.1 kept its staged stacks' places in Diegesis' part of its state
 * ({@code Station}); they are read from there once ({@link StagingDrawer#migrate}) and saved as {@code StagingPoses} from then on.
 * A bench saved by 1.1 (format 1: {@code Workpiece}, {@code Escrow}, {@code DisplayStone},
 * {@code Progress}) was interrupted in an old minigame session: its workpiece goes to the clamp and its escrow (the real
 * stones and finish materials) is recovered once into the tray and supplies, with any overflow dropped at the bench.
 * {@code DisplayStone} was only a picture of an escrowed stone and is ignored.</p>
 */
public class JewelersBenchBlockEntity extends StationBlockEntity {
    public static final int FORMAT = 2;
    public static final int SOCKETS = 8, TRAY = 8, SUPPLIES = 3, STAGING = 4;
    /** Generation slots: clamp, sockets, tray, supplies, dock, staging. */
    protected static final int GEN_SOCKET = 1, GEN_TRAY = GEN_SOCKET + SOCKETS, GEN_SUPPLY = GEN_TRAY + TRAY, GEN_DOCK = GEN_SUPPLY + SUPPLIES,
            GEN_STAGING = GEN_DOCK + 1, GENS = GEN_STAGING + STAGING;

    private ItemStack clamp = ItemStack.EMPTY;
    private final ItemStack[] sockets = filled(SOCKETS);
    private final ItemStack[] tray = filled(TRAY);
    private final ItemStack[] supplies = filled(SUPPLIES);
    private ItemStack dock = ItemStack.EMPTY;
    private final ItemStack[] staging = filled(STAGING);
    /** Where each staged stack stands on the drawer's felt (null: at the next free spot). Saved with its stack. */
    private final StagingDrawer.Pose[] stagedPoses = new StagingDrawer.Pose[STAGING];
    /** Whether the staging drawer is (wanted) open. Saved; every observer sees the drawer move to it. */
    private boolean drawerOpen;
    private final int[] generations = new int[GENS];
    @Nullable
    private BenchWork work;
    /** Work data this version could not read (a newer schema): kept untouched so no progress is lost. */
    @Nullable
    private CompoundTag unreadableWork;
    /** Stacks recovered from a 1.1 escrow that found no room; dropped at the bench on the first server tick. */
    private final List<ItemStack> overflow = new ArrayList<>();

    public JewelersBenchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.JEWELERS_BENCH.get(), pos, state);
    }

    private static ItemStack[] filled(int n) {
        ItemStack[] out = new ItemStack[n];
        Arrays.fill(out, ItemStack.EMPTY);
        return out;
    }

    // ------------------------------------------------------------------------------------------------ contents

    public ItemStack clamp() { return clamp; }
    public ItemStack socket(int i) { return i >= 0 && i < SOCKETS ? sockets[i] : ItemStack.EMPTY; }
    public ItemStack tray(int i) { return i >= 0 && i < TRAY ? tray[i] : ItemStack.EMPTY; }
    public ItemStack supply(int i) { return i >= 0 && i < SUPPLIES ? supplies[i] : ItemStack.EMPTY; }
    public ItemStack dock() { return dock; }
    public ItemStack staged(int i) { return i >= 0 && i < STAGING ? staging[i] : ItemStack.EMPTY; }

    /** Where staged stack {@code i} stands (every stack has a pose; an empty place reports the spot a stack would take). */
    public StagingDrawer.Pose stagedPose(int i) {
        StagingDrawer.Pose pose = i >= 0 && i < STAGING ? stagedPoses[i] : null;
        return pose != null ? pose : StagingDrawer.spot(stagedPoses, Math.max(0, i));
    }

    /** A copy of the poses (null entries: no pose), for finding a clear spot. */
    public StagingDrawer.Pose[] stagedPoses() {
        return stagedPoses.clone();
    }
    public boolean drawerOpen() { return drawerOpen; }
    @Nullable public BenchWork work() { return work; }
    public boolean hasUnreadableWork() { return unreadableWork != null; }

    public void setClamp(ItemStack stack) {
        clamp = one(stack);
        generations[0]++;
        sync();
    }

    public void setSocket(int i, ItemStack stack) {
        sockets[i] = one(stack);
        generations[GEN_SOCKET + i]++;
        sync();
    }

    public void setTray(int i, ItemStack stack) {
        tray[i] = stack.isEmpty() ? ItemStack.EMPTY : stack;
        generations[GEN_TRAY + i]++;
        sync();
    }

    public void setSupply(int i, ItemStack stack) {
        supplies[i] = stack.isEmpty() ? ItemStack.EMPTY : stack;
        generations[GEN_SUPPLY + i]++;
        sync();
    }

    public void setDock(ItemStack stack) {
        dock = one(stack);
        generations[GEN_DOCK]++;
        sync();
    }

    /**
     * Replaces a staged stack. When the slot's item changes identity (emptied, or something else put there) its pose goes, and a
     * new stack stands at the drawer's next free spot.
     */
    public void setStaged(int i, ItemStack stack) {
        ItemStack before = staging[i];
        boolean same = !stack.isEmpty() && ItemStack.isSameItemSameTags(before, stack);
        setStaged(i, stack, same ? stagedPoses[i] : null);
    }

    /** Puts {@code stack} into staged place {@code i} standing at {@code pose} (a free spot, null). */
    public void setStaged(int i, ItemStack stack, @Nullable StagingDrawer.Pose pose) {
        staging[i] = stack.isEmpty() ? ItemStack.EMPTY : stack;
        stagedPoses[i] = null;
        if (!stack.isEmpty()) stagedPoses[i] = pose != null ? pose : StagingDrawer.spot(stagedPoses, i);
        generations[GEN_STAGING + i]++;
        sync();
    }

    /** Moves (or turns) staged stack {@code i} to {@code pose}; nothing for an empty place. */
    public void setStagedPose(int i, StagingDrawer.Pose pose) {
        if (i < 0 || i >= STAGING || staging[i].isEmpty()) return;
        stagedPoses[i] = pose;
        sync();
    }

    public void setDrawerOpen(boolean open) {
        if (drawerOpen == open) return;
        drawerOpen = open;
        sync();
    }

    public int firstEmptyStaging() {
        for (int i = 0; i < STAGING; i++) if (staging[i].isEmpty()) return i;
        return -1;
    }

    /** The generation of a position ({@code clamp}, {@code socket}, {@code tray}, {@code supply}, {@code dock}, {@code staging}); -1 for none. */
    public int generation(String group, int index) {
        int base = switch (group) {
            case "clamp" -> index == 0 ? 0 : -1;
            case "socket" -> index >= 0 && index < SOCKETS ? GEN_SOCKET : -1;
            case "tray" -> index >= 0 && index < TRAY ? GEN_TRAY : -1;
            case "supply" -> index >= 0 && index < SUPPLIES ? GEN_SUPPLY : -1;
            case "dock" -> index == 0 ? GEN_DOCK : -1;
            case "staging" -> index >= 0 && index < STAGING ? GEN_STAGING : -1;
            default -> -1;
        };
        return base < 0 ? -1 : generations[base + ("clamp".equals(group) || "dock".equals(group) ? 0 : index)];
    }

    public void setWork(@Nullable BenchWork value) {
        work = value;
        unreadableWork = null;
        sync();
    }

    /** The work changed by input: send it with the next throttled update. */
    public void workChanged() {
        syncSoon();
    }

    public void changed() {
        sync();
    }

    private static ItemStack one(ItemStack stack) {
        return stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
    }

    public int firstEmptyTray() {
        for (int i = 0; i < TRAY; i++) if (tray[i].isEmpty()) return i;
        return -1;
    }

    public int seatedCount() {
        int n = 0;
        for (ItemStack s : sockets) if (!s.isEmpty()) n++;
        return n;
    }

    /** Nothing at all is on the bench. */
    public boolean isEmpty() {
        if (!clamp.isEmpty() || !dock.isEmpty() || work != null || unreadableWork != null) return false;
        for (ItemStack s : sockets) if (!s.isEmpty()) return false;
        for (ItemStack s : tray) if (!s.isEmpty()) return false;
        for (ItemStack s : supplies) if (!s.isEmpty()) return false;
        for (ItemStack s : staging) if (!s.isEmpty()) return false;
        return true;
    }

    /** Whether the frame and seated stones belong to a work order now (they leave only as a carrier). */
    public boolean committed() {
        return unreadableWork != null || (work != null && work.irreversible());
    }

    // ------------------------------------------------------------------------------------------------ packing

    /**
     * Packs committed work into one unfinished-jewelry carrier and empties the clamp and sockets: the single ownership
     * transition from bench to item. Returns empty when there is nothing committed to pack.
     */
    public ItemStack pack() {
        if (!committed()) return ItemStack.EMPTY;
        List<ItemStack> stones = new ArrayList<>();
        for (ItemStack s : sockets) stones.add(s.copy());
        CompoundTag workTag = work != null ? work.save() : unreadableWork.copy();
        ItemStack carrier = UnfinishedJewelryItem.create(clamp.copy(), stones, workTag);
        clamp = ItemStack.EMPTY;
        Arrays.fill(sockets, ItemStack.EMPTY);
        work = null;
        unreadableWork = null;
        sync();
        return carrier;
    }

    /** Restores a carrier's contents into an empty clamp and empty sockets. The caller consumes the carrier. */
    public boolean unpack(ItemStack carrier) {
        if (!clamp.isEmpty() || work != null || unreadableWork != null || seatedCount() > 0) return false;
        UnfinishedJewelryItem.Contents contents = UnfinishedJewelryItem.contents(carrier).orElse(null);
        if (contents == null) return false;
        clamp = contents.frame().copy();
        for (int i = 0; i < SOCKETS; i++) sockets[i] = i < contents.stones().size() ? contents.stones().get(i).copy() : ItemStack.EMPTY;
        BenchWork loaded = BenchWork.load(contents.work()).orElse(null);
        work = loaded;
        unreadableWork = loaded == null ? contents.work().copy() : null;
        sync();
        return true;
    }

    /** The one removal path: committed work as one carrier, everything else as itself. Every item drops exactly once. */
    public void dropContents() {
        if (level == null) return;
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 1.0, z = worldPosition.getZ() + 0.5;
        if (committed()) {
            Containers.dropItemStack(level, x, y, z, pack());
        } else {
            Containers.dropItemStack(level, x, y, z, clamp);
            for (int i = 0; i < SOCKETS; i++) {
                Containers.dropItemStack(level, x, y, z, sockets[i]);
                sockets[i] = ItemStack.EMPTY;
            }
            clamp = ItemStack.EMPTY;
            work = null;
        }
        for (int i = 0; i < TRAY; i++) {
            Containers.dropItemStack(level, x, y, z, tray[i]);
            tray[i] = ItemStack.EMPTY;
        }
        for (int i = 0; i < SUPPLIES; i++) {
            Containers.dropItemStack(level, x, y, z, supplies[i]);
            supplies[i] = ItemStack.EMPTY;
        }
        Containers.dropItemStack(level, x, y, z, dock);
        dock = ItemStack.EMPTY;
        for (int i = 0; i < STAGING; i++) {
            Containers.dropItemStack(level, x, y, z, staging[i]);
            staging[i] = ItemStack.EMPTY;
            stagedPoses[i] = null;
        }
        for (ItemStack s : overflow) Containers.dropItemStack(level, x, y, z, s);
        overflow.clear();
    }

    // ------------------------------------------------------------------------------------------------ ticking and saving

    public static void serverTick(Level level, BlockPos pos, BlockState state, JewelersBenchBlockEntity bench) {
        if (!bench.overflow.isEmpty()) {
            for (ItemStack s : bench.overflow) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, s);
            bench.overflow.clear();
            bench.setChanged();
        }
        bench.flushSync();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level != null && !level.isClientSide) WorkSessionManager.onStationUnloaded(level, worldPosition);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Format", FORMAT);
        if (!clamp.isEmpty()) tag.put("Clamp", clamp.save(new CompoundTag()));
        tag.put("Sockets", saveList(sockets));
        tag.put("Tray", saveList(tray));
        tag.put("Supplies", saveList(supplies));
        if (!dock.isEmpty()) tag.put("Dock", dock.save(new CompoundTag()));
        tag.put("Staging", saveList(staging));
        tag.put("StagingPoses", StagingDrawer.save(stagedPoses));
        if (drawerOpen) tag.putBoolean("DrawerOpen", true);
        if (work != null) tag.put("Work", work.save());
        else if (unreadableWork != null) tag.put("Work", unreadableWork.copy());
        if (!overflow.isEmpty()) {
            ListTag list = new ListTag();
            for (ItemStack s : overflow) list.add(s.save(new CompoundTag()));
            tag.put("Overflow", list);
        }
    }

    private static ListTag saveList(ItemStack[] stacks) {
        ListTag list = new ListTag();
        for (int i = 0; i < stacks.length; i++) {
            if (stacks[i].isEmpty()) continue;
            CompoundTag entry = stacks[i].save(new CompoundTag());
            entry.putByte("Index", (byte) i);
            list.add(entry);
        }
        return list;
    }

    private static void loadList(ListTag list, ItemStack[] into) {
        Arrays.fill(into, ItemStack.EMPTY);
        for (Tag t : list) {
            CompoundTag entry = (CompoundTag) t;
            int i = entry.getByte("Index");
            if (i >= 0 && i < into.length) into[i] = ItemStack.of(entry);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.getInt("Format") < FORMAT && !tag.contains("Clamp")) {
            loadLegacy(tag);
            return;
        }
        clamp = tag.contains("Clamp", Tag.TAG_COMPOUND) ? ItemStack.of(tag.getCompound("Clamp")) : ItemStack.EMPTY;
        loadList(tag.getList("Sockets", Tag.TAG_COMPOUND), sockets);
        loadList(tag.getList("Tray", Tag.TAG_COMPOUND), tray);
        loadList(tag.getList("Supplies", Tag.TAG_COMPOUND), supplies);
        dock = tag.contains("Dock", Tag.TAG_COMPOUND) ? ItemStack.of(tag.getCompound("Dock")) : ItemStack.EMPTY;
        // Added in 1.3: a bench saved before has an empty drawer, shut, and no poses (never filled by copying anything).
        loadList(tag.getList("Staging", Tag.TAG_COMPOUND), staging);
        drawerOpen = tag.getBoolean("DrawerOpen");
        // 1.3.2 keeps the poses itself; 1.3.0 and 1.3.1 left them in Diegesis' part of the state, read once from there.
        if (tag.contains("StagingPoses", Tag.TAG_LIST)) StagingDrawer.load(tag.getList("StagingPoses", Tag.TAG_COMPOUND), stagedPoses);
        else StagingDrawer.migrate(tag.getCompound("Station"), stagedPoses);
        for (int i = 0; i < STAGING; i++) if (staging[i].isEmpty()) stagedPoses[i] = null;
        for (int i = 0; i < STAGING; i++) if (!staging[i].isEmpty() && stagedPoses[i] == null) stagedPoses[i] = StagingDrawer.spot(stagedPoses, i);
        work = null;
        unreadableWork = null;
        if (tag.contains("Work", Tag.TAG_COMPOUND)) {
            CompoundTag raw = tag.getCompound("Work");
            work = BenchWork.load(raw).orElse(null);
            if (work == null) {
                unreadableWork = raw.copy();
                ImmersiveJewelry.LOGGER.warn("Jeweler's Bench at {} holds work this version cannot read; it is kept unchanged", worldPosition);
            }
        }
        overflow.clear();
        for (Tag t : tag.getList("Overflow", Tag.TAG_COMPOUND)) {
            ItemStack s = ItemStack.of((CompoundTag) t);
            if (!s.isEmpty()) overflow.add(s);
        }
    }

    /**
     * A bench from 1.1: the workpiece goes into the clamp; escrowed stones and materials (an interrupted minigame) are
     * recovered once into the tray and supplies. Loading the same old data again gives the same result, and nothing is
     * written back in the old format, so the recovery happens at most once.
     */
    private void loadLegacy(CompoundTag tag) {
        clamp = tag.contains("Workpiece", Tag.TAG_COMPOUND) ? ItemStack.of(tag.getCompound("Workpiece")) : ItemStack.EMPTY;
        Arrays.fill(sockets, ItemStack.EMPTY);
        Arrays.fill(tray, ItemStack.EMPTY);
        Arrays.fill(supplies, ItemStack.EMPTY);
        Arrays.fill(staging, ItemStack.EMPTY);
        Arrays.fill(stagedPoses, null);
        drawerOpen = false;
        dock = ItemStack.EMPTY;
        work = null;
        unreadableWork = null;
        overflow.clear();
        for (Tag t : tag.getList("Escrow", Tag.TAG_COMPOUND)) {
            ItemStack stack = ItemStack.of((CompoundTag) t);
            if (stack.isEmpty()) continue;
            if (!recover(stack)) overflow.add(stack);
        }
        if (tag.contains("Escrow")) {
            ImmersiveJewelry.LOGGER.info("Recovered the escrow of an interrupted 1.1 setting session at the bench at {}", worldPosition);
        }
    }

    @Override
    protected void writeTransient(CompoundTag tag) {
        super.writeTransient(tag);
        tag.put("Generations", new IntArrayTag(generations.clone()));
    }

    @Override
    protected void readTransient(CompoundTag tag) {
        int[] gens = tag.getIntArray("Generations");
        if (gens.length == GENS) System.arraycopy(gens, 0, generations, 0, GENS);
    }

    private boolean recover(ItemStack stack) {
        ItemStack[] into = stack.getItem() instanceof CutGemItem ? tray : supplies;
        for (int i = 0; i < into.length; i++) {
            if (into[i].isEmpty()) {
                into[i] = stack;
                return true;
            }
            if (ItemStack.isSameItemSameTags(into[i], stack) && into[i].getCount() + stack.getCount() <= into[i].getMaxStackSize()) {
                into[i].grow(stack.getCount());
                return true;
            }
        }
        return false;
    }
}
