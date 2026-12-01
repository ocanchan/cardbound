package com.cardbound.client;

import com.cardbound.Cardbound;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;

/**
 * Reads the card and foil textures the game actually loaded, and says which build and which resource pack they came from (log + one chat line
 * when you join a world). If a resource pack or an older jar overrides this mod's art, the line turns red and names it.
 */
@Mod.EventBusSubscriber(modid = Cardbound.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ResourceCheck {
    private static final Logger LOG = LogUtils.getLogger();
    private static volatile String report = "";
    private static volatile boolean bad;

    private record Probe(String pack, int w, int bw, int bh) {}

    private ResourceCheck() {}

    @SubscribeEvent
    public static void listeners(RegisterClientReloadListenersEvent e) {
        e.registerReloadListener((ResourceManagerReloadListener) ResourceCheck::check);
    }

    private static void check(ResourceManager rm) {
        try {
            String ver = ModList.get().getModContainerById(Cardbound.MOD_ID).map(c -> c.getModInfo().getVersion().toString()).orElse("?");
            Probe card = probe(rm, "textures/item/card/spider.png"), foil = probe(rm, "textures/item/foil_1.png");
            if (card == null || foil == null) { report = "[Cardbound " + ver + "] card or foil texture not found"; bad = true; LOG.warn(report); return; }
            // this build: the card art is 32x48 of a 64px canvas, the foil is a 32px sheet that only paints 16 pixels across
            boolean cardOk = card.w() == 64 && card.bw() <= 33 && card.bh() <= 49;
            boolean foilOk = foil.w() == 32 && foil.bw() <= 17;
            bad = !(cardOk && foilOk);
            report = "[Cardbound " + ver + "] card art " + card.bw() + "x" + card.bh() + " of " + card.w() + (cardOk ? " OK" : " OLD") + " (from " + card.pack() + "), foil "
                    + foil.w() + "px" + (foilOk ? " OK" : " OLD") + " (from " + foil.pack() + ")"
                    + (bad ? ": not this build's art. A resource pack or an older Cardbound jar is supplying it." : "");
            if (bad) LOG.warn(report); else LOG.info(report);
        } catch (Exception ex) {
            LOG.warn("Cardbound resource check failed", ex);
        }
    }

    private static Probe probe(ResourceManager rm, String path) throws IOException {
        Resource r = rm.getResource(new ResourceLocation(Cardbound.MOD_ID, path)).orElse(null);
        if (r == null) return null;
        try (InputStream in = r.open(); NativeImage img = NativeImage.read(in)) {
            int minX = img.getWidth(), minY = img.getHeight(), maxX = -1, maxY = -1;
            for (int y = 0; y < img.getHeight(); y++)
                for (int x = 0; x < img.getWidth(); x++)
                    if (((img.getPixelRGBA(x, y) >>> 24) & 255) > 0) { minX = Math.min(minX, x); maxX = Math.max(maxX, x); minY = Math.min(minY, y); maxY = Math.max(maxY, y); }
            return new Probe(r.sourcePackId(), img.getWidth(), maxX - minX + 1, maxY - minY + 1);
        }
    }

    /** One chat line per game session, when you join a world. */
    @Mod.EventBusSubscriber(modid = Cardbound.MOD_ID, value = Dist.CLIENT)
    public static final class Chat {
        private static boolean told;

        private Chat() {}

        @SubscribeEvent
        public static void join(ClientPlayerNetworkEvent.LoggingIn e) {
            if (told || report.isEmpty()) return;
            told = true;
            Minecraft.getInstance().execute(() -> e.getPlayer().sendSystemMessage(Component.literal(report).withStyle(bad ? net.minecraft.ChatFormatting.RED : net.minecraft.ChatFormatting.GRAY)));
        }
    }
}
