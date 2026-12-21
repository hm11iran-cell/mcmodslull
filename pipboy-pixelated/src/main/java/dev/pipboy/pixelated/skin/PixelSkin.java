package dev.pipboy.pixelated.skin;

import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.theme.Theme;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * 2D pixel sprite of the player drawn straight from the skin texture: head, body, arms, legs (plus the overlay layer) are
 * blitted as integer-scaled rectangles, so there is no pixel readback, no frame atlas and no cost when not drawn.
 * Modern 64x64 layout; slim arms are 3 px wide. Animations move whole parts in whole skin pixels.
 */
public final class PixelSkin {
    private PixelSkin() {}
    public static final int W = 16, H = 32;                       // sprite size in skin pixels
    public static final String[] ANIMS = {"AUTO", "IDLE", "WALK", "RUN", "SNEAK", "SWIM", "WAVE", "HOP", "BOUNCE"};
    /** Rows the sprite can rise above its resting top while hopping; callers reserve this much space above it. */
    public static final int HEADROOM = 5;

    public static int scale() { return 2 + Math.max(0, Math.min(2, PipConfig.get().skinScale)); }   // 2,3,4 virtual px per skin px

    private enum Anim { IDLE, WALK, RUN, SNEAK, SWIM, WAVE, HOP, BOUNCE }

    private static Anim detect(LocalPlayer p) {
        PipConfig cfg = PipConfig.get();
        int mode = cfg.skinAnim;
        if (mode > 0) { Anim a = Anim.values()[Math.min(mode, Anim.values().length) - 1]; return cfg.reducedMotion && (a == Anim.HOP || a == Anim.BOUNCE) ? Anim.IDLE : a; }
        if (p.isSwimming() || p.isUnderWater()) return Anim.SWIM;
        if (p.isCrouching()) return Anim.SNEAK;
        if (!cfg.reducedMotion) {
            if (p.isPassenger()) return Anim.BOUNCE;                                   // riding: gentle bounce
            if (!p.onGround() && !p.isFallFlying() && !p.onClimbable()) {
                // hovering in creative flight bounces lightly; real jumps and falls use the hop
                return p.getAbilities().flying && Math.abs(p.getDeltaMovement().y) < 0.02 ? Anim.BOUNCE : Anim.HOP;
            }
        }
        double sp = Math.sqrt(p.getDeltaMovement().x * p.getDeltaMovement().x + p.getDeltaMovement().z * p.getDeltaMovement().z);
        if (sp > 0.05) return p.isSprinting() ? Anim.RUN : Anim.WALK;
        return Anim.IDLE;
    }

    private static int lift(int phase) { return phase == 1 ? 1 : 0; }

