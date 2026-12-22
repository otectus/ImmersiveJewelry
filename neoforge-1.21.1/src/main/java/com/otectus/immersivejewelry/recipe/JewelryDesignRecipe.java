package com.otectus.immersivejewelry.recipe;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.data.Json;
import com.otectus.immersivejewelry.data.form.FormDefinition;
import com.otectus.immersivejewelry.registry.ModItems;
import com.otectus.immersivejewelry.registry.ModRecipeSerializers;
import com.otectus.immersivejewelry.registry.ModRecipeTypes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * A jewelry design (spec 56): which form it makes, how many stones and which cuts it takes, how the stones are set
 * and which finishes suit it. A real recipe type so designs sync to clients, show in JEI and honour conditions; the
 * bench is the only place that uses them.
 */
public record JewelryDesignRecipe(ResourceLocation id, ResourceLocation form, int stones, SettingStyle style, int pointsPerStone,
                                  float tightness, float protection, List<ResourceLocation> allowedCuts,
                                  List<ResourceLocation> allowedGems, List<ResourceLocation> allowedFinishes, boolean sketch,
                                  int sortOrder, Component name, @Nullable ResourceLocation workProfile) implements Recipe<RecipeInput> {
    public static final ResourceLocation UNASSIGNED_ID = ImmersiveJewelry.id("unassigned");

    public JewelryDesignRecipe withId(ResourceLocation resolvedId) {
        if (resolvedId == null || resolvedId.equals(this.id)) return this;
        Component resolvedName = name;
        if (name.getString().isEmpty()) {
            String key = resolvedId.getNamespace() + "." + resolvedId.getPath().replace('/', '.').replace("designs.", "");
            resolvedName = Component.translatableWithFallback("design." + key, Json.titleCase(resolvedId));
        }
        return new JewelryDesignRecipe(resolvedId, form, stones, style, pointsPerStone, tightness, protection,
                allowedCuts, allowedGems, allowedFinishes, sketch, sortOrder, resolvedName, workProfile);
    }

    public static JewelryDesignRecipe fromHolder(RecipeHolder<JewelryDesignRecipe> holder) {
        return holder.value().withId(holder.id());
    }

    public static List<JewelryDesignRecipe> all(RecipeManager manager) {
        return manager.getAllRecipesFor(ModRecipeTypes.JEWELRY_DESIGN.get()).stream()
                .map(JewelryDesignRecipe::fromHolder)
                .toList();
    }

    public static Optional<JewelryDesignRecipe> byId(RecipeManager manager, @Nullable ResourceLocation id) {
        if (id == null) return Optional.empty();
        return manager.byKey(id)
                .filter(h -> h.value() instanceof JewelryDesignRecipe)
                .map(h -> ((JewelryDesignRecipe) h.value()).withId(h.id()));
    }

    public boolean allowsCut(@Nullable ResourceLocation cut) {
        return cut != null && (allowedCuts.isEmpty() || allowedCuts.contains(cut));
    }

    public boolean allowsGem(ResourceLocation gem) {
        return allowedGems.isEmpty() || allowedGems.contains(gem);
    }

    public boolean allowsFinish(ResourceLocation finish) {
        return allowedFinishes.isEmpty() || allowedFinishes.contains(finish);
    }

    public boolean accepts(GemData stone) {
        return stone.isCut() && allowsCut(stone.cut()) && allowsGem(stone.gem());
    }

    /** The blank item this design is built on. */
    public ItemStack blankItem(JewelryDefinitions defs) {
        FormDefinition f = defs.form(form);
        if (f == null) return ItemStack.EMPTY;
        var item = BuiltInRegistries.ITEM.getOptional(f.blank()).orElse(null);
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    @Override
    public boolean matches(RecipeInput input, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(RecipeInput input, HolderLookup.Provider access) {
        return getResultItem(access).copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider access) {
        var item = BuiltInRegistries.ITEM.getOptional(form).orElse(null);
        return item == null ? new ItemStack(ModItems.RING.get()) : new ItemStack(item);
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return NonNullList.create();
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public ItemStack getToastSymbol() {
        return new ItemStack(ModItems.JEWELERS_BENCH.get());
    }

    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.JEWELRY_DESIGN.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.JEWELRY_DESIGN.get();
    }

    public int totalPoints() {
        return stones * pointsPerStone;
    }
}
