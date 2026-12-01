package com.cardbound.arena.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Procedurally drawn, animated battle locations. Nothing here is a fixed image: every frame the scene is rebuilt from
 * VANILLA block textures (tiled, tinted, animated frames) plus plain fills for the decorations, so it follows the
 * player's resource pack and each location has its own life (waves, lava glow, stars, sculk pulses ...).
 * <p>
 * Themes: 0 overworld, 1 cave, 2 nether, 3 end, 4 ancient city, 5 ocean.
 */
public final class ArenaScenes {
    private ArenaScenes() {}

    public static final int OVERWORLD = 0, CAVE = 1, NETHER = 2, END = 3, CITY = 4, OCEAN = 5, COUNT = 6;

    private static ResourceLocation block(String name) {
        return new ResourceLocation("minecraft", "textures/block/" + name + ".png");
    }

    private static final ResourceLocation GRASS = block("grass_block_top"), DIRT = block("dirt"), COARSE = block("coarse_dirt"),
            OAK_LOG = block("oak_log"), LEAVES = block("oak_leaves"), STONE = block("stone"), ANDESITE = block("andesite"),
            DEEPSLATE = block("deepslate"), NETHERRACK = block("netherrack"), SOUL_SAND = block("soul_sand"),
            NETHER_BRICKS = block("nether_bricks"), LAVA = block("lava_still"), END_STONE = block("end_stone"),
            OBSIDIAN = block("obsidian"), DEEPSLATE_TILES = block("deepslate_tiles"), SCULK = block("sculk"),
            WATER = block("water_still"), SAND = block("sand"), GLOWSTONE = block("glowstone");

    // ------------------------------------------------------------------ entry point
    /** Draws one location scene into the box x0..x1 / y0..y1 (the whole lane, behind everything else). */
    public static void draw(GuiGraphics gg, int theme, int x0, int y0, int x1, int y1, float time, long seed) {
        gg.enableScissor(x0, y0, x1, y1);
        switch (theme) {
            case CAVE -> cave(gg, x0, y0, x1, y1, time, seed);
            case NETHER -> nether(gg, x0, y0, x1, y1, time, seed);
            case END -> end(gg, x0, y0, x1, y1, time, seed);
            case CITY -> city(gg, x0, y0, x1, y1, time, seed);
            case OCEAN -> ocean(gg, x0, y0, x1, y1, time, seed);
            default -> overworld(gg, x0, y0, x1, y1, time, seed);
        }
        gg.disableScissor();
    }

    // ------------------------------------------------------------------ helpers
    public static long hash(long v) {
        v ^= v << 13; v ^= v >>> 7; v ^= v << 17;
        v *= 0x9E3779B97F4A7C15L;
        return v ^ (v >>> 29);
    }

    public static float rnd(long seed, int i) {                      // 0..1, stable per (seed, i)
        return (hash(seed * 31 + i * 7919L) >>> 11 & 0xFFFFF) / (float) 0x100000;
    }

