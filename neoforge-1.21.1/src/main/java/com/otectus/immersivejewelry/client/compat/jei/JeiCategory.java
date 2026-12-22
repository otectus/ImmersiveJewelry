package com.otectus.immersivejewelry.client.compat.jei;

import com.otectus.immersivejewelry.client.screen.VanillaGui;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Common plumbing of the jewelry JEI categories, unified on the 1.4.0 workshop palette: slim walnut-framed parchment
 * backdrop, baize-lined item slots, and brass recipe arrow via {@link VanillaGui}.
 */
abstract class JeiCategory<T> implements IRecipeCategory<T> {
    protected final RecipeType<T> type;
    protected final IDrawable icon;
    protected final IDrawable slot;
    protected final IDrawable feltSlot;
    protected final IDrawable arrow;
    private final IDrawable background;
    private final String key;
    private final int width;
    private final int height;

    JeiCategory(IGuiHelper helper, RecipeType<T> type, ItemStack icon, String key, int width, int height) {
        this.type = type;
        this.icon = helper.createDrawableItemStack(icon);
        this.slot = drawable(18, 18, VanillaGui::slot);
        this.feltSlot = drawable(18, 18, VanillaGui::feltSlot);
        this.arrow = drawable(22, 15, VanillaGui::arrow);
        this.background = drawable(width, height, (g, x, y) -> VanillaGui.jeiBackdrop(g, x, y, width, height));
        this.key = key;
        this.width = width;
        this.height = height;
    }

    @FunctionalInterface
    private interface DrawOp {
        void draw(GuiGraphics g, int x, int y);
    }

    private static IDrawable drawable(int width, int height, DrawOp op) {
        return new IDrawable() {
            @Override public int getWidth() { return width; }
            @Override public int getHeight() { return height; }
            @Override public void draw(GuiGraphics g, int xOffset, int yOffset) { op.draw(g, xOffset, yOffset); }
        };
    }

    /**
     * The handbook key over a recipe of this category opens the handbook entry about it (no lookup, no crafting: JEI
     * stays a reference). Each category names its topic.
     */
    @Override
    public boolean handleInput(T recipe, double mouseX, double mouseY, com.mojang.blaze3d.platform.InputConstants.Key input) {
        var key = com.otectus.immersivejewelry.client.workstation.WorkstationKeys.HANDBOOK;
        if (key.isUnbound() || !key.getKey().equals(input)) return false;
        com.otectus.immersivejewelry.client.guide.HandbookNavigator.open(helpTopic(recipe), false);
        return true;
    }

    /** The handbook topic for a recipe of this category. */
    protected abstract com.otectus.immersivejewelry.client.guide.HelpTopics.Topic helpTopic(T recipe);

    protected static com.otectus.immersivejewelry.client.guide.HelpTopics.Topic topic(String entry,
                                                                                       @org.jetbrains.annotations.Nullable com.otectus.immersivejewelry.client.guide.Lessons lesson) {
        return new com.otectus.immersivejewelry.client.guide.HelpTopics.Topic(com.otectus.immersivejewelry.ImmersiveJewelry.id(entry), 0, lesson);
    }

    @Override public RecipeType<T> getRecipeType() { return type; }
    @Override public Component getTitle() { return Component.translatable("jei.immersive_jewelry." + key); }
    @Override public int getWidth() { return width; }
    @Override public int getHeight() { return height; }
    @Override public IDrawable getIcon() { return icon; }
    @Override public IDrawable getBackground() { return background; }
}
