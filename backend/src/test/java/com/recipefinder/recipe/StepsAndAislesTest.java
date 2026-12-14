package com.recipefinder.recipe;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class StepsAndAislesTest {

    @Test
    void splitsInstructionsAndDropsStepLabels() {
        assertThat(Steps.split("STEP 1\r\nHeat the oil.\r\n\r\nSTEP 2\r\nAdd onions.\r\n3. Serve."))
                .containsExactly("Heat the oil.", "Add onions.", "Serve.");
    }

    @Test
    void longParagraphsBecomeReadableSteps() {
        String text = "Heat the oil in a pan. ".repeat(30).trim();
        assertThat(Steps.split(text)).hasSize(15);
    }

    @Test
    void groupsShoppingItemsByAisle() {
        assertThat(Aisles.of("chicken thigh")).isEqualTo("Meat & fish");
        assertThat(Aisles.of("red onion")).isEqualTo("Produce");
        assertThat(Aisles.of("ground cumin")).isEqualTo("Spices & herbs");
        assertThat(Aisles.of("soy sauce")).isEqualTo("Oils & sauces");
        assertThat(Aisles.of("cheddar")).isEqualTo("Dairy & eggs");
        assertThat(Aisles.of("plain flour")).isEqualTo("Baking");
        assertThat(Aisles.of("sazon goya")).isEqualTo("Other");
    }

    @Test
    void findsSubstitutesForSpecificNames() {
        assertThat(Substitutes.forIngredient("unsalted butter")).extracting(Substitutes.Substitute::use).contains("olive oil");
        assertThat(Substitutes.forIngredient("buttermilk")).extracting(Substitutes.Substitute::use).contains("milk + lemon juice");
        assertThat(Substitutes.forIngredient("unobtainium")).isEmpty();
    }
}
