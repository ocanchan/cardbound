package com.cardbound.display;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

/** The framework's own small easel that shows one card, tilted back. Sits on any block with a solid top; FACING is the side the card faces. */
public class CardStandBlock extends CardDisplayBlock {
    public CardStandBlock(BlockBehaviour.Properties p) { super(p); }

    @Override
    public List<Vec3> positions(BlockState s) {
        Direction f = s.getValue(FACING);
        return List.of(new Vec3(0.5 + f.getStepX() * 0.05, 0.5, 0.5 + f.getStepZ() * 0.05));
    }

    @Override public Direction front(BlockState s) { return s.getValue(FACING); }

    @Override public float cardTilt() { return 12f; }

    @Override
    protected VoxelShape shapeFor(BlockState s) {
        // written for a stand whose front is NORTH (like the model): the foot plate and the easel board behind the card
        Direction f = s.getValue(FACING);
        return Shapes.or(rotated(f, 5, 0, 5.5, 11, 1, 10.5), rotated(f, 5.5, 1, 7, 10.5, 12.75, 9.5));
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());   // the front faces the player
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (dir == Direction.DOWN && !canSurvive(state, level, pos)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }
}
