package dev.pipboy.pixelated;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.ClientStatus;
import dev.pipboy.pixelated.WristAnimation;
import dev.pipboy.pixelated.gfx.TextCache;
import dev.pipboy.pixelated.render.WristDeviceLayer;
import dev.pipboy.pixelated.render.WristDeviceOverlay;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.lwjgl.glfw.GLFW;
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

/** Client-only entrypoint. Registers the full-screen and hold-to-peek controls plus lightweight client status scans. */
@Environment(EnvType.CLIENT)
public final class PipBoyPixelatedClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(Theme.MOD_ID, "main"));
    private static KeyMapping openKey;
    private static KeyMapping peekKey;
    private static int statusTicks;
    private static float peekProgress;
    private static long lastHudMs;

    @Override
    public void onInitializeClient() {
        PipConfig.loadAsync();
        openKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.pipboy_pixelated.open", InputConstants.Type.KEYSYM, InputConstants.KEY_P, CATEGORY));
        peekKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.pipboy_pixelated.peek", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, CATEGORY));
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((entityType, entityRenderer, registrationHelper, context) -> {
            if (entityRenderer instanceof AvatarRenderer<?> avatarRenderer) {
                registrationHelper.register(new WristDeviceLayer(avatarRenderer));
            }
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(Theme.MOD_ID, "peek_preview"),
                PipBoyPixelatedClient::renderPeekPreview);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (++statusTicks >= (PipConfig.get().performanceMode ? 20 : 10)) { statusTicks = 0; ClientStatus.update(mc); }
            if (mc.player == null) WristAnimation.reset();
            else WristAnimation.tick();

            while (openKey.consumeClick()) {
                if (mc.screen == null && mc.player != null) {
                    if (PipConfig.get().showDeviceOnArm
                            && (PipConfig.get().showDeviceFirstPerson || PipConfig.get().showDeviceThirdPerson)) {
                        WristAnimation.beginRaise();
                    }
                    else mc.setScreenAndShow(new PipBoyScreen());
                }
            }
            if (mc.screen == null && mc.player != null && WristAnimation.consumeOpenRequest()) {
                WristAnimation.markUiOpened();
                mc.setScreenAndShow(new PipBoyScreen());
            }
        });
    }

    /** Hold-to-peek device preview. It never captures input and does no drawing work while hidden. */
    private static void renderPeekPreview(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        long elapsed = lastHudMs == 0 ? 0 : Math.min(50, Math.max(0, now - lastHudMs));
        lastHudMs = now;

        if (mc.player == null || mc.level == null) return;
        int guiW = mc.getWindow().getGuiScaledWidth();
        int guiH = mc.getWindow().getGuiScaledHeight();
        if (mc.screen == null && PipConfig.get().showDeviceOnArm && PipConfig.get().showDeviceFirstPerson
                && WristAnimation.isTransitioning()) {
            WristDeviceOverlay.render(graphics, guiW, guiH, WristAnimation.progress());
            peekProgress = 0.0f;
            return;
        }
        if (mc.screen != null) { peekProgress = 0.0f; return; }
        boolean requested = PipConfig.get().peekEnabled && peekKey != null && peekKey.isDown();
        float amount = Math.max(0.0f, Math.min(1.0f, elapsed / 200.0f));
        peekProgress = requested ? Math.min(1.0f, peekProgress + amount) : Math.max(0.0f, peekProgress - amount);
        if (peekProgress <= 0.001f || mc.player == null || mc.screen != null) return;

        float eased = peekProgress * peekProgress * (3.0f - 2.0f * peekProgress);
        int panelW = 174, panelH = 78;
        boolean left = PipConfig.get().peekLeft;
        int x = left ? (int) (-panelW * (1.0f - eased) + 8) : guiW - 8 - (int) (panelW * eased);
        int y = guiH - panelH - 18;

        graphics.fill(x, y, x + panelW, y + panelH, 0xE808140D);
        graphics.fill(x, y, x + panelW, y + 2, Theme.C2);
        graphics.fill(x, y + panelH - 2, x + panelW, y + panelH, Theme.C1);
        graphics.fill(x, y, x + 2, y + panelH, Theme.C1);
        graphics.fill(x + panelW - 2, y, x + panelW, y + panelH, Theme.C1);

        graphics.fill(x + 8, y + 9, x + 28, y + 29, Theme.C0);
        graphics.fill(x + 12, y + 13, x + 24, y + 25, Theme.HI);
        graphics.fill(x + 15, y + 16, x + 18, y + 19, Theme.BG);
        graphics.fill(x + 21, y + 16, x + 24, y + 19, Theme.BG);

        var player = mc.player;
        String owner = player.getName().getString();
        if (owner.length() > 19) owner = owner.substring(0, 16) + "...";
        graphics.text(mc.font, TextCache.get("PIP-BOY // " + owner), x + 36, y + 9, Theme.HI, false);
        graphics.text(mc.font, TextCache.get("HP " + Math.round(player.getHealth()) + "/" + Math.round(player.getMaxHealth())
                + "   FOOD " + player.getFoodData().getFoodLevel()), x + 36, y + 23, Theme.C3, false);
        graphics.text(mc.font, TextCache.get("XYZ " + (int) player.getX() + "  " + (int) player.getY() + "  " + (int) player.getZ()),
                x + 8, y + 43, Theme.C3, false);
        int danger = ClientStatus.dangerLevel();
        int led = danger >= 2 ? Theme.WARN : danger == 1 ? Theme.AMBER_CAUTION : Theme.C3;
        graphics.fill(x + 8, y + 59, x + 14, y + 65, led);
        graphics.text(mc.font, TextCache.get(danger >= 2 ? "DANGER: HIGH" : danger == 1 ? "DANGER: CAUTION" : "SYSTEM: NORMAL"),
                x + 21, y + 58, led, false);
    }
}
