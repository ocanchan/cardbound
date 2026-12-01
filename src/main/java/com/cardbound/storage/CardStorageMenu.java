package com.cardbound.storage;

import com.cardbound.card.CardProviders;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** One menu for the deck box and the binder: a grid of slots that only take cards (of one set, if the rules say so), or any item for the blank binder. A deck box adds a row of location slots under the grid. */
public class CardStorageMenu extends AbstractContainerMenu {
    /** A card slot is card-shaped: 16 wide, 24 tall (the card art is 2:3), with 2 px between rows. */
    public static final int CARD_W = 16, CARD_H = 24, ROW = CARD_H + 2;

    private final Container container;
    private final StorageRules rules;
    private final Item ownerItem;                    // null on the client
    private final int lockedSlot;                    // menu slot of the open item, or -1

    /** Server side. */
    public CardStorageMenu(MenuType<?> type, int id, Inventory inv, Container container, StorageRules rules, Item ownerItem) {
        super(type, id);
        this.container = container;
        this.rules = rules;
        this.ownerItem = ownerItem;
        container.startOpen(inv.player);
        int sx = 8 + (9 - rules.cols()) * 9;
        for (int r = 0; r < rules.rows(); r++)
            for (int c = 0; c < rules.cols(); c++)
                addSlot(new CardSlot(container, c + r * rules.cols(), sx + c * 18, 18 + r * ROW));
        int n = rules.locationSlots();
        for (int i = 0; i < n; i++)                                  // the location slots: one row under the cards, centred
            addSlot(new LocationSlot(container, rules.size() + i, 8 + (160 - n * 18) / 2 + i * 18, locationRowY(rules)));
        int y0 = 32 + rules.rows() * ROW + extraHeight(rules);
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, y0 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, y0 + 58));
        this.lockedSlot = rules.lockedHotbar() < 0 ? -1 : rules.total() + 27 + rules.lockedHotbar();
    }

    /** Client side: an empty container, filled by the server's slot sync. */
    public static CardStorageMenu client(MenuType<?> type, int id, Inventory inv, FriendlyByteBuf buf) {
        StorageRules rules = StorageRules.read(buf);
        return new CardStorageMenu(type, id, inv, new SimpleContainer(rules.total()), rules, null);
    }

    public StorageRules rules() { return rules; }

    /** Where the row of location slots sits (the screen draws its label just above), and how much taller the panel is for it. */
    public static int locationRowY(StorageRules r) { return 18 + r.rows() * ROW + 14; }
    public static int extraHeight(StorageRules r) { return r.locationSlots() > 0 ? 8 + CARD_H + 6 + 4 : 0; }

    /** True if this stack is a location card another location slot of this container does not already hold (they must all differ). */
    public boolean acceptsLocation(ItemStack s) {
        if (!com.cardbound.card.CardIdentity.isLocation(s)) return false;
        for (int i = rules.size(); i < rules.total(); i++) {
            ItemStack o = container.getItem(i);
            if (!o.isEmpty() && com.cardbound.card.CardIdentity.same(o, s)) return false;
        }
        return true;
    }

    public boolean accepts(ItemStack s) {
        if (s.isEmpty()) return false;
        if (rules.anyItem()) return holdable(s);
        if (!CardProviders.isCard(s)) return false;
        if (!rules.setKey().isEmpty() && !rules.setKey().equals(CardProviders.setKey(s))) return false;
        if (rules.copyLimit() > 0) {
            int same = 0;
            for (int i = 0; i < container.getContainerSize(); i++) {
                ItemStack o = container.getItem(i);
                if (!o.isEmpty() && com.cardbound.card.CardIdentity.same(o, s)) same += o.getCount();
            }
            return same < rules.copyLimit();
        }
        return true;
    }

    /** What a blank binder refuses: shulker boxes and bundles (they say so themselves) and other binders / deck boxes, so a binder can never hold itself or nest without end. */
    private static boolean holdable(ItemStack s) {
        return s.getItem().canFitInsideContainerItems() && !(s.getItem() instanceof BinderItem) && !(s.getItem() instanceof DeckBoxItem);
    }

    @Override
    public void clicked(int slotId, int button, ClickType type, Player player) {
        if (lockedSlot >= 0) {
            if (slotId == lockedSlot) return;
            if (type == ClickType.SWAP && button == rules.lockedHotbar()) return;
        }
        super.clicked(slotId, button, type, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int n = rules.size(), total = rules.total();
        boolean ok;
        if (index < total) ok = moveItemStackTo(stack, total, slots.size(), true);                       // out of the box
        else if (com.cardbound.card.CardIdentity.isLocation(stack)) ok = moveItemStackTo(stack, n, total, false);   // a location card into a location slot
        else ok = moveItemStackTo(stack, 0, n, false);                                                    // a card into the grid
        if (!ok) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        if (ownerItem == null) return true;
        return player.getMainHandItem().is(ownerItem) || player.getOffhandItem().is(ownerItem);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        container.stopOpen(player);
    }

    /** Takes one location card, and never the same one twice. */
    private final class LocationSlot extends Slot {
        LocationSlot(Container c, int i, int x, int y) { super(c, i, x, y); }

        @Override public boolean isActive() { return false; }          // the screen draws these itself, card-shaped
        @Override public boolean mayPlace(ItemStack s) { return acceptsLocation(s); }
        @Override public int getMaxStackSize() { return 1; }
    }

    private final class CardSlot extends Slot {
        CardSlot(Container c, int i, int x, int y) { super(c, i, x, y); }

        @Override public boolean isActive() { return false; }          // the screen draws these itself, card-shaped
        @Override public boolean mayPlace(ItemStack s) { return accepts(s); }
        @Override public int getMaxStackSize() { return rules.maxPerSlot(); }
    }
}
