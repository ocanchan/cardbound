package com.cardbound.storage;

import net.minecraftforge.common.ForgeConfigSpec;

/** Deck box and binder settings in {@code cardbound-storage.toml}. */
public final class StorageConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue DECK_COPY_LIMIT, BINDER_PAGES;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        DECK_COPY_LIMIT = b.comment("How many copies of the same card a deck box takes (the box holds 16 cards).")
                .defineInRange("deckCopyLimit", 3, 1, 16);
        BINDER_PAGES = b.comment("Pages in the plain binder and the blank binder: 9 sleeves a page, 2 pages on an open spread. Set binders have their own length (one page per 9 cards of the set).",
                        "Lowering this never loses cards: a binder keeps as many pages as the cards in it need.")
                .defineInRange("binderPages", 10, 1, 60);
        SPEC = b.build();
    }

    private StorageConfig() {}
}
