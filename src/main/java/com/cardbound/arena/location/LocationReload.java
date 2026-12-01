package com.cardbound.arena.location;

import com.cardbound.Cardbound;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Loads every {@code data/<namespace>/cardbound/locations/*.json} of all data packs and mods, on world load and on {@code /reload}.
 * A broken file is logged and skipped, it never breaks the others.
 */
@Mod.EventBusSubscriber(modid = Cardbound.MOD_ID)
public final class LocationReload extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setLenient().create();

    private LocationReload() { super(GSON, "cardbound/locations"); }

    @SubscribeEvent
    public static void register(AddReloadListenerEvent e) {
        e.addListener(new LocationReload());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<LocationDef> loaded = new ArrayList<>();
        for (Map.Entry<ResourceLocation, JsonElement> f : files.entrySet()) {
            try {
                loaded.add(JsonLocation.parse(f.getKey(), f.getValue().getAsJsonObject()));
            } catch (Exception ex) {
                LOGGER.warn("Skipping battle location {}: {}", f.getKey(), ex.getMessage());
            }
        }
        Locations.setDataDefs(loaded);
        LOGGER.info("Loaded {} battle location(s) from data packs", loaded.size());
    }
}
