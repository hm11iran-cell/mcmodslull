package dev.lull.attriptomizer.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

public final class ScreenCompat {
    private ScreenCompat() {}
    public static void open(Screen screen) {
        Minecraft.getInstance().setScreenAndShow(screen);
    }
}