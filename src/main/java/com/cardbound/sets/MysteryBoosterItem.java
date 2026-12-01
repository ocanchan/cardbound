package com.cardbound.sets;

import com.cardbound.card.CardProviders;
import com.cardbound.carddef.CardDefinition;
import com.cardbound.carddef.CardDefinitions;
import com.cardbound.carddef.CardItem;
import com.cardbound.carddef.CardKind;
import com.cardbound.carddef.CarrierConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Random;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code cardbound:mystery_booster}: a booster whose cards come from EVERY set, add-ons included. The opening rules are those of
 * {@link BoosterPackItem} (rarity first, then any card of that rarity, so larger sets show up more often). Nothing has to register with it:
 * the pool is collected when a pack is opened from
 * <ol>
 * <li>the pool of every registered {@link BoosterPackItem} (the built-in sets and Java add-ons),</li>
 * <li>every unit card definition (data-only add-ons), and</li>
 * <li>every other item a card provider recognises as a card (add-on cards without such a pack, other mods' cards).</li>
 * </ol>
 * Each card id is counted once. Location cards work the same way, across all sets.
 *
 * <p>Every card (and the location card) is rolled SET FIRST: one set is picked with equal chance among all sets, then the usual rarity roll runs
 * inside that set. A huge add-on (1000 cards) therefore gets the same share of a Mystery pack as a 30-card set instead of drowning it out.
 */
public final class MysteryBoosterItem extends BoosterPackItem {
    /** The set of every entry / location stack of the pool built by the last {@code packPool} / {@code locationPool} call (server thread only). */
    private final Map<Object, String> setOf = new IdentityHashMap<>();

    public MysteryBoosterItem(Item.Properties props) {
        super("", () -> List.of(), props);
    }

    @Override
    protected List<Entry> packPool(String ignored) {
        Map<ResourceLocation, Entry> out = new LinkedHashMap<>();
        setOf.clear();
        for (Item item : ForgeRegistries.ITEMS) {
            if (!(item instanceof BoosterPackItem p) || item instanceof MysteryBoosterItem || item instanceof DataBoosterItem) continue;
            for (Entry e : p.packPool(p.set())) {
                ResourceLocation id = e.cardId() != null ? e.cardId() : ForgeRegistries.ITEMS.getKey(e.item().get());
                if (out.putIfAbsent(id, e) == null) setOf.put(e, p.set());
            }
        }
        boolean carriers = CarrierConfig.PACKS_USE_CARRIERS.get();
        for (CardDefinition d : CardDefinitions.all()) {
            if (d.kind() != CardKind.UNIT || out.containsKey(d.id())) continue;
            // a definition that mirrors an original card item gives that item (found below), unless the config asks for carriers
            if (!carriers && isCardItem(ForgeRegistries.ITEMS.getValue(d.id()), d.id())) continue;
            Entry de = Entry.ofDefinition(d);
            out.put(d.id(), de);
            setOf.put(de, d.set());
        }
        for (Item item : ForgeRegistries.ITEMS) {
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
            if (out.containsKey(id) || !isCardItem(item, id)) continue;
            Rarity r = new ItemStack(item).getRarity();
            if (r.ordinal() > Rarity.EPIC.ordinal()) r = Rarity.EPIC;      // a mod's own rarity counts as the highest
            Entry ce = new Entry(() -> item, r);
            out.put(id, ce);
            String key = CardProviders.setKey(new ItemStack(item));
            setOf.put(ce, key.isEmpty() ? id.getNamespace() : key);   // no set key: the mod it comes from counts as its set
        }
        return new ArrayList<>(out.values());
    }

    /** True if the registered item {@code id} is by itself a unit card (not a carrier, not a location). */
    private static boolean isCardItem(@Nullable Item item, ResourceLocation id) {
        if (item == null || !id.equals(ForgeRegistries.ITEMS.getKey(item))) return false;   // getValue returns air for unknown ids
        if (item instanceof CardItem || item instanceof LocationCardItem || CardProviders.findItem(item) == null) return false;
        return CardProviders.isCard(new ItemStack(item));
    }

    @Override
    protected List<ItemStack> locationPool(String ignored) {
        boolean carriers = CarrierConfig.PACKS_USE_CARRIERS.get();
        Map<ResourceLocation, ItemStack> out = new LinkedHashMap<>();
        for (Item item : ForgeRegistries.ITEMS)
            if (item instanceof LocationCardItem l) {
                ItemStack st = new ItemStack(item);
                out.put(ForgeRegistries.ITEMS.getKey(item), st);
                setOf.put(st, l.def().set());
            }
        for (CardDefinition d : CardDefinitions.all())
            if (d.kind() == CardKind.LOCATION && (carriers || !out.containsKey(d.id()))) {
                ItemStack st = CardItem.create(d);
                out.put(d.id(), st);
                setOf.put(st, d.set());
            }
        return new ArrayList<>(out.values());
    }

    /** Picks one set (equal chance each) and keeps only that set's cards. */
    @Override
    protected List<Entry> rollPool(Random rng, List<Entry> all) {
        return ofRandomSet(rng, all);
    }

    @Override
    protected List<ItemStack> narrowLocations(Random rng, List<ItemStack> locs) {
        return ofRandomSet(rng, locs);
    }

    private <T> List<T> ofRandomSet(Random rng, List<T> all) {
        Map<String, List<T>> bySet = new LinkedHashMap<>();
        for (T t : all) bySet.computeIfAbsent(setOf.getOrDefault(t, ""), k -> new ArrayList<>()).add(t);
        if (bySet.size() <= 1) return all;
        List<List<T>> groups = new ArrayList<>(bySet.values());
        return groups.get(rng.nextInt(groups.size()));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.cardbound.mystery_booster.tip").withStyle(ChatFormatting.LIGHT_PURPLE));
        super.appendHoverText(stack, level, tip, flag);
    }
}
