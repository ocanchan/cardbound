package com.cardbound.sets;

import com.cardbound.card.CardMeta;
import com.cardbound.carddef.CardCarriers;
import com.cardbound.carddef.CardDefinition;
import com.cardbound.carddef.CardDefinitions;
import com.cardbound.carddef.CardItem;
import com.cardbound.carddef.CardKind;
import com.cardbound.carddef.CarrierConfig;
import com.cardbound.pack.PackReveal;
import com.cardbound.pack.Packs;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

/**
 * A booster pack of one set. Right-click to open: 4 cards. Each card is rolled by rarity (common 60, uncommon 28, rare 10, epic 2) and the
 * last card of a pack is always at least uncommon. Every pack holds at least one foil card (more with a small chance each), and opening
 * it plays the pack opening animation ({@link PackReveal}).
 *
 * <p>Location cards: each pack has a 1 in {@value #LOCATION_ONE_IN} chance to hold one extra card, a location card of the pack's set. It is added on top of
 * the {@value #CARDS} cards (a 5 card pack), can be foil with the same small chance as any other card, but is never the guaranteed foil. The location is picked from every registered
 * {@link LocationCardItem} whose {@code def().set()} equals this pack's set, so an add-on gets it for free: register a {@code LocationCardItem} for
 * your set and your pack (built with the constructor below) drops it. Add-on sets without location cards open as before.
 *
 * <p>PUBLIC API for add-ons: {@code new BoosterPackItem("myset", () -> List.of(new BoosterPackItem.Entry(card, Rarity.RARE), ...), props)}
 * makes a pack of your own cards with the same opening rules, animation and foil. The pool is read when a pack is opened, so the
 * cards can be registered after the pack.
 */
public class BoosterPackItem extends Item {
    public static final int CARDS = 4;
    /** A pack holds one extra location card of its set with chance 1 in this number. */
    public static final int LOCATION_ONE_IN = 3;
    private static final int W_COMMON = 60, W_UNCOMMON = 28, W_RARE = 10, W_EPIC = 2;
    /** Chance (percent) that each card of a pack is foil ON TOP of the one foil every pack is guaranteed to hold. */
    private static final int FOIL_PERCENT = 5;

    /**
     * One card a pack can hold: its item and the rarity it is rolled at. {@code cardId} is only set for a definition-based card (the item is then
     * the {@code cardbound:card} carrier and the stack gets that CardId); an add-on with its own item per card uses the two-argument form.
     */
    public record Entry(Supplier<? extends Item> item, Rarity rarity, ResourceLocation cardId) {
        public Entry(Supplier<? extends Item> item, Rarity rarity) { this(item, rarity, null); }

        public static Entry ofDefinition(CardDefinition d) { return new Entry(CardCarriers.CARD, d.rarity(), d.id()); }

        ItemStack stack() { return cardId == null ? new ItemStack(item.get()) : CardItem.create(cardId, CardKind.UNIT); }
    }

    private final String set;
    private final Supplier<List<Entry>> pool;

    /** A pack of one of the framework's own sets. */
    public BoosterPackItem(String set) {
        this(set, () -> builtinPool(set), new Item.Properties().stacksTo(16));
    }

    /** The framework's own sets: the original per-card items, or (config {@code packsUseCarriers}) the definitions of the set when it has any. */
    private static List<Entry> builtinPool(String set) {
        if (CarrierConfig.PACKS_USE_CARRIERS.get()) {
            List<Entry> defs = definitionPool(set);
            if (!defs.isEmpty()) return defs;
        }
        return SetCards.of(set).stream().map(d -> new Entry(SetItems.CARDS.get(d.id()), d.rarity())).toList();
    }

    /** Every unit definition of a set, as pack entries (definition-based cards). */
    public static List<Entry> definitionPool(String set) {
        return CardDefinitions.ofSet(set, CardKind.UNIT).stream().map(Entry::ofDefinition).toList();
    }

    /** A pack of an add-on's set: {@code pool} lists the cards of the set (at least one). */
    public BoosterPackItem(String set, Supplier<List<Entry>> pool, Item.Properties props) {
        super(props);
        this.set = set;
        this.pool = pool;
    }

    public String set() { return set; }

    /** The set this pack stack opens. A subclass can read it from the stack (the generic booster does). */
    protected String packSet(ItemStack pack) { return set; }

    /** The set key this pack gives to things crafted with it (a set deck box), or "" if none. */
    public String themeSet(ItemStack pack) { return packSet(pack); }

    /** The cards a pack of this set can hold. */
    protected List<Entry> packPool(String set) { return pool.get(); }

