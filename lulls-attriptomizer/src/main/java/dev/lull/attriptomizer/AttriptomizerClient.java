package dev.lull.attriptomizer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

public final class AttriptomizerClient implements ClientModInitializer {
    public static long lastInputTickNanos;
    public static double inputResponseMs = -1;
    public static double averageTickMs;
    private static long lastTickNanos;
    private static int samples;

    private static final KeyMapping MONITOR_KEY = KeyBindingHelper.registerKeyBinding(
        new KeyMapping("key.lulls_attriptomizer.input_sample", InputConstants.Type.KEYSYM,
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
            if (AttriptomizerConfig.INSTANCE.inputMonitorEnabled && MONITOR_KEY.consumeClick()) {
                inputResponseMs = lastInputTickNanos == 0 ? 0 : (now - lastInputTickNanos) / 1_000_000.0;
                lastInputTickNanos = now;
                if (client.player != null) {
                    client.player.displayClientMessage(Component.literal(String.format(
                        "Attriptomizer | Client tick: %.2f ms", averageTickMs)), true);
                }
            }
        });
    }
}