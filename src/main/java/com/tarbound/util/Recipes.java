package com.tarbound.util;

import java.util.List;
import java.util.Optional;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;

/** What a recipe makes and takes, read the way the recipe book reads it (26.1 recipes no longer expose these directly). */
public final class Recipes {
    private Recipes() {
    }

    /** The recipe's fixed result, or EMPTY when it depends on the input (special recipes). */
    public static ItemStack result(Recipe<?> recipe) {
        for (RecipeDisplay d : recipe.display()) {
            if (d.result() instanceof SlotDisplay.ItemStackSlotDisplay(ItemStackTemplate t)) {
                return t.create();
            }
            if (d.result() instanceof SlotDisplay.ItemSlotDisplay(var item)) {
                return new ItemStack(item);
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * The recipe's ingredients. Shaped recipes come back in grid order with empty cells as {@link Optional#empty()};
     * everything else is its placement list, all present.
     */
    public static List<Optional<Ingredient>> grid(Recipe<?> recipe) {
        if (recipe instanceof ShapedRecipe shaped) {
            return shaped.getIngredients();
        }
        return recipe.placementInfo().ingredients().stream().map(Optional::of).toList();
    }

    /** Every crafting recipe this grid matches (vanilla only looks for the first). */
    @SuppressWarnings("unchecked")
    public static List<net.minecraft.world.item.crafting.RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe>> craftingMatches(
            net.minecraft.server.level.ServerLevel level, net.minecraft.world.item.crafting.CraftingInput input) {
        return level.recipeAccess().getRecipes().stream()
                .filter(h -> h.value() instanceof net.minecraft.world.item.crafting.CraftingRecipe r && r.matches(input, level))
                .map(h -> (net.minecraft.world.item.crafting.RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe>) h)
                .toList();
    }

    /** The ingredients that must be there, empty cells left out. */
    public static List<Ingredient> ingredients(Recipe<?> recipe) {
        return recipe.placementInfo().ingredients();
    }
}
