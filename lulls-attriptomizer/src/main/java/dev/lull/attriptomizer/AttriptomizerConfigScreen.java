package dev.lull.attriptomizer;

import net.minecraft.client.Minecraft;
import dev.lull.attriptomizer.compat.ScreenCompat;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class AttriptomizerConfigScreen extends Screen {
    private final Screen parent;
    private EditBox playerName;

    public AttriptomizerConfigScreen(Screen parent) {
        super(Component.literal("Lull's Attriptomizer"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        AttriptomizerConfig c = AttriptomizerConfig.INSTANCE;
        addRenderableWidget(new StringWidget(width / 2 - 150, 8, 300, 18, getTitle(), font));
        addRenderableWidget(Button.builder(toggle("Mod enabled", c.enabled), b -> {
            c.enabled = !c.enabled;
            b.setMessage(toggle("Mod enabled", c.enabled));
        }).bounds(width / 2 - 150, 32, 145, 20).build());
        addRenderableWidget(Button.builder(toggle("Input monitor", c.inputMonitorEnabled), b -> {
            c.inputMonitorEnabled = !c.inputMonitorEnabled;
            b.setMessage(toggle("Input monitor", c.inputMonitorEnabled));
        }).bounds(width / 2 + 5, 32, 145, 20).build());
        addRenderableWidget(Button.builder(toggle("Performance monitor", c.performanceMonitorEnabled), b -> {
            c.performanceMonitorEnabled = !c.performanceMonitorEnabled;
            b.setMessage(toggle("Performance monitor", c.performanceMonitorEnabled));
        }).bounds(width / 2 - 150, 58, 300, 20).build());
        addRenderableWidget(Button.builder(mode(c), b -> {
            c.playerMode = AttriptomizerConfig.PlayerMode.values()[
                (c.playerMode.ordinal() + 1) % AttriptomizerConfig.PlayerMode.values().length
            ];
            b.setMessage(mode(c));
        }).bounds(width / 2 - 150, 88, 300, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Nearby radius −"), b -> {
            c.nearbyRadius = Math.max(4, c.nearbyRadius - 4);
            b.setMessage(Component.literal("Nearby radius: " + c.nearbyRadius + " blocks"));
        }).bounds(width / 2 - 150, 114, 145, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Nearby radius +"), b -> {
            c.nearbyRadius = Math.min(256, c.nearbyRadius + 4);
            b.setMessage(Component.literal("Nearby radius: " + c.nearbyRadius + " blocks"));
        }).bounds(width / 2 + 5, 114, 145, 20).build());

        playerName = new EditBox(font, width / 2 - 150, 145, 205, 20, Component.literal("Player username"));
        playerName.setHint(Component.literal("Minecraft username"));
        addRenderableWidget(playerName);
        addRenderableWidget(Button.builder(Component.literal("Add"), b -> {
            String n = playerName.getValue().trim().toLowerCase(Locale.ROOT);
            if (!n.isEmpty()) c.selectedPlayers.add(n);
            playerName.setValue("");
            AttriptomizerConfig.save();
        }).bounds(width / 2 + 60, 145, 90, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Remove"), b -> {
            c.selectedPlayers.remove(playerName.getValue().trim().toLowerCase(Locale.ROOT));
            playerName.setValue("");
            AttriptomizerConfig.save();
        }).bounds(width / 2 - 150, 171, 145, 20).build());
        addRenderableWidget(new StringWidget(width / 2 - 150, 197, 300, 18,
            Component.literal("Players: " + summary(c.selectedPlayers)), font));
        addRenderableWidget(new StringWidget(width / 2 - 150, 216, 300, 18,
            Component.literal("Tick interval avg: " + ms(AttriptomizerClient.averageTickMs)
                + " | Worst: " + ms(AttriptomizerClient.worstTickMs)), font));
        addRenderableWidget(new StringWidget(width / 2 - 150, 234, 300, 18,
            Component.literal("Key-to-tick: " + ms(AttriptomizerClient.inputResponseMs)
                + " | Recent-key-to-slot: " + ms(AttriptomizerClient.lastHotbarChangeMs)), font));
        addRenderableWidget(new StringWidget(width / 2 - 150, 252, 300, 18,
            Component.literal("Hotbar changes observed: " + AttriptomizerClient.hotbarChangeCount), font));
        addRenderableWidget(new StringWidget(width / 2 - 150, 270, 300, 18,
            Component.literal("Timing is diagnostic only; server controls attribute updates."), font));
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
            .bounds(width / 2 - 100, height - 28, 200, 20).build());
    }

    private static String ms(double value) {
        return value < 0 ? "—" : String.format(Locale.ROOT, "%.2f ms", value);
    }

    private static Component toggle(String label, boolean value) {
        return Component.literal(label + ": " + (value ? "ON" : "OFF"));
    }

    private static Component mode(AttriptomizerConfig c) {
        return Component.literal("Player rendering: " + c.playerMode.name().replace('_', ' '));
    }

    private static String summary(java.util.Set<String> names) {
        if (names.isEmpty()) return "(empty)";
        List<String> list = new ArrayList<>(names);
        return String.join(", ", list.subList(0, Math.min(3, list.size())))
            + (list.size() > 3 ? " …" : "");
    }

    @Override
    public void onClose() {
        AttriptomizerConfig.save();
        ScreenCompat.open(parent);
    }
}
