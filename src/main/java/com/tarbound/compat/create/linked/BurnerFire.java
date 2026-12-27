package com.tarbound.compat.create.linked;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinOperatingBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity.FuelType;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Spirit Fire for Blaze Burners: ordinary heat, and only while the basin on top holds a heated recipe and its mixer or press
 * is turning. Superheating stays with blaze cakes, and a burner already superheated is left alone.
 */
final class BurnerFire {
    /** Topped up above the point where Create lets the flame fade, so it doesn't flicker between top-ups. */
    private static final int TOP_UP_BELOW = 130;
    private static final int BURN = 200;

    private static final Map<RecipeManager, List<BasinRecipe>> HEATED = new WeakHashMap<>();

    private BurnerFire() {}

    static boolean wanted(Level level, BlockPos pos) {
        return level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof BlazeBurnerBlockEntity burner
                && !burner.isCreative() && burner.getActiveFuel() != FuelType.SPECIAL && burner.getRemainingBurnTime() < TOP_UP_BELOW
                && level.getBlockEntity(pos.above()) instanceof BasinBlockEntity basin && basin.canContinueProcessing()
                && level.getBlockEntity(pos.above(3)) instanceof BasinOperatingBlockEntity machine && machine.getSpeed() != 0 && machine.isSpeedRequirementFulfilled()
                && heated(server).stream().anyMatch(r -> holds(server, pos.above(), r));
    }

    /** Gives the burner a smelt's worth of heat (already paid for), as sticks, the smallest fuel Create reads. */
    static void kindle(Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof BlazeBurnerBlockEntity burner)) {
            return;
        }
        int until = burner.getRemainingBurnTime() + BURN;
        while (burner.getRemainingBurnTime() < until && BlazeBurnerBlock.tryInsert(level.getBlockState(pos), level, pos, new ItemStack(Items.STICK),
                true, false, false, new ItemStack[1])) {
            burner.setChanged();
        }
    }

    private static List<BasinRecipe> heated(ServerLevel level) {
        return HEATED.computeIfAbsent(level.recipeAccess(), recipes -> Stream.of(AllRecipeTypes.MIXING, AllRecipeTypes.COMPACTING)
                .flatMap(type -> recipes.recipeMap().byType(type.<BasinRecipe>type()).stream())
                .map(h -> h.value())
                .filter(r -> r.getRequiredHeat() == HeatCondition.HEATED)
                .toList());
    }

    private static boolean holds(Level level, BlockPos basin, BasinRecipe recipe) {
        ResourceHandler<ItemResource> items = level.getCapability(Capabilities.Item.BLOCK, basin, null);
        ResourceHandler<FluidResource> fluids = level.getCapability(Capabilities.Fluid.BLOCK, basin, null);
        if (items == null || fluids == null) {
            return false;
        }
        int[] used = new int[items.size()];
        for (Ingredient ingredient : recipe.getIngredients()) {
            int slot = 0;
            while (slot < used.length && (items.getAmountAsInt(slot) <= used[slot] || !ingredient.test(items.getResource(slot).toStack()))) {
                slot++;
            }
            if (slot == used.length) {
                return false;
            }
            used[slot]++;
        }
        for (SizedFluidIngredient ingredient : recipe.getFluidIngredients()) {
            boolean there = false;
            for (int tank = 0; tank < fluids.size() && !there; tank++) {
                there = fluids.getAmountAsInt(tank) > 0 && ingredient.test(fluids.getResource(tank).toStack(fluids.getAmountAsInt(tank)));
            }
            if (!there) {
                return false;
            }
        }
        return true;
    }
}
