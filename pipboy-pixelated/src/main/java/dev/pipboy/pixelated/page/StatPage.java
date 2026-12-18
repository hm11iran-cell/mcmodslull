package dev.pipboy.pixelated.page;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.theme.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Live STAT dashboard: vitals, coordinates, environment hints, held item and armor durability. */
public final class StatPage extends Page {
    @Override public void render(Canvas c, int mx, int my) {
        LocalPlayer p = Minecraft.getInstance().player;
        PixelFrame.panel(c, x + 4, y + 3, 224, 252, true);
        PixelFrame.panel(c, x + 236, y + 3, 224, 252, true);
        c.text("[ VITALS ]", x + 12, y + 9, Theme.HI);
        c.text("[ FIELD DATA ]", x + 244, y + 9, Theme.HI);
        if (p == null) {
            c.textCentered("NO SIGNAL - JOIN A WORLD", x + 116, y + 120, Theme.C2);
            c.text("Waiting for local player data...", x + 252, y + 42, Theme.C2);
            return;
        }

        float health = Math.max(0, p.getHealth());
        float maxHealth = Math.max(1, p.getMaxHealth());
        int hp = Math.max(0, Math.min(20, Math.round(health)));
        int food = Math.max(0, Math.min(20, p.getFoodData().getFoodLevel()));
        c.text("HEALTH  " + Math.round(health) + "/" + Math.round(maxHealth), x + 12, y + 29, Theme.C3);
        for (int i = 0; i < 10; i++) {
            int fill = Math.max(0, Math.min(2, hp - i * 2));
            c.fill(x + 14 + i * 19, y + 43, 16, 8, fill == 2 ? Theme.WARN : fill == 1 ? Theme.AMBER_CAUTION : Theme.C0);
        }
        c.text("HUNGER  " + p.getFoodData().getFoodLevel() + "/20", x + 12, y + 61, Theme.C3);
        for (int i = 0; i < 10; i++) {
            int fill = Math.max(0, Math.min(2, food - i * 2));
            c.fill(x + 14 + i * 19, y + 75, 16, 8, fill == 2 ? Theme.AMBER_CAUTION : fill == 1 ? Theme.C2 : Theme.C0);
        }
        c.text("SATURATION  " + String.format(java.util.Locale.ROOT, "%.1f", p.getFoodData().getSaturationLevel()), x + 12, y + 94, Theme.C2);
        c.text("AIR  " + Math.max(0, p.getAirSupply()) + "/" + p.getMaxAirSupply(), x + 12, y + 109, Theme.C2);
        c.text("XP LEVEL  " + p.experienceLevel + "   " + Math.round(p.experienceProgress * 100) + "%", x + 12, y + 126, Theme.C3);
        c.fill(x + 14, y + 139, 190, 6, Theme.C0);
        c.fill(x + 14, y + 139, Math.max(0, Math.min(190, Math.round(p.experienceProgress * 190))), 6, Theme.HI);

        c.text("COORDINATES", x + 12, y + 158, Theme.C2);
        c.text("X " + (int) p.getX() + "   Y " + (int) p.getY() + "   Z " + (int) p.getZ(), x + 12, y + 172, Theme.C3);
        c.text("HELD ITEM", x + 12, y + 193, Theme.C2);
        ItemStack held = p.getMainHandItem();
        String item = held.isEmpty() ? "EMPTY HAND" : held.getHoverName().getString();
        if (item.length() > 27) item = item.substring(0, 24) + "...";
        c.text(item, x + 12, y + 207, Theme.HI);
        c.text(held.isEmpty() ? "" : "STACK " + held.getCount(), x + 12, y + 222, Theme.C2);

        c.text("OWNER: " + p.getName().getString(), x + 244, y + 30, Theme.C3);
        c.text("DIMENSION: " + p.level().dimension().identifier(), x + 244, y + 46, Theme.C2);
        c.text("FACING: " + facing(p.getYRot()), x + 244, y + 62, Theme.C3);
        c.text("DAY: " + (p.level().getDefaultClockTime() / 24000L) + "   TIME: " + (p.level().getDefaultClockTime() % 24000L), x + 244, y + 78, Theme.C2);

        c.text("ARMOR DURABILITY", x + 244, y + 102, Theme.HI);
        int row = 0;
        EquipmentSlot[] armorSlots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (EquipmentSlot slot : armorSlots) {
            ItemStack armor = p.getItemBySlot(slot);
            int yy = y + 119 + row * 22;
            String name = armor.isEmpty() ? "EMPTY SLOT" : armor.getHoverName().getString();
            if (name.length() > 18) name = name.substring(0, 15) + "...";
            c.text(name, x + 244, yy, Theme.C3);
            if (!armor.isEmpty() && armor.isDamageableItem()) {
                int max = Math.max(1, armor.getMaxDamage());
                int remaining = Math.max(0, max - armor.getDamageValue());
                c.fill(x + 244, yy + 10, 190, 5, Theme.C0);
                c.fill(x + 244, yy + 10, 190 * remaining / max, 5, remaining * 100 / max < 15 ? Theme.WARN : Theme.C3);
                c.text(remaining + "/" + max, x + 370, yy, Theme.C2);
            }
            row++;
        }
        c.text("PLAYER STATE IS READ LOCALLY", x + 244, y + 237, Theme.C1);
    }

    private String facing(float yaw) {
        int dir = Math.floorMod(Math.round(yaw / 90f), 4);
        return switch (dir) { case 0 -> "SOUTH"; case 1 -> "WEST"; case 2 -> "NORTH"; default -> "EAST"; };
    }
}