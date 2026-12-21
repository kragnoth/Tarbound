package com.tarbound.network;

import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * How a Reliquary reaches a bound machine's tanks when no single face shows them all.
 *
 * <p>Most machines hand out a full view on the side-less ({@code null}) query, and that is used as is. Machines with
 * <b>no side-less fluid handler</b> (multiblocks that register tanks on particular faces of particular blocks) get
 * every distinct face handler of the block, joined.
 */
public final class MachineAccess {
    private MachineAccess() {}

    /** The machine's slots, when the side-less capability isn't the full view; else null (use the capability). */
    @Nullable
    public static ResourceHandler<ItemResource> items(@Nullable BlockEntity be) {
        return null;
    }

    /** The machine's tanks: the side-less handler, else every distinct face handler joined. Null if it has none. */
    @Nullable
    public static ResourceHandler<FluidResource> fluids(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        BlockEntity be = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
        ResourceHandler<FluidResource> all = level.getCapability(Capabilities.Fluid.BLOCK, pos, state, be, null);
        if (all != null && all.size() > 0) {
            return all;
        }
        List<ResourceHandler<FluidResource>> faces = new ArrayList<>();
        for (Direction d : Direction.values()) {
            ResourceHandler<FluidResource> h = level.getCapability(Capabilities.Fluid.BLOCK, pos, state, be, d);
            if (h == null || h.size() <= 0 || faces.stream().anyMatch(f -> f == h || f.equals(h) || sameTanks(f, h))) {
                continue;
            }
            faces.add(h);
        }
        if (faces.isEmpty()) {
            return all;
        }
        return faces.size() == 1 ? faces.get(0) : new CombinedResourceHandler<>(faces);
    }

    /** Two face handlers over the very same tanks (same fluids and amounts in the same order, something in them). */
    private static boolean sameTanks(ResourceHandler<FluidResource> a, ResourceHandler<FluidResource> b) {
        int n = a.size();
        if (n != b.size()) {
            return false;
        }
        boolean sawFluid = false;
        for (int i = 0; i < n; i++) {
            FluidResource fa = a.getResource(i);
            if (!fa.equals(b.getResource(i)) || a.getAmountAsLong(i) != b.getAmountAsLong(i)) {
                return false;
            }
            sawFluid |= !fa.isEmpty();
        }
        return sawFluid;
    }
}
