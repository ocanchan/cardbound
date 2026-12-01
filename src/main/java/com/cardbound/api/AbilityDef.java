package com.cardbound.api;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One ability, loaded from {@code data/<namespace>/cardbound/abilities/<name>.json}. Abilities are plain data
 * (the ones shipped with the framework and the ones addons add); see docs/DATA_GUIDE.md. A game mode decides how to
 * run them. This class only describes them.
 */
public final class AbilityDef {
    public enum Timing {
        REVEAL("Reveal", 0xFFC857), BATTLE("Battle", 0xFF7A59), DEFEAT("Defeat", 0xB07CFF),
        AFTERMATH("Aftermath", 0x5CD6A0), PASSIVE("Passive", 0x6CB6FF);

        public final String label;
        public final int color;

        Timing(String label, int color) { this.label = label; this.color = color; }

        static Timing parse(String s) {
            for (Timing t : values()) if (t.name().equalsIgnoreCase(s)) return t;
            return PASSIVE;
        }
    }

    /** One step of an ability: {@code action} + {@code target} plus the numbers it needs. {@code raw} is the effect's own JSON (custom fields for your own actions). */
    public record Effect(String action, String target, int attack, int health, int amount, boolean amountIsDamage,
                         String status, int turns, String condition, JsonObject raw) {}

    public final ResourceLocation id;
    public final String name, tag, description;
    public final Timing timing;
    /** BATTLE abilities: "attack" (after it hurts something), "hit" (after it is hurt), "before_attack" (attack modifiers). */
    public final String when;
    /** PASSIVE abilities: the engine keyword (shield, taunt, swift, contain, mount, snipe, or your own). */
    public final String passive;
    public final int price, value;
    public final List<Effect> effects;
    public final JsonObject raw;

    private AbilityDef(ResourceLocation id, JsonObject o) {
        this.id = id;
        this.raw = o;
        this.name = str(o, "name", id.getPath());
        this.tag = str(o, "tag", name.length() > 3 ? name.substring(0, 3) : name).toUpperCase(Locale.ROOT);
        this.description = str(o, "description", "");
        this.timing = Timing.parse(str(o, "timing", "passive"));
        this.when = str(o, "when", "");
        this.passive = str(o, "passive", "");
        this.price = num(o, "price", 0);
        this.value = num(o, "value", 0);
        List<Effect> fx = new ArrayList<>();
        if (o.has("effects") && o.get("effects").isJsonArray()) {
            JsonArray arr = o.getAsJsonArray("effects");
            for (JsonElement el : arr) {
                if (!el.isJsonObject()) continue;
                JsonObject e = el.getAsJsonObject();
                int amount = 0;
                boolean dealt = false;
                if (e.has("amount")) {
                    JsonElement a = e.get("amount");
                    if (a.isJsonPrimitive() && a.getAsJsonPrimitive().isString()) dealt = "damage_dealt".equals(a.getAsString());
                    else amount = a.getAsInt();
                }
                fx.add(new Effect(str(e, "action", ""), str(e, "target", "self"), num(e, "attack", 0), num(e, "health", 0),
                        amount, dealt, str(e, "status", ""), num(e, "turns", 0), str(e, "if", ""), e));
            }
        }
        this.effects = List.copyOf(fx);
    }

    public static AbilityDef parse(ResourceLocation id, JsonObject o) { return new AbilityDef(id, o); }

    private static String str(JsonObject o, String k, String def) {
        return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : def;
    }

    private static int num(JsonObject o, String k, int def) {
        try { return o.has(k) ? o.get(k).getAsInt() : def; } catch (Exception e) { return def; }
    }
}
