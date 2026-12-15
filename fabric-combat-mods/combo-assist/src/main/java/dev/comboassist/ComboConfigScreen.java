
package dev.comboassist;

import dev.comboassist.compat.ScreenCompat;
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

public final class ComboConfigScreen extends Screen {
    private final Screen parent;
    private int slot;

    public ComboConfigScreen(Screen parent) {
        super(Component.literal("Combo Assist"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        slot = 0;
        ComboConfig c = ComboConfig.INSTANCE;

        addRenderableWidget(new StringWidget(
                width / 2 - 100,
                10,
                200,
                9,
                getTitle(),
                Minecraft.getInstance().font
        ));

        toggle("Mod enabled", () -> c.enabled, v -> c.enabled = v);
        toggle("Click buffering", () -> c.bufferClicks, v -> c.bufferClicks = v);
        step("Buffer window (ticks)", () -> c.bufferWindowTicks, v -> c.bufferWindowTicks = v, 1, 20, 1);
        step("Release at charge %", () -> c.readyPercent, v -> c.readyPercent = v, 50, 100, 5);
        toggle("Buffer: spear", () -> c.bufferSpear, v -> c.bufferSpear = v);
        toggle("Buffer: axe", () -> c.bufferAxe, v -> c.bufferAxe = v);
        toggle("Buffer: mace", () -> c.bufferMace, v -> c.bufferMace = v);
        toggle("Clear miss lockout", () -> c.clearMissLockout, v -> c.clearMissLockout = v);

        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(width / 2 - 100, height - 28, 200, 20)
                .build());
    }

    private int x() {
        return width / 2 + (slot % 2 == 0 ? -155 : 5);
    }

    private int y() {
        return 30 + (slot / 2) * 24;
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
        ComboConfig.save();
        ScreenCompat.open(parent);
    }
}
