package com.tarbound.compat.create.linked;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.fluids.spout.SpoutBlockEntity;
import com.simibubi.create.content.fluids.transfer.FillingRecipe;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.kinetics.deployer.DeployerBlock;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity;
import com.simibubi.create.content.kinetics.press.PressingRecipe;
import com.simibubi.create.content.kinetics.saw.CuttingRecipe;
import com.simibubi.create.content.kinetics.saw.SawBlock;
import com.simibubi.create.content.kinetics.saw.SawBlockEntity;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe.SequencedAssembly;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import com.tarbound.compat.create.CreateHooks.Assembled;
import com.tarbound.contract.ContractData;
import com.tarbound.network.ItemKey;
import com.tarbound.network.LooseMatch;
import com.tarbound.network.MachineLoader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.RecipeWrapper;

/**
 * Create's sequenced assembly, run over stations that each hold a contract for it: a depot with a press, spout or deployer
 * two blocks above, or a saw. The item itself remembers how far along it is, so nothing here is saved: whatever is part-way
 * goes back to storage after its step and from there to a free station that does the next one, along with that step's part.
 */
final class AssemblyLine {
    private AssemblyLine() {}

    // ------------------------------------------------------------------------------------------ recipes

    private record Known(Set<Item> results, Map<ContractData, Optional<RecipeHolder<SequencedAssemblyRecipe>>> byContract) {}

    private static final Map<RecipeManager, Known> KNOWN = new WeakHashMap<>();

    /** The recipe a contract was written from: same result, and between them its inputs are the base item and the steps' parts. */
    @Nullable
    static RecipeHolder<SequencedAssemblyRecipe> recipeFor(Level level, ContractData contract) {
        if (!(level instanceof ServerLevel server) || contract.outputs().isEmpty()) {
            return null;
        }
        Known known = KNOWN.computeIfAbsent(server.getRecipeManager(), k -> new Known(
                recipes(server).stream().map(r -> result(r.value()).getItem()).collect(Collectors.toSet()), new HashMap<>()));
        if (!known.results().contains(contract.primaryOutput().getItem())) {
            return null;
        }
        return known.byContract().computeIfAbsent(contract, c -> recipes(server).stream().filter(r -> writtenFrom(r.value(), c)).findFirst()).orElse(null);
    }

    private static List<RecipeHolder<SequencedAssemblyRecipe>> recipes(ServerLevel level) {
        return level.getRecipeManager().getAllRecipesFor(AllRecipeTypes.SEQUENCED_ASSEMBLY.<RecipeWrapper, SequencedAssemblyRecipe>getType());
    }

    private static ItemStack result(SequencedAssemblyRecipe recipe) {
        return recipe.resultPool.isEmpty() ? ItemStack.EMPTY : recipe.resultPool.getFirst().getStack();
    }

    private static boolean writtenFrom(SequencedAssemblyRecipe recipe, ContractData c) {
        List<Ingredient> items = needs(recipe).stream().map(Need::item).toList();
        List<SizedFluidIngredient> fluids = fluids(recipe);
        return ItemStack.matches(result(recipe), c.primaryOutput())
                && items.stream().allMatch(ing -> c.inputs().stream().anyMatch(alts -> alts.stream().anyMatch(ing)))
                && c.inputs().stream().allMatch(alts -> items.stream().anyMatch(ing -> alts.stream().anyMatch(ing)))
                && fluids.stream().allMatch(f -> c.fluidInputs().stream().anyMatch(f.ingredient()))
                && c.fluidInputs().stream().allMatch(in -> fluids.stream().anyMatch(f -> f.ingredient().test(in)));
    }

    private record Need(Ingredient item, int count) {}

    /** The base item, then the part of every deploying step, each for all loops. */
    private static List<Need> needs(SequencedAssemblyRecipe recipe) {
        List<Need> out = new ArrayList<>();
        out.add(new Need(recipe.getIngredient(), 1));
        for (SequencedRecipe<?> step : recipe.getSequence()) {
            if (step.getRecipe() instanceof DeployerApplicationRecipe deploying) {
                out.add(new Need(deploying.getRequiredHeldItem(), deploying.shouldKeepHeldItem() ? 0 : recipe.getLoops()));
            }
        }
        return out;
    }

