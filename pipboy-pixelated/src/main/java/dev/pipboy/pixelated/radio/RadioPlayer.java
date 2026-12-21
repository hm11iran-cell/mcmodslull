package dev.pipboy.pixelated.radio;

import dev.pipboy.pixelated.audio.SoundManager;
import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.Toasts;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * The one active radio stream. All public methods are called from the client thread and never throw; failures are
 * reported through {@link #lastError()} and the track is skipped. Pause stops the stream and remembers the position
 * (the sound engine cannot pause one stream), resume re-opens at that position.
 */
public final class RadioPlayer {
    private RadioPlayer() {}

    public static final PlayQueue QUEUE = new PlayQueue(System.nanoTime());
    private static RadioStream stream;
    private static RadioSoundInstance instance;
    private static boolean playing;
    private static long pausedMs;
    private static long startedAt;
    private static String lastError = "";
    private static final List<MusicLibrary.Problem> runtimeProblems = new ArrayList<>();

    public static Track current() { return QUEUE.current(); }
    public static boolean isPlaying() { return playing; }
    public static String lastError() { return lastError; }
    public static List<MusicLibrary.Problem> runtimeProblems() { return runtimeProblems; }

    public static long durationMs() {
        Track t = current();
        if (t == null) return 0;
        if (stream != null && stream.totalFrames() > 0) return stream.totalFrames() * 1000L / stream.sampleRate();
        return Math.max(0, t.durationMs);
    }

    public static long positionMs() {
        if (stream != null && playing) return stream.positionFrames() * 1000L / Math.max(1, stream.sampleRate());
        return pausedMs;
    }

    // ------------------------------------------------------------------ control
    public static void playContext(List<Track> list, int index) {
        Track t = QUEUE.play(list, index);
        applyRepeatShuffle();
        if (t != null) start(t, 0);
    }

    private static void applyRepeatShuffle() {
        PipConfig c = PipConfig.get();
        QUEUE.setShuffle(c.radioShuffle);
        QUEUE.repeat = PlayQueue.Repeat.values()[Math.max(0, Math.min(2, c.radioRepeat))];
    }

    public static void next() { Track t = QUEUE.next(false); if (t != null) start(t, 0); }
    public static void previous() {
        if (positionMs() > 3000) { seekMs(0); return; }
        Track t = QUEUE.previous(); if (t != null) start(t, 0);
    }

    public static void togglePause() {
        if (current() == null) return;
        if (playing) { pausedMs = positionMs(); stopStream(); playing = false; SoundManager.setRadioPlaying(false); }
        else start(current(), pausedMs);
    }

    public static void seekMs(long ms) {
        Track t = current(); if (t == null) return;
        ms = Math.max(0, ms);
        long dur = durationMs();
        if (dur > 0) ms = Math.min(ms, dur - 500);
        if (playing) start(t, Math.max(0, ms)); else pausedMs = Math.max(0, ms);
    }

    public static void stop() {
        stopStream(); playing = false; pausedMs = 0; SoundManager.setRadioPlaying(false);
    }

    public static void applySettings() {
        applyRepeatShuffle();
        if (stream != null) stream.setLoopOne(QUEUE.repeat == PlayQueue.Repeat.ONE);
    }

    // ------------------------------------------------------------------ internals
    private static void start(Track t, long fromMs) {
        stopStream();
        try {
            AudioDecoder d = DecoderFactory.open(t);
            long startFrame = fromMs * d.sampleRate() / 1000L;
            RadioStream s = new RadioStream(d, startFrame, QUEUE.repeat == PlayQueue.Repeat.ONE);
            RadioSoundInstance inst = new RadioSoundInstance(s);
            stream = s; instance = inst; playing = true; pausedMs = fromMs; startedAt = System.currentTimeMillis();
            lastError = "";
            SoundManager.setRadioPlaying(true);
            Minecraft.getInstance().getSoundManager().play(inst);
        } catch (IOException | RuntimeException | LinkageError e) {
            fail(t, String.valueOf(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
        }
    }

    private static void stopStream() {
        if (instance != null) {
            instance.requestStop();
            try { Minecraft.getInstance().getSoundManager().stop(instance); } catch (RuntimeException ignored) { }
        }
        stream = null; instance = null;
    }

    private static void fail(Track t, String why) {
        lastError = t.title + ": " + why;
        runtimeProblems.add(new MusicLibrary.Problem(t.file().getFileName().toString(), why));
        stopStream(); playing = false;
        SoundManager.setRadioPlaying(false);
        Toasts.push("CANNOT PLAY: " + t.title);
        Track n = QUEUE.next(true);                    // skip to the next playable track, but never loop forever on one bad file
        if (n != null && n != t && runtimeProblems.size() < 50) start(n, 0);
    }

    /** Client tick: advances when the stream finished and its audio has drained. */
    public static void tick() {
        if (!playing || stream == null || instance == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { stop(); return; }
        if (stream.failed()) { fail(current(), stream.error()); return; }
        if (stream.reachedEnd() && System.currentTimeMillis() - startedAt > 800) {
            boolean active;
            try { active = mc.getSoundManager().isActive(instance); } catch (RuntimeException e) { active = false; }
            if (!active) {
                Track n = QUEUE.next(true);
                if (n == null) stop(); else start(n, 0);
            }
        }
    }
}
