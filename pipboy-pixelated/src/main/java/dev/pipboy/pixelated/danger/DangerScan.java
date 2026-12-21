package dev.pipboy.pixelated.danger;

import dev.pipboy.pixelated.config.PipConfig;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Pure scan: one bounding-box entity query plus a tiny fixed block probe, no allocations in the loop
 * (the entity list is the only allocation, made by the game's query itself). Returns 0 green, 1 yellow, 2 red.
 * Written from the spec; thresholds come from PipConfig.
 */
public final class DangerScan {
    private DangerScan() {}

    /** Reason of the last scan, for the STAT callout and tooltips. */
    private static volatile String reason = "CLEAR";
    public static String reason() { return reason; }

    public static int scan(LocalPlayer p, PipConfig c) {
        int radius = Math.max(8, Math.min(32, c.ledRadius));
        double r2 = (double) radius * radius;
        int level = 0;
        String why = "CLEAR";

        // ---- red: self state ----
        float hpFrac = p.getHealth() / Math.max(1f, p.getMaxHealth());
        if (hpFrac * 100f < c.ledHealthPct) { level = 2; why = "LOW HEALTH"; }
        else if (p.isOnFire()) { level = 2; why = "BURNING"; }
        else if (p.isInLava()) { level = 2; why = "IN LAVA"; }
        else if (p.getAirSupply() < 60 && p.isUnderWater()) { level = 2; why = "DROWNING"; }
        else if (p.fallDistance > 3.0f && !p.getAbilities().flying && !p.isFallFlying()) { level = 2; why = "FALL DAMAGE"; }

        // ---- entities (one query) ----
        int hostile8 = 0, hostileAny = 0;
        boolean boss = false;
        for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(radius))) {
            if (e instanceof Warden || e instanceof WitherBoss || e instanceof EnderDragon) {
                if (e.isAlive() && e.distanceToSqr(p) <= r2) boss = true;
            } else if (e instanceof Monster m && m.isAlive()) {
                double d = m.distanceToSqr(p);
                if (d <= r2) hostileAny++;
                if (d <= 64.0) hostile8++;
            }
        }
        if (level < 2 && boss) { level = 2; why = "BOSS NEARBY"; }
        if (level < 2 && hostile8 >= c.ledMobsRed) { level = 2; why = hostile8 + " HOSTILES"; }

        // ---- fixed block probe: 5x5x3 around the feet, lava or fire ----
        if (level < 2) {
            BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
            int bx = p.getBlockX(), by = p.getBlockY(), bz = p.getBlockZ();
            outer:
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = -1; dy <= 1; dy++) {
                BlockState s = p.level().getBlockState(mp.set(bx + dx, by + dy, bz + dz));
                if (s.is(Blocks.LAVA) || s.is(Blocks.FIRE) || s.is(Blocks.SOUL_FIRE) || s.is(Blocks.MAGMA_BLOCK)) {
                    level = 2; why = "LAVA / FIRE"; break outer;
                }
            }
        }

        // ---- yellow ----
        if (level < 1 && hostileAny > 0) { level = 1; why = "HOSTILE IN RANGE"; }
        if (level < 1 && p.getFoodData().getFoodLevel() <= c.ledHungerLevel) { level = 1; why = "LOW HUNGER"; }
        if (level < 1) {
            String dim = p.level().dimension().identifier().toString();
            if (!"minecraft:overworld".equals(dim)) { level = 1; why = dim.endsWith("nether") ? "NETHER" : dim.endsWith("end") ? "THE END" : "OTHER DIMENSION"; }
        }
        if (level < 1) {
            BlockPos pos = p.blockPosition();
            if (p.level().dimension().identifier().toString().equals("minecraft:overworld")
                    && p.level().getBrightness(LightLayer.BLOCK, pos) < 7 && p.level().getBrightness(LightLayer.SKY, pos) < 7
                    && !p.level().isBrightOutside()) { level = 1; why = "DARK"; }
        }
        if (level < 1) {
            String d = lowDurability(p.getMainHandItem(), c.ledDurabilityPct);
            if (d == null) for (ItemStack a : new ItemStack[]{p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD), p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST),
                    p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.LEGS), p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET)}) { d = lowDurability(a, c.ledDurabilityPct); if (d != null) break; }
            if (d != null) { level = 1; why = d; }
        }
        reason = why;
        return level;
    }

    private static String lowDurability(ItemStack s, int pct) {
        if (s.isEmpty() || !s.isDamageableItem()) return null;
        int max = Math.max(1, s.getMaxDamage());
        return (max - s.getDamageValue()) * 100 / max < pct ? "LOW DURABILITY" : null;
    }
}
