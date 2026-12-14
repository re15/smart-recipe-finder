package com.recipefinder.finder;

import static org.assertj.core.api.Assertions.assertThat;

import com.recipefinder.recipe.Recipe;
import com.recipefinder.recipe.Recipe.Ingredient;
import java.util.List;
import org.junit.jupiter.api.Test;

class PantryMatchTest {

    private static Recipe recipe(String... names) {
        return new Recipe("mine:1", Recipe.Source.MINE, "Test", null, null, null, List.of(),
                java.util.Arrays.stream(names).map(n -> new Ingredient(n, null)).toList(), List.of(), null, null, null, 10, true);
    }

    @Test
    void reportsWhatIsMissingAndCoverage() {
        var match = new PantryMatch(List.of("chicken", "garlic", "rice"), true);
        var result = match.match(recipe("Chicken Thighs", "Minced Garlic", "Salt", "Coconut Milk", "Brown Rice"));
        assertThat(result.have()).containsExactly("Chicken Thighs", "Minced Garlic", "Salt", "Brown Rice");
        assertThat(result.missing()).containsExactly("Coconut Milk");
        assertThat(result.coverage()).isEqualTo(80);
    }

    @Test
    void staplesCountOnlyWhenAssumed() {
        assertThat(new PantryMatch(List.of(), false).match(recipe("Salt", "Water")).missing()).hasSize(2);
        assertThat(new PantryMatch(List.of(), true).match(recipe("Salt", "Water")).coverage()).isEqualTo(100);
    }

    @Test
    void duplicateIngredientsAreCountedOnce() {
        var result = new PantryMatch(List.of(), false).match(recipe("Sazon Goya", "Sazon Goya"));
        assertThat(result.missing()).containsExactly("Sazon Goya");
    }
}
