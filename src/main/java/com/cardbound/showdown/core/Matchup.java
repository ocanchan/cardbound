package com.cardbound.showdown.core;

/**
 * One card's matchup against another. The multipliers are x2, x1 and x0.5. To avoid rounding halves, scores are kept in
 * HALF POINTS (an integer, 2 = one point): Power 5 at x0.5 is exactly 5 half points = 2.5, never rounded.
 */
public enum Matchup {
    ADVANTAGE(4),       // x2   -> power * 2 points = power * 4 half points
    NEUTRAL(2),         // x1
    DISADVANTAGE(1);    // x0.5

    private final int halfPointsPerPower;

    Matchup(int halfPointsPerPower) { this.halfPointsPerPower = halfPointsPerPower; }

    /** The exact score of a card with this base Power, in half points. */
    public int halfPoints(int power) { return power * halfPointsPerPower; }

    /** The multiplier for display: 2, 1 or 0.5. */
    public double multiplier() { return halfPointsPerPower / 2.0; }

    public String multiplierLabel() {
        return switch (this) { case ADVANTAGE -> "x2"; case NEUTRAL -> "x1"; case DISADVANTAGE -> "x0.5"; };
    }

    /** "12", "7", "2.5": half points as shown to players. */
    public static String format(int halfPoints) {
        return halfPoints % 2 == 0 ? Integer.toString(halfPoints / 2) : (halfPoints / 2) + ".5";
    }
}
