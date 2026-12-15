
package dev.hungertags;

import dev.hungertags.compat.ScreenCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

public final class HungerConfigScreen extends Screen {
    private final Screen parent;
    private int slot;

    public HungerConfigScreen(Screen parent) {
        super(Component.literal("Hunger Tags"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        slot = 0;
        HungerConfig c = HungerConfig.INSTANCE;

        addRenderableWidget(new StringWidget(
                width / 2 - 100,
                8,
                200,
                9,
                getTitle(),
                Minecraft.getInstance().font
        ));

        // client
        toggle("Enabled", () -> c.enabled, v -> c.enabled = v);
        toggle("Show own tag", () -> c.showOwn, v -> c.showOwn = v);
        toggle("Show hunger", () -> c.showHunger, v -> c.showHunger = v);
        toggle("Show saturation", () -> c.showSaturation, v -> c.showSaturation = v);
        toggle("Show lunge count", () -> c.showLungeCount, v -> c.showLungeCount = v);

        Button style = Button.builder(Component.empty(), btn -> {
            c.style = c.style.next();
            btn.setMessage(Component.literal("Style: " + c.style));
        }).bounds(x(), y(), 150, 20).build();

        style.setMessage(Component.literal("Style: " + c.style));
        addRenderableWidget(style);
        slot++;

        toggle("Need line of sight", () -> c.requireLineOfSight, v -> c.requireLineOfSight = v);
        toggle("Hide when sneaking", () -> c.hideWhenSneaking, v -> c.hideWhenSneaking = v);
        step("Max distance", () -> c.maxDistance, v -> c.maxDistance = v, 4, 64, 4);
        step("Scale %", () -> c.scalePercent, v -> c.scalePercent = v, 50, 200, 10);
        step("Y offset", () -> c.yOffset, v -> c.yOffset = v, -20, 40, 2);

        // server (applies to singleplayer/LAN host; a dedicated server uses its own config file)
        toggle("Server: share hunger", () -> c.serverShareHunger, v -> c.serverShareHunger = v);
        toggle("Server: share lunge", () -> c.serverShareLunge, v -> c.serverShareLunge = v);
        toggle("Server: need LOS", () -> c.serverRequireLineOfSight, v -> c.serverRequireLineOfSight = v);
        step("Server: sync ticks", () -> c.serverSyncIntervalTicks, v -> c.serverSyncIntervalTicks = v, 1, 100, 1);
        step("Server: range", () -> c.serverSyncRange, v -> c.serverSyncRange = v, 8, 128, 8);
        step("Lunge cost / level", () -> c.lungeCostPerLevel, v -> c.lungeCostPerLevel = v, 1, 6, 1);
        step("Lunge min food", () -> c.lungeMinFood, v -> c.lungeMinFood = v, 0, 20, 1);

        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(width / 2 - 100, height - 24, 200, 20)
                .build());
    }

    private int x() {
        return width / 2 + (slot % 2 == 0 ? -155 : 5);
    }

    private int y() {
        return 22 + (slot / 2) * 21;
    }

    private void toggle(String label, BooleanSupplier get, Consumer<Boolean> set) {
        Button b = Button.builder(Component.empty(), btn -> {
            set.accept(!get.getAsBoolean());
            btn.setMessage(Component.literal(label + ": " + (get.getAsBoolean() ? "ON" : "OFF")));
        }).bounds(x(), y(), 150, 20).build();

        b.setMessage(Component.literal(label + ": " + (get.getAsBoolean() ? "ON" : "OFF")));
        addRenderableWidget(b);
        slot++;
    }

    private void step(String label, IntSupplier get, IntConsumer set, int min, int max, int stp) {
        int x = x(), y = y();

        Button mid = Button.builder(Component.empty(), btn -> {})
                .bounds(x + 22, y, 106, 20)
                .build();

        mid.active = false;

        Runnable refresh = () -> mid.setMessage(Component.literal(label + ": " + get.getAsInt()));
        refresh.run();

        addRenderableWidget(Button.builder(Component.literal("-"), b -> {
            set.accept(Math.max(min, get.getAsInt() - stp));
            refresh.run();
        }).bounds(x, y, 20, 20).build());

        addRenderableWidget(mid);

        addRenderableWidget(Button.builder(Component.literal("+"), b -> {
            set.accept(Math.min(max, get.getAsInt() + stp));
            refresh.run();
        }).bounds(x + 130, y, 20, 20).build());

        slot++;
    }

    @Override
    public void onClose() {
        HungerConfig.save();
        ScreenCompat.open(parent);
    }
}
