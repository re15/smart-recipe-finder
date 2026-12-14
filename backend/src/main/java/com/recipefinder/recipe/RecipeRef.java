package com.recipefinder.recipe;

import com.recipefinder.common.BadRequestException;
import java.util.regex.Pattern;

/** "mealdb:52772" or "mine:12". Validated so it can be stored and passed to TheMealDB safely. */
public record RecipeRef(Recipe.Source source, String id) {

    private static final Pattern FORMAT = Pattern.compile("^(mealdb|mine):(\\d{1,10})$");

    public static RecipeRef parse(String value) {
        var m = FORMAT.matcher(value == null ? "" : value.trim());
        if (!m.matches()) {
            throw new BadRequestException("Unknown recipe reference: " + value);
        }
        return new RecipeRef(m.group(1).equals("mealdb") ? Recipe.Source.MEALDB : Recipe.Source.MINE, m.group(2));
    }

    public static String mealDb(String id) {
        return "mealdb:" + id;
    }

    public static String mine(long id) {
        return "mine:" + id;
    }

    @Override
    public String toString() {
        return (source == Recipe.Source.MEALDB ? "mealdb:" : "mine:") + id;
    }
}
