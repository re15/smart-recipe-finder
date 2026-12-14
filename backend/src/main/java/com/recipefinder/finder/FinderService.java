package com.recipefinder.finder;

import com.recipefinder.common.BadRequestException;
import com.recipefinder.common.ExternalServiceException;
import com.recipefinder.favourite.FavouriteStore;
import com.recipefinder.mealdb.MealDbCatalog;
import com.recipefinder.myrecipe.MyRecipeService;
import com.recipefinder.pantry.PantryItem;
import com.recipefinder.pantry.PantryRepository;
import com.recipefinder.recipe.Ingredients;
import com.recipefinder.recipe.Recipe;
import com.recipefinder.recipe.RecipeService;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Finds recipes. The free TheMealDB key filters by one ingredient at a time, so a pantry search
 * fans out one (cached) request per pantry ingredient, ranks the candidates by how many pantry
 * items they use, then loads the best 30 in parallel to see exactly what's missing. Your own
 * recipes are matched the same way. If TheMealDB fails, results still come from your recipes and
 * favourites, with a warning.
 */
@Service
public class FinderService {

    static final int MAX_DETAILS = 30;
    private static final Logger log = LoggerFactory.getLogger(FinderService.class);

    private final MealDbCatalog catalog;
    private final MyRecipeService myRecipes;
    private final FavouriteStore favourites;
    private final PantryRepository pantry;
    private final RecipeService recipes;
    private final ExecutorService pool = Executors.newFixedThreadPool(8, r -> {
        Thread t = new Thread(r, "mealdb-fanout");
        t.setDaemon(true);
        return t;
    });

    public FinderService(MealDbCatalog catalog, MyRecipeService myRecipes, FavouriteStore favourites,
            PantryRepository pantry, RecipeService recipes) {
        this.catalog = catalog;
        this.myRecipes = myRecipes;
        this.favourites = favourites;
        this.pantry = pantry;
        this.recipes = recipes;
    }

    @PreDestroy
    void shutdown() {
        pool.shutdownNow();
    }

    public enum Mode { PANTRY, NAME, CATEGORY, AREA }

    public record Query(Mode mode, String q, Integer maxMinutes, Integer maxMissing, String category, String area) {
    }

    public record RecipeCard(String ref, String title, String thumbUrl, String category, String area,
            Recipe.Source source, int minutes, boolean minutesEstimated, int ingredientCount, List<String> have,
            List<String> missing, int coverage, boolean favourite) {
    }

    public record Result(List<RecipeCard> recipes, int considered, List<String> warnings) {
    }

    public Result find(Long userId, Query query) {
        List<String> warnings = new ArrayList<>();
        Map<String, Recipe> found = new LinkedHashMap<>();
        PantryMatch match = recipes.matcher(userId);
        Map<String, Integer> hits = new HashMap<>();

        switch (query.mode()) {
            case PANTRY -> {
                List<PantryItem> items = pantry.findByUserIdOrderByNameAsc(userId);
                List<PantryItem> usable = items.stream().filter(i -> !Ingredients.isStaple(i.getNormalized())).toList();
                if (usable.isEmpty()) {
                    throw new BadRequestException("Add a few ingredients to your kitchen first");
                }
                fromPantry(usable, hits, found, warnings);
            }
            case NAME -> {
                String q = require(query.q(), "Type a dish name");
                try {
                    catalog.search(q).forEach(r -> found.put(r.ref(), r));
                } catch (ExternalServiceException e) {
                    warnings.add(e.getMessage());
                }
            }
            case CATEGORY -> fromStubs(() -> catalog.byCategory(require(query.q(), "Choose a category")), found, warnings);
            case AREA -> fromStubs(() -> catalog.byArea(require(query.q(), "Choose a cuisine")), found, warnings);
        }

        // Your own recipes, and (if TheMealDB failed) your favourites, take part in every search.
        List<Recipe> local = new ArrayList<>(myRecipes.all(userId));
        if (!warnings.isEmpty()) {
            local.addAll(favourites.all(userId));
        }
        for (Recipe r : local) {
            if (found.containsKey(r.ref())) {
                continue;
            }
            boolean relevant = switch (query.mode()) {
                case PANTRY -> r.ingredients().stream().anyMatch(i -> !Ingredients.isStaple(i.normalized()) && match.has(i.normalized()));
                case NAME -> r.title().toLowerCase(Locale.ROOT).contains(query.q().trim().toLowerCase(Locale.ROOT));
                case CATEGORY -> query.q().equalsIgnoreCase(r.category());
                case AREA -> query.q().equalsIgnoreCase(r.area());
            };
            if (relevant) {
                found.put(r.ref(), r);
            }
        }

        Set<String> favs = favourites.refs(userId);
        List<RecipeCard> cards = new ArrayList<>();
        for (Recipe r : found.values()) {
            if (query.maxMinutes() != null && r.minutes() > query.maxMinutes()) {
                continue;
            }
            if (query.category() != null && !query.category().isBlank() && !query.category().equalsIgnoreCase(r.category())) {
                continue;
            }
            if (query.area() != null && !query.area().isBlank() && !query.area().equalsIgnoreCase(r.area())) {
                continue;
            }
            PantryMatch.Result m = match.match(r);
            if (query.maxMissing() != null && m.missing().size() > query.maxMissing()) {
                continue;
            }
            cards.add(new RecipeCard(r.ref(), r.title(), r.thumbUrl(), r.category(), r.area(), r.source(), r.minutes(),
                    r.minutesEstimated(), r.ingredients().size(), m.have(), m.missing(), m.coverage(), favs.contains(r.ref())));
        }
        Comparator<RecipeCard> order = query.mode() == Mode.PANTRY
                ? Comparator.comparingInt((RecipeCard c) -> c.missing().size()).thenComparing(c -> -c.coverage())
                : Comparator.comparing((RecipeCard c) -> -c.coverage());
        cards.sort(order.thenComparing(RecipeCard::title));
        return new Result(cards, found.size(), warnings);
    }

