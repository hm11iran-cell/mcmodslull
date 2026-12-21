package dev.pipboy.pixelated.audio;

import dev.pipboy.pixelated.ClientStatus;
import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.Toasts;
import dev.pipboy.pixelated.theme.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Central policy for every device sound. Effects go through Minecraft's own SoundManager (no custom audio engine).
 * Events are pre-created once (no allocation per play call other than the vanilla sound instance), one event per
 * variant so the same variant is never played twice in a row. Rules: identical sound cannot retrigger within 40 ms,
 * scroll ticks at most 20/s, at most 6 concurrent UI sounds (low priority dropped first), critical sounds always play.
 */
public final class SoundManager {
    private SoundManager() {}

    /** Sound theme names matching tools/gen_sounds.py. Index 0 of the config means "follow the visual preset". */
    public static final String[] THEMES = {"retro", "amber", "blue", "minimal", "soft", "crisp"};
    public static final String[] THEME_LABELS = {"FOLLOW VISUAL THEME", "RETRO (MECHANICAL)", "AMBER (TELETYPE)", "BLUE (DIGITAL)", "MINIMAL (TICKS)", "SOFT (RELAXING)", "CRISP (SNAPPY)"};

    private static final int N = Snd.values().length;
    private static final SoundEvent[][] PLAIN = new SoundEvent[N][];
    private static final SoundEvent[][][] THEMED = new SoundEvent[N][][];
    private static final int[] lastVariant = new int[N];
    private static final long[] lastPlayed = new long[N];
    private static final long[] busyUntil = new long[8];
    private static int busyHead;

    // ducking / state hooks used by the radio and hack stages
    private static volatile boolean radioPlaying, alarmActive;
    private static volatile long uiDuckUntil;

    static {
        for (Snd s : Snd.values()) {
            int i = s.ordinal();
            if (s.themed) {
                THEMED[i] = new SoundEvent[THEMES.length][s.variants];
                for (int t = 0; t < THEMES.length; t++) for (int v = 0; v < s.variants; v++) THEMED[i][t][v] = ev(s.key + "." + THEMES[t] + "." + (v + 1));
            } else {
                PLAIN[i] = new SoundEvent[s.variants];
                for (int v = 0; v < s.variants; v++) PLAIN[i][v] = ev(s.key + "." + (v + 1));
            }
            lastVariant[i] = -1;
        }
    }

