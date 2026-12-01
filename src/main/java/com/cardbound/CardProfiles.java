package com.cardbound;

import com.cardbound.api.CardProfile;
import com.cardbound.card.CardIdentity;
import com.cardbound.carddef.CardDefinition;
import com.cardbound.carddef.CardItem;
import com.cardbound.carddef.CardKind;
import com.cardbound.data.FrameworkData;
import com.cardbound.card.CardProvider;
import com.cardbound.card.CardProviders;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Looks up a card's {@link CardProfile}. {@link #profile} reads the server's data (game logic), {@link #clientProfile}
 * the copy synced to the client (UI only). A card with no data gets a plain 2 x cost budget derived from its
 * provider's cost and power, and no abilities. Foil and grade never change a profile.
 */
public final class CardProfiles {
    private CardProfiles() {}

    public static CardProfile profile(ItemStack s) { return of(s, FrameworkData.SERVER); }

    public static CardProfile clientProfile(ItemStack s) { return of(s, FrameworkData.CLIENT); }

    private static CardProfile of(ItemStack s, FrameworkData data) {
        ResourceLocation id = CardIdentity.of(s);                     // the item's id, or a definition-based card's CardId
        FrameworkData.Entry c = id == null ? null : data.card(id);
        if (c != null) return new CardProfile(c.cost(), c.attack(), c.health(), data.resolve(c));   // a profile file wins (rebalancing a card by data pack)
        if (id != null && s.getItem() instanceof CardItem) {
            CardDefinition d = data.def(id);
            if (d != null && d.kind() == CardKind.UNIT) return new CardProfile(d.cost(), d.attack(), d.health(), data.resolveIds(d.abilities()));
        }
        return fallback(s);
    }

    private static CardProfile fallback(ItemStack s) {
        CardProvider provider = CardProviders.find(s);
        if (provider == null) return new CardProfile(1, 1, 1, List.of());
        int cost = Mth.clamp(provider.cost(s), 1, 5);
        int power = Math.max(1, provider.power(s));
        int total = 2 * cost;
        int atk = Mth.clamp(Math.round(total * (float) power / (power + cost)), 1, total - 1);
        return new CardProfile(cost, atk, total - atk, List.of());
    }
}
