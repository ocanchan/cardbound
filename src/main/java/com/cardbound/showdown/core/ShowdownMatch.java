package com.cardbound.showdown.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * One Cardbound Showdown match under Universal Battle Rules v0.5: pure rules and state, no Minecraft.
 *
 * Setup: each side's 16-card deck is shuffled and 5 cards are dealt (no extra draw in round 1). Each round:
 * rounds 2-5 start with a 2-card draw; the round's location is revealed (rounds 1-4 a random unused one from A, B, A, B's location deck,
 * round 5 Death Pit); both sides secretly choose two hand cards (Slot 1, Slot 2); when both are locked the two clashes resolve,
 * VP is added, the four played cards go to the bottom of their owners' decks, and the match ends if a side has 5 VP or round 5 is done.
 *
 * Phases: SELECTING (choose cards) -> ROUND_RESULT (the round is resolved, read {@link #lastRound()}; call {@link #nextRound()}) -> ... -> FINISHED.
 * The opponent's choice is only exposed through {@link #lastRound()}, which exists after both sides locked.
 *
 * Open decisions the rules (section 12) leave undecided are NOT given rules here. They can't come up in a normal match: the hand is always 5
 * cards when choosing and the deck never runs out (16 cards, hand 5, played cards go to the bottom). Everything provisional is marked PROVISIONAL.
 */
public final class ShowdownMatch {
    public enum Side { A, B; public Side other() { return this == A ? B : A; } }
    public enum Phase { SELECTING, ROUND_RESULT, FINISHED }
    public enum Submit { OK, INVALID, ALREADY_LOCKED, NOT_SELECTING }
    public enum Outcome { A_WINS, B_WINS, DRAW }

    /** The finished match. {@code forfeitedBy} is null unless a side forfeited, in which case the other side won. */
    public record Result(List<RoundResult> rounds, int vpA, int vpB, Outcome outcome, Side forfeitedBy) {}

    private final List<Card> deckA, deckB;
    private final List<Location> unusedA, unusedB;
    private final List<Integer> pileA = new ArrayList<>(), pileB = new ArrayList<>();   // deck indices, top (next draw) first, bottom last
    private final List<Integer> handA = new ArrayList<>(), handB = new ArrayList<>();   // deck indices, in hand order
    private final Random rng;
    private int round = 0, vpA = 0, vpB = 0;
    private Location location;
    private int[] selA, selB;                                                            // hand positions: [slot1, slot2]; null = not locked
    private Phase phase;
    private RoundResult last;
    private final List<RoundResult> history = new ArrayList<>();
    private Result result;

    public ShowdownMatch(List<Card> deckA, List<Card> deckB, List<Location> locationsA, List<Location> locationsB, Random rng) {
        checkDeck(deckA, "A");
        checkDeck(deckB, "B");
        String pa = LocationDecks.problem(locationsA), pb = LocationDecks.problem(locationsB);
        if (pa != null) throw new IllegalArgumentException("location deck A: " + pa);
        if (pb != null) throw new IllegalArgumentException("location deck B: " + pb);
        this.deckA = List.copyOf(deckA);
        this.deckB = List.copyOf(deckB);
        this.unusedA = new ArrayList<>(locationsA);
        this.unusedB = new ArrayList<>(locationsB);
        this.rng = rng;
        shuffleAndDeal(pileA, handA, deckA.size());
        shuffleAndDeal(pileB, handB, deckB.size());
        beginRound();                                         // round 1: no draw
    }

    private static void checkDeck(List<Card> deck, String who) {
        if (deck == null || deck.size() != ShowdownRules.DECK_SIZE)
            throw new IllegalArgumentException("deck " + who + " must have exactly " + ShowdownRules.DECK_SIZE + " cards");
        for (Card c : deck) if (c == null) throw new IllegalArgumentException("deck " + who + " has an invalid card");
    }

    private void shuffleAndDeal(List<Integer> pile, List<Integer> hand, int size) {
        for (int i = 0; i < size; i++) pile.add(i);
        Collections.shuffle(pile, rng);
        for (int i = 0; i < ShowdownRules.OPENING_HAND; i++) hand.add(pile.remove(0));
    }

    // ---------- reading ----------
    public Phase phase() { return phase; }
    public boolean finished() { return phase == Phase.FINISHED; }
    /** Current round, 1..ROUNDS. */
    public int round() { return round; }
    /** The active location (revealed before cards are chosen). */
    public Location location() { return location; }
    public int vp(Side s) { return s == Side.A ? vpA : vpB; }
    public List<Card> hand(Side s) {
        List<Card> out = new ArrayList<>();
        List<Card> deck = s == Side.A ? deckA : deckB;
        for (int i : (s == Side.A ? handA : handB)) out.add(deck.get(i));
        return out;
    }
    /** For each hand position, the index in the deck list that was submitted (so the caller can map back to item stacks). */
    public int[] handSource(Side s) { return (s == Side.A ? handA : handB).stream().mapToInt(Integer::intValue).toArray(); }
    /** Cards left in the main deck (what a player could draw). */
    public int deckCount(Side s) { return (s == Side.A ? pileA : pileB).size(); }
    public boolean locked(Side s) { return (s == Side.A ? selA : selB) != null; }
    public boolean bothLocked() { return selA != null && selB != null; }
    /** The most recently resolved round, or null before round 1 resolves. */
    public RoundResult lastRound() { return last; }
    public List<RoundResult> history() { return List.copyOf(history); }
    /** The result, or null while the match is still going. */
    public Result result() { return result; }

    // ---------- actions ----------
    /** Locks a side's choice: hand positions for Slot 1 and Slot 2 (two different cards). Resolves the round when both sides are locked. */
    public Submit submit(Side side, int[] handPositions) {
        if (phase != Phase.SELECTING) return Submit.NOT_SELECTING;
        if (locked(side)) return Submit.ALREADY_LOCKED;
        int n = (side == Side.A ? handA : handB).size();
        if (handPositions == null || handPositions.length != ShowdownRules.CLASHES_PER_ROUND) return Submit.INVALID;
        for (int i = 0; i < handPositions.length; i++) {
            int h = handPositions[i];
            if (h < 0 || h >= n) return Submit.INVALID;
            for (int j = 0; j < i; j++) if (handPositions[j] == h) return Submit.INVALID;
        }
        if (side == Side.A) selA = handPositions.clone(); else selB = handPositions.clone();
        if (bothLocked()) resolveRound();
        return Submit.OK;
    }

    /** PROVISIONAL timer fallback (timeout handling is undecided, section 12.4): the first two cards of the hand, Slot 1 then Slot 2. */
    public void autoLock(Side side) {
        if (phase != Phase.SELECTING || locked(side)) return;
        submit(side, new int[]{0, 1});
    }

    /** PROVISIONAL (section 12.4): a side leaves, the other side wins, VP stays as it was. Ignored once the match is finished. */
    public void forfeit(Side side) {
        if (phase == Phase.FINISHED) return;
        finish(side);
    }

    /** Starts the next round after a resolved one. False if the match is over or no round is waiting. */
    public boolean nextRound() {
        if (phase != Phase.ROUND_RESULT) return false;
        beginRound();
        return true;
    }

    // ---------- round flow ----------
    private void beginRound() {
        round++;
        if (round >= 2) {                                      // phase 1: draw (rounds 2-5 only)
            draw(pileA, handA);
            draw(pileB, handB);
        }
        location = pickLocation();                             // phase 2: reveal the location before anyone chooses
        selA = null;
        selB = null;
        phase = Phase.SELECTING;
    }

    private void draw(List<Integer> pile, List<Integer> hand) {
        for (int i = 0; i < ShowdownRules.DRAW_PER_ROUND; i++) {
            // Can't happen: the pile starts at 11, played cards return to the bottom, and each round takes 2 and gives back 2.
            if (pile.isEmpty()) throw new IllegalStateException("main deck ran out (rules section 12.2 is undecided)");
            hand.add(pile.remove(0));
        }
    }

    /** Section 8: rounds 1 and 3 use A's location deck, rounds 2 and 4 use B's, round 5 is Death Pit. Random unused one, removed for the match. */
    private Location pickLocation() {
        if (round >= ShowdownRules.ROUNDS) return Location.DEATH_PIT;
        List<Location> from = round % 2 == 1 ? unusedA : unusedB;
        return from.remove(rng.nextInt(from.size()));
    }

    private void resolveRound() {
        List<ClashResult> clashes = new ArrayList<>();
        List<Integer> usedA = new ArrayList<>(), usedB = new ArrayList<>();
        for (int s = 0; s < ShowdownRules.CLASHES_PER_ROUND; s++) {
            int ia = handA.get(selA[s]), ib = handB.get(selB[s]);
            usedA.add(ia);
            usedB.add(ib);
            ClashResult c = ClashResult.resolve(s, deckA.get(ia), deckB.get(ib), location);   // each clash is independent of the other
            clashes.add(c);
            vpA += c.vpA();
            vpB += c.vpB();
        }
        // phase 8: played cards leave the hand and go to the bottom of their owner's deck (slot order), whether they won, lost or tied
        removeAt(handA, selA);
        removeAt(handB, selB);
        pileA.addAll(usedA);
        pileB.addAll(usedB);
        last = new RoundResult(round, location, List.copyOf(clashes), List.copyOf(usedA), List.copyOf(usedB), vpA, vpB);
        history.add(last);
        phase = Phase.ROUND_RESULT;
        // phase 9 / section 9: only after BOTH clashes: 5 VP, or the last round
        if (vpA >= ShowdownRules.VP_TO_WIN || vpB >= ShowdownRules.VP_TO_WIN || round >= ShowdownRules.ROUNDS) finish(null);
    }

    private static void removeAt(List<Integer> hand, int[] positions) {
        int hi = Math.max(positions[0], positions[1]), lo = Math.min(positions[0], positions[1]);
        hand.remove(hi);                                       // remove the later position first so the earlier one doesn't shift
        hand.remove(lo);
    }

    private void finish(Side forfeitedBy) {
        Outcome o;
        if (forfeitedBy != null) o = forfeitedBy == Side.A ? Outcome.B_WINS : Outcome.A_WINS;
        // Higher VP wins; equal VP is a draw. (If both sides pass 5 VP in the same round, which only Death Pit allows, the higher total wins.)
        else o = vpA > vpB ? Outcome.A_WINS : vpB > vpA ? Outcome.B_WINS : Outcome.DRAW;
        result = new Result(List.copyOf(history), vpA, vpB, o, forfeitedBy);
        phase = Phase.FINISHED;
    }
}
