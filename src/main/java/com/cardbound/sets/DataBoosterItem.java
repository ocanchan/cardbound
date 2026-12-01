package com.cardbound.sets;

import com.cardbound.carddef.CardDefRules;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import com.cardbound.carddef.CardCarriers;

import java.util.List;

/**
 * A booster pack of ANY set that has card definitions: {@code cardbound:booster} with a {@code PackSet} tag ({@code {PackSet:"myset"}}).
 * It opens exactly like the framework's own packs (4 cards by rarity, a guaranteed foil, sometimes a location card), but its cards are the
 * definition-based ones of that set, so an addon made only of data files gets a working pack without registering an item.
 */
public final class DataBoosterItem extends BoosterPackItem {
    public static final String SET_TAG = "PackSet";

    public DataBoosterItem(Item.Properties props) {
        super("", () -> List.of(), props);
    }

    /** A stack of the generic booster for this set. */
    public static ItemStack of(String set) {
        ItemStack s = new ItemStack(CardCarriers.BOOSTER.get());
        s.getOrCreateTag().putString(SET_TAG, set);
        return s;
    }

    @Override
    protected String packSet(ItemStack pack) {
        CompoundTag t = pack.getTag();
        return t == null ? "" : t.getString(SET_TAG);
    }

    @Override
    protected List<Entry> packPool(String set) { return set.isEmpty() ? List.of() : definitionPool(set); }

    @Override
    protected boolean packUsesCarriers() { return true; }

    @Override
    public Component getName(ItemStack pack) {
        String set = packSet(pack);
        return set.isEmpty() ? super.getName(pack) : Component.translatable("item.cardbound.booster.named", CardDefRules.humanize(set));
    }
}
