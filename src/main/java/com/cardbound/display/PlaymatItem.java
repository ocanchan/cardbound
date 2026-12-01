package com.cardbound.display;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import com.cardbound.storage.CardDyeable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The playmat as an item. Dyeable (one dye in a crafting grid sets its colour exactly, see CardDyeRecipe; a water cauldron washes it off), and the colour
 * goes onto the block when it is placed. The colour is stored the same way as on the deck box and binder: {@code display.color}.
 */
public class PlaymatItem extends BlockItem implements CardDyeable {
    public PlaymatItem(Block block, Properties props) { super(block, props); }

    @Override public int defaultColor() { return PlaymatBlock.DEFAULT_COLOR; }

    @Override
    protected boolean updateCustomBlockEntityTag(BlockPos pos, Level level, Player player, ItemStack stack, BlockState state) {
        boolean r = super.updateCustomBlockEntityTag(pos, level, player, stack, state);
        if (!level.isClientSide && hasCustomColor(stack) && level.getBlockEntity(pos) instanceof CardDisplayBlockEntity be) be.setColor(getColor(stack));
        return r;
    }
}
