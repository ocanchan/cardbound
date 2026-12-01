package com.cardbound.client;

import com.cardbound.Cardbound;
import com.cardbound.carddef.CardCarriers;
import com.cardbound.carddef.CardItem;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Draws definition-based cards. Every file {@code assets/<ns>/models/card/<path>.json} (from any resource pack, including a pack the server
 * sends) is baked as an extra model; the card with CardId {@code <ns>:<path>} is drawn with it. The two carrier items' own models ({@code
 * models/item/card.json}, {@code location_card.json}) are replaced at bake time by a model whose overrides pick the right card model per stack,
 * and fall back to the carrier's own plain model when there is none (an unknown card, or art that did not arrive). {@link
 * com.cardbound.client.foil.FoilModels} then wraps that, so foil works the same as on any other card.
 *
 * <p>Convention: the model is a normal item model, e.g. {@code {"parent":"item/generated","textures":{"layer0":"<ns>:item/card/<path>"}}},
 * and the texture is {@code assets/<ns>/textures/item/card/<path>.png}. Add-on authors only ship these two files per card.
 */
@Mod.EventBusSubscriber(modid = Cardbound.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CardModels {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String DIR = "card";
    /** The extra models found in the resource packs this load, as {@code <ns>:card/<path>}. */
    private static final Set<ResourceLocation> FOUND = new LinkedHashSet<>();

    private CardModels() {}

    @SubscribeEvent
    public static void register(ModelEvent.RegisterAdditional e) {
        FOUND.clear();
        var files = Minecraft.getInstance().getResourceManager().listResources("models/" + DIR, rl -> rl.getPath().endsWith(".json"));
        for (ResourceLocation file : files.keySet()) {
            String path = file.getPath();                                         // models/card/zombie.json
            String model = path.substring("models/".length(), path.length() - ".json".length());   // card/zombie
            ResourceLocation rl = new ResourceLocation(file.getNamespace(), model);
            if (FOUND.add(rl)) e.register(rl);
        }
        LOG.info("Cardbound: found {} card models in the resource packs", FOUND.size());
    }

    /** Additional models are keyed by their plain id; some Forge builds key them with the "standalone" variant, so try both. */
    private static BakedModel find(Map<ResourceLocation, BakedModel> models, ResourceLocation rl) {
        BakedModel m = models.get(rl);
        return m != null ? m : models.get(new ModelResourceLocation(rl, "standalone"));
    }

    /** Called by FoilModels.bake before it wraps card models in foil: replaces the carriers' inventory models. */
    public static void install(Map<ResourceLocation, BakedModel> models) {
        Map<ResourceLocation, BakedModel> byCard = new HashMap<>();
        for (ResourceLocation model : FOUND) {
            BakedModel m = find(models, model);
            if (m == null) continue;
            byCard.put(new ResourceLocation(model.getNamespace(), model.getPath().substring(DIR.length() + 1)), m);   // ns:card/zombie -> ns:zombie
        }
        int installed = 0;
        for (Item carrier : new Item[]{CardCarriers.CARD.get(), CardCarriers.LOCATION_CARD.get()}) {
            ResourceLocation key = ForgeRegistries.ITEMS.getKey(carrier);
            if (key == null) continue;
            ModelResourceLocation inventory = new ModelResourceLocation(key, "inventory");
            BakedModel base = models.get(inventory);
            if (base == null) { LOG.warn("Cardbound: the carrier item {} has no inventory model; its cards cannot be drawn", key); continue; }
            models.put(inventory, new CardModel(base, byCard));
            installed++;
        }
        LOG.info("Cardbound: {} card models ready for {} carrier item(s)", byCard.size(), installed);
    }

    /** The carrier's model: for each stack, the baked model of its CardId, else the carrier's own plain model. */
    private static final class CardModel extends BakedModelWrapper<BakedModel> {
        private final ItemOverrides overrides;

        CardModel(BakedModel base, Map<ResourceLocation, BakedModel> byCard) {
            super(base);
            this.overrides = new ItemOverrides() {
                @Nullable
                @Override
                public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
                    ResourceLocation id = CardItem.getCardId(stack);
                    BakedModel card = id == null ? null : byCard.get(id);
                    if (card == null) return base;
                    BakedModel resolved = card.getOverrides().resolve(card, stack, level, entity, seed);   // the card model's own overrides, if it has any
                    return resolved != null ? resolved : card;
                }
            };
        }

        @Override
        public ItemOverrides getOverrides() { return overrides; }
    }
}
