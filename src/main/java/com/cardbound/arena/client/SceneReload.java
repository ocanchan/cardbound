package com.cardbound.arena.client;

import com.cardbound.Cardbound;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;

/** Loads every {@code assets/<namespace>/cardbound/locations/*.json} scene from all mods and resource packs (reloaded with F3+T). */
@Mod.EventBusSubscriber(modid = Cardbound.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SceneReload extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setLenient().create();

    private SceneReload() { super(GSON, "cardbound/locations"); }

    @SubscribeEvent
    public static void register(RegisterClientReloadListenersEvent e) {
        e.registerReloadListener(new SceneReload());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, LocationScene> scenes = new HashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> f : files.entrySet()) {
            try {
                scenes.put(f.getKey(), JsonScene.parse(f.getValue().getAsJsonObject()));
            } catch (Exception ex) {
                LOGGER.warn("Skipping location scene {}: {}", f.getKey(), ex.getMessage());
            }
        }
        LocationScenes.setJsonScenes(scenes);
        LOGGER.info("Loaded {} location scene(s)", scenes.size());
    }
}
