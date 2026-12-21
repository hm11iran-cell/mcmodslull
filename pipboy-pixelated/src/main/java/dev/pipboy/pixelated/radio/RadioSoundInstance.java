package dev.pipboy.pixelated.radio;

import dev.pipboy.pixelated.audio.SoundManager;
import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.theme.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import java.util.concurrent.CompletableFuture;

/**
 * A non-positional streaming sound whose audio comes from our decoder instead of a bundled file. The event
 * {@code radio.stream} in sounds.json (stream: true, a silent placeholder file) makes the engine take the streaming path.
 */
final class RadioSoundInstance extends AbstractTickableSoundInstance {
    private static final SoundEvent EVENT = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Theme.MOD_ID, "radio.stream"));
    private final RadioStream stream;
    private volatile boolean stopRequested;

    RadioSoundInstance(RadioStream stream) {
        super(EVENT, SoundSource.MASTER, RandomSource.create());
        this.stream = stream;
        this.looping = false;
        this.delay = 0;
        this.relative = true;
        this.attenuation = SoundInstance.Attenuation.NONE;
        this.volume = currentVolume();
    }

    void requestStop() { stopRequested = true; }

    private static float currentVolume() {
        PipConfig c = PipConfig.get();
        if (c.muteAllSounds) return 0f;
        return Math.max(0, Math.min(10, c.radioVolume)) / 10f * SoundManager.duckFactor();
    }

    @Override
    public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean looping) {
        return CompletableFuture.completedFuture(stream);
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (stopRequested || mc.level == null) { stop(); return; }
        this.volume = currentVolume();
    }
}
