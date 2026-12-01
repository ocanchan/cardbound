package com.cardbound.showdown;

import com.cardbound.Cardbound;
import com.cardbound.showdown.net.ModNetwork;
import com.cardbound.showdown.provider.FrameworkShowdownProvider;
import com.cardbound.showdown.provider.ShowdownProviders;
import com.cardbound.showdown.table.net.TableNetwork;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/**
 * The Showdown game mode (duels, the table, the practice bot). Since Cardbound 2.0 it is part of Cardbound, not a separate mod:
 * {@link Cardbound}'s constructor calls {@link #init()}. {@code MOD_ID} is Cardbound's, so the event subscribers in this package
 * ({@code @Mod.EventBusSubscriber(modid = Showdown.MOD_ID)}) belong to the one mod.
 */
public final class Showdown {
    public static final String MOD_ID = Cardbound.MOD_ID;

    private Showdown() {}

    /** The version is Cardbound's (one mod, one version). */
    public static String version() { return Cardbound.version(); }

    /** Player-facing label, e.g. "v2.0". */
    public static String versionLabel() { return Cardbound.versionLabel(); }

    /** Called from the Cardbound mod constructor. */
    public static void init() {
        ModNetwork.register();
        TableNetwork.register();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, ShowdownConfig.SPEC, "cardbound-showdown.toml");
        // Every card the Cardbound framework knows (Buddycards, any addon's cards) is playable through this fallback provider.
        // An addon with its own cards registers a ShowdownCardProvider with ShowdownProviders.register(...) from its mod constructor.
        ShowdownProviders.registerFallback(new FrameworkShowdownProvider());
    }
}
