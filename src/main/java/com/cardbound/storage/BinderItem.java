package com.cardbound.storage;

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

import java.util.List;
import java.util.function.Consumer;

/**
 * A Binder: 54 slots (stacks up to 64) for collecting cards. {@code cardbound:binder} takes any card; a set binder
 * ({@code setKey} = e.g. "base") only takes cards of that set, and the blank binder ({@code setKey} = {@link StorageRules#ANY_ITEM}) takes any item. PUBLIC API: an addon registers its own set binders with
 * {@code new BinderItem(props, "myset", 0x8B5A2B)}, and tints it on the client with {@code StorageClient.TINT} in a color handler.
 */
public class BinderItem extends Item implements CardDyeable {
    /** A page is a 3x3 grid of sleeves; two pages make an open spread. */
    public static final int SLEEVES_PER_PAGE = 9, MAX_PAGES = 60;
    public static final int DEFAULT_COLOR = 0x3A6EA5;

    private final String setKey;
    private final int defaultColor;
    private final int pages;      // 0 = the standard length from the config

    public BinderItem(Properties props) { this(props, "", DEFAULT_COLOR); }

    public BinderItem(Properties props, String setKey, int defaultColor) { this(props, setKey, defaultColor, 0); }

    /**
     * @param pages how many pages the binder has (9 sleeves each); 0 = the standard length from {@code cardbound-storage.toml} (10 pages). A binder for one
     *              set should have one page per 9 cards of the set: {@code pagesForCards(171)} = 19 pages.
     */
    public BinderItem(Properties props, String setKey, int defaultColor, int pages) {
        super(props);
        this.setKey = setKey;
        this.defaultColor = defaultColor;
        this.pages = pages;
    }

    /** Pages needed for a set of this many cards (9 sleeves a page). */
    public static int pagesForCards(int cards) { return Math.max(1, Math.min(MAX_PAGES, (cards + SLEEVES_PER_PAGE - 1) / SLEEVES_PER_PAGE)); }

    /** This binder's pages: its own length, but never fewer than the cards already inside need (so lowering a length never deletes cards). */
    public int pages(ItemStack stack) {
        int p = pages > 0 ? pages : StorageConfig.BINDER_PAGES.get();
        p = Math.max(p, (ItemBackedContainer.slotsNeeded(stack) + SLEEVES_PER_PAGE - 1) / SLEEVES_PER_PAGE);
        return Math.max(1, Math.min(MAX_PAGES, p));
    }

    public String setKey() { return setKey; }

    /** The set key of THIS stack: "" takes any card, {@link StorageRules#ANY_ITEM} any item, anything else only that set. A subclass can read it from the stack (the data binder does). */
    protected String setKeyOf(ItemStack stack) { return setKey; }

    @Override public int defaultColor() { return defaultColor; }

    @Override
    public int getColor(ItemStack stack) {
        CompoundTag display = stack.getTagElement("display");
        return display != null && display.contains("color", Tag.TAG_ANY_NUMERIC) ? display.getInt("color") : defaultColor;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack binder = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            int locked = hand == InteractionHand.MAIN_HAND ? sp.getInventory().selected : -1;
            int n = pages(binder);
            StorageRules rules = new StorageRules(n, SLEEVES_PER_PAGE, 64, setKeyOf(binder), 0, locked);
            NetworkHooks.openScreen(sp, new SimpleMenuProvider((id, inv, p) -> new CardStorageMenu(StorageMenus.BINDER.get(), id, inv,
                    new ItemBackedContainer(binder, n * SLEEVES_PER_PAGE, false), rules, this), binder.getHoverName()), rules::write);
        }
        return InteractionResultHolder.sidedSuccess(binder, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        String key = setKeyOf(stack);
        boolean any = StorageRules.ANY_ITEM.equals(key);
        tip.add(any ? Component.translatable("item.cardbound.binder.tip.any").withStyle(ChatFormatting.GRAY)
                : key.isEmpty() ? Component.translatable("item.cardbound.binder.tip").withStyle(ChatFormatting.GRAY)
                : Component.translatable("item.cardbound.binder.tip.set", key).withStyle(ChatFormatting.GRAY));
        int n = 0;
        if (stack.getTag() != null) {
            ListTag list = stack.getTag().getList("Items", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) n += ItemStack.of(list.getCompound(i)).getCount();
        }
        tip.add(Component.translatable(any ? "item.cardbound.binder.count.items" : "item.cardbound.binder.count", n).withStyle(ChatFormatting.DARK_GRAY));
    }
    /** Held like a book being read: both arms come up in front of the chest (the two handed crossbow hold). The item model's thirdperson display is set to match. */
    @Override
    public void initializeClient(Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(new net.minecraftforge.client.extensions.common.IClientItemExtensions() {
            @Override
            public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity entity, InteractionHand hand, ItemStack stack) {
                return net.minecraft.client.model.HumanoidModel.ArmPose.CROSSBOW_HOLD;
            }
        });
    }
}
