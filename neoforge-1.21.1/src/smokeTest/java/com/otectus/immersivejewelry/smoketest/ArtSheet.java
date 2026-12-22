package com.otectus.immersivejewelry.smoketest;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.item.CutGemItem;
import com.otectus.immersivejewelry.item.RoughGemItem;
import com.otectus.immersivejewelry.jewelry.JewelryFactory;
import com.otectus.immersivejewelry.item.UnfinishedJewelryItem;
import com.otectus.immersivejewelry.registry.ModBlocks;
import com.otectus.immersivejewelry.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Test-only art review through Minecraft's real atlas, tint, override and perspective pipeline. */
final class ArtSheet extends Screen {
    private record Sample(String label, ItemStack stack) {}
    private static final ResourceLocation GOLD = ResourceLocation.fromNamespaceAndPath("minecraft", "gold");
    private static final ItemDisplayContext[] CONTEXTS = {ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
            ItemDisplayContext.FIRST_PERSON_LEFT_HAND, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, ItemDisplayContext.GROUND, ItemDisplayContext.FIXED};
    private static final String[] LABELS = {"First / right", "First / left", "Third person", "Dropped", "Frame"};

    ArtSheet() { super(Component.literal("Jewelry artwork")); }

    private static List<Sample> samples() {
        var defs = JewelryDefinitions.client();
        List<Sample> out = new ArrayList<>();
        for (String form : new String[]{"ring", "amulet", "bracelet", "circlet"}) {
            out.add(new Sample(form, ClientSmokeTest.piece(defs, form, "ruby", "brilliant", GOLD, "polished", .9F)));
        }
        out.add(new Sample("Rough sapphire", RoughGemItem.create(GemData.rough(ImmersiveJewelry.id("sapphire"), 1, .8F, .1F))));
        out.add(new Sample("Silver / emerald", ClientSmokeTest.piece(defs, "ring", "emerald", "emerald",
                ResourceLocation.fromNamespaceAndPath("forge", "silver"), "antique", .8F)));
        for (String cut : new String[]{"round", "brilliant", "emerald", "cabochon"}) {
            out.add(new Sample(cut + " cut", CutGemItem.create(JewelryFactory.sampleCut(defs.gem(ImmersiveJewelry.id("sapphire")),
                    defs.cut(ImmersiveJewelry.id(cut)), .9F))));
        }
        out.add(new Sample("Ring blank", JewelryFactory.blank(ModItems.RING_BLANK.get(), JewelryFactory.metal(defs, GOLD), .8F)));
        out.add(new Sample("Amulet frame", JewelryFactory.blank(ModItems.AMULET_FRAME.get(), JewelryFactory.metal(defs, GOLD), .8F)));
        out.add(new Sample("Bracelet blank", JewelryFactory.blank(ModItems.BRACELET_BLANK.get(), JewelryFactory.metal(defs, GOLD), .8F)));
        out.add(new Sample("Circlet frame", JewelryFactory.blank(ModItems.CIRCLET_FRAME.get(), JewelryFactory.metal(defs, GOLD), .8F)));
        out.add(new Sample("Unfinished ring", UnfinishedJewelryItem.create(JewelryFactory.blank(ModItems.RING_BLANK.get(),
                JewelryFactory.metal(defs, GOLD), .8F), List.of(), new net.minecraft.nbt.CompoundTag())));
        out.add(new Sample("Unfinished amulet", UnfinishedJewelryItem.create(JewelryFactory.blank(ModItems.AMULET_FRAME.get(),
                JewelryFactory.metal(defs, GOLD), .8F), List.of(), new net.minecraft.nbt.CompoundTag())));
        for (var entry : List.of(ModItems.JEWELERS_PLIERS, ModItems.FINE_PLIERS, ModItems.EMERY_LAP, ModItems.DIAMOND_LAP,
                ModItems.POLISHING_COMPOUND, ModItems.GEM_DUST, ModItems.DESIGN_SKETCH, ModItems.JEWELERS_HANDBOOK,
                ModItems.LAPIDARY_WHEEL, ModItems.JEWELERS_BENCH)) {
            ItemStack stack = new ItemStack(entry.get());
            out.add(new Sample(stack.getHoverName().getString(), stack));
        }
        var mixed = ClientSmokeTest.piece(defs, "ring", "emerald", "emerald", GOLD, "antique", .9F);
        var jewelry = com.otectus.immersivejewelry.api.jewelry.JewelryData.get(mixed).orElseThrow();
        var ruby = JewelryFactory.sampleCut(defs.gem(ImmersiveJewelry.id("ruby")), defs.cut(ImmersiveJewelry.id("round")), .8F);
        var blue = JewelryFactory.sampleCut(defs.gem(ImmersiveJewelry.id("sapphire")), defs.cut(ImmersiveJewelry.id("brilliant")), .8F);
        jewelry.withGems(List.of(jewelry.principal(),ruby,blue)).apply(mixed);
        out.add(new Sample("Tricolor", mixed));
        ItemStack foil = mixed.copy();
        foil.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        out.add(new Sample("Foil", foil));
        out.add(new Sample("Fracture", CutGemItem.create(ruby.withDamage(com.otectus.immersivejewelry.api.gem.GemDamage.FRACTURED))));
        var metal = new com.otectus.immersivejewelry.api.jewelry.MetalRef(ImmersiveJewelry.id("external_family"), null, 0x598AC4);
        out.add(new Sample("Family tint", JewelryFactory.blank(ModItems.RING_BLANK.get(), metal, .8F)));
        out.add(new Sample("Unfinished", UnfinishedJewelryItem.create(mixed, List.of(), new net.minecraft.nbt.CompoundTag())));
        out.add(new Sample("Unknown", RoughGemItem.create(GemData.rough(ImmersiveJewelry.id("missing_gem"), 1F, .8F, .1F))));
        out.add(new Sample("Empty", new ItemStack(ModItems.RING.get())));
        return out;
    }

