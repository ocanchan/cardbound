package com.cardbound.arena.location;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The pool of battle locations. PUBLIC API, needed on the SERVER (a dedicated server runs the rules and picks the locations).
 *
 * <p>Locations come from (a data pack JSON with the same id replaces a code one):
 * <ol><li>{@link #register} in code (call it in {@code FMLCommonSetupEvent}, inside {@code enqueueWork}),</li>
 * <li>data pack files {@code data/<namespace>/cardbound/locations/<name>.json}, reloaded with {@code /reload},</li>
 * <li>this addon's six built-in locations (registered below, the same way an addon would).</li></ol>
 * Every match draws 3 different locations from the pool, weighted by {@link LocationDef#weight()}.
 * Players that do not have the addon that added a location still play it fine: the rules run on the server and the client
 * receives name, texts and slot limit in the match packet; it just draws a fallback background (see LOCATIONS.md).
 */
public final class Locations {
    private Locations() {}

    private static final Map<ResourceLocation, LocationDef> CODE = new LinkedHashMap<>();
    private static Map<ResourceLocation, LocationDef> data = Map.of();

    /** Shown only if the pool is empty (e.g. every location was removed). */
    private static final LocationDef PLAIN = LocationDef.builder(new ResourceLocation("cardbound", "plain"), "Battlefield")
            .description("Nothing special here.").sceneTheme(0).build();

    public static synchronized void register(LocationDef def) { CODE.put(def.id(), def); }

    public static synchronized void unregister(ResourceLocation id) { CODE.remove(id); }

    /** Called by the data pack reload listener. Not for addons: ship a JSON file instead. */
    public static synchronized void setDataDefs(Collection<LocationDef> defs) {
        Map<ResourceLocation, LocationDef> m = new HashMap<>();
        for (LocationDef d : defs) m.put(d.id(), d);
        data = m;
    }

    @Nullable
    public static synchronized LocationDef get(ResourceLocation id) {
        LocationDef d = data.get(id);
        return d != null ? d : CODE.get(id);
    }

    /** Every location that can be drawn (weight above 0), sorted by id. */
    public static synchronized List<LocationDef> all() {
        Map<ResourceLocation, LocationDef> merged = new HashMap<>(CODE);
        merged.putAll(data);
        List<LocationDef> out = new ArrayList<>();
        for (LocationDef d : merged.values()) if (d.weight() > 0) out.add(d);
        out.sort(Comparator.comparing(d -> d.id().toString()));
        return out;
    }

    /** {@code n} different locations (repeats only if the pool is smaller than {@code n}), weighted random. Never empty. */
    public static List<LocationDef> pick(int n, Random rng) {
        List<LocationDef> pool = all();
        if (pool.isEmpty()) pool = List.of(PLAIN);
        List<LocationDef> left = new ArrayList<>(pool), out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (left.isEmpty()) left = new ArrayList<>(pool);                 // pool smaller than n: start over
            int total = 0;
            for (LocationDef d : left) total += d.weight();
            int roll = rng.nextInt(Math.max(1, total));
            LocationDef chosen = left.get(left.size() - 1);
            for (LocationDef d : left) { roll -= d.weight(); if (roll < 0) { chosen = d; break; } }
            out.add(chosen);
            left.remove(chosen);
        }
        return out;
    }

    // ------------------------------------------------------------------------------------------------ built-ins
    private static ResourceLocation id(String path) { return new ResourceLocation("cardbound", path); }

    static {
        register(LocationDef.builder(id("overworld"), "Overworld").description("Green fields, flowers and old oaks.")
                .ability("Fertile Fields", "At the end of each battle, every card here heals 1 HP.", Abilities.healAll(1)).sceneTheme(0).build());
        register(LocationDef.builder(id("cave"), "Cave").description("Dripping stone, glittering ore, flickering torches.")
                .ability("Cramped", "Only 2 card slots per side here.", Abilities.maxSlots(2)).sceneTheme(1).build());
        register(LocationDef.builder(id("nether"), "Nether").description("Lava, embers and a very bad mood.")
                .ability("Scorching", "Cards revealed here get +1 attack, but every card here takes 1 damage at the end of each battle.",
                        Abilities.all(List.of(Abilities.attackOnReveal(1), Abilities.hurtAll(1)))).sceneTheme(2).build());
        register(LocationDef.builder(id("the_end"), "The End").description("Pale stone under a starry void.")
                .ability("Void", "Attackers here hit the enemy card with the most HP.", Abilities.targetHighestHp()).sceneTheme(3).build());
        register(LocationDef.builder(id("ancient_city"), "Ancient City").description("Sculk hums in the dark. Do not make a sound.")
                .ability("Mourning", "When a card here is defeated, its owner's other cards here heal 1 HP.", Abilities.healOnDefeat(1)).sceneTheme(4).build());
        register(LocationDef.builder(id("ocean"), "Ocean").description("Sunlit water, kelp and coral.")
                .ability("Tides", "Attacks here deal 1 less damage (minimum 1).", Abilities.damageChange(-1, 1)).sceneTheme(5).build());
    }
}
