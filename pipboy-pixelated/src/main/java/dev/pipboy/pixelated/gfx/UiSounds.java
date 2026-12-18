package dev.pipboy.pixelated.gfx;

import dev.pipboy.pixelated.theme.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * UI sounds. All of them are original, synthesized by tools/gen_sounds.py (CC0), declared in sounds.json
 * and overridable by resource packs. Nothing is sampled from any game.
 */
public final class UiSounds {
    private UiSounds() {}

    /** 0..1 master volume for UI sounds (low default). */
    public static float volume = 0.7f;

    private static SoundEvent ev(String path) { return SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Theme.MOD_ID, path)); }

    private static final SoundEvent CLICK = ev("ui.click");
    private static final SoundEvent TAB = ev("ui.tab");
    private static final SoundEvent LEVER = ev("ui.lever");
    private static final SoundEvent BOOT = ev("ui.boot");
    private static final SoundEvent ERROR = ev("ui.error");
    private static final SoundEvent BLIP = ev("arcade.blip");
    private static final SoundEvent BLIP2 = ev("arcade.blip2");
    private static final SoundEvent OVER = ev("arcade.over");

    private static void play(SoundEvent e, float pitch) {
        if (volume <= 0f) return;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(e, pitch, volume));
    }

    public static void click() { play(CLICK, 1.0f); }
    public static void tab() { play(TAB, 1.0f); }
    public static void lever() { play(LEVER, 1.0f); }
    public static void boot() { play(BOOT, 1.0f); }
    public static void error() { play(ERROR, 1.0f); }
    public static void blip() { play(BLIP, 1.0f); }
    public static void blip2() { play(BLIP2, 1.0f); }
    public static void gameOver() { play(OVER, 1.0f); }
}
