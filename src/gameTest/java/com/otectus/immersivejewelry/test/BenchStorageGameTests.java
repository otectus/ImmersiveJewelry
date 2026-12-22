package com.otectus.immersivejewelry.test;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.blockentity.JewelersBenchBlockEntity;
import com.otectus.immersivejewelry.item.CutGemItem;
import com.otectus.immersivejewelry.registry.ModItems;
import com.otectus.immersivejewelry.workstation.BenchOperations;
import com.otectus.immersivejewelry.workstation.BenchStorage;
import com.otectus.immersivejewelry.workstation.WorkCommand;
import com.otectus.immersivejewelry.workstation.WorkSessionManager;
import com.otectus.immersivejewelry.workstation.station.StagingDrawer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.otectus.immersivejewelry.test.TestSupport.STATION;

/**
 * The bench's storage (1.3; Jewelry's own since 1.3.2): the supply jars and the staging drawer take the gestures of any container
 * slot as station commands ({@link BenchStorage}), checked on the server (the jars take this bench's supplies, the drawer the
 * bench's own things and only while open); the drawer's stacks stand where the hand let them go, inside its walls and never inside
 * each other; the staging commands, the preparation of a design's stones, the guards every discrete command passes (sequence,
 * budget, generations, arguments), and saving, loading (a 1.3.0/1.3.1 bench's poses included) and dropping. Every move is
 * counted: what went in equals what is stored, carried, given back or dropped.
 */
