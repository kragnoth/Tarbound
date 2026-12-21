package com.tarbound.spirit;

import com.tarbound.block.ScryingFontBlockEntity;
import com.tarbound.util.OnCommit;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * The radio's item face for hoppers and pipes: one slot that only takes offerings, and only as many as
 * fit in the Spirit store. Nothing can be pulled out, and it doesn't open the pool to pipes.
 */
public final class OfferingSlot implements ResourceHandler<ItemResource> {
    private final ScryingFontBlockEntity font;
    private final OnCommit journal = new OnCommit();

    public OfferingSlot(ScryingFontBlockEntity font) {
        this.font = font;
    }

    @Override
    public int size() {
        return 1;
    }

    @Override
    public ItemResource getResource(int index) {
        return ItemResource.EMPTY;
    }

    @Override
    public long getAmountAsLong(int index) {
        return 0;
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        return 64;
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        return !resource.isEmpty() && Spirit.value(resource.toStack(1)) > 0;
    }

    @Override
    public int insert(int index, ItemResource resource, int amount, TransactionContext tx) {
        if (resource.isEmpty() || amount <= 0 || font.isRemoved()) {
            return 0;
        }
        // Room left after what this transaction already offered (fed in one go when it commits).
        int pending = (int) journal.claimed();
        int fits = font.feed(resource.toStack(pending + amount), true) - pending;
        if (fits <= 0) {
            return 0;
        }
        ItemStack offering = resource.toStack(fits);
        journal.add(tx, fits, () -> font.feed(offering, false));
        return fits;
    }

    @Override
    public int extract(int index, ItemResource resource, int amount, TransactionContext tx) {
        return 0;
    }
}
