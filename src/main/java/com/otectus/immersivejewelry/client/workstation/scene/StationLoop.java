package com.otectus.immersivejewelry.client.workstation.scene;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import java.util.function.BooleanSupplier;

/**
 * A station's looping sound (the wheel's hum, grinding, a finishing tool): plays at the station while it is wanted, eases to the
 * volume and pitch last asked for, and stops when it has faded out or its station is gone.
 */
final class StationLoop extends AbstractTickableSoundInstance {
    private final BooleanSupplier alive;
    private float wantVolume;
    private float wantPitch;

    StationLoop(SoundEvent sound, double x, double y, double z, float pitch, BooleanSupplier alive) {
        super(sound, SoundSource.BLOCKS, RandomSource.create());
        this.x = x;
        this.y = y;
        this.z = z;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.01F;
        this.pitch = pitch;
        this.wantPitch = pitch;
        this.attenuation = SoundInstance.Attenuation.LINEAR;
        this.alive = alive;
    }

    void want(float volume, float pitch) {
        wantVolume = Math.max(0F, volume);
        wantPitch = Math.max(0.05F, pitch);
    }

    void fadeOut() {
        wantVolume = 0F;
    }

    @Override
    public void tick() {
        if (!alive.getAsBoolean()) {
            stop();
            return;
        }
        volume += (wantVolume - volume) * 0.35F;
        pitch += (wantPitch - pitch) * 0.35F;
        if (wantVolume <= 0F && volume < 0.01F) stop();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    boolean done() {
        return isStopped();
    }
}
