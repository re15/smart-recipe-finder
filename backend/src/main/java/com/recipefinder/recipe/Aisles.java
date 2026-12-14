package com.recipefinder.recipe;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Groups shopping-list items the way a supermarket does. First matching keyword wins. */
public final class Aisles {

    private Aisles() {
    }

    public static final List<String> ORDER = List.of("Produce", "Meat & fish", "Dairy & eggs", "Bakery",
            "Pasta, rice & grains", "Tins & jars", "Spices & herbs", "Baking", "Oils & sauces", "Frozen", "Other");

    private static final Map<String, List<String>> KEYWORDS = new LinkedHashMap<>();

    static {
        KEYWORDS.put("Spices & herbs", List.of("cumin", "paprika", "turmeric", "cinnamon", "nutmeg", "oregano",
                "thyme", "rosemary", "basil", "parsley", "coriander", "chilli powder", "garam masala", "bay leaf",
                "clove", "cardamom", "mint", "dill", "sage", "saffron", "allspice", "ginger powder", "curry powder",
                "five spice", "star anise", "fennel seed", "mustard seed", "pepper flakes", "vanilla"));
        KEYWORDS.put("Oils & sauces", List.of("oil", "sauce", "vinegar", "ketchup", "mayonnaise", "mustard",
                "honey", "syrup", "stock", "paste", "worcestershire", "tahini"));
        KEYWORDS.put("Meat & fish", List.of("chicken", "beef", "pork", "lamb", "bacon", "sausage", "ham", "mince",
                "turkey", "duck", "salmon", "tuna", "cod", "prawn", "fish", "anchov", "mussel", "squid", "goat",
                "chorizo", "veal", "haddock", "mackerel", "crab", "lobster"));
        KEYWORDS.put("Dairy & eggs", List.of("milk", "cheese", "butter", "cream", "yogurt", "egg", "parmesan",
                "mozzarella", "cheddar", "feta", "ricotta", "creme fraiche", "ghee"));
        KEYWORDS.put("Bakery", List.of("bread", "bun", "tortilla", "pitta", "naan", "bagel", "baguette", "wrap",
                "brioche", "croissant"));
        KEYWORDS.put("Pasta, rice & grains", List.of("pasta", "spaghetti", "penne", "rice", "noodle", "couscous",
                "quinoa", "oat", "lasagne", "macaroni", "fettuccine", "tagliatelle", "bulgur", "barley", "lentil"));
        KEYWORDS.put("Tins & jars", List.of("tinned", "chopped tomatoes", "passata", "chickpea", "bean",
                "coconut milk", "olive", "caper", "jam", "pickle"));
        KEYWORDS.put("Baking", List.of("flour", "sugar", "baking", "yeast", "cocoa", "chocolate", "cornstarch",
                "bicarbonate", "icing", "almond", "walnut", "pecan", "raisin", "sultana", "cornflour", "gelatin"));
        KEYWORDS.put("Frozen", List.of("frozen", "peas", "ice cream"));
        KEYWORDS.put("Produce", List.of("onion", "garlic", "tomato", "potato", "carrot", "pepper", "lemon", "lime",
                "apple", "banana", "spinach", "lettuce", "cucumber", "mushroom", "courgette", "aubergine", "celery",
                "leek", "cabbage", "broccoli", "cauliflower", "avocado", "ginger", "chilli", "spring onion", "kale",
                "berry", "orange", "squash", "pumpkin", "sweet potato", "shallot", "beetroot", "pear", "mango",
                "herb", "salad", "fennel", "asparagus", "pea", "corn", "radish"));
    }

    public static String of(String normalizedName) {
        for (Map.Entry<String, List<String>> e : KEYWORDS.entrySet()) {
            for (String keyword : e.getValue()) {
                if (normalizedName.contains(keyword)) {
                    return e.getKey();
                }
            }
        }
        return "Other";
    }
}
