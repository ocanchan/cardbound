package com.cardbound.showdown;

import com.cardbound.showdown.core.ShowdownRules;
import net.minecraftforge.common.ForgeConfigSpec;

/** Server settings (config/cardbound-showdown.toml). */
public final class ShowdownConfig {
    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.IntValue LINEUP_SECONDS;
    private static final ForgeConfigSpec.IntValue RESULT_SECONDS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        LINEUP_SECONDS = b.comment("Seconds each player has to choose two cards each round. PROVISIONAL: when time runs out the first 2 cards of the hand are played (Slot 1, Slot 2).")
                .defineInRange("lineupSeconds", ShowdownRules.LINEUP_SECONDS, 10, 600);
        RESULT_SECONDS = b.comment("Seconds the server waits after a round is resolved (clients play the clash animation) before the next round starts.")
                .defineInRange("resultSeconds", 18, 5, 60);
        SPEC = b.build();
    }

    private ShowdownConfig() {}

    public static int lineupSeconds() { return LINEUP_SECONDS.get(); }

    public static int resultSeconds() { return RESULT_SECONDS.get(); }
}
