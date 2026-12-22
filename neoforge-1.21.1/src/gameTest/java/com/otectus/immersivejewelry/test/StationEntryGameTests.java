package com.otectus.immersivejewelry.test;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.blockentity.JewelersBenchBlockEntity;
import com.otectus.immersivejewelry.blockentity.LapidaryWheelBlockEntity;
import com.otectus.immersivejewelry.network.packet.WorkClosePacket;
import com.otectus.immersivejewelry.network.packet.WorkLeasePacket;
import com.otectus.immersivejewelry.registry.ModBlocks;
import com.otectus.immersivejewelry.registry.ModItems;
import com.otectus.immersivejewelry.workstation.WorkSessionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.otectus.immersivejewelry.test.TestSupport.STATION;

/**
 * Opening and leaving the stations without Diegesis (1.3.2), through the block's own use and the packets the server really sends
 * a joined player: one decision for every click (put a held item down when the station takes it right now, take with a sneak
 * and an empty hand, otherwise work there), one message for every refusal, the lease as the client's only signal, and every way
 * out returning the cursor stack and keeping the work.
 */
@GameTestHolder(ImmersiveJewelry.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StationEntryGameTests {

    @GameTest(template = "empty")
    public static void theStationsNeedNoLibrary(GameTestHelper h) {
        var info = ModList.get().getModContainerById(ImmersiveJewelry.MOD_ID).orElseThrow().getModInfo();
        h.assertTrue(info.getDependencies().stream().noneMatch(d -> d.getModId().equals("diegesis")), "Diegesis is no dependency of any kind");
        h.succeed();
    }

    private static int granted(List<WorkLeasePacket> leases) {
        return leases.isEmpty() ? 0 : leases.get(leases.size() - 1).token();
    }

    @GameTest(template = "empty")
    public static void anEmptyHandOpensTheBenchAndLeavingPutsTheCursorStackBack(GameTestHelper h) {
        JewelersBenchBlockEntity bench = BenchGameTests.bench(h, STATION);
        TestSupport.LivePlayer p = TestSupport.LivePlayer.join(h, "JewelerEntry");
        try {
            // An empty main hand opens, whatever the offhand holds (1.3.1's offhand case).
            p.hold(ItemStack.EMPTY, new ItemStack(Items.TORCH, 4));
            p.use(h);
            WorkSessionManager.Lease lease = p.lease(h);
            h.assertTrue(lease != null, "the empty hand opened the bench");
            h.assertTrue(granted(p.leases()) == lease.token && p.leases().get(0).pos().equals(bench.getBlockPos()), "the client was sent its lease");
            h.assertTrue(p.player.getUUID().equals(bench.operator()), "everyone sees who works there");
            h.assertTrue(p.notices().isEmpty(), "opening says nothing");
            h.assertTrue(p.player.getOffhandItem().is(Items.TORCH) && p.player.getOffhandItem().getCount() == 4, "the offhand is untouched");
            // A stack on the cursor when the player leaves goes back into the inventory.
            p.player.inventoryMenu.setCarried(new ItemStack(Items.GOLD_NUGGET, 3));
            WorkClosePacket.close(p.player, bench.getBlockPos(), lease.token + 1);
            h.assertTrue(p.lease(h) != null, "a close naming another lease ends nothing");
            WorkClosePacket.close(p.player, bench.getBlockPos(), lease.token);
            h.assertTrue(p.lease(h) == null && bench.operator() == null, "leaving ends the lease");
            h.assertTrue(granted(p.leases()) == 0, "the client hears that it ended");
            h.assertTrue(p.player.inventoryMenu.getCarried().isEmpty(), "nothing is left on the cursor");
            int nuggets = 0;
            for (ItemStack s : p.player.getInventory().items) if (s.is(Items.GOLD_NUGGET)) nuggets += s.getCount();
            h.assertTrue(nuggets == 3, "the carried stack is in the inventory");
            // And again: open, leave, open, as often as the player likes; no stale lease. (The nuggets went back into the first
            // free slot, the hand's, as when any inventory closes: with them in hand a click would put them into a jar.)
            p.player.getInventory().clearContent();
            for (int i = 0; i < 5; i++) {
                p.use(h);
                WorkSessionManager.Lease again = p.lease(h);
                h.assertTrue(again != null, "opened again (" + i + ")");
                WorkClosePacket.close(p.player, bench.getBlockPos(), again.token);
                h.assertTrue(p.lease(h) == null, "left again (" + i + ")");
            }
            h.assertTrue(WorkSessionManager.leaseAt(h.getLevel(), bench.getBlockPos()) == null, "no lease is left behind");
        } finally {
            p.leave();
        }
        h.succeed();
    }

    /** IJ-D1's matrix: what the main hand holds decides; an item the bench takes now is put down, anything else opens it. */
    @GameTest(template = "empty")
    public static void whatTheHandHoldsDecidesWhatTheBenchDoes(GameTestHelper h) {
        JewelersBenchBlockEntity bench = BenchGameTests.bench(h, STATION);
        TestSupport.LivePlayer p = TestSupport.LivePlayer.join(h, "JewelerHands");
        try {
            // Something the bench has no use for opens it.
            p.hold(new ItemStack(Items.STICK), ItemStack.EMPTY);
            p.use(h);
            h.assertTrue(p.lease(h) != null && p.player.getMainHandItem().is(Items.STICK), "a stick opens the bench and stays in hand");
            WorkSessionManager.release(p.player.getUUID(), p.player.server, null);
            // Pliers with the dock free are docked, and that is said.
            p.clear();
            p.hold(new ItemStack(ModItems.JEWELERS_PLIERS.get()), ItemStack.EMPTY);
            p.use(h);
            h.assertTrue(!bench.dock().isEmpty() && p.player.getMainHandItem().isEmpty() && p.lease(h) == null, "the pliers are docked");
            h.assertTrue(p.notices().contains("message.immersive_jewelry.pliers_docked"), "docking says so: " + p.notices());
            // Pliers with the dock taken open the bench (before 1.3.2 they could never open it).
            p.clear();
            p.hold(new ItemStack(ModItems.FINE_PLIERS.get()), ItemStack.EMPTY);
            p.use(h);
            h.assertTrue(p.lease(h) != null && p.player.getMainHandItem().is(ModItems.FINE_PLIERS.get()), "pliers open the bench when the dock is taken");
            WorkSessionManager.release(p.player.getUUID(), p.player.server, null);
            // A blank goes into the empty clamp; a second one opens the bench.
            p.hold(BenchGameTests.goldRingBlank(), ItemStack.EMPTY);
            p.use(h);
            h.assertTrue(!bench.clamp().isEmpty() && p.lease(h) == null, "the blank is clamped");
            p.hold(BenchGameTests.goldRingBlank(), ItemStack.EMPTY);
            p.use(h);
            h.assertTrue(p.lease(h) != null && !p.player.getMainHandItem().isEmpty(), "a blank the clamp cannot take opens the bench");
            WorkSessionManager.release(p.player.getUUID(), p.player.server, null);
            // Sneaking with an empty hand takes something and opens nothing.
            p.hold(ItemStack.EMPTY, ItemStack.EMPTY);
            p.player.setShiftKeyDown(true);
            p.use(h);
            p.player.setShiftKeyDown(false);
            h.assertTrue(p.lease(h) == null, "sneak-use takes, it never opens");
        } finally {
            p.leave();
        }
        h.succeed();
    }

    /** Every refused open says why, once, and moves nothing. */
    @GameTest(template = "empty")
    public static void aRefusedOpenSaysWhyOnce(GameTestHelper h) {
        JewelersBenchBlockEntity bench = BenchGameTests.bench(h, STATION);
        bench.setTray(0, BenchGameTests.stone(TestSupport.DIAMOND, "round", 0.7F));
        TestSupport.LivePlayer owner = TestSupport.LivePlayer.join(h, "JewelerOwner");
        TestSupport.LivePlayer guest = TestSupport.LivePlayer.join(h, "JewelerGuest");
        try {
            owner.hold(ItemStack.EMPTY, ItemStack.EMPTY);
            owner.use(h);
            h.assertTrue(owner.lease(h) != null, "the owner works here");
            var reg = h.getLevel().registryAccess();
            var before = bench.saveWithoutMetadata(reg);
            guest.hold(ItemStack.EMPTY, ItemStack.EMPTY);
            guest.clear();
            guest.use(h);
            h.assertTrue(guest.lease(h) == null && owner.lease(h) != null, "one operator; the owner keeps working");
            h.assertTrue(guest.notices().equals(List.of("message.immersive_jewelry.station_in_use")), "once, and why: " + guest.notices());
            h.assertTrue(before.equals(bench.saveWithoutMetadata(reg)), "a refusal moves nothing");
            WorkSessionManager.release(owner.player.getUUID(), owner.player.server, null);
            // Too far away (the block can still be clicked from a little further than the station can be worked).
            BlockPos pos = bench.getBlockPos();
            guest.player.teleportTo(h.getLevel(), pos.getX() + 0.5, pos.getY(), pos.getZ() + 7.5, 180F, 0F);
            guest.clear();
            guest.use(h);
            h.assertTrue(guest.lease(h) == null, "too far: no lease");
            h.assertTrue(guest.notices().equals(List.of("message.immersive_jewelry.station_too_far")), "too far, said once: " + guest.notices());
            // A fake player (automation) never works a station, and is told nothing.
            TestSupport.NoticePlayer fake = TestSupport.noticePlayer(h);
            TestSupport.use(h, fake);
            h.assertTrue(WorkSessionManager.leaseAt(h.getLevel(), pos) == null && fake.noticeKey().isEmpty(), "no lease for a fake player");
            TestSupport.cleanup(fake);
        } finally {
            owner.leave();
            guest.leave();
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theWheelDecidesTheSameWay(GameTestHelper h) {
        h.setBlock(STATION, ModBlocks.LAPIDARY_WHEEL.get());
        LapidaryWheelBlockEntity wheel = (LapidaryWheelBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(STATION));
        TestSupport.LivePlayer p = TestSupport.LivePlayer.join(h, "LapidaryEntry");
        try {
            p.hold(ItemStack.EMPTY, ItemStack.EMPTY);
            p.use(h);
            h.assertTrue(p.lease(h) != null, "an empty hand opens the wheel");
            WorkSessionManager.release(p.player.getUUID(), p.player.server, null);
            // A stone the empty quill takes is mounted; another one with the quill taken opens the wheel.
            p.hold(new ItemStack(Items.DIAMOND, 2), ItemStack.EMPTY);
            p.use(h);
            h.assertTrue(wheel.hasStone() && p.lease(h) == null && p.player.getMainHandItem().getCount() == 1, "the diamond is mounted");
            p.use(h);
            h.assertTrue(p.lease(h) != null && p.player.getMainHandItem().getCount() == 1, "with the quill taken the wheel opens");
            WorkSessionManager.release(p.player.getUUID(), p.player.server, null);
            // A lap always goes on the spindle (nothing on the lap yet).
            p.hold(new ItemStack(ModItems.DIAMOND_LAP.get()), ItemStack.EMPTY);
            p.use(h);
            h.assertTrue(wheel.lap().is(ModItems.DIAMOND_LAP.get()) && p.lease(h) == null, "the lap is installed");
        } finally {
            p.leave();
        }
        h.succeed();
    }

    /** A player carried away from the station (water, a piston) stops working there, without any input from them. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aLeaseEndsWhenThePlayerIsCarriedOff(GameTestHelper h) {
        JewelersBenchBlockEntity bench = BenchGameTests.bench(h, STATION);
        TestSupport.LivePlayer p = TestSupport.LivePlayer.join(h, "JewelerAdrift");
        p.hold(ItemStack.EMPTY, ItemStack.EMPTY);
        p.use(h);
        h.assertTrue(p.lease(h) != null, "working");
        BlockPos pos = bench.getBlockPos();
        p.player.teleportTo(h.getLevel(), pos.getX() + 0.5, pos.getY(), pos.getZ() + 12.5, 0F, 0F);
        p.clear();
        h.runAfterDelay(25, () -> {
            try {
                h.assertTrue(p.lease(h) == null && bench.operator() == null, "the lease ended on its own");
                h.assertTrue(granted(p.leases()) == 0 && p.notices().contains("message.immersive_jewelry.work_interrupted"),
                        "the client heard it, with a word: " + p.notices());
            } finally {
                p.leave();
            }
            h.succeed();
        });
    }
}
