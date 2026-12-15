package dev.lull.attriptomizer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

public final class AttriptomizerClient implements ClientModInitializer {
    public static volatile long lastInputEventNanos;
    public static volatile double inputResponseMs = -1.0;
    public static volatile double averageTickMs;
    private static long lastTickNanos;
    private static int samples;

    private static final KeyMapping SAMPLE_KEY = KeyBindingHelper.registerKeyBinding(
        new KeyMapping("key.lulls_attriptomizer.sample_input", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_K, "category.lulls_attriptomizer"));

    @Override
    public void onInitializeClient() {
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            long now = System.nanoTime();
            if (lastTickNanos != 0) {
                double tickMs = (now - lastTickNanos) / 1_000_000.0;
                averageTickMs = samples == 0 ? tickMs : averageTickMs * 0.9 + tickMs * 0.1;
                samples++;
            }
            lastTickNanos = now;

            if (SAMPLE_KEY.consumeClick() && client.player != null) {
                long eventTime = lastInputEventNanos;
                inputResponseMs = eventTime == 0 ? -1.0 : Math.max(0, (now - eventTime) / 1_000_000.0);
                client.player.displayClientMessage(Component.literal(String.format(
                    "Attriptomizer | Tick: %.2f ms | Input→tick: %s",
                    averageTickMs, inputResponseMs < 0 ? "unavailable" : String.format("%.2f ms", inputResponseMs)
                )), true);
            }
        });
    }
}