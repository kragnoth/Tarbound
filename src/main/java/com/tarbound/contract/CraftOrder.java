package com.tarbound.contract;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * A multi-step order: a few jobs (the sub-crafts, then the thing asked for) sharing one Shade, which holds
 * everything the order set aside and everything its sub-crafts make until the last job is done.
 *
 * @param output what was asked for (for the message when it's done), or empty for a fluid
 * @param fluid  the fluid asked for, or empty for an item
 * @param amount how many (items, or mB)
 */
public record CraftOrder(int id, BlockPos shadePos, @Nullable UUID requester, ItemStack output, FluidStack fluid, long amount,
        @Nullable UUID vesselEntity) {
    public CraftOrder(int id, BlockPos shadePos, @Nullable UUID requester, ItemStack output, FluidStack fluid, long amount) {
        this(id, shadePos, requester, output, fluid, amount, null);
    }

    /** What was asked for, for messages: the item's name, or the fluid's. */
    public net.minecraft.network.chat.Component name() {
        return fluid.isEmpty() ? output.getHoverName() : fluid.getHoverName();
    }

    public void save(ValueOutput tag) {
        tag.putInt("id", id);
        tag.putLong("shade", shadePos.asLong());
        tag.storeNullable("requester", net.minecraft.core.UUIDUtil.CODEC, requester);
        if (!output.isEmpty()) {
            tag.store("output", ItemStack.CODEC, output);
        }
        if (!fluid.isEmpty()) {
            tag.store("fluid", FluidStack.CODEC, fluid);
        }
        tag.putLong("amount", amount);
        tag.storeNullable("vessel_entity", net.minecraft.core.UUIDUtil.CODEC, vesselEntity); // a Steward holds this order, not a Shade at shadePos
    }

    public static CraftOrder load(ValueInput tag) {
        return new CraftOrder(tag.getIntOr("id", 0), BlockPos.of(tag.getLongOr("shade", 0L)),
                tag.read("requester", net.minecraft.core.UUIDUtil.CODEC).orElse(null),
                tag.read("output", ItemStack.CODEC).orElse(ItemStack.EMPTY), tag.read("fluid", FluidStack.CODEC).orElse(FluidStack.EMPTY),
                tag.getLongOr("amount", 0L), tag.read("vessel_entity", net.minecraft.core.UUIDUtil.CODEC).orElse(null));
    }
}
