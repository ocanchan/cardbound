package com.cardbound.storage;

import com.cardbound.Cardbound;
import com.cardbound.card.CardInfo;
import com.cardbound.card.CardProviders;
import com.cardbound.client.CardGfx;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/**
 * The binder, opened. There is no panel and no hand-drawn book: this screen draws the item's OWN models (tools/make_binder_3d.py:
 * boards, page leaf, cover leaf) in 3D, with the real card items sitting in the sleeves, and the held first-person binder is hidden
 * ({@link BinderHandHider}) so it looks like the book in your hand lifting up and opening. The menu underneath only exists because Minecraft needs
 * one to take the mouse and sync slots; slots are laid out and hit-tested here (menu slot x/y are ignored), so saved data is unchanged.
 *
 * <p>Book space: 1 unit = 1 model pixel (1/16 block) of the binder3d models, origin = middle of the spine, x right, y DOWN, z toward the
 * viewer, the page plane is z = 0. The SK_* sleeve layout below matches the page art in make_binder_3d.py: change both together.
 */
public class BinderScreen extends AbstractContainerScreen<CardStorageMenu> {
    private static final float HALF_W = 9f, BOARD_H = 13f;                                  // one side of the spread
    private static final float SK_W = 2.25f, SK_H = 3.375f, PITCH_X = 2.625f, PITCH_Y = 3.75f, SK_X0 = 0.5f, SK_Y0 = -5.4375f;   // right page, first sleeve's top-left
    private static final float TILT = 0.38f, LIFT = 0.8f, CARD_Z = 0.3f;                    // LIFT: a turning leaf rides above the cards on the pages
    private static final int PER_PAGE = 9, PER_SPREAD = 18;
    private static final float BOOK_Z = 300f;                                               // the whole book sits in front of the veil: its tilted top edge would otherwise go behind z = 0 and be depth-clipped
    private static final float UI_Z = 900f;                                                 // tray, header, preview sit in front of the book

    private final int spreads, size;
    private final int color;
    private final ItemStack binder;
    private final String coverModel;
    private int cur, target, flipDir;
    private float flipT, openT, time;
    private boolean openSound;
    private long last = System.nanoTime();

    // layout (screen space)
    private float bx, by, u, sway, tilt;                         // spine centre, pixels per book unit, view angles
    private final Matrix4f bookM = new Matrix4f();
    private final Vector3f tmp = new Vector3f();
    private float p0x, p0y, i00, i01, i10, i11, bkx, bky;        // screen -> page plane (z = 0)
    private int trayX, trayY, tabY;
    private static boolean trayPref = true;      // remembered between opens
    private float trayAnim = 1f, trayShown = 1f;
    private float qx, qy, qw, qh;                // result of trayRect (no per-frame allocation)
    private boolean batching;                    // true while quads are appended to one shared buffer
    private BufferBuilder bb;
    private int hoverIdx = -1;
    private boolean interactive;

    public BinderScreen(CardStorageMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 176;
        this.imageHeight = 222;
        this.size = menu.rules().size();
        this.spreads = Math.max(1, (size + PER_SPREAD - 1) / PER_SPREAD);
        int c = BinderItem.DEFAULT_COLOR;
        ItemStack found = ItemStack.EMPTY;
        for (ItemStack st : new ItemStack[]{inv.player.getMainHandItem(), inv.player.getOffhandItem()})
            if (st.getItem() instanceof BinderItem b) { c = b.getColor(st); found = st; break; }
        this.binder = found;
        this.color = 0xFF000000 | c;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(found.getItem());
        String cover = StorageClient.coverFor(id);
        this.coverModel = cover != null ? cover : "cover_binder";   // add-on binders that did not call StorageClient.addCover show the plain one
    }

    // ---------------------------------------------------------------- animation

    private static float ease(float t) { t = Mth.clamp(t, 0f, 1f); return t * t * (3f - 2f * t); }

