package com.cardbound.compat.buddycards;

import com.cardbound.Cardbound;
import com.wildcard.buddycards.item.BuddycardItem;
import com.wildcard.buddycards.item.BuddycardPackItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Buddycards as a card provider. Only ever loaded when the Buddycards mod is present (see {@link BuddycardsCompat});
 * nothing else in the framework imports Buddycards classes. Buddycards draws its own foil on its OWN cards, so the framework does not
 * there; cards of Buddycards ADD-ONS (any other namespace, e.g. buddygfl) get the framework's shared foil instead, so every add-on looks the same.
 */
public final class BuddycardsProvider implements com.cardbound.card.CardProvider {
    public static final ResourceLocation ID = new ResourceLocation(Cardbound.MOD_ID, "buddycards");
    private static final Map<Item, ItemStack> PACKS = new ConcurrentHashMap<>();

    @Override public ResourceLocation id() { return ID; }
    @Override public boolean supports(ItemStack s) { return s.getItem() instanceof BuddycardItem; }
    @Override public boolean supportsItem(Item i) { return i instanceof BuddycardItem; }

    @Override public String setKey(ItemStack s) {
        return s.getItem() instanceof BuddycardItem c && c.getSet() != null && c.getSet().getName() != null
                ? c.getSet().getName().toLowerCase(Locale.ROOT) : "";
    }

    @Override public int cost(ItemStack s) { return s.getItem() instanceof BuddycardItem c ? c.getCost() : 1; }
    @Override public int power(ItemStack s) { return s.getItem() instanceof BuddycardItem c ? c.getPower() : 1; }
    @Override public int grade(ItemStack s) { return s.getItem() instanceof BuddycardItem ? Math.max(0, BuddycardItem.getGrade(s)) : 0; }
    @Override public int foil(ItemStack s) { return s.getItem() instanceof BuddycardItem ? Math.max(0, BuddycardItem.getFoil(s)) : 0; }
    @Override public boolean frameworkDrawsFoil(Item item) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
        return id != null && !id.getNamespace().equals("buddycards");
    }

    /** A Buddycards pack from the card's own mod, preferring one whose name contains the card's set. */
    @Override public ItemStack packFor(ItemStack card) {
        return PACKS.computeIfAbsent(card.getItem(), k -> findPack(card)).copy();
    }

    private static ItemStack findPack(ItemStack card) {
        ResourceLocation cid = ForgeRegistries.ITEMS.getKey(card.getItem());
        String ns = cid == null ? "" : cid.getNamespace();
        String set = card.getItem() instanceof BuddycardItem c && c.getSet() != null && c.getSet().getName() != null
                ? c.getSet().getName().toLowerCase(Locale.ROOT).replace(' ', '_') : "";
        Item best = null;
        int bestScore = -1;
        for (Item it : ForgeRegistries.ITEMS) {
            if (!(it instanceof BuddycardPackItem)) continue;
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(it);
            int score = 0;
            if (id != null && id.getNamespace().equals(ns)) score += 1;
            if (id != null && !set.isEmpty() && id.getPath().contains(set)) score += 2;
            if (score > bestScore) { best = it; bestScore = score; }
        }
        return best == null ? ItemStack.EMPTY : new ItemStack(best);
    }
}
