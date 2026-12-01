package com.cardbound.showdown.net;

import com.cardbound.showdown.client.ClientHooks;
import com.cardbound.showdown.core.Matchup;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Server -> client: a round the server already resolved (both clashes); the client only animates it. Everything is from the receiver's view.
 * Modifiers are half points (see {@link Matchup#format}). Scores are NOT sent: they would reveal each card's hidden strength, so only the result is. {@code myVp}/{@code theirVp} are the totals AFTER this round.
 * {@code matchOver}: this was the last round; {@code outcome} is then 1 you won, 0 draw, -1 you lost.
 */
public record ShowdownRoundResultPacket(String opponent, int round, int rounds, LocationView location, int myVp, int theirVp,
                                        boolean matchOver, int outcome, List<Clash> clashes) {

    public record Clash(CardView mine, CardView theirs, Matchup myMatchup, Matchup theirMatchup, int myMod, int theirMod,
                        int result, int myVp, int theirVp) {
        // result: 1 you won the clash, 0 tied, -1 lost
    }

    public int myVpBefore() { int g = 0; for (Clash c : clashes) g += c.myVp; return myVp - g; }
    public int theirVpBefore() { int g = 0; for (Clash c : clashes) g += c.theirVp; return theirVp - g; }

    public static void encode(ShowdownRoundResultPacket p, FriendlyByteBuf buf) {
        buf.writeUtf(p.opponent, 64);
        buf.writeVarInt(p.round);
        buf.writeVarInt(p.rounds);
        p.location.write(buf);
        buf.writeVarInt(p.myVp);
        buf.writeVarInt(p.theirVp);
        buf.writeBoolean(p.matchOver);
        buf.writeVarInt(p.outcome + 1);
        buf.writeVarInt(p.clashes.size());
        for (Clash c : p.clashes) {
            c.mine.write(buf);
            c.theirs.write(buf);
            buf.writeEnum(c.myMatchup);
            buf.writeEnum(c.theirMatchup);
            buf.writeVarInt(c.myMod + 64);
            buf.writeVarInt(c.theirMod + 64);
            buf.writeVarInt(c.result + 1);
            buf.writeVarInt(c.myVp);
            buf.writeVarInt(c.theirVp);
        }
    }

    public static ShowdownRoundResultPacket decode(FriendlyByteBuf buf) {
        String opp = buf.readUtf(64);
        int round = buf.readVarInt(), rounds = buf.readVarInt();
        LocationView loc = LocationView.read(buf);
        int myVp = buf.readVarInt(), theirVp = buf.readVarInt();
        boolean over = buf.readBoolean();
        int outcome = buf.readVarInt() - 1;
        int n = Math.min(buf.readVarInt(), 4);
        List<Clash> clashes = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            clashes.add(new Clash(CardView.read(buf), CardView.read(buf), buf.readEnum(Matchup.class), buf.readEnum(Matchup.class),
                    buf.readVarInt() - 64, buf.readVarInt() - 64, buf.readVarInt() - 1, buf.readVarInt(), buf.readVarInt()));
        }
        return new ShowdownRoundResultPacket(opp, round, rounds, loc, myVp, theirVp, over, outcome, clashes);
    }

    public static void handle(ShowdownRoundResultPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.openRoundResult(p));
        ctx.get().setPacketHandled(true);
    }
}