    private static SoundEvent ev(String path) { return SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Theme.MOD_ID, path)); }

    // ------------------------------------------------------------------ configuration helpers
    public static float categoryVolume(Snd.Cat c) {
        PipConfig p = PipConfig.get();
        int v = switch (c) { case UI -> p.uiVolume; case RADIO -> p.radioVolume; case ALERTS -> p.alertVolume; case GAMES -> p.gameVolume; case AMBIENCE -> p.ambienceVolume; };
        return Math.max(0, Math.min(10, v)) / 10f;
    }

    private static int themeIndex() {
        PipConfig p = PipConfig.get();
        if (p.soundTheme > 0) return Math.min(THEMES.length, p.soundTheme) - 1;
        return switch (Theme.preset()) { case RETRO_GREEN -> 0; case AMBER -> 1; case BLUE_VAULT -> 2; case CLEAN_MIN -> 3; };
    }

    private static boolean muted(Snd s) {
        PipConfig p = PipConfig.get();
        if (p.muteAllSounds) return true;
        return p.muteInCombat && s.priority < 2 && ClientStatus.dangerLevel() >= 2;   // "combat" = red danger level
    }

    // ------------------------------------------------------------------ playing
    public static void play(Snd s) { play(s, 1.0f, 1.0f); }

    /** @param pitchMul extra pitch factor (slider ticks, color picks); @param volMul extra volume factor */
    public static void play(Snd s, float pitchMul, float volMul) {
        if (s.loop || muted(s)) return;
        float cat = categoryVolume(s.cat);
        if (cat <= 0f) return;
        PipConfig cfg = PipConfig.get();
        long now = System.currentTimeMillis();
        int i = s.ordinal();

        long minGap = s == Snd.SCROLL_TICK ? 50 : 40;               // 20/s for scroll ticks, 40 ms for any identical sound
        if (s.priority < 2 && now - lastPlayed[i] < minGap) return;
        if (s.priority < 2 && s.cat == Snd.Cat.UI) {
            int active = 0;
            for (long b : busyUntil) if (b > now) active++;
            if (active >= 6) return;                                 // busy: drop non-critical UI sounds
            if (active >= 4 && s.priority == 0) return;              // low priority goes first
        }
        lastPlayed[i] = now;
        busyUntil[busyHead] = now + 250; busyHead = (busyHead + 1) & 7;

        // variant selection: random, never the same one twice in a row
        int v = 0;
        if (s.variants > 1) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            v = r.nextInt(s.variants);
            if (v == lastVariant[i]) v = (v + 1 + r.nextInt(s.variants - 1)) % s.variants;
            lastVariant[i] = v;
        }
        SoundEvent e = s.themed ? THEMED[i][themeIndex()][v] : PLAIN[i][v];

        float hoverMul = s == Snd.BUTTON_HOVER ? Math.max(0, Math.min(10, cfg.hoverVolume)) / 10f : 1f;
        float vol = cat * hoverMul * volumeBias(s) * (float) (0.95 + ThreadLocalRandom.current().nextDouble() * 0.10) * volMul;
        float pitch = pitchMul * (float) (0.96 + ThreadLocalRandom.current().nextDouble() * 0.08);
        if (cfg.lowStimulation && (s.cat == Snd.Cat.ALERTS)) vol *= 0.4f;
        if (s.cat == Snd.Cat.UI && now < uiDuckUntil) vol *= 0.9f;
        if (radioPlaying && (s.cat == Snd.Cat.UI || s.cat == Snd.Cat.AMBIENCE)) vol *= 0.85f;   // keep out of the music's way
        if (s == Snd.LED_RED) vol = Math.min(vol, 0.4f);                                       // never louder than 40%
        vol = Math.min(1f, vol);
        if (vol <= 0.001f) return;

        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(e, pitch, vol));
        if (s.cat == Snd.Cat.UI || s.cat == Snd.Cat.GAMES) duckRadio(150, 0.15f);
        if (cfg.visualSoundCues && (s.cat == Snd.Cat.ALERTS && s.priority == 2 || s == Snd.ERROR_BUZZ)) Toasts.push(cueText(s));
    }

    private static float volumeBias(Snd s) { return switch (s.cat) { case UI -> 1.0f; default -> 1.0f; }; }

    private static String cueText(Snd s) {
        return switch (s) { case LED_RED -> "! DANGER ALERT"; case SYSTEM_COMPROMISED_ALARM -> "! SYSTEM COMPROMISED"; case ERROR_BUZZ -> "! ERROR"; default -> "! ALERT"; };
    }

    // ------------------------------------------------------------------ ducking (radio reads duckFactor() every frame it mixes)
    private static volatile long radioDuckUntil;
    private static volatile float radioDuckAmount;

    private static void duckRadio(long ms, float amount) { radioDuckUntil = System.currentTimeMillis() + ms; radioDuckAmount = amount; }

    /** Multiplier for the radio's own volume: UI sounds duck it by at most 15% for 150 ms, a hack alarm by 40% while active. */
    public static float duckFactor() {
        float d = alarmActive ? 0.40f : 0f;
        if (System.currentTimeMillis() < radioDuckUntil) d = Math.max(d, Math.min(0.15f, radioDuckAmount));
        return 1f - d;
    }

    public static void setRadioPlaying(boolean on) { radioPlaying = on; }
    public static void setAlarmActive(boolean on) { alarmActive = on; }

    // ------------------------------------------------------------------ loops (hum, code stream)
    private static LoopSound hum, stream;

    public static void startHum() {
        PipConfig c = PipConfig.get();
        if (!c.humEnabled || c.lowStimulation || c.muteAllSounds || categoryVolume(Snd.Cat.AMBIENCE) <= 0f) return;
        hum = startLoop(hum, Snd.CRT_HUM_LOOP);
    }
    public static void stopHum() { if (hum != null) hum.fadeOut(); hum = null; }
    public static void startCodeStream() { stream = startLoop(stream, Snd.CODE_STREAM_LOOP); }
    public static void stopCodeStream() { if (stream != null) stream.fadeOut(); stream = null; }

    private static LoopSound startLoop(LoopSound cur, Snd s) {
        if (cur != null && !cur.isStopped()) return cur;
        try {
            LoopSound l = new LoopSound(PLAIN[s.ordinal()][0], categoryVolume(s.cat) * 0.8f);
            Minecraft.getInstance().getSoundManager().play(l);
            return l;
        } catch (Throwable t) {
            System.err.println("[pipboy_pixelated] loop sounds unavailable: " + t);
            return null;
        }
    }

    /** Leaving the world or closing the UI: nothing keeps playing. */
    public static void stopAll() { stopHum(); stopCodeStream(); radioPlaying = false; alarmActive = false; }

    // ------------------------------------------------------------------ boot sound can be cut off when skipped
    private static SoundInstance bootInstance;

    public static void playBoot() {
        if (muted(Snd.BOOT) || categoryVolume(Snd.Cat.UI) <= 0f) return;
        bootInstance = SimpleSoundInstance.forUI(PLAIN[Snd.BOOT.ordinal()][0], 1.0f, categoryVolume(Snd.Cat.UI));
        Minecraft.getInstance().getSoundManager().play(bootInstance);
    }

    public static void cutBoot() {
        if (bootInstance != null) { Minecraft.getInstance().getSoundManager().stop(bootInstance); bootInstance = null; }
    }
}
