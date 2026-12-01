package com.cardbound.showdown.core;

/**
 * The match settings, from "Cardbound Showdown: Universal Battle Rules, Draft v0.5" (CARDBOUND_SHOWDOWN_RULES_v0_5.md).
 * Every number the rules fix lives here, so there is one place to change when a later draft changes them.
 */
public final class ShowdownRules {
    private ShowdownRules() {}

    /** A card's Power is its strength tier as a number: fragile 1, weak 2, standard 3, strong 4, super 5 (see CardStrength). */
    public static final int MIN_POWER = 1;
    public static final int MAX_POWER = 5;

    /** Main deck: exactly this many cards (a full Deck Box). */
    public static final int DECK_SIZE = 16;
    /** Cards each player draws to form the opening hand. No extra draw in round 1. */
    public static final int OPENING_HAND = 5;
    /** Cards drawn at the beginning of rounds 2..ROUNDS. */
    public static final int DRAW_PER_ROUND = 2;
    /** Location deck: exactly this many different locations. */
    public static final int LOCATION_DECK_SIZE = 5;

    /** Battle rounds in a full match. The last one is played at Death Pit. */
    public static final int ROUNDS = 5;
    /** Every battle round has exactly two clashes (Slot 1 and Slot 2). */
    public static final int CLASHES_PER_ROUND = 2;

    /** First player to this many VP (after a fully resolved round) wins. */
    public static final int VP_TO_WIN = 5;
    /** VP for winning one clash at a normal location. A tied clash awards nothing. */
    public static final int VP_PER_CLASH = 1;

    /** Seconds each player has to choose two cards. PROVISIONAL: timeout handling is still an open decision (rules section 12.4). */
    public static final int LINEUP_SECONDS = 60;

    public static boolean validPower(int power) { return power >= MIN_POWER && power <= MAX_POWER; }
}
