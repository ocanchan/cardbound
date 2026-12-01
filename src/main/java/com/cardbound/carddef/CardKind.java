package com.cardbound.carddef;

import java.util.Locale;

/** What a card definition is: a unit card (goes in decks and binders) or a location card (goes in a Deck Box's location slots and the playmat's location slot). */
public enum CardKind {
    UNIT, LOCATION;

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static CardKind parse(String s) {
        String t = s.trim().toLowerCase(Locale.ROOT);
        if (t.equals("unit") || t.equals("card")) return UNIT;
        if (t.equals("location")) return LOCATION;
        throw new IllegalArgumentException("kind '" + s + "' must be \"unit\" or \"location\"");
    }
}
