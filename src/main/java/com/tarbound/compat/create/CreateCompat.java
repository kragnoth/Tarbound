package com.tarbound.compat.create;

import com.tarbound.Tarbound;
import com.tarbound.config.TarboundConfig;
import com.tarbound.contract.ContractData;
import com.tarbound.network.ItemKey;
import com.tarbound.network.MachineLoader;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * The one door to Create: the only place that asks whether it's installed, and where the {@code create} config section is
 * read. Everything that names a Create class lives in {@code compat.create.linked} and is only loaded from here, so without
 * Create (or built without a Create jar) all of this answers "no" and Tarbound treats Create's blocks like any others.
 *
 * <p>A Create that doesn't have what Tarbound was built against switches the support off with one log line, no crash.
 */
public final class CreateCompat {
    private static final String LINKED = "com.tarbound.compat.create.linked.LinkedCreate";
    private static final boolean LOADED = ModList.get().isLoaded("create");
    @Nullable
    private static CreateHooks hooks = LOADED ? link() : null;

    private CreateCompat() {}

    /** Create is installed. */
    public static boolean loaded() {
        return LOADED;
    }

    @Nullable
    private static CreateHooks link() {
        try {
            return (CreateHooks) Class.forName(LINKED).getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException | LinkageError e) {
            Tarbound.LOGGER.warn("Tarbound: no support for this Create; its machines work through plain item and fluid access ({})", e.toString());
            return null;
        }
    }

    private static <T> T ask(Function<CreateHooks, T> question, T otherwise) {
        CreateHooks h = hooks;
        if (h == null) {
            return otherwise;
        }
        try {
            return question.apply(h);
        } catch (LinkageError e) {
            hooks = null;
            Tarbound.LOGGER.error("Tarbound: this Create isn't the one its support was built for; switching that support off", e);
            return otherwise;
        }
    }

    // ------------------------------------------------------------------------------------------ mechanical crafters

    /** A Mechanical Crafter that Tarbound loads as part of its grid ({@code create.mechanicalCrafters}). */
    public static boolean isCrafter(BlockState state) {
        return hooks != null && TarboundConfig.SERVER.createSupport.get() && TarboundConfig.SERVER.createCrafters.get()
                && ask(h -> h.isCrafter(state), false);
    }

    /** Loads one operation of {@code contract} into the crafter grid at {@code pos}. @return null if it went in, else why not */
    @Nullable
    public static Component loadCrafters(Level level, BlockPos pos, ContractData contract, MachineLoader.Source source) {
        return ask(h -> h.loadCrafters(level, pos, contract, source), Component.translatable("gui.tarbound.crafter.no_create"));
    }

    /** The same from a recipe viewer's "+": the pattern's filled cells in order. */
    @Nullable
    public static Component fillCrafters(Level level, BlockPos pos, List<List<ItemStack>> cells, MachineLoader.Source source) {
        return ask(h -> h.fillCrafters(level, pos, cells, source), Component.translatable("gui.tarbound.crafter.no_create"));
    }

    // ------------------------------------------------------------------------------------------ mixers and presses

    /** The basin a mixer or press at {@code pos} works in ({@code create.basinMachines}), or null. */
    @Nullable
    public static BlockPos basinUnder(Level level, BlockPos pos) {
        return hooks != null && TarboundConfig.SERVER.createSupport.get() && TarboundConfig.SERVER.createBasins.get()
                ? ask(h -> h.basinUnder(level, pos), null) : null;
    }

    // ------------------------------------------------------------------------------------------ crushing wheels

    /** The gap a crushing wheel at {@code pos} grinds in with its partner ({@code create.crushingWheels}), or null. */
    @Nullable
    private static BlockPos wheelGap(Level level, BlockPos pos) {
        return hooks != null && TarboundConfig.SERVER.createSupport.get() && TarboundConfig.SERVER.createWheels.get()
                ? ask(h -> h.wheelGap(level, pos), null) : null;
    }

    /** Where a machine with nothing in its own block does its work: the basin under a mixer or press, the gap between wheels. */
    @Nullable
    public static BlockPos worksAt(Level level, BlockPos pos) {
        BlockPos basin = basinUnder(level, pos);
        return basin != null ? basin : wheelGap(level, pos);
    }

    // ------------------------------------------------------------------------------------------ blaze burners

