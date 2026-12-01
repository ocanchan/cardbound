package com.cardbound.storage;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the deck box with plain fills (no texture file): a grey panel, and card-shaped slot wells (16 x 24, like the pockets of the
 * binder) with the card art drawn twice as big so a card fills its well. The card and location slots are drawn and hit-tested here;
 * the menu's card slots report themselves inactive so the vanilla loop skips them, the player inventory stays vanilla.
 */
public class CardStorageScreen extends AbstractContainerScreen<CardStorageMenu> {
    private static final int W = CardStorageMenu.CARD_W, H = CardStorageMenu.CARD_H;

    public CardStorageScreen(CardStorageMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 176;
        this.imageHeight = 114 + menu.rules().rows() * CardStorageMenu.ROW + CardStorageMenu.extraHeight(menu.rules());
        this.inventoryLabelY = this.imageHeight - 94;
    }

    /** The card/location slot under the mouse (screen coordinates), or null. */
    private Slot cardSlotAt(double mx, double my) {
        for (int i = 0; i < menu.rules().total(); i++) {
            Slot s = menu.slots.get(i);
            double x = mx - leftPos - s.x, y = my - topPos - s.y;
            if (x >= -1 && x < W + 1 && y >= -1 && y < H + 1) return s;
        }
        return null;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        super.render(g, mx, my, partial);
        Slot mine = cardSlotAt(mx, my);
        if (mine != null) this.hoveredSlot = mine;
        renderTooltip(g, mx, my);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        Slot s = cardSlotAt(mx, my);
        if (s != null) {
            slotClicked(s, s.index, btn, hasShiftDown() ? ClickType.QUICK_MOVE : ClickType.PICKUP);
            return true;
        }
        return super.mouseClicked(mx, my, btn);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight;
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFC6C6C6);
        g.fill(x + 1, y + 1, x + w - 2, y + 2, 0xFFFFFFFF);          // light top and left edge
        g.fill(x + 1, y + 1, x + 2, y + h - 2, 0xFFFFFFFF);
        g.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, 0xFF555555);  // dark bottom and right edge
        g.fill(x + w - 2, y + 2, x + w - 1, y + h - 1, 0xFF555555);
        int cards = menu.rules().size(), total = menu.rules().total();
        if (total > cards)
            g.drawString(font, Component.translatable("gui.cardbound.deck_box.locations"), x + 8, y + CardStorageMenu.locationRowY(menu.rules()) - 11, 0x404040, false);
        Slot hover = cardSlotAt(mx, my);
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot s = menu.slots.get(i);
            int sx = x + s.x, sy = y + s.y;
            if (i >= total) {                                                // the player inventory: ordinary 16 x 16 wells
                g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF373737);
                g.fill(sx, sy, sx + 17, sy + 17, 0xFFFFFFFF);
                g.fill(sx, sy, sx + 16, sy + 16, 0xFF8B8B8B);
                continue;
            }
            boolean location = i >= cards;
            g.fill(sx - 1, sy - 1, sx + W + 1, sy + H + 1, location ? 0xFF7A5A00 : 0xFF373737);   // a location slot has a gold rim
            g.fill(sx, sy, sx + W + 1, sy + H + 1, 0xFFFFFFFF);
            g.fill(sx, sy, sx + W, sy + H, 0xFF8B8B8B);
            ItemStack st = s.getItem();
            if (!st.isEmpty()) drawCard(g, st, sx, sy);
            if (s == hover) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);                       // above the card
                g.fill(sx, sy, sx + W, sy + H, 0x80FFFFFF);
                g.pose().popPose();
            }
        }
    }

    /** The item at twice its size: the card art (half the sprite wide, three quarters tall, centred) then fills the 16 x 24 well. */
    private void drawCard(GuiGraphics g, ItemStack st, int sx, int sy) {
        var ps = g.pose();
        ps.pushPose();
        ps.translate(sx + W / 2f, sy + H / 2f, 0);
        ps.scale(2f, 2f, 1f);
        g.renderItem(st, -8, -8);
        ps.popPose();
        if (st.getCount() > 1) g.renderItemDecorations(font, st, sx, sy + H - 16);
    }
}
