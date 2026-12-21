package com.tarbound.block;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;

import com.tarbound.registry.ModBlockEntities;
import com.tarbound.registry.ModDataComponents;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/**
 * A Pitch Cask's 8 buckets. It keeps them when broken (they go into the dropped item) and gets them back when
 * placed. The fluid is synced to clients so a cask of tar can weep a little.
 */
public class PitchCaskBlockEntity extends net.minecraft.world.level.block.entity.BlockEntity {
    public static final int CAPACITY = 8000;

    private final net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler tank =
            new net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler(1, CAPACITY) {
        @Override
        protected void onContentsChanged(int index, FluidStack previousContents) {
            setChanged();
            if (level != null && !level.isClientSide()) {
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    };

    public PitchCaskBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PITCH_CASK.get(), pos, state);
    }

    public net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler tank() {
        return tank;
    }

    @Override
    protected void applyImplicitComponents(net.minecraft.core.component.DataComponentGetter input) {
        super.applyImplicitComponents(input);
        SimpleFluidContent content = input.get(ModDataComponents.CASK_FLUID.get());
        if (content != null) {
            FluidStack f = content.copy();
            tank.set(0, net.neoforged.neoforge.transfer.fluid.FluidResource.of(f), f.getAmount());
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!fluid().isEmpty()) {
            components.set(ModDataComponents.CASK_FLUID.get(), SimpleFluidContent.copyOf(fluid()));
        }
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("fluid");
    }

    /** What the cask holds. */
    public FluidStack fluid() {
        return net.neoforged.neoforge.transfer.fluid.FluidUtil.getStack(tank, 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!fluid().isEmpty()) {
            output.store("fluid", FluidStack.CODEC, fluid());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        FluidStack f = input.read("fluid", FluidStack.CODEC).orElse(FluidStack.EMPTY);
        tank.set(0, f.isEmpty() ? net.neoforged.neoforge.transfer.fluid.FluidResource.EMPTY : net.neoforged.neoforge.transfer.fluid.FluidResource.of(f), f.getAmount());
    }

    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
