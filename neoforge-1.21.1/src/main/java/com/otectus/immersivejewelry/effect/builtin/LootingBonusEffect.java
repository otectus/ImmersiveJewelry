package com.otectus.immersivejewelry.effect.builtin;

import com.google.gson.JsonObject;
import com.otectus.immersivejewelry.api.effect.EffectDescription;
import com.otectus.immersivejewelry.api.effect.JewelryContext;
import com.otectus.immersivejewelry.api.effect.JewelryEffect;
import com.otectus.immersivejewelry.api.effect.JewelryHook;
import com.otectus.immersivejewelry.data.Json;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

import java.util.Set;

/** Fortune (topaz ring, "Fortune's Favor"): bonus mob drops equivalent to 1–2 Looting levels. */
final class LootingBonusEffect extends JewelryEffect {
    private final float first;
    private final float second;

    private LootingBonusEffect(float first, float second) {
        this.first = first;
        this.second = second;
    }

    static JewelryEffect parse(JsonObject o) {
        float first = Json.num(o, "first_level_power", 0.55F, 0F, 10F);
        return new LootingBonusEffect(first, Json.num(o, "second_level_power", 1.35F, first, 10F));
    }

    private int levels(float power) {
        return power >= second ? 2 : power >= first ? 1 : 0;
    }

    @Override
    public Set<JewelryHook> hooks() {
        return Set.of(JewelryHook.LOOTING);
    }

    @Override
    public void onLooting(JewelryContext ctx, LivingDropsEvent event) {
        int levels = levels(ctx.power());
        if (levels <= 0) return;
        RandomSource random = ctx.player().getRandom();
        for (ItemEntity drop : event.getDrops()) {
            ItemStack stack = drop.getItem();
            if (stack.isEmpty() || stack.getMaxStackSize() <= 1) continue;
            int extra = random.nextInt(levels + 1);
            if (extra > 0) {
                stack.setCount(Math.min(stack.getMaxStackSize(), stack.getCount() + extra));
                drop.setItem(stack);
            }
        }
    }

    @Override
    public void describe(EffectDescription out) {
        int levels = levels(out.power());
        if (levels > 0) out.line(Params.key("looting_bonus", "desc"), out.number(levels));
        else out.line(Params.key("looting_bonus", "weak"));
    }
}
