package dev.pipboy.pixelated.gfx;

import dev.pipboy.pixelated.audio.SoundManager;
import dev.pipboy.pixelated.audio.Snd;

/**
 * Thin facade over {@link SoundManager} so widgets keep calling one-liners. All sounds are original, synthesized by
 * tools/gen_sounds.py (CC0), declared in sounds.json and overridable by resource packs.
 */
public final class UiSounds {
    private UiSounds() {}

    public static void click() { SoundManager.play(Snd.BUTTON_PRESS); }
    /** Soft tick when the pointer enters a button; its own setting and volume, never plays while muted. */
    public static void hover() { if (dev.pipboy.pixelated.config.PipConfig.get().hoverSounds) SoundManager.play(Snd.BUTTON_HOVER); }
    public static void release() { SoundManager.play(Snd.BUTTON_RELEASE); }
    public static void tab() { SoundManager.play(Snd.TAB_SWITCH); }
    public static void lever() { SoundManager.play(Snd.TOGGLE_ON); }
    public static void toggle(boolean on) { SoundManager.play(on ? Snd.TOGGLE_ON : Snd.TOGGLE_OFF); }
    public static void boot() { SoundManager.playBoot(); }
    public static void cutBoot() { SoundManager.cutBoot(); }
    public static void error() { SoundManager.play(Snd.ERROR_BUZZ); }
    public static void confirm() { SoundManager.play(Snd.CONFIRM); }
    public static void cancel() { SoundManager.play(Snd.CANCEL); }
    public static void scrollTick() { SoundManager.play(Snd.SCROLL_TICK); }
    public static void selectTick() { SoundManager.play(Snd.SELECT_TICK); }
    public static void type() { SoundManager.play(Snd.TEXT_TYPE); }
    public static void backspace() { SoundManager.play(Snd.TEXT_DELETE); }
    /** @param value 0..1, pitch follows the slider */
    public static void sliderTick(float value) { SoundManager.play(Snd.SLIDER_TICK, 0.8f + 0.5f * value, 1f); }
    /** @param hue 0..360, pitch maps to hue */
    public static void colorTick(float hue) { SoundManager.play(Snd.COLOR_PICK_TICK, 0.7f + 0.8f * (hue / 360f), 1f); }
    public static void toast() { SoundManager.play(Snd.TOAST_POP); }
    public static void popupOpen() { SoundManager.play(Snd.POPUP_OPEN); }
    public static void popupClose() { SoundManager.play(Snd.POPUP_CLOSE); }
    public static void searchOpen() { SoundManager.play(Snd.SEARCH_OPEN); }
    public static void copied() { SoundManager.play(Snd.COPY_SUCCESS); }
    public static void shutdown() { SoundManager.play(Snd.SHUTDOWN); }
    // arcade (mapped onto the shared games set)
    public static void blip() { SoundManager.play(Snd.GAME_PICKUP); }
    public static void blip2() { SoundManager.play(Snd.GAME_LEVEL_COMPLETE); }
    public static void gameOver() { SoundManager.play(Snd.GAME_OVER); }
}
