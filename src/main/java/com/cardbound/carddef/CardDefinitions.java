package com.cardbound.carddef;

import com.cardbound.data.FrameworkData;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

/**
 * Lookup of card definitions, the same call on both sides: the server's own data when there is any (dedicated server, or a single-player
 * world), else the copy a connected client received. PUBLIC API.
 */
public final class CardDefinitions {
    private CardDefinitions() {}

    private static FrameworkData primary() { return FrameworkData.SERVER.defCount() > 0 ? FrameworkData.SERVER : FrameworkData.CLIENT; }

    /** The definition with this id, or null. */
    public static CardDefinition get(ResourceLocation id) {
        if (id == null) return null;
        CardDefinition d = FrameworkData.SERVER.def(id);
        return d != null ? d : FrameworkData.CLIENT.def(id);
    }

    /** Every known definition, sorted by id. */
    public static List<CardDefinition> all() {
        List<CardDefinition> out = new ArrayList<>(primary().allDefs());
        out.sort(Comparator.comparing(d -> d.id().toString()));
        return out;
    }

    /** The definitions of one set and kind, sorted by id. */
    public static List<CardDefinition> ofSet(String set, CardKind kind) {
        List<CardDefinition> out = new ArrayList<>();
        for (CardDefinition d : all()) if (d.kind() == kind && d.set().equals(set)) out.add(d);
        return out;
    }

    /** Every set key some definition belongs to, sorted. */
    public static List<String> sets() {
        TreeSet<String> out = new TreeSet<>();
        for (CardDefinition d : all()) if (!d.set().isEmpty()) out.add(d.set());
        return new ArrayList<>(out);
    }
}
