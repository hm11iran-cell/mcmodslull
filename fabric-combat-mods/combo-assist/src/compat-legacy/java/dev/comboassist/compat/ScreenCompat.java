package dev.comboassist.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** legacy group: Minecraft.setScreen(...) */
public final class ScreenCompat {
    private ScreenCompat() {}
    public static void open(Screen s) { Minecraft.getInstance().setScreen(s); }
}
