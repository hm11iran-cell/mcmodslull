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
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import dev.pipboy.pixelated.mc.ItemIndex;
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
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> ItemIndex.start());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> { dev.pipboy.pixelated.peek.PeekHud.reset(); ItemIndex.release(); dev.pipboy.pixelated.audio.SoundManager.stopAll(); dev.pipboy.pixelated.radio.RadioPlayer.stop(); dev.pipboy.pixelated.radio.CoverCache.clear(); dev.pipboy.pixelated.page.MapPage.releaseTexture(); });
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

        registerVanillaHudHider();
        registerInventoryPanel();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (++statusTicks >= (PipConfig.get().performanceMode ? 20 : 10)) { statusTicks = 0; ClientStatus.update(mc); }
            if (mc.player == null) WristAnimation.reset();
            else WristAnimation.tick();
            dev.pipboy.pixelated.radio.RadioPlayer.tick();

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

    /** Hold-to-peek device preview; the work lives in {@link dev.pipboy.pixelated.peek.PeekHud}. */
    private static void renderPeekPreview(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) { dev.pipboy.pixelated.peek.PeekHud.reset(); return; }
        int guiW = mc.getWindow().getGuiScaledWidth();
        int guiH = mc.getWindow().getGuiScaledHeight();
        if (mc.screen == null && PipConfig.get().showDeviceOnArm && PipConfig.get().showDeviceFirstPerson
                && WristAnimation.isTransitioning()) {
            WristDeviceOverlay.render(graphics, guiW, guiH, WristAnimation.progress());
            dev.pipboy.pixelated.peek.PeekHud.state().reset();
            return;
        }
        dev.pipboy.pixelated.peek.PeekHud.render(graphics, peekKey != null && peekKey.isDown());
    }

    /** Wraps every vanilla HUD element so it is skipped while the peek asks for the F1 state (our own element is not wrapped). */
    private static void registerVanillaHudHider() {
        try {
            for (java.lang.reflect.Field f : VanillaHudElements.class.getDeclaredFields()) {
                if (f.getType() != Identifier.class || !java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                Identifier id = (Identifier) f.get(null);
                HudElementRegistry.replaceElement(id, prev -> (g, dt) -> { if (!dev.pipboy.pixelated.peek.PeekHud.hidingVanilla()) prev.render(g, dt); });
            }
        } catch (Throwable t) {
            System.err.println("[pipboy_pixelated] F1-style HUD hiding unavailable: " + t);
        }
    }

    /** Attaches the compact device panel to the survival and creative inventory screens only. */
    private static void registerInventoryPanel() {
        try {
            net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
                if (!(screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen
                        || screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen)) return;
                dev.pipboy.pixelated.mini.MiniPanel.attach(screen);
                net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterRender(screen).register((s, g, mx, my, dt) -> dev.pipboy.pixelated.mini.MiniPanel.render(g, mx, my));
                net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> !dev.pipboy.pixelated.mini.MiniPanel.click(event.x(), event.y(), event.button()));
                net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, hs, vs) -> !dev.pipboy.pixelated.mini.MiniPanel.scroll(mx, my, vs));
                net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.remove(screen).register(s -> dev.pipboy.pixelated.mini.MiniPanel.detach());
            });
        } catch (Throwable t) {
            System.err.println("[pipboy_pixelated] inventory panel unavailable: " + t);
        }
    }
}
