package dev.hungertags;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server half. The SERVER decides who may see what: range, line of sight, and whether hunger / lunge data
 * is shared at all. Only players who run this mod receive anything.
 */
public final class HungerTagsMod implements ModInitializer {
    private int tick;
    private final Map<UUID, Integer> lastHash = new HashMap<>();
    private final Map<UUID, Integer> lastSentTick = new HashMap<>();

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.clientboundPlay().register(SyncPayload.TYPE, SyncPayload.CODEC);

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            lastHash.remove(handler.getPlayer().getUUID());
            lastSentTick.remove(handler.getPlayer().getUUID());
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            HungerConfig cfg = HungerConfig.INSTANCE;
            tick++;
            if (!cfg.serverShareHunger) return;
            if (tick % cfg.serverSyncIntervalTicks != 0) return;

            List<ServerPlayer> players = server.getPlayerList().getPlayers();
            double r2 = (double) cfg.serverSyncRange * cfg.serverSyncRange;

            for (ServerPlayer to : players) {
                if (!ServerPlayNetworking.canSend(to, SyncPayload.TYPE)) continue;

                List<SyncPayload.Entry> list = new ArrayList<>();
                for (ServerPlayer other : players) {
                    if (other != to) {
                        if (other.isSpectator() || other.level() != to.level()) continue;
                        if (other.distanceToSqr(to) > r2) continue;
                        if (cfg.serverRequireLineOfSight && !to.hasLineOfSight(other)) continue;
                    }
                    list.add(LungeUtil.snapshot(other, server.registryAccess(), cfg));
                }

                int hash = list.hashCode();
                Integer prev = lastHash.get(to.getUUID());
                Integer prevTick = lastSentTick.get(to.getUUID());
                boolean heartbeat = prevTick == null || tick - prevTick >= 40;
                if (prev != null && prev == hash && !heartbeat) continue;   // nothing changed -> no packet

                lastHash.put(to.getUUID(), hash);
                lastSentTick.put(to.getUUID(), tick);
                ServerPlayNetworking.send(to, new SyncPayload(list));
            }
        });
    }
}
