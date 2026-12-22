package com.otectus.immersivejewelry.blockentity;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.item.CutGemItem;
import com.otectus.immersivejewelry.item.UnfinishedJewelryItem;
import com.otectus.immersivejewelry.registry.ModBlockEntities;
import com.otectus.immersivejewelry.workstation.WorkSessionManager;
import com.otectus.immersivejewelry.workstation.order.BenchWork;
import com.otectus.immersivejewelry.workstation.station.StagingDrawer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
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
 * The Jeweler's Bench's canonical contents.
 */
public class JewelersBenchBlockEntity extends StationBlockEntity {
    public static final int FORMAT = 2;
    public static final int SOCKETS = 8, TRAY = 8, SUPPLIES = 3, STAGING = 4;
    protected static final int GEN_SOCKET = 1, GEN_TRAY = GEN_SOCKET + SOCKETS, GEN_SUPPLY = GEN_TRAY + TRAY, GEN_DOCK = GEN_SUPPLY + SUPPLIES,
            GEN_STAGING = GEN_DOCK + 1, GENS = GEN_STAGING + STAGING;

    private ItemStack clamp = ItemStack.EMPTY;
    private final ItemStack[] sockets = filled(SOCKETS);
    private final ItemStack[] tray = filled(TRAY);
    private final ItemStack[] supplies = filled(SUPPLIES);
    private ItemStack dock = ItemStack.EMPTY;
    private final ItemStack[] staging = filled(STAGING);
    private final StagingDrawer.Pose[] stagedPoses = new StagingDrawer.Pose[STAGING];
    private boolean drawerOpen;
    private final int[] generations = new int[GENS];
    @Nullable
    private BenchWork work;
    @Nullable
    private CompoundTag unreadableWork;
    private final List<ItemStack> overflow = new ArrayList<>();

