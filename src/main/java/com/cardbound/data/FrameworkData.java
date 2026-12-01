package com.cardbound.data;

import com.cardbound.api.AbilityDef;
import com.cardbound.carddef.CardDefinition;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The framework's data: abilities and per-card profiles. SERVER is loaded from data packs (every mod's
 * {@code data/<ns>/cardbound/...} folders); CLIENT is a copy the server syncs on login and on /reload.
 */
public final class FrameworkData {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final FrameworkData SERVER = new FrameworkData();
    public static final FrameworkData CLIENT = new FrameworkData();

    /** A card's profile as written in the data files. {@code abilities} are ability ids. */
    public record Entry(int cost, int attack, int health, List<ResourceLocation> abilities) {}

    private volatile Map<ResourceLocation, AbilityDef> abilities = Map.of();
    private volatile Map<ResourceLocation, Entry> cards = Map.of();
    private volatile Map<ResourceLocation, CardDefinition> defs = Map.of();

    public AbilityDef ability(ResourceLocation id) { return abilities.get(id); }
    public Entry card(ResourceLocation itemId) { return cards.get(itemId); }
    public Collection<AbilityDef> allAbilities() { return abilities.values(); }
    public Set<Map.Entry<ResourceLocation, Entry>> entries() { return cards.entrySet(); }
    public int cardCount() { return cards.size(); }

    /** Card definitions (what a definition-based card IS), by card id. */
    public CardDefinition def(ResourceLocation cardId) { return defs.get(cardId); }
    public Collection<CardDefinition> allDefs() { return defs.values(); }
    public int defCount() { return defs.size(); }

    /** "rally" means cardbound:rally; anything with a colon is used as is. */
    public static ResourceLocation abilityId(String s) {
        return s.indexOf(':') >= 0 ? new ResourceLocation(s) : new ResourceLocation("cardbound", s);
    }

    /** Parses a card profile: an object {cost, attack, health, abilities} or an array [cost, attack, health, [abilities]]. */
    public static Entry parseCard(JsonElement el) {
        int cost, atk, hp;
        List<ResourceLocation> abs = new ArrayList<>();
        JsonArray list = null;
        if (el.isJsonArray()) {
            JsonArray a = el.getAsJsonArray();
            cost = a.get(0).getAsInt(); atk = a.get(1).getAsInt(); hp = a.get(2).getAsInt();
            if (a.size() > 3 && a.get(3).isJsonArray()) list = a.get(3).getAsJsonArray();
        } else {
            JsonObject o = el.getAsJsonObject();
            cost = o.get("cost").getAsInt(); atk = o.get("attack").getAsInt(); hp = o.get("health").getAsInt();
            if (o.has("abilities") && o.get("abilities").isJsonArray()) list = o.getAsJsonArray("abilities");
        }
        if (list != null) for (JsonElement e : list) abs.add(abilityId(e.getAsString()));
        return new Entry(Math.max(1, cost), Math.max(0, atk), Math.max(1, hp), List.copyOf(abs));
    }

    /** The abilities of a profile that actually exist (unknown ids are skipped; /cardbound validate reports them). */
    public List<AbilityDef> resolve(Entry c) { return resolveIds(c.abilities()); }

    /** The abilities among these ids that actually exist (the same rule as {@link #resolve(Entry)}, for a card definition's list). */
    public List<AbilityDef> resolveIds(List<ResourceLocation> ids) {
        List<AbilityDef> out = new ArrayList<>();
        for (ResourceLocation id : ids) {
            AbilityDef a = abilities.get(id);
            if (a != null) out.add(a);
        }
        return out;
    }

    // ---------- sync (server -> client) ----------
    public String toSyncJson() {
        JsonObject root = new JsonObject(), ab = new JsonObject(), cs = new JsonObject();
        for (AbilityDef a : abilities.values()) ab.add(a.id.toString(), a.raw);
        for (Map.Entry<ResourceLocation, Entry> e : cards.entrySet()) {
            Entry c = e.getValue();
            JsonArray arr = new JsonArray();
            arr.add(c.cost()); arr.add(c.attack()); arr.add(c.health());
            JsonArray ids = new JsonArray();
            for (ResourceLocation id : c.abilities()) ids.add(id.toString());
            arr.add(ids);
            cs.add(e.getKey().toString(), arr);
        }
        JsonObject ds = new JsonObject();
        for (CardDefinition d : defs.values()) ds.add(d.id().toString(), d.toJson());
        root.add("abilities", ab);
        root.add("cards", cs);
        root.add("defs", ds);
        return root.toString();
    }

