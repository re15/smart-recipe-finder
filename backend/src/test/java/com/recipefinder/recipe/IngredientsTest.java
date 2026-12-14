package com.recipefinder.recipe;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class IngredientsTest {

    @Test
    void normalisesCaseDescriptorsPluralsAndSynonyms() {
        assertThat(Ingredients.normalize("Minced Garlic")).isEqualTo("garlic");
        assertThat(Ingredients.normalize("2 large Tomatoes, chopped")).isEqualTo("tomato");
        assertThat(Ingredients.normalize("Cilantro")).isEqualTo("coriander");
        assertThat(Ingredients.normalize("Zucchini")).isEqualTo("courgette");
        assertThat(Ingredients.normalize("Ground beef")).isEqualTo("beef");
        assertThat(Ingredients.normalize("Crème fraîche")).isEqualTo("creme fraiche");
        assertThat(Ingredients.normalize("Bay Leaves")).isEqualTo("bay leaf");
        assertThat(Ingredients.normalize("Berries")).isEqualTo("berry");
    }

    @Test
    void leavesWordsThatOnlyLookPluralAlone() {
        assertThat(Ingredients.normalize("Hummus")).isEqualTo("hummus");
        assertThat(Ingredients.normalize("Couscous")).isEqualTo("couscous");
        assertThat(Ingredients.normalize("Asparagus")).isEqualTo("asparagus");
        assertThat(Ingredients.normalize("Molasses")).isEqualTo("molasses");
        assertThat(Ingredients.normalize("Olives")).isEqualTo("olive");
    }

    @Test
    void pantryItemsCoverMoreSpecificIngredients() {
        assertThat(Ingredients.covers("chicken", "chicken breast")).isTrue();
        assertThat(Ingredients.covers("chicken breast", "chicken")).isTrue();
        assertThat(Ingredients.covers("olive oil", "extra virgin olive oil")).isTrue();
        assertThat(Ingredients.covers("lemon", "lemon juice")).isTrue();
        assertThat(Ingredients.covers("rice", "brown rice")).isTrue();
    }

    @Test
    void butNotDifferentProducts() {
        assertThat(Ingredients.covers("egg", "eggplant")).as("whole words only").isFalse();
        assertThat(Ingredients.covers("chicken", "chicken stock")).isFalse();
        assertThat(Ingredients.covers("chicken stock", "chicken")).isFalse();
        assertThat(Ingredients.covers("tomato", "tomato puree")).isFalse();
        assertThat(Ingredients.covers("milk", "coconut milk")).isFalse();
        assertThat(Ingredients.covers("butter", "peanut butter")).isFalse();
        assertThat(Ingredients.covers("vinegar", "rice vinegar")).isFalse();
    }

    @Test
    void apiNamesUseUnderscores() {
        assertThat(Ingredients.apiName("Chicken Breast")).isEqualTo("chicken_breast");
    }
}
