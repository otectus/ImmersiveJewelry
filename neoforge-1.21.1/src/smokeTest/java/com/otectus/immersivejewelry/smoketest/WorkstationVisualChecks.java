package com.otectus.immersivejewelry.smoketest;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.api.jewelry.JewelryData;
import com.otectus.immersivejewelry.block.StationBlock;
import com.otectus.immersivejewelry.blockentity.JewelersBenchBlockEntity;
import com.otectus.immersivejewelry.blockentity.LapidaryWheelBlockEntity;
import com.otectus.immersivejewelry.client.JewelryColors;
import com.otectus.immersivejewelry.client.presentation.geo.JewelryRigs;
import com.otectus.immersivejewelry.data.DefinitionKind;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.item.CutGemItem;
import com.otectus.immersivejewelry.item.RoughGemItem;
import com.otectus.immersivejewelry.jewelry.JewelryFactory;
import com.otectus.immersivejewelry.registry.ModBlocks;
import com.otectus.immersivejewelry.registry.ModItems;
import com.otectus.immersivejewelry.workstation.BenchOperations;
import com.otectus.immersivejewelry.workstation.WheelOperations;
import com.otectus.immersivejewelry.api.gem.GemData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import com.google.gson.JsonParser;
import com.google.gson.GsonBuilder;

/** Test-only orientation/state/camera matrix (empty, loaded, worked: a planned cut on the wheel, a design with a seated
 * stone on the bench) and resource-pack reload check of the station models. Screenshots are evidence for review, not an
 * automated claim that every pixel is free of flicker. Enabled with IJ_STATION_VISUALS=1. */
final class WorkstationVisualChecks {
    private static final BlockPos BASE = new BlockPos(0, -60, 0);
    private static int tick;
    private static boolean rendered;

    static void frameRendered() {
        rendered = true;
    }
    private static CompletableFuture<Void> reload;
    private static List<String> previousPacks;
    private static Object previousWheel;
    private static net.neoforged.neoforge.client.ChunkRenderTypeSet previousLayers;

    private static final ResourceLocation PROBE = ImmersiveJewelry.id("visual_probe");
    private static int appleColor;

    private static int autoColor() {
        var example = new com.google.gson.JsonObject();
        example.addProperty("auto", true);
        var source = new com.google.gson.JsonObject();
        source.addProperty("item", "minecraft:apple");
        example.add("ingredient", source);
        var defs = JewelryDefinitions.build(Map.of(DefinitionKind.GEMS,Map.of(PROBE,example)), ignored -> {});
        if (defs.gem(PROBE) == null || !defs.gem(PROBE).auto()) throw new IllegalStateException("Missing automatic gem fixture");
        return JewelryColors.gemColor(defs,PROBE);
    }

    private static void disableRigForCapture() throws IOException {
        // Exercise the actual fallback and subsequent reload, without deleting or modifying game assets.
        try {
            var failed = JewelryRigs.WHEEL.getClass().getDeclaredField("failed");
            failed.setAccessible(true);
            for (var rig : List.of(JewelryRigs.WHEEL, JewelryRigs.BENCH, JewelryRigs.TOOLS)) failed.setBoolean(rig,true);
        } catch (ReflectiveOperationException e) {
            throw new IOException(e);
        }
    }

    static void checkTints(Map<String, Object> checks) {
        var defs = JewelryDefinitions.client();
        ItemStack ruby = piece("ruby"), sapphire = piece("sapphire");
        ItemStack mixed = piece("emerald");
        var main = JewelryData.get(mixed).orElseThrow();
        main.withGems(List.of(main.principal(), JewelryData.get(ruby).orElseThrow().principal(),
                JewelryData.get(sapphire).orElseThrow().principal())).apply(mixed);
        checks.put("three_gem_tints", JewelryColors.jewelry(mixed,10) == JewelryColors.jewelry(ruby,3)
                && JewelryColors.jewelry(mixed,11) == JewelryColors.jewelry(sapphire,3)
                && JewelryColors.jewelry(ruby,10) == JewelryColors.jewelry(ruby,0));
        int[] expected = new int[12];
        for (int i = 0; i < expected.length; i++) expected[i] = JewelryColors.jewelry(ruby, i);
        boolean matches = true;
        try (var outer = JewelryColors.cacheForRender(ruby)) {
            for (int i = 0; i < expected.length; i++) matches &= expected[i] == JewelryColors.jewelry(ruby, i);
            try (var inner = JewelryColors.cacheForRender(sapphire)) {
                matches &= JewelryColors.jewelry(sapphire, 3) != expected[3];
            }
            matches &= JewelryColors.jewelry(ruby, 3) == expected[3];
        }
        checks.put("tint_scope_matches_and_nests", matches);
        JewelryData.get(sapphire).orElseThrow().apply(ruby); // same stack, changed NBT
        try (var changed = JewelryColors.cacheForRender(ruby)) {
            checks.put("tint_scope_sees_in_place_nbt_change", JewelryColors.jewelry(ruby, 3) != expected[3]);
        }
        String name = piece("ruby").getHoverName().getString();
        checks.put("localized_generated_name", name);
        if (Minecraft.getInstance().options.languageCode.equals("ru_ru")) checks.put("russian_name_grammar", name.equals("Кольцо с рубином"));
    }

