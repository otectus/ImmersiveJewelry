package com.otectus.immersivejewelry.client;

import com.otectus.immersivejewelry.api.gem.GemDamage;
import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.api.jewelry.BlankData;
import com.otectus.immersivejewelry.api.jewelry.JewelryData;
import com.otectus.immersivejewelry.api.jewelry.MetalRef;
import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import com.otectus.immersivejewelry.client.screen.JewelryGui;
import com.otectus.immersivejewelry.config.ClientConfig;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.data.finish.FinishDefinition;
import com.otectus.immersivejewelry.data.gem.GemDefinition;
import com.otectus.immersivejewelry.registry.ModItems;
import com.otectus.immersivejewelry.item.JewelryItem;
import com.otectus.immersivejewelry.item.JewelryBlankItem;
import com.otectus.immersivejewelry.item.RoughGemItem;
import com.otectus.immersivejewelry.item.CutGemItem;
import com.otectus.immersivejewelry.util.Inventories;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import org.jetbrains.annotations.Nullable;

import com.otectus.immersivejewelry.item.UnfinishedJewelryItem;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Resolves the exported item mask indices, preserving the original first channels for resource packs. */
public final class JewelryColors {
    private static final int FALLBACK_METAL = MaterialRamp.FALLBACK;
    /** Resource-pack sprite samples only. Keep the client cache bounded and never retain stacks or worlds. */
    private static final Map<ResourceLocation, Integer> SAMPLED = new LinkedHashMap<>(32, 0.75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<ResourceLocation, Integer> eldest) { return size() > 256; }
    };
    private static RenderColors rendering;

    /** One item draw can ask for the same tint hundreds of times. Decode its NBT once for that draw only.
     * No stack, definition, config or resource data survives between draws; nested renderers restore their caller. */
    public static RenderColors cacheForRender(ItemStack stack) {
        RenderColors colors = new RenderColors(stack, rendering);
        rendering = colors;
        return colors;
    }

    public static final class RenderColors implements AutoCloseable {
        private final ItemStack stack;
        private final RenderColors previous;
        private final int[] colors;

        private RenderColors(ItemStack stack, RenderColors previous) {
            this.stack = stack;
            this.previous = previous;
            colors = resolve(stack);
        }

        @Override
        public void close() { rendering = previous; }
    }

    public static void register(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> JewelryPalette.ALPHA_MASK | jewelry(stack, layer), ModItems.RING.get(), ModItems.AMULET.get(), ModItems.BRACELET.get(), ModItems.CIRCLET.get());
        event.register((stack, layer) -> JewelryPalette.ALPHA_MASK | blank(stack, layer), ModItems.RING_BLANK.get(), ModItems.AMULET_FRAME.get(),
                ModItems.BRACELET_BLANK.get(), ModItems.CIRCLET_FRAME.get());
        event.register((stack, layer) -> JewelryPalette.ALPHA_MASK | stone(stack, layer), ModItems.ROUGH_GEM.get(), ModItems.CUT_GEM.get());
        event.register((stack, layer) -> JewelryPalette.ALPHA_MASK | tint(stack, layer), ModItems.UNFINISHED_JEWELRY.get());
    }

    private static int[] resolve(ItemStack stack) {
        JewelryDefinitions defs = JewelryDefinitions.client();
        if (stack.getItem() instanceof RoughGemItem || stack.getItem() instanceof CutGemItem) {
            GemData data = RoughGemItem.data(stack).orElse(null);
            int[] g = mineral(defs, data, data != null && data.isCut() ? data.cutQuality() : 0.25F);
            return new int[]{g[2],g[4],g[0],g[1],g[3]};
        }
        boolean carrier = stack.getItem() instanceof UnfinishedJewelryItem;
        ItemStack frame = carrier ? UnfinishedJewelryItem.contents(stack).map(UnfinishedJewelryItem.Contents::frame)
                .orElse(ItemStack.EMPTY) : stack;
        JewelryData data = frame.getItem() instanceof JewelryItem ? JewelryData.get(frame).orElse(null) : null;
        MetalRef ref = data != null ? data.metal() : BlankData.get(frame).map(BlankData::metal).orElse(null);
        int[] m = metal(ref == null ? FALLBACK_METAL : metalColor(defs, ref),
                carrier || data == null ? null : defs.finish(data.finish()));
        if (carrier) return new int[]{m[2],m[4],JewelryPalette.RGB_MASK,m[0],m[1],m[3]};
        if (frame.getItem() instanceof JewelryBlankItem) return new int[]{m[2],m[4],m[0],m[1],m[3]};
        if (data == null || data.principal() == null || !data.principal().isCut())
            return new int[]{m[2],m[1],m[4],m[0],m[3]};
        int[] g = mineral(defs, data.principal(), data.cutQuality());
        return new int[]{m[2],m[1],m[4],g[2],g[4],m[0],m[3],g[0],g[1],g[3],
                data.gems().size() > 1 ? gemBody(defs, data.gems().get(1)) : m[2],
                data.gems().size() > 2 ? gemBody(defs, data.gems().get(2)) : m[2]};
    }

    private static int tint(ItemStack stack, int layer) {
        if (layer < 0 || layer >= 12) return JewelryPalette.RGB_MASK;
        int[] colors = rendering != null && rendering.stack == stack ? rendering.colors : resolve(stack);
        return layer < colors.length ? colors[layer] : JewelryPalette.RGB_MASK;
    }

    public static int jewelry(ItemStack stack, int layer) { return tint(stack, layer); }
    public static int blank(ItemStack stack, int layer) { return tint(stack, layer); }
    public static int stone(ItemStack stack, int layer) { return tint(stack, layer); }

    public static int[] wornColors(ItemStack stack) {
        int[] layers = resolve(stack);
        if (layers.length < 12) return new int[]{layers[3],layers[1],layers[0],layers[4],layers[2],
                layers[0],layers[0],layers[0],layers[0],layers[0]};
        return new int[]{layers[5],layers[1],layers[0],layers[6],layers[2],layers[7],layers[8],layers[3],layers[9],layers[4]};
    }

    public static int metalColor(JewelryDefinitions defs, MetalRef ref) {
        var def = defs.metalDefinition(ref.id());
        if (def != null) return def.color();
        return ref.color() >= 0 ? ref.color() : FALLBACK_METAL;
    }

    public static int[] metal(int seed, @Nullable FinishDefinition finish) {
        int[] m = MaterialRamp.of(seed);
        if (finish != null) {
            m[1] = finish.recessColor() >= 0 ? JewelryGui.mix(m[2], finish.recessColor(), 0.7F)
                    : JewelryGui.mix(m[1], m[0], finish.shade());
            m[4] = finish.highlightColor() >= 0 ? finish.highlightColor() : JewelryGui.mix(m[3], m[4], finish.highlightMix());
        }
        return m;
    }

    public static int[] mineral(JewelryDefinitions defs, @Nullable GemData data, float quality) {
        if (data == null) return MaterialRamp.of(MaterialRamp.NEUTRAL);
        GemDefinition gem = defs.gem(data.gem());
        int[] g = MaterialRamp.of(gemColor(defs, data.gem()));
        if (data.damage() == GemDamage.CHIPPED || data.damage() == GemDamage.FRACTURED) {
            for (int i = 0; i < g.length; i++) g[i] = JewelryGui.mix(g[i], JewelryPalette.DAMAGED_GEM_MIX_RGB, 0.25F);
        }
        int bright = gem == null ? g[4] : gem.sparkleColor();
        float intensity = (float) ClientConfig.get(ClientConfig.GEM_SPARKLE_INTENSITY) * (0.25F + 0.75F * quality) * data.damage().potency();
        g[4] = JewelryGui.mix(g[2], JewelryGui.mix(bright, JewelryPalette.RGB_MASK, 0.35F * quality), intensity);
        return g;
    }

    public static int gemBody(JewelryDefinitions defs, GemData data) {
        return mineral(defs, data, data.cutQuality())[2];
    }

    public static int sparkle(JewelryDefinitions defs, GemData data, float quality) {
        return mineral(defs, data, quality)[4];
    }

    /** The gem's colour; for an auto-detected gem, the average colour of its source item's sprite (sampled once). */
    public static int gemColor(JewelryDefinitions defs, ResourceLocation id) {
        GemDefinition gem = defs.gem(id);
        if (gem == null) return MaterialRamp.NEUTRAL;
        if (!gem.auto()) return gem.color();
        return SAMPLED.computeIfAbsent(id, k -> sample(gem));
    }

    private static int sample(GemDefinition gem) {
        try {
            List<ItemStack> sources = Inventories.items(gem.ingredient());
            if (sources.isEmpty()) return gem.color();
            ItemStack source = sources.get(0);
            if (source.isEmpty() || source.getItem() instanceof RoughGemItem || source.getItem() instanceof CutGemItem
                    || source.getItem() instanceof JewelryItem) return gem.color();
            TextureAtlasSprite sprite = Minecraft.getInstance().getItemRenderer().getModel(source, null, null, 0).getParticleIcon();
            var image = sprite.contents();
            if (image.name().getPath().equals("missingno")) return gem.color();
            long r = 0, g = 0, b = 0, n = 0;
            for (int y = 0; y < image.height(); y++) {
                for (int x = 0; x < image.width(); x++) {
                    if (image.isTransparent(0, x, y)) continue;
                    int abgr = image.getOriginalImage().getPixelRGBA(x, y);
                    r += abgr & 255;
                    g += (abgr >> 8) & 255;
                    b += (abgr >> 16) & 255;
                    n++;
                }
            }
            if (n == 0) return gem.color();
            return (int) ((r / n) << 16 | (g / n) << 8 | (b / n));
        } catch (RuntimeException e) {
            return gem.color();
        }
    }

    public static void clearSamples() {
        SAMPLED.clear();
        MaterialRamp.clear();
    }

    private JewelryColors() {}
}