    private void update() {
        long now = System.nanoTime();
        float dt = Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        time += dt * 20f;
        if (openT < 1f) {
            if (!openSound) { openSound = true; sound(SoundEvents.ARMOR_EQUIP_LEATHER, 0.9f); }
            openT = Math.min(1f, openT + dt / 0.85f);
        } else if (flipDir == 0 && target != cur) {
            flipDir = Integer.signum(target - cur);
            flipT = 0;
            sound(SoundEvents.BOOK_PAGE_TURN, 0.9f + 0.2f * (float) Math.random());
        }
        if (flipDir != 0) {
            flipT += dt / (Math.abs(target - cur) > 1 ? 0.28f : 0.55f);
            if (flipT >= 1f) { cur += flipDir; flipDir = 0; flipT = 0; }
        }
        boolean wantTray = trayPref || !menu.getCarried().isEmpty();   // stays open while a card is in hand
        trayAnim = Mth.clamp(trayAnim + (wantTray ? dt : -dt) / 0.25f, 0f, 1f);
        trayShown = ease(trayAnim);
        interactive = openT >= 1f && flipDir == 0;
    }

    private static void sound(net.minecraft.sounds.SoundEvent e, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(e, pitch));
    }

    private void jump(int t) { if (openT >= 1f) target = Mth.clamp(t, 0, spreads - 1); }

    // ---------------------------------------------------------------- layout, book space, hit testing

    private void layout(int mx, int my) {
        trayX = (width - 162) / 2;
        trayY = Math.round(height + 7 - 87 * trayShown);
        tabY = trayY - 17;
        float top = 36, bottom = tabY - 4;
        float fit = Math.min((width - 90f) / (2 * HALF_W + 1f), (bottom - top) / (BOARD_H + 1f));
        float rise = ease(Mth.clamp(openT * 3f, 0f, 1f));                              // the book comes up from where the hand held it...
        float uFinal = Math.max(4f, Math.min(fit, 34f));
        // Tell recipe viewers (EMI, JEI) where this screen's own area is: the book and the tray, full height. They place their panels and search box
        // around the container bounds, and the default 176 x 166 box left them on top of the tray (a click on the hotbar went to the search field).
        imageWidth = Math.max(178, Math.round(2 * (HALF_W + 0.5f) * uFinal));
        imageHeight = height;
        leftPos = Math.round((width - imageWidth) / 2f);
        topPos = 0;
        u = uFinal * (0.7f + 0.3f * rise);
        float cx = width / 2f - (1f - ease(openT)) * (HALF_W / 2f) * u;               // ...closed it sits on the right half; opening slides it to the middle
        bx = cx + (1f - rise) * width * 0.22f;
        by = (top + bottom) / 2f + (1f - rise) * height * 0.30f;
        sway = Mth.clamp((mx - width / 2f) / width, -0.5f, 0.5f) * -0.12f;
        tilt = TILT + Mth.clamp((my - height / 2f) / height, -0.5f, 0.5f) * 0.08f;

        bookM.identity().translate(bx, by, BOOK_Z).scale(u).rotateY(sway).rotateX(tilt);   // same chain as applyBook, for hit testing
        bookM.transformPosition(0f, 0f, 0f, tmp); p0x = tmp.x; p0y = tmp.y;
        bookM.transformPosition(1f, 0f, 0f, tmp); float ax = tmp.x - p0x, ay = tmp.y - p0y;
        bookM.transformPosition(0f, 1f, 0f, tmp); float cx2 = tmp.x - p0x, cy2 = tmp.y - p0y;
        float det = ax * cy2 - cx2 * ay;
        if (Math.abs(det) < 1e-6f) det = 1e-6f;
        i00 = cy2 / det; i01 = -cx2 / det; i10 = -ay / det; i11 = ax / det;
    }

    private void applyBook(PoseStack ps) {
        ps.translate(bx, by, BOOK_Z);
        ps.scale(u, u, u);
        ps.mulPose(Axis.YP.rotation(sway));      // yaw OUTSIDE the tilt: in this order it only narrows the book, it never makes one side higher than the other
        ps.mulPose(Axis.XP.rotation(tilt));
    }

    private void toBook(double mx, double my) {
        float dx = (float) mx - p0x, dy = (float) my - p0y;
        bkx = i00 * dx + i01 * dy;
        bky = i10 * dx + i11 * dy;
    }

    /** Centre of sleeve column/row on a page, book space. side 1 = right page, 0 = left page (same reading order: column 0 is leftmost). */
    private static float slotX(int side, int col) {
        return (side == 1 ? SK_X0 : -(SK_X0 + 2 * PITCH_X + SK_W)) + col * PITCH_X + SK_W / 2f;
    }
    private static float slotY(int row) { return SK_Y0 + row * PITCH_Y + SK_H / 2f; }

    /** Sets qx, qy, qw, qh to a tray slot's screen rect; false if it is not on screen. hit = also require the tray to be fully out. */
    private boolean trayRect(int idx, boolean hit) {
        if (idx < size) return false;
        if (openT < 1f || (hit && trayShown < 0.99f)) return false;
        int j = idx - size, r = j < 27 ? j / 9 : 3, c = j % 9;
        qx = trayX + c * 18; qy = trayY + r * 18 + (r == 3 ? 4 : 0); qw = 16; qh = 16;
        return true;
    }

    private Slot slotAt(double mx, double my) {
        for (int i = size; i < menu.slots.size(); i++)
            if (trayRect(i, true) && mx >= qx && mx < qx + qw && my >= qy && my < qy + qh) return menu.slots.get(i);
        if (!interactive) return null;
        toBook(mx, my);
        for (int p = 0; p < PER_SPREAD; p++) {
            int idx = cur * PER_SPREAD + p;
            if (idx >= size) continue;
            int side = p / PER_PAGE, q = p % PER_PAGE;
            if (Math.abs(bkx - slotX(side, q % 3)) <= SK_W / 2f && Math.abs(bky - slotY(q / 3)) <= SK_H / 2f) return menu.slots.get(idx);
        }
        return null;
    }

    private float[] tabRect() { return new float[]{width / 2f - 20, tabY, 40, 10}; }

    private float[] navBtn(int dir) {
        float x = dir < 0 ? bx - HALF_W * u - 28 : bx + HALF_W * u + 10;
        return new float[]{x, by - 20, 18, 40};
    }

    private float[] dot(int i) {
        float total = spreads * 18 - 4;
        return new float[]{width / 2f - total / 2f + i * 18, 25, 14, 6};
    }

    private static boolean in(float[] r, double x, double y, float pad) {
        return x >= r[0] - pad && x <= r[0] + r[2] + pad && y >= r[1] - pad && y <= r[1] + r[3] + pad;
    }

    // ---------------------------------------------------------------- low-level drawing (flat UI parts)

    private static int shade(int argb, float f) {
        int a = argb >>> 24;
        int r = Mth.clamp((int) (((argb >> 16) & 255) * f), 0, 255);
        int gg = Mth.clamp((int) (((argb >> 8) & 255) * f), 0, 255);
        int b = Mth.clamp((int) ((argb & 255) * f), 0, 255);
        return (a << 24) | (r << 16) | (gg << 8) | b;
    }

    private void begin() {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
    }

    private void end() {
        Tesselator.getInstance().end();
        RenderSystem.enableCull();
    }

    /** Plain-colored quad with a left/right color (TL, TR, BR, BL order). */
    private void quad(GuiGraphics g, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int cl, int cr) {
        Matrix4f m = g.pose().last().pose();
        if (!batching) begin();
        bb.vertex(m, x0, y0, 0).color(cl).endVertex();
        bb.vertex(m, x1, y1, 0).color(cr).endVertex();
        bb.vertex(m, x2, y2, 0).color(cr).endVertex();
        bb.vertex(m, x3, y3, 0).color(cl).endVertex();
        if (!batching) end();
    }

    private void rect(GuiGraphics g, float x0, float y0, float x1, float y1, int c) {
        quad(g, x0, y0, x1, y0, x1, y1, x0, y1, c, c);
    }

    private void tri(GuiGraphics g, float x0, float y0, float x1, float y1, float x2, float y2, int c) {
        quad(g, x0, y0, x1, y1, x2, y2, x2, y2, c, c);
    }

    /** A flat colored rectangle on the book (book space), z above the page plane. */
    private void bookRect(GuiGraphics g, float x0, float y0, float x1, float y1, float z, int c) {
        PoseStack ps = g.pose();
        ps.pushPose();
        applyBook(ps);
        ps.translate(0f, 0f, z);
        rect(g, x0, y0, x1, y1, c);
        ps.popPose();
    }

    // ---------------------------------------------------------------- the book: real models, real card items

    /** Draws one of the item's own models (boards, leaf, cover) in book space; deg turns it about the spine (0 = flat on the right, 180 = flat on the left). */
    private void model(GuiGraphics g, String name, float lift, float deg) {
        int colon = name.indexOf(':');       // "namespace:name" for an add-on's own model, a bare name is Cardbound's
        ResourceLocation loc = colon < 0 ? new ResourceLocation(Cardbound.MOD_ID, "item/binder3d/" + name)
                : new ResourceLocation(name.substring(0, colon), "item/binder3d/" + name.substring(colon + 1));
        BakedModel m = Minecraft.getInstance().getModelManager().getModel(loc);
        if (name.equals(coverModel)) m = com.cardbound.client.SetSheets.cover(m, binder);   // a set binder's own sheet
        PoseStack ps = g.pose();
        ps.pushPose();
        applyBook(ps);
        ps.translate(0f, 0f, lift);
        if (deg != 0f) ps.mulPose(Axis.YP.rotationDegrees(-deg));
        ps.scale(16f, -16f, 16f);                                   // model units are blocks and y is up, like every GUI item
        RenderSystem.enableDepthTest();
        Minecraft.getInstance().getItemRenderer().render(binder, ItemDisplayContext.NONE, false, ps, g.bufferSource(),
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, m);   // the binder stack: its dye tints the leather
        g.flush();
        ps.popPose();
    }

    /** One card item (the real item model, foil and all) at x/y/z in the CURRENT pose; back = on the underside of a leaf, so turned to face outward. */
    private void card(GuiGraphics g, ItemStack st, float x, float y, float z, boolean back) {
        ItemRenderer ir = Minecraft.getInstance().getItemRenderer();
        BakedModel m = ir.getModel(st, null, null, 0);
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(x, y, z);
        if (back) ps.mulPose(Axis.YP.rotationDegrees(180f));
        // a card's art is 12 of its sprite's 16 pixels tall; any other item (blank binder) fills the sleeve's width
        float k = CardProviders.isCard(st) ? SK_H * 0.94f / 12f * 16f : SK_W * 0.9f;
        ps.scale(k, -k, k);
        boolean flat = !m.usesBlockLight();
        if (flat) Lighting.setupForFlatItems();
        RenderSystem.enableDepthTest();
        ir.render(st, ItemDisplayContext.GUI, false, ps, g.bufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, m);
        g.flush();
        if (flat) Lighting.setupFor3DItems();
        ps.popPose();
    }

    private ItemStack stackAt(int idx) { return idx < size ? menu.slots.get(idx).getItem() : ItemStack.EMPTY; }

    /** The cards of one page, lying on the board. */
    private void pageCards(GuiGraphics g, int spread, int side) {
        PoseStack ps = g.pose();
        ps.pushPose();
        applyBook(ps);
        for (int p = 0; p < PER_PAGE; p++) {
            ItemStack st = stackAt(spread * PER_SPREAD + side * PER_PAGE + p);
            if (st.isEmpty()) continue;
            float cx = slotX(side, p % 3), cy = slotY(p / 3);
            card(g, st, cx, cy, CARD_Z, false);
            if (st.getCount() > 1) {
                String t = "x" + st.getCount();
                float ts = 0.16f;
                ps.pushPose();
                ps.translate(cx + SK_W / 2f - 0.15f - font.width(t) * ts, cy + SK_H / 2f - 0.15f - 8f * ts, CARD_Z + 0.45f);
                ps.scale(ts, ts, 1f);
                g.drawString(font, t, 0, 0, 0xFFFFFFFF, true);
                ps.popPose();
            }
        }
        ps.popPose();
    }

    /**
     * A leaf turning on the spine, with the cards of its two faces riding on it. front = spread whose RIGHT page is on its front face, back = spread whose LEFT
     * page is on its back face (-1 = none). The depth buffer hides whichever face is turned away, so no visibility logic is needed. t = the leaf's thickness.
     */
    private void leaf(GuiGraphics g, String modelName, float t, float deg, int front, int back) {
        model(g, modelName, LIFT, deg);
        PoseStack ps = g.pose();
        ps.pushPose();
        applyBook(ps);
        ps.translate(0f, 0f, LIFT);
        ps.mulPose(Axis.YP.rotationDegrees(-deg));
        for (int p = 0; p < PER_PAGE; p++) {
            if (front >= 0) {
                ItemStack st = stackAt(front * PER_SPREAD + PER_PAGE + p);
                if (!st.isEmpty()) card(g, st, slotX(1, p % 3), slotY(p / 3), t + CARD_Z, false);
            }
            if (back >= 0) {
                ItemStack st = stackAt(back * PER_SPREAD + p);
                if (!st.isEmpty()) card(g, st, -slotX(0, p % 3), slotY(p / 3), -CARD_Z, true);   // on the underside: mirrored x, faces away
            }
        }
        ps.popPose();
    }

    private void drawBinder(GuiGraphics g) {
        if (openT < 1f) {
            float deg = 180f * ease(openT);
            model(g, "board_right", 0f, 0f);
            if (deg >= 90f) model(g, "board_left", 0f, 0f);
            pageCards(g, 0, 1);
            leaf(g, coverModel, 0.5f, deg, -1, 0);                  // the front cover swings open; its inside is the left page of spread 0
        } else if (flipDir == 0) {
            model(g, "board_left", 0f, 0f);
            model(g, "board_right", 0f, 0f);
            pageCards(g, cur, 0);
            pageCards(g, cur, 1);
            if (cur * PER_SPREAD + PER_PAGE >= size)                // odd number of pages: the right page of the last spread does not exist
                bookRect(g, slotX(1, 0) - SK_W / 2f - 0.25f, slotY(0) - SK_H / 2f - 0.25f, slotX(1, 2) + SK_W / 2f + 0.25f, slotY(2) + SK_H / 2f + 0.25f, 0.45f, 0xC4101014);
            if (hoverIdx >= 0 && hoverIdx / PER_SPREAD == cur) {     // after the cards: drawn first, its depth in front of the card hid the card under a grey box
                int p = hoverIdx % PER_SPREAD, side = p / PER_PAGE, q = p % PER_PAGE;
                float cx = slotX(side, q % 3), cy = slotY(q / 3);
                ItemStack carried = menu.getCarried();
                bookRect(g, cx - SK_W / 2f, cy - SK_H / 2f, cx + SK_W / 2f, cy + SK_H / 2f, 0.6f,
                        carried.isEmpty() ? 0x30FFFFFF : menu.accepts(carried) ? 0x6630FF60 : 0x66FF3030);
            }
        } else {
            int low = Math.min(cur, cur + flipDir), high = low + 1;
            float e = ease(flipT), deg = flipDir > 0 ? 180f * e : 180f * (1f - e);
            float sn = (float) Math.sin(Math.toRadians(deg)), k = deg / 180f;
            model(g, "board_left", 0f, 0f);
            model(g, "board_right", 0f, 0f);
            pageCards(g, low, 0);
            pageCards(g, high, 1);
            bookRect(g, 0, -BOARD_H / 2, HALF_W, BOARD_H / 2, 0.55f, (int) (70 * sn * (1f - k)) << 24);    // shadow of the turning leaf
            bookRect(g, -HALF_W, -BOARD_H / 2, 0, BOARD_H / 2, 0.55f, (int) (70 * sn * k) << 24);
            leaf(g, "leaf", 0.1f, deg, low, high);
        }
    }

    // ---------------------------------------------------------------- rendering

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        update();
        layout(mx, my);
        g.fill(0, 0, width, height, 0x30000000);       // only a faint veil: the world stays visible around the book

        Slot hs = slotAt(mx, my);
        this.hoveredSlot = hs;
        hoverIdx = hs != null && hs.index < size ? hs.index : -1;

        drawBinder(g);

        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(0f, 0f, UI_Z);                    // the book's pages reach well in front of z = 0 when they turn
        drawTray(g, mx, my);
        drawHeader(g, mx, my);

        ItemStack carried = menu.getCarried();
        if (hs != null && carried.isEmpty() && hs.hasItem()) {
            boolean card = CardProviders.isCard(hs.getItem());
            if (card) drawPreview(g, hs.getItem(), mx, my);
            if (card) g.renderComponentTooltip(font, CardInfo.tooltip(hs.getItem()), mx, my);
            else renderTooltip(g, mx, my);
        }
        if (!carried.isEmpty()) {
            ps.pushPose();
            ps.translate(0, 0, 650);
            g.renderItem(carried, mx - 8, my - 8);
            g.renderItemDecorations(font, carried, mx - 8, my - 8, null);
            ps.popPose();
        }
        ps.popPose();
    }

    /** A vanilla-style raised grey panel (the look of the player inventory): black outline, white top/left edge, dark bottom/right edge. */
    private static void panel(GuiGraphics g, int x0, int y0, int x1, int y1) {
        g.fill(x0, y0, x1, y1, 0xFF000000);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, 0xFFC6C6C6);
        g.fill(x0 + 1, y0 + 1, x1 - 2, y0 + 2, 0xFFFFFFFF);
        g.fill(x0 + 1, y0 + 1, x0 + 2, y1 - 2, 0xFFFFFFFF);
        g.fill(x0 + 2, y1 - 2, x1 - 1, y1 - 1, 0xFF555555);
        g.fill(x1 - 2, y0 + 2, x1 - 1, y1 - 1, 0xFF555555);
    }

    /** A vanilla inventory slot: dark top/left, white bottom/right, grey well. x/y = the item's top-left (the well is 18 wide around it). */
    private static void slotWell(GuiGraphics g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF373737);
        g.fill(x, y, x + 17, y + 17, 0xFFFFFFFF);
        g.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
    }

    private void drawTray(GuiGraphics g, int mx, int my) {
        if (openT < 1f) return;
        float[] tb = tabRect();
        int tx = (int) tb[0], ty = (int) tb[1], tw = (int) tb[2], th = (int) tb[3];
        boolean hov = in(tb, mx, my, 0);
        g.fill(tx, ty, tx + tw, ty + th, 0xFF000000);                                   // a vanilla button
        g.fill(tx + 1, ty + 1, tx + tw - 1, ty + th - 1, hov ? 0xFF7A7DAA : 0xFF6F6F6F);
        g.fill(tx + 1, ty + 1, tx + tw - 1, ty + 2, hov ? 0xFFB3B6E6 : 0xFFA0A0A0);
        g.fill(tx + 1, ty + th - 2, tx + tw - 1, ty + th - 1, hov ? 0xFF4A4C73 : 0xFF3A3A3A);
        String label = trayShown > 0.5f ? "Close" : "Open";                              // the button's job right now, in a small font
        float ts = 0.75f;
        g.pose().pushPose();
        g.pose().translate(width / 2f, ty + (th - 8 * ts) / 2f + 0.5f, 0);
        g.pose().scale(ts, ts, 1f);
        g.drawCenteredString(font, label, 0, 0, hov ? 0xFFFFFFA0 : 0xFFFFFFFF);
        g.pose().popPose();
        if (trayShown < 0.01f) return;
        panel(g, trayX - 8, trayY - 8, trayX + 170, trayY + 80);
        for (Slot sl : menu.slots) {
            if (sl.index < size || !trayRect(sl.index, false)) continue;
            int x = (int) qx, y = (int) qy;
            slotWell(g, x, y);
            if (sl == hoveredSlot) g.fill(x, y, x + 16, y + 16, 0x80FFFFFF);
            ItemStack st = sl.getItem();
            if (!st.isEmpty()) { g.renderItem(st, x, y); g.renderItemDecorations(font, st, x, y); }
        }
    }

    private void drawHeader(GuiGraphics g, int mx, int my) {
        if (openT < 1f) return;
        int cards = 0;
        for (int i = 0; i < size; i++) cards += menu.slots.get(i).getItem().getCount();
        g.drawCenteredString(font, title, width / 2, 4, 0xFFFFFFFF);
        int a = cur * 2 + 1;
        g.drawCenteredString(font, Component.literal((a * PER_PAGE >= size ? "Page " + a : "Pages " + a + "-" + (a + 1)) + "  |  " + cards + (menu.rules().anyItem() ? " items" : " cards")), width / 2, 14, 0xFFA0A0B0);
        for (int i = 0; i < spreads; i++) {
            float[] d = dot(i);
            boolean on = i == target;
            rect(g, d[0], d[1], d[0] + d[2], d[1] + d[3], on ? 0xFFFFFFFF : in(d, mx, my, 2) ? 0xFFB0B0C0 : 0xFF50505C);
        }
        for (int dir = -1; dir <= 1; dir += 2) {
            if (dir < 0 ? target <= 0 : target >= spreads - 1) continue;
            float[] b = navBtn(dir);
            boolean hov = in(b, mx, my, 0);
            rect(g, b[0], b[1], b[0] + b[2], b[1] + b[3], hov ? 0xB0FFFFFF : 0x70000000);
            float cx = b[0] + b[2] / 2, cy = b[1] + b[3] / 2;
            int c = hov ? 0xFF101018 : 0xFFE8E8F0;
            if (dir < 0) tri(g, cx + 4, cy - 8, cx - 5, cy, cx + 4, cy + 8, c);
            else tri(g, cx - 4, cy - 8, cx + 5, cy, cx - 4, cy + 8, c);
        }
    }

    /** Big floating card that tilts toward the mouse and carries a moving holo shine. */
    private void drawPreview(GuiGraphics g, ItemStack st, int mx, int my) {
        float space = width / 2f - HALF_W * u * 1.06f;                      // free width beside the book
        float ph = Math.min(height * 0.6f, 170f), pw = ph * 0.68f;
        if (space < pw + 16f && space >= 56f) { pw = space - 16f; ph = pw / 0.68f; }   // shrink to fit the gutter instead of covering the book
        boolean gutter = space >= pw + 16f;
        float cx = mx < width / 2f ? (gutter ? width - space / 2f : width - pw / 2 - 20) : (gutter ? space / 2f : pw / 2 + 20), cy = (36 + trayY) / 2f;
        int rc = CardGfx.rarityColor(st);
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(0, 0, 300);
        if (st.getRarity() != Rarity.COMMON) {
            ps.pushPose();
            ps.translate(0, 0, -100);       // well behind the card: the glow writes depth, and the tilted card dipped through it (half of it vanished)
            CardGfx.glow(g, (int) cx, (int) cy, (int) (pw / 2), (int) (ph / 2), rc, time, 36);
            if (st.getRarity() == Rarity.EPIC || st.getRarity() == Rarity.RARE) CardGfx.sparkles(g, (int) cx, (int) cy, (int) (ph / 2), time, rc);
            ps.popPose();
        }
        ps.translate(cx, cy, 0);
        float ry = Mth.clamp((mx - width / 2f) / (width / 2f), -1f, 1f) * -16f + (float) Math.sin(time * 0.08f) * 3f;
        float rx = Mth.clamp((my - height / 2f) / (height / 2f), -1f, 1f) * 12f + (float) Math.cos(time * 0.06f) * 2f;
        ps.mulPose(Axis.XP.rotationDegrees(rx));
        ps.mulPose(Axis.YP.rotationDegrees(ry));
        int hw = (int) (pw / 2), hh = (int) (ph / 2);
        ps.pushPose();
        float k = ph * 0.94f / 12f;
        ps.translate(0, 0, -150);                                          // renderItem lifts the item 150 units toward the viewer; inside this TILTED frame that slid the card sideways off its plate
        ps.scale(k, k, 1f);
        g.renderItem(st, -8, -8);
        ps.popPose();
        ps.translate(0, 0, 3);                                             // holo shine band, just in front of the card (it was 210 units out, so it drifted off the card too)
        float band = Mth.clamp((-ry / 16f * 0.5f + (float) Math.sin(time * 0.05f) * 0.5f) * pw * 0.6f, -hw + 20, hw - 20);
        int tint = CardGfx.withAlpha(rc == 0xFFFFFF ? 0xDDEEFF : rc, 0x48), clear = tint & 0xFFFFFF;
        quad(g, band - 18 + 12, -hh, band + 12, -hh, band, hh, band - 18, hh, clear, tint);
        quad(g, band + 12, -hh, band + 18 + 12, -hh, band + 18, hh, band, hh, tint, clear);
        ps.popPose();
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (btn == 0 && openT >= 1f && in(tabRect(), mx, my, 0)) { trayPref = !trayPref; CardGfx.playClick(1.0f); return true; }
        if (btn == 0 && openT >= 1f) {
            for (int dir = -1; dir <= 1; dir += 2) {
                if (dir < 0 ? target <= 0 : target >= spreads - 1) continue;
                if (in(navBtn(dir), mx, my, 0)) { jump(target + dir); CardGfx.playClick(1.2f); return true; }
            }
            for (int i = 0; i < spreads; i++) if (in(dot(i), mx, my, 3)) { jump(i); return true; }
        }
        Slot sl = slotAt(mx, my);
        if (sl != null) {
            slotClicked(sl, sl.index, btn, hasShiftDown() ? ClickType.QUICK_MOVE : ClickType.PICKUP);
            return true;
        }
        boolean onBinder = mx >= bx - (HALF_W + 0.5f) * u && mx <= bx + (HALF_W + 0.5f) * u && my >= by - (BOARD_H / 2 + 0.5f) * u && my <= by + (BOARD_H / 2 + 0.5f) * u;
        boolean onTray = mx >= trayX - 8 && mx <= trayX + 170 && my >= trayY - 8 && my <= trayY + 80;
        if (!menu.getCarried().isEmpty() && !onBinder && !onTray) slotClicked(null, -999, btn, ClickType.PICKUP);
        return true;
    }

    /** True if this point is in the binder's own column (book and tray). Anything beside it belongs to other mods' panels. Used by {@link BinderInputGuard}. */
    boolean ownsPoint(double mx, double my) {
        return mx >= leftPos && mx < leftPos + imageWidth && my >= 0 && my < height;
    }

    @Override public boolean mouseReleased(double mx, double my, int btn) { return true; }
    @Override public boolean mouseDragged(double mx, double my, int btn, double dx, double dy) { return true; }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (delta != 0) jump(target + (delta < 0 ? 1 : -1));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_TAB) { trayPref = !trayPref; return true; }
        if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_PAGE_DOWN) { jump(target + 1); return true; }
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_PAGE_UP) { jump(target - 1); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override protected void renderBg(GuiGraphics g, float partial, int mx, int my) {}
    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {}
}
