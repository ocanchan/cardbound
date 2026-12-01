package com.cardbound.showdown.net;

import com.cardbound.showdown.client.ClientHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: your opponent has locked their lineup (and nothing about it). */
public record ShowdownStatusPacket(boolean opponentLocked) {
    public static void encode(ShowdownStatusPacket p, FriendlyByteBuf buf) { buf.writeBoolean(p.opponentLocked); }

    public static ShowdownStatusPacket decode(FriendlyByteBuf buf) { return new ShowdownStatusPacket(buf.readBoolean()); }

    public static void handle(ShowdownStatusPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.lineupStatus(p.opponentLocked));
        ctx.get().setPacketHandled(true);
    }
}