    private static List<SizedFluidIngredient> fluids(SequencedAssemblyRecipe recipe) {
        return recipe.getSequence().stream().map(SequencedRecipe::getRecipe).filter(FillingRecipe.class::isInstance)
                .map(r -> ((FillingRecipe) r).getRequiredFluid()).toList();
    }

    /** A recipe viewer shows each step's part once; this is the contract with what all the loops use up. */
    static ContractData totals(Level level, ContractData c) {
        RecipeHolder<SequencedAssemblyRecipe> holder = recipeFor(level, c);
        if (holder == null) {
            return c;
        }
        int[] counts = new int[c.inputs().size()];
        for (Need need : needs(holder.value())) {
            for (int i = 0; i < counts.length; i++) {
                if (c.inputs().get(i).stream().anyMatch(need.item())) {
                    counts[i] = Math.max(1, counts[i] + need.count());
                    break;
                }
            }
        }
        List<List<ItemStack>> inputs = new ArrayList<>();
        List<String> tags = new ArrayList<>();
        for (int i = 0; i < counts.length; i++) {
            int n = Math.min(99, counts[i]);
            if (n > 0) {
                inputs.add(c.inputs().get(i).stream().map(s -> s.copyWithCount(n)).toList());
                tags.add(c.tags().get(i));
            }
        }
        int[] amounts = new int[c.fluidInputs().size()];
        for (SizedFluidIngredient f : fluids(holder.value())) {
            for (int i = 0; i < amounts.length; i++) {
                if (f.ingredient().test(c.fluidInputs().get(i))) {
                    amounts[i] += f.amount() * holder.value().getLoops();
                    break;
                }
            }
        }
        List<FluidStack> fluids = new ArrayList<>();
        for (int i = 0; i < amounts.length; i++) {
            if (amounts[i] > 0) {
                fluids.add(c.fluidInputs().get(i).copyWithAmount(amounts[i]));
            }
        }
        return new ContractData(inputs, c.outputs(), tags, fluids, c.fluidOutputs());
    }

    /** The step {@code item} is waiting for in this recipe, or null if it has no place in it. */
    @Nullable
    private static ProcessingRecipe<?, ?> next(RecipeHolder<SequencedAssemblyRecipe> holder, ItemStack item) {
        SequencedAssemblyRecipe recipe = holder.value();
        SequencedAssembly progress = item.get(AllDataComponents.SEQUENCED_ASSEMBLY);
        if (item.isEmpty() || recipe.getSequence().isEmpty()) {
            return null;
        }
        if (progress == null) {
            return recipe.getIngredient().test(item) ? recipe.getSequence().getFirst().getRecipe() : null;
        }
        return item.is(recipe.getTransitionalItem().getItem()) && progress.id().equals(holder.id())
                ? recipe.getSequence().get(progress.step() % recipe.getSequence().size()).getRecipe() : null;
    }

    static boolean isHalfMade(ItemStack stack) {
        return stack.has(AllDataComponents.SEQUENCED_ASSEMBLY);
    }

    private static int progress(ItemStack stack) {
        SequencedAssembly progress = stack.get(AllDataComponents.SEQUENCED_ASSEMBLY);
        return progress == null ? 0 : progress.step();
    }

    // ------------------------------------------------------------------------------------------ stations

    /** Where the item lies ({@code spot}; slot 0 is what's worked on, the others hold results), and what works on it. */
    private record Station(Level level, BlockPos spot, IItemHandler slots, @Nullable BlockEntity tool) {
        ItemStack item() {
            return slots.getStackInSlot(0);
        }

        boolean empty() {
            for (int i = 0; i < slots.getSlots(); i++) {
                if (!slots.getStackInSlot(i).isEmpty()) {
                    return false;
                }
            }
            return true;
        }

