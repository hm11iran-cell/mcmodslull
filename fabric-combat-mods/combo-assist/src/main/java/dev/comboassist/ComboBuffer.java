package dev.comboassist;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Click buffering. YOU pick the weapon (hotbar) and YOU click. If you click while the weapon is still
 * recharging after your swap, vanilla fires a weak/failed hit and wastes the click. We hold that single
 * click and release it the moment the weapon is ready (inside a short window).
 * One click in = at most one attack out. Nothing is selected, swapped, aimed or attacked for you.
 */
public final class ComboBuffer {
    private ComboBuffer() {}

    public static boolean pending;
    public static boolean firing;
    private static int age;

    private static boolean isSpear(ItemStack s) {
        return !s.isEmpty() && BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().endsWith("_spear");
    }

    public static boolean relevant(Player p, ComboConfig c) {
        ItemStack s = p.getMainHandItem();
        return (c.bufferSpear && isSpear(s)) || (c.bufferAxe && s.is(ItemTags.AXES)) || (c.bufferMace && s.is(Items.MACE));
    }

    private static boolean ready(Player p, ComboConfig c) {
        return p.getAttackStrengthScale(0f) * 100f >= c.readyPercent;
    }

    public static boolean shouldHold(Player p) {
        ComboConfig c = ComboConfig.INSTANCE;
        if (p == null || !c.enabled || !c.bufferClicks || p.isSpectator()) return false;
        return relevant(p, c) && !ready(p, c);
    }

    public static void hold() { pending = true; age = 0; }

    public static void clear() { pending = false; age = 0; }

    /** Per tick: true when the held click should be released now. */
    public static boolean step(Player p) {
        ComboConfig c = ComboConfig.INSTANCE;
        if (!pending) return false;
        if (p == null || !c.enabled || !c.bufferClicks || !relevant(p, c) || ++age > c.bufferWindowTicks) {
            clear();
            return false;
        }
        if (ready(p, c)) { pending = false; return true; }
        return false;
    }
}
