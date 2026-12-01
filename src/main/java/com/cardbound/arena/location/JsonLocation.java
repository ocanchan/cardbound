package com.cardbound.arena.location;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Builds a {@link LocationDef} from a data pack file (format: LOCATIONS.md). Plain Gson, no Minecraft helpers. */
final class JsonLocation {
    private JsonLocation() {}

    private static final String[] SCENE_NAMES = {"overworld", "cave", "nether", "end", "ancient_city", "ocean"};

    /** @throws IllegalArgumentException with a readable message when the file is unusable */
    static LocationDef parse(ResourceLocation id, JsonObject o) {
        String name = str(o, "name", null);
        if (name == null || name.isBlank()) throw new IllegalArgumentException("\"name\" is required");
        LocationDef.Builder b = LocationDef.builder(id, name)
                .description(str(o, "description", ""))
                .weight(o.has("weight") ? o.get("weight").getAsInt() : 1)
                .sceneTheme(sceneTheme(str(o, "scene_like", "")));

        if (o.has("ability")) {
            JsonObject a = o.getAsJsonObject("ability");
            if (!a.has("effects")) throw new IllegalArgumentException("\"ability\" needs an \"effects\" list");
            List<LocationAbility> parts = new ArrayList<>();
            int i = 0;
            for (JsonElement e : a.getAsJsonArray("effects")) {
                try {
                    parts.add(effect(e.getAsJsonObject()));
                } catch (RuntimeException ex) {
                    throw new IllegalArgumentException("effects[" + i + "]: " + ex.getMessage());
                }
                i++;
            }
            if (parts.isEmpty()) throw new IllegalArgumentException("\"effects\" is empty");
            LocationAbility combined = parts.size() == 1 ? parts.get(0) : Abilities.all(parts);
            String title = str(a, "name", name);
            b.ability(title, a.has("text") ? a.get("text").getAsString() : null, combined);
        }
        return b.build();
    }

    private static LocationAbility effect(JsonObject e) {
        String type = str(e, "type", "");
        switch (type) {
            case "heal_all":                return Abilities.healAll(amount(e, 1));
            case "hurt_all":                return Abilities.hurtAll(amount(e, 1));
            case "attack_on_reveal":        return Abilities.attackOnReveal(amount(e, 1));
            case "hp_on_reveal":            return Abilities.hpOnReveal(amount(e, 1));
            case "damage_change":           return Abilities.damageChange(amount(e, -1), e.has("min") ? e.get("min").getAsInt() : 0);
            case "max_slots":               return Abilities.maxSlots(e.has("count") ? e.get("count").getAsInt() : 2);
            case "heal_on_defeat":          return Abilities.healOnDefeat(amount(e, 1));
            case "hurt_enemies_on_defeat":  return Abilities.hurtEnemiesOnDefeat(amount(e, 1));
            case "target": {
                String mode = str(e, "mode", "");
                switch (mode) {
                    case "highest_hp": return Abilities.targetHighestHp();
                    case "lowest_hp":  return Abilities.targetLowestHp();
                    case "front":      return Abilities.targetFront();
                    default: throw new IllegalArgumentException("unknown target mode \"" + mode + "\" (highest_hp, lowest_hp, front)");
                }
            }
            default:
                throw new IllegalArgumentException("unknown effect type \"" + type + "\"");
        }
    }

    private static int amount(JsonObject e, int def) { return e.has("amount") ? e.get("amount").getAsInt() : def; }

    private static String str(JsonObject o, String key, String def) { return o.has(key) ? o.get(key).getAsString() : def; }

    private static int sceneTheme(String name) {
        if (name.isEmpty()) return -1;
        for (int i = 0; i < SCENE_NAMES.length; i++) if (SCENE_NAMES[i].equalsIgnoreCase(name)) return i;
        if (name.equalsIgnoreCase("the_end")) return 3;
        throw new IllegalArgumentException("unknown \"scene_like\" \"" + name + "\" (overworld, cave, nether, end, ancient_city, ocean)");
    }
}
