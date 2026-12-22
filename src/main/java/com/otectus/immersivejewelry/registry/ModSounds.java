package com.otectus.immersivejewelry.registry;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Precision-work sounds: no hammer blows. Every event has its own synthesised recording (see art/jewelry_audio.py). */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ImmersiveJewelry.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> WHEEL_MOUNT = register("block.lapidary_wheel.mount");
    public static final DeferredHolder<SoundEvent, SoundEvent> WHEEL_SPIN = register("block.lapidary_wheel.spin");
    public static final DeferredHolder<SoundEvent, SoundEvent> WHEEL_GRIND = register("block.lapidary_wheel.grind");
    public static final DeferredHolder<SoundEvent, SoundEvent> WHEEL_CHIP = register("block.lapidary_wheel.chip");
    public static final DeferredHolder<SoundEvent, SoundEvent> WHEEL_FACET = register("block.lapidary_wheel.facet");
    public static final DeferredHolder<SoundEvent, SoundEvent> WHEEL_FINISH = register("block.lapidary_wheel.finish");
    public static final DeferredHolder<SoundEvent, SoundEvent> WHEEL_LAP = register("block.lapidary_wheel.lap");
    /** Loops while the wheel runs (the operator's scene). */
    public static final DeferredHolder<SoundEvent, SoundEvent> WHEEL_HUM = register("block.lapidary_wheel.hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> WHEEL_DIP = register("block.lapidary_wheel.dip");

    public static final DeferredHolder<SoundEvent, SoundEvent> BENCH_PLACE = register("block.jewelers_bench.place");
    public static final DeferredHolder<SoundEvent, SoundEvent> BENCH_PRONG = register("block.jewelers_bench.prong");
    public static final DeferredHolder<SoundEvent, SoundEvent> BENCH_SEAT = register("block.jewelers_bench.seat");
    public static final DeferredHolder<SoundEvent, SoundEvent> BENCH_BEND = register("block.jewelers_bench.bend");
    public static final DeferredHolder<SoundEvent, SoundEvent> BENCH_POLISH = register("block.jewelers_bench.polish");
    public static final DeferredHolder<SoundEvent, SoundEvent> BENCH_FINISH = register("block.jewelers_bench.finish");
    public static final DeferredHolder<SoundEvent, SoundEvent> BENCH_REPAIR = register("block.jewelers_bench.repair");
    /** Loops while the tool touches the piece (the operator's scene). */
    public static final DeferredHolder<SoundEvent, SoundEvent> BENCH_CLOTH = register("block.jewelers_bench.cloth");
    public static final DeferredHolder<SoundEvent, SoundEvent> BENCH_BURNISH = register("block.jewelers_bench.burnish");
    public static final DeferredHolder<SoundEvent, SoundEvent> BENCH_BRUSH = register("block.jewelers_bench.brush");
    public static final DeferredHolder<SoundEvent, SoundEvent> BENCH_SQUEEZE = register("block.jewelers_bench.squeeze");

    public static final DeferredHolder<SoundEvent, SoundEvent> JEWELRY_EQUIP = register("item.jewelry.equip");
    public static final DeferredHolder<SoundEvent, SoundEvent> SKETCH_LEARN = register("item.design_sketch.learn");
    public static final DeferredHolder<SoundEvent, SoundEvent> EFFECT_TRIGGER = register("jewelry.effect.trigger");
    public static final DeferredHolder<SoundEvent, SoundEvent> EFFECT_WARD = register("jewelry.effect.ward");
    public static final DeferredHolder<SoundEvent, SoundEvent> EFFECT_SENSE = register("jewelry.effect.sense");

    public static final DeferredHolder<SoundEvent, SoundEvent> UI_CUE = register("ui.cue");
    public static final DeferredHolder<SoundEvent, SoundEvent> ACTION_FAIL = register("ui.fail");
    public static final DeferredHolder<SoundEvent, SoundEvent> VILLAGER_WORK_JEWELER = register("entity.villager.work_jeweler");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ImmersiveJewelry.id(name)));
    }

    private ModSounds() {}
}
