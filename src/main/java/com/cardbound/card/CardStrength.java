package com.cardbound.card;

import java.util.Random;

/**
 * How strong ONE copy of a card is in a Showdown: fragile &lt; weak &lt; standard &gt; strong &gt; super. PUBLIC API.
 * It is rolled when the copy is pulled from a pack and stored on the stack ({@link CardMeta#STRENGTH}), so two copies of the same
 * card can differ. Players never see it: no screen, tooltip or packet shows the tier or its number. The number
 * ({@link #power()}) is what the combat rules use as the card's Power: standard 3, weak 2, fragile 1, strong 4, super 5.
 */
public enum CardStrength {
    FRAGILE(1, 10),
    WEAK(2, 22),
    STANDARD(3, 36),
    STRONG(4, 22),
    SUPER(5, 10);

    /** What a copy without a rolled strength counts as (cards from before the tiers, creative or /give cards, other mods' cards). */
    public static final CardStrength DEFAULT = STANDARD;

    private static final int TOTAL_WEIGHT;
    static {
        int t = 0;
        for (CardStrength s : values()) t += s.weight;
        TOTAL_WEIGHT = t;
    }

    private final int power, weight;

    CardStrength(int power, int weight) {
        this.power = power;
        this.weight = weight;
    }

    /** The number combat uses: 1 fragile .. 5 super. */
    public int power() { return power; }

    /** Lower-case name for logs and admin output. */
    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }

    /** The tier for a stored number 1..5, or {@link #DEFAULT} for anything else. */
    public static CardStrength fromPower(int power) {
        for (CardStrength s : values()) if (s.power == power) return s;
        return DEFAULT;
    }

    /** The tier with this id (case-insensitive), or null. */
    public static CardStrength byId(String id) {
        if (id == null) return null;
        for (CardStrength s : values()) if (s.name().equalsIgnoreCase(id)) return s;
        return null;
    }

    /** A random tier by weight: fragile 10, weak 22, standard 36, strong 22, super 10 (percent). Change the weights above to retune. */
    public static CardStrength roll(Random rng) {
        int r = rng.nextInt(TOTAL_WEIGHT);
        for (CardStrength s : values()) {
            if (r < s.weight) return s;
            r -= s.weight;
        }
        return DEFAULT;
    }
}
