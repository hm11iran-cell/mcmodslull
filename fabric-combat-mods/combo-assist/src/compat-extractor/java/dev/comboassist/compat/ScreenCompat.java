package dev.comboassist.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** extractor group: Minecraft.setScreenAndShow(...) */
public final class ScreenCompat {
    private ScreenCompat() {}
    public static void open(Screen s) { Minecraft.getInstance().setScreenAndShow(s); }
}
