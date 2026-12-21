package dev.pipboy.pixelated.page;

import dev.pipboy.pixelated.ClientStatus;
import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.gfx.UiSounds;
import dev.pipboy.pixelated.skin.PixelSkin;
import dev.pipboy.pixelated.theme.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/** STAT tab: STATUS (bars, animated pixel skin, callouts), EFFECTS and STATS. Reads only cached client state. */
public final class StatPage extends Page {
    private static final String[] SUBS = {"STATUS", "EFFECTS", "STATS"};
    private int sub;

    private static String cut(String s, int n) { return s.length() > n ? s.substring(0, n - 2) + ".." : s; }

    @Override
    public void render(Canvas c, int mx, int my) {
        LocalPlayer p = Minecraft.getInstance().player;
        PixelFrame.panel(c, x + 4, y + 2, w - 8, h - 6, true);
        for (int i = 0; i < 3; i++) {
            int bx = x + 10 + i * 64; boolean on = i == sub, hot = mx >= bx && mx < bx + 60 && my >= y + 6 && my < y + 20;
            c.fill(bx, y + 6, 60, 14, on ? Theme.C1 : hot ? Theme.C0 : Theme.BG); c.outline(bx, y + 6, 60, 14, on ? Theme.C3 : Theme.C1);
            c.text(SUBS[i], bx + 30 - SUBS[i].length() * 3, y + 9, on ? Theme.HI : Theme.C3);
        }
        if (p == null) { c.textCentered("NO SIGNAL - JOIN A WORLD", x + w / 2, y + 120, Theme.C2); return; }
        switch (sub) { case 0 -> status(c, p); case 1 -> effects(c, p); default -> stats(c, p); }
    }

    private void status(Canvas c, LocalPlayer p) {
        long now = System.currentTimeMillis();
        // ---- left: vitals ----
        int lx = x + 10, ly = y + 26;
        float hp = Math.max(0, p.getHealth());
        c.text("HEALTH " + Math.round(hp) + "/" + Math.round(p.getMaxHealth()), lx, ly, Theme.C3);
        hearts(c, lx, ly + 11, Math.round(hp), Theme.WARN);
        int food = p.getFoodData().getFoodLevel();
        c.text("HUNGER " + food + "/20", lx, ly + 26, Theme.C3);
        hearts(c, lx, ly + 37, food, Theme.AMBER_CAUTION);
        c.text("SAT " + String.format(Locale.ROOT, "%.1f", p.getFoodData().getSaturationLevel()) + "   AIR " + Math.max(0, p.getAirSupply() / 20) + "s", lx, ly + 54, Theme.C2);
        c.text("XP LEVEL " + p.experienceLevel, lx, ly + 68, Theme.C3);
        c.fill(lx, ly + 80, 130, 5, Theme.C0); c.fill(lx, ly + 80, Math.round(130 * p.experienceProgress), 5, Theme.HI);
        c.text("ARMOR", lx, ly + 94, Theme.HI);
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        int thr = 15;
        for (int i = 0; i < 4; i++) {
            ItemStack a = p.getItemBySlot(slots[i]); int yy = ly + 108 + i * 24;
            if (a.isEmpty()) { c.text("- EMPTY -", lx, yy, Theme.C1); continue; }
            c.text(cut(a.getHoverName().getString(), 20), lx, yy, Theme.C3);
            if (a.isDamageableItem()) {
                int max = Math.max(1, a.getMaxDamage()), left = Math.max(0, max - a.getDamageValue()), pct = left * 100 / max;
                c.fill(lx, yy + 11, 130, 4, Theme.C0); c.fill(lx, yy + 11, 130 * left / max, 4, pct < thr ? Theme.WARN : Theme.C3);
                if (pct < thr) c.text("!", lx + 134, yy + 9, Theme.WARN);
            }
        }
        // ---- center: pixel skin ----
        int cx = x + w / 2, k = PixelSkin.scale(), hr = PixelSkin.HEADROOM * k;   // room above the sprite for the hop
        PixelFrame.panel(c, cx - 78, y + 24, 156, 34 * k + 8 + hr, false);
        PixelSkin.draw(c, p, cx, y + 28 + hr, now);
        c.textCentered(p.getName().getString().toUpperCase(Locale.ROOT), cx, y + 30 + 34 * k + hr, Theme.C3);
        c.textCentered("ANIM: " + PixelSkin.ANIMS[PipConfig.get().skinAnim] + "  (CLICK)", cx, y + 42 + 34 * k + hr, Theme.C1);
        // ---- right: callouts ----
        int rx = x + 330, ry = y + 26;
        BlockPos pos = p.blockPosition();
        long t = p.level().getDefaultClockTime();
        int hour = (int) ((t / 1000 + 6) % 24), min = (int) ((t % 1000) * 60 / 1000);
        callout(c, rx, ry, "TIME", String.format("DAY %d  %02d:%02d", t / 24000L + 1, hour, min));
        String biome = "UNKNOWN";
        try { biome = p.level().getBiome(pos).getRegisteredName().replace("minecraft:", "").replace('_', ' ').toUpperCase(Locale.ROOT); } catch (RuntimeException ignored) { }
        callout(c, rx, ry + 28, "BIOME", cut(biome, 20));
        callout(c, rx, ry + 56, "WEATHER", p.level().isThundering() ? "THUNDER" : p.level().isRaining() ? "RAIN" : "CLEAR");
        callout(c, rx, ry + 84, "POSITION", (int) p.getX() + " " + (int) p.getY() + " " + (int) p.getZ() + "  " + facing(p.getYRot()));
        int light = 0; try { light = p.level().getMaxLocalRawBrightness(pos); } catch (RuntimeException ignored) { }
        callout(c, rx, ry + 112, "LIGHT", light + (light < 8 ? "  (MOBS CAN SPAWN)" : ""));
        ItemStack held = p.getMainHandItem();
        callout(c, rx, ry + 140, "HELD", held.isEmpty() ? "EMPTY HAND" : cut(held.getHoverName().getString(), 20));
        callout(c, rx, ry + 168, "DANGER", dev.pipboy.pixelated.danger.LedStyle.reason());
        long s = ClientStatus.sessionMs() / 1000;
        callout(c, rx, ry + 196, "SESSION", String.format("%d:%02d:%02d  %dM", s / 3600, s / 60 % 60, s % 60, ClientStatus.sessionBlocks()));
    }

