package com.cardbound.showdown.core;

/**
 * One resolved clash. Scores are in half points (2 = one Power), so 5 x 0.5 = 2.5 is stored as 5 and never rounded.
 * {@code modA}/{@code modB} are the location's Power changes in half points (already included in the scores).
 */
public record ClashResult(int slot, Card a, Card b, Matchup matchupA, Matchup matchupB, int modA, int modB,
                          int scoreA, int scoreB, int vpA, int vpB) {
    public enum Winner { A, B, TIE }

    public Winner winner() { return scoreA > scoreB ? Winner.A : scoreB > scoreA ? Winner.B : Winner.TIE; }

    /**
     * Section 6, phases 6 and 7: read base Power and classification, apply the matchup (unless the location disables the cycle),
     * apply the location modifier, compare exact final Power, and award the location's VP to the higher side. Equal = no VP.
     */
    public static ClashResult resolve(int slot, Card a, Card b, Location loc) {
        boolean cycle = !loc.effect().cycleDisabled();
        Matchup ma = cycle ? a.type().against(b.type()) : Matchup.NEUTRAL;
        Matchup mb = cycle ? b.type().against(a.type()) : Matchup.NEUTRAL;
        int modA = loc.effect().modifierHalfPoints(a), modB = loc.effect().modifierHalfPoints(b);
        int sa = ma.halfPoints(a.power()) + modA, sb = mb.halfPoints(b.power()) + modB;
        int vpA = sa > sb ? loc.vpPerClash() : 0, vpB = sb > sa ? loc.vpPerClash() : 0;
        return new ClashResult(slot, a, b, ma, mb, modA, modB, sa, sb, vpA, vpB);
    }
}
