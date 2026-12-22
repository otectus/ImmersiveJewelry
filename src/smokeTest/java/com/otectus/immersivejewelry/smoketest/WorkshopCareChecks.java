package com.otectus.immersivejewelry.smoketest;

import com.otectus.immersivejewelry.api.gem.GemDamage;
import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.api.jewelry.JewelryData;
import com.otectus.immersivejewelry.api.jewelry.MetalRef;
import com.otectus.immersivejewelry.api.jewelry.SettingDefect;
import com.otectus.immersivejewelry.blockentity.JewelersBenchBlockEntity;
import com.otectus.immersivejewelry.blockentity.LapidaryWheelBlockEntity;
import com.otectus.immersivejewelry.client.workstation.WorkstationClient;
import com.otectus.immersivejewelry.client.workstation.WorkstationKeys;
import com.otectus.immersivejewelry.config.ClientConfig;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.item.CutGemItem;
import com.otectus.immersivejewelry.item.RoughGemItem;
import com.otectus.immersivejewelry.jewelry.JewelryFactory;
import com.otectus.immersivejewelry.registry.ModItems;
import com.otectus.immersivejewelry.testing.SettingBot;
import com.otectus.immersivejewelry.testing.SurfaceBot;
import com.otectus.immersivejewelry.workstation.BenchOperations;
import com.otectus.immersivejewelry.workstation.WheelOperations;
import com.otectus.immersivejewelry.workstation.sim.WorkSample;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

import static com.otectus.immersivejewelry.ImmersiveJewelry.id;
import static com.otectus.immersivejewelry.smoketest.ClientSmokeTest.*;

/**
 * Disposable-world keyframes for tools and work states outside the normal solitaire path.
 * Keyboard input drives each tool. Between captures the server advances the same operations
 * with the GameTest players' control samples, without altering a simulation's result.
 */
final class WorkshopCareChecks {
    private static final List<String> CUTS = List.of("cabochon", "round", "emerald", "brilliant");
    private static final List<String> GEMS = List.of("ruby", "sapphire", "emerald", "amethyst");

    static void script() {
        enter(true);
        add("wheel_access", 250, WorkshopCareChecks::wheelViews);
        leave();
        enter(false);
        add("bench_storage", 75, WorkshopCareChecks::storage);
        setting("bezel", "PUSHER");
        surface("polish", "CLOTH", "polished", 0);
        setting("retighten", "PLIERS");
        surface("repair", "BURNISHER", "polished", 0);
        surface("burnish", "BURNISHER", "burnished", 0);
        surface("patina", "BRUSH", "antique", 0);
        surface("wipe", "CLOTH", "antique", 1);
        setting("remove", "PLIERS");
        leave();
    }

    private static void enter(boolean atWheel) {
        add(atWheel ? "focus_wheel" : "focus_bench", 100, (mc,t) -> {
            BlockPos pos = atWheel ? wheel() : bench();
            if (t == 0) {
                mc.options.hideGui = false;
                checks.put("care_accessibility", ClientConfig.get(ClientConfig.HIGH_CONTRAST_MINIGAMES)
                        && ClientConfig.get(ClientConfig.REDUCED_MOTION));
                stand(mc, pos, 2, 40F);
            }
            if (t == 10 || t == 60 && !WorkstationClient.focusActive()) use(mc, pos);
            return t > 24 && WorkstationClient.focusActive() && WorkstationClient.operates(pos);
        });
    }

    private static void leave() {
        add("leave_care", 55, (mc,t) -> {
            if (t == 0) releaseKeys(mc);
            if (t == 2 || t == 24 && WorkstationClient.focusActive()) escape(mc);
            return t > 15 && !WorkstationClient.focusActive() && mc.screen == null;
        });
    }

    private static GemData stone(int index) {
        var defs = JewelryDefinitions.server();
        return JewelryFactory.sampleCut(defs.gem(id(GEMS.get(index % 4))), defs.cut(id(CUTS.get(index % 4))), .9F);
    }

