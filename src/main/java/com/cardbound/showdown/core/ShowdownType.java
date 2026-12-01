package com.cardbound.showdown.core;

import java.util.Locale;

/**
 * The seven Showdown types. Pure Java (no Minecraft classes) so the rules can be tested without the game.
 *
 * The six non-neutral types form ONE counter cycle; the arrow means "has advantage over":
 * <pre>Machine -> Beast -> Mythic -> Warrior -> Phantom -> Arcana -> Machine</pre>
 * Neutral is outside the cycle: it never has an advantage or a disadvantage, not even against itself.
 * Mythic is a classification, not a rarity.
 */
public enum ShowdownType {
    MACHINE("machine", "Machine", 0xB0B8C4),
    ARCANA("arcana", "Arcana", 0xB46BFF),
    BEAST("beast", "Beast", 0x6FBF4A),
    WARRIOR("warrior", "Warrior", 0xE0793A),
    MYTHIC("mythic", "Mythic", 0xFFD24D),
    PHANTOM("phantom", "Phantom", 0x6FD6D0),
    NEUTRAL("neutral", "Neutral", 0xAAAAAA);

    /** The cycle in "beats the next one" order. Index i beats index i+1; the last beats the first. */
    private static final ShowdownType[] CYCLE = {MACHINE, BEAST, MYTHIC, WARRIOR, PHANTOM, ARCANA};

    /** The six cycle types in "beats the next one" order (Machine, Beast, Mythic, Warrior, Phantom, Arcana). A copy. */
    public static ShowdownType[] cycle() { return CYCLE.clone(); }

    private final String id;
    private final String displayName;
    private final int color;

    ShowdownType(String id, String displayName, int color) {
        this.id = id;
        this.displayName = displayName;
        this.color = color;
    }

    /** Stable type id used in data files and packets ("machine", "arcana", ...). */
    public String id() { return id; }

    public String displayName() { return displayName; }

    /** RGB colour used by the UI. Cosmetic only. */
    public int color() { return color; }

    /** The type this one has advantage over, or null for Neutral. */
    public ShowdownType beats() {
        int i = cycleIndex(this);
        return i < 0 ? null : CYCLE[(i + 1) % CYCLE.length];
    }

    /** The type that has advantage over this one, or null for Neutral. */
    public ShowdownType losesTo() {
        int i = cycleIndex(this);
        return i < 0 ? null : CYCLE[(i + CYCLE.length - 1) % CYCLE.length];
    }

    /** How a card of this type fares when it meets a card of {@code other}. */
    public Matchup against(ShowdownType other) {
        if (other == null) throw new IllegalArgumentException("other type is null");
        if (this == NEUTRAL || other == NEUTRAL) return Matchup.NEUTRAL;
        if (beats() == other) return Matchup.ADVANTAGE;
        if (losesTo() == other) return Matchup.DISADVANTAGE;
        return Matchup.NEUTRAL;
    }

    /** Case-insensitive lookup by id; null if unknown or null. Never guesses. */
    public static ShowdownType byId(String id) {
        if (id == null) return null;
        String s = id.trim().toLowerCase(Locale.ROOT);
        for (ShowdownType t : values()) if (t.id.equals(s)) return t;
        return null;
    }

    private static int cycleIndex(ShowdownType t) {
        for (int i = 0; i < CYCLE.length; i++) if (CYCLE[i] == t) return i;
        return -1;
    }
}
