package com.cardbound.slab;

import net.minecraftforge.common.ForgeConfigSpec;

/** Slab settings in {@code cardbound-slabs.toml}. */
public final class SlabConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue TIME_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue ALLOW_CRACK;
    public static final ForgeConfigSpec.ConfigValue<String> SUBMIT_ITEM;
    public static final ForgeConfigSpec.IntValue SUBMIT_COUNT, GRADING_SECONDS, W_COPPER, W_GOLD, W_DIAMOND, W_NETHERITE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        TIME_MULTIPLIER = b.comment("Multiplies the Grading Station's grading time (gradingSeconds).")
                .defineInRange("sealTimeMultiplier", 1.0, 0.05, 20.0);
        ALLOW_CRACK = b.comment("Let players crack a slab open (sneak + right-click) to get the card back. Off = slabs are permanent.")
                .define("allowCrack", false);
        SUBMIT_ITEM = b.comment("Fee item for grading a card (every card; the grade is rolled at random when grading finishes).")
                .define("submitFeeItem", "minecraft:gold_ingot");
        SUBMIT_COUNT = b.defineInRange("submitFeeCount", 1, 0, 64);
        GRADING_SECONDS = b.comment("Seconds one grading takes. The same for every card, so the time gives nothing away.")
                .defineInRange("gradingSeconds", 40, 1, 600);
        b.push("gradeWeights");
        W_COPPER = b.comment("Chance weights for the rolled tier.").defineInRange("copper", 50, 0, 1000);
        W_GOLD = b.defineInRange("gold", 30, 0, 1000);
        W_DIAMOND = b.defineInRange("diamond", 15, 0, 1000);
        W_NETHERITE = b.defineInRange("netherite", 5, 0, 1000);
        b.pop();
        SPEC = b.build();
    }

    private SlabConfig() {}

    /** The configured fee item (gold ingot if the id is wrong). */
    public static net.minecraft.world.item.Item submitItem() {
        net.minecraft.world.item.Item it = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                net.minecraft.resources.ResourceLocation.tryParse(SUBMIT_ITEM.get()));
        return it == null || it == net.minecraft.world.item.Items.AIR ? net.minecraft.world.item.Items.GOLD_INGOT : it;
    }
}