    private static boolean wheelViews(Minecraft mc, int t) {
        var w = (LapidaryWheelBlockEntity) mc.level.getBlockEntity(wheel());
        if (t == 0) server(mc, (s,p) -> {
            var station = (LapidaryWheelBlockEntity) s.overworld().getBlockEntity(wheel());
            station.swapLap(new ItemStack(ModItems.DIAMOND_LAP.get()));
            station.setStone(RoughGemItem.create(GemData.rough(id("ruby"), GemData.MAX_SIZE, .85F, .12F)));
            WheelOperations.planCut(p, station, id("brilliant"), false);
        });
        if (t == 16) {
            checks.put("care_maximum_rough", w.work().isPresent() && WheelOperations.stoneData(w).size() == GemData.MAX_SIZE);
            shot(mc,"care_maximum_rough");
            hold(mc, WorkstationKeys.LEFT, true);
            hold(mc, WorkstationKeys.APPLY, true);
        }
        if (t == 45) {
            checks.put("care_keyboard_cut", w.work().map(order -> order.started() && order.sim().sweep() > .7F).orElse(false));
            shot(mc, "care_sweep_left");
            hold(mc, WorkstationKeys.LEFT, false);
            hold(mc, WorkstationKeys.RIGHT, true);
        }
        if (t == 95) {
            checks.put("care_reverse_sweep", w.work().map(order -> order.sim().sweep() < -.7F).orElse(false));
            shot(mc, "care_sweep_right");
            releaseKeys(mc);
        }
        if (t == 104) press(mc, WorkstationKeys.COOL);
        if (t == 110) shot(mc, "care_cool");
        if (t == 132) server(mc, (s,p) -> {
            var station = (LapidaryWheelBlockEntity) s.overworld().getBlockEntity(wheel());
            WheelOperations.planCut(p, station, id("round"), true);
        });
        if (t == 148) {
            checks.put("care_recut", w.work().map(order -> order.recut() && id("round").equals(order.cut())).orElse(false));
            shot(mc, "care_recut");
        }
        if (t >= 150 && t < 230) {
            int index = (t-150)/20;
            if (t % 20 == 10) server(mc, (s,p) -> {
                var station = (LapidaryWheelBlockEntity) s.overworld().getBlockEntity(wheel());
                GemData gem = stone(index);
                station.setStone(CutGemItem.create(index == 2 ? gem.withDamage(GemDamage.CHIPPED) : gem));
                if (index == 2) station.swapLap(new ItemStack(ModItems.EMERY_LAP.get()));
            });
            if (t % 20 == 6) {
                String cut = CUTS.get(index);
                var data = WheelOperations.stoneData(w);
                checks.put("care_" + cut, data != null && id(cut).equals(data.cut())
                        && (index != 2 || data.damage() == GemDamage.CHIPPED));
                shot(mc, "care_" + cut);
            }
        }
        if (t == 230) server(mc, (s,p) -> WheelOperations.takeStone(p,
                (LapidaryWheelBlockEntity) s.overworld().getBlockEntity(wheel())));
        if (t == 242) {
            checks.put("care_wheel_emptied", w.stone().isEmpty() && w.work().isEmpty());
            shot(mc, "care_empty_wheel");
        }
        return t >= 244;
    }

    private static void atBench(Minecraft mc, BiConsumer<ServerPlayer,JewelersBenchBlockEntity> action) {
        server(mc, (s,p) -> action.accept(p, (JewelersBenchBlockEntity) s.overworld().getBlockEntity(bench())));
    }

    private static boolean storage(Minecraft mc, int t) {
        var b = clientBench(mc);
        if (t == 0) atBench(mc, (p,station) -> {
            station.setDock(new ItemStack(ModItems.JEWELERS_PLIERS.get()));
            station.setClamp(JewelryFactory.blank(ModItems.RING_BLANK.get(), MetalRef.of(GOLD), .9F));
            for (int i = 0; i < JewelersBenchBlockEntity.TRAY; i++) station.setTray(i, CutGemItem.create(stone(i)));
            station.setSupply(0, new ItemStack(ModItems.POLISHING_COMPOUND.get(), 2));
            station.setSupply(1, new ItemStack(Items.GOLD_NUGGET, 2));
            station.setSupply(2, new ItemStack(Items.GUNPOWDER, 2));
            station.setDrawerOpen(true);
            for (int i = 0; i < JewelersBenchBlockEntity.STAGING; i++) station.setStaged(i, CutGemItem.create(stone(i)));
        });
        if (t == 22) {
            checks.put("care_stocked", b.drawerOpen() && b.firstEmptyStaging() == -1 && b.firstEmptyTray() == -1
                    && b.supply(0).getCount() == 2 && b.supply(1).getCount() == 2 && b.supply(2).getCount() == 2);
            shot(mc, "care_stocked");
        }
        if (t == 25) atBench(mc, (p,station) -> {
            station.setDrawerOpen(false);
            BenchOperations.selectDesign(p,station,id("designs/bezel_ring"));
            BenchOperations.seat(p,station,0,0,0,0,0);
        });
        if (t == 40) {
            checks.put("care_bezel_seated", b.seatedCount() == 1 && b.tray(0).isEmpty());
            shot(mc,"care_bezel_seated");
        }
        if (t == 43) atBench(mc, (p,station) -> BenchOperations.cancelPlan(p,station,false));
        if (t == 55) {
            checks.put("care_cancel_returned", b.work() == null && b.seatedCount() == 0 && b.firstEmptyTray() == -1);
            atBench(mc, (p,station) -> {
                BenchOperations.selectDesign(p,station,id("designs/bezel_ring"));
                BenchOperations.selectFinish(p,station,id("polished"));
                BenchOperations.seat(p,station,0,0,0,0,0);
            });
        }
        return t >= 68;
    }

    private static String tool() {
        return String.valueOf(behaviourField(bench(), "tool"));
    }