    public static int argb(int rgb, float a) {
        return (Mth.clamp((int) (a * 255f), 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    /** Tiles a 16x16 (or animated strip) texture; {@code frame} picks the 16px frame of a vertical strip; tint = 0xRRGGBB or -1. */
    public static void tile(GuiGraphics gg, ResourceLocation tex, int x0, int y0, int x1, int y1, int ts, int texH, int frame, int tint) {
        if (tint != -1) RenderSystem.setShaderColor(((tint >> 16) & 255) / 255f, ((tint >> 8) & 255) / 255f, (tint & 255) / 255f, 1f);
        float v = frame * 16f;
        for (int ty = y0; ty < y1; ty += ts) {
            for (int tx = x0; tx < x1; tx += ts) {
                int w = Math.min(ts, x1 - tx), h = Math.min(ts, y1 - ty);
                int uw = w * 16 / ts, vh = h * 16 / ts;
                if (uw <= 0 || vh <= 0) continue;
                gg.blit(tex, tx, ty, w, h, 0f, v, uw, vh, 16, texH);
            }
        }
        if (tint != -1) RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    /** Same, but every tile picks one of two textures and a random brightness so the pattern does not repeat visibly. */
    public static void mixed(GuiGraphics gg, ResourceLocation a, ResourceLocation b, int x0, int y0, int x1, int y1, int ts, long seed, int tint, int shadeMax) {
        for (int ty = y0; ty < y1; ty += ts) {
            for (int tx = x0; tx < x1; tx += ts) {
                long h = hash(seed + tx * 31L + ty * 17L);
                ResourceLocation t = (h & 3) == 0 ? b : a;
                tile(gg, t, tx, ty, Math.min(x1, tx + ts), Math.min(y1, ty + ts), ts, 16, 0, tint);
                int shade = (int) ((h >>> 8) & 0xFF) * shadeMax / 255;
                if (shade > 0) gg.fill(tx, ty, Math.min(x1, tx + ts), Math.min(y1, ty + ts), argb(0x000000, shade / 255f));
            }
        }
    }

    /** Soft round-ish glow (stacked translucent boxes), centred on cx, cy. */
    public static void glow(GuiGraphics gg, float cx, float cy, int r, int rgb, float strength) {
        for (int k = r; k >= 2; k -= 2) {
            float a = strength * (1f - k / (float) (r + 2)) * 0.5f;
            gg.fill((int) (cx - k), (int) (cy - k * 0.8f), (int) (cx + k), (int) (cy + k * 0.8f), argb(rgb, a));
        }
    }

    public static void vignette(GuiGraphics gg, int x0, int y0, int x1, int y1, int rgb, float edge) {
        int w = (x1 - x0) / 6, h = (y1 - y0) / 7;
        gg.fillGradient(x0, y0, x1, y0 + h, argb(rgb, edge), argb(rgb, 0f));
        gg.fillGradient(x0, y1 - h, x1, y1, argb(rgb, 0f), argb(rgb, edge));
        for (int i = 0; i < w; i += 2) {
            float a = edge * (1f - i / (float) w) * 0.7f;
            gg.fill(x0 + i, y0, x0 + i + 2, y1, argb(rgb, a));
            gg.fill(x1 - i - 2, y0, x1 - i, y1, argb(rgb, a));
        }
    }

    // ------------------------------------------------------------------ 0: overworld (grass, path of dirt, trees, flowers, drifting cloud shadows)
    private static void overworld(GuiGraphics gg, int x0, int y0, int x1, int y1, float t, long seed) {
        int w = x1 - x0, h = y1 - y0;
        mixed(gg, GRASS, GRASS, x0, y0, x1, y1, 32, seed, 0x79C05A, 40);
        // a winding dirt path along the outer edge of the lane (kept away from the card zones)
        for (int y = y0; y < y1; y += 8) {
            float off = Mth.sin(y * 0.035f + seed) * 6f;
            int px = (int) (x0 + w * 0.5f + off) - 5;
            tile(gg, DIRT, px, y, px + 10, Math.min(y1, y + 8), 32, 16, 0, 0xB89A7A);
        }
        gg.fill(x0, y0, x1, y1, 0x14000000);
        // flowers
        int[] cols = {0xE8383D, 0xF7E34A, 0x4FA7F0, 0xF4F4F4, 0xD95BE0};
        for (int i = 0; i < 26; i++) {
            float fx = x0 + 6 + rnd(seed, i) * (w - 12), fy = y0 + 6 + rnd(seed, i + 100) * (h - 12);
            int c = cols[i % cols.length];
            float sway = Mth.sin(t * 0.07f + i) * 0.6f;
            gg.fill((int) (fx + sway), (int) fy, (int) (fx + sway) + 2, (int) fy + 2, 0xFF000000 | c);
            gg.fill((int) fx, (int) fy + 2, (int) fx + 1, (int) fy + 4, 0xFF2F6B1E);
        }
        // trees seen from above (leaf crown + shadow), close to the lane edges
        for (int i = 0; i < 5; i++) {
            boolean left = i % 2 == 0;
            float tx = left ? x0 + 8 + rnd(seed, 300 + i) * 10 : x1 - 28 - rnd(seed, 300 + i) * 10;
            float ty = y0 + 40 + rnd(seed, 330 + i) * (h - 90);
            int s = 22 + (int) (rnd(seed, 360 + i) * 8);
            gg.fill((int) tx + 3, (int) ty + 4, (int) tx + s + 3, (int) ty + s + 4, 0x33000000);
            tile(gg, LEAVES, (int) tx, (int) ty, (int) tx + s, (int) ty + s, 16, 16, 0, 0x5FA844);
            gg.fill((int) tx + s / 2 - 2, (int) ty + s / 2 - 2, (int) tx + s / 2 + 2, (int) ty + s / 2 + 2, 0xFF5B4326);
        }
        // cloud shadows drifting across
        for (int i = 0; i < 3; i++) {
            float cx = ((t * 0.25f + i * w * 0.7f + rnd(seed, 500 + i) * w) % (w + 80)) - 40 + x0;
            float cy = y0 + (rnd(seed, 520 + i) * 0.8f + 0.1f) * h;
            gg.fill((int) cx, (int) cy, (int) cx + 60, (int) cy + 18, 0x16000000);
            gg.fill((int) cx + 14, (int) cy - 8, (int) cx + 48, (int) cy + 24, 0x16000000);
        }
        vignette(gg, x0, y0, x1, y1, 0x10300A, 0.35f);
    }

    // ------------------------------------------------------------------ 1: cave (stone to deepslate, ores, torches, dripstone, drips)
    private static void cave(GuiGraphics gg, int x0, int y0, int x1, int y1, float t, long seed) {
        int w = x1 - x0, h = y1 - y0;
        mixed(gg, STONE, ANDESITE, x0, y0, x1, y1, 32, seed, -1, 45);
        // deepslate fades in toward the bottom
        mixed(gg, DEEPSLATE, DEEPSLATE, x0, y0 + h / 2, x1, y1, 32, seed + 5, -1, 40);
        gg.fillGradient(x0, y0 + h / 2 - 24, x1, y0 + h / 2 + 2, 0x00000000, 0x55000000);
        // ore clusters
        int[] ore = {0x1E1E1E, 0xD8AF93, 0xE07B39, 0x4AEDD9, 0xDDD2C0};
        for (int i = 0; i < 14; i++) {
            float ox = x0 + 8 + rnd(seed, i) * (w - 24), oy = y0 + 20 + rnd(seed, i + 40) * (h - 40);
            int c = ore[i % ore.length];
            for (int k = 0; k < 4; k++) {
                int dx = (int) (rnd(seed, i * 9 + k) * 8), dy = (int) (rnd(seed, i * 9 + k + 500) * 7);
                gg.fill((int) ox + dx, (int) oy + dy, (int) ox + dx + 3, (int) oy + dy + 3, 0xFF000000 | c);
            }
            if (c == 0x4AEDD9) glow(gg, ox + 5, oy + 4, 12, c, 0.35f + 0.15f * Mth.sin(t * 0.1f + i));
        }
        // stalactites hanging from the ceiling
        for (int i = 0; i < 7; i++) {
            float sx = x0 + 6 + rnd(seed, 700 + i) * (w - 18);
            int len = 8 + (int) (rnd(seed, 720 + i) * 14);
            for (int k = 0; k < len; k += 2) gg.fill((int) sx + k / 5, y0 + k, (int) sx + Math.max(k / 5 + 1, 8 - k / 5), y0 + k + 2, 0xFF6B6359);
        }
        // water drips
        for (int i = 0; i < 4; i++) {
            float cyc = (t * 1.6f + i * 47) % 130;
            if (cyc < 40) {
                float dx = x0 + 10 + rnd(seed, 800 + i) * (w - 20);
                gg.fill((int) dx, (int) (y0 + 14 + cyc * cyc / 16f), (int) dx + 1, (int) (y0 + 17 + cyc * cyc / 16f), 0xAA6FA8FF);
            }
        }
        // torches on the side walls: flickering warm light
        for (int i = 0; i < 3; i++) {
            float ty = y0 + h * (0.22f + 0.3f * i);
            float tx = (i % 2 == 0) ? x0 + 10 : x1 - 10;
            float fl = 0.75f + 0.25f * Mth.sin(t * 0.37f + i * 2.1f) * Mth.sin(t * 0.13f + i);
            glow(gg, tx, ty, 38, 0xFFB030, 0.55f * fl);
            gg.fill((int) tx - 1, (int) ty, (int) tx + 1, (int) ty + 8, 0xFF6B4A1F);
            gg.fill((int) tx - 1, (int) ty - 3, (int) tx + 1, (int) ty, 0xFFFFD060);
            gg.fill((int) tx, (int) ty - 5, (int) tx + 1, (int) ty - 3, 0xFFFF8A20);
        }
        vignette(gg, x0, y0, x1, y1, 0x000000, 0.5f);
    }

    // ------------------------------------------------------------------ 2: nether (netherrack, soul sand, lava pools, glowstone, embers)
    private static void nether(GuiGraphics gg, int x0, int y0, int x1, int y1, float t, long seed) {
        int w = x1 - x0, h = y1 - y0;
        mixed(gg, NETHERRACK, NETHER_BRICKS, x0, y0, x1, y1, 32, seed, -1, 40);
        // soul sand patches
        for (int i = 0; i < 3; i++) {
            int sx = x0 + (int) (rnd(seed, i) * (w - 50)), sy = y0 + 40 + (int) (rnd(seed, i + 9) * (h - 110));
            tile(gg, SOUL_SAND, sx, sy, sx + 48, sy + 32, 16, 16, 0, 0xA08C82);
        }
        // lava pools at the bottom corners and top edge, using the animated lava texture
        int frame = (int) (t / 3f) % 20;
        int[][] pools = {{x0, y1 - 46, x0 + 38, y1}, {x1 - 44, y1 - 36, x1, y1}, {x0 + w / 2 - 22, y0, x0 + w / 2 + 22, y0 + 20}};
        for (int[] p : pools) {
            glow(gg, (p[0] + p[2]) / 2f, (p[1] + p[3]) / 2f, 56, 0xFF5A10, 0.45f + 0.1f * Mth.sin(t * 0.09f + p[0]));
            tile(gg, LAVA, p[0], p[1], p[2], p[3], 32, 320, frame, -1);
            gg.fill(p[0], p[1], p[2], p[1] + 2, 0x66000000);
        }
        // glowstone clusters
        for (int i = 0; i < 2; i++) {
            int gx = x0 + 8 + (int) (rnd(seed, 40 + i) * (w - 40)), gy = y0 + 8 + (int) (rnd(seed, 50 + i) * 20);
            glow(gg, gx + 8, gy + 8, 30, 0xFFDD70, 0.4f);
            tile(gg, GLOWSTONE, gx, gy, gx + 16, gy + 16, 16, 16, 0, -1);
        }
        // rising embers
        for (int i = 0; i < 26; i++) {
            float sp = 0.25f + rnd(seed, 100 + i) * 0.5f;
            float py = y1 - ((t * sp + rnd(seed, 130 + i) * h) % h);
            float px = x0 + rnd(seed, 160 + i) * w + Mth.sin(t * 0.05f + i) * 4f;
            float life = (y1 - py) / h;
            int c = i % 3 == 0 ? 0xFFE060 : 0xFF7A20;
            gg.fill((int) px, (int) py, (int) px + 2, (int) py + 2, argb(c, 0.9f * (1f - life)));
        }
        gg.fillGradient(x0, y0, x1, y1, 0x22300000, 0x55FF2800);        // red haze, hotter at the bottom
        vignette(gg, x0, y0, x1, y1, 0x200000, 0.45f);
    }

    // ------------------------------------------------------------------ 3: the end (end stone, void stars, obsidian pillars with crystals, drifting motes)
    private static void end(GuiGraphics gg, int x0, int y0, int x1, int y1, float t, long seed) {
        int w = x1 - x0, h = y1 - y0;
        mixed(gg, END_STONE, END_STONE, x0, y0, x1, y1, 32, seed, -1, 55);
        gg.fill(x0, y0, x1, y1, 0x77120A24);                            // dim it: the void is dark
        // stars twinkling
        for (int i = 0; i < 38; i++) {
            float sx = x0 + rnd(seed, i) * w, sy = y0 + rnd(seed, i + 50) * h;
            float tw = 0.5f + 0.5f * Mth.sin(t * (0.05f + rnd(seed, i + 90) * 0.12f) + i * 1.7f);
            gg.fill((int) sx, (int) sy, (int) sx + 1, (int) sy + 1, argb(i % 4 == 0 ? 0xE8B0FF : 0xFFFFFF, 0.25f + 0.65f * tw));
        }
        // obsidian pillars (top-down) with a pulsing crystal glow
        int[][] pil = {{x0 + 8, y0 + 44}, {x1 - 30, y0 + 44}, {x0 + 8, y1 - 62}, {x1 - 30, y1 - 62}};
        for (int i = 0; i < pil.length; i++) {
            if (i >= 2 && (hash(seed) & 1) == 0) continue;               // not every lane has all four, so scenes differ
            int px = pil[i][0], py = pil[i][1];
            float pulse = 0.55f + 0.35f * Mth.sin(t * 0.08f + i * 1.3f);
            glow(gg, px + 11, py + 11, 38, 0xD060FF, 0.55f * pulse);
            tile(gg, OBSIDIAN, px, py, px + 22, py + 22, 16, 16, 0, -1);
            gg.fill(px + 8, py + 8, px + 14, py + 14, argb(0xFF90FF, 0.5f + 0.5f * pulse));      // crystal
        }
        // floating motes
        for (int i = 0; i < 22; i++) {
            float py = y1 - ((t * (0.15f + rnd(seed, 200 + i) * 0.3f) + rnd(seed, 230 + i) * h) % h);
            float px = x0 + rnd(seed, 260 + i) * w + Mth.sin(t * 0.03f + i * 2f) * 6f;
            gg.fill((int) px, (int) py, (int) px + 2, (int) py + 2, argb(0xC87BFF, 0.5f * Mth.sin((y1 - py) / h * 3.14f)));
        }
        gg.fillGradient(x0, y1 - 60, x1, y1, 0x00000000, 0x553A1060);   // low purple mist
        vignette(gg, x0, y0, x1, y1, 0x050010, 0.55f);
    }

    // ------------------------------------------------------------------ 4: ancient city (deepslate tiles, sculk growth, soul lamps, shrieker pulse)
    private static void city(GuiGraphics gg, int x0, int y0, int x1, int y1, float t, long seed) {
        int w = x1 - x0, h = y1 - y0;
        mixed(gg, DEEPSLATE_TILES, DEEPSLATE, x0, y0, x1, y1, 32, seed, -1, 70);
        gg.fill(x0, y0, x1, y1, 0x55000A10);
        // sculk growths (blotches of the sculk texture with a faint glow)
        for (int i = 0; i < 6; i++) {
            int sx = x0 + (int) (rnd(seed, i) * (w - 56)), sy = y0 + 30 + (int) (rnd(seed, i + 20) * (h - 80));
            int sw = 28 + (int) (rnd(seed, i + 40) * 28), sh = 16 + (int) (rnd(seed, i + 60) * 18);
            tile(gg, SCULK, sx, sy, sx + sw, sy + sh, 16, 16, 0, -1);
            glow(gg, sx + sw / 2f, sy + sh / 2f, 30, 0x2FD8D0, 0.18f + 0.08f * Mth.sin(t * 0.06f + i));
        }
        // soul lamps on the walls (cold blue-teal light)
        for (int i = 0; i < 4; i++) {
            float ly = y0 + h * (0.14f + 0.22f * i);
            float lx = (i % 2 == 0) ? x0 + 9 : x1 - 9;
            float fl = 0.7f + 0.3f * Mth.sin(t * 0.11f + i * 1.9f);
            glow(gg, lx, ly, 40, 0x35E6D6, 0.5f * fl);
            gg.fill((int) lx - 2, (int) ly - 3, (int) lx + 2, (int) ly + 4, 0xFF1A3F46);
            gg.fill((int) lx - 1, (int) ly - 2, (int) lx + 1, (int) ly + 3, 0xFF7FFFF0);
        }
        // a slow shrieker pulse expanding from the middle of the lane
        float cyc = (t * 0.6f + (hash(seed) & 63)) % 110;
        if (cyc < 70) {
            float r = cyc * 1.6f, a = 0.5f * (1f - cyc / 70f);
            int cx = (x0 + x1) / 2, cy = (y0 + y1) / 2;
            int rr = (int) r;
            int c = argb(0x2FE0D0, a);
            gg.fill(cx - rr, cy - rr * 3 / 4, cx + rr, cy - rr * 3 / 4 + 1, c);
            gg.fill(cx - rr, cy + rr * 3 / 4, cx + rr, cy + rr * 3 / 4 + 1, c);
            gg.fill(cx - rr, cy - rr * 3 / 4, cx - rr + 1, cy + rr * 3 / 4, c);
            gg.fill(cx + rr, cy - rr * 3 / 4, cx + rr + 1, cy + rr * 3 / 4, c);
        }
        // drifting spores
        for (int i = 0; i < 16; i++) {
            float py = y1 - ((t * (0.12f + rnd(seed, 300 + i) * 0.2f) + rnd(seed, 330 + i) * h) % h);
            float px = x0 + rnd(seed, 360 + i) * w + Mth.sin(t * 0.04f + i) * 5f;
            gg.fill((int) px, (int) py, (int) px + 1, (int) py + 1, argb(0x7FFFF0, 0.6f));
        }
        vignette(gg, x0, y0, x1, y1, 0x000608, 0.65f);
    }

    // ------------------------------------------------------------------ 5: ocean (animated water, light shafts, kelp, sand floor with coral, fish, bubbles)
    private static void ocean(GuiGraphics gg, int x0, int y0, int x1, int y1, float t, long seed) {
        int w = x1 - x0, h = y1 - y0;
        int frame = (int) (t / 2f) % 32;
        tile(gg, WATER, x0, y0, x1, y1, 32, 512, frame, 0x3F76E4);
        gg.fillGradient(x0, y0, x1, y1, 0x2290D8FF, 0x99061A5E);        // lighter at the surface, dark in the deep
        // light shafts
        for (int i = 0; i < 4; i++) {
            float sx = x0 + (rnd(seed, i) * 0.9f + 0.05f) * w + Mth.sin(t * 0.015f + i * 2f) * 14f;
            float a = 0.07f + 0.04f * Mth.sin(t * 0.04f + i);
            for (int k = 0; k < h; k += 4) gg.fill((int) (sx + k * 0.22f), y0 + k, (int) (sx + k * 0.22f) + 14 + k / 12, y0 + k + 4, argb(0xFFFFFF, a * (1f - k / (float) h)));
        }
        // sand floor + coral + kelp along the bottom
        int floor = y1 - 20;
        mixed(gg, SAND, SAND, x0, floor, x1, y1, 32, seed, 0xC9B98A, 40);
        gg.fillGradient(x0, floor - 8, x1, floor + 2, 0x00000000, 0x33000000);
        int[] coral = {0xE05AA0, 0xF28A2E, 0x9A5AE0, 0xE8D84A, 0x4ACBE0};
        for (int i = 0; i < 9; i++) {
            float cx = x0 + 6 + rnd(seed, 40 + i) * (w - 16);
            int c = coral[i % coral.length], ch = 7 + (int) (rnd(seed, 60 + i) * 9);
            gg.fill((int) cx, floor + 4 - ch, (int) cx + 3, floor + 4, 0xFF000000 | c);
            gg.fill((int) cx - 2, floor + 4 - ch + 3, (int) cx + 5, floor + 4 - ch + 6, 0xFF000000 | c);
            gg.fill((int) cx, floor + 4 - ch, (int) cx + 3, floor + 5 - ch, 0x55FFFFFF);
        }
        for (int i = 0; i < 6; i++) {
            float kx = x0 + 6 + rnd(seed, 80 + i) * (w - 12);
            int len = 40 + (int) (rnd(seed, 100 + i) * 50);
            for (int s = 0; s < len; s += 4) {
                float sway = Mth.sin(t * 0.07f + s * 0.07f + i * 1.3f) * (1f + s * 0.04f);
                gg.fill((int) (kx + sway), floor + 2 - s, (int) (kx + sway) + 3, floor + 2 - s + 4, (s / 4) % 2 == 0 ? 0xFF2E8B2E : 0xFF3FA83F);
            }
        }
        // fish darting across
        int[] fc = {0xF28A2E, 0xE8E8E8, 0xE05A5A};
        for (int i = 0; i < 3; i++) {
            float sp = 0.5f + rnd(seed, 150 + i) * 0.5f;
            boolean right = i % 2 == 0;
            float fx = ((t * sp + rnd(seed, 170 + i) * (w + 40)) % (w + 40));
            float px = right ? x0 + fx - 20 : x1 - fx + 20;
            float py = y0 + 40 + rnd(seed, 190 + i) * (h - 110) + Mth.sin(t * 0.06f + i) * 3f;
            int c = 0xFF000000 | fc[i];
            int d = right ? 1 : -1;
            gg.fill((int) px, (int) py, (int) px + 7 * d, (int) py + 3, c);
            gg.fill((int) px - 3 * d, (int) py - 1, (int) px, (int) py + 4, c);
            gg.fill((int) px + 5 * d, (int) py, (int) px + 6 * d, (int) py + 1, 0xFF000000);
        }
        // bubbles
        for (int i = 0; i < 20; i++) {
            float py = y1 - ((t * (0.3f + rnd(seed, 210 + i) * 0.4f) + rnd(seed, 240 + i) * h) % h);
            float px = x0 + rnd(seed, 270 + i) * w + Mth.sin(t * 0.06f + i * 1.7f) * 3f;
            gg.fill((int) px, (int) py, (int) px + 2, (int) py + 2, 0x88DDF4FF);
            gg.fill((int) px, (int) py, (int) px + 1, (int) py + 1, 0xCCFFFFFF);
        }
        vignette(gg, x0, y0, x1, y1, 0x001030, 0.35f);
    }
}
