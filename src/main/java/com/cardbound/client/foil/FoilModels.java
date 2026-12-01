package com.cardbound.client.foil;

import com.cardbound.Cardbound;
import com.cardbound.card.CardProvider;
import com.cardbound.card.CardProviders;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

import java.util.ArrayList;
import java.util.Map;

/**
 * Foil without per-card textures. At model bake time every card's (and every location card's) inventory model is wrapped in a {@link FoilModel} that adds one of
 * three shared overlay models ({@code cardbound:item/foil/foil_1..3}) on top, chosen per stack by {@code CardMeta.foil}.
 * A 1000-card set costs 1000 card textures plus 3 foil textures, not 1000 x 3 x grades.
 */
@Mod.EventBusSubscriber(modid = Cardbound.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class FoilModels {
    private static final Logger LOG = LogUtils.getLogger();
    static final ResourceLocation[] OVERLAYS = {
            new ResourceLocation(Cardbound.MOD_ID, "item/foil/foil_1"),
            new ResourceLocation(Cardbound.MOD_ID, "item/foil/foil_2"),
            new ResourceLocation(Cardbound.MOD_ID, "item/foil/foil_3")};

    private FoilModels() {}

    @SubscribeEvent
    public static void register(ModelEvent.RegisterAdditional e) {
        for (ResourceLocation rl : OVERLAYS) e.register(rl);
    }

    /** Additional models are keyed by their plain id; some Forge builds key them with the "standalone" variant, so try both. */
    private static BakedModel find(Map<ResourceLocation, BakedModel> models, ResourceLocation rl) {
        BakedModel m = models.get(rl);
        return m != null ? m : models.get(new ModelResourceLocation(rl, "standalone"));
    }

    @SubscribeEvent
    public static void bake(ModelEvent.ModifyBakingResult e) {
        Map<ResourceLocation, BakedModel> models = e.getModels();
        com.cardbound.client.CardModels.install(models);       // definition-based cards first, so the foil wrapper below wraps the finished carrier model
        BakedModel[] overlays = new BakedModel[OVERLAYS.length];
        for (int i = 0; i < overlays.length; i++) {
            overlays[i] = find(models, OVERLAYS[i]);
            if (overlays[i] == null) { LOG.warn("Foil overlay {} did not bake; cards will have no framework foil", OVERLAYS[i]); return; }
        }
        int wrapped = 0;
        for (ResourceLocation key : new ArrayList<>(models.keySet())) {
            if (!(key instanceof ModelResourceLocation mrl) || !"inventory".equals(mrl.getVariant())) continue;
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(mrl.getNamespace(), mrl.getPath()));
            if (item == null || item == Items.AIR) continue;
            if (!com.cardbound.card.CardIdentity.isLocationItem(item)) {     // location cards are not unit cards (no provider) but take the same foil: their card fills the same 8x12 area
                CardProvider p = CardProviders.findItem(item);
                if (p == null || !p.frameworkDrawsFoil(item)) continue;
            }
            models.put(key, new FoilModel(models.get(key), overlays));
            wrapped++;
        }
        LOG.info("Wrapped {} card models with the framework foil", wrapped);
    }
}
