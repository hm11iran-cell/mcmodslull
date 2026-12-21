package dev.pipboy.pixelated.render;

import dev.pipboy.pixelated.color.PipColors;
import dev.pipboy.pixelated.config.PipConfig;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;

/**
 * Builds the user-colored wrist texture. The base PNG is recolored on the CPU with javax.imageio (so channel order of
 * NativeImage never matters), re-encoded to PNG and loaded with {@code NativeImage.read}. The result is registered as a
 * dynamic texture; if any step fails (API mismatch) it logs once and the untinted base texture is used.
 *
 * Regions (texture pixels): glow rect x32..55,y0..5 = screen/LED (glow color); (0,48,24x12) strap patch and
 * the existing strap area = secondary; brass/dark/slat/button patches (x>=24,y>=36 and (0,60)) are left as drawn;
 * everything else = primary.
 */
public final class WristTexture {
    public static final Identifier BASE = Identifier.fromNamespaceAndPath("pipboy_pixelated", "textures/entity/wrist_device.png");
    private static final Identifier DYN = Identifier.fromNamespaceAndPath("pipboy_pixelated", "dynamic/wrist_device_tinted");
    private static boolean dirty = true, failed, warned;
    private static int key;

    private WristTexture() {}

    public static void invalidate() { dirty = true; }

    /** Texture to render with this frame. */
    public static Identifier current() {
        if (failed) return BASE;
        PipConfig c = PipConfig.get();
        int k = (c.primaryColor * 31 + c.secondaryColor) * 31 + c.glowColor + c.weathering * 7919 + (c.customGlow ? 1 : 0);
        if (!dirty && k == key) return DYN;
        try {
            build(c);
            key = k; dirty = false;
            return DYN;
        } catch (Throwable t) {
            failed = true;
            if (!warned) { warned = true; System.err.println("[pipboy_pixelated] wrist tint unavailable, using base texture: " + t); }
            return BASE;
        }
    }

    private static void build(PipConfig c) throws Exception {
        BufferedImage img;
        try (InputStream in = WristTexture.class.getResourceAsStream("/assets/pipboy_pixelated/textures/entity/wrist_device.png")) {
            img = ImageIO.read(in);
        }
        int glow = c.customGlow ? c.glowColor : 0x3FBF5C;
        for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) {
            int p = img.getRGB(x, y);
            int a = p >>> 24;
            if (a == 0) continue;
            int rgb = p & 0xFFFFFF;
            int out = recolor(x, y, rgb, c, glow);
            img.setRGB(x, y, (a << 24) | out);
        }
        dev.pipboy.pixelated.gfx.DynTex.register(DYN, img);
    }

    static int recolor(int x, int y, int rgb, PipConfig c, int glow) {
        if (x >= 32 && x < 56 && y < 6) return PipColors.tintPixel(rgb, glow) == 0 ? rgb : PipColors.tintPixel(rgb, glow);   // emissive area
        boolean brass = x >= 24 && x < 48 && y >= 36 && y < 48;
        boolean fixed = brass || (x >= 24 && y >= 48) || (x < 24 && y >= 60);
        if (fixed) return PipColors.weather(rgb, c.weathering, x, y);
        boolean strap = x < 24 && y >= 48 && y < 60;
        int base = PipColors.tintPixel(rgb, strap ? c.secondaryColor : c.primaryColor);
        return PipColors.weather(base, c.weathering, x, y);
    }
}