    private static void setting(String name, String wanted) {
        add("setting_" + name, 115, (mc,t) -> {
            var b = clientBench(mc);
            if (t == 0 && !name.equals("bezel")) atBench(mc, (p,station) -> {
                if (name.equals("retighten")) {
                    var loose = new JewelryData(id("ring"), MetalRef.of(GOLD), List.of(stone(1)), id("designs/solitaire_ring"),
                            id("polished"), .8F,.55F,.7F,.5F,0, Set.of(SettingDefect.LOOSE), "Goldsmith",false,null);
                    station.setClamp(JewelryFactory.stack(loose));
                }
                BenchOperations.begin(p,station,name,null);
            });
            if (t >= 8 && t < 27 && t % 5 == 0 && !wanted.equals(tool())) press(mc, WorkstationKeys.TOOL);
            if (t == 28) {
                hold(mc, WorkstationKeys.APPLY, true);
                hold(mc, WorkstationKeys.LOWER, true);
                if (wanted.equals("PUSHER")) hold(mc, WorkstationKeys.LEFT, true);
            }
            if (t == 47) {
                checks.put("care_tool_" + name, wanted.equals(tool()) && b.work() != null && b.work().setting() != null);
                shot(mc,"care_" + name);
            }
            if (t == 49) releaseKeys(mc);
            if (t == 58) atBench(mc, WorkshopCareChecks::finishSetting);
            if (t == 68) {
                if (name.equals("bezel")) {
                    checks.put("care_bezel_closed", b.committed() && b.work().setting().allSecured());
                    atBench(mc, BenchOperations::pack);
                } else press(mc, WorkstationKeys.CONFIRM);
            }
            if (t == 78 && name.equals("bezel")) {
                checks.put("care_packed", b.work() == null && b.clamp().isEmpty() && b.seatedCount() == 0);
                shot(mc, "care_packed");
                atBench(mc, (p,station) -> {
                    for (var stack : p.getInventory().items) if (stack.is(ModItems.UNFINISHED_JEWELRY.get())) {
                        BenchOperations.place(p,station,stack,BenchOperations.CLAMP,0,false);
                        return;
                    }
                });
            }
            if (t == 93) {
                if (name.equals("bezel")) {
                    checks.put("care_unpacked", b.committed() && b.seatedCount() == 1 && b.work().setting().allSecured());
                    shot(mc,"care_unpacked");
                    press(mc, WorkstationKeys.CONFIRM);
                } else if (name.equals("remove")) {
                    checks.put("care_removed", b.work() == null && b.clamp().is(ModItems.RING_BLANK.get()) && b.firstEmptyTray() == -1);
                    shot(mc, "care_removed");
                } else checks.put("care_retightened", b.work() == null && JewelryData.get(b.clamp())
                        .map(piece -> !piece.defects().contains(SettingDefect.LOOSE)).orElse(false));
            }
            return t >= 105;
        });
    }

    private static void finishSetting(ServerPlayer p, JewelersBenchBlockEntity b) {
        var bot = new SettingBot(SettingBot.Style.CAREFUL);
        var work = b.work();
        for (int i = 0; i < 6000 && !SettingBot.even(work.setting()); i++)
            BenchOperations.input(p,b,work.id(),List.of(bot.next(work.setting())));
        BenchOperations.input(p,b,work.id(),List.of(WorkSample.NEUTRAL));
    }

    private static void surface(String name, String wanted, String finish, int phase) {
        add("surface_" + name, 85, (mc,t) -> {
            var b = clientBench(mc);
            if (t == 0 && !name.equals("polish") && !name.equals("wipe")) atBench(mc, (p,station) ->
                    BenchOperations.begin(p,station,name.equals("repair") ? "repair" : "refinish",id(finish)));
            if (t >= 8 && t < 26 && t % 5 == 0 && !wanted.equals(tool())) press(mc,WorkstationKeys.TOOL);
            if (t == 27) hold(mc,WorkstationKeys.APPLY,true);
            if (t == 45) {
                checks.put("care_" + name, wanted.equals(tool()) && b.work() != null && b.work().surface() != null
                        && b.work().surface().phase() == phase && b.work().surface().started());
                shot(mc, "care_" + name);
            }
            if (t == 47) releaseKeys(mc);
            if (t == 54) atBench(mc, (p,station) -> {
                var bot = new SurfaceBot();
                for (int i = 0; i < 4000; i++) {
                    var order = station.work();
                    if (order == null || order.surface() == null || order.surface().phase() != phase) break;
                    BenchOperations.input(p,station,order.id(),List.of(bot.next(order.surface())));
                }
            });
            if (t == 69) {
                if (name.equals("patina")) checks.put("care_second_phase", b.work() != null && b.work().surface().phase() == 1);
                else checks.put("care_complete_" + name, b.work() == null && JewelryData.get(b.clamp()).map(piece ->
                        id(finish).equals(piece.finish()) && (!name.equals("repair") || piece.integrity() > .5F)).orElse(false));
                if (name.equals("wipe")) checks.put("care_consumed_once",
                        b.supply(0).getCount() == 1 && b.supply(1).getCount() == 1 && b.supply(2).getCount() == 1);
            }
            return t >= 75;
        });
    }

    private WorkshopCareChecks() {}
}
