package com.cardbound.showdown.net;

import com.cardbound.showdown.client.ClientHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Server -> client: a battle round begins. Shows the revealed location and the scores, and asks for two cards (Slot 1, Slot 2).
 * {@code hand} is YOUR current hand only; the opponent's hand is never sent.
 */
public record ShowdownRoundOpenPacket(String opponent, int round, int rounds, int seconds, int myVp, int theirVp, int deckCount,
                                      LocationView location, List<CardView> hand) {
    public static void encode(ShowdownRoundOpenPacket p, FriendlyByteBuf buf) {
        buf.writeUtf(p.opponent, 64);
        buf.writeVarInt(p.round);
        buf.writeVarInt(p.rounds);
        buf.writeVarInt(p.seconds);
        buf.writeVarInt(p.myVp);
        buf.writeVarInt(p.theirVp);
        buf.writeVarInt(p.deckCount);
        p.location.write(buf);
        buf.writeVarInt(p.hand.size());
        for (CardView c : p.hand) c.write(buf);
    }

    public static ShowdownRoundOpenPacket decode(FriendlyByteBuf buf) {
        String opp = buf.readUtf(64);
        int round = buf.readVarInt(), rounds = buf.readVarInt(), seconds = buf.readVarInt();
        int myVp = buf.readVarInt(), theirVp = buf.readVarInt(), deck = buf.readVarInt();
        LocationView loc = LocationView.read(buf);
        int n = Math.min(buf.readVarInt(), 16);
        List<CardView> hand = new ArrayList<>();
        for (int i = 0; i < n; i++) hand.add(CardView.read(buf));
        return new ShowdownRoundOpenPacket(opp, round, rounds, seconds, myVp, theirVp, deck, loc, hand);
    }

    public static void handle(ShowdownRoundOpenPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.openRound(p));
        ctx.get().setPacketHandled(true);
    }
}
