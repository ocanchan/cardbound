package com.cardbound.furniture;

import com.cardbound.storage.BinderItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/**
 * The binder lectern: a reading stand for ONE binder, lying open on its sloped panel with the real cards in the sleeves
 * ({@code furniture.client.BinderLecternRenderer}). Right-click with a binder to open it on the lectern; click the left or right half of the
 * book (empty hand) to turn the spread (right half = forward, as you read it); sneak + empty hand takes the binder back. Cosmetic: no
 * card can be taken out of a lectern binder; use the binder in your hand to change what is in it.
 */
public class BinderLecternBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty HAS_BINDER = BooleanProperty.create("has_binder");
    private static final VoxelShape SHAPE = Shapes.or(Block.box(1, 0, 1, 15, 2, 15), Block.box(5, 2, 5, 11, 12, 11), Block.box(0, 12, 0, 16, 16, 16));

    public BinderLecternBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HAS_BINDER, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, HAS_BINDER); }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());   // the lip faces the player
    }

    @Override public BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }
    @Override public BlockState mirror(BlockState s, Mirror m) { return s.rotate(m.getRotation(s.getValue(FACING))); }
    @Override public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) { return SHAPE; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new BinderLecternBlockEntity(pos, state); }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof BinderLecternBlockEntity be)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        if (!be.hasBinder()) {
            if (!(held.getItem() instanceof BinderItem)) return InteractionResult.PASS;
            if (!level.isClientSide) {
                be.put(held);
                level.setBlock(pos, state.setValue(HAS_BINDER, true), 3);
                if (!player.getAbilities().instabuild) held.shrink(1);
                level.playSound(null, pos, SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 0.9f, 1.0f);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (hand != InteractionHand.MAIN_HAND || !held.isEmpty()) return InteractionResult.PASS;
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                ItemStack out = be.take();
                level.setBlock(pos, state.setValue(HAS_BINDER, false), 3);
                if (!player.getInventory().add(out)) player.drop(out, false);
                level.playSound(null, pos, SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 0.9f, 0.8f);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            // the model's x runs from the reader's right to the reader's left, so the reader's right half (small model x) turns forward
            float mx = BinderShelfBlock.modelX(state.getValue(FACING), (float) (hit.getLocation().x - pos.getX()), (float) (hit.getLocation().z - pos.getZ()));
            int dir = mx < 0.5f ? 1 : -1;
            if (be.turnTo(be.spread() + dir)) {
                level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.9f, 0.9f + level.random.nextFloat() * 0.2f);
                player.displayClientMessage(Component.translatable("message.cardbound.lectern.spread", be.spread() + 1, be.spreads()), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof BinderLecternBlockEntity be) be.dropContents(level, pos);
        super.onRemove(state, level, pos, newState, moved);
    }
}
