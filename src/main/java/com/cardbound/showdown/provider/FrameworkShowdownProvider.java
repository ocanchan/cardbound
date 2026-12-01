package com.cardbound.showdown.provider;

import com.cardbound.card.CardIdentity;
import com.cardbound.card.CardProviders;
import com.cardbound.showdown.Showdown;
import com.cardbound.showdown.core.ShowdownType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Makes every card the Cardbound framework knows (Buddycards, any addon that registers a framework CardProvider) playable.
 * Profile = the data pack entry for the item ({@link ShowdownData}); a card with no entry is Neutral. The type comes from the item's
 * identity only; the Power is the copy's rolled strength tier, which the framework reads, so grade, foil and rarity can't change a card.
 */
public final class FrameworkShowdownProvider implements ShowdownCardProvider {
    public static final ResourceLocation ID = new ResourceLocation(Showdown.MOD_ID, "showdown_framework");

    @Override public ResourceLocation id() { return ID; }

    @Override public boolean supports(ItemStack s) { return CardProviders.isCard(s); }

    @Override public ResourceLocation cardId(ItemStack s) { return CardIdentity.of(s); }

    @Override public String displayName(ItemStack s) { return s.getHoverName().getString(); }

    @Override public ShowdownType type(ItemStack s) {
        ShowdownData.Entry e = ShowdownData.get(cardId(s));
        return e == null ? ShowdownType.NEUTRAL : e.type();
    }
}