    private void callout(Canvas c, int cx, int cy, String label, String value) {
        c.fill(cx - 4, cy, 2, 22, Theme.C2);
        c.text(label, cx, cy, Theme.C2); c.text(value, cx, cy + 11, Theme.C3);
    }

    private void hearts(Canvas c, int bx, int by, int val, int col) {
        for (int i = 0; i < 10; i++) {
            int fill = Math.max(0, Math.min(2, val - i * 2));
            c.fill(bx + i * 13, by, 11, 7, Theme.C0);
            if (fill > 0) c.fill(bx + i * 13, by, fill == 2 ? 11 : 5, 7, col);
        }
    }

    private void effects(Canvas c, LocalPlayer p) {
        var list = p.getActiveEffects();
        c.text("ACTIVE EFFECTS  " + list.size(), x + 14, y + 28, Theme.HI);
        if (list.isEmpty()) { c.text("NONE", x + 14, y + 48, Theme.C1); return; }
        int i = 0;
        for (MobEffectInstance e : list) {
            if (i >= 14) break;
            int yy = y + 46 + i * 15;
            String name = e.getEffect().value().getDisplayName().getString();
            int sec = e.isInfiniteDuration() ? -1 : e.getDuration() / 20;
            c.fill(x + 14, yy, 8, 8, 0xFF000000 | e.getEffect().value().getColor());
            c.text(cut(name, 26) + " " + roman(e.getAmplifier() + 1), x + 28, yy, Theme.C3);
            c.text(sec < 0 ? "INF" : sec / 60 + ":" + String.format("%02d", sec % 60), x + 400, yy, sec >= 0 && sec < 10 ? Theme.WARN : Theme.C2);
            i++;
        }
    }

    private void stats(Canvas c, LocalPlayer p) {
        c.text("STATISTICS (AS SENT BY THE SERVER)", x + 14, y + 28, Theme.HI);
        String[] names = {"PLAY TIME", "DEATHS", "MOB KILLS", "JUMPS", "DAMAGE DEALT", "DAMAGE TAKEN", "DISTANCE WALKED (M)", "DISTANCE SPRINTED (M)"};
        var ids = new net.minecraft.resources.Identifier[]{Stats.PLAY_TIME, Stats.DEATHS, Stats.MOB_KILLS, Stats.JUMP, Stats.DAMAGE_DEALT, Stats.DAMAGE_TAKEN, Stats.WALK_ONE_CM, Stats.SPRINT_ONE_CM};
        for (int i = 0; i < names.length; i++) {
            int v = 0;
            try { v = p.getStats().getValue(Stats.CUSTOM.get(ids[i])); } catch (RuntimeException ignored) { }
            String val = i == 0 ? v / 72000 + "H " + v / 1200 % 60 + "M" : (i >= 6 ? v / 100 : i >= 4 ? v / 10 : v) + "";
            c.text(names[i], x + 14, y + 48 + i * 16, Theme.C2); c.text(val, x + 230, y + 48 + i * 16, Theme.C3);
        }
        c.text("Values show 0 until the server has sent statistics.", x + 14, y + 190, Theme.C1);
    }

    private static String roman(int n) { return n <= 10 ? new String[]{"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"}[n] : String.valueOf(n); }

    private String facing(float yaw) {
        return switch (Math.floorMod(Math.round(yaw / 90f), 4)) { case 0 -> "S"; case 1 -> "W"; case 2 -> "N"; default -> "E"; };
    }

    @Override
    public boolean mouseClicked(int mx, int my, int b) {
        for (int i = 0; i < 3; i++) if (mx >= x + 10 + i * 64 && mx < x + 70 + i * 64 && my >= y + 6 && my < y + 20) { sub = i; UiSounds.selectTick(); return true; }
        if (sub == 0 && b == 0 && mx > x + 160 && mx < x + 320 && my > y + 150) {
            PipConfig cfg = PipConfig.get(); cfg.skinAnim = (cfg.skinAnim + 1) % PixelSkin.ANIMS.length; PipConfig.markDirty(); UiSounds.selectTick(); return true;
        }
        return false;
    }
}
