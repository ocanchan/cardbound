package com.cardbound.showdown.table.client;

import com.cardbound.client.CardBacks;
import com.cardbound.showdown.net.CardView;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Card backs on the table, per set. The designs come from the Cardbound framework ({@link CardBacks}: the JSON files in
 * {@code data/.../cardbound/card_backs}, the generated colours for a set nobody designed); this class only turns one into a
 * texture, because the table draws cards as quads in the world and the framework draws backs with GuiGraphics.
 *
 * <p>A design is painted once into a 64x96 image (twice the framework's 32x48 design grid, same shapes, same colours) and
 * kept until the resources reload. A design that is drawn by Java code ({@code Theme.custom}, can be animated) cannot be
 * turned into a still image here, so it falls back to the base back, the Cardbound back.
 *
 * <p>Only cards the viewer already knows get their set's back. The opponent's face-down cards and deck show the base back: a set
 * is a hint about the type, and the client must not learn it before the round is resolved.
 */
public final class TableBacks {
    /** The Cardbound game's own back (the framework's picture): the base back, for anything the viewer must not know. */
    private static final ResourceLocation CARDBOUND_BACK = new ResourceLocation("cardbound", "textures/gui/card_back/cardbound.png");
    /** Drawn from that picture; if the picture is missing the colours below (the framework's default navy back) are drawn instead. */
    private static final CardBacks.Theme BASE = new CardBacks.Theme(0xFF14143A, 0xFF2E2E7A, 0xFF1D1D55, 0xFF262668, 0xFFFFD24D,
            null, CARDBOUND_BACK, null);

    private static final int W = 64, H = 96;                 // image size
    private static final int GX = 32, GY = 48;               // the framework's design grid is 32 x 48, centred on (0, 0)
    private static final int K = 2;                          // image pixels per grid unit

    private static final Map<CardBacks.Theme, ResourceLocation> CACHE = new HashMap<>();
    private static int serial;

    private static List<CardView> deckForHand;
    private static ResourceLocation deckBack;

    private TableBacks() {}

    /** The base back: the Cardbound back. Also what a back falls back to if its design cannot be drawn. */
    public static ResourceLocation generic() {
        return forTheme(BASE);
    }

    /** The back of this card: its set's design, or the base back if it has none we can draw. */
    public static ResourceLocation of(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return generic();
        try {
            return forTheme(CardBacks.themeOf(stack));
        } catch (RuntimeException ex) {
            return generic();
        }
    }

    /** My deck pile: the back most of my hand has (the client does not know the deck itself). */
    public static ResourceLocation myDeck() {
        List<CardView> hand = TableClient.hand;
        if (hand == deckForHand && deckBack != null) return deckBack;
        deckForHand = hand;
        deckBack = generic();
        Map<ResourceLocation, Integer> count = new HashMap<>();
        int best = 0;
        for (CardView c : hand) {
            ResourceLocation b = of(c.stack());
            int n = count.merge(b, 1, Integer::sum);
            if (n > best) { best = n; deckBack = b; }
        }
        return deckBack;
    }

    /** The back of the i-th card of my hand that is not lying on the table (the fan in my hand). */
    public static ResourceLocation unplaced(int i) {
        List<CardView> hand = TableClient.hand;
        int seen = 0;
        for (int h = 0; h < hand.size(); h++) {
            if (TableClient.isPlaced(h)) continue;
            if (seen++ == i) return of(hand.get(h).stack());
        }
        return generic();
    }

    /** Forget every baked back (the resources reloaded: the designs may have changed). */
    public static void clear() {
        Minecraft mc = Minecraft.getInstance();
        for (ResourceLocation rl : CACHE.values()) if (rl.getNamespace().equals("cardbound")) mc.getTextureManager().release(rl);
        CACHE.clear();
        deckForHand = null;
        deckBack = null;
    }

    // ---------- baking ----------
    private static ResourceLocation forTheme(CardBacks.Theme th) {
        ResourceLocation rl = CACHE.get(th);
        if (rl == null) {
            rl = bake(th);
            CACHE.put(th, rl);
        }
        return rl;
    }

    private static ResourceLocation bake(CardBacks.Theme th) {
        if (th.custom() != null) return generic();
        NativeImage img = new NativeImage(W, H, true);
        try {
            img.fillRect(0, 0, W, H, 0);
            if (!paintPicture(img, th)) paintDesign(img, th);
        } catch (Exception ex) {
            img.close();
            return MissingTextureAtlasSprite.getLocation();
        }
        ResourceLocation rl = new ResourceLocation("cardbound", "table_back/" + serial++);
        Minecraft.getInstance().getTextureManager().register(rl, new DynamicTexture(img));
        return rl;
    }

    /** A design with a whole-card picture: scaled to the card. False if the picture is missing (the colours are drawn then). */
    private static boolean paintPicture(NativeImage img, CardBacks.Theme th) {
        if (th.texture() == null) return false;
        try (NativeImage src = read(th.texture())) {
            if (src == null) return false;
            for (int y = 0; y < H; y++)
                for (int x = 0; x < W; x++)
                    put(img, x, y, average(src, x * src.getWidth() / W, y * src.getHeight() / H,
                            Math.max(x * src.getWidth() / W + 1, (x + 1) * src.getWidth() / W),
                            Math.max(y * src.getHeight() / H + 1, (y + 1) * src.getHeight() / H)));
            return true;
        }
    }

    /** The framed design, step by step the same as {@code CardBacks.draw}. */
    private static void paintDesign(NativeImage img, CardBacks.Theme th) {
        fill(img, -16, -24, 16, 24, th.outline());
        fill(img, -14, -22, 14, 22, th.rim());
        fill(img, -11, -19, 11, 19, th.field());
        fill(img, -9, -17, 9, 17, th.panel());

        NativeImage emblem = th.emblemTexture() == null ? null : read(th.emblemTexture());
        int stud = emblem != null ? th.rim() : th.emblem();
        fill(img, -11, -19, -7, -15, stud);
        fill(img, 7, -19, 11, -15, stud);
        fill(img, -11, 15, -7, 19, stud);
        fill(img, 7, 15, 11, 19, stud);
        if (emblem != null) {                                  // a 16x16 picture drawn 20x20 in the middle
            try (emblem) {
                int size = 20 * K;
                int x0 = (-10 + GX / 2) * K, y0 = (-10 + GY / 2) * K;
                for (int y = 0; y < size; y++)
                    for (int x = 0; x < size; x++)
                        put(img, x0 + x, y0 + y, emblem.getPixelRGBA(x * emblem.getWidth() / size, y * emblem.getHeight() / size));
            }
        } else {                                               // the default emblem: a diamond
            fill(img, -2, -9, 2, 9, th.emblem());
            fill(img, -9, -2, 9, 2, th.emblem());
            fill(img, -6, -6, 6, 6, th.emblem());
            fill(img, -2, -2, 2, 2, 0xFFFFFFFF);
        }
    }

    // ---------- pixels ----------
    /** A rectangle in the framework's grid units (x -16..16, y -24..24, y down), as {@code GuiGraphics.fill} takes it. */
    private static void fill(NativeImage img, int gx0, int gy0, int gx1, int gy1, int argb) {
        int abgr = (argb & 0xFF00FF00) | ((argb >> 16) & 0xFF) | ((argb & 0xFF) << 16);
        for (int y = (gy0 + GY / 2) * K; y < (gy1 + GY / 2) * K; y++)
            for (int x = (gx0 + GX / 2) * K; x < (gx1 + GX / 2) * K; x++)
                put(img, x, y, abgr);
    }

    /** Draws an ABGR pixel over what is there (NativeImage keeps ABGR), honouring its alpha. */
    private static void put(NativeImage img, int x, int y, int abgr) {
        if (x < 0 || y < 0 || x >= W || y >= H) return;
        int a = abgr >>> 24;
        if (a == 0) return;
        if (a == 255) { img.setPixelRGBA(x, y, abgr); return; }
        int dst = img.getPixelRGBA(x, y);
        int out = 0;
        for (int shift = 0; shift < 24; shift += 8) {
            int s = (abgr >> shift) & 255, d = (dst >> shift) & 255;
            out |= ((s * a + d * (255 - a)) / 255) << shift;
        }
        int da = dst >>> 24;
        out |= (a + da * (255 - a) / 255) << 24;
        img.setPixelRGBA(x, y, out);
    }

    /** The mean colour of the source pixels x0..x1, y0..y1 (a big picture is shrunk smoothly instead of skipping pixels). */
    private static int average(NativeImage src, int x0, int y0, int x1, int y1) {
        long a = 0, b = 0, g = 0, r = 0;
        int n = 0;
        for (int y = y0; y < y1 && y < src.getHeight(); y++)
            for (int x = x0; x < x1 && x < src.getWidth(); x++) {
                int p = src.getPixelRGBA(x, y);
                int pa = p >>> 24;
                a += pa;
                b += ((p >> 16) & 255) * pa;                    // weighted by alpha so a see-through edge does not darken
                g += ((p >> 8) & 255) * pa;
                r += (p & 255) * pa;
                n++;
            }
        if (n == 0 || a == 0) return 0;
        return (int) (a / n) << 24 | (int) (b / a) << 16 | (int) (g / a) << 8 | (int) (r / a);
    }

    /** A picture from the resources, or null if it is missing or unreadable. The caller closes it. */
    private static NativeImage read(ResourceLocation rl) {
        var res = Minecraft.getInstance().getResourceManager().getResource(rl);
        if (res.isEmpty()) return null;
        try (InputStream in = res.get().open()) {
            return NativeImage.read(in);
        } catch (Exception ex) {
            return null;
        }
    }
}