    /** True if this pack's location card comes from location definitions (carriers) instead of the original location items. */
    protected boolean packUsesCarriers() { return CarrierConfig.PACKS_USE_CARRIERS.get(); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack pack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(pack);
        String openSet = packSet(pack);
        List<Entry> all = packPool(openSet);
        if (all.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.cardbound.booster.empty"), true);
            return InteractionResultHolder.fail(pack);
        }
        Random rng = new Random();
        List<ItemStack> cards = new ArrayList<>();
        for (int i = 0; i < CARDS; i++) {
            ItemStack card = roll(rng, i == CARDS - 1, all);
            if (rng.nextInt(100) < FOIL_PERCENT) CardMeta.setFoil(card, Packs.rollFoil(rng));
            cards.add(card);
        }
        Packs.rollStrength(cards, rng);                     // each pulled card gets its own hidden Showdown strength (not the location card)
        Packs.ensureFoil(cards, rng);                       // at least one foil in every pack (before the location card is added)
        ItemStack location = rng.nextInt(LOCATION_ONE_IN) == 0 ? rollLocation(rng, openSet) : ItemStack.EMPTY;
        if (!location.isEmpty()) {
            if (rng.nextInt(100) < FOIL_PERCENT) CardMeta.setFoil(location, Packs.rollFoil(rng));      // same chance as any card; never forced
            cards.add(location);
        }
        boolean foil = false;
        for (ItemStack card : cards) {
            foil |= CardMeta.foil(card) > 0;
            if (!player.getInventory().add(card.copy())) player.drop(card.copy(), false);
        }
        if (foil) player.displayClientMessage(Component.translatable("message.cardbound.booster.foil"), true);
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5f, 1.6f);
        if (player instanceof ServerPlayer sp) PackReveal.send(sp, cards);
        if (!player.getAbilities().instabuild) pack.shrink(1);
        return InteractionResultHolder.consume(pack);
    }

    /** Narrows the pool one card is rolled from. A normal pack uses all of it; the Mystery pack picks a set first (called once per card). */
    protected List<Entry> rollPool(Random rng, List<Entry> all) { return all; }

    /** Narrows the location pool the pack's location card is picked from (same idea as {@link #rollPool}). */
    protected List<ItemStack> narrowLocations(Random rng, List<ItemStack> locs) { return locs; }

    /** One card by rarity. {@code atLeastUncommon} lifts a common roll to uncommon (the last card of a pack). */
    private ItemStack roll(Random rng, boolean atLeastUncommon, List<Entry> all) {
        int total = W_COMMON + W_UNCOMMON + W_RARE + W_EPIC;
        int r = rng.nextInt(total);
        Rarity rolled = r < W_COMMON ? Rarity.COMMON : r < W_COMMON + W_UNCOMMON ? Rarity.UNCOMMON : r < total - W_EPIC ? Rarity.RARE : Rarity.EPIC;
        final Rarity want = atLeastUncommon && rolled == Rarity.COMMON ? Rarity.UNCOMMON : rolled;
        all = rollPool(rng, all);
        List<Entry> cands = all.stream().filter(e -> e.rarity() == want).toList();
        for (int step = 1; cands.isEmpty() && step < 4; step++) {          // none at this rarity: take the next rarity down, then anything
            Rarity lower = Rarity.values()[Math.max(0, want.ordinal() - step)];
            cands = all.stream().filter(e -> e.rarity() == lower).toList();
        }
        if (cands.isEmpty()) cands = all;
        return cands.get(rng.nextInt(cands.size())).stack();
    }

    /**
     * A random location card of this pack's set, or empty if the set has none. Looks at the location definitions of the set (when this pack uses
     * definition-based cards) and at every registered {@link LocationCardItem}, so add-ons are included.
     */
    private ItemStack rollLocation(Random rng, String openSet) {
        List<ItemStack> locs = locationPool(openSet);
        if (!locs.isEmpty()) locs = narrowLocations(rng, locs);
        return locs.isEmpty() ? ItemStack.EMPTY : locs.get(rng.nextInt(locs.size()));
    }

    /** The location cards a pack of this set can add (one of each). */
    protected List<ItemStack> locationPool(String openSet) {
        List<ItemStack> locs = new ArrayList<>();
        if (packUsesCarriers())
            for (CardDefinition d : CardDefinitions.ofSet(openSet, CardKind.LOCATION)) locs.add(CardItem.create(d));
        if (locs.isEmpty())
            for (Item item : net.minecraftforge.registries.ForgeRegistries.ITEMS)
                if (item instanceof LocationCardItem l && l.def().set().equals(openSet)) locs.add(new ItemStack(item));
        return locs;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.cardbound.booster.tip").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
