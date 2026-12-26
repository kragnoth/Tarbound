package com.tarbound.compat.create.linked;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlock;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlockEntity;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingRecipe;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler;
import com.tarbound.contract.ContractData;
import com.tarbound.network.ItemKey;
import com.tarbound.network.LooseMatch;
import com.tarbound.network.MachineLoader;
import com.tarbound.util.Slots;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.createmod.catnip.api.math.Pointing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Create's Mechanical Crafter grids, run by a Reliquary on any one crafter of the grid.
 *
 * <p>A contract written from a {@code create:mechanical_crafting} recipe is matched back to that recipe (same result,
 * inputs it can take). To load one operation, Tarbound walks the crafter chain (crafters pointing into each other, all
 * facing the same way), lays the crafters out on the same grid Create crafts on (rows by height, columns along the side a
 * "left"-pointing crafter hands its items to), and looks for a spot where the recipe's pattern fits: every filled cell over
 * an empty, working crafter. Mirrored placements are tried too when the recipe accepts them. It then takes the items, puts
 * one in each crafter, and starts the grid (with Create's own powered start, so pattern gaps over crafters are fine).
 * Create does the crafting; the result leaves the last crafter as usual, so put storage the pool can see (or tar) in front
 * of it.
 */
final class CrafterGrid {
    private CrafterGrid() {}

    // ------------------------------------------------------------------------------------------ recipes

    /** Per recipe manager (a reload makes a new one), the recipe found for each contract. */
    private static final Map<RecipeManager, Map<ContractData, Optional<MechanicalCraftingRecipe>>> RECIPES = new WeakHashMap<>();

    /** The mechanical crafting recipe a contract was written from (same result, and inputs it can take), or null. */
    @Nullable
    private static MechanicalCraftingRecipe recipeFor(ServerLevel level, ContractData contract) {
        return RECIPES.computeIfAbsent(level.recipeAccess(), k -> new HashMap<>()).computeIfAbsent(contract, c -> {
            ItemStack out = c.primaryOutput();
            return out.isEmpty() ? Optional.empty() : recipes(level).stream()
                    .filter(r -> r.result().count() == out.getCount() && ItemStack.isSameItemSameComponents(r.result().create(), out) && inputsFit(r, c))
                    .findFirst();
        }).orElse(null);
    }

    private static List<MechanicalCraftingRecipe> recipes(ServerLevel level) {
        return level.recipeAccess().recipeMap().byType(AllRecipeTypes.MECHANICAL_CRAFTING.<MechanicalCraftingRecipe>type()).stream()
                .map(RecipeHolder::value).toList();
    }

    /** Every ingredient of the recipe can be met by one of the contract's listed inputs. */
    private static boolean inputsFit(MechanicalCraftingRecipe recipe, ContractData c) {
        return recipe.pattern().ingredients().stream().flatMap(Optional::stream)
                .allMatch(ing -> c.inputs().stream().anyMatch(alts -> alts.stream().anyMatch(ing)));
    }

    /** Whether the pattern's filled cells, in order, are what a recipe viewer listed. */
    private static boolean cellsFit(MechanicalCraftingRecipe recipe, List<List<ItemStack>> cells) {
        List<Ingredient> filled = recipe.pattern().ingredients().stream().flatMap(Optional::stream).toList();
        if (filled.size() != cells.size()) {
            return false;
        }
        for (int i = 0; i < filled.size(); i++) {
            if (cells.get(i).stream().noneMatch(filled.get(i))) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------------------------------ loading

    /** @return null if one operation of {@code contract} went in, otherwise why not (nothing is taken then) */
    @Nullable
    static Component load(Level level, BlockPos pos, ContractData contract, MachineLoader.Source source) {
        MechanicalCraftingRecipe recipe = level instanceof ServerLevel server ? recipeFor(server, contract) : null;
        return recipe == null ? Component.translatable("gui.tarbound.crafter.no_recipe", contract.primaryOutput().getHoverName())
                : load(level, pos, recipe, contract.inputs(), source);
    }

    /** The same for a recipe viewer's "+", which sends the filled cells and not which recipe they're from. */
    @Nullable
    static Component fill(Level level, BlockPos pos, List<List<ItemStack>> inputs, MachineLoader.Source source) {
        List<List<ItemStack>> cells = inputs.stream().filter(alts -> !alts.isEmpty()).toList();
        List<MechanicalCraftingRecipe> fits = level instanceof ServerLevel server
                ? recipes(server).stream().filter(r -> cellsFit(r, cells)).toList() : List.of();
        return fits.size() != 1 ? Component.translatable("gui.tarbound.crafter.no_fill") : load(level, pos, fits.get(0), cells, source);
    }

    @Nullable
    private static Component load(Level level, BlockPos pos, MechanicalCraftingRecipe recipe, List<List<ItemStack>> inputs, MachineLoader.Source source) {
        if (!(level.getBlockEntity(pos) instanceof MechanicalCrafterBlockEntity root)) {
            return Component.translatable("gui.tarbound.fill.no_machine");
        }
        if (root.craftingItemPresent()) {
            return Component.translatable("gui.tarbound.crafter.busy");
        }
        if (!wholeGridLoaded(level, root)) {
            return Component.translatable("gui.tarbound.crafter.not_loaded");
        }
        List<MechanicalCrafterBlockEntity> chain = RecipeGridHandler.getAllCraftersOfChain(root);
        if (chain == null) {
            return Component.translatable("gui.tarbound.crafter.broken_chain");
        }
        if (root.getSpeed() == 0) {
            return Component.translatable("gui.tarbound.crafter.no_speed");
        }
        // Lay the grid out as Create does: x along the side a left-pointing crafter hands to, y up.
        Direction xDir = MechanicalCrafterBlock.getTargetDirection(root.getBlockState().setValue(MechanicalCrafterBlock.POINTING, Pointing.LEFT))
                .getOpposite();
        Map<Cell, MechanicalCrafterBlockEntity> cells = new HashMap<>();
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        for (MechanicalCrafterBlockEntity crafter : chain) {
            if (crafter.craftingItemPresent()) {
                return Component.translatable("gui.tarbound.crafter.busy");
            }
            BlockPos p = crafter.getBlockPos();
            Cell cell = new Cell(p.getX() * xDir.getStepX() + p.getZ() * xDir.getStepZ(), p.getY());
            cells.put(cell, crafter);
            minX = Math.min(minX, cell.x());
            maxX = Math.max(maxX, cell.x());
            minY = Math.min(minY, cell.y());
            maxY = Math.max(maxY, cell.y());
        }
        int w = recipe.pattern().width();
        int h = recipe.pattern().height();

        // Choose what fills each pattern cell from what's on hand.
        List<Optional<Ingredient>> pattern = recipe.pattern().ingredients();
        Map<ItemKey, Long> stock = new HashMap<>(source.snapshot(inputs));
        ItemStack[] chosen = new ItemStack[w * h];
        for (int i = 0; i < chosen.length; i++) {
            Ingredient ing = pattern.get(i).orElse(null);
            if (ing == null) {
                continue;
            }
            ItemKey best = null;
            long bestCount = 0;
            for (Map.Entry<ItemKey, Long> e : stock.entrySet()) {
                if (e.getValue() > bestCount && ing.test(e.getKey().proto()) && !LooseMatch.isPrecious(e.getKey().proto())) {
                    best = e.getKey();
                    bestCount = e.getValue();
                }
            }
            if (best == null) {
                return Component.translatable("gui.tarbound.fill.missing", nameOf(ing, inputs));
            }
            stock.merge(best, -1L, Long::sum);
            chosen[i] = best.proto().copyWithCount(1);
        }

        // Find a spot on the grid for the pattern (top row at the top).
        Map<MechanicalCrafterBlockEntity, ItemStack> plan = null;
        for (boolean mirror : recipe.acceptMirrored() ? new boolean[] {false, true} : new boolean[] {false}) {
            for (int ox = minX; ox + w - 1 <= maxX && plan == null; ox++) {
                for (int top = maxY; top - (h - 1) >= minY && plan == null; top--) {
                    plan = place(cells, chosen, w, h, ox, top, mirror);
                }
            }
        }
        if (plan == null) {
            // Mid-craft crafters look empty but take nothing: that passes, so say busy rather than too small.
            ItemStack probe = java.util.Arrays.stream(chosen).filter(java.util.Objects::nonNull).findFirst().orElse(ItemStack.EMPTY);
            return cells.values().stream().allMatch(accepts(probe)) ? Component.translatable("gui.tarbound.crafter.no_fit", w, h)
                    : Component.translatable("gui.tarbound.crafter.busy");
        }

        List<ItemStack> taken = new ArrayList<>();
        for (ItemStack item : plan.values()) {
            if (source.take(item, 1) < 1) {
                taken.forEach(source::giveBack);
                return Component.translatable("gui.tarbound.fill.missing", item.getHoverName());
            }
            taken.add(item.copy());
        }
        if (!insertAll(plan)) {
            taken.forEach(source::giveBack);
            return Component.translatable("gui.tarbound.crafter.busy");
        }
        // Gaps over crafters: start the grid the way a redstone pulse would (a full grid has started by itself).
        root.checkCompletedRecipe(true);
        return null;
    }

    /** All in or none: the crafters only notice their items once the whole pattern is in. */
    private static boolean insertAll(Map<MechanicalCrafterBlockEntity, ItemStack> plan) {
        try (Transaction tx = Slots.open()) {
            for (Map.Entry<MechanicalCrafterBlockEntity, ItemStack> e : plan.entrySet()) {
                if (e.getKey().getInventory().insert(0, ItemResource.of(e.getValue()), 1, tx) < 1) {
                    return false;
                }
            }
            tx.commit();
            return true;
        }
    }

    /** What goes into which crafter with the pattern's top left at {@code ox}, {@code top}; null if it doesn't fit there. */
    @Nullable
    private static Map<MechanicalCrafterBlockEntity, ItemStack> place(Map<Cell, MechanicalCrafterBlockEntity> cells, ItemStack[] chosen,
            int w, int h, int ox, int top, boolean mirror) {
        Map<MechanicalCrafterBlockEntity, ItemStack> plan = new java.util.LinkedHashMap<>();
        for (int r = 0; r < h; r++) {
            for (int c = 0; c < w; c++) {
                ItemStack item = chosen[c + r * w];
                if (item == null) {
                    continue;
                }
                MechanicalCrafterBlockEntity crafter = cells.get(new Cell(ox + (mirror ? w - 1 - c : c), top - r));
                if (crafter == null || !accepts(item).test(crafter)) {
                    return null;
                }
                plan.put(crafter, item);
            }
        }
        return plan;
    }

    private static Predicate<MechanicalCrafterBlockEntity> accepts(ItemStack item) {
        return crafter -> Slots.insert(crafter.getInventory(), 0, item, true).isEmpty();
    }

    private static Component nameOf(Ingredient ing, List<List<ItemStack>> inputs) {
        return inputs.stream().flatMap(List::stream).filter(ing).findFirst().map(ItemStack::getHoverName)
                .orElseGet(() -> ing.items().findFirst().map(i -> new ItemStack(i).getHoverName()).orElse(Component.empty()));
    }

    /**
     * Whether every place around the grid's crafters is loaded. Asked before Create walks the chain, which would load
     * chunks to do it.
     */
    private static boolean wholeGridLoaded(Level level, MechanicalCrafterBlockEntity root) {
        Direction.Axis front = root.getBlockState().getValue(MechanicalCrafterBlock.HORIZONTAL_FACING).getAxis();
        Set<BlockPos> seen = new HashSet<>();
        Deque<MechanicalCrafterBlockEntity> next = new ArrayDeque<>(List.of(root));
        seen.add(root.getBlockPos());
        while (!next.isEmpty()) {
            MechanicalCrafterBlockEntity crafter = next.poll();
            for (Direction d : Direction.values()) {
                if (d.getAxis() != front && !level.isLoaded(crafter.getBlockPos().relative(d))) {
                    return false;
                }
            }
            List<MechanicalCrafterBlockEntity> linked = new ArrayList<>(RecipeGridHandler.getPrecedingCrafters(crafter));
            MechanicalCrafterBlockEntity target = RecipeGridHandler.getTargetingCrafter(crafter);
            if (target != null) {
                linked.add(target);
            }
            for (MechanicalCrafterBlockEntity c : linked) {
                if (seen.add(c.getBlockPos())) {
                    next.add(c);
                }
            }
        }
        return true;
    }

    private record Cell(int x, int y) {}
}