    /** Draws the sprite with its top-centre at (cx, top). Returns the pixel bounds {x, y, w, h}. */
    public static int[] draw(Canvas c, LocalPlayer p, int cx, int top, long now) {
        PipConfig cfg = PipConfig.get();
        int k = scale();
        int x0 = cx - W * k / 2;
        Identifier tex = SkinTex.texture(p);
        if (tex == null) { c.textCentered("SKIN UNAVAILABLE", cx, top + H * k / 2, Theme.C2); return new int[]{x0, top, W * k, H * k}; }
        boolean slim = SkinTex.slim(p);
        int fps = Math.max(2, Math.min(24, cfg.skinFps));
        int f = (int) (now * fps / 1000L), ph = f & 3;
        Anim a = detect(p);

        double speed = Math.max(0.25, Math.min(3.0, cfg.skinFps / 8.0));      // 8 fps = the speed the examples were recorded at
        int hx = 0, hy = 0, bx = 0, by = 0, rax = 0, ray = 0, lax = 0, lay = 0, rlx = 0, rly = 0, llx = 0, lly = 0, sy = 0;
        int lift = 0, stretch = 0;     // whole-figure lift and head/torso stretch from SkinMotion
        switch (a) {
            case IDLE -> { SkinMotion.Kind m = SkinMotion.Kind.BREATHE; stretch = m.stretch[m.frameAt(now, speed)]; }
            case WALK -> { rly = -lift(ph); lly = -lift((ph + 2) & 3); ray = lift((ph + 2) & 3); lay = lift(ph); }
            case RUN -> { rly = -2 * lift(ph); lly = -2 * lift((ph + 2) & 3); ray = 2 * lift((ph + 2) & 3); lay = 2 * lift(ph); hx = bx = 1; }
            case SNEAK -> { hx = 1; hy = 1; by = 1; ray = lay = 1; rlx = llx = -1; }
            case SWIM -> { sy = 4; if (ph < 2) ray = -5; else lay = -5; rly = -lift(ph); lly = -lift((ph + 2) & 3); }
            case WAVE -> {
                SkinMotion.Kind fl = SkinMotion.Kind.HAND_FLAP, br = SkinMotion.Kind.BREATHE;
                ray = -8; rax = -1 + fl.flap[fl.frameAt(now, speed)] * 2; stretch = br.stretch[br.frameAt(now, speed)];
            }
            case HOP -> { SkinMotion.Kind m = SkinMotion.Kind.HOP; int i = m.frameAt(now, speed); lift = m.lift[i]; stretch = m.stretch[i]; }
            case BOUNCE -> { SkinMotion.Kind m = SkinMotion.Kind.BOUNCE; lift = m.lift[m.frameAt(now, speed)]; }
        }
        // lift raises everything (legs included); stretch moves only head, torso and arms, so the legs stay planted
        int up = lift + stretch;
        hy -= up; by -= up; rly -= lift; lly -= lift;     // arms are drawn at 8 + ray + by, so they follow the torso automatically
        int argb = cfg.skinPalette == 1 ? Theme.HI : 0xFFFFFFFF;
        int y0 = top + sy * k;
        int armW = slim ? 3 : 4;
        if (sy == 0 && cfg.skinShadow) {                                  // ground shadow, shrinking while airborne
            int sc = (Theme.C1 & 0xFFFFFF) | 0xB0000000;
            int w1 = SkinMotion.shadowTop(lift), w2 = SkinMotion.shadowBottom(lift);
            c.fill(x0 + (W - w1) * k / 2, y0 + 32 * k, w1 * k, k, sc);
            c.fill(x0 + (W - w2) * k / 2, y0 + 33 * k, w2 * k, k, sc);
        }
        // parts in sprite space: head, body, right arm (viewer's left), left arm, right leg, left leg
        part(c, tex, k, x0, y0, 4 + hx, hy, 8, 8, 8, 8, 40, 8, argb);
        part(c, tex, k, x0, y0, 4 + bx, 8 + by, 8, 12, 20, 20, 20, 36, argb);
        part(c, tex, k, x0, y0, 4 - armW + rax + bx, 8 + ray + by, armW, 12, 44, 20, 44, 36, argb);
        part(c, tex, k, x0, y0, 12 + lax + bx, 8 + lay + by, armW, 12, 36, 52, 52, 52, argb);
        part(c, tex, k, x0, y0, 4 + rlx, 20 + rly, 4, 12, 4, 20, 4, 36, argb);
        part(c, tex, k, x0, y0, 8 + llx, 20 + lly, 4, 12, 20, 52, 4, 52, argb);
        for (int g = 0; g < stretch; g++) {                              // taller than standing: repeat the torso's last pixel row into the gap
            int gy = y0 + (20 - lift - stretch + g) * k;
            c.skin(tex, x0 + (4 + bx) * k, gy, 8 * k, k, 20f, 31f, 8, 1, argb);
            c.skin(tex, x0 + (4 + bx) * k, gy, 8 * k, k, 20f, 47f, 8, 1, argb);
        }
        // blink: copy the skin row above the eyes over the two eye rows for 120 ms every ~3 s
        if (now % 3200 < 120 && a != Anim.SWIM) {
            c.skin(tex, x0 + (4 + hx) * k, y0 + (hy + 4) * k, 8 * k, 2 * k, 8f, 12f, 8, 1, argb);
        }
        // armor: tinted slab with outline over the covered parts
        if (cfg.skinArmor) {
            armor(c, p, EquipmentSlot.HEAD, x0 + (4 + hx) * k, y0 + hy * k, 8 * k, 8 * k);
            armor(c, p, EquipmentSlot.CHEST, x0 + (4 + bx) * k, y0 + (8 + by) * k, 8 * k, 12 * k);
            armor(c, p, EquipmentSlot.LEGS, x0 + 4 * k, y0 + (20 + rly) * k, 8 * k, 6 * k);
            armor(c, p, EquipmentSlot.FEET, x0 + 4 * k, y0 + (26 + rly) * k, 8 * k, 6 * k);
        }
        if (cfg.skinHeld && !p.getMainHandItem().isEmpty()) c.item(p.getMainHandItem(), x0 + (4 - armW + rax) * k - 14, y0 + (18 + ray + by) * k - 8, "");
        if (cfg.skinGlow) {                                               // glow outline around the silhouette block
            int gc = (Theme.C3 & 0xFFFFFF) | 0x66000000;
            c.outline(x0 + (4 - armW) * k - 1, y0 - 1, (8 + 2 * armW) * k + 2, H * k + 2, gc);
        }
        if (cfg.skinScanlines) for (int yy = y0; yy < y0 + H * k; yy += 2) c.fill(x0, yy, W * k, 1, 0x40000000);
        return new int[]{x0, top, W * k, (H + sy) * k};
    }

    private static void part(Canvas c, Identifier tex, int k, int x0, int y0, int sx, int sy, int w, int h, int u, int v, int ou, int ov, int argb) {
        int dx = x0 + sx * k, dy = y0 + sy * k;
        c.skin(tex, dx, dy, w * k, h * k, u, v, w, h, argb);
        c.skin(tex, dx, dy, w * k, h * k, ou, ov, w, h, argb);
    }

    private static void armor(Canvas c, LocalPlayer p, EquipmentSlot s, int x, int y, int w, int h) {
        if (p.getItemBySlot(s).isEmpty()) return;
        c.fill(x, y, w, h, 0x40000000 | (Theme.HI & 0xFFFFFF));
        c.outline(x, y, w, h, 0xA0000000 | (Theme.HI & 0xFFFFFF));
    }
}
