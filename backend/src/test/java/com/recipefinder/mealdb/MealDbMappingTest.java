package com.recipefinder.mealdb;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipefinder.recipe.Recipe;
import org.junit.jupiter.api.Test;

class MealDbMappingTest {

    @Test
    void mapsNumberedIngredientFieldsAndSkipsEmptyOnes() throws Exception {
        String json = """
                {"idMeal":"52772","strMeal":"Teriyaki Chicken Casserole","strCategory":"Chicken","strArea":"Japanese",
                 "strInstructions":"Preheat oven.\\r\\nBake for 35 minutes.","strMealThumb":"https://img/x.jpg",
                 "strTags":"Meat, Casserole,","strYoutube":"","strSource":null,
                 "strIngredient1":"soy sauce","strMeasure1":"3/4 cup","strIngredient2":"water","strMeasure2":" ",
                 "strIngredient3":"","strMeasure3":"","strIngredient4":null,"strMeasure4":null}
                """;
        Recipe r = MealDbClient.toRecipe(new ObjectMapper().readTree(json));
        assertThat(r.ref()).isEqualTo("mealdb:52772");
        assertThat(r.ingredients()).containsExactly(new Recipe.Ingredient("soy sauce", "3/4 cup"), new Recipe.Ingredient("water", null));
        assertThat(r.tags()).containsExactly("Meat", "Casserole");
        assertThat(r.steps()).containsExactly("Preheat oven.", "Bake for 35 minutes.");
        assertThat(r.youtubeUrl()).isNull();
        assertThat(r.minutesEstimated()).isTrue();
        assertThat(r.minutes()).isEqualTo(45); // 35 + prep 9 → 44 → 45
    }
}
