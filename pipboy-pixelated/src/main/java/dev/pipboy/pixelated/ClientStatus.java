package dev.pipboy.pixelated;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.audio.Snd;
import dev.pipboy.pixelated.audio.SoundManager;

/** Ten-tick danger scan with immediate escalation and a one-second de-escalation hold. */
public final class ClientStatus {
    private static volatile int dangerLevel;
    private static int pendingLevel = -1;
    private static int pendingTicks;

    private ClientStatus() {}

    public static int dangerLevel() { return dangerLevel; }

    private static long sessionStart;
    private static double sessionDistance, lastX, lastZ;
    private static boolean haveLast;
    public static long sessionMs() { return sessionStart == 0 ? 0 : System.currentTimeMillis() - sessionStart; }
    public static int sessionBlocks() { return (int) sessionDistance; }

    private static int lastLevel;
    /** Plays the LED cue on a level change. Red beep is opt-in; yellow and green-restore follow the alerts volume. */
    private static void onLevel(int from, int to) {
        PipConfig c = PipConfig.get();
        SoundManager.setAlarmActive(false);
        if (to == 2 && c.ledBeepOnRed) SoundManager.play(Snd.LED_RED);
        else if (to == 1 && from == 0 && c.ledBeepOnYellow) SoundManager.play(Snd.LED_YELLOW);
        else if (to == 0 && from > 0 && c.ledBeepOnYellow) SoundManager.play(Snd.LED_GREEN_RESTORE);
    }

    public static void update(Minecraft client) {
        int before = dangerLevel;
        try { update0(client); } finally { if (dangerLevel != before) { onLevel(before, dangerLevel); lastLevel = dangerLevel; } }
    }

    private static void update0(Minecraft client) {
        LocalPlayer sp = client.player;
        if (sp == null) { sessionStart = 0; sessionDistance = 0; haveLast = false; }
        else {
            if (sessionStart == 0) sessionStart = System.currentTimeMillis();
            if (haveLast) { double d = Math.hypot(sp.getX() - lastX, sp.getZ() - lastZ); if (d < 50) sessionDistance += d; }
            lastX = sp.getX(); lastZ = sp.getZ(); haveLast = true;
        }
        if (!PipConfig.get().dangerLedEnabled) { dangerLevel = 0; pendingLevel = -1; pendingTicks = 0; return; }
        LocalPlayer player = client.player;
        if (player == null || client.level == null) {
            dangerLevel = 0;
            pendingLevel = -1;
            pendingTicks = 0;
            return;
        }

        int candidate = dev.pipboy.pixelated.danger.DangerScan.scan(player, PipConfig.get());

        if (candidate > dangerLevel) {
            dangerLevel = candidate;
            pendingLevel = -1;
            pendingTicks = 0;
        } else if (candidate < dangerLevel) {
            if (pendingLevel != candidate) {
                pendingLevel = candidate;
                pendingTicks = 10;
            } else {
                pendingTicks += 10;
            }
            if (pendingTicks >= 20) {
                dangerLevel = candidate;
                pendingLevel = -1;
                pendingTicks = 0;
            }
        } else {
            pendingLevel = -1;
            pendingTicks = 0;
        }
    }
}