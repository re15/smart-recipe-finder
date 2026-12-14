package com.recipefinder.finder;

import com.recipefinder.recipe.Ingredients;
import com.recipefinder.recipe.Recipe;
import java.util.ArrayList;
import java.util.List;

/** Which of a recipe's ingredients the user has, given their pantry. Pure, so it's easy to test. */
public final class PantryMatch {

    private final List<String> pantry;
    private final boolean assumeStaples;

    public PantryMatch(List<String> pantryNormalized, boolean assumeStaples) {
        this.pantry = pantryNormalized;
        this.assumeStaples = assumeStaples;
    }

    public record Result(List<String> have, List<String> missing, int coverage) {
    }

    public boolean has(String ingredientNormalized) {
        if (assumeStaples && Ingredients.isStaple(ingredientNormalized)) {
            return true;
        }
        return pantry.stream().anyMatch(p -> Ingredients.covers(p, ingredientNormalized));
    }

    public Result match(Recipe recipe) {
        List<String> have = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Recipe.Ingredient i : recipe.ingredients()) {
            String n = i.normalized();
            if (seen.add(n)) {
                (has(n) ? have : missing).add(i.name());
            }
        }
        int total = have.size() + missing.size();
        return new Result(have, missing, total == 0 ? 0 : Math.round(100f * have.size() / total));
    }
}