        boolean does(ProcessingRecipe<?, ?> step) {
            return step instanceof PressingRecipe && tool instanceof MechanicalPressBlockEntity
                    || step instanceof DeployerApplicationRecipe && tool instanceof DeployerBlockEntity
                    || step instanceof FillingRecipe && tool instanceof SpoutBlockEntity
                    || step instanceof CuttingRecipe && tool instanceof SawBlockEntity;
        }

        /** The tool has what the step uses up. */
        boolean stocked(ProcessingRecipe<?, ?> step) {
            if (step instanceof DeployerApplicationRecipe deploying) {
                ItemStack held = held();
                return !held.isEmpty() && deploying.getRequiredHeldItem().test(held);
            }
            return !(step instanceof FillingRecipe filling) || filling.getRequiredFluid().test(tank().getFluidInTank(0));
        }

        IItemHandler hand() {
            return level.getCapability(Capabilities.ItemHandler.BLOCK, tool.getBlockPos(), Direction.UP);
        }

        ItemStack held() {
            return hand().getStackInSlot(hand().getSlots() - 1);
        }

        IFluidHandler tank() {
            return level.getCapability(Capabilities.FluidHandler.BLOCK, tool.getBlockPos(), Direction.UP);
        }

        Component name() {
            return (tool == null ? level.getBlockState(spot) : tool.getBlockState()).getBlock().getName();
        }
    }

    @Nullable
    private static Station station(Level level, BlockPos machine) {
        BlockEntity be = level.getBlockEntity(machine);
        BlockPos spot = machine;
        BlockEntity tool = be;
        if (be instanceof DepotBlockEntity) {
            tool = level.isLoaded(machine.above(2)) ? level.getBlockEntity(machine.above(2)) : null;
        } else if (be instanceof MechanicalPressBlockEntity || be instanceof SpoutBlockEntity || be instanceof DeployerBlockEntity) {
            spot = machine.below(2);
            if (!level.isLoaded(spot) || !(level.getBlockEntity(spot) instanceof DepotBlockEntity)) {
                return null;
            }
        } else if (!(be instanceof SawBlockEntity) || be.getBlockState().getValue(SawBlock.FACING) != Direction.UP) {
            return null;
        }
        if (tool instanceof DeployerBlockEntity && tool.getBlockState().getValue(DeployerBlock.FACING) != Direction.DOWN) {
            tool = null;
        }
        IItemHandler slots = level.getCapability(Capabilities.ItemHandler.BLOCK, spot, Direction.UP);
        return slots == null ? null : new Station(level, spot, slots, tool);
    }

    private static List<Station> stations(Level level, List<BlockPos> machines) {
        Map<BlockPos, Station> bySpot = new LinkedHashMap<>();
        for (BlockPos machine : machines) {
            Station s = station(level, machine);
            if (s != null) {
                bySpot.putIfAbsent(s.spot(), s);
            }
        }
        return List.copyOf(bySpot.values());
    }

    @Nullable
    static BlockPos spot(Level level, BlockPos machine) {
        Station s = station(level, machine);
        return s == null ? null : s.spot();
    }

    /** The item on this station is being worked on, or will be once {@code running} brings its part. */
    static boolean stays(Level level, BlockPos machine, ContractData contract, boolean running) {
        RecipeHolder<SequencedAssemblyRecipe> holder = recipeFor(level, contract);
        Station s = station(level, machine);
        ProcessingRecipe<?, ?> step = holder == null || s == null ? null : next(holder, s.item());
        return step != null && s.does(step) && (running || s.stocked(step));
    }

    /** How many are part-way, in storage and on the stations. */
    static long underway(Level level, List<BlockPos> machines, ContractData contract, Map<ItemKey, Long> stock) {
        RecipeHolder<SequencedAssemblyRecipe> holder = recipeFor(level, contract);
        if (holder == null) {
            return 0;
        }
        long n = 0;
        for (Map.Entry<ItemKey, Long> e : stock.entrySet()) {
            if (isHalfMade(e.getKey().proto()) && next(holder, e.getKey().proto()) != null) {
                n += e.getValue();
            }
        }
        for (Station s : stations(level, machines)) {
            for (int i = 0; i < s.slots().getSlots(); i++) {
                ItemStack in = s.slots().getStackInSlot(i);
                if ((i == 0 || isHalfMade(in)) && next(holder, in) != null) {
                    n += in.getCount();
                }
            }
        }
        return n;
    }