    public JewelersBenchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.JEWELERS_BENCH.get(), pos, state);
    }

    private static ItemStack[] filled(int n) {
        ItemStack[] out = new ItemStack[n];
        Arrays.fill(out, ItemStack.EMPTY);
        return out;
    }

    public ItemStack clamp() { return clamp; }
    public ItemStack socket(int i) { return i >= 0 && i < SOCKETS ? sockets[i] : ItemStack.EMPTY; }
    public ItemStack tray(int i) { return i >= 0 && i < TRAY ? tray[i] : ItemStack.EMPTY; }
    public ItemStack supply(int i) { return i >= 0 && i < SUPPLIES ? supplies[i] : ItemStack.EMPTY; }
    public ItemStack dock() { return dock; }
    public ItemStack staged(int i) { return i >= 0 && i < STAGING ? staging[i] : ItemStack.EMPTY; }

    public StagingDrawer.Pose stagedPose(int i) {
        StagingDrawer.Pose pose = i >= 0 && i < STAGING ? stagedPoses[i] : null;
        return pose != null ? pose : StagingDrawer.spot(stagedPoses, Math.max(0, i));
    }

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

    public void setStaged(int i, ItemStack stack) {
        ItemStack before = staging[i];
        boolean same = !stack.isEmpty() && ItemStack.isSameItemSameComponents(before, stack);
        setStaged(i, stack, same ? stagedPoses[i] : null);
    }

    public void setStaged(int i, ItemStack stack, @Nullable StagingDrawer.Pose pose) {
        staging[i] = stack.isEmpty() ? ItemStack.EMPTY : stack;
        stagedPoses[i] = null;
        if (!stack.isEmpty()) stagedPoses[i] = pose != null ? pose : StagingDrawer.spot(stagedPoses, i);
        generations[GEN_STAGING + i]++;
        sync();
    }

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

    public boolean isEmpty() {
        if (!clamp.isEmpty() || !dock.isEmpty() || work != null || unreadableWork != null) return false;
        for (ItemStack s : sockets) if (!s.isEmpty()) return false;
        for (ItemStack s : tray) if (!s.isEmpty()) return false;
        for (ItemStack s : supplies) if (!s.isEmpty()) return false;
        for (ItemStack s : staging) if (!s.isEmpty()) return false;
        return true;
    }

    public boolean committed() {
        return unreadableWork != null || (work != null && work.irreversible());
    }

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
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Format", FORMAT);
        if (!clamp.isEmpty()) tag.put("Clamp", clamp.save(registries));
        tag.put("Sockets", saveList(sockets, registries));
        tag.put("Tray", saveList(tray, registries));
        tag.put("Supplies", saveList(supplies, registries));
        if (!dock.isEmpty()) tag.put("Dock", dock.save(registries));
        tag.put("Staging", saveList(staging, registries));
        tag.put("StagingPoses", StagingDrawer.save(stagedPoses));
        if (drawerOpen) tag.putBoolean("DrawerOpen", true);
        if (work != null) tag.put("Work", work.save());
        else if (unreadableWork != null) tag.put("Work", unreadableWork.copy());
        if (!overflow.isEmpty()) {
            ListTag list = new ListTag();
            for (ItemStack s : overflow) list.add(s.save(registries));
            tag.put("Overflow", list);
        }
    }

    private static ListTag saveList(ItemStack[] stacks, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (int i = 0; i < stacks.length; i++) {
            if (stacks[i].isEmpty()) continue;
            CompoundTag entry = new CompoundTag();
            entry.putByte("Index", (byte) i);
            entry.put("Item", stacks[i].save(registries));
            list.add(entry);
        }
        return list;
    }

    private static void loadList(ListTag list, ItemStack[] into, HolderLookup.Provider registries) {
        Arrays.fill(into, ItemStack.EMPTY);
        for (Tag t : list) {
            CompoundTag entry = (CompoundTag) t;
            int i = entry.getByte("Index");
            if (i >= 0 && i < into.length) {
                CompoundTag itemTag = entry.contains("Item", Tag.TAG_COMPOUND) ? entry.getCompound("Item") : entry;
                into[i] = ItemStack.parseOptional(registries, itemTag);
            }
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.getInt("Format") < FORMAT && !tag.contains("Clamp")) {
            loadLegacy(tag, registries);
            return;
        }
        clamp = tag.contains("Clamp", Tag.TAG_COMPOUND) ? ItemStack.parseOptional(registries, tag.getCompound("Clamp")) : ItemStack.EMPTY;
        loadList(tag.getList("Sockets", Tag.TAG_COMPOUND), sockets, registries);
        loadList(tag.getList("Tray", Tag.TAG_COMPOUND), tray, registries);
        loadList(tag.getList("Supplies", Tag.TAG_COMPOUND), supplies, registries);
        dock = tag.contains("Dock", Tag.TAG_COMPOUND) ? ItemStack.parseOptional(registries, tag.getCompound("Dock")) : ItemStack.EMPTY;
        loadList(tag.getList("Staging", Tag.TAG_COMPOUND), staging, registries);
        drawerOpen = tag.getBoolean("DrawerOpen");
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
            ItemStack s = ItemStack.parseOptional(registries, (CompoundTag) t);
            if (!s.isEmpty()) overflow.add(s);
        }
    }

    private void loadLegacy(CompoundTag tag, HolderLookup.Provider registries) {
        clamp = tag.contains("Workpiece", Tag.TAG_COMPOUND) ? ItemStack.parseOptional(registries, tag.getCompound("Workpiece")) : ItemStack.EMPTY;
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
            ItemStack stack = ItemStack.parseOptional(registries, (CompoundTag) t);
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
            if (ItemStack.isSameItemSameComponents(into[i], stack) && into[i].getCount() + stack.getCount() <= into[i].getMaxStackSize()) {
                into[i].grow(stack.getCount());
                return true;
            }
        }
        return false;
    }
}
