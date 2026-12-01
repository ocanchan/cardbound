package com.cardbound.arena.client;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** A scene described by a JSON file (format: LOCATIONS.md): sky gradient, glow, tiled ground, drifting particles, vignette. */
final class JsonScene implements LocationScene {
    private final boolean hasSky;
    private final int skyTop, skyBottom;
    @Nullable private final int[] glowRgbXyRadius;          // rgb, x% , y%, radius  (x/y in 0..100)
    private final float glowStrength;
    private final boolean glowPulse;
    @Nullable private final ResourceLocation groundA, groundB;
    private final float groundHeight;
    private final int tile, groundTint;
    private final int particleRgb, particleCount, particleSize;
    private final float particleSpeed;
    private final boolean particlesUp;
    private final int vignetteRgb;
    private final boolean hasVignette;

    private JsonScene(JsonObject o) {
        JsonObject sky = obj(o, "sky");
        hasSky = sky != null;
        skyTop = sky == null ? 0 : color(sky, "top", 0xFF202040);
        skyBottom = sky == null ? 0 : color(sky, "bottom", 0xFF404080);

        JsonObject glow = obj(o, "glow");
        glowRgbXyRadius = glow == null ? null : new int[]{color(glow, "color", 0xFFFFDD88) & 0xFFFFFF,
                Math.round(num(glow, "x", 0.5f) * 100f), Math.round(num(glow, "y", 0.2f) * 100f), Math.round(num(glow, "radius", 60f))};
        glowStrength = glow == null ? 0f : num(glow, "strength", 0.5f);
        glowPulse = glow != null && bool(glow, "pulse", true);

        JsonObject ground = obj(o, "ground");
        ResourceLocation a = null, b = null;
        if (ground != null && ground.has("textures")) {
            var arr = ground.getAsJsonArray("textures");
            if (arr.size() > 0) a = new ResourceLocation(arr.get(0).getAsString());
            if (arr.size() > 1) b = new ResourceLocation(arr.get(1).getAsString());
        }
        groundA = a;
        groundB = b;
        groundHeight = ground == null ? 0f : Math.max(0f, Math.min(0.9f, num(ground, "height", 0.2f)));
        tile = ground == null ? 16 : Math.max(4, Math.round(num(ground, "tile", 16f)));
        groundTint = ground != null && ground.has("tint") ? color(ground, "tint", 0xFFFFFFFF) & 0xFFFFFF : -1;

        JsonObject p = obj(o, "particles");
        particleRgb = p == null ? 0xFFFFFF : color(p, "color", 0xFFFFFFFF) & 0xFFFFFF;
        particleCount = p == null ? 0 : Math.max(0, Math.min(200, Math.round(num(p, "count", 24f))));
        particleSize = p == null ? 2 : Math.max(1, Math.round(num(p, "size", 2f)));
        particleSpeed = p == null ? 0.3f : num(p, "speed", 0.3f);
        particlesUp = p == null || !"down".equalsIgnoreCase(str(p, "direction", "up"));

        hasVignette = o.has("vignette");
        vignetteRgb = hasVignette ? color(o, "vignette", 0xFF000000) & 0xFFFFFF : 0;
    }

    /** @throws IllegalArgumentException if the file defines nothing at all */
    static JsonScene parse(JsonObject o) {
        if (!o.has("sky") && !o.has("ground") && !o.has("glow") && !o.has("particles") && !o.has("vignette"))
            throw new IllegalArgumentException("empty scene (needs at least one of sky, ground, glow, particles, vignette)");
        return new JsonScene(o);
    }

    @Override
    public void draw(GuiGraphics gg, int x0, int y0, int x1, int y1, float time, long seed) {
        int w = x1 - x0, h = y1 - y0;
        if (hasSky) gg.fillGradient(x0, y0, x1, y1, skyTop, skyBottom);
        else gg.fill(x0, y0, x1, y1, 0xFF101018);

        if (glowRgbXyRadius != null) {
            float pulse = glowPulse ? 0.75f + 0.25f * (float) Math.sin(time * 0.08f) : 1f;
            ArenaScenes.glow(gg, x0 + w * glowRgbXyRadius[1] / 100f, y0 + h * glowRgbXyRadius[2] / 100f, glowRgbXyRadius[3], glowRgbXyRadius[0], glowStrength * pulse);
        }

        if (groundA != null && groundHeight > 0f) {
            int gy = y1 - Math.round(h * groundHeight);
            if (groundB != null) ArenaScenes.mixed(gg, groundA, groundB, x0, gy, x1, y1, tile, seed, groundTint, 40);
            else ArenaScenes.tile(gg, groundA, x0, gy, x1, y1, tile, 16, 0, groundTint);
        }

        for (int i = 0; i < particleCount; i++) {
            float speed = particleSpeed * (0.5f + ArenaScenes.rnd(seed, i + 2000));
            float x = x0 + ArenaScenes.rnd(seed, i) * w + (float) Math.sin(time * 0.03f + i) * 3f;
            float travel = (ArenaScenes.rnd(seed, i + 1000) * h + time * speed) % h;
            float y = particlesUp ? y1 - travel : y0 + travel;
            float twinkle = 0.45f + 0.4f * (float) Math.sin(time * 0.1f + i * 1.7f);
            gg.fill((int) x, (int) y, (int) x + particleSize, (int) y + particleSize, ArenaScenes.argb(particleRgb, Math.max(0.1f, twinkle)));
        }

        if (hasVignette) ArenaScenes.vignette(gg, x0, y0, x1, y1, vignetteRgb, 0.55f);
    }

    // ---- tiny plain-Gson helpers
    @Nullable private static JsonObject obj(JsonObject o, String k) { return o.has(k) && o.get(k).isJsonObject() ? o.getAsJsonObject(k) : null; }
    private static float num(JsonObject o, String k, float d) { return o.has(k) ? o.get(k).getAsFloat() : d; }
    private static boolean bool(JsonObject o, String k, boolean d) { return o.has(k) ? o.get(k).getAsBoolean() : d; }
    private static String str(JsonObject o, String k, String d) { return o.has(k) ? o.get(k).getAsString() : d; }

    /** "#RRGGBB" / "#AARRGGBB" / number -> ARGB (6-digit colours are opaque). */
    private static int color(JsonObject o, String k, int def) {
        if (!o.has(k)) return def;
        var e = o.get(k);
        if (e.getAsJsonPrimitive().isNumber()) return e.getAsInt() | 0xFF000000;
        String s = e.getAsString().trim();
        if (s.startsWith("#")) s = s.substring(1);
        else if (s.startsWith("0x") || s.startsWith("0X")) s = s.substring(2);
        long v = Long.parseLong(s, 16);
        return s.length() <= 6 ? (int) (v | 0xFF000000L) : (int) v;
    }
}
