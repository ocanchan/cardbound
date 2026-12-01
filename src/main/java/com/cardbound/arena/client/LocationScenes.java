package com.cardbound.arena.client;

import com.mojang.logging.LogUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Picks the background of a location on the client. PUBLIC API (client side only: call from FMLClientSetupEvent).
 *
 * <p>For a location id the scene comes from (first that exists):
 * <ol><li>a scene registered in code with {@link #register},</li>
 * <li>a JSON file {@code assets/<namespace>/cardbound/locations/<name>.json} (same id as the location),</li>
 * <li>the built-in scene named by the location's {@code sceneTheme} (0 overworld ... 5 ocean),</li>
 * <li>a gradient generated from the id, so a location always has a background, even for players without your addon.</li></ol>
 */
public final class LocationScenes {
    private LocationScenes() {}

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<ResourceLocation, LocationScene> CODE = new HashMap<>();
    private static Map<ResourceLocation, LocationScene> json = Map.of();
    private static final Set<ResourceLocation> COMPLAINED = new HashSet<>();

    /** Registers (or replaces) the scene of a location. Wins over a JSON file of the same id. */
    public static synchronized void register(ResourceLocation locationId, LocationScene scene) { CODE.put(locationId, scene); }

    public static synchronized void unregister(ResourceLocation locationId) { CODE.remove(locationId); }

    /** Called by the resource reload listener. Not for addons: ship a JSON file instead. */
    static synchronized void setJsonScenes(Map<ResourceLocation, LocationScene> scenes) { json = scenes; }

    /** Used by the arena screen. {@code locationId} is the id string from the match packet, {@code theme} its built-in fallback (-1 = none). */
    public static void draw(GuiGraphics gg, String locationId, int theme, int x0, int y0, int x1, int y1, float time, long seed) {
        ResourceLocation id = ResourceLocation.tryParse(locationId);
        LocationScene scene = null;
        synchronized (LocationScenes.class) {
            if (id != null) scene = CODE.containsKey(id) ? CODE.get(id) : json.get(id);
        }
        if (scene == null && theme >= 0 && theme < ArenaScenes.COUNT) {
            ArenaScenes.draw(gg, theme, x0, y0, x1, y1, time, seed);          // built-in animated scene (clips itself)
            return;
        }
        gg.enableScissor(x0, y0, x1, y1);
        try {
            if (scene != null) scene.draw(gg, x0, y0, x1, y1, time, seed);
            else generated(gg, locationId, x0, y0, x1, y1, time, seed);
        } catch (RuntimeException ex) {
            if (id != null && COMPLAINED.add(id)) LOGGER.warn("Scene of location {} threw an exception, drawing the fallback", id, ex);
            generated(gg, locationId, x0, y0, x1, y1, time, seed);
        }
        gg.disableScissor();
    }

    /** A stable gradient + a few drifting specks, coloured from the id. */
    private static void generated(GuiGraphics gg, String key, int x0, int y0, int x1, int y1, float time, long seed) {
        float h = Math.floorMod(key.hashCode() * 2654435761L, 360) / 360f;
        int top = 0xFF000000 | net.minecraft.util.Mth.hsvToRgb(h, 0.55f, 0.22f);
        int bottom = 0xFF000000 | net.minecraft.util.Mth.hsvToRgb((h + 0.06f) % 1f, 0.50f, 0.50f);
        gg.fillGradient(x0, y0, x1, y1, top, bottom);
        int w = x1 - x0, hh = y1 - y0;
        for (int i = 0; i < 18; i++) {
            float x = x0 + ArenaScenes.rnd(seed, i) * w, y = y1 - ((ArenaScenes.rnd(seed, i + 99) * hh + time * (0.2f + 0.3f * ArenaScenes.rnd(seed, i + 7))) % hh);
            gg.fill((int) x, (int) y, (int) x + 2, (int) y + 2, ArenaScenes.argb(0xFFFFFF, 0.25f));
        }
    }
}
