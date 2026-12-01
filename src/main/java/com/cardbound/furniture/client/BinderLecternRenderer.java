package com.cardbound.furniture.client;

import com.cardbound.Cardbound;
import com.cardbound.card.CardProviders;
import com.cardbound.furniture.BinderLecternBlock;
import com.cardbound.furniture.BinderLecternBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;

/**
 * Draws the binder lying open on a lectern: the binder's OWN 3D models (boards, page leaf: the same ones {@code BinderScreen} draws, so dye
 * and set covers match), the real cards in the sleeves, and a page turning when the spread changes. The block model is only the stand; the book is
 * entirely drawn here.
 *
 * <p>Book space is BinderScreen's: 1 unit = 1 model pixel of the binder3d models, origin the middle of the spine, x right, y DOWN, z toward the
 * viewer, the page plane is z = 0. It is placed on the lectern's panel (turned 22.5 degrees about x through (8, 13, 8) like the block model),
 * scaled by 0.84 to fit it, so everything below is written in BinderScreen's terms and the sleeve layout is shared with it.
 */
public class BinderLecternRenderer implements BlockEntityRenderer<BinderLecternBlockEntity> {
    private static final float BOOK_SCALE = 0.84f;
    private static final float SK_W = 2.25f, SK_H = 3.375f, PITCH_X = 2.625f, PITCH_Y = 3.75f, SK_X0 = 0.5f, SK_Y0 = -5.4375f;   // as BinderScreen
    private static final float CARD_Z = 0.3f, LIFT = 0.8f;             // as BinderScreen: card height over the page, how high a turning leaf rides
    private static final float PAGE_Y = 13.97f;                        // page surface height on the panel (model pixels, before the tilt)
    private static final float SPINE_Z = 9f;                           // middle of the book along the slope
    private static final float CARD_K = SK_H * 0.94f / 12f * 16f;      // a card's art is 12 of its 16 pixels tall and fills 94 percent of a sleeve
    private static final Quaternionf BOOK_TO_PANEL = new Quaternionf().rotationAxis((float) Math.PI, 0f, 0.70710677f, 0.70710677f);   // (x, y, z) -> (-x, z, y)

    public BinderLecternRenderer(BlockEntityRendererProvider.Context ctx) {}

    private static float slotX(int side, int col) {
        return (side == 1 ? SK_X0 : -(SK_X0 + 2 * PITCH_X + SK_W)) + col * PITCH_X + SK_W / 2f;
    }

    private static float slotY(int row) { return SK_Y0 + row * PITCH_Y + SK_H / 2f; }

    private static float ease(float t) { t = Mth.clamp(t, 0f, 1f); return t * t * (3f - 2f * t); }

