package dev.pipboy.pixelated;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.screen.PipBoyScreen;
import dev.pipboy.pixelated.theme.Theme;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Client-only entrypoint. Stage 1: registers the open key and opens the Pip-Boy shell. Ticks exit immediately when idle. */
@Environment(EnvType.CLIENT)
public final class PipBoyPixelatedClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(Theme.MOD_ID, "main"));
    private static KeyMapping openKey;

    @Override
    public void onInitializeClient() {
        PipConfig.loadAsync();
        openKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.pipboy_pixelated.open", InputConstants.Type.KEYSYM, InputConstants.KEY_P, CATEGORY));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            // cheap early exit: no work unless the key was pressed
            while (openKey.consumeClick()) {
                if (mc.screen == null) mc.setScreenAndShow(new PipBoyScreen());
            }
        });
    }
}
