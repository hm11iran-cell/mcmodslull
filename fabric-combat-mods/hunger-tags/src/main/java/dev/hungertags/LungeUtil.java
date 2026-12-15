package dev.hungertags;

import dev.hungertags.mixin.FoodDataAccessor;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

/** Server-side maths, using the player's REAL food, saturation and exhaustion. */
public final class LungeUtil {
    private LungeUtil() {}

    public static int heldLungeLevel(ServerPlayer p, RegistryAccess access) {
        try {
            HolderLookup.RegistryLookup<Enchantment> reg = access.lookupOrThrow(Registries.ENCHANTMENT);
            Holder<Enchantment> lunge = reg.getOrThrow(Enchantments.LUNGE);
            int a = EnchantmentHelper.getItemEnchantmentLevel(lunge, p.getMainHandItem());
            int b = EnchantmentHelper.getItemEnchantmentLevel(lunge, p.getOffhandItem());
            return Math.max(a, b);
        } catch (Exception e) {
            return 0;
        }
    }

    private static float exhaustion(FoodData fd) {
        try { return ((FoodDataAccessor) fd).hungertags$exhaustion(); }
        catch (Throwable t) { return 0f; }   // mixin not applied: count may then be off by one
    }

    /**
     * Replays vanilla's rules: a lunge needs food >= minFood, adds exhaustion, and every full
     * {exhaustionPerPoint} of exhaustion removes 1 saturation (or 1 food once saturation is 0).
     */
    static int simulate(int food, float sat, float exhaustion, int cost, HungerConfig cfg) {
        float per = (float) cfg.exhaustionPerPoint;
        float add = cost * per;
        int n = 0, f = food;
        float s = sat, ex = exhaustion;
        while (n < 99 && f >= cfg.lungeMinFood && f > 0) {
            ex += add;
            while (ex > per) {
                ex -= per;
                if (s > 0f) s = Math.max(0f, s - 1f); else f = Math.max(0, f - 1);
            }
            n++;
        }
        return n;
    }

    public static SyncPayload.Entry snapshot(ServerPlayer p, RegistryAccess access, HungerConfig cfg) {
        FoodData fd = p.getFoodData();
        int food = fd.getFoodLevel();
        float sat = fd.getSaturationLevel();
        int level = cfg.serverShareLunge ? heldLungeLevel(p, access) : 0;
        int cost = 0, lunges = -1;
        if (level > 0) {
            cost = Math.min(127, level * cfg.lungeCostPerLevel);
            lunges = p.level().getDifficulty() == Difficulty.PEACEFUL
                    ? 99 : simulate(food, sat, exhaustion(fd), cost, cfg);
        }
        return new SyncPayload.Entry(p.getUUID(), food, sat, level, cost, lunges);
    }
}
