package dev.hungertags;

import dev.hungertags.compat.HudCompat;
import dev.hungertags.mixin.CameraAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Draws what the server sent. Nothing here is guessed: every number (food, saturation, lunge level,
 * lunge cost, lunges left) is computed by the server from the player's real state.
 */
public final class HungerTagsClient implements ClientModInitializer {
    private static volatile Map<UUID, SyncPayload.Entry> ENTRIES = Map.of();
    private static boolean broken;

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(SyncPayload.TYPE, (payload, ctx) -> {
            Map<UUID, SyncPayload.Entry> m = new HashMap<>();
            for (SyncPayload.Entry e : payload.entries()) m.put(e.id(), e);
            ENTRIES = m;   // the payload is the full current set, so players who left view vanish at once
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ENTRIES = Map.of());

        HudCompat.register(Identifier.fromNamespaceAndPath("hungertags", "tags"), HungerTagsClient::render);
    }

    static void render(Canvas c) {
        if (broken) return;
        try { renderInner(c); }
        catch (Throwable t) {
            broken = true;   // a Minecraft version moved something: stop drawing instead of crashing
            System.err.println("[hungertags] tag rendering disabled: " + t);
        }
    }

    private static void renderInner(Canvas c) {
        HungerConfig cfg = HungerConfig.INSTANCE;
        Minecraft mc = Minecraft.getInstance();
        if (!cfg.enabled || mc.player == null || mc.level == null || mc.options.hideGui) return;
        if (!cfg.showHunger && !cfg.showSaturation) return;
        Map<UUID, SyncPayload.Entry> entries = ENTRIES;
        if (entries.isEmpty()) return;

        Camera cam = mc.gameRenderer.getMainCamera();
        CameraAccessor acc = (CameraAccessor) cam;
        Vec3 cp = acc.hungertags$position();
        Quaternionf rot = acc.hungertags$rotation();
        Vector3f fwd = new Vector3f(0, 0, 1).rotate(rot);
        Vector3f left = new Vector3f(1, 0, 0).rotate(rot);
        Vector3f up = new Vector3f(0, 1, 0).rotate(rot);

        int w = c.guiWidth(), h = c.guiHeight();
        double tanHalf = Math.tan(Math.toRadians(mc.options.fov().get()) / 2.0);
        double aspect = (double) w / h;
        float pt = c.partialTick();

        for (AbstractClientPlayer p : mc.level.players()) {
            boolean self = p == mc.player;
            if (self && !cfg.showOwn) continue;
            SyncPayload.Entry e = entries.get(p.getUUID());
            if (e == null) continue;
            if (!self && (p.isInvisibleTo(mc.player) || p.isSpectator())) continue;
            if (cfg.hideWhenSneaking && p.isShiftKeyDown()) continue;
            if (mc.player.distanceTo(p) > cfg.maxDistance) continue;
            if (!self && cfg.requireLineOfSight && !mc.player.hasLineOfSight(p)) continue;

            Vec3 head = p.getPosition(pt).add(0, p.getBbHeight() + 0.55, 0);
            Vec3 rel = head.subtract(cp);
            double f = rel.x * fwd.x() + rel.y * fwd.y() + rel.z * fwd.z();
            if (f < 0.1) continue;
            double l = rel.x * left.x() + rel.y * left.y() + rel.z * left.z();
            double u = rel.x * up.x() + rel.y * up.y() + rel.z * up.z();
            int sx = (int) (w / 2.0 - (l / f) / (tanHalf * aspect) * (w / 2.0));
            int sy = (int) (h / 2.0 - (u / f) / tanHalf * (h / 2.0)) - cfg.yOffset;

            draw(c, cfg, sx, sy, e);
        }
    }

    private static void draw(Canvas c, HungerConfig cfg, int cx, int bottom, SyncPayload.Entry e) {
        double s = cfg.scalePercent / 100.0;
        boolean bars = cfg.style != HungerConfig.Style.NUMBERS;
        boolean nums = cfg.style != HungerConfig.Style.BARS;
        int bw = (int) (44 * s), bh = Math.max(4, (int) (5 * s));
        int x0 = cx - bw / 2;

        boolean lungeKnown = cfg.showLungeCount && cfg.showSaturation && e.lunges() >= 0;

        StringBuilder sb = new StringBuilder();
        if (nums && cfg.showHunger) sb.append(e.food()).append(" food");
        if (nums && cfg.showSaturation) sb.append(sb.length() > 0 ? "  " : "").append(String.format(Locale.ROOT, "%.1f sat", e.saturation()));
        if (lungeKnown) sb.append(sb.length() > 0 ? "  " : "")
                .append(e.lunges() >= 99 ? "99+" : String.valueOf(e.lunges()))
                .append(e.lunges() == 1 ? " lunge" : " lunges").append(" (L").append(e.lungeLevel()).append(")");
        String text = sb.toString();

        int total = 0;
        if (bars && cfg.showHunger) total += bh + 3;
        if (bars && cfg.showSaturation) total += bh + 3;
        if (!text.isEmpty()) total += 10;
        int y = bottom - total;

        if (bars && cfg.showHunger) {
            c.fill(x0 - 1, y - 1, x0 + bw + 1, y + bh + 1, 0xAA000000);
            c.fill(x0, y, x0 + (int) (bw * Math.min(1f, e.food() / 20f)), y + bh, 0xFFD2812D);
            y += bh + 3;
        }
        if (bars && cfg.showSaturation) {
            c.fill(x0 - 1, y - 1, x0 + bw + 1, y + bh + 1, 0xAA000000);
            c.fill(x0, y, x0 + (int) (bw * Math.min(1f, e.saturation() / 20f)), y + bh, 0xFFF5D400);
            if (e.lungeCost() > 0) {   // each segment = what ONE lunge costs, so the bar reads in lunges
                for (int k = e.lungeCost(); k < 20; k += e.lungeCost()) {
                    int dx = x0 + (int) (bw * (k / 20.0));
                    c.fill(dx, y, dx + 1, y + bh, 0xFF000000);
                }
            }
            y += bh + 3;
        }
        if (!text.isEmpty()) {
            int color = lungeKnown && e.lunges() == 0 ? 0xFFFF5555 : 0xFFFFFFFF;
            c.text(text, cx - c.width(text) / 2, y, color);
        }
    }
}
