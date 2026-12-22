package com.otectus.immersivejewelry.client;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.client.NeoForgeRenderTypes;
import net.neoforged.neoforge.client.RenderTypeGroup;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.CompositeModel;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import net.neoforged.neoforge.client.model.geometry.UnbakedGeometryHelper;
import org.joml.Vector3f;

import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Bake the disjoint tint masks once per reload. Foil uses geometry and depth alone,
 * so a full front plane per layer would apply the enchantment glint up to twelve times. */
final class MaskedItemModel implements IUnbakedGeometry<MaskedItemModel> {
    static void register(ModelEvent.RegisterGeometryLoaders event) {
        IGeometryLoader<MaskedItemModel> loader = (json, context) -> new MaskedItemModel();
        event.register(ImmersiveJewelry.id("masked_item"), loader);
    }

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites,
                           ModelState state, ItemOverrides overrides) {
        var particle = sprites.apply(context.getMaterial("particle"));
        var builder = CompositeModel.Baked.builder(context, particle, overrides, context.getTransforms());
        var types = new RenderTypeGroup(RenderType.translucent(), NeoForgeRenderTypes.ITEM_UNSORTED_TRANSLUCENT.get());
        if (!context.getRootTransform().isIdentity()) {
            state = UnbakedGeometryHelper.composeRootTransformIntoModelState(state, context.getRootTransform());
        }
        for (int layer = 0; context.hasMaterial("layer" + layer); layer++) {
            var sprite = sprites.apply(context.getMaterial("layer" + layer));
            var parts = UnbakedGeometryHelper.createUnbakedItemElements(layer, sprite);
            parts.remove(0); // Keep the generated edge strips, replace the two full-size faces.
            addFaces(parts, sprite.contents(), layer);
            builder.addQuads(types, UnbakedGeometryHelper.bakeElements(parts, ignored -> sprite, state));
        }
        return builder.build();
    }

    private static void addFaces(List<BlockElement> parts, SpriteContents sprite, int layer) {
        int w = sprite.width(), h = sprite.height();
        BitSet opaque = new BitSet(w * h);
        sprite.getUniqueFrames().forEach(frame -> {
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                if (!sprite.isTransparent(frame, x, y)) opaque.set(y * w + x);
            }
        });
        // One pair of faces per contiguous run. Reverse U on the back to keep
        // asymmetric highlights and shoulder stones at the same physical position.
        for (int start = opaque.nextSetBit(0); start >= 0; ) {
            int row = start / w;
            int end = Math.min(opaque.nextClearBit(start), (row + 1) * w);
            float x0 = 16F * (start % w) / w, x1 = 16F * (end - row * w) / w;
            float v0 = 16F * row / h, v1 = 16F * (row + 1) / h;
            parts.add(new BlockElement(new Vector3f(x0, 16 - v1, 7.5F), new Vector3f(x1, 16 - v0, 8.5F),
                    Map.of(Direction.SOUTH, face(layer, x0, v0, x1, v1),
                           Direction.NORTH, face(layer, x1, v0, x0, v1)), null, true));
            start = opaque.nextSetBit(end);
        }
    }

    private static BlockElementFace face(int layer, float u0, float v0, float u1, float v1) {
        return new BlockElementFace(null, layer, "layer" + layer, new BlockFaceUV(new float[]{u0, v0, u1, v1}, 0));
    }
}
