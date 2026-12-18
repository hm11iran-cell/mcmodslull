package dev.pipboy.pixelated;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import dev.pipboy.pixelated.config.PipConfig;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;

/** Ten-tick danger scan with immediate escalation and a one-second de-escalation hold. */
public final class ClientStatus {
    private static volatile int dangerLevel;
    private static int pendingLevel = -1;
    private static int pendingTicks;

    private ClientStatus() {}

    public static int dangerLevel() { return dangerLevel; }

    public static void update(Minecraft client) {
        if (!PipConfig.get().dangerLedEnabled) { dangerLevel = 0; pendingLevel = -1; pendingTicks = 0; return; }
        LocalPlayer player = client.player;
        if (player == null || client.level == null) {
            dangerLevel = 0;
            pendingLevel = -1;
            pendingTicks = 0;
            return;
        }

        int candidate = 0;
        float maxHealth = Math.max(1.0f, player.getMaxHealth());
        if (player.getHealth() / maxHealth < 0.30f || player.isOnFire() || player.isInLava()
                || player.getAirSupply() < 60 || player.fallDistance > 3.0f) {
            candidate = 2;
        }

        int hostileCount8 = 0;
        int hostileCount16 = 0;
        for (Monster hostile : player.level().getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(16.0))) {
            if (!hostile.isAlive()) continue;
            double distance = hostile.distanceToSqr(player);
            if (distance <= 256.0) hostileCount16++;
            if (distance <= 64.0) hostileCount8++;
            if (hostileCount8 >= 3) break;
        }
        if (hostileCount8 >= 3) candidate = 2;
        else if (candidate < 2 && hostileCount16 > 0) candidate = 1;

        if (candidate < 2 && player.getFoodData().getFoodLevel() <= 6) candidate = 1;
        String dimension = player.level().dimension().identifier().toString();
        if (candidate < 1 && !"minecraft:overworld".equals(dimension)) candidate = 1;

        ItemStack held = player.getMainHandItem();
        if (candidate < 1 && !held.isEmpty() && held.isDamageableItem()) {
            int maxDamage = Math.max(1, held.getMaxDamage());
            if ((maxDamage - held.getDamageValue()) * 100 / maxDamage < 15) candidate = 1;
        }

        if (candidate > dangerLevel) {
            dangerLevel = candidate;
            pendingLevel = -1;
            pendingTicks = 0;
        } else if (candidate < dangerLevel) {
            if (pendingLevel != candidate) {
                pendingLevel = candidate;
                pendingTicks = 10;
            } else {
                pendingTicks += 10;
            }
            if (pendingTicks >= 20) {
                dangerLevel = candidate;
                pendingLevel = -1;
                pendingTicks = 0;
            }
        } else {
            pendingLevel = -1;
            pendingTicks = 0;
        }
    }
}