    // ------------------------------------------------------------------------------------------ one load

    /** Brings one station something to do; with {@code start}, a fresh item if nothing part-way can move on. */
    static Assembled assemble(Level level, List<BlockPos> machines, ContractData contract, MachineLoader.Source source, boolean start) {
        RecipeHolder<SequencedAssemblyRecipe> holder = recipeFor(level, contract);
        if (holder == null) {
            return Assembled.refused(null);
        }
        List<Station> stations = stations(level, machines);
        for (SequencedRecipe<?> step : holder.value().getSequence()) {
            if (stations.stream().noneMatch(s -> s.does(step.getRecipe()))) {
                return Assembled.refused(Component.translatable("gui.tarbound.assembly.no_station", toolFor(step.getRecipe())));
            }
        }
        Map<ItemKey, Long> stock = source.snapshot(contract.inputs());
        Component why = null;
        for (Station s : stations) {
            ProcessingRecipe<?, ?> step = next(holder, s.item());
            if (step == null || !s.does(step)) {
                why = why == null && step != null && isHalfMade(s.item()) ? Component.translatable("gui.tarbound.assembly.no_room", s.name()) : why;
            } else if (!s.stocked(step)) {
                Component no = load(s, step, ItemStack.EMPTY, contract, stock, source);
                if (no == null) {
                    return Assembled.LOADED;
                }
                why = why == null ? no : why;
            }
        }
        List<ItemStack> waiting = new ArrayList<>(stock.entrySet().stream()
                .filter(e -> e.getValue() > 0 && isHalfMade(e.getKey().proto()) && next(holder, e.getKey().proto()) != null)
                .map(e -> e.getKey().proto()).sorted(Comparator.comparingInt(AssemblyLine::progress).reversed()).toList());
        if (start) {
            ItemStack base = pick(holder.value().getIngredient(), stock);
            if (!base.isEmpty()) {
                waiting.add(base);
            }
        }
        for (ItemStack item : waiting) {
            ProcessingRecipe<?, ?> step = next(holder, item);
            for (Station s : stations) {
                if (!s.does(step) || !s.empty()) {
                    continue;
                }
                Component no = load(s, step, item, contract, stock, source);
                if (no == null) {
                    return isHalfMade(item) ? Assembled.LOADED : Assembled.STARTED;
                }
                why = why == null ? no : why;
            }
        }
        return Assembled.refused(why);
    }

    /** Create's own description of a step only exists on the client. */
    private static Component toolFor(ProcessingRecipe<?, ?> step) {
        String block = step instanceof PressingRecipe ? "mechanical_press" : step instanceof DeployerApplicationRecipe ? "deployer"
                : step instanceof FillingRecipe ? "spout" : step instanceof CuttingRecipe ? "mechanical_saw" : null;
        return block == null ? Component.literal(String.valueOf(step.getType())) : Component.translatable("block.create." + block);
    }

