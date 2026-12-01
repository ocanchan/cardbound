package com.cardbound.slab;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

/** A graded card in a slab. All data is in the stack's NBT, see {@link Slabs}. Drawn by the client's SlabRenderer. */
public class SlabItem extends Item {
    public SlabItem(Properties p) { super(p); }

    @Override
    public Component getName(ItemStack s) {
        ItemStack card = Slabs.card(s);
        if (card.isEmpty()) return super.getName(s);
        return card.getHoverName();
    }

    @Override
    public Rarity getRarity(ItemStack s) {
        ItemStack card = Slabs.card(s);
        return card.isEmpty() ? Rarity.COMMON : card.getRarity();
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        int g = Slabs.grade(s);
        if (g == 0) return;
        tip.add(Component.literal(SlabGrade.name(g)).withStyle(ChatFormatting.WHITE));
        long cert = Slabs.cert(s);
        if (cert > 0) tip.add(Component.translatable("tooltip.cardbound.slab.cert", String.valueOf(cert)).withStyle(ChatFormatting.GRAY));
        if (SlabConfig.ALLOW_CRACK.get()) tip.add(Component.translatable("tooltip.cardbound.slab.crack").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** Sneak + right-click cracks the case: you get the card back and the slab is gone. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack slab = player.getItemInHand(hand);
        if (!player.isShiftKeyDown() || !SlabConfig.ALLOW_CRACK.get()) return InteractionResultHolder.pass(slab);
        ItemStack card = Slabs.crack(slab);
        if (card.isEmpty()) return InteractionResultHolder.pass(slab);
        if (!level.isClientSide) {
            slab.shrink(1);
            if (!player.getInventory().add(card)) player.drop(card, false);
            level.playSound(null, player.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.8f, 1.1f);
            player.displayClientMessage(Component.translatable("message.cardbound.slab.cracked"), true);
        }
        return InteractionResultHolder.sidedSuccess(slab, level.isClientSide);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer renderer;

            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new com.cardbound.slab.client.SlabRenderer();
                return renderer;
            }
        });
    }
}
