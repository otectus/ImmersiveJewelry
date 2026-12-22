package com.otectus.immersivejewelry.effect.builtin;

import com.google.gson.JsonObject;
import com.otectus.immersivejewelry.api.effect.EffectDescription;
import com.otectus.immersivejewelry.api.effect.JewelryContext;
import com.otectus.immersivejewelry.api.effect.JewelryEffect;
import com.otectus.immersivejewelry.api.effect.JewelryHook;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

import java.util.List;
import java.util.Set;

/** Purity and clarity (diamond and sapphire circlets): the listed status effects cannot take hold of the wearer. */
final class EffectImmunityEffect extends JewelryEffect {
    private final List<Holder<MobEffect>> effects;

    private EffectImmunityEffect(List<Holder<MobEffect>> effects) {
        this.effects = effects;
    }

    static JewelryEffect parse(JsonObject o) {
        return new EffectImmunityEffect(Params.effects(o, "effects"));
    }

    @Override
    public Set<JewelryHook> hooks() {
        return Set.of(JewelryHook.EFFECT_APPLICABLE);
    }

    @Override
    public void onEquip(JewelryContext ctx) {
        for (Holder<MobEffect> e : effects) ctx.player().removeEffect(e);
    }

    @Override
    public void onEffectApplicable(JewelryContext ctx, MobEffectEvent.Applicable event) {
        if (effects.contains(event.getEffectInstance().getEffect())) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    @Override
    public void describe(EffectDescription out) {
        out.line(Params.key("effect_immunity", "desc"), Params.effectList(effects));
    }
}
