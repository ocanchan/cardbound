package com.cardbound.showdown.provider;

import com.cardbound.showdown.core.ShowdownRules;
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

import java.util.HashMap;
import java.util.Map;

/**
 * Per-card Showdown profiles from data packs, so an addon can classify cards without Java (server side, /reload):
 * <pre>data/&lt;mod&gt;/cardbound/showdown/&lt;name&gt;.json
 * { "cards": { "mymod:some_card": { "type": "beast" }, ... } }</pre>
 * or one card per file (the file name is the item id) with {@code { "type": "beast" }}. A "power" key in old files is ignored:
 * Power is now each copy's rolled strength tier.
 * Broken entries are skipped with a warning and never crash the game. Used by {@link FrameworkShowdownProvider}.
 */
public final class ShowdownData {
    private static final Logger LOGGER = LogUtils.getLogger();
    public record Entry(ShowdownType type) {}

    private static volatile Map<ResourceLocation, Entry> cards = Map.of();

    private ShowdownData() {}

    public static Entry get(ResourceLocation itemId) { return cards.get(itemId); }
    public static int size() { return cards.size(); }

    static Entry parse(JsonElement el) {
        JsonObject o = el.getAsJsonObject();
        ShowdownType t = ShowdownType.byId(o.get("type").getAsString());
        if (t == null) throw new IllegalArgumentException("unknown type '" + o.get("type").getAsString() + "'");
        return new Entry(t);
    }

    public static final class Loader extends SimpleJsonResourceReloadListener {
        public Loader() { super(new Gson(), "cardbound/showdown"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> in, ResourceManager rm, ProfilerFiller profiler) {
            Map<ResourceLocation, Entry> out = new HashMap<>();
            for (Map.Entry<ResourceLocation, JsonElement> e : in.entrySet()) {
                try {
                    JsonElement el = e.getValue();
                    if (el.isJsonObject() && el.getAsJsonObject().has("cards")) {
                        for (Map.Entry<String, JsonElement> c : el.getAsJsonObject().getAsJsonObject("cards").entrySet()) {
                            try { out.put(new ResourceLocation(c.getKey()), parse(c.getValue())); }
                            catch (Exception ex) { LOGGER.warn("Showdown: skipping broken profile {} in {}: {}", c.getKey(), e.getKey(), ex.toString()); }
                        }
                    } else {
                        out.put(e.getKey(), parse(el));
                    }
                } catch (Exception ex) {
                    LOGGER.warn("Showdown: skipping broken profile file {}: {}", e.getKey(), ex.toString());
                }
            }
            cards = out;
            LOGGER.info("Showdown: loaded {} card profiles", out.size());
        }
    }
}
