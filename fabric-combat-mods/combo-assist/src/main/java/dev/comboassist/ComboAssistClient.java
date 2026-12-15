package dev.comboassist;

import net.fabricmc.api.ClientModInitializer;

/** Nothing visual, no keybinds. All behaviour lives in MinecraftMixin + ComboBuffer. */
public final class ComboAssistClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ComboConfig.load();
        System.out.println("[comboassist] loaded (click buffering " + (ComboConfig.INSTANCE.enabled ? "on" : "off") + ")");
    }
}
