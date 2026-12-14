package com.recipefinder.recipe;

import java.util.List;
import java.util.Map;

/**
 * Common ingredient substitutions, curated by hand (TheMealDB has no substitution data).
 * Looked up by the normalized name, then by any whole-word part of it ("unsalted butter" → butter).
 */
public final class Substitutes {

    private Substitutes() {
    }

    public record Substitute(String use, String note) {
    }

    private static final Map<String, List<Substitute>> TABLE = Map.ofEntries(
            Map.entry("butter", List.of(new Substitute("olive oil", "Use ¾ of the amount; not for pastry"),
                    new Substitute("coconut oil", "Same amount; works in baking"))),
            Map.entry("buttermilk", List.of(new Substitute("milk + lemon juice", "1 tbsp lemon juice per cup of milk, rest 5 min"),
                    new Substitute("yogurt thinned with milk", "3 parts yogurt to 1 part milk"))),
            Map.entry("egg", List.of(new Substitute("ground flaxseed + water", "1 tbsp flaxseed + 3 tbsp water per egg, rest 5 min (baking)"),
                    new Substitute("mashed banana", "¼ cup per egg; adds sweetness"))),
            Map.entry("double cream", List.of(new Substitute("milk + butter", "¾ cup milk + ¼ cup melted butter per cup; won't whip"),
                    new Substitute("coconut cream", "Same amount"))),
            Map.entry("sour cream", List.of(new Substitute("greek yogurt", "Same amount"))),
            Map.entry("creme fraiche", List.of(new Substitute("sour cream", "Same amount; don't boil"),
                    new Substitute("greek yogurt", "Stir in off the heat"))),
            Map.entry("milk", List.of(new Substitute("oat milk", "Same amount"), new Substitute("water + butter", "For savoury sauces"))),
            Map.entry("yogurt", List.of(new Substitute("sour cream", "Same amount"))),
            Map.entry("parmesan", List.of(new Substitute("pecorino", "Same amount; saltier"),
                    new Substitute("nutritional yeast", "Vegan, about half the amount"))),
            Map.entry("soy sauce", List.of(new Substitute("tamari", "Same amount; gluten-free"),
                    new Substitute("worcestershire sauce + water", "Half and half"))),
            Map.entry("fish sauce", List.of(new Substitute("soy sauce + lime juice", "Same amount"))),
            Map.entry("rice vinegar", List.of(new Substitute("cider vinegar", "Same amount, pinch of sugar"))),
            Map.entry("red wine vinegar", List.of(new Substitute("cider vinegar", "Same amount"))),
            Map.entry("white wine", List.of(new Substitute("stock + splash of vinegar", "Same amount"))),
            Map.entry("red wine", List.of(new Substitute("beef stock + splash of red wine vinegar", "Same amount"))),
            Map.entry("lemon juice", List.of(new Substitute("lime juice", "Same amount"),
                    new Substitute("white wine vinegar", "Half the amount"))),
            Map.entry("lime", List.of(new Substitute("lemon", "Same amount"))),
            Map.entry("lemon", List.of(new Substitute("lime", "Same amount"))),
            Map.entry("shallot", List.of(new Substitute("onion", "Use a little less; milder if soaked"))),
            Map.entry("spring onion", List.of(new Substitute("chives", "For garnish"), new Substitute("onion", "A small one, finely chopped"))),
            Map.entry("garlic", List.of(new Substitute("garlic powder", "⅛ tsp per clove"))),
            Map.entry("ginger", List.of(new Substitute("ground ginger", "¼ tsp per tbsp fresh"))),
            Map.entry("coriander", List.of(new Substitute("parsley", "Same amount; different flavour"))),
            Map.entry("basil", List.of(new Substitute("spinach + a little oregano", "In pesto and sauces"))),
            Map.entry("plain flour", List.of(new Substitute("self raising flour", "Leave out baking powder and salt"))),
            Map.entry("self raising flour", List.of(new Substitute("plain flour + baking powder", "2 tsp baking powder per cup"))),
            Map.entry("cornstarch", List.of(new Substitute("plain flour", "Twice the amount, cook a little longer"))),
            Map.entry("brown sugar", List.of(new Substitute("white sugar + honey", "1 tbsp honey per cup"))),
            Map.entry("honey", List.of(new Substitute("maple syrup", "Same amount"), new Substitute("golden syrup", "Same amount"))),
            Map.entry("breadcrumb", List.of(new Substitute("crushed crackers", "Same amount"), new Substitute("rolled oats", "Blitzed"))),
            Map.entry("chicken stock", List.of(new Substitute("vegetable stock", "Same amount"),
                    new Substitute("water + stock cube", "1 cube per 500 ml"))),
            Map.entry("beef stock", List.of(new Substitute("vegetable stock + soy sauce", "1 tsp soy per cup"))),
            Map.entry("vegetable stock", List.of(new Substitute("water + stock cube", "1 cube per 500 ml"))),
            Map.entry("tomato puree", List.of(new Substitute("ketchup", "Same amount; sweeter"),
                    new Substitute("passata", "Three times the amount, reduce longer"))),
            Map.entry("chopped tomato", List.of(new Substitute("fresh tomato", "About 5 tomatoes per tin, plus a splash of water"))),
            Map.entry("mozzarella", List.of(new Substitute("cheddar", "For melting"))),
            Map.entry("ricotta", List.of(new Substitute("cottage cheese", "Blended smooth"))),
            Map.entry("minced beef", List.of(new Substitute("minced lamb", "Same amount"), new Substitute("green lentil", "Cooked, for a vegetarian version"))),
            Map.entry("chicken", List.of(new Substitute("turkey", "Same amount"), new Substitute("chickpea", "Vegetarian; shorter cooking"))),
            Map.entry("bacon", List.of(new Substitute("pancetta", "Same amount"), new Substitute("smoked paprika", "Vegetarian, for the smoky flavour"))),
            Map.entry("rice", List.of(new Substitute("quinoa", "Cook 15 min"), new Substitute("cauliflower rice", "Low carb")))
    );

    public static List<Substitute> forIngredient(String normalized) {
        List<Substitute> direct = TABLE.get(normalized);
        if (direct != null) {
            return direct;
        }
        // "unsalted butter" → butter; longest key that is a whole-word part wins.
        return TABLE.entrySet().stream()
                .filter(e -> Ingredients.covers(e.getKey(), normalized) && normalized.contains(e.getKey()))
                .max((a, b) -> Integer.compare(a.getKey().length(), b.getKey().length()))
                .map(Map.Entry::getValue)
                .orElse(List.of());
    }
}