    @Override
    public void render(BinderLecternBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        Level level = be.getLevel();
        BlockState state = be.getBlockState();
        if (level == null || !be.hasBinder() || !(state.getBlock() instanceof BinderLecternBlock)) return;
        ItemStack binder = be.binder();

        float blockstateY = (state.getValue(BinderLecternBlock.FACING).toYRot() + 180f) % 360f;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-blockstateY));
        pose.translate(-0.5, 0, -0.5);                                         // the model's own frame: front (the lip) = north, the panel rises to the south
        pose.translate(0.5, 13f / 16f, 0.5);
        pose.mulPose(Axis.XP.rotationDegrees(-22.5f));                         // the panel's plane; its up is the page normal
        pose.translate(0f, (PAGE_Y - 13f) / 16f, (SPINE_Z - 8f) / 16f);       // the spine's middle, on the page surface
        pose.mulPose(BOOK_TO_PANEL);
        float s = BOOK_SCALE / 16f;
        pose.scale(s, -s, s);                                                  // book space: x right, y down, z out of the page, 1 unit = 1 pixel

        float flip = be.flipProgress();
        if (flip < 0f) {
            model(pose, buf, binder, "board_left", 0f, 0f, light);
            model(pose, buf, binder, "board_right", 0f, 0f, light);
            pageCards(pose, buf, be.spreadCards(), 0, 0, light);
            pageCards(pose, buf, be.spreadCards(), 1, 9, light);
        } else {
            int from = be.flipFrom(), to = be.spread(), dir = Integer.signum(to - from);
            int low = Math.min(from, to), high = low + 1;
            ItemStack[] lowCards = be.cardsOfSpread(low), highCards = be.cardsOfSpread(high);
            float e = ease(flip), deg = dir > 0 ? 180f * e : 180f * (1f - e);
            model(pose, buf, binder, "board_left", 0f, 0f, light);
            model(pose, buf, binder, "board_right", 0f, 0f, light);
            pageCards(pose, buf, lowCards, 0, 0, light);                       // the left page of the lower spread stays
            pageCards(pose, buf, highCards, 1, 9, light);                      // the right page of the higher spread stays
            model(pose, buf, binder, "leaf", LIFT, deg, light);         // the leaf: the lower spread's right page on its front, the higher spread's left page on its back
            pose.pushPose();
            pose.translate(0f, 0f, LIFT);
            pose.mulPose(Axis.YP.rotationDegrees(-deg));
            for (int p = 0; p < 9; p++) {
                ItemStack front = lowCards[9 + p], back = highCards[p];
                if (!front.isEmpty()) card(pose, buf, front, slotX(1, p % 3), slotY(p / 3), 0.1f + CARD_Z, false, light);
                if (!back.isEmpty()) card(pose, buf, back, -slotX(0, p % 3), slotY(p / 3), -CARD_Z, true, light);   // on the underside: mirrored x, faces away
            }
            pose.popPose();
        }
        pose.popPose();
    }

    /** One of the item's own models (boards, leaf, cover) in book space; deg turns it about the spine (0 = flat on the right, 180 = flat on the left). */
    private void model(PoseStack ps, MultiBufferSource buf, ItemStack binder, String name, float lift, float deg, int light) {
        String n = name;
        int colon = n.indexOf(':');
        ResourceLocation loc = colon < 0 ? new ResourceLocation(Cardbound.MOD_ID, "item/binder3d/" + n)
                : new ResourceLocation(n.substring(0, colon), "item/binder3d/" + n.substring(colon + 1));
        BakedModel m = Minecraft.getInstance().getModelManager().getModel(loc);
        ps.pushPose();
        ps.translate(0f, 0f, lift);
        if (deg != 0f) ps.mulPose(Axis.YP.rotationDegrees(-deg));
        ps.scale(16f, -16f, 16f);                                              // model units are blocks and y is up
        Minecraft.getInstance().getItemRenderer().render(binder, ItemDisplayContext.NONE, false, ps, buf, light, OverlayTexture.NO_OVERLAY, m);
        ps.popPose();
    }

    private void pageCards(PoseStack ps, MultiBufferSource buf, ItemStack[] cards, int side, int first, int light) {
        for (int p = 0; p < 9; p++) {
            ItemStack st = cards[first + p];
            if (st.isEmpty()) continue;
            card(ps, buf, st, slotX(side, p % 3), slotY(p / 3), CARD_Z, false, light);
        }
    }

    /** One real card item at x/y/z in book space; back = on the underside of a leaf, so turned to face outward. */
    private void card(PoseStack ps, MultiBufferSource buf, ItemStack st, float x, float y, float z, boolean back, int light) {
        ItemRenderer ir = Minecraft.getInstance().getItemRenderer();
        BakedModel m = ir.getModel(st, null, null, 0);
        ps.pushPose();
        ps.translate(x, y, z);
        if (back) ps.mulPose(Axis.YP.rotationDegrees(180f));
        float k = CardProviders.isCard(st) ? CARD_K : SK_W * 0.9f;
        ps.scale(k, -k, k);
        ir.render(st, ItemDisplayContext.GUI, false, ps, buf, light, OverlayTexture.NO_OVERLAY, m);
        ps.popPose();
    }
}
