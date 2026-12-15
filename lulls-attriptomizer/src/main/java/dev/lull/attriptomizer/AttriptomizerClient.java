package dev.lull.attriptomizer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.player.LocalPlayer;

public final class AttriptomizerClient implements ClientModInitializer {
    public static volatile long lastInputEventNanos;
    public static volatile double inputResponseMs = -1.0;
    public static volatile double averageTickMs = -1.0;
    public static volatile double worstTickMs = -1.0;
    public static volatile double lastHotbarChangeMs = -1.0;
    public static volatile long hotbarChangeCount;

    private static long lastTickNanos;
    private static long lastSeenInputNanos;
    private static long lastHotbarInputNanos;
    private static int previousSelectedSlot = -1;
    private static int tickSamples;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            AttriptomizerConfig config = AttriptomizerConfig.INSTANCE;
            if (!config.enabled) {
                resetTickTracking();
                previousSelectedSlot = -1;
                return;
            }

            long now = System.nanoTime();

            if (config.performanceMonitorEnabled) {
                if (lastTickNanos != 0) {
                    double tickMs = (now - lastTickNanos) / 1_000_000.0;
                    averageTickMs = tickSamples == 0
                        ? tickMs
                        : averageTickMs * 0.9 + tickMs * 0.1;
                    worstTickMs = worstTickMs < 0 ? tickMs : Math.max(worstTickMs, tickMs);
                    tickSamples++;
                }
                lastTickNanos = now;
            } else {
                resetTickTracking();
            }

            long input = lastInputEventNanos;
            if (config.inputMonitorEnabled && input != 0 && input != lastSeenInputNanos) {
                inputResponseMs = Math.max(0, (now - input) / 1_000_000.0);
                lastSeenInputNanos = input;
                lastHotbarInputNanos = input;
            }

            LocalPlayer player = client.player;
            if (player == null) {
                previousSelectedSlot = -1;
                return;
            }

            int selectedSlot = player.getInventory().getSelectedSlot();
            if (previousSelectedSlot != -1 && selectedSlot != previousSelectedSlot) {
                hotbarChangeCount++;
                if (config.inputMonitorEnabled && lastHotbarInputNanos != 0
                    && now >= lastHotbarInputNanos
                    && now - lastHotbarInputNanos <= 1_000_000_000L) {
                    lastHotbarChangeMs = (now - lastHotbarInputNanos) / 1_000_000.0;
                } else {
                    lastHotbarChangeMs = -1.0;
                }
            }
            previousSelectedSlot = selectedSlot;
        });
    }

    private static void resetTickTracking() {
        lastTickNanos = 0;
        tickSamples = 0;
        averageTickMs = -1.0;
        worstTickMs = -1.0;
    }
}
