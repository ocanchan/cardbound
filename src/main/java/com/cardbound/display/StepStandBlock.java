package com.cardbound.display;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

/**
 * The stepped stone card stand: four steps rising away from the player, three cards on each (12 in all). Copy of the Buddycards card stand
 * that works with any card provider. FACING is the direction the player looked when placing it (the high side is that way).
 */
public class StepStandBlock extends CardDisplayBlock {
    public StepStandBlock(BlockBehaviour.Properties p) { super(p); }

    @Override public List<Vec3> positions(BlockState s) { return DisplayLayouts.STAND.get(s.getValue(FACING)); }

    @Override public Direction front(BlockState s) { return s.getValue(FACING).getOpposite(); }

    @Override
    protected VoxelShape shapeFor(BlockState s) {
        Direction f = s.getValue(FACING);
        return Shapes.or(rotated(f, 0, 0, 12, 16, 2, 16), rotated(f, 0, 0, 8, 16, 4, 12),
                rotated(f, 0, 0, 4, 16, 6, 8), rotated(f, 0, 0, 0, 16, 8, 4));
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection()); }
}
