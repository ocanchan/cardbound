package com.example.mymod;

import com.cardbound.client.CardBackProvider;
import com.cardbound.client.CardBackStyle;
import com.cardbound.client.CardBacks;
import com.cardbound.arena.location.Abilities;
import com.cardbound.arena.location.LocationAbility;
import com.cardbound.arena.location.LocationContext;
import com.cardbound.arena.location.LocationDef;
import com.cardbound.arena.location.Locations;
import com.cardbound.arena.client.LocationScenes;
import com.cardbound.arena.ArenaMatch.Fighter;
import com.cardbound.card.CardMeta;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * Everything below is OPTIONAL: the JSON files already add a location (rules + looks) and card data without any code.
 * This class shows what only Java can do: custom rules, a hand-drawn scene, a back that depends on the card.
 */
@Mod("mymod")
public final class MyMod {
    static final ResourceLocation THUNDER_PEAK = new ResourceLocation("mymod", "thunder_peak");

    public MyMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        bus.addListener(this::common);
        bus.addListener(this::client);
    }

    // ------------------------------------------------------------ server + client: the rules
    private void common(FMLCommonSetupEvent e) {
        e.enqueueWork(() -> Locations.register(LocationDef.builder(THUNDER_PEAK, "Thunder Peak")
                .description("Storm clouds roll over the summit.")
                .ability("Lightning",
                        "Attacks here deal 1 more damage. At the end of each battle lightning hits the card with the most HP for 2 damage.",
                        Abilities.all(List.of(Abilities.damageChange(1, 0), new LightningStrike())))
                .sceneTheme(5)                       // players without this addon see the ocean scene instead of a plain gradient
                .weight(1)
                .build()));
    }

    /** Custom rules: implement only the hooks you need. Must treat both players the same. */
    static final class LightningStrike implements LocationAbility {
        @Override
        public void afterAttacks(LocationContext ctx) {
            Fighter strongest = null;
            for (int side = 0; side < 2; side++)
                for (Fighter f : ctx.fighters(side))                       // living, revealed cards at this location
                    if (strongest == null || f.hp > strongest.hp) strongest = f;
            if (strongest != null) ctx.hurt(strongest, 2);                 // shows an orange "-2" on the card
        }
    }

    // ------------------------------------------------------------ client only: the looks
    private void client(FMLClientSetupEvent e) {
        e.enqueueWork(() -> {
            // A hand-drawn scene. (For simple scenes a JSON file in assets/<ns>/cardbound/locations/ needs no code at all.)
            LocationScenes.register(THUNDER_PEAK, (gg, x0, y0, x1, y1, time, seed) -> {
                gg.fillGradient(x0, y0, x1, y1, 0xFF14182B, 0xFF3C4668);
                boolean flash = ((long) (time / 6f) + seed) % 23 == 0;           // a flash now and then
                if (flash) gg.fill(x0, y0, x1, y1, 0x30FFFFFF);
            });

            // A card back that depends on the card (return null = "not mine"): all cards of this mod's namespace
            // that are foil get a golden back, the rest falls through to the JSON file's purple one.
            CardBacks.register(new ResourceLocation("mymod", "gold_foil"), 10, new CardBackProvider() {
                @Override
                public CardBackStyle styleFor(ItemStack card) {
                    ResourceLocation id = ForgeRegistries.ITEMS.getKey(card.getItem());
                    boolean mine = id != null && id.getNamespace().equals("mymod");
                    boolean foil = CardMeta.foil(card) > 0;
                    return mine && foil ? CardBacks.colored(0xFF5A4300, 0xFFE8B923, 0xFF9C7A12, 0xFFFFFFFF) : null;
                }

                @Override
                public boolean cacheable() { return false; }                              // looks at NBT, so do not cache per item
            });
        });
    }
}
