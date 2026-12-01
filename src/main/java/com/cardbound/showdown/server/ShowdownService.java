package com.cardbound.showdown.server;

import com.cardbound.showdown.ShowdownConfig;
import com.cardbound.showdown.core.Card;
import com.cardbound.showdown.core.ShowdownMatch;
import com.cardbound.showdown.core.ShowdownMatch.Side;
import com.cardbound.showdown.core.ShowdownRules;
import com.cardbound.showdown.core.ClashResult;
import com.cardbound.showdown.core.Location;
import com.cardbound.showdown.core.LocationDecks;
import com.cardbound.showdown.core.RoundResult;
import com.cardbound.showdown.net.*;
import com.cardbound.showdown.provider.ShowdownLocations;
import com.cardbound.showdown.provider.ShowdownProfiles;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.*;

/**
 * Runs Cardbound Showdown matches (Universal Battle Rules v0.5) on the SERVER: validates both decks through the card providers, deals each
 * player five different random locations, then runs the match round by round with {@link ShowdownMatch}: reveal the location, wait for both
 * players' two hidden cards (with a timer), resolve both clashes, send the result, pause while the clients animate it, start the next round.
 * The client never sends or chooses a Power, type, card or location, only hand positions, and never sees the opponent's hand or choice
 * before the round resolves. No item is consumed or moved.
 */
public final class ShowdownService {
    public interface Listener {
        /** Match decided (rounds played, or a forfeit). {@code a}/{@code b} are null if that player is offline. */
        void onFinished(MinecraftServer server, ServerPlayer a, ServerPlayer b, ShowdownMatch.Result result);

        /** Match ended without a result (a player walked away from the table, ...). */
        void onCancelled(MinecraftServer server, String reason);
    }

    /** A deck that passed validation: its combat cards in deck order, or the reason it didn't. */
    public record DeckCheck(List<Card> cards, List<Location> locations, String problem) {
        public boolean ok() { return cards != null; }
    }

    private static final class Active {
        final UUID a, b;
        final ShowdownMatch match;
        final List<ItemStack> stacksA, stacksB;     // the deck snapshots; hand positions and played deck indices map back to these
        long deadline;                              // end of card selection (server ticks)
        long nextRoundTick = -1;                    // >= 0 while the clients are playing the round result
        boolean bot;                                // practice match: side B is the server's bot, there is no second player
        final Listener listener;

        Active(UUID a, UUID b, ShowdownMatch match, List<ItemStack> sa, List<ItemStack> sb, Listener l) {
            this.a = a; this.b = b; this.match = match; this.stacksA = sa; this.stacksB = sb; this.listener = l;
        }

        Side sideOf(UUID id) { return id.equals(a) ? Side.A : Side.B; }
        UUID idOf(Side s) { return s == Side.A ? a : b; }
        List<ItemStack> stacks(Side s) { return s == Side.A ? stacksA : stacksB; }
    }

    private static final Map<UUID, Active> BY_PLAYER = new HashMap<>();

    private ShowdownService() {}

    /** The id of the practice bot (side B of {@code /duel bot}). Never a real player. */
    public static final UUID BOT_ID = new UUID(0L, 0xB07L);
    private static final String BOT_NAME = "Practice Bot";

    public static boolean inMatch(UUID id) { return BY_PLAYER.containsKey(id); }

    // ---------- deck validation ----------
    /**
     * Checks a deck exactly as the match will: exactly 16 cards, each one a valid Showdown card (provider, one type, and its own hidden strength),
     * and exactly 5 different location cards, each one a location Showdown has rules for. {@code deck} is the one list of
     * {@link DeckParts}: the cards, then the location cards. A match does not start until all 5 locations are there.
     */
    public static DeckCheck checkDeck(List<ItemStack> deck) {
        List<ItemStack> cards = DeckParts.cards(deck), locStacks = DeckParts.locations(deck);
        if (cards.size() != ShowdownRules.DECK_SIZE)
            return new DeckCheck(null, null, "A Showdown deck needs exactly " + ShowdownRules.DECK_SIZE + " cards (you have " + cards.size() + ").");
        List<Card> out = new ArrayList<>();
        for (ItemStack st : cards) {
            ShowdownProfiles.Resolved r = ShowdownProfiles.resolve(st);
            if (!r.ok()) return new DeckCheck(null, null, "Can't duel with " + r.problem() + ".");
            out.add(r.card());
        }
        if (locStacks.size() != ShowdownRules.LOCATION_DECK_SIZE)
            return new DeckCheck(null, null, "A Showdown deck needs " + ShowdownRules.LOCATION_DECK_SIZE + " location cards in the Deck Box's location slots (you have "
                    + locStacks.size() + ").");
        List<Location> locations = new ArrayList<>();
        for (ItemStack st : locStacks) {
            var key = com.cardbound.card.CardIdentity.of(st);
            Location l = key == null ? null : ShowdownLocations.byId(key.toString());
            if (l == null) return new DeckCheck(null, null, "Can't duel with the location card " + st.getHoverName().getString() + ": Showdown has no rules for it.");
            locations.add(l);
        }
        String why = LocationDecks.problem(locations);
        if (why != null) return new DeckCheck(null, null, "Your locations: " + why + ".");
        return new DeckCheck(out, List.copyOf(locations), null);
    }

