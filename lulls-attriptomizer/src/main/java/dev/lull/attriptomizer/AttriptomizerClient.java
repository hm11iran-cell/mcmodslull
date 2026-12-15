package dev.lull.attriptomizer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public final class AttriptomizerClient implements ClientModInitializer {
    public static volatile long lastInputEventNanos;
    public static volatile double inputResponseMs = -1.0;
    public static volatile double averageTickMs;
    private static long lastTickNanos;
    private static long lastSeenInputNanos;
    private static int samples;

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
            long input = lastInputEventNanos;
            if (config.inputMonitorEnabled && input != 0 && input != lastSeenInputNanos) {
                inputResponseMs = Math.max(0, (now - input) / 1_000_000.0);
                lastSeenInputNanos = input;
            }
        });
    }
}