package com.cardbound.carddef;

import net.minecraftforge.common.ForgeConfigSpec;

/** Settings for definition-based (NBT) cards, in {@code cardbound-carriers.toml}. */
public final class CarrierConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue PACKS_USE_CARRIERS;
    public static final ForgeConfigSpec.IntValue MAX_BINDER_PAGES;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        PACKS_USE_CARRIERS = b.comment("false: the framework's own booster packs (Overworld, Nether, End) give the original one-item-per-card cards.",
                        "true: they give definition-based cards instead (cardbound:card with a CardId), drawn from every card definition of the pack's set,",
                        "so a data pack that adds a card to a set puts it in that set's pack. Needs the card models to render (see docs/CARD_DEFINITIONS.md).")
                .define("packsUseCarriers", false);
        MAX_BINDER_PAGES = b.comment("The most pages a set binder (cardbound:set_binder) may have, 9 sleeves a page. A set of 1000 cards needs 112 pages for one sleeve per card.",
                        "Every sleeve is a slot in the open binder's menu, so very large binders cost a little more to open: raise it only as far as your sets need.",
                        "Lowering it never loses cards: a binder keeps as many pages as the cards in it need.")
                .defineInRange("maxBinderPages", 60, 1, 150);
        SPEC = b.build();
    }

    private CarrierConfig() {}
}
