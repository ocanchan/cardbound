package com.cardbound.card;

import com.cardbound.carddef.CardItem;
import com.cardbound.carddef.CardKind;
import com.cardbound.sets.LocationCardItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;

/**
 * Which card is this stack? PUBLIC API. For an original one-item-per-card item it is the item's registry id; for a definition-based card
 * (the {@code cardbound:card} carrier) it is the CardId. Both give the same id for the same card ({@code cardbound:zombie}), so a data
 * file keyed by card id works for either. Use this instead of {@code ForgeRegistries.ITEMS.getKey(stack.getItem())} wherever the code
 * means "which card", because every carrier stack has the same item.
 */
public final class CardIdentity {
    private CardIdentity() {}

    /** The card id, or null for an empty stack or a carrier with no valid CardId. */
    @Nullable
    public static ResourceLocation of(ItemStack s) {
        if (s.isEmpty()) return null;
        if (s.getItem() instanceof CardItem) return CardItem.getCardId(s);
        return ForgeRegistries.ITEMS.getKey(s.getItem());
    }

    /** True if both stacks are the same card (copies of it, whatever their foil or grade). */
    public static boolean same(ItemStack a, ItemStack b) {
        if (a.isEmpty() || b.isEmpty()) return false;
        ResourceLocation ia = of(a), ib = of(b);
        if (ia == null || ib == null) return ia == null && ib == null && a.getItem() == b.getItem();
        return ia.equals(ib);
    }

    /** A location card: an original location card item, or a location carrier whose CardId names a loaded location definition. */
    public static boolean isLocation(ItemStack s) {
        if (s.isEmpty()) return false;
        if (s.getItem() instanceof LocationCardItem) return true;
        return s.getItem() instanceof CardItem c && c.kind() == CardKind.LOCATION && CardItem.definition(s) != null;
    }

    /** Item-level version of {@link #isLocation}, for model bake time (no stack yet). */
    public static boolean isLocationItem(Item i) {
        return i instanceof LocationCardItem || (i instanceof CardItem c && c.kind() == CardKind.LOCATION);
    }
}