    // ---------- start ----------
    /** Starts a match between two online players with their deck snapshots. False if either is busy or a deck is invalid (both are told why). */
    public static boolean start(MinecraftServer server, ServerPlayer pa, List<ItemStack> deckA, ServerPlayer pb, List<ItemStack> deckB, Listener listener) {
        if (BY_PLAYER.containsKey(pa.getUUID()) || BY_PLAYER.containsKey(pb.getUUID())) return false;
        DeckCheck ca = checkDeck(deckA), cb = checkDeck(deckB);
        if (!ca.ok()) { tell(pa, ca.problem()); tell(pb, pa.getName().getString() + "'s deck isn't valid."); return false; }
        if (!cb.ok()) { tell(pb, cb.problem()); tell(pa, pb.getName().getString() + "'s deck isn't valid."); return false; }

        Random rng = new Random(pa.getRandom().nextLong());
        ShowdownMatch match = new ShowdownMatch(ca.cards(), cb.cards(), ca.locations(), cb.locations(), rng);
        Active act = new Active(pa.getUUID(), pb.getUUID(), match, copyAll(DeckParts.cards(deckA)), copyAll(DeckParts.cards(deckB)), listener);
        BY_PLAYER.put(act.a, act);
        BY_PLAYER.put(act.b, act);
        openRound(server, act);
        return true;
    }

    /**
     * A practice match for ONE player against the server's bot: same rules, same screens. The bot plays a shuffled copy of the player's own
     * deck and picks its cards at random. Nothing is given or taken. False if the player is busy or the deck is invalid (they are told why).
     */
    public static boolean startVsBot(MinecraftServer server, ServerPlayer pa, List<ItemStack> deckA, Listener listener) {
        if (BY_PLAYER.containsKey(pa.getUUID())) return false;
        DeckCheck ca = checkDeck(deckA);
        if (!ca.ok()) { tell(pa, ca.problem()); return false; }

        Random rng = new Random(pa.getRandom().nextLong());
        List<ItemStack> deckB = copyAll(DeckParts.cards(deckA));          // the bot plays a shuffled copy of the cards and the same five locations
        Collections.shuffle(deckB, rng);
        List<ItemStack> boxB = new ArrayList<>(deckB);
        boxB.addAll(DeckParts.locations(deckA));
        DeckCheck cb = checkDeck(boxB);                                   // the same cards and locations, so it is valid; keeps cards and stacks in the same order
        ShowdownMatch match = new ShowdownMatch(ca.cards(), cb.cards(), ca.locations(), cb.locations(), rng);
        Active act = new Active(pa.getUUID(), BOT_ID, match, copyAll(DeckParts.cards(deckA)), deckB, listener);
        act.bot = true;
        BY_PLAYER.put(act.a, act);
        BY_PLAYER.put(act.b, act);
        openRound(server, act);
        return true;
    }

    /** The bot locks in two different random cards of its hand. */
    private static void botLock(Active act) {
        int hand = act.match.hand(Side.B).size();
        if (hand < ShowdownRules.CLASHES_PER_ROUND) { act.match.autoLock(Side.B); return; }
        List<Integer> positions = new ArrayList<>();
        for (int i = 0; i < hand; i++) positions.add(i);
        Collections.shuffle(positions);
        int[] pick = new int[ShowdownRules.CLASHES_PER_ROUND];
        for (int i = 0; i < pick.length; i++) pick[i] = positions.get(i);
        if (act.match.submit(Side.B, pick) != ShowdownMatch.Submit.OK) act.match.autoLock(Side.B);
    }

