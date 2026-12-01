package com.cardbound;

import com.cardbound.api.ConditionCheck;
import com.cardbound.api.EffectHandler;
import com.cardbound.api.TargetResolver;
import com.cardbound.card.CardProviders;
import com.cardbound.card.FrameworkCardProvider;
import com.cardbound.net.FrameworkNetwork;
import com.cardbound.slab.SlabConfig;
import com.cardbound.slab.SlabItems;
import com.cardbound.storage.CardItems;
import com.cardbound.storage.StorageConfig;
import com.cardbound.storage.StorageMenus;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cardbound. Addons add cards, abilities, card backs and battle locations with DATA FILES (docs/DATA_GUIDE.md,
 * docs/LOCATIONS.md), game modes run battles on its Arena (docs/ARENA.md), and any card can be graded into a slab (docs/SLABS.md). Cards come from {@link CardProviders}: the framework runs without Buddycards.
 * For effects data cannot express, register your own actions, targets and conditions here (docs/API.md); call these
 * from your mod's constructor. Data refers to them by id, e.g. {@code "action": "mymod:chill"}.
 */
@Mod(Cardbound.MOD_ID)
public class Cardbound {
    public static final String MOD_ID = "cardbound";

    private static final Map<String, EffectHandler> ACTIONS = new ConcurrentHashMap<>();
    private static final Map<String, TargetResolver> TARGETS = new ConcurrentHashMap<>();
    private static final Map<String, ConditionCheck> CONDITIONS = new ConcurrentHashMap<>();

    public Cardbound() {
        FrameworkNetwork.register();
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        SlabItems.register(bus);
        com.cardbound.display.DisplayItems.register(bus);
        com.cardbound.furniture.FurnitureItems.register(bus);      // binder shelf and lectern
        com.cardbound.storage.CardDyes.register(bus);
        com.cardbound.sets.SetItems.register(bus);
        com.cardbound.carddef.CardCarriers.register(bus);          // the definition-based card items (cardbound:card, location_card, booster)
        CardItems.register(bus);
        StorageMenus.register(bus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SlabConfig.SPEC, "cardbound-slabs.toml");
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, StorageConfig.SPEC, "cardbound-storage.toml");
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, com.cardbound.carddef.CarrierConfig.SPEC, "cardbound-carriers.toml");
        CardProviders.register(new FrameworkCardProvider());
        CardProviders.register(new com.cardbound.carddef.DefinitionCardProvider());
        // Buddycards is optional: its provider lives in compat.buddycards and is only loaded when the mod is there.
        if (ModList.get().isLoaded("buddycards")) com.cardbound.compat.buddycards.BuddycardsCompat.init();
        // The Showdown game mode (duels, table, bot) is part of Cardbound since 2.0.
        com.cardbound.showdown.Showdown.init();
    }

    /** The version from mods.toml (set by {@code version} in build.gradle), e.g. "1.1.0". */
    public static String version() {
        return ModList.get().getModContainerById(MOD_ID).map(c -> c.getModInfo().getVersion().toString()).orElse("dev");
    }

    /** Player-facing label: "1.1.0" -> "v1.1", "1.2.1" -> "v1.2.1", "0.3.0-beta" -> "Beta 0.3". */
    public static String versionLabel() {
        String v = version();
        int dash = v.indexOf('-');
        String num = dash < 0 ? v : v.substring(0, dash);
        String stage = dash < 0 ? "" : v.substring(dash + 1);
        if (num.endsWith(".0")) num = num.substring(0, num.length() - 2);
        if (stage.isEmpty()) return "v" + num;
        return Character.toUpperCase(stage.charAt(0)) + stage.substring(1) + " " + num;
    }

    /** Register a custom effect action. Use a namespaced id ("mymod:chill"); built-in actions have no namespace. */
    public static void registerAction(ResourceLocation id, EffectHandler handler) { ACTIONS.put(id.toString(), handler); }

    public static void registerTarget(ResourceLocation id, TargetResolver resolver) { TARGETS.put(id.toString(), resolver); }

    public static void registerCondition(ResourceLocation id, ConditionCheck check) { CONDITIONS.put(id.toString(), check); }

    public static EffectHandler action(String id) { return ACTIONS.get(id); }
    public static TargetResolver target(String id) { return TARGETS.get(id); }
    public static ConditionCheck condition(String id) { return CONDITIONS.get(id); }
}
