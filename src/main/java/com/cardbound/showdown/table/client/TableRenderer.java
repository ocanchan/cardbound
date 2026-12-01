package com.cardbound.showdown.table.client;

import com.cardbound.showdown.client.TypeIcons;
import com.cardbound.showdown.net.CardView;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Draws a Showdown match on the two playmat halves: the two battle slots of each side, the decks, the numbers that float
 * over the cards while a round is worked out, and (via TableHolo) the shared location.
 */
@Mod.EventBusSubscriber(modid = "cardbound", bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class TableRenderer {
    static final ResourceLocation HIGHLIGHT = new ResourceLocation("cardbound", "textures/table/highlight.png");
    static final ResourceLocation WHITE = new ResourceLocation("cardbound", "textures/table/white.png");

    /** Show your own face-down cards face up while you are choosing. Off: they lie face down until the reveal. */
    public static boolean SHOW_OWN_CARDS_FACE_UP = false;

    private static final float T = 0.008f, FACE_Y = T / 2f + 0.0015f;
    static final int FULL_BRIGHT = 0xF000F0;

    private TableRenderer() {}

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || !TableClient.active()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !TableGeometry.refresh(mc.level)) return;

        float time = TableAnim.age + e.getPartialTick();
        PoseStack pose = e.getPoseStack();
        Vec3 cam = e.getCamera().getPosition();
        Vec3 o = TableGeometry.origin();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        int light = LevelRenderer.getLightColor(mc.level, TableClient.mat.above());

        pose.pushPose();
        pose.translate(o.x - cam.x, o.y - cam.y, o.z - cam.z);
        applyBasis(pose);

        drawDeck(pose, buf, mc, true, time, light);
        drawDeck(pose, buf, mc, false, time, light);

        for (int side = 0; side < 2; side++) {
            boolean mine = side == 0;
            for (int n = 0; n < 2; n++) {
                float[] home = TableGeometry.play(mine, n);
                int hoverCode = mine ? n : TableGeometry.HIT_OPP_BASE + n;
                // hover marker and the empty slots' numbers
                TableAnim.Visual v = TableAnim.visual(mine, n, time);
                if (v == null && TableClient.phase == TableClient.Phase.SELECT) {
                    drawText(pose, buf, mc.font, Integer.toString(n + 1), home[0], home[1], mine ? 0x66FFFFFF : 0x44FFFFFF, 0.05f, light);
                }
                if (TableClient.hover == hoverCode && (TableClient.canSelect() || TableClient.phase == TableClient.Phase.RESULT)) {
                    pose.pushPose();
                    pose.translate(home[0], 0, -home[1]);
                    QuadUtil.flatRect(pose, buf.getBuffer(RenderType.entityTranslucent(HIGHLIGHT)),
                            TableGeometry.SLOT_W / 2f, TableGeometry.SLOT_H / 2f, 0.002f, light, 0x90FFFFFF);
                    pose.popPose();
                }
                if (v != null) drawCard(pose, buf, mc, v, mine, home, light);
            }
        }
        buf.endBatch();

        // numbers over the cards, then the location hologram, in their own batch so they blend over everything
        for (int side = 0; side < 2; side++) {
            boolean mine = side == 0;
            for (int n = 0; n < 2; n++) drawInfo(pose, buf, mc, TableAnim.info(mine, n, time), TableGeometry.play(mine, n));
        }
        TableHolo.draw(pose, buf, mc, time, light);
        buf.endBatch();

        pose.popPose();
    }

    /** Local frame: x = right, y = up, -z = toward the opponent. */
    private static void applyBasis(PoseStack pose) {
        int fx = TableClient.fx, fz = TableClient.fz;
        int rx = -fz, rz = fx;
        Matrix4f m = new Matrix4f(
                rx, 0, rz, 0,        // column 0: local +x -> world right
                0, 1, 0, 0,          // column 1: up
                -fx, 0, -fz, 0,      // column 2: local +z -> world backward
                0, 0, 0, 1);
        pose.mulPoseMatrix(m);
        pose.last().normal().mul(new Matrix3f(m));
    }

    // =====================================================================================
    //  cards
    // =====================================================================================
    private static void drawCard(PoseStack pose, MultiBufferSource buf, Minecraft mc, TableAnim.Visual v, boolean mine, float[] home, int light) {
        float cw = TableGeometry.cardW(), ch = TableGeometry.cardH();
        float flip = v.flipDeg;
        if (SHOW_OWN_CARDS_FACE_UP && v.rim && v.card != null) flip = 180f;

        pose.pushPose();
        pose.translate(home[0] + v.du, v.lift + T / 2f, -(home[1] + v.dv));    // the card's middle plane is the axis it flips around
        if (v.tilt != 0f) pose.mulPose(Axis.ZP.rotationDegrees(v.tilt));
        if (v.scale != 1f) pose.scale(v.scale, v.scale, v.scale);

        if (v.glow > 0.01f || v.rim) {
            QuadUtil.flatRect(pose, buf.getBuffer(RenderType.entityTranslucent(HIGHLIGHT)), TableGeometry.SLOT_W / 2f, TableGeometry.SLOT_H / 2f,
                    -T / 2f + 0.0005f, light, ((int) (255 * (v.glow > 0.01f ? v.glow : 0.45f)) << 24) | 0xFFFFFF);
        }
        pose.mulPose(Axis.XP.rotationDegrees(flip));                          // the far edge lifts and turns over toward you
        drawBody(pose, buf, cw, ch, light);
        if (flip < 90f || v.card == null) {
            // my own cards show their set's back; the opponent's stay plain until they are turned over (the set is a hint)
            drawBack(pose, buf, cw, ch, light, mine && v.card != null ? TableBacks.of(v.card.stack()) : TableBacks.generic());
        } else {
            pose.mulPose(Axis.XP.rotationDegrees(180));
            drawFace(pose, buf, mc, v.card.stack(), light);
        }
        pose.popPose();
    }

    /** The stock of the card: a thin slab, so a card has an edge. */
    static void drawBody(PoseStack pose, MultiBufferSource buf, float cw, float ch, int light) {
        QuadUtil.box(pose, buf.getBuffer(RenderType.entityCutoutNoCull(WHITE)), cw / 2f, ch / 2f, -T / 2f, T / 2f, light, 0xFF1E2A5C);
    }

    static void drawBack(PoseStack pose, MultiBufferSource buf, float cw, float ch, int light, ResourceLocation back) {
        QuadUtil.flatRect(pose, buf.getBuffer(RenderType.entityCutoutNoCull(back)), cw / 2f, ch / 2f, FACE_Y, light, 0xFFFFFFFF);
    }

    /** Item model lying face up, drawn exactly as Cardbound's own playmat does: top edge pointing at the far side. */
    static void drawFace(PoseStack pose, MultiBufferSource buf, Minecraft mc, ItemStack stack, int light) {
        float s = TableGeometry.sprite();
        pose.pushPose();
        pose.translate(0, FACE_Y, TableGeometry.spriteShift());   // the card inside the sprite sits toward its top: put the sprite back so the CARD is centred
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(s, s, s);
        mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buf, mc.level, 0);
        pose.popPose();
    }

    private static void drawDeck(PoseStack pose, MultiBufferSource buf, Minecraft mc, boolean mine, float time, int light) {
        float[] d = TableGeometry.deck(mine);
        int count = TableAnim.deckShown(time);
        float cw = TableGeometry.cardW(), ch = TableGeometry.cardH();
        int layers = Math.min(9, count <= 0 ? 0 : 1 + count / 2);
        ResourceLocation back = mine ? TableBacks.myDeck() : TableBacks.generic();
        pose.pushPose();
        pose.translate(d[0], 0, -d[1]);
        for (int i = 0; i < layers; i++) {
            pose.pushPose();
            pose.translate(0, i * (T + 0.0015f) + T / 2f, 0);
            drawBody(pose, buf, cw, ch, light);
            drawBack(pose, buf, cw, ch, light, back);
            pose.popPose();
        }
        float top = layers * (T + 0.0015f) + 0.05f;
        textUpright(pose, buf, mc.font, Integer.toString(count), 0f, top, 0f, 0xFFFFFFFF, 0.012f);
        textUpright(pose, buf, mc.font, "VP " + TableAnim.vpShown(mine, time), 0f, top + 0.05f, 0f, 0xFFFFD166, 0.011f);
        pose.popPose();
    }

    /** The numbers that float over a card while a round is worked out: type, matchup, location change, verdict. */
    private static void drawInfo(PoseStack pose, MultiBufferSource buf, Minecraft mc, TableAnim.Info i, float[] home) {
        if (i == null) return;
        float u = home[0], z = -home[1];
        float y = 0.12f + TableGeometry.cardH() * 0.5f;
        Font f = mc.font;
        textUpright(pose, buf, f, i.typeLine, u, y, z, i.typeColor, 0.0085f);
        if (i.type != null) {                                                   // the type icon, left of its name
            float half = f.width(i.typeLine) * 0.0085f / 2f, size = 0.034f;
            pose.pushPose();
            pose.translate(u - half - size - 0.008f, y, z);
            QuadUtil.upright(pose, buf.getBuffer(RenderType.entityTranslucent(TypeIcons.texture(i.type))), size, size, FULL_BRIGHT, 0xFFFFFFFF);
            pose.popPose();
        }
        if (!i.matchLine.isEmpty()) textUpright(pose, buf, f, i.matchLine, u, y + 0.055f, z, i.matchColor, 0.0085f);
        if (!i.modLine.isEmpty()) textUpright(pose, buf, f, i.modLine, u, y + 0.105f, z, i.modColor, 0.0075f);
        if (!i.finalLine.isEmpty()) textUpright(pose, buf, f, i.finalLine, u, y + 0.17f, z, i.finalColor, 0.018f);
        if (!i.verdict.isEmpty()) textUpright(pose, buf, f, i.verdict, u, y + 0.25f, z, i.verdictColor, 0.014f);
    }

    // =====================================================================================
    //  text
    // =====================================================================================
    /** Text standing up, facing the viewer (+z). (x, y, z) is the centre in table coordinates. */
    static void textUpright(PoseStack pose, MultiBufferSource buf, Font font, String text, float x, float y, float z, int color, float scale) {
        if (text == null || text.isEmpty()) return;
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(scale, -scale, scale);
        font.drawInBatch(text, -font.width(text) / 2f, -font.lineHeight / 2f, color, false, pose.last().pose(), buf,
                Font.DisplayMode.SEE_THROUGH, 0, FULL_BRIGHT);
        pose.popPose();
    }

    /** Text lying on the mat, readable from the near side. (u, v) is the centre in table coordinates. */
    static void drawText(PoseStack pose, MultiBufferSource buf, Font font, String text, float u, float v, int color, float scale, int light) {
        if (text == null || text.isEmpty()) return;
        pose.pushPose();
        pose.translate(u, 0.008, -v);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.scale(scale, -scale, scale);
        font.drawInBatch(text, -font.width(text) / 2f, -font.lineHeight / 2f, color, false, pose.last().pose(), buf,
                Font.DisplayMode.NORMAL, 0, light);
        pose.popPose();
    }
}