    private static List<ItemStack> copyAll(List<ItemStack> in) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : in) { ItemStack c = s.copy(); c.setCount(1); out.add(c); }
        return out;
    }

    // ---------- rounds ----------
    /** Opens card selection for the match's current round on both clients and starts the selection timer. */
    private static void openRound(MinecraftServer server, Active act) {
        int seconds = ShowdownConfig.lineupSeconds();
        act.nextRoundTick = -1;
        act.deadline = server.getTickCount() + seconds * 20L;
        ServerPlayer pa = server.getPlayerList().getPlayer(act.a), pb = server.getPlayerList().getPlayer(act.b);
        if (pa != null) sendOpen(pa, pb, act, Side.A, seconds);
        if (pb != null) sendOpen(pb, pa, act, Side.B, seconds);
        if (act.bot) botLock(act);
    }

    private static void sendOpen(ServerPlayer me, ServerPlayer other, Active act, Side side, int seconds) {
        int[] src = act.match.handSource(side);
        List<Card> hand = act.match.hand(side);
        List<CardView> view = new ArrayList<>();
        for (int i = 0; i < hand.size(); i++) view.add(CardView.of(act.stacks(side).get(src[i]), hand.get(i)));
        ModNetwork.sendTo(me, new ShowdownRoundOpenPacket(other != null ? other.getName().getString() : act.bot ? BOT_NAME : "?", act.match.round(), ShowdownRules.ROUNDS,
                seconds, act.match.vp(side), act.match.vp(side.other()), act.match.deckCount(side), LocationView.of(act.match.location()), view));
    }

    // ---------- selections ----------
    /** From the client: hand positions for Slot 1 and Slot 2, or an empty array to leave. */
    public static void handleSelect(ServerPlayer p, int[] hand) {
        Active act = BY_PLAYER.get(p.getUUID());
        if (act == null) return;
        MinecraftServer server = p.getServer();
        Side side = act.sideOf(p.getUUID());
        if (hand.length == 0) {                                  // the player closed the screen without locking
            if (act.match.phase() == ShowdownMatch.Phase.SELECTING && !act.match.locked(side))
                forfeit(server, p.getUUID(), p.getName().getString() + " left the duel.");
            return;
        }
        ShowdownMatch.Submit s = act.match.submit(side, hand);
        switch (s) {
            case INVALID -> {
                tell(p, "Invalid choice: pick " + ShowdownRules.CLASHES_PER_ROUND + " different cards from your hand.");
                ServerPlayer other = server.getPlayerList().getPlayer(act.idOf(side.other()));
                sendOpen(p, other, act, side, Math.max(1, (int) ((act.deadline - server.getTickCount()) / 20)));
            }
            case OK -> {
                if (act.match.phase() != ShowdownMatch.Phase.SELECTING) { roundResolved(server, act); return; }
                p.displayClientMessage(Component.literal("Cards locked. Waiting for your opponent...").withStyle(ChatFormatting.GRAY), true);
                ServerPlayer other = server.getPlayerList().getPlayer(act.idOf(side.other()));
                if (other != null) ModNetwork.sendTo(other, new ShowdownStatusPacket(true));
            }
            default -> { }                                       // already locked / not selecting: ignore, a locked choice can't change
        }
    }

    // ---------- timers ----------
    public static void tick(MinecraftServer server) {
        if (BY_PLAYER.isEmpty()) return;
        long now = server.getTickCount();
        for (Active act : new HashSet<>(BY_PLAYER.values())) {
            if (act.match.finished()) continue;
            if (act.match.phase() == ShowdownMatch.Phase.ROUND_RESULT) {            // the clients are playing the result; then the next round
                if (act.nextRoundTick >= 0 && now >= act.nextRoundTick && act.match.nextRound()) openRound(server, act);
                continue;
            }
            if (act.deadline >= now) continue;
            for (Side s : Side.values()) {
                if (act.match.locked(s)) continue;
                ServerPlayer p = server.getPlayerList().getPlayer(act.idOf(s));
                if (p != null) tell(p, "Time ran out: your first " + ShowdownRules.CLASHES_PER_ROUND + " cards were played in Slot 1 and Slot 2.");
                act.match.autoLock(s);       // PROVISIONAL fallback; the second call resolves the round
            }
            if (act.match.phase() != ShowdownMatch.Phase.SELECTING) roundResolved(server, act);
        }
    }

    // ---------- results ----------
    /** Both sides are locked and the round is resolved: send it, then either end the match or wait for the clients to finish animating. */
    private static void roundResolved(MinecraftServer server, Active act) {
        ShowdownMatch.Result end = act.match.result();
        ServerPlayer pa = server.getPlayerList().getPlayer(act.a), pb = server.getPlayerList().getPlayer(act.b);
        if (pa != null) sendResult(pa, pb, act, Side.A);
        if (pb != null) sendResult(pb, pa, act, Side.B);
        if (end != null) {
            BY_PLAYER.remove(act.a);
            BY_PLAYER.remove(act.b);
            act.listener.onFinished(server, pa, pb, end);
        } else {
            act.nextRoundTick = server.getTickCount() + ShowdownConfig.resultSeconds() * 20L;
        }
    }

    private static void sendResult(ServerPlayer me, ServerPlayer other, Active act, Side side) {
        RoundResult rr = act.match.lastRound();
        boolean a = side == Side.A;
        List<Integer> mine = a ? rr.deckIndexA() : rr.deckIndexB(), theirs = a ? rr.deckIndexB() : rr.deckIndexA();
        List<ShowdownRoundResultPacket.Clash> clashes = new ArrayList<>();
        for (ClashResult c : rr.clashes()) {
            int s = c.slot();
            Card myCard = a ? c.a() : c.b(), theirCard = a ? c.b() : c.a();
            ItemStack myStack = act.stacks(side).get(mine.get(s)), theirStack = act.stacks(side.other()).get(theirs.get(s));
            clashes.add(new ShowdownRoundResultPacket.Clash(CardView.of(myStack, myCard), CardView.of(theirStack, theirCard),
                    a ? c.matchupA() : c.matchupB(), a ? c.matchupB() : c.matchupA(), a ? c.modA() : c.modB(), a ? c.modB() : c.modA(),
                    Integer.compare(a ? c.scoreA() : c.scoreB(), a ? c.scoreB() : c.scoreA()), a ? c.vpA() : c.vpB(), a ? c.vpB() : c.vpA()));
        }
        ShowdownMatch.Result r = act.match.result();
        int outcome = 0;
        if (r != null && r.outcome() != ShowdownMatch.Outcome.DRAW) outcome = ((r.outcome() == ShowdownMatch.Outcome.A_WINS) == a) ? 1 : -1;
        String oppName = other != null ? other.getName().getString() : act.bot ? BOT_NAME : "?";
        ModNetwork.sendTo(me, new ShowdownRoundResultPacket(oppName, rr.round(), ShowdownRules.ROUNDS, LocationView.of(rr.location()),
                a ? rr.totalVpA() : rr.totalVpB(), a ? rr.totalVpB() : rr.totalVpA(), r != null, outcome, clashes));
    }

    // ---------- ending ----------
    /** A forfeit: the match is over without a round result. The winner (if online) is told. */
    private static void concludeForfeit(MinecraftServer server, Active act, String why) {
        BY_PLAYER.remove(act.a);
        BY_PLAYER.remove(act.b);
        ShowdownMatch.Result r = act.match.result();
        ServerPlayer pa = server.getPlayerList().getPlayer(act.a), pb = server.getPlayerList().getPlayer(act.b);
        ServerPlayer w = r.forfeitedBy().other() == Side.A ? pa : pb;
        if (w != null) ModNetwork.sendTo(w, new ShowdownClosePacket(why + " You win!"));
        act.listener.onFinished(server, pa, pb, r);
    }

    /** A player leaves (closed the screen, disconnected): the other side wins. Returns false if that player isn't in a Showdown match. */
    public static boolean forfeit(MinecraftServer server, UUID leaver, String why) {
        Active act = BY_PLAYER.get(leaver);
        if (act == null) return false;
        act.match.forfeit(act.sideOf(leaver));
        concludeForfeit(server, act, why);
        return true;
    }

    /** Ends a match with no winner (e.g. a player left the playmat): both players are told and their screens close. */
    public static boolean cancel(MinecraftServer server, UUID anyPlayer, String reason) {
        Active act = BY_PLAYER.remove(anyPlayer);
        if (act == null) return false;
        BY_PLAYER.remove(act.a);
        BY_PLAYER.remove(act.b);
        for (UUID id : new UUID[]{act.a, act.b}) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) continue;
            ModNetwork.sendTo(p, new ShowdownClosePacket(reason));
            tell(p, reason);
        }
        act.listener.onCancelled(server, reason);
        return true;
    }

    private static void tell(ServerPlayer p, String text) {
        p.sendSystemMessage(Component.literal(text).withStyle(ChatFormatting.RED));
    }
}
