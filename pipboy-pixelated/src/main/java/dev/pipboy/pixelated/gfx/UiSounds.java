package dev.pipboy.pixelated.gfx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/**
 * UI click sound. Stage 0 reuses the game's own click event (nothing is bundled).
 * A later stage replaces this with original/CC0 8-bit relay clicks registered in sounds.json.
 */
public final class UiSounds {
    private UiSounds() {}

    public static float volume = 1.0f;

    public static void click() {
        if (volume <= 0f) return;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0f, volume));
    }
}
