package com.cardbound.showdown.core;

/**
 * A location card. It applies to BOTH players the same way; the player whose deck supplied it gets no advantage (section 5.1).
 * {@code vpPerClash} is 1 for normal locations and 2 for Death Pit.
 */
public record Location(String id, String name, String description, LocationEffect effect, int vpPerClash) {
    public static final String DEATH_PIT_ID = "cardboundshowdown:death_pit";

    /** The special shared Round 5 location. It is not in anyone's location deck. */
    public static final Location DEATH_PIT = new Location(DEATH_PIT_ID, "Death Pit",
            "Each clash victory is worth 2 VP instead of 1. A tied clash awards no VP.", LocationEffect.NONE, 2);

    public Location {
        if (id == null || id.isEmpty()) throw new IllegalArgumentException("location id is empty");
        if (name == null || name.isBlank()) name = id;
        if (description == null) description = "";
        if (effect == null) effect = LocationEffect.NONE;
        if (vpPerClash < 1) throw new IllegalArgumentException("location " + id + " awards " + vpPerClash + " VP per clash, must be at least 1");
    }

    public Location(String id, String name, String description, LocationEffect effect) {
        this(id, name, description, effect, ShowdownRules.VP_PER_CLASH);
    }

    public boolean isDeathPit() { return DEATH_PIT_ID.equals(id); }
}
