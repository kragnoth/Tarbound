package com.tarbound.block;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import com.tarbound.contract.ContractData;
import com.tarbound.network.BoundInventory;
import com.tarbound.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * What a Bottomless Seep offers its radio: the raw inputs of every contract on the radio's Reliquaries (those no
 * contract there makes), each shown as a vast stack it never runs out of. Worked out again at every network scan;
 * not saved.
 */
public class BottomlessSeepBlockEntity extends BlockEntity {
    /** How much of each raw item (and mB of each raw fluid) the seep shows: enough for any order, safe to add up. */
    public static final int ITEMS = 1_000_000;
    public static final int MB = 1_000_000_000;

    private List<ItemStack> items = List.of();
    private List<FluidStack> fluids = List.of();

    public BottomlessSeepBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BOTTOMLESS_SEEP.get(), pos, state);
    }

    /** Offers the raw inputs of the contracts on these machines' Reliquaries. */
    public void offerFor(Level level, List<BoundInventory> machines) {
        List<ContractData> contracts = new ArrayList<>();
        for (BoundInventory m : machines) {
            if (ReliquaryBlock.reliquaryFor(level, m.pos()) instanceof ReliquaryBlockEntity r) {
                for (ContractData c : r.contractSlots()) {
                    if (c != null) {
                        contracts.add(c);
                    }
                }
            }
        }
        Set<Item> made = new HashSet<>();
        Set<Fluid> madeFluids = new HashSet<>();
        for (ContractData c : contracts) {
            c.outputs().forEach(o -> made.add(o.getItem()));
            c.fluidOutputs().forEach(f -> madeFluids.add(f.getFluid()));
        }
        List<ItemStack> raw = new ArrayList<>();
        Set<Item> offered = new HashSet<>();
        List<FluidStack> rawFluids = new ArrayList<>();
        Set<Fluid> offeredFluids = new HashSet<>();
        for (ContractData c : contracts) {
            for (List<ItemStack> alts : c.inputs()) {
                if (alts.isEmpty() || alts.stream().anyMatch(a -> made.contains(a.getItem()))) {
                    continue; // something here makes it: that's crafted, not handed out
                }
                ItemStack first = alts.get(0);
                if (offered.add(first.getItem())) {
                    raw.add(first.copyWithCount(1));
                }
            }
            for (FluidStack f : c.fluidInputs()) {
                if (!madeFluids.contains(f.getFluid()) && offeredFluids.add(f.getFluid())) {
                    rawFluids.add(f.copyWithAmount(1));
                }
            }
        }
        items = List.copyOf(raw);
        fluids = List.copyOf(rawFluids);
    }

    /** Pipes and hoppers can pull every item a standing contract needs, without end; nothing goes in. */
    public ResourceHandler<ItemResource> items() {
        return new ResourceHandler<ItemResource>() {
            @Override
            public int size() {
                return Math.max(1, items.size());
            }

            @Override
            public ItemResource getResource(int index) {
                return index < items.size() ? ItemResource.of(items.get(index)) : ItemResource.EMPTY;
            }

            @Override
            public long getAmountAsLong(int index) {
                return index < items.size() ? ITEMS : 0;
            }

            @Override
            public long getCapacityAsLong(int index, ItemResource resource) {
                return ITEMS;
            }

            @Override
            public boolean isValid(int index, ItemResource resource) {
                return false;
            }

            @Override
            public int insert(int index, ItemResource resource, int amount, TransactionContext tx) {
                return 0;
            }

            @Override
            public int extract(int index, ItemResource resource, int amount, TransactionContext tx) {
                return index < items.size() && resource.matches(items.get(index)) ? Math.max(0, amount) : 0;
            }
        };
    }

    /** The same for the fluids its contracts need. */
    public ResourceHandler<FluidResource> fluids() {
        return new ResourceHandler<FluidResource>() {
            @Override
            public int size() {
                return Math.max(1, fluids.size());
            }

            @Override
            public FluidResource getResource(int index) {
                return index < fluids.size() ? FluidResource.of(fluids.get(index)) : FluidResource.EMPTY;
            }

            @Override
            public long getAmountAsLong(int index) {
                return index < fluids.size() ? MB : 0;
            }

            @Override
            public long getCapacityAsLong(int index, FluidResource resource) {
                return MB;
            }

            @Override
            public boolean isValid(int index, FluidResource resource) {
                return false;
            }

            @Override
            public int insert(int index, FluidResource resource, int amount, TransactionContext tx) {
                return 0;
            }

            @Override
            public int extract(int index, FluidResource resource, int amount, TransactionContext tx) {
                return index < fluids.size() && resource.matches(fluids.get(index)) ? Math.max(0, amount) : 0;
            }
        };
    }
}
