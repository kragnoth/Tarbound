package com.tarbound.compat.create;

import com.tarbound.contract.ContractData;
import com.tarbound.network.ItemKey;
import com.tarbound.network.MachineLoader;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.neoforged.bus.api.IEventBus;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** What Tarbound asks of Create. Names no Create type, so it's safe to load without it; see {@link CreateCompat}. */
public interface CreateHooks {
    boolean isCrafter(BlockState state);

    /** @return null if one operation went into the grid, else why not */
    @Nullable
    Component loadCrafters(Level level, BlockPos pos, ContractData contract, MachineLoader.Source source);

    /** As {@link #loadCrafters}, from a recipe viewer's "+" (the pattern's filled cells in order, no contract). */
    @Nullable
    Component fillCrafters(Level level, BlockPos pos, List<List<ItemStack>> cells, MachineLoader.Source source);

    /** The basin the mixer or press at {@code pos} works in, or null. */
    @Nullable
    BlockPos basinUnder(Level level, BlockPos pos);

    /** The gap a crushing wheel at {@code pos} grinds in, or null. */
    @Nullable
    BlockPos wheelGap(Level level, BlockPos pos);

    boolean isBurner(BlockState state);

    /** A Blaze Burner about to go out under a basin that needs its heat. */
    boolean wantsHeat(Level level, BlockPos pos);

    /** 200 ticks of heat for the burner at {@code pos}. */
    void heat(Level level, BlockPos pos);

    /** Registers what a Display Link can read from a radio. */
    void registerDisplays(IEventBus modBus);

    /** What came of bringing a station something to do: a part-way item or its part, a fresh item, or nothing and why. */
    record Assembled(boolean loaded, boolean started, @Nullable Component why) {
        public static final Assembled LOADED = new Assembled(true, false, null);
        public static final Assembled STARTED = new Assembled(true, true, null);

        public static Assembled refused(@Nullable Component why) {
            return new Assembled(false, false, why);
        }
    }

    /** Both contracts were written from the same sequenced assembly recipe. */
    boolean sameAssembly(Level level, ContractData a, ContractData b);

    /** The contract with what all the recipe's loops use up; itself if it's for anything else. */
    ContractData assemblyTotals(Level level, ContractData contract);

    /** An item part-way through a sequenced assembly. */
    boolean isHalfMade(ItemStack stack);

    /** Where the item lies that the machine at {@code pos} works on in a sequenced assembly, or null. */
    @Nullable
    BlockPos assemblySpot(Level level, BlockPos pos);

    /** The item there is being worked on for {@code contract}, or will be if a job is {@code running} to bring its part. */
    boolean assemblyStays(Level level, BlockPos pos, ContractData contract, boolean running);

    /** How many are part-way, in {@code stock} and on the stations. */
    long assemblyUnderway(Level level, List<BlockPos> stations, ContractData contract, Map<ItemKey, Long> stock);

    /** One load for one of the stations; {@code start} allows a fresh item. */
    Assembled assemble(Level level, List<BlockPos> stations, ContractData contract, MachineLoader.Source source, boolean start);

    /** Registers what a packager on a radio does with a package. */
    void registerPackages(IEventBus modBus);

    /** A block that works on what's in it, or sends it off: not a place to keep things. */
    boolean isMachine(BlockState state);

    boolean isCreativeCrate(ResourceHandler<ItemResource> handler);
}
