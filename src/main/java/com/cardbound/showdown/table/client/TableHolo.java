package com.cardbound.showdown.table.client;

import com.cardbound.showdown.net.LocationView;
import com.cardbound.showdown.net.ShowdownRoundResultPacket;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * The shared location. A glowing card lies across the seam between the two mats (the "diamond" zone), and above it a hologram
 * floats with the location's name, what it does and how much each clash is worth. It brightens when the location is felt
 * during a round, turns red for the Death Pit, and the match result is announced above it at the end.
 */
public final class TableHolo {
    /** Height of the bottom of the panel above the mat, in blocks. High enough not to hide the opponent's cards from you. */
    public static float HEIGHT = 0.5f;

    private static final ResourceLocation HOLO = new ResourceLocation("cardbound", "textures/table/holo_panel.png");
    private static final ResourceLocation WHITE = TableRenderer.WHITE;
    private static final int FULL_BRIGHT = TableRenderer.FULL_BRIGHT;

    private TableHolo() {}

    public static void draw(PoseStack pose, MultiBufferSource.BufferSource buf, Minecraft mc, float time, int light) {
        LocationView loc = TableClient.location;
        if (loc == null) return;
        float[] seam = TableGeometry.seam();
        float reveal = TableClient.phase == TableClient.Phase.RESULT ? 1f : TableAnim.locationReveal(time);
        float pulse = TableAnim.locationPulse(time);
        int tint = tint(loc);
        Font font = mc.font;

        // the location card, lying sideways across both mats, with a glow around it that pulses when the location is felt
        int glow = (int) (70 + 120 * pulse) & 0xFF;
        float cw = TableGeometry.cardW(), ch = TableGeometry.cardH();
        pose.pushPose();
        pose.translate(seam[0], 0, -seam[1]);
        QuadUtil.flatRect(pose, buf.getBuffer(RenderType.entityTranslucentEmissive(WHITE)), ch / 2f + 0.014f, cw / 2f + 0.014f,
                0.0015f, FULL_BRIGHT, (glow << 24) | (tint & 0xFFFFFF));
        pose.translate(0, 0.004f, 0);                                         // the card's middle plane (as for the cards in the slots)
        pose.mulPose(Axis.YP.rotationDegrees(90));                            // sideways: its top edge points to the left
        TableRenderer.drawBody(pose, buf, cw, ch, light);
        ItemStack card = locationCard(loc.id());
        if (!card.isEmpty()) {
            TableRenderer.drawFace(pose, buf, mc, card, light);              // the real location card item, as the mats draw it
        } else {                                                              // no item for this id (Death Pit): a plain card with its name
            QuadUtil.flatRect(pose, buf.getBuffer(RenderType.entityCutoutNoCull(WHITE)), cw / 2f - 0.01f, ch / 2f - 0.01f, 0.0055f, light,
                    0xFF000000 | (dark(tint) & 0xFFFFFF));
            pose.mulPose(Axis.YP.rotationDegrees(-90));
            TableRenderer.drawText(pose, buf, font, loc.name(), 0f, 0f, 0xFFFFFFFF, 0.006f, light);
        }
        pose.popPose();

        // the floating panel
        float w = 0.95f, h = 0.48f;
        float bob = Mth.sin(time * 0.07f) * 0.012f;
        float flicker = 0.82f + 0.08f * Mth.sin(time * 0.9f) + (((int) (time * 0.5f)) % 61 == 0 ? -0.25f : 0f) + 0.15f * pulse;
        int a = (int) (255 * Mth.clamp(flicker, 0.35f, 1f) * reveal);
        if (a > 4) {
            pose.pushPose();
            pose.translate(seam[0], HEIGHT + h / 2f + bob, -seam[1]);
            pose.mulPose(Axis.XP.rotationDegrees(16));                       // leans toward you like a screen
            pose.scale(1f, 0.2f + 0.8f * reveal, 1f);                        // switches on from a line
            QuadUtil.upright(pose, buf.getBuffer(RenderType.entityTranslucentEmissive(HOLO)), w / 2f, h / 2f, FULL_BRIGHT, (a << 24) | (tint & 0xFFFFFF));
            float sweep = ((time * 0.02f) % 1f) * h - h / 2f;
            pose.pushPose();
            pose.translate(0, sweep, 0.003f);
            QuadUtil.upright(pose, buf.getBuffer(RenderType.entityTranslucentEmissive(HOLO)), w / 2f, 0.004f, FULL_BRIGHT, ((a / 2) << 24) | 0xFFFFFF);
            pose.popPose();

            float z = 0.006f, top = h / 2f;
            String rounds = TableClient.round > 0 ? "Round " + TableClient.round + "/" + TableClient.rounds : "";
            TableRenderer.textUpright(pose, buf, font, rounds, -w / 2f + 0.13f, top - 0.05f, z, 0xFFB8F4FF, 0.0072f);
            TableRenderer.textUpright(pose, buf, font, loc.name(), 0f, top - 0.075f, z, 0xFFFFFFFF, 0.0105f);
            String vp = loc.vpPerClash() == 1 ? "1 VP per clash" : loc.vpPerClash() + " VP per clash";
            TableRenderer.textUpright(pose, buf, font, vp, 0f, top - 0.145f, z, loc.vpPerClash() > 1 ? 0xFFFF8A6A : 0xFFFFD166, 0.0078f);
            float s2 = 0.0062f;
            float y = top - 0.205f;
            for (FormattedCharSequence line : font.split(Component.literal(loc.description()), (int) ((w - 0.1f) / s2))) {
                if (y < -top + 0.02f) break;
                pose.pushPose();
                pose.translate(0, y, z);
                pose.scale(s2, -s2, s2);
                font.drawInBatch(line, -font.width(line) / 2f, -font.lineHeight / 2f, 0xFFE6FAFF, false, pose.last().pose(), buf,
                        Font.DisplayMode.SEE_THROUGH, 0, FULL_BRIGHT);
                pose.popPose();
                y -= 0.052f;
            }
            pose.popPose();
        }

        // the end of the match
        ShowdownRoundResultPacket res = TableAnim.result();
        if (res != null && res.matchOver() && TableAnim.t(time) >= TableAnim.RETURN_AT - 8) {
            String text = res.outcome() > 0 ? "VICTORY" : res.outcome() < 0 ? "DEFEAT" : "DRAW";
            int color = res.outcome() > 0 ? 0xFF7CE07C : res.outcome() < 0 ? 0xFFFF6A5A : 0xFFFFD166;
            float p = Mth.clamp((TableAnim.t(time) - (TableAnim.RETURN_AT - 8)) / 14f, 0f, 1f);
            TableRenderer.textUpright(pose, buf, font, text, seam[0], HEIGHT + h + 0.18f + bob, -seam[1], color, 0.03f * (0.6f + 0.4f * p));
        }
    }

    private static String cachedId = "";
    private static ItemStack cachedCard = ItemStack.EMPTY;

    /** The location card item with this id (a registry name like {@code cardbound:quiet_village}), or empty if there is none. */
    private static ItemStack locationCard(String id) {
        if (!id.equals(cachedId)) {
            cachedId = id;
            ResourceLocation rl = ResourceLocation.tryParse(id);
            cachedCard = rl != null && ForgeRegistries.ITEMS.containsKey(rl) ? new ItemStack(ForgeRegistries.ITEMS.getValue(rl)) : ItemStack.EMPTY;
        }
        return cachedCard;
    }

    private static int dark(int rgb) {
        return (((rgb >> 16 & 255) * 2 / 5) << 16) | (((rgb >> 8 & 255) * 2 / 5) << 8) | ((rgb & 255) * 2 / 5);
    }

    /** Colour of a location: red for the Death Pit and other multi-VP locations, otherwise a stable colour from its id. */
    private static int tint(LocationView l) {
        if (l.vpPerClash() > 1) return 0xFFFF4A3C;
        float h = Math.floorMod(l.id().hashCode() * 2654435761L, 360) / 360f;
        return 0xFF000000 | Mth.hsvToRgb(h, 0.5f, 0.95f);
    }
}
