package com.cardbound.sets;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import com.cardbound.carddef.CardCarriers;

import javax.annotation.Nullable;

/** A booster box of ANY set that has card definitions: one block for all of them, the set is kept in the item tag and the block entity. */
public final class SetBoosterBoxBlock extends BoosterBoxBlock implements EntityBlock {
    public SetBoosterBoxBlock(Properties props) { super(() -> CardCarriers.BOOSTER.get(), props); }

    private static String setOf(@Nullable BlockEntity be) { return be instanceof SetBoosterBoxBlockEntity box ? box.set() : ""; }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new SetBoosterBoxBlockEntity(pos, state); }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (level.getBlockEntity(pos) instanceof SetBoosterBoxBlockEntity box) box.setSet(SetBoosterBoxItem.setOf(stack));
    }

    @Override
    protected ItemStack packStack(@Nullable BlockEntity be, int count) {
        ItemStack s = DataBoosterItem.of(setOf(be));
        s.setCount(count);
        return s;
    }

    @Override protected ItemStack sealedStack(@Nullable BlockEntity be) { return SetBoosterBoxItem.of(setOf(be)); }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
        return sealedStack(level.getBlockEntity(pos));
    }
}
