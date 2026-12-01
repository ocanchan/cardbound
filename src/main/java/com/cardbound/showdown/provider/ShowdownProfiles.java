package com.cardbound.showdown.provider;

import com.cardbound.card.CardMeta;
import com.cardbound.showdown.core.Card;
import com.cardbound.showdown.core.ShowdownRules;
import com.cardbound.showdown.core.ShowdownType;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.Set;

/**
 * Turns an item stack into the combat {@link Card}, through the provider, and VALIDATES it. Server side.
 * Anything wrong (no provider, empty id, null type, a provider that throws) makes the card unplayable with a reason,
 * never a guess. The provider gives identity, name and type; the Power is the copy's own strength tier ({@link CardMeta#strength}), rolled when it was pulled. No rarity, foil, grade, slab or certificate data can reach the result.
 */
public final class ShowdownProfiles {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Set<String> WARNED = new HashSet<>();
    private static final int NAME_MAX = 48;

    private ShowdownProfiles() {}

    /** Either a valid card, or the reason it can't be used (exactly one is non-null). */
    public record Resolved(Card card, String problem) {
        public boolean ok() { return card != null; }
    }

    public static Resolved resolve(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return bad(null, "empty slot");
        ShowdownCardProvider p = ShowdownProviders.find(stack);
        if (p == null) return bad(stack, "not a card Showdown supports");
        try {
            ResourceLocation id = p.cardId(stack);
            if (id == null) return bad(stack, "its provider gave no card id");
            int power = CardMeta.strength(stack).power();   // this copy's rolled tier (standard if it never got one)
            if (!ShowdownRules.validPower(power)) return bad(stack, "Power " + power + " is outside " + ShowdownRules.MIN_POWER + ".." + ShowdownRules.MAX_POWER);
            ShowdownType type = p.type(stack);
            if (type == null) return bad(stack, "its provider gave no type");
            String name = p.displayName(stack);
            if (name == null || name.isBlank()) name = id.toString();
            if (name.length() > NAME_MAX) name = name.substring(0, NAME_MAX);
            return new Resolved(new Card(id.toString(), name, power, type), null);
        } catch (RuntimeException ex) {
            return bad(stack, "its provider failed: " + ex);
        }
    }

    private static Resolved bad(ItemStack stack, String why) {
        String name = stack == null || stack.isEmpty() ? "?" : stack.getHoverName().getString();
        String key = name + "|" + why;
        if (stack != null && !stack.isEmpty() && WARNED.add(key)) LOGGER.warn("Showdown: {} can't be used: {}", name, why);
        return new Resolved(null, name + ": " + why);
    }
}
