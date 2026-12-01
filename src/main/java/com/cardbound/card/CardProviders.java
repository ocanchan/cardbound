package com.cardbound.card;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** The list of card providers. PUBLIC API: {@link #register} from your mod constructor. First provider that supports a stack wins. */
public final class CardProviders {
    private static final List<CardProvider> ALL = new CopyOnWriteArrayList<>();

    private CardProviders() {}

    public static void register(CardProvider p) {
        ALL.removeIf(o -> o.id().equals(p.id()));
        ALL.add(p);
    }

    public static CardProvider find(ItemStack s) {
        if (s.isEmpty()) return null;
        for (CardProvider p : ALL) if (p.supports(s)) return p;
        return null;
    }

    public static CardProvider findItem(Item item) {
        for (CardProvider p : ALL) if (p.supportsItem(item)) return p;
        return null;
    }

    public static CardProvider get(ResourceLocation id) {
        for (CardProvider p : ALL) if (p.id().equals(id)) return p;
        return null;
    }

    public static boolean isCard(ItemStack s) { return find(s) != null; }

    public static String setKey(ItemStack s) {
        CardProvider p = find(s);
        return p == null || p.setKey(s) == null ? "" : p.setKey(s);
    }
}
