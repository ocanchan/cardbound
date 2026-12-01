package com.cardbound.carddef;

import com.cardbound.data.FrameworkData;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Rarity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What a card IS, defined by a data file ({@code data/<ns>/cardbound/card_defs/}), not by a registered item. A card stack carries only its
 * {@code CardId}; everything else (name, set, rarity, stats, abilities) comes from this definition. The server's copy is the one that counts for
 * rules, the client's copy (synced) is for display.
 *
 * <pre>{ "kind": "unit", "name": "Dragon", "set": "myset", "rarity": "epic", "cost": 5, "attack": 4, "health": 3, "abilities": ["rally"] }
 * { "kind": "location", "name": "Sunlit Meadow", "set": "overworld", "rarity": "rare", "description": "Cards revealed here get +1 health." }</pre>
 * Only {@code cost}, {@code attack} and {@code health} are required (for units). The name defaults to the id's last word(s), the rarity to common.
 */
public record CardDefinition(ResourceLocation id, CardKind kind, String name, String set, Rarity rarity,
                             int cost, int attack, int health, List<ResourceLocation> abilities, String description) {

    /** Parses and validates one definition; throws IllegalArgumentException with a readable reason. */
    public static CardDefinition parse(ResourceLocation id, JsonObject o) {
        CardKind kind = o.has("kind") ? CardKind.parse(str(o, "kind")) : CardKind.UNIT;
        String name = o.has("name") ? str(o, "name").trim() : "";
        if (name.isEmpty()) name = CardDefRules.humanize(id.getPath());
        String set = o.has("set") ? str(o, "set").trim().toLowerCase(Locale.ROOT) : "";
        if (!CardDefRules.validSetKey(set)) throw new IllegalArgumentException("set '" + set + "' must be lower-case letters, digits and _");
        int ri = o.has("rarity") ? CardDefRules.rarityIndex(str(o, "rarity")) : 0;
        if (ri < 0) throw new IllegalArgumentException("rarity '" + str(o, "rarity") + "' must be common, uncommon, rare or epic");
        Rarity rarity = Rarity.values()[ri];
        String desc = o.has("description") ? str(o, "description").trim() : "";
        int cost = 0, atk = 0, hp = 0;
        List<ResourceLocation> abilities = List.of();
        if (kind == CardKind.UNIT) {
            cost = num(o, "cost");
            atk = num(o, "attack");
            hp = num(o, "health");
            String bad = CardDefRules.checkStats(cost, atk, hp);
            if (bad != null) throw new IllegalArgumentException(bad);
            if (o.has("abilities")) {
                if (!o.get("abilities").isJsonArray()) throw new IllegalArgumentException("abilities must be a list");
                List<ResourceLocation> list = new ArrayList<>();
                for (JsonElement e : o.getAsJsonArray("abilities")) list.add(FrameworkData.abilityId(e.getAsString()));
                abilities = List.copyOf(list);
            }
        }
        return new CardDefinition(id, kind, name, set, rarity, cost, atk, hp, abilities, desc);
    }

    /** The form sent to clients; {@link #parse} reads it back. */
    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("kind", kind.id());
        o.addProperty("name", name);
        o.addProperty("set", set);
        o.addProperty("rarity", rarity.name().toLowerCase(Locale.ROOT));
        if (kind == CardKind.UNIT) {
            o.addProperty("cost", cost);
            o.addProperty("attack", attack);
            o.addProperty("health", health);
            JsonArray a = new JsonArray();
            for (ResourceLocation ab : abilities) a.add(ab.toString());
            o.add("abilities", a);
        }
        if (!description.isEmpty()) o.addProperty("description", description);
        return o;
    }

    private static String str(JsonObject o, String key) {
        JsonElement e = o.get(key);
        if (e == null || !e.isJsonPrimitive()) throw new IllegalArgumentException("'" + key + "' must be text");
        return e.getAsString();
    }

    private static int num(JsonObject o, String key) {
        JsonElement e = o.get(key);
        if (e == null) throw new IllegalArgumentException("missing '" + key + "'");
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException("'" + key + "' must be a number");
        return e.getAsInt();
    }
}
