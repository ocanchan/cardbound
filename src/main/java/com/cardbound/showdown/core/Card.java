package com.cardbound.showdown.core;

/**
 * Everything combat needs to know about a card, and nothing else: id, name, Power 1..5 (its strength tier: fragile 1 .. super 5, hidden from players) and one type.
 * Rarity, foil, grade, slab tier and certificate numbers are deliberately NOT here, so they cannot affect a result.
 */
public record Card(String id, String name, int power, ShowdownType type) {
    public Card {
        if (id == null || id.isEmpty()) throw new IllegalArgumentException("card id is empty");
        if (name == null) name = id;
        if (type == null) throw new IllegalArgumentException("card " + id + " has no type");
        if (!ShowdownRules.validPower(power))
            throw new IllegalArgumentException("card " + id + " has Power " + power + ", must be " + ShowdownRules.MIN_POWER + ".." + ShowdownRules.MAX_POWER);
    }
}
