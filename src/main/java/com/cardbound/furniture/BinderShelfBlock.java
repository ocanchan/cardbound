package com.cardbound.furniture;

import com.cardbound.storage.BinderItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * The binder shelf: a cabinet open at the front that holds {@value BinderShelfBlockEntity#SLOTS} binders standing spine-out. Right-click the front
 * with a binder to put it on the shelf (in the slot you click, or the first free one); right-click a binder with an empty hand to take it
 * out, cards and all. The binders are drawn by the real binder item model ({@code furniture.client.BinderShelfRenderer}).
 */
public class BinderShelfBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public BinderShelfBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());   // the open front faces the player
    }

    @Override public BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }
    @Override public BlockState mirror(BlockState s, Mirror m) { return s.rotate(m.getRotation(s.getValue(FACING))); }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new BinderShelfBlockEntity(pos, state); }

    /**
     * The shelf slot (0..3) under a click, counted left to right as seen from the front. The model's x axis runs from the viewer's
     * right to the viewer's left when facing north, so {@link #modelX} turns a world point into model x first.
     */
    static int slotAt(BlockState state, BlockPos pos, Vec3 hit) {
        float x16 = modelX(state.getValue(FACING), (float) (hit.x - pos.getX()), (float) (hit.z - pos.getZ())) * 16f;
        int model = Mth.clamp((int) ((x16 - 1f) / 3.5f), 0, BinderShelfBlockEntity.SLOTS - 1);   // slot order of the model: x 2.75, 6.25, 9.75, 13.25
        return model;
    }

    /** Model x (0..1) of a point inside the block: the blockstate turns the north-facing model clockwise to the facing. */
    static float modelX(Direction facing, float hx, float hz) {
        return switch (facing) {
            case EAST -> hz;
            case SOUTH -> 1f - hx;
            case WEST -> 1f - hz;
            default -> hx;
        };
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hit.getDirection() != state.getValue(FACING)) return InteractionResult.PASS;     // only the open front
        if (!(level.getBlockEntity(pos) instanceof BinderShelfBlockEntity be)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        int slot = slotAt(state, pos, hit.getLocation());
        if (held.getItem() instanceof BinderItem) {
            int target = be.get(slot).isEmpty() ? slot : be.firstEmpty();
            if (target < 0) return InteractionResult.CONSUME;                                // full
            if (!level.isClientSide) {
                be.put(target, held);
                if (!player.getAbilities().instabuild) held.shrink(1);
                level.playSound(null, pos, SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 0.8f, 1.0f);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (held.isEmpty() && hand == InteractionHand.MAIN_HAND) {
            if (be.get(slot).isEmpty()) return InteractionResult.PASS;
            if (!level.isClientSide) {
                ItemStack out = be.take(slot);
                if (!player.getInventory().add(out)) player.drop(out, false);
                level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8f, 1.2f);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof BinderShelfBlockEntity be) be.dropContents(level, pos);
        super.onRemove(state, level, pos, newState, moved);
    }
}
