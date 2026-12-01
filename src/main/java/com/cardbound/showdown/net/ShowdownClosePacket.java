package com.cardbound.showdown.net;

import com.cardbound.showdown.client.ClientHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: the duel ended without a reveal (cancelled, opponent left). Closes the lineup screen and shows the message. */
public record ShowdownClosePacket(String message) {
    public static void encode(ShowdownClosePacket p, FriendlyByteBuf buf) { buf.writeUtf(p.message, 200); }

    public static ShowdownClosePacket decode(FriendlyByteBuf buf) { return new ShowdownClosePacket(buf.readUtf(200)); }

    public static void handle(ShowdownClosePacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.closeLineup(p.message));
        ctx.get().setPacketHandled(true);
    }
}