    /** A Blaze Burner with a blaze in it, which a Reliquary's spirit can heat ({@code create.blazeBurners}). */
    public static boolean isBurner(BlockState state) {
        return hooks != null && TarboundConfig.SERVER.createSupport.get() && TarboundConfig.SERVER.createBurners.get()
                && ask(h -> h.isBurner(state), false);
    }

    /** A burner about to go out under a basin that needs its heat. */
    public static boolean wantsHeat(Level level, BlockPos pos) {
        return isBurner(level.getBlockState(pos)) && ask(h -> h.wantsHeat(level, pos), false);
    }

    /** 200 ticks of heat, already paid for. */
    public static void heat(Level level, BlockPos pos) {
        ask(h -> {
            h.heat(level, pos);
            return null;
        }, null);
    }

    // ------------------------------------------------------------------------------------------ display links

    /** Always registered with Create in the game, so saved Display Links keep their source when the switch is off. */
    public static void registerDisplays(IEventBus modBus) {
        ask(h -> {
            h.registerDisplays(modBus);
            return null;
        }, null);
    }

    /** Whether radios answer Display Links ({@code create.displayBoards}). */
    public static boolean displaysOn() {
        return TarboundConfig.SERVER.createSupport.get() && TarboundConfig.SERVER.createDisplays.get();
    }

    // ------------------------------------------------------------------------------------------ sequenced assembly

    /** A contract for a sequenced assembly, which the radio runs from station to station ({@code create.sequencedAssembly}). */
    public static boolean isAssembly(Level level, ContractData contract) {
        return sameAssembly(level, contract, contract);
    }

    /** Two contracts for the same one, even if they list its alternatives differently. */
    public static boolean sameAssembly(Level level, ContractData a, ContractData b) {
        return hooks != null && TarboundConfig.SERVER.createSupport.get() && TarboundConfig.SERVER.createAssembly.get()
                && ask(h -> h.sameAssembly(level, a, b), false);
    }

    /** The contract with what all the loops use up (recipe viewers show one loop); unchanged if it's for anything else. */
    public static ContractData assemblyTotals(Level level, ContractData contract) {
        return isAssembly(level, contract) ? ask(h -> h.assemblyTotals(level, contract), contract) : contract;
    }

    public static boolean isHalfMade(ItemStack stack) {
        return hooks != null && ask(h -> h.isHalfMade(stack), false);
    }

    @Nullable
    public static BlockPos assemblySpot(Level level, BlockPos pos) {
        return ask(h -> h.assemblySpot(level, pos), null);
    }

    public static boolean assemblyStays(Level level, BlockPos pos, ContractData contract, boolean running) {
        return ask(h -> h.assemblyStays(level, pos, contract, running), false);
    }

    public static long assemblyUnderway(Level level, List<BlockPos> stations, ContractData contract, Map<ItemKey, Long> stock) {
        return ask(h -> h.assemblyUnderway(level, stations, contract, stock), 0L);
    }

    public static CreateHooks.Assembled assemble(Level level, List<BlockPos> stations, ContractData contract, MachineLoader.Source source, boolean start) {
        return ask(h -> h.assemble(level, stations, contract, source, start), CreateHooks.Assembled.refused(null));
    }

    // ------------------------------------------------------------------------------------------ packages

    public static void registerPackages(IEventBus modBus) {
        ask(h -> {
            h.registerPackages(modBus);
            return null;
        }, null);
    }

    /** Whether a packager on a radio opens packages into storage ({@code create.packages}). */
    public static boolean packagesOn() {
        return TarboundConfig.SERVER.createSupport.get() && TarboundConfig.SERVER.createPackages.get();
    }

    // ------------------------------------------------------------------------------------------ storage

    /**
     * A Create machine or post ({@code create.machinesArentStorage}). They show every side the same slots, which looks like
     * a chest from outside, so touching tar would make them storage: seeds put away into a millstone come out as flour.
     */
    public static boolean isMachine(BlockState state) {
        return hooks != null && TarboundConfig.SERVER.createSupport.get() && TarboundConfig.SERVER.createMachines.get()
                && ask(h -> h.isMachine(state), false);
    }

    /** A creative crate's inventory. Not on a switch: anything put into one is gone. */
    public static boolean isCreativeCrate(ResourceHandler<ItemResource> handler) {
        return hooks != null && ask(h -> h.isCreativeCrate(handler), false);
    }
}