    /** Pantry item → TheMealDB ingredient names to query ("chicken" → Chicken, Chicken Breast, …). */
    List<String> apiNamesFor(PantryItem item, List<String> catalogue) {
        String norm = item.getNormalized();
        List<String> exact = new ArrayList<>();
        List<String> wider = new ArrayList<>();
        for (String name : catalogue) {
            String n = Ingredients.normalize(name);
            if (n.equals(norm)) {
                exact.add(name);
            } else if (n.startsWith(norm + " ") && Ingredients.covers(norm, n)) {
                wider.add(name);
            }
        }
        wider.sort(Comparator.comparingInt(String::length));
        LinkedHashSet<String> out = new LinkedHashSet<>(exact);
        wider.stream().limit(2).forEach(out::add);
        if (out.isEmpty()) {
            out.add(item.getName());
        }
        return out.stream().map(Ingredients::apiName).toList();
    }

    private void fromPantry(List<PantryItem> items, Map<String, Integer> hits, Map<String, Recipe> found, List<String> warnings) {
        List<String> catalogue;
        try {
            catalogue = catalog.ingredients();
        } catch (ExternalServiceException e) {
            catalogue = List.of();
        }
        // One request per (pantry item, API ingredient name); each pantry item counts once per recipe.
        AtomicInteger failures = new AtomicInteger();
        List<CompletableFuture<Void>> calls = new ArrayList<>();
        Map<String, Set<String>> usedBy = new java.util.concurrent.ConcurrentHashMap<>();
        for (PantryItem item : items) {
            for (String apiName : apiNamesFor(item, catalogue)) {
                calls.add(CompletableFuture.runAsync(() -> {
                    try {
                        for (Recipe.Stub stub : catalog.byIngredient(apiName)) {
                            usedBy.computeIfAbsent(stub.ref(), k -> java.util.concurrent.ConcurrentHashMap.newKeySet())
                                    .add(item.getNormalized());
                        }
                    } catch (ExternalServiceException e) {
                        failures.incrementAndGet();
                    }
                }, pool));
            }
        }
        CompletableFuture.allOf(calls.toArray(CompletableFuture[]::new)).join();
        usedBy.forEach((ref, set) -> hits.put(ref, set.size()));

        List<String> best = hits.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(MAX_DETAILS).map(Map.Entry::getKey).toList();
        Map<String, CompletableFuture<Optional<Recipe>>> details = new LinkedHashMap<>();
        for (String ref : best) {
            details.put(ref, CompletableFuture.supplyAsync(() -> {
                try {
                    return catalog.recipe(ref.substring("mealdb:".length()));
                } catch (ExternalServiceException e) {
                    failures.incrementAndGet();
                    return Optional.empty();
                }
            }, pool));
        }
        details.forEach((ref, f) -> f.join().ifPresent(r -> found.put(ref, r)));
        if (failures.get() > 0) {
            log.info("Pantry search: {} TheMealDB request(s) failed", failures.get());
            warnings.add(calls.size() + details.size() == failures.get()
                    ? "The recipe service is unavailable right now, so only your own recipes and favourites are shown."
                    : "Some recipes couldn't be loaded from the recipe service; results may be incomplete.");
        }
    }

    private void fromStubs(java.util.function.Supplier<List<Recipe.Stub>> source, Map<String, Recipe> found, List<String> warnings) {
        List<Recipe.Stub> stubs;
        try {
            stubs = source.get();
        } catch (ExternalServiceException e) {
            warnings.add(e.getMessage());
            return;
        }
        Map<String, CompletableFuture<Optional<Recipe>>> details = new LinkedHashMap<>();
        for (Recipe.Stub s : stubs.stream().limit(MAX_DETAILS).toList()) {
            details.put(s.ref(), CompletableFuture.supplyAsync(() -> {
                try {
                    return catalog.recipe(s.ref().substring("mealdb:".length()));
                } catch (ExternalServiceException e) {
                    return Optional.empty();
                }
            }, pool));
        }
        details.forEach((ref, f) -> f.join().ifPresent(r -> found.put(ref, r)));
        if (found.size() < details.size()) {
            warnings.add("Some recipes couldn't be loaded from the recipe service.");
        }
    }

    private static String require(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException(message);
        }
        return value.trim();
    }
}
