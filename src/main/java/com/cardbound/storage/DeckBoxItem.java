package com.cardbound.storage;

import com.cardbound.carddef.CardDefRules;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Deck Box: 16 slots, takes any card from any provider (copies limited by {@link StorageConfig#DECK_COPY_LIMIT}).
 * Dyeable like leather armour; a water cauldron washes the dye off. Duels read it with {@link #readDeck}.
 */
public class DeckBoxItem extends Item implements CardDyeable {
    public static final int SLOTS = 16;
    /** Five location cards ride along with the deck, in slots 16..20 of the same saved list (a deck game with a location deck reads them with {@link #readLocations}). */
    public static final int LOCATION_SLOTS = 5;
    public static final int DEFAULT_COLOR = 0x2F7BE8;
    /** String tag naming the set whose design this box wears ({@code {DeckSet:"nether"}}); absent on the basic, dyeable box. Looks only: any card still fits. */
    public static final String SET_TAG = "DeckSet";

    public DeckBoxItem(Properties props) { super(props); }

    @Override public int defaultColor() { return DEFAULT_COLOR; }

    /** The set of a set deck box, or "" for the basic box. */
    public static String setOf(ItemStack stack) {
        CompoundTag t = stack.getTag();
        return t == null ? "" : t.getString(SET_TAG);
    }

    /** A new, empty deck box with this set's design. */
    public static ItemStack of(String set) {
        ItemStack s = new ItemStack(CardItems.DECK_BOX.get());
        s.getOrCreateTag().putString(SET_TAG, set);
        return s;
    }

    /** Set boxes have fixed art; only the basic box takes dye. */
    @Override public boolean canDye(ItemStack stack) { return setOf(stack).isEmpty(); }

    @Override public boolean hasCustomColor(ItemStack stack) { return canDye(stack) && CardDyeable.super.hasCustomColor(stack); }

    /** Basic box: the dye colour or blue. Set box: a colour made from the set key, seen only when no texture sheet exists for that set. */
    @Override
    public int getColor(ItemStack stack) {
        String set = setOf(stack);
        if (!set.isEmpty()) return DataBinderItem.colorOfSet(set);
        CompoundTag display = stack.getTagElement("display");
        return display != null && display.contains("color", Tag.TAG_ANY_NUMERIC) ? display.getInt("color") : DEFAULT_COLOR;
    }

    @Override
    public Component getName(ItemStack stack) {
        String set = setOf(stack);
        return set.isEmpty() ? super.getName(stack) : Component.translatable("item.cardbound.deck_box.named", CardDefRules.humanize(set));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack box = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            int locked = hand == InteractionHand.MAIN_HAND ? sp.getInventory().selected : -1;
            StorageRules rules = new StorageRules(2, 8, 1, "", StorageConfig.DECK_COPY_LIMIT.get(), locked, LOCATION_SLOTS);
            NetworkHooks.openScreen(sp, new SimpleMenuProvider((id, inv, p) -> new CardStorageMenu(StorageMenus.DECK_BOX.get(), id, inv,
                    new ItemBackedContainer(box, SLOTS + LOCATION_SLOTS, true, SLOTS), rules, this), box.getHoverName()), rules::write);
        }
        return InteractionResultHolder.sidedSuccess(box, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        String set = setOf(stack);
        tip.add((set.isEmpty() ? Component.translatable("item.cardbound.deck_box.tip")
                : Component.translatable("item.cardbound.deck_box.tip.set", CardDefRules.humanize(set))).withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("item.cardbound.deck_box.tip.craft").withStyle(ChatFormatting.DARK_GRAY));
        int n = readDeck(stack).size(), l = readLocations(stack).size();
        tip.add(Component.translatable("item.cardbound.deck_box.count", n, SLOTS).withStyle(n >= SLOTS ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        tip.add(Component.translatable("item.cardbound.deck_box.locations", l, LOCATION_SLOTS).withStyle(l >= LOCATION_SLOTS ? ChatFormatting.GREEN : ChatFormatting.GOLD));
    }

    /** The cards in a deck box, one entry per card (empty list if none). The location cards are not in it, see {@link #readLocations}. PUBLIC API, server or client. */
    public static List<ItemStack> readDeck(ItemStack box) {
        List<ItemStack> out = new ArrayList<>();
        CompoundTag tag = box.getTag();
        if (tag == null) return out;
        ListTag list = tag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            if (slotOf(c) >= SLOTS) continue;                                      // a location slot
            ItemStack st = ItemStack.of(c);
            for (int k = 0; k < st.getCount(); k++) { ItemStack one = st.copy(); one.setCount(1); out.add(one); }
        }
        return out;
    }

    /** The location cards in a deck box, in slot order, at most {@link #LOCATION_SLOTS} (empty list if none). PUBLIC API, server or client. */
    public static List<ItemStack> readLocations(ItemStack box) {
        ItemStack[] slots = new ItemStack[LOCATION_SLOTS];
        CompoundTag tag = box.getTag();
        if (tag != null) {
            ListTag list = tag.getList("Items", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag c = list.getCompound(i);
                int slot = slotOf(c) - SLOTS;
                if (slot < 0 || slot >= LOCATION_SLOTS) continue;
                ItemStack st = ItemStack.of(c);
                if (com.cardbound.card.CardIdentity.isLocation(st)) { st.setCount(1); slots[slot] = st; }
            }
        }
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : slots) if (s != null) out.add(s);
        return out;
    }

    private static int slotOf(CompoundTag c) { return (c.getByte("Slot") & 255) | (c.getShort("SlotHi") << 8); }
}
