package dev.pipboy.pixelated.skin;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;

import java.lang.reflect.Method;

/** Finds the player's skin texture id and arm model without depending on the exact PlayerSkin accessor names. */
public final class SkinTex {
    private SkinTex() {}

    /** @return the 64x64 skin texture id, or null if it cannot be resolved (caller shows a placeholder). */
    public static Identifier texture(LocalPlayer p) {
        try {
            Object skin = p.getSkin();
            for (String n : new String[]{"body", "texture"}) {
                Object o = call(skin, n);
                if (o instanceof Identifier id) return id;
                if (o != null) for (String m : new String[]{"texturePath", "id", "texture"}) {
                    Object v = call(o, m);
                    if (v instanceof Identifier id) return id;
                }
            }
        } catch (RuntimeException ignored) { }
        return null;
    }

    public static boolean slim(LocalPlayer p) {
        try { Object m = call(p.getSkin(), "model"); return m != null && m.toString().toUpperCase(java.util.Locale.ROOT).contains("SLIM"); }
        catch (RuntimeException e) { return false; }
    }

    private static Object call(Object o, String name) {
        try { Method m = o.getClass().getMethod(name); m.setAccessible(true); return m.invoke(o); }
        catch (ReflectiveOperationException | RuntimeException e) { return null; }
    }
}
