package com.cardbound.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

import java.io.InputStreamReader;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Face-down card designs. They are DATA: any mod (or resource pack) adds a design with a JSON file in
 * {@code assets/<namespace>/cardbound/card_backs/<name>.json}; see docs/DATA_GUIDE.md.
 * A set from a mod that ships no design gets an automatic colour derived from the set's name.
 *
 * <p>A design is one of: framed colours (+ optional emblem picture), a whole-card picture ({@code "texture"}), or, from Java,
 * a {@link CardBackProvider} registered with {@link #register} that draws anything it likes.
 */
public final class CardBacks {
    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * Colours are ARGB ints. {@code emblemTexture} (optional) is a 16x16 image drawn in the middle instead of the diamond.
     * {@code texture} (optional) replaces the whole framed design with a picture (any size, 2:3 looks right).
     * {@code custom} (optional, Java only) replaces everything with code.
     */
    public record Theme(int outline, int rim, int field, int panel, int emblem, ResourceLocation emblemTexture,
                        ResourceLocation texture, CardBackStyle custom) {
        public Theme(int outline, int rim, int field, int panel, int emblem, ResourceLocation emblemTexture) {
            this(outline, rim, field, panel, emblem, emblemTexture, null, null);
        }
    }

    /** Used only if no design file matched AND the game could not even generate one. */
    public static final Theme BASE = new Theme(0xFF14143A, 0xFF2E2E7A, 0xFF1D1D55, 0xFF262668, 0xFFFFD24D, null);

    private record Code(ResourceLocation id, int priority, CardBackProvider provider) {}

    private static final Map<ResourceLocation, Code> CODE = new java.util.LinkedHashMap<>();   // registered by addons in Java
    private static final Set<ResourceLocation> COMPLAINED = new HashSet<>();
    private static final Map<ResourceLocation, int[]> TEXTURE_SIZES = new HashMap<>();

    private record Def(int priority, List<String> sets, List<String> setPrefixes, List<String> items, List<String> itemPrefixes, Theme theme) {}

    private static List<Def> defs;
    private static final Map<ResourceLocation, Boolean> TEXTURES = new HashMap<>();

    private CardBacks() {}

    /** Called when resources reload. */
    public static synchronized void invalidate() {
        defs = null;
        TEXTURES.clear();
        TEXTURE_SIZES.clear();
    }

    // ---------- Java API ----------
    /**
     * Registers (or replaces) a provider that picks/draws card backs in code. PUBLIC API: call from FMLClientSetupEvent inside
     * {@code enqueueWork}. {@code priority} is the same scale as the JSON designs' {@code "priority"} (default 0): the highest
     * priority wins, and a provider beats a JSON design of the same priority. A provider that throws is logged once and skipped.
     */
    public static synchronized void register(ResourceLocation id, int priority, CardBackProvider provider) {
        CODE.put(id, new Code(id, priority, provider));
    }

    public static synchronized void unregister(ResourceLocation id) { CODE.remove(id); }

    /** The set name of a card (from its provider) in lower case (e.g. "base", "nether"), or "" if unknown. Handy for providers. */
    public static String setNameOf(ItemStack s) {
        return com.cardbound.card.CardProviders.setKey(s).toLowerCase(Locale.ROOT);
    }

    private static synchronized List<Def> defs() {
        if (defs == null) defs = load();
        return defs;
    }

    private static List<Def> load() {
        List<Def> out = new ArrayList<>();
        Map<ResourceLocation, Resource> files = Minecraft.getInstance().getResourceManager()
                .listResources("cardbound/card_backs", rl -> rl.getPath().endsWith(".json"));
        for (Map.Entry<ResourceLocation, Resource> e : files.entrySet()) {
            try (InputStreamReader r = new InputStreamReader(e.getValue().open(), StandardCharsets.UTF_8)) {
                out.add(parse(JsonParser.parseReader(r).getAsJsonObject()));
            } catch (Exception ex) {
                LOGGER.warn("Cardbound: skipping broken card back {}: {}", e.getKey(), ex.toString());
            }
        }
        LOGGER.info("Cardbound: loaded {} card back designs", out.size());
        return out;
    }

    private static Def parse(JsonObject o) {
        JsonObject m = o.has("match") ? o.getAsJsonObject("match") : new JsonObject();
        int rim = color(o, "rim", 0xFF2E2E7A), field = color(o, "field", 0xFF1D1D55);
        int panel = o.has("panel") ? color(o, "panel", field) : blend(field, rim);
        ResourceLocation tex = o.has("emblem_texture") ? new ResourceLocation(o.get("emblem_texture").getAsString()) : null;
        ResourceLocation card = o.has("texture") ? new ResourceLocation(o.get("texture").getAsString()) : null;
        Theme th = new Theme(color(o, "outline", 0xFF14143A), rim, field, panel, color(o, "emblem", 0xFFFFD24D), tex, card, null);
        return new Def(o.has("priority") ? o.get("priority").getAsInt() : 0, strings(m, "sets"), strings(m, "set_prefixes"),
                strings(m, "items"), strings(m, "item_prefixes"), th);
    }

    private static List<String> strings(JsonObject o, String key) {
        List<String> out = new ArrayList<>();
        if (o.has(key) && o.get(key).isJsonArray()) for (JsonElement e : o.getAsJsonArray(key)) out.add(e.getAsString().toLowerCase(Locale.ROOT));
        return out;
    }

    /** "#RRGGBB" / "#AARRGGBB" strings or plain ints. */
    private static int color(JsonObject o, String key, int dflt) {
        if (!o.has(key)) return dflt;
        JsonElement e = o.get(key);
        if (e.getAsJsonPrimitive().isNumber()) return e.getAsInt() | 0xFF000000;
        String s = e.getAsString().trim();
        if (s.startsWith("#")) s = s.substring(1);
        long v = Long.parseLong(s, 16);
        return s.length() <= 6 ? (int) (v | 0xFF000000L) : (int) v;
    }

    private static int blend(int a, int b) {
        return 0xFF000000 | ((((a >> 16 & 255) + (b >> 16 & 255)) / 2) << 16) | ((((a >> 8 & 255) + (b >> 8 & 255)) / 2) << 8)
                | (((a & 255) + (b & 255)) / 2);
    }

    // ---------- choosing a design for a card ----------
    /** Picks the design from the card's own set / item id, so mystery packs naturally show mixed backs. */
    public static Theme themeOf(ItemStack s) {
        String set = setNameOf(s);
        ResourceLocation rl = com.cardbound.card.CardIdentity.of(s);
        String id = rl == null ? "" : rl.toString().toLowerCase(Locale.ROOT);

        Def best = null;
        int bestScore = -1;
        for (Def d : defs()) {
            int spec = specificity(d, set, id);
            if (spec < 0) continue;
            int score = d.priority() * 1000 + spec;
            if (score > bestScore) { best = d; bestScore = score; }
        }
        Theme code = fromProviders(s, best == null ? 0 : best.priority(), best != null);
        if (code != null) return code;
        if (best != null) return best.theme();
        return generated(!set.isEmpty() ? set : (rl == null ? "?" : rl.getNamespace()));
    }

    /** The best provider's back if its priority is at least the matching JSON design's (a provider wins ties), else null. */
    private static synchronized Theme fromProviders(ItemStack s, int jsonPriority, boolean hasJson) {
        List<Code> sorted = new ArrayList<>(CODE.values());
        sorted.sort(Comparator.comparingInt((Code c) -> c.priority()).reversed().thenComparing(c -> c.id().toString()));
        for (Code c : sorted) {
            if (hasJson && c.priority() < jsonPriority) break;                  // a JSON design with a higher priority wins from here on
            try {
                CardBackStyle style = c.provider().styleFor(s);
                if (style != null) return new Theme(0, 0, 0, 0, 0, null, null, style);
            } catch (RuntimeException ex) {
                if (COMPLAINED.add(c.id())) LOGGER.warn("Cardbound: card back provider {} threw an exception, skipping it", c.id(), ex);
            }
        }
        return null;
    }

    /** -1 = no match. Exact item > item prefix > exact set > set prefix. */
    private static int specificity(Def d, String set, String id) {
        if (d.items().contains(id)) return 400;
        int best = -1;
        for (String p : d.itemPrefixes()) if (id.startsWith(p)) best = Math.max(best, 300 + Math.min(p.length(), 99));
        if (best >= 0) return best;
        if (!set.isEmpty() && d.sets().contains(set)) return 200;
        for (String p : d.setPrefixes()) if (!set.isEmpty() && set.startsWith(p)) best = Math.max(best, 100 + Math.min(p.length(), 99));
        return best;
    }

    /** Stable automatic colour for a set nobody designed a back for. */
    private static Theme generated(String seed) {
        float h = Math.floorMod(seed.hashCode() * 2654435761L, 360) / 360f;
        int field = 0xFF000000 | Mth.hsvToRgb(h, 0.70f, 0.34f), rim = 0xFF000000 | Mth.hsvToRgb(h, 0.65f, 0.58f);
        return new Theme(0xFF000000 | Mth.hsvToRgb(h, 0.60f, 0.16f), rim, field, blend(field, rim),
                0xFF000000 | Mth.hsvToRgb((h + 0.08f) % 1f, 0.28f, 1.0f), null);
    }

    /** Pixel size of a texture, or null if it does not exist. Read once per reload. */
    private static synchronized int[] textureSize(ResourceLocation rl) {
        if (TEXTURE_SIZES.containsKey(rl)) return TEXTURE_SIZES.get(rl);
        int[] size = null;
        var res = Minecraft.getInstance().getResourceManager().getResource(rl);
        if (res.isPresent()) {
            try (InputStream in = res.get().open(); NativeImage img = NativeImage.read(in)) {
                size = new int[]{img.getWidth(), img.getHeight()};
            } catch (Exception ex) {
                LOGGER.warn("Cardbound: cannot read card back picture {}: {}", rl, ex.toString());
            }
        }
        TEXTURE_SIZES.put(rl, size);
        return size;
    }

    private static boolean textureAvailable(ResourceLocation rl) {
        return TEXTURES.computeIfAbsent(rl, r -> Minecraft.getInstance().getResourceManager().getResource(r).isPresent());
    }

    // ---------- drawing ----------
    /**
     * Draws in 16x16 "item space" centred on (0,0), occupying the same 8x12 footprint as a card item (so a card does
     * not change size when it flips). Internally uses a finer 32x48 grid (-16..16, -24..24).
     */
    public static void draw(GuiGraphics gg, Theme th) {
        PoseStack pose = gg.pose();
        pose.pushPose();
        pose.scale(0.25f, 0.25f, 1f);
        if (th.custom() != null) {                                  // Java: the addon draws the whole back
            try {
                th.custom().draw(gg, (Util.getMillis() % 3_600_000L) / 50f);
            } catch (RuntimeException ex) {
                gg.fill(-16, -24, 16, 24, BASE.outline());
                gg.fill(-14, -22, 14, 22, BASE.rim());
            }
            pose.popPose();
            return;
        }
        if (th.texture() != null) {                                 // a whole-card picture
            int[] size = textureSize(th.texture());
            if (size != null) {
                RenderSystem.enableBlend();
                gg.blit(th.texture(), -16, -24, 32, 48, 0, 0, size[0], size[1], size[0], size[1]);
                pose.popPose();
                return;
            }                                                       // picture missing: fall through to the colours
        }
        gg.fill(-16, -24, 16, 24, th.outline());
        gg.fill(-14, -22, 14, 22, th.rim());
        gg.fill(-11, -19, 11, 19, th.field());
        gg.fill(-9, -17, 9, 17, th.panel());
        boolean textured = th.emblemTexture() != null && textureAvailable(th.emblemTexture());
        int stud = textured ? th.rim() : th.emblem();
        gg.fill(-11, -19, -7, -15, stud);
        gg.fill(7, -19, 11, -15, stud);
        gg.fill(-11, 15, -7, 19, stud);
        gg.fill(7, 15, 11, 19, stud);
        if (textured) {
            RenderSystem.enableBlend();
            gg.blit(th.emblemTexture(), -10, -10, 20, 20, 0, 0, 16, 16, 16, 16);
        } else {                                                    // default emblem: a diamond
            gg.fill(-2, -9, 2, 9, th.emblem());
            gg.fill(-9, -2, 9, 2, th.emblem());
            gg.fill(-6, -6, 6, 6, th.emblem());
            gg.fill(-2, -2, 2, 2, 0xFFFFFFFF);
        }
        pose.popPose();
    }
}
