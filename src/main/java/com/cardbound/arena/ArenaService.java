package com.cardbound.arena;

import com.cardbound.Cardbound;
import com.cardbound.arena.net.ArenaActionPacket;
import com.cardbound.arena.net.ArenaSyncPacket;
import com.cardbound.net.FrameworkNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Runs Arena matches between two players. PUBLIC API, server side: a game mode (like Cardbound Showdown) decides WHO
 * plays with WHICH decks and where, calls {@link #start}, and gets told how it ended through an {@link ArenaListener}.
 *
 * <p>This class owns everything else: the turn timer (45 s per turn, plus time for the reveal and battle animation), sending
 * each player their own view of the board (the opponent's hidden cards are never sent), validating every action a player
 * takes (the screen is only a view), forfeits, and cancelling a match when a player logs out. Nothing is ever moved or consumed:
 * the decks are plain lists of cards that the game mode read from wherever it likes.
 */
@Mod.EventBusSubscriber(modid = Cardbound.MOD_ID)
public final class ArenaService {
    private ArenaService() {}

    public static final int TURN_TICKS = 20 * 45;            // time to deploy each turn
    private static final int REVEAL_ALLOWANCE = 60;          // extra ticks per turn for the reveal flips on the clients; the battle show adds ArenaMatch.combatTicks()

    private static final class Session {
        final UUID a, b;
        final ArenaMatch match;
        final ArenaListener listener;
        long turnDeadline;

        Session(UUID a, UUID b, ArenaMatch match, ArenaListener listener) {
            this.a = a;
            this.b = b;
            this.match = match;
            this.listener = listener;
        }
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();     // keyed by each participant

    // ---------------------------------------------------------------- API for game modes
    /** True if this player is in a running match. */
    public static boolean inMatch(UUID player) { return SESSIONS.containsKey(player); }

    /**
     * Starts a match and opens the arena screen on both clients. Each deck is shuffled by the match; the players draw their hands from it.
     *
     * @return false (and nothing happens) if a player is already in a match or a deck is empty
     */
    public static boolean start(MinecraftServer server, ServerPlayer a, List<ItemStack> deckA, ServerPlayer b, List<ItemStack> deckB, ArenaListener listener) {
        if (a == b || deckA.isEmpty() || deckB.isEmpty() || inMatch(a.getUUID()) || inMatch(b.getUUID())) return false;
        ArenaMatch match = new ArenaMatch(deckA, deckB, new Random(a.getRandom().nextLong()));
        Session s = new Session(a.getUUID(), b.getUUID(), match, listener);
        startTurnTimer(server, s, 20);
        SESSIONS.put(s.a, s);
        SESSIONS.put(s.b, s);
        sync(server, s);
        return true;
    }

    /** Ends the match this player is in (if any) and tells both players {@code reason}. */
    public static void cancel(MinecraftServer server, UUID participant, String reason) {
        Session s = SESSIONS.get(participant);
        if (s != null) cancel(server, s, reason);
    }

    // ---------------------------------------------------------------- actions from the clients
    public static void handleAction(ServerPlayer p, ArenaActionPacket act) {
        Session s = SESSIONS.get(p.getUUID());
        if (s == null) return;
        MinecraftServer server = p.getServer();
        if (server == null) return;
        int me = p.getUUID().equals(s.a) ? 0 : 1;
        ArenaMatch m = s.match;
        boolean changed = switch (act.action()) {
            case ArenaActionPacket.DEPLOY -> m.deploy(me, act.a(), act.b(), act.c());
            case ArenaActionPacket.RETRACT -> m.retract(me, act.b(), act.c());
            case ArenaActionPacket.END_TURN -> m.endTurn(me);
            case ArenaActionPacket.FORFEIT -> {
                cancel(server, s, p.getName().getString() + " forfeited the match.");
                yield false;
            }
            default -> false;
        };
        if (!changed) {
            if (SESSIONS.containsKey(p.getUUID())) sync(server, s);       // resend so a rejected action snaps the client back
            return;
        }
        if (m.bothReady()) advance(server, s); else sync(server, s);
    }

    // ---------------------------------------------------------------- turn flow
    private static void startTurnTimer(MinecraftServer server, Session s, int animTicks) {
        s.turnDeadline = server.getTickCount() + TURN_TICKS + animTicks;
    }

    /** Sends each player their own view of the arena (the opponent's unrevealed cards are hidden). */
    private static void sync(MinecraftServer server, Session s) {
        ServerPlayer pa = server.getPlayerList().getPlayer(s.a), pb = server.getPlayerList().getPlayer(s.b);
        int left = (int) Math.max(0, s.turnDeadline - server.getTickCount());
        if (pa != null) FrameworkNetwork.sendTo(pa, s.match.snapshot(0, pb == null ? "?" : pb.getName().getString(), left));
        if (pb != null) FrameworkNetwork.sendTo(pb, s.match.snapshot(1, pa == null ? "?" : pa.getName().getString(), left));
    }

    /** Both players are done with the turn (or the timer ran out): resolve it, then next turn or the end of the match. */
    private static void advance(MinecraftServer server, Session s) {
        s.match.advance();
        if (s.match.phase == ArenaMatch.PHASE_BATTLE) {
            sync(server, s);                                              // carries the last round + the final result; clients animate it
            SESSIONS.remove(s.a);
            SESSIONS.remove(s.b);
            s.listener.onFinished(server, server.getPlayerList().getPlayer(s.a), server.getPlayerList().getPlayer(s.b), s.match);
        } else {
            startTurnTimer(server, s, REVEAL_ALLOWANCE + s.match.combatTicks());
            sync(server, s);
        }
    }

    private static void cancel(MinecraftServer server, Session s, String reason) {
        SESSIONS.remove(s.a);
        SESSIONS.remove(s.b);
        ServerPlayer pa = server.getPlayerList().getPlayer(s.a), pb = server.getPlayerList().getPlayer(s.b);
        for (ServerPlayer p : new ServerPlayer[]{pa, pb}) {
            if (p == null) continue;
            p.sendSystemMessage(Component.literal(reason).withStyle(ChatFormatting.GRAY));
            FrameworkNetwork.sendTo(p, ArenaSyncPacket.cancelled("", reason));
        }
        s.listener.onCancelled(server, pa, pb, reason);
    }

    // ---------------------------------------------------------------- events
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || SESSIONS.isEmpty() || e.getServer().getTickCount() % 10 != 0) return;
        MinecraftServer server = e.getServer();
        long now = server.getTickCount();
        for (Session s : new HashSet<>(SESSIONS.values())) {
            if (s.turnDeadline < now) {                                  // out of time: whoever has not ended the turn is ended for them
                s.match.endTurn(0);
                s.match.endTurn(1);
                advance(server, s);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        Session s = SESSIONS.get(e.getEntity().getUUID());
        MinecraftServer server = e.getEntity().getServer();
        if (s != null && server != null) cancel(server, s, e.getEntity().getName().getString() + " left the match.");
    }
}