@GameTestHolder(ImmersiveJewelry.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BenchStorageGameTests {

    private static JewelersBenchBlockEntity bench(GameTestHelper h) {
        return BenchGameTests.bench(h, STATION);
    }

    private static int count(Player player, net.minecraft.world.item.Item item) {
        int n = 0;
        for (ItemStack s : player.getInventory().items) if (s.is(item)) n += s.getCount();
        return n;
    }

    private static CompoundTag slot(String group, int index, int button, String kind) {
        return TestSupport.args("Group", group, "Index", index, "Button", button, "Kind", kind);
    }

    @GameTest(template = "empty")
    public static void theJarsTakeEveryContainerGesture(GameTestHelper h) {
        JewelersBenchBlockEntity bench = bench(h);
        FakePlayer player = TestSupport.player(h);
        TestSupport.Operator op = TestSupport.operate(h, player, STATION);
        // Carrying 10 compound: a click puts all of it in the empty jar.
        player.inventoryMenu.setCarried(new ItemStack(ModItems.POLISHING_COMPOUND.get(), 10));
        op.command(0L, WorkCommand.SLOT, slot("supply", 0, 0, BenchStorage.PICKUP));
        h.assertTrue(bench.supply(0).getCount() == 10 && player.inventoryMenu.getCarried().isEmpty(), "all ten in the jar");
        // The right button takes half back (rounded up), then puts one in again.
        op.command(0L, WorkCommand.SLOT, slot("supply", 0, 1, BenchStorage.PICKUP));
        h.assertTrue(bench.supply(0).getCount() == 5 && player.inventoryMenu.getCarried().getCount() == 5, "half taken: 5 and 5");
        op.command(0L, WorkCommand.SLOT, slot("supply", 0, 1, BenchStorage.PICKUP));
        h.assertTrue(bench.supply(0).getCount() == 6 && player.inventoryMenu.getCarried().getCount() == 4, "one put back");
        // The wheel: one in, one back.
        CompoundTag in = slot("supply", 0, 0, BenchStorage.WHEEL);
        in.putInt("Amount", -1);
        op.command(0L, WorkCommand.SLOT, in);
        CompoundTag back = slot("supply", 0, 0, BenchStorage.WHEEL);
        back.putInt("Amount", 1);
        op.command(0L, WorkCommand.SLOT, back);
        op.command(0L, WorkCommand.SLOT, back);
        h.assertTrue(bench.supply(0).getCount() == 5 && player.inventoryMenu.getCarried().getCount() == 5, "wheel in, wheel back twice");
        // A drag over the three jars shares the carried stack out evenly (two jars empty, one with compound).
        CompoundTag spread = slot("supply", 1, 0, BenchStorage.SPREAD);
        spread.put("Targets", new IntArrayTag(new int[]{1, 2, 0}));
        op.command(0L, WorkCommand.SLOT, spread);
        h.assertTrue(bench.supply(1).getCount() == 1 && bench.supply(2).getCount() == 1 && bench.supply(0).getCount() == 6
                && player.inventoryMenu.getCarried().getCount() == 2, "spread one each of five over three: "
                + bench.supply(0).getCount() + "/" + bench.supply(1).getCount() + "/" + bench.supply(2).getCount());
        // A double click gathers the carried item back from the jars and the inventory.
        player.getInventory().items.set(5, new ItemStack(ModItems.POLISHING_COMPOUND.get(), 3));
        op.command(0L, WorkCommand.SLOT, slot("supply", 0, 0, BenchStorage.GATHER));
        int total = player.inventoryMenu.getCarried().getCount() + bench.supply(0).getCount() + bench.supply(1).getCount()
                + bench.supply(2).getCount() + count(player, ModItems.POLISHING_COMPOUND.get());
        h.assertTrue(total == 13, "thirteen compound in all, none made or lost: " + total);
        h.assertTrue(player.inventoryMenu.getCarried().getCount() == 13, "everything gathered onto the cursor");
        // A shift-click sends a jar's stack to the inventory.
        op.command(0L, WorkCommand.SLOT, slot("supply", 0, 0, BenchStorage.PICKUP));
        op.command(0L, WorkCommand.SLOT, slot("supply", 0, 0, BenchStorage.QUICK));
        h.assertTrue(bench.supply(0).isEmpty() && count(player, ModItems.POLISHING_COMPOUND.get()) == 13, "shift-click: into the inventory");
        // A jar never takes what the bench has no use for; a stack of another item swaps in only when it is a supply.
        player.inventoryMenu.setCarried(new ItemStack(Items.DIRT, 4));
        op.command(0L, WorkCommand.SLOT, slot("supply", 1, 0, BenchStorage.PICKUP));
        h.assertTrue(bench.supply(1).isEmpty() && player.inventoryMenu.getCarried().is(Items.DIRT), "dirt is no supply");
        player.inventoryMenu.setCarried(new ItemStack(Items.GOLD_NUGGET, 2));
        bench.setSupply(1, new ItemStack(ModItems.POLISHING_COMPOUND.get(), 1));
        op.command(0L, WorkCommand.SLOT, slot("supply", 1, 0, BenchStorage.PICKUP));
        h.assertTrue(bench.supply(1).is(Items.GOLD_NUGGET) && player.inventoryMenu.getCarried().is(ModItems.POLISHING_COMPOUND.get()), "swapped");
        player.inventoryMenu.setCarried(ItemStack.EMPTY);
        TestSupport.cleanup(player);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theDrawerTakesStacksWhereTheHandLetsGoAndOnlyWhileOpen(GameTestHelper h) {
        JewelersBenchBlockEntity bench = bench(h);
        FakePlayer player = TestSupport.player(h);
        TestSupport.Operator op = TestSupport.operate(h, player, STATION);
        player.inventoryMenu.setCarried(new ItemStack(Items.GOLD_NUGGET, 8));
        op.command(0L, WorkCommand.STAGE_AT, TestSupport.args("X", 8.6F, "Z", 2.0F, "Turn", 30F, "Count", 0));
        h.assertTrue(bench.staged(0).isEmpty() && player.inventoryMenu.getCarried().getCount() == 8, "a shut drawer takes nothing");
        op.command(0L, WorkCommand.DRAWER, TestSupport.args("Open", true));
        op.command(0L, WorkCommand.STAGE_AT, TestSupport.args("X", 8.6F, "Z", 2.0F, "Turn", 30F, "Count", 3));
        h.assertTrue(bench.staged(0).getCount() == 3 && player.inventoryMenu.getCarried().getCount() == 5, "three put down where the hand was");
        StagingDrawer.Pose first = bench.stagedPose(0);
        h.assertTrue(Math.abs(first.x() - 8.6F) < 0.01F && Math.abs(first.z() - 2.0F) < 0.01F && Math.abs(first.turn() - 30F) < 0.01F, "at " + first);
        // Let go on the same spot: the next stack stands beside it, never inside it; and one far outside lands inside the walls.
        op.command(0L, WorkCommand.STAGE_AT, TestSupport.args("X", 8.6F, "Z", 2.0F, "Turn", 0F, "Count", 1));
        op.command(0L, WorkCommand.STAGE_AT, TestSupport.args("X", -40F, "Z", 90F, "Turn", 0F, "Count", 1));
        StagingDrawer.Pose[] poses = bench.stagedPoses();
        for (int i = 0; i < 3; i++) {
            h.assertTrue(poses[i] != null && StagingDrawer.clear(poses, i, poses[i].x(), poses[i].z()), "stack " + i + " stands clear: " + poses[i]);
            h.assertTrue(StagingDrawer.surfaceAt(poses[i].x(), poses[i].z()) != null, "stack " + i + " is inside the walls");
        }
        // The fourth place fills, then the drawer is full.
        op.command(0L, WorkCommand.STAGE_AT, TestSupport.args("X", 6.3F, "Z", 3.0F, "Turn", 0F, "Count", 0));
        h.assertTrue(bench.firstEmptyStaging() < 0 && player.inventoryMenu.getCarried().isEmpty(), "four stacks staged, nothing carried");
        int staged = 0;
        for (int i = 0; i < JewelersBenchBlockEntity.STAGING; i++) staged += bench.staged(i).getCount();
        h.assertTrue(staged == 8, "eight nuggets staged in all");
        // The wheel turns a staged stack (STAGE_POSE); a click picks one up, a shift-click sends it to the inventory.
        op.command(0L, WorkCommand.STAGE_POSE, TestSupport.args("Index", 0, "X", first.x(), "Z", first.z(), "Turn", 45F));
        h.assertTrue(Math.abs(bench.stagedPose(0).turn() - 45F) < 0.01F, "turned");
        op.command(0L, WorkCommand.SLOT, slot("staging", 0, 0, BenchStorage.PICKUP));
        h.assertTrue(bench.staged(0).isEmpty() && player.inventoryMenu.getCarried().getCount() == 3, "picked up");
        op.command(0L, WorkCommand.SLOT, slot("staging", 1, 0, BenchStorage.QUICK));
        h.assertTrue(bench.staged(1).isEmpty() && count(player, Items.GOLD_NUGGET) == 1, "shift-click: to the inventory");
        // Shut: nothing comes out by a click.
        op.command(0L, WorkCommand.DRAWER, TestSupport.args("Open", false));
        player.inventoryMenu.setCarried(ItemStack.EMPTY);
        op.command(0L, WorkCommand.SLOT, slot("staging", 2, 0, BenchStorage.PICKUP));
        h.assertTrue(!bench.staged(2).isEmpty() && player.inventoryMenu.getCarried().isEmpty(), "a shut drawer gives nothing");
        // What is not the bench's own is never staged.
        op.command(0L, WorkCommand.DRAWER, TestSupport.args("Open", true));
        player.inventoryMenu.setCarried(new ItemStack(Items.DIRT, 2));
        op.command(0L, WorkCommand.STAGE_AT, TestSupport.args("X", 8.6F, "Z", 2.0F, "Turn", 0F, "Count", 0));
        h.assertTrue(bench.staged(0).isEmpty() && player.inventoryMenu.getCarried().is(Items.DIRT), "dirt is not staged");
        player.inventoryMenu.setCarried(ItemStack.EMPTY);
        TestSupport.cleanup(player);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void stagingMovesRealStacksExactlyOnce(GameTestHelper h) {
        JewelersBenchBlockEntity bench = bench(h);
        FakePlayer player = TestSupport.player(h);
        player.getInventory().items.set(0, new ItemStack(ModItems.POLISHING_COMPOUND.get(), 5));
        player.getInventory().items.set(1, BenchGameTests.stone(TestSupport.RUBY, "round", 0.8F));
        ItemStack stoneCopy = player.getInventory().items.get(1).copy();
        TestSupport.Operator op = TestSupport.operate(h, player, STATION);
        op.command(0L, WorkCommand.STAGE_IN, TestSupport.args("From", 0, "Count", 2));
        h.assertTrue(bench.staged(0).isEmpty() && count(player, ModItems.POLISHING_COMPOUND.get()) == 5, "a shut drawer takes nothing");
        op.command(0L, WorkCommand.DRAWER, TestSupport.args("Open", true));
        h.assertTrue(bench.drawerOpen(), "drawer open");
        op.command(0L, WorkCommand.STAGE_IN, TestSupport.args("From", 0, "Count", 2));
        h.assertTrue(bench.staged(0).getCount() == 2 && count(player, ModItems.POLISHING_COMPOUND.get()) == 3, "two staged, three kept");
        op.command(0L, WorkCommand.STAGE_IN, TestSupport.args("From", 1, "Count", 0));
        h.assertTrue(ItemStack.matches(bench.staged(1), stoneCopy) && player.getInventory().items.get(1).isEmpty(), "the stone staged with its data");
        h.assertTrue(StagingDrawer.clear(bench.stagedPoses(), 1, bench.stagedPose(1).x(), bench.stagedPose(1).z()), "it stands at a free spot");
        op.command(0L, WorkCommand.STAGE_IN, TestSupport.args("From", 2, "Count", 0));
        h.assertTrue(bench.staged(2).isEmpty(), "an empty slot stages nothing");
        // The compound goes on into a jar; the stone back to the inventory, data unchanged.
        op.command(0L, WorkCommand.MOVE_STAGED, TestSupport.args("Index", 0, "Count", 0, "To", "work", "Gen", bench.generation("staging", 0)));
        h.assertTrue(bench.staged(0).isEmpty() && bench.supply(0).getCount() == 2, "the staged compound is a supply now");
        op.command(0L, WorkCommand.MOVE_STAGED, TestSupport.args("Index", 1, "Count", 0, "To", "inventory", "Gen", bench.generation("staging", 1)));
        boolean back = false;
        for (ItemStack s : player.getInventory().items) back |= ItemStack.matches(s, stoneCopy);
        h.assertTrue(back && bench.staged(1).isEmpty(), "the stone is back exactly as it was");
        h.assertTrue(count(player, ModItems.POLISHING_COMPOUND.get()) + bench.supply(0).getCount() == 5, "five compound in all, none made or lost");
        // A creative player's staged stack still moves rather than copies.
        player.getAbilities().instabuild = true;
        op.command(0L, WorkCommand.STAGE_IN, TestSupport.args("From", 0, "Count", 1));
        op.command(0L, WorkCommand.MOVE_STAGED, TestSupport.args("Index", 0, "Count", 0, "To", "work"));
        h.assertTrue(bench.staged(0).isEmpty() && bench.supply(0).getCount() == 3 && count(player, ModItems.POLISHING_COMPOUND.get()) == 2,
                "creative mode moves the real stack too");
        player.getAbilities().instabuild = false;
        TestSupport.cleanup(player);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void staleRepeatedFloodingAndMalformedCommandsChangeNothing(GameTestHelper h) {
        JewelersBenchBlockEntity bench = bench(h);
        FakePlayer player = TestSupport.player(h);
        BenchGameTests.give(h, player, STATION, BenchGameTests.stone(TestSupport.DIAMOND, "round", 0.8F));
        TestSupport.Operator op = TestSupport.operate(h, player, STATION);
        int gen = bench.generation("tray", 0);
        op.command(0L, WorkCommand.TAKE, TestSupport.args("Target", "tray", "Index", 0, "Gen", gen + 1));
        h.assertFalse(bench.tray(0).isEmpty(), "a take made on a stale picture takes nothing");
        op.command(0L, WorkCommand.TAKE, TestSupport.args("Target", "tray", "Index", 0, "Gen", gen));
        h.assertTrue(bench.tray(0).isEmpty(), "the same take on the current picture works");
        // A repeated sequence number is dropped.
        player.getInventory().items.set(0, new ItemStack(ModItems.POLISHING_COMPOUND.get(), 64));
        op.command(0L, WorkCommand.DRAWER, TestSupport.args("Open", true));
        int seq = ++op.commandSeq;
        op.clock += 1000L;
        op.commandAt(seq, WorkCommand.STAGE_IN, TestSupport.args("From", 0, "Count", 1));
        op.commandAt(seq, WorkCommand.STAGE_IN, TestSupport.args("From", 0, "Count", 1));
        h.assertTrue(bench.staged(0).getCount() == 1, "a repeated command runs once");
        // A flood at one instant: the lease's budget lets a burst through, never more.
        op.clock += 5000L;
        for (int i = 0; i < 40; i++) op.commandAt(++op.commandSeq, WorkCommand.STAGE_IN, TestSupport.args("From", 0, "Count", 1));
        int staged = bench.staged(0).getCount() - 1;
        h.assertTrue(staged == WorkSessionManager.COMMAND_BURST, "a burst of " + WorkSessionManager.COMMAND_BURST + " commands, got " + staged);
        h.assertTrue(bench.staged(0).getCount() + count(player, ModItems.POLISHING_COMPOUND.get()) == 64, "every item accounted for");
        // Malformed: a seat with a non-finite offset, a placement from an invalid slot, slot gestures out of shape.
        op.clock += 5000L;
        op.command(0L, WorkCommand.SEAT, TestSupport.args("Tray", 0, "Socket", 0, "Dx", Float.NaN, "Dy", 0F, "Turn", 0F));
        op.command(0L, WorkCommand.PLACE, TestSupport.args("From", -2, "Target", "", "Index", -1));
        op.command(0L, WorkCommand.MOVE_STAGED, TestSupport.args("Index", 9, "Count", 0, "To", "work"));
        op.command(0L, WorkCommand.SLOT, TestSupport.args("Group", "tray", "Index", 0, "Button", 0, "Kind", BenchStorage.PICKUP));
        op.command(0L, WorkCommand.SLOT, TestSupport.args("Group", "staging", "Index", 0, "Button", 7, "Kind", BenchStorage.PICKUP));
        op.command(0L, WorkCommand.STAGE_AT, TestSupport.args("X", Float.POSITIVE_INFINITY, "Z", 2F, "Turn", 0F, "Count", 0));
        int before = bench.staged(0).getCount();
        op.command(0L, WorkCommand.SLOT, TestSupport.args("Group", "staging", "Index", 0, "Button", 0, "Kind", BenchStorage.PICKUP,
                "Gen", bench.generation("staging", 0) + 1));
        h.assertTrue(bench.work() == null && bench.socket(0).isEmpty() && bench.staged(0).getCount() == before
                && player.inventoryMenu.getCarried().isEmpty(), "malformed and stale commands change nothing");
        TestSupport.cleanup(player);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void preparingMovesExactlyTheStonesStillNeeded(GameTestHelper h) {
        JewelersBenchBlockEntity bench = bench(h);
        FakePlayer player = TestSupport.player(h);
        // Three identical stones in one stack, and two better single ones.
        ItemStack three = BenchGameTests.stone(TestSupport.DIAMOND, "round", 0.7F);
        three.setCount(3);
        player.getInventory().items.set(0, three);
        player.getInventory().items.set(1, BenchGameTests.stone(TestSupport.DIAMOND, "round", 0.95F));
        player.getInventory().items.set(2, BenchGameTests.stone(TestSupport.RUBY, "round", 0.99F));
        TestSupport.Operator op = TestSupport.operate(h, player, STATION);
        // A solitaire with a preference for the stack: exactly one stone, from that stack.
        CompoundTag args = TestSupport.args("Design", ImmersiveJewelry.id("designs/solitaire_ring").toString(), "Gem", TestSupport.DIAMOND.toString());
        args.put("Prefer", new IntArrayTag(new int[]{0}));
        op.command(0L, WorkCommand.PREPARE, args);
        h.assertTrue(bench.tray(0).getCount() == 1 && player.getInventory().items.get(0).getCount() == 2, "one stone from the preferred stack");
        op.command(0L, WorkCommand.PREPARE, args);
        h.assertTrue(bench.tray(1).isEmpty() && player.getInventory().items.get(0).getCount() == 2, "nothing more when the tray holds enough");
        // A trilogy (three of one gem): two more diamonds, best cut first; the better ruby stays (another gem).
        op.command(0L, WorkCommand.PREPARE, TestSupport.args("Design", ImmersiveJewelry.id("designs/trilogy_ring").toString()));
        int diamonds = 0;
        for (int i = 0; i < JewelersBenchBlockEntity.TRAY; i++) {
            if (CutGemItem.data(bench.tray(i)).map(g -> g.gem().equals(TestSupport.DIAMOND)).orElse(false)) diamonds += bench.tray(i).getCount();
        }
        h.assertTrue(diamonds == 3, "three diamonds in the tray, got " + diamonds);
        h.assertTrue(player.getInventory().items.get(1).isEmpty(), "the best diamond was taken first");
        h.assertTrue(!player.getInventory().items.get(2).isEmpty(), "the ruby was never mixed in");
        h.assertTrue(player.getInventory().items.get(0).getCount() == 1, "one of the stack left: exactly what was needed moved");
        h.assertTrue(bench.work() == null, "preparing starts no work");
        TestSupport.cleanup(player);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theDrawerSavesLoadsAndDropsWithEveryStackOnce(GameTestHelper h) {
        JewelersBenchBlockEntity bench = bench(h);
        bench.setSupply(0, new ItemStack(ModItems.POLISHING_COMPOUND.get(), 4));
        bench.setTray(3, BenchGameTests.stone(TestSupport.RUBY, "round", 0.8F));
        bench.setStaged(0, new ItemStack(Items.GOLD_NUGGET, 9), StagingDrawer.clamped(8.6F, 2.0F, 30F));
        bench.setStaged(2, BenchGameTests.stone(TestSupport.DIAMOND, "round", 0.6F));
        bench.setDrawerOpen(true);
        var reg = h.getLevel().registryAccess();
        CompoundTag saved = bench.saveWithoutMetadata(reg);
        h.assertTrue(saved.getInt("Format") == JewelersBenchBlockEntity.FORMAT, "still format 2");
        h.assertTrue(saved.getList("StagingPoses", 10).size() == 2 && !saved.contains("Station"), "the poses are the bench's own now");
        // A format-2 bench without a clamp (but with tray and supplies) is no 1.1 bench.
        JewelersBenchBlockEntity loaded = new JewelersBenchBlockEntity(bench.getBlockPos(), bench.getBlockState());
        CompoundTag copy = saved.copy();
        // A pose for an empty place is presentation without a stack: dropped on load.
        ListTag poses = copy.getList("StagingPoses", 10);
        poses.add(StagingDrawer.clamped(6.3F, 3F, 0F).save(3));
        copy.put("StagingPoses", poses);
        loaded.loadWithComponents(copy, reg);
        h.assertTrue(loaded.clamp().isEmpty() && loaded.supply(0).getCount() == 4 && !loaded.tray(3).isEmpty(), "format 2 read as format 2");
        h.assertTrue(loaded.staged(0).getCount() == 9 && ItemStack.matches(loaded.staged(2), bench.staged(2)) && loaded.drawerOpen(), "the drawer");
        h.assertTrue(loaded.stagedPose(0).equals(bench.stagedPose(0)) && loaded.stagedPose(2).equals(bench.stagedPose(2)), "the poses");
        h.assertTrue(loaded.stagedPoses()[3] == null, "no pose without a stack");
        // A bench saved by 1.2 has no drawer: empty and shut, nothing copied into it.
        CompoundTag old = saved.copy();
        old.remove("Staging");
        old.remove("DrawerOpen");
        old.remove("StagingPoses");
        JewelersBenchBlockEntity older = new JewelersBenchBlockEntity(bench.getBlockPos(), bench.getBlockState());
        older.loadWithComponents(old, reg);
        boolean empty = !older.drawerOpen();
        for (int i = 0; i < JewelersBenchBlockEntity.STAGING; i++) empty &= older.staged(i).isEmpty();
        h.assertTrue(empty && older.supply(0).getCount() == 4 && !older.tray(3).isEmpty(), "1.2 bench: drawer empty, the rest unchanged");
        // Breaking drops each stack once, the drawer's included.
        bench.dropContents();
        AABB around = new AABB(bench.getBlockPos()).inflate(2);
        int nuggets = 0, compound = 0, stones = 0;
        for (ItemEntity e : TestSupport.freshDrops(h, bench.getBlockPos())) {
            ItemStack s = e.getItem();
            if (s.is(Items.GOLD_NUGGET)) nuggets += s.getCount();
            if (s.is(ModItems.POLISHING_COMPOUND.get())) compound += s.getCount();
            if (s.is(ModItems.CUT_GEM.get())) stones += s.getCount();
        }
        h.assertTrue(nuggets == 9 && compound == 4 && stones == 2, "dropped once: " + nuggets + " nuggets, " + compound + " compound, " + stones + " stones");
        h.assertTrue(bench.isEmpty(), "nothing left behind");
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, around)) e.discard();
        h.succeed();
    }

    /** A bench saved by 1.3.0 or 1.3.1 (Diegesis' part of its state under {@code Station}) loads with its stacks where they stood. */
    @GameTest(template = "empty")
    public static void aDiegesisEraBenchLoadsWithItsStacksWhereTheyStood(GameTestHelper h) {
        JewelersBenchBlockEntity bench = bench(h);
        bench.setStaged(0, new ItemStack(Items.GOLD_NUGGET, 5));
        bench.setStaged(1, new ItemStack(ModItems.POLISHING_COMPOUND.get(), 2));
        var reg = h.getLevel().registryAccess();
        CompoundTag saved = bench.saveWithoutMetadata(reg);
        saved.remove("StagingPoses");
        CompoundTag station = new CompoundTag();
        ListTag poses = new ListTag();
        poses.add(diegesisPose(0, 6.2F, 2.0F, 90F));
        poses.add(diegesisPose(1, 8.7F, 2.9F, 0F));
        poses.add(diegesisPose(3, 8.0F, 2.0F, 0F)); // a place without a stack
        station.put("poses", poses);
        station.put("slots", new CompoundTag());
        saved.put("Station", station);
        JewelersBenchBlockEntity loaded = new JewelersBenchBlockEntity(bench.getBlockPos(), bench.getBlockState());
        loaded.loadWithComponents(saved, reg);
        h.assertTrue(loaded.staged(0).getCount() == 5 && loaded.staged(1).getCount() == 2, "the staged stacks");
        StagingDrawer.Pose a = loaded.stagedPose(0), b = loaded.stagedPose(1);
        h.assertTrue(Math.abs(a.x() - 6.2F) < 0.01F && Math.abs(a.z() - 2.0F) < 0.01F && Math.abs(a.turn() - 90F) < 0.5F, "stack 0 where it stood: " + a);
        h.assertTrue(Math.abs(b.x() - 8.7F) < 0.01F && Math.abs(b.z() - 2.9F) < 0.01F, "stack 1 where it stood: " + b);
        h.assertTrue(loaded.stagedPoses()[3] == null, "no pose for an empty place");
        CompoundTag again = loaded.saveWithoutMetadata(reg);
        h.assertTrue(!again.contains("Station") && again.getList("StagingPoses", 10).size() == 2, "saved the new way from now on");
        h.succeed();
    }

    private static CompoundTag diegesisPose(int slot, float x, float z, float yaw) {
        CompoundTag tag = new CompoundTag();
        float half = (float) Math.toRadians(yaw) / 2F;
        tag.putFloat("x", x);
        tag.putFloat("y", 14.12F);
        tag.putFloat("z", z);
        tag.putFloat("lift", 0.4F);
        tag.putFloat("qx", 0F);
        tag.putFloat("qy", (float) Math.sin(half));
        tag.putFloat("qz", 0F);
        tag.putFloat("qw", (float) Math.cos(half));
        tag.putFloat("scale", 1F);
        tag.putInt("on", -1);
        tag.putString("Group", "staging");
        tag.putInt("Slot", slot);
        return tag;
    }

    /** A client's copy of the bench, fed the server's update tag, names the generations the server checks and shows the poses. */
    @GameTest(template = "empty")
    public static void aSyncedCopyCarriesTheGenerationsCommandsName(GameTestHelper h) {
        JewelersBenchBlockEntity bench = bench(h);
        FakePlayer player = TestSupport.player(h);
        BenchGameTests.give(h, player, STATION, BenchGameTests.goldRingBlank());
        BenchGameTests.give(h, player, STATION, new ItemStack(ModItems.JEWELERS_PLIERS.get()));
        BenchGameTests.give(h, player, STATION, BenchGameTests.stone(TestSupport.DIAMOND, "round", 0.9F));
        bench.setStaged(1, new ItemStack(Items.GOLD_NUGGET, 2), StagingDrawer.clamped(6.4F, 2.2F, 15F));
        TestSupport.Operator op = TestSupport.operate(h, player, STATION);
        op.command(0L, WorkCommand.SELECT_DESIGN, TestSupport.args("Design", ImmersiveJewelry.id("designs/solitaire_ring")));
        var reg = h.getLevel().registryAccess();
        JewelersBenchBlockEntity client = new JewelersBenchBlockEntity(bench.getBlockPos(), bench.getBlockState());
        client.handleUpdateTag(bench.getUpdateTag(reg), reg);
        int gen = client.generation("tray", 0);
        h.assertTrue(gen == bench.generation("tray", 0) && gen > 0, "the copy's tray generation " + gen + " is the server's " + bench.generation("tray", 0));
        h.assertTrue(client.stagedPose(1).equals(bench.stagedPose(1)), "every watcher sees the staged stack where it stands");
        long id = client.work().id();
        op.command(id, WorkCommand.SEAT, TestSupport.args("Tray", 0, "Socket", 0, "Dx", 0F, "Dy", 0F, "Turn", 0F, "Gen", gen));
        h.assertTrue(!bench.socket(0).isEmpty(), "seated with the generation the copy showed");
        TestSupport.cleanup(player);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void walkingUpRetrievesAStagedStackFromAShutDrawer(GameTestHelper h) {
        JewelersBenchBlockEntity bench = bench(h);
        FakePlayer player = TestSupport.player(h);
        bench.setStaged(1, new ItemStack(Items.GOLD_NUGGET, 3));
        player.setShiftKeyDown(true);
        TestSupport.use(h, player);
        player.setShiftKeyDown(false);
        h.assertTrue(bench.staged(1).isEmpty() && count(player, Items.GOLD_NUGGET) == 3, "sneak-use takes the staged stack back");
        TestSupport.cleanup(player);
        h.succeed();
    }

    /** Whatever ends a lease, a stack left on the cursor at the station goes back into the inventory. */
    @GameTest(template = "empty")
    public static void theCursorStackGoesBackWheneverALeaseEnds(GameTestHelper h) {
        JewelersBenchBlockEntity bench = bench(h);
        TestSupport.LivePlayer p = TestSupport.LivePlayer.join(h, "JewelerCursor");
        try {
            p.hold(ItemStack.EMPTY, ItemStack.EMPTY);
            p.use(h);
            h.assertTrue(p.lease(h) != null, "working");
            p.player.inventoryMenu.setCarried(new ItemStack(ModItems.POLISHING_COMPOUND.get(), 6));
            // The server ends it (a reload, damage): the same as leaving.
            WorkSessionManager.onInterrupted(p.player);
            h.assertTrue(p.lease(h) == null && p.player.inventoryMenu.getCarried().isEmpty(), "nothing left on the cursor");
            h.assertTrue(count(p.player, ModItems.POLISHING_COMPOUND.get()) == 6, "all six are in the inventory");
            h.assertTrue(BenchOperations.isSupply(new ItemStack(ModItems.POLISHING_COMPOUND.get()), bench), "compound is a supply");
        } finally {
            p.leave();
        }
        h.succeed();
    }
}
