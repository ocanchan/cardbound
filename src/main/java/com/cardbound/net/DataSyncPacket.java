package com.cardbound.net;

import com.cardbound.carddef.CardDefRules;
import com.cardbound.data.FrameworkData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Server -> client: the loaded abilities, card profiles and card definitions (one JSON document). The document is sent in pieces of at most
 * {@link CardDefRules#SYNC_CHUNK_CHARS} characters, because a thousand-card set does not fit in one packet; the client puts the pieces back
 * together in order and loads the whole once the last one arrives.
 */
public record DataSyncPacket(int index, int total, String part) {
    private static final CardDefRules.ChunkAssembler ASSEMBLER = new CardDefRules.ChunkAssembler();

    public static List<DataSyncPacket> split(String json) {
        List<String> parts = CardDefRules.split(json, CardDefRules.SYNC_CHUNK_CHARS);
        List<DataSyncPacket> out = new ArrayList<>(parts.size());
        for (int i = 0; i < parts.size(); i++) out.add(new DataSyncPacket(i, parts.size(), parts.get(i)));
        return out;
    }

    public static void encode(DataSyncPacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.index);
        buf.writeVarInt(p.total);
        buf.writeUtf(p.part, CardDefRules.SYNC_CHUNK_CHARS);
    }

    public static DataSyncPacket decode(FriendlyByteBuf buf) {
        int index = buf.readVarInt(), total = buf.readVarInt();
        return new DataSyncPacket(index, total, buf.readUtf(CardDefRules.SYNC_CHUNK_CHARS));
    }

    public static void handle(DataSyncPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> accept(p));
        ctx.get().setPacketHandled(true);
    }

    private static void accept(DataSyncPacket p) {
        String whole = ASSEMBLER.accept(p.index, p.total, p.part);
        if (whole != null) FrameworkData.CLIENT.loadSyncJson(whole);
    }
}
