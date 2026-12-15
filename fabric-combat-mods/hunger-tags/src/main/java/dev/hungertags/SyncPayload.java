package dev.hungertags;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Server -> client: the full set of players this client is currently allowed to see data for. */
public record SyncPayload(List<Entry> entries) implements CustomPacketPayload {
    /**
     * lungeLevel: Lunge level of the spear held in either hand, 0 = not holding one.
     * lungeCost : hunger points one lunge costs for that spear.
     * lunges    : exact number of lunges they can still do (-1 = not applicable).
     */
    public record Entry(UUID id, int food, float saturation, int lungeLevel, int lungeCost, int lunges) {}

    public static final Type<SyncPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hungertags", "sync"));
    public static final StreamCodec<FriendlyByteBuf, SyncPayload> CODEC =
            CustomPacketPayload.codec(SyncPayload::write, SyncPayload::read);

    private void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entries.size());
        for (Entry e : entries) {
            buf.writeUUID(e.id());
            buf.writeByte(e.food());
            buf.writeFloat(e.saturation());
            buf.writeByte(e.lungeLevel());
            buf.writeByte(e.lungeCost());
            buf.writeByte(e.lunges());
        }
    }

    private static SyncPayload read(FriendlyByteBuf buf) {
        int n = Math.min(buf.readVarInt(), 512);
        List<Entry> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++)
            list.add(new Entry(buf.readUUID(), buf.readByte(), buf.readFloat(), buf.readByte(), buf.readByte(), buf.readByte()));
        return new SyncPayload(list);
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
