package com.cardbound.sets;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Supplier;

/**
 * A booster display box of one set, with a lid. A new box is placed <b>closed</b> and holds {@link #PACKS_PER_BOX} packs (3 stacks of 3, lying flat).
 * Right-click a closed box to open the lid; after that every right-click takes one pack (the top pack of a stack, like cake: the spot empties and
 * the pack beneath shows). Taking the last pack removes the block. The lid stays open.
 *
 * <p>Breaking a closed, full box drops the box item (so it can be moved or kept sealed); breaking an opened box drops the packs still inside.
 *
 * <p>PUBLIC API for add-ons: {@code new BoosterBoxBlock(() -> myPackItem.get(), props)}, a {@code BlockItem}, a blockstate with {@code facing}
 * (north/east/south/west), {@code open} (true/false) and {@code packs} (1..9) and a loot table that drops the box item. Generate the models and the
 * blockstate with {@code tools/make_booster_box_models.py} (see {@code docs/ADDON_GUIDE.md}).
 */
public class BoosterBoxBlock extends Block {
    public static final int PACKS_PER_BOX = 9;

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** False = the lid lies closed over the packs (how a new box is placed); true = the banner stands up at the back. */
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    /** How many packs are left (1..9). The last pack removes the block. */
    public static final IntegerProperty PACKS = IntegerProperty.create("packs", 1, PACKS_PER_BOX);

    // Shapes for a box facing north (front toward -z), in 1/16 blocks: {x0, z0, x1, z1, y0, y1}. Rotated for the other facings.
    private static final double[][] CLOSED = { {1, 2, 15, 14, 0, 8} };
    private static final double[][] OPENED = { {1, 2, 15, 14, 0, 7}, {1, 13, 15, 14, 7, 16} };
    private static final VoxelShape[] SHAPE_CLOSED = new VoxelShape[4];
    private static final VoxelShape[] SHAPE_OPEN = new VoxelShape[4];
    static {
        for (int turn = 0; turn < 4; turn++) {
            SHAPE_CLOSED[turn] = shape(CLOSED, turn);
            SHAPE_OPEN[turn] = shape(OPENED, turn);
        }
    }

    /** Turns the boxes clockwise (seen from above) by {@code turn} quarter turns: north 0, east 1, south 2, west 3. */
    private static VoxelShape shape(double[][] boxes, int turn) {
        VoxelShape out = Shapes.empty();
        for (double[] b : boxes) {
            double x0 = b[0], z0 = b[1], x1 = b[2], z1 = b[3];
            for (int i = 0; i < turn; i++) {
                double nx0 = 16 - z1, nx1 = 16 - z0, nz0 = x0, nz1 = x1;   // (x, z) -> (16 - z, x)
                x0 = nx0; x1 = nx1; z0 = nz0; z1 = nz1;
            }
            out = Shapes.or(out, Block.box(x0, b[4], z0, x1, b[5], z1));
        }
        return out;
    }

    private static int turnOf(Direction d) {
        return switch (d) { case EAST -> 1; case SOUTH -> 2; case WEST -> 3; default -> 0; };
    }

    private final Supplier<? extends Item> pack;

    /** A box of one of the framework's own sets. */
    public BoosterBoxBlock(String set, Properties props) {
        this(() -> SetItems.PACKS.get(set).get(), props);
    }

    /** A box of any pack item: {@code pack} is the pack it holds. */
    public BoosterBoxBlock(Supplier<? extends Item> pack, Properties props) {
        super(props);
        this.pack = pack;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false).setValue(PACKS, PACKS_PER_BOX));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, OPEN, PACKS); }

    @Override
    public VoxelShape getShape(BlockState st, BlockGetter lv, BlockPos pos, CollisionContext ctx) {
        int turn = turnOf(st.getValue(FACING));
        return st.getValue(OPEN) ? SHAPE_OPEN[turn] : SHAPE_CLOSED[turn];
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()).setValue(OPEN, false).setValue(PACKS, PACKS_PER_BOX);
    }

    @Override
    public InteractionResult use(BlockState st, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.getItemInHand(hand).is(asItem())) return InteractionResult.PASS;   // let a box item in hand be placed next to this one
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!st.getValue(OPEN)) {
            level.setBlock(pos, st.setValue(OPEN, true), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.7f, 1.2f);
            return InteractionResult.CONSUME;
        }
        ItemStack one = packStack(level.getBlockEntity(pos), 1);
        if (!player.getInventory().add(one)) player.drop(one, false);
        int n = st.getValue(PACKS);
        if (n <= 1) level.removeBlock(pos, false); else level.setBlock(pos, st.setValue(PACKS, n - 1), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6f, 1.2f);
        return InteractionResult.CONSUME;
    }

    /** A sealed full box drops itself; an opened box drops the packs still inside. */
    @Override
    public List<ItemStack> getDrops(BlockState st, LootParams.Builder params) {
        BlockEntity be = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (!st.getValue(OPEN) && st.getValue(PACKS) == PACKS_PER_BOX) return List.of(sealedStack(be));
        return List.of(packStack(be, st.getValue(PACKS)));
    }

    /** The packs this box gives. {@code be} is the block entity, if the box has one. */
    protected ItemStack packStack(@Nullable BlockEntity be, int count) { return new ItemStack(pack.get(), count); }

    /** The item a sealed box drops. */
    protected ItemStack sealedStack(@Nullable BlockEntity be) { return new ItemStack(asItem()); }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("block.cardbound.booster_box.tip", PACKS_PER_BOX).withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
