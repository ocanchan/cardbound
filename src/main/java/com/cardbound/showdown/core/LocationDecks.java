package com.cardbound.showdown.core;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Building and checking location decks (section 2.2): exactly 5 locations, all different, Death Pit not among them. */
public final class LocationDecks {
    private LocationDecks() {}

    /** Null if the deck is valid, otherwise the reason it isn't. */
    public static String problem(List<Location> deck) {
        if (deck == null || deck.size() != ShowdownRules.LOCATION_DECK_SIZE)
            return "a location deck needs exactly " + ShowdownRules.LOCATION_DECK_SIZE + " locations";
        Set<String> ids = new HashSet<>();
        for (Location l : deck) {
            if (l == null) return "a location deck has an invalid location";
            if (l.isDeathPit()) return "Death Pit is not part of a location deck";
            if (!ids.add(l.id())) return "a location deck can't have duplicates (" + l.name() + ")";
        }
        return null;
    }
}
