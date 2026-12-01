package com.cardbound.sets;

import com.cardbound.carddef.CardCarriers;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;

/** Remembers which set a placed {@code cardbound:set_booster_box} belongs to, and tells the client so it can pick the texture. */
public final class SetBoosterBoxBlockEntity extends BlockEntity {
    public static final ModelProperty<String> SET = new ModelProperty<>();

    private String set = "";

    public SetBoosterBoxBlockEntity(BlockPos pos, BlockState state) { super(CardCarriers.SET_BOX_ENTITY.get(), pos, state); }

    public String set() { return set; }

    public void setSet(String value) {
        set = value;
        setChanged();
        if (level != null) {
            if (level.isClientSide) requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString(SetBoosterBoxItem.SET_TAG, set);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        set = tag.getString(SetBoosterBoxItem.SET_TAG);
        if (level != null && level.isClientSide) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
        }
    }

    @Override public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }

    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override public ModelData getModelData() { return ModelData.builder().with(SET, set).build(); }
}
