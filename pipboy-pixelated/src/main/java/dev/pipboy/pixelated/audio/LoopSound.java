package dev.pipboy.pixelated.audio;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** Looping, non-positional sound with a 300 ms fade in/out. Stops itself on world exit or when the window loses focus. */
final class LoopSound extends AbstractTickableSoundInstance {
    private final float target;
    private int ticks;
    private boolean fadingOut;
    private int outTicks;

    LoopSound(SoundEvent event, float targetVolume) {
        super(event, SoundSource.MASTER, RandomSource.create());
        this.target = Math.max(0f, Math.min(1f, targetVolume));
        this.looping = true;
        this.delay = 0;
        this.volume = 0f;
        this.relative = true;
        this.attenuation = net.minecraft.client.resources.sounds.SoundInstance.Attenuation.NONE;
    }

    void fadeOut() { fadingOut = true; }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !mc.isWindowActive()) { stop(); return; }
        if (fadingOut) {
            if (++outTicks >= 6) { stop(); return; }
            volume = target * (1f - outTicks / 6f);
        } else if (ticks < 6) {
            volume = target * (++ticks / 6f);
        } else volume = target;
    }
}
