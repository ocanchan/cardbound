package com.cardbound.showdown.provider;

import com.cardbound.showdown.core.Location;
import com.cardbound.showdown.core.LocationEffect;
import com.cardbound.showdown.core.ShowdownType;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The Showdown rules of every location card, loaded from data packs so an addon can add locations without Java (server side, /reload):
 * <pre>data/&lt;mod&gt;/cardbound/showdown_locations/&lt;name&gt;.json   (the file name is the location id)
 * { "name": "Iron Foundry", "description": "...", "effect": { "kind": "type_modifier", "type": "machine", "power": 2 } }</pre>
 * Effect kinds (rules v0.5 section 5.2): {@code type_modifier} (type + power, negative = penalty), {@code cycle_disabled}, {@code none}.
 * Broken files are skipped with a warning. Death Pit is built in and can't be added here.
 *
 * A player's five locations are the location cards in the slots of their Deck Box; each card's item id is looked up here, so every
 * location card needs a file (the Cardbound ones are in data/cardbound/cardbound/showdown_locations).
 */
public final class ShowdownLocations {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile List<Location> pool = List.of();

    private ShowdownLocations() {}

    /** The Showdown location with this id (a location card's item id, e.g. {@code cardbound:sunlit_meadow}), or null. */
    public static Location byId(String id) {
        for (Location l : pool) if (l.id().equals(id)) return l;
        return null;
    }

    static Location parse(ResourceLocation id, JsonElement el) {
        JsonObject o = el.getAsJsonObject();
        JsonObject e = o.has("effect") ? o.getAsJsonObject("effect") : new JsonObject();
        String kind = e.has("kind") ? e.get("kind").getAsString().trim().toLowerCase() : "none";
        LocationEffect effect;
        switch (kind) {
            case "none" -> effect = LocationEffect.NONE;
            case "cycle_disabled" -> effect = LocationEffect.CYCLE_OFF;
            case "type_modifier" -> {
                ShowdownType t = ShowdownType.byId(e.get("type").getAsString());
                if (t == null) throw new IllegalArgumentException("unknown type '" + e.get("type").getAsString() + "'");
                int power = e.get("power").getAsInt();
                if (power == 0 || Math.abs(power) > 10) throw new IllegalArgumentException("power must be -10..10 and not 0");
                effect = LocationEffect.typeModifier(t, power);
            }
            default -> throw new IllegalArgumentException("unknown effect kind '" + kind + "'");
        }
        String name = o.has("name") ? o.get("name").getAsString() : id.getPath();
        String desc = o.has("description") ? o.get("description").getAsString() : describe(effect);
        Location l = new Location(id.toString(), name, desc, effect);
        if (l.isDeathPit()) throw new IllegalArgumentException("Death Pit is built in");
        return l;
    }

    static String describe(LocationEffect e) {
        return switch (e.kind()) {
            case NONE -> "No effect.";
            case CYCLE_DISABLED -> "The classification advantage cycle is disabled this round.";
            case TYPE_MODIFIER -> e.type().displayName() + " cards get " + (e.power() > 0 ? "+" : "") + e.power() + " Power this round.";
        };
    }

    public static final class Loader extends SimpleJsonResourceReloadListener {
        public Loader() { super(new Gson(), "cardbound/showdown_locations"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> in, ResourceManager rm, ProfilerFiller profiler) {
            List<Location> out = new ArrayList<>();
            for (Map.Entry<ResourceLocation, JsonElement> e : in.entrySet()) {
                try { out.add(parse(e.getKey(), e.getValue())); }
                catch (Exception ex) { LOGGER.warn("Showdown: skipping broken location {}: {}", e.getKey(), ex.toString()); }
            }
            out.sort(java.util.Comparator.comparing(Location::id));
            pool = List.copyOf(out);
            LOGGER.info("Showdown: loaded rules for {} location cards", out.size());
        }
    }
}