    public void loadSyncJson(String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        Map<ResourceLocation, AbilityDef> ab = new HashMap<>();
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("abilities").entrySet()) {
            ResourceLocation id = new ResourceLocation(e.getKey());
            ab.put(id, AbilityDef.parse(id, e.getValue().getAsJsonObject()));
        }
        Map<ResourceLocation, Entry> cs = new HashMap<>();
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("cards").entrySet()) {
            cs.put(new ResourceLocation(e.getKey()), parseCard(e.getValue()));
        }
        Map<ResourceLocation, CardDefinition> ds = new HashMap<>();
        if (root.has("defs")) {
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("defs").entrySet()) {
                try {
                    ResourceLocation id = new ResourceLocation(e.getKey());
                    ds.put(id, CardDefinition.parse(id, e.getValue().getAsJsonObject()));
                } catch (Exception ex) {
                    LOGGER.warn("Cardbound: skipping synced card definition {}: {}", e.getKey(), ex.toString());
                }
            }
        }
        this.abilities = ab;
        this.cards = cs;
        this.defs = ds;
    }

    // ---------- data pack loaders (server side) ----------
    public static final class AbilityLoader extends SimpleJsonResourceReloadListener {
        public AbilityLoader() { super(new Gson(), "cardbound/abilities"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> in, ResourceManager rm, ProfilerFiller profiler) {
            Map<ResourceLocation, AbilityDef> out = new HashMap<>();
            for (Map.Entry<ResourceLocation, JsonElement> e : in.entrySet()) {
                try {
                    out.put(e.getKey(), AbilityDef.parse(e.getKey(), e.getValue().getAsJsonObject()));
                } catch (Exception ex) {
                    LOGGER.warn("Cardbound: skipping broken ability {}: {}", e.getKey(), ex.toString());
                }
            }
            SERVER.abilities = out;
            LOGGER.info("Cardbound: loaded {} abilities", out.size());
        }
    }

    public static final class CardLoader extends SimpleJsonResourceReloadListener {
        public CardLoader() { super(new Gson(), "cardbound/cards"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> in, ResourceManager rm, ProfilerFiller profiler) {
            Map<ResourceLocation, Entry> out = new HashMap<>();
            for (Map.Entry<ResourceLocation, JsonElement> e : in.entrySet()) {
                try {
                    JsonElement el = e.getValue();
                    if (el.isJsonObject() && el.getAsJsonObject().has("cards")) {          // bulk file: { "cards": { "<item id>": <profile>, ... } }
                        for (Map.Entry<String, JsonElement> c : el.getAsJsonObject().getAsJsonObject("cards").entrySet()) {
                            try { out.put(new ResourceLocation(c.getKey()), parseCard(c.getValue())); }
                            catch (Exception ex) { LOGGER.warn("Cardbound: skipping broken card {} in {}: {}", c.getKey(), e.getKey(), ex.toString()); }
                        }
                    } else {                                                                // single card: the file name IS the item id
                        out.put(e.getKey(), parseCard(el));
                    }
                } catch (Exception ex) {
                    LOGGER.warn("Cardbound: skipping broken card file {}: {}", e.getKey(), ex.toString());
                }
            }
            SERVER.cards = out;
            LOGGER.info("Cardbound: loaded {} card profiles", out.size());
        }
    }

    /**
     * Card definitions from {@code data/<ns>/cardbound/card_defs/}. One file per card (the file name is the card id) or a bulk file
     * {@code { "cards": { "<id>": <definition>, ... } }}; an id without a namespace in a bulk file gets the file's namespace.
     */
    public static final class DefLoader extends SimpleJsonResourceReloadListener {
        public DefLoader() { super(new Gson(), "cardbound/card_defs"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> in, ResourceManager rm, ProfilerFiller profiler) {
            Map<ResourceLocation, CardDefinition> out = new HashMap<>();
            for (Map.Entry<ResourceLocation, JsonElement> e : in.entrySet()) {
                try {
                    JsonObject o = e.getValue().getAsJsonObject();
                    if (o.has("cards") && o.get("cards").isJsonObject()) {
                        for (Map.Entry<String, JsonElement> c : o.getAsJsonObject("cards").entrySet()) {
                            try {
                                ResourceLocation id = c.getKey().indexOf(':') >= 0 ? new ResourceLocation(c.getKey()) : new ResourceLocation(e.getKey().getNamespace(), c.getKey());
                                out.put(id, CardDefinition.parse(id, c.getValue().getAsJsonObject()));
                            } catch (Exception ex) {
                                LOGGER.warn("Cardbound: skipping broken card definition {} in {}: {}", c.getKey(), e.getKey(), ex.toString());
                            }
                        }
                    } else {
                        out.put(e.getKey(), CardDefinition.parse(e.getKey(), o));
                    }
                } catch (Exception ex) {
                    LOGGER.warn("Cardbound: skipping broken card definition file {}: {}", e.getKey(), ex.toString());
                }
            }
            SERVER.defs = out;
            LOGGER.info("Cardbound: loaded {} card definitions", out.size());
        }
    }
}
