package com.cardbound.slab.station;

import com.cardbound.slab.SlabItems;
import com.cardbound.slab.Slabs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/**
 * The Grading Station is a wooden table two blocks wide. The MAIN block (on the left, seen from the front) holds the block entity and carries the
 * machine: a raised slab with a recessed centering well and the progress readout. The EXTENSION block (on the right) is the output: the finished
 * slab is carried there and waits on its pad. Like a bed, the two halves go together: placing needs room for both and breaking either breaks both.
 * Right-click with a card: it is laid in the well and a green hologram sweeps back and forth over it while it is graded.
 * Finished slabs stack on the output pad; right-click the pad to take the top one. No screen.
 */
public class GradingStationBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** On while a card is being graded (the machine glows). */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** MAIN = the machine (owns the block entity), EXTENSION = the output table on its right (seen from the front). */
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    public enum Part implements StringRepresentable {
        MAIN("main"), EXTENSION("extension");
        private final String name;
        Part(String name) { this.name = name; }
        @Override public String getSerializedName() { return name; }
    }

    /** The machine side is 15 px tall (rim of the well), the output side 14 px (the pad). The hologram and the slab hover above, outside the hitbox. */
    private static final VoxelShape MAIN_SHAPE = Block.box(0, 0, 0, 16, 15, 16), EXT_SHAPE = Block.box(0, 0, 0, 16, 14, 16);

    public GradingStationBlock(BlockBehaviour.Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false).setValue(PART, Part.MAIN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, LIT, PART); }

    /** Where the extension goes: the player's right as they look at the front of the table. */
    public static Direction sideOf(Direction facing) { return facing.getCounterClockWise(); }

    /** The block that holds the block entity: the main part. */
    public static BlockPos mainPos(BlockState state, BlockPos pos) {
        return state.getValue(PART) == Part.MAIN ? pos : pos.relative(sideOf(state.getValue(FACING)).getOpposite());
    }

    /** The output block that belongs to a main block. */
    public static BlockPos extensionPos(BlockState main, BlockPos pos) { return pos.relative(sideOf(main.getValue(FACING))); }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction facing = c.getHorizontalDirection().getOpposite();
        BlockPos ext = c.getClickedPos().relative(sideOf(facing));
        Level level = c.getLevel();
        if (!level.getBlockState(ext).canBeReplaced(c) || !level.getWorldBorder().isWithinBounds(ext)) return null;   // needs room for the output table
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(extensionPos(state, pos), state.setValue(PART, Part.EXTENSION), 3);
    }

    /** Like a bed: if one half goes, the other goes too; and the halves share their facing and lit state. */
    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        Part part = state.getValue(PART);
        Direction toPartner = part == Part.MAIN ? sideOf(state.getValue(FACING)) : sideOf(state.getValue(FACING)).getOpposite();
        if (dir == toPartner) {
            if (neighbor.is(this) && neighbor.getValue(PART) != part && neighbor.getValue(FACING) == state.getValue(FACING)) {
                return state.setValue(LIT, neighbor.getValue(LIT));
            }
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }

    /** Breaking the output half in creative must not also drop the machine (the main half drops it in survival). */
    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(PART) == Part.EXTENSION) {
            BlockPos main = mainPos(state, pos);
            BlockState bs = level.getBlockState(main);
            if (bs.is(this) && bs.getValue(PART) == Part.MAIN) {
                level.setBlock(main, Blocks.AIR.defaultBlockState(), 35);
                level.levelEvent(player, 2001, main, Block.getId(bs));
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        if (s.getValue(PART) == Part.MAIN) return MAIN_SHAPE;
        // the slabs on the pad can be aimed at: about 1 px of height each
        if (g.getBlockEntity(mainPos(s, p)) instanceof GradingStationBlockEntity be && be.hasOutput())
            return Shapes.or(EXT_SHAPE, Block.box(3, 14, 3, 13, 14 + be.outputs().size(), 13));
        return EXT_SHAPE;
    }

    /** A half-table would be silly, and the block entity holds a card or a slab: pistons cannot move it. */
    @Override
    public PushReaction getPistonPushReaction(BlockState state) { return PushReaction.BLOCK; }

    @Override
    public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new GradingStationBlockEntity(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (state.getValue(PART) != Part.MAIN) return null;
        return createTickerHelper(type, SlabItems.STATION_BE.get(), GradingStationBlockEntity::tick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(mainPos(state, pos)) instanceof GradingStationBlockEntity be)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        boolean onPad = state.getValue(PART) == Part.EXTENSION;
        boolean handles = (onPad && be.hasOutput()) || Slabs.canGrade(held);
        if (!handles) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp) be.interact(sp, hand, onPad);
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof GradingStationBlockEntity be) {
            be.dropContents(level, pos);
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
