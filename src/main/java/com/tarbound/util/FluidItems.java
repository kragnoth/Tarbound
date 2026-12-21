package com.tarbound.util;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Filling and emptying one fluid container (a bucket, a cask) against a handler, the container held in a scratch slot. */
public final class FluidItems {
    private FluidItems() {
    }

    /** @return the filled container, or EMPTY if nothing moved (then nothing changed) */
    public static ItemStack fill(ItemStack container, ResourceHandler<FluidResource> from) {
        return move(container, from, true);
    }

    /** @return the emptied container, or EMPTY if nothing moved (then nothing changed) */
    public static ItemStack empty(ItemStack container, ResourceHandler<FluidResource> to) {
        return move(container, to, false);
    }

    private static ItemStack move(ItemStack container, ResourceHandler<FluidResource> other, boolean fill) {
        if (container.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStacksResourceHandler slot = new ItemStacksResourceHandler(NonNullList.of(ItemStack.EMPTY, container.copyWithCount(1)));
        ResourceHandler<FluidResource> item = ItemAccess.forHandlerIndex(slot, 0).getCapability(Capabilities.Fluid.ITEM);
        if (item == null) {
            return ItemStack.EMPTY;
        }
        try (Transaction tx = Slots.open()) {
            var moved = fill
                    ? ResourceHandlerUtil.moveFirst(other, item, r -> true, Integer.MAX_VALUE, tx)
                    : ResourceHandlerUtil.moveFirst(item, other, r -> true, Integer.MAX_VALUE, tx);
            if (moved == null || moved.isEmpty()) {
                return ItemStack.EMPTY;
            }
            tx.commit();
        }
        return ItemUtil.getStack(slot, 0);
    }
}
