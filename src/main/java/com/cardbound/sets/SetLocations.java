package com.cardbound.sets;

import java.util.ArrayList;
import java.util.List;

/**
 * The location cards of the framework's own sets: 5 per set. Each is also a battle location with the same id (so the card
 * {@code cardbound:sunlit_meadow} is the location {@code cardbound:sunlit_meadow}): rules in
 * {@code data/cardbound/cardbound/locations/<id>.json}, background in {@code assets/cardbound/cardbound/locations/<id>.json}.
 * Names and tooltip text are in the lang file.
 */
public final class SetLocations {
    /** A location card: item id (= location id) and the set it belongs to. */
    public record LocDef(String id, String set) {}

    public static final List<LocDef> ALL = List.of(
        new LocDef("sunlit_meadow", "overworld"),
        new LocDef("quiet_village", "overworld"),
        new LocDef("dark_forest", "overworld"),
        new LocDef("windy_peak", "overworld"),
        new LocDef("desert_temple", "overworld"),
        new LocDef("nether_wastes", "nether"),
        new LocDef("crimson_forest", "nether"),
        new LocDef("warped_forest", "nether"),
        new LocDef("basalt_deltas", "nether"),
        new LocDef("nether_fortress", "nether"),
        new LocDef("outer_islands", "end"),
        new LocDef("end_city", "end"),
        new LocDef("chorus_grove", "end"),
        new LocDef("the_void", "end"),
        new LocDef("dragons_perch", "end")
    );

    public static List<LocDef> of(String set) {
        List<LocDef> out = new ArrayList<>();
        for (LocDef d : ALL) if (d.set().equals(set)) out.add(d);
        return out;
    }

    private SetLocations() {}
}
