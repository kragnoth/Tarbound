package com.tarbound.compat.create.linked;

import com.simibubi.create.content.kinetics.crusher.CrushingWheelBlock;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlock;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinOperatingBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.tarbound.compat.create.CreateHooks;
import com.tarbound.contract.ContractData;
import com.tarbound.network.ItemKey;
import com.tarbound.network.MachineLoader;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;

/** Built against Create's own classes; only {@link com.tarbound.compat.create.CreateCompat} loads it, by name. */
public final class LinkedCreate implements CreateHooks {
    @Override
    @Nullable
    public BlockPos basinUnder(Level level, BlockPos pos) {
        BlockPos below = pos.below(2);
        return level.isLoaded(below) && level.getBlockEntity(pos) instanceof BasinOperatingBlockEntity
                && level.getBlockEntity(below) instanceof BasinBlockEntity ? below : null;
    }

    @Override
    @Nullable
    public BlockPos wheelGap(Level level, BlockPos pos) {
        BlockState wheel = level.getBlockState(pos);
        if (!(wheel.getBlock() instanceof CrushingWheelBlock)) {
            return null;
        }
        BlockPos gap = null;
        for (Direction d : Direction.values()) {
            BlockPos p = pos.relative(d);
            if (d.getAxis() == wheel.getValue(CrushingWheelBlock.AXIS) || !level.isLoaded(p)
                    || !(level.getBlockState(p).getBlock() instanceof CrushingWheelControllerBlock)) {
                continue;
            }
            if (level.getBlockState(p).getValue(CrushingWheelControllerBlock.VALID)) {
                return p;
            }
            gap = gap == null ? p : gap;
        }
        return gap;
    }

    @Override
    public boolean isBurner(BlockState state) {
        return state.getBlock() instanceof BlazeBurnerBlock && state.getValue(BlazeBurnerBlock.HEAT_LEVEL) != BlazeBurnerBlock.HeatLevel.NONE;
    }

    @Override
    public boolean wantsHeat(Level level, BlockPos pos) {
        return BurnerFire.wanted(level, pos);
    }

    @Override
    public void heat(Level level, BlockPos pos) {
        BurnerFire.kindle(level, pos);
    }

    @Override
    public void registerDisplays(IEventBus modBus) {
        RadioDisplays.register(modBus);
    }

    @Override
    public boolean sameAssembly(Level level, ContractData a, ContractData b) {
        var recipe = AssemblyLine.recipeFor(level, a);
        return recipe != null && recipe == AssemblyLine.recipeFor(level, b);
    }

    @Override
    public ContractData assemblyTotals(Level level, ContractData contract) {
        return AssemblyLine.totals(level, contract);
    }

    @Override
    public boolean isHalfMade(ItemStack stack) {
        return AssemblyLine.isHalfMade(stack);
    }

    @Override
    @Nullable
    public BlockPos assemblySpot(Level level, BlockPos pos) {
        return AssemblyLine.spot(level, pos);
    }

    @Override
    public boolean assemblyStays(Level level, BlockPos pos, ContractData contract, boolean running) {
        return AssemblyLine.stays(level, pos, contract, running);
    }

    @Override
    public long assemblyUnderway(Level level, List<BlockPos> stations, ContractData contract, Map<ItemKey, Long> stock) {
        return AssemblyLine.underway(level, stations, contract, stock);
    }

    @Override
    public Assembled assemble(Level level, List<BlockPos> stations, ContractData contract, MachineLoader.Source source, boolean start) {
        return AssemblyLine.assemble(level, stations, contract, source, start);
    }

    @Override
    public void registerPackages(IEventBus modBus) {
        RadioPackages.register(modBus);
    }
}
