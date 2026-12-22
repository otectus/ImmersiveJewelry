package com.otectus.immersivejewelry.workstation;

import com.otectus.immersivejewelry.blockentity.JewelersBenchBlockEntity;
import com.otectus.immersivejewelry.registry.ModSounds;
import com.otectus.immersivejewelry.util.Feedback;
import com.otectus.immersivejewelry.workstation.station.StagingDrawer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The bench's loose storage at work: the three supply jars and the four stacks of the staging drawer take the gestures of any
 * container slot, as station commands ({@link WorkCommand#SLOT}, {@link WorkCommand#STAGE_AT}, {@link WorkCommand#STAGE_POSE}).
 * A click picks up, puts down, merges or swaps (the right button splits or moves one), a shift-click sends the stack to the
 * inventory, a double click gathers the carried item from the jars, the open drawer and the inventory, the mouse wheel puts one
 * in or takes one back, and a drag spreads the carried stack over several places. Every move is of real stacks, in creative mode
 * too, and asks the same rules: a jar takes what the bench uses as a supply now ({@link BenchOperations#isSupply} with this bench)
 * and gives back anything; the drawer takes the bench's own things ({@link BenchOperations#isStageable}) and only while it is
 * open, which is checked here, not only drawn. The lease, the player's reach and the arguments are checked before any of this
 * ({@link WorkInputService#command}); a refused gesture changes nothing.
 */
public final class BenchStorage {
    /** {@code Kind} of a {@link WorkCommand#SLOT} gesture. */
    public static final String PICKUP = "pickup", QUICK = "quick", GATHER = "gather", WHEEL = "wheel", SPREAD = "spread";

    /** Runs one slot gesture ({@code Group} supply or staging, {@code Index}, {@code Button}, {@code Kind}, and per kind more). */
    static void slot(ServerPlayer player, JewelersBenchBlockEntity bench, CompoundTag args) {
        String group = args.getString("Group");
        int index = args.getInt("Index");
        int button = args.getInt("Button");
        boolean changed = switch (args.getString("Kind")) {
            case PICKUP -> pickup(player, bench, group, index, button);
            case QUICK -> quickMove(player, bench, group, index);
            case GATHER -> gather(player, bench);
            case WHEEL -> wheel(player, bench, group, index, args.getInt("Amount"));
            case SPREAD -> spread(player, bench, group, args.getIntArray("Targets"), button);
            default -> false;
        };
        if (changed) sound(player, bench, 0.3F, 1.5F);
        player.inventoryMenu.broadcastChanges();
    }

    /** Whether the arguments of a {@link WorkCommand#SLOT} gesture are well formed (types, a known group and kind, small lists). */
    static boolean slotArgumentsValid(CompoundTag args) {
        if (!args.contains("Group", Tag.TAG_STRING) || !args.contains("Index", Tag.TAG_INT) || !args.contains("Kind", Tag.TAG_STRING)) return false;
        String group = args.getString("Group");
        if (!BenchOperations.SUPPLY.equals(group) && !BenchOperations.STAGING.equals(group)) return false;
        int button = args.contains("Button", Tag.TAG_INT) ? args.getInt("Button") : 0;
        if (button != 0 && button != 1) return false;
        return switch (args.getString("Kind")) {
            case PICKUP, QUICK, GATHER -> true;
            case WHEEL -> args.contains("Amount", Tag.TAG_INT) && args.getInt("Amount") != 0;
            case SPREAD -> args.contains("Targets", Tag.TAG_INT_ARRAY) && args.getIntArray("Targets").length <= JewelersBenchBlockEntity.SUPPLIES
                    + JewelersBenchBlockEntity.STAGING;
            default -> false;
        };
    }

    // ------------------------------------------------------------------------------------------------ the rules

    private static int size(String group) {
        return BenchOperations.SUPPLY.equals(group) ? JewelersBenchBlockEntity.SUPPLIES
                : BenchOperations.STAGING.equals(group) ? JewelersBenchBlockEntity.STAGING : 0;
    }

    private static boolean inRange(String group, int index) {
        return index >= 0 && index < size(group);
    }

    /** Whether {@code stack} may go into a place of {@code group} now. */
    public static boolean mayPlace(JewelersBenchBlockEntity bench, String group, ItemStack stack) {
        if (stack.isEmpty()) return false;
        return switch (group) {
            case BenchOperations.SUPPLY -> BenchOperations.isSupply(stack, bench);
            case BenchOperations.STAGING -> bench.drawerOpen() && BenchOperations.isStageable(stack);
            default -> false;
        };
    }

    /** Whether a stack may be taken out of {@code group} now: always from a jar, from the drawer only while it is open. */
    public static boolean mayTake(JewelersBenchBlockEntity bench, String group) {
        return switch (group) {
            case BenchOperations.SUPPLY -> true;
            case BenchOperations.STAGING -> bench.drawerOpen();
            default -> false;
        };
    }

    private static ItemStack get(JewelersBenchBlockEntity bench, String group, int index) {
        return BenchOperations.SUPPLY.equals(group) ? bench.supply(index) : bench.staged(index);
    }

    /** Sets a place; a staged stack that changes identity keeps the place's pose (it was put down where the old one stood). */
    private static void set(JewelersBenchBlockEntity bench, String group, int index, ItemStack stack) {
        if (BenchOperations.SUPPLY.equals(group)) bench.setSupply(index, stack);
        else bench.setStaged(index, stack, stack.isEmpty() ? null : bench.stagedPose(index));
    }

    private static ItemStack carried(ServerPlayer player) {
        return player.inventoryMenu.getCarried();
    }

    private static void setCarried(ServerPlayer player, ItemStack stack) {
        player.inventoryMenu.setCarried(stack.isEmpty() ? ItemStack.EMPTY : stack);
    }

    // ------------------------------------------------------------------------------------------------ the gestures

    /**
     * A click on a place, as on any container slot: with nothing carried the stack (the right button: half, rounded up) comes onto
     * the cursor; carrying, an empty jar takes the stack (the right button: one), the same item merges, another item swaps. An empty
     * place of the drawer is put into only by {@link #stageAt}, which says where.
     */
    static boolean pickup(ServerPlayer player, JewelersBenchBlockEntity bench, String group, int index, int button) {
        if (!inRange(group, index)) return false;
        ItemStack carried = carried(player).copy();
        ItemStack there = get(bench, group, index).copy();
        if (carried.isEmpty()) {
            if (there.isEmpty() || !mayTake(bench, group)) return false;
            int n = button == 0 ? there.getCount() : (there.getCount() + 1) / 2;
            ItemStack taken = there.split(n);
            set(bench, group, index, there);
            setCarried(player, taken);
            return true;
        }
        if (there.isEmpty()) {
            if (BenchOperations.STAGING.equals(group) || !mayPlace(bench, group, carried)) return false;
            int n = Math.min(button == 0 ? carried.getCount() : 1, carried.getMaxStackSize());
            set(bench, group, index, carried.split(n));
            setCarried(player, carried);
            return true;
        }
        if (ItemStack.isSameItemSameComponents(there, carried)) {
            if (!mayPlace(bench, group, carried)) return false;
            int room = there.getMaxStackSize() - there.getCount();
            int n = Math.min(button == 0 ? carried.getCount() : 1, room);
            if (n <= 0) return false;
            there.grow(n);
            carried.shrink(n);
            set(bench, group, index, there);
            setCarried(player, carried);
            return true;
        }
        if (!mayPlace(bench, group, carried) || !mayTake(bench, group) || carried.getCount() > carried.getMaxStackSize()) return false;
        set(bench, group, index, carried);
        setCarried(player, there);
        return true;
    }

    /** A shift-click on a place: its stack goes into the inventory, as much as fits; the rest stays. */
    static boolean quickMove(ServerPlayer player, JewelersBenchBlockEntity bench, String group, int index) {
        if (!inRange(group, index) || !mayTake(bench, group)) return false;
        ItemStack there = get(bench, group, index).copy();
        if (there.isEmpty()) return false;
        int before = there.getCount();
        player.getInventory().add(there);
        if (there.getCount() == before) return false;
        set(bench, group, index, there);
        return true;
    }

    /**
     * A double click while carrying: the carried item is gathered onto the cursor until it is full, from the jars, the open drawer
     * and the inventory, part stacks first (as a container's double click gathers).
     */
    static boolean gather(ServerPlayer player, JewelersBenchBlockEntity bench) {
        ItemStack carried = carried(player).copy();
        if (carried.isEmpty()) return false;
        boolean changed = false;
        for (int pass = 0; pass < 2 && carried.getCount() < carried.getMaxStackSize(); pass++) {
            for (String group : new String[]{BenchOperations.SUPPLY, BenchOperations.STAGING}) {
                if (!mayTake(bench, group)) continue;
                for (int i = 0; i < size(group) && carried.getCount() < carried.getMaxStackSize(); i++) {
                    ItemStack there = get(bench, group, i).copy();
                    if (!take(there, carried, pass)) continue;
                    set(bench, group, i, there);
                    changed = true;
                }
            }
            Inventory inventory = player.getInventory();
            for (int i = 0; i < inventory.items.size() && carried.getCount() < carried.getMaxStackSize(); i++) {
                ItemStack there = inventory.items.get(i);
                if (!take(there, carried, pass)) continue;
                changed = true;
            }
        }
        if (changed) setCarried(player, carried);
        return changed;
    }

    /** Moves what fits of {@code from} onto {@code carried} when it is the same item; pass 0 leaves full stacks for pass 1. */
    private static boolean take(ItemStack from, ItemStack carried, int pass) {
        if (from.isEmpty() || !ItemStack.isSameItemSameComponents(from, carried)) return false;
        if (pass == 0 && from.getCount() >= from.getMaxStackSize()) return false;
        int n = Math.min(from.getCount(), carried.getMaxStackSize() - carried.getCount());
        if (n <= 0) return false;
        from.shrink(n);
        carried.grow(n);
        return true;
    }

    /** The mouse wheel over a place while carrying: {@code amount} below 0 puts one in, above 0 takes one back onto the cursor. */
    static boolean wheel(ServerPlayer player, JewelersBenchBlockEntity bench, String group, int index, int amount) {
        if (!inRange(group, index)) return false;
        ItemStack carried = carried(player).copy();
        ItemStack there = get(bench, group, index).copy();
        if (amount < 0) {
            if (carried.isEmpty() || !mayPlace(bench, group, carried)) return false;
            if (there.isEmpty()) {
                if (BenchOperations.STAGING.equals(group)) return false;
                set(bench, group, index, carried.split(1));
            } else if (ItemStack.isSameItemSameComponents(there, carried) && there.getCount() < there.getMaxStackSize()) {
                there.grow(1);
                carried.shrink(1);
                set(bench, group, index, there);
            } else {
                return false;
            }
            setCarried(player, carried);
            return true;
        }
        if (there.isEmpty() || !mayTake(bench, group)) return false;
        if (!carried.isEmpty() && (!ItemStack.isSameItemSameComponents(there, carried) || carried.getCount() >= carried.getMaxStackSize())) return false;
        ItemStack one = there.split(1);
        if (carried.isEmpty()) carried = one;
        else carried.grow(1);
        set(bench, group, index, there);
        setCarried(player, carried);
        return true;
    }

    /**
     * A drag over several places while carrying: the carried stack is shared out over them, evenly with the left button (what is
     * left over stays on the cursor), one each with the right. Places that cannot take the item are skipped.
     */
    static boolean spread(ServerPlayer player, JewelersBenchBlockEntity bench, String group, int[] targets, int button) {
        ItemStack carried = carried(player).copy();
        if (carried.isEmpty() || !mayPlace(bench, group, carried)) return false;
        java.util.List<Integer> places = new java.util.ArrayList<>();
        for (int index : targets) {
            if (!inRange(group, index) || places.contains(index)) continue;
            ItemStack there = get(bench, group, index);
            boolean fits = there.isEmpty() ? !BenchOperations.STAGING.equals(group) : ItemStack.isSameItemSameComponents(there, carried)
                    && there.getCount() < there.getMaxStackSize();
            if (fits) places.add(index);
        }
        if (places.isEmpty()) return false;
        int each = button == 0 ? Math.max(1, carried.getCount() / places.size()) : 1;
        boolean changed = false;
        for (int index : places) {
            if (carried.isEmpty()) break;
            ItemStack there = get(bench, group, index).copy();
            int room = there.isEmpty() ? carried.getMaxStackSize() : there.getMaxStackSize() - there.getCount();
            int n = Math.min(Math.min(each, carried.getCount()), room);
            if (n <= 0) continue;
            ItemStack next = there.isEmpty() ? carried.copyWithCount(n) : there.copyWithCount(there.getCount() + n);
            carried.shrink(n);
            set(bench, group, index, next);
            changed = true;
        }
        if (changed) setCarried(player, carried);
        return changed;
    }

    /**
     * Puts the carried stack ({@code Count} of it, 0 all) into the drawer, standing where the hand let it go ({@code X}, {@code Z},
     * {@code Turn}): moved inside the walls and clear of the stacks already there. Refused, with a word, while the drawer is shut,
     * for what it does not take, and when it has no free place or no clear spot.
     */
    static void stageAt(ServerPlayer player, JewelersBenchBlockEntity bench, CompoundTag args) {
        ItemStack carried = carried(player).copy();
        if (carried.isEmpty()) return;
        if (!bench.drawerOpen()) {
            Feedback.fail(player, "drawer_closed");
            return;
        }
        if (!BenchOperations.isStageable(carried)) {
            Feedback.fail(player, "drawer_cannot_take");
            return;
        }
        int index = args.getInt("Index");
        if (index < 0 || index >= JewelersBenchBlockEntity.STAGING || !bench.staged(index).isEmpty()) index = firstEmpty(bench);
        StagingDrawer.Pose wanted = StagingDrawer.clamped(args.getFloat("X"), args.getFloat("Z"), args.getFloat("Turn"));
        StagingDrawer.Pose pose = index < 0 || wanted == null ? null : StagingDrawer.nearestClear(bench.stagedPoses(), index, wanted);
        if (pose == null) {
            Feedback.fail(player, "drawer_full");
            return;
        }
        int count = args.getInt("Count");
        int n = Math.min(count <= 0 ? carried.getCount() : Math.min(count, carried.getCount()), carried.getMaxStackSize());
        bench.setStaged(index, carried.split(n), pose);
        setCarried(player, carried);
        player.inventoryMenu.broadcastChanges();
        sound(player, bench, 0.35F, 1.3F);
    }

    /** Turns or moves staged stack {@code Index} to {@code X}, {@code Z}, {@code Turn} (inside the walls, clear of the others). */
    static void stagePose(ServerPlayer player, JewelersBenchBlockEntity bench, CompoundTag args) {
        int index = args.getInt("Index");
        if (index < 0 || index >= JewelersBenchBlockEntity.STAGING || bench.staged(index).isEmpty() || !mayTake(bench, BenchOperations.STAGING)) return;
        StagingDrawer.Pose wanted = StagingDrawer.clamped(args.getFloat("X"), args.getFloat("Z"), args.getFloat("Turn"));
        if (wanted == null) return;
        StagingDrawer.Pose pose = StagingDrawer.nearestClear(bench.stagedPoses(), index, wanted);
        if (pose != null) bench.setStagedPose(index, pose);
    }

    private static int firstEmpty(JewelersBenchBlockEntity bench) {
        return bench.firstEmptyStaging();
    }

    @Nullable
    static String generationGroup(CompoundTag args) {
        String group = args.getString("Group");
        return BenchOperations.SUPPLY.equals(group) || BenchOperations.STAGING.equals(group) ? group : null;
    }

    private static void sound(ServerPlayer player, JewelersBenchBlockEntity bench, float volume, float pitch) {
        player.level().playSound(null, bench.getBlockPos(), ModSounds.BENCH_PLACE.get(), SoundSource.BLOCKS, volume, pitch);
    }

    private BenchStorage() {}
}
