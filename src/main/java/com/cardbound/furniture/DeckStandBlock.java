package com.cardbound.furniture;

import com.cardbound.storage.DeckBoxItem;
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
 * The deck stand: a two-tier display that shows up to 4 deck boxes standing upright, two on the low front tier and two on the raised back tier.
 * Right-click it with a deck box to put the box on the stand (on the spot you click, or the first free one); right-click a box with an empty hand
 * to take it back, cards and all. The boxes are drawn with the deck box's own item model ({@code furniture.client.DeckStandRenderer}).
 */
public class DeckStandBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public DeckStandBlock(Properties props) {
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
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new DeckStandBlockEntity(pos, state); }

    /** Model-frame coordinates (0..1) of a point inside the block: the blockstate turns the north-facing model clockwise to the facing. */
    static float modelX(Direction facing, float hx, float hz) {
        return switch (facing) {
            case EAST -> hz;
            case SOUTH -> 1f - hx;
            case WEST -> 1f - hz;
            default -> hx;
        };
    }

    static float modelZ(Direction facing, float hx, float hz) {
        return switch (facing) {
            case EAST -> 1f - hx;
            case SOUTH -> 1f - hz;
            case WEST -> hx;
            default -> hz;
        };
    }

    /** The slot under a click: row 0 is the low front tier (model z below the middle), row 1 the raised back tier; two columns by model x. */
    static int slotAt(BlockState state, BlockPos pos, Vec3 hit) {
        Direction f = state.getValue(FACING);
        float hx = (float) (hit.x - pos.getX()), hz = (float) (hit.z - pos.getZ());
        int col = modelX(f, hx, hz) < 0.5f ? 0 : 1;
        int row = modelZ(f, hx, hz) < 0.5f ? 0 : 1;
        return row * 2 + col;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        // any face works: the slot is worked out from the point that was clicked
        if (!(level.getBlockEntity(pos) instanceof DeckStandBlockEntity be)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        int slot = slotAt(state, pos, hit.getLocation());
        if (held.getItem() instanceof DeckBoxItem) {
            int target = be.get(slot).isEmpty() ? slot : be.firstEmpty();
            if (target < 0) return InteractionResult.CONSUME;                                // full
            if (!level.isClientSide) {
                be.put(target, held);
                if (!player.getAbilities().instabuild) held.shrink(1);
                level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8f, 1.0f);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (held.isEmpty() && hand == InteractionHand.MAIN_HAND) {
            if (be.get(slot).isEmpty()) return InteractionResult.PASS;
            if (!level.isClientSide) {
                ItemStack out = be.take(slot);
                if (!player.getInventory().add(out)) player.drop(out, false);
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.8f, 1.2f);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof DeckStandBlockEntity be) be.dropContents(level, pos);
        super.onRemove(state, level, pos, newState, moved);
    }
}
