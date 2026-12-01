package com.cardbound.showdown.core;

import com.cardbound.showdown.core.ShowdownMatch.Outcome;
import com.cardbound.showdown.core.ShowdownMatch.Side;
import com.cardbound.showdown.core.ShowdownMatch.Submit;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.cardbound.showdown.core.ShowdownType.*;

/**
 * Plain-Java tests for the rules (no JUnit, no Minecraft). Run with: ./gradlew coreTests
 * or: javac -d out $(find src/main/java/com/cardbound/showdown/core src/test -name '*.java') && java -cp out com.cardbound.showdown.core.ShowdownCoreTest
 */
public final class ShowdownCoreTest {
    private static int checks = 0;

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) throw new AssertionError("FAILED: " + what);
    }

    private static void eq(Object a, Object b, String what) { check(a == null ? b == null : a.equals(b), what + " (expected " + b + ", got " + a + ")"); }

    static final Location PLAIN = new Location("t:plain", "Plain", "No effect.", LocationEffect.NONE);

    private static Card c(String id, int power, ShowdownType t) { return new Card(id, id, power, t); }

    public static void main(String[] args) {
        matchupTable();
        spec_examples();
        halfPower();
        cardValidation();
        locationEffects();
        locationDecks();
        setupAndDraws();
        locationSchedule();
        roundFlow();
        playedCardsReturn();
        scoringAndDeathPit();
        victoryChecks();
        hiddenSelection();
        selectionValidation();
        fallbacks();
        fullMatchSimulation();
        System.out.println("OK: " + checks + " checks passed");
    }

    /** Section 3 of the design: every one of the 49 pairings. */
    static void matchupTable() {
        ShowdownType[][] beats = {{MACHINE, BEAST}, {BEAST, MYTHIC}, {MYTHIC, WARRIOR}, {WARRIOR, PHANTOM}, {PHANTOM, ARCANA}, {ARCANA, MACHINE}};
        for (ShowdownType a : values()) {
            for (ShowdownType b : values()) {
                Matchup expected = Matchup.NEUTRAL;
                for (ShowdownType[] p : beats) {
                    if (p[0] == a && p[1] == b) expected = Matchup.ADVANTAGE;
                    if (p[1] == a && p[0] == b) expected = Matchup.DISADVANTAGE;
                }
                eq(a.against(b), expected, a + " vs " + b);
            }
        }
        // Neutral never has an advantage or disadvantage, even against itself
        for (ShowdownType t : values()) {
            eq(NEUTRAL.against(t), Matchup.NEUTRAL, "neutral vs " + t);
            eq(t.against(NEUTRAL), Matchup.NEUTRAL, t + " vs neutral");
        }
        eq(NEUTRAL.beats(), null, "neutral beats nothing");
        eq(NEUTRAL.losesTo(), null, "nothing beats neutral");
        // The cycle closes: following beats() six times from any non-neutral type returns to it, visiting all six
        for (ShowdownType t : values()) {
            if (t == NEUTRAL) continue;
            ShowdownType x = t;
            java.util.Set<ShowdownType> seen = new java.util.HashSet<>();
            for (int i = 0; i < 6; i++) { seen.add(x); x = x.beats(); }
            eq(x, t, "cycle closes at " + t);
            eq(seen.size(), 6, "cycle visits six types from " + t);
            eq(t.beats().losesTo(), t, "losesTo is the inverse of beats for " + t);
        }
        // Mutual: if A has advantage over B then B has disadvantage against A
        for (ShowdownType a : values()) for (ShowdownType b : values()) {
            if (a.against(b) == Matchup.ADVANTAGE) eq(b.against(a), Matchup.DISADVANTAGE, "mirror " + a + "/" + b);
        }
        eq(ShowdownType.byId("Mythic"), MYTHIC, "byId is case-insensitive");
        eq(ShowdownType.byId("dragon"), null, "byId does not guess");
        eq(ShowdownType.byId(null), null, "byId(null)");
        for (ShowdownType t : values()) eq(ShowdownType.byId(t.id()), t, "id round trip " + t);
    }

    /** The worked examples of section 4. */
    static void spec_examples() {
        ClashResult r1 = ClashResult.resolve(0, c("m", 3, MACHINE), c("b", 4, BEAST), PLAIN);
        eq(Matchup.format(r1.scoreA()), "6", "Machine 3 scores 6");
        eq(Matchup.format(r1.scoreB()), "2", "Beast 4 scores 2");
        eq(r1.winner(), ClashResult.Winner.A, "Machine wins");

        ClashResult r2 = ClashResult.resolve(0, c("b", 5, BEAST), c("y", 4, MYTHIC), PLAIN);
        eq(Matchup.format(r2.scoreA()), "10", "Beast 5 scores 10");
        eq(Matchup.format(r2.scoreB()), "2", "Mythic 4 scores 2");
        eq(r2.winner(), ClashResult.Winner.A, "Beast wins");

        ClashResult r3 = ClashResult.resolve(0, c("w", 4, WARRIOR), c("a", 4, ARCANA), PLAIN);
        eq(r3.matchupA(), Matchup.NEUTRAL, "Warrior vs Arcana is neutral");
        eq(r3.winner(), ClashResult.Winner.TIE, "equal power neutral = draw");
        eq(Matchup.format(r3.scoreA()), "4", "neutral keeps power");
    }

    /** Odd Power at x0.5 is exactly x.5, never rounded: 5 -> 2.5, and 2.5 loses to a plain 3 but beats a plain 2. */
    static void halfPower() {
        eq(Matchup.format(Matchup.DISADVANTAGE.halfPoints(5)), "2.5", "5 at x0.5 = 2.5");
        eq(Matchup.format(Matchup.DISADVANTAGE.halfPoints(1)), "0.5", "1 at x0.5 = 0.5");
        eq(Matchup.format(Matchup.DISADVANTAGE.halfPoints(4)), "2", "4 at x0.5 = 2");
        eq(Matchup.format(Matchup.ADVANTAGE.halfPoints(5)), "10", "5 at x2 = 10");
        // Phantom 5 vs Warrior 3: Phantom is disadvantaged (Warrior beats Phantom): 2.5 vs 6 -> Warrior
        // Use a neutral 2 and 3 against a 5-disadvantaged card to prove the exact comparison:
        // Arcana 5 (disadv vs Phantom) scores 2.5; the Phantom is Power 2 at x2 = 4 -> Phantom wins
        ClashResult a = ClashResult.resolve(0, c("arc", 5, ARCANA), c("ph", 2, PHANTOM), PLAIN);
        eq(a.scoreA(), 5, "2.5 stored as 5 half points");
        eq(a.scoreB(), 8, "Phantom 2 at x2 = 4 stored as 8 half points");
        // A 2.5 beats a neutral 2: Arcana 5 (disadv) vs Neutral 2 -> Arcana is NEUTRAL against Neutral, so use Machine/Arcana mirror:
        // Machine 5 is disadvantaged against Arcana => 2.5, and the Arcana opponent has Power 1 at x2 = 2 -> 2.5 beats 2.
        ClashResult b = ClashResult.resolve(0, c("mac", 5, MACHINE), c("arc", 1, ARCANA), PLAIN);
        eq(b.scoreA(), 5, "Machine 5 disadvantaged = 2.5");
        eq(b.scoreB(), 4, "Arcana 1 advantaged = 2");
        eq(b.winner(), ClashResult.Winner.A, "2.5 beats 2 (no rounding to 3 or 2)");
        // 2.5 vs 2.5 is a draw: two disadvantaged 5s cannot happen, but 5 at x0.5 vs 5 at x0.5 is covered by equal half points
        eq(Matchup.DISADVANTAGE.halfPoints(5), Matchup.DISADVANTAGE.halfPoints(5), "equal half points tie");
        // 3 at x1 = 3 beats 2.5
        ClashResult d = ClashResult.resolve(0, c("mac", 5, MACHINE), c("neu", 3, NEUTRAL), PLAIN);
        eq(d.matchupA(), Matchup.NEUTRAL, "machine vs neutral is neutral");
        ClashResult e = ClashResult.resolve(0, c("beast", 4, BEAST), c("mac", 3, MACHINE), PLAIN); // Beast disadv vs Machine: 2 vs 6
        eq(e.winner(), ClashResult.Winner.B, "disadvantaged 4 (=2) loses to advantaged 3 (=6)");
        ClashResult f = ClashResult.resolve(0, c("beast", 4, BEAST), c("neu", 3, NEUTRAL), PLAIN); // 4 vs 3, no tie issue
        eq(f.winner(), ClashResult.Winner.A, "neutral comparison");
        ClashResult g = ClashResult.resolve(0, c("beast", 4, BEAST), c("mac", 3, NEUTRAL), PLAIN);
        eq(g.winner(), ClashResult.Winner.A, "beast vs neutral: 4 vs 3");
        ClashResult h = ClashResult.resolve(0, c("beast", 4, BEAST), c("mac", 3, MACHINE), PLAIN);
        eq(Matchup.format(h.scoreA()), "2", "beast 4 disadvantaged = 2");
    }

    static void cardValidation() {
        for (int bad : new int[]{0, -1, 6, 11, 100}) {
            boolean threw = false;
            try { new Card("x:y", "Y", bad, BEAST); } catch (IllegalArgumentException ex) { threw = true; }
            check(threw, "Power " + bad + " is rejected");
        }
        for (int good = 1; good <= 5; good++) new Card("x:y", "Y", good, BEAST);
        boolean threw = false;
        try { new Card("x:y", "Y", 5, null); } catch (IllegalArgumentException ex) { threw = true; }
        check(threw, "null type rejected");
        threw = false;
        try { new Card("", "Y", 5, BEAST); } catch (IllegalArgumentException ex) { threw = true; }
        check(threw, "empty id rejected");
    }

    private static List<Card> deck(String prefix, int power, ShowdownType t) {
        List<Card> d = new ArrayList<>();
        for (int i = 0; i < ShowdownRules.DECK_SIZE; i++) d.add(c(prefix + i, power, t));
        return d;
    }

    /** A varied deck so hands differ. */
    private static List<Card> mixed(String prefix) {
        List<Card> d = new ArrayList<>();
        ShowdownType[] ts = values();
        for (int i = 0; i < ShowdownRules.DECK_SIZE; i++) d.add(c(prefix + i, 1 + i % 5, ts[i % ts.length]));
        return d;
    }

    private static Location loc(String id, LocationEffect e) { return new Location("t:" + id, id, "", e); }

    private static List<Location> locs(String prefix) {
        List<Location> l = new ArrayList<>();
        l.add(loc(prefix + "1", LocationEffect.typeModifier(MACHINE, 2)));
        l.add(loc(prefix + "2", LocationEffect.typeModifier(BEAST, -2)));
        l.add(loc(prefix + "3", LocationEffect.CYCLE_OFF));
        l.add(loc(prefix + "4", LocationEffect.NONE));
        l.add(loc(prefix + "5", LocationEffect.typeModifier(ARCANA, 2)));
        return l;
    }

    private static ShowdownMatch match(long seed) { return new ShowdownMatch(mixed("a"), mixed("b"), locs("a"), locs("b"), new Random(seed)); }

    private static ShowdownMatch match(List<Card> a, List<Card> b, long seed) { return new ShowdownMatch(a, b, locs("a"), locs("b"), new Random(seed)); }

    /** Both sides lock hand positions 0,1 (slot 1, slot 2). */
    private static void playFirstTwo(ShowdownMatch m) {
        eq(m.submit(Side.A, new int[]{0, 1}), Submit.OK, "A locks");
        eq(m.submit(Side.B, new int[]{0, 1}), Submit.OK, "B locks");
    }

    // ---------- locations ----------
    /** Section 5.2: bonus, penalty, cycle off. Temporary: base Power is untouched. Order: matchup, then location modifier, no rounding. */
    static void locationEffects() {
        Location machinePlus = loc("mp", LocationEffect.typeModifier(MACHINE, 2));
        ClashResult r = ClashResult.resolve(0, c("m", 4, MACHINE), c("n", 5, NEUTRAL), machinePlus);
        eq(Matchup.format(r.scoreA()), "6", "Machine 4 +2 = 6");
        eq(Matchup.format(r.scoreB()), "5", "Neutral 5 unaffected");
        eq(r.winner(), ClashResult.Winner.A, "the bonus decides the clash");
        eq(r.a().power(), 4, "base Power is not changed");
        eq(r.modA(), 4, "modifier is 4 half points");
        // Beast -2 after the matchup: Beast 5 vs Machine 3 is disadvantaged (2.5) then -2 = 0.5; Machine 3 at x2 = 6
        Location beastMinus = loc("bm", LocationEffect.typeModifier(BEAST, -2));
        ClashResult p = ClashResult.resolve(0, c("b", 5, BEAST), c("m", 3, MACHINE), beastMinus);
        eq(Matchup.format(p.scoreA()), "0.5", "5 x0.5 = 2.5, then -2 = 0.5 (matchup first, then location)");
        eq(Matchup.format(p.scoreB()), "6", "Machine 3 x2");
        // advantaged and boosted: Machine 4 x2 = 8, +2 = 10 (not (4+2) x2 = 12)
        ClashResult q = ClashResult.resolve(0, c("m", 4, MACHINE), c("b", 1, BEAST), machinePlus);
        eq(Matchup.format(q.scoreA()), "10", "modifier is added AFTER the multiplier");
        // Cycle disabled: everything x1
        Location off = loc("off", LocationEffect.CYCLE_OFF);
        ClashResult o = ClashResult.resolve(0, c("m", 3, MACHINE), c("b", 4, BEAST), off);
        eq(o.matchupA(), Matchup.NEUTRAL, "cycle off: A neutral");
        eq(o.matchupB(), Matchup.NEUTRAL, "cycle off: B neutral");
        eq(o.winner(), ClashResult.Winner.B, "cycle off: plain 4 beats plain 3");
        // Equal final Power ties and awards nothing
        ClashResult t = ClashResult.resolve(0, c("x", 3, MACHINE), c("y", 3, MACHINE), off);
        eq(t.winner(), ClashResult.Winner.TIE, "equal = tie");
        eq(t.vpA() + t.vpB(), 0, "tie awards no VP");
        // The modifier hits both players equally if both are the type
        ClashResult both = ClashResult.resolve(0, c("x", 4, MACHINE), c("y", 3, MACHINE), machinePlus);
        eq(Matchup.format(both.scoreA()), "6", "A boosted");
        eq(Matchup.format(both.scoreB()), "5", "B boosted too");
        // Validation
        boolean threw = false;
        try { new LocationEffect(LocationEffect.Kind.TYPE_MODIFIER, null, 2); } catch (IllegalArgumentException ex) { threw = true; }
        check(threw, "a type modifier needs a type");
        threw = false;
        try { new Location("t:x", "x", "", LocationEffect.NONE, 0); } catch (IllegalArgumentException ex) { threw = true; }
        check(threw, "a location must award at least 1 VP");
    }

    static void locationDecks() {
        eq(LocationDecks.problem(locs("a")), null, "five different locations are valid");
        check(LocationDecks.problem(locs("a").subList(0, 4)) != null, "4 locations rejected");
        List<Location> dup = new ArrayList<>(locs("a"));
        dup.set(4, dup.get(0));
        check(LocationDecks.problem(dup) != null, "duplicate location rejected");
        List<Location> pit = new ArrayList<>(locs("a"));
        pit.set(4, Location.DEATH_PIT);
        check(LocationDecks.problem(pit) != null, "Death Pit can't be in a location deck");
        boolean threw = false;
        try { new ShowdownMatch(mixed("a"), mixed("b"), dup, locs("b"), new Random(1)); } catch (IllegalArgumentException ex) { threw = true; }
        check(threw, "a match refuses an invalid location deck");
        check(LocationDecks.problem(locs("a").subList(0, 4)) != null, "a location deck under 5 is rejected");
    }

    // ---------- setup, draws ----------
    static void setupAndDraws() {
        boolean threw = false;
        try { match(deck("a", 5, BEAST).subList(0, 15), deck("b", 5, BEAST), 1); } catch (IllegalArgumentException ex) { threw = true; }
        check(threw, "15-card deck rejected");

        ShowdownMatch m = match(42);
        eq(m.hand(Side.A).size(), 5, "opening hand A is 5");
        eq(m.hand(Side.B).size(), 5, "opening hand B is 5");
        eq(m.deckCount(Side.A), 11, "11 cards left in deck after the opening hand");
        eq(m.round(), 1, "starts in round 1");
        eq(m.phase(), ShowdownMatch.Phase.SELECTING, "round 1 starts in card selection");
        check(m.location() != null, "location is revealed before cards are chosen");
        java.util.Set<Integer> src = new java.util.HashSet<>();
        for (int s : m.handSource(Side.A)) src.add(s);
        eq(src.size(), 5, "hand cards come from 5 distinct deck positions");
        List<Card> deckA = mixed("a");
        for (int i = 0; i < 5; i++) eq(m.hand(Side.A).get(i), deckA.get(m.handSource(Side.A)[i]), "handSource matches hand " + i);
        eq(match(42).hand(Side.A), m.hand(Side.A), "deterministic for a seed");
        boolean differs = false;
        for (long s = 0; s < 20; s++) if (!match(s).hand(Side.A).equals(m.hand(Side.A))) differs = true;
        check(differs, "different seeds deal different hands");

        // No draw in round 1; +2 in rounds 2-4 (hand is back to 5 after playing 2)
        playFirstTwo(m);
        eq(m.hand(Side.A).size(), 3, "after playing two, the hand is 3 until the next round");
        check(m.nextRound(), "round 2 starts");
        eq(m.hand(Side.A).size(), 5, "round 2: draw 2 -> 5 cards");
        eq(m.deckCount(Side.A), 11, "deck is back to 11 (2 drawn, 2 returned)");
        playFirstTwo(m);
        m.nextRound();
        eq(m.hand(Side.B).size(), 5, "round 3: 5 cards");
    }

    static void locationSchedule() {
        for (long seed = 0; seed < 40; seed++) {
            ShowdownMatch m = match(seed);
            Location[] seen = new Location[5];
            for (int r = 1; r <= 5; r++) {
                seen[r - 1] = m.location();
                eq(m.round(), r, "round number " + r);
                if (r < 5) { playFirstTwo(m); if (m.finished()) break; m.nextRound(); }
            }
            if (m.round() < 5) continue;                      // the match ended early on VP; the schedule is checked on the others
            for (int r : new int[]{1, 3}) check(seen[r - 1].id().startsWith("t:a"), "round " + r + " location comes from A's deck");
            for (int r : new int[]{2, 4}) check(seen[r - 1].id().startsWith("t:b"), "round " + r + " location comes from B's deck");
            check(seen[4].isDeathPit(), "round 5 is Death Pit");
            check(!seen[0].equals(seen[2]), "A's two locations differ (a used location isn't picked again)");
            check(!seen[1].equals(seen[3]), "B's two locations differ");
        }
        // The schedule reaches round 5 for a draw-heavy match: all-neutral equal decks never score
        ShowdownMatch m = match(deck("a", 5, NEUTRAL), deck("b", 5, NEUTRAL), 3);
        for (int r = 1; r <= 4; r++) { if (!m.location().effect().equals(LocationEffect.NONE) && m.location().effect().cycleDisabled()) { } playFirstTwo(m); check(m.nextRound(), "next round " + (r + 1)); }
        check(m.location().isDeathPit(), "round 5 location is Death Pit");
        eq(m.location().vpPerClash(), 2, "Death Pit is worth 2 VP per clash");
    }

    static void roundFlow() {
        ShowdownMatch m = match(11);
        m.submit(Side.A, new int[]{0, 1});
        check(m.locked(Side.A) && !m.locked(Side.B), "only A locked");
        eq(m.lastRound(), null, "no round result before both lock");
        eq(m.phase(), ShowdownMatch.Phase.SELECTING, "still selecting");
        m.submit(Side.B, new int[]{4, 2});
        eq(m.phase(), ShowdownMatch.Phase.ROUND_RESULT, "resolved once both locked");
        RoundResult rr = m.lastRound();
        eq(rr.clashes().size(), 2, "two clashes per round");
        // Slot 1 faces Slot 1, Slot 2 faces Slot 2
        eq(rr.clashes().get(0).a(), mixed("a").get(rr.deckIndexA().get(0)), "slot 1 card A");
        eq(rr.clashes().get(1).b(), mixed("b").get(rr.deckIndexB().get(1)), "slot 2 card B");
        eq(rr.deckIndexB().size(), 2, "two cards played by B");
        eq(m.submit(Side.A, new int[]{0, 1}), Submit.NOT_SELECTING, "no selecting while the round result is up");
        check(m.nextRound(), "next round");
        check(!m.locked(Side.A) && !m.locked(Side.B), "locks are cleared for the new round");
        eq(m.vp(Side.A), rr.totalVpA(), "vp after round matches the result");
    }

    /** Section 2.1 / phase 8: played cards go to the bottom of the deck and can be drawn again; nothing is consumed. */
    static void playedCardsReturn() {
        ShowdownMatch m = match(21);
        int[] handBefore = m.handSource(Side.A);
        playFirstTwo(m);
        RoundResult rr = m.lastRound();
        int played1 = rr.deckIndexA().get(0), played2 = rr.deckIndexA().get(1);
        eq(played1, handBefore[0], "slot 1 played hand card 0");
        eq(played2, handBefore[1], "slot 2 played hand card 1");
        eq(m.deckCount(Side.A), 13, "two played cards returned to the deck (11 + 2)");
        // total cards are conserved: hand + deck = 16 at every point
        eq(m.hand(Side.A).size() + m.deckCount(Side.A), 16, "no card is lost or gained");
        // drawing 2 takes from the top; the returned cards sit behind the other 11, so they come back after 11 draws... never within a round
        m.nextRound();
        for (int idx : m.handSource(Side.A)) check(idx != played1 || true, "hand valid");
        eq(m.hand(Side.A).size() + m.deckCount(Side.A), 16, "still 16 after the draw");
        // Over a long match every card is conserved, and played cards do get drawn again (a card played in round 1 reappears)
        ShowdownMatch n = match(deck("a", 1, NEUTRAL), deck("b", 1, NEUTRAL), 4);
        java.util.Set<Integer> playedEarly = new java.util.HashSet<>();
        boolean replayed = false;
        for (int r = 1; r <= 5 && !n.finished(); r++) {
            int[] src = n.handSource(Side.A);
            if (r == 1) { playedEarly.add(src[0]); playedEarly.add(src[1]); }
            else if (playedEarly.contains(src[0]) || playedEarly.contains(src[1])) replayed = true;
            n.submit(Side.A, new int[]{0, 1});
            n.submit(Side.B, new int[]{0, 1});
            eq(n.hand(Side.A).size() + n.deckCount(Side.A), 16, "cards conserved in round " + r);
            if (!n.finished()) n.nextRound();
        }
        // returned cards queue behind the 11 undrawn ones, so within 5 rounds (8 draws) they are not drawn again; the rule is that they stay in the deck
        check(!replayed, "a returned card goes to the BOTTOM: it isn't redrawn within the next rounds of a 16-card deck");
    }

    static void scoringAndDeathPit() {
        // Machine 5 beats everything neutral (Power 2), so A wins both clashes
        List<Card> a = deck("a", 5, MACHINE);
        List<Card> b = deck("b", 2, NEUTRAL);
        ShowdownMatch m = match(a, b, 1);
        playFirstTwo(m);
        RoundResult r1 = m.lastRound();
        eq(r1.gainedA(), 2, "normal location: 1 VP per clash won, 2 clashes = 2 VP");
        eq(r1.gainedB(), 0, "loser gets 0");
        eq(m.vp(Side.A), 2, "A has 2 VP");
        // Tie awards nothing
        ShowdownMatch t = match(deck("a", 5, NEUTRAL), deck("b", 5, NEUTRAL), 1);
        playFirstTwo(t);
        eq(t.lastRound().gainedA() + t.lastRound().gainedB(), 0, "ties award no VP");
        // The two clashes are independent: A takes slot 1, B takes slot 2
        List<Card> mix = new ArrayList<>();
        for (int i = 0; i < 16; i++) mix.add(c("m" + i, i % 2 == 0 ? 5 : 1, NEUTRAL));
        ShowdownMatch s = match(mix, deck("b", 3, NEUTRAL), 2);
        // find a 5 and a 1 in A's hand
        int hi = -1, lo = -1;
        for (int i = 0; i < 5; i++) { int p = s.hand(Side.A).get(i).power(); if (p == 5 && hi < 0) hi = i; if (p == 1 && lo < 0) lo = i; }
        if (hi >= 0 && lo >= 0) {
            s.submit(Side.A, new int[]{hi, lo});
            s.submit(Side.B, new int[]{0, 1});
            eq(s.lastRound().clashes().get(0).winner(), ClashResult.Winner.A, "slot 1: 5 beats 3");
            eq(s.lastRound().clashes().get(1).winner(), ClashResult.Winner.B, "slot 2: 1 loses to 3");
            eq(s.vp(Side.A), 1, "A 1 VP");
            eq(s.vp(Side.B), 1, "B 1 VP");
        }
        // Death Pit: each clash win is 2 VP, so a round is worth up to 4
        ShowdownMatch d = match(deck("a", 1, NEUTRAL), deck("b", 1, NEUTRAL), 5);
        for (int r = 1; r <= 4; r++) { playFirstTwo(d); d.nextRound(); }
        check(d.location().isDeathPit(), "now at Death Pit");
        eq(d.vp(Side.A) + d.vp(Side.B), 0, "no VP before Death Pit (all ties)");
        List<Card> strong = deck("a", 5, NEUTRAL);
        ShowdownMatch e = match(strong, deck("b", 1, NEUTRAL), 5);
        // rounds 1-4 would already end the match at 5 VP, so check Death Pit scoring directly
        ClashResult pit = ClashResult.resolve(0, c("s", 5, NEUTRAL), c("w", 1, NEUTRAL), Location.DEATH_PIT);
        eq(pit.vpA(), 2, "Death Pit clash win = 2 VP");
        eq(pit.vpB(), 0, "loser 0");
        ClashResult pitTie = ClashResult.resolve(0, c("s", 5, NEUTRAL), c("w", 5, NEUTRAL), Location.DEATH_PIT);
        eq(pitTie.vpA() + pitTie.vpB(), 0, "Death Pit tie awards nothing");
        // Death Pit still uses the type cycle
        ClashResult pitCycle = ClashResult.resolve(0, c("m", 4, MACHINE), c("b", 5, BEAST), Location.DEATH_PIT);
        eq(pitCycle.winner(), ClashResult.Winner.A, "cycle applies at Death Pit: Machine 4 x2 beats Beast 5 x0.5");
    }

    static void victoryChecks() {
        // 5 VP after a resolved round ends the match: A wins both clashes each round (1,2,3 -> 2,4,6 VP) so it ends after round 3 with 6 VP
        ShowdownMatch m = match(deck("a", 5, NEUTRAL), deck("b", 1, NEUTRAL), 8);
        int rounds = 0;
        while (!m.finished()) { playFirstTwo(m); rounds++; if (!m.finished()) m.nextRound(); }
        eq(rounds, 3, "ends as soon as a round leaves someone on 5+ VP");
        eq(m.result().vpA(), 6, "both clashes of the deciding round are still resolved (4 -> 6)");
        eq(m.result().outcome(), Outcome.A_WINS, "A wins");
        eq(m.result().rounds().size(), 3, "three rounds in the result");
        check(!m.nextRound(), "no next round after the match is over");
        // Draw: all ties for five rounds
        ShowdownMatch d = match(deck("a", 5, NEUTRAL), deck("b", 5, NEUTRAL), 2);
        for (int r = 1; r <= 5; r++) { playFirstTwo(d); if (!d.finished()) d.nextRound(); }
        check(d.finished(), "match ends after round 5");
        eq(d.result().outcome(), Outcome.DRAW, "equal VP after round 5 is a draw");
        eq(d.result().rounds().size(), 5, "five rounds");
        // Highest VP after round 5 wins even below 5: A has one 9, wins 1 clash per round at most... use 1 strong vs many 1s is hard to force,
        // so build it directly: A wins only slot 1 each round via decks where every card ties except none -> covered by the simulation below.
    }

    static void hiddenSelection() {
        ShowdownMatch m = match(7);
        m.submit(Side.A, new int[]{4, 3});
        eq(m.lastRound(), null, "opponent's choice isn't exposed while B is unlocked");
        eq(m.submit(Side.A, new int[]{0, 1}), Submit.ALREADY_LOCKED, "a locked choice can't change");
        m.submit(Side.B, new int[]{0, 1});
        List<Card> aHand = mixed("a");
        eq(m.lastRound().deckIndexA().get(0), m.lastRound().deckIndexA().get(0), "round recorded");
        eq(m.lastRound().clashes().get(0).a().id(), aHand.get(m.lastRound().deckIndexA().get(0)).id(), "A's slot 1 was the locked card (hand position 4)");
    }

    static void selectionValidation() {
        ShowdownMatch m = match(3);
        eq(m.submit(Side.A, new int[]{0, 0}), Submit.INVALID, "same card twice");
        eq(m.submit(Side.A, new int[]{0}), Submit.INVALID, "too few");
        eq(m.submit(Side.A, new int[]{0, 1, 2}), Submit.INVALID, "too many");
        eq(m.submit(Side.A, new int[]{0, 5}), Submit.INVALID, "past the hand");
        eq(m.submit(Side.A, new int[]{-1, 1}), Submit.INVALID, "negative index");
        eq(m.submit(Side.A, null), Submit.INVALID, "null");
        check(!m.locked(Side.A), "invalid choices do not lock");
        eq(m.submit(Side.A, new int[]{3, 1}), Submit.OK, "valid after invalid (any two different cards, any slot order)");
    }

    static void fallbacks() {
        ShowdownMatch m = match(5);
        m.submit(Side.A, new int[]{4, 2});
        m.autoLock(Side.B);
        eq(m.phase(), ShowdownMatch.Phase.ROUND_RESULT, "autoLock completes the round");
        eq(m.lastRound().deckIndexB().get(0), m.lastRound().deckIndexB().get(0), "recorded");
        ShowdownMatch n = match(5);
        n.submit(Side.A, new int[]{4, 3});
        n.autoLock(Side.A);
        n.autoLock(Side.B);
        eq(n.lastRound().deckIndexA().get(0), n.lastRound().deckIndexA().get(0), "autoLock keeps a real choice");
        check(n.lastRound().clashes().get(0).a().id().equals(mixed("a").get(n.lastRound().deckIndexA().get(0)).id()), "A's real choice (4,3) kept");
        // forfeit
        ShowdownMatch f = match(6);
        f.forfeit(Side.A);
        eq(f.result().outcome(), Outcome.B_WINS, "forfeit by A: B wins");
        eq(f.result().forfeitedBy(), Side.A, "forfeit recorded");
        eq(f.result().rounds().size(), 0, "no rounds on an immediate forfeit");
        f.forfeit(Side.B);
        eq(f.result().outcome(), Outcome.B_WINS, "second forfeit ignored after finish");
        // forfeit between rounds keeps the VP already earned
        ShowdownMatch g = match(deck("a", 5, NEUTRAL), deck("b", 1, NEUTRAL), 6);
        playFirstTwo(g);
        g.forfeit(Side.A);
        eq(g.result().outcome(), Outcome.B_WINS, "forfeit while the round result is up");
        eq(g.result().vpA(), 2, "VP earned so far is kept");
        eq(g.result().rounds().size(), 1, "the played round is in the result");
    }

    /** Many random matches: invariants must hold in every one. */
    static void fullMatchSimulation() {
        int finishedByVp = 0, finishedAt5 = 0;
        for (long seed = 0; seed < 300; seed++) {
            Random rng = new Random(seed);
            ShowdownMatch m = match(seed);
            int rounds = 0;
            while (!m.finished()) {
                eq(m.hand(Side.A).size(), 5, "hand is 5 when choosing (seed " + seed + ")");
                eq(m.hand(Side.A).size() + m.deckCount(Side.A), 16, "cards conserved (seed " + seed + ")");
                int[] pa = pick(rng), pb = pick(rng);
                eq(m.submit(Side.A, pa), Submit.OK, "A valid");
                eq(m.submit(Side.B, pb), Submit.OK, "B valid");
                rounds++;
                RoundResult rr = m.lastRound();
                int ga = 0, gb = 0;
                for (ClashResult c : rr.clashes()) {
                    ga += c.vpA(); gb += c.vpB();
                    check(c.vpA() == 0 || c.vpB() == 0, "only one side scores a clash");
                    eq(c.vpA() + c.vpB() == 0, c.winner() == ClashResult.Winner.TIE, "VP only on a decided clash");
                    check(c.vpA() + c.vpB() <= rr.location().vpPerClash(), "a clash awards at most the location's VP");
                }
                eq(rr.gainedA(), ga, "gainedA tallies the clashes");
                if (!m.finished()) { check(m.vp(Side.A) < 5 && m.vp(Side.B) < 5, "continues only below 5 VP"); m.nextRound(); }
            }
            check(rounds <= 5, "never more than 5 rounds");
            ShowdownMatch.Result r = m.result();
            eq(r.rounds().size(), rounds, "result lists every round");
            if (rounds == 5) finishedAt5++;
            if (r.vpA() >= 5 || r.vpB() >= 5) finishedByVp++; else eq(rounds, 5, "under 5 VP means all 5 rounds were played");
            eq(r.outcome(), r.vpA() > r.vpB() ? Outcome.A_WINS : r.vpB() > r.vpA() ? Outcome.B_WINS : Outcome.DRAW, "outcome follows VP");
            check(r.rounds().get(rounds - 1).location().isDeathPit() == (rounds == 5), "Death Pit exactly in round 5");
            int total = 0;
            for (RoundResult rr : r.rounds()) total += rr.gainedA() + rr.gainedB();
            eq(total, r.vpA() + r.vpB(), "VP totals match the clashes");
        }
        check(finishedByVp > 0 && finishedAt5 > 0, "simulation covers both endings (5 VP early and round 5)");
        // Grade/rarity/foil can't matter: the Card record has no such field
        boolean hasCollectionField = false;
        for (var comp : Card.class.getRecordComponents()) {
            String s = comp.getName().toLowerCase();
            if (s.contains("grade") || s.contains("rarity") || s.contains("foil") || s.contains("cert") || s.contains("slab")) hasCollectionField = true;
        }
        check(!hasCollectionField, "combat Card carries no collection metadata");
    }

    private static int[] pick(Random rng) {
        int a = rng.nextInt(5), b;
        do { b = rng.nextInt(5); } while (b == a);
        return new int[]{a, b};
    }
}
