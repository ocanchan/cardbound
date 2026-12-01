package com.cardbound.slab.client;

import com.cardbound.Cardbound;
import com.cardbound.slab.SlabGrade;
import com.cardbound.slab.Slabs;
import com.cardbound.slab.station.GradingStationBlock;
import com.cardbound.slab.station.GradingStationBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.model.data.ModelData;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The Grading Station is a wooden table two blocks wide. Everything here is drawn in the machine's own space: origin at the middle of the MAIN
 * block's floor, +Z towards the front, +Y up, and +X towards the viewer's right, where the output block (with the slab's pad) stands, {@link #PAD_X}
 * away. On the main block is a raised slab with a recessed <b>centering well</b> (floor at {@link #WELL_FLOOR}).
 * <ol>
 *   <li><b>Place</b>: the card is lowered into the well from above, face up, turning a little as it settles, and lies flat. It is scaled to
 *       fit the well, whatever size its model is.</li>
 *   <li><b>Scan</b>: a green hologram sweeps back and forth along the card: a fan of light from the lens in the gantry head down to a scan line that travels from end to
 *       end of the card, with a tint on the part already passed and four corner brackets. The beam flashes at each of
 *       the four stage boundaries (corners, edges, surface, centering).</li>
 *   <li><b>Seal</b>: in the last stretch a frame closes in around the card.</li>
 *   <li><b>Reveal</b>: the finished slab rises out of the well, is carried to the output pad on the right and laid on top of the stack, where it
 *       stays still until taken; a last sweep and a ring in the tier colour, then the pad's frame pulses in the top slab's colour.</li>
 * </ol>
 * The front of the table shows the progress in four notched segments.
 *
 * <h3>Why it is drawn in this order</h3>
 * The machine's block model is drawn in the terrain pass, <i>after</i> every block entity. So:
 * <ul>
 *   <li>The card and the tier items are drawn first and flushed at once, so they are in the depth buffer before anything else and nothing
 *       drawn afterwards can hide them.</li>
 *   <li>Light in the air (the hologram) is drawn without writing depth, so it can never hide the card or itself.</li>
 *   <li>Anything painted ON the machine's own faces (progress bar, rim frame) is drawn with <b>fully opaque</b> colours and a depth write,
 *       slightly in front of the face. A translucent quad there would hide the face behind it and show the world through it: so the fades are
 *       done by mixing colours, never by alpha, and the pieces never overlap.</li>
 * </ul>
 *
 * <h3>Sizes</h3>
 * The card is scaled to fit the well ({@link #fit}), and the size of the brackets, scan beam and line are <b>measured from the card's actual
 * model</b> (see {@link #dimsOf}), so they always fit the card, whatever size an addon's card model is.
 * {@link #CARD_YAW} turns the card about the vertical axis: items rendered with the FIXED context face -Z, so 180 makes the front face the player.
 */
public class GradingStationRenderer implements BlockEntityRenderer<GradingStationBlockEntity> {
    private static final ResourceLocation PX = new ResourceLocation(Cardbound.MOD_ID, "textures/item/slab_px.png");
    private static final int FULL_BRIGHT = 0xF000F0;

    // ----- the machine, in blocks (machine space) -----
    private static final float PX16 = 1 / 16f;
    /** Floor of the centering well (the slab's top face) and the top of the rim around it. */
    private static final float WELL_FLOOR = 14 * PX16, RIM_TOP = 15 * PX16;
    /** Half size of the well: 8 px across (x) and 10 px front to back (z). */
    private static final float WELL_HX = 4 * PX16, WELL_HZ = 5 * PX16;
    /** Middle of the output pad: one block to the viewer's right. The pad's top is at the same height as the well floor; its half size is 6 x 7 px. */
    private static final float PAD_X = 1.0f, PAD_TOP = 14 * PX16, PAD_HX = 6 * PX16, PAD_HZ = 7 * PX16;
    /** Front of the machine (the block's north edge, seen from the centre). */
    private static final float FRONT = 0.5f;
    /** How far in front of a face the paint on it sits (opaque quads with a depth write, so they cover the face). */
    private static final float DECAL = 0.004f;
    /** Colour of the metal the rim frame is mixed into (the progress strip behind the segments is dark too). */
    private static final int METAL = 0x46464C;

    /** The card fills this much of the well, so a little floor shows all round it. */
    private static final float FIT = 0.82f;
    /** Turns the card about the vertical axis. 180 = its front faces the player; use 0 if a card model appears reversed. */
    private static final float CARD_YAW = 180f;
    /** How high above its resting place the card starts when it is placed. */
    private static final float DROP = 0.30f;
    /** The finished slab, as a multiple of its item-frame size, and the height each stacked slab adds (about 1 px, matching the block's outline). */
    private static final float SLAB_SCALE = 0.5f, SLAB_STEP = 1 / 16f;

    /** How far past the card's width the scan beam reaches. */
    private static final float CURTAIN_PAD = 0.04f;
    /** Ticks for one trip of the scan line from one end of the card to the other. Slow on purpose. */
    private static final float SWEEP_TICKS = 50f;
    private static final float FACE = 0.004f, LINE = 0.016f;

    private static final int HOLO = 0x3DFF8C, HOT = 0xD8FFE8;
    /** Height of the overhead scanner's lens (block model: the lens plate on the underside of the gantry head, over the middle of the well). */
    private static final float LENS_Y = 23.25f * PX16 - 0.004f;

    public GradingStationRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(GradingStationBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) return;
        boolean out = be.hasOutput();
        if (!out && !be.isWorking()) return;
        if (!be.getBlockState().hasProperty(GradingStationBlock.FACING)) return;
        float t = level.getGameTime() + pt;
        Minecraft mc = Minecraft.getInstance();

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-be.getBlockState().getValue(GradingStationBlock.FACING).toYRot()));   // +Z is now the front
        if (out) renderReveal(be, mc, level, pose, buf, t);                  // the stack stays on the pad while the next card is graded
        if (be.isWorking()) renderGrading(be, mc, level, pose, buf, t, pt);
        pose.popPose();
    }

    /** Height of the middle of the i-th slab lying on the pad (0 = the bottom one). */
    private static float slabY(int i) { return PAD_TOP + 0.045f * SLAB_SCALE + 0.002f + i * SLAB_STEP; }

    /** The scale that makes a card of the given (unscaled) size fit the well. */
    private static float fit(Dims d) {
        return Math.max(0.3f, Math.min(3f, Math.min(WELL_HX * FIT / d.hw(), WELL_HZ * FIT / d.hh())));
    }

    // =====================================================================================================================
    // grading
    // =====================================================================================================================

    private void renderGrading(GradingStationBlockEntity be, Minecraft mc, Level level, PoseStack pose, MultiBufferSource buf, float t, float pt) {
        float f = be.fraction(pt);
        int g = be.grade();
        int total = Math.max(1, be.total());
        float u = f * total;                                    // ticks since the grading began
        float ins = be.insertTicks();
        float ki = clamp(u / ins);                              // 0..1 through the placing
        float s = fit(dimsOf(mc, be.card(), level));
        Dims d = dimsOf(mc, be.card(), level).scaled(s);

        // --- the card is lowered into the well and lies there
        float rest = WELL_FLOOR + d.hd() + 0.003f;
        float k = ease(ki);
        float y = lerp(rest + DROP, rest, k);
        float yaw = CARD_YAW + (1f - k) * (1f - k) * 40f;

        // 1. the items first, then flush them: they must be in the depth buffer before anything else is drawn
        item(mc, be.card(), pose, buf, d.cx(), y, d.cy(), 1f, s, yaw, level);

        float on = smooth((u - ins * 0.95f) / 10f);              // the hologram fades in once the card has settled
        flush(buf);

        // 2. light in the air: no depth writes
        if (on > 0f) hologram(glow(buf), pose, f, u, total, y, d, on, g);

        // 3. paint on the machine's faces: opaque, depth-writing, never overlapping
        VertexConsumer dc = decal(buf);
        float pulse = 0.5f + 0.5f * (float) Math.sin(t * 0.15);
        rimFrame(dc, pose, opaque(mix(METAL, HOLO, (0.15f + 0.45f * pulse) * on)));   // the centering frame wakes up
        frontPanel(dc, pose, f, g);
    }

    /** The green hologram: the scan beam and line on the card, the lock-on brackets and the closing seal frame. */
    private static void hologram(VertexConsumer vc, PoseStack pose, float f, float u, int total, float cardY, Dims d, float on, int g) {
        int stages = GradingStationBlockEntity.STAGES;
        int stage = Math.min(stages - 1, (int) (f * stages));
        float sinceStage = (f * stages - stage) * total / stages;                 // ticks since this stage began
        float flash = stage == 0 ? 0f : clamp(1f - sinceStage / 12f);              // brief white-green flash at each stage boundary

        float top = cardY + d.hd() + FACE;                                         // the card's upper surface
        float hw = d.hw(), hh = d.hh();                                            // half width (across) and half length (front to back)
        float zlo = -hh - 0.03f, zhi = hh + 0.03f;
        float phase = (u / (SWEEP_TICKS * 2f)) % 1f;                               // 0..1 over one trip forward and one trip back
        boolean fwd = phase < 0.5f;
        float tri = fwd ? phase * 2f : 2f - phase * 2f;
        float sz = lerp(zlo, zhi, smooth(tri));
        int col = mix(HOLO, HOT, flash);

        // the overhead scanner: a fan of light from the lens in the gantry head down to the scan line, so the hologram comes from above
        scanBeam(vc, pose, sz, top, hw + CURTAIN_PAD, on, flash, col);

        // on the card: the part the scan line has passed on this trip, a trailing glow, the scan line, the brackets, the seal frame
        float seal = smooth((f - 0.82f) / 0.18f);
        float inL = Math.max(-hh, Math.min(hh, sz));
        if (sz >= -hh && sz <= hh) {
            if (fwd) flatRect(vc, pose, -hw, -hh, hw, inL, top, argb(HOLO, 0.08f * on));
            else flatRect(vc, pose, -hw, inL, hw, hh, top, argb(HOLO, 0.08f * on));
            float lo = fwd ? Math.max(-hh, sz - 0.04f) : sz, hi = fwd ? sz : Math.min(hh, sz + 0.04f);
            flatRect(vc, pose, -hw - 0.03f, lo, hw + 0.03f, hi, top, argb(HOLO, 0.14f * on));
            flatRect(vc, pose, -hw - 0.03f, sz - 0.005f, hw + 0.03f, sz + 0.005f, top, argb(HOT, 0.9f * on));
        }
        pose.pushPose();
        pose.translate(0, top, 0);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        for (int i = 0; i < 4; i++) {
            float k = clamp((on - i * 0.15f) / 0.4f);
            if (k > 0f) bracket(vc, pose, (i & 1) == 0 ? -1 : 1, i < 2 ? 1 : -1, hw + 0.012f, hh + 0.012f, 0.06f * k, LINE, 0f, argb(col, 0.95f * on));
        }
        if (seal > 0f) {
            float m = 0.14f * (1f - seal) + 0.03f;
            frame(vc, pose, hw + m, hh + m, LINE * (1.2f + 1.2f * (1f - seal)), 0f, argb(mix(HOT, g > 0 ? SlabGrade.lit(g) : HOLO, seal), 0.95f));
        }
        pose.popPose();
    }

    /** The fan of light from the overhead lens (above the middle of the well) down to a line across the card at depth {@code z}, drawn in four bands that brighten towards the card. */
    private static void scanBeam(VertexConsumer vc, PoseStack pose, float z, float cardTop, float w, float on, float flash, int col) {
        for (int i = 0; i < 4; i++) {
            float a = i / 4f, b = (i + 1) / 4f;
            float ya = lerp(LENS_Y, cardTop, a), yb = lerp(LENS_Y, cardTop, b);
            float za = z * a, zb = z * b, wa = w * a, wb = w * b;
            quad(vc, pose, -wa, ya, za, wa, ya, za, wb, yb, zb, -wb, yb, zb, argb(HOLO, (0.03f + 0.045f * b + 0.10f * flash) * on));
        }
        // the two bright rails of the fan and a glow on the lens itself
        for (int s = -1; s <= 1; s += 2) {
            quad(vc, pose, 0f, LENS_Y, 0f, 0f, LENS_Y, 0f, s * w, cardTop, z, s * w - s * 0.006f, cardTop, z, argb(col, 0.55f * on));
        }
        flatRect(vc, pose, -0.07f, -0.07f, 0.07f, 0.07f, LENS_Y, argb(HOT, 0.6f * on));
    }

    // =====================================================================================================================
    // the reveal
    // =====================================================================================================================

    private void renderReveal(GradingStationBlockEntity be, Minecraft mc, Level level, PoseStack pose, MultiBufferSource buf, float t) {
        int tint = SlabGrade.lit(Math.max(1, Slabs.grade(be.output())));
        long done = be.doneAt();
        float age = done <= 0 ? 999f : Math.max(0f, t - done);           // ticks since the reveal; a world loaded mid-wait is just idle

        // slabs already on the pad lie still, stacked; a new one rises out of the well, is carried over the rim and is laid on top
        List<ItemStack> stack = be.outputs();
        int top = stack.size() - 1;
        for (int i = 0; i < top; i++) item(mc, stack.get(i), pose, buf, PAD_X, slabY(i), 0f, 1f, SLAB_SCALE, CARD_YAW, level);
        float p = clamp(age / 16f);
        float e = ease(p);
        float x = lerp(0f, PAD_X, e);
        float y = lerp(WELL_FLOOR, slabY(top), e) + (float) Math.sin(Math.PI * p) * (0.12f + slabY(top) - slabY(0));
        item(mc, be.output(), pose, buf, x, y, 0f, 1f, SLAB_SCALE, CARD_YAW, level);
        flush(buf);

        // light in the air over the pad: a ring that spreads out over the table
        VertexConsumer fx = glow(buf);
        pose.pushPose();
        pose.translate(PAD_X, 0, 0);
        if (age < 26f) {
            float q = age / 26f;
            float half = 0.2f + 0.5f * ease(q);
            flatFrame(fx, pose, RIM_TOP + 0.03f, half, half, 0.04f * (1f - q) + 0.012f, argb(tint, (1f - q) * 0.7f));
        }
        pose.popPose();

        // paint on the pad: a frame in the tier colour, then breathing until the slab is taken
        VertexConsumer dc = decal(buf);
        pose.pushPose();
        pose.translate(PAD_X, 0, 0);
        if (age < 26f) {
            float q = age / 26f;
            padFrame(dc, pose, opaque(mix(METAL, mix(tint, HOT, 1f - q), 0.9f - 0.4f * q)));
        } else {
            float pulse = 0.5f + 0.5f * (float) Math.sin(t * 0.08);
            padFrame(dc, pose, opaque(mix(METAL, tint, 0.3f + 0.5f * pulse)));
        }
        pose.popPose();
    }

    // =====================================================================================================================
    // the painted parts of the table
    // =====================================================================================================================

    /** The centering frame: a 1 px line along the middle of the rim around the well (the rim is 2 px wide, 8 x 10 px inside). */
    private static void rimFrame(VertexConsumer vc, PoseStack pose, int argb) {
        flatFrame(vc, pose, RIM_TOP + DECAL, 5.5f * PX16, 6.5f * PX16, PX16, argb);
    }

    /** A 1 px frame along the edge of the output pad (the pad is 12 x 14 px), drawn relative to the middle of the pad. */
    private static void padFrame(VertexConsumer vc, PoseStack pose, int argb) {
        flatFrame(vc, pose, PAD_TOP + DECAL, 5.5f * PX16, 6.5f * PX16, PX16, argb);
    }

    /**
     * Progress readout on the raised console plate at the front of the machine (2 px high, 12 px wide, 10.5 to 12.5 px up): four notched
     * segments filling in the tier colour. All opaque and non-overlapping, so it cannot flicker or show the world through it.
     */
    private static void frontPanel(VertexConsumer vc, PoseStack pose, float f, int g) {
        float z = FRONT + DECAL;
        float x0 = 2 * PX16 - 0.5f, yBot = 10.5f * PX16, yTop = 12.5f * PX16, seg = 3 * PX16;
        float gap = PX16 * 0.25f, edge = PX16 * 0.5f;
        int stages = GradingStationBlockEntity.STAGES;
        int lit = opaque(g > 0 ? SlabGrade.lit(g) : HOLO), dark = opaque(g > 0 ? SlabGrade.dark(g) : mix(METAL, HOLO, 0.15f)), hot = opaque(HOT);

        for (int i = 0; i < stages; i++) {
            float s0 = x0 + i * seg + (i > 0 ? gap : 0f);
            float s1 = x0 + (i + 1) * seg - (i < stages - 1 ? gap : 0f);
            float k = clamp(f * stages - i);                      // how full this segment is
            float fx = lerp(s0, s1, k);
            if (k >= 1f) {
                rect(vc, pose, s0, yBot, s1, yTop, z, lit);
            } else if (k > 0f) {
                float e = Math.min(edge, fx - s0);                // a bright leading edge
                rect(vc, pose, s0, yBot, fx - e, yTop, z, lit);
                rect(vc, pose, fx - e, yBot, fx, yTop, z, hot);
                rect(vc, pose, fx, yBot, s1, yTop, z, dark);
            } else {
                rect(vc, pose, s0, yBot, s1, yTop, z, dark);
            }
        }
    }

    // =====================================================================================================================
    // the card's real size
    // =====================================================================================================================

    /** The card's measured size in item-frame units: centre offset (cx, cy) and half width, half height, half thickness. */
    private record Dims(float cx, float cy, float hw, float hh, float hd) {
        Dims scaled(float s) { return new Dims(cx * s, cy * s, hw * s, hh * s, hd * s); }
    }

    /** A plain card item: an 8 x 12 px card with a 1 px thickness on a 16 px sprite, shown at the FIXED scale of 0.5 blocks per sprite. */
    private static final Dims FALLBACK = new Dims(0f, 0f, 0.125f, 0.1875f, 0.0156f);
    private static final Map<BakedModel, Dims> DIMS = new WeakHashMap<>();

    /**
     * Measures the item: takes the baked model that really renders the stack, applies its FIXED display transform (the same one the renderer
     * applies) and finds the box around all of its quads. So the hologram fits whatever the card model's size, position or thickness is.
     * Falls back to a standard card if the item has no quads (a custom item renderer) or anything goes wrong.
     */
    private static Dims dimsOf(Minecraft mc, ItemStack stack, Level level) {
        if (stack.isEmpty()) return FALLBACK;
        try {
            BakedModel model = mc.getItemRenderer().getModel(stack, level, null, 0);
            Dims d = DIMS.get(model);
            if (d == null) {
                d = measure(model);
                DIMS.put(model, d);
            }
            return d;
        } catch (RuntimeException e) {
            return FALLBACK;
        }
    }

    private static Dims measure(BakedModel model) {
        PoseStack tmp = new PoseStack();
        BakedModel m = model.applyTransform(ItemDisplayContext.FIXED, tmp, false);
        tmp.translate(-0.5, -0.5, -0.5);                          // the item renderer centres the model the same way
        Matrix4f mat = tmp.last().pose();
        RandomSource rand = RandomSource.create(42L);
        Vector3f v = new Vector3f();
        float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, z0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE, z1 = -Float.MAX_VALUE;
        boolean any = false;
        for (int i = -1; i < 6; i++) {
            Direction dir = i < 0 ? null : Direction.from3DDataValue(i);
            for (BakedQuad q : m.getQuads(null, dir, rand, ModelData.EMPTY, null)) {
                int[] data = q.getVertices();
                for (int k = 0; k < 4; k++) {
                    v.set(Float.intBitsToFloat(data[k * 8]), Float.intBitsToFloat(data[k * 8 + 1]), Float.intBitsToFloat(data[k * 8 + 2])).mulPosition(mat);
                    x0 = Math.min(x0, v.x); y0 = Math.min(y0, v.y); z0 = Math.min(z0, v.z);
                    x1 = Math.max(x1, v.x); y1 = Math.max(y1, v.y); z1 = Math.max(z1, v.z);
                    any = true;
                }
            }
        }
        if (!any) return FALLBACK;
        float hw = (x1 - x0) / 2f, hh = (y1 - y0) / 2f, hd = Math.max(0.004f, (z1 - z0) / 2f);
        if (hw < 0.02f || hh < 0.02f || hw > 1.5f || hh > 1.5f) return FALLBACK;
        return new Dims((x0 + x1) / 2f, (y0 + y1) / 2f, hw, hh, hd);
    }

    // =====================================================================================================================
    // drawing helpers
    // =====================================================================================================================

    /** Light in the air: translucent, NO depth write, so it never hides the card or the glass; quads are drawn in the order given. */
    private static VertexConsumer glow(MultiBufferSource buf) { return buf.getBuffer(RenderType.beaconBeam(PX, true)); }

    /** Paint on the machine's faces: opaque, depth-writing and unlit, so it covers the face behind it exactly and never changes brightness. */
    private static VertexConsumer decal(MultiBufferSource buf) { return buf.getBuffer(RenderType.beaconBeam(PX, false)); }

    /** Draws everything queued so far right now, so those items are in the depth buffer before the hologram and the machine's glass are drawn. */
    private static void flush(MultiBufferSource buf) {
        if (buf instanceof MultiBufferSource.BufferSource bs) bs.endBatch();
    }

    /**
     * An item on the table, fully lit (it is lit by the hologram). {@code flat} 1 lays it on its back, face up, with its top edge pointing away
     * from the player, 0 stands it up. {@code (x, z)} is where the item's origin goes: pass the measured centre offset to centre the item.
     */
    private static void item(Minecraft mc, ItemStack stack, PoseStack pose, MultiBufferSource buf, float x, float y, float z, float flat, float scale, float yawDeg, Level level) {
        if (stack.isEmpty()) return;
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotationDegrees(yawDeg));
        if (flat > 0f) pose.mulPose(Axis.XP.rotationDegrees(90f * flat));
        pose.scale(scale, scale, scale);
        mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buf, level, 0);
        pose.popPose();
    }

    /** A rectangular outline lying flat at height {@code y}, centred on the table. {@code hx} is its half size across, {@code hz} front to back. */
    private static void flatFrame(VertexConsumer vc, PoseStack pose, float y, float hx, float hz, float thick, int argb) {
        pose.pushPose();
        pose.translate(0, y, 0);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        frame(vc, pose, hx, hz, thick, 0f, argb);
        pose.popPose();
    }

    /** A flat rectangle at height {@code y} covering x0..x1 and z0..z1 in machine space (+z is the front). */
    private static void flatRect(VertexConsumer vc, PoseStack pose, float x0, float z0, float x1, float z1, float y, int argb) {
        pose.pushPose();
        pose.translate(0, y, 0);
        pose.mulPose(Axis.XP.rotationDegrees(-90));              // local y is now -z
        rect(vc, pose, x0, -z1, x1, -z0, 0f, argb);
        pose.popPose();
    }

    /** Hollow rectangle centred on the origin: half sizes hx, hy. The four strips do not overlap. */
    private static void frame(VertexConsumer vc, PoseStack pose, float hx, float hy, float t, float z, int argb) {
        rect(vc, pose, -hx, hy - t, hx, hy, z, argb);
        rect(vc, pose, -hx, -hy, hx, -hy + t, z, argb);
        rect(vc, pose, -hx, -hy + t, -hx + t, hy - t, z, argb);
        rect(vc, pose, hx - t, -hy + t, hx, hy - t, z, argb);
    }

    /** An L-shaped corner marker. sx, sy are -1 or 1: which corner of the card. */
    private static void bracket(VertexConsumer vc, PoseStack pose, int sx, int sy, float hx, float hy, float len, float t, float z, int argb) {
        float cx = sx * hx, cy = sy * hy;
        rect(vc, pose, Math.min(cx, cx - sx * len), Math.min(cy, cy - sy * t), Math.max(cx, cx - sx * len), Math.max(cy, cy - sy * t), z, argb);
        rect(vc, pose, Math.min(cx, cx - sx * t), Math.min(cy, cy - sy * len), Math.max(cx, cx - sx * t), Math.max(cy, cy - sy * len), z, argb);
    }

    /** A flat tinted rectangle in the XY plane of the current pose; the colour carries its own alpha. */
    private static void rect(VertexConsumer vc, PoseStack pose, float x0, float y0, float x1, float y1, float z, int argb) {
        if (x1 <= x0 || y1 <= y0) return;
        quad(vc, pose, x0, y0, z, x1, y0, z, x1, y1, z, x0, y1, z, argb);
    }

    /**
     * Any four points. Written twice (once per winding) because these render types cull back faces, so it is visible from both sides.
     * The vertex format is the block one (position, colour, uv, light, normal) and nothing is lit: the colour is what you see.
     */
    private static void quad(VertexConsumer vc, PoseStack pose,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3, int argb) {
        int a = argb >>> 24;
        if (a == 0) return;
        int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        PoseStack.Pose p = pose.last();
        Matrix4f m = p.pose();
        Matrix3f n = p.normal();
        vert(vc, m, n, x0, y0, z0, r, g, b, a, 0, 1);
        vert(vc, m, n, x1, y1, z1, r, g, b, a, 1, 1);
        vert(vc, m, n, x2, y2, z2, r, g, b, a, 1, 0);
        vert(vc, m, n, x3, y3, z3, r, g, b, a, 0, 0);
        vert(vc, m, n, x3, y3, z3, r, g, b, a, 0, 0);
        vert(vc, m, n, x2, y2, z2, r, g, b, a, 1, 0);
        vert(vc, m, n, x1, y1, z1, r, g, b, a, 1, 1);
        vert(vc, m, n, x0, y0, z0, r, g, b, a, 0, 1);
    }

    private static void vert(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z, int r, int g, int b, int a, float u, float v) {
        vc.vertex(m, x, y, z).color(r, g, b, a).uv(u, v).uv2(FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
    }

    // ---------- small maths ----------

    private static int argb(int rgb, float alpha) { return ((int) (clamp(alpha) * 255f) << 24) | (rgb & 0xFFFFFF); }

    private static int opaque(int rgb) { return 0xFF000000 | (rgb & 0xFFFFFF); }

    private static int mix(int a, int b, float k) {
        k = clamp(k);
        int r = (int) ((a >> 16 & 255) * (1 - k) + (b >> 16 & 255) * k);
        int g = (int) ((a >> 8 & 255) * (1 - k) + (b >> 8 & 255) * k);
        int bl = (int) ((a & 255) * (1 - k) + (b & 255) * k);
        return r << 16 | g << 8 | bl;
    }

    private static float lerp(float a, float b, float k) { return a + (b - a) * k; }
    private static float clamp(float v) { return Math.max(0f, Math.min(1f, v)); }
    private static float smooth(float v) { v = clamp(v); return v * v * (3f - 2f * v); }
    private static float ease(float v) { v = clamp(v); return 1f - (1f - v) * (1f - v) * (1f - v); }
    private static float easeOutBack(float v) {
        v = clamp(v);
        float c1 = 1.70158f, c3 = c1 + 1f, w = v - 1f;
        return 1f + c3 * w * w * w + c1 * w * w;
    }
}
