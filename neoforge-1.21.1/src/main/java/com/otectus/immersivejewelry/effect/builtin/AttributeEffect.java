package com.otectus.immersivejewelry.effect.builtin;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.api.effect.EffectDescription;
import com.otectus.immersivejewelry.api.effect.EffectUnavailableException;
import com.otectus.immersivejewelry.api.effect.JewelryContext;
import com.otectus.immersivejewelry.api.effect.JewelryEffect;
import com.otectus.immersivejewelry.api.effect.JewelryHook;
import com.otectus.immersivejewelry.data.Json;
import com.otectus.immersivejewelry.jewelry.DescriptionBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Supporting attribute modifiers, scaled by power (spec 19: used sparingly). Attributes of other mods (spell power,
 * mana) are named by id and skipped when absent. If none of them exists the expression's {@code fallback} is used
 * instead, so a magic circlet still does something in a pack without magic mods.
 */
final class AttributeEffect extends JewelryEffect {
    record Mod(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {}

    private final List<Mod> modifiers;

    private AttributeEffect(List<Mod> modifiers) {
        this.modifiers = modifiers;
    }

    static JewelryEffect parse(JsonObject o) {
        List<Mod> mods = new ArrayList<>();
        for (JsonElement e : GsonHelper.getAsJsonArray(o, "modifiers")) {
            JsonObject m = GsonHelper.convertToJsonObject(e, "modifiers");
            ResourceLocation id = migrateAttributeId(Json.id(m, "attribute"));
            Holder<Attribute> holder = BuiltInRegistries.ATTRIBUTE.getHolder(id).orElse(null);
            if (holder == null) continue; // another mod's attribute that is not installed
            mods.add(new Mod(holder, GsonHelper.getAsDouble(m, "amount"),
                    operation(Json.string(m, "operation", "addition"))));
        }
        if (mods.isEmpty()) throw new EffectUnavailableException("None of the attributes exist in this pack");
        return new AttributeEffect(List.copyOf(mods));
    }

    private static ResourceLocation migrateAttributeId(ResourceLocation id) {
        if ("forge".equals(id.getNamespace())) {
            if ("block_reach".equals(id.getPath())) return ResourceLocation.withDefaultNamespace("player.block_interaction_range");
            if ("entity_reach".equals(id.getPath())) return ResourceLocation.withDefaultNamespace("player.entity_interaction_range");
            if ("swim_speed".equals(id.getPath())) return ResourceLocation.fromNamespaceAndPath("neoforge", "swim_speed");
        }
        return id;
    }

    private static AttributeModifier.Operation operation(String name) {
        return switch (name) {
            case "multiply_base", "add_multiplied_base" -> AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
            case "multiply_total", "add_multiplied_total" -> AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
            case "addition", "add_value" -> AttributeModifier.Operation.ADD_VALUE;
            default -> throw new JsonParseException("Unknown attribute operation " + name);
        };
    }

    @Override
    public Set<JewelryHook> hooks() {
        return Set.of();
    }

    @Override
    public void onEquip(JewelryContext ctx) {
        for (int i = 0; i < modifiers.size(); i++) {
            Mod m = modifiers.get(i);
            AttributeInstance instance = ctx.player().getAttribute(m.attribute());
            if (instance == null) continue;
            ResourceLocation id = modifierId(ctx, i);
            instance.removeModifier(id);
            instance.addTransientModifier(new AttributeModifier(id, m.amount() * ctx.power(), m.operation()));
        }
    }

    @Override
    public void onUnequip(JewelryContext ctx) {
        for (int i = 0; i < modifiers.size(); i++) {
            AttributeInstance instance = ctx.player().getAttribute(modifiers.get(i).attribute());
            if (instance != null) instance.removeModifier(modifierId(ctx, i));
        }
    }

    static ResourceLocation modifierId(JewelryContext ctx, int index) {
        String safe = ctx.slot().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_");
        return ImmersiveJewelry.id("slot/" + safe + "/" + index);
    }

    @Override
    public void describe(EffectDescription out) {
        for (Mod m : modifiers) {
            double amount = m.amount() * out.power();
            String text = m.operation() == AttributeModifier.Operation.ADD_VALUE
                    ? (amount >= 0 ? "+" : "") + DescriptionBuilder.trim((float) amount)
                    : (amount >= 0 ? "+" : "") + Math.round(amount * 100) + "%";
            out.line(Params.key("attribute", "line"), Component.literal(text).withStyle(ChatFormatting.WHITE),
                    Component.translatable(m.attribute().value().getDescriptionId()));
        }
    }
}