    static boolean tick(Minecraft mc, Map<String, Object> checks) throws IOException {
        // Catch-up ticks must never capture the same framebuffer for two different camera positions.
        if (!rendered || mc.getOverlay() != null) return false;
        rendered = false;
        mc.setScreen(null);
        mc.mouseHandler.releaseMouse();
        net.minecraft.client.KeyMapping.releaseAll();
        mc.options.hideGui = true;
        int scene = tick / 100, frame = tick % 100;
        if (scene < 12) {
            if (frame == 0) stage(mc, scene);
            // One second stationary, one approaching, two circling, after a one-second settling period.
            double angle = frame < 60 ? 0 : (frame - 60) / 40D * Math.PI * 2;
            double radius = frame < 40 ? 5 : frame < 60 ? 5 - (frame - 40) / 20D * 2 : 4;
            mc.player.setPos(.5 + Math.sin(angle) * radius, BASE.getY() + 1, .5 + Math.cos(angle) * radius);
            mc.player.xo = mc.player.getX(); mc.player.yo = mc.player.getY(); mc.player.zo = mc.player.getZ();
            mc.player.setYRot(180 - (float) Math.toDegrees(angle)); mc.player.yRotO = mc.player.getYRot();
            mc.player.setXRot(24); mc.player.xRotO = 24;
            if (frame >= 20 && frame % 5 == 0) {
                String name = String.format(java.util.Locale.ROOT, "station_matrix_%02d_%02d", scene, frame);
                shot(mc, name);
            }
            if (frame == 99) {
                boolean occupied = scene % 3 != 0, working = scene % 3 == 2;
                var wheel = (LapidaryWheelBlockEntity) mc.level.getBlockEntity(BASE.offset(-1, 0, 0));
                var bench = (JewelersBenchBlockEntity) mc.level.getBlockEntity(BASE.offset(1, 0, 0));
                checks.put("station_matrix_" + scene + "_synced", wheel != null && bench != null
                        && wheel.hasStone() == occupied && !bench.clamp().isEmpty() == occupied
                        && wheel.isWorking() == working && bench.isWorking() == working
                        && wheel.work().isPresent() == working && (bench.work() != null) == working
                        && wheel.getBlockState().getValue(StationBlock.FACING) == Direction.from2DDataValue(scene / 3));
            }
            tick++;
            return false;
        }
        if (tick >= 1200 && tick < 1220) {
            if (tick == 1200) disableRigForCapture();
            if (tick == 1218) {
                checks.put("rig_fallback", !JewelryRigs.WHEEL.working() && !JewelryRigs.BENCH.working() && !JewelryRigs.TOOLS.working());
                shot(mc, "station_fallback");
            }
            tick++;
            return false;
        }
        if (tick == 1220) {
            appleColor = autoColor();
            prepareRenderPack(mc);
            previousWheel = wheelModel(mc);
            previousLayers = wheelModel(mc).getRenderTypes(ModBlocks.LAPIDARY_WHEEL.get().defaultBlockState(), RandomSource.create(42), ModelData.EMPTY);
            previousPacks = List.copyOf(mc.getResourcePackRepository().getSelectedIds());
            mc.getResourcePackRepository().reload();
            List<String> selected = new ArrayList<>(previousPacks);
            if (mc.getResourcePackRepository().getAvailableIds().contains("file/ij-render-check")) selected.add("file/ij-render-check");
            checks.put("render_pack_present", selected.size() > previousPacks.size());
            mc.getResourcePackRepository().setSelected(selected);
            reload = mc.reloadResourcePacks();
            tick++;
        } else if (tick == 1221 && reload.isDone() && mc.getOverlay() == null) {
            checks.put("automatic_sprite_override", autoColor() == 0x267CBA && appleColor != 0x267CBA);
            checks.put("rig_reload", JewelryRigs.WHEEL.working() && JewelryRigs.BENCH.working() && JewelryRigs.TOOLS.working());
            var wheelModel = wheelModel(mc);
            checks.put("resource_reload_replaces_wheel_model", wheelModel != previousWheel && !reload.isCompletedExceptionally());
            checks.put("resource_pack_wheel_layer", wheelModel.getRenderTypes(ModBlocks.LAPIDARY_WHEEL.get().defaultBlockState(),
                    RandomSource.create(42), ModelData.EMPTY).contains(RenderType.cutoutMipped()));
            tick++;
        } else if (tick >= 1222 && tick < 1240) {
            if (tick == 1232) shot(mc, "station_resource_pack_cutout");
            tick++;
        } else if (tick == 1240) {
            mc.getResourcePackRepository().setSelected(previousPacks);
            reload = mc.reloadResourcePacks();
            tick++;
        } else if (tick == 1241 && reload.isDone() && mc.getOverlay() == null) {
            checks.put("resource_pack_restored", !reload.isCompletedExceptionally() && wheelModel(mc)
                    .getRenderTypes(ModBlocks.LAPIDARY_WHEEL.get().defaultBlockState(), RandomSource.create(42), ModelData.EMPTY).asList().equals(previousLayers.asList()));
            checks.put("automatic_sprite_restored", autoColor() == appleColor);
            checkTints(checks);
            shot(mc, "station_resource_pack_restored");
            tick++;
        } else if (tick == 1242) {
            mc.getSingleplayerServer().execute(() -> {
                var level = mc.getSingleplayerServer().overworld();
                level.setDayTime(18000);
                level.setBlockAndUpdate(BASE.offset(0, 0, 2), Blocks.LANTERN.defaultBlockState());
            });
            tick++;
        } else if (tick > 1242 && tick < 1280) tick++;
        else if (tick == 1280) {
            checks.put("station_block_lighting", mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, BASE) > 0);
            shot(mc, "station_night_lighting");
            tick++;
            return System.getenv("IJ_NEIGHBORS") == null;
        }
        else if (tick > 1280 && !returned) lifecycle(mc, checks);
        else if (tick > 1280) return neighbors(mc, checks);
        return false;
    }

    private static boolean returned;
    private static int lifecycleTick;
    private static Object oldWheel, oldBench;

    /** Discard both client chunks, receive fresh update tags, then reload the real integrated save. */
    private static void lifecycle(Minecraft mc, Map<String, Object> checks) {
        var wp = BASE.offset(-1,0,0);
        var bp = BASE.offset(1,0,0);
        int time = lifecycleTick++;
        if (time == 0) {
            oldWheel = mc.level.getBlockEntity(wp);
            oldBench = mc.level.getBlockEntity(bp);
            travel(mc, 768);
        } else if (time < 600) {
            if ((time > 40 && unloaded(mc,wp) && unloaded(mc,bp)) || time == 599) {
                checks.put("station_chunk_unloaded", unloaded(mc,wp) && unloaded(mc,bp));
                travel(mc, 0);
                lifecycleTick = 600;
            }
        } else if (time < 1200) {
            if ((time > 650 && restored(mc, wp, bp)) || time == 1199) {
                checks.put("station_retracked", restored(mc, wp, bp));
                shot(mc, "station_retracked");
                oldWheel = mc.level.getBlockEntity(wp);
                oldBench = mc.level.getBlockEntity(bp);
                lifecycleTick = 1200;
            }
        } else if (time == 1210) {
            ClientSmokeTest.reopening = true;
            mc.level.disconnect();
            mc.disconnect(new net.minecraft.client.gui.screens.TitleScreen());
        } else if (time > 1280 && (restored(mc, wp, bp) || time >= 1810)) {
            ClientSmokeTest.reopening = false;
            checks.put("station_reconnected", restored(mc, wp, bp));
            shot(mc, "station_reconnected");
            oldWheel = oldBench = null;
            returned = true;
        }
    }

    // ClientLevel.hasChunk returns true unconditionally in both versions.
    private static boolean unloaded(Minecraft mc, BlockPos pos) {
        return mc.level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null;
    }

    private static boolean restored(Minecraft mc, BlockPos wp, BlockPos bp) {
        return mc.level.getBlockEntity(wp) instanceof LapidaryWheelBlockEntity wheel && wheel != oldWheel
                && mc.level.getBlockEntity(bp) instanceof JewelersBenchBlockEntity bench && bench != oldBench
                && wheel.hasStone() && wheel.work().isPresent() && !bench.clamp().isEmpty() && bench.work() != null;
    }

    private static void travel(Minecraft mc, int distance) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> server.getPlayerList().getPlayers().get(0).teleportTo(
                server.overworld(), .5 + distance, BASE.getY()+1, 5.5 + distance, 180, 24));
    }

    private static int variant, frame;
    private static int delay;
    private static final String[] LIGHTING = {"noon","shade","torch","night"};
    private static final int[] DISTANCE = {1,4,8,16};

    /** One station pair on the centerline, with familiar vanilla work blocks flanking them. */
    private static boolean neighbors(Minecraft mc, Map<String, Object> checks) {
        int facing = variant % 4, lighting = variant / 4 % 4, options = variant / 16;
        boolean smooth = (options & 1) == 0;
        int mip = options < 2 ? 4 : 0;
        if (delay > 0) { delay--; return false; }
        if (frame == 0) {
            if (mc.options.mipmapLevels().get() != mip) {
                mc.options.mipmapLevels().set(mip);
                mc.updateMaxMipLevel(mip);
                reload = mc.reloadResourcePacks();
                return false;
            }
            if (reload != null && (!reload.isDone() || mc.getOverlay() != null)) return false;
            mc.options.ambientOcclusion().set(smooth);
            if (variant % 16 == 0) delay = 30;  // Wait for chunk meshes after changing ambient occlusion or mipmaps.
            mc.getSingleplayerServer().execute(() -> {
                var level = mc.getSingleplayerServer().overworld();
                level.setDayTime(lighting < 2 ? 6000 : 18000);
                Direction direction = Direction.from2DDataValue(facing);
                var row = List.of(Blocks.SMITHING_TABLE, Blocks.GRINDSTONE, Blocks.ANVIL, ModBlocks.LAPIDARY_WHEEL.get(),
                        ModBlocks.JEWELERS_BENCH.get(), Blocks.STONECUTTER, Blocks.CARTOGRAPHY_TABLE);
                for (int i = 0; i < row.size(); i++) {
                    var state = row.get(i).defaultBlockState();
                    if (state.getBlock() instanceof StationBlock) state = state.setValue(StationBlock.FACING, direction);
                    level.setBlockAndUpdate(BASE.offset(i-4,0,0), state);
                }
                level.setBlockAndUpdate(BASE.offset(0, 0, 2), Blocks.AIR.defaultBlockState());
                for (int x = -6; x <= 5; x++) for (int z = -3; z <= 3; z++)
                    level.setBlockAndUpdate(BASE.offset(x,4,z), (lighting == 1 ? Blocks.STONE : Blocks.AIR).defaultBlockState());
                for (int x : new int[]{-2,1})
                    level.setBlockAndUpdate(BASE.offset(x,0,1), (lighting == 2 ? Blocks.TORCH : Blocks.AIR).defaultBlockState());
                level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(BASE).inflate(30))
                        .forEach(net.minecraft.world.entity.Entity::discard);
            });
        }
        int distance = DISTANCE[Math.max(0,frame-8)/5];
        mc.player.setPos(0, BASE.getY() + .4, .5 + distance);
        mc.player.xo = 0; mc.player.yo = mc.player.getY(); mc.player.zo = mc.player.getZ();
        mc.player.setYRot(180); mc.player.yRotO = 180;
        mc.player.setXRot((float)Math.toDegrees(Math.atan2(1.25, distance))); mc.player.xRotO = mc.player.getXRot();
        if (frame >= 12 && (frame-12)%5 == 0) {
            String label = "row_" + facing + "_" + LIGHTING[lighting] + "_ao" + smooth + "_mip" + mip + "_d" + distance;
            var state = mc.level.getBlockState(BASE);
            checks.put(label, state.is(ModBlocks.JEWELERS_BENCH.get()) && state.getValue(StationBlock.FACING) == Direction.from2DDataValue(facing)
                    && mc.options.ambientOcclusion().get() == smooth && mc.options.mipmapLevels().get() == mip && !reload.isCompletedExceptionally());
            shot(mc, label);
        }
        if (++frame == 28) {
            frame = 0;
            variant++;
        }
        return variant == 64;
    }

    private static void stage(Minecraft mc, int scene) {
        mc.getSingleplayerServer().execute(() -> {
            var server = mc.getSingleplayerServer();
            var level = server.overworld();
            level.setDayTime(6000);
            level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, server);
            var player = server.getPlayerList().getPlayers().get(0);
            player.setGameMode(GameType.SPECTATOR);
            for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
                for (int y = 0; y < 4; y++) level.setBlockAndUpdate(BASE.offset(x, y, z), Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(BASE.offset(x, -1, z), Blocks.STONE.defaultBlockState());
            }
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(BASE).inflate(30))
                    .forEach(net.minecraft.world.entity.Entity::discard);
            Direction facing = Direction.from2DDataValue(scene / 3);
            BlockPos wp = BASE.offset(-1, 0, 0), bp = BASE.offset(1, 0, 0);
            level.setBlockAndUpdate(wp, ModBlocks.LAPIDARY_WHEEL.get().defaultBlockState().setValue(StationBlock.FACING, facing));
            level.setBlockAndUpdate(bp, ModBlocks.JEWELERS_BENCH.get().defaultBlockState().setValue(StationBlock.FACING, facing));
            var wheel = (LapidaryWheelBlockEntity) level.getBlockEntity(wp);
            var bench = (JewelersBenchBlockEntity) level.getBlockEntity(bp);
            var defs = JewelryDefinitions.server();
            ItemStack jewelry = ClientSmokeTest.piece(defs, "ring", "ruby", "brilliant", ResourceLocation.fromNamespaceAndPath("minecraft", "gold"), "polished", .9F);
            ItemStack stone = CutGemItem.create(JewelryData.get(jewelry).orElseThrow().principal());
            if (scene % 3 != 0) {
                wheel.setStone(RoughGemItem.create(GemData.rough(ImmersiveJewelry.id("ruby"), 1F, .8F, .1F)));
                bench.setClamp(JewelryFactory.blank(ModItems.RING_BLANK.get(), JewelryFactory.metal(defs, ResourceLocation.fromNamespaceAndPath("minecraft", "gold")), .85F));
                bench.setTray(0, stone);
            }
            if (scene % 3 == 2) {
                // Worked: a planned cut, a chosen design with the stone resting in its socket, an operator at each.
                WheelOperations.planCut(player, wheel, ImmersiveJewelry.id("round"), false);
                BenchOperations.selectDesign(player, bench, ImmersiveJewelry.id("designs/solitaire_ring"));
                BenchOperations.seat(player, bench, 0, 0, 0F, 0F, 0F);
                wheel.setOperator(player.getUUID(), player.getGameProfile().getName());
                bench.setOperator(player.getUUID(), player.getGameProfile().getName());
            }
            player.teleportTo(level, .5, BASE.getY() + 1, 5.5, 180, 24);
        });
    }

    private static ItemStack piece(String gem) {
        return ClientSmokeTest.piece(JewelryDefinitions.client(), "ring", gem, "brilliant", ResourceLocation.fromNamespaceAndPath("minecraft", "gold"), "polished", .9F);
    }

    private static void prepareRenderPack(Minecraft mc) throws IOException {
        Path root = mc.gameDirectory.toPath().resolve("resourcepacks/ij-render-check");
        Path models = root.resolve("assets/immersive_jewelry/models/block");
        Files.createDirectories(models);
        Path apples = root.resolve("assets/minecraft/textures/item");
        Files.createDirectories(apples);
        var override = new java.awt.image.BufferedImage(16,16,java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int x = 1; x < 15; x++) for (int y = 1; y < 15; y++) override.setRGB(x,y,0xFF267CBA);
        javax.imageio.ImageIO.write(override, "png", apples.resolve("apple.png").toFile());
        Files.writeString(root.resolve("pack.mcmeta"), "{\"pack\":{\"pack_format\":34,\"description\":\"Test-only workstation rendering overrides\"}}");
        for (String name : List.of("lapidary_wheel", "jewelers_bench")) {
            try (var input = mc.getResourceManager().getResource(ImmersiveJewelry.id("models/block/" + name + ".json"))
                    .orElseThrow(() -> new IOException("Missing model " + name)).open()) {
                var model = JsonParser.parseString(new String(input.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                if (name.equals("lapidary_wheel")) {
                    model.addProperty("render_type", "minecraft:cutout_mipped");
                    model.getAsJsonObject("textures").addProperty("wheel_copper", "minecraft:block/oak_leaves");
                } else {
                    model.getAsJsonObject("textures").addProperty("bench_wood", "minecraft:block/quartz_block_side");
                    model.getAsJsonObject("textures").addProperty("bench_surface", "minecraft:block/quartz_block_side");
                }
                Files.writeString(models.resolve(name + ".json"), new GsonBuilder().setPrettyPrinting().create().toJson(model));
            }
        }
    }

    private static net.minecraft.client.resources.model.BakedModel wheelModel(Minecraft mc) {
        return mc.getModelManager().getBlockModelShaper().getBlockModel(ModBlocks.LAPIDARY_WHEEL.get().defaultBlockState());
    }

    private static void shot(Minecraft mc, String name) {
        String label = System.getenv("IJ_VISUAL_LABEL");
        if (label != null) name = label + "_" + name;
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), c -> {});
    }

    private WorkstationVisualChecks() {}
}
