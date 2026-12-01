package com.cardbound.showdown.net;

import com.cardbound.showdown.server.ShowdownService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: the hand positions for Slot 1 and Slot 2 this round. An empty array leaves the duel. The server validates everything. */
public record ShowdownSelectPacket(int[] hand) {
    public static void encode(ShowdownSelectPacket p, FriendlyByteBuf buf) { buf.writeVarIntArray(p.hand); }

    public static ShowdownSelectPacket decode(FriendlyByteBuf buf) { return new ShowdownSelectPacket(buf.readVarIntArray(4)); }

    public static void handle(ShowdownSelectPacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sender = ctx.get().getSender();
        if (sender != null) ShowdownService.handleSelect(sender, p.hand);
        ctx.get().setPacketHandled(true);
    }
}
