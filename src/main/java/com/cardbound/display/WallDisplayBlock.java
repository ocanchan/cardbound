package com.cardbound.display;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

/**
 * The wooden wall display: a flat panel (2 px thick) holding six cards in two rows of three. Copy of the Buddycards card display that works
 * with any card provider. FACING is the direction the player looked when placing it (the panel is on that side).
 */
public class WallDisplayBlock extends CardDisplayBlock {
    public WallDisplayBlock(BlockBehaviour.Properties p) { super(p); }

    @Override public List<Vec3> positions(BlockState s) { return DisplayLayouts.WALL.get(s.getValue(FACING)); }

    @Override public Direction front(BlockState s) { return s.getValue(FACING).getOpposite(); }

    @Override protected double heightWeight() { return 1; }

    @Override protected VoxelShape shapeFor(BlockState s) { return rotated(s.getValue(FACING), 0, 0, 0, 16, 16, 2); }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection()); }
}
