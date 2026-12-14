package com.recipefinder.recipe;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Turns ingredient names from different sources ("Minced Garlic", "garlic cloves", "Cilantro")
 * into one comparable form, and decides whether something in the pantry covers what a recipe needs.
 * Pure functions, no Spring.
 */
public final class Ingredients {

    private Ingredients() {
    }

    /** Words that describe preparation or size rather than the ingredient itself. */
    private static final Set<String> DESCRIPTORS = Set.of("fresh", "freshly", "chopped", "finely", "roughly", "minced",
            "diced", "sliced", "grated", "large", "small", "medium", "whole", "boneless", "skinless", "raw",
            "cooked", "dried", "crushed", "peeled", "organic", "ripe", "clove", "cloves", "of", "to", "taste",
            "a", "few", "handful", "pinch", "can", "tin", "tinned", "canned", "pack", "packet", "frozen");

    /** US / UK / alternative names → the form TheMealDB mostly uses. */
    private static final Map<String, String> SYNONYMS = Map.ofEntries(
            Map.entry("cilantro", "coriander"), Map.entry("coriander leaf", "coriander"),
            Map.entry("scallion", "spring onion"), Map.entry("green onion", "spring onion"),
            Map.entry("zucchini", "courgette"), Map.entry("eggplant", "aubergine"),
            Map.entry("all purpose flour", "plain flour"), Map.entry("all-purpose flour", "plain flour"),
            Map.entry("heavy cream", "double cream"), Map.entry("whipping cream", "double cream"),
            Map.entry("garbanzo bean", "chickpea"), Map.entry("bell pepper", "pepper"),
            Map.entry("capsicum", "pepper"), Map.entry("powdered sugar", "icing sugar"),
            Map.entry("confectioners sugar", "icing sugar"), Map.entry("ground beef", "beef"),
            Map.entry("beef mince", "beef"), Map.entry("prawn", "prawns"), Map.entry("shrimp", "prawns"),
            Map.entry("cornflour", "cornstarch"), Map.entry("corn starch", "cornstarch"),
            Map.entry("baking soda", "bicarbonate of soda"), Map.entry("chili", "chilli"),
            Map.entry("chile", "chilli"), Map.entry("yoghurt", "yogurt"), Map.entry("caster sugar", "sugar"),
            Map.entry("granulated sugar", "sugar"), Map.entry("white sugar", "sugar"));

    /** Assumed to be in every kitchen when the user's "assume staples" setting is on. */
    public static final Set<String> STAPLES = Set.of("water", "salt", "pepper", "black pepper", "oil",
            "vegetable oil", "olive oil", "sunflower oil", "ice", "sea salt");

    private static final Pattern NON_WORD = Pattern.compile("[^\\p{L}\\p{N} ]+");
    private static final Pattern SPACES = Pattern.compile("\\s+");

    public static String normalize(String name) {
        if (name == null) {
            return "";
        }
        String s = Normalizer.normalize(name, Normalizer.Form.NFKD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replace('-', ' ');
        s = NON_WORD.matcher(s).replaceAll(" ");
        String[] words = SPACES.split(s.trim());
        StringBuilder out = new StringBuilder();
        for (String w : words) {
            if (w.isEmpty() || DESCRIPTORS.contains(w) || w.chars().allMatch(Character::isDigit)) {
                continue;
            }
            out.append(out.length() == 0 ? "" : " ").append(singular(w));
        }
        String result = out.toString();
        if (result.isEmpty()) {
            result = SPACES.matcher(s.trim()).replaceAll(" ");
        }
        return SYNONYMS.getOrDefault(result, result);
    }

    /** Conservative English singular: tomatoes → tomato, berries → berry, leaves → leaf; leaves "hummus" alone. */
    private static final Set<String> NOT_PLURAL = Set.of("molasses", "swiss", "brussels", "grits", "oats", "greens", "chives");

    static String singular(String w) {
        if (NOT_PLURAL.contains(w)) {
            return w;
        }
        if (w.length() <= 3 || w.endsWith("ss") || w.endsWith("us") || w.endsWith("is") || w.endsWith("ous")) {
            return w;
        }
        if (w.endsWith("ies")) {
            return w.substring(0, w.length() - 3) + "y";
        }
        if (w.endsWith("oes") || w.endsWith("ches") || w.endsWith("shes") || w.endsWith("xes")) {
            return w.substring(0, w.length() - 2);
        }
        if (w.equals("leaves") || w.equals("halves") || w.equals("loaves")) {
            return w.substring(0, w.length() - 3) + "f";
        }
        if (w.endsWith("s") && !w.endsWith("prawns")) {
            return w.substring(0, w.length() - 1);
        }
        return w;
    }

    /**
     * Does a pantry item cover a recipe ingredient? True when one is a whole-word part of the other:
     * "chicken" covers "chicken breast", "olive oil" covers "extra virgin olive oil", but "egg" does
     * not cover "eggplant".
     */
    public static boolean covers(String pantryNormalized, String ingredientNormalized) {
        if (pantryNormalized.isEmpty() || ingredientNormalized.isEmpty()) {
            return false;
        }
        if (pantryNormalized.equals(ingredientNormalized)) {
            return true;
        }
        return (containsWords(ingredientNormalized, pantryNormalized) && !derived(ingredientNormalized, pantryNormalized))
                || (containsWords(pantryNormalized, ingredientNormalized) && !derived(pantryNormalized, ingredientNormalized));
    }

    /**
     * Words that turn an ingredient into a different product: "chicken stock" is not chicken, and
     * "tomato paste" is not a tomato. (Juice and zest are fine: a lemon gives you both.)
     */
    private static final Set<String> PRODUCT_WORDS = Set.of("stock", "broth", "bouillon", "cube", "powder",
            "concentrate", "paste", "puree", "sauce", "extract", "essence", "flake", "liqueur", "syrup", "jam",
            "ketchup", "vinegar", "seed", "liver", "noodle", "bread", "flour", "milk", "cream", "cheese", "wine",
            // modifiers that make a different product: coconut milk, peanut butter, almond flour, oat milk
            "coconut", "peanut", "almond", "oat", "soy", "rice");

    /** True when the longer name adds a product word the shorter one doesn't have. */
    private static boolean derived(String longer, String shorter) {
        Set<String> base = Set.of(shorter.split(" "));
        for (String w : longer.split(" ")) {
            if (!base.contains(w) && PRODUCT_WORDS.contains(w)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isStaple(String normalized) {
        return STAPLES.contains(normalized);
    }

    private static boolean containsWords(String haystack, String needle) {
        String[] h = haystack.split(" ");
        String[] n = needle.split(" ");
        outer:
        for (int i = 0; i + n.length <= h.length; i++) {
            for (int j = 0; j < n.length; j++) {
                if (!h[i + j].equals(n[j])) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }

    /** "chicken breast" → "chicken_breast", the form TheMealDB's filter endpoint expects. */
    public static String apiName(String name) {
        return String.join("_", Arrays.stream(name.trim().toLowerCase(Locale.ROOT).split("\\s+")).toList());
    }
}
