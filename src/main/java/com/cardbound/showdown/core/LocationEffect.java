package com.cardbound.showdown.core;

/**
 * What a location does to a round. Section 5.2 gives three example kinds, and the effect catalog is still an open decision
 * (section 12.3), so only those three exist. Only one location is active per round, so effects never stack.
 * Order inside a clash (section 6, phase 6): classification matchup first, then the location modifier, no rounding.
 */
public record LocationEffect(Kind kind, ShowdownType type, int power) {
    public enum Kind {
        /** Nothing (Death Pit changes the VP instead). */
        NONE,
        /** Cards of {@code type} get {@code power} added (negative = penalty) this round. Temporary: the card's base Power never changes. */
        TYPE_MODIFIER,
        /** The classification advantage cycle is off this round: every matchup is x1. */
        CYCLE_DISABLED
    }

    public LocationEffect {
        if (kind == null) throw new IllegalArgumentException("effect kind is null");
        if (kind == Kind.TYPE_MODIFIER && type == null) throw new IllegalArgumentException("a type modifier needs a type");
    }

    public static final LocationEffect NONE = new LocationEffect(Kind.NONE, null, 0);
    public static final LocationEffect CYCLE_OFF = new LocationEffect(Kind.CYCLE_DISABLED, null, 0);

    public static LocationEffect typeModifier(ShowdownType type, int power) { return new LocationEffect(Kind.TYPE_MODIFIER, type, power); }

    public boolean cycleDisabled() { return kind == Kind.CYCLE_DISABLED; }

    /** The Power change for this card, in half points (see {@link Matchup#format}). */
    public int modifierHalfPoints(Card c) {
        return kind == Kind.TYPE_MODIFIER && c.type() == type ? power * 2 : 0;
    }
}
