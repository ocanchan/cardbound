package com.cardbound.api;

import java.util.List;

/** A card's profile for card games: cost, attack, health and its abilities. */
public record CardProfile(int cost, int attack, int health, List<AbilityDef> abilities) {
    /** True if the card has a PASSIVE ability with this engine keyword. */
    public boolean hasPassive(String keyword) {
        for (AbilityDef a : abilities) if (a.timing == AbilityDef.Timing.PASSIVE && keyword.equals(a.passive)) return true;
        return false;
    }
}