    /** Puts {@code item} (empty: it lies there already) and what the step uses up in place. @return null, or why nothing moved */
    @Nullable
    private static Component load(Station s, ProcessingRecipe<?, ?> step, ItemStack item, ContractData contract, Map<ItemKey, Long> stock,
            MachineLoader.Source source) {
        if (s.tool() instanceof KineticBlockEntity turning && turning.getSpeed() == 0) {
            return Component.translatable("gui.tarbound.assembly.no_speed", s.name());
        }
        if (!(s.tool() instanceof SawBlockEntity) && BeltProcessingBehaviour.isBlocked(s.level(), s.spot())) {
            return Component.translatable("gui.tarbound.assembly.blocked", s.name());
        }
        ItemStack one = item.copyWithCount(1);
        if (!item.isEmpty() && !s.slots().insertItem(0, one, true).isEmpty()) {
            return refused(s, item.getHoverName());
        }
        ItemStack part = ItemStack.EMPTY;
        FluidStack fluid = FluidStack.EMPTY;
        if (!s.stocked(step)) {
            if (step instanceof DeployerApplicationRecipe deploying) {
                part = pick(deploying.getRequiredHeldItem(), stock);
                if (part.isEmpty()) {
                    return missing(contract.inputs().stream().flatMap(List::stream).filter(deploying.getRequiredHeldItem()).findFirst()
                            .map(ItemStack::getHoverName).orElse(Component.empty()));
                }
                emptyHand(s, source);
                if (!s.hand().insertItem(s.hand().getSlots() - 1, part, true).isEmpty()) {
                    return refused(s, part.getHoverName());
                }
            } else if (step instanceof FillingRecipe filling) {
                SizedFluidIngredient wanted = filling.getRequiredFluid();
                FluidStack in = s.tank().getFluidInTank(0);
                FluidStack kind = !in.isEmpty() ? in : contract.fluidInputs().stream().filter(wanted.ingredient()).findFirst().orElse(FluidStack.EMPTY);
                if (kind.isEmpty() || !wanted.ingredient().test(kind)) {
                    return refused(s, kind.getHoverName());
                }
                fluid = kind.copyWithAmount(wanted.amount() - in.getAmount());
                if (source.fluidAmount(fluid) < fluid.getAmount()) {
                    return missing(fluid.getHoverName());
                }
                if (s.tank().fill(fluid, IFluidHandler.FluidAction.SIMULATE) < fluid.getAmount()) {
                    return refused(s, fluid.getHoverName());
                }
            }
        }
        if (!item.isEmpty() && source.take(one, 1) < 1) {
            return missing(item.getHoverName());
        }
        if (!part.isEmpty() && source.take(part, 1) < 1) {
            giveBack(source, one);
            return missing(part.getHoverName());
        }
        if (!fluid.isEmpty()) {
            int got = source.drainFluid(fluid, fluid.getAmount());
            if (got < fluid.getAmount()) {
                if (got > 0) {
                    source.giveBackFluid(fluid.copyWithAmount(got));
                }
                giveBack(source, one);
                return missing(fluid.getHoverName());
            }
            s.tank().fill(fluid, IFluidHandler.FluidAction.EXECUTE);
        }
        if (!part.isEmpty()) {
            giveBack(source, s.hand().insertItem(s.hand().getSlots() - 1, part, false));
        }
        if (!item.isEmpty()) {
            giveBack(source, s.slots().insertItem(0, one, false));
        }
        return null;
    }

    /** What a deployer still holds from another step (a tool it keeps, an empty bucket) goes back to storage. */
    private static void emptyHand(Station s, MachineLoader.Source source) {
        for (int i = s.hand().getSlots() - 1; i >= 0; i--) {
            ItemStack out = s.hand().extractItem(i, s.hand().getStackInSlot(i).getCount(), false);
            if (!out.isEmpty()) {
                source.returnToPool(out);
            }
        }
    }

    private static void giveBack(MachineLoader.Source source, ItemStack stack) {
        if (!stack.isEmpty()) {
            source.giveBack(stack);
        }
    }

    /** One of whatever there's most of that fits, never anything enchanted, named or filled. */
    private static ItemStack pick(Ingredient ingredient, Map<ItemKey, Long> stock) {
        return stock.entrySet().stream()
                .filter(e -> e.getValue() > 0 && ingredient.test(e.getKey().proto()) && !LooseMatch.isPrecious(e.getKey().proto()))
                .max(Map.Entry.comparingByValue()).map(e -> e.getKey().proto().copyWithCount(1)).orElse(ItemStack.EMPTY);
    }

    private static Component missing(Component what) {
        return Component.translatable("gui.tarbound.fill.missing", what);
    }

    private static Component refused(Station s, Component what) {
        return Component.translatable("gui.tarbound.fill.refused", s.name(), what);
    }
}