    static boolean checkModels(Minecraft mc) {
        List<ItemStack> stacks = new ArrayList<>(samples().stream().map(Sample::stack).toList());
        for (String form : new String[]{"ring", "amulet", "bracelet", "circlet"}) {
            for (String cut : new String[]{"round", "brilliant", "emerald", "cabochon"}) {
                stacks.add(ClientSmokeTest.piece(JewelryDefinitions.client(), form, "ruby", cut, GOLD, "polished", .9F));
            }
        }
        for (ItemStack stack : stacks) {
            var model = mc.getItemRenderer().getModel(stack, mc.level, mc.player, 0);
            if (model == mc.getModelManager().getMissingModel()) return false;
            for (ItemDisplayContext context : ItemDisplayContext.values()) {
                var resolved = model.applyTransform(context, new PoseStack(), context.name().endsWith("LEFT_HAND"));
                if (resolved.getParticleIcon().contents().name().getPath().equals("missingno")) return false;
                var quads = new ArrayList<>(resolved.getQuads(null, null, RandomSource.create(0)));
                for (Direction side : Direction.values()) quads.addAll(resolved.getQuads(null, side, RandomSource.create(0)));
                if (stack.getItem() instanceof com.otectus.immersivejewelry.item.JewelryItem
                        && com.otectus.immersivejewelry.api.jewelry.JewelryData.get(stack).isPresent()) {
                    boolean[] layers = new boolean[12];
                    for (var quad : quads) if (quad.isTinted() && quad.getTintIndex() < 12) layers[quad.getTintIndex()] = true;
                    for (boolean present : layers) if (!present) return false;
                }
                if (quads.isEmpty() || quads.stream().anyMatch(q -> q.getSprite().contents().name().getPath().equals("missingno"))) return false;
            }
        }
        for (var item : List.of(ModItems.JEWELERS_PLIERS.get(), ModItems.FINE_PLIERS.get())) {
            var model = mc.getItemRenderer().getModel(new ItemStack(item), mc.level, mc.player, 0);
            if (model.applyTransform(ItemDisplayContext.GUI, new PoseStack(), false)
                    == model.applyTransform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, new PoseStack(), false)) return false;
        }
        var shaper = mc.getModelManager().getBlockModelShaper();
        return shaper.getBlockModel(ModBlocks.LAPIDARY_WHEEL.get().defaultBlockState()) != mc.getModelManager().getMissingModel()
                && shaper.getBlockModel(ModBlocks.JEWELERS_BENCH.get().defaultBlockState()) != mc.getModelManager().getMissingModel();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xFF242428);
        float scale = Math.min(width / 720F, height / 472F);
        g.pose().pushPose();
        g.pose().translate((width - 720 * scale) / 2, (height - 472 * scale) / 2, 0);
        g.pose().scale(scale, scale, scale);
        g.drawCenteredString(font, "IMMERSIVE JEWELRY / WORKSHOP ARTWORK", 360, 8, 0xECD7AC);
        List<Sample> samples = samples();
        for (int i = 0; i < samples.size(); i++) {
            Sample sample = samples.get(i);
            int x = 4 + i % 6 * 119, y = 26 + i / 6 * 57;
            g.fill(x, y, x + 115, y + 53, 0xFF343236);
            g.pose().pushPose();
            g.pose().translate(x + 41, y + 3, 0);
            g.pose().scale(2, 2, 2);
            g.renderItem(sample.stack(), 0, 0);
            g.pose().popPose();
            g.drawCenteredString(font, sample.label(), x + 57, y + 40, 0xDBCEC0);
        }
        g.drawCenteredString(font, "SOLID PLIERS / DISPLAY CONTEXTS", 360, 374, 0xECD7AC);
        for (int tool = 0; tool < 2; tool++) {
            ItemStack stack = new ItemStack(tool == 0 ? ModItems.JEWELERS_PLIERS.get() : ModItems.FINE_PLIERS.get());
            for (int i = 0; i < CONTEXTS.length; i++) {
                int x = 36 + (tool * CONTEXTS.length + i) * 72;
                g.pose().pushPose();
                g.pose().translate(x, 416, 180);
                g.pose().scale(56, -56, 56);
                if (i < 3) g.pose().mulPose(Axis.XP.rotationDegrees(-58));
                minecraft.getItemRenderer().renderStatic(stack, CONTEXTS[i], LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, g.pose(), g.bufferSource(), minecraft.level, 0);
                g.flush();
                g.pose().popPose();
                g.drawCenteredString(font, LABELS[i], x, 455, 0xDBCEC0);
            }
        }
        g.pose().popPose();
    }
}
