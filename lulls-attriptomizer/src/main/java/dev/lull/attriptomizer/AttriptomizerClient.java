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
            AttriptomizerConfig config = AttriptomizerConfig.INSTANCE;
            if (!config.enabled) {
                lastTickNanos = 0;
                samples = 0;
                return;
            }

            long now = System.nanoTime();
            if (config.performanceMonitorEnabled) {
                if (lastTickNanos != 0) {
                    double tickMs = (now - lastTickNanos) / 1_000_000.0;
                    averageTickMs = samples == 0 ? tickMs : averageTickMs * 0.9 + tickMs * 0.1;
                    samples++;
                }
                lastTickNanos = now;
            } else {
                lastTickNanos = 0;
                samples = 0;
            }

            if (config.inputMonitorEnabled && SAMPLE_KEY.consumeClick() && client.player != null) {
                long eventTime = lastInputEventNanos;
                inputResponseMs = eventTime == 0 ? -1.0 : Math.max(0, (now - eventTime) / 1_000_000.0);
                client.player.displayClientMessage(Component.literal(String.format(
                    "Attriptomizer | Tick: %s | Input→tick: %s",
                    config.performanceMonitorEnabled ? String.format("%.2f ms", averageTickMs) : "off",
                    inputResponseMs < 0 ? "unavailable" : String.format("%.2f ms", inputResponseMs)
                )), true);
            } else if (!config.inputMonitorEnabled) {
                while (SAMPLE_KEY.consumeClick()) { /* discard clicks while disabled */ }
            }
        });
    }
}