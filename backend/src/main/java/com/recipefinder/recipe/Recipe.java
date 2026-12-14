package com.recipefinder.recipe;

import java.util.List;

/** A recipe from either source, in one shape. */
public record Recipe(
        String ref,
        Source source,
        String title,
        String category,
        String area,
        String thumbUrl,
        List<String> tags,
        List<Ingredient> ingredients,
        List<String> steps,
        String youtubeUrl,
        String sourceUrl,
        Integer servings,
        int minutes,
        boolean minutesEstimated) {

    public enum Source { MEALDB, MINE }

    public record Ingredient(String name, String measure) {
        public String normalized() {
            return Ingredients.normalize(name);
        }
    }

    /** Lightweight entry from list endpoints (no ingredients yet). */
    public record Stub(String ref, String title, String thumbUrl) {
    }
}
