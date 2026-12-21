package com.tarbound.block;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;

import com.tarbound.registry.ModBlockEntities;
import com.tarbound.registry.ModItems;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Holds the lectern's blank and freshly written contract between visits. */
public class ScribingLecternBlockEntity extends net.minecraft.world.level.block.entity.BlockEntity {
    private final ItemStacksResourceHandler pages = newPages(this);

    public ScribingLecternBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SCRIBING_LECTERN.get(), pos, state);
    }

    /** Slot 0 takes blank contracts; slot 1 is filled by writing, or by hand with a contract to generalize. */
    public static ItemStacksResourceHandler newPages(@Nullable BlockEntity owner) {
        return new ItemStacksResourceHandler(2) {
            @Override
            protected int getCapacity(int slot, ItemResource resource) {
                return slot == 1 ? 1 : 64;
            }

            @Override
            public boolean isValid(int slot, ItemResource resource) {
                ItemStack stack = resource.toStack(1);
                return slot == 0 ? stack.is(ModItems.BLANK_CONTRACT.get()) : stack.is(ModItems.SPIRIT_CONTRACT.get());
            }

            @Override
            protected void onContentsChanged(int slot, ItemStack previousContents) {
                if (owner != null) {
                    owner.setChanged();
                }
            }
        };
    }

    public ItemStacksResourceHandler pages() {
        return pages;
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < com.tarbound.util.Slots.slots(pages); i++) {
            ItemStack s = com.tarbound.util.Slots.stack(pages, i);
            if (!s.isEmpty()) {
                Block.popResource(level, pos, s.copy());
                com.tarbound.util.Slots.set(pages, i, ItemStack.EMPTY);
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        pages.serialize(output.child("pages"));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("pages").ifPresent(pages::deserialize);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            dropContents(level, pos);
        }
    }
}
