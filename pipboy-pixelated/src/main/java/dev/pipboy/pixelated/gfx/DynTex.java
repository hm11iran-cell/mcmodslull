package dev.pipboy.pixelated.gfx;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Constructor;

/**
 * Registers a java.awt image as a dynamic GUI texture. The image goes through PNG bytes and NativeImage.read so the
 * channel order of NativeImage never matters. Must be called on the render thread. Constructor differences between
 * game versions are handled by reflection; failures throw so callers can fall back.
 */
public final class DynTex {
    private DynTex() {}

    public static void register(Identifier id, BufferedImage img) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        if (!ImageIO.write(img, "png", bo)) throw new IOException("png encoder missing");
        NativeImage ni = NativeImage.read(new ByteArrayInputStream(bo.toByteArray()));
        Class<?> cls = Class.forName("net.minecraft.client.renderer.texture.DynamicTexture");
        Object tex = null;
        for (Constructor<?> k : cls.getConstructors()) {
            Class<?>[] p = k.getParameterTypes();
            if (p.length == 1 && p[0] == NativeImage.class) { tex = k.newInstance(ni); break; }
            if (p.length == 2 && java.util.function.Supplier.class.isAssignableFrom(p[0]) && p[1] == NativeImage.class) {
                final String label = id.toString();
                tex = k.newInstance((java.util.function.Supplier<String>) () -> label, ni); break;
            }
        }
        if (tex == null) throw new NoSuchMethodException("DynamicTexture(NativeImage) not found");
        Minecraft.getInstance().getTextureManager().register(id, (AbstractTexture) tex);
    }

    public static void release(Identifier id) {
        try { Minecraft.getInstance().getTextureManager().release(id); } catch (RuntimeException ignored) { }
    }
}
